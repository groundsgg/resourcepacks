package gg.grounds.resourcepacks.product

import gg.grounds.resourcepack.api.PackEntry
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/**
 * Two segments per edge leave the tooltip unobstructed. Each corner texel identifies its edge to
 * the GUI shader.
 */
internal object CompassOutline {
    fun entries(): List<PackEntry> {
        val image = BufferedImage(32, 4, BufferedImage.TYPE_INT_ARGB)
        for (x in 0..31) for (y in 0..3) image.setRGB(x, y, 0xfffdfb40.toInt() + x / 4)
        val bytes = ByteArrayOutputStream()
        check(ImageIO.write(image, "png", bytes))
        // The hovered scanline travels with each edge, including both tooltip segments.
        val strips = BufferedImage(32, 117 * 4, BufferedImage.TYPE_INT_ARGB)
        val rows =
            (0 until 117).joinToString(",") { row ->
                for (x in 0..31) for (y in 0..3) {
                    // Only the outer rows carry position data. Sample legacy yellow in the middle.
                    val color =
                        if (y == 0 || y == 3) 0xfffd0050.toInt() + (row shl 8)
                        else 0xfffdfb40.toInt()
                    strips.setRGB(x, row * 4 + y, color + x / 4)
                }
                String(CharArray(8) { (0xE010 + row * 8 + it).toChar() }).let { "\"$it\"" }
            }
        val stripBytes = ByteArrayOutputStream()
        check(ImageIO.write(strips, "png", stripBytes))
        // A bitmap advances its ink width plus one. The final almost-transparent texel
        // defines the active width. A wide card uses two adjacent 186px advances.
        val hit = BufferedImage(185, 2, BufferedImage.TYPE_INT_ARGB)
        hit.setRGB(181, 0, 0x01ffffff)
        hit.setRGB(184, 1, 0x01ffffff)
        val hitBytes = ByteArrayOutputStream()
        check(ImageIO.write(hit, "png", hitBytes))
        val pairs = BufferedImage(185, 4, BufferedImage.TYPE_INT_ARGB)
        pairs.setRGB(181, 0, 0x01ffffff)
        pairs.setRGB(184, 2, 0x01ffffff)
        val pairBytes = ByteArrayOutputStream()
        check(ImageIO.write(pairs, "png", pairBytes))
        val hitProviders =
            (0..8 step 2).joinToString(",") { dy ->
                val height = if (dy == 8) 1 else 2
                val name = if (dy == 8) "outline_hit" else "outline_pair"
                """{"type":"bitmap","file":"grounds:font/menu/$name.png","height":$height,"ascent":${-2-dy},"chars":["${(0xE000+dy).toChar()}","${(0xE010+dy).toChar()}"]}"""
            }
        val dots = BufferedImage(12, 4, BufferedImage.TYPE_INT_ARGB)
        for (x in 0..11) for (y in 0..3) dots.setRGB(x, y, 0xfffdfb48.toInt() + x / 4)
        val dotBytes = ByteArrayOutputStream()
        check(ImageIO.write(dots, "png", dotBytes))
        return listOf(
            PackEntry.bytes(
                "assets/grounds/textures/font/menu/outline_pair.png",
                pairBytes.toByteArray(),
            ),
            PackEntry.bytes(
                "assets/grounds/textures/font/menu/outline_hit.png",
                hitBytes.toByteArray(),
            ),
            PackEntry.text(
                "assets/grounds/font/menu/outline_hit.json",
                """{"providers":[$hitProviders]}""",
            ),
            PackEntry.bytes(
                "assets/grounds/textures/font/menu/queue_dots.png",
                dotBytes.toByteArray(),
            ),
            // The banner keeps its original baseline. The card rows have taller line boxes.
            queueFont("detail", 1),
            queueFont("title", 0),
            PackEntry.bytes("assets/grounds/textures/font/menu/outline.png", bytes.toByteArray()),
            PackEntry.bytes(
                "assets/grounds/textures/font/menu/outline_rows.png",
                stripBytes.toByteArray(),
            ),
            PackEntry.text(
                "assets/grounds/font/menu/outline.json",
                """{"providers":[{"type":"bitmap","file":"grounds:font/menu/outline_rows.png","height":1,"ascent":1,"chars":[$rows]},{"type":"bitmap","file":"grounds:font/menu/outline.png","height":1,"ascent":1,"chars":["\ue000\ue001\ue002\ue003\ue004\ue005\ue006\ue007"]},{"type":"bitmap","file":"grounds:font/menu/queue_dots.png","height":3,"ascent":3,"chars":["\ue008\ue009\ue00a"]},{"type":"bitmap","file":"grounds:font/menu/v4_material_language.png","height":15,"ascent":7,"chars":["\ue00b"]}]}""",
            ),
        )
    }

    private fun queueFont(row: String, ascent: Int) =
        PackEntry.text(
            "assets/grounds/font/menu/queue_$row.json",
            """{"providers":[{"type":"bitmap","file":"grounds:font/menu/queue_dots.png","height":3,"ascent":$ascent,"chars":["\ue008\ue009\ue00a"]}]}""",
        )

    private const val SITE = "    if (grounds_data(texel, direction, 0) == GROUNDS_ID) {"

