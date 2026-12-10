package com.israadev.nuxlauncher.core.models

/**
 * Global Configuration for NUX Launcher (Java, RAM, Controls, Graphics)
 */
data class LauncherSettings(
    // JVM & RAM Memory
    val ramMb: Int = 1536,
    val initialHeapMb: Int = 256,
    val customJvmArgs: String = "",
    val defaultJavaRuntime: String = "auto",

    // In-game Mouse & Touch Controls
    val mouseControlMode: String = "SLIDE", // "SLIDE" (Trackpad) or "CLICK" (Direct Touch)
    val cursorSensitivity: Int = 100, // 50% - 300%
    val captureSensitivity: Int = 125, // 50% - 300% (Camera look speed)
    val mouseSizeDp: Int = 24, // 16 - 48 dp
    val hideMouseInClickMode: Boolean = true,
    val physicalMouseMode: Boolean = true,

    // Graphics & Performance
    val resolutionRatio: Int = 100, // Legacy/native render scaling: 50% - 125%
    val gameResolutionMode: String = "NATIVE", // NATIVE, 1920x1080, 4:3, MCSX, CUSTOM
    val customResolutionWidth: Int = 1280,
    val customResolutionHeight: Int = 720,
    val autoOptimizeMinecraft: Boolean = true,
    val sustainedPerformanceMode: Boolean = false,
    val selectedRenderer: String = "auto", // auto, krypton, mobileglues, gl4es, zink, freedreno, virgl, panfrost
    val vulkanDriver: String = "auto", // auto, system, turnip, etc.
    val graphicsApi: String = "DEFAULT", // DEFAULT, OPENGL, VULKAN
    val zinkPreferSystemDriver: Boolean = false,
    val vsyncInZink: Boolean = false,

    // Hero Banner Animation
    val heroAnimationEnabled: Boolean = false,
    val heroAnimationVideoPath: String = "",
    val heroAnimationRotation: Int = 0,
    // Compatibility for upstream/future callers that may still use URI naming.
    val heroAnimationUri: String = "",

    // Advanced Launcher Options
    val keepLauncherAlive: Boolean = true,
    val launcherTheme: String = "SYSTEM",
    val allowTelemetry: Boolean = false,
    val autoAnalyzeCrashes: Boolean = false,
    val checkUpdatesOnStartup: Boolean = true,

    // AI Crash Analytics
    val aiAutoAnalyze: Boolean = false,
    val aiApiKey: String = "",
    val aiModel: String = "",

    // VIP Screen Recorder
    val recorderResolution: String = "720p",
    val recorderFps: Int = 60,
    val recorderBitrateMbps: Int = 8,
    val recorderAudioEnabled: Boolean = true,

    // Language / Localization
    val language: String = "id-ID"
)
