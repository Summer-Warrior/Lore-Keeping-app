package io.summerwarrior.loreweaver.data.importexport

import io.summerwarrior.loreweaver.data.model.LinkCategory
import io.summerwarrior.loreweaver.data.model.LoreMediaRef
import io.summerwarrior.loreweaver.data.model.LoreMediaRefCodec
import io.summerwarrior.loreweaver.data.model.NodeCategory
import io.summerwarrior.loreweaver.data.model.SpeciesClassification

/**
 * Pure-Kotlin lossless bulk importer for Gemini Notebook, Gemini Canvas Markdown,
 * Google Docs `.md` exports (including embedded Base64 image references), and JSON packets
 * (`LOREWEAVER_NOTEBOOK_V1` and `world_bible.json`).
 *
 * Intentionally free of `android.*` and `org.json.*` imports (and `java.util.Base64`, which
 * requires API 26+) so it runs cleanly on Android minSdk 24, plain JVM unit tests, and
 * Compose Multiplatform desktop targets.
 */
data class ImportedNotebookNode(
    val title: String,
    val nodeType: String,
    val subtitle: String = "",
    val summary: String = "",
    val eraTag: String = "",
    val traits: String = "",
    val visualTraits: String = "",
    val speciesCode: String = "",
    val status: String = "Canon",
    val media: List<LoreMediaRef> = emptyList()
)

data class ImportedNotebookLink(
    val sourceTitle: String,
    val targetTitle: String,
    val relationLabel: String,
    val relationType: String = LinkCategory.LORE_BINDING.name,
    val notes: String = ""
)

data class NotebookImportBundle(
    val worldName: String,
    val formatDetected: String,
    val nodes: List<ImportedNotebookNode>,
    val links: List<ImportedNotebookLink>,
    val embeddedImages: Map<String, ByteArray> = emptyMap()
)

sealed class NotebookParseResult {
    data class Success(val bundle: NotebookImportBundle) : NotebookParseResult()
    data class Failure(val reason: String) : NotebookParseResult()
}

object NotebookBundleImporter {

    const val FORMAT_JSON_NOTEBOOK_V1 = "LOREWEAVER_NOTEBOOK_V1"
    const val FORMAT_WORLD_BIBLE_JSON = "WORLD_BIBLE_JSON"
    const val FORMAT_CANVAS_MARKDOWN = "GEMINI_CANVAS_MARKDOWN"
    const val MAX_SUMMARY_CHARS = 12000

    /**
     * Copy-ready prompt optimized for Gemini Notebook + Canvas Document mode.
     * Produces batch-friendly, verbatim textbook lore with tables, species codes, visual traits,
     * media plate markers, and connections ready for lossless import.
     */
    const val GEMINI_CANVAS_MARKDOWN_PROMPT: String = """Export 5 to 15 deep, canon entries from this Notebook into a Gemini Canvas Markdown document for LoreWeaver import.
Follow these strict rules:
1. Do NOT summarize or condense lore — preserve multi-paragraph textbook explanations, equations, and Markdown tables verbatim.
2. Start the document with `# <World Name>`.
3. Group entries under `## <Category>` headings (`Characters`, `Species`, `Factions`, `Locations`, `Artifacts`, `Magic & Universal Laws`, `Timeline & Relationships`).
4. Start each entry with `### <Entry Title>`, followed immediately by metadata fields:
   **Subtitle:** <role, epithet, or region>
   **Era:** <chronological era or arc>
   **Status:** Canon
   **Species Code:** <optional: OFFICIAL:25:Base, FUSION:6/150, or FAKEMON:F-001>
   **Traits:** <pipe-separated canon rules or attributes>
   **Visual Traits:** <pipe-separated physical appearance descriptors for PixelForge>
5. For any diagram, map, or portrait plate, include either `![Caption](filename.png)` or `[IMAGE: filename.png | Caption]`.
6. Follow with the full verbatim multi-paragraph lore, callouts (`> ...`), and Markdown tables.
7. End each entry with a `**Connections:**` list using `- `relation label` -> Target Entry Title`."""

    /**
     * Copy-ready prompt optimized for Gemini Canvas Code mode / raw JSON output.
     */
    const val GEMINI_NOTEBOOK_JSON_PROMPT: String = """Export the selected lore entries as a single valid JSON object matching schema `LOREWEAVER_NOTEBOOK_V1`.
Do NOT summarize lore — keep full textbook prose, tables, and notes verbatim inside `summary`.
Use this exact structure:
```json
{
  "format": "LOREWEAVER_NOTEBOOK_V1",
  "worldName": "Your World Name",
  "nodes": [
    {
      "title": "Entry Name",
      "nodeType": "CHARACTER | SPECIES | FACTION | LOCATION | ARTIFACT | UNIVERSAL_LAW | MAGIC_SYSTEM | TIMELINE_EVENT | CULTURE | MYTH_RELIGION | ECOSYSTEM | ECONOMY_RESOURCE",
      "subtitle": "Role or Epithet",
      "eraTag": "Era or Arc",
      "status": "Canon",
      "speciesCode": "Optional: OFFICIAL:1026:Apex | FUSION:6/150 | FAKEMON:F-001",
      "traits": ["Canon trait 1", "Canon trait 2"],
      "visualTraits": ["Visual descriptor 1", "Visual descriptor 2"],
      "media": [
        { "slot": "anatomy_plate", "filename": "plate_01.png", "caption": "Figure 1.1: Anatomy" }
      ],
      "summary": "Full verbatim multi-paragraph textbook lore..."
    }
  ],
  "links": [
    {
      "sourceTitle": "Entry Name",
      "targetTitle": "Connected Entry Name",
      "relationLabel": "Allied with",
      "relationType": "ALLIANCE | CONFLICT | CAUSAL_TIMELINE | GEOGRAPHIC | KINSHIP | LORE_BINDING | COSMIC_LAW | ECOLOGICAL | CULTURAL_TRADITION | ECONOMIC_TRADE | MAGIC_TECH_SOURCE",
      "notes": "Context for this relationship"
    }
  ]
}
```"""

