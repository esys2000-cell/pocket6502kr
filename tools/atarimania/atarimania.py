"""Atarimania as the catalog tools read it (notes 15.19): its addresses, a
polite fetch (one request a second, a User-Agent naming the app), and the
on-disk cache every read is kept in, so a crawl stops and resumes.
"""
import gzip
import json
import os
import time
import urllib.request
from pathlib import Path

BASE = "https://www.atarimania.com"
SITEMAPS = [f"{BASE}/sitemap/{n}.xml" for n in range(4)]
# A game page of the Atari 8-bit's: /games/atari-400-800-xl-xe-games-<slug>-<id>.
GAME_PAGE = "/games/atari-400-800-xl-xe-games-"
DUMPS = f"{BASE}/8bit/dumps/"
HEADERS = {"User-Agent": "Pocket6502-catalog/1.0 (+https://gitlab.com/rainbowdev-studio/pocket6502)"}

CACHE = Path(os.environ.get("ATARIMANIA_CACHE", Path.home() / ".cache/pocket6502/atarimania"))
PAGES = CACHE / "pages"        # <id>.html.gz: a game page as read
ZIPS = CACHE / "zips"          # <dump name>.json: [[file, size], ...] inside it
URLS = CACHE / "game_urls.json"
FAILED = CACHE / "failed.json"  # {key: reason}: retried by a later run

SECONDS_BETWEEN = 1.0
_last = 0.0


def fetch(url, read=lambda r: r.read()):
    """One request, at most one a second across the whole run."""
    global _last
    wait = _last + SECONDS_BETWEEN - time.monotonic()
    if wait > 0:
        time.sleep(wait)
    try:
        with urllib.request.urlopen(urllib.request.Request(url, headers=HEADERS), timeout=60) as response:
            return read(response)
    finally:
        _last = time.monotonic()


def paced():
    """Waits as fetch does, for a request made another way (the zip listings' range requests)."""
    global _last
    wait = _last + SECONDS_BETWEEN - time.monotonic()
    if wait > 0:
        time.sleep(wait)
    _last = time.monotonic()


def write_atomically(path: Path, data: bytes):
    """[data] in [path], all of it or none: a run stopped mid-write leaves the old file or no file."""
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_name(path.name + ".part")
    tmp.write_bytes(data)
    os.replace(tmp, path)


def game_id(url):
    """The page's number, its last part: ...-games-bursting-cherry-slots-46431 → 46431."""
    return url.rsplit("-", 1)[1]


def page_path(url):
    return PAGES / f"{game_id(url)}.html.gz"


def read_page(url):
    return gzip.decompress(page_path(url).read_bytes()).decode("utf-8", "replace")


def zip_path(dump):
    return ZIPS / f"{dump}.json"


def load_json(path, default):
    return json.loads(path.read_text()) if path.exists() else default
