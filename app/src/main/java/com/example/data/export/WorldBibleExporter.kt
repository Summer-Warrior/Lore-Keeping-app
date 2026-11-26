package com.example.data.export

import com.example.data.model.LinkCategory
import com.example.data.model.LoreLink
import com.example.data.model.LoreNode
import com.example.data.model.NodeCategory

/**
 * Pure-Kotlin exporter that converts LoreWeaver workspace nodes, links, universal laws,
 * and character records into:
 * 1) `world_bible.json` — Read-only JSON bundle for Nexus Master Hub / User Wiki Viewer.
 * 2) `MPV_01_LORE_AND_WIKI.md` — Structured Markdown grouped by category for Gemini Notebook / Google Docs sync.
 */
object WorldBibleExporter {

    const val SCHEMA_VERSION = "1.0.0"
    const val SOURCE_APP = "LoreWeaver"
    const val JSON_FILENAME = "world_bible.json"
    const val MARKDOWN_FILENAME = "MPV_01_LORE_AND_WIKI.md"

    private val URL_REGEX = Regex("""https?://[^\s|"'<>)\]]+""", RegexOption.IGNORE_CASE)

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
     * Generates `world_bible.json` with exact schema fields required by Nexus Master Hub.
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
            val tags = buildNodeTags(node)
            val traits = node.parsedTraitsList
            val externalLinks = extractExternalLinks(node)
            val content = buildNodeContent(node)

            sb.appendLine("    {")
            sb.appendLine("""      "id": "${escapeJson(node.id)}",""")
            sb.appendLine("""      "title": "${escapeJson(node.title.trim())}",""")
            sb.appendLine("""      "category": "${escapeJson(category.name)}",""")
            sb.appendLine("""      "summary": "${escapeJson(node.summary.trim())}",""")
            sb.appendLine("""      "content": "${escapeJson(content)}",""")
            sb.appendLine("""      "tags": ${formatJsonStringArray(tags)},""")
            sb.appendLine("""      "traits": ${formatJsonStringArray(traits)},""")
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

        val traits = node.parsedTraitsList
        if (traits.isNotEmpty()) {
            appendLine("- **Traits:** ${traits.joinToString(", ")}")
        }

        val externalLinks = extractExternalLinks(node)
        if (externalLinks.isNotEmpty()) {
            appendLine("- **External References:** ${externalLinks.joinToString(", ")}")
        }

        if (node.summary.isNotBlank()) {
            appendLine()
            appendLine(node.summary.trim())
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
