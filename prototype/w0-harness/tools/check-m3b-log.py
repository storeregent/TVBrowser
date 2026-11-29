#!/usr/bin/env python3
"""Blocking M3b native + DOM evidence; an adb success never satisfies these gates."""
import importlib.util
from pathlib import Path
import sys

spec = importlib.util.spec_from_file_location('m3_events', Path(__file__).with_name('check-m3-log.py'))
m3 = importlib.util.module_from_spec(spec)
spec.loader.exec_module(m3)


def check(path, mode):
    rows = m3.events(path)
    def data(event):
        return [d for e, d in rows if e == event]
    def messages(text):
        return [d for d in data('CONSOLE') if d.get('message') == text and
                d.get('source') == 'https://appassets.androidplatform.net/assets/m3b/cursor.html']
    assert not data('NON_LOCAL_REQUEST'), 'main WebView attempted nonlocal resource'
    assert not data('CURSOR_INJECTION_UNAVAILABLE'), 'mouse action-button API unavailable; not a mouse PASS'
    assert not data('SW_PROBE_ERROR') and not data('SW_GUARD_RETAINED'), 'probe error/unclean lifecycle'
    if mode == 'defaults':
        state = data('TEST_BLOCKLIST_STATE')
        assert state and state[-1]['enabled'] is False and state[-1]['cursorEnabled'] is False
        assert state[-1]['cursorMode'] == 'synthetic_touch' and state[-1]['swApiTouched'] is False
        assert 0 < state[-1]['count'] <= 20
        assert all(h.endswith('.invalid') for h in state[-1]['hosts'])
    elif mode == 'sw':
        features = data('SW_FEATURES')
        assert features and len(features[-1]) == 3
        if data('SW_PROBE_SKIPPED'):
            assert not all(features[-1].values()), 'supported/broken provider must FAIL, not silently skip'
            assert all(d['reason'] == 'required_SERVICE_WORKER_feature_unsupported' for d in data('SW_PROBE_SKIPPED'))
            assert not data('SW_PROBE_STARTED') and not data('SW_PROBE_RESULT')
            print('NOT TESTED: SW interception comparison; unsupported feature skip handler verified')
            return
        assert all(features[-1].values()) and data('SW_PROBE_READY')
        results = data('SW_PROBE_RESULT')
        assert len(results) == 3, results
        for result, (enabled, client, count, status) in zip(results, ((False, True, 0, 503), (True, False, 0, -1), (True, True, 2, 403))):
            assert result['blocklistEnabled'] is enabled and result['clientEnabled'] is client, result
            assert result['attempts'] == 2 and result['workerBlocked'] == count and result['mainBlocked'] == 0, result
            assert result['networkLoadsBlocked'] is True and result['statuses'] == [status, status], result
        assert len(data('SW_BLOCKED')) == 2
        stopped = data('SW_PROBE_STOPPED')
        assert stopped and stopped[-1]['clientRemoved'] is True and stopped[-1]['restoredNetworkBlock'] is False
    elif mode in ('cursor_touch', 'cursor_mouse'):
        expected = 'synthetic_touch' if mode == 'cursor_touch' else 'mouse_hover'
        assert any(d['mode'] == expected and d['samples'] > 0 for d in data('CURSOR_FRAME_STATS')), 'no moving frame samples for model'
        injections = data('CURSOR_INJECT')
        assert len(injections) == 1 and injections[0]['mode'] == expected
        assert injections[0]['source'] == (0x1002 if mode == 'cursor_touch' else 0x2002)
        assert (injections[0]['downAction'], injections[0]['upAction'], injections[0]['actionButton']) == ((0, 1, 0) if mode == 'cursor_touch' else (11, 12, 1)), 'wrong touch/mouse button protocol'
        assert injections[0]['downAccepted'] is True and injections[0]['upAccepted'] is True
        assert len(messages('W0_CURSOR_CLICK')) == 1, 'no DOM click at cursor'
        if mode == 'cursor_mouse':
            assert injections[0]['hoverAccepted'] is True
            assert messages('W0_CURSOR_HOVER'), 'no DOM mouse move'
    elif mode == 'cursor_motion':
        moves = data('CURSOR_MOVE')
        assert any(d['repeat'] >= 10 and d['source'] == 'adb' for d in moves), moves
        assert any(d['source'] == 'key' for d in moves), 'real D-pad did not move cursor'
        base = next(d['stepPx'] for d in moves if d['repeat'] == 0)
        assert any(d['stepPx'] == base * 4 for d in moves if d['repeat'] >= 10), 'no acceleration'
        frames = data('CURSOR_FRAME_STATS')
        assert any(d['samples'] > 0 and d['p95Ms'] >= d['p50Ms'] > 0 and
                   d['samples'] == d['under16_7'] + d['from16_7to33_3'] + d['over33_3'] for d in frames), frames
        center = data('CURSOR_CENTER')[-1]
        assert center['width'] > 0 and center['height'] > 0
        assert all(0 <= d['x'] < center['width'] and 0 <= d['y'] < center['height'] for d in moves)
    elif mode == 'cursor_keys':
        long = data('LONG_OK_DETECTED')
        assert len(long) == 2 and {d['keyCode'] for d in long} == {23, 66}
        assert all(d['durationMs'] >= 600 for d in long)
        toggles = data('HUD_TOGGLED')
        assert len(toggles) == 4 and [d['visible'] for d in toggles] == [True, False, True, False]
        assert [d['trigger'] for d in toggles] == ['long_ok', 'menu_key', 'long_ok', 'menu_key']
        assert not data('CURSOR_INJECT') and not messages('W0_CURSOR_CLICK'), 'held OK injected a click'
    elif mode == 'cursor_focus':
        toggles = data('CURSOR_TOGGLED')
        assert [d['enabled'] for d in toggles] == [False, True], 'Blue did not toggle cursor off/on'
        assert not data('CURSOR_MOVE') and not data('CURSOR_INJECT'), 'focus mode swallowed D-pad'
        assert any(d['keyCode'] == 22 for d in data('KEY_EVENT'))
    elif mode == 'exit':
        state = data('TEST_BLOCKLIST_STATE')[-1]
        assert state['enabled'] is False and state['cursorEnabled'] is False
        assert data('PAGE_FINISHED') and not data('SW_PROBE_STARTED')
    else:
        raise AssertionError(mode)


if __name__ == '__main__':
    try:
        check(sys.argv[1], sys.argv[2])
    except (AssertionError, KeyError, IndexError, StopIteration) as exc:
        print('FAIL:', exc, file=sys.stderr)
        sys.exit(1)
