import com.android.build.api.variant.GeneratesApkBuilder
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp) // runs the Room annotation processor (generates the DAO code)
}

// Machine-specific values live in local.properties (never committed):
//   demo.password=<SEED_ADMIN_PASSWORD from backend/.env>   -> one-tap demo sign-in buttons (debug builds only)
//   api.baseUrl=http://192.168.1.10:3000/api/v1/            -> optional, debug server; default is the emulator address
//   release.storeFile=C:/Users/<you>/keys/culesverse-release.jks   -> optional, lets `gradlew assembleRelease`
//   release.storePassword=...  release.keyAlias=...  release.keyPassword=...   sign the APK (keystore never in Git)
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun local(key: String, default: String) = localProps.getProperty(key) ?: default

/** The deployed backend (Azure Container Apps, see backend/docs/deploy-azure.md). Release builds only talk HTTPS to it (NFR-05). */
val releaseBaseUrl = "https://culesverse-api.icystone-0cd24900.eastasia.azurecontainerapps.io/api/v1/"

android {
    namespace = "vn.hcmut.culesverse"
    // Compose BOM 2026.11 needs Android API 37.1 (Gradle downloads the platform if missing).
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "vn.hcmut.culesverse"
        minSdk = 26
        targetSdk = 37
        versionCode = 5
        versionName = "1.4"
    }

    signingConfigs {
        // Only when the keystore is configured in local.properties; otherwise the release APK is unsigned
        // (or sign it with Android Studio: Build > Generate Signed App Bundle / APK).
        localProps.getProperty("release.storeFile")?.let { path ->
            create("release") {
                storeFile = file(path)
                storePassword = local("release.storePassword", "")
                keyAlias = local("release.keyAlias", "")
                keyPassword = local("release.keyPassword", "")
            }
        }
    }

    buildTypes {
        debug {
            // Local backend over plain HTTP (allowed by src/debug/AndroidManifest.xml).
            // 10.0.2.2 is the host computer seen from the Android emulator.
            buildConfigField("String", "DEFAULT_BASE_URL", "\"${local("api.baseUrl", "http://10.0.2.2:3000/api/v1/")}\"")
            buildConfigField("String", "DEMO_PASSWORD", "\"${local("demo.password", "")}\"")
        }
        release {
            isMinifyEnabled = false
            buildConfigField("String", "DEFAULT_BASE_URL", "\"$releaseBaseUrl\"")
            // Never put a password into an APK that leaves this computer (NFR-05): no demo sign-in buttons.
            buildConfigField("String", "DEMO_PASSWORD", "\"\"")
            signingConfigs.findByName("release")?.let { signingConfig = it }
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
}

// Android 17 blocks apps that target API 37 from the local network, which is where the development
// server runs (10.0.2.2 or a LAN address). Debug builds therefore target API 36; release builds talk to
// the deployed server and keep the targetSdk above.
androidComponents {
    beforeVariants(selector().withBuildType("debug")) { debug: GeneratesApkBuilder -> debug.targetSdk = 36 }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    // Offline cache of news, fixtures and venues (NFR-02, report Table 5.1.3)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // Local unit tests (app/src/test, run with gradlew testDebugUnitTest)
    testImplementation(libs.junit)
}
