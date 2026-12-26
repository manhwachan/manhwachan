package eu.kanade.presentation.more.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.domain.base.ExtensionInstallerPreference
import mihon.app.di.appGraph
import mihon.feature.extensions.InstallChoice
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** How sources are installed is for the user to say, before any is. */
internal class SourcesStep : OnboardingStep {

    private var inApp by mutableStateOf<Boolean?>(null)

    override val isComplete: Boolean
        get() = inApp != null

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val installer: ExtensionInstallerPreference = remember {
            context.appGraph.basePreferences.extensionInstaller.also { inApp = it.choice }
        }
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = stringResource(MR.strings.sources_install_title),
                style = MaterialTheme.typography.titleLarge,
            )
            InstallChoice(
                inApp = inApp,
                onChoose = {
                    installer.choice = it
                    inApp = it
                },
            )
        }
    }
}
