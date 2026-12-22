package gg.grounds.resourcepacks.product

import java.io.ByteArrayInputStream
import java.util.Properties
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import tools.jackson.databind.json.JsonMapper

class DialogueContributionTest {
    @Test
    fun `every pinned dialogue effect resolves its vertex shader on 26_4`() {
        val contribution = DialogueContribution.create()
        val entries = contribution.entries.associateBy { it.path.value }
        val mapper = JsonMapper.builder().build()
        val effects = entries.filterKeys { it.startsWith("assets/dialogue/post_effect/") }
        assertTrue("assets/dialogue/post_effect/vignette_250_enter_a.json" in effects)
        for ((path, effect) in effects) {
            val passes = effect.source.openStream().use { mapper.readTree(it) }.get("passes")
            assertTrue(passes.size() > 0, path)
            for (pass in passes) {
                val (namespace, name) = pass.get("vertex_shader").asString().split(":")
                val vertex = "assets/$namespace/shaders/$name.vsh"
                val entry = assertNotNull(entries[vertex], "$path requires $vertex")
                assertTrue(contribution.vanillaClaims.any { it.path.value == vertex })
                val source = entry.source.openStream().bufferedReader().use { it.readText() }
                assertTrue("#include <minecraft:fullscreen_triangle.glsl>" in source)
                assertTrue("fullscreen_triangle_position()" in source)
            }
        }
    }

    @Test
    fun `Guide speech event resolves every sample in the assembled contribution`() {
        val base = "/grounds-dialogue/grounds-26.3/"
        val mapper = JsonMapper.builder().build()
        val manifest =
            mapper.readTree(checkNotNull(javaClass.getResourceAsStream(base + "manifest.json")))
        assertEquals(624, manifest.get("files").size())
        val sounds =
            mapper.readTree(
                checkNotNull(javaClass.getResourceAsStream(base + "assets/dialogue/sounds.json"))
            )
        val event = sounds.get("guide/speech")
        assertEquals(10, event.get("sounds").size())
        event.get("sounds").forEach { sample ->
            val (namespace, path) = sample.get("name").asString().split(":", limit = 2)
            assertEquals("dialogue", namespace)
            assertTrue(manifest.get("files").has("assets/$namespace/sounds/$path.ogg"))
            assertEquals(false, sample.get("stream").asBoolean())
        }
        val timing =
            mapper.readTree(
                checkNotNull(
                    javaClass.getResourceAsStream(base + "assets/dialogue/guide/voice-bank.json")
                )
            )
        assertEquals(2, timing.get("schemaVersion").asInt())
        assertEquals(17, timing.get("clips").size())
        for ((category, names) in
            mapOf(
                "speech" to
                    (listOf("bwa", "li", "bup", "wee", "mwa") + (6..10).map { "v%02d".format(it) }),
                "greeting" to listOf("hello01", "hello02"),
                "farewell" to listOf("bye01", "bye02"),
                "ending" to listOf("end01", "end02", "end03"),
            )) {
            assertEquals(names.size, sounds.get("guide/$category").get("sounds").size())
            for (name in names) {
                val alias = sounds.get("guide/$category/$name").get("sounds")
                val clip = timing.get("clips").get(name)
                assertEquals(category, clip.get("kind").asString())
                val duration = clip.get("durationMillis").asInt()
                assertTrue(
                    duration in
                        when (category) {
                            "speech" -> 600..1800
                            "ending" -> 300..600
                            else -> 450..1100
                        }
                )
                assertEquals(1, alias.size())
                assertEquals("dialogue:guide/$name", alias.get(0).get("name").asString())
                assertTrue(manifest.get("files").has("assets/dialogue/sounds/guide/$name.ogg"))
            }
        }
        DialogueContribution.create()
    }

