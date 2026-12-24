#!/usr/bin/env python3
"""Textures for the Eyeblossom Watcher, a flower with one big eye and a small one, and the icon of its Spotted effect.

Usage (needs Pillow), from the repository root:
    python3 art/eyeblossom_watcher/draw_eyeblossom_watcher.py [preview_dir]

Writes into src/main/resources/assets/sproutsquad/textures/:
    entity/plant/eyeblossom_watcher/eyeblossom_watcher.png, _alert.png, _sleep.png       (64x64)
    entity/plant/eyeblossom_watcher/eyeblossom_watcher_emissive.png, _alert_emissive.png (64x64, the irises, full-bright)
    item/plant_icon/eyeblossom_watcher.png                                               (16x16)
    mob_effect/spotted.png                                                               (18x18)
and, if preview_dir is given, eyeblossom_watcher_preview.png there (the sheets, x8).

The UV layout follows EyeblossomWatcherModel.createBodyLayer(). Style: the style guide in docs/en/WORKSHOP.md; the greys and
the orange are those of the vanilla eyeblossom, so that it looks at home among them.
"""
import os
import sys
from PIL import Image

ROOT = os.path.join("src", "main", "resources", "assets", "sproutsquad", "textures")
ID = "eyeblossom_watcher"
ENTITY_DIR = os.path.join(ROOT, "entity", "plant", ID)
ICON_PATH = os.path.join(ROOT, "item", "plant_icon", ID + ".png")
EFFECT_PATH = os.path.join(ROOT, "mob_effect", "spotted.png")


def c(h, a=255):
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


CLEAR = (0, 0, 0, 0)
DARK, SHADE, GREY, GREY_HI = c("302e2e"), c("3d3636"), c("5b5251"), c("817279")       # the outside of the petals, the bark
PALE_SH, PALE, PALE_HI, WHITE = c("a0959a"), c("c9bcc6"), c("e5dde4"), c("fefdfe")       # their inside
IRIS_SH, IRIS, IRIS_HI = c("c2540c"), c("ec7214"), c("efa337")
STEM_SH, STEM, STEM_HI = c("4a5340"), c("65705a"), c("849074")                         # a stem of the pale garden, a little green
PUPIL = c("111f0a")
PAL = {"d": DARK, "s": SHADE, "g": GREY, "G": GREY_HI, "a": PALE_SH, "p": PALE, "P": PALE_HI, "w": WHITE,
       "o": IRIS_SH, "O": IRIS, "y": IRIS_HI, "x": PUPIL, "h": WHITE, "t": STEM_SH, "T": STEM, "I": STEM_HI}
GLOWING = {IRIS_SH, IRIS, IRIS_HI}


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


# The front of the bloom, 7x7: a lid all around, the white of the eye, an iris and a round pupil.
EYE = {"": ["aPPPPPa",
            "PwOOOwP",
            "aOxxhOa",
            "aOxxxOa",
            "aOxxxOa",
            "swoOows",
            "gsaaasg"],
       # a zombie in sight: the lids narrowed, the pupil a slit
       "alert": ["gaPPPag",
                 "GgGGGgG",
                 "PgOxhgP",
                 "aOyxyOa",
                 "aoOxOoa",
                 "saaaaas",
                 "gsggGsg"],
       "sleep": ["aPPPPPa",
                 "PPPPPPP",
                 "aPPPPPa",
                 "daPPPad",
                 "addddda",
                 "sdadads",
                 "gsaaasg"]}
BUD_EYE = {"": ["aPa", "yxO", "sOs"], "alert": ["gGg", "OxO", "sas"], "sleep": ["aPa", "ddd", "sas"]}


