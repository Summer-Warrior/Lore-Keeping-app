package io.summerwarrior.loreweaver.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.foundation.border
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import io.summerwarrior.loreweaver.ui.viewmodel.DialogRealWorldImportUiState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.filled.Label
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.summerwarrior.loreweaver.data.model.LinkCategory
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.model.NodeCategory
import io.summerwarrior.loreweaver.ui.theme.ArcaneViolet
import io.summerwarrior.loreweaver.ui.theme.AstrolabeGold
import io.summerwarrior.loreweaver.ui.theme.ConcordatEmerald
import io.summerwarrior.loreweaver.ui.theme.CrimsonRift
import io.summerwarrior.loreweaver.ui.theme.DeepTwilightSurface
import io.summerwarrior.loreweaver.ui.theme.ElevatedCodexCard
import io.summerwarrior.loreweaver.ui.theme.GlassBorderSubtle
import io.summerwarrior.loreweaver.ui.theme.JetBrainsMonoFontFamily
import io.summerwarrior.loreweaver.ui.theme.MeridianCyan
import io.summerwarrior.loreweaver.ui.theme.MutedStarlight
import io.summerwarrior.loreweaver.ui.theme.ObsidianNight
import io.summerwarrior.loreweaver.ui.theme.ParchmentWhite
import org.jgrapht.Graph
import org.jgrapht.alg.connectivity.ConnectivityInspector
import org.jgrapht.alg.drawing.CircularLayoutAlgorithm2D
import org.jgrapht.alg.drawing.FRLayoutAlgorithm2D
import org.jgrapht.alg.drawing.model.Box2D
import org.jgrapht.alg.drawing.model.MapLayoutModel2D
import org.jgrapht.alg.scoring.PageRank
import org.jgrapht.alg.shortestpath.BFSShortestPath
import org.jgrapht.graph.AsUndirectedGraph
import org.jgrapht.graph.DefaultDirectedGraph
import java.util.Random
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Custom edge wrapper for JGraphT representing a Firestore [LoreLink] connection.
 */
data class LoreGraphEdge(
    val link: LoreLink
)

/**
 * Layout algorithm presets powered by the JGraphT graph drawing library (`org.jgrapht.alg.drawing`).
 */
enum class GraphLayoutAlgorithm(val label: String) {
    SAVED_CANVAS("Firestore Coordinates"),
    FORCE_DIRECTED_FR("Force-Directed (JGraphT FR)"),
    CIRCULAR_RING("Circular Ring (JGraphT)"),
    ERA_STRATA("Era & Centrality Strata")
}

/**
 * Interactive canvas tool mode for directly spawning Characters, Locations, or connecting nodes.
 */
enum class CanvasInteractionMode(val label: String) {
    MOVE_INSPECT("Move & Inspect"),
    SPAWN_CHARACTER("+ Character"),
    SPAWN_LOCATION("+ Location"),
    SPAWN_UNIVERSAL_LAW("+ Universal Science"),
    SPAWN_VIVID_NODE("+ Vivid Node"),
    CONNECT_NODES("Draw Line")
}

data class QuickRelationshipPreset(
    val label: String,
    val category: LinkCategory
)

val QUICK_RELATIONSHIP_PRESETS: List<QuickRelationshipPreset> = listOf(
    QuickRelationshipPreset("is mentor of", LinkCategory.KINSHIP),
    QuickRelationshipPreset("is located in", LinkCategory.GEOGRAPHIC),
    QuickRelationshipPreset("mentored", LinkCategory.KINSHIP),
    QuickRelationshipPreset("is ancestor of", LinkCategory.KINSHIP),
    QuickRelationshipPreset("is allied with", LinkCategory.ALLIANCE),
    QuickRelationshipPreset("is rival of", LinkCategory.CONFLICT),
    QuickRelationshipPreset("triggered", LinkCategory.CAUSAL_TIMELINE),
    QuickRelationshipPreset("bound to", LinkCategory.LORE_BINDING),
    QuickRelationshipPreset("governed by", LinkCategory.COSMIC_LAW),
    QuickRelationshipPreset("inhabits", LinkCategory.ECOLOGICAL),
    QuickRelationshipPreset("reveres", LinkCategory.CULTURAL_TRADITION),
    QuickRelationshipPreset("powered by", LinkCategory.MAGIC_TECH_SOURCE),
    QuickRelationshipPreset("trades with", LinkCategory.ECONOMIC_TRADE)
)

/**
 * Snapshot of JGraphT graph analysis metrics and 2D vertex positions.
 */
data class JGraphTLoreSnapshot(
    val positions: Map<String, Offset>,
    val pageRankScores: Map<String, Double>,
    val degreeByNode: Map<String, Int>,
    val connectedComponentCount: Int,
    val isolatedNodeCount: Int,
    val topHubNodeTitle: String?
)

/**
 * Builds a JGraphT [DefaultDirectedGraph] from Firestore [LoreNode]s and [LoreLink]s, computes
 * 2D vertex coordinates using JGraphT's [FRLayoutAlgorithm2D] or [CircularLayoutAlgorithm2D],
 * and calculates [PageRank] centrality and [ConnectivityInspector] metrics.
 */
fun computeJGraphTSnapshot(
    nodes: List<LoreNode>,
    links: List<LoreLink>,
    layoutAlgorithm: GraphLayoutAlgorithm
): JGraphTLoreSnapshot {
    val graph: Graph<String, LoreGraphEdge> = DefaultDirectedGraph(LoreGraphEdge::class.java)
    val nodeById = nodes.associateBy { it.id }

    nodes.forEach { node ->
        graph.addVertex(node.id)
    }

    links.forEach { link ->
        if (graph.containsVertex(link.sourceNodeId) &&
            graph.containsVertex(link.targetNodeId) &&
            link.sourceNodeId != link.targetNodeId
        ) {
            // Avoid duplicate edge exception in Simple/DefaultDirectedGraph by adding each LoreGraphEdge instance
            graph.addEdge(link.sourceNodeId, link.targetNodeId, LoreGraphEdge(link))
        }
    }

    // 1. PageRank narrative centrality scores via JGraphT
    val rawPageRank: Map<String, Double> = if (nodes.isNotEmpty()) {
        try {
            val undirected = AsUndirectedGraph(graph)
            PageRank(undirected, 0.85, 100, 1e-4).scores
        } catch (_: Exception) {
            nodes.associate { it.id to (1.0 / nodes.size) }
        }
    } else {
        emptyMap()
    }

    val maxRank = rawPageRank.values.maxOrNull()?.coerceAtLeast(0.0001) ?: 1.0
    val normalizedPageRank = rawPageRank.mapValues { (_, v) -> (v / maxRank).coerceIn(0.15, 1.0) }

    // 2. Degree & Connected Components via JGraphT ConnectivityInspector
    val degreeByNode = nodes.associate { node ->
        node.id to (graph.inDegreeOf(node.id) + graph.outDegreeOf(node.id))
    }

    val connectivity = ConnectivityInspector(graph)
    val connectedSets = connectivity.connectedSets()
    val isolatedCount = degreeByNode.values.count { it == 0 }
    val topHubId = degreeByNode.maxByOrNull { it.value }?.key
    val topHubTitle = topHubId?.let { nodeById[it]?.title }

    // 3. 2D Layout Coordinates via JGraphT Drawing Algorithms
    val positions = mutableMapOf<String, Offset>()
    if (nodes.isNotEmpty()) {
        when (layoutAlgorithm) {
            GraphLayoutAlgorithm.SAVED_CANVAS -> {
                nodes.forEach { n ->
                    positions[n.id] = Offset(n.canvasX.toFloat(), n.canvasY.toFloat())
                }
            }

            GraphLayoutAlgorithm.FORCE_DIRECTED_FR -> {
                val scaleFactor = (1.0 + ((nodes.size - 8).coerceAtLeast(0) * 0.08)).coerceAtMost(2.2)
                val width = 880.0 * scaleFactor
                val height = 580.0 * scaleFactor
                val model = MapLayoutModel2D<String>(Box2D(width, height))
                // Deterministic seed so force-directed layout is stable per graph state
                val frAlgorithm = FRLayoutAlgorithm2D<String, LoreGraphEdge>(
                    140,
                    0.75,
                    Random(42L)
                )
                frAlgorithm.layout(graph, model)
                nodes.forEach { n ->
                    val pt = model.get(n.id)
                    if (pt != null) {
                        positions[n.id] = Offset(
                            x = (pt.x.toFloat() + 60f).coerceIn(40f, width.toFloat() + 240f),
                            y = (pt.y.toFloat() + 60f).coerceIn(40f, height.toFloat() + 240f)
                        )
                    } else {
                        positions[n.id] = Offset(n.canvasX.toFloat(), n.canvasY.toFloat())
                    }
                }
            }

            GraphLayoutAlgorithm.CIRCULAR_RING -> {
                val extraRadius = (nodes.size - 10).coerceAtLeast(0) * 18.0
                val ringRadius = (230.0 + extraRadius).coerceAtMost(540.0)
                val width = 760.0 + extraRadius * 2.0
                val height = 540.0 + extraRadius * 2.0
                val model = MapLayoutModel2D<String>(Box2D(width, height))
                val circularAlgorithm = CircularLayoutAlgorithm2D<String, LoreGraphEdge>(ringRadius)
                circularAlgorithm.layout(graph, model)
                nodes.forEach { n ->
                    val pt = model.get(n.id)
                    if (pt != null) {
                        positions[n.id] = Offset(
                            x = pt.x.toFloat() + 90f,
                            y = pt.y.toFloat() + 60f
                        )
                    } else {
                        positions[n.id] = Offset(n.canvasX.toFloat(), n.canvasY.toFloat())
                    }
                }
            }

            GraphLayoutAlgorithm.ERA_STRATA -> {
                val universalNodes = nodes.filter { it.category == NodeCategory.UNIVERSAL_LAW }
                val regularNodes = nodes.filter { it.category != NodeCategory.UNIVERSAL_LAW }
                universalNodes.forEachIndexed { idx, uNode ->
                    positions[uNode.id] = Offset(
                        x = 120f + idx * 260f,
                        y = 50f
                    )
                }
                val baseOffsetY = if (universalNodes.isNotEmpty()) 230f else 80f
                val groupedByEra = regularNodes.groupBy { it.eraTag.ifBlank { "Timeless Era" } }
                val eras = groupedByEra.keys.sorted()
                eras.forEachIndexed { colIdx, era ->
                    val colNodes = groupedByEra[era].orEmpty()
                        .sortedByDescending { degreeByNode[it.id] ?: 0 }
                    colNodes.forEachIndexed { rowIdx, node ->
                        positions[node.id] = Offset(
                            x = 80f + colIdx * 260f,
                            y = baseOffsetY + rowIdx * 155f
                        )
                    }
                }
            }
        }
    }

    return JGraphTLoreSnapshot(
        positions = positions,
        pageRankScores = normalizedPageRank,
        degreeByNode = degreeByNode,
        connectedComponentCount = connectedSets.size,
        isolatedNodeCount = isolatedCount,
        topHubNodeTitle = topHubTitle
    )
}

