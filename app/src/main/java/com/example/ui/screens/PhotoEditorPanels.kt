package com.example.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AiEnhanceSuggestion
import com.example.data.CropAspect
import com.example.data.FilterCatalog
import com.example.data.PhotoAdjustments
import com.example.data.StickerCatalog
import com.example.data.StickerOverlay
import com.example.data.TextOverlay
import com.example.media.FilterMatrixBuilder
import com.example.ui.AiTaskState
import com.example.ui.theme.SamarBluePrimary
import com.example.ui.theme.SamarSuccess
import kotlin.math.roundToInt

@Composable
fun PhotoAdjustPanel(
    adjustments: PhotoAdjustments,
    onChange: (PhotoAdjustments) -> Unit,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Light & Detail",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            TextButton(onClick = onReset) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset")
            }
        }
        StudioSliderRow(
            label = "Brightness",
            valueText = "${(adjustments.brightness * 100).roundToInt()}",
            value = adjustments.brightness,
            range = -0.45f..0.45f,
            onValueChange = { onChange(adjustments.copy(brightness = it)) }
        )
        StudioSliderRow(
            label = "Contrast",
            valueText = "${(adjustments.contrast * 100).roundToInt()}%",
            value = adjustments.contrast,
            range = 0.55f..1.75f,
            onValueChange = { onChange(adjustments.copy(contrast = it)) }
        )
        StudioSliderRow(
            label = "Saturation",
            valueText = "${(adjustments.saturation * 100).roundToInt()}%",
            value = adjustments.saturation,
            range = 0f..2.0f,
            onValueChange = { onChange(adjustments.copy(saturation = it)) }
        )
        StudioSliderRow(
            label = "Sharpness",
            valueText = "${(adjustments.sharpness * 100).roundToInt()}%",
            value = adjustments.sharpness,
            range = 0f..1f,
            onValueChange = { onChange(adjustments.copy(sharpness = it)) }
        )
    }
}

@Composable
fun PhotoFiltersPanel(
    sourceBitmap: Bitmap?,
    adjustments: PhotoAdjustments,
    onChange: (PhotoAdjustments) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(FilterCatalog.presets, key = { it.id }) { preset ->
                val selected = adjustments.filterId == preset.id
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onChange(adjustments.copy(filterId = preset.id)) }
                        .testTag("filter_chip_${preset.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .background(Color(preset.badgeColor).copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (sourceBitmap != null) {
                            Image(
                                bitmap = sourceBitmap.asImageBitmap(),
                                contentDescription = preset.name,
                                contentScale = ContentScale.Crop,
                                colorFilter = FilterMatrixBuilder.buildComposeColorFilterForFilter(preset.id),
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.badgeColor))
                            )
                        }
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(SamarBluePrimary.copy(alpha = 0.28f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = preset.name,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = 0.sp
                        ),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (adjustments.filterId != "original") {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudioSliderRow(
                    label = "Intensity",
                    valueText = "${(adjustments.filterIntensity * 100).roundToInt()}%",
                    value = adjustments.filterIntensity,
                    range = 0f..1f,
                    onValueChange = { onChange(adjustments.copy(filterIntensity = it)) }
                )
            }
        }
    }
}

