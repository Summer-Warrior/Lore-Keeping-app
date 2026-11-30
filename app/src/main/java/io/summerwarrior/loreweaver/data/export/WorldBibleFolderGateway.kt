package io.summerwarrior.loreweaver.data.export

/**
 * Pure-Kotlin result contract for publishing a World-Bible export bundle
 * (`world_bible.json` + `MPV_01_LORE_AND_WIKI.md`) to a persisted user-selected folder
 * (e.g., `MPV_Ecosystem/Exports/`).
 *
 * Intentionally free of `android.*` imports for Compose Multiplatform portability.
 */
sealed class FolderPublishResult {
    data class Success(
        val folderLabel: String,
        val writtenFiles: List<String>
    ) : FolderPublishResult()

    data class Failure(
        val reason: String
    ) : FolderPublishResult()
}

/**
 * Platform-agnostic gateway interface for mounting a persisted export folder and publishing
 * both standardized World-Bible artifacts in one tap.
 */
interface WorldBibleFolderGateway {
    fun getMountedFolderLabel(): String?
    fun clearMountedFolder()
    fun publishWorldBibleBundle(
        jsonContent: String,
        markdownContent: String
    ): FolderPublishResult

    fun publishWorldBibleBundleWithMedia(
        jsonContent: String,
        markdownContent: String,
        mediaFiles: Map<String, ByteArray>
    ): FolderPublishResult = publishWorldBibleBundle(jsonContent, markdownContent)
}
