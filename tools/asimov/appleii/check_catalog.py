"""Checks the app's disk_catalog.json against games a person verified. Run after build_catalog.py.

    python3 tools/asimov/appleii/check_catalog.py

Each case: a disk file, the game title it must get, and what else must hold.
Add a case whenever you fix something in overrides.json or the rules.
Also fails if the Kotlin/Python parity fixture is stale (see ../parity_fixture.py).
"""
import json
import sys
from pathlib import Path

HERE = Path(__file__).parent
CATALOG = HERE.parents[2] / "android" / "families" / "apple" / "src" / "main" / "assets" / "disk_catalog.json"
cat = json.loads(CATALOG.read_text())
G, D = cat["games"], cat["disks"]
fails = []


def disk(f):
    e = D.get(f.lower())
    if e is None:
        fails.append(f"{f}: not in catalog")
    return e or {}


def game_of(f):
    return G.get(disk(f).get("game"), {}).get("title")


def same_set(files, boot):
    es = [disk(f) for f in files]
    games = {e.get("game") for e in es}
    sets = {e.get("set") for e in es}
    if len(games) != 1 or len(sets) != 1:
        fails.append(f"{files[0]}...: not one set ({games}, sets {sets})")
    boots = [f for f, e in zip(files, es) if e.get("boot")]
    if boots != [boot]:
        fails.append(f"{files[0]}...: boot is {boots}, want {boot}")


def title(f, want):
    got = game_of(f)
    if got != want:
        fails.append(f"{f}: title {got!r}, want {want!r}")


def label(f, want):
    got = disk(f).get("label")
    if got != want:
        fails.append(f"{f}: label {got!r}, want {want!r}")


def apart(a, b):
    if disk(a).get("game") == disk(b).get("game"):
        fails.append(f"{a} and {b}: same game, should be apart")


def together(a, b):
    if disk(a).get("game") != disk(b).get("game"):
        fails.append(f"{a} and {b}: different games, should be one")


# Ultima V: two full sets plus docs, each with its own boot disk
u5a = ["u5boot.do", "u5brit.do", "u5castle.do", "u5dung.do", "u5dwell.do", "u5keep.do", "u5town.do", "u5under.do"]
same_set(u5a, "u5boot.do")
same_set(["ultima_v_britannia.dsk", "ultima_v_castle.dsk", "ultima_v_program.dsk", "ultima_v_towne.dsk"],
         "ultima_v_program.dsk")
title("u5boot.do", "Ultima V: Warriors of Destiny")
together("u5boot.do", "ultima_v_program.dsk")
label("u5brit.do", "Britannia")

# Wasteland: the numbered set and the boot + master set
same_set(["Wasteland - Disk 1.dsk", "Wasteland - Disk 2.dsk", "Wasteland - Disk 3.dsk", "Wasteland - Disk 4.dsk"],
         "Wasteland - Disk 1.dsk")
same_set(["wastboot.dsk", "wastmst1.dsk", "wastmst2.dsk", "wastmst3.dsk", "wastmst4.dsk"], "wastboot.dsk")
title("wastmst3.dsk", "Wasteland")
label("wastmst3.dsk", "Master 3")

# The Bard's Tale: sequels apart, short names joined, dungeon disks in the set
same_set(["bt1_boot.dsk", "bt1_char.dsk", "bt1_dun1.dsk", "bt1_dun2.dsk"], "bt1_boot.dsk")
same_set(["bards_tale_ii_boot.dsk", "bards_tale_ii_character.dsk",
          "bards_tale_ii_dungeon_s1.dsk", "bards_tale_ii_dungeon_s2.dsk"], "bards_tale_ii_boot.dsk")
label("bards_tale_ii_dungeon_s1.dsk", "Dungeon 1")
apart("bt1_boot.dsk", "bt2_boot.dsk")
apart("bards_tale_ii_boot.dsk", "bards_tale_iii_boot.dsk")
title("bt3_boot.dsk", "The Bard's Tale III: Thief of Fate")

# Zork: releases of one game together, sequels apart
together("Zork I r26-820803.dsk", "infocom_zorki_K88.dsk")
apart("zork_1.dsk", "zork_2.dsk")
apart("zork_2.dsk", "zork_3.dsk")

# King's Quest IV: two 16-disk releases, each its own set
same_set([f"King's Quest IV disk {n} side {s}.nib" for n in range(1, 9) for s in "AB"],
         "King's Quest IV disk 1 side A.nib")
apart("King's Quest IV disk 1 side A.nib", "kq3-1a.nib")

# Letters as disk names, but only when there's a family of them
same_set(["moebiusiia.dsk", "moebiusiib.dsk", "moebiusiic.dsk", "moebiusiid.dsk"], "moebiusiia.dsk")
label("aztec.dsk", None)
title("aztec.dsk", "Aztec")

# Releases of a one-disk game aren't a set
for f in ["Swashbuckler.nib", "swashbuckler.dsk", "kung_fu_master.dsk"]:
    if disk(f).get("boot") or disk(f).get("label"):
        fails.append(f"{f}: one-disk release got a label or boot flag")

