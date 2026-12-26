package com.depthclock.wallpaper.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PresetPickerTest {

  @Test
  fun sequentialCyclesAndWraps() {
    assertEquals(1, WallpaperStorage.pickNextPresetIndex(size = 3, currentIndex = 0, randomMode = false))
    assertEquals(2, WallpaperStorage.pickNextPresetIndex(size = 3, currentIndex = 1, randomMode = false))
    assertEquals(0, WallpaperStorage.pickNextPresetIndex(size = 3, currentIndex = 2, randomMode = false))
  }

  @Test
  fun randomNeverRepeatsCurrentWhenMultiplePresets() {
    for (current in 0 until 4) {
      for (mockPick in 0 until 3) {
        val next = WallpaperStorage.pickNextPresetIndex(
          size = 4,
          currentIndex = current,
          randomMode = true,
          randomInt = { mockPick },
        )
        assertNotEquals("Should not repeat current=$current", current, next)
      }
    }
  }

  @Test
  fun handlesEmptyAndSinglePreset() {
    assertEquals(-1, WallpaperStorage.pickNextPresetIndex(size = 0, currentIndex = -1, randomMode = true))
    assertEquals(0, WallpaperStorage.pickNextPresetIndex(size = 1, currentIndex = 0, randomMode = true))
  }
}
