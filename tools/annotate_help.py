"""Numbered callouts on the help screenshots (docs/help).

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
    # Drives, eject, padlock, Change Folder, the online libraries, files, close.
    "03-disk-browser": [(20, 130), (500, 86), (370, 86), (213, 346), (213, 413), (640, 182), (988, 22, RED)],
    # Drives, Change Folder, the online libraries, top bar, title cards.
    "03-library-grid": [(268, 135), (250, 346), (250, 413), (600, 34), (661, 262)],
    # CANCEL / SAVE, message line, ADD, left strip, right strip.
    "06-custom-editor": [(470, 27), (395, 114), (520, 150), (100, 260), (985, 445)],
    # Instructions (and HELP ›), a machine's models, buttons, ROM list.
    "09-rom-setup": [(193, 52), (940, 67), (176, 377), (760, 193)],
    # Keyboard tabs, compatibility line, the list, SHARE / IMPORT, FIND.
    "11-profiles": [(612, 85), (262, 120), (760, 230), (885, 395), (920, 39)],
    # Picture, name and facts, buttons, disk rows (★ BOOT / ☆ BOOT, D1 / D2, MOVE TO TITLE), RENAME.
    "20-title-page": [(312, 230), (800, 70), (890, 146), (650, 402), (862, 34)],
    # New title, the other titles.
    "22-move-to-title": [(690, 97), (690, 147)],
    # The moved disk's row, its MOVE TO TITLE.
    "24-moved-disk": [(600, 350), (935, 400)],
    # Put back, New title.
    "25-put-back": [(748, 97), (748, 147)],
    # Name, START A PROGRAM, PROGRAMS ON DISK.
    "26-compilation-page": [(825, 124), (945, 162), (980, 214)],
    # ON THE DISK, ON THE CARD, the icons' line, a program's icon, Add a program, SAVE / CANCEL.
    "27-programs-on-disk": [(415, 45), (640, 40), (878, 71), (521, 330), (800, 400), (845, 441)],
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