# Eamon: every adventure is its own game
apart("eamon-013.dsk", "eamon-014.dsk")
together("eamon-013.dsk", "eamon013.do")
title("eamon-013.dsk", "Eamon Adventure 13")

# Sequels and spin-offs in the same folder stay apart
apart("Super Zaxxon.dsk", "ZAXXON_128K_hr.dsk")
apart("Hacker II (4am crack).dsk", "Hacker (Clean).DSK")
apart("Exodus Construction Set.DSK", "ultima_iii_1.dsk")
apart("castle_smurfenstien.dsk", "Castle Wolfenstein.dsk")

# Spelling variants of one game join, across folders too
together("Impossible Mission II (4am crack) side A.dsk", "ImpossibleMission2-S1.dsk")
together("beachhead_ii.dsk", "Beach-Head II (alt).dsk")
title("bladeofblackpoole1.dsk", "Blade of Blackpoole")

# Compilations list their games, spelled like the catalog
c = G.get(disk("congo_cyclod_goldrush_matingzone.dsk").get("game"), {})
if c.get("contains") != ["Congo", "Cyclod", "Gold Rush", "Mating Zone"]:
    fails.append(f"congo compilation contains {c.get('contains')}")
apart("games1.dsk", "games10.dsk")
# "and"/"&" in a compilation is where it splits, not a game of its own; commas win over "&"
for f, want in [("spyhunter_and_mario.dsk", ["Spy Hunter", "Mario"]),
                ("master_lamps_&_super_huey.dsk", ["Master Lamps", "Super Huey"]),
                ("dungeon 1 & 2, lemonade, oregon trail, penny arcade, swarms.dsk",
                 ["Dungeon 1 & 2", "Lemonade", "Oregon Trail", "Penny Arcade", "Swarms"]),
                ("gammagoblins_gremlins_jellyfish_alt.dsk", ["Gamma Goblins+", "Gremlins", "Jellyfish"])]:
    got = G.get(disk(f).get("game"), {}).get("contains")
    if got != want:
        fails.append(f"{f}: contains {got}, want {want}")
if G.get(disk("head_on.dsk").get("game"), {}).get("contains"):
    fails.append("head_on.dsk is one game, not a compilation")

# IIgs disks are the IIgs catalog's (iigs_in_appleii.py); the 8-bit games of the same name stay
for f in ["marble madness PRODOS GS (san inc pack).po", "pirates GS PRODOS (san inc pack).po", "LemminGS1.po"]:
    if f.lower() in D:
        fails.append(f"{f}: a IIgs disk in the Apple II catalog")
for f in ["Marble Madness - Side A (Hardcore Computist Crack).DSK", "lemmings PRODOS (san inc pack).po"]:
    if f.lower() not in D:
        fails.append(f"{f}: 8-bit disk missing")
if any("machine" in g for g in G.values()):
    fails.append("a game marked with a machine: the Apple II catalog holds Apple II games only")

# Releases (2026-10-23): every release is a set with a name from its tags
def release(f):
    e = disk(f)
    names = G.get(e.get("game"), {}).get("releases") or []
    return names[e["set"] - 1] if e.get("set") and e["set"] <= len(names) else None


def extra(f, want=True):
    if bool(disk(f).get("extra")) != want:
        fails.append(f"{f}: extra is {disk(f).get('extra')}, want {want}")


# A number glued to the name before PRODOS is the title's: San Inc Ultimas join their games
title("ultima3 PRODOS (san inc crack).po", "Ultima III: Exodus")
title("ultima4 PRODOS (san inc pack).po", "Ultima IV: Quest of the Avatar")
title("ultima5 PRODOS (san inc pack).po", "Ultima V: Warriors of Destiny")
apart("Snooper Troops 1 PRODOS (4am pack).po", "Snooper Troops 2 PRODOS (4am pack).po")
apart("genius 2 PRODOS (san inc pack).po", "genius 3 PRODOS (san inc pack).po")
# 'pool-1' of Pool of Radiance isn't the San Inc 'pool' (and IIgs LemminGS is the IIgs catalog's: above)
apart("pool-1.dsk", "pool (san inc crack).dsk")
title("pool-1.dsk", "Pool of Radiance")
# ][ is II: sequels apart
apart("jawbreaker.dsk", "Jawbreaker ][ (compatiboot).dsk")
apart("Pegasus ][ (Bobby The Kid crack).dsk", "pegasus_1.dsk")
apart("spy_vs_spy.dsk", "spy_vs_spy2.dsk")
together("spy_vs_spy2.dsk", "spy vs spy 2 PRODOS (san inc crack).po")
# Docs disks: never boot; a docs-only set has no boot disk
extra("ultima_v_docs_s1.dsk")
if disk("ultima_v_docs_s1.dsk").get("boot") or disk("ultima_v_docs_s2.dsk").get("boot"):
    fails.append("Ultima V docs set has a boot disk")
