package io.summerwarrior.loreweaver.data.ai

import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreNode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM unit tests for Step 4.4A OmniAiHub 6-provider core, strict HTTPS & RFC-1918 LAN
 * validation, real `/v1/models` & `/v1beta/models` discovery, OpenRouter RFC 7636 PKCE codec,
 * Low-Token Micro-Prompt Mode, and Offline Deterministic Advisor.
 */
class OmniAiHubTest {

    private class RecordingTransport(
        private val responder: (OmniHttpRequest) -> OmniHttpResponse
    ) : OmniHttpTransport {
        val recordedRequests = mutableListOf<OmniHttpRequest>()

        override fun execute(request: OmniHttpRequest): OmniHttpResponse {
            recordedRequests += request
            return responder(request)
        }
    }

    @Test
    fun endpointValidator_enforcesHttpsForCloudAndRejectsQueryKeys() {
        assertTrue(
            OmniEndpointValidator.validateCloudHttpsUrl("https://openrouter.ai/api/v1/models").isSuccess
        )
        assertTrue(
            OmniEndpointValidator.validateCloudHttpsUrl("http://openrouter.ai/api/v1/models").isFailure
        )
        assertTrue(
            OmniEndpointValidator.validateCloudHttpsUrl(
                "https://generativelanguage.googleapis.com/v1beta/models?key=AIzaSecret"
            ).isFailure
        )
        assertTrue(
            OmniEndpointValidator.validateCloudHttpsUrl("https://user:pass@api.openai.com/v1/models").isFailure
        )
    }

    @Test
    fun endpointValidator_allowsLoopbackAndRfc1918LanOnlyForLocalProvider() {
        val allowed = listOf(
            "http://127.0.0.1:8080/v1",
            "http://localhost:11434/v1/",
            "http://[::1]:8080/v1",
            "http://10.0.0.15:8080/v1",
            "http://172.16.4.9:1234/v1",
            "http://172.31.254.2:11434/v1",
            "http://192.168.1.42:1234/v1"
        )
        allowed.forEach { url ->
            assertTrue("Expected allowed local URL: $url", OmniEndpointValidator.validateLocalEndpointBaseUrl(url).isSuccess)
        }

        val blocked = listOf(
            "http://example.com/v1",
            "http://8.8.8.8:8080/v1",
            "http://169.254.169.254/latest/meta-data",
            "http://0.0.0.0:8080/v1",
            "http://172.32.0.1:8080/v1",
            "http://192.169.1.10:8080/v1",
            "ftp://127.0.0.1:8080/v1",
            "http://admin:secret@192.168.1.10:8080/v1"
        )
        blocked.forEach { url ->
            assertTrue("Expected blocked URL: $url", OmniEndpointValidator.validateLocalEndpointBaseUrl(url).isFailure)
        }
    }

    @Test
    fun directGemini_passesApiKeyStrictlyInHeaderNeverInQueryString() = runBlocking {
        val transport = RecordingTransport {
            OmniHttpResponse(
                statusCode = 200,
                body = """{"candidates":[{"content":{"parts":[{"text":"Direct Gemini canon reply"}]}}]}"""
            )
        }
        val vault = InMemoryAiKeyVault(
            initialConfig = OmniAiConfig(
                activeProvider = OmniAiProvider.DIRECT_GEMINI,
                allowOfflineFallbackOnError = false
            ),
            initialKeys = mapOf(OmniAiProvider.DIRECT_GEMINI to "test-gemini-header-secret")
        )
        val hub = OmniAiHub(keyVault = vault, httpTransport = transport)

        val result = hub.generate(OmniAiRequest("System rules", "Check era alignment"))
        assertTrue(result is OmniAiResult.Success)
        val success = result as OmniAiResult.Success
        assertEquals("Direct Gemini canon reply", success.text)
        assertEquals(OmniAiProvider.DIRECT_GEMINI, success.providerUsed)

        val req = transport.recordedRequests.single()
        assertTrue(req.url.startsWith("https://generativelanguage.googleapis.com/v1beta/models/"))
        assertFalse("URL must never contain query string API key", req.url.contains("?"))
        assertFalse("URL must never leak key", req.url.contains("test-gemini-header-secret"))
        assertEquals("test-gemini-header-secret", req.headers["x-goog-api-key"])
    }

