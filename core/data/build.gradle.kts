plugins {
    alias(libs.plugins.tvbrowse.android.library)
}

android {
    namespace = "dev.tvbrowse.browser.core.data"
}

dependencies {
    implementation(project(":core:engine"))
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.core)
}
