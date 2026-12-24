package mihon.feature.sync.cloud

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString

/**
 * A stored document. [updateTime] identifies this exact version of it, and [changedAt] is what [FirestoreApi.changes]
 * orders by.
 */
class CloudDocument(
    val id: String,
    val payload: ByteArray,
    val updateTime: String,
    val changedAt: String,
)

/** A document to store. It's only written over the version in [replaces], or if it's new when that is null. */
class CloudWrite(
    val collection: String,
    val id: String,
    val payload: ByteArray,
    val replaces: String?,
)

/** The signed in user's documents in Firestore, over its REST API. */
class FirestoreApi(
    private val config: CloudConfig,
    client: () -> OkHttpClient,
    private val session: suspend (forceRefresh: Boolean) -> Session,
) {
    class Session(val userId: String, val idToken: String)

    private val client by lazy(client)
    private val database = "projects/${config.projectId}/databases/(default)"

    /** Every document changed at or after [since], oldest change first, passed on a page at a time. */
    suspend fun changes(collection: String, since: String?, onPage: suspend (List<CloudDocument>) -> Unit) {
        var last: CloudDocument? = null
        while (true) {
            val response = authorized { userId ->
                query(userId, collection, since, last)
            }
            val page = (response.orThrow() as? JsonArray).orEmpty()
                .mapNotNull { ((it as? JsonObject)?.get("document") as? JsonObject)?.toDocument() }
            if (page.isNotEmpty()) onPage(page)
            if (page.size < PAGE_SIZE) return
            last = page.last()
        }
    }

    suspend fun get(collection: String, id: String): CloudDocument? {
        val response = authorized { userId ->
            Request.Builder().url("${config.firestoreUrl}/${documentName(userId, collection, id)}").get()
        }
        if (response.status == 404) return null
        return (response.orThrow() as JsonObject).toDocument()
    }

    /**
     * Stores all of [writes] or none of them, and returns the new update time of each.
     *
     * @throws CloudException.Conflict if any of them isn't the version the write replaces anymore.
     */
    suspend fun commit(writes: List<CloudWrite>): List<String> {
        if (writes.isEmpty()) return emptyList()
        val response = authorized { userId ->
            val body = buildJsonObject {
                putJsonArray("writes") {
                    writes.forEach { write ->
                        addJsonObject {
                            putJsonObject("update") {
                                put("name", documentName(userId, write.collection, write.id))
                                putJsonObject("fields") {
                                    putJsonObject("payload") {
                                        put("bytesValue", write.payload.toByteString().base64())
                                    }
                                }
                            }
                            putJsonArray("updateTransforms") {
                                addJsonObject {
                                    put("fieldPath", "changedAt")
                                    put("setToServerValue", "REQUEST_TIME")
                                }
                            }
                            putJsonObject("currentDocument") {
                                if (write.replaces == null) put("exists", false) else put("updateTime", write.replaces)
                            }
                        }
                    }
                }
            }
            Request.Builder().url("${config.firestoreUrl}/$database/documents:commit").post(body.toRequestBody())
        }
        if (response.errorStatus in CONFLICTS) throw CloudException.Conflict()
        return ((response.orThrow() as JsonObject)["writeResults"] as JsonArray)
            .map { (it as JsonObject).string("updateTime").orEmpty() }
    }

    private fun query(userId: String, collection: String, since: String?, after: CloudDocument?): Request.Builder {
        val body = buildJsonObject {
            putJsonObject("structuredQuery") {
                putJsonArray("from") { addJsonObject { put("collectionId", collection) } }
                if (since != null) {
                    putJsonObject("where") {
                        putJsonObject("fieldFilter") {
                            putJsonObject("field") { put("fieldPath", "changedAt") }
                            put("op", "GREATER_THAN_OR_EQUAL")
                            putJsonObject("value") { put("timestampValue", since) }
                        }
                    }
                }
                putJsonArray("orderBy") {
                    listOf("changedAt", "__name__").forEach { path ->
                        addJsonObject {
                            putJsonObject("field") { put("fieldPath", path) }
                            put("direction", "ASCENDING")
                        }
                    }
                }
                if (after != null) {
                    putJsonObject("startAt") {
                        putJsonArray("values") {
                            addJsonObject { put("timestampValue", after.changedAt) }
                            addJsonObject { put("referenceValue", documentName(userId, collection, after.id)) }
                        }
                        put("before", false)
                    }
                }
                put("limit", PAGE_SIZE)
            }
        }
        return Request.Builder()
            .url("${config.firestoreUrl}/$database/documents/users/$userId:runQuery")
            .post(body.toRequestBody())
    }

    private suspend fun authorized(request: (userId: String) -> Request.Builder): CloudResponse {
        suspend fun send(forceRefresh: Boolean): CloudResponse {
            val session = session(forceRefresh)
            return client.cloudCall(
                request(session.userId)
                    .header("Authorization", "Bearer ${session.idToken}")
                    .header("Cache-Control", "no-store")
                    .build(),
            )
        }
        val response = send(forceRefresh = false)
        return if (response.status == 401) send(forceRefresh = true) else response
    }

    private fun documentName(userId: String, collection: String, id: String) =
        "$database/documents/users/$userId/$collection/$id"

    private fun CloudResponse.orThrow() =
        if (isSuccessful) body else throw CloudException.Http(status, errorMessage)

    private fun JsonObject.toDocument(): CloudDocument? {
        val fields = get("fields") as? JsonObject
        val payload = (fields?.get("payload") as? JsonObject).string("bytesValue")?.decodeBase64() ?: return null
        return CloudDocument(
            id = string("name").orEmpty().substringAfterLast('/'),
            payload = payload.toByteArray(),
            updateTime = string("updateTime").orEmpty(),
            changedAt = (fields?.get("changedAt") as? JsonObject).string("timestampValue") ?: return null,
        )
    }

    private companion object {
        const val PAGE_SIZE = 100
        val CONFLICTS = setOf("FAILED_PRECONDITION", "ALREADY_EXISTS", "ABORTED", "NOT_FOUND")
    }
}
