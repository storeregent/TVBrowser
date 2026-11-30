"""Host-only checks for M2.4 log assertions and local emulator fixture."""
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]


class M24Test(unittest.TestCase):
    def test_native_log_checker_positive_and_negative_controls(self):
        spec = importlib.util.spec_from_file_location('m24_checker', ROOT/'tools/check-m24-log.py')
        checker = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(checker)
        rows = []
        for i, key in enumerate((23, 23, 66, 66)):
            rows.extend([('KEY_EVENT', {'keyCode': key, 'action': 'DOWN', 'repeat': 0}),
                         ('KEY_EVENT', {'keyCode': key, 'action': 'DOWN', 'repeat': 1}),
                         ('LONG_OK_DETECTED', {'keyCode': key, 'durationMs': 650, 'phase': 'held'}),
                         ('HUD_TOGGLED', {'visible': bool(i % 2), 'trigger': 'long_ok'}),
                         ('KEY_EVENT', {'keyCode': key, 'action': 'UP', 'repeat': 0})])
        click = ('CONSOLE', {'message': 'W0_M24_CLICK'})
        def encode(events):
            return '\n'.join(json.dumps({'event': e, 'data': d}) for e, d in events)
        with tempfile.TemporaryDirectory() as tmp:
            held, short = Path(tmp)/'held.txt', Path(tmp)/'short.txt'
            short.write_text(encode([click]))
            held.write_text(encode(rows))
            checker.check(held, short)
            late = rows[:2] + [rows[4]] + rows[2:4] + rows[5:]
            invalids = [late, rows + [click], rows + [('BACK_DISPATCH', {})], rows[:-1],
                        [r for r in rows if r[0] != 'KEY_EVENT'],
                        [(e, dict(d, durationMs=599) if e == 'LONG_OK_DETECTED' else d) for e, d in rows],
                        [(e, dict(d, visible=True) if e == 'HUD_TOGGLED' else d) for e, d in rows]]
            for invalid in invalids:
                held.write_text(encode(invalid))
                with self.assertRaises(AssertionError):
                    checker.check(held, short)
            held.write_text(encode(rows))
            short.write_text('Broadcast completed: result=0')
            with self.assertRaises(AssertionError):
                checker.check(held, short)

    def test_fixture_is_local_and_workflow_keeps_check_blocking(self):
        text = (ROOT/'harness/src/main/assets/m24-long-ok.html').read_text()
        self.assertIn('W0_M24_CLICK', text)
        self.assertIn("connect-src 'none'", text)
        self.assertNotIn('https://', text)
        workflow = (ROOT.parents[1]/'.github/workflows/w0-harness.yml').read_text()
        self.assertIn('tools/emulator-m24-checks.sh dev.tvbrowse.w0harness acceptance-out-m24) || exit 1', workflow)
        script = (ROOT/'tools/emulator-m24-checks.sh').read_text()
        self.assertIn('for KEY in 23 23 66 66', script)
        self.assertIn('input keyevent --longpress "$KEY"', script)
        self.assertIn('settings put secure long_press_timeout "$OLD_TIMEOUT"', script)


if __name__ == '__main__':
    unittest.main()
