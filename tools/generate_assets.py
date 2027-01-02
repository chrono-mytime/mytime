#!/usr/bin/env python3
"""Generate pixel-art textures and JSON resources for the My Time mod."""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/mytime"
TEXTURES = ASSETS / "textures"

def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))

def scale(c, f):
    return tuple(max(0, min(255, int(round(v * f)))) for v in c)

OUTLINE = (10, 14, 22)
STEEL_DARK = (25, 33, 46)
STEEL_PANEL = (45, 57, 76)
STEEL_LIGHT = (86, 104, 130)
STEEL_BRIGHT = (170, 186, 208)
STEEL_HI = (214, 224, 238)
COPPER = (176, 107, 61)
COPPER_DARK = (108, 62, 38)
GLASS = (11, 17, 27)
WHITE = (245, 249, 255)

TIER_ACCENTS = {
    1: (150, 170, 194),
    2: (63, 207, 122),
    3: (54, 169, 240),
    4: (176, 108, 245),
    5: (255, 194, 71),
}

def p(img, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16:
        img.putpixel((x, y), (c[0], c[1], c[2], 255))

def rect(img, x0, y0, x1, y1, c):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            p(img, x, y, c)

def draw_pips(img, tier, accent, y=12):
    for i in range(5):
        x = 5 + i
        if i < tier:
            p(img, x, y, mix(accent, WHITE, 0.35))
        else:
            p(img, x, y, (20, 27, 39))

def draw_generator_base():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    # outline and casing
    rect(img, 0, 0, 15, 15, OUTLINE)
    rect(img, 1, 1, 14, 14, STEEL_PANEL)
    # bevel edges
    for x in range(1, 15):
        p(img, x, 1, STEEL_LIGHT)
        p(img, x, 14, STEEL_DARK)
    for y in range(1, 15):
        p(img, 1, y, STEEL_LIGHT)
        p(img, 14, y, STEEL_DARK)
    # copper coils top/bottom
    for x in range(2, 14):
        p(img, x, 2, COPPER)
        p(img, x, 13, COPPER)
    for x in (5, 10):
        p(img, x, 2, COPPER_DARK)
        p(img, x, 13, COPPER_DARK)
    p(img, 2, 2, mix(COPPER, WHITE, 0.25))
    # side vents
    for y in (5, 6, 7, 8, 9, 10):
        c = (16, 23, 34) if y % 2 == 1 else STEEL_LIGHT
        p(img, 1, y, c); p(img, 2, y, c)
        p(img, 13, y, c); p(img, 14, y, c)
    # rivets
    for (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):
        p(img, x, y, STEEL_BRIGHT)
    return img

def draw_core(img, accent, lit):
    # frame
    rect(img, 4, 4, 11, 11, GLASS)
    rect(img, 5, 5, 10, 10, mix(GLASS, accent, 0.45) if lit else mix(GLASS, accent, 0.22))
    if lit:
        rect(img, 6, 6, 9, 9, accent)
        rect(img, 7, 7, 8, 8, mix(accent, WHITE, 0.7))
        p(img, 6, 6, mix(accent, WHITE, 0.45))
        p(img, 9, 9, mix(accent, WHITE, 0.25))
        p(img, 6, 9, scale(accent, 0.85))
        p(img, 9, 6, scale(accent, 0.85))
    else:
        rect(img, 6, 6, 9, 9, mix(GLASS, accent, 0.28))
        p(img, 7, 7, mix(GLASS, accent, 0.45))
        p(img, 8, 8, mix(GLASS, accent, 0.45))
    for (x, y) in ((4, 4), (11, 4), (4, 11), (11, 11)):
        p(img, x, y, STEEL_BRIGHT)

def make_generator_side(tier, lit):
    accent = TIER_ACCENTS[tier]
    img = draw_generator_base()
    draw_core(img, accent, lit)
    if lit:
        # glow leaking onto the frame and coils
        p(img, 3, 5, mix(accent, STEEL_PANEL, 0.55))
        p(img, 12, 5, mix(accent, STEEL_PANEL, 0.55))
        p(img, 3, 10, mix(accent, STEEL_PANEL, 0.35))
        p(img, 12, 10, mix(accent, STEEL_PANEL, 0.35))
    draw_pips(img, tier, accent)
    return img

def make_generator_top(tier, lit):
    accent = TIER_ACCENTS[tier]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 0, 0, 15, 15, OUTLINE)
    rect(img, 1, 1, 14, 14, STEEL_PANEL)
    for x in range(1, 15):
        p(img, x, 1, STEEL_LIGHT)
        p(img, x, 14, STEEL_DARK)
    for y in range(1, 15):
        p(img, 1, y, STEEL_LIGHT)
        p(img, 14, y, STEEL_DARK)
    for x in range(2, 14):
        p(img, x, 2, COPPER)
        p(img, x, 13, COPPER)
    for (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):
        p(img, x, y, STEEL_BRIGHT)

    # octagonal fan housing
    rect(img, 4, 3, 11, 12, GLASS)
    rect(img, 3, 4, 12, 11, GLASS)
    inner_bg = mix(GLASS, accent, 0.50) if lit else mix(GLASS, accent, 0.20)
    rect(img, 5, 4, 10, 11, inner_bg)
    rect(img, 4, 5, 11, 10, inner_bg)

    # four fan blades
    blade = mix(STEEL_DARK, GLASS, 0.2) if not lit else mix(accent, GLASS, 0.55)
    for (x, y) in ((5, 5), (6, 5), (10, 5), (9, 5), (5, 10), (6, 10), (10, 10), (9, 10),
                   (5, 6), (5, 9), (10, 6), (10, 9), (6, 6), (9, 9)):
        p(img, x, y, blade)
    # hub
    rect(img, 7, 7, 8, 8, mix(accent, WHITE, 0.75) if lit else mix(accent, GLASS, 0.45))
    if lit:
        p(img, 6, 7, mix(accent, WHITE, 0.35))
        p(img, 9, 8, mix(accent, WHITE, 0.35))
        p(img, 3, 3, mix(accent, STEEL_LIGHT, 0.35))
        p(img, 12, 12, mix(accent, STEEL_LIGHT, 0.35))
    for (x, y) in ((3, 3), (12, 3), (3, 12), (12, 12)):
        p(img, x, y, STEEL_BRIGHT)
    return img

