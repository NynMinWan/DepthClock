package com.depthclock.wallpaper.rendering

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.depthclock.wallpaper.calendar.VietnameseLunarCalendar
import com.depthclock.wallpaper.model.ClockConfig
import com.depthclock.wallpaper.model.ClockFont
import com.depthclock.wallpaper.model.ClockStyle
import java.time.LocalDateTime
import kotlin.math.max
import kotlin.math.min

/**
 * Shared Canvas renderer used by both the Compose live preview and DepthWallpaperService.
 * Guarantees pixel-consistent depth layering and Liquid Glass typography.
 */
object DepthClockRenderer {

  private val typefaceCache = mutableMapOf<ClockFont, Typeface>()

  private fun getTypeface(font: ClockFont): Typeface {
    return typefaceCache.getOrPut(font) {
      when (font) {
        ClockFont.CONDENSED -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
        ClockFont.BOLD_SANS -> Typeface.create("sans-serif", Typeface.BOLD)
        ClockFont.CLEAN_SANS -> Typeface.create("sans-serif-light", Typeface.NORMAL)
        ClockFont.SERIF -> Typeface.create("serif", Typeface.NORMAL)
      }
    }
  }

  private fun getDateTypeface(): Typeface {
    return Typeface.create("sans-serif-medium", Typeface.NORMAL)
  }

