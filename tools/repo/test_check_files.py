#!/usr/bin/env python3
"""Tests for tools/repo/check_files.py. Each test builds a throw-away git repository.

Run: python3 -m unittest tools/repo/test_check_files.py -v
"""

from __future__ import annotations

import os
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
SCRIPT = HERE / "check_files.py"
ONE_MIB = 1024 * 1024


class CheckFilesTest(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp = Path(tempfile.mkdtemp(prefix="check-files-"))
        self.repo = self.tmp / "repo"
        (self.repo / "tools" / "repo").mkdir(parents=True)
        shutil.copy(SCRIPT, self.repo / "tools" / "repo" / "check_files.py")
        self.git("init", "-q")
        self.write("README.md", b"x\n")
        self.write("tools/repo/file_allowlist.txt", b"app/signing/debug.keystore  # FD-10\n")
        self.commit("base")
        self.base = self.git("rev-parse", "HEAD").strip()

    def tearDown(self) -> None:
        shutil.rmtree(self.tmp, ignore_errors=True)

    def git(self, *args: str) -> str:
        env = {**os.environ, "GIT_AUTHOR_NAME": "t", "GIT_AUTHOR_EMAIL": "t@t",
               "GIT_COMMITTER_NAME": "t", "GIT_COMMITTER_EMAIL": "t@t"}
        return subprocess.run(["git", *args], cwd=self.repo, env=env, check=True,
                              capture_output=True, text=True).stdout

    def write(self, rel: str, data: bytes) -> None:
        path = self.repo / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)

    def commit(self, message: str) -> None:
        self.git("add", "-A", "-f")
        self.git("commit", "-q", "-m", message)

    def run_check(self, *args: str) -> subprocess.CompletedProcess[str]:
        env = {k: v for k, v in os.environ.items() if k != "GITHUB_ACTIONS"}
        return subprocess.run([sys.executable, "tools/repo/check_files.py", *args], cwd=self.repo,
                              env=env, capture_output=True, text=True)

    def assert_blocked(self, rel: str, data: bytes, rule: str) -> None:
        self.write(rel, data)
        self.commit(f"add {rel}")
        result = self.run_check("--base", self.base)
        self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
        self.assertIn(f"ERROR {rule}: {rel}", result.stdout)

    def test_clean_change_passes(self) -> None:
        self.write("docs/a.md", b"hello\n")
        self.commit("doc")
        result = self.run_check("--base", self.base)
        self.assertEqual(result.returncode, 0, result.stdout)
        self.assertIn("0 violation(s)", result.stdout)

    def test_apk_blocked(self) -> None:
        self.assert_blocked("app/app-debug.apk", b"PK\x03\x04apk", "build-output")

    def test_aab_blocked(self) -> None:
        self.assert_blocked("out/app.aab", b"PK\x03\x04aab", "build-output")

    def test_build_dir_blocked(self) -> None:
        self.assert_blocked("app/build/outputs/x.txt", b"x\n", "build-output")

    def test_gradle_dir_blocked(self) -> None:
        self.assert_blocked(".gradle/8.10/x.lock", b"x\n", "build-output")

    def test_local_properties_blocked(self) -> None:
        self.assert_blocked("local.properties", b"sdk.dir=/x\n", "build-output")

    def test_keystore_blocked(self) -> None:
        self.assert_blocked("app/release.keystore", b"\xfe\xed\xfe\xed", "keystore")

    def test_jks_blocked(self) -> None:
        self.assert_blocked("upload.jks", b"\xfe\xed\xfe\xed", "keystore")

    def test_fd10_debug_keystore_allowed(self) -> None:
        self.write("app/signing/debug.keystore", b"\xfe\xed\xfe\xed")
        self.commit("FD-10 debug keystore")
        result = self.run_check("--base", self.base)
        self.assertEqual(result.returncode, 0, result.stdout)

    def test_large_binary_blocked(self) -> None:
        self.assert_blocked("assets/big.bin", b"\0" * (ONE_MIB + 1), "large-binary")

    def test_binary_at_limit_passes(self) -> None:
        self.write("assets/limit.bin", b"\0" * ONE_MIB)
        self.commit("exactly 1 MiB")
        self.assertEqual(self.run_check("--base", self.base).returncode, 0)

    def test_large_text_is_notice_only(self) -> None:
        self.write("logs/big.txt", b"line\n" * (ONE_MIB // 5 + 10))
        self.commit("big text log")
        result = self.run_check("--base", self.base)
        self.assertEqual(result.returncode, 0, result.stdout)
        self.assertIn("NOTICE large-text: logs/big.txt", result.stdout)

    def test_allowlisted_large_binary_passes(self) -> None:
        self.write("tools/repo/file_allowlist.txt", b"assets/big.bin  # approved\n")
        self.write("assets/big.bin", b"\0" * (ONE_MIB + 1))
        self.commit("allow-listed binary")
        self.assertEqual(self.run_check("--base", self.base).returncode, 0)

    def test_existing_file_on_base_not_rechecked_in_pr_mode(self) -> None:
        self.write("assets/old.bin", b"\0" * (ONE_MIB + 1))
        self.commit("old binary")
        new_base = self.git("rev-parse", "HEAD").strip()
        self.write("docs/b.md", b"b\n")
        self.commit("unrelated")
        self.assertEqual(self.run_check("--base", new_base).returncode, 0)
        self.assertEqual(self.run_check("--all").returncode, 1)

    def test_bad_base_is_usage_error(self) -> None:
        self.assertEqual(self.run_check("--base", "no-such-ref").returncode, 2)


if __name__ == "__main__":
    unittest.main()
