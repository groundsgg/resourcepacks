package gg.grounds.resourcepacks.product

import gg.grounds.resourcepack.api.PackEntry
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ObjectNode

/**
 * The dialog title is outside the scroll clip. Reuse the menu bitmaps there, at the same nine-pixel
 * baselines as the inert background in DialogCanvas.
 */
internal object PopupFonts {
    private const val ROOT = "assets/grounds/font/"
    private val mapper = JsonMapper.builder().build()
    private val art =
        setOf(
            "inventory",
            "frame",
            "tab_square",
            "material_header",
            "material_close",
            "material_top",
            "material_language",
            "frame_fill",
        )

    fun entries(source: List<PackEntry>): List<PackEntry> = buildList {
        for (entry in source) {
            val path = entry.path.value
            if (!path.startsWith("${ROOT}menu/") || !path.endsWith(".json")) continue
            val name = path.substringAfterLast('/').removeSuffix(".json")
            if (
                name.startsWith("concept_") && !name.matches(Regex("concept_(header|hint|label)_4"))
            )
                continue
            if (
                !name.startsWith("concept_") &&
                    name !in
                        setOf("art", "compass", "compass_title", "selector", "current_art", "hub")
            )
                continue
            val providers =
                entry.source
                    .openStream()
                    .use { mapper.readTree(it).get("providers") }
                    .filter { p ->
                        val file = p.get("file")?.asString().orEmpty()
                        when (name) {
                            "art" ->
                                art.any { it in file } &&
                                    p.get("chars").first().asString().first().code.let {
                                        it / 16 in
                                            setOf(
                                                0xe5a,
                                                0xe96,
                                                0xe97,
                                                0xe98,
                                                0xea0,
                                                0xea1,
                                                0xf16,
                                                0xf1e,
                                                0xf1f,
                                                0xf22,
                                                0xf23,
                                                0xf24,
                                                0xf25,
                                                0xf28,
                                                0xf2b,
                                                0xf68,
                                                0xf69,
                                            )
                                    }
                            "current_art" ->
                                p.get("chars").first().asString().first().code / 16 in
                                    setOf(0xe02, 0xe04, 0xe07, 0xe09, 0xe10, 0xe18, 0xe1b)
                            "selector" -> "globe" in file
                            else -> true
                        }
                    }
            fun emit(key: String, offset: Int) {
                val list = mapper.createArrayNode()
                for (p in providers) {
                    val node = (p as ObjectNode).deepCopy()
                    node.get("ascent")?.let { node.put("ascent", it.asInt() - offset) }
                    list.add(node)
                }
                val bytes = mapper.writeValueAsBytes(mapOf("providers" to list))
                add(PackEntry.bytes("${ROOT}popup/$key.json", bytes))
            }
            if (name == "compass") emit("footer", 36)
            // Covers full overview with featured cards, paging, feedback and search.
            for (row in 0 until 48) {
                if (name == "selector" && row !in 4..8) continue
                emit("$row/menu/$name", 54 + row * 9)
            }
        }
    }
}
