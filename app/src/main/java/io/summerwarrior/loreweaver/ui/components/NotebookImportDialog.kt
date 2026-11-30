package io.summerwarrior.loreweaver.ui.components

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.UploadFile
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.summerwarrior.loreweaver.data.importexport.NotebookBundleImporter
import io.summerwarrior.loreweaver.data.importexport.NotebookImportBundle
import io.summerwarrior.loreweaver.data.importexport.NotebookMergePlan
import io.summerwarrior.loreweaver.data.importexport.NotebookMergePlanner
import io.summerwarrior.loreweaver.data.importexport.NotebookParseResult
import io.summerwarrior.loreweaver.data.media.AndroidLocalMediaVault
import io.summerwarrior.loreweaver.data.media.LoreMediaVaultGateway
import io.summerwarrior.loreweaver.data.media.MediaSaveResult
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreMediaRef
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.ui.theme.AstrolabeGold
import io.summerwarrior.loreweaver.ui.theme.ConcordatEmerald
import io.summerwarrior.loreweaver.ui.theme.CrimsonRift
import io.summerwarrior.loreweaver.ui.theme.FoundryBorderSubtle
import io.summerwarrior.loreweaver.ui.theme.FoundryCardSurface
import io.summerwarrior.loreweaver.ui.theme.FoundryCyanAccent
import io.summerwarrior.loreweaver.ui.theme.FoundryObsidianBg
import io.summerwarrior.loreweaver.ui.theme.MutedStarlight
import io.summerwarrior.loreweaver.ui.theme.ParchmentWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val NOTEBOOK_IMPORT_TAG = "NotebookImportDialog"

private enum class NotebookImportTab(val label: String) {
    COPY_PROMPT("Copy Gemini Prompt"),
    IMPORT_AND_IMAGES("Import & Images")
}

private enum class NotebookPromptMode(val label: String) {
    CANVAS_MARKDOWN("Canvas Document (.md)"),
    JSON_PACKET("Canvas Code / Chat (JSON)")
}

private data class ParsedImportPreview(
    val bundle: NotebookImportBundle,
    val plan: NotebookMergePlan,
    val uniqueMediaRefs: List<LoreMediaRef>
)

