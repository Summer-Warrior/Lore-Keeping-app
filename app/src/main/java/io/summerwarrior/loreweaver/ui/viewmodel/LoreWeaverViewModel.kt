package io.summerwarrior.loreweaver.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import io.summerwarrior.loreweaver.data.repository.ExternalSourceKind
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.summerwarrior.loreweaver.data.ai.BrainstormPromptBundle
import io.summerwarrior.loreweaver.data.ai.BrainstormPromptIdea
import io.summerwarrior.loreweaver.data.ai.BrainstormPromptMode
import io.summerwarrior.loreweaver.data.ai.ConsistencyAuditResult
import io.summerwarrior.loreweaver.data.ai.GeneratedLoreNodeDraft
import io.summerwarrior.loreweaver.data.ai.HarmonizedRealWorldImportResult
import io.summerwarrior.loreweaver.data.ai.LinkDiscoveryResult
import io.summerwarrior.loreweaver.data.ai.LoreAiService
import io.summerwarrior.loreweaver.data.ai.LoreChatMessage
import io.summerwarrior.loreweaver.data.ai.ModelDiscoveryResult
import io.summerwarrior.loreweaver.data.ai.NodeEntryConsistencyCheckResult
import io.summerwarrior.loreweaver.data.ai.OmniAiConfig
import io.summerwarrior.loreweaver.data.ai.OmniAiProvider
import io.summerwarrior.loreweaver.data.ai.OmniAiRequest
import io.summerwarrior.loreweaver.data.ai.OmniAiResult
import io.summerwarrior.loreweaver.data.ai.OpenRouterLoopbackPkceManager
import io.summerwarrior.loreweaver.data.ai.PostInputNodeHarmonization
import io.summerwarrior.loreweaver.data.ai.SuggestedGraphLink
import io.summerwarrior.loreweaver.data.ai.UniversalScienceSynthesisResult
import io.summerwarrior.loreweaver.data.ai.VividLoreClusterResult
import io.summerwarrior.loreweaver.data.ai.stableKey
import io.summerwarrior.loreweaver.data.model.AiModelOption
import io.summerwarrior.loreweaver.data.model.ConsistencyAudit
import io.summerwarrior.loreweaver.data.model.LinkCategory
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.model.NodeCategory
import io.summerwarrior.loreweaver.data.model.UserProfile
import io.summerwarrior.loreweaver.data.repository.LoreRepository
import io.summerwarrior.loreweaver.data.repository.RealWorldSourceExtract
import io.summerwarrior.loreweaver.ui.components.appendExternalLinkToTraits
import io.summerwarrior.loreweaver.ui.components.classifyExternalLinkUrl
import io.summerwarrior.loreweaver.data.importexport.NotebookImportBundle
import io.summerwarrior.loreweaver.data.importexport.NotebookMergePlanner
import io.summerwarrior.loreweaver.data.media.LoreMediaVaultGateway
import io.summerwarrior.loreweaver.data.media.MediaSaveResult
import io.summerwarrior.loreweaver.data.model.LoreMediaRefCodec
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "LoreWeaverVM"
private const val STOP_TIMEOUT_MILLIS = 5000L

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data class Loading(val statusText: String) : AiTaskState
    data class Streaming(val partialText: String) : AiTaskState
    data class AuditSuccess(val result: ConsistencyAuditResult, val modelUsed: String) : AiTaskState
    data class LinkDiscoverySuccess(val result: LinkDiscoveryResult, val modelUsed: String) : AiTaskState
    data class RealWorldImportSuccess(val result: HarmonizedRealWorldImportResult, val modelUsed: String) : AiTaskState
    data class UniversalScienceSuccess(val result: UniversalScienceSynthesisResult, val modelUsed: String) : AiTaskState
    data class VividClusterSuccess(val result: VividLoreClusterResult, val modelUsed: String) : AiTaskState
    data class NodeDraftSuccess(val draft: GeneratedLoreNodeDraft, val modelUsed: String) : AiTaskState
    data class CoWriteSuccess(val text: String, val modelUsed: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

sealed interface NodeEntryCheckUiState {
    data object Idle : NodeEntryCheckUiState
    data class Scanning(val statusText: String) : NodeEntryCheckUiState
    data class Result(
        val checkResult: NodeEntryConsistencyCheckResult,
        val modelUsed: String
    ) : NodeEntryCheckUiState
    data class Error(val message: String) : NodeEntryCheckUiState
}

sealed interface DialogRealWorldImportUiState {
    data object Idle : DialogRealWorldImportUiState
    data class Importing(val statusText: String) : DialogRealWorldImportUiState
    data class Imported(
        val result: HarmonizedRealWorldImportResult,
        val reviewCheck: NodeEntryConsistencyCheckResult?,
        val modelUsed: String
    ) : DialogRealWorldImportUiState
    data class FetchedWithAiFailure(
        val extract: RealWorldSourceExtract,
        val aiFailureReason: String
    ) : DialogRealWorldImportUiState
    data class Error(
        val message: String,
        val isLinkFetchError: Boolean = false
    ) : DialogRealWorldImportUiState
}

sealed interface ExternalSourceHubUiState {
    data object Idle : ExternalSourceHubUiState
    data class Working(val statusText: String) : ExternalSourceHubUiState
    data class SourceReady(val extract: RealWorldSourceExtract) : ExternalSourceHubUiState
    data class Error(
        val message: String,
        val suggestBrowserFallback: Boolean = false,
        val failedUrl: String = ""
    ) : ExternalSourceHubUiState
    data class SavedSummary(val message: String) : ExternalSourceHubUiState
}

sealed interface BrainstormPromptUiState {
    data object Idle : BrainstormPromptUiState
    data class Loading(val statusText: String) : BrainstormPromptUiState
    data class Success(
        val bundle: BrainstormPromptBundle,
        val modelUsed: String
    ) : BrainstormPromptUiState
    data class Error(val message: String) : BrainstormPromptUiState
}

class LoreWeaverViewModel(
    private val repository: LoreRepository,
    private val aiService: LoreAiService,
    val currentUserId: String,
    initialDisplayName: String,
    initialEmail: String
) : ViewModel() {

    val profileState: StateFlow<DataUiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, DataUiState<UserProfile?>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing user profile", rootError)
            emit(DataUiState.Error(rootError.message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DataUiState.Loading
        )

    val nodesState: StateFlow<DataUiState<List<LoreNode>>> = repository.observeNodes(currentUserId)
        .map<List<LoreNode>, DataUiState<List<LoreNode>>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing lore nodes", rootError)
            emit(DataUiState.Error(rootError.message ?: "Failed to load lore nodes"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DataUiState.Loading
        )

    val linksState: StateFlow<DataUiState<List<LoreLink>>> = repository.observeLinks(currentUserId)
        .map<List<LoreLink>, DataUiState<List<LoreLink>>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing lore links", rootError)
            emit(DataUiState.Error(rootError.message ?: "Failed to load lore links"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DataUiState.Loading
        )

    val auditsState: StateFlow<DataUiState<List<ConsistencyAudit>>> = repository.observeAudits(currentUserId)
        .map<List<ConsistencyAudit>, DataUiState<List<ConsistencyAudit>>> { list ->
            DataUiState.Success(list.sortedByDescending { it.createdAt?.seconds ?: 0L })
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing audits", rootError)
            emit(DataUiState.Error(rootError.message ?: "Failed to load consistency audits"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DataUiState.Loading
        )

    private val _selectedWorld = MutableStateFlow("Untitled Story")
    val selectedWorld: StateFlow<String> = _selectedWorld.asStateFlow()

    private val _customStoryNames = MutableStateFlow<List<String>>(listOf("Untitled Story"))
    val customStoryNames: StateFlow<List<String>> = _customStoryNames.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow<String?>(null)
    val selectedCategoryFilter: StateFlow<String?> = _selectedCategoryFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedNodeId = MutableStateFlow<String?>(null)
    val selectedNodeId: StateFlow<String?> = _selectedNodeId.asStateFlow()

    private val _linkingSourceNodeId = MutableStateFlow<String?>(null)
    val linkingSourceNodeId: StateFlow<String?> = _linkingSourceNodeId.asStateFlow()

    private val _selectedModel = MutableStateFlow(AiModelOption.GEMINI_FLASH)
    val selectedModel: StateFlow<AiModelOption> = _selectedModel.asStateFlow()

    private val _omniAiConfig = MutableStateFlow(aiService.omniAiHub.currentConfig())
    val omniAiConfig: StateFlow<OmniAiConfig> = _omniAiConfig.asStateFlow()

    private val _aiTaskState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiTaskState: StateFlow<AiTaskState> = _aiTaskState.asStateFlow()

    private val _nodeEntryCheckState = MutableStateFlow<NodeEntryCheckUiState>(NodeEntryCheckUiState.Idle)
    val nodeEntryCheckState: StateFlow<NodeEntryCheckUiState> = _nodeEntryCheckState.asStateFlow()

    private val _dialogRealWorldImportState = MutableStateFlow<DialogRealWorldImportUiState>(DialogRealWorldImportUiState.Idle)
    val dialogRealWorldImportState: StateFlow<DialogRealWorldImportUiState> = _dialogRealWorldImportState.asStateFlow()

    private val _externalSourceHubState = MutableStateFlow<ExternalSourceHubUiState>(ExternalSourceHubUiState.Idle)
    val externalSourceHubState: StateFlow<ExternalSourceHubUiState> = _externalSourceHubState.asStateFlow()

    private val _brainstormPromptState = MutableStateFlow<BrainstormPromptUiState>(BrainstormPromptUiState.Idle)
    val brainstormPromptState: StateFlow<BrainstormPromptUiState> = _brainstormPromptState.asStateFlow()

    private val _categoryColorOverrides = MutableStateFlow<Map<NodeCategory, String>>(emptyMap())
    val categoryColorOverrides: StateFlow<Map<NodeCategory, String>> = _categoryColorOverrides.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _chatMessagesByWorld = MutableStateFlow<Map<String, List<LoreChatMessage>>>(emptyMap())
    val chatMessagesByWorld: StateFlow<Map<String, List<LoreChatMessage>>> = _chatMessagesByWorld.asStateFlow()

    private val _isChatStreaming = MutableStateFlow(false)
    val isChatStreaming: StateFlow<Boolean> = _isChatStreaming.asStateFlow()

    private val _chatFocusNodeId = MutableStateFlow<String?>(null)
    val chatFocusNodeId: StateFlow<String?> = _chatFocusNodeId.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureOrUpdateUserProfile(
                displayName = initialDisplayName.ifBlank { "Chronicle Writer" },
                email = initialEmail
            )
            repository.purgeStarterTemplateNodesIfNeeded()
        }
    }

    fun selectWorld(worldName: String) {
        if (worldName.isNotBlank()) {
            val clean = worldName.trim()
            if (_customStoryNames.value.none { it.equals(clean, ignoreCase = true) }) {
                _customStoryNames.value = _customStoryNames.value + clean
            }
            _selectedWorld.value = clean
            _selectedNodeId.value = null
            _linkingSourceNodeId.value = null
        }
    }

    fun setCategoryFilter(categoryName: String?) {
        _selectedCategoryFilter.value = categoryName
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectNode(nodeId: String?) {
        _selectedNodeId.value = nodeId
    }

    fun startLinkingFromNode(sourceNodeId: String?) {
        _linkingSourceNodeId.value = sourceNodeId
        if (sourceNodeId != null) {
            _bannerMessage.value = "Link Mode active: Tap any target node on the canvas to connect."
        }
    }

    fun selectAiModel(option: AiModelOption) {
        _selectedModel.value = option
        viewModelScope.launch {
            repository.updatePreferredModel(option.modelId)
        }
    }

    fun clearBannerMessage() {
        _bannerMessage.value = null
    }

    fun clearAiTaskState() {
        _aiTaskState.value = AiTaskState.Idle
    }

    fun clearNodeEntryCheckState() {
        _nodeEntryCheckState.value = NodeEntryCheckUiState.Idle
    }

    fun clearDialogRealWorldImportState() {
        _dialogRealWorldImportState.value = DialogRealWorldImportUiState.Idle
    }

    fun clearExternalSourceHubState() {
        _externalSourceHubState.value = ExternalSourceHubUiState.Idle
    }

    fun hydrateCategoryColorOverrides(savedOverrides: Map<NodeCategory, String>) {
        if (savedOverrides.isNotEmpty() && _categoryColorOverrides.value.isEmpty()) {
            _categoryColorOverrides.value = savedOverrides
        }
    }

    fun assignCategoryColor(
        category: NodeCategory,
        colorHex: String,
        currentNodes: List<LoreNode>
    ) {
        val normalized = if (colorHex.startsWith("#")) colorHex.uppercase() else "#${colorHex.uppercase()}"
        _categoryColorOverrides.value = _categoryColorOverrides.value + (category to normalized)
        viewModelScope.launch {
            val matchingNodes = currentNodes.filter { it.category == category }
            matchingNodes.forEach { node ->
                repository.updateNodeColor(node.id, normalized)
            }
            _bannerMessage.value = "Assigned color $normalized to ${category.label} nodes (${matchingNodes.size} updated)."
        }
    }

    fun applyCategoryColorPreset(
        presetName: String,
        palette: Map<NodeCategory, String>,
        currentNodes: List<LoreNode>
    ) {
        val normalizedPalette = palette.mapValues { (_, hex) ->
            if (hex.startsWith("#")) hex.uppercase() else "#${hex.uppercase()}"
        }
        _categoryColorOverrides.value = normalizedPalette
        viewModelScope.launch {
            currentNodes.forEach { node ->
                val targetHex = normalizedPalette[node.category] ?: node.category.defaultHex
                repository.updateNodeColor(node.id, targetHex)
            }
            _bannerMessage.value = "Applied \"$presetName\" color scheme across ${currentNodes.size} workspace nodes."
        }
    }

    fun resetCategoryColors(currentNodes: List<LoreNode>) {
        _categoryColorOverrides.value = emptyMap()
        viewModelScope.launch {
            currentNodes.forEach { node ->
                repository.updateNodeColor(node.id, node.category.defaultHex)
            }
            _bannerMessage.value = "Restored default node colors (Green for Characters, Blue for Locations, Red for Plot Points)."
        }
    }

    fun updateNodeColor(node: LoreNode, colorHex: String) {
        val normalized = if (colorHex.startsWith("#")) colorHex.uppercase() else "#${colorHex.uppercase()}"
        viewModelScope.launch {
            repository.updateNodeColor(node.id, normalized)
                .onSuccess {
                    _bannerMessage.value = "Updated color for \"${node.title}\" to $normalized."
                }
        }
    }

    fun createLoreNode(
        nodeType: String,
        title: String,
        subtitle: String,
        summary: String,
        eraTag: String,
        traits: String,
        status: String,
        colorHex: String = "",
        canvasX: Long = (180L..620L).random(),
        canvasY: Long = (140L..480L).random(),
        connectToNodeId: String? = null,
        relationLabel: String = "Connected to",
        relationType: String = "LORE_BINDING",
        visualTraits: String = "",
        speciesCode: String = "",
        mediaRefs: String = ""
    ) {
        viewModelScope.launch {
            val category = NodeCategory.fromString(nodeType)
            val resolvedHex = colorHex.ifBlank {
                _categoryColorOverrides.value[category] ?: category.defaultHex
            }
            val result = repository.createNode(
                worldName = _selectedWorld.value,
                nodeType = category.name,
                title = title,
                subtitle = subtitle,
                summary = summary,
                eraTag = eraTag,
                traits = traits,
                status = status,
                canvasX = canvasX,
                canvasY = canvasY,
                colorHex = resolvedHex,
                visualTraits = visualTraits,
                speciesCode = speciesCode,
                mediaRefs = mediaRefs
            )
            result.onSuccess { newId ->
                _selectedNodeId.value = newId
                if (!connectToNodeId.isNullOrBlank() && connectToNodeId != newId) {
                    repository.createLink(
                        worldName = _selectedWorld.value,
                        sourceNodeId = newId,
                        targetNodeId = connectToNodeId,
                        relationLabel = relationLabel,
                        relationType = relationType,
                        notes = "Created with node $title"
                    )
                }
                _bannerMessage.value = "Added \"${title.trim()}\" to ${_selectedWorld.value}."
            }.onFailure { err ->
                _bannerMessage.value = "Could not create node: ${err.localizedMessage}"
            }
        }
    }

    fun updateLoreNode(node: LoreNode) {
        viewModelScope.launch {
            repository.updateNode(node)
                .onSuccess { _bannerMessage.value = "Updated \"${node.title}\"." }
                .onFailure { _bannerMessage.value = "Failed to update node: ${it.localizedMessage}" }
        }
    }

    /**
     * Commits a parsed Gemini Canvas / Notebook bundle into the active world graph:
     * 1. Persists any embedded Base64-decoded images into [mediaVault] on [Dispatchers.IO].
     * 2. Computes deterministic case-insensitive upserts, non-overlapping coordinates, and
     *    deduplicated links via [NotebookMergePlanner.planMerge].
     * 3. Executes node updates, node creates, and resolved link creates through [LoreRepository].
     */
    fun commitNotebookBundle(
        bundle: NotebookImportBundle,
        mediaVault: LoreMediaVaultGateway,
        existingWorldNodes: List<LoreNode>? = null,
        existingWorldLinks: List<LoreLink>? = null,
        onComplete: (String) -> Unit
    ) {
        viewModelScope.launch {
            val activeWorld = _selectedWorld.value
            val currentNodes = existingWorldNodes ?: (nodesState.value as? DataUiState.Success)
                ?.data
                ?.filter { it.worldName.equals(activeWorld, ignoreCase = true) }
                .orEmpty()
            val currentLinks = existingWorldLinks ?: (linksState.value as? DataUiState.Success)
                ?.data
                ?.filter { it.worldName.equals(activeWorld, ignoreCase = true) }
                .orEmpty()

            var savedImages = 0
            var failedImages = 0
            if (bundle.embeddedImages.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    bundle.embeddedImages.forEach { (filename, bytes) ->
                        when (val saveResult = mediaVault.saveImageBytes(filename, bytes)) {
                            is MediaSaveResult.Saved -> savedImages++
                            is MediaSaveResult.Failure -> {
                                failedImages++
                                Log.e(TAG, "Notebook embedded image save failed for '$filename': ${saveResult.reason}")
                            }
                        }
                    }
                }
            }

            val plan = withContext(Dispatchers.Default) {
                NotebookMergePlanner.planMerge(
                    bundle = bundle,
                    existingNodes = currentNodes,
                    existingLinks = currentLinks
                )
            }

            val titleToNodeId = LinkedHashMap<String, String>(currentNodes.size + plan.creates.size)
            currentNodes.forEach { node ->
                val key = node.title.trim().lowercase()
                if (key.isNotEmpty() && node.id.isNotBlank()) {
                    titleToNodeId[key] = node.id
                }
            }

            var updatedNodes = 0
            var createdNodes = 0
            var failedNodes = 0

            plan.updates.forEach { plannedUpdate ->
                repository.updateNode(plannedUpdate.merged)
                    .onSuccess {
                        updatedNodes++
                        titleToNodeId[plannedUpdate.merged.title.trim().lowercase()] = plannedUpdate.merged.id
                    }
                    .onFailure { err ->
                        failedNodes++
                        Log.e(TAG, "Failed to update merged node '${plannedUpdate.merged.title}'", err)
                    }
            }

            plan.creates.forEach { plannedCreate ->
                val imported = plannedCreate.imported
                val category = NodeCategory.fromString(imported.nodeType)
                val serializedMedia = LoreMediaRefCodec.serializeList(imported.media)
                val scaledX = (plannedCreate.canvasX * 1000f).toLong().coerceIn(-9000L, 9000L)
                val scaledY = (plannedCreate.canvasY * 720f).toLong().coerceIn(-9000L, 9000L)

                repository.createNode(
                    worldName = activeWorld,
                    nodeType = category.name,
                    title = imported.title,
                    subtitle = imported.subtitle,
                    summary = imported.summary,
                    eraTag = imported.eraTag,
                    traits = imported.traits,
                    status = imported.status,
                    canvasX = scaledX,
                    canvasY = scaledY,
                    colorHex = category.defaultHex,
                    visualTraits = imported.visualTraits,
                    speciesCode = imported.speciesCode,
                    mediaRefs = serializedMedia
                ).onSuccess { newId ->
                    createdNodes++
                    titleToNodeId[imported.title.trim().lowercase()] = newId
                }.onFailure { err ->
                    failedNodes++
                    Log.e(TAG, "Failed to create imported node '${imported.title}'", err)
                }
            }

            var createdLinks = 0
            var failedLinks = 0

            plan.linksToCreate.forEach { plannedLink ->
                val sourceId = titleToNodeId[plannedLink.sourceTitle.trim().lowercase()]
                val targetId = titleToNodeId[plannedLink.targetTitle.trim().lowercase()]
                if (sourceId.isNullOrBlank() || targetId.isNullOrBlank() || sourceId == targetId) {
                    return@forEach
                }
                repository.createLink(
                    worldName = activeWorld,
                    sourceNodeId = sourceId,
                    targetNodeId = targetId,
                    relationLabel = plannedLink.relationLabel,
                    relationType = plannedLink.relationType,
                    notes = plannedLink.notes
                ).onSuccess {
                    createdLinks++
                }.onFailure { err ->
                    failedLinks++
                    Log.e(
                        TAG,
                        "Failed to create imported link '${plannedLink.sourceTitle}' -> '${plannedLink.targetTitle}'",
                        err
                    )
                }
            }

            val totalCommittedNodes = createdNodes + updatedNodes
            val summary = buildString {
                append("Imported $totalCommittedNodes node")
                if (totalCommittedNodes != 1) append("s")
                append(" ($createdNodes new, $updatedNodes merged), $createdLinks link")
                if (createdLinks != 1) append("s")
                if (savedImages > 0) {
                    append(", $savedImages embedded image")
                    if (savedImages != 1) append("s")
                }
                if (plan.skippedDuplicateLinks > 0) {
                    append(" • ${plan.skippedDuplicateLinks} duplicate link")
                    if (plan.skippedDuplicateLinks != 1) append("s")
                    append(" skipped")
                }
                val totalFailures = failedNodes + failedLinks + failedImages
                if (totalFailures > 0) {
                    append(" ($totalFailures failed — check logs)")
                }
            }

            _bannerMessage.value = summary
            onComplete(summary)
        }
    }

    fun moveNodeOnCanvas(nodeId: String, newX: Long, newY: Long) {
        viewModelScope.launch {
            repository.updateNodeCoordinates(nodeId, newX, newY)
        }
    }

    fun commitBatchNodeCoordinates(coordinates: Map<String, Pair<Long, Long>>) {
        viewModelScope.launch {
            var updated = 0
            coordinates.forEach { (nodeId, pair) ->
                val res = repository.updateNodeCoordinates(nodeId, pair.first, pair.second)
                if (res.isSuccess) updated++
            }
            if (updated > 0) {
                _bannerMessage.value = "Saved JGraphT layout coordinates for $updated nodes to Firestore!"
            }
        }
    }

    fun deleteLoreNode(nodeId: String, existingLinks: List<LoreLink>) {
        viewModelScope.launch {
            existingLinks.filter { it.sourceNodeId == nodeId || it.targetNodeId == nodeId }
                .forEach { repository.deleteLink(it.id) }
            repository.deleteNode(nodeId)
                .onSuccess {
                    if (_selectedNodeId.value == nodeId) _selectedNodeId.value = null
                    _bannerMessage.value = "Node removed from graph."
                }
                .onFailure {
                    _bannerMessage.value = "Delete failed: ${it.localizedMessage}"
                }
        }
    }

    fun createLoreLink(
        sourceNodeId: String,
        targetNodeId: String,
        relationLabel: String,
        relationType: String,
        notes: String
    ) {
        viewModelScope.launch {
            repository.createLink(
                worldName = _selectedWorld.value,
                sourceNodeId = sourceNodeId,
                targetNodeId = targetNodeId,
                relationLabel = relationLabel,
                relationType = relationType,
                notes = notes
            ).onSuccess {
                _linkingSourceNodeId.value = null
                _bannerMessage.value = "Connected nodes with \"$relationLabel\"."
            }.onFailure { err ->
                _bannerMessage.value = "Could not link nodes: ${err.localizedMessage}"
            }
        }
    }

    fun updateLoreLink(
        linkId: String,
        sourceNodeId: String,
        targetNodeId: String,
        relationLabel: String,
        relationType: String,
        notes: String
    ) {
        viewModelScope.launch {
            repository.updateLink(
                linkId = linkId,
                sourceNodeId = sourceNodeId,
                targetNodeId = targetNodeId,
                relationLabel = relationLabel,
                relationType = relationType,
                notes = notes
            ).onSuccess {
                val safeLabel = relationLabel.trim().ifBlank { LinkCategory.fromString(relationType).label }
                _bannerMessage.value = "Updated connecting line label to \"$safeLabel\"."
            }.onFailure { err ->
                _bannerMessage.value = "Could not update line label: ${err.localizedMessage}"
            }
        }
    }

    fun deleteLoreLink(linkId: String) {
        viewModelScope.launch {
            repository.deleteLink(linkId)
                .onSuccess { _bannerMessage.value = "Connection removed." }
        }
    }

    fun applySuggestedGraphLink(
        suggestion: SuggestedGraphLink,
        currentNodes: List<LoreNode>
    ) {
        val src = currentNodes.firstOrNull {
            it.title.equals(suggestion.sourceTitle, ignoreCase = true) ||
                it.title.contains(suggestion.sourceTitle, ignoreCase = true)
        }
        val dst = currentNodes.firstOrNull {
            it.title.equals(suggestion.targetTitle, ignoreCase = true) ||
                it.title.contains(suggestion.targetTitle, ignoreCase = true)
        }
        if (src != null && dst != null && src.id != dst.id) {
            createLoreLink(
                sourceNodeId = src.id,
                targetNodeId = dst.id,
                relationLabel = suggestion.relationLabel,
                relationType = suggestion.relationType,
                notes = suggestion.reason
            )
        } else {
            _bannerMessage.value = "Could not match node titles for suggested link."
        }
    }

    fun applyAllSuggestedGraphLinks(
        suggestions: List<SuggestedGraphLink>,
        currentNodes: List<LoreNode>,
        existingLinks: List<LoreLink>
    ) {
        viewModelScope.launch {
            var createdCount = 0
            suggestions.forEach { suggestion ->
                val src = currentNodes.firstOrNull {
                    it.title.equals(suggestion.sourceTitle, ignoreCase = true) ||
                        it.title.contains(suggestion.sourceTitle, ignoreCase = true)
                }
                val dst = currentNodes.firstOrNull {
                    it.title.equals(suggestion.targetTitle, ignoreCase = true) ||
                        it.title.contains(suggestion.targetTitle, ignoreCase = true)
                }
                if (src != null && dst != null && src.id != dst.id) {
                    val alreadyExists = existingLinks.any { link ->
                        (link.sourceNodeId == src.id && link.targetNodeId == dst.id) ||
                            (link.sourceNodeId == dst.id && link.targetNodeId == src.id)
                    }
                    if (!alreadyExists) {
                        val res = repository.createLink(
                            worldName = _selectedWorld.value,
                            sourceNodeId = src.id,
                            targetNodeId = dst.id,
                            relationLabel = suggestion.relationLabel,
                            relationType = suggestion.relationType,
                            notes = suggestion.reason
                        )
                        if (res.isSuccess) createdCount++
                    }
                }
            }
            _bannerMessage.value = if (createdCount > 0) {
                "Added $createdCount AI-suggested connection(s) to ${_selectedWorld.value}!"
            } else {
                "All matching suggested connections are already linked in your graph."
            }
        }
    }

    fun createNewStory(
        storyTitle: String,
        initialNodeTitle: String = "",
        initialNodeCategory: String = NodeCategory.CHARACTER.name,
        initialNodeSubtitle: String = "",
        initialNodeSummary: String = ""
    ) {
        val cleanStory = storyTitle.trim().ifBlank {
            "Story ${_customStoryNames.value.size + 1}"
        }
        if (_customStoryNames.value.none { it.equals(cleanStory, ignoreCase = true) }) {
            _customStoryNames.value = _customStoryNames.value + cleanStory
        }
        _selectedWorld.value = cleanStory
        _selectedNodeId.value = null
        _linkingSourceNodeId.value = null
        _aiTaskState.value = AiTaskState.Idle

        if (initialNodeTitle.isNotBlank()) {
            createLoreNode(
                nodeType = initialNodeCategory,
                title = initialNodeTitle.trim(),
                subtitle = initialNodeSubtitle.trim(),
                summary = initialNodeSummary.trim(),
                eraTag = "",
                traits = "",
                status = "Canon",
                canvasX = 320L,
                canvasY = 240L
            )
        } else {
            _bannerMessage.value = "Started new lore project \"$cleanStory\"."
        }
    }

    fun deleteCurrentStory() {
        val target = _selectedWorld.value
        viewModelScope.launch {
            repository.deleteStoryWorld(target)
                .onSuccess {
                    val remaining = _customStoryNames.value.filterNot { it.equals(target, ignoreCase = true) }
                    val nextStory = remaining.firstOrNull() ?: "Untitled Story"
                    _customStoryNames.value = if (remaining.isEmpty()) listOf("Untitled Story") else remaining
                    _selectedWorld.value = nextStory
                    _selectedNodeId.value = null
                    _linkingSourceNodeId.value = null
                    _bannerMessage.value = "Cleared lore project \"$target\"."
                }
                .onFailure {
                    _bannerMessage.value = "Could not clear lore project: ${it.localizedMessage}"
                }
        }
    }

    // --- MULTI-MODEL AI OPERATIONS ---

    fun runAiConsistencyAudit(
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        sceneOrQuery: String
    ) {
        val modelOption = _selectedModel.value
        viewModelScope.launch {
            _aiTaskState.value = AiTaskState.Loading(
                "Auditing character & timeline consistency with ${modelOption.displayTitle}..."
            )
            try {
                val auditResult = aiService.runConsistencyAudit(
                    modelId = modelOption.modelId,
                    worldName = _selectedWorld.value,
                    nodes = nodes,
                    links = links,
                    sceneOrQueryToVerify = sceneOrQuery
                )
                val fullReport = buildString {
                    appendLine(auditResult.summaryAnalysis)
                    if (auditResult.contradictions.isNotEmpty()) {
                        appendLine("\nContradictions & Paradoxes:")
                        auditResult.contradictions.forEach { appendLine("• $it") }
                    }
                    if (auditResult.timelineChecks.isNotEmpty()) {
                        appendLine("\nTimeline Verification:")
                        auditResult.timelineChecks.forEach { appendLine("• $it") }
                    }
                    if (auditResult.characterVoiceNotes.isNotEmpty()) {
                        appendLine("\nCharacter Consistency:")
                        auditResult.characterVoiceNotes.forEach { appendLine("• $it") }
                    }
                }
                repository.saveConsistencyAudit(
                    worldName = _selectedWorld.value,
                    auditTitle = auditResult.auditTitle,
                    modelUsed = modelOption.modelId,
                    consistencyScore = auditResult.consistencyScore.toLong(),
                    verdict = auditResult.verdict,
                    analysisReport = fullReport
                )
                _aiTaskState.value = AiTaskState.AuditSuccess(auditResult, modelOption.displayTitle)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI consistency audit timed out", e)
                _aiTaskState.value = AiTaskState.Error("Consistency audit timed out after 60 seconds. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI consistency audit failed", e)
                _aiTaskState.value = AiTaskState.Error(e.localizedMessage ?: "AI consistency audit failed.")
            }
        }
    }

    fun checkCandidateNodeConsistency(
        existingNodes: List<LoreNode>,
        existingLinks: List<LoreLink>,
        candidateNodeId: String? = null,
        candidateNodeType: String,
        candidateTitle: String,
        candidateSubtitle: String,
        candidateEraTag: String,
        candidateStatus: String,
        candidateTraits: String,
        candidateSummary: String,
        importedSourceUrl: String = "",
        importedSourceExtract: String = ""
    ) {
        val modelOption = _selectedModel.value
        viewModelScope.launch {
            val scanScope = if (importedSourceUrl.isNotBlank() || importedSourceExtract.isNotBlank()) {
                "Reviewing imported link & \"$candidateTitle\" with ${modelOption.displayTitle}..."
            } else {
                "Scanning \"$candidateTitle\" against ${existingNodes.size} canon entries with ${modelOption.displayTitle}..."
            }
            _nodeEntryCheckState.value = NodeEntryCheckUiState.Scanning(scanScope)
            try {
                val result = aiService.checkNewNodeConsistency(
                    modelId = modelOption.modelId,
                    worldName = _selectedWorld.value,
                    existingNodes = existingNodes,
                    existingLinks = existingLinks,
                    candidateNodeId = candidateNodeId,
                    candidateNodeType = candidateNodeType,
                    candidateTitle = candidateTitle,
                    candidateSubtitle = candidateSubtitle,
                    candidateEraTag = candidateEraTag,
                    candidateStatus = candidateStatus,
                    candidateTraits = candidateTraits,
                    candidateSummary = candidateSummary,
                    importedSourceUrl = importedSourceUrl,
                    importedSourceExtract = importedSourceExtract
                )
                val reportText = buildString {
                    appendLine(result.analysisOverview)
                    if (result.conflicts.isNotEmpty()) {
                        appendLine("\nDetected Factual Contradictions:")
                        result.conflicts.forEach { conflict ->
                            appendLine("• [${conflict.conflictType}] vs \"${conflict.conflictingNodeTitle}\": ${conflict.explanation} (Fix: ${conflict.suggestedFix})")
                        }
                    }
                }
                repository.saveConsistencyAudit(
                    worldName = _selectedWorld.value,
                    auditTitle = "Entry Check: $candidateTitle",
                    modelUsed = modelOption.modelId,
                    consistencyScore = result.consistencyScore.toLong(),
                    verdict = result.verdict,
                    analysisReport = reportText
                )
                _nodeEntryCheckState.value = NodeEntryCheckUiState.Result(
                    checkResult = result,
                    modelUsed = modelOption.displayTitle
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI node consistency check timed out", e)
                _nodeEntryCheckState.value = NodeEntryCheckUiState.Error(
                    aiService.classifyAiReviewFailureReason(e)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI node consistency check failed", e)
                _nodeEntryCheckState.value = NodeEntryCheckUiState.Error(
                    aiService.classifyAiReviewFailureReason(e)
                )
            }
        }
    }

    fun analyzeTextEntriesForConnections(
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        textEntryToAnalyze: String = "",
        focusNode: LoreNode? = null
    ) {
        val modelOption = _selectedModel.value
        viewModelScope.launch {
            val targetDesc = focusNode?.title ?: "lore entries"
            _aiTaskState.value = AiTaskState.Loading(
                "Analyzing $targetDesc for hidden entity connections with ${modelOption.displayTitle}..."
            )
            try {
                val discoveryResult = aiService.analyzeTextAndSuggestConnections(
                    modelId = modelOption.modelId,
                    worldName = _selectedWorld.value,
                    nodes = nodes,
                    links = links,
                    textEntryToAnalyze = textEntryToAnalyze,
                    focusNode = focusNode
                )
                _aiTaskState.value = AiTaskState.LinkDiscoverySuccess(
                    result = discoveryResult,
                    modelUsed = modelOption.displayTitle
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI link discovery timed out", e)
                _aiTaskState.value = AiTaskState.Error("Connection analysis timed out after 60 seconds. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI link discovery failed", e)
                _aiTaskState.value = AiTaskState.Error(e.localizedMessage ?: "AI connection analysis failed.")
            }
        }
    }

    fun generateAiLoreNodeDraft(
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        writerPrompt: String,
        preferredCategory: String?
    ) {
        val modelOption = _selectedModel.value
        viewModelScope.launch {
            _aiTaskState.value = AiTaskState.Loading(
                "Synthesizing canon-aligned lore node with ${modelOption.displayTitle}..."
            )
            try {
                val draft = aiService.generateConnectedLoreNode(
                    modelId = modelOption.modelId,
                    worldName = _selectedWorld.value,
                    nodes = nodes,
                    links = links,
                    writerPrompt = writerPrompt,
                    preferredCategory = preferredCategory
                )
                _aiTaskState.value = AiTaskState.NodeDraftSuccess(draft, modelOption.displayTitle)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI node generation timed out", e)
                _aiTaskState.value = AiTaskState.Error("Node generation timed out after 60 seconds. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI node generation failed", e)
                _aiTaskState.value = AiTaskState.Error(e.localizedMessage ?: "AI node generation failed.")
            }
        }
    }

    fun commitGeneratedNodeDraft(draft: GeneratedLoreNodeDraft, currentNodes: List<LoreNode>) {
        val targetNode = currentNodes.firstOrNull {
            it.title.equals(draft.suggestedTargetTitle, ignoreCase = true) ||
                it.title.contains(draft.suggestedTargetTitle, ignoreCase = true)
        } ?: currentNodes.firstOrNull()

        createLoreNode(
            nodeType = draft.nodeType,
            title = draft.title,
            subtitle = draft.subtitle,
            summary = draft.summary,
            eraTag = draft.eraTag,
            traits = draft.traits,
            status = draft.status,
            connectToNodeId = targetNode?.id,
            relationLabel = draft.suggestedRelationLabel,
            relationType = draft.suggestedRelationType
        )
        _aiTaskState.value = AiTaskState.Idle
    }

    fun generateVividLoreCluster(
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        writerPrompt: String,
        focusNode: LoreNode? = null
    ) {
        val modelOption = _selectedModel.value
        viewModelScope.launch {
            val targetLabel = focusNode?.let { "\"${it.title}\"" } ?: _selectedWorld.value
            _aiTaskState.value = AiTaskState.Loading(
                "Weaving 5 vivid, interconnected lore nodes for $targetLabel with ${modelOption.displayTitle}..."
            )
            try {
                val cluster = aiService.generateVividLoreCluster(
                    modelId = modelOption.modelId,
                    worldName = _selectedWorld.value,
                    nodes = nodes,
                    links = links,
                    writerPrompt = writerPrompt,
                    focusNode = focusNode
                )
                _aiTaskState.value = AiTaskState.VividClusterSuccess(
                    result = cluster,
                    modelUsed = modelOption.displayTitle
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI vivid cluster generation timed out", e)
                _aiTaskState.value = AiTaskState.Error("Vivid cluster generation timed out after 60 seconds. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI vivid cluster generation failed", e)
                _aiTaskState.value = AiTaskState.Error(e.localizedMessage ?: "Vivid cluster generation failed.")
            }
        }
    }

    fun commitVividLoreCluster(
        cluster: VividLoreClusterResult,
        currentNodes: List<LoreNode>,
        existingLinks: List<LoreLink>,
        sourceUrl: String = "",
        sourceProvider: String = ""
    ) {
        viewModelScope.launch {
            val createdNodes = mutableListOf<LoreNode>()
            val world = _selectedWorld.value
            val baseOffsetX = if (currentNodes.isEmpty()) 140L else (currentNodes.maxOf { it.canvasX } + 120L).coerceAtMost(900L)
            val baseOffsetY = 120L

            cluster.expandedNodes.forEachIndexed { index, draft ->
                val category = NodeCategory.fromString(draft.nodeType)
                val resolvedHex = _categoryColorOverrides.value[category] ?: category.defaultHex
                val col = index % 3
                val row = index / 3
                val posX = (baseOffsetX + col * 240L).coerceIn(80L, 1400L)
                val posY = (baseOffsetY + row * 190L + (col % 2) * 55L).coerceIn(80L, 1100L)
                val resolvedTraits = if (index == 0 && sourceUrl.isNotBlank()) {
                    appendExternalLinkToTraits(draft.traits, sourceProvider, sourceUrl)
                } else {
                    draft.traits
                }

                val res = repository.createNode(
                    worldName = world,
                    nodeType = category.name,
                    title = draft.title,
                    subtitle = draft.subtitle,
                    summary = draft.summary,
                    eraTag = draft.eraTag,
                    traits = resolvedTraits,
                    status = draft.status,
                    canvasX = posX,
                    canvasY = posY,
                    colorHex = resolvedHex
                )
                res.onSuccess { newId ->
                    createdNodes += LoreNode(
                        id = newId,
                        userId = currentUserId,
                        worldName = world,
                        nodeType = category.name,
                        title = draft.title,
                        subtitle = draft.subtitle,
                        summary = draft.summary,
                        eraTag = draft.eraTag,
                        traits = draft.traits,
                        status = draft.status,
                        canvasX = posX,
                        canvasY = posY,
                        colorHex = resolvedHex
                    )
                }
            }

            if (createdNodes.isNotEmpty()) {
                _selectedNodeId.value = createdNodes.first().id
            }

            val allKnownNodes = currentNodes + createdNodes
            val createdLinkPairs = mutableSetOf<Pair<String, String>>()
            var createdLinksCount = 0

            suspend fun createUniqueLink(
                srcId: String,
                dstId: String,
                label: String,
                relType: String,
                notes: String
            ) {
                if (srcId == dstId) return
                val pair = srcId to dstId
                val reversePair = dstId to srcId
                val alreadyInGraph = existingLinks.any {
                    (it.sourceNodeId == srcId && it.targetNodeId == dstId) ||
                        (it.sourceNodeId == dstId && it.targetNodeId == srcId)
                }
                if (!alreadyInGraph && pair !in createdLinkPairs && reversePair !in createdLinkPairs) {
                    val linkRes = repository.createLink(
                        worldName = world,
                        sourceNodeId = srcId,
                        targetNodeId = dstId,
                        relationLabel = label.ifBlank { "Interlocks with" },
                        relationType = relType,
                        notes = notes.take(500)
                    )
                    if (linkRes.isSuccess) {
                        createdLinkPairs += pair
                        createdLinksCount++
                    }
                }
            }

            fun findMatchingNode(titleQuery: String): LoreNode? {
                val q = titleQuery.trim()
                if (q.isBlank()) return null
                return allKnownNodes.firstOrNull { it.title.equals(q, ignoreCase = true) }
                    ?: allKnownNodes.firstOrNull { it.title.contains(q, ignoreCase = true) || q.contains(it.title, ignoreCase = true) }
            }

            // 1. Bind explicit clusterLinks returned by Gemini
            cluster.clusterLinks.forEach { link ->
                val src = findMatchingNode(link.sourceTitle)
                val dst = findMatchingNode(link.targetTitle)
                if (src != null && dst != null) {
                    createUniqueLink(src.id, dst.id, link.relationLabel, link.relationType, link.reason)
                }
            }

            // 2. Also ensure each node's suggestedTargetTitle link is wired if specified
            cluster.expandedNodes.forEach { draft ->
                val src = findMatchingNode(draft.title)
                val dst = findMatchingNode(draft.suggestedTargetTitle)
                if (src != null && dst != null) {
                    createUniqueLink(
                        src.id,
                        dst.id,
                        draft.suggestedRelationLabel,
                        draft.suggestedRelationType,
                        "Cluster: ${cluster.clusterTheme}"
                    )
                }
            }

            _bannerMessage.value = "Wove ${createdNodes.size} vivid lore nodes and $createdLinksCount connections into $world!"
            _aiTaskState.value = AiTaskState.Idle
        }
    }

    fun synthesizeUniversalScienceAndLore(
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        domainTitle: String,
        writerDirective: String,
        customAxiomsOrConstants: String = ""
    ) {
        val modelOption = _selectedModel.value
        viewModelScope.launch {
            _aiTaskState.value = AiTaskState.Loading(
                "Formulating Universal Science & Lore ($domainTitle) with ${modelOption.displayTitle}..."
            )
            try {
                val synthesisResult = aiService.synthesizeUniversalScienceAndLore(
                    modelId = modelOption.modelId,
                    worldName = _selectedWorld.value,
                    nodes = nodes,
                    links = links,
                    domainTitle = domainTitle,
                    writerDirective = writerDirective,
                    customAxiomsOrConstants = customAxiomsOrConstants
                )
                _aiTaskState.value = AiTaskState.UniversalScienceSuccess(
                    result = synthesisResult,
                    modelUsed = modelOption.displayTitle
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI universal science synthesis timed out", e)
                _aiTaskState.value = AiTaskState.Error("Universal science synthesis timed out after 60 seconds. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI universal science synthesis failed", e)
                _aiTaskState.value = AiTaskState.Error(e.localizedMessage ?: "Universal science synthesis failed.")
            }
        }
    }

    fun commitUniversalScienceSynthesis(
        synthesis: UniversalScienceSynthesisResult,
        currentNodes: List<LoreNode>,
        existingLinks: List<LoreLink>
    ) {
        viewModelScope.launch {
            val draft = synthesis.nodeDraft
            val category = NodeCategory.UNIVERSAL_LAW
            val resolvedHex = _categoryColorOverrides.value[category] ?: category.defaultHex

            val createRes = repository.createNode(
                worldName = _selectedWorld.value,
                nodeType = category.name,
                title = draft.title,
                subtitle = draft.subtitle,
                summary = draft.summary,
                eraTag = draft.eraTag,
                traits = draft.traits,
                status = draft.status,
                canvasX = (220L..580L).random(),
                canvasY = (60L..160L).random(),
                colorHex = resolvedHex
            )

            createRes.onSuccess { newLawId ->
                _selectedNodeId.value = newLawId
                var boundCount = 0

                // Connect primary target if present
                val primaryTarget = currentNodes.firstOrNull {
                    it.title.equals(draft.suggestedTargetTitle, ignoreCase = true) ||
                        it.title.contains(draft.suggestedTargetTitle, ignoreCase = true)
                }
                if (primaryTarget != null && primaryTarget.id != newLawId) {
                    val linkRes = repository.createLink(
                        worldName = _selectedWorld.value,
                        sourceNodeId = newLawId,
                        targetNodeId = primaryTarget.id,
                        relationLabel = draft.suggestedRelationLabel.ifBlank { "Governs" },
                        relationType = "COSMIC_LAW",
                        notes = synthesis.fundamentalAxiom.take(500)
                    )
                    if (linkRes.isSuccess) boundCount++
                }

                // Connect governed nodes identified by the AI
                synthesis.governedNodeLinks.forEach { govLink ->
                    val target = currentNodes.firstOrNull {
                        it.title.equals(govLink.targetTitle, ignoreCase = true) ||
                            it.title.contains(govLink.targetTitle, ignoreCase = true)
                    }
                    if (target != null && target.id != newLawId && target.id != primaryTarget?.id) {
                        val alreadyExists = existingLinks.any {
                            (it.sourceNodeId == newLawId && it.targetNodeId == target.id) ||
                                (it.sourceNodeId == target.id && it.targetNodeId == newLawId)
                        }
                        if (!alreadyExists) {
                            val res = repository.createLink(
                                worldName = _selectedWorld.value,
                                sourceNodeId = newLawId,
                                targetNodeId = target.id,
                                relationLabel = govLink.relationLabel.ifBlank { "Governs" },
                                relationType = "COSMIC_LAW",
                                notes = govLink.reason.take(500)
                            )
                            if (res.isSuccess) boundCount++
                        }
                    }
                }

                _bannerMessage.value = if (boundCount > 0) {
                    "Established Universal Law \"${draft.title}\" and bound $boundCount governed node(s)!"
                } else {
                    "Established Universal Law \"${draft.title}\" in ${_selectedWorld.value}!"
                }
                _aiTaskState.value = AiTaskState.Idle
            }.onFailure { err ->
                _bannerMessage.value = "Failed to save Universal Law: ${err.localizedMessage}"
            }
        }
    }

    fun importAndHarmonizeRealWorldSourceForStudio(
        existingNodes: List<LoreNode>,
        existingLinks: List<LoreLink>,
        queryOrUrl: String,
        supplementaryNotes: String = "",
        adaptationDirective: String = "",
        preferredCategory: String? = null
    ) {
        val modelOption = _selectedModel.value
        viewModelScope.launch {
            _aiTaskState.value = AiTaskState.Loading(
                "Fetching external source for \"$queryOrUrl\"..."
            )
            try {
                val sourceExtract = repository.fetchRealWorldSourceMaterial(queryOrUrl, supplementaryNotes)
                if (!sourceExtract.fetchSucceeded && supplementaryNotes.isBlank()) {
                    _aiTaskState.value = AiTaskState.Error(
                        sourceExtract.fetchFailureReason
                            ?: "Could not download readable data from \"$queryOrUrl\" for AI review."
                    )
                    return@launch
                }
                _aiTaskState.value = AiTaskState.Loading(
                    "Harmonizing \"${sourceExtract.sourceTitle}\" with ${existingNodes.size} post-input nodes (${modelOption.displayTitle})..."
                )
                val harmonizedResult = aiService.importAndHarmonizeRealWorldSource(
                    modelId = modelOption.modelId,
                    worldName = _selectedWorld.value,
                    existingNodes = existingNodes,
                    existingLinks = existingLinks,
                    sourceTitle = sourceExtract.sourceTitle,
                    sourceSubtitle = sourceExtract.sourceSubtitle,
                    rawSourceExtract = sourceExtract.rawExtract,
                    sourceUrl = sourceExtract.sourceUrl,
                    sourceProvider = sourceExtract.sourceProvider,
                    writerAdaptationDirective = adaptationDirective,
                    preferredCategory = preferredCategory
                )
                _aiTaskState.value = AiTaskState.RealWorldImportSuccess(
                    result = harmonizedResult,
                    modelUsed = modelOption.displayTitle
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Real-world import & harmonization timed out", e)
                _aiTaskState.value = AiTaskState.Error(aiService.classifyAiReviewFailureReason(e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Real-world import & harmonization failed", e)
                _aiTaskState.value = AiTaskState.Error(aiService.classifyAiReviewFailureReason(e))
            }
        }
    }

    fun importAndHarmonizeRealWorldSourceForDialog(
        existingNodes: List<LoreNode>,
        existingLinks: List<LoreLink>,
        queryOrUrl: String,
        supplementaryExcerpt: String = "",
        preferredCategory: String? = null
    ) {
        val modelOption = _selectedModel.value
        viewModelScope.launch {
            _dialogRealWorldImportState.value = DialogRealWorldImportUiState.Importing(
                "Downloading outside data from \"$queryOrUrl\"..."
            )
            val sourceExtract = try {
                repository.fetchRealWorldSourceMaterial(queryOrUrl, supplementaryExcerpt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Outside link download failed", e)
                _dialogRealWorldImportState.value = DialogRealWorldImportUiState.Error(
                    message = "Failed to fetch link \"$queryOrUrl\": ${e.localizedMessage ?: e.javaClass.simpleName}",
                    isLinkFetchError = true
                )
                return@launch
            }

            if (!sourceExtract.fetchSucceeded && supplementaryExcerpt.isBlank()) {
                _dialogRealWorldImportState.value = DialogRealWorldImportUiState.Error(
                    message = sourceExtract.fetchFailureReason
                        ?: "Could not extract readable text from \"$queryOrUrl\" for AI review.",
                    isLinkFetchError = true
                )
                return@launch
            }

            _dialogRealWorldImportState.value = DialogRealWorldImportUiState.Importing(
                "Fetched \"${sourceExtract.sourceTitle}\". Running Gemini AI review & canon check (${modelOption.displayTitle})..."
            )

            try {
                val harmonizedResult = aiService.importAndHarmonizeRealWorldSource(
                    modelId = modelOption.modelId,
                    worldName = _selectedWorld.value,
                    existingNodes = existingNodes,
                    existingLinks = existingLinks,
                    sourceTitle = sourceExtract.sourceTitle,
                    sourceSubtitle = sourceExtract.sourceSubtitle,
                    rawSourceExtract = sourceExtract.rawExtract,
                    sourceUrl = sourceExtract.sourceUrl,
                    sourceProvider = sourceExtract.sourceProvider,
                    preferredCategory = preferredCategory
                )

                val draft = harmonizedResult.harmonizedNodeDraft
                val reviewCheck = runCatching {
                    aiService.checkNewNodeConsistency(
                        modelId = modelOption.modelId,
                        worldName = _selectedWorld.value,
                        existingNodes = existingNodes,
                        existingLinks = existingLinks,
                        candidateNodeType = draft.nodeType,
                        candidateTitle = draft.title,
                        candidateSubtitle = draft.subtitle,
                        candidateEraTag = draft.eraTag,
                        candidateStatus = draft.status,
                        candidateTraits = draft.traits,
                        candidateSummary = draft.summary,
                        importedSourceUrl = harmonizedResult.sourceUrl,
                        importedSourceExtract = sourceExtract.rawExtract
                    )
                }.onSuccess { check ->
                    _nodeEntryCheckState.value = NodeEntryCheckUiState.Result(
                        checkResult = check,
                        modelUsed = modelOption.displayTitle
                    )
                }.onFailure { reviewErr ->
                    if (reviewErr is CancellationException) throw reviewErr
                    Log.w(TAG, "Secondary consistency scan after link import failed", reviewErr)
                    _nodeEntryCheckState.value = NodeEntryCheckUiState.Error(
                        aiService.classifyAiReviewFailureReason(reviewErr)
                    )
                }.getOrNull()

                _dialogRealWorldImportState.value = DialogRealWorldImportUiState.Imported(
                    result = harmonizedResult,
                    reviewCheck = reviewCheck,
                    modelUsed = modelOption.displayTitle
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Dialog real-world import timed out", e)
                val reason = aiService.classifyAiReviewFailureReason(e)
                _dialogRealWorldImportState.value = DialogRealWorldImportUiState.FetchedWithAiFailure(
                    extract = sourceExtract,
                    aiFailureReason = reason
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Dialog real-world AI review failed", e)
                val reason = aiService.classifyAiReviewFailureReason(e)
                _dialogRealWorldImportState.value = DialogRealWorldImportUiState.FetchedWithAiFailure(
                    extract = sourceExtract,
                    aiFailureReason = reason
                )
            }
        }
    }

    fun importCapturedOrFileIntoDialog(
        sourceExtract: RealWorldSourceExtract,
        existingNodes: List<LoreNode>,
        existingLinks: List<LoreLink>,
        preferredCategory: String? = null
    ) {
        val modelOption = _selectedModel.value
        viewModelScope.launch {
            if (!sourceExtract.fetchSucceeded) {
                _dialogRealWorldImportState.value = DialogRealWorldImportUiState.Error(
                    message = sourceExtract.fetchFailureReason ?: "Could not read imported source.",
                    isLinkFetchError = true
                )
                return@launch
            }

            _dialogRealWorldImportState.value = DialogRealWorldImportUiState.Importing(
                "Loaded \"${sourceExtract.sourceTitle}\". Running Gemini AI review (${modelOption.displayTitle})..."
            )
            try {
                val harmonizedResult = aiService.importAndHarmonizeRealWorldSource(
                    modelId = modelOption.modelId,
                    worldName = _selectedWorld.value,
                    existingNodes = existingNodes,
                    existingLinks = existingLinks,
                    sourceTitle = sourceExtract.sourceTitle,
                    sourceSubtitle = sourceExtract.sourceSubtitle,
                    rawSourceExtract = sourceExtract.rawExtract,
                    sourceUrl = sourceExtract.sourceUrl,
                    sourceProvider = sourceExtract.sourceProvider,
                    preferredCategory = preferredCategory
                )
                val draft = harmonizedResult.harmonizedNodeDraft
                val reviewCheck = runCatching {
                    aiService.checkNewNodeConsistency(
                        modelId = modelOption.modelId,
                        worldName = _selectedWorld.value,
                        existingNodes = existingNodes,
                        existingLinks = existingLinks,
                        candidateNodeType = draft.nodeType,
                        candidateTitle = draft.title,
                        candidateSubtitle = draft.subtitle,
                        candidateEraTag = draft.eraTag,
                        candidateStatus = draft.status,
                        candidateTraits = draft.traits,
                        candidateSummary = draft.summary,
                        importedSourceUrl = harmonizedResult.sourceUrl,
                        importedSourceExtract = sourceExtract.rawExtract
                    )
                }.onSuccess { check ->
                    _nodeEntryCheckState.value = NodeEntryCheckUiState.Result(
                        checkResult = check,
                        modelUsed = modelOption.displayTitle
                    )
                }.getOrNull()

                _dialogRealWorldImportState.value = DialogRealWorldImportUiState.Imported(
                    result = harmonizedResult,
                    reviewCheck = reviewCheck,
                    modelUsed = modelOption.displayTitle
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Dialog AI review of captured source failed", e)
                _dialogRealWorldImportState.value = DialogRealWorldImportUiState.FetchedWithAiFailure(
                    extract = sourceExtract,
                    aiFailureReason = aiService.classifyAiReviewFailureReason(e)
                )
            }
        }
    }

    fun importLocalFileIntoDialog(
        context: Context,
        uri: Uri,
        existingNodes: List<LoreNode>,
        existingLinks: List<LoreLink>,
        preferredCategory: String? = null
    ) {
        viewModelScope.launch {
            _dialogRealWorldImportState.value = DialogRealWorldImportUiState.Importing("Reading selected document...")
            val extract = repository.readLocalDocumentExtract(context, uri)
            importCapturedOrFileIntoDialog(
                sourceExtract = extract,
                existingNodes = existingNodes,
                existingLinks = existingLinks,
                preferredCategory = preferredCategory
            )
        }
    }

    // --- DEDICATED EXTERNAL SOURCE HUB (PERSONAL WIKIS, GOOGLE DOCS, FANFICTION.NET) ---

    fun fetchExternalSourceForHub(
        queryOrUrl: String,
        supplementaryNotes: String = "",
        preferredSourceKind: ExternalSourceKind = ExternalSourceKind.AUTO
    ) {
        viewModelScope.launch {
            _externalSourceHubState.value = ExternalSourceHubUiState.Working(
                "Fetching ${preferredSourceKind.label} source..."
            )
            try {
                val extract = repository.fetchRealWorldSourceMaterial(
                    queryOrUrl = queryOrUrl,
                    supplementaryNotes = supplementaryNotes,
                    preferredSourceKind = preferredSourceKind
                )
                if (!extract.fetchSucceeded && supplementaryNotes.isBlank()) {
                    val urlLower = extract.sourceUrl.lowercase()
                    val suggestBrowser = urlLower.contains("fanfiction.net") ||
                        urlLower.contains("docs.google.com") ||
                        extract.httpStatusCode == 401 ||
                        extract.httpStatusCode == 403 ||
                        extract.fetchFailureReason.orEmpty().contains("Browser", ignoreCase = true)
                    _externalSourceHubState.value = ExternalSourceHubUiState.Error(
                        message = extract.fetchFailureReason
                            ?: "Could not download readable text from \"${extract.sourceUrl}\".",
                        suggestBrowserFallback = suggestBrowser,
                        failedUrl = extract.sourceUrl
                    )
                } else {
                    _externalSourceHubState.value = ExternalSourceHubUiState.SourceReady(extract)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "External source hub fetch failed", e)
                _externalSourceHubState.value = ExternalSourceHubUiState.Error(
                    message = e.localizedMessage ?: "Failed to fetch external source.",
                    suggestBrowserFallback = queryOrUrl.contains("http", ignoreCase = true),
                    failedUrl = queryOrUrl
                )
            }
        }
    }

    fun importLocalDocumentForHub(context: Context, uri: Uri) {
        viewModelScope.launch {
            _externalSourceHubState.value = ExternalSourceHubUiState.Working("Reading document file...")
            val extract = repository.readLocalDocumentExtract(context, uri)
            if (extract.fetchSucceeded) {
                _externalSourceHubState.value = ExternalSourceHubUiState.SourceReady(extract)
            } else {
                _externalSourceHubState.value = ExternalSourceHubUiState.Error(
                    message = extract.fetchFailureReason ?: "Could not read selected document."
                )
            }
        }
    }

    fun setCapturedBrowserSourceForHub(
        title: String,
        url: String,
        extractedText: String,
        provider: String,
        sourceKind: ExternalSourceKind
    ) {
        val cleanText = extractedText.trim().take(6000)
        if (cleanText.length < 15) {
            _externalSourceHubState.value = ExternalSourceHubUiState.Error(
                message = "No readable story or page text was found on the active page. Navigate to the story chapter, doc, or wiki article first, then tap Capture.",
                suggestBrowserFallback = true,
                failedUrl = url
            )
            return
        }
        _externalSourceHubState.value = ExternalSourceHubUiState.SourceReady(
            RealWorldSourceExtract(
                sourceTitle = title.ifBlank { "Captured Web Lore" },
                sourceSubtitle = "Captured via In-App Browser",
                rawExtract = cleanText,
                sourceUrl = url,
                sourceProvider = provider,
                fetchSucceeded = true,
                sourceKind = sourceKind.name
            )
        )
    }

    fun saveDirectExternalSourceNode(
        extract: RealWorldSourceExtract,
        category: NodeCategory,
        customTitle: String = "",
        existingNodes: List<LoreNode>
    ) {
        viewModelScope.launch {
            _externalSourceHubState.value = ExternalSourceHubUiState.Working("Saving directly to ${_selectedWorld.value}...")
            val finalTitle = customTitle.trim().ifBlank { extract.sourceTitle }.take(100)
            val finalSummary = extract.rawExtract.trim().take(12000)
            val traitsText = buildString {
                append("Source: ${extract.sourceProvider}")
                if (extract.sourceUrl.isNotBlank() && !extract.sourceUrl.startsWith("local://")) {
                    append(" | Link: ${extract.sourceUrl.take(220)}")
                }
            }.take(600)
            val col = existingNodes.size % 3
            val row = existingNodes.size / 3
            val res = repository.createNode(
                worldName = _selectedWorld.value,
                nodeType = category.name,
                title = finalTitle,
                subtitle = extract.sourceSubtitle.ifBlank { extract.sourceProvider }.take(140),
                summary = finalSummary,
                eraTag = when (extract.sourceKind) {
                    ExternalSourceKind.FANFICTION_NET.name -> "Story Import"
                    ExternalSourceKind.GOOGLE_DOCS.name -> "Google Docs"
                    ExternalSourceKind.PERSONAL_WIKI.name -> "Personal Wiki"
                    else -> "External Import"
                },
                traits = traitsText,
                status = "Canon (Imported)",
                canvasX = 220L + (col * 280L),
                canvasY = 200L + (row * 220L),
                colorHex = category.defaultHex
            )
            res.onSuccess { newId ->
                _selectedNodeId.value = newId
                val msg = "Added \"$finalTitle\" (${extract.sourceProvider}) to ${_selectedWorld.value}!"
                _bannerMessage.value = msg
                _externalSourceHubState.value = ExternalSourceHubUiState.SavedSummary(msg)
            }.onFailure { err ->
                _externalSourceHubState.value = ExternalSourceHubUiState.Error(
                    message = "Failed to save node: ${err.localizedMessage ?: "Firestore error"}"
                )
            }
        }
    }

    fun aiHarmonizeAndSaveExternalSourceNode(
        extract: RealWorldSourceExtract,
        existingNodes: List<LoreNode>,
        existingLinks: List<LoreLink>,
        preferredCategory: NodeCategory
    ) {
        val modelOption = _selectedModel.value
        viewModelScope.launch {
            _externalSourceHubState.value = ExternalSourceHubUiState.Working(
                "Harmonizing \"${extract.sourceTitle}\" with ${modelOption.displayTitle}..."
            )
            try {
                val result = aiService.importAndHarmonizeRealWorldSource(
                    modelId = modelOption.modelId,
                    worldName = _selectedWorld.value,
                    existingNodes = existingNodes,
                    existingLinks = existingLinks,
                    sourceTitle = extract.sourceTitle,
                    sourceSubtitle = extract.sourceSubtitle,
                    rawSourceExtract = extract.rawExtract,
                    sourceUrl = extract.sourceUrl,
                    sourceProvider = extract.sourceProvider,
                    preferredCategory = preferredCategory.name
                )
                commitHarmonizedRealWorldImport(
                    result = result,
                    currentNodes = existingNodes,
                    existingLinks = existingLinks,
                    applyPostInputHarmonizations = false
                )
                val msg = "AI Harmonized & added \"${result.harmonizedNodeDraft.title}\" from ${extract.sourceProvider}!"
                _externalSourceHubState.value = ExternalSourceHubUiState.SavedSummary(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI harmonize external source failed", e)
                _externalSourceHubState.value = ExternalSourceHubUiState.Error(
                    message = "${aiService.classifyAiReviewFailureReason(e)}\n\nTip: You can still tap \"Save Directly as Node\" to import without AI."
                )
            }
        }
    }

    fun aiExtractMultiNodeClusterFromExternalSource(
        extract: RealWorldSourceExtract,
        existingNodes: List<LoreNode>,
        existingLinks: List<LoreLink>
    ) {
        val modelOption = _selectedModel.value
        viewModelScope.launch {
            _externalSourceHubState.value = ExternalSourceHubUiState.Working(
                "Extracting cast, locations, & links from \"${extract.sourceTitle}\" (${modelOption.displayTitle})..."
            )
            try {
                val cluster = aiService.extractLoreClusterFromExternalSource(
                    modelId = modelOption.modelId,
                    worldName = _selectedWorld.value,
                    existingNodes = existingNodes,
                    existingLinks = existingLinks,
                    sourceTitle = extract.sourceTitle,
                    sourceUrl = extract.sourceUrl,
                    sourceProvider = extract.sourceProvider,
                    rawSourceText = extract.rawExtract
                )
                commitVividLoreCluster(
                    cluster = cluster,
                    currentNodes = existingNodes,
                    existingLinks = existingLinks,
                    sourceUrl = extract.sourceUrl,
                    sourceProvider = extract.sourceProvider
                )
                val msg = "Extracted ${cluster.expandedNodes.size} nodes & ${cluster.clusterLinks.size} links from \"${extract.sourceTitle}\"!"
                _externalSourceHubState.value = ExternalSourceHubUiState.SavedSummary(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI multi-node source extraction failed", e)
                _externalSourceHubState.value = ExternalSourceHubUiState.Error(
                    message = "${aiService.classifyAiReviewFailureReason(e)}\n\nTip: You can still tap \"Save Directly as Node\" to import the source text immediately."
                )
            }
        }
    }

    fun saveExternalBookmarkLink(
        rawUrl: String,
        customTitle: String = "",
        existingNodes: List<LoreNode>
    ) {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return
        val normalizedUrl = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            else -> "https://$trimmed"
        }

        // Prevent duplicate bookmarks for the exact same URL in the active world
        val duplicate = existingNodes.firstOrNull { node ->
            node.traits.contains(normalizedUrl, ignoreCase = true) ||
                node.summary.contains(normalizedUrl, ignoreCase = true)
        }
        if (duplicate != null) {
            _bannerMessage.value = "Link already saved under \"${duplicate.title}\" in ${_selectedWorld.value}."
            return
        }

        val (kind, providerLabel) = classifyExternalLinkUrl(normalizedUrl)
        val fallbackTitle = normalizedUrl
            .removePrefix("https://")
            .removePrefix("http://")
            .substringAfterLast("/")
            .replace('-', ' ')
            .replace('_', ' ')
            .substringBefore("?")
            .trim()
            .takeIf { it.length >= 3 && !it.all { ch -> ch.isDigit() } }
            ?: providerLabel

        val finalTitle = customTitle.trim().ifBlank { fallbackTitle }.take(100)
        val eraTag = when (kind) {
            ExternalSourceKind.FANFICTION_NET -> "Story Link"
            ExternalSourceKind.GOOGLE_DOCS -> "Google Docs"
            ExternalSourceKind.PERSONAL_WIKI -> "Personal Wiki"
            else -> "External Link"
        }
        val category = when (kind) {
            ExternalSourceKind.FANFICTION_NET -> NodeCategory.TIMELINE_EVENT
            ExternalSourceKind.GOOGLE_DOCS -> NodeCategory.ARTIFACT
            else -> NodeCategory.LOCATION
        }
        val traitsText = appendExternalLinkToTraits("", providerLabel, normalizedUrl)
        val col = existingNodes.size % 3
        val row = existingNodes.size / 3

        viewModelScope.launch {
            val res = repository.createNode(
                worldName = _selectedWorld.value,
                nodeType = category.name,
                title = finalTitle,
                subtitle = "$providerLabel Reference",
                summary = "Saved external reference link ($providerLabel). Open directly in the in-app WebView from the Saved Wikis & Stories sidebar or Wiki tab.",
                eraTag = eraTag,
                traits = traitsText,
                status = "Saved Link",
                canvasX = 200L + (col * 280L),
                canvasY = 180L + (row * 220L),
                colorHex = category.defaultHex
            )
            res.onSuccess { newId ->
                _selectedNodeId.value = newId
                _bannerMessage.value = "Saved \"$finalTitle\" to your Wikis & Stories sidebar!"
            }.onFailure { err ->
                _bannerMessage.value = "Failed to save link: ${err.localizedMessage}"
            }
        }
    }

    // --- GEMINI STORY PROMPT GENERATOR (BACKSTORIES & PLOT TWISTS) ---

    fun clearBrainstormPromptState() {
        _brainstormPromptState.value = BrainstormPromptUiState.Idle
    }

    fun generateBrainstormPrompts(
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        mode: BrainstormPromptMode = BrainstormPromptMode.MIXED,
        focusNode: LoreNode? = null,
        customAngle: String = ""
    ) {
        val modelOption = _selectedModel.value
        val worldName = _selectedWorld.value
        viewModelScope.launch {
            val focusSuffix = focusNode?.let { " around \"${it.title}\"" }.orEmpty()
            _brainstormPromptState.value = BrainstormPromptUiState.Loading(
                "Brainstorming ${mode.label.lowercase()}$focusSuffix with ${modelOption.displayTitle}..."
            )
            try {
                val bundle = aiService.generateBrainstormPrompts(
                    modelId = modelOption.modelId,
                    worldName = worldName,
                    nodes = nodes,
                    links = links,
                    mode = mode,
                    focusNode = focusNode,
                    customAngle = customAngle
                )
                _brainstormPromptState.value = BrainstormPromptUiState.Success(
                    bundle = bundle,
                    modelUsed = modelOption.displayTitle
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini prompt generation timed out", e)
                _brainstormPromptState.value = BrainstormPromptUiState.Error(
                    "Prompt generation timed out after 60 seconds. Please retry or switch to Gemini 3.5 Flash-Lite."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini prompt generation failed", e)
                _brainstormPromptState.value = BrainstormPromptUiState.Error(
                    aiService.classifyAiReviewFailureReason(e)
                )
            }
        }
    }

    fun saveBrainstormIdeaAsLoreNode(
        idea: BrainstormPromptIdea,
        existingNodes: List<LoreNode>
    ) {
        val category = NodeCategory.fromString(idea.suggestedNodeCategory)
        val matchedTarget = idea.involvedNodeTitles.firstNotNullOfOrNull { titleQuery ->
            existingNodes.firstOrNull {
                it.title.equals(titleQuery.trim(), ignoreCase = true) ||
                    it.title.contains(titleQuery.trim(), ignoreCase = true)
            }
        }
        val subtitleLabel = when (idea.promptType) {
            "CHARACTER_BACKSTORY" -> "Backstory Seed"
            "PLOT_TWIST" -> "Plot Twist Hook"
            "SECRET_MOTIVE" -> "Hidden Motive"
            "CONFLICT_HOOK" -> "Escalating Conflict"
            else -> "Brainstorm Seed"
        }
        val summaryText = buildString {
            append(idea.writingPrompt.trim())
            if (idea.narrativePayoff.isNotBlank()) {
                append("\n\nNarrative Payoff: ")
                append(idea.narrativePayoff.trim())
            }
        }.take(2000)

        val traitsText = buildString {
            append("Prompt Type: $subtitleLabel")
            if (idea.involvedNodeTitles.isNotEmpty()) {
                append(" | Tied To: ")
                append(idea.involvedNodeTitles.joinToString(", "))
            }
        }.take(600)

        val relLabel = when (idea.promptType) {
            "CHARACTER_BACKSTORY" -> "backstory of"
            "PLOT_TWIST" -> "twists fate of"
            "SECRET_MOTIVE" -> "hidden motive of"
            "CONFLICT_HOOK" -> "threatens"
            else -> "inspires"
        }
        val relType = when (idea.promptType) {
            "CHARACTER_BACKSTORY" -> "KINSHIP"
            "PLOT_TWIST" -> "CAUSAL_TIMELINE"
            "CONFLICT_HOOK" -> "CONFLICT"
            else -> "LORE_BINDING"
        }

        createLoreNode(
            nodeType = category.name,
            title = idea.headline.take(100),
            subtitle = subtitleLabel,
            summary = summaryText,
            eraTag = "Brainstorm Draft",
            traits = traitsText,
            status = "Draft Twist",
            connectToNodeId = matchedTarget?.id,
            relationLabel = relLabel,
            relationType = relType
        )
    }

    fun applySinglePostInputHarmonization(
        harmonization: PostInputNodeHarmonization,
        currentNodes: List<LoreNode>
    ) {
        viewModelScope.launch {
            val existingNode = currentNodes.firstOrNull {
                it.title.equals(harmonization.existingNodeTitle, ignoreCase = true) ||
                    it.title.contains(harmonization.existingNodeTitle, ignoreCase = true)
            }
            if (existingNode != null) {
                repository.updateNode(
                    existingNode.copy(
                        eraTag = harmonization.updatedEraTag.ifBlank { existingNode.eraTag },
                        traits = harmonization.updatedTraits.ifBlank { existingNode.traits },
                        summary = harmonization.updatedSummary.ifBlank { existingNode.summary }
                    )
                ).onSuccess {
                    _bannerMessage.value = "Harmonized existing node \"${existingNode.title}\" with imported source!"
                }
            }
        }
    }

    fun commitHarmonizedRealWorldImport(
        result: HarmonizedRealWorldImportResult,
        currentNodes: List<LoreNode>,
        existingLinks: List<LoreLink>,
        applyPostInputHarmonizations: Boolean = true
    ) {
        viewModelScope.launch {
            val draft = result.harmonizedNodeDraft
            val category = NodeCategory.fromString(draft.nodeType)
            val primaryTarget = currentNodes.firstOrNull {
                it.title.equals(draft.suggestedTargetTitle, ignoreCase = true) ||
                    it.title.contains(draft.suggestedTargetTitle, ignoreCase = true)
            } ?: currentNodes.firstOrNull()

            val traitsWithLink = appendExternalLinkToTraits(
                existingTraits = draft.traits,
                sourceProvider = result.sourceProvider,
                sourceUrl = result.sourceUrl
            )
            val createRes = repository.createNode(
                worldName = _selectedWorld.value,
                nodeType = category.name,
                title = draft.title,
                subtitle = draft.subtitle,
                summary = draft.summary,
                eraTag = draft.eraTag,
                traits = traitsWithLink,
                status = draft.status,
                canvasX = (180L..640L).random(),
                canvasY = (140L..500L).random(),
                colorHex = category.defaultHex
            )

            createRes.onSuccess { newId ->
                _selectedNodeId.value = newId
                if (primaryTarget != null && primaryTarget.id != newId) {
                    repository.createLink(
                        worldName = _selectedWorld.value,
                        sourceNodeId = newId,
                        targetNodeId = primaryTarget.id,
                        relationLabel = draft.suggestedRelationLabel,
                        relationType = draft.suggestedRelationType,
                        notes = "Harmonized real-world import (${result.sourceProvider}: ${result.sourceTitle})"
                    )
                }

                // Apply additional AI-suggested cross-links
                val updatedNodeList = currentNodes + LoreNode(
                    id = newId,
                    userId = currentUserId,
                    worldName = _selectedWorld.value,
                    nodeType = category.name,
                    title = draft.title,
                    subtitle = draft.subtitle,
                    summary = draft.summary,
                    eraTag = draft.eraTag,
                    traits = draft.traits,
                    status = draft.status
                )
                result.suggestedLinks.forEach { suggestion ->
                    val src = updatedNodeList.firstOrNull {
                        it.title.equals(suggestion.sourceTitle, ignoreCase = true) ||
                            it.title.contains(suggestion.sourceTitle, ignoreCase = true)
                    }
                    val dst = updatedNodeList.firstOrNull {
                        it.title.equals(suggestion.targetTitle, ignoreCase = true) ||
                            it.title.contains(suggestion.targetTitle, ignoreCase = true)
                    }
                    if (src != null && dst != null && src.id != dst.id) {
                        val alreadyLinked = existingLinks.any {
                            (it.sourceNodeId == src.id && it.targetNodeId == dst.id) ||
                                (it.sourceNodeId == dst.id && it.targetNodeId == src.id)
                        }
                        if (!alreadyLinked && !(src.id == newId && dst.id == primaryTarget?.id)) {
                            repository.createLink(
                                worldName = _selectedWorld.value,
                                sourceNodeId = src.id,
                                targetNodeId = dst.id,
                                relationLabel = suggestion.relationLabel,
                                relationType = suggestion.relationType,
                                notes = suggestion.reason
                            )
                        }
                    }
                }

                // Apply Post-Input Node Harmonizations to existing nodes if requested
                var harmonizedExistingCount = 0
                if (applyPostInputHarmonizations && result.existingNodeHarmonizations.isNotEmpty()) {
                    result.existingNodeHarmonizations.forEach { harm ->
                        val targetExisting = currentNodes.firstOrNull {
                            it.title.equals(harm.existingNodeTitle, ignoreCase = true) ||
                                it.title.contains(harm.existingNodeTitle, ignoreCase = true)
                        }
                        if (targetExisting != null) {
                            val upd = repository.updateNode(
                                targetExisting.copy(
                                    eraTag = harm.updatedEraTag.ifBlank { targetExisting.eraTag },
                                    traits = harm.updatedTraits.ifBlank { targetExisting.traits },
                                    summary = harm.updatedSummary.ifBlank { targetExisting.summary }
                                )
                            )
                            if (upd.isSuccess) harmonizedExistingCount++
                        }
                    }
                }

                _bannerMessage.value = if (harmonizedExistingCount > 0) {
                    "Imported \"${draft.title}\" and harmonized $harmonizedExistingCount existing post-input node(s)!"
                } else {
                    "Imported & harmonized \"${draft.title}\" from ${result.sourceProvider}!"
                }
                _aiTaskState.value = AiTaskState.Idle
            }.onFailure { err ->
                _bannerMessage.value = "Failed to commit imported node: ${err.localizedMessage}"
            }
        }
    }

    fun streamAiLorePassage(
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        writerRequest: String
    ) {
        val modelOption = _selectedModel.value
        viewModelScope.launch {
            _aiTaskState.value = AiTaskState.Loading(
                "Streaming with ${modelOption.displayTitle}..."
            )
            val accumulated = StringBuilder()
            try {
                withTimeout(60_000L) {
                    aiService.streamLoreCoWriter(
                        modelId = modelOption.modelId,
                        worldName = _selectedWorld.value,
                        nodes = nodes,
                        links = links,
                        writerRequest = writerRequest
                    ).collect { chunk ->
                        accumulated.append(chunk)
                        _aiTaskState.value = AiTaskState.Streaming(accumulated.toString())
                    }
                }
                val finalOut = accumulated.toString()
                if (finalOut.isNotBlank()) {
                    _aiTaskState.value = AiTaskState.CoWriteSuccess(finalOut, modelOption.displayTitle)
                } else {
                    _aiTaskState.value = AiTaskState.Error("Model returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI streaming timed out", e)
                _aiTaskState.value = AiTaskState.Error("Streaming timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI streaming failed", e)
                _aiTaskState.value = AiTaskState.Error(e.localizedMessage ?: "Streaming generation failed.")
            }
        }
    }

    // --- GEMINI NARRATIVE CONSISTENCY CHAT ---

    fun setChatFocusNode(nodeId: String?) {
        _chatFocusNodeId.value = nodeId
    }

    fun clearWorldChat(worldName: String = _selectedWorld.value) {
        _chatMessagesByWorld.value = _chatMessagesByWorld.value - worldName
    }

    fun sendLoreConsistencyChatMessage(
        userQuestion: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        focusNode: LoreNode? = null
    ) {
        val trimmed = userQuestion.trim()
        if (trimmed.isBlank() || _isChatStreaming.value) return

        val worldKey = _selectedWorld.value
        val modelOption = _selectedModel.value
        val priorHistory = _chatMessagesByWorld.value[worldKey].orEmpty()

        val userMsgId = "usr_${System.nanoTime()}"
        val aiMsgId = "ai_${System.nanoTime() + 1L}"

        val userMsg = LoreChatMessage(
            id = userMsgId,
            isUser = true,
            text = trimmed,
            focusNodeTitle = focusNode?.title
        )
        val placeholderAiMsg = LoreChatMessage(
            id = aiMsgId,
            isUser = false,
            text = "",
            modelUsed = modelOption.displayTitle,
            focusNodeTitle = focusNode?.title,
            isStreaming = true
        )

        _chatMessagesByWorld.value = _chatMessagesByWorld.value + (
            worldKey to (priorHistory + userMsg + placeholderAiMsg)
        )
        _isChatStreaming.value = true

        viewModelScope.launch {
            val accumulated = StringBuilder()
            fun updateAssistantMessage(transform: (LoreChatMessage) -> LoreChatMessage) {
                val currentList = _chatMessagesByWorld.value[worldKey].orEmpty()
                val updated = currentList.map { msg ->
                    if (msg.id == aiMsgId) transform(msg) else msg
                }
                _chatMessagesByWorld.value = _chatMessagesByWorld.value + (worldKey to updated)
            }

            try {
                withTimeout(60_000L) {
                    aiService.streamLoreConsistencyChat(
                        modelId = modelOption.modelId,
                        worldName = worldKey,
                        nodes = nodes,
                        links = links,
                        priorMessages = priorHistory,
                        userQuestion = trimmed,
                        focusNode = focusNode
                    ).collect { chunk ->
                        accumulated.append(chunk)
                        updateAssistantMessage {
                            it.copy(
                                text = accumulated.toString(),
                                isStreaming = true
                            )
                        }
                    }
                }
                val finalResponse = accumulated.toString().trim()
                if (finalResponse.isNotBlank()) {
                    updateAssistantMessage {
                        it.copy(
                            text = finalResponse,
                            isStreaming = false,
                            isError = false
                        )
                    }
                } else {
                    updateAssistantMessage {
                        it.copy(
                            text = "Gemini returned an empty response. Please try asking again.",
                            isStreaming = false,
                            isError = true
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Lore consistency chat timed out", e)
                updateAssistantMessage {
                    it.copy(
                        text = "Request timed out after 60 seconds. Please retry or switch to Gemini 3.5 Flash-Lite.",
                        isStreaming = false,
                        isError = true
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Lore consistency chat failed", e)
                updateAssistantMessage {
                    it.copy(
                        text = e.localizedMessage ?: "Gemini consistency chat failed.",
                        isStreaming = false,
                        isError = true
                    )
                }
            } finally {
                _isChatStreaming.value = false
            }
        }
    }

    fun sendChatPanelConnectionPrompt(
        userInput: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>,
        focusNode: LoreNode? = null
    ) {
        val trimmed = userInput.trim()
        if (trimmed.isBlank() || _isChatStreaming.value) return

        val worldKey = _selectedWorld.value
        val modelOption = _selectedModel.value
        val priorHistory = _chatMessagesByWorld.value[worldKey].orEmpty()

        val userMsgId = "usr_${System.nanoTime()}"
        val aiMsgId = "ai_${System.nanoTime() + 1L}"

        val userMsg = LoreChatMessage(
            id = userMsgId,
            isUser = true,
            text = trimmed,
            focusNodeTitle = focusNode?.title
        )
        val pendingAiMsg = LoreChatMessage(
            id = aiMsgId,
            isUser = false,
            text = "",
            modelUsed = modelOption.displayTitle,
            focusNodeTitle = focusNode?.title,
            isStreaming = true
        )

        _chatMessagesByWorld.value = _chatMessagesByWorld.value + (
            worldKey to (priorHistory + userMsg + pendingAiMsg)
        )
        _isChatStreaming.value = true

        viewModelScope.launch {
            fun updateAssistantMessage(transform: (LoreChatMessage) -> LoreChatMessage) {
                val currentList = _chatMessagesByWorld.value[worldKey].orEmpty()
                val updated = currentList.map { msg ->
                    if (msg.id == aiMsgId) transform(msg) else msg
                }
                _chatMessagesByWorld.value = _chatMessagesByWorld.value + (worldKey to updated)
            }

            try {
                val result = aiService.chatWithConnectionSuggestions(
                    modelId = modelOption.modelId,
                    worldName = worldKey,
                    nodes = nodes,
                    links = links,
                    priorMessages = priorHistory,
                    userInput = trimmed,
                    focusNode = focusNode
                )
                updateAssistantMessage {
                    it.copy(
                        text = result.reply,
                        isStreaming = false,
                        isError = false,
                        suggestedLinks = result.suggestedLinks
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat connection suggestion timed out", e)
                updateAssistantMessage {
                    it.copy(
                        text = aiService.classifyAiReviewFailureReason(e),
                        isStreaming = false,
                        isError = true
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat connection suggestion failed", e)
                updateAssistantMessage {
                    it.copy(
                        text = aiService.classifyAiReviewFailureReason(e),
                        isStreaming = false,
                        isError = true
                    )
                }
            } finally {
                _isChatStreaming.value = false
            }
        }
    }

    fun applyChatSuggestedLink(
        messageId: String,
        suggestion: SuggestedGraphLink,
        currentNodes: List<LoreNode>,
        existingLinks: List<LoreLink>
    ) {
        val src = currentNodes.firstOrNull {
            it.title.equals(suggestion.sourceTitle.trim(), ignoreCase = true)
        } ?: currentNodes.firstOrNull {
            it.title.contains(suggestion.sourceTitle.trim(), ignoreCase = true)
        }
        val dst = currentNodes.firstOrNull {
            it.title.equals(suggestion.targetTitle.trim(), ignoreCase = true)
        } ?: currentNodes.firstOrNull {
            it.title.contains(suggestion.targetTitle.trim(), ignoreCase = true)
        }

        if (src == null || dst == null || src.id == dst.id) {
            _bannerMessage.value = "Could not match both nodes (\"${suggestion.sourceTitle}\" and \"${suggestion.targetTitle}\") in ${_selectedWorld.value}."
            return
        }

        val worldKey = _selectedWorld.value
        val key = suggestion.stableKey()
        val alreadyExists = existingLinks.any {
            (it.sourceNodeId == src.id && it.targetNodeId == dst.id) ||
                (it.sourceNodeId == dst.id && it.targetNodeId == src.id)
        }

        viewModelScope.launch {
            if (!alreadyExists) {
                val res = repository.createLink(
                    worldName = worldKey,
                    sourceNodeId = src.id,
                    targetNodeId = dst.id,
                    relationLabel = suggestion.relationLabel,
                    relationType = suggestion.relationType,
                    notes = suggestion.reason
                )
                if (res.isFailure) {
                    _bannerMessage.value = "Failed to connect nodes: ${res.exceptionOrNull()?.localizedMessage}"
                    return@launch
                }
            }

            val list = _chatMessagesByWorld.value[worldKey].orEmpty()
            val updated = list.map { msg ->
                if (msg.id == messageId) {
                    msg.copy(appliedLinkKeys = msg.appliedLinkKeys + key)
                } else msg
            }
            _chatMessagesByWorld.value = _chatMessagesByWorld.value + (worldKey to updated)
            _bannerMessage.value = if (alreadyExists) {
                "\"${src.title}\" and \"${dst.title}\" are already connected."
            } else {
                "Connected \"${src.title}\" —(${suggestion.relationLabel})→ \"${dst.title}\"!"
            }
        }
    }

    fun applyAllChatSuggestedLinks(
        messageId: String,
        suggestions: List<SuggestedGraphLink>,
        currentNodes: List<LoreNode>,
        existingLinks: List<LoreLink>
    ) {
        val worldKey = _selectedWorld.value
        viewModelScope.launch {
            var createdCount = 0
            val newlyAppliedKeys = mutableSetOf<String>()
            val createdPairs = mutableSetOf<Pair<String, String>>()

            suggestions.forEach { suggestion ->
                val src = currentNodes.firstOrNull {
                    it.title.equals(suggestion.sourceTitle.trim(), ignoreCase = true)
                } ?: currentNodes.firstOrNull {
                    it.title.contains(suggestion.sourceTitle.trim(), ignoreCase = true)
                }
                val dst = currentNodes.firstOrNull {
                    it.title.equals(suggestion.targetTitle.trim(), ignoreCase = true)
                } ?: currentNodes.firstOrNull {
                    it.title.contains(suggestion.targetTitle.trim(), ignoreCase = true)
                }
                if (src != null && dst != null && src.id != dst.id) {
                    val key = suggestion.stableKey()
                    val pairFwd = src.id to dst.id
                    val pairRev = dst.id to src.id
                    val exists = existingLinks.any {
                        (it.sourceNodeId == src.id && it.targetNodeId == dst.id) ||
                            (it.sourceNodeId == dst.id && it.targetNodeId == src.id)
                    } || pairFwd in createdPairs || pairRev in createdPairs

                    if (!exists) {
                        val res = repository.createLink(
                            worldName = worldKey,
                            sourceNodeId = src.id,
                            targetNodeId = dst.id,
                            relationLabel = suggestion.relationLabel,
                            relationType = suggestion.relationType,
                            notes = suggestion.reason
                        )
                        if (res.isSuccess) {
                            createdCount++
                            createdPairs += pairFwd
                            newlyAppliedKeys += key
                        }
                    } else {
                        newlyAppliedKeys += key
                    }
                }
            }

            if (newlyAppliedKeys.isNotEmpty()) {
                val list = _chatMessagesByWorld.value[worldKey].orEmpty()
                val updated = list.map { msg ->
                    if (msg.id == messageId) {
                        msg.copy(appliedLinkKeys = msg.appliedLinkKeys + newlyAppliedKeys)
                    } else msg
                }
                _chatMessagesByWorld.value = _chatMessagesByWorld.value + (worldKey to updated)
            }
            _bannerMessage.value = if (createdCount > 0) {
                "Added $createdCount new AI-suggested node connections to $worldKey!"
            } else {
                "All matched connections are already present on the graph."
            }
        }
    }

    // --- DISCORD ACCOUNT LINKING & WEBHOOK SYNC ---

    fun bindDiscordAccount(
        discordHandle: String,
        discordUserId: String,
        discordGuildName: String,
        discordWebhookUrl: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.connectDiscordAccount(
                discordHandle = discordHandle,
                discordUserId = discordUserId,
                discordGuildName = discordGuildName,
                discordWebhookUrl = discordWebhookUrl
            ).onSuccess {
                _bannerMessage.value = "Discord account @$discordHandle linked to your Google identity!"
                onComplete()
            }.onFailure { err ->
                _bannerMessage.value = "Failed to link Discord account: ${err.localizedMessage}"
            }
        }
    }

    fun unlinkDiscordAccount(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.disconnectDiscordAccount()
                .onSuccess {
                    _bannerMessage.value = "Discord account unlinked."
                    onComplete()
                }
        }
    }

    fun shareWorldDigestToDiscordWebhook(
        webhookUrl: String,
        nodes: List<LoreNode>,
        links: List<LoreLink>
    ) {
        viewModelScope.launch {
            val summaryBody = buildString {
                appendLine("World: **${_selectedWorld.value}** (${nodes.size} Nodes, ${links.size} Connections)")
                nodes.take(6).forEach { node ->
                    appendLine("• [${node.nodeType}] **${node.title}** (${node.eraTag}) — ${node.subtitle}")
                }
            }
            repository.postLoreSummaryToDiscordWebhook(
                webhookUrl = webhookUrl,
                title = "LoreWeaver Codex Sync: ${_selectedWorld.value}",
                contentBody = summaryBody
            ).onSuccess {
                _bannerMessage.value = "Published ${_selectedWorld.value} codex digest to Discord!"
            }.onFailure { err ->
                _bannerMessage.value = "Webhook dispatch error: ${err.localizedMessage}"
            }
        }
    }

    // --- OMNIAIHUB PROVIDER CONFIG, ENCRYPTED KEY VAULT, LIVE DISCOVERY & PKCE ---

    fun updateOmniAiConfig(config: OmniAiConfig) {
        aiService.omniAiHub.updateConfig(config)
        _omniAiConfig.value = config
    }

    fun saveProviderApiKey(provider: OmniAiProvider, rawKey: String): Result<Unit> {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("API key cannot be blank."))
        }
        aiService.omniAiHub.keyVault.saveApiKey(provider, trimmed)
        return if (aiService.omniAiHub.keyVault.hasApiKey(provider)) {
            Result.success(Unit)
        } else {
            Result.failure(
                IllegalStateException("Could not persist encrypted key for ${provider.displayName} in AndroidKeyStore.")
            )
        }
    }

    fun clearProviderApiKey(provider: OmniAiProvider) {
        aiService.omniAiHub.keyVault.clearApiKey(provider)
    }

    fun hasProviderApiKey(provider: OmniAiProvider): Boolean =
        aiService.omniAiHub.keyVault.hasApiKey(provider)

    fun createOpenRouterPkceManager(): OpenRouterLoopbackPkceManager =
        OpenRouterLoopbackPkceManager(keyVault = aiService.omniAiHub.keyVault)

    suspend fun discoverModelsForProvider(
        provider: OmniAiProvider,
        draftConfig: OmniAiConfig
    ): ModelDiscoveryResult = withContext(Dispatchers.IO) {
        aiService.omniAiHub.discoverModels(
            provider = provider,
            configOverride = draftConfig
        )
    }

    suspend fun exchangeOpenRouterPkceCode(
        code: String,
        codeVerifier: String
    ): Result<String> = withContext(Dispatchers.IO) {
        aiService.omniAiHub.exchangeOpenRouterPkceCode(
            code = code,
            codeVerifier = codeVerifier
        )
    }

    suspend fun testOmniAiConnection(
        draftConfig: OmniAiConfig
    ): Pair<OmniAiResult, Long> {
        updateOmniAiConfig(draftConfig)
        val startedAt = System.currentTimeMillis()
        val result = aiService.omniAiHub.generate(
            request = OmniAiRequest(
                systemInstruction = "Reply concisely.",
                userPrompt = "Reply with exactly: LOREWEAVER_OK",
                maxOutputTokens = 32,
                temperature = 0.0
            ),
            configOverride = draftConfig
        )
        val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
        return result to elapsedMs
    }

    companion object {
        fun provideFactory(
            repository: LoreRepository,
            aiService: LoreAiService,
            currentUserId: String,
            displayName: String,
            email: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LoreWeaverViewModel(
                    repository = repository,
                    aiService = aiService,
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                    initialEmail = email
                )
            }
        }
    }
}
