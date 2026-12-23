package com.qihaodao.xdnmb.data.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.qihaodao.xdnmb.ui.content.KaomojiCatalog
import com.qihaodao.xdnmb.ui.content.KaomojiItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/** 自建颜文字。用户自己加的那批，与内置条目地位相同（可收藏、可插入、可删）。 */
@Serializable
data class KaomojiCustom(
    val id: String,
    val text: String,
    /** 简称，可为空。为空时按 [KaomojiCatalog.shortLabel] 自动截断。 */
    val name: String = "",
    val createdAt: Long = 0L,
)

/** [KaomojiStore.add] 的结果。名字/内容的问题要逐项说清楚，不能只回一个 false。 */
enum class KaomojiAdd {
    OK,

    /** 内容去掉空白后是空的 */
    BLANK,

    /** 归一化之后与已有条目重复（内置的也算） */
    DUPLICATE,

    /** 条数到顶 */
    TOO_MANY,

    /** 单条内容过长。与「条数到顶」分开，用户才知道该删哪一边（1.3.4a） */
    TOO_LONG,
}

/**
 * 自建颜文字与收藏（1.3.4）。
 *
 * 两个新键，**不动任何旧键**——升级不会丢任何既有数据：
 * - `kaomoji_custom`：JSON 数组，自建条目。数组顺序 = 添加顺序，界面上新加的排在前面。
 * - `kaomoji_favorites`：JSON 数组，只存**归一化后的内容键**（见 [KaomojiCatalog.normalize]）。
 *   不存下标、不存 id：内置清单将来增删条目时收藏不会错位。
 *
 * 放在 core 库：体积小（200 条自建也就十几 KB）、写入频率低（用户手动加/收藏），
 * 与「每次滚动都写」的位置库分开。
 */
class KaomojiStore(private val dataStore: DataStore<Preferences>) {

