package io.summerwarrior.loreweaver.data.ai

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException

/**
 * Result of completing the OpenRouter RFC 7636 PKCE loopback flow and exchanging the authorization
 * code for a scoped OpenRouter API key.
 */
sealed class OpenRouterPkceExchangeResult {
    data class Success(val maskedKeyPreview: String) : OpenRouterPkceExchangeResult()
    data class Failure(val reason: String) : OpenRouterPkceExchangeResult()
}

/**
 * Active loopback listener handle returned immediately so the UI can launch the browser /
 * Custom Tab to [authorizeUrl] while awaiting [awaitCompletion].
 */
class OpenRouterPkceAuthHandle internal constructor(
    val authorizeUrl: String,
    val loopbackPort: Int,
    private val serverSocket: ServerSocket,
    private val session: OpenRouterPkceSession,
    private val keyVault: SecureAiKeyVault,
    private val httpTransport: OmniHttpTransport
) {
    companion object {
        private const val TAG = "OpenRouterPkceManager"
        private const val STATIC_SUCCESS_HTML =
            "<!doctype html><html><head><meta charset=\"utf-8\"><title>LoreWeaver</title>" +
                "<style>body{background:#0A0E17;color:#E2E8F0;font-family:sans-serif;" +
                "display:flex;align-items:center;justify-content:center;height:100vh;margin:0;}" +
                ".card{background:#121826;border:1px solid #00E5FF;border-radius:12px;" +
                "padding:24px 28px;max-width:420px;text-align:center;}</style></head>" +
                "<body><div class=\"card\"><h2>OpenRouter Connected</h2>" +
                "<p>Authorization received. You can return to LoreWeaver now.</p></div></body></html>"
        private const val STATIC_ERROR_HTML =
            "<!doctype html><html><head><meta charset=\"utf-8\"><title>LoreWeaver</title>" +
                "<style>body{background:#0A0E17;color:#E2E8F0;font-family:sans-serif;" +
                "display:flex;align-items:center;justify-content:center;height:100vh;margin:0;}" +
                ".card{background:#121826;border:1px solid #F59E0B;border-radius:12px;" +
                "padding:24px 28px;max-width:420px;text-align:center;}</style></head>" +
                "<body><div class=\"card\"><h2>Authorization Incomplete</h2>" +
                "<p>Please return to LoreWeaver to review the connection status.</p></div></body></html>"
    }

    fun cancel() {
        try {
            if (!serverSocket.isClosed) {
                serverSocket.close()
            }
        } catch (e: IOException) {
            Log.w(TAG, "Error closing OpenRouter PKCE loopback socket during cancel", e)
        }
    }

    /**
     * Suspends on `Dispatchers.IO` waiting for the single `127.0.0.1` callback, validates CSRF
     * `state`, exchanges `code` + `code_verifier` via HTTPS `POST /api/v1/auth/keys`, and stores
     * the minted key in [SecureAiKeyVault].
     */
    suspend fun awaitCompletion(): OpenRouterPkceExchangeResult = withContext(Dispatchers.IO) {
        val codeResult: OpenRouterCallbackParseResult = try {
            serverSocket.use { listener ->
                listener.accept().use { socket ->
                    socket.soTimeout = 10_000
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    val requestLine = reader.readLine().orEmpty()
                    val requestTarget = requestLine.split(' ').getOrNull(1).orEmpty()
                    val parsed = OpenRouterPkceCodec.parseCallbackRequestTarget(
                        requestTarget = requestTarget,
                        expectedState = session.state
                    )

                    val isOk = parsed is OpenRouterCallbackParseResult.Success
                    val html = if (isOk) STATIC_SUCCESS_HTML else STATIC_ERROR_HTML
                    val htmlBytes = html.toByteArray(Charsets.UTF_8)
                    val statusLine = if (isOk) "HTTP/1.1 200 OK" else "HTTP/1.1 400 Bad Request"
                    val httpResponse = "$statusLine\r\n" +
                        "Content-Type: text/html; charset=utf-8\r\n" +
                        "Content-Length: ${htmlBytes.size}\r\n" +
                        "Cache-Control: no-store\r\n" +
                        "Connection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(httpResponse.toByteArray(Charsets.UTF_8))
                        write(htmlBytes)
                        flush()
                    }
                    parsed
                }
            }
        } catch (e: SocketTimeoutException) {
            Log.w(TAG, "OpenRouter PKCE loopback timed out waiting for browser redirect", e)
            OpenRouterCallbackParseResult.Failure("Timed out waiting for OpenRouter login redirect.")
        } catch (e: IOException) {
            Log.w(TAG, "OpenRouter PKCE loopback listener stopped", e)
            OpenRouterCallbackParseResult.Failure("OpenRouter PKCE login was cancelled or interrupted.")
        }

        val authCode = when (codeResult) {
            is OpenRouterCallbackParseResult.Success -> codeResult.code
            is OpenRouterCallbackParseResult.Failure -> {
                return@withContext OpenRouterPkceExchangeResult.Failure(codeResult.reason)
            }
        }

        val exchangeUrl = OmniEndpointValidator.validateCloudHttpsUrl(OpenRouterPkceCodec.OPENROUTER_KEY_EXCHANGE_URL)
            .getOrElse { err ->
                return@withContext OpenRouterPkceExchangeResult.Failure(
                    err.message ?: "Invalid OpenRouter key exchange URL."
                )
            }

        val requestBody = OpenRouterPkceCodec.buildKeyExchangeRequestBody(
            code = authCode,
            codeVerifier = session.codeVerifier,
            codeChallengeMethod = session.codeChallengeMethod
        )
        val response = try {
            httpTransport.execute(
                OmniHttpRequest(
                    method = "POST",
                    url = exchangeUrl,
                    headers = mapOf(
                        "Content-Type" to "application/json",
                        "Accept" to "application/json",
                        "HTTP-Referer" to "https://loreweaver.local",
                        "X-Title" to "LoreWeaver"
                    ),
                    body = requestBody
                )
            )
        } catch (e: IOException) {
            Log.e(TAG, "Network failure during OpenRouter PKCE key exchange", e)
            return@withContext OpenRouterPkceExchangeResult.Failure(
                "Network error exchanging OpenRouter authorization code."
            )
        }

        if (response.statusCode !in 200..299) {
            Log.w(TAG, "OpenRouter key exchange failed with HTTP ${response.statusCode}")
            return@withContext OpenRouterPkceExchangeResult.Failure(
                "OpenRouter key exchange failed (HTTP ${response.statusCode})."
            )
        }

        val mintedKey = OpenRouterPkceCodec.parseKeyExchangeResponse(response.body)
            ?: return@withContext OpenRouterPkceExchangeResult.Failure(
                "OpenRouter key exchange succeeded but did not return an API key."
            )

        keyVault.saveApiKey(OmniAiProvider.OPENROUTER, mintedKey)
        val preview = if (mintedKey.length > 10) {
            "${mintedKey.take(6)}...${mintedKey.takeLast(4)}"
        } else {
            "Saved"
        }
        OpenRouterPkceExchangeResult.Success(maskedKeyPreview = preview)
    }
}

