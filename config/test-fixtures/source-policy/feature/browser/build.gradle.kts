plugins {
    id("com.example.fixture") version "1.2.3"
}

dependencies {
    implementation(project(":engine:webview"))
    implementation(libs.androidx.webkit)
    implementation("com.example:fixture-lib:4.5.6")
}
