package mihon.feature.together

import androidx.compose.runtime.Immutable
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import mihon.feature.sync.cloud.CloudException
import mihon.feature.sync.cloud.RoomsApi
import mihon.feature.sync.cloud.child
import mihon.feature.sync.cloud.number
import mihon.feature.sync.cloud.string
import tachiyomi.core.common.util.system.logcat
import java.io.IOException
import java.security.SecureRandom
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Where someone is: a page of a chapter, and how much of that page is above the top of the screen, from 0 to 1. */
data class RoomPosition(val chapterUrl: String, val page: Int, val offset: Float, val time: Long = 0)

data class RoomManga(val source: Long, val sourceName: String, val url: String, val title: String)

enum class Friend { WAITING, HERE, AWAY }

@Immutable
data class Room(
    val code: String,
    val manga: RoomManga,
    val friend: Friend,
    val isConnected: Boolean = true,
)

/** Keeps two people in the same place of a manga. Whoever scrolls last is followed by the other. */
@Inject
@SingleIn(AppScope::class)
class ReadTogether(
    private val api: RoomsApi,
    @AppCoroutineScope private val scope: CoroutineScope,
) {
    private enum class Role(val key: String) { HOST("host"), GUEST("guest") }

    private val mutableRoom = MutableStateFlow<Room?>(null)
    val room = mutableRoom.asStateFlow()

    private val mutableFriendPosition = MutableStateFlow<RoomPosition?>(null)

    /** Where the friend last scrolled to. */
    val friendPosition = mutableFriendPosition.asStateFlow()

    private val mutableEnded =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** Emits when the friend closes the room. */
    val ended = mutableEnded.asSharedFlow()

    private val outgoing = MutableStateFlow<RoomPosition?>(null)

    /** Where this device last scrolled to. */
    val ownPosition: RoomPosition?
        get() = outgoing.value

    private var role = Role.HOST
    private var job: Job? = null

    /** Opens a room at [position]. */
    suspend fun start(manga: RoomManga, position: RoomPosition) {
        leave()
        val userId = api.userId()
        var attempt = 0
        while (true) {
            val code = newCode()
            try {
                api.put(
                    code,
                    "",
                    buildJsonObject {
                        put("host", userId)
                        put("createdAt", ServerTime)
                        putJsonObject("manga") {
                            put("source", manga.source.toString())
                            put("sourceName", manga.sourceName)
                            put("url", manga.url)
                            put("title", manga.title)
                        }
                        put("at", position.toJson(Role.HOST))
                    },
                )
                enter(Room(code, manga, Friend.WAITING), Role.HOST, friendPosition = null)
                return
            } catch (e: CloudException.Http) {
                // Someone may be using that code
                if (e.status != 401 || ++attempt == MAX_CODES) throw e
            }
        }
    }

    /** Goes into a friend's room, or returns null if there's no such room or someone else is already in it. */
    suspend fun join(code: String): Room? {
        leave()
        val userId = api.userId()
        reopen(code, userId)?.let { return it }
        val state = try {
            api.put(code, Role.GUEST.key, JsonPrimitive(userId))
            api.get(code)
        } catch (e: CloudException.Http) {
            if (e.status in 400..499) return null
            throw e
        }
        val manga = state.child("manga")?.toManga() ?: return null
        val room = Room(code, manga, Friend.HERE)
        enter(room, Role.GUEST, state.child("at")?.toPosition())
        return room
    }

    /** Goes back into a room that this account opened, such as after Android closed the app. */
    private suspend fun reopen(code: String, userId: String): Room? {
        val state = try {
            api.get(code)
        } catch (e: CloudException.Http) {
            // Only those in the room can see it
            if (e.status in 400..499) return null
            throw e
        }
        if (state.string("host") != userId) return null
        val manga = state.child("manga")?.toManga() ?: return null
        val room = Room(code, manga, Friend.WAITING)
        enter(room, Role.HOST, state.child("at")?.toPosition())
        return room
    }

    fun publish(position: RoomPosition) {
        val last = outgoing.value
        if (last != null && last.copy(time = 0) == position.copy(time = 0)) return
        // The friend follows from here, so going back to where they were would undo it
        mutableFriendPosition.value = null
        outgoing.value = position.copy(time = Clock.System.now().toEpochMilliseconds())
    }

    fun leave() {
        val room = mutableRoom.value ?: return
        val role = role
        close()
        scope.launch {
            ignoringErrors {
                if (role == Role.HOST) {
                    api.delete(room.code)
                } else {
                    api.delete(room.code, "seen/${role.key}")
                    api.delete(room.code, role.key)
                }
            }
        }
    }

    private fun close() {
        job?.cancel()
        job = null
        mutableRoom.value = null
        mutableFriendPosition.value = null
        outgoing.value = null
    }

    private fun enter(room: Room, role: Role, friendPosition: RoomPosition?) {
        this.role = role
        mutableFriendPosition.value = friendPosition
        mutableRoom.value = room
        job = scope.launch {
            launch { keepSeen(room.code, role) }
            launch {
                // Only the latest position is sent when they come faster than the connection takes them
                outgoing.filterNotNull().collect { position ->
                    ignoringErrors { api.put(room.code, "at", position.toJson(role)) }
                }
            }
            follow(room.code, role)
        }
    }

    private suspend fun keepSeen(code: String, role: Role) {
        while (true) {
            ignoringErrors { api.put(code, "seen/${role.key}", ServerTime) }
            delay(SEEN_INTERVAL)
        }
    }

    private suspend fun CoroutineScope.follow(code: String, role: Role) {
        val friendKey = if (role == Role.HOST) Role.GUEST.key else Role.HOST.key
        var friendSeen: Double? = null
        var friendSeenAt = TimeSource.Monotonic.markNow()
        var isFriendIn = role == Role.GUEST

        fun update(isConnected: Boolean) = mutableRoom.update { room ->
            room?.copy(
                friend = when {
                    !isFriendIn -> Friend.WAITING
                    friendSeenAt.elapsedNow() > SEEN_INTERVAL * 3 -> Friend.AWAY
                    else -> Friend.HERE
                },
                isConnected = isConnected,
            )
        }

        launch {
            while (true) {
                delay(5.seconds)
                update(mutableRoom.value?.isConnected == true)
            }
        }

        var refresh = false
        var failures = 0
        while (true) {
            var isGone = false
            try {
                api.watch(code, forceRefresh = refresh)
                    .takeWhile { state ->
                        isGone = state == null
                        !isGone
                    }
                    .collect { state ->
                        failures = 0
                        val isIn = role == Role.GUEST || state.string(friendKey) != null
                        val seen = state.child("seen").number(friendKey)
                        if (seen != friendSeen || isIn != isFriendIn) friendSeenAt = TimeSource.Monotonic.markNow()
                        friendSeen = seen
                        isFriendIn = isIn
                        update(isConnected = true)

                        val at = state.child("at")
                        if (at.string("by") == friendKey) mutableFriendPosition.value = at?.toPosition()
                    }
                // Ended by the server, which it does when the session expires
                refresh = true
            } catch (e: CloudException.Http) {
                // Not allowed with a new session either, so it's not about the session
                isGone = e.status in 400..499 && refresh
                refresh = true
            } catch (e: CloudException.SignedOut) {
                isGone = true
            } catch (e: IOException) {
                logcat(LogPriority.WARN, e) { "Lost the connection to the room" }
            }
            if (isGone) {
                // Cancels this too. Before telling, so that whoever hears of it doesn't find the room still open
                close()
                mutableEnded.tryEmit(Unit)
                return
            }
            update(isConnected = false)
            delay(RETRY_DELAYS[failures.coerceAtMost(RETRY_DELAYS.lastIndex)])
            failures++
        }
    }

    private suspend fun ignoringErrors(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            logcat(LogPriority.WARN, e)
        }
    }

    private fun RoomPosition.toJson(role: Role): JsonObject = buildJsonObject {
        put("by", role.key)
        put("chapter", chapterUrl)
        put("page", page)
        put("offset", offset)
        put("time", time)
    }

    private fun JsonObject.toPosition(): RoomPosition? = RoomPosition(
        chapterUrl = string("chapter") ?: return null,
        page = number("page")?.toInt() ?: return null,
        offset = number("offset")?.toFloat() ?: 0f,
        time = number("time")?.toLong() ?: 0,
    )

    private fun JsonObject.toManga(): RoomManga? = RoomManga(
        source = string("source")?.toLongOrNull() ?: return null,
        sourceName = string("sourceName").orEmpty(),
        url = string("url") ?: return null,
        title = string("title").orEmpty(),
    )

    companion object {
        const val CODE_LENGTH = 6
        private const val MAX_CODES = 3

        // Without letters and numbers that look alike
        private const val CODE_CHARACTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

        private val ServerTime: JsonElement = buildJsonObject { put(".sv", "timestamp") }
        private val SEEN_INTERVAL = 20.seconds
        private val RETRY_DELAYS = listOf(0.seconds, 1.seconds, 3.seconds, 10.seconds)

        private fun newCode(): String {
            val random = SecureRandom()
            return String(CharArray(CODE_LENGTH) { CODE_CHARACTERS[random.nextInt(CODE_CHARACTERS.length)] })
        }
    }
}
