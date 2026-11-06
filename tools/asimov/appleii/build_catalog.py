"""Builds the Apple II game catalog the app ships, from the Asimov crawl.

    python3 tools/asimov/appleii/build_catalog.py

Reads   asimov_games.json, asimov_educational.json   raw crawls (../crawl.py)
        overrides.json     everything a person checked: folder kinds, titles,
                           what goes together, boot disks, compilation contents
Writes  android/app/src/main/assets/disk_catalog.json
                           what the app ships, bundled in the APK like the
                           built-in key profiles (DISK_BROWSER_DESIGN.md section 9)
        review.txt         every game and its disks, to check by eye

Folder kinds (overrides.json "folders", default by the rules in folder_kind):
  game     one game per folder, maybe several releases of it; disks that go
           together (same matcher title) are one set with its own boot disk.
           Other titles in the folder (sequels, editors, docs) are separate
           games unless "together" says otherwise.
  mixed    a category or publisher folder: each matcher group is a game.
  series   each file is its own game, numbered by a regex (Eamon).
  compilation  each file holds several games ("contains").
  mecc     MECC's two folders: a game per product, by product code (mecc.py).
"""
import json
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

HERE = Path(__file__).parent
sys.path.insert(0, str(HERE.parent))  # the name rules both machines' catalogs share

import mecc  # noqa: E402
from matcher import title, same_game, is_work_of, work_prefix  # noqa: E402
from names import display_title, disk_label, pretty_folder, LABEL_WORDS  # noqa: E402

# The one copy of the catalog: in the app's assets, so it goes into the APK.
CATALOG = HERE.parents[2] / "android" / "app" / "src" / "main" / "assets" / "disk_catalog.json"
DISK_EXTS = (".dsk", ".do", ".po", ".nib", ".woz", ".2mg", ".hdv", ".d13")
# Crawls read, in this order: games first, so a later area never takes a file
# name or a title the reviewed games already have.
AREAS = ("games", "educational")
TOP_MIXED = {"action", "adventure", "board", "misc", "sports", "simulation", "strategy",
             "driving", "collections", "rpg/misc"}
# Educational folders where each disk (or set) is its own title: the loose top
# folder, publishers, and product lines like Word Mentor or Tim and the Cat.
EDU_MIXED = {"educational",
             "educational/microzine", "educational/microzine/do", "educational/sunburst",
             "educational/designware", "educational/dynacomp", "educational/focus_media",
             "educational/troll_associates", "educational/prentice_hall", "educational/vernier",
             "educational/classroom_management", "educational/typing", "educational/cec",
             "educational/clc", "educational/apel", "educational/brainbank",
             "educational/stickybear", "educational/san_mateo_county", "educational/learningways",
             "educational/college_prep/act_prep", "educational/college_prep/sat_prep",
             "educational/college_prep/sat_prep/sat_score_improvement_system",
             "educational/basic_electronics", "educational/big_book_maker",
             "educational/word_mentor", "educational/tim_and_the_cat", "educational/milts_math_drills",
             "educational/quest-reading", "educational/holt_science_processor",
             "educational/mentra", "educational/pal", "educational/plato", "educational/german",
             "educational/gertrudes", "educational/the_spys_adventures",
             "educational/computerized_reading_for_aphasics", "educational/word_attack"}
# MECC's folders: a card per product, by product code (mecc.py).
MECC_FOLDERS = {"educational/mecc", "educational/mecc/not_for_use"}


def rel_of(folder):
    """A folder's key in overrides.json: games folders as before ('action/ae'),
    other areas with the area first ('educational/mecc')."""
    if "/images/games/" in folder:
        return folder.split("/images/games/", 1)[1].strip("/")
    return folder.split("/images/", 1)[1].strip("/")


def area_of(folder):
    return folder.split("/images/", 1)[1].split("/", 1)[0]


def is_disk(name):
    return name.lower().endswith(DISK_EXTS)


def slug(text):
    text = text.lower().replace("'", "").replace("&", " and ").replace("][", " ii ")
    return re.sub(r"[^a-z0-9]+", "-", text).strip("-")


ROMAN_NUM = {"ii": "2", "iii": "3", "iv": "4", "v": "5", "vi": "6", "vii": "7", "viii": "8", "ix": "9"}


def same_key(name):
    """Spelling-blind key: 'Beach-Head II' == 'Beachhead 2' == 'The Beachhead II'."""
    words = re.findall(r"[a-z0-9]+|\]\[", name.lower().replace("'", ""))
    words = [ROMAN_NUM.get(w, "2" if w == "][" else w) for w in words]
    if len(words) > 1 and words[0] == "the":
        words = words[1:]
    return "".join(words)


def folder_kind(rel, overrides):
    o = overrides["folders"].get(rel)
    if o:
        return o
    if rel in MECC_FOLDERS:
        return {"kind": "mecc"}
    if rel in TOP_MIXED or rel in EDU_MIXED or rel.startswith("collections/"):
        return {"kind": "mixed"}
    if rel == "file_based":
        return {"kind": "compilation"}
    return {"kind": "game"}


def groups_of(disks):
    """Matcher groups, joined through any match (so order doesn't matter)."""
    titles = [title(d) for d in disks]
    parent = list(range(len(disks)))

    def find(i):
        while parent[i] != i:
            parent[i] = parent[parent[i]]
            i = parent[i]
        return i
    for i in range(len(disks)):
        for j in range(i):
            if same_game(titles[i], titles[j]):
                parent[find(i)] = find(j)
    # a 4am work disk goes with the crack it's named after (matcher.is_work_of)
    works = [i for i, d in enumerate(disks) if work_prefix(d) is not None]
    for i in works:
        for j in range(len(disks)):
            if j != i and is_work_of(disks[i], disks[j]):
                parent[find(i)] = find(j)
    out = defaultdict(list)
    for i, d in enumerate(disks):
        out[find(i)].append(d)
    return list(out.values())


