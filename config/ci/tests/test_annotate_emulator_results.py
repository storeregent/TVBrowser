"""Fail-first proof for config/ci/annotate_emulator_results.sh: one outcome annotation per result, and a
missing SUMMARY.md is BLOCKED (infra), not FAIL (Lead review R1 + R4)."""

from __future__ import annotations

import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
SCRIPT = ROOT / "config" / "ci" / "annotate_emulator_results.sh"

HEALTHY = """## Emulator smoke, API 36 (emulator evidence)
- PASS HomeSmokeTest: OK (1 test)
- PASS cold start gmsReleaseLike (am start -S -W TotalTime, ms): 900 812 805 830 790; median 812
Result: 0 failure(s)
"""


class AnnotateEmulatorResultsTest(unittest.TestCase):
    def annotate(self, summary: str | None, outcome: str) -> list[str]:
        out = Path(tempfile.mkdtemp())
        if summary is not None:
            (out / "SUMMARY.md").write_text(summary)
        result = subprocess.run(
            ["bash", str(SCRIPT), "36", str(out), outcome], capture_output=True, text=True, check=True
        )
        return result.stdout.splitlines()

    def outcome_line(self, lines: list[str]) -> str:
        outcomes = [line for line in lines if " title=emulator API 36 - " in line.split("::")[1]]
        self.assertEqual(1, len(outcomes), lines)
        return outcomes[0]

    def test_no_summary_after_a_failed_emulator_step_is_blocked(self) -> None:
        line = self.outcome_line(self.annotate(None, "failure"))

        self.assertTrue(line.startswith("::error title=emulator API 36 - BLOCKED (infra)::no SUMMARY.md"), line)

    def test_no_summary_after_a_skipped_step_is_blocked(self) -> None:
        line = self.outcome_line(self.annotate(None, "skipped"))

        self.assertIn("BLOCKED (infra)::the smoke step did not run", line)

    def test_every_summary_line_is_a_notice_and_a_full_pass_is_pass(self) -> None:
        lines = self.annotate(HEALTHY, "success")

        self.assertIn("::notice title=emulator API 36::PASS HomeSmokeTest: OK (1 test)", lines)
        self.assertIn(
            "::notice title=emulator API 36::PASS cold start gmsReleaseLike (am start -S -W TotalTime, ms): "
            "900 812 805 830 790; median 812",
            lines,
        )
        self.assertEqual("::notice title=emulator API 36 - PASS::every check passed", self.outcome_line(lines))

    def test_a_fail_line_is_fail(self) -> None:
        summary = HEALTHY.replace("Result: 0", "- **FAIL** Back on Home: still resumed after 15 s\nResult: 1")

        line = self.outcome_line(self.annotate(summary, "failure"))

        self.assertEqual(
            "::error title=emulator API 36 - FAIL::1 failing check(s); "
            "first: FAIL Back on Home: still resumed after 15 s",
            line,
        )

    def test_a_blocked_line_wins_over_fail(self) -> None:
        summary = "- **FAIL** HomeSmokeTest\n- **BLOCKED (infra)** adb lost at step 4 (cold start x5)\n"

        line = self.outcome_line(self.annotate(summary, "failure"))

        self.assertEqual(
            "::error title=emulator API 36 - BLOCKED (infra)::BLOCKED (infra) adb lost at step 4 (cold start x5)", line
        )

    def test_a_script_cut_off_without_a_result_is_blocked(self) -> None:
        summary = HEALTHY.replace("Result: 0 failure(s)\n", "")

        line = self.outcome_line(self.annotate(summary, "cancelled"))

        self.assertIn("BLOCKED (infra)::the smoke script stopped before the end", line)


if __name__ == "__main__":
    unittest.main()
