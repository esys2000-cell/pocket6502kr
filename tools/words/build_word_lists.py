#!/usr/bin/env python3
"""Build the English word list for INPUT -> WORDS.

The 50,000 commonest English words, ranked by English word frequency (pip package
`wordfreq`, needed at build time only). The data is wordfreq's, under CC BY-SA 4.0, with
the source credits its NOTICE.md asks for: kept in english-LICENSE.txt beside the list and
in the app's ABOUT (AboutOverlay.kt). Each word may carry kinds (verb, direction, noun...)
from a hand-written adventure list and, with --disks, from the parsers of scanned games
(Infocom's Z-machine dictionary in Infidel and Deadline, Sherwood Forest's word table).
Size measured in TEXT_INPUT_RESEARCH.md.

Usage:
  python3 tools/words/build_word_lists.py --disks /tmp/vocabscan
Writes android/shared/words/src/main/assets/word_lists/english.txt
"""
import argparse
import json
import re
import struct
from pathlib import Path

from wordfreq import top_n_list, zipf_frequency

OUT = Path(__file__).resolve().parents[2] / "android/shared/words/src/main/assets/word_lists"
ENGLISH = [w for w in top_n_list("en", 120000, wordlist="large")
           if re.fullmatch("[a-z]+", w) and zipf_frequency(w, "en") >= 1.8]

# ---------- Infocom (Z-machine v3) ----------
A0 = "abcdefghijklmnopqrstuvwxyz"
A2 = " \n0123456789.,!?_#'\"/\\-:()"
# DOS 3.3 skew: story page within a track -> sector in the .dsk file.
ORDER = [0, 13, 11, 9, 7, 5, 3, 1, 14, 12, 10, 8, 6, 4, 2, 15]


def zdecode(words):
    zc = []
    for w in words:
        zc += [(w >> 10) & 31, (w >> 5) & 31, w & 31]
    out, shift, i = "", 0, 0
    while i < len(zc):
        c = zc[i]
        if c == 0:
            out += " "
        elif c in (4, 5):
            shift = c
            i += 1
            continue
        elif c in (1, 2, 3):
            i += 2
            shift = 0
            continue
        elif shift == 5:
            if c == 6 and i + 2 < len(zc):
                out += chr((zc[i + 1] << 5) | zc[i + 2])
                i += 3
                shift = 0
                continue
            out += A2[c - 6]
        else:
            out += A0[c - 6]
        shift = 0
        i += 1
    return out


def infocom(path):
    raw = Path(path).read_bytes()
    story = b"".join(raw[t * 4096 + ORDER[p] * 256:][:256] for t in range(3, 35) for p in range(16))
    d, = struct.unpack(">H", story[8:10])
    p = d + 1 + story[d]
    elen = story[p]
    n, = struct.unpack(">H", story[p + 1:p + 3])
    p += 3
    words = []
    for k in range(n):
        e = story[p + k * elen:p + (k + 1) * elen]
        flags = e[4]
        kinds = "".join(k for bit, k in ((0x40, "v"), (0x10, "d"), (0x80, "n"), (0x20, "a"), (0x08, "p")) if flags & bit)
        words.append((zdecode(struct.unpack(">HH", e[:4])), kinds or "o"))
    return words, 6


# ---------- Sherwood Forest ----------
SHERWOOD_KIND = {1: "v", 2: "d", 3: "v", 4: "n", 5: "n"}


def sherwood(path):
    d = Path(path).read_bytes()
    words = []
    for o in range(0x5200, 0x5C00, 8):
        r = d[o:o + 8]
        if all((b & 0x80) and (65 <= (b & 0x7F) <= 90 or b == 0xA0) for b in r[:5]) and 1 <= r[5] <= 5:
            words.append((bytes(b & 0x7F for b in r[:5]).decode().strip().lower(), SHERWOOD_KIND[r[5]]))
    return words, 5


# ---------- General (games we have not scanned) ----------
GENERAL = {
    "v": """look examine read take get drop put open close unlock lock push pull turn move lift
            climb enter exit go walk run give show ask tell talk say yell throw attack kill hit
            break cut dig fill pour eat drink wear remove light burn search touch smell listen
            wait sleep wake jump swim cross follow buy sell use inventory score save restore
            restart quit help hint again yes no tie untie wave rub shake knock play ring
            fix insert pick press kick shoot fire load""",
    "d": "north south east west northeast northwest southeast southwest up down in out n s e w ne nw se sw u d",
    "n": """door key lamp lantern sword knife rope box bag chest bottle water food bread coin
            gold money book note paper letter map sign table chair bed window wall floor stairs
            tree rock stone cave tunnel room house boat ship river lake sea bridge road path
            gate fence hole ladder torch candle match matches axe shovel ring jewel treasure
            all everything it them me myself man woman guard king wizard dragon troll dog cat
            bird horse ground""",
    "a": "red blue green black white gold silver small large big old brass wooden iron glass",
    "p": "at to with from into onto on under behind over through about off",
}