def is_work(d):
    return bool(re.search(r"(?i)\bwork\s+disk\b", d))


def is_docs(d):
    """A disk of documents: 'ultima_v_docs_s1', 'BARDS_TALE_II_DOX'. Not a game disk
    that also has them ('sublogic_flight_simulator_1_with_docs', 'AkaWithDocs2')."""
    if re.search(r"(?i)with[\s_-]*docs?|requires?\s+the\s+manual", d):
        return False
    return bool(re.search(r"(?i)(?<![a-z])(?:docs?|dox|documents?|manual|instructions)(?![a-z])"
                          r"|(?<=[a-z])docs?(?![a-z])", d))


def is_extra(d):
    """Not part of playing: a 4am work disk, a docs disk, or a spare (overrides "extra").

    Extras never boot and are never listed as missing.
    """
    return is_work(d) or is_docs(d) or d.lower() in EXTRA_FILES


EXTRA_FILES = set()       # overrides "extra", set by build()
MECC_FILES = set()        # files of the MECC folders, set by build()


WORK_LABEL = "Work disk (crack notes)"


def attach_works(sets):
    """A 4am work disk goes with its crack: 'Wavy Navy (4am crack) work disk.dsk'
    joins 'Wavy Navy (4am crack).dsk', the same name without 'work disk'."""
    for w in [s[0] for s in sets if len(s) == 1 and is_work(s[0])]:
        prefix = re.sub(r"(?i)\s*\bwork\s+disk\b.*$", "", w.rsplit(".", 1)[0]).strip().lower()
        home = next((s for s in sets if w not in s and any(
            not is_work(d) and d.lower().rsplit(".", 1)[0].startswith(prefix) for d in s)), None)
        if home is not None:
            sets = [s for s in sets if s != [w]]
            home.append(w)
    return sets


def docs_label(d, s):
    """'Docs', or 'Docs Side 1' when a set has more than one docs disk."""
    if sum(1 for x in s if is_docs(x)) < 2:
        return "Docs"
    lab = disk_label(d)
    return "Docs " + lab if lab else "Docs"


# What a release is called comes from what Asimov put in its file names.
TAG_SKIP = re.compile(r"(?i)\b(?:disk|disc|side)\b|^\s*\d+\s*of\s*\d+\s*$|^[a-h1-9]$")
VERSION = re.compile(r"(?i)(?<![a-z0-9.])(v\d+(?:\.\d+)*[a-z]?|r\d+(?=[-_ ]|$)|release\s*\d+|revision\s*\w+)(?![a-z0-9])")
FORMAT = {"nib": "NIB", "woz": "WOZ", "po": "PO", "2mg": "2MG", "d13": "13-sector", "hdv": "HDV", "dsk": "DSK", "do": "DSK"}


def release_tags(d):
    """'Pac-Man (Datasoft) (4am crack).dsk' -> ['Datasoft', '4am crack']."""
    if d in MECC_FILES:
        return mecc.tags_of(d)
    stem = d.rsplit(".", 1)[0]
    tags = []
    for m in re.finditer(r"\(([^()]*)\)|\[([^\[\]]*)]", stem):
        t = (m.group(1) or m.group(2) or "").strip(" -")
        if len(t) > 1 and not TAG_SKIP.search(t) and t.lower() not in LABEL_WORDS:
            tags.append(t)
    bare = re.sub(r"\([^()]*\)|\[[^\[\]]*]", " ", stem)
    v = VERSION.search(bare)
    if v:
        tags.insert(0, v.group(1))
    low = bare.lower()
    if re.search(r"\bprodos\b", low):
        tags.append("ProDOS")
    elif re.search(r"\bdos\b", low) and not re.search(r"\bdos\s*3", low):
        tags.append("DOS")
    return tags


def release_names(sets):
    """A name for each release of one game: what its file names have in
    common in brackets ('4am crack', 'san inc pack · ProDOS'), the disk
    format when two releases would otherwise share a name, else 'Release N'."""
    names = []
    for s in sets:
        core = [d for d in s if not is_extra(d)] or s
        if all(is_docs(d) for d in s):
            names.append("Docs")
            continue
        common = release_tags(core[0])
        for d in core[1:]:
            tags = release_tags(d)
            common = [t for t in common if t in tags]
        names.append(" · ".join(common))
    fmts = [Counter(FORMAT.get(d.rsplit(".", 1)[-1].lower(), "") for d in s).most_common(1)[0][0] for s in sets]
    # compare against the names as they were: adding ' · DSK' to the first
    # must not leave its twin without ' · NIB'
    tagged = list(names)
    for i, n in enumerate(tagged):
        if n and sum(1 for x in tagged if x == n) > 1 and len({fmts[j] for j, x in enumerate(tagged) if x == n}) > 1:
            names[i] = f"{n} · {fmts[i]}"
    out = []
    for i, n in enumerate(names):
        if not n:
            n = f"Release {i + 1}"
        elif names.count(n) > 1:
            n = f"{n} ({names[:i + 1].count(n)})"
        out.append(n)
    return out


def label_of(d, base=None):
    if is_work(d):
        return "Work disk"
    if is_docs(d):
        return "Docs"
    lab = disk_label(d, release_key(d)[0].split())
    if lab and re.fullmatch(r"Disk \d+", lab) and re.search(r"(?i)v\d+(?:\.\d+)*\.\w+$|\b(?:19|20)\d\d\.\w+$", d):
        return None                               # Total Replay v4.01, NFLPA 1988
    # a role right before the number: 'dungeon disk 1', 'dungeon_s1' -> 'Dungeon 1'
    m = re.search(rf"(?i)(?<![a-z])({ROLE_RE})[\s_.-]*(?:disk|disc|side|s|d)?[\s_.-]*(\d{{1,2}}|[a-h])(?![a-z\d])", d)
    if m and lab and re.fullmatch(r"(?:Disk|Side) \w+", lab) and m.group(1).lower() not in ("game", "play"):
        return f"{LABEL_WORDS[m.group(1).lower()]} {m.group(2).upper()}"
    if lab and re.fullmatch(r"(?:Game|Play) \w+", lab):
        return "Disk " + lab.split(" ", 1)[1]     # california_games1: 'games' is the title
    return lab


