package com.example.ui.screens

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AudioCatalog
import com.example.data.JsonListCodec
import com.example.data.ProjectEntity
import com.example.data.ProjectType
import com.example.data.ReelTemplate
import com.example.data.SubtitleStyle
import com.example.data.VideoClip
import com.example.data.VideoSubtitle
import com.example.data.VideoTransition
import com.example.media.ExportResult
import com.example.media.FilterMatrixBuilder
import com.example.media.PhotoProcessor
import com.example.media.ShareHelper
import com.example.media.VideoExportEngine
import com.example.ui.SamarStudioViewModel
import com.example.ui.components.formatDuration
import com.example.ui.theme.SamarBluePrimary
import com.example.ui.theme.SamarSuccess
import com.example.ui.theme.StudioCanvasDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class VideoToolTab(val label: String, val icon: ImageVector) {
    EDIT("Edit", Icons.Rounded.ContentCut),
    SPEED("Speed", Icons.Rounded.SlowMotionVideo),
    TRANSITION("Trans", Icons.Rounded.AutoAwesome),
    FILTER("Filter", Icons.Rounded.AutoFixHigh),
    AUDIO("Audio", Icons.Rounded.MusicNote),
    SUBTITLE("Text", Icons.Rounded.Subtitles)
}

@Composable
fun VideoEditorScreen(
    viewModel: SamarStudioViewModel,
    initialProject: ProjectEntity? = null,
    initialTemplate: ReelTemplate? = null,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var currentProjectId by remember { mutableStateOf(initialProject?.id ?: 0L) }
    var projectTitle by remember {
        mutableStateOf(initialProject?.title ?: initialTemplate?.title ?: "Video Project")
    }
    var aspectLabel by remember {
        mutableStateOf(initialProject?.aspectLabel ?: initialTemplate?.aspectLabel ?: "9:16")
    }

    var clips by remember {
        mutableStateOf<List<VideoClip>>(
            buildInitialClips(initialProject, initialTemplate)
        )
    }
    var selectedClipIndex by remember { mutableIntStateOf(0) }
    var subtitles by remember {
        mutableStateOf(
            buildInitialSubtitles(initialProject, initialTemplate)
        )
    }
    var selectedTrackId by remember {
        mutableStateOf(initialProject?.musicTrackId ?: initialTemplate?.defaultMusicId ?: "midnight_pulse")
    }
    var customAudioUri by remember { mutableStateOf<Uri?>(null) }
    var customAudioName by remember { mutableStateOf<String?>(null) }
    var audioVolume by remember { mutableFloatStateOf(0.85f) }

    var activeTab by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var playheadMs by remember { mutableLongStateOf(0L) }

    var showExportPicker by remember { mutableStateOf(false) }
    var exportResolution by remember { mutableStateOf(settings.defaultResolution) }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var exportResult by remember { mutableStateOf<ExportResult?>(null) }
    var exportError by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val totalDurationMs = remember(clips) { clips.sumOf { it.effectiveDurationMs }.coerceAtLeast(1000L) }

    // Find which clip is currently under the playhead
    val activePlayClipPair = remember(clips, playheadMs) {
        var cursor = 0L
        var foundIdx = 0
        for (i in clips.indices) {
            val dur = clips[i].effectiveDurationMs
            if (playheadMs < cursor + dur || i == clips.lastIndex) {
                foundIdx = i
                break
            }
            cursor += dur
        }
        foundIdx to clips.getOrNull(foundIdx)
    }
    val playingClipIndex = activePlayClipPair.first
    val activeClip = clips.getOrNull(selectedClipIndex.coerceIn(0, (clips.size - 1).coerceAtLeast(0)))

    // Optional real MediaPlayer for user-picked audio file
    val audioPlayer = remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { audioPlayer.value?.release() }
        }
    }

    // Smooth playback ticker
    LaunchedEffect(isPlaying, totalDurationMs, customAudioUri, audioVolume) {
        if (isPlaying) {
            customAudioUri?.let { uri ->
                runCatching {
                    audioPlayer.value?.release()
                    audioPlayer.value = MediaPlayer().apply {
                        setDataSource(context, uri)
                        setVolume(audioVolume, audioVolume)
                        isLooping = true
                        prepare()
                        start()
                    }
                }
            }
            while (isPlaying) {
                delay(50)
                playheadMs += 50L
                if (playheadMs >= totalDurationMs) {
                    playheadMs = 0L
                }
            }
        } else {
            runCatching { audioPlayer.value?.pause() }
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val added = uris.mapIndexed { idx, uri ->
                    val mime = context.contentResolver.getType(uri).orEmpty()
                    val isVideo = mime.startsWith("video/")
                    val ext = if (isVideo) "mp4" else "jpg"
                    val privateUri = PhotoProcessor.copyUriToPrivateMedia(context, uri, ext) ?: uri.toString()
                    val dur = if (isVideo) VideoExportEngine.getVideoDurationMs(context, uri) else 3500L
                    VideoClip(
                        uriString = privateUri,
                        label = if (isVideo) "Video ${clips.size + idx + 1}" else "Photo ${clips.size + idx + 1}",
                        isVideo = isVideo,
                        durationMs = dur,
                        trimStartMs = 0L,
                        trimEndMs = dur,
                        filterId = initialTemplate?.filterId ?: "original",
                        transitionToNext = initialTemplate?.defaultTransition ?: VideoTransition.FADE
                    )
                }
                clips = if (clips.size == 1 && clips.first().uriString == null) added else clips + added
                selectedClipIndex = clips.lastIndex
                statusMessage = "Added ${added.size} clip(s) to timeline"
            }
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            customAudioUri = uri
            customAudioName = uri.lastPathSegment?.substringAfterLast('/') ?: "Custom Audio"
            statusMessage = "Music imported!"
        }
    }

    fun persistDraft(exportedPath: String? = null) {
        scope.launch {
            val firstUri = clips.firstOrNull()?.uriString
            val entity = ProjectEntity(
                id = currentProjectId,
                title = projectTitle,
                type = ProjectType.VIDEO.name,
                mediaUrisJson = JsonListCodec.encodeStrings(clips.mapNotNull { it.uriString }),
                templateId = initialTemplate?.id,
                thumbnailPath = firstUri ?: initialProject?.thumbnailPath,
                exportedPath = exportedPath ?: initialProject?.exportedPath,
                filterId = activeClip?.filterId ?: "original",
                overlayText = subtitles.firstOrNull()?.text.orEmpty(),
                musicTrackId = selectedTrackId,
                durationMs = totalDurationMs,
                resolution = exportResolution,
                aspectLabel = aspectLabel
            )
            viewModel.saveProject(entity) { newId ->
                currentProjectId = newId
                statusMessage = "Saved to My Projects"
            }
        }
    }

    fun startMp4Export() {
        showExportPicker = false
        isPlaying = false
        isExporting = true
        exportProgress = 0.04f
        exportError = null
        scope.launch {
            try {
                val res = VideoExportEngine.exportReelToMp4(
                    context = context,
                    clips = clips,
                    subtitles = subtitles,
                    resolution = exportResolution,
                    aspectLabel = aspectLabel,
                    showWatermark = settings.showWatermark,
                    fileNamePrefix = "samar_video",
                    onProgress = { exportProgress = it }
                )
                isExporting = false
                exportResult = res
                persistDraft(exportedPath = res.shareFile.absolutePath)
            } catch (e: Exception) {
                isExporting = false
                exportError = e.localizedMessage ?: "Export failed on this device."
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioCanvasDark)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("video_editor_back")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(projectTitle, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${clips.size} clips • ${formatDuration(totalDurationMs)} • $aspectLabel",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                    color = Color.White.copy(alpha = 0.65f)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { persistDraft() },
                    modifier = Modifier.testTag("video_save_draft_btn")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = "Save draft", tint = Color.White)
                }
                Button(
                    onClick = { showExportPicker = true },
                    enabled = !isExporting && clips.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("video_export_btn")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Video Preview Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 24.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val previewRatio = when (aspectLabel) {
                "16:9" -> 16f / 9f
                "1:1" -> 1f
                "4:5" -> 4f / 5f
                else -> 9f / 16f
            }
            Box(
                modifier = Modifier
                    .aspectRatio(previewRatio)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF0E1729))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                val displayClip = clips.getOrNull(playingClipIndex) ?: activeClip
                if (displayClip != null) {
                    AnimatedContent(
                        targetState = displayClip,
                        transitionSpec = {
                            when (targetState.transitionToNext) {
                                VideoTransition.SLIDE -> slideInHorizontally { it } togetherWith slideOutHorizontally { -it }
                                else -> fadeIn() togetherWith fadeOut()
                            }
                        },
                        label = "clip_preview"
                    ) { clip ->
                        val colorFilter = FilterMatrixBuilder.buildComposeColorFilterForFilter(clip.filterId)
                        if (clip.isVideo && !clip.uriString.isNullOrBlank() && isPlaying) {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        setVideoURI(Uri.parse(clip.uriString))
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = true
                                            mp.setVolume(0f, 0f)
                                            seekTo(clip.trimStartMs.toInt())
                                            start()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (!clip.uriString.isNullOrBlank()) {
                            AsyncImage(
                                model = Uri.parse(clip.uriString),
                                contentDescription = clip.label,
                                contentScale = ContentScale.Crop,
                                colorFilter = colorFilter,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = clip.fallbackDrawableRes ?: R.drawable.img_tpl_cinematic_1797955141253),
                                contentDescription = clip.label,
                                contentScale = ContentScale.Crop,
                                colorFilter = colorFilter,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Active speed badge
                    if (displayClip.speed != 1.0f) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = SamarBluePrimary.copy(alpha = 0.88f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = String.format("%.2f×", displayClip.speed) + if (displayClip.speed < 0.9f) " SLOW" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Active Subtitle overlay
                val activeSub = subtitles.find { playheadMs in it.startMs..it.endMs }
                if (activeSub != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 26.dp, start = 12.dp, end = 12.dp)
                    ) {
                        when (activeSub.style) {
                            SubtitleStyle.BOLD_BOX -> Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SamarBluePrimary.copy(alpha = 0.88f)
                            ) {
                                Text(
                                    activeSub.text,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            SubtitleStyle.NEON -> Text(
                                activeSub.text,
                                color = Color(0xFF60B9FF),
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                textAlign = TextAlign.Center
                            )
                            else -> Text(
                                activeSub.text,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Playback Controls + Scrubber
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { isPlaying = !isPlaying },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(SamarBluePrimary)
                    .testTag("video_play_pause_btn")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                formatDuration(playheadMs),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White
            )
            Slider(
                value = playheadMs.toFloat().coerceIn(0f, totalDurationMs.toFloat()),
                onValueChange = { playheadMs = it.toLong() },
                valueRange = 0f..totalDurationMs.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFF60A5FA),
                    activeTrackColor = SamarBluePrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
            )
            Text(
                formatDuration(totalDurationMs),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.7f)
            )
        }

        // Multi-clip Visual Timeline
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0E1729))
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(clips, key = { _, c -> c.id }) { idx, clip ->
                        val isSelected = idx == selectedClipIndex
                        Box(
                            modifier = Modifier
                                .width(84.dp)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) Color(0xFF4D8DFF) else Color.White.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedClipIndex = idx }
                                .testTag("timeline_clip_$idx")
                        ) {
                            if (!clip.uriString.isNullOrBlank()) {
                                AsyncImage(
                                    model = Uri.parse(clip.uriString),
                                    contentDescription = clip.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = clip.fallbackDrawableRes ?: R.drawable.img_tpl_cinematic_1797955141253),
                                    contentDescription = clip.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.32f))
                            )
                            Text(
                                "${formatDuration(clip.effectiveDurationMs)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp)
                            )
                            if (clip.speed != 1.0f) {
                                Text(
                                    String.format("%.1f×", clip.speed),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = Color(0xFF93C5FD),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = {
                        mediaPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SamarBluePrimary)
                        .testTag("video_add_clip_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Import media clips", tint = Color.White)
                }
            }

            // Compact Audio Track Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SamarBluePrimary.copy(alpha = 0.22f))
                    .clickable { activeTab = VideoToolTab.AUDIO.ordinal }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color(0xFF60A5FA), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = customAudioName ?: AudioCatalog.byId(selectedTrackId).title,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Transient status toast
        statusMessage?.let { msg ->
            LaunchedEffect(msg) {
                delay(2200)
                statusMessage = null
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SamarSuccess)
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(msg, style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
        }

        // Bottom Tool Panel + Tabs
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 128.dp, max = 220.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    val clip = activeClip
                    if (clip != null) {
                        when (VideoToolTab.entries[activeTab]) {
                            VideoToolTab.EDIT -> VideoTrimEditPanel(
                                clip = clip,
                                canMoveLeft = selectedClipIndex > 0,
                                canMoveRight = selectedClipIndex < clips.lastIndex,
                                canDelete = clips.size > 1,
                                onUpdateClip = { updated ->
                                    clips = clips.toMutableList().apply { set(selectedClipIndex, updated) }
                                },
                                onSplit = {
                                    val mid = (clip.trimStartMs + clip.trimEndMs) / 2L
                                    if (mid - clip.trimStartMs >= 500L) {
                                        val first = clip.copy(trimEndMs = mid, label = "${clip.label} A")
                                        val second = clip.copy(
                                            id = java.util.UUID.randomUUID().toString(),
                                            trimStartMs = mid,
                                            label = "${clip.label} B"
                                        )
                                        clips = clips.toMutableList().apply {
                                            set(selectedClipIndex, first)
                                            add(selectedClipIndex + 1, second)
                                        }
                                        statusMessage = "Clip split into 2"
                                    }
                                },
                                onDuplicate = {
                                    val copy = clip.copy(id = java.util.UUID.randomUUID().toString())
                                    clips = clips.toMutableList().apply { add(selectedClipIndex + 1, copy) }
                                    statusMessage = "Clip duplicated"
                                },
                                onMoveLeft = {
                                    if (selectedClipIndex > 0) {
                                        val list = clips.toMutableList()
                                        val tmp = list[selectedClipIndex - 1]
                                        list[selectedClipIndex - 1] = list[selectedClipIndex]
                                        list[selectedClipIndex] = tmp
                                        clips = list
                                        selectedClipIndex -= 1
                                    }
                                },
                                onMoveRight = {
                                    if (selectedClipIndex < clips.lastIndex) {
                                        val list = clips.toMutableList()
                                        val tmp = list[selectedClipIndex + 1]
                                        list[selectedClipIndex + 1] = list[selectedClipIndex]
                                        list[selectedClipIndex] = tmp
                                        clips = list
                                        selectedClipIndex += 1
                                    }
                                },
                                onDelete = {
                                    if (clips.size > 1) {
                                        clips = clips.toMutableList().apply { removeAt(selectedClipIndex) }
                                        selectedClipIndex = selectedClipIndex.coerceAtMost(clips.lastIndex)
                                    }
                                }
                            )
                            VideoToolTab.SPEED -> VideoSpeedPanel(
                                clip = clip,
                                onUpdateSpeed = { sp ->
                                    clips = clips.toMutableList().apply { set(selectedClipIndex, clip.copy(speed = sp)) }
                                }
                            )
                            VideoToolTab.TRANSITION -> VideoTransitionsPanel(
                                selectedTransition = clip.transitionToNext,
                                onSelect = { tr ->
                                    clips = clips.toMutableList().apply { set(selectedClipIndex, clip.copy(transitionToNext = tr)) }
                                },
                                onApplyAll = {
                                    val t = clip.transitionToNext
                                    clips = clips.map { it.copy(transitionToNext = t) }
                                    statusMessage = "Applied ${t.label} to all clips"
                                }
                            )
                            VideoToolTab.FILTER -> VideoFiltersPanel(
                                activeFilterId = clip.filterId,
                                onSelectFilter = { fid ->
                                    clips = clips.toMutableList().apply { set(selectedClipIndex, clip.copy(filterId = fid)) }
                                },
                                onApplyAll = {
                                    val fid = clip.filterId
                                    clips = clips.map { it.copy(filterId = fid) }
                                    statusMessage = "Filter applied to all clips"
                                }
                            )
                            VideoToolTab.AUDIO -> VideoAudioPanel(
                                selectedTrackId = selectedTrackId,
                                customAudioName = customAudioName,
                                volume = audioVolume,
                                onSelectTrack = { track ->
                                    customAudioUri = null
                                    customAudioName = null
                                    selectedTrackId = track.id
                                },
                                onPickCustomAudio = { audioPicker.launch(arrayOf("audio/*")) },
                                onVolumeChange = {
                                    audioVolume = it
                                    runCatching { audioPlayer.value?.setVolume(it, it) }
                                }
                            )
                            VideoToolTab.SUBTITLE -> VideoSubtitlesPanel(
                                subtitles = subtitles,
                                currentPositionMs = playheadMs,
                                totalDurationMs = totalDurationMs,
                                onAddSubtitle = { subtitles = subtitles + it },
                                onRemoveSubtitle = { id -> subtitles = subtitles.filterNot { it.id == id } }
                            )
                        }
                    }
                }

                // Tool Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    VideoToolTab.entries.forEachIndexed { idx, tab ->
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
                                .testTag("video_tab_${tab.name.lowercase()}")
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.sp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // Export Resolution Picker Dialog
    if (showExportPicker) {
        AlertDialog(
            onDismissRequest = { showExportPicker = false },
            title = { Text("Export HD Video") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Choose output resolution for your MP4 reel:", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("720p", "1080p").forEach { res ->
                            FilterChip(
                                selected = exportResolution == res,
                                onClick = { exportResolution = res },
                                label = { Text(if (res == "1080p") "1080p Full HD" else "720p HD") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("export_res_$res")
                            )
                        }
                    }
                    Text(
                        "Duration: ${formatDuration(totalDurationMs)} • Aspect: $aspectLabel • Codec: H.264 MP4",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { startMp4Export() },
                    modifier = Modifier.testTag("video_confirm_export_btn")
                ) {
                    Text("Export $exportResolution")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showExportPicker = false }) { Text("Cancel") }
            }
        )
    }

    // Live Encoding Progress Dialog
    if (isExporting) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Rendering $exportResolution MP4...") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LinearProgressIndicator(
                        progress = { exportProgress },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("${(exportProgress * 100).toInt()}% complete • Saving to Movies/SamarEditz")
                }
            },
            confirmButton = { }
        )
    }

    // Export Error Dialog
    exportError?.let { err ->
        AlertDialog(
            onDismissRequest = { exportError = null },
            title = { Text("Export Error") },
            text = { Text(err) },
            confirmButton = { Button(onClick = { exportError = null }) { Text("OK") } }
        )
    }

    // Export Success Dialog
    exportResult?.let { res ->
        AlertDialog(
            onDismissRequest = { exportResult = null },
            icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SamarSuccess, modifier = Modifier.size(36.dp)) },
            title = { Text("Video Exported!") },
            text = { Text("Saved ${res.width}×${res.height} MP4 to ${res.displayPath} and backed up to My Projects.") },
            confirmButton = {
                Button(
                    onClick = {
                        ShareHelper.shareMediaFile(context, res.shareFile, "video/mp4", "Share Samar Editz Video")
                    },
                    modifier = Modifier.testTag("video_share_export_btn")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share MP4")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { exportResult = null }) { Text("Done") }
            }
        )
    }
}

