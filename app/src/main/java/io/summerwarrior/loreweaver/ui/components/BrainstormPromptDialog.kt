package io.summerwarrior.loreweaver.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.summerwarrior.loreweaver.data.ai.BrainstormPromptIdea
import io.summerwarrior.loreweaver.data.ai.BrainstormPromptMode
import io.summerwarrior.loreweaver.data.model.AiModelOption
import io.summerwarrior.loreweaver.data.model.LoreNode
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
import io.summerwarrior.loreweaver.ui.viewmodel.BrainstormPromptUiState

private fun promptTypeBadge(promptType: String): Pair<String, Color> = when (promptType) {
    "CHARACTER_BACKSTORY" -> "Character Backstory" to MeridianCyan
    "PLOT_TWIST" -> "Plot Twist" to AstrolabeGold
    "SECRET_MOTIVE" -> "Hidden Secret" to ArcaneViolet
    "CONFLICT_HOOK" -> "Conflict Hook" to CrimsonRift
    else -> "Story Prompt" to ConcordatEmerald
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrainstormPromptDialog(
    worldName: String,
    nodes: List<LoreNode>,
    selectedModel: AiModelOption,
    promptState: BrainstormPromptUiState,
    initialFocusNodeId: String? = null,
    onGeneratePrompt: (mode: BrainstormPromptMode, focusNode: LoreNode?, customAngle: String) -> Unit,
    onSaveIdeaAsNode: (BrainstormPromptIdea) -> Unit,
    onExploreIdeaInChat: (BrainstormPromptIdea, LoreNode?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMode by remember { mutableStateOf(BrainstormPromptMode.MIXED) }
    var selectedFocusNodeId by remember(initialFocusNodeId) { mutableStateOf(initialFocusNodeId) }
    var customAngle by remember { mutableStateOf("") }
    var savedIdeaHeadlines by remember { mutableStateOf<Set<String>>(emptySet()) }

    val focusNode = remember(selectedFocusNodeId, nodes) {
        nodes.firstOrNull { it.id == selectedFocusNodeId }
    }
    val isLoading = promptState is BrainstormPromptUiState.Loading

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = DeepTwilightSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 780.dp)
                .testTag("brainstorm_prompt_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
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
                                text = "Brainstorm Story Prompts",
                                style = MaterialTheme.typography.titleMedium,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$worldName • ${nodes.size} workspace node${if (nodes.size == 1) "" else "s"} • ${selectedModel.displayTitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AstrolabeGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_brainstorm_prompt_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Prompt Generator",
                            tint = MutedStarlight
                        )
                    }
                }

                // Mode Selector Chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Prompt Focus",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedStarlight,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BrainstormPromptMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { selectedMode = mode },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AstrolabeGold.copy(alpha = 0.22f),
                                    selectedLabelColor = AstrolabeGold
                                ),
                                modifier = Modifier.testTag("brainstorm_mode_${mode.name}")
                            )
                        }
                    }
                }

                // Focus Existing Workspace Node Selector
                if (nodes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Anchor on Existing Workspace Node (Optional)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedStarlight,
                            fontWeight = FontWeight.SemiBold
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
                                label = { Text("All Nodes (${nodes.size})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MeridianCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = MeridianCyan
                                )
                            )
                            nodes.forEach { node ->
                                val accent = resolveNodeColor(node)
                                FilterChip(
                                    selected = selectedFocusNodeId == node.id,
                                    onClick = {
                                        selectedFocusNodeId = if (selectedFocusNodeId == node.id) null else node.id
                                    },
                                    label = {
                                        Text(
                                            text = node.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = accent.copy(alpha = 0.24f),
                                        selectedLabelColor = accent
                                    )
                                )
                            }
                        }
                    }
                }

                // Optional Tone / Steering Angle Input
                OutlinedTextField(
                    value = customAngle,
                    onValueChange = { customAngle = it },
                    label = { Text("Optional Tone or Angle") },
                    placeholder = { Text("e.g., tragic betrayal, secret lineage, heist gone wrong...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AstrolabeGold,
                        unfocusedBorderColor = GlassBorderSubtle
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("brainstorm_custom_angle_input")
                )

                // Primary Generate Prompt CTA Button
                Button(
                    onClick = {
                        savedIdeaHeadlines = emptySet()
                        onGeneratePrompt(selectedMode, focusNode, customAngle)
                    },
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AstrolabeGold,
                        contentColor = ObsidianNight
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("brainstorm_generate_prompt_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = ObsidianNight,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generating Prompts...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = if (promptState is BrainstormPromptUiState.Success) {
                                Icons.Default.Refresh
                            } else {
                                Icons.Default.AutoAwesome
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (promptState is BrainstormPromptUiState.Success) {
                                "Generate New Prompts"
                            } else {
                                "Generate Prompt"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                HorizontalDivider(color = GlassBorderSubtle)

                // Result / Status Display
                when (promptState) {
                    is BrainstormPromptUiState.Idle -> {
                        Surface(
                            color = ElevatedCodexCard,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, GlassBorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Ready to Brainstorm with Gemini",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ParchmentWhite,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (nodes.isEmpty()) {
                                        "Tap Generate Prompt to spark initial character backstories and plot twists for $worldName."
                                    } else {
                                        "Gemini will read your ${nodes.size} workspace node${if (nodes.size == 1) "" else "s"} and weave existing characters, eras, traits, and connections into fresh backstory hooks and plot twists."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedStarlight
                                )
                            }
                        }
                    }

                    is BrainstormPromptUiState.Loading -> {
                        Surface(
                            color = ElevatedCodexCard,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = AstrolabeGold,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = promptState.statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ParchmentWhite
                                )
                            }
                        }
                    }

                    is BrainstormPromptUiState.Error -> {
                        Surface(
                            color = CrimsonRift.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CrimsonRift.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WarningAmber,
                                        contentDescription = null,
                                        tint = CrimsonRift,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Could Not Generate Prompts",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CrimsonRift,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = promptState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ParchmentWhite
                                )
                            }
                        }
                    }

                    is BrainstormPromptUiState.Success -> {
                        // World Theme Hook Summary
                        Surface(
                            color = ArcaneViolet.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ArcaneViolet.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${promptState.bundle.modeLabel} • ${promptState.modelUsed}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AstrolabeGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = promptState.bundle.worldThemeHook,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ParchmentWhite,
                                    fontStyle = FontStyle.Italic
                                )
                            }
                        }

                        // Individual Prompt Idea Cards
                        promptState.bundle.ideas.forEachIndexed { idx, idea ->
                            val (badgeLabel, badgeColor) = promptTypeBadge(idea.promptType)
                            val isSaved = idea.headline in savedIdeaHeadlines

                            Surface(
                                color = ElevatedCodexCard,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("brainstorm_idea_card_$idx")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Surface(
                                            color = badgeColor.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f))
                                        ) {
                                            Text(
                                                text = badgeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeColor,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Text(
                                            text = "#${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedStarlight
                                        )
                                    }

                                    Text(
                                        text = idea.headline,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ParchmentWhite,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text(
                                        text = idea.writingPrompt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ParchmentWhite.copy(alpha = 0.94f)
                                    )

                                    if (idea.narrativePayoff.isNotBlank()) {
                                        Surface(
                                            color = DeepTwilightSurface,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, GlassBorderSubtle),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Narrative Payoff: ${idea.narrativePayoff}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MutedStarlight,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }

                                    if (idea.involvedNodeTitles.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            idea.involvedNodeTitles.forEach { title ->
                                                Surface(
                                                    color = MeridianCyan.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.4f))
                                                ) {
                                                    Text(
                                                        text = title,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MeridianCyan,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))

                                    // Action Row: Save as Lore Node + Explore in AI Chat
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                if (!isSaved) {
                                                    savedIdeaHeadlines = savedIdeaHeadlines + idea.headline
                                                    onSaveIdeaAsNode(idea)
                                                }
                                            },
                                            enabled = !isSaved,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isSaved) ConcordatEmerald.copy(alpha = 0.25f) else ConcordatEmerald,
                                                contentColor = if (isSaved) ConcordatEmerald else ObsidianNight
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("brainstorm_save_node_$idx")
                                        ) {
                                            Icon(
                                                imageVector = if (isSaved) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = if (isSaved) "Saved to Graph" else "Save as Node",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = { onExploreIdeaInChat(idea, focusNode) },
                                            border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.65f)),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("brainstorm_explore_chat_$idx")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Forum,
                                                contentDescription = null,
                                                tint = MeridianCyan,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "Explore in Chat",
                                                color = MeridianCyan,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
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
}
