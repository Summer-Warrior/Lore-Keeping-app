package io.summerwarrior.loreweaver.ui.screens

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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import io.summerwarrior.loreweaver.data.ai.LoreChatMessage
import io.summerwarrior.loreweaver.data.model.AiModelOption
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.model.NodeCategory
import io.summerwarrior.loreweaver.ui.components.resolveNodeColor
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

private data class ChatQuickPrompt(
    val chipLabel: String,
    val fullPrompt: String
)

private val CONSISTENCY_QUICK_PROMPTS = listOf(
    ChatQuickPrompt(
        chipLabel = "Find Contradictions",
        fullPrompt = "Analyze all existing lore nodes and links in this project for factual contradictions, conflicting character traits, or plot holes, and suggest specific fixes."
    ),
    ChatQuickPrompt(
        chipLabel = "Timeline & Eras",
        fullPrompt = "Inspect the era tags and timeline events across our nodes. Are there any chronological paradoxes, impossible overlaps, or missing causal links?"
    ),
    ChatQuickPrompt(
        chipLabel = "Universal Science Check",
        fullPrompt = "Review our Universal Science laws and check whether characters, artifacts, and locations consistently obey those physical or metaphysical rules."
    ),
    ChatQuickPrompt(
        chipLabel = "Bridge Weak Links",
        fullPrompt = "Which existing lore nodes feel isolated or weakly integrated? Suggest meaningful relationships or narrative bridges to deepen world cohesion."
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoreConsistencyChatScreen(
    worldName: String,
    nodes: List<LoreNode>,
    links: List<LoreLink>,
    messages: List<LoreChatMessage>,
    selectedModel: AiModelOption,
    isStreaming: Boolean,
    focusNodeId: String?,
    onSelectModel: (AiModelOption) -> Unit,
    onSelectFocusNode: (String?) -> Unit,
    onSendMessage: (message: String, focusNode: LoreNode?) -> Unit,
    onClearChat: () -> Unit,
    onJumpToCanvas: () -> Unit
) {
    var composerText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val focusNode = remember(focusNodeId, nodes) {
        nodes.firstOrNull { it.id == focusNodeId }
    }

    val lastUserPrompt = remember(messages) {
        messages.lastOrNull { it.isUser }?.text
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .testTag("lore_consistency_chat_screen")
    ) {
        // 1. Compact Gemini Consistency Context & Model Header
        Surface(
            color = DeepTwilightSurface,
            border = BorderStroke(1.dp, GlassBorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MeridianCyan.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Forum,
                                contentDescription = null,
                                tint = MeridianCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Gemini Narrative Consistency Chat",
                                style = MaterialTheme.typography.titleSmall,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$worldName • Indexing ${nodes.size} nodes & ${links.size} links",
                                style = MaterialTheme.typography.labelSmall,
                                color = AstrolabeGold
                            )
                        }
                    }

                    if (messages.isNotEmpty()) {
                        IconButton(
                            onClick = onClearChat,
                            enabled = !isStreaming,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("clear_lore_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "Clear chat history",
                                tint = MutedStarlight
                            )
                        }
                    }
                }

                // Active Gemini Model Selector Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AiModelOption.entries.forEach { option ->
                        val isChosen = selectedModel == option
                        FilterChip(
                            selected = isChosen,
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
                            modifier = Modifier.testTag("chat_model_chip_${option.name}")
                        )
                    }
                }

                // Focus Node Context Selector Strip
                if (nodes.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = focusNode == null,
                            onClick = { onSelectFocusNode(null) },
                            label = { Text("All Nodes (${nodes.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ConcordatEmerald.copy(alpha = 0.22f),
                                selectedLabelColor = ConcordatEmerald
                            ),
                            modifier = Modifier.testTag("chat_focus_all_nodes")
                        )
                        nodes.forEach { node ->
                            val nodeAccent = resolveNodeColor(node)
                            FilterChip(
                                selected = focusNode?.id == node.id,
                                onClick = {
                                    onSelectFocusNode(if (focusNode?.id == node.id) null else node.id)
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(nodeAccent)
                                    )
                                },
                                label = { Text(node.title.take(22)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = nodeAccent.copy(alpha = 0.22f),
                                    selectedLabelColor = nodeAccent
                                ),
                                modifier = Modifier.testTag("chat_focus_node_${node.id}")
                            )
                        }
                    }
                }
            }
        }

        // 2. Scrollable Conversation Transcript
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty()) {
                ChatEmptyStateOverview(
                    worldName = worldName,
                    nodes = nodes,
                    links = links,
                    focusNode = focusNode,
                    selectedModel = selectedModel,
                    onRunStarterScan = { prompt ->
                        onSendMessage(prompt, focusNode)
                    },
                    onJumpToCanvas = onJumpToCanvas
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp)
                        .testTag("lore_chat_message_list"),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        LoreChatBubble(
                            message = msg,
                            onRetry = if (msg.isError && !lastUserPrompt.isNullOrBlank()) {
                                { onSendMessage(lastUserPrompt, focusNode) }
                            } else null
                        )
                    }
                }
            }
        }

        // 3. Quick Prompt Suggestions + Bottom Message Composer
        Surface(
            color = DeepTwilightSurface,
            border = BorderStroke(1.dp, GlassBorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (nodes.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CONSISTENCY_QUICK_PROMPTS.forEachIndexed { idx, preset ->
                            Surface(
                                color = ElevatedCodexCard,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clickable(enabled = !isStreaming) {
                                        onSendMessage(preset.fullPrompt, focusNode)
                                    }
                                    .testTag("chat_quick_prompt_$idx")
                            ) {
                                Text(
                                    text = preset.chipLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MeridianCyan,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = composerText,
                        onValueChange = { composerText = it },
                        placeholder = {
                            Text(
                                text = if (focusNode != null) {
                                    "Ask Gemini about ${focusNode.title}'s consistency..."
                                } else {
                                    "Ask Gemini to check lore consistency or suggest links..."
                                },
                                maxLines = 1
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MeridianCyan,
                            unfocusedBorderColor = GlassBorderSubtle,
                            focusedContainerColor = ElevatedCodexCard,
                            unfocusedContainerColor = ElevatedCodexCard
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lore_chat_input")
                    )

                    FilledIconButton(
                        onClick = {
                            val textToSend = composerText.trim()
                            if (textToSend.isNotBlank()) {
                                composerText = ""
                                onSendMessage(textToSend, focusNode)
                            }
                        },
                        enabled = !isStreaming && composerText.isNotBlank(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = AstrolabeGold,
                            contentColor = ObsidianNight,
                            disabledContainerColor = ElevatedCodexCard,
                            disabledContentColor = MutedStarlight
                        ),
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("lore_chat_send_button")
                    ) {
                        if (isStreaming) {
                            CircularProgressIndicator(
                                color = AstrolabeGold,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send consistency prompt to Gemini"
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatEmptyStateOverview(
    worldName: String,
    nodes: List<LoreNode>,
    links: List<LoreLink>,
    focusNode: LoreNode?,
    selectedModel: AiModelOption,
    onRunStarterScan: (String) -> Unit,
    onJumpToCanvas: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
            border = BorderStroke(1.2.dp, MeridianCyan.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.FactCheck,
                        contentDescription = null,
                        tint = AstrolabeGold,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Narrative Consistency Advisor",
                        style = MaterialTheme.typography.titleMedium,
                        color = ParchmentWhite,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = if (nodes.isEmpty()) {
                        "\"$worldName\" has no lore nodes yet. Add characters, locations, events, or universal laws on the graph, or chat with ${selectedModel.displayTitle} to brainstorm consistent foundational rules."
                    } else {
                        "Chat directly with ${selectedModel.displayTitle} grounded on all ${nodes.size} lore nodes and ${links.size} links in \"$worldName\" to spot contradictions, align timelines, and strengthen your story."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedStarlight
                )

                if (nodes.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NodeCategory.entries.forEach { cat ->
                            val count = nodes.count { it.category == cat }
                            if (count > 0) {
                                Surface(
                                    color = DeepTwilightSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, GlassBorderSubtle)
                                ) {
                                    Text(
                                        text = "$count ${cat.label}${if (count == 1) "" else "s"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AstrolabeGold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val prompt = if (focusNode != null) {
                                "Analyze \"${focusNode.title}\" against every other node in \"$worldName\" for contradictions, timeline gaps, and consistency improvements."
                            } else {
                                "Perform a comprehensive narrative consistency review of all ${nodes.size} lore nodes and ${links.size} links in \"$worldName\". List potential contradictions and concrete suggestions."
                            }
                            onRunStarterScan(prompt)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MeridianCyan,
                            contentColor = ObsidianNight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("chat_initial_consistency_scan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (focusNode != null) {
                                "Analyze \"${focusNode.title}\" in Chat"
                            } else {
                                "Analyze ${nodes.size} Lore Nodes Now"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Button(
                        onClick = onJumpToCanvas,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AstrolabeGold,
                            contentColor = ObsidianNight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Hub,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Lore Graph Canvas", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LoreChatBubble(
    message: LoreChatMessage,
    onRetry: (() -> Unit)? = null
) {
    val align = if (message.isUser) Alignment.CenterEnd else Alignment.CenterStart
    val containerColor = when {
        message.isError -> CrimsonRift.copy(alpha = 0.14f)
        message.isUser -> ArcaneViolet.copy(alpha = 0.28f)
        else -> ElevatedCodexCard
    }
    val borderColor = when {
        message.isError -> CrimsonRift
        message.isUser -> AstrolabeGold.copy(alpha = 0.65f)
        else -> MeridianCyan.copy(alpha = 0.55f)
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = align
    ) {
        Surface(
            color = containerColor,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (message.isUser) 16.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 16.dp
            ),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(if (message.isUser) 0.86f else 0.94f)
                .testTag(if (message.isUser) "chat_user_bubble_${message.id}" else "chat_ai_bubble_${message.id}")
        ) {
            Column(
                modifier = Modifier.padding(13.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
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
                        } else if (!message.isUser) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MeridianCyan,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = when {
                                message.isUser -> "You"
                                message.isError -> "Gemini Error"
                                message.modelUsed.isNotBlank() -> message.modelUsed
                                else -> "Gemini Advisor"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                message.isError -> CrimsonRift
                                message.isUser -> AstrolabeGold
                                else -> MeridianCyan
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (!message.focusNodeTitle.isNullOrBlank()) {
                        Surface(
                            color = DeepTwilightSurface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(0.8.dp, GlassBorderSubtle)
                        ) {
                            Text(
                                text = "Focus: ${message.focusNodeTitle.take(18)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ConcordatEmerald,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
                            color = MeridianCyan,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Analyzing your lore graph...",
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
                    if (message.isStreaming) {
                        Text(
                            text = "Streaming suggestions...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MeridianCyan
                        )
                    }
                }

                if (message.isError && onRetry != null) {
                    Surface(
                        color = CrimsonRift.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CrimsonRift),
                        modifier = Modifier.clickable { onRetry() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Retry",
                                tint = CrimsonRift,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Retry",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonRift,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
