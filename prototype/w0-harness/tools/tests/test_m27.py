"""M2.7 host/static controls; no fabricated emulator or physical evidence."""
import copy
import importlib.util
import json
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT=Path(__file__).resolve().parents[2]
KOTLIN=ROOT/'harness/src/main/java/dev/tvbrowse/w0harness'

class M27Test(unittest.TestCase):
    def test_timer_checker_positive_and_negative_controls(self):
        spec=importlib.util.spec_from_file_location('m27_checker',ROOT/'tools/check-m27-log.py')
        m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m)
        rows=[]
        def add(ts,event,**data): rows.append(dict(ts=ts,event=event,data=data))
        for i in range(2):
            t=i*10000
            add(t,'WEBVIEW_PROCESS',pid=1234,activityInstance=str(i))
            add(t+1,'WEBVIEW_TIMERS',action='resume',applied=False,via='activity_resumed',liveInstances=0)
            add(t+50,'WEBVIEW_TIMERS',action='resume',applied=True,via='createWebView',liveInstances=1)
            add(t+100,'LOAD_URL',url=m.TIMER)
            add(t+120,'CONSOLE',message='M27_RAF_FIRED')
            add(t+600,'CONSOLE',message='M27_TIMER_FIRED')
            if i==0:
                add(t+1000,'WEBVIEW_TIMERS',action='pause',applied=True,via='activity_stopped',liveInstances=1)
                add(t+1100,'ACTIVITY_DESTROY',isFinishing=True)
        m.check(rows,'1234','1234')
        for bad in (
            [r for r in rows if not (r['ts']>10000 and r['event']=='CONSOLE')],
            [dict(r,ts=r['ts']+6000) if r['event']=='CONSOLE' and r['data']['message']=='M27_TIMER_FIRED' else r for r in rows],
            [r for r in rows if not (r['event']=='WEBVIEW_TIMERS' and r['data']['applied'])],
            rows+[dict(ts=11000,event='NON_LOCAL_REQUEST',data={})],
            [r for r in rows if not (r['event']=='WEBVIEW_PROCESS' and r['ts']>0)],
        ):
            with self.assertRaises(AssertionError): m.check(bad,'1234','1234')
        with self.assertRaises(AssertionError): m.check(rows,'1234','9999')

    def test_owner_wiring_and_no_appstate_flags(self):
        pool=(KOTLIN/'web/WebViewPool.kt').read_text()
        self.assertNotIn('.pauseTimers()',pool)
        self.assertNotIn('.resumeTimers()',pool)
        for via in ('createWebView','ensurePrewarm','labCreateView'):
            self.assertIn('"'+via+'"',pool)
        self.assertEqual(pool.count('timers.destroyed('),3)
        self.assertIn('val webViewTimers =', (KOTLIN/'HarnessApplication.kt').read_text())
        appstate=(KOTLIN/'app/AppState.kt').read_text()
        self.assertNotIn('WebViewTimer',appstate)
        activity=(KOTLIN/'BrowserActivityBase.kt').read_text()
        self.assertIn('WEBVIEW_PROCESS',activity)
        self.assertIn('pool.onActivityPaused()',activity)
        self.assertIn('fun notResumed()', (KOTLIN/'web/WebViewTimerState.kt').read_text())
        owner=(KOTLIN/'web/WebViewTimers.kt').read_text()
        self.assertIn('state.applied(action)',owner)
        self.assertIn('"applied" to applied',owner)
        self.assertIn('resumedActivities.isNotEmpty()',owner)

    def test_media_is_small_inert_and_both_pages_log_codecs(self):
        assets=ROOT/'harness/src/main/assets'
        clip=assets/'m27/test-pattern.mp4'
        self.assertLessEqual(clip.stat().st_size,3_000_000)
        self.assertIn(b'avc1',clip.read_bytes())
        self.assertIn(b'mp4a',clip.read_bytes())
        local=(assets/'m27/video-local.html').read_text()
        self.assertLess(local.index('id="fsbtn"'),local.index('id="play"'))
        self.assertIn('controls loop preload="none"',local)
        self.assertNotIn('https://',local)
        self.assertIn('video-diagnostics.js',(assets/'m2-video.html').read_text())
        js=(assets/'m27/video-diagnostics.js').read_text()
        for text in ('M27_VIDEO','currentTime','playing','timeupdate','error','canPlayType','avc1.42E01E,mp4a.40.2','ac-3','ec-3'):
            self.assertIn(text,js)
        generation=(ROOT/'tools/generate-m27-clip.py').read_text()
        for text in ('testsrc2','sine=','drawtext','baseline','aac_low',"'-t','25'"):
            self.assertIn(text,generation)
        tests=(KOTLIN/'ui/TestsScreen.kt').read_text()
        self.assertIn('P1 fullscreen video (local clip)',tests)
        self.assertIn('P1 video (network)',tests)

    def test_gate_remote_only_advisory_isolated_and_legacy_proof_retained(self):
        gate=(ROOT/'tools/emulator-m27-checks.sh').read_text()
        helper=(ROOT/'tools/m27-remote.sh').read_text()
        self.assertIn('wait_count \'M27_TIMER_FIRED\' 2 5',gate)
        self.assertIn('for attempt in $(seq 1 60)',gate)
        self.assertEqual(gate.count('am force-stop'),1)
        self.assertEqual(gate.count('pm clear'),1)
        self.assertIn('"$PID1" = "$PID_EXIT"',gate)
        self.assertIn('"$PID1" = "$PID2"',gate)
        self.assertIn('check-m27-log.py',gate)
        self.assertIn('timeout --kill-after=5s 150s',gate)
        self.assertNotIn('input tap',gate+helper)
        self.assertNotIn('w0h.action',gate+helper)
        self.assertIn('expect_focus "$1" || return 1; key 23',helper)
        workflow=(ROOT/'../../.github/workflows/w0-harness.yml').resolve().read_text()
        self.assertIn('tools/emulator-m27-checks.sh dev.tvbrowse.w0harness acceptance-out-m27) || exit 1',workflow)
        proof=(ROOT/'tools/evidence/m27-fail-first.txt').read_text()
        self.assertIn('Exit status: 1',proof)
        self.assertIn('expected two M27_TIMER_FIRED events, got 1',proof)
        self.assertIn('32b71e63989bf41875c5d712c7f7c78148ae139f',proof)
