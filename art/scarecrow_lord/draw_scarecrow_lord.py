#!/usr/bin/env python3
"""Textures for the Scarecrow Lord, his Zombie Crows, his Straw Hat and their spawn eggs.

Usage (needs Pillow), from the repository root:
    python3 art/scarecrow_lord/draw_scarecrow_lord.py [preview_dir]

Writes into src/main/resources/assets/sproutsquad/textures/:
    entity/zombie/scarecrow_lord/scarecrow_lord.png, _still.png   (128x128; still: posing as a plain scarecrow)
    entity/zombie/scarecrow_lord/scarecrow_lord_emissive.png      (128x128, the light in his button eyes)
    entity/zombie/zombie_crow/zombie_crow.png                     (64x64)
    block/straw_hat.png                                           (64x64, the hat on a head)
    item/straw_hat.png, item/spawn_egg/scarecrow_lord.png, item/spawn_egg/zombie_crow.png   (16x16)
and, if preview_dir is given, scarecrow_lord_preview.png there (the sheets, enlarged).

The UV layouts follow ScarecrowLordModel and ZombieCrowModel (createBodyLayer) and models/block/straw_hat.json.
"""
import os
import random
import sys
from PIL import Image

ROOT = os.path.join("src", "main", "resources", "assets", "sproutsquad", "textures")


def c(h, a=255):
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


CLEAR = (0, 0, 0, 0)
SACK_DP, SACK_SH, SACK, SACK_HI = c("7d6239"), c("a38250"), c("c4a26a"), c("dcbf8a")      # burlap
THREAD = c("33261d")
STRAW_DP, STRAW_SH, STRAW, STRAW_HI = c("93681c"), c("c2902b"), c("e3b544"), c("f8dc7c")
RIBBON_SH, RIBBON, RIBBON_HI = c("7c2a2f"), c("a73a3a"), c("cc5a4e")
COAT_DP, COAT_SH, COAT, COAT_HI = c("26352f"), c("34493f"), c("456053"), c("5a7a69")      # an old green coat
PATCH_A, PATCH_A2 = c("b5652f"), c("d98a45")                                              # an orange patch
PATCH_B, PATCH_B2 = c("5b4a86"), c("7c68ad")                                              # a violet one
ROPE_SH, ROPE, ROPE_HI = c("8a6d3e"), c("b8965a"), c("d8bb80")
WOOD_DP, WOOD_SH, WOOD, WOOD_HI = c("3d2817"), c("573a22"), c("74502f"), c("936a42")
SOIL_DP, SOIL_SH, SOIL, GRASS, GRASS_HI = c("33231a"), c("4a3425"), c("614633"), c("4f7a35"), c("6e9c49")
BUTTON_SH, BUTTON, BUTTON_HI = c("1d2c4d"), c("2f4a7c"), c("5577ad")                      # two buttons that do not match
BUTTON2_SH, BUTTON2, BUTTON2_HI = c("5c1f22"), c("8c3230"), c("bd5a4a")
GLOW, GLOW_HI = c("ffb52e"), c("fff0a0")
MOUTH = c("4c1d1c")
CROW_DP, CROW_SH, CROW, CROW_HI = c("14131c"), c("21202e"), c("323148"), c("4c4d70")
BEAK_SH, BEAK, BEAK_HI = c("a4691d"), c("d9962c"), c("f6c65a")
SKIN_SH, SKIN = c("4a6b4b"), c("6b9268")                                                  # where feathers are missing
CROW_EYE, CROW_EYE_SH = c("e9f26a"), c("a9b53a")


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


SIDES = ("west", "north", "east", "south")
SHADE = {"north": 0.0, "west": 0.12, "east": 0.12, "south": 0.18, "top": -0.1, "bottom": 0.45}


def fill(img, rect, pixel):
    x0, y0, w, h = rect
    for y in range(h):
        for x in range(w):
            col = pixel(x, y, w, h)
            if col is not None:
                put(img, x0 + x, y0 + y, col)


def tone(v, ramp):
    """A colour of ramp (dark to light) for v from 0 to 1."""
    return ramp[max(0, min(len(ramp) - 1, int(v * len(ramp))))]


