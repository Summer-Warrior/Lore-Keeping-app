package io.summerwarrior.loreweaver.ui.components

import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import io.summerwarrior.loreweaver.data.export.AndroidSafWorldBibleFolderGateway
import io.summerwarrior.loreweaver.data.export.FolderPublishResult
import io.summerwarrior.loreweaver.data.export.WorldBibleExporter
import io.summerwarrior.loreweaver.data.export.WorldBibleFolderGateway
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.ui.theme.AstrolabeGold
import io.summerwarrior.loreweaver.ui.theme.ConcordatEmerald
import io.summerwarrior.loreweaver.ui.theme.CrimsonRift
import io.summerwarrior.loreweaver.ui.theme.DeepTwilightSurface
import io.summerwarrior.loreweaver.ui.theme.ElevatedCodexCard
import io.summerwarrior.loreweaver.ui.theme.GlassBorderSubtle
import io.summerwarrior.loreweaver.data.media.AndroidLocalMediaVault
import io.summerwarrior.loreweaver.ui.theme.MeridianCyan
import io.summerwarrior.loreweaver.ui.theme.MutedStarlight
import io.summerwarrior.loreweaver.ui.theme.ObsidianNight
import io.summerwarrior.loreweaver.ui.theme.ParchmentWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PUBLISH_DIALOG_TAG = "PublishWorldBibleDialog"

private enum class ExportFormatTab(
    val title: String,
    val filename: String,
    val mimeType: String,
    val subtitle: String
) {
    WORLD_BIBLE_JSON(
        title = "world_bible.json",
        filename = WorldBibleExporter.JSON_FILENAME,
        mimeType = "application/json",
        subtitle = "Standardized schema v${WorldBibleExporter.SCHEMA_VERSION} for Nexus Master Hub & PixelForge"
    ),
    NOTEBOOK_MARKDOWN(
        title = "Notebook .md",
        filename = WorldBibleExporter.MARKDOWN_FILENAME,
        mimeType = "text/markdown",
        subtitle = "Structured H1/H2/H3 Markdown with visual traits for Gemini Notebook sync"
    )
}

