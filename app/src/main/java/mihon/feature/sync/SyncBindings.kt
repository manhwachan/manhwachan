package mihon.feature.sync

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.network.NetworkHelper
import mihon.feature.sync.cloud.AuthApi
import mihon.feature.sync.cloud.CloudConfig
import mihon.feature.sync.cloud.FirestoreApi
import mihon.feature.sync.cloud.RecordsApi
import mihon.feature.sync.cloud.RoomsApi

@BindingContainer
object SyncBindings {

    @Provides
    @SingleIn(AppScope::class)
    fun providesCloudConfig(): CloudConfig = CloudConfig(
        apiKey = BuildConfig.FIREBASE_API_KEY,
        projectId = BuildConfig.FIREBASE_PROJECT_ID,
        googleClientId = BuildConfig.GOOGLE_CLIENT_ID,
        databaseUrl = BuildConfig.FIREBASE_DATABASE_URL,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun providesAuthApi(config: CloudConfig, networkHelper: NetworkHelper): AuthApi =
        AuthApi(config) { networkHelper.client }

    @Provides
    @SingleIn(AppScope::class)
    fun providesFirestoreApi(
        config: CloudConfig,
        networkHelper: NetworkHelper,
        accountManager: AccountManager,
    ): FirestoreApi = FirestoreApi(config, { networkHelper.client }, accountManager::session)

    @Provides
    @SingleIn(AppScope::class)
    fun providesRoomsApi(
        config: CloudConfig,
        networkHelper: NetworkHelper,
        accountManager: AccountManager,
    ): RoomsApi = RoomsApi(config, { networkHelper.client }, accountManager::session)

    @Provides
    @SingleIn(AppScope::class)
    fun providesRecordsApi(
        config: CloudConfig,
        networkHelper: NetworkHelper,
        accountManager: AccountManager,
    ): RecordsApi = RecordsApi(config, { networkHelper.client }, accountManager::session)
}
