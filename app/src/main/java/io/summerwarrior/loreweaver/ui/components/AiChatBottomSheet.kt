package io.summerwarrior.loreweaver.ui.components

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.summerwarrior.loreweaver.data.ai.LoreChatMessage
import io.summerwarrior.loreweaver.data.ai.SuggestedGraphLink
import io.summerwarrior.loreweaver.data.ai.stableKey
import io.summerwarrior.loreweaver.data.model.AiModelOption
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

private data class SheetQuickPrompt(
    val label: String,
    val prompt: String
)

private val SHEET_CONNECTION_PROMPTS = listOf(
    SheetQuickPrompt(
        label = "Suggest Missing Links",
        prompt = "Analyze our lore nodes and suggest the strongest missing connections between characters, locations, artifacts, and factions."
    ),
    SheetQuickPrompt(
        label = "Connect Isolated Nodes",
        prompt = "Identify isolated or weakly connected nodes in the graph and propose meaningful causal, geographic, or mentorship links."
    ),
    SheetQuickPrompt(
        label = "Bind Universal Laws",
        prompt = "Check how our Universal Science laws and magic systems govern existing nodes, and suggest explicit governing edges."
    ),
    SheetQuickPrompt(
        label = "Uncover Hidden Rivalries",
        prompt = "Propose dramatic alliances, secret rivalries, lineages, or betrayals linking existing characters and factions."
    )
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiChatBottomSheet(
    worldName: String,
    nodes: List<LoreNode>,
    links: List<LoreLink>,
    messages: List<LoreChatMessage>,
    selectedModel: AiModelOption,
    isProcessing: Boolean,
    focusNodeId: String?,
    onDismiss: () -> Unit,
    onSelectModel: (AiModelOption) -> Unit,
    onSelectFocusNode: (String?) -> Unit,
    onSendPrompt: (userInput: String, focusNode: LoreNode?) -> Unit,
    onApplySuggestedLink: (messageId: String, suggestion: SuggestedGraphLink) -> Unit,
    onApplyAllSuggestedLinks: (messageId: String, suggestions: List<SuggestedGraphLink>) -> Unit,
    onClearChat: () -> Unit,
    onOpenFullChatTab: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val focusNode = remember(focusNodeId, nodes) {
        nodes.firstOrNull { it.id == focusNodeId }
    }
    val lastUserPrompt = remember(messages) {
        messages.lastOrNull { it.isUser }?.text
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.isStreaming) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DeepTwilightSurface,
        contentColor = ParchmentWhite,
        dragHandle = { BottomSheetDefaults.DragHandle(color = GlassBorderSubtle) },
        modifier = Modifier.testTag("ai_chat_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Sheet Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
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
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ArcaneViolet.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Hub,
                                contentDescription = null,
                                tint = AstrolabeGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "AI Connection Copilot",
                                style = MaterialTheme.typography.titleMedium,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$worldName • ${nodes.size} Nodes • ${links.size} Links",
                                style = MaterialTheme.typography.labelSmall,
                                color = AstrolabeGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                onDismiss()
                                onOpenFullChatTab()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("sheet_open_full_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.OpenInFull,
                                contentDescription = "Open full Lore Chat tab",
                                tint = MeridianCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (messages.isNotEmpty()) {
                            IconButton(
                                onClick = onClearChat,
                                enabled = !isProcessing,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("sheet_clear_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = "Clear AI chat history",
                                    tint = MutedStarlight,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("sheet_close_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close AI chat panel",
                                tint = MutedStarlight
                            )
                        }
                    }
                }

                // Gemini Model Selector Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AiModelOption.entries.forEach { option ->
                        FilterChip(
                            selected = selectedModel == option,
                            onClick = { onSelectModel(option) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = { Text(option.displayTitle) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ArcaneViolet.copy(alpha = 0.28f),
                                selectedLabelColor = AstrolabeGold,
                                selectedLeadingIconColor = AstrolabeGold
                            ),
                            modifier = Modifier.testTag("sheet_model_chip_${option.name}")
                        )
                    }
                }

                // Focus Node Context Row
                if (nodes.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = focusNodeId == null,
                            onClick = { onSelectFocusNode(null) },
                            label = { Text("All Nodes") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MeridianCyan.copy(alpha = 0.22f),
                                selectedLabelColor = MeridianCyan
                            ),
                            modifier = Modifier.testTag("sheet_focus_all_nodes")
                        )
                        nodes.forEach { node ->
                            val isSelected = focusNodeId == node.id
                            val nodeColor = resolveNodeColor(node = node)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    onSelectFocusNode(if (isSelected) null else node.id)
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(nodeColor)
                                    )
                                },
                                label = {
                                    Text(
                                        text = node.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = nodeColor.copy(alpha = 0.22f),
                                    selectedLabelColor = ParchmentWhite
                                ),
                                modifier = Modifier.testTag("sheet_focus_node_${node.id}")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Conversation & Suggested Connection Cards
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (messages.isEmpty()) {
                    item(key = "sheet_empty_state") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                            border = BorderStroke(1.dp, GlassBorderSubtle),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(ConcordatEmerald.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AddLink,
                                            contentDescription = null,
                                            tint = ConcordatEmerald,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Weave Nodes Right on Your Graph",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ParchmentWhite,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Describe a plot idea or ask Gemini how nodes relate, then tap Connect to draw links onto the canvas.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedStarlight
                                        )
                                    }
                                }

                                if (nodes.size < 2) {
                                    Surface(
                                        color = AstrolabeGold.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.4f)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Tip: Add at least 2 lore nodes to unlock direct one-tap edge connections from AI suggestions.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AstrolabeGold,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SHEET_CONNECTION_PROMPTS.forEachIndexed { idx, qp ->
                                        Surface(
                                            color = ObsidianNight,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.45f)),
                                            modifier = Modifier
                                                .clickable(enabled = !isProcessing) {
                                                    onSendPrompt(qp.prompt, focusNode)
                                                }
                                                .testTag("sheet_quick_prompt_$idx")
                                        ) {
                                            Text(
                                                text = qp.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MeridianCyan,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        SheetChatMessageItem(
                            message = msg,
                            nodes = nodes,
                            existingLinks = links,
                            isProcessing = isProcessing,
                            onRetry = {
                                if (lastUserPrompt != null) {
                                    onSendPrompt(lastUserPrompt, focusNode)
                                }
                            },
                            onApplySuggestedLink = { suggestion ->
                                onApplySuggestedLink(msg.id, suggestion)
                            },
                            onApplyAllSuggestedLinks = { suggestions ->
                                onApplyAllSuggestedLinks(msg.id, suggestions)
                            }
                        )
                    }
                }
            }

            // Bottom Composer Bar
            Surface(
                color = ObsidianNight,
                border = BorderStroke(1.dp, GlassBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (messages.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SHEET_CONNECTION_PROMPTS.forEachIndexed { idx, qp ->
                                Surface(
                                    color = DeepTwilightSurface,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, GlassBorderSubtle),
                                    modifier = Modifier
                                        .clickable(enabled = !isProcessing) {
                                            onSendPrompt(qp.prompt, focusNode)
                                        }
                                        .testTag("sheet_inline_prompt_$idx")
                                ) {
                                    Text(
                                        text = qp.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedStarlight,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = {
                                Text(
                                    text = if (focusNode != null) {
                                        "Ask how to connect ${focusNode.title}..."
                                    } else {
                                        "Ask AI or suggest connections..."
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            maxLines = 3,
                            enabled = !isProcessing,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AstrolabeGold,
                                unfocusedBorderColor = GlassBorderSubtle,
                                focusedContainerColor = DeepTwilightSurface,
                                unfocusedContainerColor = DeepTwilightSurface
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sheet_chat_input")
                        )

                        FilledIconButton(
                            onClick = {
                                val prompt = inputText.trim()
                                if (prompt.isNotBlank()) {
                                    inputText = ""
                                    onSendPrompt(prompt, focusNode)
                                }
                            },
                            enabled = !isProcessing && inputText.isNotBlank(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = AstrolabeGold,
                                contentColor = ObsidianNight,
                                disabledContainerColor = ElevatedCodexCard,
                                disabledContentColor = MutedStarlight
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("sheet_chat_send_button")
                        ) {
                            if (isProcessing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = AstrolabeGold
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send prompt to AI connection chat"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetChatMessageItem(
    message: LoreChatMessage,
    nodes: List<LoreNode>,
    existingLinks: List<LoreLink>,
    isProcessing: Boolean,
    onRetry: () -> Unit,
    onApplySuggestedLink: (SuggestedGraphLink) -> Unit,
    onApplyAllSuggestedLinks: (List<SuggestedGraphLink>) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = when {
                message.isUser -> ArcaneViolet.copy(alpha = 0.24f)
                message.isError -> CrimsonRift.copy(alpha = 0.14f)
                else -> ElevatedCodexCard
            },
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (message.isUser) 16.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 16.dp
            ),
            border = BorderStroke(
                1.dp,
                when {
                    message.isUser -> ArcaneViolet.copy(alpha = 0.5f)
                    message.isError -> CrimsonRift.copy(alpha = 0.55f)
                    else -> GlassBorderSubtle
                }
            ),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .testTag("sheet_chat_bubble_${message.id}")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (message.isError) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = CrimsonRift,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = if (message.isUser) {
                            "You"
                        } else {
                            message.modelUsed.ifBlank { "Gemini" }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.isUser) AstrolabeGold else MeridianCyan,
                        fontWeight = FontWeight.Bold
                    )
                    if (!message.focusNodeTitle.isNullOrBlank()) {
                        Surface(
                            color = ObsidianNight.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "@ ${message.focusNodeTitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedStarlight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (message.isStreaming && message.text.isBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = AstrolabeGold
                        )
                        Text(
                            text = "Analyzing lore graph & finding connections...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedStarlight
                        )
                    }
                } else {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (message.isError) CrimsonRift else ParchmentWhite
                    )
                }

                if (message.isError && !isProcessing) {
                    OutlinedButton(
                        onClick = onRetry,
                        border = BorderStroke(1.dp, CrimsonRift.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sheet_retry_button_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = CrimsonRift,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry", color = CrimsonRift)
                    }
                }
            }
        }

        // Actionable Suggested Node Connections from AI Response
        if (!message.isUser && !message.isStreaming && message.suggestedLinks.isNotEmpty()) {
            val actionableCount = remember(message.suggestedLinks, message.appliedLinkKeys, nodes, existingLinks) {
                message.suggestedLinks.count { suggestion ->
                    val resolved = resolveSuggestionNodes(suggestion, nodes)
                    val alreadyConnected = isSuggestionAlreadyConnected(
                        suggestion = suggestion,
                        appliedKeys = message.appliedLinkKeys,
                        resolvedPair = resolved,
                        existingLinks = existingLinks
                    )
                    resolved != null && !alreadyConnected
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SUGGESTED CONNECTIONS (${message.suggestedLinks.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = AstrolabeGold,
                        fontWeight = FontWeight.Bold
                    )

                    if (actionableCount > 1) {
                        TextButton(
                            onClick = { onApplyAllSuggestedLinks(message.suggestedLinks) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("sheet_connect_all_btn_${message.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddLink,
                                contentDescription = null,
                                tint = ConcordatEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Connect All ($actionableCount)",
                                color = ConcordatEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                message.suggestedLinks.forEachIndexed { idx, suggestion ->
                    val resolvedPair = remember(suggestion, nodes) {
                        resolveSuggestionNodes(suggestion, nodes)
                    }
                    val alreadyConnected = remember(suggestion, message.appliedLinkKeys, resolvedPair, existingLinks) {
                        isSuggestionAlreadyConnected(
                            suggestion = suggestion,
                            appliedKeys = message.appliedLinkKeys,
                            resolvedPair = resolvedPair,
                            existingLinks = existingLinks
                        )
                    }
                    val categoryColor = linkCategoryColor(suggestion.relationType)

                    Card(
                        colors = CardDefaults.cardColors(containerColor = ObsidianNight),
                        border = BorderStroke(
                            1.dp,
                            if (alreadyConnected) ConcordatEmerald.copy(alpha = 0.55f) else categoryColor.copy(alpha = 0.45f)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheet_suggested_link_card_${message.id}_$idx")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = categoryColor.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, categoryColor.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = suggestion.relationType.replace('_', ' '),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = categoryColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }

                                Surface(
                                    color = AstrolabeGold.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = suggestion.relationLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AstrolabeGold,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = resolvedPair?.first?.title ?: suggestion.sourceTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ParchmentWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "connects to",
                                    tint = categoryColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = resolvedPair?.second?.title ?: suggestion.targetTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ParchmentWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }

                            if (suggestion.reason.isNotBlank()) {
                                Text(
                                    text = suggestion.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedStarlight
                                )
                            }

                            if (alreadyConnected) {
                                Surface(
                                    color = ConcordatEmerald.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ConcordatEmerald.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = ConcordatEmerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Connected",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ConcordatEmerald,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            } else if (resolvedPair != null) {
                                Button(
                                    onClick = { onApplySuggestedLink(suggestion) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ConcordatEmerald,
                                        contentColor = ObsidianNight
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("sheet_connect_btn_${message.id}_$idx")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddLink,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Connect Nodes",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Surface(
                                    color = ElevatedCodexCard,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Node title not matched in current world (${nodes.size} nodes)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedStarlight,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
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

private fun resolveSuggestionNodes(
    suggestion: SuggestedGraphLink,
    nodes: List<LoreNode>
): Pair<LoreNode, LoreNode>? {
    val srcQuery = suggestion.sourceTitle.trim()
    val dstQuery = suggestion.targetTitle.trim()
    if (srcQuery.isBlank() || dstQuery.isBlank()) return null

    val src = nodes.firstOrNull { it.title.equals(srcQuery, ignoreCase = true) }
        ?: nodes.firstOrNull { it.title.contains(srcQuery, ignoreCase = true) }
    val dst = nodes.firstOrNull { it.title.equals(dstQuery, ignoreCase = true) }
        ?: nodes.firstOrNull { it.title.contains(dstQuery, ignoreCase = true) }

    if (src == null || dst == null || src.id == dst.id) return null
    return src to dst
}

private fun isSuggestionAlreadyConnected(
    suggestion: SuggestedGraphLink,
    appliedKeys: Set<String>,
    resolvedPair: Pair<LoreNode, LoreNode>?,
    existingLinks: List<LoreLink>
): Boolean {
    if (appliedKeys.contains(suggestion.stableKey())) return true
    if (resolvedPair == null) return false
    val (src, dst) = resolvedPair
    return existingLinks.any {
        (it.sourceNodeId == src.id && it.targetNodeId == dst.id) ||
            (it.sourceNodeId == dst.id && it.targetNodeId == src.id)
    }
}
