"""Builds the Apple IIgs game catalog the app ships, from the Asimov crawl.

    python3 tools/asimov/appleiigs/build_catalog.py

Reads   asimov_games.json, asimov_educational.json   raw crawls of images/gs (../crawl.py)
        asimov_zips.json      what's inside each of their zips (../zips.py)
        ../appleii/asimov_*.json   the IIgs disks filed with the Apple II games
                              (../iigs_in_appleii.py)
        overrides.json        what a person checked: titles, boot disks
        rom_tests.json        each release booted on ROM 01 and ROM 03 (rom_test.py)
Writes  android/app/src/main/assets/iigs_catalog.json
                              shipped beside disk_catalog.json (the Apple II
                              games), same format; every game is "machine": "IIgs"
        review.txt            every game and its disks, to check by eye

A release is one copy of a game: a zip, a TOSEC variant, or loose disks of
one title in a folder. Releases with the same title are one game, each a
set with its own boot disk, named from its tags ("Spy Network version",
"TOSEC · crack") or "Release N". Disks are keyed by file name, so a disk
unzipped by hand or by the app is found the same; a zip holding one disk
is also listed under its own name, since the app can run it unzipped.

A disk whose release needs one ROM carries "rom": "01" (or "03"), from
rom_tests.json and overrides "rom": the app's ROM AUTO picks it. A disk
whose release is damaged where it comes from carries "broken": the line
its game page shows (overrides "broken").
"""
import json
import re
import sys
import urllib.parse
from collections import Counter, defaultdict
from pathlib import Path

HERE = Path(__file__).parent
sys.path.insert(0, str(HERE.parent))  # the name rules both machines' catalogs share

from game_ids import ROMAN_NUM, slug, same_key  # noqa: E402
from iigs_in_appleii import is_iigs  # noqa: E402
from matcher import title as matcher_title, same_game  # noqa: E402
from names import display_title, disk_label, split_camel  # noqa: E402

CATALOG = HERE.parents[2] / "android" / "app" / "src" / "main" / "assets" / "iigs_catalog.json"
APPLE_II = HERE.parent / "appleii"
AREAS = ("games", "educational")
DISK_EXTS = (".2mg", ".2img", ".po", ".hdv", ".dsk", ".do", ".woz", ".nib")
TOSEC = "TOSEC-Apple II GS Software Image Collection.zip"
SOURCE_RANK = {"zip": 0, "tosec": 1, "loose": 2, "appleii": 3}   # whose title wins

# Loose IIgs cracks: 'mindscape_dejavu_d1_cracked.po', '4thandinches_accolade_cracked.po'.
PUBLISHERS = {"accolade", "activision", "britannica", "broderbund", "californiadreams", "electronicarts",
              "epyx", "kyodai", "melbournehouse", "mindscape", "nationalgeographic", "pbi", "sierra",
              "taito", "thesoftwaretoolworks", "tst", "ssii"}
CRACK_WORDS = {"cracked": "crack", "crack": "crack", "modified": "modified", "patched": "patched",
               "patch": "patched", "alternate": "alternate", "alt": "alternate", "donotuse": "do not use",
               "demo": "demo"}
TOSEC_FLAGS = {"a": "alternate", "b": "bad dump", "cr": "crack", "t": "trained", "f": "fixed",
               "h": "hacked", "o": "overdump", "p": "pirate", "m": "modified"}


def is_disk(name):
    return name.lower().endswith(DISK_EXTS) and not is_junk(name)


def is_junk(path):
    """macOS's AppleDouble files: '__MACOSX/...', '._Alien Mind Dk1.2mg'."""
    return path.startswith("__MACOSX/") or path.rsplit("/", 1)[-1].startswith("._")


def base(path):
    return path.rsplit("/", 1)[-1]


def stem(name):
    return re.sub(r"\.[A-Za-z0-9]{1,4}$", "", name)


BRACKET = re.compile(r"\s*\(([^()]*)\)\s*")


