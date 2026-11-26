package com.example.data.export

import com.example.data.model.LinkCategory
import com.example.data.model.LoreLink
import com.example.data.model.LoreNode
import com.example.data.model.NodeCategory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldBibleExporterTest {

    private val sampleNodes = listOf(
        LoreNode(
            id = "char_1",
            userId = "admin_1",
            worldName = "Shattered Crown",
            nodeType = NodeCategory.CHARACTER.name,
            title = "Lyra Vance",
            subtitle = "Archivist of the Rift",
            summary = "Keeper of the \"Obsidian Codex\" referenced at https://example.org/wiki/lyra.\nCarries the astral key.",
            eraTag = "Third Eclipse",
            traits = "Eidetic Memory, Void-Touched, Strategist",
            status = "Canon"
        ),
        LoreNode(
            id = "species_1",
            userId = "admin_1",
            worldName = "Shattered Crown",
            nodeType = NodeCategory.SPECIES.name,
            title = "Aetherborn",
            subtitle = "Crystalline Nomads",
            summary = "Silicon-based wanderers attuned to ley-line resonance.",
            eraTag = "First Dawn",
            traits = "Bioluminescent, Telepathic",
            status = "Canon"
        ),
        LoreNode(
            id = "faction_1",
            userId = "admin_1",
            worldName = "Shattered Crown",
            nodeType = NodeCategory.FACTION.name,
            title = "Concordat of Ash",
            subtitle = "Ruling Syndicate",
            summary = "Governs the outer citadels through tariff ledgers.",
            eraTag = "Third Eclipse",
            traits = "Mercantile, Secretive",
            status = "Canon"
        ),
        LoreNode(
            id = "loc_1",
            userId = "admin_1",
            worldName = "Shattered Crown",
            nodeType = NodeCategory.LOCATION.name,
            title = "Spire of Glass",
            subtitle = "Floating Observatory",
            summary = "Suspended above the rift caldera. Source notes: https://docs.google.com/document/d/demo-spire",
            eraTag = "Second Age",
            traits = "Zero-Gravity Core, Ancient",
            status = "Canon"
        ),
        LoreNode(
            id = "law_1",
            userId = "admin_1",
            worldName = "Shattered Crown",
            nodeType = NodeCategory.UNIVERSAL_LAW.name,
            title = "Law of Entropy Debt",
            subtitle = "Conservation of Rift Energy",
            summary = "Every spell cast inside the Rift borrows heat from nearby matter.",
            eraTag = "Timeless",
            traits = "Irreversible, Thermodynamic",
            status = "Canon"
        ),
        LoreNode(
            id = "event_1",
            userId = "admin_1",
            worldName = "Shattered Crown",
            nodeType = NodeCategory.TIMELINE_EVENT.name,
            title = "Siege of the Spire",
            subtitle = "Turning Point",
            summary = "The Concordat attempted to seize the Spire of Glass.",
            eraTag = "Year 412",
            traits = "Catalyst, Betrayal",
            status = "Canon"
        )
    )

    private val sampleLinks = listOf(
        LoreLink(
            id = "link_1",
            userId = "admin_1",
            worldName = "Shattered Crown",
            sourceNodeId = "char_1",
            targetNodeId = "faction_1",
            relationLabel = "Defected from",
            relationType = LinkCategory.CONFLICT.name,
            notes = "Left after the Third Eclipse audit."
        ),
        LoreLink(
            id = "link_2",
            userId = "admin_1",
            worldName = "Shattered Crown",
            sourceNodeId = "event_1",
            targetNodeId = "loc_1",
            relationLabel = "Occurred at",
            relationType = LinkCategory.CAUSAL_TIMELINE.name
        )
    )

    @Test
    fun exportWorldBibleJson_containsRequiredSchemaFieldsNodesLinksAndEscaping() {
        val timestamp = 1764136800000L
        val json = WorldBibleExporter.exportWorldBibleJson(
            worldName = "Shattered Crown",
            nodes = sampleNodes,
            links = sampleLinks,
            publishedAtMillis = timestamp
        )

        // Root metadata fields
        assertTrue(json.contains("\"schemaVersion\": \"1.0.0\""))
        assertTrue(json.contains("\"sourceApp\": \"LoreWeaver\""))
        assertTrue(json.contains("\"publishedAtMillis\": $timestamp"))
        assertTrue(json.contains("\"readOnlyForUsers\": true"))

        // Node structure fields (id, title, category, summary, content, tags, traits, externalLinks)
        assertTrue(json.contains("\"id\": \"char_1\""))
        assertTrue(json.contains("\"title\": \"Lyra Vance\""))
        assertTrue(json.contains("\"category\": \"CHARACTER\""))
        assertTrue(json.contains("\"summary\": "))
        assertTrue(json.contains("\"content\": "))
        assertTrue(json.contains("\"tags\": ["))
        assertTrue(json.contains("\"traits\": [\"Eidetic Memory\", \"Void-Touched\", \"Strategist\"]"))
        assertTrue(json.contains("\"externalLinks\": [\"https://example.org/wiki/lyra\"]"))
        assertTrue(json.contains("\"externalLinks\": [\"https://docs.google.com/document/d/demo-spire\"]"))

        // JSON escaping for quotes and newlines inside summary
        assertTrue(json.contains("\\\"Obsidian Codex\\\""))
        assertTrue(json.contains("\\nCarries the astral key."))

        // Link structure fields (sourceId, targetId, relationshipType, label)
        assertTrue(json.contains("\"sourceId\": \"char_1\""))
        assertTrue(json.contains("\"targetId\": \"faction_1\""))
        assertTrue(json.contains("\"relationshipType\": \"CONFLICT\""))
        assertTrue(json.contains("\"label\": \"Defected from\""))
        assertTrue(json.contains("\"sourceId\": \"event_1\""))
        assertTrue(json.contains("\"targetId\": \"loc_1\""))
        assertTrue(json.contains("\"relationshipType\": \"CAUSAL_TIMELINE\""))
        assertTrue(json.contains("\"label\": \"Occurred at\""))
    }

    @Test
    fun exportNotebookMarkdown_outputsStructuredH1H2H3HeadingsByCategory() {
        val timestamp = 1764136800000L
        val markdown = WorldBibleExporter.exportNotebookMarkdown(
            worldName = "Shattered Crown",
            nodes = sampleNodes,
            links = sampleLinks,
            publishedAtMillis = timestamp
        )

        // H1 document title
        assertTrue(markdown.startsWith("# Shattered Crown — World-Bible & Lore Codex"))

        // Required H2 category sections in order
        val h2Headings = listOf(
            "## Characters",
            "## Species",
            "## Factions",
            "## Locations",
            "## Magic & Universal Laws",
            "## Timeline & Relationships"
        )
        var lastIndex = -1
        for (heading in h2Headings) {
            val idx = markdown.indexOf(heading)
            assertTrue("Missing H2 heading: $heading", idx > lastIndex)
            lastIndex = idx
        }

        // Required H3 entries under their respective sections
        assertTrue(markdown.contains("### Lyra Vance"))
        assertTrue(markdown.contains("### Aetherborn"))
        assertTrue(markdown.contains("### Concordat of Ash"))
        assertTrue(markdown.contains("### Spire of Glass"))
        assertTrue(markdown.contains("### Law of Entropy Debt"))
        assertTrue(markdown.contains("### Siege of the Spire"))
        assertTrue(markdown.contains("### Linked Relationships Index"))

        // Verify characters appear before species and laws appear before timeline
        assertTrue(markdown.indexOf("### Lyra Vance") < markdown.indexOf("## Species"))
        assertTrue(markdown.indexOf("### Law of Entropy Debt") < markdown.indexOf("## Timeline & Relationships"))

        // Verify relationship lines & external URLs are rendered
        assertTrue(markdown.contains("**Lyra Vance** — _Defected from_ (`CONFLICT`) → **Concordat of Ash**"))
        assertTrue(markdown.contains("https://example.org/wiki/lyra"))
        assertFalse(markdown.contains("_No character entries recorded yet._"))
    }
}
