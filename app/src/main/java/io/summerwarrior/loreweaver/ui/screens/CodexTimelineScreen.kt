package io.summerwarrior.loreweaver.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.summerwarrior.loreweaver.data.export.WorldBibleExporter
import io.summerwarrior.loreweaver.data.media.AndroidLocalMediaVault
import io.summerwarrior.loreweaver.data.model.LinkCategory
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreMediaRef
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.model.NodeCategory
import io.summerwarrior.loreweaver.ui.components.LoreMediaPlateGallery
import io.summerwarrior.loreweaver.ui.components.LoreMediaZoomLightboxDialog
import io.summerwarrior.loreweaver.ui.components.SavedExternalLink
import io.summerwarrior.loreweaver.ui.components.SavedExternalLinksInlineSection
import io.summerwarrior.loreweaver.ui.components.categoryColor
import io.summerwarrior.loreweaver.ui.components.categoryIcon
import io.summerwarrior.loreweaver.ui.components.extractFirstExternalUrl
import io.summerwarrior.loreweaver.ui.components.extractSavedExternalLinks
import io.summerwarrior.loreweaver.ui.components.linkCategoryColor
import io.summerwarrior.loreweaver.ui.components.resolveNodeColor
import io.summerwarrior.loreweaver.ui.theme.ArcaneViolet
import io.summerwarrior.loreweaver.ui.theme.AstrolabeGold
import io.summerwarrior.loreweaver.ui.theme.ConcordatEmerald
import io.summerwarrior.loreweaver.ui.theme.CrimsonRift
import io.summerwarrior.loreweaver.ui.theme.DeepTwilightSurface
import io.summerwarrior.loreweaver.ui.theme.ElevatedCodexCard
import io.summerwarrior.loreweaver.ui.theme.FoundryCardSurface
import io.summerwarrior.loreweaver.ui.theme.FoundryCyanAccent
import io.summerwarrior.loreweaver.ui.theme.GlassBorderSubtle
import io.summerwarrior.loreweaver.ui.theme.MeridianCyan
import io.summerwarrior.loreweaver.ui.theme.MutedStarlight
import io.summerwarrior.loreweaver.ui.theme.ObsidianNight
import io.summerwarrior.loreweaver.ui.theme.ParchmentWhite

