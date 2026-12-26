package com.depthclock.wallpaper.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.depthclock.wallpaper.data.WallpaperStorage
import java.util.concurrent.Executors

/**
 * Samsung One UI / Android Quick Settings tile:
 * Pull down the notification panel and tap once to cycle directly
 * to the next saved DepthClock preset without opening the app.
 */
class DepthClockTileService : TileService() {

  private val executor = Executors.newSingleThreadExecutor()

  override fun onStartListening() {
    super.onStartListening()
    val tile = qsTile ?: return
    val presets = WallpaperStorage.loadPresets(this)
    tile.state = if (presets.isNotEmpty()) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
    tile.label = "Đổi nền Depth"
    tile.subtitle = if (presets.isNotEmpty()) "${presets.size} mẫu" else "Chưa có mẫu"
    tile.updateTile()
  }

  override fun onClick() {
    super.onClick()
    executor.execute {
      val switched = WallpaperStorage.cycleToNextPreset(this@DepthClockTileService)
      val message = if (switched != null) {
        "Đã đổi sang: ${switched.name}"
      } else {
        "Hãy lưu ít nhất 1 mẫu trong DepthClock trước!"
      }
      android.os.Handler(mainLooper).post {
        qsTile?.apply {
          state = if (switched != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
          subtitle = switched?.name ?: "Chưa có mẫu"
          updateTile()
        }
        Toast.makeText(this@DepthClockTileService, message, Toast.LENGTH_SHORT).show()
      }
    }
  }

  override fun onDestroy() {
    executor.shutdownNow()
    super.onDestroy()
  }
}
