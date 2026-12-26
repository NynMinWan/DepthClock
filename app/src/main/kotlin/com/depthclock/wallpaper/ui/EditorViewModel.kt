package com.depthclock.wallpaper.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.depthclock.wallpaper.data.WallpaperStorage
import com.depthclock.wallpaper.model.ClockConfig
import com.depthclock.wallpaper.model.WallpaperPreset
import com.depthclock.wallpaper.rendering.DepthClockRenderer
import com.depthclock.wallpaper.rendering.WallpaperColorExtractor
import com.depthclock.wallpaper.segmentation.SkyMaskEngine
import com.depthclock.wallpaper.segmentation.SubjectSegmenterHelper
import com.depthclock.wallpaper.updater.AppUpdater
import com.depthclock.wallpaper.updater.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import kotlin.math.max
import kotlin.math.min

enum class BrushMode {
  MOVE_CLOCK,
  MOVE_DATE,
  MOVE_PHOTO,
  KEEP_SUBJECT,
  ERASE_SUBJECT,
}

enum class EditorTab(val label: String) {
  CLOCK("Đồng hồ"),
  DEPTH("Chiều sâu"),
  DATE("Ngày/Âm"),
  PRESETS("Mẫu"),
}

data class EditorUiState(
  val isLoading: Boolean = true,
  val isSegmenting: Boolean = false,
  val config: ClockConfig = ClockConfig(),
  val backgroundBitmap: Bitmap? = null,
  val maskBitmap: Bitmap? = null,
  val foregroundCutout: Bitmap? = null,
  val frostedBackdrop: Bitmap? = null,
  val renderRevision: Int = 0,
  val selectedTab: EditorTab = EditorTab.CLOCK,
  val brushMode: BrushMode = BrushMode.MOVE_CLOCK,
  val brushSizeNorm: Float = 0.065f,
  val showMaskOverlay: Boolean = false,
  val showSafeGuide: Boolean = true,
  val canUndoMask: Boolean = false,
  val presets: List<WallpaperPreset> = emptyList(),
  val extractedPalette: List<Long> = emptyList(),
  val autoRandomEnabled: Boolean = false,
  val autoRandomIntervalMinutes: Int = 60,
  val statusMessage: String? = null,
  val showGuideDialog: Boolean = false,
  val showSavePresetDialog: Boolean = false,
  val availableUpdate: UpdateInfo? = null,
  val showUpdateDialog: Boolean = false,
  val isCheckingUpdate: Boolean = false,
  val isDownloadingUpdate: Boolean = false,
  val downloadProgress: Float = 0f,
  val updateErrorMessage: String? = null,
  val needsInstallPermission: Boolean = false,
  val downloadedApkPath: String? = null,
)

class EditorViewModel(application: Application) : AndroidViewModel(application) {
  private val _uiState = MutableStateFlow(EditorUiState())
  val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

  private val maskUndoStack = ArrayDeque<Bitmap>()
  private var lastBrushX: Float? = null
  private var lastBrushY: Float? = null

  init {
    loadInitialState()
    if (AppUpdater.shouldRunAutoCheck(application)) {
      checkForUpdates(manual = false)
    }
  }

  private fun loadInitialState() {
    viewModelScope.launch {
      val app = getApplication<Application>()
      val loaded = withContext(Dispatchers.IO) {
        val cfg = WallpaperStorage.loadConfig(app)
        val (bg, mask) = WallpaperStorage.loadActiveLayers(app)
        val fg = WallpaperStorage.buildForegroundCutout(bg, mask, cfg.invertMask)
        val frost = WallpaperStorage.buildFrostedBackdrop(bg)
        val presets = WallpaperStorage.loadPresets(app)
        val palette = computePalette(bg)
        val autoRand = WallpaperStorage.isAutoRandomEnabled(app)
        val autoRandMin = WallpaperStorage.getAutoRandomIntervalMinutes(app)
        Pair(Triple(cfg, Triple(bg, mask, fg), Triple(frost, presets, palette)), autoRand to autoRandMin)
      }
      val (mainData, randSettings) = loaded
      val (cfg, bitmaps, extra) = mainData
      val effectiveCfg = if (cfg.autoColorFromPhoto && extra.third.isNotEmpty()) {
        cfg.copy(clockColorHex = extra.third.first())
      } else {
        cfg
      }
      _uiState.update {
        it.copy(
          isLoading = false,
          config = effectiveCfg,
          backgroundBitmap = bitmaps.first,
          maskBitmap = bitmaps.second,
          foregroundCutout = bitmaps.third,
          frostedBackdrop = extra.first,
          presets = extra.second,
          extractedPalette = extra.third,
          autoRandomEnabled = randSettings.first,
          autoRandomIntervalMinutes = randSettings.second,
          renderRevision = it.renderRevision + 1,
        )
      }
    }
  }

