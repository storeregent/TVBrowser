plugins {
    alias(libs.plugins.tvbrowse.android.library)
    alias(libs.plugins.tvbrowse.hilt)
}

android {
    namespace = "dev.tvbrowse.browser.engine.webview"
}

dependencies {
    api(project(":core:engine"))
    // The only module allowed to depend on androidx.webkit (TECH_SPEC §3.3 rule 1). First used in W1.2.
    implementation(libs.androidx.webkit)
}
