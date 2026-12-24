package com.qihaodao.xdnmb.data.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.qihaodao.xdnmb.data.model.BlockedBoard
import com.qihaodao.xdnmb.data.model.BlockedCookie
import com.qihaodao.xdnmb.data.model.BlockedThread
import com.qihaodao.xdnmb.data.model.FavoriteBoard
import com.qihaodao.xdnmb.data.model.LocalPostRecord
import com.qihaodao.xdnmb.data.model.ThreadDto
import com.qihaodao.xdnmb.data.model.VisitedThread
import com.qihaodao.xdnmb.data.model.displayUserHashOrNull
import com.qihaodao.xdnmb.ui.common.GuideHintState
import com.qihaodao.xdnmb.ui.common.GuideHints
import com.qihaodao.xdnmb.ui.common.UpdateCenter
import com.qihaodao.xdnmb.ui.common.UpdateNotifiedVersion
import com.qihaodao.xdnmb.ui.common.PendingUpdateInstall
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val storeJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * 五套配色（下一版本 #3），与深浅模式相互独立。
 *
 * - [id] 是**存进设置的稳定 ASCII 值**，也沿用视觉稿的旧美术 key（sea / apricot / pine / night / dusk）；
 * - [displayName] 是用户确认的显示名：海青（默认）、晴沙、松烟、夜航、暮紫；
 * - [subtitle] 五套同一句式（底色 + 主色），不写色值，也不有的写“现有观感”；
 * - 旧表里的「暖杏 / 松烟绿 / 夜航蓝」只是美术稿旧名，不进入用户可见界面。
 *
 * 只存 id，读的时候一律经过 [fromStored]：缺失、空白或任何不认识的写法
 * 都回落到 [SEA]（海青），所以老用户升级后仍默认海青，手改坏的备份也不会让主题崩掉。
 */
enum class ThemePalette(val id: String, val displayName: String, val subtitle: String) {
    SEA("sea", "海青", "青白底 · 海青主色"),
    APRICOT("apricot", "晴沙", "米杏底 · 陶土主色"),
    PINE("pine", "松烟", "灰绿底 · 松绿主色"),
    NIGHT("night", "夜航", "雾蓝底 · 靛蓝主色"),
    DUSK("dusk", "暮紫", "藕紫底 · 梅紫主色"),
    ;

    companion object {
        /** 默认配色（也是非法 / 缺失值的回落值）。 */
        val DEFAULT = SEA

        /**
         * 解析设置里存的配色值。
         *
         * 只认 [id]（去首尾空白、忽略 ASCII 大小写）；不认显示名与美术旧名，
         * 避免「非法值」和「合法值」的边界含糊。认不出就回 [SEA]。
         */
        fun fromStored(raw: String?): ThemePalette {
            val value = raw?.trim()?.lowercase() ?: return DEFAULT
            return entries.firstOrNull { it.id == value } ?: DEFAULT
        }
    }
}

/**
 * 宽屏内容栏宽度（1.3.4g）。
 *
 * 平板横屏一行过长，1.3.4f 先把内容收进 840dp 的居中栏。但「多宽算舒服」因人而异，
 * 所以给三档让用户自己定，而不是替用户拍死一个值。
 * [maxDp] 为 0 表示不限宽，仍按整屏铺开（1.3.4f 之前的观感）。
 */
enum class ContentWidth(val maxDp: Int) {
    STANDARD(840),
    WIDE(1040),
    FULL(0),
}

/** 双栏拖动分隔条时，左侧列表宽度比例的上下限（1.3.4h）。 */
const val PANE_SPLIT_MIN = 0.30f
const val PANE_SPLIT_MAX = 0.70f

/** 把任意比例的默认值与用户拖动结果夹进合法区间。 */
fun clampPaneSplit(value: Float): Float = value.coerceIn(PANE_SPLIT_MIN, PANE_SPLIT_MAX)

