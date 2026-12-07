package gg.grounds.resourcepacks.product

import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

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
