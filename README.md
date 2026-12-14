# CineTrack

A personal movie and TV tracker for Android: library, watchlist, ratings and reviews,
episode progress, release calendar with reminders, statistics, and backup/restore.

Written in Kotlin with a code-built UI. Movie and TV data comes from TMDB.

## Build

1. Create `local.properties` in the project root and add your own token:
   `TMDB_ACCESS_TOKEN=your_token_here`
2. Run `./gradlew assembleDebug`.

The token is never committed to the repository.

This product uses the TMDB API but is not endorsed or certified by TMDB.