/** 设置项。 */
class SettingsStore(
    private val dataStore: DataStore<Preferences>,
    /**
     * 订阅 ID 落在订阅库（1.3.1a 分库）。
     *
     * 它与「已订阅串」互为因果，导入导出也必须成对处理，所以两者同库；
     * 默认值写成 [dataStore] 只是为了单测里能只传一个库。
     */
    private val feedStore: DataStore<Preferences> = dataStore,
) {

    companion object {
        private val KEY_THEME = intPreferencesKey("theme_mode")
        private val KEY_FONT_SCALE = floatPreferencesKey("font_scale")
    /** 正文行间距倍数（1.3.8）：只作用于正文，标题与标签不跟着变。 */
    private val KEY_LINE_SPACING = floatPreferencesKey("line_spacing")
    /** 正文字重（1.3.11）：400 常规 / 500 中黑 / 600 偏粗，只作用正文。 */
    private val KEY_BODY_WEIGHT = intPreferencesKey("body_weight")
    /** 换订阅 ID 后自动把全部订阅慢慢拉完（1.3.9）：默认开，只在换 ID 时触发一次。 */
    private val KEY_AUTO_FEED_ALL = booleanPreferencesKey("auto_feed_all")
        private val KEY_CONTENT_WIDTH = intPreferencesKey("content_width")
        private val KEY_PANE_SPLIT = floatPreferencesKey("pane_split")
        private val KEY_SHOW_IMAGES = booleanPreferencesKey("show_images")
        private val KEY_IMAGE_MODE = intPreferencesKey("image_load_mode")
        private val KEY_IMAGES_WIFI_ONLY = booleanPreferencesKey("images_wifi_only")
        private val KEY_DEFAULT_NAME = stringPreferencesKey("default_name")
        private val KEY_DEFAULT_EMAIL = stringPreferencesKey("default_email")
        private val KEY_WATERMARK = booleanPreferencesKey("watermark")
        private val KEY_CDN = stringPreferencesKey("cdn_base")
        private val KEY_FEED_UUID = stringPreferencesKey("feed_uuid")
        private val KEY_LAST_BOARD_ID = longPreferencesKey("last_board_id")
        private val KEY_LAST_BOARD_NAME = stringPreferencesKey("last_board_name")
        private val KEY_SEEN_TIPS = booleanPreferencesKey("seen_tips")
        private val KEY_SEEN_NOTICE_DATE = longPreferencesKey("seen_notice_date")

        /**
         * 上次检查「标记串」时它的回应数（1.3.2）。
         *
         * 只存一个数：下次冷启动再取一次，变大了就说明更新串那边可能有新内容。
         * **没有这个键**表示还没有基线（首次启动）；0 是一个正常值（标记串起初就是 0 条回应）。
         */
        private val KEY_UPDATE_MARKER_COUNT = longPreferencesKey("update_marker_count")
        /**
         * 上次提示 / 确认过的最高版本（1.3.22 更新检测）。
         * 和标记串基线分开存：同一版本从 GitHub 弹过之后，公告后到也不能再弹第二次。
         */
        private val KEY_UPDATE_NOTIFIED_VERSION_CODE = intPreferencesKey("update_notified_version_code")
        private val KEY_UPDATE_NOTIFIED_VERSION_NAME = stringPreferencesKey("update_notified_version_name")
        /** 已消费到哪一条白名单公告（回复 id，1.3.23）：非白名单回复推高计数时不重复弹旧公告。 */
        private val KEY_UPDATE_LAST_ANNOUNCEMENT_ID = longPreferencesKey("update_last_announcement_id")
        /** 已校验待安装的缓存 APK 元数据（1.3.25）：系统安装器期间进程被杀后仍能恢复“继续安装”。 */
        private val KEY_UPDATE_PENDING_INSTALL = stringPreferencesKey("update_pending_install")
        private val KEY_SEEN_GUIDE = booleanPreferencesKey("seen_guide")
        /** 已同意的条款版本（1.3.5b）。0 = 从未同意。 */
        private val KEY_TERMS_VERSION = intPreferencesKey("terms_version")

        /**
         * 当前条款版本。**改条款文本就要加一**，否则已同意过的用户看不到新内容。
         */
        const val TERMS_VERSION = 1
        private val KEY_FEED_FULL_LOAD_HINT_DISMISSED = booleanPreferencesKey("feed_full_load_hint_dismissed")
        private val KEY_REPLY_INLINE = booleanPreferencesKey("reply_inline")
        private val KEY_FAVORITE_BOARDS = stringPreferencesKey("favorite_boards")

        /**
         * 发送前选择饼干（下一版本 #2）。
         *
         * 这是**新键**，默认关闭；旧键 `reply_inline`（默认 true、已无调用）不复用，
         * 否则升级后老用户会被默认打开「每次发送前都问」，行为悄悄变了。
         * 键名做成公开常量，`BackupStore.SETTING_KEYS` 直接引用，避免两处手写走偏。
         */
        const val CHOOSE_COOKIE_BEFORE_SEND_KEY = "choose_cookie_before_send"
        const val DEFAULT_CHOOSE_COOKIE_BEFORE_SEND = false
        private val KEY_CHOOSE_COOKIE_BEFORE_SEND = booleanPreferencesKey(CHOOSE_COOKIE_BEFORE_SEND_KEY)

        /**
         * 配色（下一版本 #3）：新键，默认海青。
         *
         * 存稳定 ASCII id（`ThemePalette.id`），不存 ordinal：以后调整枚举顺序也不会把用户的配色换掉。
         * 键名公开，`BackupStore.SETTING_KEYS` 直接引用，避免两处手写走偏。
         */
        const val THEME_PALETTE_KEY = "theme_palette"
        private val KEY_THEME_PALETTE = stringPreferencesKey(THEME_PALETTE_KEY)

        /** 上次发布时用的那块饼干（1.2.2b）：下次发帖默认选它，省得每次改。 */
        private val KEY_LAST_POST_COOKIE = stringPreferencesKey("last_post_cookie_id")

        /** 「我的」页那条换机提示是否已被关掉（1.2.2b）。 */
        private val KEY_BACKUP_HINT_DISMISSED = booleanPreferencesKey("backup_hint_dismissed")

        /**
         * 旧版全局的「串详情提示已关」键（1.2.2b）。
         *
         * 只做**兼容读取**：#10 起每个提示有自己的 id 与已看状态（[KEY_SEEN_GUIDE_HINTS]），
         * 这个旧布尔键不再写入；它只相当于 `thread_gestures` 这一条已看，旧用户不会再看到
         * 那条已经关掉的提示。键名仍留在 `BackupStore.SEEN_FLAG_KEYS` 里照常导出/合并。
         */
        private val KEY_LEGACY_THREAD_HINT_DISMISSED = booleanPreferencesKey("thread_hint_dismissed")

        /**
         * 功能提示总开关（#10）：默认开。
         *
         * 键名公开给 `BackupStore.SETTING_KEYS` 引用；归偏好设置：随备份导出、
         * 导入时只在勾选「覆盖本机偏好」时覆盖。关闭后内容流里不再出现任何提示，
         * 使用说明仍可随时查看。
         */
        const val GUIDE_HINTS_ENABLED_KEY = "guide_hints_enabled"
        private val KEY_GUIDE_HINTS_ENABLED = booleanPreferencesKey(GUIDE_HINTS_ENABLED_KEY)

        /**
         * 已看过的功能提示 id（#10），逗号分隔，排序去重后写入。
         *
         * **不再用一个全局键管全部提示**：每个提示一条 id，由 [GuideHints] 纯函数挑选与编解码。
         * 它不是布尔类的 seen flag，所以不进 `BackupStore.SEEN_FLAG_KEYS`；导出照常附带，
         * 导入时由 `BackupStore` 单独按 id 并集合并（一边看过就不再打扰）。
         */
        const val SEEN_GUIDE_HINTS_KEY = "seen_guide_hints"
        private val KEY_SEEN_GUIDE_HINTS = stringPreferencesKey(SEEN_GUIDE_HINTS_KEY)

        /** 上次停留的界面位置（1.2.2b）：冷启动回到原处，见 [UiPosition]。 */
        private val KEY_UI_LAST_TAB = stringPreferencesKey("ui_last_tab")
        private val KEY_UI_LAST_LIBRARY_TAB = stringPreferencesKey("ui_last_library_tab")
        private val KEY_UI_SCROLL = stringPreferencesKey("ui_scroll_positions")

        /** 服务端对 uuid 没有格式要求，这里统一成 32 位十六进制，方便抄写。 */
        fun generateFeedId(): String =
            UUID.randomUUID().toString().replace("-", "")

        /**
         * 校验订阅 ID。
         *
         * 服务端**对长度没有任何要求**（1.3.4 实测：`boen` 4 位、`ATM` 3 位都能正常取到订阅），
         * 所以这里只挡住「空」与「超长」，不再要求 6 位起步——要求下限会让
         * 别人分享的短 ID 填不进来。上限 64 位是防手滑粘贴一整段文本。
         *
         * 字符集只认 **ASCII 字母数字**：`Char.isLetterOrDigit()` 对汉字也返回 true，
         * 放开长度限制之后「有中文」会被当成合法 ID（单测抓到过），
         * 服务端那边对应的是一串百分号编码，填进去只会得到空订阅。
         */
        fun sanitizeFeedId(raw: String): String? {
            val cleaned = raw.trim().removePrefix("{").removeSuffix("}").trim()
            if (cleaned.isEmpty() || cleaned.length > 64) return null
            val ok = cleaned.all {
                it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' || it == '_'
            }
            return if (ok) cleaned else null
        }
    }

    val themeModeFlow: Flow<ThemeMode> =
        dataStore.data.map { ThemeMode.entries.getOrElse(it[KEY_THEME] ?: 0) { ThemeMode.SYSTEM } }

    /** 五套配色：缺失 / 非法值经 [ThemePalette.fromStored] 回落海青。 */
    val themePaletteFlow: Flow<ThemePalette> =
        dataStore.data.map { ThemePalette.fromStored(it[KEY_THEME_PALETTE]) }

    val fontScaleFlow: Flow<Float> = dataStore.data.map { it[KEY_FONT_SCALE] ?: 1.0f }

    /** 宽屏内容栏宽度，默认「标准」（840dp）。 */
    val contentWidthFlow: Flow<ContentWidth> = dataStore.data.map {
        ContentWidth.entries.getOrElse(it[KEY_CONTENT_WIDTH] ?: 0) { ContentWidth.STANDARD }
    }

    /**
     * 双栏时左侧列表占的宽度比例，默认 0.42。
     *
     * 允许用户在 0.30~0.70 之间拖（见 `AppRoot` 的分隔条），超出范围的值一律夹回去：
     * 太窄列表只剩标题、太窄详情读不了，两头都没有意义。
     */
    val paneSplitFlow: Flow<Float> = dataStore.data.map {
        (it[KEY_PANE_SPLIT] ?: 0.42f).coerceIn(PANE_SPLIT_MIN, PANE_SPLIT_MAX)
    }

    val showImagesFlow: Flow<Boolean> = dataStore.data.map { it[KEY_SHOW_IMAGES] ?: true }

    /** 图片加载策略：0 不加载 / 1 只加载缩略图 / 2 加载全图。 */
    val imageModeFlow: Flow<Int> = dataStore.data.map { it[KEY_IMAGE_MODE] ?: 1 }

    suspend fun setImageMode(mode: Int) = dataStore.edit { it[KEY_IMAGE_MODE] = mode }

    val imagesWifiOnlyFlow: Flow<Boolean> = dataStore.data.map { it[KEY_IMAGES_WIFI_ONLY] ?: true }

    val defaultNameFlow: Flow<String> = dataStore.data.map { it[KEY_DEFAULT_NAME].orEmpty() }

    val defaultEmailFlow: Flow<String> = dataStore.data.map { it[KEY_DEFAULT_EMAIL].orEmpty() }

    val watermarkFlow: Flow<Boolean> = dataStore.data.map { it[KEY_WATERMARK] ?: false }

    val cdnFlow: Flow<String> = dataStore.data.map { it[KEY_CDN].orEmpty() }

    val lastBoardFlow: Flow<Pair<Long, String>> = dataStore.data.map {
        (it[KEY_LAST_BOARD_ID] ?: 4L) to (it[KEY_LAST_BOARD_NAME] ?: "综合版1")
    }

    val replyInlineFlow: Flow<Boolean> = dataStore.data.map { it[KEY_REPLY_INLINE] ?: true }

    /** 发送前选择饼干（#2）：默认关闭；只有开启且可用饼干 >= 2 才会询问。 */
    val chooseCookieBeforeSendFlow: Flow<Boolean> = dataStore.data.map {
        it[KEY_CHOOSE_COOKIE_BEFORE_SEND] ?: DEFAULT_CHOOSE_COOKIE_BEFORE_SEND
    }

    suspend fun setChooseCookieBeforeSend(value: Boolean) =
        dataStore.edit { it[KEY_CHOOSE_COOKIE_BEFORE_SEND] = value }

    /** 首次启动的引导是否已经看过。 */
    val guideSeenFlow: Flow<Boolean> = dataStore.data.map { it[KEY_SEEN_GUIDE] ?: false }

    suspend fun markGuideSeen() = dataStore.edit { it[KEY_SEEN_GUIDE] = true }

    /**
     * 条款是否已被接受（1.3.5b）。
     *
     * 存的是**版本号**而不是布尔值：条款将来改版时把 [TERMS_VERSION] 加一，
     * 所有用户会再看一次并重新同意；没改版则永远不再打扰。
     */
    val termsVersionFlow: Flow<Int> = dataStore.data.map { it[KEY_TERMS_VERSION] ?: 0 }

    suspend fun markTermsAccepted(version: Int = TERMS_VERSION) =
        dataStore.edit { it[KEY_TERMS_VERSION] = version }
    suspend fun setThemeMode(mode: ThemeMode) = dataStore.edit { it[KEY_THEME] = mode.ordinal }
    suspend fun setThemePalette(palette: ThemePalette) = dataStore.edit { it[KEY_THEME_PALETTE] = palette.id }
    suspend fun setFontScale(scale: Float) = dataStore.edit { it[KEY_FONT_SCALE] = scale }

    val lineSpacingFlow: Flow<Float> = dataStore.data.map { it[KEY_LINE_SPACING] ?: 1.0f }

    val bodyWeightFlow: Flow<Int> = dataStore.data.map { it[KEY_BODY_WEIGHT] ?: 400 }

    suspend fun setBodyWeight(v: Int) = dataStore.edit { it[KEY_BODY_WEIGHT] = v }

    suspend fun setLineSpacing(v: Float) = dataStore.edit { it[KEY_LINE_SPACING] = v }

    val autoFeedAllFlow: Flow<Boolean> = dataStore.data.map { it[KEY_AUTO_FEED_ALL] ?: true }

    suspend fun setAutoFeedAll(v: Boolean) = dataStore.edit { it[KEY_AUTO_FEED_ALL] = v }

    suspend fun setContentWidth(value: ContentWidth) =
        dataStore.edit { it[KEY_CONTENT_WIDTH] = value.ordinal }
    suspend fun setPaneSplit(value: Float) =
        dataStore.edit { it[KEY_PANE_SPLIT] = clampPaneSplit(value) }
    suspend fun setShowImages(value: Boolean) = dataStore.edit { it[KEY_SHOW_IMAGES] = value }
    suspend fun setImagesWifiOnly(value: Boolean) = dataStore.edit { it[KEY_IMAGES_WIFI_ONLY] = value }
    suspend fun setDefaultName(value: String) = dataStore.edit { it[KEY_DEFAULT_NAME] = value }
    suspend fun setDefaultEmail(value: String) = dataStore.edit { it[KEY_DEFAULT_EMAIL] = value }
    suspend fun setWatermark(value: Boolean) = dataStore.edit { it[KEY_WATERMARK] = value }
    suspend fun setCdn(value: String) = dataStore.edit { it[KEY_CDN] = value }
    suspend fun setReplyInline(value: Boolean) = dataStore.edit { it[KEY_REPLY_INLINE] = value }
    suspend fun markTipsSeen() = dataStore.edit { it[KEY_SEEN_TIPS] = true }

    // ------------------------------------------------ 发帖默认饼干 / 引导提示（1.2.2b）

    /**
     * 上次发布时选的那块饼干。
     *
     * 存 id 而不是 userHash：同一个人的 cookie 值可能被重新导入替换，
     * id 是这条本地记录的稳定主键；记录被删掉时读出来是空，调用方回落到当前饼干。
     */
    val lastPostCookieIdFlow: Flow<String?> = dataStore.data.map { it[KEY_LAST_POST_COOKIE] }

    suspend fun setLastPostCookieId(id: String?) = dataStore.edit { prefs ->
        if (id.isNullOrBlank()) prefs.remove(KEY_LAST_POST_COOKIE) else prefs[KEY_LAST_POST_COOKIE] = id
    }

    val backupHintDismissedFlow: Flow<Boolean> =
        dataStore.data.map { it[KEY_BACKUP_HINT_DISMISSED] ?: false }

    suspend fun dismissBackupHint() = dataStore.edit { it[KEY_BACKUP_HINT_DISMISSED] = true }

    // ------------------------------------------------ 功能提示（#10）

    /**
     * 功能提示的完整本地状态：总开关（默认开）+ 每个提示各自的已看 id。
     *
     * 界面一次收集这个 Flow（初值传 null，避免在本地状态读出来之前先闪一下提示）。
     * 旧版 `thread_hint_dismissed` 只映射到旧的那条手势提示，不吞掉新增主题。
     */
    val guideHintStateFlow: Flow<GuideHintState> = dataStore.data.map { prefs ->
        GuideHintState(
            enabled = prefs[KEY_GUIDE_HINTS_ENABLED] ?: true,
            seen = GuideHints.seenIds(
                raw = prefs[KEY_SEEN_GUIDE_HINTS],
                legacyThreadHintDismissed = prefs[KEY_LEGACY_THREAD_HINT_DISMISSED] == true,
            ),
        )
    }

    /** 设置页开关用：默认开启。 */
    val guideHintsEnabledFlow: Flow<Boolean> =
        dataStore.data.map { it[KEY_GUIDE_HINTS_ENABLED] ?: true }

    suspend fun setGuideHintsEnabled(value: Boolean) =
        dataStore.edit { it[KEY_GUIDE_HINTS_ENABLED] = value }

    /**
     * 标记某一条提示已看过（按 id，互不干扰）。
     *
     * 写入时把旧键映射进来的 `thread_gestures` 一并固化到新键；写出的集合排序去重，
     * 便于备份对比与排查。没有「重置」入口：看过就是不再打扰，使用说明随时可查。
     */
    suspend fun markGuideHintSeen(id: String) = dataStore.edit { prefs ->
        if (id.isBlank()) return@edit
        val current = GuideHints.seenIds(
            raw = prefs[KEY_SEEN_GUIDE_HINTS],
            legacyThreadHintDismissed = prefs[KEY_LEGACY_THREAD_HINT_DISMISSED] == true,
        )
        val merged = GuideHints.encodeSeen(current + id)
        if (merged.isNotEmpty()) prefs[KEY_SEEN_GUIDE_HINTS] = merged
    }

    // ------------------------------------------------ 界面位置（冷启动恢复）

    /**
     * 上次停留的界面位置。
     *
     * 只记「哪个 tab、哪个段、每个列表的首项与偏移」，不记任何内容——
     * 列表本身由各自的缓存与接口恢复，这里只负责把它们摆回原来的位置。
     */
    suspend fun lastTab(): String = dataStore.data.first()[KEY_UI_LAST_TAB].orEmpty()

    suspend fun lastLibraryTab(): String = dataStore.data.first()[KEY_UI_LAST_LIBRARY_TAB].orEmpty()

    suspend fun setLastTab(tab: String, libraryTab: String? = null) = dataStore.edit { prefs ->
        prefs[KEY_UI_LAST_TAB] = tab
        if (libraryTab != null) prefs[KEY_UI_LAST_LIBRARY_TAB] = libraryTab
    }

    /** 每个列表的滚动位置，键是 `home` / `feed` / `history` / `posts`。 */
    suspend fun scrollPositions(): Map<String, String> {
        val raw = dataStore.data.first()[KEY_UI_SCROLL].orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching { storeJson.decodeFromString<Map<String, String>>(raw) }
            .getOrDefault(emptyMap())
    }

    /**
     * 写一个列表的滚动位置。
     *
     * 每次滚动停下才写一次，所以这里不做节流；写入失败（例如进程正在退出）静默忽略，
     * 记住位置这件事不值得打断用户。
     */
    suspend fun saveScrollPosition(key: String, value: String) {
        runCatching {
            dataStore.edit { prefs ->
                val raw = prefs[KEY_UI_SCROLL].orEmpty()
                val map = raw
                    .takeIf { it.isNotBlank() }
                    ?.let { runCatching { storeJson.decodeFromString<Map<String, String>>(it) }.getOrNull() }
                    .orEmpty()
                    .toMutableMap()
                if (map[key] == value) return@edit
                map[key] = value
                prefs[KEY_UI_SCROLL] = storeJson.encodeToString(map.toMap())
            }
        }
    }


    /** 订阅页「先做一次全量加载」提示条是否已被用户关掉。 */
    val feedFullLoadHintDismissedFlow: Flow<Boolean> =
        dataStore.data.map { it[KEY_FEED_FULL_LOAD_HINT_DISMISSED] ?: false }

    suspend fun dismissFeedFullLoadHint() =
        dataStore.edit { it[KEY_FEED_FULL_LOAD_HINT_DISMISSED] = true }

    /** 已经看过的公告版本号。公告的 date 变大就代表有新公告。 */
    suspend fun seenNoticeDate(): Long = dataStore.data.first()[KEY_SEEN_NOTICE_DATE] ?: 0L

    suspend fun markNoticeSeen(date: Long) =
        dataStore.edit { it[KEY_SEEN_NOTICE_DATE] = date }

    /**
     * 上次检查到的标记串回应数；**null 表示还没建立基线**（1.3.2）。
     *
     * 不能用 0 当哨兵：标记串起初就是 0 条回应，「0 → 1」会被误判成首次启动。
     */
    suspend fun updateMarkerCount(): Long? =
        dataStore.data.first()[KEY_UPDATE_MARKER_COUNT]

    suspend fun setUpdateMarkerCount(count: Long) =
        dataStore.edit { it[KEY_UPDATE_MARKER_COUNT] = count }

    /** 上次已提示过的最高版本；成对读取（1.3.23）。 */
    suspend fun updateNotifiedVersion(): UpdateNotifiedVersion? {
        val prefs = dataStore.data.first()
        val code = prefs[KEY_UPDATE_NOTIFIED_VERSION_CODE]
        val name = prefs[KEY_UPDATE_NOTIFIED_VERSION_NAME]?.takeIf { it.isNotBlank() }
        if (code == null && name == null) return null
        return UpdateNotifiedVersion(code, name)
    }

    /**
     * 记录已提示最高版本：code / name 在同一个 edit 里成对写入，并通过
     * [UpdateCenter.mergeNotifiedUpdate] 做只增不减的保护（1.3.23）。
     */
    suspend fun setUpdateNotifiedVersion(versionCode: Int?, versionName: String?) =
        dataStore.edit { prefs ->
            val old = UpdateNotifiedVersion(
                prefs[KEY_UPDATE_NOTIFIED_VERSION_CODE],
                prefs[KEY_UPDATE_NOTIFIED_VERSION_NAME]?.takeIf { it.isNotBlank() },
            )
            val merged = UpdateCenter.mergeNotifiedUpdate(old, versionCode, versionName) ?: return@edit
            if (merged.versionCode != null) {
                prefs[KEY_UPDATE_NOTIFIED_VERSION_CODE] = merged.versionCode
            } else {
                prefs.remove(KEY_UPDATE_NOTIFIED_VERSION_CODE)
            }
            if (merged.versionName != null) {
                prefs[KEY_UPDATE_NOTIFIED_VERSION_NAME] = merged.versionName
            } else {
                prefs.remove(KEY_UPDATE_NOTIFIED_VERSION_NAME)
            }
        }

    suspend fun updateLastAnnouncementId(): Long? =
        dataStore.data.first()[KEY_UPDATE_LAST_ANNOUNCEMENT_ID]

    suspend fun setUpdateLastAnnouncementId(postId: Long) =
        dataStore.edit { it[KEY_UPDATE_LAST_ANNOUNCEMENT_ID] = postId }

    suspend fun updatePendingInstall(): PendingUpdateInstall? =
        dataStore.data.first()[KEY_UPDATE_PENDING_INSTALL]
            ?.let { raw -> runCatching { storeJson.decodeFromString<PendingUpdateInstall>(raw) }.getOrNull() }

    suspend fun setUpdatePendingInstall(pending: PendingUpdateInstall?) =
        dataStore.edit { prefs ->
            if (pending == null) {
                prefs.remove(KEY_UPDATE_PENDING_INSTALL)
            } else {
                prefs[KEY_UPDATE_PENDING_INSTALL] = storeJson.encodeToString(pending)
            }
        }

    suspend fun setLastBoard(id: Long, name: String) = dataStore.edit {
        it[KEY_LAST_BOARD_ID] = id
        it[KEY_LAST_BOARD_NAME] = name
    }

    /**
     * 订阅 ID（订阅关系的唯一凭据）。
     *
     * 关键性质：订阅存在服务端，**只跟这个 ID 绑定，与饼干无关**
     * （实测不带饼干也能订阅成功），因此换饼干不会丢订阅；
     * 但它是客户端生成的随机串，重装/换机后本地就没了。
     * 所以必须让用户看得见、抄得走、填得回。
     */
    suspend fun feedUuid(): String {
        val existing = feedStore.data.first()[KEY_FEED_UUID]
        if (!existing.isNullOrBlank()) return existing
        val generated = generateFeedId()
        feedStore.edit { it[KEY_FEED_UUID] = generated }
        return generated
    }

    /** 换用另一个订阅 ID（用于恢复备份的订阅）。返回是否写入成功。 */
    suspend fun setFeedUuid(value: String): Boolean {
        val cleaned = sanitizeFeedId(value) ?: return false
        feedStore.edit { it[KEY_FEED_UUID] = cleaned }
        return true
    }

    suspend fun feedUuidFlow(): Flow<String> = feedStore.data.map {
        it[KEY_FEED_UUID].orEmpty()
    }

    // ------------------------------------------------ 收藏版块

    val favoriteBoardsFlow: Flow<List<FavoriteBoard>> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_FAVORITE_BOARDS] ?: return@map emptyList()
        runCatching { storeJson.decodeFromString<List<FavoriteBoard>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun toggleFavoriteBoard(board: FavoriteBoard) {
        dataStore.edit { prefs ->
            val raw = prefs[KEY_FAVORITE_BOARDS]
            val list = raw
                ?.let { runCatching { storeJson.decodeFromString<List<FavoriteBoard>>(it) }.getOrNull() }
                .orEmpty()
                .toMutableList()
            if (list.any { it.id == board.id }) {
                list.removeAll { it.id == board.id }
            } else {
                list.add(board)
            }
            prefs[KEY_FAVORITE_BOARDS] = storeJson.encodeToString(list)
        }
    }
}

