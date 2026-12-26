package com.depthclock.wallpaper.rendering

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin palette extractor that samples both the upper backdrop (behind the clock)
 * and the main subject region, then lifts hues into tasteful luminous frosted-glass tints
 * so the clock harmonizes with the wallpaper while staying sharp and legible.
 */
object WallpaperColorExtractor {

  /**
   * Returns a curated list of 5 ARGB colors (as Long, e.g., 0xFFD9F2FFL):
   * - [0]: Primary auto-matched luminous glass tint
   * - [1..4]: Harmonious shades sampled from sky/upper, vibrant accent, warm/cool tone, and deeper contrast
   */
  fun extractGlassPalette(pixels: IntArray, width: Int, height: Int): List<Long> {
    if (pixels.isEmpty() || width <= 0 || height <= 0) {
      return listOf(0xFFFFFFFFL, 0xFFD9F2FFL, 0xFFFFF3CDL, 0xFFFFD6E7L, 0xFFD1FAE5L)
    }

    val total = min(pixels.size, width * height)
    val bins = IntArray(36) // 10-degree hue buckets weighted by saturation & count
    val binWeight = FloatArray(36)
    val binSatSum = FloatArray(36)
    val binLumSum = FloatArray(36)

    // Upper region (behind clock) average hue
    val topBins = FloatArray(36)
    var topR = 0.0
    var topG = 0.0
    var topB = 0.0
    var topCount = 0

    val step = max(1, total / 2400)
    var idx = 0
    while (idx < total) {
      val c = pixels[idx]
      val r = (c ushr 16) and 0xFF
      val g = (c ushr 8) and 0xFF
      val b = c and 0xFF
      val hsl = rgbToHsl(r, g, b)
      val h = hsl[0]
      val s = hsl[1]
      val l = hsl[2]
      val y = idx / width

      if (y < height * 0.45f) {
        topR += r
        topG += g
        topB += b
        topCount++
        if (s > 0.08f && l in 0.12f..0.92f) {
          val tb = ((h / 10f).toInt()).coerceIn(0, 35)
          topBins[tb] += 0.5f + s * 1.5f
        }
      }

      if (s > 0.10f && l in 0.10f..0.93f) {
        val bucket = ((h / 10f).toInt()).coerceIn(0, 35)
        val midBoost = if (y in (height * 0.2f).toInt()..(height * 0.85f).toInt()) 1.25f else 0.9f
        val weight = (0.35f + s * 2.2f) * midBoost
        bins[bucket]++
        binWeight[bucket] += weight
        binSatSum[bucket] += s * weight
        binLumSum[bucket] += l * weight
      }
      idx += step
    }

    // Rank hue buckets spaced at least 30 degrees apart for variety
    val sortedBuckets = (0 until 36)
      .filter { binWeight[it] > 0f }
      .sortedByDescending { binWeight[it] }

    val picked = mutableListOf<Int>()
    for (b in sortedBuckets) {
      if (picked.size >= 4) break
      val tooClose = picked.any { existing ->
        val d = abs(existing - b)
        min(d, 36 - d) < 4
      }
      if (!tooClose) picked.add(b)
    }

    // Upper background average color
    val topHsl = if (topCount > 0) {
      rgbToHsl((topR / topCount).toInt(), (topG / topCount).toInt(), (topB / topCount).toInt())
    } else {
      floatArrayOf(205f, 0.25f, 0.5f)
    }

    val result = mutableListOf<Long>()

    // 1. Primary auto-matched tint: blend dominant vibrant hue if strong, else upper sky hue
    val primaryHue = if (picked.isNotEmpty() && binWeight[picked[0]] > 18f) {
      picked[0] * 10f + 5f
    } else {
      topHsl[0]
    }
    val primarySat = if (picked.isNotEmpty()) {
      (binSatSum[picked[0]] / binWeight[picked[0]]).coerceIn(0.20f, 0.52f)
    } else {
      topHsl[1].coerceIn(0.14f, 0.38f)
    }
    // Keep bright frosted luminance (0.83..0.89) so glass clock looks crisp even on dark photos
    val primaryLum = if (topHsl[2] > 0.72f) 0.90f else 0.84f
    result.add(hslToArgbLong(primaryHue, primarySat, primaryLum))

    // 2. Soft sky-matched frosted tint (brighter cool/warm harmony with upper photo)
    result.add(hslToArgbLong(topHsl[0], topHsl[1].coerceIn(0.16f, 0.42f), 0.89f))

    // 3. Vibrant subject tint (slightly richer pastel for personality!)
    if (picked.isNotEmpty()) {
      val b0 = picked[0]
      val h0 = b0 * 10f + 5f
      val s0 = (binSatSum[b0] / binWeight[b0]).coerceIn(0.38f, 0.72f)
      result.add(hslToArgbLong(h0, s0, 0.77f))
    }

    // 4. Secondary distinct hue from photo
    if (picked.size >= 2) {
      val b1 = picked[1]
      val h1 = b1 * 10f + 5f
      val s1 = (binSatSum[b1] / binWeight[b1]).coerceIn(0.30f, 0.65f)
      result.add(hslToArgbLong(h1, s1, 0.80f))
    }

    // 5. Deeper complementary/tinted contrast shade (great on bright daytime skies!)
    val deepHue = if (picked.isNotEmpty()) picked[0] * 10f + 5f else topHsl[0]
    result.add(hslToArgbLong(deepHue, 0.46f, if (topHsl[2] > 0.65f) 0.34f else 0.66f))

    // Deduplicate & pad to 5 harmonious swatches if a photo is monochrome
    val distinct = result.distinct().toMutableList()
    val fallbacks = listOf(0xFFFFFFFFL, 0xFFD9F2FFL, 0xFFFFF3CDL, 0xFFFFD6E7L, 0xFFD1FAE5L)
    for (fb in fallbacks) {
      if (distinct.size >= 5) break
      if (fb !in distinct) distinct.add(fb)
    }
    return distinct.take(5)
  }

