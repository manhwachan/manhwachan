package mihon.feature.social

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import java.text.NumberFormat

/** @param top goes under the name, for what can be done with the profile. */
@Composable
internal fun ProfileContent(
    person: Person,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    top: @Composable () -> Unit = {},
) {
    val profile = person.profile
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CharacterPicture(profile, 104.dp)
            Column {
                Text(
                    text = person.displayName(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (profile.handle.isNotEmpty()) {
                    Text(
                        text = "@${profile.handle}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (profile.bio.isNotEmpty()) Text(profile.bio, style = MaterialTheme.typography.bodyLarge)
        top()
        if (profile.reading.isNotEmpty()) {
            Section(stringResource(MR.strings.social_reading_now)) {
                Text(profile.reading, style = MaterialTheme.typography.titleMedium)
            }
        }
        if (profile.days.isNotEmpty()) {
            Row {
                Figure(profile.chapters, stringResource(MR.strings.recap_chapters), Modifier.weight(1f))
                Figure(profile.seriesCount, stringResource(MR.strings.social_series), Modifier.weight(1f))
                Figure(profile.streak, stringResource(MR.strings.social_streak), Modifier.weight(1f))
            }
            Section(stringResource(MR.strings.social_activity)) { Activity(profile.days) }
        }
        if (profile.genres.isNotEmpty()) {
            Section(stringResource(MR.strings.social_genres)) { Chips(profile.genres) }
        }
        if (profile.series.isNotEmpty()) {
            Section(stringResource(MR.strings.recap_top_series)) {
                profile.series.forEachIndexed { index, title ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(vertical = 4.dp),
                    ) {
                        Text("${index + 1}", fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Taste(profile)
    }
}

@Composable
internal fun Taste(profile: Profile) {
    if (profile.likes.isNotEmpty()) {
        Section(stringResource(MR.strings.social_likes)) { Text(profile.likes) }
    }
    if (profile.dislikes.isNotEmpty()) {
        Section(stringResource(MR.strings.social_dislikes)) { Text(profile.dislikes) }
    }
}

@Composable
internal fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
internal fun Chips(texts: List<String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        texts.forEach {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    text = it,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun Figure(number: Int, label: String, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(
            text = NumberFormat.getIntegerInstance().format(number),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A square for every day, a week to each column, stronger the more was read. */
@Composable
private fun Activity(days: String) {
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val full = MaterialTheme.colorScheme.primary
    val weeks = (days.length + 6) / 7
    val description = stringResource(MR.strings.social_activity_description, days.count { it != '0' }, days.length)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(weeks / 7f)
            .background(MaterialTheme.colorScheme.background)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        val cell = size.width / weeks
        val square = cell * 0.82f
        days.forEachIndexed { index, digit ->
            val level = digit.digitToIntOrNull() ?: 0
            drawRoundRect(
                color = if (level == 0) empty else full.copy(alpha = 0.25f + 0.1875f * level),
                topLeft = Offset(index / 7 * cell, index % 7 * cell),
                size = Size(square, square),
                cornerRadius = CornerRadius(square * 0.22f),
            )
        }
    }
}
