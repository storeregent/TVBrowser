package dev.tvbrowse.browser.feature.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CursorFrameDriverTest {
    @Test
    fun postsOnlyOneFrameAndStopsAtRest() {
        val scheduler = FakeFrameScheduler()
        var frames = 0
        val driver = CursorFrameDriver(scheduler) {
            frames += 1
            frames < 2
        }
        driver.start()
        driver.start()
        assertTrue(scheduler.posts == 1)
        scheduler.deliver(100)
        assertTrue(frames == 1 && scheduler.posts == 2)
        scheduler.deliver(200)
        assertTrue(frames == 2 && scheduler.pending == null)
        assertFalse(driver.running)
    }

    @Test
    fun stoppingRemovesTheFrameAndIgnoresLateDelivery() {
        val scheduler = FakeFrameScheduler()
        var frames = 0
        val driver = CursorFrameDriver(scheduler) {
            frames += 1
            true
        }
        driver.start()
        val stale = checkNotNull(scheduler.pending)
        driver.stop()
        assertTrue(scheduler.pending == null)
        stale(100)
        assertTrue(frames == 0 && scheduler.posts == 1)
        assertFalse(driver.running)
    }

    @Test
    fun staleFrameCannotInterfereWithARestart() {
        val scheduler = FakeFrameScheduler()
        var frames = 0
        val driver = CursorFrameDriver(scheduler) {
            frames += 1
            false
        }
        driver.start()
        val stale = checkNotNull(scheduler.pending)
        driver.stop()
        driver.start()
        stale(100)
        assertTrue(frames == 0)
        scheduler.deliver(200)
        assertTrue(frames == 1 && !driver.running)
    }

    @Test
    fun restartInsideCallbackRetainsTheNewFrame() {
        val scheduler = FakeFrameScheduler()
        lateinit var driver: CursorFrameDriver
        driver = CursorFrameDriver(scheduler) {
            driver.stop()
            driver.start()
            false
        }
        driver.start()
        scheduler.deliver(100)
        assertTrue(driver.running && scheduler.pending != null && scheduler.posts == 2)
        driver.stop()
    }

    @Test
    fun stopInsideCallbackDoesNotScheduleAnotherFrame() {
        val scheduler = FakeFrameScheduler()
        lateinit var driver: CursorFrameDriver
        driver = CursorFrameDriver(scheduler) {
            driver.stop()
            true
        }
        driver.start()
        scheduler.deliver(100)
        assertTrue(scheduler.pending == null && scheduler.posts == 1)
        assertFalse(driver.running)
    }
}

private class FakeFrameScheduler : CursorFrameScheduler {
    var pending: ((Long) -> Unit)? = null
    var posts = 0

    override fun post(callback: (Long) -> Unit) {
        check(pending == null)
        pending = callback
        posts++
    }

    override fun remove(callback: (Long) -> Unit) {
        if (pending === callback) pending = null
    }

    fun deliver(nanos: Long) {
        val callback = checkNotNull(pending)
        pending = null
        callback(nanos)
    }
}