/**
 * 本地记录：浏览历史、我的发言、订阅镜像、阅读位置、订阅列表缓存。
 * 均为本地记录，与饼干无关。
 *
 * 1.3.1a 起分库，四个库各有分工（见 [StoreFiles] 的说明）：
 * - [dataStore]（记录库）：浏览历史、我的发言 —— 跟着发帖与进串走，可能很大；
 * - [positionStore]（位置库）：阅读位置 —— **每次滚动停下都要写**，单独一个文件，
 *   才不会连带把上面那份几 MB 的记录重写一遍；
 * - [feedStore]（订阅库）：已订阅串、已读快照、订阅基线 —— 进串时写，体积小；
 * - [listStore]（列表库）：订阅列表缓存 —— 唯一可能到几 MB 的键，只在刷新时写。
 *
 * 保留 [dataStore] 这个名字，是为了让「记录」这一路既有代码不必逐个改名。
 */
class HistoryStore(
    private val dataStore: DataStore<Preferences>,
    private val positionStore: DataStore<Preferences>,
    private val feedStore: DataStore<Preferences>,
    private val listStore: DataStore<Preferences>,
) {

    companion object {
        private val KEY_VISITED = stringPreferencesKey("visited_threads")
        private val KEY_MY_POSTS = stringPreferencesKey("my_posts")
        private val KEY_SUBSCRIBED = stringPreferencesKey("subscribed_tids")
        private val KEY_LAST_READ = stringPreferencesKey("last_read_positions")
        private val KEY_LAST_READ_V2 = stringPreferencesKey("last_read_positions_v2")
        private val KEY_FEED_SEEN = stringPreferencesKey("feed_seen_reply_count")
        /**
         * 订阅列表基线（1.2.2a）：某个串**第一次随订阅列表被展示**时它有多少条回应。
         *
         * 与 [KEY_FEED_SEEN] 职责分开，刻意不合并：
         * - `feed_seen`  = 「我点进这个串时看到多少」——用户主动行为，进串才写；
         * - `baseline`   = 「我在列表里见过这个串时它多少」——被动建立，只为给
         *                  从没点开过的串一个**比较基准**。
         * 合并的话，翻页时的被动写入会把主动记录覆盖掉，`+N` 立刻归零。
         */
        private val KEY_FEED_BASELINE = stringPreferencesKey("feed_baseline_reply_count")
        private val KEY_FEED_CACHE = stringPreferencesKey("feed_list_cache")
        /**
         * 各类本地记录的保留上限。
         *
         * 这些列表原先都存在同一个 Preferences 文件里，**每次增删都要整份重写**，
         * 所以条数必须封顶。1.3.1a 按写入频率分库之后，这个顾虑不再成立：
         * 每个库只重写自己那一份，几万条也只是一次几百 KB 的顺序写。
         *
         * 于是 1.3.1a 删掉了原先三处上限：
         * - `MAX_FEED_SEEN = 2000`（已读快照 / 订阅基线）—— 上限该由「是否仍然订阅着」
         *   决定，而不是一个魔数；这条职责本来就有 [pruneFeedSeen] 在管。
         * - `MAX_FEED_CACHE_ITEMS = 300`（订阅列表缓存）—— 用户明确要求「改无上限」。
         *   刷新本来就只拉第 1 页做增量，缓存留全不影响刷新次数，只是把
         *   「一共有多少订阅」「搜索」「分类」这些功能重新变得可用。
         * - 阅读位置的 `takeLast(300)` —— 旧串的位置被挤掉后，再点进去就回到第 1 页。
         *
         * 现在只剩浏览历史仍然封顶：它是一个**展示列表**，用户有删除入口，
         * 而且 999 条之后的旧记录对「要不要再点进去」几乎没参考价值。
         * 「我的发言」与浏览历史同库，同样不设上限（1.3.0f 用户要求「理论无上限」）。
         */
        const val MAX_VISITED = 999

        /** 单条发言记录里保留的正文字数上限，防止一条长文把记录撑大。 */
        const val MAX_MY_POST_CHARS = 1000

        /**
         * 解析 `last_read_positions_v2` 里的一格。
         *
         * 格式必须**向后兼容**，因为它是随版本落盘的：
         *  - `postId:page`（1.1.1b）
         *  - `postId:page:offset`（1.1.1c 起多记一个楼内像素偏移）
         * 解析不出来就返回 null，调用方会降级回「打开第 1 页」，不会崩。
         */
        fun parseReadPosition(raw: String?): ReadPosition? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.split(":")
            val postId = parts.getOrNull(0)?.toLongOrNull() ?: return null
            if (postId <= 0) return null
            return ReadPosition(
                postId = postId,
                page = parts.getOrNull(1)?.toIntOrNull() ?: 0,
                offset = (parts.getOrNull(2)?.toIntOrNull() ?: 0).coerceAtLeast(0),
            )
        }

        /**
         * 订阅列表本地缓存。**不设条数上限**（1.3.1a）：
         * 它独占一个库文件，体积不再是「每次写入都重写」的负担；
         * 而缓存留全，「一共有多少订阅」「搜索」「按分类筛选」才有正确的数据可算。
         */
    }

    val visitedFlow: Flow<List<VisitedThread>> = dataStore.data.map {
        decodeList<VisitedThread>(it[KEY_VISITED])
    }

    val myPostsFlow: Flow<List<LocalPostRecord>> = dataStore.data.map {
        decodeList<LocalPostRecord>(it[KEY_MY_POSTS])
    }

    // ------------------------------------------------ 订阅状态（本地镜像，订阅列表才是权威）

    /**
     * 订阅关系实际存在服务端的 uuid 上，没有「查询某个串是否已订阅」的接口，
     * 因此本地记一份镜像：发帖/取消时更新，翻阅订阅列表时校正。
     */
    suspend fun isSubscribed(tid: Long): Boolean =
        decodeList<Long>(feedStore.data.first()[KEY_SUBSCRIBED]).contains(tid)

    suspend fun setSubscribed(tid: Long, subscribed: Boolean) = feedStore.edit { prefs ->
        val set = decodeList<Long>(prefs[KEY_SUBSCRIBED]).toMutableSet()
        if (subscribed) set.add(tid) else set.remove(tid)
        // 不截断（1.3.1a）：这份镜像必须与真实订阅一一对应，截断会让「已订阅」标记在不该消失时消失
        prefs[KEY_SUBSCRIBED] = storeJson.encodeToString(set)
    }

    suspend fun syncSubscribed(tids: List<Long>) {
        if (tids.isEmpty()) return
        feedStore.edit { prefs ->
            val set = decodeList<Long>(prefs[KEY_SUBSCRIBED]).toMutableSet()
            set.addAll(tids)
            prefs[KEY_SUBSCRIBED] = storeJson.encodeToString(set)
        }
    }

    /** 只有在把订阅列表翻到底时才做全量覆盖，避免误删。 */
    suspend fun syncSubscribedFull(tids: List<Long>) {
        if (tids.isEmpty()) return
        feedStore.edit { prefs ->
            prefs[KEY_SUBSCRIBED] = storeJson.encodeToString(tids.toSet())
        }
    }

    suspend fun recordVisit(
        tid: Long,
        title: String,
        preview: String,
        forumId: Long,
        forumName: String,
        replyCount: Int,
        page: Int,
    ) {
        dataStore.edit { prefs ->
            val list = decodeList<VisitedThread>(prefs[KEY_VISITED]).toMutableList()
            val existing = list.indexOfFirst { it.tid == tid }
            val record = VisitedThread(
                tid = tid,
                title = title,
                preview = preview,
                forumId = forumId,
                forumName = forumName,
                replyCount = replyCount,
                lastPage = page,
                visitedAt = System.currentTimeMillis(),
            )
            if (existing >= 0) list.removeAt(existing)
            list.add(0, record)
            prefs[KEY_VISITED] = storeJson.encodeToString(list.take(MAX_VISITED))
        }
    }

    suspend fun removeVisit(tid: Long) = dataStore.edit { prefs ->
        val list = decodeList<VisitedThread>(prefs[KEY_VISITED]).filterNot { it.tid == tid }
        prefs[KEY_VISITED] = storeJson.encodeToString(list)
    }

    /** 批量移除浏览记录（历史段的多选删除）。 */
    suspend fun removeVisits(tids: Collection<Long>) {
        if (tids.isEmpty()) return
        val doomed = tids.toSet()
        dataStore.edit { prefs ->
            val list = decodeList<VisitedThread>(prefs[KEY_VISITED]).filterNot { it.tid in doomed }
            prefs[KEY_VISITED] = storeJson.encodeToString(list)
        }
    }

    // ------------------------------------------------ 订阅追更（本地快照）

    /**
     * 「上次看到这一串时，它有多少条回应」的本地快照。
     *
     * 订阅页靠它算出 `+N 新回应`：**只有用户真的点进过这个串**才更新，
     * 订阅列表拉到新的 `ReplyCount` 时**不更新**——否则差值立刻归零，标记永远看不到。
     * 快照里没有记录的串**不显示标记**，否则第一次打开订阅页会满屏都是新回应。
     */
    val feedSeenFlow: Flow<Map<Long, Int>> = feedStore.data.map { prefs ->
        val raw = prefs[KEY_FEED_SEEN] ?: return@map emptyMap()
        runCatching { storeJson.decodeFromString<Map<String, Int>>(raw) }
            .getOrDefault(emptyMap())
            .mapNotNull { (key, value) -> key.toLongOrNull()?.let { it to value } }
            .toMap()
    }

    /**
     * 记下「这个串我已经看到第几条回应了」。值没变就不写，避免翻页时反复落盘。
     *
     * 不按条数截断（1.3.1a）：该由 [pruneFeedSeen] 按「是否仍然订阅着」来裁剪，
     * 用一个固定条数硬砍，会把还在订阅的老串的已读状态删掉——表现就是
     * 「明明看过，却满屏都是新回应」。
     */
    suspend fun markFeedSeen(tid: Long, replyCount: Int) = feedStore.edit { prefs ->
        val map = decodeFeedSeen(prefs[KEY_FEED_SEEN]).toMutableMap()
        if (map[tid] == replyCount) return@edit
        map[tid] = replyCount
        prefs[KEY_FEED_SEEN] = storeJson.encodeToString(map.mapKeys { it.key.toString() })
    }

    /**
     * 只保留仍然订阅着的串，避免快照无限增长。
     * 仅在**完整读到过一遍订阅列表**之后调用，读失败时不要调，否则会误删。
     */
    suspend fun pruneFeedSeen(valid: Collection<Long>) {
        val keep = valid.toSet()
        feedStore.edit { prefs ->
            val map = decodeFeedSeen(prefs[KEY_FEED_SEEN])
            val pruned = map.filterKeys { it in keep }
            if (pruned.size == map.size) return@edit
            prefs[KEY_FEED_SEEN] = storeJson.encodeToString(pruned.mapKeys { it.key.toString() })
        }
    }

    private fun decodeFeedSeen(raw: String?): Map<Long, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { storeJson.decodeFromString<Map<String, Int>>(raw) }
            .getOrDefault(emptyMap())
            .mapNotNull { (key, value) -> key.toLongOrNull()?.let { it to value } }
            .toMap()
    }

    // ------------------------------------------------ 订阅列表基线（1.2.2a）

    /**
     * 订阅列表基线：某个串第一次随订阅列表出现时，它当时的回应数。
     *
     * 为什么需要它：原先「+N 新回应」只认 [feedSeen]，而那份快照只在你**点进串**时才写。
     * 于是第 2 页往后（甚至第 1 页里没点开过的串）永远算不出差值，看起来「没有更新」。
     * 有了基线，任何被展示过的串都有比较基准，`+N` 就不再只属于第 1 页。
     */
    val feedBaselineFlow: Flow<Map<Long, Int>> = feedStore.data.map { prefs ->
        decodeFeedSeen(prefs[KEY_FEED_BASELINE])
    }

    /**
     * 给这些串补上基线。**已经有的不动**——基线的意义就是「第一次见到时是多少」，
     * 见一次改一次等于永远算不出新增。
     *
     * 返回实际写入的条数（0 表示无需落盘，调用方据此决定要不要刷新界面）。
     */
    suspend fun markFeedBaseline(counts: Map<Long, Int>): Int {
        if (counts.isEmpty()) return 0
        var written = 0
        feedStore.edit { prefs ->
            val map = decodeFeedSeen(prefs[KEY_FEED_BASELINE]).toMutableMap()
            counts.forEach { (tid, count) ->
                // 回应数未知（null）时不建立基线，否则会拿 0 当基准算出假的新增
                if (tid !in map && count >= 0) {
                    map[tid] = count
                    written++
                }
            }
            if (written == 0) return@edit
            prefs[KEY_FEED_BASELINE] = storeJson.encodeToString(map.mapKeys { it.key.toString() })
        }
        return written
    }

    /**
     * 只保留仍然订阅着的串。与 [pruneFeedSeen] 同步调用、同样只在
     * **完整读到过一遍订阅列表**之后调，读失败时不要调。
     */
    suspend fun pruneFeedBaseline(valid: Collection<Long>) {
        val keep = valid.toSet()
        feedStore.edit { prefs ->
            val map = decodeFeedSeen(prefs[KEY_FEED_BASELINE])
            val pruned = map.filterKeys { it in keep }
            if (pruned.size == map.size) return@edit
            prefs[KEY_FEED_BASELINE] = storeJson.encodeToString(pruned.mapKeys { it.key.toString() })
        }
    }

    // ------------------------------------------------ 订阅列表缓存

    /**
     * 订阅列表的本地缓存（1.1.1c）。
     *
     * 为什么需要：列表原先只活在内存里，应用被划掉后台后重进就得从第 1 页
     * 重新往下滑，用户看到的是「刚加载好的全量订阅又退回没加载的样子」。
     * 现在把已加载的列表与已载页数按**订阅 ID**存一份，重进先显示缓存，
     * 再只拉第 1 页做增量——既恢复观感，也不为此多发请求。
     */
    @kotlinx.serialization.Serializable
    data class FeedCache(
        val uuid: String = "",
        val pages: Int = 1,
        val items: List<ThreadDto> = emptyList(),
        /** 上次离开时是否已经到底。恢复它，重进后就不会在列表底部白等一次空请求。 */
        val endReached: Boolean = false,
    )

    /**
     * 落盘订阅列表，**整份保留**（1.3.1a 取消 300 条上限）。
     *
     * 单个键可能到几 MB，所以它独占 [listStore]：写入只发生在刷新与加载更多，
     * 不与「进一次串就写一次」的已读快照抢同一个文件。
     */
    suspend fun saveFeedCache(uuid: String, items: List<ThreadDto>, pages: Int, endReached: Boolean) {
        if (uuid.isBlank()) return
        listStore.edit { prefs ->
            prefs[KEY_FEED_CACHE] = storeJson.encodeToString(
                FeedCache(uuid, pages, items, endReached)
            )
        }
    }

    /** 取订阅缓存；ID 对不上（换过 ID）就当作没有。 */
    suspend fun feedCache(uuid: String): FeedCache? {
        if (uuid.isBlank()) return null
        val raw = listStore.data.first()[KEY_FEED_CACHE] ?: return null
        val cache = runCatching { storeJson.decodeFromString<FeedCache>(raw) }.getOrNull()
        return cache?.takeIf { it.uuid == uuid && it.items.isNotEmpty() }
    }

    suspend fun clearFeedCache() = listStore.edit { it.remove(KEY_FEED_CACHE) }

    // ------------------------------------------------ 阅读位置

    /**
     * 阅读位置 = 楼号 + 所在页码 + 楼内像素偏移（1.1.1c 起）。
     *
     * 楼号是主锚（不会错位）；页码是加速锚——恢复时直接以该页为起点建列表，
     * 免去「先拉第 1 页再二分查找」。页码可能因删楼漂移，漂移时由调用方
     * 降级为二分查找、再降级回第 1 页。旧版（KEY_LAST_READ）只存楼号，
     * 读取时作为页码未知（page=0）的兜底。
     *
     * [offset] 是离开时锚点那一楼**被上边缘吃掉的高度**（像素）。没有它，
     * 恢复只能把整楼顶到屏幕最上面：竖屏一楼往往比一屏还高，用户就会退回
     * 半屏之前读过的地方，「定位不准」就是这么来的。
     */
    data class ReadPosition(val postId: Long, val page: Int, val offset: Int = 0)

    suspend fun lastReadPost(tid: Long): Long? =
        decodeMap(positionStore.data.first()[KEY_LAST_READ])[tid.toString()]

    suspend fun lastReadPosition(tid: Long): ReadPosition? {
        val prefs = positionStore.data.first()
        parseReadPosition(decodeStringMap(prefs[KEY_LAST_READ_V2])[tid.toString()])?.let { return it }
        // 旧版记录只有楼号，页码按未知（0）处理
        return decodeMap(prefs[KEY_LAST_READ])[tid.toString()]?.let { ReadPosition(it, 0) }
    }

    suspend fun setLastRead(tid: Long, postId: Long) = setLastRead(tid, postId, 0)

    /**
     * 记下阅读位置。
     *
     * 不按条数截断（1.3.1a）：这是**写入最频繁**的一项（每次滚动停下都会调），
     * 所以它独占 [positionStore]，体积小、写起来便宜，没有理由再限制条数。
     * 原先的 `takeLast(300)` 会让看过的第 301 个串之后失去位置，
     * 再点进去就退回第 1 页——这正是「定位不准」的另一半原因。
     */
    suspend fun setLastRead(tid: Long, postId: Long, page: Int, offset: Int = 0) =
        positionStore.edit { prefs ->
            val map = decodeStringMap(prefs[KEY_LAST_READ_V2]).toMutableMap()
            map[tid.toString()] = "$postId:$page:${offset.coerceAtLeast(0)}"
            prefs[KEY_LAST_READ_V2] = storeJson.encodeToString(map)
        }

    private fun decodeMap(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { storeJson.decodeFromString<Map<String, Long>>(raw) }
            .getOrDefault(emptyMap())
    }

    private fun decodeStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { storeJson.decodeFromString<Map<String, String>>(raw) }
            .getOrDefault(emptyMap())
    }

    suspend fun clearVisited() = dataStore.edit { it.remove(KEY_VISITED) }

    /**
     * 写入一条「我的发言」，返回这条记录最终是否真的在列表里。
     *
     * 返回值是**在 `edit` 内部算出来的**（1.3.0b）：以前是写完之后再 collect 一次
     * [myPostsFlow] 去回读，DataStore 的首次发射可能是旧快照，于是「写成功了却报失败」。
     * 现在直接看这次写进 prefs 的那份列表，没有竞态。
     */
    suspend fun recordMyPost(record: LocalPostRecord): Boolean {
        // 正文只留一段用于辨认的摘要：这条记录是本地列表展示用的，
        // 存全文会让文件随长文迅速变大（有上限也经不起一条几 KB）。
        val clipped = if (record.content.length > MAX_MY_POST_CHARS) {
            record.copy(content = record.content.take(MAX_MY_POST_CHARS))
        } else {
            record
        }
        // 饼干一栏只收 7 位身份编号。原始饼干值（虚构示例：%D0%D1…）是鉴权用的，不是身份，
        // 写进记录会在列表里显示成长串乱码（见 displayUserHashOrNull 的说明）。
        val trimmed = clipped.copy(userHash = clipped.userHash.displayUserHashOrNull().orEmpty())
        var present = false
        dataStore.edit { prefs ->
            val list = decodeList<LocalPostRecord>(prefs[KEY_MY_POSTS]).toMutableList()
            // 同一条记录的两次写入认 timestamp（1.3.0a）：发送时先按本地信息记一条，
            // 回查成功后再用服务端的楼号/正文补全，两次的 id 与 time 都可能不同，
            // 不按 timestamp 认就会变成两条重复记录。
            // timestamp 为 0 的是早期记录，不能参与这条判重（否则会互相覆盖）。
            if (trimmed.timestamp != 0L) list.removeAll { it.timestamp == trimmed.timestamp }
            list.removeAll { it.id == trimmed.id && it.id != 0L }
            list.removeAll { it.id == 0L && it.content == trimmed.content && it.time == trimmed.time }
            list.add(0, trimmed)
            // 不截断（1.3.0f）：发言记录理论无上限，只按用户的手动删除。
            prefs[KEY_MY_POSTS] = storeJson.encodeToString(list)
            present = list.any { it.timestamp == trimmed.timestamp }
        }
        return present
    }

    /** 合并服务端回查到的「我的最后一条发言」。 */
    suspend fun mergeServerPost(record: LocalPostRecord): Boolean = recordMyPost(record)

    /**
     * 写一条「我的发言」并确认落盘（1.3.0a，1.3.0b 改为直接看写入结果）。
     *
     * 为什么要在意：写盘可能因为磁盘或序列化问题失败，而「发了回复却在『我的发言』里
     * 找不到」是用户实际遇到过的现象。返回 false 时界面应当说明「已发出，但本地记录
     * 未成功」并提供重试 —— 不要报发送失败，帖子已经上去了，重发只会重复。
     */
    suspend fun recordMyPostChecked(record: LocalPostRecord): Boolean {
        // 磁盘偶发 IO 失败很常见（空间紧张、正在被别的进程占用），再试一次基本就过了。
        // 仍然失败才算"没记上"，界面据此提示 —— 不要因为一次抖动就弹窗。
        repeat(2) { attempt ->
            try {
                if (recordMyPost(record)) return true
            } catch (t: Throwable) {
                // 落在下一轮重试；两轮都失败时返回 false
            }
            if (attempt == 0) kotlinx.coroutines.delay(80)
        }
        return false
    }

    suspend fun clearMyPosts() = dataStore.edit { it.remove(KEY_MY_POSTS) }

    /** 批量删除发言记录（按记录时间戳，一次一条时代号可能与其他记录相同）。 */
    suspend fun removeMyPosts(timestamps: Collection<Long>) {
        if (timestamps.isEmpty()) return
        val doomed = timestamps.toSet()
        dataStore.edit { prefs ->
            val list = decodeList<LocalPostRecord>(prefs[KEY_MY_POSTS])
                .filterNot { it.timestamp in doomed }
            prefs[KEY_MY_POSTS] = storeJson.encodeToString(list)
        }
    }

    private inline fun <reified T> decodeList(raw: String?): List<T> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { storeJson.decodeFromString<List<T>>(raw) }.getOrDefault(emptyList())
    }
}

