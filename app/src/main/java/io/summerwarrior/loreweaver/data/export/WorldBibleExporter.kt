package io.summerwarrior.loreweaver.data.export

import io.summerwarrior.loreweaver.data.model.LinkCategory
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreMediaRef
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.model.NodeCategory
import io.summerwarrior.loreweaver.data.model.SpeciesClassification

/**
 * Pure-Kotlin exporter that converts LoreWeaver workspace nodes, links, universal laws,
 * and character records into:
 * 1) `world_bible.json` — Read-only JSON bundle standardized for Nexus Master Hub & PixelForge.
 * 2) `MPV_01_LORE_AND_WIKI.md` — Structured Markdown grouped by category for Gemini Notebook / Google Docs sync.
 *
 * Intentionally free of `android.*` imports for Compose Multiplatform portability.
 */
object WorldBibleExporter {

    const val SCHEMA_VERSION = "1.0.0"
    const val SOURCE_APP = "LoreWeaver"
    const val JSON_FILENAME = "world_bible.json"
    const val MARKDOWN_FILENAME = "MPV_01_LORE_AND_WIKI.md"

    private val URL_REGEX = Regex("""https?://[^\s|"'<>)\]]+""", RegexOption.IGNORE_CASE)

    private val METADATA_TRAIT_PREFIXES = listOf(
        "source:",
        "link:",
        "prompt type:",
        "tied to:"
    )

    private val VISUAL_TRAIT_PREFIXES = listOf(
        "visual:",
        "appearance:",
        "look:",
        "design:",
        "color:",
        "form:"
    )

    private val VISUAL_FALLBACK_CATEGORIES = setOf(
        NodeCategory.CHARACTER,
        NodeCategory.SPECIES,
        NodeCategory.LOCATION,
        NodeCategory.ARTIFACT,
        NodeCategory.ECOSYSTEM
    )

    /**
     * Deterministically maps all 12 [NodeCategory] values into the 6 canonical downstream buckets
     * expected by Nexus Master Hub and PixelForge.
     */
    fun mapCategoryToExportType(category: NodeCategory): String = when (category) {
        NodeCategory.CHARACTER -> "characters"
        NodeCategory.FACTION,
        NodeCategory.CULTURE -> "factions"
        NodeCategory.LOCATION,
        NodeCategory.ECOSYSTEM -> "locations"
        NodeCategory.SPECIES -> "species"
        NodeCategory.ARTIFACT,
        NodeCategory.ECONOMY_RESOURCE -> "items"
        NodeCategory.TIMELINE_EVENT,
        NodeCategory.UNIVERSAL_LAW,
        NodeCategory.MAGIC_SYSTEM,
        NodeCategory.MYTH_RELIGION -> "lore"
    }

