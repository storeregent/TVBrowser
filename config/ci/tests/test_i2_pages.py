"""I-2 pages are served as real HTTP fixtures, without an emulator or external sites."""
import functools
import http.server
import threading
import unittest
from html.parser import HTMLParser
from pathlib import Path
from urllib.request import urlopen

PAGES = Path(__file__).resolve().parents[1] / "test-pages"


class Elements(HTMLParser):
    def __init__(self) -> None:
        super().__init__()
        self.elements = []

    def handle_starttag(self, tag, attrs):
        self.elements.append((tag, dict(attrs)))


class I2PagesTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        handler = functools.partial(http.server.SimpleHTTPRequestHandler, directory=str(PAGES))
        cls.server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), handler)
        cls.thread = threading.Thread(target=cls.server.serve_forever, daemon=True)
        cls.thread.start()

    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown()
        cls.server.server_close()
        cls.thread.join()

    def page(self, name):
        with urlopen(f"http://127.0.0.1:{self.server.server_port}/{name}", timeout=3) as response:
            parser = Elements()
            parser.feed(response.read().decode())
            return parser.elements

    def test_pointer_fixture_has_each_required_control_and_log(self):
        elements = self.page("i2-pointer.html")
        ids = {attrs.get("id") for _, attrs in elements}
        self.assertTrue({"hover-menu", "hover-target", "select", "text", "link", "close", "frame", "events"} <= ids)
        self.assertTrue(any(tag == "iframe" for tag, _ in elements))
        self.assertTrue(any(tag == "input" for tag, _ in elements))
        self.assertTrue(any(tag == "select" for tag, _ in elements))
        frame = self.page("i2-frame.html")
        self.assertTrue(any(tag == "button" and attrs.get("id") == "frame-button" for tag, attrs in frame))

    def test_viewport_fixtures_differ_by_device_width_meta(self):
        def has_meta(elements):
            return any(tag == "meta" and attrs.get("name") == "viewport"
                       and attrs.get("content") == "width=device-width" for tag, attrs in elements)
        self.assertTrue(has_meta(self.page("i2-viewport-meta.html")))
        self.assertFalse(has_meta(self.page("i2-viewport-no-meta.html")))
        self.assertTrue(any(attrs.get("id") == "measurements" for _, attrs in self.page("i2-viewport-meta.html")))

    def test_fullscreen_video_fixture_contains_local_controls(self):
        elements = self.page("cursor-fullscreen-video.html")
        ids = {attrs.get("id") for _, attrs in elements}
        self.assertTrue({"stage", "video", "enter", "click", "scroller"} <= ids)
        self.assertTrue(any(tag == "video" for tag, _ in elements))
        self.assertTrue(any(tag == "button" and "requestFullscreen" in attrs.get("onclick", "")
                            for tag, attrs in elements))

    def test_scroll_fixture_has_inner_and_outer_targets(self):
        ids = {attrs.get("id") for _, attrs in self.page("i2-scroll.html")}
        self.assertTrue({"inner", "outer-target", "measurements"} <= ids)


if __name__ == "__main__":
    unittest.main()
