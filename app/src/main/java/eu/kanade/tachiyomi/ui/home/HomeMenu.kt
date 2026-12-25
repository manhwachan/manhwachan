package eu.kanade.tachiyomi.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.domain.ui.model.HomeTab
import eu.kanade.presentation.components.LocalOpenMenu
import eu.kanade.presentation.components.LocalPrivateModeButton
import eu.kanade.presentation.components.PrivateModeButton
import eu.kanade.presentation.more.AppLogo
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.presentation.theme.LocalAppLayout
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import kotlinx.coroutines.launch
import mihon.feature.recap.RecapScreen
import mihon.feature.restore.RestorePointsScreen
import mihon.feature.restore.rememberBackupPicker
import mihon.feature.sharing.ShareLibraryScreen
import mihon.feature.social.FriendsScreen
import mihon.feature.social.MessagesScreen
import mihon.feature.social.ProfileScreen
import mihon.feature.social.SocialViewModel
import mihon.feature.social.TwinScreen
import mihon.feature.sync.AccountScreen
import mihon.feature.sync.AccountViewModel
import mihon.feature.together.ReadTogetherScreen
import mihon.feature.vault.VaultScreen
import mihon.feature.vault.VaultViewModel
import mihon.feature.widgets.WidgetsScreen
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.Chat
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Edit
import mihon.icons.materialsymbols.rounded.Eyeglasses2
import mihon.icons.materialsymbols.rounded.Favorite
import mihon.icons.materialsymbols.rounded.Group
import mihon.icons.materialsymbols.rounded.Home
import mihon.icons.materialsymbols.rounded.LocalLibrary
import mihon.icons.materialsymbols.rounded.Lock
import mihon.icons.materialsymbols.rounded.Palette
import mihon.icons.materialsymbols.rounded.Person
import mihon.icons.materialsymbols.rounded.Schedule
import mihon.icons.materialsymbols.rounded.Settings
import mihon.icons.materialsymbols.rounded.Share
import mihon.icons.materialsymbols.rounded.Widgets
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

    ModalDrawerSheet(drawerState = state, modifier = Modifier.width(304.dp)) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            AppLogo(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 24.dp)
                    .width(176.dp),
            )
            if (HomeTab.HOME !in LocalAppLayout.current.shownTabs) {
                MenuItem(stringResource(MR.strings.label_home), MaterialSymbols.Rounded.Home) {
                    scope.launch {
                        state.snapTo(DrawerValue.Closed)
                        HomeScreen.openPage(HomeTab.HOME)
                    }
                }
            }
            MenuItem(
                title = account.email.ifEmpty { stringResource(MR.strings.account_card_title) },
                icon = MaterialSymbols.Rounded.Person,
                onClick = { open(AccountScreen()) },
            )
            MenuItem(
                title = stringResource(MR.strings.social_messages),
                icon = MaterialSymbols.Rounded.Chat,
                count = unread,
                onClick = { open(MessagesScreen()) },
            )
            MenuDivider()
            MenuItem(stringResource(MR.strings.label_profile), MaterialSymbols.Rounded.Edit) { open(ProfileScreen()) }
            MenuItem(stringResource(MR.strings.label_friends), MaterialSymbols.Rounded.Group) { open(FriendsScreen()) }
            MenuItem(stringResource(MR.strings.label_twin), MaterialSymbols.Rounded.Favorite) { open(TwinScreen()) }
            MenuItem(stringResource(MR.strings.label_read_together), MaterialSymbols.Rounded.LocalLibrary) {
                open(ReadTogetherScreen())
            }
            MenuItem(stringResource(MR.strings.label_recap), MaterialSymbols.RoundedFilled.PlayArrow) {
                open(RecapScreen())
            }
            MenuDivider()
            MenuItem(stringResource(MR.strings.share_library), MaterialSymbols.Rounded.Share) {
                open(ShareLibraryScreen())
            }
            val lock = metroViewModel<VaultViewModel>().lock
            val isPrivateMode by lock.isOpen.collectAsState()
            if (isPrivateMode) {
                MenuItem(stringResource(MR.strings.vault_leave), MaterialSymbols.Rounded.Eyeglasses2) {
                    scope.launch { state.close() }
                    lock.close()
                }
                MenuItem(stringResource(MR.strings.vault_change_pin), MaterialSymbols.Rounded.Lock) {
                    open(VaultScreen())
                }
            } else {
                MenuItem(stringResource(MR.strings.vault), MaterialSymbols.Rounded.Eyeglasses2) { open(VaultScreen()) }
            }
            MenuItem(stringResource(MR.strings.combine_backup), MaterialSymbols.Rounded.Add) {
                scope.launch { state.close() }
                pickBackup()
            }
            MenuItem(stringResource(MR.strings.restore_points), MaterialSymbols.Rounded.Schedule) {
                open(RestorePointsScreen())
            }
            MenuDivider()
            MenuItem(stringResource(MR.strings.menu_look), MaterialSymbols.Rounded.Palette) {
                open(SettingsScreen(SettingsScreen.Destination.Appearance))
            }
            MenuItem(stringResource(MR.strings.widgets), MaterialSymbols.Rounded.Widgets) { open(WidgetsScreen()) }
            MenuItem(stringResource(MR.strings.label_download_queue), MaterialSymbols.Rounded.Download) {
                open(DownloadQueueScreen)
            }
            MenuItem(stringResource(MR.strings.label_settings), MaterialSymbols.Rounded.Settings) {
                open(SettingsScreen())
            }
        }
    }
}

@Composable
internal fun MenuItem(title: String, icon: ImageVector, count: Int = 0, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        selected = false,
        onClick = onClick,
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
        icon = { Icon(icon, contentDescription = null) },
        badge = if (count > 0) {
            { Badge(containerColor = MaterialTheme.colorScheme.primary) { Text(count.toString()) } }
        } else {
            null
        },
    )
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
}
