package com.qihaodao.xdnmb.data.store

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 本地崩溃记录（1.3.0a）。
 *
 * 目的很有限：把「偶现闪退」从**没法查**变成**有据可查**。
 * 不做上报、不联网、不发任何东西出去 —— 记录只留在本机私有目录，
 * 用户愿意的话可以在「设置」里自己复制走。
 *
 * 写入发生在进程即将被杀的那一刻，所以刻意写得极简：一次 `printStackTrace` 到字符串、
 * 一次同步写文件，不碰协程也不碰 DataStore（那时候它们都可能已经不可用）。
 */
object CrashLog {

    private const val DIR = "crash"

    /**
     * 只留最近几份：崩溃多了也不该把用户存储撑大。
     * 公测期放宽到 10 份（1.3.0e）—— 测试者往往隔一阵才反馈，3 份容易被后来的覆盖掉。
     */
    private const val MAX_FILES = 10

    private val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)

    /** 装到当前线程的默认处理器上；之前那个（系统的）仍然要调用，否则不弹「已停止运行」。 */
    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(app, thread, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    /** 最近一份记录的正文；没有则返回 null。 */
    fun latest(context: Context): String? = runCatching {
        dir(context).listFiles()
            ?.filter { it.isFile }
            ?.maxByOrNull { it.name }
            ?.readText()
    }.getOrNull()?.takeIf { it.isNotBlank() }

    /**
     * 全部记录合成一份，导出用（1.3.0e）。
     *
     * 反馈渠道只保留「导出崩溃记录」这一条，所以导出要尽量把有用的都带上：
     * 按时间倒序，最新的一份在最前面，中间用分隔线隔开。
     */
    fun all(context: Context): String? = runCatching {
        val files = dir(context).listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.name }
            .orEmpty()
        if (files.isEmpty()) return@runCatching null
        files.mapIndexed { index, file ->
            val body = runCatching { file.readText() }.getOrNull().orEmpty()
            if (files.size == 1) body
            else "【第 ${index + 1} 份 / 共 ${files.size} 份】\n$body"
        }.joinToString("\n\n--------------------\n\n")
    }.getOrNull()?.takeIf { it.isNotBlank() }

    /** 有多少份记录，界面上用来决定提示语。 */
    fun count(context: Context): Int = runCatching {
        dir(context).listFiles()?.count { it.isFile } ?: 0
    }.getOrDefault(0)

    /** 用户主动清掉之后不再提示。 */
    fun clear(context: Context) {
        runCatching { dir(context).listFiles()?.forEach { it.delete() } }
    }

    /**
     * 记一条**非崩溃**的异常（1.3.1a）。
     *
     * 用在「出了错但应用还活着」的地方 —— 比如分库迁移失败。这类问题不会弹
     * 「已停止运行」，不记下来就完全无从查起，而它恰恰会让用户看到少了一部分数据。
     *
     * 文件名仍然用 `crash-` 前缀：`all()` 是按文件名倒序拼接的，
     * 换成别的前缀会把时间顺序打乱。
     */
    fun note(context: Context, title: String, error: Throwable) {
        runCatching { write(context, Thread.currentThread(), error, title) }
    }

    private fun dir(context: Context): File =
        File(context.filesDir, DIR).apply { if (!exists()) mkdirs() }

    private fun write(context: Context, thread: Thread, error: Throwable, title: String? = null) {
        val dir = dir(context)
        val body = buildString {
            appendLine("时间：${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
            appendLine("版本：${com.qihaodao.xdnmb.BuildConfig.VERSION_NAME}")
            appendLine("机型：${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE}")
            appendLine("线程：${thread.name}")
            if (!title.isNullOrBlank()) {
                appendLine("类型：$title（非崩溃，应用未退出）")
            }
            appendLine()
            appendLine(error.stackTraceToString())
        }
        File(dir, "crash-${stamp.format(Date())}.txt").writeText(body)

        // 超出上限时删最旧的
        dir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.name }
            ?.drop(MAX_FILES)
            ?.forEach { it.delete() }
    }
}
