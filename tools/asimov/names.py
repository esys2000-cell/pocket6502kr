"""Readable titles and disk labels from Asimov file names.

The app's ArchiveNames.kt with AsimovNaming's words is a Kotlin copy: keep
them the same (parity_fixture.py).
"""
import re

from matcher import title

TAG = re.compile(r"\(([^()]*)\)|\[([^\[\]]*)]")
SMALL_WORDS = {"a", "an", "and", "at", "by", "for", "from", "in", "of", "on", "or", "the", "to", "vs"}
ROMAN_WORDS = {"i", "ii", "iii", "iv", "v", "vi", "vii", "viii", "ix", "x", "xi", "xii"}
KEEP_UPPER = {"usa", "ii", "iii", "iv", "gs", "ufo", "dos", "3d", "rpg", "abc", "bc", "hero"}

LABEL_WORDS = {
    "boot": "Boot", "program": "Program", "prog": "Program", "player": "Player",
    "master": "Master", "character": "Character", "characters": "Characters",
    "char": "Character", "roster": "Roster", "scenario": "Scenario", "scen": "Scenario",
    "data": "Data", "save": "Save", "game": "Game", "play": "Play", "dungeon": "Dungeon",
    "dung": "Dungeon", "dun": "Dungeon", "town": "Town", "towne": "Towne",
    "castle": "Castle", "keep": "Keep", "dwelling": "Dwelling", "dwell": "Dwelling",
    "britannia": "Britannia", "brit": "Britannia", "br": "Britannia",
    "underworld": "Underworld", "under": "Underworld", "galaxy": "Galaxy",
    "galactic": "Galactic", "xtra": "Extra", "utilities": "Utilities", "utility": "Utility",
}

# Release noise Asimov adds to names; never part of a title.
NOISE = [
    r"\b(?:gs\s+)?prodos(?:\s+gs)?\b", r"\bdos\b(?=\s*$)", r"\b\d+k\s+file\b",
    r"\bsan\s+inc\s+pack\b", r"\b4am\s+pack\b", r"\bwork\s+disk\b",
    r"\b(?:clean\s+)?crack(?:ed)?\b(?:\s+by\s+.*)?$", r"\bcompatiboot\b",
    r"[_\s](?:hr|f|f_hr)$", r"\bdisk\s+image\b",
]
# Noise that comes after a disk number, not after the title.
SUFFIX_NOISE = [r"\b(?:clean\s+)?crack(?:ed)?\b(?:\s+by\s+.*)?$", r"[_\s](?:hr|f|f_hr)$"]


def split_camel(s):
    if " " in s.strip() or "_" in s or s.isupper() or s.islower():
        return s
    s = re.sub(r"(?<=[a-z])(?=[A-Z])", " ", s)
    s = re.sub(r"(?<=[A-Z])(?=[A-Z][a-z])", " ", s)
    return re.sub(r"(?<=[A-Za-z])(?=\d)", " ", s)


def display_title(file_name):
    """A readable title from one file name: 'The Bard's Tale I'."""
    stem = re.sub(r"\.[A-Za-z0-9]{1,4}$", "", file_name.strip())
    had_marker = bool(re.search(r"(?i)\b(?:disk|disc|side)\b|[_\s-][ds]\d", stem))
    stem = TAG.sub(" ", stem)
    stem = re.sub(r"(?i)[\s_-]+[sd]\d{1,2}$", " ", stem)                    # Foo-S1, foo_d2
    stem = split_camel(stem.strip())
    stem = re.sub(r"(?i)\b(?:disk|disc|side)[\s._-]*(?:\d{1,2}|[a-h])\b(?:\s*of\s*\d+)?", " ", stem)
    stem = re.sub(r"(?i)(?<=[\s_.-])\d{1,2}\s*of\s*\d{1,2}\b", " ", stem)
    stem = re.sub(r"(?i)(?<=[\s_.-])(?:front|back)\b", " ", stem)
    stem = re.sub(r"[_]+", " ", stem)
    # A trailing number is a disk number ('wings1'), but only if it's at the
    # end before the release noise goes: in 'ultima5 PRODOS' the 5 is the
    # title's, like the matcher says. Crack and _hr/_f tags come after the
    # disk number ('demonswinter1_cracked'), so they go first.
    if not had_marker:
        for n in SUFFIX_NOISE:
            stem = re.sub("(?i)" + n, " ", stem.strip(" ._-,"))
        stem = stem.strip(" ._-,")
        stem = re.sub(r"\s+-\s*\d{1,2}$", "", stem)
        stem = re.sub(r"(?<=[A-Za-z\s])[-.]?\d{1,2}[a-hA-H]?$", "", stem)
    for n in NOISE:
        stem = re.sub("(?i)" + n, " ", stem.strip(" ._-,"))
    stem = re.sub(r"(?i)\b(?:disk|disc|side)\s*$", " ", stem.strip(" ._-,"))
    stem = stem.strip(" ._-,")
    stem = re.sub(r"\s+", " ", stem).strip(" ._-,")
    words = stem.split(" ")
    if stem == stem.lower() or stem == stem.upper():
        out = []
        for i, w in enumerate(words):
            lw = w.lower()
            if lw in ROMAN_WORDS and i or lw in KEEP_UPPER and lw not in ROMAN_WORDS:
                out.append(w.upper())
            elif i and lw in SMALL_WORDS:
                out.append(lw)
            else:
                out.append(lw[:1].upper() + lw[1:])
        words = out
    return " ".join(words) or re.sub(r"\.[A-Za-z0-9]{1,4}$", "", file_name).replace("_", " ")


