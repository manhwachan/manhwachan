package eu.kanade.presentation.more

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.model.AccountStyle
import eu.kanade.domain.ui.model.HomeTab
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.theme.LocalAppLayout
import eu.kanade.tachiyomi.ui.more.DownloadQueueState
import mihon.feature.social.Profile
import mihon.feature.sync.AccountStatus
import mihon.feature.sync.syncStatusText
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.automirroredrounded.Help
import mihon.icons.materialsymbols.automirroredrounded.Label
import mihon.icons.materialsymbols.rounded.CloudOff
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Edit
import mihon.icons.materialsymbols.rounded.Eyeglasses2
import mihon.icons.materialsymbols.rounded.Favorite
import mihon.icons.materialsymbols.rounded.Group
import mihon.icons.materialsymbols.rounded.Info
import mihon.icons.materialsymbols.rounded.LocalLibrary
import mihon.icons.materialsymbols.rounded.Person
import mihon.icons.materialsymbols.rounded.QueryStats
import mihon.icons.materialsymbols.rounded.Settings
import mihon.icons.materialsymbols.rounded.Storage
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.core.common.Constants
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun MoreScreen(
    accountStatus: AccountStatus,
    profile: Profile,
    hiddenPages: List<HomeTab>,
    onOpenPage: (HomeTab) -> Unit,
    onClickAccount: () -> Unit,
    onClickProfile: () -> Unit,
    onClickFriends: () -> Unit,
    onClickTwin: () -> Unit,
    downloadQueueStateProvider: () -> DownloadQueueState,
    downloadedOnly: Boolean,
    onDownloadedOnlyChange: (Boolean) -> Unit,
    incognitoMode: Boolean,
    onIncognitoModeChange: (Boolean) -> Unit,
    onClickDownloadQueue: () -> Unit,
    onClickCategories: () -> Unit,
    onClickRecap: () -> Unit,
    onClickReadTogether: () -> Unit,
    onClickStats: () -> Unit,
    onClickDataAndStorage: () -> Unit,
    onClickSettings: () -> Unit,
    onClickAbout: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val style = LocalAppLayout.current.account

    Scaffold { contentPadding ->
        ScrollbarLazyColumn(
            contentPadding = if (style == AccountStyle.LIST) {
                contentPadding
            } else {
                // The header goes behind the status bar
                PaddingValues(bottom = contentPadding.calculateBottomPadding())
            },
        ) {
            val account = accountStatus.email
            when (style) {
                AccountStyle.LIST -> {
                    item {
                        LogoHeader(
                            iconPadding = PaddingValues(vertical = 32.dp),
                        )
                    }
                    item {
                        MoreItem(
                            title = accountStatus.email.ifEmpty { stringResource(MR.strings.account_card_title) },
                            subtitle = if (accountStatus.isSignedIn) {
                                syncStatusText(accountStatus)
                            } else {
                                stringResource(MR.strings.account_card_summary)
                            },
                            icon = MaterialSymbols.Rounded.Person,
                            onPreferenceClick = onClickAccount,
                        )
                    }
                }
                AccountStyle.GRADIENT -> item {
                    GradientAccountHeader(
                        profile = profile,
                        account = account.ifEmpty { stringResource(MR.strings.account_card_title) },
                        onClickProfile = onClickProfile,
                        onClickAccount = onClickAccount,
                    )
                }
                AccountStyle.PROFILE -> {
                    item {
                        ProfileAccountHeader(
                            profile = profile,
                            account = account.ifEmpty { stringResource(MR.strings.account_card_summary) },
                            onClickProfile = onClickProfile,
                        )
                    }
                    item {
                        MoreItem(
                            title = stringResource(MR.strings.page_account),
                            subtitle = account.ifEmpty { stringResource(MR.strings.account_card_title) },
                            icon = MaterialSymbols.Rounded.Person,
                            onPreferenceClick = onClickAccount,
                        )
                    }
                }
            }
            items(hiddenPages) { page ->
                MoreItem(
                    title = stringResource(page.titleRes),
                    icon = MaterialSymbols.AutoMirroredRounded.ArrowForward,
                    onPreferenceClick = { onOpenPage(page) },
                )
            }

            item {
                MoreItem(
                    title = stringResource(MR.strings.label_profile),
                    subtitle = stringResource(MR.strings.social_profile_summary),
                    icon = MaterialSymbols.Rounded.Edit,
                    onPreferenceClick = onClickProfile,
                )
            }
            item {
                MoreItem(
                    title = stringResource(MR.strings.label_friends),
                    subtitle = stringResource(MR.strings.social_friends_summary),
                    icon = MaterialSymbols.Rounded.Group,
                    onPreferenceClick = onClickFriends,
                )
            }
            item {
                MoreItem(
                    title = stringResource(MR.strings.label_twin),
                    subtitle = stringResource(MR.strings.social_twin_card_summary),
                    icon = MaterialSymbols.Rounded.Favorite,
                    onPreferenceClick = onClickTwin,
                )
            }

            item { MoreDivider() }

            item {
                SwitchPreferenceWidget(
                    title = stringResource(MR.strings.label_downloaded_only),
                    subtitle = stringResource(MR.strings.downloaded_only_summary),
                    icon = MaterialSymbols.Rounded.CloudOff,
                    checked = downloadedOnly,
                    onCheckedChanged = onDownloadedOnlyChange,
                )
            }
            item {
                SwitchPreferenceWidget(
                    title = stringResource(MR.strings.pref_incognito_mode),
                    subtitle = stringResource(MR.strings.pref_incognito_mode_summary),
                    icon = MaterialSymbols.Rounded.Eyeglasses2,
                    checked = incognitoMode,
                    onCheckedChanged = onIncognitoModeChange,
                )
            }

            item { MoreDivider() }

            item {
                val downloadQueueState = downloadQueueStateProvider()
                MoreItem(
                    title = stringResource(MR.strings.label_download_queue),
                    subtitle = when (downloadQueueState) {
                        DownloadQueueState.Stopped -> null
                        is DownloadQueueState.Paused -> {
                            val pending = downloadQueueState.pending
                            if (pending == 0) {
                                stringResource(MR.strings.paused)
                            } else {
                                "${stringResource(MR.strings.paused)} • ${
                                    pluralStringResource(
                                        MR.plurals.download_queue_summary,
                                        count = pending,
                                        pending,
                                    )
                                }"
                            }
                        }
                        is DownloadQueueState.Downloading -> {
                            val pending = downloadQueueState.pending
                            pluralStringResource(MR.plurals.download_queue_summary, count = pending, pending)
                        }
                    },
                    icon = MaterialSymbols.Rounded.Download,
                    onPreferenceClick = onClickDownloadQueue,
                )
            }
            item {
                MoreItem(
                    title = stringResource(MR.strings.categories),
                    icon = MaterialSymbols.AutoMirroredRounded.Label,
                    onPreferenceClick = onClickCategories,
                )
            }
            item {
                MoreItem(
                    title = stringResource(MR.strings.label_recap),
                    subtitle = stringResource(MR.strings.recap_summary),
                    icon = MaterialSymbols.RoundedFilled.PlayArrow,
                    onPreferenceClick = onClickRecap,
                )
            }
            item {
                MoreItem(
                    title = stringResource(MR.strings.label_read_together),
                    subtitle = stringResource(MR.strings.together_card_summary),
                    icon = MaterialSymbols.Rounded.LocalLibrary,
                    onPreferenceClick = onClickReadTogether,
                )
            }
            item {
                MoreItem(
                    title = stringResource(MR.strings.label_stats),
                    icon = MaterialSymbols.Rounded.QueryStats,
                    onPreferenceClick = onClickStats,
                )
            }
            item {
                MoreItem(
                    title = stringResource(MR.strings.label_data_storage),
                    icon = MaterialSymbols.Rounded.Storage,
                    onPreferenceClick = onClickDataAndStorage,
                )
            }

            item { MoreDivider() }

            item {
                MoreItem(
                    title = stringResource(MR.strings.label_settings),
                    icon = MaterialSymbols.Rounded.Settings,
                    onPreferenceClick = onClickSettings,
                )
            }
            item {
                MoreItem(
                    title = stringResource(MR.strings.pref_category_about),
                    icon = MaterialSymbols.Rounded.Info,
                    onPreferenceClick = onClickAbout,
                )
            }
            item {
                MoreItem(
                    title = stringResource(MR.strings.label_help),
                    icon = MaterialSymbols.AutoMirroredRounded.Help,
                    onPreferenceClick = { uriHandler.openUri(Constants.URL_HELP) },
                )
            }
        }
    }
}

/** A row in the style of the layout. */
@Composable
private fun MoreItem(
    title: String,
    icon: ImageVector,
    onPreferenceClick: () -> Unit,
    subtitle: String? = null,
) {
    if (LocalAppLayout.current.account == AccountStyle.LIST) {
        TextPreferenceWidget(title = title, subtitle = subtitle, icon = icon, onPreferenceClick = onPreferenceClick)
    } else {
        PlainRow(title = title, detail = subtitle, onClick = onPreferenceClick)
    }
}

@Composable
private fun MoreDivider() {
    if (LocalAppLayout.current.account == AccountStyle.LIST) HorizontalDivider() else RowGroupSpace()
}
