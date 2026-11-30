package io.summerwarrior.loreweaver.data.ai

import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreNode

/**
 * Pure-Kotlin Low-Token Micro-Prompt Mode optimizer for cost-sensitive APIs (OpenRouter, Claude,
 * OpenAI, Direct Gemini) and small-context local models (llama.cpp / Ollama / LM Studio).
 *
 * Intentionally free of `android.*` and `org.json.*` imports.
 */
data class OptimizedPromptResult(
    val request: OmniAiRequest,
    val originalChars: Int,
    val optimizedChars: Int,
    val estimatedTokensSaved: Int
)

object OmniAiMicroPromptOptimizer {

    private const val MICRO_SYSTEM_MAX_CHARS = 700
    private const val MICRO_USER_MAX_CHARS = 2400
    private const val MICRO_MAX_OUTPUT_TOKENS = 450

    private val MULTI_SPACE_REGEX = Regex("""[ \t]{2,}""")
    private val MULTI_NEWLINE_REGEX = Regex("""\n{3,}""")
    private val DECORATIVE_RULE_REGEX = Regex("""(?m)^\s*[-=*_]{4,}\s*$""")

    /**
     * When [enabled] is `true`, strips decorative separators, collapses excess whitespace, removes
     * filler phrasing, enforces compact input/output budgets, and injects a concise-output
     * directive. When `false`, returns [request] unchanged with zero tokens saved.
     */
    fun optimize(request: OmniAiRequest, enabled: Boolean): OptimizedPromptResult {
        val originalChars = request.systemInstruction.length + request.userPrompt.length
        if (!enabled) {
            return OptimizedPromptResult(
                request = request,
                originalChars = originalChars,
                optimizedChars = originalChars,
                estimatedTokensSaved = 0
            )
        }

        val compactSystem = compressBlock(request.systemInstruction, MICRO_SYSTEM_MAX_CHARS)
            .let { base ->
                val directive = "Respond concisely; omit filler."
                if (base.isBlank()) directive
                else if (base.contains("concisely", ignoreCase = true)) base
                else "$base $directive"
            }

        val compactUser = compressBlock(request.userPrompt, MICRO_USER_MAX_CHARS)
        val optimizedRequest = request.copy(
            systemInstruction = compactSystem,
            userPrompt = compactUser,
            maxOutputTokens = request.maxOutputTokens.coerceAtMost(MICRO_MAX_OUTPUT_TOKENS)
        )

        val optimizedChars = optimizedRequest.systemInstruction.length + optimizedRequest.userPrompt.length
        val savedChars = (originalChars - optimizedChars).coerceAtLeast(0)
        return OptimizedPromptResult(
            request = optimizedRequest,
            originalChars = originalChars,
            optimizedChars = optimizedChars,
            estimatedTokensSaved = savedChars / 4
        )
    }

    /**
     * Ultra-dense world graph serializer for Low-Token Micro-Prompt Mode.
     * Preserves Universal Laws, node titles, categories, eras, traits, and edges in ~60–75% fewer
     * tokens than the full prose graph snapshot.
     */
    fun compactWorldGraphContext(
        worldName: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>
    ): String {
        val nodeById = nodes.associateBy { it.id }
        val sb = StringBuilder()
        sb.append("WORLD:").append(worldName.trim()).append('\n')

        val laws = nodes.filter { it.nodeType.equals("UNIVERSAL_LAW", ignoreCase = true) }
        if (laws.isNotEmpty()) {
            sb.append("LAWS(").append(laws.size).append("):")
            laws.take(12).forEach { law ->
                sb.append('\n')
                    .append("L:").append(law.title.trim())
                if (law.traits.isNotBlank()) {
                    sb.append('|').append(law.traits.trim().take(120))
                } else if (law.summary.isNotBlank()) {
                    sb.append('|').append(law.summary.trim().take(120))
                }
            }
            sb.append('\n')
        }

        val others = nodes.filterNot { it.nodeType.equals("UNIVERSAL_LAW", ignoreCase = true) }
        sb.append("NODES(").append(others.size).append("):")
        others.take(36).forEach { n ->
            sb.append('\n')
                .append('[').append(n.nodeType.take(4)).append(']')
                .append(n.title.trim())
            if (n.eraTag.isNotBlank()) sb.append('|').append(n.eraTag.trim().take(28))
            if (n.traits.isNotBlank()) sb.append('|').append(n.traits.trim().take(90))
            if (n.summary.isNotBlank()) sb.append(':').append(n.summary.trim().replace('\n', ' ').take(100))
        }
        if (others.size > 36) {
            sb.append("\n(+").append(others.size - 36).append(" more)")
        }

        if (links.isNotEmpty()) {
            sb.append("\nLINKS(").append(links.size).append("):")
            links.take(48).forEach { l ->
                val src = nodeById[l.sourceNodeId]?.title?.trim() ?: l.sourceNodeId
                val dst = nodeById[l.targetNodeId]?.title?.trim() ?: l.targetNodeId
                sb.append('\n')
                    .append(src).append("->").append(dst)
                    .append(':').append(l.relationLabel.trim().take(36))
            }
        }
        return sb.toString()
    }

    private fun compressBlock(raw: String, maxChars: Int): String {
        if (raw.isBlank()) return ""
        var text = raw.replace("\r\n", "\n").replace('\r', '\n')
        text = DECORATIVE_RULE_REGEX.replace(text, "")

        val cleanedLines = text.lines()
            .map { line -> MULTI_SPACE_REGEX.replace(line.trim(), " ") }
            .filter { it.isNotEmpty() }

        var joined = cleanedLines.joinToString("\n")
        joined = MULTI_NEWLINE_REGEX.replace(joined, "\n")

        // Trim polite filler phrases that inflate token count without carrying lore semantics
        val fillerPhrases = listOf(
            "Please note that ",
            "Make sure to ",
            "Be sure to ",
            "It is very important that you ",
            "In addition to the above, "
        )
        fillerPhrases.forEach { phrase ->
            joined = joined.replace(phrase, "", ignoreCase = true)
        }

        if (joined.length <= maxChars) return joined.trim()

        // Preserve head (instructions) and tail (latest query/focus) when capping long prompts
        val headBudget = (maxChars * 0.62).toInt()
        val tailBudget = (maxChars - headBudget - 22).coerceAtLeast(120)
        val head = joined.take(headBudget).trimEnd()
        val tail = joined.takeLast(tailBudget).trimStart()
        return "$head\n[...trimmed...]\n$tail"
    }
}
