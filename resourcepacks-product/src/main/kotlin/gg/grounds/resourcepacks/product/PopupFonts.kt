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
                name.startsWith("concept_") &&
                    !name.matches(Regex("concept_(header|hint|label)_[147]"))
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
                            "art" -> art.any { it in file }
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
