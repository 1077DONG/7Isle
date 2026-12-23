package com.qihaodao.xdnmb.data.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.qihaodao.xdnmb.data.model.ThreadDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 一个串的正文快照（1.3.1e）。
 *
 * 只存**当前停留的那一页**，不存整串：
 * 1. 整串可能上百页，全存下来是几十 MB，收益远不抵体积；
 * 2. 用户真正需要的是「再进来时先看到上次那一屏」，
 *    其余页本来就是等滑到才取。
 */
@Serializable
data class ThreadCacheEntry(
    val tid: Long = 0,
    val page: Int = 1,
    val totalPages: Int = 1,
    /** 写入时刻，淘汰时按它从旧到新砍。 */
    val savedAt: Long = 0,
    /** 服务端原样返回的 DTO：串首、回应、回应数都在里面，恢复时不必再拼。 */
    val thread: ThreadDto = ThreadDto(),
)

/**
 * 串正文的磁盘缓存：最近打开过的若干个串，各自留着上次停留的那一页。
 *
 * 为什么值得做：站点服务器很脆弱，502 是常态。没有缓存时，进串只有一个空白页
 * 加一句「服务器错误」；有缓存就能先看到上次的内容，顺带把阅读位置也定位回去。
 *
 * 为什么放 `list` 库：它与订阅列表缓存同一量级（大、写得少），
 * 而位置库是每次滚动停下都要写的，绝不能把这份大对象塞进去。
 *
 * 容量：最多 [MAX_THREADS] 个串，超出按 [ThreadCacheEntry.savedAt] 淘汰最旧的。
 * 存的是**服务端返回的原文**，不做加工——解析逻辑改了以后旧缓存仍然能用。
 */
class ThreadCacheStore(private val dataStore: DataStore<Preferences>) {

    companion object {
        val KEY_CACHE = stringPreferencesKey("thread_pages_cache")

        /**
         * 保留几个串。
         *
         * 20 个约等于「今天翻过的串」，覆盖绝大多数「刚看完又要点回去」的场景；
         * 单页 ≈ 10 KB，20 个大约 200 KB，写一次十几毫秒，可以接受。
         */
        const val MAX_THREADS = 20

        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            explicitNulls = false
        }
    }

    /**
     * 读出全部快照。
     *
     * 解析放在 [Dispatchers.Default]：20 个串约 200 KB JSON，在主线程解会掉一两帧。
     * 读坏了返回空表——缓存坏了只该「这次没垫上」，不该让进串失败。
     */
    private suspend fun readAll(): List<ThreadCacheEntry> = withContext(Dispatchers.Default) {
        val raw = runCatching { dataStore.data.first()[KEY_CACHE] }.getOrNull()
        if (raw.isNullOrBlank()) return@withContext emptyList()
        runCatching {
            json.decodeFromString<List<ThreadCacheEntry>>(raw)
        }.getOrElse { emptyList() }
    }

    /** 取某个串的快照；没有或读坏都返回 null——缓存坏了不该影响进串。 */
    suspend fun load(tid: Long): ThreadCacheEntry? =
        readAll().firstOrNull { it.tid == tid }

    /**
     * 上一次落盘的「指纹」。进串的流程是「先垫缓存 → 再拉网络页」，
     * 拉到同一页时会再来一次 [save]；内容没变就没必要把整份缓存重写一遍
     * （20 个串约 200 KB，白写一次是几百毫秒的磁盘唤醒）。
     * 只活在本进程内：重启后第一次写照常落盘。
     */
    private var lastSignature: String? = null

    suspend fun save(entry: ThreadCacheEntry) {
        if (entry.tid == 0L) return
        val signature = "${entry.tid}|${entry.page}|${entry.thread.replyCount}|${entry.thread.replies.size}"
        if (signature == lastSignature) return
        val kept = readAll().filterNot { it.tid == entry.tid }
        val merged = (listOf(entry) + kept).take(MAX_THREADS)
        runCatching {
            // 编码同样挪到 Default：20 个串整体重写一次有两三百 KB
            withContext(Dispatchers.Default) {
                json.encodeToString<List<ThreadCacheEntry>>(merged)
            }
        }.onSuccess { encoded ->
            runCatching {
                dataStore.edit { prefs -> prefs[KEY_CACHE] = encoded }
                lastSignature = signature
            }
        }
    }

    suspend fun clear() {
        runCatching { dataStore.edit { prefs -> prefs.remove(KEY_CACHE) } }
    }
}
