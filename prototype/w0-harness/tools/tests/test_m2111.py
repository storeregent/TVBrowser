"""M2.11.1 regression tests: F1 (P1 persistence + report integrity), F2 (unlocked drops), F3 (CI infra)."""
import importlib.util
import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
REPO = ROOT.parents[1]
KOTLIN = ROOT / 'harness/src/main/java/dev/tvbrowse/w0harness'
WORKFLOW = REPO / '.github/workflows/w0-harness.yml'
GUARD = ROOT / 'tools/ci-adb-guard.sh'

HAIER_FP = 'Haier/HRT56EU/deto:14/UKNV.260302.001:user/release-keys'


def load_report():
    spec = importlib.util.spec_from_file_location('w0_report_m2111', ROOT / 'tools/w0-evidence-report.py')
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def header(session, sha='5d432d8', ts=1000):
    return {
        'ts': ts, 'session': session, 'event': 'SESSION_HEADER',
        'data': {
            'device': {'model': 'Haier MatrixTV CE', 'fingerprint': HAIER_FP},
            'harness': {'version': '0.4.9-m2.11.1', 'flavor': 'standard', 'gitSha': sha},
        },
    }


def armed(variant, session, ts):
    return {'ts': ts, 'session': session, 'event': 'P1_ARMED', 'data': {'variant': variant, 'cursor': 'off'}}


def trial(n, variant, session, ts, drop=False):
    return {
        'ts': ts, 'session': session, 'event': 'P1_TRIAL',
        'data': {
            'trial': n, 'idleS': 300, 'keyCode': 22, 'source': 769, 'deviceId': 4,
            'variant': variant, 'cursor': 'off',
            'fullscreenBefore': True, 'fullscreenAfter': not drop,
            'playingBefore': True, 'playingAfter': not drop,
            'activityRecreated': drop, 'customViewHidden': False, 'configChanged': {},
            'firstKeyReachedApp': True, 'firstKeyResult': 'none' if drop else 'forward',
            'drop': drop, 'drops': 0, 'dropReasons': ['activity_recreated'] if drop else [],
        },
    }


def restart_drop(n, variant, session, ts, previous):
    """Exactly what P1TrialSession logs on a cold start while armed."""
    return {
        'ts': ts, 'session': session, 'event': 'P1_TRIAL',
        'data': {
            'trial': n, 'idleS': None, 'keyCode': None, 'source': None, 'deviceId': None,
            'variant': variant, 'cursor': 'off',
            'fullscreenBefore': None, 'fullscreenAfter': False,
            'playingBefore': None, 'playingAfter': False,
            'activityRecreated': True, 'customViewHidden': None, 'configChanged': {},
            'firstKeyReachedApp': None, 'firstKeyResult': None,
            'drop': True, 'drops': 1, 'dropReasons': ['process_restarted'], 'previousSession': previous,
        },
    }


def clean_series(session='s-a', unlocked_drops=0):
    rows = [header(session), armed('locked', session, 1500)]
    rows += [trial(i, 'locked', session, 2000 + i * 130000) for i in range(1, 11)]
    rows.append(armed('unlocked', session, 3_000_000))
    rows += [trial(i, 'unlocked', session, 3_000_000 + i * 130000, drop=(i <= unlocked_drops)) for i in range(1, 4)]
    return rows


def a01(report, rows):
    with tempfile.TemporaryDirectory() as d:
        (Path(d) / 'w0h_Haier.jsonl').write_text('\n'.join(json.dumps(r) for r in rows) + '\n')
        return report.parse_table_rows(report.generate_report([Path(d)]))['A-01']


