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
CLOG = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "......OOOOOOO...",
    "....OOUUUUUUUOO.",
    "...OUUhUUhUUUUUO",
    "..OUUUUhUUUUUUUO",
    ".OUUUUUUUUUUUUUO",
    ".OUUUUUUUUUUUUUO",
    ".OUUUUUUUUUUUUUO",
    "..OOOOOOOOOOOOO.",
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
COWBOY = [
    "................",
    ".........OOOOO..",
    ".........OUUUUO.",
    ".........ODUDUO.",
    ".........OUDUUO.",
    ".........OUUUUO.",
    ".........ODUDUO.",
    ".........OUUUUO.",
    ".........OUUUUO.",
    ".......OOUUUUUO.",
    "....OOOUUUUUUUO.",
    ".OOOUUUUUUUUUUOX",
    "OUUUUUUUUUUUUUXX",
    ".OOOSSSSSS..HHO.",
    "...........OHHO.",
    "................",
]
SANDAL = [
    "................",
    ".........OOOOO..",
    ".........ORRRRO.",
    ".........OBBBBO.",
    ".........OWWWWO.",
    ".........OWWWWO.",
    ".........OWWWWO.",
    ".........OWWWWO.",
    ".........OWWWWO.",
    ".......OOWWWWWO.",
    "....OOOWWWTWWWO.",
    "..OOWWWTWWWTWWO.",
    ".OWWWWTWWWWTWWO.",
    ".OSSSSSSSSSSSSO.",
    "................",
    "................",
]


def hexc(v, a=255):
    return ((v >> 16) & 255, (v >> 8) & 255, v & 255, a)


def dark(v, f):
    return (int(((v >> 16) & 255) * f) << 16) | (int(((v >> 8) & 255) * f) << 8) | int((v & 255) * f)


SHOES = {
    "clean_kicks": (LOW, {"U": 0xF8F8F4, "L": 0xC8C8C8, "H": 0xD63A3A, "A": 0x9DB3C8, "M": 0xE2E2DC, "S": 0xB8B8B0}, {}),
    "zoomies": (LOW, {"U": 0xC6FF3A, "L": 0x1E1E1E, "H": 0x202020, "A": 0xFFFFFF, "M": 0xFF7A1A, "S": 0x202020}, {}),
    "boardroom": (DRESS, {"U": 0x5A3218, "L": 0x2A170B, "G": 0xB07A4E, "S": 0x2B1A0E, "H": 0x24150B}, {}),
    "work_boots": (HIGH, {"U": 0xC08A3E, "L": 0x9A3A1E, "H": 0x6B4A2A, "A": 0xA0702F, "T": 0xA0702F, "M": 0x5A402A, "S": 0x3A2A1E}, {}),
    "socks_and_sandals": (SANDAL, {"W": 0xF4F4F4, "R": 0xD83B3B, "B": 0x3B64D8, "T": 0x4A2F18, "S": 0x7A5230, "O": 0x3A3A3A}, {}),
    "loafers": (DRESS, {"U": 0x6E1F2A, "L": 0xD9A93A, "G": 0xA0404E, "S": 0x1C1414, "H": 0x1C1414}, {}),
    "foam_clogs": (CLOG, {"U": 0xFF7F2A, "h": 0xB4541A}, {(13, 9): 0xE66A18, (13, 10): 0xE66A18, (14, 10): 0xE66A18, (11, 9): 0x55D66B}),
    "fuzzy_slippers": (CLOG, {"U": 0xF7A8C8, "h": 0xF7A8C8},
                       {(3, 10): 0xFFFFFF, (4, 10): 0x111111, (6, 10): 0xFFFFFF, (7, 10): 0x111111, (2, 11): 0xE86A9A,
                        (9, 8): 0xFFFFFF, (10, 8): 0xFFFFFF, (11, 8): 0xFFFFFF, (12, 8): 0xFFFFFF, (8, 8): 0xFFFFFF}),
    "flame_skaters": (LOW, {"U": 0x1E1E22, "L": 0xFFFFFF, "H": 0xC8282A, "A": 0xFF7A00, "M": 0xF2F2F2, "S": 0xC8C8C8, "O": 0x000000},
                      {(4, 12): 0xFF7A00, (5, 12): 0xFFD23A, (6, 11): 0xFF7A00, (7, 12): 0xFF3D00, (8, 11): 0xFFD23A, (12, 11): 0xFFD23A}),
    "yeehaws": (COWBOY, {"U": 0xB5793A, "D": 0x6B3E1A, "S": 0x4A2C14, "H": 0x4A2C14, "X": 0xC9CED6}, {}),
    "clown_shoes": (CLOWN, {"R": 0xE52B2B, "Y": 0xFFD400, "L": 0xFFD400, "W": 0xF5F5F5, "O": 0x5A0A0A}, {}),
    "sky_dunkers": (HIGH, {"U": 0x2453D6, "L": 0xFFFFFF, "H": 0xFFB627, "A": 0xFFB627, "T": 0xF5F5F5, "M": 0xF5F5F5, "S": 0xFFB627}, {}),
}


def icon(name, grid, colors, overrides):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    main = colors.get("U", colors.get("R", colors.get("W", 0x888888)))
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
