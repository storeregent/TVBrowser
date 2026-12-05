package fixture

class WebViewProcessOwner(private val view: android.webkit.WebView) {
    fun pause() = view.pauseTimers()

    fun resume() = view.resumeTimers()
}
