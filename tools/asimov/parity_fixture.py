#!/usr/bin/env python3
"""Writes the matcher parity fixture: what the Python rules say about every
disk name in both catalogs (Apple II and IIgs), for the Kotlin copy to be checked against
(MatcherParityTest). The two must agree: the catalog is built with these
rules, and the app uses the Kotlin ones for disks the catalog doesn't know.

    python3 tools/asimov/parity_fixture.py           # rewrite the fixture
    python3 tools/asimov/parity_fixture.py --check   # fail if it's out of date

Covered: matcher.title, matcher.same_game (for every pair of titles that
share a first word: the pairs that can match), matcher.work_prefix (which,
with the text test in is_work_of, pairs work disks), names.display_title and
names.disk_label.
"""
import json
import os
import sys
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import matcher  # noqa: E402
import names  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(HERE))
CATALOGS = [os.path.join(ROOT, "android/families/apple/src/main/assets", a) for a in ("disk_catalog.json", "iigs_catalog.json")]
FIXTURE = os.path.join(ROOT, "android/families/apple/src/test/resources/matcher_parity.json")


def build():
    disk_names = []
    for catalog in CATALOGS:
        with open(catalog, encoding="utf-8") as f:
            disk_names += json.load(f)["disks"]
    disk_names = sorted(disk_names)
    titles = [matcher.title(n) for n in disk_names]
    by_first = defaultdict(list)
    for i, t in enumerate(titles):
        if t:
            by_first[t[0]].append(i)
    same = []
    for members in by_first.values():
        for x, i in enumerate(members):
            for j in members[:x]:
                if matcher.same_game(titles[i], titles[j]):
                    same.append([j, i])
    return {
        "about": "Made by tools/asimov/parity_fixture.py; checked by MatcherParityTest. Don't edit.",
        "names": disk_names,
        "titles": [" ".join(t) for t in titles],
        "displayTitles": [names.display_title(n) for n in disk_names],
        "diskLabels": [names.disk_label(n) for n in disk_names],
        "workPrefixes": [matcher.work_prefix(n) for n in disk_names],
        "sameGamePairs": sorted(same),
    }


def text(data):
    return json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n"


def FIXTURE_TEXT():
    """The fixture as written, or None if there isn't one."""
    try:
        with open(FIXTURE, encoding="utf-8") as f:
            return f.read()
    except FileNotFoundError:
        return None


def main():
    new = text(build())
    if "--check" in sys.argv:
        if FIXTURE_TEXT() != new:
            print("matcher_parity.json is out of date: run tools/asimov/parity_fixture.py")
            return 1
        print("matcher parity fixture: up to date")
        return 0
    os.makedirs(os.path.dirname(FIXTURE), exist_ok=True)
    with open(FIXTURE, "w", encoding="utf-8") as f:
        f.write(new)
    data = json.loads(new)
    print(f"wrote {FIXTURE}: {len(data['names'])} names, {len(data['sameGamePairs'])} same-game pairs")
    return 0


if __name__ == "__main__":
    sys.exit(main())