def cloth(img, box, rng, ramp, grain, base=0.62):
    for name, rect in faces(*box).items():
        fill(img, rect, lambda x, y, w, h: tone(base - SHADE[name] * 0.6 + grain(x, y) + rng.uniform(-0.1, 0.1)
                                                - (0.12 if name in SIDES and y == h - 1 else 0), ramp))


def weave(x, y):
    return 0.16 if (x + y) % 2 == 0 else -0.08 if x % 3 == 0 else 0.0


def twill(x, y):
    return -0.14 if (x + y) % 4 == 0 else 0.05


def straw(img, rect, rng, along_y=True, ragged=0, dark=0.0):
    """Stalks side by side; the last rows are ragged."""
    x0, y0, w, h = rect
    for i in range(w if along_y else h):
        stalk = 0.6 + rng.uniform(-0.35, 0.35) - dark
        length = (h if along_y else w) - (rng.randint(0, ragged) if ragged else 0)
        for j in range(h if along_y else w):
            x, y = (i, j) if along_y else (j, i)
            col = tone(stalk + rng.uniform(-0.1, 0.1) - (0.25 if j == 0 else 0), (STRAW_DP, STRAW_SH, STRAW, STRAW_HI))
            put(img, x0 + x, y0 + y, col if j < length else CLEAR)


# ---------------------------------------------------------------- his face, 9x9: buttons for eyes, a stitched grin
FACE = ["tt.....tt",
        "...tt....",
        ".........",
        ".bBb.rRr.",
        ".BxB.RxR.",
        ".bBb.rRr.",
        "t.......t",
        ".tmmtmmt.",
        "..tmmmt.."]


def face(img, x, y, glowing):
    rows(img, x, y, FACE, {"t": THREAD, "b": BUTTON_SH, "B": BUTTON, "x": BUTTON_HI, "r": BUTTON2_SH, "R": BUTTON2, "m": MOUTH})
    put(img, x + 6, y + 4, BUTTON2_HI)
    put(img, x + 4, y + 5, THREAD)                                                      # a nose of three stitches
    put(img, x + 4, y + 6, c("8a4a2c"))
    put(img, x + 3, y + 6, c("8a4a2c"))
    put(img, x + 5, y + 6, c("8a4a2c"))
    if glowing:
        for ex in (2, 6):
            put(img, x + ex, y + 4, GLOW_HI)
            for dx, dy in ((0, -1), (0, 1), (-1, 0), (1, 0)):
                put(img, x + ex + dx, y + 4 + dy, GLOW)


def patch(img, x, y, w, h, col, col2):
    for dy in range(h):
        for dx in range(w):
            put(img, x + dx, y + dy, col2 if (dx % 3 == 1) != (dy % 3 == 1) else col)
    for dx in range(-1, w + 1):                                                         # stitched on with big stitches
        for dy in (-1, h):
            if (dx + dy) % 2 == 0:
                put(img, x + dx, y + dy, THREAD)
    for dy in range(h):
        for dx in (-1, w):
            if (dx + dy) % 2 == 0:
                put(img, x + dx, y + dy, THREAD)


def hat_brim(img, rect, rng, dark=0.0):
    """Straw plaited in rings; the edge is ragged."""
    def pixel(x, y, w, h):
        ring = max(abs(x - (w - 1) / 2), abs(y - (h - 1) / 2))
        edge = min(x, y, w - 1 - x, h - 1 - y)
        if edge == 0 and rng.random() < 0.28 or (x in (0, w - 1) and y in (0, h - 1)):
            return CLEAR
        plait = 0.15 if (x + y) % 2 == 0 else 0.0
        return tone(0.6 - dark + plait - (0.28 if int(ring) % 3 == 0 else 0) + rng.uniform(-0.1, 0.1), (STRAW_DP, STRAW_SH, STRAW, STRAW_HI))
    fill(img, rect, pixel)


