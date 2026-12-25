package gg.grounds.resourcepacks.catalog

import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PackArtworkLicenseContractTest {
    private val DIALOGUE_THEME_IMAGES =
        setOf("panels-normal.png", "panels-selected.png", "panels-back.png")
            .map { "resourcepacks-dialogue-runtime/src/main/resources/grounds-dialogue/theme/$it" }
            .toSet()

    private val root: Path =
        generateSequence(Path.of(System.getProperty("user.dir")).toAbsolutePath()) { it.parent }
            .first { Files.isRegularFile(it.resolve("settings.gradle.kts")) }

    @Test
    fun `platform license keeps first-party artwork proprietary`() {
        val license = Files.readString(root.resolve("art/platform/LICENSE"))
        assertTrue(license.contains("all rights reserved", ignoreCase = true))
        assertTrue(
            license.contains("not licensed under AGPL", ignoreCase = true) ||
                license.contains("not sublicensed", ignoreCase = true)
        )
        assertTrue(license.contains("first-party", ignoreCase = true))
        assertTrue(license.contains("commercial marketplace", ignoreCase = true))
        assertTrue(license.contains("does not claim Grounds ownership", ignoreCase = true))
        assertTrue(license.contains("MCModels"))
        assertTrue(license.contains("art/content"))
        assertFalse(license.contains("CC-BY-NC-SA"))
        assertFalse(license.contains("CC BY-NC-SA"))
    }

    @Test
    fun `readme licensing carves artwork out of agpl`() {
        val readme = Files.readString(root.resolve("README.md"))
        val licensing = readme.substringAfter("## Licensing", missingDelimiterValue = "")
        assertTrue(licensing.isNotBlank(), "README must have a Licensing section")
        assertTrue(licensing.contains("AGPL-3.0-only"))
        assertTrue(licensing.contains("art/platform"))
        assertTrue(licensing.contains("art/content"))
        assertTrue(licensing.contains("adaptations", ignoreCase = true))
        assertTrue(licensing.contains("does not claim Grounds ownership", ignoreCase = true))
        assertTrue(
            licensing.contains("all rights reserved", ignoreCase = true) ||
                licensing.contains("proprietary", ignoreCase = true)
        )
        assertFalse(licensing.contains("CC-BY-NC-SA"))
    }

    @Test
    fun `asset origins name approved first-party art`() {
        val manifest = Files.readString(root.resolve("art/platform/ASSET_ORIGINS.json"))
        val copiesKey = manifest.indexOf("\"approvedExampleCopies\"")
        assertTrue(copiesKey >= 0, "ASSET_ORIGINS.json must include approvedExampleCopies")
        val originalsKey = manifest.indexOf("\"firstPartyOriginals\"")
        val approvedExampleCopies =
            if (originalsKey >= 0) manifest.substring(copiesKey, originalsKey)
            else manifest.substring(copiesKey)
        val sources =
            Regex(""""source"\s*:\s*"([^"]+)"""")
                .findAll(approvedExampleCopies)
                .map { it.groupValues[1] }
                .toList()
        assertTrue(sources.isNotEmpty(), "ASSET_ORIGINS.json must list first-party sources")
        sources.forEach { source ->
            assertTrue(
                source.startsWith(FIRST_PARTY_SOURCE_PREFIX),
                "Origin $source is not approved first-party art",
            )
            assertFalse(
                source.contains("mcmodels", ignoreCase = true),
                "Origin $source names a commercial marketplace",
            )
        }
    }

    @Test
    fun `repository images have exact approved or native source classifications`() {
        val actual = linkedSetOf<String>()
        Files.walk(root).use { paths ->
            paths
                .filter { path ->
                    Files.isRegularFile(path) &&
                        IMAGE_EXTENSIONS.any { path.fileName.toString().endsWith(it) } &&
                        !isSkipped(root.relativize(path))
                }
                .forEach { path -> actual += root.relativize(path).joinToString("/") }
        }
        assertEquals(
            APPROVED_PLATFORM_IMAGES +
                NATIVE_SETTINGS_MENU_IMAGES +
                NATIVE_QUEUE_IMAGES +
                DIALOGUE_THEME_IMAGES,
            actual,
        )
        val origins = Files.readString(root.resolve("art/platform/ASSET_ORIGINS.json"))
        val nativeSection = origins.substringAfter("\"nativeMinecraftAdaptations\": {")
        assertTrue(
            nativeSection.isNotBlank(),
            "ASSET_ORIGINS.json must classify native Minecraft adaptations",
        )
        assertTrue(nativeSection.contains("Mojang Vanilla client textures"))
        assertTrue(nativeSection.contains("vanilla-settings-texture-provenance.json"))
        val provenance = root.resolve(PROVENANCE_PATH)
        assertTrue(Files.isRegularFile(provenance), "Missing packaged native texture provenance")
        assertTrue(
            nativeSection.contains(sha256(provenance)),
            "Native provenance pin does not match packaged provenance",
        )
        val declaredOutputs =
            Regex("""\"(v4_[^\"]+\.png)\"\s*:""")
                .findAll(nativeSection)
                .map { "art/platform/menu/${it.groupValues[1]}" }
                .toSet()
        assertEquals(
            NATIVE_SETTINGS_MENU_IMAGES,
            declaredOutputs,
            "Native adaptation inventory must be exact",
        )
        val notice = Files.readString(root.resolve(QUEUE_SOURCE + "NOTICE.txt"))
        assertTrue(notice.contains("not first-party Grounds artwork"))
        assertTrue(Files.isRegularFile(root.resolve(QUEUE_SOURCE + "provenance.json")))
    }

    @Test
    fun `content art directory ships only licensed authored scene bootstrap JSON`() {
        val contentArt = root.resolve("art/content")
        require(Files.isDirectory(contentArt)) { "Missing art/content directory" }
        val actual = linkedSetOf<String>()
        Files.walk(contentArt).use { paths ->
            paths
                .filter { Files.isRegularFile(it) }
                .forEach { path ->
                    actual += contentArt.relativize(path).joinToString("/") { it.toString() }
                }
        }
        assertEquals(ALLOWED_CONTENT_ART_FILES, actual)
        actual.forEach { name ->
            assertTrue(
                IMAGE_EXTENSIONS.none { name.endsWith(it) } && !name.endsWith(".zip"),
                "Content art must not ship $name",
            )
        }
    }

    @Test
    fun `content license keeps vendor files under the seller licence`() {
        val license = Files.readString(root.resolve("art/content/LICENSE"))
        assertTrue(license.contains("vendor", ignoreCase = true))
        assertTrue(license.contains("MCModels"))
        assertTrue(license.contains("Grounds-authored"))
        assertTrue(
            license.contains("not licensed under AGPL", ignoreCase = true) ||
                license.contains("not sublicensed", ignoreCase = true)
        )
    }

    @Test
    fun `product license carves artwork out of agpl`() {
        val license = Files.readString(root.resolve("resourcepacks-product/LICENSE"))
        assertTrue(license.contains("AGPL-3.0"))
        assertTrue(license.contains("art/platform"))
        assertTrue(license.contains("art/content"))
        assertTrue(
            license.contains("not sublicensed", ignoreCase = true) ||
                license.contains("all rights reserved", ignoreCase = true)
        )
    }

    private fun sha256(path: Path): String =
        MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)).joinToString("") {
            "%02x".format(it)
        }

    private fun isSkipped(relative: Path): Boolean {
        val first = relative.firstOrNull()?.toString() ?: return false
        return first in SKIP_ROOTS || relative.any { it.toString() == "build" }
    }

    private companion object {
        const val FIRST_PARTY_SOURCE_PREFIX = "library-gui/examples/theme-demo/art/"
        val IMAGE_EXTENSIONS = listOf(".png", ".jpg", ".jpeg", ".gif", ".webp", ".tga", ".bmp")
        val SKIP_ROOTS =
            setOf(
                ".git",
                ".gradle",
                ".idea",
                ".worktrees",
                ".superpowers",
                ".cursor",
                "node_modules",
            )
        const val QUEUE_SOURCE =
            "resourcepacks-product/src/main/resources/gg/grounds/resourcepacks/product/queue-source/"
        const val PROVENANCE_PATH =
            "resourcepacks-product/src/main/resources/gg/grounds/resourcepacks/product/menu-pack/assets/grounds/licenses/vanilla-settings-texture-provenance.json"
        val NATIVE_QUEUE_IMAGES = (0..2).map { QUEUE_SOURCE + "latin_$it.png" }.toSet()
        val NATIVE_SETTINGS_MENU_IMAGES =
            setOf(
                "art/platform/menu/v4_current_icon_alerts.png",
                "art/platform/menu/v4_current_icon_auto_requeue.png",
                "art/platform/menu/v4_current_icon_chat.png",
                "art/platform/menu/v4_current_icon_chat_filter.png",
                "art/platform/menu/v4_current_icon_friend_alerts.png",
                "art/platform/menu/v4_current_icon_friend_requests.png",
                "art/platform/menu/v4_current_icon_gameplay.png",
                "art/platform/menu/v4_current_icon_general.png",
                "art/platform/menu/v4_current_icon_global_chat.png",
                "art/platform/menu/v4_current_icon_language.png",
                "art/platform/menu/v4_current_icon_match_sound.png",
                "art/platform/menu/v4_current_icon_mention_sound.png",
                "art/platform/menu/v4_current_icon_particles.png",
                "art/platform/menu/v4_current_icon_party_invites.png",
                "art/platform/menu/v4_current_icon_party_voice.png",
                "art/platform/menu/v4_current_icon_private_messages.png",
                "art/platform/menu/v4_current_icon_region.png",
                "art/platform/menu/v4_current_icon_region_preference.png",
                "art/platform/menu/v4_current_icon_sidebar.png",
                "art/platform/menu/v4_current_icon_social.png",
                "art/platform/menu/v4_current_icon_voice.png",
                "art/platform/menu/v4_current_icon_voice_hints.png",
                "art/platform/menu/v4_current_nav_alerts.png",
                "art/platform/menu/v4_current_nav_chat.png",
                "art/platform/menu/v4_current_nav_gameplay.png",
                "art/platform/menu/v4_current_nav_general.png",
                "art/platform/menu/v4_current_nav_region.png",
                "art/platform/menu/v4_current_nav_social.png",
                "art/platform/menu/v4_current_popup_language.png",
                "art/platform/menu/v4_material_tab_square28.png",
                "art/platform/menu/v4_material_tab_square28_selected.png",
                "art/platform/menu/v4_navigation28_icon_alerts.png",
                "art/platform/menu/v4_navigation28_icon_chat.png",
                "art/platform/menu/v4_navigation28_icon_gameplay.png",
                "art/platform/menu/v4_navigation28_icon_general.png",
                "art/platform/menu/v4_navigation28_icon_region.png",
                "art/platform/menu/v4_navigation28_icon_social.png",
                "art/platform/menu/v4_popup_surface.png",
                "art/platform/menu/v4_region_map_backdrop.png",
                "art/platform/menu/v4_region_map_backdrop_edge.png",
                "art/platform/menu/v4_aligned_close.png",
                "art/platform/menu/v4_aligned_mode_automatic.png",
                "art/platform/menu/v4_aligned_mode_manual.png",
                "art/platform/menu/v4_aligned_navigation.png",
                "art/platform/menu/v4_aligned_navigation_edge.png",
                "art/platform/menu/v4_aligned_tab.png",
                "art/platform/menu/v4_aligned_tab_selected.png",
                "art/platform/menu/v4_card.png",
                "art/platform/menu/v4_card_edge.png",
                "art/platform/menu/v4_card_tall.png",
                "art/platform/menu/v4_card_tall_edge.png",
                "art/platform/menu/v4_close.png",
                "art/platform/menu/v4_compact_card.png",
                "art/platform/menu/v4_compact_card_edge.png",
                "art/platform/menu/v4_compact_card_long.png",
                "art/platform/menu/v4_compact_card_long_edge.png",
                "art/platform/menu/v4_compact_frame_bottom.png",
                "art/platform/menu/v4_compact_frame_fill.png",
                "art/platform/menu/v4_compact_frame_fill_edge.png",
                "art/platform/menu/v4_compact_frame_left.png",
                "art/platform/menu/v4_compact_frame_right.png",
                "art/platform/menu/v4_compact_frame_top.png",
                "art/platform/menu/v4_compact_language.png",
                "art/platform/menu/v4_compact_tab.png",
                "art/platform/menu/v4_compact_tab_selected.png",
                "art/platform/menu/v4_concept_card.png",
                "art/platform/menu/v4_concept_card_edge.png",
                "art/platform/menu/v4_concept_icon_alerts.png",
                "art/platform/menu/v4_concept_icon_auto_requeue.png",
                "art/platform/menu/v4_concept_icon_chat.png",
                "art/platform/menu/v4_concept_icon_chat_filter.png",
                "art/platform/menu/v4_concept_icon_friend_alerts.png",
                "art/platform/menu/v4_concept_icon_friend_requests.png",
                "art/platform/menu/v4_concept_icon_gameplay.png",
                "art/platform/menu/v4_concept_icon_general.png",
                "art/platform/menu/v4_concept_icon_global_chat.png",
                "art/platform/menu/v4_concept_icon_language.png",
                "art/platform/menu/v4_concept_icon_match_sound.png",
                "art/platform/menu/v4_concept_icon_mention_sound.png",
                "art/platform/menu/v4_concept_icon_particles.png",
                "art/platform/menu/v4_concept_icon_party_invites.png",
                "art/platform/menu/v4_concept_icon_party_voice.png",
                "art/platform/menu/v4_concept_icon_private_messages.png",
                "art/platform/menu/v4_concept_icon_region.png",
                "art/platform/menu/v4_concept_icon_region_preference.png",
                "art/platform/menu/v4_concept_icon_sidebar.png",
                "art/platform/menu/v4_concept_icon_social.png",
                "art/platform/menu/v4_concept_icon_voice.png",
                "art/platform/menu/v4_concept_icon_voice_hints.png",
                "art/platform/menu/v4_concept_language.png",
                "art/platform/menu/v4_concept_language_wide.png",
                "art/platform/menu/v4_concept_language_wide_selected.png",
                "art/platform/menu/v4_concept_map_backdrop.png",
                "art/platform/menu/v4_concept_map_backdrop_edge.png",
                "art/platform/menu/v4_concept_map_de_af_0.png",
                "art/platform/menu/v4_concept_map_de_af_1.png",
                "art/platform/menu/v4_concept_map_de_af_2.png",
                "art/platform/menu/v4_concept_map_de_as_0.png",
                "art/platform/menu/v4_concept_map_de_as_1.png",
                "art/platform/menu/v4_concept_map_de_as_2.png",
                "art/platform/menu/v4_concept_map_de_auto_0.png",
                "art/platform/menu/v4_concept_map_de_auto_1.png",
                "art/platform/menu/v4_concept_map_de_auto_2.png",
                "art/platform/menu/v4_concept_map_de_eu_0.png",
                "art/platform/menu/v4_concept_map_de_eu_1.png",
                "art/platform/menu/v4_concept_map_de_eu_2.png",
                "art/platform/menu/v4_concept_map_de_na_0.png",
                "art/platform/menu/v4_concept_map_de_na_1.png",
                "art/platform/menu/v4_concept_map_de_na_2.png",
                "art/platform/menu/v4_concept_map_de_oc_0.png",
                "art/platform/menu/v4_concept_map_de_oc_1.png",
                "art/platform/menu/v4_concept_map_de_oc_2.png",
                "art/platform/menu/v4_concept_map_de_sa_0.png",
                "art/platform/menu/v4_concept_map_de_sa_1.png",
                "art/platform/menu/v4_concept_map_de_sa_2.png",
                "art/platform/menu/v4_concept_map_en_af_0.png",
                "art/platform/menu/v4_concept_map_en_af_1.png",
                "art/platform/menu/v4_concept_map_en_af_2.png",
                "art/platform/menu/v4_concept_map_en_as_0.png",
                "art/platform/menu/v4_concept_map_en_as_1.png",
                "art/platform/menu/v4_concept_map_en_as_2.png",
                "art/platform/menu/v4_concept_map_en_auto_0.png",
                "art/platform/menu/v4_concept_map_en_auto_1.png",
                "art/platform/menu/v4_concept_map_en_auto_2.png",
                "art/platform/menu/v4_concept_map_en_eu_0.png",
                "art/platform/menu/v4_concept_map_en_eu_1.png",
                "art/platform/menu/v4_concept_map_en_eu_2.png",
                "art/platform/menu/v4_concept_map_en_na_0.png",
                "art/platform/menu/v4_concept_map_en_na_1.png",
                "art/platform/menu/v4_concept_map_en_na_2.png",
                "art/platform/menu/v4_concept_map_en_oc_0.png",
                "art/platform/menu/v4_concept_map_en_oc_1.png",
                "art/platform/menu/v4_concept_map_en_oc_2.png",
                "art/platform/menu/v4_concept_map_en_sa_0.png",
                "art/platform/menu/v4_concept_map_en_sa_1.png",
                "art/platform/menu/v4_concept_map_en_sa_2.png",
                "art/platform/menu/v4_concept_map_es_af_0.png",
                "art/platform/menu/v4_concept_map_es_af_1.png",
                "art/platform/menu/v4_concept_map_es_af_2.png",
                "art/platform/menu/v4_concept_map_es_as_0.png",
                "art/platform/menu/v4_concept_map_es_as_1.png",
                "art/platform/menu/v4_concept_map_es_as_2.png",
                "art/platform/menu/v4_concept_map_es_auto_0.png",
                "art/platform/menu/v4_concept_map_es_auto_1.png",
                "art/platform/menu/v4_concept_map_es_auto_2.png",
                "art/platform/menu/v4_concept_map_es_eu_0.png",
                "art/platform/menu/v4_concept_map_es_eu_1.png",
                "art/platform/menu/v4_concept_map_es_eu_2.png",
                "art/platform/menu/v4_concept_map_es_na_0.png",
                "art/platform/menu/v4_concept_map_es_na_1.png",
                "art/platform/menu/v4_concept_map_es_na_2.png",
                "art/platform/menu/v4_concept_map_es_oc_0.png",
                "art/platform/menu/v4_concept_map_es_oc_1.png",
                "art/platform/menu/v4_concept_map_es_oc_2.png",
                "art/platform/menu/v4_concept_map_es_sa_0.png",
                "art/platform/menu/v4_concept_map_es_sa_1.png",
                "art/platform/menu/v4_concept_map_es_sa_2.png",
                "art/platform/menu/v4_concept_map_fr_af_0.png",
                "art/platform/menu/v4_concept_map_fr_af_1.png",
                "art/platform/menu/v4_concept_map_fr_af_2.png",
                "art/platform/menu/v4_concept_map_fr_as_0.png",
                "art/platform/menu/v4_concept_map_fr_as_1.png",
                "art/platform/menu/v4_concept_map_fr_as_2.png",
                "art/platform/menu/v4_concept_map_fr_auto_0.png",
                "art/platform/menu/v4_concept_map_fr_auto_1.png",
                "art/platform/menu/v4_concept_map_fr_auto_2.png",
                "art/platform/menu/v4_concept_map_fr_eu_0.png",
                "art/platform/menu/v4_concept_map_fr_eu_1.png",
                "art/platform/menu/v4_concept_map_fr_eu_2.png",
                "art/platform/menu/v4_concept_map_fr_na_0.png",
                "art/platform/menu/v4_concept_map_fr_na_1.png",
                "art/platform/menu/v4_concept_map_fr_na_2.png",
                "art/platform/menu/v4_concept_map_fr_oc_0.png",
                "art/platform/menu/v4_concept_map_fr_oc_1.png",
                "art/platform/menu/v4_concept_map_fr_oc_2.png",
                "art/platform/menu/v4_concept_map_fr_sa_0.png",
                "art/platform/menu/v4_concept_map_fr_sa_1.png",
                "art/platform/menu/v4_concept_map_fr_sa_2.png",
                "art/platform/menu/v4_concept_popup_body.png",
                "art/platform/menu/v4_concept_popup_body_edge.png",
                "art/platform/menu/v4_dim.png",
                "art/platform/menu/v4_dim_edge.png",
                "art/platform/menu/v4_frame_bottom.png",
                "art/platform/menu/v4_frame_bottom_edge.png",
                "art/platform/menu/v4_frame_fill.png",
                "art/platform/menu/v4_frame_fill_edge.png",
                "art/platform/menu/v4_frame_fill_tall.png",
                "art/platform/menu/v4_frame_fill_tall_edge.png",
                "art/platform/menu/v4_frame_left.png",
                "art/platform/menu/v4_frame_right.png",
                "art/platform/menu/v4_frame_top.png",
                "art/platform/menu/v4_frame_top_edge.png",
                "art/platform/menu/v4_header.png",
                "art/platform/menu/v4_header_edge.png",
                "art/platform/menu/v4_header_tall.png",
                "art/platform/menu/v4_header_tall_edge.png",
                "art/platform/menu/v4_icon_alerts.png",
                "art/platform/menu/v4_icon_auto_requeue.png",
                "art/platform/menu/v4_icon_chat.png",
                "art/platform/menu/v4_icon_chat_filter.png",
                "art/platform/menu/v4_icon_friend_alerts.png",
                "art/platform/menu/v4_icon_friend_requests.png",
                "art/platform/menu/v4_icon_gameplay.png",
                "art/platform/menu/v4_icon_general.png",
                "art/platform/menu/v4_icon_global_chat.png",
                "art/platform/menu/v4_icon_language.png",
                "art/platform/menu/v4_icon_match_sound.png",
                "art/platform/menu/v4_icon_mention_sound.png",
                "art/platform/menu/v4_icon_particles.png",
                "art/platform/menu/v4_icon_party_invites.png",
                "art/platform/menu/v4_icon_party_voice.png",
                "art/platform/menu/v4_icon_private_messages.png",
                "art/platform/menu/v4_icon_region.png",
                "art/platform/menu/v4_icon_region_preference.png",
                "art/platform/menu/v4_icon_sidebar.png",
                "art/platform/menu/v4_icon_social.png",
                "art/platform/menu/v4_icon_voice.png",
                "art/platform/menu/v4_icon_voice_hints.png",
                "art/platform/menu/v4_inventory_bottom_left.png",
                "art/platform/menu/v4_inventory_bottom_right.png",
                "art/platform/menu/v4_inventory_top_left.png",
                "art/platform/menu/v4_inventory_top_right.png",
                "art/platform/menu/v4_language_chevron.png",
                "art/platform/menu/v4_language_option.png",
                "art/platform/menu/v4_language_selected.png",
                "art/platform/menu/v4_language_wide.png",
                "art/platform/menu/v4_language_wide_selected.png",
                "art/platform/menu/v4_map_backdrop.png",
                "art/platform/menu/v4_map_backdrop_edge.png",
                "art/platform/menu/v4_material_close.png",
                "art/platform/menu/v4_material_header.png",
                "art/platform/menu/v4_material_header_edge.png",
                "art/platform/menu/v4_material_language.png",
                "art/platform/menu/v4_material_language_medium.png",
                "art/platform/menu/v4_material_language_wide.png",
                "art/platform/menu/v4_material_mode_automatic.png",
                "art/platform/menu/v4_material_mode_check_dark.png",
                "art/platform/menu/v4_material_mode_wide_automatic.png",
                "art/platform/menu/v4_material_mode_wide_manual.png",
                "art/platform/menu/v4_material_popup_selected_gold.png",
                "art/platform/menu/v4_material_mode_manual.png",
                "art/platform/menu/v4_material_popup_header.png",
                "art/platform/menu/v4_material_popup_header_edge.png",
                "art/platform/menu/v4_material_popup_option.png",
                "art/platform/menu/v4_material_popup_selected.png",
                "art/platform/menu/v4_material_tab.png",
                "art/platform/menu/v4_material_tab_selected.png",
                "art/platform/menu/v4_material_tab_short.png",
                "art/platform/menu/v4_material_tab_short_selected.png",
                "art/platform/menu/v4_material_tab_square32.png",
                "art/platform/menu/v4_material_tab_square32_selected.png",
                "art/platform/menu/v4_material_top.png",
                "art/platform/menu/v4_material_top_edge.png",
                "art/platform/menu/v4_material_top_left.png",
                "art/platform/menu/v4_material_top_right.png",
                "art/platform/menu/v4_mode_automatic.png",
                "art/platform/menu/v4_mode_check.png",
                "art/platform/menu/v4_mode_manual.png",
                "art/platform/menu/v4_padded_card_108.png",
                "art/platform/menu/v4_padded_card_108_edge.png",
                "art/platform/menu/v4_padded_card_117.png",
                "art/platform/menu/v4_padded_card_117_edge.png",
                "art/platform/menu/v4_padded_card_126.png",
                "art/platform/menu/v4_padded_card_126_edge.png",
                "art/platform/menu/v4_padded_card_135.png",
                "art/platform/menu/v4_padded_card_135_edge.png",
                "art/platform/menu/v4_padded_card_144.png",
                "art/platform/menu/v4_padded_card_144_edge.png",
                "art/platform/menu/v4_padded_card_153.png",
                "art/platform/menu/v4_padded_card_153_edge.png",
                "art/platform/menu/v4_padded_card_162.png",
                "art/platform/menu/v4_padded_card_162_edge.png",
                "art/platform/menu/v4_padded_card_171.png",
                "art/platform/menu/v4_padded_card_171_edge.png",
                "art/platform/menu/v4_padded_card_180.png",
                "art/platform/menu/v4_padded_card_180_edge.png",
                "art/platform/menu/v4_padded_card_189.png",
                "art/platform/menu/v4_padded_card_189_edge.png",
                "art/platform/menu/v4_padded_card_198.png",
                "art/platform/menu/v4_padded_card_198_edge.png",
                "art/platform/menu/v4_padded_card_207.png",
                "art/platform/menu/v4_padded_card_207_edge.png",
                "art/platform/menu/v4_padded_card_216.png",
                "art/platform/menu/v4_padded_card_216_edge.png",
                "art/platform/menu/v4_padded_card_225.png",
                "art/platform/menu/v4_padded_card_225_edge.png",
                "art/platform/menu/v4_padded_card_234.png",
                "art/platform/menu/v4_padded_card_234_edge.png",
                "art/platform/menu/v4_padded_card_243.png",
                "art/platform/menu/v4_padded_card_243_edge.png",
                "art/platform/menu/v4_padded_card_252.png",
                "art/platform/menu/v4_padded_card_252_edge.png",
                "art/platform/menu/v4_padded_card_36.png",
                "art/platform/menu/v4_padded_card_36_edge.png",
                "art/platform/menu/v4_padded_card_45.png",
                "art/platform/menu/v4_padded_card_45_edge.png",
                "art/platform/menu/v4_padded_card_54.png",
                "art/platform/menu/v4_padded_card_54_edge.png",
                "art/platform/menu/v4_padded_card_63.png",
                "art/platform/menu/v4_padded_card_63_edge.png",
                "art/platform/menu/v4_padded_card_72.png",
                "art/platform/menu/v4_padded_card_72_edge.png",
                "art/platform/menu/v4_padded_card_81.png",
                "art/platform/menu/v4_padded_card_81_edge.png",
                "art/platform/menu/v4_padded_card_90.png",
                "art/platform/menu/v4_padded_card_90_edge.png",
                "art/platform/menu/v4_padded_card_99.png",
                "art/platform/menu/v4_padded_card_99_edge.png",
                "art/platform/menu/v4_padded_card_band.png",
                "art/platform/menu/v4_padded_card_band_edge.png",
                "art/platform/menu/v4_tab.png",
                "art/platform/menu/v4_tab_selected.png",
                "art/platform/menu/v4_vanilla_toggle_off.png",
                "art/platform/menu/v4_vanilla_toggle_on.png",
            )
        val APPROVED_PLATFORM_IMAGES =
            setOf(
                "art/platform/pack.png",
                "art/platform/welcome/logo.png",
                "art/platform/frames/hover.png",
                "art/platform/icons/back.png",
                "art/platform/icons/blank.png",
                "art/platform/icons/close.png",
                "art/platform/icons/next.png",
                "art/platform/menu/arrow_left.png",
                "art/platform/menu/arrow_right.png",
                "art/platform/menu/card_af.png",
                "art/platform/menu/card_as.png",
                "art/platform/menu/card_eu.png",
                "art/platform/menu/card_na.png",
                "art/platform/menu/card_oc.png",
                "art/platform/menu/card_sa.png",
                "art/platform/menu/divider.png",
                "art/platform/menu/hit_1.png",
                "art/platform/menu/hit_128.png",
                "art/platform/menu/hit_16.png",
                "art/platform/menu/hit_2.png",
                "art/platform/menu/hit_256.png",
                "art/platform/menu/hit_32.png",
                "art/platform/menu/hit_4.png",
                "art/platform/menu/hit_64.png",
                "art/platform/menu/hit_8.png",
                "art/platform/menu/icon_globe.png",
                "art/platform/menu/icon_hand.png",
                "art/platform/menu/icon_signal.png",
                "art/platform/menu/map2_af.png",
                "art/platform/menu/map2_as.png",
                "art/platform/menu/map2_as_picked.png",
                "art/platform/menu/map2_eu.png",
                "art/platform/menu/map2_eu_picked.png",
                "art/platform/menu/map2_na.png",
                "art/platform/menu/map2_na_picked.png",
                "art/platform/menu/map2_oc.png",
                "art/platform/menu/map2_oc_picked.png",
                "art/platform/menu/map2_sa.png",
                "art/platform/menu/map3_af.png",
                "art/platform/menu/map3_as.png",
                "art/platform/menu/map3_as_picked.png",
                "art/platform/menu/map3_eu.png",
                "art/platform/menu/map3_eu_picked.png",
                "art/platform/menu/map3_na.png",
                "art/platform/menu/map3_na_picked.png",
                "art/platform/menu/map3_oc.png",
                "art/platform/menu/map3_oc_picked.png",
                "art/platform/menu/map3_sa_picked.png",
                "art/platform/menu/map3_af_picked.png",
                "art/platform/menu/map3_sa.png",
                "art/platform/menu/map_af.png",
                "art/platform/menu/map_as.png",
                "art/platform/menu/map_as_picked.png",
                "art/platform/menu/map_eu.png",
                "art/platform/menu/map_eu_picked.png",
                "art/platform/menu/map_na.png",
                "art/platform/menu/map_na_picked.png",
                "art/platform/menu/map_oc.png",
                "art/platform/menu/map_oc_picked.png",
                "art/platform/menu/map_sa.png",
                "art/platform/menu/map_sea.png",
                "art/platform/menu/map_sea3_l.png",
                "art/platform/menu/map_sea3_r.png",
                "art/platform/menu/map_sea_l.png",
                "art/platform/menu/map_sea_r.png",
                "art/platform/menu/map_zone.png",
                "art/platform/menu/nav_button.png",
                "art/platform/menu/nav_panel.png",
                "art/platform/menu/nav_panel_2.png",
                "art/platform/menu/nav_panel_3.png",
                "art/platform/menu/nav_selected.png",
                "art/platform/menu/compass_badge_0.png",
                "art/platform/menu/compass_badge_1.png",
                "art/platform/menu/compass_battlegrounds_detail_left.png",
                "art/platform/menu/compass_battlegrounds_detail_right.png",
                "art/platform/menu/compass_battlegrounds_featured.png",
                "art/platform/menu/compass_battlegrounds_small.png",
                "art/platform/menu/compass_battlegrounds_wide_left.png",
                "art/platform/menu/compass_battlegrounds_wide_right.png",
                "art/platform/menu/compass_bedwars_detail_left.png",
                "art/platform/menu/compass_bedwars_detail_right.png",
                "art/platform/menu/hub_source_bedwars.png",
                "art/platform/menu/hub_source_city.png",
                "art/platform/menu/hub_source_duel.png",
                "art/platform/menu/hub_source_getdown.png",
                "art/platform/menu/hub_source_survivalgames.png",
                "art/platform/menu/hub_source_worlds.png",
                "art/platform/menu/compass_bedwars_featured.png",
                "art/platform/menu/compass_bedwars_small.png",
                "art/platform/menu/compass_bedwars_wide_left.png",
                "art/platform/menu/compass_bedwars_wide_right.png",
                "art/platform/menu/compass_duel_detail_left.png",
                "art/platform/menu/compass_duel_detail_right.png",
                "art/platform/menu/compass_duel_featured.png",
                "art/platform/menu/compass_duel_small.png",
                "art/platform/menu/compass_duel_wide_left.png",
                "art/platform/menu/compass_duel_wide_right.png",
                "art/platform/menu/compass_fallback_detail_left.png",
                "art/platform/menu/compass_fallback_detail_right.png",
                "art/platform/menu/compass_fallback_featured.png",
                "art/platform/menu/compass_fallback_small.png",
                "art/platform/menu/compass_fallback_wide_left.png",
                "art/platform/menu/compass_fallback_wide_right.png",
                "art/platform/menu/compass_choice_bedwars_0.png",
                "art/platform/menu/compass_choice_bedwars_1.png",
                "art/platform/menu/compass_choice_duel_0.png",
                "art/platform/menu/compass_choice_duel_1.png",
                "art/platform/menu/compass_choice_getdown_0.png",
                "art/platform/menu/compass_choice_getdown_1.png",
                "art/platform/menu/compass_choice_keystone_0.png",
                "art/platform/menu/compass_choice_keystone_1.png",
                "art/platform/menu/compass_choice_survivalgames_0.png",
                "art/platform/menu/compass_choice_survivalgames_1.png",
                "art/platform/menu/compass_kit_0.png",
                "art/platform/menu/compass_kit_1.png",
                "art/platform/menu/compass_kit_2.png",
                "art/platform/menu/compass_kit_3.png",
                "art/platform/menu/compass_kit_4.png",
                "art/platform/menu/compass_kit_5.png",
                "art/platform/menu/compass_kit_6.png",
                "art/platform/menu/compass_kit_7.png",
                "art/platform/menu/compass_kit_8.png",
                "art/platform/menu/compass_kit_long.png",
                "art/platform/menu/compass_fill.png",
                "art/platform/menu/compass_getdown_detail_left.png",
                "art/platform/menu/compass_getdown_detail_right.png",
                "art/platform/menu/compass_getdown_featured.png",
                "art/platform/menu/compass_getdown_small.png",
                "art/platform/menu/compass_getdown_wide_left.png",
                "art/platform/menu/compass_getdown_wide_right.png",
                "art/platform/menu/compass_goal_183.png",
                "art/platform/menu/compass_goal_186.png",
                "art/platform/menu/compass_keystone_detail_left.png",
                "art/platform/menu/compass_keystone_detail_right.png",
                "art/platform/menu/compass_keystone_featured.png",
                "art/platform/menu/compass_keystone_small.png",
                "art/platform/menu/compass_keystone_wide_left.png",
                "art/platform/menu/compass_keystone_wide_right.png",
                "art/platform/menu/compass_survivalgames_detail_left.png",
                "art/platform/menu/compass_survivalgames_detail_right.png",
                "art/platform/menu/compass_survivalgames_featured.png",
                "art/platform/menu/compass_survivalgames_small.png",
                "art/platform/menu/compass_survivalgames_wide_left.png",
                "art/platform/menu/compass_survivalgames_wide_right.png",
                "art/platform/menu/selector_clock.png",
                "art/platform/menu/selector_globe.png",
                "art/platform/menu/selector_seal.png",
                "art/platform/menu/selector_ticket.png",
                "art/platform/menu/selector_ticket_current.png",
                "art/platform/menu/selector_ticket_here.png",
                "art/platform/menu/panel.png",
                "art/platform/menu/pill_1.png",
                "art/platform/menu/pill_128.png",
                "art/platform/menu/pill_16.png",
                "art/platform/menu/pill_2.png",
                "art/platform/menu/pill_32.png",
                "art/platform/menu/pill_4.png",
                "art/platform/menu/pill_64.png",
                "art/platform/menu/pill_8.png",
                "art/platform/menu/pill_l.png",
                "art/platform/menu/pill_r.png",
                "art/platform/menu/region_panel.png",
                "art/platform/menu/region_panel_l.png",
                "art/platform/menu/region_panel_r.png",
                "art/platform/menu/row.png",
                "art/platform/menu/row_tall_l.png",
                "art/platform/menu/row_tall_r.png",
                "art/platform/menu/row_wide_l.png",
                "art/platform/menu/row_wide_r.png",
                "art/platform/menu/settings_panel.png",
                "art/platform/menu/settings_panel_2.png",
                "art/platform/menu/tabs_content_3_l.png",
                "art/platform/menu/tabs_content_3_r.png",
                "art/platform/menu/tabs_content_panel.png",
                "art/platform/menu/toggle_off.png",
                "art/platform/menu/toggle_on.png",
                "art/platform/panels/menu.png",
                "art/platform/tab/badge_left.png",
                "art/platform/tab/badge_middle.png",
                "art/platform/tab/badge_right.png",
                "art/platform/tab/logo.png",
                "art/platform/chat/logo.png",
                "art/platform/chat/system-badges/friends.png",
                "art/platform/chat/system-badges/party.png",
                "art/platform/chat/system-badges/match.png",
                "art/platform/chat/system-badges/story.png",
                "art/platform/sidebar/wordmark-source.png",
                "art/platform/tooltips/default_bg.png",
                "art/platform/tooltips/default_frame.png",
            )
        val ALLOWED_CONTENT_ART_FILES =
            setOf(
                ".gitkeep",
                "LICENSE",
                "models/editor/marker.json",
                "models/npc_bodies/editor/guide.json",
                "particles/scene/happy_villager.json",
            )
    }
}
