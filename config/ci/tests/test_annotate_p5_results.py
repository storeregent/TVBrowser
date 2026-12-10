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
            self.assertIn("FAIL", annotations("36", out)[-1])

    def test_uid_is_visible_in_annotations_on_failure(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            out = Path(directory)
            (out / "p5-exit.txt").write_text("1")
            (out / "p5-summary.txt").write_text(
                'P5 gms UID: 10123\nP5 gms welcome: {"uid": 10123, "status": "FAIL"}\n',
            )
            published = "\n".join(annotations("36", out))
            self.assertIn("P5 gms UID: 10123", published)
            self.assertIn('"uid": 10123', published)
            self.assertIn("FAIL", published)

    def test_long_summary_is_published_in_full_without_truncation(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            out = Path(directory)
            (out / "p5-exit.txt").write_text("1")
            (out / "p5-summary.txt").write_text("A" * 30000 + "LAST-ENDPOINT\n")
            published = "\n".join(annotations("36", out))
            self.assertIn("part 11", published)
            self.assertIn("LAST-ENDPOINT", published)
            self.assertIn("FAIL", published)

    def test_all_phases_both_zero_and_positive_controls_are_required(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            out = Path(directory)
            (out / "p5-exit.txt").write_text("0")
            (out / "p5-summary.txt").write_text(
                'P5 gms welcome: {"uid_bytes": 0, "status": "PASS"}\n'
                'P5 gms home: {"uid_bytes": 0, "status": "PASS"}\n'
                'P5 nogms welcome: {"uid_bytes": 0, "status": "PASS"}\n'
                'P5 nogms home: {"uid_bytes": 0, "status": "PASS"}\n'
                'P5 gms app-UID positive control: {"status": "PASS", "uid_bytes": 10}\n'
                'P5 nogms app-UID positive control: {"status": "PASS", "uid_bytes": 10}\n',
            )
            self.assertIn("PASS", annotations("36", out)[-1])
            complete = (out / "p5-summary.txt").read_text()
            (out / "p5-summary.txt").write_text(complete.replace('"uid_bytes": 0', '"uid_bytes": 1', 1))
            self.assertIn("FAIL", annotations("36", out)[-1])
            (out / "p5-summary.txt").write_text(complete.replace("P5 nogms app-UID positive control:", "missing"))
            self.assertIn("FAIL", annotations("36", out)[-1])
            (out / "p5-summary.txt").write_text(complete.replace('"uid_bytes": 10', '"uid_bytes": 0', 1))
            self.assertIn("FAIL", annotations("36", out)[-1])
            (out / "p5-summary.txt").write_text(complete + "percent%test\n")
            self.assertIn("%25", annotations("36", out)[0])
            (out / "p5-summary.txt").write_text((out / "p5-summary.txt").read_text().replace('"PASS"', '"BLOCKED"'))
            self.assertIn("FAIL", annotations("36", out)[-1])
