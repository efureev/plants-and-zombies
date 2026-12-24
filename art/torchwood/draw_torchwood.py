#!/usr/bin/env python3
"""Textures for the Torchwood, a burning stump.

Usage (needs Pillow), from the repository root:
    python3 art/torchwood/draw_torchwood.py [preview_dir]

Writes into src/main/resources/assets/sproutsquad/textures/:
    entity/plant/torchwood/torchwood.png, torchwood_sleep.png                    (64x64)
    entity/plant/torchwood/torchwood_emissive.png, torchwood_sleep_emissive.png  (64x64, the fire, full-bright)
    item/plant_icon/torchwood.png                                                (16x16)
and, if preview_dir is given, torchwood_preview.png there (the sheets, x8).

The UV layout follows TorchwoodModel.createBodyLayer(). Style: the style guide in docs/en/WORKSHOP.md - light from
above, no black outlines, eyes #111f0a with a 1px shine; only the fire glows.
"""
import os
import random
import sys
from PIL import Image

ROOT = os.path.join("src", "main", "resources", "assets", "sproutsquad", "textures")
ENTITY_DIR = os.path.join(ROOT, "entity", "plant", "torchwood")
ICON_PATH = os.path.join(ROOT, "item", "plant_icon", "torchwood.png")


def c(h, a=255):
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


CLEAR = (0, 0, 0, 0)
# bark: warm browns, four tones and the deep cracks
BARK_DEEP, BARK_SH, BARK, BARK_HI, BARK_TIP = c("3a2415"), c("54351f"), c("71492b"), c("8c5f39"), c("a8784a")
WOOD_SH, WOOD, WOOD_HI = c("a87843"), c("c99b5f"), c("e3bd82")        # cut wood
CHAR = c("2a1a12")                                                      # burnt edge around the fire
FIRE_DEEP, FIRE_SH, FIRE, FIRE_HI, FIRE_TIP = c("b8450f"), c("d96c1c"), c("ecb427"), c("f7e64d"), c("fff6b0")
LEAF_SH, LEAF, LEAF_HI, LEAF_TIP = c("4a7e26"), c("79b930"), c("98e244"), c("bdf77c")
EYE, SHINE = c("111f0a"), c("ffffff")

FIRE_COLOURS = {FIRE_DEEP, FIRE_SH, FIRE, FIRE_HI, FIRE_TIP}


def fill(img, x, y, w, h, col):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            img.putpixel((xx, yy), col)


def rows(img, x, y, pattern, palette):
    """Paint a small pixel pattern: each string is a row, each char a palette key ('.' = skip)."""
    for dy, line in enumerate(pattern):
        for dx, ch in enumerate(line):
            if ch != ".":
                img.putpixel((x + dx, y + dy), palette[ch])


def bark(img, x, y, w, h, rnd, light_top=True):
    """Bark: vertical ridges two tones apart, a lit top row and a dark bottom one."""
    fill(img, x, y, w, h, BARK)
    xx = 0
    while xx < w:
        run = rnd.choice((2, 3, 3))
        crack = min(xx + run - 1, w - 1)
        start = rnd.randrange(0, 2)
        for yy in range(start, h - rnd.randrange(0, 2)):
            img.putpixel((x + crack, y + yy), BARK_SH)
        if xx < w:
            hi = rnd.randrange(0, max(1, h - 2))
            fill(img, x + xx, y + hi, 1, min(2, h - hi), BARK_HI)
        xx += run
    if light_top:
        fill(img, x, y, w, 1, BARK_HI)
    fill(img, x, y + h - 1, w, 1, BARK_SH)


def box(img, u, v, w, h, d, rnd):
    """All six faces of a bark box (box UV: top and bottom, then west, north, east, south)."""
    fill(img, u + d, v, w, d, BARK_HI)
    fill(img, u + d + w, v, w, d, BARK_DEEP)
    for fx, fw in ((u, d), (u + d, w), (u + d + w, d), (u + 2 * d + w, w)):
        bark(img, fx, v + d, fw, h, rnd)


FLAME_BIG = [".....r......",
             ".....r......",
             "....rr..r...",
             "....rr..r...",
             ".r..rorr....",
             ".r.rroor..r.",
             ".rrrooor.rr.",
             ".roroyoorrr.",
             "rroooyyoror.",
             "rooyyyyyoorr",
             "rooyyhyyyoor",
             "rooyhhhyyoor",
             ".royhhhhyor.",
             ".rroyhhyorr."]
FLAME_BIG_2 = ["......r.....",
               "...r..r.....",
               "...r..rr....",
               "......orr...",
               "..r..roor.r.",
               ".rr.rrooror.",
               ".rrrrooooor.",
               ".rorooyyoor.",
               "rrooyoyyooor",
               "rooyyyyhyyor",
               "rooyyhhhyyor",
               "rroyhhhhyoor",
               ".royyhhhyor.",
               "..royhhyor.."]
FLAME_CORE = ["..y...",
              "..y.y.",
              ".yh.y.",
              ".yhyhy",
              "yyhthy",
              "yhtthy",
              ".yttty"]


