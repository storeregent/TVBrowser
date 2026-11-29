"""Host/static regressions only; these do not validate Android device behavior."""
import os
from pathlib import Path
import re
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
REPO = ROOT.parents[1]
MAIN = (ROOT / "tools/emulator-m2-checks.sh").read_text()
WORKFLOW = (REPO / ".github/workflows/w0-harness.yml").read_text()


class ReceiverPermissionCheck(unittest.TestCase):
    def test_single_permission_overload_is_unconditional_on_all_supported_apis(self):
        source = (ROOT / "harness/src/main/java/dev/tvbrowse/w0harness/BrowserActivityBase.kt").read_text()
        self.assertIn('private val hookReceiverPermission = "android.permission.DUMP"', source)
        body = source.split("private fun registerHookReceiver() {", 1)[1].split("private fun adbExtrasMap", 1)[0]
        # Pin the complete small body, not just the presence of a safe call next
        # to an unsafe API-33 branch. Comments/whitespace may change freely.
        body = re.sub(r"//[^\n]*", "", body)
        body = re.sub(r"\s+", " ", body).strip()
        self.assertEqual(
            "val filter = IntentFilter(AdbExtras.BROADCAST_ACTION) "
            "val flags = if (Build.VERSION.SDK_INT >= 33) Context.RECEIVER_EXPORTED else 0 "
            "registerReceiver(hookReceiver, filter, hookReceiverPermission, null, flags) }",
            body,
        )
        self.assertIn("minSdk = 26", (ROOT / "harness/build.gradle.kts").read_text())


class BuildSummaryCheck(unittest.TestCase):
    def test_real_grep_pipeline_ignores_only_successful_mapping_tasks(self):
        pipeline = next(line.strip() for line in WORKFLOW.splitlines()
                        if 'grep -E "^> .*(error|failed|Failed|Error)"' in line)
        ignored = ["> Task :harness:reportStandardBenchmarkComposeMappingErrors"]
        ignored += [ignored[0] + " " + suffix for suffix in
                    ("UP-TO-DATE", "FROM-CACHE", "SKIPPED", "NO-SOURCE")]
        retained = ["> Task :harness:reportAltBenchmarkComposeMappingErrors FAILED",
                    "> Execution failed for task ':harness:example'.",
                    "> Kotlin Error: broken source"]
        with tempfile.TemporaryDirectory() as tmp:
            log = Path(tmp) / "gradle-output.log"
            log.write_text("\n".join(ignored + retained) + "\n")
            result = subprocess.run(["bash", "-c", pipeline],
                                    env={**os.environ, "LOG": str(log)},
                                    capture_output=True, text=True, check=True)
        self.assertEqual(retained, result.stdout.splitlines())


class SummaryGateCheck(unittest.TestCase):
    def run_gate(self, bad_check=None, missing_video=False, r2="0"):
        line = next(line for line in WORKFLOW.splitlines() if "cd prototype/w0-harness && {" in line)
        gate = "AF=" + line.split("; AF=", 1)[1].rsplit("; }", 1)[0]
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "acceptance-out").mkdir()
            (root / "acceptance-out/SUMMARY.md").write_text("- [x] A blocking\n" * 18)
            ids = ("B1", "B2a", "B2b", "B3a", "B3b", "B4a", "B4b", "B4c", "B5a",
                   "B5b", "B6a", "B6b", "B6c", "B7a", "B7b", "B7c", "B8a", "B8b")
            rows = [f"- [ ] **FAIL** {i}" if i == bad_check else f"- [x] {i}" for i in ids]
            if not missing_video:
                rows += ["- [ ] **ADVISORY** B8c FAIL", "- [ ] **ADVISORY** B8d TIMEOUT"]
            (root / "acceptance-out-m2").mkdir()
            (root / "acceptance-out-m2/SUMMARY.md").write_text("\n".join(rows) + "\n")
            return subprocess.run(["bash", "-c", gate], cwd=root,
                                  env={**os.environ, "R1": "0", "R2": r2, "R3": "0"},
                                  capture_output=True, text=True).returncode

    def test_only_video_fail_timeout_is_advisory(self):
        self.assertEqual(0, self.run_gate())
        for bad in ("B7c", "B8a", "B8b"):
            with self.subTest(bad=bad):
                self.assertNotEqual(0, self.run_gate(bad_check=bad))
        self.assertNotEqual(0, self.run_gate(missing_video=True))
        self.assertNotEqual(0, self.run_gate(r2="124"))


