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
        val dots = BufferedImage(12, 4, BufferedImage.TYPE_INT_ARGB)
        for (x in 0..11) for (y in 0..3) dots.setRGB(x, y, 0xfffdfb48.toInt() + x / 4)
        val dotBytes = ByteArrayOutputStream()
        check(ImageIO.write(dots, "png", dotBytes))
        return listOf(
            PackEntry.bytes(
                "assets/grounds/textures/font/menu/queue_dots.png",
                dotBytes.toByteArray(),
            ),
            PackEntry.bytes("assets/grounds/textures/font/menu/outline.png", bytes.toByteArray()),
            PackEntry.text(
                "assets/grounds/font/menu/outline.json",
                """{"providers":[{"type":"bitmap","file":"grounds:font/menu/outline.png","height":1,"ascent":1,"chars":["\ue000\ue001\ue002\ue003\ue004\ue005\ue006\ue007"]},{"type":"bitmap","file":"grounds:font/menu/queue_dots.png","height":3,"ascent":3,"chars":["\ue008\ue009\ue00a"]},{"type":"bitmap","file":"grounds:font/menu/v4_material_language.png","height":15,"ascent":7,"chars":["\ue00b"]}]}""",
            ),
        )
    }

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
        if (mark.r == 253 && mark.g == 251 && mark.b >= 64 && mark.b <= 71 &&
            grounds_data(texel, direction, 1) == mark) {
            int glyph = mark.b - 64;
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
            // A scrolled body has no observable scroll offset. Keep only the tooltip there.
            if (screen.y < body + 74.0 || screen.x < 412.0) {
                gl_Position = vec4(2.0,2.0,2.0,1.0);
                vertexColor = vec4(0.0);
                texCoord0 = UV0;
                return;
            }
            vec2 origin = vec2(floor(screen.x * 0.5) - 192.0 + x, min(67.0,screen.y - body - 37.0) + y);
            if (edge == 1) origin.y += box.y - 1.0;
            if (edge == 3) origin.x += box.x - 1.0;
            vec2 extent = edge < 2 ? vec2(box.x,1.0) : vec2(1.0,box.y);
            // The marker is the first run on line one. Undo the 1px glyph quad, the
            // 2px advance and its baseline offset. This also follows left-flipped tooltips.
            vec2 tip = Position.xy - corner - vec2(2.0 * float(glyph), 6.0);
            // Vanilla 26.3 draws 4px of visible padding around two 9px text lines.
            // Match that footprint exactly so the card edge meets the tooltip.
            vec2 lo = tip - vec2(4.0);
            vec2 hi = tip + vec2(tipWidth + 4.0, 22.0);
            int axis = edge < 2 ? 0 : 1;
            int crossAxis = 1 - axis;
            bool crosses = origin[crossAxis] >= lo[crossAxis] && origin[crossAxis] < hi[crossAxis];
            float first = origin[axis];
            float last = first + extent[axis];
            if (glyph < 4) {
                if (crosses) last = clamp(lo[axis], first, last);
            } else {
                first = crosses ? clamp(hi[axis], first, last) : last;
            }
            origin[axis] = first;
            extent[axis] = last - first;
            gl_Position = ProjMat * ModelViewMat * vec4(origin + corner * extent,Position.z,1.0);
            texCoord0 = UV0;
            vertexColor = vec4(1.0,0.87,0.87,1.0);
            return;
        }
        """
            .trimIndent() + "\n"
}
