package com.qihaodao.xdnmb.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LastPage
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.R
import com.qihaodao.xdnmb.data.model.LocalPostRecord
import com.qihaodao.xdnmb.data.model.displayUserHashOrNull
import com.qihaodao.xdnmb.data.net.NmbApi
import com.qihaodao.xdnmb.data.model.PostDto
import com.qihaodao.xdnmb.data.store.ReplySendPayload
import com.qihaodao.xdnmb.data.model.realTitle
import com.qihaodao.xdnmb.data.net.NmbBusinessException
import com.qihaodao.xdnmb.data.net.NmbException
import com.qihaodao.xdnmb.ui.Route
import com.qihaodao.xdnmb.ui.common.ErrorBox
import com.qihaodao.xdnmb.ui.common.GuideHints
import com.qihaodao.xdnmb.ui.common.LoadingBox
import com.qihaodao.xdnmb.ui.common.EmptyBox
import com.qihaodao.xdnmb.ui.common.PostNoTarget
import com.qihaodao.xdnmb.ui.common.ReplyExitAction
import com.qihaodao.xdnmb.ui.common.COOKIE_NOT_CONFIGURED_HINT
import com.qihaodao.xdnmb.ui.common.SendCookieDecision
import com.qihaodao.xdnmb.ui.common.SendCookieSession
import com.qihaodao.xdnmb.ui.common.SendCookieSnapshot
import com.qihaodao.xdnmb.ui.common.defaultSendCookieId
import com.qihaodao.xdnmb.ui.common.localNowText
import com.qihaodao.xdnmb.ui.common.onDoubleTap
import com.qihaodao.xdnmb.ui.common.openInBrowser
import com.qihaodao.xdnmb.ui.common.rememberCopyToClipboard
import com.qihaodao.xdnmb.ui.common.resolvePostNo
import com.qihaodao.xdnmb.ui.common.shareText
import com.qihaodao.xdnmb.ui.common.threadShareText
import com.qihaodao.xdnmb.ui.common.threadShareUrl
import com.qihaodao.xdnmb.ui.common.postShareUrl
import com.qihaodao.xdnmb.ui.common.submitReport
import com.qihaodao.xdnmb.ui.components.BoardRuleSheet
import com.qihaodao.xdnmb.ui.components.COMPACT_LOADING_TEXT
import com.qihaodao.xdnmb.ui.components.CompactCountDisplay
import com.qihaodao.xdnmb.ui.components.CompactEarlierDisplay
import com.qihaodao.xdnmb.ui.components.CompactPageDisplay
import com.qihaodao.xdnmb.ui.components.CompactReplyBarMetrics
import com.qihaodao.xdnmb.ui.components.CompactReplyBarWidths
import com.qihaodao.xdnmb.ui.components.GuideHintCard
import com.qihaodao.xdnmb.ui.components.LocalOpenImage
import com.qihaodao.xdnmb.ui.components.LocalOpenImageAt
import com.qihaodao.xdnmb.ui.components.OpSection
import com.qihaodao.xdnmb.ui.components.QuotePreviewSheet
import com.qihaodao.xdnmb.ui.components.ReplyItem
import com.qihaodao.xdnmb.ui.components.ReplySheet
import com.qihaodao.xdnmb.ui.components.ReportDialog
import com.qihaodao.xdnmb.ui.components.SendCookieConfirmDialog
import com.qihaodao.xdnmb.ui.components.CookiePickerSheet
import com.qihaodao.xdnmb.ui.components.TipsCard
import com.qihaodao.xdnmb.ui.components.compactCountText
import com.qihaodao.xdnmb.ui.components.compactEarlierDescription
import com.qihaodao.xdnmb.ui.components.compactEarlierText
import com.qihaodao.xdnmb.ui.components.compactFullCountText
import com.qihaodao.xdnmb.ui.components.compactLoadingDescription
import com.qihaodao.xdnmb.ui.components.compactPageContentDescription
import com.qihaodao.xdnmb.ui.components.compactPageText
import com.qihaodao.xdnmb.ui.components.planCompactReplyBar
import com.qihaodao.xdnmb.ui.components.rememberGuideHint
import com.qihaodao.xdnmb.data.model.headlineTitle
import com.qihaodao.xdnmb.ui.content.htmlToPlainText
import com.qihaodao.xdnmb.ui.content.parsePostContent
import com.qihaodao.xdnmb.ui.theme.LocalAppColors
import com.qihaodao.xdnmb.ui.vm.ThreadDetailViewModel
import com.qihaodao.xdnmb.ui.vm.isCancellationLike
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadDetailScreen(
    container: AppContainer,
    vm: ThreadDetailViewModel,
    route: Route.Thread,
    onBack: () -> Unit,
    /** 双栏右上角「收起这个串」：回列表，而不是回上一个串（1.3.17c）。 */
    onOpenThread: (Long, String, Long, String) -> Unit,
    onOpenEditor: (Route) -> Unit,
    onToast: (String) -> Unit,
    /** fid → 版块名。「更多」里的「查看本版版规」要用它，取不到就不显示这一项。 */
    boardNameOf: (Long) -> String? = { null },
    modifier: Modifier = Modifier,
) {
    // 按串号各持一份滚动状态。双栏（平板）下右栏始终是同一个 composable，
    // 只有 vm.tid 变化才会换串；若共用一个 LazyListState，新串会沿用上一个串的
    // 滚动位置，看起来就像「刚打开就停在中间、楼主帖不见了」。
    // 「回到上次读到的位置」是由 vm.scrollTarget 单独负责的，与这个状态无关，
    // 所以换掉它是安全的。
    val listState = remember(vm.tid) { LazyListState() }

    /**
     * 此刻视线所在的那一页（1.3.0a）。
     *
     * 页码原先打印的是「已载入的第一页..最后一页」，于是往前翻到第 1 页时
     * 仍然写着「第 1–3 页」——用户看到的是第 1 页，数字却没跟着回去。
     * 现在取**第一个可见的楼层**所属的页；视线落在串首正文上时退回 [vm.startPage]。
     *
     * 用 `derivedStateOf` 包住：滚动时 layoutInfo 每帧都变，但页码只在跨页时变，
     * 不包的话整条工具行会跟着每一帧重组。
     */
    val currentPage by remember(vm.tid) {
        derivedStateOf {
            val first = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key is Long }
            (first?.key as? Long)?.let { vm.pageOf(it) } ?: vm.startPage
        }
    }

    // 滚到底附近就把下一页接上，连续看回复时不用手动翻页
    LaunchedEffect(listState, vm.tid) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last to info.totalItemsCount
        }.collect { (last, total) ->
            if (total > 0 && last >= total - 3) vm.loadMore()
        }
    }

    // 「回到上次读到的位置」：必须在记阅读位置之前跑，先把 restoring 立起来，
    // 免得恢复过程中的一次「最上面一楼」被当成用户读到的位置写回去。
    LaunchedEffect(route.tid, route.openLatest) {
        vm.open(route.tid, 1, route.forumName, openLatest = route.openLatest)
        vm.refreshBlockedCookies()
    }

    // 记下读到哪一楼：取屏幕里最上面那条回应，下次进来直接回到这里。
    // 除了楼号还要记「这一楼被屏幕上边缘吃掉多少像素」——竖屏一楼常常比一屏还高，
    // 只记楼号的话恢复时只能把整楼顶到最上面，用户会退回半屏之前读过的地方。
    //
    // **只在用户真的滚动过之后才上报**：列表重建（旋转屏幕、改变窗口尺寸、换页）
    // 会让最上面一楼瞬时变成列表起点，把那一刻的位置写回去会把真正的锚点冲掉，
    // 下次进来就落在错误的地方 —— 这就是「竖屏定位不准」的根因。
    LaunchedEffect(listState, vm.tid) {
        var lastAnchor: Long? = null
        var lastConsumed = 0
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo
            val anchor = visible.firstOrNull { it.key is Long }
            // 只有锚点**就是**屏幕上最上面那一项时，这个偏移才是它自己的；
            // 若它上面还压着半截别的楼（楼主帖、提示条），记 0：那种偏差顶多一楼高度。
            val consumed =
                if (anchor != null && visible.firstOrNull()?.key == anchor.key) {
                    listState.firstVisibleItemScrollOffset
                } else {
                    0
                }
            Triple(anchor?.key as? Long, consumed, listState.isScrollInProgress)
        }.collect { (postId, consumed, scrolling) ->
            // 滚动过程中先攒着，停下那一刻才写一次盘，一个手势只写一次
            if (postId != null) {
                lastAnchor = postId
                lastConsumed = consumed
            }
            if (!scrolling) {
                lastAnchor?.let { vm.noteReading(it, lastConsumed) }
                lastAnchor = null
            }
        }
    }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    /** 统一复制入口：提示语口径由它一处决定 */
    val copy = rememberCopyToClipboard(onToast)
    /**
     * 正文里两类跳转的出口。
     *
     * 站内的串链接与裸长串号都在**应用内**跳转——本站的串当然要接着用本站的界面看，
     * 甩给浏览器等于把用户踢出应用。其余链接交给系统浏览器，
     * 七号岛不内置 WebView，不替用户决定用什么看网页。
     */
    val openThreadInApp: (Long) -> Unit = { tid -> onOpenThread(tid, "", 0L, "") }
    val openUrlExternally: (String) -> Unit = { url ->
        if (!openInBrowser(context, url)) onToast("没有找到可以打开这个链接的应用")
    }

    /**
     * 正文里裸着的号码（1.2.2a）。
     *
     * 号码不携带「我是串还是楼」，所以不再直接当成串号去开——那会撞上
     * 「该串不存在」。这里与「我的 → 按串号打开」共用同一套判定（[resolvePostNo]）：
     *  - 落在本串 → 本串已载入的内容直接摆出来，一个请求都不发；
     *  - 是别的串 → 进那个串；
     *  - 是别的串里的一条回应 → 开引用小窗看内容（不能作为帖子打开）；
     *  - 查无此号 → 明确告知。
     */
    val openPostNo: (Long) -> Unit = { no ->
        val local = vm.localPostOf(no)
        when {
            no == route.tid -> scope.launch { listState.animateScrollToItem(0) }
            local != null -> vm.showQuote(local, isThreadHead = false)
            else -> scope.launch {
                try {
                    when (val target = container.api.resolvePostNo(no)) {
                        is PostNoTarget.Thread -> {
                            val p = target.post
                            onOpenThread(p.id, p.title.orEmpty(), p.fid ?: 0L, "")
                        }
                        is PostNoTarget.Reply -> vm.showQuote(target.post, isThreadHead = false)
                        PostNoTarget.NotFound -> onToast("未找到 No.$no，可能已被删除")
                    }
                } catch (t: Throwable) {
                    onToast((t as? NmbException)?.userMessage ?: "打开失败，请稍后重试")
                }
            }
        }
    }

    /**
     * 屏蔽某块饼干（1.2.2b）。
     *
     * 屏蔽的是「这个人」：列表里由它发的串、串内它发的回应都会隐藏。
     * 楼主帖本身仍然显示——否则点进来的串会变成空白，用户会以为加载失败。
     */
    /**
     * 举报（1.3.2）：被举报的楼层，null 表示没在举报。
     *
     * 串首与回应都走这一条路——两者只差一个楼层号，各写一套弹窗与提交逻辑没有意义。
     * 声明放在 [blockCookie] 之前：下面几个 lambda 都要用到它。
     */
    var reportTarget by remember { mutableStateOf<PostDto?>(null) }
    var reportBusy by remember { mutableStateOf(false) }
    var reportError by remember { mutableStateOf<String?>(null) }

    val blockCookie: (String, String) -> Unit = { hash, name ->
        scope.launch {
            container.blocks.blockCookie(hash, name)
            vm.refreshBlockedCookies()
            onToast("已屏蔽这块饼干，其发布的内容不再显示")
        }
    }

    /** 打开举报弹窗（1.3.2）。真正的提交在弹窗里，避免误触即发帖。 */
    val openReport: (PostDto) -> Unit = { post ->
        reportError = null
        reportTarget = post
    }

    /**
     * 整串的图片，顺序 = 串首在前、回应按楼序；配图与正文内嵌图都算，重复地址只留一次。
     *
     * 1.3.0a：点开大图后可以左右滑动在**这条串的所有图**之间切换，
     * 不用关掉再点下一张（用户第 15 条）。
     */
    val threadImages = remember(vm.op?.id, vm.replies, container.cdnBase) {
        buildList {
            vm.op?.let { addAll(imagesOf(it, container.cdnBase)) }
            vm.replies.forEach { addAll(imagesOf(it, container.cdnBase)) }
        }.distinct()
    }

    /*
     * 看大图的入口在下面 openImage 里：
     * 「打开 / 保存到相册 / 复制地址」统一由 AppRoot 那一层的看图宿主负责（1.3.6c），
     * 串内看图、列表缩略图、引用小窗三处共用一套。
     * 找不到对应下标时（例如引用小窗里的图）就只放这一张，不硬塞进串内列表。
     */

    var highlighted by remember { mutableStateOf<Long?>(null) }
    var showReplySheet by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    /**
     * 回复发送尝试状态按 tid 共享：短回应面板与带图 / 长文编辑器的 ViewModel
     * 读写的是容器里同一个 [com.qihaodao.xdnmb.data.store.ReplySendEntry]。
     * 已确认饼干、失败待重试和错误提示跨入口一致，换串由外层 key(route.tid) 隔离。
     */
    val replySend = container.replySend.forThread(route.tid)
    fun currentShortReplyPayload(): ReplySendPayload {
        val current = container.replyDrafts.get(route.tid)
        return ReplySendPayload(
            text = current.text.text,
            title = current.title,
            name = current.name.ifBlank { "无名氏" },
            image = null,
        )
    }
    /** 另一个入口（长文编辑器）可能改了共享草稿或附件：发送前按实际内容校验旧失败快照。 */
    fun invalidateStaleReplyAttempt() {
        replySend.invalidateStaleFailure(currentShortReplyPayload())
    }
    /** 发送成功但本地「我的发言」没写成功（1.3.0a）：告知并提供重试，绝不重发帖 */
    var recordWarning by remember { mutableStateOf(false) }
    var pendingRecord by remember { mutableStateOf<LocalPostRecord?>(null) }
    var showJumpDialog by remember { mutableStateOf(false) }
    /** 顶部下拉触发的加载（翻上一页 / 重载整串），只用来驱动下拉指示器 */
    var pullingTop by remember { mutableStateOf(false) }
    LaunchedEffect(vm.loading) {
        if (!vm.loading) pullingTop = false
    }

    /**
     * 跳到某一页并回到顶部。
     *
     * 「跳到最新页」原先是一个独立函数和两个入口（顶栏 / 列表末尾），
     * 1.3.0a 起统一收进跳页对话框，只保留这一条共同路径。
     */
    val jumpToPage: (Int) -> Unit = { target ->
        if (target >= 1) {
            vm.loadPage(target)
            // 换了一页就该从头看，不能停在上一页的滚动位置
            scope.launch { listState.animateScrollToItem(0) }
        }
    }

    // ---- 看大图（需求第 15 条 / 19 条）-------------------------------------
    //
    // 1.3.6c：宿主统一挂在 AppRoot，本页只负责「打开哪几张」。
    // 原因：本页处在 Scaffold 的内边距里面，自己画覆盖层盖不住状态栏；
    // 而看图必须铺满整块屏幕，否则「恰好一屏」的截图还是会被切掉一条。
    val openImageNow = LocalOpenImage.current
    val openImageSet = LocalOpenImageAt.current
    val openImage: (String) -> Unit = { url ->
        val index = threadImages.indexOf(url)
        if (index >= 0) openImageSet(threadImages, index) else openImageNow(url)
    }

    /**
     * 引用某条回应（串首也算一条）：插到**光标处**，不是一律追加到末尾，然后打开回复面板。
     *
     * 插入前先保存完整 TextFieldValue 快照（正文 + 光标 / 选区），供回应面板与带图 /
     * 长文编辑器里的「已插入引用 No.xxxx　撤销」逐字还原（下一版本 #7.2）。
     * 再次引用会重新取快照；任何改正文的操作都会让旧快照失效（见 ReplyDraftStore.setText）。
     */
    val quoteIntoDraft: (PostDto) -> Unit = { quoted ->
        container.replyDrafts.insertQuote(route.tid, quoted.id)
        // 正文已改：上一轮失败待重试的确认饼干作废，下一次发送重新按设置决定。
        replySend.session = replySend.session.clearAttempt()
        replySend.error = null
        replySend.failedPayload = null
        showReplySheet = true
    }

    // 回复草稿放在共享仓库里：串内的普通回应面板与「带图 / 长文」编辑器读写的是同一份，
    // 在一边写一半、切到另一边接着写，不会丢。名字也一起存。
    val draft = container.replyDrafts.get(route.tid)

    // 当前「浏览 / 全局」使用中的饼干：只作默认发送顺序的回落依据，不改它。
    val activeRead by container.cookies.activeReadFlow.collectAsStateWithLifecycle(null)
    val allCookies by container.cookies.cookiesFlow.collectAsStateWithLifecycle(emptyList())
    val chooseCookieBeforeSend by container.settings.chooseCookieBeforeSendFlow.collectAsStateWithLifecycle(false)
    val lastPostCookieId by container.settings.lastPostCookieIdFlow.collectAsStateWithLifecycle(null)

    // 1.3.21 按用户要求：关闭「发送前选择饼干」时恢复旧的内联选择，默认顺序同旧版。
    var replyCookieId by remember { mutableStateOf<String?>(null) }
    // 区分“外部写入的新 lastPost”和上一次同步值：本页刚手动选 C 后，clearAttempt 触发的
    // effect 重算不能被尚未写回的旧 lastPost A 覆盖（1.3.24 反向同步补充）。
    var observedLastPostCookieId by remember { mutableStateOf(lastPostCookieId) }
    var showCookiePicker by remember { mutableStateOf(false) }
    LaunchedEffect(
        allCookies,
        activeRead,
        lastPostCookieId,
        replySend.session.confirmed?.id,
        replySend.session.failedAttempt,
    ) {
        val lastPostChanged = lastPostCookieId != observedLastPostCookieId
        observedLastPostCookieId = lastPostCookieId
        val confirmed = replySend.session.confirmed?.id
            ?.takeIf { id -> allCookies.any { it.id == id } }
        val last = lastPostCookieId?.takeIf { id -> allCookies.any { it.id == id } }
        val current = replyCookieId?.takeIf { id -> allCookies.any { it.id == id } }
        replyCookieId = when {
            // 失败待重试：已确认的饼干优先，不能被「上次发帖使用」改掉。
            replySend.session.failedAttempt && confirmed != null -> confirmed
            // 另一入口（短回应 / 长编辑器）选了新饼干：跟随最新的 lastPostCookieId（P2-7）。
            lastPostChanged && last != null -> last
            // 本页刚手动选中的 C：即使 lastPost 尚未异步写回，也保持当前选择。
            current != null -> current
            last != null -> last
            else -> defaultSendCookieId(allCookies, lastPostCookieId, activeRead?.id)
        }
    }
    LaunchedEffect(chooseCookieBeforeSend) {
        if (chooseCookieBeforeSend) showCookiePicker = false
    }

    /**
     * 短回应的发送前选饼干状态（#2）。
     *
     * 与发新串 / 带图长文编辑器共用 `ui.common` 里的同一套纯状态机：是否询问、
     * 预选、确认时重新解析、失败重试沿用、成功后更新「上次发帖使用」的规则完全一致。
     */
    var replyCookieBusy by remember { mutableStateOf(false) }
    // 选择期间可用列表变了：弹层里的选项实时更新；选中的那块消失就清掉并提示。
    LaunchedEffect(allCookies) {
        replySend.session = replySend.session.cookiesChanged(allCookies)
    }
    // 开启时确认弹层里选了哪块就是哪块；关闭时内联选择器显示实际会用 / 已确认的那块。
    val confirmedReplyCookieId = replySend.session.confirmed?.id
        ?.takeIf { id -> allCookies.any { it.id == id } }
    // 只有「失败待重试」才优先已确认的饼干；成功后 confirmed 可能还是旧值，
    // 非失败态必须以最新 lastPost / 当前内联选择为准，否则短回应会继续用旧饼干
    // 并把全局 lastPost 写回旧值（1.3.24 审核 P2-1）。
    val effectiveReplyCookieId = com.qihaodao.xdnmb.ui.common.effectiveInlineCookieId(
        failedAttempt = replySend.session.failedAttempt,
        confirmedId = confirmedReplyCookieId,
        inlineId = replyCookieId,
    )
    val replyCookie = allCookies.firstOrNull { it.id == effectiveReplyCookieId }

    LaunchedEffect(vm.toast) {
        vm.toast?.let {
            onToast(it)
            vm.toast = null
        }
    }

    // 引用定位：只有用户主动点「定位」才会滚
    LaunchedEffect(vm.scrollTarget, vm.replies, vm.page) {
        val target = vm.scrollTarget ?: return@LaunchedEffect
        // OP + Tips + 「从第 n 页开始」提示条：提示条只在 startPage>1 时占一个位
        val offset = (if (vm.tips != null) 2 else 1) + (if (vm.startPage > 1) 1 else 0)
        // 必须按**实际渲染的列表**算下标：开了「只看 PO」时渲染的是 visibleReplies，
        // 用未筛选的 replies 算出来的下标会整体偏前，定位就落在别的楼层上。
        // 楼主帖本身不在 replies 里，它永远是列表第 0 项。
        val asOp = target == vm.tid
        val replyIndex = if (asOp) -1 else vm.visibleReplies.indexOfFirst { it.id == target }
        if (asOp || replyIndex >= 0) {
            listState.animateScrollToItem(if (asOp) 0 else replyIndex + offset, vm.scrollOffsetTarget)
            highlighted = if (asOp) null else target
            vm.consumeScrollTarget()
            if (!asOp) {
                delay(1600)
                highlighted = null
            }
        } else if (!vm.loading && vm.replies.isNotEmpty()) {
            // 目标楼确实不在列表里了（被删，或被「只看 PO」滤掉）：
            // 也必须解除恢复态。否则 restoring 永远为 true，阅读位置上报被彻底关掉，
            // 之后每次进串都只能停在同一个旧位置 —— 这就是「定位不准」的成因之一。
            vm.consumeScrollTarget()
        }
    }

    val thread = vm.thread

    // 上下文提示（#10）：第一次真正进入串时在内容区上方出现一条，按未看过的顺序轮换。
    // 每个提示 id 各有自己的已看状态（不再是旧的全局 thread_hint_dismissed）；
    // 总开关在设置里、默认开，关闭后立即隐藏。放在内容区上方而不是 LazyColumn 的头部，
    // 这样不改变楼层下标，阅读位置恢复的偏移计算不受影响。
    val guideHintState by container.settings.guideHintStateFlow.collectAsStateWithLifecycle(null)
    val threadHint = rememberGuideHint(
        contextKey = route.tid,
        triggers = if (thread != null) buildList {
            add(GuideHints.TRIGGER_THREAD_GESTURES)
            // 多页串才讲页码入口；有回应才讲引用。
            if (vm.totalPages > 1) add(GuideHints.TRIGGER_THREAD_PAGING_PO)
            if (vm.replies.isNotEmpty()) add(GuideHints.TRIGGER_THREAD_QUOTE)
        } else {
            emptyList()
        },
        state = guideHintState,
        // 回复面板（编辑 / 键盘）打开时不挑新提示；已经出现过的先隐藏，关闭后也不会换一条回来。
        suppressed = showReplySheet,
        onSeen = { id -> scope.launch { container.settings.markGuideHintSeen(id) } },
    )

    // -------------------------------------------------- 短回应发送前的饼干选择（#2）

    /**
     * 短回应真正发请求的那一步。
     *
     * **已经确认过的饼干快照** [cookie] 同时用于：发帖请求的 Cookie 头、
     * 发完后的 confirmLastPost 回查、以及成功后写入的「上次发帖使用」。
     * 失败时保留快照，「重试」会沿用它且不再询问（`replySend.session.confirmed`）。
     */
    fun performReplySend(cookie: SendCookieSnapshot) {
        if (sending) return
        val text = container.replyDrafts.get(route.tid).text.text
        val sender = container.replyDrafts.get(route.tid).name.ifBlank { "无名氏" }
        val replyTitle = container.replyDrafts.get(route.tid).title
        val attemptedPayload = ReplySendPayload(
            text = text,
            title = replyTitle,
            name = sender,
            image = null,
        )
        val cookieHeader = container.cookies.buildCookieHeader(cookie.userHash)
        sending = true
        replySend.error = null
        scope.launch {
            try {
                val result = container.api.postReply(
                    threadId = route.tid,
                    name = sender,
                    email = "",
                    title = replyTitle,
                    content = text,
                    useWatermark = false,
                    image = null,
                    // 短回应也用本次确认的那块饼干：发送 / 回查必须同源（#2）
                    cookieHeader = cookieHeader,
                )

                /*
                 * 记录「我的发言」（1.3.0a 重做）。
                 *
                 * 两个老问题：
                 * ① 饼干一栏取的是**回查结果**的 userHash，回查不成功就记成空，
                 *    「我的发言」于是不显示饼干（用户第 13 条）；
                 * ② 回查与写记录在同一个 try 里，回查一抛异常就整个跳过写记录，
                 *    表现是「发了回复却看不到记录」（用户第 14 条）。
                 *
                 * 现在：先按**本地已知信息**写一条，回查单独 try，
                 * 成功后再把楼号、正式正文、服务端时间与 7 位身份编号补上。
                 * 饼干一栏本地写不了 —— 原始饼干值不是身份编号，见下面的注释（1.3.0b）。
                 */
                val localRecord = LocalPostRecord(
                    id = 0L,
                    resto = route.tid,
                    tid = route.tid,
                    title = thread?.title.orEmpty(),
                    content = text,
                    name = sender,
                    // 饼干一栏留空：CookieProfile.userHash 存的是原始饼干值（虚构示例：%D0%D1…），
                    // 不是站点对外的 7 位身份编号，写进记录只会显示成长串乱码（1.3.0b）。
                    // 7 位编号等回查来补。
                    userHash = "",
                    forumId = thread?.fid ?: 0L,
                    forumName = route.forumName,
                    time = localNowText(),
                    timestamp = System.currentTimeMillis(),
                )
                var recorded = container.history.recordMyPostChecked(localRecord)
                var finalRecord = localRecord

                // 回查只用来补楼号 / 正式正文 / 服务端时间 / 身份编号；失败不影响「已发出」。
                // 饼干要传本次真正发送用的那一块（#2 / 1.3.0b），否则回查的是默认饼干的最后一条。
                val confirmed = runCatching {
                    container.api.confirmLastPost(
                        route.tid,
                        cookieHeader = cookieHeader,
                    )
                }.getOrNull()
                if (confirmed != null) {
                    finalRecord = localRecord.copy(
                        id = confirmed.id ?: 0L,
                        content = confirmed.content?.let(::htmlToPlainText)
                            ?: localRecord.content,
                        name = confirmed.displayName ?: localRecord.name,
                        userHash = confirmed.userHash.displayUserHashOrNull().orEmpty(),
                        time = confirmed.now?.takeIf { it.isNotBlank() }
                            ?: localRecord.time,
                    )
                    recorded = container.history.recordMyPostChecked(finalRecord)
                }

                // 发送成功后才更新「上次发帖使用」：用本次确认并真正发送的那一块
                // （取消 / 失败都不改）。写设置失败不能把已发出的帖子误报成失败，单独兜住。
                runCatching { container.settings.setLastPostCookieId(cookie.id) }
                replyCookieId = cookie.id
                replySend.session = replySend.session.onSent(cookie)
                replySend.failedPayload = null

                // 发出去了才清草稿，失败时内容要留着让用户重试
                container.replyDrafts.clear(route.tid)
                showReplySheet = false
                onToast("${result.message}，刷新后即可看到")
                vm.refreshLatest()

                // 记录没写成功：帖子已经发出，不能报「发送失败」，单独说清楚并留下重试
                if (!recorded) {
                    pendingRecord = finalRecord
                    recordWarning = true
                }
            } catch (t: Throwable) {
                if (t.isCancellationLike()) return@launch
                // 失败后主「发布」与错误框的「重试」都要沿用这次确认的饼干。
                replySend.session = replySend.session.onAttemptFailed()
                replySend.failedPayload = attemptedPayload
                // 失败原因就地钉在面板上（一闪而过的 toast 常被错过）。
                // 服务端的拒绝原文原样转述，并说明它来自服务器——
                // 七号岛不过滤、不审核任何文字或图片。
                replySend.error = when (t) {
                    is NmbBusinessException ->
                        "服务器返回：${t.userMessage}\n" +
                            "该提示由 X 岛服务器返回，七号岛不过滤、不审核任何文字或图片。"
                    is NmbException -> t.userMessage
                    else -> t.message ?: "回应失败，请稍后重试"
                }
            } finally {
                sending = false
            }
        }
    }

    /**
     * 用户按「发布」：按最新设置与饼干列表决定——
     * 关闭或只有一块就直接发默认饼干；开启且 >= 2 块先弹确认；0 块给既有未配置提示、不发请求。
     */
    fun requestReplySend() {
        if (sending || replyCookieBusy || replySend.session.ask != null) return
        if (container.replyDrafts.get(route.tid).text.text.isBlank()) return
        invalidateStaleReplyAttempt()
        replySend.error = null
        replyCookieBusy = true
        scope.launch {
            try {
                val cookies = container.cookies.cookiesFlow.first()
                val enabled = container.settings.chooseCookieBeforeSendFlow.first()
                val last = container.settings.lastPostCookieIdFlow.first()
                val activeId = container.cookies.activeReadIdFlow.first()
                val effectiveLast = if (!enabled) {
                    effectiveReplyCookieId ?: last
                } else {
                    last
                }
                val base = replySend.session.copy(lastPostCookieId = effectiveLast)
                when (val decision = base.request(enabled, cookies, activeId)) {
                    is SendCookieDecision.Send -> {
                        replySend.session = decision.session
                        performReplySend(decision.cookie)
                    }
                    is SendCookieDecision.Ask -> replySend.session = decision.session
                    is SendCookieDecision.NoCookie -> {
                        replySend.session = decision.session
                        replySend.error = COOKIE_NOT_CONFIGURED_HINT
                    }
                }
            } finally {
                replyCookieBusy = false
            }
        }
    }

    /**
     * 确认弹层里按「用这块发送」：按**此刻**的可用列表重新解析选中的 id。
     * 那块已消失 → 留在弹层提示，不发旧引用；解析成功 → 关闭弹层并真正发送。
     */
    fun confirmReplySendCookie() {
        if (sending || replyCookieBusy || replySend.session.ask == null) return
        replyCookieBusy = true
        scope.launch {
            try {
                val cookies = container.cookies.cookiesFlow.first()
                val base = replySend.session.copy(
                    lastPostCookieId = container.settings.lastPostCookieIdFlow.first(),
                )
                when (val decision = base.confirm(cookies)) {
                    is SendCookieDecision.Send -> {
                        replySend.session = decision.session
                        performReplySend(decision.cookie)
                    }
                    is SendCookieDecision.Ask -> replySend.session = decision.session
                    is SendCookieDecision.NoCookie -> replySend.session = decision.session
                }
            } finally {
                replyCookieBusy = false
            }
        }
    }

    /**
     * 错误弹窗的「重试」：沿用这次已经确认的饼干，不再重新询问（#2）。
     * 只有那块已被删掉 / 从没确认过时，才按设置重新决定（可能再次询问 / 回落默认 / 未配置）。
     */
    fun retryReplySend() {
        if (sending || replyCookieBusy || replySend.session.ask != null) return
        invalidateStaleReplyAttempt()
        if (!replySend.session.failedAttempt ||
            container.replyDrafts.get(route.tid).text.text.isBlank()
        ) {
            // 正文已改 / 已清空 / 草稿已不保留：旧错误框不再有发送资格。
            replySend.error = null
            replySend.session = replySend.session.clearAttempt()
            replySend.failedPayload = null
            return
        }
        replySend.error = null
        replyCookieBusy = true
        scope.launch {
            try {
                val cookies = container.cookies.cookiesFlow.first()
                val enabled = container.settings.chooseCookieBeforeSendFlow.first()
                val last = container.settings.lastPostCookieIdFlow.first()
                val activeId = container.cookies.activeReadIdFlow.first()
                val effectiveLast = if (!enabled) {
                    effectiveReplyCookieId ?: last
                } else {
                    last
                }
                val base = replySend.session.copy(lastPostCookieId = effectiveLast)
                when (val decision = base.retry(enabled, cookies, activeId)) {
                    is SendCookieDecision.Send -> {
                        replySend.session = decision.session
                        performReplySend(decision.cookie)
                    }
                    is SendCookieDecision.Ask -> replySend.session = decision.session
                    is SendCookieDecision.NoCookie -> {
                        replySend.session = decision.session
                        replySend.error = COOKIE_NOT_CONFIGURED_HINT
                    }
                }
            } finally {
                replyCookieBusy = false
            }
        }
    }

    var showMoreMenu by remember { mutableStateOf(false) }
    /** 「更多」里的「查看本版版规」：本串所属版块名，取不到就不显示这一项。 */
    val boardName = thread?.fid?.let { boardNameOf(it) }?.takeIf { it.isNotBlank() }
    var showRule by remember { mutableStateOf(false) }

    /** 刷新时发现串尾离得很远：只提醒在第几页，位置不动，用户自己用「跳页」过去。 */
    LaunchedEffect(vm.tailNotice) {
        vm.tailNotice?.let {
            onToast(it)
            vm.tailNotice = null
        }
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // ------------------------------------------------------------ 顶栏
            Row(
                Modifier
                    .fillMaxWidth()
                    // 横竖屏 / 单双栏统一用同一套紧凑顶栏：surface 底、两栏布局、相同按钮。
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(
                        start = 4.dp,
                        end = 4.dp,
                        top = 3.dp,
                        bottom = 3.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
                }
                Column(
                    Modifier
                        .weight(1f)
                        // 双击标题区 = 回到本串顶部（1.2.2a）。
                        // 这里**不刷新**：串详情的「刷新」有自己的语义（重载当前页 + 末尾页），
                        // 双击顺手刷新会让人莫名其妙丢了阅读位置。
                        .onDoubleTap { scope.launch { listState.animateScrollToItem(0) } },
                ) {
                    Text(
                        text = thread?.realTitle ?: "No.${route.tid}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append("No.${route.tid}")
                            thread?.replyCount?.let { append(" · 回应 $it") }
                            if (route.forumName.isNotBlank()) append(" · ${route.forumName}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // 横竖屏统一：顶栏固定用「只看 PO」双态图标；跳页并入第二栏页码，刷新放到更多菜单。
                OnlyPoIconButton(onlyPo = vm.onlyPo, onToggle = { vm.onlyPo = !vm.onlyPo })
                IconButton(onClick = { vm.toggleSubscribe() }) {
                    Icon(
                        imageVector = if (vm.subscribed == true) Icons.Rounded.Bookmark
                        else Icons.Rounded.BookmarkBorder,
                        // 术语统一为「订阅」：第 1 条已把「订阅」钉成唯一说法，
                        // 无障碍标签不能还叫「收藏」，否则读屏用户和正文对不上。
                        contentDescription = if (vm.subscribed == true) "取消订阅" else "订阅",
                        // 已订阅用配色的 semantic.subscribed 强调（不是普通主色）；未订阅沿用次要墨色。
                        tint = if (vm.subscribed == true) LocalAppColors.current.subscribed
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box {
                    IconButton(onClick = { showMoreMenu = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "更多")
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                    ) {
                        // 顶栏统一不再放刷新按钮；这里保留入口。下拉、列表底部刷新也保持。
                        DropdownMenuItem(
                            text = { Text("刷新") },
                            onClick = {
                                showMoreMenu = false
                                vm.refreshLatest()
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                            },
                        )
                        HorizontalDivider()
                        // 这里放「偶尔才用一次」的动作。
                        DropdownMenuItem(
                            text = { Text("复制链接") },
                            onClick = {
                                showMoreMenu = false
                                clipboard.setText(
                                    AnnotatedString("https://www.nmbxd1.com/t/${route.tid}"),
                                )
                                onToast("已复制链接")
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Link, contentDescription = null)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("浏览器打开") },
                            onClick = {
                                showMoreMenu = false
                                openUrlExternally("https://www.nmbxd1.com/t/${route.tid}")
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = null)
                            },
                        )
                        // 分享此串（1.3.5b）：走系统分享面板，不带任何统计
                        DropdownMenuItem(
                            text = { Text("分享此串") },
                            onClick = {
                                showMoreMenu = false
                                shareText(
                                    context,
                                    threadShareText(
                                        thread?.realTitle,
                                        thread?.content?.let { htmlToPlainText(it) },
                                        threadShareUrl(route.tid),
                                    ),
                                    "分享此串",
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Share, contentDescription = null)
                            },
                        )
                        if (boardName != null) {
                            DropdownMenuItem(
                                text = { Text("版规") },
                                onClick = {
                                    showMoreMenu = false
                                    showRule = true
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.MenuBook, contentDescription = null)
                                },
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("屏蔽串") },
                            onClick = {
                                showMoreMenu = false
                                scope.launch {
                                    container.blocks.blockThread(
                                        tid = route.tid,
                                        title = thread?.headlineTitle().orEmpty(),
                                        preview = thread?.content
                                            ?.let { htmlToPlainText(it).replace(Regex("\\s+"), " ").trim().take(70) }
                                            .orEmpty(),
                                    )
                                    onToast("已屏蔽此串，列表里不会再出现")
                                    onBack()
                                }
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Block, contentDescription = null)
                            },
                        )
                        // 举报（1.3.2）：这里的对象是**本串的楼主帖**，与串首长按菜单里的那一项
                        // 是同一个目标；回应各自在它自己的长按菜单里举报。
                        vm.op?.let { head ->
                            DropdownMenuItem(
                                text = { Text("举报") },
                                onClick = {
                                    showMoreMenu = false
                                    openReport(head)
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Flag, contentDescription = null)
                                },
                            )
                        }
                        // 「屏蔽版块」菜单项按用户要求移除（1.1.1b 第 4 条）：
                        // 按来源版块隐藏是时间线的功能，入口留在时间线页的筛子图标里。
                    }
                }
            }

            // 横竖屏统一第二栏：计数 + 页码入口 + 载入上一页合成一条紧凑栏。
            // 单页串只显示「已载入 X / X 条回应」；首次加载不显示空计数栏，避免闪一下。
            if (thread != null || vm.totalPages > 1 || vm.startPage > 1) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CompactReplyBar(
                    currentPage = currentPage,
                    startPage = vm.startPage,
                    totalPages = vm.totalPages,
                    loadedCount = vm.replies.size,
                    totalCount = thread?.replyCount ?: 0,
                    loading = vm.loading,
                    onLoadEarlier = { vm.loadEarlier() },
                    onJump = { showJumpDialog = true },
                )
            }

            if (vm.loading && thread == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 内容流内联提示条（#10）：不遮挡正文、不抢公告 / 更新弹窗，可随时忽略。
            threadHint.topic?.let { topic ->
                GuideHintCard(topic = topic, onDismiss = { threadHint.dismiss() })
            }

            // ------------------------------------------------------------ 正文
            Box(Modifier.weight(1f)) {
                when {
                    vm.error != null && thread == null ->
                        ErrorBox(vm.error.orEmpty().ifBlank { "载入失败，请重试" }, onRetry = { vm.loadPage(vm.page) })

                    thread == null -> LoadingBox()

                    else -> PullToRefreshBox(
                        isRefreshing = pullingTop,
                        /*
                         * 在列表顶部继续下拉（1.2.2a）：
                         * - 列表不是从第 1 页开始的 → 往前翻一页（loadEarlier）；
                         * - 已经是从第 1 页开始的 → 从第 1 页重新载入整串。
                         * 顶部那条「回应区从第 N 页开始 / 加载第 N-1 页」的按钮保留不动：
                         * 它同时承载着「我现在在第几页」这条信息，而且比手势更好发现。
                         */
                        onRefresh = {
                            if (!vm.loading) {
                                pullingTop = true
                                if (vm.startPage > 1) vm.loadEarlier() else vm.loadPage(1)
                                scope.launch { listState.animateScrollToItem(0) }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            state = listState,
                            // 「回应」按钮浮在右下，会压住最后一条回应的串号与时间（2026-10-28 走查）。
                            // 56dp 按钮 + 22dp 外边距 ≈ 78dp，留 88dp。
                            contentPadding = PaddingValues(bottom = 88.dp),
                        ) {
                        vm.op?.let { op ->
                            item(key = "op-${op.id}") {
                                OpSection(
                                    post = op,
                                    cdnBase = container.cdnBase,
                                    subscribed = vm.subscribed,
                                    onSubscribeToggle = { vm.toggleSubscribe() },
                                    onOpenImage = openImage,
                                    onRef = { vm.loadRef(it) },
                                    onOpenThread = openThreadInApp,
                                    onOpenUrl = openUrlExternally,
                                    onOpenPostNo = openPostNo,
                                    onQuote = quoteIntoDraft,
                                    onCopy = copy,
                                    onCopyLink = {
                                        copy("https://www.nmbxd1.com/t/${route.tid}", "本串链接")
                                    },
                                    onBlockCookie = blockCookie,
                                    onReport = openReport,
                                    onShare = {
                                        shareText(
                                            context,
                                            threadShareText(
                                                op.realTitle,
                                                op.content?.let { htmlToPlainText(it) },
                                                threadShareUrl(route.tid),
                                            ),
                                            "分享此串",
                                        )
                                    },
                                )
                            }
                        }

                        vm.tips?.let { tip ->
                            item(key = "tips") {
                                TipsCard(
                                    post = tip,
                                    onRef = { vm.loadRef(it) },
                                    onOpenThread = openThreadInApp,
                                    onOpenUrl = openUrlExternally,
                                )
                            }
                        }

                        // 串首与回应之间不再放分界条（1.3.0b）：一条横线加一行字说明不了
                        // 「正文到这儿结束」，反而像多出来的装饰。现在靠串首的满宽底色
                        // 与它下方 24dp 的留白自然分区，回应保持素底。

                        if (vm.onlyPo && vm.visibleReplies.isEmpty()) {
                            item(key = "only-po-empty") {
                                HintRow("本页无楼主回应（「只看 PO」仅在已载入的回复中筛选）")
                            }
                        } else {
                            items(vm.visibleReplies, key = { it.id }) { post ->
                                ReplyItem(
                                    post = post,
                                    cdnBase = container.cdnBase,
                                    highlight = highlighted == post.id,
                                    isPo = vm.isPo(post),
                                    onOpenImage = openImage,
                                    onRef = { vm.loadRef(it) },
                                    onOpenThread = openThreadInApp,
                                    onOpenUrl = openUrlExternally,
                                    onOpenPostNo = openPostNo,
                                    onQuote = quoteIntoDraft,
                                    onCopy = copy,
                                    onCopyLink = { postId ->
                                        copy(
                                            "https://www.nmbxd1.com/t/${route.tid}#r$postId",
                                            "本串链接",
                                        )
                                    },
                                    onBlockCookie = blockCookie,
                                    onReport = openReport,
                                    onShare = { pid ->
                                        shareText(
                                            context,
                                            postShareUrl(route.tid, pid),
                                            "分享此楼",
                                        )
                                    },
                                )
                            }
                        }

                        item(key = "pager") {
                            Column(
                                Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Spacer(Modifier.height(10.dp))
                                when {
                                    vm.loading -> Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "正在载入更多回应…",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline,
                                        )
                                    }
                                    vm.endReached -> Text(
                                        text = "已到最后一页",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.outline,
                                    )
                                    else -> TextButton(onClick = { vm.loadMore() }) { Text("继续载入") }
                                }
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 96.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(onClick = { vm.refreshLatest() }) {
                                        Icon(
                                            Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("刷新")
                                    }
                                    TextButton(onClick = { scope.launch { listState.animateScrollToItem(0) } }) {
                                        Icon(
                                            Icons.Rounded.ArrowUpward,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("回到顶部")
                                    }
                                    // 「跳到最新页」已并入跳页对话框（1.3.0a）：这里不再重复一个入口
                                }
                            }
                        }
                        }
                    }
                }
            }
        }

        // 回应按钮：按需唤出，不常驻占屏
        if (thread != null) {
            ExtendedFloatingActionButton(
                onClick = { showReplySheet = true },
                icon = { Icon(Icons.Rounded.Reply, contentDescription = null) },
                text = { Text("回应") },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 22.dp),
            )
        }
    }

    if (showReplySheet) {
        ReplySheet(
            threadTitle = thread?.realTitle ?: "回应",
            text = draft.text,
            onTextChange = { next ->
                val changed = next.text != container.replyDrafts.get(route.tid).text.text
                container.replyDrafts.setText(route.tid, next)
                if (changed) {
                    replySend.session = replySend.session.clearAttempt()
                    replySend.error = null
                    replySend.failedPayload = null
                }
            },
            name = draft.name,
            onNameChange = { next ->
                val changed = next != container.replyDrafts.get(route.tid).name
                container.replyDrafts.setName(route.tid, next)
                if (changed) {
                    replySend.session = replySend.session.clearAttempt()
                    replySend.error = null
                    replySend.failedPayload = null
                }
            },
            title = draft.title,
            onTitleChange = { next ->
                val changed = next != container.replyDrafts.get(route.tid).title
                container.replyDrafts.setTitle(route.tid, next)
                if (changed) {
                    replySend.session = replySend.session.clearAttempt()
                    replySend.error = null
                    replySend.failedPayload = null
                }
            },
            sending = sending,
            sendError = replySend.error,
            // 关闭发送前询问时恢复旧的内联选择；开启时只由确认弹层选择。
            cookieLabel = if (!chooseCookieBeforeSend) {
                replyCookie?.name?.ifBlank { "未命名饼干" }
            } else {
                null
            },
            onOpenCookiePicker = if (!chooseCookieBeforeSend && allCookies.isNotEmpty()) {
                { showCookiePicker = true }
            } else {
                null
            },
            onErrorDismissed = { replySend.error = null },
            onSend = { requestReplySend() },
            // 错误弹窗的「重试」沿用已经确认的那块饼干，不再重新询问（#2）
            onRetrySend = { retryReplySend() },
            onOpenFullEditor = {
                showReplySheet = false
                // 失败待重试仍保留在共享状态里，避免编辑器的首次组合自动弹出短回应的旧错误框；
                // 真正失败 / 新内容失效会由共享状态决定，下一次发送仍可沿用已确认饼干。
                replySend.error = null
                onOpenEditor(
                    Route.Reply(
                        tid = route.tid,
                        threadTitle = thread?.displayTitle ?: route.title,
                        forumName = route.forumName,
                        quote = null,
                    )
                )
            },
            onDismiss = {
                showReplySheet = false
                // 收起不等于放弃发送尝试：保留 replySend.session 的失败重试态，但旧错误框不能下次自动再弹。
                replySend.error = null
            },
            onToast = onToast,
            // 引用撤销（#7.2）：短回应与长文编辑器共用 ReplyDraftStore 里的同一份快照
            quoteUndo = draft.quoteUndo,
            onUndoQuote = {
                if (container.replyDrafts.undoQuote(route.tid)) {
                    replySend.session = replySend.session.clearAttempt()
                    replySend.error = null
                    replySend.failedPayload = null
                }
            },
            // 退出四动作（#7.3）：与带图 / 长文回复共用同一个纯状态模型
            onReplyExit = { action ->
                val result = container.replyDrafts.applyReplyExit(route.tid, action)
                if (action == ReplyExitAction.DiscardDraft) {
                    replySend.session = replySend.session.clearAttempt()
                    replySend.error = null
                    replySend.failedPayload = null
                    replyCookieBusy = false
                }
                result
            },
        )
    }

    // 错误框被关闭 / 点外面时，也清掉共享错误文字（失败待重试状态仍然保留，
    // 切到长文编辑器后按发送仍沿用已确认饼干）。

    // 发送前确认用哪块饼干（#2）：独立 AlertDialog，盖在短回应的 ModalBottomSheet 之上，
    // 点选不会立即关闭；必须「用这块发送」才发，取消 / 返回键都只是取消。
    replySend.session.ask?.let { ask ->
        SendCookieConfirmDialog(
            ask = ask,
            busy = replyCookieBusy,
            onSelect = { replySend.session = replySend.session.select(it) },
            onConfirm = { confirmReplySendCookie() },
            onDismiss = { if (!replyCookieBusy) replySend.session = replySend.session.cancel() },
        )
    }

    if (showCookiePicker && !chooseCookieBeforeSend) {
        CookiePickerSheet(
            cookies = allCookies,
            selectedId = effectiveReplyCookieId,
            onSelect = { picked ->
                replyCookieId = picked.id
                // 明确换了发送饼干：上一轮失败确认作废，下一次按新选择发送 / 重试。
                replySend.session = replySend.session.clearAttempt()
                replySend.failedPayload = null
                replySend.error = null
                scope.launch { container.settings.setLastPostCookieId(picked.id) }
                showCookiePicker = false
            },
            onDismiss = { showCookiePicker = false },
        )
    }

    if (vm.quotePreview != null || vm.quoteLoading || vm.quoteError != null) {
        QuotePreviewSheet(
            post = vm.quotePreview,
            postIsPo = vm.quotePostIsPo,
            loading = vm.quoteLoading,
            error = vm.quoteError,
            cdnBase = container.cdnBase,
            canLocate = vm.quotePreview?.let { vm.locateInCurrentThread(it.id) } == true,
            // 只有**本身就是一个串**的引用才能打开。
            // 不能靠 resto：Api/ref 与 Api/thread 都没有这个字段（实测），
            // 旧写法 `(resto ?: 0L) == 0L` 恒为真，会把每条回应都当串首。
            // 本串串首走「定位到本串该楼」，不给「打开原帖」。
            openThreadTarget = vm.quotePreview?.let { p ->
                if (p.id == vm.tid) null
                else if (vm.quoteIsThreadHead) p.id to "打开原帖"
                else null
            },
            backSteps = vm.quoteBackSteps,
            onLocate = { vm.quotePreview?.let { vm.jumpToPost(it.id) } },
            onBack = { vm.quoteBack() },
            onCopy = {
                vm.quotePreview?.let {
                    clipboard.setText(AnnotatedString(htmlToPlainText(it.content)))
                    onToast("已复制这条回应的内容")
                }
                vm.dismissQuote()
            },
            onRef = { vm.openNestedRef(it) },
            onOpenThread = openThreadInApp,
            onOpenUrl = openUrlExternally,
            // 小窗里的配图也能点开看大图；大图盖在小窗上面，小窗不关
            onOpenImage = openImage,
            onDismiss = { vm.dismissQuote() },
        )
    }

    /*
     * 回复已经发出，但本地「我的发言」没记上（1.3.0a 第 14 条）。
     *
     * 措辞刻意不写「发送失败」：帖子上去了，重发只会重复。这里的按钮只重写记录。
     */
    if (recordWarning) {
        AlertDialog(
            onDismissRequest = {
                recordWarning = false
                pendingRecord = null
            },
            title = { Text("回复已发出") },
            text = {
                Text(
                    "但这台设备没能保存「我的发言」记录。可以重试一次，只补记录，不会重复发帖。",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val record = pendingRecord
                    recordWarning = false
                    pendingRecord = null
                    if (record != null) {
                        scope.launch {
                            val ok = container.history.recordMyPostChecked(record)
                            onToast(if (ok) "记录已保存" else "记录仍未保存，请稍后再试")
                        }
                    }
                }) { Text("重试记录") }
            },
            dismissButton = {
                TextButton(onClick = {
                    recordWarning = false
                    pendingRecord = null
                }) { Text("关闭") }
            },
        )
    }

    reportTarget?.let { target ->
        ReportDialog(
            postId = target.id,
            // 让人看清报的是哪一楼：举报是公开发帖，点错了只能再去值班室解释
            preview = target.content
                ?.let { htmlToPlainText(it).replace(Regex("\\s+"), " ").trim().take(60) }
                ?.takeIf { it.isNotBlank() },
            busy = reportBusy,
            error = reportError,
            onDismiss = {
                reportTarget = null
                reportError = null
            },
            onSubmit = { reason ->
                reportBusy = true
                reportError = null
                scope.launch {
                    try {
                        // 用本机默认作者名；没设过就交给服务端的「无名氏」。
                        val name = container.settings.defaultNameFlow.first()
                        container.api.submitReport(postId = target.id, reason = reason, name = name)
                        reportTarget = null
                        onToast("举报已提交值班室，请耐心等待管理员审核")
                    } catch (c: CancellationException) {
                        // 离开页面导致的取消不是「提交失败」，别把它显示成错误
                        throw c
                    } catch (t: Throwable) {
                        // 失败不关弹窗：理由还留着，用户补一次就能重发
                        reportError = (t as? NmbException)?.userMessage
                            ?: t.message
                            ?: "提交失败，请稍后重试"
                    } finally {
                        reportBusy = false
                    }
                }
            },
        )
    }



    if (showJumpDialog) {
        JumpPageDialog(
            totalPages = vm.totalPages,
            currentPage = vm.page,
            onJump = { target ->
                showJumpDialog = false
                vm.loadPage(target)
                // 换了一页就该从头看，不能停在上一页的滚动位置
                scope.launch { listState.animateScrollToItem(0) }
            },
            onDismiss = { showJumpDialog = false },
        )
    }

    // 版规不在 Api 里，是从版块网页上现取的，所以只在用户真的要看时才拉。
    if (showRule && boardName != null) {
        BoardRuleSheet(
            container = container,
            forumName = boardName,
            onOpenThread = onOpenThread,
            onDismiss = { showRule = false },
        )
    }
}

