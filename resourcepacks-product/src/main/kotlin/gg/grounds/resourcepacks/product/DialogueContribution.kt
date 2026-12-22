package gg.grounds.resourcepacks.product

import gg.grounds.resourcepack.api.ContributionId
import gg.grounds.resourcepack.api.PackContribution
import gg.grounds.resourcepack.api.PackEntry
import gg.grounds.resourcepack.api.PackFormatRange
import gg.grounds.resourcepack.api.PackPath
import gg.grounds.resourcepack.api.VanillaPathClaim
import java.security.MessageDigest
import tools.jackson.databind.json.JsonMapper

/** Frozen library assets and the Grounds palette form one independently pinned contribution. */
internal object DialogueContribution {
    private const val BASE = "/grounds-dialogue/grounds-26.3/"
    // The pinned dialogue bundle still names screenquad. Minecraft 26.4 draws three vertices
    // and only provides screentriangle. Keep the imported asset bytes and their runtime pin intact.
    private const val SCREEN_QUAD = "assets/minecraft/shaders/core/screenquad.vsh"
    private val fullscreenVertex =
        """
        #version 330
        #extension GL_ARB_separate_shader_objects : require
        #include <minecraft:fullscreen_triangle.glsl>

        layout(location = 0) out vec2 texCoord;
        void main() {
            vec2 xy = fullscreen_triangle_position();
            texCoord = (xy + 1.0) * 0.5;
            gl_Position = vec4(xy, 0.0, 1.0);
        }
        """
            .trimIndent() + "\n"

    private val mapper = JsonMapper.builder().build()

    private fun resource(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream(BASE + name)) {
                "Missing dialogue resource: $name"
            }
            .use { it.readBytes() }

    fun create(): PackContribution {
        val manifest = resource("manifest.json")
        val metadata = mapper.readTree(manifest)
        check(metadata.get("profile").asString() == "grounds-26.3")
        val entries =
            metadata
                .get("files")
                .properties()
                .sortedBy { it.key }
                .map { (path, hash) ->
                    check(path.startsWith("assets/dialogue/") && !path.contains(".."))
                    val bytes = resource(path)
                    val digest =
                        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
                            "%02x".format(it)
                        }
                    check(digest == hash.asString()) { "Dialogue asset digest mismatch: $path" }
                    PackEntry.bytes(path, bytes)
                }
        return PackContribution(
            ContributionId.of("grounds:dialogue"),
            PackFormatRange(PackSetConstants.FORMAT, PackSetConstants.FORMAT),
            entries +
                listOf(
                    PackEntry.text(SCREEN_QUAD, fullscreenVertex),
                    PackEntry.bytes("assets/grounds/dialogue/manifest.json", manifest),
                    PackEntry.bytes("assets/grounds/dialogue/theme.json", resource("theme.json")),
                    PackEntry.bytes(
                        "assets/grounds/licenses/dialogue.txt",
                        checkNotNull(javaClass.getResourceAsStream("/grounds-dialogue/LICENSE"))
                            .use { it.readBytes() },
                    ),
                    PackEntry.bytes(
                        "assets/grounds/licenses/guide-voice-provenance.txt",
                        checkNotNull(
                                javaClass.getResourceAsStream(
                                    "/grounds-dialogue/GUIDE-VOICE-PROVENANCE.txt"
                                )
                            )
                            .use { it.readBytes() },
                    ),
                    PackEntry.bytes(
                        "assets/grounds/licenses/dialogue-notice.txt",
                        checkNotNull(javaClass.getResourceAsStream("/grounds-dialogue/NOTICE"))
                            .use { it.readBytes() },
                    ),
                ),
            setOf(VanillaPathClaim(PackPath.of(SCREEN_QUAD))),
            emptySet(),
            emptySet(),
        )
    }
}
