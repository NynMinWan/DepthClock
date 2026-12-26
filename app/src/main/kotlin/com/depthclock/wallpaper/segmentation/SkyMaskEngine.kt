package com.depthclock.wallpaper.segmentation

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure Kotlin sky-region separator optimized for skyline / building / mountain photos.
 *
 * Output alpha values:
 * - 0   = sky / background (clock is visible)
 * - 255 = foreground subject (hides the clock behind it)
 */
object SkyMaskEngine {

  fun computeSkySubjectMask(
    pixels: IntArray,
    width: Int,
    height: Int,
    sensitivity: Float,
    featherRadius: Int = 2,
  ): ByteArray {
    val total = width * height
    if (total == 0 || pixels.size < total) return ByteArray(0)

    val s = sensitivity.coerceIn(0.05f, 0.95f)
    // Sample sky color statistics from top 7% strip (excluding extreme dark edge pixels if most is bright)
    val sampleRows = max(2, (height * 0.07f).toInt())
    var sumR = 0.0
    var sumG = 0.0
    var sumB = 0.0
    var sumLum = 0.0
    var count = 0

    for (y in 0 until sampleRows) {
      val rowOffset = y * width
      for (x in 0 until width) {
        val c = pixels[rowOffset + x]
        val r = (c ushr 16) and 0xFF
        val g = (c ushr 8) and 0xFF
        val b = c and 0xFF
        val lum = 0.299 * r + 0.587 * g + 0.114 * b
        sumR += r
        sumG += g
        sumB += b
        sumLum += lum
        count++
      }
    }

    val meanR = (sumR / max(1, count)).toFloat()
    val meanG = (sumG / max(1, count)).toFloat()
    val meanB = (sumB / max(1, count)).toFloat()
    val meanLum = (sumLum / max(1, count)).toFloat()

    // Adaptive thresholds driven by sensitivity slider
    val globalColorTol = 32f + s * 105f
    val localStepTol = 11f + s * 36f
    val minSkyLum = (meanLum * (0.68f - s * 0.28f)).coerceAtLeast(35f)
    val maxScanRow = (height * (0.62f + s * 0.20f)).toInt().coerceIn(sampleRows, height)

    val visited = BooleanArray(total)
    val isSky = BooleanArray(total)
    val queue = IntArray(total)
    var head = 0
    var tail = 0

    // Seed flood-fill from top row (and upper edges that match sky closely)
    for (x in 0 until width) {
      val c = pixels[x]
      val dist = colorDist(c, meanR, meanG, meanB)
      if (dist <= globalColorTol * 1.15f) {
        visited[x] = true
        isSky[x] = true
        queue[tail++] = x
      }
    }

    // Fallback seed across top corners if center top was occupied by a tall object
    if (tail < width / 8) {
      for (x in 0 until width) {
        if (!visited[x]) {
          visited[x] = true
          isSky[x] = true
          queue[tail++] = x
        }
      }
    }

    while (head < tail) {
      val idx = queue[head++]
      val x = idx % width
      val y = idx / width
      val curColor = pixels[idx]
      val cr = ((curColor ushr 16) and 0xFF).toFloat()
      val cg = ((curColor ushr 8) and 0xFF).toFloat()
      val cb = (curColor and 0xFF).toFloat()

      // Expand to 4-connected neighbors
      if (x > 0) {
        val ni = idx - 1
        if (!visited[ni]) {
          visited[ni] = true
          if (isSkyCandidate(pixels[ni], cr, cg, cb, meanR, meanG, meanB, meanLum, minSkyLum, globalColorTol, localStepTol, y, height)) {
            isSky[ni] = true
            queue[tail++] = ni
          }
        }
      }
      if (x + 1 < width) {
        val ni = idx + 1
        if (!visited[ni]) {
          visited[ni] = true
          if (isSkyCandidate(pixels[ni], cr, cg, cb, meanR, meanG, meanB, meanLum, minSkyLum, globalColorTol, localStepTol, y, height)) {
            isSky[ni] = true
            queue[tail++] = ni
          }
        }
      }
      if (y > 0) {
        val ni = idx - width
        if (!visited[ni]) {
          visited[ni] = true
          if (isSkyCandidate(pixels[ni], cr, cg, cb, meanR, meanG, meanB, meanLum, minSkyLum, globalColorTol, localStepTol, y - 1, height)) {
            isSky[ni] = true
            queue[tail++] = ni
          }
        }
      }
      if (y + 1 < maxScanRow) {
        val ni = idx + width
        if (!visited[ni]) {
          visited[ni] = true
          if (isSkyCandidate(pixels[ni], cr, cg, cb, meanR, meanG, meanB, meanLum, minSkyLum, globalColorTol, localStepTol, y + 1, height)) {
            isSky[ni] = true
            queue[tail++] = ni
          }
        }
      }
    }

    val mask = ByteArray(total) { i ->
      if (isSky[i]) 0 else 255.toByte()
    }

    return if (featherRadius > 0) boxBlurAlpha(mask, width, height, featherRadius.coerceAtMost(8)) else mask
  }