LOOSE_DROP = re.compile(
    r"^(?:infocom|cracked|crack|cracks|alt|alternate|clean|untouched|beta|hr|f|"
    r"original|fixed|working|copy|version|rev[a-z]?|bis|enhanced|new|another)$")
LOOSE_RAW = [
    r"\([^()]*\)", r"\[[^\[\]]*]", r"(?i)\br\d+(?:[-_ ]\d{6})?\b", r"(?i)\brelease\s*\d+\b",
    r"(?i)\bv\d+(?:\.\d+)*[a-z]?\b", r"(?i)(?<![a-z])\d{6}\b", r"(?i)\bserial\s*\d+\b",
    r"(?i)\binterpreter\s+[a-z]\b", r"(?i)[_ ](?:f|hr|f_hr)(?=[._ ]|$)",
]


def drop_pack_noise(words):
    """San Inc / 4am pack noise, as words: 'ultima 5 prodos', 'joust 26 k file dos'.

    Dropped from the words, not the name: from the name, it would leave
    'ultima5' with its 5 at the end, where it reads as a disk number.
    """
    out = []
    i = 0
    while i < len(words):
        if words[i].isdigit() and words[i + 1:i + 3] == ["k", "file"]:
            i += 3
            continue
        if words[i] in ("prodos", "dos") and len(out) >= 1:
            i += 1
            continue
        out.append(words[i])
        i += 1
    return out


def loose_title(d):
    """Matcher title minus release noise, for joining releases in a game folder."""
    raw = d
    for p in LOOSE_RAW:
        raw = re.sub(p, " ", raw)
    w = [x for x in drop_pack_noise(release_key(raw)[0].split()) if not LOOSE_DROP.match(x)]
    if len(w) > 1 and w[0] == "the":
        w = w[1:]
    if len(w) > 1 and re.fullmatch(r"[a-h]", w[-1]):
        w = w[:-1]
    if len(w) > 1 and w[-1] == "1":
        w = w[:-1]
    return " ".join(w)


SIDE_ROLES = {"Data", "Character", "Characters", "Scenario", "Save", "Roster", "Player",
              "Dungeon", "Town", "Towne", "Castle", "Keep", "Dwelling", "Britannia",
              "Underworld", "Galaxy", "Galactic", "Extra", "Utilities", "Utility", "Docs"}


def release_key(d):
    """What's left of a name without its disk part: disks of one set share it."""
    words = title(d)
    suffix = []
    while len(words) > 1 and words[-1] in ("cracked", "crack", "alt", "clean", "another", "new", "f", "hr"):
        suffix.append(words.pop())
    if len(words) >= 3 and words[-2] == "of" and words[-1].isdigit() and words[-3].isdigit():
        words = words[:-3]                        # advconstset1of6
    if len(words) > 1 and words[-1].isdigit() and suffix:
        words = words[:-1]                        # demonswinter2_cracked
    if len(words) > 1 and re.fullmatch(r"\d{0,2}[a-h]", words[-1]):
        words = words[:-1]                        # altego 1 1a, kq 2 a
    if len(words) > 1 and re.fullmatch(r"[a-h]", words[-1]) and len(words) > 2 \
            and words[-2] in LABEL_WORDS:
        words = words[:-1]                        # bt3_dungeon_a
    if words and words[-1] in ("boot", "program", "prog", "master", "player", "character",
                               "characters", "char", "roster", "scenario", "scen", "data",
                               "save", "game", "play", "dungeon", "dung", "dun", "town",
                               "towne", "castle", "keep", "dwelling", "dwell", "britannia",
                               "brit", "br", "underworld", "under", "galaxy", "galactic",
                               "xtra", "utilities", "utility"):
        words = words[:-1]
    tags = sorted(t.lower() for t in re.findall(r"\(([^()]*)\)", d)
                  if not re.search(r"(?i)\b(?:disk|side|of)\b|^\d+$|^[a-h]$", t))
    ext = d.rsplit(".", 1)[-1].lower()
    return " ".join(words), tuple(tags + suffix), "dsk" if ext == "do" else ext


ROLE_RE = "|".join(sorted(LABEL_WORDS, key=len, reverse=True))


def disk_pattern(d, stems):
    """The name with its disk part blanked: disks of one set share it.

    'Jeopardy - Front.dsk' -> 'jeopardy - #|dsk', 'u5brit.do' -> 'u#|dsk',
    'moebiusiib.dsk' -> 'moebiusii#|dsk' (only because moebiusiia is there too).
    """
    stem, _, ext = d.lower().rpartition(".")
    ext = "dsk" if ext == "do" else ext
    # versions aren't disk numbers: v4.01 -> v<e.ab>
    stem = re.sub(r"v\d+(?:\.\d+)+|(?<![a-z])v\d+",
                  lambda m: "<" + m.group().translate(str.maketrans("0123456789.", "abcdefghijp")) + ">", stem)
    stem = re.sub(r"\b(?:19|20)\d\d\b", "<year>", stem)
    p = re.sub(rf"(?<![a-z])(?:{ROLE_RE})(?![a-z])|(?<=\d)(?:{ROLE_RE})(?![a-z])", "#", stem)
    p = re.sub(r"(?<![a-z])(?:front|back|disk|disc|side)(?![a-z])", "#", p)
    p = re.sub(r"\d{1,2}(?!\d)", "#", p)
    p = re.sub(r"(?<![a-z])[a-h](?![a-z])", "#", p)
    p = re.sub(r"(?<=#)[a-h](?![a-z])", "#", p)
    p = re.sub(r"(?<=[#\s_.-])s(?=#)", "#", p)              # dungeon_s1
    if re.search(r"[a-z][a-h]$", stem):
        others = {s[-1] for s in stems if s[:-1] == stem[:-1] and s != stem and re.search(r"[a-h]$", s)}
        if others:
            p = p[:-1] + "#"
    p = re.sub(r"#(?:[\s_.,-]*#)+", "#", p)
    return re.sub(r"#+", "#", p).rstrip(" ._-") + "|" + ext


