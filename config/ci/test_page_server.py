#!/usr/bin/env python3
"""Serve config/ci/test-pages over plain HTTP for the W1.2 instrumented tests (brief §4.6).

CI tooling only, not an app dependency. The emulator reaches the CI host at 10.0.2.2. The server binds a free
port (port 0) on all interfaces and writes the port number to PORT_FILE once it accepts connections, so the
caller waits for that file instead of sleeping. Every request is logged to stderr.

Usage:
    python3 config/ci/test_page_server.py PORT_FILE [--directory DIR]
"""

from __future__ import annotations

import argparse
import errno
import functools
import html
import socket
import sys
import threading
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlsplit

DEFAULT_DIRECTORY = Path(__file__).resolve().parent / "test-pages"
PENDING_STARTED = threading.Event()
PENDING_RELEASE = threading.Event()
PENDING_TIMEOUT_SECONDS = 30
# Kept bound without listen() so it is provably refused and cannot be claimed by another service.
REFUSED_PORT = 59999


class NoCacheHandler(SimpleHTTPRequestHandler):
    """Static files with caching off, so every test load reaches the server."""

    def do_GET(self) -> None:
        path = urlsplit(self.path).path
        redirects = {"/i1-redirect-1": "/i1-redirect-2", "/i1-redirect-2": "/i1-final.html"}
        if path == "/settings-video.mp4":
            # Reuse the existing W0 test pattern as fixture data; never packaged in the app.
            video = (Path(__file__).resolve().parents[2]
                     / "prototype/w0-harness/harness/src/main/assets/m27/test-pattern.mp4")
            with video.open("rb") as source:
                self.send_response(200)
                self.send_header("Content-Type", "video/mp4")
                self.send_header("Content-Length", str(video.stat().st_size))
                self.end_headers()
                self.copyfile(source, self.wfile)
        elif path == "/cursor-echo-ua":
            agent = html.escape(self.headers.get("User-Agent", "")[:1024])
            mobile = html.escape(self.headers.get("Sec-CH-UA-Mobile", "")[:1024])
            platform = html.escape(self.headers.get("Sec-CH-UA-Platform", "")[:1024])
            self.respond((f"<!doctype html><title>Request UA</title><pre id='ua'>{agent}</pre>"
                          f"<pre id='ch-mobile'>{mobile}</pre><pre id='ch-platform'>{platform}</pre>"
                          "<pre id='js-ch'></pre><pre id='js-high-ch'>pending</pre>"
                          "<script>const data=navigator.userAgentData;"
                          "document.getElementById('js-ch').textContent = "
                          "JSON.stringify(data ? {mobile:data.mobile, platform:data.platform} : null);"
                          "const high=document.getElementById('js-high-ch');"
                          "if (!data || !data.getHighEntropyValues) high.textContent='NOT TESTED: unsupported';"
                          "else data.getHighEntropyValues(['model','platformVersion','architecture','bitness'])"
                          ".then(value => { high.textContent=JSON.stringify(value); })"
                          ".catch(() => { high.textContent='NOT TESTED: request failed'; });</script>").encode())
        elif path == "/w13-google-redirect":
            self.send_response(302)
            self.send_header("Location", "https://accounts.google.com/")
            self.end_headers()
        elif path == "/w13-search":
            self.respond(b"<!doctype html><title>Search</title><h1>Test search results</h1>")
        elif path in redirects:
            self.send_response(302)
            self.send_header("Location", redirects[path])
            self.end_headers()
        elif path == "/i1-reset":
            PENDING_STARTED.clear()
            PENDING_RELEASE.clear()
            self.respond(b"reset")
        elif path == "/i1-pending-state":
            self.respond(b"pending" if PENDING_STARTED.is_set() else b"not-started")
        elif path == "/i1-release":
            PENDING_RELEASE.set()
            self.respond(b"released")
        elif path == "/i1-pending":
            PENDING_STARTED.set()
            if PENDING_RELEASE.wait(PENDING_TIMEOUT_SECONDS):
                self.respond(b"<!doctype html><title>I-1 pending</title><h1>I-1 pending destination</h1>")
            else:
                self.send_error(504, "pending navigation was not released")
        else:
            super().do_GET()

    def respond(self, content: bytes) -> None:
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(content)))
        self.end_headers()
        try:
            self.wfile.write(content)
        except (BrokenPipeError, ConnectionResetError):
            # Back can cancel the browser's request before the test releases it.
            pass

    def end_headers(self) -> None:
        self.send_header("Cache-Control", "no-store")
        super().end_headers()


def reserve_refused_port(port: int = REFUSED_PORT) -> socket.socket:
    """Reserve a TCP port without listening, so connections are refused for the lifetime of the server."""
    sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    try:
        sock.bind(("0.0.0.0", port))
        with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as probe:
            probe.settimeout(2)
            result = probe.connect_ex(("127.0.0.1", sock.getsockname()[1]))
            if result != errno.ECONNREFUSED:
                raise OSError(f"refused-port probe returned {result}, expected ECONNREFUSED")
    except OSError:
        sock.close()
        raise
    return sock


def serve(port_file: Path, directory: Path) -> None:
    handler = functools.partial(NoCacheHandler, directory=str(directory))
    # Reserve the refused port first: a listening service or competing owner fails the setup, not the test.
    with reserve_refused_port(), ThreadingHTTPServer(("0.0.0.0", 0), handler) as server:
        tmp = port_file.with_suffix(".tmp")
        tmp.write_text(f"{server.server_address[1]}\n")
        tmp.replace(port_file)
        server.serve_forever()


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("port_file", type=Path)
    parser.add_argument("--directory", type=Path, default=DEFAULT_DIRECTORY)
    args = parser.parse_args(argv)
    if not args.directory.is_dir():
        print(f"test_page_server: no such directory: {args.directory}", file=sys.stderr)
        return 2
    try:
        serve(args.port_file, args.directory)
    except KeyboardInterrupt:
        pass
    return 0


if __name__ == "__main__":
    sys.exit(main())
