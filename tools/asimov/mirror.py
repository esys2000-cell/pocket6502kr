"""Local copies of files on the Asimov mirror, downloaded once into a cache
outside the repo (~/.cache/pocket6502/asimov, or $ASIMOV_CACHE), under
their path on the mirror.

    from mirror import local
    local("/ftp.apple.asimov.net/images/gs/games/Arkanoid.zip")   # a Path

    python3 tools/asimov/mirror.py appleiigs/asimov_games.json ...   # fetch every file in these crawls
"""
import json
import os
import sys
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from crawl import BASE

CACHE = Path(os.environ.get("ASIMOV_CACHE", Path.home() / ".cache" / "pocket6502" / "asimov"))


def local(path):
    """The file at path on the mirror (unquoted, as zips.py lists it), downloaded if it isn't yet."""
    out = CACHE / path.lstrip("/")
    if not out.exists():
        out.parent.mkdir(parents=True, exist_ok=True)
        tmp = out.with_name(out.name + ".part")
        with urllib.request.urlopen(BASE + urllib.parse.quote(path), timeout=120) as response:
            if "text/html" in response.headers.get("Content-Type", ""):
                raise FileNotFoundError(f"{path}: not on the mirror (it answered with a page)")
            tmp.write_bytes(response.read())
        tmp.rename(out)
    return out


def crawl_files(crawl):
    """Every file path (unquoted) in a crawl made by crawl.py."""
    return [urllib.parse.unquote(folder) + f for folder, files in json.loads(crawl.read_text()).items() for f in files]


if __name__ == "__main__":
    here = Path(__file__).parent
    paths = [p for a in sys.argv[1:] for p in crawl_files(here / a)]

    def fetch(path):
        try:
            local(path)
            return None
        except Exception as error:
            return f"{path}: {error}"
    with ThreadPoolExecutor(8) as pool:
        failed = [e for e in pool.map(fetch, paths) if e]
    for e in failed:
        print("not fetched", e)
    print(len(paths) - len(failed), "of", len(paths), "files in", CACHE)
