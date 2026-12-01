package dev.tvbrowse.w0harness.web

import android.content.res.AssetManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import dev.tvbrowse.w0harness.log.SessionLog
import dev.tvbrowse.w0harness.util.BoundedMediaStream
import dev.tvbrowse.w0harness.util.MediaRange
import dev.tvbrowse.w0harness.util.jsonObject
import java.io.ByteArrayInputStream
import java.io.IOException

/** Exact local HTTPS origin only; no socket, external fetch, or general file access. */
object LocalMediaServer {
    fun intercept(assets: AssetManager, request: WebResourceRequest): WebResourceResponse? {
        val uri = request.url
        val path = uri.path ?: return null
        if (uri.scheme != "https" || uri.host != "appassets.androidplatform.net" ||
            !path.startsWith("/assets/") || !path.endsWith(".mp4", ignoreCase = true)) return null
        val range = request.requestHeaders.entries.firstOrNull { it.key.equals("Range", ignoreCase = true) }?.value
        fun log(status: Int, start: Long, end: Long, length: Long, error: String? = null) {
            SessionLog.log("MEDIA_RANGE", jsonObject("path" to path, "range" to range, "status" to status,
                "start" to start, "end" to end, "length" to length, "error" to error))
        }
        if (path.split('/').any { it == ".." || it == "." } || path.contains('\\') || path.contains('\u0000')) {
            log(404, 0, -1, 0, "invalid_path")
            return WebResourceResponse("video/mp4", null, 404, "Not Found", emptyMap(), ByteArrayInputStream(byteArrayOf()))
        }
        try {
            // openFd proves this APK asset is uncompressed and supplies its exact byte length.
            val fd = assets.openFd(path.removePrefix("/assets/"))
            val length = fd.length
            if (length < 0) { fd.close(); throw IOException("Unknown asset length") }
            val selection = MediaRange.parse(range, length)
            if (selection.status == 416) {
                fd.close()
                log(416, selection.start, selection.end, selection.length)
                return WebResourceResponse("video/mp4", null, 416, "Range Not Satisfiable", selection.headers(), ByteArrayInputStream(byteArrayOf()))
            }
            val stream = try { fd.createInputStream() } catch (e: Exception) { fd.close(); throw e }
            try {
                var left = selection.start
                while (left > 0) {
                    val skipped = stream.skip(left)
                    if (skipped > 0) left -= skipped
                    else if (stream.read() >= 0) left-- else throw IOException("Asset ended before range")
                }
            } catch (e: Exception) { stream.close(); throw e }
            log(selection.status, selection.start, selection.end, selection.length)
            return WebResourceResponse("video/mp4", null, selection.status,
                if (selection.status == 206) "Partial Content" else "OK", selection.headers(),
                BoundedMediaStream(stream, selection.count))
        } catch (e: IOException) {
            log(404, 0, -1, 0, e.javaClass.simpleName)
            return WebResourceResponse("video/mp4", null, 404, "Not Found", emptyMap(), ByteArrayInputStream(byteArrayOf()))
        }
    }
}
