package io.summerwarrior.loreweaver.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.summerwarrior.loreweaver.data.ai.OmniAiConfig
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.repository.ExternalSourceKind
import io.summerwarrior.loreweaver.ui.theme.ArcaneViolet
import io.summerwarrior.loreweaver.ui.theme.AstrolabeGold
import io.summerwarrior.loreweaver.ui.theme.ConcordatEmerald
import io.summerwarrior.loreweaver.ui.theme.CrimsonRift
import io.summerwarrior.loreweaver.ui.theme.DeepTwilightSurface
import io.summerwarrior.loreweaver.ui.theme.ElevatedCodexCard
import io.summerwarrior.loreweaver.ui.theme.FoundryBorderSubtle
import io.summerwarrior.loreweaver.ui.theme.FoundryCardSurface
import io.summerwarrior.loreweaver.ui.theme.FoundryCyanAccent
import io.summerwarrior.loreweaver.ui.theme.FoundryGold
import io.summerwarrior.loreweaver.ui.theme.FoundryObsidianBg
import io.summerwarrior.loreweaver.ui.theme.GlassBorderSubtle
import io.summerwarrior.loreweaver.ui.theme.MeridianCyan
import io.summerwarrior.loreweaver.ui.theme.MutedStarlight
import io.summerwarrior.loreweaver.ui.theme.ObsidianNight
import io.summerwarrior.loreweaver.ui.theme.ParchmentWhite

private val EXTERNAL_HTTP_URL_REGEX = Regex("""https?://[^\s|"'<>)\]]+""", RegexOption.IGNORE_CASE)

data class SavedExternalLink(
    val nodeId: String,
    val title: String,
    val url: String,
    val providerLabel: String,
    val sourceKind: ExternalSourceKind,
    val nodeCategory: String,
    val eraTag: String,
    val worldName: String,
    val node: LoreNode
)

fun classifyExternalLinkUrl(url: String): Pair<ExternalSourceKind, String> {
    val clean = url.trim()
    val lower = clean.lowercase()
    val host = clean
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore("/")
        .removePrefix("www.")
        .removePrefix("m.")
        .ifBlank { "External Web" }

    return when {
        lower.contains("fanfiction.net") -> ExternalSourceKind.FANFICTION_NET to "FanFiction.net"
        lower.contains("docs.google.com") -> ExternalSourceKind.GOOGLE_DOCS to "Google Docs"
        lower.contains("fandom.com") -> ExternalSourceKind.PERSONAL_WIKI to host
        lower.contains("miraheze.org") -> ExternalSourceKind.PERSONAL_WIKI to host
        lower.contains("wikipedia.org") -> ExternalSourceKind.PERSONAL_WIKI to "Wikipedia"
        lower.contains("wikidot.com") -> ExternalSourceKind.PERSONAL_WIKI to host
        lower.contains("obsidian.md") -> ExternalSourceKind.PERSONAL_WIKI to "Obsidian Publish"
        lower.contains("notion.site") -> ExternalSourceKind.PERSONAL_WIKI to "Notion Wiki"
        lower.contains("archiveofourown.org") -> ExternalSourceKind.FANFICTION_NET to "AO3 Story"
        else -> ExternalSourceKind.PERSONAL_WIKI to host
    }
}

fun extractFirstExternalUrl(node: LoreNode): String? {
    val fields = listOf(node.traits, node.summary, node.subtitle)
    for (field in fields) {
        val match = EXTERNAL_HTTP_URL_REGEX.find(field)
        if (match != null) {
            return match.value.trimEnd('.', ',', ';', ')', ']')
        }
    }
    return null
}

