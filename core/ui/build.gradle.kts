plugins {
    alias(libs.plugins.tvbrowse.android.library)
    alias(libs.plugins.tvbrowse.android.compose)
}

android {
    namespace = "dev.tvbrowse.browser.core.ui"
}

dependencies {
    api(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation.core)
    implementation(libs.tv.material)
}