  internal fun rgbToHsl(r: Int, g: Int, b: Int): FloatArray {
    val rf = r.coerceIn(0, 255) / 255f
    val gf = g.coerceIn(0, 255) / 255f
    val bf = b.coerceIn(0, 255) / 255f
    val maxC = max(rf, max(gf, bf))
    val minC = min(rf, min(gf, bf))
    val delta = maxC - minC
    val l = (maxC + minC) * 0.5f
    if (delta < 1e-5f) return floatArrayOf(0f, 0f, l)
    val s = if (l > 0.5f) delta / (2f - maxC - minC) else delta / (maxC + minC)
    val h = when (maxC) {
      rf -> ((gf - bf) / delta + (if (gf < bf) 6f else 0f)) * 60f
      gf -> ((bf - rf) / delta + 2f) * 60f
      else -> ((rf - gf) / delta + 4f) * 60f
    }
    return floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
  }

  internal fun hslToArgbLong(h: Float, s: Float, l: Float): Long {
    val hh = ((h % 360f) + 360f) % 360f
    val ss = s.coerceIn(0f, 1f)
    val ll = l.coerceIn(0f, 1f)
    val c = (1f - abs(2f * ll - 1f)) * ss
    val x = c * (1f - abs((hh / 60f) % 2f - 1f))
    val m = ll - c * 0.5f
    val (r1, g1, b1) = when {
      hh < 60f -> Triple(c, x, 0f)
      hh < 120f -> Triple(x, c, 0f)
      hh < 180f -> Triple(0f, c, x)
      hh < 240f -> Triple(0f, x, c)
      hh < 300f -> Triple(x, 0f, c)
      else -> Triple(c, 0f, x)
    }
    val r = ((r1 + m) * 255f).toInt().coerceIn(0, 255)
    val g = ((g1 + m) * 255f).toInt().coerceIn(0, 255)
    val b = ((b1 + m) * 255f).toInt().coerceIn(0, 255)
    return (0xFF000000L) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
  }
}
