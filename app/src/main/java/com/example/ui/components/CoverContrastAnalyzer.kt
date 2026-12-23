package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.pow

/**
 * Luminance summary of a local card cover image used to tailor localized scrims and typography
 * contrast without unnecessarily darkening already-dark covers.
 */
data class CoverContrastProfile(
    val topRegionLuminance: Float,
    val overallLuminance: Float,
    val isBrightCover: Boolean
)

/**
 * Adaptive scrim and contrast styling parameters for a card with a local cover image.
 */
data class WalletCoverContrastStyle(
    val scrimStops: Array<Pair<Float, Color>>,
    val useLocalizedTextBackdrop: Boolean,
    val localizedTextBackdropColor: Color,
    val titleColor: Color,
    val inlineBadgeBackground: Color,
    val inlineBadgeBorder: Color,
    val inlineBadgeTextColor: Color,
    val footerBadgeBackground: Color,
    val footerPrimaryTextColor: Color,
    val footerFeaturedTextColor: Color
)

object CoverContrastAnalyzer {
    private const val BRIGHT_TOP_THRESHOLD = 0.34f
    private const val BRIGHT_OVERALL_THRESHOLD = 0.36f
    private const val MAX_CACHE_ENTRIES = 48

    private val cache = ConcurrentHashMap<String, CoverContrastProfile>()

    /**
     * Standard WCAG 2.1 relative luminance in [0.0, 1.0].
     */
    fun relativeLuminance(color: Color): Double {
        fun linearize(channel: Float): Double {
            val c = channel.toDouble().coerceIn(0.0, 1.0)
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }

    /**
     * Standard WCAG 2.1 contrast ratio in [1.0, 21.0].
     */
    fun contrastRatio(c1: Color, c2: Color): Double {
        val l1 = relativeLuminance(c1)
        val l2 = relativeLuminance(c2)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /**
     * Alpha-composites [foreground] over an opaque [background].
     */
    fun compositeOver(foreground: Color, background: Color): Color {
        val a = foreground.alpha.coerceIn(0f, 1f)
        return Color(
            red = foreground.red * a + background.red * (1f - a),
            green = foreground.green * a + background.green * (1f - a),
            blue = foreground.blue * a + background.blue * (1f - a),
            alpha = 1f
        )
    }

    /**
     * Preserves the accent hue while lifting luminance minimally toward crisp off-white only when
     * needed to achieve at least [minRatio] contrast against [effectiveBackdrop].
     */
    fun ensureReadableOnDarkSurface(
        accent: Color,
        effectiveBackdrop: Color,
        minRatio: Double = 5.0
    ): Color {
        if (contrastRatio(accent, effectiveBackdrop) >= minRatio) return accent
        val targetLight = Color(0xFFF8FAFC)
        var low = 0f
        var high = 1f
        var best = targetLight
        repeat(12) {
            val mid = (low + high) / 2f
            val candidate = lerp(accent, targetLight, mid)
            if (contrastRatio(candidate, effectiveBackdrop) >= minRatio) {
                best = candidate
                high = mid
            } else {
                low = mid
            }
        }
        return best
    }

    /**
     * Computes top-half (where expanded identity & Primary badge sit) and overall luminance
     * from ARGB pixel samples.
     */
    fun computeLuminanceFromArgbPixels(
        pixels: IntArray,
        width: Int,
        height: Int
    ): CoverContrastProfile {
        if (pixels.isEmpty() || width <= 0 || height <= 0) {
            return CoverContrastProfile(
                topRegionLuminance = 0.5f,
                overallLuminance = 0.5f,
                isBrightCover = true
            )
        }
        val topRows = ((height * 0.58f).toInt()).coerceIn(1, height)
        var topSum = 0.0
        var topCount = 0
        var totalSum = 0.0
        var totalCount = 0

        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                val idx = rowOffset + x
                if (idx >= pixels.size) break
                val argb = pixels[idx]
                val r = ((argb ushr 16) and 0xFF) / 255f
                val g = ((argb ushr 8) and 0xFF) / 255f
                val b = (argb and 0xFF) / 255f
                val lum = relativeLuminance(Color(r, g, b))
                totalSum += lum
                totalCount++
                if (y < topRows) {
                    topSum += lum
                    topCount++
                }
            }
        }
        val topLum = if (topCount > 0) (topSum / topCount).toFloat() else 0.5f
        val overallLum = if (totalCount > 0) (totalSum / totalCount).toFloat() else 0.5f
        val isBright = topLum >= BRIGHT_TOP_THRESHOLD || overallLum >= BRIGHT_OVERALL_THRESHOLD
        return CoverContrastProfile(
            topRegionLuminance = topLum,
            overallLuminance = overallLum,
            isBrightCover = isBright
        )
    }

    fun getCached(coverPath: String?): CoverContrastProfile? {
        if (coverPath.isNullOrBlank()) return null
        val file = File(coverPath)
        if (!file.exists() || !file.isFile) return null
        return cache["$coverPath:${file.lastModified()}"]
    }