class Release:
    """One copy of a game: its disks (file names as Asimov has them), where
    it came from, the title it suggests, and the tag that names it."""

    def __init__(self, title, source, where, disks, tag=None, zip_name=None):
        self.title, self.source, self.where = title, source, where
        self.disks, self.tag, self.zip_name = disks, tag, zip_name
        self.labels = {}          # disk -> label, where the name rules don't see it
        self.no_boot = set()      # disks that can't boot (TOSEC's [No Boot])
        self.squashed = False     # its title is a crack name's run-together words ('dejavuii')
        self.hand_titled = False  # its title is from overrides "titles"
        self.key = None           # the game it joins, when not its own title's (a demo, a subtitle)

    def names(self):
        """Every name the release can be found by, in lower case."""
        return [d.lower() for d in self.disks] + ([self.zip_name.lower()] if self.zip_name else [])


# ---- zips ----

def zip_release(path, inner):
    """A zip's disks as one release, titled from the folder inside it (else
    the zip's name); a bracket in the zip's name is the release's tag."""
    disks = [n for n in inner if is_disk(n)]
    if not disks:
        return None
    zstem = re.sub(r"(?i)\.(2mg|hdv|po)$", "", stem(base(path)))     # 'GSInvaders.2mg.zip'
    folders = {n.split("/", 1)[0] for n in disks}
    # 'ActionGames.zip' holds 'Action Games.hdv'
    named = folders.pop() if len(folders) == 1 and all("/" in n for n in disks) \
        else split_camel(zstem).replace("_", " ")
    tags = [t for t in BRACKET.findall(zstem.replace("_", " ")) + BRACKET.findall(named)
            if t.strip().lower() != "apple iigs"]
    title = re.sub(r"\s+", " ", BRACKET.sub(" ", named)).strip()
    one = len(disks) == 1
    return Release(title, "zip", path, [base(n) for n in disks], tags[0].strip() if tags else None,
                   zip_name=base(path) if one else None)


# ---- TOSEC: 'Alien Mind (1988)(PBI)[b](Disk 1 of 3)[No Boot].2mg' ----

TOSEC_NAME = re.compile(r"^(?P<title>[^()\[\]]+?)\s*(?:\((?P<demo>demo[^()]*)\)\s*)?"
                        r"\((?P<year>[^()]*)\)\((?P<pub>[^()]*)\)(?P<rest>.*)$")
TOSEC_DISK = re.compile(r"\((?:Disk|Side) [^()]*\)")
UNKNOWN = "ZZZ-UNK-"            # TOSEC's not-yet-identified files
ARTICLE_LAST = re.compile(r"^(?P<title>.+), (?P<article>The|A|An|Le|La|Les)$")


def tosec_title(t):
    """TOSEC puts the article last: 'Bard's Tale II - The Destiny Knight, The'."""
    m = ARTICLE_LAST.match(t.strip())
    return f"{m.group('article')} {m.group('title')}" if m else t.strip()


def tosec_flag(flag):
    m = re.fullmatch(r"([a-z]+)(\d*)", flag)
    if m and m.group(1) in TOSEC_FLAGS:
        return TOSEC_FLAGS[m.group(1)] + (f" {m.group(2)}" if m.group(2) else "")
    return flag.lower()


