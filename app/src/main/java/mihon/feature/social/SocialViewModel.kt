package mihon.feature.social

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import logcat.LogPriority
import mihon.feature.sync.SyncPreferences
import mihon.feature.sync.cloud.CloudException
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

/** @property person null when they can't be seen. */
@Immutable
data class PersonState(val person: Person?, val relation: Relation, val showcase: Showcase = Showcase())

sealed interface SocialEvent {
    data class Show(val text: StringResource) : SocialEvent
    data object Done : SocialEvent
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class SocialViewModel(
    private val social: Social,
    private val chatImages: ChatImageCache,
    private val keptStickers: KeptStickers,
    syncPreferences: SyncPreferences,
) : ViewModel() {

    val email = syncPreferences.email
    val profile = social.profile
    val showcase = social.showcase

    private val mutableBusy = MutableStateFlow(false)
    val isBusy = mutableBusy.asStateFlow()

    /** Whether what the page shows couldn't be loaded. */
    private val mutableFailed = MutableStateFlow(false)
    val hasFailed = mutableFailed.asStateFlow()

    private val mutableLoaded = MutableStateFlow(false)
    val isLoaded = mutableLoaded.asStateFlow()

    private val mutableCircle = MutableStateFlow<Circle?>(null)
    val circle = mutableCircle.asStateFlow()

    /** Which messages were seen on this device. */
    val seen = syncPreferences.seenMessages

    /** How many conversations have something new. */
    private val mutableUnread = MutableStateFlow(0)
    val unread = mutableUnread.asStateFlow()

    private val mutableTwins = MutableStateFlow<List<Twin>?>(null)
    val twins = mutableTwins.asStateFlow()

    private val mutablePerson = MutableStateFlow<PersonState?>(null)
    val person = mutablePerson.asStateFlow()

    private val mutableMessages = MutableStateFlow<List<Message>?>(null)
    val messages = mutableMessages.asStateFlow()

    private val mutableMe = MutableStateFlow("")
    val me = mutableMe.asStateFlow()

    /** What the user kept from chats to send again. */
    val kept = keptStickers.all

    private var chat: Job? = null
    private var latestMessage: String? = null

    private val eventChannel = Channel<SocialEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    fun loadProfile() = load {
        if (social.load() != null) social.loadShowcase()
        mutableLoaded.value = true
    }

    fun loadCircle() = load { mutableCircle.value = social.circle() }

    fun loadUnread() = load { mutableUnread.value = social.unread(seen.get()) }

    private fun markSeen(personId: String, messageId: String) {
        seen.set(seen.get().filterNotTo(HashSet()) { it.startsWith("$personId/") } + seenMessage(personId, messageId))
    }

    fun loadTwins() = load {
        social.load()
        mutableLoaded.value = true
        if (social.profile.value?.profile?.twin == true) mutableTwins.value = social.twins()
    }

    fun loadPerson(id: String) = load {
        val state = PersonState(social.person(id), social.relation(id))
        mutablePerson.value = mutablePerson.value?.let { state.copy(showcase = it.showcase) } ?: state
        // The pictures take longer, and the rest can be read without them
        if (state.person != null) mutablePerson.value = state.copy(showcase = social.showcase(id) ?: Showcase())
    }

    /** What goes with a [message] in the chat with [id], null if it can't be shown. */
    suspend fun file(id: String, message: Message): ByteArray? = try {
        chatImages.get(message.id, message.attachment is Attachment.Voice) { social.image(id, message.id) }
    } catch (e: IOException) {
        logcat(LogPriority.WARN, e)
        null
    }

    /** Keeps looking for new messages for as long as the page is open. */
    fun openChat(id: String) {
        chat?.cancel()
        chat = load {
            mutableMe.value = social.userId()
            while (true) {
                try {
                    val newest = social.latestMessage(id)
                    if (mutableMessages.value == null || newest != latestMessage) {
                        mutableMessages.value = social.messages(id)
                        latestMessage = newest
                        if (newest != null) markSeen(id, newest)
                    }
                    mutableFailed.value = false
                } catch (e: IOException) {
                    // What's already shown stays, and the next try may work
                    if (mutableMessages.value == null) throw e
                    logcat(LogPriority.WARN, e)
                }
                delay(CHECK_EVERY)
            }
        }
    }

    fun closeChat() {
        chat?.cancel()
    }

    fun photoFailed() {
        eventChannel.trySend(SocialEvent.Show(MR.strings.social_photo_failed))
    }

    fun save(profile: Profile, banner: String) = act(conflict = MR.strings.social_error_handle_taken) {
        social.save(profile) { copy(banner = banner) }
        eventChannel.send(SocialEvent.Done)
    }

    fun setStatus(status: String) = act { social.changeShowcase { copy(status = status) } }

    fun showSeries(profile: Profile) = act { social.save(profile.copy(showSeries = true)) }

    fun pin(title: String) = act { social.pin(title) }

    fun setTwin(on: Boolean) = act {
        val profile = social.profile.value?.profile ?: return@act
        social.save(profile.copy(twin = on), change = null)
        mutableTwins.value = if (on) social.twins() else null
    }

    fun deleteProfile() = act {
        social.delete()
        eventChannel.send(SocialEvent.Done)
    }

    fun add(handle: String) = act {
        val id = social.find(handle)
        when (id) {
            null -> eventChannel.send(SocialEvent.Show(MR.strings.social_error_no_one))
            social.userId() -> eventChannel.send(SocialEvent.Show(MR.strings.social_error_yourself))
            else -> {
                askToBeFriends(id)
                mutableCircle.value = social.circle()
            }
        }
    }

    fun befriend(id: String) = act {
        askToBeFriends(id)
        refreshAfter(id)
    }

    private suspend fun askToBeFriends(id: String) {
        // Whoever is asked sees who is asking
        if (social.profile.value == null && social.load() == null) {
            eventChannel.send(SocialEvent.Show(MR.strings.social_error_no_profile))
            return
        }
        social.befriend(id)
        val text = when (social.relation(id)) {
            Relation.FRIENDS -> MR.strings.social_now_friends
            else -> MR.strings.social_request_sent
        }
        eventChannel.send(SocialEvent.Show(text))
    }

    fun unfriend(id: String) = act {
        social.unfriend(id)
        refreshAfter(id)
    }

    fun block(person: Person) = act {
        social.block(person)
        mutableTwins.value = mutableTwins.value?.filter { it.person.id != person.id }
        mutableCircle.value = mutableCircle.value?.let { social.circle() }
        eventChannel.send(SocialEvent.Show(MR.strings.social_blocked))
        eventChannel.send(SocialEvent.Done)
    }

    fun unblock(id: String) = act {
        social.unblock(id)
        mutableCircle.value = social.circle()
    }

    fun report(person: Person, reason: ReportReason, text: String, alsoBlock: Boolean) = act {
        social.report(person.id, reason, text)
        eventChannel.send(SocialEvent.Show(MR.strings.social_reported))
        if (alsoBlock) {
            social.block(person)
            mutableTwins.value = mutableTwins.value?.filter { it.person.id != person.id }
            eventChannel.send(SocialEvent.Done)
        }
    }

    fun send(id: String, text: String, isFriend: Boolean, onSent: () -> Unit = {}) =
        act(conflict = MR.strings.social_error_hi_once, denied = MR.strings.social_error_cant_message) {
            social.send(id, text, isFriend)
            onSent()
            mutableMessages.value = mutableMessages.value?.let { social.messages(id) }
            if (mutableMessages.value == null) eventChannel.send(SocialEvent.Show(MR.strings.social_hi_sent))
        }

    /** @param file null if it couldn't be made, which [failed] tells. */
    fun sendFile(id: String, file: ChatFile?, failed: StringResource = MR.strings.social_photo_failed) {
        if (file == null) {
            eventChannel.trySend(SocialEvent.Show(failed))
            return
        }
        act(denied = MR.strings.social_error_cant_message) {
            social.send(id, file.text, isFriend = true, file)
            mutableMessages.value = social.messages(id)
        }
    }

    fun loadStickers() = keepSticker { load() }

    fun keep(picture: ByteArray) = keepSticker {
        keep(picture)
        eventChannel.send(SocialEvent.Show(MR.strings.social_sticker_added))
    }

    fun remove(sticker: File) = keepSticker { remove(sticker) }

    fun send(id: String, sticker: File) = keepSticker { sendFile(id, read(sticker)) }

    /** They're files of this device, so none of it takes a connection. */
    private fun keepSticker(block: suspend KeptStickers.() -> Unit) {
        viewModelScope.launch {
            try {
                keptStickers.block()
            } catch (e: IOException) {
                logcat(LogPriority.WARN, e)
                eventChannel.send(SocialEvent.Show(MR.strings.social_photo_failed))
            }
        }
    }

    private suspend fun refreshAfter(id: String) {
        mutablePerson.value = mutablePerson.value?.copy(relation = social.relation(id))
        mutableCircle.value = mutableCircle.value?.let { social.circle() }
    }

    private fun load(block: suspend () -> Unit): Job =
        viewModelScope.launch {
            mutableFailed.value = false
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                logcat(LogPriority.WARN, e)
                mutableFailed.value = true
            }
        }

    private fun act(
        conflict: StringResource = MR.strings.social_error_try_again,
        denied: StringResource = MR.strings.social_error_try_again,
        block: suspend () -> Unit,
    ) {
        if (mutableBusy.value) return
        mutableBusy.value = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                logcat(LogPriority.WARN, e)
                val text = when {
                    e is CloudException.Conflict -> conflict
                    e is CloudException.Http && e.status == 403 -> denied
                    e is CloudException -> MR.strings.social_error_try_again
                    else -> MR.strings.together_error_connection
                }
                eventChannel.send(SocialEvent.Show(text))
            } finally {
                mutableBusy.value = false
            }
        }
    }

    private companion object {
        val CHECK_EVERY = 15.seconds
    }
}