def loose_pattern(d, stems):
    """disk_pattern without the tags that aren't disk markers and the _f/_hr suffixes."""
    stem, _, ext = d.rpartition(".")
    stem = re.sub(r"\(([^()]*)\)|\[[^\[\]]*]",
                  lambda m: m.group() if m.group(1) and TAG_SKIP.search(m.group(1)) else " ", stem)
    stem = re.sub(r"(?i)[_\s](?:f_hr|hr|f)$", "", stem.strip())
    stem = re.sub(r"\s+", " ", stem).strip(" _-")
    return disk_pattern(f"{stem}.{ext}", stems)


def variable_parts(names):
    """What differs between names: ['a1','a2','b1'] from summer_edition_a1..."""
    stems = [n.lower().rsplit(".", 1)[0] for n in names]
    pre = len(__import__("os").path.commonprefix(stems))
    rev = [s[::-1] for s in stems]
    suf = len(__import__("os").path.commonprefix(rev))
    out = []
    for s in stems:
        v = s[pre:len(s) - suf if suf else len(s)]
        out.append(v.strip(" _-.,"))
    return out


def label_from_part(v):
    m = re.fullmatch(r"d?(\d{1,2})s(\d|[ab])", v)          # WGD1S2: disk 1 side 2
    if m:
        return f"Disk {int(m.group(1))} Side {m.group(2).upper()}"
    if re.fullmatch(r"\d{1,2}[a-h]?|[a-h]\d?", v):
        return "Disk " + v.upper()
    if v in LABEL_WORDS:
        return LABEL_WORDS[v]
    if re.fullmatch(r"[a-z][a-z ]{1,15}", v):
        return v.title()
    return None


def set_labels(s):
    """Labels for the disks of one set; None if they can't be told apart."""
    labs = [label_of(d) for d in s]
    playable = [lab for lab in labs if lab not in ("Work disk", "Docs")]
    if None not in playable and len(set(playable)) == len(playable):
        return labs
    parts = [label_from_part(v) for v in variable_parts(s)]
    if None not in parts and len(set(parts)) == len(parts):
        return [labs[i] if labs[i] in ("Work disk", "Docs") else parts[i] for i in range(len(s))]
    nn = [lab for lab in playable if lab is not None]
    if len(nn) == len(playable) - 1 and len(set(nn)) == len(nn) and set(nn) <= SIDE_ROLES:
        return [lab if lab is not None else "Program" for lab in labs]
    return None


def sets_of(group):
    """Split a matched group into releases: one-disk ones and multi-disk sets."""
    stems = [d.lower().rsplit(".", 1)[0] for d in group]
    by = defaultdict(list)
    for d in group:
        by[disk_pattern(d, stems)].append(d)
    sets, singles = [], []
    for pat, members in by.items():
        works = [d for d in members if is_work(d)]
        rest = [d for d in members if not is_work(d)]
        if "#" not in pat.split("|")[0] or len(rest) < 2:
            singles.extend(members)
            continue
        if set_labels(rest) is None:
            # Two sets under one pattern? summer_games_ii_1/_2 and
            # summer_games_II_side1/side2: split by the name's shape.
            shapes = defaultdict(list)
            for d in rest:
                shapes[re.sub(r"\d+", "#", d.lower().rsplit(".", 1)[0])].append(d)
            if len(shapes) > 1 and all(len(m) >= 2 and set_labels(m) for m in shapes.values()):
                for m in shapes.values():
                    sets.append(m + [w for w in works if not sets or w not in sets[-1]])
                    works = []
                continue
            # same pattern, same labels: releases of a one-disk game (kung_fu_master.do/.dsk)
            singles.extend(members)
            continue
        sets.append(rest + works)
    # Disks left alone that still look like one set once tags, _f/_hr and
    # then the format are ignored: 'Coveted Mirror (4am crack) side A' and
    # 'side B (boot)', 'BLADEOFBLACKPOOLE_BOOT_hr.do' and '_PLAY.dsk'.
    for loose in (loose_pattern, lambda d, st: loose_pattern(d, st).split("|")[0]):
        cand = [d for d in singles if not is_extra(d) and label_of(d)]
        by = defaultdict(list)
        for d in cand:
            by[loose(d, stems)].append(d)
        for pat, members in by.items():
            labs = [label_of(d) for d in members]
            # real disk markers only: two cracks of one disk ('Pitfall 2
            # (usotsuki filecrack...)', '(usotsuki ProDOS crack...)') aren't a set
            if len(members) < 2 or "#" not in pat.split("|")[0] or None in labs or len(set(labs)) < len(labs):
                continue
            sets.append(members)
            singles = [d for d in singles if d not in members]
    # a lone program next to a set of data disks: fax.dsk + fax_data_disk1/2
    plain = [d for d in singles if label_of(d) is None and not is_work(d) and not is_docs(d)]
    for s in sets:
        labs = set(set_labels(s) or [])
        if len(plain) == 1 and labs and labs <= SIDE_ROLES and len(sets) == 1:
            s.append(plain[0])
            singles.remove(plain[0])
            plain = []
    return sets + [[d] for d in singles]


def squash(words):
    return "".join(words).replace(" ", "")


