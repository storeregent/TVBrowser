package dev.tvbrowse.w0harness.lab

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.webkit.ServiceWorkerClientCompat
import androidx.webkit.ServiceWorkerControllerCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewFeature
import dev.tvbrowse.w0harness.BuildConfig
import dev.tvbrowse.w0harness.log.SessionLog
import dev.tvbrowse.w0harness.util.jsonObject
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicInteger
import org.json.JSONArray
import org.json.JSONObject

/** Process-global SW APIs are touched ONLY by an explicitly started local lab.
 * No-client baseline is protected by SERVICE_WORKER_BLOCK_NETWORK_LOADS=true.
 * Main-WebView interception cannot be relied on for worker fetches. */
class ServiceWorkerProbe(private val list: TestBlocklist, private val loader: WebViewAssetLoader,
    private val openPage: (String) -> WebView?) {
    @Volatile var active = false; private set
    @Volatile private var clientEnabled = true
    @Volatile private var running = false
    private var ready = false
    private var stopping = false
    private var serial = 0
    private var view: WebView? = null
    private var controller: ServiceWorkerControllerCompat? = null
    val apiTouched get() = controller != null
    private var previousNetworkBlock: Boolean? = null
    val mainBlocked = AtomicInteger(0)
    private val workerBlocked = AtomicInteger(0)
    private val required = listOf(WebViewFeature.SERVICE_WORKER_BASIC_USAGE,
        WebViewFeature.SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST, WebViewFeature.SERVICE_WORKER_BLOCK_NETWORK_LOADS)
    private val client = object : ServiceWorkerClientCompat() {
        override fun shouldInterceptRequest(request: WebResourceRequest): WebResourceResponse {
            val url = request.url
            if (url.scheme == "https" && url.host == HOST && url.path?.startsWith("/assets/m3b/") == true) {
                return loader.shouldInterceptRequest(url) ?: response(404, "Missing local worker asset")
            }
            if (list.matches(url.toString())) {
                val count = workerBlocked.incrementAndGet()
                SessionLog.log("SW_BLOCKED", jsonObject("url" to url.toString(), "count" to count))
                return response(403, "Test blocklist")
            }
            // Fail closed even if the provider accidentally bypasses network settings.
            SessionLog.log("SW_GUARD_DENY", jsonObject("url" to url.toString()))
            return response(503, "Local probe: network forbidden")
        }
    }
    fun start() {
        if (active) { SessionLog.log("SW_PROBE_BUSY"); return }
        if (guardRetained) {
            SessionLog.log("SW_PROBE_SKIPPED", jsonObject("reason" to "abandoned_probe_restart_required")); return
        }
        val features = required.associateWith { runCatching { WebViewFeature.isFeatureSupported(it) }.getOrDefault(false) }
        SessionLog.log("SW_FEATURES", jsonObject(features.map { it.key to it.value }))
        if (features.values.any { !it }) {
            SessionLog.log("SW_PROBE_SKIPPED", jsonObject("reason" to "required_SERVICE_WORKER_feature_unsupported", "features" to features)); return
        }
        var pageRequested = false
        runCatching {
            val c = ServiceWorkerControllerCompat.getInstance()
            controller = c
            previousNetworkBlock = c.serviceWorkerWebSettings.blockNetworkLoads
            c.serviceWorkerWebSettings.blockNetworkLoads = true
            check(c.serviceWorkerWebSettings.blockNetworkLoads) { "Worker network guard not effective" }
            c.setServiceWorkerClient(client)
            pageRequested = true
            view = openPage(PAGE)
            check(view != null) { "No local WebView" }
            active = true; ready = false; stopping = false; running = false
            SessionLog.log("SW_PROBE_OPENED", jsonObject("networkLoadsBlocked" to true, "flavor" to BuildConfig.FLAVOR))
        }.onFailure {
            // Unsupported/broken provider must not crash or launch a network probe.
            SessionLog.log("SW_PROBE_SKIPPED", jsonObject("reason" to "provider_error_${it.javaClass.simpleName}", "message" to it.message))
            if (pageRequested) { active = true; abandon() }
            else runCatching {
                controller?.setServiceWorkerClient(null)
                previousNetworkBlock?.let { old -> controller?.serviceWorkerWebSettings?.blockNetworkLoads = old }
            }.onFailure { active = true; abandon() }
        }
    }
    fun pageFinished(candidate: WebView, url: String?) {
        if (active && candidate === view && url == PAGE) {
            if (stopping) unregister()
            else runCatching { candidate.evaluateJavascript("w0Start()", null) }.onFailure { abandon() }
        }
    }
    fun run(withClient: Boolean) {
        if (!active || !ready || running || stopping) { SessionLog.log("SW_PROBE_BUSY"); return }
        runCatching {
            clientEnabled = withClient
            mainBlocked.set(0); workerBlocked.set(0)
            controller!!.setServiceWorkerClient(if (withClient) client else null)
            serial++; running = true
            val urls = JSONArray(list.hosts.sorted().map { "https://$it/probe?run=$serial" })
            SessionLog.log("SW_PROBE_STARTED", jsonObject("clientEnabled" to withClient, "blocklistEnabled" to list.enabled,
                "networkLoadsBlocked" to true, "run" to serial, "attempts" to list.hosts.size))
            view?.evaluateJavascript("w0Run($serial,$urls)", null)
        }.onFailure {
            running = false
            SessionLog.log("SW_PROBE_ERROR", jsonObject("message" to it.message))
        }
    }
    fun console(source: String, message: String) {
        if (!active || source != PAGE) return
        when {
            message == "W0_SW_READY" -> { ready = true; SessionLog.log("SW_PROBE_READY") }
            message.startsWith("W0_SW_ERROR ") -> SessionLog.log("SW_PROBE_ERROR", jsonObject("message" to message))
            message.startsWith("W0_SW_RESULT ") -> runCatching {
                val result = JSONObject(message.removePrefix("W0_SW_RESULT "))
                if (result.getInt("run") != serial || !running) return
                val statuses = result.getJSONArray("statuses")
                SessionLog.log("SW_PROBE_RESULT", jsonObject("clientEnabled" to clientEnabled,
                    "blocklistEnabled" to list.enabled, "mainBlocked" to mainBlocked.get(), "workerBlocked" to workerBlocked.get(),
                    "attempts" to statuses.length(), "statuses" to (0 until statuses.length()).map { statuses.getInt(it) },
                    "networkLoadsBlocked" to true, "run" to serial, "flavor" to BuildConfig.FLAVOR))
                running = false
                if (stopping) unregister()
            }.onFailure { SessionLog.log("SW_PROBE_ERROR", jsonObject("message" to it.message)) }
            message == "W0_SW_STOPPED" -> {
                // Worker has no autonomous install/activate/fetch work; all measured
                // fetch promises settled before unregister + this acknowledgement.
                runCatching {
                    controller?.setServiceWorkerClient(null)
                    previousNetworkBlock?.let { old ->
                        controller?.serviceWorkerWebSettings?.blockNetworkLoads = old
                        check(controller?.serviceWorkerWebSettings?.blockNetworkLoads == old) { "SW setting restore ineffective" }
                    }
                    SessionLog.log("SW_PROBE_STOPPED", jsonObject("restoredNetworkBlock" to previousNetworkBlock, "clientRemoved" to true))
                    active = false; ready = false; stopping = false; view = null
                }.onFailure { abandon() }
            }
        }
    }
    private fun unregister() {
        runCatching { view?.evaluateJavascript("w0Stop()", null) }.onFailure { abandon() }
    }
    fun onViewDestroyed(destroyed: WebView) { if (view === destroyed) abandon() }
    fun stop() {
        if (!active) return
        stopping = true
        if (!running) unregister()
    }
    /** Normal navigation is refused until the explicit asynchronous cleanup ack. */
    fun deferNavigation(): Boolean {
        if (!active) return false
        stop(); SessionLog.log("SW_NAV_DEFERRED", jsonObject("reason" to "wait_for_SW_PROBE_STOPPED_then_retry")); return true
    }
    fun abandon() {
        if (!active) return
        // Destroy/config/crash cannot wait for JS. Fail closed, not a silent
        // process-wide network re-enable with a surviving worker. Restart for control.
        SessionLog.log("SW_GUARD_RETAINED", jsonObject("reason" to "abandoned_probe_restart_process_before_P2_control"))
        guardRetained = true
        runCatching { controller?.serviceWorkerWebSettings?.blockNetworkLoads = true }
        runCatching { controller?.setServiceWorkerClient(denyAll) }
        active = false; view = null; ready = false; running = false
    }
    companion object {
        @Volatile private var guardRetained = false
        // No Activity/loader retained after abrupt teardown.
        private val denyAll = object : ServiceWorkerClientCompat() {
            override fun shouldInterceptRequest(request: WebResourceRequest) = response(503, "Abandoned local probe")
        }
        const val HOST = "appassets.androidplatform.net"
        const val PAGE = "https://$HOST/assets/m3b/sw.html"
        fun response(code: Int, text: String) = WebResourceResponse("text/plain", "UTF-8", code,
            when (code) { 403 -> "Blocked"; 404 -> "Not Found"; else -> "Unavailable" },
            mapOf("Access-Control-Allow-Origin" to "*", "Cache-Control" to "no-store"), ByteArrayInputStream(text.toByteArray()))
    }
}