def tosec_releases(path, inner):
    """The TOSEC collection: a release per title and variant ([a], [cr]...);
    [No Boot] and [Save...] belong to one disk, not to the variant."""
    groups = {}
    unknown = []
    labels = {}                  # disk -> TOSEC's media label ('Program')
    for n in inner:
        if not is_disk(n):
            continue
        if base(n).startswith(UNKNOWN):
            unknown.append(base(n))
            continue
        m = TOSEC_NAME.match(stem(base(n)))
        if not m:
            unknown.append(base(n))
            continue
        # '[a](Disk 1 of 3)(Program)[No Boot]': flags name the variant, but
        # the note after the disk marker and [No Boot]/[Save] are the disk's.
        rest = m.group("rest")
        marker = TOSEC_DISK.search(rest)
        before, after = (rest[:marker.start()], rest[marker.end():]) if marker else (rest, "")
        variant = [f for f in re.findall(r"\[([^\]]+)\]", before + after) if not re.search(r"(?i)boot|save", f)]
        notes = BRACKET.findall(re.sub(r"\[[^\]]*\]", " ", before)) + ([m.group("demo")] if m.group("demo") else [])
        label = next(iter(BRACKET.findall(re.sub(r"\[[^\]]*\]", " ", after))), None)
        if label:
            labels[base(n)] = label.title()
        groups.setdefault((tosec_title(m.group("title")), m.group("pub"), tuple(variant + notes)), []).append(base(n))
    out = []
    for (title, pub, variant), disks in groups.items():
        words = [tosec_flag(f) for f in variant if f]
        r = Release(title, "tosec", path, disks, " · ".join(["TOSEC"] + words))
        for d in disks:
            flags = " ".join(re.findall(r"\[([^\]]+)\]", d))
            if re.search(r"(?i)no boot", flags):
                r.no_boot.add(d)
            if re.search(r"(?i)\bsave", flags):
                r.labels[d] = "Save"
            elif d in labels:
                r.labels[d] = labels[d]
        out.append(r)
    # Not identified by TOSEC: named as loose disks are, 'ZZZ-UNK-' aside.
    for r in loose_releases(path, unknown, "tosec", lambda d: d[len(UNKNOWN):] if d.startswith(UNKNOWN) else d):
        r.tag = "TOSEC · unidentified"
        out.append(r)
    return out


# ---- loose disks ----

def crack_name(name):
    """'mindscape_dejavu_d1_cracked.po' -> ('dejavu', 'crack', 1): the title's
    words, the release's tag and the disk number; None if it isn't named so."""
    s = stem(name)
    if "_" not in s or s != s.lower():
        return None
    words, tags, number = [], [], None
    for w in s.split("_"):
        if w in PUBLISHERS:
            continue
        if w in CRACK_WORDS:
            tags.append(CRACK_WORDS[w])
        elif re.fullmatch(r"d\d", w):
            number = int(w[1:])
        elif re.fullmatch(r"v\d", w):
            tags.append(w)
        else:
            words.append(w)
    return " ".join(words), " ".join(tags) or None, number


def loose_releases(folder, files, source, name_of=lambda d: d):
    """Loose disks in one folder: a release per title (the shared matcher's
    groups; crack names by their own rule). Tags come from the names;
    name_of gives the name to read them from (the file's, by default)."""
    groups = defaultdict(list)       # key -> files
    tags, numbers = {}, {}
    for f in files:
        c = crack_name(name_of(f))
        if c:
            words, tag, number = c
            key = ("crack", words, tag)
            tags[key] = tag
            if number:
                numbers[f] = number
        else:
            t = matcher_title(name_of(f))
            key = next((k for k in groups if k[0] == "name" and same_game(list(k[1]), t)), ("name", tuple(t), None))
            shared = BRACKET.findall(stem(name_of(f)))
            tags[key] = shared if key not in tags else [x for x in tags[key] if x in shared]
        groups[key].append(f)
    out = []
    for key, disks in groups.items():
        tag = tags[key]
        if isinstance(tag, list):
            tag = " · ".join(tag) or None
        if key[0] == "crack":
            name = key[1]                       # run together: join_squashed spells it
        else:
            name = display_title(name_of(min(disks, key=len)))
        r = Release(name, source, folder, sorted(disks), tag)
        r.squashed = key[0] == "crack"
        for d in disks:
            if d in numbers:
                r.labels[d] = f"Disk {numbers[d]}"
        out.append(r)
    return out


# ---- the crawls ----

