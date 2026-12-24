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
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

/** @property person null when they can't be seen. */
@Immutable
data class PersonState(val person: Person?, val relation: Relation)

sealed interface SocialEvent {
    data class Show(val text: StringResource) : SocialEvent
    data object Done : SocialEvent
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class SocialViewModel(
    private val social: Social,
    syncPreferences: SyncPreferences,
) : ViewModel() {

    val email = syncPreferences.email
    val profile = social.profile

    private val mutableBusy = MutableStateFlow(false)
    val isBusy = mutableBusy.asStateFlow()

    /** Whether what the page shows couldn't be loaded. */
    private val mutableFailed = MutableStateFlow(false)
    val hasFailed = mutableFailed.asStateFlow()

    private val mutableLoaded = MutableStateFlow(false)
    val isLoaded = mutableLoaded.asStateFlow()

    private val mutableCircle = MutableStateFlow<Circle?>(null)
    val circle = mutableCircle.asStateFlow()

    private val mutableTwins = MutableStateFlow<List<Twin>?>(null)
    val twins = mutableTwins.asStateFlow()

    private val mutablePerson = MutableStateFlow<PersonState?>(null)
    val person = mutablePerson.asStateFlow()

    private val mutableMessages = MutableStateFlow<List<Message>?>(null)
    val messages = mutableMessages.asStateFlow()

    private val mutableMe = MutableStateFlow("")
    val me = mutableMe.asStateFlow()

    private var chat: Job? = null
    private var latestMessage: String? = null

    private val eventChannel = Channel<SocialEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    fun loadProfile() = load {
        social.load()
        mutableLoaded.value = true
    }

    fun loadCircle() = load { mutableCircle.value = social.circle() }

    fun loadTwins() = load {
        social.load()
        mutableLoaded.value = true
        if (social.profile.value?.profile?.twin == true) mutableTwins.value = social.twins()
    }

    fun loadPerson(id: String) = load { mutablePerson.value = PersonState(social.person(id), social.relation(id)) }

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

    fun save(profile: Profile) = act(conflict = MR.strings.social_error_handle_taken) {
        social.save(profile)
        eventChannel.send(SocialEvent.Done)
    }

    fun setTwin(on: Boolean) = act {
        val profile = social.profile.value?.profile ?: return@act
        social.save(profile.copy(twin = on))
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