/**
 * 屏蔽名单。
 *
 * 两种屏蔽的**作用范围不一样**，别混：
 *
 * - **按来源版块隐藏** —— 只有**时间线**有这个概念。时间线是多个版块的合成流，
 *   用户在这里决定「哪些版块的内容不要出现在这条线上」。
 *   名单**按时间线分别保存**：在「综合线」里隐藏某个版块，不影响「创作线」。
 *   桶键 [DEFAULT_SCOPE]（`"*"`）是**默认名单**，适用于尚未单独设置过的时间线；
 *   某条时间线一旦被单独编辑过，就只认自己的那份，不再看默认。
 *   版块页本身是单一版块，没有「按来源版块隐藏」的余地，不做这个功能。
 * - **屏蔽单串** —— 贯穿所有列表（版块页、时间线、订阅、历史）。
 *
 * 全部只存在本机，**不向服务端提交任何东西**——屏蔽的含义是「我自己不想看见」，
 * 不是让内容消失。所以过滤只在本地进行，浏览历史照常记录。
 *
 * 1.0.x 只有一份**全局**版块名单加一个全局开关，且对所有列表源一律生效
 * （版块页也被过滤），那是错位的。这里改成按时间线分桶；
 * 旧键只在读取时兼容一次，之后第一次写入就会清掉。
 */
