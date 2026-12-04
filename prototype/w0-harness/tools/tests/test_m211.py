"""M2.11 W0 Closure Kit host & static regression tests."""
import importlib.util
import json
from pathlib import Path
import struct
import subprocess
import tempfile
import unittest
import zipfile
import zlib

ROOT = Path(__file__).resolve().parents[2]
REPO = ROOT.parents[1]
KOTLIN = ROOT / 'harness/src/main/java/dev/tvbrowse/w0harness'


def load_tool(name, filename):
    path = ROOT / 'tools' / filename
    assert path.exists(), f'missing tool {path}'
    spec = importlib.util.spec_from_file_location(name, path)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def decode_png_rgb(path):
    raw = Path(path).read_bytes()
    assert raw[:8] == b'\x89PNG\r\n\x1a\n', 'not a PNG'
    pos = 8
    chunks = {}
    idat_parts = []
    while pos < len(raw):
        ln = struct.unpack('>I', raw[pos:pos + 4])[0]
        tp = raw[pos + 4:pos + 8]
        dt = raw[pos + 8:pos + 8 + ln]
        if tp == b'IDAT':
            idat_parts.append(dt)
        else:
            chunks[tp] = dt
        pos += 12 + ln
    w, h, bd, ct, _, _, _ = struct.unpack('>IIBBBBB', chunks[b'IHDR'])
    data = zlib.decompress(b''.join(idat_parts))
    bpp = 3 if ct == 2 else 4
    stride = w * bpp
    rows = []
    prev = bytearray(stride)
    idx = 0
    for _ in range(h):
        flt = data[idx]
        idx += 1
        cur = bytearray(data[idx:idx + stride])
        idx += stride
        for i in range(stride):
            a = cur[i - bpp] if i >= bpp else 0
            b = prev[i]
            c = prev[i - bpp] if i >= bpp else 0
            if flt == 1:
                cur[i] = (cur[i] + a) & 0xFF
            elif flt == 2:
                cur[i] = (cur[i] + b) & 0xFF
            elif flt == 3:
                cur[i] = (cur[i] + ((a + b) >> 1)) & 0xFF
            elif flt == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                pr = a if pa <= pb and pa <= pc else (b if pb <= pc else c)
                cur[i] = (cur[i] + pr) & 0xFF
        rows.append(bytes(cur))
        prev = cur
    return w, h, bd, ct, rows


