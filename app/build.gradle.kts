plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Empty values (unset GitHub secrets arrive as "") fall back to the default.
    System.getenv(name)?.takeIf { it.isNotBlank() } ?: default

android {
    namespace = "com.carcoststats.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.carcoststats.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 8
        versionName = "1.4.1"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    
signingConfigs {
    create("persistentDebug") {
        storeFile = file(
            System.getenv("KEYSTORE_FILE") ?: "mycar-signing.keystore"
        )
        storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
        keyAlias = System.getenv("KEY_ALIAS") ?: "mycarcompanion"
        keyPassword = System.getenv("KEY_PASSWORD") ?: ""
    }
}

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("persistentDebug")
        }
        release {
            isMinifyEnabled = false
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

    testImplementation("junit:junit:4.13.2")
}
