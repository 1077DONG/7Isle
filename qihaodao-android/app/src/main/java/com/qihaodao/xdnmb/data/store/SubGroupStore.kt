package com.qihaodao.xdnmb.data.store

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.qihaodao.xdnmb.data.model.SubGroup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/** [SubGroupStore.create] 的结果。分类名的问题要能逐项说清楚，不能只回一个 null。 */
sealed class GroupCreate {
    data class Ok(val group: SubGroup) : GroupCreate()

    /** 名字去掉空白后是空的 */
    object Blank : GroupCreate()

    /** 与本机已有的分类重名（不区分大小写） */
    object Duplicate : GroupCreate()

    /** 用了「默认分类」「全部」这类保留名，界面上会出现两个同名 chip 而含义不同 */
    object Reserved : GroupCreate()

    /** 数量到顶 */
    object TooMany : GroupCreate()
}

/**
 * 分类排序的统一模型（1.3.20 #6）。
 *
 * 存量存储是「`sub_groups` 数组顺序 + `group_default_index` 插槽」两把钥匙：
 * 默认分类不在自建数组里。界面上的顺序则是一条「默认分类 + 自建分类」的统一列表。
 * 这里把两边的换算、移动、删除修正都收成纯函数；存储操作在**一次 edit** 里原子写回两键，
 * 上移 / 下移箭头与拖动共用同一条重排路径。
 */
const val DEFAULT_ORDER_KEY = "\u0000default"

/** 默认分类的显示名；管理弹层搜索时也按它参与匹配。 */
const val DEFAULT_GROUP_NAME = "默认分类"

/**
 * 分类顺序的两键完整状态。
 *
 * [groups] 的顺序就是 `sub_groups`；[defaultIndex] 就是 `group_default_index`
 * （默认分类插在自建分类的第几个位置，0 = 最前，`groups.size` = 最后）。
 */
data class GroupOrderState(val groups: List<SubGroup>, val defaultIndex: Int)

/**
 * 统一有序 key 列表：自建分类按 `sub_groups` 顺序，[DEFAULT_ORDER_KEY] 插在 [defaultIndex]。
 * [defaultIndex] 越界时夹到 `0..groups.size`，不抛异常。
 */
fun unifiedGroupOrder(groups: List<SubGroup>, defaultIndex: Int): List<String> {
    val keys = groups.map { it.id }.toMutableList()
    keys.add(defaultIndex.coerceIn(0, keys.size), DEFAULT_ORDER_KEY)
    return keys
}

/**
 * 把统一顺序映射回两个存储键。
 *
 * 只认 [known] 里存在的自建分类：未知 key 忽略、重复 key 只算第一次；
 * 缺少的自建分类按原顺序补到末尾，保证脏顺序不会让某个分类凭空消失。
 * 默认分类缺失时落到末尾。
 */
fun splitUnifiedGroupOrder(order: List<String>, known: List<SubGroup>): GroupOrderState {
    val byId = known.associateBy { it.id }
    val kept = ArrayList<SubGroup>(known.size)
    val seen = HashSet<String>(known.size * 2 + 1)
    var defaultAt = -1
    for (key in order) {
        if (key == DEFAULT_ORDER_KEY) {
            if (defaultAt < 0) defaultAt = kept.size
        } else {
            val group = byId[key] ?: continue
            if (seen.add(group.id)) kept.add(group)
        }
    }
    known.forEach { group -> if (seen.add(group.id)) kept.add(group) }
    val index = if (defaultAt < 0) kept.size else defaultAt.coerceIn(0, kept.size)
    return GroupOrderState(kept, index)
}

/**
 * 把 [movingKey] 挪到统一顺序的 [targetIndex]（**最终位置**）。
 * 默认分类用 [DEFAULT_ORDER_KEY]，自建分类用其 id。
 * key 不存在、目标越界时返回 null（调用方据此不做任何改动）。
 */
fun moveGroupTo(
    groups: List<SubGroup>,
    defaultIndex: Int,
    movingKey: String,
    targetIndex: Int,
): GroupOrderState? {
    val order = unifiedGroupOrder(groups, defaultIndex).toMutableList()
    val from = order.indexOf(movingKey)
    if (from < 0 || targetIndex !in order.indices) return null
    if (from == targetIndex) return splitUnifiedGroupOrder(order, groups)
    order.add(targetIndex, order.removeAt(from))
    return splitUnifiedGroupOrder(order, groups)
}

