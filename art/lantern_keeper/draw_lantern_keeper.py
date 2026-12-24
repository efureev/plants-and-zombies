#!/usr/bin/env python3
"""Textures for the Lantern Keeper, a watchman called out of bed, for his lantern and his spawn egg.

Usage (needs Pillow), from the repository root:
    python3 art/lantern_keeper/draw_lantern_keeper.py [preview_dir]

Writes into src/main/resources/assets/sproutsquad/textures/:
    entity/zombie/lantern_keeper/lantern_keeper.png, _lost.png   (128x128; lost: without the lantern, wide awake)
    entity/zombie/lantern_keeper/lantern_keeper_emissive.png     (128x128, the glass of the lantern, full-bright)
    block/keepers_lantern.png, item/keepers_lantern.png          (16x16)
    item/spawn_egg/lantern_keeper.png                            (16x16)
and, if preview_dir is given, lantern_keeper_preview.png there (the sheets, x6).

The UV layout follows LanternKeeperModel.createBodyLayer(). The skin is that of the Browncoat
(textures/entity/zombie/browncoat/browncoat.png).
"""
import os
import random
import sys
from PIL import Image

ROOT = os.path.join("src", "main", "resources", "assets", "sproutsquad", "textures")
ID = "lantern_keeper"
ENTITY_DIR = os.path.join(ROOT, "entity", "zombie", ID)
BROWNCOAT = os.path.join(ROOT, "entity", "zombie", "browncoat", "browncoat.png")


def c(h, a=255):
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


CLEAR = (0, 0, 0, 0)
COAT_DP, COAT_SH, COAT, COAT_HI = c("1f1b33"), c("2b2647"), c("3a345e"), c("4d4678")   # an old night-blue coat
BRASS_SH, BRASS, BRASS_HI = c("8a6420"), c("cf9c35"), c("f3d06a")
SCARF_SH, SCARF, SCARF_HI = c("8c3b2a"), c("b9553a"), c("d97a56")
CAP_SH, CAP, CAP_HI = c("b9b6c9"), c("dddbe8"), c("f6f5fb")                            # the pale stripes of cap and pyjamas
STR_SH, STR, STR_HI = c("1f6f78"), c("2f939c"), c("55b9bf")                            # the teal ones
SLIP_SH, SLIP, SLIP_HI = c("6d2f3c"), c("93475a"), c("b9687c")
IRON_DP, IRON, IRON_HI = c("22242c"), c("3b3f4b"), c("5d6373")
GLASS_SH, GLASS, GLASS_HI, FLAME = c("6aa62c"), c("a4dc45"), c("d9f77f"), c("fbffd9")   # an eerie, but friendly green
LID, LID_SH, EYE, EYE_SH, PUPIL = c("57805c"), c("37593d"), c("d8cfa6"), c("b4a877"), c("151515")
HAIR_SH, HAIR, HAIR_HI = c("77747e"), c("a3a0ab"), c("cbc9d2")
GLOWING = {GLASS_SH, GLASS, GLASS_HI, FLAME}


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


def coat_cloth(img, rect, rng, dark=0.0, y_from=0, y_to=None):
    x0, y0, w, h = rect
    for y in range(y_from, h if y_to is None else y_to):
        for x in range(w):
            v = 0.55 - dark + rng.uniform(-0.35, 0.3) - (0.25 if x % 4 == 3 else 0.0)
            put(img, x0 + x, y0 + y, COAT_HI if v > 0.75 else COAT if v > 0.25 else COAT_SH if v > -0.1 else COAT_DP)


def coat_box(img, rng, f):
    for name, dark in (("west", 0.12), ("north", 0.0), ("east", 0.12), ("south", 0.15)):
        coat_cloth(img, f[name], rng, dark)
    coat_cloth(img, f["top"], rng, -0.1)
    coat_cloth(img, f["bottom"], rng, 0.5)


def stripes(img, f, sideways=False, offset=0):
    """Broad teal and pale stripes round a box, two pixels each."""
    for name in SIDES:
        x0, y0, w, h = f[name]
        for y in range(h):
            for x in range(w):
                teal = ((x if sideways else y) + offset) // 2 % 2 == 0
                shade = name in ("west", "south") or x in (0, w - 1)
                col = (STR_SH if shade else STR) if teal else (CAP_SH if shade else CAP)
                if not shade and (x * 3 + y * 5) % 11 == 0:
                    col = STR_HI if teal else CAP_HI
                put(img, x0 + x, y0 + y, col)
    for name in ("top", "bottom"):
        x0, y0, w, h = f[name]
        for y in range(h):
            for x in range(w):
                put(img, x0 + x, y0 + y, CAP_HI if name == "top" else CAP_SH)


