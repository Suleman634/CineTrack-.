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


internal fun MainActivity.showWatched() {
    currentPage = "watched"

    val density = resources.displayMetrics.density
    fun dp(v: Int) = (v * density).toInt()
    fun dpf(v: Float) = v * density
    val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    val ink = Color.rgb(14, 13, 12)
    val surface = Color.rgb(24, 22, 20)
    val rowFill = Color.rgb(30, 28, 25)
    val gold = Color.rgb(212, 180, 131)
    val goldDim = Color.argb(80, 212, 180, 131)
    val ivory = Color.rgb(242, 237, 228)
    val muted = Color.rgb(146, 139, 128)

    val serifBold = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
    val light = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
    val medium = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)

    val numberFormat = java.text.NumberFormat.getIntegerInstance()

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

    fun entryText(title: String, year: Int, episodes: Int?, rating: Float?): CharSequence {
        val sb = android.text.SpannableStringBuilder()
        fun span(part: String, vararg spans: Any) {
            val from = sb.length
            sb.append(part)
            spans.forEach {
                sb.setSpan(it, from, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }

        span(
            title,
            android.text.style.ForegroundColorSpan(ivory),
            android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
            android.text.style.TypefaceSpan("serif"),
            android.text.style.RelativeSizeSpan(1.08f)
        )

        val episodeText = episodes?.let {
            val noun = if (it == 1) "episode" else "episodes"
            "$it $noun"
        }
        val meta = listOfNotNull(year.takeIf { it > 0 }?.toString(), episodeText).joinToString("  ·  ")
        if (meta.isNotEmpty()) {
            span(
                "\n$meta",
                android.text.style.ForegroundColorSpan(muted),
                android.text.style.RelativeSizeSpan(0.82f)
            )
        }

        if (rating != null && rating > 0f) {
            val safe = rating.coerceIn(0f, 10f)
            val shown = if (safe % 1f == 0f) safe.toInt().toString()
            else String.format(java.util.Locale.US, "%.1f", safe)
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
        return sb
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

    screen.addView(label("‹  Home", 14f, gold, medium, 0.04f).apply {
        setPadding(0, dp(10), dp(24), dp(14))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            haptic(it)
            recreate()
        }
    })
    screen.addView(label("WATCHING", 10f, gold, medium, 0.22f))
    screen.addView(label("Watched", 34f, ivory, serifBold).apply {
        setPadding(0, dp(4), 0, dp(2))
    })

    val watchedMovies = movies.filter { it.watched }
    val completedShows = tvShows.filter {
        it.episodes.isNotEmpty() &&
            it.episodes.all { episode -> episode.watched }
    }

    screen.addView(
        label(
            "${numberFormat.format(watchedMovies.size + completedShows.size)} completed titles",
            13f, muted, light
        ),
        LinearLayout.LayoutParams(MATCH, WRAP).apply {
            bottomMargin = dp(22)
        }
    )

    val moviesContent = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }
    val showsContent = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
    }

    val tabs = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
    }

    fun createTab(text: String): TextView =
        label(text, 12f, muted, medium, 0.03f).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(15), dp(8), dp(15))
            isClickable = true
            isFocusable = true
        }

    val movieTab = createTab("MOVIES  ·  ${numberFormat.format(watchedMovies.size)}")
    val showTab = createTab("TV SHOWS  ·  ${numberFormat.format(completedShows.size)}")

    fun selectWatchedTab(moviesSelected: Boolean) {
        moviesContent.visibility = if (moviesSelected) View.VISIBLE else View.GONE
        showsContent.visibility = if (moviesSelected) View.GONE else View.VISIBLE

        movieTab.background = if (moviesSelected) rounded(surface, 14f, gold, dp(1)) else null
        showTab.background = if (!moviesSelected) rounded(surface, 14f, gold, dp(1)) else null

        movieTab.setTextColor(if (moviesSelected) gold else muted)
        showTab.setTextColor(if (!moviesSelected) gold else muted)
    }

    movieTab.setOnClickListener {
        haptic(it)
        selectWatchedTab(true)
    }
    showTab.setOnClickListener {
        haptic(it)
        selectWatchedTab(false)
    }

    tabs.addView(movieTab, LinearLayout.LayoutParams(0, WRAP, 1f).apply {
        rightMargin = dp(6)
    })
    tabs.addView(showTab, LinearLayout.LayoutParams(0, WRAP, 1f).apply {
        leftMargin = dp(6)
    })

    screen.addView(tabs, LinearLayout.LayoutParams(MATCH, WRAP).apply {
        bottomMargin = dp(20)
    })
    screen.addView(moviesContent)
    screen.addView(showsContent)

    fun createPanel(title: String, subtitle: String): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(6))
            background = rounded(surface, 18f, goldDim, dp(1))
        }
        panel.addView(label(title, 12f, gold, medium, 0.12f))
        panel.addView(label(subtitle, 12f, muted, light).apply {
            setPadding(0, dp(5), 0, dp(16))
        })
        return panel
    }

    fun addEmptyMessage(panel: LinearLayout, message: String) {
        panel.addView(label(message, 14f, muted, light).apply {
            setPadding(dp(4), dp(14), dp(4), dp(22))
        })
    }

    fun styleRow(item: TextView) {
        item.apply {
            textSize = 16f
            setTextColor(ivory)
            setLineSpacing(dpf(3f), 1f)
            gravity = Gravity.CENTER_VERTICAL
            compoundDrawablePadding = dp(14)
            setPadding(dp(12), dp(12), dp(14), dp(12))
            isClickable = true
            isFocusable = true
        }
    }

    val moviesPanel = createPanel(
        "WATCHED MOVIES",
        "${numberFormat.format(watchedMovies.size)} films in your collection"
    )

    if (watchedMovies.isEmpty()) {
        addEmptyMessage(moviesPanel, "Your watched movies will appear here.")
    }

    addInBatches(scroll, moviesPanel, watchedMovies) { movie ->
        val item = TextView(this).apply {
            text = entryText(movie.title, movie.year, null, movie.rating)
        }
        styleRow(item)
        item.setOnClickListener {
            haptic(it)
            showMovieDetails(movie)
        }
        item.setOnLongClickListener {
            GoldDialogBuilder(this@showWatched)
                .setTitle(movie.title)
                .setItems(arrayOf("Mark as Unwatched")) { _, _ ->
                    movie.watched = false
                    saveMovies()
                    showWatched()
                }
                .show()
            true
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

        item.background = ripple(rounded(rowFill, 14f))
        moviesPanel.addView(item, LinearLayout.LayoutParams(MATCH, WRAP).apply {
            bottomMargin = dp(10)
        })
    }

    moviesContent.addView(moviesPanel)

    val showsPanel = createPanel(
        "COMPLETED TV SHOWS",
        "${numberFormat.format(completedShows.size)} fully completed series"
    )

    if (completedShows.isEmpty()) {
        addEmptyMessage(showsPanel, "Your completed TV shows will appear here.")
    }

    addInBatches(scroll, showsPanel, completedShows) { show ->
        val item = TextView(this).apply {
            text = entryText(show.title, show.year, show.episodes.size, null)
        }
        styleRow(item)
        item.setOnClickListener {
            haptic(it)
            showTVShowDetails(show)
        }
        item.setOnLongClickListener {
            GoldDialogBuilder(this@showWatched)
                .setTitle(show.title)
                .setMessage("Mark all episodes as unwatched?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Yes") { _, _ ->
                    show.episodes.forEach { it.watched = false }
                    saveTVShows()
                    showWatched()
                }
                .show()
            true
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

        item.background = ripple(rounded(rowFill, 14f))
        showsPanel.addView(item, LinearLayout.LayoutParams(MATCH, WRAP).apply {
            bottomMargin = dp(10)
        })
    }

    showsContent.addView(showsPanel)
    selectWatchedTab(true)

    screen.addView(
        label("Back to home", 15f, gold, medium, 0.04f).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = ripple(rounded(Color.TRANSPARENT, 28f, gold, dp(1)))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                haptic(it)
                recreate()
            }
        },
        LinearLayout.LayoutParams(MATCH, WRAP).apply {
            topMargin = dp(18)
            bottomMargin = dp(8)
        }
    )

    scroll.addView(screen)
    displayScrollablePage(scroll)
}

