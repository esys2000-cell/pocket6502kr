"""Reads Atarimania's Atari 8-bit game pages, and the file list inside each
page's downloads, into the on-disk cache (atarimania.CACHE) the catalog is built
from (notes 15.19). A batch at a time; stop it any time and run it again:

    python3 tools/atarimania/crawl.py --minutes 10   # as many game pages as 10 minutes take
    python3 tools/atarimania/crawl.py --batch 500    # or the next 500, however long
    python3 tools/atarimania/crawl.py --status       # done, left, failed
    python3 tools/atarimania/crawl.py --minutes 10 --part 1/3   # and 2/3, 3/3, run side by side

Each page is saved the moment it's read, and each of its downloads' file
lists (two range requests a zip, the zip itself never downloaded); the next
run skips what's saved. A page or zip that fails is noted in failed.json
and tried again by a later run, once. The list of game pages comes from the
site's sitemaps, read on the first run and kept.

One request a second (atarimania.SECONDS_BETWEEN), about three a page with
its download's listing: about 3.4 s a page (measured 2026-11-21), so 10
minutes reads about 175 pages, and the whole site (12,042) about 11 hours.
With --part K/N, N crawlers run side by side, each on every Nth page (the
user chose 3, 2026-11-21: three requests a second in all, about 4 hours).
"""
import argparse
import gzip
import html as htmllib
import time
import json
import re
import sys
import urllib.parse
from pathlib import Path

import atarimania as am  # this folder's atarimania.py: the site, the pace and the cache

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
from remote_zip import central_directory, entries  # noqa: E402  (tools/)

DUMP_LINK = re.compile(re.escape(am.DUMPS) + r'([^"\'<>\s]+?\.zip)', re.IGNORECASE)


def game_urls():
    """Every Atari 8-bit game page, in the sitemaps' order; read once, then kept."""
    if am.URLS.exists():
        return json.loads(am.URLS.read_text())
    urls = []
    for sitemap in am.SITEMAPS:
        text = am.fetch(sitemap).decode("utf-8", "replace")
        urls += [u for u in re.findall(r"<loc>([^<]+)</loc>", text) if am.GAME_PAGE in u]
    urls = list(dict.fromkeys(urls))
    am.write_atomically(am.URLS, json.dumps(urls, indent=0).encode())
    return urls


JSON_ESCAPE = re.compile(r"\\u([0-9a-fA-F]{4})")


def dumps_of(html):
    """
    A page's downloads: the dump zips' names, as linked, once each. A link
    may be in the page's HTML ("Aztek&#x27;s_Revenge.zip") or in the JSON
    it embeds ("Air_Attack_Computer_\\u0026_Video_Games.zip"): HTML
    entities, JSON escapes and URL escapes are all decoded.
    """
    def name(link):
        return urllib.parse.unquote(JSON_ESCAPE.sub(lambda m: chr(int(m.group(1), 16)), htmllib.unescape(link)))
    return list(dict.fromkeys(name(m) for m in DUMP_LINK.findall(html)))


def list_zip(dump):
    am.paced()
    directory = central_directory(am.DUMPS + urllib.parse.quote(dump), headers=am.HEADERS)
    return [[name, size] for name, size in entries(directory)]


def missing_zips(html):
    return [d for d in dumps_of(html) if not am.zip_path(d).exists()]


def status():
    urls = game_urls()
    pages = sum(1 for u in urls if am.page_path(u).exists())
    failed = am.load_json(am.FAILED, {})
    zips_done = len(list(am.ZIPS.glob("*.json"))) if am.ZIPS.exists() else 0
    print(f"game pages: {pages} of {len(urls)} read, {len(urls) - pages} left")
    print(f"downloads listed: {zips_done}")
    print(f"failed (tried again next run): {len(failed)}")
    for key, reason in list(failed.items())[:10]:
        print(f"  {key}: {reason}")


def crawl(batch, minutes=None, part=(1, 1)):
    """
    The next [batch] pages, or as many as [minutes] take (stopping between
    pages), whichever ends first; of the list, only [part] (K of N: every
    Nth page from the Kth), so N crawlers share it without meeting.
    """
    deadline = time.monotonic() + minutes * 60 if minutes else None
    k, n = part
    urls = game_urls()[k - 1::n]
    tried = {}
    done = 0
    for url in urls:
        if done >= batch or (deadline and time.monotonic() >= deadline):
            break
        if am.page_path(url).exists():
            html = am.read_page(url)
            # A page read before its zips were all listed (a stop mid-page): finish them.
            todo = missing_zips(html)
            if not todo:
                continue
        else:
            try:
                raw = am.fetch(url)
            except Exception as error:
                tried[url] = str(error)
                done += 1
                continue
            am.write_atomically(am.page_path(url), gzip.compress(raw))
            html = raw.decode("utf-8", "replace")
            todo = missing_zips(html)
        for dump in todo:
            try:
                am.write_atomically(am.zip_path(dump), json.dumps(list_zip(dump)).encode())
            except Exception as error:
                tried[f"zip {dump}"] = str(error)
        done += 1
        if done % 25 == 0:
            print(f"{done} pages", flush=True)
    # Failures of this run replace earlier ones for the same page; what read this time is cleared.
    # Parts run side by side write failed.json in turn: read it again just before, to keep the others'.
    failed = am.load_json(am.FAILED, {})
    failed = {k: v for k, v in failed.items() if not (k.startswith("zip ") and am.zip_path(k[4:]).exists())
              and not (k.startswith("http") and am.page_path(k).exists())}
    failed.update(tried)
    am.write_atomically(am.FAILED, json.dumps(failed, indent=1).encode())
    print(f"this run: {done} pages; {len(tried)} failures")
    status()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--batch", type=int, help="game pages to read this run")
    parser.add_argument("--minutes", type=float, help="stop after this many minutes (between pages)")
    parser.add_argument("--part", default="1/1", help="K/N: this crawler's share of the list, every Nth page from the Kth")
    parser.add_argument("--status", action="store_true", help="how far the crawl is")
    args = parser.parse_args()
    if args.status:
        status()
    elif args.batch or args.minutes:
        started = time.monotonic()
        try:
            k, n = (int(x) for x in args.part.split("/"))
            if not 1 <= k <= n:
                parser.error("--part is K/N with 1 <= K <= N")
            crawl(args.batch or 10**9, args.minutes, (k, n))
            print(f"took {(time.monotonic() - started) / 60:.1f} minutes")
        except KeyboardInterrupt:
            print("\nstopped: everything read so far is kept; run again to go on")
    else:
        parser.print_help()
