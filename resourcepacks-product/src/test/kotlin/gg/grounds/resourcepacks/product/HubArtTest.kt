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
                val background = luminance(Color(selected.getRGB(x, y)))
                val contrast = (gold + 0.05) / (background + 0.05)
                assertTrue(contrast >= 4.5, "world=$i x=$x y=$y contrast=$contrast")
            }
            for (x in 100..181) for (y in 1..34) {
                assertEquals(small.getRGB(x, y), wide.getRGB(x + 189, y))
                if (x < 166 && y in 2..14) assertEquals(small.getRGB(x, y), selected.getRGB(x, y))
            }
        }
    }
}
