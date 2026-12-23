package com.qihaodao.xdnmb.ui.common

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * 把图片存进系统相册（需求第 19 条：原来只有「复制图片地址」，作用有限）。
 *
 * 几个取舍：
 * - **存原图字节，不重新编码**。先按 URL 直接下载原始字节写入相册，字节与站点上完全一致。
 *   起初走的是「解码成位图再 compress」的路子，实测能把 886×1576 的原图从 80 KB 压到 101 KB：
 *   分辨率没变，但**已经压过的 JPEG 再压一次是一代损失**，而 PNG 截图转成 JPEG 更会
 *   在文字边缘出伪影；动图（GIF / WebP）也只能剩第一帧。存字节这三个问题一起消失。
 * - **位图管线留作退路**。万一下载失败或格式认不出来，再退回原来的解码 + 压缩，
 *   至少还能存下来，不至于因为一个偏门格式就完全不能用。
 * - **分辨率按原图**。调用方传进来的就是原图地址（不是列表卡片上的缩略图），
 *   所以这里不需要再做 URL 换算，也不做任何缩放。
 * - **免权限优先**。Android 10（Q）起写 MediaStore 不需要任何权限；只有 9 及以下
 *   才要 `WRITE_EXTERNAL_STORAGE`（清单里已按 `maxSdkVersion="28"` 限住）。
 *
 * @return null 表示成功；否则是可直接展示给用户的一句失败原因。
 */
suspend fun saveImageToGallery(context: Context, url: String): String? = withContext(Dispatchers.IO) {
    try {
        val raw = downloadBytes(url)
        if (raw != null) {
            val error = writeBytesToGallery(context, raw)
            if (error == null) return@withContext null
        }
        // 退路：拿不到原始字节，就退回位图管线（会重新编码，但至少存得下来）。
        val request = ImageRequest.Builder(context)
            .data(url)
            // 硬件位图读不到像素、也压不了，必须关掉
            .allowHardware(false)
            .build()
        val drawable = (context.imageLoader.execute(request) as? SuccessResult)?.drawable
            ?: return@withContext "图片下载失败"
        val bitmap = drawable.toBitmapOrNull()
            ?: return@withContext "无法解析这张图片"
        writeBitmapToGallery(context, bitmap)
    } catch (t: Throwable) {
        t.message ?: "保存失败"
    }
}

/** 保存是低频操作，单独一个客户端即可；读超时放宽到 1 分钟，岛上的原图动辄数 MB。 */
private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .build()
}

private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 12)"

internal fun downloadBytes(url: String): ByteArray? = runCatching {
    val request = Request.Builder()
        .url(url)
        // 不带 Accept-Language 会被 openresty 回 503（与站内其它请求同一个坑）
        .header("Accept-Language", "zh-CN,zh;q=0.9")
        .header("User-Agent", USER_AGENT)
        .get()
        .build()
    httpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) return@use null
        response.body?.bytes()?.takeIf { it.isNotEmpty() }
    }
}.getOrNull()

/**
 * 从字节头判断真实格式。
 * 比 URL 后缀可靠 —— 站点返回的 `ext` 偶尔与实际内容不符，认错了相册会打不开。
 *
 * 识别规则统一收在 [sniffImageFormat]（图片上传转 PNG 与存相册共用一份）：
 * PNG / GIF / JPEG / WebP 之外也覆盖 BMP / HEIC / AVIF / TIFF。
 */
internal fun sniffFormat(bytes: ByteArray): Pair<String, String>? {
    val format = sniffImageFormat(bytes)
    return if (format == ImageFormat.UNKNOWN) null else format.extension to format.mimeType
}

/** 原样写入相册。字节与站点上一致，不经过任何编解码。 */
private fun writeBytesToGallery(context: Context, bytes: ByteArray): String? {
    val (ext, mime) = sniffFormat(bytes) ?: return "无法识别这张图片的格式"
    return writeToGallery(context, "qihaodao_${System.currentTimeMillis()}.$ext", mime) { out ->
        out.write(bytes)
        true
    }
}

private fun Drawable.toBitmapOrNull(): Bitmap? = runCatching {
    if (this is BitmapDrawable && bitmap != null) bitmap else toBitmap()
}.getOrNull()

/** 退路：把位图压缩后写进相册。 */
private fun writeBitmapToGallery(context: Context, bitmap: Bitmap): String? {
    val hasAlpha = bitmap.hasAlpha()
    val ext = if (hasAlpha) "png" else "jpg"
    val mime = if (hasAlpha) "image/png" else "image/jpeg"
    // 有透明通道只能存 PNG；没有的话存 JPEG —— 一律转 PNG 反而更大。
    val format = if (hasAlpha) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
    val quality = if (hasAlpha) 100 else 92
    return writeToGallery(context, "qihaodao_${System.currentTimeMillis()}.$ext", mime) { out ->
        bitmap.compress(format, quality, out)
    }
}

/**
 * 落库到 `Pictures/QiHaoDao/`。
 *
 * @param write 往输出流里写内容；返回 false 表示没写成。
 * @return null 表示成功，否则是可直接展示的失败原因。
 */
private fun writeToGallery(
    context: Context,
    fileName: String,
    mime: String,
    write: (java.io.OutputStream) -> Boolean,
): String? {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
        put(MediaStore.Images.Media.MIME_TYPE, mime)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/QiHaoDao",
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }

    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: return "无法写入相册"

    try {
        val out = resolver.openOutputStream(uri)
        if (out == null) {
            // 失败路径必须把那条 pending 记录删掉，否则相册里会留一条空记录
            runCatching { resolver.delete(uri, null, null) }
            return "无法写入相册"
        }
        val written = out.use { write(it) }
        if (!written) {
            runCatching { resolver.delete(uri, null, null) }
            return "图片编码失败"
        }
    } catch (t: Throwable) {
        runCatching { resolver.delete(uri, null, null) }
        return t.message ?: "写入相册失败"
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        // 解除 pending，相册才会立刻看到这张图
        resolver.update(
            uri,
            ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
            null,
            null,
        )
    }
    return null
}
