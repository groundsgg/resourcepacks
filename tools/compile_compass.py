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
    register(f"badge_{i}", 0xE081+i, badge)
for i, width in enumerate((183, 186)):
    register(f"goal_{width}", 0xE083+i, Image.new("RGB", (width, 18), "#372f34"))

# Reference the client assets directly. Keep the 16px item grid, including transparent padding.
# The card face is 31px high, although its hit region occupies four 9px lines.
# Center the visible texels on y=15.5 relative to the second line (y=9).
def vanilla(code, texture, dy=-1, height=16):
    providers.append(dict(type="bitmap", file=f"minecraft:{texture}.png",
                          ascent=7-dy, height=height, chars=[chr(code)]))


vanilla(0xE090, "item/nether_star", -1)
vanilla(0xE091, "item/golden_helmet", 0)
vanilla(0xE092, "gui/sprites/icon/search", dy=3, height=12)
vanilla(0xE0A0, "block/red_wool")
for i, item in enumerate(("diamond_sword", "golden_apple", "splash_potion", "diamond_axe",
                          "totem_of_undying", "bow", "mace", "netherite_sword", "iron_sword",
                          "potion_overlay")):
    # These shapes have half a pixel more transparent space above than below.
    lower = item in ("splash_potion", "potion_overlay", "totem_of_undying", "bow")
    vanilla(0xE0A1+i, "item/" + item, -2 if lower else -1)

vanilla(0xE0B0, "item/feather", -2)
vanilla(0xE0B1, "item/brick")
vanilla(0xE0B2, "item/compass_16")
vanilla(0xE0B3, "item/barrier")

# Compact selection art. Keep the live Vanilla items on the unobstructed panorama.
def choice_image(mode, width, focus):
    source = Image.open(city / f"modes/{mode}.webp").convert("RGB")
    thumb = ImageOps.fit(source, (width + 48, 76), Image.Resampling.LANCZOS)
    x, y = focus
    panel = thumb.crop((x, y, x + width, y + 36))
    draw = ImageDraw.Draw(panel, "RGBA")
    for x in range(width):
        opacity = int(211 - 104 * (x / width)**3)
        draw.line((x, 0, x, 35), (14, 11, 23, opacity))
    draw.rectangle((0, 0, width-1, 35), outline="#211b20")
    draw.rectangle((1, 1, width-2, 1), fill=(255,255,255,48))
    return panel


for i, focus in enumerate(((0, 0), (46, 9), (8, 24), (44, 32), (25, 4), (0, 18),
                           (13, 40), (38, 19), (24, 35))):
    register(f"kit_{i}", 0xE200+i, choice_image("duel", 120, focus))
register("kit_long", 0xE209, choice_image("duel", 183, (16, 8)))
for i, mode in enumerate(("duel", "bedwars", "getdown", "keystone", "survivalgames")):
    panel = choice_image(mode, 372, (24, 18))
    for side in range(2):
        register(f"choice_{mode}_{side}", 0xE210+2*i+side,
                 panel.crop((side*186, 0, side*186+186, 36)))


for row in range(40):
    register("fill", 0xE100+row, Image.new("RGB", (189, 9), "#c6c6c6"), row*9)

# Vanilla lays its edit box below the text body. Reuse the frame tiles with
# offsets from the last text line, leaving the field itself to the client.
for i, dy in enumerate((9, 18, 27, 36)):
    for side, name in enumerate(("left", "right")):
        providers.append(dict(type="bitmap", file=f"grounds:font/menu/v4_compact_frame_{name}.png",
                              ascent=7-dy, height=9, chars=[chr(0xE130+2*i+side)]))
for i, name in enumerate(("inventory_bottom_left", "compact_frame_bottom", "inventory_bottom_right")):
    providers.append(dict(type="bitmap", file=f"grounds:font/menu/v4_{name}.png",
                          ascent=7-40, height=9, chars=[chr(0xE138+i)]))

# Extend the sides below the input and close the frame below both native buttons.
for i, dy in enumerate((45, 54, 63, 72)):
    for side, name in enumerate(("left", "right")):
        providers.append(dict(type="bitmap", file=f"grounds:font/menu/v4_compact_frame_{name}.png",
                              ascent=7-dy, height=9, chars=[chr(0xE140+2*i+side)]))
for i, name in enumerate(("inventory_bottom_left", "compact_frame_bottom", "inventory_bottom_right")):
    providers.append(dict(type="bitmap", file=f"grounds:font/menu/v4_{name}.png",
                          ascent=7-76, height=9, chars=[chr(0xE148+i)]))

# Header text starts at y=13 and the search body at y=67 in Java 26.3.
# The separate header can finish the frame beyond the scroll container.
for code, name, height, dy in (
    (0xE150, "compact_frame_left", 9, 164),
    (0xE151, "compact_frame_right", 9, 164),
    (0xE152, "inventory_bottom_left", 9, 173),
    (0xE153, "compact_frame_bottom", 9, 173),
    (0xE154, "inventory_bottom_right", 9, 173),
    (0xE155, "frame_fill_tall", 27, -6),
    (0xE156, "material_language", 18, -5),
):
    providers.append(dict(type="bitmap", file=f"grounds:font/menu/v4_{name}.png",
                          ascent=7-dy, height=height, chars=[chr(code)]))
providers.append(dict(type="bitmap", file="grounds:font/menu/compass_fill.png",
                      ascent=7-164, height=9, chars=[chr(0xE157)]))

# Keep the featured name in Vanilla's native shapes at double pixel size.
ascii_font = json.loads(font.with_name("concept_header_0.json").read_text())
title = next(provider for provider in ascii_font["providers"] if provider.get("file") == "minecraft:font/ascii.png")
title["height"] = 16
font.with_name("compass_title.json").write_text(json.dumps({"providers":[title]}, indent=2) + "\n")
font.write_text(json.dumps(dict(providers=providers), indent=2) + "\n")
for path in [font] + files:
    data = path.read_bytes()
    print(path.name, len(data), hashlib.sha256(data).hexdigest())
