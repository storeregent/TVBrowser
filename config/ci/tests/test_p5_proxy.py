"""Proxy records destinations without claiming to know which process made them."""

import json
import socket
import tempfile
import threading
import unittest
from pathlib import Path
from unittest.mock import patch

from config.ci.p5_proxy import Proxy, destination, origin_request


class ProxyTest(unittest.TestCase):
    def test_destination_parsing(self) -> None:
        self.assertEqual(("example.test", 443, True), destination(b"CONNECT example.test:443 HTTP/1.1", b""))
        self.assertEqual(("example.test", 80, False), destination(b"GET http://example.test/a HTTP/1.1", b""))
        self.assertEqual(("::1", 8080, True), destination(b"CONNECT [::1]:8080 HTTP/1.1", b""))
        with self.assertRaises(ValueError):
            destination(b"GET / HTTP/1.1", b"")

    def test_plain_http_is_forwarded_in_origin_form(self) -> None:
        request = origin_request(
            b"GET http://10.0.2.2:1234/a.html?x=1 HTTP/1.1", b"Host: 10.0.2.2:1234", b"body",
        )
        self.assertEqual(b"GET /a.html?x=1 HTTP/1.1\r\nHost: 10.0.2.2:1234\r\n\r\nbody", request)
        self.assertEqual(
            b"GET /already HTTP/1.1\r\nHost: example.test\r\n\r\n",
            origin_request(b"GET /already HTTP/1.1", b"Host: example.test", b""),
        )

    def test_control_get_is_local_for_direct_and_tunneled_requests(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            log = Path(directory) / "proxy.jsonl"
            with Proxy(("127.0.0.1", 0), log) as proxy:
                thread = threading.Thread(target=proxy.serve_forever, daemon=True)
                thread.start()
                try:
                    for tunneled in (False, True):
                        with self.subTest(tunneled=tunneled):
                            with socket.create_connection(proxy.server_address, timeout=2) as client:
                                with patch("config.ci.p5_proxy.socket.create_connection", side_effect=AssertionError(
                                    "control must not connect upstream",
                                )):
                                    if tunneled:
                                        client.sendall(b"CONNECT 203.0.113.10:80 HTTP/1.1\r\nHost: x\r\n\r\n")
                                        self.assertIn(b"200 Connection Established", client.recv(1024))
                                        request = b"GET /p5-control HTTP/1.1"
                                    else:
                                        request = b"GET http://203.0.113.10/p5-control HTTP/1.1"
                                    client.sendall(request + b"\r\nHost: 203.0.113.10\r\n\r\n")
                                    self.assertIn(b"HTTP/1.1 200 OK", client.recv(1024))
                    controls = [json.loads(line) for line in log.read_text().splitlines()]
                    self.assertEqual(2, sum(event["control"] for event in controls))
                finally:
                    proxy.shutdown()
                    thread.join(timeout=2)

    def test_connect_relays_and_logs_without_payload(self) -> None:
        with tempfile.TemporaryDirectory() as directory, socket.socket() as origin:
            origin.bind(("127.0.0.1", 0))
            origin.listen()
            log = Path(directory) / "proxy.jsonl"
            with Proxy(("127.0.0.1", 0), log) as proxy:
                thread = threading.Thread(target=proxy.serve_forever, daemon=True)
                thread.start()
                try:
                    with socket.create_connection(proxy.server_address, timeout=2) as client:
                        port = origin.getsockname()[1]
                        client.sendall(f"CONNECT 127.0.0.1:{port} HTTP/1.1\r\nHost: x\r\n\r\n".encode())
                        self.assertIn(b"200 Connection Established", client.recv(1024))
                        with origin.accept()[0] as peer:
                            client.sendall(b"private content")
                            self.assertEqual(b"private content", peer.recv(1024))
                    entry = json.loads(log.read_text().strip())
                    self.assertEqual(("127.0.0.1", port, True), (entry["host"], entry["port"], entry["connect"]))
                    self.assertNotIn("private content", log.read_text())
                finally:
                    proxy.shutdown()
                    thread.join(timeout=2)
