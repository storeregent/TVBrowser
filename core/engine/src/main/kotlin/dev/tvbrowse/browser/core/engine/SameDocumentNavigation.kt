package dev.tvbrowse.browser.core.engine

/** A fragment-only change is same-document; host/scheme case and an empty root use the Back guard normalisation. */
fun isSameDocumentNavigation(current: String?, target: String): Boolean {
    if (current == null || ('#' !in current && '#' !in target)) return false
    val normalized = normalizeWebUrl(current) ?: return false
    return normalized == normalizeWebUrl(target)
}
