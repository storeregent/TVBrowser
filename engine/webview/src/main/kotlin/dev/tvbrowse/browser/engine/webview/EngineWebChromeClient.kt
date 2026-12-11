package dev.tvbrowse.browser.engine.webview

import android.view.View
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import dev.tvbrowse.browser.core.engine.EngineEvent

/** Hosts fullscreen views and denies FR-48 permissions without retaining decisions or requesting OS access. */
internal class EngineWebChromeClient(
    private val bus: EngineEventBus,
    private val host: WebViewHost,
    private val isLive: () -> Boolean,
) : WebChromeClient() {
    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view != null && callback != null && isLive()) {
            host.showFullscreen(view, callback)
        } else {
            callback?.onCustomViewHidden()
        }
    }

    override fun onHideCustomView() {
        if (isLive()) host.hideFullscreen()
    }

    override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
        callback?.invoke(origin, false, false)
        if (callback != null && isLive()) bus.emit(EngineEvent.LocationUnsupported(origin))
    }

    override fun onPermissionRequest(request: PermissionRequest?) {
        request?.deny()
        if (request != null && isLive()) bus.emit(EngineEvent.MediaPermissionUnsupported)
    }
}
