package mihon.feature.sync.cloud

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request

class CloudRecord<T>(val id: String, val value: T)

/** A change to the record at [path]. */
sealed interface RecordWrite {
    val path: String

    /**
     * @param serverTime the field that gets the time at which the record is stored.
     * @param isNew fails the whole commit with a [CloudException.Conflict] if there is such a record already.
     */
    class Set<T>(
        override val path: String,
        val serializer: KSerializer<T>,
        val value: T,
        val serverTime: String? = null,
        val isNew: Boolean = false,
    ) : RecordWrite

    /** Turns the one [field] on and leaves the rest of the record as it is. */
    class SetFlag(override val path: String, val field: String) : RecordWrite

    class Delete(override val path: String) : RecordWrite
}

/** The records that accounts share with each other. `firestore.rules` decides who can reach which. */
class RecordsApi(
    private val config: CloudConfig,
    client: () -> OkHttpClient,
    private val session: suspend (forceRefresh: Boolean) -> FirestoreApi.Session,
) {
    private val client by lazy(client)
    private val database = "projects/${config.projectId}/databases/(default)"

    suspend fun userId(): String = session(false).userId

    /** Returns null both when there is no such record and when this account isn't allowed to see it. */
    suspend fun <T> get(path: String, serializer: KSerializer<T>): CloudRecord<T>? {
        val response = authorized(Request.Builder().url("${config.firestoreUrl}/$database/documents/$path").get())
        if (response.status == 404 || response.status == 403) return null
        return (response.orThrow() as JsonObject).toRecord(serializer)
    }

    /**
     * @param containsAny the list field to search in, and what has to be in it.
     * @param newestBy the time field to order by, latest first.
     */
    suspend fun <T> list(
        path: String,
        serializer: KSerializer<T>,
        limit: Int,
        containsAny: Pair<String, List<String>>? = null,
        newestBy: String? = null,
    ): List<CloudRecord<T>> {
        val body = buildJsonObject {
            putJsonObject("structuredQuery") {
                putJsonArray("from") { addJsonObject { put("collectionId", path.substringAfterLast('/')) } }
                containsAny?.let { (field, values) ->
                    putJsonObject("where") {
                        putJsonObject("fieldFilter") {
                            putJsonObject("field") { put("fieldPath", field) }
                            put("op", if (values.size == 1) "ARRAY_CONTAINS" else "ARRAY_CONTAINS_ANY")
                            val value = if (values.size == 1) {
                                JsonPrimitive(values.single())
                            } else {
                                JsonArray(values.map(::JsonPrimitive))
                            }
                            put("value", value.toFirestore())
                        }
                    }
                }
                newestBy?.let { field ->
                    putJsonArray("orderBy") {
                        addJsonObject {
                            putJsonObject("field") { put("fieldPath", field) }
                            put("direction", "DESCENDING")
                        }
                    }
                }
                put("limit", limit)
            }
        }
        val parent = path.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "/$it" }
        val request = Request.Builder()
            .url("${config.firestoreUrl}/$database/documents$parent:runQuery")
            .post(body.toRequestBody())
        return (authorized(request).orThrow() as? JsonArray).orEmpty()
            .mapNotNull { ((it as? JsonObject)?.get("document") as? JsonObject)?.toRecord(serializer) }
    }

    /** Makes all of [writes] or none of them. */
    suspend fun commit(writes: List<RecordWrite>) {
        val body = buildJsonObject {
            putJsonArray("writes") { writes.forEach { add(it.toJson()) } }
        }
        val request = Request.Builder()
            .url("${config.firestoreUrl}/$database/documents:commit")
            .post(body.toRequestBody())
        val response = authorized(request)
        if (response.errorStatus == "ALREADY_EXISTS" || response.errorStatus == "FAILED_PRECONDITION") {
            throw CloudException.Conflict()
        }
        response.orThrow()
    }

    private fun RecordWrite.toJson(): JsonObject = buildJsonObject {
        val name = "$database/documents/$path"
        when (val write = this@toJson) {
            is RecordWrite.Delete -> put("delete", name)
            is RecordWrite.SetFlag -> {
                putJsonObject("update") {
                    put("name", name)
                    put("fields", JsonObject(mapOf(write.field to JsonPrimitive(true).toFirestore())))
                }
                putJsonObject("updateMask") { putJsonArray("fieldPaths") { add(JsonPrimitive(write.field)) } }
                putJsonObject("currentDocument") { put("exists", true) }
            }
            is RecordWrite.Set<*> -> {
                putJsonObject("update") {
                    put("name", name)
                    put("fields", write.fields())
                }
                write.serverTime?.let { field ->
                    putJsonArray("updateTransforms") {
                        addJsonObject {
                            put("fieldPath", field)
                            put("setToServerValue", "REQUEST_TIME")
                        }
                    }
                }
                if (write.isNew) putJsonObject("currentDocument") { put("exists", false) }
            }
        }
    }

    private fun <T> RecordWrite.Set<T>.fields(): JsonObject {
        val fields = json.encodeToJsonElement(serializer, value).jsonObject
        return JsonObject((fields - setOfNotNull(serverTime)).mapValues { it.value.toFirestore() })
    }

    private suspend fun authorized(request: Request.Builder): CloudResponse {
        suspend fun send(forceRefresh: Boolean) = client.cloudCall(
            request
                .header("Authorization", "Bearer ${session(forceRefresh).idToken}")
                .header("Cache-Control", "no-store")
                .build(),
        )
        val response = send(forceRefresh = false)
        return if (response.status == 401) send(forceRefresh = true) else response
    }

    private fun CloudResponse.orThrow() =
        if (isSuccessful) body else throw CloudException.Http(status, errorMessage)

    private fun <T> JsonObject.toRecord(serializer: KSerializer<T>): CloudRecord<T>? {
        val fields = JsonObject((get("fields") as? JsonObject).orEmpty().mapValues { it.value.fromFirestore() })
        val value = try {
            json.decodeFromJsonElement(serializer, fields)
        } catch (_: IllegalArgumentException) {
            return null
        }
        return CloudRecord(string("name").orEmpty().substringAfterLast('/'), value)
    }

    private companion object {
        val json = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
            coerceInputValues = true
        }
    }
}

