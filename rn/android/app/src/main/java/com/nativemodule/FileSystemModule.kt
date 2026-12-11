package com.nativemodule

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.facebook.react.bridge.ActivityEventListener
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.BaseActivityEventListener
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReadableMap
import com.facebook.react.bridge.WritableMap
import com.facebook.react.module.annotations.ReactModule
import java.io.File
import java.util.concurrent.Executors

@ReactModule(name = NativeFileSystemSpec.NAME)
class FileSystemModule(reactContext: ReactApplicationContext) : NativeFileSystemSpec(reactContext) {

  private class PickedSource(val name: String, val mime: String, val uri: Uri)

  private val executor = Executors.newSingleThreadExecutor()
  private var pendingPromise: Promise? = null
  private var pendingCount: Double? = null
  private var pendingExtension: List<String> = emptyList()

  private val activityEventListener: ActivityEventListener =
    object : BaseActivityEventListener() {
      override fun onActivityResult(
        activity: Activity,
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
      ) {
        if (requestCode != REQUEST_CODE) return
        handleResult(resultCode, data)
      }
    }

  init {
    reactContext.addActivityEventListener(activityEventListener)
  }

  override fun invalidate() {
    reactApplicationContext.removeActivityEventListener(activityEventListener)
    executor.shutdown()
    super.invalidate()
  }

  override fun chooseNativeFile(options: ReadableMap, promise: Promise) {
    val activity = reactApplicationContext.currentActivity
    if (activity == null) {
      rejectWith(promise, FilePickerRules.ERR_UNAVAILABLE)
      return
    }

    val extension = readExtensions(options)
    val count = if (options.hasKey("count") && !options.isNull("count")) options.getDouble("count") else null

    synchronized(this) {
      if (pendingPromise != null) {
        rejectWith(promise, FilePickerRules.ERR_UNAVAILABLE)
        return
      }
      pendingPromise = promise
      pendingCount = count
      pendingExtension = extension
    }

    val intent =
      Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = if (FilePickerRules.isPdfOnly(extension)) "application/pdf" else "*/*"
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (FilePickerRules.normalizeCount(count) > 1) {
          putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
      }

    try {
      activity.startActivityForResult(intent, REQUEST_CODE)
    } catch (e: Exception) {
      takePending()?.let { rejectWith(it, FilePickerRules.ERR_UNAVAILABLE) }
    }
  }

  private fun readExtensions(options: ReadableMap): List<String> {
    if (!options.hasKey("extension") || options.isNull("extension")) return emptyList()
    val array = options.getArray("extension") ?: return emptyList()
    val out = ArrayList<String>(array.size())
    for (i in 0 until array.size()) {
      array.getString(i)?.let { out.add(it) }
    }
    return out
  }

  @Synchronized
  private fun takePending(): Promise? {
    val promise = pendingPromise
    pendingPromise = null
    return promise
  }

  private fun handleResult(resultCode: Int, data: Intent?) {
    val count = pendingCount
    val extension = pendingExtension
    val promise = takePending() ?: return

    if (resultCode != Activity.RESULT_OK || data == null) {
      rejectWith(promise, FilePickerRules.ERR_CANCELED)
      return
    }

    try {
      executor.execute {
        try {
          resolveFiles(promise, data, count, extension)
        } catch (e: Exception) {
          rejectWith(promise, FilePickerRules.ERR_COPY_FAILED)
        }
      }
    } catch (e: Exception) {
      rejectWith(promise, FilePickerRules.ERR_COPY_FAILED)
    }
  }

  private fun resolveFiles(promise: Promise, data: Intent, count: Double?, extension: List<String>) {
    val limit = FilePickerRules.normalizeCount(count)
    val allowed = FilePickerRules.normalizeExtensions(extension)
    val matched = collectSources(data).filter { FilePickerRules.fileMatches(it.name, it.mime, allowed) }
    if (matched.isEmpty()) {
      rejectWith(promise, FilePickerRules.ERR_NO_MATCH)
      return
    }

    val cacheDir = File(reactApplicationContext.cacheDir, CACHE_DIR_NAME)
    if (!cacheDir.exists() && !cacheDir.mkdirs() && !cacheDir.exists()) {
      rejectWith(promise, FilePickerRules.ERR_COPY_FAILED)
      return
    }

    val stamp = System.currentTimeMillis()
    val saved = ArrayList<WritableMap>()
    var index = 0
    while (index < matched.size && saved.size < limit) {
      copyUri(cacheDir, matched[index], stamp, saved.size)?.let { saved.add(it) }
      index += 1
    }
    if (saved.isEmpty()) {
      rejectWith(promise, FilePickerRules.ERR_COPY_FAILED)
      return
    }

    val tempFiles = Arguments.createArray()
    val tempFilePaths = Arguments.createArray()
    for (file in saved) {
      tempFilePaths.pushString(file.getString("path"))
      tempFiles.pushMap(file)
    }
    val result = Arguments.createMap()
    result.putArray("tempFiles", tempFiles)
    result.putArray("tempFilePaths", tempFilePaths)
    result.putBoolean("truncated", matched.size > limit)
    promise.resolve(result)
  }

  private fun collectSources(data: Intent): List<PickedSource> {
    val resolver = reactApplicationContext.contentResolver
    val out = ArrayList<PickedSource>()
    val clip = data.clipData
    if (clip != null && clip.itemCount > 0) {
      for (i in 0 until clip.itemCount) {
        val uri = clip.getItemAt(i).uri ?: continue
        out.add(PickedSource(queryDisplayName(uri), resolver.getType(uri).orEmpty(), uri))
      }
      return out
    }
    data.data?.let { out.add(PickedSource(queryDisplayName(it), resolver.getType(it).orEmpty(), it)) }
    return out
  }

  private fun queryDisplayName(uri: Uri): String {
    try {
      reactApplicationContext.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx).orEmpty()
          }
        }
    } catch (e: Exception) {
      // Display name is optional; displayNameFor fills in when the provider query fails.
    }
    return ""
  }

  private fun copyUri(cacheDir: File, source: PickedSource, stamp: Long, index: Int): WritableMap? {
    val mime = FilePickerRules.resolveMime(source.name, source.mime)
    val shown = FilePickerRules.displayNameFor(source.name, mime)
    val dest = File(cacheDir, FilePickerRules.buildStoredName(stamp, index, shown, mime))
    return try {
      val input = reactApplicationContext.contentResolver.openInputStream(source.uri) ?: return null
      input.use { src -> dest.outputStream().use { out -> src.copyTo(out) } }
      Arguments.createMap().apply {
        putString("name", shown)
        putString("path", dest.absolutePath)
        putDouble("size", dest.length().toDouble())
        putString("mime", mime)
      }
    } catch (e: Exception) {
      if (dest.exists()) dest.delete()
      null
    }
  }

  private fun rejectWith(promise: Promise, errCode: Int) {
    promise.reject(errCode.toString(), MESSAGES[errCode] ?: "unknown error")
  }

  companion object {
    private const val REQUEST_CODE = 91021
    private const val CACHE_DIR_NAME = "ffp-file-picker"

    private val MESSAGES =
      mapOf(
        FilePickerRules.ERR_CANCELED to "canceled",
        FilePickerRules.ERR_UNAVAILABLE to "activity unavailable",
        FilePickerRules.ERR_COPY_FAILED to "failed to copy file",
        FilePickerRules.ERR_NO_MATCH to "no file matches the requested type",
      )
  }
}
