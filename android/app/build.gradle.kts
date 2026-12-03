import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp) // runs the Room annotation processor (generates the DAO code)
}

// Machine-specific values live in local.properties (never committed):
//   demo.password=<SEED_ADMIN_PASSWORD from backend/.env>   -> one-tap demo sign-in buttons
//   api.baseUrl=http://192.168.1.10:3000/api/v1/            -> optional, default is the emulator address
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun local(key: String, default: String) = localProps.getProperty(key) ?: default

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
        versionCode = 1
        versionName = "1.0"

        // 10.0.2.2 is the host computer seen from the Android emulator.
        buildConfigField("String", "DEFAULT_BASE_URL", "\"${local("api.baseUrl", "http://10.0.2.2:3000/api/v1/")}\"")
        buildConfigField("String", "DEMO_PASSWORD", "\"${local("demo.password", "")}\"")
    }

    buildTypes {
        release {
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