  private fun isSkyCandidate(
    color: Int,
    prevR: Float,
    prevG: Float,
    prevB: Float,
    meanR: Float,
    meanG: Float,
    meanB: Float,
    meanLum: Float,
    minSkyLum: Float,
    globalColorTol: Float,
    localStepTol: Float,
    y: Int,
    height: Int,
  ): Boolean {
    val r = ((color ushr 16) and 0xFF).toFloat()
    val g = ((color ushr 8) and 0xFF).toFloat()
    val b = (color and 0xFF).toFloat()

    // Sky near horizon is allowed to be slightly brighter/hazy
    val lum = 0.299f * r + 0.587f * g + 0.114f * b
    if (lum < minSkyLum && meanLum > 90f) return false

    // Local edge barrier stops flood fill sharply at building roofs / trees / mountains
    val dr = r - prevR
    val dg = g - prevG
    val db = b - prevB
    val stepDist = sqrt(dr * dr + dg * dg + db * db)
    if (stepDist > localStepTol) return false

    // Allow mild vertical gradient towards horizon
    val horizonFactor = 1f + (y.toFloat() / max(1, height)) * 0.45f
    val gr = r - meanR
    val gg = g - meanG
    val gb = b - meanB
    val globalDist = sqrt(gr * gr + gg * gg + gb * gb)
    if (globalDist > globalColorTol * horizonFactor) return false

    // Strongly reject highly saturated warm/green building signs & foliage when sky is neutral/cool
    val maxCh = max(r, max(g, b))
    val minCh = min(r, min(g, b))
    val sat = if (maxCh > 1f) (maxCh - minCh) / maxCh else 0f
    val meanMax = max(meanR, max(meanG, meanB))
    val meanMin = min(meanR, min(meanG, meanB))
    val meanSat = if (meanMax > 1f) (meanMax - meanMin) / meanMax else 0f
    if (sat - meanSat > 0.36f && abs(b - meanB) > 45f) return false

    return true
  }

  private fun colorDist(color: Int, mr: Float, mg: Float, mb: Float): Float {
    val r = ((color ushr 16) and 0xFF) - mr
    val g = ((color ushr 8) and 0xFF) - mg
    val b = (color and 0xFF) - mb
    return sqrt(r * r + g * g + b * b)
  }

  fun boxBlurAlpha(src: ByteArray, width: Int, height: Int, radius: Int): ByteArray {
    if (radius <= 0) return src
    val tmp = IntArray(width * height)
    val dst = ByteArray(width * height)

    // Horizontal pass
    for (y in 0 until height) {
      val row = y * width
      var sum = 0
      val window = radius * 2 + 1
      for (x in -radius..radius) {
        val cx = x.coerceIn(0, width - 1)
        sum += src[row + cx].toInt() and 0xFF
      }
      for (x in 0 until width) {
        tmp[row + x] = sum / window
        val outX = (x - radius).coerceIn(0, width - 1)
        val inX = (x + radius + 1).coerceIn(0, width - 1)
        sum += (src[row + inX].toInt() and 0xFF) - (src[row + outX].toInt() and 0xFF)
      }
    }

    // Vertical pass
    for (x in 0 until width) {
      var sum = 0
      val window = radius * 2 + 1
      for (y in -radius..radius) {
        val cy = y.coerceIn(0, height - 1)
        sum += tmp[cy * width + x]
      }
      for (y in 0 until height) {
        dst[y * width + x] = (sum / window).coerceIn(0, 255).toByte()
        val outY = (y - radius).coerceIn(0, height - 1)
        val inY = (y + radius + 1).coerceIn(0, height - 1)
        sum += tmp[inY * width + x] - tmp[outY * width + x]
      }
    }
    return dst
  }
}
