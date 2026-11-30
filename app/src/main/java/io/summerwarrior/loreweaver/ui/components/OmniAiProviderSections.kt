package io.summerwarrior.loreweaver.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.summerwarrior.loreweaver.data.ai.DiscoveredAiModel
import io.summerwarrior.loreweaver.data.ai.LocalEndpointPreset
import io.summerwarrior.loreweaver.data.ai.ModelDiscoveryResult
import io.summerwarrior.loreweaver.data.ai.OmniAiConfig
import io.summerwarrior.loreweaver.data.ai.OmniAiProvider
import io.summerwarrior.loreweaver.data.ai.OmniEndpointValidator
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

@Composable
internal fun OmniCredentialsAndEndpointCard(
    selectedProvider: OmniAiProvider,
    draftConfig: OmniAiConfig,
    hasSavedKey: Boolean,
    keyFeedback: Pair<Boolean, String>?,
    activePkcePort: Int?,
    pkceStatusMessage: Pair<Boolean, String>?,
    hasManualPkceVerifier: Boolean,
    isExchangingManualPkce: Boolean,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onStartLoopbackPkce: () -> Unit,
    onCancelLoopbackPkce: () -> Unit,
    onOpenManualPkceBrowser: () -> Unit,
    onExchangeManualPkceCode: (String) -> Unit,
    onUpdateLocalBaseUrl: (String) -> Unit,
    onSelectLocalPreset: (LocalEndpointPreset) -> Unit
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
            when (selectedProvider) {
                OmniAiProvider.FIREBASE_STUDIO -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = FoundryEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Built-in Firebase AI Logic",
                            style = MaterialTheme.typography.labelLarge,
                            color = FoundryEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Zero API key required. Uses LoreWeaver's integrated Firebase AI Logic backend with structured JSON schemas and streaming.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedStarlight
                    )
                }

                OmniAiProvider.OFFLINE -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = FoundryCyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "100% Offline Deterministic Continuity Mode",
                            style = MaterialTheme.typography.labelLarge,
                            color = FoundryCyanAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Zero network traffic and zero API keys needed. Runs local graph diagnostics (orphan detection, duplicate titles, missing eras, and mention-based link discovery).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedStarlight
                    )
                }

                OmniAiProvider.LOCAL_OPENAI_COMPAT -> {
                    LocalEndpointSection(
                        baseUrl = draftConfig.localBaseUrl,
                        hasSavedKey = hasSavedKey,
                        keyFeedback = keyFeedback,
                        onUpdateLocalBaseUrl = onUpdateLocalBaseUrl,
                        onSelectLocalPreset = onSelectLocalPreset,
                        onSaveApiKey = onSaveApiKey,
                        onClearApiKey = onClearApiKey
                    )
                }

                OmniAiProvider.OPENROUTER,
                OmniAiProvider.DIRECT_GEMINI,
                OmniAiProvider.ANTHROPIC_CLAUDE,
                OmniAiProvider.OPENAI -> {
                    CloudKeySection(
                        provider = selectedProvider,
                        hasSavedKey = hasSavedKey,
                        keyFeedback = keyFeedback,
                        onSaveApiKey = onSaveApiKey,
                        onClearApiKey = onClearApiKey
                    )
                    if (selectedProvider == OmniAiProvider.OPENROUTER) {
                        HorizontalDivider(color = FoundryBorderSubtle)
                        OpenRouterPkceConnectBox(
                            activePkcePort = activePkcePort,
                            pkceStatusMessage = pkceStatusMessage,
                            hasManualPkceVerifier = hasManualPkceVerifier,
                            isExchangingManualPkce = isExchangingManualPkce,
                            onStartLoopbackPkce = onStartLoopbackPkce,
                            onCancelLoopbackPkce = onCancelLoopbackPkce,
                            onOpenManualPkceBrowser = onOpenManualPkceBrowser,
                            onExchangeManualPkceCode = onExchangeManualPkceCode
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudKeySection(
    provider: OmniAiProvider,
    hasSavedKey: Boolean,
    keyFeedback: Pair<Boolean, String>?,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    isOptional: Boolean = false
) {
    // Never pre-fill with a previously saved raw secret
    var typedKey by remember(provider) { mutableStateOf("") }
    var revealTypedKey by remember(provider) { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            color = (if (hasSavedKey) FoundryEmerald else if (isOptional) FoundryCyanAccent else FoundryGold)
                .copy(alpha = 0.14f),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(
                1.dp,
                if (hasSavedKey) FoundryEmerald else if (isOptional) FoundryCyanAccent else FoundryGold
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (hasSavedKey) Icons.Default.CheckCircle else Icons.Default.Key,
                    contentDescription = null,
                    tint = if (hasSavedKey) FoundryEmerald else if (isOptional) FoundryCyanAccent else FoundryGold,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = when {
                        hasSavedKey -> "Key Encrypted in AndroidKeyStore ✓"
                        isOptional -> "Optional Bearer Token"
                        else -> "API Key Required"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasSavedKey) FoundryEmerald else if (isOptional) FoundryCyanAccent else FoundryGold,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (hasSavedKey) {
            OutlinedButton(
                onClick = {
                    typedKey = ""
                    onClearApiKey()
                },
                border = BorderStroke(1.dp, FoundryMagenta.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = FoundryMagenta),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("omni_clear_key_button")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clear Key", style = MaterialTheme.typography.labelSmall)
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = typedKey,
            onValueChange = { typedKey = it },
            label = {
                Text(
                    if (isOptional) "Optional Bearer Token"
                    else if (hasSavedKey) "Replace ${shortProviderLabel(provider)} API Key"
                    else "Enter ${shortProviderLabel(provider)} API Key"
                )
            },
            placeholder = {
                Text(
                    if (hasSavedKey) "Stored securely (type new key to replace)"
                    else "Paste API key..."
                )
            },
            singleLine = true,
            visualTransformation = if (revealTypedKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(
                    onClick = { revealTypedKey = !revealTypedKey },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("omni_key_visibility_toggle")
                ) {
                    Icon(
                        imageVector = if (revealTypedKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (revealTypedKey) "Hide key" else "Show key",
                        tint = MutedStarlight
                    )
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FoundryCyanAccent,
                unfocusedBorderColor = FoundryBorderSubtle,
                focusedTextColor = ParchmentWhite,
                unfocusedTextColor = ParchmentWhite,
                focusedLabelColor = FoundryCyanAccent,
                unfocusedLabelColor = MutedStarlight
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("omni_api_key_input")
        )

        Button(
            onClick = {
                val candidate = typedKey.trim()
                if (candidate.isNotEmpty()) {
                    onSaveApiKey(candidate)
                    typedKey = ""
                    revealTypedKey = false
                }
            },
            enabled = typedKey.trim().isNotEmpty(),
            colors = ButtonDefaults.buttonColors(
                containerColor = FoundryCyanAccent,
                contentColor = FoundryObsidianBg
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .heightIn(min = 52.dp)
                .testTag("omni_save_key_button")
        ) {
            Text("Save Key", fontWeight = FontWeight.Bold)
        }
    }

    keyFeedback?.let { (ok, message) ->
        Text(
            text = message,
            style = MaterialTheme.typography.labelSmall,
            color = if (ok) FoundryEmerald else FoundryMagenta
        )
    }
}

@Composable
private fun OpenRouterPkceConnectBox(
    activePkcePort: Int?,
    pkceStatusMessage: Pair<Boolean, String>?,
    hasManualPkceVerifier: Boolean,
    isExchangingManualPkce: Boolean,
    onStartLoopbackPkce: () -> Unit,
    onCancelLoopbackPkce: () -> Unit,
    onOpenManualPkceBrowser: () -> Unit,
    onExchangeManualPkceCode: (String) -> Unit
) {
    var showManualFallback by remember { mutableStateOf(false) }
    var manualCodeInput by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.VpnKey,
                contentDescription = null,
                tint = FoundryCyanAccent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "OpenRouter OAuth PKCE Connect",
                style = MaterialTheme.typography.labelLarge,
                color = ParchmentWhite,
                fontWeight = FontWeight.Bold
            )
        }

        if (activePkcePort != null) {
            Surface(
                color = FoundryGold.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, FoundryGold.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("omni_pkce_waiting_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        CircularProgressIndicator(
                            color = FoundryGold,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Waiting for 127.0.0.1:$activePkcePort callback...",
                            style = MaterialTheme.typography.labelMedium,
                            color = FoundryGold,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    OutlinedButton(
                        onClick = onCancelLoopbackPkce,
                        border = BorderStroke(1.dp, FoundryMagenta.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = FoundryMagenta),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("omni_pkce_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                }
            }
        } else {
            Button(
                onClick = onStartLoopbackPkce,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FoundryCyanAccent.copy(alpha = 0.18f),
                    contentColor = FoundryCyanAccent
                ),
                border = BorderStroke(1.dp, FoundryCyanAccent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("omni_pkce_connect_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Connect OpenRouter (127.0.0.1 PKCE)",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Expandable Manual PKCE Code Fallback
        Surface(
            color = FoundryObsidianBg,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, FoundryBorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { showManualFallback = !showManualFallback }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("omni_pkce_manual_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Manual PKCE Code Fallback",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedStarlight,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = if (showManualFallback) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (showManualFallback) "Collapse manual fallback" else "Expand manual fallback",
                        tint = MutedStarlight
                    )
                }

                AnimatedVisibility(visible = showManualFallback) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenManualPkceBrowser,
                            border = BorderStroke(1.dp, FoundryGold.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = FoundryGold),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("omni_pkce_manual_browser_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Browser (No Loopback)")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = manualCodeInput,
                                onValueChange = { manualCodeInput = it },
                                label = { Text("Authorization Code") },
                                placeholder = { Text("Paste ?code= value...") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FoundryCyanAccent,
                                    unfocusedBorderColor = FoundryBorderSubtle,
                                    focusedTextColor = ParchmentWhite,
                                    unfocusedTextColor = ParchmentWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("omni_pkce_manual_code_input")
                            )
                            Button(
                                onClick = {
                                    val code = manualCodeInput.trim()
                                    if (code.isNotEmpty()) {
                                        onExchangeManualPkceCode(code)
                                        manualCodeInput = ""
                                    }
                                },
                                enabled = !isExchangingManualPkce && manualCodeInput.trim().isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FoundryEmerald,
                                    contentColor = FoundryObsidianBg
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("omni_pkce_exchange_code_button")
                            ) {
                                if (isExchangingManualPkce) {
                                    CircularProgressIndicator(
                                        color = FoundryObsidianBg,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text("Exchange Code", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (!hasManualPkceVerifier) {
                            Text(
                                text = "Step 1: Open Browser (No Loopback). Step 2: Paste the returned code and tap Exchange Code.",
                                style = MaterialTheme.typography.labelSmall,
                                color = DimSlateText
                            )
                        }
                    }
                }
            }
        }

        pkceStatusMessage?.let { (ok, msg) ->
            Text(
                text = msg,
                style = MaterialTheme.typography.labelSmall,
                color = if (ok) FoundryEmerald else FoundryMagenta
            )
        }
    }
}

@Composable
private fun LocalEndpointSection(
    baseUrl: String,
    hasSavedKey: Boolean,
    keyFeedback: Pair<Boolean, String>?,
    onUpdateLocalBaseUrl: (String) -> Unit,
    onSelectLocalPreset: (LocalEndpointPreset) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit
) {
    val normalized = OmniEndpointValidator.normalizeOpenAiCompatBaseUrl(baseUrl)
    val validationResult = OmniEndpointValidator.validateLocalEndpointBaseUrl(normalized)
    val hostAllowed = OmniEndpointValidator.isAllowedLocalCleartextHost(normalized)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Lan,
            contentDescription = null,
            tint = FoundryCyanAccent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "Local OpenAI-Compatible Endpoint",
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
        LocalEndpointPreset.entries.forEach { preset ->
            val isActivePreset = normalized.equals(preset.defaultBaseUrl, ignoreCase = true)
            Surface(
                color = if (isActivePreset) FoundryCyanAccent.copy(alpha = 0.16f) else FoundryObsidianBg,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (isActivePreset) FoundryCyanAccent else FoundryBorderSubtle
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectLocalPreset(preset) }
                    .testTag("omni_local_preset_${preset.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isActivePreset) FoundryCyanAccent else ParchmentWhite,
                        fontWeight = if (isActivePreset) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }

    OutlinedTextField(
        value = baseUrl,
        onValueChange = onUpdateLocalBaseUrl,
        label = { Text("Base URL (e.g. http://127.0.0.1:8080/v1)") },
        singleLine = true,
        isError = validationResult.isFailure,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = if (validationResult.isSuccess) FoundryCyanAccent else FoundryMagenta,
            unfocusedBorderColor = if (validationResult.isSuccess) FoundryBorderSubtle else FoundryMagenta,
            focusedTextColor = ParchmentWhite,
            unfocusedTextColor = ParchmentWhite
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("omni_local_base_url_input")
    )

    if (validationResult.isSuccess && hostAllowed) {
        Text(
            text = "Loopback / Private RFC-1918 LAN host verified ✓ ($normalized)",
            style = MaterialTheme.typography.labelSmall,
            color = FoundryEmerald
        )
    } else {
        Text(
            text = validationResult.exceptionOrNull()?.message
                ?: "Cleartext HTTP is restricted to loopback (127.0.0.1/localhost) or private LAN IPs (10.x, 172.16-31.x, 192.168.x).",
            style = MaterialTheme.typography.labelSmall,
            color = FoundryGold
        )
    }

    HorizontalDivider(color = FoundryBorderSubtle.copy(alpha = 0.7f))

    CloudKeySection(
        provider = OmniAiProvider.LOCAL_OPENAI_COMPAT,
        hasSavedKey = hasSavedKey,
        keyFeedback = keyFeedback,
        onSaveApiKey = onSaveApiKey,
        onClearApiKey = onClearApiKey,
        isOptional = true
    )
}

@Composable
internal fun OmniModelSelectionAndDiscoveryCard(
    selectedProvider: OmniAiProvider,
    selectedModelId: String,
    isDiscovering: Boolean,
    discoveryResult: ModelDiscoveryResult?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onModelIdChange: (String) -> Unit,
    onDiscoverClick: () -> Unit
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
                text = "Model Selection & Live Discovery",
                style = MaterialTheme.typography.labelLarge,
                color = ParchmentWhite,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = selectedModelId,
                onValueChange = onModelIdChange,
                label = { Text("Selected Model ID") },
                placeholder = { Text("Type exact model ID or discover below...") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FoundryCyanAccent,
                    unfocusedBorderColor = FoundryBorderSubtle,
                    focusedTextColor = ParchmentWhite,
                    unfocusedTextColor = ParchmentWhite,
                    focusedLabelColor = FoundryCyanAccent,
                    unfocusedLabelColor = MutedStarlight
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("omni_selected_model_input")
            )

            OutlinedButton(
                onClick = onDiscoverClick,
                enabled = !isDiscovering,
                border = BorderStroke(1.dp, FoundryCyanAccent.copy(alpha = 0.75f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = FoundryCyanAccent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("omni_discover_models_button")
            ) {
                if (isDiscovering) {
                    CircularProgressIndicator(
                        color = FoundryCyanAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Querying live models...")
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (selectedProvider == OmniAiProvider.DIRECT_GEMINI) {
                            "Discover Live Models (/v1beta/models)"
                        } else {
                            "Discover Live Models (/v1/models)"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            when (discoveryResult) {
                is ModelDiscoveryResult.Success -> {
                    val models = discoveryResult.models
                    if (models.size > 6) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Filter ${models.size} discovered models...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MutedStarlight,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FoundryCyanAccent,
                                unfocusedBorderColor = FoundryBorderSubtle,
                                focusedTextColor = ParchmentWhite,
                                unfocusedTextColor = ParchmentWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("omni_model_search_input")
                        )
                    }

                    val filtered = remember(models, searchQuery) {
                        val q = searchQuery.trim()
                        if (q.isEmpty()) models
                        else models.filter {
                            it.id.contains(q, ignoreCase = true) ||
                                it.displayName.contains(q, ignoreCase = true)
                        }
                    }

                    Text(
                        text = "Showing ${filtered.size} of ${models.size} live models (tap to select)",
                        style = MaterialTheme.typography.labelSmall,
                        color = FoundryEmerald
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .testTag("omni_discovered_models_list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.id }) { model ->
                            DiscoveredModelRow(
                                model = model,
                                isSelected = model.id == selectedModelId.trim(),
                                onClick = { onModelIdChange(model.id) }
                            )
                        }
                    }
                }

                is ModelDiscoveryResult.Failure -> {
                    Surface(
                        color = FoundryMagenta.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, FoundryMagenta.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("omni_discovery_error_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = FoundryMagenta,
                                modifier = Modifier.size(18.dp)
                            )
                            val codeSuffix = discoveryResult.httpCode?.let { " [HTTP $it]" }.orEmpty()
                            Text(
                                text = "${discoveryResult.reason}$codeSuffix",
                                style = MaterialTheme.typography.labelSmall,
                                color = ParchmentWhite
                            )
                        }
                    }
                }

                null -> Unit
            }
        }
    }
}

@Composable
private fun DiscoveredModelRow(
    model: DiscoveredAiModel,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (isSelected) FoundryCyanAccent.copy(alpha = 0.15f) else FoundryObsidianBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (isSelected) FoundryCyanAccent else FoundryBorderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = model.id,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) FoundryCyanAccent else ParchmentWhite,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (model.displayName.isNotBlank() && model.displayName != model.id) {
                    Text(
                        text = model.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedStarlight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            model.contextLength?.let { ctx ->
                val ctxLabel = if (ctx >= 1000) "${ctx / 1000}k ctx" else "$ctx ctx"
                Surface(
                    color = FoundryCardSurface,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, FoundryBorderSubtle)
                ) {
                    Text(
                        text = ctxLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = FoundryCyanAccent,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}
