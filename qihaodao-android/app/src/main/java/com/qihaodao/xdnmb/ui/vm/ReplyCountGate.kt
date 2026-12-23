package com.qihaodao.xdnmb.ui.vm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 订阅列表里「补回应数」的按世代去重闸门。
 *
 * 背景：订阅接口 `feed/` 不返回 `ReplyCount`，卡片上的「回应 N」「+N 新回应」
 * 只能为每个串单独补一次。既不能一进页面就把几百个订阅挨个问一遍（小站服务器
 * 经不起），也不能问过就永远不再问（回应数只增不减，旧值会一直「看起来是对的」，
 * 「+N 新回应」于是永远不出现）。
 *
 * 做法是把「问回应数」分成世代：
 * - 条目**进入可见区域**时才问（谁调用 [claim] 谁负责问，看不见的串零请求）；
 * - 同一个世代里同一个串只问一次（[claim] 返回 false 即已问过 / 正在问）；
 * - 刷新或重新走进订阅页时 [beginEpoch]，此前问到的值一律作废，
 *   于是**当前可见**的条目各自重问一次，其余几百个订阅仍然一个请求都不发。
 *
 * [epoch] 必须是可观察状态：界面把它当作 `LaunchedEffect` 的键，世代一变，
 * 正在屏幕上的那几条才会重新触发一次查询。
 *
 * ## 1.2.2b 追加：时代内的最短重问间隔（TTL）
 *
 * 世代机制本身没问题，但它每次 `beginEpoch()` 都会让屏幕上那十几条**立刻各问一次**。
 * 用户来回切三次 tab，就是三十几次请求 —— 对小站不必要的负担。
 * 现在加一条纪律：
 *  - **用户主动下拉刷新**开的世代是「强制」的，问什么都算数；
 *  - **走进页面**开的世代是「非强制」的，同一个串在 [ttlMs] 内已经问过就跳过。
 * 也就是说「切 tab 来回看」不再重复问，而「下拉刷新」仍然拿到最新值。
 */
class ReplyCountGate(
    /** 非强制世代里，同一个串两次请求之间的最短间隔。 */
    private val ttlMs: Long = 60_000L,
) {

    /** 当前世代。每次 [beginEpoch] 递增。 */
    var epoch by mutableStateOf(0)
        private set

    /** tid → 最近一次被认领的世代 */
    private val asked = HashMap<Long, Int>()

    /** tid → 最近一次真正发出请求的时刻 */
    private val askedAt = HashMap<Long, Long>()

    /** 由「主动刷新」开启的世代号；其余世代都要受 TTL 约束。 */
    private var forcedEpoch = -1

    /**
     * 进入新世代：此前问到的回应数一律作废。
     *
     * [force] 为 true 表示这是用户明确要求的刷新，绕过 TTL。
     */
    fun beginEpoch(force: Boolean = false) {
        epoch += 1
        if (force) forcedEpoch = epoch
    }

    /**
     * 认领「由本次调用去问这个串的回应数」。
     *
     * 返回 true 表示认领成功、调用方应当真的去问；返回 false 表示本世代里
     * 这个串已经问过或正在问，或者距上次问它还没到 [ttlMs]。
     * 认领与去重是同一步，避免并发重复请求。
     */
    fun claim(tid: Long, now: Long = System.currentTimeMillis()): Boolean {
        if (asked[tid] == epoch) return false
        if (forcedEpoch != epoch) {
            val last = askedAt[tid]
            if (last != null && now - last < ttlMs) {
                // 记成「本世代已处理」，省得同一个条目反复进来又反复判 TTL
                asked[tid] = epoch
                return false
            }
        }
        asked[tid] = epoch
        askedAt[tid] = now
        return true
    }

    /** 取失败时退回认领，让本世代里可以重试（TTL 一并清掉，否则重试会被拦住）。 */
    fun release(tid: Long) {
        asked.remove(tid)
        askedAt.remove(tid)
    }

    /** 换订阅 ID 时用：整份作废，所有串都要重新问。 */
    fun clear() {
        asked.clear()
        askedAt.clear()
        forcedEpoch = -1
    }
}
