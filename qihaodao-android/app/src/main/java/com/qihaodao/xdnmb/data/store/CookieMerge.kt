package com.qihaodao.xdnmb.data.store

import com.qihaodao.xdnmb.data.model.CookieProfile

/**
 * 两块饼干是不是同一块。
 *
 * 比的是 `userHash`——它是站点发给您的口令本身；`id` 只是本机给这条记录编的号，
 * 换机、重装、重新导入都会变。空值一律不判重（宁可多加一条，也不要误把不同的饼干合并）。
 */
internal fun sameCookie(a: CookieProfile, b: CookieProfile): Boolean {
    val x = a.userHash.trim()
    val y = b.userHash.trim()
    if (x.isEmpty() || y.isEmpty()) return false
    return x.equals(y, ignoreCase = true)
}

/** [mergeCookies] 的结果。 */
data class CookieMergeResult(
    /** 融合后的完整列表；本机原有次序不变，新增的接在最后。 */
    val merged: List<CookieProfile>,
    /** 备份 id → 本机 id。活动饼干要按这张表重映射。 */
    val idMap: Map<String, String>,
    /** 真正新加进来的条数。 */
    val added: Int,
    /** 与本机是同一块、已合并（未重复添加）的条数。 */
    val sameCount: Int,
    /** 因为超出上限而没导入的条数。 */
    val dropped: Int,
    /** 「使用中的饼干」在本机应当指向的 id；null 表示不需要改动。 */
    val activeId: String?,
)

/**
 * 把备份里的饼干**并集**进本机列表。
 *
 * 1.2.2a 的判重条件是 `id`，而 id 是本机生成的（`"c"+时间戳`）：同一块饼干在两台机器上
 * id 不同，于是「同一块饼干」被当成两条新记录加进来，表现就是「导入后饼干重复出现」。
 * 1.2.2b 起按 [sameCookie] 比 `userHash`。
 *
 * 另外两处容易漏掉的细节：
 *  - 合并时**保留本机 id**，于是备份里的 `active_read_cookie` 会指向一条不存在的记录，
 *    表现成「使用中的饼干凭空消失」——所以要把备份 id 映射回本机 id；
 *  - 映射之后还要**确认目标真的存在**（那块饼干也可能因为超上限被丢掉），存在才采用。
 *
 * @param activeIncomingId 备份里「使用中的饼干」的 id（空串表示备份没记）。
 */
fun mergeCookies(
    local: List<CookieProfile>,
    incoming: List<CookieProfile>,
    limit: Int = CookieStore.MAX_COOKIES,
    activeIncomingId: String = "",
): CookieMergeResult {
    val merged = local.toMutableList()
    val idMap = HashMap<String, String>()
    var added = 0
    var sameCount = 0
    var dropped = 0

    incoming.forEach { inc ->
        // 备份里同一条饼干重复出现两次也只会处理一次
        val already = merged.firstOrNull { sameCookie(it, inc) }
        if (already != null) {
            // 同一块饼干：补空的名字与说明，**不新增**，也**不改本机 id**
            if (inc.id.isNotBlank()) idMap[inc.id] = already.id
            val filled = already.copy(
                name = already.name.ifBlank { inc.name },
                remark = already.remark.ifBlank { inc.remark },
            )
            if (filled != already) merged[merged.indexOf(already)] = filled
            sameCount++
            return@forEach
        }
        if (merged.size >= limit) {
            dropped++
            return@forEach
        }
        merged.add(inc)
        if (inc.id.isNotBlank()) idMap[inc.id] = inc.id
        added++
    }

    val activeId = activeIncomingId.takeIf { it.isNotBlank() }
        ?.let { idMap[it] }
        ?.takeIf { id -> merged.any { it.id == id } }

    return CookieMergeResult(
        merged = merged,
        idMap = idMap,
        added = added,
        sameCount = sameCount,
        dropped = dropped,
        activeId = activeId,
    )
}
