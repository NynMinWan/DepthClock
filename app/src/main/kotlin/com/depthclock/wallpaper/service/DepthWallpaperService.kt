package com.depthclock.wallpaper.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import com.depthclock.wallpaper.data.WallpaperStorage
import com.depthclock.wallpaper.model.ClockConfig
import com.depthclock.wallpaper.rendering.DepthClockRenderer
import java.time.LocalDateTime
import java.util.concurrent.Executors

/**
 * Battery-friendly Live Wallpaper service rendering the live glass clock & Vietnamese
 * solar/lunar date between the background image and separated foreground cutout.
 *
 * Updates strictly once per minute while visible and halts scheduling when hidden.
 */
class DepthWallpaperService : WallpaperService() {

  override fun onCreateEngine(): Engine = DepthEngine()

  private inner class DepthEngine : Engine(), SharedPreferences.OnSharedPreferenceChangeListener {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private var config: ClockConfig = ClockConfig()
    private var bgBitmap: Bitmap? = null
    private var fgBitmap: Bitmap? = null
    private var frostBitmap: Bitmap? = null
    private var isVisible = false
    private var receiverRegistered = false
    private var prefs: SharedPreferences? = null

    private val minuteTick = object : Runnable {
      override fun run() {
        drawFrame()
        scheduleNextMinute()
      }
    }

    private val timeAndReloadReceiver = object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
          WallpaperStorage.ACTION_RELOAD_WALLPAPER -> reloadAssetsAndDraw()
          Intent.ACTION_TIME_CHANGED,
          Intent.ACTION_TIMEZONE_CHANGED,
          Intent.ACTION_DATE_CHANGED -> {
            drawFrame()
            scheduleNextMinute()
          }
        }
      }
    }

    override fun onCreate(surfaceHolder: SurfaceHolder?) {
      super.onCreate(surfaceHolder)
      prefs = getSharedPreferences(WallpaperStorage.PREFS_NAME, Context.MODE_PRIVATE).also {
        it.registerOnSharedPreferenceChangeListener(this)
      }
      registerReceivers()
      reloadAssetsAndDraw()
    }

    override fun onVisibilityChanged(visible: Boolean) {
      isVisible = visible
      if (visible) {
        ioExecutor.execute {
          WallpaperStorage.maybeAutoRandomizePreset(this@DepthWallpaperService)
          reloadAssetsAndDraw()
        }
        scheduleNextMinute()
      } else {
        mainHandler.removeCallbacks(minuteTick)
      }
    }

    override fun onSurfaceChanged(holder: SurfaceHolder?, format: Int, width: Int, height: Int) {
      super.onSurfaceChanged(holder, format, width, height)
      drawFrame()
    }

    override fun onSurfaceDestroyed(holder: SurfaceHolder?) {
      super.onSurfaceDestroyed(holder)
      isVisible = false
      mainHandler.removeCallbacks(minuteTick)
    }

    override fun onDestroy() {
      mainHandler.removeCallbacks(minuteTick)
      prefs?.unregisterOnSharedPreferenceChangeListener(this)
      unregisterReceivers()
      ioExecutor.shutdownNow()
      recycleBitmaps()
      super.onDestroy()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
      if (key == WallpaperStorage.KEY_VERSION_STAMP || key == WallpaperStorage.KEY_CONFIG_JSON) {
        reloadAssetsAndDraw()
      }
    }

    private fun registerReceivers() {
      if (receiverRegistered) return
      val filter = IntentFilter().apply {
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
        addAction(Intent.ACTION_DATE_CHANGED)
        addAction(WallpaperStorage.ACTION_RELOAD_WALLPAPER)
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        registerReceiver(timeAndReloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
      } else {
        ContextCompat.registerReceiver(
          this@DepthWallpaperService,
          timeAndReloadReceiver,
          filter,
          ContextCompat.RECEIVER_NOT_EXPORTED,
        )
      }
      receiverRegistered = true
    }

    private fun unregisterReceivers() {
      if (!receiverRegistered) return
      runCatching { unregisterReceiver(timeAndReloadReceiver) }
      receiverRegistered = false
    }

    private fun scheduleNextMinute() {
      mainHandler.removeCallbacks(minuteTick)
      if (!isVisible) return
      val now = System.currentTimeMillis()
      val delayMs = 60_000L - (now % 60_000L) + 120L
      mainHandler.postDelayed(minuteTick, delayMs)
    }

    private fun reloadAssetsAndDraw() {
      ioExecutor.execute {
        val loadedConfig = WallpaperStorage.loadConfig(this@DepthWallpaperService)
        val (bg, mask) = WallpaperStorage.loadActiveLayers(this@DepthWallpaperService)
        val fg = WallpaperStorage.buildForegroundCutout(bg, mask, loadedConfig.invertMask)
        val frost = WallpaperStorage.buildFrostedBackdrop(bg)
        mask.recycle()

        mainHandler.post {
          val oldBg = bgBitmap
          val oldFg = fgBitmap
          val oldFrost = frostBitmap
          config = loadedConfig
          bgBitmap = bg
          fgBitmap = fg
          frostBitmap = frost
          oldBg?.takeIf { it !== bg }?.recycle()
          oldFg?.takeIf { it !== fg }?.recycle()
          oldFrost?.takeIf { it !== frost }?.recycle()
          drawFrame()
        }
      }
    }

    private fun drawFrame() {
      val bg = bgBitmap ?: return
      val holder = surfaceHolder ?: return
      var canvas: android.graphics.Canvas? = null
      try {
        canvas = holder.lockCanvas()
        if (canvas != null) {
          DepthClockRenderer.drawScene(
            canvas = canvas,
            width = canvas.width,
            height = canvas.height,
            background = bg,
            foregroundCutout = fgBitmap,
            frostedBackdrop = frostBitmap,
            maskOverlay = null,
            showMaskOverlay = false,
            config = config,
            dateTime = LocalDateTime.now(),
            context = this@DepthWallpaperService,
          )
        }
      } finally {
        if (canvas != null) {
          runCatching { holder.unlockCanvasAndPost(canvas) }
        }
      }
    }

    private fun recycleBitmaps() {
      bgBitmap?.recycle()
      fgBitmap?.recycle()
      frostBitmap?.recycle()
      bgBitmap = null
      fgBitmap = null
      frostBitmap = null
    }
  }
}
