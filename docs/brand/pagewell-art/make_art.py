"""Draws Pagewell's page pictures as SVG, in the hand of its watercolours: broken ink lines over uneven washes.

    python -I docs/brand/pagewell-art/make_art.py <folder>

writes each picture into <folder> twice, for a light page and for a dark one, where the glow is stronger and lights the
ground instead of shading it. Render them with a browser on a transparent page (see README.md).
Everything here is drawn from scratch; nothing is traced or taken from another app.
"""

import math
import sys
from pathlib import Path

INK = "#3b3027"
TEAL, DEEP, RED, RUST = "#1f7a6d", "#17645a", "#c1502c", "#a63f22"
GOLD, OCHRE, BLUE, SKY = "#e2a637", "#c98a2b", "#2f86ad", "#8cc7d8"
WOOD, DARKWOOD, CREAM, PAPER = "#8a6047", "#6b4836", "#fbf1dc", "#fffaf0"
LEAF, PALELEAF, PINK, PLUM = "#5f9150", "#93b873", "#dd8397", "#7f5f86"

DEFS = """
<filter id="wash" x="-10%" y="-10%" width="120%" height="120%">
  <feTurbulence type="fractalNoise" baseFrequency="0.021" numOctaves="2" seed="{seed}" result="edge"/>
  <feDisplacementMap in="SourceGraphic" in2="edge" scale="5" result="shape"/>
  <feTurbulence type="fractalNoise" baseFrequency="0.011 0.017" numOctaves="3" seed="{seed2}" result="cloud"/>
  <feColorMatrix in="cloud" values="0 0 0 0 1  0 0 0 0 .97  0 0 0 0 .9  1.5 0 0 0 -.68" result="light"/>
  <feComposite in="light" in2="shape" operator="in" result="pale"/>
  <feColorMatrix in="cloud" values="0 0 0 0 .16  0 0 0 0 .09  0 0 0 0 .04  0 1.3 0 0 -.62" result="dark"/>
  <feComposite in="dark" in2="shape" operator="in" result="deep"/>
  <feMerge><feMergeNode in="shape"/><feMergeNode in="pale"/><feMergeNode in="deep"/></feMerge>
</filter>
<filter id="ink" filterUnits="userSpaceOnUse" x="-900" y="-900" width="2600" height="2600">
  <feTurbulence type="fractalNoise" baseFrequency="0.021" numOctaves="2" seed="{seed}" result="edge"/>
  <feDisplacementMap in="SourceGraphic" in2="edge" scale="5" result="line"/>
  <feTurbulence type="fractalNoise" baseFrequency="0.045" numOctaves="2" seed="{seed3}" result="gap"/>
  <feColorMatrix in="gap" values="0 0 0 0 0  0 0 0 0 0  0 0 0 0 0  0 0 9 0 -2.7" result="mask"/>
  <feComposite in="line" in2="mask" operator="in"/>
</filter>
<filter id="soft" x="-50%" y="-200%" width="200%" height="500%"><feGaussianBlur stdDeviation="9"/></filter>
<radialGradient id="glow"><stop offset="0" stop-color="{glow}" stop-opacity="{bright}"/>
  <stop offset=".55" stop-color="{glow}" stop-opacity="{faint}"/><stop offset="1" stop-color="{glow}" stop-opacity="0"/>
</radialGradient>
<radialGradient id="flame"><stop offset="0" stop-color="#ffd772" stop-opacity=".75"/>
  <stop offset="1" stop-color="#ffd772" stop-opacity="0"/></radialGradient>
"""


def piece(shape: str, fill: str, width: float = 2.6, ink: str = INK) -> str:
    """A closed shape: its wash, then its ink line. [shape] is an element without its closing."""
    wash = f'<g filter="url(#wash)">{shape} fill="{fill}"/></g>'
    line = f'<g filter="url(#ink)">{shape} fill="none" stroke="{ink}" stroke-width="{width}" '
    return wash + (line + 'stroke-linejoin="round" stroke-linecap="round"/></g>' if width else "")


