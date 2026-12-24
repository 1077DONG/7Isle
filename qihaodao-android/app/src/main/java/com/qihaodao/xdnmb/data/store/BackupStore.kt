package com.qihaodao.xdnmb.data.store

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.qihaodao.xdnmb.data.model.BlockedBoard
import com.qihaodao.xdnmb.data.model.BlockedCookie
import com.qihaodao.xdnmb.data.model.BlockedThread
import com.qihaodao.xdnmb.data.model.CookieProfile
import com.qihaodao.xdnmb.data.model.FavoriteBoard
import com.qihaodao.xdnmb.data.model.LocalPostRecord
import com.qihaodao.xdnmb.data.model.VisitedThread
import com.qihaodao.xdnmb.ui.content.KaomojiCatalog
import com.qihaodao.xdnmb.ui.common.GuideHints
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 本地使用信息的导入 / 导出（1.2.2a · 批次 10）。
 *
 * ## 为什么直接操作 DataStore 的原始键
 * 各项本地记录分散在 [SettingsStore] / [HistoryStore] / [BlockStore] / [CookieStore] 四处，
 * 每处的键都是 private。若把「读出来 / 写回去」分别加进四个仓库，会多出四套几乎相同的代码，
 * 而且以后新增一个键就必然忘记同步一处。这里改成**按键名统一处理**：
 * 导出时把 Preferences 里现有的键**全部**倒出来，导入时按键名查规则表。
 * 新增的键即使没进规则表，也会落到「本地没有才填」这条安全兜底上。
 *
 * ## 1.3.1a 分库之后（重要）
 * 本地数据拆成了六个库（见 [StoreFiles]），但**备份文件格式不变**：
 * 导出时用 [StoreSet.snapshot] 把六个库并成一份键值表，导入时再按
 * [StoreSet.of] 把每个键路由回它该在的库。这样既不用改文件格式
 * （旧备份照常能导入），也不必让每个仓库各写一套导入逻辑。
 *
 * 唯一的例外是写法：原来整份融合在一个 `edit {}` 里，现在按库分成几段。
 * 各段之间**没有数据依赖**（唯一的联动是订阅 ID 与已订阅串，两者同库），
 * 所以拆开不改变合并语义。
 *
 * ## 文件格式
 * 单个 JSON 文件（`qihaodao.backup`），人可读、可手改。每个键记了类型，
 * 因为 DataStore 的键是**带类型**的：同一个名字用 int 键和 long 键写进去是两条互不相干的记录，
 * 只存裸值的话导入时会写错类型，读的时候就成了「设过但读不到」。
 *
 * ## 安全红线
 * 文件里**含饼干**（userhash，等同账号凭据）。导出界面与文件内都要有醒目警示，
 * 且导出前二次确认。
 */
