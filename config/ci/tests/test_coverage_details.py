"""Checks that a JaCoCo report's uncovered source lines are visible in CI annotations."""
import subprocess
import tempfile
import unittest
from pathlib import Path


class CoverageDetailTest(unittest.TestCase):
    def test_only_lines_with_missed_instructions_are_reported(self):
        xml = """<report><package name="example"><sourcefile name="Policy.kt">
        <line nr="10" mi="0" ci="4"/><line nr="11" mi="1" ci="0"/>
        <line nr="12" mi="2" ci="2"/></sourcefile></package></report>"""
        script = Path(__file__).resolve().parents[1] / "coverage_details.py"
        with tempfile.TemporaryDirectory() as tmp:
            report = Path(tmp) / "report.xml"
            report.write_text(xml)
            output = subprocess.check_output(["python3", str(script), str(report)], text=True)
        self.assertEqual(
            "::notice title=Core coverage detail::example/Policy.kt: missing instructions on lines 11, 12\n",
            output,
        )

    def test_total_counters_are_visible_even_if_the_fast_job_fails(self):
        xml = '<report><counter type="LINE" missed="5" covered="95"/>' \
            '<counter type="BRANCH" missed="20" covered="80"/></report>'
        script = Path(__file__).resolve().parents[1] / "coverage_details.py"
        with tempfile.TemporaryDirectory() as tmp:
            report = Path(tmp) / "report.xml"
            report.write_text(xml)
            output = subprocess.check_output(["python3", str(script), str(report)], text=True)
        self.assertEqual(
            "::notice title=Core coverage total::LINE: 95/100 (95.0%)\n"
            "::notice title=Core coverage total::BRANCH: 80/100 (80.0%)\n",
            output,
        )
