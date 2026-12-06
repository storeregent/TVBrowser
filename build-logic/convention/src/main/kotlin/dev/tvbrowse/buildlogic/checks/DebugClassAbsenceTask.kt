package dev.tvbrowse.buildlogic.checks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

/**
 * P-10 / ES-6.9: debug-only and fixture classes must not be in a `releaseLike` APK.
 * [expectPresent] = true turns it into the fail-first proof on a `debug` APK: the detector must find the
 * debug marker class there, otherwise an absence result on `releaseLike` would prove nothing.
 */
@DisableCachingByDefault(because = "Fast scan of an existing APK; always runs")
abstract class DebugClassAbsenceTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val apkDirectory: DirectoryProperty

    @get:Input
    abstract val descriptorPrefixes: ListProperty<String>

    @get:Input
    abstract val expectPresent: Property<Boolean>

    @TaskAction
    fun check() {
        val apks = apkDirectory.get().asFile.listFiles { file -> file.extension == "apk" }.orEmpty().sorted()
        val problems = if (apks.isEmpty()) {
            listOf("No APK found in ${apkDirectory.get().asFile}")
        } else {
            apks.mapNotNull { apk -> problemIn(apk) }
        }
        if (problems.isNotEmpty()) throw GradleException(problems.joinToString("\n"))
    }

    /** The failure message for [apk], or null when it passes. */
    private fun problemIn(apk: File): String? {
        val prefixes = descriptorPrefixes.get()
        val found = DexMarkerScan.prefixesFoundIn(apk, prefixes)
        return if (expectPresent.get()) {
            if (found == prefixes.toSet()) {
                logger.lifecycle("Fail-first proof (debug classes): the detector finds $found in ${apk.name}")
                null
            } else {
                "Fail-first proof broken: ${apk.name} should contain $prefixes but the detector found $found"
            }
        } else {
            if (found.isEmpty()) {
                logger.lifecycle("Debug-class absence (${apk.name}): none of $prefixes - OK")
                null
            } else {
                "${apk.name} contains debug-only or fixture classes (P-10): $found"
            }
        }
    }
}