# the front of the head, 8x8, over the Browncoat's: sleepy eyes under heavy lids; without the lantern they are wide open
FACE = {"": ["........",
             "........",
             ".lll.lll",
             ".LLL.LLL",
             ".epe.epe",
             "...ll...",
             ".hhHHhh.",
             "hhkddkhh"],
        "lost": ["........",
                 "........",
                 ".eee.eee",
                 ".epe.epe",
                 ".eEe.eEe",
                 "...ll...",
                 ".hhHHhh.",
                 "hh.kk.hh"]}
FACE_PAL = {"l": LID, "L": LID_SH, "e": EYE, "E": EYE_SH, "p": PUPIL, "h": HAIR, "H": HAIR_HI, "k": PUPIL, "d": c("2b1a1a")}

# the front of the coat, 8x12: a scarf, two rows of brass buttons, a belt
COAT_FRONT = ["sSRRRRSs",
              "SRSRRSRS",
              ".sSRRSs.",
              "...RR...",
              ".b.SRb..",
              "...sS...",
              "........",
              ".b...b..",
              "........",
              "KKKbBKKK",
              "........",
              ".b...b.."]
KEYS = [".bBb.",
        "b...b",
        "b...b",
        ".bBb.",
        "i.b.i",
        "I.i.I",
        "iiIii"]


def lantern(img):
    P = {"i": IRON, "I": IRON_HI, "d": IRON_DP, "g": GLASS_SH, "G": GLASS, "y": GLASS_HI, "w": FLAME}
    rows(img, 40, 64, [".II.", "I..I", "i..i"], P)
    for box in ((48, 64, 3, 1, 3), (60, 64, 6, 1, 6), (60, 71, 6, 1, 6)):
        for name, (x0, y0, w, h) in faces(*box).items():
            for y in range(h):
                for x in range(w):
                    put(img, x0 + x, y0 + y, IRON_HI if name == "top" and 0 < x < w - 1 and 0 < y < h - 1 else IRON if name != "bottom" else IRON_DP)
    f = faces(84, 64, 5, 6, 5)
    for i, name in enumerate(SIDES):
        x0, y0, _, _ = f[name]
        rows(img, x0, y0, ["iGGGi", "iGyGi", "dyFyd".replace("F", "w"), "iywyi", "iGwGi", "dgGgd"], P)
    for name in ("top", "bottom"):
        x0, y0, w, h = f[name]
        for y in range(h):
            for x in range(w):
                put(img, x0 + x, y0 + y, IRON_DP)


