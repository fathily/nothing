package com.israadev.nuxlauncher.core.lang

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.israadev.nuxlauncher.core.settings.SettingsManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.InputStreamReader
import java.util.Locale

/** Metadata for a language pack stored in assets/lang. */
data class LanguageInfo(
    val code: String,
    val name: String,
    val flag: String = "🌐",
    val author: String = ""
)

/** JSON-backed localization manager with an English fallback. */
object NuxLanguageManager {
    private const val TAG = "NuxLanguageManager"
    private const val LANG_FOLDER = "lang"
    const val DEFAULT_LANGUAGE_CODE = "id-ID"
    const val FALLBACK_LANGUAGE_CODE = "en-US"

    private val _availableLanguages = MutableStateFlow<List<LanguageInfo>>(emptyList())
    val availableLanguages: StateFlow<List<LanguageInfo>> = _availableLanguages.asStateFlow()

    private val _currentLanguage = MutableStateFlow(
        LanguageInfo(DEFAULT_LANGUAGE_CODE, "Bahasa Indonesia", "🇮🇩")
    )
    val currentLanguage: StateFlow<LanguageInfo> = _currentLanguage.asStateFlow()

    private val translations = mutableMapOf<String, String>()
    private val fallbackTranslations = mutableMapOf<String, String>()
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        discoverLanguages(context)
        loadFallback(context)
        val saved = SettingsManager.settings.value.language
        setLanguage(saved.ifBlank { DEFAULT_LANGUAGE_CODE })
    }

    fun setLanguage(code: String): Boolean {
        val context = appContext ?: return false
        val selected = _availableLanguages.value.firstOrNull { it.code == code }
            ?: _availableLanguages.value.firstOrNull { it.code == FALLBACK_LANGUAGE_CODE }
            ?: return false
        return runCatching {
            translations.clear()
            translations.putAll(loadLanguageMap(context, selected.code))
            _currentLanguage.value = selected
            true
        }.getOrElse {
            Log.e(TAG, "Failed to load language ${selected.code}", it)
            false
        }
    }

    fun translate(key: String, vararg args: Any): String {
        val raw = translations[key] ?: fallbackTranslations[key] ?: key
        return if (args.isEmpty()) raw else runCatching {
            String.format(Locale.getDefault(), raw, *args)
        }.getOrDefault(raw)
    }

    fun get(key: String, vararg args: Any): String = translate(key, *args)

    private fun discoverLanguages(context: Context) {
        val files = context.assets.list(LANG_FOLDER).orEmpty()
        _availableLanguages.value = files
            .filter { it.endsWith(".json", ignoreCase = true) }
            .mapNotNull { filename ->
                runCatching {
                    val code = filename.removeSuffix(".json")
                    val root = loadJson(context, code)
                    val meta = root.getAsJsonObject("_meta")
                    LanguageInfo(
                        code = meta?.get("code")?.asString ?: code,
                        name = meta?.get("name")?.asString ?: code,
                        flag = meta?.get("flag")?.asString ?: "🌐",
                        author = meta?.get("author")?.asString ?: ""
                    )
                }.onFailure { Log.w(TAG, "Skipping invalid language file $filename", it) }
                    .getOrNull()
            }
            .sortedWith(compareBy({ it.code != DEFAULT_LANGUAGE_CODE }, { it.code != FALLBACK_LANGUAGE_CODE }, { it.name }))
    }

    private fun loadFallback(context: Context) {
        fallbackTranslations.clear()
        runCatching { fallbackTranslations.putAll(loadLanguageMap(context, FALLBACK_LANGUAGE_CODE)) }
            .onFailure { Log.e(TAG, "Failed to load fallback language", it) }
    }

    private fun loadLanguageMap(context: Context, code: String): Map<String, String> {
        val output = linkedMapOf<String, String>()
        flatten(loadJson(context, code), "", output)
        return output
    }

    private fun loadJson(context: Context, code: String): JsonObject {
        context.assets.open("$LANG_FOLDER/$code.json").use { input ->
            InputStreamReader(input, Charsets.UTF_8).use { reader ->
                return JsonParser.parseReader(reader).asJsonObject
            }
        }
    }

    private fun flatten(node: JsonObject, prefix: String, output: MutableMap<String, String>) {
        node.entrySet().forEach { (name, value) ->
            if (name == "_meta") return@forEach
            val key = if (prefix.isBlank()) name else "$prefix.$name"
            when {
                value.isJsonObject -> flatten(value.asJsonObject, key, output)
                value.isJsonPrimitive -> output[key] = value.asString
            }
        }
    }
}

@Composable
fun tr(key: String, vararg args: Any): String {
    val current by NuxLanguageManager.currentLanguage.collectAsState()
    current.code
    return NuxLanguageManager.translate(key, *args)
}

/** Translation helper for toasts, callbacks, and other non-composable code. */
fun trStr(key: String, vararg args: Any): String = NuxLanguageManager.translate(key, *args)
