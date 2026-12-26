package mihon.feature.extensions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Whether the app installs sources by itself or Android asks about each one. Nothing is chosen beforehand.
 *
 * @param inApp what was chosen, if anything yet.
 */
@Composable
internal fun InstallChoice(inApp: Boolean?, onChoose: (inApp: Boolean) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(
            Triple(true, MR.strings.sources_install_all, MR.strings.sources_install_all_text),
            Triple(false, MR.strings.sources_install_ask, MR.strings.sources_install_ask_text),
        ).forEach { (value, title, text) ->
            val isChosen = inApp == value
            val colors = MaterialTheme.colorScheme
            Surface(
                shape = MaterialTheme.shapes.large,
                color = if (isChosen) colors.secondaryContainer else colors.surfaceContainerHigh,
                border = if (isChosen) BorderStroke(2.dp, colors.primary) else null,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(selected = isChosen, role = Role.RadioButton) { onChoose(value) }
                        .padding(start = 12.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = isChosen, onClick = null)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(title),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Text(
            text = stringResource(MR.strings.sources_install_change),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** For those who set up the app before it asked. */
@Composable
internal fun InstallChoiceDialog(onChoose: (inApp: Boolean) -> Unit, onDismiss: () -> Unit) {
    var inApp by rememberSaveable { mutableStateOf<Boolean?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(MR.strings.sources_install_title)) },
        text = { InstallChoice(inApp, { inApp = it }, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            TextButton(onClick = { inApp?.let(onChoose) }, enabled = inApp != null) {
                Text(stringResource(MR.strings.action_install))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) } },
    )
}
