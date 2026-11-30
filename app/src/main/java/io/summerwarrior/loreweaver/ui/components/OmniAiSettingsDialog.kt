package io.summerwarrior.loreweaver.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.summerwarrior.loreweaver.data.ai.ModelDiscoveryResult
import io.summerwarrior.loreweaver.data.ai.OmniAiConfig
import io.summerwarrior.loreweaver.data.ai.OmniAiProvider
import io.summerwarrior.loreweaver.data.ai.OmniAiResult
import io.summerwarrior.loreweaver.data.ai.OpenRouterLoopbackPkceManager
import io.summerwarrior.loreweaver.data.ai.OpenRouterPkceAuthHandle
import io.summerwarrior.loreweaver.data.ai.OpenRouterPkceCodec
import io.summerwarrior.loreweaver.data.ai.OpenRouterPkceExchangeResult
import io.summerwarrior.loreweaver.ui.theme.DimSlateText
import io.summerwarrior.loreweaver.ui.theme.FoundryBorderSubtle
import io.summerwarrior.loreweaver.ui.theme.FoundryCardSurface
import io.summerwarrior.loreweaver.ui.theme.FoundryCyanAccent
import io.summerwarrior.loreweaver.ui.theme.FoundryEmerald
import io.summerwarrior.loreweaver.ui.theme.FoundryGold
import io.summerwarrior.loreweaver.ui.theme.FoundryMagenta
import io.summerwarrior.loreweaver.ui.theme.FoundryObsidianBg
import io.summerwarrior.loreweaver.ui.theme.MutedStarlight
import io.summerwarrior.loreweaver.ui.theme.ParchmentWhite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val OMNI_DIALOG_TAG = "OmniAiSettingsDialog"

internal data class OmniTestOutcome(
    val result: OmniAiResult,
    val latencyMs: Long
)

