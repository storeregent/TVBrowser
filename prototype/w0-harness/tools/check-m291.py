#!/usr/bin/env python3
"""Additional passive range/seekability evidence. M2.9 outcome assertions unchanged."""
import json
from pathlib import Path
import sys
import time


def evidence(path):
    states, ranges, results = [], [], []
    for line in Path(path).read_text(errors='replace').splitlines():
        try:
            row = json.loads(line[line.index('{'):])
            data = row.get('data', {})
            msg = data.get('message', '')
            if msg.startswith('M29_STATE '):
                states.append(json.loads(msg.split(' ', 1)[1]))
            if row.get('event') == 'MEDIA_RANGE':
                ranges.append(data)
            if row.get('event') == 'FULLSCREEN_MEDIA':
                results.append(data)
        except (ValueError, KeyError):
            pass
    return states, ranges, results


def covering(states):
    return [s for s in states if s.get('fullscreen') and s.get('duration') == 25
            and any(r['start'] <= .05 and r['end'] >= 24.95 for r in s.get('seekable', []))]


if __name__ == '__main__':
    mode, path = sys.argv[1:3]
    end = time.monotonic() + (5 if mode == 'seekable' else 0)
    while True:
        states, ranges, results = evidence(path)
        good = covering(states)
        if good or time.monotonic() >= end:
            break
        time.sleep(.1)
    assert good, 'No fullscreen passive seekable range covering [0,25]'
    if mode == 'final':
        assert any(r['status'] == 206 for r in ranges), 'No real media 206 response observed'
        events = {s.get('event') for s in states}
        assert {'seeking', 'seeked'} <= events, ('missing passive seek events', events)
    print('::notice::M291_RANGE_EVIDENCE ' + json.dumps({'seekableState': good[-1], 'ranges': ranges,
          'mediaResults': results if mode == 'final' else [],
          'seekEvents': [s for s in states if s.get('event') in ('seeking', 'seeked')]}))
