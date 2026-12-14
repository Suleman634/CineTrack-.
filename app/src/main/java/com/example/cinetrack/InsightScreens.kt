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


internal fun MainActivity.showRatingsReviews() {
    currentPage = "ratings"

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

    fun field(hintText: String): EditText = EditText(this).apply {
        hint = hintText
        setSingleLine(true)
        inputType = android.text.InputType.TYPE_CLASS_TEXT
        setHintTextColor(muted)
        setTextColor(ivory)
        textSize = 16f
        typeface = light
        setPadding(dp(16), dp(13), dp(16), dp(13))
        background = rounded(surface, 14f, goldDim, dp(1))
    }

    fun ratingText(r: Float): String {
        val safe = r.coerceIn(0f, 10f)
        return if (safe % 1f == 0f) safe.toInt().toString()
        else String.format(java.util.Locale.US, "%.1f", safe)
    }

    // One row per title, whether it is a movie or a TV show.
    data class RatingEntry(
        val title: String,
        val year: Int,
        val isTV: Boolean,
        var rating: Float,
        var review: String,
        val posterPath: String,
        val savePoster: (String) -> Unit,
        val save: (Float, String) -> Unit
    )

    fun rowText(e: RatingEntry): CharSequence {
        val sb = android.text.SpannableStringBuilder()
        fun span(part: String, vararg spans: Any) {
            val from = sb.length
            sb.append(part)
            spans.forEach { sb.setSpan(it, from, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        }

        span(
            e.title,
            android.text.style.ForegroundColorSpan(ivory),
            android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
            android.text.style.TypefaceSpan("serif"),
            android.text.style.RelativeSizeSpan(1.08f)
        )
        if (e.year > 0) {
            span(
                "\n${e.year}",
                android.text.style.ForegroundColorSpan(muted),
                android.text.style.RelativeSizeSpan(0.82f)
            )
        }
        if (e.rating > 0f) {
            span(
                "\n★ ${ratingText(e.rating)}",
                android.text.style.ForegroundColorSpan(gold),
                android.text.style.RelativeSizeSpan(0.9f)
            )
            span(
                " / 10",
                android.text.style.ForegroundColorSpan(muted),
                android.text.style.RelativeSizeSpan(0.75f)
            )
        } else {
            span(
                "\nNot rated",
                android.text.style.ForegroundColorSpan(muted),
                android.text.style.StyleSpan(android.graphics.Typeface.ITALIC),
                android.text.style.RelativeSizeSpan(0.85f)
            )
        }
        if (e.review.isNotBlank()) {
            val trimmed = e.review.trim()
            val excerpt = if (trimmed.length > 140) trimmed.take(140).trimEnd() + "…" else trimmed
            span(
                "\n“$excerpt”",
                android.text.style.ForegroundColorSpan(body),
                android.text.style.StyleSpan(android.graphics.Typeface.ITALIC),
                android.text.style.RelativeSizeSpan(0.88f)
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
    screen.addView(label("INSIGHTS", 10f, gold, medium, 0.22f))
    screen.addView(label("Ratings & Reviews", 30f, ivory, serifBold).apply { setPadding(0, dp(4), 0, dp(2)) })

    val summaryView = label("", 13f, muted, light)
    screen.addView(summaryView, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(22) })

    fun updateSummary() {
        val rated = movies.count { it.rating > 0f } + tvShows.count { it.rating > 0f }
        val reviewed = movies.count { it.review.isNotBlank() } + tvShows.count { it.review.isNotBlank() }
        summaryView.text = "${numberFormat.format(rated)} rated  ·  ${numberFormat.format(reviewed)} reviewed"
    }
    updateSummary()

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

    val movieTab = createTab("MOVIES  ·  ${numberFormat.format(movies.size)}")
    val showTab = createTab("TV SHOWS  ·  ${numberFormat.format(tvShows.size)}")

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

    screen.addView(tabs, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(18) })
    screen.addView(moviesContent)
    screen.addView(showsContent)

    // ---- Rating and review editor -----------------------------------------------
    fun openEditor(e: RatingEntry, onSaved: () -> Unit) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(4), dp(4), 0)
        }

        val ratingInput = EditText(this).apply {
            hint = "Rating (0–10)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (e.rating > 0f) ratingText(e.rating) else "")
        }

        val reviewInput = EditText(this).apply {
            hint = "Write your review"
            setText(e.review)
            minLines = 3
            gravity = Gravity.TOP
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }

        layout.addView(ratingInput)
        layout.addView(reviewInput)

        GoldDialogBuilder(this)
            .setTitle("Review: ${e.title}")
            .setView(layout)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val raw = ratingInput.text.toString().trim()
                val newRating = if (raw.isEmpty()) 0f else raw.toFloatOrNull()

                if (newRating != null && newRating in 0f..10f) {
                    val newReview = reviewInput.text.toString().trim()
                    e.save(newRating, newReview)
                    e.rating = newRating
                    e.review = newReview
                    updateSummary()
                    onSaved()
                } else {
                    Toast.makeText(this, "Enter a rating from 0 to 10", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    // ---- One searchable, filterable list per tab ------------------------------------
    fun buildTab(host: LinearLayout, entries: List<RatingEntry>, emptyText: String) {
        if (entries.isEmpty()) {
            host.addView(label(emptyText, 15f, muted, light).apply {
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(36), dp(12), dp(36))
            })
            return
        }

        var filter = "All"
        val search = field("Search titles")
        host.addView(search, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(14) })

        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val chips = mutableListOf<TextView>()
        fun updateChips() {
            chips.forEach { chip ->
                val selected = chip.text.toString() == filter
                chip.setTextColor(if (selected) ink else muted)
                chip.background = if (selected) rounded(gold, 20f)
                else rounded(Color.TRANSPARENT, 20f, goldDim, dp(1))
            }
        }

        val resultLabel = label("", 12f, muted, light).apply { setPadding(0, dp(16), 0, dp(12)) }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        fun refresh(query: String) {
            list.removeAllViews()

            val matches = entries.filter { e ->
                e.title.contains(query, ignoreCase = true) &&
                    when (filter) {
                        "Rated" -> e.rating > 0f
                        "Unrated" -> e.rating <= 0f
                        "Reviewed" -> e.review.isNotBlank()
                        else -> true
                    }
            }
            val shown = if (filter == "Rated") {
                matches.sortedWith(compareByDescending<RatingEntry> { it.rating }.thenBy { it.title.lowercase() })
            } else {
                matches.sortedBy { it.title.lowercase() }
            }

            resultLabel.text = "${numberFormat.format(shown.size)} of ${numberFormat.format(entries.size)} titles"

            if (shown.isEmpty()) {
                list.addView(label("No titles match.", 15f, muted, light).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(12), dp(28), dp(12), dp(28))
                })
                return
            }

            addInBatches(scroll, list, shown) { e ->
                val item = TextView(this).apply {
                    text = rowText(e)
                    textSize = 16f
                    setTextColor(ivory)
                    setLineSpacing(dpf(3f), 1f)
                    gravity = Gravity.CENTER_VERTICAL
                    compoundDrawablePadding = dp(14)
                    setPadding(dp(12), dp(12), dp(14), dp(12))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        haptic(it)
                        openEditor(e) { refresh(search.text.toString()) }
                    }
                }

                loadPosterIntoTextView(
                    item,
                    e.title,
                    e.isTV,
                    e.posterPath,
                    displayWidthDp = 76,
                    displayHeightDp = 114,
                    onPosterPathFound = e.savePoster
                )

                item.background = ripple(
                    rounded(rowFill, 14f, if (e.rating > 0f) Color.argb(130, 212, 180, 131) else goldDim, dp(1))
                )
                list.addView(item, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(10) })
            }
        }

        listOf("All", "Rated", "Unrated", "Reviewed").forEach { name ->
            val chip = label(name, 13f, muted, medium).apply {
                setPadding(dp(16), dp(9), dp(16), dp(9))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    haptic(it)
                    filter = name
                    updateChips()
                    refresh(search.text.toString())
                }
            }
            chips.add(chip)
            chipRow.addView(chip, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = dp(8) })
        }
        host.addView(chipRow)
        host.addView(resultLabel)
        host.addView(list)
        updateChips()

        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                refresh(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })

        refresh("")
    }

    val movieEntries = movies.map { movie ->
        RatingEntry(
            movie.title, movie.year, false, movie.rating, movie.review, movie.posterPath,
            { path ->
                movie.posterPath = path
                saveMovies()
            },
            { rating, review ->
                movie.rating = rating
                movie.review = review
                saveMovies()
            }
        )
    }
    val showEntries = tvShows.map { show ->
        RatingEntry(
            show.title, show.year, true, show.rating, show.review, show.posterPath,
            { path ->
                show.posterPath = path
                saveTVShows()
            },
            { rating, review ->
                show.rating = rating
                show.review = review
                saveTVShows()
            }
        )
    }

    buildTab(moviesContent, movieEntries, "No movies in your library yet.")
    buildTab(showsContent, showEntries, "No TV shows in your library yet.")
    selectTab(true)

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

