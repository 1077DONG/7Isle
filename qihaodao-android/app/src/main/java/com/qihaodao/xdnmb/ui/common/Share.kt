package com.qihaodao.xdnmb.ui.common

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 分享（1.3.5b）。
 *
 * 一律走系统分享面板（`ACTION_SEND` + `createChooser`），**不引任何第三方分享 SDK**：
 * 这个客户端不统计、不上报，也没有自己的服务器，分享自然应该交给系统去派发。
 *
 * 图片分享要先把字节落到 `cacheDir/share/` 再交给 [FileProvider]：
 * 直接 `file://` 从 Android 7 起会抛 `FileUriExposedException`，
 * 所以清单里新增了一个只暴露缓存目录的 provider（见 `res/xml/file_paths.xml`）。
 */

/** 站点地址只有这一处，串链接与楼层链接都从这里拼。 */
const val SITE_BASE = "https://www.nmbxd1.com"

/** 分享图片时落在缓存里的子目录名，必须与 `res/xml/file_paths.xml` 里的 name 对齐。 */
private const val SHARE_DIR = "share"

/** 串的分享链接（`https://www.nmbxd1.com/t/<串号>`）。 */
fun threadShareUrl(tid: Long): String = "$SITE_BASE/t/$tid"

/** 某一楼的分享链接（`https://www.nmbxd1.com/t/<串号>#r<楼层号>`）。 */
fun postShareUrl(tid: Long, postId: Long): String = "$SITE_BASE/t/$tid#r$postId"

/**
 * 串的分享正文（1.3.6，用户要求「分享内容别带串号，带点标题或正文前几句」）。
 *
 * 之前直接用了 `headlineTitle()`，而它在没有标题时会**回落成 `No.串号`** ——
 * 于是分享出去的内容里掺着串号，既不是用户想分享的东西，也没说明这串在讲什么。
 * 现在拼成：标题 + 正文开头几句 + 链接，哪一段为空就跳过；
 * 三样都没有时只剩链接（那种情况本来也没什么可说的）。
 */
fun threadShareText(title: String?, contentPlain: String?, url: String): String {
    val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }
    val excerpt = contentPlain
        ?.replace(Regex("\\s+"), " ")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let { if (it.length > SHARE_EXCERPT_CHARS) it.take(SHARE_EXCERPT_CHARS) + "……" else it }
    return buildList {
        cleanTitle?.let { add(it) }
        excerpt?.let { add(it) }
        add(url)
    }.joinToString("\n\n")
}

/** 分享正文里带多少字的开头：够看出在讲什么，又不至于把聊天窗灌满。 */
private const val SHARE_EXCERPT_CHARS = 90

/**
 * 分享一段文字（串链接、楼层链接、纯文本）。
 *
 * @return false 表示系统里没有任何应用愿意接收，调用方可以给一句提示。
 */
fun shareText(context: Context, text: String, chooserTitle: String = "分享"): Boolean =
    shareIntent(
        context,
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        },
        chooserTitle,
    )

/**
 * 分享一张图的原图。读图走 [downloadBytes]（与「保存到相册」同一条下载路径，
 * 带 `Accept-Language`，否则站点会回 503）。
 *
 * @return null 表示已经拉起分享面板；否则是可直接展示给用户的一句失败原因。
 */
suspend fun shareImage(context: Context, url: String, chooserTitle: String = "分享图片"): String? =
    withContext(Dispatchers.IO) {
        try {
            val bytes = downloadBytes(url) ?: return@withContext "图片下载失败"
            val ext = sniffFormat(bytes)?.first ?: "jpg"
            val mime = sniffFormat(bytes)?.second ?: "image/*"
            val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
            // 每次分享都换一个名字：同名会覆盖，而在分享目标读取期间被覆盖会很尴尬。
            val file = File(dir, "qhd_${System.currentTimeMillis()}.$ext")
            file.writeBytes(bytes)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                // 部分接收方（尤其是国产 IM）只认 ClipData 里的 uri 与显式读权限
                clipData = ClipData.newRawUri(null, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val ok = shareIntent(context, intent, chooserTitle)
            if (!ok) {
                file.delete()
                return@withContext "没有可以接收图片的应用"
            }
            // 缓存目录自身的清理交给系统（缓存随时可回收），这里只兜住冷启动时的旧文件
            cleanOldShares(dir)
            null
        } catch (t: Throwable) {
            t.message ?: "分享失败"
        }
    }

private fun shareIntent(context: Context, intent: Intent, chooserTitle: String): Boolean = try {
    val chooser = Intent.createChooser(intent, chooserTitle).apply {
        // 从对话框、弹层里拉起时，没有 Activity 上下文也能开
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
    true
} catch (e: ActivityNotFoundException) {
    false
}

/** 保留最近一天内的分享文件，更早的清掉，免得缓存无限长。 */
private fun cleanOldShares(dir: File) {
    val cutoff = System.currentTimeMillis() - 24L * 60 * 60 * 1000
    runCatching {
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.lastModified() < cutoff) f.delete()
        }
    }
}
