package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AudioCatalog
import com.example.data.AudioTrack
import com.example.data.FilterCatalog
import com.example.data.SubtitleStyle
import com.example.data.VideoClip
import com.example.data.VideoSubtitle
import com.example.data.VideoTransition
import com.example.ui.components.formatDuration

@Composable
fun VideoTrimEditPanel(
    clip: VideoClip,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    canDelete: Boolean,
    onUpdateClip: (VideoClip) -> Unit,
    onSplit: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onDelete: () -> Unit
) {
    val maxDur = clip.durationMs.coerceAtLeast(1000L).toFloat()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StudioSliderRow(
            label = "Trim Start",
            valueText = formatDuration(clip.trimStartMs),
            value = clip.trimStartMs.toFloat(),
            range = 0f..(clip.trimEndMs - 500L).coerceAtLeast(500L).toFloat(),
            onValueChange = { onUpdateClip(clip.copy(trimStartMs = it.toLong())) }
        )
        val minTrimEnd = (clip.trimStartMs + 500L).toFloat().coerceAtMost(maxDur)
        StudioSliderRow(
            label = "Trim End",
            valueText = formatDuration(clip.trimEndMs),
            value = clip.trimEndMs.toFloat(),
            range = minTrimEnd..maxDur.coerceAtLeast(minTrimEnd + 1f),
            onValueChange = { onUpdateClip(clip.copy(trimEndMs = it.toLong())) }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onSplit,
                modifier = Modifier
                    .weight(1f)
                    .testTag("video_split_btn"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Split", fontSize = 11.5.sp)
            }
            OutlinedButton(
                onClick = onDuplicate,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy", fontSize = 11.5.sp)
            }
            IconButton(onClick = onMoveLeft, enabled = canMoveLeft) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Move clip left")
            }
            IconButton(onClick = onMoveRight, enabled = canMoveRight) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Move clip right")
            }
            IconButton(onClick = onDelete, enabled = canDelete) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "Delete clip",
                    tint = if (canDelete) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
fun VideoSpeedPanel(
    clip: VideoClip,
    onUpdateSpeed: (Float) -> Unit
) {
    val quickSpeeds = listOf(0.25f to "0.25×", 0.5f to "0.5× Slow", 1.0f to "1× Normal", 1.5f to "1.5×", 2.0f to "2× Fast", 3.0f to "3×")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.SlowMotionVideo, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(
                text = if (clip.speed < 0.9f) "Slow Motion Active (${String.format("%.2f×", clip.speed)})" else "Playback Speed (${String.format("%.2f×", clip.speed)})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        StudioSliderRow(
            label = "Speed",
            valueText = String.format("%.2f×", clip.speed),
            value = clip.speed,
            range = 0.25f..3.0f,
            onValueChange = onUpdateSpeed
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(quickSpeeds) { (speed, label) ->
                val active = kotlin.math.abs(clip.speed - speed) < 0.06f
                FilterChip(
                    selected = active,
                    onClick = { onUpdateSpeed(speed) },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
    }
}

@Composable
fun VideoTransitionsPanel(
    selectedTransition: VideoTransition,
    onSelect: (VideoTransition) -> Unit,
    onApplyAll: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Transition to Clip", style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = onApplyAll) { Text("Apply to All") }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(VideoTransition.entries) { trans ->
                val selected = trans == selectedTransition
                FilterChip(
                    selected = selected,
                    onClick = { onSelect(trans) },
                    label = { Text(trans.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("transition_${trans.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
fun VideoFiltersPanel(
    activeFilterId: String,
    onSelectFilter: (String) -> Unit,
    onApplyAll: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Color Grade Filter", style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = onApplyAll) { Text("Apply to All") }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(FilterCatalog.presets, key = { it.id }) { preset ->
                val selected = preset.id == activeFilterId
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(68.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectFilter(preset.id) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(preset.badgeColor))
                            .border(
                                width = if (selected) 2.5.dp else 0.dp,
                                color = if (selected) Color.White else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            preset.name.take(2).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        preset.name,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun VideoAudioPanel(
    selectedTrackId: String,
    customAudioName: String?,
    volume: Float,
    onSelectTrack: (AudioTrack) -> Unit,
    onPickCustomAudio: () -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Music & Audio", style = MaterialTheme.typography.titleSmall)
            OutlinedButton(
                onClick = onPickCustomAudio,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("video_import_audio_btn")
            ) {
                Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Import Audio", fontSize = 11.5.sp)
            }
        }
        if (!customAudioName.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Custom Track: $customAudioName", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AudioCatalog.tracks, key = { it.id }) { track ->
                val selected = selectedTrackId == track.id && customAudioName == null
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTrack(track) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (selected) Color.White.copy(alpha = 0.25f) else Color(track.accentHex).copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = if (selected) Color.White else Color(track.accentHex),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                track.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                if (track.bpm > 0) "${track.mood} • ${track.bpm} BPM" else track.artist,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.sp),
                                color = if (selected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        StudioSliderRow(
            label = "Volume",
            valueText = "${(volume * 100).toInt()}%",
            value = volume,
            range = 0f..1f,
            onValueChange = onVolumeChange
        )
    }
}

@Composable
fun VideoSubtitlesPanel(
    subtitles: List<VideoSubtitle>,
    currentPositionMs: Long,
    totalDurationMs: Long,
    onAddSubtitle: (VideoSubtitle) -> Unit,
    onRemoveSubtitle: (String) -> Unit
) {
    var draftText by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf(SubtitleStyle.BOLD_BOX) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draftText,
                onValueChange = { draftText = it },
                placeholder = { Text("Add subtitle at ${formatDuration(currentPositionMs)}...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("video_subtitle_input")
            )
            Button(
                onClick = {
                    if (draftText.isNotBlank()) {
                        val end = (currentPositionMs + 3000L).coerceAtMost(totalDurationMs.coerceAtLeast(3000L))
                        onAddSubtitle(
                            VideoSubtitle(
                                text = draftText.trim(),
                                startMs = currentPositionMs,
                                endMs = end.coerceAtLeast(currentPositionMs + 1000L),
                                style = selectedStyle
                            )
                        )
                        draftText = ""
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("video_add_subtitle_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add subtitle")
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SubtitleStyle.entries) { style ->
                FilterChip(
                    selected = selectedStyle == style,
                    onClick = { selectedStyle = style },
                    label = { Text(style.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
        if (subtitles.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(subtitles, key = { it.id }) { sub ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp)
                        ) {
                            Text(
                                "${sub.text} (${formatDuration(sub.startMs)})",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                            IconButton(onClick = { onRemoveSubtitle(sub.id) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Delete subtitle", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
