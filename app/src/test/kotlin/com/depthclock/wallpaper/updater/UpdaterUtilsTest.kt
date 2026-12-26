package com.depthclock.wallpaper.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterUtilsTest {

  @Test
  fun comparesSemanticVersionsProperly() {
    assertTrue(UpdaterUtils.isNewerVersion("v1.1.1", "1.1.0"))
    assertTrue(UpdaterUtils.isNewerVersion("v1.10.0", "1.2.0"))
    assertTrue(UpdaterUtils.isNewerVersion("2.0", "1.9.9"))
    assertFalse(UpdaterUtils.isNewerVersion("v1.1.0", "1.1.0"))
    assertFalse(UpdaterUtils.isNewerVersion("v1.0.9", "1.1.0"))
    assertFalse(UpdaterUtils.isNewerVersion("", "1.1.0"))
  }

  @Test
  fun selectsBestHttpsApkAsset() {
    val assets = listOf(
      GitHubAsset(name = "notes.txt", size = 123, browserDownloadUrl = "https://example.com/notes.txt"),
      GitHubAsset(name = "DepthClock-v1.2.0-insecure.apk", size = 1000, browserDownloadUrl = "http://example.com/bad.apk"),
      GitHubAsset(name = "DepthClock-v1.2.0-release.apk", size = 20_000_000, browserDownloadUrl = "https://github.com/a/b/releases/download/v1.2.0/DepthClock-v1.2.0-release.apk"),
    )
    val picked = UpdaterUtils.selectBestApkAsset(assets)
    assertEquals("DepthClock-v1.2.0-release.apk", picked?.name)
  }

  @Test
  fun extractsSha256DigestCleanly() {
    val hex = "a".repeat(64)
    assertEquals(hex, UpdaterUtils.extractSha256("sha256:$hex"))
    assertEquals(hex, UpdaterUtils.extractSha256("SHA256:${hex.uppercase()}"))
    assertNull(UpdaterUtils.extractSha256("md5:1234"))
    assertNull(UpdaterUtils.extractSha256(null))
  }

  @Test
  fun parsesMarkdownReleaseNotesWithoutRawSymbols() {
    val md = """
      ## DepthClock v1.8.1
      - **Sửa lỗi**: hiển thị sạch sẽ `DepthClock`
        - Chi tiết **nhấn mạnh**
    """.trimIndent()
    val lines = ReleaseNotesFormatter.parse(md)
    assertEquals(3, lines.size)
    assertTrue(lines[0].isHeading)
    assertEquals("DepthClock v1.8.1", lines[0].spans.joinToString("") { it.text })
    assertEquals("• ", lines[1].bulletPrefix)
    val joined = lines[1].spans.joinToString("") { it.text }
    assertFalse("Should not contain raw **", joined.contains("**"))
    assertFalse("Should not contain raw backtick", joined.contains("`"))
    assertTrue("Should mark Sửa lỗi bold", lines[1].spans.any { it.isBold && it.text == "Sửa lỗi" })
    assertTrue("Should mark DepthClock code", lines[1].spans.any { it.isCode && it.text == "DepthClock" })
    assertEquals("◦ ", lines[2].bulletPrefix)
    assertEquals(1, lines[2].indentLevel)
  }
}
