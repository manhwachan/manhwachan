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
import kotlinx.serialization.Serializable
import mihon.feature.sync.cloud.CloudException
import mihon.feature.sync.cloud.CloudRecord
import mihon.feature.sync.cloud.RecordWrite
import mihon.feature.sync.cloud.RecordsApi
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.history.repository.HistoryRepository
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

@Immutable
@Serializable
data class Message(val from: String = "", val text: String = "", val createdAt: String = "")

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
data class Conversation(val person: Person, val last: String, val isMine: Boolean)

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
    private val historyRepository: HistoryRepository,
    preferenceStore: PreferenceStore,
) {
    /** The account whose profile has to be kept up to date with what's read, so that others don't cost a request. */
    private val sharedBy = preferenceStore.getString(Preference.appStateKey("social_shared_by"), "")

    private val mutableProfile = MutableStateFlow<Person?>(null)

    /** Null until [load], and as long as the account has none. */
    val profile = mutableProfile.asStateFlow()

    suspend fun load(): Person? {
        val id = records.userId()
        if (mutableProfile.value?.id != id) mutableProfile.value = null
        val profile = records.get("profiles/$id", Profile.serializer())?.let { Person(id, it.value) }
        mutableProfile.value = profile
        sharedBy.set(if (profile != null) id else "")
        return profile
    }

    /** @throws CloudException.Conflict if someone else has the handle. */
    suspend fun save(edited: Profile) {
        val id = records.userId()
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
        }
        records.commit(writes)
        mutableProfile.value = Person(id, profile)
        sharedBy.set(id)
    }

    /** Shows others what was read since the profile was last stored. */
    suspend fun refresh() {
        val shared = sharedBy.get()
        if (shared.isEmpty() || shared != records.userId()) return
        val stored = records.get("profiles/$shared", Profile.serializer())?.value ?: return
        val current = stored.withCurrentReading()
        if (current.asShown() != stored) save(current)
    }

    suspend fun delete() {
        val id = records.userId()
        val handle = records.get("profiles/$id", Profile.serializer())?.value?.handle.orEmpty()
        records.commit(
            buildList {
                if (handle.isNotEmpty()) add(RecordWrite.Delete("handles/$handle"))
                add(RecordWrite.Delete("profiles/$id"))
                add(RecordWrite.Delete("twins/$id"))
            },
        )
        mutableProfile.value = null
        sharedBy.set("")
    }

    private suspend fun Profile.withCurrentReading(): Profile = withContext(Dispatchers.Default) {
        val zone = ZoneId.systemDefault()
        val since = ZonedDateTime.now(zone).minusYears(1).toInstant().toKotlinInstant()
        withReading(historyRepository.getReadSince(since), zone, LocalDate.now(zone))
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
                Conversation(people.getValue(it.members.other()), it.last, isMine = it.lastFrom == me)
            },
            blocked = blocked.map { Person(it.id, Profile(name = it.value.name)) },
        )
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
            .map { it.value }
            .reversed()

    /** @throws CloudException.Conflict when saying hi for a second time to someone who isn't a friend. */
    suspend fun send(id: String, text: String, isFriend: Boolean) {
        val me = records.userId()
        val chat = pair(me, id)
        val message = Message(from = me, text = text.trim().take(MESSAGE_LENGTH))
        val messageId = if (isFriend) UUID.randomUUID().toString() else me
        val updated = Chat(listOf(me, id).sorted(), message.text, me, messageId)
        val writes = listOf(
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
