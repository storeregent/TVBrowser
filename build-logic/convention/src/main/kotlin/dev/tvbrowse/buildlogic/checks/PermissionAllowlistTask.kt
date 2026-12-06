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
 * Compares one merged manifest with `config/permissions/allowlist.txt` (NFR-10).
 * With a non-empty [expectedExtras] it is the fail-first proof: it passes only if the check reports
 * exactly those extra entries for the fixture manifest.
 */
@DisableCachingByDefault(because = "Fast XML comparison; always runs")
abstract class PermissionAllowlistTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val allowlist: RegularFileProperty

    @get:Input
    abstract val variantName: Property<String>

    @get:Input
    abstract val expectedExtras: SetProperty<String>

    @TaskAction
    fun check() {
        val entries = PermissionAllowlist.entriesOf(mergedManifest.get().asFile)
        val allowed = PermissionAllowlist.parseAllowlist(allowlist.get().asFile.readText())
        val extras = PermissionAllowlist.extras(entries, allowed)
        val expected = expectedExtras.get()
        if (expected.isEmpty()) {
            if (extras.isNotEmpty()) {
                throw GradleException(
                    "Merged manifest of '${variantName.get()}' has entries that are not on the allow-list " +
                        "(NFR-10): $extras",
                )
            }
            logger.lifecycle("Permission allow-list (${variantName.get()}): ${entries.sorted()} - OK")
            return
        }
        logger.lifecycle("Fail-first proof (permission allow-list): the check reports $extras for the fixture")
        FailFirstOutcome.compare(expected, extras.toSet()).throwIfBroken("the permission allow-list")
    }
}
