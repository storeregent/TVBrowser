package dev.tvbrowse.browser.feature.browser

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.tv.material3.Text
import dev.tvbrowse.browser.core.engine.CertificateFailure
import dev.tvbrowse.browser.core.engine.NetworkFailure
import dev.tvbrowse.browser.core.ui.TvAction
import dev.tvbrowse.browser.core.ui.TvSafeArea
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvType

@Composable
internal fun ErrorPanel(error: PageError, onIntent: (BrowserIntent) -> Unit) {
    val focus = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(TvColors.BgBase).testTag(BrowserTestTags.ERROR_PANEL)) {
        TvSafeArea {
            Column(
                Modifier.align(Alignment.Center).widthIn(max = TvLayout.ColumnMaxWidth)
                    .background(TvColors.Surface, RoundedCornerShape(TvLayout.RadiusDialog))
                    .padding(TvLayout.Space6),
            ) {
                val copy = errorCopy(error)
                Text(
                    copy.first,
                    style = TvType.Title,
                    color = TvColors.TextPrimary,
                    modifier = Modifier.testTag(BrowserTestTags.ERROR_TITLE),
                )
                Spacer(Modifier.height(TvLayout.Space4))
                Text(
                    copy.second,
                    style = TvType.Caption,
                    color = TvColors.TextSecondary,
                    modifier = Modifier.testTag(BrowserTestTags.ERROR_DETAIL),
                )
                Spacer(Modifier.height(TvLayout.Space6))
                ErrorActions(error, onIntent, focus)
            }
        }
    }
    LaunchedEffect(error) { focus.requestFocus() }
}

@Composable
private fun ErrorActions(error: PageError, onIntent: (BrowserIntent) -> Unit, focus: FocusRequester) {
    val ssl = error is PageError.Ssl
    Row {
        TvAction(
            onClick = { onIntent(if (ssl) BrowserIntent.Back else BrowserIntent.RetryError) },
            modifier = Modifier.focusRequester(focus).testTag(BrowserTestTags.ERROR_PRIMARY),
        ) {
            Text(
                stringResource(if (ssl) R.string.error_back else R.string.error_retry),
                style = TvType.Body,
                color = TvColors.TextPrimary,
            )
        }
        TvAction(
            onClick = { onIntent(if (ssl) BrowserIntent.ShowErrorDetails else BrowserIntent.GoHome) },
            modifier = Modifier.testTag(BrowserTestTags.ERROR_SECONDARY),
        ) {
            Text(
                stringResource(if (ssl) R.string.error_details else R.string.error_home),
                style = TvType.Body,
                color = TvColors.TextPrimary,
            )
        }
    }
}

@Composable
private fun errorCopy(error: PageError): Pair<String, String> = when (error) {
    is PageError.Network -> when (error.failure) {
        NetworkFailure.NoConnection -> stringResource(R.string.error_no_connection_title) to
            stringResource(R.string.error_no_connection_detail)
        NetworkFailure.Dns -> stringResource(R.string.error_dns_title) to
            stringResource(R.string.error_dns_detail, error.url.toUri().host.orEmpty())
        NetworkFailure.Timeout -> stringResource(R.string.error_timeout_title) to
            stringResource(R.string.error_timeout_detail)
        NetworkFailure.Connection -> stringResource(R.string.error_connection_title) to
            stringResource(R.string.error_connection_detail)
    }
    is PageError.Ssl -> {
        val detail = if (error.detailsVisible) {
            stringResource(R.string.error_ssl_details, error.host, stringResource(error.errorType.textRes()))
        } else {
            stringResource(R.string.error_ssl_detail, error.host)
        }
        stringResource(R.string.error_ssl_title) to detail
    }
}

@StringRes
private fun CertificateFailure.textRes(): Int = when (this) {
    CertificateFailure.NotYetValid -> R.string.certificate_not_yet_valid
    CertificateFailure.Expired -> R.string.certificate_expired
    CertificateFailure.IdMismatch -> R.string.certificate_id_mismatch
    CertificateFailure.Untrusted -> R.string.certificate_untrusted
    CertificateFailure.DateInvalid -> R.string.certificate_date_invalid
    CertificateFailure.Invalid -> R.string.certificate_invalid
    CertificateFailure.Other -> R.string.certificate_other
}
