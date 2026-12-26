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
  CONDENSED("Cao hẹp"),
  BOLD_SANS("Đậm"),
  CLEAN_SANS("Hiện đại"),
  SERIF("Cổ điển"),
}

@Serializable
data class ClockConfig(
  val clockStyle: ClockStyle = ClockStyle.LIQUID_GLASS,
  val clockFont: ClockFont = ClockFont.CONDENSED,
  val clockXFraction: Float = 0.50f,
  val clockYFraction: Float = 0.25f,
  val clockSizeFraction: Float = 0.35f,
  val clockScaleY: Float = 1.62f,
  val letterSpacing: Float = -0.03f,
  val opacity: Float = 0.90f,
  val glassIntensity: Float = 0.80f,
  val clockColorHex: Long = 0xFFFFFFFFL,
  val use24Hour: Boolean = true,
  val showDate: Boolean = true,
  val showLunarDate: Boolean = true,
  val dateYFraction: Float = 0.055f,
  val dateScale: Float = 1.0f,
  val dateBehindSubject: Boolean = false,
  val depthEnabled: Boolean = true,
  val maskThreshold: Float = 0.44f,
  val maskFeather: Int = 2,
  val invertMask: Boolean = false,
  val lastMaskSource: String = "SKY",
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
