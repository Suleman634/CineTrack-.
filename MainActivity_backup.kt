package com.example.cinetrack

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.EditText
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.app.AlertDialog
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
private val movies = mutableListOf<Movie>()
private fun saveMovies() {
    val prefs = getSharedPreferences("CineTrack", MODE_PRIVATE)
    val array = JSONArray()

    for (movie in movies) {
        val obj = JSONObject()
        obj.put("title", movie.title)
        obj.put("year", movie.year)
        obj.put("rating", movie.rating.toDouble())
        obj.put("watched", movie.watched)
        array.put(obj)
    }

    prefs.edit().putString("movies", array.toString()).apply()
}

private fun loadMovies() {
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
                obj.getBoolean("watched")
            )
        )
    }
}

    private val bg = Color.rgb(18, 18, 18)
    private val red = Color.rgb(229, 9, 20)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadMovies()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(20, 35, 20, 20)
        }

        val title = TextView(this).apply {
            text = "CINETRACK"
            textSize = 30f
            setTextColor(red)
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "YOUR PERSONAL ENTERTAINMENT TRACKER"
            textSize = 11f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }

        root.addView(title)
        root.addView(subtitle)

        addSection(root, "MY LIBRARY")
        addButton(root, "🎬  Movies") {
            showMovies()
        }
        addButton(root, "📺  TV Shows")

        addSection(root, "MY WATCHING")
        addButton(root, "▶  Currently Watching")
        addButton(root, "✓  Watched")
        addButton(root, "＋  Watchlist")

        addSection(root, "MY COLLECTION")
        addButton(root, "⭐  Ratings & Reviews")
        addButton(root, "📊  Statistics")

        setContentView(root)
    }

    private fun addSection(root: LinearLayout, text: String) {
        val heading = TextView(this).apply {
            this.text = text
            textSize = 14f
            setTextColor(red)
            setPadding(0, 28, 0, 10)
        }
        root.addView(heading)
    }

    private fun addButton(
        root: LinearLayout,
        text: String,
        onClick: () -> Unit = {}
    ) {
        val button = TextView(this).apply {
            this.text = text
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(18, 17, 18, 17)
            setBackgroundColor(Color.rgb(38, 38, 38))
            setOnClickListener {
                onClick()
   }   
     }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = 8
        root.addView(button, params)
    }

    private fun showMovies() {
        val screen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 40, 24, 24)
            setBackgroundColor(bg)
        }

        val heading = TextView(this).apply {
            text = "MY MOVIES"
            textSize = 26f
            setTextColor(red)
        }

        val empty = TextView(this).apply {
            text = "Your movie collection starts here."
            textSize = 16f
            setTextColor(Color.LTGRAY)
            setPadding(0, 30, 0, 30)
        }

        val back = TextView(this).apply {
            text = "← BACK TO HOME"
            textSize = 16f
            setTextColor(red)
            setOnClickListener { recreate() }
        }

        screen.addView(heading)
val input = EditText(this).apply {
    hint = "Enter movie title"
    setHintTextColor(Color.GRAY)
    setTextColor(Color.WHITE)
    textSize = 16f
}
val yearInput = EditText(this).apply {
    hint = "Release year"
    inputType = android.text.InputType.TYPE_CLASS_NUMBER
    setHintTextColor(Color.GRAY)
    setTextColor(Color.WHITE)
    textSize = 16f
}
val ratingInput = EditText(this).apply {
    hint = "Your rating (0–10)"
    inputType = android.text.InputType.TYPE_CLASS_NUMBER or
            android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
    setHintTextColor(Color.GRAY)
    setTextColor(Color.WHITE)
    textSize = 16f
}

val add = TextView(this).apply {
    text = "+ ADD MOVIE"
    textSize = 18f
    setTextColor(red)
    setPadding(0, 20, 0, 20)
    setOnClickListener {
        val name = input.text.toString().trim()
        if (name.isNotEmpty()) {

        val year = yearInput.text.toString().toIntOrNull() ?: 0
        val rating = ratingInput.text.toString().toFloatOrNull() ?: 0f
        movies.add(Movie(name, year, rating))
        saveMovies()
            input.text.clear()
            showMovies()
        }
    }
}

