package io.summerwarrior.loreweaver.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.summerwarrior.loreweaver.data.export.WorldBibleExporter
import io.summerwarrior.loreweaver.data.media.AndroidLocalMediaVault
import io.summerwarrior.loreweaver.data.model.LinkCategory
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreMediaRef
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.model.NodeCategory
import io.summerwarrior.loreweaver.ui.theme.ArcaneViolet
import io.summerwarrior.loreweaver.ui.theme.AstrolabeGold
import io.summerwarrior.loreweaver.ui.theme.ConcordatEmerald
import io.summerwarrior.loreweaver.ui.theme.DeepTwilightSurface
import io.summerwarrior.loreweaver.ui.theme.ElevatedCodexCard
import io.summerwarrior.loreweaver.ui.theme.GlassBorderSubtle
import io.summerwarrior.loreweaver.ui.theme.MeridianCyan
import io.summerwarrior.loreweaver.ui.theme.MutedStarlight
import io.summerwarrior.loreweaver.ui.theme.ObsidianNight
import io.summerwarrior.loreweaver.ui.theme.ParchmentWhite

private data class ResolvedConnectionItem(
    val link: LoreLink,
    val otherNode: LoreNode?,
    val isOutgoing: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun D3NodeMetadataSidePanel(
    selectedNode: LoreNode,
    allNodes: List<LoreNode>,
    allLinks: List<LoreLink>,
    categoryColorOverrides: Map<NodeCategory, String>,
    onClose: () -> Unit,
    onCollapseToGraph: () -> Unit,
    onSelectConnectedNode: (String) -> Unit,
    onStartLinkFromNode: (String) -> Unit,
    onEditNode: (LoreNode) -> Unit,
    onEditLink: (LoreLink) -> Unit,
    onOpenWikiArticle: (LoreNode) -> Unit,
    onChatConsistencyForNode: (LoreNode) -> Unit,
    onAssignCategoryColor: (NodeCategory, String) -> Unit,
    onOpenColorStudio: (NodeCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val nodeById = remember(allNodes) { allNodes.associateBy { it.id } }
    val accent = resolveNodeColor(selectedNode, categoryColorOverrides)
    val activeTypeHex = categoryHex(selectedNode.nodeType, categoryColorOverrides)
    val category = selectedNode.category

    val outgoingConnections = remember(selectedNode.id, allLinks, nodeById) {
        allLinks
            .filter { it.sourceNodeId == selectedNode.id }
            .map { link ->
                ResolvedConnectionItem(
                    link = link,
                    otherNode = nodeById[link.targetNodeId],
                    isOutgoing = true
                )
            }
    }

    val incomingConnections = remember(selectedNode.id, allLinks, nodeById) {
        allLinks
            .filter { it.targetNodeId == selectedNode.id && it.sourceNodeId != selectedNode.id }
            .map { link ->
                ResolvedConnectionItem(
                    link = link,
                    otherNode = nodeById[link.sourceNodeId],
                    isOutgoing = false
                )
            }
    }

    val totalConnections = outgoingConnections.size + incomingConnections.size
    val traitsList = remember(selectedNode.traits) { selectedNode.parsedTraitsList }
    val visualTraitsList = remember(selectedNode.visualTraits, selectedNode.traits, selectedNode.nodeType) {
        WorldBibleExporter.extractVisualTraits(selectedNode)
    }
    val speciesClassification = remember(selectedNode.speciesCode) {
        selectedNode.parsedSpeciesClassification
    }
    val mediaRefs = remember(selectedNode.mediaRefs) {
        selectedNode.parsedMediaRefs
    }
    val context = LocalContext.current
    val mediaVault = remember(context) { AndroidLocalMediaVault(context) }
    var zoomedMediaRef by remember(selectedNode.id) { mutableStateOf<LoreMediaRef?>(null) }

    Surface(
        color = DeepTwilightSurface.copy(alpha = 0.98f),
        shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp),
        border = BorderStroke(1.4.dp, accent.copy(alpha = 0.72f)),
        tonalElevation = 12.dp,
        shadowElevation = 16.dp,
        modifier = modifier
            .fillMaxHeight()
            .testTag("d3_node_metadata_side_panel")
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            // 1. Pinned Header Banner
            Surface(
                color = ElevatedCodexCard,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.22f))
                                    .border(1.8.dp, accent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = categoryIcon(selectedNode.nodeType),
                                    contentDescription = category.label,
                                    tint = accent,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = nodeCategoryShapeSymbol(category),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent
                                    )
                                    Text(
                                        text = category.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = selectedNode.title.ifBlank { "Untitled Node" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ParchmentWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (selectedNode.subtitle.isNotBlank()) {
                                    Text(
                                        text = selectedNode.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedStarlight,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onCollapseToGraph,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("d3_side_panel_collapse_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Minimize Side Panel to Peek Graph",
                                    tint = MutedStarlight,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("d3_side_panel_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close Node Metadata Side Panel",
                                    tint = ParchmentWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Metadata Badges Strip (Status, Era, World, Connection Count)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MetadataPillBadge(
                            icon = Icons.Default.Verified,
                            text = selectedNode.status.ifBlank { "Canon" },
                            tint = ConcordatEmerald
                        )
                        if (selectedNode.eraTag.isNotBlank()) {
                            MetadataPillBadge(
                                icon = Icons.Default.Schedule,
                                text = selectedNode.eraTag,
                                tint = AstrolabeGold
                            )
                        }
                        if (selectedNode.worldName.isNotBlank()) {
                            MetadataPillBadge(
                                icon = Icons.Default.Public,
                                text = selectedNode.worldName,
                                tint = MeridianCyan
                            )
                        }
                        MetadataPillBadge(
                            icon = Icons.Default.Hub,
                            text = "$totalConnections ${if (totalConnections == 1) "Link" else "Links"}",
                            tint = accent
                        )
                        if (speciesClassification != null) {
                            MetadataPillBadge(
                                icon = Icons.Default.Pets,
                                text = speciesClassification.displayBadge(),
                                tint = ArcaneViolet
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = accent.copy(alpha = 0.28f))

            // 2. Scrollable Body: Actions, Type Color, Full Description, Traits, Linked Connections
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Quick Actions Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SidePanelActionChip(
                        label = "Connect",
                        icon = Icons.Default.AddLink,
                        tint = ConcordatEmerald,
                        testTag = "d3_node_connect_action",
                        onClick = { onStartLinkFromNode(selectedNode.id) }
                    )
                    SidePanelActionChip(
                        label = "Edit",
                        icon = Icons.Default.Edit,
                        tint = AstrolabeGold,
                        testTag = "d3_node_edit_action",
                        onClick = { onEditNode(selectedNode) }
                    )
                    SidePanelActionChip(
                        label = "Wiki",
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        tint = MeridianCyan,
                        testTag = "d3_node_wiki_action",
                        onClick = { onOpenWikiArticle(selectedNode) }
                    )
                    SidePanelActionChip(
                        label = "AI Chat",
                        icon = Icons.Default.Forum,
                        tint = ArcaneViolet,
                        testTag = "d3_node_ai_chat_action",
                        onClick = { onChatConsistencyForNode(selectedNode) }
                    )
                }

                // Quick Node-Type Color Bar
                Surface(
                    color = ElevatedCodexCard.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GlassBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${category.label} Color",
                                style = MaterialTheme.typography.labelMedium,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.SemiBold
                            )
                            Surface(
                                color = accent.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenColorStudio(category) }
                                    .testTag("d3_node_type_color_action")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Palette,
                                        contentDescription = "Open Full Color Studio",
                                        tint = accent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "All Colors",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LORE_COLOR_SWATCHES.take(10).forEach { swatch ->
                                val isCurrent = activeTypeHex.equals(swatch.hex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(if (isCurrent) 24.dp else 20.dp)
                                        .clip(CircleShape)
                                        .background(swatch.color)
                                        .border(
                                            width = if (isCurrent) 2.2.dp else 1.dp,
                                            color = if (isCurrent) ParchmentWhite else ObsidianNight,
                                            shape = CircleShape
                                        )
                                        .clickable { onAssignCategoryColor(category, swatch.hex) }
                                        .testTag("d3_inspector_swatch_${swatch.hex.removePrefix("#")}")
                                )
                            }
                        }
                    }
                }

                // Full Description / Lore Overview
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "FULL DESCRIPTION",
                        style = MaterialTheme.typography.labelSmall,
                        color = AstrolabeGold,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp
                    )
                    Surface(
                        color = ElevatedCodexCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, GlassBorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("d3_side_panel_full_description")
                    ) {
                        if (selectedNode.summary.isNotBlank()) {
                            Text(
                                text = selectedNode.summary.trim(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentWhite,
                                lineHeight = 22.sp,
                                modifier = Modifier.padding(14.dp)
                            )
                        } else {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No description recorded yet for ${selectedNode.title}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedStarlight,
                                    fontStyle = FontStyle.Italic
                                )
                                Text(
                                    text = "Tap Edit to add backstory, sensory details, or plot notes.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AstrolabeGold
                                )
                            }
                        }
                    }
                }

                // Textbook Image Plates (Local Media Vault)
                if (mediaRefs.isNotEmpty()) {
                    LoreMediaPlateGallery(
                        mediaRefs = mediaRefs,
                        mediaVault = mediaVault,
                        onZoomPlate = { zoomedMediaRef = it }
                    )
                }

                // Dedicated Visual Traits (Appearance / PixelForge)
                if (visualTraitsList.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (selectedNode.visualTraits.isNotBlank()) {
                                "VISUAL TRAITS (APPEARANCE)"
                            } else {
                                "VISUAL TRAITS (DERIVED)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = ConcordatEmerald,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        )
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("d3_side_panel_visual_traits_list"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            visualTraitsList.forEach { visualTrait ->
                                Surface(
                                    color = ConcordatEmerald.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ConcordatEmerald.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = visualTrait,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ParchmentWhite,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Traits & Key Attributes
                if (traitsList.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "TRAITS & ATTRIBUTES",
                            style = MaterialTheme.typography.labelSmall,
                            color = MeridianCyan,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        )
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("d3_side_panel_traits_list"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            traitsList.forEach { trait ->
                                Surface(
                                    color = accent.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = trait,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ParchmentWhite,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Linked Connections Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("d3_side_panel_connections_section"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LINKED CONNECTIONS ($totalConnections)",
                            style = MaterialTheme.typography.labelSmall,
                            color = ConcordatEmerald,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        )
                        Surface(
                            color = ConcordatEmerald.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, ConcordatEmerald.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onStartLinkFromNode(selectedNode.id) }
                                .testTag("d3_side_panel_add_connection_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddLink,
                                    contentDescription = "Add New Connection",
                                    tint = ConcordatEmerald,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Add Link",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ConcordatEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (totalConnections == 0) {
                        Surface(
                            color = ElevatedCodexCard,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, GlassBorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "No linked connections yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ParchmentWhite,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Connect this node to characters, locations, or plot events to map how they relate across your story.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedStarlight
                                )
                                Button(
                                    onClick = { onStartLinkFromNode(selectedNode.id) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ConcordatEmerald,
                                        contentColor = ObsidianNight
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddLink,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Connect to Another Node", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        if (outgoingConnections.isNotEmpty()) {
                            Text(
                                text = "Outgoing (${outgoingConnections.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedStarlight,
                                fontWeight = FontWeight.SemiBold
                            )
                            outgoingConnections.forEach { item ->
                                ConnectionMetadataCard(
                                    item = item,
                                    categoryColorOverrides = categoryColorOverrides,
                                    onSelectNode = onSelectConnectedNode,
                                    onEditLink = onEditLink
                                )
                            }
                        }

                        if (incomingConnections.isNotEmpty()) {
                            Text(
                                text = "Incoming (${incomingConnections.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedStarlight,
                                fontWeight = FontWeight.SemiBold
                            )
                            incomingConnections.forEach { item ->
                                ConnectionMetadataCard(
                                    item = item,
                                    categoryColorOverrides = categoryColorOverrides,
                                    onSelectNode = onSelectConnectedNode,
                                    onEditLink = onEditLink
                                )
                            }
                        }
                    }
                }

                // Clear bottom-end FABs comfortably when scrolled to the bottom
                Spacer(modifier = Modifier.height(84.dp))
            }
        }
    }

    val activeZoomPlate = zoomedMediaRef
    if (activeZoomPlate != null) {
        LoreMediaZoomLightboxDialog(
            mediaRef = activeZoomPlate,
            mediaVault = mediaVault,
            onDismiss = { zoomedMediaRef = null }
        )
    }
}

@Composable
private fun MetadataPillBadge(
    icon: ImageVector,
    text: String,
    tint: Color
) {
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.42f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = ParchmentWhite,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SidePanelActionChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = tint.copy(alpha = 0.16f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.58f)),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ParchmentWhite,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ConnectionMetadataCard(
    item: ResolvedConnectionItem,
    categoryColorOverrides: Map<NodeCategory, String>,
    onSelectNode: (String) -> Unit,
    onEditLink: (LoreLink) -> Unit
) {
    val linkColor = linkCategoryColor(item.link.relationType)
    val linkCategory = LinkCategory.fromString(item.link.relationType)
    val otherNode = item.otherNode
    val otherColor = if (otherNode != null) {
        resolveNodeColor(otherNode, categoryColorOverrides)
    } else {
        MutedStarlight
    }
    val relationText = item.link.relationLabel.ifBlank { linkCategory.label }

    Surface(
        color = ElevatedCodexCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, linkColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = otherNode != null) {
                if (otherNode != null) onSelectNode(otherNode.id)
            }
            .testTag("d3_connection_card_${item.link.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Row: Direction + Relationship Label Pill + Edit Link Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = linkColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, linkColor.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (item.isOutgoing) {
                                    Icons.AutoMirrored.Filled.ArrowForward
                                } else {
                                    Icons.AutoMirrored.Filled.ArrowBack
                                },
                                contentDescription = if (item.isOutgoing) "Outgoing link" else "Incoming link",
                                tint = linkColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = relationText,
                                style = MaterialTheme.typography.labelSmall,
                                color = linkColor,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = linkCategory.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedStarlight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { onEditLink(item.link) },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("d3_connection_edit_${item.link.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Connection",
                        tint = MutedStarlight,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Target / Source Node Identity Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(otherColor.copy(alpha = 0.2f))
                        .border(1.4.dp, otherColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (otherNode != null) nodeCategoryShapeSymbol(otherNode.category) else "?",
                        style = MaterialTheme.typography.labelMedium,
                        color = otherColor
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = otherNode?.title?.ifBlank { "Unnamed Node" } ?: "Unknown Node",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ParchmentWhite,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (otherNode != null) {
                        val subMeta = buildString {
                            append(otherNode.category.label)
                            if (otherNode.subtitle.isNotBlank()) {
                                append(" • ")
                                append(otherNode.subtitle)
                            }
                        }
                        Text(
                            text = subMeta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedStarlight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (otherNode != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Inspect ${otherNode.title}",
                        tint = otherColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Connection Notes (if present)
            if (item.link.notes.isNotBlank()) {
                Surface(
                    color = ObsidianNight.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.link.notes.trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedStarlight,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}