internal fun MainActivity.showStatistics() {
    currentPage = "statistics"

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
    val goldTrack = Color.argb(40, 212, 180, 131)
    val ivory = Color.rgb(242, 237, 228)
    val body = Color.rgb(214, 208, 198)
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

    // ---- Data ------------------------------------------------------------------
    fun getGenres(items: List<String>): List<Pair<String, Int>> {
        return items
            .flatMap { it.split(",") }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .toList()
            .sortedByDescending { it.second }
            .take(8)
    }

    fun getRatingDistribution(ratings: List<Float>): List<Pair<String, Int>> {
        return ratings
            .filter { it > 0f }
            .groupingBy { ((it + 0.5f).toInt()).coerceIn(1, 10) }
            .eachCount()
            .toList()
            .sortedByDescending { it.first }
            .map { (score, count) -> "$score / 10" to count }
    }

    val watchedMovies = movies.filter { it.watched }
    val watchedEpisodes = tvShows.sumOf { show -> show.episodes.count { it.watched } }
    val totalEpisodes = tvShows.sumOf { show -> show.episodes.size }

    val movieRatings = movies.map { it.rating }.filter { it > 0f }
    val tvRatings = tvShows.map { it.rating }.filter { it > 0f }

    val movieAverage = if (movieRatings.isNotEmpty()) {
        String.format(java.util.Locale.US, "%.1f / 10", movieRatings.average())
    } else "No ratings"

    val tvAverage = if (tvRatings.isNotEmpty()) {
        String.format(java.util.Locale.US, "%.1f / 10", tvRatings.average())
    } else "No ratings"

    val runtimeKnown = watchedMovies.count { it.runtime > 0 }
    val movieWatchMinutes = watchedMovies.filter { it.runtime > 0 }.sumOf { it.runtime }
    val tvWatchMinutes = watchedEpisodes * 45

    val movieYears = watchedMovies
        .filter { it.year > 0 }
        .groupingBy { it.year }
        .eachCount()
        .toList()
        .sortedByDescending { it.first }
        .map { (year, count) -> year.toString() to count }

    val movieProgress = if (movies.isNotEmpty()) watchedMovies.size * 100 / movies.size else 0
    val episodeProgress = if (totalEpisodes > 0) watchedEpisodes * 100 / totalEpisodes else 0

    // ---- Screen ----------------------------------------------------------------
    val scroll = ScrollView(this).apply {
        isVerticalScrollBarEnabled = false
        setBackgroundColor(ink)
    }
    val screen = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(22), dp(20), dp(24))
        setBackgroundColor(ink)
    }

    fun lp(bottom: Int = 0) =
        LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(bottom) }

    // A card of big figures separated by hairlines.
    fun figureLedger(parent: LinearLayout, items: List<Pair<String, String>>, columns: Int) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(surface, 18f, goldDim, dp(1))
        }
        items.chunked(columns).forEachIndexed { rowIndex, chunk ->
            if (rowIndex > 0) {
                card.addView(
                    View(this).apply { setBackgroundColor(goldDim) },
                    LinearLayout.LayoutParams(MATCH, dp(1)).apply {
                        leftMargin = dp(16)
                        rightMargin = dp(16)
                    }
                )
            }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (col in 0 until columns) {
                if (col > 0) {
                    row.addView(
                        View(this).apply { setBackgroundColor(goldDim) },
                        LinearLayout.LayoutParams(dp(1), MATCH).apply {
                            topMargin = dp(14)
                            bottomMargin = dp(14)
                        }
                    )
                }
                val cell = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(18), dp(8), dp(16))
                }
                val item = chunk.getOrNull(col)
                if (item != null) {
                    cell.contentDescription = "${item.first} ${item.second}"
                    cell.addView(label(item.first, if (item.first.length > 8) 21f else 26f, ivory, serifBold).apply {
                        gravity = Gravity.CENTER
                    })
                    cell.addView(label(item.second.uppercase(), 10f, gold, medium, 0.14f).apply {
                        gravity = Gravity.CENTER
                        setPadding(0, dp(5), 0, 0)
                    })
                }
                row.addView(cell, LinearLayout.LayoutParams(0, WRAP, 1f))
            }
            card.addView(row, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        parent.addView(card, lp(10))
    }

    fun note(parent: LinearLayout, text: String) {
        parent.addView(label(text, 12f, muted, light).apply {
            setPadding(dp(4), 0, dp(4), dp(14))
        })
    }

    fun panel(parent: LinearLayout, title: String): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(12))
            background = rounded(surface, 18f, goldDim, dp(1))
        }
        box.addView(label(title.uppercase(), 12f, gold, medium, 0.12f).apply {
            setPadding(0, 0, 0, dp(10))
        })
        parent.addView(box, lp(14))
        return box
    }

    fun barTrack(fraction: Float): LinearLayout {
        val f = fraction.coerceIn(0f, 1f)
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(goldTrack, 4f)
            addView(
                View(this@showStatistics).apply { background = rounded(gold, 4f) },
                LinearLayout.LayoutParams(0, MATCH, f)
            )
            addView(View(this@showStatistics), LinearLayout.LayoutParams(0, MATCH, 1f - f))
        }
    }

    fun progressRow(parent: LinearLayout, name: String, valueText: String, percent: Int) {
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        head.addView(label(name, 13f, body, light), LinearLayout.LayoutParams(0, WRAP, 1f))
        head.addView(label(valueText, 13f, gold, medium))
        parent.addView(head)
        parent.addView(
            barTrack(percent / 100f),
            LinearLayout.LayoutParams(MATCH, dp(6)).apply {
                topMargin = dp(10)
                bottomMargin = dp(8)
            }
        )
    }

    // Horizontal bars, longest first. Long lists show a few rows and expand on tap.
    fun addBars(parent: LinearLayout, entries: List<Pair<String, Int>>, limit: Int = Int.MAX_VALUE) {
        if (entries.isEmpty()) {
            parent.addView(label("No data yet.", 14f, muted, light).apply { setPadding(0, dp(4), 0, dp(10)) })
            return
        }
        val max = entries.maxOf { it.second }.coerceAtLeast(1)
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        fun addRow(entry: Pair<String, Int>) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(6))
                contentDescription = "${entry.first}: ${entry.second}"
            }
            row.addView(
                label(entry.first, 13f, body, light).apply {
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                },
                LinearLayout.LayoutParams(dp(96), WRAP)
            )
            row.addView(
                barTrack((entry.second.toFloat() / max).coerceAtLeast(0.04f)),
                LinearLayout.LayoutParams(0, dp(8), 1f).apply {
                    marginStart = dp(8)
                    marginEnd = dp(10)
                }
            )
            row.addView(label(numberFormat.format(entry.second), 13f, ivory, medium).apply {
                gravity = Gravity.END
                minWidth = dp(34)
            })
            rows.addView(row)
        }

        entries.take(limit).forEach { addRow(it) }
        parent.addView(rows)

        if (entries.size > limit) {
            val more = label("Show all ${entries.size}", 13f, gold, medium, 0.04f).apply {
                setPadding(0, dp(10), dp(16), dp(10))
                isClickable = true
                isFocusable = true
            }
            more.setOnClickListener {
                haptic(it)
                entries.drop(limit).forEach { entry -> addRow(entry) }
                (more.parent as? android.view.ViewGroup)?.removeView(more)
            }
            parent.addView(more)
        }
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
    screen.addView(label("INSIGHTS", 10f, gold, medium, 0.22f))
    screen.addView(label("Statistics", 34f, ivory, serifBold).apply { setPadding(0, dp(4), 0, dp(2)) })
    screen.addView(label("A look at your viewing.", 13f, muted, light), lp(20))

    // ---- Overview --------------------------------------------------------------
    figureLedger(
        screen,
        listOf(
            numberFormat.format(movies.size + tvShows.size) to "Titles",
            numberFormat.format(movies.size) to "Movies",
            numberFormat.format(tvShows.size) to "TV shows"
        ),
        3
    )

    // ---- Tabs ------------------------------------------------------------------
    val movieStats = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val tvStats = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
    }

    val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    fun createTab(text: String): TextView = label(text, 12f, muted, medium, 0.03f).apply {
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(15), dp(8), dp(15))
        isClickable = true
        isFocusable = true
    }
    val movieTab = createTab("MOVIES")
    val showTab = createTab("TV SHOWS")

    fun selectTab(moviesSelected: Boolean) {
        movieStats.visibility = if (moviesSelected) View.VISIBLE else View.GONE
        tvStats.visibility = if (moviesSelected) View.GONE else View.VISIBLE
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

    screen.addView(tabs, LinearLayout.LayoutParams(MATCH, WRAP).apply {
        topMargin = dp(10)
        bottomMargin = dp(18)
    })
    screen.addView(movieStats)
    screen.addView(tvStats)

    // ---- Movies ----------------------------------------------------------------
    figureLedger(
        movieStats,
        listOf(
            "${watchedMovies.size}/${movies.size}" to "Watched",
            movies.count { it.inWatchlist }.toString() to "Watchlist",
            movieAverage to "Average rating",
            movieRatings.size.toString() to "Rated",
            "${movieWatchMinutes / 60}h ${movieWatchMinutes % 60}m" to "Watch time",
            "$runtimeKnown/${watchedMovies.size}" to "Runtimes known"
        ),
        2
    )
    if (runtimeKnown < watchedMovies.size) {
        note(
            movieStats,
            "Watch time counts the $runtimeKnown of ${watchedMovies.size} watched movies with a known runtime."
        )
    }

    val movieProgressPanel = panel(movieStats, "Progress")
    progressRow(movieProgressPanel, "Movies watched", "${watchedMovies.size} of ${movies.size}  ·  $movieProgress%", movieProgress)

    addBars(panel(movieStats, "Top genres"), getGenres(movies.map { it.genres }))
    addBars(panel(movieStats, "Your ratings"), getRatingDistribution(movies.map { it.rating }))
    addBars(panel(movieStats, "Watched by release year"), movieYears, 12)

    // ---- TV shows --------------------------------------------------------------
    figureLedger(
        tvStats,
        listOf(
            tvShows.size.toString() to "TV shows",
            tvShows.count { it.inWatchlist }.toString() to "Watchlist",
            numberFormat.format(totalEpisodes) to "Episodes",
            numberFormat.format(watchedEpisodes) to "Episodes seen",
            tvAverage to "Average rating",
            "${tvWatchMinutes / 60}h ${tvWatchMinutes % 60}m" to "Watch time"
        ),
        2
    )
    note(tvStats, "Watch time is estimated at 45 minutes per episode.")

    val tvProgressPanel = panel(tvStats, "Progress")
    progressRow(
        tvProgressPanel,
        "Episodes watched",
        "${numberFormat.format(watchedEpisodes)} of ${numberFormat.format(totalEpisodes)}  ·  $episodeProgress%",
        episodeProgress
    )

    addBars(panel(tvStats, "Top genres"), getGenres(tvShows.map { it.genres }))
    addBars(panel(tvStats, "Your ratings"), getRatingDistribution(tvShows.map { it.rating }))

    selectTab(true)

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
            topMargin = dp(10)
            bottomMargin = dp(8)
        }
    )

    scroll.addView(screen)
    displayScrollablePage(scroll)
}

