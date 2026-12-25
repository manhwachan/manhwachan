package mihon.feature.sync

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/** The session is kept as app state so it never ends up in a backup file. */
@Inject
@SingleIn(AppScope::class)
class SyncPreferences(
    preferenceStore: PreferenceStore,
) {
    val userId: Preference<String> = preferenceStore.getString(Preference.appStateKey("account_user_id"), "")
    val email: Preference<String> = preferenceStore.getString(Preference.appStateKey("account_email"), "")
    val refreshToken: Preference<String> =
        preferenceStore.getString(Preference.appStateKey("account_refresh_token"), "")

    /** The account this device's library was last synced with, kept after signing out. */
    val libraryOwner: Preference<String> =
        preferenceStore.getString(Preference.appStateKey("account_library_owner"), "")

    /** Whether an account was offered when the app was first opened. */
    val shownWelcome: Preference<Boolean> =
        preferenceStore.getBoolean(Preference.appStateKey("account_shown_welcome"), false)

    val lastSync: Preference<Long> = preferenceStore.getLong(Preference.appStateKey("account_last_sync"), 0L)
    val lastError: Preference<String> = preferenceStore.getString(Preference.appStateKey("account_last_error"), "")

    val autoSync: Preference<Boolean> = preferenceStore.getBoolean("account_auto_sync", true)

    /** The latest message that was seen in each conversation, as "person/message". */
    val seenMessages: Preference<Set<String>> =
        preferenceStore.getStringSet(Preference.appStateKey("social_seen_messages"), emptySet())

    /** How many chapters to offer to download again after first signing in on this device. */
    val offerRedownload: Preference<Int> =
        preferenceStore.getInt(Preference.appStateKey("account_offer_redownload"), 0)
}
