package mihon.feature.social

import androidx.compose.runtime.Immutable
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import mihon.feature.sync.cloud.CloudException
import mihon.feature.sync.cloud.CloudRecord
import mihon.feature.sync.cloud.RecordWrite
import mihon.feature.sync.cloud.RecordsApi
import mihon.feature.vault.ShareableReading
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.history.model.ReadChapter
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID
import kotlin.time.toKotlinInstant

@Serializable
private data class Handle(val uid: String = "")

@Serializable
private data class Friendship(
    val members: List<String> = emptyList(),
    val requestedBy: String = "",
    val accepted: Boolean = false,
    val createdAt: String = "",
)

@Serializable
private data class Block(val name: String = "")

@Serializable
private data class Chat(
    val members: List<String> = emptyList(),
    val last: String = "",
    val lastFrom: String = "",
    val lastId: String = "",
    val updatedAt: String = "",
)

@OptIn(ExperimentalSerializationApi::class)
@Immutable
@Serializable
data class Message(
    val from: String = "",
    /** Says what [image] is for apps from before there were any. */
    val text: String = "",
    val createdAt: String = "",
    /** Whether there's an image or a voice message by the same id. Left out if not, as older rules expect. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val image: Boolean = false,
    @Transient val id: String = "",
)

@Serializable
private data class StoredImage(val from: String = "", val data: String = "")

@Serializable
private data class Report(
    val from: String = "",
    val about: String = "",
    val reason: String = "",
    val text: String = "",
    val createdAt: String = "",
)

enum class Relation { NONE, ASKED, ASKS_ME, FRIENDS }

enum class ReportReason { SPAM, RUDE, INAPPROPRIATE, OTHER }

@Immutable
data class Contact(val person: Person, val relation: Relation)

@Immutable
data class Conversation(
    val person: Person,
    val last: String,
    val isMine: Boolean,
    val lastId: String = "",
    val updatedAt: String = "",
) {
    fun isUnread(seen: Set<String>) = !isMine && seenMessage(person.id, lastId) !in seen
}

/** How a message is remembered as seen. */
internal fun seenMessage(personId: String, messageId: String) = "$personId/$messageId"

@Immutable
data class Circle(
    val contacts: List<Contact> = emptyList(),
    val conversations: List<Conversation> = emptyList(),
    val blocked: List<Person> = emptyList(),
)

/** The profile of the signed in account, and its friends, twins and messages. */
@Inject
@SingleIn(AppScope::class)
class Social(
    private val records: RecordsApi,
    private val shareableReading: ShareableReading,
    private val coverPictures: CoverPictures,
    preferenceStore: PreferenceStore,
) {
    /** The account whose profile has to be kept up to date with what's read, so that others don't cost a request. */
    private val sharedBy = preferenceStore.getString(Preference.appStateKey("social_shared_by"), "")

    private val mutableProfile = MutableStateFlow<Person?>(null)

    /** Null until [load], and as long as the account has none. */
    val profile = mutableProfile.asStateFlow()

    private val mutableShowcase = MutableStateFlow(Showcase())

    /** What goes with [profile], after [loadShowcase]. */
    val showcase = mutableShowcase.asStateFlow()

    suspend fun loadShowcase() {
        mutableShowcase.value = showcase(records.userId()) ?: Showcase()
    }

    /** Null if there is none, or this account can't see it. */
    suspend fun showcase(id: String): Showcase? = records.get("showcases/$id", Showcase.serializer())?.value

    suspend fun load(): Person? {
        val id = records.userId()
        if (mutableProfile.value?.id != id) mutableProfile.value = null
        val profile = records.get("profiles/$id", Profile.serializer())?.let { Person(id, it.value) }
        mutableProfile.value = profile
        sharedBy.set(if (profile != null) id else "")
        return profile
    }

    /**
     * @param change what's different in the showcase, null to leave it alone.
     * @throws CloudException.Conflict if someone else has the handle.
     */
    suspend fun save(edited: Profile, change: (Showcase.() -> Showcase)? = { this }) {
        val id = records.userId()
        val showcase = change?.let { (showcase(id) ?: Showcase()).it().withShelf(edited.showSeries) }
        val old = records.get("profiles/$id", Profile.serializer())?.value
        val compared = edited.copy(
            name = edited.name.trim().take(Profile.NAME_LENGTH),
            bio = edited.bio.trim().take(Profile.BIO_LENGTH),
            likes = edited.likes.trim().take(Profile.TASTE_LENGTH),
            dislikes = edited.dislikes.trim().take(Profile.TASTE_LENGTH),
        ).withCurrentReading()
        val profile = compared.asShown()
        val writes = buildList {
            if (old?.handle != profile.handle) {
                add(RecordWrite.Set("handles/${profile.handle}", Handle.serializer(), Handle(id), isNew = true))
                old?.handle?.takeIf { it.isNotEmpty() }?.let { add(RecordWrite.Delete("handles/$it")) }
            }
            add(RecordWrite.Set("profiles/$id", Profile.serializer(), profile, serverTime = "updatedAt"))
            add(
                if (profile.twin) {
                    // Strangers don't get to know what's being read right now, or how to find the profile itself
                    val shown = compared.copy(handle = "", reading = "")
                    RecordWrite.Set("twins/$id", Profile.serializer(), shown, serverTime = "updatedAt")
                } else {
                    RecordWrite.Delete("twins/$id")
                },
            )
            if (showcase != null) add(RecordWrite.Set("showcases/$id", Showcase.serializer(), showcase))
        }
        records.commit(writes)
        if (showcase != null) mutableShowcase.value = showcase
        mutableProfile.value = Person(id, profile)
        sharedBy.set(id)
    }

    /** Shows others what was read since the profile was last stored. */
    suspend fun refresh() {
        val shared = sharedBy.get()
        if (shared.isEmpty() || shared != records.userId()) return
        val stored = records.get("profiles/$shared", Profile.serializer())?.value ?: return
        val current = stored.withCurrentReading()
        if (current.asShown() != stored) save(current, change = null)
        if (stored.showSeries) {
            val showcase = showcase(shared) ?: Showcase()
            // All of the covers are stored again each time, so not after every chapter
            if (showcase.isOutdated(shelf(readInPastYear(), showcase.titles.take(showcase.pinned)))) {
                changeShowcase { this }
            }
        }
    }

    private fun Showcase.isOutdated(shelf: List<ShelfItem>) =
        shelf.map { it.title }.toSet() != titles.toSet() || shelf.sumOf { it.chapters } >= counts.sum() + 20

    suspend fun changeShowcase(change: Showcase.() -> Showcase) {
        val id = records.userId()
        val showsSeries = records.get("profiles/$id", Profile.serializer())?.value?.showSeries ?: return
        val showcase = (showcase(id) ?: Showcase()).change().withShelf(showsSeries)
        records.commit(listOf(RecordWrite.Set("showcases/$id", Showcase.serializer(), showcase)))
        mutableShowcase.value = showcase
    }

    /** Puts [title] first on the profile, or back with the others. */
    suspend fun pin(title: String) = changeShowcase {
        val before = titles.take(pinned)
        val after = if (title in before) before - title else (before + title).takeLast(Showcase.MAX_PINNED)
        copy(titles = after + (titles - after.toSet()), pinned = after.size, counts = emptyList(), covers = "")
    }

    private suspend fun Showcase.withShelf(isShown: Boolean): Showcase {
        val trimmed = copy(status = status.trim().take(Showcase.STATUS_LENGTH))
        if (!isShown) return trimmed.copy(titles = emptyList(), counts = emptyList(), covers = "", pinned = 0)
        val pins = titles.take(pinned)
        val shelf = shelf(readInPastYear(), pins)
        val known = items().filter { it.cover.isNotEmpty() }.associate { it.title to it.cover }
        val covers = coroutineScope {
            shelf.map { async { known[it.title] ?: coverPictures.of(it.cover) } }.awaitAll()
        }
        return trimmed.copy(
            titles = shelf.map { it.title },
            counts = shelf.map { it.chapters },
            covers = covers.joinToString("\n"),
            pinned = shelf.count { it.title in pins },
        )
    }

    private suspend fun readInPastYear(): List<ReadChapter> {
        val since = ZonedDateTime.now(ZoneId.systemDefault()).minusYears(1).toInstant().toKotlinInstant()
        return shareableReading.since(since)
    }

    suspend fun delete() {
        val id = records.userId()
        val handle = records.get("profiles/$id", Profile.serializer())?.value?.handle.orEmpty()
        records.commit(
            buildList {
                if (handle.isNotEmpty()) add(RecordWrite.Delete("handles/$handle"))
                add(RecordWrite.Delete("profiles/$id"))
                add(RecordWrite.Delete("twins/$id"))
                add(RecordWrite.Delete("showcases/$id"))
            },
        )
        mutableProfile.value = null
        mutableShowcase.value = Showcase()
        sharedBy.set("")
    }

    private suspend fun Profile.withCurrentReading(): Profile = withContext(Dispatchers.Default) {
        val zone = ZoneId.systemDefault()
        withReading(readInPastYear(), zone, LocalDate.now(zone))
    }

    /** Returns null for someone who doesn't exist, or doesn't let this account see them. */
    suspend fun person(id: String): Person? {
        val profile = records.get("profiles/$id", Profile.serializer())
            ?: records.get("twins/$id", Profile.serializer())
            ?: return null
        return Person(id, profile.value)
    }

    suspend fun find(handle: String): String? {
        val name = handle.trim().removePrefix("@").lowercase()
        if (!Profile.HANDLE.matches(name)) return null
        return records.get("handles/$name", Handle.serializer())?.value?.uid
    }

    suspend fun relation(id: String): Relation {
        val me = records.userId()
        return records.get("friends/${pair(me, id)}", Friendship.serializer())?.value.relation(me)
    }

    private fun Friendship?.relation(me: String): Relation = when {
        this == null -> Relation.NONE
        accepted -> Relation.FRIENDS
        requestedBy == me -> Relation.ASKED
        else -> Relation.ASKS_ME
    }

    /** Asks to be friends, or agrees if they already asked. */
    suspend fun befriend(id: String) {
        val me = records.userId()
        val path = "friends/${pair(me, id)}"
        val existing = records.get(path, Friendship.serializer())?.value
        when (existing.relation(me)) {
            Relation.NONE -> {
                val asked = Friendship(members = listOf(me, id).sorted(), requestedBy = me)
                records.commit(
                    listOf(RecordWrite.Set(path, Friendship.serializer(), asked, "createdAt", isNew = true)),
                )
            }
            Relation.ASKS_ME -> records.commit(listOf(RecordWrite.SetFlag(path, "accepted")))
            else -> Unit
        }
    }

    suspend fun unfriend(id: String) =
        records.commit(listOf(RecordWrite.Delete("friends/${pair(records.userId(), id)}")))

    suspend fun block(person: Person) {
        val me = records.userId()
        records.commit(
            listOf(
                RecordWrite.Set("users/$me/blocks/${person.id}", Block.serializer(), Block(person.profile.name)),
            ),
        )
        // On its own, as there may be nothing to delete
        if (relation(person.id) != Relation.NONE) unfriend(person.id)
    }

    suspend fun unblock(id: String) =
        records.commit(listOf(RecordWrite.Delete("users/${records.userId()}/blocks/$id")))

    suspend fun report(id: String, reason: ReportReason, text: String) {
        val me = records.userId()
        val report = Report(from = me, about = id, reason = reason.name, text = text.trim().take(500))
        val path = "reports/${me}_$id"
        try {
            records.commit(listOf(RecordWrite.Set(path, Report.serializer(), report, "createdAt", isNew = true)))
        } catch (_: CloudException.Conflict) {
            // Reported before
        }
    }

    private suspend fun blocks(): List<CloudRecord<Block>> =
        records.list("users/${records.userId()}/blocks", Block.serializer(), limit = 300)

    suspend fun circle(): Circle = coroutineScope {
        val me = records.userId()
        val mine = "members" to listOf(me)
        val blocksAsync = async { blocks() }
        val friendsAsync = async { records.list("friends", Friendship.serializer(), limit = 200, mine) }
        val chatsAsync = async { records.list("chats", Chat.serializer(), limit = 200, mine) }

        val blocked = blocksAsync.await()
        val blockedIds = blocked.map { it.id }.toSet()
        fun List<String>.other() = first { it != me }
        val friendships = friendsAsync.await().map { it.value }.filter { it.members.other() !in blockedIds }
        val chats = chatsAsync.await().map { it.value }
            .filter { it.members.other() !in blockedIds }
            .sortedByDescending { it.updatedAt }

        val people = (friendships.map { it.members.other() } + chats.map { it.members.other() }).distinct()
            .map { id -> async { id to (person(id) ?: Person(id, Profile())) } }
            .awaitAll()
            .toMap()
        Circle(
            contacts = friendships
                .map { Contact(people.getValue(it.members.other()), it.relation(me)) }
                .sortedBy { it.person.profile.name.lowercase() },
            conversations = chats.map {
                Conversation(
                    person = people.getValue(it.members.other()),
                    last = it.last,
                    isMine = it.lastFrom == me,
                    lastId = it.lastId,
                    updatedAt = it.updatedAt,
                )
            },
            blocked = blocked.map { Person(it.id, Profile(name = it.value.name)) },
        )
    }

    /** How many conversations have something new. Leaves out who they are with, to cost less than [circle]. */
    suspend fun unread(seen: Set<String>): Int = coroutineScope {
        val me = records.userId()
        val blockedAsync = async { blocks().mapTo(HashSet()) { it.id } }
        val chats = records.list("chats", Chat.serializer(), limit = 200, "members" to listOf(me)).map { it.value }
        val blocked = blockedAsync.await()
        chats.count { chat ->
            val other = chat.members.first { it != me }
            other !in blocked && chat.lastFrom != me && seenMessage(other, chat.lastId) !in seen
        }
    }

    /** Everyone who agreed to be found and likes something that this account likes, the closest first. */
    suspend fun twins(): List<Twin> = coroutineScope {
        val me = profile.value ?: load() ?: return@coroutineScope emptyList()
        // Those this account chose not to show others can still be compared here
        val mine = me.profile.copy(showGenres = true, showSeries = true).withCurrentReading()
        if (mine.tags.isEmpty()) return@coroutineScope emptyList()
        val hidden = blocks().map { it.id }.toSet() + me.id
        val others = records.list("twins", Profile.serializer(), limit = 50, containsAny = "tags" to mine.tags)
            .filter { it.id !in hidden }
            .map { Person(it.id, it.value) }
        // The list also has those who blocked this account, who can't be seen one by one
        rankTwins(mine, others)
            .map { twin ->
                async { twin.takeIf { records.get("twins/${it.person.id}", Profile.serializer()) != null } }
            }
            .awaitAll()
            .filterNotNull()
    }

    /** Which message with [id] is the latest. Costs a lot less than reading them all to see if there's a new one. */
    suspend fun latestMessage(id: String): String? =
        records.get("chats/${pair(records.userId(), id)}", Chat.serializer())?.value?.lastId

    /** The latest messages with [id], oldest first. */
    suspend fun messages(id: String): List<Message> =
        records.list("chats/${pair(records.userId(), id)}/messages", Message.serializer(), 100, newestBy = "createdAt")
            .map { it.value.copy(id = it.id) }
            .reversed()

    /** The image or voice message that goes with a message, as text. */
    suspend fun image(id: String, messageId: String): String? =
        records.get("chats/${pair(records.userId(), id)}/images/$messageId", StoredImage.serializer())?.value?.data

    /** @throws CloudException.Conflict when saying hi for a second time to someone who isn't a friend. */
    suspend fun send(id: String, text: String, isFriend: Boolean, image: ChatFile? = null) {
        val me = records.userId()
        val chat = pair(me, id)
        val message = Message(from = me, text = text.trim().take(MESSAGE_LENGTH), image = image != null)
        val messageId = if (isFriend) UUID.randomUUID().toString() else me
        val updated = Chat(listOf(me, id).sorted(), message.text, me, messageId)
        val writes = listOfNotNull(
            image?.let {
                val stored = StoredImage(me, it.data)
                RecordWrite.Set("chats/$chat/images/$messageId", StoredImage.serializer(), stored, isNew = true)
            },
            RecordWrite.Set(
                path = "chats/$chat/messages/$messageId",
                serializer = Message.serializer(),
                value = message,
                serverTime = "createdAt",
                isNew = true,
            ),
            RecordWrite.Set("chats/$chat", Chat.serializer(), updated, serverTime = "updatedAt"),
        )
        try {
            records.commit(writes)
        } catch (e: CloudException.Http) {
            // The rules turn down a second hi before it's compared with the first
            val saidHi = !isFriend && e.status == 403 &&
                records.get("chats/$chat/messages/$messageId", Message.serializer()) != null
            throw if (saidHi) CloudException.Conflict() else e
        }
    }

    suspend fun userId(): String = records.userId()

    companion object {
        const val MESSAGE_LENGTH = 200

        fun pair(a: String, b: String): String = if (a < b) "${a}_$b" else "${b}_$a"
    }
}
