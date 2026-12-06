package fixture

import androidx.webkit.WebViewFeature

class AllowedWebkit {
    fun supported() = WebViewFeature.isFeatureSupported(WebViewFeature.VISUAL_STATE_CALLBACK)
}