class M2111Tests(unittest.TestCase):
    def test_version_bump(self):
        gradle = (ROOT / 'harness/build.gradle.kts').read_text()
        self.assertIn('versionName = "0.4.9-m2.11.1"', gradle)
        self.assertIn('versionCode = 17', gradle)
        self.assertIn("ready[-1]['version']=='0.4.9-m2.11.1'", (ROOT / 'tools/check-m210.py').read_text())

    # ---------------- F2 ----------------
    def test_f2_a01_summary_shows_unlocked_drops(self):
        report = load_report()
        row = a01(report, clean_series())
        self.assertEqual(row['status'], 'PASS', row)
        self.assertIn('0/10 locked drops', row['evidence'])
        self.assertIn('0/3 unlocked drops', row['evidence'])
        row = a01(report, clean_series(unlocked_drops=3))
        self.assertIn('3/3 unlocked drops', row['evidence'])

    # ---------------- F1 report ----------------
    def test_f1_rearm_same_variant_is_unverified(self):
        report = load_report()
        rows = clean_series()
        rows.insert(7, armed('locked', 's-a', 2000 + 6 * 130000 + 1))  # re-arm after locked trial 6
        row = a01(report, rows)
        self.assertEqual(row['status'], 'UNVERIFIED', row)
        self.assertIn('2 P1_ARMED for variant locked', row['evidence'])

    def test_f1_session_change_after_arm_is_unverified(self):
        report = load_report()
        rows = [header('s-a'), armed('locked', 's-a', 1500)]
        rows += [trial(i, 'locked', 's-a', 2000 + i * 130000) for i in range(1, 6)]
        rows.append(header('s-b', ts=900_000))
        rows += [trial(i, 'locked', 's-b', 2000 + i * 130000) for i in range(6, 11)]
        rows.append(armed('unlocked', 's-b', 3_000_000))
        rows += [trial(i, 'unlocked', 's-b', 3_000_000 + i * 130000) for i in range(1, 4)]
        row = a01(report, rows)
        self.assertEqual(row['status'], 'UNVERIFIED', row)
        self.assertIn('session change after P1_ARMED', row['evidence'])
        self.assertIn('s-a -> s-b', row['evidence'])

    def test_f1_process_restarted_drop_is_counted_and_fails(self):
        report = load_report()
        rows = [header('s-a'), armed('locked', 's-a', 1500)]
        rows += [trial(i, 'locked', 's-a', 2000 + i * 130000) for i in range(1, 6)]
        rows.append(header('s-b', ts=900_000))
        rows.append(restart_drop(6, 'locked', 's-b', 900_001, previous='s-a'))
        rows += [trial(i, 'locked', 's-b', 2000 + i * 130000) for i in range(7, 11)]
        rows.append(armed('unlocked', 's-b', 3_000_000))
        rows += [trial(i, 'unlocked', 's-b', 3_000_000 + i * 130000) for i in range(1, 4)]
        row = a01(report, rows)
        self.assertEqual(row['status'], 'FAIL', row)
        self.assertIn('1/10 locked drops', row['evidence'])
        self.assertIn('process_restarted', row['evidence'])

    # ---------------- F1 app wiring (static; behaviour is in P1TrialPersistenceTest) ----------------
    def test_f1_recorder_persists_and_cold_start_logs_process_restarted(self):
        reducer = (KOTLIN / 'util/P1TrialRecorder.kt').read_text()
        self.assertNotIn('import android.', reducer)
        for token in ('DROP_PROCESS_RESTARTED = "process_restarted"', 'fun restoreAfterProcessStart(',
                      'fun toPersisted(', 'fun armOrResume(', 'fun disarm('):
            self.assertIn(token, reducer)
        session = (KOTLIN / 'util/P1TrialSession.kt').read_text()
        for token in ('getSharedPreferences("w0_p1"', 'LogIo.execute', '.commit()', '"P1_RESUMED"',
                      '"P1_DISARMED"', '"previousSession"', 'armOrResume(', 'restoreAfterProcessStart('):
            self.assertIn(token, session)
        app = (KOTLIN / 'HarnessApplication.kt').read_text()
        restore = app.index('p1Session.restoreAfterProcessStart(')
        self.assertLess(app.index('SessionLog.init('), restore, 'restore must log into the new session')
        end = app.index('"SESSION_END"')
        self.assertIn('p1Session.disarm(', app[end:end + 400], 'clean exit must disarm (no false restart drop)')

    def test_f1_emulator_gate_force_stops_while_armed_and_verifies_restart_drop(self):
        script = (ROOT / 'tools/emulator-m211-checks.sh').read_text()
        verify_trial = script.index('check-m211.py" verify-trial')
        stop = script.index('am force-stop "$PKG"', verify_trial)
        self.assertLess(stop, script.index('check-m211.py" verify-restart'))

        def line(session, event, data):
            return f'12-04 10:00:00.000 I/W0H ( 1): ' + json.dumps({'ts': 1, 'session': session, 'event': event, 'data': data})

        ok_trial = {'trial': 1, 'drop': False, 'drops': 0, 'dropReasons': [], 'variant': 'locked'}
        restart = {'trial': 2, 'drop': True, 'drops': 1, 'dropReasons': ['process_restarted'],
                   'variant': 'locked', 'previousSession': 's-a'}
        cases = {
            'good': ([line('s-a', 'P1_TRIAL', ok_trial), line('s-b', 'P1_TRIAL', restart)], 0),
            'missing': ([line('s-a', 'P1_TRIAL', ok_trial)], 1),
            'same_session': ([line('s-a', 'P1_TRIAL', ok_trial), line('s-a', 'P1_TRIAL', restart)], 1),
            'wrong_previous': ([line('s-a', 'P1_TRIAL', ok_trial),
                                line('s-b', 'P1_TRIAL', {**restart, 'previousSession': 's-z'})], 1),
            'not_counted': ([line('s-a', 'P1_TRIAL', ok_trial),
                             line('s-b', 'P1_TRIAL', {**restart, 'drops': 0})], 1),
        }
        for name, (lines, want) in cases.items():
            with tempfile.TemporaryDirectory() as d:
                nav = Path(d) / 'navigation.txt'
                nav.write_text('\n'.join(lines) + '\n')
                r = subprocess.run(['python3', str(ROOT / 'tools/check-m211.py'), 'verify-restart', str(nav)],
                                   capture_output=True, text=True, timeout=10)
                self.assertEqual(r.returncode != 0, bool(want), (name, r.stdout, r.stderr))

    # ---------------- F3 workflow ----------------
    def test_f3_m211_runs_on_its_own_boot_with_adb_guard(self):
        wf = WORKFLOW.read_text()
        m29 = wf.index('- name: M2.9 blocking fullscreen media OUTCOMES')
        m211 = wf.index('- name: M2.11 blocking P1 trial gate + armed M2.9/M2.10 reruns')
        last = wf.index('- name: LAST device action')
        self.assertLess(m29, m211)
        self.assertLess(m211, last)
        m29_step, m211_step = wf[m29:m211], wf[m211:last]
        for moved in ('emulator-m211-checks.sh', 'W0H_P1_ARMED=1', 'W0H_P1_ENTRY='):
            self.assertNotIn(moved, m29_step)
            self.assertIn(moved, m211_step)
        self.assertIn('uses: reactivecircus/android-emulator-runner@v2', m211_step)
        self.assertIn('timeout-minutes: 15', m211_step)
        self.assertNotIn('continue-on-error', m211_step)
        self.assertIn("steps.blocking.outcome == 'success'", m211_step)
        self.assertIn('id: blocking', wf[:m29])
        for step in (m29_step, m211_step):
            suite_lines = [l for l in step.splitlines() if 'tools/emulator-m2' in l]
            self.assertTrue(suite_lines)
            for line in suite_lines:
                self.assertIn('tools/ci-adb-guard.sh ', line)
        self.assertEqual(m211_step.count('check-m211.py verify-armed'), 2)
        report = wf[wf.index('- name: Report check failures'):wf.index('- name: Publish check summary')]
        self.assertIn('acceptance-out-infra/BLOCKED.md', report)
        self.assertIn('acceptance-out-infra', wf[wf.index('- name: Publish check summary'):])
        self.assertIn('prototype/w0-harness/acceptance-out-infra/', wf)
        for retry in ('retry', 'nick-fields', 'continue-on-error: true\n        timeout-minutes: 15'):
            self.assertNotIn(retry, m211_step)

    # ---------------- F3 guard behaviour ----------------
    def _guard(self, state_out, state_rc, cmd_rc):
        tmp = Path(tempfile.mkdtemp())
        bin_dir = tmp / 'bin'
        bin_dir.mkdir()
        (bin_dir / 'adb').write_text(f'#!/bin/sh\necho "{state_out}"\nexit {state_rc}\n')
        (bin_dir / 'pgrep').write_text('#!/bin/sh\necho "4242 /opt/sdk/emulator/qemu/linux-x86_64/qemu-system-x86_64 -avd tv34"\n')
        (bin_dir / 'free').write_text('#!/bin/sh\necho "              total used free"\necho "Mem:  15990 14100 220"\n')
        suite = tmp / 'suite.sh'
        suite.write_text(f'#!/bin/sh\necho run >> "{tmp}/runs"\nexit {cmd_rc}\n')
        for f in (*bin_dir.iterdir(), suite):
            f.chmod(0o755)
        env = {**os.environ, 'PATH': f'{bin_dir}:{os.environ["PATH"]}', 'W0H_INFRA_OUT': str(tmp / 'infra')}
        r = subprocess.run([str(GUARD), 'M2.11', str(suite)], capture_output=True, text=True, env=env, timeout=30)
        runs = (tmp / 'runs').read_text().count('run') if (tmp / 'runs').exists() else 0
        blocked = tmp / 'infra/BLOCKED.md'
        return r, runs, (blocked.read_text() if blocked.exists() else '')

    def test_f3_guard_classifies_adb_loss_as_blocked_infra_without_retry_or_masking(self):
        self.assertTrue(os.access(GUARD, os.X_OK))
        r, runs, blocked = self._guard("error: device offline", 1, 3)
        self.assertEqual(r.returncode, 3, 'guard must not mask the failure')
        self.assertEqual(runs, 1, 'guard must never retry')
        self.assertIn('::error title=BLOCKED (infra)::M2.11 rc=3', r.stdout)
        self.assertIn('adb get-state: error: device offline', r.stdout)
        self.assertIn('emulator process: 4242 /opt/sdk/emulator/qemu', r.stdout)
        self.assertIn('free -m:', r.stdout)
        self.assertIn('Mem: 15990 14100 220', r.stdout)
        self.assertIn('**BLOCKED (infra)** M2.11 rc=3', blocked)

    def test_f3_guard_keeps_real_check_failure_as_fail(self):
        r, runs, blocked = self._guard('device', 0, 1)
        self.assertEqual((r.returncode, runs, blocked), (1, 1, ''))
        self.assertNotIn('BLOCKED', r.stdout)
        self.assertIn('M2.11 rc=1 with adb healthy', r.stdout)

    def test_f3_guard_passes_success_through_silently(self):
        r, runs, blocked = self._guard('device', 0, 0)
        self.assertEqual((r.returncode, runs, blocked, r.stdout), (0, 1, '', ''))

    def test_readme_documents_m2111(self):
        readme = (ROOT / 'README.md').read_text()
        section = readme[readme.index('### M2.11.1'):]
        for token in ('0.4.9-m2.11.1', 'process_restarted', 'P1_RESUMED', 'P1_DISARMED',
                      'UNVERIFIED', 'unlocked drops', 'BLOCKED (infra)', 'ci-adb-guard.sh'):
            self.assertIn(token, section)


if __name__ == '__main__':
    unittest.main()
