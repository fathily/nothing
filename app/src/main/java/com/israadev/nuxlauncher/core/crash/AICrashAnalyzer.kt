package com.israadev.nuxlauncher.core.crash

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.israadev.nuxlauncher.BuildConfig
import com.israadev.nuxlauncher.core.models.LauncherSettings
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

sealed class AIStreamState {
    object Idle : AIStreamState()
    object Connecting : AIStreamState()
    data class Streaming(val fullText: String, val chunk: String) : AIStreamState()
    data class Completed(val fullText: String) : AIStreamState()
    data class Error(val errorMessage: String) : AIStreamState()
}

object AICrashAnalyzer {
    const val DEFAULT_MODEL = "openrouter/free"
    private const val OPENROUTER_ENDPOINT = "https://openrouter.ai/api/v1/chat/completions"

    private val configuredKeys: List<String>
        get() = listOf(
            BuildConfig.DEFAULT_AI_API_KEY,
            BuildConfig.DEFAULT_AI_API_KEY_2,
            BuildConfig.DEFAULT_AI_API_KEY_3
        ).map(String::trim).filter(String::isNotBlank).distinct()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    /** Returns the model actually used after applying the safe default. */
    fun getEffectiveModel(settings: LauncherSettings): String =
        settings.aiModel.trim().ifBlank { DEFAULT_MODEL }

    suspend fun analyzeCrash(
        settings: LauncherSettings,
        crashFile: File?,
        latestLogFile: File?,
        hsErrFile: File? = null
    ): String = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey(settings)
            ?: return@withContext "OpenRouter API key is not configured. Add a personal key in Settings or configure an authorized build key."