/**
 * 上移 / 下移一格：等价于 [moveGroupTo] 到相邻槽位。
 * 已在首位 / 末位，或 key 不存在时返回 null。默认分类用 [DEFAULT_ORDER_KEY] 同样可移动。
 */
fun moveGroupStep(
    groups: List<SubGroup>,
    defaultIndex: Int,
    key: String,
    up: Boolean,
): GroupOrderState? {
    val order = unifiedGroupOrder(groups, defaultIndex)
    val from = order.indexOf(key)
    if (from < 0) return null
    val to = if (up) from - 1 else from + 1
    if (to !in order.indices) return null
    return moveGroupTo(groups, defaultIndex, key, to)
}

/**
 * 删除一个自建分类之后的顺序修正：
 * 其余分类保持相对顺序，默认分类的**绝对位置尽量不动**——
 * 删掉默认分类前面的分类时它的插槽 -1，删掉后面的则不变，最后夹回合法范围。
 * 无效 id（含空串与默认分类占位 key）不改动任何分类。
 */
fun removeGroupFromOrder(groups: List<SubGroup>, defaultIndex: Int, id: String): GroupOrderState {
    val order = unifiedGroupOrder(groups, defaultIndex)
    val removedAt = if (id.isBlank() || id == DEFAULT_ORDER_KEY) -1 else order.indexOf(id)
    if (removedAt < 0) return splitUnifiedGroupOrder(order, groups)
    return splitUnifiedGroupOrder(
        order.filterIndexed { index, _ -> index != removedAt },
        groups.filterNot { it.id == id },
    )
}

/**
 * 把界面上的临时拖动顺序对齐回当前数据：丢掉已不存在的 key、去重，并补齐缺失项，
 * 保证提交前后界面上不会少一个分类。无效 / 空 [order] 时退回当前统一顺序。
 */
fun reconcileGroupOrder(order: List<String>, groups: List<SubGroup>, defaultIndex: Int): List<String> {
    val current = unifiedGroupOrder(groups, defaultIndex)
    val known = current.toSet()
    val kept = order.filter { it in known }.distinct()
    return kept + current.filter { it !in kept }
}

/**
 * 分类搜索口径（与「分类索引」面板一致）：去首尾空白；空 / 仅空白查询视为不过滤；
 * 否则按名字不区分大小写做包含匹配。
 */
fun groupNameMatches(name: String, query: String): Boolean {
    val keyword = query.trim()
    return keyword.isEmpty() || name.contains(keyword, ignoreCase = true)
}

/** 过滤自建分类并保持原顺序；空 / 仅空白查询返回原列表。 */
fun filterGroups(groups: List<SubGroup>, query: String): List<SubGroup> =
    groups.filter { groupNameMatches(it.name, query) }

/**
 * 订阅分类（1.3.1a）。
 *
 * 岛上没有分组功能，这套东西**纯本地**：
 * - `sub_groups`：分类本身。**数组顺序即显示顺序**（1.3.4 起支持手动上移下移，
 *   所以这里不能再按 `createdAt` 排序，否则排好的顺序一读回来就被打乱）；
 * - `sub_ties`：哪一串归哪一类。**一串只归一类**（用户拍板「单标签」），
 *   所以这里是一张 `串号 → 分类 id` 的表，而不是「串号 → 分类集合」。
 *
 * 「默认分类」不是一个真的分类，而是**没有出现在 `sub_ties` 里**这个状态。
 * 这样做的好处：新增订阅自动进入默认分类，不必为每条订阅写一笔记录；
 * 代价是删分类时必须把指向它的 tie 一起清掉，否则那些串会「有归类却找不到分类」。
 *
 * 两个键都放在**订阅库**（见 [StoreFiles.FEED_KEYS]）：它们的写入时机与订阅变更绑在一起，
 * 体积也小（2000 条约 60 KB），没必要再拆一个文件。
 */
class SubGroupStore(private val dataStore: DataStore<Preferences>) {

