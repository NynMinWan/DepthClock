package com.depthclock.wallpaper.model

import kotlinx.serialization.Serializable

@Serializable
enum class ClockStyle(val label: String) {
  LIQUID_GLASS("Kính mờ"),
  SOLID_WHITE("Đặc"),
  OUTLINE_GLASS("Viền kính"),
  MINIMAL_SOFT("Mềm mại"),
}

@Serializable
enum class ClockFont(val label: String) {
  CONDENSED("Big Clock"),
  BOLD_SANS("Kính tròn"),
  CLEAN_SANS("Siêu cao"),
  SERIF("Đậm nét"),
  POSTER("Poster"),
}

@Serializable
enum class ClockLayout(val label: String) {
  HORIZONTAL("Ngang"),
  STACKED("2 dòng"),
  VERTICAL("Cột dọc"),
}

@Serializable
enum class DateLayout(val label: String) {
  SINGLE_LINE("1 dòng"),
  TWO_LINES("2 dòng"),
  VERTICAL("Xoay dọc"),
}

@Serializable
data class ClockConfig(
  val clockStyle: ClockStyle = ClockStyle.LIQUID_GLASS,
  val clockFont: ClockFont = ClockFont.CONDENSED,
  val clockXFraction: Float = 0.50f,
  val clockYFraction: Float = 0.305f,
  val clockSizeFraction: Float = 0.42f,
  val clockScaleY: Float = 1.56f,
  val letterSpacing: Float = -0.02f,
  val opacity: Float = 0.94f,
  val glassIntensity: Float = 0.80f,
  val clockColorHex: Long = 0xFFFFFFFFL,
  val use24Hour: Boolean = true,
  val showDate: Boolean = true,
  val showLunarDate: Boolean = true,
  val dateXFraction: Float = 0.50f,
  val dateYFraction: Float = 0.095f,
  val dateScale: Float = 1.0f,
  val dateBehindSubject: Boolean = false,
  val depthEnabled: Boolean = true,
  val maskThreshold: Float = 0.44f,
  val maskFeather: Int = 2,
  val invertMask: Boolean = false,
  val lastMaskSource: String = "SKY",
  val photoScale: Float = 1.0f,
  val photoOffsetX: Float = 0.0f,
  val photoOffsetY: Float = 0.0f,
  val autoColorFromPhoto: Boolean = false,
  val useCustomFont: Boolean = false,
  val customFontName: String = "",
  val customFontStamp: Long = 0L,
  val clockLayout: ClockLayout = ClockLayout.HORIZONTAL,
  val clockRotationDeg: Float = 0f,
  val dateLayout: DateLayout = DateLayout.SINGLE_LINE,
  val dateRotationDeg: Float = 0f,
)

@Serializable
data class WallpaperPreset(
  val id: String,
  val name: String,
  val config: ClockConfig,
  val bgFileName: String,
  val maskFileName: String,
  val thumbFileName: String,
  val createdAtMillis: Long,
)
