package gg.grounds.resourcepacks.product

import gg.grounds.resourcepack.api.PackEntry
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/** Stable regional lobby numbers choose a palette. Wide cards continue across two bitmap glyphs. */
internal object HubArt {
    private val skies =
        listOf(0x123737, 0x292044, 0x402034, 0x162d51, 0x19313d, 0x42282b, 0x381f40, 0x192f2a)

    /** The eight 56 x 24 pixel worlds from Spielehub v18 are stacked in lobby order. */
    internal fun landscape(
        worlds: BufferedImage,
        index: Int,
        wide: Boolean,
        selected: Boolean,
    ): BufferedImage {
        require(worlds.width == 56 && worlds.height == skies.size * 24)
        val w = if (wide) 372 else 183
        val h = 36
        return panel(w, h) {
            color = Color(if (selected) 0xffda68 else 0x14141b)
            fillRect(0, 0, w, h)
            color = Color(skies[index])
            fillRect(1, 1, w - 2, h - 2)
            drawImage(
                worlds,
                w - 85,
                h - 35,
                w - 1,
                h - 1,
                0,
                index * 24,
                56,
                index * 24 + 24,
                null,
            )
            for (dx in 0 until 84) {
                val opacity = ((48 - dx) * 4).coerceIn(0, 192)
                color = Color(skies[index] or (opacity shl 24), true)
                fillRect(w - 85 + dx, h - 35, 1, 34)
            }
            color = Color(255, 255, 255, 43)
            fillRect(1, 1, w - 2, 1)
            color = Color(0, 0, 0, 72)
            fillRect(1, h - 3, w - 2, 2)
            shadeCaption(skies[index], 15, 35, w - 183)
            if (selected) {
                color = Color(0xffda68)
                drawRect(1, 1, w - 3, h - 3)
                for ((i, y) in listOf(7, 8, 7, 6, 5).withIndex()) fillRect(w - 17 + 2 * i, y, 2, 2)
            }
        }
    }

    private fun java.awt.Graphics2D.shadeCaption(sky: Int, top: Int, bottom: Int, left: Int = 0) {
        for (y in top until bottom) {
            val alpha = 200 * minOf(y - top + 1, bottom - y, 6) / 6
            color = Color(sky or (alpha shl 24), true)
            fillRect(left + 98, y, 83, 1)
        }
    }

    private fun panel(w: Int, h: Int, body: java.awt.Graphics2D.() -> Unit): BufferedImage {
        val image = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        try {
            g.body()
        } finally {
            g.dispose()
        }
        return image
    }

    /** Extend the settings button at native scale, keeping both bevels and the black outline. */
    internal fun actionButton(stone: BufferedImage, danger: Boolean): BufferedImage {
        require(stone.width == 96 && stone.height == 18)
        val button = BufferedImage(183, stone.height, BufferedImage.TYPE_INT_ARGB)
        val extra = button.width - stone.width
        for (y in 0 until button.height) for (x in 0 until button.width) {
            val sourceX = if (x < button.width / 2) x else x - extra
            val pixel = stone.getRGB(sourceX, y)
            val color =
                if (danger) {
                    val gray = Color(pixel, true)
                    Color(gray.red * 13 / 10, gray.green * 3 / 5, gray.blue * 2 / 3, gray.alpha).rgb
                } else pixel
            button.setRGB(x, y, color)
        }
        return button
    }

    /** Pack-backed avatars avoid stale Vulkan skin texture views after a resource reload. */
    private fun avatar(variant: Int, size: Int) =
        panel(size, size) {
            val hair =
                intArrayOf(
                    0x573129,
                    0x28334b,
                    0x934325,
                    0x513760,
                    0x284944,
                    0x80462b,
                    0x353142,
                    0x9b7134,
                )[variant]
            val skin =
                intArrayOf(
                    0xffbf89,
                    0xc17c59,
                    0xffd5aa,
                    0xe39c75,
                    0xfac596,
                    0xffd2a0,
                    0x975e49,
                    0xe9a476,
                )[variant]
            val base =
                panel(10, 10) {
                    color = Color(0x191521)
                    fillRect(0, 0, 10, 10)
                    color = Color(skin)
                    fillRect(1, 1, 8, 8)
                    color = Color(skin).darker()
                    fillRect(1, 8, 8, 1)
                    fillRect(4, 7, 2, 1)
                    color = Color(hair)
                    fillRect(1, 1, 8, 2)
                    fillRect(1, 3, 1, 2)
                    fillRect(8, 3, 1, 2)
                    fillRect(2 + variant % 4, 3, 2, 1)
                    color = Color(hair).brighter()
                    fillRect(2, 1, 3, 1)
                    color = Color.WHITE
                    fillRect(2, 5, 6, 1)
                    color = Color(skin)
                    fillRect(4, 5, 2, 1)
                    color = Color(0x272238)
                    fillRect(3, 5, 1, 1)
                    fillRect(6, 5, 1, 1)
                }
            drawImage(base, 0, 0, size, size, null)
        }