def folder_words(rel):
    """'rpg/bards_tale/bards_tale_I' -> 'bardstale1' via the matcher's own rules."""
    w = title(rel.rsplit("/", 1)[-1].replace("_", " ") + ".dsk")
    if len(w) > 1 and w[0] == "the":
        w = w[1:]
    if len(w) > 1 and w[-1] == "1":
        w = w[:-1]
    return squash(w)


def is_subsequence(short, long):
    it = iter(long)
    return all(c in it for c in short)


def joins_folder(group, rel, kind):
    """Is this matcher group the folder's own game (any release of it)?"""
    pats = kind.get("join", [])
    if any(re.search(p, d, re.I) for p in pats for d in group):
        return True
    f = folder_words(rel)
    for d in group:
        t = squash(title(d))
        lt = squash(loose_title(d).split())
        if f and (f == t or f == lt or (len(f) >= 5 and (lt.startswith(f) or t.startswith(f)))):
            # a sequel or spin-off ("hacker" -> "hacker2") isn't the same game
            rest = (lt[len(f):] if lt.startswith(f) else t[len(f):])
            if not rest or not re.match(r"^(?:\d+|plus|deluxe|gs|construction|editor|solve|cheat|data|maker)", rest):
                return True
        # an abbreviation: u5 -> ultima5, lninja -> lastninja, wings -> wingsoffury.
        # Same first letter, letters in order, and the same numbers (no sequels).
        if lt and f and lt[0] == f[0] and len(lt) >= 2 and is_subsequence(lt, f) \
                and re.findall(r"\d+", lt) == re.findall(r"\d+", f) and (len(lt) >= 4 or re.search(r"\d", lt)):
            return True
    return False


def force_sets(sets, forced):
    """Hand-made sets (overrides "sets"): these files go together, in this order."""
    have = {d.lower(): d for s in sets for d in s}
    for f in forced:
        files = [have[x.lower()] for x in f["files"] if x.lower() in have]
        if len(files) < 2:
            continue
        taken = set(files)
        sets = [[d for d in s if d not in taken] for s in sets]
        sets = [s for s in sets if s] + [files]
    return sets


def boot_of(members, labels=None):
    """The disk to boot a set, and how it was picked."""
    if len(members) == 1:
        return members[0], "single"
    labels = labels or [label_of(m) for m in members]
    lab = dict(zip(members, labels))
    playable = [m for m in members if not is_extra(m)]
    if not playable:
        return None, "no playable disk (docs, work disks)"
    if len(playable) == 1:
        return playable[0], "only playable"
    for role in ("Boot", "Program"):
        named = [m for m in playable if lab[m] == role]
        if len(named) == 1:
            return named[0], "named"
    named = [m for m in playable if re.search(r"(?i)boot|program|\bprog\b|(?<![a-z])master", m)]
    if len(named) == 1:
        return named[0], "named"

    def rank(m):
        text = lab[m] or ""
        n = re.search(r"Disk (\d+)?([A-H])?(\d)?\b", text)
        s = re.search(r"Side ([A-H1-9])|(Front)|(Back)", text)
        if not (n and (n.group(1) or n.group(2))) and not s:
            return 999, ""                         # Save, Character...: never first
        disk = int(n.group(1)) if n and n.group(1) else (ord(n.group(2)) - 64 if n and n.group(2) else 0)
        side = (n.group(3) or n.group(2) if n and n.group(1) else n.group(3) if n else "") or \
               ((s.group(1) or ("A" if s.group(2) else "B")) if s else "")
        return disk, side or ""
    ranked = sorted(playable, key=lambda m: (rank(m), m.lower()))
    if len(ranked) >= 2 and rank(ranked[0]) != rank(ranked[1]) and rank(ranked[0])[0] != 999:
        return ranked[0], "numbered"
    return None, "unknown"


TITLE_DROP = {"boot", "program", "prog", "character", "characters", "char", "scenario", "scen",
              "data", "save", "roster", "player", "dungeon", "dung", "dun", "disk", "side", "play"}


def clean_display(t):
    """Drop a trailing disk role, disk letter and release noise from a display title."""
    words = t.split(" ")
    while len(words) > 1 and (words[-1].lower() in TITLE_DROP or
                              re.fullmatch(r"[a-hA-H]", words[-1]) or
                              re.match(r"(?i)^(?:r\d+(?:-\d+)?|v\d[\d.]*|alt|cracked|f|hr)$", words[-1])):
        words = words[:-1]
    return " ".join(words).strip(" -")


def best_title(members, hint=None):
    """The nicest of the members' display titles."""
    cands = Counter(clean_display(display_title(m)) for m in members if not is_docs(m) and not is_work(m))
    if not cands:
        cands = Counter(clean_display(display_title(m)) for m in members)

    def score(t):
        mixed = t != t.lower() and t != t.upper() and not re.search(r"[a-z][A-Z]", t)
        is_folder = bool(hint) and squash(title(t + ".dsk")) in (hint, "the" + hint)
        return (is_folder, " " in t, mixed, "'" in t, cands[t], -abs(len(t) - 24))
    return max(cands, key=score)


def folder_title(t, rel):
    """Prefer the folder's spelling when the files run words together.

    'Bladeofblackpoole' in adventure/blade_of_blackpoole -> 'Blade of Blackpoole'.
    Folder names are typed by people; file names often aren't.
    """
    folder = rel.rsplit("/", 1)[-1]
    if squash(title(t + ".dsk")) == squash(title(folder.replace("_", " ") + ".dsk")) and \
            (" " not in t or re.search(r"(?i)\b[sd]\d\b", t)) and "_" in folder:
        words = folder.split("_")
        return " ".join(
            w.upper() if w.lower() in ROMAN and i else
            (w.lower() if i and w.lower() in SMALL else w[:1].upper() + w[1:])
            for i, w in enumerate(words))
    return t


ROMAN = {"i", "ii", "iii", "iv", "v", "vi", "vii", "viii", "ix", "x"}
SMALL = {"a", "an", "and", "at", "by", "for", "from", "in", "of", "on", "or", "the", "to", "vs"}


