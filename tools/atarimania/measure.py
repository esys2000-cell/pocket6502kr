"""Checks one Atari file by hand: does it behave differently on the 130XE
than on the 800XL? (notes 15.19, AM6). Boots it on both, both on AltirraOS,
in the PC build of libretro-atari800 (probe/atari_probe), and compares the
Atari's RAM at 10 and 20 seconds:

    tools/atarimania/probe/build.sh                     # once
    python3 tools/atarimania/measure.py "some game.atr"

Emulation is exact, so a program that never touches the 130XE's extra
memory leaves both machines' RAM the same, byte for byte (0 apart for
Winter Games, Mancala, Elite, DoomA8, Connector 26, Dimo's Castle). One that
uses it, or refuses without it, leaves them tens of thousands apart
(Bursting Cherry Slots, Wordex Double). "Apart" says the machines differ
for it, not which is right: look at the game on each to tell. It's for a
game a player says won't start, not run over the collection (user,
2026-11-21: the 130XE is the app's first model, and the pages' own words
name the rest).
"""
import argparse
import json
import subprocess
import tempfile
from pathlib import Path

HERE = Path(__file__).parent
REPO = HERE.parents[1]
PROBE = HERE / "probe" / "build" / "atari_probe"
CORE = REPO / "android" / "families" / "atari" / "build" / "pc-core" / "atari800_libretro.so"

# atari800_system's values for the two machines compared (AtariModel.system).
XL, XE = "800XL (64K)", "130XE (128K)"
SECONDS = (10, 20)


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
    """How many bytes apart the 800XL's and the 130XE's RAM are, at each of SECONDS, running [file]."""
    with tempfile.TemporaryDirectory() as tmp:
        work = Path(tmp)
        xl, xe = ram_after(file, XL, work), ram_after(file, XE, work)
    if xl is None or xe is None:
        return {"fail": "won't load"}
    return {"seconds": list(SECONDS), "bytes apart": [sum(a != b for a, b in zip(x, e)) for x, e in zip(xl, xe)]}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("file", type=Path)
    print(json.dumps(measure(parser.parse_args().file.resolve())))
