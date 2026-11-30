package io.summerwarrior.loreweaver.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class LoreColorSwatch(
    val hex: String,
    val label: String,
    val color: Color
)

val LORE_COLOR_SWATCHES: List<LoreColorSwatch> = listOf(
    LoreColorSwatch("#34D399", "Emerald Green", ConcordatEmerald),
    LoreColorSwatch("#38BDF8", "Meridian Blue", MeridianCyan),
    LoreColorSwatch("#EF4444", "Plot Red", Color(0xFFEF4444)),
    LoreColorSwatch("#F5C451", "Astrolabe Gold", AstrolabeGold),
    LoreColorSwatch("#A855F7", "Arcane Violet", ArcaneViolet),
    LoreColorSwatch("#3B82F6", "Royal Blue", Color(0xFF3B82F6)),
    LoreColorSwatch("#FB7185", "Crimson Rose", CrimsonRift),
    LoreColorSwatch("#2DD4BF", "Cosmic Teal", Color(0xFF2DD4BF)),
    LoreColorSwatch("#A3E635", "Biolume Lime", Color(0xFFA3E635)),
    LoreColorSwatch("#FB923C", "Terracotta Amber", Color(0xFFFB923C)),
    LoreColorSwatch("#818CF8", "Astral Indigo", Color(0xFF818CF8)),
    LoreColorSwatch("#E879F9", "Mythic Orchid", Color(0xFFE879F9)),
    LoreColorSwatch("#4ADE80", "Sylvan Sage", Color(0xFF4ADE80)),
    LoreColorSwatch("#FBBF24", "Guild Ochre", Color(0xFFFBBF24))
)

data class LoreColorSchemePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val palette: Map<NodeCategory, String>
)

val LORE_COLOR_SCHEME_PRESETS: List<LoreColorSchemePreset> = listOf(
    LoreColorSchemePreset(
        id = "classic_rgb",
        title = "Classic Lore",
        subtitle = "Green Characters • Blue Locations • Red Plot",
        palette = mapOf(
            NodeCategory.CHARACTER to "#34D399",
            NodeCategory.LOCATION to "#38BDF8",
            NodeCategory.TIMELINE_EVENT to "#EF4444",
            NodeCategory.FACTION to "#F5C451",
            NodeCategory.ARTIFACT to "#A855F7",
            NodeCategory.UNIVERSAL_LAW to "#2DD4BF",
            NodeCategory.SPECIES to "#A3E635",
            NodeCategory.CULTURE to "#FB923C",
            NodeCategory.MAGIC_SYSTEM to "#818CF8",
            NodeCategory.MYTH_RELIGION to "#E879F9",
            NodeCategory.ECOSYSTEM to "#4ADE80",
            NodeCategory.ECONOMY_RESOURCE to "#FBBF24"
        )
    ),
    LoreColorSchemePreset(
        id = "astral_neon",
        title = "Astral Neon",
        subtitle = "Lime Characters • Indigo Locations • Rose Plot",
        palette = mapOf(
            NodeCategory.CHARACTER to "#A3E635",
            NodeCategory.LOCATION to "#818CF8",
            NodeCategory.TIMELINE_EVENT to "#FB7185",
            NodeCategory.FACTION to "#2DD4BF",
            NodeCategory.ARTIFACT to "#E879F9",
            NodeCategory.UNIVERSAL_LAW to "#38BDF8",
            NodeCategory.SPECIES to "#34D399",
            NodeCategory.CULTURE to "#FBBF24",
            NodeCategory.MAGIC_SYSTEM to "#A855F7",
            NodeCategory.MYTH_RELIGION to "#FB923C",
            NodeCategory.ECOSYSTEM to "#4ADE80",
            NodeCategory.ECONOMY_RESOURCE to "#F5C451"
        )
    ),
    LoreColorSchemePreset(
        id = "warm_chronicle",
        title = "Warm Chronicle",
        subtitle = "Gold Characters • Teal Locations • Crimson Plot",
        palette = mapOf(
            NodeCategory.CHARACTER to "#F5C451",
            NodeCategory.LOCATION to "#2DD4BF",
            NodeCategory.TIMELINE_EVENT to "#EF4444",
            NodeCategory.FACTION to "#FB923C",
            NodeCategory.ARTIFACT to "#E879F9",
            NodeCategory.UNIVERSAL_LAW to "#3B82F6",
            NodeCategory.SPECIES to "#4ADE80",
            NodeCategory.CULTURE to "#FBBF24",
            NodeCategory.MAGIC_SYSTEM to "#A855F7",
            NodeCategory.MYTH_RELIGION to "#FB7185",
            NodeCategory.ECOSYSTEM to "#34D399",
            NodeCategory.ECONOMY_RESOURCE to "#A3E635"
        )
    )
)