def draw_body(look):
    img = Image.new("RGBA", (64, 64), CLEAR)
    # ---- bloom: box 7x7x4 at (0,0); front at (4,4), sides at (0,4) and (11,4), back at (15,4) ----
    rows(img, 4, 0, ["GPPPPPG", "GPPPPPG", "gGGGGGg", "sgggggs"])           # top
    rows(img, 11, 0, ["sgggggs", "dsssssd", "dsssssd", "ddddddd"])          # bottom
    side = ["GGgs", "GGgs", "Ggss", "Ggss", "ggsd", "gssd", "ssdd"]
    rows(img, 0, 4, [r[::-1] for r in side])
    rows(img, 11, 4, side)
    rows(img, 15, 4, ["sgggggs", "ggsssgg", "gsdddsg", "gsdddsg", "gsdddsg", "ggsssgg", "sssssss"])  # back
    rows(img, 4, 4, EYE[look])

    # ---- petal: box 5x5x1 at (24,0), shared by all five; inside at (25,1), outside at (31,1) ----
    fill(img, 24, 0, 12, 6, GREY)
    rows(img, 25, 0, ["GPPPG"])                                                   # the tip
    rows(img, 30, 0, ["sssss"])
    rows(img, 24, 1, ["G", "G", "g", "g", "s"])
    rows(img, 30, 1, ["G", "G", "g", "g", "s"])
    rows(img, 25, 1, ["GPwPG", "PPwPP", "pPwPp", "apPpa", "saaas"])             # inside: pale, a light vein
    rows(img, 31, 1, ["gGGGg", "GgGgG", "gsGsg", "ggsgg", "dsssd"])             # outside: dark, as a closed bud

    # ---- stem: box 2x7x2 at (36,0) ----
    fill(img, 36, 0, 8, 9, STEM)
    fill(img, 38, 0, 2, 2, STEM_HI)
    for y in range(2, 9):
        for x in range(36, 44):
            img.putpixel((x, y), STEM_SH if x % 2 else (STEM_HI if y in (3, 6) else STEM))
    fill(img, 36, 8, 8, 1, STEM_SH)
    # ---- stalk of the bud: box 1x4x1 at (46,0) ----
    fill(img, 46, 0, 4, 5, STEM)
    fill(img, 46, 4, 4, 1, STEM_SH)
    fill(img, 48, 1, 1, 3, STEM_SH)
    # ---- bud: box 3x3x3 at (24,8); front at (27,11) ----
    rows(img, 27, 8, ["gGg", "GPG", "PPP"])                                      # top, lighter to the front
    rows(img, 30, 8, ["sss", "sds", "sss"])
    rows(img, 24, 11, ["sgG", "sgg", "dsg"])
    rows(img, 30, 11, ["Ggs", "ggs", "gsd"])
    rows(img, 33, 11, ["ggg", "sgs", "dsd"])
    rows(img, 27, 11, BUD_EYE[look])
    # ---- tufts of the bud: two 3x2 planes at (38,10) and (44,10) ----
    rows(img, 38, 10, ["G.G", "gPg"])
    # ---- leaves: plane 6x0x4 at (0,14), its top face at (4,14) ----
    rows(img, 4, 14, [".tTT..", "tTIITt", "TIIIIT", ".tTTt."])
    return img


def emissive(body):
    """The irises alone; the layer is added on top of the lit texture, so it is a little darker."""
    out = Image.new("RGBA", body.size, CLEAR)
    for y in range(body.height):
        for x in range(body.width):
            p = body.getpixel((x, y))
            if p in GLOWING:
                out.putpixel((x, y), (int(p[0] * 0.85), int(p[1] * 0.75), int(p[2] * 0.6), 190))
    return out


ICON = [".....GPPG.....",
        "..Gg.gPPg.gG..",
        "..PPg.gg.gPP..",
        "..gPPaPPaPPg..",
        "....PwOOwP....",
        "...aOxxhhOa...",
        "...aOxxxhOa...",
        "...aoxxxxoa...",
        ".gGPPwoowPPGg.",
        ".GPPgsaasgPPG.",
        "..gg..tT..gg..",
        ".tT...tT..Tt..",
        "..tTI.tT.ITt..",
        "....tTTTTt...."]

EFFECT = ["..................",
          ".......dddd.......",
          "....ddddppdddd....",
          "...dppPPwwPPppd...",
          "..dpwwwOOOOwwwpd..",
          ".dpwwOOyyyyOOwwpd.",
          ".dpwOOyyxxhhOOwpd.",
          "dpwwOyyxxxhhyOwwpd",
          "dpwwOyyxxxxxyOwwpd",
          ".dpwOOyxxxxyOOwpd.",
          ".dpwwOOyxxyOOwwpd.",
          "..dpwwwOOOOwwwpd..",
          "...dppPPwwPPppd...",
          "....ddddppdddd....",
          ".......dddd.......",
          "..................",
          "..................",
          ".................."]


def main():
    os.makedirs(ENTITY_DIR, exist_ok=True)
    awake, alert, asleep = draw_body(""), draw_body("alert"), draw_body("sleep")
    sheets = {ID: awake, ID + "_alert": alert, ID + "_sleep": asleep,
              ID + "_emissive": emissive(awake), ID + "_alert_emissive": emissive(alert)}
    for name, img in sheets.items():
        img.save(os.path.join(ENTITY_DIR, name + ".png"))
    icon = Image.new("RGBA", (16, 16), CLEAR)
    rows(icon, 1, 1, ICON)
    icon.save(ICON_PATH)
    effect = Image.new("RGBA", (18, 18), CLEAR)
    rows(effect, 0, 1, EFFECT[:17])
    effect.save(EFFECT_PATH)
    if len(sys.argv) > 1:
        k = 8
        out = Image.new("RGBA", (64 * k * 2, 32 * k), c("7a9a60"))
        for i, img in enumerate((awake, alert)):
            out.alpha_composite(img.resize((64 * k, 64 * k), Image.NEAREST).crop((0, 0, 64 * k, 20 * k)), (i * 64 * k, 0))
        out.alpha_composite(icon.resize((12 * 16, 12 * 16), Image.NEAREST), (0, 20 * k - 64))
        out.alpha_composite(effect.resize((10 * 18, 10 * 18), Image.NEAREST), (240, 20 * k - 64))
        out.save(os.path.join(sys.argv[1], ID + "_preview.png"))


if __name__ == "__main__":
    main()
