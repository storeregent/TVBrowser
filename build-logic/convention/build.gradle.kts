import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
}

group = "dev.tvbrowse.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    testImplementation(libs.junit4)
}

tasks.validatePlugins {
    enableStricterValidation.set(true)
    failOnWarning.set(true)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = libs.plugins.tvbrowse.android.application.get().pluginId
            implementationClass = "dev.tvbrowse.buildlogic.AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = libs.plugins.tvbrowse.android.library.get().pluginId
            implementationClass = "dev.tvbrowse.buildlogic.AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = libs.plugins.tvbrowse.android.compose.get().pluginId
            implementationClass = "dev.tvbrowse.buildlogic.AndroidComposeConventionPlugin"
        }
        register("jvmLibrary") {
            id = libs.plugins.tvbrowse.jvm.library.get().pluginId
            implementationClass = "dev.tvbrowse.buildlogic.JvmLibraryConventionPlugin"
        }
        register("hilt") {
            id = libs.plugins.tvbrowse.hilt.get().pluginId
            implementationClass = "dev.tvbrowse.buildlogic.HiltConventionPlugin"
        }
        register("root") {
            id = libs.plugins.tvbrowse.root.get().pluginId
            implementationClass = "dev.tvbrowse.buildlogic.RootConventionPlugin"
        }
    }
}
