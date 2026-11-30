package io.summerwarrior.loreweaver.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.summerwarrior.loreweaver.data.ai.GeneratedLoreNodeDraft
import io.summerwarrior.loreweaver.data.ai.SuggestedGraphLink
import io.summerwarrior.loreweaver.data.model.AiModelOption
import io.summerwarrior.loreweaver.data.model.ConsistencyAudit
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
import io.summerwarrior.loreweaver.ui.theme.MeridianCyan
import io.summerwarrior.loreweaver.ui.theme.MutedStarlight
import io.summerwarrior.loreweaver.ui.theme.ObsidianNight
import io.summerwarrior.loreweaver.ui.theme.ParchmentWhite
import io.summerwarrior.loreweaver.ui.viewmodel.AiTaskState

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Science
import androidx.compose.runtime.LaunchedEffect
import io.summerwarrior.loreweaver.data.ai.HarmonizedRealWorldImportResult
import io.summerwarrior.loreweaver.data.ai.PostInputNodeHarmonization
import io.summerwarrior.loreweaver.data.ai.UniversalScienceSynthesisResult
import io.summerwarrior.loreweaver.data.ai.VividLoreClusterResult
import io.summerwarrior.loreweaver.data.model.UniversalScienceDomain
import io.summerwarrior.loreweaver.ui.components.categoryColor
import io.summerwarrior.loreweaver.ui.components.categoryIcon

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiConsistencyStudioScreen(
    selectedModel: AiModelOption,
    aiTaskState: AiTaskState,
    nodes: List<LoreNode>,
    links: List<LoreLink>,
    pastAudits: List<ConsistencyAudit>,
    initialActiveTab: Int = 0,
    initialFocusNodeForDiscovery: LoreNode? = null,
    onClearInitialDiscoveryFocus: () -> Unit = {},
    initialFocusNodeForCluster: LoreNode? = null,
    onClearInitialClusterFocus: () -> Unit = {},
    onSelectModel: (AiModelOption) -> Unit,
    onRunConsistencyAudit: (String) -> Unit,
    onAnalyzeTextForConnections: (String, LoreNode?) -> Unit = { _, _ -> },
    onImportRealWorldSource: (
        queryOrUrl: String,
        supplementaryNotes: String,
        adaptationDirective: String,
        preferredCategory: String?
    ) -> Unit = { _, _, _, _ -> },
    onOpenExternalSourceImporter: () -> Unit = {},
    onCommitHarmonizedRealWorldImport: (HarmonizedRealWorldImportResult, Boolean) -> Unit = { _, _ -> },
    onApplySinglePostInputHarmonization: (PostInputNodeHarmonization) -> Unit = {},
    onGenerateNodeDraft: (String, String?) -> Unit,
    onCommitNodeDraft: (GeneratedLoreNodeDraft) -> Unit,
    onGenerateVividCluster: (String, LoreNode?) -> Unit = { _, _ -> },
    onCommitVividCluster: (VividLoreClusterResult) -> Unit = {},
    onSynthesizeUniversalScience: (
        domainTitle: String,
        directive: String,
        axioms: String
    ) -> Unit = { _, _, _ -> },
    onCommitUniversalScience: (UniversalScienceSynthesisResult) -> Unit = {},
    onApplySuggestedLink: (SuggestedGraphLink) -> Unit,
    onApplyAllSuggestedLinks: (List<SuggestedGraphLink>) -> Unit = {},
    onStreamLoreCoWriter: (String) -> Unit,
    onOpenBrainstormPrompt: () -> Unit = {},
    onClearAiState: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(initialActiveTab) }
    var selectedFocusNodeId by remember { mutableStateOf<String?>(initialFocusNodeForDiscovery?.id) }
    var selectedClusterFocusNodeId by remember { mutableStateOf<String?>(initialFocusNodeForCluster?.id) }
    var linkDiscoveryText by remember {
        mutableStateOf(
            initialFocusNodeForDiscovery?.let {
                "${it.title} (${it.subtitle}, ${it.eraTag}): ${it.summary} Traits: ${it.traits}"
            } ?: ""
        )
    }

    LaunchedEffect(initialActiveTab, initialFocusNodeForDiscovery?.id, initialFocusNodeForCluster?.id) {
        if (initialFocusNodeForDiscovery != null) {
            activeTab = 1
            selectedFocusNodeId = initialFocusNodeForDiscovery.id
            linkDiscoveryText = "${initialFocusNodeForDiscovery.title} (${initialFocusNodeForDiscovery.subtitle}, ${initialFocusNodeForDiscovery.eraTag}): ${initialFocusNodeForDiscovery.summary} Traits: ${initialFocusNodeForDiscovery.traits}"
            onClearInitialDiscoveryFocus()
        } else if (initialFocusNodeForCluster != null) {
            activeTab = 6
            selectedClusterFocusNodeId = initialFocusNodeForCluster.id
            onClearInitialClusterFocus()
        }
    }

    var auditPrompt by remember { mutableStateOf("") }
    var nodeArchitectPrompt by remember { mutableStateOf("") }
    var preferredNodeCategory by remember { mutableStateOf<String?>(NodeCategory.CHARACTER.name) }
    var realWorldTopicOrUrl by remember { mutableStateOf("") }
    var realWorldNotes by remember { mutableStateOf("") }
    var realWorldDirective by remember { mutableStateOf("") }
    var coWriterPrompt by remember { mutableStateOf("") }
    var selectedScienceDomain by remember {
        mutableStateOf(UniversalScienceDomain.FUNDAMENTAL_PHYSICS)
    }
    var universalScienceDirective by remember {
        mutableStateOf(UniversalScienceDomain.FUNDAMENTAL_PHYSICS.studioPromptTemplate)
    }
    var universalScienceAxioms by remember {
        mutableStateOf(UniversalScienceDomain.FUNDAMENTAL_PHYSICS.sampleAxioms.joinToString(" | "))
    }
    var vividClusterPrompt by remember { mutableStateOf("") }

    val selectedFocusNode = remember(selectedFocusNodeId, nodes) {
        nodes.firstOrNull { it.id == selectedFocusNodeId }
    }
    val selectedClusterFocusNode = remember(selectedClusterFocusNodeId, nodes) {
        nodes.firstOrNull { it.id == selectedClusterFocusNodeId }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Multi-Model AI Selector Header
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                border = BorderStroke(1.dp, ArcaneViolet.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = AstrolabeGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "MULTI-MODEL AI ENGINE SELECTOR",
                            style = MaterialTheme.typography.labelMedium,
                            color = AstrolabeGold
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AiModelOption.entries.forEach { option ->
                            val isSelected = selectedModel == option
                            Surface(
                                modifier = Modifier
                                    .width(220.dp)
                                    .testTag("model_selector_${option.name}")
                                    .clickable { onSelectModel(option) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) ArcaneViolet.copy(alpha = 0.22f) else DeepTwilightSurface,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) AstrolabeGold else GlassBorderSubtle
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = option.displayTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ParchmentWhite,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "Selected Model",
                                                tint = AstrolabeGold,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = option.badgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AstrolabeGold
                                    )
                                    Text(
                                        text = option.roleDescription,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedStarlight,
                                        maxLines = 3
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Brainstorm Prompt CTA Card (Character Backstories & Plot Twists)
        item {
            Surface(
                color = ElevatedCodexCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenBrainstormPrompt() }
                    .testTag("studio_generate_prompt_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(AstrolabeGold.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = null,
                                tint = AstrolabeGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Brainstorm Backstories & Plot Twists",
                                style = MaterialTheme.typography.titleSmall,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Generate Gemini writing prompts grounded in your ${nodes.size} workspace node${if (nodes.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedStarlight
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onOpenBrainstormPrompt,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AstrolabeGold,
                            contentColor = ObsidianNight
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("studio_generate_prompt_button")
                    ) {
                        Text(
                            text = "Generate Prompt",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Studio Mode Switcher
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    leadingIcon = { Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Continuity Audit") },
                    modifier = Modifier.testTag("tab_continuity_audit")
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    leadingIcon = { Icon(Icons.Default.AddLink, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("AI Link Discovery") },
                    modifier = Modifier.testTag("tab_link_discovery")
                )
                FilterChip(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    leadingIcon = { Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Real-World Import") },
                    modifier = Modifier.testTag("tab_real_world_import")
                )
                FilterChip(
                    selected = activeTab == 3,
                    onClick = { activeTab = 3 },
                    leadingIcon = { Icon(Icons.Default.Hub, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("AI Node Architect") },
                    modifier = Modifier.testTag("tab_node_architect")
                )
                FilterChip(
                    selected = activeTab == 4,
                    onClick = { activeTab = 4 },
                    leadingIcon = { Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Streaming Co-Writer") },
                    modifier = Modifier.testTag("tab_co_writer")
                )
                FilterChip(
                    selected = activeTab == 5,
                    onClick = { activeTab = 5 },
                    leadingIcon = { Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Universal Science & Lore") },
                    modifier = Modifier.testTag("tab_universal_science")
                )
                FilterChip(
                    selected = activeTab == 6,
                    onClick = { activeTab = 6 },
                    leadingIcon = { Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Vivid Node Expander (+5)") },
                    modifier = Modifier.testTag("tab_vivid_cluster")
                )
            }
        }

        // Active Studio Input Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = DeepTwilightSurface),
                border = BorderStroke(1.dp, GlassBorderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (activeTab) {
                        0 -> {
                            Text(
                                text = "Character Consistency & Timeline Paradox Verifier",
                                style = MaterialTheme.typography.titleMedium,
                                color = ParchmentWhite
                            )
                            Text(
                                text = "Audits all ${nodes.size} nodes and ${links.size} connections in your active world along with any draft scene or lore question.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedStarlight
                            )
                            OutlinedTextField(
                                value = auditPrompt,
                                onValueChange = { auditPrompt = it },
                                label = { Text("Draft Scene or Continuity Question (Optional)") },
                                minLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("audit_prompt_input")
                            )
                            Button(
                                onClick = { onRunConsistencyAudit(auditPrompt) },
                                enabled = aiTaskState !is AiTaskState.Loading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AstrolabeGold,
                                    contentColor = ObsidianNight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("run_consistency_audit_button")
                            ) {
                                Icon(Icons.Default.FactCheck, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Run Continuity Audit with ${selectedModel.displayTitle}",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        1 -> {
                            Text(
                                text = "AI Text Entry Connection Analyzer",
                                style = MaterialTheme.typography.titleMedium,
                                color = ParchmentWhite
                            )
                            Text(
                                text = "Uses Firebase AI (${selectedModel.displayTitle}) to analyze text entries, character biographies, and lore summaries to automatically suggest semantic connections between characters, locations, events, factions, and artifacts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedStarlight
                            )

                            // Optional Focus Entity Selector
                            if (nodes.isNotEmpty()) {
                                Text(
                                    text = "FOCUS ENTITY OR LOAD LORE ENTRY:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AstrolabeGold
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = selectedFocusNodeId == null,
                                        onClick = { selectedFocusNodeId = null },
                                        label = { Text("All World Entities (${nodes.size})") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ConcordatEmerald.copy(alpha = 0.22f),
                                            selectedLabelColor = ConcordatEmerald
                                        )
                                    )
                                    nodes.forEach { node ->
                                        FilterChip(
                                            selected = selectedFocusNodeId == node.id,
                                            onClick = {
                                                selectedFocusNodeId = node.id
                                                linkDiscoveryText = "${node.title} (${node.subtitle}, ${node.eraTag}): ${node.summary} Traits: ${node.traits}"
                                            },
                                            label = { Text(node.title) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = AstrolabeGold.copy(alpha = 0.22f),
                                                selectedLabelColor = AstrolabeGold
                                            )
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = linkDiscoveryText,
                                onValueChange = { linkDiscoveryText = it },
                                label = { Text("Text Entry, Character Bio, or Scene Passage to Analyze") },
                                minLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("link_discovery_text_input")
                            )

                            Button(
                                onClick = {
                                    onAnalyzeTextForConnections(linkDiscoveryText, selectedFocusNode)
                                },
                                enabled = aiTaskState !is AiTaskState.Loading && nodes.size >= 2,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ConcordatEmerald,
                                    contentColor = ObsidianNight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("analyze_connections_button")
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Analyze Text & Suggest Connections (${selectedModel.displayTitle})",
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    onAnalyzeTextForConnections("", null)
                                },
                                enabled = aiTaskState !is AiTaskState.Loading && nodes.size >= 2,
                                border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scan_world_links_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddLink,
                                    contentDescription = null,
                                    tint = AstrolabeGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Scan All ${nodes.size} World Entries for Missing Connections",
                                    color = AstrolabeGold
                                )
                            }
                        }

                        2 -> {
                            Text(
                                text = "External Knowledge Importer & Post-Input Lore Harmonizer",
                                style = MaterialTheme.typography.titleMedium,
                                color = ParchmentWhite
                            )
                            Text(
                                text = "Import Personal Wikis (Fandom/MediaWiki/Markdown), shared Google Docs, FanFiction.net stories, or Wikipedia entries and harmonize dates, traits, and lore with your ${nodes.size} existing nodes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedStarlight
                            )

                            OutlinedButton(
                                onClick = onOpenExternalSourceImporter,
                                border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_open_multi_source_importer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = null,
                                    tint = AstrolabeGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Open Browser / File Importer (Personal Wiki, Google Docs, FanFiction.net)",
                                    color = AstrolabeGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = preferredNodeCategory == null,
                                    onClick = { preferredNodeCategory = null },
                                    label = { Text("Auto Category") }
                                )
                                NodeCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = preferredNodeCategory == cat.name,
                                        onClick = { preferredNodeCategory = cat.name },
                                        label = { Text(cat.label) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = realWorldTopicOrUrl,
                                onValueChange = { realWorldTopicOrUrl = it },
                                label = { Text("Wiki, Google Doc, FanFiction.net URL or Topic") },
                                placeholder = { Text("https://docs.google.com/... or fanfiction.net/s/... or wiki link") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_real_world_topic_input")
                            )

                            OutlinedTextField(
                                value = realWorldDirective,
                                onValueChange = { realWorldDirective = it },
                                label = { Text("Post-Input Harmonization Directive") },
                                minLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_real_world_directive_input")
                            )

                            OutlinedTextField(
                                value = realWorldNotes,
                                onValueChange = { realWorldNotes = it },
                                label = { Text("Optional Additional Source Excerpt / Notes") },
                                minLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_real_world_notes_input")
                            )

                            Button(
                                onClick = {
                                    onImportRealWorldSource(
                                        realWorldTopicOrUrl,
                                        realWorldNotes,
                                        realWorldDirective,
                                        preferredNodeCategory
                                    )
                                },
                                enabled = aiTaskState !is AiTaskState.Loading &&
                                    (realWorldTopicOrUrl.isNotBlank() || realWorldNotes.isNotBlank()),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MeridianCyan,
                                    contentColor = ObsidianNight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("run_real_world_import_button")
                            ) {
                                Icon(Icons.Default.Public, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Import & Harmonize with ${nodes.size} Post-Input Nodes (${selectedModel.displayTitle})",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        3 -> {
                            Text(
                                text = "AI World-Building Node & Connection Architect",
                                style = MaterialTheme.typography.titleMedium,
                                color = ParchmentWhite
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                NodeCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = preferredNodeCategory == cat.name,
                                        onClick = { preferredNodeCategory = cat.name },
                                        label = { Text(cat.label) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = nodeArchitectPrompt,
                                onValueChange = { nodeArchitectPrompt = it },
                                label = { Text("Describe the character, location, or event to weave") },
                                minLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("node_architect_prompt_input")
                            )
                            Button(
                                onClick = { onGenerateNodeDraft(nodeArchitectPrompt, preferredNodeCategory) },
                                enabled = aiTaskState !is AiTaskState.Loading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ArcaneViolet,
                                    contentColor = ParchmentWhite
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("generate_ai_node_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Synthesize Lore Node (${selectedModel.displayTitle})",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        4 -> {
                            Text(
                                text = "Streaming Lore Co-Writer & Character Voice Simulator",
                                style = MaterialTheme.typography.titleMedium,
                                color = ParchmentWhite
                            )
                            OutlinedTextField(
                                value = coWriterPrompt,
                                onValueChange = { coWriterPrompt = it },
                                label = { Text("Scene, Dialogue, or Lore Chronicle Prompt") },
                                minLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cowriter_prompt_input")
                            )
                            Button(
                                onClick = { onStreamLoreCoWriter(coWriterPrompt) },
                                enabled = aiTaskState !is AiTaskState.Loading && coWriterPrompt.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MeridianCyan,
                                    contentColor = ObsidianNight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("stream_cowriter_button")
                            ) {
                                Icon(Icons.Default.EditNote, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Stream Canon Scene (${selectedModel.displayTitle})",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        5 -> {
                            Text(
                                text = "Universal-Level Science & Cosmic Lore Architect",
                                style = MaterialTheme.typography.titleMedium,
                                color = ParchmentWhite
                            )
                            Text(
                                text = "Formulates overarching physical laws, astrophysics, hard magic-science thermodynamics, planetary bioscience, and ontological frameworks across 4 cosmic scales (Quantum → Planetary → Stellar → Universal) and binds them to your ${nodes.size} world nodes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedStarlight
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                UniversalScienceDomain.entries.forEach { domain ->
                                    val isSelected = selectedScienceDomain == domain
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedScienceDomain = domain
                                            universalScienceDirective = domain.studioPromptTemplate
                                            universalScienceAxioms = domain.sampleAxioms.joinToString(" | ")
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Science,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = { Text(domain.shortBadge) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MeridianCyan.copy(alpha = 0.22f),
                                            selectedLabelColor = MeridianCyan
                                        ),
                                        modifier = Modifier.testTag("studio_science_domain_${domain.name}")
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = universalScienceDirective,
                                onValueChange = { universalScienceDirective = it },
                                label = { Text("Universal Science / Cosmic Lore Directive (${selectedScienceDomain.title})") },
                                minLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("universal_science_directive_input")
                            )

                            OutlinedTextField(
                                value = universalScienceAxioms,
                                onValueChange = { universalScienceAxioms = it },
                                label = { Text("Invariant Constants & Universal Axioms (Pipe-separated)") },
                                minLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("universal_science_axioms_input")
                            )

                            Button(
                                onClick = {
                                    onSynthesizeUniversalScience(
                                        selectedScienceDomain.title,
                                        universalScienceDirective,
                                        universalScienceAxioms
                                    )
                                },
                                enabled = aiTaskState !is AiTaskState.Loading &&
                                    (universalScienceDirective.isNotBlank() || universalScienceAxioms.isNotBlank()),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MeridianCyan,
                                    contentColor = ObsidianNight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("synthesize_universal_science_button")
                            ) {
                                Icon(Icons.Default.Science, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Synthesize Universal Science & Lore (${selectedModel.displayTitle})",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        else -> {
                            Text(
                                text = "Vivid 5-Node World Cluster Expander",
                                style = MaterialTheme.typography.titleMedium,
                                color = ParchmentWhite
                            )
                            Text(
                                text = "Weaves 5 deeply detailed, sensory-rich lore nodes spanning varied world-building pillars (Biomes, Species, Cultures, Magic/Tech, Myths, Economies, Locations, Characters) plus interlocking graph links.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedStarlight
                            )

                            if (nodes.isNotEmpty()) {
                                Text(
                                    text = "OPTIONAL ANCHOR NODE TO EXPAND AROUND:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AstrolabeGold
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = selectedClusterFocusNodeId == null,
                                        onClick = { selectedClusterFocusNodeId = null },
                                        label = { Text("Fresh Cluster in World") }
                                    )
                                    nodes.forEach { node ->
                                        FilterChip(
                                            selected = selectedClusterFocusNodeId == node.id,
                                            onClick = { selectedClusterFocusNodeId = node.id },
                                            label = { Text("Expand: ${node.title.take(20)}") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = AstrolabeGold.copy(alpha = 0.22f),
                                                selectedLabelColor = AstrolabeGold
                                            )
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "Biome, Species & Culture" to "Design a vivid ecological biome, native creature species, a local guild culture adapted to it, a prized trade resource, and a mythic taboo.",
                                    "City District & Intrigue" to "Create a sensory-rich harbor or cliffside district, its signature magic-tech craft, a rival faction/character, a bustling resource market, and an ancient artifact.",
                                    "Religion, Ritual & Cost" to "Develop a mystic religion, sacred annual ritual, an ascetic order, a relic with a harsh physical cost, and a turning-point timeline event."
                                ).forEach { (chipLabel, promptTemplate) ->
                                    Surface(
                                        color = ElevatedCodexCard,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, ConcordatEmerald.copy(alpha = 0.5f)),
                                        modifier = Modifier.clickable { vividClusterPrompt = promptTemplate }
                                    ) {
                                        Text(
                                            text = "+ $chipLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ConcordatEmerald,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = vividClusterPrompt,
                                onValueChange = { vividClusterPrompt = it },
                                label = { Text("Describe the region, ecology, culture, or mystery to expand (Optional)") },
                                placeholder = { Text("e.g., A bioluminescent salt-marsh city where weavers harvest storm-glass...") },
                                minLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vivid_cluster_prompt_input")
                            )

                            Button(
                                onClick = {
                                    onGenerateVividCluster(vividClusterPrompt, selectedClusterFocusNode)
                                },
                                enabled = aiTaskState !is AiTaskState.Loading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ConcordatEmerald,
                                    contentColor = ObsidianNight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("generate_vivid_cluster_button")
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Weave 5 Vivid Nodes (${selectedModel.displayTitle})",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live AI Task Output Area
        item {
            when (aiTaskState) {
                is AiTaskState.Idle -> Unit

                is AiTaskState.Loading -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = AstrolabeGold,
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 3.dp
                            )
                            Text(
                                text = aiTaskState.statusText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentWhite
                            )
                        }
                    }
                }

                is AiTaskState.Streaming -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                        border = BorderStroke(1.dp, MeridianCyan)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "LIVE STREAMING CHRONICLE...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MeridianCyan
                            )
                            Text(
                                text = aiTaskState.partialText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentWhite
                            )
                        }
                    }
                }

                is AiTaskState.LinkDiscoverySuccess -> {
                    val discovery = aiTaskState.result
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_link_discovery_result_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                        border = BorderStroke(1.5.dp, ConcordatEmerald)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "AI Discovered Entity Connections",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ParchmentWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${discovery.suggestedLinks.size} Suggested Links • Model: ${aiTaskState.modelUsed}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ConcordatEmerald
                                    )
                                }
                                if (discovery.suggestedLinks.isNotEmpty()) {
                                    Button(
                                        onClick = { onApplyAllSuggestedLinks(discovery.suggestedLinks) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ConcordatEmerald,
                                            contentColor = ObsidianNight
                                        ),
                                        modifier = Modifier.testTag("apply_all_suggested_links_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AddLink,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Connect All (${discovery.suggestedLinks.size})",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Text(
                                text = discovery.analysisSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentWhite
                            )

                            if (discovery.detectedEntities.isNotEmpty()) {
                                Text(
                                    text = "Entities Identified in Text:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AstrolabeGold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    discovery.detectedEntities.forEach { entityName ->
                                        Surface(
                                            color = DeepTwilightSurface,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.4f))
                                        ) {
                                            Text(
                                                text = entityName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AstrolabeGold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (discovery.suggestedLinks.isEmpty()) {
                                Text(
                                    text = "No additional unlinked connections were detected for this passage.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedStarlight
                                )
                            } else {
                                Text(
                                    text = "Suggested Semantic Connections:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ConcordatEmerald
                                )
                                discovery.suggestedLinks.forEachIndexed { idx, suggestion ->
                                    val srcNode = nodes.firstOrNull {
                                        it.title.equals(suggestion.sourceTitle, ignoreCase = true) ||
                                            it.title.contains(suggestion.sourceTitle, ignoreCase = true)
                                    }
                                    val dstNode = nodes.firstOrNull {
                                        it.title.equals(suggestion.targetTitle, ignoreCase = true) ||
                                            it.title.contains(suggestion.targetTitle, ignoreCase = true)
                                    }
                                    val isAlreadyLinked = srcNode != null && dstNode != null && links.any { l ->
                                        (l.sourceNodeId == srcNode.id && l.targetNodeId == dstNode.id) ||
                                            (l.sourceNodeId == dstNode.id && l.targetNodeId == srcNode.id)
                                    }

                                    Surface(
                                        color = DeepTwilightSurface,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isAlreadyLinked) AstrolabeGold.copy(alpha = 0.4f) else ConcordatEmerald.copy(alpha = 0.5f)
                                        ),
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
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${suggestion.sourceTitle}  ⟶  ${suggestion.targetTitle}",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = ParchmentWhite,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Surface(
                                                            color = ConcordatEmerald.copy(alpha = 0.16f),
                                                            shape = RoundedCornerShape(6.dp)
                                                        ) {
                                                            Text(
                                                                text = suggestion.relationType,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = ConcordatEmerald,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                        Text(
                                                            text = "\"${suggestion.relationLabel}\"",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = AstrolabeGold
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                if (isAlreadyLinked) {
                                                    Surface(
                                                        color = AstrolabeGold.copy(alpha = 0.16f),
                                                        shape = RoundedCornerShape(8.dp),
                                                        border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.5f))
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Link,
                                                                contentDescription = null,
                                                                tint = AstrolabeGold,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text(
                                                                text = "Linked",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = AstrolabeGold
                                                            )
                                                        }
                                                    }
                                                } else {
                                                    OutlinedButton(
                                                        onClick = { onApplySuggestedLink(suggestion) },
                                                        modifier = Modifier.testTag("apply_suggested_link_$idx")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.AddLink,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Link")
                                                    }
                                                }
                                            }
                                            if (suggestion.reason.isNotBlank()) {
                                                Text(
                                                    text = suggestion.reason,
                                                    style = MaterialTheme.typography.bodySmall,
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

                is AiTaskState.AuditSuccess -> {
                    val res = aiTaskState.result
                    val scoreColor = when {
                        res.consistencyScore >= 80 -> ConcordatEmerald
                        res.consistencyScore >= 55 -> AstrolabeGold
                        else -> CrimsonRift
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_audit_result_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                        border = BorderStroke(1.5.dp, scoreColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = res.auditTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ParchmentWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${res.verdict} • Model: ${aiTaskState.modelUsed}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scoreColor
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(scoreColor.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${res.consistencyScore}%",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = scoreColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text(
                                text = res.summaryAnalysis,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentWhite
                            )

                            if (res.contradictions.isNotEmpty()) {
                                Text(
                                    text = "Detected Contradictions & Paradoxes:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CrimsonRift
                                )
                                res.contradictions.forEach { item ->
                                    Text("• $item", style = MaterialTheme.typography.bodySmall, color = MutedStarlight)
                                }
                            }

                            if (res.timelineChecks.isNotEmpty()) {
                                Text(
                                    text = "Timeline Causality Checks:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AstrolabeGold
                                )
                                res.timelineChecks.forEach { item ->
                                    Text("• $item", style = MaterialTheme.typography.bodySmall, color = MutedStarlight)
                                }
                            }

                            if (res.characterVoiceNotes.isNotEmpty()) {
                                Text(
                                    text = "Character Consistency Notes:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MeridianCyan
                                )
                                res.characterVoiceNotes.forEach { item ->
                                    Text("• $item", style = MaterialTheme.typography.bodySmall, color = MutedStarlight)
                                }
                            }

                            if (res.suggestedLinks.isNotEmpty()) {
                                Text(
                                    text = "AI Recommended Graph Connections (1-Tap Apply):",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ConcordatEmerald
                                )
                                res.suggestedLinks.forEach { suggestion ->
                                    Surface(
                                        color = DeepTwilightSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, ConcordatEmerald.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${suggestion.sourceTitle} ⟶ ${suggestion.targetTitle}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = ParchmentWhite
                                                )
                                                Text(
                                                    text = "${suggestion.relationLabel} (${suggestion.relationType}): ${suggestion.reason}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MutedStarlight
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            OutlinedButton(
                                                onClick = { onApplySuggestedLink(suggestion) }
                                            ) {
                                                Icon(Icons.Default.AddLink, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Link")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                is AiTaskState.NodeDraftSuccess -> {
                    val draft = aiTaskState.draft
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_node_draft_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                        border = BorderStroke(1.5.dp, ArcaneViolet)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "AI Synthesized Node Draft (${aiTaskState.modelUsed})",
                                style = MaterialTheme.typography.labelMedium,
                                color = AstrolabeGold
                            )
                            Text(
                                text = "${draft.title} (${draft.nodeType})",
                                style = MaterialTheme.typography.titleLarge,
                                color = ParchmentWhite
                            )
                            Text(
                                text = "${draft.subtitle} • Era: ${draft.eraTag} • ${draft.status}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MeridianCyan
                            )
                            Text(
                                text = draft.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentWhite
                            )
                            Text(
                                text = "Traits: ${draft.traits}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AstrolabeGold
                            )
                            Text(
                                text = "Auto-Links to: \"${draft.suggestedTargetTitle}\" via [${draft.suggestedRelationLabel}]",
                                style = MaterialTheme.typography.bodySmall,
                                color = ConcordatEmerald
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { onCommitNodeDraft(draft) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AstrolabeGold,
                                        contentColor = ObsidianNight
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Add to Node Graph", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(onClick = onClearAiState) {
                                    Text("Discard")
                                }
                            }
                        }
                    }
                }

                is AiTaskState.RealWorldImportSuccess -> {
                    val importRes = aiTaskState.result
                    val draft = importRes.harmonizedNodeDraft
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_real_world_import_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                        border = BorderStroke(1.5.dp, MeridianCyan)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "REAL-WORLD IMPORT & POST-INPUT HARMONIZATION",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MeridianCyan,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${draft.title} (${draft.nodeType})",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = ParchmentWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${draft.subtitle} • Era: ${draft.eraTag} • ${draft.status}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AstrolabeGold
                                    )
                                }
                            }

                            // Source Citation Box
                            Surface(
                                color = DeepTwilightSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, GlassBorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Fetched Real-World Source: ${importRes.sourceTitle} (${importRes.sourceProvider})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MeridianCyan
                                    )
                                    Text(
                                        text = importRes.rawSourceExtract.take(280) + if (importRes.rawSourceExtract.length > 280) "..." else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedStarlight
                                    )
                                }
                            }

                            // Harmonized Lore Summary & Traits
                            Text(
                                text = "Harmonized World Lore Entry:",
                                style = MaterialTheme.typography.labelMedium,
                                color = AstrolabeGold
                            )
                            Text(
                                text = draft.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentWhite
                            )
                            Text(
                                text = "Harmonized Traits: ${draft.traits}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AstrolabeGold
                            )
                            Text(
                                text = "Primary Post-Input Link: \"${draft.suggestedTargetTitle}\" via [${draft.suggestedRelationLabel}]",
                                style = MaterialTheme.typography.bodySmall,
                                color = ConcordatEmerald
                            )

                            // Post-Input Harmonization Explanation & Bullet List
                            Surface(
                                color = DeepTwilightSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ConcordatEmerald.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Post-Input Node Harmonization Report (${aiTaskState.modelUsed}):",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ConcordatEmerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = importRes.harmonizationSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ParchmentWhite
                                    )
                                    importRes.postInputAdjustments.forEach { adjustment ->
                                        Text(
                                            text = "• $adjustment",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AstrolabeGold
                                        )
                                    }
                                }
                            }

                            // Recommended Adjustments to Existing Post-Input Nodes
                            if (importRes.existingNodeHarmonizations.isNotEmpty()) {
                                Text(
                                    text = "Existing Post-Input Nodes Adjusted for Mutual Harmony (${importRes.existingNodeHarmonizations.size}):",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AstrolabeGold
                                )
                                importRes.existingNodeHarmonizations.forEachIndexed { idx, harm ->
                                    Surface(
                                        color = DeepTwilightSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Existing Node: ${harm.existingNodeTitle}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = ParchmentWhite,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (harm.harmonizationReason.isNotBlank()) {
                                                    Text(
                                                        text = harm.harmonizationReason,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MutedStarlight
                                                    )
                                                }
                                                if (harm.updatedEraTag.isNotBlank()) {
                                                    Text(
                                                        text = "Era: ${harm.updatedEraTag} • Traits: ${harm.updatedTraits}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = AstrolabeGold
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            OutlinedButton(
                                                onClick = { onApplySinglePostInputHarmonization(harm) },
                                                modifier = Modifier.testTag("harmonize_existing_node_$idx")
                                            ) {
                                                Text("Harmonize")
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { onCommitHarmonizedRealWorldImport(importRes, true) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ConcordatEmerald,
                                        contentColor = ObsidianNight
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("commit_harmonized_import_button")
                                ) {
                                    Text(
                                        text = "Import & Harmonize All to Graph",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(onClick = onClearAiState) {
                                    Text("Discard")
                                }
                            }
                        }
                    }
                }

                is AiTaskState.CoWriteSuccess -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                        border = BorderStroke(1.dp, MeridianCyan)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Generated Chronicle (${aiTaskState.modelUsed})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MeridianCyan
                            )
                            Text(
                                text = aiTaskState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentWhite
                            )
                        }
                    }
                }

                is AiTaskState.UniversalScienceSuccess -> {
                    val sci = aiTaskState.result
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_universal_science_result_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                        border = BorderStroke(1.5.dp, MeridianCyan)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "UNIVERSAL SCIENCE & COSMIC LORE CODEX",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MeridianCyan,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = sci.lawTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = ParchmentWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${sci.scientificDomain} • Model: ${aiTaskState.modelUsed}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AstrolabeGold
                                    )
                                }
                            }

                            // Fundamental Axiom Callout
                            Surface(
                                color = DeepTwilightSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.65f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "INVARIANT UNIVERSAL AXIOM",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AstrolabeGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = sci.fundamentalAxiom,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ParchmentWhite,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Text(
                                text = sci.physicalAndCosmicMechanics,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentWhite
                            )

                            // Multi-Scale Cosmic Hierarchy
                            if (sci.scaleHierarchy.isNotEmpty()) {
                                Text(
                                    text = "Multi-Scale Cosmic Manifestations:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MeridianCyan,
                                    fontWeight = FontWeight.Bold
                                )
                                sci.scaleHierarchy.forEach { tier ->
                                    Surface(
                                        color = DeepTwilightSurface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "Scale: ${tier.scaleTier}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MeridianCyan,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = tier.mechanismDescription,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ParchmentWhite
                                            )
                                        }
                                    }
                                }
                            }

                            if (sci.narrativeConsequences.isNotEmpty()) {
                                Text(
                                    text = "Civilizational & Narrative Consequences:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ConcordatEmerald
                                )
                                sci.narrativeConsequences.forEach { item ->
                                    Text(
                                        text = "• $item",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedStarlight
                                    )
                                }
                            }

                            if (sci.potentialParadoxes.isNotEmpty()) {
                                Text(
                                    text = "Continuity Guardrails & Forbidden Paradoxes:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CrimsonRift
                                )
                                sci.potentialParadoxes.forEach { item ->
                                    Text(
                                        text = "• $item",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedStarlight
                                    )
                                }
                            }

                            if (sci.governedNodeLinks.isNotEmpty()) {
                                Text(
                                    text = "World Entities Governed by This Universal Law (${sci.governedNodeLinks.size}):",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AstrolabeGold
                                )
                                sci.governedNodeLinks.forEach { link ->
                                    Text(
                                        text = "⟶ ${link.targetTitle} [${link.relationLabel}]: ${link.reason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ConcordatEmerald
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { onCommitUniversalScience(sci) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MeridianCyan,
                                        contentColor = ObsidianNight
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("commit_universal_science_button")
                                ) {
                                    Text(
                                        text = "Establish Universal Law & Bind Nodes",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(onClick = onClearAiState) {
                                    Text("Discard")
                                }
                            }
                        }
                    }
                }

                is AiTaskState.VividClusterSuccess -> {
                    val cluster = aiTaskState.result
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_vivid_cluster_result_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                        border = BorderStroke(1.5.dp, ConcordatEmerald)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "VIVID WORLD CLUSTER (${cluster.expandedNodes.size} NODES • ${cluster.clusterLinks.size} LINKS • ${aiTaskState.modelUsed})",
                                style = MaterialTheme.typography.labelSmall,
                                color = ConcordatEmerald,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = cluster.clusterTheme,
                                style = MaterialTheme.typography.titleLarge,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = cluster.narrativeOverview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedStarlight
                            )

                            cluster.expandedNodes.forEachIndexed { idx, draft ->
                                val cat = NodeCategory.fromString(draft.nodeType)
                                val catAccent = categoryColor(cat.name)
                                Surface(
                                    color = DeepTwilightSurface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, catAccent.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("vivid_cluster_node_preview_$idx")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(catAccent.copy(alpha = 0.2f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = categoryIcon(cat.name),
                                                    contentDescription = cat.label,
                                                    tint = catAccent,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = draft.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = ParchmentWhite,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${cat.label} • ${draft.subtitle} • ${draft.eraTag}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = catAccent
                                                )
                                            }
                                        }
                                        Text(
                                            text = draft.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ParchmentWhite
                                        )
                                        if (draft.traits.isNotBlank()) {
                                            Text(
                                                text = "Details: ${draft.traits}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AstrolabeGold
                                            )
                                        }
                                    }
                                }
                            }

                            if (cluster.clusterLinks.isNotEmpty()) {
                                Text(
                                    text = "Interlocking Narrative Connections (${cluster.clusterLinks.size}):",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MeridianCyan
                                )
                                cluster.clusterLinks.forEach { link ->
                                    Text(
                                        text = "• ${link.sourceTitle} —[${link.relationLabel}]→ ${link.targetTitle}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedStarlight
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { onCommitVividCluster(cluster) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ConcordatEmerald,
                                        contentColor = ObsidianNight
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("commit_vivid_cluster_button")
                                ) {
                                    Text(
                                        text = "Add All ${cluster.expandedNodes.size} Vivid Nodes & Links to Graph",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(onClick = onClearAiState) {
                                    Text("Discard")
                                }
                            }
                        }
                    }
                }

                is AiTaskState.Error -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_error_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = CrimsonRift.copy(alpha = 0.14f)
                        ),
                        border = BorderStroke(1.dp, CrimsonRift)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = CrimsonRift
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = aiTaskState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonRift
                            )
                        }
                    }
                }
            }
        }

        // Saved Continuity Audit History
        if (pastAudits.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = AstrolabeGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SAVED CONTINUITY AUDITS (${pastAudits.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = AstrolabeGold
                    )
                }
            }

            items(pastAudits, key = { it.id }) { audit ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DeepTwilightSurface),
                    border = BorderStroke(1.dp, GlassBorderSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = audit.auditTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${audit.consistencyScore}% • ${audit.modelUsed}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AstrolabeGold
                            )
                        }
                        Text(
                            text = audit.verdict,
                            style = MaterialTheme.typography.labelSmall,
                            color = ConcordatEmerald
                        )
                        Text(
                            text = audit.analysisReport,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedStarlight,
                            maxLines = 5
                        )
                    }
                }
            }
        }
    }
}
