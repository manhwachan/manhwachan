package mihon.feature.icon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.R
import tachiyomi.i18n.MR

/**
 * The icons the home screen can show. Each has an entry of its own in the manifest, and only one of those is on.
 *
 * Android remembers which one, so it isn't a preference: a backup from another phone can't leave the app without one.
 */
enum class AppIcon(
    val entry: String,
    val titleRes: StringResource,
    @DrawableRes val background: Int,
    @DrawableRes val foreground: Int,
) {
    // The name the main screen had before there was a choice
    ORIGINAL(
        "eu.kanade.tachiyomi.ui.main.MainActivity",
        MR.strings.app_icon_original,
        R.drawable.ic_launcher_background,
        R.drawable.ic_launcher_foreground,
    ),
    NINJA(
        "mihon.app.icon.Ninja",
        MR.strings.app_icon_ninja,
        R.drawable.ic_launcher_ninja_background,
        R.drawable.ic_launcher_ninja_foreground,
    ),
    HOOD(
        "mihon.app.icon.Hood",
        MR.strings.app_icon_hood,
        R.drawable.ic_launcher_hood_background,
        R.drawable.ic_launcher_hood_foreground,
    ),
    STAR(
        "mihon.app.icon.Star",
        MR.strings.app_icon_star,
        R.drawable.ic_launcher_star_background,
        R.drawable.ic_launcher_star_foreground,
    ),
    ;

    /** Shows this one on the home screen from now on. */
    fun use(context: Context) {
        // This one goes on first, so that the app is never without an icon
        setOn(context, true)
        entries.filter { it != this }.forEach { it.setOn(context, false) }
    }

    private fun setOn(context: Context, isOn: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context, entry),
            if (isOn) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            PackageManager.DONT_KILL_APP,
        )
    }

    companion object {
        fun current(context: Context): AppIcon = entries.find {
            context.packageManager.getComponentEnabledSetting(ComponentName(context, it.entry)) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: ORIGINAL
    }
}
