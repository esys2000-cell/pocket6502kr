"""Python copy of the app's ArchiveTitles (android/shared/media/.../ArchiveTitles.kt)
with Asimov's words (android/families/apple/.../core/AsimovNaming.kt).

Keep the two the same: the catalog builder groups disks with this, and the
app uses the Kotlin one for disks that aren't in the catalog. After changing
this or names.py, run parity_fixture.py: the app's MatcherParityTest then
checks the Kotlin copy gives the same answers for every catalog disk name.
"""
import re

ROMAN = {n: str(i + 1) for i, n in enumerate(
    "i ii iii iv v vi vii viii ix x xi xii xiii xiv xv xvi xvii xviii xix xx".split())}

DISK_LABELS = {
    "boot", "program", "prog", "player", "master", "character", "characters", "char",
    "roster", "scenario", "scen", "data", "save", "game", "play", "dungeon", "dung", "dun",
    "town", "towne", "castle", "keep", "dwelling", "dwell", "britannia", "brit", "br",
    "underworld", "under", "galaxy", "galactic", "xtra", "utilities", "utility",
}
ROLE_LABELS = {
    "boot", "program", "scenario", "scen", "character", "characters", "char",
    "master", "player", "data", "utilities", "utility", "save", "game", "roster",
}

SEP = r"[\s._\-,]"
WORK_DISK = re.compile(r"\bwork\s+disk(?:\s*\d{1,2})?\b")
VERSION_END = re.compile(r"\d\.\d{1,2}[a-h]?$")
DISK_MARKERS = [
    WORK_DISK,
    re.compile(r"(?<![a-z0-9])(?:disk|disc|side)" + SEP + r"*(?:\d{1,2}|[a-h])\b(?:\s*of\s*\d+)?"),
    re.compile(r"(?<![a-z0-9])(?:disk|disc)\s+[a-h]\b"),
    re.compile(r"(?<=[\s_\-.])\d{1,2}\s*of\s*\d{1,2}\b"),
    re.compile(r"(?<=[\s_\-.])[ds]\d{1,2}\b"),
    re.compile(r"(?<=[\s_\-.])(?:front|back)\b"),
    re.compile(r"(?<![a-z0-9])(?:disk|disc|side)\s*$"),
]
TRAILING_NUMBER = re.compile(r"(?<=[a-z\s_\-.])(\d{1,2})([a-h])?$")
DASH_NUMBER = re.compile(r"\s-\s*\d{1,2}\s*$")
EXTENSION = re.compile(r"\.[a-z0-9]{1,4}$", re.I)
FLAGS = re.compile(r"\[[^\[\]]*]")
POSSESSIVE = re.compile(r"'s\b")
BRACKETED = re.compile(r"\([^()]*\)")
WORD = re.compile(r"[a-z]+|\d+")
TRIM = " ._-,"


def title(file_name):
    """The title of a disk as words: [the, bards, tale, 2, character]."""
    stem = EXTENSION.sub("", file_name.strip()).lower()
    # 'Jawbreaker ][' is Jawbreaker II, not Jawbreaker: a Roman ii, so a
    # trailing '2' isn't taken for a disk number.
    stem = stem.replace("][", " ii ")
    stem = FLAGS.sub(" ", stem)
    stem = POSSESSIVE.sub("s", stem)
    marked = False
    for marker in DISK_MARKERS:
        stripped = marker.sub(" ", stem)
        if stripped != stem:
            marked = True
        stem = stripped
    stem = BRACKETED.sub(" ", stem)
    if not marked:
        stem = DASH_NUMBER.sub(" ", stem)
    stem = stem.strip(TRIM)
    if not marked:
        m = TRAILING_NUMBER.search(stem)
        if m and VERSION_END.search(stem):
            m = None  # a version, "Gertrude's Puzzles 1.2", not disk 2
        if m:
            before = stem[:m.start()].strip(" ._-")
            if before:
                stem = before
    words = []
    for w in WORD.findall(stem):
        w = ROMAN.get(w, w)
        if w[0].isdigit():
            w = w.lstrip("0") or "0"
        words.append(w)
    return words


def same_game(a, b):
    if not a or not b:
        return False
    if a == b:
        return True
    if len(a) == len(b) and a[:-1] == b[:-1]:
        labels = DISK_LABELS if len(a) - 1 >= 2 else ROLE_LABELS
        return a[-1] in labels and b[-1] in labels
    short, long = (a, b) if len(a) < len(b) else (b, a)
    return len(long) == len(short) + 1 and long[:-1] == short and long[-1] in ROLE_LABELS


def work_prefix(file_name):
    """What a work disk is named after: 'Microzine 12 (4am crack) work
    disk.dsk' is 'microzine 12 (4am crack)'. None if it isn't a work disk."""
    stem = EXTENSION.sub("", file_name.strip()).lower()
    m = WORK_DISK.search(stem)
    return (stem[:m.start()].strip(TRIM) or None) if m else None


def is_work_of(work, disk):
    """Is `work` the work disk of `disk`? 4am names it after the crack, so
    the crack's name starts with the same words: 'Microzine 12 (4am crack)
    side A'. Exact text, unlike titles, so Microzine 1's doesn't take 12."""
    p = work_prefix(work)
    if p is None or work_prefix(disk) is not None:
        return False
    stem = EXTENSION.sub("", disk.strip()).lower()
    return stem.startswith(p) and (len(stem) == len(p) or not stem[len(p)].isalnum())
