"""The CI-only baseline transformation must isolate the package but preserve component classes."""
import subprocess
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "prepare_baseline.py"


class PrepareBaselineTest(unittest.TestCase):
    def test_changes_only_application_id_and_component_qualification(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            manifest = root / "app/src/main/AndroidManifest.xml"
            manifest.parent.mkdir(parents=True)
            build = root / "app/build.gradle.kts"
            build.write_text('applicationId = "dev.tvbrowse.browser"\n')
            manifest.write_text('android:name=".TvBrowseApplication"\nandroid:name=".MainActivity"\n')
            subprocess.run(["python3", str(SCRIPT), str(root)], check=True)
            self.assertEqual('applicationId = "dev.tvbrowse.browser.baseline"\n', build.read_text())
            self.assertEqual(
                'android:name="dev.tvbrowse.browser.TvBrowseApplication"\n'
                'android:name="dev.tvbrowse.browser.MainActivity"\n',
                manifest.read_text(),
            )
            self.assertNotEqual(0, subprocess.run(["python3", str(SCRIPT), str(root)], capture_output=True).returncode)
