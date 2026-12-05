package dev.tvbrowse.buildlogic.checks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.SkipWhenEmpty
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import javax.inject.Inject

/**
 * Runs the detekt 1.23.8 CLI (with the ktlint-based `formatting` rule set on its classpath) on source files.
 *
 * Why the CLI and not the detekt Gradle plugin: the 1.23.x plugin does not support AGP 9 built-in Kotlin or
 * the new AGP DSL (detekt issues #8320, #8981, fixed only in the 2.0 alphas). The CLI only parses sources,
 * so it works with any build setup. Same tool, same version, same rules.
 *
 * - [expectedRuleIds] empty: the real check; any finding fails the build.
 * - [expectedRuleIds] set: the fail-first proof; detekt must report at least these rule ids on the fixtures.
 */
@CacheableTask
abstract class DetektCliTask @Inject constructor(private val execOperations: ExecOperations) : DefaultTask() {
    @get:Classpath
    abstract val detektClasspath: ConfigurableFileCollection

    @get:InputFiles
    @get:SkipWhenEmpty
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val configFile: RegularFileProperty

    @get:Internal
    abstract val basePath: DirectoryProperty

    @get:Input
    abstract val expectedRuleIds: SetProperty<String>

    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    @TaskAction
    fun run() {
        val report = reportFile.get().asFile
        report.parentFile.mkdirs()
        val result = execOperations.javaexec {
            classpath(detektClasspath)
            mainClass.set("io.gitlab.arturbosch.detekt.cli.Main")
            args(
                "--input", sources.files.sorted().joinToString(",") { it.absolutePath },
                "--config", configFile.get().asFile.absolutePath,
                "--build-upon-default-config",
                "--base-path", basePath.get().asFile.absolutePath,
                "--report", "txt:${report.absolutePath}",
                "--parallel",
            )
            isIgnoreExitValue = true
        }
        val findings = if (report.isFile) report.readLines().filter { it.isNotBlank() } else emptyList()
        val expected = expectedRuleIds.get()
        if (expected.isEmpty()) {
            if (result.exitValue != 0) {
                throw GradleException(
                    "detekt failed (exit ${result.exitValue}) with ${findings.size} finding(s):\n" +
                        findings.joinToString("\n"),
                )
            }
            logger.lifecycle("detekt: ${sources.files.size} files, 0 findings")
            return
        }
        val reported = findings.map { it.substringBefore(" - ").trim() }.toSet()
        logger.lifecycle("Fail-first proof (detekt): exit ${result.exitValue}, findings on the fixtures:")
        findings.forEach { logger.lifecycle("  $it") }
        val missing = expected - reported
        if (result.exitValue != DETEKT_EXIT_ISSUES || missing.isNotEmpty()) {
            throw GradleException(
                "Fail-first proof for detekt is broken: exit ${result.exitValue} " +
                    "(expected $DETEKT_EXIT_ISSUES), rule ids not reported: $missing",
            )
        }
    }

    private companion object {
        /** detekt CLI exit code for "max issues reached". */
        const val DETEKT_EXIT_ISSUES = 2
    }
}
