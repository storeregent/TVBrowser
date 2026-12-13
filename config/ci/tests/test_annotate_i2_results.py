"""I-2 observations must be visible to the Lead even without artifact access."""
import tempfile
import unittest
from pathlib import Path

from config.ci.annotate_i2_results import (
    CURSOR_PREFIX,
    I3_PREFIX,
    UA_CH_PREFIX,
    annotations,
    auxiliary_annotations,
    i3_annotations,
    ua_ch_annotations,
)


class I2AnnotationsTest(unittest.TestCase):
    def test_missing_observations_are_blocked(self):
        with tempfile.TemporaryDirectory() as directory:
            self.assertIn("BLOCKED", "\n".join(annotations("36", Path(directory))))

    def test_all_observations_are_in_the_notices(self):
        with tempfile.TemporaryDirectory() as directory:
            out = Path(directory)
            (out / "instrumentation.txt").write_text(
                'INSTRUMENTATION_STATUS: i2_result=viewport baseline meta: {"innerWidth":1280}\n'
                'INSTRUMENTATION_STATUS: i2_result=pointer mouse close: received=true\n'
                'INSTRUMENTATION_STATUS: i2_result=scroll inner: changed=true\n'
            )
            text = "\n".join(annotations("36", out))
            self.assertIn('"innerWidth":1280', text)
            self.assertIn("pointer mouse close", text)
            self.assertIn("scroll inner", text)
            self.assertIn("BLOCKED", text)  # An incomplete table is never a decision.

    def test_all_candidates_and_ime_rows_are_required_and_visible(self):
        targets = ("hover-menu", "select", "text", "link", "frame", "close")
        labels = [
            *(f"viewport {trial} {page}" for trial in (
                "baseline", "wide-overview-auto", "display-density-213",
            ) for page in ("meta", "no-meta")),
            *(f"pointer {candidate} {target}" for candidate in ("A-hover", "A2", "B", "C") for target in targets),
            "IME A2", "IME B", "IME C", "scroll inner", "scroll outer-target", "touch-drag inner", "mouse dispatch",
        ]
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "instrumentation.txt"
            def check(items):
                path.write_text("".join(
                    f"INSTRUMENTATION_STATUS: i2_result={label}: down=1 up=1 click=1 pointerType=touch\n"
                    for label in items
                ))
                return "\n".join(annotations("36", Path(directory)))
            complete = check(labels)
            self.assertNotIn("BLOCKED", complete)
            for label in labels:
                self.assertIn(label, complete)
            for missing in ("pointer A-hover close", "pointer A2 close", "pointer C frame", "IME C"):
                partial = check([label for label in labels if label != missing])
                self.assertIn("BLOCKED", partial)
                self.assertIn(missing, partial)

    def test_realistic_larger_candidate_output_fits_annotation_capacity(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "instrumentation.txt"
            # Realistic event details on 24 distinct target rows, not one repeated tiny message.
            targets = ("hover-menu", "select", "text", "link", "frame", "close")
            labels = [
                *(f"pointer {candidate} {target}" for candidate in ("A-hover", "A2", "B", "C")
                  for target in targets),
                *(f"viewport {trial} {page}" for trial in (
                    "baseline", "wide-overview-auto", "display-density-213",
                ) for page in ("meta", "no-meta")),
                "IME A2", "IME B", "IME C", "scroll inner", "scroll outer-target", "touch-drag inner", "mouse dispatch",
            ]
            path.write_text("".join(
                f"INSTRUMENTATION_STATUS: i2_result={label}: "
                + "pointerdown=1 pointerup=1 click=1 pointerType=touch details="
                + "x" * (600 if label.startswith(("pointer ", "IME ")) else 150) + "\n"
                for label in labels
            ))
            text = "\n".join(annotations("36", Path(directory)))
            self.assertNotIn("BLOCKED", text)
            for label in labels:
                self.assertIn(label, text)

    def test_annotation_parts_preserve_whole_rows(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "instrumentation.txt"
            path.write_text(
                "INSTRUMENTATION_STATUS: i2_result=pointer A2 frame: " + "x" * 2760 + "\n"
                "INSTRUMENTATION_STATUS: i2_result=pointer C hover-menu: pointerdown=1 click=1\n"
            )
            notices = [line for line in annotations("36", Path(directory)) if line.startswith("::notice")]
            self.assertTrue(any("pointer C hover-menu: pointerdown=1 click=1" in line for line in notices))

    def test_oversized_and_excess_parts_are_blocked_not_silently_dropped(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "instrumentation.txt"
            path.write_text("INSTRUMENTATION_STATUS: i2_result=oversized: " + "x" * 3000 + "\n")
            self.assertIn("observation exceeded the per-part limit", "\n".join(annotations("36", Path(directory))))
            path.write_text("".join(
                f"INSTRUMENTATION_STATUS: i2_result=row {index}: " + "x" * 2700 + "\n"
                for index in range(11)
            ))
            self.assertIn("exceed annotation capacity", "\n".join(annotations("36", Path(directory))))

    def test_cursor_measurements_are_visible_to_the_lead(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "instrumentation.txt"
            path.write_text(
                "INSTRUMENTATION_STATUS: i2_result=viewport baseline meta: x\n"
                "INSTRUMENTATION_STATUS: cursor_result=T-33 meta innerWidth=960\n"
                "INSTRUMENTATION_STATUS: cursor_result=T-35 Janky frames: 2 (1.0%)\n"
            )
            text = "\n".join(auxiliary_annotations("36", Path(directory), CURSOR_PREFIX, "Cursor measurement"))
            self.assertIn("T-33 meta innerWidth=960", text)
            self.assertIn("T-35 Janky frames: 2 (1.0%25)", text)

    def test_ua_client_hints_get_their_own_annotation_and_missing_is_explicit(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "instrumentation.txt"
            path.write_text("INSTRUMENTATION_STATUS: i2_result=viewport baseline meta: x\n")
            self.assertIn("UA-CH - NOT TESTED", "\n".join(auxiliary_annotations("36", Path(directory), UA_CH_PREFIX, "UA-CH")))
            path.write_text(
                "INSTRUMENTATION_STATUS: i2_result=viewport baseline meta: x\n"
                'INSTRUMENTATION_STATUS: ua_ch_result=mobile=?0 platform=Linux js={"mobile":false}\n'
            )
            text = "\n".join(auxiliary_annotations("36", Path(directory), UA_CH_PREFIX, "UA-CH"))
            self.assertIn("::notice title=UA-CH::mobile=?0 platform=Linux", text)
            self.assertNotIn("UA-CH - NOT TESTED", text)

    def test_high_entropy_is_reported_separately_and_last_row_wins(self):
        with tempfile.TemporaryDirectory() as directory:
            out = Path(directory)
            (out / "instrumentation.txt").write_text(
                "INSTRUMENTATION_STATUS: ua_ch_result=old low\n"
                "INSTRUMENTATION_STATUS: ua_ch_high_result=old high\n"
                "INSTRUMENTATION_STATUS: ua_ch_result=mobile=?0\n"
                'INSTRUMENTATION_STATUS: ua_ch_high_result=getHighEntropyValues={"model":"",'
                '"platformVersion":"","architecture":"x86","bitness":"64"}\n'
            )
            text = "\n".join(ua_ch_annotations("36", out))
            self.assertIn("::notice title=UA-CH::mobile=?0", text)
            self.assertIn('::notice title=UA-CH high entropy::getHighEntropyValues=', text)
            for value in ('"model":""', '"platformVersion":""', '"architecture":"x86"', '"bitness":"64"'):
                self.assertIn(value, text)
            self.assertNotIn("old high", text)
            self.assertNotIn("old low", text)
            self.assertIn("API 36", "\n".join(ua_ch_annotations("26", out)))

    def test_each_workflow_step_emits_at_most_ten_notices(self):
        with tempfile.TemporaryDirectory() as directory:
            out = Path(directory)
            (out / "instrumentation.txt").write_text(
                "".join(f"{prefix}row {i}: " + "x" * 2700 + "\n"
                        for prefix in ("INSTRUMENTATION_STATUS: i2_result=",
                                       "INSTRUMENTATION_STATUS: cursor_result=",
                                       "INSTRUMENTATION_STATUS: ua_ch_result=") for i in range(12))
            )
            for lines in (annotations("36", out),
                          auxiliary_annotations("36", out, CURSOR_PREFIX, "Cursor measurement"),
                          auxiliary_annotations("36", out, UA_CH_PREFIX, "UA-CH")):
                self.assertLessEqual(sum(line.startswith("::notice") for line in lines), 10)

    def test_i3_probe_rows_are_reported_and_missing_phases_are_blocked(self):
        with tempfile.TemporaryDirectory() as directory:
            out = Path(directory)
            log = out / "instrumentation.txt"
            labels = (
                "P1 DDG 213 viewport", "P1 DDG 213 overflow", "P1 DDG default viewport",
                "P1 DDG default overflow", "P2 before tap", "P2 cursor OK 1", "P3 before BACK",
                "P3 after BACK 1",
            )
            log.write_text("".join(f"{I3_PREFIX}{label}: measured\n" for label in labels))
            text = "\n".join(i3_annotations("36", out))
            self.assertNotIn("BLOCKED", text)
            for label in labels:
                self.assertIn(label, text)
            log.write_text(f"{I3_PREFIX}P1 DDG 213 viewport: only one phase\n")
            self.assertIn("BLOCKED", "\n".join(i3_annotations("36", out)))

    def test_i3_partial_block_keeps_other_probe_results_visible(self):
        with tempfile.TemporaryDirectory() as directory:
            out = Path(directory)
            log = out / "instrumentation.txt"
            rows = (
                "P1 DDG 213: BLOCKED: innerWidth was outside the geometry gate",
                "P1 DDG default viewport: innerWidth=1280",
                "P1 DDG default overflow: top=[]",
                "P2 YouTube: cursor OK entered fullscreen",
                "P3 Back: one BACK exited fullscreen",
            )
            log.write_text("".join(f"{I3_PREFIX}{row}\n" for row in rows))

            notices = i3_annotations("36", out)
            text = "\n".join(notices)
            self.assertIn("P1 DDG 213: BLOCKED:", text)
            for row in rows[1:]:
                self.assertIn(row, text)
            self.assertFalse(any("Missing observations" in line for line in notices))

    def test_i3_api_26_is_not_mislabeled_missing(self):
        self.assertIn("API 36", "\n".join(i3_annotations("26", Path("."))))

    def test_api_26_is_not_mislabeled_missing(self):
        self.assertIn("API 36", "\n".join(annotations("26", Path("."))))
