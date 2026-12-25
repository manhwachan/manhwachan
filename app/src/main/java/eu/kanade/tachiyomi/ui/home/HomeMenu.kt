package eu.kanade.tachiyomi.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.ui.model.AccountStyle
import eu.kanade.domain.ui.model.HomeTab
import eu.kanade.presentation.components.LocalOpenMenu
import eu.kanade.presentation.components.LocalPrivateModeButton
import eu.kanade.presentation.components.PrivateModeButton
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.presentation.theme.LocalAppLayout
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import kotlinx.coroutines.launch
import mihon.feature.extensions.ImportExtensionsScreen
import mihon.feature.extensions.ShareSourcesScreen
import mihon.feature.guide.GuideScreen
import mihon.feature.recap.RecapScreen
import mihon.feature.restore.RestorePointsScreen
import mihon.feature.restore.rememberBackupPicker
import mihon.feature.sharing.ShareLibraryScreen
import mihon.feature.social.FriendsScreen
import mihon.feature.social.MessagesScreen
import mihon.feature.social.Profile
import mihon.feature.social.ProfileScreen
import mihon.feature.social.SocialViewModel
import mihon.feature.social.TwinScreen
import mihon.feature.sync.AccountScreen
import mihon.feature.sync.AccountViewModel
import mihon.feature.together.ReadTogetherScreen
import mihon.feature.vault.VaultScreen
import mihon.feature.vault.VaultViewModel
import mihon.feature.widgets.WidgetsScreen
import mihon.icons.custommaterialsymbols.CustomMaterialSymbols
import mihon.icons.custommaterialsymbols.rounded.QrCode
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.Help
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.Chat
import mihon.icons.materialsymbols.rounded.CollectionsBookmark
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Edit
import mihon.icons.materialsymbols.rounded.Explore
import mihon.icons.materialsymbols.rounded.Eyeglasses2
import mihon.icons.materialsymbols.rounded.Favorite
import mihon.icons.materialsymbols.rounded.Group
import mihon.icons.materialsymbols.rounded.Home
import mihon.icons.materialsymbols.rounded.LocalLibrary
import mihon.icons.materialsymbols.rounded.Lock
import mihon.icons.materialsymbols.rounded.MoreHoriz
import mihon.icons.materialsymbols.rounded.Newspaper
import mihon.icons.materialsymbols.rounded.Palette
import mihon.icons.materialsymbols.rounded.Person
import mihon.icons.materialsymbols.rounded.Schedule
import mihon.icons.materialsymbols.rounded.Settings
import mihon.icons.materialsymbols.rounded.Share
import mihon.icons.materialsymbols.rounded.Widgets
import mihon.icons.materialsymbols.roundedfilled.Extension
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** The side menu of the home screen, opened from the top bar of its pages. */
@Composable
fun HomeMenu(content: @Composable () -> Unit) {
    val state = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerContent = { MenuSheet(state) },
        drawerState = state,
        // Swiping sideways already changes the category or page
        gesturesEnabled = state.isOpen,
    ) {
        val navigator = LocalNavigator.currentOrThrow
        val lock = metroViewModel<VaultViewModel>().lock
        val isPrivateMode by lock.isOpen.collectAsState()
        CompositionLocalProvider(
            LocalOpenMenu provides { scope.launch { state.open() } },
            LocalPrivateModeButton provides PrivateModeButton(isPrivateMode) {
                if (isPrivateMode) lock.close() else navigator.push(VaultScreen())
            },
        ) {
            content()
        }
    }

    BackHandler(enabled = state.isOpen) { scope.launch { state.close() } }
}

