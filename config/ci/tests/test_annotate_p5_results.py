"""P5 annotation cannot turn missing or unreviewed evidence into a pass."""
import tempfile
import unittest
from pathlib import Path

from config.ci.annotate_p5_results import annotations


class P5AnnotationsTest(unittest.TestCase):
    def test_missing_or_unclassified_is_blocked_and_app_traffic_fails(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            out = Path(directory)
            self.assertIn("BLOCKED", annotations("36", out)[0])
            (out / "p5-summary.txt").write_text("P5 gms: unclassified\n")
            (out / "p5-exit.txt").write_text("3")
            self.assertIn("BLOCKED", annotations("36", out)[-1])
            (out / "p5-exit.txt").write_text("1")
            self.assertIn("FAIL", annotations("36", out)[-1])
            (out / "p5-exit.txt").write_text("0")
            self.assertIn("BLOCKED", annotations("36", out)[-1])

    def test_only_both_zero_packet_results_can_pass(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            out = Path(directory)
            (out / "p5-exit.txt").write_text("0")
            (out / "p5-summary.txt").write_text(
                'P5 gms: {"app_packets": 0, "status": "PASS"}\n'
                'P5 nogms: {"app_packets": 0, "status": "PASS"}\n',
            )
            self.assertIn("PASS", annotations("36", out)[-1])
            (out / "p5-summary.txt").write_text((out / "p5-summary.txt").read_text() + "percent%test\n")
            self.assertIn("%25", annotations("36", out)[0])
            (out / "p5-summary.txt").write_text((out / "p5-summary.txt").read_text().replace('"PASS"', '"BLOCKED"'))
            self.assertIn("BLOCKED", annotations("36", out)[-1])
