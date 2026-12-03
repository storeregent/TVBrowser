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
            # 1. Positive fixtures: WebView itself focused, and virtual web child focused with zero outside focus.
            p.write_text('<hierarchy><node text="Back"/><node text="Reload"/><node class="android.webkit.WebView" focused="true"/></hierarchy>')
            self.assertTrue(m.native_page(p))
            p.write_text('<hierarchy><node text="Back"/><node text="Reload"/><node class="android.webkit.WebView" focused="false"><node class="android.widget.Button" text="Play local clip" resource-id="play" focused="true"/></node></hierarchy>')
            self.assertTrue(m.native_page(p))
            # 2. Negative fixture: HUD-focused with a virtual web child focused (must be False).
            p.write_text('<hierarchy><node class="android.view.View" focused="true"><node text="Back"/></node><node text="Reload"/><node class="android.webkit.WebView" focused="false"><node class="android.widget.Button" text="Go fullscreen" resource-id="fsbtn" focused="true"/></node></hierarchy>')
            self.assertFalse(m.native_page(p))
            self.assertEqual(m.focused_nodes(p),"non-web:android.view.View(text='Back'), web:android.widget.Button(text='Go fullscreen',id='fsbtn')")
            # Dual HUD + inner WebView focused (D-youtube.xml shape) must also be False.
            p.write_text('<hierarchy><node text="Back" focused="true"/><node text="Reload"/><node class="android.webkit.WebView" focused="true"/></hierarchy>')
            self.assertFalse(m.native_page(p))
            # 3. Negative fixture: wrapper-focused (must be False).
            p.write_text('<hierarchy><node text="Back"/><node text="Reload"/><node class="android.widget.FrameLayout" focused="true"><node class="android.webkit.WebView" focused="false"/></node></hierarchy>')
            self.assertFalse(m.native_page(p))
            p.write_text('<hierarchy><node text="Back"/><node text="Reload"/><node class="android.widget.FrameLayout" focused="true"><node class="android.webkit.WebView" focused="true"/></node></hierarchy>')
            self.assertFalse(m.native_page(p))
            # Unfocused everywhere -> False; missing HUD -> AssertionError.
            p.write_text('<hierarchy><node text="Back"/><node text="Reload"/><node class="android.webkit.WebView" focused="false"/></hierarchy>')
            self.assertFalse(m.native_page(p))
            p.write_text('<hierarchy><node class="android.webkit.WebView" focused="true"/></hierarchy>')
            with self.assertRaises(AssertionError):m.native_page(p)

    def test_dump_ui_best_effort_rm_and_mandatory_fresh_valid_xml(self):
        helper=ROOT/'tools/m27-remote.sh'
        for mode,expect_ok in (('rm_fails_then_ok',True),('stale_bridge_error_then_ok',True),('pull_fails',False),('bad_xml',False)):
            with tempfile.TemporaryDirectory() as d:
                base=Path(d); fake=base/'bin'; fake.mkdir(); out=base/'out'; out.mkdir()
                (base/'remote_xml').write_text('<hierarchy><node text="stale"/></hierarchy>')
                (fake/'timeout').write_text('#!/usr/bin/env bash\nshift\nexec "$@"\n')
                (fake/'adb').write_text(r'''#!/usr/bin/env bash
set -euo pipefail
count_file="'''+str(base/'count')+r'''"
n=$(( $(cat "$count_file" 2>/dev/null || echo 0) + 1 ))
if [ "${1:-}" = "shell" ] && [ "${2:-}" = "rm" ]; then
  [ "$MODE" != "rm_fails_then_ok" ] || exit 1
  rm -f "'''+str(base/'remote_xml')+r'''"
  exit 0
fi
if [ "${1:-}" = "shell" ] && [ "${2:-}" = "uiautomator" ]; then
  echo "$n" > "$count_file"
  if [ "$MODE" = "stale_bridge_error_then_ok" ] && [ "$n" = "1" ]; then
    echo "ERROR: null root node returned by UiTestAutomationBridge."
    exit 0
  fi
  if [ "$MODE" = "bad_xml" ]; then
    printf '%s' '<hierarchy><broken' > "'''+str(base/'remote_xml')+r'''"
  else
    printf '%s' '<hierarchy><node text="fresh" focused="true" class="android.view.View"/></hierarchy>' > "'''+str(base/'remote_xml')+r'''"
  fi
  echo "UI hierchary dumped to: /sdcard/m27.xml"
  exit 0
fi
if [ "${1:-}" = "pull" ]; then
  [ "$MODE" != "pull_fails" ] || exit 1
  cp "'''+str(base/'remote_xml')+r'''" "$3"
  exit 0
fi
exit 1
''')
                for f in (fake/'timeout',fake/'adb'): f.chmod(0o755)
                env=dict(PATH=f"{fake}:/usr/bin:/bin",OUT=str(out),MODE=mode,PYTHONDONTWRITEBYTECODE='1')
                cmd=f'set -Eeuo pipefail; trap "exit 99" ERR; source "{helper}"; dump_ui'
                run=subprocess.run(['bash','-c',cmd],env=env,capture_output=True,text=True,timeout=10)
                self.assertEqual(run.returncode==0,expect_ok,(mode,run.returncode,run.stdout,run.stderr))
                if expect_ok:
                    self.assertIn('fresh',(out/'ui.xml').read_text())
                else:
                    self.assertFalse((out/'ui.xml').exists())
                    self.assertIn('::error::M27 no fresh UI dump',run.stdout)

    def test_native_focus_setup_is_bounded_down_only_before_dom(self):
        gate=(ROOT/'tools/emulator-m210-checks.sh').read_text()
        body='focused_nodes() {'+gate.split('focused_nodes() {',1)[1].split('cleanup() {',1)[0]
        body+='wait_key_event() {'+gate.split('wait_key_event() {',1)[1].split('action() {',1)[0]
        button=gate.split('page_button() {',1)[1].split('action() {',1)[0]
        self.assertLess(button.index('native_page_focus'),button.index("if msg.startswith('M28_PAGE_FOCUS ')"))
        for failures,expected in ((0,0),(2,2),(99,6)):
            with tempfile.TemporaryDirectory() as d:
                program=r'''
set -Eeuo pipefail
OUT="$1"; SCRIPT_DIR="$2"; failures="$3"; presses=0
export M210_KEY_WAIT_S=1 M210_SETTLE_WAIT_S=1 PYTHONDONTWRITEBYTECODE=1
: > "$OUT/navigation.txt"
write_xml() {
  if [ "$presses" -ge "$failures" ]; then
    printf '%s' '<hierarchy><node text="Back"/><node text="Reload"/><node class="android.webkit.WebView" focused="true"/></hierarchy>' > "$OUT/ui.xml"
  else
    printf '%s' "<hierarchy><node class=\"android.view.View\" focused=\"true\"><node text=\"Back\"/></node><node text=\"Reload\"/><node text=\"step-$presses\"/><node class=\"android.webkit.WebView\" focused=\"false\"><node class=\"android.widget.Button\" text=\"Go fullscreen\" resource-id=\"fsbtn\" focused=\"true\"/></node></hierarchy>" > "$OUT/ui.xml"
  fi
}
key() {
  echo "$1" >> "$OUT/keys"
  presses=$((presses+1))
  printf 'I/W0H: {"event":"KEY_EVENT","data":{"keyCode":%s,"action":"DOWN"}}\nI/W0H: {"event":"KEY_EVENT","data":{"keyCode":%s,"action":"UP"}}\n' "$1" "$1" >> "$OUT/navigation.txt"
}
dump_ui() { write_xml; }
'''+body+'\nnative_page_focus\n'
                run=subprocess.run(['bash','-c',program,'test',d,str(ROOT/'tools'),str(failures)],capture_output=True,text=True,timeout=10)
                keys=(Path(d)/'keys').read_text().splitlines() if (Path(d)/'keys').exists() else []
                self.assertEqual(keys,['20']*expected)
                self.assertEqual(run.returncode==0,failures<=6)
                if failures>6:
                    self.assertIn('::error::M210 native page focus not reached after six Down presses',run.stdout)
                    self.assertIn("non-web:android.view.View(text='Back')",run.stdout)
                    self.assertIn("web:android.widget.Button(text='Go fullscreen',id='fsbtn')",run.stdout)

    def test_page_button_waits_for_offset_key_and_focus_or_dump_change(self):
        gate=(ROOT/'tools/emulator-m210-checks.sh').read_text()
        body='focused_nodes() {'+gate.split('focused_nodes() {',1)[1].split('cleanup() {',1)[0]
        body+='wait_key_event() {'+gate.split('wait_key_event() {',1)[1].split('action() {',1)[0]
        # 1. Deterministic HUD -> play -> fsbtn flow with pre-existing fsbtn focus under HUD.
        with tempfile.TemporaryDirectory() as d:
            program=r'''
set -Eeuo pipefail
OUT="$1"; SCRIPT_DIR="$2"; state=hud_fsbtn
export M210_KEY_WAIT_S=1 M210_SETTLE_WAIT_S=1 M210_READY_WAIT_S=1 M210_READY_SETTLE_S=0.05 PYTHONDONTWRITEBYTECODE=1
printf 'I/W0H: {"event":"CONSOLE","data":{"message":"M28_PAGE_FOCUS {\\"id\\":\\"fsbtn\\"}"}}\n' > "$OUT/navigation.txt"
dump_ui() {
  case "$state" in
    hud_fsbtn) printf '%s' '<hierarchy><node class="android.view.View" focused="true"><node text="Back"/></node><node text="Reload"/><node class="android.webkit.WebView" focused="false"><node class="android.widget.Button" text="Go fullscreen" resource-id="fsbtn" focused="true"/></node></hierarchy>' > "$OUT/ui.xml" ;;
    page_fsbtn) printf '%s' '<hierarchy><node text="Back"/><node text="Reload"/><node class="android.webkit.WebView" focused="false"><node class="android.widget.Button" text="Go fullscreen" resource-id="fsbtn" focused="true"/></node></hierarchy>' > "$OUT/ui.xml" ;;
    page_play) printf '%s' '<hierarchy><node text="Back"/><node text="Reload"/><node class="android.webkit.WebView" focused="false"><node class="android.widget.Button" text="Play local clip" resource-id="play" focused="true"/></node></hierarchy>' > "$OUT/ui.xml" ;;
  esac
}
key() {
  echo "$1" >> "$OUT/keys"
  printf 'I/W0H: {"event":"KEY_EVENT","data":{"keyCode":%s,"action":"DOWN"}}\nI/W0H: {"event":"KEY_EVENT","data":{"keyCode":%s,"action":"UP"}}\n' "$1" "$1" >> "$OUT/navigation.txt"
  case "$state:$1" in
    hud_fsbtn:20) state=page_fsbtn; printf 'I/W0H: {"event":"WEBVIEW_FOCUS","data":{"state":"gained","hasFocus":true,"tabId":1}}\nI/W0H: {"event":"CONSOLE","data":{"message":"M28_WINDOW_FOCUS {\\"hasFocus\\":true}"}}\n' >> "$OUT/navigation.txt" ;;
    page_fsbtn:22) state=page_play; printf 'I/W0H: {"event":"CONSOLE","data":{"message":"M28_PAGE_FOCUS {\\"id\\":\\"play\\"}"}}\n' >> "$OUT/navigation.txt" ;;
    page_play:21) state=page_fsbtn; printf 'I/W0H: {"event":"CONSOLE","data":{"message":"M28_PAGE_FOCUS {\\"id\\":\\"fsbtn\\"}"}}\n' >> "$OUT/navigation.txt" ;;
  esac
}
'''+body+'\npage_button play\npage_button fsbtn\n'
            run=subprocess.run(['bash','-c',program,'test',d,str(ROOT/'tools')],capture_output=True,text=True,timeout=10)
            self.assertEqual(run.returncode,0,(run.stdout,run.stderr))
            self.assertEqual((Path(d)/'keys').read_text().splitlines(),['20','22','23','21','23'])
        # 2. Fails immediately (no blind 8x loop) and prints focused nodes when key causes no focus/dump change or no new KEY_EVENT after offset.
        for fail_mode in ('no_change','stale_key_only'):
            with tempfile.TemporaryDirectory() as d:
                program=r'''
set -Eeuo pipefail
OUT="$1"; SCRIPT_DIR="$2"; FAIL_MODE="$3"
export M210_KEY_WAIT_S=1 M210_SETTLE_WAIT_S=1 PYTHONDONTWRITEBYTECODE=1
printf 'I/W0H: {"event":"KEY_EVENT","data":{"keyCode":22,"action":"DOWN"}}\nI/W0H: {"event":"KEY_EVENT","data":{"keyCode":22,"action":"UP"}}\nI/W0H: {"event":"CONSOLE","data":{"message":"M28_PAGE_FOCUS {\\"id\\":\\"fsbtn\\"}"}}\n' > "$OUT/navigation.txt"
dump_ui() {
  printf '%s' '<hierarchy><node text="Back"/><node text="Reload"/><node class="android.webkit.WebView" focused="false"><node class="android.widget.Button" text="Go fullscreen" resource-id="fsbtn" focused="true"/></node></hierarchy>' > "$OUT/ui.xml"
}
key() {
  echo "$1" >> "$OUT/keys"
  [ "$FAIL_MODE" = "stale_key_only" ] || printf 'I/W0H: {"event":"KEY_EVENT","data":{"keyCode":%s,"action":"DOWN"}}\nI/W0H: {"event":"KEY_EVENT","data":{"keyCode":%s,"action":"UP"}}\n' "$1" "$1" >> "$OUT/navigation.txt"
}
'''+body+'\npage_button play\n'
                run=subprocess.run(['bash','-c',program,'test',d,str(ROOT/'tools'),fail_mode],capture_output=True,text=True,timeout=10)
                self.assertNotEqual(run.returncode,0,fail_mode)
                self.assertEqual((Path(d)/'keys').read_text().splitlines(),['22'])
                self.assertIn('::error::M210',run.stdout)
                self.assertIn("web:android.widget.Button(text='Go fullscreen',id='fsbtn')",run.stdout)

    def test_m2103_hud_down_focus_handoff_and_no_pre_down_ping_pong(self):
        pf=dict(event='PAGE_FINISHED',data=dict(url='https://appassets.androidplatform.net/assets/m27/video-local.html',tabId=1))
        down_d=dict(event='KEY_EVENT',data=dict(keyCode=20,action='DOWN',focus='androidx.compose.ui.platform.AndroidComposeView',focusIsWebView=False))
        wv_gain=dict(event='WEBVIEW_FOCUS',data=dict(state='gained',hasFocus=True,tabId=1))
        down_u=dict(event='KEY_EVENT',data=dict(keyCode=20,action='UP',focus='android.webkit.WebView',focusIsWebView=True))
        pk_d=dict(event='KEY_EVENT',data=dict(keyCode=22,action='DOWN',focus='android.webkit.WebView',focusIsWebView=True))
        pk_u=dict(event='KEY_EVENT',data=dict(keyCode=22,action='UP',focus='android.webkit.WebView',focusIsWebView=True))
        good=[pf,down_d,wv_gain,down_u,pk_d,pk_u]
        res=m.hud_down(good)
        self.assertEqual(res['preWebViewFocus'],[])
        self.assertEqual(len(res['transitionWebViewFocus']),1)
        self.assertTrue(all(k['focusIsWebView'] for k in res['firstPageKey']))
        wv_lost=dict(event='WEBVIEW_FOCUS',data=dict(state='lost',hasFocus=False,tabId=1))
        bad_cases=[
            [wv_gain,wv_lost]+good, # pre-Down ping-pong
            [wv_gain]+good,         # pre-Down WebView focus while HUD visible
            [pf,down_d,down_u,pk_d,pk_u], # missing WEBVIEW_FOCUS gained
            [pf,down_d,wv_gain,wv_lost,down_u,pk_d,pk_u], # lost before first page key
            [pf,down_d,wv_gain,down_u,pk_d,wv_lost,pk_u], # lost during first page key
            [pf,down_d,wv_gain,down_u,dict(event='KEY_EVENT',data=dict(pk_d['data'],focus='androidx.compose.ui.platform.AndroidComposeView',focusIsWebView=False)),pk_u],
            [pf,down_d,wv_gain,down_u,pk_d,dict(event='KEY_EVENT',data=dict(pk_u['data'],focus=None,focusIsWebView=False))],
        ]
        for bad in bad_cases:
            with self.assertRaises(AssertionError):m.hud_down(bad)
        pool=(K/'web/WebViewPool.kt').read_text()
        attach=pool.split('private fun attach(wv: WebView)',1)[1].split('private fun detach',1)[0]
        self.assertIn('if (!AppState.hudVisible)',attach)
        self.assertIn('wv.requestFocus()',attach)
        self.assertIn('"WEBVIEW_FOCUS"',pool)
        browser=(K/'ui/BrowserScreen.kt').read_text()
        self.assertIn('pool.focusPage()',browser)
        self.assertIn('Key.DirectionDown',browser)
        activity=(K/'BrowserActivityBase.kt').read_text()
        self.assertIn('"focus" to focusedView?.javaClass?.name',activity)
        self.assertIn('"focusIsWebView" to (focusedView != null && focusedView === pool.currentWebView)',activity)
        gate=(ROOT/'tools/emulator-m210-checks.sh').read_text()
        self.assertIn('check-m210.py" hud-down "$OUT/navigation.txt"',gate)

    def test_m2104_page_ready_wait_and_single_setup_repress_controls(self):
        gate=(ROOT/'tools/emulator-m210-checks.sh').read_text()
        body='focused_nodes() {'+gate.split('focused_nodes() {',1)[1].split('cleanup() {',1)[0]
        body+='wait_key_event() {'+gate.split('wait_key_event() {',1)[1].split('action() {',1)[0]
        action_fn=gate.split('action() {',1)[1].split('timeout 30 adb shell am force-stop',1)[0]
        self.assertNotIn('setup_nav',action_fn)
        self.assertNotIn('repress',action_fn)
        html=(ROOT/'harness/src/main/assets/m27/video-local.html').read_text()
        self.assertIn("window.addEventListener('focus'",html)
        self.assertIn('M28_WINDOW_FOCUS ',html)
        self.assertIn('document.hasFocus()',html)
        self.assertNotIn('.focus()',html)
        self.assertNotIn('.click()',html)
        # 1. Positive K-1 recovery: 1st Right drops with focusIsWebView=true & no lost -> one logged M210_SETUP_REPRESS recovers.
        # 2. Refused when focusIsWebView=false or after WEBVIEW_FOCUS lost.
        # 3. Second re-press refused (both repeated stall on same key and second stall later in same page_button call).
        # 4. Ready-wait timeout fails before any page key with focused_nodes + focus_diag in ::error::.
        cases=[
            ('recover_once',True,['20','22','22','23'],1),
            ('refuse_not_webview',False,['20','22'],0),
            ('refuse_after_lost',False,['20','22'],0),
            ('refuse_prior_lost',False,['22'],0),
            ('refuse_second_same_key',False,['20','22','22'],1),
            ('refuse_second_later_step',False,['20','20','20','22'],1),
            ('ready_timeout_no_win_focus',False,['20'],0),
            ('ready_timeout_win_blur',False,['20'],0),
        ]
        for mode,expect_ok,expect_keys,expect_repress in cases:
            with tempfile.TemporaryDirectory() as d:
                program=r'''
set -Eeuo pipefail
OUT="$1"; SCRIPT_DIR="$2"; CASE_MODE="$3"
export M210_KEY_WAIT_S=1 M210_SETTLE_WAIT_S=1 M210_READY_WAIT_S=1 M210_READY_SETTLE_S=0.05 PYTHONDONTWRITEBYTECODE=1
state=hud; right_n=0; page_down_n=0
: > "$OUT/navigation.txt"
if [ "$CASE_MODE" = "refuse_prior_lost" ]; then
  state=page_fsbtn
  printf 'I/W0H: {"event":"WEBVIEW_FOCUS","data":{"state":"gained","hasFocus":true,"tabId":1}}\nI/W0H: {"event":"WEBVIEW_FOCUS","data":{"state":"lost","hasFocus":false,"tabId":1}}\n' >> "$OUT/navigation.txt"
fi
if [ "$CASE_MODE" != "refuse_second_later_step" ]; then
  printf 'I/W0H: {"event":"CONSOLE","data":{"message":"M28_PAGE_FOCUS {\\"id\\":\\"fsbtn\\"}"}}\n' >> "$OUT/navigation.txt"
fi
dump_ui() {
  case "$state" in
    hud) printf '%s' '<hierarchy><node class="android.view.View" focused="true"><node text="Back"/></node><node text="Reload"/><node class="android.webkit.WebView" focused="false"/></hierarchy>' > "$OUT/ui.xml" ;;
    page_init) printf '%s' '<hierarchy><node text="Back"/><node text="Reload"/><node class="android.webkit.WebView" focused="true"/></hierarchy>' > "$OUT/ui.xml" ;;
    page_fsbtn) printf '%s' '<hierarchy><node text="Back"/><node text="Reload"/><node class="android.webkit.WebView" focused="false"><node class="android.widget.Button" text="Go fullscreen" resource-id="fsbtn" focused="true"/></node></hierarchy>' > "$OUT/ui.xml" ;;
    page_play) printf '%s' '<hierarchy><node text="Back"/><node text="Reload"/><node class="android.webkit.WebView" focused="false"><node class="android.widget.Button" text="Play local clip" resource-id="play" focused="true"/></node></hierarchy>' > "$OUT/ui.xml" ;;
  esac
}
key() {
  echo "$1" >> "$OUT/keys"
  if [ "$state" = "hud" ] && [ "$1" = "20" ]; then
    printf 'I/W0H: {"event":"KEY_EVENT","data":{"keyCode":20,"action":"DOWN","focus":"androidx.compose.ui.platform.AndroidComposeView","focusIsWebView":false}}\n' >> "$OUT/navigation.txt"
    printf 'I/W0H: {"event":"WEBVIEW_FOCUS","data":{"state":"gained","hasFocus":true,"tabId":1}}\n' >> "$OUT/navigation.txt"
    printf 'I/W0H: {"event":"KEY_EVENT","data":{"keyCode":20,"action":"UP","focus":"android.webkit.WebView","focusIsWebView":true}}\n' >> "$OUT/navigation.txt"
    case "$CASE_MODE" in
      ready_timeout_no_win_focus) state=page_fsbtn ;;
      ready_timeout_win_blur) state=page_fsbtn; printf 'I/W0H: {"event":"CONSOLE","data":{"message":"M28_WINDOW_FOCUS {\\"hasFocus\\":false}"}}\n' >> "$OUT/navigation.txt" ;;
      *)
        if [ "$CASE_MODE" = "refuse_second_later_step" ]; then state=page_init; else state=page_fsbtn; fi
        printf 'I/W0H: {"event":"CONSOLE","data":{"message":"M28_WINDOW_FOCUS {\\"hasFocus\\":true}"}}\n' >> "$OUT/navigation.txt"
        ;;
    esac
    return 0
  fi
  if [ "$1" = "20" ] && [ "$CASE_MODE" = "refuse_second_later_step" ]; then
    page_down_n=$((page_down_n+1))
    printf 'I/W0H: {"event":"KEY_EVENT","data":{"keyCode":20,"action":"DOWN","focus":"android.webkit.WebView","focusIsWebView":true}}\nI/W0H: {"event":"KEY_EVENT","data":{"keyCode":20,"action":"UP","focus":"android.webkit.WebView","focusIsWebView":true}}\n' >> "$OUT/navigation.txt"
    if [ "$page_down_n" = "2" ]; then
      state=page_fsbtn
      printf 'I/W0H: {"event":"CONSOLE","data":{"message":"M28_PAGE_FOCUS {\\"id\\":\\"fsbtn\\"}"}}\n' >> "$OUT/navigation.txt"
    fi
    return 0
  fi
  if [ "$1" = "22" ]; then
    right_n=$((right_n+1))
    if [ "$CASE_MODE" = "refuse_not_webview" ]; then
      printf 'I/W0H: {"event":"KEY_EVENT","data":{"keyCode":22,"action":"DOWN","focus":"androidx.compose.ui.platform.AndroidComposeView","focusIsWebView":false}}\nI/W0H: {"event":"KEY_EVENT","data":{"keyCode":22,"action":"UP","focus":"androidx.compose.ui.platform.AndroidComposeView","focusIsWebView":false}}\n' >> "$OUT/navigation.txt"
      return 0
    fi
    printf 'I/W0H: {"event":"KEY_EVENT","data":{"keyCode":22,"action":"DOWN","focus":"android.webkit.WebView","focusIsWebView":true}}\nI/W0H: {"event":"KEY_EVENT","data":{"keyCode":22,"action":"UP","focus":"android.webkit.WebView","focusIsWebView":true}}\n' >> "$OUT/navigation.txt"
    if [ "$CASE_MODE" = "refuse_after_lost" ]; then
      printf 'I/W0H: {"event":"WEBVIEW_FOCUS","data":{"state":"lost","hasFocus":false,"tabId":1}}\n' >> "$OUT/navigation.txt"
      return 0
    fi
    if [ "$CASE_MODE" = "recover_once" ] && [ "$right_n" = "2" ]; then
      state=page_play
      printf 'I/W0H: {"event":"CONSOLE","data":{"message":"M28_PAGE_FOCUS {\\"id\\":\\"play\\"}"}}\n' >> "$OUT/navigation.txt"
    fi
    return 0
  fi
  printf 'I/W0H: {"event":"KEY_EVENT","data":{"keyCode":%s,"action":"DOWN","focus":"android.webkit.WebView","focusIsWebView":true}}\nI/W0H: {"event":"KEY_EVENT","data":{"keyCode":%s,"action":"UP","focus":"android.webkit.WebView","focusIsWebView":true}}\n' "$1" "$1" >> "$OUT/navigation.txt"
}
'''+body+'\npage_button play\n'
                run=subprocess.run(['bash','-c',program,'test',d,str(ROOT/'tools'),mode],capture_output=True,text=True,timeout=15)
                self.assertEqual(run.returncode==0,expect_ok,(mode,run.returncode,run.stdout,run.stderr))
                self.assertEqual((Path(d)/'keys').read_text().splitlines(),expect_keys,mode)
                represses=m.setup_represses(Path(d)/'navigation.txt')
                self.assertEqual(len(represses),expect_repress,mode)
                if mode.startswith('ready_timeout'):
                    self.assertIn('::error::M210 page not ready within 1s after HUD Down',run.stdout)
                    self.assertIn("focused=[web:android.widget.Button(text='Go fullscreen',id='fsbtn')]",run.stdout)
                    self.assertIn('diag={"webviewFocus":',run.stdout)
        # Direct unit check for prior lost (lost occurred before offset and stayed lost).
        with tempfile.TemporaryDirectory() as d:
            nav=Path(d)/'navigation.txt'
            nav.write_text('I/W0H: {"event":"WEBVIEW_FOCUS","data":{"state":"gained","hasFocus":true,"tabId":1}}\n'
                           'I/W0H: {"event":"WEBVIEW_FOCUS","data":{"state":"lost","hasFocus":false,"tabId":1}}\n')
            off=nav.stat().st_size
            with nav.open('a') as f:
                f.write('I/W0H: {"event":"KEY_EVENT","data":{"keyCode":22,"action":"DOWN","focusIsWebView":true}}\n'
                        'I/W0H: {"event":"KEY_EVENT","data":{"keyCode":22,"action":"UP","focusIsWebView":true}}\n')
            self.assertFalse(m.can_repress(nav,off,22))