    /**
     * Extracts clean, deduplicated visual descriptors from a node:
     * 1. Prioritizes the dedicated [LoreNode.visualTraits] field first (cleaned of metadata/URL tokens,
     *    stripping any redundant visual prefixes).
     * 2. Merges any traits with explicit visual prefixes (`Visual:`, `Appearance:`, `Look:`, `Design:`,
     *    `Color:`, `Form:`) from [LoreNode.traits], deduplicating case-insensitively while preserving order.
     * 3. If both dedicated visual traits and explicit visual-prefixed traits are empty, falls back to
     *    cleaned non-metadata traits ONLY for visual categories (`CHARACTER`, `SPECIES`, `LOCATION`,
     *    `ARTIFACT`, `ECOSYSTEM`); returns an empty list for abstract categories unless explicit visual
     *    traits exist.
     */
    fun extractVisualTraits(node: LoreNode): List<String> {
        fun isCleanToken(token: String): Boolean =
            token.isNotEmpty() &&
                METADATA_TRAIT_PREFIXES.none { prefix -> token.startsWith(prefix, ignoreCase = true) } &&
                !token.contains("http://", ignoreCase = true) &&
                !token.contains("https://", ignoreCase = true)

        fun stripVisualPrefixIfAny(token: String): String {
            val matchedPrefix = VISUAL_TRAIT_PREFIXES.firstOrNull { prefix ->
                token.startsWith(prefix, ignoreCase = true)
            }
            return if (matchedPrefix != null) token.substring(matchedPrefix.length).trim() else token
        }

        val combinedVisual = ArrayList<String>()
        val seenLower = HashSet<String>()

        // 1. Dedicated visualTraits field always takes first priority
        for (rawToken in node.parsedVisualTraitsList) {
            val token = rawToken.trim()
            if (!isCleanToken(token)) continue
            val normalized = stripVisualPrefixIfAny(token)
            if (normalized.isNotEmpty() && seenLower.add(normalized.lowercase())) {
                combinedVisual.add(normalized)
            }
        }

        val cleanedTraits = node.parsedTraitsList
            .map { it.trim() }
            .filter(::isCleanToken)

        // 2. Merge explicit visual-prefixed traits from general traits
        for (token in cleanedTraits) {
            val matchedPrefix = VISUAL_TRAIT_PREFIXES.firstOrNull { prefix ->
                token.startsWith(prefix, ignoreCase = true)
            }
            if (matchedPrefix != null) {
                val stripped = token.substring(matchedPrefix.length).trim()
                if (stripped.isNotEmpty() && seenLower.add(stripped.lowercase())) {
                    combinedVisual.add(stripped)
                }
            }
        }

        if (combinedVisual.isNotEmpty()) {
            return combinedVisual
        }

        if (node.category !in VISUAL_FALLBACK_CATEGORIES) {
            return emptyList()
        }

        val fallback = ArrayList<String>()
        for (token in cleanedTraits) {
            val isBareVisualPrefix = VISUAL_TRAIT_PREFIXES.any { prefix ->
                token.equals(prefix, ignoreCase = true)
            }
            if (!isBareVisualPrefix && seenLower.add(token.lowercase())) {
                fallback.add(token)
            }
        }
        return fallback
    }

    fun extractExternalLinks(node: LoreNode): List<String> {
        val sources = listOf(node.summary, node.traits, node.subtitle)
        val urls = linkedSetOf<String>()
        for (text in sources) {
            if (text.isBlank()) continue
            URL_REGEX.findAll(text).forEach { match ->
                val cleaned = match.value.trimEnd('.', ',', ';', ')', ']')
                if (cleaned.startsWith("http://", ignoreCase = true) ||
                    cleaned.startsWith("https://", ignoreCase = true)
                ) {
                    urls.add(cleaned)
                }
            }
        }
        return urls.toList()
    }

    fun buildNodeTags(node: LoreNode): List<String> {
        val tags = linkedSetOf<String>()
        if (node.status.isNotBlank()) tags.add(node.status.trim())
        if (node.eraTag.isNotBlank()) tags.add(node.eraTag.trim())
        if (node.subtitle.isNotBlank()) tags.add(node.subtitle.trim())
        if (node.worldName.isNotBlank()) tags.add(node.worldName.trim())
        return tags.toList()
    }

    fun buildNodeContent(node: LoreNode): String = buildString {
        if (node.subtitle.isNotBlank()) {
            append(node.subtitle.trim())
            if (node.summary.isNotBlank()) append("\n\n")
        }
        if (node.summary.isNotBlank()) {
            append(node.summary.trim())
        }
        val traits = node.parsedTraitsList
        if (traits.isNotEmpty()) {
            if (isNotEmpty()) append("\n\n")
            append("Traits: ")
            append(traits.joinToString(", "))
        }
    }.trim()

