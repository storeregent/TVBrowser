package dev.tvbrowse.browser.core.engine

/** A change only to a fragment stays in the existing document; a new path or query is a full navigation. */
fun isSameDocumentNavigation(current: String?, target: String): Boolean =
    current != null && ('#' in current || '#' in target) &&
        current.substringBefore('#') == target.substringBefore('#')
