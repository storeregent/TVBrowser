"""Fail-first proof for the P-3 StrictMode gate: the scanner must find the app violations in a sample log
and must report nothing for a log with only other-app violations."""

from __future__ import annotations

import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "config" / "ci"))

import strictmode_scan  # noqa: E402 - importable only after the sys.path line above

FIXTURES = ROOT / "config" / "test-fixtures" / "strictmode"


def _lines(name: str) -> list[str]:
    return (FIXTURES / name).read_text(encoding="utf-8").splitlines()


class StrictModeScanTest(unittest.TestCase):
    def test_finds_every_app_violation_in_both_log_formats(self) -> None:
        violations = strictmode_scan.app_violations(_lines("violations-logcat.txt"))

        self.assertEqual(
            [
                "StrictMode policy violation; ~duration=32 ms: android.os.strictmode.DiskReadViolation",
                (
                    "A resource was acquired at attached stack trace but never released. "
                    "See java.io.Closeable for information on avoiding resource leaks."
                ),
                (
                    "StrictMode policy violation; ~duration=12 ms: "
                    "android.os.StrictMode$StrictModeNetworkViolation: policy=65599 violation=4"
                ),
            ],
            [violation.header for violation in violations],
        )
        self.assertEqual(
            "at dev.tvbrowse.browser.MainActivity.onCreate(MainActivity.kt:24)",
            violations[0].first_frame("dev.tvbrowse"),
        )

    def test_interleaved_lines_of_other_tags_do_not_split_a_stack(self) -> None:
        blocks = strictmode_scan.strictmode_blocks(_lines("violations-logcat.txt"))

        self.assertEqual(4, len(blocks))
        self.assertEqual(5, len(blocks[0].lines))

    def test_other_app_violations_and_other_tags_are_not_app_violations(self) -> None:
        lines = _lines("clean-logcat.txt")

        self.assertEqual(1, len(strictmode_scan.strictmode_blocks(lines)))
        self.assertEqual([], strictmode_scan.app_violations(lines))

    def test_exit_codes(self) -> None:
        self.assertEqual(1, strictmode_scan.main([str(FIXTURES / "violations-logcat.txt")]))
        self.assertEqual(0, strictmode_scan.main([str(FIXTURES / "clean-logcat.txt")]))
        self.assertEqual(2, strictmode_scan.main([str(FIXTURES / "missing.txt")]))


if __name__ == "__main__":
    unittest.main()
