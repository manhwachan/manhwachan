package mihon.feature.sync.cloud

/**
 * Where the account and its library are stored. The API key only identifies the Firebase project; what protects an
 * account's data is `firestore.rules`.
 */
data class CloudConfig(
    val apiKey: String,
    val projectId: String,
    /** The project's web OAuth client. Without it only email and password accounts are offered. */
    val googleClientId: String = "",
    /** The Realtime Database, for reading together. Without it that isn't offered. */
    val databaseUrl: String = "",
    val authUrl: String = "https://identitytoolkit.googleapis.com/v1",
    val tokenUrl: String = "https://securetoken.googleapis.com/v1",
    val firestoreUrl: String = "https://firestore.googleapis.com/v1",
) {
    val isConfigured: Boolean = apiKey.isNotBlank() && projectId.isNotBlank()
    val offersReadTogether: Boolean = isConfigured && databaseUrl.isNotBlank()
}
