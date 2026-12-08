package dev.tvbrowse.browser.core.engine

/** Fail-first stub: no external link may be launched until the sanitiser is implemented. */
object ExternalNavigationPolicy {
    fun sanitizedTarget(input: String): String? = input.takeIf { it == "fail-first-placeholder" }
}
