"""Render the shipped hover glyphs with ModernGL, Pillow and an EGL context.

Run with a platform pack ZIP and the matching vanilla client JAR as arguments.
"""

import re
import struct
import sys
from io import BytesIO
from zipfile import ZipFile

import moderngl
from PIL import Image


def render(pack_path, client_path):
    with ZipFile(pack_path) as pack, ZipFile(client_path) as client:
        shader = pack.read("assets/minecraft/shaders/core/text.vsh").decode()
        shader = re.sub(
            r"#include <minecraft:([\w.]+)>",
            lambda m: client.read("assets/minecraft/shaders/include/" + m[1]).decode(),
            shader,
        )
        controls = Image.open(BytesIO(pack.read("assets/grounds/textures/font/menu/control_hover.png")))
        for part in ("frame", "background"):
            path = f"assets/grounds/textures/gui/sprites/tooltip/control_{part}.png"
            assert Image.open(BytesIO(pack.read(path))).convert("RGBA").getchannel("A").getbbox() is None
        atlas = Image.open(BytesIO(pack.read("assets/grounds/textures/font/menu/outline.png")))
        strips = Image.open(BytesIO(pack.read("assets/grounds/textures/font/menu/outline_rows.png")))
    ctx = moderngl.create_standalone_context(backend="egl")
    program = ctx.program(
        vertex_shader=shader,
        fragment_shader="""#version 330
#extension GL_ARB_separate_shader_objects : require
uniform sampler2D Sampler0;
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
out vec4 color;
void main() { color = texture(Sampler0, texCoord0) * vertexColor; }
""",
    )
    textures = [ctx.texture(img.size, 4, img.convert("RGBA").tobytes()) for img in (atlas, strips)]
    for texture in textures:
        texture.filter = (moderngl.NEAREST, moderngl.NEAREST)
    identity = [float(i % 5 == 0) for i in range(16)]
    for slot, block in enumerate(("DynamicTransforms", "Projection")):
        program[block].binding = slot
    ctx.buffer(struct.pack("16f", *identity) + bytes(96)).bind_to_uniform_block(0)
    if "Globals" in program:
        program["Globals"].binding = 2
        ctx.buffer(bytes(64)).bind_to_uniform_block(2)

    verify_controls(ctx, program, identity, controls)

    # Include the 1146x670 window at GUI scale 2 and a clipped, narrow viewport.
    cases = [(1032, 452, None), (761, 497, None), (512, 390, None), (410, 452, None)]
    cases += [(573, 335, offset) for offset in (0, 10, 37, 40, 79, 90, 100, 108)]
    cases += [(410, 320, 30), (1032, 452, 0), (412, 443, 0)]
    for width, height, scroll in cases:
        textures[int(scroll is not None)].use(0)
        projection = identity.copy()
        projection[0], projection[5] = 2 / width, -2 / height
        projection[12:14] = [-1, 1]
        ctx.buffer(struct.pack("16f", *projection)).bind_to_uniform_block(1)
        frame = ctx.simple_framebuffer((width, height), components=3)
        frame.use()
        for kind in range(22):
            x = max(26, width // 2 - 192) + (195 if kind in (1, 4, 6) else 6)
            offset = 72 if kind >= 5 else 81 if kind < 3 else 234
            body = 369
            scrolling = height < body + 74
            y = (37 - (scroll or 0) if scrolling else min(67, height - body - 37)) + offset
            w, h = (372 if kind in (2, 7) else 183), (81 if kind >= 5 else 117 if kind < 3 else 54)
            payload = (180 << 15) | ((offset // 9) << 9) | ((body // 9) << 3) | kind
            icon = kind >= 8
            header = kind >= 11
            if header:
                if scroll is None:
                    continue
                narrow = 13 <= kind < 15
                local_x = 96 if kind >= 15 else (12, 353, 12, 222)[kind - 11]
                x = max(26, width // 2 - (126 if narrow else 192)) + local_x
                y += 9 - offset
                w = h = 18
                payload = (54 << 15) | ((61 if narrow else 62) << 9) | local_x
                if kind >= 15:
                    w, h = [(28, 28), (28, 14), (96, 18), (126, 18), (144, 18), (190, 18), (99, 18)][kind - 15]
                    y += 108
                    payload = ((0 if kind >= 20 else 54) << 15) | ((54 + kind - 15) << 9) | local_x
            elif icon:
                x = max(26, width // 2 - 192) + (314, 346, 282)[kind - 8]
                y += body - 37 - offset
                w = h = 28
                payload = (54 << 15) | (63 << 9) | ((body // 9) << 3) | (kind - 8)
            rgb = [(payload >> shift & 255) / 255 for shift in (16, 8, 0)]
            positions = [(x + 90, 0), (x - 30, 30), (x + 10, 8), (x + 30, h - 1)]
            if icon:
                positions = [(x + 14, 14), (x - 42, 16), (x + 18, 27)]
            if header:
                positions = [(x + 12, 0), (x - 41, 5), (x + 21, h - 1)]
            for tx, dy in positions:
                if not 33 <= y + dy < height - 33:
                    continue
                ty = y + dy - 12
                line_offset = (dy + (8 if icon else 0)) % 9
                strip = dy - line_offset % 2 if scroll is not None else 0
                if header:
                    strip = dy
                atlas_height = strips.height if scroll is not None else atlas.height
                vertices = bytearray()
                for glyph in range(8):
                    for i in (0, 1, 2, 2, 3, 0):
                        u, v = (0, 0, 1, 1)[i], (0, 1, 1, 0)[i]
                        vertices += struct.pack(
                            "9f", tx + 2 * glyph + u, ty + 6 + v, 0, *rgb, 1,
                            (4 * glyph + 0.01 + 3.98 * u) / 32, (strip * 4 + 0.01 + 3.98 * v) / atlas_height,
                        )
                frame.clear()
                vao = ctx.vertex_array(program, [(ctx.buffer(vertices), "3f 4f 2f", "Position", "Color", "UV0")])
                vao.render()
                pixels = frame.read(components=3, alignment=1)
                actual = pixels[::3]
                assert actual == pixels[1::3] == pixels[2::3]
                # Free thumb dragging can land between the two pixel candidates.
                shift = 0
                if not header and scrolling and scroll is not None and scroll % 2 and line_offset != 8:
                    shift = 1 if dy > strip else -1
                top = y + shift
                expected = bytearray(width * height)
                if scroll is not None or (width >= 412 and not scrolling):
                    for row in range(max(top, 33), min(top + h, height - 33)):
                        for col in range(x, min(width, x + w)):
                            if kind < 20 and tx - 4 <= col < tx + (58 if icon else 184) and ty - 4 <= row < ty + (12 if icon and kind != 16 else 22):
                                continue
                            if row in (top, top + h - 1) or col in (x, x + w - 1):
                                expected[(height - 1 - row) * width + col] = 255
                case = (width, height, scroll, kind, tx, ty)
                assert actual == expected, case


def verify_controls(ctx, program, identity, sheet):
    texture = ctx.texture(sheet.size, 4, sheet.convert("RGBA").tobytes())
    texture.filter = (moderngl.NEAREST, moderngl.NEAREST)
    texture.use(0)
    for width, height, scroll in [(1032, 452, None), (573, 335, 10), (410, 320, 70)]:
        projection = identity.copy()
        projection[0], projection[5] = 2 / width, -2 / height
        projection[12:14] = [-1, 1]
        ctx.buffer(struct.pack("16f", *projection)).bind_to_uniform_block(1)
        frame = ctx.simple_framebuffer((width, height), components=4)
        frame.use()
        for face, (w, h) in enumerate([(28, 28), (36, 18), (78, 18), (80, 15), (96, 18), (144, 18), (100, 36), (183, 18), (183, 36), (183, 45), (372, 39)]):
            x, y = (6 if w == 372 else 148), 72
            left = max(26, width // 2 - 192) + x
            top = (46 if scroll is None else 37 - scroll) + y
            payload = (x << 15) | (y << 6) | 41
            rgb = [(payload >> shift & 255) / 255 for shift in (16, 8, 0)]
            for row, single, cursor in [(0, 0, 1), (8, 1, 8)]:
                group = face * 128 + (row + 8) * 2 + single
                vertices = bytearray()
                for edge in range(5):
                    line, col = divmod(group * 5 + edge, 32)
                    for i in (0, 1, 2, 2, 3, 0):
                        u, v = (0, 0, 1, 1)[i], (0, 1, 1, 0)[i]
                        vertices += struct.pack(
                            "9f", left + 10 + 2 * edge + u, top + cursor - 6 + v, 0, *rgb, 1,
                            (col * 4 + 0.01 + 3.98 * u) / sheet.width,
                            (line * 4 + 0.01 + 3.98 * v) / sheet.height,
                        )
                frame.clear()
                vao = ctx.vertex_array(program, [(ctx.buffer(vertices), "3f 4f 2f", "Position", "Color", "UV0")])
                vao.render()
                pixels = Image.frombytes("RGBA", (width, height), frame.read(components=4))
                assert pixels.getbbox() == (left, height - top - h, left + w, height - top)
                colors = dict((rgba, n) for n, rgba in pixels.getcolors())
                assert colors[(255, 255, 255, 255)] == 2 * (w + h) - 4
                assert colors[(166, 166, 166, 28)] == (w - 2) * (h - 2)


if __name__ == "__main__":
    render(*sys.argv[1:])