def path(d: str, fill: str, width: float = 2.6) -> str:
    return piece(f'<path d="{d}"', fill, width)


def box(x: float, y: float, w: float, h: float, fill: str, r: float = 4, width: float = 2.6) -> str:
    return piece(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}"', fill, width)


def oval(x: float, y: float, rx: float, ry: float, fill: str, width: float = 2.6, turn: float = 0) -> str:
    return piece(f'<ellipse cx="{x}" cy="{y}" rx="{rx}" ry="{ry}" transform="rotate({turn} {x} {y})"', fill, width)


def line(d: str, color: str = INK, width: float = 2.2, broken: bool = True) -> str:
    how = ' filter="url(#ink)"' if broken else ""
    return (
        f'<g{how}><path d="{d}" fill="none" stroke="{color}" stroke-width="{width}" stroke-linecap="round" '
        'stroke-linejoin="round"/></g>'
    )


def star(x: float, y: float, r: float = 9) -> str:
    k = r * 0.2
    d = f"M{x},{y - r} L{x + k},{y - k} L{x + r},{y} L{x + k},{y + k} L{x},{y + r} L{x - k},{y + k} L{x - r},{y} "
    return f'<path d="{d}L{x - k},{y - k} Z" fill="{GOLD}"/>'


def shadow(x: float, y: float, rx: float, ry: float = 9) -> str:
    return f'<ellipse cx="{x}" cy="{y}" rx="{rx}" ry="{ry}" class="ground" filter="url(#soft)"/>'


def glow(x: float, y: float, r: float) -> str:
    return f'<circle cx="{x}" cy="{y}" r="{r}" fill="url(#glow)"/>'


def put(x: float, y: float, scale: float, inside: str, turn: float = 0, flip: bool = False) -> str:
    across = -scale if flip else scale
    return f'<g transform="translate({x} {y}) rotate({turn}) scale({across} {scale})">{inside}</g>'


def kingfisher(asleep: bool = False) -> str:
    """Pagewell's bird, about 280 by 350 with its feet at (104, 290)."""
    dots = [(58, 34), (76, 20), (98, 16), (46, 56), (68, 46), (88, 34), (66, 124), (80, 154), (60, 160), (78, 186)]
    dots += [(58, 188), (62, 216)]
    parts = [
        path("M15,255 L-2,345 L30,352 L50,262 Z", BLUE),
        line("M90,270 L88,291 M118,270 L120,291 M78,293 L98,292 M110,293 L131,292", "#d9682f", 4, broken=False),
        path("M76,112 C68,170 74,268 120,274 C162,272 172,216 166,158 C160,122 118,108 76,112 Z", "#e99a57"),
        line("M112,190 l10,5 M136,180 l9,6 M120,222 l10,5 M142,212 l8,6 M108,240 l9,4 M134,244 l9,3", "#7a4a26", 1.8),
        path("M30,102 C4,140 -2,220 20,262 C42,276 72,268 94,234 C112,198 106,140 76,108 C60,98 40,97 30,102 Z", BLUE),
        oval(24, 176, 12, 56, "#55bfcd", 0, 5),
        line("M50,142 q20,10 38,2 M46,176 q22,12 46,3 M40,208 q22,12 46,1 M36,236 q16,9 34,0", "#15455c", 2.2),
        path("M84,100 C96,142 166,142 171,82 C150,98 120,104 84,100 Z", PAPER, 1.4),
        path("M20,90 C14,40 45,5 96,5 C142,5 170,36 169,70 C168,92 148,98 120,100 C80,104 44,104 20,90 Z", BLUE),
        oval(97, 84, 33, 16, "#ec8f3f", 1.6),
        oval(52, 101, 20, 12, PAPER, 1.2, 28),
        path("M167,53 L282,79 L168,75 Z", "#66728a", 2),
        path("M168,75 L282,79 L170,89 Z", "#cf6a3a", 2),
        oval(155, 66, 9, 9, "#ec8f3f", 0),
    ]
    for x, y in dots:
        parts.append(f'<circle cx="{x}" cy="{y}" r="3.4" fill="#a4e4e8"/>')
    if asleep:
        parts.append(line("M106,56 q15,12 30,0", "#14100d", 4, broken=False))
    else:
        parts.append('<circle cx="122" cy="54" r="14.5" fill="#14100d"/><circle cx="127" cy="48" r="4.8" fill="#fff"/>')
    return "".join(parts)


