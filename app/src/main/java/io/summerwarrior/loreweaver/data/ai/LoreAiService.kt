package io.summerwarrior.loreweaver.data.ai

import android.util.Log
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreNode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Classifies exceptions from Firebase AI Logic / Gemini inference into clear, actionable
 * reasons why the AI failed to review imported link data or lore entries.
 */
fun diagnoseAiReviewFailure(error: Throwable): String {
    val chain = generateSequence(error) { it.cause }.toList()
    val combinedMessages = chain
        .mapNotNull { it.localizedMessage ?: it.message }
        .joinToString(" | ")
    val lower = combinedMessages.lowercase()
    val hasTimeout = chain.any { it is TimeoutCancellationException } ||
        lower.contains("timed out") ||
        lower.contains("timeout")
    if (hasTimeout) {
        return "Gemini AI review timed out after 60 seconds. The webpage extract or lore graph may be too large — try a shorter excerpt or switch to Gemini 3.5 Flash-Lite."
    }
    if (lower.contains("finishreason=safety") ||
        (lower.contains("safety") && lower.contains("block")) ||
        lower.contains("harm_category")
    ) {
        return "Gemini safety filters blocked reviewing the imported link content. Try importing a shorter factual excerpt."
    }
    if (lower.contains("recitation")) {
        return "Gemini stopped generating (RECITATION) because the imported web text closely matched copyrighted source text. Summarize or trim the excerpt before reviewing."
    }
    if (lower.contains("max_tokens")) {
        return "Gemini output was truncated (MAX_TOKENS) before completing the JSON review structure. Retry or shorten the source extract."
    }
    if (chain.any { it is JSONException } ||
        lower.contains("valid json") ||
        lower.contains("unterminated") ||
        lower.contains("end of input")
    ) {
        return "Gemini returned incomplete or malformed JSON while reviewing the imported data. Retry or switch models."
    }
    if (lower.contains("app check") ||
        lower.contains("appcheck") ||
        lower.contains("attestation") ||
        lower.contains("403") ||
        lower.contains("permission_denied") ||
        lower.contains("permission denied") ||
        lower.contains("forbidden")
    ) {
        return "Firebase AI Logic returned HTTP 403 (App Check attestation or API permission denied). Ensure App Check debug token / reCAPTCHA is valid and Firebase AI Logic is enabled for this build."
    }
    if (lower.contains("billing") ||
        lower.contains("blaze") ||
        lower.contains("failed_precondition")
    ) {
        return "The selected model or project requires Firebase Blaze billing/entitlement. Try Gemini 3.8 Flash or Gemini 3.5 Flash-Lite."
    }
    if (lower.contains("429") ||
        lower.contains("resource_exhausted") ||
        lower.contains("quota") ||
        lower.contains("rate limit")
    ) {
        return "Gemini API quota or rate limit exceeded (HTTP 429). Wait briefly or switch to Gemini 3.5 Flash-Lite."
    }
    if (chain.any {
            it is java.net.UnknownHostException ||
                it is java.net.ConnectException ||
                it is javax.net.ssl.SSLException
        } || lower.contains("unable to resolve host") || lower.contains("network")
    ) {
        val root = chain.lastOrNull()?.localizedMessage ?: combinedMessages
        return "Network error while contacting Gemini AI ($root). Check your internet connection and retry."
    }
    val bestMsg = chain.firstNotNullOfOrNull { it.localizedMessage?.takeIf(String::isNotBlank) }
        ?: error.javaClass.simpleName
    return "AI review failed: $bestMsg"
}

data class SuggestedGraphLink(
    val sourceTitle: String,
    val targetTitle: String,
    val relationLabel: String,
    val relationType: String,
    val reason: String
)

data class ConsistencyAuditResult(
    val auditTitle: String,
    val consistencyScore: Int,
    val verdict: String,
    val summaryAnalysis: String,
    val contradictions: List<String>,
    val timelineChecks: List<String>,
    val characterVoiceNotes: List<String>,
    val suggestedLinks: List<SuggestedGraphLink>
)

data class GeneratedLoreNodeDraft(
    val nodeType: String,
    val title: String,
    val subtitle: String,
    val summary: String,
    val eraTag: String,
    val traits: String,
    val status: String,
    val suggestedTargetTitle: String,
    val suggestedRelationLabel: String,
    val suggestedRelationType: String
)

data class LinkDiscoveryResult(
    val analysisSummary: String,
    val detectedEntities: List<String>,
    val suggestedLinks: List<SuggestedGraphLink>
)

data class LoreFactConflict(
    val conflictType: String,
    val conflictingNodeTitle: String,
    val explanation: String,
    val suggestedFix: String
)

data class NodeEntryConsistencyCheckResult(
    val isConsistent: Boolean,
    val consistencyScore: Int,
    val verdict: String,
    val analysisOverview: String,
    val conflicts: List<LoreFactConflict>,
    val recommendedEraTag: String,
    val recommendedTraits: String,
    val recommendedSummary: String
)

data class PostInputNodeHarmonization(
    val existingNodeTitle: String,
    val updatedEraTag: String,
    val updatedTraits: String,
    val updatedSummary: String,
    val harmonizationReason: String
)

data class HarmonizedRealWorldImportResult(
    val sourceTitle: String,
    val sourceUrl: String,
    val sourceProvider: String,
    val rawSourceExtract: String,
    val harmonizedNodeDraft: GeneratedLoreNodeDraft,
    val harmonizationSummary: String,
    val postInputAdjustments: List<String>,
    val existingNodeHarmonizations: List<PostInputNodeHarmonization>,
    val suggestedLinks: List<SuggestedGraphLink>
)

data class UniversalScaleEntry(
    val scaleTier: String,
    val mechanismDescription: String
)

data class UniversalScienceSynthesisResult(
    val lawTitle: String,
    val scientificDomain: String,
    val fundamentalAxiom: String,
    val physicalAndCosmicMechanics: String,
    val scaleHierarchy: List<UniversalScaleEntry>,
    val narrativeConsequences: List<String>,
    val potentialParadoxes: List<String>,
    val nodeDraft: GeneratedLoreNodeDraft,
    val governedNodeLinks: List<SuggestedGraphLink>
)

fun SuggestedGraphLink.stableKey(): String =
    "${sourceTitle.trim().lowercase()}|${targetTitle.trim().lowercase()}|${relationLabel.trim().lowercase()}"

data class ChatConnectionSuggestionResult(
    val reply: String,
    val suggestedLinks: List<SuggestedGraphLink>
)

data class LoreChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val modelUsed: String = "",
    val focusNodeTitle: String? = null,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val suggestedLinks: List<SuggestedGraphLink> = emptyList(),
    val appliedLinkKeys: Set<String> = emptySet()
)

data class VividLoreClusterResult(
    val clusterTheme: String,
    val narrativeOverview: String,
    val expandedNodes: List<GeneratedLoreNodeDraft>,
    val clusterLinks: List<SuggestedGraphLink>
)

enum class BrainstormPromptMode(
    val label: String,
    val directive: String
) {
    MIXED(
        label = "Backstories & Twists",
        directive = "Generate a balanced mix of rich character backstory prompts and surprising canon-grounded plot twists."
    ),
    CHARACTER_BACKSTORY(
        label = "Character Backstories",
        directive = "Focus on deep character origins, formative betrayals, secret lineages, defining wounds, and hidden vows tied to existing workspace nodes."
    ),
    PLOT_TWIST(
        label = "Plot Twists",
        directive = "Focus on shocking yet foreshadowed narrative reversals, secret identities, fractured alliances, and recontextualized historical events."
    ),
    SECRET_MOTIVE(
        label = "Hidden Secrets",
        directive = "Focus on covert agendas, forbidden artifacts, buried histories, and double loyalties linking characters, factions, and locations."
    ),
    CONFLICT_HOOK(
        label = "Conflict Hooks",
        directive = "Focus on escalating dilemmas, ticking-clock crises, and ideological clashes between factions, realms, or universal laws."
    )
}

data class BrainstormPromptIdea(
    val promptType: String,
    val headline: String,
    val writingPrompt: String,
    val narrativePayoff: String,
    val involvedNodeTitles: List<String>,
    val suggestedNodeCategory: String
)

data class BrainstormPromptBundle(
    val modeLabel: String,
    val worldThemeHook: String,
    val ideas: List<BrainstormPromptIdea>
)

