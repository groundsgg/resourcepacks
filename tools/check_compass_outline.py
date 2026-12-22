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
    ctx = moderngl.create_standalone_context(backend="egl")
    program = ctx.program(
        vertex_shader=shader,
        fragment_shader="#version 330\nout vec4 color; void main(){color=vec4(1.0);}",
    )
    ctx.texture(atlas.size, 4, atlas.convert("RGBA").tobytes()).use(0)
    identity = [float(i % 5 == 0) for i in range(16)]
    for slot, block in enumerate(("DynamicTransforms", "Projection")):
        program[block].binding = slot
    ctx.buffer(struct.pack("16f", *identity) + bytes(96)).bind_to_uniform_block(0)
    if "Globals" in program:
        program["Globals"].binding = 2
        ctx.buffer(bytes(64)).bind_to_uniform_block(2)

    for width, height in [(1032, 452), (761, 497), (512, 390), (410, 452)]:
        projection = identity.copy()
        projection[0], projection[5] = 2 / width, -2 / height
        projection[12:14] = [-1, 1]
        ctx.buffer(struct.pack("16f", *projection)).bind_to_uniform_block(1)
        frame = ctx.simple_framebuffer((width, height), components=1)
        frame.use()
        for kind in range(5):
            x = width // 2 - 192 + (195 if kind in (1, 4) else 6)
            offset = 63 if kind < 3 else 216
            y = min(67, height - 351 - 37) + offset
            w, h = (372 if kind == 2 else 183), (117 if kind < 3 else 54)
            for tx, ty in [(x + 90, y + 60), (x - 30, y + 30), (x + 10, y), (x + 30, y + h - 8)]:
                payload = (180 << 15) | ((offset // 9) << 9) | (39 << 3) | kind
                rgb = [(payload >> shift & 255) / 255 for shift in (16, 8, 0)]
                vertices = bytearray()
                for glyph in range(8):
                    for i in (0, 1, 2, 2, 3, 0):
                        u, v = (0, 0, 1, 1)[i], (0, 1, 1, 0)[i]
                        vertices += struct.pack(
                            "9f", tx + 2 * glyph + u, ty + 6 + v, 0, *rgb, 1,
                            (4 * glyph + 0.01 + 3.98 * u) / 32, (0.01 + 3.98 * v) / 4,
                        )
                frame.clear()
                vao = ctx.vertex_array(program, [(ctx.buffer(vertices), "3f 4f 2f", "Position", "Color", "UV0")])
                vao.render()
                actual = frame.read(components=1, alignment=1)
                expected = bytearray(width * height)
                if width >= 412 and height >= 425:
                    for row in range(y, y + h):
                        for col in range(x, x + w):
                            if tx - 4 <= col < tx + 184 and ty - 4 <= row < ty + 22:
                                continue
                            if row in (y, y + h - 1) or col in (x, x + w - 1):
                                expected[(height - 1 - row) * width + col] = 255
                assert actual == expected, (width, height, kind, tx, ty, actual.count(255), expected.count(255))


if __name__ == "__main__":
    render(*sys.argv[1:])
