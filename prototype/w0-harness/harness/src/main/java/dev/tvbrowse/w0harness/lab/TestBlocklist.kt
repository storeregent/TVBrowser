package dev.tvbrowse.w0harness.lab

import java.net.URI

/** Exact-host, tiny fake list; deliberately not FR-17 or a production filter parser. */
class TestBlocklist(text: String) {
    val hosts: Set<String> = parse(text)
    @Volatile var enabled = false
    fun matches(url: String): Boolean = enabled && runCatching {
        val uri = URI(url)
        uri.scheme in listOf("https", "http") && uri.host?.lowercase() in hosts
    }.getOrDefault(false)

    companion object {
        fun parse(text: String): Set<String> {
            val lines = text.lineSequence().map { it.substringBefore('#').trim().lowercase() }.filter { it.isNotEmpty() }.toList()
            require(lines.size <= 20) { "At most 20 test hosts" }
            require(lines.all { it.matches(Regex("[a-z0-9]+(?:[.-][a-z0-9]+)*\\.invalid")) }) { "Only fake reserved .invalid hosts" }
            return lines.toSet()
        }
    }
}
