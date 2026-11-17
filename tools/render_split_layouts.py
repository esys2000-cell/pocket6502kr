#!/usr/bin/env python3
"""SPLIT as tools/pocket6502_joint_optimizer.py would lay it out, drawn over the help's SPLIT shot.

Each 3x5 result's letters are painted over docs/screenshots/04-split-mode.jpg in
the app's font. CTRL, ESC, SHIFT and CAPS take the cells the result leaves free,
in that order. Writes split-current.jpg, one split-PROFILE.jpg each, and
split-compare.jpg with them all.

    python3 tools/pocket6502_joint_optimizer.py --geometry 3x5 --output split.json
    python3 tools/render_split_layouts.py split.json out/
"""
import argparse, json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

REPO = Path(__file__).resolve().parent.parent
SHOT = REPO / 'docs/screenshots/04-split-mode.jpg'
FONT = REPO / 'android/apps/pocket6502/src/main/res/font/phosphor_ii.ttf'
# The shot's letter cells, in its pixels: columns per strip, then rows.
COLUMNS = {'left': [(17, 146), (164, 292), (310, 438)], 'right': [(1900, 2029), (2047, 2175), (2193, 2321)]}
ROWS = [(17, 173), (191, 346), (364, 519), (537, 692), (710, 865)]
SPECIALS = {'CTRL': ('left', 4, 1), 'ESC': ('left', 4, 2), 'SHIFT': ('right', 4, 1), 'CAPS': ('right', 4, 2)}
TITLE_BAR = (470, 20, 1700, 100)
KEY_INSET = 14


def cell(strip, row, col):
    (x0, x1), (y0, y1) = COLUMNS[strip][col], ROWS[row]
    return x0, y0, x1 + 1, y1 + 1


class Painter:
    def __init__(self):
        self.shot = Image.open(SHOT).convert('RGB')
        a = self.shot.crop(cell('left', 0, 0))
        self.glyph = sorted(a.get_flattened_data() if hasattr(a, 'get_flattened_data') else a.getdata(), key=sum)[-40]
        self.fill = a.getpixel((a.width // 2, KEY_INSET - 2))
        self.letters = ImageFont.truetype(str(FONT), 64)
        self.titles = ImageFont.truetype(str(FONT), 44)
        self.specials = {name: self.shot.crop(cell(*at)) for name, at in SPECIALS.items()}

    def key(self, letter):
        k = self.shot.crop(cell('left', 0, 0))
        d = ImageDraw.Draw(k)
        d.rectangle((KEY_INSET, KEY_INSET, k.width - KEY_INSET - 1, k.height - KEY_INSET - 1), fill=self.fill)
        d.text((k.width / 2, k.height / 2), letter, font=self.letters, fill=self.glyph, anchor='mm')
        return k

    def titled(self, im, title):
        d = ImageDraw.Draw(im)
        d.rectangle(TITLE_BAR, fill=(0, 0, 0))
        d.text(((TITLE_BAR[0] + TITLE_BAR[2]) / 2, (TITLE_BAR[1] + TITLE_BAR[3]) / 2), title, font=self.titles, fill=self.glyph, anchor='mm')
        return im

    def layout(self, result):
        im = self.shot.copy()
        free = []
        for strip in ('left', 'right'):
            for r, line in enumerate(result[strip]):
                for c, letter in enumerate(line.split()):
                    if letter == '.': free.append((strip, r, c))
                    else: im.paste(self.key(letter), cell(strip, r, c)[:2])
        for name, at in zip(SPECIALS, free):
            im.paste(self.specials[name], cell(*at)[:2])
        return self.titled(im, f"{result['profile'].upper()} (optimizer)")


def main():
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument('results', type=Path, help="the optimizer's JSON")
    p.add_argument('out', type=Path, help='folder for the pictures')
    a = p.parse_args()
    results = [r for r in json.loads(a.results.read_text())['results'] if (r['rows'], r['cols']) == (5, 3)]
    if not results: raise SystemExit('No 3x5 results: run the optimizer with --geometry 3x5')
    a.out.mkdir(parents=True, exist_ok=True)
    painter = Painter()
    pictures = [('current', painter.titled(painter.shot.copy(), 'CURRENT (A-M | N-Z)'))]
    pictures += [(r['profile'], painter.layout(r)) for r in results]
    for name, im in pictures:
        im.save(a.out / f'split-{name}.jpg', quality=90)
    w, h = pictures[0][1].width // 2, pictures[0][1].height // 2
    compare = Image.new('RGB', (2 * w + 10, ((len(pictures) + 1) // 2) * (h + 10)), (40, 40, 40))
    for i, (_, im) in enumerate(pictures):
        compare.paste(im.resize((w, h)), ((i % 2) * (w + 10), (i // 2) * (h + 10)))
    compare.save(a.out / 'split-compare.jpg', quality=88)
    print('wrote', ', '.join(f'split-{n}.jpg' for n, _ in pictures), 'and split-compare.jpg to', a.out)


if __name__ == '__main__':
    main()
