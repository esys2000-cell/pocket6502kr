"""Builds the Atari's catalog and the online library's index from the crawl's
cache (crawl.py), as far as it has got (notes 15.19):

    python3 tools/atarimania/build_catalog.py [--out FOLDER]

Writes, in FOLDER (tools/atarimania/build/ unless told):
- atari_catalog.json: the shared DiskCatalog format, as the Apple's
  disk_catalog.json. A game a page with a download; its disks the Atari
  files inside the downloads, keyed by file name in lower case. A game with
  several downloads has a set (release) for each. `model` is the model its
  page says it needs, when it says so plainly (Atarimania has no field for
  it: a reviewer's line now and then, "Requires Atari 130XE.").
- atarimania_index.json: what the online library lists: each game's title,
  year, publisher and downloads, in title order.
A game sold again has a page per release with the same downloads; those
pages are one game in both (merge_reprints).
A download's boot file comes from its files' names (boot_file: side A, a
disk named Program, the best copy), else from boot_review.json, decided by
hand; review.txt lists any download neither settles.
- review.txt: counts, file names two games share (left out: a key must name
  one game), and every requirement line the pages have, for the model rules.
"""
import argparse
import html as htmllib
import json
import re
from collections import Counter, defaultdict
from pathlib import Path

import atarimania as am
from crawl import dumps_of

# The Atari's files the app reads (AtariSlots): disks, programs, tapes, cartridges.
MEDIA = {"atr", "xfd", "dcm", "atx", "xex", "com", "cas", "car", "rom"}

# A page's requirement line, and the model it means (the app's catalog names, AtariModel.catalogName).
# Only the plain cases: a line naming the XL/XE or 64K only rules out the 400/800, which the
# 800XL and the 130XE (the app's first model) both are, so it names none; choosing an 800XL
# for it would only override a player's 130XE.
REQUIREMENTS = [
    (re.compile(r"\b130\s?XE\b|\b128\s?K", re.I), "130XE"),
    (re.compile(r"\b400\s?/\s?800\b|\bOS[\s-]?B\b", re.I), "400/800"),
]
REQUIRES_LINE = re.compile(r"(?:Requires|Needs|Only (?:runs|works) on)[^<>\n]{0,120}", re.I)
LD_JSON = re.compile(r'<script type="application/ld\+json">(.*?)</script>', re.S)


def facts(url, page):
    """A page's facts: title, year, genre, publisher, its requirement lines and downloads."""
    game = next((d for d in (json.loads(m) for m in LD_JSON.findall(page)) if d.get("@type") == "VideoGame"), {})
    text = htmllib.unescape(re.sub(r"<[^>]+>", "\n", re.sub(r"<script.*?</script>", "", page, flags=re.S)))
    requires = list(dict.fromkeys(line.strip() for line in REQUIRES_LINE.findall(text)))
    return {
        "page": am.game_id(url),
        "slug": url.rsplit("-games-", 1)[1].rsplit("-", 1)[0],
        "title": htmllib.unescape(game.get("name", "")).strip(),
        "year": game.get("datePublished"),
        "genre": game.get("genre"),
        "publisher": (game.get("publisher") or {}).get("name"),
        "requires": requires,
        "dumps": dumps_of(page),
    }


def model(requires):
    """The model a page's requirement lines name, the most demanding first; None when they name none."""
    for pattern, label in REQUIREMENTS:
        if any(pattern.search(line) for line in requires):
            return label
    return None


def media_in(dump):
    """The Atari files inside a listed download, in the zip's order; None when it wasn't listed."""
    path = am.zip_path(dump)
    if not path.exists():
        return None
    return [name for name, _ in json.loads(path.read_text())
            if name.rsplit(".", 1)[-1].lower() in MEDIA and not name.startswith("__MACOSX")]


# Atarimania names a game's files "Title _ label.ext": "Tass Times in Tonetown _ side A.atr".
LABEL = re.compile(r" _ (.+)$")
# A label for something besides the game itself: never booted, never "missing".
EXTRA = re.compile(r"\b(source|docs?|documentation|manual|instructions?)\b", re.I)
# Other archives' marks for a side or disk, past the title: "[side B]", "_disk_2", " - Disk 1 - Cardiac Arrest!".
SIDE = re.compile(r"(?<![a-z])(side|disk|disc|part|tape|load)[\s_#]*([a-h]|\d{1,2})(?:-(\d))?(?![a-z0-9])", re.I)
# A disk named for its job, the one a game starts from: the app's ArchiveNames.bootLabels, in its order.
ROLES = ["boot", "main program", "program", "master", "player"]
ROLE = re.compile(rf"(?<![a-z])({'|'.join(ROLES)})(?:\s*disk)?(?![a-z])", re.I)