internal fun MainActivity.showWatchlist() {
    currentPage = "watchlist"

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
    val muted = Color.rgb(146, 139, 128)

    // ---- Typography ----------------------------------------------------------
    val serifBold = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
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

    fun entryText(title: String, year: Int, episodes: Int?, rating: Float?): CharSequence {
        val sb = android.text.SpannableStringBuilder()
        fun span(part: String, vararg spans: Any) {
            val from = sb.length
            sb.append(part)
            spans.forEach { sb.setSpan(it, from, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        }

        span(
            title,
            android.text.style.ForegroundColorSpan(ivory),
            android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
            android.text.style.TypefaceSpan("serif"),
            android.text.style.RelativeSizeSpan(1.08f)
        )

        val episodeText = episodes?.let {
            val noun = if (it == 1) "episode" else "episodes"
            "$it $noun"
        }
        val meta = listOfNotNull(year.takeIf { it > 0 }?.toString(), episodeText).joinToString("  ·  ")
        if (meta.isNotEmpty()) {
            span(
                "\n$meta",
                android.text.style.ForegroundColorSpan(muted),
                android.text.style.RelativeSizeSpan(0.82f)
            )
        }

        if (rating != null && rating > 0f) {
            val safe = rating.coerceIn(0f, 10f)
            val shown = if (safe % 1f == 0f) safe.toInt().toString()
            else String.format(java.util.Locale.US, "%.1f", safe)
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
        return sb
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
    screen.addView(label("‹  Home", 14f, gold, medium, 0.04f).apply {
        setPadding(0, dp(10), dp(24), dp(14))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            haptic(it)
            recreate()
        }
    })
    screen.addView(label("WATCHING", 10f, gold, medium, 0.22f))
    screen.addView(label("Watchlist", 34f, ivory, serifBold).apply { setPadding(0, dp(4), 0, dp(2)) })

    val countView = label("", 13f, muted, light)
    screen.addView(countView, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(22) })

    val watchlistMovies = movies.filter { it.inWatchlist }
    val watchlistShows = tvShows.filter { it.inWatchlist }

    val moviesContent = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val showsContent = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
    }

    // ---- Tabs ----------------------------------------------------------------
    val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

    fun createTab(text: String): TextView = label(text, 12f, muted, medium, 0.03f).apply {
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(15), dp(8), dp(15))
        isClickable = true
        isFocusable = true
    }

    val movieTab = createTab("")
    val showTab = createTab("")

    fun selectTab(moviesSelected: Boolean) {
        moviesContent.visibility = if (moviesSelected) View.VISIBLE else View.GONE
        showsContent.visibility = if (moviesSelected) View.GONE else View.VISIBLE

        movieTab.background = if (moviesSelected) rounded(surface, 14f, gold, dp(1)) else null
        showTab.background = if (!moviesSelected) rounded(surface, 14f, gold, dp(1)) else null

        movieTab.setTextColor(if (moviesSelected) gold else muted)
        showTab.setTextColor(if (!moviesSelected) gold else muted)
    }

    movieTab.setOnClickListener {
        haptic(it)
        selectTab(true)
    }
    showTab.setOnClickListener {
        haptic(it)
        selectTab(false)
    }

    tabs.addView(movieTab, LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(6) })
    tabs.addView(showTab, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(6) })

    screen.addView(tabs, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(20) })
    screen.addView(moviesContent)
    screen.addView(showsContent)

    // ---- Panels --------------------------------------------------------------
    fun createPanel(title: String): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(6))
            background = rounded(surface, 18f, goldDim, dp(1))
        }
        panel.addView(label(title, 12f, gold, medium, 0.12f))
        panel.addView(label("", 12f, muted, light).apply { setPadding(0, dp(5), 0, dp(16)) })
        return panel
    }

    fun addEmptyMessage(panel: LinearLayout, message: String) {
        panel.addView(label(message, 14f, muted, light).apply {
            setPadding(dp(4), dp(14), dp(4), dp(22))
        })
    }

    fun styleRow(item: TextView) {
        item.apply {
            textSize = 16f
            setTextColor(ivory)
            setLineSpacing(dpf(3f), 1f)
            gravity = Gravity.CENTER_VERTICAL
            compoundDrawablePadding = dp(14)
            setPadding(dp(12), dp(12), dp(14), dp(12))
            isClickable = true
            isFocusable = true
        }
    }

    val moviesPanel = createPanel("MOVIES TO WATCH")
    val showsPanel = createPanel("TV SHOWS TO WATCH")

    // Counts update in place when a title leaves the watchlist.
    fun refreshCounts() {
        val m = movies.count { it.inWatchlist }
        val t = tvShows.count { it.inWatchlist }
        countView.text = "${numberFormat.format(m + t)} titles saved for later"
        movieTab.text = "MOVIES  ·  ${numberFormat.format(m)}"
        showTab.text = "TV SHOWS  ·  ${numberFormat.format(t)}"
        (moviesPanel.getChildAt(1) as TextView).text = "${numberFormat.format(m)} films waiting for you"
        (showsPanel.getChildAt(1) as TextView).text = "${numberFormat.format(t)} series waiting for you"
    }
    refreshCounts()

    // ---- Movies --------------------------------------------------------------
    if (watchlistMovies.isEmpty()) {
        addEmptyMessage(moviesPanel, "Movies you save for later will appear here.")
    }

    addInBatches(scroll, moviesPanel, watchlistMovies) { movie ->
        if (!movie.inWatchlist) return@addInBatches

        val item = TextView(this).apply {
            text = entryText(movie.title, movie.year, null, movie.rating)
        }
        styleRow(item)
        item.setOnClickListener {
            haptic(it)
            showMovieDetails(movie)
        }
        item.setOnLongClickListener {
            GoldDialogBuilder(this@showWatchlist)
                .setTitle(movie.title)
                .setItems(arrayOf("Remove from Watchlist")) { _, _ ->
                    movie.inWatchlist = false
                    saveMovies()
                    (item.parent as? android.view.ViewGroup)?.removeView(item)
                    refreshCounts()
                    if (movies.none { it.inWatchlist }) {
                        addEmptyMessage(moviesPanel, "Movies you save for later will appear here.")
                    }
                }
                .show()
            true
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

        item.background = ripple(rounded(rowFill, 14f))
        moviesPanel.addView(item, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(10) })
    }
    moviesContent.addView(moviesPanel)

    // ---- TV shows ------------------------------------------------------------
    if (watchlistShows.isEmpty()) {
        addEmptyMessage(showsPanel, "TV shows you save for later will appear here.")
    }

    addInBatches(scroll, showsPanel, watchlistShows) { show ->
        if (!show.inWatchlist) return@addInBatches

        val item = TextView(this).apply {
            text = entryText(show.title, show.year, show.episodes.size.takeIf { it > 0 }, null)
        }
        styleRow(item)
        item.setOnClickListener {
            haptic(it)
            showTVShowDetails(show)
        }
        item.setOnLongClickListener {
            GoldDialogBuilder(this@showWatchlist)
                .setTitle(show.title)
                .setItems(arrayOf("Remove from Watchlist")) { _, _ ->
                    show.inWatchlist = false
                    saveTVShows()
                    (item.parent as? android.view.ViewGroup)?.removeView(item)
                    refreshCounts()
                    if (tvShows.none { it.inWatchlist }) {
                        addEmptyMessage(showsPanel, "TV shows you save for later will appear here.")
                    }
                }
                .show()
            true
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

        item.background = ripple(rounded(rowFill, 14f))
        showsPanel.addView(item, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(10) })
    }
    showsContent.addView(showsPanel)

    // Start on whichever tab actually has something in it.
    selectTab(watchlistMovies.isNotEmpty() || watchlistShows.isEmpty())

    // ---- Back (bottom, for long lists) ---------------------------------------
    screen.addView(
        label("Back to home", 15f, gold, medium, 0.04f).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = ripple(rounded(Color.TRANSPARENT, 28f, gold, dp(1)))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                haptic(it)
                recreate()
            }
        },
        LinearLayout.LayoutParams(MATCH, WRAP).apply {
            topMargin = dp(18)
            bottomMargin = dp(8)
        }
    )

    scroll.addView(screen)
    displayScrollablePage(scroll)
}

