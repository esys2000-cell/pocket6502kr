"""Builds the Amiga's catalog and the online library's index from the crawl's
cache (crawl.py), as far as it has got (notes AMIGA_ONLINE_DESIGN.md):

    python3 tools/amiga/build_catalog.py [--out FOLDER]

Writes, in FOLDER (tools/amiga/build/ unless told):
- amiga_online_index.json: what the online library lists, one game a title:
  its floppy downloads (Amiga 500 Archive's zips, each a release with its
  credits) and its WHDLoad downloads (WHDownload's .lha files, each a
  version), in title order.
- amiga_catalog.json: the shared DiskCatalog format. A WHDLoad game is a
  game, its versions sets, keyed by the .lha's file name; a floppy game is
  another (A500, not A1200), its releases sets, its disks keyed by the
  ADFs' names.
- review.txt: counts, the floppy games no WHDLoad game matched with the
  closest names, for match_review.json, and what was left out.

A title is matched across the sites by its key (key()); match_review.json,
decided by hand, joins what the keys don't ({"A500A title": "WHDownload
title"}) or keeps apart what they wrongly join ({"A500A title": null}).
"""
import argparse
import difflib
import html as htmllib
import json
import re
import unicodedata
from collections import defaultdict
from pathlib import Path

import sites

HERE = Path(__file__).resolve().parent
MATCH_REVIEW = HERE / "match_review.json"

# WHDownload's rows: its .lha, its name, then HOL, SPS, WHDLoad version, size and date.
ROW = re.compile(
    r'<tr>\s*<td><a href="(games/[^"]+)">(.*?)</a></td>' + r'\s*<td[^>]*>(.*?)</td>' * 5, re.S)
TAG = re.compile(r"\s*\(([^()]*)\)\s*$")
# Versions for a CD drive, which the app hasn't got.
CD_TAGS = {"CD32", "CDTV", "CD"}
LANGUAGES = {"De", "Fr", "It", "Es", "Pl", "Cz", "Dk", "Fi", "Se", "Gr"}
SIZE = re.compile(r"([\d.]+)\s*(B|KB|MB|GB)")
UNITS = {"B": 1, "KB": 1024, "MB": 1024 ** 2, "GB": 1024 ** 3}
# A subtitle naming an add-on to a game, not the game.
ADD_ON = re.compile(r"\b(mission|data|scenario|expansion|level)\s*disks?\b|\bexpansion\b|\badd-?on\b", re.I)
# An A500A disk's name after its game's: " A", " B airbase", " savedisk", or nothing (one disk).
DISK_LETTER = re.compile(r"^ ([A-Z])(?: (.+))?$")


# Letters NFKD doesn't take apart, as the sites spell them without ("Skærmtrolden" / "Skaermtrolden").
SPELLED_OUT = str.maketrans({"æ": "ae", "ø": "o", "å": "a", "ß": "ss", "œ": "oe"})
# An article moved to the end, as WHDownload sorts titles ("Aventures de Moktar, Les").
TRAILING_ARTICLE = re.compile(r",\s*(the|les|la|le|l'|die|der|das|el|il|lo)$")
# A sequel's number as Roman numerals, as WHDownload writes it ("Crazy Cars II"); A500A writes digits.
ROMAN = {"ii": "2", "iii": "3", "iv": "4", "vi": "6", "vii": "7", "viii": "8", "ix": "9"}


def key(title):
    """
    A title as both sites' names meet: no tags; no article moved to the end
    ("..., Les"); no "the" anywhere (A500A leaves it out: "Beyond Ice
    Palace"); æ, ø, å and ß spelled out; a sequel's Roman number as digits;
    no "1" at the end (A500A numbers a series' first: "Barbarian 1"); then
    letters and digits only.
    """
    text = unicodedata.normalize("NFKD", title.lower().translate(SPELLED_OUT))
    while TAG.search(text):
        text = TAG.sub("", text)
    text = TRAILING_ARTICLE.sub("", text.strip())
    words = [ROMAN.get(w, w) for w in re.findall(r"[a-z0-9]+", text) if w != "the"]
    if len(words) > 1 and words[-1] == "1":
        words.pop()
    return "".join(words)


def split_tags(name):
    """ "A-Train (512 KB) (De)" → ("A-Train", ["512 KB", "De"])."""
    tags = []
    while (match := TAG.search(name)):
        tags.insert(0, match.group(1).strip())
        name = name[:match.start()]
    return name.strip(), tags


