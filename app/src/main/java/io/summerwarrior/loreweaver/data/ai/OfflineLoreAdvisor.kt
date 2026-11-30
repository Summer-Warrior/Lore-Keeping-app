package io.summerwarrior.loreweaver.data.ai

import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreNode

/**
 * Pure-Kotlin deterministic offline advisor for [OmniAiProvider.OFFLINE] and graceful fallback
 * when cloud or local LLM endpoints are unreachable.
 *
 * Performs genuine local structural analysis (orphan detection, duplicate titles, missing eras,
 * unlinked co-mentions, shared-era clusters) — never returns fake "AI" prose pretending to be
 * a cloud model.
 *
 * Intentionally free of `android.*` and `org.json.*` imports.
 */
data class OfflineGraphDiagnostics(
    val nodeCount: Int,
    val linkCount: Int,
    val orphanNodeTitles: List<String>,
    val duplicateTitles: List<String>,
    val missingEraTitles: List<String>,
    val missingSummaryTitles: List<String>,
    val suggestedLinks: List<OfflineSuggestedLink>,
    val consistencyScore: Int
)

data class OfflineSuggestedLink(
    val sourceTitle: String,
    val targetTitle: String,
    val relationLabel: String,
    val relationType: String,
    val reason: String
)

object OfflineLoreAdvisor {

    const val OFFLINE_MODEL_ID = "offline-deterministic-v1"

    /**
     * Generates a transparent deterministic response for free-form [OmniAiRequest] prompts when
     * offline mode is active or triggered via fallback.
     */
    fun generateDeterministicResponse(
        request: OmniAiRequest,
        fallbackCause: String? = null
    ): String {
        val combined = "${request.systemInstruction}\n${request.userPrompt}"
        val extractedNodeTitles = extractQuotedTitles(combined)
        val lines = request.userPrompt.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val wordCount = request.userPrompt.split(Regex("""\s+""")).count { it.isNotBlank() }

        return buildString {
            appendLine("[Offline Deterministic Mode — $OFFLINE_MODEL_ID]")
            if (!fallbackCause.isNullOrBlank()) {
                appendLine("Fallback trigger: $fallbackCause")
            }
            appendLine()
            appendLine("Prompt Snapshot: $wordCount words across ${lines.size} lines.")
            if (extractedNodeTitles.isNotEmpty()) {
                appendLine("Referenced Lore Entities (${extractedNodeTitles.size}): ${extractedNodeTitles.take(12).joinToString(", ")}")
            }
            appendLine()
            appendLine("Offline Continuity Checklist:")
            appendLine("1. Verify every referenced character, location, and artifact shares a consistent Era Tag.")
            appendLine("2. Confirm all active nodes have at least one outgoing or incoming graph link.")
            appendLine("3. Check any UNIVERSAL_LAW axioms before finalizing timeline causality or magic costs.")
            appendLine("4. Re-connect to Firebase AI, OpenRouter, Direct Gemini, Claude, OpenAI, or a local llama.cpp/Ollama server for generative prose.")
        }.trim()
    }

