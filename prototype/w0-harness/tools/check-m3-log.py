#!/usr/bin/env python3
"""Assert actual W0H events, not driver intent. Used by the blocking C-suite."""
import json
import sys
from pathlib import Path


def events(path):
    result = []
    for line in Path(path).read_text(errors='replace').splitlines():
        try:
            item = json.loads(line[line.index('{'):])
            result.append((item['event'], item.get('data', {})))
        except (ValueError, KeyError):
            continue
    return result


def check(path, mode, policy=0, case=''):
    rows = events(path)
    def data(event):
        return [d for e, d in rows if e == event]
    if mode == 'popup':
        decisions = data('POPUP_DECISION')
        assert decisions, 'no native onCreateWindow decision'
        expected = 'block_gesture_expired' if case in ('delayed', 'c30') else 'confirm' if case == 'cross' else 'allow'
        assert any(d['decision'] == expected and d['policy'] == policy and d['scenario'] == case for d in decisions), decisions
        cap = 3 if policy == 1 else 2
        for event, d in rows:
            if event.startswith('POPUP_'):
                assert d.get('liveInstances', 0) <= cap, (event, d)
        if case in ('delayed', 'c30'):
            assert any(d['gestureAgeMs'] > 800 for d in decisions)
            assert not data('POPUP_WEBVIEW_CREATED') and not data('POPUP_NEW_TAB')
        else:
            first = data('POPUP_FIRST_URL')
            assert first and all(d['firstUrl'] == d['url'] and d['firstUrl'] for d in first), 'missing/incorrect observed first navigation'
            observed = first[0]['firstUrl']
            assert all(d.get('firstUrl') in (None, observed) for e, d in rows if e.startswith('POPUP_')), 'first navigation URL changed'
            expected_host = 'w0-secondary.invalid' if case in ('cross', 'redirect') else 'appassets.androidplatform.net'
            assert any(d['url'] == f'https://{expected_host}/assets/m3/target.html' for d in data('POPUP_PAGE_FINISHED')), 'no final popup target finished'
            if policy == 3:
                assert data('POPUP_NEW_TAB') and not data('POPUP_WEBVIEW_CREATED'), 'policy 3 used transport'
            else:
                assert data('POPUP_WEBVIEW_CREATED'), 'no transport-backed popup'
                assert any(d['liveInstances'] == cap for d in data('POPUP_WEBVIEW_CREATED')), 'policy did not exercise its live-instance cap'
            if case in ('cross', 'redirect'):
                assert data('POPUP_CONFIRM_OFFERED'), 'cross-origin escaped confirmation'
                assert any(d['decision'] == 'allow' for d in data('POPUP_CONFIRM_RESULT'))
            if case == 'opener':
                assert data('POPUP_OPENER_UNAVAILABLE' if policy == 3 else 'POPUP_OPENER_ROUNDTRIP'), 'opener outcome missing'
        assert not data('NON_LOCAL_REQUEST'), 'lab attempted network'
    elif mode == 'normal_blank':
        base = 'https://appassets.androidplatform.net/assets/m3/'
        finished = data('PAGE_FINISHED')
        sources = [d for d in finished if d['url'] == base + 'normal-blank.html']
        targets = [d for d in finished if d['url'] == base + 'target.html']
        assert sources and targets, 'normal source/target did not finish'
        source, target = sources[0], targets[-1]
        assert source['tabId'] is not None and source['tabId'] == target['tabId'], 'target opened a different tab'
        assert source['viewId'] is not None and source['viewId'] == target['viewId'], 'target opened a different WebView'
        assert all(d['multipleWindows'] is False and d['popupLabActive'] is False for d in (source, target)), 'normal tab retained lab settings'
        assert not any(e.startswith('POPUP_') for e, _ in rows), 'normal navigation entered popup lab'
        assert not data('NON_LOCAL_REQUEST'), 'normal fixture attempted network'
    elif mode in ('fresh', 'exit'):
        snapshots = data('NETWORK_SNAPSHOT')
        assert snapshots and all(d['totalNonLocalRequests'] == 0 for d in snapshots)
        if mode == 'exit':
            assert all(not d['offlineLab'] for d in snapshots), 'lab network lockout leaked into a normal tab'
    elif mode == 'airplane':
        assert data('AIRPLANE_TEST') and all(d['nonLocalRequests'] == 0 and d['offlineLab'] for d in data('AIRPLANE_TEST'))
    elif mode == 'safe':
        applied = data('SAFE_BROWSING_APPLIED')
        assert applied and all(d['featureSupported'] and isinstance(d['afterReadback'], bool) for d in applied), 'no effective runtime readback'
        assert any(d['requested'] is False and d['afterReadback'] is False for d in applied), 'disable did not apply'
        if any(d['flavor'] == 'standard' for d in applied):
            assert any(d['requested'] is True and d['runtimeEnableEffective'] is True for d in applied), 'standard enable ineffective'
        for requested in (True, False):
            assert any(d['requested'] is requested and 'before' in d and 'afterReadback' in d and
                       'runtimeEnableEffective' in d for d in applied), applied
    elif mode == 'block':
        assert any(d['decision'] == 'block' for d in data('POPUP_CONFIRM_RESULT'))
        assert not data('POPUP_PAGE_FINISHED'), 'blocked cross-origin page executed'
    elif mode == 'focus':
        titles = {d['title'] for d in data('TEST_ENTRY_FOCUS')}
        for title in ('Popup policy 1 / 2 / 3', 'Popup: same origin', 'Popup: cross origin',
                      'Popup: delayed 1200 ms', 'Popup: target blank', 'Popup: redirect chain',
                      'Popup: C-30 popunder + redirect', 'Popup: opener round-trip',
                      'Airplane test (local)', 'Network counter snapshot', 'Safe Browsing runtime toggle',
                      'Service-worker probe + test blocklist', 'Test blocklist on / off',
                      'SW run: with client', 'SW run: without client', 'SW stop and restore',
                      'Cursor mode (basic)', 'Cursor injection: touch / mouse'):
            assert title in titles, (title, titles)
    else:
        raise AssertionError(mode)


if __name__ == '__main__':
    try:
        check(sys.argv[1], sys.argv[2], int(sys.argv[3]) if len(sys.argv) > 3 else 0,
              sys.argv[4] if len(sys.argv) > 4 else '')
    except (AssertionError, KeyError) as exc:
        print('FAIL:', exc, file=sys.stderr)
        sys.exit(1)
