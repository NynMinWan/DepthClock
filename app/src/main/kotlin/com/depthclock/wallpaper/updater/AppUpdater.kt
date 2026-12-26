package com.depthclock.wallpaper.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.depthclock.wallpaper.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Checks the app's own public GitHub repository Releases API for newer APKs,
 * downloads with live progress + SHA-256 verification (when provided by GitHub),
 * and hands off cleanly to Android's system Package Installer.
 */
object AppUpdater {
  const val GITHUB_OWNER = "NynMinWan"
  const val GITHUB_REPO = "DepthClock"
  private const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

  private const val PREFS_NAME = "depth_clock_updater"
  private const val KEY_LAST_CHECK_MS = "last_auto_check_ms"
  private const val AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L // 6 hours

  private val json = Json { ignoreUnknownKeys = true }

  sealed class CheckResult {
    data class UpdateAvailable(val info: UpdateInfo) : CheckResult()
    data class UpToDate(val currentVersion: String) : CheckResult()
    data class Error(val message: String) : CheckResult()
  }

  fun shouldRunAutoCheck(context: Context): Boolean {
    val last = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getLong(KEY_LAST_CHECK_MS, 0L)
    return System.currentTimeMillis() - last >= AUTO_CHECK_INTERVAL_MS
  }

  private fun markChecked(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putLong(KEY_LAST_CHECK_MS, System.currentTimeMillis())
      .apply()
  }

  suspend fun checkForUpdate(
    context: Context,
    currentVersion: String = BuildConfig.VERSION_NAME,
  ): CheckResult = withContext(Dispatchers.IO) {
    var conn: HttpURLConnection? = null
    try {
      conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 10_000
        readTimeout = 15_000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "DepthClock/$currentVersion (Android)")
      }
      val code = conn.responseCode
      if (code == 404) {
        markChecked(context)
        return@withContext CheckResult.UpToDate(currentVersion)
      }
      if (code !in 200..299) {
        return@withContext CheckResult.Error("Không kiểm tra được bản mới (HTTP $code).")
      }
      val body = conn.inputStream.bufferedReader().use { it.readText() }
      val release = json.decodeFromString<GitHubRelease>(body)
      markChecked(context)

      if (release.draft || release.prerelease || release.tagName.isBlank()) {
        return@withContext CheckResult.UpToDate(currentVersion)
      }
      if (!UpdaterUtils.isNewerVersion(release.tagName, currentVersion)) {
        return@withContext CheckResult.UpToDate(currentVersion)
      }
      val asset = UpdaterUtils.selectBestApkAsset(release.assets)
        ?: return@withContext CheckResult.Error("Phát hiện bản ${release.tagName} nhưng chưa có file APK đính kèm.")

      CheckResult.UpdateAvailable(
        UpdateInfo(
          versionName = release.tagName.removePrefix("v").removePrefix("V"),
          title = release.name.ifBlank { "Phiên bản ${release.tagName}" },
          releaseNotes = release.body.trim(),
          downloadUrl = asset.browserDownloadUrl,
          apkFileName = asset.name,
          apkSizeBytes = asset.size,
          expectedSha256 = UpdaterUtils.extractSha256(asset.digest),
          htmlUrl = release.htmlUrl,
        ),
      )
    } catch (e: Exception) {
      CheckResult.Error("Không thể kết nối GitHub để kiểm tra cập nhật.")
    } finally {
      conn?.disconnect()
    }
  }

  suspend fun downloadApk(
    context: Context,
    info: UpdateInfo,
    onProgress: (Float) -> Unit,
  ): Result<File> = withContext(Dispatchers.IO) {
    val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
    // Clean up older cached APKs
    updatesDir.listFiles()?.forEach { it.delete() }
    val safeName = info.apkFileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val targetFile = File(updatesDir, safeName)
    val tmpFile = File(updatesDir, "$safeName.part")

    var conn: HttpURLConnection? = null
    try {
      conn = openFollowingRedirects(info.downloadUrl)
      val code = conn.responseCode
      if (code !in 200..299) {
        return@withContext Result.failure(IllegalStateException("Tải xuống thất bại (HTTP $code)."))
      }
      val totalBytes = if (conn.contentLengthLong > 0L) conn.contentLengthLong else info.apkSizeBytes
      var downloaded = 0L

      conn.inputStream.use { input ->
        FileOutputStream(tmpFile).use { output ->
          val buffer = ByteArray(16 * 1024)
          while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            output.write(buffer, 0, read)
            downloaded += read
            if (totalBytes > 0L) {
              onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
            }
          }
          output.flush()
        }
      }

      if (tmpFile.length() < 100_000L || !hasZipMagic(tmpFile)) {
        tmpFile.delete()
        return@withContext Result.failure(IllegalStateException("File APK tải về không hợp lệ."))
      }

      if (info.expectedSha256 != null) {
        val actual = sha256OfFile(tmpFile)
        if (!actual.equals(info.expectedSha256, ignoreCase = true)) {
          tmpFile.delete()
          return@withContext Result.failure(IllegalStateException("Kiểm tra toàn vẹn SHA-256 không khớp. Đã hủy cài đặt."))
        }
      }

      if (!tmpFile.renameTo(targetFile)) {
        tmpFile.copyTo(targetFile, overwrite = true)
        tmpFile.delete()
      }
      onProgress(1f)
      Result.success(targetFile)
    } catch (e: Exception) {
      tmpFile.delete()
      Result.failure(IllegalStateException(e.message ?: "Lỗi tải bản cập nhật."))
    } finally {
      conn?.disconnect()
    }
  }

  fun canInstallUnknownApps(context: Context): Boolean {
    return context.packageManager.canRequestPackageInstalls()
  }

  fun openUnknownAppsPermissionSettings(context: Context) {
    val intent = Intent(
      Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
      Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
  }

  fun launchApkInstaller(context: Context, apkFile: File) {
    val uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      apkFile,
    )
    val installIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, "application/vnd.android.package-archive")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(installIntent)
  }

  private fun openFollowingRedirects(urlStr: String, maxHops: Int = 5): HttpURLConnection {
    var currentUrl = urlStr
    repeat(maxHops) {
      val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("Accept", "application/octet-stream")
        setRequestProperty("User-Agent", "DepthClock/${BuildConfig.VERSION_NAME} (Android)")
      }
      val code = conn.responseCode
      if (code in 301..308) {
        val next = conn.getHeaderField("Location")
        conn.disconnect()
        if (next.isNullOrBlank() || !next.startsWith("https://")) {
          throw IllegalStateException("Đường dẫn chuyển hướng không an toàn.")
        }
        currentUrl = next
      } else {
        return conn
      }
    }
    throw IllegalStateException("Quá nhiều lần chuyển hướng khi tải APK.")
  }

  private fun hasZipMagic(file: File): Boolean {
    FileInputStream(file).use { input ->
      val header = ByteArray(4)
      if (input.read(header) < 4) return false
      return header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
    }
  }

  private fun sha256OfFile(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { input ->
      val buf = ByteArray(16 * 1024)
      while (true) {
        val read = input.read(buf)
        if (read == -1) break
        md.update(buf, 0, read)
      }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
  }
}
