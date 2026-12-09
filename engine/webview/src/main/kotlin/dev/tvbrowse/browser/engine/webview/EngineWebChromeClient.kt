package dev.tvbrowse.browser.engine.webview

import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import dev.tvbrowse.browser.core.engine.EngineEvent

/** FR-48 staging: deny rather than grant; never retain a site's decision or request Android permissions. */
internal class EngineWebChromeClient(
    private val bus: EngineEventBus,
    private val isLive: () -> Boolean,
) : WebChromeClient() {
    override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
        callback?.invoke(origin, false, false)
        if (callback != null && isLive()) bus.emit(EngineEvent.LocationUnsupported(origin))
    }

    override fun onPermissionRequest(request: PermissionRequest?) {
        request?.deny()
        if (request != null && isLive()) bus.emit(EngineEvent.MediaPermissionUnsupported)
    }
}