def leaf(x: float, y: float, size: float, turn: float, fill: str = LEAF) -> str:
    inside = path("M0,0 C-22,-16 -22,-52 0,-80 C22,-52 22,-16 0,0 Z", fill, 2.4)
    inside += line("M0,-4 L0,-70 M0,-26 l9,-9 M0,-26 l-9,-9 M0,-44 l8,-8 M0,-44 l-8,-8", "#2f4a2a", 1.6)
    return put(x, y, size, inside, turn)


def marigold(x: float, y: float, r: float, fill: str = "#ee9327") -> str:
    out = []
    for ring, count, color in ((1.0, 13, fill), (0.68, 10, "#f5b43c"), (0.36, 6, fill)):
        for i in range(count):
            a = 2 * math.pi * i / count + ring
            out.append(oval(x + math.cos(a) * r * ring * 0.72, y + math.sin(a) * r * ring * 0.72, r * 0.3, r * 0.3, color, 1))
    return "".join(out)


def standing(x: float, foot: float, w: float, h: float, fill: str, bands: str = GOLD, turn: float = 0) -> str:
    """A book standing on its tail, seen from its spine."""
    inside = box(0, -h, w, h, fill, 4)
    for at in (0.14, 0.8):
        inside += f'<rect x="1.5" y="{-h * (1 - at) - 3}" width="{w - 3}" height="5" fill="{bands}" opacity=".85"/>'
    return put(x, foot, 1, inside, turn)


def lying(x: float, y: float, w: float, h: float, fill: str, pages: bool = False) -> str:
    """A book lying flat, seen from its spine, or with [pages] from its fore edge."""
    out = box(x, y, w, h, fill, 7)
    if pages:
        out += box(x + 12, y + 6, w - 12, h - 12, PAPER, 5, 1.6)
        for i in (1, 2, 3):
            out += line(f"M{x + 22},{y + 4 + i * (h - 8) / 4} L{x + w - 6},{y + 4 + i * (h - 8) / 4}", "#7d6a55", 1.3)
    else:
        out += line(f"M{x + 26},{y + 1} v{h - 2} M{x + 34},{y + 1} v{h - 2} M{x + w - 26},{y + 1} v{h - 2}")
        out += f'<rect x="{x + w * 0.36}" y="{y + h * 0.28}" width="{w * 0.28}" height="{h * 0.44}" fill="{GOLD}" opacity=".8"/>'
    return out


def flame(x: float, y: float, s: float = 1) -> str:
    out = f'<circle cx="{x}" cy="{y - 14 * s}" r="{52 * s}" fill="url(#flame)"/>'
    out += f'<path d="M{x},{y} C{x - 15 * s},{y - 12 * s} {x - 7 * s},{y - 28 * s} {x},{y - 48 * s} '
    out += f'C{x + 8 * s},{y - 28 * s} {x + 15 * s},{y - 12 * s} {x},{y} Z" fill="#f2a63a"/>'
    out += f'<path d="M{x},{y - 2 * s} C{x - 7 * s},{y - 9 * s} {x - 3 * s},{y - 18 * s} {x},{y - 27 * s} '
    return out + f'C{x + 4 * s},{y - 18 * s} {x + 7 * s},{y - 9 * s} {x},{y - 2 * s} Z" fill="#fff2c4"/>'


