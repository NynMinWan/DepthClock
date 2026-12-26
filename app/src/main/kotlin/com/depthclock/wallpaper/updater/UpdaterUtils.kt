package com.depthclock.wallpaper.updater

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GitHubRelease(
  @SerialName("tag_name") val tagName: String = "",
  val name: String = "",
  val body: String = "",
  @SerialName("html_url") val htmlUrl: String = "",
  val draft: Boolean = false,
  val prerelease: Boolean = false,
  val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
data class GitHubAsset(
  val name: String = "",
  val size: Long = 0L,
  @SerialName("browser_download_url") val browserDownloadUrl: String = "",
  val digest: String? = null,
)

data class UpdateInfo(
  val versionName: String,
  val title: String,
  val releaseNotes: String,
  val downloadUrl: String,
  val apkFileName: String,
  val apkSizeBytes: Long,
  val expectedSha256: String?,
  val htmlUrl: String,
)

object UpdaterUtils {
  /**
   * Compares semantic versions like "v1.2.0" vs "1.1.9" or "1.10.0" vs "1.2.0".
   * Returns true strictly when [remoteTag] is newer than [currentVersion].
   */
  fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
    val remoteParts = parseVersionParts(remoteTag)
    val currentParts = parseVersionParts(currentVersion)
    if (remoteParts.isEmpty()) return false
    val maxLen = maxOf(remoteParts.size, currentParts.size)
    for (i in 0 until maxLen) {
      val r = remoteParts.getOrElse(i) { 0 }
      val c = currentParts.getOrElse(i) { 0 }
      if (r != c) return r > c
    }
    return false
  }

  fun parseVersionParts(raw: String): List<Int> {
    val cleaned = raw.trim()
      .removePrefix("v")
      .removePrefix("V")
      .substringBefore("-")
      .substringBefore("+")
    if (cleaned.isEmpty()) return emptyList()
    return cleaned.split(".")
      .mapNotNull { it.trim().toIntOrNull() }
  }

  fun selectBestApkAsset(assets: List<GitHubAsset>): GitHubAsset? {
    val apks = assets.filter {
      it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.startsWith("https://")
    }
    return apks.firstOrNull { it.name.contains("release", ignoreCase = true) }
      ?: apks.firstOrNull { it.name.contains("arm64", ignoreCase = true) }
      ?: apks.firstOrNull()
  }

  fun extractSha256(digest: String?): String? {
    if (digest.isNullOrBlank()) return null
    val trimmed = digest.trim()
    return if (trimmed.startsWith("sha256:", ignoreCase = true)) {
      trimmed.substringAfter(":").lowercase().takeIf { it.length == 64 }
    } else {
      trimmed.lowercase().takeIf { it.length == 64 }
    }
  }

  fun formatMegabytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return String.format("%.1f MB", mb)
  }
}
