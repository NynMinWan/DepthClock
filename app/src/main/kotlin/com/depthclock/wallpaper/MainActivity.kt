package com.depthclock.wallpaper

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.depthclock.wallpaper.ui.DepthClockApp
import com.depthclock.wallpaper.ui.theme.DepthClockTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (intent?.action == com.depthclock.wallpaper.data.WallpaperStorage.ACTION_CYCLE_PRESET) {
      val next = com.depthclock.wallpaper.data.WallpaperStorage.cycleToNextPreset(this)
      val msg = if (next != null) "Đã đổi sang: ${next.name}" else "Chưa có mẫu để đổi nhanh!"
      android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
      finish()
      return
    }
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent {
      DepthClockTheme {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = Color(0xFF090B10),
        ) {
          DepthClockApp()
        }
      }
    }
  }
}
