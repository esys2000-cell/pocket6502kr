"""Reads the Amiga's two online archives into the on-disk cache
(sites.CACHE) the catalog is built from (notes AMIGA_ONLINE_DESIGN.md).
A batch at a time; stop it any time and run it again:

    python3 tools/amiga/crawl.py --minutes 10            # as much as 10 minutes take
    python3 tools/amiga/crawl.py --batch 500             # or the next 500 games' disks
    python3 tools/amiga/crawl.py --status                # done, left, failed
    python3 tools/amiga/crawl.py --minutes 10 --part 1/3 # and 2/3, 3/3, run side by side

First the lists, each read once and kept: WHDownload's ALL page (every game
on it, one request) and A500A's games (the all-games zip's table of
contents, two range requests; the zip itself is never downloaded). Then each
A500A game's disks: the ADF names in its zip, two range requests a zip,
saved the moment they're read; the next run skips what's saved. A zip that
fails is noted in failed.json and tried again by a later run.

One request a second a crawler (sites.SECONDS_BETWEEN): about 2 s a game,
so the 1,437 games take about 50 minutes; with --part K/N, N crawlers run
side by side, each on every Nth game.
"""
import argparse
import gzip
import json
import sys
import time
from pathlib import Path

import sites  # this folder's sites.py: the sites, the pace and the cache

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
from remote_zip import central_directory, entries  # noqa: E402  (tools/)


def whdownload_page():
    """WHDownload's ALL page, read once and kept."""
    if not sites.WHDOWNLOAD_PAGE.exists():
        print("reading WHDownload's games...", flush=True)
        sites.write_atomically(sites.WHDOWNLOAD_PAGE, gzip.compress(sites.pace.fetch(sites.WHDOWNLOAD_ALL)))
    return sites.read_whdownload()


def a500a_games():
    """A500A's games' zips, by name: the all-games zip's contents, read once and kept."""
    if not sites.A500A_NAMES.exists():
        print("reading A500A's games...", flush=True)
        sites.pace.wait()
        names = [name for name, _ in entries(central_directory(sites.A500A_ALL_GAMES, headers=sites.HEADERS))]
        sites.write_atomically(sites.A500A_NAMES, json.dumps(names, indent=0).encode())
    return json.loads(sites.A500A_NAMES.read_text())


def list_disks(zip_name):
    sites.pace.wait()
    directory = central_directory(sites.a500a_url(zip_name), headers=sites.HEADERS)
    return [[name, size] for name, size in entries(directory)]


def status():
    whd = "read" if sites.WHDOWNLOAD_PAGE.exists() else "not read"
    games = sites.load_json(sites.A500A_NAMES, None)
    print(f"WHDownload's games: {whd}")
    if games is None:
        print("A500A's games: not read")
    else:
        done = sum(1 for g in games if sites.disks_path(g).exists())
        print(f"A500A's games' disks: {done} of {len(games)} read, {len(games) - done} left")
    failed = sites.load_json(sites.FAILED, {})
    print(f"failed (tried again next run): {len(failed)}")
    for key, reason in list(failed.items())[:10]:
        print(f"  {key}: {reason}")


def crawl(batch, minutes=None, part=(1, 1)):
    """
    The lists, then the next [batch] games' disks, or as many as [minutes]
    take, whichever ends first; of the games, only [part] (K of N: every Nth
    from the Kth), so N crawlers share them without meeting.
    """
    deadline = time.monotonic() + minutes * 60 if minutes else None
    whdownload_page()
    k, n = part
    todo = [g for g in a500a_games()[k - 1::n] if not sites.disks_path(g).exists()]
    print(f"part {k}/{n}: {len(todo)} games' disks to read", flush=True)
    started = time.monotonic()
    tried = {}
    done = 0
    for zip_name in todo:
        if done >= batch or (deadline and time.monotonic() >= deadline):
            break
        try:
            sites.write_atomically(sites.disks_path(zip_name), json.dumps(list_disks(zip_name)).encode())
        except Exception as error:
            tried[zip_name] = str(error)
        done += 1
        if done % 25 == 0:
            each = (time.monotonic() - started) / done
            left = min(len(todo), batch) - done
            print(f"part {k}/{n}: {done} of {len(todo)}, about {left * each / 60:.0f} minutes left", flush=True)
    # Failures of this run replace earlier ones for the same zip; what read this time is cleared.
    # Parts run side by side write failed.json in turn: read it again just before, to keep the others'.
    failed = {key: why for key, why in sites.load_json(sites.FAILED, {}).items() if not sites.disks_path(key).exists()}
    failed.update(tried)
    sites.write_atomically(sites.FAILED, json.dumps(failed, indent=1).encode())
    print(f"this run: {done} games; {len(tried)} failures")
    status()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--batch", type=int, help="games' disks to read this run")
    parser.add_argument("--minutes", type=float, help="stop after this many minutes (between games)")
    parser.add_argument("--part", default="1/1", help="K/N: this crawler's share of the games, every Nth from the Kth")
    parser.add_argument("--status", action="store_true", help="how far the crawl is")
    args = parser.parse_args()
    if args.status:
        status()
    elif args.batch or args.minutes:
        begun = time.monotonic()
        try:
            k, n = (int(x) for x in args.part.split("/"))
            if not 1 <= k <= n:
                parser.error("--part is K/N with 1 <= K <= N")
            crawl(args.batch or 10**9, args.minutes, (k, n))
            print(f"took {(time.monotonic() - begun) / 60:.1f} minutes")
        except KeyboardInterrupt:
            print("\nstopped: everything read so far is kept; run again to go on")
    else:
        parser.print_help()