    /**
     * Decodes a heavily downsampled thumbnail of [coverPath] on a background thread and caches
     * its luminance profile. Returns null if the image cannot be decoded.
     */
    fun analyzeCoverFile(coverPath: String?): CoverContrastProfile? {
        if (coverPath.isNullOrBlank()) return null
        val file = File(coverPath)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        val cacheKey = "$coverPath:${file.lastModified()}"
        cache[cacheKey]?.let { return it }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sampleSize = 1
        while ((rawW / sampleSize) > 48 || (rawH / sampleSize) > 48) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
        return try {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val profile = computeLuminanceFromArgbPixels(pixels, w, h)
            if (cache.size >= MAX_CACHE_ENTRIES) {
                cache.clear()
            }
            cache[cacheKey] = profile
            profile
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Resolves adaptive cover scrims, localized text backdrop, and contrast-verified accent colors
     * for [WalletBusinessCard].
     *
     * - Dark covers keep a light scrim so dark photography is never unnecessarily darkened.
     * - Bright covers (or covers whose luminance is still loading) receive a localized frosted text
     *   backdrop plus contrast-verified accent tones so title and status badges stay crisp without
     *   obscuring the surrounding cover image.
     */
    fun resolveWalletCoverStyle(
        accent: Color,
        featuredColor: Color,
        isExpanded: Boolean,
        contrastProfile: CoverContrastProfile?
    ): WalletCoverContrastStyle {
        val isBright = contrastProfile?.isBrightCover ?: true

        val scrimStops: Array<Pair<Float, Color>> = when {
            !isBright && isExpanded -> arrayOf(
                0.0f to Color(0x180B1324),
                0.28f to Color(0x360B1324),
                0.55f to Color(0x6E0C1528),
                0.82f to Color(0xB80C1528),
                1.0f to Color(0xDC0C1528)
            )
            !isBright -> arrayOf(
                0.0f to Color(0x160B1324),
                0.30f to Color(0x320B1324),
                0.55f to Color(0x8A0C1528),
                0.80f to Color(0xC80C1528),
                1.0f to Color(0xE60C1528)
            )
            isExpanded -> arrayOf(
                0.0f to Color(0x360B1324),
                0.24f to Color(0x700B1324),
                0.50f to Color(0xB00C1528),
                0.76f to Color(0xD80C1528),
                1.0f to Color(0xEE0C1528)
            )
            else -> arrayOf(
                0.0f to Color(0x280B1324),
                0.28f to Color(0x5E0B1324),
                0.50f to Color(0xBC0C1528),
                0.74f to Color(0xE60C1528),
                1.0f to Color(0xF60C1528)
            )
        }

        // Localized frosted backing behind identity text only when cover is bright (or unknown)
        val localizedBackdrop = if (isBright) Color(0x9E09111F) else Color.Transparent

        // Estimate worst-case background color behind the job title line for contrast verification
        val worstCaseCoverSample = if (isBright) Color.White else Color(0xFF2B3445)
        val titleZoneScrim = if (isExpanded) scrimStops[1].second else scrimStops[2].second
        val afterFullScrim = compositeOver(titleZoneScrim, worstCaseCoverSample)
        val effectiveTitleBackdrop = if (isBright) {
            compositeOver(localizedBackdrop, afterFullScrim)
        } else {
            afterFullScrim
        }

        val readableTitleColor = ensureReadableOnDarkSurface(
            accent = accent,
            effectiveBackdrop = effectiveTitleBackdrop,
            minRatio = 5.0
        )

        // Status badges on covers always use a crisp frosted dark capsule for guaranteed readability
        val inlineBadgeBg = if (isBright) Color(0xE609111F) else Color(0xCC0A1220)
        val effectiveInlineBg = compositeOver(inlineBadgeBg, worstCaseCoverSample)
        val readableInlineAccent = ensureReadableOnDarkSurface(
            accent = accent,
            effectiveBackdrop = effectiveInlineBg,
            minRatio = 5.0
        )

        val footerBadgeBg = if (isBright) Color(0xE009111F) else Color(0xC20A1220)
        val effectiveFooterBg = compositeOver(footerBadgeBg, worstCaseCoverSample)
        val readableFooterPrimary = ensureReadableOnDarkSurface(
            accent = accent,
            effectiveBackdrop = effectiveFooterBg,
            minRatio = 5.0
        )
        val readableFooterFeatured = ensureReadableOnDarkSurface(
            accent = featuredColor,
            effectiveBackdrop = effectiveFooterBg,
            minRatio = 5.0
        )

        return WalletCoverContrastStyle(
            scrimStops = scrimStops,
            useLocalizedTextBackdrop = isBright,
            localizedTextBackdropColor = localizedBackdrop,
            titleColor = readableTitleColor,
            inlineBadgeBackground = inlineBadgeBg,
            inlineBadgeBorder = readableInlineAccent.copy(alpha = 0.80f),
            inlineBadgeTextColor = readableInlineAccent,
            footerBadgeBackground = footerBadgeBg,
            footerPrimaryTextColor = readableFooterPrimary,
            footerFeaturedTextColor = readableFooterFeatured
        )
    }
}
