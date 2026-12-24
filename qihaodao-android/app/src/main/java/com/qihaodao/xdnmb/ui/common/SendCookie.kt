package com.qihaodao.xdnmb.ui.common

import com.qihaodao.xdnmb.data.model.CookieProfile

/**
 * 「发送前选择饼干」（#2）的纯决策模型。
 *
 * 这里只做决定，不发请求、不读写 DataStore：调用方把最新的设置、可用饼干、
 * 「上次发帖使用」与「当前浏览使用」读好后传进来，再把结果落实成
 * 打开确认弹层 / 直接发送 / 未配置提示。三条发送路径（发新串、短回应、
 * 带图或长文回应）共用这一份判断，避免各写一套走偏。
 */

/** 0 块饼干时的既有提示，与 NmbApi 的报错口径保持一致。 */
const val COOKIE_NOT_CONFIGURED_HINT = "尚未配置饼干，请先在「我的 → 饼干管理」中添加"

/** 选择期间选中的饼干被删掉时的提示：不替用户改选，更不照发旧引用。 */
const val COOKIE_CHOICE_GONE_HINT = "所选饼干已不可用，请重新选择。"

/**
 * 一次发送已经确认下来的饼干快照。
 *
 * **发送、发送后的回查（confirmLastPost）和本地发言记录都必须用同一份快照**：
 * 只带 id 的话，选择之后同一 id 的 cookie 值若被重新导入替换，回查就可能换了一块；
 * 这里把 id、名字与原始 userHash 一起固定，重试也用同一份（除非那块已被删除）。
 */
data class SendCookieSnapshot(
    val id: String,
    val name: String,
    val userHash: String,
) {
    companion object {
        fun of(cookie: CookieProfile): SendCookieSnapshot =
            SendCookieSnapshot(id = cookie.id, name = cookie.name, userHash = cookie.userHash)
    }
}

/** 一次「用户主动按发送」或「失败重试」的落地方式。 */
sealed interface SendCookiePlan {
    /** 没有可用饼干，不进入发送。 */
    data object NoCookie : SendCookiePlan

    /** 需要先弹出确认弹层；[preselectedId] 为预选中的饼干 id。 */
    data class Ask(val preselectedId: String?) : SendCookiePlan

    /** 不询问，直接发送；[cookie] 是本次要用的快照。 */
    data class Send(val cookie: SendCookieSnapshot) : SendCookiePlan
}

/**
 * 是否需要在发送前询问：设置开启**且**可用饼干至少两块。
 *
 * 关闭时一律不问；只有一块时不问（问也没得选）；0 块不算「询问」而是未配置提示。
 */
fun shouldAskSendCookie(enabled: Boolean, cookieCount: Int): Boolean =
    enabled && cookieCount >= 2

/**
 * 现有默认顺序：上次发帖使用的饼干 → 当前浏览使用的饼干 → 第一块。
 *
 * 记住的那块若已被删掉，就当作没有记过，继续往下回落。
 */
fun defaultSendCookieId(
    cookies: List<CookieProfile>,
    lastPostCookieId: String?,
    activeReadCookieId: String?,
): String? =
    cookies.firstOrNull { it.id == lastPostCookieId }?.id
        ?: cookies.firstOrNull { it.id == activeReadCookieId }?.id
        ?: cookies.firstOrNull()?.id

/** 确认弹层的预选：上次发帖使用；它不在了就按默认顺序回落（当前浏览 → 第一块）。 */
fun preselectSendCookieId(
    cookies: List<CookieProfile>,
    lastPostCookieId: String?,
    activeReadCookieId: String?,
): String? = defaultSendCookieId(cookies, lastPostCookieId, activeReadCookieId)

/**
 * 确认时按**当前**可用列表重新解析选中的 id。
 *
 * 返回 null 表示这块饼干在选择期间已经不可用了——调用方绝不能拿旧引用照发。
 */
