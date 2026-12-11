"""Generates the mod's textures: shoe item icons (16x16 pixel art), the shoe model texture and the bubble texture.
Run from the pointless-mod folder:  python3 tools/gen_textures.py"""
import os
import random
from PIL import Image

OUT = "src/main/resources/assets/perftweaks/textures"

LOW = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    ".........OOOOO..",
    "........OUUUUUO.",
    ".......OLUUUUUHO",
    ".....OOLLUUUUUHO",
    "...OOUULUUUUUUHO",
    "..OUUUUUUAAAUUUO",
    ".OUUUUUUUUUUUUUO",
    ".OMMMMMMMMMMMMMO",
    "..OSSSSSSSSSSSO.",
    "................",
]
HIGH = [
    "................",
    "................",
    "........OOOOOO..",
    "........OUUUUUO.",
    "........OUUUUHO.",
    ".......OLUUUUHO.",
    ".......OLUUUUUO.",
    ".......OLUUUUUO.",
    "......OLLUUAAUO.",
    ".....OOLUUAAUUO.",
    "...OOUULUUUUUUO.",
    "..OUUUUUUUUUUUO.",
    ".OTTTUUUUUUUUUO.",
    ".OMMMMMMMMMMMMMO",
    "..OSSSSSSSSSSSO.",
    "................",
]
DRESS = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    ".........OOOOO..",
    "......OOOLUUUUO.",
    "...OOOUULLUUUUO.",
    ".OOUGGUUUUUUUUO.",
    "OUUUUUUUUUUUUUO.",
    "OUUUUUUUUUUUUUO.",
    ".OSSSSSSS...HHO.",
    "................",
]
BOOT = [
    "................",
    "......OOOOOOOO..",
    "......OCCCCCCO..",
    "......OUUUUUUO..",
    "......OLUUUUUO..",
    "......OLUUUUUO..",
    ".....OLLUUUUUO..",
    ".....OLUUUUUUO..",
    "....OLLUUUUUUO..",
    "...OOLUUUUUUUO..",
    "..OUULUUUUUUUO..",
    ".OUUUUUUUUUUUO..",
    ".OUUUUUUUUUUUUO.",
    "OMMMMMMMMMMMMMMO",
    "OSSSSSSSSSSSSSSO",
    "................",
]
GEORDAN = [
    "................",
    "................",
    "........OOOOOO..",
    "........OBBBBBO.",
    "........ORRRRRO.",
    ".......OLWWWRRO.",
    ".......OLWWWRRO.",
    ".......OLWWWWRO.",
    "......OLLWWRRRO.",
    ".....ORLWWWRRRO.",
    "...OORRLWWWWRRO.",
    "..ORRRRWWWWWWRO.",
    ".ORRRRWWWWWWWWO.",
    ".OMMMMMMMMMMMMMO",
    "..OSSSSSSSSSSSO.",
    "................",
]
CLOWN = [
    "................",
    "................",
    "................",
    "................",
    "................",
    ".....OOOO.......",
    "...OORRRRO......",
    "..ORRRYRRRO.OOO.",
    ".ORRRRRRRRROLRO.",
    "ORRYRRRRRRRRLRRO",
    "ORRRRRRYRRRRRRRO",
    "ORRRRRRRRRRRRRRO",
    "ORRRRYRRRRRRRRRO",
    ".OWWWWWWWWWWWWWO",
    "..OOOOOOOOOOOOO.",
    "................",
]


def hexc(v, a=255):
    return ((v >> 16) & 255, (v >> 8) & 255, v & 255, a)


def dark(v, f):
    return (int(((v >> 16) & 255) * f) << 16) | (int(((v >> 8) & 255) * f) << 8) | int((v & 255) * f)


