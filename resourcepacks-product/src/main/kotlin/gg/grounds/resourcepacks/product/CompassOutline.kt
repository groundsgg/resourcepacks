package gg.grounds.resourcepacks.product

import gg.grounds.resourcepack.api.PackEntry
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/** Four tooltip glyphs, one per edge. Each corner texel identifies its edge to the GUI shader. */
internal object CompassOutline {
    fun entries(): List<PackEntry> {
        val image = BufferedImage(16, 4, BufferedImage.TYPE_INT_ARGB)
        for (x in 0..15) for (y in 0..3) image.setRGB(x, y, 0xfffdfb40.toInt() + x / 4)
        val bytes = ByteArrayOutputStream()
        check(ImageIO.write(image, "png", bytes))
        return listOf(
            PackEntry.bytes("assets/grounds/textures/font/menu/outline.png", bytes.toByteArray()),
            PackEntry.text(
                "assets/grounds/font/menu/outline.json",
                """{"providers":[{"type":"bitmap","file":"grounds:font/menu/outline.png","height":1,"ascent":1,"chars":["\ue000\ue001\ue002\ue003"]}]}""",
            ),
        )
    }

    private const val SITE = "    if (grounds_data(texel, direction, 0) == GROUNDS_ID) {"

    fun extend(shader: String): String {
        require(SITE in shader)
        return shader.replace(SITE, outline + SITE)
    }

    private val outline =
        """
        ivec3 mark = grounds_data(texel, direction, 0);
        if (mark.r == 253 && mark.g == 251 && mark.b >= 64 && mark.b <= 67 &&
            grounds_data(texel, direction, 1) == mark) {
            int edge = mark.b - 64;
            int payload = (grounds_byte(Color.r) << 16) | (grounds_byte(Color.g) << 8) | grounds_byte(Color.b);
            int kind = payload & 7;
            float body = float((payload >> 3) & 63) * 9.0;
            float x = float(payload >> 15);
            float y = float((payload >> 9) & 63) * 9.0;
            const vec2 sizes[8] = vec2[8](vec2(94,36),vec2(183,117),vec2(372,117),vec2(183,54),
                vec2(372,36),vec2(183,36),vec2(120,36),vec2(96,18));
            vec2 box = sizes[kind];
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
            if (kind == 7 && (x == 42.0 || x == 246.0)) y += 5.0;
            vec2 origin = vec2(floor(screen.x * 0.5) - 192.0 + x, min(67.0,screen.y - body - 37.0) + y);
            if (edge == 1) origin.y += box.y - 1.0;
            if (edge == 3) origin.x += box.x - 1.0;
            vec2 extent = edge < 2 ? vec2(box.x,1.0) : vec2(1.0,box.y);
            gl_Position = ProjMat * ModelViewMat * vec4(origin + corner * extent,Position.z,1.0);
            texCoord0 = UV0;
            vertexColor = vec4(1.0,0.87,0.87,1.0);
            return;
        }
        """
            .trimIndent() + "\n"
}
