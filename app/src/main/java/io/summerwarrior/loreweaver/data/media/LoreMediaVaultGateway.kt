package io.summerwarrior.loreweaver.data.media

/**
 * Pure-Kotlin result contract for persisting a binary media asset into the local media vault.
 *
 * Intentionally free of `android.*` and `org.json.*` imports for Compose Multiplatform portability.
 */
sealed class MediaSaveResult {
    data class Saved(
        val filename: String,
        val byteCount: Long
    ) : MediaSaveResult()

    data class Failure(
        val reason: String
    ) : MediaSaveResult()
}

/**
 * Platform-agnostic local media vault interface. Binary image bytes stay on local storage
 * (and optional user-mounted SAF export folders) rather than bloating Firestore or Git.
 */
interface LoreMediaVaultGateway {
    fun saveImageBytes(filename: String, bytes: ByteArray): MediaSaveResult
    fun hasImage(filename: String): Boolean
    fun readImageBytes(filename: String): ByteArray?
    fun listStoredFilenames(): Set<String>
    fun deleteImage(filename: String): Boolean
}
