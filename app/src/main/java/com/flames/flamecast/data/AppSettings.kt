package com.flames.flamecast.data

import android.content.Context
import android.content.SharedPreferences

/** All playable cache size choices, in bytes. GB = gigabytes (1e9). */
object CacheSizes {
    val OPTIONS = listOf(1L, 2L, 5L, 10L)   // in GB
    const val DEFAULT_GB = 2L
    fun gb(n: Long): Long = n * 1024 * 1024 * 1024
}

/** One-liner settings store._prefs("app_settings") */
class AppSettings(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    /** Currently chosen playback cache size, in GB. Default 2. */
    var cacheSizeGb: Long
        get() = prefs.getLong("cache_size_gb", CacheSizes.DEFAULT_GB)
        set(value) = prefs.edit().putLong("cache_size_gb", value).apply()

    /** Artist list sort choice. "TOTAL_PLAYS" (default) or "ALPHABETICAL". */
    var artistSort: String
        get() = prefs.getString("artist_sort", "TOTAL_PLAYS") ?: "TOTAL_PLAYS"
        set(value) = prefs.edit().putString("artist_sort", value).apply()
}
