package dev.tvbrowse.buildlogic

import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.Lint
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import java.io.File

/** Shared Android settings: SDK levels (FD-5), Java level and Lint (P-1, ES-1.3). */
internal fun Project.configureAndroidCommon(android: CommonExtension) {
    android.compileSdk = intVersionOf("compileSdk")
    android.compileSdkMinor = intVersionOf("compileSdkMinor")
    android.defaultConfig.minSdk = intVersionOf("minSdk")
    val javaVersion = JavaVersion.toVersion(versionOf("jvmTarget"))
    android.compileOptions.sourceCompatibility = javaVersion
    android.compileOptions.targetCompatibility = javaVersion
    android.lint.configureTvBrowseLint(repoFile("config/lint/lint.xml").asFile)
    // The same JaCoCo version as the JVM coverage gate.
    android.testCoverage.jacocoVersion = versionOf("jacoco")
}

/**
 * Lint fails the build on every warning. Issue severities (for example HardcodedText = error)
 * live in the committed `config/lint/lint.xml`.
 */
internal fun Lint.configureTvBrowseLint(lintXml: File) {
    abortOnError = true
    warningsAsErrors = true
    checkReleaseBuilds = true
    lintConfig = lintXml
}
