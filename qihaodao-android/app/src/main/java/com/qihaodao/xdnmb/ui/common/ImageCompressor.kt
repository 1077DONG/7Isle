package com.qihaodao.xdnmb.ui.common

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import com.qihaodao.xdnmb.data.net.ImagePayload
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 上传前的图片格式处理与压缩（1.3.5c；静态非 PNG/JPEG 转 PNG 见下一版本 #4）。
 *
 * 站点对单张图的限制是 **2048 KB**。超过这个大小的图原样发出去只会换来一次失败，
 * 用户还得自己找压缩工具、再猜压到多少才够——所以这里在上传前替他做掉。
 *
 * 五条自我约束：
 * 1. **没超限的图一个字节都不动**：不重新编码，也就不掉画质；
 * 2. **缩略再压，不是只降质量**：只降 JPEG 质量对超高像素的照片几乎没用，字还会糊；
 *    所以先按长边缩，再按质量收，逐档试到目标以内为止；
 * 3. **压不动的如实说**：动图会丢动画、极端长图可能压不下来，这两种都不假装成功。
 * 4. **格式按真实字节认**：不拿系统 MIME / 扩展名当真相，名字与 MIME 跟着字节走；
 * 5. **GIF 完全不动**：不转换、不压缩；其他静态图先问是否转 PNG（转正、保留透明）。
 */

/** 站点允许的单图上限（2048 KB，按 1024 进制算）。 */
const val UPLOAD_LIMIT_BYTES = 2048 * 1024

/**
 * 压缩目标。比上限再低 5%，因为「站点按什么进制算 2048」我们无法确认，
 * 留一点余量总比传上去被拒一次强。
 */
const val COMPRESS_TARGET_BYTES = 2_000_000

/** 逐档尝试的长边与质量：从清晰到将就，命中就停。 */
private val LONG_EDGES = intArrayOf(2560, 2048, 1600, 1280, 1024)
private val QUALITIES = intArrayOf(85, 78, 70)

/** 这张图需不需要压缩。 */
fun needsCompression(sizeBytes: Int, limit: Int = UPLOAD_LIMIT_BYTES): Boolean = sizeBytes > limit

/** 动图（GIF/WebP 动图）不压：重新编码会把动画丢掉。 */
fun isAnimatedImage(mimeType: String?, fileName: String?): Boolean {
    val mime = mimeType?.lowercase().orEmpty()
    val name = fileName?.lowercase().orEmpty()
    return mime.contains("gif") || name.endsWith(".gif")
}

/**
 * 逐档候选：给定原图长边，列出「(缩放后的长边, JPEG 质量)」的尝试顺序。
 *
 * 纯函数，单独拿出来是为了能单测——真正干活的位图解码在下面的 suspend 函数里。
 * 长边不超过原图的档位才给（把小图放大毫无意义），至少留最后一档。
 */
fun compressionLadder(sourceLongEdge: Int): List<Pair<Int, Int>> {
    val ladder = mutableListOf<Pair<Int, Int>>()
    for (edge in LONG_EDGES) {
        if (edge > sourceLongEdge) continue
        for (quality in QUALITIES) ladder += edge to quality
    }
    return ladder.ifEmpty { listOf(LONG_EDGES.last() to QUALITIES.last()) }
}

/** 把字节数说成人话：3.4 MB / 812 KB。 */
fun formatSize(bytes: Int): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024f
    if (kb < 1024f) return "${kb.roundToInt()} KB"
    return String.format(java.util.Locale.US, "%.1f MB", kb / 1024f)
}

// ---------------------------------------------------------------- 真实格式识别与分流（#4）

/**
 * 图片的真实格式，按字节头识别。
 *
 * 不信任系统给的 MIME 与文件名：不少文件管理器 / 相册会把 WebP、HEIC 一律报成
 * `image/jpeg` 或 `.jpg`。上传前以这里的识别结果为准，名字、扩展名、MIME 一起修正。
 */
