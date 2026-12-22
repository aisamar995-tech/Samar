package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.AudioCatalog
import com.example.data.JsonListCodec
import com.example.data.ProjectEntity
import com.example.data.ProjectType
import com.example.data.ReelTemplate
import com.example.data.SubtitleStyle
import com.example.data.VideoClip
import com.example.data.VideoSubtitle
import com.example.media.ExportResult
import com.example.media.FilterMatrixBuilder
import com.example.media.PhotoProcessor
import com.example.media.ShareHelper
import com.example.media.VideoExportEngine
import com.example.ui.SamarStudioViewModel
import com.example.ui.components.FreeBadge
import com.example.ui.theme.SamarBluePrimary
import com.example.ui.theme.SamarSuccess
import com.example.ui.theme.StudioCanvasDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TemplateStudioScreen(
    template: ReelTemplate,
    viewModel: SamarStudioViewModel,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenInFullEditor: (ProjectEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var headline by remember { mutableStateOf(template.defaultHeadline) }
    var subtitle by remember { mutableStateOf(template.defaultSubtitle) }
    var selectedMusicId by remember { mutableStateOf(template.defaultMusicId) }
    var slotUris by remember { mutableStateOf<List<String?>>(List(template.clipCount) { null }) }
    var activeSlotIdx by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var previewIndex by remember { mutableIntStateOf(0) }

    var showExportDialog by remember { mutableStateOf(false) }
    var resolution by remember { mutableStateOf(settings.defaultResolution) }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var exportResult by remember { mutableStateOf<ExportResult?>(null) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    // Animated template preview cycle
    LaunchedEffect(isPlaying, template.clipCount) {
        while (isPlaying) {
            delay(2000L)
            previewIndex = (previewIndex + 1) % template.clipCount.coerceAtLeast(1)
        }
    }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = template.clipCount.coerceAtLeast(2))
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val updated = slotUris.toMutableList()
                uris.forEachIndexed { idx, uri ->
                    if (idx < updated.size) {
                        val isVideo = context.contentResolver.getType(uri).orEmpty().startsWith("video/")
                        val local = PhotoProcessor.copyUriToPrivateMedia(context, uri, if (isVideo) "mp4" else "jpg")
                        updated[idx] = local ?: uri.toString()
                    }
                }
                slotUris = updated
                toastMsg = "Added ${uris.size} photo/video clip(s)!"
            }
        }
    }

    val singleSlotPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val isVideo = context.contentResolver.getType(uri).orEmpty().startsWith("video/")
                val local = PhotoProcessor.copyUriToPrivateMedia(context, uri, if (isVideo) "mp4" else "jpg")
                slotUris = slotUris.toMutableList().apply { set(activeSlotIdx, local ?: uri.toString()) }
                toastMsg = "Updated slot ${activeSlotIdx + 1}"
            }
        }
    }

    fun buildProjectEntity(exportedPath: String? = null): ProjectEntity {
        val validUris = slotUris.filterNotNull()
        return ProjectEntity(
            title = template.title,
            type = ProjectType.TEMPLATE.name,
            mediaUrisJson = JsonListCodec.encodeStrings(validUris),
            templateId = template.id,
            thumbnailPath = validUris.firstOrNull(),
            exportedPath = exportedPath,
            filterId = template.filterId,
            overlayText = headline,
            overlaySubtitle = subtitle,
            musicTrackId = selectedMusicId,
            durationMs = template.durationSeconds * 1000L,
            resolution = resolution,
            aspectLabel = template.aspectLabel
        )
    }

    fun exportTemplateReel() {
        showExportDialog = false
        isPlaying = false
        isExporting = true
        exportProgress = 0.05f
        scope.launch {
            val perClipMs = (template.durationSeconds * 1000L / template.clipCount.coerceAtLeast(1)).coerceAtLeast(2000L)
            val clips = slotUris.mapIndexed { idx, uri ->
                VideoClip(
                    uriString = uri,
                    fallbackDrawableRes = template.coverResId,
                    label = "Slot ${idx + 1}",
                    isVideo = uri?.endsWith(".mp4", ignoreCase = true) == true,
                    durationMs = perClipMs,
                    trimEndMs = perClipMs,
                    speed = template.defaultSpeed,
                    filterId = template.filterId,
                    transitionToNext = template.defaultTransition
                )
            }
            val totalMs = clips.sumOf { it.effectiveDurationMs }
            val subs = listOf(
                VideoSubtitle(text = headline, startMs = 0L, endMs = totalMs / 2, style = SubtitleStyle.BOLD_BOX),
                VideoSubtitle(text = subtitle, startMs = totalMs / 2, endMs = totalMs, style = SubtitleStyle.CLEAN)
            ).filter { it.text.isNotBlank() }

            try {
                val res = VideoExportEngine.exportReelToMp4(
                    context = context,
                    clips = clips,
                    subtitles = subs,
                    resolution = resolution,
                    aspectLabel = template.aspectLabel,
                    showWatermark = settings.showWatermark,
                    fileNamePrefix = template.id,
                    onProgress = { exportProgress = it }
                )
                isExporting = false
                exportResult = res
                viewModel.saveProject(buildProjectEntity(exportedPath = res.shareFile.absolutePath))
            } catch (e: Exception) {
                isExporting = false
                toastMsg = e.localizedMessage ?: "Export failed"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("tpl_studio_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(template.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                FreeBadge("FREE")
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite template",
                    tint = if (isFavorite) Color(0xFFFF4D6D) else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Animated Template Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(StudioCanvasDark),
                contentAlignment = Alignment.Center
            ) {
                val activeUri = slotUris.getOrNull(previewIndex)
                val colorFilter = FilterMatrixBuilder.buildComposeColorFilterForFilter(template.filterId)
                AnimatedContent(
                    targetState = previewIndex to activeUri,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "tpl_preview"
                ) { (_, uri) ->
                    if (!uri.isNullOrBlank()) {
                        AsyncImage(
                            model = Uri.parse(uri),
                            contentDescription = "Template slot preview",
                            contentScale = ContentScale.Crop,
                            colorFilter = colorFilter,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = template.coverResId),
                            contentDescription = template.title,
                            contentScale = ContentScale.Crop,
                            colorFilter = colorFilter,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (headline.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SamarBluePrimary.copy(alpha = 0.9f)
                        ) {
                            Text(
                                text = headline,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                    if (subtitle.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = subtitle,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                IconButton(
                    onClick = { isPlaying = !isPlaying },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Toggle preview",
                        tint = Color.White
                    )
                }
            }

            // Add Media Slots
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Your Photos / Videos (${slotUris.count { it != null }}/${template.clipCount})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedButton(
                        onClick = {
                            multiPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("tpl_add_all_media_btn")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pick All")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(slotUris) { idx, uri ->
                        Box(
                            modifier = Modifier
                                .width(80.dp)
                                .aspectRatio(3f / 4f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .border(
                                    1.5.dp,
                                    if (uri != null) SamarBluePrimary else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    activeSlotIdx = idx
                                    singleSlotPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                                .testTag("tpl_slot_$idx"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (uri != null) {
                                AsyncImage(
                                    model = Uri.parse(uri),
                                    contentDescription = "Slot ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("Slot ${idx + 1}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // Edit Text & Music
            OutlinedTextField(
                value = headline,
                onValueChange = { headline = it },
                label = { Text("Headline Text") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tpl_headline_input")
            )
            OutlinedTextField(
                value = subtitle,
                onValueChange = { subtitle = it },
                label = { Text("Subtitle Text") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text("Music Track", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AudioCatalog.tracks, key = { it.id }) { track ->
                    FilterChip(
                        selected = selectedMusicId == track.id,
                        onClick = { selectedMusicId = track.id },
                        label = { Text(track.title) },
                        leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        )
                    )
                }
            }

            toastMsg?.let {
                Surface(shape = RoundedCornerShape(10.dp), color = SamarSuccess) {
                    Text(it, color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }

            Spacer(Modifier.height(8.dp))
        }

        // Bottom Action Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        viewModel.saveProject(buildProjectEntity()) {
                            toastMsg = "Draft saved to My Projects"
                        }
                    },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = "Save draft", modifier = Modifier.size(18.dp))
                }
                OutlinedButton(
                    onClick = { onOpenInFullEditor(buildProjectEntity()) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.MovieCreation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Timeline", maxLines = 1)
                }
                Button(
                    onClick = { showExportDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("tpl_export_btn")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export MP4", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Export Template Reel") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("720p", "1080p").forEach { res ->
                        FilterChip(
                            selected = resolution == res,
                            onClick = { resolution = res },
                            label = { Text(if (res == "1080p") "1080p Full HD" else "720p HD") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { exportTemplateReel() }) { Text("Render $resolution") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showExportDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (isExporting) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Rendering $resolution Reel...") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LinearProgressIndicator(progress = { exportProgress }, modifier = Modifier.fillMaxWidth())
                    Text("${(exportProgress * 100).toInt()}% complete")
                }
            },
            confirmButton = { }
        )
    }

    exportResult?.let { res ->
        AlertDialog(
            onDismissRequest = { exportResult = null },
            icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SamarSuccess, modifier = Modifier.size(36.dp)) },
            title = { Text("Reel Created!") },
            text = { Text("Saved ${res.width}×${res.height} MP4 to ${res.displayPath}.") },
            confirmButton = {
                Button(onClick = {
                    ShareHelper.shareMediaFile(context, res.shareFile, "video/mp4", "Share Samar Editz Reel")
                }) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            },
            dismissButton = { OutlinedButton(onClick = { exportResult = null }) { Text("Done") } }
        )
    }
}