def lantern(x: float, y: float, s: float = 1) -> str:
    inside = line("M0,-34 L0,-16", INK, 2.4) + path("M-17,-2 L0,-18 L17,-2 Z", RED)
    inside += box(-14, -2, 28, 38, "#f8cf6b", 2) + line("M-5,-1 v36 M6,-1 v36", RUST, 2) + box(-18, 36, 36, 6, RED, 2)
    return put(x, y, s, f'<circle cx="0" cy="18" r="56" fill="url(#flame)"/>{inside}')


def bookcart() -> tuple[int, int, str]:
    """Explore: a bookseller's hand cart under a striped awning, the bird on its roof."""
    p = [glow(350, 285, 280), shadow(350, 540, 260, 11)]
    p.append(line("M128,470 L46,412", DARKWOOD, 11))
    p += [box(158, 190, 11, 200, WOOD, 3), box(531, 190, 11, 200, WOOD, 3)]
    # Books: a row standing at the back, some lying on the tray.
    x = 184
    for w, h, c in ((26, 104, TEAL), (22, 90, GOLD), (30, 112, RED), (20, 96, PLUM), (28, 106, BLUE), (24, 86, "#d98b4a")):
        p.append(standing(x, 390, w, h, c, CREAM if c == GOLD else GOLD))
        x += w + 2
    p.append(standing(x + 12, 390, 22, 94, DEEP, GOLD, 10))
    p += [lying(388, 362, 132, 28, RUST), lying(398, 336, 116, 26, TEAL, pages=True), lying(404, 312, 96, 24, GOLD)]
    p += [box(120, 390, 460, 26, WOOD, 5), box(132, 416, 436, 62, "#9c6f52", 5)]
    p.append(line("M150,436 H550 M150,458 H550", DARKWOOD, 1.8))
    p.append(line("M140,430 q26,22 52,0 q26,22 52,0 q26,22 52,0 q26,22 52,0 q26,22 52,0 q26,22 52,0 q26,22 52,0 q26,22 52,0", GOLD, 3, False))
    for wheel in (218, 482):
        p += [oval(wheel, 482, 56, 56, WOOD, 3), oval(wheel, 482, 43, 43, "#f1ddbb", 2.4)]
        for i in range(8):
            a = math.pi * i / 4
            p.append(line(f"M{wheel},{482} L{wheel + 43 * math.cos(a):.0f},{482 + 43 * math.sin(a):.0f}", DARKWOOD, 5, False))
        p.append(oval(wheel, 482, 11, 11, RED, 2.4))
    # Awning, in stripes with a scalloped edge.
    for i in range(8):
        a, b = 170 + i * 45, 170 + (i + 1) * 45
        c, d = 128 + i * 55.5, 128 + (i + 1) * 55.5
        fill = RED if i % 2 == 0 else CREAM
        m = (c + d) / 2
        p.append(path(f"M{a},118 L{b},118 L{d},196 Q{m},226 {c},196 Z", fill, 2.2))
    p += [lantern(150, 250, 0.95), leaf(562, 392, 0.62, 28), leaf(574, 396, 0.5, 62, PALELEAF)]
    p.append(put(300, 3, 0.4, kingfisher()))
    p += [star(74, 200), star(628, 150, 11), star(652, 330, 7), star(96, 330, 7), star(560, 74, 8)]
    return 700, 570, "".join(p)


