package dev.tvbrowse.buildlogic.checks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/** Writes the R8 `-keep` rules for [prefixes] (P-10, R-3); every minified variant adds the file to R8. */
@CacheableTask
abstract class DebugOnlyKeepRulesTask : DefaultTask() {
    @get:Input
    abstract val prefixes: ListProperty<String>

    @get:OutputFile
    abstract val outputFile: RegularFileProperty

    @TaskAction
    fun write() {
        outputFile.get().asFile.writeText(DebugOnlyKeepRules.render(prefixes.get()))
    }
}

/**
 * Proves that R8 really received the generated rules: AGP writes the merged R8 configuration to
 * `configuration.txt` next to the variant's `mapping.txt` (`build/outputs/mapping/<variant>/`). With a non-empty
 * [expectedMissing] it is the fail-first proof on a fixture directory with the same two files.
 */
@DisableCachingByDefault(because = "Fast text scan of an existing R8 output; always runs")
abstract class DebugOnlyKeepRulesCheckTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mappingFile: RegularFileProperty

    @get:Input
    abstract val prefixes: ListProperty<String>

    @get:Input
    abstract val variantName: Property<String>

    @get:Input
    abstract val expectedMissing: ListProperty<String>

    @TaskAction
    fun check() {
        val configuration = mappingFile.get().asFile.resolveSibling("configuration.txt")
        if (!configuration.isFile) {
            throw GradleException("No merged R8 configuration at $configuration (variant '${variantName.get()}')")
        }
        val missing = DebugOnlyKeepRules.missingIn(configuration.readText(), prefixes.get())
        val expected = expectedMissing.get()
        if (expected.isEmpty()) {
            if (missing.isNotEmpty()) {
                throw GradleException("R8 configuration of '${variantName.get()}' lacks the P-10 keep rules: $missing")
            }
            logger.lifecycle("R8 keep rules (${variantName.get()}): ${prefixes.get().size} debug-only packages - OK")
            return
        }
        logger.lifecycle("Fail-first proof (R8 keep rules): the check reports $missing for the fixture")
        FailFirstOutcome.compare(expected.toSet(), missing.toSet()).throwIfBroken("the R8 keep-rule check")
    }
}
