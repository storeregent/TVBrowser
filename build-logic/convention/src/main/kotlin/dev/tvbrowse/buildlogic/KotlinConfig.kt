package dev.tvbrowse.buildlogic

import org.gradle.api.Project
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

/**
 * Kotlin settings for every module (P-1, ES-1.4): `allWarningsAsErrors` and one JVM target.
 * Works for AGP built-in Kotlin and for the Kotlin JVM plugin, because both create KotlinJvmCompile tasks.
 */
internal fun Project.configureKotlin() {
    val warningsAsErrors = providers.gradleProperty("tvbrowse.warningsAsErrors")
        .map { it.toBoolean() }
        .orElse(true)
    val target = JvmTarget.fromTarget(versionOf("jvmTarget"))
    tasks.withType(KotlinJvmCompile::class.java).configureEach {
        compilerOptions {
            allWarningsAsErrors.set(warningsAsErrors)
            jvmTarget.set(target)
        }
    }
}