    private val JSON_FENCE_REGEX = Regex("""```(?:json)?\s*\r?\n([\s\S]*?)```""", RegexOption.IGNORE_CASE)

    // Bottom-of-file Google Docs Base64 image reference: [image1]: <data:image/png;base64,...>
    private val DOCS_REF_IMAGE_DEF_REGEX = Regex(
        """^\s*\[([^\]]+)]\s*:\s*<?data:image/([a-zA-Z0-9.+-]+);base64,([A-Za-z0-9+/=\s]+?)>?\s*$""",
        RegexOption.IGNORE_CASE
    )

    // Inline Markdown reference image: ![Caption][image1]
    private val MD_REF_IMAGE_REGEX = Regex("""!\[([^]]*)]\[([^\]]+)]""")

    // Inline Base64 data URI image: ![Caption](data:image/png;base64,...)
    private val MD_INLINE_DATA_URI_IMAGE_REGEX = Regex(
        """!\[([^]]*)]\((?:<)?data:image/([a-zA-Z0-9.+-]+);base64,([A-Za-z0-9+/=\s]+?)(?:>)?\)""",
        RegexOption.IGNORE_CASE
    )

    // Standard Markdown image link: ![Caption](media/plate_01.png) or ![Caption](https://...)
    private val MD_STANDARD_IMAGE_REGEX = Regex("""!\[([^]]*)]\(([^)\s]+)(?:\s+"[^"]*")?\)""")

    // Canvas bracket image marker: [IMAGE: plate_01.png | Comparative Diagram]
    private val CANVAS_BRACKET_IMAGE_REGEX = Regex(
        """\[\s*IMAGE\s*:\s*([^|\]]+?)(?:\s*\|\s*([^\]]*))?\s*]""",
        RegexOption.IGNORE_CASE
    )

    // Connection line inside **Connections:** block: - `label` -> Target  OR  - `label` → Target
    private val CONNECTION_BULLET_REGEX = Regex(
        """^\s*[-*]\s*`?([^`→\-]+?)`?\s*(?:→|->|-->)\s*(.+?)\s*$"""
    )

    // Relationship index line from WorldBibleExporter:
    // - **Source** — _label_ (`TYPE`) → **Target** — optional notes
    private val RELATIONSHIP_INDEX_REGEX = Regex(
        """^\s*[-*]\s*\*\*(.+?)\*\*\s*(?:—|--|-)\s*_(.+?)_\s*(?:\(`([^`]+)`\))?\s*(?:→|->)\s*\*\*(.+?)\*\*(?:\s*(?:—|--|-)\s*(.+))?\s*$"""
    )

    // Metadata key-value pattern with or without leading bullet
    private val BOLD_META_SEGMENT_REGEX = Regex("""^\s*(?:[-*]\s*)?\*\*([^*:]+?):\*\*\s*(.*)$""")

