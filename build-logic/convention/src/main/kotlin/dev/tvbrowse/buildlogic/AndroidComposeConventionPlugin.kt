package dev.tvbrowse.buildlogic

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Plugin
import org.gradle.api.Project

/** Compose for an Android module: the Compose compiler plugin and the Compose BOM. */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            pluginManager.withPlugin("com.android.base") {
                extensions.getByType(CommonExtension::class.java).buildFeatures.compose = true
                val bom = dependencies.platform(library("compose-bom"))
                dependencies.add("implementation", bom)
                dependencies.add("androidTestImplementation", bom)
            }
        }
    }
}
