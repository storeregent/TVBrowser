package dev.tvbrowse.browser.feature.browser

import androidx.annotation.StringRes
import dev.tvbrowse.browser.core.engine.RefusalReason

/** The string resource of each [UserMessage] (FR-53: user-visible text comes from resources only). */
@StringRes
internal fun UserMessage.textRes(): Int = when (this) {
    is UserMessage.Refused -> when (reason) {
        RefusalReason.Empty -> R.string.message_refused_empty
        RefusalReason.NeedsAddress -> R.string.message_refused_needs_address
        RefusalReason.UnsupportedScheme -> R.string.message_refused_unsupported_scheme
        RefusalReason.Malformed -> R.string.message_refused_malformed
    }
    UserMessage.NonWebSchemeBlocked -> R.string.message_non_web_scheme_blocked
    UserMessage.NoExternalApp -> R.string.message_no_external_app
    UserMessage.LocationUnsupported -> R.string.message_location_unsupported
    UserMessage.MediaPermissionUnsupported -> R.string.message_media_permission_unsupported
    UserMessage.SslError -> R.string.message_ssl_error
    UserMessage.PreferenceStorageError -> R.string.welcome_storage_error
    UserMessage.WebViewMissing -> R.string.message_webview_missing
    UserMessage.WebViewTooOld -> R.string.message_webview_too_old
}