  fun selectTab(tab: EditorTab) {
    _uiState.update { state ->
      val nextBrush = if (tab != EditorTab.DEPTH && (state.brushMode == BrushMode.KEEP_SUBJECT || state.brushMode == BrushMode.ERASE_SUBJECT)) {
        BrushMode.MOVE_CLOCK
      } else {
        state.brushMode
      }
      val nextOverlay = if (tab != EditorTab.DEPTH) false else state.showMaskOverlay
      state.copy(selectedTab = tab, brushMode = nextBrush, showMaskOverlay = nextOverlay)
    }
  }

  fun setBrushMode(mode: BrushMode) {
    _uiState.update {
      it.copy(
        brushMode = mode,
        showMaskOverlay = if (mode == BrushMode.KEEP_SUBJECT || mode == BrushMode.ERASE_SUBJECT) true else false,
      )
    }
  }

  fun setBrushSize(sizeNorm: Float) {
    _uiState.update { it.copy(brushSizeNorm = sizeNorm.coerceIn(0.02f, 0.16f)) }
  }

  fun toggleMaskOverlay() {
    _uiState.update { it.copy(showMaskOverlay = !it.showMaskOverlay) }
  }

  fun toggleSafeGuide() {
    _uiState.update { it.copy(showSafeGuide = !it.showSafeGuide) }
  }

  fun setGuideDialogVisible(visible: Boolean) {
    _uiState.update { it.copy(showGuideDialog = visible) }
  }

  fun setSavePresetDialogVisible(visible: Boolean) {
    _uiState.update { it.copy(showSavePresetDialog = visible) }
  }

  fun setUpdateDialogVisible(visible: Boolean) {
    _uiState.update {
      it.copy(
        showUpdateDialog = visible,
        updateErrorMessage = if (!visible) null else it.updateErrorMessage,
      )
    }
  }

