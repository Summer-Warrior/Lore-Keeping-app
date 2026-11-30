package io.summerwarrior.loreweaver.data.ai

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Pure-Kotlin RFC 7636 PKCE codec, loopback callback parser, and key-exchange payload builder for
 * OpenRouter (`https://openrouter.ai/auth` -> `http://127.0.0.1:<port>/callback` ->
 * `https://openrouter.ai/api/v1/auth/keys`).
 *
 * Intentionally free of `android.*`, `org.json.*`, and `java.util.Base64` imports so it works on
 * Android minSdk 24, plain JUnit JVM tests, and Compose Multiplatform desktop targets.
 */
data class OpenRouterPkceSession(
    val codeVerifier: String,
    val codeChallenge: String,
    val state: String,
    val callbackUrl: String,
    val codeChallengeMethod: String = "S256"
)

sealed class OpenRouterCallbackParseResult {
    data class Success(val code: String) : OpenRouterCallbackParseResult()
    data class Failure(val reason: String) : OpenRouterCallbackParseResult()
}

object OpenRouterPkceCodec {

    const val OPENROUTER_AUTH_URL = "https://openrouter.ai/auth"
    const val OPENROUTER_KEY_EXCHANGE_URL = "https://openrouter.ai/api/v1/auth/keys"
    const val LOOPBACK_HOST = "127.0.0.1"

    private val secureRandom = SecureRandom()

    fun generateCodeVerifier(numBytes: Int = 48): String {
        val safeLen = numBytes.coerceIn(32, 96)
        val bytes = ByteArray(safeLen)
        secureRandom.nextBytes(bytes)
        return OmniBase64Codec.encodeUrlNoPadding(bytes)
    }

    fun generateStateNonce(numBytes: Int = 24): String {
        val safeLen = numBytes.coerceIn(16, 48)
        val bytes = ByteArray(safeLen)
        secureRandom.nextBytes(bytes)
        return OmniBase64Codec.encodeUrlNoPadding(bytes)
    }

    /**
     * Computes RFC 7636 S256 challenge: `BASE64URL-ENCODE(SHA-256(ASCII(code_verifier)))`.
     */
    fun computeCodeChallenge(codeVerifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        return OmniBase64Codec.encodeUrlNoPadding(digest)
    }

    /**
     * Creates a new OpenRouter PKCE session bound strictly to `http://127.0.0.1:<port>/callback`.
     */
    fun createSession(loopbackPort: Int): OpenRouterPkceSession {
        require(loopbackPort in 1024..65535) {
            "Loopback callback port must be an unprivileged port in 1024..65535 (got $loopbackPort)."
        }
        val verifier = generateCodeVerifier()
        val challenge = computeCodeChallenge(verifier)
        val state = generateStateNonce()
        val callbackUrl = "http://$LOOPBACK_HOST:$loopbackPort/callback?state=$state"
        return OpenRouterPkceSession(
            codeVerifier = verifier,
            codeChallenge = challenge,
            state = state,
            callbackUrl = callbackUrl
        )
    }

    /**
     * Builds the HTTPS OpenRouter PKCE authorization URL.
     */
    fun buildAuthorizeUrl(session: OpenRouterPkceSession): String {
        val encodedCallback = URLEncoder.encode(session.callbackUrl, "UTF-8")
        val encodedChallenge = URLEncoder.encode(session.codeChallenge, "UTF-8")
        return "$OPENROUTER_AUTH_URL" +
            "?callback_url=$encodedCallback" +
            "&code_challenge=$encodedChallenge" +
            "&code_challenge_method=${session.codeChallengeMethod}"
    }

    /**
     * Builds a manual-fallback OpenRouter PKCE authorization URL without a `127.0.0.1` loopback
     * port so users can authorize in the browser and copy the returned `code` parameter manually.
     */
    fun buildManualAuthorizeUrl(
        codeChallenge: String,
        codeChallengeMethod: String = "S256"
    ): String {
        val encodedCallback = URLEncoder.encode("https://openrouter.ai", "UTF-8")
        val encodedChallenge = URLEncoder.encode(codeChallenge, "UTF-8")
        return "$OPENROUTER_AUTH_URL" +
            "?callback_url=$encodedCallback" +
            "&code_challenge=$encodedChallenge" +
            "&code_challenge_method=$codeChallengeMethod"
    }