/**
 * 跳页（需求第 9 条）。
 *
 * 多页串在右上角给一个入口，直接填页码跳过去。站点每页 19 条回应，
 * 所以有效范围是 1..totalPages；页码超出时提示而不放行。
 *
 * 1.3.0a 起「跳到第一页 / 最后一页」作为快捷收在这里：原先「跳到最新页」
 * 单独占了顶栏一个图标、列表末尾还有一个按钮，同一件事三个入口太散。
 */
@Composable
private fun JumpPageDialog(
    totalPages: Int,
    currentPage: Int,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(currentPage.toString()) }
    val target = text.toIntOrNull()
    val valid = target != null && target in 1..totalPages

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("跳页") },
        text = {
            Column {
                Text(
                    "本串共 $totalPages 页，每页 19 条回应。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row {
                    TextButton(
                        onClick = { onJump(1) },
                        enabled = currentPage != 1,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) { Text("第一页", style = MaterialTheme.typography.labelMedium) }
                    TextButton(
                        onClick = { onJump(totalPages) },
                        enabled = currentPage != totalPages,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) { Text("最后一页", style = MaterialTheme.typography.labelMedium) }
                }
                Spacer(Modifier.height(2.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("页码") },
                    singleLine = true,
                    isError = text.isNotEmpty() && !valid,
                    supportingText = {
                        if (text.isNotEmpty() && !valid) {
                            Text("请输入 1 到 $totalPages 之间的页码")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { target?.let(onJump) }) { Text("跳转") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

/**
 * 一条内容里出现的图片地址（原图）：配图一张 + 正文内嵌图若干。
 *
 * 与界面里的 PostImage / InlineImages 一一对应，顺序也一致，
 * 所以「点哪张就打开哪张」与「左右滑」能对上。
 */
private fun imagesOf(post: PostDto, cdnBase: String?): List<String> = buildList {
    NmbApi.imageUrl(cdnBase, post.img, post.ext, thumb = false)?.takeIf { it.isNotBlank() }
        ?.let { add(it) }
    parsePostContent(post.content).inlineImages.forEach { url ->
        if (url.isNotBlank()) add(url)
    }
}

@Composable
private fun HintRow(text: String) {
    Box(
        Modifier.fillMaxWidth().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 顶栏「只看 PO」双态图标按钮（下一版本 #1）。
 *
 * 只替换单栏顶栏原来的「刷新」位置：
 *  - 图标来自已确认的两份 SVG 转成的 VectorDrawable（常态空心 / 选中实心镂空）；
 *  - 尺寸与触控区与其他顶栏 IconButton 一致（48dp，图标 24dp）；
 *  - 未选中 onSurfaceVariant、选中 primary；按下走 IconButton 标准涟漪，聚焦时加 2dp primary 焦点环；
 *  - 读屏固定念「只看 PO」，并用 stateDescription 报告「已选中 / 未选中」。
 *  - 普通加载时**不禁用**它（加载不是禁用态）；它也不响应 RTL 翻转（drawable autoMirrored=false）。
 */
@Composable
private fun OnlyPoIconButton(
    onlyPo: Boolean,
    onToggle: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    IconButton(
        onClick = onToggle,
        interactionSource = interactionSource,
        modifier = Modifier
            .then(if (focused) Modifier.border(2.dp, colors.primary, CircleShape) else Modifier)
            .semantics {
                contentDescription = "只看 PO"
                stateDescription = if (onlyPo) "已选中" else "未选中"
            },
    ) {
        Icon(
            painter = painterResource(
                if (onlyPo) R.drawable.ic_only_po_on else R.drawable.ic_only_po_off,
            ),
            contentDescription = null,
            tint = if (onlyPo) colors.primary else colors.onSurfaceVariant,
        )
    }
}

/**
 * 单栏串详情第二栏（下一版本 #1）：计数 + 页码入口 + 载入上一页合成一条紧凑栏。
 *
 * 布局由 [planCompactReplyBar] 依据**实测文字宽度**决定档位；本 Composable 只负责画：
 *  - 第二栏 12sp（`labelMedium`，应用字号已由 Typography 缩放，系统字体倍率再由 sp 自动放大）；
 *  - 外层 `heightIn(min = 48.dp)`：可点区至少 48dp 高，字号大时自然长高，不写死高度；
 *  - 左右各 8dp；页码底衬圆角 8dp、横向 8dp / 纵向 5dp（常规约 22dp 高）；
 *  - 只有计数时仍右对齐、不显示 1 / 1；整行高度不缩水到 48dp 以下。
 *
 * 读屏口径：缩短后的计数 / 加载文案 / 极端退让都保留完整计数；页码入口报
 * 「第 X 页，共 Y 页，点按打开跳页」；上一页入口始终报「载入第 N 页」。
 */
@OptIn(ExperimentalTextApi::class)
@Composable
private fun CompactReplyBar(
    currentPage: Int,
    startPage: Int,
    totalPages: Int,
    loadedCount: Int,
    totalCount: Int,
    loading: Boolean,
    onLoadEarlier: () -> Unit,
    onJump: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val baseStyle = MaterialTheme.typography.labelMedium
    val actionStyle = remember(baseStyle) { baseStyle.copy(fontWeight = FontWeight.SemiBold) }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val hasEarlier = startPage > 1
    val hasPage = totalPages > 1
    // 应用字号已经烘进 style.fontSize；系统字体倍率在 density.fontScale 里，两者相乘才是实际字号。
    val effectiveFontScale = baseStyle.fontSize.value * density.fontScale / 12f

    val widths = remember(
        textMeasurer, baseStyle, actionStyle, density,
        currentPage, startPage, totalPages, loadedCount, totalCount,
    ) {
        fun textWidth(text: String, style: TextStyle): Float =
            textMeasurer.measure(
                text = AnnotatedString(text),
                style = style,
                maxLines = 1,
                softWrap = false,
            ).size.width.toFloat() / density.density

        CompactReplyBarWidths(
            earlierFull = textWidth(
                compactEarlierText(startPage, CompactEarlierDisplay.FULL),
                actionStyle,
            ),
            earlierShort = textWidth(
                compactEarlierText(startPage, CompactEarlierDisplay.SHORT),
                actionStyle,
            ),
            pageFull = textWidth(
                compactPageText(currentPage, totalPages, CompactPageDisplay.FULL),
                actionStyle,
            ),
            pageShort = textWidth(
                compactPageText(currentPage, totalPages, CompactPageDisplay.SHORT),
                actionStyle,
            ),
            pageCurrent = textWidth(
                compactPageText(currentPage, totalPages, CompactPageDisplay.CURRENT),
                actionStyle,
            ),
            countFull = textWidth(
                compactFullCountText(loadedCount, totalCount),
                baseStyle,
            ),
            countShort = textWidth(
                compactCountText(loadedCount, totalCount, CompactCountDisplay.SHORT),
                baseStyle,
            ),
            loadingText = textWidth(COMPACT_LOADING_TEXT, baseStyle),
        )
    }

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .background(colors.surface),
    ) {
        val plan = remember(maxWidth, widths, hasEarlier, hasPage, loading, effectiveFontScale) {
            planCompactReplyBar(
                availableWidthDp = maxWidth.value,
                widths = widths,
                hasEarlier = hasEarlier,
                hasPage = hasPage,
                loading = loading,
                effectiveFontScale = effectiveFontScale,
            )
        }
        val fullCount = compactFullCountText(loadedCount, totalCount)
        val pageDescription = compactPageContentDescription(
            currentPage = currentPage,
            totalPages = totalPages,
            fullCountText = fullCount,
            includeCount = plan.count == CompactCountDisplay.HIDDEN,
            loading = loading,
        )

        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = CompactReplyBarMetrics.SIDE_PADDING_DP.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (plan.earlier) {
                CompactEarlierDisplay.FULL, CompactEarlierDisplay.SHORT -> {
                    CompactEarlierTextButton(
                        text = compactEarlierText(startPage, plan.earlier),
                        description = compactEarlierDescription(startPage),
                        enabled = !loading,
                        onClick = onLoadEarlier,
                        style = actionStyle,
                    )
                    if (plan.page != CompactPageDisplay.NONE) {
                        Spacer(Modifier.width(CompactReplyBarMetrics.GROUP_GAP_DP.dp))
                    }
                }

                CompactEarlierDisplay.ICON -> {
                    // 极端退让：向上箭头仍是 48dp IconButton，读屏报完整的「载入第 N 页」。
                    IconButton(onClick = onLoadEarlier, enabled = !loading) {
                        Icon(
                            Icons.Rounded.ArrowUpward,
                            contentDescription = compactEarlierDescription(startPage),
                            tint = if (loading) LocalAppColors.current.disabledInk else colors.primary,
                        )
                    }
                    if (plan.page != CompactPageDisplay.NONE) {
                        Spacer(Modifier.width(CompactReplyBarMetrics.GROUP_GAP_DP.dp))
                    }
                }

                CompactEarlierDisplay.NONE -> Unit
            }

            if (plan.page != CompactPageDisplay.NONE) {
                CompactPagePill(
                    text = compactPageText(currentPage, totalPages, plan.page),
                    description = pageDescription,
                    onClick = onJump,
                    style = actionStyle,
                )
            }

            // 右对齐计数：只有计数时也靠右、按内容收紧；空间不足时由 planner 先行缩短。
            Spacer(Modifier.weight(1f))

            when {
                plan.count == CompactCountDisplay.HIDDEN -> Unit
                // 多页串加载中：右侧用「正在载入…」替代计数（见已确认视觉的「载入中」样例）；
                // 单页串「只显示已载入 X / X 条回应」，加载时也保留计数，不凭空换文案。
                loading && hasPage -> Text(
                    text = COMPACT_LOADING_TEXT,
                    style = baseStyle,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.semantics {
                        contentDescription = compactLoadingDescription(fullCount)
                    },
                )

                else -> Text(
                    text = compactCountText(loadedCount, totalCount, plan.count),
                    style = baseStyle,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (plan.count == CompactCountDisplay.FULL) {
                        Modifier
                    } else {
                        // 视觉缩短，读屏仍报完整计数。
                        Modifier.semantics { contentDescription = fullCount }
                    },
                )
            }
        }
    }
}

/** 第二栏「载入第 N 页 / 上一页」文字按钮：整块 48dp 高，文字横向 6dp 留白，视觉无额外底衬。 */
@Composable
private fun CompactEarlierTextButton(
    text: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    style: TextStyle,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = CompactReplyBarMetrics.EARLIER_HORIZONTAL_PADDING_DP.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = style,
            color = if (enabled) colors.primary else colors.onSurface.copy(alpha = 0.38f),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * 第二栏的页码入口：primaryContainer 底衬 + onPrimaryContainer 文字，点开现有跳页对话框。
 * 外层 48dp 高的可点区（不重叠），底衬视觉约 22dp 高，大字号时自然长高。
 */
@Composable
private fun CompactPagePill(
    text: String,
    description: String,
    onClick: () -> Unit,
    style: TextStyle,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .background(colors.primaryContainer, shape)
                .padding(horizontal = CompactReplyBarMetrics.PAGE_HORIZONTAL_PADDING_DP.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = style,
                color = colors.onPrimaryContainer,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