extra("sublogic_flight_simulator_1_with_docs.dsk", False)
# 4am work disks go with their crack, as an extra
for crack in ["Wavy Navy (4am crack).dsk", "Pac-Man (Datasoft) (4am crack).dsk"]:
    work = crack.replace(").dsk", ") work disk.dsk")
    same_set([crack, work], crack)
    extra(work)
    label(work, "Work disk (crack notes)")
    if release(crack) != release(work) or "4am crack" not in (release(crack) or ""):
        fails.append(f"{crack}: release {release(crack)!r}")
# Spare copies are extras of their set (ultima_v.dsk is an Underworld disk:
# ProDOS volume UNDERWORLD, checked 2026-10-23)
same_set(["ultima_v_program.dsk", "ultima_v_britannia_old.dsk", "ultima_v.dsk"], "ultima_v_program.dsk")
extra("ultima_v_britannia_old.dsk")
# Sets that used to fall apart
same_set(["WGD1S1.DSK", "WGD1S2.DSK", "WGD2S1.DSK", "WGD2S2.DSK"], "WGD1S1.DSK")
label("WGD2S1.DSK", "Disk 2 Side 1")
same_set(["The Coveted Mirror (4am crack) side A.dsk", "The Coveted Mirror (4am crack) side B (boot).dsk"],
         "The Coveted Mirror (4am crack) side B (boot).dsk")
same_set(["BLADEOFBLACKPOOLE_BOOT_hr.do", "BLADEOFBLACKPOOLE_PLAY.dsk"], "BLADEOFBLACKPOOLE_BOOT_hr.do")
same_set([f"Wizardry V - Heart of the Maelstrom - {x} (san inc crack).dsk" for x in "BCDEFGHI"]
         + ["Wizardry V - Heart of the Maelstrom - A (san inc crack.dsk"],
         "Wizardry V - Heart of the Maelstrom - A (san inc crack.dsk")
same_set(["Prince of Persia (PopMaker) Side A (IIe Keyboard Fix).woz", "Prince of Persia (PopMaker) Side B.woz",
          "Prince of Persia (PopMaker) Side A (Debug Keys).woz"], "Prince of Persia (PopMaker) Side A (IIe Keyboard Fix).woz")
together("prince_of_persia_2_drive_ver1.dsk", "prince_of_persia_boot.dsk")
if release("prince_of_persia_2_drive_ver1.dsk") != "2-drive version":
    fails.append(f"PoP 2-drive release {release('prince_of_persia_2_drive_ver1.dsk')!r}")
# Two cracks of one disk aren't a set
apart_sets = disk("Pitfall 2 (usotsuki filecrack based on 4am crack).dsk").get("set") == \
    disk("Pitfall 2 (usotsuki ProDOS crack based on 4am crack).dsk").get("set")
if apart_sets:
    fails.append("two Pitfall 2 cracks made one set")
title("Pitfall 2 (usotsuki filecrack based on 4am crack).dsk", "Pitfall II")
# A game with 2+ releases names every one
for gid, g in G.items():
    n = max((e.get("set", 0) for e in D.values() if e["game"] == gid), default=0) if g.get("releases") else 0
    if g.get("releases") and n > len(g["releases"]):
        fails.append(f"{gid}: set {n} but {len(g['releases'])} release names")

# The app keeps titles lists within these (LibraryEdits.MAX_TITLES / MAX_TITLE_CHARS)
for gid, g in G.items():
    c = g.get("contains", [])
    if len(c) > 64:
        fails.append(f"{gid}: {len(c)} titles, more than the app's 64")
    for t in c:
        if len(t) > 80:
            fails.append(f"{gid}: title over 80 characters: {t}")

# A game's model is one the app starts disks on (models.py); any other name
# would start it on SYS → MODEL's instead, silently.
import models  # noqa: E402
for gid, g in G.items():
    if "model" in g and g["model"] not in models.LABELS:
        fails.append(f"{gid}: model {g['model']!r} isn't one of {models.LABELS}")
# Games whose model MAME's lists settle (mame_lists.json)
for f, want in [("prince of persia (rebuilt from source code) side a.nib", "IIe Enhanced"),   # 128K IIe
                ("Choplifter 18k file DOS (san inc crack).dsk", "II Plus"),                  # original: II, II Plus
                ("Space Eggs 10k file ProDOS (san inc crack).dsk", "IIe Original"),          # not the enhanced IIe
                ("Karateka (includes intro).dsk", None)]:                                    # runs anywhere
    got = G.get(disk(f).get("game"), {}).get("model")
    if got != want:
        fails.append(f"{f}: model {got!r}, want {want!r}")

# The app's Kotlin copy of the name rules is checked against these
# (MatcherParityTest); its expected answers must be current.
sys.path.insert(0, str(HERE.parent))
import parity_fixture  # noqa: E402
if parity_fixture.text(parity_fixture.build()) != parity_fixture.FIXTURE_TEXT():
    fails.append("matcher_parity.json is out of date: run python3 tools/asimov/parity_fixture.py")

if fails:
    print(f"{len(fails)} problems:")
    for f in fails:
        print("  " + f)
    sys.exit(1)
print("all checks pass")