def build(crawl, overrides):
    games = {}            # id -> {"title", "contains"?}
    disks = {}            # lowercase file -> entry
    review = []
    stats = Counter()
    titles_o = overrides.get("titles", {})
    aliases = {}          # squashed loose title -> game id, from hand-checked folders
    by_key = {}           # same_key(title) -> game id
    set_counts = Counter()
    releases = defaultdict(list)    # game id -> [(set number, files)]
    split_titles = set()            # titles of overrides "split" games
    game_area = {}                  # game id -> area of its first folder
    hand_titled = set()             # game ids whose title a person set
    EXTRA_FILES.clear()
    EXTRA_FILES.update(x.lower() for x in overrides.get("extra", []))
    # MECC: every product's disks across both folders, planned together
    mecc_files = [f for folder in crawl if folder_kind(rel_of(folder), overrides)["kind"] == "mecc"
                  for f in crawl[folder] if is_disk(f)]
    MECC_FILES.clear()
    MECC_FILES.update(mecc_files)
    mecc_key, mecc_title = mecc.plan(mecc_files)

    def order(folder):
        rel = rel_of(folder)
        k = folder_kind(rel, overrides)
        return (AREAS.index(area_of(folder)),
                0 if k["kind"] == "game" and k.get("title") else 1 if k["kind"] == "game" else 2, folder)
    for folder in sorted(crawl, key=order):
        rel = rel_of(folder)
        files = sorted((f for f in crawl[folder] if is_disk(f)), key=str.lower)
        if not files:
            continue
        kind = folder_kind(rel, overrides)
        review.append(f"\n## {rel}  [{kind['kind']}]  {len(files)} disks")
        units = []        # (game title, [sets of files])
        if kind["kind"] == "series":
            by = defaultdict(list)
            for f in files:
                m = re.search(kind["key"], f, re.I)
                by[int(m.group(1)) if m else f].append(f)
            for k, fs in by.items():
                units.append((kind["title"].format(n=k) if isinstance(k, int) else display_title(fs[0]),
                              [[f] for f in fs]))
        elif kind["kind"] == "compilation":
            for f in files:
                units.append((None, [[f]]))
        elif kind["kind"] == "mecc":
            split = overrides.get("split", {})
            for f in [f for f in files if f.lower() in split]:
                units.append((split[f.lower()], [[f]]))
                split_titles.add(split[f.lower()])
            by = defaultdict(list)
            # overrides "sets" can join two products' disks into one set
            key = dict(mecc_key)
            for fs in overrides.get("sets", []):
                ks = [key[f] for f in files if f.lower() in {x.lower() for x in fs["files"]}]
                for f in files:
                    if ks and key[f] in ks:
                        key[f] = ks[0]
            for f in files:
                if f.lower() not in split:
                    by[key[f]].append(f)
            for k, g in sorted(by.items(), key=lambda kv: mecc_title[kv[0]].lower()):
                sets = attach_works(force_sets(mecc.sets_for(g, sets_of), overrides.get("sets", [])))
                units.append((mecc_title[k], sets))
        else:
            # overrides "split": a file that's its own game (spy_vs_spy2 is the sequel)
            split = overrides.get("split", {})
            for f in [f for f in files if f.lower() in split]:
                units.append((split[f.lower()], [[f]]))
                split_titles.add(split[f.lower()])
            files = [f for f in files if f.lower() not in split]
            groups = groups_of(files)
            together = kind.get("together", [])   # lists of matcher titles to join
            joined = defaultdict(list)
            for g in groups:
                t = " ".join(title(g[0]))
                key = next((i for i, tg in enumerate(together) if t in tg), None)
                if key is None and kind["kind"] == "game" and joins_folder(g, rel, kind):
                    key = "__folder__"
                if key is None:
                    key = loose_title(g[0]) if kind["kind"] == "game" else id(g)
                joined[key].extend(g)
            # hand-made sets (overrides "sets") can join files the matcher
            # kept apart: BLADEOFBLACKPOOLE_BOOT_hr + _PLAY
            for f in overrides.get("sets", []):
                want = {x.lower() for x in f["files"]}
                keys = [k for k, g in joined.items() if any(d.lower() in want for d in g)]
                for k in keys[1:]:
                    joined[keys[0]].extend(joined.pop(k))
            for key, g in list(joined.items()):
                gs_part = [d for d in g if is_iigs(rel, d, overrides)]
                if gs_part and len(gs_part) < len(g):
                    joined[key] = [d for d in g if d not in gs_part]
                    joined[(key, "iigs")] = gs_part
            for key, g in joined.items():
                sets = attach_works(force_sets(sets_of(g), overrides.get("sets", [])))
                if key == "__folder__":
                    units.append((kind.get("title") or folder_title(best_title(g, folder_words(rel)), rel), sets))
                else:
                    units.append((None, sets))
                    if kind["kind"] == "game":
                        review.append(f"  ~ not the folder's game: {rel} :: {g[0]}" + (f" (+{len(g) - 1})" if len(g) > 1 else ""))
        for name, sets in units:
            members = [m for s in sets for m in s]
            first = members[0].lower()
            comp = overrides["compilations"].get(first) if kind["kind"] == "compilation" else None
            curated = name is not None and kind["kind"] == "game"
            if name is None:
                name = best_title(members) if kind["kind"] != "compilation" else comp_title(members[0])
            # a title override on any of the game's files (the first one used to
            # be a work disk; now that's in its crack's set, it can sort later)
            o_title = next((titles_o[m.lower()] for m in members if m.lower() in titles_o), None)
            name = o_title or name
            gs = all(is_iigs(rel, m, overrides) for m in members)
            if any(is_iigs(rel, m, overrides) for m in members) and not gs:
                stats["IIgs and IIe disks in one group (check)"] += 1
            gid = by_key.setdefault(same_key(name) + ("|iigs" if gs else ""),
                                    slug(name) + ("-iigs" if gs else "")) \
                if kind["kind"] != "compilation" or (comp and comp.get("game")) else slug(name)
            joined_to_game = False
            if comp and comp.get("game"):
                # a "compilation" that holds one game (looked inside the disk):
                # a release of that game's card ('Neptune Jellyfish Taxman
                # Unlimited [BH]' is Super Taxman 2)
                gid = comp["game"]
                comp = None
                joined_to_game = True
            elif kind["kind"] == "compilation":
                base, n = gid, 2
                while gid in games:
                    gid, n = f"{base}-{n}", n + 1
            if not curated and kind["kind"] not in ("compilation", "mecc") and not gs:
                # the same game in another folder (san inc packs...): use its id
                hit = next(((aliases[a], m) for m in members for a in [squash(loose_title(m).split())] if a in aliases), None)
                if hit:
                    review.append(f"  ~ joined by name: {hit[1]} -> {hit[0]}")
                gid = hit[0] if hit else gid
            game = games.setdefault(gid, {"title": name})
            area = area_of(folder)
            game_area.setdefault(gid, area)
            if curated or o_title:
                hand_titled.add(gid)
            elif kind["kind"] == "mecc" and game_area[gid] != "games" and gid not in hand_titled:
                # MECC's product name over a loose disk's ('Eerievillelibrary')
                game["title"] = name
            if gs:
                game["machine"] = "IIgs"
                stats["IIgs games"] += 1 if len(game) == 2 else 0
            if curated or o_title:
                game["title"] = name
                # Not from IIgs games (the 8-bit version is another game), and
                # not short file names: 'pool-1' of Pool of Radiance isn't Pool.
                if not gs:
                    # a split-off sequel's file name is the first game's ('spy_vs_spy2')
                    for m in (members if name not in split_titles else []):
                        a = squash(loose_title(m).split())
                        if len(a) >= 5 or re.search(r"\d", a):
                            aliases.setdefault(a, gid)
                    aliases.setdefault(squash(title(name + ".dsk")), gid)
            if comp:
                if comp.get("title"):
                    game["title"] = comp["title"]
                if comp.get("contains"):
                    game["contains"] = comp["contains"]
            elif kind["kind"] == "compilation" and not joined_to_game:
                parts = split_compilation(members[0])
                if parts:
                    game["_parts"] = parts
                    stats["compilation: names from file name"] += 1
                else:
                    stats["compilation: contents unknown"] += 1
            review.append(f"  * {game['title']}  ({gid})" + (f"  contains: {game['contains']}" if game.get("contains") else ""))
            for si, s in enumerate(sets):
                # Labels tell a set's playable disks apart; work and docs
                # disks say what they are.
                core = [d for d in s if not is_work(d)]
                cmap = dict(zip(core, set_labels(core) or [label_of(d) for d in core])) if len(core) > 1 else {}
                lettered = kind["kind"] == "mecc" and mecc.is_lettered(core)
                if lettered:
                    cmap = dict(zip(core, mecc.set_labels(core, game["title"])))
                labs = [WORK_LABEL if is_work(d) else docs_label(d, s) if is_docs(d) else cmap.get(d) for d in s]
                labs = [overrides.get("labels", {}).get(d.lower()) or lab for d, lab in zip(s, labs)]
                boot, how = boot_of(s, labs)
                if lettered:
                    boot, how = core[0], "MECC: the A disk"
                if len(s) > 1:
                    o = next((overrides["boot"][d.lower()] for d in s if d.lower() in overrides["boot"]), "")
                    if o is None:
                        boot, how = None, "override: no boot disk in this set"
                    elif o:
                        boot, how = next(d for d in s if d.lower() == o.lower()), "override"
                stats[f"set boot: {how}"] += 1
                # Every release is a set, one disk or many; the number is
                # dropped below when a game has only one.
                set_counts[gid] += 1
                set_no = set_counts[gid]
                releases[gid].append((set_no, s))
                if len(s) > 1:
                    review.append(f"      set {set_no}:")
                for di, d in enumerate(s):
                    e = {"game": gid, "set": set_no}
                    if labs[di]:
                        e["label"] = labs[di]
                    if d == boot and len(s) > 1:
                        e["boot"] = True
                    if is_extra(d):
                        e["extra"] = True
                    key = d.lower()
                    if key in disks and disks[key]["game"] != gid:
                        stats["same file name, two games"] += 1
                    disks.setdefault(key, e)
                    review.append(f"      {'>' if e.get('boot') else ' ' if len(s) > 1 else '·'} {d:70} "
                                  f"{e.get('label', '')}{'  (extra)' if e.get('extra') else ''}")
                if len(s) > 1 and boot is None:
                    review.append("        ? boot disk unknown" if how == "unknown" else f"        - {how}")
    # a set number only matters when a game has more than one set
    for e in disks.values():
        if "set" in e and set_counts[e["game"]] < 2:
            del e["set"]
    # and then each set is a release, named from its file names
    review.append("\n## Release names (games with 2+ releases)")
    for gid, rs in sorted(releases.items()):
        if len(rs) < 2:
            continue
        names = release_names([s for _, s in rs])
        named = overrides.get("release_names", {})
        names = [next((named[d.lower()] for d in s if d.lower() in named), n) for (_, s), n in zip(rs, names)]
        games[gid]["releases"] = names
        review.append(f"  {gid}: " + " | ".join(f"{n}: {name}" for (n, _), name in zip(rs, names)))
        stats["releases named from tags"] += sum(1 for n in names if not n.startswith("Release "))
        stats["releases with no tag (Release N)"] += sum(1 for n in names if n.startswith("Release "))
    # compilations: spell their games like the catalog does
    known = {}
    for gid, g in games.items():
        if "_parts" not in g and "contains" not in g and g.get("machine") != "IIgs":
            known.setdefault(squash(title(g["title"] + ".dsk")), g["title"])
    for g in games.values():
        if "_parts" in g:
            g["contains"] = resolve_parts(g.pop("_parts"), known)
            g["title"] = ", ".join(g["contains"])
    return games, disks, review, stats


