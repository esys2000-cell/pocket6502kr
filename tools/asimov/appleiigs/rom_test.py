"""Boots every IIgs release's boot disk on ROM 01 and on ROM 03 in the
app's KEGS core (kegs_boot_probe, a PC build of it), to find the games
that only run on one ROM.

    cmake -G Ninja -B build-tests -S android/families/apple/src/test/cpp   # once
    cmake --build build-tests --target kegs_boot_probe
    python3 tools/asimov/appleiigs/rom_test.py          # -> rom_tests.json, pictures
    python3 tools/asimov/appleiigs/build_catalog.py     # marks "rom" from it

Needs the ROMs in roms/ (AppleIIgs_ROM01.rom, AppleIIgs_ROM03.rom) and
downloads the disks into the mirror cache (../mirror.py). Each disk runs
SECONDS emulated seconds per ROM; disks already in rom_tests.json aren't
run again (delete an entry to rerun it).

rom_tests.json keeps what each run ended on: {boot disk (lower case):
{"01": run, "03": run, "needs": "01"|"03"|absent}}, run = {"mode", "colours",
"monitor", "text"}, or {"error"}. "needs" is worked out from the runs each
time (verdict()), so a change to the rule doesn't need the disks run again.
The last screens of every disk that needs one ROM go to rom_pictures/
(gitignored): check them by eye.
"""
import json
import os
import re
import subprocess
import sys
import tempfile
import zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

HERE = Path(__file__).parent
REPO = HERE.parents[2]
sys.path.insert(0, str(HERE.parent))

from build_catalog import build, releases_from_crawls  # noqa: E402  (its boot disks, not a second copy)
from mirror import local  # noqa: E402

PROBE = REPO / "build-tests" / "kegs" / "kegs_boot_probe"
ROMS = {"01": REPO / "roms" / "AppleIIgs_ROM01.rom", "03": REPO / "roms" / "AppleIIgs_ROM03.rom"}
OUT = HERE / "rom_tests.json"
PICTURES = HERE / "rom_pictures"
SECONDS = 40
LINE = re.compile(r"t=(\d+) mode=(\w+) colours=(\d+) hash=(\w+) brk=(\d) text=(.*)")
MAX_BYTES = 40 * 1024 * 1024              # what the app unzips (KegsDiskUnpack.MAX_BYTES)


def reached_game(run):
    """Did the run end in the game: graphics, not the monitor's '*' prompt
    or text (an error, garbage, a loader stuck)? A super hi-res screen of
    one colour is blank, not the game yet; two can be (a GS/OS dialog)."""
    if "error" in run or run["monitor"]:
        return False
    return (run["mode"] == "shr" and run["colours"] > 1) or (run["mode"] in ("hires", "lores") and run["colours"] > 4)


def verdict(runs):
    """The ROM a disk needs: the one it reached the game on when the other didn't."""
    on = [rom for rom in ROMS if reached_game(runs[rom])]
    return on[0] if len(on) == 1 else None


def probe(rom, disk, picture):
    """One run: the last second kegs_boot_probe reports."""
    with tempfile.TemporaryDirectory() as scratch:
        run = subprocess.run([str(PROBE), str(ROMS[rom]), str(disk), scratch, str(SECONDS), str(picture)],
                             capture_output=True, text=True, timeout=600)
    lines = [m.groups() for m in map(LINE.match, run.stdout.splitlines()) if m]
    if run.returncode or not lines:
        return {"error": (run.stderr or run.stdout)[-200:] or f"exit {run.returncode}"}
    _, mode, colours, _, brk, text = lines[-1]
    return {"mode": mode, "colours": int(colours), "monitor": brk == "1", "text": text.strip()[:40]}


def disk_file(where, name, into):
    """The disk on this machine: loose in the mirror cache, or out of its zip into [into]."""
    if not where.lower().endswith(".zip"):
        return local(where + name)
    with zipfile.ZipFile(local(where)) as z:
        entry = next(i for i in z.infolist() if i.filename.rsplit("/", 1)[-1] == name and not i.is_dir())
        if entry.file_size > MAX_BYTES:
            raise ValueError(f"{entry.file_size} bytes: more than the app unzips")
        out = Path(into) / ("disk" + Path(name).suffix)
        out.write_bytes(z.read(entry))
        return out


def boot_disks():
    """(boot disk, where it is) for every release, as build_catalog.py picks them."""
    overrides = json.loads((HERE / "overrides.json").read_text())
    releases, _ = releases_from_crawls()
    _, disks, _, _ = build(releases, overrides, {})
    where = {d.lower(): (d, r.where) for r in releases for d in r.disks}
    return sorted(where[d] for d, e in disks.items() if e.get("boot") and d in where)


def picture_stem(name):
    """A disk's pictures are rom_pictures/<stem>.rom01.ppm and .rom03.ppm."""
    return re.sub(r"[^A-Za-z0-9]+", "_", name)[:60].lower()


def run_disk(item):
    name, where = item
    stem = picture_stem(name)
    with tempfile.TemporaryDirectory() as into:
        try:
            disk = disk_file(where, name, into)
        except Exception as error:
            return name, {rom: {"error": str(error)[:200]} for rom in ROMS}
        return name, {rom: probe(rom, disk, PICTURES / f"{stem}.rom{rom}.ppm") for rom in ROMS}


def save(results):
    for runs in results.values():
        runs.pop("needs", None)
        needs = verdict(runs)
        if needs:
            runs["needs"] = needs
    OUT.write_text(json.dumps(dict(sorted(results.items())), indent=1, ensure_ascii=False) + "\n")


def main():
    if not PROBE.exists() or not all(r.exists() for r in ROMS.values()):
        sys.exit(f"needs {PROBE} and {', '.join(map(str, ROMS.values()))}: see this script's notes")
    PICTURES.mkdir(exist_ok=True)
    results = json.loads(OUT.read_text()) if OUT.exists() else {}
    todo = [(n, w) for n, w in boot_disks() if n.lower() not in results]
    print(f"{len(todo)} boot disks to run ({len(results)} run before)")
    with ThreadPoolExecutor(os.cpu_count()) as pool:
        for n, (name, runs) in enumerate(pool.map(run_disk, todo), 1):
            results[name.lower()] = runs
            if verdict(runs):
                print(f"  needs ROM {verdict(runs)}: {name}")
            if n % 50 == 0:
                print(f"  {n}/{len(todo)}")
                save(results)
    save(results)
    # Only the screens of disks that need one ROM are worth looking at.
    keep = {picture_stem(k) for k, v in results.items() if v.get("needs")}
    for p in PICTURES.glob("*.ppm"):
        if p.name.split(".rom")[0] not in keep:
            p.unlink()
    print(f"{len(results)} run; {sum(1 for v in results.values() if v.get('needs'))} need one ROM")


if __name__ == "__main__":
    main()