fun parseHexColor(hex: String, fallback: Color = ConcordatEmerald): Color {
    return try {
        val cleaned = hex.trim().removePrefix("#")
        val longVal = cleaned.toLong(16)
        if (cleaned.length == 6) {
            Color(0xFF000000 or longVal)
        } else {
            Color(longVal)
        }
    } catch (e: Exception) {
        fallback
    }
}

fun defaultCategoryColor(category: NodeCategory): Color = when (category) {
    NodeCategory.CHARACTER -> ConcordatEmerald      // Green for Characters (#34D399)
    NodeCategory.LOCATION -> MeridianCyan           // Blue for Locations (#38BDF8)
    NodeCategory.TIMELINE_EVENT -> Color(0xFFEF4444) // Red for Plot Points / Events (#EF4444)
    NodeCategory.FACTION -> AstrolabeGold           // Gold for Factions (#F5C451)
    NodeCategory.ARTIFACT -> ArcaneViolet           // Violet for Artifacts (#A855F7)
    NodeCategory.UNIVERSAL_LAW -> Color(0xFF2DD4BF) // Cosmic Teal (#2DD4BF)
    NodeCategory.SPECIES -> Color(0xFFA3E635)       // Biolume Lime (#A3E635)
    NodeCategory.CULTURE -> Color(0xFFFB923C)       // Terracotta Amber (#FB923C)
    NodeCategory.MAGIC_SYSTEM -> Color(0xFF818CF8)  // Astral Indigo (#818CF8)
    NodeCategory.MYTH_RELIGION -> Color(0xFFE879F9) // Mythic Orchid (#E879F9)
    NodeCategory.ECOSYSTEM -> Color(0xFF4ADE80)     // Sylvan Sage (#4ADE80)
    NodeCategory.ECONOMY_RESOURCE -> Color(0xFFFBBF24) // Guild Ochre (#FBBF24)
}

fun categoryHex(
    nodeType: String,
    categoryColorOverrides: Map<NodeCategory, String> = emptyMap()
): String {
    val category = NodeCategory.fromString(nodeType)
    return categoryColorOverrides[category]?.takeIf { it.isNotBlank() } ?: category.defaultHex
}

fun categoryColor(
    nodeType: String,
    categoryColorOverrides: Map<NodeCategory, String> = emptyMap()
): Color {
    val category = NodeCategory.fromString(nodeType)
    val overrideHex = categoryColorOverrides[category]
    val fallback = defaultCategoryColor(category)
    return if (!overrideHex.isNullOrBlank()) {
        parseHexColor(overrideHex, fallback)
    } else {
        fallback
    }
}

/**
 * Resolves the distinct visual color for a [LoreNode] on the graph visualization:
 * 1. Uses any active category-level color override from [categoryColorOverrides],
 * 2. Otherwise uses the node's custom [LoreNode.colorHex] (migrating pre-existing legacy default hexes
 *    so Characters immediately render in Green and Factions in Gold unless custom-assigned),
 * 3. Falls back to [defaultCategoryColor].
 */
