"""Game ids and title keys, the same for both machines' catalogs.

A game's id is the app's key for it (LibraryEdits, bookmarks): it must stay
the same from build to build, so these rules only change on purpose.
"""
import re

ROMAN_NUM = {"ii": "2", "iii": "3", "iv": "4", "v": "5", "vi": "6", "vii": "7", "viii": "8", "ix": "9"}


def slug(text):
    """A game id from its title: 'The Bard's Tale II' -> 'the-bards-tale-ii'."""
    text = text.lower().replace("'", "").replace("&", " and ").replace("][", " ii ")
    return re.sub(r"[^a-z0-9]+", "-", text).strip("-")


def same_key(name):
    """Spelling-blind key: 'Beach-Head II' == 'Beachhead 2' == 'The Beachhead II'."""
    words = re.findall(r"[a-z0-9]+|\]\[", name.lower().replace("'", ""))
    words = [ROMAN_NUM.get(w, "2" if w == "][" else w) for w in words]
    if len(words) > 1 and words[0] == "the":
        words = words[1:]
    return "".join(words)