    companion object {
        val KEY_CUSTOM = stringPreferencesKey("kaomoji_custom")
        val KEY_FAVORITES = stringPreferencesKey("kaomoji_favorites")

        /** 自建条数上限。面板要能一眼扫完，太多反而找不到东西。 */
        const val MAX_CUSTOM = 200

        /**
         * 单条内容的最大字数。
         *
         * 原为 200，1.3.4f 放宽到 2000：ASCII 画这类颜文字动辄十几行、上百字符
         * 就算得出来（用户 2026-10-28 给的「举高高」约 190 字），200 的旧上限
         * 会让粘贴进来的整幅画直接被截断。
         */
        const val MAX_TEXT = 2000

        /** 简称的最大字数。格子里放不下更多。 */
        const val MAX_NAME = 10

        /**
         * 落库前的整理：**只去尾部空白，保留开头的空格与换行**。
         *
         * 1.3.4f 之前这里用的是 `trim()`，把开头的全角空格和换行一起削掉了 ——
         * 而 ASCII 画类颜文字正是靠缩进对齐的，削掉开头就整幅塌掉（就是
         * 「( ﾟ∀。)」那种单行条目看不出问题，一到多行画上就散架）。
         * 换行统一成 \n，避免不同来源混进 \r。
         */
        fun tidy(raw: String): String = raw.replace("\r\n", "\n").replace('\r', '\n').trimEnd()
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    /** 自建条目，新加的在前。 */
    val customFlow: Flow<List<KaomojiCustom>> = dataStore.data.map { decodeCustom(it[KEY_CUSTOM]) }

    /** 收藏的内容键（已归一化）。 */
    val favoritesFlow: Flow<Set<String>> = dataStore.data.map { decodeFavorites(it[KEY_FAVORITES]) }

    suspend fun customs(): List<KaomojiCustom> = decodeCustom(dataStore.data.first()[KEY_CUSTOM])

    suspend fun favorites(): Set<String> = decodeFavorites(dataStore.data.first()[KEY_FAVORITES])

    /**
     * 加一条自建。
     *
     * 判重同时看**内置清单**与已有自建：归一化之后相同就不让加，
     * 否则面板里会出现两个长得一样的格子，用户会以为收藏丢了。
     */
    suspend fun add(rawText: String, rawName: String): KaomojiAdd {
        val text = tidy(rawText)
        if (text.isBlank()) return KaomojiAdd.BLANK
        if (text.length > MAX_TEXT) return KaomojiAdd.TOO_LONG
        val name = rawName.trim().take(MAX_NAME)
        val key = KaomojiCatalog.normalize(text)
        var outcome: KaomojiAdd = KaomojiAdd.BLANK
        dataStore.edit { prefs ->
            val current = decodeCustom(prefs[KEY_CUSTOM])
            val builtInKeys = KaomojiCatalog.BUILT_IN.map { it.key }.toSet()
            outcome = when {
                current.size >= MAX_CUSTOM -> KaomojiAdd.TOO_MANY
                key.isBlank() -> KaomojiAdd.BLANK
                key in builtInKeys || current.any { KaomojiCatalog.normalize(it.text) == key } ->
                    KaomojiAdd.DUPLICATE
                else -> {
                    val item = KaomojiCustom(
                        id = UUID.randomUUID().toString().replace("-", "").take(12),
                        text = text,
                        name = name,
                        createdAt = System.currentTimeMillis(),
                    )
                    prefs[KEY_CUSTOM] = json.encodeToString(listOf(item) + current)
                    KaomojiAdd.OK
                }
            }
        }
        return outcome
    }

    /**
     * 改一条自建颜文字的简称（1.3.4d）。
     *
     * 简称只存在自建条目上——内置的 141 条由清单自己带显示名，收藏只是一组键，
     * 都没地方放用户自己的叫法，所以这个方法只对自建生效。
     * 留空即清掉简称，格子回到显示原文。
     *
     * 返回 false 表示没找到这一条（例如在别的页面被删掉了）。
     */
    suspend fun updateName(id: String, rawName: String): Boolean {
        if (id.isBlank()) return false
        val name = rawName.trim().take(MAX_NAME)
        var found = false
        dataStore.edit { prefs ->
            val current = decodeCustom(prefs[KEY_CUSTOM])
            if (current.none { it.id == id }) return@edit
            found = true
            prefs[KEY_CUSTOM] = json.encodeToString(
                current.map { if (it.id == id) it.copy(name = name) else it },
            )
        }
        return found
    }

    /** 删一条自建。顺带清掉它的收藏，免得收藏键一直悬着。 */
    suspend fun remove(id: String) {
        if (id.isBlank()) return
        dataStore.edit { prefs ->
            val current = decodeCustom(prefs[KEY_CUSTOM])
            val target = current.firstOrNull { it.id == id } ?: return@edit
            prefs[KEY_CUSTOM] = json.encodeToString(current.filterNot { it.id == id })
            val key = KaomojiCatalog.normalize(target.text)
            val favorites = decodeFavorites(prefs[KEY_FAVORITES])
            if (key in favorites) {
                prefs[KEY_FAVORITES] = json.encodeToString(favorites - key)
            }
        }
    }

    /** 收藏 / 取消收藏。返回操作之后是否为收藏状态。 */
    suspend fun setFavorite(key: String, favorite: Boolean): Boolean {
        if (key.isBlank()) return false
        var now = favorite
        dataStore.edit { prefs ->
            val current = decodeFavorites(prefs[KEY_FAVORITES]).toMutableSet()
            if (favorite) current.add(key) else current.remove(key)
            now = key in current
            prefs[KEY_FAVORITES] = json.encodeToString(current)
        }
        return now
    }

    /** 把自建条目转成面板用的条目。 */
    fun toItem(custom: KaomojiCustom): KaomojiItem = KaomojiItem(
        text = custom.text,
        label = custom.name.takeIf { it.isNotBlank() },
        customId = custom.id,
    )

    private fun decodeCustom(raw: String?): List<KaomojiCustom> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<KaomojiCustom>>(raw) }
            .getOrDefault(emptyList())
            .filter { it.id.isNotBlank() && it.text.isNotBlank() }
    }

    private fun decodeFavorites(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return runCatching { json.decodeFromString<List<String>>(raw) }
            .getOrDefault(emptyList())
            .filter { it.isNotBlank() }
            .toSet()
    }
}
