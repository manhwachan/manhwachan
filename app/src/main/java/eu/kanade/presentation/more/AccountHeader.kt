package eu.kanade.presentation.more

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mihon.feature.social.CharacterPicture
import mihon.feature.social.Profile
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.KeyboardArrowRight
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** The lower edge bends down in the middle. */
private val CurvedBottom = GenericShape { size, _ ->
    val edge = size.height * 0.86f
    lineTo(size.width, 0f)
    lineTo(size.width, edge)
    quadraticTo(size.width / 2, size.height * 1.14f, 0f, edge)
    close()
}

/** The user's picture on a colored background, with a button to their account. */
@Composable
internal fun GradientAccountHeader(
    profile: Profile,
    account: String,
    onClickProfile: () -> Unit,
    onClickAccount: () -> Unit,
) {
    val color = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CurvedBottom)
            .background(
                Brush.linearGradient(
                    listOf(lerp(color, Color(0xFFFF5C9E), 0.65f), color, lerp(color, Color(0xFF2F6BFF), 0.65f)),
                ),
            )
            .statusBarsPadding()
            .padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CharacterPicture(profile, 88.dp, Modifier.clip(CircleShape).clickable(onClick = onClickProfile))
        if (profile.name.isNotBlank()) {
            Text(
                text = profile.name,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleLarge,
            )
        }
        Button(
            onClick = onClickAccount,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1B1B1B)),
        ) {
            Text(account, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The user's picture and name in one line that leads to their profile. */
@Composable
internal fun ProfileAccountHeader(
    profile: Profile,
    account: String,
    onClickProfile: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClickProfile)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CharacterPicture(profile, 64.dp)
        Column(Modifier.weight(1f)) {
            Text(
                text = profile.name.ifBlank { stringResource(MR.strings.label_profile) },
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = account,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Icon(MaterialSymbols.Rounded.KeyboardArrowRight, contentDescription = null)
    }
}

/** A line with only a name and an arrow. */
@Composable
internal fun PlainRow(title: String, detail: String?, onClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .heightIn(min = 54.dp)
                .padding(start = 16.dp, end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) {
                Text(
                    text = detail,
                    modifier = Modifier.weight(1f, fill = false),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(
                imageVector = MaterialSymbols.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(Modifier.padding(start = 16.dp))
    }
}

/** Space between groups of rows. */
@Composable
internal fun RowGroupSpace() {
    Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Spacer(Modifier.height(10.dp))
    }
}