def releases_from_crawls():
    zips = json.loads((HERE / "asimov_zips.json").read_text())
    out, empty = [], []
    for area in AREAS:
        for folder, files in json.loads((HERE / f"asimov_{area}.json").read_text()).items():
            path = urllib.parse.unquote(folder)
            for f in files:
                if not f.lower().endswith(".zip"):
                    continue
                inner = zips.get(path + f, [])
                if f == TOSEC:
                    out += tosec_releases(path + f, inner)
                    continue
                r = zip_release(path + f, inner)
                if r:
                    out.append(r)
                else:
                    empty.append(f"{path + f}: {', '.join(base(n) for n in inner if not is_junk(n))[:120] or 'unreadable'}")
            loose = [f for f in files if is_disk(f)]
            if loose:
                out += loose_releases(path, loose, "loose")
    for area in AREAS:
        for folder, files in json.loads((APPLE_II / f"asimov_{area}.json").read_text()).items():
            gs = [f for f in files if is_disk(f) and is_iigs(folder, f)]
            if gs:
                out += loose_releases(urllib.parse.unquote(folder), gs, "appleii")
    return out, empty


# ---- games ----

# A release boots from its disk with the first of these labels, else from an
# unlabelled one (a game's only real disk, beside 'Character', 'Save'...).
BOOT_ORDER = ["Disk 1", "Disk A", "Side A", "Boot", "System", "Program", None]
EXTRA = re.compile(r"(?i)source[\s_]+code|\bdocs?\b|\bmanual\b")


def label_of(release, disk, base_words):
    """The disk's label: from the release (TOSEC's own), the shared rules
    ('Disk 1', 'Character'), or IIgs names ('Dk1', 'System', 'Saves')."""
    if disk in release.labels:
        return release.labels[disk]
    plain = re.sub(r"\[[^\]]*\]", " ", stem(disk))        # TOSEC flags: '[No Boot]' isn't a label
    label = disk_label(plain + ".2mg", base_words)
    if label:
        return label
    m = re.search(r"(?i)(?:\bdk|\bdisc|\bdisk|[\s_-]d)\s*(\d{1,2})\b", plain)
    if m:
        return f"Disk {int(m.group(1))}"
    m = re.search(r"(?i)\b(system|program|boot|saves?|save games|user|outdoor)\b", plain)
    return {"saves": "Save", "save games": "Save"}.get(m.group(1).lower(), m.group(1).title()) if m else None


def boot_of(release, playable, labels, overrides):
    """The disk the release starts from, and how sure: by hand (overrides
    "boot", keyed by any of its disks), the only disk that can boot, the one
    with the best label, else the best guess by label and then name."""
    hand = next((overrides["boot"][d.lower()] for d in release.disks if d.lower() in overrides["boot"]), None)
    if hand:
        return next(d for d in release.disks if d.lower() == hand.lower()), "hand"
    can = [d for d in playable if d not in release.no_boot]
    if not can:
        return None, "none"
    if len(can) == 1:
        return can[0], "single"

    def rank(d):
        return BOOT_ORDER.index(labels[d]) if labels[d] in BOOT_ORDER else len(BOOT_ORDER)
    best = min(rank(d) for d in can)
    first = sorted((d for d in can if rank(d) == best), key=lambda d: (len(d), d.lower()))
    return first[0], "label" if len(first) == 1 and labels[first[0]] else "guess"


ARABIC_NUM = {v: k for k, v in ROMAN_NUM.items()}


def squashed_forms(title):
    """A title's words run together, as crack names have them: 'The Last
    Ninja' -> {'thelastninja', 'lastninja'}; Roman and Arabic numbers both."""
    words = re.findall(r"[a-z0-9]+", title.lower().replace("'", "").replace("&", " and "))
    forms = set()
    for w in (words, words[1:] if words[:1] == ["the"] else words):
        forms.add("".join(w))
        forms.add("".join(ROMAN_NUM.get(x, x) for x in w))
        forms.add("".join(ARABIC_NUM.get(x, x) for x in w))
    return forms