def diamond_shape(img, cx_left, top, accent):
    """Draw a small gem centered around x=cx_left..cx_left+1."""
    # 4x5 gem: rows widths 2,4,4,2
    rect(img, cx_left, top, cx_left + 1, top, mix(accent, WHITE, 0.55))
    rect(img, cx_left - 1, top + 1, cx_left + 2, top + 3, accent)
    rect(img, cx_left, top + 4, cx_left + 1, top + 4, scale(accent, 0.75))
    p(img, cx_left - 1, top + 1, mix(accent, WHITE, 0.35))
    p(img, cx_left + 1, top + 2, mix(accent, WHITE, 0.75))
    p(img, cx_left, top + 3, scale(accent, 0.65))

def make_tier_core(tier):
    accent = TIER_ACCENTS[tier]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    # octagonal dark casing
    rect(img, 3, 1, 12, 14, OUTLINE)
    rect(img, 2, 2, 13, 13, OUTLINE)
    rect(img, 1, 4, 14, 11, OUTLINE)
    rect(img, 3, 2, 12, 13, STEEL_DARK)
    rect(img, 2, 3, 13, 12, STEEL_PANEL)
    rect(img, 3, 3, 12, 3, STEEL_LIGHT)
    rect(img, 3, 12, 12, 12, (26, 35, 49))
    # corner prongs with accent
    for (x, y) in ((2, 3), (13, 3), (2, 12), (13, 12), (3, 2), (12, 2), (3, 13), (12, 13)):
        p(img, x, y, STEEL_BRIGHT)
    for (x, y) in ((1, 5), (1, 10), (14, 5), (14, 10)):
        p(img, x, y, mix(accent, WHITE, 0.25))
    # glow socket
    rect(img, 5, 4, 10, 10, mix(GLASS, accent, 0.35))
    diamond_shape(img, 7, 5, accent)
    # pips indicating target tier along the bottom
    for i in range(5):
        x = 4 + i
        if i < tier:
            p(img, x, 11, mix(accent, WHITE, 0.55))
        else:
            p(img, x, 11, (18, 25, 36))
    return img

def make_capacity_upgrade():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    # battery terminal
    rect(img, 5, 1, 10, 3, OUTLINE)
    rect(img, 6, 2, 9, 2, STEEL_BRIGHT)
    # battery body outline
    rect(img, 2, 3, 13, 14, OUTLINE)
    rect(img, 3, 4, 12, 13, (58, 46, 32))
    # three charge cells (gold -> orange)
    rect(img, 4, 5, 11, 6, (255, 217, 102))
    rect(img, 4, 8, 11, 9, (255, 170, 64))
    rect(img, 4, 11, 11, 12, (226, 116, 48))
    for y in (5, 8, 11):
        p(img, 4, y, (255, 247, 214))
    # positive terminal mark
    p(img, 13, 5, (255, 228, 140))
    return img

def make_efficiency_upgrade():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    # flame layers, centered
    outer = (208, 66, 28)
    mid = (255, 137, 42)
    inner = (255, 214, 92)
    core = (255, 248, 220)
    rows = [
        (8, 1, 8, 2, outer),
        (7, 2, 9, 3, outer),
        (6, 3, 9, 5, outer),
        (5, 4, 10, 7, outer),
        (4, 6, 11, 10, outer),
        (3, 8, 12, 12, outer),
        (4, 12, 11, 14, outer),
    ]
    for x0, y0, x1, y1, c in rows:
        rect(img, x0, y0, x1, y1, c)
    rect(img, 8, 4, 8, 6, mid)
    rect(img, 6, 6, 9, 9, mid)
    rect(img, 5, 8, 10, 12, mid)
    rect(img, 6, 12, 9, 13, mid)
    rect(img, 7, 8, 8, 12, inner)
    rect(img, 7, 10, 8, 13, inner)
    rect(img, 7, 11, 8, 13, core)
    # sparks
    p(img, 12, 3, mid); p(img, 13, 4, inner)
    p(img, 3, 4, mid); p(img, 2, 5, inner)
    return img

