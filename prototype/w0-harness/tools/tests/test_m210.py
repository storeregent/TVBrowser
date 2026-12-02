"""Host evidence negative controls; Android reducer/labels have separate JVM tests."""
import importlib.util
from pathlib import Path
import unittest
import tempfile
import subprocess

ROOT=Path(__file__).resolve().parents[2]
K=ROOT/'harness/src/main/java/dev/tvbrowse/w0harness'
spec=importlib.util.spec_from_file_location('m210',ROOT/'tools/check-m210.py')
m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m)

class M210Tests(unittest.TestCase):
    def test_exactly_one_real_route_and_media(self):
        route=dict(keyCode=23,stage='pre_ime',drop=None,action='toggle')
        media=dict(keyCode=23,found=True,fallback=False,error=None,action='toggle')
        rows=[dict(event='FULLSCREEN_ROUTE',data=route),dict(event='FULLSCREEN_MEDIA',data=media)]
        rows += [dict(event='KEY_EVENT',data=dict(keyCode=23,action=a,stage='pre_ime')) for a in ('DOWN','UP')]
        m.press(rows,23,'pre_ime')
        for bad in (rows[:1],rows[1:],rows+rows,rows+[rows[1]],rows+[rows[0]]):
            with self.assertRaises(AssertionError):m.press(bad,23,'pre_ime')
        for field,value in (('stage','activity'),('drop','orphan_up'),('keyCode',22)):
            with self.assertRaises(AssertionError):m.press([dict(event='FULLSCREEN_ROUTE',data=dict(route,**{field:value})),rows[1]],23,'pre_ime')

    def test_both_entry_points_share_one_router_and_back_is_host_owned(self):
        activity=(K/'BrowserActivityBase.kt').read_text()
        self.assertIn('routeFullscreenKey(event, "pre_ime")',activity)
        self.assertIn('routeFullscreenKey(event, "activity")',activity)
        self.assertIn('FullscreenKeyRouter.reduce',activity)
        route=activity[activity.index('private fun routeFullscreenKey'):activity.index('override fun dispatchKeyEvent')]
        self.assertNotIn('AppState.screen',route)
        self.assertNotIn('LongOkPolicy.reduce',route)
        self.assertIn('if (routeFullscreenBack(event)) return true',route)
        self.assertIn('onBackPressedDispatcher.onBackPressed()',activity)
        self.assertIn('event.action == KeyEvent.ACTION_UP && !event.isCanceled',activity)
        self.assertIn('result.duplicate',route)
        overlay=(K/'web/FullscreenOverlay.kt').read_text()
        self.assertIn('override fun dispatchKeyEventPreIme',overlay)
        self.assertIn('route(event) || super.dispatchKeyEventPreIme(event)',overlay)

    def test_closed_controller_and_missing_js_policy_are_explicit(self):
        controller=(K/'web/FullscreenMediaController.kt').read_text()
        self.assertIn('private const val FALLBACK_ON_MISSING_JS = false',controller)
        self.assertIn('"controller_closed"',controller)
        self.assertIn('feedback("No JS result: controller_closed")',controller)
        self.assertIn('FullscreenMediaLabel.text(',controller)
        self.assertNotIn('feedback(when',controller)
        pool=(K/'web/WebViewPool.kt').read_text()
        handler=pool.split('private fun onRenderProcessGoneInternal',1)[1]
        self.assertLess(handler.index('fullscreenHost?.exitFullscreen()'),handler.index('swProbe.onViewDestroyed'))

    def test_founder_path_and_both_modes_are_blocking_before_advisory(self):
        gate=(ROOT/'tools/emulator-m210-checks.sh').read_text()
        self.assertIn('local_video_from_home',gate)
        self.assertNotIn('url_from_home ',gate)
        self.assertNotIn('key 82',gate)
        for action in ('ok-first 23 toggle','seek-right 22 right','seek-left 21 left','ok-second 23 toggle'):
            self.assertIn(action,gate)
        self.assertLess(gate.index('action seek-left'),gate.index('action ok-second'))
        workflow=(ROOT/'../../.github/workflows/w0-harness.yml').resolve().read_text()
        pos=workflow.index('tools/emulator-m210-checks.sh')
        advisory=workflow.index('- name: LAST device action')
        self.assertLess(pos,advisory)
        self.assertNotIn('continue-on-error',workflow[pos:advisory])
        self.assertIn("acceptance-out-m210-pre 'pre-IME + activity'",workflow)
        self.assertIn("acceptance-out-m210-activity 'activity only'",workflow)
        self.assertIn('FULLSCREEN_READY',(K/'BrowserActivityBase.kt').read_text())

    def test_pre_ime_down_up_trace_plus_one_route(self):
        data=[dict(event='KEY_EVENT',data=dict(keyCode=23,action=a,stage='pre_ime')) for a in ('DOWN','UP')]
        data += [dict(event='FULLSCREEN_ROUTE',data=dict(keyCode=23,stage='pre_ime',drop=None,action='toggle')),
                 dict(event='FULLSCREEN_MEDIA',data=dict(keyCode=23,found=True,fallback=False,error=None,action='toggle'))]
        self.assertEqual(len(m.press(data,23,'pre_ime')['keys']),2)
        for bad in (data[1:],data[:1]+data[2:],data+[data[0]],data+[data[2]]):
            with self.assertRaises(AssertionError):m.press(bad,23,'pre_ime')
        source=(K/'BrowserActivityBase.kt').read_text()
        route=source.split('private fun routeFullscreenKey',1)[1].split('override fun dispatchKeyEvent',1)[0]
        self.assertIn('if (stage == "pre_ime") logKeyEvent(event, stage)',route)
        self.assertLess(route.index('logKeyEvent(event, stage)'),route.index('if (routeFullscreenBack(event))'))
        log=source.split('private fun logKeyEvent',1)[1].split('private fun actionName',1)[0]
        self.assertIn('"stage" to stage',log)
        self.assertLess(log.index('if (loggedKeyEvents.contains(identity)) return'),log.index('AppState.backKeyEventsSeen++'))
        self.assertIn('event.repeatCount == 0',log)
        self.assertEqual(source.count('AppState.backKeyEventsSeen++'),1)

    def test_native_focus_rejects_hud_focus_and_requires_visible_hud(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'ui.xml'
            for target in ('android.webkit.WebView','android.view.View'):
                p.write_text('<hierarchy><node text="Back"/><node text="Reload"/><node class="android.webkit.WebView" '+
                             ('focused="true"/>' if target=='android.webkit.WebView' else '><node class="android.view.View" focused="true"/></node>')+'</hierarchy>')
                self.assertTrue(m.native_page(p))
            p.write_text('<hierarchy><node text="Back" focused="true"/><node text="Reload"/><node class="android.webkit.WebView"/></hierarchy>')
            self.assertFalse(m.native_page(p))
            p.write_text('<hierarchy><node class="android.webkit.WebView" focused="true"/></hierarchy>')
            with self.assertRaises(AssertionError):m.native_page(p)

    def test_native_focus_setup_is_bounded_down_only_before_dom(self):
        gate=(ROOT/'tools/emulator-m210-checks.sh').read_text()
        helper=gate.split('native_page_focus() {',1)[1].split('page_button() {',1)[0]
        for failures,expected in ((0,0),(2,2),(99,6)):
            with tempfile.TemporaryDirectory() as d:
                program=r'''
set -euo pipefail
OUT="$1"; SCRIPT_DIR=x; failures="$2"; dumps=0
key() { echo "$1" >> "$OUT/keys"; }
dump_ui() { dumps=$((dumps+1)); }
python3() { [ "$dumps" -gt "$failures" ]; }
native_page_focus() {
'''+helper+'\nnative_page_focus\n'
                run=subprocess.run(['bash','-c',program,'test',d,str(failures)],capture_output=True,text=True,timeout=5)
                keys=(Path(d)/'keys').read_text().splitlines() if (Path(d)/'keys').exists() else []
                self.assertEqual(keys,['20']*expected)
                self.assertEqual(run.returncode==0,failures<6)
        button=gate.split('page_button() {',1)[1].split('action() {',1)[0]
        self.assertLess(button.index('native_page_focus'),button.index("if msg.startswith('M28_PAGE_FOCUS ')") )