    /**
     * Runs deterministic structural & continuity diagnostics directly over local [LoreNode] and
     * [LoreLink] lists without any network calls.
     */
    fun analyzeWorldGraph(
        nodes: List<LoreNode>,
        links: List<LoreLink>
    ): OfflineGraphDiagnostics {
        if (nodes.isEmpty()) {
            return OfflineGraphDiagnostics(
                nodeCount = 0,
                linkCount = links.size,
                orphanNodeTitles = emptyList(),
                duplicateTitles = emptyList(),
                missingEraTitles = emptyList(),
                missingSummaryTitles = emptyList(),
                suggestedLinks = emptyList(),
                consistencyScore = 100
            )
        }

        val connectedIds = HashSet<String>(links.size * 2)
        val existingEdgePairs = HashSet<String>(links.size)
        links.forEach { link ->
            connectedIds += link.sourceNodeId
            connectedIds += link.targetNodeId
            existingEdgePairs += "${link.sourceNodeId}->${link.targetNodeId}"
            existingEdgePairs += "${link.targetNodeId}->${link.sourceNodeId}"
        }

        val orphans = nodes.filter { it.id.isNotBlank() && it.id !in connectedIds }
            .map { it.title }
        val duplicates = nodes
            .groupBy { it.title.trim().lowercase() }
            .filter { (key, list) -> key.isNotEmpty() && list.size > 1 }
            .values
            .map { it.first().title }
        val missingEras = nodes.filter { it.eraTag.isBlank() }.map { it.title }
        val missingSummaries = nodes.filter { it.summary.isBlank() }.map { it.title }

        val suggestions = mutableListOf<OfflineSuggestedLink>()
        val seenSuggestionPairs = HashSet<String>()

        // 1. Detect unlinked direct title mentions in summaries or traits
        for (src in nodes) {
            if (suggestions.size >= 8) break
            val haystack = "${src.summary} ${src.traits}"
            if (haystack.isBlank()) continue
            for (dst in nodes) {
                if (suggestions.size >= 8) break
                if (src.id == dst.id || dst.title.trim().length < 3) continue
                val pairKey = "${src.id}->${dst.id}"
                if (pairKey in existingEdgePairs || pairKey in seenSuggestionPairs) continue
                if (haystack.contains(dst.title.trim(), ignoreCase = true)) {
                    seenSuggestionPairs += pairKey
                    suggestions += OfflineSuggestedLink(
                        sourceTitle = src.title,
                        targetTitle = dst.title,
                        relationLabel = "References",
                        relationType = "LORE_BINDING",
                        reason = "\"${src.title}\" explicitly mentions \"${dst.title}\" in its text but has no graph link."
                    )
                }
            }
        }

        // 2. Detect shared Era Tag pairs without links
        if (suggestions.size < 8) {
            val byEra = nodes
                .filter { it.eraTag.isNotBlank() }
                .groupBy { it.eraTag.trim().lowercase() }
            for ((_, eraNodes) in byEra) {
                if (eraNodes.size < 2) continue
                for (i in 0 until eraNodes.lastIndex) {
                    if (suggestions.size >= 8) break
                    val a = eraNodes[i]
                    val b = eraNodes[i + 1]
                    val pairKey = "${a.id}->${b.id}"
                    if (a.id != b.id && pairKey !in existingEdgePairs && pairKey !in seenSuggestionPairs) {
                        seenSuggestionPairs += pairKey
                        suggestions += OfflineSuggestedLink(
                            sourceTitle = a.title,
                            targetTitle = b.title,
                            relationLabel = "Co-occurs in ${a.eraTag.trim()}",
                            relationType = "CAUSAL_TIMELINE",
                            reason = "Both entries share Era Tag \"${a.eraTag.trim()}\" with no direct link."
                        )
                    }
                }
            }
        }

        val penalty = (duplicates.size * 15) +
            (orphans.size * 4).coerceAtMost(24) +
            (missingEras.size * 2).coerceAtMost(12) +
            (missingSummaries.size * 3).coerceAtMost(15)
        val score = (100 - penalty).coerceIn(20, 100)

        return OfflineGraphDiagnostics(
            nodeCount = nodes.size,
            linkCount = links.size,
            orphanNodeTitles = orphans,
            duplicateTitles = duplicates,
            missingEraTitles = missingEras,
            missingSummaryTitles = missingSummaries,
            suggestedLinks = suggestions,
            consistencyScore = score
        )
    }

    private fun extractQuotedTitles(text: String): List<String> {
        val matches = Regex(""""([^"\n]{2,48})"""").findAll(text)
        return matches.map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() && !it.startsWith("http", ignoreCase = true) }
            .distinct()
            .toList()
    }
}
