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
        for kind in range(5):
            x = width // 2 - 192 + (195 if kind in (1, 4) else 6)
            offset = 81 if kind < 3 else 234
            body = 369
            scrolling = height < body + 74
            y = (37 - (scroll or 0) if scrolling else min(67, height - body - 37)) + offset
            w, h = (372 if kind == 2 else 183), (117 if kind < 3 else 54)
            payload = (180 << 15) | ((offset // 9) << 9) | ((body // 9) << 3) | kind
            rgb = [(payload >> shift & 255) / 255 for shift in (16, 8, 0)]
            for tx, dy in [(x + 90, 0), (x - 30, 30), (x + 10, 8), (x + 30, h - 1)]:
                if not 33 <= y + dy < height - 33:
                    continue
                ty = y + dy - 12
                strip = dy - (dy % 9) % 2 if scroll is not None else 0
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
                # Legacy yellow is (253,251,64..71) multiplied by (1,.87,.87).
                actual = pixels[::3]
                assert set(pixels[2::3]) <= {0, *range(56, 63)}
                # Free thumb dragging can land between the two pixel candidates.
                shift = 0
                if scrolling and scroll is not None and scroll % 2 and strip % 9 != 8:
                    shift = 1 if dy > strip else -1
                top = y + shift
                expected = bytearray(width * height)
                if scroll is not None or (width >= 412 and not scrolling):
                    for row in range(max(top, 33), min(top + h, height - 33)):
                        for col in range(x, x + w):
                            if tx - 4 <= col < tx + 184 and ty - 4 <= row < ty + 22:
                                continue
                            if row in (top, top + h - 1) or col in (x, x + w - 1):
                                expected[(height - 1 - row) * width + col] = 255
                case = (width, height, scroll, kind, tx, ty)
                for channel, intensity in ((actual, 253), (pixels[1::3], 218)):
                    assert channel == expected.translate(bytes.maketrans(b"\xff", bytes([intensity]))), case


if __name__ == "__main__":
    render(*sys.argv[1:])
