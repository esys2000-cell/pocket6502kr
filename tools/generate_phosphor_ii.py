#!/usr/bin/env python3
"""Generate the original Pocket6502 Phosphor II keycap font and preview."""

from pathlib import Path

from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen
from PIL import Image, ImageDraw, ImageFont


ROOT = Path(__file__).resolve().parents[1]
OUTPUT_DIR = ROOT / "mockups" / "fonts"
FONT_PATH = OUTPUT_DIR / "PhosphorII-Regular.ttf"
PREVIEW_PATH = OUTPUT_DIR / "PhosphorII-preview.png"
ANDROID_FONT_PATH = ROOT / "android" / "apps" / "pocket6502" / "src" / "main" / "res" / "font" / "phosphor_ii.ttf"

PATTERNS = {
    "A": ("01110", "10001", "10001", "11111", "10001", "10001", "10001"),
    "B": ("11110", "10001", "10001", "11110", "10001", "10001", "11110"),
    "C": ("01111", "10000", "10000", "10000", "10000", "10000", "01111"),
    "D": ("11110", "10001", "10001", "10001", "10001", "10001", "11110"),
    "E": ("11111", "10000", "10000", "11110", "10000", "10000", "11111"),
    "F": ("11111", "10000", "10000", "11110", "10000", "10000", "10000"),
    "G": ("01111", "10000", "10000", "10111", "10001", "10001", "01111"),
    "H": ("10001", "10001", "10001", "11111", "10001", "10001", "10001"),
    "I": ("11111", "00100", "00100", "00100", "00100", "00100", "11111"),
    "J": ("00111", "00010", "00010", "00010", "10010", "10010", "01100"),
    "K": ("10001", "10010", "10100", "11000", "10100", "10010", "10001"),
    "L": ("10000", "10000", "10000", "10000", "10000", "10000", "11111"),
    "M": ("10001", "11011", "10101", "10101", "10001", "10001", "10001"),
    "N": ("10001", "11001", "10101", "10011", "10001", "10001", "10001"),
    "O": ("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
    "P": ("11110", "10001", "10001", "11110", "10000", "10000", "10000"),
    "Q": ("01110", "10001", "10001", "10001", "10101", "10010", "01101"),
    "R": ("11110", "10001", "10001", "11110", "10100", "10010", "10001"),
    "S": ("01111", "10000", "10000", "01110", "00001", "00001", "11110"),
    "T": ("11111", "00100", "00100", "00100", "00100", "00100", "00100"),
    "U": ("10001", "10001", "10001", "10001", "10001", "10001", "01110"),
    "V": ("10001", "10001", "10001", "10001", "10001", "01010", "00100"),
    "W": ("10001", "10001", "10001", "10101", "10101", "10101", "01010"),
    "X": ("10001", "10001", "01010", "00100", "01010", "10001", "10001"),
    "Y": ("10001", "10001", "01010", "00100", "00100", "00100", "00100"),
    "Z": ("11111", "00001", "00010", "00100", "01000", "10000", "11111"),
    "a": ("00000", "00000", "01110", "00001", "01111", "10001", "01111"),
    "b": ("10000", "10000", "10110", "11001", "10001", "10001", "11110"),
    "c": ("00000", "00000", "01111", "10000", "10000", "10000", "01111"),
    "d": ("00001", "00001", "01101", "10011", "10001", "10001", "01111"),
    "e": ("00000", "00000", "01110", "10001", "11111", "10000", "01111"),
    "f": ("00110", "01001", "01000", "11100", "01000", "01000", "01000"),
    "g": ("00000", "00000", "01111", "10001", "01111", "00001", "00001", "01110"),
    "h": ("10000", "10000", "10110", "11001", "10001", "10001", "10001"),
    "i": ("00100", "00000", "01100", "00100", "00100", "00100", "01110"),
    "j": ("00010", "00000", "00110", "00010", "00010", "00010", "10010", "01100"),
    "k": ("10000", "10000", "10010", "10100", "11000", "10100", "10010"),
    "l": ("01100", "00100", "00100", "00100", "00100", "00100", "01110"),
    "m": ("00000", "00000", "11010", "10101", "10101", "10101", "10101"),
    "n": ("00000", "00000", "10110", "11001", "10001", "10001", "10001"),
    "o": ("00000", "00000", "01110", "10001", "10001", "10001", "01110"),
    "p": ("00000", "00000", "11110", "10001", "11110", "10000", "10000", "10000"),
    "q": ("00000", "00000", "01111", "10001", "01111", "00001", "00001", "00001"),
    "r": ("00000", "00000", "10110", "11001", "10000", "10000", "10000"),
    "s": ("00000", "00000", "01111", "10000", "01110", "00001", "11110"),
    "t": ("01000", "01000", "11100", "01000", "01000", "01001", "00110"),
    "u": ("00000", "00000", "10001", "10001", "10001", "10011", "01101"),
    "v": ("00000", "00000", "10001", "10001", "10001", "01010", "00100"),
    "w": ("00000", "00000", "10001", "10001", "10101", "10101", "01010"),
    "x": ("00000", "00000", "10001", "01010", "00100", "01010", "10001"),
    "y": ("00000", "00000", "10001", "10001", "01111", "00001", "00001", "01110"),
    "z": ("00000", "00000", "11111", "00010", "00100", "01000", "11111"),
    "0": ("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    "1": ("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    "2": ("01110", "10001", "00001", "00010", "00100", "01000", "11111"),
    "3": ("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    "4": ("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    "5": ("11111", "10000", "10000", "11110", "00001", "00001", "11110"),
    "6": ("01110", "10000", "10000", "11110", "10001", "10001", "01110"),
    "7": ("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    "8": ("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    "9": ("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
    "-": ("00000", "00000", "00000", "11111", "00000", "00000", "00000"),
    "+": ("00000", "00100", "00100", "11111", "00100", "00100", "00000"),
    "=": ("00000", "00000", "11111", "00000", "11111", "00000", "00000"),
    "*": ("00000", "00100", "10101", "01110", "10101", "00100", "00000"),
    "#": ("01010", "01010", "11111", "01010", "11111", "01010", "01010"),
    "$": ("00100", "01111", "10100", "01110", "00101", "11110", "00100"),
    "%": ("11001", "11010", "00100", "01000", "00100", "01011", "10011"),
    "&": ("01100", "10010", "10100", "01000", "10101", "10010", "01101"),
    "@": ("01110", "10001", "10111", "10101", "10111", "10000", "01110"),
    "^": ("00100", "01010", "10001", "00000", "00000", "00000", "00000"),
    "`": ("01000", "00100", "00010", "00000", "00000", "00000", "00000"),
    "~": ("00000", "00000", "01001", "10101", "10010", "00000", "00000"),
    "|": ("00100", "00100", "00100", "00100", "00100", "00100", "00100"),
    ".": ("00000", "00000", "00000", "00000", "00000", "00110", "00110"),
    ",": ("00000", "00000", "00000", "00000", "00110", "00110", "00100"),
    ":": ("00000", "00110", "00110", "00000", "00110", "00110", "00000"),
    ";": ("00000", "00110", "00110", "00000", "00110", "00110", "00100"),
    "!": ("00100", "00100", "00100", "00100", "00100", "00000", "00100"),
    "?": ("01110", "10001", "00001", "00010", "00100", "00000", "00100"),
    "/": ("00001", "00010", "00010", "00100", "01000", "01000", "10000"),
    "\\": ("10000", "01000", "01000", "00100", "00010", "00010", "00001"),
    "(": ("00010", "00100", "01000", "01000", "01000", "00100", "00010"),
    ")": ("01000", "00100", "00010", "00010", "00010", "00100", "01000"),
    "<": ("00010", "00100", "01000", "10000", "01000", "00100", "00010"),
    ">": ("01000", "00100", "00010", "00001", "00010", "00100", "01000"),
    "{": ("00110", "01000", "01000", "10000", "01000", "01000", "00110"),
    "}": ("01100", "00010", "00010", "00001", "00010", "00010", "01100"),
    "[": ("01110", "01000", "01000", "01000", "01000", "01000", "01110"),
    "]": ("01110", "00010", "00010", "00010", "00010", "00010", "01110"),
    "_": ("00000", "00000", "00000", "00000", "00000", "00000", "11111"),
    "'": ("00110", "00110", "00100", "00000", "00000", "00000", "00000"),
    '"': ("01010", "01010", "01010", "00000", "00000", "00000", "00000"),
    # Matched arrow pairs (←→ and ↑↓ are mirrors) so keycaps look even.
    "←": ("00000", "00100", "01000", "11111", "01000", "00100", "00000"),
    "→": ("00000", "00100", "00010", "11111", "00010", "00100", "00000"),
    "↑": ("00000", "00100", "01110", "10101", "00100", "00100", "00000"),
    "↓": ("00000", "00100", "00100", "10101", "01110", "00100", "00000"),
    # Outlined up arrow for SHIFT, distinct from the solid ↑ cursor key.
    "⇧": ("00100", "01010", "10001", "11011", "01010", "01010", "01110"),
    # Link/action hints: › is a compact >, ↗ marks "opens externally".
    "›": ("00000", "01000", "00100", "00010", "00100", "01000", "00000"),
    "↗": ("00000", "01111", "00011", "00101", "01001", "10000", "00000"),
}

# Non-ASCII glyphs keyed by codepoint → PATTERNS character.
UNICODE_EXTRAS = {
    0x2190: "←",
    0x2191: "↑",
    0x2192: "→",
    0x2193: "↓",
    0x21E7: "⇧",
    0x203A: "›",
    0x2197: "↗",
}


def pixel_glyph(pattern):
    pen = TTGlyphPen(None)
    cell = 116
    pixel = 94
    x_origin = 52
    y_origin = 0
    chamfer = 8
    for row, bits in enumerate(pattern):
        for column, bit in enumerate(bits):
            if bit != "1":
                continue
            x0 = x_origin + column * cell
            y0 = y_origin + (6 - row) * cell
            x1 = x0 + pixel
            y1 = y0 + pixel
            pen.moveTo((x0 + chamfer, y0))
            pen.lineTo((x1 - chamfer, y0))
            pen.lineTo((x1, y0 + chamfer))
            pen.lineTo((x1, y1 - chamfer))
            pen.lineTo((x1 - chamfer, y1))
            pen.lineTo((x0 + chamfer, y1))
            pen.lineTo((x0, y1 - chamfer))
            pen.lineTo((x0, y0 + chamfer))
            pen.closePath()
    return pen.glyph()


def empty_glyph():
    return TTGlyphPen(None).glyph()


def pattern_left_side_bearing(pattern):
    active_columns = [
        column
        for row in pattern
        for column, bit in enumerate(row)
        if bit == "1"
    ]
    return 52 + min(active_columns) * 116


def build_font():
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    glyphs = {".notdef": empty_glyph(), "space": empty_glyph()}
    cmap = {32: "space"}
    glyph_order = [".notdef", "space"]
    metrics = {".notdef": (660, 0), "space": (660, 0)}

    def add_glyph(codepoint: int, pattern_key: str) -> None:
        pattern = PATTERNS.get(pattern_key)
        if pattern is None:
            return
        glyph_name = f"uni{codepoint:04X}"
        if glyph_name in glyphs:
            return
        glyph_order.append(glyph_name)
        glyphs[glyph_name] = pixel_glyph(pattern)
        metrics[glyph_name] = (660, pattern_left_side_bearing(pattern))
        cmap[codepoint] = glyph_name

    for codepoint in range(33, 127):
        character = chr(codepoint)
        add_glyph(codepoint, character)

    for codepoint, pattern_key in UNICODE_EXTRAS.items():
        add_glyph(codepoint, pattern_key)

    builder = FontBuilder(1000, isTTF=True)
    builder.setupGlyphOrder(glyph_order)
    builder.setupCharacterMap(cmap)
    builder.setupGlyf(glyphs)
    builder.setupHorizontalMetrics(metrics)
    descent = -150
    builder.setupHorizontalHeader(ascent=900, descent=descent)
    builder.setupNameTable(
        {
            "familyName": "Phosphor II",
            "styleName": "Regular",
            "uniqueFontIdentifier": "Pocket6502:Phosphor II Regular:2026",
            "fullName": "Phosphor II Regular",
            "psName": "PhosphorII-Regular",
            "version": "Version 0.5",
            "manufacturer": "Pocket6502 Project",
            "designer": "Pocket6502 Project",
            "description": "Apple II-inspired display face with lowercase ASCII and arrow glyphs.",
            "licenseDescription": "Original preview font generated for the Pocket6502 project.",
        }
    )
    builder.setupOS2(
        sTypoAscender=900,
        sTypoDescender=descent,
        usWinAscent=900,
        usWinDescent=abs(descent),
        sxHeight=700,
        sCapHeight=800,
    )
    builder.setupPost(isFixedPitch=1)
    builder.setupMaxp()
    builder.save(FONT_PATH)
    builder.save(ANDROID_FONT_PATH)


def build_preview():
    image = Image.new("RGB", (1500, 1000), "#020603")
    draw = ImageDraw.Draw(image)
    green = "#4dff5b"
    dim = "#197a2a"
    bright = "#e3ffe5"
    title = ImageFont.truetype(str(FONT_PATH), 80)
    large = ImageFont.truetype(str(FONT_PATH), 58)
    medium = ImageFont.truetype(str(FONT_PATH), 34)
    small = ImageFont.truetype(str(FONT_PATH), 24)

    for y in range(0, image.height, 5):
        draw.line((0, y, image.width, y), fill="#031007", width=1)

    draw.text((70, 55), "PHOSPHOR II", font=title, fill=green)
    draw.text((72, 150), "APPLE IIE KEYCAP FACE - PREVIEW 0.5", font=small, fill=dim)
    draw.line((70, 200, 1430, 200), fill=dim, width=2)
    draw.text((70, 245), "ABCDEFGHIJKLMNOPQRSTUVWXYZ", font=large, fill=bright)
    draw.text((70, 325), "abcdefghijklmnopqrstuvwxyz", font=large, fill=bright)
    draw.text((70, 405), "0123456789  !@#$%^&*()-_=+", font=large, fill=green)
    draw.text((70, 500), "`~[]{}|\\;:'\",.<>/?  ← → ↑ ↓ ⇧", font=medium, fill=green)

    labels = ["ESC", "A", "SPACE", "RETURN", "SHIFT", "REPT"]
    x = 70
    y = 615
    for label in labels:
        width = max(145, 48 + len(label) * 38)
        draw.rounded_rectangle((x, y, x + width, y + 125), radius=12, fill="#071008", outline=dim, width=3)
        bbox = draw.textbbox((0, 0), label, font=medium)
        tx = x + (width - (bbox[2] - bbox[0])) / 2
        ty = y + (125 - (bbox[3] - bbox[1])) / 2 - bbox[1]
        draw.text((tx, ty), label, font=medium, fill=green)
        x += width + 20

    draw.text((70, 820), "The quick brown fox jumps over the lazy dog", font=medium, fill=bright)
    draw.text((70, 900), "FIXED-WIDTH, CHAMFERED GLYPHS + DESCENDERS", font=small, fill=dim)
    image.save(PREVIEW_PATH)


if __name__ == "__main__":
    build_font()
    build_preview()
    print(FONT_PATH)
    print(ANDROID_FONT_PATH)
    print(PREVIEW_PATH)
