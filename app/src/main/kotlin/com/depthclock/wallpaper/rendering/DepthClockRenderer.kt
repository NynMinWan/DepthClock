package com.depthclock.wallpaper.rendering

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import com.depthclock.wallpaper.R
import com.depthclock.wallpaper.calendar.VietnameseLunarCalendar
import com.depthclock.wallpaper.model.ClockConfig
import com.depthclock.wallpaper.model.ClockFont
import com.depthclock.wallpaper.model.ClockStyle
import java.time.LocalDateTime
import kotlin.math.max
import kotlin.math.min

/**
 * Shared Canvas renderer used by both the Compose live preview and DepthWallpaperService.
 * Uses embedded OFL Big Clock fonts (Antonio, Barlow Condensed, Big Shoulders Display,
 * Oswald, Bebas Neue, Be Vietnam Pro) and a soft inner-bevel Liquid Glass shader rendered
 * cleanly via an offscreen bitmap so it looks identical on both hardware & software canvases.
 */
object DepthClockRenderer {

  private val typefaceCache = mutableMapOf<ClockFont, Typeface>()
  private var dateTypefaceCache: Typeface? = null

  private var cachedCustomFontStamp: Long = -1L
  private var cachedCustomTypeface: Typeface? = null

  // Cached rendered clock layer to avoid recomputing BlurMaskFilter every frame during drags
  private var cachedClockKey: String? = null
  private var cachedClockBitmap: Bitmap? = null

  private fun getTypeface(context: Context?, config: ClockConfig): Typeface {
    if (config.useCustomFont && context != null) {
      val fontFile = com.depthclock.wallpaper.data.WallpaperStorage.customFontFile(context)
      if (fontFile.exists()) {
        if (cachedCustomFontStamp != config.customFontStamp || cachedCustomTypeface == null) {
          cachedCustomTypeface = runCatching { Typeface.createFromFile(fontFile) }.getOrNull()
          cachedCustomFontStamp = config.customFontStamp
        }
        cachedCustomTypeface?.let { return it }
      }
    }
    val font = config.clockFont
    typefaceCache[font]?.let { return it }
    val loaded = if (context != null) {
      loadFontRes(context, font)
    } else {
      null
    } ?: fallbackTypeface(font)
    typefaceCache[font] = loaded
    return loaded
  }

  private fun loadFontRes(context: Context, font: ClockFont): Typeface? {
    val (resId, wght) = when (font) {
      ClockFont.CONDENSED -> R.font.big_clock to 540
      ClockFont.BOLD_SANS -> R.font.glass_round to null
      ClockFont.CLEAN_SANS -> R.font.skyline_tall to 620
      ClockFont.SERIF -> R.font.bold_modern to 520
      ClockFont.POSTER -> R.font.poster_clean to null
    }
    return runCatching {
      if (wght != null) {
        val tempFile = java.io.File(context.cacheDir, "font_${font.name.lowercase()}_v2.ttf")
        if (!tempFile.exists() || tempFile.length() == 0L) {
          context.resources.openRawResource(resId).use { input ->
            tempFile.outputStream().use { output -> input.copyTo(output) }
          }
        }
        Typeface.Builder(tempFile)
          .setFontVariationSettings("'wght' $wght")
          .build()
      } else {
        context.resources.getFont(resId)
      }
    }.getOrNull() ?: runCatching {
      context.resources.getFont(resId)
    }.getOrNull()
  }

  private fun fallbackTypeface(font: ClockFont): Typeface = when (font) {
    ClockFont.CONDENSED -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
    ClockFont.BOLD_SANS -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
    ClockFont.CLEAN_SANS -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
    ClockFont.SERIF -> Typeface.create("sans-serif", Typeface.BOLD)
    ClockFont.POSTER -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
  }

