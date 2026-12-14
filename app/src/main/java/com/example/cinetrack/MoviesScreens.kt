package com.example.cinetrack

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.EditText
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.ScrollView
import android.widget.Toast
import java.net.URLEncoder

internal fun MainActivity.showMovies() {
    currentPage = "movies"
    showingMovies = true

    // ---- Units ---------------------------------------------------------------
    val density = resources.displayMetrics.density
    fun dp(v: Int) = (v * density).toInt()
    fun dpf(v: Float) = v * density
    val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    // ---- Palette -------------------------------------------------------------
    val ink = Color.rgb(14, 13, 12)
    val surface = Color.rgb(24, 22, 20)
    val gold = Color.rgb(212, 180, 131)
    val goldDim = Color.argb(80, 212, 180, 131)
    val ivory = Color.rgb(242, 237, 228)
    val muted = Color.rgb(146, 139, 128)

    // ---- Typography ----------------------------------------------------------
    val serifBold = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
    val serifItalic = android.graphics.Typeface.create("serif", android.graphics.Typeface.ITALIC)
    val light = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
    val medium = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)

    val numberFormat = java.text.NumberFormat.getIntegerInstance()

    // ---- Helpers -------------------------------------------------------------
    fun haptic(v: View) = v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)

    fun label(value: String, size: Float, color: Int, face: android.graphics.Typeface, spacing: Float = 0f) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            typeface = face
            letterSpacing = spacing
        }

    fun rounded(fill: Int, radius: Float, stroke: Int = Color.TRANSPARENT, strokeW: Int = 0) =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dpf(radius)
            if (strokeW > 0) setStroke(strokeW, stroke)
        }

    fun ripple(content: GradientDrawable) = android.graphics.drawable.RippleDrawable(
        android.content.res.ColorStateList.valueOf(Color.argb(45, 212, 180, 131)),
        content,
        null
    )

    fun field(hintText: String, type: Int): EditText = EditText(this).apply {
        hint = hintText
        setSingleLine(true)
        inputType = type
        setHintTextColor(muted)
        setTextColor(ivory)
        textSize = 16f
        typeface = light
        setPadding(dp(16), dp(13), dp(16), dp(13))
        background = rounded(surface, 14f, goldDim, dp(1))
    }

    fun goHome() {
        showingMovies = false
        recreate()
    }

    val scrollView = ScrollView(this).apply {
        isFillViewport = true
        isSmoothScrollingEnabled = true
        isVerticalScrollBarEnabled = false
        setBackgroundColor(ink)
    }
    val screen = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(22), dp(20), dp(24))
        setBackgroundColor(ink)
    }

    // ---- Header --------------------------------------------------------------
    screen.addView(label("‹  Home", 14f, gold, medium, 0.04f).apply {
        setPadding(0, dp(10), dp(24), dp(14))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            haptic(it)
            goHome()
        }
    })
    screen.addView(label("LIBRARY", 10f, gold, medium, 0.22f))
    screen.addView(label("Movies", 34f, ivory, serifBold).apply {
        setPadding(0, dp(4), 0, dp(2))
    })
    val countView = label("", 13f, muted, serifItalic)
    screen.addView(countView, LinearLayout.LayoutParams(MATCH, WRAP).apply {
        bottomMargin = dp(18)
    })

    val empty = label("Your movie collection starts here.", 16f, muted, serifItalic).apply {
        gravity = Gravity.CENTER
        setPadding(0, dp(40), 0, dp(40))
    }

    // ---- Add movie: collapsed by default -------------------------------------
    val input = field(
        "Movie title",
        android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS
    )
    val yearInput = field("Release year", android.text.InputType.TYPE_CLASS_NUMBER)
    val ratingInput = field(
        "Your rating (0–10)",
        android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
    )

    val formCard = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
        setPadding(dp(14), dp(2), dp(14), dp(16))
    }
    formCard.addView(input, LinearLayout.LayoutParams(MATCH, WRAP))
    val yearRatingRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
    }
    yearRatingRow.addView(yearInput, LinearLayout.LayoutParams(0, WRAP, 1f).apply {
        rightMargin = dp(5)
    })
    yearRatingRow.addView(ratingInput, LinearLayout.LayoutParams(0, WRAP, 1f).apply {
        leftMargin = dp(5)
    })
    formCard.addView(yearRatingRow, LinearLayout.LayoutParams(MATCH, WRAP).apply {
        topMargin = dp(10)
    })

    val addButton = label("Add movie", 15f, ink, medium, 0.04f).apply {
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(Color.argb(50, 0, 0, 0)),
            rounded(gold, 14f),
            null
        )
        isClickable = true
        isFocusable = true
        setOnClickListener {
            haptic(it)
            val name = input.text.toString().trim()
            if (name.isNotEmpty()) {
                val year = yearInput.text.toString().toIntOrNull() ?: 0
                val ratingText = ratingInput.text.toString().trim()
                val rating = if (ratingText.isBlank()) 0f else ratingText.toFloatOrNull()

                if (rating == null || rating !in 0f..10f) {
                    ratingInput.error = "Enter a rating from 0 to 10"
                    Toast.makeText(
                        this@showMovies,
                        "Rating must be between 0 and 10",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }

                val newMovie = Movie(name, year, rating)
                movies.add(newMovie)
                saveMovies()
                input.text.clear()
                showMovies()

                fetchMovieDetailsFromTMDB(newMovie) {
                    if (currentPage == "movies") {
                        showMovies()
                    }
                }
            }
        }
    }
    formCard.addView(addButton, LinearLayout.LayoutParams(MATCH, WRAP).apply {
        topMargin = dp(14)
    })

    val plus = label("+", 22f, gold, light)
    val addHeader = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = ripple(rounded(Color.TRANSPARENT, 16f))
        isClickable = true
        isFocusable = true
        addView(
            label("Add manually", 15f, ivory, medium),
            LinearLayout.LayoutParams(0, WRAP, 1f)
        )
        addView(plus)
        setOnClickListener {
            haptic(it)
            val open = formCard.visibility != View.VISIBLE
            formCard.visibility = if (open) View.VISIBLE else View.GONE
            plus.text = if (open) "–" else "+"
        }
    }

    val formShell = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(surface, 16f, goldDim, dp(1))
    }
    formShell.addView(addHeader)
    formShell.addView(formCard)
    screen.addView(
        label("Search TMDB to add", 15f, ink, medium, 0.04f).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(Color.argb(50, 0, 0, 0)),
                rounded(gold, 28f),
                null
            )
            isClickable = true
            isFocusable = true
            setOnClickListener {
                haptic(it)
                showTmdbSearch(false)
            }
        },
        LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(12) }
    )
    screen.addView(formShell, LinearLayout.LayoutParams(MATCH, WRAP).apply {
        bottomMargin = dp(14)
    })

    // ---- Search --------------------------------------------------------------
    val searchInput = field("Search your movies", android.text.InputType.TYPE_CLASS_TEXT)
    screen.addView(searchInput, LinearLayout.LayoutParams(MATCH, WRAP).apply {
        bottomMargin = dp(14)
    })

    var watchFilter = "All"
    var sortOrder = "Title A-Z"
    var refreshMovieList: (String) -> Unit = {}

    // ---- Filter chips --------------------------------------------------------
    val filterRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
    }
    val filterButtons = mutableListOf<TextView>()

    fun updateFilterButtons() {
        filterButtons.forEach { button ->
            val selected = button.text.toString() == watchFilter
            button.setTextColor(if (selected) ink else muted)
            button.background = if (selected) rounded(gold, 20f)
            else rounded(Color.TRANSPARENT, 20f, goldDim, dp(1))
        }
    }

    for (filter in listOf("All", "Watched", "Unwatched")) {
        val button = label(filter, 13f, muted, medium).apply {
            setPadding(dp(16), dp(9), dp(16), dp(9))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                haptic(it)
                watchFilter = filter
                updateFilterButtons()
                refreshMovieList(searchInput.text.toString())
            }
        }
        filterButtons.add(button)
        filterRow.addView(button, LinearLayout.LayoutParams(WRAP, WRAP).apply {
            marginEnd = dp(8)
        })
    }
    screen.addView(filterRow)
    updateFilterButtons()

    // ---- Sort ----------------------------------------------------------------
    val sortRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    sortRow.addView(label("Sort", 12f, muted, light).apply {
        setPadding(0, 0, dp(6), 0)
    })
    val sortButtons = mutableListOf<TextView>()

    fun updateSortButtons() {
        sortButtons.forEach { button ->
            val selected = button.text.toString() == sortOrder
            button.setTextColor(if (selected) gold else muted)
            button.typeface = if (selected) medium else light
        }
    }

    for (sort in listOf("Title A-Z", "Year Newest", "Rating Highest")) {
        val button = label(sort, 13f, muted, light).apply {
            setPadding(dp(8), dp(12), dp(8), dp(12))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                haptic(it)
                sortOrder = sort
                updateSortButtons()
                refreshMovieList(searchInput.text.toString())
            }
        }
        sortButtons.add(button)
        sortRow.addView(button)
    }
    screen.addView(sortRow, LinearLayout.LayoutParams(MATCH, WRAP).apply {
        topMargin = dp(4)
        bottomMargin = dp(10)
    })
    updateSortButtons()

    // ---- Movie list ----------------------------------------------------------
    val movieList = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }

    refreshMovieList = { query ->
        movieList.removeAllViews()

        val matches = movies.filter {
            it.title.contains(query, ignoreCase = true) &&
                when (watchFilter) {
                    "Watched" -> it.watched
                    "Unwatched" -> !it.watched
                    else -> true
                }
        }
        val filteredMovies = when (sortOrder) {
            "Year Newest" -> matches.sortedByDescending { it.year }
            "Rating Highest" -> matches.sortedByDescending { it.rating }
            else -> matches.sortedBy { it.title.lowercase() }
        }

        empty.text = if (movies.isEmpty()) "Your movie collection starts here."
        else "No movies match your search."
        empty.visibility = if (filteredMovies.isEmpty()) View.VISIBLE else View.GONE

        countView.text = when {
            movies.isEmpty() -> ""
            filteredMovies.size == movies.size -> "${numberFormat.format(movies.size)} films"
            else -> "${numberFormat.format(filteredMovies.size)} of ${numberFormat.format(movies.size)} films"
        }

        addInBatches(scrollView, movieList, filteredMovies) { movie ->
            val item = TextView(this).apply {
                val sb = android.text.SpannableStringBuilder()

                fun span(part: String, vararg spans: Any) {
                    val from = sb.length
                    sb.append(part)
                    spans.forEach {
                        sb.setSpan(it, from, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }

                span(
                    movie.title,
                    android.text.style.ForegroundColorSpan(ivory),
                    android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                    android.text.style.TypefaceSpan("serif"),
                    android.text.style.RelativeSizeSpan(1.1f)
                )

                val meta = listOfNotNull(
                    movie.year.takeIf { it > 0 }?.toString(),
                    movie.contentRating.takeIf { it.isNotBlank() }
                ).joinToString("  ·  ")

                if (meta.isNotEmpty()) {
                    span(
                        "\n$meta",
                        android.text.style.ForegroundColorSpan(muted),
                        android.text.style.RelativeSizeSpan(0.8f)
                    )
                }

                if (movie.rating > 0f) {
                    val safeRating = movie.rating.coerceIn(0f, 10f)
                    val shown = if (safeRating % 1f == 0f) safeRating.toInt().toString()
                    else String.format(java.util.Locale.US, "%.1f", safeRating)

                    span(
                        "\n★ $shown",
                        android.text.style.ForegroundColorSpan(gold),
                        android.text.style.RelativeSizeSpan(0.9f)
                    )
                    span(
                        " / 10",
                        android.text.style.ForegroundColorSpan(muted),
                        android.text.style.RelativeSizeSpan(0.75f)
                    )
                }

                val status = mutableListOf<String>()
                if (movie.watched) status.add("WATCHED")
                if (movie.currentlyWatching) status.add("NOW WATCHING")
                if (movie.inWatchlist) status.add("WATCHLIST")

                if (status.isNotEmpty()) {
                    span(
                        "\n" + status.joinToString("    "),
                        android.text.style.ForegroundColorSpan(gold),
                        android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                        android.text.style.RelativeSizeSpan(0.68f)
                    )
                }

                text = sb
                textSize = 17f
                setTextColor(ivory)
                setLineSpacing(dpf(3f), 1f)
                gravity = Gravity.CENTER_VERTICAL
                compoundDrawablePadding = dp(14)
                background = null
                elevation = 0f
            }

            loadPosterIntoTextView(
                item,
                movie.title,
                false,
                movie.posterPath,
                displayWidthDp = 76,
                displayHeightDp = 114
            ) { path ->
                movie.posterPath = path
                saveMovies()
            }

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(12), dp(14), dp(12))
                background = ripple(
                    GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(Color.rgb(32, 29, 25), surface)
                    ).apply {
                        cornerRadius = dpf(16f)
                        setStroke(
                            dp(1),
                            if (movie.rating > 0f) Color.argb(130, 212, 180, 131) else goldDim
                        )
                    }
                )
                isClickable = true
                isFocusable = true
                contentDescription = movie.title

                setOnClickListener {
                    haptic(it)
                    showMovieDetails(movie)
                }

                setOnLongClickListener {
                    val watchlistOption = if (movie.inWatchlist) {
                        "Remove from Watchlist"
                    } else {
                        "Add to Watchlist"
                    }

                    val watchingOption = if (movie.currentlyWatching) {
                        "Remove from Currently Watching"
                    } else {
                        "Add to Currently Watching"
                    }

                    val options = arrayOf(
                        "Edit Movie",
                        watchlistOption,
                        watchingOption,
                        "Delete Movie"
                    )

                    GoldDialogBuilder(this@showMovies)
                        .setTitle(movie.title)
                        .setItems(options) { _, choice ->
                            when (choice) {
                                0 -> editMovie(movie)
                                1 -> {
                                    movie.inWatchlist = !movie.inWatchlist
                                    saveMovies()
                                    refreshMovieList(searchInput.text.toString())
                                }
                                2 -> {
                                    movie.currentlyWatching = !movie.currentlyWatching
                                    saveMovies()
                                    refreshMovieList(searchInput.text.toString())
                                }
                                3 -> {
                                    GoldDialogBuilder(this@showMovies)
                                        .setTitle("Delete Movie")
                                        .setMessage("Are you sure you want to delete ${movie.title}?")
                                        .setNegativeButton("Cancel", null)
                                        .setPositiveButton("Delete") { _, _ ->
                                            movies.remove(movie)
                                            saveMovies()
                                            refreshMovieList(searchInput.text.toString())
                                        }
                                        .show()
                                }
                            }
                        }
                        .show()

                    true
                }

                addView(item, LinearLayout.LayoutParams(MATCH, WRAP))
            }

            movieList.addView(card, LinearLayout.LayoutParams(MATCH, WRAP).apply {
                bottomMargin = dp(12)
            })
        }
    }

    searchInput.addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            refreshMovieList(s.toString())
        }

        override fun afterTextChanged(s: Editable?) {}
    })

    screen.addView(movieList)
    refreshMovieList("")
    screen.addView(empty, LinearLayout.LayoutParams(MATCH, WRAP))

    // ---- Back ----------------------------------------------------------------
    val back = label("Back to home", 15f, gold, medium, 0.04f).apply {
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = ripple(rounded(Color.TRANSPARENT, 28f, gold, dp(1)))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            haptic(it)
            goHome()
        }
    }
    screen.addView(back, LinearLayout.LayoutParams(MATCH, WRAP).apply {
        topMargin = dp(12)
        bottomMargin = dp(8)
    })

    scrollView.addView(screen)
    displayScrollablePage(scrollView)
}

