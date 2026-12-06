package dev.tvbrowse.buildlogic

import com.android.build.api.dsl.Lint
import dev.tvbrowse.buildlogic.checks.CoverageGateTask
import dev.tvbrowse.buildlogic.checks.CoverageMode
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension
import org.gradle.testing.jacoco.tasks.JacocoReport

/** Pure Kotlin/JVM modules (`:core:engine`): Kotlin, Lint, unit tests and the JaCoCo gate (P-2, ES-6.2). */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.jvm")
            pluginManager.apply("com.android.lint")
            pluginManager.apply("jacoco")

            val javaVersion = JavaVersion.toVersion(versionOf("jvmTarget"))
            extensions.configure(JavaPluginExtension::class.java) {
                sourceCompatibility = javaVersion
                targetCompatibility = javaVersion
            }
            configureKotlin()
            extensions.configure(Lint::class.java) {
                configureTvBrowseLint(repoFile("config/lint/lint.xml").asFile)
            }
            dependencies.add("testImplementation", library("junit4"))
            configureCoverageGate()
        }
    }

    private fun Project.configureCoverageGate() {
        extensions.configure(JacocoPluginExtension::class.java) {
            toolVersion = versionOf("jacoco")
        }
        val report = tasks.named("jacocoTestReport", JacocoReport::class.java) {
            dependsOn(tasks.named("test"))
            reports {
                xml.required.set(true)
                html.required.set(true)
            }
        }
        tasks.register("coverageGate", CoverageGateTask::class.java) {
            group = "verification"
            description = "Fails when line or branch coverage is below the P-2 thresholds."
            // The task outputs (XML report and HTML directory) carry the task dependency; the gate reads the XML.
            reports.from(report)
            mode.set(CoverageMode.ENFORCE)
        }
        tasks.register("coverageGateFailFirstProof", CoverageGateTask::class.java) {
            group = "verification"
            description = "Fail-first proof: the gate must reject a report that is below the thresholds."
            reports.from(repoFile("config/test-fixtures/coverage/jacoco-below-threshold.xml"))
            mode.set(CoverageMode.EXPECT_FAILURE)
        }
    }
}
