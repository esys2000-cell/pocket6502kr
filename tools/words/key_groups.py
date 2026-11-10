#!/usr/bin/env python3
"""How many taps does a grouping of letters onto big keys cost? (INPUT -> WORDS experiment)

A word costs k + 1 taps: k letter taps until it is among the bar's 3 words, then one tap
(SPACE or the bar). Words rank as in Predictor: English score (zipf), +1.5 when exactly k
letters long. Grammar bonuses and screen/your words are left out (they depend on the line
and the game). A word never in the bar costs its length + 3 (NEXT / held keys, a guess).
Words count by how often they're used (10^zipf). Reports:
  taps/char    taps per character, the space after each word counted (a keyboard: 1.000)
  SPACE right  how often the word you mean is first after all its letters

Results (Nov 2026, the 50,000-word list):
  8 keys ABC DEF GHI JKL MNO PQRS TUV WXYZ (now)    0.712  94.5%
  8 keys best A-Z    AB CDE FGH IJKL MNO PQRS T UVWXYZ    0.706  95.3%
  8 keys any order (538 tries, 5 min)                 0.694  95.2%
  6 keys best A-Z    ABCD EFGH IJKLM NOP QRS TUVWXYZ      0.752  90.9%
  6 keys even A-Z    ABCD EFGH IJKLM NOPQ RSTU VWXYZ      0.762  88.8%
  4 keys even A-Z    ABCDEF GHIJKLM NOPQRS TUVWXYZ        0.859  77.8%
So the phone keypad is within ~2.5% of the best 8; fewer keys guess wrong far more often.

Usage:
  python3 tools/words/key_groups.py                       # the layouts above, no search
  python3 tools/words/key_groups.py ABCD EFGH IJKLM NOPQ RSTU VWXYZ   # one layout
  python3 tools/words/key_groups.py --best-az 6           # best A-Z split into 6 keys
  python3 tools/words/key_groups.py --best-any 300        # best 8 in any order, 300 s
"""
import argparse
import random
import time
from collections import defaultdict
from pathlib import Path

LIST = Path(__file__).resolve().parents[2] / "android/shared/words/src/main/assets/word_lists/english.txt"
A = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
PHONE = ["ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ"]
BAR = 3
EXACT_BONUS = 1.5
NEVER_EXTRA = 3

LAYOUTS = {
    "8 keys, now (phone keypad)": PHONE,
    "8 keys, best A-Z": ["AB", "CDE", "FGH", "IJKL", "MNO", "PQRS", "T", "UVWXYZ"],
    "8 keys, best any order": ["BCU", "EMW", "IJN", "LQTV", "AGZ", "FKRY", "HSX", "DOP"],
    "6 keys, best A-Z": ["ABCD", "EFGH", "IJKLM", "NOP", "QRS", "TUVWXYZ"],
    "6 keys, even A-Z": ["ABCD", "EFGH", "IJKLM", "NOPQ", "RSTU", "VWXYZ"],
    "4 keys, even A-Z": ["ABCDEF", "GHIJKLM", "NOPQRS", "TUVWXYZ"],
}


def load(path):
    words = []
    for line in open(path, encoding="utf-8"):
        p = line.rstrip("\n").split("\t")
        if len(p) >= 2 and p[0].isascii() and p[0].isalpha():
            words.append((p[0].lower(), float(p[1])))
    return words


class Scorer:
    def __init__(self, words):
        self.words = words
        self.weight = [10 ** s for _, s in words]
        self.chars = sum(w * (len(t) + 1) for (t, _), w in zip(words, self.weight))

    def cost(self, groups):
        """(taps per character, share where SPACE is right) for [groups] of letters."""
        key = {c: i for i, g in enumerate(groups) for c in g.lower()}
        codes = [tuple(key[c] for c in t) for t, _ in self.words]
        top = defaultdict(list)   # key code prefix -> the bar's best [(rank, word index)]
        for i, ((_, s), code) in enumerate(zip(self.words, codes)):
            for k in range(1, len(code) + 1):
                r = s + (EXACT_BONUS if len(code) == k else 0)
                b = top[code[:k]]
                if len(b) < BAR:
                    b.append((r, i))
                elif r > b[-1][0]:
                    b[-1] = (r, i)
                else:
                    continue
                b.sort(reverse=True)
        taps = first = 0.0
        for i, ((t, _), code) in enumerate(zip(self.words, codes)):
            c = len(t) + NEVER_EXTRA
            for k in range(1, len(code) + 1):
                if any(j == i for _, j in top[code[:k]]):
                    c = k + 1
                    break
            if top[code][0][1] == i:
                first += self.weight[i]
            taps += self.weight[i] * c
        return taps / self.chars, first / sum(self.weight)

    def show(self, name, groups):
        kspc, first = self.cost(groups)
        print(f"{name:30} {' '.join(groups):40} taps/char {kspc:.3f}  SPACE right {first:6.1%}")


def best_az(scorer, keys):
    """Start from an even split; move each boundary a letter while it helps."""
    b = [round(26 * (i + 1) / keys) for i in range(keys - 1)]
    split = lambda b: [A[x:y] for x, y in zip([0] + b, b + [26])]
    best = scorer.cost(split(b))[0]
    better = True
    while better:
        better = False
        for i in range(len(b)):
            for d in (-1, 1):
                nb = b.copy()
                nb[i] += d
                lo = nb[i - 1] if i else 0
                hi = nb[i + 1] if i < len(b) - 1 else 26
                if lo < nb[i] < hi:
                    c = scorer.cost(split(nb))[0]
                    if c < best - 1e-6:
                        best, b, better = c, nb, True
    return split(b)


def best_any(scorer, seconds, seed=1):
    """From the phone keypad: move or swap random letters while it helps, for [seconds]."""
    random.seed(seed)
    g = [list(x) for x in PHONE]
    best = scorer.cost(["".join(x) for x in g])[0]
    deadline, tries = time.time() + seconds, 0
    while time.time() < deadline:
        tries += 1
        n = [x.copy() for x in g]
        a, z = random.sample(range(len(n)), 2)
        if random.random() < 0.5 and len(n[a]) > 2:
            n[z].append(n[a].pop(random.randrange(len(n[a]))))
        else:
            i, j = random.randrange(len(n[a])), random.randrange(len(n[z]))
            n[a][i], n[z][j] = n[z][j], n[a][i]
        c = scorer.cost(["".join(x) for x in n])[0]
        if c < best - 1e-6:
            best, g = c, n
    return ["".join(sorted(x)) for x in g], tries


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("groups", nargs="*", help="one layout, e.g. ABC DEF ... (all 26 letters)")
    ap.add_argument("--best-az", type=int, metavar="KEYS", help="best A-Z split into KEYS keys")
    ap.add_argument("--best-any", type=float, metavar="SECONDS", help="best 8 keys in any order")
    ap.add_argument("--list", type=Path, default=LIST, help="word list (word<TAB>zipf<TAB>kinds)")
    args = ap.parse_args()
    scorer = Scorer(load(args.list))
    if args.groups:
        if sorted("".join(args.groups).upper()) != list(A):
            ap.error("the groups must hold each letter A-Z exactly once")
        scorer.show("yours", [g.upper() for g in args.groups])
    elif args.best_az:
        scorer.show(f"{args.best_az} keys, best A-Z", best_az(scorer, args.best_az))
    elif args.best_any:
        groups, tries = best_any(scorer, args.best_any)
        scorer.show(f"8 keys, any order ({tries} tries)", groups)
    else:
        for name, groups in LAYOUTS.items():
            scorer.show(name, groups)


if __name__ == "__main__":
    main()
