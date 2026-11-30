package io.summerwarrior.loreweaver.data.media

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import io.summerwarrior.loreweaver.data.model.LoreMediaRefCodec
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Android local file vault implementing [LoreMediaVaultGateway].
 *
 * Stores binary image plates inside app-private storage (`filesDir/lore_media`), enforcing
 * path-traversal sanitization and a 12 MB per-image guard so raw binaries never enter Firestore.
 */
class AndroidLocalMediaVault(
    context: Context
) : LoreMediaVaultGateway {

    private val appContext = context.applicationContext
    private val vaultDir: File = File(appContext.filesDir, VAULT_DIRECTORY_NAME)

    override fun saveImageBytes(filename: String, bytes: ByteArray): MediaSaveResult {
        val safeName = LoreMediaRefCodec.sanitizeFilename(filename)
        if (safeName.isEmpty()) {
            return MediaSaveResult.Failure("Image filename is invalid or empty.")
        }
        if (bytes.isEmpty()) {
            return MediaSaveResult.Failure("Image data for '$safeName' is empty.")
        }
        if (bytes.size > MAX_IMAGE_BYTES) {
            return MediaSaveResult.Failure(
                "Image '$safeName' exceeds the ${MAX_IMAGE_BYTES / (1024 * 1024)} MB per-image limit."
            )
        }

        return try {
            ensureVaultDirectory()
            val target = resolveSafeFile(safeName)
                ?: return MediaSaveResult.Failure("Rejected unsafe path for '$safeName'.")
            target.writeBytes(bytes)
            MediaSaveResult.Saved(filename = safeName, byteCount = bytes.size.toLong())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save media image '$safeName'", e)
            MediaSaveResult.Failure(
                "Could not save '$safeName': ${e.localizedMessage ?: e.javaClass.simpleName}"
            )
        }
    }

    override fun hasImage(filename: String): Boolean {
        val file = resolveImageFile(filename) ?: return false
        return file.isFile && file.length() > 0L
    }

    override fun readImageBytes(filename: String): ByteArray? {
        val file = resolveImageFile(filename) ?: return null
        return try {
            if (!file.isFile) return null
            if (file.length() > MAX_IMAGE_BYTES) {
                Log.w(TAG, "Refusing to read oversized local media file '${file.name}' (${file.length()} bytes)")
                return null
            }
            file.readBytes()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read media image '${file.name}'", e)
            null
        }
    }

    override fun listStoredFilenames(): Set<String> {
        return try {
            if (!vaultDir.exists() || !vaultDir.isDirectory) return emptySet()
            vaultDir.listFiles()
                ?.asSequence()
                ?.filter { it.isFile && it.length() > 0L }
                ?.map { it.name }
                ?.toSet()
                ?: emptySet()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to list local media vault files", e)
            emptySet()
        }
    }

    override fun deleteImage(filename: String): Boolean {
        val file = resolveImageFile(filename) ?: return false
        return try {
            file.delete()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete media image '${file.name}'", e)
            false
        }
    }

    /**
     * Resolves a stored media plate [File] inside the private vault directory, returning `null`
     * if missing or if the sanitized filename fails path validation.
     */
    fun resolveImageFile(filename: String): File? {
        val safeName = LoreMediaRefCodec.sanitizeFilename(filename)
        if (safeName.isEmpty()) return null
        val file = resolveSafeFile(safeName) ?: return null
        return if (file.exists() && file.isFile) file else null
    }

    /**
     * Imports a user-selected image URI (Photo Picker or SAF) into the local media vault.
     * Resolves `OpenableColumns.DISPLAY_NAME`, falling back to [preferredFilename] or a timestamped PNG name.
     */
    fun importImageFromUri(uri: Uri, preferredFilename: String? = null): MediaSaveResult {
        val resolvedName = queryDisplayName(uri)
            ?.takeIf { it.isNotBlank() }
            ?: preferredFilename?.takeIf { it.isNotBlank() }
            ?: "plate_${System.currentTimeMillis()}.png"

        val safeName = LoreMediaRefCodec.sanitizeFilename(resolvedName)
            .ifEmpty { "plate_${System.currentTimeMillis()}.png" }

        return try {
            val bytes = readBoundedBytes(uri, MAX_IMAGE_BYTES)
                ?: return MediaSaveResult.Failure("Could not open selected image URI.")
            saveImageBytes(safeName, bytes)
        } catch (e: OversizedMediaException) {
            Log.e(TAG, "Selected image '$safeName' exceeded 12 MB limit", e)
            MediaSaveResult.Failure(e.message ?: "Selected image exceeds the 12 MB limit.")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import image from URI $uri", e)
            MediaSaveResult.Failure(
                "Could not import image '$safeName': ${e.localizedMessage ?: e.javaClass.simpleName}"
            )
        }
    }

    /**
     * Imports a user-selected image URI into the local media vault under an exact sanitized
     * [targetFilename] (used when binding a missing Notebook media plate slot directly).
     */
    fun importImageToExactFilename(uri: Uri, targetFilename: String): MediaSaveResult {
        val safeName = LoreMediaRefCodec.sanitizeFilename(targetFilename)
        if (safeName.isEmpty()) {
            return MediaSaveResult.Failure("Target media slot filename is invalid.")
        }
        return try {
            val bytes = readBoundedBytes(uri, MAX_IMAGE_BYTES)
                ?: return MediaSaveResult.Failure("Could not open selected image URI.")
            saveImageBytes(safeName, bytes)
        } catch (e: OversizedMediaException) {
            Log.e(TAG, "Selected image for '$safeName' exceeded 12 MB limit", e)
            MediaSaveResult.Failure(e.message ?: "Selected image exceeds the 12 MB limit.")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to bind image URI $uri to '$safeName'", e)
            MediaSaveResult.Failure(
                "Could not bind image '$safeName': ${e.localizedMessage ?: e.javaClass.simpleName}"
            )
        }
    }

    /**
     * Reads a large UTF-8 text document (such as a Google Docs `.md` export containing multiple
     * embedded Base64 images) up to [maxBytes] (default 24 MB) without truncating at 256 KB.
     */
    fun readLargeTextDocumentFromUri(
        uri: Uri,
        maxBytes: Int = DEFAULT_MAX_TEXT_DOC_BYTES
    ): Result<String> {
        return try {
            val bytes = readBoundedBytes(uri, maxBytes)
                ?: return Result.failure(IllegalStateException("Unable to open input stream for selected document."))
            val text = bytes.toString(Charsets.UTF_8)
            if (text.isBlank()) {
                Result.failure(IllegalStateException("Selected document is empty."))
            } else {
                Result.success(text)
            }
        } catch (e: OversizedMediaException) {
            Log.e(TAG, "Selected text document exceeded $maxBytes byte limit for $uri", e)
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read large text document from $uri", e)
            Result.failure(e)
        }
    }

    private fun readBoundedBytes(uri: Uri, maxBytes: Int): ByteArray? {
        val inputStream = appContext.contentResolver.openInputStream(uri) ?: return null
        return inputStream.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    throw OversizedMediaException(
                        "File exceeds the ${maxBytes / (1024 * 1024)} MB safety limit."
                    )
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not resolve DISPLAY_NAME for URI $uri", e)
            null
        }
    }

    private fun ensureVaultDirectory() {
        if (!vaultDir.exists() && !vaultDir.mkdirs()) {
            throw IllegalStateException("Unable to create local media vault directory at ${vaultDir.absolutePath}")
        }
    }

    private fun resolveSafeFile(safeFilename: String): File? {
        val baseCanonical = vaultDir.canonicalPath
        val candidate = File(vaultDir, safeFilename)
        val candidateCanonical = candidate.canonicalPath
        return if (candidateCanonical.startsWith(baseCanonical + File.separator)) {
            candidate
        } else {
            Log.e(TAG, "Path traversal blocked for media filename '$safeFilename'")
            null
        }
    }

    private class OversizedMediaException(message: String) : IllegalStateException(message)

    companion object {
        private const val TAG = "AndroidLocalMediaVault"
        private const val VAULT_DIRECTORY_NAME = "lore_media"
        const val MAX_IMAGE_BYTES = 12 * 1024 * 1024
        const val DEFAULT_MAX_TEXT_DOC_BYTES = 24 * 1024 * 1024
    }
}