fun extractSavedExternalLinks(nodes: List<LoreNode>): List<SavedExternalLink> {
    val seenUrls = LinkedHashSet<String>()
    val results = mutableListOf<SavedExternalLink>()
    nodes.forEach { node ->
        val url = extractFirstExternalUrl(node) ?: return@forEach
        val normalizedKey = url.trim().trimEnd('/').lowercase()
        if (normalizedKey in seenUrls) return@forEach
        seenUrls += normalizedKey
        val (kind, provider) = classifyExternalLinkUrl(url)
        results += SavedExternalLink(
            nodeId = node.id,
            title = node.title.ifBlank { provider },
            url = url,
            providerLabel = provider,
            sourceKind = kind,
            nodeCategory = node.nodeType,
            eraTag = node.eraTag,
            worldName = node.worldName,
            node = node
        )
    }
    return results
}

fun appendExternalLinkToTraits(
    existingTraits: String,
    sourceProvider: String,
    sourceUrl: String
): String {
    val cleanUrl = sourceUrl.trim()
    val trimmedTraits = existingTraits.trim()
    if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
        !cleanUrl.startsWith("https://", ignoreCase = true)
    ) {
        return trimmedTraits.take(600)
    }
    if (trimmedTraits.contains(cleanUrl, ignoreCase = true)) {
        return trimmedTraits.take(600)
    }
    val linkSegment = "Link: ${cleanUrl.take(260)}"
    val providerSegment = sourceProvider.trim().take(48)
    val suffix = if (providerSegment.isNotBlank() && !trimmedTraits.contains(providerSegment, ignoreCase = true)) {
        "Source: $providerSegment | $linkSegment"
    } else {
        linkSegment
    }
    if (trimmedTraits.isBlank()) {
        return suffix.take(600)
    }
    val maxBase = (600 - suffix.length - 3).coerceAtLeast(0)
    return if (maxBase == 0) {
        suffix.take(600)
    } else {
        "${trimmedTraits.take(maxBase).trimEnd()} | $suffix".take(600)
    }
}

private fun sourceKindAccent(kind: ExternalSourceKind): Color = when (kind) {
    ExternalSourceKind.FANFICTION_NET -> AstrolabeGold
    ExternalSourceKind.GOOGLE_DOCS -> ConcordatEmerald
    ExternalSourceKind.PERSONAL_WIKI -> MeridianCyan
    else -> ArcaneViolet
}

private fun sourceKindIcon(kind: ExternalSourceKind): ImageVector = when (kind) {
    ExternalSourceKind.FANFICTION_NET -> Icons.Default.Public
    ExternalSourceKind.GOOGLE_DOCS -> Icons.Default.Description
    ExternalSourceKind.PERSONAL_WIKI -> Icons.AutoMirrored.Filled.MenuBook
    else -> Icons.Default.Language
}

/**
 * Collapsible right-hand sidebar (docked on tablets/foldables, slide-over drawer on phones)
 * listing all saved Personal Wiki, Google Docs, and FanFiction.net links for the active world.
 * Clicking any entry opens the URL directly in the in-app WebView.
 */