@Composable
fun CodexTimelineScreen(
    nodes: List<LoreNode>,
    links: List<LoreLink>,
    selectedCategoryFilter: String?,
    searchQuery: String,
    initialArticleNodeId: String? = null,
    onClearInitialArticle: () -> Unit = {},
    onCategoryFilterChanged: (String?) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onEditNode: (LoreNode) -> Unit,
    onDeleteNode: (LoreNode) -> Unit,
    onJumpToNodeOnCanvas: (String) -> Unit,
    onQuickLinkFromNode: (LoreNode) -> Unit,
    onEditLink: (LoreLink) -> Unit = {},
    onDeleteLink: (String) -> Unit,
    onAiSuggestLinksForNode: (LoreNode) -> Unit = {},
    onCreateNewProject: () -> Unit = {},
    onOpenExternalSourceImport: () -> Unit = {},
    onOpenUrlInWebView: (title: String, url: String) -> Unit = { _, _ -> },
    onOpenLinksSidebar: () -> Unit = {},
    onOpenPublishWorldBible: () -> Unit = {},
    onOpenNotebookImport: () -> Unit = {}
) {
    val nodeById = remember(nodes) { nodes.associateBy { it.id } }

    // Active Wiki Article state and Wiki-hop breadcrumb history stack
    var currentArticleNodeId by remember { mutableStateOf(initialArticleNodeId) }
    val wikiHistoryStack = remember { mutableStateListOf<String>() }

    LaunchedEffect(initialArticleNodeId) {
        if (!initialArticleNodeId.isNullOrBlank()) {
            currentArticleNodeId = initialArticleNodeId
            if (!wikiHistoryStack.contains(initialArticleNodeId)) {
                wikiHistoryStack.add(initialArticleNodeId)
            }
            onClearInitialArticle()
        }
    }

    fun openWikiArticle(nodeId: String) {
        if (currentArticleNodeId != null && currentArticleNodeId != nodeId) {
            val prev = currentArticleNodeId!!
            wikiHistoryStack.remove(prev)
            wikiHistoryStack.add(prev)
        }
        wikiHistoryStack.remove(nodeId)
        wikiHistoryStack.add(nodeId)
        currentArticleNodeId = nodeId
    }

    val activeArticleNode = currentArticleNodeId?.let { nodeById[it] }

    if (activeArticleNode != null) {
        BackHandler {
            if (wikiHistoryStack.size > 1) {
                wikiHistoryStack.removeAt(wikiHistoryStack.lastIndex)
                currentArticleNodeId = wikiHistoryStack.lastOrNull()
            } else {
                wikiHistoryStack.clear()
                currentArticleNodeId = null
            }
        }

        LoreWikiArticleReader(
            articleNode = activeArticleNode,
            allNodes = nodes,
            allLinks = links,
            visitedNodeIds = wikiHistoryStack,
            onNavigateToArticle = { targetId -> openWikiArticle(targetId) },
            onBackToIndex = {
                currentArticleNodeId = null
            },
            onOpenRandomArticle = {
                val candidates = nodes.filter { it.id != activeArticleNode.id }
                val pick = (candidates.ifEmpty { nodes }).randomOrNull()
                if (pick != null) openWikiArticle(pick.id)
            },
            onJumpToCanvas = { onJumpToNodeOnCanvas(activeArticleNode.id) },
            onEditArticle = { onEditNode(activeArticleNode) },
            onQuickLink = { onQuickLinkFromNode(activeArticleNode) },
            onEditLink = onEditLink,
            onDeleteLink = onDeleteLink,
            onAiSuggestLinks = { onAiSuggestLinksForNode(activeArticleNode) },
            onOpenUrlInWebView = onOpenUrlInWebView
        )
    } else {
        WikiEncyclopediaIndexView(
            nodes = nodes,
            links = links,
            selectedCategoryFilter = selectedCategoryFilter,
            searchQuery = searchQuery,
            visitedNodeIds = wikiHistoryStack,
            onCategoryFilterChanged = onCategoryFilterChanged,
            onSearchQueryChanged = onSearchQueryChanged,
            onOpenWikiArticle = { openWikiArticle(it.id) },
            onOpenRandomArticle = {
                nodes.randomOrNull()?.let { openWikiArticle(it.id) }
            },
            onEditNode = onEditNode,
            onDeleteNode = onDeleteNode,
            onJumpToNodeOnCanvas = onJumpToNodeOnCanvas,
            onQuickLinkFromNode = onQuickLinkFromNode,
            onCreateNewProject = onCreateNewProject,
            onOpenExternalSourceImport = onOpenExternalSourceImport,
            onOpenUrlInWebView = onOpenUrlInWebView,
            onOpenLinksSidebar = onOpenLinksSidebar,
            onOpenPublishWorldBible = onOpenPublishWorldBible,
            onOpenNotebookImport = onOpenNotebookImport
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WikiEncyclopediaIndexView(
    nodes: List<LoreNode>,
    links: List<LoreLink>,
    selectedCategoryFilter: String?,
    searchQuery: String,
    visitedNodeIds: List<String>,
    onCategoryFilterChanged: (String?) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onOpenWikiArticle: (LoreNode) -> Unit,
    onOpenRandomArticle: () -> Unit,
    onEditNode: (LoreNode) -> Unit,
    onDeleteNode: (LoreNode) -> Unit,
    onJumpToNodeOnCanvas: (String) -> Unit,
    onQuickLinkFromNode: (LoreNode) -> Unit,
    onCreateNewProject: () -> Unit = {},
    onOpenExternalSourceImport: () -> Unit = {},
    onOpenUrlInWebView: (title: String, url: String) -> Unit = { _, _ -> },
    onOpenLinksSidebar: () -> Unit = {},
    onOpenPublishWorldBible: () -> Unit = {},
    onOpenNotebookImport: () -> Unit = {}
) {
    val nodeById = remember(nodes) { nodes.associateBy { it.id } }
    val savedExternalLinks = remember(nodes) { extractSavedExternalLinks(nodes) }
    var selectedLetterFilter by remember { mutableStateOf<Char?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Wiki Search & Random Article Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChanged,
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "Search Lore Wiki", tint = AstrolabeGold)
                },
                placeholder = { Text("Search wiki articles, traits, eras...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("codex_search_input")
            )

            OutlinedButton(
                onClick = onOpenRandomArticle,
                enabled = nodes.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.6f)),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("wiki_random_article_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Shuffle,
                    contentDescription = "Random Wiki Article",
                    tint = AstrolabeGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Random", color = AstrolabeGold, style = MaterialTheme.typography.labelLarge)
            }
        }

        // Import Personal Wiki, Google Doc, or FanFiction.net Story Card
        Surface(
            color = ElevatedCodexCard,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenExternalSourceImport() }
                .testTag("wiki_open_external_import_card")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MeridianCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                            tint = MeridianCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Add Personal Wiki, Google Doc, or FanFiction.net",
                            style = MaterialTheme.typography.labelLarge,
                            color = ParchmentWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Import links, browse in-app, upload .txt/.md/.html, or extract cast & links",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedStarlight
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = MeridianCyan.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "Import",
                        style = MaterialTheme.typography.labelMedium,
                        color = MeridianCyan,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Admin World-Bible Publishing Card (JSON for User Wiki Viewer & Markdown for Gemini Notebook)
        Surface(
            color = ElevatedCodexCard,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenPublishWorldBible() }
                .testTag("wiki_publish_world_bible_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(AstrolabeGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Publish,
                            contentDescription = "Publish World-Bible",
                            tint = AstrolabeGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Publish World-Bible (JSON / Notebook .md)",
                            style = MaterialTheme.typography.labelLarge,
                            color = ParchmentWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Export read-only world_bible.json or MPV_01_LORE_AND_WIKI.md (${nodes.size} nodes)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedStarlight
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = AstrolabeGold.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "Publish",
                        style = MaterialTheme.typography.labelMedium,
                        color = AstrolabeGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Gemini Notebook / Canvas Lossless Batch Import (+ Images) Card
        Surface(
            color = FoundryCardSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, FoundryCyanAccent.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenNotebookImport() }
                .testTag("wiki_open_notebook_import_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(FoundryCyanAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Notebook and Canvas Import",
                            tint = FoundryCyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Notebook / Canvas Import (+ Images)",
                            style = MaterialTheme.typography.labelLarge,
                            color = ParchmentWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Lossless Canvas .md, Google Docs embedded Base64 & JSON batch upsert",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedStarlight
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = FoundryCyanAccent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, FoundryCyanAccent.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = "Batch",
                        style = MaterialTheme.typography.labelMedium,
                        color = FoundryCyanAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Saved External Wikis & Stories Inline Strip (tap any item to open directly in WebView)
        SavedExternalLinksInlineSection(
            savedLinks = savedExternalLinks,
            onOpenLinkInWebView = { link: SavedExternalLink ->
                onOpenUrlInWebView(link.title, link.url)
            },
            onOpenSidebar = onOpenLinksSidebar
        )

        // Category Portal Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedCategoryFilter == null,
                onClick = { onCategoryFilterChanged(null) },
                label = { Text("All Articles (${nodes.size})") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = AstrolabeGold.copy(alpha = 0.22f),
                    selectedLabelColor = AstrolabeGold
                )
            )
            NodeCategory.entries.forEach { cat ->
                val count = nodes.count { it.nodeType == cat.name }
                FilterChip(
                    selected = selectedCategoryFilter == cat.name,
                    onClick = {
                        onCategoryFilterChanged(if (selectedCategoryFilter == cat.name) null else cat.name)
                    },
                    label = { Text("${cat.label} ($count)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = categoryColor(cat.name).copy(alpha = 0.22f),
                        selectedLabelColor = categoryColor(cat.name)
                    )
                )
            }
        }

        // Alphabetical A-Z Index Strip
        val availableInitials = remember(nodes) {
            nodes.mapNotNull { it.title.trim().firstOrNull()?.uppercaseChar() }
                .distinct()
                .sorted()
        }
        if (availableInitials.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "A–Z Index:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedStarlight
                )
                Surface(
                    color = if (selectedLetterFilter == null) AstrolabeGold.copy(alpha = 0.25f) else DeepTwilightSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (selectedLetterFilter == null) AstrolabeGold else GlassBorderSubtle),
                    modifier = Modifier.clickable { selectedLetterFilter = null }
                ) {
                    Text(
                        text = "ALL",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectedLetterFilter == null) AstrolabeGold else MutedStarlight,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                availableInitials.forEach { letter ->
                    val isSelected = selectedLetterFilter == letter
                    Surface(
                        color = if (isSelected) AstrolabeGold.copy(alpha = 0.25f) else DeepTwilightSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isSelected) AstrolabeGold else GlassBorderSubtle),
                        modifier = Modifier.clickable {
                            selectedLetterFilter = if (isSelected) null else letter
                        }
                    ) {
                        Text(
                            text = letter.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) AstrolabeGold else ParchmentWhite,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        val filteredNodes = nodes.filter { n ->
            val matchesCat = selectedCategoryFilter == null || n.nodeType == selectedCategoryFilter
            val matchesLetter = selectedLetterFilter == null ||
                n.title.trim().firstOrNull()?.uppercaseChar() == selectedLetterFilter
            val q = searchQuery.trim()
            val matchesSearch = q.isEmpty() ||
                n.title.contains(q, ignoreCase = true) ||
                n.subtitle.contains(q, ignoreCase = true) ||
                n.traits.contains(q, ignoreCase = true) ||
                n.eraTag.contains(q, ignoreCase = true) ||
                n.summary.contains(q, ignoreCase = true)
            matchesCat && matchesLetter && matchesSearch
        }.sortedBy { it.title.lowercase() }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Recently Read Wiki Trail
            if (visitedNodeIds.isNotEmpty()) {
                item {
                    Surface(
                        color = DeepTwilightSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, GlassBorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = null,
                                    tint = AstrolabeGold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "RECENTLY VIEWED WIKI ARTICLES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AstrolabeGold
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                visitedNodeIds.reversed().mapNotNull { nodeById[it] }.forEach { visited ->
                                    Surface(
                                        color = ElevatedCodexCard,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, categoryColor(visited.nodeType).copy(alpha = 0.5f)),
                                        modifier = Modifier.clickable { onOpenWikiArticle(visited) }
                                    ) {
                                        Text(
                                            text = visited.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ParchmentWhite,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LORE ENCYCLOPEDIA DIRECTORY (${filteredNodes.size} ARTICLES)",
                        style = MaterialTheme.typography.labelMedium,
                        color = AstrolabeGold
                    )
                    Text(
                        text = "Tap any entry to read full Wiki page",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedStarlight
                    )
                }
            }

            if (nodes.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                        border = BorderStroke(1.dp, ConcordatEmerald.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "No Lore Articles Yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Use New Node below to add your first lore entry, or start a new named lore project.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedStarlight
                            )
                            OutlinedButton(
                                onClick = onCreateNewProject,
                                border = BorderStroke(1.dp, ConcordatEmerald),
                                modifier = Modifier.testTag("wiki_new_lore_project_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CreateNewFolder,
                                    contentDescription = null,
                                    tint = ConcordatEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Start New Lore Project",
                                    color = ConcordatEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            items(filteredNodes, key = { it.id }) { node ->
                val accent = resolveNodeColor(node)
                val nodeLinks = links.filter { it.sourceNodeId == node.id || it.targetNodeId == node.id }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("codex_card_${node.id}")
                        .clickable { onOpenWikiArticle(node) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = categoryIcon(node.nodeType),
                                        contentDescription = node.nodeType,
                                        tint = accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = node.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ParchmentWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${NodeCategory.fromString(node.nodeType).label} • ${node.subtitle.ifBlank { "Canon Entry" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedStarlight
                                    )
                                }
                            }

                            Surface(
                                color = accent.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .clickable { onOpenWikiArticle(node) }
                                    .testTag("open_wiki_article_${node.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = "Read Wiki Article",
                                        tint = accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Read Wiki",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Metadata Pills Row
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (node.eraTag.isNotBlank()) {
                                Surface(
                                    color = DeepTwilightSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, GlassBorderSubtle)
                                ) {
                                    Text(
                                        text = "Era: ${node.eraTag}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AstrolabeGold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Surface(
                                color = accent.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = node.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = DeepTwilightSurface,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${nodeLinks.size} Cross-Links",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedStarlight,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (node.summary.isNotBlank()) {
                            Text(
                                text = node.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentWhite.copy(alpha = 0.9f),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Quick Cross-Reference Wiki Links Row
                        if (nodeLinks.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                nodeLinks.take(4).forEach { link ->
                                    val otherId = if (link.sourceNodeId == node.id) link.targetNodeId else link.sourceNodeId
                                    val counterpart = nodeById[otherId]
                                    if (counterpart != null) {
                                        Surface(
                                            color = DeepTwilightSurface,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, GlassBorderSubtle),
                                            modifier = Modifier.clickable { onOpenWikiArticle(counterpart) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Link,
                                                    contentDescription = null,
                                                    tint = MeridianCyan,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = counterpart.title,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MeridianCyan
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Footer Quick Utility Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Locate on Graph ⟶",
                                style = MaterialTheme.typography.labelSmall,
                                color = AstrolabeGold,
                                modifier = Modifier.clickable { onJumpToNodeOnCanvas(node.id) }
                            )
                            Row {
                                IconButton(
                                    onClick = { onQuickLinkFromNode(node) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddLink,
                                        contentDescription = "Link Node",
                                        tint = AstrolabeGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onEditNode(node) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Node",
                                        tint = MutedStarlight,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteNode(node) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete Node",
                                        tint = CrimsonRift,
                                        modifier = Modifier.size(18.dp)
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

/**
 * Full Wiki Encyclopedia Article Reader with:
 * - Breadcrumb & Wiki-Hop History Trail
 * - Canonical Wiki Infobox Card (right/top structured table)
 * - Table of Contents (TOC)
 * - Inline Auto-Hyperlinked Article Prose (clicking any character, location, or event name opens its Wiki page)
 * - Grouped Cross-Referenced Connections & "What Links Here" Backlinks
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoreWikiArticleReader(
    articleNode: LoreNode,
    allNodes: List<LoreNode>,
    allLinks: List<LoreLink>,
    visitedNodeIds: List<String>,
    onNavigateToArticle: (String) -> Unit,
    onBackToIndex: () -> Unit,
    onOpenRandomArticle: () -> Unit,
    onJumpToCanvas: () -> Unit,
    onEditArticle: () -> Unit,
    onQuickLink: () -> Unit,
    onEditLink: (LoreLink) -> Unit = {},
    onDeleteLink: (String) -> Unit,
    onAiSuggestLinks: () -> Unit = {},
    onOpenUrlInWebView: (title: String, url: String) -> Unit = { _, _ -> }
) {
    val nodeById = remember(allNodes) { allNodes.associateBy { it.id } }
    val externalSourceUrl = remember(articleNode) { extractFirstExternalUrl(articleNode) }
    val accent = resolveNodeColor(articleNode)
    val category = NodeCategory.fromString(articleNode.nodeType)

    val directLinks = remember(articleNode.id, allLinks) {
        allLinks.filter { it.sourceNodeId == articleNode.id || it.targetNodeId == articleNode.id }
    }

    // "What Links Here": Other articles that either connect via LoreLink OR mention this article's title in their text
    val backlinkArticles = remember(articleNode, allNodes, directLinks) {
        val explicitlyLinkedIds = directLinks.map {
            if (it.sourceNodeId == articleNode.id) it.targetNodeId else it.sourceNodeId
        }.toSet()

        allNodes.filter { candidate ->
            candidate.id != articleNode.id && (
                candidate.id in explicitlyLinkedIds ||
                    (articleNode.title.length >= 3 && (
                        candidate.summary.contains(articleNode.title, ignoreCase = true) ||
                            candidate.traits.contains(articleNode.title, ignoreCase = true)
                        ))
                )
        }
    }

    var showTocExpanded by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val mediaVault = remember(context) { AndroidLocalMediaVault(context) }
    val articleMediaRefs = remember(articleNode.mediaRefs) { articleNode.parsedMediaRefs }
    var zoomedMediaRef by remember(articleNode.id) { mutableStateOf<LoreMediaRef?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("wiki_article_reader"),
        contentPadding = PaddingValues(top = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Top Breadcrumb & Wiki Navigation Bar
        item {
            Surface(
                color = DeepTwilightSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GlassBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { onBackToIndex() }
                                .testTag("wiki_back_to_index_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Wiki Directory",
                                tint = AstrolabeGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${articleNode.worldName} Wiki  ›  ${category.label}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = AstrolabeGold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = ElevatedCodexCard,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, GlassBorderSubtle),
                                modifier = Modifier.clickable { onOpenRandomArticle() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shuffle,
                                        contentDescription = "Random Wiki Page",
                                        tint = MutedStarlight,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Random",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ParchmentWhite
                                    )
                                }
                            }
                            Surface(
                                color = ElevatedCodexCard,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.5f)),
                                modifier = Modifier.clickable { onJumpToCanvas() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Hub,
                                        contentDescription = "View on Node Canvas",
                                        tint = AstrolabeGold,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Graph",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AstrolabeGold
                                    )
                                }
                            }
                        }
                    }

                    // Breadcrumb trail of visited articles
                    if (visitedNodeIds.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Trail:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedStarlight
                            )
                            visitedNodeIds.mapNotNull { nodeById[it] }.forEachIndexed { idx, crumb ->
                                val isCurrent = crumb.id == articleNode.id
                                Text(
                                    text = if (idx > 0) "› ${crumb.title}" else crumb.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCurrent) AstrolabeGold else MeridianCyan,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.clickable(enabled = !isCurrent) {
                                        onNavigateToArticle(crumb.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Wiki Article Title Banner & Epigraph Quote
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = articleNode.title,
                            style = MaterialTheme.typography.displayLarge,
                            color = ParchmentWhite
                        )
                        if (articleNode.subtitle.isNotBlank()) {
                            Text(
                                text = articleNode.subtitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = accent,
                                fontStyle = FontStyle.Italic
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = ConcordatEmerald.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ConcordatEmerald.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .clickable { onAiSuggestLinks() }
                                .testTag("wiki_ai_suggest_links_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddLink,
                                    contentDescription = "AI Suggest Links",
                                    tint = ConcordatEmerald,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "AI Suggest Links",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ConcordatEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        IconButton(onClick = onQuickLink) {
                            Icon(
                                imageVector = Icons.Default.AddLink,
                                contentDescription = "Add Wiki Connection",
                                tint = ConcordatEmerald
                            )
                        }
                        IconButton(onClick = onEditArticle) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Wiki Entry",
                                tint = AstrolabeGold
                            )
                        }
                    }
                }
                HorizontalDivider(color = accent.copy(alpha = 0.45f), thickness = 1.5.dp)

                if (!externalSourceUrl.isNullOrBlank()) {
                    Surface(
                        color = MeridianCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .clickable {
                                onOpenUrlInWebView(articleNode.title, externalSourceUrl)
                            }
                            .testTag("article_open_source_webview_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = null,
                                    tint = MeridianCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Open Original Source in In-App WebView",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ParchmentWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = externalSourceUrl,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MeridianCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open in WebView",
                                tint = MeridianCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. Canonical Wiki Infobox (Standard Encyclopedia Infobox Table)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wiki_infobox_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f))
            ) {
                Column {
                    // Infobox Header Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(accent.copy(alpha = 0.22f))
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianNight.copy(alpha = 0.6f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = categoryIcon(articleNode.nodeType),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "CANONICAL CODEX INFOBOX",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent
                                    )
                                    Text(
                                        text = articleNode.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ParchmentWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Surface(
                                color = ObsidianNight.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = articleNode.status.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Infobox Data Rows
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WikiInfoboxRow(label = "Classification", value = category.label)
                        WikiInfoboxRow(label = "World / Realm", value = articleNode.worldName)
                        WikiInfoboxRow(
                            label = "Chronological Era",
                            value = articleNode.eraTag.ifBlank { "Unrecorded Era" }
                        )
                        if (articleNode.subtitle.isNotBlank()) {
                            WikiInfoboxRow(label = "Title / Epithet", value = articleNode.subtitle)
                        }
                        val articleSpecies = articleNode.parsedSpeciesClassification
                        if (articleSpecies != null) {
                            WikiInfoboxRow(
                                label = "Species Tier",
                                value = "${articleSpecies.displayBadge()} (${articleSpecies.serialize()})"
                            )
                        }
                        WikiInfoboxRow(
                            label = "Atlas Coordinates",
                            value = "X: ${articleNode.canvasX}, Y: ${articleNode.canvasY}"
                        )
                        WikiInfoboxRow(
                            label = "Connected Threads",
                            value = "${directLinks.size} Direct • ${backlinkArticles.size} Referencing"
                        )

                        if (category == NodeCategory.UNIVERSAL_LAW && articleNode.parsedTraitsList.isNotEmpty()) {
                            HorizontalDivider(
                                color = GlassBorderSubtle,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            Text(
                                text = "UNIVERSAL AXIOMS & SCIENTIFIC CONSTANTS",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                            articleNode.parsedTraitsList.forEach { axiom ->
                                Surface(
                                    color = DeepTwilightSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "◈ $axiom",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ParchmentWhite,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        // Quick Clickable Affiliations inside Infobox
                        if (directLinks.isNotEmpty()) {
                            HorizontalDivider(
                                color = GlassBorderSubtle,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            Text(
                                text = "KEY AFFILIATIONS & RELATIONS",
                                style = MaterialTheme.typography.labelSmall,
                                color = AstrolabeGold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                directLinks.forEach { link ->
                                    val otherId = if (link.sourceNodeId == articleNode.id) {
                                        link.targetNodeId
                                    } else {
                                        link.sourceNodeId
                                    }
                                    val otherNode = nodeById[otherId]
                                    if (otherNode != null) {
                                        Surface(
                                            color = DeepTwilightSurface,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(
                                                1.dp,
                                                linkCategoryColor(link.relationType).copy(alpha = 0.55f)
                                            ),
                                            modifier = Modifier.clickable {
                                                onNavigateToArticle(otherNode.id)
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${link.relationLabel}: ",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MutedStarlight
                                                )
                                                Text(
                                                    text = otherNode.title,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MeridianCyan,
                                                    fontWeight = FontWeight.Bold,
                                                    textDecoration = TextDecoration.Underline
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

        // 4. Collapsible Wiki Table of Contents (TOC)
        item {
            Surface(
                color = DeepTwilightSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GlassBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTocExpanded = !showTocExpanded },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.FormatListNumbered,
                                contentDescription = null,
                                tint = AstrolabeGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "CONTENTS",
                                style = MaterialTheme.typography.labelMedium,
                                color = AstrolabeGold
                            )
                        }
                        Text(
                            text = if (showTocExpanded) "[hide]" else "[show]",
                            style = MaterialTheme.typography.labelSmall,
                            color = MeridianCyan
                        )
                    }

                    if (showTocExpanded) {
                        HorizontalDivider(color = GlassBorderSubtle)
                        Text("1. Overview & Lore Chronicle", style = MaterialTheme.typography.bodySmall, color = ParchmentWhite)
                        Text("2. Canonical Attributes & Consistency Rules (${articleNode.parsedTraitsList.size})", style = MaterialTheme.typography.bodySmall, color = ParchmentWhite)
                        Text("3. Chronology & Cross-Referenced Connections (${directLinks.size})", style = MaterialTheme.typography.bodySmall, color = ParchmentWhite)
                        Text("4. \"What Links Here\" & Encyclopedia Backlinks (${backlinkArticles.size})", style = MaterialTheme.typography.bodySmall, color = ParchmentWhite)
                    }
                }
            }
        }

        // 5. Section 1: Overview & Auto-Hyperlinked Lore Chronicle
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = DeepTwilightSurface),
                border = BorderStroke(1.dp, GlassBorderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WikiSectionHeader(
                        number = "1",
                        title = "Overview & Lore Chronicle",
                        accentColor = accent
                    )
                    Text(
                        text = "Highlighted names in the chronicle below are interactive Wiki links — tap any highlighted entity to jump to its encyclopedia entry.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedStarlight
                    )
                    HyperlinkedWikiText(
                        rawText = articleNode.summary.ifBlank {
                            "No extended lore chronicle has been recorded for ${articleNode.title} yet. Tap Edit above to author its history."
                        },
                        currentArticleId = articleNode.id,
                        allNodes = allNodes,
                        onEntityClicked = onNavigateToArticle
                    )
                }
            }
        }

        // 5b. Textbook Figure Plates Gallery (Local Media Vault)
        if (articleMediaRefs.isNotEmpty()) {
            item {
                LoreMediaPlateGallery(
                    mediaRefs = articleMediaRefs,
                    mediaVault = mediaVault,
                    onZoomPlate = { zoomedMediaRef = it }
                )
            }
        }

        // 6. Section 2: Canonical Attributes & Consistency Rules
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = DeepTwilightSurface),
                border = BorderStroke(1.dp, GlassBorderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WikiSectionHeader(
                        number = "2",
                        title = "Canonical Attributes & Consistency Rules",
                        accentColor = AstrolabeGold
                    )
                    val articleVisualTraits = remember(articleNode.visualTraits, articleNode.traits, articleNode.nodeType) {
                        WorldBibleExporter.extractVisualTraits(articleNode)
                    }
                    if (articleVisualTraits.isNotEmpty()) {
                        Text(
                            text = "VISUAL TRAITS (APPEARANCE / PIXELFORGE)",
                            style = MaterialTheme.typography.labelSmall,
                            color = ConcordatEmerald,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wiki_article_visual_traits"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            articleVisualTraits.forEach { visual ->
                                Surface(
                                    color = ConcordatEmerald.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ConcordatEmerald.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = visual,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ParchmentWhite,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = GlassBorderSubtle)
                    }
                    val traitsList = articleNode.parsedTraitsList
                    if (traitsList.isEmpty()) {
                        Text(
                            text = "No specific consistency traits or immutable rules defined yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedStarlight
                        )
                    } else {
                        traitsList.forEachIndexed { index, trait ->
                            Surface(
                                color = ElevatedCodexCard,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = AstrolabeGold.copy(alpha = 0.2f),
                                        shape = CircleShape
                                    ) {
                                        Text(
                                            text = "#${index + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AstrolabeGold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Box(modifier = Modifier.weight(1f)) {
                                        HyperlinkedWikiText(
                                            rawText = trait,
                                            currentArticleId = articleNode.id,
                                            allNodes = allNodes,
                                            onEntityClicked = onNavigateToArticle
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Section 3: Chronology & Cross-Referenced Connections
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = DeepTwilightSurface),
                border = BorderStroke(1.dp, GlassBorderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WikiSectionHeader(
                        number = "3",
                        title = "Chronology & Cross-Referenced Connections",
                        accentColor = MeridianCyan
                    )

                    if (directLinks.isEmpty()) {
                        Text(
                            text = "No direct graph connections recorded yet. Use the Connect button above to bind this entry to other characters, locations, or timeline events.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedStarlight
                        )
                    } else {
                        directLinks.forEach { link ->
                            val isOutgoing = link.sourceNodeId == articleNode.id
                            val counterpart = if (isOutgoing) {
                                nodeById[link.targetNodeId]
                            } else {
                                nodeById[link.sourceNodeId]
                            }
                            val linkColor = linkCategoryColor(link.relationType)

                            Surface(
                                color = ElevatedCodexCard,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, linkColor.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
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
                                            Surface(
                                                color = linkColor.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = LinkCategory.fromString(link.relationType).label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = linkColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            if (counterpart != null) {
                                                Text(
                                                    text = if (isOutgoing) {
                                                        "${link.relationLabel} ⟶ ${counterpart.title}"
                                                    } else {
                                                        "${counterpart.title} ⟶ ${link.relationLabel}"
                                                    },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MeridianCyan,
                                                    textDecoration = TextDecoration.Underline,
                                                    modifier = Modifier.clickable {
                                                        onNavigateToArticle(counterpart.id)
                                                    }
                                                )
                                            }
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            IconButton(
                                                onClick = { onEditLink(link) },
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .testTag("wiki_edit_link_${link.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = "Edit Line Label",
                                                    tint = AstrolabeGold,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDeleteLink(link.id) },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "Remove Link",
                                                    tint = MutedStarlight,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (link.notes.isNotBlank()) {
                                        HyperlinkedWikiText(
                                            rawText = link.notes,
                                            currentArticleId = articleNode.id,
                                            allNodes = allNodes,
                                            onEntityClicked = onNavigateToArticle
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8. Section 4: "What Links Here" & Mentions across the Wiki
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = DeepTwilightSurface),
                border = BorderStroke(1.dp, GlassBorderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WikiSectionHeader(
                        number = "4",
                        title = "What Links Here & Related Wiki Entries",
                        accentColor = ArcaneViolet
                    )
                    if (backlinkArticles.isEmpty()) {
                        Text(
                            text = "No other articles currently reference ${articleNode.title}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedStarlight
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            backlinkArticles.forEach { refNode ->
                                val refColor = resolveNodeColor(refNode)
                                Surface(
                                    color = ElevatedCodexCard,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, refColor.copy(alpha = 0.55f)),
                                    modifier = Modifier.clickable { onNavigateToArticle(refNode.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = categoryIcon(refNode.nodeType),
                                            contentDescription = null,
                                            tint = refColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = refNode.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ParchmentWhite,
                                            textDecoration = TextDecoration.Underline
                                        )
                                        if (refNode.eraTag.isNotBlank()) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "(${refNode.eraTag})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MutedStarlight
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
private fun WikiSectionHeader(
    number: String,
    title: String,
    accentColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "§ $number.",
                style = MaterialTheme.typography.titleMedium,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = ParchmentWhite
            )
        }
        HorizontalDivider(color = accentColor.copy(alpha = 0.35f))
    }
}

@Composable
private fun WikiInfoboxRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MutedStarlight,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = ParchmentWhite,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.58f)
        )
    }
}

/**
 * Automatically detects mentions of other LoreNode titles inside raw text
 * and turns them into clickable Wiki hyperlinks.
 */
@Composable
fun HyperlinkedWikiText(
    rawText: String,
    currentArticleId: String,
    allNodes: List<LoreNode>,
    onEntityClicked: (String) -> Unit
) {
    val linkableNodes = remember(currentArticleId, allNodes) {
        allNodes
            .filter { it.id != currentArticleId && it.title.trim().length >= 3 }
            .sortedByDescending { it.title.length }
    }

    val annotatedText: AnnotatedString = remember(rawText, linkableNodes) {
        buildAnnotatedString {
            val cleanedText = rawText.replace("[[", "").replace("]]", "")
            append(cleanedText)
            addStyle(
                style = SpanStyle(color = ParchmentWhite),
                start = 0,
                end = cleanedText.length
            )

            val occupiedRanges = mutableListOf<IntRange>()
            linkableNodes.forEach { targetNode ->
                val targetTitle = targetNode.title.trim()
                var searchIndex = 0
                while (searchIndex < cleanedText.length) {
                    val foundIndex = cleanedText.indexOf(
                        string = targetTitle,
                        startIndex = searchIndex,
                        ignoreCase = true
                    )
                    if (foundIndex == -1) break
                    val endIndex = foundIndex + targetTitle.length
                    val range = foundIndex until endIndex

                    val overlaps = occupiedRanges.any { existing ->
                        range.first <= existing.last && existing.first <= range.last
                    }
                    if (!overlaps) {
                        occupiedRanges.add(range)
                        addStyle(
                            style = SpanStyle(
                                color = MeridianCyan,
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = TextDecoration.Underline
                            ),
                            start = foundIndex,
                            end = endIndex
                        )
                        addStringAnnotation(
                            tag = "WIKI_NODE_ID",
                            annotation = targetNode.id,
                            start = foundIndex,
                            end = endIndex
                        )
                    }
                    searchIndex = endIndex
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    ClickableText(
        text = annotatedText,
        style = MaterialTheme.typography.bodyLarge,
        onClick = { offset ->
            annotatedText.getStringAnnotations(
                tag = "WIKI_NODE_ID",
                start = offset,
                end = offset
            ).firstOrNull()?.let { annotation ->
                onEntityClicked(annotation.item)
            }
        }
    )
}