    @Test
    fun `imported control glyphs have native and hud providers with matching metrics`() {
        val base = "/grounds-dialogue/grounds-26.3/"
        fun read(name: String) =
            checkNotNull(javaClass.getResourceAsStream(base + name)) {
                    "Missing imported dialogue asset: $name"
                }
                .use { it.readBytes() }

        val mapper = JsonMapper.builder().build()
        val manifest = mapper.readTree(read("manifest.json"))
        val imagePath = "assets/dialogue/textures/font/controls.png"
        val metricsPath = "assets/dialogue/control_glyphs.properties"
        assertTrue(manifest.get("files").has(imagePath), imagePath)
        assertTrue(manifest.get("files").has(metricsPath), metricsPath)

        val image = assertNotNull(ImageIO.read(ByteArrayInputStream(read(imagePath))))
        assertEquals(64, image.width)
        assertEquals(256, image.height)

        val expectedCharacters = "\uE790\uE791\uE792\uE793"
        val fonts = listOf("assets/dialogue/font/a_0.json", "assets/dialogue/font/hud_a_0.json")
        fonts.forEach { path ->
            val font = mapper.readTree(read(path))
            val controlProvider =
                font.get("providers").firstOrNull { provider ->
                    provider.get("file")?.asString() == "dialogue:font/controls.png"
                }
            val provider = assertNotNull(controlProvider, "$path control glyph provider")
            assertEquals(
                expectedCharacters,
                provider.get("chars").get(0).asString(),
                "$path control glyph codepoints",
            )
        }

        val metrics = Properties().apply { load(ByteArrayInputStream(read(metricsPath))) }
        assertEquals("1", metrics.getProperty("schemaVersion"))
        for (codepoint in 0xE790..0xE793) {
            assertEquals("13", metrics.getProperty("native.advance.$codepoint"))
            assertEquals("1.0,11.0", metrics.getProperty("native.ink.$codepoint"))
            assertEquals("10", metrics.getProperty("hud.advance.$codepoint"))
            assertEquals("0.75,8.25", metrics.getProperty("hud.ink.$codepoint"))
        }
    }

    @Test
    fun `dialogue bundle declares verified assets and Grounds palette`() {
        val base = "/grounds-dialogue/grounds-26.3/"
        fun read(name: String) =
            checkNotNull(javaClass.getResourceAsStream(base + name)).use { it.readBytes() }
        val mapper = JsonMapper.builder().build()
        val manifest = mapper.readTree(read("manifest.json"))
        val theme = mapper.readTree(read("theme.json"))
        assertEquals("grounds-26.3", manifest.get("profile").asString())
        assertEquals(manifest.get("pin").asString(), theme.get("assetPin").asString())
        assertEquals("F3F0EA", theme.get("text").asString())
        assertEquals("C1B9AA", theme.get("secondary").asString())
        assertEquals("E7B84B", theme.get("accent").asString())
        assertEquals(0.20, theme.get("vignetteStrength").asDouble())
        assertTrue(manifest.get("files").has("assets/dialogue/font-source/font-license.txt"))
        DialogueContribution.create()
    }

    @Test
    fun `imported bundle contains all four vignette fade strengths`() {
        val base = "/grounds-dialogue/grounds-26.3/"
        fun read(name: String) =
            checkNotNull(javaClass.getResourceAsStream(base + name)) {
                    "Missing imported dialogue asset: $name"
                }
                .use { it.readBytes() }
        val mapper = JsonMapper.builder().build()
        val manifest = mapper.readTree(read("manifest.json"))
        val strengths = listOf("0.03", "0.06", "0.09", "0.12")
        strengths.forEachIndexed { index, strength ->
            val suffix = index + 1
            val effectPath = "assets/dialogue/post_effect/vignette_fade_${suffix}.json"
            val shaderPath = "assets/dialogue/shaders/post/vignette_fade_${suffix}.fsh"
            assertTrue(manifest.get("files").has(effectPath), effectPath)
            assertTrue(manifest.get("files").has(shaderPath), shaderPath)
            val effect = mapper.readTree(read(effectPath))
            assertEquals(
                "dialogue:post/vignette_fade_${suffix}",
                effect.get("passes").get(0).get("fragment_shader").asString(),
            )
            val shader = String(read(shaderPath), Charsets.UTF_8)
            assertTrue(shader.contains("scene.rgb * (1.0 - ${strength} * edge)"), shaderPath)
        }
    }

