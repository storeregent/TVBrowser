plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.lint) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.tvbrowse.root)
}

// Everything the fast CI job runs, in one Gradle invocation (FD-13, TECH_SPEC §3.6).
// Each variant is assembled once; the checks consume the same outputs.
tasks.register("ciFast") {
    group = "verification"
    description = "Fast CI job: four APKs, unit tests, static analysis and every W1.1/W1.2 check " +
        "with its fail-first proof."
    dependsOn(
        // APKs (founder artifact) and the instrumented-test APK for the emulator job
        ":app:assembleGmsDebug",
        ":app:assembleNogmsDebug",
        ":app:assembleGmsReleaseLike",
        ":app:assembleNogmsReleaseLike",
        ":app:assembleGmsDebugAndroidTest",
        ":app:assembleNogmsDebugAndroidTest",
        // JVM unit tests, including the unit tests of the check logic in build-logic
        gradle.includedBuild("build-logic").task(":convention:test"),
        ":core:engine:test",
        ":core:data:testDebugUnitTest",
        ":core:ui:testDebugUnitTest",
        ":feature:browser:testDebugUnitTest",
        ":feature:settings:testDebugUnitTest",
        // Static analysis (P-1)
        "detekt",
        "detektFailFirstProof",
        ":app:lintGmsDebug",
        ":app:lintNogmsDebug",
        ":app:lintGmsReleaseLike",
        ":app:lintNogmsReleaseLike",
        ":core:engine:lint",
        // Source checks: §3.3 rule 1 and the P-9 list
        "sourcePolicyCheck",
        "sourcePolicyFailFirstProof",
        // NFR-10 permission allow-list on the merged manifest of all six variants
        ":app:checkPermissionAllowlist",
        ":app:permissionAllowlistFailFirstProof",
        // FD-6 WebView metrics opt-out on the merged manifest of all six variants (W1.2)
        ":app:checkManifestRequirements",
        ":app:manifestRequirementsFailFirstProof",
        // P-10: releaseLike contains no debug-only classes
        ":app:checkGmsReleaseLikeNoDebugClasses",
        ":app:checkNogmsReleaseLikeNoDebugClasses",
        ":app:debugClassDetectorFailFirstProof",
        // P-10: R8 received the keep rules generated from DEBUG_ONLY_PREFIXES (Lead review R-3)
        ":app:checkGmsReleaseLikeDebugOnlyKeepRules",
        ":app:checkNogmsReleaseLikeDebugOnlyKeepRules",
        ":app:debugOnlyKeepRulesFailFirstProof",
        // P-2 coverage gate (:core:engine) and report-only coverage (:core:ui, W1.1 exception)
        ":core:engine:coverageGate",
        ":core:engine:coverageGateFailFirstProof",
        ":core:ui:coverageReportOnly",
    )
}
