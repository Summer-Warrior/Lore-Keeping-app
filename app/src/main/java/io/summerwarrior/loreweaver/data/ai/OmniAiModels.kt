package io.summerwarrior.loreweaver.data.ai

/**
 * Pure-Kotlin OmniAiHub provider, local-endpoint preset, model-discovery, and request/result
 * contracts.
 *
 * Intentionally free of `android.*` and `org.json.*` imports so these models compile and run in
 * plain JVM unit tests and remain 100% portable for Windows/Linux/macOS Compose Multiplatform.
 */
enum class OmniAiProvider(
    val displayName: String,
    val requiresApiKey: Boolean
) {
    FIREBASE_STUDIO("Firebase AI (Built-in)", false),
    OPENROUTER("OpenRouter (PKCE / Key)", true),
    DIRECT_GEMINI("Direct Gemini API", true),
    ANTHROPIC_CLAUDE("Anthropic Claude", true),
    OPENAI("OpenAI", true),
    LOCAL_OPENAI_COMPAT("Local OpenAI-Compat (llama.cpp / Ollama / LM Studio)", false),
    OFFLINE("Offline Deterministic Mode", false);

    val isCloudHttpProvider: Boolean
        get() = this == OPENROUTER ||
            this == DIRECT_GEMINI ||
            this == ANTHROPIC_CLAUDE ||
            this == OPENAI
}

enum class LocalEndpointPreset(
    val label: String,
    val defaultBaseUrl: String
) {
    LLAMA_CPP_LOCAL("llama.cpp (127.0.0.1:8080)", "http://127.0.0.1:8080/v1"),
    OLLAMA_LAN("Ollama LAN (:11434)", "http://192.168.1.100:11434/v1"),
    LM_STUDIO_LAN("LM Studio LAN (:1234)", "http://192.168.1.100:1234/v1")
}

data class DiscoveredAiModel(
    val id: String,
    val displayName: String = id,
    val contextLength: Int? = null
)

data class OmniAiConfig(
    val activeProvider: OmniAiProvider = OmniAiProvider.FIREBASE_STUDIO,
    val selectedModelByProvider: Map<OmniAiProvider, String> = DEFAULT_MODELS_BY_PROVIDER,
    val localBaseUrl: String = LocalEndpointPreset.LLAMA_CPP_LOCAL.defaultBaseUrl,
    val lowTokenMicroPromptMode: Boolean = false,
    val allowOfflineFallbackOnError: Boolean = true
) {
    fun selectedModelFor(provider: OmniAiProvider = activeProvider): String {
        val configured = selectedModelByProvider[provider]?.trim().orEmpty()
        if (configured.isNotEmpty()) return configured
        return DEFAULT_MODELS_BY_PROVIDER[provider].orEmpty()
    }

    fun withActiveProvider(provider: OmniAiProvider): OmniAiConfig =
        copy(activeProvider = provider)

    fun withSelectedModel(provider: OmniAiProvider, modelId: String): OmniAiConfig {
        val updated = LinkedHashMap(selectedModelByProvider)
        updated[provider] = modelId.trim()
        return copy(selectedModelByProvider = updated)
    }

    fun withLocalPreset(preset: LocalEndpointPreset): OmniAiConfig =
        copy(localBaseUrl = preset.defaultBaseUrl)

    companion object {
        val DEFAULT_MODELS_BY_PROVIDER: Map<OmniAiProvider, String> = mapOf(
            OmniAiProvider.FIREBASE_STUDIO to "gemini-3.8-flash",
            OmniAiProvider.OPENROUTER to "openrouter/auto",
            OmniAiProvider.DIRECT_GEMINI to "gemini-2.5-flash",
            OmniAiProvider.ANTHROPIC_CLAUDE to "claude-sonnet-4-5",
            OmniAiProvider.OPENAI to "gpt-4o-mini",
            OmniAiProvider.LOCAL_OPENAI_COMPAT to ""
        )
    }
}

data class OmniAiRequest(
    val systemInstruction: String,
    val userPrompt: String,
    val maxOutputTokens: Int = 1200,
    val temperature: Double = 0.4
)

sealed class OmniAiResult {
    data class Success(
        val text: String,
        val providerUsed: OmniAiProvider,
        val modelUsed: String,
        val usedOfflineFallback: Boolean = false
    ) : OmniAiResult()

    data class Failure(
        val provider: OmniAiProvider,
        val reason: String,
        val httpCode: Int? = null
    ) : OmniAiResult()
}

sealed class ModelDiscoveryResult {
    data class Success(val models: List<DiscoveredAiModel>) : ModelDiscoveryResult()
    data class Failure(val reason: String, val httpCode: Int? = null) : ModelDiscoveryResult()
}
