#!/usr/bin/env python3
"""Textures for the Crypt under the graveyard: its bricks and the key to its vault.

Usage (needs Pillow), from the repository root:
    python3 art/graveyard_crypt/draw_crypt.py [preview_dir]

Writes into src/main/resources/assets/sproutsquad/textures/:
    block/grave_bricks.png, cracked_grave_bricks.png, mossy_grave_bricks.png, chiseled_grave_bricks.png   (16x16)
    item/crypt_key.png                                                                                    (16x16)
and, if preview_dir is given, crypt_preview.png there (every texture, the bricks as a wall of 2x2, x8).
"""
import os
import random
import sys
from PIL import Image

ROOT = os.path.join("src", "main", "resources", "assets", "sproutsquad", "textures")


def c(h, a=255):
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


JOINT, DEEP, DARK, BASE, LIGHT, EDGE = c("2c2834"), c("3b3646"), c("4b4558"), c("5c556b"), c("6f677f"), c("857c95")
MOSS_SH, MOSS, MOSS_HI = c("4c5a47"), c("66775c"), c("8b9a7c")          # the pale moss of the graveyard
BONE_SH, BONE, BONE_HI = c("8f8466"), c("cfc49c"), c("f1ead0")
INK, GEM_SH, GEM, GEM_HI = c("1c1826"), c("5c2f86"), c("9450cf"), c("d3a2f5")


def bricks(seed=3):
    """Two courses of long bricks, half a brick apart, lit from above."""
    rng = random.Random(seed)
    img = Image.new("RGBA", (16, 16), JOINT)
    for y0, xs in ((0, (0, 8)), (8, (-4, 4, 12))):
        for x0 in xs:
            for x in range(x0, x0 + 7):
                for y in range(y0, y0 + 7):
                    if not 0 <= x < 16:
                        continue
                    col = rng.choice((BASE, BASE, BASE, BASE, LIGHT, DARK))
                    if y == y0:
                        col = EDGE if rng.random() < 0.6 else LIGHT
                    elif y == y0 + 6 or x == x0 + 6:
                        col = DARK if rng.random() < 0.7 else DEEP
                    elif x == x0:
                        col = LIGHT
                    img.putpixel((x, y), col)
    return img


def cracked():
    img = bricks()
    for x, y in ((3, 0), (3, 1), (4, 2), (4, 3), (3, 4), (2, 5), (2, 6), (5, 3), (6, 4), (11, 2), (10, 3), (10, 4), (11, 5), (12, 6),
                 (9, 8), (9, 9), (8, 10), (8, 11), (7, 12), (6, 13), (6, 14), (9, 11), (10, 12), (14, 10), (13, 11), (13, 12), (1, 11), (0, 12), (1, 13)):
        img.putpixel((x, y), INK if (x + y) % 3 else JOINT)
        if x + 1 < 16 and img.getpixel((x + 1, y)) not in (INK, JOINT) and (x * 5 + y) % 4 == 0:
            img.putpixel((x + 1, y), EDGE)
    return img


def mossy():
    img = bricks()
    rng = random.Random(11)
    # moss hangs from the joints and thins out below them
    for x in range(16):
        for y0, deep in ((7, rng.choice((0, 1, 2, 3, 4))), (15, rng.choice((0, 0, 1, 2)))):
            for k in range(deep):
                y = (y0 + k) % 16
                img.putpixel((x, y), (MOSS_HI if k == 0 else MOSS) if rng.random() < 0.75 else MOSS_SH)
    for x, y, col in ((2, 3, MOSS), (3, 3, MOSS_HI), (3, 4, MOSS_SH), (12, 2, MOSS), (12, 3, MOSS_SH), (13, 2, MOSS_HI)):
        img.putpixel((x, y), col)
    return img


def chiseled():
    """A frame with a face asleep: two closed eyes and a peaceful smile, more bedtime than doom."""
    img = Image.new("RGBA", (16, 16), BASE)
    rng = random.Random(5)
    for x in range(16):
        for y in range(16):
            if x in (0, 15) or y in (0, 15):
                col = JOINT if (y == 15 or x == 15) else DARK
            elif x in (1, 14) or y in (1, 14):
                col = EDGE if (y == 1 or x == 1) else DARK
            elif x in (2, 13) or y in (2, 13):
                col = DEEP if (y == 2 or x == 2) else LIGHT
            else:
                col = rng.choice((BASE, BASE, BASE, LIGHT, DARK))
            img.putpixel((x, y), col)
    for x, y in ((4, 6), (5, 7), (6, 6), (9, 6), (10, 7), (11, 6), (5, 10), (6, 11), (7, 11), (8, 11), (9, 11), (10, 10)):
        img.putpixel((x, y), INK)
        if y + 1 < 13:
            img.putpixel((x, y + 1), EDGE) if img.getpixel((x, y + 1)) != INK else None
    return img


KEY = [
    "................",
    "..kkkkk.........",
    ".kHBBBBk........",
    "kHBBBBBSk.......",
    "kBkkBkkSk.......",
    "kBkpBkpSk.......",
    "kBBBBBBSk.......",
    ".kBkSkSk........",
    "..kBBSkk........",
    "...kkkBSk.......",
    ".....kHBSk......",
    "......kHBSkk....",
    ".......kHBSBk...",
    "........kHBSk...",
    ".......kBSkBSk..",
    "........kk.kk...",
]


def key():
    """A bone key; its bow is a skull with lilac eyes."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    palette = {"k": INK, "H": BONE_HI, "B": BONE, "S": BONE_SH, "p": GEM}
    for y, line in enumerate(KEY):
        for x, ch in enumerate(line):
            if ch != ".":
                img.putpixel((x, y), palette[ch])
    return img


def main():
    blocks = {"grave_bricks": bricks(), "cracked_grave_bricks": cracked(), "mossy_grave_bricks": mossy(), "chiseled_grave_bricks": chiseled()}
    for name, img in blocks.items():
        img.save(os.path.join(ROOT, "block", name + ".png"))
    item = key()
    item.save(os.path.join(ROOT, "item", "crypt_key.png"))
    if len(sys.argv) > 1:
        sheet = Image.new("RGBA", (34 * 5, 34), (120, 130, 120, 255))
        for i, img in enumerate(blocks.values()):
            for dx, dy in ((0, 0), (16, 0), (0, 16), (16, 16)):
                sheet.paste(img, (i * 34 + 1 + dx, 1 + dy))
        sheet.alpha_composite(item, (4 * 34 + 9, 9))
        sheet.resize((sheet.width * 8, sheet.height * 8), Image.NEAREST).save(os.path.join(sys.argv[1], "crypt_preview.png"))


if __name__ == "__main__":
    main()
