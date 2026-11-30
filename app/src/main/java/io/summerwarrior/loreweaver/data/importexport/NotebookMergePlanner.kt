package io.summerwarrior.loreweaver.data.importexport

import io.summerwarrior.loreweaver.data.model.LinkCategory
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreMediaRef
import io.summerwarrior.loreweaver.data.model.LoreMediaRefCodec
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.model.NodeCategory
import io.summerwarrior.loreweaver.data.model.SpeciesClassification
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin batch merge planner for Gemini Canvas & Notebook imports.
 *
 * Computes deterministic case-insensitive upserts (preserving existing non-blank metadata and
 * unioning media plates across batches), non-overlapping normalized canvas positions inside
 * `[0.12f, 0.88f]`, and cross-batch link deduplication.
 *
 * Intentionally free of `android.*` and `org.json.*` imports for Compose Multiplatform
 * portability and plain JUnit execution.
 */
data class PlannedNodeUpdate(
    val existing: LoreNode,
    val merged: LoreNode
)

data class PlannedNodeCreate(
    val imported: ImportedNotebookNode,
    val canvasX: Float,
    val canvasY: Float
)

data class PlannedLinkCreate(
    val sourceTitle: String,
    val targetTitle: String,
    val relationLabel: String,
    val relationType: String,
    val notes: String
)

data class NotebookMergePlan(
    val creates: List<PlannedNodeCreate>,
    val updates: List<PlannedNodeUpdate>,
    val linksToCreate: List<PlannedLinkCreate>,
    val skippedDuplicateLinks: Int
)

object NotebookMergePlanner {

    private const val MIN_COORD = 0.12f
    private const val MAX_COORD = 0.88f
    private const val GOLDEN_ANGLE_RAD = 2.39996322972865332 // pi * (3 - sqrt(5))

    fun planMerge(
        bundle: NotebookImportBundle,
        existingNodes: List<LoreNode>,
        existingLinks: List<LoreLink>
    ): NotebookMergePlan {
        val existingByTitle = LinkedHashMap<String, LoreNode>(existingNodes.size)
        existingNodes.forEach { node ->
            val key = normalizeTitle(node.title)
            if (key.isNotEmpty() && key !in existingByTitle) {
                existingByTitle[key] = node
            }
        }

        val updatesByTitle = LinkedHashMap<String, PlannedNodeUpdate>()
        val pendingCreatesByTitle = LinkedHashMap<String, ImportedNotebookNode>()

        bundle.nodes.forEach { incoming ->
            val key = normalizeTitle(incoming.title)
            if (key.isEmpty()) return@forEach

            val existing = existingByTitle[key]
            if (existing != null) {
                val baseNode = updatesByTitle[key]?.merged ?: existing
                val merged = mergeIntoExisting(baseNode, incoming)
                updatesByTitle[key] = PlannedNodeUpdate(existing = existing, merged = merged)
            } else {
                val priorCreate = pendingCreatesByTitle[key]
                pendingCreatesByTitle[key] = if (priorCreate == null) {
                    incoming
                } else {
                    mergeIncomingDrafts(priorCreate, incoming)
                }
            }
        }

        val usedCoords = mutableListOf<Pair<Float, Float>>()
        val totalBatchCount = (existingNodes.size + pendingCreatesByTitle.size).coerceAtLeast(1)
        val creates = pendingCreatesByTitle.values.mapIndexed { idx, importedNode ->
            val (x, y) = computeNonOverlappingCoord(
                slotIndex = existingNodes.size + idx,
                totalCount = totalBatchCount,
                usedCoords = usedCoords
            )
            usedCoords += x to y
            PlannedNodeCreate(
                imported = importedNode,
                canvasX = x,
                canvasY = y
            )
        }

        val availableTitleKeys = HashSet<String>(existingByTitle.size + pendingCreatesByTitle.size).apply {
            addAll(existingByTitle.keys)
            addAll(pendingCreatesByTitle.keys)
        }

        val nodeTitleById = existingNodes.associate { it.id to normalizeTitle(it.title) }
        val existingLinkSignatures = HashSet<String>(existingLinks.size)
        existingLinks.forEach { link ->
            val srcKey = nodeTitleById[link.sourceNodeId].orEmpty()
            val tgtKey = nodeTitleById[link.targetNodeId].orEmpty()
            if (srcKey.isNotEmpty() && tgtKey.isNotEmpty()) {
                existingLinkSignatures += buildLinkSignature(srcKey, tgtKey, link.relationLabel)
            }
        }

        val plannedLinks = mutableListOf<PlannedLinkCreate>()
        val scheduledLinkSignatures = HashSet<String>()
        var skippedDuplicateLinks = 0

        bundle.links.forEach { link ->
            val srcTitle = link.sourceTitle.trim()
            val tgtTitle = link.targetTitle.trim()
            val srcKey = normalizeTitle(srcTitle)
            val tgtKey = normalizeTitle(tgtTitle)
            if (srcKey.isEmpty() || tgtKey.isEmpty() || srcKey == tgtKey) return@forEach
            if (srcKey !in availableTitleKeys || tgtKey !in availableTitleKeys) return@forEach

            val cleanLabel = link.relationLabel.trim().ifBlank { "Connected to" }.take(80)
            val sig = buildLinkSignature(srcKey, tgtKey, cleanLabel)
            if (sig in existingLinkSignatures || sig in scheduledLinkSignatures) {
                skippedDuplicateLinks++
                return@forEach
            }
            scheduledLinkSignatures += sig
            plannedLinks += PlannedLinkCreate(
                sourceTitle = srcTitle,
                targetTitle = tgtTitle,
                relationLabel = cleanLabel,
                relationType = LinkCategory.fromString(link.relationType).name,
                notes = link.notes.trim().take(600)
            )
        }

        return NotebookMergePlan(
            creates = creates,
            updates = updatesByTitle.values.toList(),
            linksToCreate = plannedLinks,
            skippedDuplicateLinks = skippedDuplicateLinks
        )
    }

