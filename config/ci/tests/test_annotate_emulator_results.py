"""Fail-first proof for config/ci/annotate_emulator_results.sh and emulator_failure_details.py.

One outcome annotation per result; a missing SUMMARY.md is BLOCKED (infra), not FAIL (Lead review R1 + R4).
Lead review R-2 of #62: GitHub shows at most 10 annotations of a level per step, so a summary with more than 10
lines must still show EVERY FAIL line, the failing instrumented tests with their first assertion line, and a
FATAL EXCEPTION with its process and first 5 stack lines.
"""

from __future__ import annotations

import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
SCRIPT = ROOT / "config" / "ci" / "annotate_emulator_results.sh"
FIXTURES = ROOT / "config" / "test-fixtures" / "emulator"
GITHUB_LIMIT_PER_LEVEL = 10

HEALTHY = """## Emulator smoke, API 36 (emulator evidence)
- PASS HomeSmokeTest: OK (1 test)
- PASS cold start gmsReleaseLike (am start -S -W TotalTime, ms): 900 812 805 830 790; median 812
Result: 0 failure(s)
"""

T8_BEFORE = (
    '<?xml version="1.0"?><hierarchy rotation="0">'
    '<node index="0" text="" class="android.widget.EditText" package="dev.tvbrowse.browser" focused="false" />'
    '<node index="1" text="TVBrowse" class="android.widget.TextView" package="dev.tvbrowse.browser" />'
    "</hierarchy>"
)


def decode(message: str) -> str:
    return message.replace("%0A", "\n").replace("%25", "%")


