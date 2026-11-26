"""Atarimania as the catalog tools read it (notes 15.19): its addresses, a
polite fetch (polite_fetch: one request a second), and the
on-disk cache every read is kept in, so a crawl stops and resumes.
"""
import gzip
import json
import os
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
from polite_fetch import HEADERS, Pace, write_atomically  # noqa: E402,F401  (tools/; HEADERS for crawl.py)

BASE = "https://www.atarimania.com"
SITEMAPS = [f"{BASE}/sitemap/{n}.xml" for n in range(4)]
# A game page of the Atari 8-bit's: /games/atari-400-800-xl-xe-games-<slug>-<id>.
GAME_PAGE = "/games/atari-400-800-xl-xe-games-"
DUMPS = f"{BASE}/8bit/dumps/"
CACHE = Path(os.environ.get("ATARIMANIA_CACHE", Path.home() / ".cache/pocket6502/atarimania"))
PAGES = CACHE / "pages"        # <id>.html.gz: a game page as read
ZIPS = CACHE / "zips"          # <dump name>.json: [[file, size], ...] inside it
URLS = CACHE / "game_urls.json"
FAILED = CACHE / "failed.json"  # {key: reason}: retried by a later run

SECONDS_BETWEEN = 1.0
_pace = Pace(SECONDS_BETWEEN)
fetch = _pace.fetch
# For a request made another way (the zip listings' range requests).
paced = _pace.wait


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
