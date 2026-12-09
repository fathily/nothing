package com.israadev.nuxlauncher.core.network

import com.israadev.nuxlauncher.BuildConfig
import okhttp3.Request

/**
 * Central network configuration. Private endpoints and keys are injected at build time;
 * standalone builds keep local launcher functions and use the fork release feed for updates.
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

    val UPDATE_ENDPOINT: String
        get() = if (isConfigured) "$SERVER_BASE_URL/getAndroidVersion" else OFFICIAL_UPDATE_ENDPOINT

    const val OFFICIAL_UPDATE_ENDPOINT =
        "https://api.github.com/repos/fathily/nothing/releases/latest"

    val BUY_KEY_URL: String
        get() = if (isConfigured) "$SERVER_BASE_URL/android-key" else ""

    fun applyAuthHeaders(builder: Request.Builder, includeJsonContentType: Boolean = false): Request.Builder {
        if (SERVER_API_KEY.isNotBlank()) {
            builder.header("X-API-Key", SERVER_API_KEY)
        }
        if (includeJsonContentType) {
            builder.header("Content-Type", "application/json")
        }
        return builder
    }
}
