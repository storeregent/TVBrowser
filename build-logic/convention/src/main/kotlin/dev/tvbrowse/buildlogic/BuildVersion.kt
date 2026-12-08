package dev.tvbrowse.buildlogic

/**
 * The version name the founder sees in TV Settings → Apps: `<base>+<short SHA>`, for example
 * `0.1.0-w1.1+3e1fed3`. `versionCode` stays the same for every W1.1 build (install over the previous build).
 */
object BuildVersion {
    /** Same length as the short SHA in the APK file names and the CI artifact names. */
    const val SHORT_SHA_LENGTH = 7

    const val VERSION_CODE_OFFSET = 100_000

    /** Stub for the B-7 fail-first tests. */
    fun versionCode(runNumber: String?): Int {
        require(runNumber == null || runNumber.isNotBlank())
        return 1
    }

    fun versionName(base: String, gitSha: String): String = "$base+${gitSha.take(SHORT_SHA_LENGTH)}"
}
