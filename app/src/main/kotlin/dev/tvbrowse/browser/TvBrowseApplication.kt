package dev.tvbrowse.browser

import android.app.Application
import android.os.StrictMode
import dagger.hilt.android.HiltAndroidApp
import dev.tvbrowse.browser.diagnostics.DiagnosticsOverlay
import java.util.Optional
import javax.inject.Inject

@HiltAndroidApp
class TvBrowseApplication : Application() {
    /** Present in debug builds only (TECH_SPEC §7.5). */
    @Inject
    lateinit var diagnostics: Optional<DiagnosticsOverlay>

    override fun onCreate() {
        if (BuildConfig.DEBUG) {
            enableStrictMode()
        }
        super.onCreate()
        diagnostics.ifPresent { it.start() }
    }

    /** P-3 / TECH_SPEC §3.3 rule 5: debug builds detect main-thread disk and network access and leaks. */
    private fun enableStrictMode() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectAll()
                .penaltyLog()
                .build(),
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectLeakedClosableObjects()
                .detectActivityLeaks()
                .detectLeakedRegistrationObjects()
                .penaltyLog()
                .build(),
        )
    }
}
