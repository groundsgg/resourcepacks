package gg.grounds.resourcepacks.product

import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class QueuePackTest {
    @Test
    fun `resource names and font JSON are independent of build host locale`() {
        val original = java.util.Locale.getDefault()
        val create = QueueFont::class.java.getDeclaredMethod("create").apply { isAccessible = true }
        val expected = (create.invoke(QueueFont) as Pair<*, *>).second
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("ar-EG"))
            assertEquals(expected, (create.invoke(QueueFont) as Pair<*, *>).second)
        } finally {
            java.util.Locale.setDefault(original)
        }
    }

    @Test
    fun `queue font is contributed only to platform with no vanilla overrides`() {
        val packs = ProductGraph.packs
        val path = "assets/grounds/font/queue.json"
        assertTrue(
            packs.last().contributions.flatMap { it.entries }.any { it.path.toString() == path }
        )
        assertTrue(
            packs.first().contributions.flatMap { it.entries }.none { it.path.toString() == path }
        )
    }

    @Test
    fun `all private fonts resolve textures and preserve native accented provider geometry`() {
        val textures =
            ProductGraph.packs
                .last()
                .contributions
                .flatMap { it.entries }
                .associateBy { it.path.value.removePrefix("assets/grounds/textures/font/") }
        val fonts = QueueFont.fonts()
        assertEquals(26, fonts.size)
        val social = "menu/v4_current_icon_social.png"
        assertTrue("grounds:font/$social" in SidebarFont.json())
        assertTrue(
            """grounds:font/$social","height":10,"ascent":7""" in
                fonts.getValue("queue_fade_24.json")
        )
        val icon = textures.getValue(social).source.openStream().use { ImageIO.read(it) }
        assertEquals(24, icon.width)
        assertTrue(icon.getRGB(23, 23) ushr 24 != 0)
        val faded =
            textures.getValue("queue_fade_12_people.png").source.openStream().use {
                ImageIO.read(it)
            }
        for (x in 0 until icon.width) for (y in 0 until icon.height) {
            val pixel = icon.getRGB(x, y)
            assertEquals(pixel and 0xffffff, faded.getRGB(x, y) and 0xffffff)
            assertEquals(((pixel ushr 24) + 1) / 2, faded.getRGB(x, y) ushr 24)
        }
        for ((name, json) in fonts) {
            assertTrue("minecraft:default" in json, name)
            Regex("\"file\":\"grounds:font/([^\"]+)\"").findAll(json).forEach {
                assertTrue(it.groupValues[1] in textures, "Missing ${it.groupValues[1]} in $name")
            }
        }
        assertTrue("\"height\":12,\"ascent\":8" in fonts.getValue("queue_fade_24.json"))
        assertTrue("\\u00E9" in fonts.getValue("queue_fade_24.json"))
    }

    @Test
    fun `queue background is translucent black with symmetric rounded corners`() {
        val textures = QueueFont.textures()
        val image = ImageIO.read(ByteArrayInputStream(textures.getValue("queue_card.png")))
        assertEquals(184, image.width)
        assertEquals(19, image.height)
        assertEquals(0, image.getRGB(0, 0))
        for (x in 0 until image.width) for (y in 0 until image.height) {
            val pixel = image.getRGB(x, y)
            assertEquals(0, pixel and 0xffffff)
            assertEquals(pixel, image.getRGB(183 - x, y))
            assertEquals(pixel, image.getRGB(x, 18 - y))
            if (x in 4..179 || y in 4..14) assertEquals(128, pixel ushr 24)
        }
        assertTrue(textures.keys.none { "search_" in it })
        val font = QueueFont.fonts().getValue("queue.json")
        assertTrue("""queue_card.png","height":19,"ascent":11,"chars":["\uE760""" in font)
        val label = QueueFont.fonts().getValue("queue_fade_24.json")
        assertTrue(""""height":8,"ascent":5""" in label)
        val dots =
            ImageIO.read(ByteArrayInputStream(QueueFont.textures().getValue("queue_dots.png")))
        assertEquals(15, dots.width)
        for (x in 0..14) assertEquals(x % 6 < 3, dots.getRGB(x, 1) ushr 24 != 0)
    }
}
