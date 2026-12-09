package dev.tvbrowse.buildlogic

/**
 * The version name the founder sees in TV Settings → Apps: `<base>+<short SHA>`, for example
 * `0.1.0-w1.1+3e1fed3`. CI uses the workflow run number for an increasing installable version code (B-7).
 */
object BuildVersion {
    /** Same length as the short SHA in the APK file names and the CI artifact names. */
    const val SHORT_SHA_LENGTH = 7

    const val VERSION_CODE_OFFSET = 100_000

    /** Local builds use 1; CI is always above 1 and increases with GITHUB_RUN_NUMBER. */
    fun versionCode(runNumber: String?): Int {
        if (runNumber == null) return 1
        val run = requireNotNull(runNumber.toIntOrNull()) { "GITHUB_RUN_NUMBER must be an integer" }
        require(run in 1..MAX_RUN_NUMBER) { "GITHUB_RUN_NUMBER is outside the supported versionCode range" }
        return VERSION_CODE_OFFSET + run
    }

    private const val MAX_RUN_NUMBER = 2_100_000_000 - VERSION_CODE_OFFSET

    fun versionName(base: String, gitSha: String): String = "$base+${gitSha.take(SHORT_SHA_LENGTH)}"
}
