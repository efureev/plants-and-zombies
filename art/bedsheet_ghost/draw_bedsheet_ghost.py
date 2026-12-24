#!/usr/bin/env python3
"""Textures for the Bedsheet Ghost, a zombie under a bedsheet, and its spawn egg.

Usage (needs Pillow), from the repository root:
    python3 art/bedsheet_ghost/draw_bedsheet_ghost.py [preview_dir]

Writes into src/main/resources/assets/sproutsquad/textures/:
    entity/zombie/bedsheet_ghost/bedsheet_ghost.png, _torn.png   (128x128)
    item/spawn_egg/bedsheet_ghost.png                            (16x16)
and, if preview_dir is given, bedsheet_ghost_preview.png there (the sheets, x6).

The UV layout follows BedsheetGhostModel.createBodyLayer(). The legs, the skin and the brown jacket behind the hole are those of
the Browncoat (textures/entity/zombie/browncoat/browncoat.png): it is one of them who took the sheet.
"""
import os
import random
import sys
from PIL import Image

ROOT = os.path.join("src", "main", "resources", "assets", "sproutsquad", "textures")
ID = "bedsheet_ghost"
ENTITY_DIR = os.path.join(ROOT, "entity", "zombie", ID)
BROWNCOAT = os.path.join(ROOT, "entity", "zombie", "browncoat", "browncoat.png")


def c(h, a=255):
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


CLEAR = (0, 0, 0, 0)
# the cloth, from its deepest fold to where the moon catches it: cool greys, a little violet
FOLD, SHADE, SHEET, LIGHT, HI = c("8d8aa6"), c("b0aec6"), c("d3d2e0"), c("e9e8f2"), c("fbfbff")
DIRT, DIRT_HI = c("8b8470"), c("aca68f")                                  # the hem has been through the mud
INK, INK_SOFT = c("26233a"), c("55516f")                                  # the holes, and the marker the mouth is drawn with
EYE, EYE_SH, PUPIL = c("d8cfa6"), c("b4a877"), c("151515")                # the zombie's own eyes
SKIN = c("3f6b45")
PATCH, PATCH_HI, PATCH_ST = c("6f9fd8"), c("93bdeb"), c("3d5f8c")          # a checked patch, sewn on
WOOD_SH, WOOD, WOOD_HI, METAL = c("8a5a2c"), c("b57f45"), c("d6a566"), c("9aa0a8")
COAT_SH, COAT, COAT_HI, SHIRT, TIE = c("2f1f10"), c("45301b"), c("63492b"), c("c3b9b4"), c("a01020")


def put(img, x, y, col):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), col)


def rows(img, x, y, pattern, palette):
    for dy, line in enumerate(pattern):
        for dx, ch in enumerate(line):
            if ch != ".":
                put(img, x + dx, y + dy, palette[ch])


def faces(u, v, w, h, d):
    """The rectangles (x, y, width, height) of a box's faces in Minecraft's box UV layout."""
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "west": (u, v + d, d, h), "north": (u + d, v + d, w, h),
            "east": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h)}


