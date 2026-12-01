"""Range evidence controls and executable metadata-retry control-flow tests."""
import importlib.util
import json
from pathlib import Path
import subprocess
import tempfile
import time
import unittest

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location('m291', ROOT/'tools/check-m291.py')
m = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m)


class M291Tests(unittest.TestCase):
    def test_passive_seekable_requires_whole_clip_fullscreen(self):
        s = dict(fullscreen=True, duration=25, seekable=[dict(start=0, end=25)], networkState=1)
        self.assertTrue(m.covering([s]))
        for change in (dict(fullscreen=False), dict(seekable=[]), dict(seekable=[dict(start=5, end=25)])):
            self.assertFalse(m.covering([dict(s, **change)]))

    def test_evidence_reads_real_fields(self):
        with tempfile.TemporaryDirectory() as d:
            p = Path(d)/'log'
            p.write_text('\n'.join(json.dumps(r) for r in [
                dict(event='MEDIA_RANGE', data=dict(status=206)),
                dict(event='CONSOLE', data=dict(message='M29_STATE '+json.dumps(dict(networkState=2, seekable=[])))),
                dict(event='FULLSCREEN_MEDIA', data=dict(found=True))]))
            states, ranges, results = m.evidence(p)
            self.assertEqual(states[0]['networkState'], 2)
            self.assertEqual(ranges[0]['status'], 206)
            self.assertTrue(results[0]['found'])

    def test_final_evidence_waits_for_passive_event_delivery(self):
        with tempfile.TemporaryDirectory() as d:
            path = Path(d)/'log'
            def state(event):
                return dict(event='CONSOLE', data=dict(message='M29_STATE '+json.dumps(dict(
                    event=event, fullscreen=True, duration=25, seekable=[dict(start=0,end=25)]))))
            rows = [dict(event='MEDIA_RANGE',data=dict(status=206)),state('fullscreenchange')]
            path.write_text('\n'.join(json.dumps(r) for r in rows)+'\n')
            proc = subprocess.Popen(['python3', str(ROOT/'tools/check-m291.py'), 'final', str(path)],
                                    stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
            time.sleep(.25)
            self.assertIsNone(proc.poll(), 'Must wait for passive seek event delivery')
            with path.open('a') as f:
                for event in ('seeking','seeked'): f.write(json.dumps(state(event))+'\n')
            out, err = proc.communicate(timeout=5)
            self.assertEqual(proc.returncode, 0, out+err)
            self.assertIn('seeked',out)

    def run_setup(self, fail_count):
        gate = (ROOT/'tools/emulator-m29-checks.sh').read_text()
        fn = gate[gate.index('setup_media() {'):gate.index('\nsetup_media\n')]
        with tempfile.TemporaryDirectory() as d:
            # No Android/real waits: execute actual setup function with mock device
            # and metadata command; track attempts in files (functions may be piped).
            script = r'''
set -euo pipefail
OUT="$1"; FAIL_COUNT="$2"; PKG=test; SCRIPT_DIR=test; LOG_PID=''
timeout() { echo "$*" >> "$OUT/device"; }
adb() { :; }
wait_log() { :; }
url_from_home() { echo navigate >> "$OUT/device"; }
key() { :; }
page_button() { echo play >> "$OUT/device"; }
python3() {
 if [ "${2:-}" = ready ]; then
  n=$(cat "$OUT/count" 2>/dev/null || echo 0); n=$((n+1)); echo "$n" > "$OUT/count"
  [ "$n" -gt "$FAIL_COUNT" ]
 else cat >/dev/null; echo M29_SETUP_RETRY; fi
}
''' + fn + '\nsetup_media\n'
            r = subprocess.run(['bash', '-c', script, 'test', d, str(fail_count)], capture_output=True, text=True, timeout=5)
            n = int((Path(d)/'count').read_text())
            calls = (Path(d)/'device').read_text()
            return r, n, calls

    def test_no_retry_when_metadata_ready(self):
        r, n, calls = self.run_setup(0)
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertEqual(n, 1)
        self.assertEqual(calls.count('navigate'), 1)
        self.assertNotIn('M29_SETUP_RETRY', r.stdout)

    def test_one_retry_can_recover_setup_only(self):
        r, n, calls = self.run_setup(1)
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertEqual(n, 2)
        self.assertEqual(calls.count('navigate'), 2)
        self.assertEqual(calls.count('play'), 2)
        self.assertEqual(r.stdout.count('M29_SETUP_RETRY'), 1)

    def test_second_metadata_failure_is_terminal(self):
        r, n, _ = self.run_setup(9)
        self.assertNotEqual(r.returncode, 0)
        self.assertEqual(n, 2)
        self.assertEqual(r.stdout.count('M29_SETUP_RETRY'), 1)

    def test_outcomes_outside_setup_loop_and_server_contract(self):
        gate = (ROOT/'tools/emulator-m29-checks.sh').read_text()
        fn = gate[gate.index('setup_media() {'):gate.index('\nsetup_media\n')]
        self.assertNotIn('action ok-', fn)
        self.assertNotIn('check-m29.py" outcome', fn)
        server = (ROOT/'harness/src/main/java/dev/tvbrowse/w0harness/web/LocalMediaServer.kt').read_text()
        for text in ('assets.openFd(', 'fd.createInputStream()', 'selection.headers()', 'MEDIA_RANGE', '"Range"'):
            self.assertIn(text, server)
        self.assertIn('noCompress += "mp4"', (ROOT/'harness/build.gradle.kts').read_text())
