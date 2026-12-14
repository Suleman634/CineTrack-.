package com.example.cinetrack

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.EditText
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import org.json.JSONArray
import org.json.JSONObject
import android.widget.ScrollView
import android.widget.Toast
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.os.Handler
import android.os.Looper
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import android.widget.HorizontalScrollView


internal fun MainActivity.showTVShows() {
    currentPage = "tvShows"
    showingMovies = false

    val density = resources.displayMetrics.density
    fun dp(value: Int) = (value * density).toInt()

    val ink = Color.rgb(14, 13, 12)
    val surface = Color.rgb(27, 25, 22)
    val gold = Color.rgb(212, 180, 131)
    val ivory = Color.rgb(242, 237, 228)
    val muted = Color.rgb(146, 139, 128)
    val line = Color.rgb(65, 57, 47)

    val scroll = ScrollView(this).apply {
        setBackgroundColor(ink)
        isFillViewport = true
        clipToPadding = false
    }

    val screen = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(22), dp(28), dp(22), dp(28))
        setBackgroundColor(ink)
    }

    val topRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = android.view.Gravity.CENTER_VERTICAL
    }

    val home = TextView(this).apply {
        text = "‹  HOME"
        textSize = 13f
        letterSpacing = 0.08f
        setTextColor(gold)
        setPadding(0, dp(8), dp(12), dp(8))
        setOnClickListener {
            showingMovies = false
            recreate()
        }
    }
    topRow.addView(home)

    val topSpacer = View(this)
    topRow.addView(topSpacer, LinearLayout.LayoutParams(0, 1, 1f))

    val collectionLabel = TextView(this).apply {
        text = "YOUR COLLECTION"
        textSize = 10f
        letterSpacing = 0.16f
        setTextColor(muted)
    }
    topRow.addView(collectionLabel)
    screen.addView(topRow)

    val eyebrow = TextView(this).apply {
        text = "THE LIBRARY"
        textSize = 11f
        letterSpacing = 0.22f
        setTextColor(gold)
        setPadding(0, dp(28), 0, dp(5))
    }
    screen.addView(eyebrow)

    val heading = TextView(this).apply {
        text = "TV Shows"
        textSize = 34f
        typeface = android.graphics.Typeface.SERIF
        setTextColor(ivory)
    }
    screen.addView(heading)

    val countLabel = TextView(this).apply {
        text = "${tvShows.size} titles in your collection"
        textSize = 13f
        setTextColor(muted)
        setPadding(0, dp(5), 0, dp(20))
    }
    screen.addView(countLabel)

    val addButtonView = TextView(this).apply {
        text = "+   ADD MANUALLY"
        textSize = 13f
        letterSpacing = 0.08f
        gravity = android.view.Gravity.CENTER
        setTextColor(gold)
        setPadding(dp(18), dp(15), dp(18), dp(15))
        background = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            setStroke(dp(1), gold)
            cornerRadius = dp(12).toFloat()
        }
        setOnClickListener {
            val input = EditText(this@showTVShows).apply {
                hint = "TV show title"
                setSingleLine(true)
                setTextColor(ivory)
                setHintTextColor(muted)
            }

            GoldDialogBuilder(this@showTVShows)
                .setTitle("Add TV Show")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Add") { _, _ ->
                    val name = input.text.toString().trim()
                    if (name.isNotEmpty()) {
                        val newShow = TVShow(name, 0)
                        tvShows.add(newShow)
                        saveTVShows()
                        showTVShows()

                        Toast.makeText(
                            this@showTVShows,
                            "Finding seasons and episodes...",
                            Toast.LENGTH_SHORT
                        ).show()

                        importEpisodesFromTMDB(newShow) { success, message ->
                            Toast.makeText(
                                this@showTVShows,
                                message,
                                Toast.LENGTH_LONG
                            ).show()

                            if (currentPage == "tvShows") {
                                tvListRefresh?.invoke()
                            }
                        }
                    }
                }
                .show()
        }
    }
    val searchButtonView = TextView(this).apply {
        text = "SEARCH TMDB TO ADD"
        textSize = 13f
        letterSpacing = 0.08f
        gravity = android.view.Gravity.CENTER
        setTextColor(ink)
        setPadding(dp(18), dp(15), dp(18), dp(15))
        background = GradientDrawable().apply {
            setColor(gold)
            cornerRadius = dp(12).toFloat()
        }
        isClickable = true
        setOnClickListener {
            performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            showTmdbSearch(true)
        }
    }
    screen.addView(searchButtonView, LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply {
        bottomMargin = dp(12)
    })

    screen.addView(addButtonView, LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply {
        bottomMargin = dp(20)
    })

    val searchInput = EditText(this).apply {
        hint = "Search your TV shows..."
        setHintTextColor(muted)
        setTextColor(ivory)
        textSize = 15f
        setSingleLine(true)
        setPadding(dp(16), dp(13), dp(16), dp(13))
        background = GradientDrawable().apply {
            setColor(surface)
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), line)
        }
    }
    screen.addView(searchInput, LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply {
        bottomMargin = dp(16)
    })

    var showFilter = "All"
    var showSortOrder = "Title A-Z"

    val tvShowList = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }

    var refreshTVShowList: (String) -> Unit = {}

    val filterRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
    }
    val filterButtons = mutableListOf<TextView>()

    fun updateTVFilterButtons() {
        filterButtons.forEach { button ->
            val selected = button.tag == showFilter
            button.setTextColor(if (selected) ink else muted)
            button.background = GradientDrawable().apply {
                setColor(if (selected) gold else surface)
                cornerRadius = dp(18).toFloat()
                if (!selected) setStroke(dp(1), line)
            }
        }
    }

    listOf(
        "All",
        "Watched",
        "Unwatched",
        "Watchlist",
        "Continue Watching"
    ).forEach { filter ->
        val button = TextView(this).apply {
            text = filter
            tag = filter
            textSize = 12f
            gravity = android.view.Gravity.CENTER
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setOnClickListener {
                showFilter = filter
                updateTVFilterButtons()
                refreshTVShowList(searchInput.text.toString())
            }
        }
        filterButtons.add(button)
        filterRow.addView(button, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            marginEnd = dp(8)
        })
    }

    val filterScroll = android.widget.HorizontalScrollView(this).apply {
        isHorizontalScrollBarEnabled = false
        clipToPadding = false
        addView(filterRow)
    }
    screen.addView(filterScroll)
    updateTVFilterButtons()

    val sortLabel = TextView(this).apply {
        text = "SORT BY"
        textSize = 10f
        letterSpacing = 0.15f
        setTextColor(muted)
        setPadding(0, dp(18), 0, dp(9))
    }
    screen.addView(sortLabel)

    val sortRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
    }
    val sortButtons = mutableListOf<TextView>()

    fun updateTVSortButtons() {
        sortButtons.forEach { button ->
            val selected = button.tag == showSortOrder
            button.setTextColor(if (selected) gold else muted)
            button.background = GradientDrawable().apply {
                setColor(surface)
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), if (selected) gold else line)
            }
        }
    }

    listOf("Title A-Z", "Year Newest", "Rating Highest").forEach { sort ->
        val button = TextView(this).apply {
            text = sort
            tag = sort
            textSize = 11f
            gravity = android.view.Gravity.CENTER
            setPadding(dp(11), dp(10), dp(11), dp(10))
            setOnClickListener {
                showSortOrder = sort
                updateTVSortButtons()
                refreshTVShowList(searchInput.text.toString())
            }
        }
        sortButtons.add(button)
        sortRow.addView(button, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            marginEnd = dp(7)
        })
    }

    val sortScroll = android.widget.HorizontalScrollView(this).apply {
        isHorizontalScrollBarEnabled = false
        addView(sortRow)
    }
    screen.addView(sortScroll)
    updateTVSortButtons()

    val resultLabel = TextView(this).apply {
        textSize = 12f
        setTextColor(muted)
        setPadding(0, dp(20), 0, dp(12))
    }
    screen.addView(resultLabel)
    screen.addView(tvShowList)

    refreshTVShowList = { query ->
        tvShowList.removeAllViews()
        countLabel.text = "${tvShows.size} titles in your collection"

        val filteredShows = tvShows.filter { show ->
            val watchedCount = show.episodes.count { it.watched }
            val totalEpisodes = show.episodes.size
            val completed = totalEpisodes > 0 &&
                watchedCount == totalEpisodes

            show.title.contains(query, ignoreCase = true) &&
                when (showFilter) {
                    "Watched" -> completed
                    "Unwatched" -> watchedCount == 0
                    "Watchlist" -> show.inWatchlist
                    "Continue Watching" -> !completed && watchedCount > 0
                    else -> true
                }
        }.let { list ->
            when (showSortOrder) {
                "Year Newest" -> list.sortedByDescending { it.year }
                "Rating Highest" -> list.sortedByDescending { it.rating }
                else -> list.sortedBy { it.title.lowercase() }
            }
        }

        resultLabel.text = "${filteredShows.size} SHOWS"

        if (filteredShows.isEmpty()) {
            val empty = TextView(this).apply {
                text = if (query.isNotBlank()) {
                    "No TV shows match your search."
                } else {
                    "Nothing here yet.\nAdd a TV show to build your collection."
                }
                textSize = 14f
                gravity = android.view.Gravity.CENTER
                setTextColor(muted)
                setPadding(dp(20), dp(38), dp(20), dp(38))
                background = GradientDrawable().apply {
                    setColor(surface)
                    cornerRadius = dp(14).toFloat()
                    setStroke(dp(1), line)
                }
            }
            tvShowList.addView(empty)
        } else {
            addInBatches(scroll, tvShowList, filteredShows) { show ->
                val watchedEpisodes = show.episodes.count { it.watched }
                val totalEpisodes = show.episodes.size
                val progress = if (totalEpisodes > 0) {
                    (watchedEpisodes * 100) / totalEpisodes
                } else 0

                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(15), dp(15), dp(15), dp(13))
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(
                            Color.rgb(31, 28, 24),
                            Color.rgb(20, 19, 17)
                        )
                    ).apply {
                        cornerRadius = dp(15).toFloat()
                        setStroke(dp(1), line)
                    }
                    elevation = dp(2).toFloat()
                }

                val item = TextView(this).apply {
                    text = buildString {
                        append(show.title)
                        if (show.year > 0) append("  (${show.year})")
                        if (show.network.isNotBlank()) {
                            append("\n${show.network}")
                        }
                        if (show.contentRating.isNotBlank()) {
                            append("  •  ${show.contentRating}")
                        }
                        if (show.rating > 0f) {
                            append("\n★  ${show.rating}/10")
                        }
                        if (totalEpisodes > 0) {
                            append("\n$watchedEpisodes of $totalEpisodes episodes watched")
                        } else {
                            append("\nEpisodes not imported yet")
                        }
                    }
                    textSize = 15f
                    setTextColor(ivory)
                    setLineSpacing(dp(4).toFloat(), 1f)
                    setPadding(0, dp(4), 0, dp(12))
                    setOnClickListener {
                        performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                        showTVShowDetails(show)
                    }
                    setOnLongClickListener {
                        val watchlistOption = if (show.inWatchlist) {
                            "Remove from Watchlist"
                        } else {
                            "Add to Watchlist"
                        }
                        val watchingOption = if (show.currentlyWatching) {
                            "Remove from Currently Watching"
                        } else {
                            "Add to Currently Watching"
                        }

                        val options = arrayOf(
                            "Edit TV Show",
                            watchlistOption,
                            watchingOption,
                            "Delete TV Show"
                        )

                        GoldDialogBuilder(this@showTVShows)
                            .setTitle(show.title)
                            .setItems(options) { _, choice ->
                                when (choice) {
                                    0 -> {
                                        val editLayout = LinearLayout(
                                            this@showTVShows
                                        ).apply {
                                            orientation = LinearLayout.VERTICAL
                                            setPadding(
                                                dp(24), dp(8), dp(24), 0
                                            )
                                        }

                                        val titleInput = EditText(
                                            this@showTVShows
                                        ).apply {
                                            hint = "TV show title"
                                            setText(show.title)
                                        }

                                        val yearInput = EditText(
                                            this@showTVShows
                                        ).apply {
                                            hint = "Release year"
                                            setText(
                                                if (show.year == 0) ""
                                                else show.year.toString()
                                            )
                                            inputType =
                                                android.text.InputType.TYPE_CLASS_NUMBER
                                        }

                                        editLayout.addView(titleInput)
                                        editLayout.addView(yearInput)

                                        GoldDialogBuilder(this@showTVShows)
                                            .setTitle("Edit TV Show")
                                            .setView(editLayout)
                                            .setNegativeButton("Cancel", null)
                                            .setPositiveButton("Save") { _, _ ->
                                                val newTitle =
                                                    titleInput.text.toString().trim()
                                                val newYear =
                                                    yearInput.text.toString()
                                                        .toIntOrNull() ?: 0

                                                if (newTitle.isNotEmpty()) {
                                                    show.title = newTitle
                                                    show.year = newYear
                                                    saveTVShows()
                                                    refreshTVShowList(searchInput.text.toString())
                                                }
                                            }
                                            .show()
                                    }

                                    1 -> {
                                        show.inWatchlist = !show.inWatchlist
                                        saveTVShows()
                                        refreshTVShowList(searchInput.text.toString())
                                    }

                                    2 -> {
                                        show.currentlyWatching =
                                            !show.currentlyWatching
                                        saveTVShows()
                                        refreshTVShowList(searchInput.text.toString())
                                    }

                                    3 -> {
                                        GoldDialogBuilder(this@showTVShows)
                                            .setTitle(show.title)
                                            .setMessage(
                                                "Delete this TV show and all its episodes?"
                                            )
                                            .setNegativeButton("Cancel", null)
                                            .setPositiveButton("Delete") { _, _ ->
                                                tvShows.remove(show)
                                                saveTVShows()
                                                refreshTVShowList(searchInput.text.toString())
                                            }
                                            .show()
                                    }
                                }
                            }
                            .show()

                        true
                    }
                }

                card.addView(item)

                if (totalEpisodes > 0) {
                    val progressRow = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = android.view.Gravity.CENTER_VERTICAL
                    }

                    val progressBar = android.widget.ProgressBar(
                        this,
                        null,
                        android.R.attr.progressBarStyleHorizontal
                    ).apply {
                        max = 100
                        this.progress = progress
                        progressTintList =
                            android.content.res.ColorStateList.valueOf(gold)
                        progressBackgroundTintList =
                            android.content.res.ColorStateList.valueOf(
                                Color.rgb(55, 49, 41)
                            )
                        isIndeterminate = false
                    }

                    progressRow.addView(progressBar,
                        LinearLayout.LayoutParams(0, dp(5), 1f))

                    val percent = TextView(this).apply {
                        text = "$progress%"
                        textSize = 10f
                        setTextColor(gold)
                        setPadding(dp(10), 0, 0, 0)
                    }
                    progressRow.addView(percent)
                    card.addView(progressRow)
                }

                loadPosterIntoTextView(
                    item,
                    show.title,
                    true,
                    show.posterPath,
                    displayWidthDp = 76,
                    displayHeightDp = 114
                ) { path ->
                    show.posterPath = path
                    saveTVShows()
                }

                card.setOnClickListener {
                    showTVShowDetails(show)
                }

                card.setOnLongClickListener {
                    item.performLongClick()
                }

                tvShowList.addView(card, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(12)
                })
            }
        }
    }

    searchInput.addTextChangedListener(
        object : android.text.TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) {
                refreshTVShowList(s?.toString().orEmpty())
            }

            override fun afterTextChanged(s: android.text.Editable?) {}
        }
    )

    refreshTVShowList("")

    // Lets background lookups and imports refresh this screen without rebuilding it.
    tvListRefresh = { refreshTVShowList(searchInput.text.toString()) }

    scroll.addView(screen)
    displayScrollablePage(scroll)

    // Look up missing details once per show per session, then refresh the list once.
    val toLookUp = tvShows.filter { show ->
        show.tmdbId > 0 &&
            (!show.networkLookupAttempted || !show.contentRatingLookupAttempted) &&
            tvLookupsTried.add(show.tmdbId.toString())
    }
    var pendingLookups = toLookUp.size
    for (show in toLookUp) {
        fetchTVShowDetailsFromTMDB(show) {
            pendingLookups--
            if (pendingLookups == 0 && currentPage == "tvShows") {
                tvListRefresh?.invoke()
            }
        }
    }
}