def is_iigs(rel, f, overrides):
    """Apple IIgs only: the emulator can't run it, so it gets its own game, marked."""
    return rel == "collections/san_inc_gs" or bool(re.search(r"(?i)\bgs\s+prodos\b|\bprodos\s+gs\b", f)) \
        or f.lower() in overrides.get("iigs", [])


def comp_title(f):
    """A compilation disk keeps its whole name, number too: 'Jim's Favorite Games 01a'."""
    stem = re.sub(r"\.[A-Za-z0-9]{1,4}$", "", f)
    stem = re.sub(r"\([^()]*\)|\[[^\[\]]*]", " ", stem).replace("_", " ")
    stem = re.sub(r"\s+", " ", stem).strip(" -.")
    return stem[:1].upper() + stem[1:] if stem == stem.lower() else stem


def split_compilation(f):
    """The game names in a compilation's file name, or None if it doesn't list them."""
    stem = re.sub(r"\.[A-Za-z0-9]{1,4}$", "", f)
    stem = re.sub(r"(?i)^compilation\s*-\s*", "", stem)
    stem = re.sub(r"\([^()]*\)|\[[^\[\]]*]", "", stem)
    stem = re.sub(r"(?i)[_ ](?:f|hr|f_hr)$", "", stem.strip())
    stem = re.sub(r"(?i)\b(?:and|,)?\s*other\s+(?:games|programs)\b.*$|(?:\b|(?<=_))etc\.?$", "", stem).strip(" ,_")
    stem = re.sub(r"(?i)[_ ]alt$", "", stem)     # "gammagoblins_gremlins_jellyfish_alt": another copy, not a game
    stem = re.sub(r"(?i)[_ -]side\s*\d$", "", stem)
    words = stem.split("_") if " " not in stem else []
    if "," in stem:
        # commas list the games; an "&" between commas is in a name: "Dungeon 1 & 2, Lemonade"
        parts = stem.split(",")
    elif re.search(r"\s&\s|\+(?=.)", stem):
        parts = re.split(r"\s&\s|\+", stem)
    elif len(re.split(r"\s+-\s+", stem)) >= 3:
        parts = re.split(r"\s+-\s+", stem)
    elif len(words) >= 3 and any(w.lower() in ("and", "&") for w in words[1:-1]):
        # "spyhunter_and_mario", "master_lamps_&_super_huey": the and/& is where it splits
        parts = [" ".join(p) for p in _split_on(words, ("and", "&"))]
    elif " " not in stem and "_" not in stem and len(stem.split("-")) >= 3:
        parts = stem.split("-")
    elif " " not in stem and len(stem.split("_")) >= 2 and not any(
            re.fullmatch(r"(?i)\d+[a-h]?|d\d|disk|games?|basic|side\d?|vol\d*", p) for p in stem.split("_")):
        parts = stem.split("_")
    else:
        return None
    parts = [re.sub(r"(?i)^and\s+", "", p.strip(" .-")) for p in parts]
    parts = [p for p in parts if p and not re.fullmatch(r"(?i)(?:other|more)\s+games?|unlimited|lives|plus", p)]
    return parts if len(parts) >= 2 else None