# What else tells copies of one game apart, each a mark in the name.
TV = re.compile(r"(?<![a-z])(pal|ntsc)(?![a-z])", re.I)
MEMORY = re.compile(r"(?<![a-z0-9])(\d{2,3})\s?k(?![a-z])|(?<![a-z0-9])(130\s?xe|800\s?xl)(?![a-z0-9])", re.I)
VERSION = re.compile(r"(?<![a-z])(?:v|ver|version|rev|release|rel\.?)[\s_.]*(\d+(?:[._]\d+)*[a-z]?)(?![0-9])"
                     r"|(?<![0-9])(\d)_(\d)(?![0-9])|\[((?:19|20)\d\d)\]", re.I)
DRIVE = re.compile(r"(?<![a-z])drive\s*(\d)", re.I)
NUMBERED = re.compile(r" _ (\d{1,2})$")
# The Atari's formats, the one that starts soonest first; an .atx (copy protection kept) after a plain disk.
FORMATS = ["car", "rom", "xex", "com", "atr", "xfd", "dcm", "atx", "cas"]


def stem_of(name):
    return name.rsplit("/", 1)[-1].rsplit(".", 1)[0]


def label_of(name):
    """The label in a file's name ("side A", "main program"), or None: the game's own file."""
    stem = stem_of(name)
    m = LABEL.search(stem)
    if m:
        return m.group(1).strip()
    if m := SIDE.search(stem):
        return f"{m.group(1).lower()} {m.group(2).upper() if m.group(2).isalpha() else m.group(2)}"
    m = ROLE.search(stem)
    return m.group(1).lower() if m else None


def _number(text):
    return ord(text.lower()) - 96 if text.isalpha() else int(text)


def copy_of(name):
    """
    What a file's name says, past the game's title: (title, order). Files
    with one title are one game, as sides or copies; order sorts the one to
    start first: never a later side, not an NTSC one (the app's first models
    are PAL), the most memory, the newest version, the soonest format.
    """
    stem = stem_of(name)
    side, drive = (0, 0), 0
    if m := DRIVE.search(stem):
        drive = int(m.group(1))
    if m := NUMBERED.search(stem):
        side, stem = (int(m.group(1)), 0), stem[:m.start()]
    if m := SIDE.search(stem):
        # What follows a side's mark is about the side ("side B _ Data").
        side, stem = (_number(m.group(2)), int(m.group(3) or 0)), stem[:m.end()]
    tv = TV.search(stem)
    # No size named: the whole game, for the 800XL's 64K.
    memory = max((int(k) if k else 128 if "130" in model else 64 for k, model in MEMORY.findall(stem)), default=64)
    version = (0,)
    if m := VERSION.search(stem):
        number = m.group(1) or (f"{m.group(2)}.{m.group(3)}" if m.group(2) else m.group(4))
        version = tuple(int(x) if x.isdigit() else x for x in re.findall(r"\d+|[a-z]", number.lower()))
    title = stem.lower().replace("_", " ")
    for pattern in (SIDE, DRIVE, TV, MEMORY, VERSION, ROLE):
        title = pattern.sub(" ", title)
    title = re.sub(r"\bapx\b", " ", title)
    title = " ".join(re.findall(r"[a-z0-9']+", title))
    later_side = side[0] > 1 or side[1] > 1
    ntsc = bool(tv) and tv.group(1).lower() == "ntsc"
    fmt = name.rsplit(".", 1)[-1].lower()
    return title, (later_side, ntsc, -memory, tuple(-x if isinstance(x, int) else 0 for x in version),
                   FORMATS.index(fmt) if fmt in FORMATS else len(FORMATS), side, drive)


def boot_file(files):
    """
    The file a download's game starts from, or None when its files are
    several programs (a compilation: BOOT asks which). The one file named
    for starting (Program, Boot), else, when all are one game, its first
    side in its best copy ([copy_of]).
    """
    playable = [f for f in files if not EXTRA.search(label_of(f) or "")] or files
    if len(playable) == 1:
        return playable[0]
    for role in ROLES:
        named = [f for f in playable if (m := ROLE.search(stem_of(f))) and m.group(1).lower() == role
                 and not SIDE.search(stem_of(f))]
        if len(named) == 1:
            return named[0]
    copies = {f: copy_of(f) for f in playable}
    if len({title for title, _ in copies.values()}) == 1:
        return min(playable, key=lambda f: copies[f][1])
    return None


def release_name(dump):
    return dump[:-4].replace("_", " ")


def first_release(page):
    """The order a game's releases came in: by year (none known: last), then by page."""
    return page["year"] is None, page["year"] or "", int(page["page"])