fun resolveChosenCookie(cookies: List<CookieProfile>, chosenId: String?): CookieProfile? =
    chosenId?.let { id -> cookies.firstOrNull { it.id == id } }

/**
 * 内联「当前选中」在收到“上次发帖使用”变化时的同步结果（1.3.23）。
 *
 * - 有失败待重试的已确认饼干时，保持它，不让外部的「上次发帖使用」覆盖；
 * - 否则跟随最新的 lastPostCookieId（短回应在另一入口选了 B，长编辑器也要选中 B）；
 * - 更新值暂时无效时保留当前有效选中，再回落第一块。
 */
fun syncedInlineCookieId(
    cookies: List<CookieProfile>,
    lastPostCookieId: String?,
    confirmedId: String?,
    preserveConfirmed: Boolean,
    currentSelected: String?,
): String? {
    val confirmed = confirmedId?.takeIf { id -> cookies.any { it.id == id } }
    if (preserveConfirmed && confirmed != null) return confirmed
    val last = lastPostCookieId?.takeIf { id -> cookies.any { it.id == id } }
    if (last != null) return last
    return currentSelected?.takeIf { id -> cookies.any { it.id == id } }
        ?: cookies.firstOrNull()?.id
}

/**
 * 内联选择实际生效的饼干 id（1.3.24 审核 P2-1）。
 *
 * 仅「失败待重试」时优先已确认的 confirmed；成功后 confirmed 可能还是上一块旧值，
 * 非失败态必须以最新内联选择 / lastPost 为准，显示与发送共用本函数。
 */
fun effectiveInlineCookieId(
    failedAttempt: Boolean,
    confirmedId: String?,
    inlineId: String?,
): String? = if (failedAttempt) confirmedId ?: inlineId else inlineId ?: confirmedId

/**
 * 用户主动按下发送时的决定。
 *
 * 开关关闭、或只有一块：不询问，按 [defaultSendCookieId] 直接发送。
 * 开关开启且至少两块：返回 [SendCookiePlan.Ask]。
 * 0 块：返回 [SendCookiePlan.NoCookie]，不进入发送。
 */
fun planSendCookie(
    enabled: Boolean,
    cookies: List<CookieProfile>,
    lastPostCookieId: String?,
    activeReadCookieId: String?,
): SendCookiePlan {
    if (cookies.isEmpty()) return SendCookiePlan.NoCookie
    if (shouldAskSendCookie(enabled, cookies.size)) {
        return SendCookiePlan.Ask(preselectSendCookieId(cookies, lastPostCookieId, activeReadCookieId))
    }
    val id = defaultSendCookieId(cookies, lastPostCookieId, activeReadCookieId)
        ?: return SendCookiePlan.NoCookie
    val cookie = cookies.firstOrNull { it.id == id } ?: return SendCookiePlan.NoCookie
    return SendCookiePlan.Send(SendCookieSnapshot.of(cookie))
}

/**
 * 发送失败后的「重试」：沿用已经确认的那块饼干，**不再重新询问**。
 *
 * 只有那块饼干已经从当前列表消失（或从来没确认过）时，才重新按设置决定：
 * 开启且仍有多块就再次询问，否则回落默认顺序；绝不继续使用旧快照里的 userHash。
 */
fun planRetrySendCookie(
    confirmed: SendCookieSnapshot?,
    enabled: Boolean,
    cookies: List<CookieProfile>,
    lastPostCookieId: String?,
    activeReadCookieId: String?,
): SendCookiePlan {
    if (cookies.isEmpty()) return SendCookiePlan.NoCookie
    val stillAvailable = confirmed?.let { snapshot ->
        // 同 id 但原始值已被重新导入替换，也不再是「这次确认过的那块」：按不可用重新决定。
        cookies.firstOrNull { it.id == snapshot.id && it.userHash == snapshot.userHash }
    }
    if (stillAvailable != null) return SendCookiePlan.Send(SendCookieSnapshot.of(stillAvailable))
    return planSendCookie(enabled, cookies, lastPostCookieId, activeReadCookieId)
}

