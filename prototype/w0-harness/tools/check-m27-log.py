#!/usr/bin/env python3
"""Shared blocking timer assertions. Also used by the fail-first host model."""
import json
from pathlib import Path
import sys

TIMER = 'https://appassets.androidplatform.net/assets/m27/timer.html'

def events(path):
    rows=[]
    for line in Path(path).read_text(errors='replace').splitlines():
        try: rows.append(json.loads(line[line.index('{'):]))
        except ValueError: pass
    return rows

def check(rows, first_pid, second_pid):
    assert first_pid and first_pid == second_pid, ('process was replaced', first_pid, second_pid)
    loads=[r for r in rows if r['event']=='LOAD_URL' and r['data']['url']==TIMER]
    fired=[r for r in rows if r['event']=='CONSOLE' and r['data'].get('message')=='M27_TIMER_FIRED']
    assert len(fired)==2, f'expected two M27_TIMER_FIRED events, got {len(fired)} (paused timers after in-process relaunch)'
    assert len(loads)==2, loads
    for load,fire in zip(loads,fired):
        assert 0 <= fire['ts']-load['ts'] <= 5000, ('timer exceeded 5s', load,fire)
    assert sum(r['event']=='CONSOLE' and r['data'].get('message')=='M27_RAF_FIRED' for r in rows)==2
    processes=[r for r in rows if r['event']=='WEBVIEW_PROCESS']
    assert len(processes)==2 and all(str(r['data']['pid'])==str(first_pid) for r in processes), processes
    assert processes[0]['data']['activityInstance'] != processes[1]['data']['activityInstance']
    resumes=[r for r in rows if r['event']=='WEBVIEW_TIMERS' and r['data']['action']=='resume' and r['data']['applied'] is True]
    assert any(processes[1]['ts'] <= r['ts'] <= fired[1]['ts'] and r['data']['liveInstances']>0 for r in resumes), resumes
    assert any(r['event']=='WEBVIEW_TIMERS' and r['data']['action']=='resume' and r['data']['applied'] is False and r['data']['liveInstances']==0 and r['ts']>=processes[1]['ts'] for r in rows)
    assert any(r['event']=='WEBVIEW_TIMERS' and r['data']['action']=='pause' and r['data']['applied'] is True for r in rows)
    assert any(r['event']=='ACTIVITY_DESTROY' and r['data']['isFinishing'] is True for r in rows)
    assert not any(r['event']=='NON_LOCAL_REQUEST' for r in rows)

if __name__=='__main__':
    try: check(events(sys.argv[1]),sys.argv[2],sys.argv[3])
    except (AssertionError,KeyError) as exc:
        print('::error::M2.7 timer gate: '+str(exc)); sys.exit(1)
    print('::notice::M2.7 blocking timer gate PASS: same PID, different activities, deferred applied resume, timer and RAF twice within 5s (emulator only)')
