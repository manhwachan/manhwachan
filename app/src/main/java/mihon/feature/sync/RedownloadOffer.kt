package mihon.feature.sync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dev.zacsweers.metrox.viewmodel.metroViewModel
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** After first signing in on a device, asks whether to download the chapters the account had downloaded elsewhere. */
@Composable
fun RedownloadOffer() {
    val viewModel = metroViewModel<AccountViewModel>()
    val chapters by viewModel.preferences.offerRedownload.changes()
        .collectAsState(viewModel.preferences.offerRedownload.get())
    if (chapters <= 0) return
    ConfirmDialog(
        title = stringResource(MR.strings.account_redownload_title),
        text = pluralStringResource(MR.plurals.account_redownload_text, count = chapters, chapters),
        confirm = stringResource(MR.strings.action_download),
        dismiss = stringResource(MR.strings.account_redownload_later),
        onConfirm = { viewModel.answerRedownload(true) },
        onDismiss = { viewModel.answerRedownload(false) },
    )
}
