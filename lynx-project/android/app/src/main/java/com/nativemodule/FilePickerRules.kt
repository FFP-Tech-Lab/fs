package com.nativemodule

object FilePickerRules {
  const val ERR_CANCELED = 9010001
  const val ERR_UNAVAILABLE = 9010002
  const val ERR_COPY_FAILED = 9010003
  const val ERR_NO_MATCH = 9010004

  private const val ILLEGAL = "<>:\"/\\|?*"
  private const val MIME_PDF = "application/pdf"

  fun normalizeCount(count: Double?): Int {
    if (count == null || count.isNaN() || count < 1) return 1
    return if (count > Int.MAX_VALUE) Int.MAX_VALUE else count.toInt()
  }

  fun normalizeExtensions(extension: List<String>): List<String> =
    extension
      .map { it.trim().lowercase().removePrefix(".") }
      .filter { it.isNotEmpty() }

  fun isPdfOnly(extension: List<String>): Boolean {
    val allowed = normalizeExtensions(extension)
    return allowed.isNotEmpty() && allowed.all { it == "pdf" }
  }

  fun extensionOf(name: String): String {
    val dot = name.lastIndexOf('.')
    if (dot < 0 || dot == name.length - 1) return ""
    return name.substring(dot + 1).lowercase()
  }

  fun fileMatches(name: String, mime: String, allowed: List<String>): Boolean {
    if (allowed.isEmpty()) return true
    val ext = extensionOf(name)
    if (ext.isNotEmpty() && allowed.contains(ext)) return true
    return ext.isEmpty() && allowed.contains("pdf") && mime == MIME_PDF
  }

  fun sanitizeFileName(name: String): String =
    buildString {
      for (ch in name) {
        val isControl = ch.code <= 31 || ch.code == 127
        val isWhitespace = ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r' || ch == '\u000c' || ch == '\u000b'
        append(if (ILLEGAL.indexOf(ch) >= 0 || (isControl && !isWhitespace)) '_' else ch)
      }
    }

  fun displayNameFor(raw: String?, mime: String): String {
    val name = raw?.trim().orEmpty()
    if (name.isNotEmpty()) return name
    return if (mime == MIME_PDF) "附件.pdf" else "附件"
  }

  fun resolveMime(name: String, systemMime: String?): String {
    if (extensionOf(name) == "pdf") return MIME_PDF
    val mime = systemMime?.trim().orEmpty()
    return if (mime.isNotEmpty()) mime else "application/octet-stream"
  }

  fun buildStoredName(stamp: Long, index: Int, displayName: String, mime: String): String =
    "$stamp-$index-${sanitizeFileName(displayNameFor(displayName, mime))}"
}
