package mihon.feature.sync.cloud

import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.network.jsonMime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody

internal class CloudResponse(val status: Int, val body: JsonElement) {
    val isSuccessful = status in 200..299

    /** Queries answer errors inside an array, everything else as a plain object. */
    private val error = (body as? JsonObject ?: (body as? JsonArray)?.firstOrNull() as? JsonObject)
        ?.get("error") as? JsonObject

    val errorMessage: String = error.string("message").orEmpty()
    val errorStatus: String = error.string("status").orEmpty()
}

internal suspend fun OkHttpClient.cloudCall(request: Request): CloudResponse = withContext(Dispatchers.IO) {
    newCall(request).await().use { response ->
        val text = response.body.string()
        val body = runCatching { Json.parseToJsonElement(text) }.getOrDefault(JsonNull)
        CloudResponse(response.code, body)
    }
}

internal fun JsonElement.toRequestBody(): RequestBody = toString().toRequestBody(jsonMime)

internal fun JsonObject?.string(key: String): String? = (this?.get(key) as? JsonPrimitive)?.contentOrNull