class LoreAiService(
    val omniAiHub: OmniAiHub = OmniAiHub()
) {

    init {
        omniAiHub.firebaseStudioExecutor = { modelId, request ->
            try {
                val combined = buildString {
                    if (request.systemInstruction.isNotBlank()) {
                        appendLine(request.systemInstruction.trim())
                        appendLine()
                    }
                    append(request.userPrompt)
                }
                val response = selectStreamModel(modelId).generateContent(combined)
                val text = response.text?.trim().orEmpty()
                if (text.isBlank()) {
                    Result.failure(IllegalStateException("Firebase AI returned an empty response."))
                } else {
                    Result.success(text)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private val allNodeTypes = listOf(
        "CHARACTER",
        "LOCATION",
        "TIMELINE_EVENT",
        "FACTION",
        "ARTIFACT",
        "UNIVERSAL_LAW",
        "SPECIES",
        "CULTURE",
        "MAGIC_SYSTEM",
        "MYTH_RELIGION",
        "ECOSYSTEM",
        "ECONOMY_RESOURCE"
    )

    private val allRelationTypes = listOf(
        "ALLIANCE",
        "CONFLICT",
        "CAUSAL_TIMELINE",
        "GEOGRAPHIC",
        "KINSHIP",
        "LORE_BINDING",
        "COSMIC_LAW",
        "ECOLOGICAL",
        "CULTURAL_TRADITION",
        "ECONOMIC_TRADE",
        "MAGIC_TECH_SOURCE"
    )

    private val auditSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "auditTitle" to Schema.string(description = "Title for this continuity & universal science consistency audit"),
                "consistencyScore" to Schema.integer(description = "Overall world, universal science, and character consistency score from 0 to 100"),
                "verdict" to Schema.string(description = "Short status verdict, e.g., Canon & Science Consistent, Universal Law Violation, Timeline Paradox Detected, or Character Drift Warning"),
                "summaryAnalysis" to Schema.string(description = "Detailed synthesis of how characters, locations, timeline events, and universal scientific laws align"),
                "contradictions" to Schema.array(
                    items = Schema.string(),
                    description = "Detected plot holes, universal science/physics violations, timeline paradoxes, or character trait contradictions"
                ),
                "timelineChecks" to Schema.array(
                    items = Schema.string(),
                    description = "Chronological causality and universal law checks across eras and locations"
                ),
                "characterVoiceNotes" to Schema.array(
                    items = Schema.string(),
                    description = "Observations on character motives, traits, and compliance with universal world laws"
                ),
                "suggestedLinks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "sourceTitle" to Schema.string(description = "Exact title of an existing source node"),
                            "targetTitle" to Schema.string(description = "Exact title of an existing target node"),
                            "relationLabel" to Schema.string(description = "Short relationship edge label"),
                            "relationType" to Schema.enumeration(
                                values = allRelationTypes,
                                description = "Category of the connection"
                            ),
                            "reason" to Schema.string(description = "Why these two nodes should be connected in the lore graph")
                        )
                    ),
                    description = "Recommended new connections between existing nodes"
                )
            )
        )
    }

    private val linkDiscoverySchema by lazy {
        Schema.obj(
            properties = mapOf(
                "analysisSummary" to Schema.string(
                    description = "Concise explanation of how the analyzed text entries, universal laws, and lore nodes interconnect"
                ),
                "detectedEntities" to Schema.array(
                    items = Schema.string(),
                    description = "Names of characters, locations, timeline events, factions, artifacts, or universal scientific laws identified in the text entries"
                ),
                "suggestedLinks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "sourceTitle" to Schema.string(
                                description = "Exact title of the source character, universal law, or world-building entity from the lore graph"
                            ),
                            "targetTitle" to Schema.string(
                                description = "Exact title of the related target character, universal law, or world-building entity from the lore graph"
                            ),
                            "relationLabel" to Schema.string(
                                description = "Concise relationship label (e.g., Governed by law, Secretly bankrolls, Fought at, Forged during)"
                            ),
                            "relationType" to Schema.enumeration(
                                values = allRelationTypes,
                                description = "Relationship classification"
                            ),
                            "reason" to Schema.string(
                                description = "Evidence from the text entries explaining why these two entities should be linked"
                            )
                        )
                    ),
                    description = "Automatically suggested connections between related characters, universal laws, and world-building entities"
                )
            )
        )
    }

    private val nodeExpansionSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "nodeType" to Schema.enumeration(
                    values = allNodeTypes,
                    description = "Type of lore node to create"
                ),
                "title" to Schema.string(description = "Compelling name or title of the node"),
                "subtitle" to Schema.string(description = "Epithet, role, region, era, or scientific domain subtitle"),
                "summary" to Schema.string(description = "Rich lore biography, geography, historical summary, or universal scientific law"),
                "eraTag" to Schema.string(description = "Chronological marker or Universal Constant tag"),
                "traits" to Schema.string(description = "Pipe-separated canon traits, scientific constants, or universal laws for consistency tracking"),
                "status" to Schema.string(description = "Current canon status (e.g., Canon, Active, Universal Axiom)"),
                "suggestedTargetTitle" to Schema.string(description = "Title of an existing node in the graph to link with"),
                "suggestedRelationLabel" to Schema.string(description = "Short edge label describing the connection"),
                "suggestedRelationType" to Schema.enumeration(
                    values = allRelationTypes,
                    description = "Relationship category"
                )
            )
        )
    }

    private val nodeConsistencyCheckSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "isConsistent" to Schema.boolean(
                    description = "True if the candidate node entry has no factual or universal scientific contradictions with existing canon lore"
                ),
                "consistencyScore" to Schema.integer(
                    description = "Consistency score from 0 to 100 comparing the candidate entry against existing lore and universal laws"
                ),
                "verdict" to Schema.string(
                    description = "Short status verdict, e.g., Canon Aligned, Universal Science Violation, Date / Era Mismatch, or Conflicting Character Traits"
                ),
                "analysisOverview" to Schema.string(
                    description = "Concise summary explaining whether the candidate entry aligns or clashes with existing world lore and universal laws"
                ),
                "conflicts" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "conflictType" to Schema.enumeration(
                                values = listOf(
                                    "DATE_ERA_MISMATCH",
                                    "TRAIT_CONTRADICTION",
                                    "GEOGRAPHIC_CONFLICT",
                                    "LORE_PARADOX",
                                    "SCIENTIFIC_LAW_VIOLATION"
                                ),
                                description = "Specific type of factual or universal science contradiction"
                            ),
                            "conflictingNodeTitle" to Schema.string(
                                description = "Title of the existing lore node or universal law that this candidate entry contradicts"
                            ),
                            "explanation" to Schema.string(
                                description = "Specific contradiction (e.g., violating an established universal physics/magic law, date mismatch, or incompatible character trait)"
                            ),
                            "suggestedFix" to Schema.string(
                                description = "Actionable correction to resolve this contradiction"
                            )
                        )
                    ),
                    description = "List of detected factual or universal science contradictions against existing lore"
                ),
                "recommendedEraTag" to Schema.string(
                    description = "Canon-harmonized era/date tag for the candidate node"
                ),
                "recommendedTraits" to Schema.string(
                    description = "Canon-harmonized pipe-separated traits or scientific constants for the candidate node"
                ),
                "recommendedSummary" to Schema.string(
                    description = "Canon-harmonized lore summary resolving any detected contradictions"
                )
            )
        )
    }

    private val realWorldImportSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "nodeType" to Schema.enumeration(
                    values = allNodeTypes,
                    description = "Best matching lore node category for the imported real-world entity or scientific principle"
                ),
                "title" to Schema.string(
                    description = "World-harmonized title or name for the imported entity or scientific law"
                ),
                "subtitle" to Schema.string(
                    description = "Epithet, role, region, scientific domain, or historical classification"
                ),
                "summary" to Schema.string(
                    description = "Lore summary adapting the real-world facts/science and harmonizing them with existing post-input world nodes"
                ),
                "eraTag" to Schema.string(
                    description = "Chronological era tag or Universal Constant tag harmonized with the existing world's calendar/timeline"
                ),
                "traits" to Schema.string(
                    description = "Pipe-separated traits or scientific axioms derived from the real-world facts and harmonized with world rules"
                ),
                "status" to Schema.string(
                    description = "Canon status (e.g., Canon, Imported & Harmonized, Universal Axiom)"
                ),
                "suggestedTargetTitle" to Schema.string(
                    description = "Exact title of an existing input node in the graph to connect with immediately"
                ),
                "suggestedRelationLabel" to Schema.string(
                    description = "Edge label describing how the imported entity connects to that existing input node"
                ),
                "suggestedRelationType" to Schema.enumeration(
                    values = allRelationTypes,
                    description = "Relationship category"
                ),
                "harmonizationSummary" to Schema.string(
                    description = "Explanation of how real-world dates, scientific principles, traits, and facts were adjusted to harmonize with existing post-input nodes"
                ),
                "postInputAdjustments" to Schema.array(
                    items = Schema.string(),
                    description = "Bullet list of specific adjustments made so the imported source does not contradict existing post-input nodes"
                ),
                "existingNodeHarmonizations" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "existingNodeTitle" to Schema.string(
                                description = "Exact title of an existing post-input node whose lore can be harmonized with this import"
                            ),
                            "updatedEraTag" to Schema.string(
                                description = "Harmonized era tag for the existing node"
                            ),
                            "updatedTraits" to Schema.string(
                                description = "Harmonized pipe-separated traits for the existing node"
                            ),
                            "updatedSummary" to Schema.string(
                                description = "Updated summary for the existing node incorporating the newly imported lore without contradiction"
                            ),
                            "harmonizationReason" to Schema.string(
                                description = "Why this existing post-input node was adjusted to harmonize with the imported source"
                            )
                        ),
                        optionalProperties = listOf("updatedEraTag", "updatedTraits", "updatedSummary", "harmonizationReason")
                    ),
                    description = "Recommended harmonizations for existing post-input nodes when importing this source after nodes already exist"
                ),
                "suggestedLinks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "sourceTitle" to Schema.string(description = "Source node title"),
                            "targetTitle" to Schema.string(description = "Target node title"),
                            "relationLabel" to Schema.string(description = "Relationship label"),
                            "relationType" to Schema.enumeration(
                                values = allRelationTypes,
                                description = "Relationship type"
                            ),
                            "reason" to Schema.string(description = "Why these nodes connect")
                        ),
                        optionalProperties = listOf("reason")
                    ),
                    description = "Additional cross-links between the imported entity and existing post-input nodes"
                )
            ),
            optionalProperties = listOf(
                "suggestedTargetTitle",
                "suggestedRelationLabel",
                "suggestedRelationType",
                "postInputAdjustments",
                "existingNodeHarmonizations",
                "suggestedLinks"
            )
        )
    }

    private val universalScienceSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "lawTitle" to Schema.string(
                    description = "Authoritative title of the universal scientific law, cosmic principle, or ontological lore axiom"
                ),
                "scientificDomain" to Schema.string(
                    description = "Domain classification (e.g., Fundamental Physics & Relativity, Cosmology & Astrophysics, Energetics & Hard Magic-Science)"
                ),
                "fundamentalAxiom" to Schema.string(
                    description = "Concise formal axiom, conservation law, or equation statement governing the universe"
                ),
                "physicalAndCosmicMechanics" to Schema.string(
                    description = "Detailed synthesis of how this universal science/lore principle operates across matter, energy, spacetime, and narrative canon"
                ),
                "scaleHierarchy" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "scaleTier" to Schema.string(
                                description = "Scale tier (e.g., Quantum / Micro-Scale, Planetary / Biospheric, Stellar / Galactic, Universal / Dimensional)"
                            ),
                            "mechanismDescription" to Schema.string(
                                description = "How the universal law manifests at this specific scale"
                            )
                        )
                    ),
                    description = "Multi-scale breakdown from quantum/local effects to planetary, stellar, and universal cosmology"
                ),
                "narrativeConsequences" to Schema.array(
                    items = Schema.string(),
                    description = "Concrete world-building consequences for characters, locations, artifacts, travel, and technology/magic"
                ),
                "potentialParadoxes" to Schema.array(
                    items = Schema.string(),
                    description = "Edge cases, thermodynamic costs, or potential paradoxes enforced by this law"
                ),
                "eraTag" to Schema.string(
                    description = "Cosmic epoch or Universal Constant marker (e.g., Universal Constant, Planck Epoch, All Eras)"
                ),
                "traits" to Schema.string(
                    description = "Pipe-separated invariant rules, constants, and limits for automated consistency checking"
                ),
                "suggestedTargetTitle" to Schema.string(
                    description = "Exact title of an existing node in the world graph governed by this law"
                ),
                "suggestedRelationLabel" to Schema.string(
                    description = "Relationship label (e.g., Governs physics of, Constrains chronomancy of)"
                ),
                "governedNodeLinks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "targetTitle" to Schema.string(
                                description = "Exact title of an existing node in the world graph governed or affected by this universal law"
                            ),
                            "relationLabel" to Schema.string(
                                description = "Specific governance label (e.g., Governs orbital tides of, Sets thermodynamic limit on)"
                            ),
                            "reason" to Schema.string(
                                description = "How this universal law directly governs or constrains that node"
                            )
                        )
                    ),
                    description = "Connections from this universal law to existing nodes in the story graph"
                )
            )
        )
    }

    private val vividLoreClusterSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "clusterTheme" to Schema.string(
                    description = "Evocative title for this vivid interconnected world-building cluster"
                ),
                "narrativeOverview" to Schema.string(
                    description = "Cohesive narrative synthesis explaining how sensory atmosphere, ecology, culture, economy, magic/tech, and characters interlock"
                ),
                "expandedNodes" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "nodeType" to Schema.enumeration(
                                values = allNodeTypes,
                                description = "Diverse category spanning CHARACTER, LOCATION, TIMELINE_EVENT, FACTION, ARTIFACT, UNIVERSAL_LAW, SPECIES, CULTURE, MAGIC_SYSTEM, MYTH_RELIGION, ECOSYSTEM, or ECONOMY_RESOURCE"
                            ),
                            "title" to Schema.string(description = "Memorable, concrete title for this lore node"),
                            "subtitle" to Schema.string(description = "Role, ecological niche, epithet, architectural style, or domain"),
                            "summary" to Schema.string(
                                description = "Richly textured 3-5 sentence lore entry packed with sensory details (sight, sound, smell, material texture), customs/mechanics, and narrative tension"
                            ),
                            "eraTag" to Schema.string(description = "Chronological marker or epoch"),
                            "traits" to Schema.string(
                                description = "3-4 pipe-separated specific canon details, taboos, anatomy/physics facts, or secrets"
                            ),
                            "status" to Schema.string(description = "Canon status (e.g., Canon, Active, Contested, Secret)"),
                            "suggestedTargetTitle" to Schema.string(description = "Title of another node in this cluster or existing world to link with"),
                            "suggestedRelationLabel" to Schema.string(description = "Concise edge label describing the relationship"),
                            "suggestedRelationType" to Schema.enumeration(
                                values = allRelationTypes,
                                description = "Semantic link category"
                            )
                        )
                    ),
                    description = "Exactly 5 deeply detailed, vividly distinct lore nodes across varied world-building categories"
                ),
                "clusterLinks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "sourceTitle" to Schema.string(description = "Source node title (from expandedNodes or existing world)"),
                            "targetTitle" to Schema.string(description = "Target node title (from expandedNodes or existing world)"),
                            "relationLabel" to Schema.string(description = "Specific evocative relationship label"),
                            "relationType" to Schema.enumeration(
                                values = allRelationTypes,
                                description = "Semantic category of the link"
                            ),
                            "reason" to Schema.string(description = "Narrative or ecological/economic/cultural explanation for the link")
                        )
                    ),
                    description = "6-8 interlocking edges weaving the new nodes to one another and to any existing nodes"
                )
            )
        )
    }

    private val chatConnectionResponseSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "reply" to Schema.string(
                    description = "Clear, concise, helpful response answering the user's question and explaining any proposed node connections"
                ),
                "suggestedLinks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "sourceTitle" to Schema.string(
                                description = "Exact title of an existing source node from LORE NODES"
                            ),
                            "targetTitle" to Schema.string(
                                description = "Exact title of an existing target node from LORE NODES"
                            ),
                            "relationLabel" to Schema.string(
                                description = "Concise evocative relationship label (e.g., is mentor of, is located in, bound to, mentored, is ancestor of)"
                            ),
                            "relationType" to Schema.enumeration(
                                values = allRelationTypes,
                                description = "Semantic link category"
                            ),
                            "reason" to Schema.string(
                                description = "Why these two nodes should be linked based on the user's prompt and world lore"
                            )
                        )
                    ),
                    description = "0 to 5 concrete connection suggestions between existing lore nodes when relevant to the user's request; empty array if fewer than 2 nodes exist or purely conversational"
                )
            ),
            optionalProperties = listOf("suggestedLinks")
        )
    }

    // Lazy model caches per model name
    private val flashAuditModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = auditSchema
            }
        )
    }

    private val liteAuditModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = auditSchema
            }
        )
    }

    private val argonAuditModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-argon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = auditSchema
            }
        )
    }

    private val flashLinkDiscoveryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = linkDiscoverySchema
            }
        )
    }

    private val liteLinkDiscoveryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = linkDiscoverySchema
            }
        )
    }

    private val argonLinkDiscoveryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-argon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = linkDiscoverySchema
            }
        )
    }

    private val flashNodeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = nodeExpansionSchema
            }
        )
    }

    private val liteNodeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = nodeExpansionSchema
            }
        )
    }

    private val argonNodeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-argon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = nodeExpansionSchema
            }
        )
    }

    private val flashNodeCheckModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = nodeConsistencyCheckSchema
            }
        )
    }

    private val liteNodeCheckModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = nodeConsistencyCheckSchema
            }
        )
    }

    private val argonNodeCheckModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-argon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = nodeConsistencyCheckSchema
            }
        )
    }

    private val flashRealWorldImportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = realWorldImportSchema
            }
        )
    }

    private val liteRealWorldImportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = realWorldImportSchema
            }
        )
    }

    private val argonRealWorldImportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-argon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = realWorldImportSchema
            }
        )
    }

    private val flashUniversalScienceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = universalScienceSchema
            }
        )
    }

    private val liteUniversalScienceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = universalScienceSchema
            }
        )
    }

    private val argonUniversalScienceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-argon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = universalScienceSchema
            }
        )
    }

    private val flashVividClusterModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = vividLoreClusterSchema
            }
        )
    }

    private val liteVividClusterModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = vividLoreClusterSchema
            }
        )
    }

    private val argonVividClusterModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-argon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = vividLoreClusterSchema
            }
        )
    }

    private val flashStreamModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    private val liteStreamModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite")
    }

    private val argonStreamModel by lazy {
        Firebase.ai.generativeModel("gemini-4-argon")
    }

    private val flashChatConnectionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = chatConnectionResponseSchema
            }
        )
    }

    private val liteChatConnectionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = chatConnectionResponseSchema
            }
        )
    }

    private val argonChatConnectionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-argon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = chatConnectionResponseSchema
            }
        )
    }

    private val brainstormPromptSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "worldThemeHook" to Schema.string(
                    description = "A vivid 1-sentence thematic summary tying these brainstormed prompts to the workspace's existing lore graph"
                ),
                "ideas" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "promptType" to Schema.enumeration(
                                values = listOf(
                                    "CHARACTER_BACKSTORY",
                                    "PLOT_TWIST",
                                    "SECRET_MOTIVE",
                                    "CONFLICT_HOOK"
                                ),
                                description = "Category of writing prompt"
                            ),
                            "headline" to Schema.string(
                                description = "Punchy 4 to 9 word title for this backstory or plot twist prompt"
                            ),
                            "writingPrompt" to Schema.string(
                                description = "Actionable 2 to 4 sentence brainstorming prompt weaving specific existing node names, traits, eras, and relationships into a dramatic question or scenario"
                            ),
                            "narrativePayoff" to Schema.string(
                                description = "1 to 2 sentences explaining how this backstory or plot twist raises emotional stakes or deepens narrative consistency"
                            ),
                            "involvedNodeTitles" to Schema.array(
                                items = Schema.string(),
                                description = "Exact titles of existing workspace lore nodes referenced in this prompt"
                            ),
                            "suggestedNodeCategory" to Schema.enumeration(
                                values = allNodeTypes,
                                description = "Best LoreNode category if the writer turns this prompt into a new node"
                            )
                        )
                    ),
                    description = "3 to 4 distinct, creative character backstory and plot twist prompts"
                )
            )
        )
    }

    private val flashBrainstormPromptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = brainstormPromptSchema
                temperature = 0.85f
            }
        )
    }

    private val liteBrainstormPromptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = brainstormPromptSchema
                temperature = 0.85f
            }
        )
    }

    private val argonBrainstormPromptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-argon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = brainstormPromptSchema
                temperature = 0.85f
            }
        )
    }

    private fun selectBrainstormPromptModel(modelId: String): GenerativeModel = when (modelId) {
        "gemini-3.5-flash-lite" -> liteBrainstormPromptModel
        "gemini-4-argon" -> argonBrainstormPromptModel
        else -> flashBrainstormPromptModel
    }

    private fun selectChatConnectionModel(modelId: String): GenerativeModel = when (modelId) {
        "gemini-3.5-flash-lite" -> liteChatConnectionModel
        "gemini-4-argon" -> argonChatConnectionModel
        else -> flashChatConnectionModel
    }

    private fun selectAuditModel(modelId: String): GenerativeModel = when (modelId) {
        "gemini-3.5-flash-lite" -> liteAuditModel
        "gemini-4-argon" -> argonAuditModel
        else -> flashAuditModel
    }

    private fun selectLinkDiscoveryModel(modelId: String): GenerativeModel = when (modelId) {
        "gemini-3.5-flash-lite" -> liteLinkDiscoveryModel
        "gemini-4-argon" -> argonLinkDiscoveryModel
        else -> flashLinkDiscoveryModel
    }

    private fun selectNodeModel(modelId: String): GenerativeModel = when (modelId) {
        "gemini-3.5-flash-lite" -> liteNodeModel
        "gemini-4-argon" -> argonNodeModel
        else -> flashNodeModel
    }

    private fun selectNodeCheckModel(modelId: String): GenerativeModel = when (modelId) {
        "gemini-3.5-flash-lite" -> liteNodeCheckModel
        "gemini-4-argon" -> argonNodeCheckModel
        else -> flashNodeCheckModel
    }

    private fun selectRealWorldImportModel(modelId: String): GenerativeModel = when (modelId) {
        "gemini-3.5-flash-lite" -> liteRealWorldImportModel
        "gemini-4-argon" -> argonRealWorldImportModel
        else -> flashRealWorldImportModel
    }

    private fun selectUniversalScienceModel(modelId: String): GenerativeModel = when (modelId) {
        "gemini-3.5-flash-lite" -> liteUniversalScienceModel
        "gemini-4-argon" -> argonUniversalScienceModel
        else -> flashUniversalScienceModel
    }

    private fun selectVividClusterModel(modelId: String): GenerativeModel = when (modelId) {
        "gemini-3.5-flash-lite" -> liteVividClusterModel
        "gemini-4-argon" -> argonVividClusterModel
        else -> flashVividClusterModel
    }

    private fun selectStreamModel(modelId: String): GenerativeModel = when (modelId) {
        "gemini-3.5-flash-lite" -> liteStreamModel
        "gemini-4-argon" -> argonStreamModel
        else -> flashStreamModel
    }

    fun classifyAiReviewFailureReason(error: Throwable): String = diagnoseAiReviewFailure(error)

    private fun parseResponseJsonOrThrow(
        response: com.google.firebase.ai.type.GenerateContentResponse
    ): JSONObject {
        val finishReason = response.candidates.firstOrNull()?.finishReason?.name ?: "UNKNOWN"
        val raw = response.text?.trim().orEmpty()
        if (raw.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response (finishReason=$finishReason).")
        }
        return try {
            JSONObject(raw)
        } catch (e: JSONException) {
            throw IllegalStateException(
                "Gemini output was not valid JSON (finishReason=$finishReason): ${e.message}",
                e
            )
        }
    }

    private suspend fun executeStructuredJson(
        firebaseModel: GenerativeModel,
        prompt: String,
        expectedJsonShapeHint: String,
        offlineFallbackJson: () -> JSONObject
    ): JSONObject {
        val config = omniAiHub.currentConfig()
        if (config.activeProvider == OmniAiProvider.OFFLINE) {
            return offlineFallbackJson()
        }
        if (config.activeProvider == OmniAiProvider.FIREBASE_STUDIO) {
            return try {
                val response = firebaseModel.generateContent(prompt)
                parseResponseJsonOrThrow(response)
            } catch (e: Exception) {
                if (config.allowOfflineFallbackOnError) {
                    Log.w("LoreAiService", "Firebase AI structured call failed; falling back to offline advisor", e)
                    offlineFallbackJson()
                } else {
                    throw e
                }
            }
        }

        val request = OmniAiRequest(
            systemInstruction = "Return ONLY a valid JSON object matching this exact schema shape with no markdown code fences or commentary: $expectedJsonShapeHint",
            userPrompt = prompt,
            maxOutputTokens = 1600,
            temperature = 0.35
        )
        return when (val result = omniAiHub.generate(request, config)) {
            is OmniAiResult.Success -> {
                if (result.usedOfflineFallback) {
                    offlineFallbackJson()
                } else {
                    val extracted = OmniJsonCodec.extractJsonObjectString(result.text)
                    if (extracted != null) {
                        try {
                            JSONObject(extracted)
                        } catch (e: JSONException) {
                            if (config.allowOfflineFallbackOnError) {
                                Log.w("LoreAiService", "Provider ${result.providerUsed} returned invalid JSON; using offline fallback", e)
                                offlineFallbackJson()
                            } else {
                                throw IllegalStateException(
                                    "${result.providerUsed.displayName} returned malformed JSON: ${e.message}",
                                    e
                                )
                            }
                        }
                    } else if (config.allowOfflineFallbackOnError) {
                        Log.w("LoreAiService", "Provider ${result.providerUsed} did not return a JSON object; using offline fallback")
                        offlineFallbackJson()
                    } else {
                        throw IllegalStateException(
                            "${result.providerUsed.displayName} did not return a valid JSON object."
                        )
                    }
                }
            }
            is OmniAiResult.Failure -> {
                throw IllegalStateException(result.reason)
            }
        }
    }

    private fun buildOfflineSuggestedLinksArray(
        nodes: List<LoreNode>,
        links: List<LoreLink>
    ): JSONArray {
        val diagnostics = OfflineLoreAdvisor.analyzeWorldGraph(nodes, links)
        val arr = JSONArray()
        diagnostics.suggestedLinks.forEach { s ->
            arr.put(
                JSONObject()
                    .put("sourceTitle", s.sourceTitle)
                    .put("targetTitle", s.targetTitle)
                    .put("relationLabel", s.relationLabel)
                    .put("relationType", s.relationType)
                    .put("reason", s.reason)
            )
        }
        return arr
    }

    private fun buildWorldGraphContext(
        worldName: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>
    ): String {
        if (omniAiHub.currentConfig().lowTokenMicroPromptMode) {
            return OmniAiMicroPromptOptimizer.compactWorldGraphContext(worldName, nodes, links)
        }
        val nodeById = nodes.associateBy { it.id }
        val universalLaws = nodes.filter { it.nodeType.equals("UNIVERSAL_LAW", ignoreCase = true) }
        val universalLawsBlock = if (universalLaws.isNotEmpty()) {
            universalLaws.joinToString("\n") { u ->
                val summaryCap = if (universalLaws.size > 10) u.summary.take(240) else u.summary.take(450)
                "- [UNIVERSAL LAW] \"${u.title}\" (${u.subtitle}) | Epoch: ${u.eraTag} | Invariant Axioms: ${u.traits} | Mechanics: $summaryCap"
            }
        } else {
            "(No explicit UNIVERSAL_LAW nodes defined yet)"
        }
        val nonLawNodes = nodes.filterNot { it.nodeType.equals("UNIVERSAL_LAW", ignoreCase = true) }
        val fullDetailNodes = nonLawNodes.take(24)
        val compactNodes = nonLawNodes.drop(24).take(40)
        val nodesBlock = buildString {
            fullDetailNodes.forEach { n ->
                appendLine("- [${n.nodeType}] \"${n.title}\" (${n.subtitle}) | Era: ${n.eraTag} | Status: ${n.status} | Traits: ${n.traits} | Lore: ${n.summary.take(360)}")
            }
            compactNodes.forEach { n ->
                appendLine("- [${n.nodeType}] \"${n.title}\" | Era: ${n.eraTag} | Traits: ${n.traits.take(120)} | Lore: ${n.summary.take(120)}")
            }
            val omitted = nonLawNodes.size - fullDetailNodes.size - compactNodes.size
            if (omitted > 0) {
                appendLine("(... $omitted additional archive nodes omitted for prompt size budget)")
            }
        }.trimEnd().ifBlank { "(No lore nodes yet)" }

        val linksBlock = links.take(80).joinToString("\n") { l ->
            val src = nodeById[l.sourceNodeId]?.title ?: l.sourceNodeId
            val dst = nodeById[l.targetNodeId]?.title ?: l.targetNodeId
            "- \"$src\" --(${l.relationType}: ${l.relationLabel})--> \"$dst\" [Notes: ${l.notes.take(140)}]"
        }.ifBlank { "(No graph connections yet)" }

        return """
            WORLD NAME: $worldName
            UNIVERSAL-LEVEL SCIENCE & COSMIC LORE LAWS (${universalLaws.size}):
            $universalLawsBlock

            LORE NODES (${nodes.size}):
            $nodesBlock

            CONNECTIONS (${links.size}):
            $linksBlock
        """.trimIndent()
    }

    /**
     * Automatically imports real-world historical, mythological, geographic, or scientific source
     * material and harmonizes it with any existing post-input `LoreNode`s and `LoreLink`s in the
     * active world so dates, eras, character traits, and world rules align seamlessly without
     * contradiction.
     */
    suspend fun importAndHarmonizeRealWorldSource(
        modelId: String,
        worldName: String,
        existingNodes: List<LoreNode>,
        existingLinks: List<LoreLink>,
        sourceTitle: String,
        sourceSubtitle: String,
        rawSourceExtract: String,
        sourceUrl: String,
        sourceProvider: String,
        writerAdaptationDirective: String = "",
        preferredCategory: String? = null
    ): HarmonizedRealWorldImportResult = withTimeout(60_000L) {
        val contextText = buildWorldGraphContext(worldName, existingNodes, existingLinks)
        val postInputModeDesc = if (existingNodes.isNotEmpty()) {
            """
            POST-INPUT HARMONIZATION MODE ACTIVE (${existingNodes.size} existing nodes already in "$worldName"):
            1. Translate real-world dates, calendars, and terminology from the imported source into the established era system, factions, and locations of "$worldName".
            2. Ensure the imported node does NOT contradict any existing post-input node's timeline or character traits.
            3. List every specific adaptation in `postInputAdjustments`.
            4. If importing this source after existing nodes were input suggests enriching or adjusting 1–3 existing nodes for mutual continuity, populate `existingNodeHarmonizations` with the exact `existingNodeTitle` and harmonized fields.
            """.trimIndent()
        } else {
            "No existing nodes yet in \"$worldName\" — establish a foundational canon entry from the real-world source."
        }

        val prompt = """
            You are the Real-World Knowledge Importer & Canon Harmonization Engine for the world "$worldName".
            Transform the following real-world / external source material into a rich, canon-harmonized LoreNode entry and weave it into the existing post-input lore graph.
            ${if (!preferredCategory.isNullOrBlank()) "Preferred Node Category: $preferredCategory" else ""}
            ${if (writerAdaptationDirective.isNotBlank()) "Writer's Harmonization Directive: $writerAdaptationDirective" else ""}
            
            REAL-WORLD / EXTERNAL SOURCE MATERIAL:
            - Source Title: "$sourceTitle" ($sourceSubtitle)
            - Provider: $sourceProvider ($sourceUrl)
            - Extracted Facts & Text:
            ${rawSourceExtract.take(4000)}
            
            $postInputModeDesc
            
            EXISTING POST-INPUT WORLD GRAPH:
            $contextText
        """.trimIndent()

        val json = executeStructuredJson(
            firebaseModel = selectRealWorldImportModel(modelId),
            prompt = prompt,
            expectedJsonShapeHint = "{nodeType, title, subtitle, summary, eraTag, traits, status, suggestedTargetTitle, suggestedRelationLabel, suggestedRelationType, harmonizationSummary, postInputAdjustments:[], existingNodeHarmonizations:[{existingNodeTitle,updatedEraTag,updatedTraits,updatedSummary,harmonizationReason}], suggestedLinks:[{sourceTitle,targetTitle,relationLabel,relationType,reason}]}",
            offlineFallbackJson = {
                JSONObject()
                    .put("nodeType", preferredCategory ?: "ARTIFACT")
                    .put("title", sourceTitle)
                    .put("subtitle", sourceSubtitle.ifBlank { "Imported from $sourceProvider" })
                    .put("summary", rawSourceExtract.take(1800))
                    .put("eraTag", "Imported Era")
                    .put("traits", "Source: $sourceProvider | Offline Deterministic Import")
                    .put("status", "Canon (Offline Import)")
                    .put("suggestedTargetTitle", existingNodes.firstOrNull()?.title.orEmpty())
                    .put("suggestedRelationLabel", "Imported reference")
                    .put("suggestedRelationType", "LORE_BINDING")
                    .put("harmonizationSummary", "[Offline Deterministic Mode] Imported \"$sourceTitle\" from $sourceProvider directly without cloud rewriting.")
                    .put("postInputAdjustments", JSONArray().put("Preserved original extract text offline; run AI audit when online for deeper canon harmonization."))
                    .put("existingNodeHarmonizations", JSONArray())
                    .put("suggestedLinks", buildOfflineSuggestedLinksArray(existingNodes, existingLinks))
            }
        )

        val draft = GeneratedLoreNodeDraft(
            nodeType = json.optString("nodeType", preferredCategory ?: "ARTIFACT"),
            title = json.optString("title", sourceTitle).ifBlank { sourceTitle },
            subtitle = json.optString("subtitle", sourceSubtitle).ifBlank { sourceSubtitle },
            summary = json.optString("summary", rawSourceExtract),
            eraTag = json.optString("eraTag", "402 AE"),
            traits = json.optString("traits", "Imported from $sourceProvider"),
            status = json.optString("status", "Canon (Harmonized)"),
            suggestedTargetTitle = json.optString(
                "suggestedTargetTitle",
                existingNodes.firstOrNull()?.title ?: ""
            ),
            suggestedRelationLabel = json.optString("suggestedRelationLabel", "Harmonized with"),
            suggestedRelationType = json.optString("suggestedRelationType", "LORE_BINDING")
        )

        val adjustmentsArr = json.optJSONArray("postInputAdjustments")
        val adjustments = if (adjustmentsArr != null) {
            (0 until adjustmentsArr.length()).map { adjustmentsArr.getString(it) }.filter { it.isNotBlank() }
        } else emptyList()

        val nodeHarmArr = json.optJSONArray("existingNodeHarmonizations")
        val existingHarmonizations = if (nodeHarmArr != null) {
            (0 until nodeHarmArr.length()).mapNotNull { idx ->
                val obj = nodeHarmArr.optJSONObject(idx) ?: return@mapNotNull null
                val targetTitle = obj.optString("existingNodeTitle", "").trim()
                if (targetTitle.isBlank()) return@mapNotNull null
                PostInputNodeHarmonization(
                    existingNodeTitle = targetTitle,
                    updatedEraTag = obj.optString("updatedEraTag", "").trim(),
                    updatedTraits = obj.optString("updatedTraits", "").trim(),
                    updatedSummary = obj.optString("updatedSummary", "").trim(),
                    harmonizationReason = obj.optString("harmonizationReason", "").trim()
                )
            }
        } else emptyList()

        val linksArr = json.optJSONArray("suggestedLinks")
        val suggestedLinks = if (linksArr != null) {
            (0 until linksArr.length()).mapNotNull { idx ->
                val obj = linksArr.optJSONObject(idx) ?: return@mapNotNull null
                val src = obj.optString("sourceTitle", "").trim()
                val dst = obj.optString("targetTitle", "").trim()
                if (src.isBlank() || dst.isBlank() || src.equals(dst, ignoreCase = true)) {
                    return@mapNotNull null
                }
                SuggestedGraphLink(
                    sourceTitle = src,
                    targetTitle = dst,
                    relationLabel = obj.optString("relationLabel", "Connected to").trim(),
                    relationType = obj.optString("relationType", "LORE_BINDING").trim(),
                    reason = obj.optString("reason", "").trim()
                )
            }
        } else emptyList()

        HarmonizedRealWorldImportResult(
            sourceTitle = sourceTitle,
            sourceUrl = sourceUrl,
            sourceProvider = sourceProvider,
            rawSourceExtract = rawSourceExtract,
            harmonizedNodeDraft = draft,
            harmonizationSummary = json.optString(
                "harmonizationSummary",
                "Imported \"$sourceTitle\" from $sourceProvider and harmonized its timeline, terminology, and traits with ${existingNodes.size} existing post-input nodes in $worldName."
            ),
            postInputAdjustments = adjustments,
            existingNodeHarmonizations = existingHarmonizations,
            suggestedLinks = suggestedLinks
        )
    }

    /**
     * AI-driven pre-save & on-demand consistency checker that scans a candidate or newly authored
     * node entry (`nodeType`, `title`, `subtitle`, `eraTag`, `status`, `traits`, `summary`) against
     * all existing `LoreNode`s and `LoreLink`s in the world for potential factual contradictions
     * such as date/era mismatches, conflicting character traits, geographic impossibilities, or
     * lore paradoxes.
     */
    suspend fun checkNewNodeConsistency(
        modelId: String,
        worldName: String,
        existingNodes: List<LoreNode>,
        existingLinks: List<LoreLink>,
        candidateNodeId: String? = null,
        candidateNodeType: String,
        candidateTitle: String,
        candidateSubtitle: String,
        candidateEraTag: String,
        candidateStatus: String,
        candidateTraits: String,
        candidateSummary: String,
        importedSourceUrl: String = "",
        importedSourceExtract: String = ""
    ): NodeEntryConsistencyCheckResult = withTimeout(60_000L) {
        val otherNodes = if (candidateNodeId != null) {
            existingNodes.filter { it.id != candidateNodeId }
        } else {
            existingNodes
        }
        val contextText = buildWorldGraphContext(worldName, otherNodes, existingLinks)
        val importedContextBlock = if (importedSourceUrl.isNotBlank() || importedSourceExtract.isNotBlank()) {
            """
            
            IMPORTED OUTSIDE LINK DATA UNDER REVIEW:
            - Source URL: ${importedSourceUrl.ifBlank { "(Direct excerpt)" }}
            - Extracted Source Text:
            ${importedSourceExtract.take(2600)}
            Verify that the candidate lore node accurately harmonizes real-world concepts/facts from the imported link without contradicting existing canon or universal scientific laws.
            """.trimIndent()
        } else ""

        val baselineInstruction = if (otherNodes.isEmpty()) {
            "This is the foundational entry in \"$worldName\". Review internal narrative logic, historical/scientific accuracy against the imported link (if any), clarity of traits, and universal-science readiness."
        } else {
            """
            Scan the CANDIDATE LORE NODE ENTRY against the existing canon LORE NODES, UNIVERSAL-LEVEL SCIENCE & COSMIC LORE LAWS, and CONNECTIONS for any factual or scientific contradictions:
            - Violations of established UNIVERSAL_LAW nodes (fundamental physics, relativity, thermodynamics, hard magic-science laws, or planetary/cosmic axioms)
            - Date or chronological era mismatches (e.g., an event or character active before/after an established milestone)
            - Conflicting character traits, vows, abilities, or allegiances
            - Geographic or location impossibilities
            - Duplicate or conflicting artifact/faction history
            """.trimIndent()
        }

        val prompt = """
            You are an AI Canon & Universal Science Consistency Verifier for the world "$worldName".
            $baselineInstruction
            
            CANDIDATE LORE NODE ENTRY:
            - Category: $candidateNodeType
            - Title: "$candidateTitle"
            - Subtitle / Role: "$candidateSubtitle"
            - Timeline / Era Tag: "$candidateEraTag"
            - Canon Status: "$candidateStatus"
            - Consistency Traits / Rules: "$candidateTraits"
            - Lore Summary & Backstory: "$candidateSummary"
            $importedContextBlock
            
            EXISTING CANON GRAPH:
            $contextText
            
            Return a structured evaluation. If there are any factual or universal science contradictions, list each conflict with its `conflictType`, `conflictingNodeTitle`, `explanation`, and `suggestedFix`, and provide canon-harmonized `recommendedEraTag`, `recommendedTraits`, and `recommendedSummary`.
        """.trimIndent()

        val json = executeStructuredJson(
            firebaseModel = selectNodeCheckModel(modelId),
            prompt = prompt,
            expectedJsonShapeHint = "{isConsistent, consistencyScore, verdict, analysisOverview, conflicts:[{conflictType,conflictingNodeTitle,explanation,suggestedFix}], recommendedEraTag, recommendedTraits, recommendedSummary}",
            offlineFallbackJson = {
                val duplicate = otherNodes.firstOrNull {
                    it.title.trim().equals(candidateTitle.trim(), ignoreCase = true)
                }
                val conflictsArr = JSONArray()
                if (duplicate != null) {
                    conflictsArr.put(
                        JSONObject()
                            .put("conflictType", "DUPLICATE_OR_CONFLICTING_ENTITY")
                            .put("conflictingNodeTitle", duplicate.title)
                            .put("explanation", "Another node in \"$worldName\" already uses the title \"${duplicate.title}\".")
                            .put("suggestedFix", "Rename this entry or merge its details into the existing \"${duplicate.title}\" node.")
                    )
                }
                val consistent = conflictsArr.length() == 0
                JSONObject()
                    .put("isConsistent", consistent)
                    .put("consistencyScore", if (consistent) 92 else 55)
                    .put("verdict", if (consistent) "Offline Structural Check Passed" else "Duplicate Title Detected")
                    .put("analysisOverview", "[Offline Deterministic Mode] Verified \"$candidateTitle\" against ${otherNodes.size} existing local nodes.")
                    .put("conflicts", conflictsArr)
                    .put("recommendedEraTag", candidateEraTag.ifBlank { "Unspecified Era" })
                    .put("recommendedTraits", candidateTraits)
                    .put("recommendedSummary", candidateSummary)
            }
        )

        val conflictsArr = json.optJSONArray("conflicts")
        val conflicts = if (conflictsArr != null) {
            (0 until conflictsArr.length()).mapNotNull { idx ->
                val obj = conflictsArr.optJSONObject(idx) ?: return@mapNotNull null
                LoreFactConflict(
                    conflictType = obj.optString("conflictType", "LORE_PARADOX"),
                    conflictingNodeTitle = obj.optString("conflictingNodeTitle", "Existing Lore"),
                    explanation = obj.optString("explanation", ""),
                    suggestedFix = obj.optString("suggestedFix", "")
                )
            }
        } else emptyList()

        val isConsistent = json.optBoolean("isConsistent", conflicts.isEmpty())
        val score = json.optInt("consistencyScore", if (isConsistent) 95 else 55).coerceIn(0, 100)

        NodeEntryConsistencyCheckResult(
            isConsistent = isConsistent,
            consistencyScore = score,
            verdict = json.optString(
                "verdict",
                if (isConsistent) "Canon Aligned" else "Contradiction Detected"
            ),
            analysisOverview = json.optString("analysisOverview", ""),
            conflicts = conflicts,
            recommendedEraTag = json.optString("recommendedEraTag", candidateEraTag).ifBlank { candidateEraTag },
            recommendedTraits = json.optString("recommendedTraits", candidateTraits).ifBlank { candidateTraits },
            recommendedSummary = json.optString("recommendedSummary", candidateSummary).ifBlank { candidateSummary }
        )
    }

    /**
     * Uses the Firebase AI SDK (`Firebase.ai`) to analyze lore text entries (both individual node
     * summaries/traits and any custom manuscript text entry) and automatically suggest semantic
     * connections (`SuggestedGraphLink`) between related characters, locations, events, factions,
     * artifacts, and universal scientific laws.
     */
    suspend fun analyzeTextAndSuggestConnections(
        modelId: String,
        worldName: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        textEntryToAnalyze: String = "",
        focusNode: LoreNode? = null
    ): LinkDiscoveryResult = withTimeout(60_000L) {
        val contextText = buildWorldGraphContext(worldName, nodes, links)
        val focusBlock = if (focusNode != null) {
            """
            PRIMARY FOCUS ENTITY TO CONNECT:
            [${focusNode.nodeType}] "${focusNode.title}" (${focusNode.subtitle}, Era: ${focusNode.eraTag})
            Summary: ${focusNode.summary}
            Traits: ${focusNode.traits}
            Prioritize discovering meaningful connections involving "${focusNode.title}" and other entities in the world.
            """.trimIndent()
        } else ""

        val customTextBlock = if (textEntryToAnalyze.isNotBlank()) {
            """
            TEXT ENTRY / MANUSCRIPT PASSAGE TO ANALYZE:
            $textEntryToAnalyze
            """.trimIndent()
        } else {
            "Analyze all node summaries, biographies, era tags, universal laws, and traits across the world graph to uncover unmapped or implicit connections."
        }

        val prompt = """
            You are an expert lore archivist and narrative graph engine for the world "$worldName".
            Analyze the text entries and lore entities below to automatically suggest meaningful connections (links) between related characters, locations, timeline events, factions, artifacts, and universal scientific laws.
            
            Rules:
            1. Use exact node titles from the LORE NODES list for both `sourceTitle` and `targetTitle`.
            2. Prioritize discovering relationships that are implied by the text entries, shared eras, factions, artifacts, species, ecosystems, cultures, magic/tech, economies, universal laws, or character backstories but are NOT yet explicitly listed in CONNECTIONS.
            3. Provide a clear, specific `relationLabel`, an accurate `relationType` (${allRelationTypes.joinToString(", ")}), and a concise `reason` citing the text evidence.
            
            $focusBlock
            
            $customTextBlock
            
            $contextText
        """.trimIndent()

        val json = executeStructuredJson(
            firebaseModel = selectLinkDiscoveryModel(modelId),
            prompt = prompt,
            expectedJsonShapeHint = "{analysisSummary, detectedEntities:[], suggestedLinks:[{sourceTitle,targetTitle,relationLabel,relationType,reason}]}",
            offlineFallbackJson = {
                val diag = OfflineLoreAdvisor.analyzeWorldGraph(nodes, links)
                val entities = JSONArray()
                nodes.take(12).forEach { entities.put(it.title) }
                JSONObject()
                    .put(
                        "analysisSummary",
                        "[Offline Deterministic Mode] Scanned ${diag.nodeCount} nodes and ${diag.linkCount} links locally; found ${diag.suggestedLinks.size} structural link candidates."
                    )
                    .put("detectedEntities", entities)
                    .put("suggestedLinks", buildOfflineSuggestedLinksArray(nodes, links))
            }
        )

        val entitiesArr = json.optJSONArray("detectedEntities")
        val detectedEntities = if (entitiesArr != null) {
            (0 until entitiesArr.length()).map { entitiesArr.getString(it) }.filter { it.isNotBlank() }
        } else emptyList()

        val linksArr = json.optJSONArray("suggestedLinks")
        val suggestedLinks = if (linksArr != null) {
            (0 until linksArr.length()).mapNotNull { idx ->
                val obj = linksArr.optJSONObject(idx) ?: return@mapNotNull null
                val src = obj.optString("sourceTitle", "").trim()
                val dst = obj.optString("targetTitle", "").trim()
                if (src.isBlank() || dst.isBlank() || src.equals(dst, ignoreCase = true)) {
                    return@mapNotNull null
                }
                SuggestedGraphLink(
                    sourceTitle = src,
                    targetTitle = dst,
                    relationLabel = obj.optString("relationLabel", "Connected to").trim(),
                    relationType = obj.optString("relationType", "LORE_BINDING").trim(),
                    reason = obj.optString("reason", "").trim()
                )
            }
        } else emptyList()

        LinkDiscoveryResult(
            analysisSummary = json.optString(
                "analysisSummary",
                "Analyzed ${nodes.size} lore entries in $worldName and identified ${suggestedLinks.size} potential connections."
            ),
            detectedEntities = detectedEntities,
            suggestedLinks = suggestedLinks
        )
    }

    suspend fun runConsistencyAudit(
        modelId: String,
        worldName: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        sceneOrQueryToVerify: String
    ): ConsistencyAuditResult = withTimeout(60_000L) {
        val contextText = buildWorldGraphContext(worldName, nodes, links)
        val prompt = """
            You are a senior continuity editor, theoretical physicist, and world-building architect.
            Analyze the following lore graph for character consistency, timeline causality, geographic coherence, and compliance with universal-level science and cosmic lore laws.
            ${if (sceneOrQueryToVerify.isNotBlank()) "WRITER'S DRAFT SCENE / QUESTION TO VERIFY:\n$sceneOrQueryToVerify\n" else ""}
            
            $contextText
            
            Identify any timeline paradoxes, violations of universal scientific/magic laws, character motive/voice drifts, location mismatches, and suggest meaningful new connections between existing nodes.
        """.trimIndent()

        val json = executeStructuredJson(
            firebaseModel = selectAuditModel(modelId),
            prompt = prompt,
            expectedJsonShapeHint = "{auditTitle, consistencyScore, verdict, summaryAnalysis, contradictions:[], timelineChecks:[], characterVoiceNotes:[], suggestedLinks:[{sourceTitle,targetTitle,relationLabel,relationType,reason}]}",
            offlineFallbackJson = {
                val diag = OfflineLoreAdvisor.analyzeWorldGraph(nodes, links)
                val contradictions = JSONArray().apply {
                    diag.duplicateTitles.forEach { title ->
                        put("Duplicate node title detected: \"$title\".")
                    }
                    diag.orphanNodeTitles.take(6).forEach { title ->
                        put("Orphan node with zero graph links: \"$title\".")
                    }
                }
                val timelineChecks = JSONArray().apply {
                    if (diag.missingEraTitles.isEmpty()) {
                        put("All ${diag.nodeCount} lore entries define an Era Tag.")
                    } else {
                        put("${diag.missingEraTitles.size} entries lack an Era Tag: ${diag.missingEraTitles.take(6).joinToString(", ")}.")
                    }
                }
                val voiceNotes = JSONArray().apply {
                    if (diag.missingSummaryTitles.isEmpty()) {
                        put("Every node includes summary lore text for voice and canon grounding.")
                    } else {
                        put("Add fuller summaries to: ${diag.missingSummaryTitles.take(6).joinToString(", ")}.")
                    }
                }
                JSONObject()
                    .put("auditTitle", "Offline Structural Continuity Audit")
                    .put("consistencyScore", diag.consistencyScore)
                    .put("verdict", if (diag.duplicateTitles.isEmpty()) "Offline Structural Check Complete" else "Structural Attention Needed")
                    .put(
                        "summaryAnalysis",
                        "[Offline Deterministic Mode] Audited ${diag.nodeCount} nodes and ${diag.linkCount} links locally (${diag.orphanNodeTitles.size} orphans, ${diag.duplicateTitles.size} duplicate titles, ${diag.missingEraTitles.size} missing eras)."
                    )
                    .put("contradictions", contradictions)
                    .put("timelineChecks", timelineChecks)
                    .put("characterVoiceNotes", voiceNotes)
                    .put("suggestedLinks", buildOfflineSuggestedLinksArray(nodes, links))
            }
        )

        val contradictionsArr = json.optJSONArray("contradictions")
        val contradictions = if (contradictionsArr != null) {
            (0 until contradictionsArr.length()).map { contradictionsArr.getString(it) }
        } else emptyList()

        val timelineArr = json.optJSONArray("timelineChecks")
        val timelineChecks = if (timelineArr != null) {
            (0 until timelineArr.length()).map { timelineArr.getString(it) }
        } else emptyList()

        val voiceArr = json.optJSONArray("characterVoiceNotes")
        val voiceNotes = if (voiceArr != null) {
            (0 until voiceArr.length()).map { voiceArr.getString(it) }
        } else emptyList()

        val linksArr = json.optJSONArray("suggestedLinks")
        val suggestedLinks = if (linksArr != null) {
            (0 until linksArr.length()).mapNotNull { idx ->
                val obj = linksArr.optJSONObject(idx) ?: return@mapNotNull null
                SuggestedGraphLink(
                    sourceTitle = obj.optString("sourceTitle", ""),
                    targetTitle = obj.optString("targetTitle", ""),
                    relationLabel = obj.optString("relationLabel", "Connected to"),
                    relationType = obj.optString("relationType", "LORE_BINDING"),
                    reason = obj.optString("reason", "")
                )
            }
        } else emptyList()

        ConsistencyAuditResult(
            auditTitle = json.optString("auditTitle", "World Continuity & Science Audit"),
            consistencyScore = json.optInt("consistencyScore", 90).coerceIn(0, 100),
            verdict = json.optString("verdict", "Canon Verified"),
            summaryAnalysis = json.optString("summaryAnalysis", ""),
            contradictions = contradictions,
            timelineChecks = timelineChecks,
            characterVoiceNotes = voiceNotes,
            suggestedLinks = suggestedLinks
        )
    }

    suspend fun generateConnectedLoreNode(
        modelId: String,
        worldName: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        writerPrompt: String,
        preferredCategory: String? = null
    ): GeneratedLoreNodeDraft = withTimeout(60_000L) {
        val contextText = buildWorldGraphContext(worldName, nodes, links)
        val categoryHint = if (!preferredCategory.isNullOrBlank()) {
            "Requested Node Category: $preferredCategory."
        } else {
            "Choose the most fitting Node Category."
        }
        val prompt = """
            You are a master world-building architect for "$worldName". Design a vivid, sensory-rich, canon-consistent lore node and specify which existing node it connects to.
            $categoryHint
            Requirements for vivid detail:
            - Ground the `summary` in concrete sensory textures (lighting, sounds, scents, materials, architectural or anatomical quirks), cultural habits, and active narrative tension or secret.
            - Provide 3-4 specific pipe-separated canon rules, traits, taboos, or costs in `traits`.
            Writer's Directive: ${writerPrompt.ifBlank { "Create a vividly detailed world-building element (character, location, species, culture, magic/tech, myth, biome, economy, or universal law) that deepens existing conflicts." }}
            
            $contextText
        """.trimIndent()

        val json = executeStructuredJson(
            firebaseModel = selectNodeModel(modelId),
            prompt = prompt,
            expectedJsonShapeHint = "{nodeType, title, subtitle, summary, eraTag, traits, status, suggestedTargetTitle, suggestedRelationLabel, suggestedRelationType}",
            offlineFallbackJson = {
                val cleanPrompt = writerPrompt.trim().ifBlank { "New World Element" }
                JSONObject()
                    .put("nodeType", preferredCategory ?: "CHARACTER")
                    .put("title", cleanPrompt.take(48))
                    .put("subtitle", "Offline Draft Entry")
                    .put("summary", "[Offline Deterministic Mode] Draft scaffold created from prompt: $cleanPrompt")
                    .put("eraTag", nodes.firstOrNull()?.eraTag?.ifBlank { "Current Era" } ?: "Current Era")
                    .put("traits", "Offline Draft | Requires Generative Expansion")
                    .put("status", "Draft (Offline)")
                    .put("suggestedTargetTitle", nodes.firstOrNull()?.title.orEmpty())
                    .put("suggestedRelationLabel", "Connected to")
                    .put("suggestedRelationType", "LORE_BINDING")
            }
        )

        GeneratedLoreNodeDraft(
            nodeType = json.optString("nodeType", preferredCategory ?: "CHARACTER"),
            title = json.optString("title", "New Lore Entity"),
            subtitle = json.optString("subtitle", "World Element"),
            summary = json.optString("summary", ""),
            eraTag = json.optString("eraTag", "Current Era"),
            traits = json.optString("traits", ""),
            status = json.optString("status", "Canon"),
            suggestedTargetTitle = json.optString("suggestedTargetTitle", nodes.firstOrNull()?.title ?: ""),
            suggestedRelationLabel = json.optString("suggestedRelationLabel", "Connected to"),
            suggestedRelationType = json.optString("suggestedRelationType", "LORE_BINDING")
        )
    }

    /**
     * Generates a rich, 5-node interconnected world-building cluster spanning diverse vivid
     * categories (Locations, Species, Cultures, Magic/Tech Systems, Myths/Religions, Biomes,
     * Economies, Characters, Artifacts, or Universal Laws) along with semantic graph links.
     */
    suspend fun generateVividLoreCluster(
        modelId: String,
        worldName: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        writerPrompt: String,
        focusNode: LoreNode? = null
    ): VividLoreClusterResult = withTimeout(60_000L) {
        val contextText = buildWorldGraphContext(worldName, nodes, links)
        val focusDirective = if (focusNode != null) {
            """
            EXPAND AROUND EXISTING FOCUS NODE:
            - Title: "${focusNode.title}" [${focusNode.nodeType}] (${focusNode.subtitle}, Era: ${focusNode.eraTag})
            - Lore: ${focusNode.summary}
            - Traits: ${focusNode.traits}
            Build 5 vivid supporting & contrasting nodes that flesh out "${focusNode.title}"'s habitat, local species, cultural rituals, economic lifelines, mythic echoes, technology/magic, or rival figures, and link them directly to "${focusNode.title}" and each other!
            """.trimIndent()
        } else {
            "Build a cohesive 5-node interlocking world-building cluster for \"$worldName\" that either starts a vividly textured region/era or expands existing nodes without contradicting canon."
        }

        val prompt = """
            You are the Master World-Builder & Sensory Lore Weaver for "$worldName".
            Generate EXACTLY 5 deeply vivid, concrete, interconnected lore nodes across VARIED categories (${allNodeTypes.joinToString(", ")}) plus 6-8 semantic `clusterLinks` connecting them to one another and to existing nodes.
            
            STYLE & DETAIL RULES (CRITICAL):
            1. Avoid vague fantasy/sci-fi clichés. Every node's `summary` must weave specific sensory imagery (architecture, weather, flora/fauna, cuisine, sounds, scents, textiles, physical mechanics), cultural consequences, and at least one hidden secret or unresolved conflict.
            2. Every node's `traits` must list 3-4 crisp pipe-separated canon facts, taboos, biological adaptations, economic costs, or physical limits.
            3. Use a rich mix of categories (e.g. ECOSYSTEM + SPECIES + CULTURE + ECONOMY_RESOURCE + MYTH_RELIGION or LOCATION + CHARACTER + MAGIC_SYSTEM + FACTION + ARTIFACT) so the graph becomes alive and multifaceted.
            4. Ensure `clusterLinks` use exact titles from `expandedNodes` or existing `ALL LORE NODES` and valid `relationType` values.
            
            $focusDirective
            
            WRITER'S CREATIVE PROMPT:
            ${writerPrompt.ifBlank { "Weave an unforgettable, multi-sensory regional ecology, culture, creature/species, arcane/tech craft, and mythic tension." }}
            
            EXISTING WORLD GRAPH:
            $contextText
        """.trimIndent()

        val json = executeStructuredJson(
            firebaseModel = selectVividClusterModel(modelId),
            prompt = prompt,
            expectedJsonShapeHint = "{clusterTheme, narrativeOverview, expandedNodes:[{nodeType,title,subtitle,summary,eraTag,traits,status,suggestedTargetTitle,suggestedRelationLabel,suggestedRelationType}], clusterLinks:[{sourceTitle,targetTitle,relationLabel,relationType,reason}]}",
            offlineFallbackJson = {
                val anchor = focusNode?.title ?: worldName
                val seedNode = JSONObject()
                    .put("nodeType", "LOCATION")
                    .put("title", "$anchor — Regional Outpost")
                    .put("subtitle", "Offline Cluster Scaffold")
                    .put("summary", "[Offline Deterministic Mode] Local scaffold generated without cloud LLM access. Prompt: ${writerPrompt.take(240)}")
                    .put("eraTag", focusNode?.eraTag?.ifBlank { "Current Era" } ?: "Current Era")
                    .put("traits", "Offline Scaffold | Ready for Expansion")
                    .put("status", "Draft")
                    .put("suggestedTargetTitle", focusNode?.title.orEmpty())
                    .put("suggestedRelationLabel", "Anchored to")
                    .put("suggestedRelationType", "GEOGRAPHIC")
                JSONObject()
                    .put("clusterTheme", "Offline Structural Scaffold ($anchor)")
                    .put("narrativeOverview", "[Offline Deterministic Mode] Reconnect an online or local LLM provider in OmniAiHub to synthesize full 5-node sensory clusters.")
                    .put("expandedNodes", JSONArray().put(seedNode))
                    .put("clusterLinks", buildOfflineSuggestedLinksArray(nodes, links))
            }
        )

        val nodesArr = json.optJSONArray("expandedNodes")
        val expandedNodes = if (nodesArr != null) {
            (0 until nodesArr.length()).mapNotNull { idx ->
                val obj = nodesArr.optJSONObject(idx) ?: return@mapNotNull null
                val title = obj.optString("title", "").trim()
                if (title.isBlank()) return@mapNotNull null
                GeneratedLoreNodeDraft(
                    nodeType = obj.optString("nodeType", "LOCATION").trim(),
                    title = title,
                    subtitle = obj.optString("subtitle", "World Element").trim(),
                    summary = obj.optString("summary", "").trim(),
                    eraTag = obj.optString("eraTag", focusNode?.eraTag?.ifBlank { "Current Era" } ?: "Current Era").trim(),
                    traits = obj.optString("traits", "").trim(),
                    status = obj.optString("status", "Canon").trim(),
                    suggestedTargetTitle = obj.optString("suggestedTargetTitle", focusNode?.title ?: "").trim(),
                    suggestedRelationLabel = obj.optString("suggestedRelationLabel", "Connected to").trim(),
                    suggestedRelationType = obj.optString("suggestedRelationType", "LORE_BINDING").trim()
                )
            }
        } else emptyList()

        val linksArr = json.optJSONArray("clusterLinks")
        val clusterLinks = if (linksArr != null) {
            (0 until linksArr.length()).mapNotNull { idx ->
                val obj = linksArr.optJSONObject(idx) ?: return@mapNotNull null
                val src = obj.optString("sourceTitle", "").trim()
                val dst = obj.optString("targetTitle", "").trim()
                if (src.isBlank() || dst.isBlank() || src.equals(dst, ignoreCase = true)) {
                    return@mapNotNull null
                }
                SuggestedGraphLink(
                    sourceTitle = src,
                    targetTitle = dst,
                    relationLabel = obj.optString("relationLabel", "Interlocks with").trim(),
                    relationType = obj.optString("relationType", "LORE_BINDING").trim(),
                    reason = obj.optString("reason", "").trim()
                )
            }
        } else emptyList()

        VividLoreClusterResult(
            clusterTheme = json.optString("clusterTheme", "Vivid World-Building Cluster").ifBlank {
                "Vivid World-Building Cluster"
            },
            narrativeOverview = json.optString(
                "narrativeOverview",
                "Synthesized ${expandedNodes.size} interconnected vivid lore nodes for $worldName."
            ),
            expandedNodes = expandedNodes,
            clusterLinks = clusterLinks
        )
    }

    /**
     * Reads an imported Personal Wiki article, Google Doc, or FanFiction.net story excerpt and
     * extracts up to 5 concrete interconnected lore nodes (Characters, Locations, Events, Factions,
     * Artifacts, or Laws) plus relationship links ready to place into the LoreWeaver graph & Wiki.
     */
    suspend fun extractLoreClusterFromExternalSource(
        modelId: String,
        worldName: String,
        existingNodes: List<LoreNode>,
        existingLinks: List<LoreLink>,
        sourceTitle: String,
        sourceUrl: String,
        sourceProvider: String,
        rawSourceText: String
    ): VividLoreClusterResult = withTimeout(60_000L) {
        val contextText = buildWorldGraphContext(worldName, existingNodes, existingLinks)
        val prompt = """
            You are LoreWeaver's Story & Wiki Knowledge Extractor for "$worldName".
            Read the imported external source below (which may be a Personal Wiki article, Google Doc lore sheet, or FanFiction.net story chapter) and extract the most important characters, locations, factions, artifacts, timeline events, or universal laws into 3-5 interconnected `expandedNodes` and `clusterLinks`.

            EXTRACTION RULES:
            1. Stay faithful to the characters, places, events, terminology, and plot details in the source text.
            2. Summarize each extracted entity richly (`summary`) and list key traits/facts (`traits`, pipe-separated).
            3. Include clear `clusterLinks` showing how extracted entities relate to one another (e.g., "is mentor of", "is located in", "rival of", "triggered") and to any existing nodes in "$worldName" if relevant.
            4. Avoid duplicating an entity that already exists verbatim in ALL LORE NODES unless enriching a distinct aspect.

            IMPORTED SOURCE:
            - Title: "$sourceTitle"
            - Provider: $sourceProvider
            - Link: $sourceUrl
            - Content:
            ${rawSourceText.take(5500)}

            EXISTING WORLD GRAPH:
            $contextText
        """.trimIndent()

        val json = executeStructuredJson(
            firebaseModel = selectVividClusterModel(modelId),
            prompt = prompt,
            expectedJsonShapeHint = "{clusterTheme, narrativeOverview, expandedNodes:[{nodeType,title,subtitle,summary,eraTag,traits,status,suggestedTargetTitle,suggestedRelationLabel,suggestedRelationType}], clusterLinks:[{sourceTitle,targetTitle,relationLabel,relationType,reason}]}",
            offlineFallbackJson = {
                val importedNode = JSONObject()
                    .put("nodeType", "CHARACTER")
                    .put("title", sourceTitle.ifBlank { "Imported Lore Entry" })
                    .put("subtitle", "Imported from $sourceProvider")
                    .put("summary", rawSourceText.take(1800))
                    .put("eraTag", "Imported Arc")
                    .put("traits", "Provider: $sourceProvider | Offline Direct Extract")
                    .put("status", "Canon")
                    .put("suggestedTargetTitle", existingNodes.firstOrNull()?.title.orEmpty())
                    .put("suggestedRelationLabel", "Imported alongside")
                    .put("suggestedRelationType", "LORE_BINDING")
                JSONObject()
                    .put("clusterTheme", sourceTitle.ifBlank { "Imported Source" })
                    .put("narrativeOverview", "[Offline Deterministic Mode] Preserved \"$sourceTitle\" directly from $sourceProvider without cloud summarization.")
                    .put("expandedNodes", JSONArray().put(importedNode))
                    .put("clusterLinks", JSONArray())
            }
        )

        val nodesArr = json.optJSONArray("expandedNodes")
        val expandedNodes = if (nodesArr != null) {
            (0 until nodesArr.length()).mapNotNull { idx ->
                val obj = nodesArr.optJSONObject(idx) ?: return@mapNotNull null
                val title = obj.optString("title", "").trim()
                if (title.isBlank()) return@mapNotNull null
                GeneratedLoreNodeDraft(
                    nodeType = obj.optString("nodeType", "CHARACTER").trim(),
                    title = title,
                    subtitle = obj.optString("subtitle", "Imported from $sourceProvider").trim(),
                    summary = obj.optString("summary", "").trim(),
                    eraTag = obj.optString("eraTag", "Imported Arc").trim(),
                    traits = obj.optString("traits", "").trim(),
                    status = obj.optString("status", "Canon").trim(),
                    suggestedTargetTitle = obj.optString("suggestedTargetTitle", "").trim(),
                    suggestedRelationLabel = obj.optString("suggestedRelationLabel", "Connected to").trim(),
                    suggestedRelationType = obj.optString("suggestedRelationType", "LORE_BINDING").trim()
                )
            }
        } else emptyList()

        val linksArr = json.optJSONArray("clusterLinks")
        val clusterLinks = if (linksArr != null) {
            (0 until linksArr.length()).mapNotNull { idx ->
                val obj = linksArr.optJSONObject(idx) ?: return@mapNotNull null
                val src = obj.optString("sourceTitle", "").trim()
                val dst = obj.optString("targetTitle", "").trim()
                if (src.isBlank() || dst.isBlank() || src.equals(dst, ignoreCase = true)) {
                    return@mapNotNull null
                }
                SuggestedGraphLink(
                    sourceTitle = src,
                    targetTitle = dst,
                    relationLabel = obj.optString("relationLabel", "Connected to").trim(),
                    relationType = obj.optString("relationType", "LORE_BINDING").trim(),
                    reason = obj.optString("reason", "").trim()
                )
            }
        } else emptyList()

        VividLoreClusterResult(
            clusterTheme = json.optString("clusterTheme", sourceTitle).ifBlank { sourceTitle },
            narrativeOverview = json.optString(
                "narrativeOverview",
                "Extracted ${expandedNodes.size} entities from $sourceTitle ($sourceProvider)."
            ),
            expandedNodes = expandedNodes,
            clusterLinks = clusterLinks
        )
    }

    /**
     * Synthesizes a universal-level science & lore framework (physics, relativity, cosmology,
     * thermodynamics, hard magic-science, planetary macro-bioscience, or dimensional ontology)
     * tailored to the active world, producing a multi-scale breakdown, invariant axioms, a
     * ready-to-save `UNIVERSAL_LAW` node draft, and `COSMIC_LAW` governance links to existing nodes.
     */
    suspend fun synthesizeUniversalScienceAndLore(
        modelId: String,
        worldName: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        domainTitle: String,
        writerDirective: String,
        customAxiomsOrConstants: String = ""
    ): UniversalScienceSynthesisResult = withTimeout(60_000L) {
        val contextText = buildWorldGraphContext(worldName, nodes, links)
        val prompt = """
            You are the Chief Cosmologist, Theoretical Physicist, and Universal Lore Architect for the universe "$worldName".
            Formulate a comprehensive, internally consistent Universal-Level Science & Lore Law for this universe.
            
            SELECTED SCIENTIFIC / COSMIC DOMAIN: $domainTitle
            WRITER'S HYPOTHESIS / DIRECTIVE: ${writerDirective.ifBlank { "Establish a foundational universal law that governs how physics, energy, cosmology, and lore operate across $worldName." }}
            ${if (customAxiomsOrConstants.isNotBlank()) "USER-SPECIFIED CONSTANTS / INVARIANTS:\n$customAxiomsOrConstants" else ""}
            
            Requirements:
            1. Define a clear `lawTitle`, `scientificDomain`, and a formal `fundamentalAxiom` (equation, conservation principle, or cosmic invariant).
            2. Provide `physicalAndCosmicMechanics` explaining how this law works in harmony with existing nodes in "$worldName".
            3. Populate `scaleHierarchy` across 4 scales (Quantum / Subatomic, Planetary / Biospheric, Stellar / Galactic, Universal / Dimensional).
            4. List concrete `narrativeConsequences` and `potentialParadoxes`.
            5. Populate `governedNodeLinks` with exact titles of existing nodes in "$worldName" that are governed or constrained by this universal law.
            
            EXISTING WORLD GRAPH:
            $contextText
        """.trimIndent()

        val json = executeStructuredJson(
            firebaseModel = selectUniversalScienceModel(modelId),
            prompt = prompt,
            expectedJsonShapeHint = "{lawTitle, scientificDomain, fundamentalAxiom, physicalAndCosmicMechanics, eraTag, traits, suggestedTargetTitle, suggestedRelationLabel, scaleHierarchy:[{scaleTier,mechanismDescription}], narrativeConsequences:[], potentialParadoxes:[], governedNodeLinks:[{targetTitle,relationLabel,reason}]}",
            offlineFallbackJson = {
                JSONObject()
                    .put("lawTitle", "Universal Law of $domainTitle")
                    .put("scientificDomain", domainTitle)
                    .put("fundamentalAxiom", customAxiomsOrConstants.ifBlank { "Conservation of causal energy across $worldName." })
                    .put("physicalAndCosmicMechanics", "[Offline Deterministic Mode] Draft universal law scaffold for $domainTitle. Directive: ${writerDirective.take(300)}")
                    .put("eraTag", "Universal Constant")
                    .put("traits", customAxiomsOrConstants.ifBlank { "$domainTitle | Universal Axiom" })
                    .put("suggestedTargetTitle", nodes.firstOrNull()?.title.orEmpty())
                    .put("suggestedRelationLabel", "Governs universal mechanics of")
                    .put("scaleHierarchy", JSONArray())
                    .put("narrativeConsequences", JSONArray().put("Review and expand this universal axiom once an online or local LLM is active."))
                    .put("potentialParadoxes", JSONArray())
                    .put("governedNodeLinks", JSONArray())
            }
        )

        val lawTitle = json.optString("lawTitle", "Universal Law of $domainTitle").ifBlank {
            "Universal Law of $domainTitle"
        }
        val scientificDomain = json.optString("scientificDomain", domainTitle).ifBlank { domainTitle }
        val fundamentalAxiom = json.optString("fundamentalAxiom", "")
        val mechanics = json.optString("physicalAndCosmicMechanics", "")
        val eraTag = json.optString("eraTag", "Universal Constant").ifBlank { "Universal Constant" }
        val traits = json.optString("traits", fundamentalAxiom).ifBlank { fundamentalAxiom }
        val primaryTarget = json.optString(
            "suggestedTargetTitle",
            nodes.firstOrNull()?.title ?: ""
        )
        val primaryRelLabel = json.optString("suggestedRelationLabel", "Governs universal mechanics of")

        val scaleArr = json.optJSONArray("scaleHierarchy")
        val scaleHierarchy = if (scaleArr != null) {
            (0 until scaleArr.length()).mapNotNull { idx ->
                val obj = scaleArr.optJSONObject(idx) ?: return@mapNotNull null
                val tier = obj.optString("scaleTier", "").trim()
                val desc = obj.optString("mechanismDescription", "").trim()
                if (tier.isBlank() && desc.isBlank()) null
                else UniversalScaleEntry(scaleTier = tier, mechanismDescription = desc)
            }
        } else emptyList()

        val consequencesArr = json.optJSONArray("narrativeConsequences")
        val narrativeConsequences = if (consequencesArr != null) {
            (0 until consequencesArr.length()).map { consequencesArr.getString(it) }.filter { it.isNotBlank() }
        } else emptyList()

        val paradoxesArr = json.optJSONArray("potentialParadoxes")
        val potentialParadoxes = if (paradoxesArr != null) {
            (0 until paradoxesArr.length()).map { paradoxesArr.getString(it) }.filter { it.isNotBlank() }
        } else emptyList()

        val governedArr = json.optJSONArray("governedNodeLinks")
        val governedLinks = if (governedArr != null) {
            (0 until governedArr.length()).mapNotNull { idx ->
                val obj = governedArr.optJSONObject(idx) ?: return@mapNotNull null
                val dst = obj.optString("targetTitle", "").trim()
                if (dst.isBlank()) return@mapNotNull null
                SuggestedGraphLink(
                    sourceTitle = lawTitle,
                    targetTitle = dst,
                    relationLabel = obj.optString("relationLabel", "Governs").trim(),
                    relationType = "COSMIC_LAW",
                    reason = obj.optString("reason", "").trim()
                )
            }
        } else emptyList()

        val combinedSummary = buildString {
            if (fundamentalAxiom.isNotBlank()) {
                append("Axiom: $fundamentalAxiom. ")
            }
            append(mechanics)
            if (scaleHierarchy.isNotEmpty()) {
                append(" Scales: ")
                append(scaleHierarchy.joinToString(" | ") { "${it.scaleTier}: ${it.mechanismDescription}" })
            }
        }.take(2000)

        val draft = GeneratedLoreNodeDraft(
            nodeType = "UNIVERSAL_LAW",
            title = lawTitle,
            subtitle = scientificDomain,
            summary = combinedSummary,
            eraTag = eraTag,
            traits = traits,
            status = "Universal Axiom",
            suggestedTargetTitle = primaryTarget,
            suggestedRelationLabel = primaryRelLabel,
            suggestedRelationType = "COSMIC_LAW"
        )

        UniversalScienceSynthesisResult(
            lawTitle = lawTitle,
            scientificDomain = scientificDomain,
            fundamentalAxiom = fundamentalAxiom,
            physicalAndCosmicMechanics = mechanics,
            scaleHierarchy = scaleHierarchy,
            narrativeConsequences = narrativeConsequences,
            potentialParadoxes = potentialParadoxes,
            nodeDraft = draft,
            governedNodeLinks = governedLinks
        )
    }

    fun streamLoreCoWriter(
        modelId: String,
        worldName: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        writerRequest: String
    ): Flow<String> {
        val contextText = buildWorldGraphContext(worldName, nodes, links)
        val prompt = """
            You are the LoreWeaver Co-Writer, Theoretical Cosmologist, & Character Voice Guardian for the world "$worldName".
            Strictly honor every character's established traits, speech patterns, timeline anchors, location rules, and UNIVERSAL-LEVEL SCIENCE & COSMIC LORE LAWS from the canon graph below.
            
            $contextText
            
            WRITER PROMPT:
            $writerRequest
        """.trimIndent()

        val config = omniAiHub.currentConfig()
        if (config.activeProvider == OmniAiProvider.FIREBASE_STUDIO) {
            return selectStreamModel(modelId)
                .generateContentStream(prompt)
                .map { chunk -> chunk.text.orEmpty() }
        }
        return flow {
            val result = omniAiHub.generate(
                request = OmniAiRequest(
                    systemInstruction = "You are the LoreWeaver Co-Writer & Continuity Guardian for \"$worldName\".",
                    userPrompt = prompt,
                    maxOutputTokens = 1400,
                    temperature = 0.65
                ),
                configOverride = config
            )
            when (result) {
                is OmniAiResult.Success -> emit(result.text)
                is OmniAiResult.Failure -> throw IllegalStateException(result.reason)
            }
        }
    }

    /**
     * Multi-turn Gemini chat grounded on all existing lore nodes, relationships, and universal
     * scientific laws in the active project. Analyzes canon data and streams actionable narrative
     * consistency suggestions using `GenerativeModel.startChat` + `sendMessageStream`.
     */
    fun streamLoreConsistencyChat(
        modelId: String,
        worldName: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        priorMessages: List<LoreChatMessage>,
        userQuestion: String,
        focusNode: LoreNode? = null
    ): Flow<String> {
        val contextText = buildWorldGraphContext(worldName, nodes, links)
        val systemBrief = """
            You are LoreWeaver's Narrative Consistency & Continuity Advisor for the lore project "$worldName".
            Your job is to analyze the writer's EXISTING lore nodes and graph connections below and provide specific, actionable suggestions to improve narrative consistency, timeline causality, character motivation, world-building cohesion, and adherence to universal-level science/lore laws.

            Guidelines for your responses:
            1. Always reference actual node titles, era tags, traits, statuses, and connections from the project context when spotting issues or proposing improvements.
            2. Clearly highlight any potential contradictions (date/era mismatches, conflicting character traits, geographic impossibilities, broken causal links, or violations of UNIVERSAL_LAW axioms).
            3. Offer concrete, creative consistency fixes and new link/node suggestions the writer can apply right away.
            4. If the project currently has few or zero nodes, note that transparently and recommend strong foundational nodes/connections to establish first.
            5. Keep responses well-structured, concise, and easy to scan inside a mobile chat view (short headings or bullet points).

            ACTIVE LORE PROJECT SNAPSHOT:
            $contextText
        """.trimIndent()

        val initialHistory = buildList {
            add(content("user") { text(systemBrief) })
            add(
                content("model") {
                    text(
                        "Understood. I have indexed ${nodes.size} lore nodes and ${links.size} links in \"$worldName\". Ask me anything about narrative consistency, plot holes, character alignment, timelines, or world-building links."
                    )
                }
            )
            // Include recent completed turns so multi-turn follow-ups stay coherent without unbounded token growth
            priorMessages
                .filter { !it.isStreaming && !it.isError && it.text.isNotBlank() }
                .takeLast(12)
                .forEach { msg ->
                    add(
                        content(if (msg.isUser) "user" else "model") {
                            text(msg.text)
                        }
                    )
                }
        }

        val finalPrompt = if (focusNode != null) {
            """
            [FOCUSED ON NODE: "${focusNode.title}" (${focusNode.nodeType}, Era: ${focusNode.eraTag.ifBlank { "Unspecified" }}, Traits: ${focusNode.traits.ifBlank { "None" }})]
            $userQuestion
            """.trimIndent()
        } else {
            userQuestion
        }

        val config = omniAiHub.currentConfig()
        if (config.activeProvider == OmniAiProvider.FIREBASE_STUDIO) {
            val chat = selectStreamModel(modelId).startChat(history = initialHistory)
            return chat.sendMessageStream(finalPrompt)
                .map { chunk -> chunk.text.orEmpty() }
        }

        val historyText = priorMessages
            .filter { !it.isStreaming && !it.isError && it.text.isNotBlank() }
            .takeLast(8)
            .joinToString("\n") { msg ->
                val speaker = if (msg.isUser) "Writer" else "Advisor"
                "$speaker: ${msg.text.take(500)}"
            }
        val combinedPrompt = buildString {
            if (historyText.isNotBlank()) {
                appendLine("RECENT CONVERSATION:")
                appendLine(historyText)
                appendLine()
            }
            appendLine("WRITER QUESTION:")
            append(finalPrompt)
        }
        return flow {
            val result = omniAiHub.generate(
                request = OmniAiRequest(
                    systemInstruction = systemBrief,
                    userPrompt = combinedPrompt,
                    maxOutputTokens = 1200,
                    temperature = 0.45
                ),
                configOverride = config
            )
            when (result) {
                is OmniAiResult.Success -> emit(result.text)
                is OmniAiResult.Failure -> throw IllegalStateException(result.reason)
            }
        }
    }

    /**
     * Multi-turn structured AI chat for the in-workspace bottom sheet panel.
     * Processes user input against existing nodes and links via Firebase AI Logic (`Firebase.ai`)
     * and returns both a conversational reply and actionable [SuggestedGraphLink] proposals.
     */
    suspend fun chatWithConnectionSuggestions(
        modelId: String,
        worldName: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        priorMessages: List<LoreChatMessage>,
        userInput: String,
        focusNode: LoreNode? = null
    ): ChatConnectionSuggestionResult = withTimeout(60_000L) {
        val contextText = buildWorldGraphContext(worldName, nodes, links)
        val conversationDigest = priorMessages
            .filter { !it.isStreaming && !it.isError && it.text.isNotBlank() }
            .takeLast(8)
            .joinToString("\n") { msg ->
                val speaker = if (msg.isUser) "Writer" else "Gemini"
                "$speaker: ${msg.text.take(400)}"
            }

        val focusSection = if (focusNode != null) {
            """
            FOCUSED NODE CONTEXT:
            [${focusNode.nodeType}] "${focusNode.title}" (${focusNode.subtitle}, Era: ${focusNode.eraTag.ifBlank { "Unspecified" }})
            Summary: ${focusNode.summary}
            Traits: ${focusNode.traits}
            Prioritize answering and proposing connections anchored on "${focusNode.title}" when helpful.
            """.trimIndent()
        } else ""

        val prompt = """
            You are LoreWeaver's Interactive Connection Copilot inside the workspace bottom sheet for "$worldName".
            Your role is to process the writer's natural-language input, analyze existing lore nodes and links, and propose concrete, canon-consistent connections between nodes whenever appropriate.

            Strict Rules:
            1. In `reply`, answer the writer thoughtfully, citing real node titles, traits, eras, and Universal Science rules from the graph.
            2. In `suggestedLinks`, propose 1 to 5 high-value connections between EXISTING nodes (if >= 2 nodes exist) that directly address or enrich the writer's prompt, avoiding duplicates of edges already listed in CONNECTIONS.
            3. Every `sourceTitle` and `targetTitle` MUST match an exact existing node title from LORE NODES, and `sourceTitle` must not equal `targetTitle`.
            4. If fewer than 2 nodes exist in "$worldName", explain that clearly in `reply` and return an empty `suggestedLinks` array.

            $focusSection

            RECENT CHAT CONTEXT:
            ${conversationDigest.ifBlank { "(New conversation)" }}

            ACTIVE LORE GRAPH SNAPSHOT:
            $contextText

            WRITER MESSAGE:
            $userInput
        """.trimIndent()

        val json = executeStructuredJson(
            firebaseModel = selectChatConnectionModel(modelId),
            prompt = prompt,
            expectedJsonShapeHint = "{reply, suggestedLinks:[{sourceTitle,targetTitle,relationLabel,relationType,reason}]}",
            offlineFallbackJson = {
                val diag = OfflineLoreAdvisor.analyzeWorldGraph(nodes, links)
                val summary = buildString {
                    append("[Offline Deterministic Mode] Analyzed ${diag.nodeCount} nodes and ${diag.linkCount} links in \"$worldName\" (structural score: ${diag.consistencyScore}/100). ")
                    if (diag.suggestedLinks.isNotEmpty()) {
                        append("Proposed ${diag.suggestedLinks.size} deterministic graph connections based on shared eras and cross-mentions.")
                    } else if (diag.orphanNodeTitles.isNotEmpty()) {
                        append("Consider linking orphan nodes: ${diag.orphanNodeTitles.take(5).joinToString(", ")}.")
                    } else {
                        append("All current nodes are connected; connect an online or local LLM in OmniAiHub for creative brainstorming.")
                    }
                }
                JSONObject()
                    .put("reply", summary)
                    .put("suggestedLinks", buildOfflineSuggestedLinksArray(nodes, links))
            }
        )
        val reply = json.optString("reply", "").trim()
            .ifBlank { "Here are connection ideas grounded in your current lore graph for $worldName." }

        val linksArr = json.optJSONArray("suggestedLinks")
        val suggestedLinks = if (linksArr != null) {
            (0 until linksArr.length()).mapNotNull { idx ->
                val obj = linksArr.optJSONObject(idx) ?: return@mapNotNull null
                val src = obj.optString("sourceTitle", "").trim()
                val dst = obj.optString("targetTitle", "").trim()
                if (src.isBlank() || dst.isBlank() || src.equals(dst, ignoreCase = true)) {
                    return@mapNotNull null
                }
                SuggestedGraphLink(
                    sourceTitle = src,
                    targetTitle = dst,
                    relationLabel = obj.optString("relationLabel", "connected to").ifBlank { "connected to" },
                    relationType = obj.optString("relationType", "LORE_BINDING").ifBlank { "LORE_BINDING" },
                    reason = obj.optString("reason", "")
                )
            }
        } else emptyList()

        ChatConnectionSuggestionResult(
            reply = reply,
            suggestedLinks = suggestedLinks
        )
    }

    /**
     * Generates structured brainstorming prompts for character backstories and plot twists
     * grounded directly in the workspace's existing lore nodes and relationship graph via Firebase AI Logic.
     */
    suspend fun generateBrainstormPrompts(
        modelId: String,
        worldName: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        mode: BrainstormPromptMode = BrainstormPromptMode.MIXED,
        focusNode: LoreNode? = null,
        customAngle: String = ""
    ): BrainstormPromptBundle = withTimeout(60_000L) {
        val contextText = buildWorldGraphContext(worldName, nodes, links)
        val focusSection = if (focusNode != null) {
            """
            PRIMARY FOCUS NODE:
            [${focusNode.nodeType}] "${focusNode.title}" (${focusNode.subtitle}, Era: ${focusNode.eraTag.ifBlank { "Unspecified" }}, Status: ${focusNode.status})
            Traits: ${focusNode.traits.ifBlank { "None" }}
            Summary: ${focusNode.summary}
            Center at least 2 of the generated prompts directly around "${focusNode.title}" while weaving in other workspace nodes.
            """.trimIndent()
        } else {
            "No single focus node selected — draw across the full cast, factions, locations, artifacts, and timeline events in \"$worldName\"."
        }

        val angleSection = if (customAngle.isNotBlank()) {
            "WRITER STEERING ANGLE / TONE: ${customAngle.trim()}"
        } else {
            "WRITER STEERING ANGLE / TONE: Surprise the writer with evocative, high-stakes narrative angles that respect established canon."
        }

        val emptyWorldRule = if (nodes.isEmpty()) {
            "Note: \"$worldName\" currently has no saved lore nodes yet. Craft 4 inspiring foundational character backstory and plot twist prompts to help launch the world, leaving `involvedNodeTitles` empty."
        } else {
            "Ground every prompt specifically in the real node titles, traits, eras, universal laws, and connections from LORE NODES below. Cite exact existing node titles in `involvedNodeTitles`."
        }

        val prompt = """
            You are LoreWeaver's Creative Story Prompt Architect for the world "$worldName".
            Generate 4 vivid, distinct brainstorming writing prompts to spark character backstories and plot twists.

            BRAINSTORMING MODE: ${mode.label}
            MODE DIRECTIVE: ${mode.directive}
            $angleSection

            $focusSection

            REQUIREMENTS:
            1. $emptyWorldRule
            2. Every prompt must feel specific, surprising, and immediately usable — avoid generic cliches.
            3. Make each `writingPrompt` end with a compelling dramatic question or "What if..." hook that gets the writer's imagination moving.
            4. Respect any Universal Laws, timelines, and character traits already established in the graph (subvert expectations through hidden truths rather than careless contradictions).

            WORKSPACE LORE GRAPH:
            $contextText
        """.trimIndent()

        val json = executeStructuredJson(
            firebaseModel = selectBrainstormPromptModel(modelId),
            prompt = prompt,
            expectedJsonShapeHint = "{worldThemeHook, ideas:[{promptType,headline,writingPrompt,narrativePayoff,involvedNodeTitles:[],suggestedNodeCategory}]}",
            offlineFallbackJson = {
                val diag = OfflineLoreAdvisor.analyzeWorldGraph(nodes, links)
                val anchor = focusNode?.title ?: diag.orphanNodeTitles.firstOrNull() ?: nodes.firstOrNull()?.title ?: worldName
                val involved = JSONArray().apply {
                    if (focusNode != null) put(focusNode.title)
                    else nodes.take(2).forEach { put(it.title) }
                }
                val idea1 = JSONObject()
                    .put("promptType", "CHARACTER_BACKSTORY")
                    .put("headline", "Unmapped Past of $anchor")
                    .put("writingPrompt", "What decisive event shaped \"$anchor\" before its earliest recorded Era Tag, and who still remembers the real cost?")
                    .put("narrativePayoff", "Anchors an unlinked or under-documented entry into the main causal timeline.")
                    .put("involvedNodeTitles", involved)
                    .put("suggestedNodeCategory", "TIMELINE_EVENT")
                val idea2 = JSONObject()
                    .put("promptType", "PLOT_TWIST")
                    .put("headline", "Hidden Fracture in $worldName")
                    .put("writingPrompt", "What if two factions or entities currently unconnected in the graph secretly depend on the same Universal Law or scarce resource?")
                    .put("narrativePayoff", "Turns isolated lore entries into an active dramatic conflict.")
                    .put("involvedNodeTitles", involved)
                    .put("suggestedNodeCategory", "FACTION")
                JSONObject()
                    .put("worldThemeHook", "[Offline Deterministic Mode] Structural prompts built from ${diag.nodeCount} local nodes in $worldName.")
                    .put("ideas", JSONArray().put(idea1).put(idea2))
            }
        )
        val worldThemeHook = json.optString("worldThemeHook", "").trim()
            .ifBlank { "Fresh backstory and plot twist prompts woven from $worldName." }

        val ideasArr = json.optJSONArray("ideas")
        val ideas = if (ideasArr != null) {
            (0 until ideasArr.length()).mapNotNull { idx ->
                val obj = ideasArr.optJSONObject(idx) ?: return@mapNotNull null
                val headline = obj.optString("headline", "").trim()
                val writingPrompt = obj.optString("writingPrompt", "").trim()
                if (headline.isBlank() || writingPrompt.isBlank()) return@mapNotNull null

                val involvedArr = obj.optJSONArray("involvedNodeTitles")
                val involvedTitles = if (involvedArr != null) {
                    (0 until involvedArr.length())
                        .mapNotNull { i -> involvedArr.optString(i, "").trim().takeIf(String::isNotBlank) }
                        .distinct()
                } else emptyList()

                BrainstormPromptIdea(
                    promptType = obj.optString("promptType", "PLOT_TWIST").ifBlank { "PLOT_TWIST" },
                    headline = headline,
                    writingPrompt = writingPrompt,
                    narrativePayoff = obj.optString("narrativePayoff", "").trim(),
                    involvedNodeTitles = involvedTitles,
                    suggestedNodeCategory = obj.optString("suggestedNodeCategory", "TIMELINE_EVENT")
                        .ifBlank { "TIMELINE_EVENT" }
                )
            }
        } else emptyList()

        if (ideas.isEmpty()) {
            throw IllegalStateException("Gemini did not return any brainstorming prompts. Please try again.")
        }

        BrainstormPromptBundle(
            modeLabel = mode.label,
            worldThemeHook = worldThemeHook,
            ideas = ideas
        )
    }
}


