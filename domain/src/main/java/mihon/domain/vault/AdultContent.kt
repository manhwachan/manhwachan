package mihon.domain.vault

import tachiyomi.domain.manga.model.Manga

/** Tells from what a source says about a manga whether it's for adults. */
object AdultContent {
    private val GENRES = setOf(
        "18+", "19+", "r18", "r-18", "r18+", "r19", "r-19", "+18", "nsfw", "adult", "adults", "adult content",
        "adults only", "hentai", "smut", "erotica", "erotic", "porn", "pornographic", "explicit", "explicit sex",
        "sexual content", "uncensored", "borderline h", "adulto", "adultos", "adulte", "adultes", "erotico", "erótico",
        "érotique", "erotisch", "dewasa", "yetişkin", "для взрослых", "эротика", "성인", "19금", "成人", "エロ",
    )

    // On its own this is as often said of violence, so it takes something else to go by
    private val UNSURE_GENRES = setOf("mature", "maduro", "mûr", "seinen (mature)")
    private val HINTS = setOf(
        "ecchi", "nudity", "sexual violence", "sexual abuse", "harem", "bondage", "netorare", "ntr", "milf", "yaoi",
        "yuri", "incest", "fetish",
    )

    private val TITLE = Regex(
        """[\[(【]\s*(r-?1[89]\+?|1[89]\+|\+18|nsfw|uncensored|hentai|19금|成人)\s*[])】]""",
        RegexOption.IGNORE_CASE,
    )
    private val DESCRIPTION = Regex(
        """\b(adults? only|only for adults|r-?18|nsfw|hentai|uncensored version|explicit sexual|sexually explicit|""" +
            """(not|unsuitable) for (minors|(readers|anyone|people) under 18)|18 (and|or) (over|older|above))\b|""" +
            """(?<!\d)18\+""",
        RegexOption.IGNORE_CASE,
    )

    fun isAdult(title: String, genres: List<String>?, description: String? = null): Boolean {
        val names = genres.orEmpty().mapTo(HashSet()) { it.trim().lowercase() }
        return names.any { it in GENRES } ||
            (names.any { it in UNSURE_GENRES } && names.any { it in HINTS }) ||
            TITLE.containsMatchIn(title) ||
            (description != null && DESCRIPTION.containsMatchIn(description))
    }

    fun isAdult(manga: Manga): Boolean = isAdult(manga.title, manga.genre, manga.description)
}