INFLECTIONS = ("ed", "ing", "er", "ers", "s", "ion", "ions", "ly", "sis")
# Hand fixes where word frequency picks the wrong word.
OVERRIDES = {"destr": "destroy", "disca": "discard", "glasse": "glasses", "berrie": "berries",
             "chande": "chandelier", "sarcop": "sarcophagus", "dracul": "dracula",
             # Real words, but in these games the parser means INVENTORY.
             "invent": "inventory", "inven": "inventory"}
# Verbs also skip noun/adjective endings: lubric -> lubricate (not lubricant).
NOT_VERB = INFLECTIONS + ("ant", "ist", "ism", "ive", "able", "ible", "ent", "ary", "ment", "ure")


def complete(token, cut, kinds):
    """The parser reads only `cut` letters: show a full English word it reads the same way.

    Prefers the plain form ("destro" -> destroy, not destroyed) by skipping candidates whose
    ending lies wholly in the added letters; "ceilin" -> ceiling still works (the -ing overlaps).
    Verbs take the shortest plain form (submer -> submerge). No plain form: keep the cut word.
    """
    if token in OVERRIDES:
        return OVERRIDES[token]
    if len(token) < cut or zipf_frequency(token, "en") >= 2.5:
        return token
    endings = NOT_VERB if "v" in kinds else INFLECTIONS
    plain = [w for w in ENGLISH if len(w) > cut and w.startswith(token)
             and not any(w.endswith(s) and len(w) - len(s) >= len(token) for s in endings)]
    if not plain:
        return token
    return min(plain, key=len) if "v" in kinds else plain[0]


ENGLISH_SIZE = 50000
# Not worth suggesting first: the parser skips them, or nobody types them.
OTHER = {"the", "a", "an", "of", "and"}


def build_english(disks):
    """One list for every game: the 50,000 commonest English words (letters only).

    Kinds come from the hand-written adventure words, plus what the scanned games' parsers
    say a word is (verb, noun...), so verbs lead a command and nouns follow. No game-only
    words are added: those come from the Apple's screen while playing (WordsInput).
    Format, one word per line, commonest first: word<TAB>zipf<TAB>kinds
    """
    kinds = {}
    for k, text in GENERAL.items():
        for w in text.split():
            kinds[w] = kinds.get(w, "") + k
    if disks:
        for words, cut in (infocom(disks / "infidel.dsk"), infocom(disks / "deadline.dsk"),
                           sherwood(disks / "sherwood_forest.dsk")):
            for token, k in words:
                if re.fullmatch("[a-z]+", token) and k != "o":
                    w = complete(token, cut, k)
                    kinds[w] = kinds.get(w, "") + k
    for w in OTHER:
        kinds[w] = "o"
    # Single letters only as words (a, I) or directions (n, s, e, w, u, d).
    rows = [w for w in top_n_list("en", ENGLISH_SIZE * 2, wordlist="large")
            if re.fullmatch("[a-z]+", w) and (len(w) > 1 or w in "ai" or w in kinds)]
    rows = rows[:ENGLISH_SIZE]
    have = set(rows)
    # A hand-written adventure word too rare for the cut still goes in (northeast, sw...).
    rows += sorted(w for w in kinds if w not in have and re.fullmatch("[a-z]+", w) and w in GENERAL_WORDS)
    OUT.mkdir(parents=True, exist_ok=True)
    for old in OUT.glob("*.json"):
        old.unlink()
    lines = [f"{w}\t{zipf_frequency(w, 'en'):.2f}\t{''.join(dict.fromkeys(kinds.get(w, '')))}" for w in rows]
    (OUT / "english.txt").write_text("\n".join(lines) + "\n")
    print(f"english.txt {len(lines)} words, {sum(1 for w in rows if kinds.get(w))} with kinds")


GENERAL_WORDS = {w for text in GENERAL.values() for w in text.split()}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--disks", help="folder with infidel.dsk, deadline.dsk, sherwood_forest.dsk (word kinds)")
    disks = ap.parse_args().disks
    build_english(Path(disks) if disks else None)


if __name__ == "__main__":
    main()
