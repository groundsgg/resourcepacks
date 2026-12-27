package gg.grounds.resourcepacks.product

import java.awt.Color
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HubArtTest {
    private fun luminance(color: Color): Double {
        fun linear(channel: Int): Double {
            val value = channel / 255.0
            return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(color.red) +
            0.7152 * linear(color.green) +
            0.0722 * linear(color.blue)
    }

    @Test
    fun `footer keeps the menu envelope and the original glyph advances`() {
        fun source(name: String) =
            javax.imageio.ImageIO.read(
                java.io.File("../art/platform/menu/v4_current_icon_$name.png")
            )
        val icons = HubArt.footerIcons(::source)
        assertEquals(listOf(24, 20, 20, 20, 20, 20, 20), icons.map { it.height })
        for (icon in icons) {
            assertEquals(20, icon.width)
            assertTrue((0 until icon.height).any { icon.getRGB(19, it) ushr 24 == 255 })
        }
        assertTrue(icons[4].getRGB(19, 13) != icons[6].getRGB(19, 13))
        val mail = source("private_messages")
        for (y in 0..19) for (x in 0..19) assertEquals(
            mail.getRGB(x + 2, y + 2),
            icons[3].getRGB(x, y),
        )
    }

    @Test
    fun `actions preserve the settings stone texture and tint only destructive actions`() {
        val stone =
            javax.imageio.ImageIO.read(
                java.io.File("../art/platform/menu/v4_material_language.png")
            )
        val normal = HubArt.actionButton(stone, danger = false)
        val danger = HubArt.actionButton(stone, danger = true)
        for (button in listOf(normal, danger)) {
            assertEquals(183, button.width)
            assertEquals(18, button.height)
            assertTrue((3..179).map { button.getRGB(it, 8) }.distinct().size > 4)
            for (x in 3..179) assertTrue(Color(button.getRGB(x, 8)).red > 0)
        }
        for (y in 0..17) for (x in 0..2) {
            assertEquals(stone.getRGB(x, y), normal.getRGB(x, y))
            assertEquals(stone.getRGB(95 - x, y), normal.getRGB(182 - x, y))
        }
        val red = Color(danger.getRGB(90, 8))
        assertTrue(red.red > red.green && red.red > red.blue)
    }

    @Test
    fun `all eight motifs keep the same skyline and have a gold current frame`() {
        val worlds =
            javax.imageio.ImageIO.read(java.io.File("../art/platform/menu/hub_source_worlds.png"))
        for (i in 0..7) {
            val small = HubArt.landscape(worlds, i, false, false)
            val wide = HubArt.landscape(worlds, i, true, false)
            val selected = HubArt.landscape(worlds, i, false, true)
            assertEquals(0xffffda68.toInt(), selected.getRGB(0, 0))
            // Even the brightest scene pixels must stay dark beneath the gold location text.
            val gold = luminance(Color(0xffda68))
            for (x in 100..177) for (y in 21..29) {
                assertEquals(selected.getRGB(x, y), small.getRGB(x, y))
                val background = luminance(Color(selected.getRGB(x, y)))
                val contrast = (gold + 0.05) / (background + 0.05)
                assertTrue(contrast >= 4.5, "world=$i x=$x y=$y contrast=$contrast")
            }
            assertEquals(small.height, wide.height)
            for (x in 100..181) for (y in 2..34) {
                assertEquals(small.getRGB(x, y), wide.getRGB(x + 189, y))
                if (x < 166 && y in 2..14) assertEquals(small.getRGB(x, y), selected.getRGB(x, y))
            }
        }
    }
}
