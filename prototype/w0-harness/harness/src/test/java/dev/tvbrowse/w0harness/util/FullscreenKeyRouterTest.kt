package dev.tvbrowse.w0harness.util

import org.junit.Assert.*
import org.junit.Test

class FullscreenKeyRouterTest {
    private fun event(action: Int, key: Int = 23, time: Long = 100, repeat: Int = 0, source: Int = 769, device: Int = -1, canceled: Boolean = false) =
        FullscreenKeyRouter.Event(key, action, repeat, 100, time, source, device, canceled)
    private fun run(e: FullscreenKeyRouter.Event, state: FullscreenKeyRouter.State = FullscreenKeyRouter.State(), controller: Boolean = true) =
        FullscreenKeyRouter.reduce(state,e,true,controller)
    @Test fun orphanUpIsNamed() {
        assertEquals("orphan_up",run(event(1)).drop)
        val down=run(event(0))
        assertEquals("orphan_up",run(event(1).copy(downTime=99),down.state).drop)
    }
    @Test fun canceledUpIsNamed() {
        val down=run(event(0));assertEquals("canceled",run(event(1,canceled=true),down.state).drop)
    }
    @Test fun longOkAtBoundary() {
        for (key in listOf(23,66,160)) {
            val down=run(event(0,key));val up=run(event(1,key,time=700),down.state)
            assertEquals("long_ok",up.drop);assertNull(up.submit)
        }
    }
    @Test fun shortOkAndSourcesAreEligible() {
        for (source in listOf(769,-1)) {
            val down=run(event(0,source=source));val up=run(event(1,time=699,source=source),down.state)
            assertEquals(FullscreenMediaKeys.Action.TOGGLE,up.submit);assertNull(up.drop)
        }
    }
    @Test fun repeatsConsumedAndNotSubmitted() {
        val down=run(event(0));val repeat=run(event(0,time=200,repeat=1),down.state)
        assertTrue(repeat.handled);assertNull(repeat.submit);assertFalse(repeat.record)
        assertEquals(FullscreenMediaKeys.Action.TOGGLE,run(event(1,time=300),repeat.state).submit)
    }
    @Test fun missingControllerIsNamed() {
        val down=run(event(0));assertEquals("no_controller",run(event(1,time=150),down.state,false).drop)
    }
    @Test fun sameEventsAtBothEntriesProduceOneAction() {
        var state=FullscreenKeyRouter.State();var submits=0;var records=0
        // Offer identical pre-IME and Activity events. One route record / action on UP only.
        for (e in listOf(event(0),event(1,time=200))) for (stage in listOf("pre_ime","activity")) {
            assertTrue(stage.isNotEmpty())
            val r=run(e,state);state=r.state
            if(r.submit!=null)submits++;if(r.record)records++
            assertTrue(r.handled)
        }
        assertEquals(1,submits);assertEquals(1,records)
    }
    @Test fun allMediaKeysAndNonFullscreenPassthrough() {
        for (key in listOf(23,66,160,85,126,127,21,89,22,90)) {
            val down=run(event(0,key));assertNotNull(run(event(1,key,time=200),down.state).submit)
        }
        for(key in listOf(4,19,20,82))assertFalse(run(event(0,key)).handled)
        assertFalse(FullscreenKeyRouter.reduce(FullscreenKeyRouter.State(),event(0),false,true).handled)
    }
}
