package gg.grounds.resourcepacks.product

import gg.grounds.resourcepack.api.PackEntry
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.Locale
import javax.imageio.ImageIO
import kotlin.math.roundToInt

/** Compact queue HUD. Codepoints and private font names are a wire contract with plugin-match. */
internal object QueueFont {
    const val WIDTH = 184
    private const val HEIGHT = 19
    private val resources by lazy { create() }

    fun textures(): Map<String, ByteArray> = resources.first

    fun fonts(): Map<String, String> = resources.second

    const val SOCIAL_ICON = "menu/v4_current_icon_social.png"

    fun entries(socialIcon: ByteArray): List<PackEntry> {
        val people = ImageIO.read(ByteArrayInputStream(socialIcon))
        val fadedIcons =
            (0 until 24).map { level ->
                val file = "queue_fade_%02d_people.png".format(Locale.ROOT, level)
                PackEntry.bytes("assets/grounds/textures/font/$file", png(fade(people, level)))
            }
        return fadedIcons +
            fonts().map { (name, json) -> PackEntry.text("assets/grounds/font/$name", json) } +
            textures().map { (name, bytes) ->
                PackEntry.bytes("assets/grounds/textures/font/$name", bytes)
            }
    }

    private fun create(): Pair<Map<String, ByteArray>, Map<String, String>> {
        val source = linkedMapOf<String, BufferedImage>()
        val glyphs = linkedMapOf<Int, String>()
        source["dots"] =
            BufferedImage(15, 3, BufferedImage.TYPE_INT_ARGB).apply {
                for (x in 0..14) if (x % 6 < 3) for (y in 0..2) setRGB(x, y, 0xffeb961f.toInt())
            }
        glyphs[0xE731] = "dots"
        val atlases =
            QueueFontSources.atlases.associateWith { atlas ->
                val bytes =
                    QueueFont::class.java.getResourceAsStream("queue-source/${atlas.file}")?.use {
                        it.readAllBytes()
                    } ?: error("Missing queue font source ${atlas.file}")
                val digest =
                    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
                        "%02x".format(Locale.ROOT, it)
                    }
                check(digest == atlas.sha256) { "Queue font source changed: ${atlas.file}" }
                ImageIO.read(ByteArrayInputStream(bytes)) ?: error("Invalid queue font source")
            }
        val textures = linkedMapOf<String, ByteArray>()
        val fonts = linkedMapOf<String, String>()
        source.forEach { (name, image) -> textures["queue_$name.png"] = png(image) }
        textures["queue_card.png"] = png(card())
        fonts["queue.json"] = font(glyphs, null)
        repeat(25) { level ->
            val prefix = "queue_fade_%02d".format(Locale.ROOT, level)
            source.forEach { (name, image) ->
                textures["${prefix}_$name.png"] = png(fade(image, level))
            }
            atlases.forEach { (atlas, image) ->
                textures["${prefix}_${atlas.file}"] = png(fade(image, level))
            }
            fonts["$prefix.json"] = font(glyphs, level)
        }
        return textures to fonts
    }

    private fun font(glyphs: Map<Int, String>, level: Int?): String {
        val prefix = if (level == null) "queue" else "queue_fade_%02d".format(Locale.ROOT, level)
        val advances = buildList {
            add("\" \":4")
            add("\"\\u00A0\":4")
            for (i in 0..9) {
                add("\"${u(0xE740 + 2 * i)}\":${1 shl i}")
                add("\"${u(0xE741 + 2 * i)}\":${-(1 shl i)}")
            }
        }
        val providers =
            mutableListOf("""{"type":"space","advances":{${advances.joinToString(",")}}}""")
        val people = if (level == null || level == 24) SOCIAL_ICON else "${prefix}_people.png"
        providers +=
            """{"type":"bitmap","file":"grounds:font/$people","height":10,"ascent":7,"chars":["${u(0xE730)}"]}"""
        glyphs.forEach { (code, name) ->
            providers +=
                """{"type":"bitmap","file":"grounds:font/${prefix}_$name.png","height":3,"ascent":3,"chars":["${u(code)}"]}"""
        }
        if (level == null)
            providers +=
                """{"type":"bitmap","file":"grounds:font/queue_card.png","height":$HEIGHT,"ascent":11,"chars":["${u(0xE760)}"]}"""
        if (level != null)
            QueueFontSources.atlases.forEach { atlas ->
                val rows =
                    atlas.chars.joinToString(",") { row ->
                        "\"" + row.map { u(it.code) }.joinToString("") + "\""
                    }
                providers +=
                    """{"type":"bitmap","file":"grounds:font/${prefix}_${atlas.file}","height":${atlas.height},"ascent":${atlas.ascent - 2},"chars":[$rows]}"""
            }
        providers += """{"type":"reference","id":"minecraft:default"}"""
        return """{"providers":[${providers.joinToString(",")}]}"""
    }

    // Match the sidebar's four-pixel corners. Bitmap glyphs use fixed opacity.
    private fun card(): BufferedImage {
        val image = BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB)
        for (x in 0 until WIDTH) for (y in 0 until HEIGHT) {
            val dx = (3.5 - minOf(x, WIDTH - 1 - x)).coerceAtLeast(0.0)
            val dy = (3.5 - minOf(y, HEIGHT - 1 - y)).coerceAtLeast(0.0)
            val coverage = (4.5 - kotlin.math.hypot(dx, dy)).coerceIn(0.0, 1.0)
            image.setRGB(x, y, (128 * coverage).roundToInt() shl 24)
        }
        return image
    }

    private fun fade(image: BufferedImage, level: Int): BufferedImage {
        val result = BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until image.height) for (x in 0 until image.width) {
            val pixel = image.getRGB(x, y)
            val alpha = pixel ushr 24
            val faded = if (alpha == 0) 0 else maxOf(1, (alpha * level / 24.0).roundToInt())
            result.setRGB(x, y, (pixel and 0xffffff) or (faded shl 24))
        }
        return result
    }

    private fun u(code: Int) = "\\u%04X".format(Locale.ROOT, code)

    private fun png(image: BufferedImage): ByteArray =
        ByteArrayOutputStream().use {
            check(ImageIO.write(image, "png", it))
            it.toByteArray()
        }
}
