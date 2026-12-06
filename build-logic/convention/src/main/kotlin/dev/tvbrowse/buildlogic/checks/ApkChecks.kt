package dev.tvbrowse.buildlogic.checks

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import dev.tvbrowse.buildlogic.capitalized
import dev.tvbrowse.buildlogic.repoFile
import org.gradle.api.Project

/** The debug marker the fail-first proof must find in a `debug` APK. */
internal val DEBUG_MARKER_PREFIXES = listOf("Ldev/tvbrowse/browser/debug/")

private const val RELEASE_LIKE = "releaseLike"
private const val PROOF_VARIANT = "gmsDebug"

/**
 * Per-variant checks on the outputs AGP already produces (no extra build of any variant):
 * - NFR-10 permission allow-list on the merged manifest of every variant, plus its fail-first proof;
 * - required application meta-data (FD-6 WebView metrics opt-out) on every merged manifest, plus its proof;
 * - P-10 debug-class absence on every `releaseLike` APK, plus its fail-first proof on `gmsDebug`;
 * - P-10 R8 keep rules generated from [DEBUG_ONLY_PREFIXES], checked in the merged R8 configuration (R-3).
 */
internal fun Project.registerApkChecks(components: ApplicationAndroidComponentsExtension) {
    registerPermissionChecks(components)
    registerManifestRequirementChecks(components)
    registerDebugClassChecks(components)
    registerDebugOnlyKeepRules(components)
}

private fun Project.registerPermissionChecks(components: ApplicationAndroidComponentsExtension) {
    val allowlistFile = repoFile("config/permissions/allowlist.txt")
    val allPermissionChecks = tasks.register("checkPermissionAllowlist") {
        group = "verification"
        description = "Checks the merged manifest of every variant against config/permissions/allowlist.txt."
    }
    tasks.register("permissionAllowlistFailFirstProof", PermissionAllowlistTask::class.java) {
        group = "verification"
        description = "Fail-first proof: a fixture manifest with an extra permission must be rejected."
        mergedManifest.set(repoFile("config/test-fixtures/permissions/AndroidManifest.xml"))
        allowlist.set(allowlistFile)
        variantName.set("fixture")
        expectedExtras.set(listOf("android.permission.CAMERA", "declares:dev.tvbrowse.fixture.EXTRA"))
    }
    components.onVariants { variant ->
        val variantTask = tasks.register(
            "check${variant.name.capitalized()}PermissionAllowlist",
            PermissionAllowlistTask::class.java,
        ) {
            group = "verification"
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            allowlist.set(allowlistFile)
            variantName.set(variant.name)
            expectedExtras.set(emptySet<String>())
        }
        allPermissionChecks.configure { dependsOn(variantTask) }
    }
}

private fun Project.registerManifestRequirementChecks(components: ApplicationAndroidComponentsExtension) {
    val requirementsFile = repoFile("config/manifest/required-meta-data.txt")
    val allRequirementChecks = tasks.register("checkManifestRequirements") {
        group = "verification"
        description = "Checks the merged manifest of every variant for config/manifest/required-meta-data.txt."
    }
    tasks.register("manifestRequirementsFailFirstProof", ManifestRequirementsTask::class.java) {
        group = "verification"
        description = "Fail-first proof: a fixture manifest with MetricsOptOut=false must be rejected."
        mergedManifest.set(repoFile("config/test-fixtures/manifest/AndroidManifest.xml"))
        requirements.set(requirementsFile)
        variantName.set("fixture")
        expectedMissing.set(listOf("android.webkit.WebView.MetricsOptOut=true"))
    }
    components.onVariants { variant ->
        val requirementsTask = tasks.register(
            "check${variant.name.capitalized()}ManifestRequirements",
            ManifestRequirementsTask::class.java,
        ) {
            group = "verification"
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            requirements.set(requirementsFile)
            variantName.set(variant.name)
            expectedMissing.set(emptySet<String>())
        }
        allRequirementChecks.configure { dependsOn(requirementsTask) }
    }
}

private fun Project.registerDebugClassChecks(components: ApplicationAndroidComponentsExtension) {
    components.onVariants { variant ->
        if (variant.buildType == RELEASE_LIKE) {
            tasks.register("check${variant.name.capitalized()}NoDebugClasses", DebugClassAbsenceTask::class.java) {
                group = "verification"
                apkDirectory.set(variant.artifacts.get(SingleArtifact.APK))
                descriptorPrefixes.set(DEBUG_ONLY_PREFIXES)
                expectPresent.set(false)
            }
        }
        if (variant.name == PROOF_VARIANT) {
            tasks.register("debugClassDetectorFailFirstProof", DebugClassAbsenceTask::class.java) {
                group = "verification"
                description = "Fail-first proof: the detector must find the debug marker class in the gmsDebug APK."
                apkDirectory.set(variant.artifacts.get(SingleArtifact.APK))
                descriptorPrefixes.set(DEBUG_MARKER_PREFIXES)
                expectPresent.set(true)
            }
        }
    }
}

private fun Project.registerDebugOnlyKeepRules(components: ApplicationAndroidComponentsExtension) {
    val rules = tasks.register("generateDebugOnlyKeepRules", DebugOnlyKeepRulesTask::class.java) {
        description = "Writes the R8 -keep rules for DEBUG_ONLY_PREFIXES (P-10)."
        prefixes.set(DEBUG_ONLY_PREFIXES)
        outputFile.set(layout.buildDirectory.file("generated/tvbrowse/r8/debug-only-keep.pro"))
    }
    tasks.register("debugOnlyKeepRulesFailFirstProof", DebugOnlyKeepRulesCheckTask::class.java) {
        group = "verification"
        description = "Fail-first proof: an R8 configuration without the generated rules must be rejected."
        mappingFile.set(repoFile("config/test-fixtures/r8/mapping.txt"))
        prefixes.set(DEBUG_ONLY_PREFIXES)
        variantName.set("fixture")
        expectedMissing.set(DebugOnlyKeepRules.rulesFor(DEBUG_ONLY_PREFIXES).drop(1))
    }
    components.onVariants { variant ->
        // Every variant gets the rules; only minified variants (releaseLike, release) pass them to R8.
        variant.proguardFiles.add(rules.flatMap { it.outputFile })
        if (variant.buildType == RELEASE_LIKE) {
            tasks.register(
                "check${variant.name.capitalized()}DebugOnlyKeepRules",
                DebugOnlyKeepRulesCheckTask::class.java,
            ) {
                group = "verification"
                mappingFile.set(variant.artifacts.get(SingleArtifact.OBFUSCATION_MAPPING_FILE))
                prefixes.set(DEBUG_ONLY_PREFIXES)
                variantName.set(variant.name)
                expectedMissing.set(emptyList<String>())
            }
        }
    }
}