    @Test
    fun openRouterAnthropicOpenAiAndLocal_sendExpectedHeadersAndParseResponses() = runBlocking {
        // 1. OpenRouter
        val orTransport = RecordingTransport {
            OmniHttpResponse(200, """{"choices":[{"message":{"content":"OpenRouter answer"}}]}""")
        }
        val orVault = InMemoryAiKeyVault(
            initialConfig = OmniAiConfig(activeProvider = OmniAiProvider.OPENROUTER, allowOfflineFallbackOnError = false),
            initialKeys = mapOf(OmniAiProvider.OPENROUTER to "sk-or-test")
        )
        val orRes = OmniAiHub(orVault, orTransport).generate(OmniAiRequest("Sys", "Hi")) as OmniAiResult.Success
        assertEquals("OpenRouter answer", orRes.text)
        assertEquals("Bearer sk-or-test", orTransport.recordedRequests.single().headers["Authorization"])
        assertEquals("LoreWeaver", orTransport.recordedRequests.single().headers["X-Title"])

        // 2. Anthropic Claude
        val claudeTransport = RecordingTransport {
            OmniHttpResponse(200, """{"content":[{"type":"text","text":"Claude continuity note"}]}""")
        }
        val claudeVault = InMemoryAiKeyVault(
            initialConfig = OmniAiConfig(activeProvider = OmniAiProvider.ANTHROPIC_CLAUDE, allowOfflineFallbackOnError = false),
            initialKeys = mapOf(OmniAiProvider.ANTHROPIC_CLAUDE to "sk-ant-test")
        )
        val claudeRes = OmniAiHub(claudeVault, claudeTransport).generate(OmniAiRequest("Sys", "Audit")) as OmniAiResult.Success
        assertEquals("Claude continuity note", claudeRes.text)
        assertEquals("sk-ant-test", claudeTransport.recordedRequests.single().headers["x-api-key"])
        assertEquals(OmniAiHub.ANTHROPIC_VERSION, claudeTransport.recordedRequests.single().headers["anthropic-version"])

        // 3. OpenAI
        val oaTransport = RecordingTransport {
            OmniHttpResponse(200, """{"choices":[{"message":{"content":"OpenAI reply"}}]}""")
        }
        val oaVault = InMemoryAiKeyVault(
            initialConfig = OmniAiConfig(activeProvider = OmniAiProvider.OPENAI, allowOfflineFallbackOnError = false),
            initialKeys = mapOf(OmniAiProvider.OPENAI to "sk-openai-test")
        )
        val oaRes = OmniAiHub(oaVault, oaTransport).generate(OmniAiRequest("Sys", "Plot")) as OmniAiResult.Success
        assertEquals("OpenAI reply", oaRes.text)
        assertEquals("Bearer sk-openai-test", oaTransport.recordedRequests.single().headers["Authorization"])

        // 4. Local OpenAI-Compat LAN
        val localTransport = RecordingTransport {
            OmniHttpResponse(200, """{"choices":[{"message":{"content":"Local Ollama reply"}}]}""")
        }
        val localVault = InMemoryAiKeyVault(
            initialConfig = OmniAiConfig(
                activeProvider = OmniAiProvider.LOCAL_OPENAI_COMPAT,
                localBaseUrl = "http://192.168.1.50:11434/v1",
                selectedModelByProvider = mapOf(OmniAiProvider.LOCAL_OPENAI_COMPAT to "llama3.2:latest"),
                allowOfflineFallbackOnError = false
            )
        )
        val localRes = OmniAiHub(localVault, localTransport).generate(OmniAiRequest("Sys", "Test")) as OmniAiResult.Success
        assertEquals("Local Ollama reply", localRes.text)
        assertEquals("http://192.168.1.50:11434/v1/chat/completions", localTransport.recordedRequests.single().url)
    }

