package com.example.data

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ProjectType(val label: String) {
    PHOTO("Photo"),
    VIDEO("Video"),
    TEMPLATE("Template")
}

enum class TemplateCategory(val label: String) {
    ALL("All"),
    TRENDING("Trending Reels"),
    CINEMATIC("Cinematic"),
    VELOCITY("Velocity"),
    BIRTHDAY("Birthday"),
    LOVE("Love"),
    ATTITUDE("Attitude"),
    TRAVEL("Travel"),
    FESTIVAL("Festival"),
    REELS("Instagram Reels")
}

enum class VideoTransition(val label: String) {
    NONE("None"),
    FADE("Fade"),
    SLIDE("Slide"),
    ZOOM("Zoom"),
    DISSOLVE("Dissolve"),
    FLASH("Flash")
}

enum class CropAspect(val label: String, val ratio: Float?) {
    FREE("Free", null),
    SQUARE("1:1", 1f),
    PORTRAIT("4:5", 4f / 5f),
    REEL("9:16", 9f / 16f),
    LANDSCAPE("16:9", 16f / 9f)
}

enum class SubtitleStyle(val label: String) {
    CLEAN("Clean"),
    BOLD_BOX("Bold Box"),
    NEON("Neon Blue"),
    CINEMA("Cinema")
}

data class PhotoFilterPreset(
    val id: String,
    val name: String,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val tintBlue: Float = 0f,
    val badgeColor: Long = 0xFF135BEC
)

data class PhotoAdjustments(
    val brightness: Float = 0f,    // -0.5f .. +0.5f
    val contrast: Float = 1.0f,    // 0.5f .. 1.8f
    val saturation: Float = 1.0f,  // 0.0f .. 2.0f
    val sharpness: Float = 0.0f,   // 0.0f .. 1.0f
    val rotationDegrees: Int = 0,  // 0, 90, 180, 270
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropAspect: CropAspect = CropAspect.FREE,
    val filterId: String = "original",
    val filterIntensity: Float = 1.0f
) {
    fun toJsonString(): String = JSONObject().apply {
        put("brightness", brightness.toDouble())
        put("contrast", contrast.toDouble())
        put("saturation", saturation.toDouble())
        put("sharpness", sharpness.toDouble())
        put("rotationDegrees", rotationDegrees)
        put("flipHorizontal", flipHorizontal)
        put("flipVertical", flipVertical)
        put("cropAspect", cropAspect.name)
        put("filterId", filterId)
        put("filterIntensity", filterIntensity.toDouble())
    }.toString()

    companion object {
        fun fromJsonString(json: String?): PhotoAdjustments {
            if (json.isNullOrBlank()) return PhotoAdjustments()
            return try {
                val obj = JSONObject(json)
                PhotoAdjustments(
                    brightness = obj.optDouble("brightness", 0.0).toFloat(),
                    contrast = obj.optDouble("contrast", 1.0).toFloat(),
                    saturation = obj.optDouble("saturation", 1.0).toFloat(),
                    sharpness = obj.optDouble("sharpness", 0.0).toFloat(),
                    rotationDegrees = obj.optInt("rotationDegrees", 0),
                    flipHorizontal = obj.optBoolean("flipHorizontal", false),
                    flipVertical = obj.optBoolean("flipVertical", false),
                    cropAspect = runCatching {
                        CropAspect.valueOf(obj.optString("cropAspect", "FREE"))
                    }.getOrDefault(CropAspect.FREE),
                    filterId = obj.optString("filterId", "original"),
                    filterIntensity = obj.optDouble("filterIntensity", 1.0).toFloat()
                )
            } catch (_: Exception) {
                PhotoAdjustments()
            }
        }
    }
}

data class TextOverlay(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val colorArgb: Long = 0xFFFFFFFF,
    val fontSizeSp: Float = 24f,
    val xFrac: Float = 0.5f,
    val yFrac: Float = 0.5f,
    val isBold: Boolean = true,
    val hasBackground: Boolean = true
)

data class StickerOverlay(
    val id: String = UUID.randomUUID().toString(),
    val emoji: String,
    val label: String,
    val xFrac: Float = 0.5f,
    val yFrac: Float = 0.35f,
    val scale: Float = 1.0f
)

data class VideoClip(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String? = null,
    @DrawableRes val fallbackDrawableRes: Int? = null,
    val label: String = "Clip",
    val isVideo: Boolean = false,
    val durationMs: Long = 3500L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 3500L,
    val speed: Float = 1.0f,
    val transitionToNext: VideoTransition = VideoTransition.FADE,
    val filterId: String = "original"
) {
    val effectiveDurationMs: Long
        get() {
            val raw = (trimEndMs - trimStartMs).coerceAtLeast(500L)
            return (raw / speed.coerceIn(0.25f, 3.0f)).toLong().coerceAtLeast(400L)
        }
}

data class VideoSubtitle(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startMs: Long = 0L,
    val endMs: Long = 3000L,
    val style: SubtitleStyle = SubtitleStyle.BOLD_BOX
)

data class AudioTrack(
    val id: String,
    val title: String,
    val artist: String,
    val bpm: Int,
    val durationMs: Long,
    val mood: String,
    val uriString: String? = null,
    val accentHex: Long = 0xFF135BEC
)

data class ReelTemplate(
    val id: String,
    val title: String,
    val category: TemplateCategory,
    val secondaryTag: String,
    val description: String,
    val clipCount: Int,
    val durationSeconds: Int,
    val aspectLabel: String,
    val filterId: String,
    val defaultTransition: VideoTransition,
    val defaultSpeed: Float,
    val defaultHeadline: String,
    val defaultSubtitle: String,
    val defaultMusicId: String,
    @DrawableRes val coverResId: Int,
    val gradientStart: Color,
    val gradientEnd: Color,
    val trendingRank: Int? = null,
    val usageLabel: String = "100% Free",
    val tips: String = "Best with sharp vertical photos or short 2–3s clips."
)

data class AiEnhanceSuggestion(
    val filterId: String,
    val filterName: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val sharpness: Float,
    val moodSummary: String,
    val caption: String,
    val hashtags: List<String>
)

data class AiTrendIdea(
    val title: String,
    val hook: String,
    val suggestedTemplateCategory: String,
    val musicVibe: String,
    val pacingTip: String
)

object JsonListCodec {
    fun encodeStrings(items: List<String>): String =
        JSONArray().apply { items.forEach { put(it) } }.toString()

    fun decodeStrings(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