internal fun MainActivity.showCurrentlyWatching() {
    currentPage = "currentlyWatching"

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
    val muted = Color.rgb(146, 139, 128)

    // ---- Typography ----------------------------------------------------------
    val serifBold = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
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

    // Title, muted meta line, optional gold rating, optional gold accent line.
    fun entryText(title: String, year: Int, extra: String?, rating: Float?, accent: String? = null): CharSequence {
        val sb = android.text.SpannableStringBuilder()
        fun span(part: String, vararg spans: Any) {
            val from = sb.length
            sb.append(part)
            spans.forEach { sb.setSpan(it, from, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        }

        span(
            title,
            android.text.style.ForegroundColorSpan(ivory),
            android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
            android.text.style.TypefaceSpan("serif"),
            android.text.style.RelativeSizeSpan(1.08f)
        )

        val meta = listOfNotNull(year.takeIf { it > 0 }?.toString(), extra).joinToString("  ·  ")
        if (meta.isNotEmpty()) {
            span(
                "\n$meta",
                android.text.style.ForegroundColorSpan(muted),
                android.text.style.RelativeSizeSpan(0.82f)
            )
        }

        if (rating != null && rating > 0f) {
            val safe = rating.coerceIn(0f, 10f)
            val shown = if (safe % 1f == 0f) safe.toInt().toString()
            else String.format(java.util.Locale.US, "%.1f", safe)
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

        if (accent != null) {
            span(
                "\n$accent",
                android.text.style.ForegroundColorSpan(gold),
                android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                android.text.style.RelativeSizeSpan(0.74f)
            )
        }
        return sb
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
    screen.addView(label("‹  Home", 14f, gold, medium, 0.04f).apply {
        setPadding(0, dp(10), dp(24), dp(14))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            haptic(it)
            recreate()
        }
    })
    screen.addView(label("WATCHING", 10f, gold, medium, 0.22f))
    screen.addView(label("Currently Watching", 30f, ivory, serifBold).apply { setPadding(0, dp(4), 0, dp(2)) })

    val countView = label("", 13f, muted, light)
    screen.addView(countView, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(22) })

    val activeMovies = movies.filter { it.currentlyWatching }
    val activeShows = tvShows.filter { it.currentlyWatching }

    val moviesContent = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val showsContent = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
    }

    // ---- Tabs ----------------------------------------------------------------
    val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

    fun createTab(text: String): TextView = label(text, 12f, muted, medium, 0.03f).apply {
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(15), dp(8), dp(15))
        isClickable = true
        isFocusable = true
    }

    val movieTab = createTab("")
    val showTab = createTab("")

    fun selectTab(moviesSelected: Boolean) {
        moviesContent.visibility = if (moviesSelected) View.VISIBLE else View.GONE
        showsContent.visibility = if (moviesSelected) View.GONE else View.VISIBLE

        movieTab.background = if (moviesSelected) rounded(surface, 14f, gold, dp(1)) else null
        showTab.background = if (!moviesSelected) rounded(surface, 14f, gold, dp(1)) else null

        movieTab.setTextColor(if (moviesSelected) gold else muted)
        showTab.setTextColor(if (!moviesSelected) gold else muted)
    }

    movieTab.setOnClickListener {
        haptic(it)
        selectTab(true)
    }
    showTab.setOnClickListener {
        haptic(it)
        selectTab(false)
    }

    tabs.addView(movieTab, LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(6) })
    tabs.addView(showTab, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(6) })

    screen.addView(tabs, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(20) })
    screen.addView(moviesContent)
    screen.addView(showsContent)

    // ---- Panels --------------------------------------------------------------
    fun createPanel(title: String): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(6))
            background = rounded(surface, 18f, goldDim, dp(1))
        }
        panel.addView(label(title, 12f, gold, medium, 0.12f))
        panel.addView(label("", 12f, muted, light).apply { setPadding(0, dp(5), 0, dp(16)) })
        return panel
    }

    fun addEmptyMessage(panel: LinearLayout, message: String) {
        panel.addView(label(message, 14f, muted, light).apply {
            setPadding(dp(4), dp(14), dp(4), dp(22))
        })
    }

    fun styleRow(item: TextView) {
        item.apply {
            textSize = 16f
            setTextColor(ivory)
            setLineSpacing(dpf(3f), 1f)
            gravity = Gravity.CENTER_VERTICAL
            compoundDrawablePadding = dp(14)
            setPadding(dp(12), dp(12), dp(14), dp(12))
            isClickable = true
            isFocusable = true
        }
    }

    val moviesPanel = createPanel("MOVIES IN PROGRESS")
    val showsPanel = createPanel("TV SHOWS IN PROGRESS")
    val emptyMovies = "Nothing here yet. Long-press a movie and choose Add to Currently Watching."
    val emptyShows = "Nothing here yet. Long-press a TV show and choose Add to Currently Watching."

    fun refreshCounts() {
        val m = movies.count { it.currentlyWatching }
        val t = tvShows.count { it.currentlyWatching }
        countView.text = "${numberFormat.format(m + t)} active titles"
        movieTab.text = "MOVIES  ·  ${numberFormat.format(m)}"
        showTab.text = "TV SHOWS  ·  ${numberFormat.format(t)}"
        (moviesPanel.getChildAt(1) as TextView).text = "${numberFormat.format(m)} films you’re watching"
        (showsPanel.getChildAt(1) as TextView).text = "${numberFormat.format(t)} series you’re following"
    }
    refreshCounts()

    // ---- Movies --------------------------------------------------------------
    if (activeMovies.isEmpty()) addEmptyMessage(moviesPanel, emptyMovies)

    addInBatches(scroll, moviesPanel, activeMovies) { movie ->
        if (!movie.currentlyWatching) return@addInBatches

        val item = TextView(this).apply {
            text = entryText(movie.title, movie.year, null, movie.rating)
        }
        styleRow(item)
        item.setOnClickListener {
            haptic(it)
            showMovieDetails(movie)
        }
        item.setOnLongClickListener {
            GoldDialogBuilder(this@showCurrentlyWatching)
                .setTitle(movie.title)
                .setItems(arrayOf("Remove from Currently Watching")) { _, _ ->
                    movie.currentlyWatching = false
                    saveMovies()
                    (item.parent as? android.view.ViewGroup)?.removeView(item)
                    refreshCounts()
                    if (movies.none { it.currentlyWatching }) addEmptyMessage(moviesPanel, emptyMovies)
                }
                .show()
            true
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

        item.background = ripple(rounded(rowFill, 14f))
        moviesPanel.addView(item, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(10) })
    }
    moviesContent.addView(moviesPanel)

    // ---- TV shows ------------------------------------------------------------
    if (activeShows.isEmpty()) addEmptyMessage(showsPanel, emptyShows)

    addInBatches(scroll, showsPanel, activeShows) { show ->
        if (!show.currentlyWatching) return@addInBatches

        val total = show.episodes.size
        val watched = show.episodes.count { it.watched }
        val progressText = if (total > 0) "$watched of $total watched" else null

        val item = TextView(this).apply {
            text = entryText(show.title, show.year, progressText, null)
        }
        styleRow(item)
        item.setOnClickListener {
            haptic(it)
            showTVShowDetails(show)
        }
        item.setOnLongClickListener {
            GoldDialogBuilder(this@showCurrentlyWatching)
                .setTitle(show.title)
                .setItems(arrayOf("Remove from Currently Watching")) { _, _ ->
                    show.currentlyWatching = false
                    saveTVShows()
                    (item.parent as? android.view.ViewGroup)?.removeView(item)
                    refreshCounts()
                    if (tvShows.none { it.currentlyWatching }) addEmptyMessage(showsPanel, emptyShows)
                }
                .show()
            true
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

        item.background = ripple(rounded(rowFill, 14f))
        showsPanel.addView(item, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(10) })
    }
    showsContent.addView(showsPanel)

    selectTab(activeMovies.isNotEmpty() || activeShows.isEmpty())

    // ---- Back (bottom) -------------------------------------------------------
    screen.addView(
        label("Back to home", 15f, gold, medium, 0.04f).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = ripple(rounded(Color.TRANSPARENT, 28f, gold, dp(1)))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                haptic(it)
                recreate()
            }
        },
        LinearLayout.LayoutParams(MATCH, WRAP).apply {
            topMargin = dp(18)
            bottomMargin = dp(8)
        }
    )

    scroll.addView(screen)
    displayScrollablePage(scroll)
}

