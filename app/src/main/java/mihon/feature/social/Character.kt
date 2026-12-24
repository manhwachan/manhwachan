package mihon.feature.social

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import eu.kanade.tachiyomi.R
import mihon.feature.recap.RecapColors

/** @property id how it's stored, which has to stay the same. */
enum class Character(val id: String, val image: Int) {
    BOOK("book", R.drawable.avatar_book),
    SUNNY("sunny", R.drawable.avatar_sunny),
    STAR("star", R.drawable.avatar_star),
    BEAT("beat", R.drawable.avatar_beat),
    KITTY("kitty", R.drawable.avatar_kitty),
    CALM("calm", R.drawable.avatar_calm),
    PUFFS("puffs", R.drawable.avatar_puffs),
    FOREST("forest", R.drawable.avatar_forest),
    FOX("fox", R.drawable.avatar_fox),
    TEAL("teal", R.drawable.avatar_teal),
    CAT("cat", R.drawable.avatar_cat),
    ROBOT("robot", R.drawable.avatar_robot),
    ;

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: BOOK
    }
}

val CharacterColors = listOf(
    RecapColors.Violet,
    RecapColors.Pink,
    RecapColors.Orange,
    RecapColors.Lime,
    RecapColors.Sky,
    RecapColors.Cream,
    Color(0xFF1DB98A),
    RecapColors.Black,
)

val CharacterFrames: List<Shape> = listOf(
    CircleShape,
    RoundedCornerShape(28),
    CutCornerShape(22),
    RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomEndPercent = 12, bottomStartPercent = 12),
)

fun characterColor(index: Int): Color = CharacterColors.getOrElse(index) { CharacterColors.first() }

/** The user's own photo if there is one, or else their character. */
@Composable
fun CharacterPicture(profile: Profile, size: Dp, modifier: Modifier = Modifier) {
    val frame = CharacterFrames.getOrElse(profile.frame) { CircleShape }
    val photo = remember(profile.photo) { decodePhoto(profile.photo)?.asImageBitmap() }
    Image(
        painter = if (photo != null) {
            remember(photo) { BitmapPainter(photo) }
        } else {
            painterResource(Character.of(profile.avatar).image)
        },
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(frame)
            .background(characterColor(profile.color))
            .padding(size * 0.05f)
            .clip(frame),
    )
}
