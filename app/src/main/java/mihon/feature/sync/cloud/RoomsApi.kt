package mihon.feature.sync.cloud

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Rooms that two people read in, in the Realtime Database, over its REST API. `database.rules.json` guards them. */
class RoomsApi(
    private val config: CloudConfig,
    client: () -> OkHttpClient,
    private val session: suspend (forceRefresh: Boolean) -> FirestoreApi.Session,
) {
    private val client by lazy(client)

    // The connection stays open for as long as the room is. The server sends something at least every 30 seconds.
    private val streamingClient by lazy {
        this.client.newBuilder().callTimeout(Duration.ZERO).readTimeout(60.seconds).cache(null).build()
    }

    suspend fun userId(): String = session(false).userId

    suspend fun get(code: String): JsonObject? = send(code, "") { it.get() } as? JsonObject

    suspend fun put(code: String, path: String, value: JsonElement) {
        send(code, path) { it.put(value.toRequestBody()) }
    }

    suspend fun delete(code: String, path: String = "") {
        send(code, path) { it.delete() }
    }

    /**
     * The room as it is now, and again after each change to it. A null means that it's gone or that it can't be read
     * anymore. Ends when the server ends the connection, such as when the session it was opened with expires.
     */
    fun watch(code: String, forceRefresh: Boolean): Flow<JsonObject?> = callbackFlow {
        val request = Request.Builder()
            .url(url(code, "", session(forceRefresh)))
            .header("Accept", "text/event-stream")
            .header("Cache-Control", "no-store")
            .build()
        val call = streamingClient.newCall(request)
        launch(Dispatchers.IO) {
            call.execute().use { response ->
                if (!response.isSuccessful) throw CloudException.Http(response.code, "Room can't be watched")
                val source = response.body.source()
                var room: JsonElement = JsonNull
                var event = ""
                while (true) {
                    val line = source.readUtf8Line() ?: break
                    when {
                        line.startsWith("event:") -> event = line.substringAfter(':').trim()
                        line.startsWith("data:") -> when (event) {
                            "put", "patch" -> {
                                val change = Json.parseToJsonElement(line.substringAfter(':')) as JsonObject
                                room = room.changedBy(event, change)
                                send(room as? JsonObject)
                            }
                            "cancel" -> send(null)
                            "auth_revoked" -> break
                        }
                    }
                }
            }
            close()
        }
        awaitClose { call.cancel() }
    }

    private suspend fun send(
        code: String,
        path: String,
        method: (Request.Builder) -> Request.Builder,
    ): JsonElement {
        suspend fun send(forceRefresh: Boolean) = client.cloudCall(
            method(Request.Builder().url(url(code, path, session(forceRefresh))).header("Cache-Control", "no-store"))
                .build(),
        )
        var response = send(forceRefresh = false)
        // Also the answer to anything the rules don't allow, in which case the reason is different
        if (response.status == 401 && (response.body as? JsonObject).string("error") != "Permission denied") {
            response = send(forceRefresh = true)
        }
        if (!response.isSuccessful) throw CloudException.Http(response.status, "Room request failed")
        return response.body
    }

    // The token can only be sent as a parameter here
    private fun url(code: String, path: String, session: FirestoreApi.Session): HttpUrl =
        config.databaseUrl.toHttpUrl().newBuilder()
            .addPathSegments(listOf("rooms", code, path).filter { it.isNotEmpty() }.joinToString("/") + ".json")
            .addQueryParameter("auth", session.idToken)
            .build()
}

/** Applies a `put` or `patch` event, which has the path that changed and what's now there. */
internal fun JsonElement.changedBy(event: String, change: JsonObject): JsonElement {
    val path = change.string("path").orEmpty().split('/').filter { it.isNotEmpty() }
    val data = change["data"] ?: JsonNull
    if (event == "put") return with(path, data)
    return (data as? JsonObject).orEmpty().entries.fold(this) { result, (key, value) ->
        result.with(path + key.split('/').filter { it.isNotEmpty() }, value)
    }
}

private fun JsonElement.with(path: List<String>, value: JsonElement): JsonElement {
    if (path.isEmpty()) return value
    val children = (this as? JsonObject).orEmpty().toMutableMap()
    val child = (children[path.first()] ?: JsonNull).with(path.drop(1), value)
    if (child is JsonNull) children.remove(path.first()) else children[path.first()] = child
    return if (children.isEmpty()) JsonNull else JsonObject(children)
}

internal fun JsonObject?.child(key: String): JsonObject? = this?.get(key) as? JsonObject

internal fun JsonObject?.number(key: String): Double? = (this?.get(key) as? JsonPrimitive)?.content?.toDoubleOrNull()