    private fun mergeIntoExisting(existing: LoreNode, incoming: ImportedNotebookNode): LoreNode {
        val mergedSubtitle = incoming.subtitle.trim().take(140).ifBlank { existing.subtitle }
        val mergedSummary = incoming.summary.trim().take(NotebookBundleImporter.MAX_SUMMARY_CHARS)
            .ifBlank { existing.summary }
        val mergedEra = incoming.eraTag.trim().take(60).ifBlank { existing.eraTag }
        val mergedTraits = mergeDelimitedSegments(existing.traits, incoming.traits, maxLength = 600)
        val mergedVisualTraits = mergeDelimitedSegments(existing.visualTraits, incoming.visualTraits, maxLength = 600)
        val incomingSpecies = incoming.speciesCode.trim().let { raw ->
            if (raw.isEmpty()) "" else (SpeciesClassification.parse(raw)?.serialize() ?: raw).take(120)
        }
        val mergedSpecies = incomingSpecies.ifBlank { existing.speciesCode }
        val mergedStatus = incoming.status.trim().take(60).ifBlank { existing.status }

        val mergedMediaList = unionMediaRefs(existing.parsedMediaRefs, incoming.media)
        val mergedMediaSerialized = LoreMediaRefCodec.serializeList(mergedMediaList)

        val resolvedNodeType = if (incoming.nodeType.isNotBlank()) {
            NodeCategory.fromString(incoming.nodeType).name
        } else {
            existing.nodeType
        }

        return existing.copy(
            nodeType = resolvedNodeType,
            subtitle = mergedSubtitle,
            summary = mergedSummary,
            eraTag = mergedEra,
            traits = mergedTraits,
            visualTraits = mergedVisualTraits,
            speciesCode = mergedSpecies,
            mediaRefs = mergedMediaSerialized,
            status = mergedStatus
        )
    }

    private fun mergeIncomingDrafts(
        first: ImportedNotebookNode,
        second: ImportedNotebookNode
    ): ImportedNotebookNode {
        return first.copy(
            nodeType = second.nodeType.ifBlank { first.nodeType },
            subtitle = second.subtitle.trim().ifBlank { first.subtitle },
            summary = second.summary.trim().ifBlank { first.summary },
            eraTag = second.eraTag.trim().ifBlank { first.eraTag },
            traits = mergeDelimitedSegments(first.traits, second.traits, maxLength = 600),
            visualTraits = mergeDelimitedSegments(first.visualTraits, second.visualTraits, maxLength = 600),
            speciesCode = second.speciesCode.trim().ifBlank { first.speciesCode },
            status = second.status.trim().ifBlank { first.status },
            media = unionMediaRefs(first.media, second.media)
        )
    }

