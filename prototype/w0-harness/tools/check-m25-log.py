#!/usr/bin/env python3
"""F2 blocking native log check. Local stand-ins, not remote site/device evidence."""
import importlib.util
from pathlib import Path
import sys

spec = importlib.util.spec_from_file_location('m24_events', Path(__file__).with_name('check-m24-log.py'))
m24 = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m24)
BASE = 'https://appassets.androidplatform.net/assets/m25/'


def check(path):
    rows = m24.events(path)
    def data(event):
        return [d for e, d in rows if e == event]
    roots = data('HOME_NAV_ROOT')
    assert [r['url'] for r in roots] == [BASE+'example.html', BASE+'wikipedia.html'], roots
    assert all(r['stackSize'] == 1 and r['index'] == 0 for r in roots)
    assert roots[0]['tabId'] == roots[1]['tabId'], 'Home opened a different tab'
    finished = [d['url'] for d in data('PAGE_FINISHED')]
    expected = [BASE+n+'.html' for n in ('example', 'wikipedia', 'english', 'wikipedia')]
    assert finished == expected, finished
    backs = data('BACK_DISPATCH')
    assert [(d['screen'], d['handledBy']) for d in backs] == [
        ('Browser', 'screen_navigation'), ('Browser', 'webview_history'),
        ('Browser', 'screen_navigation'), ('Home', 'activity_finish')], backs
    assert [d['canGoBack'] for d in backs] == [False, True, False, False], backs
    stack = data('STACK_NAV')
    assert len(stack) == 1 and stack[0]['expected'] == BASE+'wikipedia.html'
    assert data('ACTIVITY_DESTROY') and data('ACTIVITY_DESTROY')[-1]['isFinishing'] is True
    assert not data('NON_LOCAL_REQUEST') and not data('RECEIVED_ERROR')
    assert not any(e.startswith(('POPUP_', 'SW_PROBE_')) for e, _ in rows), 'Home navigation entered lab'


if __name__ == '__main__':
    try:
        check(sys.argv[1])
    except (AssertionError, KeyError, IndexError) as exc:
        print('FAIL:', exc, file=sys.stderr)
        sys.exit(1)
