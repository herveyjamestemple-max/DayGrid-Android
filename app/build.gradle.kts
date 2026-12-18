import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("kotlin-android")
    id("kotlin-kapt")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Release signing (optional until a keystore exists):
// - Create ../keystore.properties (GITIGNORED, never commit) with:
//     storeFile=/absolute/path/to/upload-key.jks
//     storePassword=...
//     keyAlias=...
//     keyPassword=...
// - Or set env vars DAYGRID_KEYSTORE_PATH / DAYGRID_KEYSTORE_PASSWORD /
//   DAYGRID_KEY_ALIAS / DAYGRID_KEY_PASSWORD.
// - If neither is present, release builds stay UNSIGNED (current RC state).
// Passwords are never hardcoded in this file. See PLAY-STORE.md runbook.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}
fun signingValue(property: String, envVar: String): String? =
    keystoreProperties.getProperty(property) ?: System.getenv(envVar)
val releaseStoreFile = signingValue("storeFile", "DAYGRID_KEYSTORE_PATH")
val hasReleaseSigning = !releaseStoreFile.isNullOrBlank()

// Optional shared-secret token for the backend proxy (abuse friction only,
// never a provider key). Validated BEFORE BuildConfig generation so a stray
// shell command can never be baked into an APK/AAB. The value is never printed.
val aiBackendToken: String = System.getenv("DAYGRID_AI_BACKEND_TOKEN")?.trim().orEmpty()
if (aiBackendToken.isNotEmpty()) {
    require(aiBackendToken.matches(Regex("[A-Za-z0-9._~+/=-]+"))) {
        "DAYGRID_AI_BACKEND_TOKEN is malformed (contains whitespace or shell characters). " +
            "Set it to the token value only."
    }
}

android {
    namespace = "com.daygrid.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.daygrid.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "2.0.0"
        // AI proxy configuration (2.0): the app talks ONLY to the secure DayGrid
        // backend proxy and carries zero provider credentials.
        // - debug:  local emulator host by default (http://10.0.2.2:8787)
        // - release: NO localhost fallback. A production HTTPS URL must be
        //   supplied via DAYGRID_AI_PROXY_URL; otherwise the assistant honestly
        //   reports "not configured". See backend/DEPLOYMENT.md.
        buildConfigField(
            "String", "AI_MODEL",
            "\"${System.getenv("DAYGRID_AI_MODEL") ?: "gemini-3.8-flash"}\""
        )
        // Optional abuse-friction shared secret for the backend proxy. This is
        // NOT the Gemini key and is inherently extractable from a client; it
        // must never hold provider credentials. Validated above.
        buildConfigField("String", "AI_BACKEND_TOKEN", "\"$aiBackendToken\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = signingValue("storePassword", "DAYGRID_KEYSTORE_PASSWORD") ?: ""
                keyAlias = signingValue("keyAlias", "DAYGRID_KEY_ALIAS") ?: ""
                keyPassword = signingValue("keyPassword", "DAYGRID_KEY_PASSWORD") ?: ""
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Production backend only. No localhost fallback in release builds.
            buildConfigField(
                "String", "AI_BASE_URL",
                "\"${System.getenv("DAYGRID_AI_PROXY_URL") ?: ""}\""
            )
        }
        debug {
            isDebuggable = true
            isMinifyEnabled = false
            // Local development backend (emulator -> host loopback).
            buildConfigField(
                "String", "AI_BASE_URL",
                "\"${System.getenv("DAYGRID_AI_PROXY_URL") ?: "http://10.0.2.2:8787"}\""
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-opt-in=kotlin.RequiresOptIn",
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.animation.ExperimentalAnimationApi"
        )
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.11"
    }

    buildFeatures {
        compose = true
        viewBinding = false
        dataBinding = false
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1,LICENSE,LICENSE.txt,NOTICE,NOTICE.txt}"
        }
    }
}

// Room schema export: versioned schema JSON committed under app/schemas/ is
// the baseline for hand-written migrations and MigrationTestHelper tests.
kapt {
    arguments {
        arg("room.schemaLocation", "$projectDir/schemas")
    }
}

dependencies {
    // Core Android
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.2")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.appcompat:appcompat:1.7.0")

    // Material 3
    implementation("androidx.compose.material3:material3:1.2.1")
    implementation("androidx.compose.material3:material3-window-size-class:1.2.1")

    // Compose BOM
    implementation(platform("androidx.compose:compose-bom:2024.04.01"))

    // Compose UI
    implementation("androidx.compose.ui:ui:1.6.4")
    implementation("androidx.compose.ui:ui-graphics:1.6.4")
    implementation("androidx.compose.ui:ui-tooling-preview:1.6.4")
    implementation("androidx.compose.ui:ui-tooling:1.6.4")
    implementation("androidx.compose.ui:ui-text:1.6.4")
    implementation("androidx.compose.ui:ui-util:1.6.4")

    // Compose Foundation
    implementation("androidx.compose.foundation:foundation:1.6.4")
    implementation("androidx.compose.foundation:foundation-layout:1.6.4")
    implementation("androidx.compose.material:material:1.6.4")
    implementation("androidx.compose.material:material-icons-extended:1.6.4")

    // Navigation
    implementation("androidx.navigation:navigation-compose:2.8.2")

    // Room Database
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")

    // DataStore for preferences
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Coroutines & Flow
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.0")

    // Reminders use AlarmManager exact alarms (no WorkManager polling).

    // Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.0")

    // Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.15.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.0")
    testImplementation("org.jetbrains.kotlin:kotlin-test:1.9.22")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit:1.9.22")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation("androidx.room:room-testing:2.6.1")
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.6.4")
    debugImplementation("androidx.compose.ui:ui-tooling:1.6.4")
    debugImplementation("androidx.compose.ui:ui-tooling-preview:1.6.4")
}