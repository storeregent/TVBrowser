"""Fail-first proof for config/ci/emulator_smoke.sh (R1 BLOCKED vs FAIL, R2 polling, R3 StrictMode gate).

Runs the real script against a fake `adb` (config/test-fixtures/emulator/fake_adb.py): no emulator needed.
"""

from __future__ import annotations

import os
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
SCRIPT = ROOT / "config" / "ci" / "emulator_smoke.sh"
FAKE_ADB = ROOT / "config" / "test-fixtures" / "emulator" / "fake_adb.py"
FIXTURES = ROOT / "config" / "test-fixtures" / "strictmode"
SHORT_SHA = "abc1234"


class EmulatorSmokeScriptTest(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp = Path(tempfile.mkdtemp())
        self.bin = self.tmp / "bin"
        self.bin.mkdir()
        adb = self.bin / "adb"
        adb.write_text(f'#!/usr/bin/env bash\nexec python3 -B "{FAKE_ADB}" "$@"\n')
        adb.chmod(0o755)
        self.apks = self.tmp / "apks"
        self.apks.mkdir()
        for name in (
            f"tvbrowse-{SHORT_SHA}-gms-debug.apk",
            "app-gms-debug-androidTest.apk",
            f"tvbrowse-{SHORT_SHA}-gms-releaseLike.apk",
        ):
            (self.apks / name).write_text("apk")
        self.state = self.tmp / "adb-state"
        self.state.mkdir()
        self.out = self.tmp / "out"

    def run_smoke(self, **fake: str) -> tuple[int, str]:
        env = dict(os.environ)
        env.pop("GITHUB_STEP_SUMMARY", None)
        env.update(
            PATH=f"{self.bin}{os.pathsep}{env['PATH']}",
            FAKE_ADB_DIR=str(self.state),
            FAKE_ADB_LOGCAT=str(FIXTURES / "clean-logcat.txt"),
            FAKE_ADB_VERSION_NAME=f"0.1.0-w1.1+{SHORT_SHA}",
            TVBROWSE_WAIT_CEILING_S="2",
            TVBROWSE_COLD_START_SPACING_S="0",
        )
        env.update(fake)
        result = subprocess.run(
            ["bash", str(SCRIPT), str(self.apks), str(self.out)],
            env=env,
            capture_output=True,
            text=True,
            timeout=120,
            check=False,
        )
        return result.returncode, (self.out / "SUMMARY.md").read_text()

    def test_all_steps_pass_on_a_healthy_device(self) -> None:
        code, summary = self.run_smoke()

        self.assertEqual(0, code, summary)
        self.assertNotIn("FAIL", summary)
        self.assertNotIn("BLOCKED", summary)
        self.assertIn("PASS HomeSmokeTest: OK (1 test)", summary)
        self.assertIn("PASS StrictMode: 0 violations from dev.tvbrowse", summary)
        self.assertIn(f"PASS installed versionName 0.1.0-w1.1+{SHORT_SHA}", summary)
        self.assertIn("TotalTime, ms): 812 812 812 812 812; median 812", summary)
        self.assertIn("PASS Back on Home leaves the app", summary)
        self.assertTrue(summary.endswith("Result: 0 failure(s)\n"), summary)

    def test_a_lost_device_is_blocked_not_fail(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_LOSE_AFTER="4")

        self.assertEqual(3, code, summary)
        self.assertIn(
            "**BLOCKED (infra)** adb lost at step 4 (install gmsReleaseLike over gmsDebug): "
            "adb get-state is 'no device'",
            summary,
        )
        self.assertNotIn("FAIL", summary)

    def test_an_app_strictmode_violation_fails_the_run(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_LOGCAT=str(FIXTURES / "violations-logcat.txt"))

        self.assertEqual(1, code, summary)
        self.assertIn("**FAIL** StrictMode: 3 violation(s) from dev.tvbrowse:", summary)
        self.assertIn("at dev.tvbrowse.browser.MainActivity.onCreate(MainActivity.kt:24)", summary)

    def test_back_that_does_not_leave_the_app_fails_after_the_ceiling(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_BACK_EXITS="0")

        self.assertEqual(1, code, summary)
        self.assertIn("**FAIL** Back on Home: still resumed after 2 s", summary)

    def test_a_wrong_version_name_fails(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_VERSION_NAME="0.1.0-w1.1")

        self.assertEqual(1, code, summary)
        self.assertIn(f"**FAIL** installed versionName '0.1.0-w1.1', expected '0.1.0-w1.1+{SHORT_SHA}'", summary)


if __name__ == "__main__":
    unittest.main()