def draw(look):
    rng = random.Random(77)
    coat = Image.open(BROWNCOAT).convert("RGBA")
    img = Image.new("RGBA", (128, 128), CLEAR)
    img.paste(coat.crop((0, 0, 32, 16)), (0, 0))
    # plain skin where the Browncoat's own eyes and mouth are, then the sleepy face
    skin = coat.crop((0, 8, 8, 16))
    for y in range(2, 8):
        for x in range(8):
            put(img, 8 + x, 8 + y, skin.getpixel((x, y)))
    rows(img, 8, 8, FACE[look], FACE_PAL)
    # grey hair under the cap, whiskers down the cheeks
    f = faces(32, 0, 8, 8, 8)
    for name in ("west", "east", "south"):
        x0, y0, w, h = f[name]
        for x in range(w):
            length = {"south": 6, "west": 5 if x < 5 else 7, "east": 5 if x > 2 else 7}[name] - (x * 7 % 3 == 0)
            for y in range(2, length):
                put(img, x0 + x, y0 + y, HAIR_SH if y == length - 1 else HAIR_HI if (x + y) % 4 == 0 else HAIR)
    # the nightcap
    stripes(img, faces(64, 12, 8, 3, 8), offset=1)
    band = faces(64, 0, 9, 3, 9)
    for name, (x0, y0, w, h) in band.items():
        for y in range(h):
            for x in range(w):
                put(img, x0 + x, y0 + y, CAP_HI if (x + y) % 3 == 0 else CAP if name != "south" else CAP_SH)
    stripes(img, faces(64, 23, 5, 5, 5), offset=0)
    stripes(img, faces(84, 23, 3, 5, 3), offset=1)
    for name, (x0, y0, w, h) in faces(96, 23, 3, 3, 3).items():
        for y in range(h):
            for x in range(w):
                put(img, x0 + x, y0 + y, CAP_HI if (x + y) % 2 == 0 else CAP)
    # the coat: body, its overlay with the front, the tails
    coat_box(img, rng, faces(16, 16, 8, 12, 4))
    over = faces(16, 32, 8, 12, 4)
    coat_box(img, rng, over)
    P = {"s": SCARF_SH, "S": SCARF, "R": SCARF_HI, "b": BRASS, "B": BRASS_HI, "K": c("4a3018")}
    x0, y0, _, _ = over["north"]
    rows(img, x0, y0, COAT_FRONT, P)
    for name in ("west", "east", "south"):
        x0, y0, w, _ = over[name]
        for x in range(w):
            put(img, x0 + x, y0, SCARF if x % 3 else SCARF_SH)
            put(img, x0 + x, y0 + 1, SCARF_HI if x % 4 == 1 else SCARF)
            put(img, x0 + x, y0 + 9, P["K"])
    x0, y0, w, d = over["top"]
    for y in range(d):
        for x in range(w):
            put(img, x0 + x, y0 + y, SCARF_SH if (x + y) % 2 else SCARF)
    tails = faces(0, 64, 9, 9, 5)
    coat_box(img, rng, tails)
    x0, y0, w, h = tails["north"]
    for y in range(h):                                                    # open in front: the pyjamas show
        half = 1 + y // 4
        for x in range(w):
            if abs(x - 4) < half:
                put(img, x0 + x, y0 + y, CLEAR)
            elif abs(x - 4) == half:
                put(img, x0 + x, y0 + y, COAT_DP)
    for name in SIDES:                                                    # a worn hem
        x0, y0, w, h = tails[name]
        for x in range(w):
            if img.getpixel((x0 + x, y0 + h - 1))[3]:
                put(img, x0 + x, y0 + h - 1, CLEAR if (x * 5 + len(name)) % 4 == 0 else COAT_DP)
    x0, y0, w, h = tails["bottom"]
    for y in range(h):
        for x in range(w):
            put(img, x0 + x, y0 + y, CLEAR)
    rows(img, 28, 64, KEYS, {"b": BRASS_SH, "B": BRASS_HI, "i": BRASS, "I": BRASS_HI})
    # sleeves with a brass button at the cuff, the Browncoat's hands
    for (u, v), (cu, cv) in (((40, 16), (40, 16)), ((32, 48), (32, 48))):
        img.paste(coat.crop((cu, cv, cu + 16, cv + 16)), (u, v))
        f = faces(u, v, 4, 12, 4)
        for name in SIDES:
            coat_cloth(img, f[name], rng, 0.1, 0, 10)
            x0, y0, w, _ = f[name]
            for x in range(w):
                put(img, x0 + x, y0 + 9, COAT_DP)
        coat_cloth(img, f["top"], rng, -0.1)
        for name in ("west", "east"):
            put(img, f[name][0] + 1, f[name][1] + 8, BRASS)
    # striped pyjama legs and slippers
    for u, v in ((0, 16), (16, 48)):
        f = faces(u, v, 4, 12, 4)
        stripes(img, f, offset=1)
        for name in SIDES:
            x0, y0, w, h = f[name]
            for y in range(9, 12):
                for x in range(w):
                    put(img, x0 + x, y0 + y, SLIP_SH if y == 11 else SLIP_HI if (x + y) % 4 == 0 else SLIP)
        x0, y0, w, h = f["bottom"]
        for y in range(h):
            for x in range(w):
                put(img, x0 + x, y0 + y, SLIP_SH)
        put(img, f["north"][0] + 1, f["north"][1] + 9, CAP_HI)            # a pompom on each
        put(img, f["north"][0] + 2, f["north"][1] + 9, CAP)
    if look != "lost":
        lantern(img)
    return img


