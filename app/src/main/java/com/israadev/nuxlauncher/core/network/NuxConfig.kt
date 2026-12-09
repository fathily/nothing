package com.israadev.nuxlauncher.core.network

import com.israadev.nuxlauncher.BuildConfig
import okhttp3.Request

/**
 * Central network configuration.
 *
 * Private endpoints and keys are injected at build time from `local.properties`
 * (or CI env), so public fork clones without those values keep working locally
 * without leaking production endpoints:
 *  - `nux.server.url` / NUX_SERVER_URL      -> SERVER_BASE_URL
 *  - `nux.server.api.key` / NUX_SERVER_API_KEY -> SERVER_API_KEY
 *
 * When no backend is configured the launcher stays fully usable and update
 * checks fall back to the fork's public GitHub Releases feed.
 */
object NuxConfig {
    val SERVER_BASE_URL: String = BuildConfig.SERVER_BASE_URL.trim().trimEnd('/')
    val SERVER_API_KEY: String = BuildConfig.SERVER_API_KEY.trim()

    val isConfigured: Boolean
        get() = SERVER_BASE_URL.isNotBlank()

    val CANDIDATE_BASES: List<String>
        get() = if (isConfigured) listOf(SERVER_BASE_URL) else emptyList()

    val UPLOAD_IMAGE_URL: String
        get() = if (isConfigured) "$SERVER_BASE_URL/upload/image" else ""

    val LIVEKIT_TOKEN_URL: String
        get() = if (isConfigured) "$SERVER_BASE_URL/livekit/token" else ""

    /** NUX backend update endpoint, with the fork's GitHub Releases as public fallback. */
    val UPDATE_ENDPOINT: String
        get() = if (isConfigured) "$SERVER_BASE_URL/getAndroidVersion" else OFFICIAL_UPDATE_ENDPOINT

    const val OFFICIAL_UPDATE_ENDPOINT =
        "https://api.github.com/repos/fathily/nothing/releases/latest"

    val BUY_KEY_URL: String
        get() = if (isConfigured) "$SERVER_BASE_URL/android-key" else ""

    /**
     * Attach optional API-key auth headers to an OkHttp request.
     * No-op when SERVER_API_KEY is blank, so public builds are unaffected.
     */
    fun applyAuthHeaders(
        builder: Request.Builder,
        includeBearerIfEmpty: Boolean = true
    ): Request.Builder {
        if (SERVER_API_KEY.isNotBlank()) {
            builder.header("X-API-Key", SERVER_API_KEY)
            builder.header("x-api-key", SERVER_API_KEY)
            if (includeBearerIfEmpty) {
                builder.header("Authorization", "Bearer $SERVER_API_KEY")
            }
        }
        return builder
    }

    /**
     * Build a full download URL.
     * Absolute http(s) URLs are returned as-is; relative paths are joined with SERVER_BASE_URL.
     * Returns "" when no backend is configured and the path is relative.
     */
    fun getDownloadUrl(relativeOrAbsolute: String): String {
        if (relativeOrAbsolute.startsWith("http://", ignoreCase = true) ||
            relativeOrAbsolute.startsWith("https://", ignoreCase = true)
        ) {
            return relativeOrAbsolute
        }
        val cleanPath = relativeOrAbsolute.removePrefix("/")
        return if (isConfigured) "$SERVER_BASE_URL/$cleanPath" else ""
    }
}
