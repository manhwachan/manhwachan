package mihon.feature.sync.cloud

import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import java.util.UUID

/** Runs against `firebase emulators:exec --only auth,firestore --project demo-mihon`, which sets the variable. */
@EnabledIfEnvironmentVariable(named = "FIRESTORE_EMULATOR_HOST", matches = ".+")
class FirebaseEmulatorTest {

    private val authHost = System.getenv("FIREBASE_AUTH_EMULATOR_HOST")
    private val config = CloudConfig(
        apiKey = "demo",
        projectId = "demo-mihon",
        authUrl = "http://$authHost/identitytoolkit.googleapis.com/v1",
        tokenUrl = "http://$authHost/securetoken.googleapis.com/v1",
        firestoreUrl = "http://${System.getenv("FIRESTORE_EMULATOR_HOST")}/v1",
    )
    private val client = OkHttpClient()
    private val auth = AuthApi(config) { client }

    private fun newEmail() = "${UUID.randomUUID()}@example.com"

    private fun firestore(session: AuthSession, userId: String = session.userId) =
        FirestoreApi(config, { client }) { FirestoreApi.Session(userId, session.idToken) }

    private suspend fun FirestoreApi.all(since: String? = null): List<CloudDocument> =
        buildList { changes("manga", since) { addAll(it) } }

    private fun write(id: String, text: String, replaces: String? = null) =
        CloudWrite("manga", id, text.encodeToByteArray(), replaces)

    @Test
    fun `sign up, sign in and refresh give the same account`() = runBlocking<Unit> {
        val email = newEmail()
        val created = auth.signUp(email, "secret1")
        val signedIn = auth.signIn(email, "secret1")
        signedIn.userId shouldBe created.userId
        auth.refresh(signedIn.refreshToken).userId shouldBe created.userId
        auth.sendPasswordReset(email)
    }

    @Test
    fun `google accounts sign in, and come back to the same account`() = runBlocking<Unit> {
        // The emulator takes unsigned tokens
        val email = newEmail()
        val token = """{"sub":"${UUID.randomUUID()}","email":"$email","email_verified":true}"""
        val first = auth.signInWithGoogle(token)
        first.email shouldBe email
        auth.signInWithGoogle(token).userId shouldBe first.userId
        firestore(first).commit(listOf(write("a", "one"))).size shouldBe 1
        assertThrows<CloudException.Auth> { auth.signInWithGoogle("nonsense") }
    }

    @Test
    fun `auth errors are recognized`() = runBlocking<Unit> {
        val email = newEmail()
        auth.signUp(email, "secret1")
        assertThrows<CloudException.Auth> { auth.signUp(email, "secret1") }.code shouldBe "EMAIL_EXISTS"
        assertThrows<CloudException.Auth> { auth.signUp(newEmail(), "abc") }.code shouldBe "WEAK_PASSWORD"
        assertThrows<CloudException.Auth> { auth.signIn(email, "wrong12") }
    }

    @Test
    fun `another device gets what was stored, and later only what changed`() = runBlocking<Unit> {
        val email = newEmail()
        val first = firestore(auth.signUp(email, "secret1"))
        val second = firestore(auth.signIn(email, "secret1"))

        first.commit(listOf(write("a", "one"), write("b", "two"))).size shouldBe 2
        val stored = second.all()
        stored.map { it.id to it.payload.decodeToString() } shouldContainExactlyInAnyOrder
            listOf("a" to "one", "b" to "two")

        val a = stored.first { it.id == "a" }
        val newTime = first.commit(listOf(write("a", "three", a.updateTime))).single()
        val changed = second.all(since = stored.last().changedAt).filter {
            it.updateTime !in
                stored.map { it.updateTime }
        }
        changed.single().payload.decodeToString() shouldBe "three"
        changed.single().updateTime shouldBe newTime
        second.get("manga", "a")!!.updateTime shouldBe newTime
        second.get("manga", "missing") shouldBe null
    }

    @Test
    fun `a device that is behind can't overwrite newer data`() = runBlocking<Unit> {
        val firestore = firestore(auth.signUp(newEmail(), "secret1"))
        val time = firestore.commit(listOf(write("a", "one"))).single()
        firestore.commit(listOf(write("a", "two", time)))

        assertThrows<CloudException.Conflict> { firestore.commit(listOf(write("c", "x"), write("a", "old", time))) }
        assertThrows<CloudException.Conflict> { firestore.commit(listOf(write("a", "new"))) }
        assertThrows<CloudException.Conflict> { firestore.commit(listOf(write("gone", "x", time))) }
        firestore.get("manga", "a")!!.payload.decodeToString() shouldBe "two"
        firestore.get("manga", "c") shouldBe null
    }

    @Test
    fun `large libraries come in pages without gaps or repeats`() = runBlocking<Unit> {
        val firestore = firestore(auth.signUp(newEmail(), "secret1"))
        val ids = List(250) { "m%03d".format(it) }
        // Each commit gives all its documents the same time, so pages also split between equal ones
        ids.chunked(125).forEach { chunk -> firestore.commit(chunk.map { write(it, it) }) }
        val read = firestore.all().map { it.id }
        read.size shouldBe 250
        read.toSet() shouldBe ids.toSet()
    }

    @Test
    fun `accounts can't reach each other's library`() = runBlocking<Unit> {
        val owner = auth.signUp(newEmail(), "secret1")
        val other = auth.signUp(newEmail(), "secret1")
        firestore(owner).commit(listOf(write("a", "private")))

        val intruder = firestore(other, userId = owner.userId)
        assertThrows<CloudException.Http> { intruder.all() }.status shouldBe 403
        assertThrows<CloudException.Http> { intruder.get("manga", "a") }.status shouldBe 403
        assertThrows<CloudException.Http> { intruder.commit(listOf(write("b", "x"))) }.status shouldBe 403
    }
}