def hat_side(img, box, rng, ribbon=False):
    f = faces(*box)
    for name in SIDES:
        x0, y0, w, h = f[name]
        for y in range(h):
            for x in range(w):
                v = 0.62 - SHADE[name] * 0.7 + (0.15 if (x + y) % 2 == 0 else 0) - (0.2 if y % 3 == 2 else 0) + rng.uniform(-0.1, 0.1)
                put(img, x0 + x, y0 + y, tone(v, (STRAW_DP, STRAW_SH, STRAW, STRAW_HI)))
        if ribbon:
            for x in range(w):
                put(img, x0 + x, y0 + h - 2, RIBBON_HI if x % 4 == 1 else RIBBON)
                put(img, x0 + x, y0 + h - 1, RIBBON_SH)
    for name in ("top", "bottom"):
        hat_brim(img, f[name], random.Random(5), 0.0 if name == "top" else 0.3)
        x0, y0, w, h = f[name]
        for y in range(h):
            for x in range(w):
                if img.getpixel((x0 + x, y0 + y))[3] == 0:
                    put(img, x0 + x, y0 + y, STRAW_SH)


def crow_feathers(img, box, rng):
    for name, rect in faces(*box).items():
        fill(img, rect, lambda x, y, w, h: tone(0.55 - SHADE[name] * 0.7 + (0.22 if (x + y * 2) % 5 == 0 else 0) + rng.uniform(-0.18, 0.18),
                                                (CROW_DP, CROW_SH, CROW, CROW_HI)))