    /**
     * Generates `world_bible.json` with backward-compatible keys plus standardized downstream
     * fields (`name`, `type`, `subtitle`, `eraTag`, `status`, `visualTraits`).
     */
    fun exportWorldBibleJson(
        worldName: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        publishedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val cleanWorld = worldName.trim().ifBlank { "Untitled Story" }
        val sb = StringBuilder(4096)
        sb.appendLine("{")
        sb.appendLine("""  "schemaVersion": "${escapeJson(SCHEMA_VERSION)}",""")
        sb.appendLine("""  "sourceApp": "${escapeJson(SOURCE_APP)}",""")
        sb.appendLine("""  "worldName": "${escapeJson(cleanWorld)}",""")
        sb.appendLine("""  "publishedAtMillis": $publishedAtMillis,""")
        sb.appendLine("""  "readOnlyForUsers": true,""")

        // Nodes array
        sb.appendLine("""  "nodes": [""")
        nodes.forEachIndexed { idx, node ->
            val category = NodeCategory.fromString(node.nodeType)
            val exportType = mapCategoryToExportType(category)
            val trimmedTitle = node.title.trim()
            val trimmedSubtitle = node.subtitle.trim()
            val trimmedEraTag = node.eraTag.trim()
            val trimmedStatus = node.status.trim()
            val tags = buildNodeTags(node)
            val traits = node.parsedTraitsList
            val visualTraits = extractVisualTraits(node)
            val externalLinks = extractExternalLinks(node)
            val content = buildNodeContent(node)
            val species = node.parsedSpeciesClassification
            val canonicalSpeciesCode = species?.serialize() ?: node.speciesCode.trim()
            val mediaRefs = node.parsedMediaRefs

            sb.appendLine("    {")
            sb.appendLine("""      "id": "${escapeJson(node.id)}",""")
            sb.appendLine("""      "name": "${escapeJson(trimmedTitle)}",""")
            sb.appendLine("""      "title": "${escapeJson(trimmedTitle)}",""")
            sb.appendLine("""      "type": "${escapeJson(exportType)}",""")
            sb.appendLine("""      "category": "${escapeJson(category.name)}",""")
            sb.appendLine("""      "subtitle": "${escapeJson(trimmedSubtitle)}",""")
            sb.appendLine("""      "eraTag": "${escapeJson(trimmedEraTag)}",""")
            sb.appendLine("""      "status": "${escapeJson(trimmedStatus)}",""")
            sb.appendLine("""      "summary": "${escapeJson(node.summary.trim())}",""")
            sb.appendLine("""      "content": "${escapeJson(content)}",""")
            sb.appendLine("""      "tags": ${formatJsonStringArray(tags)},""")
            sb.appendLine("""      "traits": ${formatJsonStringArray(traits)},""")
            sb.appendLine("""      "visualTraits": ${formatJsonStringArray(visualTraits)},""")
            sb.appendLine("""      "speciesCode": "${escapeJson(canonicalSpeciesCode)}",""")
            sb.appendLine("""      "speciesClassification": ${formatSpeciesClassificationJson(species)},""")
            sb.appendLine("""      "media": ${formatMediaRefsJson(mediaRefs)},""")
            sb.appendLine("""      "externalLinks": ${formatJsonStringArray(externalLinks)}""")
            sb.append("    }")
            if (idx < nodes.lastIndex) sb.appendLine(",") else sb.appendLine()
        }
        sb.appendLine("  ],")

        // Links array
        sb.appendLine("""  "links": [""")
        links.forEachIndexed { idx, link ->
            val relType = LinkCategory.fromString(link.relationType).name
            val label = link.relationLabel.trim().ifBlank { LinkCategory.fromString(link.relationType).label }
            sb.appendLine("    {")
            sb.appendLine("""      "sourceId": "${escapeJson(link.sourceNodeId)}",""")
            sb.appendLine("""      "targetId": "${escapeJson(link.targetNodeId)}",""")
            sb.appendLine("""      "relationshipType": "${escapeJson(relType)}",""")
            sb.appendLine("""      "label": "${escapeJson(label)}"""")
            sb.append("    }")
            if (idx < links.lastIndex) sb.appendLine(",") else sb.appendLine()
        }
        sb.appendLine("  ]")
        sb.append("}")
        return sb.toString()
    }

    /**
     * Generates `MPV_01_LORE_AND_WIKI.md` with structured H1/H2/H3 headings grouped by category
     * ready to paste into Google Docs for Gemini Notebook auto-sync.
     */
    fun exportNotebookMarkdown(
        worldName: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        publishedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val cleanWorld = worldName.trim().ifBlank { "Untitled Story" }
        val nodeById = nodes.associateBy { it.id }

        val characters = nodes.filter { it.category == NodeCategory.CHARACTER }.sortedBy { it.title.lowercase() }
        val species = nodes.filter { it.category == NodeCategory.SPECIES }.sortedBy { it.title.lowercase() }
        val factions = nodes.filter {
            it.category in setOf(NodeCategory.FACTION, NodeCategory.CULTURE, NodeCategory.ECONOMY_RESOURCE)
        }.sortedBy { it.title.lowercase() }
        val locations = nodes.filter {
            it.category in setOf(NodeCategory.LOCATION, NodeCategory.ECOSYSTEM)
        }.sortedBy { it.title.lowercase() }
        val magicAndLaws = nodes.filter {
            it.category in setOf(
                NodeCategory.MAGIC_SYSTEM,
                NodeCategory.UNIVERSAL_LAW,
                NodeCategory.ARTIFACT,
                NodeCategory.MYTH_RELIGION
            )
        }.sortedBy { it.title.lowercase() }
        val timelineEvents = nodes.filter { it.category == NodeCategory.TIMELINE_EVENT }.sortedBy { it.eraTag.lowercase() }

        return buildString {
            appendLine("# $cleanWorld — World-Bible & Lore Codex")
            appendLine()
            appendLine("> **Source:** $SOURCE_APP (Schema v$SCHEMA_VERSION) | **Published At (Epoch ms):** `$publishedAtMillis` | **Entries:** ${nodes.size} Nodes, ${links.size} Links")
            appendLine()

            appendCategorySection(
                heading = "Characters",
                emptyNotice = "_No character entries recorded yet._",
                sectionNodes = characters,
                allLinks = links,
                nodeById = nodeById
            )

            appendCategorySection(
                heading = "Species",
                emptyNotice = "_No species entries recorded yet._",
                sectionNodes = species,
                allLinks = links,
                nodeById = nodeById
            )

            appendCategorySection(
                heading = "Factions",
                emptyNotice = "_No faction, culture, or guild entries recorded yet._",
                sectionNodes = factions,
                allLinks = links,
                nodeById = nodeById
            )

            appendCategorySection(
                heading = "Locations",
                emptyNotice = "_No location or ecosystem entries recorded yet._",
                sectionNodes = locations,
                allLinks = links,
                nodeById = nodeById
            )

            appendCategorySection(
                heading = "Magic & Universal Laws",
                emptyNotice = "_No magic systems, universal laws, artifacts, or myths recorded yet._",
                sectionNodes = magicAndLaws,
                allLinks = links,
                nodeById = nodeById
            )

            appendLine("## Timeline & Relationships")
            appendLine()
            if (timelineEvents.isEmpty()) {
                appendLine("_No timeline or plot point entries recorded yet._")
                appendLine()
            } else {
                timelineEvents.forEach { eventNode ->
                    appendNodeMarkdownBlock(eventNode, links, nodeById)
                }
            }

            appendLine("### Linked Relationships Index")
            appendLine()
            if (links.isEmpty()) {
                appendLine("_No inter-node relationships defined yet._")
            } else {
                links.forEach { link ->
                    val srcTitle = nodeById[link.sourceNodeId]?.title?.ifBlank { link.sourceNodeId } ?: link.sourceNodeId
                    val dstTitle = nodeById[link.targetNodeId]?.title?.ifBlank { link.targetNodeId } ?: link.targetNodeId
                    val relCat = LinkCategory.fromString(link.relationType)
                    val label = link.relationLabel.trim().ifBlank { relCat.label }
                    append("- **$srcTitle** — _${label}_ (`${relCat.name}`) → **$dstTitle**")
                    if (link.notes.isNotBlank()) {
                        append(" — ${link.notes.trim()}")
                    }
                    appendLine()
                }
            }
            appendLine()
        }.trimEnd() + "\n"
    }

    private fun StringBuilder.appendCategorySection(
        heading: String,
        emptyNotice: String,
        sectionNodes: List<LoreNode>,
        allLinks: List<LoreLink>,
        nodeById: Map<String, LoreNode>
    ) {
        appendLine("## $heading")
        appendLine()
        if (sectionNodes.isEmpty()) {
            appendLine(emptyNotice)
            appendLine()
            return
        }
        sectionNodes.forEach { node ->
            appendNodeMarkdownBlock(node, allLinks, nodeById)
        }
    }

    private fun StringBuilder.appendNodeMarkdownBlock(
        node: LoreNode,
        allLinks: List<LoreLink>,
        nodeById: Map<String, LoreNode>
    ) {
        val title = node.title.trim().ifBlank { "Untitled Entry" }
        appendLine("### $title")
        appendLine()

        val metaParts = buildList {
            add("**Category:** ${node.category.label}")
            if (node.subtitle.isNotBlank()) add("**Role / Subtitle:** ${node.subtitle.trim()}")
            if (node.eraTag.isNotBlank()) add("**Era / Arc:** ${node.eraTag.trim()}")
            if (node.status.isNotBlank()) add("**Status:** ${node.status.trim()}")
        }
        appendLine("- ${metaParts.joinToString(" | ")}")

        val species = node.parsedSpeciesClassification
        if (species != null) {
            appendLine("- **Species Classification:** ${species.displayBadge()} (`${species.serialize()}`)")
        }

        val traits = node.parsedTraitsList
        if (traits.isNotEmpty()) {
            appendLine("- **Traits:** ${traits.joinToString(", ")}")
        }

        val visualTraits = extractVisualTraits(node)
        if (visualTraits.isNotEmpty()) {
            appendLine("- **Visual Traits:** ${visualTraits.joinToString(", ")}")
        }

        val externalLinks = extractExternalLinks(node)
        if (externalLinks.isNotEmpty()) {
            appendLine("- **External References:** ${externalLinks.joinToString(", ")}")
        }

        if (node.summary.isNotBlank()) {
            appendLine()
            appendLine(node.summary.trim())
        }

        val mediaRefs = node.parsedMediaRefs
        if (mediaRefs.isNotEmpty()) {
            appendLine()
            appendLine("**Media Plates:**")
            mediaRefs.forEach { ref ->
                val alt = ref.caption.trim().ifBlank { ref.filename }
                appendLine("- ![$alt](media/${ref.filename})")
            }
        }

        val outgoing = allLinks.filter { it.sourceNodeId == node.id }
        if (outgoing.isNotEmpty()) {
            appendLine()
            appendLine("**Connections:**")
            outgoing.forEach { link ->
                val targetName = nodeById[link.targetNodeId]?.title?.ifBlank { link.targetNodeId } ?: link.targetNodeId
                val label = link.relationLabel.trim().ifBlank { LinkCategory.fromString(link.relationType).label }
                appendLine("- `$label` → $targetName")
            }
        }
        appendLine()
    }

    private fun formatMediaRefsJson(refs: List<LoreMediaRef>): String {
        if (refs.isEmpty()) return "[]"
        return refs.joinToString(
            prefix = "[",
            postfix = "]",
            separator = ", "
        ) { ref ->
            """{"slot": "${escapeJson(ref.slot)}", "filename": "${escapeJson(ref.filename)}", "relativePath": "media/${escapeJson(ref.filename)}", "caption": "${escapeJson(ref.caption)}", "sourceUrl": "${escapeJson(ref.sourceUrl)}"}"""
        }
    }

    private fun formatSpeciesClassificationJson(species: SpeciesClassification?): String = when (species) {
        null -> "null"
        is SpeciesClassification.Official ->
            """{"tier": "${species.tier.name}", "dex": ${species.dex}, "form": "${escapeJson(species.normalizedForm)}", "canonicalCode": "${escapeJson(species.serialize())}", "displayBadge": "${escapeJson(species.displayBadge())}"}"""
        is SpeciesClassification.Fusion ->
            """{"tier": "${species.tier.name}", "headDex": ${species.headDex}, "bodyDex": ${species.bodyDex}, "canonicalCode": "${escapeJson(species.serialize())}", "displayBadge": "${escapeJson(species.displayBadge())}"}"""
        is SpeciesClassification.UniqueFakemon ->
            """{"tier": "${species.tier.name}", "code": "${escapeJson(species.normalizedCode)}", "canonicalCode": "${escapeJson(species.serialize())}", "displayBadge": "${escapeJson(species.displayBadge())}"}"""
    }

    private fun formatJsonStringArray(values: List<String>): String {
        if (values.isEmpty()) return "[]"
        return values.joinToString(
            prefix = "[",
            postfix = "]",
            separator = ", "
        ) { "\"${escapeJson(it)}\"" }
    }

    private fun escapeJson(value: String): String {
        val sb = StringBuilder(value.length + 16)
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append(String.format("\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }
}
