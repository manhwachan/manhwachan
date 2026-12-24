package mihon.feature.sync.cloud

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder

class AuthSession(
    val userId: String,
    val email: String?,
    val idToken: String,
    val refreshToken: String,
    val expiresInSeconds: Long,
)

/** Firebase accounts, over their REST API. */
class AuthApi(
    private val config: CloudConfig,
    client: () -> OkHttpClient,
) {
    private val client by lazy(client)

    suspend fun signUp(email: String, password: String): AuthSession =
        post("signUp") { credentials(email, password) }.toSession()

    suspend fun signIn(email: String, password: String): AuthSession =
        post("signInWithPassword") { credentials(email, password) }.toSession()

    /** Signs in with an ID token from Google, creating the account the first time. */
    suspend fun signInWithGoogle(googleIdToken: String): AuthSession {
        val body = post("signInWithIdp") {
            put("postBody", "providerId=google.com&id_token=${URLEncoder.encode(googleIdToken, "UTF-8")}")
            put("requestUri", "http://localhost")
            put("returnSecureToken", true)
        }
        // The address belongs to an account that Google can't vouch for, so there's no session in the response
        if (body.string("needConfirmation") == "true") throw CloudException.Auth("EMAIL_EXISTS")
        return body.toSession()
    }

    suspend fun sendPasswordReset(email: String) {
        post("sendOobCode") {
            put("requestType", "PASSWORD_RESET")
            put("email", email)
        }
    }

    suspend fun refresh(refreshToken: String): AuthSession {
        val url = "${config.tokenUrl}/token".toHttpUrl().newBuilder().addQueryParameter("key", config.apiKey).build()
        val form = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("refresh_token", refreshToken)
            .build()
        val body = client.cloudCall(Request.Builder().url(url).post(form).build()).orThrow()
        return AuthSession(
            userId = body.required("user_id"),
            email = null,
            idToken = body.required("id_token"),
            refreshToken = body.required("refresh_token"),
            expiresInSeconds = body.string("expires_in")?.toLongOrNull() ?: DEFAULT_EXPIRY,
        )
    }

    private suspend fun post(action: String, block: JsonObjectBuilder.() -> Unit): JsonObject {
        val url = "${config.authUrl}/accounts:$action".toHttpUrl()
            .newBuilder()
            .addQueryParameter("key", config.apiKey)
            .build()
        val request = Request.Builder().url(url).post(buildJsonObject(block).toRequestBody()).build()
        return client.cloudCall(request).orThrow()
    }

    private fun JsonObjectBuilder.credentials(email: String, password: String) {
        put("email", email)
        put("password", password)
        put("returnSecureToken", true)
    }

    private fun CloudResponse.orThrow(): JsonObject {
        if (isSuccessful) return body as? JsonObject ?: throw CloudException.Http(status, "Unexpected response")
        // "WEAK_PASSWORD : Password should be at least 6 characters"
        val code = errorMessage.substringBefore(" ")
        if (status in 400..499 && code.matches(AUTH_CODE)) throw CloudException.Auth(code)
        throw CloudException.Http(status, errorMessage)
    }

    private fun JsonObject.toSession() = AuthSession(
        userId = required("localId"),
        email = string("email"),
        idToken = required("idToken"),
        refreshToken = required("refreshToken"),
        expiresInSeconds = string("expiresIn")?.toLongOrNull() ?: DEFAULT_EXPIRY,
    )

    private fun JsonObject.required(key: String) =
        string(key) ?: throw CloudException.Http(200, "Missing $key in response")

    private companion object {
        const val DEFAULT_EXPIRY = 3600L
        val AUTH_CODE = "[A-Z][A-Z_]+".toRegex()
    }
}
