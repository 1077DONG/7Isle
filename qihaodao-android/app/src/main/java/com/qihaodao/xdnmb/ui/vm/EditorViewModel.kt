package com.qihaodao.xdnmb.ui.vm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.data.model.CookieProfile
import com.qihaodao.xdnmb.data.model.LocalPostRecord
import com.qihaodao.xdnmb.data.model.displayUserHashOrNull
import com.qihaodao.xdnmb.data.net.ImagePayload
import com.qihaodao.xdnmb.data.net.NmbBusinessException
import com.qihaodao.xdnmb.data.net.NmbException
import com.qihaodao.xdnmb.data.store.NewThreadDraft
import com.qihaodao.xdnmb.data.store.ReplySendPayload
import com.qihaodao.xdnmb.ui.common.COOKIE_NOT_CONFIGURED_HINT
import com.qihaodao.xdnmb.ui.common.QuoteUndo
import com.qihaodao.xdnmb.ui.common.ReplyExitAction
import com.qihaodao.xdnmb.ui.common.ReplyExitResult
import com.qihaodao.xdnmb.ui.common.SendCookieDecision
import com.qihaodao.xdnmb.ui.common.SendCookieSession
import com.qihaodao.xdnmb.ui.common.SendCookieSnapshot
import com.qihaodao.xdnmb.ui.common.defaultSendCookieId
import com.qihaodao.xdnmb.ui.common.insertAtCursor
import com.qihaodao.xdnmb.ui.common.localNowText
import com.qihaodao.xdnmb.ui.common.syncedInlineCookieId
import com.qihaodao.xdnmb.data.store.withAutoFilledName
import com.qihaodao.xdnmb.ui.content.IslandText
import com.qihaodao.xdnmb.ui.content.htmlToPlainText
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 只选了图、一个字没写时的正文占位。
 *
 * 岛上正文为空发不出去，这种情况下必须补点东西才能提交（1.3.3 起只在此时补）。
 */
private const val SHARE_IMAGE_TEXT = "分享图片"

/**
 * 发串 / 回复共用的编辑器状态。
 *
 * 这里刻意**没有 SAGE 开关**：SAGE 是管理员对串做的处置标记（相当于「沉底」），
 * 不是发言者自己能选的东西，所以不给用户这个选项。
 */
