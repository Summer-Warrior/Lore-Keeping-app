package io.summerwarrior.loreweaver.data.importexport

import io.summerwarrior.loreweaver.data.model.LinkCategory
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreMediaRef
import io.summerwarrior.loreweaver.data.model.LoreMediaRefCodec
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.model.NodeCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class NotebookMergePlannerTest {

    @Test
    fun planMerge_assignsNonOverlappingNormalizedCoordinatesWithinBounds() {
        val incomingNodes = (1..12).map { index ->
            ImportedNotebookNode(
                title = "Chronicle Entry $index",
                nodeType = NodeCategory.LOCATION.name,
                summary = "Deep lore entry #$index"
            )
        }
        val bundle = NotebookImportBundle(
            worldName = "Aethelgard",
            formatDetected = NotebookBundleImporter.FORMAT_CANVAS_MARKDOWN,
            nodes = incomingNodes,
            links = emptyList()
        )

        val plan = NotebookMergePlanner.planMerge(
            bundle = bundle,
            existingNodes = listOf(
                LoreNode(id = "n0", title = "Existing Citadel", nodeType = NodeCategory.LOCATION.name)
            ),
            existingLinks = emptyList()
        )

        assertEquals(12, plan.creates.size)
        assertEquals(0, plan.updates.size)

        plan.creates.forEach { create ->
            assertTrue(
                "canvasX=${create.canvasX} out of [0.12f, 0.88f]",
                create.canvasX in 0.12f..0.88f
            )
            assertTrue(
                "canvasY=${create.canvasY} out of [0.12f, 0.88f]",
                create.canvasY in 0.12f..0.88f
            )
        }

        // Verify no two planned nodes overlap at identical coordinates
        for (i in plan.creates.indices) {
            for (j in i + 1 until plan.creates.size) {
                val a = plan.creates[i]
                val b = plan.creates[j]
                val distinct = abs(a.canvasX - b.canvasX) > 0.01f || abs(a.canvasY - b.canvasY) > 0.01f
                assertTrue(
                    "Nodes $i and $j overlapped at (${a.canvasX}, ${a.canvasY})",
                    distinct
                )
            }
        }
    }

    @Test
    fun planMerge_caseInsensitiveUpsertPreservesExistingVisualTraitsAndUnionsMediaRefs() {
        val existingPlate = LoreMediaRef(
            slot = "portrait",
            filename = "solaris_batch1.png",
            caption = "Batch 1 Portrait"
        )
        val existingNode = LoreNode(
            id = "node_solaris",
            worldName = "Aethelgard",
            nodeType = NodeCategory.CHARACTER.name,
            title = "Archon Solaris",
            subtitle = "Warden of the Spire",
            summary = "Original summary from Batch 1.",
            eraTag = "Third Astral Age",
            traits = "Immortal | Oathbound",
            visualTraits = "Tall obsidian armor | Radiant golden visor",
            speciesCode = "OFFICIAL:1026:Apex",
            mediaRefs = LoreMediaRefCodec.serializeList(listOf(existingPlate)),
            status = "Canon"
        )

        val batch2Plate = LoreMediaRef(
            slot = "anatomy_plate",
            filename = "solaris_batch2_armor.png",
            caption = "Batch 2 Armor Cross-Section"
        )
        val incomingUpdate = ImportedNotebookNode(
            title = "  archon solaris  ", // differing case & whitespace
            nodeType = NodeCategory.CHARACTER.name,
            subtitle = "", // blank -> must preserve existing subtitle
            summary = "Expanded textbook chronicle from Batch 2.",
            eraTag = "", // blank -> must preserve existing eraTag
            traits = "Oathbound | Resonance Master",
            visualTraits = "", // blank -> must preserve existing visualTraits
            speciesCode = "", // blank -> must preserve existing speciesCode
            status = "Canon",
            media = listOf(batch2Plate)
        )

        val bundle = NotebookImportBundle(
            worldName = "Aethelgard",
            formatDetected = NotebookBundleImporter.FORMAT_JSON_NOTEBOOK_V1,
            nodes = listOf(incomingUpdate),
            links = emptyList()
        )

        val plan = NotebookMergePlanner.planMerge(
            bundle = bundle,
            existingNodes = listOf(existingNode),
            existingLinks = emptyList()
        )

        assertEquals(0, plan.creates.size)
        assertEquals(1, plan.updates.size)

        val merged = plan.updates.single().merged
        assertEquals("node_solaris", merged.id)
        assertEquals("Warden of the Spire", merged.subtitle)
        assertEquals("Third Astral Age", merged.eraTag)
        assertEquals("OFFICIAL:1026:Apex", merged.speciesCode)
        assertEquals("Tall obsidian armor | Radiant golden visor", merged.visualTraits)
        assertEquals("Expanded textbook chronicle from Batch 2.", merged.summary)
        assertTrue(merged.traits.contains("Immortal"))
        assertTrue(merged.traits.contains("Resonance Master"))

        val mergedMedia = merged.parsedMediaRefs
        assertEquals(2, mergedMedia.size)
        assertEquals("solaris_batch1.png", mergedMedia[0].filename)
        assertEquals("solaris_batch2_armor.png", mergedMedia[1].filename)
    }

    @Test
    fun planMerge_preservesCrossBatchLinksAndSkipsExistingDuplicates() {
        val existingNodes = listOf(
            LoreNode(id = "n_alpha", title = "Vaelor", nodeType = NodeCategory.CHARACTER.name),
            LoreNode(id = "n_beta", title = "Glass Citadel", nodeType = NodeCategory.LOCATION.name)
        )
        val existingLinks = listOf(
            LoreLink(
                id = "l_existing",
                sourceNodeId = "n_alpha",
                targetNodeId = "n_beta",
                relationLabel = "Guards",
                relationType = LinkCategory.GEOGRAPHIC.name
            )
        )

        val bundle = NotebookImportBundle(
            worldName = "Aethelgard",
            formatDetected = NotebookBundleImporter.FORMAT_CANVAS_MARKDOWN,
            nodes = listOf(
                ImportedNotebookNode(
                    title = "Shard Relic",
                    nodeType = NodeCategory.ARTIFACT.name,
                    summary = "Forged inside the Glass Citadel."
                )
            ),
            links = listOf(
                // Duplicate of existing link (case-insensitive) -> must be skipped
                ImportedNotebookLink(
                    sourceTitle = "vaelor",
                    targetTitle = "GLASS CITADEL",
                    relationLabel = "guards",
                    relationType = LinkCategory.GEOGRAPHIC.name
                ),
                // Cross-batch link (new node -> existing node) -> must be preserved
                ImportedNotebookLink(
                    sourceTitle = "Shard Relic",
                    targetTitle = "Glass Citadel",
                    relationLabel = "Forged at",
                    relationType = LinkCategory.LORE_BINDING.name,
                    notes = "Created during the First Resonance."
                ),
                // Duplicate within the same incoming batch -> must be skipped
                ImportedNotebookLink(
                    sourceTitle = "shard relic",
                    targetTitle = "glass citadel",
                    relationLabel = "Forged at",
                    relationType = LinkCategory.LORE_BINDING.name
                ),
                // Link targeting an unknown/missing node -> filtered out
                ImportedNotebookLink(
                    sourceTitle = "Shard Relic",
                    targetTitle = "Nonexistent Realm",
                    relationLabel = "Lost in",
                    relationType = LinkCategory.GEOGRAPHIC.name
                )
            )
        )

        val plan = NotebookMergePlanner.planMerge(
            bundle = bundle,
            existingNodes = existingNodes,
            existingLinks = existingLinks
        )

        assertEquals(1, plan.creates.size)
        assertEquals(0, plan.updates.size)
        assertEquals(1, plan.linksToCreate.size)
        assertEquals(2, plan.skippedDuplicateLinks)

        val createdLink = plan.linksToCreate.single()
        assertEquals("Shard Relic", createdLink.sourceTitle)
        assertEquals("Glass Citadel", createdLink.targetTitle)
        assertEquals("Forged at", createdLink.relationLabel)
        assertEquals(LinkCategory.LORE_BINDING.name, createdLink.relationType)
    }
}
