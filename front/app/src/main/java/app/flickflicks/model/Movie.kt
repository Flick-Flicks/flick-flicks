package app.flickflicks.model

data class Movie(
    val movieId: Long,
    val title: String,
    val overview: String,
    val posterPath: String?,
    val isDemo: Boolean = false,
) {
    val posterUrl: String?
        get() = posterPath?.takeIf { it.startsWith('/') }?.let { "https://image.tmdb.org/t/p/w500$it" }
}

data class MovieFilters(
    val genres: List<Int> = emptyList(),
    val providers: List<Int> = emptyList(),
    val maxMinutes: Int? = null,
    val yearFrom: Int? = null,
    val originalLanguage: String? = null,
    val minRating: Double? = null,
    val region: String = "FR",
)

data class WatchProvider(val id: Int, val name: String, val type: String)

data class MatchAvailability(
    val movieId: Long,
    val region: String,
    val providers: List<WatchProvider>,
    val link: String?,
    val attribution: String?,
)