/** Firestore wraps every value in an object that names its type. */
internal fun JsonElement.toFirestore(): JsonObject = buildJsonObject {
    when (val value = this@toFirestore) {
        is JsonNull -> put("nullValue", JsonNull)
        is JsonArray -> putJsonObject("arrayValue") { put("values", JsonArray(value.map { it.toFirestore() })) }
        is JsonObject ->
            putJsonObject("mapValue") { put("fields", JsonObject(value.mapValues { it.value.toFirestore() })) }
        is JsonPrimitive -> when {
            value.isString -> put("stringValue", value.content)
            value.content == "true" || value.content == "false" -> put("booleanValue", value.content == "true")
            value.longOrNull != null -> put("integerValue", value.content)
            else -> put("doubleValue", value)
        }
    }
}

internal fun JsonElement.fromFirestore(): JsonElement {
    val (type, value) = (this as? JsonObject)?.entries?.firstOrNull() ?: return JsonNull
    return when (type) {
        "arrayValue" ->
            JsonArray(((value as? JsonObject)?.get("values") as? JsonArray).orEmpty().map { it.fromFirestore() })
        "mapValue" ->
            JsonObject(
                ((value as? JsonObject)?.get("fields") as? JsonObject).orEmpty().mapValues {
                    it.value.fromFirestore()
                },
            )
        "integerValue" -> JsonPrimitive((value as? JsonPrimitive)?.contentOrNull?.toLongOrNull())
        else -> value
    }
}