internal fun MainActivity.showContinueWatching() {
    currentPage = "continueWatching"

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
    val muted = Color.rgb(146, 139, 128)

    // ---- Typography ----------------------------------------------------------
    val serifBold = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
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

    // Title, muted meta line, optional gold rating, optional gold accent line.
    fun entryText(title: String, year: Int, extra: String?, rating: Float?, accent: String? = null): CharSequence {
        val sb = android.text.SpannableStringBuilder()
        fun span(part: String, vararg spans: Any) {
            val from = sb.length
            sb.append(part)
            spans.forEach { sb.setSpan(it, from, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        }

        span(
            title,
            android.text.style.ForegroundColorSpan(ivory),
            android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
            android.text.style.TypefaceSpan("serif"),
            android.text.style.RelativeSizeSpan(1.08f)
        )

        val meta = listOfNotNull(year.takeIf { it > 0 }?.toString(), extra).joinToString("  ·  ")
        if (meta.isNotEmpty()) {
            span(
                "\n$meta",
                android.text.style.ForegroundColorSpan(muted),
                android.text.style.RelativeSizeSpan(0.82f)
            )
        }

        if (rating != null && rating > 0f) {
            val safe = rating.coerceIn(0f, 10f)
            val shown = if (safe % 1f == 0f) safe.toInt().toString()
            else String.format(java.util.Locale.US, "%.1f", safe)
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

        if (accent != null) {
            span(
                "\n$accent",
                android.text.style.ForegroundColorSpan(gold),
                android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                android.text.style.RelativeSizeSpan(0.74f)
            )
        }
        return sb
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
    screen.addView(label("‹  Home", 14f, gold, medium, 0.04f).apply {
        setPadding(0, dp(10), dp(24), dp(14))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            haptic(it)
            recreate()
        }
    })
    screen.addView(label("WATCHING", 10f, gold, medium, 0.22f))
    screen.addView(label("Continue Watching", 30f, ivory, serifBold).apply { setPadding(0, dp(4), 0, dp(2)) })

    val countView = label("", 13f, muted, light)
    screen.addView(countView, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(22) })

    // A show belongs here when it has progress and episodes still to watch.
    fun isInProgress(show: TVShow) =
        show.episodes.isNotEmpty() &&
            show.episodes.any { it.watched } &&
            show.episodes.any { !it.watched }

    fun nextEpisodeOf(show: TVShow): TVEpisode? = show.episodes
        .filter { !it.watched }
        .sortedWith(compareBy<TVEpisode> { it.season }.thenBy { it.episode })
        .firstOrNull()

    // Closest to finishing first.
    val inProgress = tvShows
        .filter { isInProgress(it) }
        .sortedWith(
            compareByDescending<TVShow> { sh -> sh.episodes.count { it.watched } * 100 / sh.episodes.size }
                .thenBy { it.title.lowercase() }
        )

    fun refreshCount() {
        val n = tvShows.count { isInProgress(it) }
        countView.text = if (n == 1) "1 show to pick up" else "${numberFormat.format(n)} shows to pick up"
    }
    refreshCount()

    val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    screen.addView(list)

    val emptyMessage = "Nothing to continue yet. Watch an episode of a TV show and it will appear here."
    fun addEmpty() {
        list.addView(label(emptyMessage, 15f, muted, light).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(40), dp(12), dp(40))
        })
    }
    if (inProgress.isEmpty()) addEmpty()

    addInBatches(scroll, list, inProgress) { show ->
        if (!isInProgress(show)) return@addInBatches

        val item = TextView(this).apply {
            textSize = 16f
            setTextColor(ivory)
            setLineSpacing(dpf(3f), 1f)
            gravity = Gravity.CENTER_VERTICAL
            compoundDrawablePadding = dp(14)
            setPadding(0, 0, 0, 0)
        }

        val bar = android.widget.ProgressBar(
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

        val action = label("", 14f, gold, medium, 0.04f).apply {
            setPadding(0, dp(12), dp(16), dp(2))
            isClickable = true
            isFocusable = true
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(14), dp(12))
            background = ripple(rounded(surface, 16f, goldDim, dp(1)))
            isClickable = true
            isFocusable = true
            contentDescription = show.title
            setOnClickListener {
                haptic(it)
                showTVShowDetails(show)
            }
        }

        // Rewrites the card from the show's current progress; removes it once finished.
        fun bind() {
            val next = nextEpisodeOf(show)
            if (next == null || !isInProgress(show)) {
                (card.parent as? android.view.ViewGroup)?.removeView(card)
                refreshCount()
                if (tvShows.none { isInProgress(it) }) addEmpty()
                return
            }
            val total = show.episodes.size
            val watched = show.episodes.count { it.watched }
            val percent = watched * 100 / total
            item.text = entryText(
                show.title,
                show.year,
                "$watched of $total episodes watched  ·  $percent%",
                null,
                "NEXT UP  ·  S${next.season} E${next.episode}"
            )
            bar.progress = percent
            action.text = "✓  Mark S${next.season} E${next.episode} watched"
            refreshCount()
        }

        action.setOnClickListener {
            haptic(it)
            val next = nextEpisodeOf(show) ?: return@setOnClickListener
            next.watched = true
            saveTVShows()
            bind()
        }

        card.addView(item, LinearLayout.LayoutParams(MATCH, WRAP))
        card.addView(bar, LinearLayout.LayoutParams(MATCH, dp(5)).apply { topMargin = dp(12) })
        card.addView(action)

        bind()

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

        list.addView(card, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(12) })
    }

    // ---- Back (bottom) -------------------------------------------------------
    screen.addView(
        label("Back to home", 15f, gold, medium, 0.04f).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = ripple(rounded(Color.TRANSPARENT, 28f, gold, dp(1)))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                haptic(it)
                recreate()
            }
        },
        LinearLayout.LayoutParams(MATCH, WRAP).apply {
            topMargin = dp(18)
            bottomMargin = dp(8)
        }
    )

    scroll.addView(screen)
    displayScrollablePage(scroll)
}
