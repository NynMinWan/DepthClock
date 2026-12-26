package com.depthclock.wallpaper.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import com.depthclock.wallpaper.model.ClockConfig
import com.depthclock.wallpaper.model.WallpaperPreset
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/**
 * Local-only persistence for the active wallpaper background, foreground mask,
 * clock configuration, and user presets.
 */
object WallpaperStorage {
  const val PREFS_NAME = "depth_clock_prefs"
  const val KEY_CONFIG_JSON = "active_config_json"
  const val KEY_VERSION_STAMP = "active_version_stamp"
  const val KEY_PRESETS_JSON = "saved_presets_json"
  const val ACTION_RELOAD_WALLPAPER = "com.depthclock.wallpaper.ACTION_RELOAD_WALLPAPER"

  private const val ACTIVE_BG_FILE = "active_bg.jpg"
  private const val ACTIVE_MASK_FILE = "active_mask.png"
  private const val CUSTOM_FONT_FILE = "custom_clock_font.ttf"
  private const val PRESETS_DIR = "presets"
  private const val KEY_ACTIVE_PRESET_ID = "active_preset_id"
  private const val KEY_HAS_SET_WALLPAPER = "has_set_wallpaper_once"
  private const val KEY_AUTO_RANDOM_ENABLED = "auto_random_enabled"
  private const val KEY_AUTO_RANDOM_INTERVAL_MIN = "auto_random_interval_min"
  private const val KEY_LAST_RANDOM_SWITCH_MS = "last_random_switch_ms"
  const val ACTION_CYCLE_PRESET = "com.depthclock.wallpaper.ACTION_CYCLE_PRESET"

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  fun loadConfig(context: Context): ClockConfig {
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getString(KEY_CONFIG_JSON, null) ?: return ClockConfig()
    return runCatching { json.decodeFromString<ClockConfig>(raw) }.getOrDefault(ClockConfig())
  }