@Composable
fun PhotoCropRotatePanel(
    adjustments: PhotoAdjustments,
    onChange: (PhotoAdjustments) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Crop Ratio",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CropAspect.entries) { aspect ->
                val selected = adjustments.cropAspect == aspect
                FilterChip(
                    selected = selected,
                    onClick = { onChange(adjustments.copy(cropAspect = aspect)) },
                    label = { Text(aspect.label) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White
                    )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    onChange(adjustments.copy(rotationDegrees = (adjustments.rotationDegrees + 270) % 360))
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.RotateLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("-90°", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = {
                    onChange(adjustments.copy(rotationDegrees = (adjustments.rotationDegrees + 90) % 360))
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("+90°", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { onChange(adjustments.copy(flipHorizontal = !adjustments.flipHorizontal)) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Flip H", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { onChange(adjustments.copy(flipVertical = !adjustments.flipVertical)) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Flip V", fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun PhotoTextPanel(
    overlays: List<TextOverlay>,
    onAdd: (TextOverlay) -> Unit,
    onUpdate: (TextOverlay) -> Unit,
    onRemove: (String) -> Unit
) {
    var draftText by remember { mutableStateOf("") }
    val colors = listOf(0xFFFFFFFF, 0xFF0E172A, 0xFF2F7BFF, 0xFF38BDF8, 0xFFFACC15, 0xFFFF4D6D)
    var selectedColor by remember { mutableStateOf(colors.first()) }
    var useBgBox by remember { mutableStateOf(true) }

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
                placeholder = { Text("Type caption or title...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("photo_text_input")
            )
            Button(
                onClick = {
                    if (draftText.isNotBlank()) {
                        onAdd(
                            TextOverlay(
                                text = draftText.trim(),
                                colorArgb = selectedColor,
                                hasBackground = useBgBox,
                                yFrac = 0.5f + (overlays.size % 3) * 0.12f - 0.08f
                            )
                        )
                        draftText = ""
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("photo_add_text_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add text")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                colors.forEach { argb ->
                    val active = selectedColor == argb
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                if (active) 2.5.dp else 1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                CircleShape
                            )
                            .clickable { selectedColor = argb }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pill BG", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(6.dp))
                Switch(checked = useBgBox, onCheckedChange = { useBgBox = it })
            }
        }
        if (overlays.isNotEmpty()) {
            val latest = overlays.last()
            StudioSliderRow(
                label = "Text Size",
                valueText = "${latest.fontSizeSp.roundToInt()}",
                value = latest.fontSizeSp,
                range = 14f..44f,
                onValueChange = { onUpdate(latest.copy(fontSizeSp = it)) }
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(overlays, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp)
                        ) {
                            Text(
                                item.text,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                            IconButton(onClick = { onRemove(item.id) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove text", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PhotoStickersPanel(
    stickers: List<StickerOverlay>,
    onAdd: (StickerOverlay) -> Unit,
    onUpdate: (StickerOverlay) -> Unit,
    onRemove: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(StickerCatalog.all, key = { "${it.group}_${it.label}" }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onAdd(
                                StickerOverlay(
                                    emoji = item.emoji,
                                    label = item.label,
                                    xFrac = 0.3f + ((stickers.size * 0.17f) % 0.45f),
                                    yFrac = 0.25f + ((stickers.size * 0.13f) % 0.5f)
                                )
                            )
                        }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(item.emoji, fontSize = 24.sp)
                        Text(item.label, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp))
                    }
                }
            }
        }
        if (stickers.isNotEmpty()) {
            val latest = stickers.last()
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                StudioSliderRow(
                    label = "Latest Sticker Size",
                    valueText = "${(latest.scale * 100).roundToInt()}%",
                    value = latest.scale,
                    range = 0.6f..2.2f,
                    onValueChange = { onUpdate(latest.copy(scale = it)) }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onUpdate(latest.copy(yFrac = (latest.yFrac - 0.1f).coerceIn(0.1f, 0.9f))) }) {
                        Text("Move Up")
                    }
                    TextButton(onClick = { onUpdate(latest.copy(yFrac = (latest.yFrac + 0.1f).coerceIn(0.1f, 0.9f))) }) {
                        Text("Move Down")
                    }
                    TextButton(onClick = { onRemove(latest.id) }) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun PhotoAiStudioPanel(
    enhanceState: AiTaskState<AiEnhanceSuggestion>,
    aiEditState: AiTaskState<Bitmap>,
    onRunAutoEnhance: () -> Unit,
    onApplyEnhance: (AiEnhanceSuggestion) -> Unit,
    onRemoveBackground: () -> Unit,
    onRunCustomAiEdit: (String) -> Unit,
    onApplyAiBitmap: (Bitmap) -> Unit,
    onClearStates: () -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    val quickPrompts = listOf(
        "Blue hour cinematic sky",
        "Clean studio portrait glow",
        "Luxury dark bokeh background",
        "Vibrant golden sunset lighting"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Free-tier Smart AI Enhance vs Blaze Image Editing info row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onRunAutoEnhance,
                enabled = enhanceState !is AiTaskState.Loading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_auto_enhance_btn")
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("AI Enhance", fontSize = 13.sp)
            }
            Button(
                onClick = onRemoveBackground,
                enabled = aiEditState !is AiTaskState.Loading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E7490)),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_remove_bg_btn")
            ) {
                Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("BG Remove", fontSize = 13.sp)
            }
        }

        // Custom AI Edit Prompt input
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = { Text("Describe an AI edit (e.g. sunset sky)...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_edit_prompt_input")
            )
            Button(
                onClick = { if (prompt.isNotBlank()) onRunCustomAiEdit(prompt.trim()) },
                enabled = prompt.isNotBlank() && aiEditState !is AiTaskState.Loading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("ai_edit_apply_prompt_btn")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = "Generate AI edit")
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(quickPrompts) { chip ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { prompt = chip }
                ) {
                    Text(
                        chip,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // AI Enhance result feedback
        when (enhanceState) {
            is AiTaskState.Loading -> StatusBanner(enhanceState.label, isLoading = true)
            is AiTaskState.Error -> StatusBanner(enhanceState.message, isError = true, onDismiss = onClearStates)
            is AiTaskState.Success -> {
                val data = enhanceState.data
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "AI Look: ${data.filterName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(data.moodSummary, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Caption: ${data.caption} ${data.hashtags.joinToString(" ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onApplyEnhance(data) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SamarSuccess)
                            ) {
                                Text("Apply Look", fontSize = 12.sp)
                            }
                            TextButton(onClick = onClearStates) { Text("Dismiss") }
                        }
                    }
                }
            }
            AiTaskState.Idle -> Unit
        }

        // AI Image Edit / BG Removal feedback
        when (aiEditState) {
            is AiTaskState.Loading -> StatusBanner(aiEditState.label, isLoading = true)
            is AiTaskState.Error -> StatusBanner(aiEditState.message, isError = true, onDismiss = onClearStates)
            is AiTaskState.Success -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SamarSuccess.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Image(
                                bitmap = aiEditState.data.asImageBitmap(),
                                contentDescription = "AI edited result preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("AI edit ready!", style = MaterialTheme.typography.titleSmall)
                        }
                        Button(
                            onClick = { onApplyAiBitmap(aiEditState.data) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Use Image", fontSize = 12.sp)
                        }
                    }
                }
            }
            AiTaskState.Idle -> Unit
        }

        Text(
            "AI Enhance uses free-tier Gemini via Firebase AI Logic (no API key). Pixel-level BG Remove & AI Prompt edits require a Firebase Blaze plan.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatusBanner(
    text: String,
    isLoading: Boolean = false,
    isError: Boolean = false,
    onDismiss: (() -> Unit)? = null
) {
    val bg = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    val fg = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = fg)
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = fg,
                modifier = Modifier.weight(1f)
            )
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = fg, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
fun StudioSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(76.dp)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(42.dp),
            maxLines = 1
        )
    }
}
