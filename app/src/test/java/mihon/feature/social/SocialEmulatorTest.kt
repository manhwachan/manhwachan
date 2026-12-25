package mihon.feature.social

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import mihon.feature.sync.cloud.AuthApi
import mihon.feature.sync.cloud.CloudConfig
import mihon.feature.sync.cloud.CloudException
import mihon.feature.sync.cloud.FirestoreApi
import mihon.feature.sync.cloud.RecordWrite
import mihon.feature.sync.cloud.RecordsApi
import mihon.feature.vault.ShareableReading
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.history.model.ReadChapter
import tachiyomi.domain.manga.model.MangaCover
import java.util.UUID
import kotlin.time.Clock

@Serializable
private data class Owner(val uid: String)

/** Runs against `firebase emulators:exec --only auth,firestore --project demo-mihon`, which sets the variable. */
@EnabledIfEnvironmentVariable(named = "FIRESTORE_EMULATOR_HOST", matches = ".+")
class SocialEmulatorTest {

    private val authHost = System.getenv("FIREBASE_AUTH_EMULATOR_HOST")
    private val config = CloudConfig(
        apiKey = "demo",
        projectId = "demo-mihon",
        authUrl = "http://$authHost/identitytoolkit.googleapis.com/v1",
        tokenUrl = "http://$authHost/securetoken.googleapis.com/v1",
        firestoreUrl = "http://${System.getenv("FIRESTORE_EMULATOR_HOST")}/v1",
    )
    private val client = OkHttpClient()

    /** Only found by this test, however many others left twins behind. */
    private val genre = "Genre ${UUID.randomUUID()}"

    private inner class Reader(val id: String, val records: RecordsApi, val social: Social, val handle: String)

    private suspend fun reader(
        name: String,
        genre: String = this.genre,
        change: Profile.() -> Profile = { this },
    ): Reader {
        val session = AuthApi(config) { client }.signUp("${UUID.randomUUID()}@example.com", "secret1")
        val records = RecordsApi(config, { client }) { FirestoreApi.Session(session.userId, session.idToken) }
        val reading = ShareableReading {
            listOf(
                ReadChapter(
                    title = "Read by $name",
                    genres = listOf(genre),
                    cover = MangaCover(1, 1, true, null, null),
                    readAt = Clock.System.now(),
                    readDuration = 1000,
                ),
            )
        }
        val social = Social(records, reading, { "cover" }, InMemoryPreferenceStore())
        val handle = "t" + UUID.randomUUID().toString().replace("-", "").take(15)
        social.save(Profile(name = name, handle = handle).change())
        return Reader(session.userId, records, social, handle)
    }

    private suspend fun denied(block: suspend () -> Unit) {
        val error = assertThrows<CloudException.Http> { runBlocking { block() } }
        error.status shouldBe 403
    }

    private suspend fun makeFriends(a: Reader, b: Reader) {
        a.social.befriend(b.id)
        b.social.befriend(a.id)
        a.social.relation(b.id) shouldBe Relation.FRIENDS
    }

    @Test
    fun `a private profile is seen by friends and by those who were asked, but by no one else`() =
        runBlocking<Unit> {
            val ada = reader("Ada")
            val ben = reader("Ben") { copy(showReading = true) }
            ada.social.person(ben.id) shouldBe null

            ada.social.befriend(ben.id)
            ada.social.relation(ben.id) shouldBe Relation.ASKED
            ben.social.relation(ada.id) shouldBe Relation.ASKS_ME
            ben.social.person(ada.id)?.profile?.name shouldBe "Ada"
            ada.social.person(ben.id) shouldBe null
            // Asking doesn't let anyone accept for the other
            denied {
                ada.records.commit(listOf(RecordWrite.SetFlag("friends/${Social.pair(ada.id, ben.id)}", "accepted")))
            }

            ben.social.befriend(ada.id)
            ada.social.person(ben.id)?.profile?.reading shouldBe "Read by Ben"
            val circle = ada.social.circle()
            circle.contacts.map { it.person.profile.name to it.relation }
                .shouldContainExactly("Ben" to Relation.FRIENDS)

            ben.social.unfriend(ada.id)
            ada.social.person(ben.id) shouldBe null
        }