@Composable
fun OmniAiSettingsDialog(
    initialConfig: OmniAiConfig,
    hasProviderApiKey: (OmniAiProvider) -> Boolean,
    onSaveProviderApiKey: (OmniAiProvider, String) -> Result<Unit>,
    onClearProviderApiKey: (OmniAiProvider) -> Unit,
    onDiscoverModels: suspend (OmniAiProvider, OmniAiConfig) -> ModelDiscoveryResult,
    onCreateOpenRouterPkceManager: () -> OpenRouterLoopbackPkceManager,
    onExchangeOpenRouterPkceCode: suspend (code: String, codeVerifier: String) -> Result<String>,
    onTestConnection: suspend (OmniAiConfig) -> Pair<OmniAiResult, Long>,
    onSaveConfig: (OmniAiConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var draftConfig by remember { mutableStateOf(initialConfig) }
    val selectedProvider = draftConfig.activeProvider

    // Track encrypted key presence reactively per provider without ever loading raw secrets into UI
    val keyPresenceMap = remember {
        mutableStateMapOf<OmniAiProvider, Boolean>().apply {
            OmniAiProvider.entries.forEach { provider ->
                put(provider, hasProviderApiKey(provider))
            }
        }
    }

    var keyFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isDiscoveringModels by remember { mutableStateOf(false) }
    var discoveryResult by remember { mutableStateOf<ModelDiscoveryResult?>(null) }
    var discoverySearchQuery by remember { mutableStateOf("") }

    var isTestingConnection by remember { mutableStateOf(false) }
    var testOutcome by remember { mutableStateOf<OmniTestOutcome?>(null) }

    // OpenRouter 127.0.0.1 PKCE state & manual fallback state
    var activePkceHandle by remember { mutableStateOf<OpenRouterPkceAuthHandle?>(null) }
    var activePkceJob by remember { mutableStateOf<Job?>(null) }
    var pkceStatusMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isExchangingManualPkce by remember { mutableStateOf(false) }
    var manualPkceVerifier by remember { mutableStateOf<String?>(null) }

    fun cancelPendingPkce(reason: String? = null) {
        activePkceHandle?.cancel()
        activePkceHandle = null
        activePkceJob?.cancel()
        activePkceJob = null
        if (reason != null) {
            pkceStatusMessage = false to reason
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activePkceHandle?.cancel()
            activePkceJob?.cancel()
        }
    }

    fun startLoopbackOpenRouterPkce() {
        cancelPendingPkce()
        pkceStatusMessage = null
        activePkceJob = scope.launch {
            val manager = onCreateOpenRouterPkceManager()
            val startResult = withContext(Dispatchers.IO) { manager.startSession() }
            val handle = startResult.getOrElse { err ->
                Log.e(OMNI_DIALOG_TAG, "Failed to start OpenRouter loopback listener", err)
                pkceStatusMessage = false to (err.message ?: "Could not bind 127.0.0.1 callback port.")
                return@launch
            }
            activePkceHandle = handle

            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(handle.authorizeUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                Log.e(OMNI_DIALOG_TAG, "No browser app found to open OpenRouter PKCE URL", e)
                handle.cancel()
                activePkceHandle = null
                pkceStatusMessage = false to "No browser app found to open OpenRouter login."
                return@launch
            } catch (e: RuntimeException) {
                Log.e(OMNI_DIALOG_TAG, "Failed to launch browser for OpenRouter PKCE", e)
                handle.cancel()
                activePkceHandle = null
                pkceStatusMessage = false to "Unable to launch browser: ${e.message ?: "Unknown error"}"
                return@launch
            }

            try {
                when (val exchange = handle.awaitCompletion()) {
                    is OpenRouterPkceExchangeResult.Success -> {
                        keyPresenceMap[OmniAiProvider.OPENROUTER] = hasProviderApiKey(OmniAiProvider.OPENROUTER)
                        pkceStatusMessage = true to "OpenRouter connected (${exchange.maskedKeyPreview}) ✓"
                    }
                    is OpenRouterPkceExchangeResult.Failure -> {
                        pkceStatusMessage = false to exchange.reason
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (activePkceHandle === handle) {
                    activePkceHandle = null
                }
            }
        }
    }

    fun launchManualOpenRouterBrowser() {
        val verifier = OpenRouterPkceCodec.generateCodeVerifier()
        val challenge = OpenRouterPkceCodec.computeCodeChallenge(verifier)
        manualPkceVerifier = verifier
        val manualUrl = OpenRouterPkceCodec.buildManualAuthorizeUrl(challenge)
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(manualUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            pkceStatusMessage = true to "Browser opened. Authorize and paste the returned ?code= below."
        } catch (e: ActivityNotFoundException) {
            Log.e(OMNI_DIALOG_TAG, "No browser found for manual OpenRouter PKCE", e)
            pkceStatusMessage = false to "No browser app installed to launch OpenRouter."
        } catch (e: RuntimeException) {
            Log.e(OMNI_DIALOG_TAG, "Failed to launch manual OpenRouter browser", e)
            pkceStatusMessage = false to "Could not open browser: ${e.message ?: "Unknown error"}"
        }
    }

    Dialog(
        onDismissRequest = {
            cancelPendingPkce()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = FoundryObsidianBg,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, FoundryCyanAccent.copy(alpha = 0.45f)),
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 620.dp)
                .heightIn(max = 780.dp)
                .testTag("omni_ai_settings_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                .background(FoundryCyanAccent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Hub,
                                contentDescription = "OmniAiHub Engine",
                                tint = FoundryCyanAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "AI Engine (OmniAiHub)",
                                style = MaterialTheme.typography.titleMedium,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${selectedProvider.displayName} · ${draftConfig.selectedModelFor(selectedProvider).ifBlank { "Auto" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = FoundryCyanAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            cancelPendingPkce()
                            onDismiss()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("omni_ai_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close AI Engine settings",
                            tint = MutedStarlight
                        )
                    }
                }

                HorizontalDivider(color = FoundryBorderSubtle)

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Provider Picker Card
                    OmniProviderPickerCard(
                        selectedProvider = selectedProvider,
                        keyPresenceMap = keyPresenceMap,
                        onSelectProvider = { provider ->
                            if (provider != selectedProvider) {
                                draftConfig = draftConfig.withActiveProvider(provider)
                                keyFeedback = null
                                discoveryResult = null
                                discoverySearchQuery = ""
                                testOutcome = null
                            }
                        }
                    )

                    // 2. Contextual Credentials / Endpoint Card
                    OmniCredentialsAndEndpointCard(
                        selectedProvider = selectedProvider,
                        draftConfig = draftConfig,
                        hasSavedKey = keyPresenceMap[selectedProvider] == true,
                        keyFeedback = keyFeedback,
                        activePkcePort = activePkceHandle?.loopbackPort,
                        pkceStatusMessage = pkceStatusMessage,
                        hasManualPkceVerifier = manualPkceVerifier != null,
                        isExchangingManualPkce = isExchangingManualPkce,
                        onSaveApiKey = { rawKey ->
                            onSaveProviderApiKey(selectedProvider, rawKey)
                                .onSuccess {
                                    keyPresenceMap[selectedProvider] = hasProviderApiKey(selectedProvider)
                                    keyFeedback = true to "Encrypted & saved in AndroidKeyStore ✓"
                                }
                                .onFailure { err ->
                                    Log.w(OMNI_DIALOG_TAG, "Failed to save key for ${selectedProvider.name}", err)
                                    keyFeedback = false to (err.message ?: "Could not save API key.")
                                }
                        },
                        onClearApiKey = {
                            onClearProviderApiKey(selectedProvider)
                            keyPresenceMap[selectedProvider] = hasProviderApiKey(selectedProvider)
                            keyFeedback = true to "Cleared stored key for ${selectedProvider.displayName}."
                        },
                        onStartLoopbackPkce = { startLoopbackOpenRouterPkce() },
                        onCancelLoopbackPkce = { cancelPendingPkce("Cancelled OpenRouter 127.0.0.1 PKCE wait.") },
                        onOpenManualPkceBrowser = { launchManualOpenRouterBrowser() },
                        onExchangeManualPkceCode = { pastedCode ->
                            val verifier = manualPkceVerifier
                            if (verifier.isNullOrBlank()) {
                                pkceStatusMessage = false to "Tap 'Open Browser (No Loopback)' first to generate a PKCE verifier."
                            } else {
                                scope.launch {
                                    isExchangingManualPkce = true
                                    try {
                                        onExchangeOpenRouterPkceCode(pastedCode, verifier)
                                            .onSuccess { masked ->
                                                keyPresenceMap[OmniAiProvider.OPENROUTER] =
                                                    hasProviderApiKey(OmniAiProvider.OPENROUTER)
                                                manualPkceVerifier = null
                                                pkceStatusMessage = true to "OpenRouter key minted ($masked) ✓"
                                            }
                                            .onFailure { err ->
                                                Log.w(OMNI_DIALOG_TAG, "Manual PKCE exchange failed", err)
                                                pkceStatusMessage = false to (err.message ?: "Code exchange failed.")
                                            }
                                    } finally {
                                        isExchangingManualPkce = false
                                    }
                                }
                            }
                        },
                        onUpdateLocalBaseUrl = { newUrl ->
                            draftConfig = draftConfig.copy(localBaseUrl = newUrl)
                        },
                        onSelectLocalPreset = { preset ->
                            draftConfig = draftConfig.withLocalPreset(preset)
                        }
                    )

                    // 3. Explicit Model Choice & Real /v1/models Discovery Card
                    if (selectedProvider != OmniAiProvider.OFFLINE) {
                        OmniModelSelectionAndDiscoveryCard(
                            selectedProvider = selectedProvider,
                            selectedModelId = draftConfig.selectedModelFor(selectedProvider),
                            isDiscovering = isDiscoveringModels,
                            discoveryResult = discoveryResult,
                            searchQuery = discoverySearchQuery,
                            onSearchQueryChange = { discoverySearchQuery = it },
                            onModelIdChange = { newModel ->
                                draftConfig = draftConfig.withSelectedModel(selectedProvider, newModel)
                            },
                            onDiscoverClick = {
                                scope.launch {
                                    isDiscoveringModels = true
                                    discoveryResult = null
                                    try {
                                        discoveryResult = onDiscoverModels(selectedProvider, draftConfig)
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        Log.e(OMNI_DIALOG_TAG, "Model discovery threw exception", e)
                                        discoveryResult = ModelDiscoveryResult.Failure(
                                            reason = e.message ?: "Model discovery failed."
                                        )
                                    } finally {
                                        isDiscoveringModels = false
                                    }
                                }
                            }
                        )
                    }

                    // 4. Budget & Resilience Card
                    OmniBudgetAndResilienceCard(
                        lowTokenMode = draftConfig.lowTokenMicroPromptMode,
                        allowOfflineFallback = draftConfig.allowOfflineFallbackOnError,
                        onLowTokenChange = { enabled ->
                            draftConfig = draftConfig.copy(lowTokenMicroPromptMode = enabled)
                        },
                        onOfflineFallbackChange = { enabled ->
                            draftConfig = draftConfig.copy(allowOfflineFallbackOnError = enabled)
                        }
                    )

                    // Live Connection Test Result Card (only visible after real test)
                    testOutcome?.let { outcome ->
                        OmniConnectionTestBanner(outcome = outcome)
                    }
                }

                HorizontalDivider(color = FoundryBorderSubtle)

                // 5. Footer Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                isTestingConnection = true
                                testOutcome = null
                                try {
                                    val (result, latencyMs) = onTestConnection(draftConfig)
                                    testOutcome = OmniTestOutcome(result = result, latencyMs = latencyMs)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Log.e(OMNI_DIALOG_TAG, "Connection test failed unexpectedly", e)
                                    testOutcome = OmniTestOutcome(
                                        result = OmniAiResult.Failure(
                                            provider = draftConfig.activeProvider,
                                            reason = e.message ?: "Connection test failed."
                                        ),
                                        latencyMs = 0L
                                    )
                                } finally {
                                    isTestingConnection = false
                                }
                            }
                        },
                        enabled = !isTestingConnection,
                        border = BorderStroke(1.dp, FoundryCyanAccent.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = FoundryCyanAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("omni_ai_test_connection_button")
                    ) {
                        if (isTestingConnection) {
                            CircularProgressIndicator(
                                color = FoundryCyanAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Testing...")
                        } else {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test Connection", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Button(
                        onClick = {
                            cancelPendingPkce()
                            onSaveConfig(draftConfig)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FoundryCyanAccent,
                            contentColor = FoundryObsidianBg
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("omni_ai_save_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Save & Close",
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

@Composable
private fun OmniProviderPickerCard(
    selectedProvider: OmniAiProvider,
    keyPresenceMap: Map<OmniAiProvider, Boolean>,
    onSelectProvider: (OmniAiProvider) -> Unit
) {
    Surface(
        color = FoundryCardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, FoundryBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Memory,
                    contentDescription = null,
                    tint = FoundryCyanAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "AI Provider Engine",
                    style = MaterialTheme.typography.labelLarge,
                    color = ParchmentWhite,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OmniAiProvider.entries.forEach { provider ->
                    val isSelected = provider == selectedProvider
                    val hasKey = keyPresenceMap[provider] == true
                    val borderColor = when {
                        isSelected -> FoundryCyanAccent
                        provider.requiresApiKey && hasKey -> FoundryEmerald.copy(alpha = 0.55f)
                        else -> FoundryBorderSubtle
                    }
                    Surface(
                        color = if (isSelected) FoundryCyanAccent.copy(alpha = 0.14f) else FoundryObsidianBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectProvider(provider) }
                            .testTag("omni_provider_chip_${provider.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = shortProviderLabel(provider),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) FoundryCyanAccent else ParchmentWhite,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                            if (provider.requiresApiKey) {
                                Icon(
                                    imageVector = if (hasKey) Icons.Default.Lock else Icons.Default.ErrorOutline,
                                    contentDescription = if (hasKey) "Encrypted key saved" else "Key required",
                                    tint = if (hasKey) FoundryEmerald else FoundryGold,
                                    modifier = Modifier.size(14.dp)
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
private fun OmniBudgetAndResilienceCard(
    lowTokenMode: Boolean,
    allowOfflineFallback: Boolean,
    onLowTokenChange: (Boolean) -> Unit,
    onOfflineFallbackChange: (Boolean) -> Unit
) {
    Surface(
        color = FoundryCardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, FoundryBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Budget & Resilience",
                style = MaterialTheme.typography.labelLarge,
                color = ParchmentWhite,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Low-Token Micro-Prompt Mode",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ParchmentWhite,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Caps context ≤ 2,400 chars & output ≤ 450 tokens for local/low-credit models",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedStarlight
                    )
                }
                Switch(
                    checked = lowTokenMode,
                    onCheckedChange = onLowTokenChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = FoundryObsidianBg,
                        checkedTrackColor = FoundryCyanAccent,
                        uncheckedTrackColor = FoundryObsidianBg,
                        uncheckedBorderColor = FoundryBorderSubtle
                    ),
                    modifier = Modifier.testTag("omni_low_token_switch")
                )
            }

            HorizontalDivider(color = FoundryBorderSubtle.copy(alpha = 0.7f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Auto-Fallback to Offline Advisor on Error",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ParchmentWhite,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Uses deterministic local continuity & draft advisor if offline or rate-limited",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedStarlight
                    )
                }
                Switch(
                    checked = allowOfflineFallback,
                    onCheckedChange = onOfflineFallbackChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = FoundryObsidianBg,
                        checkedTrackColor = FoundryEmerald,
                        uncheckedTrackColor = FoundryObsidianBg,
                        uncheckedBorderColor = FoundryBorderSubtle
                    ),
                    modifier = Modifier.testTag("omni_offline_fallback_switch")
                )
            }
        }
    }
}

@Composable
private fun OmniConnectionTestBanner(outcome: OmniTestOutcome) {
    val result = outcome.result
    val isSuccess = result is OmniAiResult.Success
    val accent = when {
        result is OmniAiResult.Success && result.usedOfflineFallback -> FoundryGold
        isSuccess -> FoundryEmerald
        else -> FoundryMagenta
    }
    Surface(
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("omni_connection_test_result")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                val header = when (result) {
                    is OmniAiResult.Success -> {
                        val fbTag = if (result.usedOfflineFallback) " (Offline Fallback)" else ""
                        "${shortProviderLabel(result.providerUsed)} · ${result.modelUsed} · ${outcome.latencyMs} ms$fbTag"
                    }
                    is OmniAiResult.Failure -> {
                        val codePart = result.httpCode?.let { " (HTTP $it)" }.orEmpty()
                        "${shortProviderLabel(result.provider)} Failed$codePart · ${outcome.latencyMs} ms"
                    }
                }
                Text(
                    text = header,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }
            val snippet = when (result) {
                is OmniAiResult.Success -> result.text.replace('\n', ' ').take(180)
                is OmniAiResult.Failure -> result.reason
            }
            Text(
                text = snippet,
                style = MaterialTheme.typography.bodySmall,
                color = ParchmentWhite
            )
            if (result is OmniAiResult.Success && !result.usedOfflineFallback) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDone,
                        contentDescription = null,
                        tint = DimSlateText,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Verified live round-trip",
                        style = MaterialTheme.typography.labelSmall,
                        color = DimSlateText
                    )
                }
            }
        }
    }
}

internal fun shortProviderLabel(provider: OmniAiProvider): String = when (provider) {
    OmniAiProvider.FIREBASE_STUDIO -> "Firebase AI"
    OmniAiProvider.OPENROUTER -> "OpenRouter"
    OmniAiProvider.DIRECT_GEMINI -> "Direct Gemini"
    OmniAiProvider.ANTHROPIC_CLAUDE -> "Claude"
    OmniAiProvider.OPENAI -> "OpenAI"
    OmniAiProvider.LOCAL_OPENAI_COMPAT -> "Local LAN"
    OmniAiProvider.OFFLINE -> "Offline"
}
