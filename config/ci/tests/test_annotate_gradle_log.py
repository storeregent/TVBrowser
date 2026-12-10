"""Long detekt output remains visible in bounded CI annotations."""
import subprocess
import tempfile
import unittest
from pathlib import Path


class GradleAnnotationsTest(unittest.TestCase):
    def test_detekt_findings_are_split_without_losing_the_tail(self) -> None:
        script = Path(__file__).resolve().parents[1] / "annotate_gradle_log.sh"
        with tempfile.TemporaryDirectory() as directory:
            log = Path(directory) / "gradle.log"
            findings = "".join(f"  Wrapping - finding {i} " + "x" * 190 + "\n" for i in range(30))
            log.write_text(
                "* What went wrong:\n> detekt failed (exit 2) with 30 finding(s):\n"
                + findings + "* Try:\n",
            )
            result = subprocess.run(["bash", str(script), str(log)], text=True, capture_output=True, check=True)
            details = [line for line in result.stdout.splitlines() if "detekt findings part" in line]
            self.assertGreater(len(details), 1)
            self.assertIn("finding 0", "\n".join(details))
            self.assertIn("finding 29", "\n".join(details))
            self.assertTrue(all(len(line) < 3000 for line in details))