def _split_on(words, seps):
    """['master', 'lamps', '&', 'super', 'huey'] -> [['master', 'lamps'], ['super', 'huey']]."""
    out = [[]]
    for w in words:
        if w.lower() in seps:
            out.append([])
        else:
            out[-1].append(w)
    return [p for p in out if p]


def resolve_parts(parts, known):
    """Spell each part like the catalog does: 'goldrush' -> 'Gold Rush' if that game exists."""
    out = []
    for p in parts:
        k = squash(title(p + ".dsk"))
        same_chars = k in known and re.sub(r"[^a-z0-9\[\]]", "", known[k].lower()) == re.sub(r"[^a-z0-9\[\]]", "", p.lower())
        if same_chars and not re.search(r"\d$", p.strip()):
            out.append(known[k])
        elif re.search(r"[a-z]\d+$", p.strip()) and " " not in p.strip():
            out.append(p.strip()[:1].upper() + p.strip()[1:])        # pitfall2 keeps its 2
        elif p == p.lower() or p == p.upper() or (" " not in p.strip() and re.search(r"[a-z][A-Z]", p)):
            out.append(display_title(p.strip() + ".dsk"))
        else:
            out.append(p.strip())
    return out


if __name__ == "__main__":
    crawl = {}
    for area in AREAS:
        crawl.update(json.loads((HERE / f"asimov_{area}.json").read_text()))
    overrides = json.loads((HERE / "overrides.json").read_text())
    for f in overrides.get("sets", []):
        overrides["boot"].setdefault(f["files"][0].lower(), f.get("boot", f["files"][0]))
    games, disks, review, stats = build(crawl, overrides)
    catalog = {"version": 1, "source": "mirrors.apple2.org.za/ftp.apple.asimov.net/images/{"
                                       + ",".join(AREAS) + "}",
               "games": dict(sorted(games.items())), "disks": dict(sorted(disks.items()))}
    out = json.dumps(catalog, ensure_ascii=False, separators=(",", ":"))
    CATALOG.write_text(out + "\n")
    (HERE / "review.txt").write_text("\n".join(review) + "\n")
    multi = Counter(e["game"] for e in disks.values())
    print(f"{len(games)} games, {len(disks)} disks, {sum(1 for n in multi.values() if n > 1)} games with 2+ disks")
    print(f"{CATALOG.name} {len(out) // 1024} KB")
    for k, v in sorted(stats.items()):
        print(f"  {k}: {v}")
