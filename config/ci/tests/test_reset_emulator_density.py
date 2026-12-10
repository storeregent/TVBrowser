"""CI cleanup must not leave a simulated display density on the emulator."""
import os
import subprocess
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "reset_emulator_density.sh"


class DensityResetTest(unittest.TestCase):
    def test_reset_is_verified_and_failure_is_reported(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            adb = root / "adb"
            adb.write_text(
                "#!/bin/sh\n"
                "if [ \"$4\" = reset ]; then [ \"$FAIL_RESET\" = 1 ] && exit 1; touch \"$STATE\"; exit 0; fi\n"
                "echo 'Physical density: 320'\n"
                "[ -e \"$STATE\" ] || echo 'Override density: 213'\n"
            )
            adb.chmod(0o755)
            env = {**os.environ, "PATH": f"{root}:{os.environ['PATH']}", "STATE": str(root / "reset")}
            success = subprocess.run(["bash", str(SCRIPT)], env=env, capture_output=True, text=True, check=False)
            self.assertEqual(success.returncode, 0, success.stderr)
            (root / "reset").unlink()
            failure = subprocess.run(
                ["bash", str(SCRIPT)], env={**env, "FAIL_RESET": "1"}, capture_output=True, text=True, check=False,
            )
            self.assertNotEqual(failure.returncode, 0)


if __name__ == "__main__":
    unittest.main()
