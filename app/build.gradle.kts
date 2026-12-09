import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localPropertiesFile.inputStream().use { stream ->
        localProperties.load(stream)
    }
}

fun propertyOrEnv(propertyName: String, environmentName: String): String =
    System.getenv(environmentName)?.takeIf { it.isNotBlank() }
        ?: localProperties.getProperty(propertyName)
        ?: ""

fun buildConfigString(value: String): String =
    "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

val rawServerUrl = propertyOrEnv("nux.server.url", "NUX_SERVER_URL")
val rawServerApiKey = propertyOrEnv("nux.server.api.key", "NUX_SERVER_API_KEY")
val rawAnnouncementUrl = propertyOrEnv("nux.announcement.url", "NUX_ANNOUNCEMENT_URL")
val rawAiApiKey = propertyOrEnv("nux.ai.api.key", "NUX_AI_API_KEY")
val rawAiApiKey2 = propertyOrEnv("nux.ai.api.key2", "NUX_AI_API_KEY_2")
val rawAiApiKey3 = propertyOrEnv("nux.ai.api.key3", "NUX_AI_API_KEY_3")
val appVersionCode = System.getenv("APP_VERSION_CODE")?.toIntOrNull() ?: 17
val appVersionName = System.getenv("APP_VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "1.1.6-sync.1"
val requestedAbi = System.getenv("APK_ABI")?.trim()?.lowercase() ?: "universal"

android {
    namespace = "com.israadev.nuxlauncher"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.israadev.nuxlauncher"
        minSdk = 26
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName

        buildConfigField("String", "SERVER_BASE_URL", buildConfigString(rawServerUrl))
        buildConfigField("String", "SERVER_API_KEY", buildConfigString(rawServerApiKey))
        buildConfigField("String", "ANNOUNCEMENT_BASE_URL", buildConfigString(rawAnnouncementUrl))
        buildConfigField("String", "DEFAULT_AI_API_KEY", buildConfigString(rawAiApiKey))
        buildConfigField("String", "DEFAULT_AI_API_KEY_2", buildConfigString(rawAiApiKey2))
        buildConfigField("String", "DEFAULT_AI_API_KEY_3", buildConfigString(rawAiApiKey3))

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        ndk {
            abiFilters.clear()
            when (requestedAbi) {
                "arm64" -> abiFilters.add("arm64-v8a")
                "arm32" -> abiFilters.add("armeabi-v7a")
                "x86" -> abiFilters.add("x86")
                "x86_64" -> abiFilters.add("x86_64")
                "universal" -> abiFilters.addAll(
                    listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
                )
                else -> throw GradleException(
                    "Unsupported APK_ABI '$requestedAbi'. Use universal, arm64, arm32, x86, or x86_64."
                )
            }
        }
    }

    val releaseSigningConfigured =
        !System.getenv("ANDROID_KEYSTORE_PATH").isNullOrBlank() &&
            !System.getenv("ANDROID_KEYSTORE_PASSWORD").isNullOrBlank() &&
            !System.getenv("ANDROID_KEY_ALIAS").isNullOrBlank() &&
            !System.getenv("ANDROID_KEY_PASSWORD").isNullOrBlank()

    signingConfigs {
        if (releaseSigningConfigured) {
            create("release") {
                storeFile = file(System.getenv("ANDROID_KEYSTORE_PATH"))
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (releaseSigningConfigured) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.gson)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.commons.compress)
    implementation(libs.xz)
    implementation(libs.bytehook)
    implementation("androidx.webkit:webkit:1.12.1")

    testImplementation(libs.junit)
    debugImplementation(libs.androidx.ui.tooling)
    coreLibraryDesugaring(libs.desugar.jdk.libs)
}