/**
 * 发送前确认弹层的状态（纯数据）。
 *
 * 只存在于一次选择期间：取消即丢弃；选择与取消都不碰「上次发帖使用」，
 * 只有真正发送成功后才由 [SendCookieSession.onSent] 更新。
 */
data class SendCookieAsk(
    val cookies: List<CookieProfile>,
    val selectedId: String? = null,
    val notice: String? = null,
) {
    /** 在弹层里点选一块：只记下选择，不关闭、不发送、不写任何持久状态。 */
    fun select(id: String?): SendCookieAsk = copy(selectedId = id, notice = null)

    /**
     * 可用饼干列表发生变化（例如在别处删掉了一块）。
     *
     * 选中的那块若已消失：清掉选择并给出提示，不自动替用户改选；确认按钮因此不可用，
     * 绝不会把已消失的旧选项发出去。选中的那块还在时保持选择不变。
     */
    fun withCookies(latest: List<CookieProfile>): SendCookieAsk {
        val gone = selectedId != null && latest.none { it.id == selectedId }
        return copy(
            cookies = latest,
            selectedId = if (gone) null else selectedId,
            notice = when {
                gone && latest.isEmpty() -> COOKIE_NOT_CONFIGURED_HINT
                gone -> COOKIE_CHOICE_GONE_HINT
                else -> notice
            },
        )
    }

    /** 以弹层里此刻的列表解析选中的饼干；null = 未选或已消失。 */
    fun resolve(): SendCookieSnapshot? =
        resolveChosenCookie(cookies, selectedId)?.let(SendCookieSnapshot::of)
}

/** 纯状态转移的结果：发送 / 继续询问 / 没有可用饼干。 */
sealed interface SendCookieDecision {
    /** 可以真正发送了；[cookie] 就是发送、回查、记录共用的同一份快照。 */
    data class Send(val session: SendCookieSession, val cookie: SendCookieSnapshot) : SendCookieDecision

    /** 确认弹层应处于打开状态（首次打开、确认时选项失效后留在弹层、重试时需重新询问）。 */
    data class Ask(val session: SendCookieSession) : SendCookieDecision

    /** 没有可用饼干，不进入发送。 */
    data class NoCookie(val session: SendCookieSession) : SendCookieDecision
}

/**
 * 「发送前选择饼干」的纯状态机（#2）。
 *
 * 状态：
 *  - [ask]：当前打开的确认弹层（null = 没在问）；
 *  - [confirmed]：上一次实际发送/确认过的饼干，失败重试时沿用；
 *  - [lastPostCookieId]：「上次发帖使用」的记忆。**只有 [onSent] 才会改它**，
 *    选择与取消都不改，所以取消选择不会把下次的默认饼干带跑。
 *  - [failedAttempt]：上一轮发送失败、还没成功或被编辑作废。此时**主动再按发送**
 *    与错误框的「重试」走同一条沿用已确认饼干的路径，不再重问。
 *
 * 调用方每次操作前把 DataStore 里最新的 `lastPostCookieId` 同步进来
 * （`copy(lastPostCookieId = ...)`），其余转换全是纯函数。
 */
