"""Host/static controls. Emulator baseline/fixed evidence is produced in CI."""
import importlib.util
import io
import runpy
import tarfile
from unittest.mock import patch
import json
from pathlib import Path
import tempfile
import unittest

ROOT=Path(__file__).resolve().parents[2]
K=ROOT/'harness/src/main/java/dev/tvbrowse/w0harness'
SPEC=importlib.util.spec_from_file_location('m28',ROOT/'tools/check-m28.py')
m=importlib.util.module_from_spec(SPEC);SPEC.loader.exec_module(m)

class M28Tests(unittest.TestCase):
    def test_hud_first_dump_rejects_old_missing_and_accepts_pending_or_final(self):
        with tempfile.TemporaryDirectory() as temp:
            p=Path(temp)/'ui.xml'
            for text in ('Loading · '+m.B,m.B):
                p.write_text(f'<hierarchy><node text="{text}"/></hierarchy>');m.hud(p)
            for text in (m.A,'Loading', 'unrelated'):
                p.write_text(f'<hierarchy><node text="{text}"/></hierarchy>')
                with self.assertRaises(AssertionError):m.hud(p)

    def test_focus_and_real_dispatch_evidence_controls(self):
        with tempfile.TemporaryDirectory() as temp:
            p=Path(temp)/'log'
            p.write_text(json.dumps(dict(event='FULLSCREEN_FOCUS',data=dict(hasFocus=True,inCustom=False,target='android.widget.FrameLayout'))))
            with self.assertRaises(AssertionError):m.focus(p)
            p.write_text(json.dumps(dict(event='FULLSCREEN_FOCUS',data=dict(hasFocus=True,inCustom=True,target='android.widget.FrameLayout',depth=0))))
            with self.assertRaises(AssertionError):m.focus(p)
            data=[dict(event='FULLSCREEN_FOCUS',data=dict(hasFocus=True,inCustom=True,target='custom',depth=1)),
                  dict(event='FULLSCREEN_HIDE'),dict(event='FULLSCREEN_RETURN_FOCUS',data=dict(hasFocus=True))]
            for code,via in ((22,'direct'),(23,'short_replay')):
                for action in ('DOWN','UP'):
                    data.append(dict(event='FULLSCREEN_KEY',data=dict(keyCode=code,via=via,action=action,inCustom=True,delivered=True)))
            p.write_text('\n'.join(map(json.dumps,data)));m.focus(p);m.keys(p)
            for i in range(3,len(data)):
                bad=data[:i]+data[i+1:];p.write_text('\n'.join(map(json.dumps,bad)))
                with self.assertRaises(AssertionError):m.keys(p)

    def test_baseline_preparation_has_no_fix_and_only_fixture_logging(self):
        with tempfile.TemporaryDirectory() as temp:
            # Exercise the optional archive preparer with synthetic source
            # excerpts, not Git history/network access in every regression run.
            archive=io.BytesIO()
            prefix='prototype/w0-harness/harness/src/main/'
            sources={
                prefix+'java/dev/tvbrowse/w0harness/web/WebViewPool.kt': '            val url = request.url.toString()\n',
                prefix+'java/dev/tvbrowse/w0harness/BrowserActivityBase.kt': '                fullscreenOverlay.requestFocus()\n',
                prefix+'assets/m27/video-local.html': "document.getElementById('play').addEventListener('click',function(){});",
            }
            with tarfile.open(fileobj=archive,mode='w') as tar:
                for name,text in sources.items():
                    data=text.encode();info=tarfile.TarInfo(name);info.size=len(data)
                    tar.addfile(info,io.BytesIO(data))
            with patch('subprocess.check_output',return_value=archive.getvalue()), patch('sys.argv',['prepare',temp]):
                runpy.run_path(str(ROOT/'tools/prepare-m28-baseline.py'),run_name='__main__')
            activity=(Path(temp)/'harness/src/main/java/dev/tvbrowse/w0harness/BrowserActivityBase.kt').read_text()
            self.assertIn('fullscreenOverlay.requestFocus()',activity)
            self.assertNotIn('dispatchContentKey',activity)
            pool=(Path(temp)/'harness/src/main/java/dev/tvbrowse/w0harness/web/WebViewPool.kt').read_text()
            self.assertNotIn('AppState.requestedUrl',pool)
            self.assertIn('Thread.sleep(8000)',pool)
            self.assertIn('"inCustom" to view.hasFocus()',activity)
            video=(Path(temp)/'harness/src/main/assets/m27/video-local.html').read_text()
            self.assertIn('M28_PAGE_FOCUS',video)
            self.assertNotIn('.focus()',video)

    def test_wiring_remote_assertions_and_no_gate_relaxation(self):
        pool=(K/'web/WebViewPool.kt').read_text()
        self.assertIn('AppState.requestedUrl = url',pool)
        self.assertIn('if (view === currentWebView)',pool)
        self.assertIn('AppState.requestedUrl = expected',pool)
        activity=(K/'BrowserActivityBase.kt').read_text()
        self.assertNotIn('fullscreenOverlay.requestFocus()',activity)
        self.assertIn('descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS',activity)
        self.assertIn('custom?.dispatchKeyEvent(event)',activity)
        self.assertIn('dispatchContentKey(down, "short_replay")',activity)
        self.assertIn('if (!isFullscreenShowing) toggleHud("long_ok")',activity)
        gate=(ROOT/'tools/emulator-m28-checks.sh').read_text()
        self.assertNotIn('input tap',gate)
        self.assertNotIn('ADB_HOOK',gate)
        self.assertIn('first-b.xml',gate)
        self.assertIn('first dump missed delay window',gate)
        workflow=(ROOT/'../../.github/workflows/w0-harness.yml').resolve().read_text()
        self.assertIn('tools/emulator-m28-checks.sh dev.tvbrowse.w0harness acceptance-out-m28) || exit 1',workflow)
        self.assertLess(workflow.index('tools/emulator-m28-checks.sh'),workflow.index('- name: LAST device action'))
        self.assertNotIn('prepare-m28-baseline.py',workflow)
        self.assertNotIn('emulator-m28-fail-first.sh',workflow)
        self.assertNotIn('fetch-depth: 0',workflow)
