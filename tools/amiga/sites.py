"""The Amiga's two online archives as the catalog tools read them
(notes AMIGA_ONLINE_DESIGN.md): their addresses, a polite pace
(polite_fetch), and the on-disk cache every read is kept in, so a crawl
stops and resumes.
"""
import gzip
import json
import os
import sys
import urllib.parse
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
from polite_fetch import HEADERS, Pace, write_atomically  # noqa: E402,F401  (tools/)

# WHDownload: every game's row on one page (name, HOL, SPS, WHDLoad version, size, date, its .lha).
WHDOWNLOAD = "https://www.whdownload.com/"
WHDOWNLOAD_ALL = WHDOWNLOAD + "games.php?name=%25&sort=0&dir=0"

# Amiga 500 Archive: a zip of ADFs a game, at files/games/<Title (Credits)>.zip.
A500A = "https://amiga500archive.com/"
A500A_GAMES = A500A + "files/games/"
A500A_ALL_GAMES = A500A + "files/a500a-games-all.zip"

CACHE = Path(os.environ.get("AMIGA_ONLINE_CACHE", Path.home() / ".cache/pocket6502/amiga"))
WHDOWNLOAD_PAGE = CACHE / "whdownload_all.html.gz"  # the ALL page as read
A500A_NAMES = CACHE / "a500a_games.json"            # [zip name, ...]: the all-games zip's contents
A500A_DISKS = CACHE / "a500a_disks"                 # <zip name>.json: [[file, size], ...] inside it
FAILED = CACHE / "failed.json"                      # {key: reason}: retried by a later run
WHDLOAD_SAMPLE = CACHE / "whdload_sample"           # a spread of WHDownload's .lha files (sample_whdload.py)

SECONDS_BETWEEN = 1.0
pace = Pace(SECONDS_BETWEEN)


def a500a_url(zip_name):
    """A game's zip on A500A."""
    return A500A_GAMES + urllib.parse.quote(zip_name)


def disks_path(zip_name):
    return A500A_DISKS / f"{zip_name}.json"


def read_whdownload():
    """WHDownload's ALL page, as kept: UTF-8 ("Alien³")."""
    return gzip.decompress(WHDOWNLOAD_PAGE.read_bytes()).decode("utf-8", "replace")


def load_json(path, default):
    return json.loads(path.read_text()) if path.exists() else default
