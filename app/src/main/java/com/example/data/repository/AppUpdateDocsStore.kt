package com.example.data.repository

import android.content.SharedPreferences
import com.example.BuildConfig
import com.example.util.AppUpdateManager

/**
 * V4.1.7 Domain Store: Encapsulates public GitHub Release update preferences
 * and README documentation cache (with ETag conditional request metadata).
 *
 * Delegated by [ScoreRepository] to keep the facade API backward-compatible
 * while isolating persistence keys by domain.
 */
class AppUpdateDocsStore(
    private val prefs: SharedPreferences
) {
    var updateCheckIntervalDays: Int
        get() = prefs.getInt(KEY_UPDATE_INTERVAL_DAYS, AppUpdateManager.DEFAULT_CHECK_INTERVAL_DAYS)
            .let { if (it in AppUpdateManager.CHECK_INTERVAL_OPTIONS_DAYS) it else AppUpdateManager.DEFAULT_CHECK_INTERVAL_DAYS }
        set(value) {
            val sanitized = if (value in AppUpdateManager.CHECK_INTERVAL_OPTIONS_DAYS) {
                value
            } else {
                AppUpdateManager.DEFAULT_CHECK_INTERVAL_DAYS
            }
            prefs.edit().putInt(KEY_UPDATE_INTERVAL_DAYS, sanitized).apply()
        }

    var lastUpdateCheckTimestamp: Long
        get() = prefs.getLong(KEY_UPDATE_LAST_CHECK_TS, 0L)
        set(value) = prefs.edit().putLong(KEY_UPDATE_LAST_CHECK_TS, value).apply()

    var skippedUpdateTag: String
        get() = prefs.getString(KEY_UPDATE_SKIPPED_TAG, "") ?: ""
        set(value) = prefs.edit().putString(KEY_UPDATE_SKIPPED_TAG, value.trim()).apply()

    /**
     * Whether to include GitHub Pre-release builds when checking for updates.
     * Defaults to true if the currently installed build is itself a pre-release (e.g. "4.2.0-beta.3").
     */
    var includePrereleaseUpdates: Boolean
        get() {
            val defaultVal = isPrereleaseVersionName(BuildConfig.VERSION_NAME)
            return if (prefs.contains(KEY_UPDATE_INCLUDE_PRERELEASE)) {
                prefs.getBoolean(KEY_UPDATE_INCLUDE_PRERELEASE, defaultVal)
            } else {
                defaultVal
            }
        }
        set(value) = prefs.edit().putBoolean(KEY_UPDATE_INCLUDE_PRERELEASE, value).apply()

    fun clearIncludePrereleaseOverride() {
        prefs.edit().remove(KEY_UPDATE_INCLUDE_PRERELEASE).apply()
    }

    var cachedReadmeMarkdown: String
        get() = prefs.getString(KEY_README_CONTENT, "") ?: ""
        set(value) = prefs.edit().putString(KEY_README_CONTENT, value).apply()

    var cachedReadmeEtag: String
        get() = prefs.getString(KEY_README_ETAG, "") ?: ""
        set(value) = prefs.edit().putString(KEY_README_ETAG, value.trim()).apply()

    var lastReadmeSyncTimestamp: Long
        get() = prefs.getLong(KEY_README_LAST_SYNC_TS, 0L)
        set(value) = prefs.edit().putLong(KEY_README_LAST_SYNC_TS, value).apply()

    var lastReadmeCheckTimestamp: Long
        get() = prefs.getLong(KEY_README_LAST_CHECK_TS, 0L)
        set(value) = prefs.edit().putLong(KEY_README_LAST_CHECK_TS, value).apply()

    fun saveReadmeCache(content: String, etag: String?, syncedAtMs: Long) {
        prefs.edit()
            .putString(KEY_README_CONTENT, content)
            .putString(KEY_README_ETAG, etag.orEmpty().trim())
            .putLong(KEY_README_LAST_SYNC_TS, syncedAtMs)
            .putLong(KEY_README_LAST_CHECK_TS, syncedAtMs)
            .apply()
    }

    fun markReadmeCheckedNotModified(checkedAtMs: Long, etag: String? = null) {
        val editor = prefs.edit().putLong(KEY_README_LAST_CHECK_TS, checkedAtMs)
        if (!etag.isNullOrBlank()) {
            editor.putString(KEY_README_ETAG, etag.trim())
        }
        editor.apply()
    }

    fun clearReadmeCache() {
        prefs.edit()
            .remove(KEY_README_CONTENT)
            .remove(KEY_README_ETAG)
            .remove(KEY_README_LAST_SYNC_TS)
            .remove(KEY_README_LAST_CHECK_TS)
            .apply()
    }

    companion object {
        private const val KEY_UPDATE_INTERVAL_DAYS = "app_update_interval_days"
        private const val KEY_UPDATE_LAST_CHECK_TS = "app_update_last_check_ts"
        private const val KEY_UPDATE_SKIPPED_TAG = "app_update_skipped_tag"
        private const val KEY_UPDATE_INCLUDE_PRERELEASE = "app_update_include_prerelease"

        private const val KEY_README_CONTENT = "github_readme_cached_md"
        private const val KEY_README_ETAG = "github_readme_cached_etag"
        private const val KEY_README_LAST_SYNC_TS = "github_readme_last_sync_ts"
        private const val KEY_README_LAST_CHECK_TS = "github_readme_last_check_ts"

        fun isPrereleaseVersionName(versionName: String): Boolean =
            versionName.trim().contains("-")
    }
}
