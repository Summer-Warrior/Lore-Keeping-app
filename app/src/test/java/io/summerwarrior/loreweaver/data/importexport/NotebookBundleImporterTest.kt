package io.summerwarrior.loreweaver.data.importexport

import io.summerwarrior.loreweaver.data.export.WorldBibleExporter
import io.summerwarrior.loreweaver.data.model.LinkCategory
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreMediaRef
import io.summerwarrior.loreweaver.data.model.LoreMediaRefCodec
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.model.NodeCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotebookBundleImporterTest {

    @Test
    fun parseNotebookOutput_parsesFencedJsonNotebookV1WithSurroundingProse() {
        val geminiResponse = """
            Here is your structured LoreWeaver Notebook export! Enjoy building your world.

            ```json
            {
              "format": "LOREWEAVER_NOTEBOOK_V1",
              "worldName": "Shattered Meridian",
              "nodes": [
                {
                  "title": "Astral Wyrm",
                  "nodeType": "SPECIES",
                  "subtitle": "Post-1025 Celestial Drake",
                  "eraTag": "Starlight Epoch",
                  "status": "Canon",
                  "speciesCode": "OFFICIAL:1026:Apex",
                  "traits": ["Telepathic", "Void-resistant"],
                  "visualTraits": ["Obsidian starlight scales", "Twin crescent horns"],
                  "media": [
                    {
                      "slot": "wyrm_anatomy",
                      "filename": "media/wyrm_plate_01.png",
                      "caption": "Figure 1: Wing Membrane Cross-Section"
                    }
                  ],
                  "summary": "Paragraph one of verbatim textbook lore.\n\n| Metric | Value |\n| --- | --- |\n| Wingspan | 18m |"
                },
                {
                  "title": "Spire of Glass",
                  "nodeType": "LOCATION",
                  "subtitle": "Orbital Sanctuary",
                  "summary": "Suspended above the rift caldera."
                }
              ],
              "links": [
                {
                  "sourceTitle": "Astral Wyrm",
                  "targetTitle": "Spire of Glass",
                  "relationLabel": "Nests atop",
                  "relationType": "ECOLOGICAL",
                  "notes": "Migrates during perihelion."
                }
              ]
            }
            ```

            Let me know if you want another batch of 10 entries!
        """.trimIndent()

        val result = NotebookBundleImporter.parseNotebookOutput(geminiResponse)
        assertTrue("Expected Success, got $result", result is NotebookParseResult.Success)
        val bundle = (result as NotebookParseResult.Success).bundle

        assertEquals("Shattered Meridian", bundle.worldName)
        assertEquals(NotebookBundleImporter.FORMAT_JSON_NOTEBOOK_V1, bundle.formatDetected)
        assertEquals(2, bundle.nodes.size)
        assertEquals(1, bundle.links.size)

        val wyrm = bundle.nodes[0]
        assertEquals("Astral Wyrm", wyrm.title)
        assertEquals(NodeCategory.SPECIES.name, wyrm.nodeType)
        assertEquals("OFFICIAL:1026:Apex", wyrm.speciesCode)
        assertEquals("Telepathic | Void-resistant", wyrm.traits)
        assertEquals("Obsidian starlight scales | Twin crescent horns", wyrm.visualTraits)
        assertTrue(wyrm.summary.contains("| Wingspan | 18m |"))
        assertEquals(1, wyrm.media.size)
        assertEquals("wyrm_anatomy", wyrm.media[0].slot)
        assertEquals("wyrm_plate_01.png", wyrm.media[0].filename)
        assertEquals("Figure 1: Wing Membrane Cross-Section", wyrm.media[0].caption)

        val link = bundle.links[0]
        assertEquals("Astral Wyrm", link.sourceTitle)
        assertEquals("Spire of Glass", link.targetTitle)
        assertEquals("Nests atop", link.relationLabel)
        assertEquals(LinkCategory.ECOLOGICAL.name, link.relationType)
    }

    @Test
    fun parseNotebookOutput_parsesGeminiCanvasMarkdownWithStandaloneBoldFieldsTablesAndImageMarkers() {
        val canvasMarkdown = """
            # Verdant Rift

            ## Species

            ### Cinder-Moth Leviathan
            **Subtitle:** Migratory Bioluminescent Megafauna
            **Era:** All Eras
            **Status:** Canon
            **Species Code:** FAKEMON:F-001
            **Traits:** Copper-scale thermoregulation | Infrared compound eyes
            **Visual Traits:** Six glowing ember wings | Velvet obsidian thorax

            [IMAGE: plate_01.png | Comparative Diagram]

            The Cinder-Moth Leviathan migrates across upper stratospheric currents.

            > Field Note: Shed copper scales remain luminous for 72 hours after monsoon storms.

            | Stage | Wingspan | Thermal Output |
            | --- | --- | --- |
            | Larva | 0.4 m | 12 W |
            | Imago | 14.2 m | 480 W |

            **Connections:**
            - `Nests within canopy of` -> Glassbark Cloud-Canopy
        """.trimIndent()

        val result = NotebookBundleImporter.parseNotebookOutput(canvasMarkdown)
        assertTrue("Expected Success, got $result", result is NotebookParseResult.Success)
        val bundle = (result as NotebookParseResult.Success).bundle

        assertEquals("Verdant Rift", bundle.worldName)
        assertEquals(NotebookBundleImporter.FORMAT_CANVAS_MARKDOWN, bundle.formatDetected)
        assertEquals(1, bundle.nodes.size)

        val moth = bundle.nodes[0]
        assertEquals("Cinder-Moth Leviathan", moth.title)
        assertEquals(NodeCategory.SPECIES.name, moth.nodeType)
        assertEquals("Migratory Bioluminescent Megafauna", moth.subtitle)
        assertEquals("All Eras", moth.eraTag)
        assertEquals("Canon", moth.status)
        assertEquals("FAKEMON:F-001", moth.speciesCode)
        assertEquals("Copper-scale thermoregulation | Infrared compound eyes", moth.traits)
        assertEquals("Six glowing ember wings | Velvet obsidian thorax", moth.visualTraits)

        // Markdown table and blockquote preserved verbatim; image marker extracted cleanly
        assertTrue(moth.summary.contains("> Field Note: Shed copper scales"))
        assertTrue(moth.summary.contains("| Stage | Wingspan | Thermal Output |"))
        assertTrue(moth.summary.contains("| Imago | 14.2 m | 480 W |"))
        assertFalse(moth.summary.contains("[IMAGE:"))

        assertEquals(1, moth.media.size)
        assertEquals("plate_01.png", moth.media[0].filename)
        assertEquals("plate_01", moth.media[0].slot)
        assertEquals("Comparative Diagram", moth.media[0].caption)

        assertEquals(1, bundle.links.size)
        assertEquals("Cinder-Moth Leviathan", bundle.links[0].sourceTitle)
        assertEquals("Glassbark Cloud-Canopy", bundle.links[0].targetTitle)
        assertEquals("Nests within canopy of", bundle.links[0].relationLabel)
    }

    @Test
    fun parseNotebookOutput_parsesGoogleDocsMarkdownWithEmbeddedBase64ImageAndStripsBase64FromSummary() {
        val samplePngBase64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
        val googleDocsMd = """
            # Crossover Atlas

            ## Species

            ### Sol-Lunar Chimera
            **Subtitle:** Dual-Species Crossover Fusion
            **Species Code:** FUSION:6/150
            **Visual Traits:** Iridescent obsidian wings | Radiant solar crest

            ![Figure 1.1: Anatomy][image1]

            A high-altitude apex species combining solar thermogenesis with psychic resonance.

            [image1]: <data:image/png;base64,$samplePngBase64>
        """.trimIndent()

        val result = NotebookBundleImporter.parseNotebookOutput(googleDocsMd)
        assertTrue("Expected Success, got $result", result is NotebookParseResult.Success)
        val bundle = (result as NotebookParseResult.Success).bundle

        assertEquals("Crossover Atlas", bundle.worldName)
        assertEquals(1, bundle.nodes.size)
        val chimera = bundle.nodes[0]
        assertEquals("FUSION:6/150", chimera.speciesCode)
        assertEquals(1, chimera.media.size)

        val mediaRef = chimera.media[0]
        assertEquals("Figure 1.1: Anatomy", mediaRef.caption)
        assertTrue(mediaRef.filename.endsWith(".png"))

        // Embedded image decoded to real PNG bytes (PNG magic header: 0x89 0x50 0x4E 0x47)
        val decodedBytes = bundle.embeddedImages[mediaRef.filename]
        assertNotNull("Expected decoded PNG bytes for ${mediaRef.filename}", decodedBytes)
        assertTrue("Expected valid PNG byte payload", decodedBytes!!.size > 20)
        assertEquals(0x89.toByte(), decodedBytes[0])
        assertEquals('P'.code.toByte(), decodedBytes[1])
        assertEquals('N'.code.toByte(), decodedBytes[2])
        assertEquals('G'.code.toByte(), decodedBytes[3])

        // Base64 payload and image tag MUST NEVER leak into summary
        assertFalse(chimera.summary.contains("base64", ignoreCase = true))
        assertFalse(chimera.summary.contains("iVBORw0KGgo"))
        assertFalse(chimera.summary.contains("[image1]"))
        assertTrue(chimera.summary.contains("solar thermogenesis with psychic resonance"))
    }

    @Test
    fun parseNotebookOutput_roundTripsWorldBibleExporterJsonAndMarkdown() {
        val mediaEncoded = LoreMediaRefCodec.serializeList(
            listOf(
                LoreMediaRef(
                    slot = "lyra_portrait",
                    filename = "lyra_portrait.png",
                    caption = "Archivist Lyra Portrait"
                )
            )
        )
        val nodes = listOf(
            LoreNode(
                id = "n1",
                worldName = "Shattered Crown",
                nodeType = NodeCategory.CHARACTER.name,
                title = "Lyra Vance",
                subtitle = "Archivist of the Rift",
                summary = "Keeper of the Obsidian Codex.",
                eraTag = "Third Eclipse",
                traits = "Eidetic Memory | Void-Touched",
                visualTraits = "Silver astrolabe cloak | Glowing amber eyes",
                speciesCode = "OFFICIAL:1026:Apex",
                mediaRefs = mediaEncoded,
                status = "Canon"
            ),
            LoreNode(
                id = "n2",
                worldName = "Shattered Crown",
                nodeType = NodeCategory.FACTION.name,
                title = "Concordat of Ash",
                subtitle = "Ruling Syndicate",
                summary = "Governs the outer citadels.",
                eraTag = "Third Eclipse",
                traits = "Mercantile",
                status = "Canon"
            )
        )
        val links = listOf(
            LoreLink(
                id = "l1",
                worldName = "Shattered Crown",
                sourceNodeId = "n1",
                targetNodeId = "n2",
                relationLabel = "Defected from",
                relationType = LinkCategory.CONFLICT.name,
                notes = "Left after the audit."
            )
        )

        // 1. Round-trip world_bible.json
        val exportedJson = WorldBibleExporter.exportWorldBibleJson("Shattered Crown", nodes, links, 1764136800000L)
        val jsonRes = NotebookBundleImporter.parseNotebookOutput(exportedJson)
        assertTrue("Expected JSON round-trip Success, got $jsonRes", jsonRes is NotebookParseResult.Success)
        val jsonBundle = (jsonRes as NotebookParseResult.Success).bundle
        assertEquals(WorldBibleExporter.FORMAT_EXPECTED_JSON, jsonBundle.formatDetected)
        assertEquals(2, jsonBundle.nodes.size)
        assertEquals(1, jsonBundle.links.size)
        assertEquals("Lyra Vance", jsonBundle.links[0].sourceTitle)
        assertEquals("Concordat of Ash", jsonBundle.links[0].targetTitle)
        assertEquals("OFFICIAL:1026:Apex", jsonBundle.nodes[0].speciesCode)
        assertEquals(1, jsonBundle.nodes[0].media.size)
        assertEquals("lyra_portrait.png", jsonBundle.nodes[0].media[0].filename)

        // 2. Round-trip MPV_01_LORE_AND_WIKI.md
        val exportedMd = WorldBibleExporter.exportNotebookMarkdown("Shattered Crown", nodes, links, 1764136800000L)
        val mdRes = NotebookBundleImporter.parseNotebookOutput(exportedMd)
        assertTrue("Expected Markdown round-trip Success, got $mdRes", mdRes is NotebookParseResult.Success)
        val mdBundle = (mdRes as NotebookParseResult.Success).bundle
        assertEquals("Shattered Crown", mdBundle.worldName)
        assertEquals(2, mdBundle.nodes.size)
        assertEquals(1, mdBundle.links.size)
        val lyraMd = mdBundle.nodes.first { it.title == "Lyra Vance" }
        assertEquals("OFFICIAL:1026:Apex", lyraMd.speciesCode)
        assertEquals("Silver astrolabe cloak, Glowing amber eyes", lyraMd.visualTraits)
        assertEquals(1, lyraMd.media.size)
        assertEquals("lyra_portrait.png", lyraMd.media[0].filename)
        assertEquals("Archivist Lyra Portrait", lyraMd.media[0].caption)
        assertEquals(LinkCategory.CONFLICT.name, mdBundle.links[0].relationType)
    }

    @Test
    fun parseNotebookOutput_returnsClearFailureOnBlankOrMalformedInput() {
        val blankRes = NotebookBundleImporter.parseNotebookOutput("   \n  ")
        assertTrue(blankRes is NotebookParseResult.Failure)
        assertTrue((blankRes as NotebookParseResult.Failure).reason.isNotBlank())

        val malformedJsonRes = NotebookBundleImporter.parseNotebookOutput("""{"nodes": [unterminated""")
        assertTrue(malformedJsonRes is NotebookParseResult.Failure)

        val proseOnlyRes = NotebookBundleImporter.parseNotebookOutput("Just random prose with no headings or JSON.")
        assertTrue(proseOnlyRes is NotebookParseResult.Failure)

        assertNull(NotebookBundleImporter.decodeBase64OrNull("not!valid@base64"))
        assertNull(NotebookBundleImporter.decodeBase64OrNull(""))
    }

    private companion object {
        val WorldBibleExporter.FORMAT_EXPECTED_JSON: String
            get() = NotebookBundleImporter.FORMAT_WORLD_BIBLE_JSON
    }
}
