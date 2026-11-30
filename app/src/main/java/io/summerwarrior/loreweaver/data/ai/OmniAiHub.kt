package io.summerwarrior.loreweaver.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URISyntaxException
import java.net.URL
import java.net.URLEncoder

/**
 * Pure-Kotlin 6-provider + Offline AI Hub engine (`FIREBASE_STUDIO`, `OPENROUTER`,
 * `DIRECT_GEMINI`, `ANTHROPIC_CLAUDE`, `OPENAI`, `LOCAL_OPENAI_COMPAT`, `OFFLINE`).
 *
 * Security guarantees:
 * - All 4 cloud HTTP providers strictly enforce `https://` and transmit API keys exclusively in
 *   HTTP request headers (`Authorization`, `x-goog-api-key`, `x-api-key`) — never in URL query
 *   strings.
 * - Cleartext `http://` is permitted ONLY for `LOCAL_OPENAI_COMPAT` targeting loopback
 *   (`127.0.0.1`, `localhost`, `[::1]`) or private RFC-1918 LAN IPv4 addresses (`10.*`,
 *   `172.16-31.*`, `192.168.*`). Public cleartext hosts and link-local metadata (`169.254.*`)
 *   are rejected before any socket is opened.
 * - Redirects are disabled on outbound AI HTTP requests so provider credentials cannot be
 *   forwarded to unexpected hosts.
 *
 * Intentionally free of `android.*`, `org.json.*`, and `java.util.Base64` imports.
 */
data class OmniHttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val body: String? = null
)

data class OmniHttpResponse(
    val statusCode: Int,
    val body: String
)

interface OmniHttpTransport {
    fun execute(request: OmniHttpRequest): OmniHttpResponse
}

class HttpUrlConnectionOmniTransport(
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 55_000
) : OmniHttpTransport {
    override fun execute(request: OmniHttpRequest): OmniHttpResponse {
        val connection = (URL(request.url).openConnection() as HttpURLConnection).apply {
            requestMethod = request.method
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            instanceFollowRedirects = false
            doInput = true
            request.headers.forEach { (key, value) -> setRequestProperty(key, value) }
            if (request.body != null) {
                doOutput = true
            }
        }
        try {
            if (request.body != null) {
                val payloadBytes = request.body.toByteArray(Charsets.UTF_8)
                connection.outputStream.use { out ->
                    out.write(payloadBytes)
                    out.flush()
                }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val bodyText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return OmniHttpResponse(statusCode = code, body = bodyText)
        } finally {
            connection.disconnect()
        }
    }
}

object OmniEndpointValidator {

    private val FORBIDDEN_QUERY_SECRET_REGEX =
        Regex("""(?:^|&)(?:key|api_key|apikey|token|access_token|secret)=""", RegexOption.IGNORE_CASE)

    fun validateCloudHttpsUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        val uri = parseUri(trimmed)
            ?: return Result.failure(IllegalArgumentException("Malformed cloud endpoint URL."))
        if (!uri.scheme.equals("https", ignoreCase = true)) {
            return Result.failure(
                IllegalArgumentException("Cloud AI endpoints must strictly use https://.")
            )
        }
        val host = uri.host?.trim().orEmpty()
        if (host.isEmpty()) {
            return Result.failure(IllegalArgumentException("Cloud AI endpoint is missing a host."))
        }
        if (!uri.userInfo.isNullOrEmpty()) {
            return Result.failure(
                IllegalArgumentException("Cloud AI URLs must not embed credentials in userInfo.")
            )
        }
        val rawQuery = uri.rawQuery.orEmpty()
        if (rawQuery.isNotEmpty() && FORBIDDEN_QUERY_SECRET_REGEX.containsMatchIn(rawQuery)) {
            return Result.failure(
                IllegalArgumentException("API keys must be sent in HTTP headers, never URL query parameters.")
            )
        }
        return Result.success(trimmed)
    }

    fun validateLocalEndpointBaseUrl(rawBaseUrl: String): Result<String> {
        val trimmed = rawBaseUrl.trim().trimEnd('/')
        val uri = parseUri(trimmed)
            ?: return Result.failure(IllegalArgumentException("Invalid local server URL."))
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") {
            return Result.failure(
                IllegalArgumentException("Local server URL must start with http:// or https://.")
            )
        }
        if (!uri.userInfo.isNullOrEmpty()) {
            return Result.failure(
                IllegalArgumentException("Local server URL must not contain embedded user credentials.")
            )
        }
        val host = uri.host?.trim()?.lowercase()?.removePrefix("[")?.removeSuffix("]").orEmpty()
        if (host.isEmpty()) {
            return Result.failure(IllegalArgumentException("Local server URL is missing a host."))
        }
        if (!isLoopbackOrPrivateLanHost(host)) {
            return Result.failure(
                IllegalArgumentException(
                    "Local OpenAI-Compat endpoints are restricted to loopback (127.0.0.1 / localhost) " +
                        "or private RFC-1918 LAN IPs (10.x, 172.16-31.x, 192.168.x)."
                )
            )
        }
        return Result.success(trimmed)
    }

    fun normalizeOpenAiCompatBaseUrl(rawBaseUrl: String): String =
        rawBaseUrl.trim().trimEnd('/')

    fun isAllowedLocalCleartextHost(rawUrlOrHost: String): Boolean {
        val trimmed = rawUrlOrHost.trim()
        if (trimmed.isEmpty()) return false
        val host = if (trimmed.contains("://")) {
            parseUri(trimmed)?.host.orEmpty()
        } else {
            trimmed
        }
        return host.isNotBlank() && isLoopbackOrPrivateLanHost(host)
    }

    fun isLoopbackOrPrivateLanHost(rawHost: String): Boolean {
        val host = rawHost.trim().lowercase().removePrefix("[").removeSuffix("]")
        if (host == "localhost" || host == "127.0.0.1" || host == "::1") return true

        val octets = parseIpv4Octets(host) ?: return false
        val o0 = octets[0]
        val o1 = octets[1]
        // Block 0.0.0.0/8 and link-local / cloud metadata 169.254.0.0/16 explicitly
        if (o0 == 0 || (o0 == 169 && o1 == 254)) return false
        return when {
            o0 == 127 -> true
            o0 == 10 -> true
            o0 == 172 && o1 in 16..31 -> true
            o0 == 192 && o1 == 168 -> true
            else -> false
        }
    }

    private fun parseIpv4Octets(host: String): IntArray? {
        val parts = host.split('.')
        if (parts.size != 4) return null
        val out = IntArray(4)
        for (i in 0..3) {
            val part = parts[i]
            if (part.isEmpty() || part.length > 3 || !part.all { it.isDigit() }) return null
            val value = part.toIntOrNull() ?: return null
            if (value !in 0..255) return null
            out[i] = value
        }
        return out
    }

    private fun parseUri(raw: String): URI? {
        if (raw.isEmpty()) return null
        return try {
            URI(raw)
        } catch (_: URISyntaxException) {
            null
        }
    }
}