    @Test
    fun discoverModels_parsesRealProviderPayloadsAndNeverReturnsFakeListOnError() = runBlocking {
        // Direct Gemini models discovery filters to generateContent and strips models/ prefix
        val geminiTransport = RecordingTransport {
            OmniHttpResponse(
                200,
                """{
                  "models": [
                    {"name":"models/gemini-2.5-flash","displayName":"Gemini 2.5 Flash","inputTokenLimit":1048576,"supportedGenerationMethods":["generateContent"]},
                    {"name":"models/text-embedding-004","displayName":"Embedding","supportedGenerationMethods":["embedContent"]}
                  ]
                }"""
            )
        }
        val vault = InMemoryAiKeyVault(
            initialKeys = mapOf(
                OmniAiProvider.DIRECT_GEMINI to "gem-key",
                OmniAiProvider.OPENROUTER to "or-key",
                OmniAiProvider.ANTHROPIC_CLAUDE to "ant-key",
                OmniAiProvider.OPENAI to "oa-key"
            )
        )
        val geminiModels = OmniAiHub(vault, geminiTransport).discoverModels(OmniAiProvider.DIRECT_GEMINI)
        assertTrue(geminiModels is ModelDiscoveryResult.Success)
        val geminiList = (geminiModels as ModelDiscoveryResult.Success).models
        assertEquals(1, geminiList.size)
        assertEquals("gemini-2.5-flash", geminiList.first().id)
        assertEquals(1048576, geminiList.first().contextLength)
        assertEquals("gem-key", geminiTransport.recordedRequests.single().headers["x-goog-api-key"])
        assertFalse(geminiTransport.recordedRequests.single().url.contains("?"))

        // OpenRouter models discovery
        val orTransport = RecordingTransport {
            OmniHttpResponse(
                200,
                """{"data":[{"id":"anthropic/claude-3.7-sonnet","name":"Claude 3.7 Sonnet","context_length":200000}]}"""
            )
        }
        val orModels = OmniAiHub(vault, orTransport).discoverModels(OmniAiProvider.OPENROUTER) as ModelDiscoveryResult.Success
        assertEquals("anthropic/claude-3.7-sonnet", orModels.models.single().id)
        assertEquals(200000, orModels.models.single().contextLength)

        // HTTP 401 failure must propagate real failure — NEVER return fake hardcoded models
        val failingTransport = RecordingTransport {
            OmniHttpResponse(401, """{"error":{"message":"Invalid API key"}}""")
        }
        val failedDiscovery = OmniAiHub(vault, failingTransport).discoverModels(OmniAiProvider.OPENAI)
        assertTrue(failedDiscovery is ModelDiscoveryResult.Failure)
        val failure = failedDiscovery as ModelDiscoveryResult.Failure
        assertEquals(401, failure.httpCode)
        assertTrue(failure.reason.contains("Invalid API key"))
    }

