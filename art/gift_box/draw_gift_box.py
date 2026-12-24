#!/usr/bin/env python3
"""The Gift Box item: a red box with a sunny ribbon, its bow is a sprout with two leaves.

Usage (needs Pillow), from the repository root:
    python3 art/gift_box/draw_gift_box.py [preview_dir]

Writes src/main/resources/assets/sproutsquad/textures/item/gift_box.png (16x16) and, if preview_dir is given,
gift_box_preview.png there (x16). Style: the style guide in docs/en/WORKSHOP.md - light from above, no black outlines.
"""
import os
import sys
from PIL import Image

OUT = os.path.join("src", "main", "resources", "assets", "sproutsquad", "textures", "item", "gift_box.png")


def c(h):
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


PALETTE = {
    "D": c("7a1418"), "r": c("a51d20"), "R": c("c92a2a"), "P": c("e04b40"), "W": c("f27a68"),  # red paper, dark to light
    "o": c("b8740f"), "y": c("ecb427"), "Y": c("f6cf37"), "L": c("fdf08a"),                     # sun-yellow ribbon
    "g": c("3f6b1f"), "G": c("5f9a2a"), "l": c("79b930"), "H": c("98e244"),                     # the sprout
}
PICTURE = [
    "................",
    "..ggg......ggg..",
    ".gHHlg....glHHg.",
    ".gHllGg..gGllHg.",
    "..glGGlggGGGlg..",
    "...ggGGllGGgg...",
    ".WWWWWgLYgWWWWW.",
    ".PPPPPPLYyPPPPP.",
    ".RRRRRRLYyRRRRr.",
    ".DDDDDDyyoDDDDD.",
    "..RPPPRLYyPPRr..",
    "..RPPRRLYyRRRr..",
    "..yyyyyYYyyyyo..",
    "..RPRRRLYyRRrr..",
    "..RRRRRLYyRrrr..",
    "..DDDDDyooDDDD..",
]


def main():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(PICTURE):
        assert len(row) == 16, (y, len(row))
        for x, key in enumerate(row):
            if key != ".":
                img.putpixel((x, y), PALETTE[key])
    img.save(OUT)
    if len(sys.argv) > 1:
        img.resize((256, 256), Image.NEAREST).save(os.path.join(sys.argv[1], "gift_box_preview.png"))


if __name__ == "__main__":
    main()
