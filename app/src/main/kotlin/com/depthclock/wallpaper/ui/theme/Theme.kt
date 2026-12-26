package com.depthclock.wallpaper.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DepthDarkColors = darkColorScheme(
  primary = Color(0xFF7DD3FC),
  onPrimary = Color(0xFF062033),
  secondary = Color(0xFF38BDF8),
  background = Color(0xFF090B10),
  surface = Color(0xFF131722),
  onBackground = Color.White,
  onSurface = Color.White,
)

@Composable
fun DepthClockTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = DepthDarkColors,
    typography = Typography,
    content = content,
  )
}
