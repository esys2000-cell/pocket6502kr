"""Numbered callouts on the help screenshots (docs/help.html).

Reads the plain shots in docs/screenshots (from tools/screenshots.bat) and
writes the -annotated copies next to them. Positions are in 1024-wide
preview coordinates, scaled to the shot's real width. The numbers follow the
order of the help's callout list under each picture, so a callout added or
removed there must be added or removed here too.

    python3 tools/annotate_help.py            # all
    python3 tools/annotate_help.py 20 24      # by file-name prefix
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

SHOTS = Path(__file__).resolve().parent.parent / "docs" / "screenshots"
GREEN = (80, 237, 120)
RED = (235, 80, 80)
FILL = (5, 5, 3)
FONT = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 54)
RADIUS = 50

# name: callouts (x, y[, colour]) in list order.
CALLOUTS = {
    # Left strip, Apple II display, right strip, toolbar, disk activity.
    "01-main-screen": [(190, 300), (380, 230), (925, 122), (175, 452), (755, 410)],
    # Drives, eject, padlock, Change Folder, Asimov Library, files, close.
    "03-disk-browser": [(20, 130), (500, 86), (370, 86), (213, 391), (213, 436), (640, 182), (988, 22, RED)],
    # Instructions (and HELP ›), model availability, buttons, ROM list.
    "09-rom-setup": [(193, 52), (230, 210), (230, 364), (786, 88)],
    # Picture, name and facts, buttons, disk rows (★ BOOT / ☆ BOOT, D1 / D2, MOVE TO TITLE), RENAME.
    "20-title-page": [(312, 230), (800, 70), (890, 146), (650, 402), (862, 34)],
    # The moved disk's row, its MOVE TO TITLE.
    "24-moved-disk": [(600, 371), (935, 422)],
    # Name, START A PROGRAM, PROGRAMS ON DISK.
    "26-compilation-page": [(825, 124), (945, 162), (980, 214)],
}


def annotate(name, marks):
    im = Image.open(SHOTS / f"{name}.jpg").convert("RGB")
    k = im.width / 1024
    d = ImageDraw.Draw(im)
    for i, (x, y, *colour) in enumerate(marks, start=1):
        c = colour[0] if colour else GREEN
        cx, cy = x * k, y * k
        d.ellipse((cx - RADIUS, cy - RADIUS, cx + RADIUS, cy + RADIUS), fill=FILL, outline=c, width=8)
        d.text((cx, cy), str(i), font=FONT, fill=c, anchor="mm")
    out = SHOTS / f"{name}-annotated.jpg"
    im.save(out, quality=88)
    print(f"wrote {out.name}")


if __name__ == "__main__":
    wanted = sys.argv[1:]
    for name, marks in CALLOUTS.items():
        if not wanted or any(name.startswith(w) for w in wanted):
            annotate(name, marks)
