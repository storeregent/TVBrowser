#!/usr/bin/env python3
"""Minimal recording HTTP CONNECT proxy for P5. CI only; never packaged in the app.

It records attempted proxy destinations, not process ownership. Packet/UID evidence is required to
classify those destinations. It deliberately does not decrypt TLS or record request bodies.
"""
from __future__ import annotations

import argparse
import json
import select
import socket
import socketserver
import threading
import time
from pathlib import Path
from urllib.parse import urlsplit

MAX_HEADER = 64 * 1024
TIMEOUT = 15
CONTROL_HOST = "203.0.113.10"
CONTROL_PATH = "/p5-control"


def destination(first_line: bytes, headers: bytes) -> tuple[str, int, bool]:
    method, target, _version = first_line.decode("iso-8859-1").split(" ", 2)
    if method.upper() == "CONNECT":
        parsed = urlsplit("//" + target)
        port = parsed.port or 443
    else:
        parsed = urlsplit(target)
        if not parsed.hostname:
            hosts = [line.split(b":", 1)[1].strip().decode("iso-8859-1") for line in headers.split(b"\r\n")
                     if line.lower().startswith(b"host:")]
            if len(hosts) != 1:
                raise ValueError("missing or ambiguous Host")
            parsed = urlsplit("//" + hosts[0])
        port = parsed.port or 80
    if not parsed.hostname or port < 1 or port > 65535:
        raise ValueError("invalid proxy destination")
    return parsed.hostname, port, method.upper() == "CONNECT"


def origin_request(first_line: bytes, headers: bytes, remainder: bytes) -> bytes:
    """A proxy-style absolute URI becomes the origin-form path required by ordinary HTTP servers."""
    method, target, version = first_line.split(b" ", 2)
    uri = urlsplit(target.decode("iso-8859-1"))
    if uri.scheme:
        path = (uri.path or "/") + ("?" + uri.query if uri.query else "")
        target = path.encode("iso-8859-1")
    return b" ".join((method, target, version)) + b"\r\n" + headers + b"\r\n\r\n" + remainder


class Proxy(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True

    def __init__(self, address: tuple[str, int], log: Path):
        self.log = log
        self.lock = threading.Lock()
        super().__init__(address, Handler)

    def record(self, host: str, port: int, connect: bool, control: bool = False) -> None:
        entry = {"time": time.time(), "host": host, "port": port, "connect": connect, "control": control}
        with self.lock, self.log.open("a", encoding="utf-8") as stream:
            stream.write(json.dumps(entry, sort_keys=True) + "\n")


class Handler(socketserver.BaseRequestHandler):
    def handle(self) -> None:
        self.request.settimeout(TIMEOUT)
        data = b""
        try:
            while b"\r\n\r\n" not in data and len(data) < MAX_HEADER:
                chunk = self.request.recv(4096)
                if not chunk:
                    return
                data += chunk
            if b"\r\n\r\n" not in data:
                raise ValueError("request header too large or incomplete")
            head, remainder = data.split(b"\r\n\r\n", 1)
            first, _, headers = head.partition(b"\r\n")
            host, port, is_connect = destination(first, headers)
            self.server.record(host, port, is_connect)
            if host == CONTROL_HOST and port == 80:
                # The emulator may use CONNECT even for plain HTTP. Terminate that tunnel here;
                # neither form ever opens an upstream socket for this reserved address.
                if is_connect:
                    self.request.sendall(b"HTTP/1.1 200 Connection Established\r\n\r\n")
                    data = remainder
                    while b"\r\n\r\n" not in data and len(data) < MAX_HEADER:
                        chunk = self.request.recv(4096)
                        if not chunk:
                            return
                        data += chunk
                    if b"\r\n\r\n" not in data:
                        raise ValueError("control header too large or incomplete")
                    first = data.split(b"\r\n", 1)[0]
                method, target, _ = first.decode("iso-8859-1").split(" ", 2)
                uri = urlsplit(target)
                if method != "GET" or uri.path != CONTROL_PATH or uri.query or uri.fragment:
                    raise ValueError("invalid control request")
                if uri.hostname and (uri.hostname != CONTROL_HOST or (uri.port or 80) != 80):
                    raise ValueError("invalid control destination")
                self.server.record(host, port, is_connect, control=True)
                self.request.sendall(b"HTTP/1.1 200 OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
                return
            # 10.0.2.2 is Android Emulator's special alias for the host, not a host-side route.
            upstream_host = "127.0.0.1" if host == "10.0.2.2" else host
            with socket.create_connection((upstream_host, port), timeout=TIMEOUT) as upstream:
                if is_connect:
                    self.request.sendall(b"HTTP/1.1 200 Connection Established\r\n\r\n")
                    if remainder:
                        upstream.sendall(remainder)
                else:
                    upstream.sendall(origin_request(first, headers, remainder))
                self.relay(upstream)
        except (OSError, ValueError):
            try:
                self.request.sendall(b"HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\n\r\n")
            except OSError:
                pass

    def relay(self, upstream: socket.socket) -> None:
        peers = (self.request, upstream)
        while True:
            ready, _, _ = select.select(peers, [], [], TIMEOUT)
            if not ready:
                return
            for source in ready:
                data = source.recv(65536)
                if not data:
                    return
                (upstream if source is self.request else self.request).sendall(data)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int, required=True)
    parser.add_argument("--log", type=Path, required=True)
    args = parser.parse_args()
    args.log.parent.mkdir(parents=True, exist_ok=True)
    with Proxy(("127.0.0.1", args.port), args.log) as proxy:
        proxy.serve_forever()


if __name__ == "__main__":
    main()
