package com.depthclock.wallpaper.updater

data class NoteSpan(
  val text: String,
  val isBold: Boolean = false,
  val isCode: Boolean = false,
)

data class NoteLine(
  val isHeading: Boolean = false,
  val indentLevel: Int = 0,
  val bulletPrefix: String = "",
  val spans: List<NoteSpan> = emptyList(),
)

/**
 * Minimal Markdown parser for GitHub Release notes so the in-app update dialog
 * displays real bold headings, bullets, and tinted inline code instead of raw ## / ** / `.
 */
object ReleaseNotesFormatter {

  fun parse(markdown: String): List<NoteLine> {
    if (markdown.isBlank()) return emptyList()
    val result = mutableListOf<NoteLine>()
    for (rawLine in markdown.replace("\r\n", "\n").split("\n")) {
      val trimmedEnd = rawLine.trimEnd()
      if (trimmedEnd.isBlank()) continue

      val leadingSpaces = trimmedEnd.takeWhile { it == ' ' }.length
      val trimmed = trimmedEnd.trimStart()

      when {
        trimmed.startsWith("#") -> {
          val headingText = trimmed.trimStart('#').trim()
          if (headingText.isNotEmpty()) {
            result.add(
              NoteLine(
                isHeading = true,
                spans = parseInline(headingText, defaultBold = true),
              ),
            )
          }
        }
        trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
          val indent = if (leadingSpaces >= 2) 1 else 0
          val bullet = if (indent == 0) "• " else "◦ "
          result.add(
            NoteLine(
              indentLevel = indent,
              bulletPrefix = bullet,
              spans = parseInline(trimmed.substring(2).trim()),
            ),
          )
        }
        trimmed.startsWith("> ") -> {
          result.add(
            NoteLine(
              indentLevel = 1,
              spans = parseInline(trimmed.substring(2).trim()),
            ),
          )
        }
        else -> {
          result.add(NoteLine(spans = parseInline(trimmed)))
        }
      }
    }
    return result
  }

  private fun parseInline(text: String, defaultBold: Boolean = false): List<NoteSpan> {
    val spans = mutableListOf<NoteSpan>()
    val regex = Regex("""(\*\*(.+?)\*\*|`([^`]+)`)""")
    var cursor = 0
    for (match in regex.findAll(text)) {
      if (match.range.first > cursor) {
        spans.add(NoteSpan(text.substring(cursor, match.range.first), isBold = defaultBold))
      }
      val boldContent = match.groups[2]?.value
      val codeContent = match.groups[3]?.value
      when {
        boldContent != null -> spans.add(NoteSpan(boldContent, isBold = true))
        codeContent != null -> spans.add(NoteSpan(codeContent, isBold = defaultBold, isCode = true))
      }
      cursor = match.range.last + 1
    }
    if (cursor < text.length) {
      spans.add(NoteSpan(text.substring(cursor), isBold = defaultBold))
    }
    return spans
  }
}