    // Keep the original menu pixels at 1:1. Restore the cheek under the green request badge.
    internal fun footerIcons(icon: (String) -> BufferedImage): List<BufferedImage> {
        val face =
            panel(16, 16) {
                val request = icon("friend_requests")
                drawImage(request, -2, -3, null)
            }
        // Include transparent corners when mirroring the left cheek.
        for (y in 11..15) for (x in 12..15) face.setRGB(x, y, face.getRGB(15 - x, y))
        val profile =
            panel(20, 24) {
                color = Color(0x152D32)
                fillRect(2, 18, 16, 6)
                fillRect(0, 20, 20, 4)
                color = Color(0x22766E)
                fillRect(1, 21, 18, 2)
                fillRect(3, 19, 14, 3)
                color = Color(0x5DD6BB)
                fillRect(3, 20, 3, 2)
                fillRect(14, 20, 3, 2)
                drawImage(face, 2, 4, null)
            }
        val disband =
            panel(20, 20) {
                drawImage(icon("social"), -2, -3, null)
                pixels(
                    11,
                    11,
                    " ##   ## ",
                    "#hh# #hh#",
                    "#rrr#rrr#",
                    " #rrrrr# ",
                    "  #rrr#  ",
                    " #rrrrr# ",
                    "#rrr#rrr#",
                    "#dd# #dd#",
                    " ##   ## ",
                )
            }
        val leave =
            panel(20, 20) {
                pixels(
                    0,
                    0,
                    "############",
                    "#WWWWWWWWWW#",
                    "#WaaaaaaabB#",
                    "#WaBBBBBabB#",
                    "#WaBbbBBabB#",
                    "#WaBbbBBabB#",
                    "#WaBBBBBabB#",
                    "#WaaaaaaabB#",
                    "#WbbbbbbbbB#",
                    "#WaaagaaabB#",
                    "#WaaaoaaabB#",
                    "#WbbbbbbbbB#",
                    "#WaaaaaaabB#",
                    "#WaBBBBBabB#",
                    "#WaBbbBBabB#",
                    "#WaBbbBBabB#",
                    "#WaBBBBBabB#",
                    "#WaaaaaaabB#",
                    "#bbbbbbbbbB#",
                    "############",
                )
                pixels(
                    7,
                    4,
                    "       #",
                    "       ##",
                    "       #h#",
                    "########hr#",
                    "#hhhhhhhhrr#",
                    "#rrrrrrrrrrr#",
                    "#dddddddrrr#",
                    "########rr#",
                    "       #d#",
                    "       ##",
                    "       #",
                )
            }
        val message = panel(20, 20) { drawImage(icon("private_messages"), -2, -2, null) }
        val remove =
            panel(20, 20) {
                drawImage(face, 0, 1, null)
                pixels(10, 13, " ######## ", "#hhhhhhhh#", "#rrrrrrrr#", "#dddddddd#", " ######## ")
            }
        val crown =
            panel(20, 20) {
                pixels(
                    0,
                    1,
                    "         ##         ",
                    "        #ww#        ",
                    "        #gg#        ",
                    "##     #wggO#     ##",
                    "#w#    #wggo#    #w#",
                    "#wg#  #wgggoO#  #wg#",
                    "#wgg##wgggggoO##wgo#",
                    " #wggggggggggggggo# ",
                    " #wggooggOOggggoog# ",
                    " #wggogO#hr#Oggogo# ",
                    "  #wgggo#rd#oggoo#  ",
                    "  #wggggoOOoggggo#  ",
                    "  #OOOOOOOOOOOOOO#  ",
                    "  #wwwwgggggggggo#  ",
                    "  #gggggggggooooo#  ",
                    "  #ooooooooooooOO#  ",
                    "  ################  ",
                )
            }
        val kick =
            panel(20, 20) {
                drawImage(face, 0, 1, null)
                pixels(
                    8,
                    8,
                    "      #",
                    "      ##",
                    "      #h#",
                    "#######hr#",
                    "#hhhhhhhrr#",
                    "#rrrrrrrrrr#",
                    "#dddddddrr#",
                    "#######dr#",
                    "      #d#",
                    "      ##",
                    "      #",
                )
            }
        return listOf(profile, disband, leave, message, remove, crown, kick)
    }