class VideoIsolationCheck(unittest.TestCase):
    def run_probe(self, mode, blocking_rc=0):
        """Run the actual parent block + actual child with only adb/time mocked.

        Shortening the outer timeout in the mock executable lets timeout paths
        run on a host in seconds; the checked-in parent remains fixed at 90 s.
        """
        fragment = MAIN.split("# ================================================================ B8c/d:", 1)[1]
        fragment = fragment[fragment.index("\n"):].split(
            "# ================================================================ evidence bundle", 1)[0]
        functions = MAIN[MAIN.index('note() {'):MAIN.index('shot() {')]
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            out = root / "out"
            out.mkdir()
            # Stale PASS files must be removed by the parent, never reused.
            for name in ("b8c", "b8d"):
                (out / f"{name}-status.txt").write_text("PASS\n")
            (root / "emulator-video-checks.sh").write_text(
                (ROOT / "tools/emulator-video-checks.sh").read_text())
            (root / "emulator-video-checks.sh").chmod(0o755)
            (root / "sleep").write_text("#!/bin/sh\nexit 0\n")
            (root / "sleep").chmod(0o755)
            (root / "timeout").write_text(
                '#!/bin/bash\n[ "$1" = "--kill-after=5s" ] && [ "$2" = "90s" ] || exit 2\n'
                'shift 2\nexec /usr/bin/timeout --kill-after=0.5s 5s "$@"\n')
            (root / "timeout").chmod(0o755)
            (root / "adb").write_text('''#!/usr/bin/env python3
import os, sys, time
from pathlib import Path
root = Path(os.environ['OUT'])
a = sys.argv[1:]
mode = os.environ['MODE']
with (root/'calls').open('a') as f: f.write(' '.join(a)+'\\n')
if (mode == 'timeout' and a[:3] == ['shell','am','broadcast']) or (
        mode == 'partial_timeout' and a == ['shell','input','keyevent','4']):
    while True: time.sleep(1)
if a == ['logcat','-c']:
    (root/'cleared').touch()
elif a == ['shell','input','keyevent','23']:
    (root/'show').touch()
elif a == ['shell','input','keyevent','4']:
    (root/'hide').touch()
elif a[:2] == ['logcat','-d']:
    if mode != 'fail':
        if (root/'show').exists(): print('W0H {"event":"FULLSCREEN_SHOW"}')
        if (root/'hide').exists(): print('W0H {"event":"FULLSCREEN_HIDE"}')
''')
            (root / "adb").chmod(0o755)
            fixture = root / "probe.sh"
            fixture.write_text('set -uo pipefail\nPASS=0\nFAIL=0\nPKG=dev.tvbrowse.w0harness\n'
                               'SUMMARY="$OUT/SUMMARY.md"\n' + functions
                               + f'check B8a container {blocking_rc}\ncheck B8b back 0\n'
                               + fragment + '\nnote "SUITE_CONTINUED"\n[ "$FAIL" = 0 ]\n')
            result = subprocess.run(["bash", str(fixture)],
                                    env={**os.environ, "PATH": f"{root}:" + os.environ["PATH"],
                                         "OUT": str(out), "MODE": mode},
                                    capture_output=True, text=True, timeout=15)
            summary = (out / "SUMMARY.md").read_text()
            self.assertIn("SUITE_CONTINUED", summary)
            self.assertEqual(0 if blocking_rc == 0 else 1, result.returncode, result.stderr)
            self.assertEqual(2, summary.count("**ADVISORY**"))
            return summary, result.stdout

    def test_video_pass_is_advisory(self):
        summary, stdout = self.run_probe("pass")
        for check in ("B8c", "B8d"):
            self.assertIn(f"**ADVISORY** {check} PASS", summary)
            self.assertIn(f"::notice::{check} advisory PASS", stdout)

    def test_video_fail_is_advisory_not_a_blocking_failure(self):
        summary, stdout = self.run_probe("fail")
        self.assertNotIn("**FAIL**", summary)
        for check in ("B8c", "B8d"):
            self.assertIn(f"**ADVISORY** {check} FAIL", summary)
            self.assertIn(f"::warning::{check} advisory FAIL", stdout)

    def test_timeout_is_recorded_and_suite_continues(self):
        summary, stdout = self.run_probe("timeout")
        for check in ("B8c", "B8d"):
            self.assertIn(f"**ADVISORY** {check} TIMEOUT", summary)
            self.assertIn(f"::warning::{check} advisory TIMEOUT", stdout)

    def test_partial_result_survives_timeout(self):
        summary, _ = self.run_probe("partial_timeout")
        self.assertIn("**ADVISORY** B8c PASS", summary)
        self.assertIn("**ADVISORY** B8d TIMEOUT", summary)

    def test_container_failure_stays_blocking_even_if_video_passes(self):
        summary, _ = self.run_probe("pass", blocking_rc=1)
        self.assertIn("**FAIL** B8a", summary)


if __name__ == "__main__":
    unittest.main()
