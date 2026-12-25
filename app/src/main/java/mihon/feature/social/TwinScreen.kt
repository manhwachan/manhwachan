package mihon.feature.social

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.util.Screen
import mihon.feature.recap.RecapColors
import mihon.feature.recap.rememberDrift
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** Finds the reader whose taste comes closest, and says who it is. */
class TwinScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = metroViewModel<SocialViewModel>()
        val profile by viewModel.profile.collectAsStateWithLifecycle()
        val twins by viewModel.twins.collectAsStateWithLifecycle()
        val isLoaded by viewModel.isLoaded.collectAsStateWithLifecycle()
        val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
        var index by rememberSaveable { mutableIntStateOf(0) }
        val isOn = profile?.profile?.twin == true
        val twin = twins?.takeIf { it.isNotEmpty() }?.let { it[index % it.size] }

        SocialPage(
            title = stringResource(MR.strings.label_twin),
            viewModel = viewModel,
            load = viewModel::loadTwins,
            isLoading = !isLoaded || (isOn && twins == null),
            actions = { if (isOn && twin != null) PersonActions(viewModel, twin.person, isFriend = false) },
        ) { contentPadding ->
            when {
                profile == null -> Notice(
                    title = stringResource(MR.strings.social_twin_title),
                    text = stringResource(MR.strings.social_twin_needs_profile),
                    button = stringResource(MR.strings.social_create),
                    onClick = { navigator.push(EditProfileScreen()) },
                    contentPadding = contentPadding,
                    character = Character.FOX,
                )
                !isOn -> Notice(
                    title = stringResource(MR.strings.social_twin_title),
                    text = stringResource(MR.strings.social_twin_text),
                    button = stringResource(MR.strings.social_twin_start),
                    onClick = { viewModel.setTwin(true) },
                    contentPadding = contentPadding,
                    character = Character.FOX,
                )
                twin == null -> Notice(
                    title = stringResource(MR.strings.social_no_twin_title),
                    text = stringResource(MR.strings.social_no_twin),
                    button = stringResource(MR.strings.social_twin_stop),
                    onClick = { viewModel.setTwin(false) },
                    contentPadding = contentPadding,
                    character = Character.CAT,
                )
                else -> TwinContent(
                    twin = twin,
                    isBusy = isBusy,
                    hasOthers = twins.orEmpty().size > 1,
                    contentPadding = contentPadding,
                    onSend = { text, onSent -> viewModel.send(twin.person.id, text, isFriend = false, onSent) },
                    onBefriend = { viewModel.befriend(twin.person.id) },
                    onNext = { index++ },
                    onStop = { viewModel.setTwin(false) },
                )
            }
        }
    }
}

@Composable
private fun TwinContent(
    twin: Twin,
    isBusy: Boolean,
    hasOthers: Boolean,
    contentPadding: PaddingValues,
    onSend: (String, () -> Unit) -> Unit,
    onBefriend: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
) {
    val profile = twin.person.profile
    val drift by rememberDrift(3500)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .imePadding()
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().clip(MaterialTheme.shapes.extraLarge)) {
                drawRect(characterColor(profile.color))
                val ink = if (profile.color == 0) RecapColors.Pink else RecapColors.Violet
                drawCircle(ink, (150 + 10 * drift).dp.toPx())
                drawCircle(RecapColors.Orange, (122 + 8 * drift).dp.toPx())
                drawCircle(RecapColors.Black, (98 + 4 * drift).dp.toPx())
            }
            CharacterPicture(profile, 184.dp)
        }
        Text(
            text = stringResource(MR.strings.social_twin_is),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = twin.person.displayName(),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Text(
            text = stringResource(MR.strings.social_match, twin.match),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (profile.bio.isNotEmpty()) Text(profile.bio)
            Section(stringResource(MR.strings.social_both_like)) { Chips(twin.sharedGenres) }
            if (twin.sharedSeries.isNotEmpty()) {
                Section(stringResource(MR.strings.social_both_read)) { twin.sharedSeries.forEach { Text(it) } }
            }
            val others = profile.series - twin.sharedSeries.toSet()
            if (others.isNotEmpty()) {
                Section(stringResource(MR.strings.social_try_theirs)) { others.forEach { Text(it) } }
            }
            Taste(profile)
        }
        MessageInput(isBusy, onSend = onSend)
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Button(onClick = onBefriend, enabled = !isBusy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(MR.strings.social_add))
            }
            if (hasOthers) {
                OutlinedButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(MR.strings.social_next_twin))
                }
            }
            TextButton(onClick = onStop, enabled = !isBusy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(MR.strings.social_twin_stop))
            }
        }
    }
}