class OmniAiHub(
    val keyVault: SecureAiKeyVault = InMemoryAiKeyVault(),
    private val httpTransport: OmniHttpTransport = HttpUrlConnectionOmniTransport(),
    var firebaseStudioExecutor: (suspend (modelId: String, request: OmniAiRequest) -> Result<String>)? = null
) {

    companion object {
        const val OPENROUTER_CHAT_URL = "https://openrouter.ai/api/v1/chat/completions"
        const val OPENROUTER_MODELS_URL = "https://openrouter.ai/api/v1/models"
        const val DIRECT_GEMINI_MODELS_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        const val ANTHROPIC_MESSAGES_URL = "https://api.anthropic.com/v1/messages"
        const val ANTHROPIC_MODELS_URL = "https://api.anthropic.com/v1/models"
        const val ANTHROPIC_VERSION = "2023-06-01"
        const val OPENAI_CHAT_URL = "https://api.openai.com/v1/chat/completions"
        const val OPENAI_MODELS_URL = "https://api.openai.com/v1/models"
    }

    fun currentConfig(): OmniAiConfig = keyVault.loadConfig()

    fun updateConfig(config: OmniAiConfig) {
        keyVault.saveConfig(config)
    }

    suspend fun generate(
        request: OmniAiRequest,
        configOverride: OmniAiConfig? = null
    ): OmniAiResult {
        val config = configOverride ?: currentConfig()
        val optimized = OmniAiMicroPromptOptimizer.optimize(request, config.lowTokenMicroPromptMode)
        val effectiveRequest = optimized.request
        val provider = config.activeProvider

        if (provider == OmniAiProvider.OFFLINE) {
            return OmniAiResult.Success(
                text = OfflineLoreAdvisor.generateDeterministicResponse(effectiveRequest),
                providerUsed = OmniAiProvider.OFFLINE,
                modelUsed = OfflineLoreAdvisor.OFFLINE_MODEL_ID,
                usedOfflineFallback = false
            )
        }

        val primaryResult = when (provider) {
            OmniAiProvider.FIREBASE_STUDIO -> executeFirebaseStudio(config, effectiveRequest)
            OmniAiProvider.OPENROUTER -> executeOpenRouter(config, effectiveRequest)
            OmniAiProvider.DIRECT_GEMINI -> executeDirectGemini(config, effectiveRequest)
            OmniAiProvider.ANTHROPIC_CLAUDE -> executeAnthropicClaude(config, effectiveRequest)
            OmniAiProvider.OPENAI -> executeOpenAi(config, effectiveRequest)
            OmniAiProvider.LOCAL_OPENAI_COMPAT -> executeLocalOpenAiCompat(config, effectiveRequest)
            OmniAiProvider.OFFLINE -> error("Handled above")
        }

        if (primaryResult is OmniAiResult.Failure && config.allowOfflineFallbackOnError) {
            return OmniAiResult.Success(
                text = OfflineLoreAdvisor.generateDeterministicResponse(
                    request = effectiveRequest,
                    fallbackCause = primaryResult.reason
                ),
                providerUsed = OmniAiProvider.OFFLINE,
                modelUsed = OfflineLoreAdvisor.OFFLINE_MODEL_ID,
                usedOfflineFallback = true
            )
        }
        return primaryResult
    }

    suspend fun discoverModels(
        provider: OmniAiProvider,
        configOverride: OmniAiConfig? = null
    ): ModelDiscoveryResult {
        val config = configOverride ?: currentConfig()
        return when (provider) {
            OmniAiProvider.FIREBASE_STUDIO -> ModelDiscoveryResult.Success(
                listOf(
                    DiscoveredAiModel("gemini-3.8-flash", "Gemini 3.8 Flash (Balanced)", 1_048_576),
                    DiscoveredAiModel("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite (Fast)", 1_048_576),
                    DiscoveredAiModel("gemini-4-argon", "Gemini 4 Argon (Deep Reasoning)", 1_048_576)
                )
            )
            OmniAiProvider.OFFLINE -> ModelDiscoveryResult.Success(
                listOf(
                    DiscoveredAiModel(
                        id = OfflineLoreAdvisor.OFFLINE_MODEL_ID,
                        displayName = "Offline Deterministic Advisor"
                    )
                )
            )
            OmniAiProvider.OPENROUTER -> discoverOpenRouterModels()
            OmniAiProvider.DIRECT_GEMINI -> discoverDirectGeminiModels()
            OmniAiProvider.ANTHROPIC_CLAUDE -> discoverAnthropicModels()
            OmniAiProvider.OPENAI -> discoverOpenAiModels()
            OmniAiProvider.LOCAL_OPENAI_COMPAT -> discoverLocalModels(config.localBaseUrl)
        }
    }

    /**
     * Exchanges an OpenRouter PKCE authorization [code] + [codeVerifier] over HTTPS
     * (`POST https://openrouter.ai/api/v1/auth/keys`), saves the minted API key into [keyVault],
     * and returns a masked preview string without exposing the raw secret to callers.
     */
    suspend fun exchangeOpenRouterPkceCode(
        code: String,
        codeVerifier: String,
        codeChallengeMethod: String = "S256"
    ): Result<String> {
        val cleanCode = code.trim()
        val cleanVerifier = codeVerifier.trim()
        if (cleanCode.isEmpty() || cleanVerifier.isEmpty()) {
            return Result.failure(IllegalArgumentException("Both authorization code and PKCE verifier are required."))
        }
        val exchangeUrl = OmniEndpointValidator.validateCloudHttpsUrl(OpenRouterPkceCodec.OPENROUTER_KEY_EXCHANGE_URL)
            .getOrElse { return Result.failure(it) }
        val body = OpenRouterPkceCodec.buildKeyExchangeRequestBody(
            code = cleanCode,
            codeVerifier = cleanVerifier,
            codeChallengeMethod = codeChallengeMethod
        )
        val response = executeHttpSafely(
            OmniHttpRequest(
                method = "POST",
                url = exchangeUrl,
                headers = mapOf(
                    "Content-Type" to "application/json",
                    "Accept" to "application/json",
                    "HTTP-Referer" to "https://loreweaver.local",
                    "X-Title" to "LoreWeaver"
                ),
                body = body
            )
        ).getOrElse { err ->
            return Result.failure(IllegalStateException(err.message ?: "Network error contacting OpenRouter key exchange."))
        }
        if (response.statusCode !in 200..299) {
            return Result.failure(
                IllegalStateException(
                    extractApiError(response.body, "OpenRouter key exchange HTTP ${response.statusCode}")
                )
            )
        }
        val mintedKey = OpenRouterPkceCodec.parseKeyExchangeResponse(response.body)
            ?: return Result.failure(
                IllegalStateException("OpenRouter key exchange succeeded but did not return a key.")
            )
        keyVault.saveApiKey(OmniAiProvider.OPENROUTER, mintedKey)
        if (!keyVault.hasApiKey(OmniAiProvider.OPENROUTER)) {
            return Result.failure(
                IllegalStateException("Key was received from OpenRouter, but AndroidKeyStore could not persist it.")
            )
        }
        val preview = if (mintedKey.length > 10) {
            "${mintedKey.take(6)}...${mintedKey.takeLast(4)}"
        } else {
            "Saved"
        }
        return Result.success(preview)
    }

    private suspend fun executeFirebaseStudio(
        config: OmniAiConfig,
        request: OmniAiRequest
    ): OmniAiResult {
        val modelId = config.selectedModelFor(OmniAiProvider.FIREBASE_STUDIO)
            .ifBlank { "gemini-3.8-flash" }
        val executor = firebaseStudioExecutor
            ?: return OmniAiResult.Failure(
                provider = OmniAiProvider.FIREBASE_STUDIO,
                reason = "Firebase AI executor is not attached in this runtime."
            )
        return executor(modelId, request).fold(
            onSuccess = { text ->
                if (text.isBlank()) {
                    OmniAiResult.Failure(
                        provider = OmniAiProvider.FIREBASE_STUDIO,
                        reason = "Firebase AI returned an empty response."
                    )
                } else {
                    OmniAiResult.Success(
                        text = text,
                        providerUsed = OmniAiProvider.FIREBASE_STUDIO,
                        modelUsed = modelId
                    )
                }
            },
            onFailure = { error ->
                OmniAiResult.Failure(
                    provider = OmniAiProvider.FIREBASE_STUDIO,
                    reason = error.message ?: "Firebase AI generation failed."
                )
            }
        )
    }

    private suspend fun executeOpenRouter(
        config: OmniAiConfig,
        request: OmniAiRequest
    ): OmniAiResult {
        val apiKey = requireApiKey(OmniAiProvider.OPENROUTER)
            ?: return missingKeyFailure(OmniAiProvider.OPENROUTER)
        val model = config.selectedModelFor(OmniAiProvider.OPENROUTER)
            .ifBlank { "openrouter/auto" }
        val headers = mapOf(
            "Authorization" to "Bearer $apiKey",
            "HTTP-Referer" to "https://loreweaver.local",
            "X-Title" to "LoreWeaver",
            "Content-Type" to "application/json",
            "Accept" to "application/json"
        )
        return executeOpenAiCompatibleChat(
            provider = OmniAiProvider.OPENROUTER,
            url = OPENROUTER_CHAT_URL,
            isCloudHttps = true,
            model = model,
            headers = headers,
            request = request
        )
    }

    private suspend fun executeOpenAi(
        config: OmniAiConfig,
        request: OmniAiRequest
    ): OmniAiResult {
        val apiKey = requireApiKey(OmniAiProvider.OPENAI)
            ?: return missingKeyFailure(OmniAiProvider.OPENAI)
        val model = config.selectedModelFor(OmniAiProvider.OPENAI)
            .ifBlank { "gpt-4o-mini" }
        val headers = mapOf(
            "Authorization" to "Bearer $apiKey",
            "Content-Type" to "application/json",
            "Accept" to "application/json"
        )
        return executeOpenAiCompatibleChat(
            provider = OmniAiProvider.OPENAI,
            url = OPENAI_CHAT_URL,
            isCloudHttps = true,
            model = model,
            headers = headers,
            request = request
        )
    }

    private suspend fun executeLocalOpenAiCompat(
        config: OmniAiConfig,
        request: OmniAiRequest
    ): OmniAiResult {
        val baseUrl = OmniEndpointValidator.validateLocalEndpointBaseUrl(config.localBaseUrl)
            .getOrElse { err ->
                return OmniAiResult.Failure(
                    provider = OmniAiProvider.LOCAL_OPENAI_COMPAT,
                    reason = err.message ?: "Invalid local server URL."
                )
            }
        val model = config.selectedModelFor(OmniAiProvider.LOCAL_OPENAI_COMPAT)
            .ifBlank { "local-model" }
        val headers = LinkedHashMap<String, String>().apply {
            put("Content-Type", "application/json")
            put("Accept", "application/json")
            keyVault.getApiKey(OmniAiProvider.LOCAL_OPENAI_COMPAT)?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { put("Authorization", "Bearer $it") }
        }
        return executeOpenAiCompatibleChat(
            provider = OmniAiProvider.LOCAL_OPENAI_COMPAT,
            url = "$baseUrl/chat/completions",
            isCloudHttps = false,
            model = model,
            headers = headers,
            request = request
        )
    }

    private suspend fun executeOpenAiCompatibleChat(
        provider: OmniAiProvider,
        url: String,
        isCloudHttps: Boolean,
        model: String,
        headers: Map<String, String>,
        request: OmniAiRequest
    ): OmniAiResult {
        if (isCloudHttps) {
            OmniEndpointValidator.validateCloudHttpsUrl(url).onFailure { err ->
                return OmniAiResult.Failure(provider, err.message ?: "Invalid HTTPS endpoint.")
            }
        }
        val body = buildOpenAiChatPayload(model, request)
        val response = executeHttpSafely(
            OmniHttpRequest(method = "POST", url = url, headers = headers, body = body)
        ).getOrElse { err ->
            return OmniAiResult.Failure(provider, err.message ?: "Network error contacting ${provider.displayName}.")
        }
        if (response.statusCode !in 200..299) {
            return OmniAiResult.Failure(
                provider = provider,
                reason = extractApiError(response.body, "${provider.displayName} HTTP ${response.statusCode}"),
                httpCode = response.statusCode
            )
        }
        val text = parseOpenAiChatResponseText(response.body)
            ?: return OmniAiResult.Failure(
                provider = provider,
                reason = "${provider.displayName} returned an unexpected or empty completion payload.",
                httpCode = response.statusCode
            )
        return OmniAiResult.Success(text = text, providerUsed = provider, modelUsed = model)
    }

    private suspend fun executeDirectGemini(
        config: OmniAiConfig,
        request: OmniAiRequest
    ): OmniAiResult {
        val apiKey = requireApiKey(OmniAiProvider.DIRECT_GEMINI)
            ?: return missingKeyFailure(OmniAiProvider.DIRECT_GEMINI)
        val model = config.selectedModelFor(OmniAiProvider.DIRECT_GEMINI)
            .removePrefix("models/")
            .ifBlank { "gemini-2.5-flash" }
        val encodedModel = URLEncoder.encode(model, "UTF-8")
        val url = "$DIRECT_GEMINI_MODELS_URL/$encodedModel:generateContent"
        OmniEndpointValidator.validateCloudHttpsUrl(url).onFailure { err ->
            return OmniAiResult.Failure(OmniAiProvider.DIRECT_GEMINI, err.message ?: "Invalid Gemini HTTPS URL.")
        }
        val body = buildDirectGeminiPayload(request)
        val headers = mapOf(
            "x-goog-api-key" to apiKey,
            "Content-Type" to "application/json",
            "Accept" to "application/json"
        )
        val response = executeHttpSafely(
            OmniHttpRequest(method = "POST", url = url, headers = headers, body = body)
        ).getOrElse { err ->
            return OmniAiResult.Failure(
                OmniAiProvider.DIRECT_GEMINI,
                err.message ?: "Network error contacting Direct Gemini API."
            )
        }
        if (response.statusCode !in 200..299) {
            return OmniAiResult.Failure(
                provider = OmniAiProvider.DIRECT_GEMINI,
                reason = extractApiError(response.body, "Direct Gemini HTTP ${response.statusCode}"),
                httpCode = response.statusCode
            )
        }
        val text = parseDirectGeminiResponseText(response.body)
            ?: return OmniAiResult.Failure(
                provider = OmniAiProvider.DIRECT_GEMINI,
                reason = "Direct Gemini API returned an empty or unreadable candidate response.",
                httpCode = response.statusCode
            )
        return OmniAiResult.Success(
            text = text,
            providerUsed = OmniAiProvider.DIRECT_GEMINI,
            modelUsed = model
        )
    }

    private suspend fun executeAnthropicClaude(
        config: OmniAiConfig,
        request: OmniAiRequest
    ): OmniAiResult {
        val apiKey = requireApiKey(OmniAiProvider.ANTHROPIC_CLAUDE)
            ?: return missingKeyFailure(OmniAiProvider.ANTHROPIC_CLAUDE)
        val model = config.selectedModelFor(OmniAiProvider.ANTHROPIC_CLAUDE)
            .ifBlank { "claude-sonnet-4-5" }
        OmniEndpointValidator.validateCloudHttpsUrl(ANTHROPIC_MESSAGES_URL).onFailure { err ->
            return OmniAiResult.Failure(OmniAiProvider.ANTHROPIC_CLAUDE, err.message ?: "Invalid Anthropic URL.")
        }
        val body = buildAnthropicPayload(model, request)
        val headers = mapOf(
            "x-api-key" to apiKey,
            "anthropic-version" to ANTHROPIC_VERSION,
            "Content-Type" to "application/json",
            "Accept" to "application/json"
        )
        val response = executeHttpSafely(
            OmniHttpRequest(method = "POST", url = ANTHROPIC_MESSAGES_URL, headers = headers, body = body)
        ).getOrElse { err ->
            return OmniAiResult.Failure(
                OmniAiProvider.ANTHROPIC_CLAUDE,
                err.message ?: "Network error contacting Anthropic Claude."
            )
        }
        if (response.statusCode !in 200..299) {
            return OmniAiResult.Failure(
                provider = OmniAiProvider.ANTHROPIC_CLAUDE,
                reason = extractApiError(response.body, "Anthropic HTTP ${response.statusCode}"),
                httpCode = response.statusCode
            )
        }
        val text = parseAnthropicResponseText(response.body)
            ?: return OmniAiResult.Failure(
                provider = OmniAiProvider.ANTHROPIC_CLAUDE,
                reason = "Anthropic Claude returned an empty content block.",
                httpCode = response.statusCode
            )
        return OmniAiResult.Success(
            text = text,
            providerUsed = OmniAiProvider.ANTHROPIC_CLAUDE,
            modelUsed = model
        )
    }

    private suspend fun discoverOpenRouterModels(): ModelDiscoveryResult {
        OmniEndpointValidator.validateCloudHttpsUrl(OPENROUTER_MODELS_URL).onFailure { err ->
            return ModelDiscoveryResult.Failure(err.message ?: "Invalid OpenRouter URL.")
        }
        val headers = LinkedHashMap<String, String>().apply {
            put("Accept", "application/json")
            put("HTTP-Referer", "https://loreweaver.local")
            put("X-Title", "LoreWeaver")
            keyVault.getApiKey(OmniAiProvider.OPENROUTER)?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { put("Authorization", "Bearer $it") }
        }
        val response = executeHttpSafely(
            OmniHttpRequest(method = "GET", url = OPENROUTER_MODELS_URL, headers = headers)
        ).getOrElse { err ->
            return ModelDiscoveryResult.Failure(err.message ?: "Failed to reach OpenRouter /v1/models.")
        }
        if (response.statusCode !in 200..299) {
            return ModelDiscoveryResult.Failure(
                reason = extractApiError(response.body, "OpenRouter /v1/models HTTP ${response.statusCode}"),
                httpCode = response.statusCode
            )
        }
        val root = OmniJsonCodec.parseObjectOrNull(response.body)
            ?: return ModelDiscoveryResult.Failure("OpenRouter /v1/models returned invalid JSON.", response.statusCode)
        val models = root.objectArray("data").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.trim().orEmpty()
            if (id.isEmpty()) return@mapNotNull null
            DiscoveredAiModel(
                id = id,
                displayName = obj.stringOrNull("name")?.trim()?.ifEmpty { id } ?: id,
                contextLength = obj.intOrNull("context_length")
            )
        }
        return if (models.isEmpty()) {
            ModelDiscoveryResult.Failure("OpenRouter returned zero models.", response.statusCode)
        } else {
            ModelDiscoveryResult.Success(models)
        }
    }

    private suspend fun discoverDirectGeminiModels(): ModelDiscoveryResult {
        val apiKey = requireApiKey(OmniAiProvider.DIRECT_GEMINI)
            ?: return ModelDiscoveryResult.Failure("Direct Gemini API key is required to list models.")
        OmniEndpointValidator.validateCloudHttpsUrl(DIRECT_GEMINI_MODELS_URL).onFailure { err ->
            return ModelDiscoveryResult.Failure(err.message ?: "Invalid Gemini models URL.")
        }
        val response = executeHttpSafely(
            OmniHttpRequest(
                method = "GET",
                url = DIRECT_GEMINI_MODELS_URL,
                headers = mapOf(
                    "x-goog-api-key" to apiKey,
                    "Accept" to "application/json"
                )
            )
        ).getOrElse { err ->
            return ModelDiscoveryResult.Failure(err.message ?: "Failed to reach Direct Gemini /v1beta/models.")
        }
        if (response.statusCode !in 200..299) {
            return ModelDiscoveryResult.Failure(
                reason = extractApiError(response.body, "Direct Gemini models HTTP ${response.statusCode}"),
                httpCode = response.statusCode
            )
        }
        val root = OmniJsonCodec.parseObjectOrNull(response.body)
            ?: return ModelDiscoveryResult.Failure("Direct Gemini returned invalid JSON.", response.statusCode)
        val models = root.objectArray("models").mapNotNull { obj ->
            val methods = obj.stringList("supportedGenerationMethods")
            if (methods.isNotEmpty() && !methods.any { it.equals("generateContent", ignoreCase = true) }) {
                return@mapNotNull null
            }
            val rawName = obj.stringOrNull("name")?.trim().orEmpty()
            val id = rawName.removePrefix("models/")
            if (id.isEmpty()) return@mapNotNull null
            DiscoveredAiModel(
                id = id,
                displayName = obj.stringOrNull("displayName")?.trim()?.ifEmpty { id } ?: id,
                contextLength = obj.intOrNull("inputTokenLimit")
            )
        }
        return if (models.isEmpty()) {
            ModelDiscoveryResult.Failure("Direct Gemini returned zero generateContent-capable models.", response.statusCode)
        } else {
            ModelDiscoveryResult.Success(models)
        }
    }

    private suspend fun discoverAnthropicModels(): ModelDiscoveryResult {
        val apiKey = requireApiKey(OmniAiProvider.ANTHROPIC_CLAUDE)
            ?: return ModelDiscoveryResult.Failure("Anthropic API key is required to list Claude models.")
        OmniEndpointValidator.validateCloudHttpsUrl(ANTHROPIC_MODELS_URL).onFailure { err ->
            return ModelDiscoveryResult.Failure(err.message ?: "Invalid Anthropic models URL.")
        }
        val response = executeHttpSafely(
            OmniHttpRequest(
                method = "GET",
                url = ANTHROPIC_MODELS_URL,
                headers = mapOf(
                    "x-api-key" to apiKey,
                    "anthropic-version" to ANTHROPIC_VERSION,
                    "Accept" to "application/json"
                )
            )
        ).getOrElse { err ->
            return ModelDiscoveryResult.Failure(err.message ?: "Failed to reach Anthropic /v1/models.")
        }
        if (response.statusCode !in 200..299) {
            return ModelDiscoveryResult.Failure(
                reason = extractApiError(response.body, "Anthropic /v1/models HTTP ${response.statusCode}"),
                httpCode = response.statusCode
            )
        }
        val root = OmniJsonCodec.parseObjectOrNull(response.body)
            ?: return ModelDiscoveryResult.Failure("Anthropic /v1/models returned invalid JSON.", response.statusCode)
        val models = root.objectArray("data").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.trim().orEmpty()
            if (id.isEmpty()) return@mapNotNull null
            DiscoveredAiModel(
                id = id,
                displayName = obj.stringOrNull("display_name")?.trim()?.ifEmpty { id } ?: id
            )
        }
        return if (models.isEmpty()) {
            ModelDiscoveryResult.Failure("Anthropic returned zero models.", response.statusCode)
        } else {
            ModelDiscoveryResult.Success(models)
        }
    }

    private suspend fun discoverOpenAiModels(): ModelDiscoveryResult {
        val apiKey = requireApiKey(OmniAiProvider.OPENAI)
            ?: return ModelDiscoveryResult.Failure("OpenAI API key is required to list models.")
        OmniEndpointValidator.validateCloudHttpsUrl(OPENAI_MODELS_URL).onFailure { err ->
            return ModelDiscoveryResult.Failure(err.message ?: "Invalid OpenAI models URL.")
        }
        val response = executeHttpSafely(
            OmniHttpRequest(
                method = "GET",
                url = OPENAI_MODELS_URL,
                headers = mapOf(
                    "Authorization" to "Bearer $apiKey",
                    "Accept" to "application/json"
                )
            )
        ).getOrElse { err ->
            return ModelDiscoveryResult.Failure(err.message ?: "Failed to reach OpenAI /v1/models.")
        }
        if (response.statusCode !in 200..299) {
            return ModelDiscoveryResult.Failure(
                reason = extractApiError(response.body, "OpenAI /v1/models HTTP ${response.statusCode}"),
                httpCode = response.statusCode
            )
        }
        val root = OmniJsonCodec.parseObjectOrNull(response.body)
            ?: return ModelDiscoveryResult.Failure("OpenAI /v1/models returned invalid JSON.", response.statusCode)
        val models = root.objectArray("data").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.trim().orEmpty()
            if (id.isEmpty()) return@mapNotNull null
            DiscoveredAiModel(id = id, displayName = id)
        }
        return if (models.isEmpty()) {
            ModelDiscoveryResult.Failure("OpenAI returned zero models.", response.statusCode)
        } else {
            ModelDiscoveryResult.Success(models)
        }
    }

    private suspend fun discoverLocalModels(localBaseUrl: String): ModelDiscoveryResult {
        val baseUrl = OmniEndpointValidator.validateLocalEndpointBaseUrl(localBaseUrl)
            .getOrElse { err ->
                return ModelDiscoveryResult.Failure(err.message ?: "Invalid local endpoint URL.")
            }
        val headers = LinkedHashMap<String, String>().apply {
            put("Accept", "application/json")
            keyVault.getApiKey(OmniAiProvider.LOCAL_OPENAI_COMPAT)?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { put("Authorization", "Bearer $it") }
        }
        val response = executeHttpSafely(
            OmniHttpRequest(method = "GET", url = "$baseUrl/models", headers = headers)
        ).getOrElse { err ->
            return ModelDiscoveryResult.Failure(
                err.message ?: "Could not connect to local server at $baseUrl/models."
            )
        }
        if (response.statusCode !in 200..299) {
            return ModelDiscoveryResult.Failure(
                reason = extractApiError(response.body, "Local server /models HTTP ${response.statusCode}"),
                httpCode = response.statusCode
            )
        }
        val root = OmniJsonCodec.parseObjectOrNull(response.body)
            ?: return ModelDiscoveryResult.Failure("Local server returned invalid JSON.", response.statusCode)
        val openAiData = root.objectArray("data").mapNotNull { obj ->
            val id = obj.stringOrNull("id")?.trim().orEmpty()
            if (id.isEmpty()) return@mapNotNull null
            DiscoveredAiModel(id = id, displayName = id)
        }
        val models = if (openAiData.isNotEmpty()) {
            openAiData
        } else {
            // Support Ollama native `{"models":[{"name":"..."}]}` if pointed at a non-/v1 proxy
            root.objectArray("models").mapNotNull { obj ->
                val id = (obj.stringOrNull("id") ?: obj.stringOrNull("name"))?.trim().orEmpty()
                if (id.isEmpty()) return@mapNotNull null
                DiscoveredAiModel(id = id, displayName = id)
            }
        }
        return if (models.isEmpty()) {
            ModelDiscoveryResult.Failure("Local server returned zero loaded models.", response.statusCode)
        } else {
            ModelDiscoveryResult.Success(models)
        }
    }

    private suspend fun executeHttpSafely(request: OmniHttpRequest): Result<OmniHttpResponse> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(httpTransport.execute(request))
            } catch (e: IOException) {
                Result.failure(e)
            } catch (e: SecurityException) {
                Result.failure(e)
            } catch (e: IllegalArgumentException) {
                Result.failure(e)
            }
        }

    private fun requireApiKey(provider: OmniAiProvider): String? =
        keyVault.getApiKey(provider)?.trim()?.takeIf { it.isNotEmpty() }

    private fun missingKeyFailure(provider: OmniAiProvider): OmniAiResult.Failure =
        OmniAiResult.Failure(
            provider = provider,
            reason = "${provider.displayName} API key is not configured in SecureAiKeyVault."
        )

    private fun buildOpenAiChatPayload(model: String, request: OmniAiRequest): String {
        val messages = buildString {
            append('[')
            var hasPrev = false
            if (request.systemInstruction.isNotBlank()) {
                append("{\"role\":\"system\",\"content\":")
                append(OmniJsonCodec.quote(request.systemInstruction))
                append('}')
                hasPrev = true
            }
            if (hasPrev) append(',')
            append("{\"role\":\"user\",\"content\":")
            append(OmniJsonCodec.quote(request.userPrompt))
            append("}]")
        }
        return "{" +
            "\"model\":${OmniJsonCodec.quote(model)}," +
            "\"messages\":$messages," +
            "\"max_tokens\":${request.maxOutputTokens.coerceIn(64, 8192)}," +
            "\"temperature\":${request.temperature.coerceIn(0.0, 2.0)}" +
            "}"
    }

    private fun buildDirectGeminiPayload(request: OmniAiRequest): String = buildString {
        append('{')
        if (request.systemInstruction.isNotBlank()) {
            append("\"systemInstruction\":{\"parts\":[{\"text\":")
            append(OmniJsonCodec.quote(request.systemInstruction))
            append("}]},")
        }
        append("\"contents\":[{\"role\":\"user\",\"parts\":[{\"text\":")
        append(OmniJsonCodec.quote(request.userPrompt))
        append("}]}],")
        append("\"generationConfig\":{")
        append("\"maxOutputTokens\":${request.maxOutputTokens.coerceIn(64, 8192)},")
        append("\"temperature\":${request.temperature.coerceIn(0.0, 2.0)}")
        append("}}")
    }

    private fun buildAnthropicPayload(model: String, request: OmniAiRequest): String = buildString {
        append('{')
        append("\"model\":${OmniJsonCodec.quote(model)},")
        append("\"max_tokens\":${request.maxOutputTokens.coerceIn(64, 8192)},")
        append("\"temperature\":${request.temperature.coerceIn(0.0, 1.0)},")
        if (request.systemInstruction.isNotBlank()) {
            append("\"system\":${OmniJsonCodec.quote(request.systemInstruction)},")
        }
        append("\"messages\":[{\"role\":\"user\",\"content\":${OmniJsonCodec.quote(request.userPrompt)}}]")
        append('}')
    }

    private fun parseOpenAiChatResponseText(rawJson: String): String? {
        val root = OmniJsonCodec.parseObjectOrNull(rawJson) ?: return null
        val firstChoice = root.objectArray("choices").firstOrNull() ?: return null
        val message = firstChoice.objectOrNull("message")
        val content = message?.stringOrNull("content")?.trim()
        if (!content.isNullOrEmpty()) return content
        return firstChoice.stringOrNull("text")?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun parseDirectGeminiResponseText(rawJson: String): String? {
        val root = OmniJsonCodec.parseObjectOrNull(rawJson) ?: return null
        val firstCandidate = root.objectArray("candidates").firstOrNull() ?: return null
        val content = firstCandidate.objectOrNull("content") ?: return null
        val text = content.objectArray("parts")
            .mapNotNull { it.stringOrNull("text") }
            .joinToString("")
            .trim()
        return text.takeIf { it.isNotEmpty() }
    }

    private fun parseAnthropicResponseText(rawJson: String): String? {
        val root = OmniJsonCodec.parseObjectOrNull(rawJson) ?: return null
        val text = root.objectArray("content")
            .filter { it.stringOrNull("type") == "text" || it.stringOrNull("text") != null }
            .mapNotNull { it.stringOrNull("text") }
            .joinToString("\n")
            .trim()
        return text.takeIf { it.isNotEmpty() }
    }

    private fun extractApiError(rawBody: String, fallback: String): String {
        val root = OmniJsonCodec.parseObjectOrNull(rawBody)
        val nestedMsg = root?.objectOrNull("error")?.stringOrNull("message")
            ?: root?.stringOrNull("message")
            ?: root?.stringOrNull("error")
        val detail = nestedMsg?.trim()?.take(240).orEmpty()
        return if (detail.isNotEmpty()) "$fallback: $detail" else fallback
    }
}
