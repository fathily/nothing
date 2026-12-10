package com.israadev.nuxlauncher.core.network

import com.israadev.nuxlauncher.BuildConfig
import okhttp3.Request

/**
 * Central network configuration.
 *
 * Private endpoints and keys are injected at build time from `local.properties`
 * or CI environment variables. Public builds remain usable without a private
 * backend, and update checks fall back to this fork's GitHub Releases feed.
 */
object NuxConfig {
    val SERVER_BASE_URL: String = BuildConfig.SERVER_BASE_URL.trim().trimEnd('/')
    val SERVER_API_KEY: String = BuildConfig.SERVER_API_KEY.trim()
    val ANNOUNCEMENT_BASE_URL: String = BuildConfig.ANNOUNCEMENT_BASE_URL.trim().trimEnd('/')

    val isConfigured: Boolean
        get() = SERVER_BASE_URL.isNotBlank()

    val CANDIDATE_BASES: List<String>
        get() = if (isConfigured) listOf(SERVER_BASE_URL) else emptyList()

    val UPLOAD_IMAGE_URL: String
        get() = if (isConfigured) "$SERVER_BASE_URL/upload/image" else ""

    val LIVEKIT_TOKEN_URL: String
        get() = if (isConfigured) "$SERVER_BASE_URL/livekit/token" else ""

    /** NUX backend update endpoint, with the fork's GitHub Releases as fallback. */
    val UPDATE_ENDPOINT: String
        get() = if (isConfigured) "$SERVER_BASE_URL/getAndroidVersion" else OFFICIAL_UPDATE_ENDPOINT

    const val OFFICIAL_UPDATE_ENDPOINT =
        "https://api.github.com/repos/fathily/nothing/releases/latest"

    val BUY_KEY_URL: String
        get() = if (isConfigured) "$SERVER_BASE_URL/android-key" else ""

    /**
     * Adds the optional API key expected by an authorised NUX-compatible backend.
     * No authentication header is emitted when the key is empty.
     */
    fun applyAuthHeaders(
        builder: Request.Builder,
        includeJsonContentType: Boolean = false
    ): Request.Builder {
        if (SERVER_API_KEY.isNotBlank()) {
            builder.header("X-API-Key", SERVER_API_KEY)
            builder.header("Authorization", "Bearer $SERVER_API_KEY")
        }
        if (includeJsonContentType) {
            builder.header("Content-Type", "application/json")
        }
        return builder
    }

    /**
     * Resolves an absolute or backend-relative download URL.
     * Relative URLs deliberately resolve to an empty string when no backend is configured.
     */
    fun getDownloadUrl(relativeOrAbsolute: String): String {
        val candidate = relativeOrAbsolute.trim()
        if (candidate.startsWith("https://", ignoreCase = true) ||
            candidate.startsWith("http://", ignoreCase = true)
        ) {
            return candidate
        }
        if (!isConfigured || candidate.isBlank()) return ""
        return "$SERVER_BASE_URL/${candidate.removePrefix("/")}"
    }
}
