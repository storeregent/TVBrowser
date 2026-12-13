"""Execute the fixed page query against controlled DOM visibility cases."""
import shutil
import subprocess
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]


class FocusVisibilityTest(unittest.TestCase):
    @unittest.skipUnless(shutil.which("node"), "Node.js is required for the DOM mock")
    def test_label_hidden_ancestor_contents_shadow_and_frame(self):
        result = subprocess.run(
            ["node", "config/ci/tests/focus_visibility_mock.js"],
            cwd=ROOT,
            capture_output=True,
            text=True,
            check=False,
        )
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