class BlockStore(private val dataStore: DataStore<Preferences>) {

    companion object {
        // ---- 1.0.x 的旧键，只读一次做迁移 ----
        private val KEY_LEGACY_BLOCKED_BOARDS = stringPreferencesKey("blocked_boards")
        private val KEY_LEGACY_TIMELINE_FILTER = booleanPreferencesKey("timeline_block_filter")

        private val KEY_BOARD_SCOPES = stringPreferencesKey("blocked_boards_by_timeline")
        private val KEY_BLOCKED_THREADS = stringPreferencesKey("blocked_threads")
        private val KEY_SOURCE_BOARDS = stringPreferencesKey("timeline_source_boards")

        /** 屏蔽的饼干（1.2.2b）。按 userHash 存，理由见 [com.qihaodao.xdnmb.data.model.BlockedCookie]。 */
        private val KEY_BLOCKED_COOKIES = stringPreferencesKey("blocked_cookies")

        /** 默认桶的键：尚未单独设置过的时间线都用它。 */
        const val DEFAULT_SCOPE = "*"

        const val MAX_BLOCKED_THREADS = 2000
        const val MAX_SOURCE_BOARDS = 200
        const val MAX_BLOCKED_COOKIES = 500

        /** 时间线 id 对应的桶键。 */
        fun scopeKey(timelineId: Long?): String = timelineId?.toString() ?: DEFAULT_SCOPE

        /** 某条时间线实际生效的版块名单：有单独配置就用自己的，否则继承默认。 */
        fun effectiveBoards(
            scopes: Map<String, List<BlockedBoard>>,
            timelineId: Long,
        ): List<BlockedBoard> = scopes[timelineId.toString()] ?: scopes[DEFAULT_SCOPE].orEmpty()

        /** 默认名单（所有未单独设置过的时间线共用）。 */
        fun defaultBoards(scopes: Map<String, List<BlockedBoard>>): List<BlockedBoard> =
            scopes[DEFAULT_SCOPE].orEmpty()

        /** 这条时间线是否被单独设置过（false = 正在继承默认名单）。 */
        fun hasOwnScope(scopes: Map<String, List<BlockedBoard>>, timelineId: Long): Boolean =
            scopes.containsKey(timelineId.toString())
    }