def gramophone() -> tuple[int, int, str]:
    """Listen: a gramophone with a brass horn, the bird beside it."""
    p = [glow(360, 268, 264), shadow(340, 516, 290, 11)]
    p.append(path("M394,356 C392,296 408,262 450,238 L474,268 C444,288 432,312 432,356 Z", OCHRE))
    horn = "M440,246 C420,170 430,96 486,36 C560,40 640,102 650,190 C590,232 520,262 466,276 Z"
    p.append(path(horn, GOLD, 3))
    p.append(line("M452,262 C470,180 480,110 500,46 M458,268 C510,190 550,130 580,82 M464,272 C540,230 590,190 632,146", RUST, 2))
    p.append(piece('<ellipse cx="570" cy="112" rx="38" ry="112" transform="rotate(-46 570 112)"', "#b9772a", 3))
    p.append(piece('<ellipse cx="570" cy="112" rx="24" ry="92" transform="rotate(-46 570 112)"', "#8a4f22", 1.6))
    p += [oval(330, 372, 124, 24, "#2e2723", 3), oval(330, 370, 92, 16, "#453a33", 1.4), oval(330, 369, 34, 7, RED, 1.6)]
    p.append(line("M412,350 L368,366", "#8d8377", 6, False))
    p += [box(186, 386, 288, 94, WOOD, 8, 3), box(172, 478, 316, 24, DARKWOOD, 6, 3), box(178, 378, 304, 16, DARKWOOD, 5)]
    p.append(path("M250,434 q40,-34 80,0 q-40,34 -80,0 Z", GOLD, 2))
    p.append(line("M350,434 h84 M226,434 h-22 M350,446 h62", GOLD, 3, False))
    p.append(line("M474,436 h34 v-24 h22", OCHRE, 6, False))
    p.append(oval(534, 410, 9, 9, RED))
    p += [lying(22, 474, 158, 30, TEAL, pages=True), lying(34, 444, 138, 30, RED)]
    p.append(put(48, 200, 0.84, kingfisher(asleep=True)))
    for x, y, s in ((300, 92, 1.0), (372, 150, 0.8), (262, 190, 0.7), (352, 44, 0.7)):
        note = f'<ellipse cx="0" cy="0" rx="13" ry="10" transform="rotate(-18)" class="head"/>'
        note += f'<path d="M11,-4 V-52 q22,8 18,28" fill="none" class="note" stroke-width="5" stroke-linecap="round"/>'
        p.append(put(x, y, s, note))
    p += [marigold(560, 484, 30), leaf(590, 506, 0.55, 70), leaf(540, 510, 0.45, -70, PALELEAF)]
    p += [star(40, 120), star(676, 300, 10), star(650, 380, 7), star(214, 60, 8)]
    return 700, 540, "".join(p)


def desk() -> tuple[int, int, str]:
    """PDF tools: a binder's table, with sheets, scissors, thread and a ruler."""
    p = [glow(340, 212, 210), shadow(340, 402, 250, 11)]
    p.append(put(214, 150, 1, box(-92, -98, 190, 246, PAPER, 5), -9))
    p.append(put(270, 150, 1, box(-92, -104, 190, 250, CREAM, 5), 4))
    sheet = box(-92, -108, 190, 254, PAPER, 5)
    for i, w in enumerate((118, 142, 134, 146, 96, 140, 128, 60)):
        sheet += line(f"M-68,{-48 + i * 20} h{w}", "#9a8a74", 2.4)
    sheet += f'<rect x="-68" y="-84" width="96" height="16" rx="4" fill="{RED}" opacity=".85"/>'
    p.append(put(262, 162, 1, sheet, -2))
    p.append(line("M330,38 v44 a11,11 0 0 1 -22,0 v-50 a16,16 0 0 1 32,0 v54", "#6f7d8c", 4.4, False))
    # Scissors.
    blades = ""
    for side in (-1, 1):
        half = path("M-7,-6 L-3,-158 Q9,-120 9,-4 L7,30 Q6,44 0,48 L-9,44 Z", "#c3cdd4" if side < 0 else "#dbe3e7")
        half += oval(-2, 76, 21, 31, RED, 3) + oval(-2, 76, 11, 20, CREAM, 2)
        blades += put(0, 0, 1, half, side * 15, flip=side > 0)
    blades += oval(0, 0, 6, 6, OCHRE, 2)
    p.append(put(470, 232, 1.0, blades, 20))
    # Thread and needle.
    p += [box(536, 292, 74, 82, TEAL, 6), oval(573, 292, 46, 12, WOOD), oval(573, 376, 46, 12, WOOD)]
    p.append(line("M537,312 q36,12 72,0 M537,328 q36,12 72,0 M537,344 q36,12 72,0", "#0f4a42", 2.2))
    p.append(line("M609,322 C660,318 664,250 622,236 C586,224 596,180 640,176", TEAL, 3.4, False))
    p.append(line("M634,186 L668,120", "#7b8894", 4.6, False))
    ruler = box(0, 0, 330, 34, GOLD, 4)
    for i in range(1, 22):
        ruler += line(f"M{i * 15},1 v{16 if i % 5 == 0 else 9}", INK, 1.8, False)
    p.append(put(120, 352, 1, ruler, 3))
    p += [leaf(112, 392, 0.7, -34), leaf(96, 396, 0.52, -72, PALELEAF)]
    p += [star(72, 120), star(520, 60, 10), star(690, 300, 7), star(396, 30, 7)]
    return 720, 430, "".join(p)