internal fun MainActivity.showTmdbSearch(forTV: Boolean) {
    currentPage = "tmdbSearch"
    tmdbSearchTV = forTV
    tmdbSearchToken++

    data class Hit(
        val id: Int,
        val title: String,
        val year: Int,
        val posterPath: String,
        val overview: String,
        val vote: Float
    )

    // ---- Units ---------------------------------------------------------------
    val density = resources.displayMetrics.density
    fun dp(v: Int) = (v * density).toInt()
    fun dpf(v: Float) = v * density
    val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    // ---- Palette -------------------------------------------------------------
    val ink = Color.rgb(14, 13, 12)
    val surface = Color.rgb(24, 22, 20)
    val rowFill = Color.rgb(30, 28, 25)
    val gold = Color.rgb(212, 180, 131)
    val goldDim = Color.argb(80, 212, 180, 131)
    val ivory = Color.rgb(242, 237, 228)
    val body = Color.rgb(214, 208, 198)
    val muted = Color.rgb(146, 139, 128)

    // ---- Typography ----------------------------------------------------------
    val serifBold = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
    val serifItalic = android.graphics.Typeface.create("serif", android.graphics.Typeface.ITALIC)
    val light = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
    val medium = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)

    // ---- Helpers -------------------------------------------------------------
    fun haptic(v: View) = v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)

    fun label(value: String, size: Float, color: Int, face: android.graphics.Typeface, spacing: Float = 0f) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            typeface = face
            letterSpacing = spacing
        }

    fun rounded(fill: Int, radius: Float, stroke: Int = Color.TRANSPARENT, strokeW: Int = 0) =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dpf(radius)
            if (strokeW > 0) setStroke(strokeW, stroke)
        }

    fun ripple(content: GradientDrawable) = android.graphics.drawable.RippleDrawable(
        android.content.res.ColorStateList.valueOf(Color.argb(45, 212, 180, 131)),
        content,
        null
    )

    fun goBack() {
        if (forTV) showTVShows() else showMovies()
    }

    val scroll = ScrollView(this).apply {
        isVerticalScrollBarEnabled = false
        setBackgroundColor(ink)
    }
    val screen = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(22), dp(20), dp(24))
        setBackgroundColor(ink)
    }

    // ---- Header --------------------------------------------------------------
    screen.addView(label(if (forTV) "‹  TV Shows" else "‹  Movies", 14f, gold, medium, 0.04f).apply {
        setPadding(0, dp(10), dp(24), dp(14))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            haptic(it)
            goBack()
        }
    })
    screen.addView(label("ADD", 10f, gold, medium, 0.22f))
    screen.addView(
        label(if (forTV) "Find a TV show" else "Find a movie", 30f, ivory, serifBold)
            .apply { setPadding(0, dp(4), 0, dp(4)) }
    )
    screen.addView(
        label("Search TMDB and pick a result to add it with its poster and details.", 13f, muted, light),
        LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(16) }
    )

    val field = EditText(this).apply {
        hint = if (forTV) "Search TV shows" else "Search movies"
        setSingleLine(true)
        inputType = android.text.InputType.TYPE_CLASS_TEXT
        imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        setHintTextColor(muted)
        setTextColor(ivory)
        textSize = 16f
        typeface = light
        setPadding(dp(16), dp(13), dp(16), dp(13))
        background = rounded(surface, 14f, goldDim, dp(1))
    }
    screen.addView(field, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(10) })

    val status = label("Type a title to search.", 13f, muted, serifItalic)
    screen.addView(status, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(14) })

    val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    screen.addView(results)

    // ---- Results ---------------------------------------------------------------
    var lastHits = listOf<Hit>()
    var shownQuery = ""
    var onPick: (Hit) -> Unit = {}

    fun findMovie(hit: Hit): Movie? = movies.firstOrNull {
        it.tmdbId == hit.id ||
            (hit.year > 0 && it.year == hit.year && it.title.equals(hit.title, true))
    }

    fun findShow(hit: Hit): TVShow? = tvShows.firstOrNull {
        it.tmdbId == hit.id ||
            (hit.year > 0 && it.year == hit.year && it.title.equals(hit.title, true))
    }

    fun render() {
        results.removeAllViews()

        if (lastHits.isEmpty()) {
            status.text = if (shownQuery.isBlank()) "Type a title to search."
            else "No results for “$shownQuery”."
            return
        }
        status.text = "${lastHits.size} results  ·  tap one to add it"

        for (hit in lastHits) {
            val inLibrary = if (forTV) findShow(hit) != null else findMovie(hit) != null

            val sb = android.text.SpannableStringBuilder()
            fun span(part: String, vararg spans: Any) {
                val from = sb.length
                sb.append(part)
                spans.forEach { sb.setSpan(it, from, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
            }

            span(
                hit.title,
                android.text.style.ForegroundColorSpan(ivory),
                android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                android.text.style.TypefaceSpan("serif"),
                android.text.style.RelativeSizeSpan(1.08f)
            )

            val voteText = if (hit.vote > 0f) {
                "TMDB " + String.format(java.util.Locale.US, "%.1f", hit.vote)
            } else null
            val meta = listOfNotNull(hit.year.takeIf { it > 0 }?.toString(), voteText).joinToString("  ·  ")
            if (meta.isNotEmpty()) {
                span(
                    "\n$meta",
                    android.text.style.ForegroundColorSpan(muted),
                    android.text.style.RelativeSizeSpan(0.82f)
                )
            }

            if (inLibrary) {
                span(
                    "\nIN YOUR LIBRARY",
                    android.text.style.ForegroundColorSpan(gold),
                    android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                    android.text.style.RelativeSizeSpan(0.74f)
                )
            } else if (hit.overview.isNotBlank()) {
                val text = hit.overview.trim()
                val excerpt = if (text.length > 120) text.take(120).trimEnd() + "…" else text
                span(
                    "\n$excerpt",
                    android.text.style.ForegroundColorSpan(body),
                    android.text.style.RelativeSizeSpan(0.84f)
                )
            }

            val item = TextView(this).apply {
                text = sb
                textSize = 16f
                setTextColor(ivory)
                setLineSpacing(dpf(3f), 1f)
                gravity = Gravity.CENTER_VERTICAL
                compoundDrawablePadding = dp(14)
                setPadding(dp(12), dp(12), dp(14), dp(12))
                background = ripple(rounded(rowFill, 14f, if (inLibrary) goldDim else Color.TRANSPARENT, dp(1)))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    haptic(it)
                    onPick(hit)
                }
            }

            // Results without artwork stay as plain text cards.
            if (hit.posterPath.isNotBlank()) {
                loadPosterIntoTextView(
                    item,
                    hit.title,
                    forTV,
                    hit.posterPath,
                    displayWidthDp = 76,
                    displayHeightDp = 114
                ) { }
            }

            results.addView(item, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(10) })
        }
    }

    // mode: 0 = library, 1 = watchlist, 2 = watched (movies) / currently watching (TV)
    fun addHit(hit: Hit, mode: Int) {
        if (forTV) {
            val show = TVShow(hit.title, hit.year).apply {
                tmdbId = hit.id
                posterPath = hit.posterPath
                overview = hit.overview
                inWatchlist = mode == 1
                currentlyWatching = mode == 2
            }
            tvShows.add(show)
            saveTVShows()
            Toast.makeText(this, "Added ${hit.title}. Finding episodes...", Toast.LENGTH_SHORT).show()
            importEpisodesFromTMDB(show) { _, message ->
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        } else {
            val movie = Movie(hit.title, hit.year).apply {
                tmdbId = hit.id
                posterPath = hit.posterPath
                overview = hit.overview
                watched = mode == 2
                inWatchlist = mode == 1
            }
            movies.add(movie)
            saveMovies()
            Toast.makeText(this, "Added ${hit.title}", Toast.LENGTH_SHORT).show()
            fetchMovieDetailsFromTMDB(movie) { }
        }
        render()
    }

    onPick = { hit ->
        val existingMovie = if (forTV) null else findMovie(hit)
        val existingShow = if (forTV) findShow(hit) else null

        if (existingMovie != null) {
            showMovieDetails(existingMovie)
        } else if (existingShow != null) {
            showTVShowDetails(existingShow)
        } else {
            val options = if (forTV) {
                arrayOf("Add to library", "Add to watchlist", "Add as currently watching")
            } else {
                arrayOf("Add to library", "Add to watchlist", "Add as watched")
            }
            GoldDialogBuilder(this)
                .setTitle(if (hit.year > 0) "${hit.title} (${hit.year})" else hit.title)
                .setItems(options) { _, choice -> addHit(hit, choice) }
                .show()
        }
    }

    // ---- Searching (waits for a pause in typing, ignores out-of-date answers) -----
    fun runSearch(query: String, token: Int) {
        posterExecutor.execute {
            try {
                val encoded = java.net.URLEncoder.encode(query, "UTF-8")
                val kind = if (forTV) "tv" else "movie"
                val json = tmdbGetJson("/search/$kind?query=$encoded&include_adult=false")
                val array = json.optJSONArray("results")

                val hits = mutableListOf<Hit>()
                if (array != null) {
                    for (i in 0 until minOf(array.length(), 20)) {
                        val item = array.getJSONObject(i)
                        val date = item.optString(if (forTV) "first_air_date" else "release_date", "")
                        val poster = if (item.isNull("poster_path")) "" else item.optString("poster_path", "")
                        hits.add(
                            Hit(
                                id = item.optInt("id", 0),
                                title = item.optString(if (forTV) "name" else "title", "").trim(),
                                year = date.take(4).toIntOrNull() ?: 0,
                                posterPath = poster,
                                overview = item.optString("overview", ""),
                                vote = item.optDouble("vote_average", 0.0).toFloat()
                            )
                        )
                    }
                }
                val clean = hits.filter { it.id > 0 && it.title.isNotEmpty() }

                posterHandler.post {
                    if (token == tmdbSearchToken && currentPage == "tmdbSearch") {
                        lastHits = clean
                        shownQuery = query
                        render()
                    }
                }
            } catch (_: Exception) {
                posterHandler.post {
                    if (token == tmdbSearchToken && currentPage == "tmdbSearch") {
                        status.text = "Couldn’t reach TMDB. Check your connection and try again."
                    }
                }
            }
        }
    }

    field.addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            val query = s?.toString().orEmpty().trim()
            val token = ++tmdbSearchToken

            if (query.length < 2) {
                lastHits = emptyList()
                shownQuery = ""
                results.removeAllViews()
                status.text = if (query.isEmpty()) "Type a title to search." else "Keep typing…"
                return
            }

            status.text = "Searching…"
            posterHandler.postDelayed({
                if (token == tmdbSearchToken && currentPage == "tmdbSearch") runSearch(query, token)
            }, 400L)
        }
        override fun afterTextChanged(s: android.text.Editable?) {}
    })

    scroll.addView(screen)
    displayScrollablePage(scroll)

    field.post {
        field.requestFocus()
        val imm = getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        imm.showSoftInput(field, 0)
    }
}
