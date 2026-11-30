package io.summerwarrior.loreweaver.data.export

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

class WorldBibleFolderGatewayContractTest {

    private class InMemoryFolderGateway : WorldBibleFolderGateway {
        var mountedLabel: String? = "MPV_Ecosystem/Exports"
        val written = linkedMapOf<String, String>()

        override fun getMountedFolderLabel(): String? = mountedLabel

        override fun clearMountedFolder() {
            mountedLabel = null
        }

        override fun publishWorldBibleBundle(
            jsonContent: String,
            markdownContent: String
        ): FolderPublishResult {
            val label = mountedLabel ?: return FolderPublishResult.Failure("No folder mounted")
            written[WorldBibleExporter.JSON_FILENAME] = jsonContent
            written[WorldBibleExporter.MARKDOWN_FILENAME] = markdownContent
            return FolderPublishResult.Success(
                folderLabel = label,
                writtenFiles = listOf(
                    WorldBibleExporter.JSON_FILENAME,
                    WorldBibleExporter.MARKDOWN_FILENAME
                )
            )
        }
    }

    @Test
    fun pureKotlinGateway_publishesBothFilesAndHandlesClear() {
        val gateway = InMemoryFolderGateway()
        assertEquals("MPV_Ecosystem/Exports", gateway.getMountedFolderLabel())

        val result = gateway.publishWorldBibleBundle("{\"schemaVersion\":\"1.0.0\"}", "# Codex")
        assertTrue(result is FolderPublishResult.Success)
        val success = result as FolderPublishResult.Success
        assertEquals("MPV_Ecosystem/Exports", success.folderLabel)
        assertEquals(
            listOf(WorldBibleExporter.JSON_FILENAME, WorldBibleExporter.MARKDOWN_FILENAME),
            success.writtenFiles
        )

        gateway.clearMountedFolder()
        assertNull(gateway.getMountedFolderLabel())

        val failed = gateway.publishWorldBibleBundle("{}", "# Codex")
        assertTrue(failed is FolderPublishResult.Failure)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class AndroidSafWorldBibleFolderGatewayTest {

    @Test
    fun unmountedGateway_returnsNullLabelAndClearFailureMessage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val gateway = AndroidSafWorldBibleFolderGateway(context)
        gateway.clearMountedFolder()

        assertNull(gateway.getMountedFolderLabel())

        val result = gateway.publishWorldBibleBundle(
            jsonContent = "{\"schemaVersion\":\"1.0.0\"}",
            markdownContent = "# World"
        )
        assertTrue(result is FolderPublishResult.Failure)
        val failure = result as FolderPublishResult.Failure
        assertTrue(failure.reason.contains("MPV_Ecosystem/Exports/"))
    }
}