        try {
            val systemInfo = collectSystemInfo(settings)
            val crashContent = buildCrashContent(crashFile, latestLogFile, hsErrFile)
            val prompt = buildAnalysisPrompt(systemInfo, crashContent)
            val response = executeChatRequest(apiKey, getEffectiveModel(settings), prompt)
            extractResponseContent(response)
        } catch (e: Exception) {
            "Failed to analyze crash: ${e.message ?: "Unknown error"}"
        }
    }

    /**
     * Compatibility entry point used by the existing crash dialog.
     *
     * Keeps the dialog-facing API intact while using the credential-safe analyzer
     * implementation. Crash metadata and the in-memory snippet remain available
     * when a report or latest-log file cannot be read.
     */
    fun analyzeCrashStreaming(
        crashInfo: GameCrashInfo,
        settings: LauncherSettings?
    ): Flow<AIStreamState> {
        val effectiveSettings = settings ?: LauncherSettings()
        val crashFile = crashInfo.crashReportPath
            ?.takeIf { it.isNotBlank() }
            ?.let { File(it) }
        val latestLogFile = crashInfo.fullLogPath
            .takeIf { it.isNotBlank() }
            ?.let { File(it) }
        val crashContent = buildString {
            appendLine("Exit code: ${crashInfo.exitCode}")
            appendLine("Signal: ${crashInfo.isSignal}")
            appendLine("Status: ${crashInfo.getStatusBadgeText()}")
            appendLine("Message: ${crashInfo.getMainMessage()}")
            if (crashInfo.logSnippet.isNotBlank()) {
                appendLine("\n===== Captured log snippet =====")
                appendLine(crashInfo.logSnippet)
            }
            append(buildCrashContent(crashFile, latestLogFile, null))
        }.takeLast(50_000)

        return analyzeCrashStreamingContent(effectiveSettings, crashContent)
    }

    fun analyzeCrashStreaming(
        settings: LauncherSettings,
        crashFile: File?,
        latestLogFile: File?,
        hsErrFile: File? = null
    ): Flow<AIStreamState> = analyzeCrashStreamingContent(
        settings = settings,
        crashContent = buildCrashContent(crashFile, latestLogFile, hsErrFile)
    )

    private fun analyzeCrashStreamingContent(
        settings: LauncherSettings,
        crashContent: String
    ): Flow<AIStreamState> = flow {
        val apiKey = resolveApiKey(settings)
        if (apiKey == null) {
            emit(AIStreamState.Error("OpenRouter API key is not configured. Add a personal key in Settings or configure an authorized build key."))
            return@flow
        }

        emit(AIStreamState.Connecting)
        try {
            val systemInfo = collectSystemInfo(settings)
            val prompt = buildAnalysisPrompt(systemInfo, crashContent)
            val fullText = extractResponseContent(executeChatRequest(apiKey, getEffectiveModel(settings), prompt))
            emit(AIStreamState.Streaming(fullText, fullText))
            emit(AIStreamState.Completed(fullText))
        } catch (e: Exception) {
            emit(AIStreamState.Error(e.message ?: "Unknown error"))
        }
    }.flowOn(Dispatchers.IO)

    suspend fun testConnection(settings: LauncherSettings): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey(settings)
            ?: return@withContext Result.failure(
                IllegalStateException("OpenRouter API key is not configured")
            )

        runCatching {
            val response = executeChatRequest(
                apiKey = apiKey,
                model = getEffectiveModel(settings),
                prompt = "Reply with exactly: NUX AI connection successful"
            )
            extractResponseContent(response)
        }
    }

    private fun resolveApiKey(settings: LauncherSettings): String? =
        settings.aiApiKey.trim().takeIf(String::isNotBlank) ?: configuredKeys.firstOrNull()

    private fun executeChatRequest(apiKey: String, model: String, prompt: String): String {
        val payload = JsonObject().apply {
            addProperty("model", model.ifBlank { DEFAULT_MODEL })
            add("messages", JsonArray().apply {
                add(JsonObject().apply {
                    addProperty("role", "system")
                    addProperty(
                        "content",
                        "You are a Minecraft Java Edition and Android launcher crash analyst. Give concise, safe, actionable diagnostics."
                    )
                })
                add(JsonObject().apply {
                    addProperty("role", "user")
                    addProperty("content", prompt)
                })
            })
        }

        val request = Request.Builder()
            .url(OPENROUTER_ENDPOINT)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .addHeader("HTTP-Referer", "https://github.com/fathily/nothing")
            .addHeader("X-Title", "NUX Launcher Fork")
            .post(gson.toJson(payload).toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body.string()
            if (!response.isSuccessful) {
                throw IllegalStateException("AI request failed (${response.code}): ${extractApiError(body)}")
            }
            return body
        }
    }

    private fun extractResponseContent(responseBody: String): String {
        val root = JsonParser.parseString(responseBody).asJsonObject
        return root.getAsJsonArray("choices")
            ?.firstOrNull()
            ?.asJsonObject
            ?.getAsJsonObject("message")
            ?.get("content")
            ?.asString
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?: throw IllegalStateException("AI service returned an empty response")
    }

    private fun extractApiError(responseBody: String): String =
        runCatching {
            JsonParser.parseString(responseBody).asJsonObject
                .getAsJsonObject("error")
                ?.get("message")
                ?.asString
        }.getOrNull()?.takeIf(String::isNotBlank) ?: responseBody.take(300)

    private fun collectSystemInfo(settings: LauncherSettings): String = buildString {
        appendLine("Android: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
        appendLine("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        appendLine("ABI: ${android.os.Build.SUPPORTED_ABIS.joinToString()}")
        appendLine("RAM allocation: ${settings.ramMb} MB")
        appendLine("Renderer: ${settings.selectedRenderer}")
        appendLine("Vulkan driver: ${settings.vulkanDriver}")
        appendLine("Graphics API: ${settings.graphicsApi}")
        appendLine("Java runtime: ${settings.defaultJavaRuntime}")
        appendLine("Resolution mode: ${settings.gameResolutionMode}")
    }

    private fun buildCrashContent(
        crashFile: File?,
        latestLogFile: File?,
        hsErrFile: File?
    ): String = buildString {
        appendReadableFile("Minecraft crash report", crashFile)
        appendReadableFile("latest.log", latestLogFile)
        appendReadableFile("JVM fatal error log", hsErrFile)
    }.takeLast(50_000)

    private fun StringBuilder.appendReadableFile(label: String, file: File?) {
        if (file?.isFile != true) return
        appendLine("\n===== $label: ${file.name} =====")
        appendLine(runCatching { file.readText() }.getOrElse { "Unable to read file: ${it.message}" })
    }

    private fun buildAnalysisPrompt(systemInfo: String, crashContent: String): String = """
        Analyze this Minecraft Java crash from an Android launcher.

        System information:
        $systemInfo

        Logs:
        ${crashContent.ifBlank { "No readable crash or log file was supplied." }}

        Return:
        1. The most likely root cause.
        2. Evidence from the log.
        3. Ordered repair steps.
        4. Any risky or destructive step that should be avoided.
    """.trimIndent()
}