    @Test
    fun openRouterPkceCodec_matchesRfc7636VectorAndValidatesCsrfState() {
        // RFC 7636 Appendix B official S256 test vector
        val rfcVerifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expectedChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        assertEquals(expectedChallenge, OpenRouterPkceCodec.computeCodeChallenge(rfcVerifier))

        val session = OpenRouterPkceCodec.createSession(loopbackPort = 54321)
        assertTrue(session.callbackUrl.startsWith("http://127.0.0.1:54321/callback?state="))

        val authUrl = OpenRouterPkceCodec.buildAuthorizeUrl(session)
        assertTrue(authUrl.startsWith("https://openrouter.ai/auth?"))
        assertTrue(authUrl.contains("code_challenge_method=S256"))

        // Valid callback passes CSRF check
        val ok = OpenRouterPkceCodec.parseCallbackRequestTarget(
            requestTarget = "/callback?state=${session.state}&code=auth_code_999",
            expectedState = session.state
        )
        assertTrue(ok is OpenRouterCallbackParseResult.Success)
        assertEquals("auth_code_999", (ok as OpenRouterCallbackParseResult.Success).code)

        // Tampered state is rejected
        val csrfFail = OpenRouterPkceCodec.parseCallbackRequestTarget(
            requestTarget = "/callback?state=tampered_nonce&code=auth_code_999",
            expectedState = session.state
        )
        assertTrue(csrfFail is OpenRouterCallbackParseResult.Failure)

        // Key exchange body & response parsing
        val body = OpenRouterPkceCodec.buildKeyExchangeRequestBody("auth_code_999", rfcVerifier)
        val parsedBody = OmniJsonCodec.parseObjectOrNull(body)
        assertNotNull(parsedBody)
        assertEquals("auth_code_999", parsedBody?.stringOrNull("code"))
        assertEquals(rfcVerifier, parsedBody?.stringOrNull("code_verifier"))
        assertEquals("sk-or-v1-minted123", OpenRouterPkceCodec.parseKeyExchangeResponse("""{"key":"sk-or-v1-minted123"}"""))
        assertNull(OpenRouterPkceCodec.parseKeyExchangeResponse("""{"error":"bad_code"}"""))
    }

    @Test
    fun microPromptOptimizer_compactsPromptsAndGraphContextWhenEnabled() {
        val verbose = OmniAiRequest(
            systemInstruction = "Please note that you are a lore editor.\n---------\nMake sure to check every rule carefully.   ",
            userPrompt = "Be sure to verify timeline.\n\n\n\n=========\nIn addition to the above, keep notes short.   ",
            maxOutputTokens = 2000
        )

        val disabled = OmniAiMicroPromptOptimizer.optimize(verbose, enabled = false)
        assertEquals(verbose, disabled.request)
        assertEquals(0, disabled.estimatedTokensSaved)

        val enabled = OmniAiMicroPromptOptimizer.optimize(verbose, enabled = true)
        assertTrue(enabled.optimizedChars < enabled.originalChars)
        assertTrue(enabled.estimatedTokensSaved > 0)
        assertTrue(enabled.request.maxOutputTokens <= 700)
        assertFalse(enabled.request.systemInstruction.contains("---------"))
        assertFalse(enabled.request.userPrompt.contains("========="))

        val nodes = listOf(
            LoreNode(id = "l1", title = "Law of Conservation", nodeType = "UNIVERSAL_LAW", traits = "No energy without mass", summary = "All arcane discharges draw thermal energy."),
            LoreNode(id = "c1", title = "Vaelen", nodeType = "CHARACTER", eraTag = "402 AE", traits = "Stoic | Exiled", summary = "Keeper of the northern lantern tower.")
        )
        val links = listOf(LoreLink(id = "e1", sourceNodeId = "l1", targetNodeId = "c1", relationLabel = "constrains"))
        val compact = OmniAiMicroPromptOptimizer.compactWorldGraphContext("Aethelgard", nodes, links)
        assertTrue(compact.contains("LAWS(1):"))
        assertTrue(compact.contains("Law of Conservation"))
        assertTrue(compact.contains("Vaelen"))
        assertTrue(compact.contains("Law of Conservation->Vaelen:constrains"))
    }