/**
 * Uses JGraphT's [BFSShortestPath] on the undirected projection of the lore graph to find the
 * shortest chain of connections between [startNodeId] and [endNodeId].
 */
fun findShortestLorePath(
    nodes: List<LoreNode>,
    links: List<LoreLink>,
    startNodeId: String,
    endNodeId: String
): Pair<List<String>, Set<String>> {
    if (startNodeId == endNodeId) return emptyList<String>() to emptySet()
    val directedGraph = DefaultDirectedGraph<String, LoreGraphEdge>(LoreGraphEdge::class.java)
    nodes.forEach { directedGraph.addVertex(it.id) }
    links.forEach { link ->
        if (directedGraph.containsVertex(link.sourceNodeId) &&
            directedGraph.containsVertex(link.targetNodeId) &&
            link.sourceNodeId != link.targetNodeId
        ) {
            directedGraph.addEdge(link.sourceNodeId, link.targetNodeId, LoreGraphEdge(link))
        }
    }

    return try {
        val undirected = AsUndirectedGraph(directedGraph)
        val bfs = BFSShortestPath(undirected)
        val path = bfs.getPath(startNodeId, endNodeId)
        if (path != null) {
            val vertexIds = path.vertexList
            val linkIds = path.edgeList.map { it.link.id }.toSet()
            vertexIds to linkIds
        } else {
            emptyList<String>() to emptySet()
        }
    } catch (_: Exception) {
        emptyList<String>() to emptySet()
    }
}

/**
 * Interactive Jetpack Compose Graph Visualizer powered by the **JGraphT (`org.jgrapht`)** graph
 * library. Visualizes `LoreNode` entities and `LoreLink` connections stored in Firestore with:
 * - JGraphT 2D Layout Engine (`FRLayoutAlgorithm2D` force-directed, `CircularLayoutAlgorithm2D`,
 *   Era Strata, and Firestore saved coordinates)
 * - JGraphT `PageRank` centrality badges & `ConnectivityInspector` subgraph telemetry
 * - JGraphT `BFSShortestPath` interactive lore pathfinder between any two entities
 * - Full pan/zoom/drag, 1-tap Firestore layout persistence, and selected node inspector dock.
 */