  fun drawScene(
    canvas: Canvas,
    width: Int,
    height: Int,
    background: Bitmap,
    foregroundCutout: Bitmap?,
    frostedBackdrop: Bitmap?,
    maskOverlay: Bitmap?,
    showMaskOverlay: Boolean,
    config: ClockConfig,
    dateTime: LocalDateTime = LocalDateTime.now(),
  ) {
    if (width <= 0 || height <= 0) return
    val dest = RectF(0f, 0f, width.toFloat(), height.toFloat())
    val filterPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    // Layer 1: Background image (center-crop matched to canvas aspect)
    drawCenterCrop(canvas, background, dest, filterPaint)

    // Optional subtle top vignette to keep the Vietnamese date legible over bright skies
    if (config.showDate) {
      val topHeight = height * 0.14f
      val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
          0f, 0f, 0f, topHeight,
          intArrayOf(Color.argb(68, 12, 20, 32), Color.TRANSPARENT),
          null,
          Shader.TileMode.CLAMP,
        )
      }
      canvas.drawRect(0f, 0f, width.toFloat(), topHeight, scrim)
    }

    // Layer 2a: Date behind subject if user toggled it
    if (config.showDate && config.dateBehindSubject) {
      drawDateLine(canvas, width, height, config, dateTime)
    }

    // Layer 2b: Clock (always behind foreground subject when depth is enabled)
    drawClock(canvas, width, height, config, dateTime, frostedBackdrop)

    // Layer 3: Foreground subject cutout covering lower portion of clock
    if (config.depthEnabled && foregroundCutout != null) {
      drawCenterCrop(canvas, foregroundCutout, dest, filterPaint)
    }

    // Layer 3b: Optional translucent mask preview overlay for brush editing
    if (showMaskOverlay && maskOverlay != null) {
      val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = android.graphics.PorterDuffColorFilter(
          Color.argb(128, 255, 72, 102),
          android.graphics.PorterDuff.Mode.SRC_IN,
        )
      }
      drawCenterCrop(canvas, maskOverlay, dest, tintPaint)
    }

    // Layer 4: Date on top (default, matching the reference screenshot)
    if (config.showDate && !config.dateBehindSubject) {
      drawDateLine(canvas, width, height, config, dateTime)
    }
  }

  private fun drawDateLine(
    canvas: Canvas,
    width: Int,
    height: Int,
    config: ClockConfig,
    dateTime: LocalDateTime,
  ) {
    val text = VietnameseLunarCalendar.formatHeader(dateTime.toLocalDate(), config.showLunarDate)
    val baseSize = width * 0.044f * config.dateScale.coerceIn(0.7f, 1.5f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = getDateTypeface()
      textSize = baseSize
      color = applyAlpha(config.clockColorHex.toInt(), 0.96f)
      textAlign = Paint.Align.CENTER
      setShadowLayer(baseSize * 0.35f, 0f, baseSize * 0.08f, Color.argb(115, 0, 0, 0))
    }
    // Auto-shrink slightly if long leap-month string gets close to screen edges
    val maxWidth = width * 0.92f
    val measured = paint.measureText(text)
    if (measured > maxWidth && measured > 0f) {
      paint.textSize = baseSize * (maxWidth / measured)
    }
    val y = height * config.dateYFraction.coerceIn(0.025f, 0.40f) + paint.textSize * 0.8f
    canvas.drawText(text, width * 0.5f, y, paint)
  }

  private fun drawClock(
    canvas: Canvas,
    width: Int,
    height: Int,
    config: ClockConfig,
    dateTime: LocalDateTime,
    frostedBackdrop: Bitmap?,
  ) {
    val rawHour = if (config.use24Hour) {
      dateTime.hour
    } else {
      val h = dateTime.hour % 12
      if (h == 0) 12 else h
    }
    val hourStr = String.format("%02d", rawHour)
    val minStr = String.format("%02d", dateTime.minute)

    val typeface = getTypeface(config.clockFont)
    val textSize = width * config.clockSizeFraction.coerceIn(0.14f, 0.50f)
    val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      this.typeface = typeface
      this.textSize = textSize
      this.isSubpixelText = true
    }

    // Build crisp combined Path for HH:MM so Liquid Glass fill & rim strokes stay razor-sharp
    val charGap = textSize * config.letterSpacing.coerceIn(-0.10f, 0.22f)
    val colonGap = textSize * 0.06f
    val colonWidth = textSize * 0.17f

    val glyphs = listOf(hourStr[0].toString(), hourStr[1].toString(), ":", minStr[0].toString(), minStr[1].toString())
    val advances = FloatArray(glyphs.size)
    var totalUnscaledWidth = 0f
    var maxGlyphHeight = 0f
    val tempBounds = RectF()
    val tempPath = Path()

    for (i in glyphs.indices) {
      val g = glyphs[i]
      if (g == ":") {
        advances[i] = colonWidth + colonGap * 2f
      } else {
        advances[i] = basePaint.measureText(g) + charGap
        basePaint.getTextPath(g, 0, g.length, 0f, 0f, tempPath)
        tempPath.computeBounds(tempBounds, true)
        maxGlyphHeight = max(maxGlyphHeight, tempBounds.height())
      }
      totalUnscaledWidth += advances[i]
    }
    // Remove trailing gap
    totalUnscaledWidth -= charGap
    if (maxGlyphHeight <= 1f) maxGlyphHeight = textSize * 0.75f

    val rawPath = Path()
    var cursorX = 0f
    val dotRadius = textSize * 0.068f
    for (i in glyphs.indices) {
      val g = glyphs[i]
      if (g == ":") {
        val cx = cursorX + advances[i] * 0.5f - charGap * 0.5f
        rawPath.addCircle(cx, -maxGlyphHeight * 0.63f, dotRadius, Path.Direction.CW)
        rawPath.addCircle(cx, -maxGlyphHeight * 0.27f, dotRadius, Path.Direction.CW)
      } else {
        val gPath = Path()
        basePaint.getTextPath(g, 0, g.length, cursorX, 0f, gPath)
        rawPath.addPath(gPath)
      }
      cursorX += advances[i]
    }

    val rawBounds = RectF()
    rawPath.computeBounds(rawBounds, true)

    // Scale vertically for that signature tall iOS 26 Liquid Glass look
    val scaleY = config.clockScaleY.coerceIn(0.85f, 2.30f)
    // Fit comfortably inside 92% width when large font + wide numbers appear
    val fitWidthScale = min(1f, (width * 0.92f) / max(1f, rawBounds.width()))
    val finalScaleX = fitWidthScale
    val finalScaleY = fitWidthScale * scaleY

    val scaledW = rawBounds.width() * finalScaleX
    val scaledH = rawBounds.height() * finalScaleY
    val targetCenterX = width * config.clockXFraction.coerceIn(0.15f, 0.85f)
    val targetCenterY = height * config.clockYFraction.coerceIn(0.08f, 0.82f)

    val transform = Matrix().apply {
      postTranslate(-rawBounds.left, -rawBounds.top)
      postScale(finalScaleX, finalScaleY)
      postTranslate(targetCenterX - scaledW * 0.5f, targetCenterY - scaledH * 0.5f)
    }

    val clockPath = Path()
    rawPath.transform(transform, clockPath)
    val pBounds = RectF()
    clockPath.computeBounds(pBounds, true)

    val baseColor = config.clockColorHex.toInt()
    val alphaFactor = config.opacity.coerceIn(0.10f, 1.0f)
    val glass = config.glassIntensity.coerceIn(0.0f, 1.0f)

    when (config.clockStyle) {
      ClockStyle.LIQUID_GLASS -> {
        // 1. Wide soft shadow behind glass so digits separate gently from bright clouds
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          color = Color.argb((42 * alphaFactor).toInt(), 18, 28, 42)
          setShadowLayer(textSize * 0.14f, 0f, textSize * 0.03f, Color.argb((62 * alphaFactor).toInt(), 10, 18, 30))
        }
        canvas.drawPath(clockPath, shadowPaint)

        // 2. Frosted sky refraction clipped strictly inside digits
        if (frostedBackdrop != null && glass > 0.05f) {
          canvas.save()
          canvas.clipPath(clockPath)
          val frostPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (alphaFactor * glass * 155).toInt().coerceIn(0, 255)
          }
          drawCenterCrop(canvas, frostedBackdrop, RectF(0f, 0f, width.toFloat(), height.toFloat()), frostPaint)
          canvas.restore()
        }

        // 3. Translucent frosted glass body gradient (bright rim-lit top & bottom, airy hollow core)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          val coreAlpha = ((0.22f + (1f - glass) * 0.52f) * alphaFactor).coerceIn(0.08f, 0.96f)
          val edgeAlpha = ((0.76f + (1f - glass) * 0.18f) * alphaFactor).coerceIn(0.25f, 1.0f)
          shader = LinearGradient(
            pBounds.left, pBounds.top, pBounds.left, pBounds.bottom,
            intArrayOf(
              applyAlpha(baseColor, edgeAlpha),
              applyAlpha(baseColor, coreAlpha),
              applyAlpha(baseColor, coreAlpha * 0.85f),
              applyAlpha(baseColor, edgeAlpha * 0.94f),
            ),
            floatArrayOf(0f, 0.30f, 0.72f, 1f),
            Shader.TileMode.CLAMP,
          )
        }
        canvas.drawPath(clockPath, fillPaint)

        // 4. Inner diagonal sheen sweep
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          shader = LinearGradient(
            pBounds.left, pBounds.top, pBounds.right, pBounds.bottom,
            intArrayOf(
              applyAlpha(Color.WHITE, 0.28f * alphaFactor * glass),
              Color.TRANSPARENT,
              applyAlpha(Color.WHITE, 0.22f * alphaFactor * glass),
            ),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
          )
        }
        canvas.drawPath(clockPath, sheenPaint)

        // 5. Crisp Liquid Glass rim highlight stroke
        val rimWidth = (width * 0.0055f).coerceAtLeast(2.2f)
        val outerRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = rimWidth * (0.65f + glass * 0.85f)
          strokeJoin = Paint.Join.ROUND
          shader = LinearGradient(
            pBounds.left, pBounds.top, pBounds.right, pBounds.bottom,
            intArrayOf(
              applyAlpha(Color.WHITE, 0.96f * alphaFactor),
              applyAlpha(baseColor, 0.42f * alphaFactor),
              applyAlpha(Color.WHITE, 0.88f * alphaFactor),
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
          )
        }
        canvas.drawPath(clockPath, outerRim)

        // 6. Hairline inner highlight clipped inside digit path for curved glass bevel feel
        canvas.save()
        canvas.clipPath(clockPath)
        val innerBevel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = rimWidth * 3.0f
          color = applyAlpha(Color.WHITE, 0.24f * alphaFactor * glass)
        }
        canvas.drawPath(clockPath, innerBevel)
        canvas.restore()
      }

      ClockStyle.SOLID_WHITE -> {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          color = applyAlpha(baseColor, alphaFactor)
          setShadowLayer(textSize * 0.08f, 0f, textSize * 0.025f, Color.argb((80 * alphaFactor).toInt(), 0, 0, 0))
        }
        canvas.drawPath(clockPath, fillPaint)
      }

      ClockStyle.OUTLINE_GLASS -> {
        val subtleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          color = applyAlpha(baseColor, 0.14f * alphaFactor)
        }
        canvas.drawPath(clockPath, subtleFill)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = (width * 0.0085f).coerceAtLeast(3f) * (0.6f + glass * 0.6f)
          strokeJoin = Paint.Join.ROUND
          color = applyAlpha(baseColor, alphaFactor)
          setShadowLayer(textSize * 0.06f, 0f, textSize * 0.015f, Color.argb((90 * alphaFactor).toInt(), 0, 0, 0))
        }
        canvas.drawPath(clockPath, stroke)
      }

      ClockStyle.MINIMAL_SOFT -> {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          shader = LinearGradient(
            pBounds.left, pBounds.top, pBounds.left, pBounds.bottom,
            intArrayOf(
              applyAlpha(baseColor, alphaFactor),
              applyAlpha(baseColor, alphaFactor * 0.55f),
            ),
            null,
            Shader.TileMode.CLAMP,
          )
          setShadowLayer(textSize * 0.10f, 0f, textSize * 0.02f, Color.argb((55 * alphaFactor).toInt(), 0, 0, 0))
        }
        canvas.drawPath(clockPath, fillPaint)
      }
    }
  }

  private fun drawCenterCrop(canvas: Canvas, bitmap: Bitmap, dest: RectF, paint: Paint) {
    val scale = max(dest.width() / bitmap.width.toFloat(), dest.height() / bitmap.height.toFloat())
    val scaledW = bitmap.width * scale
    val scaledH = bitmap.height * scale
    val dx = dest.left + (dest.width() - scaledW) * 0.5f
    val dy = dest.top + (dest.height() - scaledH) * 0.5f
    val matrix = Matrix().apply {
      postScale(scale, scale)
      postTranslate(dx, dy)
    }
    canvas.drawBitmap(bitmap, matrix, paint)
  }

  private fun applyAlpha(color: Int, alphaFraction: Float): Int {
    val a = (Color.alpha(color) * alphaFraction.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
    return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
  }
}