def make_io_upgrade():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 1, 1, 14, 14, OUTLINE)
    rect(img, 2, 2, 13, 13, STEEL_DARK)
    rect(img, 2, 2, 13, 2, STEEL_LIGHT)
    rect(img, 2, 13, 13, 13, (18, 25, 36))
    # cyan arrow pointing right (input), top half
    cyan = (80, 224, 190)
    for x in range(3, 10):
        p(img, x, 5, cyan); p(img, x, 6, cyan)
    for i in range(4):
        p(img, 9 + i, 5 - i, cyan)
        p(img, 9 + i, 6 + i, cyan)
    p(img, 3, 5, WHITE); p(img, 3, 6, WHITE)
    # orange arrow pointing left (output), bottom half
    orange = (255, 170, 72)
    for x in range(6, 13):
        p(img, x, 10, orange); p(img, x, 11, orange)
    for i in range(4):
        p(img, 6 - i, 10 - i, orange)
        p(img, 6 - i, 11 + i, orange)
    p(img, 12, 10, WHITE); p(img, 12, 11, WHITE)
    return img

TEAL = (56, 217, 230)
TEAL_BRIGHT = (190, 248, 255)
TEAL_DARK = (18, 82, 96)
BOLT_PATTERN = [
    "...##.",
    "..##..",
    ".###..",
    "..###.",
    "...##.",
    "..##..",
]

def make_cell_side(lit):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 0, 0, 15, 15, OUTLINE)
    # deep slate casing
    casing = (34, 48, 65)
    rect(img, 1, 1, 14, 14, casing)
    for x in range(1, 15):
        p(img, x, 1, (84, 108, 138))
        p(img, x, 14, (20, 29, 42))
    for y in range(1, 15):
        p(img, 1, y, (84, 108, 138))
        p(img, 14, y, (20, 29, 42))
    # hazard-like teal corner brackets
    accent = TEAL_BRIGHT if lit else TEAL_DARK
    for (x, y) in ((2, 2), (3, 2), (2, 3), (13, 2), (12, 2), (13, 3),
                   (2, 13), (3, 13), (2, 12), (13, 13), (12, 13), (13, 12)):
        p(img, x, y, accent)
    # side vents
    for y in (6, 8, 10):
        for x in (2, 3, 12, 13):
            p(img, x, y, (14, 21, 31))
    for y in (5, 7, 9, 11):
        for x in (2, 3, 12, 13):
            p(img, x, y, (58, 78, 104))
    # central energy chamber
    rect(img, 4, 4, 11, 11, GLASS)
    if lit:
        rect(img, 5, 5, 10, 10, (17, 112, 128))
        rect(img, 5, 5, 10, 5, (98, 235, 245))
        rect(img, 5, 5, 5, 10, (72, 212, 228))
        rect(img, 10, 5, 10, 10, (24, 150, 168))
        p(img, 6, 6, TEAL_BRIGHT); p(img, 9, 6, TEAL_BRIGHT)
        p(img, 6, 9, TEAL_BRIGHT); p(img, 9, 9, TEAL_BRIGHT)
        bolt_color = WHITE
        # glow leaking to the frame
        for (x, y) in ((3, 4), (12, 4), (3, 11), (12, 11)):
            p(img, x, y, (30, 128, 146))
    else:
        rect(img, 5, 5, 10, 10, (17, 39, 50))
        rect(img, 6, 6, 9, 9, (21, 56, 68))
        bolt_color = (46, 112, 124)
    for row, line in enumerate(BOLT_PATTERN):
        for col, ch in enumerate(line):
            if ch == "#":
                p(img, 5 + col, 5 + row, bolt_color)
    for (x, y) in ((4, 4), (11, 4), (4, 11), (11, 11)):
        p(img, x, y, STEEL_BRIGHT)
    return img