def size_bytes(text):
    match = SIZE.search(text)
    return round(float(match.group(1)) * UNITS[match.group(2)]) if match else None


def whdownload_rows(page):
    """Every WHDLoad version: title, tags, file (games/A/x.lha), size; CD versions and non-.lha files left out (returned apart)."""
    kept, left_out = [], []
    for href, name, _hol, _sps, _whd, size, _date in ROW.findall(page):
        title, tags = split_tags(htmllib.unescape(re.sub(r"<[^>]+>", "", name)))
        row = {"title": title, "tags": tags, "file": href, "size": size_bytes(size)}
        # A CD version, or a file the app can't open (two are .lzx), is left out.
        (left_out if CD_TAGS & set(tags) or not href.lower().endswith(".lha") else kept).append(row)
    return kept, left_out


def version_order(row):
    """The game's own version first: no language, then fewest tags, then by name."""
    return (bool(LANGUAGES & set(row["tags"])), len(row["tags"]), row["tags"])


def a500a_game(zip_name):
    """ "A-Train (Maxis + Artdink + Ocean).zip" → ("A-Train", "Maxis + Artdink + Ocean")."""
    stem = zip_name.removesuffix(".zip")
    match = TAG.search(stem)
    return (stem[:match.start()].strip(), match.group(1).strip()) if match else (stem, None)


def disk_label(zip_name, disk):
    """An ADF's label after its game's name: "Disk A", "Disk B airbase", "Save disk"; None for a game's only disk."""
    rest = disk.removesuffix(".adf").removesuffix(".ADF")[len(zip_name.removesuffix(".zip")):]
    if not rest:
        return None
    match = DISK_LETTER.match(rest)
    if match:
        return " ".join(filter(None, ["Disk", match.group(1), match.group(2)]))
    word = rest.strip()
    return "Save disk" if word.lower() == "savedisk" else word


def build(whd_page, a500a_names, disks_of, review):
    """The index, the catalog and review lines from the cached reads."""
    versions, left_out = whdownload_rows(whd_page)
    whd = defaultdict(list)
    whd_title = {}
    for row in versions:
        k = key(row["title"])
        whd[k].append(row)
        whd_title.setdefault(k, row["title"])

    floppies = {}
    unread = []
    for zip_name in a500a_names:
        disks = disks_of(zip_name)
        if disks is None:
            unread.append(zip_name)
            continue
        title, credits = a500a_game(zip_name)
        floppies[zip_name] = {"title": title, "credits": credits, "disks": [d for d, _ in disks if d.lower().endswith(".adf")]}

    # A WHDLoad game also answers to its title before a subtitle, which A500A leaves out
    # ("Lemmings 2" for "Lemmings 2: The Tribes"), when no other game has that short key;
    # not an add-on, which isn't the game ("Syndicate: American Revolt Mission Disk").
    short = defaultdict(set)
    for k, title in whd_title.items():
        if ":" in title and not ADD_ON.search(title.split(":", 1)[1]):
            short[key(title.split(":", 1)[0])].add(k)
    by_short = {s: ks.pop() for s, ks in short.items() if len(ks) == 1 and s not in whd}

    # Each floppy game's WHDLoad game: by key, by short key, else as match_review.json decides.
    joined = {}
    for zip_name, floppy in floppies.items():
        decided = review.get(floppy["title"], "")
        if decided is None:
            continue
        k = key(decided) if decided else key(floppy["title"])
        k = k if k in whd else by_short.get(k)
        if k:
            joined[zip_name] = k

    games = []
    for k, rows in whd.items():
        rows.sort(key=version_order)
        games.append({"key": k, "title": whd_title[k], "floppy": [], "whdload": rows})
    by_key = {g["key"]: g for g in games}
    # A floppy game alone: one game a key, its releases together ("Barbarian 1" twice, by two crackers).
    for zip_name, floppy in floppies.items():
        k = joined.get(zip_name) or "a500a:" + key(floppy["title"])
        if k not in by_key:
            by_key[k] = {"key": k, "title": floppy["title"], "floppy": [], "whdload": []}
            games.append(by_key[k])
        by_key[k]["floppy"].append(zip_name)
    games.sort(key=lambda g: (g["title"].lower(), g["key"]))

    index = {"games": [
        {
            "title": g["title"],
            "floppy": [{"zip": z, **({"credits": floppies[z]["credits"]} if floppies[z]["credits"] else {})}
                       for z in g["floppy"]],
            "whdload": [{"file": r["file"], **({"version": " · ".join(r["tags"])} if r["tags"] else {}),
                         **({"size": r["size"]} if r["size"] else {})} for r in g["whdload"]],
        } for g in games
    ]}
    catalog = catalog_of(games, floppies)
    lines = review_lines(versions, left_out, floppies, joined, whd_title, unread, review)
    return index, catalog, lines


