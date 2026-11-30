#!/usr/bin/env python3
"""Explicit M2.6 CI-only network probe; never blocks harness acceptance."""
import json
import os
from pathlib import Path
import re
import urllib.error
import urllib.request

page = Path('harness/src/main/assets/m2-video.html').read_text()
url = re.search(r'src="(https://[^"]+\.mp4)"', page)[1]
results = []
for method in ('HEAD', 'GET'):
    try:
        request = urllib.request.Request(url, method=method, headers={
            'User-Agent': 'W0Harness-CI-source-check/0.4.1', **({'Range': 'bytes=0-0'} if method == 'GET' else {})})
        with urllib.request.urlopen(request, timeout=35) as response:
            row = dict(method=method, status=response.status, contentType=response.headers.get('Content-Type', ''), finalUrl=response.url)
            results.append(row)
            if row['status'] in (200, 206) and row['contentType'].split(';')[0].strip().lower() == 'video/mp4':
                break  # Never read/download the movie body.
    except (OSError, urllib.error.URLError) as exc:
        results.append(dict(method=method, error=str(exc)))
ok = any(r.get('status') in (200, 206) and r.get('contentType', '').split(';')[0].strip().lower() == 'video/mp4' for r in results)
message = f"M2.6 video source {'PASS' if ok else 'UNVERIFIED'} (CI network only, not playback): {url} {json.dumps(results)}"
print('::notice::' + message)
if os.environ.get('GITHUB_STEP_SUMMARY'):
    with open(os.environ['GITHUB_STEP_SUMMARY'], 'a') as summary:
        summary.write('\n### M2.6 video source (nonblocking)\n' + message + '\n')
