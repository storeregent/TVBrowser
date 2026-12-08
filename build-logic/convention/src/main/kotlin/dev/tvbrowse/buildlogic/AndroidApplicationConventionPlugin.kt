package dev.tvbrowse.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.BuildConfigField
import dev.tvbrowse.buildlogic.checks.registerApkChecks
import org.gradle.api.Plugin
import org.gradle.api.Project

/** `:app`: shared Android settings plus the per-variant checks that need the merged manifest or the APK. */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            extensions.configure(ApplicationExtension::class.java) {
                configureAndroidCommon(this)
                defaultConfig.targetSdk = intVersionOf("targetSdk")
                lint.checkDependencies = true
                buildFeatures.buildConfig = true
            }
            configureKotlin()

            val gitSha = providers.environmentVariable("TVBROWSE_GIT_SHA")
                .orElse(
                    providers.of(GitHeadShaValueSource::class.java) {
                        parameters.gitDir.set(layout.settingsDirectory.dir(".git"))
                    },
                )
            // R6: the installed build is visible in TV Settings → Apps; B-7 increments CI version codes.
            val versionName = providers.gradleProperty("tvbrowse.versionName")
                .zip(gitSha) { base, sha -> BuildVersion.versionName(base, sha) }
            val versionCode = providers.environmentVariable("GITHUB_RUN_NUMBER")
                .map { BuildVersion.versionCode(it) }
                .orElse(BuildVersion.versionCode(null))
            val components = extensions.getByType(ApplicationAndroidComponentsExtension::class.java)
            components.onVariants { variant ->
                variant.outputs.forEach { output ->
                    output.versionName.set(versionName)
                    output.versionCode.set(versionCode)
                }
                variant.buildConfigFields?.put(
                    "GIT_SHA",
                    gitSha.map { sha -> BuildConfigField("String", "\"$sha\"", "Commit this APK was built from") },
                )
            }
            registerApkChecks(components)
        }
    }
}
