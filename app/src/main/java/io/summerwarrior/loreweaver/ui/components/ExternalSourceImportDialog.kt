package io.summerwarrior.loreweaver.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.summerwarrior.loreweaver.data.model.NodeCategory
import io.summerwarrior.loreweaver.data.repository.ExternalSourceKind
import io.summerwarrior.loreweaver.data.repository.RealWorldSourceExtract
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
import io.summerwarrior.loreweaver.ui.viewmodel.ExternalSourceHubUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExternalSourceImportDialog(
    worldName: String,
    existingNodeCount: Int,
    hubState: ExternalSourceHubUiState,
    onDismiss: () -> Unit,
    onFetchLinkOrText: (queryOrUrl: String, supplementaryNotes: String, sourceKind: ExternalSourceKind) -> Unit,
    onImportLocalFile: (uri: Uri) -> Unit,
    onCapturedFromBrowser: (
        title: String,
        url: String,
        extractedText: String,
        provider: String,
        sourceKind: ExternalSourceKind
    ) -> Unit,
    onSaveDirectNode: (extract: RealWorldSourceExtract, category: NodeCategory, customTitle: String) -> Unit,
    onAiHarmonizeNode: (extract: RealWorldSourceExtract, category: NodeCategory) -> Unit,
    onAiExtractMultiNodeCluster: (extract: RealWorldSourceExtract) -> Unit,
    onResetHubState: () -> Unit
) {
    var selectedKind by remember { mutableStateOf(ExternalSourceKind.PERSONAL_WIKI) }
    var urlOrTopic by remember { mutableStateOf("") }
    var pastedExcerpt by remember { mutableStateOf("") }
    var showBrowserDialog by remember { mutableStateOf(false) }
    var browserStartUrl by remember { mutableStateOf("https://www.fanfiction.net/") }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportLocalFile(uri)
        }
    }

    val defaultBrowserUrlForKind = when (selectedKind) {
        ExternalSourceKind.FANFICTION_NET -> "https://www.fanfiction.net/"
        ExternalSourceKind.GOOGLE_DOCS -> "https://docs.google.com/"
        ExternalSourceKind.PERSONAL_WIKI -> "https://en.wikipedia.org/"
        else -> "https://www.fanfiction.net/"
    }

    val placeholderForKind = when (selectedKind) {
        ExternalSourceKind.PERSONAL_WIKI -> "https://myworld.fandom.com/wiki/... or wiki URL"
        ExternalSourceKind.GOOGLE_DOCS -> "https://docs.google.com/document/d/.../edit"
        ExternalSourceKind.FANFICTION_NET -> "https://www.fanfiction.net/s/1234567/1/Story-Title"
        else -> "https://... (Wiki, Google Doc, or FanFiction.net URL)"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = DeepTwilightSurface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, GlassBorderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 760.dp)
                .testTag("external_source_import_dialog")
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Add Personal Wiki, Google Doc, or FanFiction.net",
                            style = MaterialTheme.typography.titleMedium,
                            color = ParchmentWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Import into $worldName ($existingNodeCount existing nodes)",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstrolabeGold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_external_source_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close importer",
                            tint = MutedStarlight
                        )
                    }
                }

                // Source Type Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        ExternalSourceKind.PERSONAL_WIKI to Icons.AutoMirrored.Filled.MenuBook,
                        ExternalSourceKind.GOOGLE_DOCS to Icons.Default.Description,
                        ExternalSourceKind.FANFICTION_NET to Icons.Default.Public
                    ).forEach { (kind, icon) ->
                        FilterChip(
                            selected = selectedKind == kind,
                            onClick = { selectedKind = kind },
                            leadingIcon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(kind.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MeridianCyan.copy(alpha = 0.22f),
                                selectedLabelColor = MeridianCyan,
                                selectedLeadingIconColor = MeridianCyan
                            ),
                            modifier = Modifier.testTag("external_kind_chip_${kind.name}")
                        )
                    }
                }

                // Source Guidance Banner
                Surface(
                    color = ElevatedCodexCard,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GlassBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when (selectedKind) {
                            ExternalSourceKind.PERSONAL_WIKI ->
                                "Supports Fandom, Miraheze, MediaWiki, Wikidot, Obsidian Publish, Wikipedia, or local .md/.txt/.html wiki exports."
                            ExternalSourceKind.GOOGLE_DOCS ->
                                "Paste any shared Google Docs link ('Anyone with link can view'), or open in the In-App Browser to sign in & capture private docs, or upload a .txt/.html export."
                            ExternalSourceKind.FANFICTION_NET ->
                                "Paste a https://www.fanfiction.net/s/... story URL. If Cloudflare blocks automated fetch, tap Open in App Browser to load & capture the chapter directly!"
                            else -> "Import outside lore sources via link, in-app browser, or local document."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedStarlight,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                // URL Input + Fetch Button
                OutlinedTextField(
                    value = urlOrTopic,
                    onValueChange = { urlOrTopic = it },
                    label = { Text("${selectedKind.label} URL or Page Title") },
                    placeholder = { Text(placeholderForKind) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("external_source_url_input")
                )

                OutlinedTextField(
                    value = pastedExcerpt,
                    onValueChange = { pastedExcerpt = it },
                    label = { Text("Optional: Paste Story / Wiki / Doc Text Directly") },
                    placeholder = { Text("Paste story prose, wiki markdown, or notes here if preferred...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("external_source_excerpt_input")
                )

                // Three Input Channels: Fetch Link / Open App Browser / Choose File
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            onFetchLinkOrText(urlOrTopic, pastedExcerpt, selectedKind)
                        },
                        enabled = hubState !is ExternalSourceHubUiState.Working &&
                            (urlOrTopic.isNotBlank() || pastedExcerpt.isNotBlank()),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MeridianCyan,
                            contentColor = ObsidianNight
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("external_source_fetch_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Fetch Link / Text", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            browserStartUrl = urlOrTopic.trim().ifBlank { defaultBrowserUrlForKind }
                            showBrowserDialog = true
                        },
                        enabled = hubState !is ExternalSourceHubUiState.Working,
                        border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.75f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("external_source_open_browser_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = AstrolabeGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open in App Browser", color = AstrolabeGold, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            openDocumentLauncher.launch(
                                arrayOf("text/plain", "text/markdown", "text/html", "application/json", "text/*")
                            )
                        },
                        enabled = hubState !is ExternalSourceHubUiState.Working,
                        border = BorderStroke(1.dp, ArcaneViolet.copy(alpha = 0.75f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("external_source_pick_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = null,
                            tint = ArcaneViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Upload File (.txt/.md/.html)", color = ParchmentWhite)
                    }
                }

                // Hub Status Output
                when (hubState) {
                    is ExternalSourceHubUiState.Idle -> Unit

                    is ExternalSourceHubUiState.Working -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                            border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = MeridianCyan,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = hubState.statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ParchmentWhite
                                )
                            }
                        }
                    }

                    is ExternalSourceHubUiState.Error -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CrimsonRift.copy(alpha = 0.12f)),
                            border = BorderStroke(1.dp, CrimsonRift.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("external_source_error_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Could Not Download Directly",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CrimsonRift,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = hubState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ParchmentWhite
                                )
                                if (hubState.suggestBrowserFallback) {
                                    Button(
                                        onClick = {
                                            browserStartUrl = hubState.failedUrl.ifBlank { defaultBrowserUrlForKind }
                                            showBrowserDialog = true
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AstrolabeGold,
                                            contentColor = ObsidianNight
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("external_source_browser_fallback_button")
                                    ) {
                                        Icon(Icons.Default.Language, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Open in App Browser & Capture Story", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    is ExternalSourceHubUiState.SourceReady -> {
                        val extract = hubState.extract
                        var customNodeTitle by remember(extract.sourceTitle) { mutableStateOf(extract.sourceTitle) }
                        var chosenCategory by remember(extract.sourceKind) {
                            mutableStateOf(
                                when (extract.sourceKind) {
                                    ExternalSourceKind.FANFICTION_NET.name -> NodeCategory.MYTH_RELIGION
                                    ExternalSourceKind.GOOGLE_DOCS.name -> NodeCategory.CULTURE
                                    else -> NodeCategory.LOCATION
                                }
                            )
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = ElevatedCodexCard),
                            border = BorderStroke(1.dp, ConcordatEmerald.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("external_source_ready_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = ConcordatEmerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Loaded (${extract.sourceProvider}) • ${extract.rawExtract.length} chars",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ConcordatEmerald,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = customNodeTitle,
                                    onValueChange = { customNodeTitle = it },
                                    label = { Text("Entry Title in LoreWeaver") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("external_source_title_edit")
                                )

                                Surface(
                                    color = ObsidianNight,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, GlassBorderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = extract.rawExtract.take(420) +
                                            if (extract.rawExtract.length > 420) "..." else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedStarlight,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }

                                Text(
                                    text = "Node Category for Direct Save / Single Node",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AstrolabeGold
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    NodeCategory.entries.forEach { cat ->
                                        FilterChip(
                                            selected = chosenCategory == cat,
                                            onClick = { chosenCategory = cat },
                                            label = { Text(cat.label) }
                                        )
                                    }
                                }

                                // Action 1: Direct Instant Save (Zero AI wait)
                                Button(
                                    onClick = {
                                        onSaveDirectNode(extract, chosenCategory, customNodeTitle)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ConcordatEmerald,
                                        contentColor = ObsidianNight
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("external_save_direct_button")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save Directly as Wiki / Story Node", fontWeight = FontWeight.Bold)
                                }

                                // Action 2: Gemini Multi-Node Cast, Locations & Graph Links Extraction
                                Button(
                                    onClick = { onAiExtractMultiNodeCluster(extract) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AstrolabeGold,
                                        contentColor = ObsidianNight
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("external_ai_extract_cluster_button")
                                ) {
                                    Icon(Icons.Default.Hub, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("AI Extract Characters, Places & Links", fontWeight = FontWeight.Bold)
                                }

                                // Action 3: Gemini Harmonize Single Node
                                OutlinedButton(
                                    onClick = { onAiHarmonizeNode(extract, chosenCategory) },
                                    border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("external_ai_harmonize_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MeridianCyan)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("AI Harmonize as Single Lore Node", color = MeridianCyan)
                                }
                            }
                        }
                    }

                    is ExternalSourceHubUiState.SavedSummary -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ConcordatEmerald.copy(alpha = 0.14f)),
                            border = BorderStroke(1.dp, ConcordatEmerald.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("external_source_saved_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = hubState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ConcordatEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            urlOrTopic = ""
                                            pastedExcerpt = ""
                                            onResetHubState()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Import Another")
                                    }
                                    Button(
                                        onClick = onDismiss,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ConcordatEmerald,
                                            contentColor = ObsidianNight
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Done", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBrowserDialog) {
        SourceWebViewImporterDialog(
            initialUrl = browserStartUrl,
            onDismiss = { showBrowserDialog = false },
            onCapturedSource = { title, url, extractedText, provider, sourceKind ->
                showBrowserDialog = false
                urlOrTopic = url
                onCapturedFromBrowser(title, url, extractedText, provider, sourceKind)
            }
        )
    }
}
