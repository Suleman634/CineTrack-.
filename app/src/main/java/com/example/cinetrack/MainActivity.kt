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

class MainActivity : Activity() {
internal val movies = mutableListOf<Movie>()
internal val tvShows = mutableListOf<TVShow>()
internal var showingMovies = false
internal var showingTVDetails = false
internal var currentPage = "home"

// Remember the scroll position of every screen independently.
internal val pageScrollPositions = mutableMapOf<String, Int>()
internal var activeScrollView: ScrollView? = null
internal var activeScrollPage = "home"

internal fun displayScrollablePage(
        scroll: ScrollView,
        resetPosition: Boolean = false
    ) {
        activeScrollView?.let {
            pageScrollPositions[activeScrollPage] = it.scrollY
        }

        val page = currentPage
        if (resetPosition) {
            pageScrollPositions[page] = 0
        }
        val savedPosition = pageScrollPositions[page] ?: 0

        activeScrollView = scroll
        activeScrollPage = page

        super.setContentView(scroll)

        scroll.post {
            if (activeScrollView === scroll && activeScrollPage == page) {
                scroll.scrollTo(0, savedPosition)
            }
        }
    }

internal val posterExecutor = Executors.newFixedThreadPool(3)
internal val posterHandler = Handler(Looper.getMainLooper())

internal fun loadPosterIntoTextView(
    view: TextView,
    title: String,
    isTv: Boolean,
    savedPath: String,
    displayWidthDp: Int = 40,
    displayHeightDp: Int = 60,
    displayAtTop: Boolean = false,
    onPosterPathFound: (String) -> Unit
) {
    val viewKey = "${if (isTv) "tv" else "movie"}:$title"
    view.tag = viewKey
    view.compoundDrawablePadding = 18

    posterExecutor.execute {
        try {
            var posterPath = savedPath

            if (posterPath.isBlank()) {
                val token = BuildConfig.TMDB_ACCESS_TOKEN
                if (token.isBlank()) return@execute

                val encodedTitle = URLEncoder.encode(title, "UTF-8")
                val mediaType = if (isTv) "tv" else "movie"
                val searchUrl = URL(
                    "https://api.themoviedb.org/3/search/$mediaType?query=$encodedTitle&include_adult=false"
                )

                val connection = searchUrl.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.setRequestProperty("Accept", "application/json")
                connection.connectTimeout = 10000
                connection.readTimeout = 10000

                val response = try {
                    connection.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    connection.disconnect()
                }

                val results = JSONObject(response).optJSONArray("results")
                    ?: return@execute

                if (results.length() == 0) return@execute

                posterPath = results.getJSONObject(0).optString("poster_path", "")
                if (posterPath.isBlank() || posterPath == "null") return@execute
            }

            val cacheFile = File(cacheDir, "poster_${posterPath.hashCode()}.jpg")

            var bitmap = if (cacheFile.exists()) {
                BitmapFactory.decodeFile(cacheFile.absolutePath)
            } else {
                null
            }

            if (bitmap == null) {
                cacheFile.delete()

                val tempFile = File.createTempFile("poster_", ".tmp", cacheDir)

                try {
                    val imageConnection = URL(
                        "https://image.tmdb.org/t/p/w342$posterPath"
                    ).openConnection() as HttpURLConnection

                    imageConnection.connectTimeout = 10000
                    imageConnection.readTimeout = 15000

                    try {
                        if (imageConnection.responseCode !in 200..299) {
                            return@execute
                        }

                        imageConnection.inputStream.use { input ->
                            tempFile.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }
                    } finally {
                        imageConnection.disconnect()
                    }

                    bitmap = BitmapFactory.decodeFile(tempFile.absolutePath)
                        ?: return@execute

                    tempFile.renameTo(cacheFile)
                } finally {
                    tempFile.delete()
                }
            }

            val posterBitmap = bitmap ?: return@execute

            val finalPath = posterPath
            posterHandler.post {
                if (view.tag == viewKey) {
                    val drawable = BitmapDrawable(resources, posterBitmap)
                    val density = resources.displayMetrics.density
                    drawable.setBounds(
                        0, 0,
                        (displayWidthDp * density).toInt(),
                        (displayHeightDp * density).toInt()
                    )
                    if (displayAtTop) {
                        view.setCompoundDrawables(null, drawable, null, null)
                    } else {
                        view.setCompoundDrawables(drawable, null, null, null)
                    }

                    if (savedPath.isBlank()) {
                        onPosterPathFound(finalPath)
                    }
                }
            }
        } catch (_: Exception) {
            // Keep the existing text card if the network or lookup fails.
        }
    }
}

internal fun saveMovies() {
    val prefs = getSharedPreferences("CineTrack", MODE_PRIVATE)
    val array = JSONArray()

    for (movie in movies) {
        val obj = JSONObject()
        obj.put("title", movie.title)
        obj.put("year", movie.year)
        obj.put("rating", movie.rating.toDouble())
        obj.put("watched", movie.watched)
        obj.put("inWatchlist", movie.inWatchlist)
        obj.put("review", movie.review)
        obj.put("currentlyWatching", movie.currentlyWatching)
        obj.put("posterPath", movie.posterPath)
        obj.put("tmdbId", movie.tmdbId)
        obj.put("overview", movie.overview)
        obj.put("genres", movie.genres)
        obj.put("releaseDate", movie.releaseDate)
        obj.put("runtime", movie.runtime)
        obj.put("contentRating", movie.contentRating)
        obj.put("contentRatingLookupAttempted", movie.contentRatingLookupAttempted)
        obj.put("director", movie.director)
        obj.put("productionCompany", movie.productionCompany)
        array.put(obj)
    }

    prefs.edit().putString("movies", array.toString()).apply()
}

internal fun loadMovies() {
    val prefs = getSharedPreferences("CineTrack", MODE_PRIVATE)
    val data = prefs.getString("movies", null) ?: return
    val array = JSONArray(data)

    movies.clear()

    for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        movies.add(
            Movie(
                obj.getString("title"),
                obj.getInt("year"),
                obj.getDouble("rating").toFloat(),
                obj.getBoolean("watched"),
                obj.optBoolean("inWatchlist", false),
                obj.optString("review", ""),
                obj.optBoolean("currentlyWatching", false),
                obj.optString("posterPath", ""),
                obj.optInt("tmdbId", 0),
                obj.optString("overview", ""),
                obj.optString("genres", ""),
                obj.optString("releaseDate", ""),
                obj.optInt("runtime", 0),
                obj.optString("contentRating", ""),
                obj.optBoolean("contentRatingLookupAttempted", false),
                obj.optString("director", ""),
                obj.optString("productionCompany", "")
           )
        )
    }
}
    internal fun saveTVShows() {
    val prefs = getSharedPreferences("CineTrack", MODE_PRIVATE)
    val array = JSONArray()

    for (show in tvShows) {
        val obj = JSONObject()
        obj.put("title", show.title)
        obj.put("year", show.year)
        obj.put("rating", show.rating.toDouble())
        obj.put("inWatchlist", show.inWatchlist)
        obj.put("review", show.review)
        obj.put("currentlyWatching", show.currentlyWatching)
        obj.put("posterPath", show.posterPath)
        obj.put("tmdbId", show.tmdbId)
        obj.put("overview", show.overview)
        obj.put("genres", show.genres)
        obj.put("firstAirDate", show.firstAirDate)
        obj.put("lastAirDate", show.lastAirDate)
        obj.put("numberOfSeasons", show.numberOfSeasons)
        obj.put("network", show.network)
        obj.put("networkLookupAttempted", show.networkLookupAttempted)
        obj.put("contentRating", show.contentRating)
        obj.put("contentRatingLookupAttempted", show.contentRatingLookupAttempted)

        val episodesArray = JSONArray()
        for (episode in show.episodes) {
            val ep = JSONObject()
            ep.put("season", episode.season)
            ep.put("episode", episode.episode)
            ep.put("watched", episode.watched)
            episodesArray.put(ep)
        }

        obj.put("episodes", episodesArray)
        array.put(obj)
    }

    prefs.edit().putString("tvShows", array.toString()).apply()
}

