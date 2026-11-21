"""Lists the files inside every zip in a crawl, without downloading the zips:
two HTTP range requests each, for the end of the file and its central
directory (the zip's own table of contents).

    python3 tools/asimov/zips.py appleiigs/asimov_games.json appleiigs/asimov_educational.json \\
        appleiigs/asimov_zips.json

Arguments: crawls made by crawl.py, then where to write {zip path: [file
names inside, in the zip's order]}, relative to this script. Folders inside
a zip are kept in the names ("Alien Mind/Alien Mind Dk1.2mg"). A zip that
can't be read is listed with an empty list and reported.

Last run 2026-11-06: 366 zips in gs/games and gs/educational, about 75 seconds.
"""
import json
import sys
import urllib.parse
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from crawl import BASE

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
from remote_zip import central_directory, names  # noqa: E402  (tools/, shared with atarimania/)


def listing(path):
    try:
        return path, names(central_directory(BASE + urllib.parse.quote(path))), None
    except Exception as error:
        return path, [], error


if __name__ == "__main__":
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    here = Path(__file__).parent
    crawls, out = [here / a for a in sys.argv[1:-1]], here / sys.argv[-1]
    zips = [urllib.parse.unquote(folder) + f
            for crawl in crawls
            for folder, files in json.loads(crawl.read_text()).items()
            for f in files if f.lower().endswith(".zip")]
    with ThreadPoolExecutor(8) as pool:
        results = list(pool.map(listing, zips))
    for path, _, error in results:
        if error:
            print(f"unread {path}: {error}")
    data = {path: inner for path, inner, _ in sorted(results)}
    out.write_text(json.dumps(data, indent=1, ensure_ascii=False))
    print(len(data), "zips,", sum(map(len, data.values())), "files inside ->", out)
