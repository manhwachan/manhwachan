package mihon.feature.sync

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.more.AppLogo
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.toast
import mihon.feature.recap.CharacterDisc
import mihon.feature.recap.RecapColors
import mihon.feature.recap.rememberDrift
import mihon.feature.recap.rings
import mihon.feature.social.Character
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** Offers an account the first time the app is opened. */
class WelcomeScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val activity = LocalActivity.current
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<AccountViewModel>()
        val status by viewModel.status.collectAsStateWithLifecycle()
        val form by viewModel.form.collectAsStateWithLifecycle()
        var isSkipping by rememberSaveable { mutableStateOf(false) }

        fun leave() {
            viewModel.preferences.shownWelcome.set(true)
            navigator.pop()
        }

        LaunchedEffect(status.isSignedIn) { if (status.isSignedIn) leave() }
        LaunchedEffect(viewModel) {
            viewModel.events.collect { if (it is AccountEvent.Message) context.toast(it.text) }
        }
        BackHandler { isSkipping = true }

        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AppLogo(Modifier.padding(top = 24.dp).width(264.dp))
                Characters()
                Column(
                    modifier = Modifier.widthIn(max = 480.dp).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(MR.strings.welcome_title, stringResource(MR.strings.app_name)),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(MR.strings.welcome_text),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    )
                    form.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                    if (viewModel.offersGoogle && activity != null) {
                        Button(
                            onClick = { viewModel.signInWithGoogle(activity) },
                            enabled = !form.isBusy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(shape = MaterialTheme.shapes.small, color = RecapColors.Cream) {
                                    Image(
                                        painter = painterResource(R.drawable.ic_google),
                                        contentDescription = null,
                                        modifier = Modifier.padding(5.dp).size(18.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(
                                        if (form.isBusy) {
                                            MR.strings.account_please_wait
                                        } else {
                                            MR.strings.account_google
                                        },
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { navigator.push(AccountScreen()) },
                        enabled = !form.isBusy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) { Text(stringResource(MR.strings.welcome_email), style = MaterialTheme.typography.titleMedium) }
                    TextButton(
                        onClick = { isSkipping = true },
                        enabled = !form.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(MR.strings.welcome_skip), textAlign = TextAlign.Center) }
                }
            }
        }

        if (isSkipping) {
            AlertDialog(
                onDismissRequest = { isSkipping = false },
                title = { Text(stringResource(MR.strings.welcome_skip_title)) },
                text = { Text(stringResource(MR.strings.welcome_skip_text)) },
                confirmButton = {
                    TextButton(onClick = { isSkipping = false }) { Text(stringResource(MR.strings.account_sign_in)) }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            isSkipping = false
                            leave()
                        },
                    ) { Text(stringResource(MR.strings.welcome_skip)) }
                },
            )
        }
    }
}

@Composable
private fun Characters() {
    val drift by rememberDrift(3500)
    Box(modifier = Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            rings(
                Offset(size.width / 2, size.height / 2),
                1f + 0.04f * drift,
                136.dp to RecapColors.Violet,
                112.dp to RecapColors.Pink,
            )
        }
        CharacterDisc(
            character = Character.SUNNY,
            color = RecapColors.Lime,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 20.dp).size(112.dp),
        )
        CharacterDisc(
            character = Character.TEAL,
            color = RecapColors.Sky,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 20.dp).size(112.dp),
        )
        CharacterDisc(
            character = Character.BEAT,
            color = RecapColors.Cream,
            modifier = Modifier.size(200.dp),
        )
    }
}
