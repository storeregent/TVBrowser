package dev.tvbrowse.buildlogic

import dev.tvbrowse.buildlogic.checks.DetektCliTask
import dev.tvbrowse.buildlogic.checks.SourcePolicyTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.attributes.Bundling
import org.gradle.api.attributes.Category
import org.gradle.api.attributes.LibraryElements
import org.gradle.api.attributes.Usage
import org.gradle.api.attributes.java.TargetJvmEnvironment

/** Root project: repository-wide checks (detekt and the source policy), each with its fail-first proof. */
class RootConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            check(this == rootProject) { "tvbrowse.root must be applied to the root project only" }
            registerDetekt()
            registerSourcePolicy()
        }
    }

    private fun Project.registerDetekt() {
        val detektTool = configurations.dependencyScope("detektTool")
        val toolClasspath = configurations.resolvable("detektToolClasspath") {
            extendsFrom(detektTool.get())
            attributes {
                attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, Usage.JAVA_RUNTIME))
                attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category::class.java, Category.LIBRARY))
                attribute(
                    LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE,
                    objects.named(LibraryElements::class.java, LibraryElements.JAR),
                )
                attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling::class.java, Bundling.EXTERNAL))
                attribute(
                    TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                    objects.named(TargetJvmEnvironment::class.java, TargetJvmEnvironment.STANDARD_JVM),
                )
            }
        }
        dependencies.add(detektTool.name, library("detekt-cli"))
        dependencies.add(detektTool.name, library("detekt-formatting"))

        val kotlinDirs = subprojects
            .filterNot { it.name.startsWith("probe-") }
            .map { it.projectDir } + layout.projectDirectory.dir("build-logic").asFile
        val configYml = layout.projectDirectory.file("config/detekt/detekt.yml")

        tasks.register("detekt", DetektCliTask::class.java) {
            group = "verification"
            description = "detekt + ktlint (formatting) on all Kotlin sources, with config/detekt/detekt.yml."
            detektClasspath.from(toolClasspath)
            sources.from(
                kotlinDirs.map { dir ->
                    fileTree(dir) {
                        include("**/src/**/*.kt", "**/*.gradle.kts")
                        exclude("**/build/**", "**/.gradle/**")
                    }
                },
                fileTree(layout.projectDirectory) { include("*.gradle.kts") },
            )
            configFile.set(configYml)
            basePath.set(layout.projectDirectory)
            expectedRuleIds.set(emptySet<String>())
            reportFile.set(layout.buildDirectory.file("reports/detekt/detekt.txt"))
        }
        tasks.register("detektFailFirstProof", DetektCliTask::class.java) {
            group = "verification"
            description = "Fail-first proof: detekt must report the violations planted in config/test-fixtures/detekt."
            detektClasspath.from(toolClasspath)
            sources.from(fileTree("config/test-fixtures/detekt") { include("**/*.kt") })
            configFile.set(configYml)
            basePath.set(layout.projectDirectory)
            expectedRuleIds.set(DETEKT_PROOF_RULES)
            reportFile.set(layout.buildDirectory.file("reports/detekt/fail-first.txt"))
        }
    }

    private fun Project.registerSourcePolicy() {
        tasks.register("sourcePolicyCheck", SourcePolicyTask::class.java) {
            group = "verification"
            description = "TECH_SPEC §3.3 rules 1-2 and the P-9 list over all module sources and build scripts."
            scanRoot.set(layout.projectDirectory)
            sources.from(
                fileTree(layout.projectDirectory) {
                    include("*.gradle.kts", "build-logic/**/*.gradle.kts")
                    include(
                        SCANNED_MODULE_DIRS.flatMap { dir ->
                            listOf("$dir/**/*.kt", "$dir/**/*.java", "$dir/**/*.gradle.kts")
                        },
                    )
                    exclude("**/build/**", "**/.gradle/**")
                },
            )
        }
        val fixtures = layout.projectDirectory.dir("config/test-fixtures/source-policy")
        tasks.register("sourcePolicyFailFirstProof", SourcePolicyTask::class.java) {
            group = "verification"
            description = "Fail-first proof: the source policy must report exactly the planted fixture violations."
            scanRoot.set(fixtures)
            sources.from(fileTree(fixtures) { include("**/*.kt", "**/*.java", "**/*.gradle.kts") })
            expectedViolations.set(fixtures.file("expected-violations.txt"))
        }
    }

    private companion object {
        val SCANNED_MODULE_DIRS = listOf("app", "core", "engine", "feature")

        /** Core rules and ktlint `formatting` rules; a missing formatting id means the plugin did not load. */
        val DETEKT_PROOF_RULES = setOf(
            "MagicNumber",
            "WildcardImport",
            "EmptyFunctionBlock",
            "NoWildcardImports",
            "NoSemicolons",
        )
    }
}
