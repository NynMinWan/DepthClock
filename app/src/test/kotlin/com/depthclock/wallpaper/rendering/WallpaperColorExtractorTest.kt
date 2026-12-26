package com.depthclock.wallpaper.rendering

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperColorExtractorTest {

  @Test
  fun extractsLuminousWarmTintFromGoldenPortrait() {
    val w = 40
    val h = 60
    val pixels = IntArray(w * h) { i ->
      val y = i / w
      if (y < 24) 0xFF1A1E28.toInt() // Dark top background
      else 0xFFE8C87A.toInt() // Warm blonde/golden subject
    }
    val palette = WallpaperColorExtractor.extractGlassPalette(pixels, w, h)
    assertEquals(5, palette.size)
    // Primary tint must be bright/luminous (never dark black from the top background!)
    val c = palette[0]
    val r = ((c ushr 16) and 0xFFL).toInt()
    val g = ((c ushr 8) and 0xFFL).toInt()
    val b = (c and 0xFFL).toInt()
    val lum = 0.299 * r + 0.587 * g + 0.114 * b
    assertTrue("Expected luminous tint (lum > 180), got $lum for 0x${c.toString(16)}", lum > 180.0)
    // Warm tint should have R >= B
    assertTrue("Expected warm golden bias (R >= B), got R=$r G=$g B=$b", r >= b)
  }

  @Test
  fun extractsCoolSkyPaletteFromBlueSkyline() {
    val w = 40
    val h = 60
    val pixels = IntArray(w * h) { 0xFF4C88C4.toInt() }
    val palette = WallpaperColorExtractor.extractGlassPalette(pixels, w, h)
    assertEquals(5, palette.size)
    val c = palette[0]
    val r = ((c ushr 16) and 0xFFL).toInt()
    val b = (c and 0xFFL).toInt()
    assertTrue("Expected cool blue bias (B > R), got R=$r B=$b", b > r)
  }
}
