package io.summerwarrior.loreweaver.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.summerwarrior.loreweaver.R
import io.summerwarrior.loreweaver.auth.DiscordOAuthCallbackResult
import io.summerwarrior.loreweaver.auth.signOut
import io.summerwarrior.loreweaver.data.ai.AndroidSecureAiKeyVault
import io.summerwarrior.loreweaver.data.ai.BrainstormPromptMode
import io.summerwarrior.loreweaver.data.ai.LoreAiService
import io.summerwarrior.loreweaver.data.ai.OmniAiHub
import io.summerwarrior.loreweaver.data.model.ConsistencyAudit
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.model.NodeCategory
import io.summerwarrior.loreweaver.data.repository.LoreRepository
import io.summerwarrior.loreweaver.ui.components.AiChatBottomSheet
import io.summerwarrior.loreweaver.ui.components.BrainstormPromptDialog
import io.summerwarrior.loreweaver.ui.components.CreateLinkDialog
import io.summerwarrior.loreweaver.ui.components.D3LoreNetworkGraph
import io.summerwarrior.loreweaver.ui.components.ExternalSourceImportDialog
import io.summerwarrior.loreweaver.ui.components.LoreNetworkGraphVisualizer
import io.summerwarrior.loreweaver.ui.components.NewStoryDialog
import io.summerwarrior.loreweaver.ui.components.NodeEditorDialog
import io.summerwarrior.loreweaver.ui.components.NotebookImportDialog
import io.summerwarrior.loreweaver.ui.components.OmniAiSettingsDialog
import io.summerwarrior.loreweaver.ui.components.PublishWorldBibleDialog
import io.summerwarrior.loreweaver.ui.components.SavedExternalLinksSidebarPanel
import io.summerwarrior.loreweaver.ui.components.SourceWebViewImporterDialog
import io.summerwarrior.loreweaver.ui.components.extractSavedExternalLinks
import io.summerwarrior.loreweaver.ui.components.isNetworkAvailable
import io.summerwarrior.loreweaver.ui.theme.MeridianCyan
import androidx.compose.material.icons.filled.DeleteOutline
import io.summerwarrior.loreweaver.ui.theme.CrimsonRift
import kotlin.math.roundToInt
import io.summerwarrior.loreweaver.ui.theme.ArcaneViolet
import io.summerwarrior.loreweaver.ui.theme.AstrolabeGold
import io.summerwarrior.loreweaver.ui.theme.ConcordatEmerald
import io.summerwarrior.loreweaver.ui.theme.DeepTwilightSurface
import io.summerwarrior.loreweaver.ui.theme.DiscordBlurple
import io.summerwarrior.loreweaver.ui.theme.ElevatedCodexCard
import io.summerwarrior.loreweaver.ui.theme.GlassBorderSubtle
import io.summerwarrior.loreweaver.ui.theme.MutedStarlight
import io.summerwarrior.loreweaver.ui.theme.ObsidianNight
import io.summerwarrior.loreweaver.ui.theme.ParchmentWhite
import io.summerwarrior.loreweaver.ui.viewmodel.BrainstormPromptUiState
import io.summerwarrior.loreweaver.ui.viewmodel.DataUiState
import io.summerwarrior.loreweaver.ui.viewmodel.LoreWeaverViewModel

enum class WorkspaceDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    NODE_CANVAS("node_canvas", "Graph", Icons.Default.Hub),
    CODEX_TIMELINE("codex_timeline", "Wiki", Icons.Default.MenuBook),
    CONSISTENCY_CHAT("consistency_chat", "Lore Chat", Icons.Default.Forum),
    AI_STUDIO("ai_studio", "AI Tools", Icons.Default.AutoAwesome),
    ACCOUNT_HUB("account_hub", "Identity", Icons.Default.Person)
}

