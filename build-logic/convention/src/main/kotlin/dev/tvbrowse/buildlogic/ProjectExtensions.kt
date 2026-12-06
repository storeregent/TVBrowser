package dev.tvbrowse.buildlogic

import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider

/** The `gradle/libs.versions.toml` catalog: the only place that holds versions (ES-7.1). */
internal val Project.libs: VersionCatalog
    get() = extensions.getByType(VersionCatalogsExtension::class.java).named("libs")

internal fun Project.versionOf(alias: String): String = libs.findVersion(alias).get().requiredVersion

internal fun Project.intVersionOf(alias: String): Int = versionOf(alias).toInt()

internal fun Project.library(alias: String): Provider<MinimalExternalModuleDependency> =
    libs.findLibrary(alias).get()

/** A file under the repository root, for example `config/lint/lint.xml`. */
internal fun Project.repoFile(path: String): RegularFile = layout.settingsDirectory.file(path)

internal fun String.capitalized(): String = replaceFirstChar { it.uppercase() }