/**
 * Manages ephemeral `127.0.0.1` loopback PKCE authentication sessions for OpenRouter.
 * Never binds to `0.0.0.0` (strictly loopback-only) and never echoes query parameters into HTML.
 */
class OpenRouterLoopbackPkceManager(
    private val keyVault: SecureAiKeyVault,
    private val httpTransport: OmniHttpTransport = HttpUrlConnectionOmniTransport()
) {
    companion object {
        private const val TAG = "OpenRouterPkceManager"
        private const val DEFAULT_TIMEOUT_MS = 180_000
    }

    fun startSession(timeoutMs: Int = DEFAULT_TIMEOUT_MS): Result<OpenRouterPkceAuthHandle> {
        return try {
            val loopbackAddr = InetAddress.getByName(OpenRouterPkceCodec.LOOPBACK_HOST)
            val serverSocket = ServerSocket(0, 1, loopbackAddr).apply {
                soTimeout = timeoutMs.coerceIn(10_000, 300_000)
            }
            val port = serverSocket.localPort
            val session = OpenRouterPkceCodec.createSession(port)
            val authorizeUrl = OpenRouterPkceCodec.buildAuthorizeUrl(session)
            Result.success(
                OpenRouterPkceAuthHandle(
                    authorizeUrl = authorizeUrl,
                    loopbackPort = port,
                    serverSocket = serverSocket,
                    session = session,
                    keyVault = keyVault,
                    httpTransport = httpTransport
                )
            )
        } catch (e: IOException) {
            Log.e(TAG, "Failed to bind 127.0.0.1 ephemeral socket for OpenRouter PKCE", e)
            Result.failure(e)
        }
    }
}
