pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "TVBrowse"

include(":app")
include(":core:engine")
include(":core:data")
include(":core:ui")
include(":engine:webview")
include(":feature:browser")
include(":feature:settings")

// Fail-first probes (ES-6.1). They are NOT part of the normal build. CI includes them with
// -Ptvbrowse.failFirstProbes=true and expects every probe task to FAIL (see config/ci/fail_first_probes.sh).
if (providers.gradleProperty("tvbrowse.failFirstProbes").orNull == "true") {
    include(":probe-lint")
    project(":probe-lint").projectDir = file("config/test-fixtures/probes/lint")
    include(":probe-kotlin-warning")
    project(":probe-kotlin-warning").projectDir = file("config/test-fixtures/probes/kotlin-warning")
}
