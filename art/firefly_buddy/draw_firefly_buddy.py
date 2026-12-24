#!/usr/bin/env python3
"""Textures for the Firefly Buddy, a round bush with fireflies living in it.

Usage (needs Pillow), from the repository root:
    python3 art/firefly_buddy/draw_firefly_buddy.py [preview_dir]

Writes into src/main/resources/assets/sproutsquad/textures/:
    entity/plant/firefly_buddy/firefly_buddy.png, firefly_buddy_sleep.png  (64x64)
    entity/plant/firefly_buddy/firefly_buddy_emissive.png                  (64x64, the fireflies' lamps, full-bright)
    item/plant_icon/firefly_buddy.png                                      (16x16)
and, if preview_dir is given, firefly_buddy_preview.png there (the sheet and the icon, x8).

The UV layout follows FireflyBuddyModel.createBodyLayer(). Style: the style guide in docs/en/WORKSHOP.md - light from
above, no black outlines, eyes #111f0a with a 1px shine; only the fireflies glow.
"""
import os
import random
import sys
from PIL import Image

ROOT = os.path.join("src", "main", "resources", "assets", "sproutsquad", "textures")
ID = "firefly_buddy"
ENTITY_DIR = os.path.join(ROOT, "entity", "plant", ID)
ICON_PATH = os.path.join(ROOT, "item", "plant_icon", ID + ".png")


def c(h, a=255):
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


CLEAR = (0, 0, 0, 0)
LEAF_DEEP, LEAF_SH, LEAF, LEAF_HI, LEAF_TIP = c("2d5213"), c("3f6d1f"), c("4a7e26"), c("79b930"), c("98e244")
TWIG_SH, TWIG, TWIG_HI = c("595a32"), c("756c41"), c("a17d37")                      # the twigs of a wild firefly bush
LAMP_SH, LAMP, LAMP_HI, LAMP_TIP = c("c9a21f"), c("ecd23c"), c("f7f07a"), c("ffffe1")  # a firefly's lamp
BUG, BUG_HI, WING = c("4a3a24"), c("6b5434"), c("d8e0c8")
EYE, SHINE = c("111f0a"), c("ffffff")
PAL = {"d": LEAF_DEEP, "s": LEAF_SH, "l": LEAF, "h": LEAF_HI, "t": LEAF_TIP, "b": TWIG_SH, "w": TWIG, "W": TWIG_HI,
       "Y": LAMP_SH, "y": LAMP, "L": LAMP_HI, "T": LAMP_TIP, "g": BUG, "G": BUG_HI, "v": WING, "e": EYE, "x": SHINE}
GLOWING = {LAMP_SH, LAMP, LAMP_HI, LAMP_TIP}


def fill(img, x, y, w, h, col):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            img.putpixel((xx, yy), col)


def rows(img, x, y, pattern, palette=PAL):
    """Paint a small pixel pattern: each string is a row, each char a palette key ('.' = skip)."""
    for dy, line in enumerate(pattern):
        for dx, ch in enumerate(line):
            if ch != ".":
                img.putpixel((x + dx, y + dy), palette[ch])


def leaves(img, x, y, w, h, rnd, top=False):
    """Foliage: small leaves of two or three pixels, lighter towards the top."""
    fill(img, x, y, w, h, LEAF if top else LEAF_SH)
    for yy in range(h):
        light = 1.0 if top else 1.0 - yy / max(1, h - 1)
        for xx in range(w):
            if (xx + 2 * yy) % 4 == 0 and rnd.random() < 0.75:
                img.putpixel((x + xx, y + yy), LEAF_HI if rnd.random() < light * 0.8 else LEAF)
                if xx + 1 < w:
                    img.putpixel((x + xx + 1, y + yy), LEAF)
                if yy + 1 < h:
                    img.putpixel((x + xx, y + yy + 1), LEAF_SH if light > 0.4 else LEAF_DEEP)
    if not top:
        fill(img, x, y + h - 1, w, 1, LEAF_DEEP)


TWIGS = ["....h.........",
         "...hl...h..h..",
         ".h..w..hl..lh.",
         ".lh.w...w..w..",
         "..w.wW..w.Ww..",
         "..Wwww.WwwW...",
         "...bwwwwwb...."]