internal fun loadTVShows() {
    val prefs = getSharedPreferences("CineTrack", MODE_PRIVATE)
    val data = prefs.getString("tvShows", null) ?: return
    val array = JSONArray(data)

    tvShows.clear()

    for (i in 0 until array.length()) {
        val obj = array.getJSONObject(i)
        val show = TVShow(
            obj.getString("title"),
            obj.getInt("year"),
            obj.getDouble("rating").toFloat(),
            inWatchlist = obj.optBoolean("inWatchlist", false),
            review = obj.optString("review", ""),
            currentlyWatching = obj.optBoolean("currentlyWatching", false),
            posterPath = obj.optString("posterPath", ""),
            tmdbId = obj.optInt("tmdbId", 0),
            overview = obj.optString("overview", ""),
            genres = obj.optString("genres", ""),
            firstAirDate = obj.optString("firstAirDate", ""),
            lastAirDate = obj.optString("lastAirDate", ""),
            numberOfSeasons = obj.optInt("numberOfSeasons", 0),
            network = obj.optString("network", ""),
            networkLookupAttempted = obj.optBoolean("networkLookupAttempted", false),
            contentRating = obj.optString("contentRating", ""),
            contentRatingLookupAttempted = obj.optBoolean("contentRatingLookupAttempted", false)
        )        

        val episodesArray = obj.optJSONArray("episodes") ?: JSONArray()

        for (j in 0 until episodesArray.length()) {
            val ep = episodesArray.getJSONObject(j)
            show.episodes.add(
                TVEpisode(
                    ep.getInt("season"),
                    ep.getInt("episode"),
                    ep.getBoolean("watched")
                )
            )
        }

        tvShows.add(show)
    }
}
    internal val red = Color.rgb(229, 9, 20)

    // Paints the window itself so the area behind the system bars matches the page.
    // Android 14 and older still use the bar color setters. Android 15+ draws edge-to-edge,
    // so the page is padded by the system bars and the keyboard instead.
    @Suppress("DEPRECATION")
    internal fun applyGoldSystemBars() {
        val ink = Color.rgb(14, 13, 12)
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(ink))
        if (android.os.Build.VERSION.SDK_INT < 35) {
            window.statusBarColor = ink
            window.navigationBarColor = ink
        } else {
            findViewById<View>(android.R.id.content).setOnApplyWindowInsetsListener { v, insets ->
                val bars = insets.getInsets(
                    android.view.WindowInsets.Type.systemBars() or
                        android.view.WindowInsets.Type.displayCutout() or
                        android.view.WindowInsets.Type.ime()
                )
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                android.view.WindowInsets.CONSUMED
            }
        }
    }

    // Back handling without the deprecated onBackPressed().
    internal fun handleSystemBack() {
        when (currentPage) {
            "movieDetails" -> {
                showMovies()
            }
            "tvDetails" -> {
                showingTVDetails = false
                showTVShows()
            }
            "releaseCalendar", "backupRestore", "developerInfo" -> {
                showingMovies = false
                showingTVDetails = false
                recreate()
            }
            "movies", "tvShows", "ratings", "statistics",
            "watched", "currentlyWatching", "continueWatching", "watchlist" -> {
                showingMovies = false
                showingTVDetails = false
                recreate()
            }
            "tmdbSearch" -> {
                if (tmdbSearchTV) showTVShows() else showMovies()
            }
            else -> exitFromBack()
        }
    }

    // What the system would have done: leave the app the way a normal back press does.
    internal fun exitFromBack() {
        if (android.os.Build.VERSION.SDK_INT >= 31) moveTaskToBack(true) else finish()
    }

    internal fun registerBackHandler() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT
            ) { handleSystemBack() }
        }
    }

    // Android 12 and older deliver the back button as a key press.
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (keyCode == android.view.KeyEvent.KEYCODE_BACK &&
            android.os.Build.VERSION.SDK_INT < 33
        ) {
            handleSystemBack()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        registerBackHandler()
        loadMovies()
        loadTVShows()
        refreshReleaseEventsIfNeeded()

        // ---- Units ---------------------------------------------------------------
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        fun dpf(v: Float) = v * density
        val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
        val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

        // ---- Palette (same as Developer Info) ------------------------------------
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

        // Motion is skipped entirely when the user has animations turned off.
        val animScale = android.provider.Settings.Global.getFloat(
            contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        val animated = animScale > 0f

        // System bars blend into the page.
        applyGoldSystemBars()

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

        // Gentle press-in so tiles feel physical. Returns false so clicks still fire.
        fun pressable(v: View) {
            v.setOnTouchListener { view, ev ->
                when (ev.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN ->
                        view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start()
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL ->
                        view.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
                }
                false
            }
        }

        val numberFormat = java.text.NumberFormat.getIntegerInstance()

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            isSmoothScrollingEnabled = true
            isVerticalScrollBarEnabled = false
            setBackgroundColor(ink)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(24))
            setBackgroundColor(ink)
        }

        fun section(title: String) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(30), 0, dp(12))
                addView(label(title, 20f, ivory, serif))
                addView(
                    View(this@MainActivity).apply { setBackgroundColor(goldDim) },
                    LinearLayout.LayoutParams(0, dp(1), 1f).apply { leftMargin = dp(14) }
                )
            }
            root.addView(row, LinearLayout.LayoutParams(MATCH, WRAP))
        }

        fun pairRow(left: View, right: View) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(left, LinearLayout.LayoutParams(0, MATCH, 1f).apply { rightMargin = dp(5) })
            row.addView(right, LinearLayout.LayoutParams(0, MATCH, 1f).apply { leftMargin = dp(5) })
            root.addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(10) })
        }

        fun navTile(title: String, subtitle: String, onTap: () -> Unit) = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(14), dp(10), dp(14))
            background = ripple(rounded(surface, 16f, goldDim, dp(1)))
            isClickable = true
            isFocusable = true
            contentDescription = "$title. $subtitle"
            setOnClickListener {
                haptic(it)
                onTap()
            }
            pressable(this)
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(label(title, 15f, ivory, medium))
                addView(label(subtitle, 12f, muted, light).apply { setPadding(0, dp(4), 0, 0) })
            }, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(label("›", 22f, gold, light).apply { setPadding(dp(6), 0, 0, 0) })
        }

        // ---- Hero ----------------------------------------------------------------
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val greeting = when {
            hour < 5 -> "Late night"
            hour < 12 -> "Good morning"
            hour < 18 -> "Good afternoon"
            else -> "Good evening"
        }

        val hero = android.widget.FrameLayout(this).apply {
            background = rounded(surface, 20f)
            clipToOutline = true
            elevation = dpf(6f)
            foreground = rounded(Color.TRANSPARENT, 20f, goldDim, dp(1))
        }
        val fill = android.widget.FrameLayout.LayoutParams(MATCH, MATCH)

        val heroImage = android.widget.ImageView(this).apply {
            setImageResource(R.drawable.cinetrack_dashboard)
            scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        hero.addView(heroImage, fill)

        hero.addView(View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.argb(30, 14, 13, 12),
                    Color.argb(110, 14, 13, 12),
                    Color.argb(245, 14, 13, 12)
                )
            )
        }, fill)

        hero.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(18))
            addView(label(greeting.uppercase(), 10f, gold, medium, 0.22f).apply {
                setShadowLayer(8f, 0f, 1f, Color.BLACK)
            })
            addView(label("CineTrack", 36f, ivory, serifBold).apply {
                setPadding(0, dp(4), 0, 0)
                setShadowLayer(14f, 0f, 2f, Color.BLACK)
            })
            addView(label("Your cinema. Your collection.", 14f, gold, serifItalic).apply {
                setPadding(0, dp(2), 0, 0)
                setShadowLayer(10f, 0f, 1f, Color.BLACK)
            })
        }, android.widget.FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM))

        root.addView(hero, LinearLayout.LayoutParams(MATCH, dp(230)))

        // ---- Stats ledger: one card, four figures, one progress line -------------
        section("Your collection")

        val watchedMovies = movies.count { it.watched }
        val completedShows = tvShows.count {
            it.episodes.isNotEmpty() && it.episodes.all { episode -> episode.watched }
        }
        val watchingCount = movies.count { it.currentlyWatching } +
                tvShows.count { it.currentlyWatching }
        val totalTitles = movies.size + tvShows.size
        val watchedTitles = watchedMovies + completedShows
        val percentWatched = if (totalTitles > 0) (watchedTitles * 100) / totalTitles else 0

        fun statCell(count: Int, name: String): LinearLayout {
            val numberView = label(numberFormat.format(count), 34f, ivory, serifBold).apply {
                gravity = Gravity.CENTER
            }
            if (animated && count > 0) {
                numberView.text = "0"
                android.animation.ValueAnimator.ofInt(0, count).apply {
                    duration = 800
                    startDelay = 300
                    interpolator = android.view.animation.DecelerateInterpolator()
                    addUpdateListener { numberView.text = numberFormat.format(it.animatedValue as Int) }
                    start()
                }
            }
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(20), dp(8), dp(18))
                contentDescription = "$count $name"
                addView(numberView)
                addView(label(name.uppercase(), 11f, gold, medium, 0.14f).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(6), 0, 0)
                })
            }
        }

        val ledger = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(surface, 18f, goldDim, dp(1))
            elevation = dpf(2f)
        }

        fun ledgerRow(a: View, b: View) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(a, LinearLayout.LayoutParams(0, WRAP, 1f))
            row.addView(
                View(this).apply { setBackgroundColor(goldDim) },
                LinearLayout.LayoutParams(dp(1), MATCH).apply {
                    topMargin = dp(16)
                    bottomMargin = dp(16)
                }
            )
            row.addView(b, LinearLayout.LayoutParams(0, WRAP, 1f))
            ledger.addView(row, LinearLayout.LayoutParams(MATCH, WRAP))
        }

        fun ledgerRule() = ledger.addView(
            View(this).apply { setBackgroundColor(goldDim) },
            LinearLayout.LayoutParams(MATCH, dp(1)).apply {
                leftMargin = dp(16)
                rightMargin = dp(16)
            }
        )

        ledgerRow(statCell(movies.size, "Movies"), statCell(tvShows.size, "TV shows"))
        ledgerRule()
        ledgerRow(statCell(watchedTitles, "Watched"), statCell(watchingCount, "Watching"))
        ledgerRule()

        val progress = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(16))
            contentDescription = "$percentWatched percent of your library watched"
        }
        progress.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(label("Library watched", 12f, muted, light), LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(label("$percentWatched%", 12f, gold, medium))
        })
        val track = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(Color.argb(40, 212, 180, 131), 3f)
        }
        val fraction = percentWatched / 100f
        track.addView(
            View(this).apply { background = rounded(gold, 3f) },
            LinearLayout.LayoutParams(0, MATCH, fraction)
        )
        track.addView(View(this), LinearLayout.LayoutParams(0, MATCH, 1f - fraction))
        progress.addView(track, LinearLayout.LayoutParams(MATCH, dp(4)).apply { topMargin = dp(10) })
        ledger.addView(progress, LinearLayout.LayoutParams(MATCH, WRAP))

        root.addView(ledger, LinearLayout.LayoutParams(MATCH, WRAP))

        // ---- Navigation ----------------------------------------------------------
        section("Library")
        pairRow(
            navTile("Movies", "Your movie collection") { showMovies() },
            navTile("TV Shows", "Your television library") { showTVShows() }
        )

        section("Watching")
        pairRow(
            navTile("Currently Watching", "Titles you’ve marked as active") { showCurrentlyWatching() },
            navTile("Continue Watching", "Resume from your viewing progress") { showContinueWatching() }
        )
        pairRow(
            navTile("Watched", "Your completed titles") { showWatched() },
            navTile("Watchlist", "Save titles for later") { showWatchlist() }
        )

        section("Insights & tools")
        pairRow(
            navTile("Ratings & Reviews", "Your personal opinions") { showRatingsReviews() },
            navTile("Statistics", "Explore your viewing habits") { showStatistics() }
        )
        pairRow(
            navTile("Release Calendar", "Upcoming releases from your library") { showReleaseCalendar() },
            navTile("Backup & Restore", "Protect your CineTrack data") { showBackupRestore() }
        )

        section("About")
        root.addView(
            navTile("Developer information", "Meet the creator and learn more about CineTrack") {
                showDeveloperInfo()
            },
            LinearLayout.LayoutParams(MATCH, WRAP)
        )

        root.addView(label("CineTrack", 13f, muted, serifItalic).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(32), 0, dp(8))
        }, LinearLayout.LayoutParams(MATCH, WRAP))

        scroll.addView(root)
        displayScrollablePage(scroll, resetPosition = true)

        // ---- Motion: staggered reveal + slow push-in on the hero -----------------
        if (animated) {
            for (i in 0 until root.childCount) {
                val child = root.getChildAt(i)
                child.alpha = 0f
                child.translationY = dpf(16f)
                child.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(60L * minOf(i, 10))
                    .setDuration(420)
                    .setInterpolator(android.view.animation.DecelerateInterpolator())
                    .start()
            }
            heroImage.animate()
                .scaleX(1.07f)
                .scaleY(1.07f)
                .setDuration(14000)
                .setInterpolator(android.view.animation.LinearInterpolator())
                .start()
        }
    }