@Composable
private fun MenuSheet(state: DrawerState) {
    val navigator = LocalNavigator.currentOrThrow
    val scope = rememberCoroutineScope()
    val account by metroViewModel<AccountViewModel>().status.collectAsState()
    val social = metroViewModel<SocialViewModel>()
    val unread by social.unread.collectAsState()
    LaunchedEffect(state.isOpen, account.isSignedIn) {
        if (state.isOpen && account.isSignedIn) social.loadUnread()
    }
    val open: (Screen) -> Unit = { screen ->
        scope.launch {
            // Without the animation, so that it isn't still open when coming back
            state.snapTo(DrawerValue.Closed)
            navigator.push(screen)
        }
    }

    val pickBackup = rememberBackupPicker { open(RestoreBackupScreen(it.toString(), combine = true)) }

    val profile by social.profile.collectAsState()
    val layout = LocalAppLayout.current
    val lock = metroViewModel<VaultViewModel>().lock
    val isPrivateMode by lock.isOpen.collectAsState()

    val hiddenPages = HomeTab.entries.filter { it !in layout.shownTabs && it != HomeTab.DOWNLOADS }.map { page ->
        MenuEntry(
            title = stringResource(page.name(layout.names) ?: page.titleRes),
            icon = page.icon(layout.names, isSelected = false) ?: page.menuIcon,
        ) {
            scope.launch {
                state.snapTo(DrawerValue.Closed)
                HomeScreen.openPage(page)
            }
        }
    }
    val accountEntry = MenuEntry(
        title = account.email.ifEmpty { stringResource(MR.strings.account_card_title) },
        icon = MaterialSymbols.Rounded.Person,
    ) { open(AccountScreen()) }
    val groups = listOf(
        MenuGroup(null, hiddenPages),
        MenuGroup(
            MR.strings.menu_you,
            listOfNotNull(
                // The colored header has a button for it
                accountEntry.takeIf { layout.account != AccountStyle.GRADIENT },
                entry(MR.strings.social_messages, MaterialSymbols.Rounded.Chat, unread) { open(MessagesScreen()) },
                entry(MR.strings.label_profile, MaterialSymbols.Rounded.Edit) { open(ProfileScreen()) },
                entry(MR.strings.label_friends, MaterialSymbols.Rounded.Group) { open(FriendsScreen()) },
                entry(MR.strings.label_twin, MaterialSymbols.Rounded.Favorite) { open(TwinScreen()) },
                entry(MR.strings.label_read_together, MaterialSymbols.Rounded.LocalLibrary) {
                    open(ReadTogetherScreen())
                },
                entry(MR.strings.label_recap, MaterialSymbols.RoundedFilled.PlayArrow) { open(RecapScreen()) },
            ),
        ),
        MenuGroup(
            MR.strings.label_library,
            listOfNotNull(
                entry(
                    if (isPrivateMode) MR.strings.vault_leave else MR.strings.vault,
                    MaterialSymbols.Rounded.Eyeglasses2,
                ) {
                    if (isPrivateMode) {
                        scope.launch { state.close() }
                        lock.close()
                    } else {
                        open(VaultScreen())
                    }
                },
                entry(MR.strings.vault_change_pin, MaterialSymbols.Rounded.Lock) { open(VaultScreen()) }
                    .takeIf { isPrivateMode },
                entry(MR.strings.share_library, MaterialSymbols.Rounded.Share) { open(ShareLibraryScreen()) },
                entry(MR.strings.combine_backup, MaterialSymbols.Rounded.Add) {
                    scope.launch { state.close() }
                    pickBackup()
                },
                entry(MR.strings.restore_points, MaterialSymbols.Rounded.Schedule) { open(RestorePointsScreen()) },
            ),
        ),
        MenuGroup(
            MR.strings.label_sources,
            listOf(
                entry(MR.strings.import_extensions, MaterialSymbols.RoundedFilled.Extension) {
                    open(ImportExtensionsScreen())
                },
                entry(MR.strings.sources_share, CustomMaterialSymbols.Rounded.QrCode) { open(ShareSourcesScreen()) },
            ),
        ),
        MenuGroup(
            MR.strings.menu_app,
            listOf(
                entry(MR.strings.menu_look, MaterialSymbols.Rounded.Palette) {
                    open(SettingsScreen(SettingsScreen.Destination.Appearance))
                },
                entry(MR.strings.widgets, MaterialSymbols.Rounded.Widgets) { open(WidgetsScreen()) },
                entry(MR.strings.label_download_queue, MaterialSymbols.Rounded.Download) { open(DownloadQueueScreen) },
                entry(MR.strings.guide, MaterialSymbols.AutoMirroredRounded.Help) { open(GuideScreen()) },
                entry(MR.strings.label_settings, MaterialSymbols.Rounded.Settings) { open(SettingsScreen()) },
            ),
        ),
    )

    ModalDrawerSheet(
        drawerState = state,
        modifier = Modifier.width(304.dp),
        // The colored header goes behind the status bar
        windowInsets = if (layout.account == AccountStyle.LIST) {
            DrawerDefaults.windowInsets
        } else {
            DrawerDefaults.windowInsets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Start)
        },
    ) {
        MenuContent(
            layout = layout,
            profile = profile?.profile ?: Profile(),
            account = accountEntry,
            groups = groups.filter { it.entries.isNotEmpty() },
            onClickProfile = { open(ProfileScreen()) },
        )
    }
}

/** For the layouts that leave the names and icons to Mihon. */
private val HomeTab.menuIcon: ImageVector
    get() = when (this) {
        HomeTab.HOME -> MaterialSymbols.Rounded.Home
        HomeTab.LIBRARY -> MaterialSymbols.Rounded.CollectionsBookmark
        HomeTab.UPDATES -> MaterialSymbols.Rounded.Newspaper
        HomeTab.HISTORY -> MaterialSymbols.Rounded.Schedule
        HomeTab.BROWSE -> MaterialSymbols.Rounded.Explore
        HomeTab.DOWNLOADS -> MaterialSymbols.Rounded.Download
        HomeTab.MORE -> MaterialSymbols.Rounded.MoreHoriz
    }

@Composable
private fun entry(title: StringResource, icon: ImageVector, count: Int = 0, onClick: () -> Unit) =
    MenuEntry(stringResource(title), icon, count, onClick)
