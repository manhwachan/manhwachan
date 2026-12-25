package mihon.feature.vault

import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.online.HttpSource
import mihon.domain.extension.model.ContentWarning
import mihon.domain.vault.AdultContent
import mihon.domain.vault.HiddenManga

/**
 * Sources that have something for adults, by id.
 *
 * @property only those with nothing else, which are private as a whole.
 * @property mixed those that also have other things, which are sorted manga by manga.
 */
data class AdultSources(val only: Set<Long>, val mixed: Set<Long>) {

    fun rememberIn(hiddenManga: HiddenManga) = hiddenManga.rememberSources(only, mixed)

    companion object {
        fun of(extensions: List<Extension.Loaded>): AdultSources {
            val (only, mixed) = extensions
                .filter { it.contentWarning != ContentWarning.SAFE }
                .flatMap { extension -> extension.sources.map { extension to it } }
                .partition { (extension, source) -> isOnlyForAdults(extension, source) }
            return AdultSources(
                only = only.mapTo(HashSet()) { it.second.id },
                mixed = mixed.mapTo(HashSet()) { it.second.id },
            )
        }

        private fun isOnlyForAdults(extension: Extension.Loaded, source: Source): Boolean = when {
            extension.contentWarning == ContentWarning.MIXED -> false
            !extension.isWarningVague -> true
            else -> listOfNotNull(
                extension.name,
                extension.pkgName.substringAfter(".extension."),
                source.name,
                // Can be up to a setting, and extensions can throw anything
                runCatching { (source as? HttpSource)?.baseUrl }.getOrNull()?.substringAfter("://"),
            ).any(AdultContent::isAdultName)
        }
    }
}
