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
                "universal" -> {
                    abiFilters.add("arm64-v8a")
                    abiFilters.add("armeabi-v7a")
                    abiFilters.add("x86")
                    abiFilters.add("x86_64")
                }
                else -> throw GradleException("Unsupported APK_ABI=$requestedAbi")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.foundation.layout)
    implementation(libs.androidx.compose.runtime.livedata)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.animation.core)
    implementation(libs.androidx.webkit)
    implementation(libs.okhttp)
    implementation(libs.gson)
    implementation(libs.commons.io)
    implementation(libs.commons.compress)
    implementation(libs.xz)
    implementation(libs.zip4j)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.material.kolor)
    implementation(libs.androidx.documentfile)
    implementation(libs.mmkv)
    implementation(libs.haze)
    implementation(libs.lunarcalendar)
    implementation(libs.androidx.constraintlayout.compose)
    implementation(libs.livekit.android)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.process.phoenix)

    implementation(files("libs/lwjgl-freetype-natives-all.jar"))
    implementation(files("libs/lwjgl-freetype.jar"))
    implementation(files("libs/lwjgl-glfw-natives-all.jar"))
    implementation(files("libs/lwjgl-glfw.jar"))
    implementation(files("libs/lwjgl-natives-all.jar"))
    implementation(files("libs/lwjgl-openal-natives-all.jar"))
    implementation(files("libs/lwjgl-openal.jar"))
    implementation(files("libs/lwjgl-opengl-natives-all.jar"))
    implementation(files("libs/lwjgl-opengl.jar"))
    implementation(files("libs/lwjgl-stb-natives-all.jar"))
    implementation(files("libs/lwjgl-stb.jar"))
    implementation(files("libs/lwjgl-tinyfd-natives-all.jar"))
    implementation(files("libs/lwjgl-tinyfd.jar"))
    implementation(files("libs/lwjgl.jar"))

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    coreLibraryDesugaring(libs.desugar.jdk.libs)
}
