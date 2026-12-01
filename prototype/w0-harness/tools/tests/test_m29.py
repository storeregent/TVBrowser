"""Host controls; real JS/controller outcomes are additionally required on emulator."""
import importlib.util
import json
from pathlib import Path
import subprocess
import unittest

ROOT=Path(__file__).resolve().parents[2]
spec=importlib.util.spec_from_file_location('m29',ROOT/'tools/check-m29.py');m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m)

class M29Tests(unittest.TestCase):
    def test_outcome_rejects_delivery_only_and_wrong_movements(self):
        b=dict(paused=False,currentTime=10,readyState=1,fullscreen=True)
        for action in ('toggle','right','left','pause'):
            with self.assertRaises(AssertionError):m.outcome(b,b,action)
        m.outcome(b,dict(b,paused=True),'toggle')
        m.outcome(b,dict(b,currentTime=20),'right')
        m.outcome(b,dict(b,currentTime=0),'left')
        for change in (dict(readyState=0),dict(fullscreen=False)):
            with self.assertRaises(AssertionError):m.outcome(b,dict(b,paused=True,**change),'toggle')

    def test_real_media_script_on_mock_dom(self):
        # Execute the actual shipped JS, not a separate model of its actions.
        script=ROOT/'harness/src/main/assets/m29/fullscreen-media.js'
        program=r"""
const fs=require('fs'), assert=require('assert');
const act=eval(fs.readFileSync(process.argv[1],'utf8'));
function video(area=10){return {tagName:'VIDEO',paused:false,ended:false,currentTime:12,duration:25,readyState:4,
 pause(){this.paused=true},play(){this.paused=false;return Promise.resolve()},getBoundingClientRect(){return {width:area,height:area}}};}
let v=video(), list=[v];global.document={fullscreenElement:v,querySelectorAll(){return list}};
let run=(a,s='slot')=>JSON.parse(act(a,s));
(async()=>{
 assert.equal(run('toggle').pausedAfter,true);
 assert.equal(run('toggle').pending,true);await Promise.resolve();assert.equal(run('poll').pausedAfter,false);
 v.currentTime=24;assert.equal(run('forward').tAfter,25);
 v.currentTime=3;assert.equal(run('rewind').tAfter,0);
 v.duration=NaN;assert(run('forward').error);v.duration=25;
 document.fullscreenElement={tagName:'DIV',querySelector(){return v}};assert.equal(run('pause').found,true);
 document.fullscreenElement={tagName:'IFRAME',querySelector(){return null}};list=[];assert.equal(run('toggle').found,false);
 let small=video(2),big=video(5);list=[small,big];assert.equal(run('pause').found,true);assert(big.paused);assert(!small.paused);
 document.fullscreenElement=v;list=[v];v.paused=true;v.play=function(){return Promise.reject(new Error('denied'))};
 run('play');await Promise.resolve();let rejected=run('poll');assert(rejected.error);assert(rejected.pausedAfter);
 v.tagName='AUDIO';v.currentTime=10;assert.equal(run('rewind').tAfter,0);
 console.log('actual fullscreen-media.js selection, toggle, clamps, metadata, no-video, promise rejection PASS');
})().catch(e=>{console.error(e);process.exit(1)});
"""
        r=subprocess.run(['node','-e',program,str(script)],capture_output=True,text=True,timeout=10)
        self.assertEqual(r.returncode,0,r.stdout+r.stderr)

    def test_owner_fallback_and_no_fake_delivery(self):
        k=ROOT/'harness/src/main/java/dev/tvbrowse/w0harness'
        activity=(k/'BrowserActivityBase.kt').read_text()
        self.assertIn('enterFullscreen(owner: WebView',activity)
        self.assertIn('FullscreenMediaController(owner',activity)
        self.assertIn('fullscreenMedia?.submit(FullscreenMediaKeys.Action.TOGGLE',activity)
        self.assertIn('mainHandler.postDelayed(hideMediaFeedback, 1500)',activity)
        controller=(k/'web/FullscreenMediaController.kt').read_text()
        self.assertIn('val useFallback = found == false',controller)
        self.assertIn('if (useFallback) fallback(request.down, request.up)',controller)
        self.assertIn('owner.evaluateJavascript',controller)
        self.assertNotIn('FULLSCREEN_KEY',controller)
        gate=(ROOT/'tools/emulator-m29-checks.sh').read_text()
        for text in ('page_button play','page_button fsbtn','ok-first 23 toggle','ok-second 23 toggle','seek-right 22 right','seek-left 21 left'):
            self.assertIn(text,gate)
        self.assertNotIn('input tap',gate)
        self.assertNotIn('evaluateJavascript',gate)

    def test_workflow_outcomes_block_after_old_driver_before_last_advisory(self):
        workflow=(ROOT/'../../.github/workflows/w0-harness.yml').resolve().read_text()
        gate=workflow.index('- name: M2.9 blocking fullscreen media OUTCOMES')
        advisory=workflow.index('- name: LAST device action')
        self.assertLess(workflow.index('tools/emulator-m2-checks.sh'),gate)
        self.assertLess(gate,advisory)
        self.assertNotIn('continue-on-error',workflow[gate:advisory])
        self.assertIn('timeout-minutes: 15',workflow[gate:advisory])
        self.assertNotIn('control build',workflow)
