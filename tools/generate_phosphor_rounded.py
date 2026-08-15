#!/usr/bin/env python3
"""Generate the original Phosphor Rounded display font and specimen."""

from pathlib import Path

from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen
from PIL import Image, ImageDraw, ImageFilter, ImageFont

from generate_phosphor_ii import PATTERNS, UNICODE_EXTRAS


ROOT = Path(__file__).resolve().parents[1]
OUTPUT_DIR = ROOT / "mockups" / "fonts"
FONT_PATH = OUTPUT_DIR / "PhosphorRounded-Regular.ttf"
PREVIEW_PATH = OUTPUT_DIR / "PhosphorRounded-preview.png"

UNITS_PER_EM = 1000
CELL_X = 122
CELL_Y = 104
STROKE_HEIGHT = 122
X_ORIGIN = 48
Y_ORIGIN = 24
GLYPH_WIDTH = 710


def rounded_run(pen: TTGlyphPen, x0: int, y0: int, x1: int, y1: int) -> None:
    """Draw a horizontal capsule using TrueType quadratic curves."""
    radius = min((y1 - y0) // 2, 42)
    pen.moveTo((x0 + radius, y0))
    pen.lineTo((x1 - radius, y0))
    pen.qCurveTo((x1, y0), (x1, y0 + radius))
    pen.lineTo((x1, y1 - radius))
    pen.qCurveTo((x1, y1), (x1 - radius, y1))
    pen.lineTo((x0 + radius, y1))
    pen.qCurveTo((x0, y1), (x0, y1 - radius))
    pen.lineTo((x0, y0 + radius))
    pen.qCurveTo((x0, y0), (x0 + radius, y0))
    pen.closePath()


def rounded_glyph(pattern):
    pen = TTGlyphPen(None)
    row_count = len(pattern)
    for row, bits in enumerate(pattern):
        run_start = None
        for column in range(len(bits) + 1):
            active = column < len(bits) and bits[column] == "1"
            if active and run_start is None:
                run_start = column
            if not active and run_start is not None:
                x0 = X_ORIGIN + run_start * CELL_X
                x1 = X_ORIGIN + column * CELL_X - 12
                y0 = Y_ORIGIN + (row_count - 1 - row) * CELL_Y
                rounded_run(pen, x0, y0, x1, y0 + STROKE_HEIGHT)
                run_start = None
    return pen.glyph()


def empty_glyph():
    return TTGlyphPen(None).glyph()


def build_font() -> None:
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    glyphs = {".notdef": empty_glyph(), "space": empty_glyph()}
    glyph_order = [".notdef", "space"]
    cmap = {32: "space"}
    metrics = {".notdef": (GLYPH_WIDTH, 0), "space": (360, 0)}

    def add_glyph(codepoint: int, pattern_key: str) -> None:
        pattern = PATTERNS.get(pattern_key)
        if pattern is None:
            return
        name = f"uni{codepoint:04X}"
        if name in glyphs:
            return
        glyph_order.append(name)
        glyphs[name] = rounded_glyph(pattern)
        metrics[name] = (GLYPH_WIDTH, 0)
        cmap[codepoint] = name

    for codepoint in range(33, 127):
        add_glyph(codepoint, chr(codepoint))
    for codepoint, pattern_key in UNICODE_EXTRAS.items():
        add_glyph(codepoint, pattern_key)

    builder = FontBuilder(UNITS_PER_EM, isTTF=True)
    builder.setupGlyphOrder(glyph_order)
    builder.setupCharacterMap(cmap)
    builder.setupGlyf(glyphs)
    builder.setupHorizontalMetrics(metrics)
    builder.setupHorizontalHeader(ascent=900, descent=-150)
    builder.setupNameTable(
        {
            "familyName": "Phosphor Rounded",
            "styleName": "Regular",
            "uniqueFontIdentifier": "Pocket6502:Phosphor Rounded Regular:2026",
            "fullName": "Phosphor Rounded Regular",
            "psName": "PhosphorRounded-Regular",
            "version": "Version 0.1",
            "manufacturer": "Pocket6502 Project",
            "designer": "Pocket6502 Project",
            "description": "Original rounded geometric phosphor display face.",
            "licenseDescription": "Original font generated for the Pocket6502 project.",
        }
    )
    builder.setupOS2(
        sTypoAscender=900,
        sTypoDescender=-150,
        usWinAscent=900,
        usWinDescent=150,
        sxHeight=700,
        sCapHeight=800,
    )
    builder.setupPost(isFixedPitch=1)
    builder.setupMaxp()
    builder.save(FONT_PATH)


def centered_text(draw, xy, text, font, fill) -> None:
    x, y = xy
    bounds = draw.textbbox((0, 0), text, font=font)
    draw.text((x - (bounds[2] - bounds[0]) / 2, y), text, font=font, fill=fill)


def build_preview() -> None:
    width, height = 1600, 1000
    base = Image.new("RGB", (width, height), "#010503")
    glow = Image.new("RGBA", base.size, (0, 0, 0, 0))
    glow_draw = ImageDraw.Draw(glow)
    crisp = Image.new("RGBA", base.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(crisp)

    title = ImageFont.truetype(str(FONT_PATH), 150)
    heading = ImageFont.truetype(str(FONT_PATH), 48)
    sample = ImageFont.truetype(str(FONT_PATH), 39)
    small = ImageFont.truetype(str(FONT_PATH), 28)

    centered_text(glow_draw, (width / 2, 55), "appleEmu", title, "#35ff5daa")
    centered_text(draw, (width / 2, 55), "appleEmu", title, "#64ff72")
    centered_text(draw, (width / 2, 230), "PHOSPHOR ROUNDED", heading, "#35dc50")
    draw.line((90, 315, 1510, 315), fill="#145c25", width=2)

    draw.text((90, 365), "ABCDEFGHIJKLMNOPQRSTUVWXYZ", font=sample, fill="#dcffe0")
    draw.text((90, 440), "abcdefghijklmnopqrstuvwxyz", font=sample, fill="#dcffe0")
    draw.text((90, 515), "0123456789  !@#$%^&*()-_=+", font=sample, fill="#64ff72")
    draw.text((90, 590), "`~[]{}|\\;:'\",.<>/?  ← → ↑ ↓", font=sample, fill="#64ff72")

    draw.rounded_rectangle(
        (90, 700, 1510, 865),
        radius=22,
        fill="#061109",
        outline="#18652a",
        width=3,
    )
    centered_text(draw, (width / 2, 730), "THE QUICK BROWN FOX", heading, "#dcffe0")
    centered_text(draw, (width / 2, 800), "jumps over the lazy dog", small, "#4dff5b")

    glow = glow.filter(ImageFilter.GaussianBlur(14))
    base = Image.alpha_composite(base.convert("RGBA"), glow)
    base = Image.alpha_composite(base, crisp)

    scanlines = Image.new("RGBA", base.size, (0, 0, 0, 0))
    scan_draw = ImageDraw.Draw(scanlines)
    for y in range(0, height, 5):
        scan_draw.line((0, y, width, y), fill=(0, 0, 0, 55), width=1)
    base = Image.alpha_composite(base, scanlines)
    base.convert("RGB").save(PREVIEW_PATH)


if __name__ == "__main__":
    build_font()
    build_preview()
    print(FONT_PATH)
    print(PREVIEW_PATH)