def lord(glowing):
    rng = random.Random(31)
    img = Image.new("RGBA", (128, 128), CLEAR)
    # the head: a sack
    cloth(img, (0, 0, 9, 9, 9), rng, (SACK_DP, SACK_SH, SACK, SACK_HI), weave)
    f = faces(0, 0, 9, 9, 9)
    face(img, f["north"][0], f["north"][1], glowing)
    for name in ("west", "east"):                                                       # a seam down each side, one patch
        x0, y0, w, h = f[name]
        for y in range(1, h):
            put(img, x0 + 4, y0 + y, THREAD if y % 2 else SACK_SH)
    patch(img, f["south"][0] + 2, f["south"][1] + 3, 4, 3, PATCH_A, PATCH_A2)
    # the hat
    f = faces(0, 18, 17, 1, 17)
    hat_brim(img, f["top"], rng)
    hat_brim(img, f["bottom"], random.Random(8), 0.32)
    for name in SIDES:
        straw(img, f[name], rng, along_y=True, dark=0.2)
    hat_side(img, (36, 0, 9, 4, 9), rng, ribbon=True)
    hat_side(img, (72, 0, 6, 4, 6), rng)
    # the coat, a rope for a belt
    ramp = (COAT_DP, COAT_SH, COAT, COAT_HI)
    cloth(img, (0, 36, 9, 14, 5), rng, ramp, twill)
    f = faces(0, 36, 9, 14, 5)
    x0, y0, w, h = f["north"]
    for y in range(h - 3):                                                              # open at the neck: straw and the sack shirt
        half = 2 if y < 3 else 1 if y < 6 else 0
        for x in range(4 - half, 5 + half):
            put(img, x0 + x, y0 + y, STRAW if (x + y) % 3 == 0 else SACK if y > 2 else STRAW_HI)
        if half == 0:
            put(img, x0 + 4, y0 + y, COAT_DP)
    for y in (6, 9):
        put(img, x0 + 5, y0 + y, BUTTON_HI if y == 6 else BUTTON2_HI)
    patch(img, x0 + 1, y0 + 7, 2, 3, PATCH_B, PATCH_B2)
    patch(img, f["south"][0] + 4, f["south"][1] + 3, 4, 4, PATCH_A, PATCH_A2)
    for name in SIDES:
        rx, ry, rw, _ = f[name]
        for x in range(rw):
            put(img, rx + x, ry + 11, ROPE_HI if x % 3 == 0 else ROPE)
            put(img, rx + x, ry + 12, ROPE_SH if x % 3 == 1 else ROPE)
    # straw round the neck
    f = faces(64, 51, 7, 3, 7)
    for name in SIDES:
        straw(img, f[name], rng, ragged=2, dark=SHADE[name] * 0.6)
    straw(img, f["top"], rng)
    straw(img, f["bottom"], rng, dark=0.3)
    # the tails: ragged, straw under them
    box = (28, 36, 11, 6, 7)
    cloth(img, box, rng, ramp, twill)
    f = faces(*box)
    for name in SIDES:
        x0, y0, w, h = f[name]
        for x in range(w):
            cut = (x * 7 + len(name) * 3) % 4
            for y in range(h - cut, h):
                put(img, x0 + x, y0 + y, (STRAW if x % 2 else STRAW_SH) if y == h - cut and cut > 1 else CLEAR)
    patch(img, f["north"][0] + 7, f["north"][1] + 1, 3, 2, PATCH_A, PATCH_A2)
    fill(img, f["bottom"], lambda x, y, w, h: STRAW_DP if (x + y) % 2 else STRAW_SH)
    # sleeves
    for (u, v), where in (((64, 36), ("north", 4)), ((80, 36), ("south", 2))):
        cloth(img, (u, v, 4, 11, 4), rng, ramp, twill)
        f = faces(u, v, 4, 11, 4)
        patch(img, f[where[0]][0] + 1, f[where[0]][1] + where[1], 2, 3, *((PATCH_B, PATCH_B2) if u == 64 else (PATCH_A, PATCH_A2)))
        for name in SIDES:
            x0, y0, w, h = f[name]
            for x in range(w):
                put(img, x0 + x, y0 + h - 2, ROPE if x % 2 else ROPE_HI)
    f = faces(96, 36, 5, 4, 5)
    for name in SIDES:
        straw(img, f[name], rng, ragged=2, dark=SHADE[name] * 0.6)
    straw(img, f["top"], rng, dark=0.2)
    straw(img, f["bottom"], rng, dark=0.2)
    # the crossed stick, its twigs
    wood = (WOOD_DP, WOOD_SH, WOOD, WOOD_HI)
    cloth(img, (116, 36, 1, 5, 1), rng, wood, lambda x, y: 0.0)
    rows(img, 116, 44, ["..w..", "w.W.w", "wWW.w", "..WW.", "..w.w"], {"w": WOOD_SH, "W": WOOD})
    # the pole, and the clod of earth he pulled it out with
    cloth(img, (0, 55, 3, 15, 3), rng, wood, lambda x, y: -0.2 if (x * 5 + y) % 7 == 0 else 0.08 if x == 1 else 0.0)
    box = (12, 55, 7, 2, 7)
    cloth(img, box, rng, (SOIL_DP, SOIL_SH, SOIL), lambda x, y: 0.0)
    f = faces(*box)
    fill(img, f["top"], lambda x, y, w, h: GRASS_HI if (x * 3 + y * 5) % 7 == 0 else GRASS)
    for name in SIDES:
        x0, y0, w, _ = f[name]
        for x in range(w):
            if (x * 5 + len(name)) % 3:
                put(img, x0 + x, y0, GRASS if x % 2 else GRASS_HI)
    # the crow
    crow_feathers(img, (0, 76, 4, 4, 6), rng)
    crow_feathers(img, (38, 76, 3, 1, 3), rng)
    crow_feathers(img, (50, 76, 1, 3, 5), rng)
    crow_feathers(img, (20, 76, 3, 3, 3), rng)
    f = faces(20, 76, 3, 3, 3)
    put(img, f["west"][0] + 0, f["west"][1] + 1, CROW_EYE)
    put(img, f["east"][0] + 2, f["east"][1] + 1, CROW_EYE)
    put(img, f["north"][0], f["north"][1] + 1, CROW_EYE)
    put(img, f["north"][0] + 2, f["north"][1] + 1, CROW_EYE)
    for name, rect in faces(32, 76, 1, 1, 2).items():
        fill(img, rect, lambda x, y, w, h: BEAK_HI if name == "top" else BEAK if name != "bottom" else BEAK_SH)
    return img


def only(img, colours):
    out = Image.new("RGBA", img.size, CLEAR)
    for y in range(img.height):
        for x in range(img.width):
            if img.getpixel((x, y)) in colours:
                put(out, x, y, img.getpixel((x, y)))
    return out


