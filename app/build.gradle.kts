plugins {
    alias(libs.plugins.tvbrowse.android.application)
    alias(libs.plugins.tvbrowse.android.compose)
    alias(libs.plugins.tvbrowse.hilt)
}

android {
    namespace = "dev.tvbrowse.browser"

    defaultConfig {
        // Placeholder until the final name and ID decision (FD-9). Same ID for both flavors in W1.
        applicationId = "dev.tvbrowse.browser"
        versionCode = providers.gradleProperty("tvbrowse.versionCode").get().toInt()
        versionName = providers.gradleProperty("tvbrowse.versionName").get()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // FD-10: the committed, non-secret debug keystore signs debug and releaseLike, so every CI build
    // installs over the previous one without uninstall. The password is the standard Android debug password.
    signingConfigs.getByName("debug").apply {
        storeFile = file("signing/debug.keystore")
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("gms") { dimension = "distribution" }
        create("nogms") { dimension = "distribution" }
    }

    buildTypes {
        debug {
            // FR-53: pseudolocales (en-XA, ar-XB) are available in debug builds.
            isPseudoLocalesEnabled = true
        }
        create("releaseLike") {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        release {
            // Play App Signing: no signing config in the repo (FD-10).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

dependencies {
    implementation(project(":core:engine"))
    implementation(project(":core:data"))
    implementation(project(":core:ui"))
    implementation(project(":engine:webview"))
    implementation(project(":feature:browser"))
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.compose.foundation)
    implementation(libs.tv.material)

    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