internal fun MainActivity.showReleaseCalendar() {
    currentPage = "releaseCalendar"

    data class CalendarEvent(
        val title: String,
        val date: String,
        val description: String,
        val type: String
    )

    val prefs = getSharedPreferences(
        "CineTrackReleaseCalendar",
        android.content.Context.MODE_PRIVATE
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
    val gold = Color.rgb(212, 180, 131)
    val goldDim = Color.argb(80, 212, 180, 131)
    val ivory = Color.rgb(242, 237, 228)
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
            showingMovies = false
            showingTVDetails = false
            recreate()
        }
    })
    screen.addView(label("INSIGHTS", 10f, gold, medium, 0.22f))
    screen.addView(label("Release Calendar", 30f, ivory, serifBold).apply { setPadding(0, dp(4), 0, dp(4)) })
    screen.addView(
        label("Upcoming releases from your saved movies and TV shows.", 13f, muted, light),
        LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(16) }
    )

    val statusRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val status = label("Loading your calendar...", 13f, muted, serifItalic)
    statusRow.addView(status, LinearLayout.LayoutParams(0, WRAP, 1f))
    statusRow.addView(label("Refresh", 13f, gold, medium, 0.04f).apply {
        setPadding(dp(16), dp(8), 0, dp(8))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            haptic(it)
            prefs.edit().putLong("lastRefresh", 0L).apply()
            showReleaseCalendar()
        }
    })
    screen.addView(statusRow, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(12) })

    // ---- Release reminders switch ---------------------------------------------
    val remindersCard = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = rounded(surface, 16f, goldDim, dp(1))
    }
    remindersCard.addView(
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(label("Release reminders", 15f, ivory, medium))
            addView(label("A notification at 9:00 on release day", 12f, muted, light).apply {
                setPadding(0, dp(3), 0, 0)
            })
        },
        LinearLayout.LayoutParams(0, WRAP, 1f)
    )

    val notificationsAllowed = android.os.Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission("android.permission.POST_NOTIFICATIONS") ==
        android.content.pm.PackageManager.PERMISSION_GRANTED

    val reminderSwitch = android.widget.Switch(this).apply {
        isChecked = ReleaseReminders.isEnabled(this@showReleaseCalendar) && notificationsAllowed
        val states = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(-android.R.attr.state_checked)
        )
        thumbTintList = android.content.res.ColorStateList(states, intArrayOf(gold, muted))
        trackTintList = android.content.res.ColorStateList(
            states,
            intArrayOf(Color.argb(120, 212, 180, 131), Color.rgb(50, 47, 43))
        )
    }
    remindersCard.addView(reminderSwitch)

    reminderSwitch.setOnCheckedChangeListener { _, checked ->
        haptic(reminderSwitch)
        if (checked) {
            if (!notificationsAllowed) {
                requestPermissions(
                    arrayOf("android.permission.POST_NOTIFICATIONS"),
                    ReleaseReminders.PERMISSION_REQUEST
                )
            } else {
                ReleaseReminders.setEnabled(this@showReleaseCalendar, true)
                ReleaseReminders.schedule(this@showReleaseCalendar)
                Toast.makeText(this@showReleaseCalendar, "Release reminders are on", Toast.LENGTH_SHORT).show()
            }
        } else {
            ReleaseReminders.setEnabled(this@showReleaseCalendar, false)
            ReleaseReminders.schedule(this@showReleaseCalendar)
            Toast.makeText(this@showReleaseCalendar, "Release reminders are off", Toast.LENGTH_SHORT).show()
        }
    }
    screen.addView(remindersCard, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(16) })

    val eventsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    screen.addView(eventsBox, LinearLayout.LayoutParams(MATCH, WRAP))

    screen.addView(
        label("Back to home", 15f, gold, medium, 0.04f).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = ripple(rounded(Color.TRANSPARENT, 28f, gold, dp(1)))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                haptic(it)
                showingMovies = false
                showingTVDetails = false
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

    val savedMovies = movies.toList()
    val savedShows = tvShows.toList()

    // Groups events by month, with a date block, type, title and a relative date.
    fun renderEvents(events: List<CalendarEvent>) {
        eventsBox.removeAllViews()

        val today = java.time.LocalDate.now()
        val dated = events.mapNotNull { event ->
            try {
                event to java.time.LocalDate.parse(event.date)
            } catch (_: Exception) {
                null
            }
        }.sortedBy { it.second }

        if (dated.isEmpty()) {
            eventsBox.addView(
                label(
                    "No confirmed upcoming releases were found in your library.",
                    15f, muted, serifItalic
                ).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(16), dp(36), dp(16), dp(36))
                    background = rounded(surface, 16f, goldDim, dp(1))
                },
                LinearLayout.LayoutParams(MATCH, WRAP)
            )
            return
        }

        val monthFormat = java.time.format.DateTimeFormatter.ofPattern(
            "MMMM yyyy", java.util.Locale.getDefault()
        )
        val shortMonth = java.time.format.DateTimeFormatter.ofPattern(
            "MMM", java.util.Locale.getDefault()
        )
        val longDate = java.time.format.DateTimeFormatter.ofPattern(
            "MMM d, yyyy", java.util.Locale.getDefault()
        )

        var currentMonth: java.time.YearMonth? = null

        for ((event, date) in dated) {
            val month = java.time.YearMonth.from(date)
            if (month != currentMonth) {
                currentMonth = month
                eventsBox.addView(
                    label(month.format(monthFormat), 20f, ivory, serif).apply {
                        setPadding(0, dp(12), 0, dp(10))
                    },
                    LinearLayout.LayoutParams(MATCH, WRAP)
                )
            }

            val days = java.time.temporal.ChronoUnit.DAYS.between(today, date)
            val relative = when (days) {
                0L -> "Today"
                1L -> "Tomorrow"
                else -> "In $days days"
            }
            val typeText = if (event.type.contains("TV", ignoreCase = true)) "TV EPISODE" else "MOVIE"

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(14), dp(16), dp(14))
                background = rounded(surface, 16f, goldDim, dp(1))
                contentDescription = "${event.title}, ${date.format(longDate)}, $relative"
            }

            card.addView(
                LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    addView(label(date.dayOfMonth.toString(), 26f, gold, serifBold).apply {
                        gravity = Gravity.CENTER
                    })
                    addView(label(date.format(shortMonth).uppercase(), 10f, muted, medium, 0.14f).apply {
                        gravity = Gravity.CENTER
                    })
                },
                LinearLayout.LayoutParams(dp(52), WRAP)
            )

            card.addView(
                View(this).apply { setBackgroundColor(goldDim) },
                LinearLayout.LayoutParams(dp(1), dp(52)).apply {
                    marginStart = dp(12)
                    marginEnd = dp(14)
                }
            )

            card.addView(
                LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(label(typeText, 10f, gold, medium, 0.16f))
                    addView(label(event.title, 17f, ivory, serifBold).apply {
                        setPadding(0, dp(3), 0, dp(2))
                    })
                    if (event.description.isNotBlank()) {
                        addView(label(event.description, 13f, muted, light))
                    }
                    addView(label(relative, 12f, gold, medium).apply {
                        setPadding(0, dp(6), 0, 0)
                    })
                },
                LinearLayout.LayoutParams(0, WRAP, 1f)
            )

            eventsBox.addView(card, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(10) })
        }
    }

    // Load saved results immediately.
    val cachedEvents = mutableListOf<CalendarEvent>()

    try {
        val array = JSONArray(prefs.getString("events", "[]") ?: "[]")
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            cachedEvents.add(
                CalendarEvent(
                    item.optString("title"),
                    item.optString("date"),
                    item.optString("description"),
                    item.optString("type")
                )
            )
        }
    } catch (_: Exception) {
        cachedEvents.clear()
    }

    val lastRefresh = prefs.getLong("lastRefresh", 0L)
    val sixHours = 6 * 60 * 60 * 1000L
    val cacheIsFresh =
        lastRefresh > 0L &&
        System.currentTimeMillis() - lastRefresh < sixHours

    if (lastRefresh > 0L || cachedEvents.isNotEmpty()) {
        renderEvents(cachedEvents)
    }

    if (cacheIsFresh) {
        status.text = "Showing saved results • Last checked within 6 hours"
        return
    }

    status.text = if (cachedEvents.isEmpty()) {
        "Checking your library for confirmed upcoming dates..."
    } else {
        "Showing saved results • Refreshing in the background..."
    }

    posterExecutor.execute {
        val found = fetchReleaseEvents(savedMovies, savedShows)
        val sortedEvents = found.map { CalendarEvent(it.title, it.date, it.description, it.type) }

        // Saves the results and (when switched on) schedules the release-day reminders.
        ReleaseReminders.save(this, found)

        posterHandler.post {
            if (currentPage != "releaseCalendar") return@post

            renderEvents(sortedEvents)
            status.text = "Calendar updated • Results saved on this device"
        }
    }
}