    // ------------------------------------------------ 读

    /**
     * 读出版块名单的全部桶。
     *
     * 新键**存在**就只认新键——`{}` 也是用户清空后的结果，不能回落成旧名单。
     * 只有新键从未写过时，才去看 1.0.x 的旧全局名单：当初用户若把
     * 「时间线过滤」总开关关掉了，就等于从没屏蔽过任何版块。
     */
    private fun Preferences.scopedBoards(): Map<String, List<BlockedBoard>> {
        this[KEY_BOARD_SCOPES]?.let { return decodeScopes(it) }
        if (this[KEY_LEGACY_TIMELINE_FILTER] == false) return emptyMap()
        val legacy = decode<BlockedBoard>(this[KEY_LEGACY_BLOCKED_BOARDS])
        if (legacy.isEmpty()) return emptyMap()
        return mapOf(DEFAULT_SCOPE to legacy)
    }

    /** 按时间线分桶的版块名单（键是时间线 id 或 [DEFAULT_SCOPE]）。 */
    val blockedBoardsFlow: Flow<Map<String, List<BlockedBoard>>> = dataStore.data.map { prefs ->
        prefs.scopedBoards()
    }

    /** 某条时间线实际生效的版块名单。 */
    fun boardScopesFlowFor(timelineId: Long): Flow<List<BlockedBoard>> =
        dataStore.data.map { prefs -> effectiveBoards(prefs.scopedBoards(), timelineId) }