@Composable
fun LoreWeaverWorkspace(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    initialOpenDiscordHub: Boolean = false,
    isOfflineMode: Boolean = false,
    discordCallbackResult: DiscordOAuthCallbackResult? = null,
    onConsumeDiscordCallbackResult: () -> Unit = {},
    onExitOfflineMode: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: LoreWeaverViewModel = viewModel(
        key = "${currentUserId}_offline_${isOfflineMode}",
        factory = LoreWeaverViewModel.provideFactory(
            repository = LoreRepository(
                context = context,
                offlineMode = isOfflineMode
            ),
            aiService = LoreAiService(
                omniAiHub = OmniAiHub(
                    keyVault = AndroidSecureAiKeyVault(context)
                )
            ),
            currentUserId = currentUserId,
            displayName = userDisplayName,
            email = userEmail
        )
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val nodesState by viewModel.nodesState.collectAsStateWithLifecycle()
    val linksState by viewModel.linksState.collectAsStateWithLifecycle()
    val auditsState by viewModel.auditsState.collectAsStateWithLifecycle()

    val selectedWorld by viewModel.selectedWorld.collectAsStateWithLifecycle()
    val customStoryNames by viewModel.customStoryNames.collectAsStateWithLifecycle()
    val selectedCategoryFilter by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedNodeId by viewModel.selectedNodeId.collectAsStateWithLifecycle()
    val linkingSourceNodeId by viewModel.linkingSourceNodeId.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedModel.collectAsStateWithLifecycle()
    val omniAiConfig by viewModel.omniAiConfig.collectAsStateWithLifecycle()
    val aiTaskState by viewModel.aiTaskState.collectAsStateWithLifecycle()
    val nodeEntryCheckState by viewModel.nodeEntryCheckState.collectAsStateWithLifecycle()
    val dialogRealWorldImportState by viewModel.dialogRealWorldImportState.collectAsStateWithLifecycle()
    val externalSourceHubState by viewModel.externalSourceHubState.collectAsStateWithLifecycle()
    val brainstormPromptState by viewModel.brainstormPromptState.collectAsStateWithLifecycle()
    val categoryColorOverrides by viewModel.categoryColorOverrides.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val chatMessagesByWorld by viewModel.chatMessagesByWorld.collectAsStateWithLifecycle()
    val isChatStreaming by viewModel.isChatStreaming.collectAsStateWithLifecycle()
    val chatFocusNodeId by viewModel.chatFocusNodeId.collectAsStateWithLifecycle()

    var currentDestination by remember {
        mutableStateOf(
            if (initialOpenDiscordHub) WorkspaceDestination.ACCOUNT_HUB else WorkspaceDestination.NODE_CANVAS
        )
    }

    val colorPrefs = remember(context, currentUserId) {
        context.getSharedPreferences("loreweaver_node_colors_$currentUserId", Context.MODE_PRIVATE)
    }
    var hasHydratedColorPrefs by remember(currentUserId) { mutableStateOf(false) }

    LaunchedEffect(currentUserId) {
        val loaded = buildMap<NodeCategory, String> {
            NodeCategory.entries.forEach { cat ->
                val savedHex = colorPrefs.getString(cat.name, null)
                if (!savedHex.isNullOrBlank()) {
                    put(cat, savedHex)
                }
            }
        }
        viewModel.hydrateCategoryColorOverrides(loaded)
        hasHydratedColorPrefs = true
    }

    LaunchedEffect(categoryColorOverrides, hasHydratedColorPrefs) {
        if (!hasHydratedColorPrefs) return@LaunchedEffect
        val editor = colorPrefs.edit().clear()
        categoryColorOverrides.forEach { (cat, hex) ->
            editor.putString(cat.name, hex)
        }
        editor.apply()
    }

    LaunchedEffect(initialOpenDiscordHub, discordCallbackResult) {
        if (initialOpenDiscordHub || discordCallbackResult != null) {
            currentDestination = WorkspaceDestination.ACCOUNT_HUB
        }
    }

    // BackHandler on secondary destinations to return to primary Node Canvas
    if (currentDestination != WorkspaceDestination.NODE_CANVAS) {
        BackHandler {
            currentDestination = WorkspaceDestination.NODE_CANVAS
        }
    }

    val allNodes: List<LoreNode> = (nodesState as? DataUiState.Success)?.data.orEmpty()
    val allLinks: List<LoreLink> = (linksState as? DataUiState.Success)?.data.orEmpty()
    val allAudits: List<ConsistencyAudit> = (auditsState as? DataUiState.Success)?.data.orEmpty()
    val userProfile = (profileState as? DataUiState.Success)?.data

    val removedTemplateWorlds = remember {
        setOf("Aethelgard", "Cyber-Veridia", "Solstice Reach")
    }

    val availableWorlds = remember(allNodes, customStoryNames, selectedWorld) {
        val nodeWorlds = allNodes
            .map { it.worldName.trim() }
            .filter { it.isNotBlank() && it !in removedTemplateWorlds }
        (customStoryNames + nodeWorlds + listOf(selectedWorld))
            .filter { it.isNotBlank() }
            .distinct()
    }

    val worldNodes = remember(allNodes, selectedWorld) {
        allNodes.filter { it.worldName.equals(selectedWorld, ignoreCase = true) }
    }
    val worldLinks = remember(allLinks, selectedWorld) {
        allLinks.filter { it.worldName.equals(selectedWorld, ignoreCase = true) }
    }
    val worldAudits = remember(allAudits, selectedWorld) {
        allAudits.filter { it.worldName.equals(selectedWorld, ignoreCase = true) }
    }
    val savedExternalLinks = remember(worldNodes) {
        extractSavedExternalLinks(worldNodes)
    }

    var showNodeDialog by remember { mutableStateOf(false) }
    var showNewStoryDialog by remember { mutableStateOf(false) }
    var showAiChatSheet by remember { mutableStateOf(false) }
    var showExternalSourceDialog by remember { mutableStateOf(false) }
    var showBrainstormPromptDialog by remember { mutableStateOf(false) }
    var showPublishWorldBibleDialog by remember { mutableStateOf(false) }
    var showNotebookImportDialog by remember { mutableStateOf(false) }
    var showOmniAiSettingsDialog by remember { mutableStateOf(false) }
    var showLinksSidebar by remember { mutableStateOf(false) }
    var useD3GraphView by remember(isOfflineMode) {
        mutableStateOf(!isOfflineMode && isNetworkAvailable(context))
    }
    var activeWebViewLink by remember { mutableStateOf<Pair<String, String>?>(null) }
    var editingNode by remember { mutableStateOf<LoreNode?>(null) }
    var pendingLinkPair by remember { mutableStateOf<Pair<LoreNode, LoreNode>?>(null) }
    var editingLink by remember { mutableStateOf<LoreLink?>(null) }
    var pendingWikiArticleNodeId by remember { mutableStateOf<String?>(null) }
    var pendingDiscoveryFocusNode by remember { mutableStateOf<LoreNode?>(null) }
    var pendingClusterFocusNode by remember { mutableStateOf<LoreNode?>(null) }

    if (showLinksSidebar) {
        BackHandler {
            showLinksSidebar = false
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedScreen = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianNight,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                WorkspaceTopHeader(
                    selectedWorld = selectedWorld,
                    availableWorlds = availableWorlds,
                    nodeCount = worldNodes.size,
                    linkCount = worldLinks.size,
                    savedExternalLinkCount = savedExternalLinks.size,
                    isLinksSidebarOpen = showLinksSidebar,
                    isOfflineMode = isOfflineMode,
                    selectedModelTitle = selectedModel.displayTitle,
                    discordHandle = if (userProfile?.discordConnected == true) userProfile.discordHandle else null,
                    onSelectWorld = { viewModel.selectWorld(it) },
                    onCreateNewStory = { showNewStoryDialog = true },
                    onClearCurrentStory = { viewModel.deleteCurrentStory() },
                    onOpenBrainstormPrompt = {
                        showBrainstormPromptDialog = true
                        if (brainstormPromptState is BrainstormPromptUiState.Idle) {
                            val selectedFocus = worldNodes.firstOrNull { it.id == selectedNodeId }
                            viewModel.generateBrainstormPrompts(
                                nodes = worldNodes,
                                links = worldLinks,
                                mode = BrainstormPromptMode.MIXED,
                                focusNode = selectedFocus
                            )
                        }
                    },
                    onToggleLinksSidebar = { showLinksSidebar = !showLinksSidebar },
                    onOpenModelStudio = { currentDestination = WorkspaceDestination.AI_STUDIO },
                    onOpenDiscordHub = { currentDestination = WorkspaceDestination.ACCOUNT_HUB }
                )
            },
            floatingActionButton = {
                if (currentDestination == WorkspaceDestination.NODE_CANVAS ||
                    currentDestination == WorkspaceDestination.CODEX_TIMELINE
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExtendedFloatingActionButton(
                            onClick = { showAiChatSheet = true },
                            containerColor = DeepTwilightSurface,
                            contentColor = MeridianCyan,
                            icon = { Icon(Icons.Default.Forum, contentDescription = "Open AI Connection Chat Sheet") },
                            text = { Text("AI Link Chat", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("open_ai_chat_sheet_fab")
                        )

                        ExtendedFloatingActionButton(
                            onClick = {
                                editingNode = null
                                viewModel.clearNodeEntryCheckState()
                                viewModel.clearDialogRealWorldImportState()
                                showNodeDialog = true
                            },
                            containerColor = AstrolabeGold,
                            contentColor = ObsidianNight,
                            icon = { Icon(Icons.Default.Add, contentDescription = "Add Lore Node") },
                            text = { Text("New Node", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("add_lore_node_fab")
                        )
                    }
                }
            },
            bottomBar = {
                if (!isExpandedScreen) {
                    NavigationBar(
                        containerColor = DeepTwilightSurface,
                        tonalElevation = 8.dp,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        WorkspaceDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ObsidianNight,
                                    selectedTextColor = AstrolabeGold,
                                    indicatorColor = AstrolabeGold,
                                    unselectedIconColor = MutedStarlight,
                                    unselectedTextColor = MutedStarlight
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpandedScreen) {
                    NavigationRail(
                        containerColor = DeepTwilightSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        WorkspaceDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = currentDestination == dest,
                                onClick = { currentDestination = dest },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    // Transient Feedback Banner
                    AnimatedVisibility(visible = !bannerMessage.isNullOrBlank()) {
                        Surface(
                            color = ElevatedCodexCard,
                            border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = bannerMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ParchmentWhite,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.clearBannerMessage() },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Dismiss Banner",
                                        tint = MutedStarlight,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        when (currentDestination) {
                            WorkspaceDestination.NODE_CANVAS -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    // Graph Engine Mode Switcher: D3.js Interactive Network vs. Native Canvas Editor
                                    Surface(
                                        color = DeepTwilightSurface,
                                        border = BorderStroke(1.dp, GlassBorderSubtle),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = if (useD3GraphView) MeridianCyan.copy(alpha = 0.22f) else ObsidianNight.copy(alpha = 0.6f),
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (useD3GraphView) MeridianCyan else GlassBorderSubtle
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { useD3GraphView = true }
                                                    .testTag("graph_mode_d3_button")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Hub,
                                                        contentDescription = null,
                                                        tint = if (useD3GraphView) MeridianCyan else MutedStarlight,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "D3 Network Graph",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (useD3GraphView) MeridianCyan else MutedStarlight,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }

                                            Surface(
                                                color = if (!useD3GraphView) AstrolabeGold.copy(alpha = 0.2f) else ObsidianNight.copy(alpha = 0.6f),
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (!useD3GraphView) AstrolabeGold else GlassBorderSubtle
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { useD3GraphView = false }
                                                    .testTag("graph_mode_canvas_button")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Edit,
                                                        contentDescription = null,
                                                        tint = if (!useD3GraphView) AstrolabeGold else MutedStarlight,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "Canvas Editor",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (!useD3GraphView) AstrolabeGold else MutedStarlight,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                    ) {
                                        if (useD3GraphView) {
                                            D3LoreNetworkGraph(
                                                nodes = worldNodes,
                                                links = worldLinks,
                                                selectedNodeId = selectedNodeId,
                                                linkingSourceNodeId = linkingSourceNodeId,
                                                categoryColorOverrides = categoryColorOverrides,
                                                onSelectNode = { viewModel.selectNode(it) },
                                                onStartLinkFromNode = { viewModel.startLinkingFromNode(it) },
                                                onCompleteLinkToNode = { srcId, dstId ->
                                                    val src = worldNodes.firstOrNull { it.id == srcId }
                                                    val dst = worldNodes.firstOrNull { it.id == dstId }
                                                    if (src != null && dst != null) {
                                                        pendingLinkPair = src to dst
                                                    }
                                                },
                                                onEditNode = { node ->
                                                    editingNode = node
                                                    showNodeDialog = true
                                                },
                                                onEditLink = { link ->
                                                    editingLink = link
                                                },
                                                onOpenWikiArticle = { node ->
                                                    pendingWikiArticleNodeId = node.id
                                                    currentDestination = WorkspaceDestination.CODEX_TIMELINE
                                                },
                                                onChatConsistencyForNode = { node ->
                                                    viewModel.setChatFocusNode(node.id)
                                                    showAiChatSheet = true
                                                },
                                                onCreateFirstNode = {
                                                    editingNode = null
                                                    viewModel.clearNodeEntryCheckState()
                                                    viewModel.clearDialogRealWorldImportState()
                                                    showNodeDialog = true
                                                },
                                                onAssignCategoryColor = { cat, hex ->
                                                    viewModel.assignCategoryColor(cat, hex, worldNodes)
                                                },
                                                onApplyCategoryColorPreset = { presetName, palette ->
                                                    viewModel.applyCategoryColorPreset(presetName, palette, worldNodes)
                                                },
                                                onResetCategoryColors = {
                                                    viewModel.resetCategoryColors(worldNodes)
                                                },
                                                onUpdateNodeColor = { node, hex ->
                                                    viewModel.updateNodeColor(node, hex)
                                                },
                                                onSwitchToCanvasEditor = {
                                                    useD3GraphView = false
                                                }
                                            )
                                        } else {
                                            LoreNetworkGraphVisualizer(
                                                nodes = worldNodes,
                                                links = worldLinks,
                                                selectedNodeId = selectedNodeId,
                                                linkingSourceNodeId = linkingSourceNodeId,
                                                categoryColorOverrides = categoryColorOverrides,
                                                onSelectNode = { viewModel.selectNode(it) },
                                                onNodeDragged = { id, x, y -> viewModel.moveNodeOnCanvas(id, x, y) },
                                                onCommitBatchLayout = { offsetMap ->
                                                    viewModel.commitBatchNodeCoordinates(
                                                        offsetMap.mapValues { (_, off) ->
                                                            off.x.roundToInt().toLong() to off.y.roundToInt().toLong()
                                                        }
                                                    )
                                                },
                                                onStartLinkFromNode = { viewModel.startLinkingFromNode(it) },
                                                onCompleteLinkToNode = { srcId, dstId ->
                                                    val src = worldNodes.firstOrNull { it.id == srcId }
                                                    val dst = worldNodes.firstOrNull { it.id == dstId }
                                                    if (src != null && dst != null) {
                                                        pendingLinkPair = src to dst
                                                    }
                                                },
                                                onEditNode = { node ->
                                                    editingNode = node
                                                    showNodeDialog = true
                                                },
                                                onDeleteNode = { node ->
                                                    viewModel.deleteLoreNode(node.id, worldLinks)
                                                },
                                                onEditLink = { link ->
                                                    editingLink = link
                                                },
                                                onDeleteLink = { linkId ->
                                                    viewModel.deleteLoreLink(linkId)
                                                },
                                                onOpenWikiArticle = { node ->
                                                    pendingWikiArticleNodeId = node.id
                                                    currentDestination = WorkspaceDestination.CODEX_TIMELINE
                                                },
                                                onAiSuggestLinksForNode = { node ->
                                                    pendingDiscoveryFocusNode = node
                                                    currentDestination = WorkspaceDestination.AI_STUDIO
                                                    viewModel.analyzeTextEntriesForConnections(
                                                        nodes = worldNodes,
                                                        links = worldLinks,
                                                        textEntryToAnalyze = "${node.title} (${node.subtitle}, ${node.eraTag}): ${node.summary} Traits: ${node.traits}",
                                                        focusNode = node
                                                    )
                                                },
                                                onChatConsistencyForNode = { node ->
                                                    viewModel.setChatFocusNode(node.id)
                                                    showAiChatSheet = true
                                                },
                                                onExpandVividClusterForNode = { node ->
                                                    pendingClusterFocusNode = node
                                                    currentDestination = WorkspaceDestination.AI_STUDIO
                                                    viewModel.generateVividLoreCluster(
                                                        nodes = worldNodes,
                                                        links = worldLinks,
                                                        writerPrompt = "Expand vivid sensory atmosphere, local species, cultural traditions, technology/magic, and hidden conflicts anchored around ${node.title}.",
                                                        focusNode = node
                                                    )
                                                },
                                                onAssignCategoryColor = { cat, hex ->
                                                    viewModel.assignCategoryColor(cat, hex, worldNodes)
                                                },
                                                onResetCategoryColors = {
                                                    viewModel.resetCategoryColors(worldNodes)
                                                },
                                                onUpdateNodeColor = { node, hex ->
                                                    viewModel.updateNodeColor(node, hex)
                                                },
                                                onCreateNewStory = { showNewStoryDialog = true },
                                                onCreateFirstNode = {
                                                    editingNode = null
                                                    viewModel.clearNodeEntryCheckState()
                                                    viewModel.clearDialogRealWorldImportState()
                                                    showNodeDialog = true
                                                },
                                                onQuickCreateNodeOnCanvas = { nodeType, title, subtitle, summary, traits, canvasX, canvasY, connectToId, relLabel, relType ->
                                                    viewModel.createLoreNode(
                                                        nodeType = nodeType,
                                                        title = title,
                                                        subtitle = subtitle,
                                                        summary = summary,
                                                        eraTag = "",
                                                        traits = traits,
                                                        status = "Canon",
                                                        canvasX = canvasX,
                                                        canvasY = canvasY,
                                                        connectToNodeId = connectToId,
                                                        relationLabel = relLabel,
                                                        relationType = relType
                                                    )
                                                },
                                                onQuickConnectNodes = { srcId, dstId, relLabel, relType ->
                                                    viewModel.createLoreLink(
                                                        sourceNodeId = srcId,
                                                        targetNodeId = dstId,
                                                        relationLabel = relLabel,
                                                        relationType = relType,
                                                        notes = "Connected directly on story canvas"
                                                    )
                                                },
                                                dialogRealWorldImportState = dialogRealWorldImportState,
                                                onImportRealWorldSource = { queryOrUrl, supplementaryExcerpt, preferredCategory ->
                                                    viewModel.importAndHarmonizeRealWorldSourceForDialog(
                                                        existingNodes = worldNodes,
                                                        existingLinks = worldLinks,
                                                        queryOrUrl = queryOrUrl,
                                                        supplementaryExcerpt = supplementaryExcerpt,
                                                        preferredCategory = preferredCategory
                                                    )
                                                },
                                                onClearImportState = { viewModel.clearDialogRealWorldImportState() }
                                            )
                                        }
                                    }
                                }
                            }

                            WorkspaceDestination.CODEX_TIMELINE -> {
                                CodexTimelineScreen(
                                    nodes = worldNodes,
                                    links = worldLinks,
                                    selectedCategoryFilter = selectedCategoryFilter,
                                    searchQuery = searchQuery,
                                    initialArticleNodeId = pendingWikiArticleNodeId,
                                    onClearInitialArticle = { pendingWikiArticleNodeId = null },
                                    onCategoryFilterChanged = { viewModel.setCategoryFilter(it) },
                                    onSearchQueryChanged = { viewModel.setSearchQuery(it) },
                                    onEditNode = { node ->
                                        editingNode = node
                                        showNodeDialog = true
                                    },
                                    onDeleteNode = { node ->
                                        viewModel.deleteLoreNode(node.id, worldLinks)
                                    },
                                    onJumpToNodeOnCanvas = { nodeId ->
                                        viewModel.selectNode(nodeId)
                                        currentDestination = WorkspaceDestination.NODE_CANVAS
                                    },
                                    onQuickLinkFromNode = { node ->
                                        viewModel.startLinkingFromNode(node.id)
                                        currentDestination = WorkspaceDestination.NODE_CANVAS
                                    },
                                    onEditLink = { link ->
                                        editingLink = link
                                    },
                                    onDeleteLink = { linkId ->
                                        viewModel.deleteLoreLink(linkId)
                                    },
                                    onAiSuggestLinksForNode = { node ->
                                        pendingDiscoveryFocusNode = node
                                        currentDestination = WorkspaceDestination.AI_STUDIO
                                        viewModel.analyzeTextEntriesForConnections(
                                            nodes = worldNodes,
                                            links = worldLinks,
                                            textEntryToAnalyze = "${node.title} (${node.subtitle}, ${node.eraTag}): ${node.summary} Traits: ${node.traits}",
                                            focusNode = node
                                        )
                                    },
                                    onCreateNewProject = { showNewStoryDialog = true },
                                    onOpenExternalSourceImport = {
                                        viewModel.clearExternalSourceHubState()
                                        showExternalSourceDialog = true
                                    },
                                    onOpenUrlInWebView = { title, url ->
                                        activeWebViewLink = title to url
                                    },
                                    onOpenLinksSidebar = { showLinksSidebar = true },
                                    onOpenPublishWorldBible = { showPublishWorldBibleDialog = true },
                                    onOpenNotebookImport = { showNotebookImportDialog = true }
                                )
                            }

                            WorkspaceDestination.AI_STUDIO -> {
                                AiConsistencyStudioScreen(
                                    selectedModel = selectedModel,
                                    aiTaskState = aiTaskState,
                                    nodes = worldNodes,
                                    links = worldLinks,
                                    pastAudits = worldAudits,
                                    initialActiveTab = when {
                                        pendingClusterFocusNode != null -> 6
                                        pendingDiscoveryFocusNode != null -> 1
                                        else -> 0
                                    },
                                    initialFocusNodeForDiscovery = pendingDiscoveryFocusNode,
                                    onClearInitialDiscoveryFocus = { pendingDiscoveryFocusNode = null },
                                    initialFocusNodeForCluster = pendingClusterFocusNode,
                                    onClearInitialClusterFocus = { pendingClusterFocusNode = null },
                                    onSelectModel = { viewModel.selectAiModel(it) },
                                    onRunConsistencyAudit = { query ->
                                        viewModel.runAiConsistencyAudit(worldNodes, worldLinks, query)
                                    },
                                    onAnalyzeTextForConnections = { textEntry, focusNode ->
                                        viewModel.analyzeTextEntriesForConnections(
                                            nodes = worldNodes,
                                            links = worldLinks,
                                            textEntryToAnalyze = textEntry,
                                            focusNode = focusNode
                                        )
                                    },
                                    onGenerateNodeDraft = { prompt, cat ->
                                        viewModel.generateAiLoreNodeDraft(worldNodes, worldLinks, prompt, cat)
                                    },
                                    onGenerateVividCluster = { prompt, focusNode ->
                                        viewModel.generateVividLoreCluster(
                                            nodes = worldNodes,
                                            links = worldLinks,
                                            writerPrompt = prompt,
                                            focusNode = focusNode
                                        )
                                    },
                                    onCommitVividCluster = { cluster ->
                                        viewModel.commitVividLoreCluster(
                                            cluster = cluster,
                                            currentNodes = worldNodes,
                                            existingLinks = worldLinks
                                        )
                                        currentDestination = WorkspaceDestination.NODE_CANVAS
                                    },
                                    onImportRealWorldSource = { queryOrUrl, supplementaryNotes, adaptationDirective, preferredCategory ->
                                        viewModel.importAndHarmonizeRealWorldSourceForStudio(
                                            existingNodes = worldNodes,
                                            existingLinks = worldLinks,
                                            queryOrUrl = queryOrUrl,
                                            supplementaryNotes = supplementaryNotes,
                                            adaptationDirective = adaptationDirective,
                                            preferredCategory = preferredCategory
                                        )
                                    },
                                    onCommitHarmonizedRealWorldImport = { result, applyHarmonizations ->
                                        viewModel.commitHarmonizedRealWorldImport(
                                            result = result,
                                            currentNodes = worldNodes,
                                            existingLinks = worldLinks,
                                            applyPostInputHarmonizations = applyHarmonizations
                                        )
                                        currentDestination = WorkspaceDestination.NODE_CANVAS
                                    },
                                    onApplySinglePostInputHarmonization = { harmonization ->
                                        viewModel.applySinglePostInputHarmonization(harmonization, worldNodes)
                                    },
                                    onCommitNodeDraft = { draft ->
                                        viewModel.commitGeneratedNodeDraft(draft, worldNodes)
                                        currentDestination = WorkspaceDestination.NODE_CANVAS
                                    },
                                    onSynthesizeUniversalScience = { domainTitle, directive, axioms ->
                                        viewModel.synthesizeUniversalScienceAndLore(
                                            nodes = worldNodes,
                                            links = worldLinks,
                                            domainTitle = domainTitle,
                                            writerDirective = directive,
                                            customAxiomsOrConstants = axioms
                                        )
                                    },
                                    onCommitUniversalScience = { result ->
                                        viewModel.commitUniversalScienceSynthesis(
                                            synthesis = result,
                                            currentNodes = worldNodes,
                                            existingLinks = worldLinks
                                        )
                                        currentDestination = WorkspaceDestination.NODE_CANVAS
                                    },
                                    onApplySuggestedLink = { suggestion ->
                                        viewModel.applySuggestedGraphLink(suggestion, worldNodes)
                                    },
                                    onApplyAllSuggestedLinks = { suggestions ->
                                        viewModel.applyAllSuggestedGraphLinks(
                                            suggestions = suggestions,
                                            currentNodes = worldNodes,
                                            existingLinks = worldLinks
                                        )
                                    },
                                    onStreamLoreCoWriter = { prompt ->
                                        viewModel.streamAiLorePassage(worldNodes, worldLinks, prompt)
                                    },
                                    onOpenExternalSourceImporter = {
                                        viewModel.clearExternalSourceHubState()
                                        showExternalSourceDialog = true
                                    },
                                    onOpenBrainstormPrompt = {
                                        showBrainstormPromptDialog = true
                                        if (brainstormPromptState is BrainstormPromptUiState.Idle) {
                                            val selectedFocus = worldNodes.firstOrNull { it.id == selectedNodeId }
                                            viewModel.generateBrainstormPrompts(
                                                nodes = worldNodes,
                                                links = worldLinks,
                                                mode = BrainstormPromptMode.MIXED,
                                                focusNode = selectedFocus
                                            )
                                        }
                                    },
                                    onClearAiState = { viewModel.clearAiTaskState() }
                                )
                            }

                            WorkspaceDestination.CONSISTENCY_CHAT -> {
                                LoreConsistencyChatScreen(
                                    worldName = selectedWorld,
                                    nodes = worldNodes,
                                    links = worldLinks,
                                    messages = chatMessagesByWorld[selectedWorld].orEmpty(),
                                    selectedModel = selectedModel,
                                    isStreaming = isChatStreaming,
                                    focusNodeId = chatFocusNodeId,
                                    onSelectModel = { viewModel.selectAiModel(it) },
                                    onSelectFocusNode = { viewModel.setChatFocusNode(it) },
                                    onSendMessage = { message, focusNode ->
                                        viewModel.sendLoreConsistencyChatMessage(
                                            userQuestion = message,
                                            nodes = worldNodes,
                                            links = worldLinks,
                                            focusNode = focusNode
                                        )
                                    },
                                    onClearChat = { viewModel.clearWorldChat(selectedWorld) },
                                    onJumpToCanvas = { currentDestination = WorkspaceDestination.NODE_CANVAS }
                                )
                            }

                            WorkspaceDestination.ACCOUNT_HUB -> {
                                AccountIdentityScreen(
                                    userProfile = userProfile,
                                    googleEmail = userEmail,
                                    googleDisplayName = userDisplayName,
                                    nodes = worldNodes,
                                    links = worldLinks,
                                    isOfflineMode = isOfflineMode,
                                    discordOAuthStatus = discordCallbackResult,
                                    onDismissDiscordOAuthStatus = onConsumeDiscordCallbackResult,
                                    onOpenPublishWorldBible = { showPublishWorldBibleDialog = true },
                                    onBindDiscord = { handle, id, guild, webhook ->
                                        viewModel.bindDiscordAccount(handle, id, guild, webhook)
                                    },
                                    onUnlinkDiscord = {
                                        viewModel.unlinkDiscordAccount()
                                    },
                                    onShareToDiscordWebhook = { url ->
                                        viewModel.shareWorldDigestToDiscordWebhook(url, worldNodes, worldLinks)
                                    },
                                    onSignOut = {
                                        if (isOfflineMode) {
                                            onExitOfflineMode()
                                        } else {
                                            signOut(
                                                credentialManager = credentialManager,
                                                scope = scope
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // Docked Right Sidebar on Tablets / Foldables / Wide Screens
                if (isExpandedScreen) {
                    AnimatedVisibility(
                        visible = showLinksSidebar,
                        enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                        exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
                    ) {
                        SavedExternalLinksSidebarPanel(
                            worldName = selectedWorld,
                            savedLinks = savedExternalLinks,
                            onOpenLinkInWebView = { link ->
                                activeWebViewLink = link.title to link.url
                            },
                            onSaveQuickLink = { url, customTitle ->
                                viewModel.saveExternalBookmarkLink(url, customTitle, worldNodes)
                            },
                            onOpenFullImporter = {
                                viewModel.clearExternalSourceHubState()
                                showExternalSourceDialog = true
                            },
                            onOpenNotebookImport = {
                                showNotebookImportDialog = true
                            },
                            omniAiConfig = omniAiConfig,
                            onOpenOmniAiSettings = {
                                showOmniAiSettingsDialog = true
                            },
                            onJumpToNode = { node ->
                                viewModel.selectNode(node.id)
                                currentDestination = WorkspaceDestination.NODE_CANVAS
                            },
                            onDeleteLinkNode = { node ->
                                viewModel.deleteLoreNode(node.id, worldLinks)
                            },
                            onClose = { showLinksSidebar = false },
                            modifier = Modifier.width(320.dp)
                        )
                    }
                }
            }
        }

        // Slide-over Right Sidebar Drawer on Compact Phone Screens
        if (!isExpandedScreen) {
            AnimatedVisibility(
                visible = showLinksSidebar,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianNight.copy(alpha = 0.65f))
                        .clickable { showLinksSidebar = false }
                )
            }
            AnimatedVisibility(
                visible = showLinksSidebar,
                enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                SavedExternalLinksSidebarPanel(
                    worldName = selectedWorld,
                    savedLinks = savedExternalLinks,
                    onOpenLinkInWebView = { link ->
                        showLinksSidebar = false
                        activeWebViewLink = link.title to link.url
                    },
                    onSaveQuickLink = { url, customTitle ->
                        viewModel.saveExternalBookmarkLink(url, customTitle, worldNodes)
                    },
                    onOpenFullImporter = {
                        showLinksSidebar = false
                        viewModel.clearExternalSourceHubState()
                        showExternalSourceDialog = true
                    },
                    onOpenNotebookImport = {
                        showLinksSidebar = false
                        showNotebookImportDialog = true
                    },
                    omniAiConfig = omniAiConfig,
                    onOpenOmniAiSettings = {
                        showLinksSidebar = false
                        showOmniAiSettingsDialog = true
                    },
                    onJumpToNode = { node ->
                        showLinksSidebar = false
                        viewModel.selectNode(node.id)
                        currentDestination = WorkspaceDestination.NODE_CANVAS
                    },
                    onDeleteLinkNode = { node ->
                        viewModel.deleteLoreNode(node.id, worldLinks)
                    },
                    onClose = { showLinksSidebar = false },
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .widthIn(max = 340.dp)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                )
            }
        }
    }

    LaunchedEffect(showNodeDialog, editingNode?.id) {
        if (showNodeDialog) {
            viewModel.clearNodeEntryCheckState()
            viewModel.clearDialogRealWorldImportState()
        }
    }

    if (showNodeDialog) {
        NodeEditorDialog(
            initialNode = editingNode,
            existingNodes = worldNodes,
            consistencyCheckState = nodeEntryCheckState,
            realWorldImportState = dialogRealWorldImportState,
            onImportRealWorldSource = { queryOrUrl, supplementaryExcerpt, preferredCategory ->
                viewModel.importAndHarmonizeRealWorldSourceForDialog(
                    existingNodes = worldNodes,
                    existingLinks = worldLinks,
                    queryOrUrl = queryOrUrl,
                    supplementaryExcerpt = supplementaryExcerpt,
                    preferredCategory = preferredCategory
                )
            },
            onImportCapturedExtract = { extract, preferredCategory ->
                viewModel.importCapturedOrFileIntoDialog(
                    sourceExtract = extract,
                    existingNodes = worldNodes,
                    existingLinks = worldLinks,
                    preferredCategory = preferredCategory
                )
            },
            onImportLocalFile = { uri, preferredCategory ->
                viewModel.importLocalFileIntoDialog(
                    context = context,
                    uri = uri,
                    existingNodes = worldNodes,
                    existingLinks = worldLinks,
                    preferredCategory = preferredCategory
                )
            },
            onCheckConsistency = { nodeType, title, subtitle, eraTag, status, traits, summary, importedSourceUrl, importedSourceExtract ->
                viewModel.checkCandidateNodeConsistency(
                    existingNodes = worldNodes,
                    existingLinks = worldLinks,
                    candidateNodeId = editingNode?.id,
                    candidateNodeType = nodeType,
                    candidateTitle = title,
                    candidateSubtitle = subtitle,
                    candidateEraTag = eraTag,
                    candidateStatus = status,
                    candidateTraits = traits,
                    candidateSummary = summary,
                    importedSourceUrl = importedSourceUrl,
                    importedSourceExtract = importedSourceExtract
                )
            },
            onDismiss = {
                viewModel.clearNodeEntryCheckState()
                viewModel.clearDialogRealWorldImportState()
                showNodeDialog = false
                editingNode = null
            },
            onSaveNode = { nodeType, title, subtitle, summary, eraTag, traits, visualTraits, speciesCode, mediaRefs, status, colorHex, connectToId, relLabel, relType ->
                val currentEditing = editingNode
                if (currentEditing == null) {
                    viewModel.createLoreNode(
                        nodeType = nodeType,
                        title = title,
                        subtitle = subtitle,
                        summary = summary,
                        eraTag = eraTag,
                        traits = traits,
                        status = status,
                        colorHex = colorHex,
                        connectToNodeId = connectToId,
                        relationLabel = relLabel,
                        relationType = relType,
                        visualTraits = visualTraits,
                        speciesCode = speciesCode,
                        mediaRefs = mediaRefs
                    )
                } else {
                    viewModel.updateLoreNode(
                        currentEditing.copy(
                            nodeType = nodeType,
                            title = title,
                            subtitle = subtitle,
                            summary = summary,
                            eraTag = eraTag,
                            traits = traits,
                            visualTraits = visualTraits,
                            speciesCode = speciesCode,
                            mediaRefs = mediaRefs,
                            status = status,
                            colorHex = colorHex
                        )
                    )
                }
                viewModel.clearNodeEntryCheckState()
                viewModel.clearDialogRealWorldImportState()
                showNodeDialog = false
                editingNode = null
            }
        )
    }

    val linkPair = pendingLinkPair
    if (linkPair != null) {
        CreateLinkDialog(
            sourceNode = linkPair.first,
            targetNode = linkPair.second,
            onDismiss = {
                pendingLinkPair = null
                viewModel.startLinkingFromNode(null)
            },
            onConfirmLink = { sourceId, targetId, label, type, notes ->
                viewModel.createLoreLink(
                    sourceNodeId = sourceId,
                    targetNodeId = targetId,
                    relationLabel = label,
                    relationType = type,
                    notes = notes
                )
                pendingLinkPair = null
            }
        )
    }

    val activeEditingLink = editingLink
    if (activeEditingLink != null) {
        val srcNode = worldNodes.firstOrNull { it.id == activeEditingLink.sourceNodeId }
        val dstNode = worldNodes.firstOrNull { it.id == activeEditingLink.targetNodeId }
        if (srcNode != null && dstNode != null) {
            CreateLinkDialog(
                sourceNode = srcNode,
                targetNode = dstNode,
                existingLink = activeEditingLink,
                onDeleteLink = {
                    viewModel.deleteLoreLink(activeEditingLink.id)
                    editingLink = null
                },
                onDismiss = { editingLink = null },
                onConfirmLink = { sourceId, targetId, label, type, notes ->
                    viewModel.updateLoreLink(
                        linkId = activeEditingLink.id,
                        sourceNodeId = sourceId,
                        targetNodeId = targetId,
                        relationLabel = label,
                        relationType = type,
                        notes = notes
                    )
                    editingLink = null
                }
            )
        } else {
            editingLink = null
        }
    }

    if (showNewStoryDialog) {
        NewStoryDialog(
            onDismiss = { showNewStoryDialog = false },
            onCreateStory = { storyTitle, initialNodeTitle, initialNodeCategory, initialNodeSubtitle, initialNodeSummary ->
                viewModel.createNewStory(
                    storyTitle = storyTitle,
                    initialNodeTitle = initialNodeTitle,
                    initialNodeCategory = initialNodeCategory,
                    initialNodeSubtitle = initialNodeSubtitle,
                    initialNodeSummary = initialNodeSummary
                )
                showNewStoryDialog = false
                currentDestination = WorkspaceDestination.NODE_CANVAS
            }
        )
    }

    if (showAiChatSheet) {
        AiChatBottomSheet(
            worldName = selectedWorld,
            nodes = worldNodes,
            links = worldLinks,
            messages = chatMessagesByWorld[selectedWorld].orEmpty(),
            selectedModel = selectedModel,
            isProcessing = isChatStreaming,
            focusNodeId = chatFocusNodeId,
            onDismiss = { showAiChatSheet = false },
            onSelectModel = { viewModel.selectAiModel(it) },
            onSelectFocusNode = { viewModel.setChatFocusNode(it) },
            onSendPrompt = { userInput, focusNode ->
                viewModel.sendChatPanelConnectionPrompt(
                    userInput = userInput,
                    nodes = worldNodes,
                    links = worldLinks,
                    focusNode = focusNode
                )
            },
            onApplySuggestedLink = { messageId, suggestion ->
                viewModel.applyChatSuggestedLink(
                    messageId = messageId,
                    suggestion = suggestion,
                    currentNodes = worldNodes,
                    existingLinks = worldLinks
                )
            },
            onApplyAllSuggestedLinks = { messageId, suggestions ->
                viewModel.applyAllChatSuggestedLinks(
                    messageId = messageId,
                    suggestions = suggestions,
                    currentNodes = worldNodes,
                    existingLinks = worldLinks
                )
            },
            onClearChat = { viewModel.clearWorldChat(selectedWorld) },
            onOpenFullChatTab = { currentDestination = WorkspaceDestination.CONSISTENCY_CHAT }
        )
    }

    if (showExternalSourceDialog) {
        ExternalSourceImportDialog(
            worldName = selectedWorld,
            existingNodeCount = worldNodes.size,
            hubState = externalSourceHubState,
            onDismiss = {
                viewModel.clearExternalSourceHubState()
                showExternalSourceDialog = false
            },
            onFetchLinkOrText = { queryOrUrl, supplementaryNotes, sourceKind ->
                viewModel.fetchExternalSourceForHub(
                    queryOrUrl = queryOrUrl,
                    supplementaryNotes = supplementaryNotes,
                    preferredSourceKind = sourceKind
                )
            },
            onImportLocalFile = { uri ->
                viewModel.importLocalDocumentForHub(context, uri)
            },
            onCapturedFromBrowser = { title, url, extractedText, provider, sourceKind ->
                viewModel.setCapturedBrowserSourceForHub(
                    title = title,
                    url = url,
                    extractedText = extractedText,
                    provider = provider,
                    sourceKind = sourceKind
                )
            },
            onSaveDirectNode = { extract, category, customTitle ->
                viewModel.saveDirectExternalSourceNode(
                    extract = extract,
                    category = category,
                    customTitle = customTitle,
                    existingNodes = worldNodes
                )
            },
            onAiHarmonizeNode = { extract, category ->
                viewModel.aiHarmonizeAndSaveExternalSourceNode(
                    extract = extract,
                    existingNodes = worldNodes,
                    existingLinks = worldLinks,
                    preferredCategory = category
                )
            },
            onAiExtractMultiNodeCluster = { extract ->
                viewModel.aiExtractMultiNodeClusterFromExternalSource(
                    extract = extract,
                    existingNodes = worldNodes,
                    existingLinks = worldLinks
                )
            },
            onResetHubState = {
                viewModel.clearExternalSourceHubState()
            }
        )
    }

    val openWebViewTarget = activeWebViewLink
    if (openWebViewTarget != null) {
        SourceWebViewImporterDialog(
            initialUrl = openWebViewTarget.second,
            readerTitle = openWebViewTarget.first,
            isReaderMode = true,
            onSaveBookmarkLink = { pageTitle, pageUrl ->
                viewModel.saveExternalBookmarkLink(pageUrl, pageTitle, worldNodes)
            },
            onDismiss = { activeWebViewLink = null },
            onCapturedSource = { title, url, extractedText, provider, sourceKind ->
                activeWebViewLink = null
                viewModel.setCapturedBrowserSourceForHub(
                    title = title,
                    url = url,
                    extractedText = extractedText,
                    provider = provider,
                    sourceKind = sourceKind
                )
                showExternalSourceDialog = true
            }
        )
    }

    if (showBrainstormPromptDialog) {
        BrainstormPromptDialog(
            worldName = selectedWorld,
            nodes = worldNodes,
            selectedModel = selectedModel,
            promptState = brainstormPromptState,
            initialFocusNodeId = selectedNodeId,
            onGeneratePrompt = { mode, focusNode, customAngle ->
                viewModel.generateBrainstormPrompts(
                    nodes = worldNodes,
                    links = worldLinks,
                    mode = mode,
                    focusNode = focusNode,
                    customAngle = customAngle
                )
            },
            onSaveIdeaAsNode = { idea ->
                viewModel.saveBrainstormIdeaAsLoreNode(idea, worldNodes)
            },
            onExploreIdeaInChat = { idea, focusNode ->
                showBrainstormPromptDialog = false
                if (focusNode != null) {
                    viewModel.setChatFocusNode(focusNode.id)
                }
                showAiChatSheet = true
                viewModel.sendChatPanelConnectionPrompt(
                    userInput = "Let's develop this brainstormed idea for $selectedWorld — \"${idea.headline}\": ${idea.writingPrompt} Suggest how to deepen it and which workspace nodes should connect.",
                    nodes = worldNodes,
                    links = worldLinks,
                    focusNode = focusNode
                )
            },
            onDismiss = {
                showBrainstormPromptDialog = false
            }
        )
    }

    if (showPublishWorldBibleDialog) {
        PublishWorldBibleDialog(
            worldName = selectedWorld,
            nodes = worldNodes,
            links = worldLinks,
            onDismiss = { showPublishWorldBibleDialog = false }
        )
    }

    if (showNotebookImportDialog) {
        NotebookImportDialog(
            worldName = selectedWorld,
            existingNodes = worldNodes,
            existingLinks = worldLinks,
            onCommitBundle = { bundle, mediaVault, onComplete ->
                viewModel.commitNotebookBundle(
                    bundle = bundle,
                    mediaVault = mediaVault,
                    existingWorldNodes = worldNodes,
                    existingWorldLinks = worldLinks,
                    onComplete = onComplete
                )
            },
            onDismiss = { showNotebookImportDialog = false }
        )
    }

    if (showOmniAiSettingsDialog) {
        OmniAiSettingsDialog(
            initialConfig = omniAiConfig,
            hasProviderApiKey = { provider -> viewModel.hasProviderApiKey(provider) },
            onSaveProviderApiKey = { provider, rawKey -> viewModel.saveProviderApiKey(provider, rawKey) },
            onClearProviderApiKey = { provider -> viewModel.clearProviderApiKey(provider) },
            onDiscoverModels = { provider, draft -> viewModel.discoverModelsForProvider(provider, draft) },
            onCreateOpenRouterPkceManager = { viewModel.createOpenRouterPkceManager() },
            onExchangeOpenRouterPkceCode = { code, verifier ->
                viewModel.exchangeOpenRouterPkceCode(code, verifier)
            },
            onTestConnection = { draft -> viewModel.testOmniAiConnection(draft) },
            onSaveConfig = { updated -> viewModel.updateOmniAiConfig(updated) },
            onDismiss = { showOmniAiSettingsDialog = false }
        )
    }
}

@Composable
private fun WorkspaceTopHeader(
    selectedWorld: String,
    availableWorlds: List<String>,
    nodeCount: Int,
    linkCount: Int,
    savedExternalLinkCount: Int,
    isLinksSidebarOpen: Boolean,
    isOfflineMode: Boolean,
    selectedModelTitle: String,
    discordHandle: String?,
    onSelectWorld: (String) -> Unit,
    onCreateNewStory: () -> Unit,
    onClearCurrentStory: () -> Unit,
    onOpenBrainstormPrompt: () -> Unit,
    onToggleLinksSidebar: () -> Unit,
    onOpenModelStudio: () -> Unit,
    onOpenDiscordHub: () -> Unit
) {
    Surface(
        color = DeepTwilightSurface,
        border = BorderStroke(1.dp, GlassBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "LoreWeaver",
                        style = MaterialTheme.typography.titleLarge,
                        color = ParchmentWhite
                    )
                    Text(
                        text = buildString {
                            append("$selectedWorld • $nodeCount Nodes • $linkCount Threads")
                            if (isOfflineMode) append(" • Offline Draft")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOfflineMode) MeridianCyan else AstrolabeGold
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Active AI Model Chip
                    Surface(
                        color = ArcaneViolet.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, ArcaneViolet.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .clickable { onOpenModelStudio() }
                            .testTag("header_ai_model_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = AstrolabeGold,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = selectedModelTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = ParchmentWhite
                            )
                        }
                    }

                    // Discord Connection Pill
                    Surface(
                        color = if (discordHandle != null) {
                            ConcordatEmerald.copy(alpha = 0.16f)
                        } else {
                            DiscordBlurple.copy(alpha = 0.18f)
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            if (discordHandle != null) ConcordatEmerald else DiscordBlurple
                        ),
                        modifier = Modifier
                            .clickable { onOpenDiscordHub() }
                            .testTag("header_discord_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (discordHandle != null) ConcordatEmerald else DiscordBlurple)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (discordHandle != null) "@${discordHandle.take(12)}" else "Link Discord",
                                style = MaterialTheme.typography.labelSmall,
                                color = ParchmentWhite
                            )
                        }
                    }
                }
            }

            // Horizontally Scrollable Quick Actions (New Lore Project, Generate Prompt, Links) + Project Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Always-visible "+ New Lore Project" CTA Button
                Surface(
                    color = ConcordatEmerald.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.3.dp, ConcordatEmerald),
                    modifier = Modifier
                        .clickable { onCreateNewStory() }
                        .testTag("new_story_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CreateNewFolder,
                            contentDescription = "Start New Lore Project",
                            tint = ConcordatEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "New Lore Project",
                            style = MaterialTheme.typography.labelSmall,
                            color = ConcordatEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Always-visible Gemini 'Generate Prompt' Brainstorming CTA
                Surface(
                    color = AstrolabeGold.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.2.dp, AstrolabeGold),
                    modifier = Modifier
                        .clickable { onOpenBrainstormPrompt() }
                        .testTag("generate_prompt_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lightbulb,
                            contentDescription = "Generate Brainstorming Prompt",
                            tint = AstrolabeGold,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Generate Prompt",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstrolabeGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Always-visible Saved External Wikis & Stories Sidebar Toggle
                Surface(
                    color = if (isLinksSidebarOpen) MeridianCyan else MeridianCyan.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.2.dp, MeridianCyan),
                    modifier = Modifier
                        .clickable { onToggleLinksSidebar() }
                        .testTag("header_saved_links_sidebar_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bookmark,
                            contentDescription = "Open Saved Wikis and Stories Sidebar",
                            tint = if (isLinksSidebarOpen) ObsidianNight else MeridianCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (savedExternalLinkCount > 0) "Links ($savedExternalLinkCount)" else "Links",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLinksSidebarOpen) ObsidianNight else MeridianCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                availableWorlds.forEach { world ->
                    FilterChip(
                        selected = selectedWorld.equals(world, ignoreCase = true),
                        onClick = { onSelectWorld(world) },
                        label = { Text(world) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AstrolabeGold.copy(alpha = 0.22f),
                            selectedLabelColor = AstrolabeGold
                        )
                    )
                }

                if (nodeCount > 0) {
                    Surface(
                        color = CrimsonRift.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CrimsonRift.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .clickable { onClearCurrentStory() }
                            .testTag("clear_story_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Clear Lore Project",
                                tint = CrimsonRift,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Clear Project",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonRift
                            )
                        }
                    }
                }
            }
        }
    }
}