fun resolveNodeColor(
    node: LoreNode,
    categoryColorOverrides: Map<NodeCategory, String> = emptyMap()
): Color {
    val category = node.category
    val fallback = categoryColor(node.nodeType, categoryColorOverrides)
    val overrideHex = categoryColorOverrides[category]
    if (!overrideHex.isNullOrBlank()) {
        return parseHexColor(overrideHex, fallback)
    }
    val rawHex = node.colorHex.trim()
    val isLegacySeedDefault =
        (category == NodeCategory.CHARACTER && rawHex.equals("#F5C451", ignoreCase = true)) ||
            (category == NodeCategory.FACTION && rawHex.equals("#34D399", ignoreCase = true))
    return if (rawHex.isNotBlank() && !isLegacySeedDefault) {
        parseHexColor(rawHex, fallback)
    } else {
        fallback
    }
}

fun resolveNodeHex(
    node: LoreNode,
    categoryColorOverrides: Map<NodeCategory, String> = emptyMap()
): String {
    val category = node.category
    val overrideHex = categoryColorOverrides[category]
    if (!overrideHex.isNullOrBlank()) return overrideHex
    val rawHex = node.colorHex.trim()
    val isLegacySeedDefault =
        (category == NodeCategory.CHARACTER && rawHex.equals("#F5C451", ignoreCase = true)) ||
            (category == NodeCategory.FACTION && rawHex.equals("#34D399", ignoreCase = true))
    return if (rawHex.isNotBlank() && !isLegacySeedDefault) rawHex else category.defaultHex
}

fun categoryIcon(nodeType: String): ImageVector = when (NodeCategory.fromString(nodeType)) {
    NodeCategory.CHARACTER -> Icons.Default.Person
    NodeCategory.LOCATION -> Icons.Default.Place
    NodeCategory.TIMELINE_EVENT -> Icons.Default.Event
    NodeCategory.FACTION -> Icons.Default.Groups
    NodeCategory.ARTIFACT -> Icons.Default.AutoAwesome
    NodeCategory.UNIVERSAL_LAW -> Icons.Default.Science
    NodeCategory.SPECIES -> Icons.Default.Biotech
    NodeCategory.CULTURE -> Icons.Default.Diversity3
    NodeCategory.MAGIC_SYSTEM -> Icons.Default.AutoFixHigh
    NodeCategory.MYTH_RELIGION -> Icons.Default.AutoStories
    NodeCategory.ECOSYSTEM -> Icons.Default.Park
    NodeCategory.ECONOMY_RESOURCE -> Icons.Default.Diamond
}

fun linkCategoryColor(relationType: String): Color = when (LinkCategory.fromString(relationType)) {
    LinkCategory.ALLIANCE -> ConcordatEmerald
    LinkCategory.CONFLICT -> CrimsonRift
    LinkCategory.CAUSAL_TIMELINE -> ArcaneViolet
    LinkCategory.GEOGRAPHIC -> MeridianCyan
    LinkCategory.KINSHIP -> AstrolabeGold
    LinkCategory.LORE_BINDING -> Color(0xFFEC4899)
    LinkCategory.COSMIC_LAW -> Color(0xFF2DD4BF)
    LinkCategory.ECOLOGICAL -> Color(0xFF4ADE80)
    LinkCategory.CULTURAL_TRADITION -> Color(0xFFFB923C)
    LinkCategory.ECONOMIC_TRADE -> Color(0xFFFBBF24)
    LinkCategory.MAGIC_TECH_SOURCE -> Color(0xFF818CF8)
}