    /** 某条时间线实际生效的版块 id，串列表过滤用。 */
    fun blockedBoardIdsFlowFor(timelineId: Long): Flow<Set<Long>> =
        boardScopesFlowFor(timelineId).map { list -> list.map { it.id }.toSet() }

    val blockedThreadsFlow: Flow<List<BlockedThread>> = dataStore.data.map {
        decode(it[KEY_BLOCKED_THREADS])
    }

    /**
     * 屏蔽的饼干名单（1.2.2b）。
     *
     * 用法与屏蔽串不同：这里屏蔽的是**人**，于是
     *  - 列表里由该饼干发布的串不再出现；
     *  - 串内该饼干发的回应不再出现（楼主也算，但楼主帖本身仍会显示——
     *    否则点进来的串会变成空白，用户会以为加载失败）；
     *  - 引用小窗里不显示。
     * 「我的发言」「浏览历史」**不滤** —— 那是用户自己的记录，滤掉等于数据丢失。
     */
    val blockedCookiesFlow: Flow<List<BlockedCookie>> = dataStore.data.map {
        decode(it[KEY_BLOCKED_COOKIES])
    }

    /** 只有 userHash 的集合，供各列表做过滤。 */
    val blockedCookieHashesFlow: Flow<Set<String>> = blockedCookiesFlow.map { list ->
        list.map { it.userHash.lowercase() }.toSet()
    }

