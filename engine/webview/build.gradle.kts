plugins {
    alias(libs.plugins.tvbrowse.android.library)
    alias(libs.plugins.tvbrowse.android.compose)
    alias(libs.plugins.tvbrowse.hilt)
}

android {
    namespace = "dev.tvbrowse.browser.engine.webview"
}

dependencies {
    api(project(":core:engine"))
    // EngineSurface (TECH_SPEC §3.2: :engine:webview may depend on :core:ui).
    api(project(":core:ui"))
    // The only module allowed to depend on androidx.webkit (TECH_SPEC §3.3 rule 1).
    implementation(libs.androidx.webkit)
    // Lifecycle of the host Activity: WebViewProcessOwner drives the WebView timers from it (M-9).
    implementation(libs.androidx.lifecycle.runtime.compose)
}