def shelf() -> tuple[int, int, str]:
    """Library: a shelf of books with a trailing plant, the bird asleep on a pile."""
    p = [glow(430, 188, 186)]
    x = 60
    books = ((30, 142, TEAL), (24, 122, GOLD), (36, 156, RED), (26, 132, BLUE), (22, 112, "#d98b4a"), (32, 148, PLUM), (28, 126, DEEP))
    for w, h, c in books:
        p.append(standing(x, 270, w, h, c, CREAM if c == GOLD else GOLD))
        x += w + 2
    p += [standing(x + 24, 270, 26, 134, RUST, GOLD, 11)]
    p += [lying(356, 236, 176, 34, RED), lying(368, 206, 154, 30, TEAL, pages=True), lying(376, 178, 138, 28, GOLD)]
    p.append(put(396, 19, 0.555, kingfisher(asleep=True)))
    # A plant that hangs over the edge.
    p.append(path("M592,206 h82 l-12,64 h-58 Z", "#d0703f"))
    p.append(box(586, 194, 94, 17, "#de8450", 4))
    for lx, ly, s, t in ((632, 196, 0.8, 0), (618, 198, 0.75, -36), (648, 198, 0.75, 38), (606, 200, 0.6, -70), (662, 200, 0.62, 74)):
        p.append(leaf(lx, ly, s, t, LEAF if s > 0.7 else PALELEAF))
    p.append(line("M664,206 C704,214 706,270 698,340", LEAF, 3.6, False))
    for ly, t in ((238, 110), (262, -110), (290, 112), (316, -112), (344, 168)):
        p.append(leaf(702, ly, 0.36, t, PALELEAF if t < 0 else LEAF))
    p += [box(28, 270, 690, 20, WOOD, 4, 3)]
    p += [path("M92,290 h26 v18 q0,14 -14,14 h-12 Z", DARKWOOD), path("M610,290 h26 v32 h-12 q-14,0 -14,-14 Z", DARKWOOD)]
    p += [star(330, 60), star(572, 70, 10), star(34, 90, 8), star(300, 130, 6)]
    return 740, 380, "".join(p)