    /**
     * Parses Gemini Notebook / Canvas output in JSON (`LOREWEAVER_NOTEBOOK_V1` or `world_bible.json`)
     * or Markdown (Gemini Canvas Markdown, Google Docs `.md` with embedded Base64 images, or
     * `WorldBibleExporter.exportNotebookMarkdown(...)`).
     */
    fun parseNotebookOutput(
        rawInput: String,
        fallbackWorldName: String = "Untitled Story"
    ): NotebookParseResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return NotebookParseResult.Failure(
                "Input is empty. Paste Gemini Canvas Markdown, Google Docs .md, or a JSON bundle."
            )
        }

        val cleanFallbackWorld = fallbackWorldName.trim().ifBlank { "Untitled Story" }

        // 1. Attempt JSON detection/parsing first if JSON structure is present
        val extractedJson = extractJsonCandidate(trimmed)
        if (extractedJson != null) {
            val jsonResult = parseJsonBundle(extractedJson, cleanFallbackWorld)
            if (jsonResult is NotebookParseResult.Success) {
                return jsonResult
            }
            // If input clearly started as JSON (or fenced JSON) without Markdown H2/H3 headers, surface the JSON error directly
            if (trimmed.startsWith("{") || JSON_FENCE_REGEX.containsMatchIn(trimmed) && !trimmed.contains("\n### ")) {
                return jsonResult
            }
        }

        // 2. Parse as Gemini Canvas Markdown / Google Docs .md
        return parseMarkdownBundle(trimmed, cleanFallbackWorld)
    }

    /**
     * Pure-Kotlin RFC 4648 standard Base64 decoder safe on Android API 24+ and JVM tests.
     * Ignores ASCII whitespace/newlines, validates padding and alphabet strictly, and returns
     * `null` on malformed input without throwing.
     */
    fun decodeBase64OrNull(raw: String): ByteArray? {
        if (raw.isEmpty()) return null

        val compact = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch == ' ' || ch == '\n' || ch == '\r' || ch == '\t') continue
            compact.append(ch)
        }
        val len = compact.length
        if (len == 0 || len % 4 == 1) return null

        // Count trailing '=' padding (max 2, must only appear at end)
        var padCount = 0
        if (compact[len - 1] == '=') padCount++
        if (len >= 2 && compact[len - 2] == '=') padCount++
        val dataEnd = len - padCount
        if (padCount > 0 && len % 4 != 0) return null

        val expectedBytes = ((len / 4) * 3) - padCount + when (len % 4) {
            2 -> 1
            3 -> 2
            else -> 0
        }
        if (expectedBytes <= 0) return null

        val output = ByteArray(expectedBytes)
        var outIdx = 0
        var i = 0

        while (i < dataEnd) {
            val remaining = dataEnd - i
            val v0 = decodeBase64Char(compact[i])
            if (v0 < 0) return null
            if (remaining == 1) return null

            val v1 = decodeBase64Char(compact[i + 1])
            if (v1 < 0) return null

            if (remaining == 2) {
                // 2 chars -> 1 byte (lower 4 bits of v1 must be zero in canonical Base64, tolerate cleanly)
                output[outIdx++] = ((v0 shl 2) or (v1 shr 4)).toByte()
                break
            }

            val v2 = decodeBase64Char(compact[i + 2])
            if (v2 < 0) return null

            if (remaining == 3) {
                // 3 chars -> 2 bytes
                output[outIdx++] = ((v0 shl 2) or (v1 shr 4)).toByte()
                output[outIdx++] = (((v1 and 0x0F) shl 4) or (v2 shr 2)).toByte()
                break
            }

            val v3 = decodeBase64Char(compact[i + 3])
            if (v3 < 0) return null

            output[outIdx++] = ((v0 shl 2) or (v1 shr 4)).toByte()
            output[outIdx++] = (((v1 and 0x0F) shl 4) or (v2 shr 2)).toByte()
            output[outIdx++] = (((v2 and 0x03) shl 6) or v3).toByte()
            i += 4
        }

        return if (outIdx == output.size) output else output.copyOf(outIdx)
    }

    private fun decodeBase64Char(ch: Char): Int = when (ch) {
        in 'A'..'Z' -> ch.code - 'A'.code
        in 'a'..'z' -> ch.code - 'a'.code + 26
        in '0'..'9' -> ch.code - '0'.code + 52
        '+' -> 62
        '/' -> 63
        else -> -1
    }

    // -------------------------------------------------------------------------
    // JSON Parsing Path
    // -------------------------------------------------------------------------

    private fun extractJsonCandidate(input: String): String? {
        if (input.startsWith("{") && input.endsWith("}")) {
            return input
        }
        // Check fenced ```json ... ``` blocks first
        val fenceMatch = JSON_FENCE_REGEX.find(input)
        if (fenceMatch != null) {
            val fencedBody = fenceMatch.groupValues[1].trim()
            if (fencedBody.startsWith("{")) {
                return fencedBody
            }
        }
        // Fallback: extract outermost balanced JSON object surrounded by prose
        val firstBrace = input.indexOf('{')
        if (firstBrace < 0) return null
        val balancedEnd = findBalancedJsonObjectEnd(input, firstBrace) ?: return null
        val candidate = input.substring(firstBrace, balancedEnd + 1).trim()
        return if (candidate.contains("\"nodes\"")) candidate else null
    }

    private fun findBalancedJsonObjectEnd(text: String, startIndex: Int): Int? {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in startIndex until text.length) {
            val ch = text[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return i
                    }
                }
            }
        }
        return null
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseJsonBundle(
        jsonText: String,
        fallbackWorldName: String
    ): NotebookParseResult {
        val root = try {
            PureJsonParser(jsonText).parseValue() as? Map<String, Any?>
                ?: return NotebookParseResult.Failure("JSON root must be an object containing a \"nodes\" array.")
        } catch (e: JsonSyntaxException) {
            return NotebookParseResult.Failure("Invalid JSON syntax: ${e.message}")
        }

        val rawNodes = root["nodes"] as? List<Any?>
            ?: return NotebookParseResult.Failure("JSON object is missing a \"nodes\" array.")

        val worldName = (root["worldName"] as? String)?.trim()?.ifBlank { null }
            ?: fallbackWorldName

        val explicitFormat = (root["format"] as? String)?.trim()
        val formatDetected = when {
            !explicitFormat.isNullOrBlank() -> explicitFormat
            root.containsKey("schemaVersion") -> FORMAT_WORLD_BIBLE_JSON
            else -> FORMAT_JSON_NOTEBOOK_V1
        }

        val nodeIdToTitle = LinkedHashMap<String, String>()
        val importedNodes = ArrayList<ImportedNotebookNode>()
        val embeddedImages = LinkedHashMap<String, ByteArray>()

        for (item in rawNodes) {
            val obj = item as? Map<String, Any?> ?: continue
            val title = firstNonBlankString(obj["title"], obj["name"])?.take(100) ?: continue
            val id = (obj["id"] as? String)?.trim().orEmpty()
            if (id.isNotEmpty()) {
                nodeIdToTitle[id] = title
            }

            val rawCategory = firstNonBlankString(obj["nodeType"], obj["category"], obj["type"])
            val category = resolveNodeCategory(rawCategory)
            val subtitle = (obj["subtitle"] as? String)?.trim().orEmpty().take(140)
            val eraTag = (obj["eraTag"] as? String)?.trim().orEmpty().take(60)
            val status = (obj["status"] as? String)?.trim()?.ifBlank { null }?.take(60) ?: "Canon"
            val traits = extractJoinedField(obj["traits"], 600)
            val visualTraits = extractJoinedField(obj["visualTraits"], 600)

            val rawSpecies = firstNonBlankString(
                obj["speciesCode"],
                (obj["speciesClassification"] as? Map<String, Any?>)?.get("canonicalCode")
            ).orEmpty()
            val normalizedSpecies = rawSpecies.trim().let { raw ->
                if (raw.isEmpty()) "" else (SpeciesClassification.parse(raw)?.serialize() ?: raw).take(120)
            }

            val rawSummary = firstNonBlankString(obj["summary"], obj["content"]).orEmpty()
            val mediaList = ArrayList<LoreMediaRef>()
            val rawMedia = obj["media"] as? List<Any?>
            if (rawMedia != null) {
                for (mediaItem in rawMedia) {
                    when (mediaItem) {
                        is Map<*, *> -> {
                            val rawFile = firstNonBlankString(
                                mediaItem["filename"],
                                mediaItem["relativePath"],
                                mediaItem["path"]
                            ).orEmpty()
                            val safeFile = LoreMediaRefCodec.sanitizeFilename(rawFile)
                            if (safeFile.isNotEmpty()) {
                                val slot = LoreMediaRefCodec.normalizeSlot(
                                    (mediaItem["slot"] as? String).orEmpty(),
                                    safeFile
                                )
                                val caption = (mediaItem["caption"] as? String)?.trim().orEmpty()
                                val sourceUrl = (mediaItem["sourceUrl"] as? String)?.trim().orEmpty()
                                mediaList.add(LoreMediaRef(slot, safeFile, caption, sourceUrl))
                            }
                        }
                        is String -> {
                            val safeFile = LoreMediaRefCodec.sanitizeFilename(mediaItem)
                            if (safeFile.isNotEmpty()) {
                                mediaList.add(
                                    LoreMediaRef(
                                        slot = LoreMediaRefCodec.normalizeSlot("", safeFile),
                                        filename = safeFile
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Strip any accidental inline Base64 data URIs in summary into embeddedImages
            val cleanedSummary = extractInlineDataUrisFromText(
                text = rawSummary,
                nodeTitle = title,
                mediaOut = mediaList,
                embeddedImagesOut = embeddedImages
            ).trim().take(MAX_SUMMARY_CHARS)

            importedNodes.add(
                ImportedNotebookNode(
                    title = title,
                    nodeType = category.name,
                    subtitle = subtitle,
                    summary = cleanedSummary,
                    eraTag = eraTag,
                    traits = traits,
                    visualTraits = visualTraits,
                    speciesCode = normalizedSpecies,
                    status = status,
                    media = deduplicateMedia(mediaList)
                )
            )
        }

        if (importedNodes.isEmpty()) {
            return NotebookParseResult.Failure(
                "JSON packet parsed successfully but contained 0 valid lore nodes with a title or name."
            )
        }

        val importedLinks = ArrayList<ImportedNotebookLink>()
        val rawLinks = root["links"] as? List<Any?>
        if (rawLinks != null) {
            for (item in rawLinks) {
                val obj = item as? Map<String, Any?> ?: continue
                val sourceTitle = firstNonBlankString(
                    obj["sourceTitle"],
                    (obj["sourceId"] as? String)?.let { nodeIdToTitle[it] ?: it }
                ) ?: continue
                val targetTitle = firstNonBlankString(
                    obj["targetTitle"],
                    (obj["targetId"] as? String)?.let { nodeIdToTitle[it] ?: it }
                ) ?: continue
                if (sourceTitle.equals(targetTitle, ignoreCase = true)) continue

                val relType = resolveLinkCategory(
                    firstNonBlankString(obj["relationType"], obj["relationshipType"])
                )
                val relLabel = firstNonBlankString(obj["relationLabel"], obj["label"])
                    ?: relType.label
                val notes = (obj["notes"] as? String)?.trim().orEmpty().take(600)

                importedLinks.add(
                    ImportedNotebookLink(
                        sourceTitle = sourceTitle,
                        targetTitle = targetTitle,
                        relationLabel = relLabel.take(80),
                        relationType = relType.name,
                        notes = notes
                    )
                )
            }
        }

        return NotebookParseResult.Success(
            NotebookImportBundle(
                worldName = worldName.take(80),
                formatDetected = formatDetected,
                nodes = importedNodes,
                links = importedLinks,
                embeddedImages = embeddedImages
            )
        )
    }

    // -------------------------------------------------------------------------
    // Gemini Canvas Markdown & Google Docs .md Parsing Path
    // -------------------------------------------------------------------------

    private data class DecodedRefImage(
        val extension: String,
        val bytes: ByteArray
    )

    private class MutableMarkdownNode(
        var title: String,
        var category: NodeCategory
    ) {
        var subtitle: String = ""
        var eraTag: String = ""
        var status: String = "Canon"
        var traits: String = ""
        var visualTraits: String = ""
        var speciesCode: String = ""
        val media: MutableList<LoreMediaRef> = ArrayList()
        val summaryLines: MutableList<String> = ArrayList()
    }

    private fun parseMarkdownBundle(
        rawMarkdown: String,
        fallbackWorldName: String
    ): NotebookParseResult {
        val rawLines = rawMarkdown.replace("\r\n", "\n").replace("\r", "\n").split('\n')

        // Step 1: Extract & strip bottom-of-file Google Docs Base64 image reference definitions
        val decodedRefImages = LinkedHashMap<String, DecodedRefImage>()
        val contentLines = ArrayList<String>(rawLines.size)

        for (line in rawLines) {
            val refMatch = DOCS_REF_IMAGE_DEF_REGEX.matchEntire(line)
            if (refMatch != null) {
                val refId = refMatch.groupValues[1].trim().lowercase()
                val rawExt = refMatch.groupValues[2].trim().lowercase()
                val base64Payload = refMatch.groupValues[3]
                val decoded = decodeBase64OrNull(base64Payload)
                if (decoded != null && decoded.isNotEmpty()) {
                    decodedRefImages[refId] = DecodedRefImage(
                        extension = normalizeImageExtension(rawExt),
                        bytes = decoded
                    )
                }
                // Always strip the raw Base64 reference line so it never leaks into summary
                continue
            }
            contentLines.add(line)
        }

        var worldName = fallbackWorldName
        var currentSectionCategory = NodeCategory.CHARACTER
        var inRelationshipsIndex = false
        var inConnectionsBlock = false
        var inMediaPlatesBlock = false

        val builders = ArrayList<MutableMarkdownNode>()
        var currentNode: MutableMarkdownNode? = null
        val links = ArrayList<ImportedNotebookLink>()
        val embeddedImages = LinkedHashMap<String, ByteArray>()

        for (line in contentLines) {
            val trimmed = line.trim()

            // H1: World Name
            if (trimmed.startsWith("# ") && !trimmed.startsWith("## ")) {
                val rawH1 = trimmed.removePrefix("# ").trim()
                val cleanedWorld = rawH1
                    .substringBefore(" — World-Bible")
                    .substringBefore(" - World-Bible")
                    .trim()
                if (cleanedWorld.isNotEmpty()) {
                    worldName = cleanedWorld.take(80)
                }
                continue
            }

            // H2: Category Section Heading
            if (trimmed.startsWith("## ") && !trimmed.startsWith("### ")) {
                val heading = trimmed.removePrefix("## ").trim()
                currentSectionCategory = resolveSectionHeadingCategory(heading)
                inRelationshipsIndex = false
                inConnectionsBlock = false
                inMediaPlatesBlock = false
                currentNode = null
                continue
            }

            // H3: Entry Title OR Linked Relationships Index
            if (trimmed.startsWith("### ") && !trimmed.startsWith("#### ")) {
                val heading = trimmed.removePrefix("### ").trim()
                inConnectionsBlock = false
                inMediaPlatesBlock = false
                if (heading.equals("Linked Relationships Index", ignoreCase = true) ||
                    heading.equals("Relationships Index", ignoreCase = true)
                ) {
                    inRelationshipsIndex = true
                    currentNode = null
                } else {
                    inRelationshipsIndex = false
                    val node = MutableMarkdownNode(
                        title = heading.take(100),
                        category = currentSectionCategory
                    )
                    builders.add(node)
                    currentNode = node
                }
                continue
            }

            // Relationships Index entries
            if (inRelationshipsIndex) {
                val relMatch = RELATIONSHIP_INDEX_REGEX.matchEntire(trimmed)
                if (relMatch != null) {
                    val src = relMatch.groupValues[1].trim()
                    val label = relMatch.groupValues[2].trim()
                    val relTypeRaw = relMatch.groupValues[3].trim()
                    val dst = relMatch.groupValues[4].trim()
                    val notes = relMatch.groupValues[5].trim()
                    if (src.isNotEmpty() && dst.isNotEmpty() && !src.equals(dst, ignoreCase = true)) {
                        val relCat = resolveLinkCategory(relTypeRaw)
                        links.add(
                            ImportedNotebookLink(
                                sourceTitle = src,
                                targetTitle = dst,
                                relationLabel = label.ifBlank { relCat.label }.take(80),
                                relationType = relCat.name,
                                notes = notes.take(600)
                            )
                        )
                    }
                }
                continue
            }

            val node = currentNode ?: continue

            // Detect **Connections:** block header
            if (trimmed.equals("**Connections:**", ignoreCase = true) ||
                trimmed.equals("Connections:", ignoreCase = true)
            ) {
                inConnectionsBlock = true
                inMediaPlatesBlock = false
                continue
            }

            // Detect **Media Plates:** block header
            if (trimmed.equals("**Media Plates:**", ignoreCase = true) ||
                trimmed.equals("Media Plates:", ignoreCase = true)
            ) {
                inMediaPlatesBlock = true
                inConnectionsBlock = false
                continue
            }

            if (inConnectionsBlock) {
                if (trimmed.isEmpty()) {
                    inConnectionsBlock = false
                    continue
                }
                val connMatch = CONNECTION_BULLET_REGEX.matchEntire(trimmed)
                if (connMatch != null) {
                    val label = connMatch.groupValues[1].trim()
                    val target = connMatch.groupValues[2].trim().trim('*')
                    if (target.isNotEmpty() && !target.equals(node.title, ignoreCase = true)) {
                        links.add(
                            ImportedNotebookLink(
                                sourceTitle = node.title,
                                targetTitle = target,
                                relationLabel = label.ifBlank { "Connected to" }.take(80),
                                relationType = LinkCategory.LORE_BINDING.name
                            )
                        )
                    }
                    continue
                } else {
                    inConnectionsBlock = false
                }
            }

            // Parse metadata lines (with or without leading bullet; supports pipe-joined meta line from WorldBibleExporter)
            if (!trimmed.startsWith("|") && tryApplyMetadataLine(trimmed, node)) {
                continue
            }

            // Extract images in all 4 formats from the line (stripping raw image tags & Base64 from summary)
            val cleanedLine = extractMarkdownImagesFromLine(
                line = line,
                node = node,
                decodedRefImages = decodedRefImages,
                embeddedImagesOut = embeddedImages
            )

            if (inMediaPlatesBlock && cleanedLine.trim().let { it.isEmpty() || it == "-" || it == "*" }) {
                continue
            }
            if (inMediaPlatesBlock && cleanedLine.trim().isNotEmpty()) {
                inMediaPlatesBlock = false
            }

            // If the entire line was an image marker, skip adding an orphan blank bullet
            if (cleanedLine.trim() == "-" || cleanedLine.trim() == "*") {
                continue
            }

            // Preserve prose, blockquotes, and Markdown tables verbatim
            if (cleanedLine.isNotBlank() || node.summaryLines.isNotEmpty()) {
                node.summaryLines.add(cleanedLine)
            }
        }

        val importedNodes = builders
            .filter { it.title.isNotBlank() }
            .map { b ->
                val rawSummary = b.summaryLines
                    .joinToString("\n")
                    .replace(Regex("\n{3,}"), "\n\n")
                    .trim()
                    .take(MAX_SUMMARY_CHARS)

                ImportedNotebookNode(
                    title = b.title,
                    nodeType = b.category.name,
                    subtitle = b.subtitle.trim().take(140),
                    summary = rawSummary,
                    eraTag = b.eraTag.trim().take(60),
                    traits = b.traits.trim().take(600),
                    visualTraits = b.visualTraits.trim().take(600),
                    speciesCode = b.speciesCode.trim().take(120),
                    status = b.status.trim().ifBlank { "Canon" }.take(60),
                    media = deduplicateMedia(b.media)
                )
            }

        if (importedNodes.isEmpty()) {
            return NotebookParseResult.Failure(
                "No lore entries were found. Use `### Entry Title` headings in Markdown or a valid JSON `nodes` array."
            )
        }

        // Deduplicate links when an edge appears in both a node's **Connections:** and ### Linked Relationships Index,
        // preferring the richer entry with explicit notes / non-default relationType.
        val dedupedLinks = LinkedHashMap<String, ImportedNotebookLink>()
        for (link in links) {
            val key = "${link.sourceTitle.lowercase()}|${link.targetTitle.lowercase()}|${link.relationLabel.lowercase()}"
            val existing = dedupedLinks[key]
            if (existing == null ||
                (existing.relationType == LinkCategory.LORE_BINDING.name && link.relationType != LinkCategory.LORE_BINDING.name) ||
                (existing.notes.isBlank() && link.notes.isNotBlank())
            ) {
                dedupedLinks[key] = link
            }
        }

        return NotebookParseResult.Success(
            NotebookImportBundle(
                worldName = worldName.take(80),
                formatDetected = FORMAT_CANVAS_MARKDOWN,
                nodes = importedNodes,
                links = dedupedLinks.values.toList(),
                embeddedImages = embeddedImages
            )
        )
    }

    /**
     * Parses a metadata line (with or without leading `-` / `*`, single or pipe-separated).
     * Returns `true` if the entire line was recognized as metadata so it is excluded from `summary`.
     */
    private fun tryApplyMetadataLine(trimmedLine: String, node: MutableMarkdownNode): Boolean {
        if (!trimmedLine.contains("**")) return false

        val withoutBullet = trimmedLine.removePrefix("- ").removePrefix("* ").trim()
        if (!withoutBullet.startsWith("**")) return false

        // Split combined metadata line like: **Category:** Character | **Era / Arc:** First Age | **Status:** Canon
        val segments = if (withoutBullet.contains(" | **")) {
            withoutBullet.split(Regex("""\s*\|\s*(?=\*\*)"""))
        } else {
            listOf(withoutBullet)
        }

        var matchedAny = false
        for (segment in segments) {
            val match = BOLD_META_SEGMENT_REGEX.matchEntire(segment.trim()) ?: return false
            val key = match.groupValues[1].trim().lowercase()
            val value = match.groupValues[2].trim()

            when (key) {
                "category", "node type", "type" -> {
                    node.category = resolveNodeCategory(value)
                    matchedAny = true
                }
                "subtitle", "role / subtitle", "role", "epithet" -> {
                    if (value.isNotEmpty()) node.subtitle = value
                    matchedAny = true
                }
                "era", "era / arc", "timeline / era", "arc" -> {
                    if (value.isNotEmpty()) node.eraTag = value
                    matchedAny = true
                }
                "status", "canon status" -> {
                    if (value.isNotEmpty()) node.status = value
                    matchedAny = true
                }
                "species classification", "species code", "species tier", "species" -> {
                    val backtickCode = Regex("""`([^`]+)`""").find(value)?.groupValues?.get(1)?.trim()
                    val candidate = backtickCode ?: value
                    val parsed = SpeciesClassification.parse(candidate)
                    node.speciesCode = parsed?.serialize() ?: candidate.take(120)
                    matchedAny = true
                }
                "traits", "consistency traits", "rules" -> {
                    if (value.isNotEmpty()) {
                        node.traits = if (node.traits.isBlank()) value else "${node.traits} | $value"
                    }
                    matchedAny = true
                }
                "visual traits", "appearance", "visual" -> {
                    if (value.isNotEmpty()) {
                        node.visualTraits = if (node.visualTraits.isBlank()) value else "${node.visualTraits} | $value"
                    }
                    matchedAny = true
                }
                "external references", "source", "sources" -> {
                    if (value.isNotEmpty()) {
                        val refToken = "Link: $value"
                        node.traits = if (node.traits.isBlank()) refToken else "${node.traits} | $refToken"
                    }
                    matchedAny = true
                }
                else -> return false
            }
        }
        return matchedAny
    }

    private fun extractMarkdownImagesFromLine(
        line: String,
        node: MutableMarkdownNode,
        decodedRefImages: Map<String, DecodedRefImage>,
        embeddedImagesOut: MutableMap<String, ByteArray>
    ): String {
        var working = line
        val nodeSlug = LoreMediaRefCodec.normalizeSlot("", node.title).take(32)

        // Format A: Google Docs reference images ![Caption][image1]
        working = MD_REF_IMAGE_REGEX.replace(working) { match ->
            val caption = match.groupValues[1].trim()
            val refId = match.groupValues[2].trim().lowercase()
            val decoded = decodedRefImages[refId]
            if (decoded != null) {
                val rawName = "${nodeSlug}_${refId}.${decoded.extension}"
                val safeName = LoreMediaRefCodec.sanitizeFilename(rawName)
                    .ifEmpty { "${refId}.${decoded.extension}" }
                embeddedImagesOut[safeName] = decoded.bytes
                val slot = LoreMediaRefCodec.normalizeSlot(caption.ifBlank { refId }, safeName)
                node.media.add(
                    LoreMediaRef(
                        slot = slot,
                        filename = safeName,
                        caption = caption
                    )
                )
            } else {
                // Keep clean reference even if Base64 definition was absent
                val safeName = LoreMediaRefCodec.sanitizeFilename("${refId}.png")
                if (safeName.isNotEmpty()) {
                    node.media.add(
                        LoreMediaRef(
                            slot = LoreMediaRefCodec.normalizeSlot(caption.ifBlank { refId }, safeName),
                            filename = safeName,
                            caption = caption
                        )
                    )
                }
            }
            ""
        }

        // Format B: Inline Base64 data URIs ![Caption](data:image/png;base64,...)
        working = extractInlineDataUrisFromText(
            text = working,
            nodeTitle = node.title,
            mediaOut = node.media,
            embeddedImagesOut = embeddedImagesOut
        )

        // Format C: Standard Markdown image links ![Caption](media/plate_01.png) or ![Caption](https://...)
        working = MD_STANDARD_IMAGE_REGEX.replace(working) { match ->
            val caption = match.groupValues[1].trim()
            val target = match.groupValues[2].trim()
            if (target.startsWith("data:", ignoreCase = true)) {
                // Malformed data URI — strip to avoid leaking Base64
                return@replace ""
            }
            val isRemoteUrl = target.startsWith("http://", ignoreCase = true) ||
                target.startsWith("https://", ignoreCase = true)
            val filenameSource = if (isRemoteUrl) {
                target.substringBefore('?').substringAfterLast('/').ifBlank { "${nodeSlug}_plate.png" }
            } else {
                target.removePrefix("./").removePrefix("media/")
            }
            val safeName = LoreMediaRefCodec.sanitizeFilename(filenameSource)
            if (safeName.isNotEmpty()) {
                val slot = LoreMediaRefCodec.normalizeSlot("", safeName)
                node.media.add(
                    LoreMediaRef(
                        slot = slot,
                        filename = safeName,
                        caption = caption,
                        sourceUrl = if (isRemoteUrl) target else ""
                    )
                )
            }
            ""
        }

        // Format D: Canvas bracket markers [IMAGE: plate_01.png | Comparative Diagram]
        working = CANVAS_BRACKET_IMAGE_REGEX.replace(working) { match ->
            val rawTarget = match.groupValues[1].trim()
            val caption = match.groupValues[2].trim()
            val safeName = LoreMediaRefCodec.sanitizeFilename(rawTarget.removePrefix("./").removePrefix("media/"))
            if (safeName.isNotEmpty()) {
                val slot = LoreMediaRefCodec.normalizeSlot("", safeName)
                node.media.add(
                    LoreMediaRef(
                        slot = slot,
                        filename = safeName,
                        caption = caption
                    )
                )
            }
            ""
        }

        return working
    }

    private fun extractInlineDataUrisFromText(
        text: String,
        nodeTitle: String,
        mediaOut: MutableList<LoreMediaRef>,
        embeddedImagesOut: MutableMap<String, ByteArray>
    ): String {
        if (!text.contains("data:image/", ignoreCase = true)) return text
        val nodeSlug = LoreMediaRefCodec.normalizeSlot("", nodeTitle).take(32)
        var counter = mediaOut.size + 1
        return MD_INLINE_DATA_URI_IMAGE_REGEX.replace(text) { match ->
            val caption = match.groupValues[1].trim()
            val rawExt = match.groupValues[2].trim().lowercase()
            val base64Payload = match.groupValues[3]
            val decoded = decodeBase64OrNull(base64Payload)
            if (decoded != null && decoded.isNotEmpty()) {
                val ext = normalizeImageExtension(rawExt)
                val safeName = LoreMediaRefCodec.sanitizeFilename("${nodeSlug}_plate_${counter}.$ext")
                    .ifEmpty { "plate_${counter}.$ext" }
                counter++
                embeddedImagesOut[safeName] = decoded
                val slot = LoreMediaRefCodec.normalizeSlot(caption, safeName)
                mediaOut.add(LoreMediaRef(slot = slot, filename = safeName, caption = caption))
            }
            ""
        }
    }

    private fun normalizeImageExtension(rawSubtype: String): String = when (rawSubtype.lowercase()) {
        "jpeg", "jpg" -> "jpg"
        "png" -> "png"
        "webp" -> "webp"
        "gif" -> "gif"
        "svg+xml", "svg" -> "svg"
        else -> "png"
    }

    private fun deduplicateMedia(items: List<LoreMediaRef>): List<LoreMediaRef> {
        val serialized = LoreMediaRefCodec.serializeList(items)
        return LoreMediaRefCodec.parseList(serialized)
    }

    private fun resolveNodeCategory(raw: String?): NodeCategory {
        if (raw.isNullOrBlank()) return NodeCategory.CHARACTER
        val normalized = raw.trim()
        NodeCategory.entries.firstOrNull {
            it.name.equals(normalized, ignoreCase = true) ||
                it.label.equals(normalized, ignoreCase = true)
        }?.let { return it }

        return when (normalized.lowercase()) {
            "characters", "character", "npc", "protagonist" -> NodeCategory.CHARACTER
            "species", "species & biology", "creature", "fauna", "flora", "fakemon" -> NodeCategory.SPECIES
            "factions", "faction", "organization", "guild", "order" -> NodeCategory.FACTION
            "culture", "cultures", "society", "culture & society" -> NodeCategory.CULTURE
            "locations", "location", "place", "region", "city", "landmark" -> NodeCategory.LOCATION
            "ecosystem", "ecosystems", "biome", "biome & ecology", "ecology" -> NodeCategory.ECOSYSTEM
            "items", "item", "artifact", "artifacts", "relic", "weapon" -> NodeCategory.ARTIFACT
            "economy", "economy & resource", "resource", "resources", "currency" -> NodeCategory.ECONOMY_RESOURCE
            "universal law", "universal laws", "universal science", "science", "physics", "law" -> NodeCategory.UNIVERSAL_LAW
            "magic", "magic system", "magic & tech", "technology", "tech" -> NodeCategory.MAGIC_SYSTEM
            "myth", "religion", "myth & religion", "deity", "pantheon" -> NodeCategory.MYTH_RELIGION
            "timeline", "event", "plot", "plot / event", "plot point", "history", "lore" -> NodeCategory.TIMELINE_EVENT
            else -> NodeCategory.CHARACTER
        }
    }

    private fun resolveSectionHeadingCategory(heading: String): NodeCategory {
        val h = heading.trim().lowercase()
        return when {
            h.contains("character") -> NodeCategory.CHARACTER
            h.contains("species") || h.contains("biology") || h.contains("fauna") -> NodeCategory.SPECIES
            h.contains("faction") || h.contains("guild") || h.contains("organization") -> NodeCategory.FACTION
            h.contains("culture") || h.contains("society") -> NodeCategory.CULTURE
            h.contains("biome") || h.contains("ecology") || h.contains("ecosystem") -> NodeCategory.ECOSYSTEM
            h.contains("location") || h.contains("geography") || h.contains("place") || h.contains("region") -> NodeCategory.LOCATION
            h.contains("artifact") || h.contains("item") || h.contains("relic") -> NodeCategory.ARTIFACT
            h.contains("economy") || h.contains("resource") -> NodeCategory.ECONOMY_RESOURCE
            h.contains("universal") || h.contains("science") || h.contains("law") -> NodeCategory.UNIVERSAL_LAW
            h.contains("magic") || h.contains("tech") -> NodeCategory.MAGIC_SYSTEM
            h.contains("myth") || h.contains("religion") -> NodeCategory.MYTH_RELIGION
            h.contains("timeline") || h.contains("plot") || h.contains("event") || h.contains("history") -> NodeCategory.TIMELINE_EVENT
            else -> NodeCategory.CHARACTER
        }
    }

    private fun resolveLinkCategory(raw: String?): LinkCategory {
        if (raw.isNullOrBlank()) return LinkCategory.LORE_BINDING
        val normalized = raw.trim()
        LinkCategory.entries.firstOrNull {
            it.name.equals(normalized, ignoreCase = true) ||
                it.label.equals(normalized, ignoreCase = true)
        }?.let { return it }
        return LinkCategory.LORE_BINDING
    }

    private fun firstNonBlankString(vararg values: Any?): String? {
        for (v in values) {
            val str = (v as? String)?.trim()
            if (!str.isNullOrEmpty()) return str
        }
        return null
    }

    private fun extractJoinedField(raw: Any?, maxLen: Int): String = when (raw) {
        is String -> raw.trim().take(maxLen)
        is List<*> -> raw.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
            .joinToString(" | ")
            .take(maxLen)
        else -> ""
    }

    // -------------------------------------------------------------------------
    // Strict Pure-Kotlin JSON Parser (Zero org.json / Android dependencies)
    // -------------------------------------------------------------------------

    private class JsonSyntaxException(message: String) : IllegalArgumentException(message)

    private class PureJsonParser(private val src: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) throw JsonSyntaxException("Unexpected end of JSON input")
            val value = when (val ch = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw JsonSyntaxException("Unexpected character '$ch' at index $pos")
            }
            return value
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek('}')) {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                if (!peek('"')) throw JsonSyntaxException("Expected string key at index $pos")
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (peek(',')) {
                    pos++
                } else if (peek('}')) {
                    pos++
                    return map
                } else {
                    throw JsonSyntaxException("Expected ',' or '}' at index $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (peek(']')) {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                if (peek(',')) {
                    pos++
                } else if (peek(']')) {
                    pos++
                    return list
                } else {
                    throw JsonSyntaxException("Expected ',' or ']' at index $pos")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw JsonSyntaxException("Unterminated escape sequence")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) {
                                    throw JsonSyntaxException("Incomplete unicode escape at index $pos")
                                }
                                val hex = src.substring(pos, pos + 4)
                                val codePoint = hex.toIntOrNull(16)
                                    ?: throw JsonSyntaxException("Invalid unicode escape '\\u$hex'")
                                sb.append(codePoint.toChar())
                                pos += 4
                            }
                            else -> throw JsonSyntaxException("Invalid escape '\\$esc' at index ${pos - 1}")
                        }
                    }
                    else -> {
                        if (ch.code < 0x20) {
                            throw JsonSyntaxException("Unescaped control character in string at index ${pos - 1}")
                        }
                        sb.append(ch)
                    }
                }
            }
            throw JsonSyntaxException("Unterminated JSON string")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (peek('-')) pos++
            if (pos >= src.length || src[pos] !in '0'..'9') {
                throw JsonSyntaxException("Invalid number at index $start")
            }
            while (pos < src.length && src[pos] in '0'..'9') pos++
            var isFloating = false
            if (pos < src.length && src[pos] == '.') {
                isFloating = true
                pos++
                if (pos >= src.length || src[pos] !in '0'..'9') {
                    throw JsonSyntaxException("Invalid fractional number at index $start")
                }
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloating = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                if (pos >= src.length || src[pos] !in '0'..'9') {
                    throw JsonSyntaxException("Invalid exponent in number at index $start")
                }
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            val token = src.substring(start, pos)
            return if (isFloating) {
                token.toDoubleOrNull() ?: throw JsonSyntaxException("Invalid double '$token'")
            } else {
                token.toLongOrNull() ?: token.toDoubleOrNull()
                    ?: throw JsonSyntaxException("Invalid integer '$token'")
            }
        }

        private fun parseLiteral(expected: String, result: Any?): Any? {
            if (!src.startsWith(expected, pos)) {
                throw JsonSyntaxException("Expected '$expected' at index $pos")
            }
            pos += expected.length
            return result
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos] in charArrayOf(' ', '\t', '\r', '\n')) {
                pos++
            }
        }

        private fun peek(expected: Char): Boolean = pos < src.length && src[pos] == expected

        private fun expect(expected: Char) {
            if (pos >= src.length || src[pos] != expected) {
                throw JsonSyntaxException("Expected '$expected' at index $pos")
            }
            pos++
        }
    }
}
