package com.qihaodao.xdnmb.data.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.qihaodao.xdnmb.data.model.CookieProfile
import com.qihaodao.xdnmb.data.net.CookieProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * 饼干仓库。
 *
 * 平台机制要点：
 * - 饼干本质就是 `userhash` 这个 Cookie，值可能是百分号编码的二进制串，
 *   必须原样发送，不能解码。
 * - 浏览与发布共用同一块「当前饼干」，发帖面板里可以临时改选。
 * - 蓝岛等客户端用二维码分享饼干，内容是 {"cookie":"...","name":"..."}，本项目双向兼容。
 */
class CookieStore(
    private val dataStore: DataStore<Preferences>,
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true; explicitNulls = false },
) : CookieProvider {

    companion object {
        private val KEY_COOKIES = stringPreferencesKey("cookies")
        /**
         * 当前使用的饼干。浏览与发布共用这一块。
         * 键名沿用 active_read_cookie 不变，避免老用户升级后已选饼干丢失。
         */
        private val KEY_ACTIVE_READ = stringPreferencesKey("active_read_cookie")

        /**
         * 平台限制：一个账号最多只能领 5 块饼干（网页版用户系统的上限）。
         * 这里按 5 来约束，导入超过时给出明确提示而不是静默失败。
         */
        const val MAX_COOKIES = 5

        /**
         * 从浏览器 Cookie 罐里拿到的原始值可能是裸二进制。
         * 服务端接受的是百分号编码形式，所以这里按需转一次。
         */
        fun normalizeCaptured(raw: String): String {
            val value = raw.trim().removeSurrounding("\"")
            if (value.isEmpty()) return value
            val needsEncoding = value.any { it.code < 0x20 || it.code > 0x7e }
            if (!needsEncoding) return value

            val sb = StringBuilder(value.length * 3)
            value.forEach { ch ->
                val code = ch.code
                when {
                    code in 0x21..0x7e -> sb.append(ch)
                    code <= 0xFF -> sb.append('%').append(HEX[code shr 4]).append(HEX[code and 0xF])
                    else -> ch.toString().toByteArray(Charsets.UTF_8).forEach { b ->
                        val v = b.toInt() and 0xFF
                        sb.append('%').append(HEX[v shr 4]).append(HEX[v and 0xF])
                    }
                }
            }
            return sb.toString()
        }

        /** 从一整串 Cookie 头里挑出 userhash 的值。 */
        fun extractUserHash(cookieHeader: String): String? {
            val match = Regex("""(?:^|;\s*)userhash=([^;]*)""").find(cookieHeader) ?: return null
            return match.groupValues[1].trim().takeIf { it.isNotEmpty() }
        }

        private val HEX = "0123456789ABCDEF".toCharArray()

        /** 导入解析用的 Json：宽松，多几个字段也无所谓。 */
        private val IMPORT_JSON = Json {
            ignoreUnknownKeys = true
            isLenient = true
            explicitNulls = false
        }

        /**
         * 解析导入内容，支持三种形态：
         * 1. 其他客户端的饼干二维码 JSON：`{"cookie":"...","name":"..."}`
         * 2. 带查询参数的链接：`https://...?cookie=...&name=...`
         * 3. 直接粘贴的 userhash 值或完整 Cookie 串
         *
         * 放在伴生对象里，是为了让单元测试能直接覆盖，不必先搭一个 DataStore。
         */
        fun parseImport(raw: String): ImportPayload {
            val text = raw.trim()
            require(text.isNotEmpty()) { "饼干内容不能为空" }

            if (text.startsWith("{")) {
                parseQrJson(text)?.let { return it }
                throw IllegalArgumentException("这段内容里没有找到饼干，请确认后再试")
            }

            if (text.startsWith("http://", true) || text.startsWith("https://", true)) {
                val cookie = extractQuery(text, "cookie") ?: extractQuery(text, "userhash")
                if (!cookie.isNullOrBlank()) {
                    return ImportPayload(cookie.trim(), extractQuery(text, "name"))
                }
            }

            return ImportPayload(text, null)
        }

        /**
         * 解析二维码 JSON。
         *
         * 先走正规 JSON。有些二维码里的 cookie 值带**未转义的控制字符**（直接从浏览器
         * Cookie 罐导出时会出现），严格解析会失败——这时退回用正则抠字段，并把控制字符
         * 重新编码成 `%XX`。站点接受的就是百分号编码的原文，客户端**不做反向解码**，
         * 所以这一步是规范化，不是解码。
         */
        private fun parseQrJson(text: String): ImportPayload? {
            val obj = runCatching {
                IMPORT_JSON.parseToJsonElement(text) as? JsonObject
            }.getOrNull()
            if (obj != null) {
                val cookie = obj["cookie"]?.let { (it as? JsonPrimitive)?.contentOrNull }
                    ?: obj["userhash"]?.let { (it as? JsonPrimitive)?.contentOrNull }
                val name = obj["name"]?.let { (it as? JsonPrimitive)?.contentOrNull }
                if (!cookie.isNullOrBlank()) {
                    // 同样过一遍规范化：宽松模式下控制字符可能被原样读进来
                    return ImportPayload(normalizeCaptured(cookie.trim()), name?.trim())
                }
            }

            val cookie = jsonStringField(text, "cookie")
                ?: jsonStringField(text, "userhash")
                ?: return null
            return ImportPayload(cookie, jsonStringField(text, "name"))
        }

        /** 从（可能不严格的）JSON 文本里抠一个字符串字段，并把裸控制字符规范化。 */
        private fun jsonStringField(text: String, key: String): String? {
            val match = Regex(""""$key"\s*:\s*"((?:[^"\\]|\\.)*)"""").find(text) ?: return null
            val unescaped = match.groupValues[1].replace("\\\"", "\"").replace("\\\\", "\\")
            return normalizeCaptured(unescaped).takeIf { it.isNotBlank() }
        }

        /**
         * 从链接里取出某个查询参数。
         *
         * **刻意不做 URL 解码**：饼干值本身通常就是百分号编码的二进制，
         * 再解一次会把它毁掉。站点要的是原样的值。
         */
        private fun extractQuery(url: String, key: String): String? =
            Regex("""[?&]$key=([^&#]+)""").find(url)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.isNotEmpty() }

        /**
         * 给一块没有名字的饼干猜个显示名。
         *
         * 岛上饼干的值大多是百分号编码的二进制（中间可能夹几个裸字符），
         * 解出来一定是乱码。判断依据是**百分号编码占了大半长度**：这种情况直接叫
         * 「饼干」，让用户自己在列表里改名，不硬凑一个假名字。
         */
        fun guessNameOf(value: String): String {
            val percentChars = PERCENT_GROUP.findAll(value).count() * 3
            if (percentChars * 2 > value.length) return "饼干"
            val decoded = runCatching {
                java.net.URLDecoder.decode(value, "UTF-8")
            }.getOrDefault(value)
            val ascii = decoded.filter { it.isLetterOrDigit() }.take(7)
            return if (ascii.length >= 2) ascii else "饼干"
        }

        private val PERCENT_GROUP = Regex("""%[0-9A-Fa-f]{2}""")
    }

    val cookiesFlow: Flow<List<CookieProfile>> = dataStore.data.map { decode(it[KEY_COOKIES]) }

    val activeReadIdFlow: Flow<String?> = dataStore.data.map { it[KEY_ACTIVE_READ] }

    /** 当前饼干。浏览与发布共用同一块——读写分离已移除。 */
    val activeReadFlow: Flow<CookieProfile?> = combine(cookiesFlow, activeReadIdFlow) { list, id ->
        list.firstOrNull { it.id == id }
    }

    // ------------------------------------------------------------ CookieProvider

    override suspend fun readCookieHeader(): String? =
        headerOf(activeReadFlow.first()?.userHash)

    /** 发布同样使用当前饼干。 */
    override suspend fun postCookieHeader(): String? =
        headerOf(activeReadFlow.first()?.userHash)

    /** 把一块饼干的值规范成 Cookie 头的值（供发帖时指定饼干使用）。 */
    fun buildCookieHeader(raw: String?): String? = headerOf(raw)

    /** 把存下来的原始值规范成 Cookie 头的值。 */
    private fun headerOf(raw: String?): String? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (COOKIE_HEADER_PREFIX.containsMatchIn(value)) value else "userhash=$value"
    }

    // ------------------------------------------------------------ 增删改查

    suspend fun save(
        rawValue: String,
        name: String? = null,
        remark: String = "",
        id: String? = null,
        /**
         * 本机还没有「使用中」的饼干时，是否允许把这一块顺带设为使用中。
         * 导入时验不了（例如断网）要传 false —— 不能让一块没被服务端认过的饼干
         * 悄悄变成发帖用的那一块，否则失败会一直推迟到用户真的去发帖时才暴露。
         */
        mayActivate: Boolean = true,
    ): CookieProfile {
        val value = rawValue.trim()
        require(value.isNotEmpty()) { "饼干内容不能为空" }
        var saved: CookieProfile? = null
        dataStore.edit { prefs ->
            val list = decode(prefs[KEY_COOKIES]).toMutableList()
            val existingIndex = list.indexOfFirst {
                it.id == id || it.userHash == value
            }
            val target = if (existingIndex >= 0) {
                val old = list[existingIndex]
                old.copy(
                    userHash = value,
                    // 原始值变了 = 换成了另一块饼干，旧的站点编号不再适用（1.3.17j）
                    siteUserHash = if (old.userHash == value) old.siteUserHash else "",
                    name = name?.takeIf { it.isNotBlank() } ?: old.name,
                    remark = if (remark.isNotBlank()) remark else old.remark,
                )
            } else {
                if (list.size >= MAX_COOKIES) throw CookieLimitException(MAX_COOKIES)
                CookieProfile(
                    id = "c" + System.currentTimeMillis(),
                    name = name?.takeIf { it.isNotBlank() } ?: guessName(value),
                    userHash = value,
                    remark = remark,
                    createdAt = System.currentTimeMillis(),
                )
            }
            if (existingIndex >= 0) list[existingIndex] = target else list.add(target)
            prefs[KEY_COOKIES] = json.encodeToString(list)
            if (mayActivate && prefs[KEY_ACTIVE_READ].isNullOrBlank()) {
                prefs[KEY_ACTIVE_READ] = target.id
            }
            saved = target
        }
        // edit 一定执行过（异常会直接抛出去），这里只是给类型系统一个交代；
        // 换成带消息的检查，真出现意外时日志里能看出是哪一步
        return checkNotNull(saved) { "饼干未能保存" }
    }

    suspend fun updateRemark(id: String, remark: String) {
        mutate { list ->
            list.map { if (it.id == id) it.copy(remark = remark.trim()) else it }
        }
    }

    suspend fun updateName(id: String, name: String) {
        mutate { list ->
            list.map { if (it.id == id) it.copy(name = name.trim()) else it }
        }
    }

    suspend fun delete(id: String) {
        dataStore.edit { prefs ->
            val list = decode(prefs[KEY_COOKIES]).filterNot { it.id == id }
            prefs[KEY_COOKIES] = json.encodeToString(list)
            if (prefs[KEY_ACTIVE_READ] == id) prefs.remove(KEY_ACTIVE_READ)
        }
    }

    suspend fun setActiveRead(id: String?) = dataStore.edit { prefs ->
        if (id == null) prefs.remove(KEY_ACTIVE_READ) else prefs[KEY_ACTIVE_READ] = id
    }

    /**
     * 调整顺序（1.2.2b）。
     *
     * 用「上移 / 下移」而不是拖拽：拖拽在长列表里与滚动打架，窄屏尤其难命中；
     * 上移下移在 TalkBack 下也能用，而且不会误触。
     * 移动后把顺序**归一化**成 1..n 再落盘，避免 order 值越拖越乱。
     */
    suspend fun move(id: String, up: Boolean) {
        dataStore.edit { prefs ->
            val list = decode(prefs[KEY_COOKIES]).toMutableList()
            val index = list.indexOfFirst { it.id == id }
            if (index < 0) return@edit
            val target = if (up) index - 1 else index + 1
            if (target !in list.indices) return@edit
            val item = list.removeAt(index)
            list.add(target, item)
            val normalized = list.mapIndexed { i, profile -> profile.copy(order = i + 1) }
            prefs[KEY_COOKIES] = json.encodeToString(normalized)
        }
    }

    private suspend fun mutate(block: (List<CookieProfile>) -> List<CookieProfile>) {
        dataStore.edit { prefs ->
            val updated = block(decode(prefs[KEY_COOKIES]))
            prefs[KEY_COOKIES] = json.encodeToString(updated)
        }
    }

    // ------------------------------------------------------------ 编解码 / 导入

    private fun decode(raw: String?): List<CookieProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = runCatching { json.parseToJsonElement(raw) as? JsonArray }.getOrNull()
            ?: return emptyList()
        // 逐条解析：某一条坏掉不该把整份名单一起丢掉（以前整份解析失败就返回空列表，
        // 表现成「饼干全没了」，很难查）。
        return array.mapNotNull { element ->
            runCatching { json.decodeFromJsonElement<CookieProfile>(element) }.getOrNull()
        }.sortedWith(SHOW_ORDER)
    }

    /**
     * 列表显示顺序：先按用户排好的 [CookieProfile.order]，未排序（0）的排在后面，
     * 同一档内按创建时间从早到晚。
     *
     * 这样老版本升级上来（全部 order = 0）顺序与以前完全一致，不会莫名跳位。
     */
    private val SHOW_ORDER = compareBy<CookieProfile>(
        { if (it.order > 0) it.order else Int.MAX_VALUE },
        { it.createdAt },
    )

    /** 猜名字的实现在 companion 里，方便单测直接调。 */
    private fun guessName(value: String): String = guessNameOf(value)

    private val COOKIE_HEADER_PREFIX = Regex("""^[A-Za-z0-9_]+=""")

    /**
     * 解析导入内容，支持三种形态：
     * 1. 蓝岛等客户端的饼干二维码 JSON：{"cookie":"...","name":"..."}
     * 2. 带查询参数的链接：https://...?cookie=...&name=...
     * 3. 直接粘贴的 userhash 值或完整 Cookie 串
     */
    /** 解析导入内容。实现在 companion 里，方便单测直接覆盖。 */
    fun parseImportPayload(raw: String): ImportPayload = parseImport(raw)

    /** 导出成与其他客户端兼容的二维码内容。 */
    fun buildExportPayload(profile: CookieProfile): String =
        """{"cookie":"${profile.userHash}","name":"${profile.name}"}"""
}

data class ImportPayload(val cookie: String, val name: String?)

class CookieLimitException(max: Int) :
    IllegalStateException("最多可保存 $max 块饼干（与岛内账号限制一致），请先删除一块后再导入")