def draw_body(sleeping):
    img = Image.new("RGBA", (64, 64), CLEAR)
    rnd = random.Random(7)
    # ---- roots: five small boxes from (0,22) ----
    for u, v, w, h, d in ((0, 22, 3, 2, 3), (14, 22, 4, 3, 3), (28, 22, 3, 2, 3), (0, 28, 3, 3, 3), (12, 28, 3, 1, 2)):
        box(img, u, v, w, h, d, rnd)
    # ---- trunk: box 10x11x10 at (0,0) ----
    box(img, 0, 0, 10, 11, 10, rnd)
    # the top: a ring of cut wood, a burnt edge and the embers
    fill(img, 10, 0, 10, 10, WOOD)
    fill(img, 10, 0, 10, 1, WOOD_HI)
    fill(img, 10, 9, 10, 1, WOOD_SH)
    for p in ((10, 3), (19, 2), (10, 6), (19, 7), (13, 9), (16, 0)):
        img.putpixel(p, WOOD_SH)
    fill(img, 11, 1, 8, 8, CHAR)
    fill(img, 12, 2, 6, 6, FIRE_SH)
    for p in ((13, 3), (14, 3), (15, 5), (16, 5), (13, 6), (16, 3)):
        img.putpixel(p, FIRE)
    for p in ((14, 5), (15, 3), (12, 2), (17, 7)):
        img.putpixel(p, FIRE_DEEP)

    # ---- the face on the trunk's front (10x11 at (10,10)) ----
    fx, fy = 10, 11
    pal = {"d": BARK_DEEP, "s": BARK_SH, "h": BARK_HI, "e": EYE, "w": SHINE, "o": FIRE_SH, "y": FIRE, "t": WOOD_HI}
    if sleeping:
        face = ["..........",
                ".sss..sss.",
                "..........",
                ".eee..eee.",
                "..........",
                "...dddd...",
                "...dood...",
                ".........."]
    else:
        # heavy brows slanting to the middle, eyes, a glowing mouth with one tooth
        face = ["..........",
                "dd......dd",
                ".ddd..ddd.",
                ".wed..dew.",
                ".ee....ee.",
                "..dddddd..",
                "..dyotyd..",
                "...dddd..."]
    rows(img, fx, fy, face, pal)

    # ---- splinters on the rim ----
    for u, v, w, h, d in ((48, 0, 3, 3, 2), (48, 5, 2, 2, 2), (48, 9, 2, 3, 2)):
        box(img, u, v, w, h, d, rnd)
        fill(img, u + d, v, w, d, WOOD_HI)
    # ---- branch 4x2x2 at (40,15), its cut end; knot 2x3x3 at (52,15) ----
    box(img, 40, 15, 4, 2, 2, rnd)
    fill(img, 40, 17, 2, 2, WOOD)
    fill(img, 46, 17, 2, 2, WOOD)
    box(img, 52, 15, 2, 3, 3, rnd)
    fill(img, 57, 18, 3, 3, WOOD)
    img.putpixel((58, 19), WOOD_SH)
    # ---- leaf: plane 5x0x4 at (40,22), its top face at (44,22) ----
    pal = {"s": LEAF_SH, "l": LEAF, "h": LEAF_HI, "t": LEAF_TIP}
    rows(img, 44, 22, [".hht.", "lhhht", "sslss", ".lll."], pal)

    # ---- fire: planes 12x14 at (0,34) and (24,34), 6x7 at (48,34) and (48,41) ----
    pal = {"r": FIRE_SH, "o": c("e8901f"), "y": FIRE, "h": FIRE_HI, "t": FIRE_TIP}
    rows(img, 0, 34, FLAME_BIG, pal)
    rows(img, 24, 34, FLAME_BIG_2, pal)
    rows(img, 48, 34, FLAME_CORE, pal)
    rows(img, 48, 41, [r[::-1] for r in FLAME_CORE], pal)
    return img


def emissive(body):
    """The fire alone. The layer is added on top of the lit texture, so it is darker and see-through, as the Fire Peashooter's."""
    out = Image.new("RGBA", body.size, CLEAR)
    glowing = FIRE_COLOURS | {c("e8901f")}
    for y in range(body.height):
        for x in range(body.width):
            p = body.getpixel((x, y))
            if p in glowing:
                out.putpixel((x, y), (int(p[0] * 0.85), int(p[1] * 0.75), int(p[2] * 0.5), 178))
    return out


def draw_icon():
    """16x16 overlay for the seed packet, same footprint as the other plant icons."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    pal = {"r": FIRE_SH, "o": c("e8901f"), "y": FIRE, "h": FIRE_HI, "W": WOOD_HI, "w": WOOD, "B": BARK_HI, "b": BARK, "s": BARK_SH,
           "d": BARK_DEEP, "e": EYE, "l": LEAF, "L": LEAF_HI}
    icon = ["....r....",
            "..r.or...",
            "..rrooyr.",
            ".rooyyor.",
            ".royhhyo.",
            ".WwyhywW.",
            ".BbbbbbsL",
            ".dBbbbdll",
            ".bedbdes.",
            ".Bbbbbbs.",
            ".bdyyyds.",
            "BbbbbbbsS".replace("S", "s")]
    rows(img, 3, 2, icon, pal)
    return img


def main():
    os.makedirs(ENTITY_DIR, exist_ok=True)
    awake, asleep = draw_body(False), draw_body(True)
    sheets = {"torchwood": awake, "torchwood_sleep": asleep,
              "torchwood_emissive": emissive(awake), "torchwood_sleep_emissive": emissive(asleep)}
    for name, img in sheets.items():
        img.save(os.path.join(ENTITY_DIR, name + ".png"))
    icon = draw_icon()
    icon.save(ICON_PATH)
    if len(sys.argv) > 1:
        k = 8
        out = Image.new("RGBA", (64 * k * 2 + 16 * k, 64 * k), c("3c3c46"))
        for i, img in enumerate((awake, sheets["torchwood_emissive"])):
            out.alpha_composite(img.resize((64 * k, 64 * k), Image.NEAREST), (i * 64 * k, 0))
        out.alpha_composite(icon.resize((16 * k, 16 * k), Image.NEAREST), (128 * k, 8))
        out.save(os.path.join(sys.argv[1], "torchwood_preview.png"))


if __name__ == "__main__":
    main()
