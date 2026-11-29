"""Builds the Android app's fonts from the web app's @fontsource packages.

Android can't read WOFF2, so each weight's latin and latin-ext subsets are merged into one TTF
in android/app/src/main/res/font. Needs fontTools with brotli (`pip install fonttools brotli`).

    python3 tools/android-fonts.py node_modules android/app/src/main/res/font
"""

import sys
from pathlib import Path

from fontTools.merge import Merger
from fontTools.ttLib import TTFont

FAMILIES = {"instrument-sans": "instrument_sans", "martian-mono": "martian_mono"}
WEIGHTS = (400, 500, 600)
SUBSETS = ("latin", "latin-ext")


def build(packages: Path, out: Path, family: str, resource: str, weight: int) -> Path:
    files = packages / f"@fontsource/{family}/files"
    parts = []
    for subset in SUBSETS:
        font = TTFont(files / f"{family}-{subset}-{weight}-normal.woff2", recalcTimestamp=False)
        font.flavor = None
        part = out / f"tmp-{resource}-{subset}-{weight}.ttf"
        font.save(part)
        parts.append(part)
    target = out / f"{resource}_{weight}.ttf"
    merged = Merger().merge([str(part) for part in parts])
    # Keep the source's dates, so the same packages always give the same bytes.
    source = TTFont(parts[0])["head"]
    merged["head"].created, merged["head"].modified = source.created, source.modified
    merged.recalcTimestamp = False
    merged.save(target)
    for part in parts:
        part.unlink()
    return target


def main() -> None:
    if len(sys.argv) != 3:
        sys.exit("usage: android-fonts.py <node_modules> <res/font>")
    packages, out = Path(sys.argv[1]), Path(sys.argv[2])
    for family, resource in FAMILIES.items():
        for weight in WEIGHTS:
            target = build(packages, out, family, resource, weight)
            print(f"{target.name}: {len(TTFont(target).getBestCmap())} characters")


if __name__ == "__main__":
    main()
