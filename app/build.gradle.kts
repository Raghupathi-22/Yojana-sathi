import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.yojanasathi.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.yojanasathi.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"

    }

    // The default is the public production backend, so a debug APK on a physical phone works out of the box.
    // For the Android emulator talking to a local backend:
    //   ./gradlew assembleDebug -PapiBaseUrl=http://10.0.2.2:8080/
    // Release builds always use HTTPS and never fall back to a local address.
    val apiBaseUrlOverride = (project.findProperty("apiBaseUrl") as String?)
        ?: System.getenv("YOJANA_ANDROID_API_URL")
    val productionApiUrl = "https://yojana-sathi-production.up.railway.app/"
    fun withTrailingSlash(url: String) = if (url.endsWith("/")) url else "$url/"
    val debugApiUrl = withTrailingSlash(apiBaseUrlOverride ?: productionApiUrl)
    val releaseApiUrl = withTrailingSlash(apiBaseUrlOverride ?: productionApiUrl)
    val connectTimeoutSeconds = (project.findProperty("connectTimeoutSeconds") as String?)?.toIntOrNull() ?: 15
    val readTimeoutSeconds = (project.findProperty("readTimeoutSeconds") as String?)?.toIntOrNull() ?: 30
    val callTimeoutSeconds = (project.findProperty("callTimeoutSeconds") as String?)?.toIntOrNull() ?: 45
    defaultConfig {
        buildConfigField("int", "CONNECT_TIMEOUT_SECONDS", connectTimeoutSeconds.toString())
        buildConfigField("int", "READ_TIMEOUT_SECONDS", readTimeoutSeconds.toString())
        buildConfigField("int", "CALL_TIMEOUT_SECONDS", callTimeoutSeconds.toString())
    }

    // Release signing is read from the environment so no keystore secrets live in the repo.
    val releaseKeystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
    val releaseKeystorePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
    val releaseKeyAlias = System.getenv("ANDROID_KEY_ALIAS")
    val releaseKeyPassword = System.getenv("ANDROID_KEY_PASSWORD")
    val hasReleaseSigning = !releaseKeystorePath.isNullOrBlank() &&
        !releaseKeystorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank()

    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"$debugApiUrl\"")
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"$releaseApiUrl\"")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Fail release builds that would ship an unreachable or insecure API address.
val releaseApiUrlForCheck = ((project.findProperty("apiBaseUrl") as String?)
    ?: System.getenv("YOJANA_ANDROID_API_URL")
    ?: "https://yojana-sathi-production.up.railway.app/")
afterEvaluate {
    tasks.matching { it.name == "preReleaseBuild" }.configureEach {
        doFirst {
            val host = runCatching { URI(releaseApiUrlForCheck).host }.getOrNull().orEmpty()
            val unreachable = host.isEmpty() || host == "localhost" || host.endsWith(".internal") ||
                host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.") || host.startsWith("172.")
            if (!releaseApiUrlForCheck.startsWith("https://") || unreachable) {
                throw GradleException(
                    "Release API URL '$releaseApiUrlForCheck' must be a public https:// address " +
                        "(not localhost, a private IP or *.railway.internal)."
                )
            }
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation("com.squareup.okhttp3:okhttp:4.12.0")
}
