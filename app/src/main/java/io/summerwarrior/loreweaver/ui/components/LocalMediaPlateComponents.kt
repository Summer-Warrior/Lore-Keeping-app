package io.summerwarrior.loreweaver.ui.components

import android.graphics.BitmapFactory
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.summerwarrior.loreweaver.data.media.AndroidLocalMediaVault
import io.summerwarrior.loreweaver.data.model.LoreMediaRef
import io.summerwarrior.loreweaver.ui.theme.AstrolabeGold
import io.summerwarrior.loreweaver.ui.theme.FoundryBorderSubtle
import io.summerwarrior.loreweaver.ui.theme.FoundryCardSurface
import io.summerwarrior.loreweaver.ui.theme.FoundryCyanAccent
import io.summerwarrior.loreweaver.ui.theme.FoundryObsidianBg
import io.summerwarrior.loreweaver.ui.theme.MutedStarlight
import io.summerwarrior.loreweaver.ui.theme.ParchmentWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

private const val MEDIA_PLATE_TAG = "LocalMediaPlates"

/**
 * Decodes a local image file into a Jetpack Compose [ImageBitmap] using [BitmapFactory.Options]
 * power-of-2 `inSampleSize` downsampling so high-resolution textbook plates never exhaust RAM.
 */
fun decodeSampledImageBitmap(file: File, maxDimensionPx: Int): ImageBitmap? {
    if (!file.exists() || !file.isFile || file.length() <= 0L) return null
    val safeMaxDim = maxDimensionPx.coerceAtLeast(128)
    return try {
        val boundsOpts = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        val rawWidth = boundsOpts.outWidth
        val rawHeight = boundsOpts.outHeight
        if (rawWidth <= 0 || rawHeight <= 0) {
            Log.w(MEDIA_PLATE_TAG, "Unable to read image bounds for ${file.name}")
            return null
        }

        var sampleSize = 1
        while (max(rawWidth / sampleSize, rawHeight / sampleSize) > safeMaxDim) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inJustDecodeBounds = false
        }
        BitmapFactory.decodeFile(file.absolutePath, decodeOpts)?.asImageBitmap()
    } catch (e: OutOfMemoryError) {
        Log.e(MEDIA_PLATE_TAG, "OutOfMemoryError decoding ${file.name}", e)
        null
    } catch (e: Exception) {
        Log.e(MEDIA_PLATE_TAG, "Failed to decode local media plate ${file.name}", e)
        null
    }
}

private sealed interface PlateLoadState {
    data object Loading : PlateLoadState
    data class Ready(val bitmap: ImageBitmap) : PlateLoadState
    data object Missing : PlateLoadState
    data object DecodeFailed : PlateLoadState
}

/**
 * Hardware-Foundry Obsidian textbook figure plate gallery.
 * Displays each [LoreMediaRef] as a crisp bordered plate with slot pill badge, filename, caption,
 * and tap-to-zoom lightbox trigger, or a clear Missing Plate indicator when the file is not yet
 * present in [mediaVault].
 */
@Composable
fun LoreMediaPlateGallery(
    mediaRefs: List<LoreMediaRef>,
    mediaVault: AndroidLocalMediaVault,
    onZoomPlate: (LoreMediaRef) -> Unit,
    modifier: Modifier = Modifier,
    sectionTitle: String = "TEXTBOOK FIGURE PLATES"
) {
    if (mediaRefs.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("lore_media_plate_gallery"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Image,
                    contentDescription = null,
                    tint = FoundryCyanAccent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "$sectionTitle (${mediaRefs.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = FoundryCyanAccent,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp
                )
            }
            Text(
                text = "Tap plate to inspect",
                style = MaterialTheme.typography.labelSmall,
                color = MutedStarlight
            )
        }

        mediaRefs.forEachIndexed { index, mediaRef ->
            LoreMediaFigurePlateCard(
                mediaRef = mediaRef,
                plateIndex = index + 1,
                mediaVault = mediaVault,
                onClick = { onZoomPlate(mediaRef) }
            )
        }
    }
}

