package com.qihaodao.xdnmb.ui.common

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 把一段文本存成 `.txt` 交给用户自己转发（1.3.0e）。
 *
 * 为什么需要它：公测的反馈渠道只保留「导出崩溃记录」这一条，
 * 用户在弹窗里逐字复制对着一屏堆栈很难操作，导出成文件后可以直接发到群里。
 *
 * 落点分两档：
 * - Android 10 起走 `MediaStore.Downloads`，落在「下载/QiHaoDao」，**不需要任何权限**；
 * - Android 9 及以下没有 Downloads 集合，退到应用自己的外部目录
 *   （`Android/data/<包名>/files/Download`），同样不需要权限 ——
 *   代价是路径深一点，所以返回值里把完整路径带回给界面提示。
 *
 * @return 成功时返回给用户看的落点描述；失败时返回 null（由调用方给通用提示）。
 */
suspend fun saveTextToDownloads(
    context: Context,
    fileName: String,
    text: String,
): String? = withContext(Dispatchers.IO) {
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveToPublicDownloads(context, fileName, text)
        } else {
            saveToAppDownloads(context, fileName, text)
        }
    }.getOrNull()
}

private fun saveToPublicDownloads(context: Context, fileName: String, text: String): String? {
    val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
        put(MediaStore.Downloads.MIME_TYPE, "text/plain")
        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/QiHaoDao")
        put(MediaStore.Downloads.IS_PENDING, 1)
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
    val ok = runCatching {
        resolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } != null
    }.getOrDefault(false)
    if (!ok) {
        runCatching { resolver.delete(uri, null, null) }
        return null
    }
    resolver.update(
        uri,
        ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) },
        null,
        null,
    )
    return "下载/QiHaoDao/$fileName"
}

private fun saveToAppDownloads(context: Context, fileName: String, text: String): String? {
    val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "QiHaoDao")
    if (!dir.exists() && !dir.mkdirs()) return null
    val file = File(dir, fileName)
    file.writeText(text)
    return file.absolutePath
}