def join_squashed(releases, review):
    """Give a crack name's release the title of the game it spells: exactly,
    else the one game whose squashed title starts with it ('gbachampionship
    basketball' -> '...Basketball - Two On Two'), else the longest that it
    starts with ('4thandinchesconstructionkit' -> '4th & Inches')."""
    known = defaultdict(set)              # squashed form -> titles
    for r in releases:
        if not r.squashed:
            for f in squashed_forms(r.title):
                known[f].add(r.title)
    for r in releases:
        if not r.squashed or r.hand_titled:
            continue
        s = r.title.replace(" ", "")
        exact = known.get(s, set())
        longer = {t for f, ts in known.items() if f.startswith(s) for t in ts}
        shorter = sorted(((len(f), t) for f, ts in known.items() if s.startswith(f) and len(f) >= 6 for t in ts),
                         reverse=True)
        def nicest(ts):
            return min(ts, key=lambda x: (x == x.lower(), len(x)))
        pick = nicest(exact) if exact else nicest(longer) if len(longer) == 1 \
            else shorter[0][1] if shorter else None
        if pick:
            review.append(f"  ~ crack name {r.disks[0]} -> {pick}")
            r.title = pick
        else:
            review.append(f"  ? crack name {r.disks[0]}: no game spells '{s}'")


def apply_overrides(releases, overrides, review):
    """Hand titles and tags (keyed by any disk or zip name of a release, or
    its folder), crack names spelled out, and leave_out disks gone."""
    titles = {k.lower(): v for k, v in overrides["titles"].items()}
    tags = {k.lower(): v for k, v in overrides["tags"].items()}
    leave_out = {k.lower() for k in overrides["leave_out"]}
    for r in releases:
        r.disks = [d for d in r.disks if d.lower() not in leave_out]
        keys = r.names() + [r.where.lower()]
        hit = next((titles[n] for n in keys if n in titles), None)
        if hit:
            r.title, r.hand_titled = hit, True
        r.tag = next((tags[n] for n in keys if n in tags), r.tag)
    releases = [r for r in releases if r.disks]
    join_squashed(releases, review)
    return releases


def join_variants(releases):
    """'Arkanoid II - Revenge of Doh' (TOSEC) is a release of 'Arkanoid 2',
    and 'Zany Golf Demo' of 'Zany Golf', when there's such a game."""
    keys = {same_key(r.title) for r in releases}
    for r in releases:
        if r.hand_titled:
            continue
        main, sep, sub = r.title.partition(" - ")
        demo = re.match(r"(?i)^(.+?)[\s-]+demo$", r.title)
        if sep and same_key(main) in keys:
            r.title = f"{main}: {sub}"
            r.key = same_key(main)
        elif demo and same_key(demo.group(1)) in keys:
            r.key = same_key(demo.group(1))
            r.tag = " · ".join(x for x in (r.tag, "demo") if x)


def games_of(releases, review, stats):
    """Releases with the same title as games: (id, title, releases), best
    source first. A disk name already in an earlier release is left out of
    a later one (the same file in two places on the mirror)."""
    by_key = defaultdict(list)
    for r in releases:
        by_key[r.key or same_key(r.title)].append(r)
    taken = {}
    for key, rs in sorted(by_key.items()):
        rs.sort(key=lambda r: (SOURCE_RANK[r.source], r.where.lower(), r.disks[0].lower()))
        best = next((r for r in rs if r.hand_titled), rs[0])
        kept = []
        for r in rs:
            own = [d for d in dict.fromkeys(r.disks) if d.lower() not in taken]
            for d in set(r.disks) - set(own):
                review.append(f"  ~ {d}: already in {taken[d.lower()]}, left out of {r.where}")
                stats["disk names in two releases"] += 1
            if own:
                r.disks = own
                kept.append(r)
                taken.update((d.lower(), r.where) for d in own)
        if kept:
            yield slug(best.title) + "-iigs", best.title, kept


