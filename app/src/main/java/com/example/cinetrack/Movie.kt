package com.example.cinetrack

data class Movie(
    var title: String,
    var year: Int,
    var rating: Float = 0f,
    var watched: Boolean = false,
    var inWatchlist: Boolean = false,
    var review: String = "",
    var currentlyWatching: Boolean = false,
    var posterPath: String = "",
    var tmdbId: Int = 0,
    var overview: String = "",
    var genres: String = "",
    var releaseDate: String = "",
    var runtime: Int = 0,
    var contentRating: String = "",
    var contentRatingLookupAttempted: Boolean = false,
    var director: String = "",
    var productionCompany: String = ""
)
