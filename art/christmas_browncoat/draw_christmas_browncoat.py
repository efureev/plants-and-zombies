#!/usr/bin/env python3
"""Textures for the Christmas Zombie, a variant of the Browncoat.

Usage (needs Pillow), from the repository root:
    python3 art/christmas_browncoat/draw_christmas_browncoat.py [preview_dir]

Made out of the original's textures: the Snowcoat's coat dyed red and the Browncoat's head, with a red hat and a cotton
beard on the head's outer layer, a belt with a buckle, and a spawn egg to match. Writes into
src/main/resources/assets/sproutsquad/textures/:
    entity/zombie/browncoat/browncoat_christmas.png, browncoat_christmas_baby.png   (64x64)
    item/spawn_egg/browncoat/christmas.png                                          (16x16)
"""
import os
import sys
from PIL import Image

ROOT = os.path.join("src", "main", "resources", "assets", "sproutsquad", "textures")
SKINS = os.path.join(ROOT, "entity", "zombie", "browncoat")
EGGS = os.path.join(ROOT, "item", "spawn_egg", "browncoat")


def c(h):
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


CLEAR = (0, 0, 0, 0)
REDS = [c("6d1218"), c("8c1a1e"), c("a82226"), c("c22c2c")]
RED_SH, RED, RED_HI = REDS[1], REDS[2], REDS[3]
WHITE, WHITE_SH = c("ece6e0"), c("cbc2bd")
BELT, BELT_HI, GOLD = c("1c1718"), c("332a2a"), c("e8b52e")


def red_for(p):
    """The coat's blues by brightness, onto four reds."""
    light = (p[0] + p[1] * 2 + p[2]) / 4
    return REDS[0] if light < 95 else REDS[1] if light < 112 else REDS[2] if light < 132 else REDS[3]


def dyed(img):
    out = img.copy()
    for y in range(img.height):
        for x in range(img.width):
            p = img.getpixel((x, y))
            if p[3] and p[1] - p[0] > 40 and p[2] > p[1]:  # the coat's blue, not the jeans'
                out.putpixel((x, y), red_for(p))
    return out


def fill(img, x, y, w, h, col):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            img.putpixel((xx, yy), col)


def hat_and_beard(img, plain, u, v, size, beard):
    """The head from the plain Browncoat; the hat on it and on the outer layer (32 px to the right)."""
    around = size * 4
    img.paste(plain.crop((u, v, u + around, v + 2 * size)), (u, v))
    outer = u + 32
    fill(img, outer, v, around, 2 * size, CLEAR)
    # the top and the first row under it are red, the brim is on the outer layer and stands out a little
    fill(img, u + size, v, size, size, RED)
    for x, y in ((1, 1), (2, 1), (1, 2), (4, 3), (3, 4)):
        img.putpixel((u + size + x, v + y), RED_HI)
    fill(img, u + size, v + size - 1, size, 1, RED_SH)
    side = v + size
    fill(img, u, side, around, 1, RED)
    fill(img, outer, side + 1, around, 1, WHITE)
    for x in range(outer + 1, outer + around, 3):
        img.putpixel((x, side + 1), WHITE_SH)
    # the hat's end hangs over the left side of the head, with a pompom
    left = outer + 2 * size
    fill(img, outer + 2 * size - 3, v + size // 2 - 1, 3, 2, RED_HI)
    fill(img, left + 2, side, 2, 2, RED)
    fill(img, left + 2, side + 2, 2, 2, WHITE)
    img.putpixel((left + 3, side + 3), WHITE_SH)
    # the cotton beard, a little askew
    front = outer + size
    for dy, line in enumerate(beard):
        for dx, ch in enumerate(line):
            if ch != ".":
                img.putpixel((front + dx, side + size - len(beard) + dy), WHITE if ch == "w" else WHITE_SH)


def grown_up():
    img = dyed(Image.open(os.path.join(SKINS, "browncoat_snowcoat.png")).convert("RGBA"))
    plain = Image.open(os.path.join(SKINS, "browncoat.png")).convert("RGBA")
    hat_and_beard(img, plain, 0, 0, 8, ["w......s", "ww....ww", ".wwswwws"])
    # belt: body 8x12x4 at (16,16), its sides from y 20
    fill(img, 16, 28, 24, 1, BELT)
    fill(img, 16, 29, 24, 1, BELT_HI)
    fill(img, 23, 28, 2, 2, GOLD)
    fill(img, 16, 44, 24, 2, CLEAR)  # the outer layer does not cover it
    return img


def baby():
    img = dyed(Image.open(os.path.join(SKINS, "browncoat_snowcoat_baby.png")).convert("RGBA"))
    plain = Image.open(os.path.join(SKINS, "browncoat_baby.png")).convert("RGBA")
    hat_and_beard(img, plain, 3, 3, 6, ["w....w", ".wwsww"])
    fill(img, 16, 21, 12, 1, BELT)   # body 4x5x2 at (16,16), its sides from y 18
    fill(img, 19, 21, 2, 1, GOLD)
    return img


def egg():
    img = Image.open(os.path.join(EGGS, "snowcoat.png")).convert("RGBA")
    plain = Image.open(os.path.join(EGGS, "browncoat.png")).convert("RGBA")
    img = dyed(img)
    for y in range(16):
        for x in range(16):
            p = plain.getpixel((x, y))
            if not p[3]:
                continue
            if y < 4:
                img.putpixel((x, y), RED_SH if plain.getpixel((min(x + 1, 15), y))[3] == 0 or y == 1 else RED)
            elif y == 4 or y == 5:
                img.putpixel((x, y), WHITE if (x + y) % 3 else WHITE_SH)
            elif y < 9:
                img.putpixel((x, y), p)
    fill(img, 10, 0, 2, 2, WHITE)
    img.putpixel((11, 1), WHITE_SH)
    return img


def main():
    skins = {"browncoat_christmas": grown_up(), "browncoat_christmas_baby": baby()}
    for name, img in skins.items():
        img.save(os.path.join(SKINS, name + ".png"))
    icon = egg()
    icon.save(os.path.join(EGGS, "christmas.png"))
    if len(sys.argv) > 1:
        k = 8
        out = Image.new("RGBA", (64 * k * 2 + 16 * k, 64 * k), c("3c3c46"))
        for i, img in enumerate(skins.values()):
            out.alpha_composite(img.resize((64 * k, 64 * k), Image.NEAREST), (i * 64 * k, 0))
        out.alpha_composite(icon.resize((16 * k, 16 * k), Image.NEAREST), (128 * k, 0))
        out.save(os.path.join(sys.argv[1], "christmas_preview.png"))


if __name__ == "__main__":
    main()