    @Test
    fun `a photo is seen by whoever sees the profile, and can't be huge`() = runBlocking<Unit> {
        val photo = "a".repeat(Profile.PHOTO_LENGTH)
        val ada = reader("Ada") { copy(public = true, photo = photo) }
        val ben = reader("Ben")
        ben.social.person(ada.id)?.profile?.photo shouldBe photo
        ada.social.refresh()
        ada.social.load()?.profile?.photo shouldBe photo
        denied { ada.social.save(ada.social.load()!!.profile.copy(photo = photo + "a")) }

        ada.social.save(ada.social.load()!!.profile.copy(public = false))
        ben.social.person(ada.id) shouldBe null
    }

    @Test
    fun `a public profile is seen by anyone, until it's private again`() = runBlocking<Unit> {
        val ada = reader("Ada") { copy(public = true) }
        val ben = reader("Ben")
        ben.social.find("@${ada.handle.uppercase()}") shouldBe ada.id
        ben.social.person(ada.id)?.profile?.genres shouldBe listOf(genre)
        ada.social.save(ada.social.load()!!.profile.copy(public = false))
        ben.social.person(ada.id) shouldBe null
    }

    @Test
    fun `usernames are unique, and free again once given up`() = runBlocking<Unit> {
        val ada = reader("Ada")
        val ben = reader("Ben")
        val old = ada.handle
        val benProfile = ben.social.load()!!.profile
        assertThrows<CloudException.Conflict> { ben.social.save(benProfile.copy(handle = old)) }
        ada.social.save(ada.social.load()!!.profile.copy(handle = "n$old".take(20)))
        ben.social.save(benProfile.copy(handle = old))
        ada.social.find(old) shouldBe ben.id
        ada.social.delete()
        ben.social.find("n$old".take(20)) shouldBe null
        ada.social.load() shouldBe null
    }

    @Test
    fun `an account has one username, and keeps it for as long as its profile has it`() = runBlocking<Unit> {
        val ada = reader("Ada")
        val profile = ada.social.load()!!.profile
        denied { ada.records.commit(listOf(RecordWrite.Delete("handles/${ada.handle}"))) }
        // Changing it without giving up the old one
        val other = profile.copy(handle = "n${ada.handle}".take(20))
        denied {
            ada.records.commit(
                listOf(
                    RecordWrite.Set("handles/${other.handle}", Owner.serializer(), Owner(ada.id), isNew = true),
                    RecordWrite.Set("profiles/${ada.id}", Profile.serializer(), other, "updatedAt"),
                ),
            )
        }
        ada.social.save(other)
        ada.social.find(ada.handle) shouldBe null
    }

    @Test
    fun `twins compare genres that the profile doesn't show`() = runBlocking<Unit> {
        val ada = reader("Ada") { copy(public = true, twin = true, showGenres = false) }
        val ben = reader("Ben") { copy(twin = true) }
        ben.social.person(ada.id)!!.profile.genres shouldBe emptyList()
        ben.social.twins().single().person.id shouldBe ada.id
        ada.social.refresh()
        ben.social.person(ada.id)!!.profile.tags shouldBe emptyList()
    }

