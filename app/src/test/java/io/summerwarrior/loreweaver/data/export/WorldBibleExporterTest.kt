package io.summerwarrior.loreweaver.data.export

import io.summerwarrior.loreweaver.data.model.LinkCategory
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.model.NodeCategory
import org.junit.Assert.assertEquals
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
    fun mapCategoryToExportType_mapsAll12NodeCategoriesDeterministically() {
        val expectedMappings = mapOf(
            NodeCategory.CHARACTER to "characters",
            NodeCategory.FACTION to "factions",
            NodeCategory.CULTURE to "factions",
            NodeCategory.LOCATION to "locations",
            NodeCategory.ECOSYSTEM to "locations",
            NodeCategory.SPECIES to "species",
            NodeCategory.ARTIFACT to "items",
            NodeCategory.ECONOMY_RESOURCE to "items",
            NodeCategory.TIMELINE_EVENT to "lore",
            NodeCategory.UNIVERSAL_LAW to "lore",
            NodeCategory.MAGIC_SYSTEM to "lore",
            NodeCategory.MYTH_RELIGION to "lore"
        )

        assertEquals(NodeCategory.entries.size, expectedMappings.size)
        for (category in NodeCategory.entries) {
            assertEquals(
                "Unexpected export bucket for $category",
                expectedMappings[category],
                WorldBibleExporter.mapCategoryToExportType(category)
            )
        }
    }

    @Test
    fun extractVisualTraits_prioritizesExplicitPrefixesFiltersMetadataAndDeduplicates() {
        val characterWithExplicit = LoreNode(
            id = "c_explicit",
            nodeType = NodeCategory.CHARACTER.name,
            title = "Vex",
            traits = "Source: Personal Wiki | Link: https://example.org/vex | Prompt Type: Portrait | Tied To: Spire | " +
                "Stoic voice | Visual: Silver astrolabe cloak | appearance: glowing amber eyes | " +
                "COLOR: silver astrolabe cloak | Design: Brass gauntlet | Look: Scarred brow | Form: Tall silhouette | " +
                "http://legacy.invalid/ref"
        )

        assertEquals(
            listOf(
                "Silver astrolabe cloak",
                "glowing amber eyes",
                "Brass gauntlet",
                "Scarred brow",
                "Tall silhouette"
            ),
            WorldBibleExporter.extractVisualTraits(characterWithExplicit)
        )
    }

    @Test
    fun extractVisualTraits_fallsBackOnlyForVisualCategoriesUnlessExplicitPrefixPresent() {
        val visualCategories = listOf(
            NodeCategory.CHARACTER,
            NodeCategory.SPECIES,
            NodeCategory.LOCATION,
            NodeCategory.ARTIFACT,
            NodeCategory.ECOSYSTEM
        )
        for (cat in visualCategories) {
            val node = LoreNode(
                id = "vis_${cat.name}",
                nodeType = cat.name,
                title = "Sample ${cat.label}",
                traits = "Source: Notes | Crystalline edge | crystalline edge | https://example.com | Bioluminescent"
            )
            assertEquals(
                "Expected cleaned fallback traits for $cat",
                listOf("Crystalline edge", "Bioluminescent"),
                WorldBibleExporter.extractVisualTraits(node)
            )
        }

        val abstractCategories = listOf(
            NodeCategory.UNIVERSAL_LAW,
            NodeCategory.TIMELINE_EVENT,
            NodeCategory.MAGIC_SYSTEM,
            NodeCategory.MYTH_RELIGION,
            NodeCategory.FACTION,
            NodeCategory.CULTURE,
            NodeCategory.ECONOMY_RESOURCE
        )
        for (cat in abstractCategories) {
            val abstractWithoutPrefix = LoreNode(
                id = "abs_${cat.name}",
                nodeType = cat.name,
                title = "Abstract ${cat.label}",
                traits = "Ancient doctrine | High tariff | Irreversible"
            )
            assertEquals(
                "Expected empty visualTraits fallback for abstract category $cat",
                emptyList<String>(),
                WorldBibleExporter.extractVisualTraits(abstractWithoutPrefix)
            )

            val abstractWithExplicitPrefix = LoreNode(
                id = "abs_vis_${cat.name}",
                nodeType = cat.name,
                title = "Styled ${cat.label}",
                traits = "Mercantile | Color: Crimson & Gold banners | Design: Fractured sigil"
            )
            assertEquals(
                "Expected explicit visual traits even for abstract category $cat",
                listOf("Crimson & Gold banners", "Fractured sigil"),
                WorldBibleExporter.extractVisualTraits(abstractWithExplicitPrefix)
            )
        }
    }

    @Test
    fun exportWorldBibleJson_preservesLegacyKeysAndAddsStandardizedFields() {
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

        // Backward-compatible legacy node fields
        assertTrue(json.contains("\"id\": \"char_1\""))
        assertTrue(json.contains("\"title\": \"Lyra Vance\""))
        assertTrue(json.contains("\"category\": \"CHARACTER\""))
        assertTrue(json.contains("\"summary\": "))
        assertTrue(json.contains("\"content\": "))
        assertTrue(json.contains("\"tags\": ["))
        assertTrue(json.contains("\"traits\": [\"Eidetic Memory\", \"Void-Touched\", \"Strategist\"]"))
        assertTrue(json.contains("\"externalLinks\": [\"https://example.org/wiki/lyra\"]"))
        assertTrue(json.contains("\"externalLinks\": [\"https://docs.google.com/document/d/demo-spire\"]"))

        // Standardized additive downstream fields
        assertTrue(json.contains("\"name\": \"Lyra Vance\""))
        assertTrue(json.contains("\"type\": \"characters\""))
        assertTrue(json.contains("\"subtitle\": \"Archivist of the Rift\""))
        assertTrue(json.contains("\"eraTag\": \"Third Eclipse\""))
        assertTrue(json.contains("\"status\": \"Canon\""))
        assertTrue(json.contains("\"visualTraits\": [\"Eidetic Memory\", \"Void-Touched\", \"Strategist\"]"))

        // Verify abstract node gets standardized type and empty visualTraits
        assertTrue(json.contains("\"name\": \"Law of Entropy Debt\""))
        assertTrue(json.contains("\"type\": \"lore\""))
        assertTrue(json.contains("\"visualTraits\": []"))

        // Verify species, faction, and location buckets
        assertTrue(json.contains("\"type\": \"species\""))
        assertTrue(json.contains("\"type\": \"factions\""))
        assertTrue(json.contains("\"type\": \"locations\""))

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
    fun exportNotebookMarkdown_outputsStructuredHeadingsAndVisualTraitsBullet() {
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

        // Visual Traits bullet appears right under Traits for visual categories
        val lyraTraitsLine = "- **Traits:** Eidetic Memory, Void-Touched, Strategist"
        val lyraVisualLine = "- **Visual Traits:** Eidetic Memory, Void-Touched, Strategist"
        assertTrue(markdown.contains("$lyraTraitsLine\n$lyraVisualLine"))

        // Abstract Law node without visual prefix should NOT emit a Visual Traits line
        val lawSectionStart = markdown.indexOf("### Law of Entropy Debt")
        val lawSectionEnd = markdown.indexOf("## Timeline & Relationships")
        val lawSection = markdown.substring(lawSectionStart, lawSectionEnd)
        assertTrue(lawSection.contains("- **Traits:** Irreversible, Thermodynamic"))
        assertFalse(lawSection.contains("- **Visual Traits:**"))

        // Verify relationship lines & external URLs are rendered
        assertTrue(markdown.contains("**Lyra Vance** — _Defected from_ (`CONFLICT`) → **Concordat of Ash**"))
        assertTrue(markdown.contains("https://example.org/wiki/lyra"))
        assertFalse(markdown.contains("_No character entries recorded yet._"))
    }

    @Test
    fun extractVisualTraits_prioritizesDedicatedVisualTraitsFieldAndMergesExplicitPrefixes() {
        val node = LoreNode(
            id = "law_styled",
            nodeType = NodeCategory.UNIVERSAL_LAW.name,
            title = "Prismatic Gravity Rift",
            traits = "Source: Wiki | Thermodynamic | Color: Iridescent violet arcs | Visual: Floating obsidian rings",
            visualTraits = "Floating obsidian rings | Golden starlight dust | https://example.com/skip"
        )

        assertEquals(
            listOf(
                "Floating obsidian rings",
                "Golden starlight dust",
                "Iridescent violet arcs"
            ),
            WorldBibleExporter.extractVisualTraits(node)
        )
    }

    @Test
    fun exportWorldBibleJsonAndMarkdown_includeAllThreeSpeciesTiersWithAutoExpandingDex() {
        val crossoverNodes = listOf(
            LoreNode(
                id = "sp_official",
                nodeType = NodeCategory.SPECIES.name,
                title = "Astral Wyrm",
                summary = "Post-1025 auto-expanding official species.",
                traits = "Telepathic",
                visualTraits = "Starlight scales | Twin crescent horns",
                speciesCode = "OFFICIAL:1026:Apex",
                status = "Canon"
            ),
            LoreNode(
                id = "sp_fusion",
                nodeType = NodeCategory.SPECIES.name,
                title = "Pyro-Psychic Chimera",
                summary = "Dual-species crossover fusion.",
                speciesCode = "FUSION:6/150",
                status = "Canon"
            ),
            LoreNode(
                id = "sp_fakemon",
                nodeType = NodeCategory.SPECIES.name,
                title = "Cinder-Moth Leviathan",
                summary = "Original Fakemon species.",
                speciesCode = "FAKEMON:F-001",
                status = "Canon"
            )
        )

        val json = WorldBibleExporter.exportWorldBibleJson(
            worldName = "Crossover Atlas",
            nodes = crossoverNodes,
            links = emptyList(),
            publishedAtMillis = 1764136800000L
        )

        assertTrue(json.contains("\"speciesCode\": \"OFFICIAL:1026:Apex\""))
        assertTrue(json.contains("\"tier\": \"OFFICIAL\", \"dex\": 1026, \"form\": \"Apex\""))
        assertTrue(json.contains("\"visualTraits\": [\"Starlight scales\", \"Twin crescent horns\"]"))

        assertTrue(json.contains("\"speciesCode\": \"FUSION:6/150\""))
        assertTrue(json.contains("\"tier\": \"FUSION\", \"headDex\": 6, \"bodyDex\": 150"))

        assertTrue(json.contains("\"speciesCode\": \"FAKEMON:F-001\""))
        assertTrue(json.contains("\"tier\": \"UNIQUE_FAKEMON\", \"code\": \"F-001\""))

        val markdown = WorldBibleExporter.exportNotebookMarkdown(
            worldName = "Crossover Atlas",
            nodes = crossoverNodes,
            links = emptyList(),
            publishedAtMillis = 1764136800000L
        )

        assertTrue(markdown.contains("- **Species Classification:** #1026 (Apex) (`OFFICIAL:1026:Apex`)"))
        assertTrue(markdown.contains("- **Visual Traits:** Starlight scales, Twin crescent horns"))
        assertTrue(markdown.contains("- **Species Classification:** Fusion #006 / #150 (`FUSION:6/150`)"))
        assertTrue(markdown.contains("- **Species Classification:** Fakemon F-001 (`FAKEMON:F-001`)"))
    }

    @Test
    fun exportWorldBibleJsonAndMarkdown_emitMediaArrayAndMediaPlatesBlock() {
        val encodedMedia = io.summerwarrior.loreweaver.data.model.LoreMediaRefCodec.serializeList(
            listOf(
                io.summerwarrior.loreweaver.data.model.LoreMediaRef(
                    slot = "anatomy_diagram",
                    filename = "cinder_moth_plate.png",
                    caption = "Figure 1.1: Wing Anatomy",
                    sourceUrl = "https://example.org/plates/moth"
                )
            )
        )
        val mediaNode = LoreNode(
            id = "sp_media",
            nodeType = NodeCategory.SPECIES.name,
            title = "Cinder-Moth Leviathan",
            summary = "Bioluminescent megafauna.",
            mediaRefs = encodedMedia,
            status = "Canon"
        )
        val plainNode = LoreNode(
            id = "char_plain",
            nodeType = NodeCategory.CHARACTER.name,
            title = "Plain Archivist",
            summary = "No media plates attached.",
            status = "Canon"
        )

        val json = WorldBibleExporter.exportWorldBibleJson(
            worldName = "Verdant Rift",
            nodes = listOf(mediaNode, plainNode),
            links = emptyList(),
            publishedAtMillis = 1764136800000L
        )
        assertTrue(
            json.contains(
                """{"slot": "anatomy_diagram", "filename": "cinder_moth_plate.png", "relativePath": "media/cinder_moth_plate.png", "caption": "Figure 1.1: Wing Anatomy", "sourceUrl": "https://example.org/plates/moth"}"""
            )
        )
        assertTrue(json.contains("\"media\": []"))

        val markdown = WorldBibleExporter.exportNotebookMarkdown(
            worldName = "Verdant Rift",
            nodes = listOf(mediaNode, plainNode),
            links = emptyList(),
            publishedAtMillis = 1764136800000L
        )
        assertTrue(markdown.contains("**Media Plates:**"))
        assertTrue(markdown.contains("- ![Figure 1.1: Wing Anatomy](media/cinder_moth_plate.png)"))
    }
}
