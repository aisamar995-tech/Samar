package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.CropRotate
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.JsonListCodec
import com.example.data.PhotoAdjustments
import com.example.data.ProjectEntity
import com.example.data.ProjectType
import com.example.data.StickerOverlay
import com.example.data.TextOverlay
import com.example.media.ExportResult
import com.example.media.FilterMatrixBuilder
import com.example.media.PhotoProcessor
import com.example.media.ShareHelper
import com.example.ui.AiTaskState
import com.example.ui.SamarStudioViewModel
import com.example.ui.components.ShimmerLoadingBox
import com.example.ui.theme.SamarSuccess
import com.example.ui.theme.StudioCanvasDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class PhotoToolTab(val label: String, val icon: ImageVector) {
    ADJUST("Adjust", Icons.Rounded.Tune),
    FILTERS("Filters", Icons.Rounded.AutoFixHigh),
    CROP("Crop", Icons.Rounded.CropRotate),
    TEXT("Text", Icons.Rounded.TextFields),
    STICKERS("Stickers", Icons.Rounded.EmojiEmotions),
    AI("AI Studio", Icons.Rounded.AutoAwesome)
}

@Composable
fun PhotoEditorScreen(
    viewModel: SamarStudioViewModel,
    initialProject: ProjectEntity? = null,
    openAiTabInitially: Boolean = false,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val enhanceState by viewModel.photoEnhanceState.collectAsStateWithLifecycle()
    val aiEditState by viewModel.photoAiEditState.collectAsStateWithLifecycle()

    var currentProjectId by remember { mutableStateOf(initialProject?.id ?: 0L) }
    var projectTitle by remember { mutableStateOf(initialProject?.title ?: "Photo Edit") }
    var activeUriString by remember {
        mutableStateOf(
            initialProject?.let { JsonListCodec.decodeStrings(it.mediaUrisJson).firstOrNull() }
        )
    }
    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var adjustments by remember {
        mutableStateOf(PhotoAdjustments.fromJsonString(initialProject?.adjustmentsJson))
    }
    var textOverlays by remember {
        mutableStateOf(
            initialProject?.overlayText?.takeIf { it.isNotBlank() }?.let {
                listOf(TextOverlay(text = it))
            } ?: emptyList()
        )
    }
    var stickers by remember { mutableStateOf<List<StickerOverlay>>(emptyList()) }
    var activeTab by remember {
        mutableIntStateOf(if (openAiTabInitially) PhotoToolTab.AI.ordinal else PhotoToolTab.ADJUST.ordinal)
    }
    var compareOriginal by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var exportResult by remember { mutableStateOf<ExportResult?>(null) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activeUriString) {
        viewModel.clearPhotoAiStates()
        if (!activeUriString.isNullOrBlank()) {
            sourceBitmap = PhotoProcessor.loadBitmapFromUri(context, activeUriString, maxDimension = 1600)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val localUri = PhotoProcessor.copyUriToPrivateMedia(context, uri, "jpg") ?: uri.toString()
                activeUriString = localUri
                sourceBitmap = PhotoProcessor.loadBitmapFromUri(context, localUri, maxDimension = 1600)
                adjustments = PhotoAdjustments()
                feedbackMessage = "Photo loaded from gallery"
            }
        }
    }

    fun persistDraft(exportedPath: String? = null) {
        scope.launch {
            val thumb = sourceBitmap?.let { PhotoProcessor.saveThumbnailToCache(context, it) }
                ?: initialProject?.thumbnailPath
            val entity = ProjectEntity(
                id = currentProjectId,
                title = projectTitle,
                type = ProjectType.PHOTO.name,
                mediaUrisJson = JsonListCodec.encodeStrings(listOfNotNull(activeUriString)),
                thumbnailPath = thumb,
                exportedPath = exportedPath ?: initialProject?.exportedPath,
                filterId = adjustments.filterId,
                adjustmentsJson = adjustments.toJsonString(),
                overlayText = textOverlays.firstOrNull()?.text.orEmpty(),
                resolution = "HD",
                aspectLabel = adjustments.cropAspect.label
            )
            viewModel.saveProject(entity) { newId ->
                currentProjectId = newId
                feedbackMessage = "Saved to My Projects"
            }
        }
    }

    fun exportHdPhoto() {
        val bmp = sourceBitmap ?: return
        isExporting = true
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                val rendered = PhotoProcessor.renderEditedBitmap(
                    source = bmp,
                    adjustments = adjustments,
                    textOverlays = textOverlays,
                    stickers = stickers,
                    showWatermark = settings.showWatermark
                )
                PhotoProcessor.saveBitmapToGalleryAndCache(context, rendered, "samar_photo")
            }
            isExporting = false
            exportResult = result
            persistDraft(exportedPath = result.shareFile.absolutePath)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioCanvasDark)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Studio Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("photo_editor_back")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Photo Editor",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = if (sourceBitmap != null) "${sourceBitmap!!.width}×${sourceBitmap!!.height} px" else "Import to start",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                    color = Color.White.copy(alpha = 0.65f)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { persistDraft() },
                    enabled = sourceBitmap != null,
                    modifier = Modifier.testTag("photo_save_draft_btn")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = "Save draft", tint = Color.White)
                }
                Button(
                    onClick = { exportHdPhoto() },
                    enabled = sourceBitmap != null && !isExporting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("photo_export_hd_btn")
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("HD", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Main Preview Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = sourceBitmap
            if (bmp == null) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF111C30),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 280.dp)
                        .border(1.dp, Color(0xFF284270), RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = Color(0xFF4D8DFF),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "Upload a Photo to Edit",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Crop, color grade, add text/stickers, or try real AI Enhance & Background Removal.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("photo_pick_gallery_btn")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Choose from Gallery")
                        }
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                scope.launch {
                                    val sample = PhotoProcessor.loadBitmapFromUri(
                                        context,
                                        null,
                                        fallbackResId = R.drawable.img_tpl_travel_1797955141373,
                                        maxDimension = 1400
                                    )
                                    sourceBitmap = sample
                                    if (sample != null) {
                                        activeUriString = PhotoProcessor.saveThumbnailToCache(context, sample)
                                    }
                                    projectTitle = "Coastal Edit"
                                }
                            },
                            modifier = Modifier.testTag("photo_try_sample_btn")
                        ) {
                            Text("Try with Studio Sample Photo", color = Color(0xFF60A5FA))
                        }
                    }
                }
            } else {
                val frameRatio = adjustments.cropAspect.ratio
                val frameModifier = if (frameRatio != null) {
                    Modifier.aspectRatio(frameRatio)
                } else {
                    Modifier.fillMaxSize()
                }
                Box(
                    modifier = frameModifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Edited photo preview",
                        contentScale = if (frameRatio != null) ContentScale.Crop else ContentScale.Fit,
                        colorFilter = if (compareOriginal) null else FilterMatrixBuilder.buildComposeColorFilter(adjustments),
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (!compareOriginal) {
                                    rotationZ = adjustments.rotationDegrees.toFloat()
                                    scaleX = if (adjustments.flipHorizontal) -1f else 1f
                                    scaleY = if (adjustments.flipVertical) -1f else 1f
                                }
                            }
                    )

                    if (!compareOriginal) {
                        // Stickers overlay
                        stickers.forEach { sticker ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = sticker.emoji,
                                    fontSize = (32f * sticker.scale).sp,
                                    modifier = Modifier.align(
                                        androidx.compose.ui.BiasAlignment(
                                            horizontalBias = (sticker.xFrac * 2f - 1f).coerceIn(-0.9f, 0.9f),
                                            verticalBias = (sticker.yFrac * 2f - 1f).coerceIn(-0.9f, 0.9f)
                                        )
                                    )
                                )
                            }
                        }

                        // Text overlays
                        textOverlays.forEach { overlay ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp)
                            ) {
                                val alignedMod = Modifier.align(
                                    androidx.compose.ui.BiasAlignment(
                                        horizontalBias = (overlay.xFrac * 2f - 1f).coerceIn(-0.85f, 0.85f),
                                        verticalBias = (overlay.yFrac * 2f - 1f).coerceIn(-0.85f, 0.85f)
                                    )
                                )
                                if (overlay.hasBackground) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xB00A1630),
                                        modifier = alignedMod
                                    ) {
                                        Text(
                                            text = overlay.text,
                                            color = Color(overlay.colorArgb),
                                            fontSize = overlay.fontSizeSp.sp,
                                            fontWeight = if (overlay.isBold) FontWeight.Bold else FontWeight.Normal,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                } else {
                                    Text(
                                        text = overlay.text,
                                        color = Color(overlay.colorArgb),
                                        fontSize = overlay.fontSizeSp.sp,
                                        fontWeight = if (overlay.isBold) FontWeight.Bold else FontWeight.Normal,
                                        textAlign = TextAlign.Center,
                                        modifier = alignedMod
                                    )
                                }
                            }
                        }
                    }

                    // Active AI Shimmer overlay
                    if (aiEditState is AiTaskState.Loading) {
                        ShimmerLoadingBox(
                            label = (aiEditState as AiTaskState.Loading).label + "\n(This may take 30–60s)",
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Floating utility bar (Replace photo + Before/After compare)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                        ) {
                            Text(
                                "Replace",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (compareOriginal) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { compareOriginal = !compareOriginal }
                                .testTag("photo_compare_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Compare, contentDescription = "Compare original", tint = Color.White, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (compareOriginal) "Original" else "Compare", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Transient status toast pill
        feedbackMessage?.let { msg ->
            LaunchedEffect(msg) {
                kotlinx.coroutines.delay(2500)
                feedbackMessage = null
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(shape = RoundedCornerShape(999.dp), color = SamarSuccess) {
                    Text(
                        msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Bottom Studio Sheet
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                // Active Tool Panel
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 148.dp, max = 270.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    when (PhotoToolTab.entries[activeTab]) {
                        PhotoToolTab.ADJUST -> PhotoAdjustPanel(
                            adjustments = adjustments,
                            onChange = { adjustments = it },
                            onReset = { adjustments = PhotoAdjustments() }
                        )
                        PhotoToolTab.FILTERS -> PhotoFiltersPanel(
                            sourceBitmap = sourceBitmap,
                            adjustments = adjustments,
                            onChange = { adjustments = it }
                        )
                        PhotoToolTab.CROP -> PhotoCropRotatePanel(
                            adjustments = adjustments,
                            onChange = { adjustments = it }
                        )
                        PhotoToolTab.TEXT -> PhotoTextPanel(
                            overlays = textOverlays,
                            onAdd = { textOverlays = textOverlays + it },
                            onUpdate = { updated ->
                                textOverlays = textOverlays.map { if (it.id == updated.id) updated else it }
                            },
                            onRemove = { id -> textOverlays = textOverlays.filterNot { it.id == id } }
                        )
                        PhotoToolTab.STICKERS -> PhotoStickersPanel(
                            stickers = stickers,
                            onAdd = { stickers = stickers + it },
                            onUpdate = { updated ->
                                stickers = stickers.map { if (it.id == updated.id) updated else it }
                            },
                            onRemove = { id -> stickers = stickers.filterNot { it.id == id } }
                        )
                        PhotoToolTab.AI -> PhotoAiStudioPanel(
                            enhanceState = enhanceState,
                            aiEditState = aiEditState,
                            onRunAutoEnhance = {
                                val bmp = sourceBitmap
                                if (bmp != null) viewModel.runAiPhotoEnhance(bmp)
                                else feedbackMessage = "Please upload a photo first"
                            },
                            onApplyEnhance = { suggestion ->
                                adjustments = adjustments.copy(
                                    filterId = suggestion.filterId,
                                    brightness = suggestion.brightness,
                                    contrast = suggestion.contrast,
                                    saturation = suggestion.saturation,
                                    sharpness = suggestion.sharpness,
                                    filterIntensity = 0.85f
                                )
                                feedbackMessage = "Applied ${suggestion.filterName} look!"
                            },
                            onRemoveBackground = {
                                val bmp = sourceBitmap
                                if (bmp != null) {
                                    viewModel.runAiImageTransform(
                                        bitmap = bmp,
                                        instruction = "Cleanly remove the background behind the main subject and place the crisp cutout subject on a pure solid white studio background with natural edges.",
                                        statusLabel = "Removing background with AI..."
                                    )
                                } else {
                                    feedbackMessage = "Please upload a photo first"
                                }
                            },
                            onRunCustomAiEdit = { prompt ->
                                val bmp = sourceBitmap
                                if (bmp != null) {
                                    viewModel.runAiImageTransform(
                                        bitmap = bmp,
                                        instruction = "Edit this photo carefully: $prompt. Keep the main subject realistic and crisp.",
                                        statusLabel = "Applying AI photo edit..."
                                    )
                                } else {
                                    feedbackMessage = "Please upload a photo first"
                                }
                            },
                            onApplyAiBitmap = { newBmp ->
                                sourceBitmap = newBmp
                                scope.launch {
                                    activeUriString = PhotoProcessor.saveThumbnailToCache(context, newBmp)
                                }
                                viewModel.clearPhotoAiStates()
                                feedbackMessage = "AI edit applied to canvas!"
                            },
                            onClearStates = { viewModel.clearPhotoAiStates() }
                        )
                    }
                }

                // Bottom Tool Tab Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    PhotoToolTab.entries.forEachIndexed { idx, tab ->
                        val selected = activeTab == idx
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                )
                                .clickable { activeTab = idx }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("photo_tab_${tab.name.lowercase()}")
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // Export Complete & Share Dialog
    exportResult?.let { result ->
        AlertDialog(
            onDismissRequest = { exportResult = null },
            icon = {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SamarSuccess, modifier = Modifier.size(36.dp))
            },
            title = { Text("HD Photo Exported!") },
            text = {
                Text(
                    "Saved ${result.width}×${result.height} JPEG to ${result.displayPath} and backed up to My Projects.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        ShareHelper.shareMediaFile(context, result.shareFile, "image/jpeg", "Share Samar Editz Photo")
                    },
                    modifier = Modifier.testTag("photo_share_export_btn")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { exportResult = null }) {
                    Text("Done")
                }
            }
        )
    }
}
