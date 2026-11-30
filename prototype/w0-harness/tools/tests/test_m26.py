"""M2.6 static wiring and deterministic A navigation controls (host, not device)."""
from pathlib import Path
import json
import os
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
KOTLIN = ROOT/'harness/src/main/java/dev/tvbrowse/w0harness'


class M26Test(unittest.TestCase):
    def test_video_same_attributed_source_and_inert_preload(self):
        page = (ROOT/'harness/src/main/assets/m2-video.html').read_text()
        url = 'https://archive.org/download/BigBuckBunny_124/Content/big_buck_bunny_720p_surround.mp4'
        self.assertIn(url, page)
        self.assertIn(url, (ROOT/'harness/src/main/assets/test-urls.json').read_text())
        self.assertIn('controls loop preload="none"', page)
        self.assertIn('CC BY 3.0', page)
        self.assertIn('P1 fullscreen video (bundled page)', (KOTLIN/'ui/TestsScreen.kt').read_text())
        workflow = (ROOT/'../../.github/workflows/w0-harness.yml').resolve().read_text()
        self.assertIn('continue-on-error: true\n        run: python3 -B tools/check-video-source.py', workflow)
        self.assertIn('tools/emulator-m26-checks.sh dev.tvbrowse.w0harness acceptance-out-m26) || exit 1', workflow)

    def test_cover_is_first_composition_and_ssl_always_cancels(self):
        browser = (KOTLIN/'ui/BrowserScreen.kt').read_text()
        self.assertIn('if (AppState.pendingHomeRoot) AppState.pendingUrl else null', browser)
        self.assertIn('android.view.View.INVISIBLE', browser)
        self.assertIn('Loading ${', browser)
        pool = (KOTLIN/'web/WebViewPool.kt').read_text()
        ssl = pool.split('override fun onReceivedSslError')[1].split('override fun shouldOverrideUrlLoading')[0]
        self.assertIn('handler.cancel()', ssl)
        self.assertNotIn('handler.proceed(', ssl)
        self.assertIn('if (request.isForMainFrame)', pool.split('override fun onReceivedHttpError')[1].split('override fun onReceivedSslError')[0])

    def test_latched_error_reducer_and_show_page_wiring(self):
        diagnostics = (KOTLIN/'web/LoadDiagnostics.kt').read_text()
        self.assertIn('private var failedUrl: String? = null', diagnostics)
        self.assertIn('PageErrorReducer.reduce', diagnostics)
        self.assertNotIn('AppState.pageError = null', diagnostics)
        self.assertNotIn('var failed:', diagnostics)
        self.assertIn('MAIN_FRAME_ERROR_PANEL_DISMISSED', diagnostics)
        pool = (KOTLIN/'web/WebViewPool.kt').read_text()
        fixture = pool.split('if (url == LOCAL_ASSET_BASE + "m26/missing.html")')[1].split('if (blocklist.matches(url))')[0]
        self.assertIn("default-src 'none'; img-src data:", fixture)
        self.assertIn('data:,', fixture)  # no implicit /favicon.ico request
        self.assertIn('404, "Not Found"', fixture)
        browser = (KOTLIN/'ui/BrowserScreen.kt').read_text()
        self.assertIn('pool.loadDiagnostics.showPage()', browser)
        self.assertIn('Text("Show page")', browser)
        assets = (ROOT/'harness/src/main/assets/test-urls.json').read_text()
        readme = (ROOT/'README.md').read_text()
        self.assertNotIn('gtv-videos-bucket', assets + readme)
        self.assertNotIn('Google GTV sample bucket', assets + readme)

    def test_panel_focus_and_remote_activation_reject_wrong_focus(self):
        browser = (KOTLIN/'ui/BrowserScreen.kt').read_text()
        self.assertIn('focusRequester = retryFocusRequester', browser)
        self.assertIn('LaunchedEffect(AppState.hudVisible, pageError, loadCovered', browser)
        self.assertIn('MAIN_FRAME_ERROR_PANEL_FOCUS', browser)
        self.assertIn('pageError == null && !loadCovered', browser)
        script = (ROOT/'tools/emulator-m26-checks.sh').read_text()
        self.assertNotIn('input tap', script)
        self.assertIn('press_ok Retry', script)
        self.assertIn("step_right 'Show page'", script)
        helpers = script.split('focused_label()')[1].split('# Retry must be focused')[0]
        for actual in ('Retry', 'Home'):
            with tempfile.TemporaryDirectory() as tmp:
                source = f'''set -euo pipefail
OUT={tmp}
sleep() {{ :; }}
adb() {{ echo "$*" >> "$OUT/keys"; }}
timeout() {{ shift; "$@"; }}
dump_panel() {{ printf '%s' '<hierarchy><node focused="true" text="{actual}" class="android.widget.Button"/></hierarchy>' > "$OUT/panel.xml"; }}
focused_label(){helpers}
press_ok Retry
'''
                result = subprocess.run(['bash', '-c', source], capture_output=True, text=True)
                keys = Path(tmp)/'keys'
                self.assertEqual(result.returncode, 0 if actual == 'Retry' else 1, result.stderr)
                self.assertEqual(keys.exists() and 'keyevent 23' in keys.read_text(), actual == 'Retry')

    def test_navigation_positive_and_unreachable_controls(self):
        script = (ROOT/'tools/emulator-m1.1-checks.sh').read_text()
        helper = script.split('navigate_to_url_entry()')[1].split('\nfresh_launch()')[0]
        # Execute the real helper with stubbed adb/dumps. An unreachable focus
        # must return nonzero and callers must not send OK.
        self.assertEqual(script.count('navigate_to_url_entry || exit 1'), 2)
        for unreachable in (False, True):
            with tempfile.TemporaryDirectory() as tmp:
                source = f'''set -euo pipefail
OUT={tmp}
n=0
sleep() {{ :; }}
check() {{ :; }}
note() {{ :; }}
adb() {{ echo "$*" >> "$OUT/keys"; }}
dumpui() {{ n=$((n+1)); echo "$n" > "$OUT/$1.xml"; }}
focused_node() {{
  local n; n=$(cat "$1")
  case "$n" in
    1) echo 'Example.com|Surface';;
    2) echo '{'Mark step' if unreachable else 'Go'}|Surface';;
    *) echo '{'Mark step' if unreachable else 'URL'}|Surface';;
  esac
}}
navigate_to_url_entry(){helper}
navigate_to_url_entry || exit 42
adb shell input keyevent 23
'''
                result = subprocess.run(['bash', '-c', source], capture_output=True, text=True)
                keys = (Path(tmp)/'keys').read_text()
                self.assertEqual(result.returncode, 42 if unreachable else 0, result.stderr)
                self.assertEqual('keyevent 23' in keys, not unreachable)
