package com.depthclock.wallpaper.segmentation

import org.junit.Assert.assertTrue
import org.junit.Test

class SkyMaskEngineTest {

  @Test
  fun separatesSkyFromTwoDarkTowers() {
    val w = 100
    val h = 160
    val pixels = IntArray(w * h)

    for (y in 0 until h) {
      val skyR = 160 + (y * 50) / h
      val skyG = 185 + (y * 35) / h
      val skyB = 210 + (y * 20) / h
      val skyColor = (0xFF shl 24) or (skyR shl 16) or (skyG shl 8) or skyB
      for (x in 0 until w) {
        val isLeftTower = x in 8..28 && y >= 48
        val isRightTower = x in 72..94 && y >= 54
        val isRoad = y >= 110
        pixels[y * w + x] = when {
          isLeftTower -> 0xFF1E3A5F.toInt()
          isRightTower -> 0xFF6B5E4E.toInt()
          isRoad -> 0xFF4A4A48.toInt()
          else -> skyColor
        }
      }
    }

    val mask = SkyMaskEngine.computeSkySubjectMask(pixels, w, h, sensitivity = 0.45f, featherRadius = 0)
    // Center sky gap where clock sits must be transparent (0) so clock shows through
    val skyGapAlpha = mask[30 * w + 50].toInt() and 0xFF
    val upperSkyAlpha = mask[10 * w + 50].toInt() and 0xFF
    assertTrue("Expected upper sky alpha=0, got $upperSkyAlpha", upperSkyAlpha == 0)
    assertTrue("Expected center sky gap alpha=0, got $skyGapAlpha", skyGapAlpha == 0)

    // Towers and road must be opaque (255) so they hide the clock behind them
    val leftTowerAlpha = mask[75 * w + 18].toInt() and 0xFF
    val rightTowerAlpha = mask[80 * w + 82].toInt() and 0xFF
    val roadAlpha = mask[135 * w + 50].toInt() and 0xFF
    assertTrue("Expected left tower alpha=255, got $leftTowerAlpha", leftTowerAlpha == 255)
    assertTrue("Expected right tower alpha=255, got $rightTowerAlpha", rightTowerAlpha == 255)
    assertTrue("Expected road alpha=255, got $roadAlpha", roadAlpha == 255)
  }

  @Test
  fun featherRadiusProducesSoftTransition() {
    val w = 20
    val h = 20
    val hard = ByteArray(w * h) { i -> if (i / w >= 10) 255.toByte() else 0 }
    val blurred = SkyMaskEngine.boxBlurAlpha(hard, w, h, radius = 2)
    val edgeVal = blurred[10 * w + 10].toInt() and 0xFF
    assertTrue("Expected feathered edge between 1 and 254, got $edgeVal", edgeVal in 1..254)
  }
}
