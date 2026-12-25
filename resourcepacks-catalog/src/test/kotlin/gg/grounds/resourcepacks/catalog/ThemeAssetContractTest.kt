package gg.grounds.resourcepacks.catalog

import gg.grounds.gui.pack.toPackContribution
import gg.grounds.resourcepack.api.RenderingCapability
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.Comparator
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

class ThemeAssetContractTest {
    private val platformArt: Path = projectRoot().resolve("art/platform")

    @Test
    fun `theme art has the required dimensions alpha and native icon palette`() {
        validatePlatformArt(platformArt)
        assertImage("panels/menu.png", 176, 168, hasOpaquePixel = true)
        assertImage("icons/close.png", 16, 16, hasOpaquePixel = true)
        assertImage("icons/back.png", 16, 16, hasOpaquePixel = true)
        assertImage("icons/next.png", 16, 16, hasOpaquePixel = true)
        assertImage("icons/blank.png", 16, 16, hasOpaquePixel = false)
        assertImage("tooltips/default_bg.png", 24, 24, hasOpaquePixel = true)
        assertImage("tooltips/default_frame.png", 24, 24, hasOpaquePixel = true)
        assertImage("frames/hover.png", 56, 56, hasOpaquePixel = true)

        listOf("friends", "party", "match", "story").forEach { badge ->
            assertImage("chat/system-badges/$badge.png", 16, 16, hasOpaquePixel = true)
        }

        listOf("close", "back", "next").forEach { icon ->
            val image = readImage("icons/$icon.png")
            val palette = image.pixels().filter { it ushr 24 != 0 }.toSet()
            assertTrue(palette.size in 2..3, "$icon palette: $palette")
            assertTrue(palette.all { it in NATIVE_ICON_PALETTE }, "$icon palette: $palette")
        }
        assertTrue(
            readImage("icons/blank.png").pixels().all { it == 0 },
            "blank icon must be fully transparent",
        )
    }

    @Test
    fun `native settings adaptations match their exact source and image pins`() {
        val originsPath = platformArt.resolve("ASSET_ORIGINS.json")
        val origins = Files.readString(originsPath)
        assertEquals(EXPECTED_ORIGINS_SHA256, sha256(originsPath))
        val nativeSection = origins.substringAfter("\"nativeMinecraftAdaptations\": {")
        val provenancePath =
            projectRoot()
                .resolve(
                    "resourcepacks-product/src/main/resources/gg/grounds/resourcepacks/product/menu-pack/assets/grounds/licenses/vanilla-settings-texture-provenance.json"
                )
        assertEquals(EXPECTED_PROVENANCE_SHA256, sha256(provenancePath))
        assertTrue(nativeSection.contains(sha256(provenancePath)))

        val outputPattern =
            Regex(
                """\"(v4_[^\"]+\.png)\"\s*:\s*\{\s*\"sha256\"\s*:\s*\"([a-f0-9]{64})\"\s*,\s*\"width\"\s*:\s*(\d+)\s*,\s*\"height\"\s*:\s*(\d+)\s*,\s*\"paletteSha256\"\s*:\s*\"([a-f0-9]{64})\""""
            )
        val outputs =
            outputPattern.findAll(nativeSection).associate { match ->
                match.groupValues[1] to
                    NativeOutput(
                        match.groupValues[2],
                        match.groupValues[3].toInt(),
                        match.groupValues[4].toInt(),
                        match.groupValues[5],
                    )
            }
        assertEquals(NATIVE_SETTINGS_OUTPUTS, outputs.keys)
        outputs.forEach { (name, expected) ->
            val path = "menu/$name"
            val image = readImage(path)
            assertEquals(expected.width, image.width, "$path width")
            assertEquals(expected.height, image.height, "$path height")
            assertEquals(expected.sha256, sha256(platformArt.resolve(path)), "$path PNG hash")
            assertEquals(expected.paletteSha256, paletteSha256(image), "$path RGBA palette")
        }
    }

    @Test
    fun `nonblank art has no hidden transparent RGB payload`() {
        // Approved original brand sources are copied byte-for-byte, including transparent RGB.
        // The generated font atlas sanitizes transparent texels; source hashes stay pinned.
        ART_FILES.filterNot {
                it == "icons/blank.png" ||
                    it == "chat/logo.png" ||
                    it == "sidebar/wordmark-source.png"
            }
            .forEach { path ->
                readImage(path).pixels().forEach { pixel ->
                    assertTrue(
                        pixel ushr 24 != 0 || pixel == 0,
                        "$path has hidden RGB in a transparent pixel",
                    )
                }
            }
    }

    @Test
    fun `platform art rejects an unlisted regular file`() {
        val copiedArt = copyPlatformArt()
        try {
            Files.writeString(copiedArt.resolve("unlisted.txt"), "not an asset")

            assertFails { validatePlatformArt(copiedArt) }
        } finally {
            deleteTree(copiedArt)
        }
    }

    @Test
    fun `platform art rejects unexpected directories`() {
        val copiedArt = copyPlatformArt()
        try {
            Files.createDirectories(copiedArt.resolve("unlisted/nested"))

            assertFails { validatePlatformArt(copiedArt) }
        } finally {
            deleteTree(copiedArt)
        }
    }

    @Test
    fun `platform art rejects symbolic links without following them`() {
        val copiedArt = copyPlatformArt()
        try {
            Files.createSymbolicLink(
                copiedArt.resolve("linked.png"),
                copiedArt.resolve("icons/blank.png"),
            )

            assertFails { validatePlatformArt(copiedArt) }
        } finally {
            deleteTree(copiedArt)
        }
    }

    @Test
    fun `approved example files match their pinned origins when checkout is available`() {
        assertEquals(EXPECTED_ORIGINS_SHA256, sha256(platformArt.resolve("ASSET_ORIGINS.json")))

        APPROVED_ORIGINS.forEach { (destination, origin) ->
            val destinationFile = platformArt.resolve(destination)
            assertEquals(origin.sha256, sha256(destinationFile), destination)
            exampleArtRootOrNull()?.resolve(origin.source)?.let { sourceFile ->
                assertTrue(Files.isRegularFile(sourceFile), "Missing approved source $sourceFile")
                assertContentEquals(
                    Files.readAllBytes(sourceFile),
                    Files.readAllBytes(destinationFile),
                    destination,
                )
            }
        }
        exampleArtRootOrNull()?.let(::assertNoUnlistedExampleCopy)
    }

