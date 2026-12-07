package gg.grounds.resourcepacks.product

import java.util.zip.ZipFile
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SettingsControlsPackTest {
    @Test
    fun `platform pack labels the settings shortcut and its screen in supported client languages`() {
        ProductGraph.secureReleaseInputs().use { secured ->
            val parent = java.nio.file.Files.createTempDirectory("settings-controls-pack-")
            val scratch = SecureOwnedDirectory.create(parent, ".settings-controls-pack-")
            try {
                val built = ReleasePackComposer.build(secured.packs, scratch, PackComposerHooks())
                val platform =
                    scratch.stablePath.resolve(
                        built.single { it.pack.role == PackRole.PLATFORM }.scratchFile
                    )
                ZipFile(platform.toFile()).use { zip ->
                    for ((path, size) in
                        mapOf(
                            "assets/minecraft/textures/gui/advancements/window.png" to 256,
                            "assets/grounds/textures/gui/settings_shortcut.png" to 16,
                        )) {
                        val entry = assertNotNull(zip.getEntry(path), path)
                        val image = zip.getInputStream(entry).use(ImageIO::read)
                        assertEquals(size, image.width, path)
                        assertEquals(size, image.height, path)
                        assertTrue(
                            (0 until size).all { y ->
                                (0 until size).all { x -> image.getRGB(x, y) ushr 24 == 0 }
                            },
                            "The shortcut must not flash a visible advancement surface: $path",
                        )
                    }
                    val mapper = tools.jackson.databind.json.JsonMapper()
                    mapOf(
                            "en_us" to "Settings",
                            "en_gb" to "Settings",
                            "de_de" to "Einstellungen",
                            "de_at" to "Einstellungen",
                            "fr_fr" to "Paramètres",
                            "es_es" to "Ajustes",
                        )
                        .forEach { (language, label) ->
                            val entry =
                                assertNotNull(zip.getEntry("assets/minecraft/lang/$language.json"))
                            val json = zip.getInputStream(entry).use { mapper.readTree(it) }
                            listOf("key.advancements", "gui.advancements").forEach { key ->
                                assertEquals(label, json[key]?.asString(), "$language/$key")
                            }
                        }
                }
            } finally {
                scratch.close()
                parent.toFile().deleteRecursively()
            }
        }
    }
}