@Composable
fun LoreNetworkGraphVisualizer(
    nodes: List<LoreNode>,
    links: List<LoreLink>,
    selectedNodeId: String?,
    linkingSourceNodeId: String?,
    categoryColorOverrides: Map<NodeCategory, String> = emptyMap(),
    onSelectNode: (String?) -> Unit,
    onNodeDragged: (String, Long, Long) -> Unit,
    onCommitBatchLayout: (Map<String, Offset>) -> Unit = {},
    onStartLinkFromNode: (String?) -> Unit,
    onCompleteLinkToNode: (String, String) -> Unit,
    onEditNode: (LoreNode) -> Unit,
    onDeleteNode: (LoreNode) -> Unit,
    onEditLink: (LoreLink) -> Unit = {},
    onDeleteLink: (String) -> Unit,
    onOpenWikiArticle: (LoreNode) -> Unit = {},
    onAiSuggestLinksForNode: (LoreNode) -> Unit = {},
    onChatConsistencyForNode: (LoreNode) -> Unit = {},
    onExpandVividClusterForNode: (LoreNode) -> Unit = {},
    onAssignCategoryColor: (NodeCategory, String) -> Unit = { _, _ -> },
    onResetCategoryColors: () -> Unit = {},
    onUpdateNodeColor: (LoreNode, String) -> Unit = { _, _ -> },
    onCreateNewStory: () -> Unit = {},
    onCreateFirstNode: () -> Unit = {},
    onQuickCreateNodeOnCanvas: (
        nodeType: String,
        title: String,
        subtitle: String,
        summary: String,
        traits: String,
        canvasX: Long,
        canvasY: Long,
        connectToNodeId: String?,
        relationLabel: String,
        relationType: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onQuickConnectNodes: (
        sourceNodeId: String,
        targetNodeId: String,
        relationLabel: String,
        relationType: String
    ) -> Unit = { _, _, _, _ -> },
    dialogRealWorldImportState: DialogRealWorldImportUiState = DialogRealWorldImportUiState.Idle,
    onImportRealWorldSource: (
        queryOrUrl: String,
        supplementaryExcerpt: String,
        preferredCategory: String
    ) -> Unit = { _, _, _ -> },
    onClearImportState: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val textMeasurer: TextMeasurer = rememberTextMeasurer()

    var activeAlgorithm by remember { mutableStateOf(GraphLayoutAlgorithm.FORCE_DIRECTED_FR) }
    var interactionMode by remember { mutableStateOf(CanvasInteractionMode.MOVE_INSPECT) }
    var panX by remember { mutableFloatStateOf(20f) }
    var panY by remember { mutableFloatStateOf(36f) }
    var zoom by remember { mutableFloatStateOf(0.84f) }
    var showEdgeLabels by remember { mutableStateOf(true) }

    // On-Canvas Quick Node Spawner state
    var pendingSpawnLogicalOffset by remember { mutableStateOf<Offset?>(null) }
    var quickSpawnCategory by remember { mutableStateOf(NodeCategory.CHARACTER) }
    var quickSpawnTitle by remember { mutableStateOf("") }
    var quickSpawnSubtitle by remember { mutableStateOf("") }
    var quickSpawnSummary by remember { mutableStateOf("") }
    var quickSpawnTraits by remember { mutableStateOf("") }
    var quickSpawnConnectTargetId by remember { mutableStateOf<String?>(null) }
    var quickSpawnRelationPreset by remember { mutableStateOf(QUICK_RELATIONSHIP_PRESETS.first()) }
    var showQuickLinkImporter by remember { mutableStateOf(false) }
    var quickImportQueryOrUrl by remember { mutableStateOf("") }
    var quickImportExcerpt by remember { mutableStateOf("") }

    LaunchedEffect(dialogRealWorldImportState, pendingSpawnLogicalOffset) {
        if (pendingSpawnLogicalOffset == null) return@LaunchedEffect
        when (dialogRealWorldImportState) {
            is DialogRealWorldImportUiState.Imported -> {
                val draft = dialogRealWorldImportState.result.harmonizedNodeDraft
                quickSpawnCategory = NodeCategory.fromString(draft.nodeType)
                quickSpawnTitle = draft.title
                quickSpawnSubtitle = draft.subtitle
                quickSpawnSummary = draft.summary
                quickSpawnTraits = draft.traits
                val matched = nodes.firstOrNull {
                    it.title.equals(draft.suggestedTargetTitle, ignoreCase = true) ||
                        it.title.contains(draft.suggestedTargetTitle, ignoreCase = true)
                }
                if (matched != null) {
                    quickSpawnConnectTargetId = matched.id
                }
            }

            is DialogRealWorldImportUiState.FetchedWithAiFailure -> {
                val ext = dialogRealWorldImportState.extract
                if (quickSpawnTitle.isBlank()) quickSpawnTitle = ext.sourceTitle
                if (quickSpawnSubtitle.isBlank()) quickSpawnSubtitle = ext.sourceSubtitle
                if (quickSpawnSummary.isBlank() && ext.rawExtract.isNotBlank()) {
                    quickSpawnSummary = ext.rawExtract.take(1400)
                }
                if (quickSpawnTraits.isBlank()) {
                    quickSpawnTraits = "Imported from ${ext.sourceProvider}"
                }
            }

            else -> Unit
        }
    }

    // Interactive Quick Link preset state when connecting nodes on canvas (null = ask label via dialog on drop)
    var activeQuickLinkPreset by remember { mutableStateOf<QuickRelationshipPreset?>(null) }

    // Live Drag-to-Draw Connecting Line State
    var canvasLayoutCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var drawLineSourceNodeId by remember { mutableStateOf<String?>(null) }
    var drawLineStartScreenOffset by remember { mutableStateOf(Offset.Zero) }
    var drawLineCurrentScreenOffset by remember { mutableStateOf(Offset.Zero) }
    var hoveredTargetNodeId by remember { mutableStateOf<String?>(null) }

    // Visual Node Color System state: Category Highlight Filter & Color Assignment Customizer
    var highlightedCategory by remember { mutableStateOf<NodeCategory?>(null) }
    var showColorCustomizer by remember { mutableStateOf(false) }
    var customizingCategory by remember { mutableStateOf(NodeCategory.CHARACTER) }

    // Shortest Path Finder state (powered by JGraphT BFSShortestPath)
    var pathStartNodeId by remember { mutableStateOf<String?>(null) }
    var pathEndNodeId by remember { mutableStateOf<String?>(null) }

    val jgraphtSnapshot = remember(nodes, links, activeAlgorithm) {
        computeJGraphTSnapshot(nodes, links, activeAlgorithm)
    }

    val shortestPathResult = remember(nodes, links, pathStartNodeId, pathEndNodeId) {
        val start = pathStartNodeId
        val end = pathEndNodeId
        if (start != null && end != null && start != end) {
            findShortestLorePath(nodes, links, start, end)
        } else {
            emptyList<String>() to emptySet()
        }
    }
    val highlightedPathNodeIds = shortestPathResult.first.toSet()
    val highlightedPathLinkIds = shortestPathResult.second

    // Live local coordinates map initialized from JGraphT layout so dragging is 60fps responsive
    val localNodePos = remember { mutableStateMapOf<String, Offset>() }

    LaunchedEffect(jgraphtSnapshot, activeAlgorithm) {
        jgraphtSnapshot.positions.forEach { (id, offset) ->
            localNodePos[id] = offset
        }
    }

    val nodeCardWidthDp = 180.dp
    val nodeCardHeightDp = 102.dp
    val cardW = with(density) { nodeCardWidthDp.toPx() }
    val cardH = with(density) { nodeCardHeightDp.toPx() }

    val latestNodes by rememberUpdatedState(nodes)
    val latestPanX by rememberUpdatedState(panX)
    val latestPanY by rememberUpdatedState(panY)
    val latestZoom by rememberUpdatedState(zoom)
    val latestInteractionMode by rememberUpdatedState(interactionMode)
    val latestActiveQuickLinkPreset by rememberUpdatedState(activeQuickLinkPreset)
    val latestSnapshot by rememberUpdatedState(jgraphtSnapshot)

    fun screenRectForNode(node: LoreNode): Pair<Offset, Offset> {
        val logical = localNodePos[node.id]
            ?: latestSnapshot.positions[node.id]
            ?: Offset(node.canvasX.toFloat(), node.canvasY.toFloat())
        val left = latestPanX + (logical.x * latestZoom)
        val top = latestPanY + (logical.y * latestZoom)
        return Offset(left, top) to Offset(left + (cardW * latestZoom), top + (cardH * latestZoom))
    }

    fun findHitTargetNodeId(screenPoint: Offset, sourceNodeId: String): String? {
        val hitPadding = with(density) { 18.dp.toPx() }
        return latestNodes.asReversed().firstOrNull { candidate ->
            if (candidate.id == sourceNodeId) {
                false
            } else {
                val (topLeft, bottomRight) = screenRectForNode(candidate)
                screenPoint.x in (topLeft.x - hitPadding)..(bottomRight.x + hitPadding) &&
                    screenPoint.y in (topLeft.y - hitPadding)..(bottomRight.y + hitPadding)
            }
        }?.id
    }

    fun completeDrawnConnection(sourceId: String, targetId: String?) {
        if (targetId != null && targetId != sourceId) {
            val preset = latestActiveQuickLinkPreset
            if (preset != null) {
                onQuickConnectNodes(sourceId, targetId, preset.label, preset.category.name)
            } else {
                onCompleteLinkToNode(sourceId, targetId)
            }
        }
        drawLineSourceNodeId = null
        hoveredTargetNodeId = null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .onGloballyPositioned { canvasLayoutCoords = it }
            .testTag("jgrapht_lore_visualizer")
            .pointerInput(interactionMode, panX, panY, zoom, links) {
                detectTapGestures(
                    onTap = { tapOffset ->
                        if (interactionMode == CanvasInteractionMode.SPAWN_CHARACTER ||
                            interactionMode == CanvasInteractionMode.SPAWN_LOCATION ||
                            interactionMode == CanvasInteractionMode.SPAWN_UNIVERSAL_LAW ||
                            interactionMode == CanvasInteractionMode.SPAWN_VIVID_NODE
                        ) {
                            val logicalX = ((tapOffset.x - panX) / zoom - cardW * 0.5f).coerceIn(40f, 1800f)
                            val logicalY = ((tapOffset.y - panY) / zoom - cardH * 0.5f).coerceIn(40f, 1400f)
                            quickSpawnCategory = when (interactionMode) {
                                CanvasInteractionMode.SPAWN_LOCATION -> NodeCategory.LOCATION
                                CanvasInteractionMode.SPAWN_UNIVERSAL_LAW -> NodeCategory.UNIVERSAL_LAW
                                CanvasInteractionMode.SPAWN_VIVID_NODE -> {
                                    if (quickSpawnCategory in listOf(
                                            NodeCategory.SPECIES,
                                            NodeCategory.CULTURE,
                                            NodeCategory.MAGIC_SYSTEM,
                                            NodeCategory.MYTH_RELIGION,
                                            NodeCategory.ECOSYSTEM,
                                            NodeCategory.ECONOMY_RESOURCE
                                        )
                                    ) quickSpawnCategory else NodeCategory.SPECIES
                                }
                                else -> NodeCategory.CHARACTER
                            }
                            quickSpawnTitle = ""
                            quickSpawnSubtitle = ""
                            quickSpawnSummary = ""
                            quickSpawnTraits = ""
                            quickSpawnConnectTargetId = selectedNodeId ?: nodes.lastOrNull()?.id
                            pendingSpawnLogicalOffset = Offset(logicalX, logicalY)
                        } else {
                            // Hit-test connecting Bezier lines so tapping a line directly opens its Label Editor
                            val hitRadius = with(density) { 24.dp.toPx() }
                            val pairGroups = links.groupBy { link ->
                                if (link.sourceNodeId <= link.targetNodeId) {
                                    link.sourceNodeId to link.targetNodeId
                                } else {
                                    link.targetNodeId to link.sourceNodeId
                                }
                            }
                            var closestLink: LoreLink? = null
                            var bestDist = hitRadius
                            links.forEach { link ->
                                val srcL = localNodePos[link.sourceNodeId] ?: jgraphtSnapshot.positions[link.sourceNodeId]
                                val dstL = localNodePos[link.targetNodeId] ?: jgraphtSnapshot.positions[link.targetNodeId]
                                if (srcL != null && dstL != null) {
                                    val s = Offset(panX + srcL.x * zoom + cardW * zoom * 0.5f, panY + srcL.y * zoom + cardH * zoom * 0.5f)
                                    val e = Offset(panX + dstL.x * zoom + cardW * zoom * 0.5f, panY + dstL.y * zoom + cardH * zoom * 0.5f)
                                    val key = if (link.sourceNodeId <= link.targetNodeId) link.sourceNodeId to link.targetNodeId else link.targetNodeId to link.sourceNodeId
                                    val sibs = pairGroups[key].orEmpty()
                                    val pIdx = sibs.indexOfFirst { it.id == link.id }.coerceAtLeast(0)
                                    val dx = e.x - s.x
                                    val dy = e.y - s.y
                                    val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                                    val signX = if (link.sourceNodeId <= link.targetNodeId) 1f else -1f
                                    val perpX = (-dy / len) * signX
                                    val perpY = (dx / len) * signX
                                    val curveOff = if (sibs.size > 1) (pIdx - (sibs.size - 1) * 0.5f) * 52.dp.toPx() * zoom else 0f
                                    val c1 = Offset(s.x + dx * 0.35f + perpX * curveOff, s.y + perpY * curveOff)
                                    val c2 = Offset(e.x - dx * 0.35f + perpX * curveOff, e.y + perpY * curveOff)
                                    for (step in 1..9) {
                                        val t = step / 10f
                                        val u = 1f - t
                                        val px = u * u * u * s.x + 3 * u * u * t * c1.x + 3 * u * t * t * c2.x + t * t * t * e.x
                                        val py = u * u * u * s.y + 3 * u * u * t * c1.y + 3 * u * t * t * c2.y + t * t * t * e.y
                                        val dist = kotlin.math.hypot((tapOffset.x - px).toDouble(), (tapOffset.y - py).toDouble()).toFloat()
                                        if (dist < bestDist) {
                                            bestDist = dist
                                            closestLink = link
                                        }
                                    }
                                }
                            }
                            if (closestLink != null) {
                                onEditLink(closestLink!!)
                            }
                        }
                    },
                    onDoubleTap = { tapOffset ->
                        val logicalX = ((tapOffset.x - panX) / zoom - cardW * 0.5f).coerceIn(40f, 1800f)
                        val logicalY = ((tapOffset.y - panY) / zoom - cardH * 0.5f).coerceIn(40f, 1400f)
                        quickSpawnTitle = ""
                        quickSpawnSubtitle = ""
                        quickSpawnSummary = ""
                        quickSpawnTraits = ""
                        quickSpawnConnectTargetId = selectedNodeId ?: nodes.lastOrNull()?.id
                        pendingSpawnLogicalOffset = Offset(logicalX, logicalY)
                    }
                )
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    zoom = (zoom * gestureZoom).coerceIn(0.42f, 1.70f)
                    panX = (panX + pan.x).coerceIn(-1800f, 1800f)
                    panY = (panY + pan.y).coerceIn(-1800f, 1800f)
                }
            }
    ) {
        // 1. Background Celestial Grid, Centrality Halos & JGraphT Directed Edges
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("interactive_node_canvas")
        ) {
            val gridStep = 56.dp.toPx() * zoom
            if (gridStep > 16f) {
                val startX = (panX % gridStep)
                val startY = (panY % gridStep)
                var x = startX
                while (x < size.width) {
                    var y = startY
                    while (y < size.height) {
                        drawCircle(
                            color = GlassBorderSubtle.copy(alpha = 0.50f),
                            radius = 1.6f,
                            center = Offset(x, y)
                        )
                        y += gridStep
                    }
                    x += gridStep
                }
            }

            // Draw distinct color-coded node halos & PageRank centrality aura behind nodes
            nodes.forEach { node ->
                val pos = localNodePos[node.id] ?: jgraphtSnapshot.positions[node.id]
                val rank = jgraphtSnapshot.pageRankScores[node.id] ?: 0.2
                if (pos != null) {
                    val center = Offset(
                        x = panX + (pos.x * zoom) + (cardW * zoom * 0.5f),
                        y = panY + (pos.y * zoom) + (cardH * zoom * 0.5f)
                    )
                    val accent = resolveNodeColor(node, categoryColorOverrides)
                    val isDimmed = highlightedCategory != null && node.category != highlightedCategory
                    val haloAlpha = when {
                        isDimmed -> 0.03f
                        highlightedCategory == node.category -> 0.20f
                        rank >= 0.55 -> (0.12f * rank.toFloat()).coerceIn(0.06f, 0.16f)
                        else -> 0.06f
                    }
                    drawCircle(
                        color = accent.copy(alpha = haloAlpha),
                        radius = (82.dp.toPx() * zoom * rank.toFloat().coerceAtLeast(0.65f)).coerceAtLeast(38f),
                        center = center
                    )
                }
            }

            // Draw JGraphT edges with Bezier curves, arrowheads, and Shortest Path highlights
            val linksByUndirectedPair = links.groupBy { link ->
                if (link.sourceNodeId <= link.targetNodeId) {
                    link.sourceNodeId to link.targetNodeId
                } else {
                    link.targetNodeId to link.sourceNodeId
                }
            }
            links.forEach { link ->
                val srcLogical = localNodePos[link.sourceNodeId]
                    ?: jgraphtSnapshot.positions[link.sourceNodeId]
                val dstLogical = localNodePos[link.targetNodeId]
                    ?: jgraphtSnapshot.positions[link.targetNodeId]

                if (srcLogical != null && dstLogical != null) {
                    val srcCenter = Offset(
                        x = panX + (srcLogical.x * zoom) + (cardW * zoom * 0.5f),
                        y = panY + (srcLogical.y * zoom) + (cardH * zoom * 0.5f)
                    )
                    val dstCenter = Offset(
                        x = panX + (dstLogical.x * zoom) + (cardW * zoom * 0.5f),
                        y = panY + (dstLogical.y * zoom) + (cardH * zoom * 0.5f)
                    )

                    val isPathEdge = link.id in highlightedPathLinkIds
                    val isSelectedEdge = selectedNodeId == link.sourceNodeId || selectedNodeId == link.targetNodeId
                    val edgeColor = if (isPathEdge) AstrolabeGold else linkCategoryColor(link.relationType)

                    val pairKey = if (link.sourceNodeId <= link.targetNodeId) {
                        link.sourceNodeId to link.targetNodeId
                    } else {
                        link.targetNodeId to link.sourceNodeId
                    }
                    val siblings = linksByUndirectedPair[pairKey].orEmpty()
                    val pairIndex = siblings.indexOfFirst { it.id == link.id }.coerceAtLeast(0)
                    val dx = dstCenter.x - srcCenter.x
                    val dy = dstCenter.y - srcCenter.y
                    val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                    // Normal vector fixed in canonical order so opposing edges separate predictably
                    val signX = if (link.sourceNodeId <= link.targetNodeId) 1f else -1f
                    val perpX = (-dy / len) * signX
                    val perpY = (dx / len) * signX
                    val curveOffset = if (siblings.size > 1) {
                        (pairIndex - (siblings.size - 1) * 0.5f) * 52.dp.toPx() * zoom
                    } else {
                        0f
                    }

                    val control1 = Offset(
                        x = srcCenter.x + dx * 0.35f + perpX * curveOffset,
                        y = srcCenter.y + perpY * curveOffset
                    )
                    val control2 = Offset(
                        x = dstCenter.x - dx * 0.35f + perpX * curveOffset,
                        y = dstCenter.y + perpY * curveOffset
                    )

                    val path = Path().apply {
                        moveTo(srcCenter.x, srcCenter.y)
                        cubicTo(
                            control1.x, control1.y,
                            control2.x, control2.y,
                            dstCenter.x, dstCenter.y
                        )
                    }

                    if (isPathEdge || isSelectedEdge) {
                        drawPath(
                            path = path,
                            color = edgeColor.copy(alpha = if (isPathEdge) 0.42f else 0.26f),
                            style = Stroke(width = (if (isPathEdge) 11.dp else 8.dp).toPx() * zoom, cap = StrokeCap.Round)
                        )
                    }

                    drawPath(
                        path = path,
                        color = edgeColor.copy(alpha = if (isPathEdge || isSelectedEdge) 0.98f else 0.68f),
                        style = Stroke(
                            width = (if (isPathEdge) 4.dp else if (isSelectedEdge) 3.dp else 2.dp).toPx() * zoom,
                            cap = StrokeCap.Round,
                            pathEffect = if (link.relationType == LinkCategory.CAUSAL_TIMELINE.name && !isPathEdge) {
                                PathEffect.dashPathEffect(floatArrayOf(16f, 10f), 0f)
                            } else null
                        )
                    )

                    // Directional chevron at t=0.5 along cubic Bezier curve
                    val midX = 0.125f * srcCenter.x + 0.375f * control1.x + 0.375f * control2.x + 0.125f * dstCenter.x
                    val midY = 0.125f * srcCenter.y + 0.375f * control1.y + 0.375f * control2.y + 0.125f * dstCenter.y
                    val tangentX = 0.75f * (control1.x - srcCenter.x) + 1.5f * (control2.x - control1.x) + 0.75f * (dstCenter.x - control2.x)
                    val tangentY = 0.75f * (control1.y - srcCenter.y) + 1.5f * (control2.y - control1.y) + 0.75f * (dstCenter.y - control2.y)
                    val angle = atan2(tangentY, tangentX)
                    val arrowLen = 10.dp.toPx() * zoom
                    val p1 = Offset(
                        midX - arrowLen * cos(angle - 0.5f),
                        midY - arrowLen * sin(angle - 0.5f)
                    )
                    val p2 = Offset(
                        midX - arrowLen * cos(angle + 0.5f),
                        midY - arrowLen * sin(angle + 0.5f)
                    )
                    val arrowPath = Path().apply {
                        moveTo(midX, midY)
                        lineTo(p1.x, p1.y)
                        moveTo(midX, midY)
                        lineTo(p2.x, p2.y)
                    }
                    drawPath(
                        path = arrowPath,
                        color = edgeColor,
                        style = Stroke(width = 2.5.dp.toPx() * zoom, cap = StrokeCap.Round)
                    )
                }
            }

            // Draw Live Rubber-Band Connecting Line while dragging between nodes
            val activeDrawSrcId = drawLineSourceNodeId
            if (activeDrawSrcId != null) {
                val srcLogical = localNodePos[activeDrawSrcId] ?: jgraphtSnapshot.positions[activeDrawSrcId]
                val targetNode = hoveredTargetNodeId?.let { targetId -> nodes.firstOrNull { it.id == targetId } }
                val targetLogical = targetNode?.let { localNodePos[it.id] ?: jgraphtSnapshot.positions[it.id] }
                val lineStart = if (drawLineStartScreenOffset != Offset.Zero) {
                    drawLineStartScreenOffset
                } else if (srcLogical != null) {
                    Offset(
                        x = panX + (srcLogical.x * zoom) + (cardW * zoom * 0.5f),
                        y = panY + (srcLogical.y * zoom) + (cardH * zoom * 0.5f)
                    )
                } else {
                    Offset.Zero
                }
                val lineEnd = if (targetLogical != null) {
                    Offset(
                        x = panX + (targetLogical.x * zoom) + (cardW * zoom * 0.5f),
                        y = panY + (targetLogical.y * zoom) + (cardH * zoom * 0.5f)
                    )
                } else {
                    drawLineCurrentScreenOffset
                }

                if (lineStart != Offset.Zero) {
                    val activePreset = activeQuickLinkPreset
                    val previewColor = when {
                        targetNode != null -> ConcordatEmerald
                        activePreset != null -> linkCategoryColor(activePreset.category.name)
                        else -> AstrolabeGold
                    }
                    val dx = lineEnd.x - lineStart.x
                    val dy = lineEnd.y - lineStart.y
                    val ctrl1 = Offset(lineStart.x + dx * 0.35f, lineStart.y)
                    val ctrl2 = Offset(lineEnd.x - dx * 0.35f, lineEnd.y)
                    val previewPath = Path().apply {
                        moveTo(lineStart.x, lineStart.y)
                        cubicTo(ctrl1.x, ctrl1.y, ctrl2.x, ctrl2.y, lineEnd.x, lineEnd.y)
                    }

                    // Soft aura glow
                    drawPath(
                        path = previewPath,
                        color = previewColor.copy(alpha = 0.28f),
                        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Main drawn connecting wire
                    drawPath(
                        path = previewPath,
                        color = previewColor,
                        style = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = if (targetNode == null) {
                                PathEffect.dashPathEffect(floatArrayOf(16f, 10f), 0f)
                            } else null
                        )
                    )
                    // Origin & tip anchor dots
                    drawCircle(color = previewColor, radius = 6.dp.toPx(), center = lineStart)
                    drawCircle(color = previewColor.copy(alpha = 0.32f), radius = 16.dp.toPx(), center = lineEnd)
                    drawCircle(color = previewColor, radius = 7.dp.toPx(), center = lineEnd)

                    // Arrowhead at midpoint
                    val midX = (lineStart.x + lineEnd.x) * 0.5f
                    val midY = (lineStart.y + lineEnd.y) * 0.5f
                    val angle = atan2(dy, dx)
                    val arrowLen = 11.dp.toPx()
                    val ap1 = Offset(midX - arrowLen * cos(angle - 0.5f), midY - arrowLen * sin(angle - 0.5f))
                    val ap2 = Offset(midX - arrowLen * cos(angle + 0.5f), midY - arrowLen * sin(angle + 0.5f))
                    drawPath(
                        path = Path().apply {
                            moveTo(midX, midY); lineTo(ap1.x, ap1.y)
                            moveTo(midX, midY); lineTo(ap2.x, ap2.y)
                        },
                        color = previewColor,
                        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                    )

                    val hintText = when {
                        targetNode != null && activePreset != null -> "${activePreset.label} → ${targetNode.title.take(16)}"
                        targetNode != null -> "Release to define relation → ${targetNode.title.take(16)}"
                        activePreset != null -> "${activePreset.label} → Drop on node"
                        else -> "Drag to node to link"
                    }
                    val hintLayout = textMeasurer.measure(
                        text = hintText,
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianNight
                        )
                    )
                    val padH = 8.dp.toPx()
                    val padV = 4.dp.toPx()
                    val pillLeft = midX - (hintLayout.size.width * 0.5f) - padH
                    val pillTop = midY - (hintLayout.size.height * 0.5f) - padV - 18.dp.toPx()
                    drawRoundRect(
                        color = previewColor,
                        topLeft = Offset(pillLeft, pillTop),
                        size = Size(hintLayout.size.width + padH * 2, hintLayout.size.height + padV * 2),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    drawText(
                        textLayoutResult = hintLayout,
                        topLeft = Offset(pillLeft + padH, pillTop + padV)
                    )
                }
            }

            // Draw Spawn Target Reticle on Canvas when placing a new node interactively
            val spawnOffset = pendingSpawnLogicalOffset
            if (spawnOffset != null) {
                val spawnScreenCenter = Offset(
                    x = panX + (spawnOffset.x * zoom) + (cardW * zoom * 0.5f),
                    y = panY + (spawnOffset.y * zoom) + (cardH * zoom * 0.5f)
                )
                val spawnColor = defaultCategoryColor(quickSpawnCategory)
                drawCircle(
                    color = spawnColor.copy(alpha = 0.22f),
                    radius = 48.dp.toPx() * zoom,
                    center = spawnScreenCenter
                )
                drawCircle(
                    color = spawnColor,
                    radius = 28.dp.toPx() * zoom,
                    center = spawnScreenCenter,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )
                )
            }
        }

        // 1b. Interactive, Tappable Connecting Line Label Badges (e.g., "is mentor of")
        if (showEdgeLabels && zoom >= 0.45f) {
            val linksByPair = links.groupBy { link ->
                if (link.sourceNodeId <= link.targetNodeId) {
                    link.sourceNodeId to link.targetNodeId
                } else {
                    link.targetNodeId to link.sourceNodeId
                }
            }
            links.forEach { link ->
                val srcLogical = localNodePos[link.sourceNodeId] ?: jgraphtSnapshot.positions[link.sourceNodeId]
                val dstLogical = localNodePos[link.targetNodeId] ?: jgraphtSnapshot.positions[link.targetNodeId]
                if (srcLogical != null && dstLogical != null) {
                    val srcCenter = Offset(
                        x = panX + (srcLogical.x * zoom) + (cardW * zoom * 0.5f),
                        y = panY + (srcLogical.y * zoom) + (cardH * zoom * 0.5f)
                    )
                    val dstCenter = Offset(
                        x = panX + (dstLogical.x * zoom) + (cardW * zoom * 0.5f),
                        y = panY + (dstLogical.y * zoom) + (cardH * zoom * 0.5f)
                    )
                    val pairKey = if (link.sourceNodeId <= link.targetNodeId) {
                        link.sourceNodeId to link.targetNodeId
                    } else {
                        link.targetNodeId to link.sourceNodeId
                    }
                    val siblings = linksByPair[pairKey].orEmpty()
                    val pairIndex = siblings.indexOfFirst { it.id == link.id }.coerceAtLeast(0)
                    val dx = dstCenter.x - srcCenter.x
                    val dy = dstCenter.y - srcCenter.y
                    val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                    val signX = if (link.sourceNodeId <= link.targetNodeId) 1f else -1f
                    val perpX = (-dy / len) * signX
                    val perpY = (dx / len) * signX
                    val curveOffset = if (siblings.size > 1) {
                        (pairIndex - (siblings.size - 1) * 0.5f) * with(density) { 52.dp.toPx() } * zoom
                    } else {
                        0f
                    }
                    val control1 = Offset(srcCenter.x + dx * 0.35f + perpX * curveOffset, srcCenter.y + perpY * curveOffset)
                    val control2 = Offset(dstCenter.x - dx * 0.35f + perpX * curveOffset, dstCenter.y + perpY * curveOffset)
                    val midX = 0.125f * srcCenter.x + 0.375f * control1.x + 0.375f * control2.x + 0.125f * dstCenter.x
                    val midY = 0.125f * srcCenter.y + 0.375f * control1.y + 0.375f * control2.y + 0.125f * dstCenter.y

                    val isPathEdge = link.id in highlightedPathLinkIds
                    val isSelectedEdge = selectedNodeId == link.sourceNodeId || selectedNodeId == link.targetNodeId
                    val edgeColor = if (isPathEdge) AstrolabeGold else linkCategoryColor(link.relationType)
                    val hasExplicitLabel = link.relationLabel.isNotBlank() &&
                        !link.relationLabel.equals("Connected to", ignoreCase = true)
                    val displayLabel = if (hasExplicitLabel) link.relationLabel.take(32) else "+ Add label"

                    var badgeSize by remember(link.id) { mutableStateOf(IntSize.Zero) }
                    Surface(
                        color = ObsidianNight.copy(alpha = if (isSelectedEdge || isPathEdge) 0.98f else 0.92f),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(
                            width = if (isSelectedEdge || isPathEdge) 1.5.dp else 1.dp,
                            color = if (hasExplicitLabel) edgeColor.copy(alpha = if (isSelectedEdge || isPathEdge) 1f else 0.78f) else AstrolabeGold
                        ),
                        shadowElevation = if (isSelectedEdge) 6.dp else 2.dp,
                        modifier = Modifier
                            .onSizeChanged { badgeSize = it }
                            .offset {
                                IntOffset(
                                    x = (midX - badgeSize.width * 0.5f).roundToInt(),
                                    y = (midY - badgeSize.height * 0.5f - (14f * zoom)).roundToInt()
                                )
                            }
                            .clickable { onEditLink(link) }
                            .testTag("canvas_link_label_${link.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = (7 * zoom).coerceIn(5f, 9f).dp,
                                vertical = (3 * zoom).coerceIn(2f, 5f).dp
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size((7 * zoom).coerceIn(5f, 8f).dp)
                                    .clip(CircleShape)
                                    .background(if (hasExplicitLabel) edgeColor else AstrolabeGold)
                            )
                            Text(
                                text = displayLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = (10f * zoom).coerceIn(8.5f, 12.5f).sp
                                ),
                                color = when {
                                    !hasExplicitLabel -> AstrolabeGold
                                    isPathEdge -> AstrolabeGold
                                    else -> ParchmentWhite
                                },
                                fontWeight = if (isSelectedEdge || isPathEdge || !hasExplicitLabel) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit line label",
                                tint = edgeColor.copy(alpha = 0.85f),
                                modifier = Modifier.size((10 * zoom).coerceIn(8f, 12f).dp)
                            )
                        }
                    }
                }
            }
        }

        // Empty Story Canvas State (when no nodes exist yet)
        if (nodes.isEmpty() && pendingSpawnLogicalOffset == null) {
            Surface(
                color = ElevatedCodexCard.copy(alpha = 0.96f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, GlassBorderSubtle),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .testTag("empty_story_canvas_card")
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Hub,
                        contentDescription = null,
                        tint = ConcordatEmerald,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "Blank Lore Project Canvas",
                        style = MaterialTheme.typography.titleMedium,
                        color = ParchmentWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Your lore graph is empty and free of templates. Add Characters, Locations, Species, Cultures, Magic/Tech Systems, Myths, Biomes, Economies, or Universal Science nodes — or use the AI Vivid Node Expander to weave 5 connected nodes at once.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedStarlight
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onCreateFirstNode,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AstrolabeGold,
                                contentColor = ObsidianNight
                            ),
                            modifier = Modifier.testTag("empty_story_new_node_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add First Node", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onCreateNewStory,
                            border = BorderStroke(1.dp, ConcordatEmerald),
                            modifier = Modifier.testTag("empty_story_new_story_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = ConcordatEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Lore Project", color = ConcordatEmerald, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. Interactive JGraphT Vertex Node Cards
        nodes.forEach { node ->
            val currentLogical = localNodePos[node.id]
                ?: jgraphtSnapshot.positions[node.id]
                ?: Offset(node.canvasX.toFloat(), node.canvasY.toFloat())
            val screenX = panX + (currentLogical.x * zoom)
            val screenY = panY + (currentLogical.y * zoom)

            val isSelected = selectedNodeId == node.id
            val isLinkingSource = linkingSourceNodeId == node.id || drawLineSourceNodeId == node.id
            val isDrawTargetHovered = hoveredTargetNodeId == node.id
            val isInShortestPath = node.id in highlightedPathNodeIds
            val isCategoryDimmed = highlightedCategory != null && node.category != highlightedCategory
            val accent = resolveNodeColor(node, categoryColorOverrides)
            val centralityPct = ((jgraphtSnapshot.pageRankScores[node.id] ?: 0.25) * 100).roundToInt()
            val degree = jgraphtSnapshot.degreeByNode[node.id] ?: 0

            Surface(
                modifier = Modifier
                    .offset { IntOffset(screenX.roundToInt(), screenY.roundToInt()) }
                    .width(nodeCardWidthDp * zoom)
                    .height(nodeCardHeightDp * zoom)
                    .alpha(if (isCategoryDimmed) 0.34f else 1f)
                    .testTag("canvas_node_${node.id}")
                    .pointerInput(node.id) {
                        detectDragGestures(
                            onDragStart = { localOffset ->
                                if (latestInteractionMode == CanvasInteractionMode.CONNECT_NODES) {
                                    val (topLeft, _) = screenRectForNode(node)
                                    val startScreen = topLeft + localOffset
                                    drawLineSourceNodeId = node.id
                                    drawLineStartScreenOffset = startScreen
                                    drawLineCurrentScreenOffset = startScreen
                                    hoveredTargetNodeId = findHitTargetNodeId(startScreen, node.id)
                                }
                            },
                            onDragEnd = {
                                if (drawLineSourceNodeId == node.id) {
                                    completeDrawnConnection(node.id, hoveredTargetNodeId)
                                } else {
                                    val finalPos = localNodePos[node.id]
                                        ?: Offset(node.canvasX.toFloat(), node.canvasY.toFloat())
                                    onNodeDragged(
                                        node.id,
                                        finalPos.x.roundToInt().toLong(),
                                        finalPos.y.roundToInt().toLong()
                                    )
                                }
                            },
                            onDragCancel = {
                                if (drawLineSourceNodeId == node.id) {
                                    drawLineSourceNodeId = null
                                    hoveredTargetNodeId = null
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                if (drawLineSourceNodeId == node.id) {
                                    val nextScreen = drawLineCurrentScreenOffset + dragAmount
                                    drawLineCurrentScreenOffset = nextScreen
                                    hoveredTargetNodeId = findHitTargetNodeId(nextScreen, node.id)
                                } else {
                                    val z = latestZoom
                                    val old = localNodePos[node.id]
                                        ?: latestSnapshot.positions[node.id]
                                        ?: Offset(node.canvasX.toFloat(), node.canvasY.toFloat())
                                    localNodePos[node.id] = Offset(
                                        x = (old.x + dragAmount.x / z).coerceIn(-4000f, 4000f),
                                        y = (old.y + dragAmount.y / z).coerceIn(-4000f, 4000f)
                                    )
                                }
                            }
                        )
                    }
                    .clickable {
                        when {
                            linkingSourceNodeId != null && linkingSourceNodeId != node.id -> {
                                val preset = activeQuickLinkPreset
                                if (preset != null) {
                                    onQuickConnectNodes(
                                        linkingSourceNodeId,
                                        node.id,
                                        preset.label,
                                        preset.category.name
                                    )
                                } else {
                                    onCompleteLinkToNode(linkingSourceNodeId, node.id)
                                }
                            }
                            interactionMode == CanvasInteractionMode.CONNECT_NODES -> {
                                if (linkingSourceNodeId == null) {
                                    onStartLinkFromNode(node.id)
                                } else if (linkingSourceNodeId == node.id) {
                                    onStartLinkFromNode(null)
                                }
                            }
                            pathStartNodeId != null && pathEndNodeId == null && pathStartNodeId != node.id -> {
                                pathEndNodeId = node.id
                                onSelectNode(node.id)
                            }
                            else -> {
                                onSelectNode(if (isSelected) null else node.id)
                            }
                        }
                    },
                shape = RoundedCornerShape((16 * zoom).coerceAtLeast(10f).dp),
                color = if (isSelected || isInShortestPath || isDrawTargetHovered) ElevatedCodexCard else DeepTwilightSurface.copy(alpha = 0.96f),
                tonalElevation = if (isSelected || isInShortestPath || isDrawTargetHovered) 12.dp else 4.dp,
                shadowElevation = if (isSelected || isInShortestPath || isDrawTargetHovered) 14.dp else 6.dp,
                border = BorderStroke(
                    width = when {
                        isDrawTargetHovered || isLinkingSource -> 2.8.dp
                        isSelected || isInShortestPath || highlightedCategory == node.category -> 2.2.dp
                        else -> 1.4.dp
                    },
                    color = when {
                        isDrawTargetHovered -> ConcordatEmerald
                        isLinkingSource -> ConcordatEmerald
                        isInShortestPath -> AstrolabeGold
                        isSelected -> accent
                        highlightedCategory == node.category -> accent
                        else -> accent.copy(alpha = 0.68f)
                    }
                )
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Distinct Node Type Color Header Stripe
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((5 * zoom).coerceAtLeast(3f).dp)
                            .background(accent)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding((9 * zoom).coerceAtLeast(5f).dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size((22 * zoom).coerceAtLeast(14f).dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.24f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = categoryIcon(node.nodeType),
                                        contentDescription = node.nodeType,
                                        tint = accent,
                                        modifier = Modifier.size((13 * zoom).coerceAtLeast(9f).dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = NodeCategory.fromString(node.nodeType).label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (zoom >= 0.72f) {
                                    Surface(
                                        color = accent.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = "${degree}L",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                // Interactive Drag-or-Tap Node Connection Port Badge
                                var portCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                                Box(
                                    modifier = Modifier
                                        .size((24 * zoom).coerceAtLeast(18f).dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isLinkingSource) ConcordatEmerald else accent.copy(alpha = 0.24f)
                                        )
                                        .border(
                                            width = 1.2.dp,
                                            color = if (isLinkingSource) ObsidianNight else accent,
                                            shape = CircleShape
                                        )
                                        .onGloballyPositioned { portCoords = it }
                                        .pointerInput(node.id) {
                                            detectDragGestures(
                                                onDragStart = { localOffset ->
                                                    val cCoords = canvasLayoutCoords
                                                    val pCoords = portCoords
                                                    val startScreen = if (cCoords != null && pCoords != null && cCoords.isAttached && pCoords.isAttached) {
                                                        cCoords.localPositionOf(pCoords, localOffset)
                                                    } else {
                                                        val (tl, br) = screenRectForNode(node)
                                                        Offset(br.x - 16f, tl.y + 16f)
                                                    }
                                                    drawLineSourceNodeId = node.id
                                                    drawLineStartScreenOffset = startScreen
                                                    drawLineCurrentScreenOffset = startScreen
                                                    hoveredTargetNodeId = findHitTargetNodeId(startScreen, node.id)
                                                },
                                                onDragEnd = {
                                                    if (drawLineSourceNodeId == node.id) {
                                                        completeDrawnConnection(node.id, hoveredTargetNodeId)
                                                    }
                                                },
                                                onDragCancel = {
                                                    if (drawLineSourceNodeId == node.id) {
                                                        drawLineSourceNodeId = null
                                                        hoveredTargetNodeId = null
                                                    }
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    if (drawLineSourceNodeId == node.id) {
                                                        val nextScreen = drawLineCurrentScreenOffset + dragAmount
                                                        drawLineCurrentScreenOffset = nextScreen
                                                        hoveredTargetNodeId = findHitTargetNodeId(nextScreen, node.id)
                                                    }
                                                }
                                            )
                                        }
                                        .clickable {
                                            when {
                                                linkingSourceNodeId == null -> {
                                                    onStartLinkFromNode(node.id)
                                                }
                                                linkingSourceNodeId == node.id -> {
                                                    onStartLinkFromNode(null)
                                                }
                                                else -> {
                                                    val preset = activeQuickLinkPreset
                                                    if (preset != null) {
                                                        onQuickConnectNodes(
                                                            linkingSourceNodeId,
                                                            node.id,
                                                            preset.label,
                                                            preset.category.name
                                                        )
                                                    } else {
                                                        onCompleteLinkToNode(linkingSourceNodeId, node.id)
                                                    }
                                                }
                                            }
                                        }
                                        .testTag("node_connect_port_${node.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddLink,
                                        contentDescription = "Drag or tap to draw connecting line from ${node.title}",
                                        tint = if (isLinkingSource) ObsidianNight else accent,
                                        modifier = Modifier.size((14 * zoom).coerceAtLeast(10f).dp)
                                    )
                                }
                            }
                        }

                        Column {
                            Text(
                                text = node.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = node.subtitle.ifBlank { node.eraTag.ifBlank { "Canon Entity" } },
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedStarlight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 3. Top Control Dock: JGraphT Layout Switcher, Graph Telemetry & Shortest Path Banner
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // JGraphT Algorithm Selector + Save Layout Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = DeepTwilightSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Hub,
                            contentDescription = null,
                            tint = AstrolabeGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "JGraphT (${nodes.size}V, ${links.size}E • ${jgraphtSnapshot.connectedComponentCount} Subgraph${if (jgraphtSnapshot.connectedComponentCount == 1) "" else "s"})",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentWhite
                        )
                    }
                }

                GraphLayoutAlgorithm.entries.forEach { algo ->
                    val selected = activeAlgorithm == algo
                    FilterChip(
                        selected = selected,
                        onClick = { activeAlgorithm = algo },
                        label = { Text(algo.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = DeepTwilightSurface.copy(alpha = 0.92f),
                            labelColor = MutedStarlight,
                            selectedContainerColor = AstrolabeGold.copy(alpha = 0.24f),
                            selectedLabelColor = AstrolabeGold
                        ),
                        modifier = Modifier.testTag("graph_algo_${algo.name}")
                    )
                }

                if (activeAlgorithm != GraphLayoutAlgorithm.SAVED_CANVAS && nodes.isNotEmpty()) {
                    Surface(
                        color = ConcordatEmerald.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ConcordatEmerald),
                        modifier = Modifier
                            .clickable { onCommitBatchLayout(localNodePos.toMap()) }
                            .testTag("commit_graph_layout_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudUpload,
                                contentDescription = "Save Layout to Firestore",
                                tint = ConcordatEmerald,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Save Layout to Cloud",
                                style = MaterialTheme.typography.labelSmall,
                                color = ConcordatEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Interactive Node Type Color Legend & Category Color Customizer Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("graph_color_legend_bar"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (showColorCustomizer) AstrolabeGold.copy(alpha = 0.24f) else DeepTwilightSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (showColorCustomizer) AstrolabeGold else GlassBorderSubtle
                    ),
                    modifier = Modifier
                        .clickable { showColorCustomizer = !showColorCustomizer }
                        .testTag("graph_color_palette_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Customize Node Colors",
                            tint = AstrolabeGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (showColorCustomizer) "Hide Palette" else "Node Colors",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentWhite,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                NodeCategory.entries.forEach { category ->
                    val catColor = categoryColor(category.name, categoryColorOverrides)
                    val count = nodes.count { it.category == category }
                    val isHighlighted = highlightedCategory == category
                    Surface(
                        color = if (isHighlighted) {
                            catColor.copy(alpha = 0.26f)
                        } else {
                            DeepTwilightSurface.copy(alpha = 0.92f)
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            width = if (isHighlighted) 1.6.dp else 1.dp,
                            color = if (isHighlighted) catColor else catColor.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .clickable {
                                highlightedCategory = if (isHighlighted) null else category
                            }
                            .testTag("legend_category_${category.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(catColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${category.label} ($count)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isHighlighted) catColor else ParchmentWhite,
                                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Expandable Node Type Color Assignment Panel
            if (showColorCustomizer) {
                val activeCatColor = categoryColor(customizingCategory.name, categoryColorOverrides)
                val activeCatHex = categoryHex(customizingCategory.name, categoryColorOverrides)
                Surface(
                    color = ElevatedCodexCard.copy(alpha = 0.97f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, activeCatColor.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("graph_color_customizer_panel")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Assign Distinct Color by Lore Node Type",
                                style = MaterialTheme.typography.labelMedium,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = DeepTwilightSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, GlassBorderSubtle),
                                    modifier = Modifier
                                        .clickable { onResetCategoryColors() }
                                        .testTag("reset_category_colors_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.RestartAlt,
                                            contentDescription = "Reset Default Colors",
                                            tint = MutedStarlight,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Default Palette",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedStarlight
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { showColorCustomizer = false },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close Color Customizer",
                                        tint = MutedStarlight,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        // Step 1: Select which NodeCategory to configure
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NodeCategory.entries.forEach { cat ->
                                val cColor = categoryColor(cat.name, categoryColorOverrides)
                                val selected = customizingCategory == cat
                                FilterChip(
                                    selected = selected,
                                    onClick = { customizingCategory = cat },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(cColor)
                                        )
                                    },
                                    label = { Text(cat.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = cColor.copy(alpha = 0.22f),
                                        selectedLabelColor = cColor
                                    ),
                                    modifier = Modifier.testTag("customizer_select_${cat.name}")
                                )
                            }
                        }

                        // Step 2: Pick a color swatch to assign to that NodeCategory
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LORE_COLOR_SWATCHES.forEach { swatch ->
                                val isAssigned = activeCatHex.equals(swatch.hex, ignoreCase = true)
                                Surface(
                                    color = if (isAssigned) swatch.color.copy(alpha = 0.24f) else DeepTwilightSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        width = if (isAssigned) 2.dp else 1.dp,
                                        color = if (isAssigned) swatch.color else swatch.color.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .clickable {
                                            onAssignCategoryColor(customizingCategory, swatch.hex)
                                        }
                                        .testTag("assign_swatch_${swatch.hex.removePrefix("#")}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(swatch.color)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = swatch.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isAssigned) swatch.color else ParchmentWhite,
                                            fontWeight = if (isAssigned) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Interactive Canvas Creation & Connection Builder Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("canvas_interactive_builder_bar"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mode 1: Move & Inspect
                val isMoveMode = interactionMode == CanvasInteractionMode.MOVE_INSPECT && linkingSourceNodeId == null
                Surface(
                    color = if (isMoveMode) AstrolabeGold.copy(alpha = 0.24f) else DeepTwilightSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isMoveMode) AstrolabeGold else GlassBorderSubtle),
                    modifier = Modifier
                        .clickable {
                            interactionMode = CanvasInteractionMode.MOVE_INSPECT
                            onStartLinkFromNode(null)
                        }
                        .testTag("canvas_mode_MOVE_INSPECT")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenWith,
                            contentDescription = "Move & Inspect",
                            tint = if (isMoveMode) AstrolabeGold else MutedStarlight,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Move / Drag",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isMoveMode) AstrolabeGold else ParchmentWhite,
                            fontWeight = if (isMoveMode) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }

                // Mode 2: Interactive + Character Spawner (Emerald Green)
                val isSpawnChar = interactionMode == CanvasInteractionMode.SPAWN_CHARACTER
                Surface(
                    color = if (isSpawnChar) ConcordatEmerald.copy(alpha = 0.26f) else DeepTwilightSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(if (isSpawnChar) 1.6.dp else 1.dp, ConcordatEmerald),
                    modifier = Modifier
                        .clickable {
                            interactionMode = CanvasInteractionMode.SPAWN_CHARACTER
                            quickSpawnCategory = NodeCategory.CHARACTER
                            quickSpawnTitle = ""
                            quickSpawnSubtitle = ""
                            quickSpawnConnectTargetId = selectedNodeId ?: nodes.lastOrNull()?.id
                            pendingSpawnLogicalOffset = Offset(
                                x = ((180f - panX) / zoom).coerceIn(80f, 720f),
                                y = ((200f - panY) / zoom).coerceIn(100f, 520f)
                            )
                        }
                        .testTag("canvas_mode_SPAWN_CHARACTER")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = "Spawn Character Node",
                            tint = ConcordatEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "+ Character",
                            style = MaterialTheme.typography.labelSmall,
                            color = ConcordatEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Mode 3: Interactive + Location Spawner (Meridian Blue)
                val isSpawnLoc = interactionMode == CanvasInteractionMode.SPAWN_LOCATION
                Surface(
                    color = if (isSpawnLoc) MeridianCyan.copy(alpha = 0.26f) else DeepTwilightSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(if (isSpawnLoc) 1.6.dp else 1.dp, MeridianCyan),
                    modifier = Modifier
                        .clickable {
                            interactionMode = CanvasInteractionMode.SPAWN_LOCATION
                            quickSpawnCategory = NodeCategory.LOCATION
                            quickSpawnTitle = ""
                            quickSpawnSubtitle = ""
                            quickSpawnConnectTargetId = selectedNodeId ?: nodes.lastOrNull()?.id
                            pendingSpawnLogicalOffset = Offset(
                                x = ((340f - panX) / zoom).coerceIn(100f, 760f),
                                y = ((260f - panY) / zoom).coerceIn(120f, 560f)
                            )
                        }
                        .testTag("canvas_mode_SPAWN_LOCATION")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Place,
                            contentDescription = "Spawn Location Node",
                            tint = MeridianCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "+ Location",
                            style = MaterialTheme.typography.labelSmall,
                            color = MeridianCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Mode 3b: Interactive + Universal Science Spawner (Cosmic Teal)
                val cosmicTeal = Color(0xFF2DD4BF)
                val isSpawnLaw = interactionMode == CanvasInteractionMode.SPAWN_UNIVERSAL_LAW
                Surface(
                    color = if (isSpawnLaw) cosmicTeal.copy(alpha = 0.26f) else DeepTwilightSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(if (isSpawnLaw) 1.6.dp else 1.dp, cosmicTeal),
                    modifier = Modifier
                        .clickable {
                            interactionMode = CanvasInteractionMode.SPAWN_UNIVERSAL_LAW
                            quickSpawnCategory = NodeCategory.UNIVERSAL_LAW
                            quickSpawnTitle = ""
                            quickSpawnSubtitle = ""
                            quickSpawnSummary = ""
                            quickSpawnTraits = ""
                            quickSpawnConnectTargetId = selectedNodeId ?: nodes.lastOrNull()?.id
                            pendingSpawnLogicalOffset = Offset(
                                x = ((260f - panX) / zoom).coerceIn(90f, 740f),
                                y = ((110f - panY) / zoom).coerceIn(60f, 420f)
                            )
                        }
                        .testTag("canvas_mode_SPAWN_UNIVERSAL_LAW")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Science,
                            contentDescription = "Spawn Universal Science & Law Node",
                            tint = cosmicTeal,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "+ Universal Science",
                            style = MaterialTheme.typography.labelSmall,
                            color = cosmicTeal,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Mode 3c: Interactive + Vivid Node Spawner (Species, Culture, Magic/Tech, Myth, Biome, Economy)
                val vividAmber = Color(0xFFFB923C)
                val isSpawnVivid = interactionMode == CanvasInteractionMode.SPAWN_VIVID_NODE
                Surface(
                    color = if (isSpawnVivid) vividAmber.copy(alpha = 0.26f) else DeepTwilightSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(if (isSpawnVivid) 1.6.dp else 1.dp, vividAmber),
                    modifier = Modifier
                        .clickable {
                            interactionMode = CanvasInteractionMode.SPAWN_VIVID_NODE
                            quickSpawnCategory = NodeCategory.SPECIES
                            quickSpawnTitle = ""
                            quickSpawnSubtitle = ""
                            quickSpawnSummary = ""
                            quickSpawnTraits = ""
                            quickSpawnConnectTargetId = selectedNodeId ?: nodes.lastOrNull()?.id
                            pendingSpawnLogicalOffset = Offset(
                                x = ((300f - panX) / zoom).coerceIn(90f, 780f),
                                y = ((240f - panY) / zoom).coerceIn(90f, 540f)
                            )
                        }
                        .testTag("canvas_mode_SPAWN_VIVID_NODE")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = "Spawn Vivid Lore Node",
                            tint = vividAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "+ Vivid Node",
                            style = MaterialTheme.typography.labelSmall,
                            color = vividAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Mode 4: Interactive Draw Connecting Line Mode
                val isConnectMode = interactionMode == CanvasInteractionMode.CONNECT_NODES || linkingSourceNodeId != null
                Surface(
                    color = if (isConnectMode) ArcaneViolet.copy(alpha = 0.28f) else DeepTwilightSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(if (isConnectMode) 1.6.dp else 1.dp, if (isConnectMode) AstrolabeGold else ArcaneViolet),
                    modifier = Modifier
                        .clickable {
                            if (interactionMode == CanvasInteractionMode.CONNECT_NODES) {
                                interactionMode = CanvasInteractionMode.MOVE_INSPECT
                                onStartLinkFromNode(null)
                            } else {
                                interactionMode = CanvasInteractionMode.CONNECT_NODES
                                if (selectedNodeId != null) {
                                    onStartLinkFromNode(selectedNodeId)
                                }
                            }
                        }
                        .testTag("canvas_mode_CONNECT_NODES")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddLink,
                            contentDescription = "Draw Connecting Line Mode",
                            tint = if (isConnectMode) AstrolabeGold else ArcaneViolet,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isConnectMode) "Drawing Lines..." else "Draw Line",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isConnectMode) AstrolabeGold else ParchmentWhite,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Toggle Connecting Line Labels Visibility
                Surface(
                    color = if (showEdgeLabels) MeridianCyan.copy(alpha = 0.22f) else DeepTwilightSurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (showEdgeLabels) MeridianCyan else GlassBorderSubtle),
                    modifier = Modifier
                        .clickable { showEdgeLabels = !showEdgeLabels }
                        .testTag("toggle_line_labels_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Label,
                            contentDescription = "Toggle Line Labels",
                            tint = if (showEdgeLabels) MeridianCyan else MutedStarlight,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (showEdgeLabels) "Line Labels: ON" else "Line Labels: OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (showEdgeLabels) MeridianCyan else MutedStarlight,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Active Link Mode & Quick Connection Relationship Selector OR JGraphT Shortest Path Banner
            if (linkingSourceNodeId != null || interactionMode == CanvasInteractionMode.CONNECT_NODES) {
                val srcNode = nodes.firstOrNull { it.id == linkingSourceNodeId }
                Surface(
                    color = ElevatedCodexCard.copy(alpha = 0.97f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, ConcordatEmerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("canvas_quick_link_bar")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddLink,
                                    contentDescription = null,
                                    tint = ConcordatEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (srcNode != null) {
                                        "Drawing line from \"${srcNode.title}\" — Tap any target node (or drag between any two nodes)"
                                    } else {
                                        "Draw Line Mode: Drag from one node to another to draw a line, or tap Source then Target"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ParchmentWhite,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            IconButton(
                                onClick = {
                                    onStartLinkFromNode(null)
                                    interactionMode = CanvasInteractionMode.MOVE_INSPECT
                                },
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cancel Link Mode",
                                    tint = ParchmentWhite,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        // Relationship Mode Selector: Ask on Drop (Custom/Prompt) OR 1-Tap Presets ('is located in', 'mentored', 'is ancestor of')
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "On Connect:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedStarlight
                            )
                            FilterChip(
                                selected = activeQuickLinkPreset == null,
                                onClick = { activeQuickLinkPreset = null },
                                label = { Text("Ask Label on Drop") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AstrolabeGold.copy(alpha = 0.24f),
                                    selectedLabelColor = AstrolabeGold
                                ),
                                modifier = Modifier.testTag("quick_link_ask_label_chip")
                            )
                            QUICK_RELATIONSHIP_PRESETS.forEach { preset ->
                                val selected = activeQuickLinkPreset == preset
                                val pColor = linkCategoryColor(preset.category.name)
                                FilterChip(
                                    selected = selected,
                                    onClick = { activeQuickLinkPreset = preset },
                                    label = { Text(preset.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = pColor.copy(alpha = 0.24f),
                                        selectedLabelColor = pColor
                                    )
                                )
                            }
                        }
                    }
                }
            } else if (pathStartNodeId != null) {
                val startTitle = nodes.firstOrNull { it.id == pathStartNodeId }?.title ?: "Start"
                val endTitle = nodes.firstOrNull { it.id == pathEndNodeId }?.title
                val pathTitles = shortestPathResult.first.mapNotNull { id ->
                    nodes.firstOrNull { it.id == id }?.title
                }
                Surface(
                    color = ElevatedCodexCard.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AstrolabeGold),
                    modifier = Modifier.testTag("shortest_path_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Route,
                            contentDescription = null,
                            tint = AstrolabeGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                endTitle == null -> "JGraphT Path Finder: Tap any second node to trace shortest lore path from \"$startTitle\""
                                pathTitles.isNotEmpty() -> "Shortest Lore Path (${pathTitles.size - 1} hops): ${pathTitles.joinToString(" ⟶ ")}"
                                else -> "No connected lore path between \"$startTitle\" and \"$endTitle\"."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = AstrolabeGold,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                pathStartNodeId = null
                                pathEndNodeId = null
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear Path Finder",
                                tint = ParchmentWhite,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // On-Canvas Interactive Quick Node Creator Popover (Characters, Locations, Events, etc.)
            val spawnLogical = pendingSpawnLogicalOffset
            if (spawnLogical != null) {
                val spawnAccent = defaultCategoryColor(quickSpawnCategory)
                Surface(
                    color = ElevatedCodexCard.copy(alpha = 0.98f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, spawnAccent),
                    shadowElevation = 14.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .testTag("canvas_quick_create_card")
                ) {
                    Column(
                        modifier = Modifier
                            .padding(14.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(spawnAccent)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Place ${quickSpawnCategory.label} on Canvas (${spawnLogical.x.roundToInt()}, ${spawnLogical.y.roundToInt()})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ParchmentWhite,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    color = if (showQuickLinkImporter) MeridianCyan.copy(alpha = 0.24f) else DeepTwilightSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .clickable { showQuickLinkImporter = !showQuickLinkImporter }
                                        .testTag("canvas_quick_toggle_link_import")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Public,
                                            contentDescription = "Import from Link",
                                            tint = MeridianCyan,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "From Link",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MeridianCyan,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        pendingSpawnLogicalOffset = null
                                        showQuickLinkImporter = false
                                        onClearImportState()
                                        interactionMode = CanvasInteractionMode.MOVE_INSPECT
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Cancel Quick Create",
                                        tint = MutedStarlight,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        if (showQuickLinkImporter) {
                            Surface(
                                color = DeepTwilightSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("canvas_quick_link_import_panel")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "IMPORT OUTSIDE DATA VIA LINK & AI REVIEW",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MeridianCyan,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = quickImportQueryOrUrl,
                                            onValueChange = { quickImportQueryOrUrl = it },
                                            label = { Text("Web URL / Topic") },
                                            placeholder = { Text("https://...") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("canvas_quick_import_link_input")
                                        )
                                        Button(
                                            onClick = {
                                                if (quickImportQueryOrUrl.isNotBlank() || quickImportExcerpt.isNotBlank()) {
                                                    onImportRealWorldSource(
                                                        quickImportQueryOrUrl,
                                                        quickImportExcerpt,
                                                        quickSpawnCategory.name
                                                    )
                                                }
                                            },
                                            enabled = (quickImportQueryOrUrl.isNotBlank() || quickImportExcerpt.isNotBlank()) &&
                                                dialogRealWorldImportState !is DialogRealWorldImportUiState.Importing,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MeridianCyan,
                                                contentColor = ObsidianNight
                                            ),
                                            modifier = Modifier.testTag("canvas_quick_import_link_button")
                                        ) {
                                            Text("Import", fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    when (dialogRealWorldImportState) {
                                        is DialogRealWorldImportUiState.Idle -> Unit

                                        is DialogRealWorldImportUiState.Importing -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    color = MeridianCyan,
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp
                                                )
                                                Text(
                                                    text = dialogRealWorldImportState.statusText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ParchmentWhite
                                                )
                                            }
                                        }

                                        is DialogRealWorldImportUiState.Imported -> {
                                            val rc = dialogRealWorldImportState.reviewCheck
                                            Text(
                                                text = if (rc != null) {
                                                    "Imported & AI Reviewed (${rc.consistencyScore}%): ${rc.verdict}"
                                                } else {
                                                    "Imported & Harmonized: ${dialogRealWorldImportState.result.sourceTitle}"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ConcordatEmerald,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        is DialogRealWorldImportUiState.FetchedWithAiFailure -> {
                                            Text(
                                                text = "Link fetched (${dialogRealWorldImportState.extract.sourceTitle}), but AI review failed: ${dialogRealWorldImportState.aiFailureReason}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AstrolabeGold
                                            )
                                        }

                                        is DialogRealWorldImportUiState.Error -> {
                                            Text(
                                                text = dialogRealWorldImportState.message,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CrimsonRift
                                            )
                                            OutlinedTextField(
                                                value = quickImportExcerpt,
                                                onValueChange = { quickImportExcerpt = it },
                                                label = { Text("Paste Excerpt Fallback") },
                                                minLines = 2,
                                                maxLines = 3,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Node Category Selector (Character Green, Location Blue, etc.)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NodeCategory.entries.forEach { cat ->
                                val cColor = defaultCategoryColor(cat)
                                FilterChip(
                                    selected = quickSpawnCategory == cat,
                                    onClick = { quickSpawnCategory = cat },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(cColor)
                                        )
                                    },
                                    label = { Text(cat.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = cColor.copy(alpha = 0.22f),
                                        selectedLabelColor = cColor
                                    ),
                                    modifier = Modifier.testTag("quick_spawn_cat_${cat.name}")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = quickSpawnTitle,
                                onValueChange = { quickSpawnTitle = it },
                                label = { Text("${quickSpawnCategory.label} Name") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("canvas_quick_node_title_input")
                            )
                            OutlinedTextField(
                                value = quickSpawnSubtitle,
                                onValueChange = { quickSpawnSubtitle = it },
                                label = { Text("Role / Epithet / Domain") },
                                placeholder = { Text(quickSpawnCategory.subtitleHint.take(36)) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("canvas_quick_node_subtitle_input")
                            )
                        }

                        // Vivid Sensory & World-Building Details
                        OutlinedTextField(
                            value = quickSpawnSummary,
                            onValueChange = { quickSpawnSummary = it },
                            label = { Text("Vivid Sensory Lore & Atmosphere (Optional)") },
                            placeholder = { Text("Sight, sound, scent, history, or physical mechanics...") },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("canvas_quick_node_summary_input")
                        )

                        OutlinedTextField(
                            value = quickSpawnTraits,
                            onValueChange = { quickSpawnTraits = it },
                            label = { Text("Distinctive Traits / Laws (Pipe-separated)") },
                            placeholder = { Text(quickSpawnCategory.traitsHint.take(56)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("canvas_quick_node_traits_input")
                        )

                        // Quick Vivid Detail Starter Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Vivid Prompts:",
                                style = MaterialTheme.typography.labelSmall,
                                color = AstrolabeGold
                            )
                            listOf(
                                "Sensory Aura" to "Sight/Sound/Scent: ",
                                "Cultural Custom" to "Ritual & Taboo: ",
                                "Secret / Cost" to "Hidden Tension & Price: "
                            ).forEach { (chipLabel, snippet) ->
                                Surface(
                                    color = DeepTwilightSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, spawnAccent.copy(alpha = 0.45f)),
                                    modifier = Modifier.clickable {
                                        quickSpawnSummary = if (quickSpawnSummary.isBlank()) {
                                            snippet
                                        } else {
                                            "${quickSpawnSummary.trimEnd()} | $snippet"
                                        }
                                    }
                                ) {
                                    Text(
                                        text = "+ $chipLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = spawnAccent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Optional Immediate Connection to an Existing Canvas Node
                        if (nodes.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Link to:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedStarlight
                                )
                                FilterChip(
                                    selected = quickSpawnConnectTargetId == null,
                                    onClick = { quickSpawnConnectTargetId = null },
                                    label = { Text("None") }
                                )
                                nodes.forEach { target ->
                                    val tColor = resolveNodeColor(target, categoryColorOverrides)
                                    FilterChip(
                                        selected = quickSpawnConnectTargetId == target.id,
                                        onClick = { quickSpawnConnectTargetId = target.id },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(tColor)
                                            )
                                        },
                                        label = { Text(target.title.take(18)) }
                                    )
                                }
                            }

                            if (quickSpawnConnectTargetId != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Relation:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedStarlight
                                    )
                                    QUICK_RELATIONSHIP_PRESETS.forEach { preset ->
                                        FilterChip(
                                            selected = quickSpawnRelationPreset == preset,
                                            onClick = { quickSpawnRelationPreset = preset },
                                            label = { Text(preset.label) }
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    pendingSpawnLogicalOffset = null
                                    showQuickLinkImporter = false
                                    onClearImportState()
                                    interactionMode = CanvasInteractionMode.MOVE_INSPECT
                                }
                            ) {
                                Text("Cancel", color = ParchmentWhite)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (quickSpawnTitle.isNotBlank()) {
                                        activeAlgorithm = GraphLayoutAlgorithm.SAVED_CANVAS
                                        onQuickCreateNodeOnCanvas(
                                            quickSpawnCategory.name,
                                            quickSpawnTitle.trim(),
                                            quickSpawnSubtitle.trim(),
                                            quickSpawnSummary.trim(),
                                            quickSpawnTraits.trim(),
                                            spawnLogical.x.roundToInt().toLong(),
                                            spawnLogical.y.roundToInt().toLong(),
                                            quickSpawnConnectTargetId,
                                            quickSpawnRelationPreset.label,
                                            quickSpawnRelationPreset.category.name
                                        )
                                        pendingSpawnLogicalOffset = null
                                        showQuickLinkImporter = false
                                        onClearImportState()
                                        interactionMode = CanvasInteractionMode.MOVE_INSPECT
                                    }
                                },
                                enabled = quickSpawnTitle.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = spawnAccent,
                                    contentColor = ObsidianNight
                                ),
                                modifier = Modifier.testTag("canvas_quick_node_confirm_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Place on Canvas", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 4. Right Zoom & Recenter Controls
        Surface(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(12.dp),
            color = DeepTwilightSurface.copy(alpha = 0.92f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, GlassBorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { zoom = (zoom + 0.15f).coerceAtMost(1.70f) },
                    modifier = Modifier.testTag("canvas_zoom_in_button")
                ) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = ParchmentWhite)
                }
                IconButton(
                    onClick = { zoom = (zoom - 0.15f).coerceAtLeast(0.42f) },
                    modifier = Modifier.testTag("canvas_zoom_out_button")
                ) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = ParchmentWhite)
                }
                IconButton(
                    onClick = {
                        panX = 20f
                        panY = 36f
                        zoom = 0.84f
                    },
                    modifier = Modifier.testTag("canvas_reset_view_button")
                ) {
                    Icon(Icons.Default.CenterFocusStrong, contentDescription = "Reset View", tint = AstrolabeGold)
                }
            }
        }

        // 5. Bottom Selected Node Inspector Dock (with Wiki, JGraphT Path Trace, AI Suggest Links, Node Color Picker & Edit)
        val selectedNode = nodes.firstOrNull { it.id == selectedNodeId }
        if (selectedNode != null) {
            val connectedLinks = links.filter {
                it.sourceNodeId == selectedNode.id || it.targetNodeId == selectedNode.id
            }
            val accent = resolveNodeColor(selectedNode, categoryColorOverrides)
            val resolvedHex = resolveNodeHex(selectedNode, categoryColorOverrides)
            val centralityPct = ((jgraphtSnapshot.pageRankScores[selectedNode.id] ?: 0.25) * 100).roundToInt()

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp)
                    .testTag("selected_node_inspector_card"),
                color = ElevatedCodexCard.copy(alpha = 0.98f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = categoryIcon(selectedNode.nodeType),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = selectedNode.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ParchmentWhite,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${NodeCategory.fromString(selectedNode.nodeType).label} • ${selectedNode.eraTag.ifBlank { "Timeless" }} • Centrality $centralityPct%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                color = MeridianCyan.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .clickable { onOpenWikiArticle(selectedNode) }
                                    .testTag("inspector_open_wiki_button")
                            ) {
                                Text(
                                    text = "Wiki",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MeridianCyan,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                            FilledTonalIconButton(
                                onClick = {
                                    pathStartNodeId = selectedNode.id
                                    pathEndNodeId = null
                                },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = ArcaneViolet.copy(alpha = 0.22f),
                                    contentColor = AstrolabeGold
                                ),
                                modifier = Modifier.testTag("inspector_trace_path_button")
                            ) {
                                Icon(Icons.Default.Route, contentDescription = "Trace Shortest Lore Path")
                            }
                            FilledTonalIconButton(
                                onClick = { onAiSuggestLinksForNode(selectedNode) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = ConcordatEmerald.copy(alpha = 0.18f),
                                    contentColor = ConcordatEmerald
                                ),
                                modifier = Modifier.testTag("inspector_ai_suggest_links_button")
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = "AI Suggest Connections")
                            }
                            FilledTonalIconButton(
                                onClick = { onChatConsistencyForNode(selectedNode) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MeridianCyan.copy(alpha = 0.18f),
                                    contentColor = MeridianCyan
                                ),
                                modifier = Modifier.testTag("inspector_chat_consistency_button")
                            ) {
                                Icon(
                                    Icons.Default.Forum,
                                    contentDescription = "Ask Gemini Consistency Chat about ${selectedNode.title}"
                                )
                            }
                            FilledTonalIconButton(
                                onClick = { onStartLinkFromNode(selectedNode.id) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = ConcordatEmerald.copy(alpha = 0.18f),
                                    contentColor = ConcordatEmerald
                                ),
                                modifier = Modifier.testTag("inspector_start_link_button")
                            ) {
                                Icon(Icons.Default.AddLink, contentDescription = "Connect to another node")
                            }
                            FilledTonalIconButton(
                                onClick = { onEditNode(selectedNode) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = AstrolabeGold.copy(alpha = 0.18f),
                                    contentColor = AstrolabeGold
                                ),
                                modifier = Modifier.testTag("inspector_edit_node_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Lore Node")
                            }
                            FilledTonalIconButton(
                                onClick = { onDeleteNode(selectedNode) },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = CrimsonRift.copy(alpha = 0.18f),
                                    contentColor = CrimsonRift
                                ),
                                modifier = Modifier.testTag("inspector_delete_node_button")
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Lore Node")
                            }
                            IconButton(onClick = { onSelectNode(null) }) {
                                Icon(Icons.Default.Close, contentDescription = "Close Inspector", tint = MutedStarlight)
                            }
                        }
                    }

                    if (selectedNode.summary.isNotBlank()) {
                        Text(
                            text = selectedNode.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedStarlight,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Quick Individual Node Color Assignment Swatches + Expand Vivid Cluster CTA
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = ArcaneViolet.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .clickable { onExpandVividClusterForNode(selectedNode) }
                                .testTag("inspector_expand_vivid_cluster_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoFixHigh,
                                    contentDescription = "Expand Node Into Vivid Cluster",
                                    tint = AstrolabeGold,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "+5 Vivid Nodes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AstrolabeGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Color:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedStarlight
                        )
                        LORE_COLOR_SWATCHES.forEach { swatch ->
                            val isNodeColor = resolvedHex.equals(swatch.hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(if (isNodeColor) 22.dp else 18.dp)
                                    .clip(CircleShape)
                                    .background(swatch.color)
                                    .border(
                                        width = if (isNodeColor) 2.dp else 1.dp,
                                        color = if (isNodeColor) ParchmentWhite else ObsidianNight,
                                        shape = CircleShape
                                    )
                                    .clickable { onUpdateNodeColor(selectedNode, swatch.hex) }
                                    .testTag("inspector_color_swatch_${swatch.hex.removePrefix("#")}")
                            )
                        }
                    }

                    if (connectedLinks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Links (${connectedLinks.size}):",
                                style = MaterialTheme.typography.labelSmall,
                                color = ParchmentWhite
                            )
                            connectedLinks.forEach { link ->
                                val isOutgoing = link.sourceNodeId == selectedNode.id
                                val otherId = if (isOutgoing) link.targetNodeId else link.sourceNodeId
                                val otherTitle = nodes.firstOrNull { it.id == otherId }?.title ?: "Node"
                                val edgeText = if (isOutgoing) {
                                    "${link.relationLabel} → $otherTitle"
                                } else {
                                    "$otherTitle → ${link.relationLabel}"
                                }
                                Surface(
                                    color = linkCategoryColor(link.relationType).copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, linkCategoryColor(link.relationType).copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .clickable { onEditLink(link) }
                                        .testTag("inspector_edit_link_${link.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit line label",
                                            tint = linkCategoryColor(link.relationType),
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = edgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ParchmentWhite,
                                            maxLines = 1
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove link",
                                            tint = MutedStarlight,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { onDeleteLink(link.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
