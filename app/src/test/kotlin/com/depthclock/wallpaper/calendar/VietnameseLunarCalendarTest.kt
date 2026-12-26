package com.depthclock.wallpaper.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class VietnameseLunarCalendarTest {

  @Test
  fun matchesReferenceScreenshotDate() {
    val header = VietnameseLunarCalendar.formatHeader(LocalDate.of(2026, 3, 24), showLunar = true)
    assertEquals("Th 3, 24 thg 3 · 6/2 năm Bính Ngọ", header)
  }

  @Test
  fun convertsKnownTetDatesAccurately() {
    val tet2024 = VietnameseLunarCalendar.solarToLunar(10, 2, 2024)
    assertEquals(1, tet2024.day)
    assertEquals(1, tet2024.month)
    assertEquals(2024, tet2024.year)
    assertEquals("Giáp Thìn", tet2024.yearCanChi)
    assertFalse(tet2024.isLeapMonth)

    val tet2025 = VietnameseLunarCalendar.solarToLunar(29, 1, 2025)
    assertEquals(1, tet2025.day)
    assertEquals(1, tet2025.month)
    assertEquals(2025, tet2025.year)
    assertEquals("Ất Tỵ", tet2025.yearCanChi)

    val tet2026 = VietnameseLunarCalendar.solarToLunar(17, 2, 2026)
    assertEquals(1, tet2026.day)
    assertEquals(1, tet2026.month)
    assertEquals(2026, tet2026.year)
    assertEquals("Bính Ngọ", tet2026.yearCanChi)
  }

  @Test
  fun detectsLeapSixthMonthIn2025() {
    // 2025 has a leap 6th lunar month starting 2025-07-25
    val leapDay = VietnameseLunarCalendar.solarToLunar(25, 7, 2025)
    assertEquals(1, leapDay.day)
    assertEquals(6, leapDay.month)
    assertTrue(leapDay.isLeapMonth)
    val header = VietnameseLunarCalendar.formatHeader(LocalDate.of(2025, 7, 25), showLunar = true)
    assertTrue(header.contains("nhuận"))
  }

  @Test
  fun formatsSolarOnlyWhenLunarDisabled() {
    val header = VietnameseLunarCalendar.formatHeader(LocalDate.of(2026, 3, 24), showLunar = false)
    assertEquals("Th 3, 24 thg 3", header)
  }
}
