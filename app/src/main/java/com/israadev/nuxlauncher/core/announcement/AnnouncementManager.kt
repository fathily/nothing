package com.israadev.nuxlauncher.core.announcement

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.gson.JsonParser
import com.israadev.nuxlauncher.core.network.NuxConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class NuxAnnouncement(
    val id: String = "",
    val title: String = "",
    val content: String = "",
    val imageUrl: String = "",
    val linkUrl: String = "",
    val enabled: Boolean = false,
    val targetPlatform: String = "all"
)

object AnnouncementManager {
    private const val TAG = "AnnouncementManager"
    private const val PREFS_NAME = "nux_announcement_prefs"
    private const val KEY_LAST_DISMISSED_ID = "last_dismissed_announcement_id"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private fun getPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isDismissed(context: Context, id: String): Boolean {
        if (id.isBlank()) return false
        return getPrefs(context).getString(KEY_LAST_DISMISSED_ID, null) == id
    }

    fun markDismissed(context: Context, id: String) {
        if (id.isBlank()) return
        getPrefs(context).edit().putString(KEY_LAST_DISMISSED_ID, id).apply()
    }

    /** Returns whether a fetched announcement should be shown on this device. */
    fun shouldDisplay(context: Context, announcement: NuxAnnouncement): Boolean =
        shouldDisplay(
            announcement = announcement,
            dismissedId = getPrefs(context).getString(KEY_LAST_DISMISSED_ID, null)
        )

    internal fun shouldDisplay(announcement: NuxAnnouncement, dismissedId: String?): Boolean =
        isValidForAndroid(announcement) &&
            (announcement.id.isBlank() || announcement.id != dismissedId)

    /**
     * Fetches an active announcement from a configured RTDB-compatible endpoint,
     * then falls back to an authorised NUX-compatible backend. Public builds make
     * no announcement request when neither endpoint is configured.
     */
    suspend fun fetchAnnouncement(): NuxAnnouncement? = withContext(Dispatchers.IO) {
        if (NuxConfig.ANNOUNCEMENT_BASE_URL.isNotBlank()) {
            val base = NuxConfig.ANNOUNCEMENT_BASE_URL
            val urls = listOf(
                "$base/global/announcements.json",
                "$base/settings/announcement.json"
            )
            for (url in urls) {
                fetchFrom(url, includeAuth = false)?.let { return@withContext it }
            }
        }

        if (NuxConfig.isConfigured) {
            fetchFrom("${NuxConfig.SERVER_BASE_URL}/api/announcement", includeAuth = true)
                ?.let { return@withContext it }
        }

        null
    }

    private fun fetchFrom(url: String, includeAuth: Boolean): NuxAnnouncement? {
        return try {
            val builder = Request.Builder().url(url).get()
            if (includeAuth) NuxConfig.applyAuthHeaders(builder)
            httpClient.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) return null
                val announcement = parseAnnouncementJson(response.body.string())
                if (announcement != null && isValidForAndroid(announcement)) announcement else null
            }
        } catch (error: Exception) {
            Log.w(TAG, "Announcement endpoint unavailable: $url (${error.message})")
            null
        }
    }

    internal fun isValidForAndroid(announcement: NuxAnnouncement): Boolean {
        if (!announcement.enabled) return false
        val platform = announcement.targetPlatform.trim().lowercase()
        return platform.isEmpty() || platform == "all" || platform == "android"
    }

    internal fun parseAnnouncementJson(json: String): NuxAnnouncement? {
        if (json.isBlank() || json == "null") return null
        return try {
            val element = JsonParser.parseString(json)
            if (!element.isJsonObject) return null
            val objectValue = element.asJsonObject

            fun string(key: String): String =
                objectValue.get(key)?.takeUnless { it.isJsonNull }?.asString.orEmpty()

            val enabled = objectValue.get("enabled")?.takeUnless { it.isJsonNull }?.let { value ->
                if (value.isJsonPrimitive && value.asJsonPrimitive.isBoolean) value.asBoolean
                else value.asString.equals("true", ignoreCase = true)
            } ?: false

            NuxAnnouncement(
                id = string("id"),
                title = string("title"),
                content = string("content"),
                imageUrl = string("imageUrl"),
                linkUrl = string("linkUrl"),
                enabled = enabled,
                targetPlatform = string("targetPlatform").ifBlank { "all" }
            )
        } catch (_: Exception) {
            // Parsing is intentionally side-effect free so malformed remote data can be
            // rejected safely in both production and local JVM tests.
            null
        }
    }
}