internal fun MainActivity.showBackupRestore() {
    currentPage = "backupRestore"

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
    val serif = android.graphics.Typeface.create("serif", android.graphics.Typeface.NORMAL)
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
    screen.addView(label("TOOLS", 10f, gold, medium, 0.22f))
    screen.addView(label("Backup & Restore", 30f, ivory, serifBold).apply { setPadding(0, dp(4), 0, dp(8)) })
    screen.addView(
        label(
            "Keep a safe copy of your movies, TV shows, ratings, reviews and episode progress.",
            15f, body, light
        ).apply { setLineSpacing(dpf(4f), 1f) },
        LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(22) }
    )

    // ---- What a backup contains ------------------------------------------------
    val watchedEpisodes = tvShows.sumOf { show -> show.episodes.count { it.watched } }

    val summary = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        background = rounded(surface, 18f, goldDim, dp(1))
    }
    fun addFigure(count: Int, name: String, last: Boolean) {
        summary.addView(
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(18), dp(8), dp(16))
                addView(label(numberFormat.format(count), 24f, ivory, serifBold).apply {
                    gravity = Gravity.CENTER
                })
                addView(label(name, 10f, gold, medium, 0.14f).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(5), 0, 0)
                })
            },
            LinearLayout.LayoutParams(0, WRAP, 1f)
        )
        if (!last) {
            summary.addView(
                View(this).apply { setBackgroundColor(goldDim) },
                LinearLayout.LayoutParams(dp(1), MATCH).apply {
                    topMargin = dp(14)
                    bottomMargin = dp(14)
                }
            )
        }
    }
    addFigure(movies.size, "MOVIES", false)
    addFigure(tvShows.size, "TV SHOWS", false)
    addFigure(watchedEpisodes, "EPISODES SEEN", true)
    screen.addView(summary, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(18) })

    // ---- Actions ---------------------------------------------------------------
    fun addAction(glyph: String, title: String, detail: String, primary: Boolean, action: () -> Unit) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(18), dp(14), dp(18))
            background = ripple(rounded(surface, 18f, if (primary) gold else goldDim, dp(1)))
            isClickable = true
            isFocusable = true
            contentDescription = "$title. $detail"
            setOnClickListener {
                haptic(it)
                action()
            }
        }

        card.addView(
            label(glyph, 20f, gold, medium).apply {
                gravity = Gravity.CENTER
                background = rounded(Color.TRANSPARENT, 24f, goldDim, dp(1))
            },
            LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(16) }
        )

        card.addView(
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(label(title, 18f, ivory, serif))
                addView(label(detail, 13f, muted, light).apply { setPadding(0, dp(4), 0, 0) })
            },
            LinearLayout.LayoutParams(0, WRAP, 1f)
        )

        card.addView(label("›", 24f, gold, light).apply { setPadding(dp(8), 0, dp(4), 0) })

        screen.addView(card, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(12) })
    }

    addAction(
        "↑",
        "Export backup",
        "Save all your CineTrack data as a JSON file",
        true
    ) {
        val prefs = getSharedPreferences("CineTrack", android.content.Context.MODE_PRIVATE)

        try {
            val backup = JSONObject().apply {
                put("app", "CineTrack")
                put("backupVersion", 1)
                put("createdAt", System.currentTimeMillis())
                put("movies", JSONArray(prefs.getString("movies", "[]") ?: "[]"))
                put("tvShows", JSONArray(prefs.getString("tvShows", "[]") ?: "[]"))
            }

            val today = java.time.LocalDate.now().toString()
            val intent = android.content.Intent(
                android.content.Intent.ACTION_CREATE_DOCUMENT
            ).apply {
                addCategory(android.content.Intent.CATEGORY_OPENABLE)
                type = "application/json"
                putExtra(
                    android.content.Intent.EXTRA_TITLE,
                    "CineTrack_Backup_$today.json"
                )
            }

            pendingBackupJson = backup.toString(2)
            startActivityForResult(intent, 9001)
        } catch (e: Exception) {
            pendingBackupJson = null
            Toast.makeText(
                this@showBackupRestore,
                "Could not prepare backup: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    addAction(
        "↓",
        "Restore backup",
        "Choose a previously exported CineTrack JSON backup",
        false
    ) {
        val intent = android.content.Intent(
            android.content.Intent.ACTION_OPEN_DOCUMENT
        ).apply {
            addCategory(android.content.Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, 9002)
    }

    // ---- Warning ---------------------------------------------------------------
    val warning = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(16), dp(18), dp(16))
        background = rounded(rowFill, 16f, goldDim, dp(1))
        addView(label("BEFORE YOU RESTORE", 11f, gold, medium, 0.14f))
        addView(
            label(
                "Restoring replaces your current movie and TV libraries. Export a backup first if you want to keep your current collection.",
                14f, body, light
            ).apply {
                setLineSpacing(dpf(4f), 1f)
                setPadding(0, dp(8), 0, 0)
            }
        )
    }
    screen.addView(warning, LinearLayout.LayoutParams(MATCH, WRAP).apply {
        topMargin = dp(6)
        bottomMargin = dp(20)
    })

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
        LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(8) }
    )

    scroll.addView(screen)
    displayScrollablePage(scroll)
}