internal fun MainActivity.showTVShowDetails(show: TVShow) {
    currentPage = "tvDetails"
    showingTVDetails = true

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
    val body = Color.rgb(214, 208, 198)
    val muted = Color.rgb(146, 139, 128)

    // ---- Typography ----------------------------------------------------------
    val serif = android.graphics.Typeface.create("serif", android.graphics.Typeface.NORMAL)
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

    fun ratingText(r: Float): String {
        val safe = r.coerceIn(0f, 10f)
        return if (safe % 1f == 0f) safe.toInt().toString()
        else String.format(java.util.Locale.US, "%.1f", safe)
    }

    val scroll = ScrollView(this).apply {
        isVerticalScrollBarEnabled = false
        setBackgroundColor(ink)
    }
    val screen = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(16), dp(20), dp(28))
        setBackgroundColor(ink)
    }

    fun addFull(v: View, bottom: Int = 12) =
        screen.addView(v, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(bottom) })

    fun panel(title: String): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(16))
            background = rounded(surface, 18f, goldDim, dp(1))
        }
        box.addView(label(title.uppercase(), 12f, gold, medium, 0.12f).apply {
            setPadding(0, 0, 0, dp(12))
        })
        addFull(box, 14)
        return box
    }

    fun addInfo(parent: LinearLayout, name: String, value: String) {
        if (value.isBlank()) return
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, dp(6))
        }
        row.addView(label(name, 13f, muted, light), LinearLayout.LayoutParams(dp(112), WRAP))
        row.addView(label(value, 15f, ivory, light), LinearLayout.LayoutParams(0, WRAP, 1f))
        parent.addView(row)
    }

    fun chip(text: String, textColor: Int, stroke: Int, fill: Int) =
        label(text, 14f, textColor, medium).apply {
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = rounded(fill, 18f, stroke, dp(1))
        }

    fun outlineButton(text: String, filled: Boolean, onTap: () -> Unit) =
        label(text, 14f, if (filled) ink else gold, medium, 0.04f).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(14), dp(12), dp(14))
            background = if (filled) ripple(rounded(gold, 26f))
            else ripple(rounded(Color.TRANSPARENT, 26f, gold, dp(1)))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                haptic(it)
                onTap()
            }
        }

    // ---- Back ----------------------------------------------------------------
    fun goBack() {
        showingTVDetails = false
        showTVShows()
    }
    screen.addView(label("‹  TV Shows", 14f, gold, medium, 0.04f).apply {
        setPadding(0, dp(10), dp(24), dp(14))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            haptic(it)
            goBack()
        }
    })

    // ---- Poster --------------------------------------------------------------
    val screenWidthDp = (resources.displayMetrics.widthPixels / density).toInt()
    val posterWidthDp = (screenWidthDp * 0.58f).toInt()
    val posterHeightDp = posterWidthDp * 3 / 2

    val poster = TextView(this).apply {
        text = ""
        gravity = Gravity.CENTER
        textAlignment = View.TEXT_ALIGNMENT_CENTER
        setPadding(0, 0, 0, 0)
        background = rounded(Color.rgb(18, 18, 18), 16f, goldDim, dp(1))
        clipToOutline = true
        elevation = dpf(8f)
    }
    screen.addView(
        poster,
        LinearLayout.LayoutParams(dp(posterWidthDp), dp(posterHeightDp)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(4)
            bottomMargin = dp(22)
        }
    )

    loadPosterIntoTextView(
        poster,
        show.title,
        true,
        show.posterPath,
        displayWidthDp = posterWidthDp,
        displayHeightDp = posterHeightDp,
        displayAtTop = true
    ) { path ->
        show.posterPath = path
        saveTVShows()
    }

    // ---- Title, meta, chips --------------------------------------------------
    addFull(label(show.title, 28f, ivory, serifBold).apply { gravity = Gravity.CENTER }, 6)

    val seasonsText = if (show.numberOfSeasons > 0) {
        "${show.numberOfSeasons} season" + if (show.numberOfSeasons == 1) "" else "s"
    } else null
    val meta = listOfNotNull(
        show.year.takeIf { it > 0 }?.toString(),
        seasonsText,
        show.network.takeIf { it.isNotBlank() }
    ).joinToString("  ·  ")
    if (meta.isNotEmpty()) {
        addFull(label(meta, 14f, muted, serifItalic).apply { gravity = Gravity.CENTER }, 16)
    }

    val chips = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
    }
    if (show.rating > 0f) {
        chips.addView(chip("★  ${ratingText(show.rating)} / 10", gold, gold, Color.argb(30, 212, 180, 131)))
    }
    if (show.contentRating.isNotBlank()) {
        chips.addView(
            chip(show.contentRating, ivory, goldDim, Color.TRANSPARENT),
            LinearLayout.LayoutParams(WRAP, WRAP).apply {
                marginStart = if (chips.childCount > 0) dp(10) else 0
            }
        )
    }
    if (chips.childCount > 0) addFull(chips, 18)

    // ---- Progress (updated in place so toggling an episode never rebuilds) ----
    val progressPanel = panel("Progress")
    val progressText = label("", 15f, ivory, medium)
    val progressBar = android.widget.ProgressBar(
        this,
        null,
        android.R.attr.progressBarStyleHorizontal
    ).apply {
        max = 100
        progressTintList = android.content.res.ColorStateList.valueOf(gold)
        progressBackgroundTintList =
            android.content.res.ColorStateList.valueOf(Color.argb(50, 212, 180, 131))
        isIndeterminate = false
    }
    progressPanel.addView(progressText)
    progressPanel.addView(progressBar, LinearLayout.LayoutParams(MATCH, dp(5)).apply {
        topMargin = dp(12)
    })

    fun updateOverall() {
        val total = show.episodes.size
        val watched = show.episodes.count { it.watched }
        val percent = if (total > 0) watched * 100 / total else 0
        progressText.text = "$watched of $total episodes watched  ·  $percent%"
        progressBar.progress = percent
    }
    updateOverall()

    // ---- Details -------------------------------------------------------------
    val details = panel("Details")
    addInfo(details, "First aired", show.firstAirDate)
    addInfo(details, "Last aired", show.lastAirDate)
    if (show.numberOfSeasons > 0) addInfo(details, "Seasons", show.numberOfSeasons.toString())
    addInfo(details, "Network", show.network)
    addInfo(details, "Genres", show.genres)
    if (details.childCount == 1) screen.removeView(details)

    if (show.overview.isNotBlank()) {
        val story = panel("Story")
        story.addView(label(show.overview, 15f, body, light).apply {
            setLineSpacing(dpf(5f), 1f)
        })
    }

    // ---- Review --------------------------------------------------------------
    val reviewPanel = panel("Your review")
    addReviewSection(reviewPanel, show.title, show.review) { newReview ->
        show.review = newReview
        saveTVShows()
        showTVShowDetails(show)
    }

    // ---- Actions -------------------------------------------------------------
    val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    actions.addView(
        outlineButton("Refresh episodes", false) {
            Toast.makeText(
                this@showTVShowDetails,
                "Refreshing episodes...",
                Toast.LENGTH_SHORT
            ).show()

            importEpisodesFromTMDB(show) { success, message ->
                Toast.makeText(
                    this@showTVShowDetails,
                    message,
                    Toast.LENGTH_LONG
                ).show()

                if (currentPage == "tvDetails" && showingTVDetails) {
                    showTVShowDetails(show)
                }
            }
        },
        LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(6) }
    )
    actions.addView(
        outlineButton("+  Add episode", true) {
            val layout = LinearLayout(this@showTVShowDetails).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(4), dp(4), dp(4), 0)
            }

            val seasonInput = EditText(this@showTVShowDetails).apply {
                hint = "Season number"
                inputType = android.text.InputType.TYPE_CLASS_NUMBER
            }

            val episodeInput = EditText(this@showTVShowDetails).apply {
                hint = "Episode number"
                inputType = android.text.InputType.TYPE_CLASS_NUMBER
            }

            layout.addView(seasonInput)
            layout.addView(episodeInput)

            GoldDialogBuilder(this@showTVShowDetails)
                .setTitle("Add Episode")
                .setView(layout)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Add") { _, _ ->
                    val season = seasonInput.text.toString().toIntOrNull()
                    val number = episodeInput.text.toString().toIntOrNull()

                    if (season != null && season > 0 &&
                        number != null && number > 0
                    ) {
                        val exists = show.episodes.any {
                            it.season == season && it.episode == number
                        }

                        if (!exists) {
                            show.episodes.add(TVEpisode(season, number))
                            saveTVShows()
                            showTVShowDetails(show)
                        }
                    }
                }
                .show()
        },
        LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(6) }
    )
    addFull(actions, 6)

    // ---- Seasons: one at a time, picked from a row of tabs ---------------------
    if (show.episodes.isEmpty()) {
        addFull(label("No episodes added yet.", 15f, muted, serifItalic).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, dp(24))
        })
    } else {
        val seasons = show.episodes.groupBy { it.season }.toSortedMap()
        val seasonNumbers = seasons.keys.toList()

        // Open on the season you are in the middle of, and remember the choice across edits.
        val nextUnwatched = show.episodes
            .filter { !it.watched }
            .minWithOrNull(compareBy<TVEpisode> { it.season }.thenBy { it.episode })
        var selectedSeason = when {
            tvDetailShow === show && seasonNumbers.contains(tvDetailSeason) -> tvDetailSeason
            nextUnwatched != null -> nextUnwatched.season
            else -> seasonNumbers.last()
        }
        tvDetailShow = show
        tvDetailSeason = selectedSeason

        val tabRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        addFull(
            android.widget.HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                addView(tabRow)
            },
            14
        )

        val seasonContent = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        screen.addView(seasonContent)

        val tabViews = mutableMapOf<Int, TextView>()

        fun styleTab(number: Int) {
            val tab = tabViews[number] ?: return
            val selected = number == selectedSeason
            val done = seasons[number]?.all { it.watched } == true
            tab.text = if (done) "✓  Season $number" else "Season $number"
            tab.setTextColor(if (selected) ink else gold)
            tab.background = if (selected) rounded(gold, 20f)
            else rounded(Color.TRANSPARENT, 20f, goldDim, dp(1))
        }

        fun renderSeason(number: Int) {
            seasonContent.removeAllViews()
            val episodes = (seasons[number] ?: emptyList()).sortedBy { it.episode }
            val binders = mutableListOf<() -> Unit>()
            val titleViews = mutableMapOf<Int, TextView>()

            val countLabel = label("", 13f, muted, light)
            val seasonAction = outlineButton("", false) {}

            fun updateSeason() {
                countLabel.text = "${episodes.count { it.watched }} of ${episodes.size} watched"
                seasonAction.text = if (episodes.all { it.watched }) "Mark season unwatched"
                else "Mark season watched"
                binders.forEach { it() }
                styleTab(number)
            }

            seasonContent.addView(
                countLabel,
                LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(10) }
            )

            seasonAction.setOnClickListener {
                haptic(it)
                val markAsWatched = !episodes.all { e -> e.watched }
                episodes.forEach { e -> e.watched = markAsWatched }
                saveTVShows()
                updateSeason()
                updateOverall()
            }
            seasonContent.addView(
                seasonAction,
                LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(12) }
            )

            fun episodeTile(episode: TVEpisode): LinearLayout {
                val name = label("S${episode.season} E${episode.episode}", 16f, ivory, medium)
                val state = label("", 12f, muted, light).apply { setPadding(0, dp(3), 0, 0) }
                val episodeTitle = label("", 13f, body, light).apply {
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setPadding(0, dp(3), 0, 0)
                    visibility = View.GONE
                }
                titleViews[episode.episode] = episodeTitle

                fun bind() {
                    state.text = if (episode.watched) "✓  Watched" else "Not watched"
                    state.setTextColor(if (episode.watched) gold else muted)
                    name.setTextColor(if (episode.watched) ivory else body)
                }
                binders.add { bind() }

                return LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(14), dp(14), dp(14), dp(13))
                    background = ripple(rounded(surface, 14f, goldDim, dp(1)))
                    isClickable = true
                    isFocusable = true
                    contentDescription = "Season ${episode.season} episode ${episode.episode}"
                    addView(name)
                    addView(episodeTitle)
                    addView(state)

                    setOnClickListener {
                        haptic(it)
                        episode.watched = !episode.watched
                        saveTVShows()
                        updateSeason()
                        updateOverall()
                    }

                    setOnLongClickListener {
                        val options = arrayOf("Edit Episode", "Delete Episode")

                        GoldDialogBuilder(this@showTVShowDetails)
                            .setTitle("S${episode.season} E${episode.episode}")
                            .setItems(options) { _, choice ->

                                if (choice == 0) {
                                    val editLayout = LinearLayout(this@showTVShowDetails).apply {
                                        orientation = LinearLayout.VERTICAL
                                        setPadding(dp(4), dp(4), dp(4), 0)
                                    }

                                    val seasonInput = EditText(this@showTVShowDetails).apply {
                                        hint = "Season number"
                                        setText(episode.season.toString())
                                        inputType = android.text.InputType.TYPE_CLASS_NUMBER
                                    }

                                    val episodeInput = EditText(this@showTVShowDetails).apply {
                                        hint = "Episode number"
                                        setText(episode.episode.toString())
                                        inputType = android.text.InputType.TYPE_CLASS_NUMBER
                                    }

                                    editLayout.addView(seasonInput)
                                    editLayout.addView(episodeInput)

                                    GoldDialogBuilder(this@showTVShowDetails)
                                        .setTitle("Edit Episode")
                                        .setView(editLayout)
                                        .setNegativeButton("Cancel", null)
                                        .setPositiveButton("Save") { _, _ ->
                                            val season = seasonInput.text.toString().toIntOrNull()
                                            val number = episodeInput.text.toString().toIntOrNull()

                                            if (season != null && season > 0 &&
                                                number != null && number > 0
                                            ) {
                                                val duplicate = show.episodes.any {
                                                    it !== episode &&
                                                    it.season == season &&
                                                    it.episode == number
                                                }

                                                if (!duplicate) {
                                                    show.episodes.remove(episode)
                                                    show.episodes.add(
                                                        TVEpisode(season, number, episode.watched)
                                                    )
                                                    saveTVShows()
                                                    showTVShowDetails(show)
                                                }
                                            }
                                        }
                                        .show()

                                } else {
                                    GoldDialogBuilder(this@showTVShowDetails)
                                        .setMessage("Delete this episode?")
                                        .setNegativeButton("Cancel", null)
                                        .setPositiveButton("Delete") { _, _ ->
                                            show.episodes.remove(episode)
                                            saveTVShows()
                                            showTVShowDetails(show)
                                        }
                                        .show()
                                }
                            }
                            .show()

                        true
                    }
                }
            }

            // Two episodes per row, so a season takes half the height.
            episodes.chunked(2).forEach { pair ->
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                pair.forEachIndexed { index, episode ->
                    row.addView(
                        episodeTile(episode),
                        LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                            marginStart = if (index == 1) dp(5) else 0
                            marginEnd = if (index == 0) dp(5) else 0
                        }
                    )
                }
                if (pair.size == 1) {
                    row.addView(
                        View(this),
                        LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = dp(5) }
                    )
                }
                seasonContent.addView(
                    row,
                    LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(10) }
                )
            }

            updateSeason()

            // Episode titles load from TMDB and are cached on the device.
            loadEpisodeNames(show, number, episodes.map { it.episode }) { names ->
                if (currentPage == "tvDetails") {
                    names.forEach { (episodeNumber, title) ->
                        titleViews[episodeNumber]?.apply {
                            text = title
                            visibility = View.VISIBLE
                        }
                    }
                }
            }
        }

        fun selectSeason(number: Int) {
            val previous = selectedSeason
            selectedSeason = number
            tvDetailSeason = number
            styleTab(previous)
            renderSeason(number)
        }

        seasonNumbers.forEach { number ->
            val tab = label("Season $number", 13f, gold, medium, 0.02f).apply {
                setPadding(dp(16), dp(10), dp(16), dp(10))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    haptic(it)
                    if (number != selectedSeason) selectSeason(number)
                }
            }
            tabViews[number] = tab
            tabRow.addView(tab, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = dp(8) })
        }
        seasonNumbers.forEach { styleTab(it) }

        renderSeason(selectedSeason)
    }

    // ---- Back (bottom) -------------------------------------------------------
    addFull(label("Back to TV shows", 15f, gold, medium, 0.04f).apply {
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = ripple(rounded(Color.TRANSPARENT, 28f, gold, dp(1)))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            haptic(it)
            goBack()
        }
    }, 8)

    scroll.addView(screen)
    displayScrollablePage(scroll)

    if (show.tmdbId > 0 &&
        (show.overview.isBlank() || show.genres.isBlank() ||
            (show.network.isBlank() && !show.networkLookupAttempted) ||
            !show.contentRatingLookupAttempted)
    ) {
        fetchTVShowDetailsFromTMDB(show) {
            if (currentPage == "tvDetails" && showingTVDetails) {
                showTVShowDetails(show)
            }
        }
    }
}
