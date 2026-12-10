package dev.tvbrowse.browser.core.engine

/** Applies a persisted preference to the live engine and subsequent engine instances. Main thread only. */
fun interface SafeBrowsingController {
    fun setEnabled(enabled: Boolean)
}

/** The unavailable nogms implementation can never be enabled by a stored or stale value. */
object SafeBrowsingPolicy {
    fun effective(distributionDefault: Boolean, preference: Boolean): Boolean = distributionDefault && preference
}