    @Test
    fun `imported bundle contains native vignette clocks and paired effects`() {
        val base = "/grounds-dialogue/grounds-26.3/"
        fun read(name: String) =
            checkNotNull(javaClass.getResourceAsStream(base + name)) { name }.use { it.readBytes() }
        val mapper = JsonMapper.builder().build()
        val manifest = mapper.readTree(read("manifest.json"))
        for (bank in listOf("a", "b")) {
            for (mode in listOf("enter", "exit")) {
                val path = "assets/dialogue/post_effect/vignette_250_${mode}_${bank}.json"
                assertTrue(manifest.get("files").has(path), path)
                val effect = mapper.readTree(read(path))
                val clock = effect.get("targets").get("clock")
                assertEquals(1, clock.get("width").asInt())
                assertEquals(1, clock.get("height").asInt())
                assertTrue(clock.get("persistent").asBoolean())
                assertEquals(0, clock.get("clear_color").asInt())
                assertEquals(4, effect.get("passes").size())
                for (passIndex in 0..1) {
                    val uniforms =
                        effect.get("passes").get(passIndex).get("uniforms").get("FadeConfig")
                    val values =
                        (0 until uniforms.size()).associate { index ->
                            val value = uniforms.get(index)
                            value.get("name").asString() to value.get("value").asDouble()
                        }
                    assertEquals(5.0, values["DurationTicks"])
                    assertEquals(0.0, values["From"])
                    assertEquals(0.20, values["To"])
                    assertEquals(if (mode == "exit") 1.0 else 0.0, values["Inverse"])
                    assertEquals(setOf("DurationTicks", "From", "To", "Inverse"), values.keys)
                }
            }
        }
        for (name in listOf("vignette_state", "vignette_animated", "vignette_copy")) {
            assertTrue(manifest.get("files").has("assets/dialogue/shaders/post/$name.fsh"))
        }
        assertTrue(manifest.get("files").has("assets/dialogue/shaders/include/vignette_clock.glsl"))
        assertTrue(
            String(read("assets/dialogue/shaders/post/vignette_state.fsh"))
                .contains("#include <minecraft:globals.glsl>")
        )
    }

    @Test
    fun `every imported native dialogue glyph advance matches its atlas ink`() {
        val base = "/grounds-dialogue/grounds-26.3/"
        fun read(name: String) =
            checkNotNull(javaClass.getResourceAsStream(base + name)).use { it.readBytes() }
        val mapper = JsonMapper.builder().build()
        val manifest = mapper.readTree(read("manifest.json"))
        val glyphs = manifest.get("glyphs")
        assertEquals(200, glyphs.size())

        val atlas =
            assertNotNull(
                ImageIO.read(
                    ByteArrayInputStream(read("assets/dialogue/textures/font/letters.png"))
                )
            )
        assertEquals(256, atlas.width)
        assertEquals(0, atlas.width % 16)
        assertEquals(0, atlas.height % 256)

        glyphs
            .properties()
            .sortedBy { it.key.toInt() }
            .forEach { (codepoint, glyph) ->
                val character = "U+${codepoint.toInt().toString(16).uppercase().padStart(4, '0')}"
                val column = glyph.get("column").asInt()
                val row = glyph.get("row").asInt()
                val advance = glyph.get("advance").asInt()
                assertTrue(column in 0 until atlas.width / 16, "U+$codepoint column=$column")
                assertTrue(row in 0 until atlas.height / 256, "U+$codepoint row=$row")

                var rightmostAlpha = -1
                for (y in row * 256 until (row + 1) * 256) {
                    for (x in column * 16 until (column + 1) * 16) {
                        if (atlas.getRGB(x, y) ushr 24 != 0) {
                            rightmostAlpha = maxOf(rightmostAlpha, x - column * 16)
                        }
                    }
                }

                if (rightmostAlpha < 0) {
                    assertEquals(advance, 1, "blank $character")
                } else {
                    assertEquals(advance, rightmostAlpha + 2, character)
                }
            }
    }

    @Test
    fun `fixed Guide messages resolve one recording with approved source identity`() {
        val base = "/grounds-dialogue/grounds-26.3/"
        val mapper = JsonMapper.builder().build()
        fun read(path: String) =
            checkNotNull(javaClass.getResourceAsStream(base + path)).use { it.readBytes() }
        val metadata = mapper.readTree(read("assets/dialogue/guide/utterances.json"))
        val sounds = mapper.readTree(read("assets/dialogue/sounds.json"))
        assertEquals("grounds:lobby-guide", metadata.get("dialogueId").asString())
        assertEquals("guide", metadata.get("speakerRole").asString())
        val expected =
            mapOf(
                "welcome" to "start",
                "games" to "games",
                "travel" to "travel",
                "orientation" to "orientation",
                "unavailable" to "menu_unavailable",
                "farewell" to "farewell",
            )
        assertEquals(expected.keys, metadata.get("messages").properties().map { it.key }.toSet())
        for ((key, node) in expected) {
            val row = metadata.get("messages").get(key)
            assertEquals(node, row.get("nodeId").asString())
            val sound = sounds.get("guide/language/v03/$key").get("sounds")
            assertEquals(1, sound.size())
            assertEquals("dialogue:guide/language/v03/$key", sound.get(0).get("name").asString())
            val bytes = read("assets/dialogue/sounds/guide/language/v03/$key.ogg")
            val hash =
                java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
                    "%02x".format(it)
                }
            assertEquals(hash, row.get("fileSha256").asString())
            assertEquals(
                setOf("de", "en"),
                row.get("expectedTextSha256").properties().map { it.key }.toSet(),
            )
        }
        DialogueContribution.create()
    }
}