    @Test
    fun `tab logo fits the 256 px font atlas`() {
        val image = readImage("tab/logo.png")
        assertTrue(image.width in 1..256, "width=${image.width}")
        assertTrue(image.height in 1..256, "height=${image.height}")
        assertTrue(image.width > image.height, "wordmark should stay wider than it is tall")
        assertTrue(image.pixels().any { it ushr 24 != 0 })
    }

    @Test
    fun `chat logo is the approved colorful square source`() {
        val image = readImage("chat/logo.png")
        assertEquals(128, image.width)
        assertEquals(128, image.height)
        assertTrue(image.pixels().any { it ushr 24 == 0 })
        assertTrue(image.pixels().any { it ushr 24 != 0 })
        assertEquals(
            "319a3bacb127ab5047b0373f86dff54934140b97192fb9d5552209be3fea210a",
            sha256(platformArt.resolve("chat/logo.png")),
        )
    }

    @Test
    fun `sidebar wordmark retains the approved high resolution original`() {
        assertImage("sidebar/wordmark-source.png", 3840, 2160, hasOpaquePixel = true)
        assertEquals(
            "8c355d4adf2295259242b22264f8b47ccb01e14972b5892fa01f31219ca3fafb",
            sha256(platformArt.resolve("sidebar/wordmark-source.png")),
        )
    }

    @Test
    fun `tab badge slices are 8 px tall and fully opaque`() {
        assertImage("tab/badge_left.png", 3, 8, hasOpaquePixel = true)
        assertImage("tab/badge_middle.png", 1, 8, hasOpaquePixel = true)
        assertImage("tab/badge_right.png", 3, 8, hasOpaquePixel = true)
        listOf("tab/badge_left.png", "tab/badge_middle.png", "tab/badge_right.png").forEach { path
            ->
            assertTrue(readImage(path).pixels().all { it ushr 24 == 0xFF }, path)
        }
    }

    @Test
    fun `theme materializes with precisely its hover shader capability`() {
        val contribution = GroundsGuiTheme.theme.toPackContribution(platformArt)

        assertEquals(
            setOf(RenderingCapability("grounds:text-marker-shader", 1)),
            contribution.provides,
        )
    }

    private fun assertImage(path: String, width: Int, height: Int, hasOpaquePixel: Boolean) {
        val image = readImage(path)
        assertEquals(width, image.width, path)
        assertEquals(height, image.height, path)
        assertEquals(hasOpaquePixel, image.pixels().any { it ushr 24 != 0 }, path)
    }

    private fun readImage(path: String): BufferedImage =
        requireNotNull(ImageIO.read(platformArt.resolve(path).toFile())) {
            "Unreadable image: $path"
        }

    private fun validatePlatformArt(art: Path) {
        val normalizedRoot = art.toAbsolutePath().normalize()
        require(Files.isDirectory(normalizedRoot)) {
            "Platform art root is not a directory: $normalizedRoot"
        }
        val actualFiles = linkedSetOf<String>()
        val actualDirectories = linkedSetOf<String>()

        Files.walk(normalizedRoot).use { paths ->
            paths.forEach { path ->
                if (path == normalizedRoot) return@forEach
                val relative = safeRelativePath(normalizedRoot, path)
                when {
                    Files.isSymbolicLink(path) ->
                        error("Platform art must not contain symbolic links: $relative")
                    Files.isDirectory(path) -> actualDirectories += relative
                    Files.isRegularFile(path) -> actualFiles += relative
                    else -> error("Platform art contains a non-regular file: $relative")
                }
            }
        }

        require(EXPECTED_PLATFORM_DIRECTORIES == actualDirectories) {
            "Unexpected platform art directories: expected $EXPECTED_PLATFORM_DIRECTORIES, got $actualDirectories"
        }
        require(EXPECTED_PLATFORM_FILES == actualFiles) {
            "Unexpected platform art files: expected $EXPECTED_PLATFORM_FILES, got $actualFiles"
        }
    }

    private fun safeRelativePath(root: Path, path: Path): String {
        val relative = root.relativize(path.toAbsolutePath().normalize()).normalize()
        require(!relative.isAbsolute && !relative.startsWith("..")) {
            "Unsafe platform art path: $path"
        }
        return relative.joinToString("/") { it.toString() }
    }

    private fun assertNoUnlistedExampleCopy(exampleArt: Path) {
        val exampleHashes =
            Files.walk(exampleArt).use { paths ->
                paths.filter(Files::isRegularFile).toList().associateBy(::sha256)
            }
        actualPlatformFiles().forEach { destination ->
            val approved = APPROVED_ORIGINS[destination]
            val matchingExample = exampleHashes[sha256(platformArt.resolve(destination))]
            require(
                matchingExample == null ||
                    approved?.sha256 == sha256(platformArt.resolve(destination))
            ) {
                "Unlisted library-gui Example asset copied to $destination from $matchingExample"
            }
        }
    }

    private fun actualPlatformFiles(): Set<String> {
        validatePlatformArt(platformArt)
        return EXPECTED_PLATFORM_FILES - setOf("ASSET_ORIGINS.json", "LICENSE")
    }

    private fun copyPlatformArt(): Path {
        val copy = Files.createTempDirectory("grounds-platform-art-")
        Files.walk(platformArt).use { paths ->
            paths.forEach { source ->
                val destination = copy.resolve(platformArt.relativize(source).toString())
                if (Files.isDirectory(source)) Files.createDirectories(destination)
                else Files.copy(source, destination)
            }
        }
        return copy
    }

    private fun deleteTree(path: Path) {
        Files.walk(path).use { paths ->
            paths.sorted(Comparator.reverseOrder()).forEach(Files::delete)
        }
    }

    private fun BufferedImage.pixels(): Sequence<Int> = sequence {
        for (y in 0 until height) for (x in 0 until width) yield(getRGB(x, y))
    }

