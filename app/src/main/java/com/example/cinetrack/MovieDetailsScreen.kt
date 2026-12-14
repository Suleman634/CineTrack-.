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


internal fun MainActivity.showMovieDetails(movie: Movie) {
    currentPage = "movieDetails"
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

    fun toggle(text: String, on: Boolean, onTap: () -> Unit) =
        label(if (on) "✓  $text" else text, 13f, if (on) ink else gold, medium).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(12), dp(8), dp(12))
            background = if (on) ripple(rounded(gold, 22f))
            else ripple(rounded(Color.TRANSPARENT, 22f, goldDim, dp(1)))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                haptic(it)
                onTap()
            }
        }

    // ---- Back ----------------------------------------------------------------
    screen.addView(label("‹  Movies", 14f, gold, medium, 0.04f).apply {
        setPadding(0, dp(10), dp(24), dp(14))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            haptic(it)
            showMovies()
        }
    })

    // ---- Poster: centered, rounded, never taller than the screen --------------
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
        movie.title,
        false,
        movie.posterPath,
        displayWidthDp = posterWidthDp,
        displayHeightDp = posterHeightDp,
        displayAtTop = true,
        onPosterPathFound = { path ->
            movie.posterPath = path
            saveMovies()
        }
    )

    // ---- Title, meta, chips --------------------------------------------------
    addFull(label(movie.title, 28f, ivory, serifBold).apply {
        gravity = Gravity.CENTER
    }, 6)

    val meta = listOfNotNull(
        movie.year.takeIf { it > 0 }?.toString(),
        movie.runtime.takeIf { it > 0 }?.let { "$it min" }
    ).joinToString("  ·  ")
    if (meta.isNotEmpty()) {
        addFull(label(meta, 14f, muted, serifItalic).apply { gravity = Gravity.CENTER }, 16)
    }

    val chips = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
    }
    if (movie.rating > 0f) {
        chips.addView(chip("★  ${ratingText(movie.rating)} / 10", gold, gold, Color.argb(30, 212, 180, 131)))
    } else {
        chips.addView(chip("Not rated", muted, goldDim, Color.TRANSPARENT))
    }
    if (movie.contentRating.isNotBlank()) {
        chips.addView(
            chip(movie.contentRating, ivory, goldDim, Color.TRANSPARENT),
            LinearLayout.LayoutParams(WRAP, WRAP).apply { marginStart = dp(10) }
        )
    }
    addFull(chips, 18)

    // ---- Status toggles ------------------------------------------------------
    val toggles = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    fun addToggle(v: View, first: Boolean, last: Boolean) {
        toggles.addView(v, LinearLayout.LayoutParams(0, WRAP, 1f).apply {
            marginStart = if (first) 0 else dp(4)
            marginEnd = if (last) 0 else dp(4)
        })
    }
    addToggle(toggle("Watched", movie.watched) {
        movie.watched = !movie.watched
        saveMovies()
        showMovieDetails(movie)
    }, true, false)
    addToggle(toggle("Watchlist", movie.inWatchlist) {
        movie.inWatchlist = !movie.inWatchlist
        saveMovies()
        showMovieDetails(movie)
    }, false, false)
    addToggle(toggle("Watching", movie.currentlyWatching) {
        movie.currentlyWatching = !movie.currentlyWatching
        saveMovies()
        showMovieDetails(movie)
    }, false, true)
    addFull(toggles, 20)

    // ---- Details -------------------------------------------------------------
    val details = panel("Details")
    addInfo(details, "Release date", movie.releaseDate)
    addInfo(details, "Genres", movie.genres)
    addInfo(details, "Director", movie.director)
    addInfo(details, "Production", movie.productionCompany)
    addInfo(details, "Runtime", if (movie.runtime > 0) "${movie.runtime} minutes" else "")

    // ---- Story ---------------------------------------------------------------
    val story = panel("Story")
    story.addView(label(
        movie.overview.ifBlank { "Synopsis not available yet." },
        15f, body, light
    ).apply { setLineSpacing(dpf(5f), 1f) })

    // ---- Review --------------------------------------------------------------
    val reviewPanel = panel("Your review")
    addReviewSection(reviewPanel, movie.title, movie.review) { newReview ->
        movie.review = newReview
        saveMovies()
        showMovieDetails(movie)
    }

    // ---- Actions -------------------------------------------------------------
    addFull(label("Edit rating & year", 15f, gold, medium, 0.04f).apply {
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = ripple(rounded(Color.TRANSPARENT, 28f, gold, dp(1)))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            haptic(it)
            editMovie(movie)
        }
    }, 4)

    addFull(label("Refresh movie details", 13f, muted, light).apply {
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(14), dp(16), dp(14))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            haptic(it)
            fetchMovieDetailsFromTMDB(movie) {
                if (currentPage == "movieDetails") showMovieDetails(movie)
            }
        }
    }, 8)

    scroll.addView(screen)
    displayScrollablePage(scroll)

    if (!movie.contentRatingLookupAttempted &&
        (movie.tmdbId <= 0 || movie.overview.isBlank() ||
            movie.director.isBlank() || movie.productionCompany.isBlank())) {
        movie.contentRatingLookupAttempted = true
        saveMovies()

        fetchMovieDetailsFromTMDB(movie) {
            if (currentPage == "movieDetails") showMovieDetails(movie)
        }
    }
}