    @Test
    fun `nobody can change the profile, name or lists of someone else`() = runBlocking<Unit> {
        val ada = reader("Ada") { copy(public = true, twin = true) }
        val ben = reader("Ben")
        val fake = Profile(name = "Fake", handle = ada.handle, twin = true)
        denied {
            ben.records.commit(
                listOf(RecordWrite.Set("profiles/${ada.id}", Profile.serializer(), fake, "updatedAt")),
            )
        }
        denied {
            ben.records.commit(listOf(RecordWrite.Set("twins/${ada.id}", Profile.serializer(), fake, "updatedAt")))
        }
        denied { ben.records.commit(listOf(RecordWrite.Delete("handles/${ada.handle}"))) }
        denied { ben.records.commit(listOf(RecordWrite.Delete("users/${ada.id}/blocks/${ben.id}"))) }
        // Nor use a name without having it
        denied {
            ben.records.commit(
                listOf(RecordWrite.Set("profiles/${ben.id}", Profile.serializer(), fake, "updatedAt")),
            )
        }
        val long = fake.copy(handle = ben.handle, bio = "a".repeat(161))
        denied {
            ben.records.commit(
                listOf(RecordWrite.Set("profiles/${ben.id}", Profile.serializer(), long, "updatedAt")),
            )
        }
    }

    @Test
    fun `twins are only those who joined, without how to find their profile`() = runBlocking<Unit> {
        val ada = reader("Ada") { copy(twin = true) }
        val ben = reader("Ben") { copy(twin = true, dislikes = "Cliffhangers", showReading = true) }
        reader("Not joined")
        reader("Other taste", genre = "Other ${UUID.randomUUID()}") { copy(twin = true) }

        val twin = ada.social.twins().single()
        twin.person.id shouldBe ben.id
        twin.person.profile.name shouldBe "Ben"
        twin.person.profile.dislikes shouldBe "Cliffhangers"
        twin.person.profile.handle shouldBe ""
        twin.person.profile.reading shouldBe ""

        ben.social.save(ben.social.load()!!.profile.copy(twin = false))
        ada.social.twins() shouldBe emptyList()
    }

    @Test
    fun `twins say hi once and friends write freely`() = runBlocking<Unit> {
        val ada = reader("Ada") { copy(twin = true) }
        val ben = reader("Ben") { copy(twin = true) }
        val cleo = reader("Cleo")
        ada.social.send(ben.id, "Hi", isFriend = false)
        assertThrows<CloudException.Conflict> { ada.social.send(ben.id, "Hi again", isFriend = false) }
        denied { ada.social.send(ben.id, "As if we were friends", isFriend = true) }
        // Who didn't join can't write to twins, nor be written to
        denied { cleo.social.send(ben.id, "Hi", isFriend = false) }
        denied { ben.social.send(cleo.id, "Hi", isFriend = false) }
        ben.social.send(ada.id, "Hi back", isFriend = false)

        makeFriends(ada, ben)
        ada.social.send(ben.id, "One", isFriend = true)
        val latest = ben.social.latestMessage(ada.id)
        latest shouldNotBe null
        ben.social.latestMessage(ada.id) shouldBe latest
        ada.social.send(ben.id, "Two", isFriend = true)
        ben.social.latestMessage(ada.id) shouldNotBe latest
        cleo.social.latestMessage(ben.id) shouldBe null
        ben.social.messages(ada.id).map { it.text }.shouldContainExactly("Hi", "Hi back", "One", "Two")
        val conversation = ben.social.circle().conversations.single()
        conversation.last shouldBe "Two"

        // It's new to whoever got it until they saw it, and never to whoever wrote it
        val seen = setOf(seenMessage(ada.id, conversation.lastId))
        conversation.isUnread(emptySet()) shouldBe true
        conversation.isUnread(seen) shouldBe false
        ben.social.unread(emptySet()) shouldBe 1
        ben.social.unread(seen) shouldBe 0
        ada.social.unread(emptySet()) shouldBe 0

        // Only the two of them can read it
        val chat = Social.pair(ada.id, ben.id)
        denied { cleo.records.list("chats/$chat/messages", Message.serializer(), 10) }
        cleo.records.get("chats/$chat", Message.serializer()) shouldBe null
        denied { cleo.records.list("chats", Message.serializer(), 10) }
    }

