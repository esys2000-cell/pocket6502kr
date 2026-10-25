"""Lists every file in one folder of the Asimov Apple II archive, by folder.

    python3 tools/asimov/crawl.py               # images/games       -> asimov_games.json
    python3 tools/asimov/crawl.py educational   # images/educational -> asimov_educational.json

Writes {folder path: [file names]} next to this script. It's a raw listing of
the archive as it is, not a checked list of games.

Takes about 30 seconds a folder. Last runs: games 2026-10-22 (387 folders,
10,688 files, 5,886 of them disk images); educational 2026-10-25.
"""
import json
import re
import sys
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

BASE = "https://mirrors.apple2.org.za"
AREA = sys.argv[1] if len(sys.argv) > 1 else "games"
ROOT = f"/ftp.apple.asimov.net/images/{AREA}/"
OUT = Path(__file__).with_name(f"asimov_{AREA}.json")


def listing(path):
    """The subfolders and files in one folder of the mirror's HTML index."""
    try:
        html = urllib.request.urlopen(BASE + path, timeout=30).read().decode("utf-8", "replace")
    except Exception as error:
        print(f"skipped {path}: {error}")
        return [], []
    dirs, files = [], []
    for href in re.findall(r'href="([^"]+)"', html):
        if href.startswith(("http", "/", "#", "?")) or href == "../":
            continue
        name = urllib.parse.unquote(href)
        if name.endswith("/"):
            dirs.append(name.rstrip("/"))
        else:
            files.append(name)
    return dirs, files


def crawl():
    result, todo = {}, [ROOT]
    with ThreadPoolExecutor(8) as pool:
        while todo:
            batch, todo = todo, []
            for path, (dirs, files) in zip(batch, pool.map(listing, batch)):
                if files:
                    result[path] = files
                todo += [path + urllib.parse.quote(d) + "/" for d in dirs]
    return dict(sorted(result.items()))


if __name__ == "__main__":
    data = crawl()
    OUT.write_text(json.dumps(data, indent=1, ensure_ascii=False))
    print(len(data), "folders,", sum(len(v) for v in data.values()), "files ->", OUT)
