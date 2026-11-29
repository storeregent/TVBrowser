#!/usr/bin/env python3
"""M2.4 emulator assertions; actual native logs, not successful adb sends."""
import json
from pathlib import Path
import sys


def events(path):
    result = []
    for line in Path(path).read_text(errors='replace').splitlines():
        try:
            row = json.loads(line[line.index('{'):])
            result.append((row['event'], row.get('data', {})))
        except (ValueError, KeyError):
            continue
    return result


def check(held_path, short_path):
    held = events(held_path)
    detected = [d for e, d in held if e == 'LONG_OK_DETECTED']
    assert [d['keyCode'] for d in detected] == [23, 23, 66, 66], detected
    assert all(d['durationMs'] >= 600 and d['phase'] == 'held' for d in detected), detected
    # Prove the toggle happened in the held DOWN stream, not on release.
    active = None
    toggled = False
    awaiting_hud = False
    completed = 0
    for event, d in held:
        if event == 'KEY_EVENT' and d['keyCode'] in (23, 66):
            if d['action'] == 'DOWN' and d['repeat'] == 0:
                assert active is None, 'new press before previous UP'
                active = d['keyCode']; toggled = False
            elif d['action'] == 'UP':
                assert active == d['keyCode'] and toggled and not awaiting_hud, 'UP before held toggle/HUD'
                active = None; completed += 1
        elif event == 'LONG_OK_DETECTED':
            assert active == d['keyCode'] and not toggled, 'late or duplicate toggle'
            toggled = True; awaiting_hud = True
        elif event == 'HUD_TOGGLED':
            assert active is not None and toggled and awaiting_hud, 'HUD changed after UP'
            awaiting_hud = False
    assert completed == 4 and active is None, 'incomplete held input stream'
    hud = [d for e, d in held if e == 'HUD_TOGGLED']
    assert [d['visible'] for d in hud] == [False, True, False, True], hud
    assert all(d['trigger'] == 'long_ok' for d in hud), hud
    assert [e for e, _ in held if e in ('LONG_OK_DETECTED', 'HUD_TOGGLED')] == ['LONG_OK_DETECTED', 'HUD_TOGGLED'] * 4
    for key in (23, 66):
        assert any(e == 'KEY_EVENT' and d['keyCode'] == key and d['action'] == 'DOWN' and d['repeat'] > 0 for e, d in held), 'no injected repeat'
    assert not any(e == 'CONSOLE' and d.get('message') == 'W0_M24_CLICK' for e, d in held), 'held press clicked page'
    assert not any(e in ('BACK_DISPATCH', 'ACTIVITY_DESTROY', 'TAB_OPENED', 'LOAD_URL') for e, _ in held), 'held press activated HUD/navigation'
    short = events(short_path)
    assert sum(e == 'CONSOLE' and d.get('message') == 'W0_M24_CLICK' for e, d in short) == 1, 'short-OK positive control failed'
    assert not any(e == 'LONG_OK_DETECTED' for e, _ in short), 'short OK toggled HUD'


if __name__ == '__main__':
    try:
        check(sys.argv[1], sys.argv[2])
    except (AssertionError, KeyError) as exc:
        print('FAIL:', exc, file=sys.stderr)
        sys.exit(1)