@Composable
fun PublishWorldBibleDialog(
    worldName: String,
    nodes: List<LoreNode>,
    links: List<LoreLink>,
    onDismiss: () -> Unit,
    onExportStatusMessage: (String) -> Unit = {},
    customFolderGateway: WorldBibleFolderGateway? = null
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val androidSafGateway = remember(context) { AndroidSafWorldBibleFolderGateway(context) }
    val folderGateway: WorldBibleFolderGateway = customFolderGateway ?: androidSafGateway
    val mediaVault = remember(context) { AndroidLocalMediaVault(context) }

    var selectedTab by remember { mutableStateOf(ExportFormatTab.WORLD_BIBLE_JSON) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var isErrorNotice by remember { mutableStateOf(false) }
    var mountedFolderLabel by remember(folderGateway) {
        mutableStateOf(folderGateway.getMountedFolderLabel())
    }
    var isPublishingToFolder by remember { mutableStateOf(false) }

    val publishedAt = remember(worldName, nodes, links) { System.currentTimeMillis() }
    val jsonExport = remember(worldName, nodes, links, publishedAt) {
        WorldBibleExporter.exportWorldBibleJson(
            worldName = worldName,
            nodes = nodes,
            links = links,
            publishedAtMillis = publishedAt
        )
    }
    val markdownExport = remember(worldName, nodes, links, publishedAt) {
        WorldBibleExporter.exportNotebookMarkdown(
            worldName = worldName,
            nodes = nodes,
            links = links,
            publishedAtMillis = publishedAt
        )
    }

    val activeContent = if (selectedTab == ExportFormatTab.WORLD_BIBLE_JSON) jsonExport else markdownExport

    fun executeFolderBundlePublish() {
        if (isPublishingToFolder) return
        isPublishingToFolder = true
        scope.launch {
            val (result, missingMediaCount) = withContext(Dispatchers.IO) {
                val referencedFilenames = nodes
                    .flatMap { it.parsedMediaRefs }
                    .map { it.filename }
                    .distinct()
                val mediaFiles = LinkedHashMap<String, ByteArray>()
                var missing = 0
                referencedFilenames.forEach { filename ->
                    val bytes = mediaVault.readImageBytes(filename)
                    if (bytes != null && bytes.isNotEmpty()) {
                        mediaFiles[filename] = bytes
                    } else {
                        missing++
                    }
                }
                val publishResult = folderGateway.publishWorldBibleBundleWithMedia(
                    jsonContent = jsonExport,
                    markdownContent = markdownExport,
                    mediaFiles = mediaFiles
                )
                publishResult to missing
            }
            isPublishingToFolder = false
            mountedFolderLabel = folderGateway.getMountedFolderLabel()
            when (result) {
                is FolderPublishResult.Success -> {
                    val mediaWritten = result.writtenFiles.count { it.startsWith("media/") }
                    val coreFiles = result.writtenFiles.filterNot { it.startsWith("media/") }
                    val msg = buildString {
                        append("Published ${coreFiles.joinToString(" & ")}")
                        if (mediaWritten > 0) {
                            append(" + $mediaWritten media plate")
                            if (mediaWritten != 1) append("s")
                            append(" (media/)")
                        }
                        append(" to ${result.folderLabel}.")
                        if (missingMediaCount > 0) {
                            append(" ($missingMediaCount referenced plate(s) not yet in local vault)")
                        }
                    }
                    statusNotice = msg
                    isErrorNotice = false
                    onExportStatusMessage(msg)
                }

                is FolderPublishResult.Failure -> {
                    Log.e(PUBLISH_DIALOG_TAG, "Folder publish failed: ${result.reason}")
                    statusNotice = result.reason
                    isErrorNotice = true
                }
            }
        }
    }

    val mountExportFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            androidSafGateway.mountFolderUri(treeUri)
                .onSuccess { label ->
                    mountedFolderLabel = label
                    val msg = "Mounted '$label'. Tap '1-Tap Publish Both' anytime to update both files."
                    statusNotice = msg
                    isErrorNotice = false
                    onExportStatusMessage(msg)
                }
                .onFailure { err ->
                    Log.e(PUBLISH_DIALOG_TAG, "Failed to mount SAF export folder", err)
                    statusNotice = err.localizedMessage ?: "Failed to mount selected folder."
                    isErrorNotice = true
                }
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonExport.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open destination file stream.")
            }.onSuccess {
                val msg = "Saved ${WorldBibleExporter.JSON_FILENAME} (${nodes.size} nodes, ${links.size} links)."
                statusNotice = msg
                isErrorNotice = false
                onExportStatusMessage(msg)
            }.onFailure { err ->
                Log.e(PUBLISH_DIALOG_TAG, "Failed to save single JSON document", err)
                statusNotice = "Failed to save JSON: ${err.localizedMessage ?: err.javaClass.simpleName}"
                isErrorNotice = true
            }
        }
    }

    val saveMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(markdownExport.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open destination file stream.")
            }.onSuccess {
                val msg = "Saved ${WorldBibleExporter.MARKDOWN_FILENAME} for Gemini Notebook."
                statusNotice = msg
                isErrorNotice = false
                onExportStatusMessage(msg)
            }.onFailure { err ->
                Log.e(PUBLISH_DIALOG_TAG, "Failed to save single Markdown document", err)
                statusNotice = "Failed to save Markdown: ${err.localizedMessage ?: err.javaClass.simpleName}"
                isErrorNotice = true
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = DeepTwilightSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.2.dp, AstrolabeGold.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 16.dp)
                .testTag("publish_world_bible_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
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
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(AstrolabeGold.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Publish,
                                contentDescription = null,
                                tint = AstrolabeGold,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Publish World-Bible",
                                style = MaterialTheme.typography.titleMedium,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$worldName • ${nodes.size} nodes, ${links.size} links",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedStarlight
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("publish_world_bible_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Publish World-Bible Dialog",
                            tint = MutedStarlight
                        )
                    }
                }

                // 1-Tap Persisted Export Folder Card (MPV_Ecosystem/Exports/)
                Surface(
                    color = ElevatedCodexCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (mountedFolderLabel != null) {
                            ConcordatEmerald.copy(alpha = 0.65f)
                        } else {
                            MeridianCyan.copy(alpha = 0.5f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_saf_folder_card")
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
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (mountedFolderLabel != null) {
                                        Icons.Default.FolderOpen
                                    } else {
                                        Icons.Default.CreateNewFolder
                                    },
                                    contentDescription = null,
                                    tint = if (mountedFolderLabel != null) ConcordatEmerald else MeridianCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (mountedFolderLabel != null) {
                                            "Mounted Folder: $mountedFolderLabel"
                                        } else {
                                            "1-Tap Ecosystem Folder Publish"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ParchmentWhite,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (mountedFolderLabel != null) {
                                            "Overwrites world_bible.json & MPV_01_LORE_AND_WIKI.md in one tap"
                                        } else {
                                            "Mount ${AndroidSafWorldBibleFolderGateway.RECOMMENDED_FOLDER_PATH} once for 1-tap bundle publishing"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedStarlight
                                    )
                                }
                            }

                            if (mountedFolderLabel != null) {
                                IconButton(
                                    onClick = {
                                        folderGateway.clearMountedFolder()
                                        mountedFolderLabel = null
                                        statusNotice = "Unmounted export folder."
                                        isErrorNotice = false
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("export_clear_folder_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LinkOff,
                                        contentDescription = "Unmount Export Folder",
                                        tint = MutedStarlight,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (mountedFolderLabel != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { executeFolderBundlePublish() },
                                    enabled = !isPublishingToFolder,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ConcordatEmerald,
                                        contentColor = ObsidianNight
                                    ),
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .heightIn(min = 48.dp)
                                        .testTag("export_one_tap_publish_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Publish,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isPublishingToFolder) "Publishing…" else "1-Tap Publish Both",
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }

                                OutlinedButton(
                                    onClick = { mountExportFolderLauncher.launch(null) },
                                    enabled = !isPublishingToFolder,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, GlassBorderSubtle),
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .heightIn(min = 48.dp)
                                        .testTag("export_change_folder_button")
                                ) {
                                    Text(
                                        text = "Change",
                                        color = ParchmentWhite,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = { mountExportFolderLauncher.launch(null) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.75f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("export_mount_folder_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = "Mount Export Folder",
                                    tint = MeridianCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Mount Export Folder (${AndroidSafWorldBibleFolderGateway.RECOMMENDED_FOLDER_PATH})",
                                    color = MeridianCyan,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Format Switcher Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExportFormatTab.entries.forEach { tab ->
                        val isSelected = selectedTab == tab
                        val accent = if (tab == ExportFormatTab.WORLD_BIBLE_JSON) AstrolabeGold else MeridianCyan
                        Surface(
                            color = if (isSelected) accent.copy(alpha = 0.2f) else ElevatedCodexCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) accent else GlassBorderSubtle
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedTab = tab
                                    statusNotice = null
                                }
                                .testTag("export_tab_${tab.name}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (tab == ExportFormatTab.WORLD_BIBLE_JSON) {
                                        Icons.Default.Code
                                    } else {
                                        Icons.Default.Description
                                    },
                                    contentDescription = null,
                                    tint = if (isSelected) accent else MutedStarlight,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tab.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) accent else MutedStarlight,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Text(
                    text = selectedTab.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedStarlight
                )

                // Live Export Preview Box
                Surface(
                    color = ObsidianNight,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, GlassBorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 250.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text(
                            text = activeContent.take(8000) + if (activeContent.length > 8000) "\n\n… (${activeContent.length} chars total — full output copied/saved)" else "",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            ),
                            color = ParchmentWhite,
                            modifier = Modifier.testTag("export_preview_text")
                        )
                    }
                }

                // Feedback Status Notice
                if (!statusNotice.isNullOrBlank()) {
                    val noticeColor = if (isErrorNotice) CrimsonRift else ConcordatEmerald
                    Surface(
                        color = noticeColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, noticeColor.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_status_notice")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isErrorNotice) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = noticeColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = statusNotice.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = ParchmentWhite
                            )
                        }
                    }
                }

                // Single-File Copy & Save File (SAF CreateDocument) Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(activeContent))
                            val msg = "Copied ${selectedTab.filename} to clipboard (${activeContent.length} chars)."
                            statusNotice = msg
                            isErrorNotice = false
                            onExportStatusMessage(msg)
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("export_copy_clipboard_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy to Clipboard",
                            tint = MeridianCyan,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy", color = MeridianCyan, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            if (selectedTab == ExportFormatTab.WORLD_BIBLE_JSON) {
                                saveJsonLauncher.launch(WorldBibleExporter.JSON_FILENAME)
                            } else {
                                saveMarkdownLauncher.launch(WorldBibleExporter.MARKDOWN_FILENAME)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AstrolabeGold,
                            contentColor = ObsidianNight
                        ),
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .testTag("export_save_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SaveAlt,
                            contentDescription = "Save File via Android Document Picker",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save ${selectedTab.filename}", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}
