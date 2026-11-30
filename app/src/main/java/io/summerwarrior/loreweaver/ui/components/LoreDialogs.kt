package io.summerwarrior.loreweaver.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.TextButton
import io.summerwarrior.loreweaver.data.model.LinkCategory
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
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.IconButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import io.summerwarrior.loreweaver.data.media.AndroidLocalMediaVault
import io.summerwarrior.loreweaver.data.media.MediaSaveResult
import io.summerwarrior.loreweaver.data.model.LoreMediaRef
import io.summerwarrior.loreweaver.data.model.LoreMediaRefCodec
import io.summerwarrior.loreweaver.data.model.SpeciesClassification
import io.summerwarrior.loreweaver.data.model.SpeciesTierType
import io.summerwarrior.loreweaver.data.model.UniversalScienceDomain
import io.summerwarrior.loreweaver.data.repository.ExternalSourceKind
import io.summerwarrior.loreweaver.data.repository.RealWorldSourceExtract
import io.summerwarrior.loreweaver.ui.theme.FoundryBorderSubtle
import io.summerwarrior.loreweaver.ui.theme.FoundryCardSurface
import io.summerwarrior.loreweaver.ui.theme.FoundryCyanAccent
import io.summerwarrior.loreweaver.ui.theme.FoundryObsidianBg
import io.summerwarrior.loreweaver.ui.viewmodel.DialogRealWorldImportUiState
import io.summerwarrior.loreweaver.ui.viewmodel.NodeEntryCheckUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun NodeEditorDialog(
    initialNode: LoreNode? = null,
    existingNodes: List<LoreNode>,
    consistencyCheckState: NodeEntryCheckUiState = NodeEntryCheckUiState.Idle,
    realWorldImportState: DialogRealWorldImportUiState = DialogRealWorldImportUiState.Idle,
    onCheckConsistency: (
        nodeType: String,
        title: String,
        subtitle: String,
        eraTag: String,
        status: String,
        traits: String,
        summary: String,
        importedSourceUrl: String,
        importedSourceExtract: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onImportRealWorldSource: (
        queryOrUrl: String,
        supplementaryExcerpt: String,
        preferredCategory: String
    ) -> Unit = { _, _, _ -> },
    onImportCapturedExtract: (
        extract: RealWorldSourceExtract,
        preferredCategory: String
    ) -> Unit = { _, _ -> },
    onImportLocalFile: (
        uri: Uri,
        preferredCategory: String
    ) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    onSaveNode: (
        nodeType: String,
        title: String,
        subtitle: String,
        summary: String,
        eraTag: String,
        traits: String,
        visualTraits: String,
        speciesCode: String,
        mediaRefs: String,
        status: String,
        colorHex: String,
        connectToNodeId: String?,
        relationLabel: String,
        relationType: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mediaVault = remember(context) { AndroidLocalMediaVault(context) }

    val initialCat = NodeCategory.fromString(initialNode?.nodeType ?: NodeCategory.CHARACTER.name)
    val initialSpecies = remember(initialNode?.speciesCode) {
        initialNode?.parsedSpeciesClassification
    }
    var selectedCategory by remember { mutableStateOf(initialCat) }
    var selectedColorHex by remember {
        mutableStateOf(
            initialNode?.let { resolveNodeHex(it) } ?: initialCat.defaultHex
        )
    }
    var title by remember { mutableStateOf(initialNode?.title ?: "") }
    var subtitle by remember { mutableStateOf(initialNode?.subtitle ?: "") }
    var eraTag by remember { mutableStateOf(initialNode?.eraTag ?: "") }
    var status by remember { mutableStateOf(initialNode?.status ?: "Canon") }
    var traits by remember { mutableStateOf(initialNode?.traits ?: "") }
    var visualTraits by remember { mutableStateOf(initialNode?.visualTraits ?: "") }
    var summary by remember { mutableStateOf(initialNode?.summary ?: "") }
    var attachedMediaRefs by remember(initialNode?.id) {
        mutableStateOf(initialNode?.parsedMediaRefs.orEmpty())
    }
    var mediaAttachNotice by remember { mutableStateOf<String?>(null) }

    val attachImagePlateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saveResult = withContext(Dispatchers.IO) {
                mediaVault.importImageFromUri(uri)
            }
            when (saveResult) {
                is MediaSaveResult.Saved -> {
                    val defaultSlot = when (selectedCategory) {
                        NodeCategory.CHARACTER -> "portrait"
                        NodeCategory.SPECIES -> "anatomy_plate"
                        NodeCategory.LOCATION -> "map"
                        else -> "diagram"
                    }
                    val exists = attachedMediaRefs.any {
                        it.filename.equals(saveResult.filename, ignoreCase = true)
                    }
                    if (!exists) {
                        attachedMediaRefs = attachedMediaRefs + LoreMediaRef(
                            slot = defaultSlot,
                            filename = saveResult.filename,
                            caption = ""
                        )
                    }
                    mediaAttachNotice = "Attached '${saveResult.filename}' (${saveResult.byteCount / 1024} KB) to local vault."
                }

                is MediaSaveResult.Failure -> {
                    Log.e("NodeEditorDialog", "Failed to attach local image plate: ${saveResult.reason}")
                    mediaAttachNotice = saveResult.reason
                }
            }
        }
    }

    var selectedSpeciesTier by remember { mutableStateOf<SpeciesTierType?>(initialSpecies?.tier) }
    var officialDexText by remember {
        mutableStateOf((initialSpecies as? SpeciesClassification.Official)?.dex?.toString() ?: "")
    }
    var officialFormText by remember {
        mutableStateOf(
            (initialSpecies as? SpeciesClassification.Official)?.normalizedForm
                ?: SpeciesClassification.DEFAULT_FORM
        )
    }
    var fusionHeadDexText by remember {
        mutableStateOf((initialSpecies as? SpeciesClassification.Fusion)?.headDex?.toString() ?: "")
    }
    var fusionBodyDexText by remember {
        mutableStateOf((initialSpecies as? SpeciesClassification.Fusion)?.bodyDex?.toString() ?: "")
    }
    var fakemonCodeText by remember {
        mutableStateOf((initialSpecies as? SpeciesClassification.UniqueFakemon)?.normalizedCode ?: "")
    }
    var speciesSectionExpanded by remember {
        mutableStateOf(
            initialSpecies != null ||
                initialCat == NodeCategory.SPECIES ||
                initialCat == NodeCategory.CHARACTER
        )
    }

    val nextSuggestedFakemonCode = remember(existingNodes) {
        SpeciesClassification.nextUniqueFakemonCode(existingNodes.map { it.speciesCode })
    }

    val (resolvedSpecies, speciesValidationError) = remember(
        selectedSpeciesTier,
        officialDexText,
        officialFormText,
        fusionHeadDexText,
        fusionBodyDexText,
        fakemonCodeText
    ) {
        when (selectedSpeciesTier) {
            null -> null to null
            SpeciesTierType.OFFICIAL -> {
                val dex = officialDexText.trim().toIntOrNull()
                if (dex == null || dex <= 0) {
                    null to "Enter a positive Dex # (1..N, auto-expanding with no cap)."
                } else {
                    SpeciesClassification.Official(
                        dex = dex,
                        form = officialFormText.trim().ifBlank { SpeciesClassification.DEFAULT_FORM }
                    ) to null
                }
            }
            SpeciesTierType.FUSION -> {
                val head = fusionHeadDexText.trim().toIntOrNull()
                val body = fusionBodyDexText.trim().toIntOrNull()
                if (head == null || head <= 0 || body == null || body <= 0) {
                    null to "Enter positive Head & Body Dex # (1..N, no upper cap)."
                } else {
                    SpeciesClassification.Fusion(headDex = head, bodyDex = body) to null
                }
            }
            SpeciesTierType.UNIQUE_FAKEMON -> {
                val normalized = SpeciesClassification.normalizeFakemonCode(fakemonCodeText)
                if (normalized == null) {
                    null to "Use Fakemon code format F-001+ (e.g., F-001, F-1042)."
                } else {
                    SpeciesClassification.UniqueFakemon(normalized) to null
                }
            }
        }
    }

    var realWorldQuery by remember { mutableStateOf("") }
    var supplementaryExcerpt by remember { mutableStateOf("") }
    var showExcerptFallback by remember { mutableStateOf(false) }
    var showBrowserDialog by remember { mutableStateOf(false) }
    var importedSourceUrl by remember { mutableStateOf("") }
    var importedSourceExtract by remember { mutableStateOf("") }

    var connectToNodeId by remember { mutableStateOf<String?>(null) }
    var relationLabel by remember { mutableStateOf("Allied with") }
    var relationType by remember { mutableStateOf(LinkCategory.ALLIANCE) }

    val localDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportLocalFile(uri, selectedCategory.name)
        }
    }

    // Automatically populate and harmonize fields when external link/source import completes (or preserve extract if AI review failed)
    LaunchedEffect(realWorldImportState) {
        when (realWorldImportState) {
            is DialogRealWorldImportUiState.Imported -> {
                val draft = realWorldImportState.result.harmonizedNodeDraft
                val cat = NodeCategory.fromString(draft.nodeType)
                selectedCategory = cat
                selectedColorHex = cat.defaultHex
                title = draft.title
                subtitle = draft.subtitle
                eraTag = draft.eraTag
                status = draft.status
                traits = appendExternalLinkToTraits(
                    existingTraits = draft.traits,
                    sourceProvider = realWorldImportState.result.sourceProvider,
                    sourceUrl = realWorldImportState.result.sourceUrl
                )
                summary = draft.summary
                importedSourceUrl = realWorldImportState.result.sourceUrl
                importedSourceExtract = realWorldImportState.result.rawSourceExtract
                val matchedTarget = existingNodes.firstOrNull {
                    it.title.equals(draft.suggestedTargetTitle, ignoreCase = true) ||
                        it.title.contains(draft.suggestedTargetTitle, ignoreCase = true)
                }
                if (matchedTarget != null) {
                    connectToNodeId = matchedTarget.id
                    relationLabel = draft.suggestedRelationLabel
                    relationType = LinkCategory.fromString(draft.suggestedRelationType)
                }
            }

            is DialogRealWorldImportUiState.FetchedWithAiFailure -> {
                val ext = realWorldImportState.extract
                if (title.isBlank()) title = ext.sourceTitle
                if (subtitle.isBlank()) subtitle = ext.sourceSubtitle
                if (summary.isBlank() && ext.rawExtract.isNotBlank()) {
                    summary = ext.rawExtract.take(1800)
                }
                traits = appendExternalLinkToTraits(
                    existingTraits = traits.ifBlank { "Imported from ${ext.sourceProvider}" },
                    sourceProvider = ext.sourceProvider,
                    sourceUrl = ext.sourceUrl
                )
                importedSourceUrl = ext.sourceUrl
                importedSourceExtract = ext.rawExtract
            }

            is DialogRealWorldImportUiState.Error -> {
                if (realWorldImportState.isLinkFetchError) {
                    showExcerptFallback = true
                }
            }

            else -> Unit
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepTwilightSurface,
        titleContentColor = ParchmentWhite,
        textContentColor = MutedStarlight,
        title = {
            Text(
                text = if (initialNode == null) "Forge New Lore Node" else "Edit ${initialNode.title}",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Automatic Real-World Information Import & Post-Input Harmonizer Card
                Surface(
                    color = ElevatedCodexCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = null,
                                    tint = MeridianCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "IMPORT OUTSIDE DATA VIA LINK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MeridianCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(
                                onClick = { showExcerptFallback = !showExcerptFallback },
                                modifier = Modifier.testTag("dialog_toggle_excerpt_fallback")
                            ) {
                                Text(
                                    text = if (showExcerptFallback) "Hide Excerpt" else "+ Paste Excerpt",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AstrolabeGold
                                )
                            }
                        }
                        Text(
                            text = if (existingNodes.isNotEmpty()) {
                                "Paste a Personal Wiki, Google Docs, or FanFiction.net URL (or topic) — imports source text, runs Gemini AI review, and harmonizes with your ${existingNodes.size} existing nodes."
                            } else {
                                "Paste a Personal Wiki, Google Docs, or FanFiction.net URL (or upload a .txt/.md/.html file) to review and populate this node."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedStarlight
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = realWorldQuery,
                                onValueChange = { realWorldQuery = it },
                                label = { Text("Wiki, Google Doc, or FFN Link") },
                                placeholder = { Text("https://docs.google.com/... or fanfiction.net/s/...") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dialog_real_world_import_input")
                            )
                            Button(
                                onClick = {
                                    if (realWorldQuery.isNotBlank() || supplementaryExcerpt.isNotBlank()) {
                                        onImportRealWorldSource(
                                            realWorldQuery,
                                            supplementaryExcerpt,
                                            selectedCategory.name
                                        )
                                    }
                                },
                                enabled = (realWorldQuery.isNotBlank() || supplementaryExcerpt.isNotBlank()) &&
                                    realWorldImportState !is DialogRealWorldImportUiState.Importing,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MeridianCyan,
                                    contentColor = ObsidianNight
                                ),
                                modifier = Modifier.testTag("dialog_real_world_import_button")
                            ) {
                                Text("Import", fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showBrowserDialog = true },
                                enabled = realWorldImportState !is DialogRealWorldImportUiState.Importing,
                                border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.7f)),
                                modifier = Modifier.testTag("dialog_open_browser_importer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = null,
                                    tint = AstrolabeGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("In-App Browser (FFN / Docs)", color = AstrolabeGold, style = MaterialTheme.typography.labelSmall)
                            }

                            OutlinedButton(
                                onClick = {
                                    localDocLauncher.launch(
                                        arrayOf("text/plain", "text/markdown", "text/html", "application/json", "text/*")
                                    )
                                },
                                enabled = realWorldImportState !is DialogRealWorldImportUiState.Importing,
                                border = BorderStroke(1.dp, ArcaneViolet.copy(alpha = 0.7f)),
                                modifier = Modifier.testTag("dialog_upload_source_file_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.UploadFile,
                                    contentDescription = null,
                                    tint = ArcaneViolet,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Upload .txt/.md/.html", color = ParchmentWhite, style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        if (showExcerptFallback) {
                            OutlinedTextField(
                                value = supplementaryExcerpt,
                                onValueChange = { supplementaryExcerpt = it },
                                label = { Text("Optional / Fallback Text Excerpt") },
                                placeholder = { Text("Paste article text here if the URL blocks bots or requires JavaScript...") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dialog_real_world_excerpt_input")
                            )
                        }

                        when (realWorldImportState) {
                            is DialogRealWorldImportUiState.Idle -> Unit

                            is DialogRealWorldImportUiState.Importing -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = MeridianCyan,
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = realWorldImportState.statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ParchmentWhite
                                    )
                                }
                            }

                            is DialogRealWorldImportUiState.Imported -> {
                                val res = realWorldImportState.result
                                val review = realWorldImportState.reviewCheck
                                Surface(
                                    color = DeepTwilightSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ConcordatEmerald.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dialog_real_world_harmonized_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Imported & Reviewed: ${res.sourceTitle} (${res.sourceProvider})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ConcordatEmerald,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (res.sourceUrl.isNotBlank()) {
                                            Text(
                                                text = "Link: ${res.sourceUrl}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MeridianCyan
                                            )
                                        }
                                        if (review != null) {
                                            Text(
                                                text = "AI Review (${realWorldImportState.modelUsed}): ${review.verdict} (${review.consistencyScore}%)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (review.isConsistent) ConcordatEmerald else AstrolabeGold,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = res.harmonizationSummary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ParchmentWhite
                                        )
                                        if (res.postInputAdjustments.isNotEmpty()) {
                                            res.postInputAdjustments.take(3).forEach { adj ->
                                                Text(
                                                    text = "• $adj",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = AstrolabeGold
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            is DialogRealWorldImportUiState.FetchedWithAiFailure -> {
                                Surface(
                                    color = AstrolabeGold.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dialog_real_world_ai_failure_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Link Data Fetched — AI Review Failed",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AstrolabeGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Downloaded \"${realWorldImportState.extract.sourceTitle}\" and populated node fields below, but Gemini AI could not review it:",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ParchmentWhite
                                        )
                                        Text(
                                            text = realWorldImportState.aiFailureReason,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonRift
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                onImportRealWorldSource(
                                                    realWorldQuery.ifBlank { realWorldImportState.extract.sourceUrl },
                                                    supplementaryExcerpt,
                                                    selectedCategory.name
                                                )
                                            },
                                            border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.7f)),
                                            modifier = Modifier.testTag("dialog_retry_ai_review_button")
                                        ) {
                                            Text(
                                                text = "Retry AI Review",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AstrolabeGold,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            is DialogRealWorldImportUiState.Error -> {
                                Surface(
                                    color = CrimsonRift.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, CrimsonRift.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dialog_real_world_error_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (realWorldImportState.isLinkFetchError) {
                                                "Outside Link Fetch Failed (AI Could Not Receive Page Data)"
                                            } else {
                                                "Import & AI Review Failed"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonRift,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = realWorldImportState.message,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ParchmentWhite
                                        )
                                        if (realWorldImportState.isLinkFetchError) {
                                            OutlinedButton(
                                                onClick = { showBrowserDialog = true },
                                                border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.75f)),
                                                modifier = Modifier.testTag("dialog_error_open_browser_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Language,
                                                    contentDescription = null,
                                                    tint = AstrolabeGold,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Open in App Browser & Capture",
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

                Text("Node Category & Graph Color", style = MaterialTheme.typography.labelMedium, color = AstrolabeGold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NodeCategory.entries.forEach { cat ->
                        val catColor = defaultCategoryColor(cat)
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                selectedColorHex = cat.defaultHex
                                if (cat == NodeCategory.UNIVERSAL_LAW) {
                                    if (eraTag == "Third Astral Age" || eraTag.isBlank()) {
                                        eraTag = "Universal Constant"
                                    }
                                    if (status == "Active" || status.isBlank()) {
                                        status = "Universal Axiom"
                                    }
                                }
                            },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(catColor)
                                )
                            },
                            label = { Text("${cat.label} (${cat.colorName.substringAfter(" ")})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = catColor.copy(alpha = 0.22f),
                                selectedLabelColor = catColor
                            ),
                            modifier = Modifier.testTag("dialog_category_chip_${cat.name}")
                        )
                    }
                }

                // Universal Science Domain & Axiom Quick-Insert Panel
                if (selectedCategory == NodeCategory.UNIVERSAL_LAW) {
                    var selectedScienceDomain by remember {
                        mutableStateOf(UniversalScienceDomain.FUNDAMENTAL_PHYSICS)
                    }
                    Surface(
                        color = ElevatedCodexCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_universal_science_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Science,
                                    contentDescription = null,
                                    tint = MeridianCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "UNIVERSAL SCIENCE DOMAIN & AXIOMS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MeridianCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                UniversalScienceDomain.entries.forEach { domain ->
                                    val isDomSelected = selectedScienceDomain == domain
                                    FilterChip(
                                        selected = isDomSelected,
                                        onClick = {
                                            selectedScienceDomain = domain
                                            if (subtitle.isBlank()) {
                                                subtitle = domain.title
                                            }
                                        },
                                        label = { Text(domain.shortBadge) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MeridianCyan.copy(alpha = 0.22f),
                                            selectedLabelColor = MeridianCyan
                                        ),
                                        modifier = Modifier.testTag("dialog_science_domain_${domain.name}")
                                    )
                                }
                            }
                            Text(
                                text = "Tap an axiom to append to Universal Constants & Rules:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedStarlight
                            )
                            selectedScienceDomain.sampleAxioms.forEachIndexed { idx, axiom ->
                                Surface(
                                    color = DeepTwilightSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, GlassBorderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            traits = if (traits.isBlank()) {
                                                axiom
                                            } else if (!traits.contains(axiom)) {
                                                "$traits | $axiom"
                                            } else {
                                                traits
                                            }
                                            if (subtitle.isBlank()) {
                                                subtitle = selectedScienceDomain.title
                                            }
                                        }
                                        .testTag("dialog_axiom_preset_$idx")
                                ) {
                                    Text(
                                        text = "+ $axiom",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AstrolabeGold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Visual Swatch Picker for Node Graph Color
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Graph Color:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedStarlight
                    )
                    LORE_COLOR_SWATCHES.forEach { swatch ->
                        val isChosen = selectedColorHex.equals(swatch.hex, ignoreCase = true)
                        Surface(
                            color = if (isChosen) swatch.color.copy(alpha = 0.24f) else ElevatedCodexCard,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (isChosen) 2.dp else 1.dp,
                                color = if (isChosen) swatch.color else swatch.color.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .clickable { selectedColorHex = swatch.hex }
                                .testTag("dialog_color_swatch_${swatch.hex.removePrefix("#")}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(11.dp)
                                        .clip(CircleShape)
                                        .background(swatch.color)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = swatch.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isChosen) swatch.color else ParchmentWhite,
                                    fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title / Name") },
                    placeholder = { Text("e.g., Seraphina Vale, Iron Citadel") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("node_title_input")
                )

                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Epithet / Role / Region") },
                    placeholder = { Text(selectedCategory.subtitleHint) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("node_subtitle_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = eraTag,
                        onValueChange = { eraTag = it },
                        label = { Text("Timeline / Era") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("node_era_input")
                    )
                    OutlinedTextField(
                        value = status,
                        onValueChange = { status = it },
                        label = { Text("Canon Status") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Vivid Detail Prompts quick-insert strip for textured world-building
                Surface(
                    color = ElevatedCodexCard,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_vivid_detail_prompts")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "VIVID DETAIL PROMPTS — TAP TO INSERT INTO TRAITS / LORE",
                            style = MaterialTheme.typography.labelSmall,
                            color = AstrolabeGold,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple("Sensory Atmosphere", true, "Sensory Atmosphere (Sight, Sound, Scent & Texture): "),
                                Triple("Anatomy / Architecture", true, "Distinctive Physical Form & Material Details: "),
                                Triple("Secret & Tension", true, "Hidden Truth & Internal Conflict: "),
                                Triple("Taboos & Customs", false, "Sacred taboo or daily ritual"),
                                Triple("Cost & Scarcity", false, "Irreversible price or resource limit")
                            ).forEachIndexed { idx, (label, appendToSummary, templateText) ->
                                Surface(
                                    color = DeepTwilightSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, GlassBorderSubtle),
                                    modifier = Modifier
                                        .clickable {
                                            if (appendToSummary) {
                                                summary = if (summary.isBlank()) {
                                                    templateText
                                                } else {
                                                    "${summary.trimEnd()}\n$templateText"
                                                }
                                            } else {
                                                traits = if (traits.isBlank()) {
                                                    templateText
                                                } else {
                                                    "${traits.trimEnd()} | $templateText"
                                                }
                                            }
                                        }
                                        .testTag("dialog_vivid_prompt_$idx")
                                ) {
                                    Text(
                                        text = "+ $label",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MeridianCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = traits,
                    onValueChange = { traits = it },
                    label = { Text("Consistency Traits / Rules (Pipe-separated)") },
                    placeholder = { Text(selectedCategory.traitsHint) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("node_traits_input")
                )

                OutlinedTextField(
                    value = visualTraits,
                    onValueChange = { visualTraits = it },
                    label = { Text("Visual Traits (Appearance / PixelForge, Pipe-separated)") },
                    placeholder = { Text("e.g., Silver astrolabe cloak | Glowing amber eyes | Iridescent wing scales") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("node_visual_traits_input")
                )

                // 3-Tier Species Crossover Classifier (Official 1..N, Fusion Head/Body, UniqueFakemon F-001+)
                val showSpeciesCardExpanded = speciesSectionExpanded ||
                    selectedCategory == NodeCategory.SPECIES ||
                    selectedCategory == NodeCategory.CHARACTER ||
                    selectedSpeciesTier != null

                Surface(
                    color = ElevatedCodexCard,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (speciesValidationError != null) {
                            CrimsonRift
                        } else if (resolvedSpecies != null) {
                            ConcordatEmerald.copy(alpha = 0.7f)
                        } else {
                            ArcaneViolet.copy(alpha = 0.45f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("species_crossover_section")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { speciesSectionExpanded = !showSpeciesCardExpanded },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Pets,
                                    contentDescription = null,
                                    tint = ArcaneViolet,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "3-TIER SPECIES CROSSOVER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ArcaneViolet,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = resolvedSpecies?.displayBadge()
                                    ?: if (showSpeciesCardExpanded) "Optional" else "Tap to Set",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (resolvedSpecies != null) ConcordatEmerald else MutedStarlight,
                                fontWeight = if (resolvedSpecies != null) FontWeight.Bold else FontWeight.Normal
                            )
                        }

                        if (showSpeciesCardExpanded) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedSpeciesTier == null,
                                    onClick = { selectedSpeciesTier = null },
                                    label = { Text("None") },
                                    modifier = Modifier.testTag("species_tier_none")
                                )
                                FilterChip(
                                    selected = selectedSpeciesTier == SpeciesTierType.OFFICIAL,
                                    onClick = { selectedSpeciesTier = SpeciesTierType.OFFICIAL },
                                    label = { Text("Official (1..N)") },
                                    modifier = Modifier.testTag("species_tier_official")
                                )
                                FilterChip(
                                    selected = selectedSpeciesTier == SpeciesTierType.FUSION,
                                    onClick = { selectedSpeciesTier = SpeciesTierType.FUSION },
                                    label = { Text("Fusion") },
                                    modifier = Modifier.testTag("species_tier_fusion")
                                )
                                FilterChip(
                                    selected = selectedSpeciesTier == SpeciesTierType.UNIQUE_FAKEMON,
                                    onClick = {
                                        selectedSpeciesTier = SpeciesTierType.UNIQUE_FAKEMON
                                        if (fakemonCodeText.isBlank()) {
                                            fakemonCodeText = nextSuggestedFakemonCode
                                        }
                                    },
                                    label = { Text("Fakemon (F-001+)") },
                                    modifier = Modifier.testTag("species_tier_fakemon")
                                )
                            }

                            when (selectedSpeciesTier) {
                                null -> Unit

                                SpeciesTierType.OFFICIAL -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = officialDexText,
                                            onValueChange = { input ->
                                                officialDexText = input.filter { it.isDigit() }
                                            },
                                            label = { Text("Dex # (1..N)") },
                                            placeholder = { Text("e.g., 25, 1026") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier
                                                .weight(0.9f)
                                                .testTag("species_official_dex_input")
                                        )
                                        OutlinedTextField(
                                            value = officialFormText,
                                            onValueChange = { officialFormText = it },
                                            label = { Text("Form") },
                                            placeholder = { Text("Base, Mega, Regional") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1.1f)
                                                .testTag("species_official_form_input")
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("Base", "Mega", "Regional", "Shiny", "Alpha").forEach { preset ->
                                            Surface(
                                                color = if (officialFormText.equals(preset, ignoreCase = true)) {
                                                    ArcaneViolet.copy(alpha = 0.28f)
                                                } else {
                                                    DeepTwilightSurface
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (officialFormText.equals(preset, ignoreCase = true)) {
                                                        ArcaneViolet
                                                    } else {
                                                        GlassBorderSubtle
                                                    }
                                                ),
                                                modifier = Modifier.clickable { officialFormText = preset }
                                            ) {
                                                Text(
                                                    text = preset,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ParchmentWhite,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                SpeciesTierType.FUSION -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = fusionHeadDexText,
                                            onValueChange = { input ->
                                                fusionHeadDexText = input.filter { it.isDigit() }
                                            },
                                            label = { Text("Head Dex # (1..N)") },
                                            placeholder = { Text("e.g., 6") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("species_fusion_head_input")
                                        )
                                        OutlinedTextField(
                                            value = fusionBodyDexText,
                                            onValueChange = { input ->
                                                fusionBodyDexText = input.filter { it.isDigit() }
                                            },
                                            label = { Text("Body Dex # (1..N)") },
                                            placeholder = { Text("e.g., 150") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("species_fusion_body_input")
                                        )
                                    }
                                }

                                SpeciesTierType.UNIQUE_FAKEMON -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = fakemonCodeText,
                                            onValueChange = { fakemonCodeText = it.uppercase() },
                                            label = { Text("Fakemon Code") },
                                            placeholder = { Text("e.g., F-001") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("species_fakemon_code_input")
                                        )
                                        OutlinedButton(
                                            onClick = { fakemonCodeText = nextSuggestedFakemonCode },
                                            border = BorderStroke(1.dp, MeridianCyan.copy(alpha = 0.7f)),
                                            modifier = Modifier.testTag("species_fakemon_autonext_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = "Auto-generate next Fakemon code",
                                                tint = MeridianCyan,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = nextSuggestedFakemonCode,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MeridianCyan,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            if (speciesValidationError != null) {
                                Text(
                                    text = speciesValidationError,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrimsonRift
                                )
                            } else if (resolvedSpecies != null) {
                                Text(
                                    text = "Canonical Key: ${resolvedSpecies.serialize()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ConcordatEmerald
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Lore Summary & Backstory") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("node_summary_input")
                )

                // Attached Media Plates (Local Media Vault — zero Base64 in Firestore)
                Surface(
                    color = FoundryCardSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, FoundryCyanAccent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("node_attached_media_plates_section")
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
                                    text = "ATTACHED MEDIA PLATES (${attachedMediaRefs.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FoundryCyanAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = { attachImagePlateLauncher.launch(arrayOf("image/*")) },
                                border = BorderStroke(1.dp, FoundryCyanAccent),
                                modifier = Modifier.testTag("node_attach_media_plate_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = "Attach Local Image Plate",
                                    tint = FoundryCyanAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Add Plate",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FoundryCyanAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (!mediaAttachNotice.isNullOrBlank()) {
                            Text(
                                text = mediaAttachNotice.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = ConcordatEmerald
                            )
                        }

                        if (attachedMediaRefs.isEmpty()) {
                            Text(
                                text = "Attach portraits, anatomy charts, or maps stored in local vault (exported alongside world_bible.json).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedStarlight
                            )
                        } else {
                            attachedMediaRefs.forEachIndexed { idx, plate ->
                                Surface(
                                    color = FoundryObsidianBg,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, FoundryBorderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = plate.filename,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ParchmentWhite,
                                                fontFamily = FontFamily.Monospace,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = {
                                                    attachedMediaRefs = attachedMediaRefs.filterIndexed { i, _ -> i != idx }
                                                },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .testTag("remove_media_plate_$idx")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "Remove media plate ${plate.filename}",
                                                    tint = CrimsonRift,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            listOf("portrait", "anatomy_plate", "map", "diagram", "reference").forEach { presetSlot ->
                                                val isSelected = plate.slot.equals(presetSlot, ignoreCase = true)
                                                Surface(
                                                    color = if (isSelected) FoundryCyanAccent.copy(alpha = 0.22f) else FoundryCardSurface,
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (isSelected) FoundryCyanAccent else FoundryBorderSubtle
                                                    ),
                                                    modifier = Modifier.clickable {
                                                        attachedMediaRefs = attachedMediaRefs.mapIndexed { i, item ->
                                                            if (i == idx) item.copy(slot = presetSlot) else item
                                                        }
                                                    }
                                                ) {
                                                    Text(
                                                        text = presetSlot,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isSelected) FoundryCyanAccent else MutedStarlight,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = plate.slot,
                                                onValueChange = { updatedSlot ->
                                                    attachedMediaRefs = attachedMediaRefs.mapIndexed { i, item ->
                                                        if (i == idx) item.copy(slot = updatedSlot) else item
                                                    }
                                                },
                                                label = { Text("Slot") },
                                                singleLine = true,
                                                modifier = Modifier.weight(0.85f)
                                            )
                                            OutlinedTextField(
                                                value = plate.caption,
                                                onValueChange = { updatedCaption ->
                                                    attachedMediaRefs = attachedMediaRefs.mapIndexed { i, item ->
                                                        if (i == idx) item.copy(caption = updatedCaption) else item
                                                    }
                                                },
                                                label = { Text("Caption") },
                                                placeholder = { Text("Figure caption") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1.35f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // AI Pre-Save Canon Consistency & Link Review Scanner
                OutlinedButton(
                    onClick = {
                        onCheckConsistency(
                            selectedCategory.name,
                            title.ifBlank { "Untitled Entry" },
                            subtitle,
                            eraTag,
                            status,
                            traits,
                            summary,
                            importedSourceUrl,
                            importedSourceExtract
                        )
                    },
                    enabled = consistencyCheckState !is NodeEntryCheckUiState.Scanning &&
                        (title.isNotBlank() || summary.isNotBlank() || traits.isNotBlank() || importedSourceExtract.isNotBlank()),
                    border = BorderStroke(1.dp, ArcaneViolet.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scan_new_node_consistency_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.FactCheck,
                        contentDescription = null,
                        tint = AstrolabeGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (existingNodes.isNotEmpty()) {
                            "AI Review Entry vs Canon (${existingNodes.size} Nodes)"
                        } else {
                            "AI Review Entry & Imported Link"
                        },
                        color = ParchmentWhite,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                when (consistencyCheckState) {
                    is NodeEntryCheckUiState.Idle -> Unit

                    is NodeEntryCheckUiState.Scanning -> {
                        Surface(
                            color = ElevatedCodexCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = AstrolabeGold,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp
                                )
                                Text(
                                    text = consistencyCheckState.statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ParchmentWhite
                                )
                            }
                        }
                    }

                    is NodeEntryCheckUiState.Result -> {
                        val check = consistencyCheckState.checkResult
                        val badgeColor = when {
                            check.isConsistent && check.consistencyScore >= 80 -> ConcordatEmerald
                            check.consistencyScore >= 55 -> AstrolabeGold
                            else -> CrimsonRift
                        }
                        Surface(
                            color = ElevatedCodexCard,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, badgeColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("node_consistency_check_result_card")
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
                                            imageVector = if (check.isConsistent) {
                                                Icons.Default.CheckCircle
                                            } else {
                                                Icons.Default.WarningAmber
                                            },
                                            contentDescription = null,
                                            tint = badgeColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column {
                                            Text(
                                                text = check.verdict,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = ParchmentWhite,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Verified by ${consistencyCheckState.modelUsed}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeColor
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(badgeColor.copy(alpha = 0.18f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "${check.consistencyScore}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = badgeColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                if (check.analysisOverview.isNotBlank()) {
                                    Text(
                                        text = check.analysisOverview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ParchmentWhite
                                    )
                                }

                                if (check.conflicts.isNotEmpty()) {
                                    Text(
                                        text = "Detected Factual Contradictions (${check.conflicts.size}):",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CrimsonRift,
                                        fontWeight = FontWeight.Bold
                                    )
                                    check.conflicts.forEach { conflict ->
                                        Surface(
                                            color = DeepTwilightSurface,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, CrimsonRift.copy(alpha = 0.5f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        color = CrimsonRift.copy(alpha = 0.18f),
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = conflict.conflictType.replace('_', ' '),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = CrimsonRift,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = "vs \"${conflict.conflictingNodeTitle}\"",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = AstrolabeGold
                                                    )
                                                }
                                                Text(
                                                    text = conflict.explanation,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ParchmentWhite
                                                )
                                                if (conflict.suggestedFix.isNotBlank()) {
                                                    Text(
                                                        text = "Suggested Fix: ${conflict.suggestedFix}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MeridianCyan
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            if (check.recommendedEraTag.isNotBlank()) {
                                                eraTag = check.recommendedEraTag
                                            }
                                            if (check.recommendedTraits.isNotBlank()) {
                                                traits = check.recommendedTraits
                                            }
                                            if (check.recommendedSummary.isNotBlank()) {
                                                summary = check.recommendedSummary
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ConcordatEmerald,
                                            contentColor = ObsidianNight
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("apply_ai_node_fix_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoFixHigh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Auto-Harmonize Entry with Canon",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is NodeEntryCheckUiState.Error -> {
                        Surface(
                            color = CrimsonRift.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CrimsonRift),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = consistencyCheckState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonRift,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                if (initialNode == null && existingNodes.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Optional: Connect Immediately to Existing Node",
                        style = MaterialTheme.typography.labelMedium,
                        color = AstrolabeGold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = connectToNodeId == null,
                            onClick = { connectToNodeId = null },
                            label = { Text("None") }
                        )
                        existingNodes.forEach { target ->
                            FilterChip(
                                selected = connectToNodeId == target.id,
                                onClick = { connectToNodeId = target.id },
                                label = { Text(target.title.take(18)) }
                            )
                        }
                    }

                    if (connectToNodeId != null) {
                        OutlinedTextField(
                            value = relationLabel,
                            onValueChange = { relationLabel = it },
                            label = { Text("Connection Label") },
                            placeholder = { Text("e.g., Mentor to, Guarded at, Triggered") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && speciesValidationError == null) {
                        onSaveNode(
                            selectedCategory.name,
                            title,
                            subtitle,
                            summary,
                            eraTag,
                            traits,
                            visualTraits,
                            resolvedSpecies?.serialize().orEmpty(),
                            LoreMediaRefCodec.serializeList(attachedMediaRefs),
                            status,
                            selectedColorHex,
                            connectToNodeId,
                            relationLabel,
                            relationType.name
                        )
                    }
                },
                enabled = title.isNotBlank() && speciesValidationError == null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AstrolabeGold,
                    contentColor = ObsidianNight
                ),
                modifier = Modifier.testTag("save_node_confirm_button")
            ) {
                Text("Save to Graph", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel", color = ParchmentWhite)
            }
        }
    )

    if (showBrowserDialog) {
        SourceWebViewImporterDialog(
            initialUrl = realWorldQuery.trim().ifBlank { "https://www.fanfiction.net/" },
            onDismiss = { showBrowserDialog = false },
            onCapturedSource = { capturedTitle, capturedUrl, extractedText, provider, sourceKind ->
                showBrowserDialog = false
                realWorldQuery = capturedUrl
                val extract = RealWorldSourceExtract(
                    sourceTitle = capturedTitle,
                    sourceSubtitle = "Captured via In-App Browser",
                    rawExtract = extractedText,
                    sourceUrl = capturedUrl,
                    sourceProvider = provider,
                    fetchSucceeded = extractedText.trim().length >= 15,
                    fetchFailureReason = if (extractedText.trim().length < 15) {
                        "No readable text was found on \"$capturedUrl\". Navigate to the story chapter or doc first, then tap Capture."
                    } else null,
                    sourceKind = sourceKind.name
                )
                onImportCapturedExtract(extract, selectedCategory.name)
            }
        )
    }
}

@Composable
fun CreateLinkDialog(
    sourceNode: LoreNode,
    targetNode: LoreNode,
    existingLink: LoreLink? = null,
    onDeleteLink: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirmLink: (
        sourceNodeId: String,
        targetNodeId: String,
        relationLabel: String,
        relationType: String,
        notes: String
    ) -> Unit
) {
    var swappedDirection by remember(sourceNode.id, targetNode.id, existingLink?.id) { mutableStateOf(false) }
    var relationLabel by remember(existingLink?.id) {
        mutableStateOf(existingLink?.relationLabel ?: "")
    }
    var selectedType by remember(existingLink?.id) {
        mutableStateOf(
            existingLink?.let { LinkCategory.fromString(it.relationType) } ?: LinkCategory.GEOGRAPHIC
        )
    }
    var notes by remember(existingLink?.id) {
        mutableStateOf(existingLink?.notes ?: "")
    }

    val effectiveSource = if (swappedDirection) targetNode else sourceNode
    val effectiveTarget = if (swappedDirection) sourceNode else targetNode
    val activeCategoryColor = linkCategoryColor(selectedType.name)

    val commonRelationshipPresets = remember {
        listOf(
            "is mentor of" to LinkCategory.KINSHIP,
            "is located in" to LinkCategory.GEOGRAPHIC,
            "mentored" to LinkCategory.KINSHIP,
            "is ancestor of" to LinkCategory.KINSHIP,
            "is allied with" to LinkCategory.ALLIANCE,
            "is rival of" to LinkCategory.CONFLICT,
            "triggered" to LinkCategory.CAUSAL_TIMELINE,
            "bound to" to LinkCategory.LORE_BINDING,
            "governed by" to LinkCategory.COSMIC_LAW,
            "inhabits" to LinkCategory.ECOLOGICAL,
            "reveres" to LinkCategory.CULTURAL_TRADITION,
            "powered by" to LinkCategory.MAGIC_TECH_SOURCE,
            "trades with" to LinkCategory.ECONOMIC_TRADE
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepTwilightSurface,
        titleContentColor = ParchmentWhite,
        modifier = Modifier.testTag("create_link_dialog"),
        title = {
            Text(
                text = if (existingLink == null) "Label Connecting Line" else "Edit Line Label",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = ElevatedCodexCard,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, activeCategoryColor.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Directed Connection Preview",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedStarlight
                            )
                            Surface(
                                color = activeCategoryColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, activeCategoryColor.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .clickable { swappedDirection = !swappedDirection }
                                    .testTag("swap_link_direction_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SwapHoriz,
                                        contentDescription = "Flip connection direction",
                                        tint = activeCategoryColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Flip Direction",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = activeCategoryColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${effectiveSource.title}  —[ ${relationLabel.ifBlank { selectedType.label }} ]→  ${effectiveTarget.title}",
                            style = MaterialTheme.typography.titleSmall,
                            color = AstrolabeGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = "Quick Line Labels (tap to fill)",
                    style = MaterialTheme.typography.labelMedium,
                    color = AstrolabeGold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("create_link_presets_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    commonRelationshipPresets.forEachIndexed { idx, (labelText, cat) ->
                        val catColor = linkCategoryColor(cat.name)
                        val isPicked = relationLabel.equals(labelText, ignoreCase = true)
                        FilterChip(
                            selected = isPicked,
                            onClick = {
                                relationLabel = labelText
                                selectedType = cat
                            },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(catColor)
                                )
                            },
                            label = { Text(labelText) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = catColor.copy(alpha = 0.24f),
                                selectedLabelColor = catColor
                            ),
                            modifier = Modifier.testTag("link_preset_chip_$idx")
                        )
                    }
                }

                OutlinedTextField(
                    value = relationLabel,
                    onValueChange = { relationLabel = it },
                    label = { Text("Connecting Line Label") },
                    placeholder = { Text("e.g., is mentor of, is located in, is ancestor of") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_label_input")
                )

                Text(
                    text = "Relationship Category & Line Color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedStarlight
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LinkCategory.entries.forEach { cat ->
                        val cColor = linkCategoryColor(cat.name)
                        FilterChip(
                            selected = selectedType == cat,
                            onClick = { selectedType = cat },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(cColor)
                                )
                            },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cColor.copy(alpha = 0.22f),
                                selectedLabelColor = cColor
                            ),
                            modifier = Modifier.testTag("link_category_chip_${cat.name}")
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Timeline & Continuity Notes (Optional)") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_notes_input")
                )

                if (existingLink != null && onDeleteLink != null) {
                    TextButton(
                        onClick = onDeleteLink,
                        modifier = Modifier.testTag("delete_link_from_dialog_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Remove Connecting Line",
                            tint = CrimsonRift,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Remove Connecting Line",
                            color = CrimsonRift,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmLink(
                        effectiveSource.id,
                        effectiveTarget.id,
                        relationLabel.trim().ifBlank { selectedType.label },
                        selectedType.name,
                        notes
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = AstrolabeGold,
                    contentColor = ObsidianNight
                ),
                modifier = Modifier.testTag("confirm_create_link_button")
            ) {
                Text(
                    text = if (existingLink == null) "Bind & Label Line" else "Save Label",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel", color = ParchmentWhite)
            }
        }
    )
}

@Composable
fun NewStoryDialog(
    onDismiss: () -> Unit,
    onCreateStory: (
        storyTitle: String,
        initialNodeTitle: String,
        initialNodeCategory: String,
        initialNodeSubtitle: String,
        initialNodeSummary: String
    ) -> Unit
) {
    var storyTitle by remember { mutableStateOf("") }
    var initialNodeTitle by remember { mutableStateOf("") }
    var initialCategory by remember { mutableStateOf(NodeCategory.CHARACTER) }
    var initialNodeSubtitle by remember { mutableStateOf("") }
    var initialNodeSummary by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepTwilightSurface,
        titleContentColor = ParchmentWhite,
        textContentColor = MutedStarlight,
        modifier = Modifier.testTag("new_story_dialog"),
        title = {
            Text(
                text = "Start New Lore Project",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Start a fresh, blank lore project workspace. You can optionally create your first character, location, event, or universal science node right away, or begin with an empty canvas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedStarlight
                )

                OutlinedTextField(
                    value = storyTitle,
                    onValueChange = { storyTitle = it },
                    label = { Text("Lore Project Title") },
                    placeholder = { Text("e.g., Starfall Chronicles, Project Helios") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_story_title_input")
                )

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Optional: First Lore Node",
                    style = MaterialTheme.typography.labelMedium,
                    color = AstrolabeGold
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NodeCategory.entries.forEach { cat ->
                        val catColor = defaultCategoryColor(cat)
                        FilterChip(
                            selected = initialCategory == cat,
                            onClick = { initialCategory = cat },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(catColor)
                                )
                            },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = catColor.copy(alpha = 0.22f),
                                selectedLabelColor = catColor
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = initialNodeTitle,
                    onValueChange = { initialNodeTitle = it },
                    label = { Text("First Node Name (Optional)") },
                    placeholder = { Text("Leave blank to start with an empty graph") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_story_first_node_input")
                )

                if (initialNodeTitle.isNotBlank()) {
                    OutlinedTextField(
                        value = initialNodeSubtitle,
                        onValueChange = { initialNodeSubtitle = it },
                        label = { Text("Role / Region / Subtitle (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = initialNodeSummary,
                        onValueChange = { initialNodeSummary = it },
                        label = { Text("Initial Lore Summary (Optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreateStory(
                        storyTitle,
                        initialNodeTitle,
                        initialCategory.name,
                        initialNodeSubtitle,
                        initialNodeSummary
                    )
                },
                enabled = storyTitle.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ConcordatEmerald,
                    contentColor = ObsidianNight
                ),
                modifier = Modifier.testTag("confirm_new_story_button")
            ) {
                Text("Start Lore Project", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel", color = ParchmentWhite)
            }
        }
    )
}

