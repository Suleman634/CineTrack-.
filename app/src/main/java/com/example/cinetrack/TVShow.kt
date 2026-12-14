package com.example.cinetrack

data class TVEpisode(
    val season: Int,
    val episode: Int,
    var watched: Boolean = false
)

data class TVShow(
    var title: String,
    var year: Int,
    var rating: Float = 0f,
    val episodes: MutableList<TVEpisode> = mutableListOf(),
    var inWatchlist: Boolean = false,
    var review: String = "",
    var currentlyWatching: Boolean = false,
    var posterPath: String = "",
    var tmdbId: Int = 0,
    var overview: String = "",
    var genres: String = "",
    var firstAirDate: String = "",
    var lastAirDate: String = "",
    var numberOfSeasons: Int = 0,
    var network: String = "",
    var networkLookupAttempted: Boolean = false,
    var contentRating: String = "",
    var contentRatingLookupAttempted: Boolean = false
)