    @Test
    fun `blocking ends the friendship, hides the profile and stops messages`() = runBlocking<Unit> {
        val ada = reader("Ada") { copy(public = true, twin = true) }
        val ben = reader("Ben") { copy(public = true, twin = true) }
        makeFriends(ada, ben)
        ada.social.send(ben.id, "Hello", isFriend = true)
        ada.social.block(ada.social.person(ben.id)!!)

        ben.social.person(ada.id) shouldBe null
        ben.social.relation(ada.id) shouldBe Relation.NONE
        denied { ben.social.befriend(ada.id) }
        denied { ben.social.send(ada.id, "Why", isFriend = false) }
        denied { ada.social.send(ben.id, "Hi", isFriend = false) }
        ada.social.twins() shouldBe emptyList()
        ben.social.twins() shouldBe emptyList()
        val circle = ada.social.circle()
        circle.blocked.map { it.profile.name }.shouldContainExactly("Ben")
        circle.conversations shouldBe emptyList()

        ada.social.unblock(ben.id)
        ben.social.person(ada.id) shouldNotBe null
    }

    @Test
    fun `reports can be sent, twice without error, but not read`() = runBlocking<Unit> {
        val ada = reader("Ada")
        val ben = reader("Ben")
        ada.social.report(ben.id, ReportReason.RUDE, "Said things")
        ada.social.report(ben.id, ReportReason.SPAM, "")
        ada.records.get("reports/${ada.id}_${ben.id}", Message.serializer()) shouldBe null
        denied { ben.records.list("reports", Message.serializer(), 10) }
    }

    @Test
    fun `circle works for someone new, and lists everyone who asked`() = runBlocking<Unit> {
        val ada = reader("Ada")
        ada.social.circle() shouldBe Circle()
        listOf(reader("Ben"), reader("Cleo")).forEach { it.social.befriend(ada.id) }
        ada.social.circle().contacts.map { it.person.profile.name }.shouldContainExactlyInAnyOrder("Ben", "Cleo")
    }

    @Test
    fun `friends send each other pictures, and nobody else sees them`() = runBlocking<Unit> {
        val ada = reader("Ada") { copy(twin = true) }
        val ben = reader("Ben") { copy(twin = true) }
        val cleo = reader("Cleo")
        val picture = ChatImage("a".repeat(CHAT_IMAGE_LENGTH), isAnimated = true)
        // Not to someone who only happens to like the same
        denied { ada.social.send(ben.id, "GIF", isFriend = false, image = picture) }

        makeFriends(ada, ben)
        ada.social.send(ben.id, "GIF", isFriend = true, image = picture)
        val message = ben.social.messages(ada.id).single()
        message.image shouldBe true
        ben.social.image(ada.id, message.id) shouldBe picture.data
        cleo.records.get("chats/${Social.pair(ada.id, ben.id)}/images/${message.id}", Message.serializer()) shouldBe
            null
        denied {
            ada.social.send(ben.id, "GIF", isFriend = true, image = ChatImage(picture.data + "a", isAnimated = true))
        }
    }

    @Test
    fun `the pictures of a profile are seen by whoever sees the profile`() = runBlocking<Unit> {
        val ada = reader("Ada") { copy(public = true, showSeries = true) }
        val ben = reader("Ben")
        ada.social.changeShowcase { copy(status = "Reading", banner = "a".repeat(Showcase.BANNER_LENGTH)) }
        val seen = ben.social.showcase(ada.id)!!
        seen.status shouldBe "Reading"
        seen.items().map { it.title }.shouldContainExactly("Read by Ada")
        val long = Showcase(status = "a".repeat(Showcase.STATUS_LENGTH + 1))
        denied { ada.records.commit(listOf(RecordWrite.Set("showcases/${ada.id}", Showcase.serializer(), long))) }
        denied {
            ben.records.commit(listOf(RecordWrite.Set("showcases/${ada.id}", Showcase.serializer(), Showcase())))
        }

        ada.social.save(ada.social.load()!!.profile.copy(public = false))
        ben.social.showcase(ada.id) shouldBe null
        makeFriends(ada, ben)
        ben.social.showcase(ada.id)?.status shouldBe "Reading"
        ada.social.delete()
        ada.social.showcase(ada.id) shouldBe null
    }
}
