package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.AiEnhanceSuggestion
import com.example.data.AiTrendIdea
import com.example.data.FilterCatalog
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "SamarAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_EDIT_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AiResult<out T> {
    data class Success<T>(val data: T) : AiResult<T>
    data class Error(val message: String) : AiResult<Nothing>
}

class SamarAiRepository {

    private val enhanceSchema = Schema.obj(
        properties = mapOf(
            "filterId" to Schema.enumeration(
                values = FilterCatalog.presets.map { it.id },
                description = "Best matching filter ID from the preset list"
            ),
            "filterName" to Schema.string(description = "Human-readable name of the chosen look"),
            "brightness" to Schema.double(description = "Recommended brightness offset between -0.25 and 0.25"),
            "contrast" to Schema.double(description = "Recommended contrast multiplier between 0.85 and 1.45"),
            "saturation" to Schema.double(description = "Recommended saturation multiplier between 0.0 and 1.55"),
            "sharpness" to Schema.double(description = "Recommended sharpness between 0.0 and 0.85"),
            "moodSummary" to Schema.string(description = "One-sentence explanation of why these edits improve the photo"),
            "caption" to Schema.string(description = "Short punchy social media caption for the edited photo"),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "4 relevant hashtags without spaces"
            )
        )
    )

    private val trendIdeasSchema = Schema.obj(
        properties = mapOf(
            "ideas" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Catchy reel concept title"),
                        "hook" to Schema.string(description = "Opening 2-second visual or text hook"),
                        "suggestedTemplateCategory" to Schema.string(description = "Matching category such as Cinematic, Velocity, Travel, Attitude, Love, Festival, Birthday, or Trending Reels"),
                        "musicVibe" to Schema.string(description = "Suggested music mood and energy"),
                        "pacingTip" to Schema.string(description = "Editing pacing or transition tip")
                    )
                ),
                description = "List of 4 fresh viral reel editing ideas"
            )
        )
    )

    private fun buildStructuredConfig(schema: Schema, level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryEnhanceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildStructuredConfig(enhanceSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackEnhanceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildStructuredConfig(enhanceSchema, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryTrendModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildStructuredConfig(trendIdeasSchema, ThinkingLevel.LOW)
        )
    }

    private val fallbackTrendModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildStructuredConfig(trendIdeasSchema, ThinkingLevel.MINIMAL)
        )
    }

    private val imageEditModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Free-tier multimodal AI photo analysis & auto-enhance recommendation.
     * Returns real slider adjustments + filter preset + social caption & hashtags.
     */
    suspend fun analyzeAndSuggestPhotoEdits(bitmap: Bitmap): AiResult<AiEnhanceSuggestion> {
        val safeBitmap = scaleDownForAi(bitmap, maxDim = 1024)
        return try {
            val jsonString = runWithFallback(
                primary = primaryEnhanceModel,
                fallback = fallbackEnhanceModel
            ) { model ->
                val prompt = content {
                    image(safeBitmap)
                    text(
                        "You are a professional mobile photo colorist for the Samar Editz studio app. " +
                            "Analyze lighting, color balance, subject, and mood in this photo. " +
                            "Return ideal adjustment settings (brightness, contrast, saturation, sharpness), " +
                            "the best filterId from the schema enum, a brief moodSummary, a crisp social caption, and 4 hashtags."
                    )
                }
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return AiResult.Error("AI returned an empty response. Please try again.")
            }

            val obj = JSONObject(jsonString)
            val hashtagsArr = obj.optJSONArray("hashtags") ?: JSONArray()
            val tags = (0 until hashtagsArr.length()).map {
                val raw = hashtagsArr.optString(it).trim()
                if (raw.startsWith("#")) raw else "#$raw"
            }.filter { it.length > 1 }

            AiResult.Success(
                AiEnhanceSuggestion(
                    filterId = obj.optString("filterId", "vivid_blue"),
                    filterName = obj.optString("filterName", "Vivid Blue"),
                    brightness = obj.optDouble("brightness", 0.04).toFloat().coerceIn(-0.4f, 0.4f),
                    contrast = obj.optDouble("contrast", 1.15).toFloat().coerceIn(0.6f, 1.6f),
                    saturation = obj.optDouble("saturation", 1.15).toFloat().coerceIn(0.0f, 1.8f),
                    sharpness = obj.optDouble("sharpness", 0.30).toFloat().coerceIn(0.0f, 1.0f),
                    moodSummary = obj.optString("moodSummary", "Balanced highlights and richer contrast."),
                    caption = obj.optString("caption", "Shot, edited, transformed."),
                    hashtags = tags.ifEmpty { listOf("#SamarEditz", "#PhotoEdit", "#Creator", "#Visuals") }
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI analyze timed out", e)
            AiResult.Error("AI analysis timed out. Please check your connection and try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI analyze failed", e)
            AiResult.Error(e.localizedMessage ?: "AI photo analysis failed.")
        }
    }

    /**
     * Real Gemini image-to-image editing and AI background removal via gemini-nano-banana-2.1.
     * Note: Requires Firebase Blaze pay-as-you-go plan on the backend project.
     */
    suspend fun editPhotoWithAi(
        sourceBitmap: Bitmap,
        instruction: String
    ): AiResult<Bitmap> {
        val safeBitmap = scaleDownForAi(sourceBitmap, maxDim = 1024)
        return try {
            val resultBitmap = withTimeout(IMAGE_EDIT_TIMEOUT_MS) {
                val response = imageEditModel.generateContent(
                    content {
                        image(safeBitmap)
                        text(instruction)
                    }
                )
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }
            if (resultBitmap != null) {
                AiResult.Success(resultBitmap)
            } else {
                AiResult.Error("No edited image was returned by the AI model.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI image edit timed out", e)
            AiResult.Error("AI image edit timed out after 60 seconds. Please try again.")
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "AI image edit quota exceeded", e)
            AiResult.Error("AI image quota exceeded. Image generation models require a Firebase Blaze plan or available quota.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI image edit failed", e)
            AiResult.Error(e.localizedMessage ?: "AI image editing failed.")
        }
    }

    /**
     * Free-tier AI trending reel ideas generator.
     */
    suspend fun generateTrendIdeas(niche: String): AiResult<List<AiTrendIdea>> {
        return try {
            val jsonString = runWithFallback(
                primary = primaryTrendModel,
                fallback = fallbackTrendModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(
                    "Generate 4 high-energy short-form video reel editing concepts for Instagram Reels / Shorts " +
                        "focused on '$niche'. Keep hooks punchy and practical for mobile editing in Samar Editz."
                ).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return AiResult.Error("AI returned no trend ideas.")
            }

            val arr = JSONObject(jsonString).optJSONArray("ideas") ?: JSONArray()
            val ideas = (0 until arr.length()).mapNotNull { i ->
                val item = arr.optJSONObject(i) ?: return@mapNotNull null
                AiTrendIdea(
                    title = item.optString("title", "Trending Reel Edit"),
                    hook = item.optString("hook", "Start with a flash reveal"),
                    suggestedTemplateCategory = item.optString("suggestedTemplateCategory", "Trending Reels"),
                    musicVibe = item.optString("musicVibe", "Upbeat electronic drop"),
                    pacingTip = item.optString("pacingTip", "Cut every 1.5s on the beat")
                )
            }
            if (ideas.isEmpty()) {
                AiResult.Error("AI returned an unexpected format. Please retry.")
            } else {
                AiResult.Success(ideas)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI trend ideas timed out", e)
            AiResult.Error("Trend idea generation timed out. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI trend ideas failed", e)
            AiResult.Error(e.localizedMessage ?: "Failed to generate trend ideas.")
        }
    }

    private fun scaleDownForAi(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        val largest = maxOf(w, h)
        if (largest <= maxDim) return source
        val ratio = maxDim.toFloat() / largest.toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}
