package mihon.feature.together

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonPrimitive
import mihon.feature.sync.cloud.AuthApi
import mihon.feature.sync.cloud.CloudConfig
import mihon.feature.sync.cloud.CloudException
import mihon.feature.sync.cloud.FirestoreApi
import mihon.feature.sync.cloud.RoomsApi
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

/** Runs against `firebase emulators:exec --only auth,database --project demo-mihon`, which sets the variable. */
@EnabledIfEnvironmentVariable(named = "FIREBASE_DATABASE_EMULATOR_HOST", matches = ".+")
class ReadTogetherEmulatorTest {

    private val authHost = System.getenv("FIREBASE_AUTH_EMULATOR_HOST")
    private val config = CloudConfig(
        apiKey = "demo",
        projectId = "demo-mihon",
        databaseUrl = "http://${System.getenv("FIREBASE_DATABASE_EMULATOR_HOST")}/?ns=demo-mihon-default-rtdb",
        authUrl = "http://$authHost/identitytoolkit.googleapis.com/v1",
        tokenUrl = "http://$authHost/securetoken.googleapis.com/v1",
    )
    private val client = OkHttpClient()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val manga = RoomManga(1, "Source", "/manga/1", "Manga")
    private val start = RoomPosition("/chapter/1", 3, 0.25f)

    @AfterEach
    fun close() = scope.cancel()

    private inner class Reader(val api: RoomsApi) {
        val together = ReadTogether(api, scope)
    }

    private suspend fun reader(): Reader {
        val session = AuthApi(config) { client }.signUp("${UUID.randomUUID()}@example.com", "secret1")
        return Reader(RoomsApi(config, { client }) { FirestoreApi.Session(session.userId, session.idToken) })
    }

    private suspend fun ReadTogether.follows(position: RoomPosition) = withTimeout(10.seconds) {
        friendPosition.first { it?.copy(time = 0) == position }
    }

    private suspend fun denied(block: suspend () -> Unit) {
        val error = assertThrows<CloudException.Http> { runBlocking { block() } }
        error.status shouldBe 401
    }

    @Test
    fun `two people follow each other, until the host closes the room`() = runBlocking<Unit> {
        val host = reader()
        val guest = reader()
        host.together.start(manga, start)
        val code = host.together.room.value!!.code
        host.together.room.value!!.friend shouldBe Friend.WAITING

        guest.together.join(code)!!.manga shouldBe manga
        guest.together.follows(start)
        withTimeout(10.seconds) { host.together.room.first { it?.friend == Friend.HERE } }

        val byGuest = RoomPosition("/chapter/1", 4, 0.5f)
        guest.together.publish(byGuest)
        host.together.follows(byGuest)
        val byHost = RoomPosition("/chapter/2", 0, 0f)
        host.together.publish(byHost)
        guest.together.follows(byHost)

        val ended = scope.async { guest.together.ended.first() }
        delay(200)
        host.together.leave()
        withTimeout(10.seconds) { ended.await() }
        guest.together.room.value shouldBe null
    }

    @Test
    fun `a room has space for two, and nobody else can see or change it`() = runBlocking<Unit> {
        val host = reader()
        val guest = reader()
        val other = reader()
        host.together.start(manga, start)
        val code = host.together.room.value!!.code
        guest.together.join(code) shouldNotBe null
        // It starts out as waiting, which must not be taken for the guest having left further down
        withTimeout(10.seconds) { host.together.room.first { it?.friend == Friend.HERE } }

        other.together.join(code) shouldBe null
        denied { other.api.get(code) }
        denied { other.api.put(code, "at/page", JsonPrimitive(9)) }
        denied { other.api.put(code, "host", JsonPrimitive(other.api.userId())) }
        denied { other.api.delete(code) }
        // Closing is up to the host
        denied { guest.api.delete(code) }

        // Someone else can come in after the guest has left
        guest.together.leave()
        withTimeout(10.seconds) { host.together.room.first { it?.friend == Friend.WAITING } }
        other.together.join(code) shouldNotBe null
    }

    @Test
    fun `a host whose app was closed goes back in with the code`() = runBlocking<Unit> {
        val host = reader()
        val guest = reader()
        host.together.start(manga, start)
        val code = host.together.room.value!!.code
        guest.together.join(code) shouldNotBe null

        val reopened = ReadTogether(host.api, scope)
        reopened.join(code)!!.manga shouldBe manga
        withTimeout(10.seconds) { reopened.room.first { it?.friend == Friend.HERE } }
        val byHost = RoomPosition("/chapter/2", 0, 0f)
        reopened.publish(byHost)
        guest.together.follows(byHost)
    }

    @Test
    fun `moving on forgets where the friend was`() = runBlocking<Unit> {
        val host = reader()
        val guest = reader()
        host.together.start(manga, start)
        guest.together.join(host.together.room.value!!.code) shouldNotBe null
        guest.together.follows(start)

        guest.together.publish(RoomPosition("/chapter/2", 0, 0f))
        guest.together.friendPosition.value shouldBe null
    }

    @Test
    fun `a code that isn't in use opens nothing`() = runBlocking<Unit> {
        reader().together.join("ZZZZZZ") shouldBe null
    }
}