screen.addView(input)
screen.addView(yearInput)
screen.addView(ratingInput)
screen.addView(add)  
    val searchInput = EditText(this).apply {
        hint = "Search your movies..."
        setHintTextColor(Color.GRAY)
        setTextColor(Color.WHITE)
        textSize = 16f
}
    screen.addView(searchInput)
    var watchFilter = "All"
    var sortOrder = "Title A-Z"

val filterRow = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
}

for (filter in listOf("All", "Watched", "Unwatched")) {
    val button = TextView(this).apply {
        text = filter
        textSize = 15f
        setTextColor(Color.WHITE)
        setPadding(16, 14, 16, 14)

        setOnClickListener {
            watchFilter = filter
            refreshMovieList(searchInput.text.toString())
        }
    }
    filterRow.addView(button)
}

screen.addView(filterRow)

val sortRow = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
}

for (sort in listOf("Title A-Z", "Year Newest", "Rating Highest")) {
    val button = TextView(this).apply {
        text = sort
        textSize = 13f
        setTextColor(Color.RED)
        setPadding(10, 14, 10, 14)

        setOnClickListener {
            sortOrder = sort
            refreshMovieList(searchInput.text.toString())
        }
    }
    sortRow.addView(button)
}

screen.addView(sortRow)

val movieList = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
}

fun refreshMovieList(query: String = "") {
    movieList.removeAllViews()
    empty.visibility = if (movies.none {
    it.title.contains(query, ignoreCase = true) &&
    when (watchFilter) {
        "Watched" -> it.watched
        "Unwatched" -> !it.watched
        else -> true
    }
}) View.VISIBLE else View.GONE
    val filteredMovies = movies.filter {
    it.title.contains(query, ignoreCase = true) &&
    when (watchFilter) {
        "Watched" -> it.watched
        "Unwatched" -> !it.watched
        else -> true
    }
}.let { list ->
    when (sortOrder) {
        "Year Newest" -> list.sortedByDescending { it.year }
        "Rating Highest" -> list.sortedByDescending { it.rating }
        else -> list.sortedBy { it.title.lowercase() }
    }
}

for (movie in filteredMovies) {
        val item = TextView(this).apply {
            text = buildString {
                append("🎬  ${movie.title}")
                if (movie.year > 0) append(" (${movie.year})")
                if (movie.rating > 0) append("  ⭐ ${movie.rating}/10")
                append(if (movie.watched) "  ✓ WATCHED" else "  • UNWATCHED")
            }
            textSize = 17f
            setTextColor(Color.WHITE)
            setPadding(12, 18, 12, 18)

            setOnClickListener {
                movie.watched = !movie.watched
                saveMovies()
                refreshMovieList(searchInput.text.toString())
            }

setOnLongClickListener {
    val options = arrayOf("Edit Movie", "Delete Movie")

    AlertDialog.Builder(this@MainActivity)
        .setTitle(movie.title)
        .setItems(options) { _, choice ->
            if (choice == 0) {
                editMovie(movie)
            } else {
                AlertDialog.Builder(this@MainActivity)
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
        .show()

    true
}
        }
        movieList.addView(item)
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
refreshMovieList()
    screen.addView(empty)
        screen.addView(back)

        setContentView(screen)
    }
private fun editMovie(movie: Movie) {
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

    AlertDialog.Builder(this)
        .setTitle("Edit Movie")
        .setView(layout)
        .setNegativeButton("Cancel", null)
        .setPositiveButton("Save") { _, _ ->
            val newTitle = titleInput.text.toString().trim()

            if (newTitle.isNotEmpty()) {
                movie.title = newTitle
                movie.year = yearInput.text.toString().toIntOrNull() ?: movie.year
                movie.rating = ratingInput.text.toString().toFloatOrNull() ?: movie.rating

                saveMovies()
                showMovies()
            }
        }
        .show()
}
}