internal fun addSection(root: LinearLayout, text: String) {
        val sectionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val heading = TextView(this).apply {
            this.text = text
            textSize = 12f
            letterSpacing = 0.17f
            setTextColor(Color.rgb(255, 85, 112))
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        sectionRow.addView(heading)

        val divider = View(this).apply {
            setBackgroundColor(Color.rgb(75, 48, 60))
        }

        val dividerParams = LinearLayout.LayoutParams(
            0,
            1,
            1f
        )
        dividerParams.marginStart = 13
        sectionRow.addView(divider, dividerParams)

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.topMargin = 23
        params.bottomMargin = 11
        root.addView(sectionRow, params)
    }
    internal fun addStatRow(
        root: LinearLayout,
        firstLabel: String,
        firstValue: String,
        firstColor: Int,
        secondLabel: String,
        secondValue: String,
        secondColor: Int
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        addStatCard(row, firstLabel, firstValue, firstColor)
        addStatCard(row, secondLabel, secondValue, secondColor)

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = 8
        root.addView(row, params)
    }

    internal fun addStatCard(
        row: LinearLayout,
        label: String,
        value: String,
        accent: Int
    ) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(10, 14, 10, 14)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.rgb(32, 29, 36),
                    Color.rgb(19, 19, 24)
                )
            ).apply {
                cornerRadius = 17f
                setStroke(1, Color.argb(
                    155, Color.red(accent),
                    Color.green(accent), Color.blue(accent)
                ))
            }
            elevation = 2f
        }

        val number = TextView(this).apply {
            text = value
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(accent)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        val name = TextView(this).apply {
            text = label
            textSize = 9f
            letterSpacing = 0.13f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(185, 185, 195))
            setPadding(0, 5, 0, 0)
        }

        card.addView(number)
        card.addView(name)

        val params = LinearLayout.LayoutParams(
            0,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            1f
        )
        params.marginStart = 5
        params.marginEnd = 5
        row.addView(card, params)
    }

    internal fun addDashboardRow(
        root: LinearLayout,
        firstTitle: String,
        firstDescription: String,
        firstColor: Int,
        firstAction: () -> Unit,
        secondTitle: String,
        secondDescription: String,
        secondColor: Int,
        secondAction: () -> Unit
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        addDashboardCard(
            row, firstTitle, firstDescription, firstColor, firstAction
        )
        addDashboardCard(
            row, secondTitle, secondDescription, secondColor, secondAction
        )

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = 9
        root.addView(row, params)
    }

    internal fun addDashboardCard(
        row: LinearLayout,
        title: String,
        description: String,
        accent: Int,
        onClick: () -> Unit
    ) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = 130
            setPadding(13, 15, 12, 14)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.rgb(32, 29, 36),
                    Color.rgb(19, 19, 25)
                )
            ).apply {
                cornerRadius = 18f
                setStroke(1, Color.argb(
                    150, Color.red(accent),
                    Color.green(accent), Color.blue(accent)
                ))
            }
            elevation = 2f
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

        val headingRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val heading = TextView(this).apply {
            text = title
            textSize = 12.5f
            maxLines = 2
            setTextColor(Color.WHITE)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        headingRow.addView(
            heading,
            LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        val arrow = TextView(this).apply {
            text = "›"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(accent)
            setPadding(4, 0, 0, 0)
        }
        headingRow.addView(arrow)

        val detail = TextView(this).apply {
            text = description
            textSize = 10f
            maxLines = 2
            setTextColor(Color.rgb(170, 170, 183))
            setPadding(0, 7, 0, 0)
        }

        val accentLine = View(this).apply {
            background = GradientDrawable().apply {
                setColor(accent)
                cornerRadius = 3f
            }
        }

        card.addView(headingRow)
        card.addView(detail)

        val lineParams = LinearLayout.LayoutParams(30, 3)
        lineParams.topMargin = 12
        card.addView(accentLine, lineParams)

        val params = LinearLayout.LayoutParams(
            0,
            130,
            1f
        )
        params.marginStart = 5
        params.marginEnd = 5
        row.addView(card, params)
    }

    internal fun addButton(
        root: LinearLayout,
        text: String,
        onClick: () -> Unit = {}
    ) {
        val button = TextView(this).apply {
            this.text = text
            textSize = 16f
            letterSpacing = 0.02f
            setTextColor(Color.rgb(245, 245, 245))
            gravity = Gravity.CENTER_VERTICAL
            setPadding(20, 19, 20, 19)
            background = GradientDrawable().apply {
                setColor(Color.rgb(29, 29, 29))
                cornerRadius = 18f
                setStroke(1, Color.rgb(54, 54, 54))
            }
            elevation = 2f
            isClickable = true
            isFocusable = true
            setOnClickListener {
                onClick()
   }   
     }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = 10
        root.addView(button, params)
    }

    // Builds long lists a batch at a time and loads more as the user scrolls near the end.
    private class LazyBatch(val listener: android.view.ViewTreeObserver.OnScrollChangedListener) {
        var loaded = 0
    }

    internal fun <T> addInBatches(
        scroll: ScrollView,
        container: View,
        items: List<T>,
        batchSize: Int = 30,
        build: (T) -> Unit
    ) {
        val previous = container.tag as? LazyBatch
        if (previous != null && scroll.viewTreeObserver.isAlive) {
            scroll.viewTreeObserver.removeOnScrollChangedListener(previous.listener)
        }

        val startCount = minOf(maxOf(batchSize, previous?.loaded ?: 0), 90)
        var next = 0
        var batch: LazyBatch? = null

        fun loadUpTo(count: Int) {
            val end = minOf(count, items.size)
            while (next < end) {
                build(items[next])
                next++
            }
            batch?.loaded = next
        }

        fun maybeLoadMore() {
            if (container.tag !== batch || next >= items.size || !container.isShown) return
            val content = scroll.getChildAt(0) ?: return
            val remaining = content.height - (scroll.scrollY + scroll.height)
            if (scroll.height > 0 && remaining < scroll.height * 2) {
                loadUpTo(next + batchSize)
                container.post { maybeLoadMore() }
            }
        }

        val listener = android.view.ViewTreeObserver.OnScrollChangedListener {
            maybeLoadMore()
        }
        batch = LazyBatch(listener)
        container.tag = batch
        scroll.viewTreeObserver.addOnScrollChangedListener(listener)

        loadUpTo(startCount)
        container.post { maybeLoadMore() }
    }

    // Search TMDB, then add the chosen title with its exact TMDB id and poster.
    internal var tmdbSearchToken = 0
    internal var tmdbSearchTV = false





internal fun editMovie(movie: Movie) {
    val layout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(40, 20, 40, 10)
    }

    val titleInput = EditText(this).apply {
        hint = "Movie title"
        setText(movie.title)
    }

    val yearInput = EditText(this).apply {
        hint = "Release year"
        inputType = android.text.InputType.TYPE_CLASS_NUMBER
        setText(movie.year.toString())
    }

    val ratingInput = EditText(this).apply {
        hint = "Rating (0–10)"
        inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        setText(movie.rating.toString())
    }

    layout.addView(titleInput)
    layout.addView(yearInput)
    layout.addView(ratingInput)

    GoldDialogBuilder(this@MainActivity)
        .setTitle("Edit Movie")
        .setView(layout)
        .setNegativeButton("Cancel", null)
        .setPositiveButton("Save") { _, _ ->
            val newTitle = titleInput.text.toString().trim()

            if (newTitle.isNotEmpty()) {
                val newRating = ratingInput.text.toString().toFloatOrNull()

                if (newRating == null || newRating !in 0f..10f) {
                    ratingInput.error = "Enter a rating from 0 to 10"
                    Toast.makeText(this@MainActivity, "Rating must be between 0 and 10", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                movie.title = newTitle
                movie.year = yearInput.text.toString().toIntOrNull() ?: movie.year
                movie.rating = newRating

                saveMovies()
                showMovies()
            }
        }
        .show()
}


// Shared state for the TV Shows screen.
internal val tvLookupsTried = mutableSetOf<String>()
internal var tvListRefresh: (() -> Unit)? = null












// Looks up upcoming releases for the whole library. Blocking: call from a background thread.
internal fun fetchReleaseEvents(savedMovies: List<Movie>, savedShows: List<TVShow>): List<ReleaseEvent> {
    val events = mutableListOf<ReleaseEvent>()
    val today = java.time.LocalDate.now()

    fun parseDate(text: String): java.time.LocalDate? = try {
        java.time.LocalDate.parse(text)
    } catch (_: Exception) {
        null
    }

    for (movie in savedMovies) {
        try {
            // Watched movies, and movies already known to be released, cannot be upcoming.
            if (movie.watched) continue
            val knownDate = parseDate(movie.releaseDate)
            if (knownDate != null && !knownDate.isAfter(today)) continue

            var movieId = movie.tmdbId

            if (movieId <= 0) {
                val query = java.net.URLEncoder.encode(movie.title, "UTF-8")
                val search = tmdbGetJson("/search/movie?query=$query&include_adult=false")
                val results = search.optJSONArray("results") ?: continue

                val exactMatches = (0 until results.length()).map {
                    results.getJSONObject(it)
                }.filter {
                    it.optString("title", "").equals(movie.title, true) ||
                        it.optString("original_title", "").equals(movie.title, true)
                }

                val selected = if (movie.year > 0) {
                    exactMatches.firstOrNull {
                        it.optString("release_date", "").startsWith(movie.year.toString())
                    } ?: exactMatches.firstOrNull()
                } else {
                    exactMatches.firstOrNull()
                }
                if (selected == null) continue

                movieId = selected.optInt("id", 0)
                if (movieId <= 0) continue
            }

            val details = tmdbGetJson("/movie/$movieId")
            val releaseDate = details.optString("release_date", "")
            val parsed = parseDate(releaseDate)

            if (parsed != null && parsed.isAfter(today)) {
                events.add(ReleaseEvent(movie.title, releaseDate, "Movie theatrical release", "MOVIE"))
            }
        } catch (_: Exception) {
            // Ignore titles without confirmed TMDB information.
        }
    }

    for (show in savedShows) {
        try {
            var showId = show.tmdbId

            // Shows saved without a TMDB id: find them by title.
            if (showId <= 0) {
                val query = java.net.URLEncoder.encode(show.title, "UTF-8")
                val search = tmdbGetJson("/search/tv?query=$query")
                val results = search.optJSONArray("results") ?: continue
                val match = (0 until results.length())
                    .map { results.getJSONObject(it) }
                    .firstOrNull {
                        it.optString("name", "").equals(show.title, true) ||
                            it.optString("original_name", "").equals(show.title, true)
                    }
                if (match == null) continue
                showId = match.optInt("id", 0)
                if (showId <= 0) continue
            }

            val details = tmdbGetJson("/tv/$showId")

            var airDate = ""
            var season = 0
            var episode = 0
            var episodeName = ""

            // 1) TMDB's own "next episode", when it really is in the future.
            val next = details.optJSONObject("next_episode_to_air")
            val nextDate = parseDate(next?.optString("air_date", "") ?: "")
            if (next != null && nextDate != null && nextDate.isAfter(today)) {
                airDate = nextDate.toString()
                season = next.optInt("season_number", 0)
                episode = next.optInt("episode_number", 0)
                episodeName = next.optString("name", "")
            } else {
                // 2) Fallback: scan the current season for the earliest future air date.
                val status = details.optString("status", "")
                val finished = status.equals("Ended", true) || status.equals("Canceled", true)

                if (!finished) {
                    val lastSeason = details.optJSONObject("last_episode_to_air")
                        ?.optInt("season_number", 0) ?: 0
                    val seasonToCheck = maxOf(lastSeason, details.optInt("number_of_seasons", 0))

                    if (seasonToCheck > 0) {
                        val seasonJson = tmdbGetJson("/tv/$showId/season/$seasonToCheck")
                        val episodesArray = seasonJson.optJSONArray("episodes")

                        if (episodesArray != null) {
                            var bestDate: java.time.LocalDate? = null
                            var best: JSONObject? = null

                            for (i in 0 until episodesArray.length()) {
                                val candidate = episodesArray.getJSONObject(i)
                                val candidateDate = parseDate(candidate.optString("air_date", ""))
                                if (candidateDate == null || !candidateDate.isAfter(today)) continue

                                if (bestDate == null || candidateDate.isBefore(bestDate)) {
                                    bestDate = candidateDate
                                    best = candidate
                                }
                            }

                            if (best != null && bestDate != null) {
                                airDate = bestDate.toString()
                                season = best.optInt("season_number", seasonToCheck)
                                episode = best.optInt("episode_number", 0)
                                episodeName = best.optString("name", "")
                            }
                        }
                    }
                }
            }

            if (airDate.isNotEmpty()) {
                val episodeLabel = if (season > 0 && episode > 0) {
                    "Season $season, Episode $episode"
                } else {
                    "Upcoming episode"
                }
                val description = if (episodeName.isNotBlank()) {
                    "$episodeLabel • $episodeName"
                } else {
                    episodeLabel
                }
                events.add(ReleaseEvent(show.title, airDate, description, "TV EPISODE"))
            }
        } catch (_: Exception) {
            // Ignore titles without confirmed TMDB information.
        }
    }

    return events.sortedBy { it.date }
}

// Keeps reminders current even when the calendar page is never opened.
internal fun refreshReleaseEventsIfNeeded() {
    if (!ReleaseReminders.isEnabled(this)) return

    val twelveHours = 12L * 60 * 60 * 1000
    if (System.currentTimeMillis() - ReleaseReminders.lastRefresh(this) < twelveHours) return

    val savedMovies = movies.toList()
    val savedShows = tvShows.toList()
    posterExecutor.execute {
        try {
            ReleaseReminders.save(this, fetchReleaseEvents(savedMovies, savedShows))
        } catch (_: Exception) {
            // Try again next time the app opens.
        }
    }
}

override fun onRequestPermissionsResult(
    requestCode: Int,
    permissions: Array<out String>,
    grantResults: IntArray
) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults)

    if (requestCode == ReleaseReminders.PERMISSION_REQUEST) {
        val granted = grantResults.isNotEmpty() &&
            grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED
        ReleaseReminders.setEnabled(this, granted)

        if (granted) {
            ReleaseReminders.schedule(this)
            Toast.makeText(this, "Release reminders are on", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(
                this,
                "Notifications are off for CineTrack. Turn them on in Android settings to get reminders.",
                Toast.LENGTH_LONG
            ).show()
        }

        if (currentPage == "releaseCalendar") showReleaseCalendar()
    }
}







internal var pendingBackupJson: String? = null

@Deprecated("Deprecated in Android")
override fun onActivityResult(
    requestCode: Int,
    resultCode: Int,
    data: android.content.Intent?
) {
    super.onActivityResult(requestCode, resultCode, data)

    if (resultCode != RESULT_OK || data?.data == null) {
        if (requestCode == 9001) pendingBackupJson = null
        return
    }

    val uri = data.data!!

    if (requestCode == 9001) {
        val backupText = pendingBackupJson
        pendingBackupJson = null

        if (backupText == null) {
            Toast.makeText(this, "Backup data is unavailable.", Toast.LENGTH_LONG).show()
            return
        }

        try {
            contentResolver.openOutputStream(uri)?.use { output ->
                output.write(backupText.toByteArray(Charsets.UTF_8))
                output.flush()
            } ?: throw java.io.IOException("Could not open the selected file.")

            Toast.makeText(
                this,
                "CineTrack backup exported successfully.",
                Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Backup failed: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    if (requestCode == 9002) {
        try {
            val backupText = contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: throw java.io.IOException("Could not read the selected file.")

            val backup = JSONObject(backupText)

            if (backup.optString("app") != "CineTrack" ||
                backup.optInt("backupVersion", -1) != 1
            ) {
                throw IllegalArgumentException("This is not a supported CineTrack backup.")
            }

            val movieArray = backup.optJSONArray("movies")
                ?: throw IllegalArgumentException("Movie data is missing.")

            val showArray = backup.optJSONArray("tvShows")
                ?: throw IllegalArgumentException("TV show data is missing.")

            // Validate every record before offering to replace existing data.
            for (i in 0 until movieArray.length()) {
                val item = movieArray.optJSONObject(i)
                    ?: throw IllegalArgumentException("Invalid movie record.")
                if (item.optString("title").isBlank() ||
                    !item.has("year") || !item.has("rating")
                ) {
                    throw IllegalArgumentException("A movie record is incomplete.")
                }
            }

            for (i in 0 until showArray.length()) {
                val item = showArray.optJSONObject(i)
                    ?: throw IllegalArgumentException("Invalid TV show record.")
                if (item.optString("title").isBlank() ||
                    !item.has("year") || !item.has("rating")
                ) {
                    throw IllegalArgumentException("A TV show record is incomplete.")
                }

                val episodes = item.optJSONArray("episodes")
                    ?: throw IllegalArgumentException("TV episode data is missing.")

                for (j in 0 until episodes.length()) {
                    val episode = episodes.optJSONObject(j)
                        ?: throw IllegalArgumentException("Invalid episode record.")
                    if (!episode.has("season") ||
                        !episode.has("episode") ||
                        !episode.has("watched")
                    ) {
                        throw IllegalArgumentException("An episode record is incomplete.")
                    }
                }
            }

            GoldDialogBuilder(this)
                .setTitle("Restore CineTrack backup?")
                .setMessage(
                    "This backup contains ${movieArray.length()} movies and " +
                        "${showArray.length()} TV shows.\n\n" +
                        "Your current libraries will be replaced. " +
                        "This cannot be undone unless you have another backup."
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Restore") { _, _ ->
                    try {
                        val prefs = getSharedPreferences("CineTrack", MODE_PRIVATE)
                        val saved = prefs.edit()
                            .putString("movies", movieArray.toString())
                            .putString("tvShows", showArray.toString())
                            .commit()

                        if (!saved) {
                            throw java.io.IOException("Could not save restored data.")
                        }

                        loadMovies()
                        loadTVShows()

                        Toast.makeText(
                            this,
                            "Backup restored successfully.",
                            Toast.LENGTH_LONG
                        ).show()

                        recreate()
                    } catch (e: Exception) {
                        Toast.makeText(
                            this,
                            "Restore failed: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                .show()

        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Backup rejected: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}

internal fun tmdbGetJson(path: String): JSONObject {
    val token = BuildConfig.TMDB_ACCESS_TOKEN
    if (token.isBlank()) {
        throw IllegalStateException("TMDB access token is missing.")
    }

    val connection = URL("https://api.themoviedb.org/3$path")
        .openConnection() as HttpURLConnection

    connection.requestMethod = "GET"
    connection.setRequestProperty("Authorization", "Bearer $token")
    connection.setRequestProperty("Accept", "application/json")
    connection.connectTimeout = 10000
    connection.readTimeout = 15000

    try {
        val code = connection.responseCode
        val stream = if (code in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream
        }

        val body = stream?.bufferedReader()?.use { it.readText() } ?: ""

        if (code !in 200..299) {
            throw java.io.IOException("TMDB returned error $code")
        }

        return JSONObject(body)
    } finally {
        connection.disconnect()
    }
}

internal fun fetchMovieDetailsFromTMDB(
    movie: Movie,
    onComplete: () -> Unit = {}
) {
    posterExecutor.execute {
        try {
            fun normalizeTitle(value: String): String {
                return value.lowercase()
                    .replace(Regex("[^a-z0-9]"), "")
            }

            fun matchesMovie(details: JSONObject): Boolean {
                val requested = normalizeTitle(movie.title)
                val title = normalizeTitle(details.optString("title", ""))
                val original = normalizeTitle(details.optString("original_title", ""))

                if (requested.isBlank() ||
                    (requested != title && requested != original)) {
                    return false
                }

                if (movie.year > 0) {
                    val releaseDate = details.optString("release_date", "")
                    val resultYear = releaseDate.take(4).toIntOrNull()
                    if (resultYear != movie.year) return false
                }

                return true
            }

            var movieId = movie.tmdbId
            var details: JSONObject? = null

            // Verify the previously saved TMDB ID before trusting it.
            if (movieId > 0) {
                try {
                    val savedDetails = tmdbGetJson(
                        "/movie/$movieId?append_to_response=release_dates,credits"
                    )
                    if (matchesMovie(savedDetails)) {
                        details = savedDetails
                    } else {
                        movieId = 0
                    }
                } catch (_: Exception) {
                    movieId = 0
                }
            }

            // Search again if the saved ID was missing or incorrect.
            if (movieId <= 0) {
                val query = URLEncoder.encode(movie.title, "UTF-8")
                val search = tmdbGetJson(
                    "/search/movie?query=$query&include_adult=false"
                )
                val results = search.optJSONArray("results")
                    ?: throw IllegalStateException("No movie results found.")

                val candidates = (0 until results.length()).map {
                    results.getJSONObject(it)
                }

                val requested = normalizeTitle(movie.title)

                val selected = candidates.firstOrNull { candidate ->
                    val title = normalizeTitle(candidate.optString("title", ""))
                    val original = normalizeTitle(candidate.optString("original_title", ""))
                    val exactTitle = requested == title || requested == original
                    val resultYear = candidate.optString("release_date", "")
                        .take(4).toIntOrNull()

                    exactTitle && (movie.year == 0 || resultYear == movie.year)
                } ?: throw IllegalStateException(
                    "No exact title and year match found for ${movie.title}. Check the movie title and release year."
                )

                movieId = selected.getInt("id")
                details = tmdbGetJson(
                    "/movie/$movieId?append_to_response=release_dates,credits"
                )

                if (!matchesMovie(details)) {
                    throw IllegalStateException(
                        "TMDB returned a different movie. No details were imported."
                    )
                }
            }

            val verifiedDetails = details
                ?: throw IllegalStateException("Movie details could not be verified.")

            val crew = verifiedDetails.optJSONObject("credits")
                ?.optJSONArray("crew")
            val directors = mutableListOf<String>()
            if (crew != null) {
                for (i in 0 until crew.length()) {
                    val member = crew.optJSONObject(i) ?: continue
                    if (member.optString("job") == "Director") {
                        val name = member.optString("name", "")
                        if (name.isNotBlank() && name !in directors) {
                            directors.add(name)
                        }
                    }
                }
            }

            val companiesArray =
                verifiedDetails.optJSONArray("production_companies")
            val companies = mutableListOf<String>()
            if (companiesArray != null) {
                for (i in 0 until companiesArray.length()) {
                    val name = companiesArray.optJSONObject(i)
                        ?.optString("name", "") ?: ""
                    if (name.isNotBlank() && name !in companies) {
                        companies.add(name)
                    }
                }
            }

            val genresArray = verifiedDetails.optJSONArray("genres")
            val genres = mutableListOf<String>()
            if (genresArray != null) {
                for (i in 0 until genresArray.length()) {
                    genres.add(
                        genresArray.getJSONObject(i).optString("name")
                    )
                }
            }

            val releaseDate = verifiedDetails.optString("release_date", "")
            val year = releaseDate.take(4).toIntOrNull() ?: movie.year

            var contentRating = ""
            val releaseResults = verifiedDetails
                .optJSONObject("release_dates")
                ?.optJSONArray("results")

            if (releaseResults != null) {
                for (i in 0 until releaseResults.length()) {
                    val country = releaseResults.optJSONObject(i) ?: continue
                    if (country.optString("iso_3166_1") != "US") continue

                    val dates = country.optJSONArray("release_dates") ?: continue
                    for (j in 0 until dates.length()) {
                        val certification = dates.optJSONObject(j)
                            ?.optString("certification", "") ?: ""
                        if (certification.isNotBlank()) {
                            contentRating = certification
                            break
                        }
                    }
                    if (contentRating.isNotBlank()) break
                }
            }

            val poster = verifiedDetails.optString("poster_path", "")

            posterHandler.post {
                movie.tmdbId = movieId
                movie.contentRating = contentRating
                movie.contentRatingLookupAttempted = true
                movie.director = directors.joinToString(", ")
                movie.productionCompany = companies.joinToString(", ")
                movie.overview = verifiedDetails.optString("overview", "")
                movie.genres = genres.joinToString(", ")
                movie.releaseDate = releaseDate
                movie.runtime = verifiedDetails.optInt("runtime", 0)
                if (year > 0) movie.year = year

                if (poster.isNotBlank() && poster != "null") {
                    movie.posterPath = poster
                }

                saveMovies()
                onComplete()
            }
        } catch (e: Exception) {
            posterHandler.post {
                onComplete()
                Toast.makeText(
                    this,
                    "Movie details unavailable: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}

internal fun fetchTVShowDetailsFromTMDB(
    show: TVShow,
    onComplete: () -> Unit = {}
) {
    if (show.tmdbId <= 0) {
        onComplete()
        return
    }

    posterExecutor.execute {
        try {
            val details = tmdbGetJson("/tv/${show.tmdbId}?append_to_response=content_ratings")

            var contentRating = ""
            val ratingResults = details.optJSONObject("content_ratings")
                ?.optJSONArray("results")
            if (ratingResults != null) {
                for (i in 0 until ratingResults.length()) {
                    val country = ratingResults.optJSONObject(i) ?: continue
                    if (country.optString("iso_3166_1") == "US") {
                        contentRating = country.optString("rating", "")
                        if (contentRating.isNotBlank()) break
                    }
                }
            }

            val genresArray = details.optJSONArray("genres")
            val genres = mutableListOf<String>()

            if (genresArray != null) {
                for (i in 0 until genresArray.length()) {
                    genres.add(genresArray.getJSONObject(i).optString("name"))
                }
            }

            val networksArray = details.optJSONArray("networks")
            val networkNames = mutableListOf<String>()
            if (networksArray != null) {
                for (i in 0 until networksArray.length()) {
                    val name = networksArray.getJSONObject(i).optString("name", "")
                    if (name.isNotBlank() && name != "null") {
                        networkNames.add(name)
                    }
                }
            }
            val network = networkNames.distinct().joinToString(" · ")

            val firstDate = details.optString("first_air_date", "")
            val year = if (firstDate.length >= 4) {
                firstDate.substring(0, 4).toIntOrNull() ?: show.year
            } else {
                show.year
            }

            val poster = details.optString("poster_path", "")

            posterHandler.post {
                show.overview = details.optString("overview", "")
                show.genres = genres.joinToString(", ")
                show.firstAirDate = firstDate
                show.lastAirDate = details.optString("last_air_date", "")
                show.numberOfSeasons = details.optInt("number_of_seasons", 0)
                show.network = network
                show.networkLookupAttempted = true
                show.contentRating = contentRating
                show.contentRatingLookupAttempted = true
                if (show.year == 0) show.year = year
                if (show.posterPath.isBlank() && poster.isNotBlank() &&
                    poster != "null"
                ) {
                    show.posterPath = poster
                }

                saveTVShows()
                onComplete()
            }
        } catch (e: Exception) {
            posterHandler.post {
                onComplete()
                Toast.makeText(
                    this,
                    "TV details unavailable: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}

internal fun importEpisodesFromTMDB(
    show: TVShow,
    onComplete: (Boolean, String) -> Unit
) {
    posterExecutor.execute {
        try {
            var tmdbId = show.tmdbId
            var importedYear = show.year
            var importedPoster = show.posterPath

            if (tmdbId <= 0) {
                val query = URLEncoder.encode(show.title, "UTF-8")
                val search = tmdbGetJson(
                    "/search/tv?query=$query&include_adult=false"
                )

                val results = search.optJSONArray("results")
                    ?: throw IllegalStateException("No search results found.")

                if (results.length() == 0) {
                    throw IllegalStateException("TV show not found on TMDB.")
                }

                val candidates = (0 until results.length()).map {
                    results.getJSONObject(it)
                }

                val exactMatches = candidates.filter {
                    it.optString("name", "").equals(show.title, true) ||
                        it.optString("original_name", "").equals(show.title, true)
                }

                val selected = if (show.year > 0) {
                    exactMatches.firstOrNull {
                        it.optString("first_air_date", "")
                            .startsWith(show.year.toString())
                    } ?: exactMatches.firstOrNull()
                } else {
                    exactMatches.firstOrNull()
                } ?: candidates.first()

                tmdbId = selected.getInt("id")

                val date = selected.optString("first_air_date", "")
                if (importedYear == 0 && date.length >= 4) {
                    importedYear = date.substring(0, 4).toIntOrNull() ?: 0
                }

                if (importedPoster.isBlank()) {
                    importedPoster = selected.optString("poster_path", "")
                }
            }

            val details = tmdbGetJson("/tv/$tmdbId")
            val seasons = details.optJSONArray("seasons")
                ?: throw IllegalStateException("No season information found.")

            val fetchedEpisodes = mutableListOf<TVEpisode>()

            for (i in 0 until seasons.length()) {
                val season = seasons.getJSONObject(i)
                val seasonNumber = season.optInt("season_number", 0)

                if (seasonNumber <= 0) continue

                val seasonDetails = tmdbGetJson(
                    "/tv/$tmdbId/season/$seasonNumber"
                )

                val episodes = seasonDetails.optJSONArray("episodes")
                    ?: continue

                for (j in 0 until episodes.length()) {
                    val episode = episodes.getJSONObject(j)
                    val episodeNumber = episode.optInt("episode_number", 0)

                    if (episodeNumber > 0) {
                        fetchedEpisodes.add(
                            TVEpisode(seasonNumber, episodeNumber)
                        )
                    }
                }
            }

            if (fetchedEpisodes.isEmpty()) {
                throw IllegalStateException("No regular episodes were found.")
            }

            val finalId = tmdbId
            val finalYear = importedYear
            val finalPoster = importedPoster

            posterHandler.post {
                try {
                    val merged = linkedMapOf<Pair<Int, Int>, TVEpisode>()

                    for (episode in show.episodes) {
                        merged[episode.season to episode.episode] = episode
                    }

                    for (episode in fetchedEpisodes) {
                        val key = episode.season to episode.episode
                        if (!merged.containsKey(key)) {
                            merged[key] = episode
                        }
                    }

                    show.episodes.clear()
                    show.episodes.addAll(
                        merged.values.sortedWith(
                            compareBy<TVEpisode> { it.season }
                                .thenBy { it.episode }
                        )
                    )

                    show.tmdbId = finalId
                    show.year = finalYear

                    if (show.posterPath.isBlank() && finalPoster.isNotBlank()) {
                        show.posterPath = finalPoster
                    }

                    saveTVShows()

                    onComplete(
                        true,
                        "Imported ${fetchedEpisodes.size} episodes. " +
                            "${show.episodes.size} episodes in your tracker."
                    )
                } catch (e: Exception) {
                    onComplete(false, "Could not save episodes: ${e.message}")
                }
            }

        } catch (e: Exception) {
            posterHandler.post {
                onComplete(false, "Episode import failed: ${e.message}")
            }
        }
    }
}

// Episode titles come from TMDB and are cached in memory and on the device.
internal val episodeNameCache = mutableMapOf<String, Map<Int, String>>()
internal val episodeNameTime = mutableMapOf<String, Long>()

internal fun loadEpisodeNames(
    show: TVShow,
    season: Int,
    episodeNumbers: List<Int>,
    onLoaded: (Map<Int, String>) -> Unit
) {
    if (show.tmdbId <= 0) return

    val key = "${show.tmdbId}_$season"
    val prefs = getSharedPreferences("CineTrackEpisodeNames", MODE_PRIVATE)

    var loaded: Map<Int, String>? = episodeNameCache[key]
    var loadedAt = episodeNameTime[key] ?: 0L

    if (loaded == null) {
        val raw = prefs.getString(key, null)
        if (raw != null) {
            try {
                val saved = JSONObject(raw)
                val names = saved.optJSONObject("names")
                val map = mutableMapOf<Int, String>()
                if (names != null) {
                    val keys = names.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val number = k.toIntOrNull()
                        if (number != null) map[number] = names.optString(k)
                    }
                }
                loaded = map
                loadedAt = saved.optLong("t", 0L)
                episodeNameCache[key] = map
                episodeNameTime[key] = loadedAt
            } catch (_: Exception) {
                loaded = null
            }
        }
    }

    val current = loaded
    if (current != null) onLoaded(current)

    val now = System.currentTimeMillis()
    val age = now - loadedAt
    val missing = current == null || episodeNumbers.any { !current.containsKey(it) }
    val stale = current == null ||
        age > 3L * 24 * 60 * 60 * 1000 ||
        (missing && age > 6L * 60 * 60 * 1000)
    if (!stale) return

    posterExecutor.execute {
        try {
            val json = tmdbGetJson("/tv/${show.tmdbId}/season/$season")
            val episodes = json.optJSONArray("episodes") ?: return@execute

            val map = mutableMapOf<Int, String>()
            for (i in 0 until episodes.length()) {
                val episode = episodes.getJSONObject(i)
                val number = episode.optInt("episode_number", 0)
                val name = episode.optString("name", "").trim()
                if (number > 0 && name.isNotEmpty()) map[number] = name
            }

            val fetchedAt = System.currentTimeMillis()
            episodeNameCache[key] = map
            episodeNameTime[key] = fetchedAt

            val names = JSONObject()
            map.forEach { (number, name) -> names.put(number.toString(), name) }
            prefs.edit()
                .putString(
                    key,
                    JSONObject().apply {
                        put("t", fetchedAt)
                        put("names", names)
                    }.toString()
                )
                .apply()

            posterHandler.post { onLoaded(map) }
        } catch (_: Exception) {
            // No names right now; the tiles simply show without titles.
        }
    }
}

// Remembers which season tab was open, so edits do not jump to another season.
internal var tvDetailShow: TVShow? = null
internal var tvDetailSeason = -1


}