    private fun java.awt.Graphics2D.pixels(left: Int, top: Int, vararg rows: String) {
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, pixel ->
                if (pixel != ' ') {
                    color =
                        Color(
                            when (pixel) {
                                '#' -> 0x412510
                                'h' -> 0xFFABA0
                                'r' -> 0xEE4935
                                'd' -> 0xAA2921
                                'W' -> 0xF5C578
                                'a' -> 0xBC7A38
                                'b' -> 0x985424
                                'B' -> 0x673915
                                'w' -> 0xFFF9AC
                                'g' -> 0xFFDB38
                                'o' -> 0xEF9B12
                                'O' -> 0xAC5C09
                                else -> error("Unknown footer colour $pixel")
                            }
                        )
                    fillRect(left + x, top + y, 1, 1)
                }
            }
        }
    }

    fun entries(sprites: List<PackEntry>): List<PackEntry> {
        val output = mutableListOf<PackEntry>()
        val providers = mutableListOf<String>()
        fun add(index: Int, image: BufferedImage, ascent: Int = 7) {
            val bytes = ByteArrayOutputStream()
            check(ImageIO.write(image, "png", bytes))
            val path = "font/menu/hub_$index.png"
            output.add(PackEntry.bytes("assets/grounds/textures/$path", bytes.toByteArray()))
            val glyph = (0xE000 + index).toChar()
            providers.add(
                """{"type":"bitmap","file":"grounds:$path","height":${image.height},"ascent":$ascent,"chars":["$glyph"]}"""
            )
        }
        val files = sprites.associateBy { it.path.value.substringAfterLast('/') }
        val worlds =
            files.getValue("hub_source_worlds.png").source.openStream().use { ImageIO.read(it) }
        for (index in skies.indices) {
            add(index, landscape(worlds, index, false, false))
            add(8 + index, landscape(worlds, index, false, true))
            val wide = landscape(worlds, index, true, false)
            for (half in 0..1) add(
                16 + index * 2 + half,
                wide.getSubimage(half * 186, 0, 186, wide.height),
            )
        }
        // A flat inventory header instead of the dark tab strip used by Settings.
        val top =
            panel(383, 36) {
                color = Color(0x101010)
                fillRoundRect(0, 0, 383, 44, 6, 6)
                color = Color.WHITE
                fillRoundRect(1, 1, 381, 42, 5, 5)
                color = Color(0x555555)
                fillRect(380, 3, 2, 33)
                color = Color(0xc6c6c6)
                fillRect(3, 3, 377, 33)
            }
        add(32, top.getSubimage(0, 0, 192, 36))
        add(33, top.getSubimage(192, 0, 191, 36))
        add(
            34,
            panel(78, 18) {
                color = Color(0x16141c)
                fillRect(0, 0, 78, 18)
                color = Color(0x31283f)
                fillRect(1, 1, 76, 15)
                color = Color(0x574561)
                fillRect(1, 1, 76, 1)
                color = Color(0xffda73)
                for (i in 0..4) fillRect(67 + 2 - kotlin.math.abs(i - 2), 6 + i, 2, 1)
            },
            ascent = 3, // Four pixels below the title bar on the same text row.
        )
        for (i in 0..7) {
            val w = 1 shl i
            add(
                35 + i,
                panel(w, 9) {
                    color = Color(0x858585)
                    fillRect(0, 0, w, 1)
                    color = Color(0xeeeeee)
                    fillRect(0, 1, w, 1)
                },
            )
        }
        for (i in 0..1) add(
            43 + i,
            panel(183, 45) {
                val art = landscape(worlds, i, false, false)
                drawImage(art, 0, 0, 183, 45, null)
                for (x in 1 until 182) {
                    color =
                        Color(skies[i] or (((240 - (x - 116) * 4).coerceIn(35, 240)) shl 24), true)
                    fillRect(x, 2, 1, 40)
                }
                shadeCaption(skies[i], 21, 41)
            },
        )
        add(
            45,
            panel(100, 27) {
                color = Color(0x111111)
                fillRect(0, 0, 100, 27)
                color = Color(0x494949)
                fillRect(1, 1, 98, 25)
                color = Color(0xaaaaaa)
                fillRect(1, 1, 98, 23)
                color = Color(0x777777)
                fillRect(2, 2, 96, 22)
            },
        )
        val games =
            listOf(
                "fallback",
                "bedwars",
                "duel",
                "getdown",
                "keystone",
                "survivalgames",
                "battlegrounds",
            )
        for ((i, game) in games.withIndex()) {
            for ((piece, variant) in listOf("featured", "wide_left", "wide_right").withIndex()) {
                val name = "compass_${game}_$variant.png"
                val source = files.getValue(name).source.openStream().use { ImageIO.read(it) }
                val w = source.width
                add(
                    48 + i * 3 + piece,
                    panel(w, 81) {
                        drawImage(source, 0, 0, w, 81, 0, 3, w, source.height - 15, null)
                        for (y in 23..80) {
                            color = Color(17, 12, 30, ((y - 23) * 3).coerceAtMost(170))
                            fillRect(0, y, w, 1)
                        }
                        color = Color(0x1b1823)
                        fillRect(0, 0, w, 1)
                        fillRect(0, 80, w, 1)
                        if (piece != 2) fillRect(0, 0, 1, 81)
                        if (piece != 1) fillRect(w - 1, 0, 1, 81)
                    },
                )
            }
        }
        // Original Grounds profile art and game icons from the v18 design.
        fun source(name: String) =
            files.getValue("hub_source_$name.png").source.openStream().use { ImageIO.read(it) }
        val cover =
            panel(372, 90) {
                setRenderingHint(
                    java.awt.RenderingHints.KEY_INTERPOLATION,
                    java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR,
                )
                drawImage(source("city"), 0, -57, 372, 205, null)
                for (x in 0..371) {
                    color = Color(13, 9, 24, if (x < 200) 172 else 172 - (x - 200) * 2 / 3)
                    fillRect(x, 0, 1, 90)
                }
                color = Color(0x171323)
                drawRect(0, 0, 371, 89)
                fillRect(12, 13, 64, 64)
                color = Color(0xffda73)
                drawRect(14, 15, 59, 59)
            }
        for (i in 0..1) add(69 + i, cover.getSubimage(i * 186, 0, 186, 90))
        for ((i, game) in games.withIndex()) add(
            71 + i,
            panel(100, 36) {
                color = Color(0x171422)
                fillRect(0, 0, 100, 36)
                color = Color(0x252339)
                fillRect(1, 1, 98, 33)
                color = Color(0x59536a)
                fillRect(1, 1, 98, 2)
                if (game in setOf("bedwars", "duel", "getdown", "survivalgames")) {
                    setRenderingHint(
                        java.awt.RenderingHints.KEY_INTERPOLATION,
                        java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR,
                    )
                    drawImage(source(game), 6, 6, 24, 24, null)
                }
            },
        )
        add(
            78,
            panel(158, 36) {
                color = Color(0xe4e4e4)
                fillRect(0, 0, 158, 36)
                color = Color(0x808080)
                fillRect(0, 0, 157, 35)
                color = Color(0xbcbcbc)
                fillRect(1, 1, 156, 34)
            },
        )
        val stone =
            files.getValue("v4_material_language.png").source.openStream().use { ImageIO.read(it) }
        add(79, actionButton(stone, danger = false))
        add(80, actionButton(stone, danger = true))
        // Header back button shared by the lobby and player settings (hub U+E060).
        add(
            96,
            panel(18, 18) {
                drawImage(stone, 0, 0, 9, 18, 0, 0, 9, 18, null)
                drawImage(stone, 9, 0, 18, 18, 87, 0, 96, 18, null)
                for (offset in 1 downTo 0) {
                    color = if (offset == 1) Color(0x363636) else Color.WHITE
                    fillRect(5, 8 + offset, 9, 2)
                    for (i in 0..3) fillRect(4 + i, 8 - i + offset, 3, 2 + i * 2)
                }
            },
        )
        val footer = footerIcons { name ->
            files.getValue("v4_current_icon_$name.png").source.openStream().use { ImageIO.read(it) }
        }
        footer.forEachIndexed { index, image -> add(97 + index, image, ascent = image.height - 16) }
        for (variant in 0..7) {
            add(112 + variant, avatar(variant, 20), ascent = 8)
            add(120 + variant, avatar(variant, 56), ascent = 8)
        }
        output.add(
            PackEntry.text(
                "assets/grounds/font/menu/hub.json",
                """{"providers":[${providers.joinToString(",")}]}""",
            )
        )
        return output
    }
}
