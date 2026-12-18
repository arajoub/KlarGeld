import java.util.Base64

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Stable DEBUG signing: CI runners each generate a different default debug
// key, so Android refused to install a new build over the previous one
// ("App nicht installiert"). The repo carries a shared debug keystore
// (base64 text, debug-keystore.p12.b64 — DEBUG ONLY, never for release);
// decode it here and sign debug builds with it so updates install in place
// and app data survives. If the file is missing, the default debug signing
// is used and the build still works.
val debugKeystoreB64 = file("debug-keystore.p12.b64")
val debugKeystoreFile = layout.buildDirectory.file("debug-keystore.p12").get().asFile
if (debugKeystoreB64.exists()) {
    debugKeystoreFile.parentFile.mkdirs()
    val encoded = debugKeystoreB64.readLines()
        .filterNot { it.trimStart().startsWith("#") }
        .joinToString("")
    debugKeystoreFile.writeBytes(Base64.getMimeDecoder().decode(encoded))
}

android {
    namespace = "com.ahmad.finanzguru"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ahmad.finanzguru"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "2.2"
    }

    signingConfigs {
        if (debugKeystoreFile.exists()) {
            getByName("debug") {
                storeFile = debugKeystoreFile
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
                storeType = "PKCS12"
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
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    // Real backdrop blur / glass for the floating bottom navigation.
    implementation(libs.haze)
    implementation(libs.haze.materials)
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