def only_glow(img):
    out = Image.new("RGBA", img.size, CLEAR)
    for y in range(img.height):
        for x in range(img.width):
            if img.getpixel((x, y)) in GLOWING:
                put(out, x, y, img.getpixel((x, y)))
    return out


def block():
    """Laid out like vanilla's lantern: sides 0,2-6,9; top and bottom 0,9-6,15; the cap 1,0-5,2; chain links at the right."""
    img = Image.new("RGBA", (16, 16), CLEAR)
    P = {"i": IRON, "I": IRON_HI, "d": IRON_DP, "g": GLASS_SH, "G": GLASS, "y": GLASS_HI, "w": FLAME}
    rows(img, 0, 0, [".iIIi.", ".dIId.",
                     "IIIIII", "iGyyGi", "dGwyGd", "iywwyi", "iGwwGi", "dgGGgd", "iIIIIi",
                     "diiiid", "iIiiIi", "iiIIii", "iiIIii", "iIiiIi", "diiiid"], P)
    rows(img, 11, 1, [".I.", "I.i"], P)
    rows(img, 11, 3, ["i.i", ".i."], P)
    rows(img, 11, 6, ["i.I", ".i.", ".I.", "I.i"], P)
    rows(img, 11, 10, [".i.", "i.I", "I.i", ".i."], P)
    return img


ITEM = ["................",
        "......III.......",
        ".....I...I......",
        ".....i...i......",
        "......iii.......",
        ".....iIIIi......",
        "...iIIIIIIIi....",
        "....dGGyGGd.....",
        "....iGywyGi.....",
        "....iywwwyi.....",
        "....iywwwyi.....",
        "....iGywyGi.....",
        "....dgGGGgd.....",
        "...iIIIIIIIi....",
        "....ddddddd.....",
        "................"]
EGG = ["......tttt......",
       ".....tCCCCtt....",
       "....CCttttCCCw..",
       "...cccccccccCWw.",
       "...HggggggggHw..",
       "..HgllggllgggH..",
       "..HgepggepgggH..",
       "..hggghhhhgggh..",
       "..srrrrrrrrrrs..",
       "..nsrrssrrssnn..",
       "..nbnnnnbnnnnd..",
       "..nnnnnnnnnGyd..",
       "...bnnnnbnnywy..",
       "...nnnnnnnnGyd..",
       "....ddnnnnddd...",
       "................"]


def small(pattern):
    img = Image.new("RGBA", (16, 16), CLEAR)
    rows(img, 0, 0, pattern, {"i": IRON, "I": IRON_HI, "d": COAT_DP if pattern is EGG else IRON_DP, "g": c("4a7350") if pattern is EGG else GLASS_SH,
                              "G": GLASS, "y": GLASS_HI, "w": FLAME, "t": STR, "C": CAP, "c": CAP_HI, "W": CAP_HI, "H": HAIR, "h": HAIR_HI,
                              "l": LID_SH, "e": EYE, "p": PUPIL, "s": SCARF_SH, "r": SCARF, "n": COAT, "b": BRASS})
    return img


def main():
    os.makedirs(ENTITY_DIR, exist_ok=True)
    usual, lost = draw(""), draw("lost")
    glow, lamp, item, egg = only_glow(usual), block(), small(ITEM), small(EGG)
    usual.save(os.path.join(ENTITY_DIR, ID + ".png"))
    lost.save(os.path.join(ENTITY_DIR, ID + "_lost.png"))
    glow.save(os.path.join(ENTITY_DIR, ID + "_emissive.png"))
    lamp.save(os.path.join(ROOT, "block", "keepers_lantern.png"))
    item.save(os.path.join(ROOT, "item", "keepers_lantern.png"))
    egg.save(os.path.join(ROOT, "item", "spawn_egg", ID + ".png"))
    if len(sys.argv) > 1:
        sheet = Image.new("RGBA", (128 * 12 + 210, 128 * 6), (70, 90, 120, 255))
        for i, im in enumerate((usual, lost)):
            sheet.alpha_composite(im.resize((768, 768), Image.NEAREST), (i * 768, 0))
        for i, im in enumerate((lamp, item, egg)):
            sheet.alpha_composite(im.resize((192, 192), Image.NEAREST), (1545, 10 + i * 200))
        sheet.save(os.path.join(sys.argv[1], ID + "_preview.png"))


if __name__ == "__main__":
    main()
