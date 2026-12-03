#!/usr/bin/env python3
"""Shared blocking assertions for real emulator evidence and host controls."""
import json
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

BASE='https://appassets.androidplatform.net/assets/'
A=BASE+'m27/timer.html'
B=BASE+'m28/slow.html'

def rows(path):
    result=[]
    for line in Path(path).read_text(errors='replace').splitlines():
        try: result.append(json.loads(line[line.index('{'):]))
        except (ValueError, json.JSONDecodeError): pass
    return result

def hud(path):
    texts=[n.get('text','') for n in ET.parse(path).iter('node')]
    # Only the HUD's address text, not page content or Home URL entry.
    assert B in texts or 'Loading · '+B in texts, 'HUD lacks requested B URL'
    assert not any(A in t for t in texts), 'HUD still shows previous A URL'

def focus(log):
    evidence=[r['data'] for r in rows(log) if r.get('event')=='FULLSCREEN_FOCUS']
    assert evidence, 'no FULLSCREEN_FOCUS evidence'
    assert any(d.get('hasFocus') and d.get('inCustom') and d.get('depth',0)>0
               and d.get('target') not in ('android.widget.FrameLayout', None) for d in evidence), \
        'focus is wrapper or not a verified descendant: '+repr(evidence)

def keys(log):
    data=rows(log)
    delivered=[r['data'] for r in data if r.get('event')=='FULLSCREEN_KEY']
    for code, via in ((22,'direct'),(23,'short_replay')):
        for action in ('DOWN','UP'):
            assert any(d.get('keyCode')==code and d.get('action')==action and d.get('via')==via and
                       d.get('delivered') and d.get('inCustom') for d in delivered), (code,action,via,delivered)
    assert any(r.get('event')=='FULLSCREEN_HIDE' for r in data), 'no fullscreen hide'
    assert any(r.get('event')=='FULLSCREEN_RETURN_FOCUS' and r['data'].get('hasFocus') for r in data), 'no exit focus'
    assert not any(r.get('event')=='HUD_TOGGLED' and r['data'].get('trigger')=='long_ok' for r in data), 'fullscreen hold toggled HUD'

if __name__=='__main__':
    mode=sys.argv[1]
    try: {'a':hud,'focus':focus,'keys':keys}[mode](sys.argv[2])
    except AssertionError as error:
        print(f'M28_{mode.upper()}_ASSERT_FAIL: {error}');sys.exit(1)
    print(f'M28 {mode} assertions PASS')
