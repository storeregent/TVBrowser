package dev.tvbrowse.w0harness.util

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream

class MediaRangeTest {
    @Test fun fullResource() {
        val s = MediaRange.parse(null, 100)
        assertEquals(200, s.status); assertEquals(100L, s.count)
        assertEquals("100", s.headers()["Content-Length"]); assertEquals("bytes", s.headers()["Accept-Ranges"])
        assertFalse(s.headers().containsKey("Content-Range"))
    }
    @Test fun closedRange() {
        val s = MediaRange.parse("bytes=10-19", 100)
        assertEquals(206, s.status); assertEquals(10L, s.start); assertEquals(19L, s.end)
        assertEquals("bytes 10-19/100", s.headers()["Content-Range"]); assertEquals("10", s.headers()["Content-Length"])
    }
    @Test fun openEnded() { val s=MediaRange.parse("bytes=90-",100); assertEquals(206,s.status); assertEquals(90L,s.start); assertEquals(99L,s.end) }
    @Test fun suffix() { val s=MediaRange.parse("bytes=-10",100); assertEquals(206,s.status); assertEquals(90L,s.start); assertEquals(99L,s.end) }
    @Test fun clampsEndAndLargeSuffix() {
        assertEquals(99L,MediaRange.parse("bytes=5-999",100).end)
        assertEquals(0L,MediaRange.parse("bytes=-999",100).start)
        assertEquals(100L,MediaRange.parse("bytes=-999",100).count)
    }
    @Test fun malformedAndOutOfRange() {
        for (header in listOf("", "bytes=-", "bytes=100-", "bytes=12-11", "bytes=-0", "items=0-1", "bytes=0-1,3-4", "bytes=a-2", "bytes=+1-2", "bytes=1 -2", "bytes=999999999999999999999999-", "bytes=-999999999999999999999999")) {
            val s=MediaRange.parse(header,100)
            assertEquals(header,416,s.status); assertEquals("bytes */100",s.headers()["Content-Range"]); assertEquals(0L,s.count)
        }
    }
    @Test fun emptyAndLongBoundary() {
        assertEquals(0L,MediaRange.parse(null,0).count); assertEquals(416,MediaRange.parse("bytes=0-",0).status)
        val s=MediaRange.parse("bytes=0-",Long.MAX_VALUE); assertEquals(Long.MAX_VALUE,s.count)
        assertEquals(416,MediaRange.parse("bytes=9223372036854775807-",Long.MAX_VALUE).status)
    }
    @Test fun boundedReadsAndClose() {
        var closed=false
        val input=object: ByteArrayInputStream(byteArrayOf(1,2,3,4,5)) { override fun close() {closed=true;super.close()} }
        val stream=BoundedMediaStream(input,3)
        assertEquals(3,stream.available()); assertEquals(1,stream.read())
        val b=ByteArray(10);assertEquals(2,stream.read(b)); assertEquals(2,b[0].toInt());assertEquals(3,b[1].toInt())
        assertEquals(-1,stream.read());assertEquals(-1,stream.read(b));assertEquals(0,stream.read(b,0,0))
        assertEquals(0L,stream.skip(10));stream.close();assertTrue(closed)
    }
    @Test fun boundedSkip() {
        val stream=BoundedMediaStream(ByteArrayInputStream(ByteArray(10)),4)
        assertEquals(0L,stream.skip(-1));assertEquals(4L,stream.skip(100));assertEquals(-1,stream.read())
    }
}