def make_cell_top(lit):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 0, 0, 15, 15, OUTLINE)
    casing = (34, 48, 65)
    rect(img, 1, 1, 14, 14, casing)
    for x in range(1, 15):
        p(img, x, 1, (84, 108, 138))
        p(img, x, 14, (20, 29, 42))
    for y in range(1, 15):
        p(img, 1, y, (84, 108, 138))
        p(img, 14, y, (20, 29, 42))
    accent = TEAL_BRIGHT if lit else TEAL_DARK
    for (x, y) in ((2, 2), (3, 2), (2, 3), (13, 2), (12, 2), (13, 3),
                   (2, 13), (3, 13), (2, 12), (13, 13), (12, 13), (13, 12)):
        p(img, x, y, accent)
    # circular/octagonal power core
    rect(img, 4, 3, 11, 12, GLASS)
    rect(img, 3, 4, 12, 11, GLASS)
    inner = (17, 112, 128) if lit else (17, 39, 50)
    rect(img, 5, 4, 10, 11, inner)
    rect(img, 4, 5, 11, 10, inner)
    ring = TEAL_BRIGHT if lit else (46, 112, 124)
    # ring pixels
    for (x, y) in ((5, 4), (6, 4), (9, 4), (10, 4), (4, 5), (4, 10), (11, 5), (11, 10),
                   (5, 11), (6, 11), (9, 11), (10, 11), (7, 5), (8, 5), (7, 10), (8, 10)):
        p(img, x, y, ring)
    center = WHITE if lit else (70, 140, 152)
    rect(img, 7, 7, 8, 8, center)
    if lit:
        for (x, y) in ((6, 6), (9, 6), (6, 9), (9, 9)):
            p(img, x, y, TEAL_BRIGHT)
        p(img, 3, 3, (34, 140, 158)); p(img, 12, 12, (34, 140, 158))
    for (x, y) in ((3, 3), (12, 3), (3, 12), (12, 12)):
        p(img, x, y, STEEL_BRIGHT)
    return img

WIND_CASE = (58, 78, 102)
WIND_CASE_DARK = (34, 47, 64)
WIND_CASE_LIGHT = (108, 134, 164)

def make_wind_side(tier, lit):
    accent = TIER_ACCENTS[tier]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 0, 0, 15, 15, OUTLINE)
    rect(img, 1, 1, 14, 14, WIND_CASE)
    for x in range(1, 15):
        p(img, x, 1, WIND_CASE_LIGHT)
        p(img, x, 14, WIND_CASE_DARK)
    for y in range(1, 15):
        p(img, 1, y, WIND_CASE_LIGHT)
        p(img, 14, y, WIND_CASE_DARK)
    # top and bottom structural rails
    for x in range(2, 14):
        p(img, x, 2, mix(WIND_CASE_LIGHT, WHITE, 0.25))
        p(img, x, 13, WIND_CASE_DARK)
    # rivets
    for (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):
        p(img, x, y, STEEL_BRIGHT)

    # rotor housing (octagon)
    rect(img, 4, 4, 11, 11, GLASS)
    rect(img, 3, 5, 12, 10, GLASS)
    inner_bg = mix(GLASS, accent, 0.50) if lit else mix(GLASS, accent, 0.18)
    rect(img, 5, 5, 10, 10, inner_bg)
    rect(img, 4, 6, 11, 9, inner_bg)

    # three rotor blades: one pointing up, two pointing down-left / down-right
    blade = mix(accent, WHITE, 0.55) if lit else STEEL_BRIGHT
    blade_dark = mix(accent, GLASS, 0.5) if lit else STEEL_LIGHT
    for (x, y) in ((7, 2), (8, 2), (7, 3), (8, 3), (7, 4), (8, 4), (6, 3), (9, 3), (6, 4), (9, 4)):
        p(img, x, y, blade if x in (7, 8) else blade_dark)
    for i in range(4):
        p(img, 6 - i, 8 + i, blade_dark)
        p(img, 5 - i, 9 + i, blade)
        p(img, 9 + i, 8 + i, blade_dark)
        p(img, 10 + i, 9 + i, blade)
    for (x, y) in ((4, 11), (11, 11), (4, 10), (11, 10)):
        p(img, x, y, blade_dark)

    # hub
    rect(img, 7, 7, 8, 8, WHITE if lit else mix(accent, GLASS, 0.5))
    p(img, 7, 7, mix(accent, WHITE, 0.65) if lit else mix(accent, STEEL_LIGHT, 0.5))
    if lit:
        p(img, 3, 4, mix(accent, WIND_CASE, 0.5))
        p(img, 12, 4, mix(accent, WIND_CASE, 0.5))
        p(img, 3, 11, mix(accent, WIND_CASE, 0.35))
        p(img, 12, 11, mix(accent, WIND_CASE, 0.35))
    for (x, y) in ((4, 4), (11, 4), (4, 11), (11, 11)):
        p(img, x, y, STEEL_BRIGHT)
    draw_pips(img, tier, accent, y=12)
    return img