def pretty_folder(name):
    """'bards_tale_III' -> 'Bards Tale III'."""
    words = name.replace("-", " ").split("_")
    return " ".join(w.upper() if w.lower() in ROMAN_WORDS and i else
                    (w if i and w in SMALL_WORDS else w[:1].upper() + w[1:])
                    for i, w in enumerate(words))


def disk_label(file_name, base_words=()):
    """'Disk 2', 'Side B', 'Program'... for one disk of a set, or None."""
    low = re.sub(r"\.[a-z0-9]{1,4}$", "", file_name.lower())
    low_nt = TAG.sub(" ", low)
    m = re.search(r"\b(?:disk|disc)[\s._-]*(\d{1,2}|[a-h])\b(?:\s*of\s*\d+)?"
                  r"(?:[\s,._-]*(?:side[\s._-]*)?([a-h12]|front|back)\b)?", low)
    if m:
        d = m.group(1)
        lab = f"Disk {int(d) if d.isdigit() else d.upper()}"
        if m.group(2):
            s = m.group(2)
            lab += " " + (s.title() if len(s) > 1 else "Side " + s.upper())
        return lab
    m = re.search(r"\bside[\s._-]*([a-h]|\d{1,2})\b", low)
    if m:
        return f"Side {m.group(1).upper()}"
    m = re.search(r"(?<=[\s_.-])(front|back)\b", low_nt)
    if m:
        return m.group(1).title()
    m = re.search(r"(?<=[\s_.-])(\d{1,2})\s*of\s*\d{1,2}\b", low)
    if m:
        return f"Disk {int(m.group(1))}"
    m = re.search(r"[\s_-]([sd])(\d{1,2})$", low_nt.strip())
    if m:
        return ("Side " if m.group(1) == "s" else "Disk ") + str(int(m.group(2)))
    words = title(file_name)
    base = list(base_words)
    extra = words[len(base):] if base and list(words[:len(base)]) == base else words[-1:]
    for w in reversed(extra):
        if w in LABEL_WORDS:
            num = re.search(LABEL_WORDS_RE(w), low_nt)
            return LABEL_WORDS[w] + (f" {num.group(1).upper()}" if num and num.group(1) else "")
    # A trailing number is a disk number ('ultima5 2'), but not the end of a
    # version ('Rocky's Boots 4.0' is not disk 0).
    m = re.search(r"(?<!\d\.)(?<=[a-z\s_.-])(\d{1,2})([a-h])?$", low_nt.strip(" ._-,"))
    if m:
        return f"Disk {int(m.group(1))}" + (m.group(2).upper() if m.group(2) else "")
    m = re.search(r"(?<=[a-z\d][_-])([a-h])$", low_nt.strip(" ._-,"))
    if m:
        return f"Disk {m.group(1).upper()}"
    return None


def LABEL_WORDS_RE(w):
    return w + r"[\s_-]*(\d{1,2}|[ab](?![a-z]))?"
