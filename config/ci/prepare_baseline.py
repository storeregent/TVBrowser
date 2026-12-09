#!/usr/bin/env python3
"""Isolate a checked-out main baseline's applicationId for same-emulator A/B timing.

Only the disposable CI checkout is changed. Explicit component names preserve the original app classes;
code, resources, build type and signing are unchanged. The source tree under review is never modified.
"""
from pathlib import Path
import sys


def replace_exactly_once(path: Path, old: str, new: str) -> None:
    source = path.read_text()
    if source.count(old) != 1:
        raise ValueError(f"expected exactly one {old!r} in {path}")
    path.write_text(source.replace(old, new))


def prepare(root: Path) -> None:
    replace_exactly_once(
        root / "app/build.gradle.kts",
        'applicationId = "dev.tvbrowse.browser"',
        'applicationId = "dev.tvbrowse.browser.baseline"',
    )
    manifest = root / "app/src/main/AndroidManifest.xml"
    for name in ("TvBrowseApplication", "MainActivity"):
        replace_exactly_once(manifest, f'android:name=".{name}"', f'android:name="dev.tvbrowse.browser.{name}"')


if __name__ == "__main__":
    prepare(Path(sys.argv[1]))