    companion object {
        val KEY_GROUPS = stringPreferencesKey("sub_groups")
        val KEY_TIES = stringPreferencesKey("sub_ties")

        /**
         * 「默认分类」的位置（1.3.8）：插在自建分类的第几个位置，
         * 0 = 最前，等于自建分类数量 = 最后。
         */
        private val KEY_DEFAULT_INDEX = intPreferencesKey("group_default_index")

        /**
         * 分类数量上限。分类是给人手动翻的；40 不够用（1.3.5b 用户反馈），
         * 放到 100 —— 每条只是一个字符串，几十 KB，不会拖慢筛选条。
         */
        const val MAX_GROUPS = 100

        /** 分类名的最大字数（按字符算，一个汉字算一个）。 */
        const val MAX_NAME_LENGTH = 12

        /**
         * 两个保留名：「默认分类」是未归类状态，「全部」是筛选条的入口。
         * 拿它们当分类名，界面上会出现两个同名的 chip 而含义不同。
         */
        private val RESERVED_NAMES = setOf("默认", "默认分类", "全部")

        /** 去首尾空白、内部连续空白压成一个空格、截到 [MAX_NAME_LENGTH]。 */
        fun normalizeName(raw: String): String =
            raw.trim().replace(Regex("\\s+"), " ").take(MAX_NAME_LENGTH)
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    val groupsFlow: Flow<List<SubGroup>> = dataStore.data.map { decodeGroups(it[KEY_GROUPS]) }

    /**
     * 统一顺序的一次性快照（1.3.20）：自建分类顺序 + 默认分类插槽来自**同一次** Preferences 读取，
     * 管理弹层用它作为唯一顺序来源，不会出现「`groups` 已换序、`defaultIndex` 还没跟上」的中间帧。
     */
    val orderFlow: Flow<GroupOrderState> = dataStore.data.map { readOrder(it) }

    /**
     * 「默认分类」的位置流：0 = 排在最前，等于自建分类数量 = 排在最后。
     * 存量脏数据可能越界，这里统一夹回合法范围（与 [unifiedGroupOrder] 同口径）。
     */
    val defaultIndexFlow: Flow<Int> = orderFlow.map { it.defaultIndex }

    /**
     * 串 → 分类。
     *
     * 读的时候就**滤掉指向不存在分类的 tie**：备份是手工可改的 JSON，
     * 一旦 `sub_ties` 里出现了一个已删除的分类 id，那些串会既不在默认分类、
     * 也不在任何分类里——等于凭空消失。这里顺手把这层脏数据挡在显示之外。
     */
    val tiesFlow: Flow<Map<Long, String>> = dataStore.data.map { prefs ->
        val known = decodeGroups(prefs[KEY_GROUPS]).map { it.id }.toSet()
        decodeTies(prefs[KEY_TIES]).filterValues { it in known }
    }

    suspend fun groups(): List<SubGroup> = decodeGroups(dataStore.data.first()[KEY_GROUPS])

    suspend fun ties(): Map<Long, String> = decodeTies(dataStore.data.first()[KEY_TIES])

    /** 新建分类。名字会去掉首尾空白、把内部连续空白压成一个空格。 */
    suspend fun create(rawName: String): GroupCreate {
        val name = normalizeName(rawName)
        if (name.isEmpty()) return GroupCreate.Blank

        var outcome: GroupCreate = GroupCreate.Blank
        dataStore.edit { prefs ->
            val current = decodeGroups(prefs[KEY_GROUPS]).toMutableList()
            outcome = when {
                current.size >= MAX_GROUPS -> GroupCreate.TooMany
                name in RESERVED_NAMES -> GroupCreate.Reserved
                current.any { it.name.equals(name, ignoreCase = true) } -> GroupCreate.Duplicate
                else -> {
                    val group = SubGroup(
                        id = UUID.randomUUID().toString().replace("-", "").take(12),
                        name = name,
                        createdAt = System.currentTimeMillis(),
                    )
                    current.add(group)
                    prefs[KEY_GROUPS] = json.encodeToString(current)
                    GroupCreate.Ok(group)
                }
            }
        }
        return outcome
    }

    /** 改名。重名（除自己外的同名）与保留名一律拒绝，返回 false。 */
    suspend fun rename(id: String, rawName: String): Boolean {
        val name = normalizeName(rawName)
        if (name.isEmpty() || name in RESERVED_NAMES) return false
        var ok = false
        dataStore.edit { prefs ->
            val current = decodeGroups(prefs[KEY_GROUPS])
            if (current.any { it.id == id } &&
                current.none { it.id != id && it.name.equals(name, ignoreCase = true) }
            ) {
                prefs[KEY_GROUPS] = json.encodeToString(
                    current.map { if (it.id == id) it.copy(name = name) else it },
                )
                ok = true
            }
        }
        return ok
    }

    /**
     * 删除分类。**指向它的串回到默认分类**，不会被一起删掉。
     * 一次 edit 里同时改两个键，避免出现「分类没了、tie 还在」的中间态。
     */
    suspend fun delete(id: String) {
        if (id.isBlank()) return
        dataStore.edit { prefs ->
            // 1.3.20：删掉默认分类前面的分类时，默认分类的插槽也跟着 -1，保持它的绝对位置；
            // 两键与 ties 仍在同一次 edit 里写，不留下「分类没了、顺序还指着旧位置」的中间态。
            val current = readOrder(prefs)
            writeOrder(prefs, removeGroupFromOrder(current.groups, current.defaultIndex, id))
            val ties = decodeTies(prefs[KEY_TIES]).filterValues { it != id }
            prefs[KEY_TIES] = json.encodeToString(ties.mapKeys { it.key.toString() })
        }
    }

    /** 「不再提示新回应」的串（1.3.9）：只是本机的一个静音名单，不影响订阅本身。 */
    private val KEY_MUTED = stringPreferencesKey("muted_tids")

    /** 静音名单。集合无序，读出来按串号升序，界面与备份都稳定。 */
    val mutedFlow: Flow<Set<Long>> = dataStore.data.map { decodeMuted(it[KEY_MUTED]) }

    /** 切一条串的静音状态，返回切换后的状态（true = 已静音）。 */
    suspend fun toggleMuted(tid: Long): Boolean {
        var now = false
        dataStore.edit { prefs ->
            val current = decodeMuted(prefs[KEY_MUTED]).toMutableSet()
            now = if (current.contains(tid)) {
                current.remove(tid)
                false
            } else {
                current.add(tid)
                true
            }
            prefs[KEY_MUTED] = json.encodeToString(current.sorted())
        }
        return now
    }

    /** 整批替换（备份导入、批量恢复用）。 */
    suspend fun setMuted(tids: Collection<Long>) = dataStore.edit { prefs ->
        prefs[KEY_MUTED] = json.encodeToString(tids.distinct().sorted())
    }

    private fun decodeMuted(raw: String?): Set<Long> {
        if (raw.isNullOrBlank()) return emptySet()
        return runCatching { json.decodeFromString<List<Long>>(raw) }
            .getOrDefault(emptyList())
            .toSet()
    }
    /**
     * 按统一顺序一次原子写回两个键（1.3.20）。
     *
     * [order] 是 [unifiedGroupOrder] 口径的完整 key 列表：默认分类用 [DEFAULT_ORDER_KEY]，
     * 自建分类用其 id。拖动松手时把最终顺序交给它；未知 key 忽略、缺失分类补到末尾，
     * 所以即使界面草稿与数据有瞬间出入也不会丢分类。空列表视为无效输入，不做改动。
     * 返回是否真的改变了顺序。
     */
    suspend fun reorder(order: List<String>): Boolean {
        if (order.isEmpty()) return false
        var changed = false
        dataStore.edit { prefs ->
            val current = readOrder(prefs)
            val next = splitUnifiedGroupOrder(order, current.groups)
            if (next != current) {
                writeOrder(prefs, next)
                changed = true
            }
        }
        return changed
    }

    /**
     * 把某个分类挪到统一顺序的 [targetIndex]（最终位置），一次写回两键。
     * 无效 key / 越界目标 / 原地不动都返回 false 且不写盘。
     */
    suspend fun moveTo(key: String, targetIndex: Int): Boolean {
        if (key.isBlank()) return false
        var moved = false
        dataStore.edit { prefs ->
            val current = readOrder(prefs)
            val next = moveGroupTo(current.groups, current.defaultIndex, key, targetIndex) ?: return@edit
            if (next != current) {
                writeOrder(prefs, next)
                moved = true
            }
        }
        return moved
    }

    /**
     * 上移 / 下移一格（统一顺序，可跨过默认分类），一次写回两键。
     * 已在首（末）位、key 不存在时返回 false，界面据此把对应的箭头置灰。
     */
    suspend fun moveStep(key: String, up: Boolean): Boolean {
        if (key.isBlank()) return false
        var moved = false
        dataStore.edit { prefs ->
            val current = readOrder(prefs)
            val next = moveGroupStep(current.groups, current.defaultIndex, key, up) ?: return@edit
            if (next != current) {
                writeOrder(prefs, next)
                moved = true
            }
        }
        return moved
    }

    /**
     * 兼容旧调用（1.3.4 起的自建分类上移 / 下移）。
     * 现在与默认分类走同一条统一顺序：自建分类上移一格可以越过紧邻的默认分类。
     */
    suspend fun move(id: String, up: Boolean): Boolean = moveStep(id, up)

    /** 兼容旧调用（1.3.8 起的默认分类上移 / 下移）；同样走统一顺序。 */
    suspend fun moveDefault(up: Boolean): Boolean = moveStep(DEFAULT_ORDER_KEY, up)

    /** 一次读取两键并夹正默认分类插槽；所有排序 / 删除操作都从这里取当前状态。 */
    private fun readOrder(prefs: Preferences): GroupOrderState {
        val groups = decodeGroups(prefs[KEY_GROUPS])
        val index = (prefs[KEY_DEFAULT_INDEX] ?: 0).coerceIn(0, groups.size)
        return GroupOrderState(groups, index)
    }

    /** 一次 edit 里同时写 `sub_groups` 与 `group_default_index`，不让两键出现中间态。 */
    private fun writeOrder(prefs: MutablePreferences, state: GroupOrderState) {
        prefs[KEY_GROUPS] = json.encodeToString(state.groups)
        prefs[KEY_DEFAULT_INDEX] = state.defaultIndex.coerceIn(0, state.groups.size)
    }

    /**
     * 把若干串移到某一类。[groupId] 为空 = 移回默认分类（删掉 tie）。
     * 分类 id 不存在时同样按「移回默认」处理，不让数据落到没有归属的地方。
     */
    suspend fun assign(tids: Collection<Long>, groupId: String?) {
        if (tids.isEmpty()) return
        dataStore.edit { prefs ->
            val known = decodeGroups(prefs[KEY_GROUPS]).map { it.id }.toSet()
            val ties = decodeTies(prefs[KEY_TIES]).toMutableMap()
            val target = groupId?.takeIf { it.isNotBlank() && it in known }
            tids.forEach { tid ->
                if (target == null) ties.remove(tid) else ties[tid] = target
            }
            prefs[KEY_TIES] = json.encodeToString(ties.mapKeys { it.key.toString() })
        }
    }

    /** 这些串已经不在订阅里了，把它们的归类丢掉。 */
    suspend fun dropTies(tids: Collection<Long>) {
        if (tids.isEmpty()) return
        dataStore.edit { prefs ->
            val ties = decodeTies(prefs[KEY_TIES])
            val kept = ties.filterKeys { it !in tids }
            if (kept.size == ties.size) return@edit
            prefs[KEY_TIES] = json.encodeToString(kept.mapKeys { it.key.toString() })
        }
    }

    /** 去首尾空白、内部连续空白压成一个空格、截到 [MAX_NAME_LENGTH]。 */
    fun normalizeName(raw: String): String = Companion.normalizeName(raw)

    /**
     * 解析分类。
     *
     * **不排序**：数组顺序就是用户排好的显示顺序（[move]）。老版本写进去的数组本来就是
     * 按创建顺序追加的，所以去掉排序对存量数据没有任何可见影响。
     */
    private fun decodeGroups(raw: String?): List<SubGroup> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<SubGroup>>(raw) }
            .getOrDefault(emptyList())
            .filter { it.id.isNotBlank() && it.name.isNotBlank() }
    }

    private fun decodeTies(raw: String?): Map<Long, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<String, String>>(raw) }
            .getOrDefault(emptyMap())
            .mapNotNull { (key, value) ->
                val tid = key.toLongOrNull()
                if (tid == null || value.isBlank()) null else tid to value
            }
            .toMap()
    }
}