    @Test
    fun offlineModeAndFallbackFlag_behaveDeterministically() = runBlocking {
        val failTransport = RecordingTransport {
            OmniHttpResponse(503, """{"error":{"message":"Upstream temporarily unavailable"}}""")
        }

        // 1. Direct OFFLINE mode makes zero HTTP calls
        val offlineHub = OmniAiHub(
            keyVault = InMemoryAiKeyVault(OmniAiConfig(activeProvider = OmniAiProvider.OFFLINE)),
            httpTransport = failTransport
        )
        val offlineRes = offlineHub.generate(OmniAiRequest("Sys", "Check \"Vaelen\" era")) as OmniAiResult.Success
        assertEquals(OmniAiProvider.OFFLINE, offlineRes.providerUsed)
        assertFalse(offlineRes.usedOfflineFallback)
        assertTrue(failTransport.recordedRequests.isEmpty())

        // 2. Cloud failure with allowOfflineFallbackOnError = true falls back cleanly
        val fallbackHub = OmniAiHub(
            keyVault = InMemoryAiKeyVault(
                initialConfig = OmniAiConfig(
                    activeProvider = OmniAiProvider.OPENAI,
                    allowOfflineFallbackOnError = true
                ),
                initialKeys = mapOf(OmniAiProvider.OPENAI to "sk-test")
            ),
            httpTransport = failTransport
        )
        val fbRes = fallbackHub.generate(OmniAiRequest("Sys", "Check canon")) as OmniAiResult.Success
        assertEquals(OmniAiProvider.OFFLINE, fbRes.providerUsed)
        assertTrue(fbRes.usedOfflineFallback)
        assertTrue(fbRes.text.contains("Upstream temporarily unavailable"))

        // 3. Cloud failure with allowOfflineFallbackOnError = false propagates real Failure
        val strictHub = OmniAiHub(
            keyVault = InMemoryAiKeyVault(
                initialConfig = OmniAiConfig(
                    activeProvider = OmniAiProvider.OPENAI,
                    allowOfflineFallbackOnError = false
                ),
                initialKeys = mapOf(OmniAiProvider.OPENAI to "sk-test")
            ),
            httpTransport = failTransport
        )
        val strictRes = strictHub.generate(OmniAiRequest("Sys", "Check canon"))
        assertTrue(strictRes is OmniAiResult.Failure)
        assertEquals(503, (strictRes as OmniAiResult.Failure).httpCode)
    }

    @Test
    fun offlineLoreAdvisor_detectsOrphansDuplicatesMissingErasAndMentionLinks() {
        val nodes = listOf(
            LoreNode(id = "n1", title = "Kaelen", eraTag = "402 AE", summary = "Sworn guardian of Sunspire Citadel."),
            LoreNode(id = "n2", title = "Sunspire Citadel", eraTag = "402 AE", summary = "An ancient obsidian spire."),
            LoreNode(id = "n3", title = "Orphan Relic", eraTag = "", summary = ""),
            LoreNode(id = "n4", title = "Kaelen", eraTag = "402 AE", summary = "Duplicate entry")
        )
        val diag = OfflineLoreAdvisor.analyzeWorldGraph(nodes, emptyList())
        assertEquals(4, diag.nodeCount)
        assertTrue(diag.orphanNodeTitles.contains("Orphan Relic"))
        assertTrue(diag.duplicateTitles.contains("Kaelen"))
        assertTrue(diag.missingEraTitles.contains("Orphan Relic"))
        assertTrue(diag.missingSummaryTitles.contains("Orphan Relic"))
        assertTrue(
            diag.suggestedLinks.any {
                it.sourceTitle == "Kaelen" && it.targetTitle == "Sunspire Citadel"
            }
        )
    }

    @Test
    fun base64Codec_roundTripsStandardAndUrlVariants() {
        val samples = listOf("", "A", "AB", "ABC", "Hello, LoreWeaver PKCE! 1234567890+/=")
        samples.forEach { sample ->
            val bytes = sample.toByteArray(Charsets.UTF_8)
            val std = OmniBase64Codec.encodeStandard(bytes)
            assertEquals(sample, String(OmniBase64Codec.decodeOrNull(std)!!, Charsets.UTF_8))

            val url = OmniBase64Codec.encodeUrlNoPadding(bytes)
            assertFalse(url.contains('+'))
            assertFalse(url.contains('/'))
            assertFalse(url.contains('='))
            assertEquals(sample, String(OmniBase64Codec.decodeOrNull(url)!!, Charsets.UTF_8))
        }
    }

