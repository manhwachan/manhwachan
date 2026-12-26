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

    // On a source that has both, these are enough
    private val CLEAR_HINTS = UNSURE_GENRES + setOf(
        "ecchi", "nudity", "nude", "sexual violence", "sexual abuse", "sex", "sex toys", "bondage", "bdsm",
        "netorare", "ntr",
        "milf", "incest", "fetish", "ahegao", "big breasts", "large breasts", "blowjob", "creampie", "nakadashi",
        "femdom", "futanari", "gangbang", "group sex", "threesome", "lolicon", "shotacon", "rape", "stockings",
        "sole female", "sole male", "vanilla", "doujinshi", "full color hentai", "pornhwa", "semi-explicit",
    )

    // These only tell what kind of comic it is, or who it's about or for. Some sources say nothing else
    private val NEUTRAL = setOf(
        "manga", "manhwa", "manhua", "comic", "comics", "webtoon", "webtoons", "web comic", "webcomic", "long strip",
        "oneshot", "one shot", "novel", "light novel", "web novel", "anthology", "4 koma", "adaptation", "full color",
        "full colour", "colored", "official colored", "fan colored", "raw", "completed", "complete", "ongoing",
        "releasing", "finished", "hiatus", "english", "japanese", "korean", "chinese", "seinen", "josei", "harem",
        "reverse harem", "boys love", "boys' love", "girls love", "girls' love", "bl", "gl", "yaoi", "yuri",
        "shounen ai", "shoujo ai",
    )

    // On a source that has both, these are enough. "dj" is short for a comic made by fans of a series
    private val CLEAR_TITLE = Regex(
        """doujin|goudoushi|hentai|\bfuck|\bcunt|\bporn|\bnsfw|\berotic|\bsex\b|\S\s+dj\b(?=\s*(?:[-–(\[]|$))""",
        RegexOption.IGNORE_CASE,
    )

    private val NAME = Regex(
        """(?<!\d)(18|19)(?!\d)|hentai|porn|xxx|nsfw|erotic|smut|lewd|ecchi|doujin|\badult|\bmilf|\bsex""",
        RegexOption.IGNORE_CASE,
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

    /**
     * Whether something from a source that also has things for adults is surely not one of those. A source that says
     * nothing about it, or only what kind of comic it is, leaves that open.
     */
    fun isForEveryone(title: String, genres: List<String>?, description: String? = null): Boolean {
        val names = genres.orEmpty().map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        return names.any { it.replace('-', ' ').replace('_', ' ') !in NEUTRAL } &&
            names.none { it in CLEAR_HINTS } &&
            !CLEAR_TITLE.containsMatchIn(title) &&
            !isAdult(title, genres, description)
    }

    /** Whether a source only has things for adults, going by its name or address. */
    fun isAdultName(name: String): Boolean = NAME.containsMatchIn(name)
}
