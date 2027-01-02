package com.example.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Single preset calendar entry parsed from GitHub `main/calendars.json`.
 */
data class PresetCalendarEntry(
    val id: String,
    val name: String,
    val school: String,
    val term: String?,
    val icsUrl: String,
    val enabled: Boolean
)

/**
 * Parsed payload of GitHub `main/calendars.json`.
 */
data class PresetCalendarCatalog(
    val version: Int,
    val updatedAt: String,
    val calendars: List<PresetCalendarEntry>
) {
    val requiresAppUpdate: Boolean
        get() = version > PresetCalendarManager.SUPPORTED_SCHEMA_VERSION
}

sealed class PresetCalendarFetchResult {
    data class Success(val catalog: PresetCalendarCatalog) : PresetCalendarFetchResult()
    data class Error(val message: String) : PresetCalendarFetchResult()
}

/**
 * Fetches and parses the preset school calendar registry (`calendars.json`) from
 * the public GitHub repository's `main` branch. The preset list is intentionally NOT
 * bundled inside the APK so updates to school calendar URLs propagate automatically.
 */
object PresetCalendarManager {
    const val SUPPORTED_SCHEMA_VERSION = 1
    const val CALENDARS_JSON_RAW_URL =
        "https://raw.githubusercontent.com/${AppUpdateManager.GITHUB_OWNER}/${AppUpdateManager.GITHUB_REPO}/main/calendars.json"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(NetworkTrafficGuard.createInterceptor())
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun parseCatalogJson(jsonText: String): PresetCalendarCatalog? {
        return try {
            val root = JSONObject(jsonText)
            val version = root.optInt("version", 0)
            if (version <= 0) return null
            val updatedAt = if (root.isNull("updated_at")) "" else root.optString("updated_at", "").trim()
            val arr = root.optJSONArray("calendars") ?: return null
            val entries = mutableListOf<PresetCalendarEntry>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = if (obj.isNull("id")) "" else obj.optString("id", "").trim()
                val name = if (obj.isNull("name")) "" else obj.optString("name", "").trim()
                val school = if (obj.isNull("school")) "" else obj.optString("school", "").trim()
                val term = if (obj.isNull("term")) null else obj.optString("term", "").trim().ifEmpty { null }
                val icsUrl = if (obj.isNull("ics_url")) "" else obj.optString("ics_url", "").trim()
                val enabled = obj.optBoolean("enabled", true)
                if (id.isNotBlank() && name.isNotBlank() && icsUrl.isNotBlank()) {
                    entries.add(
                        PresetCalendarEntry(
                            id = id,
                            name = name,
                            school = school,
                            term = term,
                            icsUrl = icsUrl,
                            enabled = enabled
                        )
                    )
                }
            }
            PresetCalendarCatalog(
                version = version,
                updatedAt = updatedAt,
                calendars = entries
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchCatalogFromGitHub(): PresetCalendarFetchResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(CALENDARS_JSON_RAW_URL)
            .header("Accept", "application/json, text/plain, */*")
            .header("Cache-Control", "no-cache")
            .get()
            .build()

        return@withContext try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext PresetCalendarFetchResult.Error(
                        "無法讀取預設行事曆清單（HTTP ${response.code}）"
                    )
                }
                val body = response.body?.string().orEmpty()
                val parsed = parseCatalogJson(body)
                    ?: return@withContext PresetCalendarFetchResult.Error("預設行事曆清單格式無效，請稍後再試。")
                PresetCalendarFetchResult.Success(parsed)
            }
        } catch (e: IOException) {
            PresetCalendarFetchResult.Error("連線 GitHub 讀取行事曆清單失敗：${e.localizedMessage ?: "網路異常"}")
        } catch (e: Exception) {
            PresetCalendarFetchResult.Error("讀取行事曆清單發生錯誤：${e.localizedMessage ?: "未知錯誤"}")
        }
    }
}
