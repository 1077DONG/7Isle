package com.qihaodao.xdnmb.data.store

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 本地数据分库（1.3.1a · B1）。
 *
 * ## 为什么要拆
 * 1.3.0f 之前所有本地记录挤在**同一个 Preferences 文件**里。Preferences 的写入是
 * 「整份读出来 → 改一个键 → 整份写回去」，于是：
 *
 * - 「我的发言」按用户要求取消上限后可以到几 MB，而**每次滚动停下**保存阅读位置
 *   都要把这几 MB 重写一遍；
 * - 「订阅列表缓存」同理，进一次串更新一次已读快照，也要重写整份订阅列表。
 *
 * 表现就是应用越用越卡、越用越费电，且与数据量成正比。拆库之后，每次写入只重写
 * **它自己那个文件**，写入频率高的库体积也被控制在很小的范围内。
 *
 * ## 分库依据是「写入频率 × 单次体积」，不是「功能模块」
 * | 库 | 装什么 | 写入时机 | 体积 |
 * |---|---|---|---|
 * | [coreStore] | 设置、饼干、收藏版块、界面位置、各提示已读标记 | 改设置时 | 极小 |
 * | [recordsStore] | 我的发言、浏览历史 | 发帖、进串时 | 中～大（发言无上限） |
 * | [positionStore] | 阅读位置、已读位置 | **每次滚动停下** | 小（几千条量级） |
 * | [feedStore] | 订阅 ID、已订阅串、已读快照、订阅基线、订阅分类 | 进串、订阅变更时 | 小～中 |
 * | [listStore] | 订阅列表缓存 | 只在刷新 / 加载更多时 | 可到几 MB |
 * | [blocksStore] | 各屏蔽名单 | 改屏蔽名单时 | 小 |
 *
 * 关键在于 [positionStore] 与 [listStore] 各自独立：前者写得最勤、后者最大，
 * 放在一起就是前面说的「滚一下重写几 MB」。
 *
 * ## 兼容性
 * 旧版的单文件 `qihaodao.preferences_pb` 正好就是 [coreStore] 的文件名，
 * 所以核心设置类数据**不需要搬迁**。只有四类记录要从旧文件里挪出来，
 * 由 [migrateIfNeeded] 一次性完成，详见该函数的说明。
 */

// ---------------------------------------------------------------- 各库的文件名

private const val FILE_CORE = "qihaodao"
private const val FILE_RECORDS = "qihaodao_records"
private const val FILE_POSITION = "qihaodao_position"
private const val FILE_FEED = "qihaodao_feed"
private const val FILE_LIST = "qihaodao_list"
private const val FILE_BLOCKS = "qihaodao_blocks"

val Context.coreStore: DataStore<Preferences> by preferencesDataStore(name = FILE_CORE)
val Context.recordsStore: DataStore<Preferences> by preferencesDataStore(name = FILE_RECORDS)
val Context.positionStore: DataStore<Preferences> by preferencesDataStore(name = FILE_POSITION)
val Context.feedStore: DataStore<Preferences> by preferencesDataStore(name = FILE_FEED)
val Context.listStore: DataStore<Preferences> by preferencesDataStore(name = FILE_LIST)
val Context.blocksStore: DataStore<Preferences> by preferencesDataStore(name = FILE_BLOCKS)

/**
 * 一组本地库。导入导出要跨库读写，各处按**键名**路由，见 [of]。
 */
class StoreSet(
    val core: DataStore<Preferences>,
    val records: DataStore<Preferences>,
    val position: DataStore<Preferences>,
    val feed: DataStore<Preferences>,
    val list: DataStore<Preferences>,
    val blocks: DataStore<Preferences>,
) {

    val all: List<DataStore<Preferences>> = listOf(core, records, position, feed, list, blocks)

    /** 某个键该写进哪个库。不认识的一律进核心库（新键多是设置项）。 */
    fun of(key: String): DataStore<Preferences> = when (key) {
        in StoreFiles.RECORD_KEYS -> records
        in StoreFiles.POSITION_KEYS -> position
        in StoreFiles.FEED_KEYS -> feed
        in StoreFiles.LIST_KEYS -> list
        in StoreFiles.BLOCK_KEYS -> blocks
        else -> core
    }

    /**
     * 把六个库的全部键并成一份快照。
     *
     * 各库键名互不重叠（见 [StoreFiles] 的分组），所以直接叠加没有覆盖问题。
     * 导入导出只在这份快照上做判断，不必关心数据具体躺在哪个文件里。
     */
    suspend fun snapshot(): Map<Preferences.Key<*>, Any> {
        val out = LinkedHashMap<Preferences.Key<*>, Any>()
        all.forEach { out.putAll(it.data.first().asMap()) }
        return out
    }
}

/**
 * 键名分组。**改名时必须同步 [StoreSet.of] 与各仓库的 companion**，
 * 否则迁移会把键分到错误的库里，表现为「升级后记录不见了」。
 */
object StoreFiles {

    /** 我的发言、浏览历史、发新串草稿：跟着用户操作走，可能很大。 */
    val RECORD_KEYS = setOf(
        "my_posts",
        "visited_threads",
        "new_thread_draft",
    )