@Composable
fun SavedExternalLinksSidebarPanel(
    worldName: String,
    savedLinks: List<SavedExternalLink>,
    onOpenLinkInWebView: (SavedExternalLink) -> Unit,
    onSaveQuickLink: (url: String, customTitle: String) -> Unit,
    onOpenFullImporter: () -> Unit,
    onOpenNotebookImport: () -> Unit = {},
    omniAiConfig: OmniAiConfig = OmniAiConfig(),
    onOpenOmniAiSettings: () -> Unit = {},
    onJumpToNode: (LoreNode) -> Unit,
    onDeleteLinkNode: (LoreNode) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf<ExternalSourceKind?>(null) }
    var showAddForm by remember { mutableStateOf(false) }
    var newLinkUrl by remember { mutableStateOf("") }
    var newLinkTitle by remember { mutableStateOf("") }

    val filteredLinks = remember(savedLinks, selectedFilter) {
        if (selectedFilter == null) savedLinks
        else savedLinks.filter { it.sourceKind == selectedFilter }
    }

    Surface(
        color = DeepTwilightSurface,
        border = BorderStroke(1.dp, GlassBorderSubtle),
        tonalElevation = 6.dp,
        modifier = modifier
            .fillMaxHeight()
            .testTag("saved_external_links_sidebar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Sidebar Header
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
                            .clip(CircleShape)
                            .background(MeridianCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bookmark,
                            contentDescription = null,
                            tint = MeridianCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Saved Wikis & Stories",
                            style = MaterialTheme.typography.titleSmall,
                            color = ParchmentWhite,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$worldName • ${savedLinks.size} saved link${if (savedLinks.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstrolabeGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_saved_links_sidebar_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Saved Links Sidebar",
                        tint = MutedStarlight
                    )
                }
            }

            // Action Row: Quick Save Link + Full Importer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showAddForm = !showAddForm },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (showAddForm) ElevatedCodexCard else MeridianCyan,
                        contentColor = if (showAddForm) MeridianCyan else ObsidianNight
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("sidebar_toggle_quick_add_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (showAddForm) "Cancel" else "Save Link",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onOpenFullImporter,
                    border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("sidebar_open_importer_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = null,
                        tint = AstrolabeGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "AI Import",
                        color = AstrolabeGold,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            // Secondary Tools Entry: OmniAiHub AI Engine Settings
            val activeModelBadge = omniAiConfig.selectedModelFor().ifBlank { "Auto" }
            Surface(
                color = FoundryCardSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, FoundryCyanAccent.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenOmniAiSettings() }
                    .testTag("sidebar_open_omni_ai_settings_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Hub,
                        contentDescription = "Open AI Engine settings",
                        tint = FoundryCyanAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "AI Engine (OmniAiHub)",
                                style = MaterialTheme.typography.labelMedium,
                                color = FoundryCyanAccent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (omniAiConfig.lowTokenMicroPromptMode) {
                                Surface(
                                    color = FoundryGold.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, FoundryGold.copy(alpha = 0.7f))
                                ) {
                                    Text(
                                        text = "Micro",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FoundryGold,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${shortProviderLabel(omniAiConfig.activeProvider)} · $activeModelBadge",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedStarlight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Secondary Tools Entry: Gemini Notebook / Canvas Bulk Import (+ Images)
            Surface(
                color = FoundryObsidianBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, FoundryBorderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenNotebookImport() }
                    .testTag("sidebar_open_notebook_import_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = FoundryCyanAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Notebook / Canvas Import (+ Images)",
                            style = MaterialTheme.typography.labelMedium,
                            color = ParchmentWhite,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Lossless .md / JSON batch upsert + local plates",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedStarlight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Inline Quick Save Link Form
            AnimatedVisibility(visible = showAddForm) {
                Surface(
                    color = ElevatedCodexCard,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Bookmark External Wiki, Google Doc, or Story",
                            style = MaterialTheme.typography.labelMedium,
                            color = MeridianCyan,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = newLinkUrl,
                            onValueChange = { newLinkUrl = it },
                            label = { Text("URL (Wiki, Google Doc, FanFiction.net)") },
                            placeholder = { Text("https://www.fanfiction.net/s/...") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MeridianCyan,
                                unfocusedBorderColor = GlassBorderSubtle
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sidebar_quick_link_url_input")
                        )
                        OutlinedTextField(
                            value = newLinkTitle,
                            onValueChange = { newLinkTitle = it },
                            label = { Text("Display Title (Optional)") },
                            placeholder = { Text("e.g., Chapter 1 or World Wiki Home") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AstrolabeGold,
                                unfocusedBorderColor = GlassBorderSubtle
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sidebar_quick_link_title_input")
                        )
                        Button(
                            onClick = {
                                if (newLinkUrl.isNotBlank()) {
                                    onSaveQuickLink(newLinkUrl.trim(), newLinkTitle.trim())
                                    newLinkUrl = ""
                                    newLinkTitle = ""
                                    showAddForm = false
                                }
                            },
                            enabled = newLinkUrl.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ConcordatEmerald,
                                contentColor = ObsidianNight
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("sidebar_confirm_save_link_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save to Sidebar", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Source Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                    label = { Text("All (${savedLinks.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AstrolabeGold.copy(alpha = 0.22f),
                        selectedLabelColor = AstrolabeGold
                    )
                )
                listOf(
                    ExternalSourceKind.PERSONAL_WIKI to "Wikis",
                    ExternalSourceKind.GOOGLE_DOCS to "Docs",
                    ExternalSourceKind.FANFICTION_NET to "Stories"
                ).forEach { (kind, label) ->
                    val count = savedLinks.count { it.sourceKind == kind }
                    val accent = sourceKindAccent(kind)
                    FilterChip(
                        selected = selectedFilter == kind,
                        onClick = { selectedFilter = if (selectedFilter == kind) null else kind },
                        label = { Text("$label ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.22f),
                            selectedLabelColor = accent
                        )
                    )
                }
            }

            HorizontalDivider(color = GlassBorderSubtle)

            // Saved Links List or Friendly Empty State
            if (filteredLinks.isEmpty()) {
                Surface(
                    color = ElevatedCodexCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GlassBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = MeridianCyan,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = if (savedLinks.isEmpty()) {
                                "No Saved External Links Yet"
                            } else {
                                "No Matching Links in This Filter"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = ParchmentWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Save personal wiki URLs, Google Docs, or FanFiction.net stories here to read them anytime in the built-in WebView.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedStarlight
                        )
                        if (savedLinks.isEmpty()) {
                            OutlinedButton(
                                onClick = { showAddForm = true },
                                border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Add Your First Wiki or Story Link", color = MeridianCyan)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("saved_external_links_list"),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredLinks, key = { "${it.nodeId}_${it.url}" }) { item ->
                        SavedExternalLinkCard(
                            item = item,
                            onOpenInWebView = { onOpenLinkInWebView(item) },
                            onJumpToNode = { onJumpToNode(item.node) },
                            onDelete = { onDeleteLinkNode(item.node) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedExternalLinkCard(
    item: SavedExternalLink,
    onOpenInWebView: () -> Unit,
    onJumpToNode: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = sourceKindAccent(item.sourceKind)
    val icon = sourceKindIcon(item.sourceKind)

    Surface(
        color = ElevatedCodexCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenInWebView() }
            .testTag("saved_link_card_${item.nodeId}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = item.providerLabel,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = ParchmentWhite,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.providerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedStarlight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = accent.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .clickable { onOpenInWebView() }
                        .testTag("open_link_webview_${item.nodeId}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open in In-App WebView",
                            tint = accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Open in WebView",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onJumpToNode,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Hub,
                            contentDescription = "View Lore Node on Graph",
                            tint = AstrolabeGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Remove Saved Link Node",
                            tint = CrimsonRift,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact embedded list component shown in the Wiki tab so saved external wikis & stories
 * are immediately browsable and clickable without needing to open the sidebar first.
 */
@Composable
fun SavedExternalLinksInlineSection(
    savedLinks: List<SavedExternalLink>,
    onOpenLinkInWebView: (SavedExternalLink) -> Unit,
    onOpenSidebar: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (savedLinks.isEmpty()) return

    Surface(
        color = DeepTwilightSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("wiki_saved_external_links_section")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bookmark,
                        contentDescription = null,
                        tint = AstrolabeGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Saved External Wikis & Stories (${savedLinks.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = ParchmentWhite,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    color = AstrolabeGold.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .clickable { onOpenSidebar() }
                        .testTag("wiki_open_links_sidebar_chip")
                ) {
                    Text(
                        text = "All Links ›",
                        style = MaterialTheme.typography.labelSmall,
                        color = AstrolabeGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                savedLinks.take(8).forEach { link ->
                    val accent = sourceKindAccent(link.sourceKind)
                    val icon = sourceKindIcon(link.sourceKind)
                    Surface(
                        color = ElevatedCodexCard,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .width(210.dp)
                            .clickable { onOpenLinkInWebView(link) }
                            .testTag("wiki_inline_saved_link_${link.nodeId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = link.providerLabel,
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = link.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ParchmentWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${link.providerLabel} • Tap to read",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open in WebView",
                                tint = MutedStarlight,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
