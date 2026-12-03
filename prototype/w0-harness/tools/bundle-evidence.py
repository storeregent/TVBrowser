#!/usr/bin/env python3
"""One upload, truthful host/device evidence. Called from each run script's EXIT trap."""
import argparse
import json
from pathlib import Path
import re
import shutil
import subprocess
import tarfile


def bundle(folder, rc):
    folder = Path(folder).resolve()
    folder.mkdir(parents=True, exist_ok=True)
    rows = []
    result_file = folder / 'results.tsv'
    if result_file.exists():
        for line in result_file.read_text().splitlines():
            status, _, label = line.partition('\t')
            rows.append(f'| {label.replace("|", "/")} | {status} |')
    if not rows or rc:
        rows.append(f'| Driver exit / incomplete sequence (rc={rc}) | FAIL |')
    shas = set()
    for path in folder.rglob('*'):
        if path.is_file() and path.suffix in ('.txt', '.jsonl', '.log'):
            text = path.read_text(errors='replace')
            shas.update(re.findall(r'"gitSha"\s*:\s*"([^"]+)"', text))
            for line in text.splitlines():
                if '"FULLSCREEN_READY"' in line:
                    shas.update(re.findall(r'"sha"\s*:\s*"([^"]+)"', line))
    props = folder / 'device-props.txt'
    text = '# Harness run evidence\n\nEmulator or device provenance is recorded below; no W0 protocol PASS is inferred.\n\n'
    text += 'Build SHA (app session header): ' + (', '.join(sorted(shas)) or 'UNVERIFIED — no session header captured') + '\n\n'
    text += '| Marker / check | Status |\n|---|---|\n' + '\n'.join(rows) + '\n\n## Device properties\n```text\n'
    text += (props.read_text(errors='replace') if props.exists() else 'UNVERIFIED — no properties captured') + '\n```\n'
    (folder / 'SUMMARY.md').write_text(text)
    if shutil.which('zip'):
        archive = folder.with_name(folder.name + '.zip')
        archive.unlink(missing_ok=True)
        subprocess.run(['zip', '-qr', str(archive), folder.name], cwd=folder.parent, check=True)
    else:
        archive = folder.with_name(folder.name + '.tar.gz')
        with tarfile.open(archive, 'w:gz') as out:
            out.add(folder, arcname=folder.name)
    return archive


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('folder')
    parser.add_argument('--rc', type=int, default=0)
    args = parser.parse_args()
    print(bundle(args.folder, args.rc))
