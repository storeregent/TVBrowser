package dev.tvbrowse.w0harness.util

import java.io.FilterInputStream
import java.io.InputStream

/** Never expose the bytes following a selected asset range. Closing owns the source. */
class BoundedMediaStream(source: InputStream, private var remaining: Long) : FilterInputStream(source) {
    init { require(remaining >= 0) }
    override fun read(): Int {
        if (remaining == 0L) return -1
        val value = `in`.read()
        if (value >= 0) remaining--
        return value
    }
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (offset < 0 || length < 0 || offset > buffer.size - length) throw IndexOutOfBoundsException()
        if (length == 0) return 0
        if (remaining == 0L) return -1
        val count = `in`.read(buffer, offset, minOf(length.toLong(), remaining).toInt())
        if (count > 0) remaining -= count
        return count
    }
    override fun skip(n: Long): Long {
        val count = `in`.skip(minOf(maxOf(n, 0), remaining))
        remaining -= count
        return count
    }
    override fun available(): Int = minOf(`in`.available().toLong(), remaining).toInt()
    override fun markSupported() = false
    override fun mark(readlimit: Int) { }
    override fun reset(): Unit = throw java.io.IOException("mark/reset unsupported")
}
