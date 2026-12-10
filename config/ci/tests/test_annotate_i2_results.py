"""I-2 observations must be visible to the Lead even without artifact access."""
import tempfile
import unittest
from pathlib import Path

from config.ci.annotate_i2_results import annotations


class I2AnnotationsTest(unittest.TestCase):
    def test_missing_observations_are_blocked(self):
        with tempfile.TemporaryDirectory() as directory:
            self.assertIn("BLOCKED", "\n".join(annotations("36", Path(directory))))

    def test_all_observations_are_in_the_notices(self):
        with tempfile.TemporaryDirectory() as directory:
            out = Path(directory)
            (out / "instrumentation.txt").write_text(
                'INSTRUMENTATION_STATUS: i2_result=viewport baseline meta: {"innerWidth":1280}\n'
                'INSTRUMENTATION_STATUS: i2_result=pointer mouse close: received=true\n'
                'INSTRUMENTATION_STATUS: i2_result=scroll inner: changed=true\n'
            )
            text = "\n".join(annotations("36", out))
            self.assertIn('"innerWidth":1280', text)
            self.assertIn("pointer mouse close", text)
            self.assertIn("scroll inner", text)
            self.assertIn("BLOCKED", text)  # An incomplete table is never a decision.

    def test_api_26_is_not_mislabeled_missing(self):
        self.assertIn("API 36", "\n".join(annotations("26", Path("."))))
