package mihon.feature.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.authenticate
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.isAuthenticationSupported
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.rounded.Lock
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import java.io.Serializable

/** What to make private as soon as there is a PIN. */
sealed interface MakePrivate : Serializable {
    data class Entries(val ids: List<Long>) : MakePrivate
    data class Library(val id: Long, val name: String) : MakePrivate
    data class Source(val id: Long) : MakePrivate
}

/**
 * Asks for the PIN and turns on private mode, or lets the user choose a PIN if there is none or it's on already.
 *
 * @param then what to do with a new PIN instead of turning on private mode.
 */
class VaultScreen(private val then: MakePrivate? = null) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val viewModel = metroViewModel<VaultViewModel>()
        val wasOpen = remember { viewModel.lock.isOpen.value }
        var isChoosing by rememberSaveable { mutableStateOf(wasOpen || !viewModel.lock.hasPin) }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(if (wasOpen) MR.strings.vault_change_pin else MR.strings.vault),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
        ) { contentPadding ->
            if (isChoosing) {
                ChoosePin(contentPadding) { pin ->
                    viewModel.choosePin(pin) {
                        when (then) {
                            is MakePrivate.Entries -> viewModel.move(then.ids, toPrivate = true)
                            is MakePrivate.Library -> viewModel.moveCategory(then.id, then.name, toPrivate = true)
                            is MakePrivate.Source -> viewModel.moveSource(then.id, toPrivate = true)
                            null -> if (!wasOpen) viewModel.enterPin(pin) {}
                        }
                        if (then != null) {
                            context.toast(
                                if (then is MakePrivate.Source) {
                                    MR.strings.vault_source_moved
                                } else {
                                    MR.strings.vault_moved
                                },
                            )
                        }
                        if (then is MakePrivate.Entries || then is MakePrivate.Source) {
                            navigator.popUntilRoot()
                        } else {
                            navigator.pop()
                        }
                    }
                }
            } else {
                EnterPin(
                    contentPadding = contentPadding,
                    onEnter = { pin, onResult ->
                        viewModel.enterPin(pin) { result ->
                            if (result is PinResult.Open) navigator.pop() else onResult(result)
                        }
                    },
                    onForgot = {
                        val activity = context as? FragmentActivity
                        // Without a screen lock anyone holding the phone could choose a new PIN
                        if (activity == null || !context.isAuthenticationSupported()) {
                            context.toast(MR.strings.vault_no_screen_lock)
                        } else {
                            scope.launch {
                                if (activity.authenticate(context.stringResource(MR.strings.vault), null)) {
                                    isChoosing = true
                                }
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun ChoosePin(contentPadding: PaddingValues, onChoose: (String) -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var hasFailed by remember { mutableStateOf(false) }
    PinPad(
        title = stringResource(if (first == null) MR.strings.vault_choose_pin else MR.strings.vault_repeat_pin),
        text = stringResource(if (hasFailed) MR.strings.vault_pins_differ else MR.strings.vault_info),
        isError = hasFailed,
        contentPadding = contentPadding,
        onEnter = { pin ->
            when (first) {
                null -> {
                    first = pin
                    hasFailed = false
                }
                pin -> onChoose(pin)
                else -> {
                    first = null
                    hasFailed = true
                }
            }
        },
    )
}

@Composable
internal fun EnterPin(
    contentPadding: PaddingValues,
    onEnter: (String, (PinResult) -> Unit) -> Unit,
    onForgot: () -> Unit,
) {
    var result by remember { mutableStateOf<PinResult?>(null) }
    PinPad(
        title = stringResource(MR.strings.vault_enter_pin),
        text = when (val last = result) {
            PinResult.Wrong -> stringResource(MR.strings.vault_wrong_pin)
            is PinResult.Wait -> stringResource(MR.strings.vault_wait, last.seconds.toInt())
            else -> ""
        },
        isError = true,
        contentPadding = contentPadding,
        onEnter = { pin -> onEnter(pin) { result = it } },
    ) {
        TextButton(onClick = onForgot) { Text(stringResource(MR.strings.vault_forgot_pin)) }
    }
}

@Composable
private fun PinPad(
    title: String,
    text: String,
    isError: Boolean,
    contentPadding: PaddingValues,
    onEnter: (String) -> Unit,
    below: @Composable () -> Unit = {},
) {
    var entered by remember { mutableStateOf("") }
    val add = { digit: Int ->
        val pin = entered + digit
        if (pin.length == VaultLock.PIN_LENGTH) {
            entered = ""
            onEnter(pin)
        } else {
            entered = pin
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = MaterialSymbols.Rounded.Lock,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        val progress = "${entered.length}/${VaultLock.PIN_LENGTH}"
        Row(
            modifier = Modifier.clearAndSetSemantics { contentDescription = progress },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            repeat(VaultLock.PIN_LENGTH) { index ->
                val color = MaterialTheme.colorScheme.primary
                Box(
                    Modifier
                        .size(16.dp)
                        .border(2.dp, color, CircleShape)
                        .then(if (index < entered.length) Modifier.background(color, CircleShape) else Modifier),
                )
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            minLines = 2,
        )
        (1..9).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { digit -> Key(onClick = { add(digit) }) { KeyText(digit) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Spacer(Modifier.size(KEY_SIZE))
            Key(onClick = { add(0) }) { KeyText(0) }
            Box(
                modifier = Modifier
                    .size(KEY_SIZE)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { entered = entered.dropLast(1) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MaterialSymbols.AutoMirroredRounded.ArrowBack,
                    contentDescription = stringResource(MR.strings.action_delete),
                )
            }
        }
        below()
    }
}

@Composable
private fun Key(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(KEY_SIZE)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun KeyText(digit: Int) = Text(digit.toString(), style = MaterialTheme.typography.headlineSmall)

private val KEY_SIZE = 72.dp