  fun checkForUpdates(manual: Boolean = true) {
    if (_uiState.value.isCheckingUpdate || _uiState.value.isDownloadingUpdate) return
    val app = getApplication<Application>()
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isCheckingUpdate = true,
          updateErrorMessage = null,
          statusMessage = if (manual) "Đang kiểm tra bản cập nhật..." else it.statusMessage,
        )
      }
      when (val result = AppUpdater.checkForUpdate(app)) {
        is AppUpdater.CheckResult.UpdateAvailable -> {
          _uiState.update {
            it.copy(
              isCheckingUpdate = false,
              availableUpdate = result.info,
              showUpdateDialog = true,
              statusMessage = null,
            )
          }
        }
        is AppUpdater.CheckResult.UpToDate -> {
          _uiState.update {
            it.copy(
              isCheckingUpdate = false,
              availableUpdate = null,
              statusMessage = if (manual) "Đang dùng bản mới nhất (v${result.currentVersion})." else it.statusMessage,
            )
          }
        }
        is AppUpdater.CheckResult.Error -> {
          _uiState.update {
            it.copy(
              isCheckingUpdate = false,
              statusMessage = if (manual) result.message else it.statusMessage,
            )
          }
        }
      }
    }
  }

  fun downloadAndInstallUpdate() {
    val info = _uiState.value.availableUpdate ?: return
    if (_uiState.value.isDownloadingUpdate) return
    val app = getApplication<Application>()
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isDownloadingUpdate = true,
          downloadProgress = 0f,
          updateErrorMessage = null,
          needsInstallPermission = false,
        )
      }
      val result = AppUpdater.downloadApk(app, info) { progress ->
        _uiState.update { it.copy(downloadProgress = progress) }
      }
      result.onSuccess { apkFile ->
        if (AppUpdater.canInstallUnknownApps(app)) {
          _uiState.update {
            it.copy(
              isDownloadingUpdate = false,
              downloadProgress = 1f,
              downloadedApkPath = apkFile.absolutePath,
              needsInstallPermission = false,
            )
          }
          runCatching { AppUpdater.launchApkInstaller(app, apkFile) }
            .onFailure { err ->
              _uiState.update {
                it.copy(updateErrorMessage = err.message ?: "Không mở được trình cài đặt.")
              }
            }
        } else {
          _uiState.update {
            it.copy(
              isDownloadingUpdate = false,
              downloadProgress = 1f,
              downloadedApkPath = apkFile.absolutePath,
              needsInstallPermission = true,
            )
          }
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isDownloadingUpdate = false,
            updateErrorMessage = err.message ?: "Tải bản cập nhật thất bại.",
          )
        }
      }
    }
  }

  fun retryLaunchDownloadedApk() {
    val path = _uiState.value.downloadedApkPath ?: return
    val app = getApplication<Application>()
    if (!AppUpdater.canInstallUnknownApps(app)) {
      AppUpdater.openUnknownAppsPermissionSettings(app)
      return
    }
    val file = java.io.File(path)
    if (!file.exists()) {
      downloadAndInstallUpdate()
      return
    }
    _uiState.update { it.copy(needsInstallPermission = false, updateErrorMessage = null) }
    runCatching { AppUpdater.launchApkInstaller(app, file) }
      .onFailure { err ->
        _uiState.update { it.copy(updateErrorMessage = err.message ?: "Không mở được trình cài đặt.") }
      }
  }

  fun clearStatusMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }

  fun updateConfig(transform: (ClockConfig) -> ClockConfig) {
    val prev = _uiState.value
    val next = transform(prev.config)
    val needRebuildFg = next.invertMask != prev.config.invertMask
    _uiState.update {
      it.copy(config = next, renderRevision = it.renderRevision + 1)
    }
    if (needRebuildFg) {
      rebuildForegroundCutout(next.invertMask)
    }
  }

  fun moveClockBy(dxNorm: Float, dyNorm: Float) {
    _uiState.update { state ->
      val cfg = state.config
      state.copy(
        config = cfg.copy(
          clockXFraction = (cfg.clockXFraction + dxNorm).coerceIn(0.08f, 0.92f),
          clockYFraction = (cfg.clockYFraction + dyNorm).coerceIn(0.08f, 0.90f),
        ),
        renderRevision = state.renderRevision + 1,
      )
    }
  }

  fun resetClockPosition() {
    updateConfig { it.copy(clockXFraction = 0.50f, clockYFraction = 0.305f, clockRotationDeg = 0f) }
  }

  fun moveDateBy(dxNorm: Float, dyNorm: Float) {
    _uiState.update { state ->
      val cfg = state.config
      state.copy(
        config = cfg.copy(
          dateXFraction = (cfg.dateXFraction + dxNorm).coerceIn(0.08f, 0.92f),
          dateYFraction = (cfg.dateYFraction + dyNorm).coerceIn(0.03f, 0.90f),
        ),
        renderRevision = state.renderRevision + 1,
      )
    }
  }

  fun resetDatePosition() {
    updateConfig { it.copy(dateXFraction = 0.50f, dateYFraction = 0.095f, dateRotationDeg = 0f) }
  }

  fun setAutoRandomEnabled(enabled: Boolean) {
    WallpaperStorage.setAutoRandomEnabled(getApplication(), enabled)
    _uiState.update {
      it.copy(
        autoRandomEnabled = enabled,
        statusMessage = if (enabled) "Đã bật tự động đổi ngẫu nhiên các mẫu!" else "Đã tắt tự đổi ngẫu nhiên.",
      )
    }
  }

  fun setAutoRandomInterval(minutes: Int) {
    WallpaperStorage.setAutoRandomIntervalMinutes(getApplication(), minutes)
    _uiState.update { it.copy(autoRandomIntervalMinutes = minutes) }
  }

  fun switchToRandomPresetNow() {
    viewModelScope.launch {
      val app = getApplication<Application>()
      val switched = withContext(Dispatchers.IO) {
        WallpaperStorage.switchToRandomPreset(app)
      }
      if (switched == null) {
        _uiState.update { it.copy(statusMessage = "Hãy lưu ít nhất 1 mẫu trong tab Mẫu trước!") }
        return@launch
      }
      val loaded = withContext(Dispatchers.IO) {
        val (bg, mask) = WallpaperStorage.loadPresetBitmaps(app, switched) ?: return@withContext null
        val fg = WallpaperStorage.buildForegroundCutout(bg, mask, switched.config.invertMask)
        val frost = WallpaperStorage.buildFrostedBackdrop(bg)
        val palette = computePalette(bg)
        Triple(bg, mask, Triple(fg, frost, palette))
      } ?: return@launch
      clearUndoStack()
      _uiState.update {
        it.copy(
          config = switched.config,
          backgroundBitmap = loaded.first,
          maskBitmap = loaded.second,
          foregroundCutout = loaded.third.first,
          frostedBackdrop = loaded.third.second,
          extractedPalette = loaded.third.third,
          renderRevision = it.renderRevision + 1,
          statusMessage = "Ngẫu nhiên: \"${switched.name}\"!",
        )
      }
    }
  }

  fun transformPhoto(zoomChange: Float, panXNorm: Float, panYNorm: Float) {
    val bg = _uiState.value.backgroundBitmap
    _uiState.update { state ->
      val cfg = state.config
      val nextScale = (cfg.photoScale * zoomChange).coerceIn(1.0f, 3.0f)
      val aspectW = 1080f
      val aspectH = 2340f
      val maxNormX = if (bg != null) {
        val base = max(aspectW / bg.width.toFloat(), aspectH / bg.height.toFloat())
        val scaledW = bg.width * base * nextScale
        max(0f, (scaledW - aspectW) * 0.5f / aspectW)
      } else {
        (nextScale - 1f) * 0.5f
      }
      val maxNormY = if (bg != null) {
        val base = max(aspectW / bg.width.toFloat(), aspectH / bg.height.toFloat())
        val scaledH = bg.height * base * nextScale
        max(0f, (scaledH - aspectH) * 0.5f / aspectH)
      } else {
        (nextScale - 1f) * 0.5f
      }
      state.copy(
        config = cfg.copy(
          photoScale = nextScale,
          photoOffsetX = (cfg.photoOffsetX + panXNorm).coerceIn(-maxNormX, maxNormX),
          photoOffsetY = (cfg.photoOffsetY + panYNorm).coerceIn(-maxNormY, maxNormY),
        ),
        renderRevision = state.renderRevision + 1,
      )
    }
  }

  fun resetPhotoTransform() {
    updateConfig { it.copy(photoScale = 1.0f, photoOffsetX = 0.0f, photoOffsetY = 0.0f) }
  }

  fun toggleAutoPhotoColor() {
    val state = _uiState.value
    val nextEnabled = !state.config.autoColorFromPhoto
    val autoColor = if (nextEnabled && state.extractedPalette.isNotEmpty()) {
      state.extractedPalette.first()
    } else {
      state.config.clockColorHex
    }
    updateConfig {
      it.copy(autoColorFromPhoto = nextEnabled, clockColorHex = autoColor)
    }
  }

  fun selectManualColor(colorHex: Long) {
    updateConfig {
      it.copy(autoColorFromPhoto = false, clockColorHex = colorHex)
    }
  }

  fun importCustomFont(uri: Uri) {
    viewModelScope.launch {
      val app = getApplication<Application>()
      val result = runCatching {
        withContext(Dispatchers.IO) {
          WallpaperStorage.importCustomFontFromUri(app, uri)
        }
      }
      result.onSuccess { (displayName, stamp) ->
        _uiState.update { state ->
          state.copy(
            config = state.config.copy(
              useCustomFont = true,
              customFontName = displayName,
              customFontStamp = stamp,
              // Reset vertical stretch to native 1.0x so naturally tall fonts like OPPO Big Clock look crisp immediately
              clockScaleY = 1.0f,
            ),
            renderRevision = state.renderRevision + 1,
            statusMessage = "Đã nạp font \"$displayName\"!",
          )
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(statusMessage = err.message ?: "Không đọc được file font.")
        }
      }
    }
  }

  fun importPhoto(uri: Uri) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSegmenting = true, statusMessage = "Đang mở ảnh & tách chủ thể bằng AI...") }
      val app = getApplication<Application>()
      val result = runCatching {
        val bg = withContext(Dispatchers.IO) {
          WallpaperStorage.decodeAndCropFromUri(app, uri, 1080, 2340)
        }
        val cfg = _uiState.value.config.copy(dateBehindSubject = false)
        // Prefer ML Kit Subject Segmentation first — handles both portraits (including night scenes!)
        // and foreground objects cleanly. Fall back to Sky separation only when top looks like a bright sky.
        val (mask, sourceLabel, message) = try {
          val aiMask = SubjectSegmenterHelper.segmentForegroundMask(bg)
          Triple(aiMask, "AI", "Đã tự tách chủ thể bằng AI! Có thể chỉnh thêm bằng Cọ tay.")
        } catch (_: Exception) {
          if (looksLikeDaytimeSkyTop(bg)) {
            val skyMask = withContext(Dispatchers.Default) {
              createSkyMaskBitmap(bg, cfg.maskThreshold, cfg.maskFeather)
            }
            Triple(skyMask, "SKY", "Đã tách vùng trời (Offline). Chạm Chiều sâu → Tự tách AI khi có mạng.")
          } else {
            val emptyMask = Bitmap.createBitmap(bg.width, bg.height, Bitmap.Config.ARGB_8888)
            Triple(emptyMask, "MANUAL", "Ảnh tối/chân dung cần mạng để Tự tách AI lần đầu. Anh có thể thử lại hoặc dùng Cọ tay!")
          }
        }
        val (fg, frost, palette) = withContext(Dispatchers.Default) {
          Triple(
            WallpaperStorage.buildForegroundCutout(bg, mask, cfg.invertMask),
            WallpaperStorage.buildFrostedBackdrop(bg),
            computePalette(bg),
          )
        }
        Pair(Triple(bg, mask, sourceLabel), Triple(Triple(fg, frost, palette), message, Unit))
      }
      result.onSuccess { (layers, derived) ->
        val (fg, frost, palette) = derived.first
        clearUndoStack()
        _uiState.update {
          val nextColor = if (it.config.autoColorFromPhoto && palette.isNotEmpty()) {
            palette.first()
          } else {
            it.config.clockColorHex
          }
          it.copy(
            isSegmenting = false,
            backgroundBitmap = layers.first,
            maskBitmap = layers.second,
            foregroundCutout = fg,
            frostedBackdrop = frost,
            extractedPalette = palette,
            config = it.config.copy(
              depthEnabled = true,
              dateBehindSubject = false,
              lastMaskSource = layers.third,
              photoScale = 1.0f,
              photoOffsetX = 0.0f,
              photoOffsetY = 0.0f,
              clockColorHex = nextColor,
            ),
            renderRevision = it.renderRevision + 1,
            statusMessage = derived.second,
          )
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(isSegmenting = false, statusMessage = err.message ?: "Không mở được ảnh.")
        }
      }
    }
  }

  private fun looksLikeDaytimeSkyTop(bitmap: Bitmap): Boolean {
    val w = bitmap.width
    val h = bitmap.height
    val rows = (h * 0.08f).toInt().coerceAtLeast(4)
    val stepX = (w / 32).coerceAtLeast(1)
    val stepY = (rows / 6).coerceAtLeast(1)
    var brightCount = 0
    var totalCount = 0
    var y = 0
    while (y < rows) {
      var x = 0
      while (x < w) {
        val c = bitmap.getPixel(x, y)
        val lum = 0.299 * ((c ushr 16) and 0xFF) + 0.587 * ((c ushr 8) and 0xFF) + 0.114 * (c and 0xFF)
        if (lum >= 115.0) brightCount++
        totalCount++
        x += stepX
      }
      y += stepY
    }
    return totalCount > 0 && (brightCount.toFloat() / totalCount.toFloat()) >= 0.60f
  }

  fun runSkySegmentation() {
    val bg = _uiState.value.backgroundBitmap ?: return
    val cfg = _uiState.value.config
    viewModelScope.launch {
      _uiState.update { it.copy(isSegmenting = true, statusMessage = "Đang tách nền trời...") }
      pushUndoSnapshot()
      val (mask, fg) = withContext(Dispatchers.Default) {
        val m = createSkyMaskBitmap(bg, cfg.maskThreshold, cfg.maskFeather)
        val cutout = WallpaperStorage.buildForegroundCutout(bg, m, cfg.invertMask)
        m to cutout
      }
      _uiState.update {
        it.copy(
          isSegmenting = false,
          maskBitmap = mask,
          foregroundCutout = fg,
          config = it.config.copy(depthEnabled = true, lastMaskSource = "SKY"),
          canUndoMask = maskUndoStack.isNotEmpty(),
          renderRevision = it.renderRevision + 1,
          statusMessage = "Đã tách nền trời xong.",
        )
      }
    }
  }

  fun runAiSegmentation() {
    val bg = _uiState.value.backgroundBitmap ?: return
    val cfg = _uiState.value.config
    viewModelScope.launch {
      _uiState.update { it.copy(isSegmenting = true, statusMessage = "Đang tách chủ thể bằng AI (ML Kit)...") }
      pushUndoSnapshot()
      try {
        val rawMask = SubjectSegmenterHelper.segmentForegroundMask(bg)
        val fg = withContext(Dispatchers.Default) {
          WallpaperStorage.buildForegroundCutout(bg, rawMask, cfg.invertMask)
        }
        _uiState.update {
          it.copy(
            isSegmenting = false,
            maskBitmap = rawMask,
            foregroundCutout = fg,
            config = it.config.copy(depthEnabled = true, lastMaskSource = "AI"),
            canUndoMask = maskUndoStack.isNotEmpty(),
            renderRevision = it.renderRevision + 1,
            statusMessage = "Đã tách chủ thể bằng AI thành công!",
          )
        }
      } catch (e: Exception) {
        // Pop unused snapshot if AI failed
        if (maskUndoStack.isNotEmpty()) maskUndoStack.removeLast()
        _uiState.update {
          it.copy(
            isSegmenting = false,
            canUndoMask = maskUndoStack.isNotEmpty(),
            statusMessage = "Chưa tải được model AI (cần mạng lần đầu). Anh dùng tạm Tách trời offline hoặc Cọ tay nhé!",
          )
        }
      }
    }
  }

  fun startBrushStroke() {
    val mode = _uiState.value.brushMode
    if (mode != BrushMode.KEEP_SUBJECT && mode != BrushMode.ERASE_SUBJECT) return
    pushUndoSnapshot()
    lastBrushX = null
    lastBrushY = null
  }

  fun paintBrushAt(normX: Float, normY: Float) {
    val state = _uiState.value
    val mask = state.maskBitmap ?: return
    val bg = state.backgroundBitmap ?: return
    val mode = state.brushMode
    if (mode != BrushMode.KEEP_SUBJECT && mode != BrushMode.ERASE_SUBJECT) return

    val (bmpNormX, bmpNormY) = DepthClockRenderer.mapCanvasToBitmapNorm(
      normX = normX,
      normY = normY,
      bitmapWidth = mask.width,
      bitmapHeight = mask.height,
      canvasAspectW = 1080f,
      canvasAspectH = 2340f,
      config = state.config,
    )
    val cx = bmpNormX * mask.width
    val cy = bmpNormY * mask.height
    val radius = (state.brushSizeNorm / state.config.photoScale.coerceIn(1f, 3f)) * min(mask.width, mask.height) * 0.5f

    val canvas = Canvas(mask)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = radius * 2f
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
      if (mode == BrushMode.KEEP_SUBJECT) {
        color = Color.WHITE
      } else {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
      }
    }

    val prevX = lastBrushX
    val prevY = lastBrushY
    if (prevX != null && prevY != null) {
      canvas.drawLine(prevX, prevY, cx, cy, paint)
    } else {
      paint.style = Paint.Style.FILL
      canvas.drawCircle(cx, cy, radius, paint)
    }
    lastBrushX = cx
    lastBrushY = cy

    // Rebuild fg quickly for smooth live preview
    val fg = WallpaperStorage.buildForegroundCutout(bg, mask, state.config.invertMask)
    _uiState.update {
      it.copy(
        foregroundCutout = fg,
        canUndoMask = maskUndoStack.isNotEmpty(),
        renderRevision = it.renderRevision + 1,
      )
    }
  }

  fun finishBrushStroke() {
    lastBrushX = null
    lastBrushY = null
  }

  fun undoMask() {
    val bg = _uiState.value.backgroundBitmap ?: return
    if (maskUndoStack.isEmpty()) return
    val previousMask = maskUndoStack.removeLast()
    viewModelScope.launch {
      val fg = withContext(Dispatchers.Default) {
        WallpaperStorage.buildForegroundCutout(bg, previousMask, _uiState.value.config.invertMask)
      }
      _uiState.update {
        it.copy(
          maskBitmap = previousMask,
          foregroundCutout = fg,
          canUndoMask = maskUndoStack.isNotEmpty(),
          renderRevision = it.renderRevision + 1,
        )
      }
    }
  }

  fun clearMask() {
    val mask = _uiState.value.maskBitmap ?: return
    val bg = _uiState.value.backgroundBitmap ?: return
    pushUndoSnapshot()
    val empty = Bitmap.createBitmap(mask.width, mask.height, Bitmap.Config.ARGB_8888)
    val fg = WallpaperStorage.buildForegroundCutout(bg, empty, _uiState.value.config.invertMask)
    _uiState.update {
      it.copy(
        maskBitmap = empty,
        foregroundCutout = fg,
        canUndoMask = maskUndoStack.isNotEmpty(),
        renderRevision = it.renderRevision + 1,
        statusMessage = "Đã xóa vùng che (đồng hồ hiện hoàn toàn).",
      )
    }
  }

  fun persistForWallpaper(onReady: (alreadyActive: Boolean) -> Unit) {
    val state = _uiState.value
    val bg = state.backgroundBitmap ?: return
    val mask = state.maskBitmap ?: return
    viewModelScope.launch {
      val app = getApplication<Application>()
      val alreadyActive = withContext(Dispatchers.IO) {
        WallpaperStorage.saveActiveLayers(app, bg, mask, state.config, notifyWallpaper = true)
        val isHomeActive = runCatching {
          android.app.WallpaperManager.getInstance(app).wallpaperInfo?.packageName == app.packageName
        }.getOrDefault(false)
        isHomeActive || WallpaperStorage.hasSetWallpaperOnce(app)
      }
      _uiState.update {
        it.copy(
          statusMessage = if (alreadyActive) "Đã đổi nền khóa ngay lập tức!" else "Đang mở chọn hình nền...",
        )
      }
      onReady(alreadyActive)
    }
  }

  fun markWallpaperPickerOpened() {
    WallpaperStorage.markWallpaperSetOnce(getApplication())
  }

  fun applyPresetAndPush(preset: WallpaperPreset) {
    viewModelScope.launch {
      val app = getApplication<Application>()
      val loaded = withContext(Dispatchers.IO) {
        val (bg, mask) = WallpaperStorage.loadPresetBitmaps(app, preset) ?: return@withContext null
        WallpaperStorage.saveActiveLayers(app, bg, mask, preset.config, notifyWallpaper = true)
        WallpaperStorage.setActivePresetId(app, preset.id)
        val fg = WallpaperStorage.buildForegroundCutout(bg, mask, preset.config.invertMask)
        val frost = WallpaperStorage.buildFrostedBackdrop(bg)
        val palette = computePalette(bg)
        Triple(bg, mask, Triple(fg, frost, palette))
      } ?: run {
        _uiState.update { it.copy(statusMessage = "Không tìm thấy file ảnh của mẫu này.") }
        return@launch
      }
      clearUndoStack()
      _uiState.update {
        it.copy(
          config = preset.config,
          backgroundBitmap = loaded.first,
          maskBitmap = loaded.second,
          foregroundCutout = loaded.third.first,
          frostedBackdrop = loaded.third.second,
          extractedPalette = loaded.third.third,
          renderRevision = it.renderRevision + 1,
          statusMessage = "Đã đổi ngay sang mẫu \"${preset.name}\"!",
        )
      }
    }
  }

  fun savePreset(name: String) {
    val state = _uiState.value
    val bg = state.backgroundBitmap ?: return
    val mask = state.maskBitmap ?: return
    val fg = state.foregroundCutout
    val frost = state.frostedBackdrop
    viewModelScope.launch {
      val app = getApplication<Application>()
      val updatedPresets = withContext(Dispatchers.IO) {
        val thumbW = 270
        val thumbH = 585
        val thumb = Bitmap.createBitmap(thumbW, thumbH, Bitmap.Config.ARGB_8888)
        DepthClockRenderer.drawScene(
          canvas = Canvas(thumb),
          width = thumbW,
          height = thumbH,
          background = bg,
          foregroundCutout = fg,
          frostedBackdrop = frost,
          maskOverlay = null,
          showMaskOverlay = false,
          config = state.config,
          dateTime = LocalDateTime.now(),
          context = app,
        )
        val created = WallpaperStorage.savePreset(app, name.trim(), bg, mask, thumb, state.config)
        WallpaperStorage.setActivePresetId(app, created.id)
        thumb.recycle()
        WallpaperStorage.loadPresets(app)
      }
      _uiState.update {
        it.copy(
          presets = updatedPresets,
          showSavePresetDialog = false,
          statusMessage = "Đã lưu mẫu \"${name.ifBlank { "Mẫu mới" }}\".",
        )
      }
    }
  }

  fun applyPreset(preset: WallpaperPreset) {
    viewModelScope.launch {
      val app = getApplication<Application>()
      val loaded = withContext(Dispatchers.IO) {
        val (bg, mask) = WallpaperStorage.loadPresetBitmaps(app, preset) ?: return@withContext null
        val fg = WallpaperStorage.buildForegroundCutout(bg, mask, preset.config.invertMask)
        val frost = WallpaperStorage.buildFrostedBackdrop(bg)
        val palette = computePalette(bg)
        Triple(bg, mask, Triple(fg, frost, palette))
      } ?: run {
        _uiState.update { it.copy(statusMessage = "Không tìm thấy file ảnh của mẫu này.") }
        return@launch
      }
      clearUndoStack()
      _uiState.update {
        it.copy(
          config = preset.config,
          backgroundBitmap = loaded.first,
          maskBitmap = loaded.second,
          foregroundCutout = loaded.third.first,
          frostedBackdrop = loaded.third.second,
          extractedPalette = loaded.third.third,
          renderRevision = it.renderRevision + 1,
          statusMessage = "Đã mở mẫu \"${preset.name}\".",
        )
      }
    }
  }

  fun deletePreset(presetId: String) {
    viewModelScope.launch {
      val app = getApplication<Application>()
      val updated = withContext(Dispatchers.IO) {
        WallpaperStorage.deletePreset(app, presetId)
        WallpaperStorage.loadPresets(app)
      }
      _uiState.update { it.copy(presets = updated) }
    }
  }

  private fun rebuildForegroundCutout(invertMask: Boolean) {
    val bg = _uiState.value.backgroundBitmap ?: return
    val mask = _uiState.value.maskBitmap ?: return
    viewModelScope.launch {
      val fg = withContext(Dispatchers.Default) {
        WallpaperStorage.buildForegroundCutout(bg, mask, invertMask)
      }
      _uiState.update {
        it.copy(foregroundCutout = fg, renderRevision = it.renderRevision + 1)
      }
    }
  }

  private fun pushUndoSnapshot() {
    val current = _uiState.value.maskBitmap ?: return
    val copy = current.copy(Bitmap.Config.ARGB_8888, true)
    maskUndoStack.addLast(copy)
    while (maskUndoStack.size > 10) {
      maskUndoStack.removeFirst().recycle()
    }
  }

  private fun clearUndoStack() {
    while (maskUndoStack.isNotEmpty()) {
      maskUndoStack.removeFirst().recycle()
    }
  }

  private fun computePalette(source: Bitmap): List<Long> {
    val smallW = 72
    val smallH = (smallW * (source.height.toFloat() / max(1, source.width))).toInt().coerceAtLeast(72)
    val small = Bitmap.createScaledBitmap(source, smallW, smallH, true)
    val pixels = IntArray(smallW * smallH)
    small.getPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
    small.recycle()
    return WallpaperColorExtractor.extractGlassPalette(pixels, smallW, smallH)
  }

  private fun createSkyMaskBitmap(source: Bitmap, sensitivity: Float, feather: Int): Bitmap {
    // Downscale for snappy flood-fill (~360px wide), then upscale smoothly back to full resolution
    val workW = max(180, min(360, source.width / 3))
    val workH = (workW * (source.height.toFloat() / source.width.toFloat())).toInt().coerceAtLeast(180)
    val small = Bitmap.createScaledBitmap(source, workW, workH, true)
    val pixels = IntArray(workW * workH)
    small.getPixels(pixels, 0, workW, 0, 0, workW, workH)
    small.recycle()

    val alphaBytes = SkyMaskEngine.computeSkySubjectMask(
      pixels = pixels,
      width = workW,
      height = workH,
      sensitivity = sensitivity,
      featherRadius = feather.coerceIn(0, 8),
    )

    val outPixels = IntArray(workW * workH) { i ->
      val a = alphaBytes[i].toInt() and 0xFF
      (a shl 24) or 0x00FFFFFF
    }
    val smallMask = Bitmap.createBitmap(outPixels, workW, workH, Bitmap.Config.ARGB_8888)
    val fullMask = Bitmap.createScaledBitmap(smallMask, source.width, source.height, true)
    if (fullMask !== smallMask) smallMask.recycle()
    return WallpaperStorage.ensureMutableArgb(fullMask)
  }

  override fun onCleared() {
    clearUndoStack()
    super.onCleared()
  }
}
