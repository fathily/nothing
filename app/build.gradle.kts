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

val rawServerUrl: String = System.getenv("NUX_SERVER_URL")?.takeIf { it.isNotBlank() }
    ?: localProperties.getProperty("nux.server.url")
    ?: ""
val rawServerApiKey: String = System.getenv("NUX_SERVER_API_KEY")?.takeIf { it.isNotBlank() }
    ?: localProperties.getProperty("nux.server.api.key")
    ?: ""
val rawAiApiKey: String = System.getenv("NUX_AI_API_KEY")?.takeIf { it.isNotBlank() }
    ?: localProperties.getProperty("nux.ai.api.key")
    ?: ""
val rawAiApiKey2: String = System.getenv("NUX_AI_API_KEY_2")?.takeIf { it.isNotBlank() }
    ?: localProperties.getProperty("nux.ai.api.key2")
    ?: ""
val rawAiApiKey3: String = System.getenv("NUX_AI_API_KEY_3")?.takeIf { it.isNotBlank() }
    ?: localProperties.getProperty("nux.ai.api.key3")
    ?: ""
val appVersionCode = System.getenv("APP_VERSION_CODE")?.toIntOrNull() ?: 17
val appVersionName = System.getenv("APP_VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "1.1.6"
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

        buildConfigField("String", "SERVER_BASE_URL", "\"$rawServerUrl\"")
        buildConfigField("String", "SERVER_API_KEY", "\\"$rawServerApiKey\\"")
        buildConfigField("String", "DEFAULT_AI_API_KEY", "\\"$rawAiApiKey\\"")
        buildConfigField("String", "DEFAULT_AI_API_KEY_2", "\\"$rawAiApiKey2\\"")
        buildConfigField("String", "DEFAULT_AI_API_KEY_3", "\\"$rawAiApiKey3\\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        ndk {
            abiFilters.clear()
            when (requestedAbi) {
                "arm64" -> abiFilters.add("arm64-v8a")
                "arm32" -> abiFilters.add("armeabi-v7a")
                "universal" -> abiFilters.addAll(listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64"))
                else -> throw GradleException("Unsupported APK_ABI '$requestedAbi'. Use universal, arm64, or arm32.")
            }
        }
    }

    val releaseSigningConfigured =
        !System.getenv("ANDROID_KEYSTORE_PATH").isNullOrBlank() &&
            !System.getenv("ANDROID_KEYSTORE_PASSWORD").isNullOrBlank() &&
            !System.getenv("ANDROID_KEY_ALIAS").isNullOrBlank() &&
            !System.getenv("ANDROID_KEY_PASSWORD").isNullOrBlank()

    val releaseTaskRequested = gradle.startParameter.taskNames.any {
        it.contains("Release", ignoreCase = true)
    }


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
            if (releaseSigningConfigured) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                signingConfig = signingConfigs.getByName("debug")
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

    debugImplementation(libs.androidx.ui.tooling)
}
