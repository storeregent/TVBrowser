"""Parsing cold-start usability, not merely the initial placeholder frame."""

import unittest

from config.ci.fully_drawn import extract, millis


class FullyDrawnTest(unittest.TestCase):
    def test_units_and_component(self) -> None:
        self.assertEqual(432, millis("+432ms"))
        self.assertEqual(1_230, millis("+1s230ms"))
        self.assertEqual(62_003, millis("+1m2s3ms"))
        log = "noise\nI ActivityTaskManager: Fully drawn dev.tvbrowse.browser/.MainActivity: +1s230ms\n"
        self.assertEqual(1_230, extract(log, "dev.tvbrowse.browser/.MainActivity"))
        with self.assertRaises(ValueError):
            extract(log, "other/.MainActivity")

    def test_invalid_or_zero_durations_do_not_pass(self) -> None:
        for text in ("", "0ms", "missing", "12msbogus"):
            with self.subTest(text=text), self.assertRaises(ValueError):
                millis(text)