def make_wind_top(tier, lit):
    accent = TIER_ACCENTS[tier]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 0, 0, 15, 15, OUTLINE)
    rect(img, 1, 1, 14, 14, WIND_CASE)
    for x in range(1, 15):
        p(img, x, 1, WIND_CASE_LIGHT)
        p(img, x, 14, WIND_CASE_DARK)
    for y in range(1, 15):
        p(img, 1, y, WIND_CASE_LIGHT)
        p(img, 14, y, WIND_CASE_DARK)
    # circular intake grille
    rect(img, 4, 3, 11, 12, GLASS)
    rect(img, 3, 4, 12, 11, GLASS)
    inner = mix(GLASS, accent, 0.5) if lit else mix(GLASS, accent, 0.22)
    rect(img, 5, 4, 10, 11, inner)
    rect(img, 4, 5, 11, 10, inner)
    ring = mix(accent, WHITE, 0.35) if lit else mix(accent, GLASS, 0.55)
    for (x, y) in ((5, 4), (6, 4), (9, 4), (10, 4), (4, 5), (4, 10), (11, 5), (11, 10),
                   (5, 11), (6, 11), (9, 11), (10, 11), (7, 5), (8, 5), (7, 10), (8, 10)):
        p(img, x, y, ring)
    rect(img, 7, 7, 8, 8, WHITE if lit else mix(accent, GLASS, 0.45))
    # cross vanes
    for (x, y) in ((7, 6), (8, 6), (7, 9), (8, 9), (6, 7), (6, 8), (9, 7), (9, 8)):
        p(img, x, y, mix(accent, GLASS, 0.6) if lit else STEEL_LIGHT)
    if lit:
        p(img, 3, 3, mix(accent, WIND_CASE_LIGHT, 0.5))
        p(img, 12, 12, mix(accent, WIND_CASE_LIGHT, 0.5))
    for (x, y) in ((3, 3), (12, 3), (3, 12), (12, 12)):
        p(img, x, y, STEEL_BRIGHT)
    draw_pips(img, tier, accent, y=2)
    return img

def make_speed_upgrade():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 1, 1, 14, 14, OUTLINE)
    rect(img, 2, 2, 13, 13, STEEL_DARK)
    rect(img, 2, 2, 13, 2, STEEL_LIGHT)
    rect(img, 2, 13, 13, 13, (18, 25, 36))
    gold = (255, 214, 92)
    gold_hi = (255, 247, 214)
    # lightning bolt
    bolt = [
        (8, 3, 10, 3), (7, 4, 9, 4), (6, 5, 9, 5), (5, 6, 9, 6),
        (6, 7, 9, 7), (7, 8, 9, 8), (6, 9, 8, 9), (5, 10, 7, 10), (5, 11, 6, 11)
    ]
    for x0, y0, x1, y1 in bolt:
        rect(img, x0, y0, x1, y1, gold)
    p(img, 8, 3, gold_hi); p(img, 7, 4, gold_hi); p(img, 6, 5, gold_hi); p(img, 5, 6, gold_hi)
    # speed streaks
    cyan = (86, 224, 240)
    for x in (3, 4):
        p(img, x, 7, cyan)
        p(img, x, 9, cyan)
    p(img, 3, 5, cyan); p(img, 4, 6, cyan)
    p(img, 3, 11, cyan); p(img, 4, 10, cyan)
    return img

def cell_palette(tier):
    if tier == 1:
        return TEAL, TEAL_BRIGHT, TEAL_DARK
    accent = TIER_ACCENTS[tier]
    return accent, mix(accent, WHITE, 0.55), scale(accent, 0.4)

def make_cell_side(lit, tier=1):
    accent, bright, dark = cell_palette(tier)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 0, 0, 15, 15, OUTLINE)
    # deep slate casing
    casing = (34, 48, 65)
    rect(img, 1, 1, 14, 14, casing)
    for x in range(1, 15):
        p(img, x, 1, (84, 108, 138))
        p(img, x, 14, (20, 29, 42))
    for y in range(1, 15):
        p(img, 1, y, (84, 108, 138))
        p(img, 14, y, (20, 29, 42))
    # hazard-like teal corner brackets
    bracket = bright if lit else dark
    for (x, y) in ((2, 2), (3, 2), (2, 3), (13, 2), (12, 2), (13, 3),
                   (2, 13), (3, 13), (2, 12), (13, 13), (12, 13), (13, 12)):
        p(img, x, y, bracket)
    # side vents
    for y in (6, 8, 10):
        for x in (2, 3, 12, 13):
            p(img, x, y, (14, 21, 31))
    for y in (5, 7, 9, 11):
        for x in (2, 3, 12, 13):
            p(img, x, y, (58, 78, 104))
    # central energy chamber
    rect(img, 4, 4, 11, 11, GLASS)
    if lit:
        rect(img, 5, 5, 10, 10, scale(accent, 0.55))
        rect(img, 5, 5, 10, 5, mix(accent, WHITE, 0.35))
        rect(img, 5, 5, 5, 10, mix(accent, WHITE, 0.15))
        rect(img, 10, 5, 10, 10, scale(accent, 0.68))
        p(img, 6, 6, bright); p(img, 9, 6, bright)
        p(img, 6, 9, bright); p(img, 9, 9, bright)
        bolt_color = WHITE
        # glow leaking to the frame
        for (x, y) in ((3, 4), (12, 4), (3, 11), (12, 11)):
            p(img, x, y, scale(accent, 0.62))
    else:
        rect(img, 5, 5, 10, 10, mix(GLASS, accent, 0.22))
        rect(img, 6, 6, 9, 9, mix(GLASS, accent, 0.32))
        bolt_color = mix(GLASS, accent, 0.5)
    for row, line in enumerate(BOLT_PATTERN):
        for col, ch in enumerate(line):
            if ch == "#":
                p(img, 5 + col, 5 + row, bolt_color)
    for (x, y) in ((4, 4), (11, 4), (4, 11), (11, 11)):
        p(img, x, y, STEEL_BRIGHT)
    draw_pips(img, tier, accent, y=2)
    return img

