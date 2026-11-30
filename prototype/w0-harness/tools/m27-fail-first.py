#!/usr/bin/env python3
"""Host simulation of the real gate against pre-fix source, NOT emulator proof.

Models only documented process-global pause/resume effects and the literal
legacy lifecycle loops/constructor paths. Uses the SAME checker as the adb gate.
Supply unchanged main's WebViewPool.kt, not a hand-written alternative fix.
"""
import hashlib
import importlib.util
from pathlib import Path
import sys

source=Path(sys.argv[1]).read_text()
resume=source.split('fun onActivityResumed()')[1].split('// ---------------------------------------------------------------- clients')[0]
pause=source.split('fun onActivityStopped()')[1].split('/** Foreground:')[0]
create=source.split('private fun createWebView(')[1].split('private fun destroyPrewarm')[0]
assert 'for (wv in live.values) wv.resumeTimers()' in resume and 'prewarm?.resumeTimers()' in resume
assert 'for (wv in live.values) wv.pauseTimers()' in pause
assert 'resumeTimers()' not in create, 'not the unmodified legacy creation path'
spec=importlib.util.spec_from_file_location('gate',Path(__file__).with_name('check-m27-log.py'))
gate=importlib.util.module_from_spec(spec);spec.loader.exec_module(gate)
rows=[]
def log(ts,event,**data): rows.append(dict(ts=ts,event=event,data=data))
# A WebView instance is just a handle to these PROCESS-global native effects.
paused=False
live=0
for launch in (0,1):
    t=launch*10_000
    # Legacy onResume: exactly zero live/prewarm handles in a new pool.
    for _ in range(live): paused=False
    log(t,'WEBVIEW_TIMERS_RESUMED',reason='activity resumed')
    live=1  # legacy create/configure do NOT call resumeTimers
    log(t+100,'LOAD_URL',url=gate.TIMER)
    if not paused:
        log(t+120,'CONSOLE',message='M27_RAF_FIRED')
        log(t+600,'CONSOLE',message='M27_TIMER_FIRED')
    if launch==0:
        for _ in range(live): paused=True
        log(t+1000,'WEBVIEW_TIMERS_PAUSED',reason='activity stopped')
        log(t+1100,'ACTIVITY_DESTROY',isFinishing=True)
        live=0  # destroying the handle does not resume the process-global timers
print('HOST SIMULATION ONLY: real m27 checker; same PID 1234, legacy source SHA256='+hashlib.sha256(source.encode()).hexdigest())
try: gate.check(rows,'1234','1234')
except AssertionError as exc:
    print('FAIL-FIRST (expected against main before fix): '+str(exc));sys.exit(1)
raise SystemExit('ERROR: legacy model unexpectedly passed')
