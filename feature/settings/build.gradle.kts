plugins {
    alias(libs.plugins.tvbrowse.android.library)
    alias(libs.plugins.tvbrowse.android.compose)
    alias(libs.plugins.tvbrowse.hilt)
}

android {
    namespace = "dev.tvbrowse.browser.feature.settings"
}

dependencies {
    implementation(project(":core:engine"))
    implementation(project(":core:ui"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.compose.foundation)
    implementation(libs.tv.material)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
