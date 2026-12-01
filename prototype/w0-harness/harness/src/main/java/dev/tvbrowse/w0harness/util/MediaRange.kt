package dev.tvbrowse.w0harness.util

/** One RFC 9110 byte range. Multipart/invalid/unsatisfiable requests fail closed. */
object MediaRange {
    data class Selection(val status: Int, val start: Long, val end: Long, val length: Long) {
        val count: Long get() = if (status == 416 || length == 0L) 0 else end - start + 1
        fun headers(): Map<String, String> = buildMap {
            put("Accept-Ranges", "bytes")
            put("Content-Length", count.toString())
            put("Cache-Control", "no-store")
            if (status == 206) put("Content-Range", "bytes $start-$end/$length")
            if (status == 416) put("Content-Range", "bytes */$length")
        }
    }
    fun parse(header: String?, length: Long): Selection {
        require(length >= 0)
        fun invalid() = Selection(416, 0, -1, length)
        if (header == null) return Selection(200, 0, length - 1, length)
        val match = Regex("bytes=([0-9]*)-([0-9]*)", RegexOption.IGNORE_CASE).matchEntire(header.trim()) ?: return invalid()
        val (a, b) = match.destructured
        if (length == 0L || (a.isEmpty() && b.isEmpty())) return invalid()
        if (a.isEmpty()) {
            val suffix = b.toLongOrNull() ?: return invalid()
            if (suffix == 0L) return invalid()
            return Selection(206, length - minOf(suffix, length), length - 1, length)
        }
        val start = a.toLongOrNull() ?: return invalid()
        val end = if (b.isEmpty()) length - 1 else b.toLongOrNull() ?: return invalid()
        if (start >= length || end < start) return invalid()
        return Selection(206, start, minOf(end, length - 1), length)
    }
}
