package com.nativemodule

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.lynx.jsbridge.LynxMethod
import com.lynx.jsbridge.LynxModule
import com.lynx.react.bridge.Callback
import com.lynx.react.bridge.JavaOnlyArray
import com.lynx.react.bridge.JavaOnlyMap
import com.lynx.react.bridge.ReadableMap
import java.io.File
import java.util.concurrent.Executors

/**
 * JS: `NativeModules.FileSystem.chooseNativeFile(options, (err, res) => {})`.
 * The callback receives `(null, ChooseNativeFileSuccess)` or `({ errCode, errMsg }, null)`.
 */
class FileSystemModule(context: Context) : LynxModule(context) {

  private class PickedSource(val name: String, val mime: String, val uri: Uri)

  private val mainHandler = Handler(Looper.getMainLooper())

  // Only touched on the main thread.
  private var launcher: ActivityResultLauncher<Intent>? = null

  @LynxMethod
  fun chooseNativeFile(options: ReadableMap?, callback: Callback) {
    val extension = readExtensions(options)
    val count = readCount(options)
    mainHandler.post { launchPicker(count, extension, callback) }
  }

  private fun launchPicker(count: Double?, extension: List<String>, callback: Callback) {
    val activity = findActivity()
    if (activity == null || activity.isFinishing || launcher != null) {
      fail(callback, FilePickerRules.ERR_UNAVAILABLE)
      return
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

    // Registered without a LifecycleOwner, so it must be unregistered manually once the result arrives.
    val registered =
      activity.activityResultRegistry.register(
        "$REGISTRY_KEY_PREFIX${System.identityHashCode(this)}",
        ActivityResultContracts.StartActivityForResult(),
      ) { result ->
        releaseLauncher()
        handleResult(result.resultCode, result.data, count, extension, callback)
      }
    launcher = registered

    try {
      registered.launch(intent)
    } catch (e: Exception) {
      releaseLauncher()
      fail(callback, FilePickerRules.ERR_UNAVAILABLE)
    }
  }

  private fun releaseLauncher() {
    launcher?.unregister()
    launcher = null
  }

  private fun findActivity(): ComponentActivity? {
    var ctx: Context? = mContext
    while (ctx is ContextWrapper) {
      if (ctx is ComponentActivity) return ctx
      ctx = ctx.baseContext
    }
    return null
  }

  private fun readCount(options: ReadableMap?): Double? {
    if (options == null || !options.hasKey("count") || options.isNull("count")) return null
    return options.getDouble("count")
  }

  private fun readExtensions(options: ReadableMap?): List<String> {
    if (options == null || !options.hasKey("extension") || options.isNull("extension")) return emptyList()
    val array = options.getArray("extension") ?: return emptyList()
    val out = ArrayList<String>(array.size())
    for (i in 0 until array.size()) {
      array.getString(i)?.let { out.add(it) }
    }
    return out
  }

  private fun handleResult(
    resultCode: Int,
    data: Intent?,
    count: Double?,
    extension: List<String>,
    callback: Callback,
  ) {
    if (resultCode != Activity.RESULT_OK || data == null) {
      fail(callback, FilePickerRules.ERR_CANCELED)
      return
    }

    try {
      executor.execute {
        try {
          resolveFiles(callback, data, count, extension)
        } catch (e: Exception) {
          fail(callback, FilePickerRules.ERR_COPY_FAILED)
        }
      }
    } catch (e: Exception) {
      fail(callback, FilePickerRules.ERR_COPY_FAILED)
    }
  }

  private fun resolveFiles(callback: Callback, data: Intent, count: Double?, extension: List<String>) {
    val limit = FilePickerRules.normalizeCount(count)
    val allowed = FilePickerRules.normalizeExtensions(extension)
    val matched = collectSources(data).filter { FilePickerRules.fileMatches(it.name, it.mime, allowed) }
    if (matched.isEmpty()) {
      fail(callback, FilePickerRules.ERR_NO_MATCH)
      return
    }

    val cacheDir = File(mContext.cacheDir, CACHE_DIR_NAME)
    if (!cacheDir.exists() && !cacheDir.mkdirs() && !cacheDir.exists()) {
      fail(callback, FilePickerRules.ERR_COPY_FAILED)
      return
    }

    val stamp = System.currentTimeMillis()
    val tempFiles = JavaOnlyArray()
    val tempFilePaths = JavaOnlyArray()
    var index = 0
    while (index < matched.size && tempFiles.size < limit) {
      copyUri(cacheDir, matched[index], stamp, tempFiles.size)?.let {
        tempFilePaths.pushString(it.getString("path"))
        tempFiles.pushMap(it)
      }
      index += 1
    }
    if (tempFiles.isEmpty()) {
      fail(callback, FilePickerRules.ERR_COPY_FAILED)
      return
    }

    val result = JavaOnlyMap()
    result.putArray("tempFiles", tempFiles)
    result.putArray("tempFilePaths", tempFilePaths)
    result.putBoolean("truncated", matched.size > limit)
    callback.invoke(null, result)
  }

  private fun collectSources(data: Intent): List<PickedSource> {
    val resolver = mContext.contentResolver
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
      mContext.contentResolver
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

  private fun copyUri(cacheDir: File, source: PickedSource, stamp: Long, index: Int): JavaOnlyMap? {
    val mime = FilePickerRules.resolveMime(source.name, source.mime)
    val shown = FilePickerRules.displayNameFor(source.name, mime)
    val dest = File(cacheDir, FilePickerRules.buildStoredName(stamp, index, shown, mime))
    return try {
      val input = mContext.contentResolver.openInputStream(source.uri) ?: return null
      input.use { src -> dest.outputStream().use { out -> src.copyTo(out) } }
      JavaOnlyMap().apply {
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

  private fun fail(callback: Callback, errCode: Int) {
    val error = JavaOnlyMap()
    error.putInt("errCode", errCode)
    error.putString("errMsg", MESSAGES[errCode] ?: "unknown error")
    callback.invoke(error, null)
  }

  companion object {
    const val NAME = "FileSystem"

    private const val REGISTRY_KEY_PREFIX = "lynx-choose-native-file-"
    private const val CACHE_DIR_NAME = "ffp-file-picker"

    private val executor = Executors.newSingleThreadExecutor()

    private val MESSAGES =
      mapOf(
        FilePickerRules.ERR_CANCELED to "已取消",
        FilePickerRules.ERR_UNAVAILABLE to "当前页面不可用",
        FilePickerRules.ERR_COPY_FAILED to "文件复制失败",
        FilePickerRules.ERR_NO_MATCH to "没有符合类型的文件",
      )
  }
}