// "Your review" section for the details pages: a five-line preview, tap to read it all.
internal fun MainActivity.addReviewSection(
    panel: LinearLayout,
    title: String,
    review: String,
    onSave: (String) -> Unit
) {
    val density = resources.displayMetrics.density
    fun dp(v: Int) = (v * density).toInt()

    val gold = Color.rgb(212, 180, 131)
    val ivory = Color.rgb(242, 237, 228)
    val body = Color.rgb(214, 208, 198)
    val muted = Color.rgb(146, 139, 128)
    val light = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
    val medium = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
    val serifItalic = android.graphics.Typeface.create("serif", android.graphics.Typeface.ITALIC)

    fun editReview() {
        val input = EditText(this).apply {
            hint = "Write your review"
            setText(review)
            setTextColor(ivory)
            setHintTextColor(muted)
            minLines = 4
            gravity = Gravity.TOP or Gravity.START
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }

        GoldDialogBuilder(this)
            .setTitle("Your Review")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                onSave(input.text.toString().trim())
            }
            .show()
    }

    fun readFullReview() {
        val full = TextView(this).apply {
            text = review
            textSize = 15f
            setTextColor(body)
            typeface = light
            setLineSpacing(dp(5).toFloat(), 1f)
            setTextIsSelectable(true)
        }

        GoldDialogBuilder(this)
            .setTitle(title)
            .setView(full)
            .setNegativeButton("Close", null)
            .setPositiveButton("Edit") { _, _ -> editReview() }
            .show()
    }

    if (review.isBlank()) {
        panel.addView(TextView(this).apply {
            text = "You haven’t written a review yet."
            textSize = 15f
            setTextColor(muted)
            typeface = serifItalic
        })
    } else {
        val preview = TextView(this).apply {
            text = review
            textSize = 15f
            setTextColor(body)
            typeface = light
            setLineSpacing(dp(5).toFloat(), 1f)
            maxLines = 5
            ellipsize = android.text.TextUtils.TruncateAt.END
            isClickable = true
            isFocusable = true
            setOnClickListener {
                it.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                readFullReview()
            }
        }
        panel.addView(preview)

        val more = TextView(this).apply {
            text = "Read full review"
            textSize = 14f
            setTextColor(gold)
            typeface = medium
            letterSpacing = 0.04f
            setPadding(0, dp(12), dp(16), dp(2))
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            setOnClickListener {
                it.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                readFullReview()
            }
        }
        panel.addView(more)

        // Only offer "Read full review" when the preview was actually cut off.
        preview.post {
            val layout = preview.layout
            if (layout != null && layout.lineCount > 0 &&
                layout.getEllipsisCount(layout.lineCount - 1) > 0
            ) {
                more.visibility = View.VISIBLE
            }
        }
    }

    panel.addView(TextView(this).apply {
        text = if (review.isBlank()) "Write a review" else "Edit review"
        textSize = 14f
        setTextColor(gold)
        typeface = medium
        letterSpacing = 0.04f
        setPadding(0, dp(14), dp(16), dp(2))
        isClickable = true
        isFocusable = true
        setOnClickListener {
            it.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            editReview()
        }
    })
}