def merge_reprints(pages):
    """
    One game sold again has a page per release with the same title and the
    same downloads (Ultima IV by Origin, then by US Gold): those pages as one
    game, so it's one row in the library and its files name one game. The
    first release's page and year, every publisher in order, every
    requirement line. Pages stay in the order given, each game where its
    first page was. Pages without a download are no game's release: kept apart.
    """
    groups = {}
    for page in pages:
        release_of = (page["title"], tuple(page["dumps"])) if page["dumps"] else page["page"]
        groups.setdefault(release_of, []).append(page)
    merged = []
    for releases in groups.values():
        releases = sorted(releases, key=first_release)
        publishers = list(dict.fromkeys(p["publisher"] for p in releases if p["publisher"]))
        merged.append({**releases[0],
                       "publisher": " / ".join(publishers) or None,
                       "requires": list(dict.fromkeys(line for p in releases for line in p["requires"]))})
    return merged


REVIEW = Path(__file__).parent / "boot_review.json"


def reviewed_boots():
    """The boot files decided by hand (boot_review.json): a download's name → its file, or None for several programs."""
    return {dump: d["boot"] for dump, d in json.loads(REVIEW.read_text())["downloads"].items()}


def boot_of(dump, files, reviewed):
    """A download's boot file: decided by hand, else by the names' rules (boot_file)."""
    if dump not in reviewed:
        return boot_file(files)
    boot = reviewed[dump]
    if boot is not None and boot not in files:
        raise SystemExit(f"{REVIEW.name}: {dump} has no file {boot!r} now; review it again")
    return boot


def build(out: Path):
    reviewed = reviewed_boots()
    unreviewed = set()
    urls = [u for u in json.loads(am.URLS.read_text()) if am.page_path(u).exists()]
    pages = [facts(url, am.read_page(url)) for url in urls]
    games, index, owners = {}, [], defaultdict(set)
    disks = {}
    requirement_lines = Counter(line for page in pages for line in page["requires"])
    releases = merge_reprints(pages)
    no_download = 0
    for f in releases:
        sets = [(dump, media_in(dump)) for dump in f["dumps"]]
        sets = [(dump, files) for dump, files in sets if files]
        if not sets or not f["title"]:
            no_download += 1
            continue
        game_id = f"{f['slug']}-atari-{f['page']}"
        entry = {"title": f["title"]}
        if len(sets) > 1:
            entry["releases"] = [release_name(dump) for dump, _ in sets]
        if (m := model(f["requires"])) is not None:
            entry["model"] = m
        games[game_id] = entry
        for number, (dump, files) in enumerate(sets, start=1):
            boot = boot_of(dump, files, reviewed)
            if boot is None and dump not in reviewed:
                unreviewed.add(dump)
            for name in files:
                key = name.rsplit("/", 1)[-1].lower()
                owners[key].add(game_id)
                disk = {"game": game_id}
                if len(sets) > 1:
                    disk["set"] = number
                label = label_of(name)
                if label:
                    disk["label"] = label[0].upper() + label[1:]
                if name == boot:
                    disk["boot"] = True
                elif label and EXTRA.search(label):
                    disk["extra"] = True
                disks.setdefault(key, disk)
        index.append({"game": game_id, "title": f["title"], "year": f["year"], "publisher": f["publisher"],
                      "downloads": [dump for dump, _ in sets]})

    # A file name two games share can't say which game it is: left out of both.
    shared = sorted(k for k, g in owners.items() if len(g) > 1)
    for key in shared:
        disks.pop(key, None)

    out.mkdir(parents=True, exist_ok=True)
    catalog = {"version": 1, "source": "atarimania.com, Atari 8-bit games", "games": games, "disks": disks}
    (out / "atari_catalog.json").write_text(json.dumps(catalog, indent=0, ensure_ascii=False, sort_keys=True))
    index.sort(key=lambda g: g["title"].lower())
    (out / "atarimania_index.json").write_text(json.dumps({"version": 1, "games": index}, indent=0, ensure_ascii=False))

    lines = [
        f"pages read: {len(urls)}; games with a download: {len(games)}; without: {no_download}"
        f"; pages merged as releases of one game: {len(pages) - len(releases)}",
        f"files named: {len(disks)}; names two games share, left out: {len(shared)}",
        f"games with a model from their page: {sum('model' in g for g in games.values())}"
        f" {dict(Counter(g['model'] for g in games.values() if 'model' in g))}",
        f"downloads of several files whose boot no rule settles, not in {REVIEW.name}: {len(unreviewed)}",
        *[f"  {dump}" for dump in sorted(unreviewed)],
        "", "Shared names:", *[f"  {k}: {sorted(owners[k])}" for k in shared],
        "", "Requirement lines (count):", *[f"  {n:5} {line}" for line, n in requirement_lines.most_common()],
    ]
    (out / "review.txt").write_text("\n".join(lines) + "\n")
    print("\n".join(lines[:3]))
    print(f"-> {out}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--out", type=Path, default=Path(__file__).parent / "build")
    build(parser.parse_args().out)
