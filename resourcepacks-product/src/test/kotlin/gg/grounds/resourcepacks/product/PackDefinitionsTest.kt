package gg.grounds.resourcepacks.product

import gg.grounds.resourcepack.api.ByteArrayEntrySource
import gg.grounds.resourcepack.api.PackFormat
import gg.grounds.resourcepack.api.VanillaPathPolicy
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PackDefinitionsTest {
    @Test
    fun `product graph is the locked required two-pack stack`() {
        val packs = ProductGraph.packs

        assertEquals(
            listOf(
                ExpectedPack(
                    0,
                    PackRole.CONTENT,
                    "grounds-content",
                    UUID.fromString("44591d5b-71f5-5c2a-a5b2-d3ee7be47e53"),
                    VanillaPathPolicy.FORBID,
                ),
                ExpectedPack(
                    1,
                    PackRole.PLATFORM,
                    "grounds-platform",
                    UUID.fromString("8da7cffe-bb04-55e0-9868-7789ce5de362"),
                    VanillaPathPolicy.ALLOW_CLAIMED,
                ),
            ),
            packs.map {
                ExpectedPack(it.order, it.role, it.id, it.uuid, it.definition.policy.vanillaPaths)
            },
        )
        assertTrue(packs.all { it.required })
        assertTrue(packs.all { it.definition.format == PackFormat(104) })
        assertEquals(
            listOf(ContentContribution.id.toString(), "grounds:npc-models"),
            packs.first().contributions.map { it.id.toString() },
        )
        assertEquals(2, packs.last().contributions.size)
    }

    @Test
    fun `content contribution pins the two scene bootstrap models as byte-backed entries`() {
        val contribution =
            ProductGraph.packs.first().contributions.first { it.id == ContentContribution.id }

        assertEquals(
            listOf(
                "assets/grounds/models/editor/marker.json",
                "assets/grounds/models/npc_bodies/editor/guide.json",
                "assets/grounds/particles/scene/happy_villager.json",
                "assets/grounds/legal/content.txt",
            ),
            contribution.entries.map { it.path.value },
        )
        assertTrue(contribution.entries.all { it.source is ByteArrayEntrySource })
        assertEquals(emptySet(), contribution.vanillaClaims)
        assertEquals(emptySet(), contribution.requires)
        assertEquals(emptySet(), contribution.provides)
    }

    @Test
    fun `platform vanilla paths have same-owner exact claims`() {
        val contribution =
            ProductGraph.packs.last().contributions.single {
                it.id.toString() != "grounds:dialogue"
            }
        val vanillaEntries =
            contribution.entries
                .map { it.path.toString() }
                .filter { it.startsWith("assets/minecraft/") }
                .toSet()
        val claims = contribution.vanillaClaims.map { it.path.toString() }.toSet()

        assertEquals(vanillaEntries, claims)
    }

    private data class ExpectedPack(
        val order: Int,
        val role: PackRole,
        val id: String,
        val uuid: UUID,
        val vanillaPolicy: VanillaPathPolicy,
    )
}
