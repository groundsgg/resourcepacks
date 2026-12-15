"""Compile the Grounds Hub city artwork into Minecraft bitmap glyphs (Pillow)."""
import hashlib
import json
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageOps

root = Path(__file__).resolve().parents[1]
city = Path(sys.argv[1]) / "public/art/city"
art = root / "art/platform/menu"
product = root / "resourcepacks-product/src/main"
font = product / "resources/gg/grounds/resourcepacks/product/menu-pack/assets/grounds/font/menu/compass.json"
providers = []
files = []


def register(name, code, image, dy=0):
    path = art / f"compass_{name}.png"
    if path not in files:
        image.save(path, optimize=True)
        files.append(path)
    providers.append(dict(type="bitmap", file=f"grounds:font/menu/{path.name}",
                          ascent=7-dy, height=image.height, chars=[chr(code)]))


def panorama(mode, size, detail=False):
    width, height = size
    if mode == "fallback":
        image = Image.new("RGB", size, "#415872")
        draw = ImageDraw.Draw(image)
        for x in range(0, width, 16):
            draw.rectangle((x, height//2 + x*19 % 23, x+15, height), "#2c3850")
        return image
    source = "survivalgames-detail" if detail and mode == "survivalgames" else mode
    focus = {"bedwars": .63, "duel": .59, "keystone": .49, "getdown": .53}
    return ImageOps.fit(Image.open(city / f"modes/{source}.webp").convert("RGB"), size,
                        Image.Resampling.LANCZOS, centering=(.5, focus.get(mode, .5)))


# The glyph index and strip widths are consumed by library-gui's GameDialog.
for index, mode in enumerate(("fallback", "bedwars", "duel", "getdown", "keystone",
                              "survivalgames", "battlegrounds")):
    for variant, offset, width, height in (("small", 0, 183, 54), ("featured", 1, 183, 117),
                                           ("wide", 2, 372, 117), ("detail", 4, 372, 72)):
        image = panorama(mode, (width, height), variant == "detail")
        draw = ImageDraw.Draw(image, "RGBA")
        for y in range(height):
            # Keep the skyline clear, then provide contrast across both lines of copy.
            caption_end = height - (18 if variant in ("featured", "wide") else 0)
            alpha = int(235 * min(1, max(0, (y - caption_end + 56) / 52)) ** .65)
            draw.line((0, y, width, y), (13, 9, 20, alpha))
        draw.rectangle((0, 0, width-1, height-1), outline="#211b20")
        size = 29 if variant == "small" else 38
        top = height - size - (24 if height == 117 else 6)
        if mode != "fallback":
            logo = Image.open(city / f"mode-emblems/{mode}.webp").convert("RGBA")
            logo = logo.crop(logo.getbbox()).resize((size, size), Image.Resampling.LANCZOS)
            image.paste(logo, (6, top), logo)
        else:
            draw.regular_polygon((size//2+4, top+size//2, size//2-2), 4, 45, "#cfaa58")
            draw.regular_polygon((size//2+4, top+size//2, size//2-5), 4, 45, "#243147")
        code = 0xE000 + 16*index + offset
        if width == 372:
            for n, side in enumerate(("left", "right")):
                register(f"{mode}_{variant}_{side}", code+n,
                         image.crop((186*n, 0, 186*n+186, height)))
        else:
            register(f"{mode}_{variant}", code, image)

for i, color in enumerate(("#ffce39", "#753e98")):
    badge = Image.new("RGB", (122, 15), color)
    ImageDraw.Draw(badge).rectangle((0, 0, 121, 14), outline="#30232b")
    icon = Image.new("RGBA", (13, 13))
    pen = ImageDraw.Draw(icon)
    if i == 0:
        pen.polygon([(6,0),(8,4),(12,4),(9,8),(10,12),(6,10),(2,12),(3,8),(0,4),(4,4)],
                    "#ffed78", "#453213")
    else:
        pen.rectangle((0,2,12,6), "#ffba1b", "#452030")
        pen.rectangle((2,1,10,7), "#ffda37", "#452030")
        pen.rectangle((5,7,7,10), "#d9982a")
        pen.rectangle((3,10,9,11), "#ffda37")
        pen.line((4,2,4,5), "#fff5db")
    badge.paste(icon, (4,1), icon)
    register(f"badge_{i}", 0xE081+i, badge)
for i, width in enumerate((183, 186)):
    register(f"goal_{width}", 0xE083+i, Image.new("RGB", (width, 18), "#372f34"))

# Small pixel pictograms. Trim horizontal transparent margins for a known bitmap advance.
for index, name in enumerate(("compass", "grass", "cup", "bed", "sword", "gem",
                              "pot", "axe", "smp", "bow")):
    image = Image.new("RGBA", (18, 18))
    d = ImageDraw.Draw(image)
    edge, gold, ice = "#261d24", "#ffd043", "#50ebe6"
    if name == "compass":
        d.ellipse((1,1,16,16), "#556583", edge, 2)
        d.polygon([(5,13),(7,7),(13,4),(10,10)], "#f4f4ed")
        d.polygon([(5,13),(7,7),(10,10)], "#e24639")
    elif name in ("grass", "smp"):
        d.polygon([(1,6),(9,2),(16,6),(16,13),(9,16),(1,13)], "#955a30", edge)
        d.polygon([(1,6),(9,2),(16,6),(9,10)], "#87cc3c", edge)
        d.line([(2,7),(9,10),(15,7)], "#4e892b", 2)
    elif name == "cup":
        d.rectangle((1,4,16,9), gold, edge)
        d.rectangle((4,2,13,10), gold, edge)
        d.rectangle((7,10,10,14), "#da8427", edge)
        d.rectangle((4,13,13,16), gold, edge)
        d.line((6,4,6,7), "white", 2)
    elif name == "bed":
        d.rectangle((2,8,15,14), "#6a4125", edge)
        d.polygon([(1,8),(10,3),(16,6),(7,12)], "#eb4237", edge)
        d.polygon([(8,5),(11,3),(16,6),(13,8)], "#fff3de", edge)
    elif name in ("sword", "axe"):
        d.line((2,15,13,4), edge, 5)
        d.line((2,15,13,4), "#a9713e", 2)
        if name == "axe":
            d.polygon([(5,5),(11,1),(16,6),(13,12)], "#abb9c5", edge)
        else:
            d.polygon([(5,10),(13,2),(16,1),(15,5),(8,13)], ice, edge)
            d.line((3,8,9,14), edge, 4)
            d.line((3,8,9,14), gold, 2)
    elif name == "gem":
        d.polygon([(1,7),(5,3),(13,3),(16,7),(9,15)], ice, edge, 2)
        d.line((5,6,9,5), "white", 2)
    elif name == "pot":
        d.rectangle((6,2,11,8), "#eadedb", edge)
        d.ellipse((2,6,15,16), "#e94062", edge, 2)
        d.line((5,10,7,9), "white", 2)
    else:
        d.arc((1,1,16,16), 270, 90, "#623923", 3)
        d.line((8,1,8,16), edge)
        d.line((2,8,16,8), "#936136", 2)
    image = image.crop(image.getbbox()).resize((18,18), Image.Resampling.NEAREST)
    register(f"icon_{name}", (0xE090 if index < 3 else 0xE09D)+index, image)

for row in range(40):
    register("fill", 0xE100+row, Image.new("RGB", (189, 9), "#c6c6c6"), row*9)

# Keep the featured name in Vanilla's native shapes at double pixel size.
ascii_font = json.loads(font.with_name("concept_header_0.json").read_text())
title = next(provider for provider in ascii_font["providers"] if provider.get("file") == "minecraft:font/ascii.png")
title["height"] = 16
font.with_name("compass_title.json").write_text(json.dumps({"providers":[title]}, indent=2) + "\n")
font.write_text(json.dumps(dict(providers=providers), indent=2) + "\n")
for path in [font] + files:
    data = path.read_bytes()
    print(path.name, len(data), hashlib.sha256(data).hexdigest())
