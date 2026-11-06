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
import struct
import sys
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from crawl import BASE

EOCD = b"PK\x05\x06"            # end of central directory record
ENTRY = b"PK\x01\x02"           # one central directory entry
TAIL = 22 + 0xFFFF              # the EOCD record plus the longest zip comment
UTF8 = 0x800                    # general purpose flag: names are UTF-8, not CP437


def fetch(url, first=None, last=None):
    """Bytes first..last of url (both inclusive); the last `-last` bytes if first is None."""
    span = f"-{last}" if first is None else f"{first}-{last}"
    request = urllib.request.Request(url, headers={"Range": f"bytes={span}"})
    with urllib.request.urlopen(request, timeout=60) as response:
        return response.read()


def central_directory(url):
    """The zip's central directory: from the tail if it's there, else a second request."""
    tail = fetch(url, last=TAIL)
    at = tail.rfind(EOCD)
    if at < 0:
        raise ValueError("no end of central directory record (not a zip, or zip64)")
    size, offset = struct.unpack_from("<II", tail, at + 12)
    if offset == 0xFFFFFFFF:
        raise ValueError("zip64 is not read")
    # The directory sits right before the EOCD record; if the tail has it, use it.
    start = at - size
    if start >= 0:
        return tail[start:at]
    return fetch(url, offset, offset + size - 1)


def names(directory):
    """The file names in a central directory, in order, folders left out."""
    out, at = [], 0
    while directory.startswith(ENTRY, at):
        flags, = struct.unpack_from("<H", directory, at + 8)
        name_len, extra_len, comment_len = struct.unpack_from("<HHH", directory, at + 28)
        raw = directory[at + 46: at + 46 + name_len]
        name = raw.decode("utf-8" if flags & UTF8 else "cp437")
        if not name.endswith("/"):
            out.append(name)
        at += 46 + name_len + extra_len + comment_len
    return out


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
