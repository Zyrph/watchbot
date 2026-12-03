package com.psych.spotifywatchdog

import android.content.Context
import android.net.Uri

object Prefs {
    private const val PREFS_NAME = "spotify_watchdog_prefs"
    private const val KEY_PLAYLIST_URI = "playlist_uri"
    private const val KEY_INTERVAL_SECONDS = "interval_seconds"
    private const val KEY_WATCHDOG_ENABLED = "watchdog_enabled"
    private const val KEY_LAST_STATUS = "last_status"

    const val DEFAULT_PLAYLIST_URI = "spotify:playlist:37i9dQZF1DXcBWIGoYBM5M"
    const val DEFAULT_INTERVAL_SECONDS = 20

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getPlaylistUri(context: Context): String {
        return prefs(context).getString(KEY_PLAYLIST_URI, DEFAULT_PLAYLIST_URI)
            ?: DEFAULT_PLAYLIST_URI
    }

    fun setPlaylistUri(context: Context, rawInput: String): String {
        val normalized = normalizeSpotifyUri(rawInput)
        prefs(context).edit().putString(KEY_PLAYLIST_URI, normalized).apply()
        return normalized
    }

    fun getIntervalSeconds(context: Context): Int {
        return prefs(context).getInt(KEY_INTERVAL_SECONDS, DEFAULT_INTERVAL_SECONDS)
            .coerceAtLeast(10)
    }

    fun setIntervalSeconds(context: Context, seconds: Int) {
        prefs(context).edit().putInt(KEY_INTERVAL_SECONDS, seconds.coerceAtLeast(10)).apply()
    }

    fun isWatchdogEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_WATCHDOG_ENABLED, false)
    }

    fun setWatchdogEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_WATCHDOG_ENABLED, enabled).apply()
    }

    fun getLastStatus(context: Context): String {
        return prefs(context).getString(KEY_LAST_STATUS, "Stopped") ?: "Stopped"
    }

    fun setLastStatus(context: Context, status: String) {
        prefs(context).edit().putString(KEY_LAST_STATUS, status).apply()
    }

    /**
     * Converts open.spotify.com URLs (e.g., https://open.spotify.com/playlist/123?si=abc)
     * into spotify:playlist:123 URIs so Spotify opens directly into playback context.
     */
    fun normalizeSpotifyUri(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return DEFAULT_PLAYLIST_URI
        if (trimmed.startsWith("spotify:")) return trimmed

        return try {
            val uri = Uri.parse(trimmed)
            val host = uri.host ?: ""
            if (host.contains("spotify.com")) {
                val segments = uri.pathSegments.filter { it.isNotBlank() && !it.startsWith("intl-") }
                if (segments.size >= 2) {
                    "spotify:${segments[0]}:${segments[1]}"
                } else {
                    trimmed
                }
            } else {
                trimmed
            }
        } catch (_: Exception) {
            trimmed
        }
    }
}
