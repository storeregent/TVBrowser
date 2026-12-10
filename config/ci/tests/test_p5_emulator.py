"""Run the actual P5 shell harness against fake adb, synthetic pcap and a fake clock, never an emulator."""
from __future__ import annotations

import ipaddress
import os
import struct
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from config.ci.tests.test_p5_pcap import pcap

ROOT = Path(__file__).resolve().parents[3]
SCRIPT = ROOT / "config/ci/p5_emulator.sh"
FAKE_ADB = ROOT / "config/test-fixtures/emulator/fake_adb.py"


class P5EmulatorTest(unittest.TestCase):
    def setUp(self) -> None:
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.bin = self.root / "bin"
        self.bin.mkdir()
        self.state = self.root / "state"
        self.state.mkdir()
        adb = self.bin / "adb"
        adb.write_text(f'#!/usr/bin/env bash\nexec python3 -B "{FAKE_ADB}" "$@"\n')
        adb.chmod(0o755)
        clock = self.bin / "python3"
        clock.write_text(
            '#!/usr/bin/env bash\n'
            'if [ "$1" = "-c" ] && [ "$2" = "import time; print(time.time())" ]; then\n'
            '  n=0; [ ! -f "$FAKE_ADB_DIR/clock" ] || n=$(cat "$FAKE_ADB_DIR/clock")\n'
            '  n=$((n+1)); echo "$n" > "$FAKE_ADB_DIR/clock"\n'
            '  echo 100\n'
            'else\n'
            f'  exec "{sys.executable}" "$@"\n'
            'fi\n',
        )
        clock.chmod(0o755)
        self.proxy = self.root / "proxy.jsonl"
        self.proxy.write_text('{"time": 99, "host": "203.0.113.10", "port": 80, "control": true}\n')
        self.capture = self.root / "capture.pcap"
        header = b"\xd4\xc3\xb2\xa1" + struct.pack("<HHIIII", 2, 4, 0, 0, 65535, 1)
        ethernet = b"\0" * 12 + b"\x08\x00"
        ip = (bytes.fromhex("450000180000000040060000") + ipaddress.ip_address("10.0.2.15").packed
              + ipaddress.ip_address("203.0.113.10").packed)
        frame = ethernet + ip + struct.pack("!HH", 1234, 80)
        self.control = header + struct.pack("<IIII", 99, 0, len(frame), len(frame)) + frame
        self.capture.write_bytes(self.control)
        self.expected = self.root / "expected.json"
        self.expected.write_text((ROOT / "config/ci/p5-expected.json").read_text())

    def run_p5(self, **env_overrides: str) -> subprocess.CompletedProcess[str]:
        environment = dict(os.environ)
        environment.update(
            PATH=f"{self.bin}{os.pathsep}{environment['PATH']}",
            FAKE_ADB_DIR=str(self.state),
            FAKE_ADB_VERSION_NAME="test+abc1234",
        )
        environment.update(env_overrides)
        collected = subprocess.run(
            ["bash", str(SCRIPT), "gms.apk", "gms-test.apk", "nogms.apk", "nogms-test.apk",
             str(self.root / "out"), str(self.proxy), str(self.capture)],
            env=environment, text=True, capture_output=True, timeout=30, check=False,
        )
        if collected.returncode:
            return collected
        final = subprocess.run(
            [sys.executable, str(ROOT / "config/ci/p5_finalize.py"), "--out", str(self.root / "out"),
             "--capture", str(self.capture), "--proxy", str(self.proxy), "--expected", str(self.expected),
             ],
            env=environment, text=True, capture_output=True, timeout=30, check=False,
        )
        return subprocess.CompletedProcess(
            final.args, final.returncode, collected.stdout + final.stdout, collected.stderr + final.stderr,
        )

    def test_milestone_runs_first_run_before_p5_even_if_smoke_fails(self) -> None:
        apks = self.root / "apks"
        apks.mkdir()
        for name in (
            "tvbrowse-abc1234-gms-debug.apk", "app-gms-debug-androidTest.apk",
            "tvbrowse-abc1234-nogms-debug.apk", "app-nogms-debug-androidTest.apk",
            "tvbrowse-abc1234-gms-releaseLike.apk", "tvbrowse-main-56e7b7f-baseline.apk",
        ):
            (apks / name).write_text("apk")
        properties = (ROOT / "gradle.properties").read_text().splitlines()
        version = next(line.split("=", 1)[1] for line in properties if line.startswith("tvbrowse.versionName="))
        environment = dict(os.environ)
        environment.update(
            PATH=f"{self.bin}{os.pathsep}{environment['PATH']}",
            FAKE_ADB_DIR=str(self.state),
            FAKE_ADB_VERSION_NAME=f"{version}+abc1234",
            FAKE_ADB_LOGCAT=str(ROOT / "config/test-fixtures/strictmode/clean-logcat.txt"),
            FAKE_ADB_REFUSAL="Only web addresses that start with http or https can be opened",
            FAKE_ADB_FIRST_RUN_FAIL="1",
            TVBROWSE_WAIT_CEILING_S="2",
            TVBROWSE_COLD_START_SPACING_S="0",
        )
        out = self.root / "milestone"
        result = subprocess.run(
            ["bash", str(ROOT / "config/ci/emulator_milestone.sh"), str(apks), str(out), "36",
             str(self.proxy), str(self.capture)],
            env=environment, text=True, capture_output=True, timeout=60, check=False,
        )
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        self.assertEqual("1", (out / "smoke-exit.txt").read_text().strip())
        self.assertEqual("0", (out / "p5-exit.txt").read_text().strip())
        calls = (self.state / "calls.txt").read_text().splitlines()
        first = next(i for i, call in enumerate(calls) if "WelcomeFirstRunTest" in call)
        p5_run = next(i for i, call in enumerate(calls) if "P5ProbeTest" in call)
        self.assertLess(first, p5_run)
        clear = next(i for i, call in enumerate(calls) if "shell pm clear dev.tvbrowse.browser" in call)
        self.assertLess(clear, first)
        self.assertFalse(any("P5ProbeTest" in call for call in calls[:first]))

    def test_two_flavors_and_netstats_are_required(self) -> None:
        result = self.run_p5()
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertIn('P5 gms welcome:', result.stdout)
        self.assertIn('P5 nogms home:', result.stdout)
        calls = (self.state / "calls.txt").read_text()
        self.assertIn("shell nc -w 5 203.0.113.10 80", calls)
        self.assertLess(calls.index("shell nc -w 5 203.0.113.10 80"), calls.index("P5ProbeTest"))
        self.assertEqual(2, calls.count("P5ProbeTest"))
        self.assertEqual(2, calls.count("shell dumpsys netstats --poll"))
        self.assertNotIn("adb root", calls)

    def test_api36_package_uid_precedes_dumpsys_and_is_reported(self) -> None:
        result = self.run_p5(FAKE_ADB_PACKAGE_UID_OUTPUT="package:dev.tvbrowse.browser uid:10123",
                             FAKE_ADB_DUMPSYS_UID_FIELD="appId")
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertIn("P5 gms UID: 10123", result.stdout)
        self.assertIn('"uid": 10123', result.stdout)
        calls = (self.state / "calls.txt").read_text()
        self.assertIn("shell cmd package list packages -U dev.tvbrowse.browser", calls)
        self.assertNotIn("shell dumpsys package dev.tvbrowse.browser", calls)

    def test_uid_fallback_supports_both_dumpsys_formats(self) -> None:
        for field in ("userId", "appId"):
            with self.subTest(field=field):
                result = self.run_p5(FAKE_ADB_PACKAGE_UID_OUTPUT="package:other uid:12345",
                                     FAKE_ADB_DUMPSYS_UID_FIELD=field)
                self.assertEqual(0, result.returncode, result.stdout + result.stderr)
                self.assertIn("P5 nogms UID: 10123", result.stdout)
                self.assertIn("shell dumpsys package dev.tvbrowse.browser", (self.state / "calls.txt").read_text())

    def test_unsupported_package_uid_command_uses_fallback(self) -> None:
        result = self.run_p5(FAKE_ADB_PACKAGE_UID_FAIL="1", FAKE_ADB_DUMPSYS_UID_FIELD="userId")
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertIn("P5 gms UID: 10123", result.stdout)
        self.assertIn("shell dumpsys package dev.tvbrowse.browser", (self.state / "calls.txt").read_text())

    def test_missing_or_invalid_uid_fails_closed(self) -> None:
        result = self.run_p5(FAKE_ADB_PACKAGE_UID_OUTPUT="package:dev.tvbrowse.browser uid:0",
                             FAKE_ADB_DUMPSYS_UID_FIELD="none")
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        self.assertIn("FAIL P5 gms app UID unavailable", result.stdout)
        self.assertNotIn("P5ProbeTest", (self.state / "calls.txt").read_text())

    def test_missing_proxy_or_pcap_control_cannot_pass(self) -> None:
        self.proxy.write_text("")
        result = self.run_p5()
        self.assertEqual(3, result.returncode, result.stdout + result.stderr)
        self.assertIn("proxy saw control: no", result.stdout)
        self.assertIn("pcap saw control: yes", result.stdout)
        self.assertIn("failed sensor(s): proxy", result.stdout)

    def test_pcap_control_absent_and_both_absent_are_reported_independently(self) -> None:
        self.capture.write_bytes(self.control[:24])
        result = self.run_p5()
        self.assertEqual(3, result.returncode, result.stdout + result.stderr)
        self.assertIn("proxy saw control: yes", result.stdout)
        self.assertIn("pcap saw control: no", result.stdout)
        self.assertIn("failed sensor(s): pcap", result.stdout)
        self.proxy.write_text("")
        result = self.run_p5()
        self.assertEqual(3, result.returncode, result.stdout + result.stderr)
        self.assertIn("failed sensor(s): proxy, pcap", result.stdout)

    def test_destinations_are_info_not_an_ip_allowlist_gate(self) -> None:
        self.capture.write_bytes(self.control + pcap()[24:])
        result = self.run_p5()
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertIn('"destinations_info": ["ip:8.8.8.8:17:53"]', result.stdout)
        self.assertIn('app-UID positive control: {"status": "PASS"', result.stdout)

    def test_zero_or_failed_app_uid_positive_control_is_blocked(self) -> None:
        for env in ({"FAKE_ADB_CONTROL_UID_BYTES": "0"}, {"FAKE_ADB_CONTROL_RESPONSE": "request failed"}):
            with self.subTest(env=env):
                result = self.run_p5(**env)
                self.assertEqual(3, result.returncode, result.stdout + result.stderr)
                self.assertIn("BLOCKED (evidence) P5 gms app-UID positive control", result.stdout)
                self.assertIn("BLOCKED (evidence) P5 nogms app-UID positive control", result.stdout)

    def test_nonzero_home_uid_bytes_fail(self) -> None:
        result = self.run_p5(FAKE_ADB_HOME_UID_BYTES="10")
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        self.assertIn('"status": "FAIL", "uid": 10123, "uid_bytes": 10', result.stdout)

    def test_nonzero_welcome_uid_bytes_fail(self) -> None:
        result = self.run_p5(FAKE_ADB_UID_BYTES="1")
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        self.assertIn('"status": "FAIL"', result.stdout)

    def test_packet_without_uid_ownership_is_info(self) -> None:
        self.capture.write_bytes(self.control + pcap()[24:])
        result = self.run_p5()
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertIn('"status": "PASS"', result.stdout)
        self.assertIn("ip:8.8.8.8:17:53", result.stdout)
