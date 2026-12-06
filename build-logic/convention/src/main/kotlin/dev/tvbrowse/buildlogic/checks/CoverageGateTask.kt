package dev.tvbrowse.buildlogic.checks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

enum class CoverageMode {
    /** Fail when a threshold is missed (`:core:engine`). */
    ENFORCE,

    /** Only print the numbers (`:core:ui` in W1.1, Lead-approved exception). */
    REPORT_ONLY,

    /** Fail-first proof: pass only if the gate rejects the fixture report. */
    EXPECT_FAILURE,
}

/** Coverage gate on JaCoCo XML reports (Gradle's built-in JaCoCo, P-2). */
@DisableCachingByDefault(because = "Reads an existing report; always runs")
abstract class CoverageGateTask : DefaultTask() {
    /** Report files, or directories that contain them. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val reports: ConfigurableFileCollection

    @get:Input
    abstract val mode: Property<CoverageMode>

    @TaskAction
    fun check() {
        val reportFiles = reports.asFileTree.files.filter { JacocoXml.isJacocoReport(it) }.sorted()
        if (reportFiles.isEmpty()) {
            if (mode.get() == CoverageMode.REPORT_ONLY) {
                logger.warn("Coverage (report only): no JaCoCo XML report found in ${reports.files}")
                return
            }
            throw GradleException("No JaCoCo XML report found in ${reports.files}")
        }
        reportFiles.forEach { evaluate(it.name, JacocoXml.countersOf(it)) }
    }

    private fun evaluate(name: String, counters: CoverageCounters) {
        val summary = "line ${CoveragePolicy.percent(counters.lineRatio)}, " +
            "branch ${CoveragePolicy.percent(counters.branchRatio)}"
        val violations = CoveragePolicy.violations(counters)
        when (mode.get()) {
            CoverageMode.ENFORCE -> {
                if (violations.isNotEmpty()) throw GradleException("Coverage gate failed ($name): $violations")
                logger.lifecycle("Coverage gate ($name): $summary - OK")
            }
            CoverageMode.REPORT_ONLY -> logger.lifecycle("Coverage, report only ($name): $summary")
            CoverageMode.EXPECT_FAILURE -> {
                if (violations.isEmpty()) {
                    throw GradleException("Fail-first proof broken: the gate accepted $name ($summary)")
                }
                logger.lifecycle("Fail-first proof (coverage gate): the gate rejects $name: $violations")
            }
        }
    }
}