@Composable
fun InteractiveNodeGraphCanvas(
    nodes: List<LoreNode>,
    links: List<LoreLink>,
    selectedNodeId: String?,
    linkingSourceNodeId: String?,
    onSelectNode: (String?) -> Unit,
    onNodeDragged: (String, Long, Long) -> Unit,
    onStartLinkFromNode: (String?) -> Unit,
    onCompleteLinkToNode: (String, String) -> Unit,
    onEditNode: (LoreNode) -> Unit,
    onDeleteNode: (LoreNode) -> Unit,
    onDeleteLink: (String) -> Unit,
    onOpenWikiArticle: (LoreNode) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val textMeasurer: TextMeasurer = rememberTextMeasurer()

    var panX by remember { mutableFloatStateOf(20f) }
    var panY by remember { mutableFloatStateOf(20f) }
    var zoom by remember { mutableFloatStateOf(0.88f) }

    // Live local drag offsets so dragging feels 60fps responsive before Firestore commit
    val localNodePos = remember { mutableStateMapOf<String, Offset>() }

    LaunchedEffect(nodes) {
        nodes.forEach { n ->
            if (!localNodePos.containsKey(n.id)) {
                localNodePos[n.id] = Offset(n.canvasX.toFloat(), n.canvasY.toFloat())
            }
        }
    }

    val nodeCardWidthDp = 176.dp
    val nodeCardHeightDp = 96.dp
    val cardW = with(density) { nodeCardWidthDp.toPx() }
    val cardH = with(density) { nodeCardHeightDp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .testTag("interactive_node_canvas")
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    zoom = (zoom * gestureZoom).coerceIn(0.45f, 1.65f)
                    panX = (panX + pan.x).coerceIn(-1600f, 1600f)
                    panY = (panY + pan.y).coerceIn(-1600f, 1600f)
                }
            }
    ) {
        // Background Celestial Grid & Bezier Connection Edges
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridStep = 56.dp.toPx() * zoom
            if (gridStep > 16f) {
                val startX = (panX % gridStep)
                val startY = (panY % gridStep)
                var x = startX
                while (x < size.width) {
                    var y = startY
                    while (y < size.height) {
                        drawCircle(
                            color = GlassBorderSubtle.copy(alpha = 0.55f),
                            radius = 1.6f,
                            center = Offset(x, y)
                        )
                        y += gridStep
                    }
                    x += gridStep
                }
            }

            // Draw bezier connection curves between nodes
            links.forEach { link ->
                val srcLogical = localNodePos[link.sourceNodeId]
                    ?: nodes.firstOrNull { it.id == link.sourceNodeId }?.let { Offset(it.canvasX.toFloat(), it.canvasY.toFloat()) }
                val dstLogical = localNodePos[link.targetNodeId]
                    ?: nodes.firstOrNull { it.id == link.targetNodeId }?.let { Offset(it.canvasX.toFloat(), it.canvasY.toFloat()) }

                if (srcLogical != null && dstLogical != null) {
                    val srcCenter = Offset(
                        x = panX + (srcLogical.x * zoom) + (cardW * zoom * 0.5f),
                        y = panY + (srcLogical.y * zoom) + (cardH * zoom * 0.5f)
                    )
                    val dstCenter = Offset(
                        x = panX + (dstLogical.x * zoom) + (cardW * zoom * 0.5f),
                        y = panY + (dstLogical.y * zoom) + (cardH * zoom * 0.5f)
                    )

                    val isHighlighted = selectedNodeId == link.sourceNodeId || selectedNodeId == link.targetNodeId
                    val edgeColor = linkCategoryColor(link.relationType)

                    val dx = dstCenter.x - srcCenter.x
                    val dy = dstCenter.y - srcCenter.y
                    val control1 = Offset(srcCenter.x + dx * 0.35f, srcCenter.y)
                    val control2 = Offset(dstCenter.x - dx * 0.35f, dstCenter.y)

                    val path = Path().apply {
                        moveTo(srcCenter.x, srcCenter.y)
                        cubicTo(
                            control1.x, control1.y,
                            control2.x, control2.y,
                            dstCenter.x, dstCenter.y
                        )
                    }

                    // Soft outer glow when active
                    if (isHighlighted) {
                        drawPath(
                            path = path,
                            color = edgeColor.copy(alpha = 0.28f),
                            style = Stroke(width = 8.dp.toPx() * zoom, cap = StrokeCap.Round)
                        )
                    }

                    drawPath(
                        path = path,
                        color = edgeColor.copy(alpha = if (isHighlighted) 0.95f else 0.65f),
                        style = Stroke(
                            width = (if (isHighlighted) 3.dp else 2.dp).toPx() * zoom,
                            cap = StrokeCap.Round,
                            pathEffect = if (link.relationType == LinkCategory.CAUSAL_TIMELINE.name) {
                                PathEffect.dashPathEffect(floatArrayOf(16f, 10f), 0f)
                            } else null
                        )
                    )

                    // Directional chevron at midpoint
                    val midX = (srcCenter.x + dstCenter.x) * 0.5f
                    val midY = (srcCenter.y + dstCenter.y) * 0.5f
                    val angle = atan2(dy, dx)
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

                    // Edge label badge at midpoint
                    if (zoom >= 0.65f && link.relationLabel.isNotBlank()) {
                        val labelLayout = textMeasurer.measure(
                            text = link.relationLabel.take(22),
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = (10f * zoom).coerceIn(8f, 13f).sp,
                                fontWeight = FontWeight.Medium,
                                color = ParchmentWhite
                            )
                        )
                        val padH = 6.dp.toPx() * zoom
                        val padV = 3.dp.toPx() * zoom
                        val rectLeft = midX - (labelLayout.size.width * 0.5f) - padH
                        val rectTop = midY - (labelLayout.size.height * 0.5f) - padV - (10.dp.toPx() * zoom)
                        drawRoundRect(
                            color = ObsidianNight.copy(alpha = 0.9f),
                            topLeft = Offset(rectLeft, rectTop),
                            size = androidx.compose.ui.geometry.Size(
                                labelLayout.size.width + padH * 2,
                                labelLayout.size.height + padV * 2
                            ),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
                        )
                        drawRoundRect(
                            color = edgeColor.copy(alpha = 0.7f),
                            topLeft = Offset(rectLeft, rectTop),
                            size = androidx.compose.ui.geometry.Size(
                                labelLayout.size.width + padH * 2,
                                labelLayout.size.height + padV * 2
                            ),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f),
                            style = Stroke(width = 1.dp.toPx())
                        )
                        drawText(
                            textLayoutResult = labelLayout,
                            topLeft = Offset(rectLeft + padH, rectTop + padV)
                        )
                    }
                }
            }
        }

        // Draggable Interactive Node Cards
        nodes.forEach { node ->
            val currentLogical = localNodePos[node.id] ?: Offset(node.canvasX.toFloat(), node.canvasY.toFloat())
            val screenX = panX + (currentLogical.x * zoom)
            val screenY = panY + (currentLogical.y * zoom)

            val isSelected = selectedNodeId == node.id
            val isLinkingSource = linkingSourceNodeId == node.id
            val accent = categoryColor(node.nodeType)

            Surface(
                modifier = Modifier
                    .offset { IntOffset(screenX.roundToInt(), screenY.roundToInt()) }
                    .width(nodeCardWidthDp * zoom)
                    .height(nodeCardHeightDp * zoom)
                    .testTag("canvas_node_${node.id}")
                    .pointerInput(node.id, zoom) {
                        detectDragGestures(
                            onDragEnd = {
                                val finalPos = localNodePos[node.id] ?: Offset(node.canvasX.toFloat(), node.canvasY.toFloat())
                                onNodeDragged(
                                    node.id,
                                    finalPos.x.roundToInt().toLong(),
                                    finalPos.y.roundToInt().toLong()
                                )
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val old = localNodePos[node.id] ?: Offset(node.canvasX.toFloat(), node.canvasY.toFloat())
                                localNodePos[node.id] = Offset(
                                    x = (old.x + dragAmount.x / zoom).coerceIn(-4000f, 4000f),
                                    y = (old.y + dragAmount.y / zoom).coerceIn(-4000f, 4000f)
                                )
                            }
                        )
                    }
                    .clickable {
                        if (linkingSourceNodeId != null && linkingSourceNodeId != node.id) {
                            onCompleteLinkToNode(linkingSourceNodeId, node.id)
                        } else {
                            onSelectNode(if (isSelected) null else node.id)
                        }
                    },
                shape = RoundedCornerShape((16 * zoom).coerceAtLeast(10f).dp),
                color = if (isSelected) ElevatedCodexCard else DeepTwilightSurface.copy(alpha = 0.95f),
                tonalElevation = if (isSelected) 10.dp else 4.dp,
                shadowElevation = if (isSelected) 12.dp else 6.dp,
                border = BorderStroke(
                    width = if (isSelected || isLinkingSource) 2.dp else 1.dp,
                    color = when {
                        isLinkingSource -> ConcordatEmerald
                        isSelected -> accent
                        else -> accent.copy(alpha = 0.42f)
                    }
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding((10 * zoom).coerceAtLeast(6f).dp),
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
                                    .background(accent.copy(alpha = 0.2f)),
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
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (node.eraTag.isNotBlank() && zoom >= 0.75f) {
                            Text(
                                text = node.eraTag.take(10),
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedStarlight,
                                maxLines = 1
                            )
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
                        if (node.subtitle.isNotBlank()) {
                            Text(
                                text = node.subtitle,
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

        // Top-Left Legend & Active Link Mode Pill
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = DeepTwilightSurface.copy(alpha = 0.9f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GlassBorderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot("Character", AstrolabeGold)
                    LegendDot("Location", MeridianCyan)
                    LegendDot("Timeline", ArcaneViolet)
                    LegendDot("Faction", ConcordatEmerald)
                }
            }

            if (linkingSourceNodeId != null) {
                val srcNode = nodes.firstOrNull { it.id == linkingSourceNodeId }
                Surface(
                    color = ConcordatEmerald.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ConcordatEmerald)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddLink,
                            contentDescription = null,
                            tint = ConcordatEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Linking from \"${srcNode?.title ?: "Node"}\" — Tap target node",
                            style = MaterialTheme.typography.labelMedium,
                            color = ParchmentWhite
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = { onStartLinkFromNode(null) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cancel Link Mode",
                                tint = ParchmentWhite,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        // Top-Right Zoom & Recenter Controls
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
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
                    onClick = { zoom = (zoom + 0.15f).coerceAtMost(1.65f) },
                    modifier = Modifier.testTag("canvas_zoom_in_button")
                ) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = ParchmentWhite)
                }
                IconButton(
                    onClick = { zoom = (zoom - 0.15f).coerceAtLeast(0.45f) },
                    modifier = Modifier.testTag("canvas_zoom_out_button")
                ) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = ParchmentWhite)
                }
                IconButton(
                    onClick = {
                        panX = 20f
                        panY = 20f
                        zoom = 0.88f
                    },
                    modifier = Modifier.testTag("canvas_reset_view_button")
                ) {
                    Icon(Icons.Default.CenterFocusStrong, contentDescription = "Reset View", tint = AstrolabeGold)
                }
            }
        }

        // Bottom Selected Node Inspector Dock
        val selectedNode = nodes.firstOrNull { it.id == selectedNodeId }
        if (selectedNode != null) {
            val connectedLinks = links.filter {
                it.sourceNodeId == selectedNode.id || it.targetNodeId == selectedNode.id
            }
            val accent = categoryColor(selectedNode.nodeType)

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
                                    text = "${NodeCategory.fromString(selectedNode.nodeType).label} • ${selectedNode.eraTag.ifBlank { "Timeless" }} • ${selectedNode.status}",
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
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (selectedNode.traits.isNotBlank()) {
                        Text(
                            text = "Canon Traits: ${selectedNode.traits}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstrolabeGold
                        )
                    }

                    if (connectedLinks.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Links (${connectedLinks.size}):",
                                style = MaterialTheme.typography.labelSmall,
                                color = ParchmentWhite
                            )
                            connectedLinks.take(2).forEach { link ->
                                val otherId = if (link.sourceNodeId == selectedNode.id) link.targetNodeId else link.sourceNodeId
                                val otherTitle = nodes.firstOrNull { it.id == otherId }?.title ?: "Node"
                                Surface(
                                    color = linkCategoryColor(link.relationType).copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, linkCategoryColor(link.relationType).copy(alpha = 0.5f)),
                                    modifier = Modifier.clickable { onDeleteLink(link.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${link.relationLabel} → $otherTitle",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ParchmentWhite,
                                            maxLines = 1
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove link",
                                            tint = MutedStarlight,
                                            modifier = Modifier.size(12.dp)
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

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MutedStarlight
        )
    }
}