class AnnotateEmulatorResultsTest(unittest.TestCase):
    def setUp(self) -> None:
        self.out = Path(tempfile.mkdtemp())

    def annotate(self, summary: str | None, outcome: str) -> list[str]:
        if summary is not None:
            (self.out / "SUMMARY.md").write_text(summary)
        result = subprocess.run(
            ["bash", str(SCRIPT), "36", str(self.out), outcome], capture_output=True, text=True, check=True
        )
        return result.stdout.splitlines()

    def outcome_line(self, lines: list[str]) -> str:
        outcomes = [line for line in lines if " title=emulator API 36 - " in line.split("::")[1]]
        self.assertEqual(1, len(outcomes), lines)
        return outcomes[0]

    def level(self, lines: list[str], level: str) -> list[str]:
        return [line for line in lines if line.startswith(f"::{level} ")]

    def error_text(self, lines: list[str]) -> str:
        return "\n".join(decode(line.split("::", 2)[2]) for line in self.level(lines, "error"))

    def notice_text(self, lines: list[str]) -> str:
        return "\n".join(decode(line.split("::", 2)[2]) for line in self.level(lines, "notice"))

    def test_no_summary_after_a_failed_emulator_step_is_blocked(self) -> None:
        line = self.outcome_line(self.annotate(None, "failure"))

        self.assertTrue(line.startswith("::error title=emulator API 36 - BLOCKED (infra)::no SUMMARY.md"), line)

    def test_no_summary_after_a_skipped_step_is_blocked(self) -> None:
        line = self.outcome_line(self.annotate(None, "skipped"))

        self.assertIn("BLOCKED (infra)::the smoke step did not run", line)

    def test_the_whole_summary_is_in_the_notices_and_a_full_pass_is_pass(self) -> None:
        lines = self.annotate(HEALTHY, "success")

        notices = self.notice_text(lines)
        self.assertIn("PASS HomeSmokeTest: OK (1 test)", notices)
        self.assertIn("TotalTime, ms): 900 812 805 830 790; median 812", notices)
        self.assertIn("Result: 0 failure(s)", notices)
        self.assertEqual("::notice title=emulator API 36 - PASS::every check passed", self.outcome_line(lines))

    def test_a_fail_line_is_fail(self) -> None:
        summary = HEALTHY.replace("Result: 0", "- **FAIL** Back on Home: still resumed after 15 s\nResult: 1")

        line = self.outcome_line(self.annotate(summary, "failure"))

        self.assertEqual(
            "::error title=emulator API 36 - FAIL::1 failing check(s):%0AFAIL Back on Home: still resumed after 15 s",
            line,
        )

    def test_a_blocked_line_wins_over_fail(self) -> None:
        summary = "- **FAIL** HomeSmokeTest\n- **BLOCKED (infra)** adb lost at step 4 (cold start x5)\n"

        line = self.outcome_line(self.annotate(summary, "failure"))

        self.assertEqual(
            "::error title=emulator API 36 - BLOCKED (infra)::BLOCKED (infra) adb lost at step 4 (cold start x5)", line
        )

    def test_strictmode_failure_includes_class_and_top_five_app_frames(self) -> None:
        header = "StrictMode policy violation: android.os.strictmode.DiskReadViolation"
        log = f"12-05 14:22:01.523  4120  4120 D StrictMode: {header}\n"
        for number in range(7):
            log += f"12-05 14:22:01.523  4120  4120 D StrictMode: \tat dev.tvbrowse.F{number}.run(F.kt:{number})\n"
        (self.out / "logcat-debug-run.txt").write_text(log)
        text = self.error_text(self.annotate("- **FAIL** StrictMode violation\nResult: 1\n", "failure"))
        self.assertIn(header, text)
        for number in range(5):
            self.assertIn(f"at dev.tvbrowse.F{number}.run", text)
        self.assertNotIn("at dev.tvbrowse.F5.run", text)

    def test_strictmode_api26_resource_failure_includes_throwable_class(self) -> None:
        (self.out / "logcat-debug-run.txt").write_text(
            "D/StrictMode( 4120): A resource was acquired but never released.\n"
            "D/StrictMode( 4120): java.lang.Throwable: Explicit termination method 'close' not called\n"
            "D/StrictMode( 4120): \tat dev.tvbrowse.Owner.open(Owner.kt:12)\n"
        )
        text = self.error_text(self.annotate("- **FAIL** StrictMode violation\nResult: 1\n", "failure"))
        self.assertIn("java.lang.Throwable", text)
        self.assertIn("at dev.tvbrowse.Owner.open", text)

    def test_first_run_failure_reports_first_assertion(self) -> None:
        (self.out / "first-run-instrumentation.txt").write_text(
            "INSTRUMENTATION_STATUS: class=dev.tvbrowse.browser.engine.WelcomeFirstRunTest\n"
            "INSTRUMENTATION_STATUS: test=firstRunHasNoWebViewAndDpadCanCompleteWelcome\n"
            "INSTRUMENTATION_STATUS: stack=java.lang.AssertionError: Timed out waiting for address text "
            "'http://10.0.2.2:35461/i1-pending'; focused: address_field\n"
            "  at dev.tvbrowse.browser.engine.WelcomeFirstRunTest.test(WelcomeFirstRunTest.kt:42)\n"
            "INSTRUMENTATION_STATUS_CODE: -2\nFAILURES!!!\nTests run: 1,  Failures: 1\n",
        )
        text = self.error_text(self.annotate("- **FAIL** T-19 fresh-process Welcome\nResult: 1\n", "failure"))
        self.assertIn("T-19 FAIL WelcomeFirstRunTest.firstRunHasNoWebViewAndDpadCanCompleteWelcome", text)
        self.assertIn(
            "java.lang.AssertionError: Timed out waiting for address text "
            "'http://10.0.2.2:35461/i1-pending'; focused: address_field", text,
        )
        self.assertIn("WelcomeFirstRunTest.kt:42", text)

    def test_i2_failures_include_first_assertion_and_top_frames(self) -> None:
        (self.out / "instrumentation.txt").write_text(
            "INSTRUMENTATION_STATUS: class=dev.tvbrowse.browser.engine.I2ProbeTest\n"
            "INSTRUMENTATION_STATUS: test=pointerAndScrollCandidates\n"
            "INSTRUMENTATION_STATUS: stack=java.lang.AssertionError: probe timeout\n"
            "  at example.First.one(First.kt:1)\n"
            "  at example.Second.two(Second.kt:2)\n"
            "  at dev.tvbrowse.browser.engine.I2ProbeTest.test(I2ProbeTest.kt:70)\n"
            "INSTRUMENTATION_STATUS_CODE: -2\nFAILURES!!!\nTests run: 1,  Failures: 1\n",
        )
        summary = "- **FAIL** instrumented tests (gmsDebug)\nResult: 1 failure(s)\n"
        text = self.error_text(self.annotate(summary, "failure"))
        self.assertIn("java.lang.AssertionError: probe timeout", text)
        self.assertIn("at example.First.one(First.kt:1)", text)
        self.assertIn("at example.Second.two(Second.kt:2)", text)
        self.assertIn("at dev.tvbrowse.browser.engine.I2ProbeTest.test(I2ProbeTest.kt:70)", text)

    def test_nogms_failure_reports_first_assertion(self) -> None:
        (self.out / "nogms-privacy-instrumentation.txt").write_text(
            "INSTRUMENTATION_STATUS: class=dev.tvbrowse.browser.PrivacyDisclosureTest\n"
            "INSTRUMENTATION_STATUS: test=welcomeShowsNogmsDisclosureWithoutPlayWording\n"
            "INSTRUMENTATION_STATUS: stack=java.lang.AssertionError: disclosure missing\n"
            "  at dev.tvbrowse.browser.PrivacyDisclosureTest.test(PrivacyDisclosureTest.kt:22)\n"
            "INSTRUMENTATION_STATUS_CODE: -2\nFAILURES!!!\nTests run: 1,  Failures: 1\n",
        )
        summary = "- **FAIL** nogms Compose privacy disclosure\nResult: 1 failure(s)\n"
        text = self.error_text(self.annotate(summary, "failure"))
        self.assertIn("nogms FAIL PrivacyDisclosureTest.welcomeShowsNogmsDisclosureWithoutPlayWording", text)
        self.assertIn("java.lang.AssertionError: disclosure missing", text)

    def test_a_script_cut_off_without_a_result_is_blocked(self) -> None:
        summary = HEALTHY.replace("Result: 0 failure(s)\n", "")

        line = self.outcome_line(self.annotate(summary, "cancelled"))

        self.assertIn("BLOCKED (infra)::the smoke script stopped before the end", line)

    def test_more_than_ten_summary_lines_show_every_fail_line_within_the_github_limits(self) -> None:
        fails = [f"- **FAIL** check {n}: something went wrong at step {n}" for n in range(1, 13)]
        passes = [f"- PASS check {n}" for n in range(13, 18)]
        summary = "## Emulator smoke, API 36 (emulator evidence)\n" + "\n".join(passes + fails) + "\nResult: 12\n"

        lines = self.annotate(summary, "failure")

        self.assertLessEqual(len(self.level(lines, "notice")), GITHUB_LIMIT_PER_LEVEL, lines)
        self.assertLessEqual(len(self.level(lines, "error")), GITHUB_LIMIT_PER_LEVEL, lines)
        outcome = decode(self.outcome_line(lines))
        self.assertIn("12 failing check(s):", outcome)
        for fail in fails:
            self.assertIn(fail.replace("- **FAIL**", "FAIL"), outcome)
        notices = self.notice_text(lines)
        for line in passes + fails:
            self.assertIn(line.replace("- ", "", 1).replace("**", ""), notices)

    def test_failing_instrumented_tests_are_named_with_their_first_assertion_line(self) -> None:
        shutil.copy(FIXTURES / "instrumentation-failures.txt", self.out / "instrumentation.txt")
        summary = HEALTHY.replace("Result: 0", "- **FAIL** instrumented tests (gmsDebug); see instrumentation.txt\n1")

        lines = self.annotate(summary, "failure")

        errors = self.error_text(lines)
        self.assertIn(
            "FAIL ConfigurationChangeTest.t7UiModeChangeKeepsTheWebView: java.lang.AssertionError: the WebView was "
            "recreated expected:<12345> but was:<67890> (at dev.tvbrowse.browser.engine.ConfigurationChangeTest"
            ".keepsWebViewAndPage(ConfigurationChangeTest.kt:70))",
            errors,
        )
        self.assertIn("instrumentation: Tests run: 3,  Failures: 1", errors)
        self.assertIn(
            "instrumented test results: PASS HomeSmokeTest.homeShowsTheWordmark; "
            "FAIL ConfigurationChangeTest.t7UiModeChangeKeepsTheWebView; "
            "SKIP PageNavigationTest.t1TypedAddressDisplaysThePage",
            self.notice_text(lines),
        )

    def test_shell_observations_are_visible_and_missing_ones_not_tested(self) -> None:
        (self.out / "instrumentation.txt").write_text(
            "INSTRUMENTATION_STATUS: shell_result=T-17: NOT TESTED UP did not focus HUD Back\n"
            "INSTRUMENTATION_STATUS_CODE: 0\n"
        )
        notices = self.notice_text(self.annotate(HEALTHY, "success"))
        self.assertIn("T-17: NOT TESTED UP did not focus HUD Back", notices)
        self.assertIn("T-18: NOT TESTED (no result reported)", notices)

    def test_i1_results_and_missing_cases_are_visible_in_annotations(self) -> None:
        (self.out / "instrumentation.txt").write_text(
            "INSTRUMENTATION_STATUS: i1_result=pushState: reached Home after 3 Back presses\n"
            "INSTRUMENTATION_STATUS_CODE: 0\n"
            "INSTRUMENTATION_STATUS: i1_result=href: Home not reached in 8 Back presses\n"
            "INSTRUMENTATION_STATUS_CODE: 0\n"
        )
        notices = self.notice_text(self.annotate(HEALTHY, "success"))
        self.assertIn("I-1 pushState: reached Home after 3 Back presses", notices)
        self.assertIn("I-1 href: Home not reached in 8 Back presses", notices)
        self.assertIn("I-1 replace: NOT TESTED", notices)
        self.assertIn("I-1 server302: NOT TESTED", notices)
        self.assertIn("I-1 pending: NOT TESTED", notices)
        self.assertIn("I-1 hrefDelayed: NOT TESTED", notices)
        self.assertIn("I-1 hrefAssertion: NOT TESTED", notices)
        self.assertIn("I-1 hrefSignals: NOT TESTED", notices)
        self.assertIn("I-1 userSignals: NOT TESTED", notices)
        self.assertIn("I-1 userDelayedSignals: NOT TESTED", notices)

    def test_pushstate_and_error_panel_traces_are_visible_without_truncation(self) -> None:
        trace = "; ".join(f"History-{i}-" + "x" * 100 for i in range(50))
        (self.out / "instrumentation.txt").write_text(
            f"INSTRUMENTATION_STATUS: i1_result=pushStateSignals: {trace}\n"
            "INSTRUMENTATION_STATUS: i1_result=pushStateHistory: size=2, index=1, /i1-push.html?step=timer\n"
            f"INSTRUMENTATION_STATUS: shell_result=T-15 DNS: screen=Page,error=Network:Dns,loading=false,id=7; {trace}\n"
            "INSTRUMENTATION_STATUS_CODE: 0\n"
        )
        notices = self.notice_text(self.annotate(HEALTHY, "success"))
        self.assertIn("I-1 pushStateSignals: History-0-", notices)
        self.assertIn("I-1 pushStateHistory: size=2, index=1", notices)
        self.assertIn("History-49-", notices)
        self.assertIn("T-15 DNS: screen=Page,error=Network:Dns,loading=false,id=7", notices)
        self.assertIn("T-15 refused: NOT TESTED", notices)

    def test_a_fatal_exception_names_the_process_and_the_first_five_stack_lines(self) -> None:
        shutil.copy(FIXTURES / "logcat-fatal.txt", self.out / "logcat.txt")
        summary = HEALTHY.replace("Result: 0", "- **FAIL** logcat contains a FATAL EXCEPTION\n1")

        errors = self.error_text(self.annotate(summary, "failure"))

        self.assertIn("FATAL EXCEPTION: main; Process: dev.tvbrowse.browser, PID: 4321", errors)
        self.assertIn("    java.lang.IllegalStateException: attach() must run in Activity.onCreate", errors)
        self.assertIn("    at androidx.compose.ui.viewinterop.AndroidView_androidKt.AndroidView", errors)
        self.assertNotIn("ComposerImpl.doCompose", errors)
        self.assertIn(
            "FATAL EXCEPTION: DefaultDispatcher-worker-1; Process: com.google.android.tvlauncher, PID: 5555", errors
        )

    def test_a_failed_t8_describes_the_window_before_and_after_the_keys(self) -> None:
        (self.out / "t8-before.xml").write_text(T8_BEFORE)
        (self.out / "t8-window.xml").write_text("")
        summary = HEALTHY.replace("Result: 0", "- **FAIL** T-8 gmsReleaseLike: no refusal message\n1")

        errors = self.error_text(self.annotate(summary, "failure"))

        self.assertIn(
            "t8-before.xml: 2 nodes; focused: nothing; text fields: text='' focused=false; texts: TVBrowse", errors
        )
        self.assertIn("t8-window.xml: 0 bytes, no window hierarchy (uiautomator dump failed)", errors)


if __name__ == "__main__":
    unittest.main()
