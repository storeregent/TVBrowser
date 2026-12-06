plugins {
    alias(libs.plugins.android.application) apply false
}

tasks.register("fixture") {
    dependsOn(":app:assembleGmsDebug")
}

val versionCode = 1
