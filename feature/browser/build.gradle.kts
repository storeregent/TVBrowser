plugins {
    alias(libs.plugins.tvbrowse.android.library)
    alias(libs.plugins.tvbrowse.android.compose)
    alias(libs.plugins.tvbrowse.hilt)
}

android {
    namespace = "dev.tvbrowse.browser.feature.browser"
}

dependencies {
    // Never :engine:webview (TECH_SPEC §3.3 rule 2): the engine is reached through :core:engine and :core:ui.
    implementation(project(":core:engine"))
    implementation(project(":core:ui"))
    api(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.compose.foundation)
    implementation(libs.tv.material)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
    // FakeEngine (testFixtures only; never in an APK, P-10).
    testImplementation(testFixtures(project(":core:engine")))
}