    /**
     * Parses an incoming loopback HTTP request target (e.g. `/callback?state=...&code=...`),
     * validating the CSRF `state` nonce in constant time before returning the authorization `code`.
     */
    fun parseCallbackRequestTarget(
        requestTarget: String,
        expectedState: String
    ): OpenRouterCallbackParseResult {
        val cleanTarget = requestTarget.trim()
        if (cleanTarget.isEmpty()) {
            return OpenRouterCallbackParseResult.Failure("Empty loopback callback request.")
        }
        val path = cleanTarget.substringBefore('?')
        if (path != "/callback" && path != "/callback/") {
            return OpenRouterCallbackParseResult.Failure("Unexpected callback path '$path'.")
        }
        val query = cleanTarget.substringAfter('?', "")
        if (query.isBlank()) {
            return OpenRouterCallbackParseResult.Failure("Callback did not include query parameters.")
        }

        val params = LinkedHashMap<String, String>()
        query.split('&').forEach { pair ->
            if (pair.isBlank()) return@forEach
            val eqIdx = pair.indexOf('=')
            val rawKey = if (eqIdx >= 0) pair.substring(0, eqIdx) else pair
            val rawVal = if (eqIdx >= 0) pair.substring(eqIdx + 1) else ""
            val key = decodeQueryComponent(rawKey)
            val value = decodeQueryComponent(rawVal)
            if (key.isNotEmpty()) {
                params[key] = value
            }
        }

        val error = params["error"]?.trim().orEmpty()
        if (error.isNotEmpty()) {
            val desc = params["error_description"]?.trim().orEmpty()
            val detail = if (desc.isNotEmpty()) "$error ($desc)" else error
            return OpenRouterCallbackParseResult.Failure("OpenRouter authorization declined: $detail")
        }

        val receivedState = params["state"]?.trim().orEmpty()
        if (expectedState.isBlank() || !constantTimeEquals(receivedState, expectedState)) {
            return OpenRouterCallbackParseResult.Failure(
                "OpenRouter PKCE state verification failed (possible CSRF mismatch)."
            )
        }

        val code = params["code"]?.trim().orEmpty()
        if (code.isEmpty()) {
            return OpenRouterCallbackParseResult.Failure("OpenRouter callback is missing the authorization code.")
        }
        return OpenRouterCallbackParseResult.Success(code)
    }

    /**
     * Builds the strict JSON request body for `POST https://openrouter.ai/api/v1/auth/keys`.
     */
    fun buildKeyExchangeRequestBody(
        code: String,
        codeVerifier: String,
        codeChallengeMethod: String = "S256"
    ): String {
        return "{" +
            "\"code\":\"${OmniJsonCodec.escapeString(code.trim())}\"," +
            "\"code_verifier\":\"${OmniJsonCodec.escapeString(codeVerifier.trim())}\"," +
            "\"code_challenge_method\":\"${OmniJsonCodec.escapeString(codeChallengeMethod.trim())}\"" +
            "}"
    }

    /**
     * Extracts the minted OpenRouter API key from the key-exchange JSON response (`{"key":"sk-or-..."}`).
     */
    fun parseKeyExchangeResponse(rawJson: String): String? {
        val root = OmniJsonCodec.parseObjectOrNull(rawJson) ?: return null
        val key = root.stringOrNull("key")?.trim()
        return key?.takeIf { it.isNotEmpty() }
    }

    private fun decodeQueryComponent(raw: String): String {
        return try {
            URLDecoder.decode(raw, "UTF-8")
        } catch (_: IllegalArgumentException) {
            raw
        }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        val aBytes = a.toByteArray(Charsets.UTF_8)
        val bBytes = b.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(aBytes, bBytes)
    }
}
