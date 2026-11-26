"""How the archive tools read a site (atarimania/, amiga/): one request at a
time with a pause between them, a User-Agent naming the app, and caches
written whole or not at all, so a crawl stops and resumes.
"""
import os
import time
import urllib.request
from pathlib import Path

HEADERS = {"User-Agent": "Pocket6502-catalog/1.0 (+https://gitlab.com/rainbowdev-studio/pocket6502)"}


class Pace:
    """Requests at most one every [seconds], across a whole run."""

    def __init__(self, seconds):
        self.seconds = seconds
        self._last = 0.0

    def wait(self):
        """Waits as fetch does, for a request made another way (a zip listing's range requests)."""
        pause = self._last + self.seconds - time.monotonic()
        if pause > 0:
            time.sleep(pause)
        self._last = time.monotonic()

    def fetch(self, url, read=lambda r: r.read()):
        """One request, paced."""
        self.wait()
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=HEADERS), timeout=60) as response:
                return read(response)
        finally:
            self._last = time.monotonic()


def write_atomically(path: Path, data: bytes):
    """[data] in [path], all of it or none: a run stopped mid-write leaves the old file or no file."""
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_name(path.name + ".part")
    tmp.write_bytes(data)
    os.replace(tmp, path)
