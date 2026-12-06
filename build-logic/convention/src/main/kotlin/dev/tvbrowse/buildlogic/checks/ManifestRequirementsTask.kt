package dev.tvbrowse.buildlogic.checks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Checks that one merged manifest carries every entry of `config/manifest/required-meta-data.txt`.
 * With a non-empty [expectedMissing] it is the fail-first proof: it passes only if the check reports exactly
 * those missing entries for the fixture manifest.
 */
@DisableCachingByDefault(because = "Fast XML comparison; always runs")
abstract class ManifestRequirementsTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val requirements: RegularFileProperty

    @get:Input
    abstract val variantName: Property<String>

    @get:Input
    abstract val expectedMissing: SetProperty<String>

    @TaskAction
    fun check() {
        val metaData = ManifestRequirements.applicationMetaData(mergedManifest.get().asFile)
        val required = ManifestRequirements.parseRequired(requirements.get().asFile.readText())
        val missing = ManifestRequirements.missing(metaData, required)
        val expected = expectedMissing.get()
        if (expected.isEmpty()) {
            if (missing.isNotEmpty()) {
                throw GradleException(
                    "Merged manifest of '${variantName.get()}' lacks required meta-data (FD-6, §5.1): $missing",
                )
            }
            logger.lifecycle("Manifest requirements (${variantName.get()}): ${required.sorted()} - OK")
            return
        }
        logger.lifecycle("Fail-first proof (manifest requirements): the check reports $missing for the fixture")
        FailFirstOutcome.compare(expected, missing.toSet()).throwIfBroken("the manifest requirements check")
    }
}