def make_cell_top(lit, tier=1):
    accent, bright, dark = cell_palette(tier)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 0, 0, 15, 15, OUTLINE)
    casing = (34, 48, 65)
    rect(img, 1, 1, 14, 14, casing)
    for x in range(1, 15):
        p(img, x, 1, (84, 108, 138))
        p(img, x, 14, (20, 29, 42))
    for y in range(1, 15):
        p(img, 1, y, (84, 108, 138))
        p(img, 14, y, (20, 29, 42))
    bracket = bright if lit else dark
    for (x, y) in ((2, 2), (3, 2), (2, 3), (13, 2), (12, 2), (13, 3),
                   (2, 13), (3, 13), (2, 12), (13, 13), (12, 13), (13, 12)):
        p(img, x, y, bracket)
    # circular/octagonal power core
    rect(img, 4, 3, 11, 12, GLASS)
    rect(img, 3, 4, 12, 11, GLASS)
    inner = scale(accent, 0.55) if lit else mix(GLASS, accent, 0.22)
    rect(img, 5, 4, 10, 11, inner)
    rect(img, 4, 5, 11, 10, inner)
    ring = bright if lit else mix(GLASS, accent, 0.5)
    # ring pixels
    for (x, y) in ((5, 4), (6, 4), (9, 4), (10, 4), (4, 5), (4, 10), (11, 5), (11, 10),
                   (5, 11), (6, 11), (9, 11), (10, 11), (7, 5), (8, 5), (7, 10), (8, 10)):
        p(img, x, y, ring)
    center = WHITE if lit else mix(GLASS, accent, 0.5)
    rect(img, 7, 7, 8, 8, center)
    if lit:
        for (x, y) in ((6, 6), (9, 6), (6, 9), (9, 9)):
            p(img, x, y, bright)
        p(img, 3, 3, scale(accent, 0.8))
        p(img, 12, 12, scale(accent, 0.8))
    for (x, y) in ((3, 3), (12, 3), (3, 12), (12, 12)):
        p(img, x, y, STEEL_BRIGHT)
    draw_pips(img, tier, accent, y=2)
    return img

SOLAR_SIDE = (44, 60, 82)
SOLAR_SIDE_DARK = (24, 34, 49)
SOLAR_SIDE_LIGHT = (96, 122, 150)
SOLAR_CELL = (20, 40, 82)
SOLAR_CELL_LIT = (36, 76, 150)
SOLAR_LINE = (86, 140, 214)
SOLAR_LINE_LIT = (140, 200, 255)

