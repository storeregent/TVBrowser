package dev.tvbrowse.browser.core.engine

private const val MOUSE_WHEEL_REVERSAL_MAJOR = 145

/**
 * Multiplier from physical edge direction to injected AXIS_HSCROLL for a mouse wheel.
 * Chromium M145 branched at #1568190, after #1564134 and #1565388; both already negate mouse
 * input. M146 (branch #1582197) is the first milestone also containing b88557bc4d9f (#1571390),
 * which restricts negation to SOURCE_MOUSE + TOOL_TYPE_MOUSE, as used by our injected events.
 * https://github.com/chromium/chromium/commit/5d4f3a66a233
 * https://github.com/chromium/chromium/commit/7b9f98604824
 * https://github.com/chromium/chromium/commit/b88557bc4d9f
 * https://github.com/chromium/chromium/commit/89fc59a9539ca44a7f92b3f4fa2e6b142452bdb5
 * https://github.com/chromium/chromium/commit/8ea191f81206ac384318cb674b56b1a0413d731c
 * Unknown versions use the pre-change sign; vendor backports cannot be inferred from a major alone.
 */
fun horizontalWheelSign(webViewMajor: Int?): Int =
    if (webViewMajor != null && webViewMajor >= MOUSE_WHEEL_REVERSAL_MAJOR) 1 else -1

/** Extract the major from the package version returned by the WebView version path. */
fun webViewMajor(versionName: String?): Int? = versionName?.substringBefore('.')?.trim()?.toIntOrNull()