  private fun getDateTypeface(context: Context?): Typeface {
    dateTypefaceCache?.let { return it }
    val loaded = if (context != null) {
      runCatching { context.resources.getFont(R.font.date_be_vietnam) }.getOrNull()
    } else {
      null
    } ?: Typeface.create("sans-serif-medium", Typeface.NORMAL)
    dateTypefaceCache = loaded
    return loaded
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
    context: Context? = null,
  ) {
    if (width <= 0 || height <= 0) return
    val dest = RectF(0f, 0f, width.toFloat(), height.toFloat())
    val filterPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    // Layer 1: Background image (with user pan/zoom transform)
    drawPhotoLayer(canvas, background, dest, filterPaint, config)

    // Subtle soft atmospheric wash at top so Vietnamese lunar date reads ultra crisp on bright skies
    if (config.showDate) {
      val topHeight = height * 0.14f
      val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
          0f, 0f, 0f, topHeight,
          intArrayOf(Color.argb(58, 16, 26, 40), Color.TRANSPARENT),
          null,
          Shader.TileMode.CLAMP,
        )
      }
      canvas.drawRect(0f, 0f, width.toFloat(), topHeight, scrim)
    }

    // Layer 2a: Date behind subject (if enabled)
    if (config.showDate && config.dateBehindSubject) {
      drawDateLine(canvas, context, width, height, config, dateTime)
    }

    // Layer 2b: Soft Liquid Glass Big Clock behind subject
    drawClock(canvas, context, width, height, config, dateTime, frostedBackdrop)

    // Layer 3: Foreground subject cutout locked 1:1 with background transform
    if (config.depthEnabled && foregroundCutout != null) {
      drawPhotoLayer(canvas, foregroundCutout, dest, filterPaint, config)
    }

    // Layer 3b: Optional mask editing overlay locked 1:1 with background transform
    if (showMaskOverlay && maskOverlay != null) {
      val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = PorterDuffColorFilter(Color.argb(128, 255, 72, 102), PorterDuff.Mode.SRC_IN)
      }
      drawPhotoLayer(canvas, maskOverlay, dest, tintPaint, config)
    }

    // Layer 4: Date on top (default, matching reference screenshot)
    if (config.showDate && !config.dateBehindSubject) {
      drawDateLine(canvas, context, width, height, config, dateTime)
    }
  }

  private fun drawDateLine(
    canvas: Canvas,
    context: Context?,
    width: Int,
    height: Int,
    config: ClockConfig,
    dateTime: LocalDateTime,
  ) {
    val text = VietnameseLunarCalendar.formatHeader(dateTime.toLocalDate(), config.showLunarDate)
    val baseSize = width * 0.044f * config.dateScale.coerceIn(0.7f, 1.5f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = getDateTypeface(context)
      textSize = baseSize
      color = applyAlpha(config.clockColorHex.toInt(), 0.96f)
      textAlign = Paint.Align.CENTER
      letterSpacing = 0.005f
      setShadowLayer(baseSize * 0.28f, 0f, baseSize * 0.05f, Color.argb(72, 10, 20, 32))
    }
    val maxWidth = width * 0.92f
    val measured = paint.measureText(text)
    if (measured > maxWidth && measured > 0f) {
      paint.textSize = baseSize * (maxWidth / measured)
    }
    val y = height * config.dateYFraction.coerceIn(0.025f, 0.88f) + paint.textSize * 0.85f
    val x = width * config.dateXFraction.coerceIn(0.18f, 0.82f)
    canvas.drawText(text, x, y, paint)
  }

  private fun drawClock(
    canvas: Canvas,
    context: Context?,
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

    val cacheKey = buildString {
      append(width).append('x').append(height).append('|')
      append(hourStr).append(':').append(minStr).append('|')
      append(config.clockStyle.name).append('|')
      append(config.clockFont.name).append('|')
      append(config.useCustomFont).append(':').append(config.customFontStamp).append('|')
      append("%.3f".format(config.clockSizeFraction)).append('|')
      append("%.3f".format(config.clockScaleY)).append('|')
      append("%.3f".format(config.letterSpacing)).append('|')
      append("%.2f".format(config.opacity)).append('|')
      append("%.2f".format(config.glassIntensity)).append('|')
      append(config.clockColorHex).append('|')
      append(frostedBackdrop?.generationId ?: 0)
    }

    val clockLayer = if (cachedClockKey == cacheKey && cachedClockBitmap != null && !cachedClockBitmap!!.isRecycled) {
      cachedClockBitmap!!
    } else {
      val rendered = renderClockBitmap(
        context = context,
        width = width,
        height = height,
        hourStr = hourStr,
        minStr = minStr,
        config = config,
        frostedBackdrop = frostedBackdrop,
      )
      cachedClockBitmap?.takeIf { !it.isRecycled && it !== rendered }?.recycle()
      cachedClockBitmap = rendered
      cachedClockKey = cacheKey
      rendered
    }

    // Draw cached clock centered around (clockXFraction, clockYFraction) so dragging is 60fps smooth!
    val targetCenterX = width * config.clockXFraction.coerceIn(0.15f, 0.85f)
    val targetCenterY = height * config.clockYFraction.coerceIn(0.08f, 0.82f)
    val left = targetCenterX - clockLayer.width * 0.5f
    val top = targetCenterY - clockLayer.height * 0.5f
    canvas.drawBitmap(clockLayer, left, top, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
  }

  private fun renderClockBitmap(
    context: Context?,
    width: Int,
    height: Int,
    hourStr: String,
    minStr: String,
    config: ClockConfig,
    frostedBackdrop: Bitmap?,
  ): Bitmap {
    val typeface = getTypeface(context, config)
    val textSize = width * config.clockSizeFraction.coerceIn(0.16f, 0.56f)
    val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      this.typeface = typeface
      this.textSize = textSize
      this.isSubpixelText = true
    }

    // Per-font balanced kerning & colon sizing so digits look harmonious
    val colonWidth = textSize * when (config.clockFont) {
      ClockFont.CONDENSED, ClockFont.CLEAN_SANS -> 0.16f
      else -> 0.18f
    }
    val colonPad = textSize * 0.055f
    val charGap = textSize * (config.letterSpacing.coerceIn(-0.08f, 0.18f) + 0.03f)
    val glyphs = listOf(hourStr[0].toString(), hourStr[1].toString(), ":", minStr[0].toString(), minStr[1].toString())

    val advances = FloatArray(glyphs.size)
    var maxGlyphHeight = 0f
    val tempBounds = RectF()
    val tempPath = Path()

    for (i in glyphs.indices) {
      val g = glyphs[i]
      if (g == ":") {
        advances[i] = colonWidth + colonPad * 2f
      } else {
        advances[i] = basePaint.measureText(g) + charGap
        basePaint.getTextPath(g, 0, g.length, 0f, 0f, tempPath)
        tempPath.computeBounds(tempBounds, true)
        maxGlyphHeight = max(maxGlyphHeight, tempBounds.height())
      }
    }
    if (maxGlyphHeight <= 1f) maxGlyphHeight = textSize * 0.78f

    val rawPath = Path()
    var cursorX = 0f
    // Sleek soft round pill dots matching the reference iOS 26 Big Clock
    val dotRadius = textSize * when (config.clockFont) {
      ClockFont.CLEAN_SANS -> 0.048f
      ClockFont.CONDENSED -> 0.056f
      else -> 0.062f
    }

    for (i in glyphs.indices) {
      val g = glyphs[i]
      if (g == ":") {
        val cx = cursorX + advances[i] * 0.5f - charGap * 0.35f
        rawPath.addCircle(cx, -maxGlyphHeight * 0.65f, dotRadius, Path.Direction.CW)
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

    // Keep colon dots circular; allow shrinking scaleY below 1.0 for naturally ultra-tall fonts (e.g. OPPO Big Clock)
    val scaleY = config.clockScaleY.coerceIn(0.45f, 2.25f)
    val maxTargetH = height * 0.72f
    val fitWidthScale = min(1f, (width * 0.90f) / max(1f, rawBounds.width()))
    val fitHeightScale = min(1f, maxTargetH / max(1f, rawBounds.height() * fitWidthScale * scaleY))
    val finalScaleX = fitWidthScale * fitHeightScale
    val finalScaleY = fitWidthScale * scaleY * fitHeightScale

    // Rebuild path with crisp circular colon dots AFTER vertical scaling!
    val scaledW = rawBounds.width() * finalScaleX
    val scaledH = rawBounds.height() * finalScaleY
    val pad = (width * 0.06f).toInt().coerceAtLeast(24)
    val bmpW = (scaledW + pad * 2f).toInt().coerceIn(16, 2200)
    val bmpH = (scaledH + pad * 2f).toInt().coerceIn(16, 2400)

    // Transform digits separately from colon so dots remain clean smooth circles
    val digitRawPath = Path()
    var dxCursor = 0f
    var colonCenterX = 0f
    for (i in glyphs.indices) {
      val g = glyphs[i]
      if (g == ":") {
        colonCenterX = dxCursor + advances[i] * 0.5f - charGap * 0.35f
      } else {
        val gPath = Path()
        basePaint.getTextPath(g, 0, g.length, dxCursor, 0f, gPath)
        digitRawPath.addPath(gPath)
      }
      dxCursor += advances[i]
    }

    val transform = Matrix().apply {
      postTranslate(-rawBounds.left, -rawBounds.top)
      postScale(finalScaleX, finalScaleY)
      postTranslate(pad.toFloat(), pad.toFloat())
    }
    val clockPath = Path()
    digitRawPath.transform(transform, clockPath)

    // Add perfectly round frosted dots for ':'
    val colonXScaled = (colonCenterX - rawBounds.left) * finalScaleX + pad
    val rDot = (width * 0.022f * (config.clockSizeFraction / 0.42f)).coerceIn(3.5f, width * 0.036f)
    val centerYScaled = pad + scaledH * 0.5f
    val dotSpread = scaledH * 0.165f
    clockPath.addCircle(colonXScaled, centerYScaled - dotSpread, rDot, Path.Direction.CW)
    clockPath.addCircle(colonXScaled, centerYScaled + dotSpread, rDot, Path.Direction.CW)

    val pBounds = RectF()
    clockPath.computeBounds(pBounds, true)

    val output = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
    val c = Canvas(output)
    val baseColor = config.clockColorHex.toInt()
    val alphaFactor = config.opacity.coerceIn(0.15f, 1f)
    val glass = config.glassIntensity.coerceIn(0f, 1f)

    when (config.clockStyle) {
      ClockStyle.LIQUID_GLASS -> {
        val rimTint = blendColors(baseColor, Color.WHITE, 0.42f)
        // Scale ALL blurs & strokes strictly proportionally to canvas width so
        // preview (~500px) and live wallpaper (1080px) look identical and airy!
        val glowBlur = (width * 0.015f).coerceAtLeast(2.5f)
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          color = applyAlpha(rimTint, 0.34f * alphaFactor * (0.4f + glass * 0.6f))
          maskFilter = BlurMaskFilter(glowBlur, BlurMaskFilter.Blur.OUTER)
        }
        c.drawPath(clockPath, glowPaint)

        // Creamy luminous frosted glass body (stays rich & legible even on dark backgrounds)
        val frostFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          val centerAlpha = ((0.36f + (1f - glass) * 0.44f) * alphaFactor).coerceIn(0.18f, 0.94f)
          val topAlpha = ((0.78f + (1f - glass) * 0.18f) * alphaFactor).coerceIn(0.42f, 0.98f)
          shader = LinearGradient(
            0f, pBounds.top, 0f, pBounds.bottom,
            intArrayOf(
              applyAlpha(baseColor, topAlpha),
              applyAlpha(baseColor, centerAlpha),
              applyAlpha(baseColor, centerAlpha * 0.88f),
              applyAlpha(baseColor, topAlpha * 0.94f),
            ),
            floatArrayOf(0f, 0.30f, 0.72f, 1f),
            Shader.TileMode.CLAMP,
          )
        }
        c.drawPath(clockPath, frostFill)

        // Soft inner-bevel luminous white rim clipped strictly inside digit shape
        val rimThickness = (width * 0.0155f).coerceAtLeast(3.2f)
        val rimBlur = (width * 0.0105f).coerceAtLeast(2.2f)
        c.save()
        c.clipPath(clockPath)
        val innerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = rimThickness * (0.70f + glass * 0.45f)
          strokeJoin = Paint.Join.ROUND
          strokeCap = Paint.Cap.ROUND
          color = applyAlpha(rimTint, 0.92f * alphaFactor)
          maskFilter = BlurMaskFilter(rimBlur, BlurMaskFilter.Blur.NORMAL)
        }
        c.drawPath(clockPath, innerGlow)

        // Delicate glossy specular lip on inner edge
        val specularLip = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = (width * 0.0042f).coerceAtLeast(1.4f)
          strokeJoin = Paint.Join.ROUND
          shader = LinearGradient(
            pBounds.left, pBounds.top, pBounds.right, pBounds.bottom,
            intArrayOf(
              applyAlpha(Color.WHITE, 0.98f * alphaFactor),
              applyAlpha(baseColor, 0.62f * alphaFactor),
              applyAlpha(Color.WHITE, 0.94f * alphaFactor),
            ),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
          )
        }
        c.drawPath(clockPath, specularLip)
        c.restore()

        // Hairline outer edge for crisp legibility on bright clouds
        val edgeCrisp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = (width * 0.0016f).coerceAtLeast(0.85f)
          color = applyAlpha(Color.WHITE, 0.72f * alphaFactor)
        }
        c.drawPath(clockPath, edgeCrisp)
      }

      ClockStyle.SOLID_WHITE -> {
        val softGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          color = applyAlpha(Color.BLACK, 0.16f * alphaFactor)
          maskFilter = BlurMaskFilter((width * 0.015f).coerceAtLeast(6f), BlurMaskFilter.Blur.OUTER)
        }
        c.drawPath(clockPath, softGlow)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          color = applyAlpha(baseColor, alphaFactor)
        }
        c.drawPath(clockPath, fill)
      }

      ClockStyle.OUTLINE_GLASS -> {
        val subtleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          color = applyAlpha(baseColor, 0.12f * alphaFactor)
        }
        c.drawPath(clockPath, subtleFill)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = (width * 0.0085f).coerceAtLeast(3.5f)
          strokeJoin = Paint.Join.ROUND
          color = applyAlpha(baseColor, alphaFactor)
        }
        c.drawPath(clockPath, stroke)
      }

      ClockStyle.MINIMAL_SOFT -> {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          shader = LinearGradient(
            0f, pBounds.top, 0f, pBounds.bottom,
            intArrayOf(
              applyAlpha(baseColor, alphaFactor),
              applyAlpha(baseColor, alphaFactor * 0.48f),
            ),
            null,
            Shader.TileMode.CLAMP,
          )
        }
        c.drawPath(clockPath, fill)
      }
    }

    return output
  }

  /**
   * Computes the photo-to-canvas Matrix including center-crop + user zoom & pan.
   * Clamps translation so no empty black margins appear unless user zooms out past 1.0x.
   */
  fun computePhotoMatrix(
    bitmapWidth: Int,
    bitmapHeight: Int,
    canvasWidth: Float,
    canvasHeight: Float,
    config: ClockConfig,
  ): Matrix {
    val userScale = config.photoScale.coerceIn(1.0f, 3.0f)
    val baseScale = max(canvasWidth / bitmapWidth.toFloat(), canvasHeight / bitmapHeight.toFloat())
    val totalScale = baseScale * userScale
    val scaledW = bitmapWidth * totalScale
    val scaledH = bitmapHeight * totalScale
    val maxOffsetX = max(0f, (scaledW - canvasWidth) * 0.5f)
    val maxOffsetY = max(0f, (scaledH - canvasHeight) * 0.5f)
    val offsetX = (config.photoOffsetX * canvasWidth).coerceIn(-maxOffsetX, maxOffsetX)
    val offsetY = (config.photoOffsetY * canvasHeight).coerceIn(-maxOffsetY, maxOffsetY)
    val dx = (canvasWidth - scaledW) * 0.5f + offsetX
    val dy = (canvasHeight - scaledH) * 0.5f + offsetY
    return Matrix().apply {
      postScale(totalScale, totalScale)
      postTranslate(dx, dy)
    }
  }

  /**
   * Maps a normalized canvas point (0..1, 0..1) back to normalized bitmap coordinates (0..1, 0..1),
   * so manual brush painting stays pixel-accurate even when the photo is zoomed or panned!
   */
  fun mapCanvasToBitmapNorm(
    normX: Float,
    normY: Float,
    bitmapWidth: Int,
    bitmapHeight: Int,
    canvasAspectW: Float,
    canvasAspectH: Float,
    config: ClockConfig,
  ): Pair<Float, Float> {
    val m = computePhotoMatrix(bitmapWidth, bitmapHeight, canvasAspectW, canvasAspectH, config)
    val inv = Matrix()
    if (!m.invert(inv)) return normX to normY
    val pts = floatArrayOf(normX * canvasAspectW, normY * canvasAspectH)
    inv.mapPoints(pts)
    return (pts[0] / bitmapWidth.toFloat()).coerceIn(0f, 1f) to
      (pts[1] / bitmapHeight.toFloat()).coerceIn(0f, 1f)
  }

  private fun drawPhotoLayer(
    canvas: Canvas,
    bitmap: Bitmap,
    dest: RectF,
    paint: Paint,
    config: ClockConfig,
  ) {
    val matrix = computePhotoMatrix(bitmap.width, bitmap.height, dest.width(), dest.height(), config)
    if (dest.left != 0f || dest.top != 0f) {
      matrix.postTranslate(dest.left, dest.top)
    }
    canvas.drawBitmap(bitmap, matrix, paint)
  }

  private fun applyAlpha(color: Int, alphaFraction: Float): Int {
    val a = (Color.alpha(color) * alphaFraction.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
    return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
  }

  private fun blendColors(colorA: Int, colorB: Int, ratioB: Float): Int {
    val t = ratioB.coerceIn(0f, 1f)
    val inv = 1f - t
    val r = (Color.red(colorA) * inv + Color.red(colorB) * t).toInt().coerceIn(0, 255)
    val g = (Color.green(colorA) * inv + Color.green(colorB) * t).toInt().coerceIn(0, 255)
    val b = (Color.blue(colorA) * inv + Color.blue(colorB) * t).toInt().coerceIn(0, 255)
    return Color.rgb(r, g, b)
  }
}
