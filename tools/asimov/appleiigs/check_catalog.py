"""Checks the app's iigs_catalog.json against what a person verified, and
that it never overlaps the Apple II catalog. Run after build_catalog.py.

    python3 tools/asimov/appleiigs/check_catalog.py
"""
import json
import sys
from pathlib import Path

HERE = Path(__file__).parent
ASSETS = HERE.parents[2] / "android" / "app" / "src" / "main" / "assets"
C = json.loads((ASSETS / "iigs_catalog.json").read_text())
APPLE_II = json.loads((ASSETS / "disk_catalog.json").read_text())
G, D = C["games"], C["disks"]
fails = []


def disk(f):
    e = D.get(f.lower())
    if e is None:
        fails.append(f"{f}: not in catalog")
    return e or {}


def game_of(f):
    return disk(f).get("game")


def together(*files):
    ids = {game_of(f) for f in files}
    if len(ids) != 1:
        fails.append(f"{files}: should be one game, are {ids}")


def apart(a, b):
    if game_of(a) == game_of(b):
        fails.append(f"{a} and {b}: one game, should be apart")


def title(f, want):
    got = G.get(game_of(f), {}).get("title")
    if got != want:
        fails.append(f"{f}: title {got!r}, want {want!r}")


def boots(f, want=True):
    if bool(disk(f).get("boot")) != want:
        fails.append(f"{f}: boot is {disk(f).get('boot')}, want {want}")


def rom(f, want):
    if disk(f).get("rom") != want:
        fails.append(f"{f}: rom {disk(f).get('rom')}, want {want}")


# Every game is a IIgs game; no game or disk is in the Apple II catalog too.
if any(g.get("machine") != "IIgs" for g in G.values()):
    fails.append("a game not marked IIgs")
for k in ("games", "disks"):
    both = set(C[k]) & set(APPLE_II[k])
    if both:
        fails.append(f"{k} in both catalogs: {sorted(both)[:5]}")
# Each disk's game is there, each set has one boot disk, releases are named.
for f, e in D.items():
    if e["game"] not in G:
        fails.append(f"{f}: game {e['game']} missing")
sets = {}
for f, e in D.items():
    sets.setdefault((e["game"], e.get("set")), []).append(f)
for gid, g in G.items():
    n = len(g.get("releases", [])) or 1
    for s in range(1, n + 1):
        if (gid, s if n > 1 else None) not in sets:
            fails.append(f"{gid}: set {s} has no disks")

# The IIgs disks filed with the Apple II games join their IIgs game.
together("Alien Mind Dk1.2mg", "alien mind GS PRODOS (san inc pack).po",
         "Alien Mind (1988)(PBI)[b](Disk 1 of 3)[No Boot].2mg")
together("LemminGS1.po", "LemminGS1.2mg", "LemminGS.2mg")
title("LemminGS1.po", "LemminGS")
# Releases of one game across zips, loose cracks and TOSEC
together("Battle Chess.2mg", "BATTLE CHESS.2mg", "Battle Chess (1989)(Interplay)[b][cr].2mg")
together("mindscape_dejavu_d1_cracked.po", "Deja Vu (1988)(Icom)[No Boot].2mg")
apart("mindscape_dejavu_d1_cracked.po", "mindscape_dejavuii_d1_cracked.po")
together("taito_arkanoidii_cracked.po", "Arkanoid II.2mg")
apart("Arkanoid.2mg", "Arkanoid II.2mg")
together("thesoftwaretoolworks_chessmaster2100_d1_cracked.po", "Chess Master Dk1.2mg",
         "chess master PRODOS GS (san inc pack).po")
together("King's Quest II Dk1.2mg", "King's Quest II - Romancing The Throne (1988)(Sierra)(Disk 1 of 2).2mg")
apart("King's Quest Dk1.2mg", "King's Quest II Dk1.2mg")
together("ZANY GOLF Demo.2mg", "ZANY GOLF.2mg")
title("Bard's Tale, The (1987)(Interplay)(Disk 1 of 2).2mg", "The Bard's Tale")
# A zip of one disk can be run unzipped: its name is listed too.
if D.get("arkanoid.zip", {}).get("game") != game_of("Arkanoid.2mg"):
    fails.append("Arkanoid.zip: not listed as Arkanoid")
# TOSEC's [No Boot] isn't a label and doesn't boot; [Save] is a save disk.
boots("Airball (1990)(MicroDeal)[b][No Boot].2mg", False)
if disk("Airball (1990)(MicroDeal)[b][No Boot].2mg").get("label"):
    fails.append("Airball [No Boot]: labelled")
if disk("Alien Mind (1988)(PBI)[b][Save No Boot].2mg").get("label") != "Save":
    fails.append("Alien Mind [Save No Boot]: not a Save disk")
# Boot disks: Disk 1 over a character disk; System over Program (it boots on both ROMs)
boots("Alien Mind Dk1.2mg")
boots("Bard's Tale Character Disk.2mg", False)
boots("Cryllan Mission 2nd System.2mg")
# ROM (rom_tests.json, every pair of screens checked by eye on 2026-11-06):
# ROM 03 stops on text or in the monitor where ROM 01 reaches the game.
# Alien Mind's crack is the comp.sys.apple2 FAQ's own example.
for f in ["Alien Mind Dk1.2mg", "Skate or Die.2mg", "Skate Or Die (1988)(Electronic Arts).2mg",
          "StarWizard (2002).2mg", "Rampage.2mg", "LODE_RUNNER.2MG", "Lode Runner Revisited.2mg"]:
    rom(f, "01")
# Reaches the game on both (Captain Blood: PRESS FIRE TO BEGIN on ROM 03 too).
for f in ["Captain Blood.2mg", "1942.2mg", "Arkanoid.2mg"]:
    rom(f, None)
# One release's ROM isn't another's: the san inc Alien Mind isn't marked.
rom("alien mind GS PRODOS (san inc pack).po", None)
# Damaged on Asimov (overrides "broken"): the disk, and its zip's name, say so; nothing else does.
for f in ["DOTW (Defender Of The World ).2mg", "DOTW (Defender Of The World ).2mg.zip",
          "GSInvaders.2mg", "GSInvaders.2mg.zip"]:
    if "backwards" not in disk(f).get("broken", ""):
        fails.append(f"{f}: not marked broken")
if sum(1 for e in D.values() if "broken" in e) != 4:
    fails.append(f"{sum(1 for e in D.values() if 'broken' in e)} disks marked broken, want 4")

if fails:
    print(f"{len(fails)} problems:")
    for f in fails:
        print("  " + f)
    sys.exit(1)
print("all checks pass")
