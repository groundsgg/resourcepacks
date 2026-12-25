package gg.grounds.resourcepacks.product

import gg.grounds.resourcepack.api.PackEntry
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/** Hover-only geometry for DialogCanvas.controlHit. No global widget or tooltip replacements. */
internal object ControlHover {
    private fun png(path: String, image: BufferedImage): PackEntry {
        val bytes = ByteArrayOutputStream()
        check(ImageIO.write(image, "png", bytes))
        return PackEntry.bytes("assets/grounds/textures/$path.png", bytes.toByteArray())
    }

    fun entries(): List<PackEntry> = buildList {
        val blank = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
        for (part in listOf("background", "frame")) add(
            png("gui/sprites/tooltip/control_$part", blank)
        )

        // One invisible glyph per target width. The last nonzero column determines advance.
        val widths = listOf(36, 78, 80, 94, 96, 108, 144, 28, 100, 183, 186)
        for (height in 1..2) {
            val hit =
                BufferedImage(widths.max() - 1, widths.size * height, BufferedImage.TYPE_INT_ARGB)
            widths.forEachIndexed { index, width ->
                repeat(height) { y -> hit.setRGB(width - 2, index * height + y, 0x01ffffff) }
            }
            add(png("font/menu/control_hit_$height", hit))
        }
        val providers =
            ((0..8 step 2).toList() + 9).joinToString(",") { dy ->
                // Index 9 covers just the last pixel of a 28px square on its fourth line.
                val h = if (dy >= 8) 1 else 2
                val rows =
                    widths.indices.joinToString(",") {
                        "\"" + (0xe000 + it * 16 + dy).toChar() + "\""
                    }
                """{"type":"bitmap","file":"grounds:font/menu/control_hit_$h.png","height":$h,"ascent":${-2-dy%9},"chars":[$rows]}"""
            }
        add(
            PackEntry.text(
                "assets/grounds/font/menu/control_hit.json",
                """{"providers":[$providers]}""",
            )
        )

        // 11 faces, 64 cursor offsets, paired or single pixel, 4 edges plus the tint.
        val rowsPerSheet = 11 * 128 * 5 / 32
        val sheet = BufferedImage(128, rowsPerSheet * 4, BufferedImage.TYPE_INT_ARGB)
        val rows =
            (0 until rowsPerSheet).joinToString(",") { line ->
                val chars =
                    CharArray(32) { column ->
                        val glyph = line * 32 + column
                        val group = glyph / 5
                        val code =
                            0xfffc0078.toInt() +
                                ((group % 128) shl 8) +
                                (group / 128) * 5 +
                                glyph % 5
                        for (x in 0..3) for (y in 0..3) sheet.setRGB(
                            column * 4 + x,
                            line * 4 + y,
                            if (y == 0 || y == 3) code else -1,
                        )
                        (0xe000 + glyph).toChar()
                    }
                "\"" + String(chars) + "\""
            }
        add(png("font/menu/control_hover", sheet))
        add(
            PackEntry.text(
                "assets/grounds/font/menu/control_hover.json",
                """{"providers":[{"type":"bitmap","file":"grounds:font/menu/control_hover.png","height":1,"ascent":1,"chars":[$rows]}]}""",
            )
        )
    }

    val shader =
        """
        if (mark.r == 252 && mark.g < 128 && mark.b >= 120 && mark.b < 175 &&
            grounds_data(texel, direction, 1) == mark) {
            int face = (mark.b - 120) / 5;
            int edge = mark.b % 5;
            int payload = (grounds_byte(Color.r) << 16) | (grounds_byte(Color.g) << 8) | grounds_byte(Color.b);
            vec2 screen = ceil(abs(2.0 / vec2(ProjMat[0][0],ProjMat[1][1])) - 0.001);
            float body = float(payload & 63) * 9.0;
            float y = float((payload >> 6) & 511);
            // Vanilla keeps the 384px dialog at least 26px from the left in narrow windows.
            float left = max(26.0, floor(screen.x * 0.5) - 192.0) + float(payload >> 15);
            float top = min(67.0, screen.y - body - 37.0) + y;
            bool scrolling = screen.y < body + 74.0;
            if (scrolling) {
                float cursor = Position.y - corner.y + 6.0;
                float delta = 37.0 + y + float(mark.g / 2 - 8) - cursor;
                if ((mark.g & 1) == 0) delta = 2.0 * ceil(delta * 0.5);
                top = 37.0 + y - clamp(delta, 0.0, body + 74.0 - screen.y);
            }
            float w = face == 0 ? 28.0 : face == 1 ? 36.0 : face == 2 ? 78.0 :
                      face == 3 ? 80.0 : face == 4 ? 96.0 : face == 5 ? 144.0 :
                      face == 6 ? 100.0 : face == 10 ? 372.0 : 183.0;
            float h = face == 0 ? 28.0 : face == 3 ? 15.0 :
                      face == 9 ? 45.0 : face == 10 ? 39.0 : (face == 6 || face == 8) ? 36.0 : 18.0;
            vec2 local = vec2(1.0) + corner * vec2(w - 2.0, h - 2.0);
            if (edge < 2) local = vec2(corner.x * w, float(edge) * (h - 1.0) + corner.y);
            else if (edge < 4) local.x = float(edge - 2) * (w - 1.0) + corner.x;
            vec2 pixel = vec2(left, top) + local;
            if (scrolling) pixel.y = clamp(pixel.y, 33.0, screen.y - 33.0);
            gl_Position = ProjMat * ModelViewMat * vec4(pixel, Position.z, 1.0);
            texCoord0 = (floor(texel) + 0.5 - direction * 1.5) / texSize;
            // Keep alpha above vanilla text.fsh's discard threshold. Lift mid-grey by six levels.
            vertexColor = edge == 4 ? vec4(0.65,0.65,0.65,0.11) : vec4(1.0);
            return;
        }
        """
            .trimIndent() + "\n"
}
