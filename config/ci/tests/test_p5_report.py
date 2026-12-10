"""Network endpoints without UID ownership must never be passed off as OS traffic."""

import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from p5_report import classify  # noqa: E402

from config.ci.tests.test_p5_pcap import pcap


class P5ClassificationTest(unittest.TestCase):
    def test_unknown_destination_and_welcome_bytes_fail(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            capture, proxy = Path(directory) / "capture.pcap", Path(directory) / "proxy.jsonl"
            capture.write_bytes(pcap())
            proxy.write_text('{"time": 123, "host": "unknown.example", "port": 443}\n')
            args = (capture, proxy, 122.0, 124.0, {"10.0.2.15"})
            result = classify(0, *args, set())
            self.assertEqual("FAIL", result.status)
            self.assertIn("proxy:unknown.example:443", result.unclassified)
            self.assertIn("ip:8.8.8.8:17:53", result.unclassified)
            self.assertEqual("FAIL", classify(1, *args, set()).status)
            self.assertEqual("PASS", classify(0, *args, set(result.observed)).status)
            self.assertEqual("PASS", classify(42, *args, set(result.observed), require_zero=False).status)

    def test_missing_evidence_never_passes(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "missing"
            with self.assertRaises(ValueError):
                classify(-1, path, path, 1.0, 2.0, {"10.0.2.15"}, set())
            with self.assertRaises(FileNotFoundError):
                classify(0, path, path, 1.0, 2.0, {"10.0.2.15"}, set())