def draw_body(sleeping):
    img = Image.new("RGBA", (64, 64), CLEAR)
    rnd = random.Random(11)
    # ---- bush: box 10x8x9 at (0,0); front at (9,9) ----
    leaves(img, 9, 0, 10, 9, rnd, top=True)
    fill(img, 19, 0, 10, 9, LEAF_DEEP)
    for u, w in ((0, 9), (9, 10), (19, 9), (28, 10)):
        leaves(img, u, 9, w, 8, rnd)
    # the face: two eyes, a smile; a lighter patch under it keeps it readable
    fill(img, 10, 11, 8, 5, LEAF)
    fill(img, 11, 10, 6, 1, LEAF)
    if sleeping:
        rows(img, 10, 11, ["........", "........", "ee....ee", "...ee...", "........"])
    else:
        rows(img, 10, 11, [".xe..xe.", ".ee..ee.", ".ee..ee.", "h.e..e.h", "...ee..."])
    # ---- side tufts: box 3x4x5 at (40,0) ----
    leaves(img, 45, 0, 3, 5, rnd, top=True)
    fill(img, 48, 0, 3, 5, LEAF_DEEP)
    for u, w in ((40, 5), (45, 3), (48, 5), (53, 3)):
        leaves(img, u, 5, w, 4, rnd)
    # ---- twigs: planes 14x7 at (0,18) and (28,18) ----
    rows(img, 0, 18, TWIGS)
    rows(img, 28, 18, [r[::-1] for r in TWIGS])
    # ---- foot: box 4x1x4 at (0,26) ----
    fill(img, 0, 26, 16, 5, TWIG)
    fill(img, 4, 26, 4, 4, TWIG_HI)
    for x in range(0, 16, 3):
        img.putpixel((x, 30), TWIG_SH)
    # ---- the lazy firefly on top: body box 3x2x2 at (40,10), lamp box 2x2x2 at (50,10) ----
    fill(img, 40, 10, 10, 4, BUG)
    fill(img, 42, 10, 3, 2, BUG_HI)
    rows(img, 40, 12, ["Gg", "gg"])
    rows(img, 42, 12, ["eGe" if not sleeping else "ggg", "gGg"])
    fill(img, 50, 10, 8, 4, LAMP)
    fill(img, 52, 10, 2, 2, LAMP_HI)
    fill(img, 50, 13, 8, 1, LAMP_SH)
    rows(img, 52, 12, ["LT", "yL"])
    # ---- the ones in the air: box 1x1x1 at (40,16), wings: plane 3x0x1 at (46,16) ----
    fill(img, 40, 16, 4, 2, LAMP_HI)
    fill(img, 41, 16, 1, 1, LAMP_TIP)
    fill(img, 42, 16, 1, 1, LAMP)
    fill(img, 47, 16, 3, 1, WING)
    return img


def emissive(body):
    """The lamps alone; the layer is added on top of the lit texture, so it is a little darker."""
    out = Image.new("RGBA", body.size, CLEAR)
    for y in range(body.height):
        for x in range(body.width):
            p = body.getpixel((x, y))
            if p in GLOWING:
                out.putpixel((x, y), (int(p[0] * 0.8), int(p[1] * 0.8), int(p[2] * 0.6), 210))
    return out


ICON = ["..L........T..",
        ".....h..h.....",
        "..hw.gLL.wh...",
        "...w.gyL.w..L.",
        "...hhlhhlhh...",
        "..hlhhlhhlhs..",
        ".hllllllllhls.",
        ".hlxellxellls.",
        ".lleelleellsd.",
        ".sllllllllssd.",
        ".sslleelllssd.",
        "..sslllllssd..",
        "...ddsdssdd...",
        ".....wwww....."]


def main():
    os.makedirs(ENTITY_DIR, exist_ok=True)
    awake, asleep = draw_body(False), draw_body(True)
    for name, img in {ID: awake, ID + "_sleep": asleep, ID + "_emissive": emissive(awake)}.items():
        img.save(os.path.join(ENTITY_DIR, name + ".png"))
    icon = Image.new("RGBA", (16, 16), CLEAR)
    rows(icon, 1, 1, ICON)
    icon.save(ICON_PATH)
    if len(sys.argv) > 1:
        k = 8
        out = Image.new("RGBA", (64 * k + 200, 32 * k), c("3c4a52"))
        out.alpha_composite(awake.resize((64 * k, 64 * k), Image.NEAREST).crop((0, 0, 64 * k, 32 * k)), (0, 0))
        out.alpha_composite(icon.resize((12 * 16, 12 * 16), Image.NEAREST), (64 * k + 4, 20))
        out.save(os.path.join(sys.argv[1], ID + "_preview.png"))


if __name__ == "__main__":
    main()
