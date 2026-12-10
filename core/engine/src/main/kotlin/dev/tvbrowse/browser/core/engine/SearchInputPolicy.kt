package dev.tvbrowse.browser.core.engine

/** Classification only; choosing an engine or making a request is the caller's responsibility. */
sealed interface SearchInput {
    data class Address(val url: String) : SearchInput
    data class Search(val query: String) : SearchInput
    data class Refused(val reason: RefusalReason) : SearchInput
}

/** Part B classification, using the existing scheme/host validation for non-search inputs. */
class SearchInputPolicy(private val addressPolicy: UrlPolicy) {
    fun evaluate(input: String): SearchInput {
        val text = input.trim()
        return when {
            text.isEmpty() -> SearchInput.Refused(RefusalReason.Empty)
            // Keep the address policy's control-character and length protections on search as well.
            text.length > MAX_LENGTH || text.any(Char::isISOControl) -> SearchInput.Refused(RefusalReason.Malformed)
            text.any(Char::isWhitespace) -> SearchInput.Search(text)
            else -> classifyAddress(text)
        }
    }

    private fun classifyAddress(text: String): SearchInput = when (val result = addressPolicy.evaluate(text)) {
        is UrlDecision.Allowed -> SearchInput.Address(result.url)
        is UrlDecision.Refused -> if (result.reason == RefusalReason.NeedsAddress) {
            SearchInput.Search(text)
        } else {
            SearchInput.Refused(result.reason)
        }
    }

    private companion object {
        const val MAX_LENGTH = 8192
    }
}