def make_solar_side(tier, lit):
    accent = TIER_ACCENTS[tier]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 0, 0, 15, 15, OUTLINE)
    rect(img, 1, 1, 14, 14, SOLAR_SIDE)
    for x in range(1, 15):
        p(img, x, 1, SOLAR_SIDE_LIGHT)
        p(img, x, 14, SOLAR_SIDE_DARK)
    for y in range(1, 15):
        p(img, 1, y, SOLAR_SIDE_LIGHT)
        p(img, 14, y, SOLAR_SIDE_DARK)
    # accent frame line near the top
    for x in range(2, 14):
        p(img, x, 3, accent if lit else mix(accent, SOLAR_SIDE, 0.55))
        p(img, x, 4, SOLAR_SIDE_DARK)
    # vents
    for y in (7, 9):
        for x in range(3, 13):
            p(img, x, y, SOLAR_SIDE_DARK if (x % 2 == 0) else (70, 92, 118))
    # corner rivets
    for (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        p(img, x, y, STEEL_BRIGHT)
    if lit:
        for (x, y) in ((2, 6), (13, 6), (2, 12), (13, 12)):
            p(img, x, y, mix(accent, WHITE, 0.3))
    draw_pips(img, tier, accent, y=12)
    return img

def make_solar_top(tier, lit):
    accent = TIER_ACCENTS[tier]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 0, 0, 15, 15, OUTLINE)
    # metal rim
    rect(img, 1, 1, 14, 14, SOLAR_SIDE)
    for x in range(1, 15):
        p(img, x, 1, SOLAR_SIDE_LIGHT)
        p(img, x, 14, SOLAR_SIDE_DARK)
    for y in range(1, 15):
        p(img, 1, y, SOLAR_SIDE_LIGHT)
        p(img, 14, y, SOLAR_SIDE_DARK)
    # solar cell area
    cell = SOLAR_CELL_LIT if lit else SOLAR_CELL
    rect(img, 2, 2, 13, 13, cell)
    line = SOLAR_LINE_LIT if lit else SOLAR_LINE
    # 2x2 big cells + grid lines
    for x in range(2, 14):
        p(img, x, 5, line if lit else mix(line, cell, 0.55))
        p(img, x, 9, line if lit else mix(line, cell, 0.55))
    for y in range(2, 14):
        p(img, 4, y, line if lit else mix(line, cell, 0.55))
        p(img, 9, y, line if lit else mix(line, cell, 0.55))
    if lit:
        for (x, y) in ((3, 3), (5, 3), (10, 3), (12, 3), (3, 6), (6, 7), (10, 7), (12, 6),
                       (3, 10), (7, 11), (11, 11), (12, 10)):
            p(img, x, y, mix(line, WHITE, 0.55))
    # accent corners
    for (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        p(img, x, y, accent if lit else mix(accent, SOLAR_SIDE, 0.55))
    draw_pips(img, tier, accent, y=14)
    return img

def make_wind_rotor(tier):
    """Spinning rotor texture: metallic blade with a tier-accent racing stripe."""
    accent = TIER_ACCENTS[tier]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    base = (150, 168, 190)
    light = (214, 228, 244)
    dark = (74, 92, 116)
    for y in range(16):
        for x in range(16):
            # diagonal metal shading
            shade = (x + y) % 8
            c = base if shade > 0 else dark
            if x == 0 or y == 0:
                c = light if (x + y) % 2 == 0 else base
            p(img, x, y, c)
    # accent stripe diagonally across the blade
    for i in range(16):
        for w in range(2):
            x = i
            y = min(15, max(0, 7 + w - (i // 3)))
            p(img, x, y, accent if (i % 2 == 0) else mix(accent, WHITE, 0.45))
    # hub mounting holes near centre row
    for (x, y) in ((7, 6), (8, 9), (6, 8), (9, 7)):
        p(img, x, y, OUTLINE)
    return img

def make_wrench():
    """16x16 pixel wrench: steel open-jaw spanner with a gold grip band."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    steel = (186, 200, 220)
    steel_dark = (96, 114, 140)
    gold = (255, 194, 71)
    # handle diagonal from bottom-left to top-right
    for i in range(9):
        x, y = 3 + i, 12 - i
        p(img, x, y, steel)
        p(img, x + 1, y, steel_dark)
    # grip band (gold) around the lower handle
    for (x, y) in ((4, 12), (5, 12), (5, 11), (6, 11)):
        p(img, x, y, gold)
        p(img, x + 1, y, scale(gold, 0.7))
    # open jaw head at top-right
    for (x, y) in ((10, 3), (11, 2), (12, 2), (13, 2), (13, 3), (12, 3), (11, 3),
                   (10, 4), (13, 4), (12, 5), (11, 5), (12, 4)):
        p(img, x, y, steel if (x + y) % 2 == 0 else steel_dark)
    p(img, 10, 2, steel)
    p(img, 11, 2, steel)
    # highlights
    p(img, 9, 4, WHITE)
    p(img, 8, 6, WHITE)
    return img

def make_pipe_texture(tier, variant="base"):
    """16x16 metal duct texture with tier accent stripes; input=cyan, output=red-orange bands."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    accent = TIER_ACCENTS[tier]
    if variant == "input":
        accent = (64, 190, 255)
    elif variant == "output":
        accent = (255, 96, 64)
    rect(img, 0, 0, 15, 15, OUTLINE)
    rect(img, 1, 1, 14, 14, STEEL_PANEL)
    rect(img, 1, 1, 14, 2, STEEL_LIGHT)
    rect(img, 1, 13, 14, 14, STEEL_DARK)
    rect(img, 1, 7, 14, 8, accent)
    rect(img, 7, 1, 8, 14, accent)
    for x in range(2, 14, 3):
        p(img, x, 4, STEEL_BRIGHT)
        p(img, x + 1, 11, STEEL_DARK)
    p(img, 2, 2, WHITE)
    return img


def make_filter_card():
    """16x16 filter card item: pale card with dark grid and a red accented border."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 2, 1, 13, 14, OUTLINE)
    rect(img, 3, 2, 12, 13, (228, 235, 246))
    rect(img, 3, 2, 12, 3, (120, 196, 255))
    for gy in (5, 8, 11):
        for gx in (5, 7, 9, 11):
            p(img, gx, gy, (54, 78, 110))
            p(img, gx + 1, gy, (54, 78, 110))
    p(img, 4, 12, (255, 104, 104))
    p(img, 5, 12, (255, 104, 104))
    p(img, 12, 2, WHITE)
    return img


def make_distribution_card():
    """16x16 distribution card: pale card with four colored routing nodes and an orange accent."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(img, 2, 1, 13, 14, OUTLINE)
    rect(img, 3, 2, 12, 13, (228, 235, 246))
    rect(img, 3, 2, 12, 3, (255, 180, 84))
    rect(img, 4, 5, 6, 7, (255, 96, 64))
    rect(img, 9, 5, 11, 7, (64, 190, 255))
    rect(img, 4, 9, 6, 11, (255, 212, 121))
    rect(img, 9, 9, 11, 11, (126, 231, 134))
    p(img, 7, 6, (54, 78, 110))
    p(img, 8, 9, (54, 78, 110))
    p(img, 12, 2, WHITE)
    return img


def scaled_logo(src, size=128, scale_factor=7):
    canvas = Image.new("RGBA", (size, size), (14, 20, 30, 255))
    w, h = src.size
    big = src.resize((w * scale_factor, h * scale_factor), Image.NEAREST)
    ox = (size - big.width) // 2
    oy = (size - big.height) // 2
    canvas.alpha_composite(big, (ox, oy))
    return canvas

def main():
    for sub in ("block", "item"):
        (TEXTURES / sub).mkdir(parents=True, exist_ok=True)
    for tier in range(1, 6):
        side_off = make_generator_side(tier, False)
        side_on = make_generator_side(tier, True)
        top_off = make_generator_top(tier, False)
        top_on = make_generator_top(tier, True)
        side_off.save(TEXTURES / "block" / f"generator_tier{tier}.png")
        side_on.save(TEXTURES / "block" / f"generator_tier{tier}_on.png")
        top_off.save(TEXTURES / "block" / f"generator_tier{tier}_top.png")
        top_on.save(TEXTURES / "block" / f"generator_tier{tier}_top_on.png")
        make_tier_core(tier).save(TEXTURES / "item" / f"tier_upgrade_{tier}.png")
    make_capacity_upgrade().save(TEXTURES / "item" / "capacity_upgrade.png")
    make_efficiency_upgrade().save(TEXTURES / "item" / "efficiency_upgrade.png")
    make_io_upgrade().save(TEXTURES / "item" / "io_upgrade.png")
    make_speed_upgrade().save(TEXTURES / "item" / "speed_upgrade.png")
    make_wrench().save(TEXTURES / "item" / "wrench.png")
    # Wind turbines
    for tier in range(1, 6):
        make_wind_side(tier, False).save(TEXTURES / "block" / f"wind_turbine_tier{tier}.png")
        make_wind_side(tier, True).save(TEXTURES / "block" / f"wind_turbine_tier{tier}_on.png")
        make_wind_top(tier, False).save(TEXTURES / "block" / f"wind_turbine_tier{tier}_top.png")
        make_wind_top(tier, True).save(TEXTURES / "block" / f"wind_turbine_tier{tier}_top_on.png")
    # Wind turbine spinning rotors
    for tier in range(1, 6):
        make_wind_rotor(tier).save(TEXTURES / "block" / f"wind_turbine_rotor_tier{tier}.png")
    # Solar panels
    for tier in range(1, 6):
        make_solar_side(tier, False).save(TEXTURES / "block" / f"solar_panel_tier{tier}.png")
        make_solar_side(tier, True).save(TEXTURES / "block" / f"solar_panel_tier{tier}_on.png")
        make_solar_top(tier, False).save(TEXTURES / "block" / f"solar_panel_tier{tier}_top.png")
        make_solar_top(tier, True).save(TEXTURES / "block" / f"solar_panel_tier{tier}_top_on.png")
    # Energy storage cells: tier 1 keeps the classic names, tiers 2-5 get their own accent
    for tier in range(1, 6):
        prefix = "energy_storage" if tier == 1 else f"energy_storage_tier{tier}"
        make_cell_side(False, tier).save(TEXTURES / "block" / f"{prefix}.png")
        make_cell_side(True, tier).save(TEXTURES / "block" / f"{prefix}_on.png")
        make_cell_top(False, tier).save(TEXTURES / "block" / f"{prefix}_top.png")
        make_cell_top(True, tier).save(TEXTURES / "block" / f"{prefix}_top_on.png")
    # Ducts / pipes: neutral base + distinct input/output connection-arm textures
    for tier in range(1, 6):
        make_pipe_texture(tier).save(TEXTURES / "block" / f"pipe_tier{tier}.png")
        make_pipe_texture(tier, "input").save(TEXTURES / "block" / f"pipe_tier{tier}_in.png")
        make_pipe_texture(tier, "output").save(TEXTURES / "block" / f"pipe_tier{tier}_out.png")
    make_filter_card().save(TEXTURES / "item" / "filter_card.png")
    make_distribution_card().save(TEXTURES / "item" / "distribution_card.png")
    scaled_logo(make_generator_side(5, True)).save(ROOT / "src/main/resources/logo.png")
    print("Textures written to", TEXTURES)

if __name__ == "__main__":
    main()