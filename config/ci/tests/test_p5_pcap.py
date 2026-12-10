"""Synthetic pcap fixtures: endpoint extraction is not UID attribution."""

import ipaddress
import struct
import tempfile
import unittest
from pathlib import Path

from config.ci.p5_pcap import Endpoint, read_pcap


def pcap_frame() -> bytes:
    ethernet = b"\0" * 12 + b"\x08\x00"
    ip = (
        bytes.fromhex("4500001c0000000040110000")
        + ipaddress.ip_address("10.0.2.15").packed
        + ipaddress.ip_address("8.8.8.8").packed
    )
    udp = struct.pack("!HHHH", 1234, 53, 8, 0)
    return ethernet + ip + udp


def pcap() -> bytes:
    frame = pcap_frame()
    header = b"\xd4\xc3\xb2\xa1" + struct.pack("<HHIIII", 2, 4, 0, 0, 65535, 1)
    return header + struct.pack("<IIII", 123, 0, len(frame), len(frame)) + frame


class PcapTest(unittest.TestCase):
    def test_extracts_udp_destination_only_in_capture_window(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "traffic.pcap"
            path.write_bytes(pcap())
            self.assertEqual({Endpoint("10.0.2.15", "8.8.8.8", 17, 53)}, read_pcap(path, 122, 124))
            self.assertEqual(set(), read_pcap(path, 124, 125))

    def test_incomplete_capture_does_not_become_a_zero_call_pass(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "traffic.pcap"
            for data in (b"", pcap()[:-1], pcap()[:30]):
                path.write_bytes(data)
                with self.subTest(size=len(data)), self.assertRaises(ValueError):
                    read_pcap(path, 122, 124)
