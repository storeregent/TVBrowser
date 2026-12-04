"""M2.5 host/static controls; synthetic logs are not emulator/device evidence."""
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
KOTLIN = ROOT/'harness/src/main/java/dev/tvbrowse/w0harness'
BASE = 'https://appassets.androidplatform.net/assets/m25/'


class M25Test(unittest.TestCase):
    def test_home_native_log_checker_positive_and_negative_controls(self):
        spec = importlib.util.spec_from_file_location('m25_checker', ROOT/'tools/check-m25-log.py')
        checker = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(checker)
        rows = []
        for name in ('example', 'wikipedia'):
            rows.append(('HOME_NAV_ROOT', dict(url=BASE+name+'.html', tabId=1, stackSize=1, index=0)))
        rows += [('PAGE_FINISHED', dict(url=BASE+n+'.html')) for n in ('example', 'wikipedia', 'english', 'wikipedia')]
        rows += [('BACK_DISPATCH', dict(screen=s, handledBy=h, canGoBack=b)) for s, h, b in
                 (('Browser', 'screen_navigation', False), ('Browser', 'webview_history', True),
                  ('Browser', 'screen_navigation', False), ('Home', 'activity_finish', False))]
        rows += [('STACK_NAV', dict(expected=BASE+'wikipedia.html')), ('ACTIVITY_DESTROY', dict(isFinishing=True))]
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp)/'navigation.txt'
            def run(events):
                p.write_text('\n'.join(json.dumps(dict(event=e, data=d)) for e, d in events))
                checker.check(p)
            run(rows)
            for bad in (rows[:-1], rows+[('PAGE_FINISHED', dict(url=BASE+'example.html'))],
                        [(e, dict(d, tabId=2) if i == 1 else d) for i, (e, d) in enumerate(rows)],
                        [(e, dict(d, stackSize=2) if e == 'HOME_NAV_ROOT' else d) for e, d in rows],
                        rows+[('NON_LOCAL_REQUEST', {})], rows+[('SW_PROBE_READY', {})]):
                with self.assertRaises(AssertionError):
                    run(bad)

    def test_home_wiring_is_explicit_and_restoration_not_rooted(self):
        home = (KOTLIN/'ui/HomeScreen.kt').read_text()
        self.assertIn('AppState.openFromHome(url)', home)
        self.assertIn('AppState.openFromHome(entry.url)', home)
        browser = (KOTLIN/'ui/BrowserScreen.kt').read_text()
        self.assertIn('pool.loadUrl(pending, fromHome = homeRoot)', browser)
        pool = (KOTLIN/'web/WebViewPool.kt').read_text()
        self.assertIn('fromHome: Boolean = false', pool)
        self.assertIn('onPageCommitVisible', pool)
        self.assertIn('HomeNavigationRules.sameLoad(requested, view.originalUrl ?: url)', pool)
        commit = pool.split('private fun commitHomeRoot')[1].split('/** HUD Forward:')[0]
        self.assertIn('view.clearHistory()', commit)
        self.assertIn('manager.updateTab(tabId) { it.homeRoot(url) }', commit)
        self.assertIn('pendingHomeRoots.remove(view)', commit)
        activity = (KOTLIN/'BrowserActivityBase.kt').read_text()
        self.assertIn('AppState.pendingHomeRoot = false', activity)
        self.assertIn('"phase" to "held"', activity)
        self.assertIn('event.isLongPress', activity)

    def test_offline_fixtures_and_blocking_workflow_gate(self):
        assets = ROOT/'harness/src/main/assets/m25'
        for p in assets.glob('*.html'):
            text = p.read_text()
            self.assertIn("default-src 'none'", text)
            self.assertNotIn('https://', text)
            self.assertNotIn('fetch(', text)
        self.assertIn('href="english.html"', (assets/'wikipedia.html').read_text())
        workflow = (ROOT.parents[1]/'.github/workflows/w0-harness.yml').read_text()
        self.assertIn('tools/emulator-m25-checks.sh dev.tvbrowse.w0harness acceptance-out-m25) || exit 1', workflow)
        self.assertIn('prototype/w0-harness/acceptance-out-m25/', workflow)
        version = (ROOT/'harness/build.gradle.kts').read_text()
        self.assertIn('versionName = "0.4.9-m2.11.1"', version)
        self.assertIn('versionCode = 17', version)