class BackupStore(
    private val context: Context,
    private val stores: StoreSet,
    private val appVersion: String,
) {

    companion object {
        const val SCHEMA = "qihaodao.backup"

        /** 文件格式版本。读到不认识的版本要明确拒绝，不猜。 */
        const val VERSION = 1

        private val json = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            isLenient = true
            explicitNulls = false
        }

        /** 导出文件名：`七号岛-备份-20261016-1430.json` */
        fun suggestFileName(now: Long = System.currentTimeMillis()): String {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(now))
            return "七号岛-备份-$stamp.json"
        }

        // ---- 键名。与各仓库 companion 里的字面量一一对应，改名时两边都要动 ----

        private const val K_COOKIES = "cookies"
        private const val K_ACTIVE_COOKIE = "active_read_cookie"
        private const val K_FEED_UUID = "feed_uuid"

        private const val K_VISITED = "visited_threads"
        private const val K_MY_POSTS = "my_posts"
        private const val K_SUBSCRIBED = "subscribed_tids"
        private const val K_LAST_READ = "last_read_positions"
        private const val K_LAST_READ_V2 = "last_read_positions_v2"
        private const val K_FEED_SEEN = "feed_seen_reply_count"
        private const val K_FEED_BASELINE = "feed_baseline_reply_count"
        private const val K_FEED_CACHE = "feed_list_cache"

        /** 订阅分类（1.3.1a）：分类本身与「哪一串归哪一类」。 */
        private const val K_SUB_GROUPS = "sub_groups"
        private const val K_SUB_TIES = "sub_ties"
        /** 静音新回应的串（1.3.9）：跟订阅一起导出，导入时合并。 */
        private const val K_MUTED = "muted_tids"

        private const val K_FAVORITE_BOARDS = "favorite_boards"
        private const val K_BLOCKED_THREADS = "blocked_threads"
        private const val K_BLOCKED_COOKIES = "blocked_cookies"
        private const val K_BLOCKED_BOARDS = "blocked_boards_by_timeline"
        private const val K_SOURCE_BOARDS = "timeline_source_boards"

        /** 自建颜文字与收藏（1.3.4）。 */
        private const val K_KAOMOJI_CUSTOM = "kaomoji_custom"
        private const val K_KAOMOJI_FAVORITES = "kaomoji_favorites"

        /**
         * 偏好设置：**只有用户勾选「一并导入」时才覆盖本机**。
         * 不勾选时只做「本地空缺才填」，免得把另一台机器的偏好带过来。
         */
        private val SETTING_KEYS = setOf(
            "theme_mode", "font_scale", "show_images", "image_load_mode", "images_wifi_only",
            "default_name", "default_email", "watermark", "cdn_base",
            "last_board_id", "last_board_name", "reply_inline",
            // 发送前选择饼干（#2）：新键，跟着偏好设置走；旧 reply_inline 不复用。
            SettingsStore.CHOOSE_COOKIE_BEFORE_SEND_KEY,
            // 五套配色（#3）：新键，默认海青；跟着偏好设置走，非法值读取时回落海青。
            SettingsStore.THEME_PALETTE_KEY,
            // 功能提示总开关（#10）：新键，默认开；归偏好设置，导入时只在勾选覆盖本机时覆盖。
            SettingsStore.GUIDE_HINTS_ENABLED_KEY,
        )

        /** 「已看过提示」类：只要有一边看过就算看过，取或。 */
        private val SEEN_FLAG_KEYS = setOf(
            "seen_tips", "seen_guide", "feed_full_load_hint_dismissed",
            "backup_hint_dismissed", "thread_hint_dismissed",
        )

        /**
         * 不导入的键：
         * - `feed_list_cache` 是服务端列表的镜像，导入没有意义，还可能拉进过期列表；
         * - `blocked_boards` / `timeline_block_filter` 是 1.0.x 的旧键，只供读取时迁移一次；
         * - 1.2.2b 的 `last_post_cookie_id` 与 `ui_*` 是**本机主键与本机视角**：
         *   另一台机器的饼干 id 在这台机器上指向不到任何记录，页面位置也只对那台机器成立；
         * - `whats_new_seen` 是旧版「本版新增」卡片的已看版本号（#10 已删掉那张卡，不再写入）；
         *   旧备份里若还带着它，一律跳过。
         */
        private val SKIP_KEYS = setOf(
            K_FEED_CACHE, "blocked_boards", "timeline_block_filter",
            "last_post_cookie_id", "ui_last_tab", "ui_last_library_tab",
            "ui_scroll_positions", "whats_new_seen",
            // 发新串草稿是半成品：搬到另一台机器上接着写没有意义，
            // 还会把那台机器自己没写完的东西顶掉（1.3.1b）
            "new_thread_draft",
            // 串正文缓存是服务端内容的镜像（1.3.1e）。搬过去只会撑大文件，
            // 对方下次进串反正要刷新
            "thread_pages_cache",
            // 「本地数据已拆库」的内部标记（1.3.1a）：每台机器开机时自己会做，
            // 不属于用户资料，带出去只会让文件多一行看不懂的东西
            "store_split_v1_done",
            // 「上次看到的更新提示回应数」（1.3.2）：只是本机的比较基线。
            // 换台机器重新建一次基线更合理——搬过去会让对方莫名其妙少一次提示
            "update_marker_count",
            // 已提示过的版本也是本机状态（1.3.22）：跟着备份搬过去会吞掉另一台机器的提示
            "update_notified_version_code", "update_notified_version_name",
            "update_last_announcement_id",
            "update_pending_install",
        )

        /**
         * 阅读位置原先按 300 条截断（1.3.1a 取消）。
         * 位置库是独立的文件、写入最频繁，条数不再需要封顶。
         */

        /** 某个导出范围对应的本地键（键名常量是私有的，只能在类内映射）。 */
        fun keysOf(group: ExportGroup): Set<String> = when (group) {
            ExportGroup.COOKIES -> setOf(K_COOKIES, K_ACTIVE_COOKIE)
            ExportGroup.MY_POSTS -> setOf(K_MY_POSTS)
            ExportGroup.SUBSCRIPTIONS ->
                setOf(K_SUBSCRIBED, K_FEED_UUID, K_SUB_GROUPS, K_SUB_TIES, K_MUTED)
            ExportGroup.VISITED -> setOf(K_VISITED)
            ExportGroup.FAVORITE_BOARDS -> setOf(K_FAVORITE_BOARDS)
            ExportGroup.BLOCKED_THREADS -> setOf(K_BLOCKED_THREADS)
            ExportGroup.BLOCKED_BOARDS -> setOf(K_BLOCKED_BOARDS, K_SOURCE_BOARDS)
            ExportGroup.BLOCKED_COOKIES -> setOf(K_BLOCKED_COOKIES)
            ExportGroup.READ_MARKS -> setOf(K_LAST_READ, K_LAST_READ_V2, K_FEED_SEEN, K_FEED_BASELINE)
            ExportGroup.KAOMOJI -> setOf(K_KAOMOJI_CUSTOM, K_KAOMOJI_FAVORITES)
        }

        /**
         * 某个键是否**任何范围都不带**（服务端镜像、内部标记、本机主键）。
         *
         * 只给自检用：勾选范围是「取消某几项就排除它们的键」，万一有键既不属于任何
         * 范围、也不在 [SKIP_KEYS] 里，它就会不管用户怎么勾都被带出去。
         */
        fun isAlwaysSkipped(key: String): Boolean = key in SKIP_KEYS

        /** 自检用：某个键是否属于「偏好设置」（导入时只在勾选覆盖本机时覆盖，不勾选只补空缺）。 */
        fun isSettingKey(key: String): Boolean = key in SETTING_KEYS
    }

    // ------------------------------------------------------------------ 文件结构

    @Serializable
    data class BackupFile(
        val schema: String = SCHEMA,
        val version: Int = VERSION,
        val exportedAt: Long = 0L,
        val appVersion: String = "",
        val prefs: Map<String, PrefEntry> = emptyMap(),
    )

    /** 一个键。`type` ∈ bool / int / long / float / string，`value` 一律以文本承载。 */
    @Serializable
    data class PrefEntry(val type: String, val value: String)

    /** 导入前的预览：这份备份**会往本机加多少东西**。 */
    data class Preview(
        val exportedAt: Long = 0L,
        val appVersion: String = "",
        val cookies: Int = 0,
        /** 备份里与本机重复（同一块饼干）的条数，不会被重复添加（1.2.2b） */
        val cookiesExisting: Int = 0,
        val subscriptions: Int = 0,
        val visited: Int = 0,
        val myPosts: Int = 0,
        val favoriteBoards: Int = 0,
        val blockedThreads: Int = 0,
        val blockedBoards: Int = 0,
        val blockedCookies: Int = 0,
        val readPositions: Int = 0,
        val feedSeen: Int = 0,
        /** 备份里新增的自建颜文字条数（1.3.4b，按归一化内容判重） */
        val kaomoji: Int = 0,
        /** 备份里新增的颜文字收藏条数 */
        val kaomojiFavorites: Int = 0,
        /** 备份里的订阅 ID；本机已有且不同则为 [feedIdDiffers] */
        val feedId: String = "",
        val feedIdDiffers: Boolean = false,
        /** 本版本不认识的键名，只提示、不写入 */
        val unknownKeys: List<String> = emptyList(),
    )

    /** 导入结果，逐项回报，便于用户核对。 */
    data class Result(
        val cookiesAdded: Int = 0,
        /** 与本机相同、没有重复添加的饼干条数（1.2.2b） */
        val cookiesMerged: Int = 0,
        val cookiesDropped: Int = 0,
        val subscriptionsAdded: Int = 0,
        val visitedAdded: Int = 0,
        val myPostsAdded: Int = 0,
        val favoriteBoardsAdded: Int = 0,
        val blockedThreadsAdded: Int = 0,
        val blockedBoardsAdded: Int = 0,
        val blockedCookiesAdded: Int = 0,
        val readPositionsUpdated: Int = 0,
        val feedSeenUpdated: Int = 0,
        val settingsApplied: Boolean = false,
        val snapshotPath: String? = null,
        val notices: List<String> = emptyList(),
    )

    // ------------------------------------------------------------------ 导出

    /**
     * 导出范围（1.3.1d，需求第 7 条）。
     *
     * 为什么默认只勾「饼干 / 我的发言 / 订阅」：换机的第一诉求是**换个设备接着用**，
     * 这三样丢不得；其余都是本机的阅读痕迹，别人拿到也没用，默认不带出去，
     * 文件更小、也少一分泄露面。
     *
     * 归属关系写在 [keys] 里，**不要按固定顺序硬编码键名**：
     * 以后新增一个键忘了归类时，[export] 的策略是「不在任何被排除的组里就照常导出」，
     * 于是新键默认会被带走——比默认丢掉更安全。
     */
    enum class ExportGroup(val label: String, val detail: String, val defaultChecked: Boolean) {
        COOKIES("饼干", "含当前使用中的那一块，等同于账号凭据", true),
        MY_POSTS("我的发言", "您发过的串与回应记录", true),
        SUBSCRIPTIONS("订阅", "订阅列表、订阅 ID、订阅分类", true),
        VISITED("浏览历史", "看过哪些串，以及看过的时间", false),
        FAVORITE_BOARDS("收藏版块", "版块切换列表里置顶的那些", false),
        BLOCKED_THREADS("屏蔽的串", "从列表里隐去的串", false),
        BLOCKED_BOARDS("屏蔽的版块", "时间线里不显示的来源版块", false),
        BLOCKED_COOKIES("屏蔽的饼干", "不看其发言的饼干码", false),
        READ_MARKS("阅读位置与已读快照", "看到哪一楼、订阅的 +N 计数基线", false),
        // 自建颜文字与收藏不默认带走（1.3.4d 按用户要求改回不勾选）：
        // 它们体积小、也不是换机必带的东西，默认勾上反而让「导出」变得不清楚自己带走了什么。
        // 需要时手动勾选即可。1.3.4 之前的备份文件里没有这两项，勾了也只是空。
        KAOMOJI("颜文字", "自己添加的颜文字与收藏（1.3.4及之后的版本支持）", false),
        ;
    }

    /**
     * 把勾选的本地记录打成一份备份文本（六个库并成一份）。
     *
     * 两个过滤：
     * 1. [SKIP_KEYS] 里的键**一律不导出**——其中最要紧的是 `feed_list_cache`，
     *    它是服务端列表的镜像，一条键就能顶几 MB，之前每份备份都把它整段抄走；
     * 2. 未勾选的范围对应的键。
     *
     * 偏好设置（主题、字号、图片设置）不受勾选控制：体积只有几百字节，
     * 而且新设备第一次打开就靠它决定观感，缺了反而奇怪。
     */
    suspend fun export(groups: Set<ExportGroup> = ExportGroup.values().toSet()): String {
        val prefs = stores.snapshot()
        val excluded = ExportGroup.values()
            .filterNot { it in groups }
            .flatMap { keysOf(it) }
            .toSet()
        val file = BackupFile(
            exportedAt = System.currentTimeMillis(),
            appVersion = appVersion,
            prefs = prefs.entries
                .filter { it.key.name !in excluded && it.key.name !in SKIP_KEYS }
                .associate { it.key.name to entryOf(it.value) },
        )
        return json.encodeToString(file)
    }

    private fun entryOf(value: Any): PrefEntry = when (value) {
        is Boolean -> PrefEntry("bool", value.toString())
        is Int -> PrefEntry("int", value.toString())
        is Long -> PrefEntry("long", value.toString())
        is Float -> PrefEntry("float", value.toString())
        else -> PrefEntry("string", value.toString())
    }

    // ------------------------------------------------------------------ 解析

    /**
     * 解析备份文本。格式不对时抛 [IllegalArgumentException]，由界面把原因显示给用户。
     */
    fun parse(text: String): BackupFile {
        val file = try {
            json.decodeFromString<BackupFile>(text.trim())
        } catch (t: Throwable) {
            throw IllegalArgumentException("这个文件不是七号岛的备份，或内容已损坏")
        }
        if (file.schema != SCHEMA) {
            throw IllegalArgumentException("这个文件不是七号岛的备份")
        }
        if (file.version > VERSION) {
            throw IllegalArgumentException(
                "备份文件的格式版本为 ${file.version}，高于本版本支持的 $VERSION；" +
                    "请先升级七号岛再导入",
            )
        }
        return file
    }

    // ------------------------------------------------------------------ 预览

    /** 算出这份备份会带来的增量。不写任何数据。 */
    suspend fun preview(text: String): Preview {
        val file = parse(text)
        val local = stores.snapshot().entries.associate { it.key.name to it.value }
        val p = file.prefs

        val localCookieList = decodeList<CookieProfile>(local[K_COOKIES]?.toString())
        // 判重按凭据本身（userHash），不按本机生成的 id —— 否则同一块饼干会被算成新的（1.2.2b）。
        val incomingCookies = importedCookies(p)
        val cookiesExisting = incomingCookies.count { incoming ->
            localCookieList.any { sameCookie(it, incoming) }
        }
        val newCookies = (localCookieList.size + incomingCookies.size - cookiesExisting)
            .coerceAtMost(CookieStore.MAX_COOKIES)

        val localSubs = decodeList<Long>(local[K_SUBSCRIBED]?.toString()).toSet()
        val subscriptions = importedIds(p, K_SUBSCRIBED).minus(localSubs)
        val localTids = decodeList<VisitedThread>(local[K_VISITED]?.toString())
            .map { it.tid }.toSet()
        val visited = importedList<VisitedThread>(p, K_VISITED).count { it.tid !in localTids }
        val localPosts = decodeList<LocalPostRecord>(local[K_MY_POSTS]?.toString())
        val myPosts = importedList<LocalPostRecord>(p, K_MY_POSTS)
            .count { rec -> localPosts.none { samePostRecord(it, rec) } }
        val localFavorites = decodeList<FavoriteBoard>(local[K_FAVORITE_BOARDS]?.toString())
            .map { it.id }.toSet()
        val favorites = importedList<FavoriteBoard>(p, K_FAVORITE_BOARDS)
            .count { it.id !in localFavorites }
        val localBlocked = decodeList<BlockedThread>(local[K_BLOCKED_THREADS]?.toString())
            .map { it.tid }.toSet()
        val blockedThreads = importedList<BlockedThread>(p, K_BLOCKED_THREADS)
            .count { it.tid !in localBlocked }
        val blockedBoards = importedScopes(p, K_BLOCKED_BOARDS)
            .values.sumOf { it.size }
        val localCookieHash = decodeList<BlockedCookie>(local[K_BLOCKED_COOKIES]?.toString())
            .map { it.userHash.lowercase() }.toSet()
        val blockedCookies = importedList<BlockedCookie>(p, K_BLOCKED_COOKIES)
            .count { it.userHash.isNotBlank() && it.userHash.lowercase() !in localCookieHash }
        val localKaoKeys = decodeList<KaomojiCustom>(local[K_KAOMOJI_CUSTOM]?.toString())
            .map { KaomojiCatalog.normalize(it.text) }.toSet()
        val kaomoji = importedList<KaomojiCustom>(p, K_KAOMOJI_CUSTOM)
            .count { it.text.isNotBlank() && KaomojiCatalog.normalize(it.text) !in localKaoKeys }
        val localFavKeys = decodeList<String>(local[K_KAOMOJI_FAVORITES]?.toString()).toSet()
        val kaomojiFavorites = importedList<String>(p, K_KAOMOJI_FAVORITES)
            .count { it.isNotBlank() && it !in localFavKeys }
        val localFeedId = local[K_FEED_UUID]?.toString().orEmpty()
        val backupFeedId = p[K_FEED_UUID]?.value.orEmpty()

        return Preview(
            exportedAt = file.exportedAt,
            appVersion = file.appVersion,
            cookies = newCookies,
            cookiesExisting = cookiesExisting,
            subscriptions = subscriptions.size,
            visited = visited,
            myPosts = myPosts,
            favoriteBoards = favorites,
            blockedThreads = blockedThreads,
            blockedBoards = blockedBoards,
            blockedCookies = blockedCookies,
            readPositions = importedMap(p, K_LAST_READ_V2).size,
            feedSeen = importedIntMap(p, K_FEED_SEEN).size,
            kaomoji = kaomoji,
            kaomojiFavorites = kaomojiFavorites,
            feedId = backupFeedId,
            feedIdDiffers = localFeedId.isNotBlank() && backupFeedId.isNotBlank() &&
                localFeedId != backupFeedId,
            unknownKeys = p.keys.filterNot { it in KNOWN_KEYS }.sorted(),
        )
    }

    private val KNOWN_KEYS: Set<String> = SETTING_KEYS + SEEN_FLAG_KEYS + SKIP_KEYS + setOf(
        K_COOKIES, K_ACTIVE_COOKIE, K_FEED_UUID, K_VISITED, K_MY_POSTS, K_SUBSCRIBED,
        K_LAST_READ, K_LAST_READ_V2, K_FEED_SEEN, K_FEED_BASELINE, K_FEED_CACHE,
        K_SUB_GROUPS, K_SUB_TIES, K_MUTED,
        K_FAVORITE_BOARDS, K_BLOCKED_THREADS, K_BLOCKED_COOKIES, K_BLOCKED_BOARDS,
        K_SOURCE_BOARDS, "seen_notice_date", "terms_version",
        K_KAOMOJI_CUSTOM, K_KAOMOJI_FAVORITES,
        SettingsStore.SEEN_GUIDE_HINTS_KEY,
    )

    // ------------------------------------------------------------------ 导入（融合）

    /**
     * 把备份**融合**进本机（不取代）。
     *
     * [applySettings] 为 true 时偏好设置会被备份里的值覆盖，否则只在本地空缺处补。
     * 动手之前先静默存一份本地快照，出问题能回去。
     */
    suspend fun merge(text: String, applySettings: Boolean): Result {
        val file = parse(text)
        val p = file.prefs
        val snapshot = runCatching { writeSnapshot() }.getOrNull()
        val notices = ArrayList<String>()
        var settingsApplied = false

        var cookiesAdded = 0
        var cookiesMerged = 0
        var cookiesDropped = 0
        var subsAdded = 0
        var visitedAdded = 0
        var myPostsAdded = 0
        var favoritesAdded = 0
        var blockedThreadsAdded = 0
        var blockedBoardsAdded = 0
        var blockedCookiesAdded = 0
        var readUpdated = 0
        var feedSeenUpdated = 0
        var kaomojiAdded = 0
        var favoriteAdded = 0

        // 合并逻辑本身不关心数据躺在哪个库（1.3.1a 分库）：把六个库并成一份内存副本，
        // 在副本上照原样运算，最后只把**真正变了的键**按归属路由回各自的库。
        // 这样合并语义与分库之前逐字一致，不必为每个库各写一套，也不会漏掉某个键。
        val beforeAll = stores.snapshot()
        val working = mutablePreferencesOf()
        beforeAll.forEach { (key, value) -> working.putRaw(key, value) }

        fun mergeInto(prefs: MutablePreferences) {
            // ---- 饼干：按**凭据本身**并集 ----
            //
            // 判重比的是 userHash（见 sameCookie）：id 是本机生成的，
            // 同一块饼干在两台机器上 id 不同，按 id 判重会导致「导入后饼干重复出现」。
            // 具体算法抽在 mergeCookies 里，便于单测。
            run {
                val current = decodeList<CookieProfile>(prefs.rawString(K_COOKIES))
                val result = mergeCookies(
                    local = current,
                    incoming = importedCookies(p),
                    limit = CookieStore.MAX_COOKIES,
                    activeIncomingId = p[K_ACTIVE_COOKIE]?.value.orEmpty(),
                )
                cookiesAdded = result.added
                cookiesMerged = result.sameCount
                cookiesDropped = result.dropped
                if (cookiesAdded > 0 || cookiesMerged > 0) {
                    prefs[stringPreferencesKey(K_COOKIES)] = encode(result.merged)
                }

                // ---- 活动饼干：指向本机真实存在的那条 ----
                // 只写备份里的 id 是不够的：那块饼干可能因为「与本机重复」被合并掉了，
                // 于是这个 id 指向一条不存在的记录，表现成「使用中的饼干凭空消失」。
                run {
                    val key = stringPreferencesKey(K_ACTIVE_COOKIE)
                    if (prefs[key].isNullOrBlank()) {
                        result.activeId?.let { prefs[key] = it }
                    }
                }
            }

            // ---- 订阅 ID：本机没有、或本机从未订阅过任何串时才采用备份的 ----
            //      后者是换机的常见情形：新机器打开过订阅页就生成了一个空 ID，
            //      此时采用备份里的那份才拿得到原来的订阅列表。
            run {
                val key = stringPreferencesKey(K_FEED_UUID)
                val localId = prefs[key]
                val backupId = p[K_FEED_UUID]?.value.orEmpty()
                val localUsed = decodeList<Long>(prefs.rawString(K_SUBSCRIBED)).isNotEmpty()
                when {
                    backupId.isBlank() -> Unit
                    localId.isNullOrBlank() || !localUsed -> {
                        prefs[key] = backupId
                        notices += "已采用备份中的订阅 ID；请到订阅页下拉刷新以载入该订阅列表。"
                    }
                    localId != backupId -> notices +=
                        "备份里的订阅 ID 与本机不同（${shortId(backupId)}），未替换；" +
                            "若要改用那一份，请在「设置」中手动填入。"
                }
            }

            // ---- 订阅：并集 ----
            run {
                val current = decodeList<Long>(prefs.rawString(K_SUBSCRIBED)).toMutableSet()
                val before = current.size
                current.addAll(importedIds(p, K_SUBSCRIBED))
                if (current.size != before) {
                    subsAdded = current.size - before
                    prefs[stringPreferencesKey(K_SUBSCRIBED)] =
                        encode(current.take(2000))
                }
            }

            // ---- 浏览历史：同一串保留时间较新的，按时间倒序，截断到 200 ----
            run {
                val map = LinkedHashMap<Long, VisitedThread>()
                decodeList<VisitedThread>(prefs.rawString(K_VISITED)).forEach { map[it.tid] = it }
                val before = map.size
                importedList<VisitedThread>(p, K_VISITED).forEach { incoming ->
                    val old = map[incoming.tid]
                    if (old == null || incoming.visitedAt > old.visitedAt) map[incoming.tid] = incoming
                }
                visitedAdded = (map.size - before).coerceAtLeast(0)
                val merged = map.values
                    .sortedByDescending { it.visitedAt }
                    .take(HistoryStore.MAX_VISITED)
                prefs[stringPreferencesKey(K_VISITED)] = encode(merged)
            }

            // ---- 我的发言：同一楼号（或同一内容+时间）只留一条 ----
            run {
                val merged = ArrayList<LocalPostRecord>()
                val seen = HashSet<String>()
                fun keyOf(r: LocalPostRecord) =
                    if (r.id != 0L) "id:${r.id}" else "c:${r.timestamp}|${r.content}"
                decodeList<LocalPostRecord>(prefs.rawString(K_MY_POSTS)).forEach {
                    if (seen.add(keyOf(it))) merged.add(it)
                }
                val before = merged.size
                importedList<LocalPostRecord>(p, K_MY_POSTS).forEach {
                    if (seen.add(keyOf(it))) merged.add(it)
                }
                myPostsAdded = merged.size - before
                // 不截断（1.3.0f）：导入与日常写入同一口径，发言记录无上限
                prefs[stringPreferencesKey(K_MY_POSTS)] = encode(
                    merged.sortedByDescending { it.timestamp },
                )
            }

            // ---- 收藏版块 / 屏蔽单串：并集 ----
            run {
                val map = LinkedHashMap<Long, FavoriteBoard>()
                decodeList<FavoriteBoard>(prefs.rawString(K_FAVORITE_BOARDS)).forEach { map[it.id] = it }
                val before = map.size
                importedList<FavoriteBoard>(p, K_FAVORITE_BOARDS).forEach { map.putIfAbsent(it.id, it) }
                favoritesAdded = map.size - before
                if (favoritesAdded > 0) {
                    prefs[stringPreferencesKey(K_FAVORITE_BOARDS)] = encode(map.values.toList())
                }
            }

            run {
                val map = LinkedHashMap<Long, BlockedThread>()
                decodeList<BlockedThread>(prefs.rawString(K_BLOCKED_THREADS)).forEach { map[it.tid] = it }
                val before = map.size
                importedList<BlockedThread>(p, K_BLOCKED_THREADS).forEach { incoming ->
                    val old = map[incoming.tid]
                    if (old == null || incoming.blockedAt > old.blockedAt) map[incoming.tid] = incoming
                }
                blockedThreadsAdded = (map.size - before).coerceAtLeast(0)
                if (blockedThreadsAdded > 0) {
                    prefs[stringPreferencesKey(K_BLOCKED_THREADS)] =
                        encode(map.values.take(BlockStore.MAX_BLOCKED_THREADS))
                }
            }

            // ---- 屏蔽的饼干：按 userHash 并集（1.2.2b） ----
            run {
                val map = LinkedHashMap<String, BlockedCookie>()
                decodeList<BlockedCookie>(prefs.rawString(K_BLOCKED_COOKIES))
                    .forEach { map[it.userHash.lowercase()] = it }
                val before = map.size
                importedList<BlockedCookie>(p, K_BLOCKED_COOKIES).forEach { incoming ->
                    if (incoming.userHash.isBlank()) return@forEach
                    map.putIfAbsent(incoming.userHash.lowercase(), incoming)
                }
                blockedCookiesAdded = map.size - before
                if (blockedCookiesAdded > 0) {
                    prefs[stringPreferencesKey(K_BLOCKED_COOKIES)] =
                        encode(map.values.take(BlockStore.MAX_BLOCKED_COOKIES))
                }
            }

            // ---- 按时间线分桶的版块屏蔽：逐桶并集 ----
            run {
                val scopes = LinkedHashMap<String, List<BlockedBoard>>()
                decodeScopes(prefs.rawString(K_BLOCKED_BOARDS)).forEach { (k, v) -> scopes[k] = v }
                importedScopes(p, K_BLOCKED_BOARDS).forEach { (scope, incoming) ->
                    val map = LinkedHashMap<Long, BlockedBoard>()
                    scopes[scope].orEmpty().forEach { map[it.id] = it }
                    val before = map.size
                    incoming.forEach { board ->
                        val old = map[board.id]
                        if (old == null || board.blockedAt > old.blockedAt) map[board.id] = board
                    }
                    blockedBoardsAdded += (map.size - before).coerceAtLeast(0)
                    scopes[scope] = map.values.toList()
                }
                if (blockedBoardsAdded > 0) {
                    prefs[stringPreferencesKey(K_BLOCKED_BOARDS)] = encode(scopes)
                }
            }

            // ---- 时间线来源版块候选：逐桶并集 ----
            run {
                val map = LinkedHashMap<String, List<Long>>()
                decodeLongMap(prefs.rawString(K_SOURCE_BOARDS)).forEach { (k, v) -> map[k] = v }
                var changed = false
                importedLongMap(p, K_SOURCE_BOARDS).forEach { (scope, ids) ->
                    val merged = LinkedHashSet(map[scope].orEmpty())
                    if (merged.addAll(ids)) {
                        map[scope] = merged.toList().takeLast(BlockStore.MAX_SOURCE_BOARDS)
                        changed = true
                    }
                }
                if (changed) prefs[stringPreferencesKey(K_SOURCE_BOARDS)] = encode(map)
            }

            // ---- 阅读位置：同一个串取读得更远的那一份 ----
            run {
                val map = LinkedHashMap<String, String>()
                decodeStringMap(prefs.rawString(K_LAST_READ_V2)).forEach { (k, v) -> map[k] = v }
                importedMap(p, K_LAST_READ_V2).forEach { (tid, incoming) ->
                    val old = map[tid]
                    if (old == null || deeper(incoming, old) > 0) {
                        map[tid] = incoming
                        readUpdated++
                    }
                }
                if (readUpdated > 0) {
                    // 不截断（1.3.1a）：阅读位置条数不再设上限
                    prefs[stringPreferencesKey(K_LAST_READ_V2)] = encode(map)
                }
            }
            // 旧版阅读位置（只有楼号）：本地没有才填
            run {
                val merged = LinkedHashMap<String, Long>()
                decodeLongMapSimple(prefs.rawString(K_LAST_READ)).forEach { (k, v) -> merged[k] = v }
                importedLongMapSimple(p, K_LAST_READ).forEach { (k, v) -> merged.putIfAbsent(k, v) }
                if (merged.isNotEmpty()) prefs[stringPreferencesKey(K_LAST_READ)] = encode(merged)
            }

            // ---- 已读快照：取较大值（取小会让「已读」回退、冒出假的新回应） ----
            run {
                val map = LinkedHashMap<String, Int>()
                decodeStringIntMap(prefs.rawString(K_FEED_SEEN)).forEach { (k, v) -> map[k] = v }
                importedIntMap(p, K_FEED_SEEN).forEach { (tid, incoming) ->
                    val old = map[tid] ?: 0
                    if (incoming > old) {
                        map[tid] = incoming
                        feedSeenUpdated++
                    }
                }
                if (feedSeenUpdated > 0) {
                    // 不截断（1.3.1a）：已读快照按「是否仍然订阅着」裁剪，见 HistoryStore.pruneFeedSeen
                    prefs[stringPreferencesKey(K_FEED_SEEN)] = encode(map)
                }
            }
            // ---- 订阅基线：本地没有才填（基线的意义是「我第一次见它时是多少」） ----
            run {
                val map = LinkedHashMap<String, Int>()
                decodeStringIntMap(prefs.rawString(K_FEED_BASELINE)).forEach { (k, v) -> map[k] = v }
                var added = false
                importedIntMap(p, K_FEED_BASELINE).forEach { (tid, incoming) ->
                    if (map.putIfAbsent(tid, incoming) == null) added = true
                }
                if (added) prefs[stringPreferencesKey(K_FEED_BASELINE)] = encode(map)
            }

            // ---- 订阅分类（1.3.1a）：本地空缺才填 ----
            // 分类是「我自己的组织方式」，两边都有的情况下不做合并，免得把别人的分类树
            // 硬塞进来；换机导入的典型场景是本机为空，此时正好整份搬过来。
            run {
                listOf(K_SUB_GROUPS, K_SUB_TIES).forEach { name ->
                    val incoming = p[name] ?: return@forEach
                    val key = stringPreferencesKey(name)
                    if (prefs[key].isNullOrBlank()) prefs[key] = incoming.value
                }
                // 静音名单按并集（1.3.9）：导入不该把本机已静音的串恢复掉
                p[K_MUTED]?.let { incoming ->
                    val key = stringPreferencesKey(K_MUTED)
                    val local = decodeList<Long>(prefs.rawString(K_MUTED)).toSet()
                    val merged = (local + decodeList<Long>(incoming.value)).distinct().sorted()
                    if (merged.isNotEmpty()) prefs[key] = json.encodeToString(merged)
                }
            }

            // ---- 自建颜文字与收藏（1.3.4）：按内容并集 ----
            // 判重比的是归一化后的内容，不是 id —— 同一条颜文字在两台机器上
            // 是两次录入，id 必然不同，按 id 判重会变成两份一模一样的格子。
            run {
                val merged = decodeList<KaomojiCustom>(prefs.rawString(K_KAOMOJI_CUSTOM)).toMutableList()
                val keys = merged.map { KaomojiCatalog.normalize(it.text) }.toMutableSet()
                importedList<KaomojiCustom>(p, K_KAOMOJI_CUSTOM).forEach { incoming ->
                    val key = KaomojiCatalog.normalize(incoming.text)
                    if (key.isNotBlank() && merged.size < KaomojiStore.MAX_CUSTOM && keys.add(key)) {
                        merged += incoming
                        kaomojiAdded++
                    }
                }
                if (kaomojiAdded > 0) {
                    prefs[stringPreferencesKey(K_KAOMOJI_CUSTOM)] = encode(merged)
                }

                val fav = decodeList<String>(prefs.rawString(K_KAOMOJI_FAVORITES)).toMutableSet()
                val before = fav.size
                importedList<String>(p, K_KAOMOJI_FAVORITES).forEach { key ->
                    if (key.isNotBlank()) fav.add(key)
                }
                favoriteAdded = fav.size - before
                if (favoriteAdded > 0) {
                    prefs[stringPreferencesKey(K_KAOMOJI_FAVORITES)] = encode(fav.toList())
                }
            }

            // ---- 「已看过提示」类：或 —— 只要有一边看过就不再打扰用户 ----
            SEEN_FLAG_KEYS.forEach { name ->
                val incoming = p[name] ?: return@forEach
                val local = prefs[booleanPreferencesKey(name)] ?: false
                val merged = local || (incoming.value == "true")
                if (merged != local) prefs[booleanPreferencesKey(name)] = merged
            }
            // 功能提示的已看 id（#10）：按 id 并集，不是布尔 or。
            // 这里只合并新键；旧版 `thread_hint_dismissed` 仍由 SEEN_FLAG_KEYS 按布尔 or 处理，
            // 读取时再映射到旧的手势提示（见 SettingsStore.guideHintStateFlow）。
            run {
                val key = SettingsStore.SEEN_GUIDE_HINTS_KEY
                GuideHints.mergeSeenIds(prefs.rawString(key), p[key]?.value)?.let { merged ->
                    prefs[stringPreferencesKey(key)] = merged
                }
            }
            // 公告「已看过」的版本号：取较新
            run {
                val incoming = p["seen_notice_date"]?.value?.toLongOrNull() ?: return@run
                val local = prefs[longPreferencesKey("seen_notice_date")] ?: 0L
                if (incoming > local) prefs[longPreferencesKey("seen_notice_date")] = incoming
            }

            // ---- 偏好设置 ----
            SETTING_KEYS.forEach { name ->
                val incoming = p[name] ?: return@forEach
                val hasLocal = name in prefs.asMap().keys.map { it.name }
                if (!applySettings && hasLocal) return@forEach
                if (writeEntry(prefs, name, incoming)) settingsApplied = true
            }

            // ---- 其余不认识的键：本地空缺才填，保证旧版本也能吃到新键 ----
            p.forEach { (name, incoming) ->
                if (name in KNOWN_KEYS) return@forEach
                val hasLocal = prefs.asMap().keys.any { it.name == name }
                if (!hasLocal) writeEntry(prefs, name, incoming)
            }
        }
        mergeInto(working)

        // 落盘：只写真正变了的键，每个库各 edit 一次。
        // 没变就不写，避免「导入一次把所有库全部重写一遍」。
        working.asMap().entries
            .filter { (key, value) -> beforeAll[key] != value }
            .groupBy({ stores.of(it.key.name) }, { it })
            .forEach { (store, entries) ->
                store.edit { prefs ->
                    entries.forEach { (key, value) -> prefs.putRaw(key, value) }
                }
            }

        if (cookiesDropped > 0) {
            notices += "饼干上限为 ${CookieStore.MAX_COOKIES} 块，有 $cookiesDropped 块未导入"
        }
        if (cookiesMerged > 0) {
            notices += "有 $cookiesMerged 块饼干与本机相同，已合并，未重复添加"
        }
        if (blockedThreadsAdded + blockedBoardsAdded + blockedCookiesAdded > 0) {
            notices += "屏蔽名单已合并，列表里可能会少一些内容；可在「屏蔽管理」中核对"
        }
        if (kaomojiAdded + favoriteAdded > 0) {
            notices += "颜文字已合并：自建 $kaomojiAdded 条、收藏 $favoriteAdded 条"
        }

        return Result(
            cookiesAdded = cookiesAdded,
            cookiesMerged = cookiesMerged,
            cookiesDropped = cookiesDropped,
            subscriptionsAdded = subsAdded,
            visitedAdded = visitedAdded,
            myPostsAdded = myPostsAdded,
            favoriteBoardsAdded = favoritesAdded,
            blockedThreadsAdded = blockedThreadsAdded,
            blockedBoardsAdded = blockedBoardsAdded,
            blockedCookiesAdded = blockedCookiesAdded,
            readPositionsUpdated = readUpdated,
            feedSeenUpdated = feedSeenUpdated,
            settingsApplied = settingsApplied,
            snapshotPath = snapshot?.absolutePath,
            notices = notices,
        )
    }

    /** 把当下的本地记录静默存一份，供导入出问题时回退。 */
    private suspend fun writeSnapshot(): File {
        val dir = File(context.filesDir, "backup")
        if (!dir.exists()) dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(dir, "导入前快照-$stamp.json")
        file.writeText(export())
        // 只留最近 3 份，别把私有目录撑大
        dir.listFiles()?.sortedByDescending { it.name }?.drop(3)?.forEach { it.delete() }
        return file
    }

    // ------------------------------------------------------------------ 细节

    private fun shortId(id: String): String =
        if (id.length <= 8) id else "${id.take(4)}…${id.takeLast(4)}"

    /** 读得更远的那个更大：先比页码，再比楼内偏移。 */
    private fun deeper(a: String, b: String): Int {
        val pa = HistoryStore.parseReadPosition(a)
        val pb = HistoryStore.parseReadPosition(b)
        if (pa == null) return -1
        if (pb == null) return 1
        return if (pa.page != pb.page) pa.page.compareTo(pb.page) else pa.offset.compareTo(pb.offset)
    }

    private fun samePostRecord(a: LocalPostRecord, b: LocalPostRecord): Boolean =
        if (a.id != 0L || b.id != 0L) a.id == b.id
        else a.timestamp == b.timestamp && a.content == b.content

    private fun importedCookies(p: Map<String, PrefEntry>): List<CookieProfile> =
        importedList(p, K_COOKIES)

    private fun importedIds(p: Map<String, PrefEntry>, key: String): Set<Long> =
        decodeList<Long>(p[key]?.value).toSet()

    private inline fun <reified T> importedList(p: Map<String, PrefEntry>, key: String): List<T> =
        decodeList(p[key]?.value)

    /** `Map<串号, 值>`，值是文本（阅读位置用）。 */
    private fun importedMap(p: Map<String, PrefEntry>, key: String): Map<String, String> =
        decodeStringMap(p[key]?.value)

    /** `Map<串号, 整数>`（已读快照 / 基线用）。 */
    private fun importedIntMap(p: Map<String, PrefEntry>, key: String): Map<String, Int> =
        decodeStringIntMap(p[key]?.value)

    private fun importedScopes(p: Map<String, PrefEntry>, key: String): Map<String, List<BlockedBoard>> =
        decodeScopes(p[key]?.value)

    private fun importedLongMap(p: Map<String, PrefEntry>, key: String): Map<String, List<Long>> =
        decodeLongMap(p[key]?.value)

    private fun importedLongMapSimple(p: Map<String, PrefEntry>, key: String): Map<String, Long> =
        decodeLongMapSimple(p[key]?.value)

    /** 按类型把一格写回 DataStore。类型不认识就不写。 */
    private fun writeEntry(prefs: androidx.datastore.preferences.core.MutablePreferences,
                           name: String,
                           entry: PrefEntry): Boolean = when (entry.type) {
        "bool" -> {
            val v = entry.value.toBooleanStrictOrNull() ?: return false
            prefs[booleanPreferencesKey(name)] = v
            true
        }
        "int" -> {
            val v = entry.value.toIntOrNull() ?: return false
            prefs[intPreferencesKey(name)] = v
            true
        }
        "long" -> {
            val v = entry.value.toLongOrNull() ?: return false
            prefs[longPreferencesKey(name)] = v
            true
        }
        "float" -> {
            val v = entry.value.toFloatOrNull() ?: return false
            prefs[floatPreferencesKey(name)] = v
            true
        }
        "string" -> {
            prefs[stringPreferencesKey(name)] = entry.value
            true
        }
        else -> false
    }

    /** 按键名取一条字符串记录。DataStore 的键带类型，读的时候必须重新构造同名键。 */
    private fun Preferences.rawString(key: String): String? = this[stringPreferencesKey(key)]

    private inline fun <reified T> decodeList(raw: String?): List<T> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<T>>(raw) }.getOrDefault(emptyList())
    }

    private fun decodeScopes(raw: String?): Map<String, List<BlockedBoard>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, List<BlockedBoard>>>(raw) }
            .getOrDefault(emptyMap())
    }

    private fun decodeLongMap(raw: String?): Map<String, List<Long>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, List<Long>>>(raw) }
            .getOrDefault(emptyMap())
    }

    private fun decodeLongMapSimple(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, Long>>(raw) }
            .getOrDefault(emptyMap())
    }

    private fun decodeStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, String>>(raw) }
            .getOrDefault(emptyMap())
    }

    private fun decodeStringIntMap(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, Int>>(raw) }
            .getOrDefault(emptyMap())
    }

    private inline fun <reified T> encode(value: T): String = json.encodeToString(value)
}
