package com.depthclock.wallpaper.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader

/**
 * Generates a built-in architectural skyline demo scene (matching the aesthetic
 * of a depth-effect clock framed between two modern towers) plus its exact
 * foreground mask so the app works immediately on first launch.
 */
object SampleSceneGenerator {

  data class SampleScene(val background: Bitmap, val foregroundMask: Bitmap)

  fun create(width: Int = 1080, height: Int = 2340): SampleScene {
    val bg = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val mask = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val c = Canvas(bg)
    val mc = Canvas(mask)
    val w = width.toFloat()
    val h = height.toFloat()

    // 1. Atmospheric overcast-blue sky gradient
    val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        0f, 0f, 0f, h * 0.62f,
        intArrayOf(
          Color.rgb(92, 118, 146),
          Color.rgb(154, 178, 196),
          Color.rgb(218, 226, 232),
          Color.rgb(198, 204, 206),
        ),
        floatArrayOf(0f, 0.34f, 0.72f, 1f),
        Shader.TileMode.CLAMP,
      )
    }
    c.drawRect(0f, 0f, w, h, skyPaint)

    // Soft clouds behind clock area
    val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val cloudSpecs = listOf(
      Triple(0.22f, 0.24f, 0.28f),
      Triple(0.76f, 0.16f, 0.30f),
      Triple(0.52f, 0.34f, 0.24f),
      Triple(0.38f, 0.44f, 0.26f),
      Triple(0.66f, 0.46f, 0.22f),
    )
    for ((cx, cy, rad) in cloudSpecs) {
      cloudPaint.shader = RadialGradient(
        w * cx, h * cy, w * rad,
        intArrayOf(Color.argb(120, 245, 249, 252), Color.argb(0, 245, 249, 252)),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
      )
      c.drawCircle(w * cx, h * cy, w * rad, cloudPaint)
    }

    // Horizon city haze
    val hazePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(142, 152, 160)
    }
    c.drawRect(w * 0.32f, h * 0.545f, w * 0.68f, h * 0.60f, hazePaint)
    val distantBlocks = listOf(
      floatArrayOf(0.33f, 0.53f, 0.38f, 0.57f),
      floatArrayOf(0.40f, 0.515f, 0.46f, 0.57f),
      floatArrayOf(0.49f, 0.535f, 0.54f, 0.57f),
      floatArrayOf(0.56f, 0.52f, 0.63f, 0.57f),
    )
    for (b in distantBlocks) {
      c.drawRect(w * b[0], h * b[1], w * b[2], h * b[3], hazePaint)
    }

    // 2. Boulevard / perspective road
    val roadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        0f, h * 0.57f, 0f, h,
        intArrayOf(Color.rgb(112, 114, 116), Color.rgb(78, 76, 72), Color.rgb(66, 62, 58)),
        null,
        Shader.TileMode.CLAMP,
      )
    }
    c.drawRect(0f, h * 0.57f, w, h, roadPaint)

    // Median divider curve (subtle golden-yellow accent like urban avenue)
    val lanePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(120, 224, 222, 212)
      strokeWidth = w * 0.005f
      style = Paint.Style.STROKE
    }
    c.drawLine(w * 0.50f, h * 0.57f, w * 0.24f, h, lanePaint)
    c.drawLine(w * 0.56f, h * 0.57f, w * 0.88f, h, lanePaint)

    val dividerPath = Path().apply {
      moveTo(w * 0.53f, h * 0.58f)
      cubicTo(w * 0.52f, h * 0.68f, w * 0.49f, h * 0.82f, w * 0.45f, h)
    }
    val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(206, 174, 78)
      strokeWidth = w * 0.016f
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
    }
    c.drawPath(dividerPath, dividerPaint)
    val dividerHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(240, 216, 128)
      strokeWidth = w * 0.004f
      style = Paint.Style.STROKE
    }
    c.drawPath(dividerPath, dividerHighlight)

    // 3. Foreground buildings (drawn on BOTH background and solid mask!)
    val solidMaskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      style = Paint.Style.FILL
    }

    // Left glass skyscraper (tall angled roof framing the left digits!)
    val leftTower = Path().apply {
      moveTo(w * 0.06f, h * 0.255f)
      lineTo(w * 0.285f, h * 0.295f)
      lineTo(w * 0.305f, h * 0.605f)
      lineTo(w * 0.08f, h * 0.605f)
      close()
    }
    val leftTowerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        w * 0.06f, h * 0.25f, w * 0.30f, h * 0.60f,
        intArrayOf(Color.rgb(34, 62, 86), Color.rgb(58, 108, 134), Color.rgb(28, 52, 72)),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP,
      )
    }
    c.drawPath(leftTower, leftTowerPaint)
    mc.drawPath(leftTower, solidMaskPaint)

    // Left tower dark accent edge & subtle window grid
    val leftSide = Path().apply {
      moveTo(w * 0.06f, h * 0.255f)
      lineTo(w * 0.11f, h * 0.264f)
      lineTo(w * 0.13f, h * 0.605f)
      lineTo(w * 0.08f, h * 0.605f)
      close()
    }
    c.drawPath(leftSide, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 38, 56) })
    val winPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(46, 210, 236, 250)
      strokeWidth = w * 0.0028f
    }
    for (i in 1..14) {
      val wy = h * (0.295f + i * 0.022f)
      c.drawLine(w * 0.11f, wy, w * 0.29f, wy + h * 0.006f, winPaint)
    }
    for (i in 0..4) {
      val t = i / 4f
      val tx = w * (0.12f + t * 0.165f)
      c.drawLine(tx, h * 0.295f, tx + w * 0.015f, h * 0.605f, winPaint)
    }

    // Left low podium building
    val leftPodium = RectF(0f, h * 0.505f, w * 0.26f, h * 0.665f)
    c.drawRect(leftPodium, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(146, 134, 122) })
    mc.drawRect(leftPodium, solidMaskPaint)
    c.drawRect(0f, h * 0.555f, w * 0.25f, h * 0.62f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(74, 68, 64) })

    // Right classic residential tower (framing the right digits!)
    val rightTowerFront = Path().apply {
      moveTo(w * 0.69f, h * 0.335f)
      lineTo(w * 1.00f, h * 0.312f)
      lineTo(w * 1.00f, h * 0.635f)
      lineTo(w * 0.69f, h * 0.610f)
      close()
    }
    val rightFrontPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        w * 0.69f, h * 0.32f, w, h * 0.62f,
        intArrayOf(Color.rgb(174, 168, 152), Color.rgb(146, 140, 124), Color.rgb(118, 114, 102)),
        null,
        Shader.TileMode.CLAMP,
      )
    }
    c.drawPath(rightTowerFront, rightFrontPaint)
    mc.drawPath(rightTowerFront, solidMaskPaint)

    val rightTowerSide = Path().apply {
      moveTo(w * 0.635f, h * 0.352f)
      lineTo(w * 0.69f, h * 0.335f)
      lineTo(w * 0.69f, h * 0.610f)
      lineTo(w * 0.635f, h * 0.600f)
      close()
    }
    c.drawPath(rightTowerSide, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(104, 100, 90) })
    mc.drawPath(rightTowerSide, solidMaskPaint)

    // Apartment windows on right tower
    val aptWin = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(54, 58, 56) }
    for (row in 0..10) {
      val ry = h * (0.355f + row * 0.022f)
      for (col in 0..6) {
        val rx = w * (0.715f + col * 0.039f)
        c.drawRect(rx, ry, rx + w * 0.022f, ry + h * 0.012f, aptWin)
      }
    }

    // Also include whole lower half (street) in mask for clean layering when clock is dragged low
    mc.drawRect(0f, h * 0.59f, w, h, solidMaskPaint)

    // Subtle foliage silhouettes on sidewalks
    val treePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(56, 72, 54) }
    val leftTreeCenters = listOf(0.08f to 0.58f, 0.21f to 0.57f, 0.78f to 0.58f, 0.90f to 0.59f)
    for ((tx, ty) in leftTreeCenters) {
      c.drawCircle(w * tx, h * ty, w * 0.052f, treePaint)
      mc.drawCircle(w * tx, h * ty, w * 0.052f, solidMaskPaint)
    }

    // Tiny street cars for lively depth feel
    drawSimpleCar(c, w * 0.40f, h * 0.72f, w * 0.075f, h * 0.024f, Color.rgb(38, 42, 46))
    drawSimpleCar(c, w * 0.31f, h * 0.65f, w * 0.052f, h * 0.017f, Color.rgb(184, 188, 192))
    drawSimpleCar(c, w * 0.61f, h * 0.66f, w * 0.050f, h * 0.016f, Color.rgb(122, 126, 130))

    // Slight top vignette so white date reads crisp
    val topScrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        0f, 0f, 0f, h * 0.14f,
        intArrayOf(Color.argb(72, 20, 32, 46), Color.argb(0, 20, 32, 46)),
        null,
        Shader.TileMode.CLAMP,
      )
    }
    c.drawRect(0f, 0f, w, h * 0.14f, topScrim)

    return SampleScene(bg, mask)
  }

  private fun drawSimpleCar(c: Canvas, cx: Float, cy: Float, cw: Float, ch: Float, color: Int) {
    val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(90, 0, 0, 0) }
    c.drawOval(cx - cw * 0.52f, cy + ch * 0.15f, cx + cw * 0.52f, cy + ch * 0.65f, shadow)
    val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    c.drawRoundRect(cx - cw * 0.46f, cy - ch * 0.45f, cx + cw * 0.46f, cy + ch * 0.42f, ch * 0.32f, ch * 0.32f, body)
    val glass = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(140, 200, 220, 232) }
    c.drawRoundRect(cx - cw * 0.32f, cy - ch * 0.32f, cx + cw * 0.32f, cy - ch * 0.02f, ch * 0.18f, ch * 0.18f, glass)
  }
}
