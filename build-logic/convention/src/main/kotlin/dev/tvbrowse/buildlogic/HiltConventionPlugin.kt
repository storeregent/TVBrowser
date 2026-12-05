package dev.tvbrowse.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project

/** Hilt with KSP for an Android module. */
class HiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.withPlugin("com.android.base") {
                pluginManager.apply("com.google.devtools.ksp")
                pluginManager.apply("com.google.dagger.hilt.android")
                dependencies.add("implementation", library("hilt-android"))
                dependencies.add("ksp", library("hilt-compiler"))
            }
        }
    }
}
