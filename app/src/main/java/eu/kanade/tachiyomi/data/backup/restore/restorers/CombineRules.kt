package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.tachiyomi.data.backup.models.BackupManga

/** How a backup is added to a library that is already in use, without taking anything out of it. */
object CombineRules {

    /**
     * What to add from someone else's backup: the manga in their library, without what they read, wrote or set.
     *
     * @param now in milliseconds, as the manga are only added to this library now.
     */
    fun shared(mangas: List<BackupManga>, now: Long): List<BackupManga> = mangas
        .filter { it.favorite }
        .onEach { manga ->
            manga.dateAdded = now
            manga.favoriteModifiedAt = null
            manga.chapters.forEach {
                it.read = false
                it.bookmark = false
                it.lastPageRead = 0
            }
            manga.history = emptyList()
            manga.tracking = emptyList()
            manga.excludedScanlators = emptyList()
            manga.notes = ""
            manga.viewer = 0
            manga.viewer_flags = null
            manga.chapterFlags = 0
        }

    /** The categories to put a manga in, or none to leave it where it is. */
    fun categories(inLibrary: Boolean, current: List<Long>, added: List<Long>, isShared: Boolean): List<Long> = when {
        !inLibrary -> added
        isShared || added.isEmpty() -> emptyList()
        else -> (current + added).distinct()
    }
}