  fun saveConfig(context: Context, config: ClockConfig, notifyWallpaper: Boolean = true) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit()
      .putString(KEY_CONFIG_JSON, json.encodeToString(config))
      .putLong(KEY_VERSION_STAMP, System.currentTimeMillis())
      .apply()
    if (notifyWallpaper) broadcastReload(context)
  }

  fun saveActiveLayers(
    context: Context,
    background: Bitmap,
    mask: Bitmap,
    config: ClockConfig,
    notifyWallpaper: Boolean = true,
  ) {
    val bgFile = File(context.filesDir, ACTIVE_BG_FILE)
    val maskFile = File(context.filesDir, ACTIVE_MASK_FILE)
    writeJpeg(background, bgFile, 92)
    writePng(mask, maskFile)
    saveConfig(context, config, notifyWallpaper = notifyWallpaper)
  }

  fun loadActiveLayers(context: Context): Pair<Bitmap, Bitmap> {
    val bgFile = File(context.filesDir, ACTIVE_BG_FILE)
    val maskFile = File(context.filesDir, ACTIVE_MASK_FILE)
    if (bgFile.exists() && maskFile.exists()) {
      val bg = BitmapFactory.decodeFile(bgFile.absolutePath)
      val mask = BitmapFactory.decodeFile(maskFile.absolutePath)
      if (bg != null && mask != null) {
        return ensureMutableArgb(bg) to ensureMutableArgb(mask)
      }
    }
    val sample = SampleSceneGenerator.create(1080, 2340)
    saveActiveLayers(context, sample.background, sample.foregroundMask, loadConfig(context), notifyWallpaper = false)
    return sample.background to sample.foregroundMask
  }

  fun customFontFile(context: Context): File = File(context.filesDir, CUSTOM_FONT_FILE)

  fun importCustomFontFromUri(context: Context, uri: Uri): Pair<String, Long> {
    val target = customFontFile(context)
    val tmp = File(context.filesDir, "$CUSTOM_FONT_FILE.tmp")
    context.contentResolver.openInputStream(uri)?.use { input ->
      FileOutputStream(tmp).use { output -> input.copyTo(output) }
    } ?: throw IllegalStateException("Không mở được file font đã chọn.")

    if (tmp.length() < 1024L || tmp.length() > 15L * 1024L * 1024L) {
      tmp.delete()
      throw IllegalStateException("File font không hợp lệ (quá nhỏ hoặc > 15 MB).")
    }

    // Verify font is actually loadable by Android before replacing existing font
    val valid = runCatching {
      android.graphics.Typeface.createFromFile(tmp) != null
    }.getOrDefault(false)
    if (!valid) {
      tmp.delete()
      throw IllegalStateException("Android không đọc được định dạng font này (.ttf/.otf).")
    }

    if (!tmp.renameTo(target)) {
      tmp.copyTo(target, overwrite = true)
      tmp.delete()
    }

    val displayName = runCatching {
      context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
      }
    }.getOrNull()?.substringBeforeLast(".")?.take(22).orEmpty().ifBlank { "Font riêng" }

    return displayName to System.currentTimeMillis()
  }

  fun broadcastReload(context: Context) {
    val intent = Intent(ACTION_RELOAD_WALLPAPER).setPackage(context.packageName)
    context.sendBroadcast(intent)
  }

  fun loadPresets(context: Context): List<WallpaperPreset> {
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getString(KEY_PRESETS_JSON, null) ?: return emptyList()
    return runCatching { json.decodeFromString<List<WallpaperPreset>>(raw) }.getOrDefault(emptyList())
  }

  fun savePreset(
    context: Context,
    name: String,
    background: Bitmap,
    mask: Bitmap,
    thumbnail: Bitmap,
    config: ClockConfig,
  ): WallpaperPreset {
    val dir = File(context.filesDir, PRESETS_DIR).apply { mkdirs() }
    val id = UUID.randomUUID().toString().take(8)
    val bgFile = File(dir, "${id}_bg.jpg")
    val maskFile = File(dir, "${id}_mask.png")
    val thumbFile = File(dir, "${id}_thumb.jpg")
    writeJpeg(background, bgFile, 90)
    writePng(mask, maskFile)
    writeJpeg(thumbnail, thumbFile, 84)

    val preset = WallpaperPreset(
      id = id,
      name = name.ifBlank { "Mẫu mới" },
      config = config,
      bgFileName = bgFile.name,
      maskFileName = maskFile.name,
      thumbFileName = thumbFile.name,
      createdAtMillis = System.currentTimeMillis(),
    )
    val updated = listOf(preset) + loadPresets(context)
    persistPresets(context, updated)
    return preset
  }

  fun loadPresetBitmaps(context: Context, preset: WallpaperPreset): Pair<Bitmap, Bitmap>? {
    val dir = File(context.filesDir, PRESETS_DIR)
    val bgFile = File(dir, preset.bgFileName)
    val maskFile = File(dir, preset.maskFileName)
    if (!bgFile.exists() || !maskFile.exists()) return null
    val bg = BitmapFactory.decodeFile(bgFile.absolutePath) ?: return null
    val mask = BitmapFactory.decodeFile(maskFile.absolutePath) ?: return null
    return ensureMutableArgb(bg) to ensureMutableArgb(mask)
  }

  fun presetThumbnailFile(context: Context, preset: WallpaperPreset): File {
    return File(File(context.filesDir, PRESETS_DIR), preset.thumbFileName)
  }

  fun markWallpaperSetOnce(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putBoolean(KEY_HAS_SET_WALLPAPER, true)
      .apply()
  }

  fun hasSetWallpaperOnce(context: Context): Boolean {
    return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getBoolean(KEY_HAS_SET_WALLPAPER, false)
  }

  fun getActivePresetId(context: Context): String? {
    return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getString(KEY_ACTIVE_PRESET_ID, null)
  }

  fun setActivePresetId(context: Context, id: String?) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_ACTIVE_PRESET_ID, id)
      .apply()
  }

  fun isAutoRandomEnabled(context: Context): Boolean {
    return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getBoolean(KEY_AUTO_RANDOM_ENABLED, false)
  }

  fun setAutoRandomEnabled(context: Context, enabled: Boolean) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putBoolean(KEY_AUTO_RANDOM_ENABLED, enabled)
      .apply()
  }

  /** Interval in minutes. 0 means switch on every screen wake (throttled >= 30s). */
  fun getAutoRandomIntervalMinutes(context: Context): Int {
    return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getInt(KEY_AUTO_RANDOM_INTERVAL_MIN, 60)
  }

  fun setAutoRandomIntervalMinutes(context: Context, minutes: Int) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putInt(KEY_AUTO_RANDOM_INTERVAL_MIN, minutes)
      .apply()
  }

  fun getLastRandomSwitchMs(context: Context): Long {
    return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getLong(KEY_LAST_RANDOM_SWITCH_MS, 0L)
  }

  private fun markRandomSwitched(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putLong(KEY_LAST_RANDOM_SWITCH_MS, System.currentTimeMillis())
      .apply()
  }

  /** Pure index picker for sequential or non-repeating random preset selection. */
  fun pickNextPresetIndex(
    size: Int,
    currentIndex: Int,
    randomMode: Boolean,
    randomInt: (Int) -> Int = { kotlin.random.Random.nextInt(it) },
  ): Int {
    if (size <= 0) return -1
    if (size == 1) return 0
    if (!randomMode) return (currentIndex + 1).coerceIn(0, size - 1).let { if (currentIndex + 1 >= size) 0 else it }
    val validCurrent = if (currentIndex in 0 until size) currentIndex else -1
    if (validCurrent == -1) return randomInt(size)
    // Pick uniformly from (size - 1) alternatives so it never repeats the exact same wallpaper twice in a row
    val pick = randomInt(size - 1)
    return if (pick >= validCurrent) pick + 1 else pick
  }

  fun maybeAutoRandomizePreset(context: Context): WallpaperPreset? {
    if (!isAutoRandomEnabled(context)) return null
    val presets = loadPresets(context)
    if (presets.size < 2) return null
    val intervalMin = getAutoRandomIntervalMinutes(context)
    val requiredMs = if (intervalMin <= 0) 30_000L else intervalMin * 60_000L
    val elapsed = System.currentTimeMillis() - getLastRandomSwitchMs(context)
    if (elapsed < requiredMs) return null
    return switchToRandomPreset(context)
  }

  fun switchToRandomPreset(context: Context): WallpaperPreset? {
    val presets = loadPresets(context)
    if (presets.isEmpty()) return null
    val currentId = getActivePresetId(context)
    val currentIndex = presets.indexOfFirst { it.id == currentId }
    val nextIdx = pickNextPresetIndex(presets.size, currentIndex, randomMode = true)
    val next = presets[nextIdx]
    val (bg, mask) = loadPresetBitmaps(context, next) ?: return null
    saveActiveLayers(context, bg, mask, next.config, notifyWallpaper = true)
    setActivePresetId(context, next.id)
    markRandomSwitched(context)
    bg.recycle()
    mask.recycle()
    return next
  }

  /**
   * Instantly swaps active wallpaper layers to the next saved preset (or random when enabled)
   * and notifies DepthWallpaperService without opening the app.
   */
  fun cycleToNextPreset(context: Context): WallpaperPreset? {
    val presets = loadPresets(context)
    if (presets.isEmpty()) return null
    val currentId = getActivePresetId(context)
    val currentIndex = presets.indexOfFirst { it.id == currentId }
    val nextIdx = pickNextPresetIndex(presets.size, currentIndex, randomMode = isAutoRandomEnabled(context))
    val next = presets[nextIdx]
    val (bg, mask) = loadPresetBitmaps(context, next) ?: return null
    saveActiveLayers(context, bg, mask, next.config, notifyWallpaper = true)
    setActivePresetId(context, next.id)
    markRandomSwitched(context)
    bg.recycle()
    mask.recycle()
    return next
  }

  fun deletePreset(context: Context, presetId: String) {
    val dir = File(context.filesDir, PRESETS_DIR)
    val existing = loadPresets(context)
    val target = existing.firstOrNull { it.id == presetId }
    if (target != null) {
      File(dir, target.bgFileName).delete()
      File(dir, target.maskFileName).delete()
      File(dir, target.thumbFileName).delete()
    }
    persistPresets(context, existing.filterNot { it.id == presetId })
  }

  private fun persistPresets(context: Context, list: List<WallpaperPreset>) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_PRESETS_JSON, json.encodeToString(list))
      .apply()
  }

  /**
   * Decodes a user-selected image with EXIF orientation applied and center-crops
   * it to the phone's target portrait resolution (default 1080×2340 for Galaxy A35).
   */
  fun decodeAndCropFromUri(
    context: Context,
    uri: Uri,
    targetWidth: Int = 1080,
    targetHeight: Int = 2340,
  ): Bitmap {
    val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val source = ImageDecoder.createSource(context.contentResolver, uri)
      ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.isMutableRequired = true
        val srcW = info.size.width
        val srcH = info.size.height
        if (srcW > 0 && srcH > 0) {
          val maxW = targetWidth * 2
          val maxH = targetHeight * 2
          if (srcW > maxW || srcH > maxH) {
            val scale = max(maxW.toFloat() / srcW, maxH.toFloat() / srcH).coerceAtMost(1f)
            decoder.setTargetSize(
              (srcW * scale).toInt().coerceAtLeast(1),
              (srcH * scale).toInt().coerceAtLeast(1),
            )
          }
        }
      }
    } else {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      val openedBounds = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
        true
      } ?: false
      if (!openedBounds || bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        throw IllegalStateException("Không mở được ảnh đã chọn.")
      }

      var sampleSize = 1
      while (
        bounds.outWidth / sampleSize > targetWidth * 2 &&
        bounds.outHeight / sampleSize > targetHeight * 2
      ) {
        sampleSize *= 2
      }

      val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
      } ?: throw IllegalStateException("Không đọc được dữ liệu ảnh.")

      val rotation = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
          when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
          }
        } ?: 0f
      }.getOrDefault(0f)

      if (rotation != 0f) {
        val matrix = Matrix().apply { postRotate(rotation) }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated !== raw) raw.recycle()
        rotated
      } else {
        raw
      }
    }

    val cropped = centerCropBitmap(decoded, targetWidth, targetHeight)
    if (cropped !== decoded) decoded.recycle()
    return cropped
  }

  fun centerCropBitmap(src: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
    val scale = max(
      targetWidth.toFloat() / src.width.toFloat(),
      targetHeight.toFloat() / src.height.toFloat(),
    )
    val scaledW = src.width * scale
    val scaledH = src.height * scale
    val dx = (targetWidth - scaledW) * 0.5f
    val dy = (targetHeight - scaledH) * 0.5f

    val out = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val matrix = Matrix().apply {
      postScale(scale, scale)
      postTranslate(dx, dy)
    }
    canvas.drawBitmap(src, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    return out
  }

  /**
   * Pre-composites the foreground cutout bitmap (background masked by alpha mask)
   * so the Live Wallpaper renders smoothly with a single drawBitmap call.
   */
  fun buildForegroundCutout(background: Bitmap, mask: Bitmap, invertMask: Boolean = false): Bitmap {
    val w = background.width
    val h = background.height
    val scaledMask = if (mask.width != w || mask.height != h) {
      Bitmap.createScaledBitmap(mask, w, h, true)
    } else {
      mask
    }
    val finalMask = if (invertMask) {
      val pixels = IntArray(w * h)
      scaledMask.getPixels(pixels, 0, w, 0, 0, w, h)
      for (i in pixels.indices) {
        val a = 255 - ((pixels[i] ushr 24) and 0xFF)
        pixels[i] = (a shl 24) or 0x00FFFFFF
      }
      Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    } else {
      scaledMask
    }

    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawBitmap(background, 0f, 0f, null)
    val xferPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    canvas.drawBitmap(finalMask, 0f, 0f, xferPaint)
    if (finalMask !== scaledMask) finalMask.recycle()
    if (scaledMask !== mask) scaledMask.recycle()
    return out
  }

  /** Creates a soft low-res copy of the background for realistic frosted glass refraction inside digits. */
  fun buildFrostedBackdrop(background: Bitmap): Bitmap {
    val downW = max(32, min(144, background.width / 8))
    val downH = max(64, min(312, background.height / 8))
    val small = Bitmap.createScaledBitmap(background, downW, downH, true)
    return Bitmap.createScaledBitmap(small, background.width, background.height, true).also {
      if (small !== it) small.recycle()
    }
  }

  fun ensureMutableArgb(src: Bitmap): Bitmap {
    return if (src.config == Bitmap.Config.ARGB_8888 && src.isMutable) src
    else src.copy(Bitmap.Config.ARGB_8888, true)
  }

  private fun writeJpeg(bitmap: Bitmap, file: File, quality: Int) {
    val tmp = File(file.parentFile, "${file.name}.tmp")
    FileOutputStream(tmp).use { out ->
      bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
    }
    if (!tmp.renameTo(file)) {
      tmp.copyTo(file, overwrite = true)
      tmp.delete()
    }
  }

  private fun writePng(bitmap: Bitmap, file: File) {
    val tmp = File(file.parentFile, "${file.name}.tmp")
    FileOutputStream(tmp).use { out ->
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    if (!tmp.renameTo(file)) {
      tmp.copyTo(file, overwrite = true)
      tmp.delete()
    }
  }
}
