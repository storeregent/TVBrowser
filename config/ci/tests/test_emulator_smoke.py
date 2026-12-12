"""Fail-first proof for config/ci/emulator_smoke.sh (R1 BLOCKED vs FAIL, R2 polling, R3 StrictMode gate, and the
W1.2 steps: test page server, diagnostics JSONL pull, T-8, versionName from gradle.properties). Lead review R-1 of
#62: like CI, the fake `adb` writes no XML for `uiautomator dump /dev/tty`, so T-8 must read a dump file.

Runs the real script against a fake `adb` (config/test-fixtures/emulator/fake_adb.py): no emulator needed.
"""

from __future__ import annotations

import os
import re
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
SCRIPT = ROOT / "config" / "ci" / "emulator_smoke.sh"
FAKE_ADB = ROOT / "config" / "test-fixtures" / "emulator" / "fake_adb.py"
FIXTURES = ROOT / "config" / "test-fixtures" / "strictmode"
SHORT_SHA = "abc1234"
VERSION_BASE = re.search(r"^tvbrowse\.versionName=(\S+)$", (ROOT / "gradle.properties").read_text(), re.M).group(1)
REFUSAL = "Only web addresses that start with http or https can be opened"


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
            f"tvbrowse-{SHORT_SHA}-nogms-debug.apk",
            "app-nogms-debug-androidTest.apk",
            f"tvbrowse-{SHORT_SHA}-gms-releaseLike.apk",
            "tvbrowse-main-56e7b7f-baseline.apk",
        ):
            (self.apks / name).write_text("apk")
        self.state = self.tmp / "adb-state"
        self.state.mkdir()
        self.out = self.tmp / "out"

    def run_smoke(self, **fake: str) -> tuple[int, str]:
        env = dict(os.environ)
        env.pop("GITHUB_STEP_SUMMARY", None)
        env.pop("GITHUB_RUN_NUMBER", None)
        env.update(
            PATH=f"{self.bin}{os.pathsep}{env['PATH']}",
            FAKE_ADB_DIR=str(self.state),
            FAKE_ADB_LOGCAT=str(FIXTURES / "clean-logcat.txt"),
            FAKE_ADB_VERSION_NAME=f"{VERSION_BASE}+{SHORT_SHA}",
            FAKE_ADB_REFUSAL=REFUSAL,
            TVBROWSE_WAIT_CEILING_S="2",
            TVBROWSE_COLD_START_SPACING_S="0",
        )
        env.update(fake)
        # Repeated calls in one test must wait for the new server, not reuse the old port file.
        (self.out / "test-page-server.port").unlink(missing_ok=True)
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
        self.assertIn("- WebView on this emulator: Current WebView package (name, version): (com.google", summary)
        self.assertIn("PASS instrumented tests (gmsDebug): OK (2 tests), 1 skipped", summary)
        self.assertIn("PASS StrictMode: 0 violations from dev.tvbrowse", summary)
        self.assertIn("PASS diagnostics JSONL pulled: 2 line(s) in diagnostics-events.jsonl", summary)
        self.assertIn(f"PASS installed versionName {VERSION_BASE}+{SHORT_SHA}", summary)
        self.assertIn(f'PASS T-8 gmsReleaseLike: chrome://crash shows "{REFUSAL}"', summary)
        self.assertIn("PASS cold start A/B first", summary)
        self.assertIn("PASS cold start A/B later", summary)
        self.assertTrue((self.out / "welcome-api36.png").exists())
        calls = (self.state / "calls.txt").read_text().splitlines()
        self.assertGreaterEqual(calls.count("shell input keyevent DPAD_DOWN"), 6)
        self.assertIn("shell input keyevent DPAD_CENTER", calls)
        self.assertIn("PASS Back on Home leaves the app", summary)
        self.assertTrue(summary.endswith("Result: 0 failure(s)\n"), summary)

    def test_first_run_is_isolated_and_precedes_the_regression_suite(self) -> None:
        code, summary = self.run_smoke()
        self.assertEqual(0, code, summary)
        calls = (self.state / "calls.txt").read_text().splitlines()
        clear = calls.index("shell pm clear dev.tvbrowse.browser")
        first = next(i for i, call in enumerate(calls) if "WelcomeFirstRunTest" in call)
        rest = next(i for i, call in enumerate(calls) if "notAnnotation" in call)
        self.assertLess(clear, first)
        self.assertLess(first, rest)
        self.assertIn("PASS T-19 fresh-process", summary)

    def test_a_failed_first_run_test_fails_the_milestone(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_FIRST_RUN_FAIL="1")
        self.assertEqual(1, code, summary)
        self.assertIn("**FAIL** T-19 fresh-process Welcome", summary)

    def test_missing_fresh_data_or_an_empty_first_run_is_not_a_pass(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_CLEAR_FAIL="1")
        self.assertEqual(1, code, summary)
        self.assertIn("**FAIL** could not clear app data before T-19", summary)
        calls = (self.state / "calls.txt").read_text()
        self.assertNotIn("WelcomeFirstRunTest", calls)

        code, summary = self.run_smoke(FAKE_ADB_FIRST_RUN_EMPTY="1")
        self.assertEqual(1, code, summary)
        self.assertIn("**FAIL** T-19 fresh-process Welcome", summary)

    def test_nogms_compose_privacy_runs_with_its_matching_build(self) -> None:
        code, summary = self.run_smoke()
        self.assertEqual(0, code, summary)
        self.assertIn("PASS nogms Compose privacy", summary)
        calls = (self.state / "calls.txt").read_text().splitlines()
        nogms_install = next(i for i, call in enumerate(calls) if "nogms-debug.apk" in call)
        test_install = next(i for i, call in enumerate(calls) if "nogms-debug-androidTest.apk" in call)
        test_run = next(i for i, call in enumerate(calls) if "PrivacyDisclosureTest" in call)
        restore = next(i for i, call in enumerate(calls[test_run + 1:], test_run + 1) if "gms-debug.apk" in call)
        self.assertLess(nogms_install, test_install)
        self.assertLess(test_install, test_run)
        self.assertLess(test_run, restore)

    def test_the_summary_names_the_input_methods_for_the_keyboard_test(self) -> None:
        # W1.2.1 H-4: the keyboard test needs an input method; the summary shows whether the image has one.
        code, summary = self.run_smoke()
        self.assertEqual(0, code, summary)
        self.assertIn(
            "- Input methods on this emulator (ime list -s): com.google.android.leanback.ime/.LeanbackImeService\n",
            summary,
        )

    def test_an_image_without_input_methods_says_none(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_IMES="")
        self.assertEqual(0, code, summary)
        self.assertIn("- Input methods on this emulator (ime list -s): none\n", summary)

    def test_the_on_screen_keyboard_is_allowed_with_a_hardware_keyboard_before_the_tests(self) -> None:
        # W1.2.1, Lead run 1 of #67: the tv_1080p image reports a hardware keyboard, which hides the IME.
        code, summary = self.run_smoke()

        self.assertEqual(0, code, summary)
        self.assertIn(
            "- PASS on-screen keyboard allowed with a hardware keyboard: "
            "settings secure show_ime_with_hard_keyboard = 1\n",
            summary,
        )
        calls = (self.state / "calls.txt").read_text().splitlines()
        put = calls.index("shell settings put secure show_ime_with_hard_keyboard 1")
        instrument = next(i for i, call in enumerate(calls) if "am instrument" in call)
        self.assertLess(put, instrument, calls)

    def test_a_setting_that_does_not_stick_fails(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_SHOW_IME_STICKS="0")

        self.assertEqual(1, code, summary)
        self.assertIn(
            "**FAIL** on-screen keyboard with a hardware keyboard: settings secure show_ime_with_hard_keyboard "
            "is 'null', expected 1 (AddressKeyboardTest cannot see the keyboard)\n",
            summary,
        )

    def test_a_lost_device_is_blocked_not_fail(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_LOSE_AFTER="6")

        self.assertEqual(3, code, summary)
        self.assertIn(
            "**BLOCKED (infra)** adb lost at step 6 (install gmsReleaseLike over gmsDebug): "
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
        self.assertIn(f"**FAIL** installed versionName '0.1.0-w1.1', expected '{VERSION_BASE}+{SHORT_SHA}'", summary)

    def test_missing_localhost_forward_is_a_failure(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_REVERSE_FAIL="1")
        self.assertEqual(1, code, summary)
        self.assertIn("**FAIL** could not forward localhost test page port", summary)

    def test_cold_start_compares_interleaved_same_emulator_medians(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_BASELINE_COLD_START_MS="500", FAKE_ADB_COLD_START_MS="600")
        self.assertEqual(0, code, summary)
        self.assertIn("PASS cold start A/B first", summary)
        self.assertIn("PASS cold start A/B later", summary)
        self.assertTrue((self.out / "welcome-api36.png").exists())
        calls = (self.state / "calls.txt").read_text().splitlines()
        self.assertGreaterEqual(calls.count("shell input keyevent DPAD_DOWN"), 6)
        self.assertIn("shell input keyevent DPAD_CENTER", calls)
        self.assertIn("main median 500 ms", summary)
        self.assertIn("head median 600 ms", summary)
        self.assertIn("ratio 1.200", summary)
        calls = (self.state / "calls.txt").read_text().splitlines()
        starts = [line for line in calls if "am start -S -W" in line]
        self.assertEqual(20, len(starts), calls)
        self.assertTrue(all(".baseline/" in starts[i] for i in range(0, 20, 2)), starts)
        self.assertTrue(all(".baseline/" not in starts[i] for i in range(1, 20, 2)), starts)
        self.assertIn("PASS cold start A/B first", summary)
        self.assertIn("PASS cold start A/B later", summary)
        self.assertFalse(any("uninstall dev.tvbrowse.browser" == call for call in calls), calls)

    def test_invalid_launch_retries_once_for_both_variants(self) -> None:
        code, summary = self.run_smoke(
            FAKE_ADB_BASELINE_COLD_START_MS_SERIES="0,500,500,500,500,500,500,500,500,500,500",
            FAKE_ADB_COLD_START_MS_SERIES="0,600,600,600,600,600,600,600,600,600,600",
        )
        self.assertEqual(0, code, summary)
        self.assertIn("first main sample 1 invalid; retrying once", summary)
        self.assertIn("first head sample 1 invalid; retrying once", summary)
        self.assertIn("PASS cold start A/B first", summary)
        self.assertIn("PASS cold start A/B later", summary)
        calls = (self.state / "calls.txt").read_text().splitlines()
        starts = [line for line in calls if "am start -S -W" in line]
        self.assertEqual(22, len(starts), starts)
        self.assertEqual(2, sum(".baseline/" in call for call in starts[:2]))
        self.assertFalse(any(".baseline/" in call for call in starts[2:4]))
        self.assertTrue((self.out / "cold-start-first-main-1-1.txt").exists())
        self.assertTrue((self.out / "cold-start-first-main-1-2.txt").exists())

    def test_two_invalid_attempts_do_not_relax_five_valid_samples(self) -> None:
        code, summary = self.run_smoke(
            FAKE_ADB_BASELINE_COLD_START_MS_SERIES="0,0,500,500,500,500,500,500,500,500,500",
        )
        self.assertEqual(1, code, summary)
        self.assertIn("first main sample 1 invalid; retrying once", summary)
        self.assertIn("**FAIL** cold start A/B first: valid launches main 4/5", summary)
        self.assertFalse((self.out / "cold-start-first-main-1-3.txt").exists())

    def test_cold_start_ratio_failure_and_invalid_samples_are_not_passed(self) -> None:
        for head in ("601", "0", "invalid"):
            with self.subTest(head=head):
                code, summary = self.run_smoke(FAKE_ADB_BASELINE_COLD_START_MS="500", FAKE_ADB_COLD_START_MS=head)
                self.assertEqual(1, code, summary)
                self.assertIn("**FAIL** cold start A/B", summary)

    def test_cold_start_uses_medians_and_does_not_round_the_limit(self) -> None:
        code, summary = self.run_smoke(
            FAKE_ADB_BASELINE_COLD_START_MS_SERIES="100,500,900,700,300",
            FAKE_ADB_COLD_START_MS_SERIES="600,100,700,500,1200",
        )
        self.assertEqual(0, code, summary)
        self.assertIn("main median 500 ms, head median 600 ms, ratio 1.200", summary)
        code, summary = self.run_smoke(FAKE_ADB_BASELINE_COLD_START_MS="10000", FAKE_ADB_COLD_START_MS="12001")
        self.assertEqual(1, code, summary)
        self.assertIn("**FAIL** cold start A/B", summary)

    def test_cold_start_rejects_bad_baseline_install_or_version(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_BASELINE_INSTALL_FAIL="1")
        self.assertEqual(1, code, summary)
        self.assertIn("**FAIL** cold start A/B baseline install failed", summary)
        code, summary = self.run_smoke(FAKE_ADB_BASELINE_VERSION_NAME="wrong")
        self.assertEqual(1, code, summary)
        self.assertIn("**FAIL** cold start A/B baseline version 'wrong'", summary)
        code, summary = self.run_smoke(FAKE_ADB_BASELINE_COLD_START_MS="0")
        self.assertEqual(1, code, summary)
        self.assertIn("**FAIL** cold start A/B first: valid launches main 0/5", summary)

    def test_missing_baseline_apk_cannot_pass(self) -> None:
        (self.apks / "tvbrowse-main-56e7b7f-baseline.apk").unlink()
        code, summary = self.run_smoke()
        self.assertEqual(1, code, summary)
        self.assertIn("**FAIL** APK missing", summary)

    def test_installed_ci_version_code_is_checked(self) -> None:
        code, summary = self.run_smoke(GITHUB_RUN_NUMBER="17", FAKE_ADB_VERSION_CODE="100017")
        self.assertEqual(0, code, summary)
        self.assertIn("PASS installed versionCode 100017", summary)

        code, summary = self.run_smoke(GITHUB_RUN_NUMBER="17", FAKE_ADB_VERSION_CODE="1")
        self.assertEqual(1, code, summary)
        self.assertIn("**FAIL** installed versionCode '1', expected '100017'", summary)

    def test_the_summary_quotes_can_go_back_of_every_page_b_history_event(self) -> None:
        # Lead review R-5 of #62: the annotations must carry the JSONL evidence (artifacts cannot be downloaded).
        jsonl = ROOT / "config" / "test-fixtures" / "emulator" / "diagnostics-history.jsonl"
        code, summary = self.run_smoke(FAKE_ADB_JSONL=str(jsonl))

        self.assertEqual(0, code, summary)
        self.assertIn(
            "- INFO page B in the JSONL (HistoryChanged url -> can_go_back): "
            "/b.html?via=script-click -> false; /b.html -> true\n",
            summary,
        )

    def test_without_page_b_events_the_summary_says_so(self) -> None:
        code, summary = self.run_smoke()

        self.assertEqual(0, code, summary)
        self.assertIn("- INFO page B in the JSONL: no HistoryChanged event for b.html\n", summary)

    def test_one_real_failure_gives_one_fail_line_and_no_stopped_step(self) -> None:
        # Lead review R-6 of #62: the final failure-count test must not fire the ERR trap ("step N stopped").
        step_summary = self.tmp / "step-summary.md"
        code, summary = self.run_smoke(FAKE_ADB_VERSION_NAME="0.1.0-w1.1", GITHUB_STEP_SUMMARY=str(step_summary))

        self.assertEqual(1, code, summary)
        fail_lines = [line for line in summary.splitlines() if "FAIL" in line]
        self.assertEqual(1, len(fail_lines), summary)
        self.assertIn("installed versionName '0.1.0-w1.1'", fail_lines[0])
        self.assertNotIn("stopped", summary)
        self.assertTrue(summary.endswith("Result: 1 failure(s)\n"), summary)
        self.assertEqual(summary, step_summary.read_text())

    def test_instrumentation_gets_the_address_of_a_running_test_page_server(self) -> None:
        code, summary = self.run_smoke()

        self.assertEqual(0, code, summary)
        calls = (self.state / "calls.txt").read_text()
        self.assertRegex(calls, r"am instrument -w -r -e testPageBase http://10\.0\.2\.2:\d+ ")

    def test_a_missing_diagnostics_jsonl_fails(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_JSONL="0")

        self.assertEqual(1, code, summary)
        self.assertIn("**FAIL** diagnostics JSONL: files/diagnostics/events.jsonl is missing or empty", summary)

    def test_t8_fails_when_release_like_shows_no_refusal(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_REFUSAL="")

        self.assertEqual(1, code, summary)
        self.assertIn("**FAIL** T-8 gmsReleaseLike: no refusal message after 2 s; see t8-window.xml", summary)

    def test_t8_reads_the_window_from_a_device_file_and_types_only_into_a_focused_field(self) -> None:
        code, summary = self.run_smoke()

        self.assertEqual(0, code, summary)
        calls = (self.state / "calls.txt").read_text().splitlines()
        self.assertNotIn("/dev/tty", "\n".join(calls))
        dump_call = "shell uiautomator dump /data/local/tmp/tvbrowse-window.xml"
        dumps = [i for i, call in enumerate(calls) if call == dump_call]
        typed = calls.index("shell input text chrome://crash")
        self.assertTrue(dumps and dumps[0] < typed, calls)
        self.assertEqual("shell input keyevent KEYCODE_ENTER", calls[typed + 1])

    def test_t8_fails_when_the_address_field_is_not_focused(self) -> None:
        code, summary = self.run_smoke(FAKE_ADB_FIELD_FOCUSED="0")

        self.assertEqual(1, code, summary)
        self.assertIn(
            "**FAIL** T-8 gmsReleaseLike: the address field is not focused 2 s after launch; see t8-window.xml", summary
        )
        self.assertNotIn("input text", (self.state / "calls.txt").read_text())
        self.assertIn('focused="false"', (self.out / "t8-window.xml").read_text())

    def test_a_fatal_exception_fails_and_names_every_crashed_process(self) -> None:
        logcat = ROOT / "config" / "test-fixtures" / "emulator" / "logcat-fatal.txt"
        code, summary = self.run_smoke(FAKE_ADB_LOGCAT=str(logcat))

        self.assertEqual(1, code, summary)
        self.assertIn(
            "**FAIL** logcat contains 2 FATAL EXCEPTION(s); process(es): com.google.android.tvlauncher, "
            "dev.tvbrowse.browser",
            summary,
        )


if __name__ == "__main__":
    unittest.main()