def game_id(kind, title, taken):
    """
    A catalog id from a title and its kind ("whd", "adf"): "a-train-amiga-whd",
    the machine in it as other families' are, so no two catalogs share one;
    a number after one already taken.
    """
    base = (re.sub(r"[^a-z0-9]+", "-", unicodedata.normalize("NFKD", title).lower()).strip("-") or "game") + "-amiga-" + kind
    gid, n = base, 2
    while gid in taken:
        gid, n = f"{base}-{n}", n + 1
    taken.add(gid)
    return gid


def catalog_of(games, floppies):
    """The shared DiskCatalog: WHDLoad games (versions as sets) and floppy games (their disks), apart."""
    cat_games, cat_disks, taken = {}, {}, set()
    for g in games:
        if g["whdload"]:
            gid = game_id("whd", g["title"], taken)
            labels = [" · ".join(r["tags"]) or "WHDLoad" for r in g["whdload"]]
            entry = {"title": g["title"]}
            if len(labels) > 1:
                entry["releases"] = labels
            if all("AGA" in r["tags"] for r in g["whdload"]):
                entry["model"] = "A1200"
            cat_games[gid] = entry
            for n, row in enumerate(g["whdload"], start=1):
                disk = {"game": gid, "boot": True}
                if len(labels) > 1:
                    disk["set"] = n
                cat_disks[row["file"].rsplit("/", 1)[-1].lower()] = disk
        if g["floppy"]:
            gid = game_id("adf", g["title"], taken)
            entry = {"title": g["title"]}
            several = len(g["floppy"]) > 1
            if several:
                entry["releases"] = [floppies[z]["credits"] or z.removesuffix(".zip") for z in g["floppy"]]
            cat_games[gid] = entry
            for set_number, zip_name in enumerate(g["floppy"], start=1):
                for n, name in enumerate(floppies[zip_name]["disks"]):
                    disk = {"game": gid}
                    label = disk_label(zip_name, name)
                    if label:
                        disk["label"] = label
                    if n == 0:
                        disk["boot"] = True
                    if several:
                        disk["set"] = set_number
                    cat_disks[name.lower()] = disk
    return {"version": 1, "source": "WHDownload, Amiga 500 Archive", "games": cat_games, "disks": cat_disks}


def review_lines(versions, left_out, floppies, joined, whd_title, unread, review):
    lines = [
        f"WHDLoad versions: {len(versions)} ({len(whd_title)} games); left out (CD, not .lha): {len(left_out)}",
        f"floppy games: {len(floppies)}; joined to a WHDLoad game: {len(joined)}; not yet read: {len(unread)}",
        "",
    ]
    lines += [f"  not read (left out: no download at its address): {name}" for name in unread]
    lines += ["", "Floppy games no WHDLoad game matched, not yet decided, with the closest WHDLoad titles (decide in match_review.json):"]
    keys = list(whd_title)
    for zip_name, floppy in floppies.items():
        if zip_name in joined or floppy["title"] in review:
            continue  # joined, or decided by hand
        close = difflib.get_close_matches(key(floppy["title"]), keys, n=3, cutoff=0.8)
        if close:
            lines.append(f"  {floppy['title']!r}: " + ", ".join(repr(whd_title[c]) for c in close))
    return lines


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--out", type=Path, default=HERE / "build")
    out = parser.parse_args().out
    review = json.loads(MATCH_REVIEW.read_text()) if MATCH_REVIEW.exists() else {}

    def disks_of(zip_name):
        path = sites.disks_path(zip_name)
        return json.loads(path.read_text()) if path.exists() else None

    index, catalog, lines = build(sites.read_whdownload(), json.loads(sites.A500A_NAMES.read_text()), disks_of, review)
    out.mkdir(parents=True, exist_ok=True)
    (out / "amiga_online_index.json").write_text(json.dumps(index, ensure_ascii=False, separators=(",", ":")))
    (out / "amiga_catalog.json").write_text(json.dumps(catalog, ensure_ascii=False, indent=0, sort_keys=True))
    (out / "review.txt").write_text("\n".join(lines) + "\n")
    print("\n".join(lines[:2]))
    print(f"wrote {out}")


if __name__ == "__main__":
    main()
