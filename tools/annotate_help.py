"""Numbered callouts on the help screenshots (docs/help).

Reads the plain shots in docs/screenshots (from tools/screenshots.bat) and
writes the -annotated copies next to them. Each shot's callouts are in
tools/callouts/<shot>.json, one file per shot:

    {"callouts": [{"on": "CANCEL / SAVE", "at": [470, 27]},
                  {"on": "close", "at": [988, 22], "colour": "red"}]}

"on" says what the callout points at; "at" is its centre in 1024-wide
preview coordinates, scaled to the shot's real width. The numbers follow the
order of the help's callout list under the picture, so a callout added or
removed there is added or removed in the file too.

    python3 tools/annotate_help.py            # all
    python3 tools/annotate_help.py 20 24      # by file-name prefix
"""
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

TOOLS = Path(__file__).resolve().parent
SHOTS = TOOLS.parent / "docs" / "screenshots"
CALLOUT_FILES = TOOLS / "callouts"
GREEN = (80, 237, 120)
RED = (235, 80, 80)
COLOURS = {"green": GREEN, "red": RED}
FILL = (5, 5, 3)
FONT = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 54)
RADIUS = 50


def callouts():
    """Every shot's callouts, by shot name: (x, y, colour) in list order."""
    shots = {}
    for path in sorted(CALLOUT_FILES.glob("*.json")):
        marks = json.loads(path.read_text())["callouts"]
        shots[path.stem] = [(*m["at"], COLOURS[m.get("colour", "green")]) for m in marks]
    return shots


def annotate(name, marks):
    im = Image.open(SHOTS / f"{name}.jpg").convert("RGB")
    k = im.width / 1024
    d = ImageDraw.Draw(im)
    for i, (x, y, c) in enumerate(marks, start=1):
        cx, cy = x * k, y * k
        d.ellipse((cx - RADIUS, cy - RADIUS, cx + RADIUS, cy + RADIUS), fill=FILL, outline=c, width=8)
        d.text((cx, cy), str(i), font=FONT, fill=c, anchor="mm")
    out = SHOTS / f"{name}-annotated.jpg"
    im.save(out, quality=88)
    print(f"wrote {out.name}")


if __name__ == "__main__":
    wanted = sys.argv[1:]
    for name, marks in callouts().items():
        if not wanted or any(name.startswith(w) for w in wanted):
            annotate(name, marks)
