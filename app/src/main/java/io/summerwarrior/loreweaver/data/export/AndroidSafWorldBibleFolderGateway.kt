package io.summerwarrior.loreweaver.data.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import io.summerwarrior.loreweaver.data.model.LoreMediaRefCodec

/**
 * Android SAF implementation of [WorldBibleFolderGateway] built strictly on the platform's
 * built-in [DocumentsContract] APIs (zero extra Gradle dependencies, zero broad storage permissions).
 *
 * Persists the user-chosen SAF tree URI (for example `MPV_Ecosystem/Exports/`) so subsequent
 * exports overwrite `world_bible.json` and `MPV_01_LORE_AND_WIKI.md` in one tap without creating
 * duplicate `(1)` copies.
 */
class AndroidSafWorldBibleFolderGateway(
    context: Context
) : WorldBibleFolderGateway {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Persists read/write SAF tree access for [treeUri] and returns a human-readable folder label.
     */
    fun mountFolderUri(treeUri: Uri): Result<String> {
        return try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            appContext.contentResolver.takePersistableUriPermission(treeUri, flags)

            val label = resolveFolderLabel(treeUri)
            prefs.edit()
                .putString(KEY_TREE_URI, treeUri.toString())
                .putString(KEY_FOLDER_LABEL, label)
                .apply()

            Result.success(label)
        } catch (e: SecurityException) {
            Log.e(TAG, "Failed to persist SAF folder permission for $treeUri", e)
            Result.failure(
                IllegalStateException(
                    "Android did not grant persistent read/write access to the selected folder. Please pick a standard storage folder such as MPV_Ecosystem/Exports/.",
                    e
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error mounting SAF export folder $treeUri", e)
            Result.failure(e)
        }
    }

    override fun getMountedFolderLabel(): String? {
        val rawUri = prefs.getString(KEY_TREE_URI, null)?.takeIf { it.isNotBlank() } ?: return null
        val treeUri = runCatching { Uri.parse(rawUri) }.getOrNull() ?: run {
            clearPrefsOnly()
            return null
        }

        if (!hasValidPersistedPermission(treeUri)) {
            Log.w(TAG, "Persisted SAF permission for $treeUri is no longer valid; clearing mount.")
            clearPrefsOnly()
            return null
        }

        val storedLabel = prefs.getString(KEY_FOLDER_LABEL, null)?.takeIf { it.isNotBlank() }
        return storedLabel ?: resolveFolderLabel(treeUri)
    }

    override fun clearMountedFolder() {
        val rawUri = prefs.getString(KEY_TREE_URI, null)
        if (!rawUri.isNullOrBlank()) {
            try {
                val uri = Uri.parse(rawUri)
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                appContext.contentResolver.releasePersistableUriPermission(uri, flags)
            } catch (e: SecurityException) {
                Log.w(TAG, "Persisted SAF permission was already revoked for $rawUri", e)
            } catch (e: Exception) {
                Log.w(TAG, "Error releasing persisted SAF permission for $rawUri", e)
            }
        }
        clearPrefsOnly()
    }

    override fun publishWorldBibleBundle(
        jsonContent: String,
        markdownContent: String
    ): FolderPublishResult = publishWorldBibleBundleWithMedia(
        jsonContent = jsonContent,
        markdownContent = markdownContent,
        mediaFiles = emptyMap()
    )

    override fun publishWorldBibleBundleWithMedia(
        jsonContent: String,
        markdownContent: String,
        mediaFiles: Map<String, ByteArray>
    ): FolderPublishResult {
        val rawUri = prefs.getString(KEY_TREE_URI, null)?.takeIf { it.isNotBlank() }
            ?: return FolderPublishResult.Failure(
                "No export folder is mounted yet. Tap 'Mount Export Folder' and select MPV_Ecosystem/Exports/."
            )

        val treeUri = try {
            Uri.parse(rawUri)
        } catch (e: Exception) {
            Log.e(TAG, "Malformed persisted SAF tree URI: $rawUri", e)
            clearPrefsOnly()
            return FolderPublishResult.Failure("Saved export folder link was invalid. Please mount the folder again.")
        }

        if (!hasValidPersistedPermission(treeUri)) {
            Log.w(TAG, "SAF write permission revoked for $treeUri before publish.")
            clearPrefsOnly()
            return FolderPublishResult.Failure(
                "Folder write permission expired or was revoked. Tap 'Mount Export Folder' to re-select MPV_Ecosystem/Exports/."
            )
        }

        val folderLabel = prefs.getString(KEY_FOLDER_LABEL, null)?.takeIf { it.isNotBlank() }
            ?: resolveFolderLabel(treeUri)

        return try {
            val treeDocumentId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocumentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocumentId)

            writeOrReplaceBytes(
                treeUri = treeUri,
                parentDocumentId = treeDocumentId,
                parentDocumentUri = parentDocumentUri,
                fileName = WorldBibleExporter.JSON_FILENAME,
                mimeType = MIME_JSON,
                payloadBytes = jsonContent.toByteArray(Charsets.UTF_8)
            )

            writeOrReplaceBytes(
                treeUri = treeUri,
                parentDocumentId = treeDocumentId,
                parentDocumentUri = parentDocumentUri,
                fileName = WorldBibleExporter.MARKDOWN_FILENAME,
                mimeType = MIME_MARKDOWN,
                payloadBytes = markdownContent.toByteArray(Charsets.UTF_8)
            )

            val writtenPaths = mutableListOf(
                WorldBibleExporter.JSON_FILENAME,
                WorldBibleExporter.MARKDOWN_FILENAME
            )

            val validMediaEntries = mediaFiles.entries.mapNotNull { (rawName, bytes) ->
                val safeName = LoreMediaRefCodec.sanitizeFilename(rawName)
                if (safeName.isEmpty() || bytes.isEmpty()) null else safeName to bytes
            }

            if (validMediaEntries.isNotEmpty()) {
                val mediaDirUri = findOrCreateChildDirectory(
                    treeUri = treeUri,
                    parentDocumentId = treeDocumentId,
                    parentDocumentUri = parentDocumentUri,
                    dirName = MEDIA_SUBFOLDER_NAME
                )
                val mediaDirDocId = DocumentsContract.getDocumentId(mediaDirUri)

                for ((safeName, bytes) in validMediaEntries) {
                    writeOrReplaceBytes(
                        treeUri = treeUri,
                        parentDocumentId = mediaDirDocId,
                        parentDocumentUri = mediaDirUri,
                        fileName = safeName,
                        mimeType = inferImageMimeType(safeName),
                        payloadBytes = bytes
                    )
                    writtenPaths.add("$MEDIA_SUBFOLDER_NAME/$safeName")
                }
            }

            FolderPublishResult.Success(
                folderLabel = folderLabel,
                writtenFiles = writtenPaths
            )
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException writing World-Bible bundle to $folderLabel", e)
            FolderPublishResult.Failure(
                "Access denied while writing to '$folderLabel'. Re-mount the folder and try again."
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to publish World-Bible bundle to $folderLabel", e)
            FolderPublishResult.Failure(
                "Failed to publish to '$folderLabel': ${e.localizedMessage ?: e.javaClass.simpleName}"
            )
        }
    }

    private fun findOrCreateChildDirectory(
        treeUri: Uri,
        parentDocumentId: String,
        parentDocumentUri: Uri,
        dirName: String
    ): Uri {
        val existingDirUri = findChildDocumentUri(treeUri, parentDocumentId, dirName)
        if (existingDirUri != null) {
            return existingDirUri
        }
        return DocumentsContract.createDocument(
            appContext.contentResolver,
            parentDocumentUri,
            DocumentsContract.Document.MIME_TYPE_DIR,
            dirName
        ) ?: throw IllegalStateException("Document provider refused to create '$dirName/' subfolder.")
    }

    private fun inferImageMimeType(fileName: String): String {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".svg") -> "image/svg+xml"
            else -> "application/octet-stream"
        }
    }

    private fun writeOrReplaceBytes(
        treeUri: Uri,
        parentDocumentId: String,
        parentDocumentUri: Uri,
        fileName: String,
        mimeType: String,
        payloadBytes: ByteArray
    ) {
        val existingDocUri = findChildDocumentUri(treeUri, parentDocumentId, fileName)
        val targetUri = existingDocUri
            ?: DocumentsContract.createDocument(
                appContext.contentResolver,
                parentDocumentUri,
                mimeType,
                fileName
            )
            ?: throw IllegalStateException("Document provider refused to create '$fileName'.")

        val stream = try {
            appContext.contentResolver.openOutputStream(targetUri, "wt")
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Document provider does not support 'wt' mode for $fileName; retrying with 'w'", e)
            appContext.contentResolver.openOutputStream(targetUri, "w")
        } ?: throw IllegalStateException("Unable to open output stream for '$fileName'.")

        stream.use { out ->
            out.write(payloadBytes)
            out.flush()
        }
    }

    private fun findChildDocumentUri(
        treeUri: Uri,
        parentDocumentId: String,
        targetDisplayName: String
    ): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )

        return try {
            appContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                if (idIdx < 0 || nameIdx < 0) return null

                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx)
                    if (name != null && name.equals(targetDisplayName, ignoreCase = true)) {
                        val docId = cursor.getString(idIdx)
                        if (!docId.isNullOrBlank()) {
                            return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        }
                    }
                }
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query existing files for '$targetDisplayName' in $treeUri", e)
            null
        }
    }

    private fun hasValidPersistedPermission(treeUri: Uri): Boolean {
        return try {
            appContext.contentResolver.persistedUriPermissions.any { perm ->
                perm.uri == treeUri && perm.isReadPermission && perm.isWritePermission
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to inspect persisted SAF permissions", e)
            false
        }
    }

    private fun resolveFolderLabel(treeUri: Uri): String {
        val treeDocId = try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (e: Exception) {
            Log.w(TAG, "Could not parse tree document ID from $treeUri", e)
            return treeUri.lastPathSegment ?: "Mounted Export Folder"
        }

        // Format "primary:MPV_Ecosystem/Exports" -> "MPV_Ecosystem/Exports" for clarity
        val colonIndex = treeDocId.indexOf(':')
        if (colonIndex >= 0 && colonIndex < treeDocId.lastIndex) {
            val relativePath = treeDocId.substring(colonIndex + 1).trim('/')
            if (relativePath.isNotBlank()) {
                return relativePath
            }
        }

        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        val queriedName = try {
            appContext.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not query display name for SAF folder $treeUri", e)
            null
        }

        return queriedName?.takeIf { it.isNotBlank() }
            ?: treeDocId.ifBlank { "Mounted Export Folder" }
    }

    private fun clearPrefsOnly() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val TAG = "SafWorldBibleGateway"
        private const val PREFS_NAME = "loreweaver_saf_export_folder_prefs"
        private const val KEY_TREE_URI = "mounted_export_tree_uri"
        private const val KEY_FOLDER_LABEL = "mounted_export_folder_label"
        private const val MIME_JSON = "application/json"
        private const val MIME_MARKDOWN = "text/markdown"
        private const val MEDIA_SUBFOLDER_NAME = "media"
        const val RECOMMENDED_FOLDER_PATH = "MPV_Ecosystem/Exports/"
    }
}
