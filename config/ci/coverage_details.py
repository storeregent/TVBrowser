#!/usr/bin/env python3
"""Publish JaCoCo's missing source lines where fast-job artifacts cannot be downloaded."""
import sys
import xml.etree.ElementTree as ET

root = ET.parse(sys.argv[1]).getroot()
for package in root.findall("package"):
    for source in package.findall("sourcefile"):
        missed = [line.get("nr") for line in source.findall("line") if int(line.get("mi", "0")) > 0]
        if missed:
            path = f"{package.get('name')}/{source.get('name')}"
            print(f"::notice title=Core coverage detail::{path}: missing instructions on lines {', '.join(missed)}")
