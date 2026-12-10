package dev.tvbrowse.browser.engine

/** Requires cleared app data and an isolated instrumentation process; the smoke runner must schedule it first. */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS)
annotation class FreshProcessFirstRun
