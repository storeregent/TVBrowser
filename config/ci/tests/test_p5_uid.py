"""A P5 counter with no verified owner rule or malformed data must not claim zero calls."""

import unittest

from config.ci.p5_uid import packets

HOOK = "-A OUTPUT -m owner --uid-owner 10123 -j TVBROWSE_P5\n"
CHAIN = """Chain TVBROWSE_P5 (1 references)
    pkts      bytes target     prot opt in     out     source               destination
       0          0 RETURN     all  --  *      *       0.0.0.0/0            0.0.0.0/0
"""


class UidCounterTest(unittest.TestCase):
    def test_zero_and_nonzero_packets(self) -> None:
        self.assertEqual(0, packets(10123, HOOK, CHAIN))
        nonzero = CHAIN.replace("       0          0 RETURN", "      12       1250 RETURN")
        self.assertEqual(12, packets(10123, HOOK, nonzero))

    def test_missing_wrong_or_ambiguous_counter_fails_closed(self) -> None:
        for uid, hook, chain in (
            (10123, "", CHAIN),
            (10124, HOOK, CHAIN),
            (10123, HOOK + HOOK, CHAIN),
            (10123, HOOK, ""),
            (10123, HOOK, CHAIN.replace("Chain TVBROWSE_P5", "Chain OTHER")),
            (10123, HOOK, CHAIN.replace("RETURN", "ACCEPT")),
            (10123, HOOK, CHAIN + CHAIN),
        ):
            with self.subTest(uid=uid, hook=hook, chain=chain), self.assertRaises(ValueError):
                packets(uid, hook, chain)
