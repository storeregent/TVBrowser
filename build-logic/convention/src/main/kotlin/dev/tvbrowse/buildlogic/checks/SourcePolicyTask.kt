package dev.tvbrowse.buildlogic.checks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Runs [SourcePolicy] over [sources].
 * - Without [expectedViolations]: fails on any violation (the real check).
 * - With [expectedViolations]: the fail-first proof. The `ruleId@path` hits must match the file exactly,
 *   so a rule that stops firing, or a negative-control file that starts firing, both fail the task.
 */
@DisableCachingByDefault(because = "Fast text scan; always runs")
abstract class SourcePolicyTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:Internal
    abstract val scanRoot: DirectoryProperty

    @get:Optional
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val expectedViolations: RegularFileProperty

    @TaskAction
    fun check() {
        val root = scanRoot.get().asFile
        val files = sources.files.sorted().map { file ->
            SourceFile(file.relativeTo(root).invariantSeparatorsPath, file.readText())
        }
        val violations = SourcePolicy.scan(files)
        val expectedFile = expectedViolations.orNull?.asFile
        if (expectedFile == null) {
            if (violations.isNotEmpty()) {
                throw GradleException(
                    "Source policy violations (${violations.size}):\n" + violations.joinToString("\n"),
                )
            }
            logger.lifecycle("Source policy: ${files.size} files, ${SourcePolicy.rules.size} rules, 0 violations")
            return
        }
        val expected = expectedFile.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        val outcome = FailFirstOutcome.compare(expected.toSet(), violations.map { it.key }.toSet())
        logger.lifecycle("Fail-first proof (source policy): the check reports these violations on the fixtures:")
        violations.forEach { logger.lifecycle("  $it") }
        outcome.throwIfBroken("source policy")
    }
}

/** Compares the hits a check produced on a fixture with the hits the fixture is built to trigger. */
class FailFirstOutcome(val missing: Set<String>, val unexpected: Set<String>) {
    val isProven: Boolean get() = missing.isEmpty() && unexpected.isEmpty()

    fun throwIfBroken(check: String) {
        if (!isProven) {
            throw GradleException(
                "Fail-first proof for $check is broken.\n" +
                    "Expected but not reported: $missing\nReported but not expected: $unexpected",
            )
        }
    }

    companion object {
        fun compare(expected: Set<String>, actual: Set<String>) =
            FailFirstOutcome(missing = expected - actual, unexpected = actual - expected)
    }
}