def crow():
    rng = random.Random(12)
    img = Image.new("RGBA", (64, 64), CLEAR)
    body, head = (0, 0, 4, 4, 7), (0, 11, 4, 4, 4)
    crow_feathers(img, body, rng)
    crow_feathers(img, head, rng)
    f = faces(*body)
    x0, y0, _, _ = f["west"]                                                            # bald places, one of them sewn up
    rows(img, x0 + 3, y0 + 1, ["ss.", "sSS", ".s."], {"s": SKIN_SH, "S": SKIN})
    x0, y0, _, _ = f["top"]
    rows(img, x0 + 1, y0 + 3, ["sS", "Ss"], {"s": SKIN_SH, "S": SKIN})
    x0, y0, _, _ = f["north"]
    rows(img, x0, y0 + 1, [".tt.", "t..t"], {"t": SKIN_SH})
    f = faces(*head)
    for name, x in (("west", 1), ("east", 1)):                                          # big round eyes, one of them a button
        x0, y0, _, _ = f[name]
        rows(img, x0 + x, y0 + 1, ["ee", "eE"] if name == "west" else ["bB", "Bb"],
             {"e": CROW_EYE, "E": CROW_DP, "b": BUTTON2, "B": BUTTON2_HI})
    x0, y0, _, _ = f["north"]
    rows(img, x0, y0 + 1, ["e..B", "E..b"], {"e": CROW_EYE, "E": CROW_EYE_SH, "B": BUTTON2_HI, "b": BUTTON2})
    x0, y0, _, _ = f["top"]                                                             # a tuft
    rows(img, x0, y0, [".hh.", "h..h", ".hh.", "...."], {"h": CROW_HI})
    for box, light in (((16, 11, 1, 1, 3), True), ((24, 11, 1, 1, 2), False)):
        for name, rect in faces(*box).items():
            fill(img, rect, lambda x, y, w, h: BEAK_HI if name == "top" and light else BEAK if light else BEAK_SH)
    crow_feathers(img, (22, 0, 3, 1, 5), rng)
    f = faces(22, 0, 3, 1, 5)
    for x, cut in ((0, 1), (2, 2)):
        for y in range(5 - cut, 5):
            put(img, f["top"][0] + x, f["top"][1] + y, CLEAR)
            put(img, f["bottom"][0] + x, f["bottom"][1] + y, CLEAR)
    rows(img, 38, 0, ["l.l", "l.l", "l.l"], {"l": BEAK_SH})
    # The wings. A flat box's top face is at (u + depth, v): the depth of 6 comes first. Feathers point back (down here), with gaps.
    wing = ["hhhhh", "ccccc", "scccs", "cscsc", "s.scs", "s.s.s"]
    tip = ["..hhhh", ".ccccc", "sccccc", "csccsc", "s.cs.s", "..s..s"]
    P = {"h": CROW_HI, "c": CROW, "s": CROW_SH}
    rows(img, 6, 20, wing, P)
    rows(img, 6, 26, tip, P)
    rows(img, 30, 20, [r[::-1] for r in wing], P)
    rows(img, 30, 26, [r[::-1] for r in tip], P)
    return img


def hat_block():
    """The hat on a head (models/block/straw_hat.json, box UV over 64x64): brim 16x1x16 at 0,0; crown 9x4x9 at 0,17; top 6x3x6 at 36,17."""
    rng = random.Random(31)
    img = Image.new("RGBA", (64, 64), CLEAR)
    f = faces(0, 0, 16, 1, 16)
    hat_brim(img, f["top"], rng)
    hat_brim(img, f["bottom"], random.Random(8), 0.32)
    for name in SIDES:
        straw(img, f[name], rng, dark=0.2)
    hat_side(img, (0, 17, 9, 4, 9), rng, ribbon=True)
    hat_side(img, (36, 17, 6, 3, 6), rng)
    return img


HAT = ["................",
       "................",
       "................",
       "......yYyy......",
       ".....yYsyYs.....",
       ".....ysyYsy.....",
       "....yYsyysYy....",
       "....ysYysyYs....",
       "....RrRRRrRR....",
       "...kkkkkkkkkk...",
       ".yYsyYYsyYysyYs.",
       "ysyYsyysyYsyysyy",
       ".dsdysdsydsdysd.",
       "..d..ddd.ddd.d..",
       "................",
       "................"]
