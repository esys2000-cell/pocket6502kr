"""Lists the machines each Apple II disk runs on, from MAME's software lists.

    python3 tools/asimov/appleii/mame_lists.py

Reads   MAME's hash/apple2_flop_orig.xml (original disks) and
        hash/apple2_flop_clcracked.xml (clean cracks, mostly 4am's), at the
        release in TAG (CC0-1.0, like all of MAME's software lists)
Writes  mame_lists.json   {"source", "software": [{"list", "name", "title",
                          "machines", "usage"?}]}, one entry a MAME software,
                          in the lists' order

A raw copy of MAME's data, like the Asimov crawl: models.py turns it into the
catalog's models. `machines` is MAME's "compatibility" as it writes it:
A2 (the II), A2P (II Plus), A2E (original IIe), A2EE (enhanced IIe), A2C
(IIc), A2GS (IIgs). `usage` is MAME's sentence on what it needs ("Requires
a 128K Apple //e or later."). A software MAME gives no compatibility is left
out: it says nothing about machines.

Change TAG on purpose, and rebuild the catalog after. Last run: mame0289
(2026-07-30), 4,628 entries.
"""
import json
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

HERE = Path(__file__).parent
TAG = "mame0289"
LISTS = ("apple2_flop_orig", "apple2_flop_clcracked")
OUT = HERE / "mame_lists.json"


def url(name):
    return f"https://raw.githubusercontent.com/mamedev/mame/{TAG}/hash/{name}.xml"


def entries(list_name, xml_text):
    """Each software of one list that says what it runs on."""
    out = []
    for software in ET.fromstring(xml_text).iter("software"):
        shared = {f.get("name"): f.get("value") for f in software.findall("sharedfeat")}
        info = {i.get("name"): i.get("value") for i in software.findall("info")}
        if not shared.get("compatibility"):
            continue
        entry = {
            "list": list_name,
            "name": software.get("name"),
            "title": software.findtext("description"),
            "machines": [m.strip() for m in shared["compatibility"].split(",") if m.strip()],
        }
        if info.get("usage"):
            entry["usage"] = info["usage"]
        out.append(entry)
    return out


if __name__ == "__main__":
    software = []
    for name in LISTS:
        text = urllib.request.urlopen(url(name), timeout=60).read().decode("utf-8")
        software += entries(name, text)
    source = f"mamedev/mame {TAG} hash/{{{','.join(LISTS)}}}.xml"
    # One software a line: a new MAME release's changes read as lines in a diff.
    lines = ",\n".join(json.dumps(e, ensure_ascii=False) for e in software)
    OUT.write_text(f'{{"source": {json.dumps(source)},\n"software": [\n{lines}\n]}}\n')
    print(len(software), "entries ->", OUT)