    internal fun unionMediaRefs(
        existing: List<LoreMediaRef>,
        incoming: List<LoreMediaRef>
    ): List<LoreMediaRef> {
        val orderedByFilename = LinkedHashMap<String, LoreMediaRef>()
        existing.forEach { ref ->
            val safe = LoreMediaRefCodec.sanitizeFilename(ref.filename)
            if (safe.isEmpty()) return@forEach
            val key = safe.lowercase()
            orderedByFilename[key] = ref.copy(
                slot = LoreMediaRefCodec.normalizeSlot(ref.slot, safe),
                filename = safe
            )
        }
        incoming.forEach { ref ->
            val safe = LoreMediaRefCodec.sanitizeFilename(ref.filename)
            if (safe.isEmpty()) return@forEach
            val key = safe.lowercase()
            val cleanSlot = LoreMediaRefCodec.normalizeSlot(ref.slot, safe)
            val prev = orderedByFilename[key]
            if (prev == null) {
                orderedByFilename[key] = ref.copy(slot = cleanSlot, filename = safe)
            } else {
                orderedByFilename[key] = prev.copy(
                    slot = if (cleanSlot != "plate" || prev.slot == "plate") cleanSlot else prev.slot,
                    caption = ref.caption.trim().ifBlank { prev.caption },
                    sourceUrl = ref.sourceUrl.trim().ifBlank { prev.sourceUrl }
                )
            }
        }
        return orderedByFilename.values.toList()
    }

    private fun mergeDelimitedSegments(
        existing: String,
        incoming: String,
        maxLength: Int
    ): String {
        val existingTrim = existing.trim()
        val incomingTrim = incoming.trim()
        if (incomingTrim.isEmpty()) return existingTrim.take(maxLength)
        if (existingTrim.isEmpty()) return incomingTrim.take(maxLength)

        val seen = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        fun collect(raw: String) {
            raw.split('|', ',', ';', '\n').forEach { segment ->
                val clean = segment.trim()
                if (clean.isNotEmpty()) {
                    val key = clean.lowercase()
                    if (seen.add(key)) {
                        result += clean
                    }
                }
            }
        }
        collect(existingTrim)
        collect(incomingTrim)
        return result.joinToString(" | ").take(maxLength)
    }

    private fun computeNonOverlappingCoord(
        slotIndex: Int,
        totalCount: Int,
        usedCoords: List<Pair<Float, Float>>
    ): Pair<Float, Float> {
        val centerX = 0.50f
        val centerY = 0.50f
        val maxRadius = 0.36f // Keeps coordinates cleanly inside [0.14f, 0.86f] ⊂ [0.12f, 0.88f]
        val denom = (totalCount + 1).toDouble()

        var attempt = 0
        while (attempt < 64) {
            val k = slotIndex + attempt
            val normalizedR = sqrt(((k % (totalCount + 12)) + 0.5) / (denom + 12.0))
            val radius = (0.08 + normalizedR * (maxRadius - 0.08)).coerceIn(0.06, maxRadius.toDouble())
            val theta = k * GOLDEN_ANGLE_RAD
            val x = (centerX + radius * cos(theta)).toFloat().coerceIn(MIN_COORD, MAX_COORD)
            val y = (centerY + radius * sin(theta)).toFloat().coerceIn(MIN_COORD, MAX_COORD)

            val collides = usedCoords.any { (ux, uy) ->
                val dx = x - ux
                val dy = y - uy
                (dx * dx + dy * dy) < 0.0025f // minimum 0.05 normalized separation
            }
            if (!collides) {
                return x to y
            }
            attempt++
        }

        // Deterministic grid fallback strictly inside [0.12f, 0.88f]
        val cols = 6
        val col = slotIndex % cols
        val row = (slotIndex / cols) % cols
        val x = (MIN_COORD + (col + 0.5f) * ((MAX_COORD - MIN_COORD) / cols)).coerceIn(MIN_COORD, MAX_COORD)
        val y = (MIN_COORD + (row + 0.5f) * ((MAX_COORD - MIN_COORD) / cols)).coerceIn(MIN_COORD, MAX_COORD)
        return x to y
    }

    private fun normalizeTitle(raw: String): String = raw.trim().lowercase()

    private fun buildLinkSignature(
        normalizedSourceTitle: String,
        normalizedTargetTitle: String,
        relationLabel: String
    ): String = "$normalizedSourceTitle|$normalizedTargetTitle|${relationLabel.trim().lowercase()}"
}
