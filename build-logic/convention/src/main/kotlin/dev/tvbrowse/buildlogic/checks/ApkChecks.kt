package dev.tvbrowse.buildlogic.checks

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import dev.tvbrowse.buildlogic.capitalized
import dev.tvbrowse.buildlogic.repoFile
import org.gradle.api.Project

/** Descriptor prefixes that must never be in a `releaseLike` APK (P-10, ES-6.9). */
internal val DEBUG_ONLY_PREFIXES = listOf(
    // app/src/debug: debug-only hooks and the marker class
    "Ldev/tvbrowse/browser/debug/",
    // :core:engine testFixtures (FakeEngine)
    "Ldev/tvbrowse/browser/core/engine/testing/",
    // engine/webview/src/debug: WebView test hooks for the instrumented tests (W1.2)
    "Ldev/tvbrowse/browser/engine/webview/debug/",
)

/** The debug marker the fail-first proof must find in a `debug` APK. */
internal val DEBUG_MARKER_PREFIXES = listOf("Ldev/tvbrowse/browser/debug/")

private const val RELEASE_LIKE = "releaseLike"
private const val PROOF_VARIANT = "gmsDebug"

/**
 * Per-variant checks on the outputs AGP already produces (no extra build of any variant):
 * - NFR-10 permission allow-list on the merged manifest of every variant, plus its fail-first proof;
 * - required application meta-data (FD-6 WebView metrics opt-out) on every merged manifest, plus its proof;
 * - P-10 debug-class absence on every `releaseLike` APK, plus its fail-first proof on `gmsDebug`.
 */
internal fun Project.registerApkChecks(components: ApplicationAndroidComponentsExtension) {
    registerPermissionChecks(components)
    registerManifestRequirementChecks(components)
    registerDebugClassChecks(components)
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