data class SendCookieSession(
    val ask: SendCookieAsk? = null,
    val confirmed: SendCookieSnapshot? = null,
    val lastPostCookieId: String? = null,
    val failedAttempt: Boolean = false,
) {
    /**
     * 用户主动按下发送。
     *
     * 上一轮失败还未解决（[failedAttempt]）时，主动再按发送与错误框的「重试」同义：
     * 沿用已经确认的饼干，不重新询问。新内容 / 首次发送才按设置重新决定是否询问。
     */
    fun request(
        enabled: Boolean,
        cookies: List<CookieProfile>,
        activeReadCookieId: String?,
    ): SendCookieDecision = if (failedAttempt && confirmed != null) {
        retry(enabled, cookies, activeReadCookieId)
    } else {
        decide(planSendCookie(enabled, cookies, lastPostCookieId, activeReadCookieId), cookies)
    }

    /** 在确认弹层里点选一块：不关闭、不发送，也不改「上次发帖使用」。 */
    fun select(id: String?): SendCookieSession = copy(ask = ask?.select(id))

    /** 取消选择：只关掉弹层；已确认的快照与「上次发帖使用」原样保留，不发请求。 */
    fun cancel(): SendCookieSession = copy(ask = null)

    /** 可用饼干列表变化：更新弹层里的选项；没在询问时什么都不做。 */
    fun cookiesChanged(cookies: List<CookieProfile>): SendCookieSession =
        if (ask == null) this else copy(ask = ask?.withCookies(cookies))

    /**
     * 确认选中：按**当前**可用列表重新解析 id。
     *
     *  - 解析到了：关闭弹层，把这块的快照定为本次 confirmed，返回 Send；
     *  - 那块已消失：不发旧引用，弹层留着并提示重新选择（Ask），或已一块不剩（NoCookie）。
     */
    fun confirm(currentCookies: List<CookieProfile>): SendCookieDecision {
        val open = ask ?: return SendCookieDecision.NoCookie(this)
        val updated = open.withCookies(currentCookies)
        val snapshot = updated.resolve()
        return if (snapshot != null) {
            val done = copy(ask = null, confirmed = snapshot)
            SendCookieDecision.Send(done, snapshot)
        } else {
            val waiting = copy(ask = updated)
            if (currentCookies.isEmpty()) SendCookieDecision.NoCookie(waiting)
            else SendCookieDecision.Ask(waiting)
        }
    }

    /**
     * 失败重试（错误弹窗的「重试」）：沿用 confirmed，不重新询问。
     * 只有那块已不在当前列表里时，才按设置重新决定（可能再次询问 / 回落默认 / 未配置）。
     */
    fun retry(
        enabled: Boolean,
        cookies: List<CookieProfile>,
        activeReadCookieId: String?,
    ): SendCookieDecision =
        decide(
            planRetrySendCookie(
                confirmed = confirmed,
                enabled = enabled,
                cookies = cookies,
                lastPostCookieId = lastPostCookieId,
                activeReadCookieId = activeReadCookieId,
            ),
            cookies,
        )

    /** 发送成功：记下「上次发帖使用」。确认阶段不改它，必须等真正发出成功。 */
    fun onSent(cookie: SendCookieSnapshot): SendCookieSession =
        copy(confirmed = cookie, lastPostCookieId = cookie.id, ask = null, failedAttempt = false)

    /**
     * 一次发送失败（且不是离开页面造成的取消）：保留已确认饼干，后续主按钮 / 错误框重试都沿用它。
     * 没有确认过饼干时不进入失败重试态（下一次仍按正常设置决定）。
     */
    fun onAttemptFailed(): SendCookieSession =
        if (confirmed != null) copy(ask = null, failedAttempt = true) else this

    /**
     * 内容 / 目标已改变、草稿被丢弃，或要开始全新一次发送：清除失败重试态与旧确认快照。
     * 不清 [lastPostCookieId]（那是「上次成功使用」的偏好，不是失败状态）。
     */
    fun clearAttempt(): SendCookieSession =
        copy(ask = null, confirmed = null, failedAttempt = false)

    private fun decide(plan: SendCookiePlan, cookies: List<CookieProfile>): SendCookieDecision =
        when (plan) {
            SendCookiePlan.NoCookie -> SendCookieDecision.NoCookie(this)
            is SendCookiePlan.Ask -> SendCookieDecision.Ask(
                copy(ask = SendCookieAsk(cookies = cookies, selectedId = plan.preselectedId))
            )
            is SendCookiePlan.Send -> {
                val sending = copy(ask = null, confirmed = plan.cookie)
                SendCookieDecision.Send(sending, plan.cookie)
            }
        }
}