def cloth(img, rect, rng, dark=0.0, folds=True, fade=0):
    """Cloth hanging down: folds run from the top to the bottom, wavering a little; [dark] shades the whole face."""
    x0, y0, w, h = rect
    tone = []
    level = rng.random()
    for x in range(w):
        level += rng.uniform(-0.55, 0.55)
        level = max(0.0, min(1.0, level))
        tone.append(level)
    for y in range(h):
        for x in range(w):
            drift = tone[(x + (1 if (y // 5) % 2 else 0)) % w] if folds else 0.6
            v = drift - dark - (fade * y / max(1, h)) + rng.uniform(-0.06, 0.06)
            col = HI if v > 0.86 else LIGHT if v > 0.45 else SHEET if v > 0.1 else SHADE if v > -0.3 else FOLD
            put(img, x0 + x, y0 + y, col)


def box(img, rng, u, v, w, h, d, top=0.0, fade=0.3):
    f = faces(u, v, w, h, d)
    for name, dark in (("west", 0.12), ("north", 0.0), ("east", 0.12), ("south", 0.18)):
        cloth(img, f[name], rng, dark, fade=fade)
    cloth(img, f["top"], rng, top, folds=False)
    cloth(img, f["bottom"], rng, 0.9, folds=False)
    return f


def hem(img, rect, rng, depth):
    """The lower edge: mud, and scallops cut out of the last rows."""
    x0, y0, w, h = rect
    phase = rng.randrange(4)
    for x in range(w):
        cut = [0, 1, 2, 1][(x + phase) % 4] if depth > 1 else (x + phase) % 2
        for y in range(h):
            left = h - cut - 1 - y
            if left < 0:
                put(img, x0 + x, y0 + y, CLEAR)
            elif left == 0:
                put(img, x0 + x, y0 + y, DIRT)
            elif left == 1 and rng.random() < 0.55:
                put(img, x0 + x, y0 + y, DIRT_HI)


PAL = {"k": INK, "i": INK_SOFT, "e": EYE, "E": EYE_SH, "p": PUPIL, "g": SKIN, "s": SHADE, "f": FOLD,
       "b": PATCH, "B": PATCH_HI, "d": PATCH_ST, "c": COAT, "C": COAT_HI, "x": COAT_SH, "w": SHIRT, "t": TIE}

# The face, 9x9: two holes that never were the same size, a wobbly smile and eyebrows drawn with a marker
FACE = [".........",
        ".........",
        ".ii...ii.",
        "....i.i..".replace("i", "."),
        ".kk..kkk.",
        "kEek.keEk",
        "kepk.kpek",
        ".kk..kkk.",
        "........."]
MOUTH = ["..i...i..",
         "...iii..."]
PATCH_ROWS = ["dbdbd",
              "bBbBb",
              "dbBbd",
              "bBbBb",
              "dbdbd"]
# What a hit leaves in the front and in the back, 7x6: burnt edges, the brown jacket behind it, a tie in front
HOLE_FRONT = ["..kk...",
              ".kcwkk.",
              "kCcwtck",
              "kccwtck",
              ".kcwwk.",
              "..kkk.."]
HOLE_BACK = ["...kk..",
             ".kkcCk.",
             "kccccxk",
             "kcxcck.",
             ".kccxk.",
             "..kk..."]


def draw(torn):
    rng = random.Random(31)
    img = Image.new("RGBA", (128, 128), CLEAR)
    head = box(img, rng, 0, 0, 9, 9, 9, top=-0.3, fade=0.35)
    box(img, rng, 36, 0, 7, 1, 7, top=-0.5, fade=0.0)
    x, y, _, _ = head["north"]
    rows(img, x, y, FACE, PAL)
    rows(img, x, y + 7, MOUTH, PAL)
    # the peg it was hung up with
    for f, r in faces(36, 8, 1, 5, 2).items():
        for yy in range(r[3]):
            for xx in range(r[2]):
                put(img, r[0] + xx, r[1] + yy, WOOD_HI if f == "top" else METAL if yy == 2 else WOOD if (xx + yy) % 3 else WOOD_SH)
    body = box(img, rng, 0, 18, 11, 9, 7, top=0.1, fade=0.15)
    skirt = box(img, rng, 0, 34, 13, 14, 9, top=0.2, fade=0.55)
    for side in ("west", "north", "east", "south"):
        hem(img, skirt[side], rng, 2)
    x, y, w, h = skirt["bottom"]
    for yy in range(h):
        for xx in range(w):
            put(img, x + xx, y + yy, CLEAR)                               # open from below
    x, y, _, _ = skirt["south"]
    rows(img, x + 6, y + 4, PATCH_ROWS, PAL)
    x, y, _, _ = skirt["west"]
    rows(img, x + 2, y + 3, [r[:4] for r in PATCH_ROWS[:4]], PAL)
    for v in (0, 18):
        arm = box(img, rng, 64, v, 5, 13, 5, top=0.0, fade=0.25)
        bx, by, bw, bh = arm["bottom"]                                    # the hand under the cloth: the light on its knuckles
        rows(img, bx, by, ["LLLLL", "LHHHL", "LHHHS", "LHHSS", "SSSSS"], {"L": LIGHT, "H": HI, "S": SHADE})
    # the cloth hanging from the arms: long at the shoulder, short at the hand; its near edge is by the arm
    for u, v, near in ((84, 6, 5), (90, 24, 0)):
        for yy in range(10):
            reach = [6, 6, 6, 5, 5, 4, 4, 3, 3, 2][yy]
            for step in range(reach):
                xx = near - step if near else step
                edge = step == reach - 1
                put(img, u + xx, v + yy, FOLD if edge else SHADE if (yy + step) % 4 == 0 else SHEET)
    # the zombie's own legs
    coat = Image.open(BROWNCOAT).convert("RGBA")
    img.paste(coat.crop((0, 16, 16, 32)), (0, 58))
    img.paste(coat.crop((16, 48, 32, 64)), (16, 58))
    if torn:
        x, y, _, _ = body["north"]
        rows(img, x + 1, y + 1, HOLE_FRONT, PAL)
        x, y, _, _ = body["south"]
        rows(img, x + 3, y + 1, HOLE_BACK, PAL)
        x, y, _, _ = head["north"]                                        # the smile is gone
        for yy in range(2):
            for xx in range(2, 7):
                put(img, x + xx, y + 7 + yy, LIGHT if (xx + yy) % 3 else SHEET)
        rows(img, x + 3, y + 7, [".kk", ".kk"], PAL)
    return img


EGG = ["................",
       "......HHHH......",
       ".....HLLLLH.....",
       "....HLLLLLLS....",
       "...HLLLLLLLSS...",
       "...LLkkLLkkkS...",
       "..HLLkEkLkEkSS..",
       "..LLLkkLLkkkSS..",
       "..LLLLLLLLLLSS..",
       "..LLLiLLLiLSSS..",
       "..LSLLiiiLLSSF..",
       "..LSLLLSLLLSSF..",
       "...SLSLSLLSSF...",
       "...SLSLSLSSFF...",
       "....DFSDSFDF....",
       "................"]


def egg():
    img = Image.new("RGBA", (16, 16), CLEAR)
    rows(img, 0, 0, EGG, {"H": HI, "L": LIGHT, "S": SHADE, "F": FOLD, "D": DIRT, "k": INK, "E": EYE, "i": INK_SOFT})
    return img


def main():
    os.makedirs(ENTITY_DIR, exist_ok=True)
    whole, torn, spawn_egg = draw(False), draw(True), egg()
    whole.save(os.path.join(ENTITY_DIR, ID + ".png"))
    torn.save(os.path.join(ENTITY_DIR, ID + "_torn.png"))
    spawn_egg.save(os.path.join(ROOT, "item", "spawn_egg", ID + ".png"))
    if len(sys.argv) > 1:
        sheet = Image.new("RGBA", (128 * 12 + 210, 128 * 6), (70, 90, 120, 255))
        for i, im in enumerate((whole, torn)):
            sheet.alpha_composite(im.resize((768, 768), Image.NEAREST), (i * 768, 0))
        sheet.alpha_composite(spawn_egg.resize((192, 192), Image.NEAREST), (1545, 10))
        sheet.save(os.path.join(sys.argv[1], ID + "_preview.png"))


if __name__ == "__main__":
    main()
