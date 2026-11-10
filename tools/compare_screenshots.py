#!/usr/bin/env python3
"""Compares two screenshot tours (screenshots.bat's folder, before and after).

Each shot in BEFORE is compared with the one of the same name in AFTER. JPEG
noise is absorbed by a slight blur and a per-pixel threshold; a shot differs
when more than --tolerance of its pixels changed. For each that differs, a
diff image (the after shot, changed pixels in magenta) goes to --out.

Exit status: 0 when every shot matches and neither tour lacks one, else 1.

    python3 tools/compare_screenshots.py before/ after/ --out diffs/
"""
import argparse
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

#: A colour channel must move by more than this (0-255) for a pixel to count.
PIXEL_THRESHOLD = 40
#: Share of a shot's pixels that may change before it differs.
DEFAULT_TOLERANCE = 0.002
#: Blur radius that evens out JPEG's 8 x 8 block noise.
BLUR_RADIUS = 1.5
SHOT_SUFFIXES = {".jpg", ".jpeg", ".png"}


def shots(folder: Path) -> dict[str, Path]:
    return {p.name: p for p in sorted(folder.iterdir()) if p.suffix.lower() in SHOT_SUFFIXES}


def load(path: Path) -> np.ndarray:
    image = Image.open(path).convert("RGB").filter(ImageFilter.GaussianBlur(BLUR_RADIUS))
    return np.asarray(image, dtype=np.int16)


def changed_pixels(before: Path, after: Path) -> np.ndarray | None:
    """A mask of the pixels that changed, or None when the sizes differ."""
    a, b = load(before), load(after)
    if a.shape != b.shape:
        return None
    return np.abs(a - b).max(axis=2) > PIXEL_THRESHOLD


def write_diff(after: Path, mask: np.ndarray, out: Path) -> None:
    image = np.asarray(Image.open(after).convert("RGB")).copy()
    image[mask] = (255, 0, 255)
    Image.fromarray(image).save(out, quality=90)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("before", type=Path)
    parser.add_argument("after", type=Path)
    parser.add_argument("--out", type=Path, help="where the diff images go")
    parser.add_argument("--tolerance", type=float, default=DEFAULT_TOLERANCE)
    args = parser.parse_args()

    before, after = shots(args.before), shots(args.after)
    if args.out:
        args.out.mkdir(parents=True, exist_ok=True)
    problems = 0
    for name in sorted(before.keys() | after.keys()):
        if name not in after:
            print(f"MISSING AFTER  {name}")
            problems += 1
            continue
        if name not in before:
            print(f"MISSING BEFORE {name}")
            problems += 1
            continue
        mask = changed_pixels(before[name], after[name])
        if mask is None:
            print(f"SIZE DIFFERS   {name}")
            problems += 1
            continue
        share = mask.mean()
        if share <= args.tolerance:
            print(f"same           {name}  ({share:.4%} changed)")
            continue
        problems += 1
        print(f"DIFFERS        {name}  ({share:.4%} changed)")
        if args.out:
            write_diff(after[name], mask, args.out / name)
    print(f"{len(before.keys() | after.keys()) - problems} same, {problems} not")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