enum class ImageFormat(val extension: String, val mimeType: String, val displayName: String) {
    PNG("png", "image/png", "PNG"),
    JPEG("jpg", "image/jpeg", "JPEG"),
    GIF("gif", "image/gif", "GIF"),
    WEBP("webp", "image/webp", "WebP"),
    BMP("bmp", "image/bmp", "BMP"),
    HEIC("heic", "image/heic", "HEIC"),
    AVIF("avif", "image/avif", "AVIF"),
    TIFF("tiff", "image/tiff", "TIFF"),
    UNKNOWN("", "", "未知格式"),
}

/** 上传流程只关心这几类：静态 PNG/JPEG 走原路，GIF 完全不动，其他静态先问转 PNG。 */
enum class ImageKind { STATIC_PNG, STATIC_JPEG, GIF, OTHER_STATIC, UNKNOWN }

fun imageKind(format: ImageFormat): ImageKind = when (format) {
    ImageFormat.PNG -> ImageKind.STATIC_PNG
    ImageFormat.JPEG -> ImageKind.STATIC_JPEG
    ImageFormat.GIF -> ImageKind.GIF
    ImageFormat.UNKNOWN -> ImageKind.UNKNOWN
    ImageFormat.WEBP, ImageFormat.BMP, ImageFormat.HEIC, ImageFormat.AVIF, ImageFormat.TIFF ->
        ImageKind.OTHER_STATIC
}

/**
 * 按真实字节识别图片格式；认不出来就是 [ImageFormat.UNKNOWN]，不拿 MIME / 扩展名猜。
 *
 * 纯函数，不依赖 Android 解码器，所以能单测。支持 PNG / JPEG / GIF / WebP / BMP /
 * HEIC（含 HEIF）/ AVIF / TIFF；其余交给「未知格式」提示，仍可尝试转 PNG。
 */