def chai() -> tuple[int, int, str]:
    """Settings: chai, spectacles and a small lamp at the end of the day."""
    p = [glow(330, 212, 210), shadow(330, 402, 250, 11)]
    p += [lying(120, 344, 300, 48, TEAL, pages=True), lying(142, 300, 262, 44, RED)]
    p.append(oval(236, 296, 86, 14, "#c5583a"))
    p.append(path("M186,146 L200,284 Q202,294 214,294 H258 Q270,294 272,284 L286,146 Z", "#f4ead8"))
    p.append(path("M190,176 L201,280 Q203,289 214,289 H258 Q269,289 271,280 L282,176 Z", "#b8703a", 0))
    p.append(oval(236, 176, 46, 8, "#d39257", 1.4))
    p.append(line("M206,186 L213,276 M224,188 L227,282 M248,188 L245,282 M266,186 L259,276", "#8c4f25", 2.4))
    p.append(oval(236, 146, 50, 9, "none", 2.6))
    p.append(line("M214,126 c-16,-22 14,-34 0,-60 M238,122 c-16,-26 16,-38 0,-70 M262,126 c-14,-20 14,-34 2,-54", "#b59d7f", 4, False))
    # Spectacles, resting open on the book.
    p.append(line("M316,292 C330,262 344,252 362,250 M462,284 C488,268 506,262 528,268", OCHRE, 4.6, False))
    p.append(piece('<circle cx="350" cy="286" r="31"', "#dcebee", 5, OCHRE))
    p.append(piece('<circle cx="430" cy="290" r="31"', "#dcebee", 5, OCHRE))
    p.append(line("M381,284 q10,-11 18,2", OCHRE, 5, False))
    p.append(line("M334,274 q8,-10 18,-9 M414,278 q8,-10 18,-9", "#ffffff", 3.4, False))
    p.append(path("M474,352 C478,398 582,398 588,352 C560,342 502,342 474,352 Z", "#c1502c"))
    p.append(oval(531, 352, 54, 9, "#e5a63e", 1.8))
    p.append(flame(560, 352, 1.15))
    p.append(line("M500,374 l8,-2 M526,379 l9,0 M553,374 l8,-3", GOLD, 3, False))
    p += [leaf(120, 392, 0.62, -38), leaf(106, 396, 0.48, -76, PALELEAF)]
    p += [star(92, 150), star(420, 110, 10), star(630, 220, 8), star(146, 70, 7)]
    return 680, 430, "".join(p)


def parcel() -> tuple[int, int, str]:
    """Free books: a pile tied with string, a tag and a marigold on it."""
    p = [glow(292, 208, 206), shadow(300, 392, 210, 11)]
    p += [lying(120, 326, 340, 56, TEAL, pages=True), lying(140, 274, 306, 52, RED), lying(128, 226, 322, 48, BLUE, pages=True)]
    p += [lying(154, 180, 276, 46, GOLD)]
    p.append(line("M284,178 V382 M300,178 V382", "#a77b4a", 5, False))
    p.append(line("M292,178 C250,120 200,132 214,160 C224,180 268,180 292,178 C316,180 366,176 374,152 C382,124 330,122 292,178", "#a77b4a", 6, False))
    p.append(line("M292,178 C276,204 262,210 246,226 M292,178 C310,204 322,208 342,220", "#a77b4a", 5, False))
    p.append(line("M342,220 q30,10 46,36", "#a77b4a", 3, False))
    p.append(put(396, 262, 1, path("M-30,0 L-14,-22 H52 V54 H-30 Z", CREAM) + oval(-12, -4, 5, 5, RED, 1.4)
                 + path("M12,38 C-14,18 -4,0 12,12 C28,0 38,18 12,38 Z", RED, 1.6), 12))
    p += [marigold(292, 170, 33), leaf(330, 172, 0.5, 72), leaf(254, 172, 0.46, -74, PALELEAF)]
    p += [star(84, 150), star(500, 160, 10), star(470, 80, 7), star(130, 70, 8)]
    return 580, 420, "".join(p)


PICTURES = {f.__name__: f for f in (bookcart, gramophone, desk, shelf, chai, parcel)}

LIGHT = {"glow": "#f6c65a", "bright": ".40", "faint": ".16"}
DARK = {"glow": "#ecc88a", "bright": ".52", "faint": ".20"}
LIGHT_STYLE = f".ground{{fill:#6b4a2c;opacity:.26}} .head{{fill:{TEAL}}} .note{{stroke:{TEAL}}}"
DARK_STYLE = ".ground{fill:#d9b27c;opacity:.30} .head{fill:#59b3a4} .note{stroke:#59b3a4}"


def main() -> None:
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    for seed, (name, draw) in enumerate(PICTURES.items(), 3):
        w, h, inside = draw()
        for suffix, colours, style in (("", LIGHT, LIGHT_STYLE), ("_dark", DARK, DARK_STYLE)):
            defs = DEFS.format(seed=seed, seed2=seed + 20, seed3=seed + 40, **colours)
            svg = f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">'
            svg += f"<style>{style}</style><defs>{defs}</defs>{inside}</svg>\n"
            (out / f"{name}{suffix}.svg").write_text(svg, encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
