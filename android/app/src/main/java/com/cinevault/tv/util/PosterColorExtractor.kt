package com.cinevault.tv.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.drawable.BitmapDrawable
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.cinevault.tv.model.PosterGradientPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.pow

object PosterColorExtractor {
    private val urlCache = ConcurrentHashMap<String, PosterGradientPalette>()
    private val itemCache = ConcurrentHashMap<String, PosterGradientPalette>()

    fun cachedPalette(cacheKey: String): PosterGradientPalette? = itemCache[cacheKey]

    suspend fun extractPalette(
        context: Context,
        imageLoader: ImageLoader,
        cacheKey: String? = null,
        url: String?
    ): PosterGradientPalette? {
        if (cacheKey != null) {
            itemCache[cacheKey]?.let { return it }
        }
        if (url.isNullOrBlank()) return null
        urlCache[url]?.let {
            if (cacheKey != null) itemCache[cacheKey] = it
            return it
        }

        return withContext(Dispatchers.IO) {
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(240)
                .allowHardware(false)
                .build()

            val result = runCatching { imageLoader.execute(request) }.getOrNull()
            val drawable = (result as? SuccessResult)?.drawable
            val bitmap = (drawable as? BitmapDrawable)?.bitmap ?: return@withContext null

            val palette = buildPaletteFromBitmap(bitmap) ?: return@withContext null
            urlCache[url] = palette
            if (cacheKey != null) {
                itemCache[cacheKey] = palette
            }
            palette
        }
    }

    private fun buildPaletteFromBitmap(bitmap: Bitmap): PosterGradientPalette? {
        val palette = Palette.from(bitmap).maximumColorCount(16).generate()
        val dominantInt = palette.getDarkMutedColor(
            palette.getDominantColor(AndroidColor.rgb(22, 20, 24))
        )
        val secondaryInt = palette.getMutedColor(dominantInt)
        val vibrantInt = palette.getVibrantColor(
            palette.getLightVibrantColor(AndroidColor.rgb(212, 175, 99))
        )

        val primary = contrastSafeDarkRGB(dominantInt, maxLuminance = 0.036, minLuminance = 0.008)
        val secondary = contrastSafeDarkRGB(secondaryInt, maxLuminance = 0.028, minLuminance = 0.006)
        val accent = selectAccessibleAccentRGB(vibrantInt, palette.swatches)

        return PosterGradientPalette(
            r1 = primary[0], g1 = primary[1], b1 = primary[2],
            r2 = secondary[0], g2 = secondary[1], b2 = secondary[2],
            accentR = accent[0], accentG = accent[1], accentB = accent[2]
        )
    }

    private fun contrastSafeDarkRGB(
        colorInt: Int,
        maxLuminance: Double,
        minLuminance: Double
    ): FloatArray {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(colorInt, hsv)
        hsv[1] = if (hsv[1] > 0.08f) (hsv[1] * 1.15f).coerceIn(0.28f, 0.78f) else hsv[1]
        hsv[2] = (hsv[2] * 0.42f).coerceIn(0.14f, 0.28f)
        val tuned = AndroidColor.HSVToColor(hsv)
        return clampLuminance(
            AndroidColor.red(tuned) / 255.0,
            AndroidColor.green(tuned) / 255.0,
            AndroidColor.blue(tuned) / 255.0,
            minLuminance,
            maxLuminance
        )
    }

    private fun selectAccessibleAccentRGB(
        fallbackVibrant: Int,
        swatches: List<Palette.Swatch>
    ): FloatArray {
        val bestSwatch = swatches
            .filter {
                val hsl = it.hsl
                hsl[1] >= 0.20f && hsl[2] >= 0.16f
            }
            .maxByOrNull {
                val hsl = it.hsl
                hsl[1] * (0.45f + 0.55f * hsl[2].coerceAtMost(0.92f))
            }

        val chosenInt = bestSwatch?.rgb ?: fallbackVibrant
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(chosenInt, hsv)
        if (hsv[1] < 0.18f) {
            return floatArrayOf(212f / 255f, 175f / 255f, 99f / 255f)
        }
        hsv[1] = (hsv[1] * 1.15f).coerceIn(0.46f, 0.88f)
        hsv[2] = hsv[2].coerceIn(0.72f, 0.94f)
        val lifted = AndroidColor.HSVToColor(hsv)
        return clampLuminance(
            AndroidColor.red(lifted) / 255.0,
            AndroidColor.green(lifted) / 255.0,
            AndroidColor.blue(lifted) / 255.0,
            minL = 0.38,
            maxL = 0.72
        )
    }

    private fun clampLuminance(
        r: Double,
        g: Double,
        b: Double,
        minL: Double,
        maxL: Double
    ): FloatArray {
        var curR = r.coerceIn(0.0, 1.0)
        var curG = g.coerceIn(0.0, 1.0)
        var curB = b.coerceIn(0.0, 1.0)
        val currentL = relativeLuminance(curR, curG, curB)

        if (currentL < minL) {
            var low = 0.0
            var high = 1.0
            repeat(18) {
                val mid = (low + high) * 0.5
                val nr = curR + (1.0 - curR) * mid
                val ng = curG + (1.0 - curG) * mid
                val nb = curB + (1.0 - curB) * mid
                if (relativeLuminance(nr, ng, nb) < minL) low = mid else high = mid
            }
            curR += (1.0 - curR) * high
            curG += (1.0 - curG) * high
            curB += (1.0 - curB) * high
        } else if (currentL > maxL) {
            var low = 0.0
            var high = 1.0
            repeat(18) {
                val mid = (low + high) * 0.5
                if (relativeLuminance(curR * mid, curG * mid, curB * mid) > maxL) high = mid else low = mid
            }
            curR *= low
            curG *= low
            curB *= low
        }
        return floatArrayOf(curR.toFloat(), curG.toFloat(), curB.toFloat())
    }

    private fun relativeLuminance(r: Double, g: Double, b: Double): Double {
        fun lin(c: Double): Double = if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
    }
}