    private fun sha256(path: Path): String =
        MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)).joinToString("") {
            "%02x".format(it)
        }

    private fun projectRoot(): Path =
        generateSequence(Path.of(System.getProperty("user.dir")).toAbsolutePath()) { it.parent }
            .first { Files.isRegularFile(it.resolve("settings.gradle.kts")) }

    private fun paletteSha256(image: BufferedImage): String {
        val rgbaPalette =
            image
                .pixels()
                .map { pixel ->
                    ((pixel ushr 16 and 0xff) shl 24) or
                        ((pixel ushr 8 and 0xff) shl 16) or
                        ((pixel and 0xff) shl 8) or
                        (pixel ushr 24 and 0xff)
                }
                .toSet()
                .sortedBy { it.toLong() and 0xffff_ffffL }
        val bytes =
            rgbaPalette
                .flatMap { rgba ->
                    listOf(rgba ushr 24, rgba ushr 16 and 0xff, rgba ushr 8 and 0xff, rgba and 0xff)
                }
                .map { it.toByte() }
                .toByteArray()
        return MessageDigest.getInstance("SHA-256").digest(bytes).toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun exampleArtRootOrNull(): Path? {
        val checkout =
            projectRoot().resolveSibling("library-gui").resolve("examples/theme-demo/art")
        return checkout.takeIf(Files::isDirectory)
    }

    private data class Origin(val source: String, val sha256: String)

    private companion object {
        val NATIVE_ICON_PALETTE = setOf(0xff202020.toInt(), 0xffc8c8c8.toInt(), 0xff7a7a7a.toInt())
        val ART_FILES =
            listOf(
                "welcome/logo.png",
                "panels/menu.png",
                "icons/close.png",
                "icons/back.png",
                "icons/next.png",
                "icons/blank.png",
                "tooltips/default_bg.png",
                "tooltips/default_frame.png",
                "frames/hover.png",
                "tab/logo.png",
                "tab/badge_left.png",
                "tab/badge_middle.png",
                "tab/badge_right.png",
                "chat/logo.png",
                "chat/system-badges/friends.png",
                "chat/system-badges/party.png",
                "chat/system-badges/match.png",
                "chat/system-badges/story.png",
                "sidebar/wordmark-source.png",
                "menu/compass_badge_0.png",
                "menu/compass_badge_1.png",
                "menu/compass_battlegrounds_detail_left.png",
                "menu/compass_battlegrounds_detail_right.png",
                "menu/compass_battlegrounds_featured.png",
                "menu/compass_battlegrounds_small.png",
                "menu/compass_battlegrounds_wide_left.png",
                "menu/compass_battlegrounds_wide_right.png",
                "menu/compass_bedwars_detail_left.png",
                "menu/compass_bedwars_detail_right.png",
                "menu/hub_source_bedwars.png",
                "menu/hub_source_city.png",
                "menu/hub_source_duel.png",
                "menu/hub_source_getdown.png",
                "menu/hub_source_survivalgames.png",
                "menu/hub_source_worlds.png",
                "menu/compass_bedwars_featured.png",
                "menu/compass_bedwars_small.png",
                "menu/compass_bedwars_wide_left.png",
                "menu/compass_bedwars_wide_right.png",
                "menu/compass_duel_detail_left.png",
                "menu/compass_duel_detail_right.png",
                "menu/compass_duel_featured.png",
                "menu/compass_duel_small.png",
                "menu/compass_duel_wide_left.png",
                "menu/compass_duel_wide_right.png",
                "menu/compass_fallback_detail_left.png",
                "menu/compass_fallback_detail_right.png",
                "menu/compass_fallback_featured.png",
                "menu/compass_fallback_small.png",
                "menu/compass_fallback_wide_left.png",
                "menu/compass_fallback_wide_right.png",
                "menu/compass_kit_0.png",
                "menu/compass_kit_1.png",
                "menu/compass_kit_2.png",
                "menu/compass_kit_3.png",
                "menu/compass_kit_4.png",
                "menu/compass_kit_5.png",
                "menu/compass_kit_6.png",
                "menu/compass_kit_7.png",
                "menu/compass_kit_8.png",
                "menu/compass_kit_long.png",
                "menu/compass_choice_duel_0.png",
                "menu/compass_choice_duel_1.png",
                "menu/compass_choice_bedwars_0.png",
                "menu/compass_choice_bedwars_1.png",
                "menu/compass_choice_getdown_0.png",
                "menu/compass_choice_getdown_1.png",
                "menu/compass_choice_keystone_0.png",
                "menu/compass_choice_keystone_1.png",
                "menu/compass_choice_survivalgames_0.png",
                "menu/compass_choice_survivalgames_1.png",
                "menu/compass_fill.png",
                "menu/compass_getdown_detail_left.png",
                "menu/compass_getdown_detail_right.png",
                "menu/compass_getdown_featured.png",
                "menu/compass_getdown_small.png",
                "menu/compass_getdown_wide_left.png",
                "menu/compass_getdown_wide_right.png",
                "menu/compass_goal_183.png",
                "menu/compass_goal_186.png",
                "menu/compass_keystone_detail_left.png",
                "menu/compass_keystone_detail_right.png",
                "menu/compass_keystone_featured.png",
                "menu/compass_keystone_small.png",
                "menu/compass_keystone_wide_left.png",
                "menu/compass_keystone_wide_right.png",
                "menu/compass_survivalgames_detail_left.png",
                "menu/compass_survivalgames_detail_right.png",
                "menu/compass_survivalgames_featured.png",
                "menu/compass_survivalgames_small.png",
                "menu/compass_survivalgames_wide_left.png",
                "menu/compass_survivalgames_wide_right.png",
                "menu/selector_clock.png",
                "menu/selector_globe.png",
                "menu/selector_seal.png",
                "menu/selector_ticket.png",
                "menu/selector_ticket_current.png",
                "menu/selector_ticket_here.png",
                "menu/panel.png",
                "menu/settings_panel.png",
                "menu/divider.png",
                "menu/hit_1.png",
                "menu/hit_128.png",
                "menu/hit_16.png",
                "menu/hit_2.png",
                "menu/hit_256.png",
                "menu/hit_32.png",
                "menu/hit_4.png",
                "menu/hit_64.png",
                "menu/hit_8.png",
                "menu/settings_panel_2.png",
                "menu/nav_panel_3.png",
                "menu/tabs_content_3_l.png",
                "menu/tabs_content_3_r.png",
                "menu/map_sea3_l.png",
                "menu/map_sea3_r.png",
                "menu/map3_na.png",
                "menu/map3_sa.png",
                "menu/map3_eu.png",
                "menu/map3_af.png",
                "menu/map3_as.png",
                "menu/map3_oc.png",
                "menu/map3_na_picked.png",
                "menu/map3_eu_picked.png",
                "menu/map3_as_picked.png",
                "menu/map3_oc_picked.png",
                "menu/map3_sa_picked.png",
                "menu/map3_af_picked.png",
                "menu/row_tall_l.png",
                "menu/row_tall_r.png",
                "menu/icon_globe.png",
                "menu/icon_signal.png",
                "menu/icon_hand.png",
                "menu/pill_l.png",
                "menu/pill_r.png",
                "menu/pill_1.png",
                "menu/pill_2.png",
                "menu/pill_4.png",
                "menu/pill_8.png",
                "menu/pill_16.png",
                "menu/pill_32.png",
                "menu/pill_64.png",
                "menu/pill_128.png",
                "menu/card_na.png",
                "menu/card_sa.png",
                "menu/card_eu.png",
                "menu/card_af.png",
                "menu/card_as.png",
                "menu/card_oc.png",
                "menu/nav_panel_2.png",
                "menu/row_wide_l.png",
                "menu/row_wide_r.png",
                "menu/nav_panel.png",
                "menu/tabs_content_panel.png",
                "menu/nav_button.png",
                "menu/nav_selected.png",
                "menu/region_panel_l.png",
                "menu/region_panel_r.png",
                "menu/map_sea_l.png",
                "menu/map_sea_r.png",
                "menu/map2_na.png",
                "menu/map2_sa.png",
                "menu/map2_eu.png",
                "menu/map2_af.png",
                "menu/map2_as.png",
                "menu/map2_oc.png",
                "menu/map2_na_picked.png",
                "menu/map2_eu_picked.png",
                "menu/map2_as_picked.png",
                "menu/map2_oc_picked.png",
                "menu/region_panel.png",
                "menu/map_sea.png",
                "menu/map_na.png",
                "menu/map_sa.png",
                "menu/map_eu.png",
                "menu/map_af.png",
                "menu/map_as.png",
                "menu/map_oc.png",
                "menu/map_na_picked.png",
                "menu/map_eu_picked.png",
                "menu/map_as_picked.png",
                "menu/map_oc_picked.png",
                "menu/map_zone.png",
                "menu/row.png",
                "menu/toggle_on.png",
                "menu/toggle_off.png",
                "menu/arrow_left.png",
                "menu/arrow_right.png",
                "menu/v4_current_icon_alerts.png",
                "menu/v4_current_icon_auto_requeue.png",
                "menu/v4_current_icon_chat.png",
                "menu/v4_current_icon_chat_filter.png",
                "menu/v4_current_icon_friend_alerts.png",
                "menu/v4_current_icon_friend_requests.png",
                "menu/v4_current_icon_gameplay.png",
                "menu/v4_current_icon_general.png",
                "menu/v4_current_icon_global_chat.png",
                "menu/v4_current_icon_language.png",
                "menu/v4_current_icon_match_sound.png",
                "menu/v4_current_icon_mention_sound.png",
                "menu/v4_current_icon_particles.png",
                "menu/v4_current_icon_party_invites.png",
                "menu/v4_current_icon_party_voice.png",
                "menu/v4_current_icon_private_messages.png",
                "menu/v4_current_icon_region.png",
                "menu/v4_current_icon_region_preference.png",
                "menu/v4_current_icon_sidebar.png",
                "menu/v4_current_icon_social.png",
                "menu/v4_current_icon_voice.png",
                "menu/v4_current_icon_voice_hints.png",
                "menu/v4_current_nav_alerts.png",
                "menu/v4_current_nav_chat.png",
                "menu/v4_current_nav_gameplay.png",
                "menu/v4_current_nav_general.png",
                "menu/v4_current_nav_region.png",
                "menu/v4_current_nav_social.png",
                "menu/v4_current_popup_language.png",
                "menu/v4_material_tab_square28.png",
                "menu/v4_material_tab_square28_selected.png",
                "menu/v4_navigation28_icon_alerts.png",
                "menu/v4_navigation28_icon_chat.png",
                "menu/v4_navigation28_icon_gameplay.png",
                "menu/v4_navigation28_icon_general.png",
                "menu/v4_navigation28_icon_region.png",
                "menu/v4_navigation28_icon_social.png",
                "menu/v4_popup_surface.png",
                "menu/v4_region_map_backdrop.png",
                "menu/v4_region_map_backdrop_edge.png",
                "menu/v4_aligned_close.png",
                "menu/v4_aligned_mode_automatic.png",
                "menu/v4_aligned_mode_manual.png",
                "menu/v4_aligned_navigation.png",
                "menu/v4_aligned_navigation_edge.png",
                "menu/v4_aligned_tab.png",
                "menu/v4_aligned_tab_selected.png",
                "menu/v4_card.png",
                "menu/v4_card_edge.png",
                "menu/v4_card_tall.png",
                "menu/v4_card_tall_edge.png",
                "menu/v4_close.png",
                "menu/v4_compact_card.png",
                "menu/v4_compact_card_edge.png",
                "menu/v4_compact_card_long.png",
                "menu/v4_compact_card_long_edge.png",
                "menu/v4_compact_frame_bottom.png",
                "menu/v4_compact_frame_fill.png",
                "menu/v4_compact_frame_fill_edge.png",
                "menu/v4_compact_frame_left.png",
                "menu/v4_compact_frame_right.png",
                "menu/v4_compact_frame_top.png",
                "menu/v4_compact_language.png",
                "menu/v4_compact_tab.png",
                "menu/v4_compact_tab_selected.png",
                "menu/v4_concept_card.png",
                "menu/v4_concept_card_edge.png",
                "menu/v4_concept_icon_alerts.png",
                "menu/v4_concept_icon_auto_requeue.png",
                "menu/v4_concept_icon_chat.png",
                "menu/v4_concept_icon_chat_filter.png",
                "menu/v4_concept_icon_friend_alerts.png",
                "menu/v4_concept_icon_friend_requests.png",
                "menu/v4_concept_icon_gameplay.png",
                "menu/v4_concept_icon_general.png",
                "menu/v4_concept_icon_global_chat.png",
                "menu/v4_concept_icon_language.png",
                "menu/v4_concept_icon_match_sound.png",
                "menu/v4_concept_icon_mention_sound.png",
                "menu/v4_concept_icon_particles.png",
                "menu/v4_concept_icon_party_invites.png",
                "menu/v4_concept_icon_party_voice.png",
                "menu/v4_concept_icon_private_messages.png",
                "menu/v4_concept_icon_region.png",
                "menu/v4_concept_icon_region_preference.png",
                "menu/v4_concept_icon_sidebar.png",
                "menu/v4_concept_icon_social.png",
                "menu/v4_concept_icon_voice.png",
                "menu/v4_concept_icon_voice_hints.png",
                "menu/v4_concept_language.png",
                "menu/v4_concept_language_wide.png",
                "menu/v4_concept_language_wide_selected.png",
                "menu/v4_concept_map_backdrop.png",
                "menu/v4_concept_map_backdrop_edge.png",
                "menu/v4_concept_map_de_af_0.png",
                "menu/v4_concept_map_de_af_1.png",
                "menu/v4_concept_map_de_af_2.png",
                "menu/v4_concept_map_de_as_0.png",
                "menu/v4_concept_map_de_as_1.png",
                "menu/v4_concept_map_de_as_2.png",
                "menu/v4_concept_map_de_auto_0.png",
                "menu/v4_concept_map_de_auto_1.png",
                "menu/v4_concept_map_de_auto_2.png",
                "menu/v4_concept_map_de_eu_0.png",
                "menu/v4_concept_map_de_eu_1.png",
                "menu/v4_concept_map_de_eu_2.png",
                "menu/v4_concept_map_de_na_0.png",
                "menu/v4_concept_map_de_na_1.png",
                "menu/v4_concept_map_de_na_2.png",
                "menu/v4_concept_map_de_oc_0.png",
                "menu/v4_concept_map_de_oc_1.png",
                "menu/v4_concept_map_de_oc_2.png",
                "menu/v4_concept_map_de_sa_0.png",
                "menu/v4_concept_map_de_sa_1.png",
                "menu/v4_concept_map_de_sa_2.png",
                "menu/v4_concept_map_en_af_0.png",
                "menu/v4_concept_map_en_af_1.png",
                "menu/v4_concept_map_en_af_2.png",
                "menu/v4_concept_map_en_as_0.png",
                "menu/v4_concept_map_en_as_1.png",
                "menu/v4_concept_map_en_as_2.png",
                "menu/v4_concept_map_en_auto_0.png",
                "menu/v4_concept_map_en_auto_1.png",
                "menu/v4_concept_map_en_auto_2.png",
                "menu/v4_concept_map_en_eu_0.png",
                "menu/v4_concept_map_en_eu_1.png",
                "menu/v4_concept_map_en_eu_2.png",
                "menu/v4_concept_map_en_na_0.png",
                "menu/v4_concept_map_en_na_1.png",
                "menu/v4_concept_map_en_na_2.png",
                "menu/v4_concept_map_en_oc_0.png",
                "menu/v4_concept_map_en_oc_1.png",
                "menu/v4_concept_map_en_oc_2.png",
                "menu/v4_concept_map_en_sa_0.png",
                "menu/v4_concept_map_en_sa_1.png",
                "menu/v4_concept_map_en_sa_2.png",
                "menu/v4_concept_map_es_af_0.png",
                "menu/v4_concept_map_es_af_1.png",
                "menu/v4_concept_map_es_af_2.png",
                "menu/v4_concept_map_es_as_0.png",
                "menu/v4_concept_map_es_as_1.png",
                "menu/v4_concept_map_es_as_2.png",
                "menu/v4_concept_map_es_auto_0.png",
                "menu/v4_concept_map_es_auto_1.png",
                "menu/v4_concept_map_es_auto_2.png",
                "menu/v4_concept_map_es_eu_0.png",
                "menu/v4_concept_map_es_eu_1.png",
                "menu/v4_concept_map_es_eu_2.png",
                "menu/v4_concept_map_es_na_0.png",
                "menu/v4_concept_map_es_na_1.png",
                "menu/v4_concept_map_es_na_2.png",
                "menu/v4_concept_map_es_oc_0.png",
                "menu/v4_concept_map_es_oc_1.png",
                "menu/v4_concept_map_es_oc_2.png",
                "menu/v4_concept_map_es_sa_0.png",
                "menu/v4_concept_map_es_sa_1.png",
                "menu/v4_concept_map_es_sa_2.png",
                "menu/v4_concept_map_fr_af_0.png",
                "menu/v4_concept_map_fr_af_1.png",
                "menu/v4_concept_map_fr_af_2.png",
                "menu/v4_concept_map_fr_as_0.png",
                "menu/v4_concept_map_fr_as_1.png",
                "menu/v4_concept_map_fr_as_2.png",
                "menu/v4_concept_map_fr_auto_0.png",
                "menu/v4_concept_map_fr_auto_1.png",
                "menu/v4_concept_map_fr_auto_2.png",
                "menu/v4_concept_map_fr_eu_0.png",
                "menu/v4_concept_map_fr_eu_1.png",
                "menu/v4_concept_map_fr_eu_2.png",
                "menu/v4_concept_map_fr_na_0.png",
                "menu/v4_concept_map_fr_na_1.png",
                "menu/v4_concept_map_fr_na_2.png",
                "menu/v4_concept_map_fr_oc_0.png",
                "menu/v4_concept_map_fr_oc_1.png",
                "menu/v4_concept_map_fr_oc_2.png",
                "menu/v4_concept_map_fr_sa_0.png",
                "menu/v4_concept_map_fr_sa_1.png",
                "menu/v4_concept_map_fr_sa_2.png",
                "menu/v4_concept_popup_body.png",
                "menu/v4_concept_popup_body_edge.png",
                "menu/v4_dim.png",
                "menu/v4_dim_edge.png",
                "menu/v4_frame_bottom.png",
                "menu/v4_frame_bottom_edge.png",
                "menu/v4_frame_fill.png",
                "menu/v4_frame_fill_edge.png",
                "menu/v4_frame_fill_tall.png",
                "menu/v4_frame_fill_tall_edge.png",
                "menu/v4_frame_left.png",
                "menu/v4_frame_right.png",
                "menu/v4_frame_top.png",
                "menu/v4_frame_top_edge.png",
                "menu/v4_header.png",
                "menu/v4_header_edge.png",
                "menu/v4_header_tall.png",
                "menu/v4_header_tall_edge.png",
                "menu/v4_icon_alerts.png",
                "menu/v4_icon_auto_requeue.png",
                "menu/v4_icon_chat.png",
                "menu/v4_icon_chat_filter.png",
                "menu/v4_icon_friend_alerts.png",
                "menu/v4_icon_friend_requests.png",
                "menu/v4_icon_gameplay.png",
                "menu/v4_icon_general.png",
                "menu/v4_icon_global_chat.png",
                "menu/v4_icon_language.png",
                "menu/v4_icon_match_sound.png",
                "menu/v4_icon_mention_sound.png",
                "menu/v4_icon_particles.png",
                "menu/v4_icon_party_invites.png",
                "menu/v4_icon_party_voice.png",
                "menu/v4_icon_private_messages.png",
                "menu/v4_icon_region.png",
                "menu/v4_icon_region_preference.png",
                "menu/v4_icon_sidebar.png",
                "menu/v4_icon_social.png",
                "menu/v4_icon_voice.png",
                "menu/v4_icon_voice_hints.png",
                "menu/v4_inventory_bottom_left.png",
                "menu/v4_inventory_bottom_right.png",
                "menu/v4_inventory_top_left.png",
                "menu/v4_inventory_top_right.png",
                "menu/v4_language_chevron.png",
                "menu/v4_language_option.png",
                "menu/v4_language_selected.png",
                "menu/v4_language_wide.png",
                "menu/v4_language_wide_selected.png",
                "menu/v4_map_backdrop.png",
                "menu/v4_map_backdrop_edge.png",
                "menu/v4_material_close.png",
                "menu/v4_material_header.png",
                "menu/v4_material_header_edge.png",
                "menu/v4_material_language.png",
                "menu/v4_material_language_medium.png",
                "menu/v4_material_language_wide.png",
                "menu/v4_material_mode_automatic.png",
                "menu/v4_material_mode_check_dark.png",
                "menu/v4_material_mode_wide_automatic.png",
                "menu/v4_material_mode_wide_manual.png",
                "menu/v4_material_popup_selected_gold.png",
                "menu/v4_material_mode_manual.png",
                "menu/v4_material_popup_header.png",
                "menu/v4_material_popup_header_edge.png",
                "menu/v4_material_popup_option.png",
                "menu/v4_material_popup_selected.png",
                "menu/v4_material_tab.png",
                "menu/v4_material_tab_selected.png",
                "menu/v4_material_tab_short.png",
                "menu/v4_material_tab_short_selected.png",
                "menu/v4_material_tab_square32.png",
                "menu/v4_material_tab_square32_selected.png",
                "menu/v4_material_top.png",
                "menu/v4_material_top_edge.png",
                "menu/v4_material_top_left.png",
                "menu/v4_material_top_right.png",
                "menu/v4_mode_automatic.png",
                "menu/v4_mode_check.png",
                "menu/v4_mode_manual.png",
                "menu/v4_padded_card_108.png",
                "menu/v4_padded_card_108_edge.png",
                "menu/v4_padded_card_117.png",
                "menu/v4_padded_card_117_edge.png",
                "menu/v4_padded_card_126.png",
                "menu/v4_padded_card_126_edge.png",
                "menu/v4_padded_card_135.png",
                "menu/v4_padded_card_135_edge.png",
                "menu/v4_padded_card_144.png",
                "menu/v4_padded_card_144_edge.png",
                "menu/v4_padded_card_153.png",
                "menu/v4_padded_card_153_edge.png",
                "menu/v4_padded_card_162.png",
                "menu/v4_padded_card_162_edge.png",
                "menu/v4_padded_card_171.png",
                "menu/v4_padded_card_171_edge.png",
                "menu/v4_padded_card_180.png",
                "menu/v4_padded_card_180_edge.png",
                "menu/v4_padded_card_189.png",
                "menu/v4_padded_card_189_edge.png",
                "menu/v4_padded_card_198.png",
                "menu/v4_padded_card_198_edge.png",
                "menu/v4_padded_card_207.png",
                "menu/v4_padded_card_207_edge.png",
                "menu/v4_padded_card_216.png",
                "menu/v4_padded_card_216_edge.png",
                "menu/v4_padded_card_225.png",
                "menu/v4_padded_card_225_edge.png",
                "menu/v4_padded_card_234.png",
                "menu/v4_padded_card_234_edge.png",
                "menu/v4_padded_card_243.png",
                "menu/v4_padded_card_243_edge.png",
                "menu/v4_padded_card_252.png",
                "menu/v4_padded_card_252_edge.png",
                "menu/v4_padded_card_36.png",
                "menu/v4_padded_card_36_edge.png",
                "menu/v4_padded_card_45.png",
                "menu/v4_padded_card_45_edge.png",
                "menu/v4_padded_card_54.png",
                "menu/v4_padded_card_54_edge.png",
                "menu/v4_padded_card_63.png",
                "menu/v4_padded_card_63_edge.png",
                "menu/v4_padded_card_72.png",
                "menu/v4_padded_card_72_edge.png",
                "menu/v4_padded_card_81.png",
                "menu/v4_padded_card_81_edge.png",
                "menu/v4_padded_card_90.png",
                "menu/v4_padded_card_90_edge.png",
                "menu/v4_padded_card_99.png",
                "menu/v4_padded_card_99_edge.png",
                "menu/v4_padded_card_band.png",
                "menu/v4_padded_card_band_edge.png",
                "menu/v4_tab.png",
                "menu/v4_tab_selected.png",
                "menu/v4_vanilla_toggle_off.png",
                "menu/v4_vanilla_toggle_on.png",
            )
        val EXPECTED_PLATFORM_FILES =
            ART_FILES.toSet() + setOf("pack.png", "ASSET_ORIGINS.json", "LICENSE")
        val EXPECTED_PLATFORM_DIRECTORIES =
            setOf(
                "panels",
                "icons",
                "tooltips",
                "frames",
                "tab",
                "chat",
                "chat/system-badges",
                "menu",
                "sidebar",
                "welcome",
            )
        val APPROVED_ORIGINS =
            mapOf(
                "panels/menu.png" to
                    Origin(
                        "panels/shop.png",
                        "9e9e6760d0ce3562000b11c6a6e9eb84d20bdd59f9d7dc9c5a72dc51c856fd64",
                    ),
                "icons/blank.png" to
                    Origin(
                        "icons/blank.png",
                        "a901afae7bdb66678f08a39b32f8a46da9864c8a64fabc0e77a7f12b93df12ba",
                    ),
                "tooltips/default_bg.png" to
                    Origin(
                        "tooltips/steel_bg.png",
                        "364059a08c651259e009cdd0aeb98f36379f6db113917a23674469ff27de3f48",
                    ),
                "tooltips/default_frame.png" to
                    Origin(
                        "tooltips/steel_frame.png",
                        "a1c5355ab5945428d821a62a0eab7948f04443c7622e1fbd96ea67776e6da966",
                    ),
                "frames/hover.png" to
                    Origin(
                        "frame/square.png",
                        "73460b5b00c8d5f984dd274c8852c44dd05f8819679691f92e624f8ada3e9a31",
                    ),
            )
        const val EXPECTED_ORIGINS_SHA256 =
            "83f00913e5f4369fb1c688ba67381c00b98e7ba880ff14d6fc65f2c8b6cdf496"
        const val EXPECTED_PROVENANCE_SHA256 =
            "445a79423d26b218a71628f6cb29288d3e0b855a7c9982295eeac6f6bdd7b2ea"
        val NATIVE_SETTINGS_OUTPUTS =
            setOf(
                "v4_current_icon_alerts.png",
                "v4_current_icon_auto_requeue.png",
                "v4_current_icon_chat.png",
                "v4_current_icon_chat_filter.png",
                "v4_current_icon_friend_alerts.png",
                "v4_current_icon_friend_requests.png",
                "v4_current_icon_gameplay.png",
                "v4_current_icon_general.png",
                "v4_current_icon_global_chat.png",
                "v4_current_icon_language.png",
                "v4_current_icon_match_sound.png",
                "v4_current_icon_mention_sound.png",
                "v4_current_icon_particles.png",
                "v4_current_icon_party_invites.png",
                "v4_current_icon_party_voice.png",
                "v4_current_icon_private_messages.png",
                "v4_current_icon_region.png",
                "v4_current_icon_region_preference.png",
                "v4_current_icon_sidebar.png",
                "v4_current_icon_social.png",
                "v4_current_icon_voice.png",
                "v4_current_icon_voice_hints.png",
                "v4_current_nav_alerts.png",
                "v4_current_nav_chat.png",
                "v4_current_nav_gameplay.png",
                "v4_current_nav_general.png",
                "v4_current_nav_region.png",
                "v4_current_nav_social.png",
                "v4_current_popup_language.png",
                "v4_material_tab_square28.png",
                "v4_material_tab_square28_selected.png",
                "v4_navigation28_icon_alerts.png",
                "v4_navigation28_icon_chat.png",
                "v4_navigation28_icon_gameplay.png",
                "v4_navigation28_icon_general.png",
                "v4_navigation28_icon_region.png",
                "v4_navigation28_icon_social.png",
                "v4_popup_surface.png",
                "v4_region_map_backdrop.png",
                "v4_region_map_backdrop_edge.png",
                "v4_aligned_close.png",
                "v4_aligned_mode_automatic.png",
                "v4_aligned_mode_manual.png",
                "v4_aligned_navigation.png",
                "v4_aligned_navigation_edge.png",
                "v4_aligned_tab.png",
                "v4_aligned_tab_selected.png",
                "v4_card.png",
                "v4_card_edge.png",
                "v4_card_tall.png",
                "v4_card_tall_edge.png",
                "v4_close.png",
                "v4_compact_card.png",
                "v4_compact_card_edge.png",
                "v4_compact_card_long.png",
                "v4_compact_card_long_edge.png",
                "v4_compact_frame_bottom.png",
                "v4_compact_frame_fill.png",
                "v4_compact_frame_fill_edge.png",
                "v4_compact_frame_left.png",
                "v4_compact_frame_right.png",
                "v4_compact_frame_top.png",
                "v4_compact_language.png",
                "v4_compact_tab.png",
                "v4_compact_tab_selected.png",
                "v4_concept_card.png",
                "v4_concept_card_edge.png",
                "v4_concept_icon_alerts.png",
                "v4_concept_icon_auto_requeue.png",
                "v4_concept_icon_chat.png",
                "v4_concept_icon_chat_filter.png",
                "v4_concept_icon_friend_alerts.png",
                "v4_concept_icon_friend_requests.png",
                "v4_concept_icon_gameplay.png",
                "v4_concept_icon_general.png",
                "v4_concept_icon_global_chat.png",
                "v4_concept_icon_language.png",
                "v4_concept_icon_match_sound.png",
                "v4_concept_icon_mention_sound.png",
                "v4_concept_icon_particles.png",
                "v4_concept_icon_party_invites.png",
                "v4_concept_icon_party_voice.png",
                "v4_concept_icon_private_messages.png",
                "v4_concept_icon_region.png",
                "v4_concept_icon_region_preference.png",
                "v4_concept_icon_sidebar.png",
                "v4_concept_icon_social.png",
                "v4_concept_icon_voice.png",
                "v4_concept_icon_voice_hints.png",
                "v4_concept_language.png",
                "v4_concept_language_wide.png",
                "v4_concept_language_wide_selected.png",
                "v4_concept_map_backdrop.png",
                "v4_concept_map_backdrop_edge.png",
                "v4_concept_map_de_af_0.png",
                "v4_concept_map_de_af_1.png",
                "v4_concept_map_de_af_2.png",
                "v4_concept_map_de_as_0.png",
                "v4_concept_map_de_as_1.png",
                "v4_concept_map_de_as_2.png",
                "v4_concept_map_de_auto_0.png",
                "v4_concept_map_de_auto_1.png",
                "v4_concept_map_de_auto_2.png",
                "v4_concept_map_de_eu_0.png",
                "v4_concept_map_de_eu_1.png",
                "v4_concept_map_de_eu_2.png",
                "v4_concept_map_de_na_0.png",
                "v4_concept_map_de_na_1.png",
                "v4_concept_map_de_na_2.png",
                "v4_concept_map_de_oc_0.png",
                "v4_concept_map_de_oc_1.png",
                "v4_concept_map_de_oc_2.png",
                "v4_concept_map_de_sa_0.png",
                "v4_concept_map_de_sa_1.png",
                "v4_concept_map_de_sa_2.png",
                "v4_concept_map_en_af_0.png",
                "v4_concept_map_en_af_1.png",
                "v4_concept_map_en_af_2.png",
                "v4_concept_map_en_as_0.png",
                "v4_concept_map_en_as_1.png",
                "v4_concept_map_en_as_2.png",
                "v4_concept_map_en_auto_0.png",
                "v4_concept_map_en_auto_1.png",
                "v4_concept_map_en_auto_2.png",
                "v4_concept_map_en_eu_0.png",
                "v4_concept_map_en_eu_1.png",
                "v4_concept_map_en_eu_2.png",
                "v4_concept_map_en_na_0.png",
                "v4_concept_map_en_na_1.png",
                "v4_concept_map_en_na_2.png",
                "v4_concept_map_en_oc_0.png",
                "v4_concept_map_en_oc_1.png",
                "v4_concept_map_en_oc_2.png",
                "v4_concept_map_en_sa_0.png",
                "v4_concept_map_en_sa_1.png",
                "v4_concept_map_en_sa_2.png",
                "v4_concept_map_es_af_0.png",
                "v4_concept_map_es_af_1.png",
                "v4_concept_map_es_af_2.png",
                "v4_concept_map_es_as_0.png",
                "v4_concept_map_es_as_1.png",
                "v4_concept_map_es_as_2.png",
                "v4_concept_map_es_auto_0.png",
                "v4_concept_map_es_auto_1.png",
                "v4_concept_map_es_auto_2.png",
                "v4_concept_map_es_eu_0.png",
                "v4_concept_map_es_eu_1.png",
                "v4_concept_map_es_eu_2.png",
                "v4_concept_map_es_na_0.png",
                "v4_concept_map_es_na_1.png",
                "v4_concept_map_es_na_2.png",
                "v4_concept_map_es_oc_0.png",
                "v4_concept_map_es_oc_1.png",
                "v4_concept_map_es_oc_2.png",
                "v4_concept_map_es_sa_0.png",
                "v4_concept_map_es_sa_1.png",
                "v4_concept_map_es_sa_2.png",
                "v4_concept_map_fr_af_0.png",
                "v4_concept_map_fr_af_1.png",
                "v4_concept_map_fr_af_2.png",
                "v4_concept_map_fr_as_0.png",
                "v4_concept_map_fr_as_1.png",
                "v4_concept_map_fr_as_2.png",
                "v4_concept_map_fr_auto_0.png",
                "v4_concept_map_fr_auto_1.png",
                "v4_concept_map_fr_auto_2.png",
                "v4_concept_map_fr_eu_0.png",
                "v4_concept_map_fr_eu_1.png",
                "v4_concept_map_fr_eu_2.png",
                "v4_concept_map_fr_na_0.png",
                "v4_concept_map_fr_na_1.png",
                "v4_concept_map_fr_na_2.png",
                "v4_concept_map_fr_oc_0.png",
                "v4_concept_map_fr_oc_1.png",
                "v4_concept_map_fr_oc_2.png",
                "v4_concept_map_fr_sa_0.png",
                "v4_concept_map_fr_sa_1.png",
                "v4_concept_map_fr_sa_2.png",
                "v4_concept_popup_body.png",
                "v4_concept_popup_body_edge.png",
                "v4_dim.png",
                "v4_dim_edge.png",
                "v4_frame_bottom.png",
                "v4_frame_bottom_edge.png",
                "v4_frame_fill.png",
                "v4_frame_fill_edge.png",
                "v4_frame_fill_tall.png",
                "v4_frame_fill_tall_edge.png",
                "v4_frame_left.png",
                "v4_frame_right.png",
                "v4_frame_top.png",
                "v4_frame_top_edge.png",
                "v4_header.png",
                "v4_header_edge.png",
                "v4_header_tall.png",
                "v4_header_tall_edge.png",
                "v4_icon_alerts.png",
                "v4_icon_auto_requeue.png",
                "v4_icon_chat.png",
                "v4_icon_chat_filter.png",
                "v4_icon_friend_alerts.png",
                "v4_icon_friend_requests.png",
                "v4_icon_gameplay.png",
                "v4_icon_general.png",
                "v4_icon_global_chat.png",
                "v4_icon_language.png",
                "v4_icon_match_sound.png",
                "v4_icon_mention_sound.png",
                "v4_icon_particles.png",
                "v4_icon_party_invites.png",
                "v4_icon_party_voice.png",
                "v4_icon_private_messages.png",
                "v4_icon_region.png",
                "v4_icon_region_preference.png",
                "v4_icon_sidebar.png",
                "v4_icon_social.png",
                "v4_icon_voice.png",
                "v4_icon_voice_hints.png",
                "v4_inventory_bottom_left.png",
                "v4_inventory_bottom_right.png",
                "v4_inventory_top_left.png",
                "v4_inventory_top_right.png",
                "v4_language_chevron.png",
                "v4_language_option.png",
                "v4_language_selected.png",
                "v4_language_wide.png",
                "v4_language_wide_selected.png",
                "v4_map_backdrop.png",
                "v4_map_backdrop_edge.png",
                "v4_material_close.png",
                "v4_material_header.png",
                "v4_material_header_edge.png",
                "v4_material_language.png",
                "v4_material_language_medium.png",
                "v4_material_language_wide.png",
                "v4_material_mode_automatic.png",
                "v4_material_mode_check_dark.png",
                "v4_material_mode_wide_automatic.png",
                "v4_material_mode_wide_manual.png",
                "v4_material_popup_selected_gold.png",
                "v4_material_mode_manual.png",
                "v4_material_popup_header.png",
                "v4_material_popup_header_edge.png",
                "v4_material_popup_option.png",
                "v4_material_popup_selected.png",
                "v4_material_tab.png",
                "v4_material_tab_selected.png",
                "v4_material_tab_short.png",
                "v4_material_tab_short_selected.png",
                "v4_material_tab_square32.png",
                "v4_material_tab_square32_selected.png",
                "v4_material_top.png",
                "v4_material_top_edge.png",
                "v4_material_top_left.png",
                "v4_material_top_right.png",
                "v4_mode_automatic.png",
                "v4_mode_check.png",
                "v4_mode_manual.png",
                "v4_padded_card_108.png",
                "v4_padded_card_108_edge.png",
                "v4_padded_card_117.png",
                "v4_padded_card_117_edge.png",
                "v4_padded_card_126.png",
                "v4_padded_card_126_edge.png",
                "v4_padded_card_135.png",
                "v4_padded_card_135_edge.png",
                "v4_padded_card_144.png",
                "v4_padded_card_144_edge.png",
                "v4_padded_card_153.png",
                "v4_padded_card_153_edge.png",
                "v4_padded_card_162.png",
                "v4_padded_card_162_edge.png",
                "v4_padded_card_171.png",
                "v4_padded_card_171_edge.png",
                "v4_padded_card_180.png",
                "v4_padded_card_180_edge.png",
                "v4_padded_card_189.png",
                "v4_padded_card_189_edge.png",
                "v4_padded_card_198.png",
                "v4_padded_card_198_edge.png",
                "v4_padded_card_207.png",
                "v4_padded_card_207_edge.png",
                "v4_padded_card_216.png",
                "v4_padded_card_216_edge.png",
                "v4_padded_card_225.png",
                "v4_padded_card_225_edge.png",
                "v4_padded_card_234.png",
                "v4_padded_card_234_edge.png",
                "v4_padded_card_243.png",
                "v4_padded_card_243_edge.png",
                "v4_padded_card_252.png",
                "v4_padded_card_252_edge.png",
                "v4_padded_card_36.png",
                "v4_padded_card_36_edge.png",
                "v4_padded_card_45.png",
                "v4_padded_card_45_edge.png",
                "v4_padded_card_54.png",
                "v4_padded_card_54_edge.png",
                "v4_padded_card_63.png",
                "v4_padded_card_63_edge.png",
                "v4_padded_card_72.png",
                "v4_padded_card_72_edge.png",
                "v4_padded_card_81.png",
                "v4_padded_card_81_edge.png",
                "v4_padded_card_90.png",
                "v4_padded_card_90_edge.png",
                "v4_padded_card_99.png",
                "v4_padded_card_99_edge.png",
                "v4_padded_card_band.png",
                "v4_padded_card_band_edge.png",
                "v4_tab.png",
                "v4_tab_selected.png",
                "v4_vanilla_toggle_off.png",
                "v4_vanilla_toggle_on.png",
            )

        data class NativeOutput(
            val sha256: String,
            val width: Int,
            val height: Int,
            val paletteSha256: String,
        )
    }
}