    @Test
    fun configDraftUpdates_preservePerProviderModelsAcrossSwitchesAndPresets() {
        var draft = OmniAiConfig()
            .withSelectedModel(OmniAiProvider.OPENROUTER, "anthropic/claude-3.7-sonnet")
            .withSelectedModel(OmniAiProvider.DIRECT_GEMINI, "gemini-2.5-pro")
            .withSelectedModel(OmniAiProvider.ANTHROPIC_CLAUDE, "claude-opus-4-1")
            .withSelectedModel(OmniAiProvider.OPENAI, "gpt-4.1-mini")
            .withSelectedModel(OmniAiProvider.LOCAL_OPENAI_COMPAT, "qwen2.5:14b")
            .copy(lowTokenMicroPromptMode = true, allowOfflineFallbackOnError = false)

        // Switching across every provider and applying every LocalEndpointPreset must not clobber any saved model
        OmniAiProvider.entries.forEach { provider ->
            draft = draft.withActiveProvider(provider)
        }
        LocalEndpointPreset.entries.forEach { preset ->
            draft = draft.withLocalPreset(preset)
            assertEquals(preset.defaultBaseUrl, draft.localBaseUrl)
            assertTrue(
                "Preset ${preset.name} must pass local endpoint validation",
                OmniEndpointValidator.isAllowedLocalCleartextHost(draft.localBaseUrl)
            )
        }

        assertEquals("anthropic/claude-3.7-sonnet", draft.selectedModelFor(OmniAiProvider.OPENROUTER))
        assertEquals("gemini-2.5-pro", draft.selectedModelFor(OmniAiProvider.DIRECT_GEMINI))
        assertEquals("claude-opus-4-1", draft.selectedModelFor(OmniAiProvider.ANTHROPIC_CLAUDE))
        assertEquals("gpt-4.1-mini", draft.selectedModelFor(OmniAiProvider.OPENAI))
        assertEquals("qwen2.5:14b", draft.selectedModelFor(OmniAiProvider.LOCAL_OPENAI_COMPAT))
        assertEquals("gemini-3.8-flash", draft.selectedModelFor(OmniAiProvider.FIREBASE_STUDIO))
        assertTrue(draft.lowTokenMicroPromptMode)
        assertFalse(draft.allowOfflineFallbackOnError)
    }

    @Test
    fun exchangeOpenRouterPkceCode_savesMintedKeyAndReturnsMaskedPreviewOnly() = runBlocking {
        val vault = InMemoryAiKeyVault()
        val transport = RecordingTransport {
            OmniHttpResponse(200, """{"key":"sk-or-v1-supersecretkey9876"}""")
        }
        val hub = OmniAiHub(keyVault = vault, httpTransport = transport)

        val manualUrl = OpenRouterPkceCodec.buildManualAuthorizeUrl("challenge_xyz")
        assertTrue(manualUrl.startsWith("https://openrouter.ai/auth?"))
        assertTrue(manualUrl.contains("code_challenge=challenge_xyz"))

        val result = hub.exchangeOpenRouterPkceCode("code_abc", "verifier_xyz")
        assertTrue(result.isSuccess)
        val preview = result.getOrThrow()
        assertFalse("Preview must not expose raw secret key", preview.contains("supersecretkey"))
        assertTrue(vault.hasApiKey(OmniAiProvider.OPENROUTER))
        assertEquals("sk-or-v1-supersecretkey9876", vault.getApiKey(OmniAiProvider.OPENROUTER))
        assertEquals(OpenRouterPkceCodec.OPENROUTER_KEY_EXCHANGE_URL, transport.recordedRequests.single().url)
    }
}