def release_names(kept):
    """Each release's name: its tag, else 'Release N'; the same tag twice gets its number."""
    names = [r.tag or f"Release {n}" for n, r in enumerate(kept, 1)]
    seen = Counter(names)
    return [f"{t} {n}" if seen[t] > 1 else t for n, t in enumerate(names, 1)]


def build(releases, overrides, rom_tests):
    """The catalog's games and disks from the releases, with the review
    lines and counts. rom_tests: rom_test.py's results ({} for none)."""
    review, stats = [], Counter()
    rom_hand = {k.lower(): v["needs"] for k, v in overrides["rom"].items()}
    broken_hand = {k.lower(): v["says"] for k, v in overrides["broken"].items() if not k.startswith("_")}
    releases = apply_overrides(releases, overrides, review)
    join_variants(releases)
    games, disks = {}, {}
    for gid, title, kept in games_of(releases, review, stats):
        game = games[gid] = {"title": title, "machine": "IIgs"}
        names = release_names(kept)
        if len(kept) > 1:
            game["releases"] = names
        review.append(f"{gid}: {title}")
        base_words = matcher_title(title + ".2mg")
        for n, (r, name) in enumerate(zip(kept, names), 1):
            labels = {d: label_of(r, d, base_words) for d in r.disks}
            playable = [d for d in r.disks if not EXTRA.search(d)]
            boot, how = boot_of(r, playable, labels, overrides)
            stats[f"boot: {how}"] += 1
            rom = next((rom_hand[x] for x in r.names() if x in rom_hand), None) \
                or (rom_tests.get(boot.lower(), {}).get("needs") if boot else None)
            if rom:
                stats[f"releases needing ROM {rom}"] += 1
            broken = next((broken_hand[x] for x in r.names() if x in broken_hand), None)
            if broken:
                stats["releases marked broken"] += 1
            review.append(f"  [{n}] {name}  ({r.source}: {r.where})" + (f"  ROM {rom}" if rom else "")
                          + ("  BROKEN" if broken else "")
                          + ("" if how in ("single", "label", "hand") else f"  boot {how}"))
            for d in r.disks:
                e = {"game": gid}
                if len(kept) > 1:
                    e["set"] = n
                if labels[d]:
                    e["label"] = labels[d]
                if d == boot:
                    e["boot"] = True
                if d not in playable:
                    e["extra"] = True
                if rom:
                    e["rom"] = rom
                if broken:
                    e["broken"] = broken
                disks[d.lower()] = e
                review.append(f"      {'*' if d == boot else ' '} {d}" + (f"  [{labels[d]}]" if labels[d] else "")
                              + ("  (extra)" if d not in playable else ""))
            if r.zip_name and r.zip_name.lower() not in disks:
                disks[r.zip_name.lower()] = dict(disks[r.disks[0].lower()])
                review.append(f"      = {r.zip_name}")
    return games, disks, review, stats


if __name__ == "__main__":
    overrides = json.loads((HERE / "overrides.json").read_text())
    tests = HERE / "rom_tests.json"
    rom_tests = json.loads(tests.read_text()) if tests.exists() else {}
    releases, empty = releases_from_crawls()
    games, disks, review, stats = build(releases, overrides, rom_tests)
    review += ["", "Zips with no disk (left out):"] + [f"  {e}" for e in empty]
    catalog = {"version": 1, "source": "mirrors.apple2.org.za/ftp.apple.asimov.net/images/gs/{"
                                       + ",".join(AREAS) + "}, images/games/collections/san_inc_gs",
               "games": dict(sorted(games.items())), "disks": dict(sorted(disks.items()))}
    out = json.dumps(catalog, ensure_ascii=False, separators=(",", ":"))
    CATALOG.write_text(out + "\n")
    (HERE / "review.txt").write_text("\n".join(review) + "\n")
    print(f"{len(games)} games, {len(disks)} disks from {len(releases)} releases; {len(empty)} zips with no disk")
    print(f"{CATALOG.name} {len(out) // 1024} KB")
    for k, v in sorted(stats.items()):
        print(f"  {k}: {v}")
