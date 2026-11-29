"""M3b host/static tests. Synthetic fixtures are NOT Android evidence."""
import importlib.util
import json
import re
import shutil
import subprocess
from pathlib import Path
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
KOTLIN = ROOT/'harness/src/main/java/dev/tvbrowse/w0harness'


def checker():
    spec = importlib.util.spec_from_file_location('m3b_checker', ROOT/'tools/check-m3b-log.py')
    result = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(result)
    return result


class M3bHostTest(unittest.TestCase):
    def test_fake_list_and_no_autonomous_worker_traffic(self):
        assets = ROOT/'harness/src/main/assets'
        hosts = [s.strip() for s in (assets/'test-blocklist.txt').read_text().splitlines() if s.strip() and not s.startswith('#')]
        self.assertTrue(0 < len(hosts) <= 20)
        self.assertTrue(all(s.endswith('.invalid') for s in hosts))
        worker = (assets/'m3b/worker/probe-sw.js').read_text()
        self.assertIn("addEventListener('message'", worker)
        self.assertNotIn("addEventListener('fetch'", worker)
        self.assertNotIn('importScripts(', worker)
        for host in hosts:
            self.assertIn(host, worker)
        page = (assets/'m3b/sw.html').read_text()
        self.assertIn('Promise.resolve(registration).catch(()=>null).then(()=>navigator.serviceWorker.getRegistrations())', page)
        self.assertIn('r.unregister()', page)
        self.assertIn('function w0Start()', page)
        self.assertIn("{scope:'./worker/'}", page)
        self.assertNotIn('navigator.serviceWorker.ready', page)
        self.assertNotIn('fetch(', page)
        source = (KOTLIN/'lab/ServiceWorkerProbe.kt').read_text()
        for feature in ('BASIC_USAGE', 'SHOULD_INTERCEPT_REQUEST', 'BLOCK_NETWORK_LOADS'):
            self.assertIn('WebViewFeature.SERVICE_WORKER_'+feature, source)
        self.assertLess(source.index('features.values.any'), source.index('ServiceWorkerControllerCompat.getInstance()'))
        self.assertLess(source.index('blockNetworkLoads = true'), source.index('view = openPage(PAGE)'))
        self.assertIn('SW_GUARD_RETAINED', source)
        self.assertIn('guardRetained = true', source)
        self.assertIn('previousNetworkBlock?.let', source)
        self.assertIn('if (swProbe.deferNavigation()) return true', (KOTLIN/'web/WebViewPool.kt').read_text())

    @unittest.skipUnless(shutil.which('node'), 'Node unavailable: JS mock execution NOT TESTED')
    def test_page_inert_until_native_start_and_stop_waits_for_registration(self):
        page = ROOT/'harness/src/main/assets/m3b/sw.html'
        script = re.search(r'<script>(.*?)</script>', page.read_text(), re.S).group(1)
        mock = """
const vm=require('node:vm'),assert=require('node:assert/strict');
(async()=>{
 let calls=0,unregisters=0,release;
 const messages=[];
 const registration={scope:'https://appassets.androidplatform.net/assets/m3b/worker/',
  active:{state:'activated'},unregister:async()=>{unregisters++;return true;}};
 const navigator={serviceWorker:{register:()=>{calls++;return new Promise(r=>release=()=>r(registration));},
  getRegistrations:async()=>[registration]}};
 const context={navigator,URL,location:{href:'https://appassets.androidplatform.net/assets/m3b/sw.html'},
  document:{getElementById:()=>({textContent:''})},console:{log:s=>messages.push(s)}};
 vm.createContext(context);vm.runInContext(SCRIPT,context);
 assert.equal(calls,0,'opening the page alone registered a worker');
 context.w0Stop();await new Promise(setImmediate);
 assert(messages.includes('W0_SW_STOPPED'),'stop-before-start hung');
 messages.length=0;context.w0Start();context.w0Start();
 assert.equal(calls,1,'start not idempotent');
 context.w0Stop();await new Promise(setImmediate);
 assert(!messages.includes('W0_SW_STOPPED'),'ack before pending registration settled');
 release();await new Promise(setImmediate);
 assert(messages.includes('W0_SW_READY'));assert(messages.includes('W0_SW_STOPPED'));
 assert.equal(unregisters,2);
})().catch(e=>{console.error(e);process.exit(1);});
""".replace('SCRIPT', json.dumps(script))
        subprocess.run(['node', '-e', mock], check=True, timeout=15, capture_output=True, text=True)

    def test_cursor_is_view_not_composable_and_preserves_long_ok_order(self):
        source = (KOTLIN/'lab/CursorLab.kt').read_text()
        for required in ('object : View(context)', 'Choreographer.FrameCallback', 'dispatchTouchEvent',
                         'dispatchGenericMotionEvent', 'ACTION_HOVER_MOVE', 'ACTION_BUTTON_PRESS', 'ACTION_BUTTON_RELEASE', 'getMethod("setActionButton"', 'TOOL_TYPE_MOUSE', 'SOURCE_MOUSE', 'recycle()'):
            self.assertIn(required, source)
        for forbidden in ('mutableStateOf', '@Composable', 'LaunchedEffect'):
            self.assertNotIn(forbidden, source)
        self.assertIn('frames.size < 1200', source)
        activity = (KOTLIN/'BrowserActivityBase.kt').read_text()
        self.assertIn('KEYCODE_PROG_BLUE', activity)
        click = activity.index('pool.cursorLab.click()')
        self.assertLess(activity.index('LongOkPolicy.reduce'), click)
        self.assertLess(activity.index('LongOkPolicy.Action.REPLAY_SHORT_PRESS'), click)
        self.assertIn('!AppState.hudVisible', activity[click-150:click])

    def test_sw_checker_positive_and_negative_controls(self):
        c = checker()
        feature_names = ('SERVICE_WORKER_BASIC_USAGE', 'SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST', 'SERVICE_WORKER_BLOCK_NETWORK_LOADS')
        features = {name: True for name in feature_names}
        rows = [('SW_FEATURES', features), ('SW_PROBE_READY', {})]
        for i, (enabled, client, count, status) in enumerate(((False, True, 0, 503), (True, False, 0, -1), (True, True, 2, 403))):
            rows.append(('SW_PROBE_RESULT', dict(blocklistEnabled=enabled, clientEnabled=client, workerBlocked=count,
                         mainBlocked=0, attempts=2, statuses=[status, status], networkLoadsBlocked=True, run=i+1)))
        rows += [('SW_BLOCKED', {}), ('SW_BLOCKED', {}), ('SW_PROBE_STOPPED', dict(clientRemoved=True, restoredNetworkBlock=False))]
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp)/'log'
            def run(r):
                p.write_text('\n'.join(json.dumps({'event': e, 'data': d}) for e, d in r))
                c.check(p, 'sw')
            run(rows)
            for bad in (rows[:-1], rows[:3], rows + [('SW_PROBE_ERROR', {})], rows + [('NON_LOCAL_REQUEST', {})],
                        [(e, dict(d, workerBlocked=1) if e == 'SW_PROBE_RESULT' else d) for e, d in rows]):
                with self.assertRaises(AssertionError):
                    run(bad)
            skipped = [('SW_FEATURES', dict(features, SERVICE_WORKER_BASIC_USAGE=False)),
                       ('SW_PROBE_SKIPPED', {'reason': 'required_SERVICE_WORKER_feature_unsupported'})]
            run(skipped)
            with self.assertRaises(AssertionError):
                run([('SW_FEATURES', features), skipped[-1]])
            with self.assertRaises(AssertionError):
                run(skipped + [('SW_PROBE_STARTED', {})])

    def test_click_checker_requires_native_and_dom_and_exact_mode(self):
        c = checker()
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp)/'log'
            for mode, source, check in (('synthetic_touch', 0x1002, 'cursor_touch'), ('mouse_hover', 0x2002, 'cursor_mouse')):
                rows = [('CURSOR_INJECT', dict(mode=mode, source=source, downAccepted=True, upAccepted=True, hoverAccepted=True)),
                        ('CONSOLE', dict(message='W0_CURSOR_CLICK', source='https://appassets.androidplatform.net/assets/m3b/cursor.html'))]
                rows[0][1].update(dict(downAction=0, upAction=1, actionButton=0) if mode == 'synthetic_touch' else dict(downAction=11, upAction=12, actionButton=1))
                rows.append(('CURSOR_FRAME_STATS', dict(mode=mode, samples=8)))
                if mode == 'mouse_hover':
                    rows.append(('CONSOLE', dict(message='W0_CURSOR_HOVER', source=rows[1][1]['source'])))
                def run(r):
                    p.write_text('\n'.join(json.dumps({'event': e, 'data': d}) for e, d in r))
                    c.check(p, check)
                run(rows)
                for bad in (rows[1:], rows[:1], rows+rows[:1], rows+[('CURSOR_INJECTION_UNAVAILABLE', {})],
                            [(e, dict(d, source=0) if e == 'CURSOR_INJECT' else d) for e, d in rows]):
                    with self.assertRaises(AssertionError):
                        run(bad)

    def test_key_checker_rejects_held_click_and_missing_toggle(self):
        c = checker()
        rows = [('LONG_OK_DETECTED', dict(keyCode=k, durationMs=650)) for k in (23, 66)]
        rows += [('HUD_TOGGLED', dict(visible=v, trigger=t)) for v, t in
                 ((True, 'long_ok'), (False, 'menu_key'), (True, 'long_ok'), (False, 'menu_key'))]
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp)/'log'
            for bad in (None, rows[:-1], rows+[('CURSOR_INJECT', {})]):
                p.write_text('\n'.join(json.dumps({'event': e, 'data': d}) for e, d in (rows if bad is None else bad)))
                if bad is None:
                    c.check(p, 'cursor_keys')
                else:
                    with self.assertRaises(AssertionError):
                        c.check(p, 'cursor_keys')