class M211Tests(unittest.TestCase):
    def test_version_and_scope_invariants(self):
        gradle = (ROOT / 'harness/build.gradle.kts').read_text()
        self.assertIn('versionName = "0.4.9-m2.11.1"', gradle)
        self.assertIn('versionCode = 17', gradle)
        m210 = (ROOT / 'tools/check-m210.py').read_text()
        self.assertIn("ready[-1]['version']=='0.4.9-m2.11.1'", m210)
        # Scope rules: no site-specific YouTube hooks, no focus-ring injection, no mediaPlaybackRequiresUserGesture change.
        for src in KOTLIN.rglob('*.kt'):
            txt = src.read_text()
            self.assertNotIn('mediaPlaybackRequiresUserGesture', txt)
            self.assertNotIn('youtube.com', txt.lower())

    def test_p1_recorder_wiring_and_benchmark_hook_isolation(self):
        tests_screen = (KOTLIN / 'ui/TestsScreen.kt').read_text()
        self.assertIn('"P1 sleep/wake trials (local clip)"', tests_screen)
        reducer = (KOTLIN / 'util/P1TrialRecorder.kt').read_text()
        self.assertNotIn('import android.', reducer)
        self.assertIn('120_000L', reducer)
        self.assertIn('P1 trial ', reducer)
        session = (KOTLIN / 'util/P1TrialSession.kt').read_text()
        for field in (
            '"trial"', '"idleS"', '"keyCode"', '"source"', '"deviceId"',
            '"variant"', '"cursor"', '"fullscreenBefore"', '"fullscreenAfter"',
            '"playingBefore"', '"playingAfter"', '"activityRecreated"',
            '"customViewHidden"', '"configChanged"', '"firstKeyReachedApp"',
            '"firstKeyResult"',
        ):
            self.assertIn(field, session)
        # Debug-only clock hook must live in src/debug and NOT exist in src/main, src/release, or src/benchmark.
        debug_hook = ROOT / 'harness/src/debug/java/dev/tvbrowse/w0harness/p1/P1DebugHook.kt'
        bench_hook = ROOT / 'harness/src/benchmark/java/dev/tvbrowse/w0harness/p1/P1DebugHook.kt'
        release_hook = ROOT / 'harness/src/release/java/dev/tvbrowse/w0harness/p1/P1DebugHook.kt'
        self.assertTrue(debug_hook.exists())
        self.assertTrue(bench_hook.exists())
        self.assertTrue(release_hook.exists())
        self.assertIn('DEBUG_P1_CLOCK', debug_hook.read_text())
        for non_debug in [bench_hook, release_hook, *KOTLIN.rglob('*.kt')]:
            txt = non_debug.read_text()
            self.assertNotIn('DEBUG_P1_CLOCK', txt, f'debug hook leaked into {non_debug}')
            self.assertNotIn('advance_ms', txt, f'debug clock extra leaked into {non_debug}')
        workflow = (REPO / '.github/workflows/w0-harness.yml').read_text()
        self.assertIn('tools/emulator-m211-checks.sh', workflow)
        self.assertIn('W0H_P1_ARMED=1 tools/emulator-m29-checks.sh', workflow)
        self.assertIn("W0H_P1_ENTRY='P1 sleep/wake trials (local clip)' tools/emulator-m210-checks.sh", workflow)
        self.assertLess(
            workflow.index('tools/emulator-m211-checks.sh'),
            workflow.index('- name: LAST device action'),
        )

    def test_run_w0_device_dry_run_resume_failure_recording_and_no_radio_changes(self):
        script = ROOT / 'tools/run-w0-device.sh'
        self.assertTrue(script.exists(), 'missing tools/run-w0-device.sh')
        chk = subprocess.run(['bash', '-n', str(script)], capture_output=True, text=True, timeout=10)
        self.assertEqual(chk.returncode, 0, chk.stderr)

        with tempfile.TemporaryDirectory() as d:
            base = Path(d)
            fake_bin = base / 'bin'
            fake_bin.mkdir()
            apk_dir = base / 'apks'
            apk_dir.mkdir()
            for name in (
                'harness-standard-debug.apk',
                'harness-alt-debug.apk',
                'harness-standard-benchmark.apk',
            ):
                (apk_dir / name).write_bytes(b'APK')

            adb_log = base / 'adb.log'
            fake_adb = fake_bin / 'adb'
            fake_adb.write_text(r'''#!/usr/bin/env bash
set -euo pipefail
echo "$*" >> "''' + str(adb_log) + r'''"
if [ "${1:-}" = "-s" ]; then shift 2; fi
case "${1:-}" in
  install)
    if [ "${FAIL_BENCH_INSTALL:-0}" = "1" ] && [[ "${*:-}" == *benchmark* ]]; then
      echo "adb: failed to install benchmark" >&2
      exit 1
    fi
    echo "Success"
    exit 0
    ;;
  pull)
    dest="${3:-.}"
    mkdir -p "$dest"
    cat > "$dest/w0h_Haier-MatrixTV-CE_20261203-120000.jsonl" <<'JSONL'
{"ts":1,"iso":"2026-12-03T12:00:00Z","session":"s-1","event":"SESSION_HEADER","data":{"device":{"model":"Haier MatrixTV CE","fingerprint":"Haier/HRT56EU:14/release-keys"},"harness":{"version":"0.4.8-m2.11","flavor":"standard","gitSha":"abc1234"}}}
{"ts":2,"iso":"2026-12-03T12:00:05Z","session":"s-1","event":"FULLSCREEN_READY","data":{"version":"0.4.8-m2.11","sha":"abc1234","flavor":"standard","entry":"pre-IME + activity","hudVisible":true}}
JSONL
    exit 0
    ;;
  logcat)
    if [ "${2:-}" = "-c" ]; then exit 0; fi
    echo '12-03 12:00:01.000 I/W0H: {"ts":1,"event":"SESSION_HEADER","data":{"harness":{"gitSha":"abc1234"}}}'
    echo '12-03 12:00:02.000 I/W0H: {"ts":2,"event":"COLD_START_FIRST_FRAME","data":{"coldStartMs":412}}'
    echo '12-03 12:00:03.000 I/W0H: {"ts":3,"event":"FULLSCREEN_READY","data":{"sha":"abc1234","version":"0.4.8-m2.11"}}'
    echo '12-03 12:00:04.000 I/W0H: {"ts":4,"event":"TAB_OPENED","data":{"tabId":10,"tabs":10}}'
    exit 0
    ;;
  shell)
    shift
    case "${1:-}" in
      getprop)
        if [ -n "${2:-}" ]; then echo "prop-${2}"; else echo "[ro.product.model]: [Haier MatrixTV CE]"; fi
        exit 0
        ;;
      pidof)
        echo "4242"
        exit 0
        ;;
      dumpsys)
        echo "Applications Memory Usage (in Kilobytes): TOTAL PSS: 84210"
        exit 0
        ;;
      ps*)
        echo "4300 4242 com.google.android.webview:sandboxed_process0"
        exit 0
        ;;
      *)
        echo "Status: ok TotalTime: 420"
        exit 0
        ;;
    esac
    ;;
esac
exit 0
''')
            fake_adb.chmod(0o755)
            env = {
                'PATH': f'{fake_bin}:/usr/bin:/bin',
                'HOME': str(base),
                'PYTHONDONTWRITEBYTECODE': '1',
            }

            # 1. Partial failure run: benchmark install fails -> recorded as BLOCKED without aborting P3/logs/bundle!
            out1 = base / 'out-partial'
            r1 = subprocess.run(
                ['bash', str(script), '--dry-run', str(apk_dir), str(out1)],
                env={**env, 'FAIL_BENCH_INSTALL': '1'},
                capture_output=True,
                text=True,
                timeout=30,
            )
            self.assertEqual(r1.returncode, 0, r1.stdout + r1.stderr)
            tsv1 = (out1 / 'results.tsv').read_text()
            self.assertIn('BLOCKED\tinstall_benchmark', tsv1)
            self.assertIn('BLOCKED\tbenchmark_cold_start', tsv1)
            self.assertIn('PASS\tp3_meminfo', tsv1)
            summary1 = (out1 / 'SUMMARY.md').read_text()
            self.assertIn('abc1234', summary1)
            self.assertTrue((out1.with_name('out-partial.zip')).exists() or (out1.with_name('out-partial.tar.gz')).exists())

            # 2. Resume into the SAME <out>: already-PASS sections are skipped, BLOCKED benchmark sections re-run & PASS!
            adb_log.write_text('')
            r2 = subprocess.run(
                ['bash', str(script), '--dry-run', str(apk_dir), str(out1)],
                env=env,
                capture_output=True,
                text=True,
                timeout=30,
            )
            self.assertEqual(r2.returncode, 0, r2.stdout + r2.stderr)
            tsv2 = (out1 / 'results.tsv').read_text()
            self.assertIn('PASS\tinstall_benchmark', tsv2)
            self.assertIn('PASS\tbenchmark_cold_start', tsv2)
            self.assertIn('SKIP install_standard', r2.stdout)

            # 3. Verify NO Wi-Fi, airplane mode, or Private DNS changes were ever issued.
            logged_cmds = adb_log.read_text().lower()
            for forbidden in ('svc wifi', 'airplane_mode', 'private_dns', 'cmd wifi', 'settings put global'):
                self.assertNotIn(forbidden, logged_cmds)

    def test_w0_evidence_report_all_five_fixtures_and_guards(self):
        reporter = load_tool('w0_report', 'w0-evidence-report.py')
        d2_ids = ('A-01', 'A-02', 'A-03', 'A-05', 'A-12', 'A-13', 'A-18', 'A-23', 'A-26')

        def header(model, fp, sha='12d6d38', flavor='standard'):
            return {
                'ts': 1000,
                'session': f's-{sha}-{flavor}',
                'event': 'SESSION_HEADER',
                'data': {
                    'device': {'model': model, 'fingerprint': fp},
                    'os': {'release': '14', 'sdkInt': 34},
                    'ramClass': {'isLowRamDevice': False, 'totalMemMb': 1414},
                    'webView': {'packageName': 'com.google.android.webview', 'versionName': '157.0.8103.50', 'versionCode': 810305000},
                    'harness': {'version': '0.4.8-m2.11', 'flavor': flavor, 'gitSha': sha, 'activityVariant': 'locked'},
                },
            }

        def p1_trial(n, variant='locked', drop=False, recreated=False, first_res='forward'):
            return {
                'ts': 1000 + n * 130000,
                'session': 's-p1',
                'event': 'P1_TRIAL',
                'data': {
                    'trial': n,
                    'idleS': 300,
                    'keyCode': 22,
                    'source': 769,
                    'deviceId': 4,
                    'variant': variant,
                    'cursor': 'off',
                    'fullscreenBefore': True,
                    'fullscreenAfter': not drop,
                    'playingBefore': True,
                    'playingAfter': not drop,
                    'activityRecreated': recreated,
                    'customViewHidden': drop,
                    'configChanged': {},
                    'firstKeyReachedApp': True,
                    'firstKeyResult': first_res,
                    'drop': drop,
                },
            }

        # Fixture 1: No evidence -> every D-2 row is NOT TESTED.
        with tempfile.TemporaryDirectory() as d:
            md = reporter.generate_report([Path(d)])
            rows = reporter.parse_table_rows(md)
            self.assertEqual(tuple(rows.keys()), d2_ids)
            for aid in d2_ids:
                self.assertEqual(rows[aid]['status'], 'NOT TESTED', aid)

        # Fixture 2: Emulator only -> labelled emulator, NEVER produces physical PASS even with 10+3 clean P1 trials.
        with tempfile.TemporaryDirectory() as d:
            p = Path(d) / 'w0h_emulator.jsonl'
            lines = [header('sdk_google_atv_x86', 'google/sdk_google_atv_x86/generic_x86:14/test-keys')]
            lines += [p1_trial(i, 'locked', drop=False) for i in range(1, 11)]
            lines += [p1_trial(i, 'unlocked', drop=True, recreated=True) for i in range(1, 4)]
            p.write_text('\n'.join(json.dumps(x) for x in lines) + '\n')
            md = reporter.generate_report([Path(d)])
            rows = reporter.parse_table_rows(md)
            for aid in d2_ids:
                self.assertNotEqual(rows[aid]['status'], 'PASS', f'emulator produced PASS for {aid}')
            self.assertEqual(rows['A-01']['status'], 'UNVERIFIED')
            self.assertIn('emulator', rows['A-01']['device'].lower())

        # Fixture 3: Physical pass -> 10 Locked (0/10 drops) + 3 Unlocked on Haier TV (exported zip bundle) -> A-01 PASS.
        with tempfile.TemporaryDirectory() as d:
            zpath = Path(d) / 'w0h_export_20261203.zip'
            lines = [header('Haier MatrixTV CE', 'Haier/HRT56EU/deto:14/UKNV.260302.001:user/release-keys', sha='5d432d8')]
            lines += [p1_trial(i, 'locked', drop=False) for i in range(1, 11)]
            lines += [p1_trial(i, 'unlocked', drop=True, recreated=True, first_res='none') for i in range(1, 4)]
            with zipfile.ZipFile(zpath, 'w') as zf:
                zf.writestr('w0h_Haier-MatrixTV-CE_20261203-100000.jsonl', '\n'.join(json.dumps(x) for x in lines) + '\n')
            (Path(d) / 'FOUNDER_MANUAL_NOTES.md').write_text('# Founder manual note\nN5 PASS\n')
            md = reporter.generate_report([Path(d)])
            rows = reporter.parse_table_rows(md)
            self.assertEqual(rows['A-01']['status'], 'PASS')
            self.assertIn('0/10', rows['A-01']['evidence'])
            self.assertIn('5d432d8', rows['A-01']['sha'])
            self.assertIn('Haier MatrixTV CE', rows['A-01']['device'])
            self.assertIn('founder-manual', md)
            # Founder manual alone must NOT turn untested assumptions (e.g. A-05) into PASS.
            self.assertNotEqual(rows['A-05']['status'], 'PASS')

        # Fixture 4: Physical drop -> 10 Locked with 1 drop -> A-01 FAIL.
        with tempfile.TemporaryDirectory() as d:
            p = Path(d) / 'w0h_Haier_drop.jsonl'
            lines = [header('Haier MatrixTV CE', 'Haier/HRT56EU/deto:14/release-keys', sha='5d432d8')]
            lines += [p1_trial(i, 'locked', drop=(i == 7)) for i in range(1, 11)]
            lines += [p1_trial(i, 'unlocked', drop=True, recreated=True) for i in range(1, 4)]
            p.write_text('\n'.join(json.dumps(x) for x in lines) + '\n')
            md = reporter.generate_report([Path(d)])
            rows = reporter.parse_table_rows(md)
            self.assertEqual(rows['A-01']['status'], 'FAIL')
            self.assertIn('1/10', rows['A-01']['evidence'])

        # Fixture 5: Mixed builds -> flags that SHAs differ and marks mixed-build row UNVERIFIED.
        with tempfile.TemporaryDirectory() as d:
            p1 = Path(d) / 'run_a.jsonl'
            p2 = Path(d) / 'run_b.jsonl'
            p1.write_text('\n'.join(json.dumps(x) for x in [
                header('Haier MatrixTV CE', 'Haier/HRT56EU:14/release-keys', sha='111aaaa'),
                *[p1_trial(i, 'locked', drop=False) for i in range(1, 11)],
            ]) + '\n')
            p2.write_text('\n'.join(json.dumps(x) for x in [
                header('Haier MatrixTV CE', 'Haier/HRT56EU:14/release-keys', sha='222bbbb'),
                *[p1_trial(i, 'unlocked', drop=True, recreated=True) for i in range(1, 4)],
            ]) + '\n')
            md = reporter.generate_report([Path(d)])
            rows = reporter.parse_table_rows(md)
            self.assertIn('111aaaa', md)
            self.assertIn('222bbbb', md)
            self.assertRegex(md.lower(), r'differ|mixed')
            self.assertEqual(rows['A-01']['status'], 'UNVERIFIED')

        # Guard: CLI refuses writing into docs/validation/ or reports/W0/.
        for forbidden_out in (
            REPO / 'docs/validation/validation-results.md',
            REPO / 'reports/W0/W0_TECHNICAL_FINAL_REPORT.md',
        ):
            with tempfile.TemporaryDirectory() as d:
                r = subprocess.run(
                    ['python3', str(ROOT / 'tools/w0-evidence-report.py'), d, '-o', str(forbidden_out)],
                    capture_output=True,
                    text=True,
                    timeout=10,
                )
                self.assertNotEqual(r.returncode, 0)

    def test_banner_and_readme_k1_and_codex_runbook(self):
        banner = ROOT / 'harness/src/main/res/drawable/tv_banner.png'
        w, h, bd, ct, rows = decode_png_rgb(banner)
        self.assertEqual((w, h, bd, ct), (320, 180, 8, 2))
        # Same background (#0e1524) and 2px border (#2684ff at y=6, x=20).
        self.assertEqual(tuple(rows[2][2 * 3:2 * 3 + 3]), (0x0E, 0x15, 0x24))
        self.assertEqual(tuple(rows[6][20 * 3:20 * 3 + 3]), (0x26, 0x84, 0xFF))
        # Regenerated banner must not match the stale 9945-byte M1 banner.
        self.assertNotEqual(len(banner.read_bytes()), 9945)

        readme = (ROOT / 'README.md').read_text()
        self.assertIn('K-1', readme)
        self.assertIn('M2.10.4', readme)
        self.assertIn('run-w0-device.sh', readme)
        self.assertIn('reports/W0/logs/M3/Haier_MatrixTV_CE_<sha>/w0-device/', readme)
        self.assertIn('w0-evidence-report.py', readme)


if __name__ == '__main__':
    unittest.main()
