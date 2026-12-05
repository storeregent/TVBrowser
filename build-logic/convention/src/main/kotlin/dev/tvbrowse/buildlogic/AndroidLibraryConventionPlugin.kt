package dev.tvbrowse.buildlogic

import com.android.build.api.dsl.LibraryExtension
import dev.tvbrowse.buildlogic.checks.CoverageGateTask
import dev.tvbrowse.buildlogic.checks.CoverageMode
import org.gradle.api.Plugin
import org.gradle.api.Project

/** Android library modules (`:core:ui`, `:engine:webview`, `:feature:browser`). */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")
            extensions.configure(LibraryExtension::class.java) {
                configureAndroidCommon(this)
                lint.targetSdk = intVersionOf("targetSdk")
                testOptions.targetSdk = intVersionOf("targetSdk")
                buildTypes.getByName("debug").enableUnitTestCoverage = true
            }
            configureKotlin()
            dependencies.add("testImplementation", library("junit4"))

            // Report-only coverage. The gate for Android modules starts in W1.3 (Lead-approved W1.1 exception).
            tasks.register("coverageReportOnly", CoverageGateTask::class.java) {
                group = "verification"
                description = "Prints the unit-test coverage of this module without failing the build."
                reports.from(tasks.named("createDebugUnitTestCoverageReport"))
                mode.set(CoverageMode.REPORT_ONLY)
            }
        }
    }
}
