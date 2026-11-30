package io.summerwarrior.loreweaver.data.ai

/**
 * Pure-Kotlin encrypted key-vault & configuration gateway for [OmniAiHub].
 *
 * Platform implementations (e.g., `AndroidSecureAiKeyVault` backed by AndroidKeyStore
 * AES-256-GCM) store provider API keys encrypted at rest and never expose plaintext secrets
 * in logs, URL query parameters, or Firestore documents.
 *
 * Intentionally free of `android.*`, `org.json.*`, and `java.util.Base64` (API 26+) imports.
 */
interface SecureAiKeyVault {
    fun saveApiKey(provider: OmniAiProvider, apiKey: String)
    fun getApiKey(provider: OmniAiProvider): String?
    fun clearApiKey(provider: OmniAiProvider)
    fun hasApiKey(provider: OmniAiProvider): Boolean = !getApiKey(provider).isNullOrBlank()
    fun saveConfig(config: OmniAiConfig)
    fun loadConfig(): OmniAiConfig
    fun clearAll()
}

/**
 * Pure-Kotlin in-memory implementation of [SecureAiKeyVault] for deterministic JVM unit tests
 * and ephemeral fallback sessions.
 */
class InMemoryAiKeyVault(
    initialConfig: OmniAiConfig = OmniAiConfig(),
    initialKeys: Map<OmniAiProvider, String> = emptyMap()
) : SecureAiKeyVault {

    private val lock = Any()
    private val keys = LinkedHashMap<OmniAiProvider, String>().apply {
        initialKeys.forEach { (provider, key) ->
            val trimmed = key.trim()
            if (trimmed.isNotEmpty()) put(provider, trimmed)
        }
    }
    private var config: OmniAiConfig = initialConfig

    override fun saveApiKey(provider: OmniAiProvider, apiKey: String) {
        val trimmed = apiKey.trim()
        synchronized(lock) {
            if (trimmed.isEmpty()) {
                keys.remove(provider)
            } else {
                keys[provider] = trimmed
            }
        }
    }

    override fun getApiKey(provider: OmniAiProvider): String? = synchronized(lock) {
        keys[provider]
    }

    override fun clearApiKey(provider: OmniAiProvider) {
        synchronized(lock) {
            keys.remove(provider)
        }
    }

    override fun hasApiKey(provider: OmniAiProvider): Boolean = synchronized(lock) {
        !keys[provider].isNullOrBlank()
    }

    override fun saveConfig(config: OmniAiConfig) {
        synchronized(lock) {
            this.config = config
        }
    }

    override fun loadConfig(): OmniAiConfig = synchronized(lock) {
        config
    }

    override fun clearAll() {
        synchronized(lock) {
            keys.clear()
            config = OmniAiConfig()
        }
    }
}

/**
 * Pure-Kotlin RFC 4648 Base64 & Base64Url encoder/decoder safe on Android minSdk 24 and plain JVM
 * (avoids `java.util.Base64` which requires API 26+).
 */
object OmniBase64Codec {

    private val STD_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray()
    private val URL_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_".toCharArray()

    private val DECODE_TABLE = IntArray(128) { -1 }.apply {
        for (i in 0..25) this['A'.code + i] = i
        for (i in 0..25) this['a'.code + i] = i + 26
        for (i in 0..9) this['0'.code + i] = i + 52
        this['+'.code] = 62
        this['-'.code] = 62
        this['/'.code] = 63
        this['_'.code] = 63
    }

    fun encodeStandard(input: ByteArray): String {
        if (input.isEmpty()) return ""
        val out = StringBuilder(((input.size + 2) / 3) * 4)
        var i = 0
        while (i < input.size) {
            val b0 = input[i].toInt() and 0xFF
            val hasB1 = i + 1 < input.size
            val hasB2 = i + 2 < input.size
            val b1 = if (hasB1) input[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) input[i + 2].toInt() and 0xFF else 0

            out.append(STD_ALPHABET[b0 ushr 2])
            out.append(STD_ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            out.append(if (hasB1) STD_ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
            out.append(if (hasB2) STD_ALPHABET[b2 and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    fun encodeUrlNoPadding(input: ByteArray): String {
        if (input.isEmpty()) return ""
        val out = StringBuilder((input.size * 4 + 2) / 3)
        var i = 0
        while (i < input.size) {
            val b0 = input[i].toInt() and 0xFF
            val hasB1 = i + 1 < input.size
            val hasB2 = i + 2 < input.size
            val b1 = if (hasB1) input[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) input[i + 2].toInt() and 0xFF else 0

            out.append(URL_ALPHABET[b0 ushr 2])
            out.append(URL_ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (hasB1) {
                out.append(URL_ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
            }
            if (hasB2) {
                out.append(URL_ALPHABET[b2 and 0x3F])
            }
            i += 3
        }
        return out.toString()
    }

    fun decodeOrNull(raw: String): ByteArray? {
        val cleaned = raw.filterNot { it == '\n' || it == '\r' || it == ' ' || it == '\t' }
        if (cleaned.isEmpty()) return ByteArray(0)

        val unpadded = cleaned.trimEnd('=')
        if (unpadded.length % 4 == 1) return null

        val out = ByteArray((unpadded.length * 3) / 4)
        var outIndex = 0
        var i = 0
        while (i < unpadded.length) {
            val c0 = decodeChar(unpadded[i])
            val c1 = if (i + 1 < unpadded.length) decodeChar(unpadded[i + 1]) else -1
            if (c0 < 0 || c1 < 0) return null

            val hasC2 = i + 2 < unpadded.length
            val hasC3 = i + 3 < unpadded.length
            val c2 = if (hasC2) decodeChar(unpadded[i + 2]) else 0
            val c3 = if (hasC3) decodeChar(unpadded[i + 3]) else 0
            if ((hasC2 && c2 < 0) || (hasC3 && c3 < 0)) return null

            out[outIndex++] = ((c0 shl 2) or (c1 ushr 4)).toByte()
            if (hasC2 && outIndex < out.size) {
                out[outIndex++] = (((c1 and 0x0F) shl 4) or (c2 ushr 2)).toByte()
            }
            if (hasC3 && outIndex < out.size) {
                out[outIndex++] = (((c2 and 0x03) shl 6) or c3).toByte()
            }
            i += 4
        }
        return if (outIndex == out.size) out else out.copyOf(outIndex)
    }

    private fun decodeChar(ch: Char): Int {
        val code = ch.code
        return if (code in 0..127) DECODE_TABLE[code] else -1
    }
}
