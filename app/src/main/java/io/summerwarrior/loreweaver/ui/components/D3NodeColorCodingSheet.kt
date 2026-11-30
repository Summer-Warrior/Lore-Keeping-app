package io.summerwarrior.loreweaver.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.model.NodeCategory
import io.summerwarrior.loreweaver.ui.theme.AstrolabeGold
import io.summerwarrior.loreweaver.ui.theme.DeepTwilightSurface
import io.summerwarrior.loreweaver.ui.theme.ElevatedCodexCard
import io.summerwarrior.loreweaver.ui.theme.GlassBorderSubtle
import io.summerwarrior.loreweaver.ui.theme.MeridianCyan
import io.summerwarrior.loreweaver.ui.theme.MutedStarlight
import io.summerwarrior.loreweaver.ui.theme.ObsidianNight
import io.summerwarrior.loreweaver.ui.theme.ParchmentWhite

private val HEX_COLOR_REGEX = Regex("^#?[0-9A-Fa-f]{6}$")

fun nodeCategoryShapeSymbol(category: NodeCategory): String = when (category) {
    NodeCategory.CHARACTER -> "●"
    NodeCategory.LOCATION -> "■"
    NodeCategory.TIMELINE_EVENT -> "◆"
    NodeCategory.FACTION, NodeCategory.UNIVERSAL_LAW -> "⬡"
    else -> "▢"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun D3NodeColorCodingSheet(
    nodes: List<LoreNode>,
    categoryColorOverrides: Map<NodeCategory, String>,
    initialCategory: NodeCategory = NodeCategory.CHARACTER,
    onAssignCategoryColor: (NodeCategory, String) -> Unit,
    onApplyPreset: (String, Map<NodeCategory, String>) -> Unit,
    onResetDefaultColors: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }

    val activeHex = categoryHex(selectedCategory.name, categoryColorOverrides)
    val activeColor = categoryColor(selectedCategory.name, categoryColorOverrides)

    var customHexInput by remember(selectedCategory, activeHex) { mutableStateOf(activeHex.uppercase()) }
    LaunchedEffect(activeHex) {
        customHexInput = activeHex.uppercase()
    }

    val isCustomHexValid = remember(customHexInput) {
        HEX_COLOR_REGEX.matches(customHexInput.trim())
    }
    val previewCustomColor = remember(customHexInput, isCustomHexValid, activeColor) {
        if (isCustomHexValid) {
            val clean = customHexInput.trim().let { if (it.startsWith("#")) it else "#$it" }
            parseHexColor(clean, activeColor)
        } else {
            activeColor
        }
    }

    val categoryCounts = remember(nodes) {
        NodeCategory.entries.associateWith { cat -> nodes.count { it.category == cat } }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DeepTwilightSurface,
        contentColor = ParchmentWhite,
        modifier = Modifier.testTag("d3_color_coding_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                            .background(activeColor.copy(alpha = 0.2f))
                            .border(1.2.dp, activeColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = activeColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "D3 Node Color Coding",
                            style = MaterialTheme.typography.titleMedium,
                            color = ParchmentWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Assign colors by node type for instant visual clarity",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedStarlight
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("d3_color_sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Color Coding Studio",
                        tint = MutedStarlight
                    )
                }
            }

            // 1. Quick Color Scheme Presets + Reset Defaults
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quick Color Schemes",
                        style = MaterialTheme.typography.labelMedium,
                        color = AstrolabeGold,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = ElevatedCodexCard,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GlassBorderSubtle),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onResetDefaultColors() }
                            .testTag("d3_reset_default_colors_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = "Reset Default Colors",
                                tint = MutedStarlight,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Reset Defaults",
                                style = MaterialTheme.typography.labelSmall,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LORE_COLOR_SCHEME_PRESETS.forEach { preset ->
                        val charColor = parseHexColor(preset.palette[NodeCategory.CHARACTER] ?: "#34D399")
                        val locColor = parseHexColor(preset.palette[NodeCategory.LOCATION] ?: "#38BDF8")
                        val plotColor = parseHexColor(preset.palette[NodeCategory.TIMELINE_EVENT] ?: "#EF4444")
                        Surface(
                            color = ElevatedCodexCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, GlassBorderSubtle),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onApplyPreset(preset.title, preset.palette) }
                                .testTag("d3_color_preset_${preset.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(charColor))
                                    Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(locColor))
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(plotColor))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = preset.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ParchmentWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = preset.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedStarlight
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = GlassBorderSubtle)

            // 2. Select Node Type to Color-Code
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "1. Select Node Type",
                    style = MaterialTheme.typography.labelMedium,
                    color = MeridianCyan,
                    fontWeight = FontWeight.Bold
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NodeCategory.entries.forEach { cat ->
                        val catColor = categoryColor(cat.name, categoryColorOverrides)
                        val isSelected = selectedCategory == cat
                        val count = categoryCounts[cat] ?: 0
                        Surface(
                            color = if (isSelected) catColor.copy(alpha = 0.24f) else ElevatedCodexCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isSelected) 1.8.dp else 1.dp,
                                color = if (isSelected) catColor else catColor.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedCategory = cat }
                                .testTag("d3_color_type_${cat.name}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = nodeCategoryShapeSymbol(cat),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = catColor
                                )
                                Text(
                                    text = if (count > 0) "${cat.label} ($count)" else cat.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) ParchmentWhite else MutedStarlight,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 3. Assign Color to Selected Node Type
            Surface(
                color = ElevatedCodexCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, activeColor.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(activeColor.copy(alpha = 0.24f))
                                    .border(2.dp, activeColor, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = nodeCategoryShapeSymbol(selectedCategory),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = activeColor
                                )
                            }
                            Column {
                                Text(
                                    text = "2. Color for ${selectedCategory.label}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ParchmentWhite,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Active: ${activeHex.uppercase()} • ${categoryCounts[selectedCategory] ?: 0} node(s) in world",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = activeColor
                                )
                            }
                        }
                    }

                    // Curated Swatch Grid
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LORE_COLOR_SWATCHES.forEach { swatch ->
                            val isAssigned = activeHex.equals(swatch.hex, ignoreCase = true)
                            Surface(
                                color = if (isAssigned) swatch.color.copy(alpha = 0.25f) else DeepTwilightSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (isAssigned) 2.dp else 1.dp,
                                    color = if (isAssigned) swatch.color else swatch.color.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onAssignCategoryColor(selectedCategory, swatch.hex)
                                    }
                                    .testTag("d3_swatch_${selectedCategory.name}_${swatch.hex.removePrefix("#")}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(swatch.color)
                                            .border(
                                                width = if (isAssigned) 2.dp else 1.dp,
                                                color = if (isAssigned) ParchmentWhite else ObsidianNight,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isAssigned) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = ObsidianNight,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = swatch.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isAssigned) ParchmentWhite else MutedStarlight,
                                        fontWeight = if (isAssigned) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    // Custom Hex Input Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(previewCustomColor)
                                .border(1.5.dp, ParchmentWhite.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        )
                        OutlinedTextField(
                            value = customHexInput,
                            onValueChange = { next ->
                                if (next.length <= 7) customHexInput = next.uppercase()
                            },
                            label = { Text("Custom Hex (#RRGGBB)") },
                            singleLine = true,
                            isError = customHexInput.isNotBlank() && !isCustomHexValid,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = previewCustomColor,
                                unfocusedBorderColor = GlassBorderSubtle,
                                focusedTextColor = ParchmentWhite,
                                unfocusedTextColor = ParchmentWhite,
                                focusedLabelColor = previewCustomColor,
                                unfocusedLabelColor = MutedStarlight
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("d3_custom_hex_input")
                        )
                        Button(
                            onClick = {
                                if (isCustomHexValid) {
                                    val clean = customHexInput.trim().let {
                                        if (it.startsWith("#")) it.uppercase() else "#${it.uppercase()}"
                                    }
                                    onAssignCategoryColor(selectedCategory, clean)
                                }
                            },
                            enabled = isCustomHexValid,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = previewCustomColor,
                                contentColor = ObsidianNight
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .testTag("d3_apply_custom_hex_button")
                        ) {
                            Text("Apply", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