SHOES = {
    # Plain white sneakers.
    "clean_kicks": (LOW, {"U": 0xF8F8F4, "L": 0xC8C8C8, "H": 0xD63A3A, "A": 0x9DB3C8, "M": 0xE2E2DC, "S": 0xB8B8B0}, {}),
    # Black canvas high-tops, white toe cap and laces.
    "chunk_taylors": (HIGH, {"U": 0x1E1E24, "L": 0xF2F2F2, "H": 0x1E1E24, "A": 0x1E1E24, "T": 0xF2F2EC, "M": 0xF2F2EC, "S": 0xC9C9C0},
                      {(12, 5): 0xF2F2F2, (12, 6): 0xF2F2F2, (11, 6): 0xF2F2F2, (13, 13): 0xB83232, (12, 13): 0xB83232,
                       (11, 13): 0x3448A8, (10, 13): 0x3448A8}),
    # Black skate shoes with a white side squiggle.
    "vams": (LOW, {"U": 0x1C1C20, "L": 0xF2F2F2, "H": 0x1C1C20, "A": 0x1C1C20, "M": 0xF6F6F0, "S": 0x3A3A3A},
             {(4, 12): 0xF6F6F6, (5, 12): 0xF6F6F6, (6, 11): 0xF6F6F6, (7, 11): 0xF6F6F6, (8, 12): 0xF6F6F6,
              (9, 12): 0xF6F6F6, (10, 11): 0xF6F6F6, (11, 11): 0xF6F6F6, (12, 10): 0xF6F6F6}),
    # Shiny brown dress shoes.
    "boardroom": (DRESS, {"U": 0x5A3218, "L": 0x2A170B, "G": 0xB07A4E, "S": 0x2B1A0E, "H": 0x24150B}, {}),
    # All-white chunky low-tops.
    "air_farce": (LOW, {"U": 0xFAFAFA, "L": 0xFFFFFF, "H": 0xF0F0F0, "A": 0xFAFAFA, "M": 0xFFFFFF, "S": 0xDADADA, "O": 0x6A6A6A},
                  {(3, 12): 0xD8D8D8, (5, 12): 0xD8D8D8, (4, 11): 0xD8D8D8}),
    # White shell toes with FOUR black stripes.
    "abidas": (LOW, {"U": 0xF8F8F8, "L": 0xEFEFEF, "H": 0x151515, "A": 0xF8F8F8, "M": 0xF2F2EE, "S": 0xBDBDB5, "O": 0x2A2A2A},
               dict([((2, 12), 0xDCDCDC), ((3, 12), 0xDCDCDC), ((2, 11), 0xBEBEBE), ((3, 11), 0xDCDCDC)]
                    + [((x0 + (1 if y == 10 else 0), y), 0x151515) for x0 in (6, 8, 10, 12) for y in (10, 11, 12)])),
    # Grey suede dad shoes with a chunky sole.
    "new_valance": (LOW, {"U": 0xA4A8AD, "L": 0x8A8E93, "H": 0x7C8085, "A": 0x7C8085, "M": 0xF2F2EC, "S": 0x9A9EA3},
                    {(5, 12): 0x7C8085, (6, 12): 0x7C8085, (7, 12): 0x7C8085, (6, 11): 0x7C8085}),
    # Wheat work boots with a padded collar and tan laces.
    "timberlards": (BOOT, {"U": 0xD9A441, "C": 0x5A3A22, "L": 0xEFD08A, "M": 0x5A3E28, "S": 0x2E2018}, {}),
    # Silver runners with ripples and a red heel.
    "hair_max": (LOW, {"U": 0xC9CED4, "L": 0xE4E8EC, "H": 0xD22B2B, "A": 0x9AA1A9, "M": 0xF2F2F2, "S": 0x2A2A2A},
                 {(4, 12): 0x9AA1A9, (5, 11): 0x9AA1A9, (8, 12): 0x9AA1A9, (9, 11): 0x9AA1A9, (12, 12): 0x9AA1A9,
                  (6, 13): 0x9FD4FF, (7, 13): 0x9FD4FF, (12, 13): 0x9FD4FF}),
    # Zebra knit with a red side stripe.
    "yeetys": (LOW, {"U": 0xEDEDED, "L": 0xF5F5F5, "H": 0xEDEDED, "A": 0xD03A3A, "M": 0xF5F5F0, "S": 0xDCDCD4},
               {(x, y): 0x1A1A1A for y, row in enumerate(LOW) for x, ch in enumerate(row) if ch == "U" and (x + y) % 3 == 0}),
    # Giant clown shoes.
    "honkers": (CLOWN, {"R": 0xE52B2B, "Y": 0xFFD400, "L": 0xFFD400, "W": 0xF5F5F5, "O": 0x5A0A0A}, {}),
    # Red, white and black high-tops.
    "geordans": (GEORDAN, {"W": 0xF7F7F7, "R": 0xC8102E, "B": 0x151515, "L": 0xF7F7F7, "M": 0xF7F7F7, "S": 0xC8102E, "O": 0x2A0A0A}, {}),
}


def icon(name, grid, colors, overrides):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    main = colors.get("U", colors.get("W", colors.get("R", 0x888888)))
    outline = colors.get("O", dark(main, 0.35))
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            if ch == "O":
                img.putpixel((x, y), hexc(outline))
            elif ch in colors:
                img.putpixel((x, y), hexc(colors[ch]))
            else:
                img.putpixel((x, y), hexc(main))
    for (x, y), c in overrides.items():
        img.putpixel((x, y), hexc(c))
    # Soft highlight along the top edge of the upper, shadow along the bottom.
    px = img.load()
    for x in range(16):
        for y in range(1, 15):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            above = px[x, y - 1][3]
            if above == 0 or px[x, y - 1][:3] == hexc(outline)[:3]:
                if (r, g, b) != hexc(outline)[:3]:
                    px[x, y] = (min(255, r + 28), min(255, g + 28), min(255, b + 28), a)
    img.save(f"{OUT}/item/{name}.png")


def noise(path, lo, hi, seed, alpha=255):
    rnd = random.Random(seed)
    img = Image.new("RGBA", (64, 64))
    for y in range(64):
        for x in range(64):
            v = rnd.randint(lo, hi)
            img.putpixel((x, y), (v, v, v, alpha))
    img.save(path)


if __name__ == "__main__":
    os.makedirs(f"{OUT}/item", exist_ok=True)
    os.makedirs(f"{OUT}/entity", exist_ok=True)
    for name, (grid, colors, overrides) in SHOES.items():
        for row in grid:
            assert len(row) == 16, (name, row)
        icon(name, grid, colors, overrides)
    noise(f"{OUT}/entity/shoe.png", 222, 255, 1)
    noise(f"{OUT}/entity/bubble.png", 215, 255, 2)
    print("done")
