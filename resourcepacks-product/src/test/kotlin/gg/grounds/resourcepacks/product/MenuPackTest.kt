package gg.grounds.resourcepacks.product

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.zip.ZipFile
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class MenuPackTest {
    @Test
    fun `platform zip ships final v4 corner tiles and provenance`() {
        ProductGraph.secureReleaseInputs().use { secured ->
            val parent = java.nio.file.Files.createTempDirectory("menu-pack-v4-")
            val scratch = SecureOwnedDirectory.create(parent, ".menu-pack-")
            try {
                val built = ReleasePackComposer.build(secured.packs, scratch, PackComposerHooks())
                val zipPath =
                    scratch.stablePath.resolve(
                        built.single { it.pack.role == PackRole.PLATFORM }.scratchFile
                    )
                ZipFile(zipPath.toFile()).use { zip ->
                    // The notice pushes the bottom corners to row 35 after sending a request.
                    val popup = "assets/grounds/font/popup"
                    for (row in listOf(20, 22, 25, 27, 30, 32, 33, 35, 47)) {
                        val entry = assertNotNull(zip.getEntry("$popup/$row/menu/art.json"))
                        val json = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                        for (side in listOf("left", "right")) {
                            kotlin.test.assertTrue("v4_inventory_bottom_$side.png" in json)
                        }
                    }
                    assertNotNull(zip.getEntry("$popup/footer.json"))
                    val font =
                        zip.getInputStream(
                                assertNotNull(zip.getEntry("assets/grounds/font/menu/compass.json"))
                            )
                            .use { tools.jackson.databind.ObjectMapper().readTree(it) }
                    val codes = mutableSetOf<Int>()
                    for (provider in font["providers"]) {
                        val code = provider["chars"][0].asString().single().code
                        check(codes.add(code))
                        if (code == 0xE092 || code == 0xE093) {
                            assertEquals(
                                "minecraft:gui/sprites/icon/search.png",
                                provider["file"].asString(),
                            )
                            assertEquals(12, provider["height"].asInt())
                            assertEquals(if (code == 0xE092) 4 else 0, provider["ascent"].asInt())
                            continue
                        }
                        if (provider["file"].asString().startsWith("minecraft:")) {
                            check(
                                code in 0xE090..0xE091 ||
                                    code in 0xE0A0..0xE0AA ||
                                    code in 0xE0B0..0xE0B3
                            )
                            if (code in 0xE0B0..0xE0B3) {
                                val item =
                                    listOf("feather", "brick", "compass_16", "barrier")[
                                        code - 0xE0B0]
                                assertEquals(
                                    "minecraft:item/$item.png",
                                    provider["file"].asString(),
                                )
                                assertEquals(
                                    if (code == 0xE0B3) 8 else 6,
                                    provider["ascent"].asInt(),
                                )
                            }
                            assertEquals(16, provider["height"].asInt())
                            if (code in 0xE0A0..0xE0AA) {
                                assertEquals(6, provider["ascent"].asInt())
                            }
                            continue
                        }
                        if (code in 0xE140..0xE14A) {
                            val offset = if (code < 0xE148) 45 + 9 * ((code - 0xE140) / 2) else 76
                            assertEquals(7 - offset, provider["ascent"].asInt())
                        }
                        if (code in 0xE150..0xE157) {
                            val y =
                                when (code) {
                                    in 0xE152..0xE154 -> 67 + 119 - 13
                                    0xE155 -> -6
                                    0xE156 -> -5
                                    else -> 67 + 110 - 13
                                }
                            assertEquals(7 - y, provider["ascent"].asInt())
                        }
                        if (code in 0xE130..0xE13A) {
                            val offset = if (code < 0xE138) 9 * (1 + (code - 0xE130) / 2) else 40
                            assertEquals(7 - offset, provider["ascent"].asInt())
                        }
                        val file = provider["file"].asString().substringAfter(":")
                        val entry = assertNotNull(zip.getEntry("assets/grounds/textures/$file"))
                        val image = zip.getInputStream(entry).use { ImageIO.read(it) }
                        assertEquals(provider["height"].asInt(), image.height)
                        if (file.endsWith("_featured.png")) assertEquals(117, image.height)
                        if (file.endsWith("_small.png")) assertEquals(54, image.height)
                        check(image.width in 1..255)
                    }
                    check(codes.containsAll((0xE200..0xE209).toList() + (0xE210..0xE219).toList()))
                    check(0xE092 in codes && 0xE093 in codes)
                    check(codes.containsAll((0xE0B0..0xE0B3).toList()))
                    check(codes.containsAll((0xE150..0xE157).toList()))
                    check(codes.containsAll((0xE140..0xE14A).toList()))
                    check(codes.containsAll((0xE130..0xE13A).toList()))
                    check(codes.containsAll((0xE0A0..0xE0AA).toList()))
                    for ((index, mode) in
                        listOf(
                                "fallback",
                                "bedwars",
                                "duel",
                                "getdown",
                                "keystone",
                                "survivalgames",
                                "battlegrounds",
                            )
                            .withIndex()) {
                        for ((offset, part) in
                            listOf(
                                    "small",
                                    "featured",
                                    "wide_left",
                                    "wide_right",
                                    "detail_left",
                                    "detail_right",
                                )
                                .withIndex()) {
                            assertNotNull(
                                zip.getEntry(
                                    "assets/grounds/textures/font/menu/compass_${mode}_$part.png"
                                )
                            )
                            check(0xE000 + index * 16 + offset in codes)
                        }
                    }
                    listOf(
                            "assets/grounds/textures/font/menu/v4_inventory_bottom_left.png",
                            "assets/grounds/textures/font/menu/v4_inventory_bottom_right.png",
                            "assets/grounds/textures/font/menu/v4_inventory_top_left.png",
                            "assets/grounds/textures/font/menu/v4_inventory_top_right.png",
                            "assets/grounds/textures/font/menu/v4_frame_bottom_edge.png",
                            "assets/grounds/textures/font/menu/v4_frame_top_edge.png",
                            "assets/grounds/licenses/vanilla-settings-texture-provenance.json",
                            "assets/grounds/font/menu/selector.json",
                            "assets/grounds/textures/font/menu/selector_clock.png",
                            "assets/grounds/textures/font/menu/selector_seal.png",
                            "assets/grounds/textures/font/menu/selector_ticket.png",
                            "assets/grounds/textures/font/menu/selector_ticket_current.png",
                            "assets/grounds/textures/font/menu/selector_ticket_here.png",
                            "assets/grounds/textures/font/menu/selector_globe.png",
                        )
                        .forEach { path -> assertNotNull(zip.getEntry(path), path) }
                }
            } finally {
                scratch.close()
                parent.toFile().deleteRecursively()
            }
        }
    }

    @Test
    fun `platform zip ships menu pack entries with pinned sizes and hashes`() {
        ProductGraph.secureReleaseInputs().use { secured ->
            val parent = java.nio.file.Files.createTempDirectory("menu-pack-")
            val scratch = SecureOwnedDirectory.create(parent, ".menu-pack-")
            try {
                val built = ReleasePackComposer.build(secured.packs, scratch, PackComposerHooks())
                val zipPath =
                    scratch.stablePath.resolve(
                        built.single { it.pack.role == PackRole.PLATFORM }.scratchFile
                    )
                ZipFile(zipPath.toFile()).use { zip ->
                    MENU_EXPECTATIONS.forEach { (path, expected) ->
                        val (expectedSize, digest) = expected
                        val entry = assertNotNull(zip.getEntry(path), path)
                        assertEquals(expectedSize, entry.size, path)
                        val actual =
                            zip.getInputStream(entry).use { input ->
                                MessageDigest.getInstance("SHA-256")
                                    .digest(input.readBytes())
                                    .joinToString("") { "%02x".format(it) }
                            }
                        assertEquals(digest, actual, path)
                    }
                    assertEquals(MENU_SPRITE_PIXELS_SHA256, spritePixelSha256(zip))
                    val shader =
                        zip.getInputStream(
                                assertNotNull(
                                    zip.getEntry("assets/minecraft/shaders/core/text.vsh")
                                )
                            )
                            .bufferedReader()
                            .use { it.readText() }
                    check(
                        "GameTime * 1000.0" in shader &&
                            "#include <minecraft:globals.glsl>" in shader
                    )
                    // A single invalid bitmap rejects the whole font, including the hover markers.
                    val outline =
                        zip.getInputStream(
                                assertNotNull(zip.getEntry("assets/grounds/font/menu/outline.json"))
                            )
                            .use { tools.jackson.databind.ObjectMapper().readTree(it) }
                    val hits =
                        zip.getInputStream(
                                assertNotNull(
                                    zip.getEntry("assets/grounds/font/menu/outline_hit.json")
                                )
                            )
                            .use { tools.jackson.databind.ObjectMapper().readTree(it) }
                    assertEquals(5, hits["providers"].size())
                    for (dy in 0..8 step 2) {
                        val provider = hits["providers"][dy / 2]
                        val file = provider["file"].asString().substringAfter(":")
                        val bitmap =
                            zip.getInputStream(
                                    assertNotNull(zip.getEntry("assets/grounds/textures/$file"))
                                )
                                .use { ImageIO.read(it) }
                        val height = if (dy == 8) 1 else 2
                        assertEquals(height, provider["height"].asInt())
                        assertEquals(height * 2, bitmap.height)
                        assertEquals(-2 - dy, provider["ascent"].asInt())
                        for (row in 0..1) {
                            assertEquals(
                                0xE000 + 16 * row + dy,
                                provider["chars"][row].asString().single().code,
                            )
                            val advance =
                                (0 until bitmap.width).last {
                                    bitmap.getRGB(it, row * height) ushr 24 != 0
                                } + 2
                            assertEquals(if (row == 0) 183 else 186, advance)
                        }
                    }
                    val markers = mutableSetOf<Int>()
                    for (provider in outline["providers"]) {
                        val chars = provider["chars"].joinToString("") { it.asString() }
                        check(provider["ascent"].asInt() <= provider["height"].asInt()) {
                            "Invalid bitmap ascent for " + provider["file"].asString()
                        }
                        chars.forEach { check(markers.add(it.code)) }
                    }
                    assertEquals((0xE000..0xE00B).toSet() + (0xE010..0xE3B7), markers)
                    for ((row, top) in mapOf("detail" to 6, "title" to 7)) {
                        val path = "assets/grounds/font/menu/queue_$row.json"
                        val provider =
                            zip.getInputStream(assertNotNull(zip.getEntry(path))).use {
                                tools.jackson.databind
                                    .ObjectMapper()
                                    .readTree(it)["providers"]
                                    .single()
                            }
                        assertEquals(
                            "grounds:font/menu/queue_dots.png",
                            provider["file"].asString(),
                        )
                        assertEquals("\uE008\uE009\uE00A", provider["chars"][0].asString())
                        assertEquals(3, provider["height"].asInt())
                        assertEquals(top, 7 - provider["ascent"].asInt())
                    }
                    val dots =
                        zip.getInputStream(
                                assertNotNull(
                                    zip.getEntry("assets/grounds/textures/font/menu/queue_dots.png")
                                )
                            )
                            .use { ImageIO.read(it) }
                    for (x in 0..11) for (y in 0..3) assertEquals(
                        0xfffdfb48.toInt() + x / 4,
                        dots.getRGB(x, y),
                    )
                }
            } finally {
                scratch.close()
                parent.toFile().deleteRecursively()
            }
        }
    }

    @Test
    fun `platform claims both gui shaders next to the text shader`() {
        val claims =
            ProductGraph.packs
                .last()
                .contributions
                .single { it.id.toString() != "grounds:dialogue" }
                .vanillaClaims
                .map { it.path.toString() }
                .toSet()

        assertEquals(
            setOf(
                "assets/minecraft/shaders/core/gui.fsh",
                "assets/minecraft/shaders/core/gui.vsh",
                "assets/minecraft/shaders/core/text.vsh",
            ),
            claims.filter { it.startsWith("assets/minecraft/shaders/") }.toSet(),
        )
    }

    private fun spritePixelSha256(zip: ZipFile): String {
        val digest = MessageDigest.getInstance("SHA-256")
        MENU_EXPECTATIONS.keys
            .filter { it.startsWith("assets/grounds/textures/font/menu/") && it.endsWith(".png") }
            .sorted()
            .forEach { path ->
                val entry = assertNotNull(zip.getEntry(path), path)
                val image =
                    zip.getInputStream(entry).use { input ->
                        checkNotNull(ImageIO.read(input)) { "Invalid PNG in platform pack: $path" }
                    }
                digest.update(path.toByteArray(Charsets.UTF_8))
                digest.update(0.toByte())
                digest.update(
                    ByteBuffer.allocate(8).putInt(image.width).putInt(image.height).array()
                )
                val row = ByteArray(image.width * 4)
                for (y in 0 until image.height) {
                    var offset = 0
                    for (x in 0 until image.width) {
                        val argb = image.getRGB(x, y)
                        row[offset++] = (argb ushr 16).toByte()
                        row[offset++] = (argb ushr 8).toByte()
                        row[offset++] = argb.toByte()
                        row[offset++] = (argb ushr 24).toByte()
                    }
                    digest.update(row)
                }
            }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        /** SHA-256 over sorted generator PNG paths, dimensions, and normalized RGBA pixels. */
        const val MENU_SPRITE_PIXELS_SHA256 =
            "98bf354ba8bfa5449acbce9fa20e2e54dc2e996279ca17f9051cbd2e2ea57564"

        /** Generator output pins plus the preserved legacy sprite and product shader baselines. */
        val MENU_EXPECTATIONS: Map<String, Pair<Long, String>> =
            mapOf(
                "assets/grounds/textures/font/menu/v4_material_mode_check_dark.png" to
                    (106L to "972600e357939cc1f01bfb1667579cc995c163bae11493843c7bf94217507887"),
                "assets/grounds/textures/font/menu/v4_material_mode_wide_automatic.png" to
                    (2620L to "8213dde2402d752cf8cb2c5aa65f12be57adae8e1e2f3d19e87c0aea10f1681f"),
                "assets/grounds/textures/font/menu/v4_material_mode_wide_manual.png" to
                    (2626L to "7eba15ca5d7ef2f8952a160833d7d9afb7c417b3ebab7144192692167b5adfa2"),
                "assets/grounds/textures/font/menu/v4_material_popup_selected_gold.png" to
                    (2268L to "57d365ca6df293afb6678d7240afe783418edd22904a51705681ab3d2fac604e"),
                "assets/grounds/font/menu/current_art.json" to
                    (53651L to "9120263b24159c3295bf19f2c87932cc5fea6d8c090ece2d96d58a95842d963d"),
                "assets/grounds/font/menu/modal_base_art_49.json" to
                    (254L to "520510a945509fc430770ef36508abcec50db4fb6cf1e733276adf73a45c4486"),
                "assets/grounds/font/menu/modal_base_art_53.json" to
                    (724L to "228e319a4a61913a1d27b6f34bfc70c23bdae0b33edbfde58fe589a1223f60da"),
                "assets/grounds/font/menu/modal_current_art_120.json" to
                    (131L to "9f847418073a2aa41cc965c23439daa90febe71a2604796fdbe9c181456f9367"),
                "assets/grounds/font/menu/modal_current_art_53.json" to
                    (688L to "f1dedcad8ce8c31acbaeb1434781e248325add61f27d4470d89601390d77d295"),
                "assets/grounds/textures/font/menu/v4_current_icon_alerts.png" to
                    (264L to "a9c80df81deffcd909f5278f7826d3f66f3a33c8488a4646d75edbe72306f1a6"),
                "assets/grounds/textures/font/menu/v4_current_icon_auto_requeue.png" to
                    (885L to "444fd6c1ac53d148f73b0bc59d4eb94b31026cce000f5d82be26846aac4c0208"),
                "assets/grounds/textures/font/menu/v4_current_icon_chat.png" to
                    (779L to "ef444903d7f4363b0cd948d22a326d2e321221ef6891bb75881c0b18ce495c38"),
                "assets/grounds/textures/font/menu/v4_current_icon_chat_filter.png" to
                    (250L to "0958a904153138d4008a1dfcea26ef00a0156ece8347924d4a204118b6319a66"),
                "assets/grounds/textures/font/menu/v4_current_icon_friend_alerts.png" to
                    (1019L to "87d798aa88d54e77a61689fd7e706193547116f254124300489447bee8c9d024"),
                "assets/grounds/textures/font/menu/v4_current_icon_friend_requests.png" to
                    (1014L to "d188ff8be0bbe23fd76469b6ada4fe674a2b7afff3603625cce0cce37c211494"),
                "assets/grounds/textures/font/menu/v4_current_icon_gameplay.png" to
                    (251L to "7161cb7442c5b552151e24a3d416554576f998ed59f453dd11c08a21b751b761"),
                "assets/grounds/textures/font/menu/v4_current_icon_general.png" to
                    (948L to "f08067d32ed27cf03c8cbab3ae37e3dccdbb2e1b4bc01e499db4966248bd9073"),
                "assets/grounds/textures/font/menu/v4_current_icon_global_chat.png" to
                    (916L to "5065db35bd317cdf6b472264cd14c7f9d8183fa070f55ffc8fd4db4dec925b65"),
                "assets/grounds/textures/font/menu/v4_current_icon_language.png" to
                    (1156L to "cf77e108191ac44b87d4aa84248642e8fe6e9adb051ae489e0ea4f8694fd42d0"),
                "assets/grounds/textures/font/menu/v4_current_icon_match_sound.png" to
                    (953L to "3adfe33446d91df1c48754cda4338c5eb7b0667e9f73a0c37a92ab531015f6aa"),
                "assets/grounds/textures/font/menu/v4_current_icon_mention_sound.png" to
                    (610L to "04fdad404875de4e992032da2cde10006d6f2d9c64704985a10468efe283ac76"),
                "assets/grounds/textures/font/menu/v4_current_icon_particles.png" to
                    (256L to "a3e6695a52ac7bf94c4e4bda91e3a8d9a6bee552f32c2a6f6326a9d9d2467a50"),
                "assets/grounds/textures/font/menu/v4_current_icon_party_invites.png" to
                    (1018L to "d8905e605b42cb4aebccc056fff159a0c1a0b61b82c4a593ffef76155eced203"),
                "assets/grounds/textures/font/menu/v4_current_icon_party_voice.png" to
                    (781L to "c6046c317071d3b5f5953b3b77f13d8e6388c6bc5a3b2ca813dcdf1fddd56af7"),
                "assets/grounds/textures/font/menu/v4_current_icon_private_messages.png" to
                    (974L to "ed18e5709ac734d038dfb8a16bcaeb306924eabf3f7ecb040d67b1d786e08800"),
                "assets/grounds/textures/font/menu/v4_current_icon_region.png" to
                    (262L to "08377a75166c15f74953f18f2e75e6c19b11658e85ba811f23b6486d8d0a856b"),
                "assets/grounds/textures/font/menu/v4_current_icon_region_preference.png" to
                    (262L to "08377a75166c15f74953f18f2e75e6c19b11658e85ba811f23b6486d8d0a856b"),
                "assets/grounds/textures/font/menu/v4_current_icon_sidebar.png" to
                    (1013L to "84f8a06b2b8f3d2351c5588a1c88017bade80095da80ead1594748d7eb1984df"),
                "assets/grounds/textures/font/menu/v4_current_icon_social.png" to
                    (1030L to "16a140f57d81c85da5343bd9d44d379c38a23d9f888eb74079d154f09edfda0b"),
                "assets/grounds/textures/font/menu/v4_current_icon_voice.png" to
                    (833L to "7ea1f4cdf6da5164b34590636df536b5b0a842525fa44eb100a751311b04084b"),
                "assets/grounds/textures/font/menu/v4_current_icon_voice_hints.png" to
                    (801L to "ad13db6b1e53312851f657c27f0f6a2d8cfea33230e5e0aaf07cd9e028f79fff"),
                "assets/grounds/textures/font/menu/v4_current_nav_alerts.png" to
                    (250L to "3b19f2d5c5d2f29b6bc656939a235183880f7222af9ec97bbd85e9a54c003dc5"),
                "assets/grounds/textures/font/menu/v4_current_nav_chat.png" to
                    (660L to "212221ba07a03e03189fa7cfb04c7f2e2bae57f4004504491ea83adce3319b15"),
                "assets/grounds/textures/font/menu/v4_current_nav_gameplay.png" to
                    (239L to "bb29921d587b034aa60cc490c357dd2dd441ed34ef9fad3e00f4f35c5193eb31"),
                "assets/grounds/textures/font/menu/v4_current_nav_general.png" to
                    (797L to "d6e2abf04a4583d2f989d7950aa915126ae6f91a2c6ac49092cdb4569bd7d440"),
                "assets/grounds/textures/font/menu/v4_current_nav_region.png" to
                    (240L to "45c1444c5cf8c3500703dc4a67bd369e03e9fedf4c3423ea2ca7b1a11f25284a"),
                "assets/grounds/textures/font/menu/v4_current_nav_social.png" to
                    (846L to "676f475ae63684100e20e307e34b5f0f1499c5387edaa85a58b612179e7a11f1"),
                "assets/grounds/textures/font/menu/v4_current_popup_language.png" to
                    (676L to "6b3efc49804deeb279b9ad2ac9a60054d22167786b7d5f99b8ca91265fea1fee"),
                "assets/grounds/textures/font/menu/v4_material_tab_square28.png" to
                    (574L to "344d1e9ea70a6eb3b00ae343293e864c673c417a0d0d119c321a06b0cb8010e6"),
                "assets/grounds/textures/font/menu/v4_material_tab_square28_selected.png" to
                    (605L to "bac5256cdfc659c6da3f9295149e4a0a402e4ce3d0b979b8854bf53b988831f5"),
                "assets/grounds/textures/font/menu/v4_navigation28_icon_alerts.png" to
                    (250L to "3b19f2d5c5d2f29b6bc656939a235183880f7222af9ec97bbd85e9a54c003dc5"),
                "assets/grounds/textures/font/menu/v4_navigation28_icon_chat.png" to
                    (172L to "21535c9aac9524b1b8dfbc831b0d49de60808f209a86340c7e7b9304a70294e2"),
                "assets/grounds/textures/font/menu/v4_navigation28_icon_gameplay.png" to
                    (239L to "bb29921d587b034aa60cc490c357dd2dd441ed34ef9fad3e00f4f35c5193eb31"),
                "assets/grounds/textures/font/menu/v4_navigation28_icon_general.png" to
                    (247L to "e9f76fb99296fad9b108eff1d2c07c7323807817f07aec7dbe888621d58ecd54"),
                "assets/grounds/textures/font/menu/v4_navigation28_icon_region.png" to
                    (240L to "45c1444c5cf8c3500703dc4a67bd369e03e9fedf4c3423ea2ca7b1a11f25284a"),
                "assets/grounds/textures/font/menu/v4_navigation28_icon_social.png" to
                    (525L to "27fde077bbeb1b5e88bbc233a680f10a000552761cd6c63ddf91e56cfb1a394b"),
                "assets/grounds/textures/font/menu/v4_popup_surface.png" to
                    (1095L to "f97f817eed659a416bb02a59dba4decffc5fe8408713271e101c407c9b024881"),
                "assets/grounds/textures/font/menu/v4_region_map_backdrop.png" to
                    (110L to "d957cdaa0d7978d31a18bd4d371438434c0b8237b5f2b4d3f23ce14023426bd9"),
                "assets/grounds/textures/font/menu/v4_region_map_backdrop_edge.png" to
                    (77L to "6126a0956c91ecdde6529943adab1158d9709a22d6def04b6993e61204de8377"),
                "assets/grounds/font/menu/art.json" to
                    (579_607L to
                        "1dc2899ea9399dd5c9d6237b9b2086102671bf4cee784eb4ac519188400d66a9"),
                "assets/grounds/font/menu/concept_header_0.json" to
                    (16_247L to "6ec62af7800a4beabd9a5f4725a121ad46be61e089c1cb42bc8551eaef223d07"),
                "assets/grounds/font/menu/concept_header_1.json" to
                    (16_247L to "c0c6fabccbe959cfd998e867d3c1599b36619474c22e56bf25cfe55c7dbc7d0b"),
                "assets/grounds/font/menu/concept_header_2.json" to
                    (16_246L to "f7a453c7c1474d31b87679f8a8ac86d2092724d339489cd9f8480e18c5e9d6a0"),
                "assets/grounds/font/menu/concept_header_3.json" to
                    (16_246L to "2a2f0f1d3d21ab7eafd630b76d9613df3df9431ed7ba544ce18643c970896755"),
                "assets/grounds/font/menu/concept_header_4.json" to
                    (16_246L to "2c224166b00c2832b29c099e0d3d4b5d45b3ff5548c2e3479cdbada52a68b1ac"),
                "assets/grounds/font/menu/concept_header_5.json" to
                    (16_246L to "936955f0756b7296754eaf69dff6e7c0720a87c1ef9fc2b68fa3f05d7b6239ad"),
                "assets/grounds/font/menu/concept_header_6.json" to
                    (16_246L to "748e3bb4c02505c7a1d34b81f060c9d39d1574929e5ea2abcecc3e8b8bc731a4"),
                "assets/grounds/font/menu/concept_header_7.json" to
                    (16_246L to "186774ae1e24da67e2b46a11a8317087049fe8f2bce31f04498ea592b4c4a577"),
                "assets/grounds/font/menu/concept_header_8.json" to
                    (16_248L to "dd91543bc0dafc8e077b04e9483158b1bd7d68e0a90e24a533e735e1a53ed39f"),
                "assets/grounds/font/menu/concept_hint_0.json" to
                    (16_245L to "ea03b1d96c6c1a0917b10ac6253e9553a437cc2f863a59f2141513085884843d"),
                "assets/grounds/font/menu/concept_hint_1.json" to
                    (16_244L to "adedc10605b81eb6689f0ceb81fecba6eb671c2cd2bc738b67f708d1a7260734"),
                "assets/grounds/font/menu/concept_hint_2.json" to
                    (16_244L to "4ea515b9f666c9786c1dc2eee5ea938c9d83a67603c84a095d288cf63314ff9d"),
                "assets/grounds/font/menu/concept_hint_3.json" to
                    (16_244L to "9a55150ee67e058de33802c77a107cc2271b64510d596218c9cc99f1cb511383"),
                "assets/grounds/font/menu/concept_hint_4.json" to
                    (16_244L to "aba26392add1661200395bca58d6a3daca268d9c038081ed6c371fb54c6756b5"),
                "assets/grounds/font/menu/concept_hint_5.json" to
                    (16_244L to "819901657b2c6221dfc9e7ad38ae03888573b25bd0bf2f7124e64460f9aea48c"),
                "assets/grounds/font/menu/concept_hint_6.json" to
                    (16_244L to "f71470816001896abb16a814312fea0a197e3d5cb8a8219e7079acdb60c74b84"),
                "assets/grounds/font/menu/concept_hint_7.json" to
                    (16_244L to "b838579d3041526243f6763b5b5be5b9fa7851e48be2aa293dbc1499112de833"),
                "assets/grounds/font/menu/concept_hint_8.json" to
                    (16_246L to "bbdbcfb20e60f515c90b00b5011daf71d7b1ac8e4f581afdb23087fe474910c6"),
                "assets/grounds/font/menu/concept_label_0.json" to
                    (16_245L to "dde525a286817b1b5f09cda5ee4eb000ea68d548e66710b342d9272c27a3260a"),
                "assets/grounds/font/menu/concept_label_1.json" to
                    (16_244L to "bd39274bff0bdc79a7effe0a06d7dd26d4b6a7c0363779b61536fd1c316119c3"),
                "assets/grounds/font/menu/concept_label_2.json" to
                    (16_244L to "416e8c764381e7829dfb339d816d03cbb647a63480e67aa6908a20459316fa2e"),
                "assets/grounds/font/menu/concept_label_3.json" to
                    (16_244L to "b7fde762a70c43716833421fe60cc9584aa928d56fc79ac3938c547454bd8dad"),
                "assets/grounds/font/menu/concept_label_4.json" to
                    (16_244L to "50dd6e5d5ad1776e6d64d3370165f94b844d86d55325b133984df70ceb9f7e3e"),
                "assets/grounds/font/menu/concept_label_5.json" to
                    (16_244L to "973bf7df1c8a8dc28a5ccb92d4c654fa9e43f19d59092527309bc4f9c3c7b9ff"),
                "assets/grounds/font/menu/concept_label_6.json" to
                    (16_244L to "ce8b99068c204d6c10f2f2f50d597685e78c80be39ad9fb4b77f2272035ae266"),
                "assets/grounds/font/menu/concept_label_7.json" to
                    (16_244L to "3f5eea7f3c051d876d07ce7847aafa79fa590066e23cdae8b334d88877700945"),
                "assets/grounds/font/menu/concept_label_8.json" to
                    (16_246L to "bb35f61dc007ca00a25daeadd06d20d2c09c51296f090af377176ff2ac9324ca"),
                "assets/grounds/font/menu/concept_section_0.json" to
                    (16_247L to "8b1277d34128501dbb8ddc172549381db1450d12c4cdf4687c4d71a3730807af"),
                "assets/grounds/font/menu/concept_section_1.json" to
                    (16_247L to "95ef893f9dd835ef004ce6976cb73b0a43e2bd7f89e96c051995847f71107a8d"),
                "assets/grounds/font/menu/concept_section_2.json" to
                    (16_246L to "8702412dbbb2ea9cd348156ea9662ee46edca518251475dca01972b3db62b9f3"),
                "assets/grounds/font/menu/concept_section_3.json" to
                    (16_246L to "d4a7236d3cb44a6aa68bb2ba4f4883591d57047ef889b3492dfe09fff902d024"),
                "assets/grounds/font/menu/concept_section_4.json" to
                    (16_246L to "a3223bd38fb00ef0b27320f08110adea913f9e00dca8c1e3450996c7161f6006"),
                "assets/grounds/font/menu/concept_section_5.json" to
                    (16_246L to "671715400d8a5404d4139d7fa2e8c79c6108cd7745166ff509511d68cab5ad6d"),
                "assets/grounds/font/menu/concept_section_6.json" to
                    (16_246L to "ee5bc5dd92a7e36226aaea3c8ef3d12a8f83be5db7e202698c2c8095eb78bb6c"),
                "assets/grounds/font/menu/concept_section_7.json" to
                    (16_246L to "3c1b957190c18a4c0d65673bc5876c6e677919323c002bf162c418570d7bb512"),
                "assets/grounds/font/menu/concept_section_8.json" to
                    (16_248L to "980fd15986bd7e945fcc775edb3fd3880f2345c061047f616ee7b370beb5db4a"),
                "assets/grounds/font/menu/modal_base_art_0.json" to
                    (443L to "0456c10fe8b563dee0bbc376b546b34e585d8335346be9b8116ba346088d6e01"),
                "assets/grounds/font/menu/modal_base_art_10.json" to
                    (122L to "156111cf7847b501176580f94b4999690b9b41e5e8128f3c45566ac41722da09"),
                "assets/grounds/font/menu/modal_base_art_108.json" to
                    (572L to "70d045ed4724b1db8e593bafec8d27c4ae22b50da4d9abcb12dd4d52ac6a5216"),
                "assets/grounds/font/menu/modal_base_art_117.json" to
                    (349L to "d81eb747c0152bea6987f682c9cd0329a652eaef8d074b2f880be0cf0b5cac36"),
                "assets/grounds/font/menu/modal_base_art_120.json" to
                    (131L to "cd6494484bd234e87c5a57672f456c9f360913c9632168467f87e5eeeb2abb08"),
                "assets/grounds/font/menu/modal_base_art_123.json" to
                    (363L to "a27b06eedfaed379b21e916cab85624e6a2aca7a3926d3a154ffef1c7f0b584b"),
                "assets/grounds/font/menu/modal_base_art_126.json" to
                    (349L to "7645aa9f52674a41e8738d1646d7b03af7bb2fdfd390661af6374cb58f92d317"),
                "assets/grounds/font/menu/modal_base_art_128.json" to
                    (125L to "3f0ab6e526fc28ad23b049b0af5438ecbfcefc40f77a73232f23b09dfb72f3bb"),
                "assets/grounds/font/menu/modal_base_art_135.json" to
                    (349L to "d7da495549d35c7d8ab426def713681513ebf2e1b0cfd9998adea2e3e7b37deb"),
                "assets/grounds/font/menu/modal_base_art_144.json" to
                    (349L to "7e80d6b51cbe4bd5723ba118f3f1666d85af8bd3e4491735d92c619167b700fd"),
                "assets/grounds/font/menu/modal_base_art_153.json" to
                    (349L to "adf8d82958a0aa61fd266d85743e2519eaaa82a1106248780f89a12745b0aa8b"),
                "assets/grounds/font/menu/modal_base_art_162.json" to
                    (471L to "91d6072ce929a566bd74fddadbc4b0365b3312927997cf93fa6b5009463d9c99"),
                "assets/grounds/font/menu/modal_base_art_18.json" to
                    (238L to "bd9cd68d6028e29b3ed2c59d76b2ec18795a5184780c535b9581e7623a359d6c"),
                "assets/grounds/font/menu/modal_base_art_27.json" to
                    (238L to "8d63b212a759cd38122688e93d6fe00f4779dfd3a81388e5902e2de726d4f16a"),
                "assets/grounds/font/menu/modal_base_art_36.json" to
                    (467L to "47e52ac465c578ac9dfd18db8190aa787bd3c3c6ebb59656038c66b20fe71dc0"),
                "assets/grounds/font/menu/modal_base_art_45.json" to
                    (238L to "85fec424fdf21ba32d90f5e887ae973e5eca74d4fb3b7c0f1f6444a04b029134"),
                "assets/grounds/font/menu/modal_base_art_47.json" to
                    (254L to "14d36d6878ae2b231acd7b24daa4fc78b50898ff1185a605a3b4b82b1c00fd9a"),
                "assets/grounds/font/menu/modal_base_art_51.json" to
                    (694L to "387046008ec3d46ec0580c9bd14fbe8417e5ab114e88f192056f994d6c7e0b92"),
                "assets/grounds/font/menu/modal_base_art_54.json" to
                    (238L to "eeb320e134a1fdae88245726f5637afcc43f5de135cf7fa8079bd3b725b6659f"),
                "assets/grounds/font/menu/modal_base_art_63.json" to
                    (238L to "bee2f57b1ee922680a8b738dedfd264dc767c5a86c5b8f14fe690f260b956fde"),
                "assets/grounds/font/menu/modal_base_art_72.json" to
                    (238L to "76d32162089fb48bab0099d0db04c949d2c2438f8d872f869a831d23ea072afa"),
                "assets/grounds/font/menu/modal_base_art_81.json" to
                    (238L to "1f7bb30c4c302f0f346c1c90891e0683a9031195a291645e34a88780eda4cd92"),
                "assets/grounds/font/menu/modal_base_art_9.json" to
                    (457L to "e788d4a39a89380f60dd2e3d6127048b97708f8c0d7ddf331f478a8d023fbdf4"),
                "assets/grounds/font/menu/modal_base_art_90.json" to
                    (238L to "f55e40115048cad63d0a331d0d3e7ffdc175929c4c1b14f3460b56cfe0472b99"),
                "assets/grounds/font/menu/modal_base_art_99.json" to
                    (238L to "7c014c5281b505a566f43fa7376d2863acc2998a114c279920bbb049f5178fa4"),
                "assets/grounds/font/menu/modal_base_header_13.json" to
                    (16_249L to "92da88509be0f1049a8c82fc98fb36bc1793891e9626b131913540af953fc86d"),
                "assets/grounds/font/menu/modal_base_hint_129.json" to
                    (16_253L to "d3580d3a3c6b5d4c83031f62f45b71946eea1697c9ffa538c01fd201bebe02c1"),
                "assets/grounds/font/menu/modal_base_hint_130.json" to
                    (16_253L to "8b389879c9b21de23cb2facfafd1825bb464eb1a587c84f44fa08f4cf6bc348e"),
                "assets/grounds/font/menu/modal_base_hint_133.json" to
                    (16_253L to "2527629c2b3c2f08c19ab00c4c7b3c2da992fbe0f327ccf964d1db222e0ae86a"),
                "assets/grounds/font/menu/modal_base_hint_134.json" to
                    (16_253L to "7db84af6a4e39fe6725d4172c0319b73c4c47e40f73b24bd17c09f428025e82e"),
                "assets/grounds/font/menu/modal_base_hint_135.json" to
                    (16_253L to "27d75f25c55fa2880be3a6876d28acc3272b8aa5fc10053a28b7cfd22859709e"),
                "assets/grounds/font/menu/modal_base_hint_138.json" to
                    (16_253L to "fe226ddd770a664d3d3964cd5f75a30d52c194f82130ed20374fa4dd36759104"),
                "assets/grounds/font/menu/modal_base_hint_139.json" to
                    (16_253L to "01e370d5b8190a7378d6d2857de335bcb1b22fa13a65a5be797ed227fba47986"),
                "assets/grounds/font/menu/modal_base_label_118.json" to
                    (16_253L to "aeceab548f7fd84bb3daa5669a23b635637cac71a044e5b177c2a685f5b02445"),
                "assets/grounds/font/menu/modal_base_label_119.json" to
                    (16_253L to "a12fc4b38cdb54f696de47e99b00ef47fea87eeb7bb1c3618f4bf12c5e80a09a"),
                "assets/grounds/font/menu/modal_base_label_122.json" to
                    (16_253L to "1465036a6bf9800dd2666e693ea0c5fe8ab71b2af1b6ac2e013086d647dff127"),
                "assets/grounds/font/menu/modal_base_label_123.json" to
                    (16_253L to "3a9f4a6a6aa3614ed4ad8719914464613e0c08fbd41874269208f2d52a7eb77d"),
                "assets/grounds/font/menu/modal_base_label_124.json" to
                    (16_253L to "a63ca29b853d4dfd080946208aa5239cdd96e2913ac28a77d1e404699ccff274"),
                "assets/grounds/font/menu/modal_base_section_89.json" to
                    (16_252L to "94b1ea8a1e3bec441797bc44cdb6c103eaedc2ce1a78bae5b63c1d4cbf882acf"),
                "assets/grounds/font/menu/modal_base_section_90.json" to
                    (16_252L to "ab92f3b06c91373da53d5a6a61afd058e00e510c39ac2b416c786985a9bbe5cb"),
                "assets/grounds/font/menu/modal_base_text_127.json" to
                    (16_252L to "8c193a86ace6bfd404348b3cf396180aed076edc792d02613005f6b8be910336"),
                "assets/grounds/font/menu/modal_base_text_128.json" to
                    (16_252L to "45ea673711c18f5e1d12703b01e2a1be3459508afdb0f01b598bb72d12cea370"),
                "assets/grounds/font/menu/space.json" to
                    (433L to "376ee38fb6e43bd2f193d221272ea5b2235018b1eff0a45c48c5db4e815d1d7a"),
                "assets/grounds/font/menu/text_0.json" to
                    (16_244L to "513a9830d3e501c2df942d6812216dbb6c98b2297f51ff84e599081e733b1e26"),
                "assets/grounds/font/menu/text_1.json" to
                    (16_243L to "fed55fd6a6c19c0327556d4923ba39bd4b604cddf060e39dad16e0a1de868cc8"),
                "assets/grounds/font/menu/text_2.json" to
                    (16_243L to "c613e2b95dadce54d5d1037f06f999819902a5eda75430a8e2842774d515744a"),
                "assets/grounds/font/menu/text_3.json" to
                    (16_243L to "16c3ca5afca1e73974a53cfbb8d9d040ebee4ce1de97b6eca18e6b83be860ba2"),
                "assets/grounds/font/menu/text_4.json" to
                    (16_243L to "bab2de90d115a12c913b84e77989ba3f0bfe1430c3f92ed8a9157fd1cee291ea"),
                "assets/grounds/font/menu/text_5.json" to
                    (16_243L to "fb047286617434ecac5fb3a54086249f615c2ffb9b26cf9daaa7fb9411af7012"),
                "assets/grounds/font/menu/text_6.json" to
                    (16_243L to "c0580a064621dd288d5fd4ed34dfa428d9038f5fa9291c47b493b7f121233bb5"),
                "assets/grounds/font/menu/text_7.json" to
                    (16_243L to "992a2c3c8aafc27c6a478df5bfd453bcfd99b4aa8d81f2567e46da0d94a6e1d6"),
                "assets/grounds/font/menu/text_8.json" to
                    (16_245L to "ef68e198654f53d962325a192e4aa4b4d3c57051e5bb60a5f7189c11a428c767"),
                "assets/grounds/font/menu/title.json" to
                    (16_247L to "a2f211b7b8224fd17a7d68dd0c2e186158f844f27bac83f1c24116a7042e20bc"),
                "assets/grounds/licenses/vanilla-settings-texture-provenance.json" to
                    (5_774L to "445a79423d26b218a71628f6cb29288d3e0b855a7c9982295eeac6f6bdd7b2ea"),
                "assets/grounds/textures/font/menu/arrow_left.png" to
                    (128L to "197849612738a0ce2f9e96f665ac22c0a757b22678f359f948d7f9e53c068a97"),
                "assets/grounds/textures/font/menu/arrow_right.png" to
                    (131L to "e89e9396dbd5d40192dd9e385f3d30f7357cb9932d829ec53ae84ae332389415"),
                "assets/grounds/textures/font/menu/card_af.png" to
                    (243L to "7ca0969dfe73de4fe80aa7f3d59bd86566ec0f330eb51568adc2d2df0ccf831f"),
                "assets/grounds/textures/font/menu/card_as.png" to
                    (337L to "0d52a979191e3224955cafb33cc26122922d239b0fd0f2ccca14ddfa030241b9"),
                "assets/grounds/textures/font/menu/card_eu.png" to
                    (357L to "ec8e5842ca124705b37fd3058554b7a6a36d4c94247df988e8734b36c80016b2"),
                "assets/grounds/textures/font/menu/card_na.png" to
                    (302L to "5dd184f865e9c70d6bd0ea62219c40a29e1420408e6d8e989f7bdaed79dcd458"),
                "assets/grounds/textures/font/menu/card_oc.png" to
                    (298L to "850978003e42e0566872dbf6ef2f7c0999b9950c18c15a23f40eb03f3f2b6b54"),
                "assets/grounds/textures/font/menu/card_sa.png" to
                    (213L to "bc793640443b0ec55f4ab1f765e832c44119cd6035204e4c0998d0c9a4e37446"),
                "assets/grounds/textures/font/menu/divider.png" to
                    (94L to "45cb340e1b031ede8d295e4f2ce4015ef7094ac28b7ef694d36d03c244cf8876"),
                "assets/grounds/textures/font/menu/hit_1.png" to
                    (73L to "d5be3a3ebb8695ea5be637929f38f875fd07926d5b79006fa6bd9884e60c8e56"),
                "assets/grounds/textures/font/menu/hit_128.png" to
                    (106L to "1f6753c42d4032a5ddc4cbd00eabad4227eba82f25515505877dab0658591030"),
                "assets/grounds/textures/font/menu/hit_16.png" to
                    (82L to "88f145d2abf6b9397999173941f154e6b8e07df121ff0d27ef227c181a2153e9"),
                "assets/grounds/textures/font/menu/hit_2.png" to
                    (75L to "469f4de97eb8a644185fa5798cfb77fd67810f5d387c30d62abce9595f6a8333"),
                "assets/grounds/textures/font/menu/hit_256.png" to
                    (112L to "7b7e1383c5df8190b6207869dea266983ba783681ec98c82ae9263e990acb45c"),
                "assets/grounds/textures/font/menu/hit_32.png" to
                    (87L to "1955ee969239908c59c5a2d94bb882b67d31fae7f19fd1620ae3e804cbb49e62"),
                "assets/grounds/textures/font/menu/hit_4.png" to
                    (75L to "4c46856d212d19c456a007df3c5a7ff8d96c7de720ed924f33cec805db6c35bf"),
                "assets/grounds/textures/font/menu/hit_64.png" to
                    (100L to "1d68d2246495c5d023d77627960f2bf1778bc6365c089aff93cf38b8526d7b5d"),
                "assets/grounds/textures/font/menu/hit_8.png" to
                    (79L to "99d24af41f65a9b552ec106494c39d8252442eb556c7f5bbf538f7c57db9378e"),
                "assets/grounds/textures/font/menu/icon_globe.png" to
                    (205L to "b7cd1a03f046ffba54f00909c71534c533516aa9fb465babba69dc6aa89fbabd"),
                "assets/grounds/textures/font/menu/icon_hand.png" to
                    (111L to "6c62fd61bffd86905c3495904c37241b98bcc0ee36dd77c92ff7627b1e3f39ad"),
                "assets/grounds/textures/font/menu/icon_signal.png" to
                    (157L to "1eb466558c2cd2b0ee51929abd6160f0ca63f64c6b52ed633af23f0abbcef0db"),
                "assets/grounds/textures/font/menu/map2_af.png" to
                    (468L to "09ae3b8c03084041f8943c41ccd173e466bde56121291ac521e0c530344da3ef"),
                "assets/grounds/textures/font/menu/map2_as.png" to
                    (1_244L to "d48aff6683609f93b2145bde2cb2e46773d318575bb0844a8073bcf4917e4376"),
                "assets/grounds/textures/font/menu/map2_as_picked.png" to
                    (1_244L to "2115b457c9e8e3f41dff55c00b4239a0bc9fd9cb48977940ed2ddfbc9131f5e9"),
                "assets/grounds/textures/font/menu/map2_eu.png" to
                    (599L to "eceef338db9228c97f82dc0a676038915e5105deae94b8f10df09199ee778d3e"),
                "assets/grounds/textures/font/menu/map2_eu_picked.png" to
                    (599L to "208c9b87d27a4626d1fa8c5e5d202fb53a1b99feba278a062f9adf5dcb361fc5"),
                "assets/grounds/textures/font/menu/map2_na.png" to
                    (1_120L to "b197322ee1463745b5b5e55c36c68e35d4e3a0b0ec827da4dec2211d804d91e7"),
                "assets/grounds/textures/font/menu/map2_na_picked.png" to
                    (1_120L to "3eff6b9f109ee4897c238450349af2b11bc05949db4ddbf7df5ab5839be5b183"),
                "assets/grounds/textures/font/menu/map2_oc.png" to
                    (395L to "2b706d442983b972d6a9d333611edcd16f8c3574235ffc58236a15530f544d3c"),
                "assets/grounds/textures/font/menu/map2_oc_picked.png" to
                    (395L to "60e4d1cc774e656c3b9e40aae357f20215d4f66a424ba1682ac1195ab411bc67"),
                "assets/grounds/textures/font/menu/map2_sa.png" to
                    (399L to "fa11f6c37e22857e78e93773b9b349b73ea7425b569c47300381a7525b6737e2"),
                "assets/grounds/textures/font/menu/map3_af.png" to
                    (520L to "13f87ebdc4add333df7cbeab960a2626d09494ffb6274a1ab936637aaf00cbcf"),
                "assets/grounds/textures/font/menu/map3_af_picked.png" to
                    (685L to "3b3a423862206cd080de51d7d16c774530ddcff84ef980e4ef947fd8de316303"),
                "assets/grounds/textures/font/menu/map3_as.png" to
                    (1_343L to "29f0e45d7e2d8a985fddf04fe599adb14c7a634c8ec48bd6c387e0ff6e6b80f1"),
                "assets/grounds/textures/font/menu/map3_as_picked.png" to
                    (1_820L to "f927c2e44a1f9276626cbf8a5ce988527956881033a6da0498ad918a9aeb82aa"),
                "assets/grounds/textures/font/menu/map3_eu.png" to
                    (651L to "84e76f79a43b052e571fc7bb73d481516ab1bc91ccba807483fe1609e97d47c8"),
                "assets/grounds/textures/font/menu/map3_eu_picked.png" to
                    (846L to "2f87894daf284022d26505a0da7827d1270bc0e870c1cb2b5fbe36cf4a719763"),
                "assets/grounds/textures/font/menu/map3_na.png" to
                    (1_220L to "b017c1918000e3e92e4de34959634e69f99bc2ff3efdcafddd75e4cd49f31e01"),
                "assets/grounds/textures/font/menu/map3_na_picked.png" to
                    (1_627L to "95a276de1f225a15bfb976b417a8a5f59a190d8bfa3f6d0c894232d1eebfc155"),
                "assets/grounds/textures/font/menu/map3_oc.png" to
                    (429L to "630c54660975e1c1c71e9e4974a7017cc5a288eae046fd2921cd44eb64943717"),
                "assets/grounds/textures/font/menu/map3_oc_picked.png" to
                    (593L to "69862c37ce001e16be508105844eb5d320e051047962d7c313501e7f8b1ae1ac"),
                "assets/grounds/textures/font/menu/map3_sa.png" to
                    (437L to "7ea0125a44adea449f3ef461ff63a815598cde0522452cf88f58cb27e17fdb5a"),
                "assets/grounds/textures/font/menu/map3_sa_picked.png" to
                    (563L to "56da1577570d293392f7fa6f46816f0aa77988af436812d61e37f9db3e871115"),
                "assets/grounds/textures/font/menu/map_af.png" to
                    (321L to "d301eeb129615f9fb6ef3bd1be936cfa5f01a66d539a1cdc5498d41f379cd29a"),
                "assets/grounds/textures/font/menu/map_as.png" to
                    (827L to "52b8935b10cab896175dc4e9b534410be4e1e593b37db9e100224e7fc79ac18b"),
                "assets/grounds/textures/font/menu/map_as_picked.png" to
                    (827L to "00ef35622d34c5c8e1c4a283bf9b08466442d1c2ff5cb84a29cc815cc101b650"),
                "assets/grounds/textures/font/menu/map_eu.png" to
                    (365L to "b156b091199e938a8232364163c3c6c36fcffbbd488c84096c7e4e86ce55a74d"),
                "assets/grounds/textures/font/menu/map_eu_picked.png" to
                    (365L to "1568a685e3b4a02b628ce36e97bf8dc0cb0f8622b0a35bd92085dad8cb385ccd"),
                "assets/grounds/textures/font/menu/map_na.png" to
                    (670L to "bf03a0f2418b5b966d262f6897a3f792eef2f6b4d9ff6f42bd5e35ae764baf6b"),
                "assets/grounds/textures/font/menu/map_na_picked.png" to
                    (670L to "2f81d49dbd2e3dfddac83f618f68feed8860c2fcbfba6d43b5a06936923cf55b"),
                "assets/grounds/textures/font/menu/map_oc.png" to
                    (262L to "69f44ab1be75c115573a93cc26d44ae649f2d139559e457c183bb6c75030ddeb"),
                "assets/grounds/textures/font/menu/map_oc_picked.png" to
                    (262L to "05cc8de6a4392d796e58d9f9cf46f740ab521a7dc5b5c6851aba1ba55119faa2"),
                "assets/grounds/textures/font/menu/map_sa.png" to
                    (266L to "4f3b95637701e453eb2e05b334a00bfd2a1f17a131bdbeb4f5ef7f100307d8c5"),
                "assets/grounds/textures/font/menu/map_sea.png" to
                    (348L to "38fb275453a1724d315966f2963bb6beefa6e425fd5ab2d44e1d4ea268de0cd5"),
                "assets/grounds/textures/font/menu/map_sea3_l.png" to
                    (2_281L to "fe233ff66f5f3b0bf42c9019fbbf2a99b909d1d4eee4d347fed082ab79efdb50"),
                "assets/grounds/textures/font/menu/map_sea3_r.png" to
                    (2_860L to "499a29a22e97059e84f6e0489fabc779f9071e35788b6628e4f5aaebfc2a7845"),
                "assets/grounds/textures/font/menu/map_sea_l.png" to
                    (438L to "fcb9ffb65e4332d9b688f72389424738f5a95bb398445b7dc9e7fd639d0b6a53"),
                "assets/grounds/textures/font/menu/map_sea_r.png" to
                    (441L to "f9d3ad43c342e60c0b7496bfbb8ae757a41983fbcaeab1444fb38f8a4393576d"),
                "assets/grounds/textures/font/menu/map_zone.png" to
                    (81L to "1d2da3bbcfc5868db44a3b8016075fba0158c0b2fc1eb945a27bd3211171ac12"),
                "assets/grounds/textures/font/menu/nav_button.png" to
                    (133L to "5bac550c855ad2677ae9bac6f24926fa0305ec6170cbfe0852ec43918f777f42"),
                "assets/grounds/textures/font/menu/nav_panel.png" to
                    (430L to "1a233e1ec812f194a0bbe3d951697a394557d7146d81e75c3cfa60985686ca47"),
                "assets/grounds/textures/font/menu/nav_panel_2.png" to
                    (502L to "eb6c40c763b40c424fb382a13b88b97d630d77d2188de271f4cae36a212872ab"),
                "assets/grounds/textures/font/menu/nav_panel_3.png" to
                    (514L to "4981898f5704406e607dc6a0571a282bd9b4db7e17aecd127df94994519bd212"),
                "assets/grounds/textures/font/menu/nav_selected.png" to
                    (139L to "caa178905b842d568fc0a9b3d38918b3fe7a0ff40d28f9c637b845cc7c002b7d"),
                "assets/grounds/textures/font/menu/panel.png" to
                    (407L to "0cd2c7f7a70a53701b6ce5e75ec6efe8fed7209701a5ffecd0a4363ba9f545db"),
                "assets/grounds/textures/font/menu/pill_1.png" to
                    (78L to "9e7cf515077d8847d485236cdd76d988625e74da8ddcbba550ecee5fefc56385"),
                "assets/grounds/textures/font/menu/pill_128.png" to
                    (122L to "b666e26fa1b77e86debda3a01c7c260def8a0e96b883aea64b60e96fa638912c"),
                "assets/grounds/textures/font/menu/pill_16.png" to
                    (90L to "51c1a79c13d1ce9c1282bf206515042bb3c471b195d8c10889430bca093ce164"),
                "assets/grounds/textures/font/menu/pill_2.png" to
                    (82L to "769d4f55ecd3d727caa57581648aaba0f388ece3eba7ee80a818e06dda4a8d07"),
                "assets/grounds/textures/font/menu/pill_32.png" to
                    (94L to "711db4d2b1803ecfc0d7898bf4afdbffb761f6d9fa3cc58d6617ab427862a765"),
                "assets/grounds/textures/font/menu/pill_4.png" to
                    (83L to "775b2ddb642312a3900cd9fa58a8a80c639006f4b5297e2cc5f141158d0e03a8"),
                "assets/grounds/textures/font/menu/pill_64.png" to
                    (113L to "2f28036b823590780689ee8e49562ab01f4d2d33691c3d2cc3b8c3bf8a4b494b"),
                "assets/grounds/textures/font/menu/pill_8.png" to
                    (87L to "1f318131d3147c4b72e32dad477582561a3927c129d8b86d056a60ea79271c97"),
                "assets/grounds/textures/font/menu/pill_l.png" to
                    (83L to "b225fc1a1c44bf1d2687c7a954fad81a9dd9107aff3c5a6e0851adcc970a1593"),
                "assets/grounds/textures/font/menu/pill_r.png" to
                    (83L to "2c73d3a21794734158c4ff5bf7d53cf7230102e6de115f044fea3b53295e08d6"),
                "assets/grounds/textures/font/menu/region_panel.png" to
                    (588L to "8e5825f5b397b92f7eaa1099104158d4b15bef043c32420a550b8a4728011675"),
                "assets/grounds/textures/font/menu/region_panel_l.png" to
                    (606L to "f5dc182d9d049992c5a87401dac73a4078f8dd3d9f09d6ec4f7349bb24052121"),
                "assets/grounds/textures/font/menu/region_panel_r.png" to
                    (608L to "2b71987127d825fc8a0fec62ff993a057c2b6ee429a3a9bd9c8fb2fa506b8673"),
                "assets/grounds/textures/font/menu/row.png" to
                    (147L to "e25804d9002924bd2bd1cdfdbb09993c098cfb769540af4bce5aab1effdabdd9"),
                "assets/grounds/textures/font/menu/row_tall_l.png" to
                    (162L to "7d779a3459663c93cf93f2af83fcec6eb094dc3e31d10b261e18fbcbcc924bc4"),
                "assets/grounds/textures/font/menu/row_tall_r.png" to
                    (165L to "8d359d9787a583b1e732a6e5296c264d439eec38f74ad9d037135eec1f102a70"),
                "assets/grounds/textures/font/menu/row_wide_l.png" to
                    (138L to "bb98a7bbd49a9fbbfba0cef18e13fff08fa61799eb500e460d6f8a8e72ef7c5a"),
                "assets/grounds/textures/font/menu/row_wide_r.png" to
                    (141L to "78dd9707f4a9a3bcfb7815bdff4bd7484f12dee1ba63e2bd65c6eb6269db123f"),
                "assets/grounds/textures/font/menu/settings_panel.png" to
                    (562L to "98e0568c2203b21a9e86cda8085b2c3be6767378a369d35b8a60aee1898ba983"),
                "assets/grounds/textures/font/menu/settings_panel_2.png" to
                    (640L to "a626782a8f6e625d965224505dbe893016609261cab62d7f84c776c381efc126"),
                "assets/grounds/textures/font/menu/tabs_content_3_l.png" to
                    (622L to "b2c7c94cca510d184ef7488b1411a2e1bff1935e2134c17bfea04ec36ea42f7c"),
                "assets/grounds/textures/font/menu/tabs_content_3_r.png" to
                    (624L to "9c07bf8537e3a4db84a765aaaee231c9554e1a8218b198e713f6d9611496c897"),
                "assets/grounds/textures/font/menu/tabs_content_panel.png" to
                    (562L to "98e0568c2203b21a9e86cda8085b2c3be6767378a369d35b8a60aee1898ba983"),
                "assets/grounds/textures/font/menu/toggle_off.png" to
                    (126L to "ede564a42b07d0670bdc3a29086cce9a436098cb0df39729c4c1163e292f5fab"),
                "assets/grounds/textures/font/menu/toggle_on.png" to
                    (129L to "00874ff90dd9484221fdf5fc739d50d76a6b7cb8eb075637d3ae644cdea0006c"),
                "assets/grounds/textures/font/menu/v4_aligned_close.png" to
                    (159L to "d4a26b4644b5961cd7d3bfd260276b46e0612bf5f00136f3454f28906ee83881"),
                "assets/grounds/textures/font/menu/v4_aligned_mode_automatic.png" to
                    (193L to "7cb1603cda66be62709ed9674895563349ab2b44a50acd63234a842f940b41e4"),
                "assets/grounds/textures/font/menu/v4_aligned_mode_manual.png" to
                    (193L to "b6ee424745388c3bbff212df4a890b98e49cca7a14f6f141daffa6413bdd2779"),
                "assets/grounds/textures/font/menu/v4_aligned_navigation.png" to
                    (99L to "392a1f275c0fb81534015a4501daa261dbd6234c109e7e323897e1acd993ee21"),
                "assets/grounds/textures/font/menu/v4_aligned_navigation_edge.png" to
                    (75L to "2dbb9dede169c734c924888944daa6f3ae5adcca8ded0156ddb65aabb63df16d"),
                "assets/grounds/textures/font/menu/v4_aligned_tab.png" to
                    (139L to "d8816c71df96303bcc397c83fa22ccc2a214082b51c3d8c57866aa583e4ddcb0"),
                "assets/grounds/textures/font/menu/v4_aligned_tab_selected.png" to
                    (141L to "9d186c34f099b77a342e7355e886fb7f75f2f5fddc62943e8fd080faf866989f"),
                "assets/grounds/textures/font/menu/v4_card.png" to
                    (80L to "61120ca7972bbc699bcfc6fd164b59fbf1ce11fdbb72030136b822d515bb9ca0"),
                "assets/grounds/textures/font/menu/v4_card_edge.png" to
                    (73L to "7b6f2e34f4fbe9a73bfac2a87cc3545cf20a07af1c3f263cc3377d50b69309bc"),
                "assets/grounds/textures/font/menu/v4_card_tall.png" to
                    (86L to "667dcb5cc6c3fe5f20ff5a0a31a3d2bb7cb08aa782c36d55da6d3574c86dcde2"),
                "assets/grounds/textures/font/menu/v4_card_tall_edge.png" to
                    (73L to "500712b751e3afe966d7fcdae64dc0e73c472672c2e41b717ce8752ce77b41b6"),
                "assets/grounds/textures/font/menu/v4_close.png" to
                    (159L to "d4a26b4644b5961cd7d3bfd260276b46e0612bf5f00136f3454f28906ee83881"),
                "assets/grounds/textures/font/menu/v4_compact_card.png" to
                    (88L to "f0e76ac9bac0481a5645ee2b778d73d2e3702d9ae47a3fac4dcc53482a0b5d31"),
                "assets/grounds/textures/font/menu/v4_compact_card_edge.png" to
                    (74L to "387b42214b244444c4528015d61ce2c3e046a12b8777811faf0f079791b73a39"),
                "assets/grounds/textures/font/menu/v4_compact_card_long.png" to
                    (92L to "536358887abd81fa8160fbf995637c225dc5b1b8943eb9f6dce70ca1428f9d6d"),
                "assets/grounds/textures/font/menu/v4_compact_card_long_edge.png" to
                    (74L to "40e722674961ea83897f8d66a0b6bbf21f3ca90ad7cf7ba173505231c629e14a"),
                "assets/grounds/textures/font/menu/v4_compact_frame_bottom.png" to
                    (93L to "4c267edabddafdd43dc387fcc2298151cc5312bc481c08c4e1d413a3dadc4203"),
                "assets/grounds/textures/font/menu/v4_compact_frame_fill.png" to
                    (88L to "f0e76ac9bac0481a5645ee2b778d73d2e3702d9ae47a3fac4dcc53482a0b5d31"),
                "assets/grounds/textures/font/menu/v4_compact_frame_fill_edge.png" to
                    (74L to "387b42214b244444c4528015d61ce2c3e046a12b8777811faf0f079791b73a39"),
                "assets/grounds/textures/font/menu/v4_compact_frame_left.png" to
                    (75L to "8be38ce972f6d72196c34584f6b8cac7deb28c39a2b9045ca14c093f92fe3ef2"),
                "assets/grounds/textures/font/menu/v4_compact_frame_right.png" to
                    (79L to "bbc7af59723d865c7086fdfe6fa8192971c9906ae64cd19bf0a89088855f5ecc"),
                "assets/grounds/textures/font/menu/v4_compact_frame_top.png" to
                    (86L to "1af701eb1d18f8b98871b6e3eec14a2ceb197de3b83877c0b165aa38694a0b4c"),
                "assets/grounds/textures/font/menu/v4_compact_language.png" to
                    (138L to "9e55b38bf3f44e11e01a26225a46bd0b26d5c402878591dd77b4d4555c95dc54"),
                "assets/grounds/textures/font/menu/v4_compact_tab.png" to
                    (129L to "fb7b490ae8f0ed4f408be7e0a8a98188493ceebb7e097f4ac55656e23aa46662"),
                "assets/grounds/textures/font/menu/v4_compact_tab_selected.png" to
                    (132L to "aa85c7dbc193c5ee094ff754e7a4e1a8af916416759214e31f0b977ca633f725"),
                "assets/grounds/textures/font/menu/v4_concept_card.png" to
                    (97L to "6de9a580e2a56c5931f9850e5f2ff67f0d9219a911280d61ddcbf9c16b0aaecd"),
                "assets/grounds/textures/font/menu/v4_concept_card_edge.png" to
                    (79L to "f0e2adeee32154c93253d1ac7247e363e0aaa91153bafdaba1dcc1024abe4606"),
                "assets/grounds/textures/font/menu/v4_concept_icon_alerts.png" to
                    (264L to "a9c80df81deffcd909f5278f7826d3f66f3a33c8488a4646d75edbe72306f1a6"),
                "assets/grounds/textures/font/menu/v4_concept_icon_auto_requeue.png" to
                    (245L to "bcb4fbc1563991c37c375dd635bf528b8f1a531391394b78580fe49da6bd349b"),
                "assets/grounds/textures/font/menu/v4_concept_icon_chat.png" to
                    (183L to "2787d0d1380847bb1a21aa59488ae9a14d634deeb9f8c9dd2f0d1eef047a0d53"),
                "assets/grounds/textures/font/menu/v4_concept_icon_chat_filter.png" to
                    (250L to "0958a904153138d4008a1dfcea26ef00a0156ece8347924d4a204118b6319a66"),
                "assets/grounds/textures/font/menu/v4_concept_icon_friend_alerts.png" to
                    (264L to "a9c80df81deffcd909f5278f7826d3f66f3a33c8488a4646d75edbe72306f1a6"),
                "assets/grounds/textures/font/menu/v4_concept_icon_friend_requests.png" to
                    (543L to "2b49ed1882c0d280d09fd88ea73aea7acd3377da31f6810eea9dee150b487e8c"),
                "assets/grounds/textures/font/menu/v4_concept_icon_gameplay.png" to
                    (251L to "7161cb7442c5b552151e24a3d416554576f998ed59f453dd11c08a21b751b761"),
                "assets/grounds/textures/font/menu/v4_concept_icon_general.png" to
                    (260L to "7bb3ced26ee6fc777b58c1afa2ae002ed14e9a8f974fa61b95d23c5faba7c2af"),
                "assets/grounds/textures/font/menu/v4_concept_icon_global_chat.png" to
                    (183L to "2787d0d1380847bb1a21aa59488ae9a14d634deeb9f8c9dd2f0d1eef047a0d53"),
                "assets/grounds/textures/font/menu/v4_concept_icon_language.png" to
                    (277L to "1b66c9919c1eecda180977481c8244c43415ed0ba3945106c276033d6e97fb0d"),
                "assets/grounds/textures/font/menu/v4_concept_icon_match_sound.png" to
                    (211L to "2de16dfec6ea1ada565e6add7015f2d812a2a9412f68b294a75a77d4b02f7033"),
                "assets/grounds/textures/font/menu/v4_concept_icon_mention_sound.png" to
                    (283L to "167b29ea6c77234c128d2fb95885709b4e004dc565389d9f082d75d33f9e1380"),
                "assets/grounds/textures/font/menu/v4_concept_icon_particles.png" to
                    (256L to "a3e6695a52ac7bf94c4e4bda91e3a8d9a6bee552f32c2a6f6326a9d9d2467a50"),
                "assets/grounds/textures/font/menu/v4_concept_icon_party_invites.png" to
                    (191L to "aa018b97a170c43ab59cb2873abe7c7bd3e05e3cdf907d22300d7576f2468272"),
                "assets/grounds/textures/font/menu/v4_concept_icon_party_voice.png" to
                    (260L to "4b48ef34db925e47cd36cd201f636a04f824da54af89da820f6220387eaae1ce"),
                "assets/grounds/textures/font/menu/v4_concept_icon_private_messages.png" to
                    (183L to "2787d0d1380847bb1a21aa59488ae9a14d634deeb9f8c9dd2f0d1eef047a0d53"),
                "assets/grounds/textures/font/menu/v4_concept_icon_region.png" to
                    (262L to "08377a75166c15f74953f18f2e75e6c19b11658e85ba811f23b6486d8d0a856b"),
                "assets/grounds/textures/font/menu/v4_concept_icon_region_preference.png" to
                    (262L to "08377a75166c15f74953f18f2e75e6c19b11658e85ba811f23b6486d8d0a856b"),
                "assets/grounds/textures/font/menu/v4_concept_icon_sidebar.png" to
                    (197L to "19deb7385bfc73f573e3c72dbc26b2a5845d00a6ee0d902ba46b22da6774811e"),
                "assets/grounds/textures/font/menu/v4_concept_icon_social.png" to
                    (543L to "2b49ed1882c0d280d09fd88ea73aea7acd3377da31f6810eea9dee150b487e8c"),
                "assets/grounds/textures/font/menu/v4_concept_icon_voice.png" to
                    (211L to "2de16dfec6ea1ada565e6add7015f2d812a2a9412f68b294a75a77d4b02f7033"),
                "assets/grounds/textures/font/menu/v4_concept_icon_voice_hints.png" to
                    (177L to "936a7feee700c8f7e8b9829bd72215899cb6fc0cbdfcbf754c806671904e2ebf"),
                "assets/grounds/textures/font/menu/v4_concept_language.png" to
                    (137L to "1e2aa513877e82322d430cdb8274eea77c23c2e768e44be8088a4aa7638a0f78"),
                "assets/grounds/textures/font/menu/v4_concept_language_wide.png" to
                    (145L to "2f460fb3f5cc2427a16b8c2dee56f439b50c45b42dff809e47d2d3ac8d636404"),
                "assets/grounds/textures/font/menu/v4_concept_language_wide_selected.png" to
                    (227L to "17f8feec7019109adc7559e2e9745c23253c86d0ae0ed3bdf42c29dad5e655b0"),
                "assets/grounds/textures/font/menu/v4_concept_map_backdrop.png" to
                    (111L to "556f848baa284826d03d918fa09dd431322ee323856cca484324436bf902399c"),
                "assets/grounds/textures/font/menu/v4_concept_map_backdrop_edge.png" to
                    (78L to "5b1e58e04fcb4c646aad50953f21c34179e36a939a12a0f95f56b6fb46d6e0a2"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_af_0.png" to
                    (2_285L to "67046cca239e0a61ec9459cd2f031f26e4333204140ced1919b14d0cbf131b87"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_af_1.png" to
                    (2_889L to "2c5c3ad3cf06a516ba9546b58325538643edb564f0ec145462bcda1e80f9d720"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_af_2.png" to
                    (2_659L to "2a2efe55969263acd563303292f577e839d9fe04ab5e9fa6cb2c2ac4c061f3ba"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_as_0.png" to
                    (2_285L to "67046cca239e0a61ec9459cd2f031f26e4333204140ced1919b14d0cbf131b87"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_as_1.png" to
                    (2_855L to "c8d1ab7977bd5211b492e4fd7be98b757b356a5593da32636c2651b38f7fb0b5"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_as_2.png" to
                    (2_721L to "d25ecb8009a960086afdd159591c46210f5a5e504641193732582596cd669c44"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_auto_0.png" to
                    (2_285L to "67046cca239e0a61ec9459cd2f031f26e4333204140ced1919b14d0cbf131b87"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_auto_1.png" to
                    (2_865L to "3a801ffc8e6ccdcd3fccf90294e4e164e8e5b8c6c72c5e39f9e8611705ca48ea"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_auto_2.png" to
                    (2_659L to "2a2efe55969263acd563303292f577e839d9fe04ab5e9fa6cb2c2ac4c061f3ba"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_eu_0.png" to
                    (2_285L to "67046cca239e0a61ec9459cd2f031f26e4333204140ced1919b14d0cbf131b87"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_eu_1.png" to
                    (2_900L to "3bf751a7e2cfebe712850b66a6764b662a102b40431174e41f0053b240c6a76d"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_eu_2.png" to
                    (2_655L to "ec0114459c4b11d680b9327e90c8ee89de5c7ce75b81b2d7bac1edb5de1ab698"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_na_0.png" to
                    (2_262L to "20384b190d0402be79c6e3018737ef22759ec1466d6b6d7f77b84b1150b5acae"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_na_1.png" to
                    (2_883L to "11dee050e4a5339c015482fbeb29fcac4072761250c17b3255b1c531c33ec573"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_na_2.png" to
                    (2_659L to "2a2efe55969263acd563303292f577e839d9fe04ab5e9fa6cb2c2ac4c061f3ba"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_oc_0.png" to
                    (2_285L to "67046cca239e0a61ec9459cd2f031f26e4333204140ced1919b14d0cbf131b87"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_oc_1.png" to
                    (2_865L to "3a801ffc8e6ccdcd3fccf90294e4e164e8e5b8c6c72c5e39f9e8611705ca48ea"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_oc_2.png" to
                    (2_714L to "54a61848c56a25a4a62b7121db887416ffd5c65719fb06383b553327fc55f021"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_sa_0.png" to
                    (2_313L to "7482ca1c33d92746af8bb469829f4fa69bee28f2b5ad0421a678094bbc4aa5be"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_sa_1.png" to
                    (2_876L to "0e9a381a7bf9f0d95eb8b6e89bca839e02641ff9112fc66860a52c43eb3b53ca"),
                "assets/grounds/textures/font/menu/v4_concept_map_de_sa_2.png" to
                    (2_659L to "2a2efe55969263acd563303292f577e839d9fe04ab5e9fa6cb2c2ac4c061f3ba"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_af_0.png" to
                    (2_279L to "f512e1b9be6b408884d33099fa831d8ba2d09605971f544e6751d8a861258056"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_af_1.png" to
                    (2_889L to "aac6240fc5af201fe34c77e4bd0fdc6ccddb11b129e1711a9bf32602f44bce77"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_af_2.png" to
                    (2_638L to "ab32a30fd1abd774bf8e79c8050e0a88963902cadc2679b20a2c32647b3e6eb1"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_as_0.png" to
                    (2_279L to "f512e1b9be6b408884d33099fa831d8ba2d09605971f544e6751d8a861258056"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_as_1.png" to
                    (2_856L to "c0115928272001f359aee5d57f38b599fc69345abbcb2d26fb2b201af4027540"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_as_2.png" to
                    (2_702L to "81e520a7ca7dedcdf11d6f759df44d1191012b258a36e9fd2c5e8bd8f8ef8829"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_auto_0.png" to
                    (2_279L to "f512e1b9be6b408884d33099fa831d8ba2d09605971f544e6751d8a861258056"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_auto_1.png" to
                    (2_860L to "7ab7444e7f8278e6f62accd431c0c4c27f18ec8149452173b0d971ebdb9224cd"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_auto_2.png" to
                    (2_638L to "ab32a30fd1abd774bf8e79c8050e0a88963902cadc2679b20a2c32647b3e6eb1"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_eu_0.png" to
                    (2_279L to "f512e1b9be6b408884d33099fa831d8ba2d09605971f544e6751d8a861258056"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_eu_1.png" to
                    (2_900L to "81103d46f1c14bf272481e6e27896d1ad36aaf21c710d70a081dd2a6a8bf2364"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_eu_2.png" to
                    (2_642L to "afa7df3de0f0f2fab2b5b312ce87e3a5c35f1c13ad41a3f75d64845671f62d9d"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_na_0.png" to
                    (2_256L to "644e75cb7d7d722de2c3b8a4b58e422bcb5eb8a7f42f7fa9bdea09dcaea3a05c"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_na_1.png" to
                    (2_882L to "b90c1a0cc245f40fb112ec6124bf844a3c37156d8db57e8f0eaf358a8be9fd49"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_na_2.png" to
                    (2_638L to "ab32a30fd1abd774bf8e79c8050e0a88963902cadc2679b20a2c32647b3e6eb1"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_oc_0.png" to
                    (2_279L to "f512e1b9be6b408884d33099fa831d8ba2d09605971f544e6751d8a861258056"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_oc_1.png" to
                    (2_860L to "7ab7444e7f8278e6f62accd431c0c4c27f18ec8149452173b0d971ebdb9224cd"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_oc_2.png" to
                    (2_694L to "a3b4b4a3b72caaff0cf4dc19bfc5d1a830f64551adb487d3ff704adb6f5b9f02"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_sa_0.png" to
                    (2_296L to "477f6561a3fa9ef480b95b746632353d0f7445ef9592916dc7c6ed2a67748fce"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_sa_1.png" to
                    (2_879L to "6c81fe461ad2b20c2f0cb3eda91a55edc4154c1569ae410f70cb00cc31e6ec91"),
                "assets/grounds/textures/font/menu/v4_concept_map_en_sa_2.png" to
                    (2_638L to "ab32a30fd1abd774bf8e79c8050e0a88963902cadc2679b20a2c32647b3e6eb1"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_af_0.png" to
                    (2_280L to "ce2d175affcedc0b96acdb9ade99b5ce4d9782b2a087829fc34b8c7c96914ecd"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_af_1.png" to
                    (2_891L to "013ff55b8054069d56a1167b8ae712a815ebed4a72d6ae8cf131882ce54793f9"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_af_2.png" to
                    (2_644L to "0d2f7b6924f7175a9f64399a6836a013e8502c5fe8ab007232869b8b4c3d6067"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_as_0.png" to
                    (2_280L to "ce2d175affcedc0b96acdb9ade99b5ce4d9782b2a087829fc34b8c7c96914ecd"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_as_1.png" to
                    (2_867L to "5b2b6617d1c4b403d6f55abf24de58d41c278f0b313b6696cfc543b29040f779"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_as_2.png" to
                    (2_711L to "d4fc15fdff5a332d27810ceebab1198a3b0c6fe168fc0fc4e48cb3f172651b3a"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_auto_0.png" to
                    (2_280L to "ce2d175affcedc0b96acdb9ade99b5ce4d9782b2a087829fc34b8c7c96914ecd"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_auto_1.png" to
                    (2_867L to "998c3a1c2ad5d4d181b749d74de063bc442f5bfe60bc62c3c35372d555be582d"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_auto_2.png" to
                    (2_644L to "0d2f7b6924f7175a9f64399a6836a013e8502c5fe8ab007232869b8b4c3d6067"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_eu_0.png" to
                    (2_280L to "ce2d175affcedc0b96acdb9ade99b5ce4d9782b2a087829fc34b8c7c96914ecd"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_eu_1.png" to
                    (2_905L to "d35c93790e06ff4c1c27323e73ea59a688ae567f30f96ae398c92fe0e0895990"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_eu_2.png" to
                    (2_648L to "336d54a87f148bf8fede9062c90a832e9d3ffff0945a11c0c7489fc8e0a408c2"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_na_0.png" to
                    (2_256L to "fbb572d766fd60e5ae17bb1a03543d3ee2327e05c120607657e263779815f8f3"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_na_1.png" to
                    (2_890L to "5759fb601305a94ecdfb33c5c918e42ac1f9aba45b7b4b9d10e6e3dd3bdf10f6"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_na_2.png" to
                    (2_644L to "0d2f7b6924f7175a9f64399a6836a013e8502c5fe8ab007232869b8b4c3d6067"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_oc_0.png" to
                    (2_280L to "ce2d175affcedc0b96acdb9ade99b5ce4d9782b2a087829fc34b8c7c96914ecd"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_oc_1.png" to
                    (2_867L to "998c3a1c2ad5d4d181b749d74de063bc442f5bfe60bc62c3c35372d555be582d"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_oc_2.png" to
                    (2_698L to "ae217510c398cfb7287f0be7d083adaa7313575fb2af8048c3dfdc7cf72f8c7e"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_sa_0.png" to
                    (2_306L to "afa0012937fbae1048eebc4aeb176d7ea827a367801078e34b8d9f88ef59e0be"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_sa_1.png" to
                    (2_879L to "9623c77907866ef017ef75f9e6a2b2797b566c23fafd9deac0fe54d9bf12969b"),
                "assets/grounds/textures/font/menu/v4_concept_map_es_sa_2.png" to
                    (2_644L to "0d2f7b6924f7175a9f64399a6836a013e8502c5fe8ab007232869b8b4c3d6067"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_af_0.png" to
                    (2_283L to "30f725033ac5729e7943ec832c658e608cd93c85a926f746173529ecf8862150"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_af_1.png" to
                    (2_900L to "bb5dec9f4521132e1ed5377538a95fdd94ba970323ea6e25c9ebfb82a2f85798"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_af_2.png" to
                    (2_646L to "b953aa4356bb0ae8a63ff7222d708a8968d4e393436a5bafee900fc898b3decd"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_as_0.png" to
                    (2_283L to "30f725033ac5729e7943ec832c658e608cd93c85a926f746173529ecf8862150"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_as_1.png" to
                    (2_873L to "395145b8078a41a01cf5fdbfa0e99f57a50c9a4e5f384e3e91d2079b0e2e925b"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_as_2.png" to
                    (2_706L to "0773f3df2108601867d7f117fe24663dc9bf7f8535dd6ccde82cbddabb85ad75"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_auto_0.png" to
                    (2_283L to "30f725033ac5729e7943ec832c658e608cd93c85a926f746173529ecf8862150"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_auto_1.png" to
                    (2_877L to "ff14db42574c7a28444f12a419b274d536216ab22814ae19f2ba9d1840a1e265"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_auto_2.png" to
                    (2_646L to "b953aa4356bb0ae8a63ff7222d708a8968d4e393436a5bafee900fc898b3decd"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_eu_0.png" to
                    (2_283L to "30f725033ac5729e7943ec832c658e608cd93c85a926f746173529ecf8862150"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_eu_1.png" to
                    (2_913L to "51613a4bfa592a092c580f40d76dfba392e8e8e38a65e168054a81de36521bac"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_eu_2.png" to
                    (2_649L to "de81d59af0e60882bf367cdf2d6fe467a6dbe0941cc7a95a69a60ff46cda1ae1"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_na_0.png" to
                    (2_253L to "6261429d8d2952467e82a01fb4d6836822e843363d3b49c151834cf11cb51418"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_na_1.png" to
                    (2_895L to "8d5536247a1e98de97e86385565c35d9a0a58d6dd5060056b8921a0736dc59b1"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_na_2.png" to
                    (2_646L to "b953aa4356bb0ae8a63ff7222d708a8968d4e393436a5bafee900fc898b3decd"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_oc_0.png" to
                    (2_283L to "30f725033ac5729e7943ec832c658e608cd93c85a926f746173529ecf8862150"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_oc_1.png" to
                    (2_877L to "ff14db42574c7a28444f12a419b274d536216ab22814ae19f2ba9d1840a1e265"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_oc_2.png" to
                    (2_702L to "ebaf5be4a076e7e26c81d64202007545bfd35c35fe957c75a341e27b2b211d86"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_sa_0.png" to
                    (2_308L to "8364b457288cb8d370c46b21672cfbd7d7f523f36d4afbe2e2b20ecb3fa75ed5"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_sa_1.png" to
                    (2_885L to "ecda933e793eba33a1c5791bda3bea86bc79dba64ad64efdf4bad674109f412d"),
                "assets/grounds/textures/font/menu/v4_concept_map_fr_sa_2.png" to
                    (2_646L to "b953aa4356bb0ae8a63ff7222d708a8968d4e393436a5bafee900fc898b3decd"),
                "assets/grounds/textures/font/menu/v4_concept_popup_body.png" to
                    (113L to "8b38ce758845c5ed53924a36901f07f26ea9f8db829b5b73ee2c394c3796f471"),
                "assets/grounds/textures/font/menu/v4_concept_popup_body_edge.png" to
                    (79L to "e73750ac09d60bca27de9deb6398b5b6ca73fdf77e19632d229e9ee64537fdcd"),
                "assets/grounds/textures/font/menu/v4_dim.png" to
                    (95L to "ecb29685fafc60c9143b569239984b389b32c1af1425856c8065d1770d056694"),
                "assets/grounds/textures/font/menu/v4_dim_edge.png" to
                    (73L to "bacdb87530186d004ec4fa6ce712d221c24d53124755626dad9eb04faaa7d93e"),
                "assets/grounds/textures/font/menu/v4_frame_bottom.png" to
                    (93L to "4c267edabddafdd43dc387fcc2298151cc5312bc481c08c4e1d413a3dadc4203"),
                "assets/grounds/textures/font/menu/v4_frame_bottom_edge.png" to
                    (80L to "fb5de049368414d36bd6961b0438d6cbfe175cca2806b9aa8d7f944aef126539"),
                "assets/grounds/textures/font/menu/v4_frame_fill.png" to
                    (80L to "61120ca7972bbc699bcfc6fd164b59fbf1ce11fdbb72030136b822d515bb9ca0"),
                "assets/grounds/textures/font/menu/v4_frame_fill_edge.png" to
                    (73L to "7b6f2e34f4fbe9a73bfac2a87cc3545cf20a07af1c3f263cc3377d50b69309bc"),
                "assets/grounds/textures/font/menu/v4_frame_fill_tall.png" to
                    (86L to "667dcb5cc6c3fe5f20ff5a0a31a3d2bb7cb08aa782c36d55da6d3574c86dcde2"),
                "assets/grounds/textures/font/menu/v4_frame_fill_tall_edge.png" to
                    (73L to "500712b751e3afe966d7fcdae64dc0e73c472672c2e41b717ce8752ce77b41b6"),
                "assets/grounds/textures/font/menu/v4_frame_left.png" to
                    (75L to "8be38ce972f6d72196c34584f6b8cac7deb28c39a2b9045ca14c093f92fe3ef2"),
                "assets/grounds/textures/font/menu/v4_frame_right.png" to
                    (79L to "bbc7af59723d865c7086fdfe6fa8192971c9906ae64cd19bf0a89088855f5ecc"),
                "assets/grounds/textures/font/menu/v4_frame_top.png" to
                    (86L to "1af701eb1d18f8b98871b6e3eec14a2ceb197de3b83877c0b165aa38694a0b4c"),
                "assets/grounds/textures/font/menu/v4_frame_top_edge.png" to
                    (80L to "25719dcee3294ff6eb17da2f99c8291ec8b098d2e243a8aefef0c641d7f670ac"),
                "assets/grounds/textures/font/menu/v4_header.png" to
                    (80L to "aaf1e10ab638fe663aa62b08282c9a71ed46b9d5e34cb26fe72225c59f9c778c"),
                "assets/grounds/textures/font/menu/v4_header_edge.png" to
                    (73L to "43e9ff3466ffa4f5c599e9473d9c460845e25d3c8f9d985de8ed369bd67cb707"),
                "assets/grounds/textures/font/menu/v4_header_tall.png" to
                    (85L to "30c12cc0748cc23180b6568e01a06de97b706bda55c844bb194c6c176189e8b3"),
                "assets/grounds/textures/font/menu/v4_header_tall_edge.png" to
                    (73L to "1d0c7f6c1fd03bac9dcf8fbb0060e816c59514e00c269766ff410bc8313f2751"),
                "assets/grounds/textures/font/menu/v4_icon_alerts.png" to
                    (222L to "d88320d109e733beea1c16d9a358bce5ead6fdd773eb5929bfbd67ebde22ace4"),
                "assets/grounds/textures/font/menu/v4_icon_auto_requeue.png" to
                    (207L to "b372eabb6f38565415e00d46e8687c7d1bff9ae92ea835d7f03403120731718c"),
                "assets/grounds/textures/font/menu/v4_icon_chat.png" to
                    (154L to "2636b1a1ec7c478c8054da8fea78c6ac60b4842428ae32bbfe44f0106e201e2a"),
                "assets/grounds/textures/font/menu/v4_icon_chat_filter.png" to
                    (206L to "5f69ae689c92e8af8adbb46cad966dc165c0248b1c2848a11199dd3bdb23b2df"),
                "assets/grounds/textures/font/menu/v4_icon_friend_alerts.png" to
                    (222L to "d88320d109e733beea1c16d9a358bce5ead6fdd773eb5929bfbd67ebde22ace4"),
                "assets/grounds/textures/font/menu/v4_icon_friend_requests.png" to
                    (485L to "46e5d4d6cc55326e43b3804cff94871a783f6162a89b2f7eb5b90a2d51073224"),
                "assets/grounds/textures/font/menu/v4_icon_gameplay.png" to
                    (210L to "47314b301d2897315ac0696728d793abbb585617b35e42b7786ffd1183681811"),
                "assets/grounds/textures/font/menu/v4_icon_general.png" to
                    (221L to "b00e229090b256281c8ffa6a5e4cc659ebe264cb5526820a3bf105d288fe1062"),
                "assets/grounds/textures/font/menu/v4_icon_global_chat.png" to
                    (154L to "2636b1a1ec7c478c8054da8fea78c6ac60b4842428ae32bbfe44f0106e201e2a"),
                "assets/grounds/textures/font/menu/v4_icon_language.png" to
                    (237L to "9d43723fa589549b9c2517bdaf81ac793f62406e5ba4d64916ecf3a120f8d12a"),
                "assets/grounds/textures/font/menu/v4_icon_match_sound.png" to
                    (162L to "a21ab9c98640ae79febe06a7f546ab7bb4e2cc46e3dd034d6910cc76a6cc1463"),
                "assets/grounds/textures/font/menu/v4_icon_mention_sound.png" to
                    (231L to "783846380f7cd954e0ad73832eb96e339e480eb85d15a7a19063e03787615e2e"),
                "assets/grounds/textures/font/menu/v4_icon_particles.png" to
                    (208L to "0a03f66667212f65108ab68446fa005f2427fe66a3b69e584b7b4bbd45fc3c25"),
                "assets/grounds/textures/font/menu/v4_icon_party_invites.png" to
                    (169L to "ada75e5483497e781a3d01bc7275409fc4f9527618393fc2a26bb93532ad674f"),
                "assets/grounds/textures/font/menu/v4_icon_party_voice.png" to
                    (222L to "32f2f0f5fa366d66b5d071d8c369a855c99668d047ae6ceddf674cc6ed6a6af6"),
                "assets/grounds/textures/font/menu/v4_icon_private_messages.png" to
                    (154L to "2636b1a1ec7c478c8054da8fea78c6ac60b4842428ae32bbfe44f0106e201e2a"),
                "assets/grounds/textures/font/menu/v4_icon_region.png" to
                    (218L to "669fa35facfbb928829df45cc25d0d5300b56f4b009ba9d975514db4fe83ae28"),
                "assets/grounds/textures/font/menu/v4_icon_region_preference.png" to
                    (218L to "669fa35facfbb928829df45cc25d0d5300b56f4b009ba9d975514db4fe83ae28"),
                "assets/grounds/textures/font/menu/v4_icon_sidebar.png" to
                    (160L to "a4b87647743fcec1a97d4c477f513b98e4685083bd7789ee5f2a7fdd83db2839"),
                "assets/grounds/textures/font/menu/v4_icon_social.png" to
                    (485L to "46e5d4d6cc55326e43b3804cff94871a783f6162a89b2f7eb5b90a2d51073224"),
                "assets/grounds/textures/font/menu/v4_icon_voice.png" to
                    (162L to "a21ab9c98640ae79febe06a7f546ab7bb4e2cc46e3dd034d6910cc76a6cc1463"),
                "assets/grounds/textures/font/menu/v4_icon_voice_hints.png" to
                    (162L to "a21ab9c98640ae79febe06a7f546ab7bb4e2cc46e3dd034d6910cc76a6cc1463"),
                "assets/grounds/textures/font/menu/v4_inventory_bottom_left.png" to
                    (101L to "941a1a1416ae0851e78ea1f6110038cea0eef71ba457e86b9b2e83482294826b"),
                "assets/grounds/textures/font/menu/v4_inventory_bottom_right.png" to
                    (105L to "f8997f3e586d0d0dc143c2f3e320643b03954292f5ce1b3d891fd0e516786efe"),
                "assets/grounds/textures/font/menu/v4_inventory_top_left.png" to
                    (93L to "f53befb243b7e79271db0daf530350cbc122406e8ded959bcc0af9a6b25bb9de"),
                "assets/grounds/textures/font/menu/v4_inventory_top_right.png" to
                    (102L to "502d8ca507e982aa625657cc8a2ec0a48c8dbbcbda8bab415eabbfb90074216e"),
                "assets/grounds/textures/font/menu/v4_language_chevron.png" to
                    (83L to "ba50b2df56c6b97e006d397a69730f3cab3352fa372b2cd1e24a477967009840"),
                "assets/grounds/textures/font/menu/v4_language_option.png" to
                    (138L to "9e55b38bf3f44e11e01a26225a46bd0b26d5c402878591dd77b4d4555c95dc54"),
                "assets/grounds/textures/font/menu/v4_language_selected.png" to
                    (216L to "021122f61c6c0bfd2acd723ab3132ae9e264f60daf2e1ad2b5686f923d4bc54b"),
                "assets/grounds/textures/font/menu/v4_language_wide.png" to
                    (145L to "f2dd69268432fc8f1a3648ffe99099d4a8742905fa8fc86605eeeee788308e1f"),
                "assets/grounds/textures/font/menu/v4_language_wide_selected.png" to
                    (225L to "e96086f3c1721fc140f4903b359c58c60dba57506479a9b268caa51387aae824"),
                "assets/grounds/textures/font/menu/v4_map_backdrop.png" to
                    (110L to "746324d50f5fc0296d1541928a63a9fceccb67d2d5f8f621493a2e8c382950dc"),
                "assets/grounds/textures/font/menu/v4_map_backdrop_edge.png" to
                    (77L to "f7a03a8a40a6a0c4cffea0d70338eaa0f84bf2fa319fae56cce79ebbcb7d2369"),
                "assets/grounds/textures/font/menu/v4_material_close.png" to
                    (400L to "5fcbd142ebb2a36d25f9511ceb39d93822a1f41a695fdde20df21d568ba3c21e"),
                "assets/grounds/textures/font/menu/v4_material_header.png" to
                    (185L to "8b7563d6a258f9be2df77da9ea9391c8664f7e4d30ae9b5718095cb85b9dee4e"),
                "assets/grounds/textures/font/menu/v4_material_header_edge.png" to
                    (103L to "15e2bc15d36536377a837ecb2371722954c4afb9ad5555630091fdd174df3c6d"),
                "assets/grounds/textures/font/menu/v4_material_language.png" to
                    (1_258L to "6c0ea981c7000725a654dacdc3c178a22e795e9d1a1dd2fe22d91f41b547ebb8"),
                "assets/grounds/textures/font/menu/v4_material_language_medium.png" to
                    (1_577L to "0de9a6271f73d56ff7001928e91d442dda9b622ca2e3d5003cb8dcc1dc05dad8"),
                "assets/grounds/textures/font/menu/v4_material_language_wide.png" to
                    (1_778L to "de08e25c06d0d91078c20c5c19c972d5623f6a117fd5a013a77a25428e4213be"),
                "assets/grounds/textures/font/menu/v4_material_mode_automatic.png" to
                    (2_206L to "9517b0b8ecf8976f4d97b7fe90bcfc06c97075da8da0486e6a0de4182a3f43a6"),
                "assets/grounds/textures/font/menu/v4_material_mode_manual.png" to
                    (2_214L to "92aed76e45fb328cd12e0886e86a3392f545bc0d5892e239057e7aabfcc622c2"),
                "assets/grounds/textures/font/menu/v4_material_popup_header.png" to
                    (185L to "7fb8e0f2ba8f4584f1c691c4b69b9af7e78434367a7ac1b00e6fd85797344f35"),
                "assets/grounds/textures/font/menu/v4_material_popup_header_edge.png" to
                    (103L to "5263325daf0b71f891b31dc6284b8c1ce35d3cd3e7947cf7bea7fc5d2390d6d1"),
                "assets/grounds/textures/font/menu/v4_material_popup_option.png" to
                    (2_249L to "f9f6939e09a794d21f5b98b3b05f12e1689bd73c9819a767bdc985e9f09a51e2"),
                "assets/grounds/textures/font/menu/v4_material_popup_selected.png" to
                    (2_301L to "ba010df45f7d66d6ddd1a7cebc06095a394e69e08b2d3c6dd936503f1eaf5db6"),
                "assets/grounds/textures/font/menu/v4_material_tab.png" to
                    (740L to "cf78ee39253fa5035e43c14cb37e154799beea43a3fb3044c84310e8dea9ea54"),
                "assets/grounds/textures/font/menu/v4_material_tab_selected.png" to
                    (767L to "e80a1700f4bd01716275ffdc6054cbc5379cf5f010f4ee0f58454f1dc25e3f0c"),
                "assets/grounds/textures/font/menu/v4_material_tab_short.png" to
                    (689L to "95283d8fe04156d582906b6002cc29e46cbefc85253013cd1d7703af24485244"),
                "assets/grounds/textures/font/menu/v4_material_tab_short_selected.png" to
                    (718L to "e8a0186f79ee0c6b878dce7209d56568768a71d4c162504ba899de9479ed9a74"),
                "assets/grounds/textures/font/menu/v4_material_tab_square32.png" to
                    (640L to "6c3f5af268f3b26966ef65243648fe90406d0df0a2d6db9fd621901121a886c9"),
                "assets/grounds/textures/font/menu/v4_material_tab_square32_selected.png" to
                    (651L to "5c4df17da89579d9865d82d167906f39d7ca0880462172fd621f5e792ca0a4d0"),
                "assets/grounds/textures/font/menu/v4_material_top.png" to
                    (144L to "c7a19e07c4d70da18a3693ec8eac564c0ce284eafe3e97afefebe38639a97aea"),
                "assets/grounds/textures/font/menu/v4_material_top_edge.png" to
                    (91L to "3edf9b6fb8117c3d2ffc8667eab7f128deab3f4d881ee2eca58ee37bbd55f512"),
                "assets/grounds/textures/font/menu/v4_material_top_left.png" to
                    (138L to "2ce5b7921966473e94f59f5d8546cd7607cc98532020b7b4aac9559e04c7b4b0"),
                "assets/grounds/textures/font/menu/v4_material_top_right.png" to
                    (146L to "87656903ec14fa9782eb3c501cb8e0bf9becf075c868f4909761ea0f701e5edd"),
                "assets/grounds/textures/font/menu/v4_mode_automatic.png" to
                    (159L to "16660b61694493262ecdbd5e475bd8f6532611295330aecb282eedbaaa0f1fe9"),
                "assets/grounds/textures/font/menu/v4_mode_check.png" to
                    (113L to "9e4860d45bdbad06a0113da2da9de06381bb330adab46c84d8459d0b47c08e0e"),
                "assets/grounds/textures/font/menu/v4_mode_manual.png" to
                    (159L to "834a453f615ecf0a9f0baba55d26615d51b930a59977f8569f2018a1b02944ba"),
                "assets/grounds/textures/font/menu/v4_padded_card_108.png" to
                    (111L to "4aa92d49d0fc6c607f3f01559a6c2c2d32d19f53b702f0310b2ca338666e0439"),
                "assets/grounds/textures/font/menu/v4_padded_card_108_edge.png" to
                    (81L to "36dc0ea315bfdd0ac22d46072330370afeb8444e4193862ab66f909ac9c0b0c1"),
                "assets/grounds/textures/font/menu/v4_padded_card_117.png" to
                    (112L to "86c0dcd9f206b2d09fbb0cb5fa9ab9ceec00342f12fb60d410222a782c2896a0"),
                "assets/grounds/textures/font/menu/v4_padded_card_117_edge.png" to
                    (82L to "3ca4e50b5ac8d69c3eb7ae76febd5ac57a231d1ef19df1f1b57f4be217763527"),
                "assets/grounds/textures/font/menu/v4_padded_card_126.png" to
                    (113L to "652fdd07cfce7513c26b5e2ba25697b9daa36fb98b4699727fd64bbf8b33d707"),
                "assets/grounds/textures/font/menu/v4_padded_card_126_edge.png" to
                    (82L to "d0d10852125b8ac451b5dc4b7cdc968e5d2715dc162b57b1d1716b744c0a31f1"),
                "assets/grounds/textures/font/menu/v4_padded_card_135.png" to
                    (116L to "fd56b48339048f5cef1732c3c4035d4df392ebddbe448a35628054573b5b8404"),
                "assets/grounds/textures/font/menu/v4_padded_card_135_edge.png" to
                    (82L to "8b10be74cb35d576b46e82932fad6662077914215ef7cca55bda8e00ccdeee3f"),
                "assets/grounds/textures/font/menu/v4_padded_card_144.png" to
                    (115L to "7ac2534994761f579bdaddf7b82c193c8a6c103884be3b46a729491c799028bf"),
                "assets/grounds/textures/font/menu/v4_padded_card_144_edge.png" to
                    (82L to "d32af94ed44f4ac35b80da90af2d666a8d36420bdd9cea3d8aa09b2aab5afc32"),
                "assets/grounds/textures/font/menu/v4_padded_card_153.png" to
                    (116L to "8519ff79c2e8053ef71132186361a1da316f4788410a10895140dcfde1c4009f"),
                "assets/grounds/textures/font/menu/v4_padded_card_153_edge.png" to
                    (82L to "56117fbe115bc83263d1aca3ba3e98ae26c976a4453fc85ea0f4943b6084029d"),
                "assets/grounds/textures/font/menu/v4_padded_card_162.png" to
                    (118L to "025c523656fb7d732e29e0da903da2050fa9752e833c3ae16980923b37f5bcc3"),
                "assets/grounds/textures/font/menu/v4_padded_card_162_edge.png" to
                    (83L to "a36fb44dc5f75362ebd7e75ba246f556fb847d0f5c2c6ffa52f8bc77b4ae1752"),
                "assets/grounds/textures/font/menu/v4_padded_card_171.png" to
                    (119L to "59d94a92d7c0063d4d559978b357256420886bbf4091abc5b6eb055debc4ff87"),
                "assets/grounds/textures/font/menu/v4_padded_card_171_edge.png" to
                    (84L to "c1cc5e8f5b2aba69702b466b2b27a0b8b1edefb447970be6db2e07eb911f3942"),
                "assets/grounds/textures/font/menu/v4_padded_card_180.png" to
                    (119L to "ac4a78485f0e72f4b41d5d5d23a4e783a6ecb75a5ce5fef66f632156376ba3f9"),
                "assets/grounds/textures/font/menu/v4_padded_card_180_edge.png" to
                    (84L to "b05584e1736a91bb2611dec492b562e7f348ac106de498f41f965c55cf51a2a9"),
                "assets/grounds/textures/font/menu/v4_padded_card_189.png" to
                    (121L to "4e5067c10da8ac9c93d0dd277c8f4c74796f20f72b02ec3a1ffd5fc393db85ea"),
                "assets/grounds/textures/font/menu/v4_padded_card_189_edge.png" to
                    (84L to "3a2b615bd1d396a6672c4db4dde2169f615afd0be6ab2058677db03af3f2ab5f"),
                "assets/grounds/textures/font/menu/v4_padded_card_198.png" to
                    (122L to "8b8a5a02c13e91d4ad7cd0e69ff957fe75b247cc29f932d54fb4ce497ed5c962"),
                "assets/grounds/textures/font/menu/v4_padded_card_198_edge.png" to
                    (84L to "e5b9db7396026f39d6d44039a5af8d5c4a3589cf3e0690ab3c68cb99f57b457b"),
                "assets/grounds/textures/font/menu/v4_padded_card_207.png" to
                    (122L to "ec4ea162a7c6538b885309f44fa5ab528b0631d2c86fb52aeed73fcfb17176a5"),
                "assets/grounds/textures/font/menu/v4_padded_card_207_edge.png" to
                    (84L to "d04b0e1d43f0190c026df36a4a912595980f7f7a2fed725b62ce7c887c229974"),
                "assets/grounds/textures/font/menu/v4_padded_card_216.png" to
                    (123L to "96b55d1e298d7beb48f5f3a070d95ae03cc1d32da66938b672a2c65d6a9050bd"),
                "assets/grounds/textures/font/menu/v4_padded_card_216_edge.png" to
                    (85L to "346a0085bf6f24f68ed9dc2644c106a9aba5f37c1dace48255a527381ed15d9f"),
                "assets/grounds/textures/font/menu/v4_padded_card_225.png" to
                    (125L to "e34aeac11e102301ab47889f83fc01600dddd1217e935d2b844d039c20e7a12b"),
                "assets/grounds/textures/font/menu/v4_padded_card_225_edge.png" to
                    (85L to "403ee6ed0e5a45812a599033f0911ddea373606aafd1b52f77ef61ca636ec92b"),
                "assets/grounds/textures/font/menu/v4_padded_card_234.png" to
                    (127L to "85daf8e7d69e668cac502a70e9b06f9487775fd5e547cb99f508190cdbb30160"),
                "assets/grounds/textures/font/menu/v4_padded_card_234_edge.png" to
                    (86L to "ba91c1fc6172abb2b518bf45668ae5db7a5378a1e9fce0040703b2e5cc3ad52e"),
                "assets/grounds/textures/font/menu/v4_padded_card_243.png" to
                    (127L to "8d2b31829b2e17d5df36fca2189d0b4c5c5e69d01138b4cd65603a63eece5106"),
                "assets/grounds/textures/font/menu/v4_padded_card_243_edge.png" to
                    (86L to "1ac806ad58d559d1f36d11afcd5718498cb86834d2c6de9b7b5d246d8c9a2358"),
                "assets/grounds/textures/font/menu/v4_padded_card_252.png" to
                    (128L to "da7949ed53ad2b1df8401446ef957c5b79cb2a955894e2836581eec1668b9be5"),
                "assets/grounds/textures/font/menu/v4_padded_card_252_edge.png" to
                    (86L to "eeb368d978c1f271bfc5fea2ac8256474d8e6e05fe97c25d653dd16967a37bde"),
                "assets/grounds/textures/font/menu/v4_padded_card_36.png" to
                    (97L to "6de9a580e2a56c5931f9850e5f2ff67f0d9219a911280d61ddcbf9c16b0aaecd"),
                "assets/grounds/textures/font/menu/v4_padded_card_36_edge.png" to
                    (79L to "f0e2adeee32154c93253d1ac7247e363e0aaa91153bafdaba1dcc1024abe4606"),
                "assets/grounds/textures/font/menu/v4_padded_card_45.png" to
                    (99L to "3f95ce3436050600a93b077ca329a168b4389abbcf8f64d22777958522973885"),
                "assets/grounds/textures/font/menu/v4_padded_card_45_edge.png" to
                    (79L to "77309ff1cc71531dbe9f655d35cda2a67215bc9339144069282da9b050eaabcf"),
                "assets/grounds/textures/font/menu/v4_padded_card_54.png" to
                    (101L to "85b7087e1312ad2596090ca9c616a19ec9b55554b8648f98eaab0104fe7719ad"),
                "assets/grounds/textures/font/menu/v4_padded_card_54_edge.png" to
                    (79L to "dd48670e7f64b74dd7f924c2c7b1d3775528da617520ba7b95520ac50f9ef7b5"),
                "assets/grounds/textures/font/menu/v4_padded_card_63.png" to
                    (105L to "9c98f9550d2959c7d8155f64fb4fa638a4dc836ae3e6d80512eaaf13604d68c4"),
                "assets/grounds/textures/font/menu/v4_padded_card_63_edge.png" to
                    (80L to "c85ed439cd1166a2de9df61fcc0f2950b7c063046d275e2ccbbefa3ad262e7d0"),
                "assets/grounds/textures/font/menu/v4_padded_card_72.png" to
                    (107L to "30b9c0a65ff24086cc5c47b382b092ce4c676a1a7de264e120301ccec9b442ac"),
                "assets/grounds/textures/font/menu/v4_padded_card_72_edge.png" to
                    (80L to "ffb4bc94beeb9ec805eb66cfa9bf7e90822919d05554c31b07394e3c2a1b4831"),
                "assets/grounds/textures/font/menu/v4_padded_card_81.png" to
                    (108L to "d7554d5e0bde70c2d145cd931ca5e3381a757e7f34b05bfd2c29ada010b6dbe3"),
                "assets/grounds/textures/font/menu/v4_padded_card_81_edge.png" to
                    (80L to "11f2124ff26b0cac584cbdaaf5b8ad7a73a9de547943bc2a505923a8aed96c27"),
                "assets/grounds/textures/font/menu/v4_padded_card_90.png" to
                    (109L to "f9e7c709f13f6178809fe0739603b3ad1f6202495f917ca5353f35b25921bae3"),
                "assets/grounds/textures/font/menu/v4_padded_card_90_edge.png" to
                    (81L to "efa35bd4496a420122d675512a3762722bd806aeeba459c6925998756de58c1a"),
                "assets/grounds/textures/font/menu/v4_padded_card_99.png" to
                    (111L to "1d050828911501232479f23ebb2b9bed2057833bcb54359329e292760b838489"),
                "assets/grounds/textures/font/menu/v4_padded_card_99_edge.png" to
                    (81L to "341adf6a0fb7d7449e1fb59565fbe83dc6e1042524881d1054c7bc9272478b4c"),
                "assets/grounds/textures/font/menu/v4_padded_card_band.png" to
                    (80L to "117fae28ead7f9c57a71c4dec44eaccf7416f553f0640bbc3bde6530ed2e9e07"),
                "assets/grounds/textures/font/menu/v4_padded_card_band_edge.png" to
                    (73L to "c1e17eeb97ad3c84c8bf4ae28784588a6a6baafde8bf674fb4b226328e984562"),
                "assets/grounds/textures/font/menu/v4_tab.png" to
                    (129L to "fb7b490ae8f0ed4f408be7e0a8a98188493ceebb7e097f4ac55656e23aa46662"),
                "assets/grounds/textures/font/menu/v4_tab_selected.png" to
                    (132L to "aa85c7dbc193c5ee094ff754e7a4e1a8af916416759214e31f0b977ca633f725"),
                "assets/grounds/textures/font/menu/v4_vanilla_toggle_off.png" to
                    (374L to "d06158b7b35b9f4d6857ed35b809ca33b843f2e49708343846c190ea84b4e2ad"),
                "assets/grounds/textures/font/menu/v4_vanilla_toggle_on.png" to
                    (387L to "b055108939a6b8c07c408ffa5ba53b24cf37aa15690baa938b8a8a37bb75459b"),
                "assets/minecraft/shaders/core/gui.fsh" to
                    (2_764L to "1506b3752a3cfb99e02cf3c6c5e349d5dca70e09d2ea97fe8db1eca3f201522f"),
                "assets/minecraft/shaders/core/gui.vsh" to
                    (3_927L to "be1cacd587abd7e2bb3dccefc9fbdb484cc83300079958bffbd0215bd05086c8"),
            )
    }
}
