package com.example.media

import android.graphics.ColorMatrix as AndroidColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import com.example.data.FilterCatalog
import com.example.data.PhotoAdjustments

object FilterMatrixBuilder {

    fun buildAndroidMatrix(adjustments: PhotoAdjustments): AndroidColorMatrix {
        val preset = FilterCatalog.byId(adjustments.filterId)
        val mix = adjustments.filterIntensity.coerceIn(0f, 1f)

        val totalBrightness = (adjustments.brightness + preset.brightness * mix).coerceIn(-0.6f, 0.6f)
        val totalContrast = (adjustments.contrast * lerp(1f, preset.contrast, mix)).coerceIn(0.4f, 2.0f)
        val totalSaturation = (adjustments.saturation * lerp(1f, preset.saturation, mix)).coerceIn(0f, 2.2f)
        val warmth = preset.warmth * mix
        val tintBlue = preset.tintBlue * mix

        val result = AndroidColorMatrix()

        // Saturation
        val satMatrix = AndroidColorMatrix().apply { setSaturation(totalSaturation) }
        result.postConcat(satMatrix)

        // Contrast & Brightness
        val translate = (1f - totalContrast) * 128f + totalBrightness * 255f
        val cbMatrix = AndroidColorMatrix(
            floatArrayOf(
                totalContrast, 0f, 0f, 0f, translate,
                0f, totalContrast, 0f, 0f, translate,
                0f, 0f, totalContrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(cbMatrix)

        // Warmth / Cool blue studio tint
        if (warmth != 0f || tintBlue != 0f) {
            val rScale = (1f + warmth * 0.45f - tintBlue * 0.12f).coerceIn(0.75f, 1.35f)
            val gScale = (1f + warmth * 0.10f + tintBlue * 0.08f).coerceIn(0.8f, 1.25f)
            val bScale = (1f - warmth * 0.35f + tintBlue * 0.42f).coerceIn(0.75f, 1.4f)
            val tintMatrix = AndroidColorMatrix(
                floatArrayOf(
                    rScale, 0f, 0f, 0f, tintBlue * 10f,
                    0f, gScale, 0f, 0f, 0f,
                    0f, 0f, bScale, 0f, tintBlue * 18f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            result.postConcat(tintMatrix)
        }

        return result
    }

    fun buildAndroidMatrixForFilter(filterId: String, intensity: Float = 1f): AndroidColorMatrix {
        return buildAndroidMatrix(
            PhotoAdjustments(filterId = filterId, filterIntensity = intensity)
        )
    }

    fun buildComposeColorFilter(adjustments: PhotoAdjustments): ColorFilter {
        val values = buildAndroidMatrix(adjustments).array
        return ColorFilter.colorMatrix(ComposeColorMatrix(values))
    }

    fun buildComposeColorFilterForFilter(filterId: String, intensity: Float = 1f): ColorFilter {
        val values = buildAndroidMatrixForFilter(filterId, intensity).array
        return ColorFilter.colorMatrix(ComposeColorMatrix(values))
    }

    private fun lerp(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction
}
