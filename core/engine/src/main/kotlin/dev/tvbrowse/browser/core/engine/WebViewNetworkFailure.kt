package dev.tvbrowse.browser.core.engine

/**
 * Map Android WebViewClient error codes to browser panels. Unrecognised codes are generic connection errors,
 * even offline. HTTP response statuses are not WebViewClient onReceivedError codes and are not classified here.
 */
object WebViewNetworkFailure {
    // Stable WebViewClient constants: ERROR_HOST_LOOKUP, ERROR_TIMEOUT, ERROR_CONNECT and ERROR_IO.
    const val HOST_LOOKUP = -2
    const val TIMEOUT = -8
    const val CONNECT = -6
    const val IO = -7

    fun classify(code: Int, networkAvailable: Boolean): NetworkFailure = when {
        code !in known -> NetworkFailure.Connection
        !networkAvailable -> NetworkFailure.NoConnection
        code == HOST_LOOKUP -> NetworkFailure.Dns
        code == TIMEOUT -> NetworkFailure.Timeout
        else -> NetworkFailure.Connection
    }

    private val known = setOf(HOST_LOOKUP, TIMEOUT, CONNECT, IO)
}