    fun extend(shader: String): String {
        require(SITE in shader)
        val projection = "#include <minecraft:projection.glsl>"
        require(projection in shader)
        return shader
            .replace(
                projection,
                projection +
                    "\n#ifndef AFFECTED_BY_FOG_AND_LIGHT\n#include <minecraft:globals.glsl>\n#endif",
            )
            .replace(SITE, outline + SITE)
    }

    private val outline =
        """
        ivec3 mark = grounds_data(texel, direction, 0);
        ${ControlHover.shader.prependIndent("        ").trimStart()}
        // GameTime wraps every 1200 seconds. Animate in the client without reopening the dialog.
        if (mark.r == 253 && mark.g == 251 && mark.b >= 72 && mark.b <= 74 &&
            grounds_data(texel, direction, 1) == mark) {
            float phase = GameTime * 1000.0 - float(mark.b - 72) / 3.0;
            float pulse = 0.5 + 0.5 * cos(6.2831853 * phase);
            gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
            texCoord0 = UV0;
            vertexColor = vec4(mix(vec3(0.26, 0.22, 0.35), vec3(0.92, 0.59, 0.12), pulse), 1.0);
            return;
        }
        bool hasStrip = mark.g < 117 && mark.b >= 80 && mark.b < 88;
        if (mark.r == 253 && (hasStrip || (mark.g == 251 && mark.b >= 64 && mark.b <= 71)) &&
            grounds_data(texel, direction, 1) == mark) {
            int glyph = mark.b % 8;
            int edge = glyph % 4;
            int payload = (grounds_byte(Color.r) << 16) | (grounds_byte(Color.g) << 8) | grounds_byte(Color.b);
            int kind = payload & 7;
            float body = float((payload >> 3) & 63) * 9.0;
            float tipWidth = float(payload >> 15);
            float x = (kind == 1 || kind == 4) ? 195.0 : 6.0;
            float y = float((payload >> 9) & 63) * 9.0;
            vec2 box = vec2(kind == 2 ? 372.0 : 183.0, kind >= 3 ? 54.0 : 117.0);
            vec2 screen = ceil(abs(2.0 / vec2(ProjMat[0][0],ProjMat[1][1])) - 0.001);
            // 26.3 HeaderAndFooterLayout reserves 33px at each end, with up to 30px
            // extra above the body. FocusableTextWidget adds 4px padding on each side.
            bool scrolling = screen.y < body + 74.0;
            if (!hasStrip && (scrolling || screen.x < 412.0)) {
                gl_Position = vec4(2.0,2.0,2.0,1.0);
                vertexColor = vec4(0.0);
                texCoord0 = UV0;
                return;
            }
            // Work in absolute GUI coordinates. The tooltip can flip to the left of the cursor.
            vec2 tip = Position.xy - corner - vec2(2.0 * float(glyph), 6.0);
            vec2 lo = tip - vec2(4.0);
            vec2 hi = tip + vec2(tipWidth + 4.0, 22.0);
            float left = floor(screen.x * 0.5) - 192.0 + x;
            float top = min(67.0, screen.y - body - 37.0) + y;

            if (scrolling) {
                // DefaultTooltipPositioner places the tooltip 12px above the cursor.
                // Green encodes the first scanline of a hit. For two-pixel strips the
                // two possible offsets differ by one. Wheel steps are always even (10px).
                float delta = 37.0 + y + float(mark.g) - (tip.y + 12.0);
                if (mark.g % 9 != 8) delta = 2.0 * ceil(delta * 0.5);
                top = 37.0 + y - clamp(delta, 0.0, body + 74.0 - screen.y);
            }

            // Keep the perpendicular coordinate fixed. Only split the length of an edge
            // where the tooltip covers it, without dynamically indexing a vector per glyph.
            vec2 pixel;
            if (edge < 2) {
                float row = edge == 0 ? top : top + box.y - 1.0;
                bool covered = row >= lo.y && row < hi.y;
                float start = left;
                float end = left + box.x;
                if (glyph < 4) {
                    if (covered) end = clamp(lo.x, start, end);
                } else {
                    start = covered ? clamp(hi.x, start, end) : end;
                }
                pixel = vec2(mix(start, end, corner.x), row + corner.y);
            } else {
                float column = edge == 2 ? left : left + box.x - 1.0;
                bool covered = column >= lo.x && column < hi.x;
                float start = top;
                float end = top + box.y;
                if (glyph < 4) {
                    if (covered) end = clamp(lo.y, start, end);
                } else {
                    start = covered ? clamp(hi.y, start, end) : end;
                }
                pixel = vec2(column + corner.x, mix(start, end, corner.y));
            }
            // Crop the four individual edge quads, never paint over the title or Done button.
            if (scrolling) pixel.y = clamp(pixel.y, 33.0, screen.y - 33.0);
            gl_Position = ProjMat * ModelViewMat * vec4(pixel, Position.z, 1.0);
            texCoord0 = hasStrip ? (floor(texel) + 0.5 - direction * 1.5) / texSize : UV0;
            vertexColor = vec4(1.0,0.87,0.87,1.0);
            return;
        }
        """
            .trimIndent() + "\n"
}