    suspend fun blockCookie(userHash: String, name: String = "") {
        val value = userHash.trim()
        if (value.isBlank()) return
        dataStore.edit { prefs ->
            val list = decode<BlockedCookie>(prefs[KEY_BLOCKED_COOKIES]).toMutableList()
            val index = list.indexOfFirst { it.userHash.equals(value, ignoreCase = true) }
            if (index >= 0) {
                // 已经屏蔽过：只更新显示名，不重复追加
                if (name.isNotBlank() && list[index].name.isBlank()) {
                    list[index] = list[index].copy(name = name.trim())
                }
            } else {
                list.add(0, BlockedCookie(value, name.trim(), System.currentTimeMillis()))
            }
            prefs[KEY_BLOCKED_COOKIES] =
                storeJson.encodeToString(list.take(MAX_BLOCKED_COOKIES))
        }
    }

    suspend fun unblockCookie(userHash: String) = dataStore.edit { prefs ->
        val list = decode<BlockedCookie>(prefs[KEY_BLOCKED_COOKIES])
            .filterNot { it.userHash.equals(userHash, ignoreCase = true) }
        prefs[KEY_BLOCKED_COOKIES] = storeJson.encodeToString(list)
    }

    suspend fun clearCookies() = dataStore.edit { it.remove(KEY_BLOCKED_COOKIES) }

    // ------------------------------------------------ 写

    /**
     * 编辑一个桶的版块名单。
     *
     * 还没单独配置过的时间线，**先把继承来的名单落成自己的再改**——
     * 否则「取消勾选」会被当成「尚未配置」，下一轮又回去继承默认名单。
     */
    private suspend fun editScope(scope: String, transform: (MutableList<BlockedBoard>) -> Unit) =
        dataStore.edit { prefs ->
            val scopes = prefs.scopedBoards().toMutableMap()
            val current = scopes[scope]?.toMutableList()
                ?: scopes[DEFAULT_SCOPE].orEmpty().toMutableList()
            transform(current)
            scopes[scope] = current
            prefs.writeScopes(scopes)
        }

    private fun MutablePreferences.writeScopes(scopes: Map<String, List<BlockedBoard>>) {
        this[KEY_BOARD_SCOPES] = storeJson.encodeToString(scopes)
        // 已经落到新键上了，旧键留着只会干扰下一轮的迁移判断
        remove(KEY_LEGACY_BLOCKED_BOARDS)
        remove(KEY_LEGACY_TIMELINE_FILTER)
    }

    /**
     * 在时间线里隐藏一个来源版块。
     *
     * [timelineId] 为 null 表示写进**默认名单**（对所有未单独设置的时间线生效）。
     * 串详情里的「屏蔽「版块名」」不知道用户在看哪条时间线，就落到这里。
     */
    suspend fun blockBoard(timelineId: Long?, boardId: Long, name: String) =
        editScope(scopeKey(timelineId)) { list ->
            if (list.none { it.id == boardId }) {
                list.add(
                    0,
                    BlockedBoard(id = boardId, name = name, blockedAt = System.currentTimeMillis()),
                )
            }
        }

    suspend fun unblockBoard(timelineId: Long?, boardId: Long) =
        editScope(scopeKey(timelineId)) { list -> list.removeAll { it.id == boardId } }

    /** 清空一个桶（[timelineId] 为 null 即清空默认名单）。 */
    suspend fun clearBoards(timelineId: Long?) = editScope(scopeKey(timelineId)) { it.clear() }

    /** 去掉某条时间线的单独配置，回落到默认名单。没配置过就什么都不做。 */
    suspend fun resetBoardsToDefault(timelineId: Long) = dataStore.edit { prefs ->
        val scopes = prefs.scopedBoards().toMutableMap()
        if (scopes.remove(timelineId.toString()) != null) prefs.writeScopes(scopes)
    }

    // ------------------------------------------------ 时间线的来源版块（候选清单用）

    /**
     * 每条时间线「历史上出现过」的来源版块 id。
     *
     * 站点**没有**「某条时间线包含哪些版块」的接口，候选清单只能从已加载到的串里
     * 归纳出来。所以按时间线累计记一份，管理弹窗里才不至于只剩当前这一屏。
     */
    val sourceBoardsFlow: Flow<Map<String, List<Long>>> = dataStore.data.map { prefs ->
        decodeLongMap(prefs[KEY_SOURCE_BOARDS])
    }

    suspend fun rememberSourceBoards(timelineId: Long, boardIds: Collection<Long>) {
        if (boardIds.isEmpty()) return
        dataStore.edit { prefs ->
            val map = decodeLongMap(prefs[KEY_SOURCE_BOARDS]).toMutableMap()
            val key = timelineId.toString()
            val merged = LinkedHashSet(map[key].orEmpty())
            // 没有新面孔就别写了，翻页时会一直调到这里
            if (!merged.addAll(boardIds)) return@edit
            map[key] = merged.toList().takeLast(MAX_SOURCE_BOARDS)
            prefs[KEY_SOURCE_BOARDS] = storeJson.encodeToString(map)
        }
    }

    // ------------------------------------------------ 单串

    suspend fun blockThread(tid: Long, title: String = "", preview: String = "") =
        dataStore.edit { prefs ->
            val list = decode<BlockedThread>(prefs[KEY_BLOCKED_THREADS]).toMutableList()
            list.removeAll { it.tid == tid }
            list.add(
                0,
                BlockedThread(
                    tid = tid,
                    title = title,
                    preview = preview,
                    blockedAt = System.currentTimeMillis(),
                ),
            )
            prefs[KEY_BLOCKED_THREADS] = storeJson.encodeToString(list.take(MAX_BLOCKED_THREADS))
        }

    suspend fun unblockThread(tid: Long) = dataStore.edit { prefs ->
        val list = decode<BlockedThread>(prefs[KEY_BLOCKED_THREADS]).filterNot { it.tid == tid }
        prefs[KEY_BLOCKED_THREADS] = storeJson.encodeToString(list)
    }

    suspend fun clearThreads() = dataStore.edit { it.remove(KEY_BLOCKED_THREADS) }

    private inline fun <reified T> decode(raw: String?): List<T> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { storeJson.decodeFromString<List<T>>(raw) }.getOrDefault(emptyList())
    }

    private fun decodeScopes(raw: String?): Map<String, List<BlockedBoard>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { storeJson.decodeFromString<Map<String, List<BlockedBoard>>>(raw) }
            .getOrDefault(emptyMap())
    }

    private fun decodeLongMap(raw: String?): Map<String, List<Long>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { storeJson.decodeFromString<Map<String, List<Long>>>(raw) }
            .getOrDefault(emptyMap())
    }
}
