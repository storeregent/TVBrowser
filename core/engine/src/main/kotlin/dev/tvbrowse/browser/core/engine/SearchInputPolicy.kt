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
        if (text.isEmpty()) return SearchInput.Refused(RefusalReason.Empty)
        // Keep the address policy's control-character and length protections on search as well.
        if (text.length > MAX_LENGTH || text.any(Char::isISOControl)) {
            return SearchInput.Refused(RefusalReason.Malformed)
        }
        if (text.any(Char::isWhitespace)) return SearchInput.Search(text)
        return when (val result = addressPolicy.evaluate(text)) {
            is UrlDecision.Allowed -> SearchInput.Address(result.url)
            is UrlDecision.Refused -> if (result.reason == RefusalReason.NeedsAddress) {
                SearchInput.Search(text)
            } else {
                SearchInput.Refused(result.reason)
            }
        }
    }

    private companion object {
        const val MAX_LENGTH = 8192
    }
}