private fun buildInitialClips(
    project: ProjectEntity?,
    template: ReelTemplate?
): List<VideoClip> {
    val savedUris = project?.let { JsonListCodec.decodeStrings(it.mediaUrisJson) }.orEmpty()
    if (savedUris.isNotEmpty()) {
        return savedUris.mapIndexed { idx, uri ->
            VideoClip(
                uriString = uri,
                label = "Clip ${idx + 1}",
                isVideo = uri.endsWith(".mp4", ignoreCase = true),
                durationMs = 3500L,
                trimEndMs = 3500L,
                filterId = project?.filterId ?: template?.filterId ?: "original",
                transitionToNext = template?.defaultTransition ?: VideoTransition.FADE
            )
        }
    }
    if (template != null) {
        val perClip = (template.durationSeconds * 1000L / template.clipCount.coerceAtLeast(1)).coerceAtLeast(2000L)
        return (0 until template.clipCount.coerceAtLeast(2)).map { idx ->
            VideoClip(
                fallbackDrawableRes = template.coverResId,
                label = "Slot ${idx + 1}",
                durationMs = perClip,
                trimEndMs = perClip,
                speed = template.defaultSpeed,
                filterId = template.filterId,
                transitionToNext = template.defaultTransition
            )
        }
    }
    return listOf(
        VideoClip(
            fallbackDrawableRes = R.drawable.img_tpl_cinematic_1797955141253,
            label = "Clip 1",
            durationMs = 3500L,
            trimEndMs = 3500L,
            filterId = "vivid_blue",
            transitionToNext = VideoTransition.FADE
        ),
        VideoClip(
            fallbackDrawableRes = R.drawable.img_tpl_travel_1797955141373,
            label = "Clip 2",
            durationMs = 3500L,
            trimEndMs = 3500L,
            filterId = "golden_hour",
            transitionToNext = VideoTransition.ZOOM
        )
    )
}

private fun buildInitialSubtitles(
    project: ProjectEntity?,
    template: ReelTemplate?
): List<VideoSubtitle> {
    if (project != null && project.overlayText.isNotBlank()) {
        return listOf(VideoSubtitle(text = project.overlayText, startMs = 0L, endMs = 3500L, style = SubtitleStyle.BOLD_BOX))
    }
    if (template != null) {
        return listOf(
            VideoSubtitle(text = template.defaultHeadline, startMs = 0L, endMs = 3500L, style = SubtitleStyle.BOLD_BOX),
            VideoSubtitle(text = template.defaultSubtitle, startMs = 3500L, endMs = 7000L, style = SubtitleStyle.CLEAN)
        )
    }
    return emptyList()
}