EGG_LORD = ["......yYys......",
            ".....ysyYsy.....",
            ".....RrRRrR.....",
            ".yYsyYYsyYysyYs.",
            ".dsdysdsydsdysd.",
            "...sSSSSSSSSs...",
            "...SbbSSSrrSSs..",
            "..sSbbSSSrrSSs..",
            "..sSSSStSSSSSs..",
            "..sStmmtmmtSSs..",
            "..sSStmmmtSSSs..",
            "..ysyYsyYsyYsy..",
            "..gGgGcGgGgoGg..",
            "...gGgGcgGoog...",
            "....ggGgcGgg....",
            "................"]
EGG_CROW = ["................",
            "......hhhh......",
            ".....hcccch.....",
            "....hcccccch....",
            "...hccccccccs...",
            "...ceecccBbcs...",
            "..hceEcccbBccs..",
            "..ccccooocccs...",
            "..cccoooocccss..",
            "..ccccoOcccccs..",
            "..cgGccccccccs..",
            "..sGgcccccccss..",
            "...scccccccss...",
            "...ssscccsss....",
            ".....sssss......",
            "................"]


def small(pattern):
    img = Image.new("RGBA", (16, 16), CLEAR)
    rows(img, 0, 0, pattern, {"y": STRAW, "Y": STRAW_HI, "s": CROW_DP if pattern is EGG_CROW else STRAW_SH, "d": STRAW_DP, "k": STRAW_DP,
                              "R": RIBBON, "r": BUTTON2 if pattern is EGG_LORD else RIBBON_SH, "S": SACK, "b": BUTTON2 if pattern is EGG_CROW else BUTTON,
                              "B": BUTTON2_HI, "t": THREAD, "m": MOUTH, "g": SKIN_SH if pattern is EGG_CROW else COAT_SH,
                              "G": SKIN if pattern is EGG_CROW else COAT, "c": CROW if pattern is EGG_CROW else COAT_DP,
                              "o": BEAK if pattern is EGG_CROW else PATCH_A2, "O": BEAK_HI, "h": CROW_HI, "e": CROW_EYE, "E": CROW_DP})
    return img


def main():
    awake, still = lord(True), lord(False)
    images = {
        "entity/zombie/scarecrow_lord/scarecrow_lord.png": awake,
        "entity/zombie/scarecrow_lord/scarecrow_lord_still.png": still,
        "entity/zombie/scarecrow_lord/scarecrow_lord_emissive.png": only(awake, {GLOW, GLOW_HI}),
        "entity/zombie/zombie_crow/zombie_crow.png": crow(),
        "block/straw_hat.png": hat_block(),
        "item/straw_hat.png": small(HAT),
        "item/spawn_egg/scarecrow_lord.png": small(EGG_LORD),
        "item/spawn_egg/zombie_crow.png": small(EGG_CROW),
    }
    for path, image in images.items():
        path = os.path.join(ROOT, *path.split("/"))
        os.makedirs(os.path.dirname(path), exist_ok=True)
        image.save(path)
    if len(sys.argv) > 1:
        sheet = Image.new("RGBA", (1500, 768), (70, 90, 120, 255))
        sheet.alpha_composite(awake.resize((768, 768), Image.NEAREST), (0, 0))
        sheet.alpha_composite(images["entity/zombie/zombie_crow/zombie_crow.png"].resize((384, 384), Image.NEAREST), (780, 0))
        sheet.alpha_composite(images["block/straw_hat.png"].resize((384, 384), Image.NEAREST), (780, 384))
        for i, name in enumerate(("item/straw_hat.png", "item/spawn_egg/scarecrow_lord.png", "item/spawn_egg/zombie_crow.png")):
            sheet.alpha_composite(images[name].resize((240, 240), Image.NEAREST), (1200, 10 + i * 250))
        sheet.save(os.path.join(sys.argv[1], "scarecrow_lord_preview.png"))


if __name__ == "__main__":
    main()
