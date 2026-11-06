"""Adds to overrides.json without touching its hand-kept layout: new lines go
at the end of their section, each game's entries on one line like the rest,
so a scripted fix only shows the lines it added.

    import overrides_io as io
    t = io.read()
    t = io.add(t, "labels", {"a.dsk": "Boot", "b.dsk": "Play"})   # one line
    t = io.add(t, "sets", [{"files": ["a.dsk", "b.dsk"]}])        # a line per item
    io.write(t)                                                   # checks it still parses
"""
import json
import re
from pathlib import Path

PATH = Path(__file__).with_name("overrides.json")


def _one(v):
    return json.dumps(v, ensure_ascii=False)


def read():
    return PATH.read_text()


def add(text, section, entries):
    """Lines for `entries` at the end of `section`: a dict is one line of
    "key": value pairs (one game), a list is a line per item. Block sections
    only ("folders", "sets", "labels", "titles", ...), not the one-line ones."""
    m = re.search(rf'^  "{section}": ([\[{{])\n', text, re.M)
    if not m:
        raise KeyError(f"no block section {section!r} in overrides.json")
    close = "\n  " + ("]" if m.group(1) == "[" else "}")
    end = text.index(close, m.end())
    if isinstance(entries, dict):
        lines = ["    " + ", ".join(f"{_one(k)}: {_one(v)}" for k, v in entries.items())]
    else:
        lines = [f"    {_one(x)}" for x in entries]
    return text[:end] + ",\n" + ",\n".join(lines) + text[end:]


def write(text):
    json.loads(text)
    PATH.write_text(text)
