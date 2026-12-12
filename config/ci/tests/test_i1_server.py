"""Tests for the deterministic I-1 redirect and pending-navigation endpoints."""

from __future__ import annotations

import functools
import importlib.util
import socket
import threading
import unittest
from http.server import ThreadingHTTPServer
from pathlib import Path
from urllib.error import HTTPError
from urllib.request import HTTPRedirectHandler, Request, build_opener, urlopen

ROOT = Path(__file__).resolve().parents[3]
SPEC = importlib.util.spec_from_file_location("test_page_server", ROOT / "config/ci/test_page_server.py")
SERVER = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(SERVER)


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


class I1ServerTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        handler = functools.partial(SERVER.NoCacheHandler, directory=str(SERVER.DEFAULT_DIRECTORY))
        cls.server = ThreadingHTTPServer(("127.0.0.1", 0), handler)
        cls.thread = threading.Thread(target=cls.server.serve_forever, daemon=True)
        cls.thread.start()
        cls.base = f"http://127.0.0.1:{cls.server.server_port}"

    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown()
        cls.server.server_close()
        cls.thread.join()

    def test_refused_port_is_reserved_without_listening(self):
        with SERVER.reserve_refused_port(0) as reserved:
            port = reserved.getsockname()[1]
            with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as client:
                client.settimeout(2)
                self.assertNotEqual(0, client.connect_ex(("127.0.0.1", port)))
            with self.assertRaises(OSError):
                SERVER.reserve_refused_port(port)

    def test_server_redirects_twice_before_the_final_page(self):
        opener = build_opener(NoRedirect())
        for path, expected in (("/i1-redirect-1", "/i1-redirect-2"), ("/i1-redirect-2", "/i1-final.html")):
            with self.assertRaises(HTTPError) as error:
                opener.open(self.base + path, timeout=3)
            self.assertEqual(302, error.exception.code)
            self.assertEqual(expected, error.exception.headers["Location"])

    def test_google_sign_in_fixture_returns_redirect_without_contacting_google(self):
        opener = build_opener(NoRedirect())
        with self.assertRaises(HTTPError) as error:
            opener.open(self.base + "/w13-google-redirect", timeout=3)
        self.assertEqual(302, error.exception.code)
        self.assertEqual("https://accounts.google.com/", error.exception.headers["Location"])

    def test_user_agent_echo_reflects_request_header_without_html_injection(self):
        request = Request(self.base + "/cursor-echo-ua", headers={"User-Agent": "Chrome/143.0.0.0 <unsafe>"})
        with urlopen(request, timeout=3) as response:
            body = response.read().decode()
        self.assertIn("Chrome/143.0.0.0 &lt;unsafe&gt;", body)
        self.assertNotIn("<unsafe>", body)

    def test_client_hints_are_echoed_without_html_injection(self):
        request = Request(self.base + "/cursor-echo-ua", headers={
            "Sec-CH-UA-Mobile": "?1", "Sec-CH-UA-Platform": '"Android <unsafe>"',
        })
        with urlopen(request, timeout=3) as response:
            body = response.read().decode()
        self.assertIn("?1", body)
        self.assertIn("Android &lt;unsafe&gt;", body)
        self.assertNotIn("<unsafe>", body)

    def test_ua_echo_requests_high_entropy_values_and_reports_unsupported(self):
        with urlopen(self.base + "/cursor-echo-ua", timeout=3) as response:
            body = response.read().decode()
        self.assertIn("getHighEntropyValues(['model','platformVersion','architecture','bitness'])", body)
        self.assertIn("NOT TESTED: unsupported", body)
        self.assertIn("NOT TESTED: request failed", body)

    def test_pending_request_is_observable_and_released_explicitly(self):
        urlopen(self.base + "/i1-reset", timeout=3).close()
        result = []

        def request():
            with urlopen(self.base + "/i1-pending", timeout=10) as response:
                result.append(response.read().decode())

        thread = threading.Thread(target=request)
        thread.start()
        try:
            self.assertTrue(SERVER.PENDING_STARTED.wait(3), "the pending request did not arrive")
            self.assertEqual(b"pending", urlopen(self.base + "/i1-pending-state", timeout=3).read())
            self.assertTrue(thread.is_alive())
        finally:
            urlopen(self.base + "/i1-release", timeout=3).close()
            thread.join(5)
        self.assertFalse(thread.is_alive())
        self.assertIn("I-1 pending destination", result[0])


if __name__ == "__main__":
    unittest.main()