/**
 * Hardware-Foundry Obsidian modal dialog for lossless Gemini Notebook & Gemini Canvas bulk import
 * (Markdown, Google Docs `.md` with embedded Base64 images, and JSON packets) plus multi-image
 * vault binding and live batch merge preview.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotebookImportDialog(
    worldName: String,
    existingNodes: List<LoreNode>,
    existingLinks: List<LoreLink>,
    onCommitBundle: (
        bundle: NotebookImportBundle,
        mediaVault: LoreMediaVaultGateway,
        onComplete: (String) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val mediaVault = remember(context) { AndroidLocalMediaVault(context) }

    var activeTab by remember { mutableStateOf(NotebookImportTab.IMPORT_AND_IMAGES) }
    var promptMode by remember { mutableStateOf(NotebookPromptMode.CANVAS_MARKDOWN) }
    var rawInput by remember { mutableStateOf("") }
    var loadedFileLabel by remember { mutableStateOf<String?>(null) }

    var isWorking by remember { mutableStateOf(false) }
    var workingLabel by remember { mutableStateOf("") }
    var isCommitting by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isStatusError by remember { mutableStateOf(false) }

    var parsedPreview by remember { mutableStateOf<ParsedImportPreview?>(null) }
    var vaultRefreshTick by remember { mutableIntStateOf(0) }
    var pendingBindSlotFilename by remember { mutableStateOf<String?>(null) }

    fun parseCurrentInput(sourceText: String) {
        if (sourceText.isBlank()) {
            parsedPreview = null
            statusMessage = "Paste Gemini Canvas Markdown/JSON or load a .md/.json file first."
            isStatusError = true
            return
        }
        isWorking = true
        workingLabel = "Parsing Notebook bundle & planning graph merge..."
        statusMessage = null
        isStatusError = false

        scope.launch {
            val parseResult = withContext(Dispatchers.Default) {
                NotebookBundleImporter.parseNotebookOutput(sourceText)
            }
            when (parseResult) {
                is NotebookParseResult.Failure -> {
                    parsedPreview = null
                    isWorking = false
                    statusMessage = parseResult.reason
                    isStatusError = true
                }

                is NotebookParseResult.Success -> {
                    val bundle = parseResult.bundle
                    val plan = withContext(Dispatchers.Default) {
                        NotebookMergePlanner.planMerge(
                            bundle = bundle,
                            existingNodes = existingNodes,
                            existingLinks = existingLinks
                        )
                    }
                    val uniqueMedia = LinkedHashMap<String, LoreMediaRef>()
                    bundle.nodes.forEach { node ->
                        node.media.forEach { ref ->
                            val key = ref.filename.lowercase()
                            if (key !in uniqueMedia) {
                                uniqueMedia[key] = ref
                            }
                        }
                    }
                    parsedPreview = ParsedImportPreview(
                        bundle = bundle,
                        plan = plan,
                        uniqueMediaRefs = uniqueMedia.values.toList()
                    )
                    vaultRefreshTick++
                    isWorking = false
                    statusMessage = "Parsed ${bundle.nodes.size} nodes (${bundle.formatDetected}). Review image slots or tap Commit Batch."
                    isStatusError = false
                }
            }
        }
    }

    // SAF single document loader (.md / .json / .txt up to 24 MB)
    val loadDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isWorking = true
        workingLabel = "Reading document into importer..."
        statusMessage = null
        isStatusError = false

        scope.launch {
            val readResult = withContext(Dispatchers.IO) {
                mediaVault.readLargeTextDocumentFromUri(uri)
            }
            readResult.onSuccess { text ->
                rawInput = text
                loadedFileLabel = "Loaded ${text.length} chars from document"
                parseCurrentInput(text)
            }.onFailure { err ->
                Log.e(NOTEBOOK_IMPORT_TAG, "Failed to read selected .md/.json document", err)
                isWorking = false
                statusMessage = err.localizedMessage ?: "Failed to read selected document."
                isStatusError = true
            }
        }
    }

    // SAF single-image binder for a specific missing media slot
    val bindSingleSlotLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetFilename = pendingBindSlotFilename
        pendingBindSlotFilename = null
        if (uri == null || targetFilename.isNullOrBlank()) return@rememberLauncherForActivityResult

        isWorking = true
        workingLabel = "Binding image to $targetFilename..."
        scope.launch {
            val saveResult = withContext(Dispatchers.IO) {
                mediaVault.importImageToExactFilename(uri, targetFilename)
            }
            isWorking = false
            vaultRefreshTick++
            when (saveResult) {
                is MediaSaveResult.Saved -> {
                    statusMessage = "Bound '${saveResult.filename}' (${saveResult.byteCount / 1024} KB) to local media vault."
                    isStatusError = false
                }

                is MediaSaveResult.Failure -> {
                    Log.e(NOTEBOOK_IMPORT_TAG, "Slot bind failed for '$targetFilename': ${saveResult.reason}")
                    statusMessage = saveResult.reason
                    isStatusError = true
                }
            }
        }
    }

    // SAF multi-image auto-match picker (uses OpenableColumns.DISPLAY_NAME)
    val pickMultipleImagesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        isWorking = true
        workingLabel = "Importing ${uris.size} image plate(s) into local vault..."
        scope.launch {
            var savedCount = 0
            var failedCount = 0
            val savedNames = mutableListOf<String>()
            withContext(Dispatchers.IO) {
                uris.forEach { uri ->
                    when (val result = mediaVault.importImageFromUri(uri)) {
                        is MediaSaveResult.Saved -> {
                            savedCount++
                            savedNames += result.filename
                        }

                        is MediaSaveResult.Failure -> {
                            failedCount++
                            Log.e(NOTEBOOK_IMPORT_TAG, "Multi-image import failed: ${result.reason}")
                        }
                    }
                }
            }
            isWorking = false
            vaultRefreshTick++
            val preview = parsedPreview
            val matchedSlots = if (preview != null) {
                val savedLower = savedNames.map { it.lowercase() }.toSet()
                preview.uniqueMediaRefs.count { it.filename.lowercase() in savedLower }
            } else {
                0
            }
            statusMessage = buildString {
                append("Imported $savedCount image plate")
                if (savedCount != 1) append("s")
                append(" into local vault")
                if (matchedSlots > 0) {
                    append(" ($matchedSlots auto-matched to batch slots)")
                }
                if (failedCount > 0) {
                    append(" • $failedCount failed")
                }
                append(".")
            }
            isStatusError = savedCount == 0 && failedCount > 0
        }
    }

    val storedVaultFilenames = remember(vaultRefreshTick) {
        mediaVault.listStoredFilenames().map { it.lowercase() }.toSet()
    }

    Dialog(
        onDismissRequest = { if (!isCommitting) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isCommitting,
            dismissOnClickOutside = false
        )
    ) {
        BackHandler(enabled = !isCommitting, onBack = onDismiss)

        Surface(
            color = FoundryObsidianBg,
            modifier = Modifier
                .fillMaxSize()
                .testTag("notebook_import_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Header Bar
                Surface(
                    color = FoundryCardSurface,
                    border = BorderStroke(1.dp, FoundryBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .background(FoundryCyanAccent)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(FoundryCyanAccent.copy(alpha = 0.14f))
                                        .border(1.2.dp, FoundryCyanAccent, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = FoundryCyanAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Gemini Canvas & Notebook Import",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ParchmentWhite,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Target World: $worldName • Lossless Bulk Upsert + Media Vault",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FoundryCyanAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                enabled = !isCommitting,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("notebook_import_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close Notebook Import Dialog",
                                    tint = ParchmentWhite
                                )
                            }
                        }

                        // 2-Tab Selector Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NotebookImportTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                Surface(
                                    color = if (selected) {
                                        FoundryCyanAccent.copy(alpha = 0.18f)
                                    } else {
                                        FoundryObsidianBg
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (selected) FoundryCyanAccent else FoundryBorderSubtle
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { activeTab = tab }
                                        .testTag("notebook_import_tab_${tab.name.lowercase()}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) FoundryCyanAccent else MutedStarlight,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Body Content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!statusMessage.isNullOrBlank()) {
                        Surface(
                            color = if (isStatusError) {
                                CrimsonRift.copy(alpha = 0.14f)
                            } else {
                                ConcordatEmerald.copy(alpha = 0.14f)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isStatusError) CrimsonRift else ConcordatEmerald
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("notebook_import_status_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isStatusError) {
                                        Icons.Default.WarningAmber
                                    } else {
                                        Icons.Default.CheckCircle
                                    },
                                    contentDescription = null,
                                    tint = if (isStatusError) CrimsonRift else ConcordatEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = statusMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ParchmentWhite
                                )
                            }
                        }
                    }

                    when (activeTab) {
                        NotebookImportTab.COPY_PROMPT -> {
                            val activePrompt = when (promptMode) {
                                NotebookPromptMode.CANVAS_MARKDOWN ->
                                    NotebookBundleImporter.GEMINI_CANVAS_MARKDOWN_PROMPT
                                NotebookPromptMode.JSON_PACKET ->
                                    NotebookBundleImporter.GEMINI_NOTEBOOK_JSON_PROMPT
                            }

                            // 3-Step Workflow Tip Card
                            Surface(
                                color = FoundryCardSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "ZERO-LOSS CANVAS + IMAGES WORKFLOW",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AstrolabeGold,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp
                                    )
                                    Text(
                                        text = "1. Copy either prompt below into your Gemini Notebook with Canvas enabled.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ParchmentWhite
                                    )
                                    Text(
                                        text = "2. Export the Canvas Document -> Google Docs -> Download -> Markdown (.md) to bundle all embedded Base64 images automatically.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ParchmentWhite
                                    )
                                    Text(
                                        text = "3. Switch to 'Import & Images', load the .md/.json file (or paste), verify slots, and commit to your graph.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedStarlight
                                    )
                                }
                            }

                            // Prompt Format Toggle Chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NotebookPromptMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = promptMode == mode,
                                        onClick = { promptMode = mode },
                                        label = { Text(mode.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = FoundryCyanAccent.copy(alpha = 0.2f),
                                            selectedLabelColor = FoundryCyanAccent
                                        ),
                                        modifier = Modifier.testTag("prompt_mode_${mode.name.lowercase()}")
                                    )
                                }
                            }

                            // Scrollable Prompt Preview Box
                            Surface(
                                color = FoundryCardSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, FoundryBorderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 220.dp, max = 360.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(14.dp)
                                ) {
                                    Text(
                                        text = activePrompt,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ParchmentWhite,
                                        fontFamily = FontFamily.Monospace,
                                        lineHeight = 18.sp
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(activePrompt))
                                    statusMessage = "Copied ${promptMode.label} prompt to clipboard."
                                    isStatusError = false
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FoundryCyanAccent,
                                    contentColor = FoundryObsidianBg
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("copy_gemini_notebook_prompt_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "1-Tap Copy Prompt",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        NotebookImportTab.IMPORT_AND_IMAGES -> {
                            // Input Sources Row: Paste Clipboard + Load .md/.json File
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val clip = clipboardManager.getText()?.text.orEmpty()
                                        if (clip.isBlank()) {
                                            statusMessage = "Clipboard is empty."
                                            isStatusError = true
                                        } else {
                                            rawInput = clip
                                            loadedFileLabel = "Pasted ${clip.length} chars from clipboard"
                                            parseCurrentInput(clip)
                                        }
                                    },
                                    enabled = !isWorking && !isCommitting,
                                    border = BorderStroke(1.dp, FoundryCyanAccent.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("notebook_paste_clipboard_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentPaste,
                                        contentDescription = null,
                                        tint = FoundryCyanAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Paste Clipboard",
                                        color = FoundryCyanAccent,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        loadDocumentLauncher.launch(
                                            arrayOf(
                                                "text/*",
                                                "application/json",
                                                "application/octet-stream"
                                            )
                                        )
                                    },
                                    enabled = !isWorking && !isCommitting,
                                    border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.75f)),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("notebook_load_file_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.UploadFile,
                                        contentDescription = null,
                                        tint = AstrolabeGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Load .md / .json",
                                        color = AstrolabeGold,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }

                            if (!loadedFileLabel.isNullOrBlank()) {
                                Text(
                                    text = loadedFileLabel.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FoundryCyanAccent,
                                    fontFamily = FontFamily.Monospace
                                )
                            }

                            // Raw Markdown / JSON Editor Box
                            OutlinedTextField(
                                value = if (rawInput.length > 16000) {
                                    rawInput.take(16000) + "\n\n... [${rawInput.length - 16000} more chars preserved in memory — tap Parse & Preview]"
                                } else {
                                    rawInput
                                },
                                onValueChange = { updated ->
                                    if (rawInput.length <= 16000) {
                                        rawInput = updated
                                        parsedPreview = null
                                    }
                                },
                                readOnly = rawInput.length > 16000,
                                label = { Text("Gemini Canvas Markdown / Google Docs .md / JSON") },
                                placeholder = {
                                    Text("Paste `# World Name` Markdown or `{ \"format\": \"LOREWEAVER_NOTEBOOK_V1\" ... }` JSON")
                                },
                                minLines = 5,
                                maxLines = 8,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FoundryCyanAccent,
                                    unfocusedBorderColor = FoundryBorderSubtle,
                                    focusedLabelColor = FoundryCyanAccent,
                                    unfocusedLabelColor = MutedStarlight,
                                    focusedContainerColor = FoundryCardSurface,
                                    unfocusedContainerColor = FoundryCardSurface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("notebook_raw_input_field")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { parseCurrentInput(rawInput) },
                                    enabled = rawInput.isNotBlank() && !isWorking && !isCommitting,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = FoundryCyanAccent,
                                        contentColor = FoundryObsidianBg
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("notebook_parse_preview_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Parse & Preview", fontWeight = FontWeight.Bold)
                                }

                                if (rawInput.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            rawInput = ""
                                            loadedFileLabel = null
                                            parsedPreview = null
                                            statusMessage = null
                                        },
                                        enabled = !isWorking && !isCommitting,
                                        border = BorderStroke(1.dp, FoundryBorderSubtle),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Clear", color = MutedStarlight)
                                    }
                                }
                            }

                            if (isWorking || isCommitting) {
                                Surface(
                                    color = FoundryCardSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, FoundryCyanAccent.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = FoundryCyanAccent,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = if (isCommitting) {
                                                "Committing nodes, links & embedded images to world graph..."
                                            } else {
                                                workingLabel
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ParchmentWhite
                                        )
                                    }
                                }
                            }

                            // Parsed Preview & Merge Plan Card
                            val preview = parsedPreview
                            if (preview != null) {
                                Surface(
                                    color = FoundryCardSurface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.2.dp, FoundryCyanAccent.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("notebook_merge_preview_card")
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
                                            Text(
                                                text = "BATCH MERGE PLAN",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = FoundryCyanAccent,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.9.sp
                                            )
                                            Text(
                                                text = preview.bundle.formatDetected,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MutedStarlight,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FoundryMetricPill(
                                                label = "${preview.plan.creates.size} New",
                                                tint = ConcordatEmerald
                                            )
                                            FoundryMetricPill(
                                                label = "${preview.plan.updates.size} Merged",
                                                tint = FoundryCyanAccent
                                            )
                                            FoundryMetricPill(
                                                label = "${preview.plan.linksToCreate.size} Links",
                                                tint = AstrolabeGold
                                            )
                                            FoundryMetricPill(
                                                label = "${preview.bundle.embeddedImages.size} Auto-Extracted Images",
                                                tint = ConcordatEmerald
                                            )
                                            if (preview.plan.skippedDuplicateLinks > 0) {
                                                FoundryMetricPill(
                                                    label = "${preview.plan.skippedDuplicateLinks} Dup Links Skipped",
                                                    tint = MutedStarlight
                                                )
                                            }
                                        }

                                        HorizontalDivider(color = FoundryBorderSubtle)

                                        // Sample node titles preview
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            preview.plan.creates.take(5).forEach { item ->
                                                Text(
                                                    text = "+ ${item.imported.title} (${item.imported.nodeType})",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ConcordatEmerald,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            preview.plan.updates.take(5).forEach { item ->
                                                Text(
                                                    text = "↻ ${item.merged.title} (merges traits & unions ${item.merged.parsedMediaRefs.size} media)",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = FoundryCyanAccent,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            val hiddenCount = (preview.plan.creates.size - 5).coerceAtLeast(0) +
                                                (preview.plan.updates.size - 5).coerceAtLeast(0)
                                            if (hiddenCount > 0) {
                                                Text(
                                                    text = "... and $hiddenCount more node(s) in this batch",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MutedStarlight
                                                )
                                            }
                                        }
                                    }
                                }

                                // Image Slots Checklist + Multi-Image Auto-Match Picker
                                Surface(
                                    color = FoundryCardSurface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, FoundryBorderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("notebook_image_slots_card")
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
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Image,
                                                    contentDescription = null,
                                                    tint = FoundryCyanAccent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "IMAGE SLOTS CHECKLIST (${preview.uniqueMediaRefs.size})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = FoundryCyanAccent,
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 0.8.sp
                                                )
                                            }
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                pickMultipleImagesLauncher.launch(arrayOf("image/*"))
                                            },
                                            enabled = !isWorking && !isCommitting,
                                            border = BorderStroke(1.dp, FoundryCyanAccent.copy(alpha = 0.7f)),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("notebook_pick_multiple_images_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Collections,
                                                contentDescription = null,
                                                tint = FoundryCyanAccent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Pick Multiple Images (Auto-Match)",
                                                color = FoundryCyanAccent,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        if (preview.uniqueMediaRefs.isEmpty()) {
                                            Text(
                                                text = "No image plate markers found in this batch. You can still attach images individually in the Node Editor.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MutedStarlight
                                            )
                                        } else {
                                            val embeddedLowerKeys = preview.bundle.embeddedImages.keys
                                                .map { it.lowercase() }
                                                .toSet()

                                            preview.uniqueMediaRefs.forEach { ref ->
                                                val key = ref.filename.lowercase()
                                                val isAutoExtracted = key in embeddedLowerKeys
                                                val isInVault = key in storedVaultFilenames

                                                Surface(
                                                    color = FoundryObsidianBg,
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        when {
                                                            isAutoExtracted -> ConcordatEmerald.copy(alpha = 0.5f)
                                                            isInVault -> FoundryCyanAccent.copy(alpha = 0.5f)
                                                            else -> AstrolabeGold.copy(alpha = 0.55f)
                                                        }
                                                    ),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                                        ) {
                                                            Text(
                                                                text = ref.filename,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = ParchmentWhite,
                                                                fontFamily = FontFamily.Monospace,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = buildString {
                                                                    append("slot: ${ref.slot}")
                                                                    if (ref.caption.isNotBlank()) {
                                                                        append(" • ${ref.caption}")
                                                                    }
                                                                },
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MutedStarlight,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        when {
                                                            isAutoExtracted -> {
                                                                FoundryMetricPill(
                                                                    label = "Auto-Extracted",
                                                                    tint = ConcordatEmerald
                                                                )
                                                            }

                                                            isInVault -> {
                                                                FoundryMetricPill(
                                                                    label = "In Vault",
                                                                    tint = FoundryCyanAccent
                                                                )
                                                            }

                                                            else -> {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                                ) {
                                                                    FoundryMetricPill(
                                                                        label = "Missing File",
                                                                        tint = AstrolabeGold
                                                                    )
                                                                    OutlinedButton(
                                                                        onClick = {
                                                                            pendingBindSlotFilename = ref.filename
                                                                            bindSingleSlotLauncher.launch(arrayOf("image/*"))
                                                                        },
                                                                        enabled = !isWorking && !isCommitting,
                                                                        border = BorderStroke(1.dp, AstrolabeGold),
                                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                                        modifier = Modifier
                                                                            .heightIn(min = 36.dp)
                                                                            .testTag("bind_image_slot_${ref.filename}")
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.Default.FolderOpen,
                                                                            contentDescription = "Bind image for ${ref.filename}",
                                                                            tint = AstrolabeGold,
                                                                            modifier = Modifier.size(14.dp)
                                                                        )
                                                                        Spacer(modifier = Modifier.width(4.dp))
                                                                        Text(
                                                                            text = "Bind Image",
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            color = AstrolabeGold,
                                                                            fontWeight = FontWeight.Bold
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
                        }
                    }
                }

                // Bottom Sticky Action Bar
                Surface(
                    color = FoundryCardSurface,
                    border = BorderStroke(1.dp, FoundryBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !isCommitting,
                            border = BorderStroke(1.dp, FoundryBorderSubtle),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 50.dp)
                        ) {
                            Text("Close", color = ParchmentWhite)
                        }

                        val readyBundle = parsedPreview?.bundle
                        Button(
                            onClick = {
                                if (readyBundle != null && !isCommitting) {
                                    isCommitting = true
                                    onCommitBundle(readyBundle, mediaVault) { summary ->
                                        isCommitting = false
                                        statusMessage = summary
                                        isStatusError = false
                                        onDismiss()
                                    }
                                }
                            },
                            enabled = readyBundle != null && !isWorking && !isCommitting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ConcordatEmerald,
                                contentColor = FoundryObsidianBg,
                                disabledContainerColor = FoundryBorderSubtle,
                                disabledContentColor = MutedStarlight
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("commit_notebook_batch_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Publish,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Commit Batch to World Graph",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FoundryMetricPill(
    label: String,
    tint: Color
) {
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
