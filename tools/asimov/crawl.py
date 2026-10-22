"""Lists every file in the Asimov Apple II games archive, by folder.

Writes asimov_games.json next to this script: {folder path: [file names]}.
It's a raw listing of the archive as it is, not a checked list of games.

    python3 tools/asimov/crawl.py

Takes about 30 seconds. Last run 2026-10-22: 387 folders, 10,688 files,
5,886 of them disk images.
"""
import json
import re
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

BASE = "https://mirrors.apple2.org.za"
ROOT = "/ftp.apple.asimov.net/images/games/"
OUT = Path(__file__).with_name("asimov_games.json")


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