    /** 阅读位置：写入最频繁（每次滚动停下），必须单独一个文件。 */
    val POSITION_KEYS = setOf(
        "last_read_positions",
        "last_read_positions_v2",
    )

    /** 订阅相关的轻量状态。订阅 ID 也放这里：它与订阅列表互为因果，导入导出成对处理。 */
    val FEED_KEYS = setOf(
        "feed_uuid",
        "subscribed_tids",
        "feed_seen_reply_count",
        "feed_baseline_reply_count",
        "sub_groups",
        "sub_ties",
        "muted_tids",
        "group_default_index",
    )

    /**
     * 大块缓存：只在「翻页 / 刷新」时写，单键可能到几 MB。
     * 订阅列表缓存与串正文缓存同属一类，放同一个文件（1.3.1e 加入后者）。
     */
    val LIST_KEYS = setOf(
        "feed_list_cache",
        "thread_pages_cache",
    )

    /**
     * 屏蔽名单。后两个是 1.0.x 的旧键，`BlockStore` 读取时还要拿它们做一次迁移，
     * 所以必须跟着一起搬，留在核心库里读不到。
     */
    val BLOCK_KEYS = setOf(
        "blocked_threads",
        "blocked_cookies",
        "blocked_boards_by_timeline",
        "timeline_source_boards",
        "blocked_boards",
        "timeline_block_filter",
    )

    /** 迁移完成标记，写在核心库。 */
    private val KEY_SPLIT_DONE = booleanPreferencesKey("store_split_v1_done")

    /** 迁移前留的旧文件副本，最多保留几份。 */
    private const val BACKUP_KEEP = 2

    /**
     * 把旧版单文件里的记录搬进各自的库。**幂等**，每次启动都可以调。
     *
     * 顺序刻意写成「先写新库 → 校验到位 → 再删旧键」：
     * 任何一步崩掉，旧键都还在，下次启动重跑即可，不会丢数据。
     *
     * 写新库时用**「新库里还没有这个键才写」**而不是无条件覆盖：
     * 万一上次迁移删完旧键、还没来得及打标记就崩了，这期间用户新产生的记录
     * 已经在正确的库里，无条件覆盖会把它们冲掉。
     *
     * 真正的数据丢失只可能来自「键分到了错误的库」这种代码 bug，所以动旧键之前
     * 先把整个 `qihaodao.preferences_pb` 原样复制一份，落在
     * `filesDir/store-migration/`，保留 [BACKUP_KEEP] 份。
     *
     * 失败不阻断启动：异常写进崩溃记录，下次启动重试。
     */
    suspend fun migrateIfNeeded(context: Context) {
        val core = context.coreStore
        if (core.data.first()[KEY_SPLIT_DONE] == true) return

        val source = core.data.first()
        val groups = listOf(
            context.recordsStore to RECORD_KEYS,
            context.positionStore to POSITION_KEYS,
            context.feedStore to FEED_KEYS,
            context.listStore to LIST_KEYS,
            context.blocksStore to BLOCK_KEYS,
        )

        // 这次真的要搬东西了，先把旧文件整体复制一份
        val moving = groups.any { (_, keys) -> source.asMap().keys.any { it.name in keys } }
        if (moving) runCatching { backupLegacyFile(context) }

        val copied = ArrayList<Preferences.Key<*>>()
        groups.forEach { (target, keys) ->
            val payload = source.asMap().filterKeys { it.name in keys }
            if (payload.isEmpty()) return@forEach
            target.edit { prefs ->
                payload.forEach { (key, value) ->
                    if (key !in prefs) prefs.putRaw(key, value)
                }
            }
            // 校验：目标库里真有这个键了，才允许删旧键
            val written = target.data.first()
            payload.keys.filter { it in written }.forEach { copied += it }
        }

        if (copied.isNotEmpty()) {
            core.edit { prefs -> copied.forEach { prefs.remove(it) } }
        }
        core.edit { it[KEY_SPLIT_DONE] = true }
    }

    /**
     * 复制旧版单文件。失败不抛：备份是加保险，不是迁移的前提。
     */
    private fun backupLegacyFile(context: Context) {
        val legacy = File(File(context.filesDir, "datastore"), "$FILE_CORE.preferences_pb")
        if (!legacy.exists()) return
        val dir = File(context.filesDir, "store-migration")
        if (!dir.exists()) dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        legacy.copyTo(File(dir, "qihaodao-$stamp.preferences_pb"), overwrite = true)
        dir.listFiles()?.sortedByDescending { it.name }?.drop(BACKUP_KEEP)?.forEach { it.delete() }
    }
}

/**
 * Preferences 的键带类型，跨库搬运时原样连同值一起搬，不重新推断类型。
 *
 * 写成**顶层**扩展函数而不是 [StoreFiles] 的成员：成员扩展函数的可见性
 * 依赖接收者是否在作用域内，[StoreSet] 与 `BackupStore` 都调不到。
 */
@Suppress("UNCHECKED_CAST")
internal fun MutablePreferences.putRaw(key: Preferences.Key<*>, value: Any) {
    set(key as Preferences.Key<Any>, value)
}
