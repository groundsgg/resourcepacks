package gg.grounds.resourcepacks.product

import gg.grounds.resourcepack.api.PackEntry
import gg.grounds.resourcepack.api.PackPath
import gg.grounds.resourcepack.api.VanillaPathClaim
import java.security.MessageDigest

/**
 * Fonts and `gui` shaders for the plugin-player dialog-body settings menu.
 *
 * Font metadata and provenance are copied from plugin-player's `common/build/menu-pack/` output and
 * pinned by size and SHA-256. The GUI shaders retain their product-owned baseline bytes. Sprite
 * PNGs are platform artwork under `art/platform/menu/` and are pinned in [ProductGraph].
 */
internal object MenuPack {
    private const val RESOURCE_ROOT = "menu-pack/"

    /**
     * Vanilla `gui` core shaders that discard the 1px white focus outline a dialog body draws
     * through the custom-drawn menus. They are vanilla overrides, so they are claimed explicitly.
     */
    val vanillaClaims: Set<VanillaPathClaim> =
        setOf("assets/minecraft/shaders/core/gui.fsh", "assets/minecraft/shaders/core/gui.vsh")
            .map { VanillaPathClaim(PackPath.of(it)) }
            .toSet()

    fun entries(): List<PackEntry> =
        FILES.map { (path, expected) ->
            val bytes =
                MenuPack::class.java.getResourceAsStream(RESOURCE_ROOT + path)?.use {
                    it.readAllBytes()
                } ?: throw java.io.IOException("Missing menu pack resource: $path")
            val sha256 =
                MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
                    "%02x".format(it)
                }
            if (bytes.size.toLong() != expected.first || sha256 != expected.second) {
                throw java.io.IOException("Menu pack resource hash mismatch: $path")
            }
            PackEntry.bytes(path, bytes)
        }

    private val FILES: Map<String, Pair<Long, String>> =
        linkedMapOf(
            "assets/grounds/font/menu/art.json" to
                (247_786L to "2029e2ea02a6580a888b692a1ec96f2a250250124ed0f2b0662f57d047adb7f9"),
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
            "assets/minecraft/shaders/core/gui.fsh" to
                (2_764L to "1506b3752a3cfb99e02cf3c6c5e349d5dca70e09d2ea97fe8db1eca3f201522f"),
            "assets/minecraft/shaders/core/gui.vsh" to
                (3_927L to "be1cacd587abd7e2bb3dccefc9fbdb484cc83300079958bffbd0215bd05086c8"),
            "assets/grounds/licenses/vanilla-settings-texture-provenance.json" to
                (5_253L to "50c60d0fb3907568a0bb26014c92eb5e239e024a1f4ea56aabd933aa19e4459d"),
        )
}
