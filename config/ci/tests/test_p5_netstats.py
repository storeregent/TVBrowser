"""Netstats UID histories count only tag-zero bytes and reject unreliable deltas."""
import unittest

from config.ci.p5_netstats import deltas, total_bytes


class NetstatsTest(unittest.TestCase):
    def test_history_formats_and_tag_filter(self) -> None:
        stats = """UID stats:
  Complete history:
  ident=[wifi] uid=10123 set=DEFAULT tag=0x0
    NetworkStatsHistory: bucketDuration=7200
      st=100 rb=12 rp=1 tb=7 tp=2
  ident=[wifi] uid=10123 set=FOREGROUND tag=0x0
      bucketStart=200 rxBytes=5 rxPackets=1 txBytes=6 txPackets=1
  ident=[wifi] uid=10123 set=DEFAULT tag=0x42
      st=100 rb=999 tb=999
UID tag stats:
  ident=[wifi] uid=10123 set=DEFAULT tag=0x0
      st=100 rb=999 tb=999
"""
        self.assertEqual(30, total_bytes(stats, 10123))
        self.assertEqual(0, total_bytes(stats, 10124))
        self.assertEqual((30, 0), deltas("UID stats:\n  Complete history:\n", stats, stats, 10123))
        with self.assertRaises(ValueError):
            deltas(stats, "UID stats:\n  Complete history:\n", stats, 10123)
        with self.assertRaises(ValueError):
            total_bytes("Permission Denial", 10123)
        with self.assertRaises(ValueError):
            total_bytes("UID stats:\n Complete history:\n ident=[x] uid=10123 set=DEFAULT tag=0x0\n st=1 rb=2", 10123)
