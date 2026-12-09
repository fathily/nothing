package com.israadev.nuxlauncher.core.settings

import android.app.ActivityManager
import android.content.Context
import com.google.gson.Gson
import com.israadev.nuxlauncher.core.crash.AICrashAnalyzer
import com.israadev.nuxlauncher.core.models.LauncherSettings
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object SettingsManager {
    private const val MIGRATION_PREFS = "nux_settings_mig"
    private const val MIGRATION_AUTO_ANALYZE = "migrated_ai_auto_analyze_default_off"

    private val gson = Gson()

    // Settings changes can happen rapidly while dragging sliders/text fields.
    // Keep disk I/O off the UI thread and serialize writes to avoid stale data
    // overwriting newer settings on low-end devices.
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val _settings = MutableStateFlow(LauncherSettings())
    val settings: StateFlow<LauncherSettings> = _settings.asStateFlow()

    private fun getSettingsFile(context: Context): File =
        File(context.filesDir, "settings.json")

    fun init(context: Context) {
        val appContext = context.applicationContext
        val file = getSettingsFile(appContext)
        if (file.exists()) {
            try {
                val loaded = gson.fromJson(file.readText(), LauncherSettings::class.java)
                if (loaded != null) {
                    val migrated = migrateLoadedSettings(appContext, loaded)
                    _settings.value = migrated.settings
                    if (migrated.changed) {
                        // Startup migration must be durable before dependent components read it.
                        saveNow(appContext, migrated.settings)
                    }
                    return
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        val initialSettings = LauncherSettings(ramMb = recommendedDefaultRam(appContext))
        _settings.value = initialSettings
        saveNow(appContext, initialSettings)
    }

    fun updateSettings(context: Context, newSettings: LauncherSettings) {
        _settings.value = newSettings
        saveAsync(context.applicationContext, newSettings)
    }

    fun resetToDefaults(context: Context) {
        val appContext = context.applicationContext
        val defaultSettings = LauncherSettings(ramMb = recommendedDefaultRam(appContext))
        _settings.value = defaultSettings
        saveAsync(appContext, defaultSettings)
    }

    private data class MigrationResult(
        val settings: LauncherSettings,
        val changed: Boolean
    )

    private fun migrateLoadedSettings(
        context: Context,
        loaded: LauncherSettings
    ): MigrationResult {
        val prefs = context.getSharedPreferences(MIGRATION_PREFS, Context.MODE_PRIVATE)
        var finalSettings = loaded
        var changed = false

        if (!prefs.getBoolean(MIGRATION_AUTO_ANALYZE, false)) {
            prefs.edit().putBoolean(MIGRATION_AUTO_ANALYZE, true).apply()
            finalSettings = finalSettings.copy(aiAutoAnalyze = false)
            changed = true
        }

        val isDeprecatedModel =
            finalSettings.aiModel.contains("qwen3.8-27b", ignoreCase = true) ||
                finalSettings.aiModel.contains("nemotron-3-ultra-550b", ignoreCase = true)
        if (isDeprecatedModel || finalSettings.aiModel.isBlank()) {
            finalSettings = finalSettings.copy(aiModel = AICrashAnalyzer.DEFAULT_MODEL)
            changed = true
        }

        return MigrationResult(finalSettings, changed)
    }

    private fun saveAsync(context: Context, snapshot: LauncherSettings) {
        saveScope.launch {
            saveNow(context, snapshot)
        }
    }

    private fun saveNow(context: Context, snapshot: LauncherSettings) {
        try {
            val target = getSettingsFile(context)
            val temp = File(target.parentFile, "${target.name}.tmp")
            temp.writeText(gson.toJson(snapshot))
            if (!temp.renameTo(target)) {
                target.writeText(temp.readText())
                temp.delete()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun recommendedDefaultRam(context: Context): Int {
        val totalRam = getTotalDeviceMemoryMb(context)
        return when {
            totalRam >= 12000 -> 4096
            totalRam >= 8000 -> 3072
            totalRam >= 6000 -> 2560
            totalRam >= 4000 -> 2048
            else -> 1280
        }
    }

    fun getTotalDeviceMemoryMb(context: Context): Int {
        return try {
            val activityManager =
                context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 4096
            val memoryInfo = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(memoryInfo)
            (memoryInfo.totalMem / (1024 * 1024)).toInt()
        } catch (_: Throwable) {
            4096
        }
    }

    fun getAvailableDeviceMemoryMb(context: Context): Int {
        return try {
            val activityManager =
                context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 2048
            val memoryInfo = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(memoryInfo)
            (memoryInfo.availMem / (1024 * 1024)).toInt()
        } catch (_: Throwable) {
            2048
        }
    }

    fun getCpuCoreCount(): Int = Runtime.getRuntime().availableProcessors()
}