class EditorViewModel(
    private val container: AppContainer,
    /**
     * 回复模式传串号，正文与名字会直接读写 [com.qihaodao.xdnmb.data.store.ReplyDraftStore]
     * 里那份草稿，于是跟串内的普通回应面板**共用同一份内容**——在一边写一半、
     * 切到另一边接着写，不会再丢。发新串传 null，走自己的本地状态。
     */
    private val replyDraftTid: Long? = null,
) : ViewModel() {

    /** 回复模式与短回应共用同一条按 tid 的发送尝试状态；发新串仍只在本 ViewModel 内。 */
    private val replySendEntry = replyDraftTid?.let { container.replySend.forThread(it) }

    private var localName by mutableStateOf("")
    private var localContent by mutableStateOf(TextFieldValue(""))
    private var localTitle by mutableStateOf("")

    var name: String
        get() = replyDraftTid?.let { container.replyDrafts.get(it).name } ?: localName
        set(value) {
            val changed = value != name
            val tid = replyDraftTid
            if (tid != null) container.replyDrafts.setName(tid, value) else localName = value
            if (changed) invalidateFailedCookieAttempt()
        }

    var email by mutableStateOf("")

    /**
     * 标题。
     *
     * 回复模式与普通回应面板共用同一份草稿（见 [ReplyDraftStore]），
     * 于是「在面板里写了标题、切到带图/长文再切回来」标题还在。
     * 发新串不共用草稿，走自己的本地状态。
     */
    var title: String
        get() = replyDraftTid?.let { container.replyDrafts.get(it).title } ?: localTitle
        set(value) {
            val changed = value != title
            val tid = replyDraftTid
            if (tid != null) container.replyDrafts.setTitle(tid, value) else localTitle = value
            if (changed) invalidateFailedCookieAttempt()
        }

    /**
     * 正文。
     *
     * 类型是 [TextFieldValue] 而不是 `String`：只有它带 `selection`，
     * 快捷插入才知道该往哪儿插、插完光标该落在哪。
     */
    var content: TextFieldValue
        get() = replyDraftTid?.let { container.replyDrafts.get(it).text } ?: localContent
        set(value) {
            // 用户一开始写别的内容，自动补的「分享图片」就该退场（见 [autoShareImage]）
            val before = content
            val adjusted = stripAutoShareImage(value)
            val tid = replyDraftTid
            if (tid != null) container.replyDrafts.setText(tid, adjusted) else localContent = adjusted
            // 只有正文真的变了才结束失败尝试；单纯移动光标 / 选区仍可沿用已确认饼干。
            if (adjusted.text != before.text) invalidateFailedCookieAttempt()
        }

    /**
     * 正文里的「分享图片」是不是**我们自动补的**（1.3.3）。
     *
     * 岛上没有正文发不出去，所以「只选了图、一个字没写」时补一句占位。
     * 但用户随后只要写了任何其他内容，这句占位就该消失——否则一条图文回复里
     * 会平白多出四个字。只在内存里记，不落草稿。
     */
    private var autoShareImage = false

    /**
     * 把自动补的「分享图片」从正文里摘掉。
     *
     * 只在正文仍然**只包含这句话**时保留——那是用户真的只想发一张图，
     * 岛上没有正文发不出去，必须留着才能提交。其余情况一律删除，光标按删除的位置前移。
     */
    private fun stripAutoShareImage(value: TextFieldValue): TextFieldValue {
        if (!autoShareImage) return value
        val text = value.text
        if (text.trim() == SHARE_IMAGE_TEXT) return value
        autoShareImage = false
        return cutShareImage(text, value.selection.start) ?: value
    }

    /**
     * 从 [text] 里去掉那句占位，并把光标按删除位置前移。
     *
     * 单抽出来是因为撤图（[setImage]）也要做同一件事。原来那里直接
     * `TextFieldValue(text.removeRange(...))`，`selection` 走默认值 0，
     * 于是撤掉图片后光标会跳到正文开头，用户接着打字就打到最前面去了（1.3.3c）。
     */
    private fun cutShareImage(text: String, cursorAt: Int): TextFieldValue? {
        val at = text.indexOf(SHARE_IMAGE_TEXT)
        if (at < 0) return null
        val cut = StringBuilder(text).delete(at, at + SHARE_IMAGE_TEXT.length).toString()
        val cursor = when {
            cursorAt <= at -> cursorAt
            cursorAt <= at + SHARE_IMAGE_TEXT.length -> at
            else -> cursorAt - SHARE_IMAGE_TEXT.length
        }.coerceIn(0, cut.length)
        return TextFieldValue(cut, TextRange(cursor))
    }

    var watermark by mutableStateOf(false)
    var image by mutableStateOf<ImagePayload?>(null)
    var imageLabel by mutableStateOf<String?>(null)

    /** 当前可用的饼干（实时跟随 CookieStore）：供未配置提示与发送前确认弹层使用。 */
    var availableCookies by mutableStateOf<List<CookieProfile>>(emptyList())
        private set

    /**
     * 「发送前选择饼干」关闭时使用的内联选择（1.3.21 恢复）。
     * 与旧版一样默认取上次发布 / 当前浏览 / 第一块，并在选择后记住。
     */
    var selectedCookieId by mutableStateOf<String?>(null)
        private set

    val selectedCookie: CookieProfile?
        get() = availableCookies.firstOrNull { it.id == selectedCookieId }

    /** 发送前确认设置：开启时隐藏内联选择、由确认弹层统一选择；关闭时保留下方旧选择入口。 */
    var chooseCookieBeforeSend by mutableStateOf(false)
        private set

    /** 当前「浏览 / 全局」用的那块饼干：确认弹层里标「使用中」，免得用户以为发布会改它。 */
    var activeCookieId by mutableStateOf<String?>(null)
        private set

    /**
     * 发送前选择饼干的状态（#2）。
     *
     * 弹层、预选、选择期间列表变化、失败重试沿用、成功后更新「上次发帖使用」都在这个
     * 纯状态机里；界面只照 [SendCookieDecision] 行动。发新串与带图 / 长文回应共用这里。
     */
    private var localSendSession by mutableStateOf(SendCookieSession())
    var sendSession: SendCookieSession
        get() = replySendEntry?.session ?: localSendSession
        private set(value) {
            if (replySendEntry != null) replySendEntry.session = value else localSendSession = value
        }

    /** 决定 / 确认解析 / 重试规划期间置位：防重复打开弹层或重复提交。 */
    var sendCookieBusy by mutableStateOf(false)
        private set

    var submitting by mutableStateOf(false)
        private set
    private var localError by mutableStateOf<String?>(null)
    var error: String?
        get() = replySendEntry?.error ?: localError
        private set(value) {
            if (replySendEntry != null) replySendEntry.error = value else localError = value
        }
    var done by mutableStateOf(false)
        private set
    var doneThreadId by mutableStateOf<Long?>(null)
        private set
    var doneMessage by mutableStateOf("")
        private set

    /**
     * 帖子已发出，但本地「我的发言」没写成功（1.3.0a）。
     *
     * 与 [error] 分开：这不是发送失败，重发会重复。界面只提示，并允许「重试记录」。
     */
    var recordFailed by mutableStateOf(false)
        private set
    private var pendingRecord: LocalPostRecord? = null

    /** 只重写本地记录，绝不会重新发帖。 */
    fun retryRecord() {
        val record = pendingRecord ?: return
        recordFailed = false
        pendingRecord = null
        viewModelScope.launch {
            val ok = container.history.recordMyPostChecked(record)
            if (!ok) {
                pendingRecord = record
                recordFailed = true
            }
        }
    }

    fun dismissRecordWarning() {
        recordFailed = false
        pendingRecord = null
    }

    var showKaomoji by mutableStateOf(false)
    var showRoll by mutableStateOf(false)

    var initialized by mutableStateOf(false)
        private set

    val noCookie: Boolean
        get() = availableCookies.isEmpty()

    /** 发送入口是否应锁住：真正发送中、正在决定 / 确认，或确认弹层还开着都算。 */
    val sendLocked: Boolean
        get() = submitting || sendCookieBusy || sendSession.ask != null

    /** 编辑器侧（发新串 / 带图长文回复）的发送目标；短回应在 ThreadDetailScreen 单独处理。 */
    private data class EditorSendTarget(
        val isNewThread: Boolean,
        val forumId: Long,
        val forumName: String,
        val threadId: Long?,
    )

    /** 最近一次发送的目标（重试与确认弹层确认时用它，不在弹层期间重读界面参数）。 */
    private var lastTarget: EditorSendTarget? = null
    private var localFailedAttemptPayload: ReplySendPayload? = null
    private var failedAttemptPayload: ReplySendPayload?
        get() = replySendEntry?.failedPayload ?: localFailedAttemptPayload
        set(value) {
            if (replySendEntry != null) replySendEntry.failedPayload = value else localFailedAttemptPayload = value
        }

    private fun currentSendPayload() = ReplySendPayload(
        text = submitContent(),
        image = image,
        title = title,
        name = effectiveName(),
    )

    /**
     * 用户改了正文 / 附件 / 名字 / 标题后，上一轮「失败待重试」已不再是同一份内容：
     * 清掉旧确认快照与失败态，下一次主发送重新按设置询问。
     */
    private fun invalidateFailedCookieAttempt() {
        if (sendSession.failedAttempt || sendSession.confirmed != null) {
            sendSession = sendSession.clearAttempt()
        }
        failedAttemptPayload = null
        // 另一个入口可能还挂着上一轮错误框：内容 / 附件已变，它也不再有效。
        error = null
    }

    /**
     * 短回应面板与带图 / 长文回复共用 ReplyDraftStore；在另一个入口改了同一份草稿时，
     * 这个 ViewModel 的 setter 不一定经过。发送前按实际待提交内容再核一次，变了就作废旧确认。
     */
    private fun invalidateStaleFailedAttempt() {
        val shared = replySendEntry
        if (shared != null) {
            shared.invalidateStaleFailure(currentSendPayload())
            return
        }
        if (sendSession.failedAttempt && failedAttemptPayload != currentSendPayload()) {
            sendSession = sendSession.clearAttempt()
            failedAttemptPayload = null
            error = null
        }
    }

    /** 首次进入时套用默认名字 / 邮箱 / 水印，并载入可选饼干。 */
    fun initDefaults() {
        if (initialized) return
        initialized = true
        // 饼干列表实时跟随：选择期间在别处删了饼干，弹层里也必须马上反映出来；
        // 是否询问 / 默认顺序则在真正按下发送时重新读最新值，不依赖这里的快照。
        viewModelScope.launch {
            container.cookies.cookiesFlow.collect { list ->
                availableCookies = list
                sendSession = sendSession.cookiesChanged(list)
                if (selectedCookieId == null || list.none { it.id == selectedCookieId }) {
                    val last = container.settings.lastPostCookieIdFlow.first()
                    val confirmed = replySendEntry?.session?.confirmed?.id
                        ?.takeIf { id -> list.any { it.id == id } }
                    selectedCookieId = if (sendSession.failedAttempt && confirmed != null) {
                        confirmed
                    } else {
                        defaultSendCookieId(
                            cookies = list,
                            lastPostCookieId = last,
                            activeReadCookieId = container.cookies.activeReadFlow.first()?.id ?: activeCookieId,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            container.cookies.activeReadIdFlow.collect { activeCookieId = it }
        }
        viewModelScope.launch {
            container.settings.chooseCookieBeforeSendFlow.collect { enabled ->
                chooseCookieBeforeSend = enabled
                if (!enabled) {
                    // 从「发送前确认」切回内联选择时，与短回应同一口径：只有失败待重试才优先
                    // confirmed，否则以最新 lastPost / 当前选择为准（1.3.24 审核 P2-1）。
                    val last = runCatching { container.settings.lastPostCookieIdFlow.first() }.getOrNull()
                    val next = syncedInlineCookieId(
                        cookies = availableCookies,
                        lastPostCookieId = last,
                        confirmedId = replySendEntry?.session?.confirmed?.id,
                        preserveConfirmed = sendSession.failedAttempt,
                        currentSelected = selectedCookieId,
                    )
                    if (next != null) selectedCookieId = next
                }
            }
        }
        // 另一个入口（短回应）选了新饼干会写「上次发帖使用」；带图/长文编辑器若已经存在，
        // 内联选中也要跟着变，不能等 ViewModel 重建才刷新（1.3.23 审核 P2-7）。
        viewModelScope.launch {
            container.settings.lastPostCookieIdFlow.collect { last ->
                if (availableCookies.isEmpty()) return@collect
                val next = syncedInlineCookieId(
                    cookies = availableCookies,
                    lastPostCookieId = last,
                    confirmedId = replySendEntry?.session?.confirmed?.id,
                    preserveConfirmed = sendSession.failedAttempt,
                    currentSelected = selectedCookieId,
                )
                if (next != null) selectedCookieId = next
            }
        }
        viewModelScope.launch {
            val settings = container.settings
            val defaultName = settings.defaultNameFlow.first()
            if (name.isBlank() && defaultName.isNotBlank()) {
                val tid = replyDraftTid
                if (tid != null) {
                    // 自动回填不算用户编辑：绕过 name setter 的失效逻辑，直接写共享草稿，
                    // 并把短回应失败快照里回退的「无名氏」对齐为实际将提交的默认名字（P2-8）。
                    container.replyDrafts.setName(tid, defaultName)
                    failedAttemptPayload = failedAttemptPayload?.withAutoFilledName(defaultName)
                } else {
                    localName = defaultName
                }
            }
            email = settings.defaultEmailFlow.first()
            watermark = settings.watermarkFlow.first()

            // 上次没写完的发新串，接着写（1.3.1b）。
            // 放在最后：草稿里的名字要盖过上面刚取到的默认名字——
            // 用户上次特意改过的名字比默认值更该被记住。
            if (replyDraftTid == null) {
                val draft = runCatching { container.newThreadDraft.load() }.getOrNull()
                if (draft != null && !draft.isEmpty) {
                    localTitle = draft.title
                    localContent = TextFieldValue(draft.content)
                    if (draft.name.isNotBlank()) localName = draft.name
                }
            }
        }
    }

    /**
     * 把「发新串」的内容落盘（1.3.1b）。
     *
     * 只对发新串生效：回复的正文本来就由 [com.qihaodao.xdnmb.data.store.ReplyDraftStore]
     * 按串号托管，落盘反而是两套真相。
     *
     * 调用时机是「离开编辑器」而不是每次按键：草稿是本机保底，
     * 不是自动保存文档；每敲一个字写一次盘只会把写入次数乘上几十倍。
     */
    fun saveNewThreadDraft() {
        if (replyDraftTid != null) return
        if (localContent.text.isBlank() && localTitle.isBlank()) return
        val draft = NewThreadDraft(
            title = localTitle,
            content = localContent.text,
            name = localName,
        )
        viewModelScope.launch { runCatching { container.newThreadDraft.save(draft) } }
    }

    /** 丢弃「发新串」草稿：用户明说了不保存。 */
    fun discardNewThreadDraft() {
        if (replyDraftTid != null) return
        localTitle = ""
        localContent = TextFieldValue("")
        sendSession = sendSession.clearAttempt()
        failedAttemptPayload = null
        error = null
        viewModelScope.launch { runCatching { container.newThreadDraft.clear() } }
    }

    // ------------------------------------------------------------- 发送前选择饼干（#2）

    /**
     * 关闭「发送前选择饼干」时，旧的内联选择器选一块即用。
     * 选择本身会记住为下次发帖默认，并让上一轮失败确认失效（内容是同一份，但用的饼干已换）。
     */
    fun selectCookie(id: String?) {
        if (selectedCookieId != id) {
            invalidateFailedCookieAttempt()
            selectedCookieId = id
        }
        viewModelScope.launch {
            container.settings.setLastPostCookieId(id)
        }
    }

    /** 在确认弹层里点选一块：只改弹层选择，不发送、不写「上次发帖使用」。 */
    fun selectSendCookie(id: String?) {
        sendSession = sendSession.select(id)
    }

    /** 取消选择：关闭弹层；草稿 / 光标 / 撤销快照 / 上次使用全都不动，不发请求。 */
    fun cancelSendCookie() {
        if (sendCookieBusy) return
        sendSession = sendSession.cancel()
    }

    /**
     * 用户主动按「发串 / 回应」：读最新设置与饼干后决定——
     * 关闭或只有一块就直接发；开启且 >= 2 块就先开确认弹层；0 块不进入发送。
     */
    private fun requestSend(target: EditorSendTarget) {
        if (submitting || sendCookieBusy || sendSession.ask != null) return
        invalidateStaleFailedAttempt()
        sendCookieBusy = true
        viewModelScope.launch {
            try {
                val cookies = container.cookies.cookiesFlow.first()
                val enabled = container.settings.chooseCookieBeforeSendFlow.first()
                val last = container.settings.lastPostCookieIdFlow.first()
                val activeId = container.cookies.activeReadIdFlow.first()
                availableCookies = cookies
                activeCookieId = activeId
                lastTarget = target
                // 关闭询问时以旧内联选择器当前选中的饼干为准；开启时沿用上次使用（预选）。
                val effectiveLast = if (!enabled) {
                    selectedCookieId?.takeIf { id -> cookies.any { it.id == id } } ?: last
                } else {
                    last
                }
                val base = sendSession.copy(lastPostCookieId = effectiveLast)
                when (val decision = base.request(enabled, cookies, activeId)) {
                    is SendCookieDecision.Send -> {
                        sendSession = decision.session
                        selectedCookieId = decision.cookie.id
                        startSubmit(target, decision.cookie)
                    }
                    is SendCookieDecision.Ask -> sendSession = decision.session
                    is SendCookieDecision.NoCookie -> {
                        // 0 块：不进入发送；availableCookies 已更新为空，界面据此显示既有提示并禁用发送
                        sendSession = decision.session
                    }
                }
            } finally {
                sendCookieBusy = false
            }
        }
    }

    /**
     * 确认弹层里按「用这块发送」：按**此刻**的可用列表重新解析选中的 id。
     * 那块已消失就留在弹层并提示，不发旧引用；解析成功才真正提交。
     */
    fun confirmSendCookie() {
        if (submitting || sendCookieBusy || sendSession.ask == null) return
        val target = lastTarget ?: return
        sendCookieBusy = true
        viewModelScope.launch {
            try {
                val cookies = container.cookies.cookiesFlow.first()
                availableCookies = cookies
                val base = sendSession.copy(
                    lastPostCookieId = container.settings.lastPostCookieIdFlow.first(),
                )
                when (val decision = base.confirm(cookies)) {
                    is SendCookieDecision.Send -> {
                        sendSession = decision.session
                        selectedCookieId = decision.cookie.id
                        startSubmit(target, decision.cookie)
                    }
                    is SendCookieDecision.Ask -> sendSession = decision.session
                    is SendCookieDecision.NoCookie -> {
                        // 弹层本身会显示「还没有可用的饼干」，不再叠一层错误弹窗
                        sendSession = decision.session
                    }
                }
            } finally {
                sendCookieBusy = false
            }
        }
    }

    /**
     * 失败后的「重试」（错误弹窗的按钮）：沿用上次已经确认 / 实际使用的饼干，不重新询问。
     * 那块饼干已被删掉时才按设置重新决定（可能再次询问 / 回落默认 / 未配置），绝不照发旧值。
     */
    fun retrySend() {
        if (submitting || sendCookieBusy || sendSession.ask != null) return
        invalidateStaleFailedAttempt()
        if (!sendSession.failedAttempt) {
            // 内容改过 / 已不保留后，旧错误框的重试不再有效。
            error = null
            return
        }
        val target = lastTarget ?: return
        sendCookieBusy = true
        viewModelScope.launch {
            try {
                val cookies = container.cookies.cookiesFlow.first()
                val enabled = container.settings.chooseCookieBeforeSendFlow.first()
                val last = container.settings.lastPostCookieIdFlow.first()
                val activeId = container.cookies.activeReadIdFlow.first()
                availableCookies = cookies
                activeCookieId = activeId
                val effectiveLast = if (!enabled) {
                    selectedCookieId?.takeIf { id -> cookies.any { it.id == id } } ?: last
                } else {
                    last
                }
                val base = sendSession.copy(lastPostCookieId = effectiveLast)
                when (val decision = base.retry(enabled, cookies, activeId)) {
                    is SendCookieDecision.Send -> {
                        sendSession = decision.session
                        selectedCookieId = decision.cookie.id
                        startSubmit(target, decision.cookie)
                    }
                    is SendCookieDecision.Ask -> sendSession = decision.session
                    is SendCookieDecision.NoCookie -> {
                        sendSession = decision.session
                        error = COOKIE_NOT_CONFIGURED_HINT
                    }
                }
            } finally {
                sendCookieBusy = false
            }
        }
    }

    // ------------------------------------------------------------- 快捷插入

    /**
     * 在**光标处**插入一段文本。
     *
     * 原先这些快捷插入一律追加到末尾——用户把光标放在中间再点也没用，
     * 插完光标还停在原地。现在插在光标处、光标跟到内容后面；
     * 防剧透这类靠 [cursorBack] 把光标停在 `[h]` 与 `[/h]` 之间，插完即可接着写。
     */
    fun insertRaw(text: String, cursorBack: Int = 0) {
        content = content.insertAtCursor(text, cursorBack)
    }

    fun insertKaomoji(kaomoji: String) {
        insertRaw(kaomoji)
        showKaomoji = false
    }

    fun insertRoll(min: Long, max: Long) {
        insertRaw(IslandText.roll(min, max))
        showRoll = false
    }

    /**
     * 引用某条回应：在光标处写入 >>No.xxxx。
     *
     * 回复模式走 [com.qihaodao.xdnmb.data.store.ReplyDraftStore.insertQuote]，
     * 同时保存插入前的完整快照供「撤销」使用（下一版本 #7.2）；
     * 发新串没有回应面板 / 共享草稿，保持原来的普通插入。
     */
    fun appendQuote(postId: Long, author: String? = null) {
        val tid = replyDraftTid
        if (tid != null) {
            container.replyDrafts.insertQuote(tid, postId)
            invalidateFailedCookieAttempt()
        } else {
            insertRaw(">>No.$postId\n")
        }
    }

    /** 当前仍有效的引用撤销状态；短回应与带图 / 长文回复共享同一份草稿，切换入口不丢。 */
    val quoteUndo: QuoteUndo?
        get() = replyDraftTid?.let { container.replyDrafts.quoteUndo(it) }

    /**
     * 撤销刚插入的引用：逐字恢复插入前的正文与光标 / 选区。
     * 插入后正文已被改过（快照失效）时不做任何覆盖，返回 false。
     */
    fun undoQuote(): Boolean {
        val changed = replyDraftTid?.let { container.replyDrafts.undoQuote(it) } ?: false
        if (changed) invalidateFailedCookieAttempt()
        return changed
    }

    /**
     * 回应退出确认里的动作（下一版本 #7.3），与短回应面板走同一套纯状态模型。
     * 发新串没有共享回复草稿，返回 null。
     */
    fun applyReplyExit(action: ReplyExitAction): ReplyExitResult? {
        val result = replyDraftTid?.let { container.replyDrafts.applyReplyExit(it, action) } ?: return null
        if (action == ReplyExitAction.DiscardDraft) {
            sendSession = sendSession.clearAttempt()
            failedAttemptPayload = null
            error = null
        }
        return result
    }

    // ------------------------------------------------------------- 提交

    /**
     * 选图 / 撤图（1.3.3）。
     *
     * 只有「正文一个字都没有」时才补一句 [SHARE_IMAGE_TEXT] 占位：岛上没有正文发不出去。
     * 已经有文字时**不补**，补了也会在下次输入时被 [stripAutoShareImage] 摘掉；
     * 撤图时若这句正是自动补的，一并收走，不留残句。
     */
    fun setImage(payload: ImagePayload?, label: String?) {
        val changed = payload !== image || label != imageLabel
        image = payload
        imageLabel = label
        if (changed) invalidateFailedCookieAttempt()
        when {
            payload == null -> {
                if (autoShareImage) {
                    autoShareImage = false
                    // 走同一个删除函数，光标留在原处（1.3.3c：原来会跳到正文开头）
                    val current = content
                    cutShareImage(current.text, current.selection.start)?.let { content = it }
                }
            }
            content.text.isBlank() -> {
                autoShareImage = true
                content = content.insertAtCursor(SHARE_IMAGE_TEXT)
            }
        }
    }

    /**
     * 真正要提交的正文。
     *
     * 岛上正文不能为空，所以「配了图、正文却被删干净」时自动补上 [SHARE_IMAGE_TEXT]。
     * 这一步不能只放在 [setImage] 里：用户完全可能先选了图、补好的占位又被自己删掉，
     * 那时发送按钮是灰的，他还以为是没选图片（1.3.3c 修）。
     */
    private fun submitContent(): String {
        val text = content.text
        return if (text.isBlank() && image != null) SHARE_IMAGE_TEXT else text
    }

    fun clearError() {
        error = null
    }

    /** 发新串入口：用户主动按「发串」→ 按设置决定是否先询问饼干（#2）。 */
    fun submitThread(forumId: Long, forumName: String) {
        requestSend(
            EditorSendTarget(
                isNewThread = true,
                forumId = forumId,
                forumName = forumName,
                threadId = null,
            )
        )
    }

    /** 带图 / 长文回应入口：同样先走发送前饼干询问（短回应在 ThreadDetailScreen 走同一套纯模型）。 */
    fun submitReply(threadId: Long, forumName: String) {
        requestSend(
            EditorSendTarget(
                isNewThread = false,
                forumId = 0L,
                forumName = forumName,
                threadId = threadId,
            )
        )
    }

    private fun effectiveName(): String = name.ifBlank { "无名氏" }

    /**
     * 真正提交。
     *
     * 饼干的**同一份快照** [cookie] 同时决定三处：发帖请求的 Cookie 头、
     * 发完后的 confirmLastPost 回查、以及成功后写入的「上次发帖使用」。
     * 本地发言记录用本次正文 / 名字，不另取饼干值（1.3.0b：身份编号由回查补）。
     * 失败时不更新「上次使用」、也不清掉快照——错误弹窗的「重试」会沿用它且不再询问。
     */
    private fun startSubmit(target: EditorSendTarget, cookie: SendCookieSnapshot) {
        submitting = true
        error = null
        lastTarget = target
        val attemptedPayload = currentSendPayload()
        val cookieHeader = container.cookies.buildCookieHeader(cookie.userHash)
        val isNewThread = target.isNewThread
        val forumId = target.forumId
        val forumName = target.forumName
        val threadId = target.threadId
        viewModelScope.launch {
            try {
                val result = if (isNewThread) {
                    container.api.postThread(
                        forumId = forumId,
                        name = effectiveName(),
                        email = email,
                        title = title,
                        content = submitContent(),
                        useWatermark = watermark,
                        image = image,
                        cookieHeader = cookieHeader,
                    )
                } else {
                    container.api.postReply(
                        threadId = threadId ?: 0L,
                        name = effectiveName(),
                        email = email,
                        title = title,
                        content = submitContent(),
                        useWatermark = watermark,
                        image = image,
                        cookieHeader = cookieHeader,
                    )
                }

                /*
                 * 先按本地已知信息写记录（1.3.0a）。
                 *
                 * 以前这里是「等回查成功再写」，两个后果：回查拿不到饼干时
                 * 「我的发言」不显示饼干；回查一抛异常整个写记录被跳过，
                 * 帖子发出去了却在「我的发言」里看不到。
                 *
                 * 但**饼干一栏这里必须留空**（1.3.0b）：`CookieProfile.userHash` 存的是
                 * 原始饼干值（虚构示例：%D0%D1…），不是站点对外的 7 位身份编号。1.3.0a 把它直接写了
                 * 进去，列表里于是出现一长串百分号编码，还把同一行的时间挤没了。
                 * 7 位编号只有服务端知道，等回查来补。
                 */
                val localRecord = LocalPostRecord(
                    id = 0L,
                    resto = if (isNewThread) 0L else (threadId ?: 0L),
                    tid = result.threadId ?: threadId ?: 0L,
                    title = if (isNewThread) title else "",
                    // 记的是**实际发出去的**正文，与上面同一个取值口径
                    content = submitContent(),
                    name = effectiveName(),
                    userHash = "",
                    forumId = forumId,
                    forumName = forumName,
                    time = localNowText(),
                    timestamp = System.currentTimeMillis(),
                )
                var recorded = container.history.recordMyPostChecked(localRecord)
                var finalRecord = localRecord

                // 回查服务端：只用来补楼号 / 正式正文 / 服务端时间 / 身份编号，
                // 失败不影响「已发出」。饼干要传这次实际用的那块（1.3.0b）。
                val confirmed = runCatching {
                    container.api.confirmLastPost(
                        if (isNewThread) null else threadId,
                        cookieHeader = cookieHeader,
                    )
                }.getOrNull()
                val finalTid = result.threadId ?: confirmed?.resto?.takeIf { it != 0L } ?: threadId
                if (confirmed != null) {
                    finalRecord = localRecord.copy(
                        id = confirmed.id ?: 0L,
                        tid = finalTid ?: 0L,
                        title = if (isNewThread) title else confirmed.title.orEmpty(),
                        content = confirmed.content?.let(::htmlToPlainText) ?: localRecord.content,
                        name = confirmed.displayName ?: localRecord.name,
                        userHash = confirmed.userHash.displayUserHashOrNull().orEmpty(),
                        time = confirmed.now?.takeIf { it.isNotBlank() } ?: localRecord.time,
                    )
                } else if (finalTid != null && finalTid != localRecord.tid) {
                    // 回查没成功，但发送结果里带回了串号：把 tid 更正过来
                    finalRecord = localRecord.copy(tid = finalTid)
                }
                // 补全后的那条也要确认落盘：它才是最终要展示的版本
                if (finalRecord != localRecord) {
                    recorded = container.history.recordMyPostChecked(finalRecord)
                }

                // 发送成功后才更新「上次发帖使用」：用本次真正发送的那一块（取消 / 失败都不改）。
                // 写设置失败不能把已经发出去的帖子误报成「发送失败」，所以单独兜住。
                runCatching { container.settings.setLastPostCookieId(cookie.id) }
                sendSession = sendSession.onSent(cookie)
                failedAttemptPayload = null

                doneThreadId = finalTid
                doneMessage = result.message
                done = true
                // 记录没写成功：帖子已经发出，不能报「发送失败」，单独提示并提供重试
                if (!recorded) {
                    pendingRecord = finalRecord
                    recordFailed = true
                }
                // 发出去了就把这条草稿清掉，免得下次进这个串又冒出来
                replyDraftTid?.let { container.replyDrafts.clear(it) }
                // 附件也一样：这次用掉的图不该留给下一次
                clearTransientAttachment()
            } catch (t: Throwable) {
                // 离开编辑器导致的取消不是「发送失败」，更不能当成服务端拒绝（1.3.5）
                if (!t.isCancellationLike()) {
                    // 发送失败后不仅错误框的「重试」，再按主发送按钮也必须沿用这次确认过的饼干。
                    sendSession = sendSession.onAttemptFailed()
                    failedAttemptPayload = attemptedPayload
                    // 服务端的拒绝原文原样转述并说明来源（用户第 6 条）：
                    // 审核、违禁词、间隔过短都是服务器的判断，本应用不过滤、不审核。
                    error = when (t) {
                        is NmbBusinessException ->
                            "服务器返回：${t.userMessage}\n" +
                                "该提示由 X 岛服务器返回，七号岛不过滤、不审核任何文字或图片。"
                        is NmbException -> t.userMessage
                        else -> t.message ?: "发送失败"
                    }
                }
            } finally {
                submitting = false
            }
        }
    }

    /**
     * 清掉「本次附件」这类**面板级**临时状态。
     *
     * 为什么需要它：编辑器实例按串号缓存复用（`viewModel(key = "editor-reply-$tid")`），
     * 而 [image] / [imageLabel] 既不属于共享草稿（草稿只有正文 / 名字 / 标题，
     * 那份**刻意**要跨面板保留），又会跟着 ViewModel 一起活下来 ——
     * 于是「上一次回复加过图，下一次打开长回复面板图还在」（1.2.2a 修）。
     * 界面在**离开面板时**显式调用这里。
     *
     * **刻意的两个不做**：
     * 1. 不塞进 [resetCompletion] 当副作用 —— 那个函数还被别的路径复用，
     *    隐式清图以后很容易又漏一处；
     * 2. 不动 [watermark] —— 它跟着设置里的默认水印走，而那是在实例首次创建时读一次的，
     *    在这里清掉等于把用户在设置里打开的水印静默关掉。
     */
    fun clearTransientAttachment() {
        image = null
        imageLabel = null
        // 若失败尝试带图，离开编辑器后附件按约定清掉，它已不是同一份内容。
        invalidateStaleFailedAttempt()
    }

    /**
     * 清掉「发送完成」状态。
     *
     * 编辑器实例按串号缓存复用：上次发送成功后 done 一直是 true，
     * 下次再进编辑器会立刻重演一遍「成功 → 退出 → 刷新」（1.1.1b 修的 bug）。
     * 界面消费完 done 之后必须调用这里复位。
     */
    fun resetCompletion() {
        done = false
        doneThreadId = null
        doneMessage = ""
        // 发新串发出去之后必须清空（1.3.1b）。
        //
        // 实例是按版块缓存复用的（`viewModel(key = "editor-new-<fid>")`），
        // 只复位 done 的话，下次点「发新串」会把上一封的正文原样带出来——
        // 用户看到的就是「发完一帖，再发一帖，内容还在」。
        if (replyDraftTid == null) {
            localTitle = ""
            localContent = TextFieldValue("")
            // 名字不清：那是「我用什么名字发」，与这一封的内容无关，
            // 清了反而每次都要重填（默认值不会再灌进来，initDefaults 只跑一次）
            viewModelScope.launch { runCatching { container.newThreadDraft.clear() } }
        }
    }
}
