"""Measures which games need the 130XE (notes 15.19, AM6): downloads each
catalog game's dump (one request a second, kept in the cache), and boots its
boot file on the 800XL and on the 130XE, both on AltirraOS, in the PC build of
libretro-atari800 (probe/atari_probe). Emulation is exact, so a program that
never touches the 130XE's extra memory leaves the two machines' RAM the same,
byte for byte (measured 2026-11-21: 0 bytes apart for Winter Games, Mancala,
Elite, DoomA8, Connector 26). One that uses it, or checks for it and refuses,
leaves them apart (Bursting Cherry Slots 24,000 bytes, Wordex Double 37,000):
it needs the 130XE, a superset of the 800XL, so starting it there is never
wrong. A program that waits before doing either (Marian, blank for minutes)
gets no verdict; its page's text may still name a model.

    tools/atarimania/probe/build.sh                              # once
    python3 tools/atarimania/measure.py --minutes 10 [--part 1/3]
    python3 tools/atarimania/measure.py --status
    python3 tools/atarimania/measure.py --file "some game.atr"   # one file, said aloud

Results go to the cache's measured.json, {game id: {"apart": [bytes at 10 s,
at 20 s], "needs": "130XE" or absent}, or {"fail": why}}, saved after every
game, so a run stops any time and the next goes on; build_catalog.py takes
"needs" over a page's text. Games already measured aren't run again (delete an
entry to rerun it). About a second a game, besides its download.
"""
import argparse
import json
import subprocess
import tempfile
import time
import urllib.parse
import zipfile
from pathlib import Path

import atarimania as am

HERE = Path(__file__).parent
REPO = HERE.parents[1]
PROBE = HERE / "probe" / "build" / "atari_probe"
CORE = REPO / "android" / "families" / "atari" / "build" / "pc-core" / "atari800_libretro.so"
DUMPS = am.CACHE / "dumps"
MEASURED = am.CACHE / "measured.json"

# atari800_system's values for the two machines compared (AtariModel.system).
XL, XE = "800XL (64K)", "130XE (128K)"
SECONDS = (10, 20)
# More bytes apart than this: the program noticed the extra memory (the same program is 0 apart).
APART = 16


def ram_after(file: Path, system: str, work: Path):
    """[file] booted on [system] with AltirraOS (an empty system folder): its RAM at each of SECONDS; None when it won't load."""
    out = work / system.split()[0]
    empty = work / "system"
    empty.mkdir(exist_ok=True)
    result = subprocess.run([str(PROBE), str(CORE), str(empty), str(work), str(file), system, "PAL", str(out),
                             *map(str, SECONDS)], capture_output=True, timeout=600)
    if result.returncode != 0:
        return None
    return [Path(f"{out}.{t}.ram").read_bytes() for t in SECONDS]


def measure(file: Path) -> dict:
    """How far apart the 800XL's and 130XE's RAM end up running [file], and the 130XE when it needs it."""
    with tempfile.TemporaryDirectory() as tmp:
        work = Path(tmp)
        xl, xe = ram_after(file, XL, work), ram_after(file, XE, work)
    if xl is None or xe is None:
        return {"fail": "won't load"}
    apart = [sum(a != b for a, b in zip(x, e)) for x, e in zip(xl, xe)]
    result = {"apart": apart}
    if max(apart) > APART:
        result["needs"] = "130XE"
    return result


def boot_files(catalog: dict) -> dict:
    """Each game's boot file name (lower case) in its first set, by game id."""
    boots = {}
    for name, disk in catalog["disks"].items():
        if disk.get("boot") and disk.get("set", 1) == 1:
            boots.setdefault(disk["game"], name)
    return boots


def dump_for(dump: str) -> Path:
    path = DUMPS / dump
    if not path.exists():
        am.write_atomically(path, am.fetch(am.DUMPS + urllib.parse.quote(dump)))
    return path


def extract(dump: Path, name: str, into: Path):
    """The file [name] (lower case) from the zip [dump], written into [into]; None when it isn't there."""
    with zipfile.ZipFile(dump) as z:
        member = next((i for i in z.infolist() if i.filename.rsplit("/", 1)[-1].lower() == name), None)
        if member is None:
            return None
        target = into / member.filename.rsplit("/", 1)[-1]
        target.write_bytes(z.read(member))
        return target


def batch(minutes, part):
    built = HERE / "build"
    catalog = json.loads((built / "atari_catalog.json").read_text())
    index = json.loads((built / "atarimania_index.json").read_text())["games"]
    boots = boot_files(catalog)
    k, n = part
    games = [g for g in index if g["game"] in boots][k - 1::n]
    deadline = time.monotonic() + minutes * 60
    done = 0
    for game in games:
        if time.monotonic() >= deadline:
            break
        if game["game"] in am.load_json(MEASURED, {}):
            continue
        try:
            with tempfile.TemporaryDirectory() as tmp:
                file = extract(dump_for(game["downloads"][0]), boots[game["game"]], Path(tmp))
                result = measure(file) if file else {"fail": "boot file not in the first download"}
        except Exception as error:
            result = {"fail": f"{type(error).__name__}: {error}"}
        # Parts run side by side: read again, add this game, write.
        measured = am.load_json(MEASURED, {})
        measured[game["game"]] = result
        am.write_atomically(MEASURED, json.dumps(measured, indent=0).encode())
        done += 1
        if "needs" in result:
            print(f"{game['title']}: needs the {result['needs']}", flush=True)
    print(f"this run: {done} games measured")
    status()


def status():
    measured = am.load_json(MEASURED, {})
    needs = sum("needs" in r for r in measured.values())
    failed = sum("fail" in r for r in measured.values())
    print(f"games measured: {len(measured)}; needing the 130XE: {needs}; not measured (failed): {failed}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--minutes", type=float, help="stop after this many minutes (between games)")
    parser.add_argument("--part", default="1/1", help="K/N: this run's share of the games, every Nth from the Kth")
    parser.add_argument("--status", action="store_true")
    parser.add_argument("--file", type=Path, help="measure one file and print what it found")
    args = parser.parse_args()
    if args.status:
        status()
    elif args.file:
        print(json.dumps(measure(args.file.resolve()), indent=1))
    elif args.minutes:
        k, n = (int(x) for x in args.part.split("/"))
        try:
            batch(args.minutes, (k, n))
        except KeyboardInterrupt:
            print("\nstopped: everything measured so far is kept")
    else:
        parser.print_help()
