"""Which of MAME's software entries (mame_lists.json) are which catalog game.

By title, as the catalog's games have no other tie to MAME's: MAME's title
without its notes in brackets ("(4am crack)", "(800K 3.5\")", "(version
1.1)"), compared spelling-blind by game_ids.same_key, as the builder compares
its own titles. A title MAME gives a subtitle ("Pitfall II: Lost Caverns")
also matches a game named without it, when no game has the whole title.

Compilations are left out: a disk of several games has no one game's needs.
"""
import re
import sys
from collections import defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent.parent))  # the name rules both machines' catalogs share

from game_ids import same_key  # noqa: E402


def keys(mame_title):
    """The keys an entry can match by: its whole title's, then its title's before a colon."""
    bare = re.sub(r"\s*\([^()]*\)", "", mame_title).strip()
    whole = same_key(bare)
    short = same_key(bare.split(":", 1)[0]) if ":" in bare else None
    return whole, short


def entries_by_game(games, software):
    """{game id: [MAME entries]} for each catalog game MAME has, compilations left out."""
    by_key = {}
    for gid, game in games.items():
        if not game.get("contains"):
            by_key.setdefault(same_key(game["title"]), gid)
    matched = defaultdict(list)
    for entry in software:
        whole, short = keys(entry["title"])
        gid = by_key.get(whole) or (by_key.get(short) if short else None)
        if gid:
            matched[gid].append(entry)
    return dict(matched)