internal fun MainActivity.showDeveloperInfo() {
    currentPage = "developerInfo"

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
    val serif = android.graphics.Typeface.create("serif", android.graphics.Typeface.NORMAL)
    val light = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
    val medium = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)

    val email = "zfreshprince55@gmail.com"

    // ---- Helpers -------------------------------------------------------------
    fun haptic(v: View) = v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)

    fun openSafely(intent: android.content.Intent, fallback: String) {
        try {
            startActivity(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            android.widget.Toast.makeText(this, fallback, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun copyToClipboard(label: String, value: String) {
        val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText(label, value))
        android.widget.Toast.makeText(this, "$label copied", android.widget.Toast.LENGTH_SHORT).show()
    }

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

    val scroll = ScrollView(this).apply {
        setBackgroundColor(ink)
        isFillViewport = true
    }

    val screen = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(24), dp(32), dp(24), dp(28))
        setBackgroundColor(ink)
    }

    fun hairline(top: Int, bottom: Int) = screen.addView(
        View(this).apply { setBackgroundColor(goldDim) },
        LinearLayout.LayoutParams(MATCH, dp(1)).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        }
    )

    fun heading(value: String) = screen.addView(
        label(value, 21f, ivory, serif).apply {
            setPadding(0, 0, 0, dp(10))
        }
    )

    // ---- Opening credit ------------------------------------------------------
    screen.addView(label("CineTrack presents", 15f, muted, serifItalic).apply {
        setPadding(0, 0, 0, dp(18))
    })

    // ---- Compact developer credit card --------------------------------------
    val billing = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = android.view.Gravity.CENTER_VERTICAL
        setPadding(dp(10), dp(10), dp(12), dp(10))
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.rgb(32, 29, 25), surface)
        ).apply {
            cornerRadius = dpf(16f)
            setStroke(dp(1), goldDim)
        }
        elevation = dpf(4f)
    }

    val frame = android.widget.FrameLayout(this).apply {
        background = rounded(ink, 10f, gold, dp(1))
        setPadding(dp(2), dp(2), dp(2), dp(2))
    }

    frame.addView(android.widget.ImageView(this).apply {
        setImageResource(R.drawable.developer_portrait)
        scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
        background = rounded(ink, 8f)
        clipToOutline = true
        contentDescription = "Portrait of Suleman M. Ali, the CineTrack developer"
    }, android.widget.FrameLayout.LayoutParams(MATCH, MATCH))

    billing.addView(frame, LinearLayout.LayoutParams(dp(62), dp(86)))

    val credit = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = android.view.Gravity.CENTER_VERTICAL
        setPadding(dp(12), 0, 0, 0)

        addView(label("WRITTEN & DIRECTED BY", 9f, gold, medium, 0.16f))

        addView(label("Suleman M. Ali", 19f, ivory, serifBold).apply {
            setPadding(0, dp(5), 0, dp(3))
        })

        addView(label("Independent app developer", 11f, muted, serifItalic))
    }

    billing.addView(credit, LinearLayout.LayoutParams(0, WRAP, 1f))

    screen.addView(billing, LinearLayout.LayoutParams(MATCH, WRAP))

    hairline(28, 26)

    // ---- About ----------------------------------------------------------------
    heading("About CineTrack")

    screen.addView(label(
        "A personal space for everything you watch. Organize your movies and TV shows, track your progress, keep your ratings and reviews, and hold your whole viewing history in one place.",
        15f, Color.rgb(214, 208, 198), light
    ).apply {
        setLineSpacing(dpf(5f), 1f)
    })

    hairline(26, 26)

    // ---- Features -------------------------------------------------------------
    heading("Now showing")

    listOf(
        "Your movie collection, organized",
        "TV shows tracked episode by episode",
        "Ratings and personal reviews",
        "A watchlist for what’s next",
        "Statistics on your viewing",
        "Upcoming release dates",
        "Backup and restore for your library"
    ).forEach { item ->
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, dp(7), 0, dp(7))

            addView(label("◆", 8f, gold, medium).apply {
                setPadding(0, 0, dp(14), 0)
            })

            addView(label(item, 15f, ivory, light))
        }

        screen.addView(row)
    }

    hairline(26, 26)

    // ---- Contact --------------------------------------------------------------
    heading("Get in touch")

    fun addTicket(glyph: String, title: String, value: String, onTap: () -> Unit) {
        val ticket = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            background = ripple(rounded(surface, 14f, goldDim, dp(1)))
            isClickable = true
            isFocusable = true
            contentDescription = "$title, $value. Double tap to open, long press to copy."

            setOnClickListener {
                haptic(it)
                onTap()
            }

            setOnLongClickListener {
                haptic(it)
                copyToClipboard(title, value)
                true
            }
        }

        ticket.addView(label(glyph, 19f, gold, serif).apply {
            gravity = android.view.Gravity.CENTER
        }, LinearLayout.LayoutParams(dp(58), WRAP))

        ticket.addView(
            View(this).apply { setBackgroundColor(goldDim) },
            LinearLayout.LayoutParams(dp(1), dp(44))
        )

        ticket.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))

            addView(label(title, 12f, muted, medium, 0.04f))

            addView(label(value, 16f, ivory, light).apply {
                setPadding(0, dp(3), 0, 0)
            })
        }, LinearLayout.LayoutParams(0, WRAP, 1f))

        screen.addView(ticket, LinearLayout.LayoutParams(MATCH, WRAP).apply {
            bottomMargin = dp(12)
        })
    }

    addTicket("✉", "Email", email) {
        openSafely(
            android.content.Intent(
                android.content.Intent.ACTION_SENDTO,
                android.net.Uri.parse("mailto:$email")
            ).apply {
                putExtra(android.content.Intent.EXTRA_SUBJECT, "CineTrack feedback")
            },
            "No email app found"
        )
    }

    screen.addView(label("Hold a card to copy", 12f, muted, light).apply {
        gravity = android.view.Gravity.CENTER
        setPadding(0, dp(2), 0, 0)
    }, LinearLayout.LayoutParams(MATCH, WRAP))

    // ---- Closing credits ------------------------------------------------------
    val versionText = try {
        val info = packageManager.getPackageInfo(packageName, 0)
        val code = if (android.os.Build.VERSION.SDK_INT >= 28) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
        "Version ${info.versionName} (build $code)"
    } catch (e: Exception) {
        ""
    }

    val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

    val closing = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = android.view.Gravity.CENTER_HORIZONTAL
        setPadding(0, dp(36), 0, dp(24))

        addView(label("Your collection. Your story.", 18f, gold, serifItalic))

        if (versionText.isNotEmpty()) {
            addView(label(versionText, 12f, muted, light).apply {
                setPadding(0, dp(12), 0, 0)
            })
        }

        addView(label("© $year Suleman M. Ali", 12f, muted, light).apply {
            setPadding(0, dp(4), 0, 0)
        })
    }

    screen.addView(closing, LinearLayout.LayoutParams(MATCH, WRAP))

    // ---- Back button ----------------------------------------------------------
    val back = label("Back to dashboard", 15f, gold, medium, 0.04f).apply {
        gravity = android.view.Gravity.CENTER
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = ripple(rounded(Color.TRANSPARENT, 28f, gold, dp(1)))
        isClickable = true
        isFocusable = true

        setOnClickListener {
            haptic(it)
            recreate()
        }
    }

    screen.addView(back, LinearLayout.LayoutParams(MATCH, WRAP).apply {
        bottomMargin = dp(8)
    })

    scroll.addView(screen)
    displayScrollablePage(scroll, resetPosition = true)

    // ---- Entrance animation --------------------------------------------------
    val animScale = android.provider.Settings.Global.getFloat(
        contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    )

    if (animScale > 0f) {
        screen.alpha = 0f
        screen.translationY = dpf(14f)

        screen.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(480)
            .setInterpolator(android.view.animation.DecelerateInterpolator())
            .start()
    }
}
