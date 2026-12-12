plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.artha.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.artha.app"
        minSdk = 26
        targetSdk = 34
        // versionName comes from the VERSION file (semantic versioning). versionCode must only ever go up,
        // so CI passes its run number.
        val code = (project.findProperty("verCode") as String?)?.toIntOrNull() ?: 1
        versionCode = code
        versionName = file("../VERSION").readText().trim()
    }

    // Release signing key. It is NOT stored in the repository: CI decodes it from a secret and
    // points ARTHA_KEYSTORE at it. Without it (for example a fork), Gradle falls back to the
    // standard debug key, which is fine for trying the app but cannot update installs that were
    // signed with the real key.
    val keystorePath: String? = System.getenv("ARTHA_KEYSTORE")
    val keystorePassword: String? = System.getenv("ARTHA_KEYSTORE_PASSWORD")
    if (keystorePath != null && keystorePassword != null && file(keystorePath).exists()) {
        signingConfigs {
            create("artha") {
                storeFile = file(keystorePath)
                storePassword = keystorePassword
                keyAlias = "artha"
                keyPassword = keystorePassword
            }
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("artha") ?: signingConfigs.getByName("debug")
            isMinifyEnabled = false
        }
    }
    lint { checkReleaseBuilds = false }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    testImplementation("junit:junit:4.13.2")
}