@Composable
private fun LoreMediaFigurePlateCard(
    mediaRef: LoreMediaRef,
    plateIndex: Int,
    mediaVault: AndroidLocalMediaVault,
    onClick: () -> Unit
) {
    val resolvedFile = remember(mediaRef.filename) {
        mediaVault.resolveImageFile(mediaRef.filename)
    }
    val fileModified = resolvedFile?.lastModified() ?: -1L
    val loadState by produceState<PlateLoadState>(
        initialValue = if (resolvedFile == null) PlateLoadState.Missing else PlateLoadState.Loading,
        key1 = mediaRef.filename,
        key2 = fileModified
    ) {
        val file = mediaVault.resolveImageFile(mediaRef.filename)
        if (file == null) {
            value = PlateLoadState.Missing
            return@produceState
        }
        value = PlateLoadState.Loading
        val bmp = withContext(Dispatchers.IO) {
            decodeSampledImageBitmap(file, maxDimensionPx = 820)
        }
        value = if (bmp != null) PlateLoadState.Ready(bmp) else PlateLoadState.DecodeFailed
    }

    Surface(
        color = FoundryCardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (loadState is PlateLoadState.Ready) {
                FoundryCyanAccent.copy(alpha = 0.45f)
            } else {
                AstrolabeGold.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = loadState is PlateLoadState.Ready, onClick = onClick)
            .testTag("media_plate_card_${mediaRef.filename}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Cyan technical accent header rule
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(
                        if (loadState is PlateLoadState.Ready) FoundryCyanAccent else AstrolabeGold
                    )
            )

            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Plate header row: Fig # + Slot pill + Filename
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "FIG $plateIndex",
                            style = MaterialTheme.typography.labelSmall,
                            color = FoundryCyanAccent,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Surface(
                            color = FoundryCyanAccent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, FoundryCyanAccent.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = mediaRef.slot.replace('_', ' ').uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = FoundryCyanAccent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = mediaRef.filename,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedStarlight,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Image viewport or missing-file card
                when (val state = loadState) {
                    is PlateLoadState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(FoundryObsidianBg)
                                .border(1.dp, FoundryBorderSubtle, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = FoundryCyanAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    is PlateLoadState.Ready -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 140.dp, max = 260.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(FoundryObsidianBg)
                                .border(1.dp, FoundryBorderSubtle, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = state.bitmap,
                                contentDescription = mediaRef.caption.ifBlank {
                                    "Media plate ${mediaRef.filename}"
                                },
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Surface(
                                color = FoundryObsidianBg.copy(alpha = 0.82f),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, FoundryCyanAccent.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ZoomIn,
                                        contentDescription = "Zoom figure plate",
                                        tint = FoundryCyanAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Zoom",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FoundryCyanAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    is PlateLoadState.Missing,
                    is PlateLoadState.DecodeFailed -> {
                        Surface(
                            color = FoundryObsidianBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BrokenImage,
                                    contentDescription = null,
                                    tint = AstrolabeGold,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (state is PlateLoadState.Missing) {
                                            "Missing Local Image Plate"
                                        } else {
                                            "Could Not Decode Image Plate"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AstrolabeGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Expected '${mediaRef.filename}' (slot: ${mediaRef.slot}). Attach or bind via Notebook Import or Node Editor.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedStarlight
                                    )
                                }
                            }
                        }
                    }
                }

                if (mediaRef.caption.isNotBlank()) {
                    Text(
                        text = mediaRef.caption,
                        style = MaterialTheme.typography.bodySmall,
                        color = ParchmentWhite,
                        fontStyle = FontStyle.Italic,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

/**
 * Full-screen Hardware-Foundry Obsidian pinch-to-zoom & pan lightbox for inspecting high-resolution
 * local media plates without cropping or memory spikes.
 */
@Composable
fun LoreMediaZoomLightboxDialog(
    mediaRef: LoreMediaRef,
    mediaVault: AndroidLocalMediaVault,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        BackHandler(onBack = onDismiss)

        var scale by remember(mediaRef.filename) { mutableFloatStateOf(1f) }
        var offset by remember(mediaRef.filename) { mutableStateOf(Offset.Zero) }

        val loadState by produceState<PlateLoadState>(
            initialValue = PlateLoadState.Loading,
            key1 = mediaRef.filename
        ) {
            val file = mediaVault.resolveImageFile(mediaRef.filename)
            if (file == null) {
                value = PlateLoadState.Missing
                return@produceState
            }
            val bitmap = withContext(Dispatchers.IO) {
                decodeSampledImageBitmap(file, maxDimensionPx = 2048)
            }
            value = if (bitmap != null) PlateLoadState.Ready(bitmap) else PlateLoadState.DecodeFailed
        }

        Surface(
            color = FoundryObsidianBg,
            modifier = Modifier
                .fillMaxSize()
                .testTag("lore_media_zoom_lightbox")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Control Strip
                Surface(
                    color = FoundryCardSurface,
                    border = BorderStroke(1.dp, FoundryBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = FoundryCyanAccent.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, FoundryCyanAccent.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = mediaRef.slot.replace('_', ' ').uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FoundryCyanAccent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "${(scale * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AstrolabeGold,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = mediaRef.filename,
                                style = MaterialTheme.typography.bodySmall,
                                color = ParchmentWhite,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    scale = 1f
                                    offset = Offset.Zero
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("lightbox_reset_zoom_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Reset Zoom",
                                    tint = FoundryCyanAccent
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("lightbox_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close Lightbox",
                                    tint = ParchmentWhite
                                )
                            }
                        }
                    }
                }

                // Pinch-to-zoom & pan viewport
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(FoundryObsidianBg)
                        .pointerInput(mediaRef.filename) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 5f)
                                scale = nextScale
                                offset = if (nextScale <= 1.01f) {
                                    Offset.Zero
                                } else {
                                    val maxOffsetX = size.width * (nextScale - 1f) * 0.55f
                                    val maxOffsetY = size.height * (nextScale - 1f) * 0.55f
                                    Offset(
                                        x = (offset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                                        y = (offset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    when (val state = loadState) {
                        is PlateLoadState.Loading -> {
                            CircularProgressIndicator(color = FoundryCyanAccent)
                        }

                        is PlateLoadState.Ready -> {
                            Image(
                                bitmap = state.bitmap,
                                contentDescription = mediaRef.caption.ifBlank { mediaRef.filename },
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        translationX = offset.x,
                                        translationY = offset.y
                                    )
                            )
                        }

                        is PlateLoadState.Missing,
                        is PlateLoadState.DecodeFailed -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BrokenImage,
                                    contentDescription = null,
                                    tint = AstrolabeGold,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Image plate '${mediaRef.filename}' is unavailable in local vault.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ParchmentWhite
                                )
                            }
                        }
                    }
                }

                // Caption Footer
                Surface(
                    color = FoundryCardSurface,
                    border = BorderStroke(1.dp, FoundryBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (mediaRef.caption.isNotBlank()) {
                            Text(
                                text = mediaRef.caption,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentWhite,
                                fontStyle = FontStyle.Italic
                            )
                        }
                        Text(
                            text = "Pinch to zoom (100%–500%) • Drag to pan • Tap Reset to center",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedStarlight
                        )
                    }
                }
            }
        }
    }
}
