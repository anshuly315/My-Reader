"""Draws what Pagewell's bookcase is made of, as SVG: wood, brushed metal, marble and slate, for its back and its boards.

    python -I docs/brand/pagewell-art/make_shelves.py <folder>

Each is drawn larger than its tile by OVERLAP; the overlap is blended away when it is rendered, so the material repeats
without a seam (see README.md). The app tints them: one wood is oak and walnut, one metal is aluminium and brass.
Everything here is drawn from scratch; nothing is traced or taken from another app.
"""

import random
import sys
from pathlib import Path

TILE = 768
OVERLAP = 160
BOARD = 96
FULL = TILE + OVERLAP

# From the dark of the grain to the light between. All are pale, so a tint can only darken them.
OAK = ["#a8743f", "#bd8b54", "#cd9f68", "#d9b07b", "#e3c08e", "#ebcd9f", "#f0d6ac"]
METAL = ["#b4b7bb", "#c3c6c9", "#cfd2d5", "#d9dbde", "#e3e5e7", "#eeeff0"]
MARBLE = ["#8f8c8c", "#c4c0bd", "#e4e0db", "#efece7", "#f4f1ed", "#f6f4f0", "#f8f6f3"]
SLATE = ["#747a82", "#868c94", "#989ea6", "#a9afb6", "#c0c5cb"]


def table(colors: list[str]) -> str:
    """Grey turned into [colors], as transfer tables for red, green and blue."""
    parts = [[int(c[i : i + 2], 16) / 255 for c in colors] for i in (1, 3, 5)]
    names = ("feFuncR", "feFuncG", "feFuncB")
    return "".join(
        f'<{n} type="table" tableValues="{" ".join(f"{v:.3f}" for v in p)}"/>' for n, p in zip(names, parts, strict=True)
    )


def paint(name: str, steps: str, colors: list[str]) -> str:
    """A filter that fills its shape with [steps] (their last result is "tone", in the red channel) in [colors]."""
    return f"""<filter id="{name}" x="-40%" y="-10%" width="180%" height="120%" color-interpolation-filters="sRGB">{steps}
  <feColorMatrix in="tone" values="1 0 0 0 0  1 0 0 0 0  1 0 0 0 0  0 0 0 0 1"/>
  <feComponentTransfer>{table(colors)}</feComponentTransfer><feComposite in2="SourceGraphic" operator="in"/>
</filter>"""


def noise(result: str, frequency: str, seed: int, octaves: int = 3, kind: str = "fractalNoise") -> str:
    return (
        f'<feTurbulence type="{kind}" baseFrequency="{frequency}" numOctaves="{octaves}" seed="{seed}" '
        f'result="{result}"/>'
    )


def bend(source: str, by: str, scale: int, result: str) -> str:
    return (
        f'<feDisplacementMap in="{source}" in2="{by}" scale="{scale}" xChannelSelector="R" yChannelSelector="G" '
        f'result="{result}"/>'
    )


def mix(a: str, b: str, ka: float, kb: float, lift: float, result: str = "tone") -> str:
    return (
        f'<feComposite in="{a}" in2="{b}" operator="arithmetic" k1="0" k2="{ka}" k3="{kb}" k4="{lift}" '
        f'result="{result}"/>'
    )


def grain(name: str, seed: int, across: bool) -> str:
    """Wood: fine fibres over slow, wandering rings, running down the shape or [across] it."""

    def way(along: str, over: str) -> str:
        return f"{along} {over}" if across else f"{over} {along}"

    steps = (
        noise("rings", way("0.0010", "0.026"), seed)
        + noise("wander", way("0.0045", "0.006"), seed + 40, 2)
        + bend("rings", "wander", 60, "bent")
        + noise("fibre", way("0.0030", "0.24"), seed + 80, 4)
        + mix("bent", "fibre", 0.95, 0.75, -0.27)
    )
    return paint(name, steps, OAK)


def wood_back() -> str:
    """Four boards of different widths and tones, with a groove between them; the last groove is on the tile's edge."""
    tone = random.Random(5)
    filters, boards, x = [], [], 0
    for i, w in enumerate((206, 178, 198, 186)):
        filters.append(grain(f"g{i}", 11 + i * 7, across=False))
        shade = tone.choice(("#3a1f08", "#fff1d8"))
        boards.append(
            f'<rect x="{x}" y="0" width="{w}" height="{FULL}" fill="#fff" filter="url(#g{i})"/>'
            f'<rect x="{x}" y="0" width="{w}" height="{FULL}" fill="{shade}" opacity="{tone.uniform(0.02, 0.09):.3f}"/>'
            f'<rect x="{x + w - 3}" y="0" width="3" height="{FULL}" fill="#3a2210" opacity=".5"/>'
            f'<rect x="{x + w - 8}" y="0" width="5" height="{FULL}" fill="#3a2210" opacity=".12"/>'
            f'<rect x="{x}" y="0" width="2" height="{FULL}" fill="#fff4dc" opacity=".4"/>'
        )
        x += w
    return svg(TILE, FULL, "".join(filters), "".join(boards))


def sheet(width: int, height: int, filters: str) -> str:
    return svg(width, height, filters, f'<rect width="{width}" height="{height}" fill="#fff" filter="url(#g)"/>')


def wood_board() -> str:
    return sheet(FULL, BOARD, grain("g", 23, across=True))


def metal() -> str:
    """Aluminium brushed from side to side: long hairs, with slow broad bands where the brush pressed harder."""
    steps = noise("hair", "0.0016 0.82", 4, 3) + noise("band", "0.0009 0.021", 9, 2) + mix("hair", "band", 0.85, 0.5, -0.16)
    return sheet(FULL, FULL, paint("g", steps, METAL))


def marble() -> str:
    """White marble: a few strong veins and many faint ones, wandering across a clouded ground."""
    steps = (
        noise("vein", "0.0036 0.0052", 31, 5, "turbulence")
        + noise("wander", "0.008", 12, 3)
        + bend("vein", "wander", 120, "strong")
        + noise("thin", "0.011 0.015", 57, 4, "turbulence")
        + bend("thin", "wander", 60, "faint")
        + mix("strong", "faint", 4.6, 1.3, -0.02)
    )
    return sheet(FULL, FULL, paint("g", steps, MARBLE))


def slate() -> str:
    """Riven slate: flat ledges that break off here and there, and a fine tooth over them."""
    steps = (
        noise("ledge", "0.0065 0.021", 71, 5)
        + noise("wander", "0.02", 18, 3)
        + bend("ledge", "wander", 46, "bent")
        + noise("tooth", "0.42 0.5", 3, 3)
        + mix("bent", "tooth", 1.0, 0.55, -0.27)
    )
    return sheet(FULL, FULL, paint("g", steps, SLATE))


def svg(width: int, height: int, defs: str, body: str) -> str:
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}">'
        f"<defs>{defs}</defs>{body}</svg>"
    )


if __name__ == "__main__":
    folder = Path(sys.argv[1])
    folder.mkdir(parents=True, exist_ok=True)
    for name, draw in {
        "wood_back": wood_back,
        "wood_board": wood_board,
        "metal": metal,
        "marble": marble,
        "slate": slate,
    }.items():
        (folder / f"{name}.svg").write_text(draw(), encoding="utf-8")
