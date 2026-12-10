plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Empty values (unset GitHub secrets arrive as "") count as missing.
fun envOrNull(name: String): String? = System.getenv(name)?.takeIf { it.isNotBlank() }

// Signing credentials come only from the environment (never from source control).
val signingStoreFile = file(envOrNull("KEYSTORE_FILE") ?: "mycar-signing.keystore")
val signingStorePassword = envOrNull("KEYSTORE_PASSWORD")
val signingKeyAlias = envOrNull("KEY_ALIAS") ?: "mycarcompanion"
val signingKeyPassword = envOrNull("KEY_PASSWORD")
val hasSigningCredentials =
    signingStoreFile.exists() && signingStorePassword != null && signingKeyPassword != null

android {
    namespace = "com.carcoststats.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.carcoststats.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 20
        versionName = "1.9.5"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("persistentDebug") {
            if (hasSigningCredentials) {
                storeFile = signingStoreFile
                storePassword = signingStorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // Without credentials a local debug build falls back to Android's default debug key.
            if (hasSigningCredentials) signingConfig = signingConfigs.getByName("persistentDebug")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // Release is always bound to the persistent key; the check below fails the build
            // clearly if the credentials are missing (no silent unsigned or re-keyed release).
            signingConfig = signingConfigs.getByName("persistentDebug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.2")

    // Type-safe navigation (migration step 1: routes only; NavHost arrives in step 2)
    implementation("androidx.navigation:navigation-compose:2.8.3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.car.app:app:1.4.0")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.biometric:biometric:1.1.0")
    // biometric 1.1.0 pulls an old fragment that breaks activity-result launchers (file pickers)
    implementation("androidx.fragment:fragment-ktx:1.8.5")

    debugImplementation("androidx.compose.ui:ui-tooling")

    // On-device receipt OCR: bundled Latin text recognizer (works offline, about 4 MB per CPU architecture)
    implementation("com.google.mlkit:text-recognition:16.0.1")

    testImplementation("junit:junit:4.13.2")
    // Real org.json for JVM unit tests (the android.jar stub throws "not mocked")
    testImplementation("org.json:json:20240303")
    // Real SQLite engine for JVM tests of the schema migration (test-only)
    testImplementation("org.xerial:sqlite-jdbc:3.46.1.0")

    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

gradle.taskGraph.whenReady {
    val buildsRelease = allTasks.any { it.project == project && it.name.contains("Release") && 
        (it.name.startsWith("assemble") || it.name.startsWith("bundle") || it.name.startsWith("package")) }
    if (buildsRelease && !hasSigningCredentials) {
        throw GradleException(
            "Release build needs signing credentials: set KEYSTORE_FILE (or place " +
                "app/mycar-signing.keystore), KEYSTORE_PASSWORD, KEY_ALIAS and KEY_PASSWORD."
        )
    }
}