fun sniffImageFormat(bytes: ByteArray): ImageFormat {
    if (bytes.size < 3) return ImageFormat.UNKNOWN
    if (hasBytesAt(bytes, 0, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) return ImageFormat.PNG
    if (hasBytesAt(bytes, 0, 0xFF, 0xD8, 0xFF)) return ImageFormat.JPEG
    if (hasAsciiAt(bytes, 0, "GIF87a") || hasAsciiAt(bytes, 0, "GIF89a")) return ImageFormat.GIF
    if (hasAsciiAt(bytes, 0, "RIFF") && hasAsciiAt(bytes, 8, "WEBP")) return ImageFormat.WEBP
    if (isBmp(bytes)) return ImageFormat.BMP
    if (hasAsciiAt(bytes, 4, "ftyp")) return isoBmffFormat(bytes)
    if (isTiff(bytes)) return ImageFormat.TIFF
    return ImageFormat.UNKNOWN
}

private fun hasBytesAt(bytes: ByteArray, offset: Int, vararg signature: Int): Boolean {
    if (offset < 0 || offset + signature.size > bytes.size) return false
    for (i in signature.indices) {
        if ((bytes[offset + i].toInt() and 0xFF) != signature[i]) return false
    }
    return true
}

private fun hasAsciiAt(bytes: ByteArray, offset: Int, text: String): Boolean {
    if (offset < 0 || offset + text.length > bytes.size) return false
    for (i in text.indices) {
        if ((bytes[offset + i].toInt() and 0xFF) != text[i].code) return false
    }
    return true
}

private fun ByteArray.le32(offset: Int): Long {
    var value = 0L
    for (i in 0 until 4) value = value or ((this[offset + i].toLong() and 0xFF) shl (8 * i))
    return value
}

private fun ByteArray.be32(offset: Int): Long {
    var value = 0L
    for (i in 0 until 4) value = (value shl 8) or (this[offset + i].toLong() and 0xFF)
    return value
}

/** BMP：`BM` + 保留字段为 0 + 像素偏移落在文件内（避免把普通以 BM 开头的文本当成图）。 */
private fun isBmp(bytes: ByteArray): Boolean {
    if (bytes.size < 26 || !hasAsciiAt(bytes, 0, "BM")) return false
    for (i in 6..9) if (bytes[i].toInt() != 0) return false
    val pixelOffset = bytes.le32(10)
    if (pixelOffset < 26 || pixelOffset > bytes.size) return false
    val dibSize = bytes.le32(14)
    return dibSize == 12L || dibSize >= 40L
}

/** TIFF / CR2 等 TIFF 容器（Android 通常解不了，会走转换失败提示）。 */
private fun isTiff(bytes: ByteArray): Boolean =
    hasBytesAt(bytes, 0, 0x49, 0x49, 0x2A, 0x00) || hasBytesAt(bytes, 0, 0x4D, 0x4D, 0x00, 0x2A)

/**
 * ISO BMFF（`ftyp`）里认 HEIC / HEIF 与 AVIF。
 *
 * 大品牌在 8..11，12..15 是 minor version（不是品牌），兼容品牌从 16 起每 4 字节一个。
 * 只在 ftyp 盒内扫描，不会把视频的 `isom` / `mp42` 误当图片。
 */
private fun isoBmffFormat(bytes: ByteArray): ImageFormat {
    if (bytes.size < 12) return ImageFormat.UNKNOWN
    val boxSize = bytes.be32(0)
    val boxEnd = when {
        boxSize in 12L..bytes.size.toLong() -> boxSize.toInt()
        boxSize == 0L -> bytes.size
        // 头部长度不可信时只扫一小段，别把整张大文件后面的随机字节当作品牌
        else -> minOf(bytes.size, 64)
    }
    var avif = false
    var heif = false
    var at = 8
    while (at + 4 <= boxEnd) {
        val brand = String(bytes, at, 4, Charsets.ISO_8859_1).lowercase()
        when (brand) {
            "avif", "avis" -> avif = true
            "heic", "heix", "hevc", "hevx", "heim", "heis", "hevm", "hevs",
            "mif1", "mif2", "msf1" -> heif = true
        }
        at = if (at == 8) 16 else at + 4
    }
    return when {
        avif -> ImageFormat.AVIF
        heif -> ImageFormat.HEIC
        else -> ImageFormat.UNKNOWN
    }
}

/** 上传用的文件名与 MIME（总是一起给，避免扩展名与实际格式对不上）。 */
data class ImageNaming(val fileName: String, val mimeType: String)

private val FALLBACK_MIME_EXTENSIONS = mapOf(
    "image/png" to "png",
    "image/jpeg" to "jpg",
    "image/jpg" to "jpg",
    "image/gif" to "gif",
    "image/webp" to "webp",
    "image/bmp" to "bmp",
    "image/x-ms-bmp" to "bmp",
    "image/heic" to "heic",
    "image/heif" to "heic",
    "image/heic-sequence" to "heic",
    "image/heif-sequence" to "heic",
    "image/avif" to "avif",
    "image/tiff" to "tiff",
)

/**
 * 选图后生成上传文件名与 MIME：认得出的格式一律用真实格式；
 * 只有认不出的字节才退回系统 MIME（此时没有更可靠的信息），绝不反过来用 MIME 覆盖真实格式。
 */
fun imageNaming(format: ImageFormat, systemMime: String?, stamp: Long): ImageNaming {
    if (format != ImageFormat.UNKNOWN) {
        return ImageNaming("upload_$stamp.${format.extension}", format.mimeType)
    }
    val system = systemMime?.trim()?.lowercase().orEmpty()
    val mime = if (system.startsWith("image/")) system else "application/octet-stream"
    val ext = FALLBACK_MIME_EXTENSIONS[mime] ?: fallbackExtensionFor(mime)
    return ImageNaming("upload_$stamp.$ext", mime)
}

/** 没见过的 image 子类型：用子类型本身当扩展名（image/jxl → .jxl），别硬套成 .img。 */
private fun fallbackExtensionFor(mime: String): String {
    if (!mime.startsWith("image/")) return "img"
    val subtype = mime.substringAfter('/').substringBefore('+')
        .filter { it.isLetterOrDigit() || it == '-' || it == '_' }
    return subtype.ifEmpty { "img" }
}

/** 选图读入的字节 → 上传载荷；字节原样保留，名字 / MIME 按真实格式修正。 */
fun imagePayloadForBytes(bytes: ByteArray, systemMime: String?, stamp: Long): ImagePayload {
    val naming = imageNaming(sniffImageFormat(bytes), systemMime, stamp)
    return ImagePayload(bytes = bytes, fileName = naming.fileName, mimeType = naming.mimeType)
}

/** 换掉文件名的扩展名（主体里的点不动；没有扩展名就补上）。 */
fun replaceExtension(fileName: String, extension: String): String {
    val name = fileName.substringAfterLast('/').substringAfterLast('\\').trim()
    if (name.isEmpty()) return "upload.$extension"
    val dot = name.lastIndexOf('.')
    val base = if (dot > 0) name.substring(0, dot) else name
    return "$base.$extension"
}

/** 转为 PNG 后的文件名：只把扩展名换成 .png，不沿用 .webp / .heic 等原后缀。 */
fun convertedPngName(sourceName: String): String = replaceExtension(sourceName, ImageFormat.PNG.extension)

// ---------------------------------------------------------------- 选图后的流程顺序（纯函数）

/** 选图后的下一步。流程顺序由这几个纯函数决定，界面只负责照做。 */
sealed interface ImagePickStep {
    /** 直接放进配图（PNG / JPEG / GIF 未超限，一个字节都不动）。 */
    data object AttachAsIs : ImagePickStep
    /** 静态 PNG / JPEG 超限：先问是否压缩（现有「图片过大」）。 */
    data object AskCompress : ImagePickStep
    /** GIF 超限：现有「这张图无法压缩」提示，不转换也不压缩。 */
    data object AskGifOversize : ImagePickStep
    /** 静态非 PNG / JPEG：先问是否转 PNG；[oversize] 表示原图已超限，提示里一并说明。 */
    data class AskConvert(val format: ImageFormat, val oversize: Boolean) : ImagePickStep
}

/**
 * 选图后的分流：先看真实格式，再看 2048 KB 上限。
 *
 * - PNG / JPEG：未超限直接放；超限才问压缩（与原来完全一致）。
 * - GIF：完全不动；超限走原来的「动图无法压缩」提示。
 * - 其他静态 / 未知：先问是否转 PNG（原图超限只在提示里说明，不静默压缩）。
 */
fun nextAfterPick(
    format: ImageFormat,
    sizeBytes: Int,
    limit: Int = UPLOAD_LIMIT_BYTES,
): ImagePickStep = when (imageKind(format)) {
    ImageKind.STATIC_PNG, ImageKind.STATIC_JPEG ->
        if (needsCompression(sizeBytes, limit)) ImagePickStep.AskCompress else ImagePickStep.AttachAsIs
    ImageKind.GIF ->
        if (needsCompression(sizeBytes, limit)) ImagePickStep.AskGifOversize else ImagePickStep.AttachAsIs
    ImageKind.OTHER_STATIC, ImageKind.UNKNOWN ->
        ImagePickStep.AskConvert(format, oversize = needsCompression(sizeBytes, limit))
}

/** 不再转换（「仍然使用原图」/ 转换失败后仍用原图）之后的下一步。 */
sealed interface ImageOriginalStep {
    data object AttachAsIs : ImageOriginalStep
    data object AskCompress : ImageOriginalStep
    data object AskGifOversize : ImageOriginalStep
}

/**
 * 选择「仍然使用原图」之后的下一步：格式问题已经回答过，只剩大小问题。
 * 仍超限就进入现有压缩询问，绝不静默压缩，也不跳过大小这一步。
 */
fun nextAfterKeepOriginal(
    format: ImageFormat,
    sizeBytes: Int,
    limit: Int = UPLOAD_LIMIT_BYTES,
): ImageOriginalStep = when (imageKind(format)) {
    ImageKind.GIF ->
        if (needsCompression(sizeBytes, limit)) ImageOriginalStep.AskGifOversize else ImageOriginalStep.AttachAsIs
    else ->
        if (needsCompression(sizeBytes, limit)) ImageOriginalStep.AskCompress else ImageOriginalStep.AttachAsIs
}

enum class ImageConvertedStep { AttachAsIs, AskCompress }

/** 转为 PNG 之后：仍超过 2048 KB 才继续现有压缩流程。 */
fun nextAfterConvertPng(pngSizeBytes: Int, limit: Int = UPLOAD_LIMIT_BYTES): ImageConvertedStep =
    if (needsCompression(pngSizeBytes, limit)) ImageConvertedStep.AskCompress else ImageConvertedStep.AttachAsIs

/**
 * 选图 / 转换 / 压缩的会话令牌（#4）。
 *
 * 每次开始新一轮异步处理就 [begin] 一次；异步结果回来时用 [isCurrent] 确认自己仍是
 * 当前这一轮，否则丢弃。配合界面上的忙碌锁，旧回调 / 连点产生的结果不会覆盖新选择。
 * 纯逻辑、无并发依赖：所有调用都在主线程。
 */
class ImageImportGate {
    private var current = 0L

    /** 开始新一轮，返回只属于这一轮的令牌；此前未完成的结果随即失效。 */
    fun begin(): Long {
        current += 1
        return current
    }

    /** 这个异步结果是否仍属于当前这一轮。 */
    fun isCurrent(token: Long): Boolean = token == current
}

/** 转 PNG 的结果校验：PNG 字节、.png 文件名、image/png 三者必须一致。 */
fun isValidPngPayload(payload: ImagePayload): Boolean =
    payload.bytes.isNotEmpty() &&
        sniffImageFormat(payload.bytes) == ImageFormat.PNG &&
        payload.mimeType == ImageFormat.PNG.mimeType &&
        payload.fileName.lowercase().endsWith(".png")

sealed interface ConvertedPngOutcome {
    data class Converted(val payload: ImagePayload) : ConvertedPngOutcome
    data object Failed : ConvertedPngOutcome
}

/** 转换结果不合格（null、不是 PNG、名字 / MIME 没改对）一律当失败，不把坏状态放进配图。 */
fun convertedPngOutcome(result: ImagePayload?): ConvertedPngOutcome =
    if (result != null && isValidPngPayload(result)) ConvertedPngOutcome.Converted(result) else ConvertedPngOutcome.Failed

sealed interface CompressionOutcome {
    data class Compressed(val payload: ImagePayload) : CompressionOutcome
    data object Failed : CompressionOutcome
}

/**
 * 压缩是否真的成功：产物必须非空、不超过目标、确实是 JPEG 且名字 / MIME 一致。
 * [compressToLimit] 已逐档校验，这里再兜一层——任何一项不满足都如实报失败，不假装成功。
 */
fun compressionOutcome(
    result: ImagePayload?,
    targetBytes: Int = COMPRESS_TARGET_BYTES,
): CompressionOutcome {
    if (result == null) return CompressionOutcome.Failed
    val valid = result.bytes.isNotEmpty() &&
        result.bytes.size <= targetBytes &&
        sniffImageFormat(result.bytes) == ImageFormat.JPEG &&
        result.mimeType == ImageFormat.JPEG.mimeType &&
        result.fileName.lowercase().endsWith(".jpg")
    return if (valid) CompressionOutcome.Compressed(result) else CompressionOutcome.Failed
}

/**
 * 把图压到 [targetBytes] 以内。
 *
 * @return 压缩后的 [ImagePayload]（统一 JPEG，文件名与 MIME 一起改掉）；
 *         null 表示压不下来（例如极端长图），由调用方如实告知用户。
 */
suspend fun compressToLimit(
    payload: ImagePayload,
    targetBytes: Int = COMPRESS_TARGET_BYTES,
): ImagePayload? = withContext(Dispatchers.IO) {
    if (isAnimatedImage(payload.mimeType, payload.fileName)) return@withContext null
    val bounds = decodeBounds(payload.bytes) ?: return@withContext null
    val sourceLong = max(bounds.first, bounds.second)
    if (sourceLong <= 0) return@withContext null
    val orientation = readOrientation(payload.bytes)

    // 档位来自同一个 [compressionLadder]（单测盯着它），但循环顺序是
    // **每个长边只解码一次、在这个位图上试完所有质量**：大图解码很贵，
    // 之前写成「(长边,质量) 逐个解码」时，一张 8000px 的照片会解码十几次，
    // 用户得盯着进度框干等好几秒。
    val ladder = compressionLadder(sourceLong)
    val edges = ladder.map { it.first }.distinct()
    val qualities = ladder.map { it.second }.distinct()

    for (edge in edges) {
        var bitmap: Bitmap? = null
        try {
            bitmap = decodeScaled(payload.bytes, edge) ?: continue
            bitmap = rotate(bitmap, orientation)
            for (quality in qualities) {
                val bytes = encodeJpeg(bitmap, quality)
                if (bytes.size <= targetBytes) {
                    return@withContext ImagePayload(
                        bytes = bytes,
                        fileName = "upload_${System.currentTimeMillis()}.jpg",
                        mimeType = "image/jpeg",
                    )
                }
            }
        } catch (t: Throwable) {
            // 单档失败（OOM 等）就试下一档，别整件事失败
        } finally {
            bitmap?.takeIf { !it.isRecycled }?.recycle()
        }
    }
    null
}

/**
 * 把系统能解码的静态图（WebP / BMP / HEIC / AVIF 等）转成 PNG（#4）。
 *
 * 解码（ARGB_8888，保留透明）→ 按 EXIF 方向转正 → PNG 编码（无损、保留透明）→
 * 文件名与 MIME 一起改为 `.png` / `image/png`。GIF 不转；解码失败、OOM、编码失败
 * 一律返回 null，由调用方明确提示并让用户选择仍用原图或取消。
 */
suspend fun convertToPng(payload: ImagePayload): ImagePayload? = withContext(Dispatchers.IO) {
    // 双保险：GIF 完全不动（正常流程不会把 GIF 送进来）
    if (sniffImageFormat(payload.bytes) == ImageFormat.GIF) return@withContext null
    var decoded: Bitmap? = null
    try {
        decoded = decodeFull(payload.bytes) ?: return@withContext null
        val oriented = rotate(decoded, readOrientation(payload.bytes))
        decoded = oriented
        val out = ByteArrayOutputStream()
        if (!oriented.compress(Bitmap.CompressFormat.PNG, 100, out)) return@withContext null
        val png = out.toByteArray()
        if (png.isEmpty()) return@withContext null
        ImagePayload(
            bytes = png,
            fileName = convertedPngName(payload.fileName),
            mimeType = ImageFormat.PNG.mimeType,
        )
    } catch (t: Throwable) {
        // 旧系统解不了 HEIC / AVIF、OOM、坏文件：都不许把界面打崩
        null
    } finally {
        decoded?.takeIf { !it.isRecycled }?.recycle()
    }
}

/** 全尺寸解码为 ARGB_8888（不采样、不降成 RGB_565），用于转 PNG 时保留透明与细节。 */
private fun decodeFull(bytes: ByteArray): Bitmap? {
    val opts = BitmapFactory.Options().apply {
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}

/** 只读尺寸，不解码像素。 */
private fun decodeBounds(bytes: ByteArray): Pair<Int, Int>? {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    return if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
}

/** 按 inSampleSize 采样解码，再把长边精确缩到 [targetLong]。 */
private fun decodeScaled(bytes: ByteArray, targetLong: Int): Bitmap? {
    val bounds = decodeBounds(bytes) ?: return null
    val sourceLong = max(bounds.first, bounds.second)
    var sample = 1
    while (sourceLong / (sample * 2) >= targetLong) sample *= 2
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
    val rawLong = max(raw.width, raw.height)
    if (rawLong <= targetLong) return raw
    val ratio = targetLong.toFloat() / rawLong
    val w = (raw.width * ratio).roundToInt().coerceAtLeast(1)
    val h = (raw.height * ratio).roundToInt().coerceAtLeast(1)
    return try {
        val scaled = Bitmap.createScaledBitmap(raw, w, h, true)
        if (scaled !== raw) raw.recycle()
        scaled
    } catch (t: Throwable) {
        raw.recycle()
        null
    }
}

// ---------------------------------------------------------------- EXIF 方向（变换参数可单测）

/**
 * EXIF 方向对应的几何变换：顺时针旋转 [rotationDegrees]，再按需水平 / 垂直镜像。
 * 与 [rotate] 里矩阵的先后顺序一致（先 rotate 再 scale）。
 */
data class ExifTransform(
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
) {
    val isIdentity: Boolean get() = rotationDegrees == 0 && !flipHorizontal && !flipVertical
    /** 转正后宽高是否互换（90 / 270 度与两种转置）。 */
    val swapsDimensions: Boolean get() = rotationDegrees == 90 || rotationDegrees == 270
}

/** 把 EXIF Orientation（1..8）映射成变换参数；缺失 / 不认识的方向按原样处理。 */
fun exifTransformFor(orientation: Int): ExifTransform = when (orientation) {
    ExifInterface.ORIENTATION_ROTATE_90 -> ExifTransform(rotationDegrees = 90)
    ExifInterface.ORIENTATION_ROTATE_180 -> ExifTransform(rotationDegrees = 180)
    ExifInterface.ORIENTATION_ROTATE_270 -> ExifTransform(rotationDegrees = 270)
    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> ExifTransform(flipHorizontal = true)
    ExifInterface.ORIENTATION_FLIP_VERTICAL -> ExifTransform(flipVertical = true)
    ExifInterface.ORIENTATION_TRANSPOSE -> ExifTransform(rotationDegrees = 90, flipHorizontal = true)
    ExifInterface.ORIENTATION_TRANSVERSE -> ExifTransform(rotationDegrees = 270, flipHorizontal = true)
    else -> ExifTransform()
}

/** 按 EXIF 方向转正后的像素宽高：90 / 270 度与两种转置交换宽高，其余不变。 */
fun exifOrientedSize(width: Int, height: Int, orientation: Int): Pair<Int, Int> {
    if (width <= 0 || height <= 0) return width to height
    return if (exifTransformFor(orientation).swapsDimensions) height to width else width to height
}

/** 按 EXIF 方向旋正；没有方向信息就原样返回。 */
private fun readOrientation(bytes: ByteArray): Int = runCatching {
    ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
        ExifInterface.TAG_ORIENTATION,
        ExifInterface.ORIENTATION_NORMAL,
    )
}.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

private fun rotate(source: Bitmap, orientation: Int): Bitmap {
    val transform = exifTransformFor(orientation)
    if (transform.isIdentity) return source
    val matrix = Matrix()
    if (transform.rotationDegrees != 0) matrix.postRotate(transform.rotationDegrees.toFloat())
    if (transform.flipHorizontal) matrix.postScale(-1f, 1f)
    if (transform.flipVertical) matrix.postScale(1f, -1f)
    return try {
        val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (rotated !== source) source.recycle()
        rotated
    } catch (t: Throwable) {
        source
    }
}

/**
 * JPEG 编码。
 *
 * 带透明通道的图（截图、抠图 PNG）必须先铺一层白底：JPEG 没有 alpha，
 * 直接压会让透明区域变成黑块——这不是压缩，这是把图弄坏。
 */
private fun encodeJpeg(source: Bitmap, quality: Int): ByteArray {
    val target = if (source.hasAlpha()) {
        val flattened = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        Canvas(flattened).apply {
            drawColor(Color.WHITE)
            drawBitmap(source, 0f, 0f, null)
        }
        flattened
    } else {
        source
    }
    return try {
        ByteArrayOutputStream().use { out ->
            target.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }
    } finally {
        if (target !== source) target.recycle()
    }
}
