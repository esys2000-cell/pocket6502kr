#!/usr/bin/env python3
"""Renders a hi-res page from direct_harness's memory dump as a PNG (green, no colour).

    hgr.py DUMP PAGE OUT.png      # PAGE 1 = $2000, 2 = $4000
"""
import sys
from PIL import Image

dump, page, out = sys.argv[1], int(sys.argv[2]), sys.argv[3]
mem = open(dump, 'rb').read()
base = 0x2000 * page
img = Image.new('RGB', (280, 192))
px = img.load()
for y in range(192):
    row = base + (y & 7) * 0x400 + ((y >> 3) & 7) * 0x80 + (y >> 6) * 0x28
    for col in range(40):
        b = mem[row + col]
        for bit in range(7):
            if b >> bit & 1:
                px[col * 7 + bit, y] = (80, 237, 120)
img.resize((560, 384), Image.NEAREST).save(out)
