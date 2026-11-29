"""M3a host/static evidence only. No Android execution implied."""
import importlib.util
import json
from pathlib import Path
import tarfile
import tempfile
import unittest
import zipfile
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[2]


def load(name, file):
    spec = importlib.util.spec_from_file_location(name, ROOT / 'tools' / file)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


class BundleTest(unittest.TestCase):
    def test_archive_contains_summary_markers_sha_and_properties(self):
        bundler = load('bundler', 'bundle-evidence.py')
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp) / 'run'
            folder.mkdir()
            (folder/'results.tsv').write_text('PASS\trestore\nFAIL\tmissing marker\n')
            (folder/'device-props.txt').write_text('[ro.product.model]: [fixture]\n')
            (folder/'session.jsonl').write_text('{"gitSha":"abcdef0"}')
            archive = bundler.bundle(folder, 1)
            text = (folder/'SUMMARY.md').read_text()
            self.assertIn('abcdef0', text)
            self.assertIn('fixture', text)
            self.assertIn('| missing marker | FAIL |', text)
            self.assertIn('rc=1', text)
            with (zipfile.ZipFile(archive) if archive.suffix == '.zip' else tarfile.open(archive)) as z:
                names = z.namelist() if hasattr(z, 'namelist') else z.getnames()
                self.assertIn('run/SUMMARY.md', names)
                self.assertFalse(any(name.endswith('.zip') or name.endswith('.tar.gz') for name in names))

    def test_tar_fallback(self):
        bundler = load('bundler_tar', 'bundle-evidence.py')
        with tempfile.TemporaryDirectory() as tmp, patch.object(bundler.shutil, 'which', return_value=None):
            folder = Path(tmp)/'tar-run'
            folder.mkdir()
            archive = bundler.bundle(folder, 1)
            self.assertTrue(str(archive).endswith('.tar.gz'))
            with tarfile.open(archive) as stream:
                self.assertIn('tar-run/SUMMARY.md', stream.getnames())

    def test_incomplete_run_never_claims_pass(self):
        bundler = load('bundler', 'bundle-evidence.py')
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp)/'empty'
            folder.mkdir()
            bundler.bundle(folder, 0)
            text = (folder/'SUMMARY.md').read_text()
            self.assertIn('UNVERIFIED', text)
            self.assertIn('| FAIL |', text)


class OfflineFixtureTest(unittest.TestCase):
    def test_seven_cases_and_no_external_resources(self):
        assets = ROOT/'harness/src/main/assets/m3'
        for case in ('same', 'cross', 'delayed', 'blank', 'redirect', 'c30', 'opener'):
            text = (assets/(case+'.html')).read_text()
            self.assertIn('id="go"', text)
            self.assertIn('W0Lab.prepare', text)
            self.assertIn("connect-src 'none'", text)
            for forbidden in ('fetch(', '<iframe', '<script src=', 'http://', 'googleapis.com'):
                self.assertNotIn(forbidden, text)
        self.assertIn('1200', (assets/'delayed.html').read_text())
        self.assertIn('1200', (assets/'c30.html').read_text())
        self.assertIn('w0-secondary.invalid', (assets/'redirect-b.html').read_text())
        self.assertIn('postMessage', (assets/'target.html').read_text())
        kotlin = ROOT/'harness/src/main/java'
        for source in kotlin.rglob('*.kt'):
            self.assertNotIn('getSafeBrowsingPrivacyPolicyUrl(', source.read_text())
        urls = json.loads((ROOT/'harness/src/main/assets/test-urls.json').read_text())['urls']
        self.assertTrue(any(u['label'] == 'P2 adblock reference (Turtlecute)' and
                            u['url'] == 'https://adblock.turtlecute.org' for u in urls))

    def test_log_checker_rejects_intent_without_execution(self):
        checker = load('checker', 'check-m3-log.py')
        with tempfile.TemporaryDirectory() as tmp:
            log = Path(tmp)/'log.txt'
            log.write_text('Broadcast completed: result=0\n')
            with self.assertRaises(AssertionError):
                checker.check(log, 'popup', 1, 'same')
            log.write_text(json.dumps({'event':'AIRPLANE_TEST', 'data':{'nonLocalRequests':1, 'offlineLab':True}}))
            with self.assertRaises(AssertionError):
                checker.check(log, 'airplane')


if __name__ == '__main__':
    unittest.main()
