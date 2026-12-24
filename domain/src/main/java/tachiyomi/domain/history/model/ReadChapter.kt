package tachiyomi.domain.history.model

import tachiyomi.domain.manga.model.MangaCover
import kotlin.time.Instant

/** A chapter that was read, and what's needed about its manga to summarize the reading of a period. */
data class ReadChapter(
    val title: String,
    val genres: List<String>,
    val cover: MangaCover,
    val readAt: Instant,
    val readDuration: Long,
)
