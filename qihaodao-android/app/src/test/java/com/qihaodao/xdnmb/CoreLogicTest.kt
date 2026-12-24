package com.qihaodao.xdnmb

import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.qihaodao.xdnmb.data.model.BlockedBoard
import com.qihaodao.xdnmb.data.model.CookieProfile
import com.qihaodao.xdnmb.data.model.PostDto
import com.qihaodao.xdnmb.data.model.ForumBoard
import com.qihaodao.xdnmb.data.model.ForumGroup
import com.qihaodao.xdnmb.data.model.SubGroup
import com.qihaodao.xdnmb.data.model.isByThreadOwner
import com.qihaodao.xdnmb.data.model.ThreadDto
import com.qihaodao.xdnmb.data.model.headlineTitle
import com.qihaodao.xdnmb.data.model.realTitle
import com.qihaodao.xdnmb.data.model.realTitleOrNull
import com.qihaodao.xdnmb.data.net.BackupProbeGate
import com.qihaodao.xdnmb.data.net.NmbApi
import com.qihaodao.xdnmb.data.net.fillKnownReplyCounts
import com.qihaodao.xdnmb.data.net.mergeFeedRefresh
import com.qihaodao.xdnmb.data.net.mergeThreadPage
import com.qihaodao.xdnmb.data.net.PageAction
import com.qihaodao.xdnmb.data.net.PageTracker
import com.qihaodao.xdnmb.data.net.PageVerdict
import com.qihaodao.xdnmb.data.net.pageVerdict
import com.qihaodao.xdnmb.data.store.BackupStore
import com.qihaodao.xdnmb.data.store.BlockStore
import com.qihaodao.xdnmb.data.store.PANE_SPLIT_MAX
import com.qihaodao.xdnmb.data.store.PANE_SPLIT_MIN
import com.qihaodao.xdnmb.data.store.clampPaneSplit
import com.qihaodao.xdnmb.data.store.CookieStore
import com.qihaodao.xdnmb.data.store.HistoryStore
import com.qihaodao.xdnmb.data.store.NewThreadDraft
import com.qihaodao.xdnmb.data.store.ReplyDraftStore
import com.qihaodao.xdnmb.data.store.ReplySendPayload
import com.qihaodao.xdnmb.data.store.ReplySendStore
import com.qihaodao.xdnmb.data.store.SettingsStore
import com.qihaodao.xdnmb.data.store.StoreFiles
import com.qihaodao.xdnmb.data.store.SubGroupStore
import com.qihaodao.xdnmb.data.store.ThemePalette
import com.qihaodao.xdnmb.data.store.DEFAULT_GROUP_NAME
import com.qihaodao.xdnmb.data.store.DEFAULT_ORDER_KEY
import com.qihaodao.xdnmb.data.store.GroupOrderState
import com.qihaodao.xdnmb.data.store.filterGroups
import com.qihaodao.xdnmb.data.store.groupNameMatches
import com.qihaodao.xdnmb.data.store.moveGroupStep
import com.qihaodao.xdnmb.data.store.moveGroupTo
import com.qihaodao.xdnmb.data.store.reconcileGroupOrder
import com.qihaodao.xdnmb.data.store.removeGroupFromOrder
import com.qihaodao.xdnmb.data.store.splitUnifiedGroupOrder
import com.qihaodao.xdnmb.data.store.unifiedGroupOrder
import com.qihaodao.xdnmb.data.store.mergeCookies
import com.qihaodao.xdnmb.data.store.sameCookie
import com.qihaodao.xdnmb.ui.common.displayTime
import com.qihaodao.xdnmb.ui.common.REPLY_EXIT_BODY
import com.qihaodao.xdnmb.ui.common.REPLY_EXIT_CONTINUE
import com.qihaodao.xdnmb.ui.common.REPLY_EXIT_COPY
import com.qihaodao.xdnmb.ui.common.REPLY_EXIT_DISCARD
import com.qihaodao.xdnmb.ui.common.REPLY_EXIT_KEEP
import com.qihaodao.xdnmb.ui.common.REPLY_EXIT_TITLE
import com.qihaodao.xdnmb.ui.common.COOKIE_CHOICE_GONE_HINT
import com.qihaodao.xdnmb.ui.common.COOKIE_NOT_CONFIGURED_HINT
import com.qihaodao.xdnmb.ui.common.ReplyDraftTextState
import com.qihaodao.xdnmb.ui.common.ReplyExitAction
import com.qihaodao.xdnmb.ui.common.SendCookieDecision
import com.qihaodao.xdnmb.ui.common.SendCookiePlan
import com.qihaodao.xdnmb.ui.common.SendCookieSession
import com.qihaodao.xdnmb.ui.common.SendCookieSnapshot
import com.qihaodao.xdnmb.ui.common.afterBodyChange
import com.qihaodao.xdnmb.ui.common.defaultSendCookieId
import com.qihaodao.xdnmb.ui.common.isLongPressOnNo
import com.qihaodao.xdnmb.ui.common.planSendCookie
import com.qihaodao.xdnmb.ui.common.quoteWithUndo
import com.qihaodao.xdnmb.ui.common.replyExitNeedsConfirm
import com.qihaodao.xdnmb.ui.common.replyExitResult
import com.qihaodao.xdnmb.ui.common.resolveChosenCookie
import com.qihaodao.xdnmb.ui.common.restoreIfStillValid
import com.qihaodao.xdnmb.ui.common.shouldAskSendCookie
import com.qihaodao.xdnmb.ui.common.stillValid
import com.qihaodao.xdnmb.ui.common.localNowText
import com.qihaodao.xdnmb.ui.common.Report
import com.qihaodao.xdnmb.ui.common.UpdateWatch
import com.qihaodao.xdnmb.ui.common.UpdateAnnouncement
import com.qihaodao.xdnmb.ui.common.UpdateCenter
import com.qihaodao.xdnmb.ui.common.UpdateInstall
import com.qihaodao.xdnmb.ui.common.UpdateNotifiedVersion
import com.qihaodao.xdnmb.ui.common.UpdatePromptKind
import com.qihaodao.xdnmb.ui.common.UpdateRelease
import com.qihaodao.xdnmb.ui.common.UpdateReleaseSource
import com.qihaodao.xdnmb.ui.common.PendingUpdateInstall
import com.qihaodao.xdnmb.ui.common.VersionMarker
import com.qihaodao.xdnmb.ui.common.syncedInlineCookieId
import com.qihaodao.xdnmb.ui.common.effectiveInlineCookieId
import com.qihaodao.xdnmb.data.net.isAllowedUpdateHost
import com.qihaodao.xdnmb.data.store.withAutoFilledName
import com.qihaodao.xdnmb.ui.content.LinkAction
import com.qihaodao.xdnmb.ui.content.parsePostContent
import com.qihaodao.xdnmb.ui.screens.GROUP_ALL
import com.qihaodao.xdnmb.ui.screens.GROUP_DEFAULT
import com.qihaodao.xdnmb.ui.screens.GROUP_MUTED
import com.qihaodao.xdnmb.ui.screens.groupFilterAlive
import com.qihaodao.xdnmb.ui.theme.M3Role
import com.qihaodao.xdnmb.ui.theme.paletteTokens
import com.qihaodao.xdnmb.ui.theme.toAppColors
import com.qihaodao.xdnmb.ui.theme.toColorScheme
import com.qihaodao.xdnmb.ui.vm.ReplyCountGate
import com.qihaodao.xdnmb.ui.vm.threadTotalPages
import com.qihaodao.xdnmb.ui.components.ImageFit
import com.qihaodao.xdnmb.ui.components.ImageZoomMath
import com.qihaodao.xdnmb.ui.components.COMPACT_LOADING_TEXT
import com.qihaodao.xdnmb.ui.components.CompactCountDisplay
import com.qihaodao.xdnmb.ui.components.CompactEarlierDisplay
import com.qihaodao.xdnmb.ui.components.CompactPageDisplay
import com.qihaodao.xdnmb.ui.components.CompactReplyBarMetrics
import com.qihaodao.xdnmb.ui.components.CompactReplyBarPlan
import com.qihaodao.xdnmb.ui.components.CompactReplyBarWidths
import com.qihaodao.xdnmb.ui.components.compactCountText
import com.qihaodao.xdnmb.ui.components.compactEarlierDescription
import com.qihaodao.xdnmb.ui.components.compactEarlierText
import com.qihaodao.xdnmb.ui.components.compactFullCountText
import com.qihaodao.xdnmb.ui.components.compactLoadingDescription
import com.qihaodao.xdnmb.ui.components.compactPageContentDescription
import com.qihaodao.xdnmb.ui.components.compactPageText
import com.qihaodao.xdnmb.ui.components.compactReplyBarContentWidth
import com.qihaodao.xdnmb.ui.components.planCompactReplyBar
import com.qihaodao.xdnmb.ui.vm.isCancellationLike
import com.qihaodao.xdnmb.ui.common.threadShareText
import com.qihaodao.xdnmb.ui.common.threadShareUrl
import com.qihaodao.xdnmb.ui.common.postShareUrl
import com.qihaodao.xdnmb.ui.common.compressionLadder
import com.qihaodao.xdnmb.ui.common.formatSize
import com.qihaodao.xdnmb.ui.common.isAnimatedImage
import com.qihaodao.xdnmb.ui.common.needsCompression
import com.qihaodao.xdnmb.data.net.ImagePayload
import com.qihaodao.xdnmb.ui.common.COMPRESS_TARGET_BYTES
import com.qihaodao.xdnmb.ui.common.GuideHintState
import com.qihaodao.xdnmb.ui.common.GuideHints
import com.qihaodao.xdnmb.ui.common.GuideSection
import com.qihaodao.xdnmb.ui.common.GuideTopic
import com.qihaodao.xdnmb.ui.common.CompressionOutcome
import com.qihaodao.xdnmb.ui.common.ConvertedPngOutcome
import com.qihaodao.xdnmb.ui.common.ExifTransform
import com.qihaodao.xdnmb.ui.common.ImageConvertedStep
import com.qihaodao.xdnmb.ui.common.ImageFormat
import com.qihaodao.xdnmb.ui.common.ImageImportGate
import com.qihaodao.xdnmb.ui.common.ImageKind
import com.qihaodao.xdnmb.ui.common.ImageOriginalStep
import com.qihaodao.xdnmb.ui.common.ImagePickStep
import com.qihaodao.xdnmb.ui.common.UPLOAD_LIMIT_BYTES
import com.qihaodao.xdnmb.ui.common.compressionOutcome
import com.qihaodao.xdnmb.ui.common.convertToPng
import com.qihaodao.xdnmb.ui.common.convertedPngName
import com.qihaodao.xdnmb.ui.common.convertedPngOutcome
import com.qihaodao.xdnmb.ui.common.exifOrientedSize
import com.qihaodao.xdnmb.ui.common.exifTransformFor
import com.qihaodao.xdnmb.ui.common.imageKind
import com.qihaodao.xdnmb.ui.common.imagePayloadForBytes
import com.qihaodao.xdnmb.ui.common.isValidPngPayload
import com.qihaodao.xdnmb.ui.common.nextAfterConvertPng
import com.qihaodao.xdnmb.ui.common.nextAfterKeepOriginal
import com.qihaodao.xdnmb.ui.common.nextAfterPick
import com.qihaodao.xdnmb.ui.common.replaceExtension
import com.qihaodao.xdnmb.ui.common.sniffFormat
import com.qihaodao.xdnmb.ui.common.sniffImageFormat
import com.qihaodao.xdnmb.ui.AppNavState
import com.qihaodao.xdnmb.ui.AppTab
import com.qihaodao.xdnmb.ui.BackAction
import com.qihaodao.xdnmb.ui.FeedListAnchor
import com.qihaodao.xdnmb.ui.FeedRestoreKind
import com.qihaodao.xdnmb.ui.FeedScrollTarget
import com.qihaodao.xdnmb.ui.LibraryDataState
import com.qihaodao.xdnmb.ui.LibraryTab
import com.qihaodao.xdnmb.ui.LibraryViewState
import com.qihaodao.xdnmb.ui.PostsTab
import com.qihaodao.xdnmb.ui.Route
import com.qihaodao.xdnmb.ui.captureFeedAnchor
import com.qihaodao.xdnmb.ui.decideBackAction
import com.qihaodao.xdnmb.ui.effectiveGroupFilter
import com.qihaodao.xdnmb.ui.feedLazyIndex
import com.qihaodao.xdnmb.ui.feedRestoreTarget
import com.qihaodao.xdnmb.ui.planFeedRestore
import com.qihaodao.xdnmb.ui.settleGroupFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 纯逻辑测试：不依赖网络与设备。 */
class CoreLogicTest {

    // ---------------------------------------------------------------- 无限下滑的到底判断

    @Test
    fun `返回空页判定为到底`() {
        val seen = mutableSetOf<Long>()
        val result = mergeThreadPage(seen, emptyList())
        assertTrue(result.endReached)
        assertTrue(result.fresh.isEmpty())
    }

    @Test
    fun `整页都是重复内容判定为到底`() {
        // 站点会把超范围页码夹回最后一页，于是拿到的全是见过的串
        val seen = mutableSetOf(1L, 2L, 3L)
        val page = listOf(thread(1), thread(2), thread(3))
        val result = mergeThreadPage(seen, page)
        assertTrue("重复页必须判定到底，否则会无限重复追加", result.endReached)
        assertTrue(result.fresh.isEmpty())
    }

    @Test
    fun `正常页只追加没见过的串并继续`() {
        val seen = mutableSetOf(1L, 2L)
        val page = listOf(thread(2), thread(3), thread(4))
        val result = mergeThreadPage(seen, page)
        assertFalse(result.endReached)
        assertEquals(listOf(3L, 4L), result.fresh.map { it.id })
        assertTrue(seen.containsAll(listOf(1L, 2L, 3L, 4L)))
    }

    @Test
    fun `整页被屏蔽规则滤空不算到底`() {
        // 服务端给了 19 条，全被「屏蔽此串 / 屏蔽此饼干 / 屏蔽来源版块」滤掉。
        // 送进合并函数的是空列表，但这不是站点没有内容，必须继续往后翻（1.3.3c）
        assertEquals(PageVerdict.Skipped, pageVerdict(rawCount = 19, shownCount = 0, freshCount = 0))
        // 对照：服务端真的返回 0 条才是到底
        assertEquals(PageVerdict.End, pageVerdict(rawCount = 0, shownCount = 0, freshCount = 0))
        // 有内容、也有没见过的
        assertEquals(PageVerdict.Fresh, pageVerdict(rawCount = 19, shownCount = 19, freshCount = 19))
        // 有内容、但全是见过的（页码被夹回最后一页）
        assertEquals(PageVerdict.Duplicate, pageVerdict(rawCount = 19, shownCount = 19, freshCount = 0))
    }


    // ---------------------------------------------------------------- 双栏比例（1.3.4h）

    @Test
    fun `双栏比例夹在上下限之间`() {
        // 拖过头会把一侧压没：列表只剩标题，或详情读不了
        assertEquals(PANE_SPLIT_MIN, clampPaneSplit(0.05f), 0.0001f)
        assertEquals(PANE_SPLIT_MAX, clampPaneSplit(0.99f), 0.0001f)
        assertEquals(0.5f, clampPaneSplit(0.5f), 0.0001f)
    }

    @Test
    fun `双栏比例默认值在合法区间内`() {
        assertTrue(0.42f >= PANE_SPLIT_MIN && 0.42f <= PANE_SPLIT_MAX)
    }
    // ---------------------------------------------------------------- 分页推进（两处 VM 共用）

    @Test
    fun `连续两页重复才认定到底`() {
        // 1.3.3b 的缺陷：一页重复就收手，页码被新串顶偏时用户会突然翻不动
        val tracker = PageTracker()
        assertEquals(PageAction.Skip, tracker.decide(PageVerdict.Duplicate))
        assertEquals(PageAction.End, tracker.decide(PageVerdict.Duplicate))
    }

    @Test
    fun `重复页之间夹一页新内容，计数回到零`() {
        val tracker = PageTracker()
        assertEquals(PageAction.Skip, tracker.decide(PageVerdict.Duplicate))
        assertEquals(PageAction.Append, tracker.decide(PageVerdict.Fresh))
        assertEquals(0, tracker.streak)
        // 清零之后要重新攒满两页才收手
        assertEquals(PageAction.Skip, tracker.decide(PageVerdict.Duplicate))
    }

    @Test
    fun `被屏蔽规则滤空的页不推进重复计数`() {
        // Skipped 是「用户自己不想看」，不是页码偏移：既不清零也不计数
        val tracker = PageTracker()
        assertEquals(PageAction.Skip, tracker.decide(PageVerdict.Duplicate))
        assertEquals(PageAction.Skip, tracker.decide(PageVerdict.Skipped))
        assertEquals(1, tracker.streak)
        assertEquals(PageAction.End, tracker.decide(PageVerdict.Duplicate))
    }

    @Test
    fun `服务端返回空页立刻到底`() {
        val tracker = PageTracker()
        assertEquals(PageAction.End, tracker.decide(PageVerdict.End))
        // 到底之后再看一页也不会变回「继续」
        assertEquals(PageAction.End, tracker.decide(PageVerdict.End))
    }

    @Test
    fun `reset 之后重新开始计数`() {
        val tracker = PageTracker()
        tracker.decide(PageVerdict.Duplicate)
        tracker.reset()
        assertEquals(0, tracker.streak)
        assertEquals(PageAction.Skip, tracker.decide(PageVerdict.Duplicate))
    }

    @Test
    fun `订阅页与版块页走同一套判定`() {
        // 订阅接口不做本地过滤，传 size/size 即等价于版块页的 raw/shown；
        // 两处 VM 现在都调 PageTracker，这里锁定换算关系别再漂移（1.3.4h）
        assertEquals(PageVerdict.End, pageVerdict(rawCount = 0, shownCount = 0, freshCount = 0))
        assertEquals(PageVerdict.Duplicate, pageVerdict(rawCount = 20, shownCount = 20, freshCount = 0))
        assertEquals(PageVerdict.Fresh, pageVerdict(rawCount = 20, shownCount = 20, freshCount = 3))
        val tracker = PageTracker()
        assertEquals(PageAction.Append, tracker.decide(pageVerdict(20, 20, 3)))
        assertEquals(PageAction.Skip, tracker.decide(pageVerdict(20, 20, 0)))
    }

    // ---------------------------------------------------------------- 订阅刷新的增量合并

    @Test
    fun `订阅刷新只增不减，已翻出的多页不会被第 1 页冲掉`() {
        // 2026-09-28 实测过的缺陷：冷启动时启动刷新拿到的基准是空列表，
        // 于是把已加载 3 页的缓存当成「首次加载」改写成只有第 1 页。
        val cached = (1L..60L).map { thread(it) }
        val page1 = (1L..20L).map { thread(it) }
        val seen = mutableSetOf<Long>().apply { cached.forEach { add(it.id) } }

        val result = mergeFeedRefresh(seen, page1, cached)

        assertEquals("一条都不能少", 60, result.merged.size)
        assertEquals("页序必须原样保留", (1L..60L).toList(), result.merged.map { it.id })
        assertTrue("第 1 页全是已有串，没有新串可报", result.fresh.isEmpty())
        assertEquals(60, seen.size)
    }

    @Test
    fun `订阅刷新把新串插到最前并原位更新已有串`() {
        val cached = listOf(thread(5), thread(6))
        val seen = mutableSetOf(5L, 6L)
        val page = listOf(thread(9, "新串"), thread(6, "改过标题的串"))

        val result = mergeFeedRefresh(seen, page, cached)

        // 新串进队首；已有串不动位置（原位换成服务端新数据），所以是 9、5、6 而不是 9、6、5
        assertEquals(listOf(9L, 5L, 6L), result.merged.map { it.id })
        assertEquals("已有的串要换成服务端新数据", "改过标题的串", result.merged[2].title)
        assertEquals(listOf(9L), result.fresh.map { it.id })
    }

    @Test
    fun `列表为空时按页原样载入`() {
        val seen = mutableSetOf<Long>()
        val page = listOf(thread(1), thread(2))

        val result = mergeFeedRefresh(seen, page, emptyList())

        assertEquals(listOf(1L, 2L), result.merged.map { it.id })
        assertEquals(listOf(1L, 2L), result.fresh.map { it.id })
        assertEquals(mutableSetOf(1L, 2L), seen)
    }

    @Test
    fun `服务端返回空页时本地内容照样保留`() {
        val cached = (1L..25L).map { thread(it) }
        val seen = mutableSetOf<Long>().apply { cached.forEach { add(it.id) } }

        val result = mergeFeedRefresh(seen, emptyList(), cached)

        assertEquals(25, result.merged.size)
        assertTrue(result.fresh.isEmpty())
    }

    // ---------------------------------------------------------------- 饼干编码

    @Test
    fun `已是百分号编码的饼干必须原样保留`() {
        // 公开仓库里只用明显虚构的等长占位数据（%D0、%D1… 循环）；不是任何真实饼干。
        val encoded = "%D0%D1%D2t%D3%D4i%D5%D6%D7%D8%D9%DA%DBZ%DC%DD%DE%DF%D0%D1%D2%D3R"
        assertEquals(encoded, CookieStore.normalizeCaptured(encoded))
    }

    @Test
    fun `裸二进制饼干会被转成百分号编码`() {
        val raw = "\u00D0\u0002\u00D1t"
        val result = CookieStore.normalizeCaptured(raw)
        assertEquals("%D0%02%D1t", result)
    }

    @Test
    fun `从完整 Cookie 头里取出 userhash`() {
        val header = "PHPSESSID=abc123; userhash=%D0%D1%D2; other=1"
        assertEquals("%D0%D1%D2", CookieStore.extractUserHash(header))
    }

    @Test
    fun `没有 userhash 时返回 null`() {
        assertNull(CookieStore.extractUserHash("PHPSESSID=abc123"))
    }

    @Test
    fun `包裹的引号会被去掉`() {
        assertEquals("abc123", CookieStore.normalizeCaptured("\"abc123\""))
    }

    // ---------------------------------------------------------------- 地址组装

    @Test
    fun `nmbxd 域名用大写 Api 而备用域名用小写 api`() {
        assertEquals("Api", NmbApi.apiSegment("https://www.nmbxd1.com/"))
        assertEquals("api", NmbApi.apiSegment("https://api.nmb.best/"))
    }

    @Test
    fun `base 地址会被规范化并去掉多余的 Api 后缀`() {
        assertEquals("https://www.nmbxd1.com/", NmbApi.normalizeBase("https://www.nmbxd1.com/Api"))
        assertEquals("https://api.nmb.best/", NmbApi.normalizeBase("https://api.nmb.best/ "))
    }

    @Test
    fun `发帖地址必须挂在站点根路径而不是 Api 之下`() {
        // 曾经的 bug：拼成 /Api/Home/Forum/doPostThread.html，服务端回「非法操作:Home」，
        // 导致发帖与回复全部失败。
        val url = NmbApi.buildPostUrl(
            "https://www.nmbxd1.com/",
            "Home/Forum/doPostThread.html",
        )
        assertEquals("https://www.nmbxd1.com/Home/Forum/doPostThread.html", url)
        assertTrue("发帖地址不应包含 Api 段", !url.contains("/Api/"))
    }

    @Test
    fun `发帖地址在备用域名上也不带 Api 段`() {
        val url = NmbApi.buildPostUrl("https://api.nmb.best/", "Home/Forum/doReplyThread.html")
        assertEquals("https://api.nmb.best/Home/Forum/doReplyThread.html", url)
    }

    @Test
    fun `图床地址按缩略图与原图分别组装`() {
        val full = NmbApi.imageUrl("https://image.nmb.best", "2022-01/abc", ".jpg", thumb = false)
        val thumb = NmbApi.imageUrl("https://image.nmb.best", "2022-01/abc", ".jpg", thumb = true)
        assertEquals("https://image.nmb.best/image/2022-01/abc.jpg", full)
        assertEquals("https://image.nmb.best/thumb/2022-01/abc.jpg", thumb)
    }

    @Test
    fun `相对链接会被补成绝对地址`() {
        assertEquals("https://www.nmbxd1.com/t/123", NmbApi.absolutize("/t/123"))
        assertEquals("https://example.com/a", NmbApi.absolutize("https://example.com/a"))
    }

    // ---------------------------------------------------------------- 正文解析

    @Test
    fun `正文解析能还原换行并识别引用`() {
        val html = "第一行<br />第二行<font color=\"#789922\">&gt;&gt;No.50000001</font>"
        val parsed = parsePostContent(html)
        assertTrue(parsed.text.text.contains("第一行"))
        assertTrue("br 标签必须变成换行", parsed.text.text.contains("\n"))
        val ref = parsed.clickables.firstOrNull {
            it.action is com.qihaodao.xdnmb.ui.content.LinkAction.Ref
        }
        assertNotNull(
            ">>No.xxxx 应当可点击；实际正文=[${parsed.text.text}] 可点区间=${parsed.clickables}",
            ref,
        )
        assertEquals(
            50000001L,
            (ref!!.action as com.qihaodao.xdnmb.ui.content.LinkAction.Ref).postId,
        )
    }

    @Test
    fun `正文里的换行不会被算成两行`() {
        // 站点把每个回车存成「<br /> + 一个源码换行」，两样都会被解析成 \n，
        // 于是段间距整体翻倍。1.3.3 起只认 <br>，紧贴它的源码换行丢掉。
        assertEquals("甲\n乙", parsePostContent("甲<br />\n乙").text.text)
        assertEquals("甲\n\n乙", parsePostContent("甲<br />\n<br />\n乙").text.text)
        assertEquals("甲\n乙", parsePostContent("甲<br/>乙").text.text)

        // 没有 <br> 的纯文本：源码里的 \n 是唯一的换行来源，一个都不能吃掉
        assertEquals("甲\n乙", parsePostContent("甲\n乙").text.text)
        assertEquals("甲\n\n乙", parsePostContent("甲\n\n乙").text.text)
    }

    @Test
    fun `正文解析能识别指向其它串的链接`() {
        val html = "看这个<a href=\"/t/64787448\">另一个串</a>"
        val parsed = parsePostContent(html)
        val link = parsed.clickables.firstOrNull {
            it.action is com.qihaodao.xdnmb.ui.content.LinkAction.OpenThread
        }
        assertNotNull(link)
        assertEquals(
            64787448L,
            (link!!.action as com.qihaodao.xdnmb.ui.content.LinkAction.OpenThread).tid,
        )
    }

    @Test
    fun `正文解析会抽出内嵌图片并补全地址`() {
        val html = "图：<img src=\"/Public/Upload/image/a.jpg\">"
        val parsed = parsePostContent(html)
        assertEquals(1, parsed.inlineImages.size)
        assertTrue(parsed.inlineImages.first().startsWith("https://"))
    }

    @Test
    fun `空正文不会抛异常`() {
        assertTrue(parsePostContent(null).isEmpty)
        assertTrue(parsePostContent("").isEmpty)
    }

    // ---------------------------------------------------------------- 防剧透黑条

    @Test
    fun `防剧透标记会被去掉并记成可展开区段`() {
        val parsed = parsePostContent("前面[h]剧透内容[/h]后面")
        assertEquals("前面剧透内容后面", parsed.text.text)
        assertFalse("标记本身不应留在正文里", parsed.text.text.contains("[h]"))
        assertEquals(1, parsed.hiddenRanges.size)
        val range = parsed.hiddenRanges.first()
        assertEquals("剧透内容", parsed.text.text.substring(range.first, range.last + 1))
    }

    @Test
    fun `没有收尾的防剧透标记一直隐藏到结尾`() {
        val parsed = parsePostContent("开头[h]剩下的都藏起来")
        assertEquals(1, parsed.hiddenRanges.size)
        assertTrue(parsed.text.text.endsWith("剩下的都藏起来"))
    }

    @Test
    fun `没有防剧透标记时不产生隐藏区段`() {
        assertTrue(parsePostContent("普通内容").hiddenRanges.isEmpty())
    }

    // ---------------------------------------------------------------- 颜文字与骰子

    @Test
    fun `颜文字清单有序且没有重复`() {
        // 1.3.4：清单换成 KaomojiCatalog.BUILT_IN，归一化之后不再有任何重复
        // （原来按站点原样收录，`(*´д`)` 与 `_(´ﾟДﾟ`ゝ∠)_` 各出现两次）
        val items = com.qihaodao.xdnmb.ui.content.KaomojiCatalog.BUILT_IN
        assertTrue("清单不应为空", items.size >= 140)
        assertTrue("不应出现空条目", items.none { it.text.isBlank() })
        val keys = items.map { it.key }
        assertEquals("归一化之后不应有重复条目", keys.size, keys.toSet().size)
    }

    @Test
    fun `颜文字的归一化会吃掉空白与全角括号`() {
        val n: (String) -> String = { com.qihaodao.xdnmb.ui.content.KaomojiCatalog.normalize(it) }
        // 站点清单里同一副颜文字有带空格与不带空格两种写法
        assertEquals(n("(´ρ`)"), n("( ´ρ`)"))
        assertEquals(n("(ﾟ∀ﾟ)"), n("（ﾟ∀ﾟ）"))
        assertEquals(n("( ﾟ∀ﾟ)"), n("(　ﾟ∀ﾟ)"))
        // 不同内容不能被归一成同一个键，否则收藏会串
        assertTrue(n("(´д`)") != n("(´∀`)"))
    }

    @Test
    fun `常用颜文字都在内置清单里`() {
        // 「常用」只存内容文本，靠归一化去清单里找；写错一个字就会静默少一条
        val catalog = com.qihaodao.xdnmb.ui.content.KaomojiCatalog
        val keys = catalog.BUILT_IN.map { it.key }.toSet()
        catalog.COMMON.forEach { raw ->
            assertTrue("常用条目「$raw」不在内置清单里", catalog.normalize(raw) in keys)
        }
    }

    @Test
    fun `收藏的颜文字排在最前且不会重复出现`() {
        val catalog = com.qihaodao.xdnmb.ui.content.KaomojiCatalog
        // 取一条本来排在很后面的（д 组末尾附近），收藏之后必须跑到第一位
        val target = catalog.BUILT_IN.last()
        val ordered = catalog.ordered(setOf(target.key), emptyList())
        assertEquals(target.key, ordered.first().key)
        assertEquals("收藏不应让条目出现两次", catalog.BUILT_IN.size, ordered.size)
        assertEquals(catalog.BUILT_IN.map { it.key }.toSet(), ordered.map { it.key }.toSet())
        // 没有收藏时，最前面是「常用」那 24 条，且顺序与 COMMON 一致
        val plain = catalog.ordered(emptySet(), emptyList())
        assertEquals(
            catalog.COMMON.map { catalog.normalize(it) },
            plain.take(catalog.COMMON.size).map { it.key },
        )
        // 常用条目不会在后面的分组里再出现一次
        assertEquals("常用不应让条目重复", catalog.BUILT_IN.size, plain.size)
    }

    @Test
    fun `自建颜文字排在常用之前`() {
        val catalog = com.qihaodao.xdnmb.ui.content.KaomojiCatalog
        val mine = com.qihaodao.xdnmb.ui.content.KaomojiItem("( 測試 顏文字 )", customId = "c1")
        val ordered = catalog.ordered(emptySet(), listOf(mine))
        assertEquals(0, ordered.indexOfFirst { it.customId == "c1" })
        assertEquals("自建的不应重复进清单", catalog.BUILT_IN.size + 1, ordered.size)
    }

    @Test
    fun `长颜文字用简称显示且插入的仍是原文`() {
        val catalog = com.qihaodao.xdnmb.ui.content.KaomojiCatalog
        val daixu = catalog.BUILT_IN.first { it.label == "大嘘" }
        assertEquals("大嘘", daixu.display)
        assertTrue("原文应是多行的", daixu.text.contains("\n"))
        // 没有简称的超长条目按字数截断，但不能截出行外的空白
        val long = catalog.BUILT_IN.first { it.label == null && it.text.length > catalog.MAX_DISPLAY }
        assertTrue(long.display.endsWith("…"))
        assertEquals(catalog.MAX_DISPLAY, long.display.length)
    }

    @Test
    fun `自建颜文字保留开头的空格与换行`() {
        val store = com.qihaodao.xdnmb.data.store.KaomojiStore
        // 用户 2026-10-28 给的「举高高」：整幅画以换行与全角空格开头，靠缩进对齐。
        // 1.3.4f 之前这里用的是 trim()，开头一削，整幅画就散架。
        val raw = "\n\u3000\u3000\u3000\u3000_∧＿∧_\u3000\n" +
            "\u3000\u3000\u3000\u3000((∀｀/ \u3000)\n" +
            "\u3000\u3000/⌒\u3000\u3000／\n"
        val tidy = store.tidy(raw)
        assertTrue("开头的换行不应被削掉", tidy.startsWith("\n"))
        assertTrue("开头的全角空格不应被削掉", tidy.contains("\n\u3000\u3000\u3000\u3000_∧＿∧_"))
        assertTrue("尾部空白应去掉", !tidy.endsWith("\n") && !tidy.endsWith("\u3000"))
        assertEquals("Windows 换行应统一成 \\n", "a\nb", store.tidy("a\r\nb"))
        assertTrue("内容上限要放得下整幅画", store.MAX_TEXT >= 2000)
    }

    @Test
    fun `多行颜文字取首个非空行做显示`() {
        val catalog = com.qihaodao.xdnmb.ui.content.KaomojiCatalog
        val art = "\u3000\u3000\u3000\u3000_∧＿∧_\n\u3000((∀｀/ \u3000)\n"
        assertEquals("首行只有空格时应跳过它", "_∧＿∧_", catalog.shortLabel(art))
        // 整幅都是空白时不能显示成一串看不见的空格
        assertEquals("…", catalog.shortLabel("\u3000\u3000\n\n"))
        // 插入用的仍是原文，显示改名不影响插入
        val item = com.qihaodao.xdnmb.ui.content.KaomojiItem(art, customId = "c9")
        assertEquals(art, item.text)
        assertEquals("_∧＿∧_", item.display)
    }

    @Test
    fun `骰子支持负数与 0`() {
        val text = com.qihaodao.xdnmb.ui.content.IslandText
        assertEquals("[-3,3]", text.roll(-3L, 3L))
        assertEquals("[0,9]", text.roll(0L, 9L))
        assertEquals("[-9,-1]", text.roll(-1L, -9L))
        // 输入框过滤要保住行首负号，否则负数根本输不进去
        assertEquals("-3", text.sanitizeRollInput("-3"))
        assertEquals("-", text.sanitizeRollInput("-"))
        assertEquals("3", text.sanitizeRollInput("a3b"))
        assertEquals("12", text.sanitizeRollInput("12"))
        // 负号只认行首：粘进来的 `1-2` 不该变成 `-12`
        assertEquals("12", text.sanitizeRollInput("1-2"))
    }

    @Test
    fun `订阅 ID 允许短串但不允许空`() {
        // 需求第 4 条：服务端对长度没有要求，`boen`(4 位)、`ATM`(3 位) 都能取到订阅
        assertEquals("boen", com.qihaodao.xdnmb.data.store.SettingsStore.sanitizeFeedId("boen"))
        assertEquals("ATM", com.qihaodao.xdnmb.data.store.SettingsStore.sanitizeFeedId(" ATM "))
        assertEquals("a", com.qihaodao.xdnmb.data.store.SettingsStore.sanitizeFeedId("{a}"))
        assertEquals(null, com.qihaodao.xdnmb.data.store.SettingsStore.sanitizeFeedId("   "))
        assertEquals(null, com.qihaodao.xdnmb.data.store.SettingsStore.sanitizeFeedId("有中文"))
        assertEquals(null, com.qihaodao.xdnmb.data.store.SettingsStore.sanitizeFeedId("x".repeat(65)))
    }

    @Test
    fun `默认骰子交给服务端投掷`() {
        // 服务端自己会摇号：正文写 [1,100]，返回 <b>75</b><small>[1,100]</small>
        assertEquals("[1,100]", com.qihaodao.xdnmb.ui.content.IslandText.DEFAULT_ROLL)
    }

    @Test
    fun `自定范围的骰子只插入范围标记`() {
        assertEquals("[3,9]", com.qihaodao.xdnmb.ui.content.IslandText.roll(3L, 9L))
        // 1.3.4b：不再对大小设限，用户实测服务端能接受更大的数
        assertEquals(
            "[-1000000000,100000000000]",
            com.qihaodao.xdnmb.ui.content.IslandText.roll(-1000000000L, 100000000000L),
        )
        assertEquals("999999999999999999", com.qihaodao.xdnmb.ui.content.IslandText
            .sanitizeRollInput("999999999999999999"))
    }

    @Test
    fun `骰子上下限相同时照写范围`() {
        assertEquals("[5,5]", com.qihaodao.xdnmb.ui.content.IslandText.roll(5, 5))
    }

    @Test
    fun `骰子上限小于下限时会自动纠正顺序`() {
        assertEquals("[3,9]", com.qihaodao.xdnmb.ui.content.IslandText.roll(9, 3))
    }

    @Test
    fun `服务端投掷的骰子结果能被解析成可读文本`() {
        // 真实返回形态：骰子语法探针 <b>75</b><small>[1,100]</small> 结束
        val parsed = parsePostContent("骰子探针 <b>75</b><small>[1,100]</small> 结束")
        assertEquals("骰子探针 75[1,100] 结束", parsed.text.text)
    }

    // ---------------------------------------------------------------- 标题占位

    @Test
    fun `站点的无标题占位会被当成没有标题`() {
        assertEquals(null, "无标题".realTitleOrNull())
        assertEquals(null, "".realTitleOrNull())
        assertEquals(null, "   ".realTitleOrNull())
        assertEquals(null, (null as String?).realTitleOrNull())
        assertEquals("真的标题", "真的标题".realTitleOrNull())
    }

    @Test
    fun `没有标题时列表用正文摘要而不是无标题`() {
        val thread = ThreadDto(id = 50000002, title = "无标题", content = "内容是这里")
        assertEquals(null, thread.realTitle)
        assertEquals("No.50000002", thread.headlineTitle())
    }

    // ---------------------------------------------------------------- 时间文案（第 4 条）

    @Test
    fun `本年的时间省掉年份`() {
        assertEquals(
            "09-27(日)00:11:27",
            displayTime("2026-09-27(日)00:11:27", currentYear = 2026),
        )
    }

    @Test
    fun `往年的时间仍然显示到年`() {
        assertEquals(
            "2025-02-23(日)16:32:47",
            displayTime("2025-02-23(日)16:32:47", currentYear = 2026),
        )
    }

    @Test
    fun `认不出的时间格式原样返回`() {
        assertEquals("3 小时前", displayTime("3 小时前", currentYear = 2026))
        assertEquals("", displayTime(null, currentYear = 2026))
        assertEquals("2099-01-01 00:00:01", displayTime("2099-01-01 00:00:01", currentYear = 2026))
    }

    // ---------------------------------------------------------------- 链接与裸串号（第 5、6 条）

    private fun actionsOf(html: String) = parsePostContent(html).clickables.map { it.action }

    @Test
    fun `站内串链接在应用内跳转`() {
        val actions = actionsOf("<a href=\"https://www.nmbxd1.com/t/69512524\">站内</a>")
        assertEquals(listOf(LinkAction.OpenThread(69512524L)), actions)
    }

    @Test
    fun `站内链接的另一个域名也认`() {
        val actions = actionsOf("<a href=\"https://www.nmbxd.com/t/69512524\">站内</a>")
        assertEquals(listOf(LinkAction.OpenThread(69512524L)), actions)
    }

    @Test
    fun `站外的串形链接不能被当成站内串`() {
        // 外站也有 /t/123 这种路径，只看路径就会把人关在应用里
        val actions = actionsOf("<a href=\"https://example.com/t/12345678\">外站</a>")
        assertEquals(listOf(LinkAction.OpenUrl("https://example.com/t/12345678")), actions)
    }

    @Test
    fun `站内非串页面交给浏览器`() {
        val actions = actionsOf("<a href=\"https://www.nmbxd1.com/Member\">用户系统</a>")
        assertEquals(listOf(LinkAction.OpenUrl("https://www.nmbxd1.com/Member")), actions)
    }

    @Test
    fun `普通外链交给浏览器`() {
        val actions = actionsOf("<a href=\"https://example.com/a\">外面</a>")
        assertEquals(listOf(LinkAction.OpenUrl("https://example.com/a")), actions)
    }

    @Test
    fun `裸着的长数字按帖号处理，去向交给界面判定`() {
        // 1.2.2a 起不再直接当成串号：号码也可能是一条回应，
        // 直接开串会撞上「该串不存在」。解析层只负责认出「这是一个号码」，
        // 由界面统一判定（ui/common/PostNo.kt 的 resolvePostNo）。
        val actions = actionsOf("看这个 69512524 很有意思")
        assertEquals(listOf(LinkAction.OpenPostNo(69512524L)), actions)
    }

    @Test
    fun `日期形态的长数字不当帖号`() {
        assertTrue(actionsOf("发布于 20260927 的记录").isEmpty())
        assertTrue(actionsOf("202609271230 这个时间戳").isEmpty())
        // 但 20123456 的月日部分不是合法日期，仍然当帖号
        assertEquals(listOf(LinkAction.OpenPostNo(20123456L)), actionsOf("串 20123456"))
    }

    @Test
    fun `与数字字母相连的长数字不当串号`() {
        assertTrue(actionsOf("编号 a12345678b 不是串号").isEmpty())
        assertTrue(actionsOf("1234567890123 太长了").isEmpty())
    }

    @Test
    fun `短数字不当串号`() {
        assertTrue(actionsOf("回应 123456 条").isEmpty())
    }

    @Test
    fun `已被引用占住的长数字不会重复标记`() {
        val actions = actionsOf("&gt;&gt;No.69512524")
        assertEquals(listOf(LinkAction.Ref(69512524L)), actions)
    }

    @Test
    fun `正文里裸着的站内网址会被识别并应用内跳转`() {
        // 站点不会把用户写的网址包成 <a>，接口里就是一段纯文本
        // （沙盒串里的探针 https://www.nmbxd.com/t/69512524 就是这种）
        val actions = actionsOf("看 https://www.nmbxd.com/t/69512524 这条")
        assertEquals(listOf(LinkAction.OpenThread(69512524L)), actions)
    }

    @Test
    fun `正文里裸着的外站网址交给浏览器`() {
        val actions = actionsOf("看 https://example.com/a 这个")
        assertEquals(listOf(LinkAction.OpenUrl("https://example.com/a")), actions)
    }

    @Test
    fun `裸域名会补上协议`() {
        val actions = actionsOf("去 baidu.com 看看")
        assertEquals(listOf(LinkAction.OpenUrl("https://baidu.com")), actions)
    }

    @Test
    fun `网址后面的中文与句号不会被吞进链接`() {
        val actions = actionsOf("见 https://example.com/a。还有别的")
        assertEquals(listOf(LinkAction.OpenUrl("https://example.com/a")), actions)
    }

    @Test
    fun `网址里的长数字跟着整条网址一起点而不是只点数字`() {
        val actions = actionsOf("https://example.com/t/69512524")
        assertEquals(listOf(LinkAction.OpenUrl("https://example.com/t/69512524")), actions)
    }

    @Test
    fun `邮箱不会被当成链接`() {
        assertTrue(actionsOf("联系 a@baidu.com 即可").isEmpty())
    }

    @Test
    fun `版本号这类小数不会被当成域名`() {
        assertTrue(actionsOf("升级到 1.5 版本").isEmpty())
    }

    // ---------------------------------------------------------------- 屏蔽名单的作用域（第 1 条）

    @Test
    fun `没有单独设置的时间线继承默认名单`() {
        val scopes = mapOf(
            BlockStore.DEFAULT_SCOPE to listOf(BlockedBoard(4L, "综合版1")),
        )
        assertEquals(1, BlockStore.effectiveBoards(scopes, 2L).size)
        assertFalse(BlockStore.hasOwnScope(scopes, 2L))
    }

    @Test
    fun `单独设置过的时间线只认自己的名单`() {
        val scopes = mapOf(
            BlockStore.DEFAULT_SCOPE to listOf(BlockedBoard(4L, "综合版1")),
            "2" to listOf(BlockedBoard(20L, "欢乐恶搞")),
        )
        val own = BlockStore.effectiveBoards(scopes, 2L)
        assertEquals(listOf(20L), own.map { it.id })
        assertTrue(BlockStore.hasOwnScope(scopes, 2L))
        // 另一条时间线不受影响，还看默认名单
        assertEquals(listOf(4L), BlockStore.effectiveBoards(scopes, 3L).map { it.id })
    }

    @Test
    fun `单独设置成空名单就等于不隐藏任何版块`() {
        val scopes = mapOf(
            BlockStore.DEFAULT_SCOPE to listOf(BlockedBoard(4L, "综合版1")),
            "2" to emptyList(),
        )
        assertTrue(BlockStore.effectiveBoards(scopes, 2L).isEmpty())
    }

    // ---------------------------------------------------------------- 饼干口令解析（第 24 条）

    @Test
    fun `二维码 JSON 能取出饼干与名字`() {
        val payload = CookieStore.parseImport("""{"cookie":"%D0%D1%D2t%D3%D4i","name":"TestA01"}""")
        assertEquals("%D0%D1%D2t%D3%D4i", payload.cookie)
        assertEquals("TestA01", payload.name)
    }

    @Test
    fun `三组百分号编码样例饼干都能原样解析出来`() {
        // 明显虚构的等长占位数据，只验证解析不改写原文，不对应任何真实饼干。
        val samples = listOf(
            "%D0%D1%D2t%D3%D4i%D5%D6%D7%D8%D9%DA%DBZ%DC%DD%DE%DF%D0%D1%D2%D3R" to "TestA01",
            "%D0%D1J3%D2%D3%D4u%D5%D6%D7%D8%D9pf%DA%DB%DC6%DDv%DE%DF%D0" to "TestB02",
            "%D0%D1%D2%D3o%D4IN%D5mm%D6cT%D7%D8%D9%DA%DB%DC%DD%DE%DF%D0" to "TestC03",
        )
        samples.forEach { (cookie, name) ->
            val payload = CookieStore.parseImport("""{"cookie":"$cookie","name":"$name"}""")
            assertEquals(cookie, payload.cookie)
            assertEquals(name, payload.name)
        }
    }

    @Test
    fun `饼干值里混着裸控制字符时也能取出并规范化`() {
        // 从浏览器 Cookie 罐直接导出的形态：值是裸二进制，严格 JSON 会解析失败
        val raw = "{\"cookie\":\"\u00D0\u0002abc\u000Ff\",\"name\":\"测试\"}"
        val payload = CookieStore.parseImport(raw)
        assertEquals("%D0%02abc%0Ff", payload.cookie)
        assertEquals("测试", payload.name)
    }

    @Test
    fun `带查询参数的链接能取出饼干且不被二次解码`() {
        val payload = CookieStore.parseImport(
            "https://www.nmbxd1.com/Member?cookie=%D0%D1AB&name=TestA01",
        )
        assertEquals("%D0%D1AB", payload.cookie)
        assertEquals("TestA01", payload.name)
    }

    @Test
    fun `直接粘贴完整 Cookie 串时原样保留`() {
        val payload = CookieStore.parseImport("userhash=%D0%D1AB")
        assertEquals("userhash=%D0%D1AB", payload.cookie)
        assertNull(payload.name)
    }

    @Test
    fun `空白内容会被拒绝`() {
        val error = runCatching { CookieStore.parseImport("   ") }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `像 JSON 但没有饼干字段时给出明确错误`() {
        val error = runCatching { CookieStore.parseImport("""{"foo":"bar"}""") }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `二进制饼干不硬凑名字`() {
        assertEquals("饼干", CookieStore.guessNameOf("%D0%D1%D2t%D3%D4i%D5%D6%D7%D8"))
    }

    @Test
    fun `可读的饼干值仍然能猜出名字`() {
        assertEquals("abc123", CookieStore.guessNameOf("abc123"))
    }

    // ---------------------------------------------------------------- 阅读位置落盘格式

    @Test
    fun `阅读位置能解析出楼号页码与楼内偏移`() {
        val pos = HistoryStore.parseReadPosition("50896125:7:412")
        assertNotNull(pos)
        assertEquals(50896125L, pos!!.postId)
        assertEquals(7, pos.page)
        assertEquals(412, pos.offset)
    }

    @Test
    fun `旧版只有楼号页码的记录仍然能解析`() {
        // 1.1.1b 落盘的是 "postId:page"，升级后必须还能读出来，偏移按 0 处理
        val pos = HistoryStore.parseReadPosition("50896125:7")
        assertNotNull(pos)
        assertEquals(50896125L, pos!!.postId)
        assertEquals(7, pos.page)
        assertEquals(0, pos.offset)
    }

    @Test
    fun `脏数据不会让解析崩掉`() {
        assertNull(HistoryStore.parseReadPosition(null))
        assertNull(HistoryStore.parseReadPosition(""))
        assertNull(HistoryStore.parseReadPosition("abc:1"))
        assertNull(HistoryStore.parseReadPosition("0:1"))
        assertNull(HistoryStore.parseReadPosition("-3:1"))
    }

    @Test
    fun `负的偏移被夹回 0`() {
        assertEquals(0, HistoryStore.parseReadPosition("50896125:7:-99")!!.offset)
    }

    // ---------------------------------------------------------------- 订阅回应数的世代闸门

    @Test
    fun `本地已知的回应数优先于列表自带的值`() {
        // 回归用：刷新合并出的列表是从旧 items 拼的，旧 items 带着上一轮的旧回应数。
        // 若让 DTO 自带的值优先，就会把这一轮刚补到的新值覆盖回去 ——
        // 表现为「刷新之后数字纹丝不动，+N 新回应永远不出现」（2026-09-30 真机复现）。
        val known = mutableMapOf(100L to 26)
        val merged = listOf(
            ThreadDto(id = 100L, title = "旧值 25", replyCount = 25),
            ThreadDto(id = 101L, title = "本地没有", replyCount = 7),
            ThreadDto(id = 102L, title = "两边都没有", replyCount = null),
        )
        val out = fillKnownReplyCounts(merged, known)
        assertEquals(26, out[0].replyCount)          // 本地权威值胜出
        assertEquals(7, out[1].replyCount)           // 本地没有才采用自带值
        assertNull(out[2].replyCount)                // 两边都没有就保持未知，不显示「回应 0」
        // 自带值被收下当基准，下次就不用再问
        assertEquals(7, known[101L])
        assertNull(known[102L])
    }

    @Test
    fun `同一世代内同一个串只问一次`() {
        val gate = ReplyCountGate()
        assertTrue(gate.claim(100L))
        assertFalse(gate.claim(100L))
        // 别的串不受影响
        assertTrue(gate.claim(101L))
    }

    @Test
    fun `主动刷新开的世代会重新问`() {
        val gate = ReplyCountGate()
        assertTrue(gate.claim(100L))
        assertFalse(gate.claim(100L))
        // 下拉刷新：此前问到的回应数作废，且是用户明确要求的，绕过 TTL
        gate.beginEpoch(force = true)
        assertTrue(gate.claim(100L))
        assertFalse(gate.claim(100L))
    }

    @Test
    fun `走进页面的世代受 TTL 约束不重复问`() {
        val gate = ReplyCountGate(ttlMs = 60_000L)
        val t0 = 1_000_000L
        assertTrue(gate.claim(100L, now = t0))
        // 来回切三次 tab：每次都会 beginEpoch，但一分钟内不再问
        repeat(3) {
            gate.beginEpoch()
            assertFalse(gate.claim(100L, now = t0 + 5_000L))
        }
    }

    @Test
    fun `过了 TTL 走进页面会重新问`() {
        val gate = ReplyCountGate(ttlMs = 60_000L)
        val t0 = 1_000_000L
        assertTrue(gate.claim(100L, now = t0))
        gate.beginEpoch()
        assertTrue(gate.claim(100L, now = t0 + 60_001L))
    }

    @Test
    fun `TTL 只管被拦下的串，没问过的照常问`() {
        val gate = ReplyCountGate(ttlMs = 60_000L)
        val t0 = 1_000_000L
        assertTrue(gate.claim(100L, now = t0))
        gate.beginEpoch()
        assertFalse(gate.claim(100L, now = t0 + 1_000L))
        // 另一个从没问过的串不该被牵连
        assertTrue(gate.claim(101L, now = t0 + 1_000L))
    }

    @Test
    fun `取失败退回后 TTL 一并清掉`() {
        val gate = ReplyCountGate(ttlMs = 60_000L)
        val t0 = 1_000_000L
        assertTrue(gate.claim(100L, now = t0))
        // 取失败：本次不算问过，应允许立刻重试，而不是被 TTL 拦住
        gate.release(100L)
        assertTrue(gate.claim(100L, now = t0 + 1_000L))
    }

    @Test
    fun `世代是递增的且从零开始`() {
        val gate = ReplyCountGate()
        assertEquals(0, gate.epoch)
        gate.beginEpoch()
        assertEquals(1, gate.epoch)
        gate.beginEpoch()
        assertEquals(2, gate.epoch)
    }

    @Test
    fun `取失败退回后同一世代里可以重试`() {
        val gate = ReplyCountGate()
        assertTrue(gate.claim(100L))
        gate.release(100L)
        assertTrue(gate.claim(100L))
    }

    @Test
    fun `换订阅 ID 清空后马上可以重新问`() {
        val gate = ReplyCountGate()
        assertTrue(gate.claim(100L))
        gate.clear()
        assertTrue(gate.claim(100L))
    }

    // ---------------------------------------------------------------- 导入备份：饼干并集

    @Test
    fun `同一块饼干换了 id 也算同一块`() {
        // 1.2.2a 的 bug：两台机器上同一块饼干 id 不同（id 是本机生成的），
        // 按 id 判重就会重复添加。身份只能是 userHash。
        val local = CookieProfile(id = "c100", name = "本机的", userHash = "ABCDEF")
        val incoming = CookieProfile(id = "c999", name = "备份的", userHash = "ABCDEF")
        assertTrue(sameCookie(local, incoming))
    }

    @Test
    fun `合并后不会重复出现同一块饼干`() {
        val local = listOf(CookieProfile(id = "c100", userHash = "ABCDEF", createdAt = 1))
        val incoming = listOf(
            CookieProfile(id = "c999", userHash = "ABCDEF", createdAt = 2),
            CookieProfile(id = "c998", userHash = "ZZZZZZ", createdAt = 3),
        )
        val result = mergeCookies(local, incoming)
        assertEquals(2, result.merged.size)
        assertEquals(1, result.sameCount)   // ABCDEF 与本机重复
        assertEquals(1, result.added)       // ZZZZZZ 是新的
        assertEquals(0, result.dropped)
        // 重复的那条保留本机 id，不换成备份的
        assertEquals("c100", result.merged.first { it.userHash == "ABCDEF" }.id)
    }

    @Test
    fun `userHash 为空一律不判重`() {
        // 宁可多加一条，也不要把两块不同的饼干合并掉
        val a = CookieProfile(id = "c1", userHash = "")
        val b = CookieProfile(id = "c2", userHash = "")
        assertFalse(sameCookie(a, b))
        assertEquals(2, mergeCookies(listOf(a), listOf(b)).merged.size)
    }

    @Test
    fun `userHash 判重忽略大小写与首尾空白`() {
        val a = CookieProfile(id = "c1", userHash = "abcDEF")
        val b = CookieProfile(id = "c2", userHash = "  AbCdef  ")
        assertTrue(sameCookie(a, b))
    }

    @Test
    fun `合并时只补空的名字与说明`() {
        val local = listOf(CookieProfile(id = "c100", userHash = "H", name = "我起的", remark = ""))
        val incoming = listOf(
            CookieProfile(id = "c999", userHash = "H", name = "备份里的", remark = "备份说明"),
        )
        val merged = mergeCookies(local, incoming).merged.single()
        assertEquals("我起的", merged.name)      // 本机已有的不动
        assertEquals("备份说明", merged.remark)  // 本机空着的补上
    }

    @Test
    fun `活动饼干按映射指回本机 id`() {
        // 换机场景：备份里活动饼干是 c999，本机同一块是 c100。
        // 不重映射就会指向一条不存在的记录，表现成「使用中的饼干凭空消失」。
        val local = listOf(CookieProfile(id = "c100", userHash = "H", createdAt = 1))
        val incoming = listOf(CookieProfile(id = "c999", userHash = "H", createdAt = 1))
        val result = mergeCookies(local, incoming, activeIncomingId = "c999")
        assertEquals("c100", result.activeId)
    }

    @Test
    fun `活动饼干在备份里查不到时保持原样`() {
        // 备份里记了一个本机对不上的 id：宁可不动，也不要写一个悬空 id 进去
        val local = listOf(CookieProfile(id = "c100", userHash = "H"))
        val result = mergeCookies(local, emptyList(), activeIncomingId = "c999")
        assertNull(result.activeId)
    }

    @Test
    fun `超出上限的饼干会被丢掉且活动饼干不会指向它`() {
        val local = (1..5).map { CookieProfile(id = "c$it", userHash = "H$it") }
        val incoming = listOf(CookieProfile(id = "c999", userHash = "NEW"))
        val result = mergeCookies(local, incoming, limit = 5, activeIncomingId = "c999")
        assertEquals(5, result.merged.size)
        assertEquals(0, result.added)
        assertEquals(1, result.dropped)
        // 目标没进来，就不能把「使用中」写成它的 id
        assertNull(result.activeId)
    }

    @Test
    fun `备份里同一条重复出现也只算一条`() {
        val incoming = listOf(
            CookieProfile(id = "a", userHash = "H"),
            CookieProfile(id = "b", userHash = "H"),
        )
        val result = mergeCookies(emptyList(), incoming)
        assertEquals(1, result.merged.size)
        assertEquals(1, result.added)
        assertEquals(1, result.sameCount)
    }

    // ---------------------------------------------------------------- 浏览历史上限

    @Test
    fun `浏览历史保留 999 条`() {
        // 1.2.2b 需求：浏览历史从 200 条放宽到 999 条
        assertEquals(999, HistoryStore.MAX_VISITED)
    }

    // ---------------------------------------------------------------- 串的总页数（1.3.0a）

    @Test
    fun `页数按回应数向上取整`() {
        // 每页 19 条：19 条 = 1 页，20 条 = 2 页
        assertEquals(1, threadTotalPages(19, maxPageReached = 1))
        assertEquals(2, threadTotalPages(20, maxPageReached = 1))
        assertEquals(3, threadTotalPages(57, maxPageReached = 1))
    }

    @Test
    fun `回应数滞后时页数不少于已经取到的页`() {
        // 用户已经能打开第 3 页，但 ReplyCount 只记了 2 页的量（38 条）
        assertEquals(3, threadTotalPages(38, maxPageReached = 3))
    }

    @Test
    fun `回应数未知时仍然按已到达的页算`() {
        assertEquals(1, threadTotalPages(0, maxPageReached = 0))
        assertEquals(3, threadTotalPages(0, maxPageReached = 3))
    }

    @Test
    fun `页数至少是一页`() {
        assertEquals(1, threadTotalPages(0, maxPageReached = 0))
        assertEquals(1, threadTotalPages(-5, maxPageReached = 0))
    }

    @Test
    fun `本地时间与站点时间同形`() {
        // 2026-10-19(日)12:00:00 —— 岛上的写法；不能跟随系统语言变成「上午/下午」
        val text = localNowText()
        assertTrue("实际值：$text", Regex("""^\d{4}-\d{2}-\d{2}\([日一二三四五六]\)\d{2}:\d{2}:\d{2}$""").matches(text))
    }

    // ---------------------------------------------------------------- 本地数据分库（1.3.1a）

    @Test
    fun `六个库的键互不重叠`() {
        // 一个键同时出现在两个分组里，迁移时会「写两遍、只删一次」，
        // 之后读的那一方拿到的是陈旧副本 —— 这是分库唯一会丢数据的情形，必须守住。
        val groups = listOf(
            "记录" to StoreFiles.RECORD_KEYS,
            "位置" to StoreFiles.POSITION_KEYS,
            "订阅" to StoreFiles.FEED_KEYS,
            "订阅列表" to StoreFiles.LIST_KEYS,
            "屏蔽" to StoreFiles.BLOCK_KEYS,
        )
        val seen = ArrayList<String>()
        groups.forEach { (name, keys) ->
            keys.forEach { key ->
                assertFalse("键 $key（$name 库）在多个分组里重复出现", key in seen)
                seen.add(key)
            }
        }
        assertEquals(seen.size, seen.toSet().size)
    }

    @Test
    fun `写得最频的三个键各自独占一个库`() {
        // 这三个正是分库的理由本身：阅读位置写得最频繁、订阅列表缓存最大、
        // 发言记录增长最快。任意两个被合进同一个文件，就回到
        // 「滚一下要把几 MB 整体重写一遍」的老问题。
        assertTrue("my_posts" in StoreFiles.RECORD_KEYS)
        assertTrue("last_read_positions_v2" in StoreFiles.POSITION_KEYS)
        assertTrue("feed_list_cache" in StoreFiles.LIST_KEYS)
    }

    @Test
    fun `订阅 ID 与已订阅串同库`() {
        // 导入备份时「要不要采用备份里的订阅 ID」取决于本机有没有订阅过，
        // 也就是要读 subscribed_tids；两者分到不同库会让这段判断拿不到值。
        assertTrue("feed_uuid" in StoreFiles.FEED_KEYS)
        assertTrue("subscribed_tids" in StoreFiles.FEED_KEYS)
    }

    // ---------------------------------------------------------------- 订阅分类（1.3.1b）

    @Test
    fun `分类名去掉首尾空白并把连续空白压成一个`() {
        assertEquals("考研 资料", SubGroupStore.normalizeName("  考研   资料 "))
        assertEquals("a b", SubGroupStore.normalizeName("a\n\tb"))
    }

    @Test
    fun `分类名超长时截到上限`() {
        val long = "一二三四五六七八九十甲乙丙丁戊"
        assertEquals(SubGroupStore.MAX_NAME_LENGTH, SubGroupStore.normalizeName(long).length)
    }

    @Test
    fun `分类名全空白视为空`() {
        assertEquals("", SubGroupStore.normalizeName("   \n\t "))
    }

    @Test
    fun `分类键与订阅同库`() {
        // 分类与订阅 ID 互为参照（导入时成对处理），且都在进串时写入，所以同库
        assertTrue("sub_groups" in StoreFiles.FEED_KEYS)
        assertTrue("sub_ties" in StoreFiles.FEED_KEYS)
    }

    // ---------------------------------------------------------------- 发新串草稿（1.3.1c）

    @Test
    fun `发新串草稿与发言记录同库`() {
        // 草稿是「写得不多、一次就是整篇」的键，跟着 records 库走。
        // 不能落在 position（每次滚动停下都写）或 list（单键能有几 MB）里
        assertTrue("new_thread_draft" in StoreFiles.RECORD_KEYS)
        assertFalse("new_thread_draft" in StoreFiles.POSITION_KEYS)
        assertFalse("new_thread_draft" in StoreFiles.LIST_KEYS)
    }

    @Test
    fun `空白草稿视为没有草稿`() {
        // 判定为空的草稿不再往盘上写，否则恢复时会灌进一屏空白和上次的名字
        assertTrue(NewThreadDraft().isEmpty)
        assertTrue(NewThreadDraft(title = "  ", content = "\n\n").isEmpty)
        assertFalse(NewThreadDraft(content = "x").isEmpty)
        assertFalse(NewThreadDraft(title = "标题").isEmpty)
    }

    // ---------------------------------------------------------------- 正文颜色（1.3.1d）

    @Test
    fun `CSS 色名与 rgb 形式都能解析出颜色`() {
        // 站点允许任意 CSS 颜色名：只认十六进制与十来个名字时，
        // 用户看到的是「别人那串有颜色，我这串没有」
        val parsed = parsePostContent(
            "<span style=\" color: mediumturquoise \">青</span>" +
                "<font color=\"DeepPink\">粉</font>" +
                "<span style=\"color: rgb(1, 2, 3)\">玄</span>"
        )
        val styled = parsed.text.spanStyles.count { it.item.color != Color.Unspecified }
        assertEquals(3, styled)
    }

    @Test
    fun `引用色仍然按引用渲染而不是普通彩色`() {
        val parsed = parsePostContent("<font color=\"#789922\">&gt;&gt;No.12345678</font>")
        // 引用色走 quoteColor，按主题绿渲染；不该被当成用户写死的颜色
        assertTrue(parsed.text.spanStyles.any { it.item.color != Color.Unspecified })
    }

    // ---------------------------------------------------------------- 导出范围（1.3.1d）

    @Test
    fun `导出默认只带饼干发言与订阅`() {
        // 产品约定：默认勾选饼干与我的发言；订阅是换机必带项，一并默认勾上。
        // 浏览历史、收藏、屏蔽名单、阅读位置、颜文字一律默认不勾
        // （颜文字 1.3.4b 曾默认勾上，1.3.4d 按用户要求改回不勾）
        val defaults = BackupStore.ExportGroup.values().filter { it.defaultChecked }.toSet()
        assertEquals(
            setOf(
                BackupStore.ExportGroup.COOKIES,
                BackupStore.ExportGroup.MY_POSTS,
                BackupStore.ExportGroup.SUBSCRIPTIONS,
            ),
            defaults,
        )
        assertFalse(BackupStore.ExportGroup.KAOMOJI.defaultChecked)
    }

    @Test
    fun `引用弹窗的 PO 判定与回应区同源`() {
        // 引用弹窗要不要标 PO，用 isByThreadOwner：admin 标记与「与串首同一块饼干」任一命中。
        // 后者是 1.3.4e 补的——Api_REF 回来的楼层常常没有 admin，只看它会漏标。
        assertTrue(isByThreadOwner(postHash = "abc1234", ownerHash = "abc1234", admin = null))
        assertTrue(isByThreadOwner(postHash = "abc1234", ownerHash = "abc1234", admin = false))
        assertTrue(isByThreadOwner(postHash = "xyz", ownerHash = null, admin = true))
        assertFalse(isByThreadOwner(postHash = "xyz", ownerHash = "abc1234", admin = null))
        // 串首还没载入时不以「都没值」判成楼主
        assertFalse(isByThreadOwner(postHash = null, ownerHash = null, admin = null))
    }

    @Test
    fun `各导出范围的键互不重叠`() {
        // 重叠会让「取消勾选某一项」变成「顺手把别的项也删掉」，而且不报错
        val all = BackupStore.ExportGroup.values().flatMap { BackupStore.keysOf(it) }
        assertEquals(all.size, all.toSet().size)
    }

    @Test
    fun `订阅列表缓存永远不进备份`() {
        // 它是服务端列表的镜像，一条键能顶几 MB；任何范围都不该把它带走
        val covered = BackupStore.ExportGroup.values()
            .flatMap { BackupStore.keysOf(it) }
            .toSet()
        assertFalse("feed_list_cache" in covered)
        // 反过来，真正属于用户的记录必须有人管
        assertTrue("my_posts" in BackupStore.keysOf(BackupStore.ExportGroup.MY_POSTS))
        assertTrue("cookies" in BackupStore.keysOf(BackupStore.ExportGroup.COOKIES))
        assertTrue("sub_groups" in BackupStore.keysOf(BackupStore.ExportGroup.SUBSCRIPTIONS))
    }

    // ---------------------------------------------------------------- 串正文缓存（1.3.1e）

    @Test
    fun `串正文缓存与订阅列表同库且不进备份`() {
        // 两者都是「大块、写得少」；位置库每次滚动停下都要写，绝不能塞进去
        assertTrue("thread_pages_cache" in StoreFiles.LIST_KEYS)
        val exported = BackupStore.ExportGroup.values()
            .flatMap { BackupStore.keysOf(it) }
            .toSet()
        assertFalse("thread_pages_cache" in exported)
    }

    @Test
    fun `没有任何键会在用户取消勾选之后仍被带走`() {
        // 导出是「先排除取消的项」，所以一个既不属于任何范围、又没被标成永久跳过的键，
        // 会不管用户怎么勾都跟着走。这类键只该是内部标记与服务端镜像。
        val grouped = BackupStore.ExportGroup.values()
            .flatMap { BackupStore.keysOf(it) }
            .toSet()
        listOf(
            "feed_list_cache",
            "thread_pages_cache",
            "new_thread_draft",
            "store_split_v1_done",
        ).forEach { key ->
            assertFalse("$key 不该属于任何导出范围", key in grouped)
            assertTrue("$key 应被标成永不导出", BackupStore.isAlwaysSkipped(key))
        }
        // 用户资料不能反过来被误标跳过：否则勾了也导不出去
        listOf("cookies", "my_posts", "visited_threads", "last_read_positions_v2").forEach {
            assertFalse("$it 是用户资料，不能被跳过", BackupStore.isAlwaysSkipped(it))
        }
    }

    // ---------------------------------------------------------------- 请求克制（1.3.1g）

    @Test
    fun `备用域名重探有冷却期且并发只认一次`() {
        // 失败路径上的放大器：每次传输层失败都去问一遍镜像表，并发失败就会各问一遍，
        // 一次网络抖动被放大成十几次请求。冷却期内只允许探一次。
        val gate = BackupProbeGate(cooldownMs = 60_000L)
        assertTrue("第一次该放行", gate.claim(now = 1_000L))
        assertFalse("冷却期内不再放行", gate.claim(now = 1_001L))
        assertFalse("冷却期最后一毫秒仍不放行", gate.claim(now = 60_999L))
        assertTrue("满 60 秒后重新放行", gate.claim(now = 61_000L))

        // 并发：同一毫秒里 32 个请求同时失败，只能有一个去探镜像表
        val fresh = BackupProbeGate(cooldownMs = 60_000L)
        val start = java.util.concurrent.CountDownLatch(1)
        val granted = java.util.concurrent.atomic.AtomicInteger(0)
        val threads = (1..32).map {
            Thread {
                start.await()
                if (fresh.claim(now = 5_000L)) granted.incrementAndGet()
            }.apply { start() }
        }
        start.countDown()
        threads.forEach { it.join() }
        assertEquals("并发认领只能成功一次", 1, granted.get())
    }

    // ---------------------------------------------------------------- 举报与更新提示（1.3.2）

    @Test
    fun `举报正文只引用楼层与理由且理由可空`() {
        // 管理员靠这一行定位被举报的是哪一楼，格式不能变
        assertEquals(">>No.69655993", Report.content(69655993L, ""))
        assertEquals(">>No.123", Report.content(123L, "   "))
        assertEquals(
            ">>No.123\n\n举报理由：与本版主题无关",
            Report.content(123L, "  与本版主题无关 \n"),
        )
        // 标题一律留空：用户要求标题不写「举报」（2026-10-23），正文的引用已足够定位
        assertEquals("", Report.title())
    }

    @Test
    fun `举报理由超长会被截断`() {
        val long = "啊".repeat(Report.MAX_REASON_CHARS + 50)
        val content = Report.content(1L, long)
        val head = ">>No.1\n\n举报理由："
        assertEquals(head.length + Report.MAX_REASON_CHARS, content.length)
        assertTrue(content.startsWith(head))
    }

    @Test
    fun `举报版块按名称定位且找不到不瞎猜`() {
        val groups = listOf(
            ForumGroup(
                id = "1",
                name = "管理",
                forums = listOf(
                    ForumBoard(id = "18", name = "值班室"),
                    ForumBoard(id = "96", name = "版务"),
                ),
            ),
            ForumGroup(
                id = "2",
                name = "综合",
                forums = listOf(ForumBoard(id = "4", name = "综合版1")),
            ),
        )
        assertEquals("18", Report.findBoard(groups)?.id)
        // 显示名带后缀时按包含匹配，仍然要找到同一个版
        val renamed = listOf(
            ForumGroup(
                id = "1",
                name = "管理",
                forums = listOf(ForumBoard(id = "18", name = "值班室（投诉）")),
            ),
        )
        assertEquals("18", Report.findBoard(renamed)?.id)
        // 找不到就返回 null：绝不能退回硬编码编号，否则会发到别的版
        assertNull(Report.findBoard(listOf(ForumGroup(id = "3", name = "综合", forums = emptyList()))))
    }

    @Test
    fun `更新提示只在回应数变多时触发`() {
        // 没有基线（首次启动）只建基线，不提示
        assertFalse(UpdateWatch.shouldPrompt(lastCount = null, currentCount = 5))
        // 基线可以是 0：标记串起初就是 0 条回应，「0 → 1」必须能提示
        // （这条以前是漏洞：用 0 当「没有基线」的哨兵，第一条回应会被当成首次启动吞掉）
        assertTrue(UpdateWatch.shouldPrompt(lastCount = 0L, currentCount = 1))
        // 没有变化不提示
        assertFalse(UpdateWatch.shouldPrompt(lastCount = 5L, currentCount = 5))
        // 变少（管理员删楼）不提示
        assertFalse(UpdateWatch.shouldPrompt(lastCount = 5L, currentCount = 4))
        // 取不到回应数时不提示，也不该把基线写坏
        assertFalse(UpdateWatch.shouldPrompt(lastCount = 5L, currentCount = 0))
        assertFalse(UpdateWatch.shouldPrompt(lastCount = 0L, currentCount = 0))
        // 变多才提示
        assertTrue(UpdateWatch.shouldPrompt(lastCount = 5L, currentCount = 6))
    }

    // ---- 看图数学（1.3.5，用户反馈「竖屏截图看不到底」「长截图没法看」）------------

    @Test
    fun `长图按窄边铺满`() {
        // 竖屏手机（1080×2400）上方：竖屏截图（1080×8200）走「宽度铺满、上下滑」
        assertEquals(ImageFit.WIDTH, ImageZoomMath.fitFor(1080f, 8200f, 1080f, 2400f))
        // 横屏手机（2400×1080）上方：全景图走「高度铺满、左右滑」
        assertEquals(ImageFit.HEIGHT, ImageZoomMath.fitFor(8000f, 2000f, 2400f, 1080f))
        // 普通比例整张放下，四周留黑
        assertEquals(ImageFit.FIT, ImageZoomMath.fitFor(1600f, 1200f, 2400f, 1080f))
        // 边界：恰好 1.4 倍算长图，1.39 倍不算（视口取方形，免得方向规则插手）
        assertEquals(ImageFit.HEIGHT, ImageZoomMath.fitFor(1400f, 1000f, 1000f, 1000f))
        assertEquals(ImageFit.FIT, ImageZoomMath.fitFor(1390f, 1000f, 1000f, 1000f))
        // 尺寸还不知道（还没解码出来）时不判长图
        assertEquals(ImageFit.FIT, ImageZoomMath.fitFor(0f, 0f, 1080f, 2400f))
        // 视口还没量出来时也不判长图
        assertEquals(ImageFit.FIT, ImageZoomMath.fitFor(1080f, 8200f, 0f, 0f))
    }

    @Test
    fun `方向和屏幕不一致时不铺满`() {
        // 竖屏手机里看 16:9 宽图：不铺满（1.3.6 用户实机反馈「观感太差」）
        assertEquals(ImageFit.FIT, ImageZoomMath.fitFor(1920f, 1080f, 1080f, 2400f))
        // 横屏手机里看长截图：也不铺满
        assertEquals(ImageFit.FIT, ImageZoomMath.fitFor(1080f, 8200f, 2400f, 1080f))
        // 横屏手机里看全景图：铺满高度
        assertEquals(ImageFit.HEIGHT, ImageZoomMath.fitFor(8000f, 2000f, 2400f, 1080f))
        // 竖屏手机里看长截图：铺满宽度
        assertEquals(ImageFit.WIDTH, ImageZoomMath.fitFor(1080f, 8200f, 1080f, 2400f))
    }

    @Test
    fun `比例几乎等于屏幕的截图整张放下`() {
        // 1080×2376 的截图放在 1080×2400 的屏幕上：只差 1%，必须整张显示（1.3.6c）
        assertEquals(ImageFit.FIT, ImageZoomMath.fitFor(1080f, 2376f, 1080f, 2400f))
        // 差得多的长截图仍然铺满宽度
        assertEquals(ImageFit.WIDTH, ImageZoomMath.fitFor(1080f, 8200f, 1080f, 2400f))
        // 横屏里的一屏截图同样整张显示
        assertEquals(ImageFit.FIT, ImageZoomMath.fitFor(2400f, 1080f, 2400f, 1050f))
        // 比例接近但方向相反的宽图：本来就不铺满
        assertEquals(ImageFit.FIT, ImageZoomMath.fitFor(1920f, 1080f, 1080f, 2400f))
    }

    @Test
    fun `长图可以缩到整张全览`() {
        // 竖长图铺满宽度后（1200×9100），整张放下需要的比例约 0.286
        assertEquals(0.2857f, ImageZoomMath.minZoomFor(1200f, 9100f, 1200f, 2600f), 0.001f)
        // 普通图本来就整张放下，下限就是 1
        assertEquals(1f, ImageZoomMath.minZoomFor(1200f, 900f, 1200f, 2600f), 0.001f)
        // 极端长图也不许缩成看不见的一条：有绝对下限
        assertEquals(0.12f, ImageZoomMath.minZoomFor(300f, 100000f, 1200f, 2600f), 0.001f)
        // 还没量出来时按 1 处理
        assertEquals(1f, ImageZoomMath.minZoomFor(0f, 0f, 1200f, 2600f), 0.001f)
    }

    @Test
    fun `提示语只看这一轴有没有溢出`() {
        // 竖屏截图铺满宽度后：上下有内容，左右没有 → 说「上下滑动」
        assertEquals(ImageFit.WIDTH, ImageZoomMath.scrollAxisFor(1200f, 9100f, 1200f, 2600f))
        // 全景图铺满高度后：左右有内容 → 说「左右滑动」
        assertEquals(ImageFit.HEIGHT, ImageZoomMath.scrollAxisFor(4000f, 1000f, 1200f, 2600f))
        // 16:9 照片比例上算宽图，但 2400×1080 上两边都不溢出：
        // 必须退回通用提示，否则会写着「滑动看全」却滑不动（1.3.5d 修）
        assertEquals(ImageFit.FIT, ImageZoomMath.scrollAxisFor(1920f, 1080f, 2400f, 1080f))
        // 还没量出来时不说话
        assertEquals(ImageFit.FIT, ImageZoomMath.scrollAxisFor(0f, 0f, 1200f, 2600f))
    }

    @Test
    fun `基准尺寸把窄边填满`() {
        val (w1, h1) = ImageZoomMath.baseSize(ImageFit.WIDTH, 1080f, 8200f, 1200f, 2600f)
        assertEquals(1200f, w1, 0.5f)
        assertEquals(8200f * 1200f / 1080f, h1, 1f)

        val (w2, h2) = ImageZoomMath.baseSize(ImageFit.HEIGHT, 8000f, 2000f, 1200f, 2600f)
        assertEquals(2600f, h2, 0.5f)
        assertEquals(8000f * 2600f / 2000f, w2, 1f)

        // 普通比例：整张放进 1200×2600，按宽度定，高度等比缩
        val (w3, h3) = ImageZoomMath.baseSize(ImageFit.FIT, 1600f, 1200f, 1200f, 2600f)
        assertEquals(1200f, w3, 0.5f)
        assertEquals(900f, h3, 0.5f)
    }

    @Test
    fun `位移夹紧不许把图拖出屏幕`() {
        // 内容比视口大：拖到边界就停（左沿不许离开 0，右沿不许露缝）
        assertEquals(-1000f, ImageZoomMath.clampPan(-5000f, 1600f, 1f, 600f), 0.01f)
        assertEquals(0f, ImageZoomMath.clampPan(5000f, 1600f, 1f, 600f), 0.01f)
        // 内容比视口小：居中
        assertEquals(1050f, ImageZoomMath.clampPan(0f, 1600f, 1f, 3700f), 0.01f)
        // 2 倍下的可拖范围 = 1600×2 − 600
        assertEquals(2600f, ImageZoomMath.maxPan(1600f, 2f, 600f), 0.01f)
        // 没溢出时没有可拖范围
        assertEquals(0f, ImageZoomMath.maxPan(400f, 1f, 600f), 0.01f)
    }

    @Test
    fun `缩放时落点不动`() {
        // pan=-200、zoom=1、落点 300px 处的那一点应原地不动
        val pan = -200f
        val focus = 300f
        // 屏幕坐标 p = pan + zoom×q → q = (300+200)/1 = 500
        // 放大到 2 倍后 pan' = 300 − 2×500 = −700
        val next = ImageZoomMath.focusPan(pan, focus, 1f, 2f)
        assertEquals(-700f, next, 0.01f)
        assertEquals(focus, next + 2f * 500f, 0.01f)
        // 缩回 1 倍，位移回到原值
        assertEquals(pan, ImageZoomMath.focusPan(next, focus, 2f, 1f), 0.01f)
    }

    @Test
    fun `取消类异常不算错误`() {
        // 旧请求被 cancel 掉：不能显示成「q0 was canceled」
        assertTrue(kotlinx.coroutines.CancellationException("x").isCancellationLike())
        assertTrue(IllegalStateException("q0 was canceled").isCancellationLike())
        assertTrue(IllegalStateException("was cancelled").isCancellationLike())
        assertTrue(java.io.IOException("Canceled").isCancellationLike())
        assertTrue(IllegalStateException("wrap", java.io.IOException("was canceled")).isCancellationLike())
        // 真失败照旧显示
        assertFalse(java.io.IOException("timeout").isCancellationLike())
        assertFalse(IllegalStateException("Not Found").isCancellationLike())
        assertFalse(IllegalStateException("服务器返回：违禁词").isCancellationLike())
    }

    // ------------------------------------------------ 1.3.5b：更新提示与分享

    @Test
    fun `更新提示只认白名单饼干与管理员`() {
        assertTrue(UpdateWatch.isAnnouncer("WWSS6Al", false))
        assertTrue(UpdateWatch.isAnnouncer(" qhikhqh ", false))
        assertTrue(UpdateWatch.isAnnouncer("8iZcSf7", null))
        // 管理员不看饼干码
        assertTrue(UpdateWatch.isAnnouncer(null, true))
        assertFalse(UpdateWatch.isAnnouncer("someone", false))
        assertFalse(UpdateWatch.isAnnouncer("", false))
        assertFalse(UpdateWatch.isAnnouncer(null, null))
    }

    @Test
    fun `标记串页数按每页19条向上取整`() {
        assertEquals(1, UpdateWatch.pageOf(0))
        assertEquals(1, UpdateWatch.pageOf(19))
        assertEquals(2, UpdateWatch.pageOf(20))
        assertEquals(3, UpdateWatch.pageOf(57))
    }

    @Test
    fun `公告预览只留白名单且取最新三条`() {
        val posts = (1..6).map { i ->
            PostDto(
                id = i.toLong(),
                content = "内容$i",
                userHash = if (i % 2 == 0) "WWSS6Al" else "nobody",
            )
        }
        val picked = UpdateWatch.pickAnnouncements(posts)
        assertEquals(3, picked.size)
        assertEquals(listOf(2L, 4L, 6L), picked.map { it.id })
        // 1.3.24 审核 P1：每页第一条全站 Tips（id=9999999, admin=1）绝不能当管理员公告
        val tips = PostDto(id = 9999999L, content = "Tips 官博提示", userHash = "Tips", admin = true)
        assertTrue(UpdateWatch.pickAnnouncements(listOf(tips)).isEmpty())
        val real = PostDto(id = 123L, content = "真正的公告", userHash = "wwss6al")
        assertEquals(listOf(123L), UpdateWatch.pickAnnouncements(listOf(tips, real)).map { it.id })
        // 白名单者也不能冒充 Tips id
        assertEquals(
            emptyList<Long>(),
            UpdateWatch.pickAnnouncements(listOf(tips.copy(userHash = "wwss6al"))).map { it.id },
        )
    }

    @Test
    fun `分享链接带串号与楼层锚点`() {
        assertEquals("https://www.nmbxd1.com/t/123", threadShareUrl(123L))
        assertEquals("https://www.nmbxd1.com/t/123#r456", postShareUrl(123L, 456L))
    }

    @Test
    fun `正文预览按首屏显示的判定`() {
        // 手机竖屏截图 9:16 ≈ 0.56：算长图 → 按宽度显示首屏
        assertEquals(ImageFit.WIDTH, ImageZoomMath.previewStrip(1080f / 2376f))
        // 超长截图 1080×9000
        assertEquals(ImageFit.WIDTH, ImageZoomMath.previewStrip(0.12f))
        // 3:4 竖拍照片 0.75：普通图片，整张缩略
        assertEquals(ImageFit.FIT, ImageZoomMath.previewStrip(0.75f))
        // 16:9 横图 1.78：刚过阈值，算横长图（按高度显示首屏）
        assertEquals(ImageFit.HEIGHT, ImageZoomMath.previewStrip(16f / 9f))
        // 4:3 横图 1.33：普通图片
        assertEquals(ImageFit.FIT, ImageZoomMath.previewStrip(4f / 3f))
        // 还没量出尺寸时不特殊处理
        assertEquals(ImageFit.FIT, ImageZoomMath.previewStrip(0f))
    }

    @Test
    fun `分享正文带标题与正文开头但不带串号`() {
        val url = threadShareUrl(123L)
        // 有标题也有正文：标题 + 正文开头 + 链接
        val full = threadShareText("今天天气不错", "出门走了走，顺手拍了点东西。", url)
        assertTrue(full.startsWith("今天天气不错"))
        assertTrue(full.contains("出门走了走"))
        assertTrue(full.endsWith(url))
        // 没有标题（站点占位「无标题」也算没有）时只剩正文 + 链接
        val noTitle = threadShareText(null, "只有正文", url)
        assertEquals("只有正文\n\n$url", noTitle)
        // 什么都没有时只有链接，绝不出现 No.串号
        assertEquals(url, threadShareText(null, "   ", url))
        assertFalse(threadShareText(null, null, url).contains("No."))
        // 长正文会截断
        val long = threadShareText(null, "字".repeat(200), url)
        assertTrue(long.contains("……"))
    }

    // ------------------------------------------------ 1.3.5c：上传前图片压缩

    @Test
    fun `只有超过2048KB才需要压缩`() {
        assertFalse(needsCompression(2048 * 1024))
        assertFalse(needsCompression(800 * 1024))
        assertTrue(needsCompression(2048 * 1024 + 1))
    }

    @Test
    fun `动图不参与压缩`() {
        assertTrue(isAnimatedImage("image/gif", "upload_1.gif"))
        assertTrue(isAnimatedImage(null, "UPLOAD_1.GIF"))
        assertFalse(isAnimatedImage("image/jpeg", "upload_1.jpg"))
        assertFalse(isAnimatedImage("image/png", "upload_1.png"))
    }

    @Test
    fun `压缩档位从清晰到将就且不放大小图`() {
        val ladder = compressionLadder(4000)
        assertEquals(2560 to 85, ladder.first())
        assertEquals(1024 to 70, ladder.last())
        // 长边不会超过原图
        assertTrue(ladder.all { it.first <= 4000 })
        // 原图比最小档还小时，只留最后一档兜底
        assertEquals(listOf(1024 to 70), compressionLadder(900))
    }

    @Test
    fun `大小文案便于阅读`() {
        assertEquals("800 B", formatSize(800))
        assertEquals("2.0 MB", formatSize(2048 * 1024))
    }

    private fun thread(id: Long, title: String = "") = ThreadDto(id = id, title = title)
    /** 分类筛选有效性（1.3.11）：三个系统值永远有效，自建分类要真实存在。 */
    @Test
    fun groupFilterValidity() {
        val ids = listOf("g1", "g2")
        assertTrue(groupFilterAlive(GROUP_ALL, ids))
        assertTrue(groupFilterAlive(GROUP_DEFAULT, ids))
        assertTrue(groupFilterAlive(GROUP_MUTED, ids))
        assertTrue(groupFilterAlive("g1", ids))
        assertFalse(groupFilterAlive("gone", ids))
        assertFalse(groupFilterAlive("gone", emptyList()))
    }

    /** Wi-Fi 省流判定（1.3.17）：未同步不拦；同步后只有"仅 Wi-Fi + 非 Wi-Fi"才拦。 */
    @Test
    fun imagePolicyShouldBlock() {
        assertFalse(com.qihaodao.xdnmb.ui.common.ImageNetPolicy.shouldBlock(false, true, false))
        assertFalse(com.qihaodao.xdnmb.ui.common.ImageNetPolicy.shouldBlock(true, false, false))
        assertFalse(com.qihaodao.xdnmb.ui.common.ImageNetPolicy.shouldBlock(true, true, true))
        assertTrue(com.qihaodao.xdnmb.ui.common.ImageNetPolicy.shouldBlock(true, true, false))
    }

    /** 备份键的路由（1.3.17b）：静音名单与默认分类序必须落在订阅库，否则导入等于丢。 */
    @Test
    fun feedStoreKeyRouting() {
        assertTrue("muted_tids" in com.qihaodao.xdnmb.data.store.StoreFiles.FEED_KEYS)
        assertTrue("group_default_index" in com.qihaodao.xdnmb.data.store.StoreFiles.FEED_KEYS)
        assertFalse("terms_version" in com.qihaodao.xdnmb.data.store.StoreFiles.FEED_KEYS)
    }

    /** 我的发言按饼干筛（1.3.17c）：归一化大小写与空白，null 表示不筛。 */
    @Test
    fun cookieFilterMatchesCaseSensitively() {
        val f = com.qihaodao.xdnmb.ui.common.CookieFilter
        assertTrue(f.matches(" WWSS6Al ", null))
        assertTrue(f.matches(" WWSS6Al ", "WWSS6Al"))
        assertEquals("WWSS6Al", f.key(" WWSS6Al "))
        // 大小写不同 = 不同编号（用户明确要求按原样比较）
        assertFalse(f.matches("WWSS6Al", "wwss6al"))
    }

    /** 串间返回（1.3.17c）：A→B→C 只保留上一层；返回一次到 B，再返回回列表。 */
    @Test
    fun navThreadChainKeepsOnePrevious() {
        val nav = com.qihaodao.xdnmb.ui.AppNavState()
        nav.openThread(1, "A", 4, "f")
        nav.openThread(2, "B", 4, "f")
        nav.openThread(3, "C", 4, "f")
        nav.pop()
        assertEquals(2L, (nav.current as com.qihaodao.xdnmb.ui.Route.Thread).tid)
        nav.pop()
        assertNull(nav.current)
    }

    /** 重访旧串（1.3.17c）：在 B 里点 A 的链接，返回应回到 B，而不是直接回列表。 */
    @Test
    fun navRevisitKeepsCurrentAsPrevious() {
        val nav = com.qihaodao.xdnmb.ui.AppNavState()
        nav.openThread(1, "A", 4, "f")
        nav.openThread(2, "B", 4, "f")
        nav.openThread(1, "A", 4, "f")
        nav.pop()
        assertEquals(2L, (nav.current as com.qihaodao.xdnmb.ui.Route.Thread).tid)
    }

    // ------------------------------------------------ 1.3.19 #8：订阅视图状态 / 位置锚点

    /** 非默认的订阅页视图状态：分类 / 搜索 / 来源版块 / 仅看有更新 / 展开态 / 饼干筛。 */
    private fun busyLibraryView() = LibraryViewState(
        groupFilter = "g1",
        query = "关键词",
        searching = true,
        boardFilter = 7L,
        onlyFresh = true,
        groupBarExpanded = true,
        boardBarExpanded = true,
        cookieFilter = "cookie-1",
    )

    /** 离开订阅 tab（切 tab / 回板块 / 从我的进入）与换分段：回到「全部」并清搜索、筛选、展开态。 */
    @Test
    fun `离开订阅页的视图状态回到全部并清筛选`() {
        val busy = busyLibraryView()
        assertEquals("g1", busy.groupFilter)
        val reset = busy.resetForLeave()
        assertEquals(LibraryViewState(), reset)
        assertEquals(GROUP_ALL, reset.groupFilter)
        assertEquals("", reset.query)
        assertFalse(reset.searching)
        assertNull(reset.boardFilter)
        assertFalse(reset.onlyFresh)
        assertFalse(reset.groupBarExpanded)
        assertFalse(reset.boardBarExpanded)
        assertNull(reset.cookieFilter)
        // 换段只清 Feed 相关状态，「我的发言」自己的饼干筛选保留。
        val switched = busy.resetForSegmentChange()
        assertEquals(LibraryViewState(cookieFilter = "cookie-1"), switched)
    }

    /** 单栏 / 侧栏单栏 / 双栏一致：在订阅 tab 内进串再回来，视图状态原样保留。 */
    @Test
    fun `订阅tab内进出串保留分类搜索筛选与展开态`() {
        val nav = AppNavState()
        nav.openLibrary(LibraryTab.Feed)
        nav.updateLibraryView { busyLibraryView() }
        nav.openThread(42, "T", 4, "综合版1")
        assertNotNull(nav.current)
        assertEquals(AppTab.Feed, nav.tab)
        assertEquals(LibraryTab.Feed, nav.libraryTab)
        assertEquals(busyLibraryView(), nav.libraryView)
        assertTrue(nav.handleBack())
        assertNull(nav.current)
        assertEquals(busyLibraryView(), nav.libraryView)
        assertEquals(AppTab.Feed, nav.tab)
        assertEquals(LibraryTab.Feed, nav.libraryTab)
    }

    /** 切到别的 tab（我的 / 板块）再进订阅，不能跨 tab 永久记住分类 / 搜索 / 筛选。 */
    @Test
    fun `切到别的tab重置订阅视图状态`() {
        val nav = AppNavState()
        nav.openLibrary(LibraryTab.Feed)
        nav.updateLibraryView { busyLibraryView() }
        nav.switchTab(AppTab.Me)
        assertEquals(LibraryViewState(), nav.libraryView)
        nav.updateLibraryView { busyLibraryView() }
        nav.switchTab(AppTab.Home)
        assertEquals(LibraryViewState(), nav.libraryView)
        // 再从板块回订阅 / 从底栏切回订阅，同样是默认「全部」
        nav.switchTab(AppTab.Feed)
        assertEquals(LibraryViewState(), nav.libraryView)
        assertEquals(LibraryTab.Feed, nav.libraryTab)
        nav.openLibrary(LibraryTab.Feed)
        nav.updateLibraryView { busyLibraryView() }
        nav.switchTab(AppTab.Home)
        nav.switchTab(AppTab.Feed)
        assertEquals(LibraryViewState(), nav.libraryView)
    }

    /** 订阅根返回板块：清视图状态，但保留当前版块 / 时间线；板块根下一次交系统。 */
    @Test
    fun `从订阅根返回板块会重置视图并保留当前版块与时间线`() {
        val nav = AppNavState()
        nav.selectTimeline(9L, "时间线")
        nav.openLibrary(LibraryTab.Feed)
        nav.updateLibraryView { busyLibraryView() }
        assertTrue(nav.canGoBack())
        assertEquals(BackAction.ToHomeTab, nav.backAction())
        assertTrue(nav.handleBack())
        assertEquals(AppTab.Home, nav.tab)
        assertEquals(9L, nav.timelineId)
        assertEquals("时间线", nav.timelineName)
        assertEquals(LibraryViewState(), nav.libraryView)
        assertFalse(nav.canGoBack())
        assertFalse(nav.handleBack())

        // 当前是普通版块时同样保留版块，不因返回而换回默认版块
        nav.selectForum(7L, "备胎岛")
        nav.openLibrary(LibraryTab.Feed)
        nav.updateLibraryView { busyLibraryView() }
        assertTrue(nav.handleBack())
        assertEquals(AppTab.Home, nav.tab)
        assertEquals(7L, nav.boardId)
        assertEquals("备胎岛", nav.boardName)
        assertNull(nav.timelineId)
        assertEquals(LibraryViewState(), nav.libraryView)
    }

    /** 从「我的」入口进订阅 / 切换订阅分段都重置视图；重复点当前段、只切发言二级分段不重置。 */
    @Test
    fun `从我的进入订阅与切换订阅分段都会重置视图`() {
        val nav = AppNavState()
        nav.switchTab(AppTab.Me)
        nav.updateLibraryView { busyLibraryView() }
        nav.openLibrary(LibraryTab.Posts)
        assertEquals(AppTab.Feed, nav.tab)
        assertEquals(LibraryTab.Posts, nav.libraryTab)
        assertEquals(LibraryViewState(), nav.libraryView)

        nav.updateLibraryView { busyLibraryView() }
        nav.selectLibraryTab(LibraryTab.Posts)
        assertEquals(busyLibraryView(), nav.libraryView)
        nav.selectPostsSubTab(PostsTab.Replies)
        assertEquals(PostsTab.Replies, nav.postsSubTab)
        assertEquals(busyLibraryView(), nav.libraryView)
        nav.selectLibraryTab(LibraryTab.History)
        assertEquals(LibraryTab.History, nav.libraryTab)
        assertEquals(LibraryViewState(cookieFilter = "cookie-1"), nav.libraryView)
        assertEquals(PostsTab.Replies, nav.postsSubTab)

        // 离开订阅 tab / 换段同时清掉位置锚点，重新进入后不能拿旧筛选上下文的位置滚动。
        nav.feedAnchor = FeedListAnchor(20L, 16)
        nav.selectLibraryTab(LibraryTab.Feed)
        assertNull(nav.feedAnchor)
        nav.feedAnchor = FeedListAnchor(20L, 16)
        nav.switchTab(AppTab.Me)
        assertNull(nav.feedAnchor)
    }

    /** 换版块 / 换时间线也算离开订阅 tab 的上下文：同样清掉分类、搜索、筛选。 */
    @Test
    fun `换版块和时间线也重置订阅视图`() {
        val nav = AppNavState()
        nav.openLibrary(LibraryTab.Feed)
        nav.updateLibraryView { busyLibraryView() }
        nav.selectForum(7L, "备胎岛")
        assertEquals(LibraryViewState(), nav.libraryView)
        nav.openLibrary(LibraryTab.Feed)
        nav.updateLibraryView { busyLibraryView() }
        nav.selectTimeline(9L, "时间线")
        assertEquals(LibraryViewState(), nav.libraryView)
    }

    /** 分类已删仍回「全部」；分类列表还没读出来时不能把刚恢复的分类误判成已解散。 */
    @Test
    fun `分类已删回全部且分类未读出时不误判`() {
        assertEquals("g1", effectiveGroupFilter("g1", listOf("g1", "g2"), groupsReady = true))
        assertEquals(GROUP_ALL, effectiveGroupFilter("gone", listOf("g1", "g2"), groupsReady = true))
        // 分类列表还没读出来：原样保留（否则冷启动 / 从串返回时会被立刻打回全部）
        assertEquals("g1", effectiveGroupFilter("g1", emptyList(), groupsReady = false))
        assertEquals(GROUP_ALL, effectiveGroupFilter("gone", emptyList(), groupsReady = true))
        // 三个系统分类永远有效
        assertEquals(GROUP_ALL, effectiveGroupFilter(GROUP_ALL, emptyList(), groupsReady = true))
        assertEquals(GROUP_DEFAULT, effectiveGroupFilter(GROUP_DEFAULT, emptyList(), groupsReady = true))
        assertEquals(GROUP_MUTED, effectiveGroupFilter(GROUP_MUTED, emptyList(), groupsReady = true))
    }

    // ------------------------------------------------ 1.3.19 #9：返回层级

    /** 纯决策表：把用户确认的层级表每一行都钉住。 */
    @Test
    fun `返回层级纯决策表`() {
        // 任意二级页面先弹栈
        assertEquals(BackAction.PopStack, decideBackAction(AppTab.Home, 1, LibraryTab.Feed))
        assertEquals(BackAction.PopStack, decideBackAction(AppTab.Feed, 1, LibraryTab.Feed))
        assertEquals(BackAction.PopStack, decideBackAction(AppTab.Feed, 2, LibraryTab.History))
        assertEquals(BackAction.PopStack, decideBackAction(AppTab.Me, 1, LibraryTab.Feed))
        // 订阅 tab 的发言 / 历史 → 订阅分段；订阅分段 → 板块
        assertEquals(BackAction.ToFeedSegment, decideBackAction(AppTab.Feed, 0, LibraryTab.Posts))
        assertEquals(BackAction.ToFeedSegment, decideBackAction(AppTab.Feed, 0, LibraryTab.History))
        assertEquals(BackAction.ToHomeTab, decideBackAction(AppTab.Feed, 0, LibraryTab.Feed))
        // 我的根 → 板块；板块根 → 系统
        assertEquals(BackAction.ToHomeTab, decideBackAction(AppTab.Me, 0, LibraryTab.Feed))
        assertEquals(BackAction.SystemBack, decideBackAction(AppTab.Home, 0, LibraryTab.Feed))
        assertEquals(BackAction.SystemBack, decideBackAction(AppTab.Home, 0, LibraryTab.Posts))
    }

    /** 我的里的二级页：先逐层回「我的」根，再回板块，最后交系统。 */
    @Test
    fun `我的tab二级页先逐层回我的再回板块`() {
        val nav = AppNavState()
        nav.switchTab(AppTab.Me)
        nav.push(Route.Settings)
        nav.push(Route.Backup)
        assertEquals(AppTab.Me, nav.tab)
        assertEquals(BackAction.PopStack, nav.backAction())
        assertTrue(nav.handleBack())
        assertEquals(Route.Settings, nav.current)
        assertEquals(AppTab.Me, nav.tab)
        assertTrue(nav.handleBack())
        assertNull(nav.current)
        assertEquals(AppTab.Me, nav.tab)
        assertEquals(BackAction.ToHomeTab, nav.backAction())
        assertTrue(nav.handleBack())
        assertEquals(AppTab.Home, nav.tab)
        assertEquals(BackAction.SystemBack, nav.backAction())
        assertFalse(nav.handleBack())
    }

    /** 「我的 → 我的发言」实际落在订阅 tab 的发言分段：先回订阅、再回板块，不额外回「我的」。 */
    @Test
    fun `我的到我的发言返回先回订阅再回板块不回我的`() {
        val nav = AppNavState()
        nav.switchTab(AppTab.Me)
        nav.openLibrary(LibraryTab.Posts)
        assertEquals(AppTab.Feed, nav.tab)
        assertEquals(LibraryTab.Posts, nav.libraryTab)
        assertEquals(BackAction.ToFeedSegment, nav.backAction())
        assertTrue(nav.handleBack())
        assertEquals(LibraryTab.Feed, nav.libraryTab)
        assertEquals(AppTab.Feed, nav.tab)
        assertEquals(BackAction.ToHomeTab, nav.backAction())
        assertTrue(nav.handleBack())
        assertEquals(AppTab.Home, nav.tab)
        assertFalse(nav.tab == AppTab.Me)
    }

    /** 订阅 tab 的历史分段：返回先回订阅分段，同时清掉该段的搜索 / 筛选。 */
    @Test
    fun `订阅tab历史分段回订阅分段`() {
        val nav = AppNavState()
        nav.openLibrary(LibraryTab.History)
        nav.updateLibraryView { busyLibraryView() }
        assertEquals(BackAction.ToFeedSegment, nav.backAction())
        assertTrue(nav.handleBack())
        assertEquals(AppTab.Feed, nav.tab)
        assertEquals(LibraryTab.Feed, nav.libraryTab)
        assertEquals(LibraryViewState(cookieFilter = "cookie-1"), nav.libraryView)
        assertEquals(BackAction.ToHomeTab, nav.backAction())
    }

    /** 从历史分段点开串：先弹串详情栈，回历史仍保留搜索 / 筛选；再返回才回订阅分段、再回板块。 */
    @Test
    fun `从历史打开串先弹栈再回订阅分段再回板块`() {
        val nav = AppNavState()
        nav.openLibrary(LibraryTab.History)
        nav.updateLibraryView { busyLibraryView() }
        nav.openThread(42, "T", 4, "f")
        assertEquals(BackAction.PopStack, nav.backAction())
        assertTrue(nav.handleBack())
        assertNull(nav.current)
        assertEquals(LibraryTab.History, nav.libraryTab)
        assertEquals(busyLibraryView(), nav.libraryView)
        assertEquals(BackAction.ToFeedSegment, nav.backAction())
        assertTrue(nav.handleBack())
        assertEquals(LibraryTab.Feed, nav.libraryTab)
        assertEquals(LibraryViewState(cookieFilter = "cookie-1"), nav.libraryView)
        assertEquals(BackAction.ToHomeTab, nav.backAction())
    }

    /** 板块 tab 根：交回系统，不消费返回。 */
    @Test
    fun `板块根返回交系统`() {
        val nav = AppNavState()
        assertEquals(AppTab.Home, nav.tab)
        assertTrue(nav.stack.isEmpty())
        assertEquals(BackAction.SystemBack, nav.backAction())
        assertFalse(nav.canGoBack())
        assertFalse(nav.handleBack())
        assertEquals(AppTab.Home, nav.tab)
        assertTrue(nav.stack.isEmpty())
    }

    /** BackHandler 的启用条件：所有可回退层级都启用，只有板块根交系统。 */
    @Test
    fun `所有可回退层级都启用BackHandler而板块根交系统`() {
        val nav = AppNavState()
        assertFalse(nav.canGoBack()) // 板块根
        nav.openLibrary(LibraryTab.Posts)
        assertTrue(nav.canGoBack()) // 订阅 tab 的发言分段
        nav.selectLibraryTab(LibraryTab.Feed)
        assertTrue(nav.canGoBack()) // 订阅分段
        nav.switchTab(AppTab.Me)
        assertTrue(nav.canGoBack()) // 我的根
        nav.push(Route.Settings)
        assertTrue(nav.canGoBack()) // 我的二级页
        nav.switchTab(AppTab.Home)
        assertFalse(nav.canGoBack()) // 回到板块根 → 交系统
    }

    /** 双栏「收起这个串」与单栏系统返回结果一致：都回到保留视图状态的订阅列表。 */
    @Test
    fun `双栏收起与单栏返回都保留订阅视图状态`() {
        fun opened(): AppNavState {
            val nav = AppNavState()
            nav.openLibrary(LibraryTab.Feed)
            nav.updateLibraryView { busyLibraryView() }
            nav.openThread(42, "T", 4, "综合版1")
            return nav
        }
        val single = opened()
        assertTrue(single.canGoBack())
        // 双栏时若有串详情也先弹栈，不直接跳回板块
        assertEquals(BackAction.PopStack, single.backAction())
        assertTrue(single.handleBack()) // 单栏：系统返回 = pop
        val twoPane = opened()
        assertEquals(BackAction.PopStack, twoPane.backAction())
        twoPane.clearStack() // 双栏：右上角「收起这个串」

        assertNull(single.current)
        assertNull(twoPane.current)
        assertEquals(AppTab.Feed, single.tab)
        assertEquals(AppTab.Feed, twoPane.tab)
        assertEquals(LibraryTab.Feed, single.libraryTab)
        assertEquals(LibraryTab.Feed, twoPane.libraryTab)
        assertEquals(busyLibraryView(), single.libraryView)
        assertEquals(busyLibraryView(), twoPane.libraryView)
        // 回到列表后的下一层返回仍一致：订阅分段 → 板块
        assertEquals(BackAction.ToHomeTab, single.backAction())
        assertEquals(BackAction.ToHomeTab, twoPane.backAction())
    }

    // ------------------------------------------------ 1.3.19 #8：位置锚点纯函数

    /** 离开列表时记录：首条可见串 id + 偏移 + 当前筛选结果里的上下相邻串。 */
    @Test
    fun `记录锚点含首条可见串偏移与上下相邻串`() {
        val ids = listOf(10L, 20L, 30L)
        assertEquals(
            FeedListAnchor(20L, 35, nextTid = 30L, prevTid = 10L),
            captureFeedAnchor(ids, firstVisibleTid = 20L, offsetPx = 35),
        )
        assertEquals(
            FeedListAnchor(10L, 0, nextTid = 20L, prevTid = null),
            captureFeedAnchor(ids, firstVisibleTid = 10L, offsetPx = 0),
        )
        assertEquals(
            FeedListAnchor(30L, 12, nextTid = null, prevTid = 20L),
            captureFeedAnchor(ids, firstVisibleTid = 30L, offsetPx = 12),
        )
        // 负偏移按 0（不能把锚点串顶到视口上方）
        assertEquals(
            FeedListAnchor(20L, 0, nextTid = 30L, prevTid = 10L),
            captureFeedAnchor(ids, firstVisibleTid = 20L, offsetPx = -8),
        )
        // 没有可见串 / 可见串已不在当前筛选结果里：不记录脏锚点
        assertNull(captureFeedAnchor(ids, firstVisibleTid = 99L, offsetPx = 10))
        assertNull(captureFeedAnchor(ids, firstVisibleTid = null, offsetPx = 10))
        assertNull(captureFeedAnchor(emptyList(), firstVisibleTid = 10L, offsetPx = 10))
    }

    /** 原锚点串仍在当前列表：按 id 定位并沿用离开时的偏移（不是旧数字下标）。 */
    @Test
    fun `锚点仍在时按id恢复原偏移`() {
        val anchor = FeedListAnchor(20L, 35, nextTid = 30L, prevTid = 10L)
        val ids = listOf(10L, 20L, 30L)
        val plan = planFeedRestore(anchor, ids)
        assertEquals(FeedRestoreKind.Anchor, plan.kind)
        assertEquals(1, plan.threadIndex)
        assertEquals(20L, ids[plan.threadIndex])
        assertEquals(35, plan.offsetPx)
    }

    /** 刷新导致顺序变化：只要锚点串还在，就跟随它的新 id 位置，不认旧下标。 */
    @Test
    fun `刷新重排后锚点仍在时跟随id`() {
        val anchor = FeedListAnchor(20L, 35, nextTid = 30L, prevTid = 10L)
        val ids = listOf(30L, 20L, 10L)
        val plan = planFeedRestore(anchor, ids)
        assertEquals(FeedRestoreKind.Anchor, plan.kind)
        assertEquals(20L, ids[plan.threadIndex])
        assertEquals(1, plan.threadIndex)
        assertEquals(35, plan.offsetPx)
    }

    /** 原串消失（取消订阅 / 屏蔽 / 删除 / 刷新掉出）：优先落到离开时的下一条可见串。 */
    @Test
    fun `锚点消失时优先下一条可见串`() {
        val anchor = FeedListAnchor(20L, 35, nextTid = 30L, prevTid = 10L)
        val ids = listOf(10L, 30L, 40L)
        val plan = planFeedRestore(anchor, ids)
        assertEquals(FeedRestoreKind.Next, plan.kind)
        assertEquals(30L, ids[plan.threadIndex])
        assertEquals(0, plan.offsetPx)
    }

    /** 下一条也不在：再退到离开时的上一条可见串。 */
    @Test
    fun `下一条也没了时再回上一条可见串`() {
        val anchor = FeedListAnchor(20L, 35, nextTid = 30L, prevTid = 10L)
        val ids = listOf(10L, 40L, 50L)
        val plan = planFeedRestore(anchor, ids)
        assertEquals(FeedRestoreKind.Prev, plan.kind)
        assertEquals(10L, ids[plan.threadIndex])
        assertEquals(0, plan.offsetPx)
    }

    /** 锚点与上下相邻串都不在：回顶部，不落在别的串上。 */
    @Test
    fun `锚点与上下相邻都不在时回顶部`() {
        val anchor = FeedListAnchor(20L, 35, nextTid = 30L, prevTid = 10L)
        val ids = listOf(40L, 50L)
        val plan = planFeedRestore(anchor, ids)
        assertEquals(FeedRestoreKind.Top, plan.kind)
        assertEquals(0, plan.threadIndex)
        assertEquals(0, plan.offsetPx)
    }

    /** 当前列表为空：正常显示空态；本次没记录过锚点：不干预列表位置。 */
    @Test
    fun `当前列表为空正常空态且无锚点不干预列表`() {
        val anchor = FeedListAnchor(20L, 35, nextTid = 30L, prevTid = 10L)
        val empty = planFeedRestore(anchor, emptyList())
        assertEquals(FeedRestoreKind.Empty, empty.kind)
        assertEquals(0, empty.threadIndex)
        assertEquals(0, empty.offsetPx)

        assertEquals(FeedRestoreKind.NoAnchor, planFeedRestore(null, listOf(1L, 2L)).kind)
        assertEquals(FeedRestoreKind.NoAnchor, planFeedRestore(null, emptyList()).kind)
    }

    /** 取消订阅 / 屏蔽后锚点不在：落到下一条串，而不是拿旧下标顶到另一条串。 */
    @Test
    fun `取消订阅后锚点消失不按旧下标顶替`() {
        val before = listOf(10L, 20L, 30L, 40L)
        val anchor = captureFeedAnchor(before, firstVisibleTid = 20L, offsetPx = 24)!!
        // 20 被取消订阅：旧下标 1 现在是 40，但离开时记录的下一条是 30，应落到 30
        val after = listOf(30L, 40L, 50L)
        val plan = planFeedRestore(anchor, after)
        assertEquals(FeedRestoreKind.Next, plan.kind)
        assertEquals(30L, after[plan.threadIndex])
        assertTrue(after[plan.threadIndex] != 40L)
        assertEquals(0, plan.offsetPx)
    }

    /** 所有下标夹在有效范围；lazy 下标要加上头部提示项数，并夹在 totalItemsCount 内。 */
    @Test
    fun `锚点索引夹在有效范围并计入头部提示项`() {
        assertEquals(5, feedLazyIndex(threadIndex = 2, headerCount = 3, totalItemsCount = 10))
        assertEquals(0, feedLazyIndex(threadIndex = -5, headerCount = 0, totalItemsCount = 10))
        assertEquals(0, feedLazyIndex(threadIndex = 0, headerCount = -3, totalItemsCount = 10))
        assertEquals(9, feedLazyIndex(threadIndex = 50, headerCount = 4, totalItemsCount = 10))
        assertEquals(0, feedLazyIndex(threadIndex = 2, headerCount = 3, totalItemsCount = 0))

        val ids = listOf(10L, 20L, 30L)
        val plan = planFeedRestore(FeedListAnchor(20L, 18), ids)
        assertEquals(FeedRestoreKind.Anchor, plan.kind)
        // 2 个头部提示项 + 3 条串 + 1 个 footer = 6 项；锚点在串下标 1 → lazy 下标 3
        assertEquals(3, feedLazyIndex(plan.threadIndex, headerCount = 2, totalItemsCount = 6))
    }

    /** 离开时记下的负偏移（异常值 / 提示条压在上面）按 0 处理，不把串顶到视口上方。 */
    @Test
    fun `负偏移不会把串顶到视口上方`() {
        val anchor = FeedListAnchor(20L, -12, nextTid = 30L, prevTid = 10L)
        val plan = planFeedRestore(anchor, listOf(10L, 20L, 30L))
        assertEquals(FeedRestoreKind.Anchor, plan.kind)
        assertEquals(0, plan.offsetPx)
    }

    // ------------------------------------------------ 1.3.19 审查修订：重算后的恢复目标 / 分类已加载标记

    /** 重算后锚点仍在：目标 = 头部提示数 + 串下标（夹在有效范围），偏移沿用离开时的值。 */
    @Test
    fun `恢复目标在锚点仍在时计入头部提示项与原偏移`() {
        val anchor = FeedListAnchor(20L, 35, nextTid = 30L, prevTid = 10L)
        val ids = listOf(10L, 20L, 30L)
        // 2 个头部提示 + 3 条串 + 1 个 footer；20 在串下标 1 → lazy 下标 3，偏移沿用 35
        assertEquals(
            FeedScrollTarget.ToItem(lazyIndex = 3, offsetPx = 35),
            feedRestoreTarget(anchor, ids, headerCount = 2, listExists = true),
        )
        // 没有头部提示时 lazy 下标就是串下标
        assertEquals(
            FeedScrollTarget.ToItem(lazyIndex = 1, offsetPx = 35),
            feedRestoreTarget(anchor, ids, headerCount = 0, listExists = true),
        )
    }

    /**
     * 审查 P2 回归：进入时初算还是 Anchor，等布局 / 数据变化后原串与上下相邻串都不在了，
     * 重算结果变成 Top —— 必须滚到真正的列表顶部 index 0，不能落到「头部提示之后的第一条串」。
     */
    @Test
    fun `等待布局后锚点落空变成顶部时滚到真正的列表顶部`() {
        val anchor = FeedListAnchor(20L, 35, nextTid = 30L, prevTid = 10L)
        val recomputed = listOf(40L, 50L)
        assertEquals(FeedRestoreKind.Top, planFeedRestore(anchor, recomputed).kind)
        assertEquals(
            FeedScrollTarget.ToItem(lazyIndex = 0, offsetPx = 0),
            feedRestoreTarget(anchor, recomputed, headerCount = 2, listExists = true),
        )
    }

    /** 重算为空 / 没有 LazyColumn / 没有锚点：一律不滚（空列表正常空态，不拿旧下标硬顶）。 */
    @Test
    fun `重算为空或无LazyColumn或无锚点时不滚`() {
        val anchor = FeedListAnchor(20L, 35, nextTid = 30L, prevTid = 10L)
        // 当前筛选结果为空（Empty）：不滚
        assertEquals(
            FeedScrollTarget.None,
            feedRestoreTarget(anchor, emptyList(), headerCount = 2, listExists = true),
        )
        // 没有 LazyColumn（整份订阅为空 / 初始加载中）：有锚点也什么都不滚
        assertEquals(
            FeedScrollTarget.None,
            feedRestoreTarget(anchor, listOf(10L, 20L, 30L), headerCount = 2, listExists = false),
        )
        // 本次进入没有锚点：不干预列表位置
        assertEquals(
            FeedScrollTarget.None,
            feedRestoreTarget(null, listOf(10L, 20L, 30L), headerCount = 2, listExists = true),
        )
        assertEquals(
            FeedScrollTarget.None,
            feedRestoreTarget(null, emptyList(), headerCount = 0, listExists = false),
        )
    }

    /** 重算兜底到下一条 / 上一条：偏移归零，并计入当次头部提示项数。 */
    @Test
    fun `重算兜底到下一条或上一条时偏移归零并计入头部提示`() {
        val anchor = FeedListAnchor(20L, 35, nextTid = 30L, prevTid = 10L)
        // 原串没了，下一条 30 在串下标 1；1 个头部 → lazy 下标 2，旧偏移 35 不沿用
        assertEquals(
            FeedScrollTarget.ToItem(lazyIndex = 2, offsetPx = 0),
            feedRestoreTarget(anchor, listOf(10L, 30L, 40L), headerCount = 1, listExists = true),
        )
        // 下一条也没了，上一条 10 在串下标 0；无头部 → lazy 下标 0
        assertEquals(
            FeedScrollTarget.ToItem(lazyIndex = 0, offsetPx = 0),
            feedRestoreTarget(anchor, listOf(10L, 40L), headerCount = 0, listExists = true),
        )
    }

    /**
     * 审查 P2 回归：分类「已至少收到一次（含空表）」的标志在路由之上。
     * 冷启动首帧还没收到分类数据时不误判有效分类；首次收到空表即置位，之后自建分类全删光
     * 也不会退回「未读出」，已删分类 id 能回「全部」。
     */
    @Test
    fun `分类首次收到空表即置位且不会退回未读出`() {
        val data = LibraryDataState()
        assertFalse(data.groupsLoaded)
        assertTrue(data.subGroups.isEmpty())
        // 还没收到分类数据（空表都没收到）：有效恢复分类不能被误判
        assertEquals("g1", effectiveGroupFilter("g1", emptyList(), data.groupsLoaded))
        // 首次真正收到分类列表（这次是空表）→ 置位
        data.onGroupsReceived(emptyList())
        assertTrue(data.groupsLoaded)
        assertTrue(data.subGroups.isEmpty())
        // 单栏返回 / 重新组合之后同一个 data 仍保持已读出：旧分类 id 回「全部」，不会卡住
        assertEquals(
            GROUP_ALL,
            effectiveGroupFilter("deleted-group", data.subGroups.map { it.id }, data.groupsLoaded),
        )
    }

    /** 分类数据收到后的归一化：未读出时保持原值，已读出后已删分类回「全部」，系统分类永远有效。 */
    @Test
    fun `分类归一化在未读出时保持且已读出后已删分类回全部`() {
        val stale = LibraryViewState(groupFilter = "deleted-group")
        // 分类数据还没读出：保持原值，不能误打回全部
        assertEquals(
            "deleted-group",
            stale.settleGroupFilter(emptyList(), groupsLoaded = false).groupFilter,
        )
        // 已读出且分类表为空：已删分类回「全部」
        assertEquals(
            GROUP_ALL,
            stale.settleGroupFilter(emptyList(), groupsLoaded = true).groupFilter,
        )
        // 分类仍存在：保持
        assertEquals(
            "g1",
            LibraryViewState(groupFilter = "g1")
                .settleGroupFilter(listOf("g1", "g2"), groupsLoaded = true).groupFilter,
        )
        // 三个系统分类永远有效
        assertEquals(
            GROUP_ALL,
            LibraryViewState(groupFilter = GROUP_ALL)
                .settleGroupFilter(emptyList(), groupsLoaded = true).groupFilter,
        )
        assertEquals(
            GROUP_DEFAULT,
            LibraryViewState(groupFilter = GROUP_DEFAULT)
                .settleGroupFilter(emptyList(), groupsLoaded = true).groupFilter,
        )
        assertEquals(
            GROUP_MUTED,
            LibraryViewState(groupFilter = GROUP_MUTED)
                .settleGroupFilter(emptyList(), groupsLoaded = true).groupFilter,
        )
    }

    // ---------------------------------------------------------------- #1 单栏串详情第二栏（计数 / 页码 / 载入上一页）

    /**
     * 按已确认的 `紧凑顶栏-v2.png` 标定的 12sp 文字宽度（dp）近似值。
     * 仅用于第二栏档位决策的纯函数测试；真实宽度由 Composable 侧 TextMeasurer 量出后传入。
     */
    private fun compactBarWidths(scale: Float = 1f) = CompactReplyBarWidths(
        earlierFull = 61f * scale,
        earlierShort = 35f * scale,
        pageFull = 63f * scale,
        pageShort = 32f * scale,
        pageCurrent = 10f * scale,
        countFull = 125f * scale,
        countShort = 61f * scale,
        loadingText = 64f * scale,
    )

    private fun compactPlan(
        width: Float,
        scale: Float = 1f,
        hasEarlier: Boolean = true,
        hasPage: Boolean = true,
        loading: Boolean = false,
        widths: CompactReplyBarWidths = compactBarWidths(scale),
    ) = planCompactReplyBar(
        availableWidthDp = width,
        widths = widths,
        hasEarlier = hasEarlier,
        hasPage = hasPage,
        loading = loading,
        effectiveFontScale = scale,
    )

    @Test
    fun `单栏第二栏常规字号在 320 到 480dp 全部完整显示`() {
        listOf(320f, 360f, 390f, 411f, 480f).forEach { width ->
            val plan = compactPlan(width)
            assertEquals("width=$width earlier", CompactEarlierDisplay.FULL, plan.earlier)
            assertEquals("width=$width page", CompactPageDisplay.FULL, plan.page)
            assertEquals("width=$width count", CompactCountDisplay.FULL, plan.count)
            // 320dp 是最紧的常规宽度：完整方案仍必须放得下（含左右 8dp 与组间距）。
            val content = compactReplyBarContentWidth(
                plan, compactBarWidths(), hasEarlier = true, hasPage = true, loading = false,
            )
            assertTrue(
                "width=$width content=$content",
                content <= width - 2f * CompactReplyBarMetrics.SIDE_PADDING_DP,
            )
        }
        // 85% 字号更宽裕，同样保持完整文案。
        val small = compactPlan(390f, scale = 0.85f)
        assertEquals(CompactEarlierDisplay.FULL, small.earlier)
        assertEquals(CompactPageDisplay.FULL, small.page)
        assertEquals(CompactCountDisplay.FULL, small.count)
    }

    @Test
    fun `单栏第二栏大字号先缩短计数且 480dp 保留完整页码与上一页`() {
        // 480dp / 160%：与已确认视觉一致 —— 上一页、页码全称，只把计数缩成「38 / 228 条」。
        val wide = compactPlan(480f, scale = 1.6f)
        assertEquals(CompactEarlierDisplay.FULL, wide.earlier)
        assertEquals(CompactPageDisplay.FULL, wide.page)
        assertEquals(CompactCountDisplay.SHORT, wide.count)

        // 320dp / 160%：与已确认视觉一致 —— 「上一页 / 3 / 12 / 38 / 228 条」。
        val narrow = compactPlan(320f, scale = 1.6f)
        assertEquals(CompactEarlierDisplay.SHORT, narrow.earlier)
        assertEquals(CompactPageDisplay.SHORT, narrow.page)
        assertEquals(CompactCountDisplay.SHORT, narrow.count)
        val narrowContent = compactReplyBarContentWidth(
            narrow, compactBarWidths(1.6f), hasEarlier = true, hasPage = true, loading = false,
        )
        assertTrue(narrowContent <= 320f - 16f)

        // 600–839dp 的侧栏 + 单栏（可用宽约 520dp）在 160% 下空间足够，三项都保留全称。
        val rail = compactPlan(520f, scale = 1.6f)
        assertEquals(CompactEarlierDisplay.FULL, rail.earlier)
        assertEquals(CompactPageDisplay.FULL, rail.page)
        assertEquals(CompactCountDisplay.FULL, rail.count)

        // 系统大字叠加（应用 160% × 系统 1.5 = 2.4）在 320dp 进入极端退让，不裁切、不撑第三行。
        val huge = compactPlan(320f, scale = 2.4f)
        assertEquals(CompactEarlierDisplay.ICON, huge.earlier)
        assertEquals(CompactPageDisplay.CURRENT, huge.page)
        assertEquals(CompactCountDisplay.HIDDEN, huge.count)
        val hugeContent = compactReplyBarContentWidth(
            huge, compactBarWidths(2.4f), hasEarlier = true, hasPage = true, loading = false,
        )
        assertTrue(hugeContent <= 320f - 16f)
    }

    @Test
    fun `单栏第二栏按计数页码上一页顺序逐级退让`() {
        // 常规档内容宽（可用宽 = 屏宽 - 16dp；两组间距 6dp）：
        //   完整 289 / 短计数 225 / 短页码 194 / 上一页 169 / 极端 80。
        val shortCount = compactPlan(250f)
        assertEquals(CompactEarlierDisplay.FULL, shortCount.earlier)
        assertEquals(CompactPageDisplay.FULL, shortCount.page)
        assertEquals(CompactCountDisplay.SHORT, shortCount.count)

        val shortPage = compactPlan(230f)
        assertEquals(CompactEarlierDisplay.FULL, shortPage.earlier)
        assertEquals(CompactPageDisplay.SHORT, shortPage.page)
        assertEquals(CompactCountDisplay.SHORT, shortPage.count)

        val shortEarlier = compactPlan(200f)
        assertEquals(CompactEarlierDisplay.SHORT, shortEarlier.earlier)
        assertEquals(CompactPageDisplay.SHORT, shortEarlier.page)
        assertEquals(CompactCountDisplay.SHORT, shortEarlier.count)

        val extreme = compactPlan(180f)
        assertEquals(CompactEarlierDisplay.ICON, extreme.earlier)
        assertEquals(CompactPageDisplay.CURRENT, extreme.page)
        assertEquals(CompactCountDisplay.HIDDEN, extreme.count)
        val extremeContent = compactReplyBarContentWidth(
            extreme, compactBarWidths(), hasEarlier = true, hasPage = true, loading = false,
        )
        assertTrue(extremeContent <= 180f - 16f)
    }

    @Test
    fun `单栏第二栏起始页为一时不显示上一页入口`() {
        val wide = compactPlan(320f, hasEarlier = false)
        assertEquals(CompactEarlierDisplay.NONE, wide.earlier)
        assertEquals(CompactPageDisplay.FULL, wide.page)
        assertEquals(CompactCountDisplay.FULL, wide.count)

        val tight = compactPlan(200f, hasEarlier = false)
        assertEquals(CompactEarlierDisplay.NONE, tight.earlier)
        assertEquals(CompactPageDisplay.FULL, tight.page)
        assertEquals(CompactCountDisplay.SHORT, tight.count)

        // 入口是否出现只由 startPage > 1 决定；文案给出的是要载入的 N-1 页。
        assertEquals("载入第 1 页", compactEarlierText(2, CompactEarlierDisplay.FULL))
        assertEquals("载入第 2 页", compactEarlierText(3, CompactEarlierDisplay.FULL))
    }

    @Test
    fun `单页串第二栏只保留计数不显示 1 比 1 页码`() {
        val plan = compactPlan(360f, hasEarlier = false, hasPage = false)
        assertEquals(CompactEarlierDisplay.NONE, plan.earlier)
        assertEquals(CompactPageDisplay.NONE, plan.page)
        assertEquals(CompactCountDisplay.FULL, plan.count)
        // 单页没有页码入口，因此也不会生成「1 / 1」。
        assertEquals("", compactPageText(1, 1, plan.page))
        assertEquals("已载入 12 / 12 条回应", compactCountText(12, 12, plan.count))

        // 极窄 / 超大字时计数也允许缩短，但绝不冒出页码。
        val tight = compactPlan(120f, scale = 2f, hasEarlier = false, hasPage = false)
        assertEquals(CompactPageDisplay.NONE, tight.page)
        assertEquals(CompactCountDisplay.SHORT, tight.count)
        assertEquals("12 / 12 条", compactCountText(12, 12, tight.count))
        // 读屏仍拿到完整计数文案。
        assertEquals("已载入 12 / 12 条回应", compactFullCountText(12, 12))
    }

    @Test
    fun `单页边界但起始页大于一时仍保留载入上一页且不显示页码`() {
        // 历史阅读位置停在已消失的第 3 页时，totalPages 可能暂时算成 1：
        // 此时不能丢「载入第 2 页」，也不能冒出第 1 / 1 页。
        val wide = compactPlan(320f, hasEarlier = true, hasPage = false)
        assertEquals(CompactEarlierDisplay.FULL, wide.earlier)
        assertEquals(CompactPageDisplay.NONE, wide.page)
        assertEquals(CompactCountDisplay.FULL, wide.count)
        assertEquals("载入第 2 页", compactEarlierText(3, wide.earlier))

        // 很窄时仍逐级退让，但不能把上一页入口直接吞掉。
        val tight = compactPlan(150f, hasEarlier = true, hasPage = false)
        assertEquals(CompactEarlierDisplay.SHORT, tight.earlier)
        assertEquals(CompactPageDisplay.NONE, tight.page)
        assertEquals(CompactCountDisplay.SHORT, tight.count)
        val extreme = compactPlan(80f, hasEarlier = true, hasPage = false)
        assertEquals(CompactEarlierDisplay.ICON, extreme.earlier)
        assertEquals(CompactPageDisplay.NONE, extreme.page)
        assertEquals(CompactCountDisplay.HIDDEN, extreme.count)
    }

    @Test
    fun `加载时第二栏右侧显示正在载入且读屏仍带完整计数`() {
        val plan = compactPlan(320f, loading = true)
        // 加载中的「正在载入…」比完整计数短，320dp 仍保留完整上一页与页码。
        assertEquals(CompactEarlierDisplay.FULL, plan.earlier)
        assertEquals(CompactPageDisplay.FULL, plan.page)
        // 极端退让时 loading 文本也省略，但页码入口的读屏描述里带上加载状态与完整计数。
        val extreme = compactPlan(80f, loading = true)
        assertEquals(CompactCountDisplay.HIDDEN, extreme.count)
        assertEquals(
            "第 3 页，共 12 页，点按打开跳页；正在载入，已载入 38 / 228 条回应",
            compactPageContentDescription(
                3, 12, "已载入 38 / 228 条回应", includeCount = true, loading = true,
            ),
        )
        assertEquals(
            "正在载入，已载入 38 / 228 条回应",
            compactLoadingDescription("已载入 38 / 228 条回应"),
        )
    }

    @Test
    fun `单栏第二栏文案与读屏口径`() {
        assertEquals("已载入 38 / 228 条回应", compactCountText(38, 228, CompactCountDisplay.FULL))
        assertEquals("38 / 228 条", compactCountText(38, 228, CompactCountDisplay.SHORT))
        assertEquals("", compactCountText(38, 228, CompactCountDisplay.HIDDEN))

        assertEquals("第 3 / 12 页", compactPageText(3, 12, CompactPageDisplay.FULL))
        assertEquals("3 / 12", compactPageText(3, 12, CompactPageDisplay.SHORT))
        assertEquals("3", compactPageText(3, 12, CompactPageDisplay.CURRENT))
        assertEquals("", compactPageText(3, 12, CompactPageDisplay.NONE))

        assertEquals("载入第 2 页", compactEarlierText(3, CompactEarlierDisplay.FULL))
        assertEquals("上一页", compactEarlierText(3, CompactEarlierDisplay.SHORT))
        assertEquals("", compactEarlierText(3, CompactEarlierDisplay.ICON))
        assertEquals("载入第 2 页", compactEarlierDescription(3))

        // 常规：页码入口的读屏目标；可见计数完整时不重复念计数。
        assertEquals(
            "第 3 页，共 12 页，点按打开跳页",
            compactPageContentDescription(
                3, 12, "已载入 38 / 228 条回应", includeCount = false, loading = false,
            ),
        )
        // 极端省略计数：完整计数并入页码入口的读屏描述，读屏仍能听到完整计数。
        assertEquals(
            "第 3 页，共 12 页，点按打开跳页；已载入 38 / 228 条回应",
            compactPageContentDescription(
                3, 12, "已载入 38 / 228 条回应", includeCount = true, loading = false,
            ),
        )
        assertEquals("正在载入…", COMPACT_LOADING_TEXT)
    }

    @Test
    fun `单栏第二栏长计数在 320dp 优先缩短计数而保留页码与上一页`() {
        // 四位数计数（如 1234 / 5678 条）在 320dp 放不下完整文案。
        val widths = compactBarWidths().copy(countFull = 200f, countShort = 110f)
        val plan = compactPlan(320f, widths = widths)
        assertEquals(CompactEarlierDisplay.FULL, plan.earlier)
        assertEquals(CompactPageDisplay.FULL, plan.page)
        assertEquals(CompactCountDisplay.SHORT, plan.count)
        // 再窄（280dp），也是继续缩短页码，而不是把触控区压扁。
        val tighter = compactPlan(280f, widths = widths)
        assertEquals(CompactPageDisplay.SHORT, tighter.page)
        assertEquals(CompactEarlierDisplay.FULL, tighter.earlier)
        assertEquals(CompactCountDisplay.SHORT, tighter.count)
    }

    @Test
    fun `单栏第二栏可用宽度极小或为负时不崩溃并落到极端档`() {
        val zero = compactPlan(0f)
        assertEquals(CompactEarlierDisplay.ICON, zero.earlier)
        assertEquals(CompactPageDisplay.CURRENT, zero.page)
        assertEquals(CompactCountDisplay.HIDDEN, zero.count)

        val negative = compactPlan(-20f)
        assertEquals(CompactEarlierDisplay.ICON, negative.earlier)
        assertEquals(CompactPageDisplay.CURRENT, negative.page)
        assertEquals(CompactCountDisplay.HIDDEN, negative.count)

        // 单页仍保留计数（视觉缩短），不会为了塞页码而崩溃。
        val single = compactPlan(0f, hasEarlier = false, hasPage = false)
        assertEquals(CompactPageDisplay.NONE, single.page)
        assertEquals(CompactCountDisplay.SHORT, single.count)
    }

    @Test
    fun `单栏第二栏度量常量保持 48dp 触控与 8dp 边距`() {
        assertEquals(8f, CompactReplyBarMetrics.SIDE_PADDING_DP, 0.001f)
        assertEquals(48f, CompactReplyBarMetrics.EARLIER_MIN_WIDTH_DP, 0.001f)
        assertEquals(48f, CompactReplyBarMetrics.ICON_WIDTH_DP, 0.001f)
        // 极端档的内容宽 = 48dp 箭头 + 6dp 间距 + 当前页底衬（10dp 文字 + 16dp 内边距）。
        val width = compactReplyBarContentWidth(
            CompactReplyBarPlan(
                CompactEarlierDisplay.ICON,
                CompactPageDisplay.CURRENT,
                CompactCountDisplay.HIDDEN,
            ),
            compactBarWidths(),
            hasEarlier = true,
            hasPage = true,
            loading = false,
        )
        assertEquals(48f + 6f + 10f + 16f, width, 0.001f)
    }

    // ---------------------------------------------------------------- 下一版本 #7：引用撤销与退出确认

    @Test
    fun `引用插入在正文中间按光标插入并保存完整快照`() {
        val store = ReplyDraftStore()
        val original = TextFieldValue("前文后文", TextRange(2))
        store.setText(7L, original)
        val undo = store.insertQuote(7L, 12L)

        val after = store.get(7L)
        // 非行首补一个空格：沿用 insertAtCursor 的既有插入动作，不强行挪到开头
        assertEquals("前文 >>No.12\n后文", after.text.text)
        assertEquals(2 + " >>No.12\n".length, after.text.selection.start)
        assertEquals(12L, undo.quotedId)
        assertEquals("前文后文", undo.snapshot.text)
        assertEquals(TextRange(2), undo.snapshot.selection)
        assertTrue(after.quoteUndo.stillValid(after.text))
    }

    @Test
    fun `引用插入保留原选区_撤销逐字恢复正文与选区`() {
        val store = ReplyDraftStore()
        val original = TextFieldValue("abcdef", TextRange(1, 4))
        store.setText(1L, original)
        store.insertQuote(1L, 7L)
        assertEquals("a >>No.7\nef", store.get(1L).text.text)
        assertEquals(1 + " >>No.7\n".length, store.get(1L).text.selection.start)

        assertTrue(store.undoQuote(1L))
        val restored = store.get(1L)
        assertEquals("abcdef", restored.text.text)
        assertEquals(TextRange(1, 4), restored.text.selection)
        assertNull(restored.quoteUndo)
    }

    @Test
    fun `引用插入在开头与末尾时撤销都恢复原光标`() {
        val head = ReplyDraftStore()
        head.setText(3L, TextFieldValue("abc", TextRange(0)))
        head.insertQuote(3L, 5L)
        assertEquals(">>No.5\nabc", head.get(3L).text.text)
        assertTrue(head.undoQuote(3L))
        assertEquals("abc", head.get(3L).text.text)
        assertEquals(TextRange(0), head.get(3L).text.selection)

        val tail = ReplyDraftStore()
        tail.setText(4L, TextFieldValue("abc", TextRange(3)))
        tail.insertQuote(4L, 9L)
        assertEquals("abc >>No.9\n", tail.get(4L).text.text)
        assertTrue(tail.undoQuote(4L))
        assertEquals("abc", tail.get(4L).text.text)
        assertEquals(TextRange(3), tail.get(4L).text.selection)
    }

    @Test
    fun `撤销快照只在正文未变时有效_只移动光标不算改正文`() {
        val original = TextFieldValue("甲乙", TextRange(1))
        val (inserted, undo) = quoteWithUndo(original, 42L)
        assertTrue(undo.stillValid(inserted))
        assertNotNull(undo.restoreIfStillValid(inserted))
        assertTrue(undo.stillValid(inserted.copy(selection = TextRange(0))))

        val edited = inserted.copy(text = inserted.text + "丙")
        assertFalse(undo.stillValid(edited))
        assertNull(undo.restoreIfStillValid(edited))
        assertNull(undo.afterBodyChange(inserted, edited))
        assertEquals(undo, undo.afterBodyChange(inserted, inserted.copy(selection = TextRange(0))))
    }

    @Test
    fun `仅移动光标或改名字标题不使引用撤销失效`() {
        val store = ReplyDraftStore()
        store.setText(2L, TextFieldValue("正文", TextRange(2)))
        store.insertQuote(2L, 8L)
        val inserted = store.get(2L).text
        store.setText(2L, inserted.copy(selection = TextRange(0)))
        store.setName(2L, "名字")
        store.setTitle(2L, "标题")
        assertNotNull(store.get(2L).quoteUndo)
        assertTrue(store.undoQuote(2L))
        assertEquals("正文", store.get(2L).text.text)
        assertEquals(TextRange(2), store.get(2L).text.selection)
    }

    @Test
    fun `输入后旧引用撤销立即失效且不吞掉后续输入`() {
        val store = ReplyDraftStore()
        store.setText(5L, TextFieldValue("原文", TextRange(2)))
        store.insertQuote(5L, 11L)
        val inserted = store.get(5L).text
        val typed = inserted.copy(
            text = inserted.text + "后来打的字",
            selection = TextRange(inserted.text.length + "后来打的字".length),
        )
        store.setText(5L, typed)
        assertNull(store.get(5L).quoteUndo)
        assertFalse(store.undoQuote(5L))
        assertEquals(typed.text, store.get(5L).text.text)
        assertTrue(store.get(5L).text.text.endsWith("后来打的字"))
    }

    @Test
    fun `删除后旧引用撤销立即失效_改回原样也不复活`() {
        val store = ReplyDraftStore()
        store.setText(6L, TextFieldValue("待引用", TextRange(3)))
        store.insertQuote(6L, 13L)
        val inserted = store.get(6L).text
        val deleted = inserted.copy(
            text = inserted.text.dropLast(1),
            selection = TextRange(inserted.text.length - 1),
        )
        store.setText(6L, deleted)
        assertNull(store.get(6L).quoteUndo)
        assertFalse(store.undoQuote(6L))
        // 即使随后正文又变回插入后的样子，旧快照也不复活、不会覆盖中间改动
        store.setText(6L, inserted)
        assertNull(store.get(6L).quoteUndo)
        assertFalse(store.undoQuote(6L))
        assertEquals(inserted.text, store.get(6L).text.text)
    }

    @Test
    fun `粘贴使旧引用撤销失效`() {
        val store = ReplyDraftStore()
        store.setText(7L, TextFieldValue("AB", TextRange(1)))
        store.insertQuote(7L, 21L)
        val inserted = store.get(7L).text
        // 在末尾的 B 前粘入一段文字：正文长度与内容都发生变化
        val pasted = TextFieldValue(
            inserted.text.replace("B", "粘贴B"),
            TextRange(inserted.text.length),
        )
        store.setText(7L, pasted)
        assertNull(store.get(7L).quoteUndo)
        assertFalse(store.undoQuote(7L))
        assertEquals(pasted.text, store.get(7L).text.text)
    }

    @Test
    fun `再次引用会替换快照_撤销只回到第二次引用之前`() {
        val store = ReplyDraftStore()
        store.setText(8L, TextFieldValue("正文", TextRange(2)))
        store.insertQuote(8L, 100L)
        val afterFirst = store.get(8L).text
        store.insertQuote(8L, 200L)
        assertEquals(200L, store.get(8L).quoteUndo?.quotedId)

        assertTrue(store.undoQuote(8L))
        val restored = store.get(8L)
        assertEquals(afterFirst.text, restored.text.text)
        assertEquals(afterFirst.selection, restored.text.selection)
        assertTrue(restored.text.text.contains("No.100"))
        assertFalse(restored.text.text.contains("No.200"))
        // 只撤销一次：再点不会把第一次引用也撤掉
        assertFalse(store.undoQuote(8L))
        assertEquals(afterFirst.text, store.get(8L).text.text)
    }

    @Test
    fun `输入后再引用不会用旧快照覆盖后续输入`() {
        val store = ReplyDraftStore()
        store.setText(9L, TextFieldValue("A", TextRange(1)))
        store.insertQuote(9L, 1L)
        val afterFirst = store.get(9L).text
        val typed = afterFirst.copy(
            text = afterFirst.text + "B",
            selection = TextRange(afterFirst.text.length + 1),
        )
        store.setText(9L, typed)
        store.insertQuote(9L, 2L)
        assertTrue(store.undoQuote(9L))
        val restored = store.get(9L).text
        assertEquals(typed.text, restored.text)
        assertEquals(typed.selection, restored.selection)
        assertTrue(restored.text.contains("B"))
        assertTrue(restored.text.contains("No.1"))
        assertFalse(restored.text.contains("No.2"))
    }

    @Test
    fun `发送成功清空草稿后引用撤销快照不复活`() {
        val store = ReplyDraftStore()
        store.setText(10L, TextFieldValue("要发的正文", TextRange(5)))
        store.insertQuote(10L, 33L)
        store.setName(10L, "甲")
        store.setTitle(10L, "标题")
        store.clear(10L) // 发送成功后的清理
        val draft = store.get(10L)
        assertEquals("", draft.text.text)
        assertNull(draft.quoteUndo)
        assertEquals("", draft.name)
        assertEquals("", draft.title)
        assertFalse(store.undoQuote(10L))
        assertEquals("", store.get(10L).text.text)
    }

    @Test
    fun `退出确认_继续写保留正文与撤销快照`() {
        val store = ReplyDraftStore()
        store.setText(20L, TextFieldValue("写一半", TextRange(3)))
        store.insertQuote(20L, 5L)
        val before = store.get(20L).text
        val result = store.applyReplyExit(20L, ReplyExitAction.ContinueEditing)
        assertFalse(result.closeEditor)
        assertFalse(result.dialogOpen)
        assertNull(result.copiedText)
        assertEquals(before, store.get(20L).text)
        assertNotNull(store.get(20L).quoteUndo)
        assertTrue(store.undoQuote(20L))
    }

    @Test
    fun `退出确认_复制内容不动草稿也不关编辑器`() {
        val store = ReplyDraftStore()
        store.setText(21L, TextFieldValue("复制我", TextRange(3)))
        store.insertQuote(21L, 6L)
        val before = store.get(21L)
        val result = store.applyReplyExit(21L, ReplyExitAction.CopyContent)
        assertEquals(before.text.text, result.copiedText)
        assertFalse(result.closeEditor)
        assertFalse(result.dialogOpen)
        assertEquals(before, store.get(21L))
        assertNotNull(store.get(21L).quoteUndo)
    }

    @Test
    fun `退出确认_收起保留草稿与撤销快照以便再打开撤销`() {
        val store = ReplyDraftStore()
        store.setText(22L, TextFieldValue("保留我", TextRange(3)))
        store.insertQuote(22L, 7L)
        val before = store.get(22L)
        val result = store.applyReplyExit(22L, ReplyExitAction.KeepDraft)
        assertTrue(result.closeEditor)
        assertFalse(result.dialogOpen)
        assertNull(result.copiedText)
        assertEquals(before, store.get(22L))
        assertNotNull(store.get(22L).quoteUndo)
        assertTrue(store.undoQuote(22L))
    }

    @Test
    fun `退出确认_不保留清空正文与撤销快照并退出_名字标题保留`() {
        val store = ReplyDraftStore()
        store.setText(23L, TextFieldValue("不要了", TextRange(3)))
        store.insertQuote(23L, 8L)
        store.setName(23L, "甲")
        store.setTitle(23L, "标题")
        val result = store.applyReplyExit(23L, ReplyExitAction.DiscardDraft)
        assertTrue(result.closeEditor)
        assertFalse(result.dialogOpen)
        assertEquals("", result.state.text.text)
        assertNull(result.state.quoteUndo)
        val reopened = store.get(23L)
        assertEquals("", reopened.text.text)
        assertNull(reopened.quoteUndo)
        assertEquals("甲", reopened.name)
        assertEquals("标题", reopened.title)
        assertFalse(store.undoQuote(23L))
        assertEquals("", store.get(23L).text.text)
    }

    @Test
    fun `退出四动作纯状态转移`() {
        val text = TextFieldValue("abc", TextRange(1))
        val undo = quoteWithUndo(text, 1L).second
        val state = ReplyDraftTextState(text, undo)

        val cont = replyExitResult(ReplyExitAction.ContinueEditing, state)
        assertFalse(cont.closeEditor)
        assertNull(cont.copiedText)
        assertEquals(state, cont.state)

        val copy = replyExitResult(ReplyExitAction.CopyContent, state)
        assertEquals("abc", copy.copiedText)
        assertFalse(copy.closeEditor)
        assertEquals(state, copy.state)

        val keep = replyExitResult(ReplyExitAction.KeepDraft, state)
        assertTrue(keep.closeEditor)
        assertNull(keep.copiedText)
        assertEquals(state, keep.state)

        val discard = replyExitResult(ReplyExitAction.DiscardDraft, state)
        assertTrue(discard.closeEditor)
        assertNull(discard.copiedText)
        assertEquals(ReplyDraftTextState(), discard.state)
    }

    @Test
    fun `退出拦截_空正文不弹_有字或有图才弹_发送中不拦`() {
        assertFalse(replyExitNeedsConfirm(""))
        assertFalse(replyExitNeedsConfirm("  \n"))
        assertTrue(replyExitNeedsConfirm("有字"))
        assertTrue(replyExitNeedsConfirm("", hasImage = true))
        assertTrue(replyExitNeedsConfirm("有字", hasImage = true))
        assertFalse(replyExitNeedsConfirm("有字", submitting = true))
        assertFalse(replyExitNeedsConfirm("", hasImage = true, submitting = true))
    }

    @Test
    fun `短回应与长回复共用同一套退出确认文案`() {
        assertEquals("回应还没发出", REPLY_EXIT_TITLE)
        assertEquals("继续写", REPLY_EXIT_CONTINUE)
        assertEquals("复制内容", REPLY_EXIT_COPY)
        assertEquals("收起", REPLY_EXIT_KEEP)
        assertEquals("不保留", REPLY_EXIT_DISCARD)
        assertTrue(REPLY_EXIT_BODY.contains("只在本次运行内保留"))
        assertTrue(REPLY_EXIT_BODY.contains("已选的图片也不随草稿保存"))
        // 不承诺跨重启恢复
        assertFalse(REPLY_EXIT_BODY.contains("下次点"))
    }

    @Test
    fun `长按落点在楼号范围内才复制串号`() {
        val parent = Rect(0f, 100f, 900f, 260f)
        val no = Rect(16f, 220f, 84f, 240f)
        assertTrue(isLongPressOnNo(parent, no, Offset(20f, 125f))) // 根坐标 (20, 225)
        assertTrue(isLongPressOnNo(parent, no, Offset(16f, 120f))) // 左上边界
        assertTrue(isLongPressOnNo(parent, no, Offset(84f, 140f))) // 右下边界
        assertFalse(isLongPressOnNo(parent, no, Offset(300f, 40f))) // 正文其他处
        assertFalse(isLongPressOnNo(parent, no, Offset(10f, 125f))) // 楼号左侧
        assertFalse(isLongPressOnNo(parent, no, Offset(20f, 145f))) // 楼号下方
        assertFalse(isLongPressOnNo(parent, no, Offset(90f, 125f))) // 楼号右侧
        assertFalse(isLongPressOnNo(null, no, Offset(20f, 125f)))
        assertFalse(isLongPressOnNo(parent, null, Offset(20f, 125f)))
    }

    // ---------------------------------------------------------------- 发送前选择饼干（下一版本 #2）

    private fun sendCookie(
        id: String,
        name: String = "饼干$id",
        value: String = "hash-$id",
    ): CookieProfile = CookieProfile(id = id, name = name, userHash = value)

    @Test
    fun `发送前选择饼干_只有开启且多块才询问`() {
        // 关闭：多块也不问
        assertFalse(shouldAskSendCookie(enabled = false, cookieCount = 3))
        // 开启但只有一块：没得选，不问
        assertFalse(shouldAskSendCookie(enabled = true, cookieCount = 1))
        // 开启且 2 块以上：询问
        assertTrue(shouldAskSendCookie(enabled = true, cookieCount = 2))
        assertTrue(shouldAskSendCookie(enabled = true, cookieCount = 5))
        // 0 块不算「询问」：走未配置提示，不进入发送
        assertFalse(shouldAskSendCookie(enabled = true, cookieCount = 0))
        assertTrue(planSendCookie(true, emptyList(), null, null) is SendCookiePlan.NoCookie)
        assertTrue(planSendCookie(false, emptyList(), null, null) is SendCookiePlan.NoCookie)
        assertEquals("尚未配置饼干，请先在「我的 → 饼干管理」中添加", COOKIE_NOT_CONFIGURED_HINT)

        // 开启 + 2 块：走询问；开启 + 1 块 / 关闭 + 2 块：直接发送
        val two = listOf(sendCookie("a"), sendCookie("b"))
        assertTrue(planSendCookie(true, two, "a", "a") is SendCookiePlan.Ask)
        assertTrue(planSendCookie(true, listOf(sendCookie("a")), null, null) is SendCookiePlan.Send)
        assertTrue(planSendCookie(false, two, "a", "a") is SendCookiePlan.Send)
    }

    @Test
    fun `发送前选择饼干_关闭时按上次发帖_当前浏览_第一块直接发`() {
        val cookies = listOf(sendCookie("a"), sendCookie("b"), sendCookie("c"))

        // 上次发帖优先，即使当前浏览是别的
        val last = planSendCookie(false, cookies, lastPostCookieId = "b", activeReadCookieId = "c")
        assertEquals("b", (last as SendCookiePlan.Send).cookie.id)

        // 没有上次记录 → 当前浏览
        val active = planSendCookie(false, cookies, lastPostCookieId = null, activeReadCookieId = "c")
        assertEquals("c", (active as SendCookiePlan.Send).cookie.id)

        // 上次记录指向已删除的饼干 → 当前浏览；当前浏览也没了 → 第一块
        val lastGone = planSendCookie(false, cookies, lastPostCookieId = "gone", activeReadCookieId = "c")
        assertEquals("c", (lastGone as SendCookiePlan.Send).cookie.id)
        val none = planSendCookie(false, cookies, lastPostCookieId = "gone", activeReadCookieId = "gone")
        assertEquals("a", (none as SendCookiePlan.Send).cookie.id)
        val noActive = planSendCookie(false, cookies, lastPostCookieId = null, activeReadCookieId = null)
        assertEquals("a", (noActive as SendCookiePlan.Send).cookie.id)

        // 只有一块时，上次记录指向别块也发唯一那块
        val only = planSendCookie(false, listOf(sendCookie("c")), lastPostCookieId = "gone", activeReadCookieId = "gone")
        assertEquals("c", (only as SendCookiePlan.Send).cookie.id)
    }

    @Test
    fun `发送前选择饼干_询问时预选上次发帖并回落当前浏览与第一块`() {
        val cookies = listOf(sendCookie("a"), sendCookie("b"), sendCookie("c"))

        // 默认顺序本身：上次发帖 → 当前浏览 → 第一块
        assertEquals("b", defaultSendCookieId(cookies, lastPostCookieId = "b", activeReadCookieId = "c"))
        assertEquals("c", defaultSendCookieId(cookies, lastPostCookieId = null, activeReadCookieId = "c"))
        assertEquals("c", defaultSendCookieId(cookies, lastPostCookieId = "gone", activeReadCookieId = "c"))
        assertEquals("a", defaultSendCookieId(cookies, lastPostCookieId = null, activeReadCookieId = null))
        assertNull(defaultSendCookieId(emptyList(), "a", "a"))

        // 弹层预选与默认顺序一致：上次发帖 → 当前浏览 → 第一块
        fun preselected(last: String?, active: String?): String? =
            (planSendCookie(true, cookies, last, active) as SendCookiePlan.Ask).preselectedId
        assertEquals("b", preselected("b", "c"))
        assertEquals("c", preselected(null, "c"))
        assertEquals("c", preselected("gone", "c"))
        assertEquals("a", preselected(null, null))
        assertEquals("a", preselected("gone", "gone"))
    }

    @Test
    fun `发送前选择饼干_确认时按当前列表重新解析并固定同一份快照`() {
        val oldB = sendCookie("b", name = "旧名字", value = "old-value")
        val newB = sendCookie("b", name = "新名字", value = "new-value")

        // 同一 id 在确认前被重新导入 / 改名：快照必须取当前这一份，不能拿旧引用
        val snapshot = resolveChosenCookie(listOf(sendCookie("a"), newB), "b")?.let(SendCookieSnapshot::of)
        assertNotNull(snapshot)
        assertEquals("b", snapshot!!.id)
        assertEquals("新名字", snapshot.name)
        assertEquals("new-value", snapshot.userHash)

        // 未选 / 选中的已消失：解析不到，不能发送
        assertNull(resolveChosenCookie(listOf(sendCookie("a")), null))
        assertNull(resolveChosenCookie(listOf(sendCookie("a")), "b"))

        // 会话层：询问 → 选中 → 确认（期间 b 的 userHash 已更新）→ Send 带当前快照
        val asked = SendCookieSession(lastPostCookieId = "a")
            .request(enabled = true, cookies = listOf(sendCookie("a"), oldB), activeReadCookieId = "a")
                as SendCookieDecision.Ask
        assertEquals("a", asked.session.ask?.selectedId)
        val picked = asked.session.select("b")
        val confirmed = picked.confirm(listOf(sendCookie("a"), newB))
        assertTrue(confirmed is SendCookieDecision.Send)
        val sent = confirmed as SendCookieDecision.Send
        assertEquals("b", sent.cookie.id)
        assertEquals("new-value", sent.cookie.userHash)
        assertEquals("new-value", sent.session.confirmed?.userHash)
        assertNull(sent.session.ask)
    }

    @Test
    fun `发送前选择饼干_取消不发送不改上次使用与选择`() {
        val cookies = listOf(sendCookie("a"), sendCookie("b"))
        val asked = SendCookieSession(lastPostCookieId = "a")
            .request(enabled = true, cookies = cookies, activeReadCookieId = "b")
                as SendCookieDecision.Ask
        assertEquals("a", asked.session.ask?.selectedId) // 预选上次发帖

        // 只点选、不确认：仍是询问态，lastPost 不变
        val picked = asked.session.select("b")
        assertEquals("b", picked.ask?.selectedId)
        assertEquals("a", picked.lastPostCookieId)
        assertNotNull(picked.ask)

        // 取消：弹层关掉；「上次发帖使用」保持 a，没有已确认快照、没有发送
        val cancelled = picked.cancel()
        assertNull(cancelled.ask)
        assertEquals("a", cancelled.lastPostCookieId)
        assertNull(cancelled.confirmed)

        // 取消后再次按发送（开关仍开）：重新询问，预选的是上次的 a，不是刚才点过的 b
        val again = cancelled.request(true, cookies, "b") as SendCookieDecision.Ask
        assertEquals("a", again.session.ask?.selectedId)
    }

    @Test
    fun `发送前选择饼干_成功后才更新上次使用`() {
        val cookies = listOf(sendCookie("a"), sendCookie("b"))
        val asked = SendCookieSession(lastPostCookieId = "a")
            .request(true, cookies, "a") as SendCookieDecision.Ask
        val sent = asked.session.select("b").confirm(cookies) as SendCookieDecision.Send

        // 已确认选 b，但还没发出成功：不能提前改「上次发帖使用」
        assertEquals("b", sent.session.confirmed?.id)
        assertEquals("a", sent.session.lastPostCookieId)

        // 成功后才更新为本次实际发送的 b
        val done = sent.session.onSent(sent.cookie)
        assertEquals("b", done.lastPostCookieId)
        assertEquals("b", done.confirmed?.id)
        assertNull(done.ask)
    }

    @Test
    fun `发送前选择饼干_失败重试沿用已确认的饼干不重新询问`() {
        val cookies = listOf(sendCookie("a"), sendCookie("b"))
        val asked = SendCookieSession(lastPostCookieId = "a")
            .request(true, cookies, "a") as SendCookieDecision.Ask
        val sent = asked.session.select("b").confirm(cookies) as SendCookieDecision.Send

        // 假设发送失败：没有 onSent；lastPost 仍是 a，confirmed 是 b
        val failed = sent.session
        assertEquals("a", failed.lastPostCookieId)
        assertEquals("b", failed.confirmed?.id)

        // 重试：设置仍开、饼干还变多了，也不重新询问，直接沿用 b
        val retried = failed.retry(enabled = true, cookies = cookies + sendCookie("c"), activeReadCookieId = "c")
        assertTrue(retried is SendCookieDecision.Send)
        assertEquals("b", (retried as SendCookieDecision.Send).cookie.id)
        assertEquals("hash-b", retried.cookie.userHash)
        assertNull(retried.session.ask)
        // 重试本身不改「上次发帖使用」，直到成功
        assertEquals("a", retried.session.lastPostCookieId)
        // 重试成功后才更新为 b
        assertEquals("b", retried.session.onSent(retried.cookie).lastPostCookieId)

        // 把开关关掉再重试，也沿用已确认的 b（不回落默认 a / 当前浏览 c）
        val retriedOff = failed.retry(
            enabled = false,
            cookies = listOf(sendCookie("c"), sendCookie("a"), sendCookie("b")),
            activeReadCookieId = "c",
        ) as SendCookieDecision.Send
        assertEquals("b", retriedOff.cookie.id)
        assertEquals("a", retriedOff.session.lastPostCookieId)
    }

    @Test
    fun `发送前选择饼干_失败后主发送入口也沿用已确认的饼干`() {
        val a = sendCookie("a")
        val b = sendCookie("b")
        val c = sendCookie("c")
        val first = SendCookieSession(lastPostCookieId = "a")
            .request(true, listOf(a, b), "a") as SendCookieDecision.Ask
        val sentB = first.session.select("b").confirm(listOf(a, b)) as SendCookieDecision.Send
        val failed = sentB.session.onAttemptFailed()
        assertTrue(failed.failedAttempt)
        assertEquals("b", failed.confirmed?.id)

        // 错误框关掉后直接再按主「发布」：不重问，仍用刚才失败尝试的 b，而不是上次成功的 a。
        val again = failed.request(true, listOf(a, b, c), "c") as SendCookieDecision.Send
        assertEquals("b", again.cookie.id)
        assertNull(again.session.ask)
        assertEquals("a", again.session.lastPostCookieId)
        // 再次发送尚未成功前仍保留失败重试态；成功后结束。
        assertTrue(again.session.failedAttempt)
        val success = again.session.onSent(again.cookie)
        assertFalse(success.failedAttempt)
        assertEquals("b", success.lastPostCookieId)

        // 即使失败后关掉设置开关，主发送也沿用 b，不直接改用默认/当前浏览。
        val off = failed.request(false, listOf(c, a, b), "c") as SendCookieDecision.Send
        assertEquals("b", off.cookie.id)

        // 内容已改 / 丢弃草稿后 clearAttempt：下一次主发送重新按设置询问并预选上次成功 a。
        val edited = failed.clearAttempt().request(true, listOf(a, b, c), "c") as SendCookieDecision.Ask
        assertEquals("a", edited.session.ask?.selectedId)
        assertFalse(edited.session.failedAttempt)
    }

    @Test
    fun `发送前选择饼干_失败后同id值被替换不再沿用旧身份`() {
        val a = sendCookie("a")
        val b = sendCookie("b")
        val asked = SendCookieSession(lastPostCookieId = "a")
            .request(true, listOf(a, b), "a") as SendCookieDecision.Ask
        val failed = (asked.session.select("b").confirm(listOf(a, b)) as SendCookieDecision.Send)
            .session.onAttemptFailed()
        val replaced = sendCookie("b", value = "new-imported-value")

        // 同 id 换了原始值：不能偷偷拿新值发送；开启时重新询问，关闭时回落默认顺序。
        val reAsk = failed.retry(true, listOf(a, replaced), "b")
        assertTrue(reAsk is SendCookieDecision.Ask)
        val fallback = failed.retry(false, listOf(replaced, a), "b") as SendCookieDecision.Send
        assertEquals("a", fallback.cookie.id)
        assertEquals("hash-a", fallback.cookie.userHash)
    }

    @Test
    fun `短回应与长文编辑器共享同一条按串的失败尝试状态`() {
        val store = ReplySendStore()
        val a = sendCookie("a")
        val b = sendCookie("b")
        val c = sendCookie("c")

        // 短回应入口：开启提醒，选中 B，发送失败。
        val shortEntry = store.forThread(88L)
        val asked = SendCookieSession(lastPostCookieId = "a")
            .request(true, listOf(a, b), "a") as SendCookieDecision.Ask
        val sentB = asked.session.select("b").confirm(listOf(a, b)) as SendCookieDecision.Send
        val failed = sentB.session.onAttemptFailed()
        shortEntry.session = failed
        shortEntry.error = "网络失败"
        shortEntry.failedPayload = ReplySendPayload(
            text = "同一份正文",
            title = "",
            name = "无名氏",
            image = null,
        )

        // 带图 / 长文编辑器也是按 tid 取同一个 entry：不重问，直接沿用 B。
        val editorEntry = store.forThread(88L)
        assertSame(shortEntry, editorEntry)
        assertEquals("网络失败", editorEntry.error)
        val fromEditor = editorEntry.session.copy(lastPostCookieId = "a")
            .request(true, listOf(a, b, c), "c") as SendCookieDecision.Send
        assertEquals("b", fromEditor.cookie.id)
        assertEquals("hash-b", fromEditor.cookie.userHash)

        // 编辑器改了正文：失败尝试被作废，另一入口看到的错误也不会再弹。
        editorEntry.error = "网络失败"
        assertTrue(
            editorEntry.invalidateStaleFailure(
                ReplySendPayload("编辑器改过的正文", "", "无名氏", null),
            ),
        )
        assertFalse(editorEntry.session.failedAttempt)
        assertNull(editorEntry.session.confirmed)
        assertNull(editorEntry.failedPayload)
        assertNull(editorEntry.error)
        assertSame(shortEntry, store.forThread(88L))

        // 反向：长文编辑器失败、未改内容，短回应同一 entry 也直接沿用已确认的 B。
        editorEntry.session = fromEditor.session.onAttemptFailed()
        editorEntry.failedPayload = ReplySendPayload("同一份正文", "", "无名氏", null)
        editorEntry.error = "服务器忙"
        assertFalse(
            shortEntry.invalidateStaleFailure(
                ReplySendPayload("同一份正文", "", "无名氏", null),
            ),
        )
        val fromShort = shortEntry.session.copy(lastPostCookieId = "a")
            .request(true, listOf(a, b, c), "c") as SendCookieDecision.Send
        assertEquals("b", fromShort.cookie.id)
        assertEquals("服务器忙", shortEntry.error)

        // 失败状态只属于这个 tid；另一串从干净状态开始，不携带 B。
        val otherThread = store.forThread(89L)
        assertFalse(otherThread.session.failedAttempt)
        assertNull(otherThread.session.confirmed)
        assertNull(otherThread.error)
    }

    @Test
    fun `发送前选择饼干_确认时选项消失则留在弹层提示不发旧引用`() {
        val a = sendCookie("a")
        val b = sendCookie("b")
        val c = sendCookie("c")
        val asked = SendCookieSession(lastPostCookieId = "b")
            .request(true, listOf(a, b, c), "a") as SendCookieDecision.Ask
        assertEquals("b", asked.session.ask?.selectedId)
        val picked = asked.session.select("b")

        // 选中的 b 还在、列表多了 d：选择保留，不出提示
        val kept = picked.cookiesChanged(listOf(a, b, c, sendCookie("d")))
        assertEquals("b", kept.ask?.selectedId)
        assertNull(kept.ask?.notice)

        // 选择期间 b 被删掉：弹层选项更新，选中的被清空并提示（不替用户自动改选）
        val changed = picked.cookiesChanged(listOf(a, c))
        assertNull(changed.ask?.selectedId)
        assertEquals(COOKIE_CHOICE_GONE_HINT, changed.ask?.notice)
        assertEquals(listOf("a", "c"), changed.ask?.cookies?.map { it.id })

        // 直接按确认（旧选中仍可能被误传）：按当前列表重新解析 → 不发，留在弹层
        val blocked = changed.confirm(listOf(a, c))
        assertTrue(blocked is SendCookieDecision.Ask)
        assertNull((blocked as SendCookieDecision.Ask).session.ask?.selectedId)
        assertNull(blocked.session.confirmed)

        // 重新选一块仍然可用的，确认后才发
        val sent = blocked.session.select("a").confirm(listOf(a, c)) as SendCookieDecision.Send
        assertEquals("a", sent.cookie.id)

        // 若确认时列表已经空了：回到未配置提示，不发
        val empty = picked.confirm(emptyList())
        assertTrue(empty is SendCookieDecision.NoCookie)
        assertEquals(
            COOKIE_NOT_CONFIGURED_HINT,
            (empty as SendCookieDecision.NoCookie).session.ask?.notice,
        )
    }

    @Test
    fun `发送前选择饼干_重试时已确认的饼干被删不照发旧值`() {
        val a = sendCookie("a")
        val b = sendCookie("b")
        val c = sendCookie("c")
        val asked = SendCookieSession(lastPostCookieId = "a")
            .request(true, listOf(a, b), "a") as SendCookieDecision.Ask
        val failed = (asked.session.select("b").confirm(listOf(a, b)) as SendCookieDecision.Send).session

        // b 被删：重试不能拿旧 b 的 userHash 照发；设置开着且仍有多块 → 重新询问
        val reAsk = failed.retry(enabled = true, cookies = listOf(a, c), activeReadCookieId = "c")
        assertTrue(reAsk is SendCookieDecision.Ask)
        val reAskSession = (reAsk as SendCookieDecision.Ask).session
        assertEquals("a", reAskSession.ask?.selectedId) // 上次发帖是 a，回落到它
        assertEquals(listOf("a", "c"), reAskSession.ask?.cookies?.map { it.id })

        // 设置关着：按默认顺序发当前列表里的 a，而不是已删除的 b
        val fallback = failed.retry(enabled = false, cookies = listOf(c, a), activeReadCookieId = "c")
        assertTrue(fallback is SendCookieDecision.Send)
        assertEquals("a", (fallback as SendCookieDecision.Send).cookie.id)

        // 一块都不剩：未配置，不发送
        assertTrue(
            failed.retry(enabled = false, cookies = emptyList(), activeReadCookieId = null)
                is SendCookieDecision.NoCookie
        )
    }

    @Test
    fun `发送前选择饼干_新键按偏好设置收口且不复用旧回复内联键`() {
        val key = SettingsStore.CHOOSE_COOKIE_BEFORE_SEND_KEY
        assertEquals("choose_cookie_before_send", key)
        // 归偏好设置：导入时只在勾选覆盖本机时覆盖，不勾选只补空缺；不能被标成永不导出
        assertTrue(BackupStore.isSettingKey(key))
        assertFalse(BackupStore.isAlwaysSkipped(key))
        // 旧 reply_inline 默认 true 且已无调用：新设置不能复用它
        assertNotEquals("reply_inline", key)
        // 新设置默认关闭：作为「未设置」的值传给纯决策时不会询问
        assertFalse(SettingsStore.DEFAULT_CHOOSE_COOKIE_BEFORE_SEND)
        assertFalse(shouldAskSendCookie(SettingsStore.DEFAULT_CHOOSE_COOKIE_BEFORE_SEND, 3))
    }

    // ---------------------------------------------------------------- 分类搜索与统一排序（1.3.20 #5 / #6）

    private fun subGroup(id: String, name: String = id): SubGroup =
        SubGroup(id = id, name = name, createdAt = 0L)

    @Test
    fun `分类搜索_空查询与仅空白返回全部且不改变顺序`() {
        val groups = listOf(subGroup("a", "考研"), subGroup("b", "Abc"), subGroup("c", "资料"))
        assertEquals(groups, filterGroups(groups, ""))
        assertEquals(groups, filterGroups(groups, "   \n\t "))
        assertEquals(groups, filterGroups(groups, "  "))
        assertEquals(emptyList<SubGroup>(), filterGroups(emptyList(), "x"))
    }

    @Test
    fun `分类搜索_去首尾空白并做大小写不敏感包含匹配`() {
        val groups = listOf(
            subGroup("a", "考研资料"),
            subGroup("b", "Abc 小组"),
            subGroup("c", "abcde"),
            subGroup("d", "别的"),
        )
        assertEquals(listOf("b", "c"), filterGroups(groups, "  ABC ").map { it.id })
        assertEquals(listOf("a"), filterGroups(groups, " 考研 ").map { it.id })
        assertEquals(listOf("b"), filterGroups(groups, "小组").map { it.id })
        assertEquals(emptyList<SubGroup>(), filterGroups(groups, "不存在"))
    }

    @Test
    fun `分类搜索_默认分类按名字参与匹配且仅空白视为无搜索`() {
        assertTrue(groupNameMatches(DEFAULT_GROUP_NAME, "默认"))
        assertTrue(groupNameMatches(DEFAULT_GROUP_NAME, " 分类 "))
        assertFalse(groupNameMatches(DEFAULT_GROUP_NAME, "abc"))
        assertTrue(groupNameMatches("任意", "   "))
        assertFalse(groupNameMatches("任意", "  abc  "))
    }

    @Test
    fun `统一顺序_默认分类插入指定槽位且越界夹回`() {
        val groups = listOf(subGroup("a"), subGroup("b"), subGroup("c"))
        assertEquals(listOf("a", "b", "c", DEFAULT_ORDER_KEY), unifiedGroupOrder(groups, 3))
        assertEquals(listOf("a", DEFAULT_ORDER_KEY, "b", "c"), unifiedGroupOrder(groups, 1))
        assertEquals(listOf(DEFAULT_ORDER_KEY, "a", "b", "c"), unifiedGroupOrder(groups, 0))
        assertEquals(listOf("a", "b", "c", DEFAULT_ORDER_KEY), unifiedGroupOrder(groups, 99))
        assertEquals(listOf(DEFAULT_ORDER_KEY, "a", "b", "c"), unifiedGroupOrder(groups, -3))
        assertEquals(listOf(DEFAULT_ORDER_KEY), unifiedGroupOrder(emptyList(), 5))
    }

    @Test
    fun `统一顺序_自建分类可拖过默认分类且两键映射正确`() {
        val a = subGroup("a", "甲")
        val b = subGroup("b", "乙")
        val c = subGroup("c", "丙")
        val groups = listOf(a, b, c)

        // [a, default, b, c]：把 b 拖到最前 → [b, a, default, c]
        val moved = moveGroupTo(groups, 1, "b", 0)!!
        assertEquals(listOf("b", "a", "c"), moved.groups.map { it.id })
        assertEquals(2, moved.defaultIndex)
        assertEquals(
            listOf("b", "a", DEFAULT_ORDER_KEY, "c"),
            unifiedGroupOrder(moved.groups, moved.defaultIndex),
        )

        // 把 a 拖到最后 → [default, b, c, a]
        val moved2 = moveGroupTo(groups, 1, "a", 3)!!
        assertEquals(listOf("b", "c", "a"), moved2.groups.map { it.id })
        assertEquals(0, moved2.defaultIndex)
        assertEquals(
            listOf(DEFAULT_ORDER_KEY, "b", "c", "a"),
            unifiedGroupOrder(moved2.groups, moved2.defaultIndex),
        )
        // 名称、createdAt 等字段原样保留，重排不碰分类本身
        assertEquals(a, moved2.groups.last())
        assertEquals(listOf(a, b, c), groups)
    }

    @Test
    fun `默认分类上下移与到首尾`() {
        val groups = listOf(subGroup("a"), subGroup("b"), subGroup("c"))
        // 默认分类从中间上移一格 / 下移一格（自建顺序不动）
        val up = moveGroupStep(groups, 1, DEFAULT_ORDER_KEY, up = true)!!
        assertEquals(0, up.defaultIndex)
        assertEquals(listOf("a", "b", "c"), up.groups.map { it.id })
        val down = moveGroupStep(groups, 1, DEFAULT_ORDER_KEY, up = false)!!
        assertEquals(2, down.defaultIndex)
        // 到首 / 到尾
        assertEquals(0, moveGroupTo(groups, 2, DEFAULT_ORDER_KEY, 0)!!.defaultIndex)
        assertEquals(3, moveGroupTo(groups, 0, DEFAULT_ORDER_KEY, 3)!!.defaultIndex)
        assertEquals(listOf("a", "b", "c"), moveGroupTo(groups, 0, DEFAULT_ORDER_KEY, 3)!!.groups.map { it.id })
        // 已在首不能再上移、已在尾不能再下移
        assertNull(moveGroupStep(groups, 0, DEFAULT_ORDER_KEY, up = true))
        assertNull(moveGroupStep(groups, 3, DEFAULT_ORDER_KEY, up = false))
    }

    @Test
    fun `自建分类跨默认分类上下移一格`() {
        val a = subGroup("a")
        val b = subGroup("b")
        val c = subGroup("c")
        val groups = listOf(a, b, c)

        // [a, default, b, c]：b 上移一格越过默认分类 → [a, b, default, c]
        val crossedUp = moveGroupStep(groups, 1, "b", up = true)!!
        assertEquals(listOf("a", "b", "c"), crossedUp.groups.map { it.id })
        assertEquals(2, crossedUp.defaultIndex)
        // 再把 c 上移一格越过默认分类 → [a, b, c, default]
        val crossedUp2 = moveGroupStep(groups, 2, "c", up = true)!!
        assertEquals(3, crossedUp2.defaultIndex)
        // [a, default, b, c]：a 下移一格越过默认分类 → [default, a, b, c]
        val crossedDown = moveGroupStep(groups, 1, "a", up = false)!!
        assertEquals(0, crossedDown.defaultIndex)
        // [default, a, b, c]：a 上移一格回到默认分类前面
        val backUp = moveGroupStep(groups, 0, "a", up = true)!!
        assertEquals(1, backUp.defaultIndex)
        assertEquals(listOf("a", "b", "c"), backUp.groups.map { it.id })
        // 默认分类移到最前时，自建之间相对顺序不变
        assertEquals(
            listOf("b", "c", "a"),
            moveGroupTo(groups, 0, "a", 3)!!.groups.map { it.id },
        )
    }

    @Test
    fun `首尾箭头到边界返回空_无效id与越界目标安全`() {
        val groups = listOf(subGroup("a"), subGroup("b"))
        // [a, default, b]：a 已在首位、b 已在末位
        assertNull(moveGroupStep(groups, 1, "a", up = true))
        assertNull(moveGroupStep(groups, 1, "b", up = false))
        assertNull(moveGroupStep(groups, 0, "不存在", up = true))
        assertNull(moveGroupTo(groups, 0, "不存在", 1))
        assertNull(moveGroupTo(groups, 0, "a", -1))
        assertNull(moveGroupTo(groups, 0, "a", 3))

        // 原地移动是合法 no-op：状态不变
        val same = moveGroupTo(groups, 0, "b", 2)!!
        assertEquals(listOf("a", "b"), same.groups.map { it.id })
        assertEquals(0, same.defaultIndex)

        // 越界的默认插槽在读取时先夹回再移动
        val clamped = moveGroupStep(groups, 99, "b", up = true)!!
        assertEquals(listOf("b", "a"), clamped.groups.map { it.id })
        assertEquals(2, clamped.defaultIndex)
    }

    @Test
    fun `空列表与只有一个分类时排序安全`() {
        assertNull(moveGroupStep(emptyList(), 0, DEFAULT_ORDER_KEY, up = true))
        assertNull(moveGroupStep(emptyList(), 0, DEFAULT_ORDER_KEY, up = false))
        assertNull(moveGroupStep(emptyList(), 0, "a", up = true))
        val empty = moveGroupTo(emptyList(), 0, DEFAULT_ORDER_KEY, 0)!!
        assertTrue(empty.groups.isEmpty())
        assertEquals(0, empty.defaultIndex)

        val only = listOf(subGroup("a"))
        // [default, a]：a 可以上移到默认分类前面
        val moved = moveGroupStep(only, 0, "a", up = true)!!
        assertEquals(listOf("a"), moved.groups.map { it.id })
        assertEquals(1, moved.defaultIndex)
        // [a, default]：a 已在首，不能上移；默认分类已在尾，不能下移
        assertNull(moveGroupStep(only, 1, "a", up = true))
        assertNull(moveGroupStep(only, 1, DEFAULT_ORDER_KEY, up = false))
        // 删掉唯一分类 → 只剩默认，插槽归零
        val removed = removeGroupFromOrder(only, 1, "a")
        assertTrue(removed.groups.isEmpty())
        assertEquals(0, removed.defaultIndex)
    }

    @Test
    fun `删除分类后默认分类保持原位_前后分类都修正`() {
        val a = subGroup("a")
        val b = subGroup("b")
        val c = subGroup("c")
        val d = subGroup("d")
        val groups = listOf(a, b, c, d)

        // 统一顺序 [a, default, b, c, d]
        // 删默认分类前面的 a → [default, b, c, d]
        val removedA = removeGroupFromOrder(groups, 1, "a")
        assertEquals(listOf("b", "c", "d"), removedA.groups.map { it.id })
        assertEquals(0, removedA.defaultIndex)
        // 删默认分类后面的 c → [a, default, b, d]（默认分类槽位不变）
        val removedC = removeGroupFromOrder(groups, 1, "c")
        assertEquals(listOf("a", "b", "d"), removedC.groups.map { it.id })
        assertEquals(1, removedC.defaultIndex)
        // 删最后一个 d → 默认分类仍在 1
        val removedD = removeGroupFromOrder(groups, 1, "d")
        assertEquals(listOf("a", "b", "c"), removedD.groups.map { it.id })
        assertEquals(1, removedD.defaultIndex)
        // 默认分类在末尾时删掉前面的分类 → 仍应在末尾
        val atEnd = removeGroupFromOrder(groups, 4, "b")
        assertEquals(listOf("a", "c", "d"), atEnd.groups.map { it.id })
        assertEquals(3, atEnd.defaultIndex)

        // 连续删到只剩默认分类：[a, b, default, c, d] → 无论删哪边，默认分类都不漂移
        var state = GroupOrderState(groups, 2)
        state = removeGroupFromOrder(state.groups, state.defaultIndex, "a")
        state = removeGroupFromOrder(state.groups, state.defaultIndex, "b")
        state = removeGroupFromOrder(state.groups, state.defaultIndex, "c")
        state = removeGroupFromOrder(state.groups, state.defaultIndex, "d")
        assertTrue(state.groups.isEmpty())
        assertEquals(0, state.defaultIndex)
    }

    @Test
    fun `删除无效id不改顺序并夹正越界默认插槽`() {
        val groups = listOf(subGroup("a"), subGroup("b"))
        val bad = removeGroupFromOrder(groups, 1, "不存在")
        assertEquals(listOf("a", "b"), bad.groups.map { it.id })
        assertEquals(1, bad.defaultIndex)
        // 空 id / 默认分类占位 key 都不能被当成自建分类删掉
        assertEquals(
            listOf("a", "b"),
            removeGroupFromOrder(groups, 1, "   ").groups.map { it.id },
        )
        val sentinel = removeGroupFromOrder(groups, 1, DEFAULT_ORDER_KEY)
        assertEquals(listOf("a", "b"), sentinel.groups.map { it.id })
        assertEquals(1, sentinel.defaultIndex)
        // 越界插槽：读取时先夹到合法范围，再按删除修正
        val clamped = removeGroupFromOrder(groups, 99, "a")
        assertEquals(listOf("b"), clamped.groups.map { it.id })
        assertEquals(1, clamped.defaultIndex)
    }

    @Test
    fun `统一顺序与两键映射往返一致`() {
        val a = subGroup("a", "甲")
        val b = subGroup("b", "乙")
        val c = subGroup("c", "丙")
        val groups = listOf(a, b, c)
        for (index in 0..groups.size) {
            val keys = unifiedGroupOrder(groups, index)
            val back = splitUnifiedGroupOrder(keys, groups)
            assertEquals(groups, back.groups)
            assertEquals(index, back.defaultIndex)
            assertEquals(keys, unifiedGroupOrder(back.groups, back.defaultIndex))
        }
    }

    @Test
    fun `统一顺序拆回两键_忽略未知项并补齐缺失分类`() {
        val a = subGroup("a", "甲")
        val b = subGroup("b", "乙")
        val c = subGroup("c", "丙")
        val groups = listOf(a, b, c)

        // 未知 key 被忽略；重复 key 只算一次；缺掉的 c 补到末尾；默认分类按出现位置定位
        val state = splitUnifiedGroupOrder(
            listOf("b", "ghost", DEFAULT_ORDER_KEY, "b", "a"),
            groups,
        )
        assertEquals(listOf("b", "a", "c"), state.groups.map { it.id })
        assertEquals(1, state.defaultIndex) // [b, default, a, c]

        // 没有默认 key → 默认分类落末尾，不崩
        val noDefault = splitUnifiedGroupOrder(listOf("c", "a", "b"), groups)
        assertEquals(listOf("c", "a", "b"), noDefault.groups.map { it.id })
        assertEquals(3, noDefault.defaultIndex)

        // 空顺序 → 分类按原顺序补齐，默认分类在末尾
        val empty = splitUnifiedGroupOrder(emptyList(), groups)
        assertEquals(groups, empty.groups)
        assertEquals(3, empty.defaultIndex)
    }

    @Test
    fun `完整拖动顺序一次写回映射_默认分类与自建互换`() {
        val a = subGroup("a")
        val b = subGroup("b")
        val c = subGroup("c")
        val groups = listOf(a, b, c)

        // 把默认分类拖到最前：最终 [default, c, a, b]
        val dropped = listOf(DEFAULT_ORDER_KEY, "c", "a", "b")
        val state = splitUnifiedGroupOrder(dropped, groups)
        assertEquals(listOf("c", "a", "b"), state.groups.map { it.id })
        assertEquals(0, state.defaultIndex)

        // 再把默认分类往下挪一格：最终 [c, default, a, b]
        val moved = splitUnifiedGroupOrder(listOf("c", DEFAULT_ORDER_KEY, "a", "b"), state.groups)
        assertEquals(listOf("c", "a", "b"), moved.groups.map { it.id })
        assertEquals(1, moved.defaultIndex)
        // 与箭头逐格移动的结果一致（拖动与箭头共用同一套映射）
        val stepwise = moveGroupStep(state.groups, state.defaultIndex, DEFAULT_ORDER_KEY, up = false)!!
        assertEquals(moved.groups, stepwise.groups)
        assertEquals(moved.defaultIndex, stepwise.defaultIndex)
    }

    @Test
    fun `拖动草稿对齐当前数据_丢弃失效key并补齐新增分类`() {
        val a = subGroup("a")
        val b = subGroup("b")
        val c = subGroup("c")
        val d = subGroup("d")
        val groups = listOf(a, b, c)

        // 默认在首、当前 [default, a, b, c, d]；草稿里 ghost 已不存在、d 还没进来
        val reconciled = reconcileGroupOrder(
            listOf("c", DEFAULT_ORDER_KEY, "a", "ghost"),
            listOf(a, b, c, d),
            0,
        )
        assertEquals(listOf("c", DEFAULT_ORDER_KEY, "a", "b", "d"), reconciled)

        // 空草稿退回当前统一顺序；重复 key 去重
        assertEquals(unifiedGroupOrder(groups, 1), reconcileGroupOrder(emptyList(), groups, 1))
        assertEquals(
            listOf("b", "a", DEFAULT_ORDER_KEY, "c"),
            reconcileGroupOrder(listOf("b", "b", "a", DEFAULT_ORDER_KEY), groups, 1),
        )
    }

    @Test
    fun `拖动到槽位的结果与逐格箭头移动一致`() {
        val a = subGroup("a")
        val b = subGroup("b")
        val c = subGroup("c")
        val d = subGroup("d")
        val groups = listOf(a, b, c, d)

        // 原顺序 [a, b, default, c, d]；把 c 从 index 3 拖到最前 → [c, a, b, default, d]
        val before = unifiedGroupOrder(groups, 2)
        val after = before.toMutableList().apply { add(0, removeAt(3)) }
        val dropped = splitUnifiedGroupOrder(after, groups)
        assertEquals(listOf("c", "a", "b", "d"), dropped.groups.map { it.id })
        assertEquals(3, dropped.defaultIndex)

        // 用上移箭头把 c 连挪三格，应落到同一顺序
        var step = GroupOrderState(groups, 2)
        repeat(3) {
            step = moveGroupStep(step.groups, step.defaultIndex, "c", up = true)!!
        }
        assertEquals(dropped.groups, step.groups)
        assertEquals(dropped.defaultIndex, step.defaultIndex)
    }

    // ------------------------------------------------ #4：静态非 PNG/JPEG 转 PNG 与压缩联动

    @Test
    fun `按真实字节识别常见图片格式`() {
        assertEquals(ImageFormat.PNG, sniffImageFormat(pngHeader()))
        assertEquals(ImageFormat.JPEG, sniffImageFormat(jpegHeader()))
        assertEquals(ImageFormat.GIF, sniffImageFormat(gifHeader()))
        assertEquals(ImageFormat.WEBP, sniffImageFormat(webpHeader()))
        assertEquals(ImageFormat.BMP, sniffImageFormat(bmpHeader()))
        assertEquals(ImageFormat.HEIC, sniffImageFormat(isoBmff("heic", "mif1")))
        assertEquals(ImageFormat.HEIC, sniffImageFormat(isoBmff("mif1", "heic")))
        assertEquals(ImageFormat.AVIF, sniffImageFormat(isoBmff("avif", "mif1")))
        assertEquals(ImageFormat.AVIF, sniffImageFormat(isoBmff("mif1", "avif")))
        assertEquals(ImageFormat.TIFF, sniffImageFormat(tiffHeader()))
    }

    @Test
    fun `GIF与认不出的字节不会被误认`() {
        assertEquals(ImageFormat.GIF, sniffImageFormat(gifHeader("GIF87a")))
        // 太短 / 空 / 垃圾字节：未知
        assertEquals(ImageFormat.UNKNOWN, sniffImageFormat("GIF89".toByteArray()))
        assertEquals(ImageFormat.UNKNOWN, sniffImageFormat(byteArrayOf(1, 2, 3)))
        assertEquals(ImageFormat.UNKNOWN, sniffImageFormat(ByteArray(0)))
        // RIFF 但不是 WEBP（例如 WAV）
        assertEquals(
            ImageFormat.UNKNOWN,
            sniffImageFormat("RIFF".toByteArray() + ByteArray(4) + "WAVE".toByteArray()),
        )
        // MP4 视频的 ftyp 不是 HEIC / AVIF
        assertEquals(ImageFormat.UNKNOWN, sniffImageFormat(isoBmff("isom", "mp42", "avc1")))
        // 以 BM 开头的普通文本不是 BMP
        assertEquals(ImageFormat.UNKNOWN, sniffImageFormat("BMW 是车不是图，这里只是普通文字".toByteArray(Charsets.UTF_8)))
        // 只有前 4 字节像 PNG、完整签名不对的也不是 PNG
        assertEquals(
            ImageFormat.UNKNOWN,
            sniffImageFormat(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0, 0, 0, 0, 0, 0, 0, 0)),
        )
    }

    @Test
    fun `格式归类区分静态PNG_JPEG_GIF_其他静态与未知`() {
        assertEquals(ImageKind.STATIC_PNG, imageKind(ImageFormat.PNG))
        assertEquals(ImageKind.STATIC_JPEG, imageKind(ImageFormat.JPEG))
        assertEquals(ImageKind.GIF, imageKind(ImageFormat.GIF))
        assertEquals(ImageKind.OTHER_STATIC, imageKind(ImageFormat.WEBP))
        assertEquals(ImageKind.OTHER_STATIC, imageKind(ImageFormat.BMP))
        assertEquals(ImageKind.OTHER_STATIC, imageKind(ImageFormat.HEIC))
        assertEquals(ImageKind.OTHER_STATIC, imageKind(ImageFormat.AVIF))
        assertEquals(ImageKind.OTHER_STATIC, imageKind(ImageFormat.TIFF))
        assertEquals(ImageKind.UNKNOWN, imageKind(ImageFormat.UNKNOWN))
        // 字节 → 分类，与识别结果一致
        assertEquals(ImageKind.STATIC_PNG, imageKind(sniffImageFormat(pngHeader())))
        assertEquals(ImageKind.STATIC_JPEG, imageKind(sniffImageFormat(jpegHeader())))
        assertEquals(ImageKind.GIF, imageKind(sniffImageFormat(gifHeader())))
        assertEquals(ImageKind.OTHER_STATIC, imageKind(sniffImageFormat(webpHeader())))
        assertEquals(ImageKind.UNKNOWN, imageKind(sniffImageFormat(byteArrayOf(9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9))))
    }

    @Test
    fun `上传文件名与MIME按真实字节修正`() {
        val webp = webpHeader()
        // 系统说是 JPEG：名字、MIME 仍按字节纠正为 WebP
        val p1 = imagePayloadForBytes(webp, "image/jpeg", 123L)
        assertEquals("upload_123.webp", p1.fileName)
        assertEquals("image/webp", p1.mimeType)
        // 系统给错 MIME 的 JPEG 也按真实字节来
        val p2 = imagePayloadForBytes(jpegHeader(), "image/png", 7L)
        assertEquals("upload_7.jpg", p2.fileName)
        assertEquals("image/jpeg", p2.mimeType)
        // PNG / GIF 同理
        assertEquals("upload_8.png", imagePayloadForBytes(pngHeader(), "image/jpeg", 8L).fileName)
        val p4 = imagePayloadForBytes(gifHeader(), "image/jpeg", 9L)
        assertEquals("upload_9.gif", p4.fileName)
        assertEquals("image/gif", p4.mimeType)
        // HEIC / AVIF / BMP / TIFF 各用真实扩展名与 MIME；系统 MIME 不能篡改
        val heic = imagePayloadForBytes(isoBmff("heic", "mif1"), "image/avif", 10L)
        assertEquals("upload_10.heic", heic.fileName)
        assertEquals("image/heic", heic.mimeType)
        val avif = imagePayloadForBytes(isoBmff("avif"), "image/heic", 11L)
        assertEquals("upload_11.avif", avif.fileName)
        assertEquals("image/avif", avif.mimeType)
        assertEquals("upload_12.bmp", imagePayloadForBytes(bmpHeader(), null, 12L).fileName)
        assertEquals("image/bmp", imagePayloadForBytes(bmpHeader(), "image/png", 12L).mimeType)
        assertEquals("image/tiff", imagePayloadForBytes(tiffHeader(), "image/png", 13L).mimeType)
        // 字节原样保留（同一个数组，未重新编码）
        assertTrue(p1.bytes === webp)
        // 认不出的格式才退回系统 MIME / 通用二进制；绝不给它冒充 jpg
        val unknown = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13)
        val u1 = imagePayloadForBytes(unknown, "image/webp", 20L)
        assertEquals("upload_20.webp", u1.fileName)
        assertEquals("image/webp", u1.mimeType)
        val u2 = imagePayloadForBytes(unknown, null, 21L)
        assertEquals("upload_21.img", u2.fileName)
        assertEquals("application/octet-stream", u2.mimeType)
        val u3 = imagePayloadForBytes(unknown, "text/plain", 22L)
        assertEquals("application/octet-stream", u3.mimeType)
        assertEquals("upload_22.img", u3.fileName)
        // 认不出但系统给了 image/* 子类型：扩展名跟着子类型走，仍保持与 MIME 一致
        val u4 = imagePayloadForBytes(unknown, "image/jxl", 23L)
        assertEquals("upload_23.jxl", u4.fileName)
        assertEquals("image/jxl", u4.mimeType)
    }

    @Test
    fun `转PNG改名换MIME并校验产物`() {
        assertEquals("upload_1.png", convertedPngName("upload_1.webp"))
        assertEquals("upload_2.png", convertedPngName("upload_2.heic"))
        assertEquals("photo.png", convertedPngName("photo"))
        assertEquals("upload_3.png", replaceExtension("upload_3.avif", "png"))
        assertEquals("a.b.png", replaceExtension("a.b.c", "png"))
        // 合格产物：字节是 PNG、名字 .png、MIME image/png 三者一致
        val good = ImagePayload(pngHeader(), "upload_1.png", "image/png")
        assertTrue(isValidPngPayload(good))
        val converted = convertedPngOutcome(good)
        assertTrue(converted is ConvertedPngOutcome.Converted)
        assertEquals(good, (converted as ConvertedPngOutcome.Converted).payload)
        // null / 非 PNG 字节 / 名字没改 / MIME 没改，一律算失败
        assertEquals(ConvertedPngOutcome.Failed, convertedPngOutcome(null))
        assertFalse(isValidPngPayload(ImagePayload(jpegHeader(), "upload_1.png", "image/png")))
        assertFalse(isValidPngPayload(ImagePayload(pngHeader(), "upload_1.webp", "image/png")))
        assertFalse(isValidPngPayload(ImagePayload(pngHeader(), "upload_1.png", "image/jpeg")))
        assertFalse(isValidPngPayload(ImagePayload(ByteArray(0), "upload_1.png", "image/png")))
        assertFalse(isValidPngPayload(ImagePayload(pngHeader(), "upload_1.jpg", "image/jpeg")))
        assertEquals(
            ConvertedPngOutcome.Failed,
            convertedPngOutcome(ImagePayload(pngHeader(), "upload_1.webp", "image/png")),
        )
    }

    @Test
    fun `选图后按真实格式与上限分流`() {
        val limit = UPLOAD_LIMIT_BYTES
        assertEquals(2048 * 1024, limit)
        // 静态 PNG / JPEG 未超限：直接原样放；超限才问压缩
        assertEquals(ImagePickStep.AttachAsIs, nextAfterPick(ImageFormat.PNG, limit))
        assertEquals(ImagePickStep.AttachAsIs, nextAfterPick(ImageFormat.JPEG, 800 * 1024))
        assertEquals(ImagePickStep.AskCompress, nextAfterPick(ImageFormat.PNG, limit + 1))
        assertEquals(ImagePickStep.AskCompress, nextAfterPick(ImageFormat.JPEG, limit + 1))
        // GIF：未超限直接放，超限仍是原来的动图提示；不进入转 PNG / 压缩
        assertEquals(ImagePickStep.AttachAsIs, nextAfterPick(ImageFormat.GIF, limit))
        assertEquals(ImagePickStep.AskGifOversize, nextAfterPick(ImageFormat.GIF, limit + 1))
        // 其他静态：一律先问转 PNG；原图超限只标记 oversize，不直接问压缩
        assertEquals(ImagePickStep.AskConvert(ImageFormat.WEBP, false), nextAfterPick(ImageFormat.WEBP, 500 * 1024))
        assertEquals(ImagePickStep.AskConvert(ImageFormat.WEBP, true), nextAfterPick(ImageFormat.WEBP, limit + 1))
        assertEquals(ImagePickStep.AskConvert(ImageFormat.BMP, false), nextAfterPick(ImageFormat.BMP, 100))
        assertEquals(ImagePickStep.AskConvert(ImageFormat.HEIC, true), nextAfterPick(ImageFormat.HEIC, limit + 1))
        assertEquals(ImagePickStep.AskConvert(ImageFormat.AVIF, false), nextAfterPick(ImageFormat.AVIF, limit))
        // 认不出的格式同样先问（尝试转）；不按 MIME 猜成 JPEG 直接走原路
        assertEquals(ImagePickStep.AskConvert(ImageFormat.UNKNOWN, false), nextAfterPick(ImageFormat.UNKNOWN, 100))
        assertEquals(ImagePickStep.AskConvert(ImageFormat.UNKNOWN, true), nextAfterPick(ImageFormat.UNKNOWN, limit + 1))
        // 自定义上限同样生效
        assertEquals(ImagePickStep.AskCompress, nextAfterPick(ImageFormat.JPEG, 101, limit = 100))
    }

    @Test
    fun `原图超限时先格式提示再进入大小流程`() {
        val limit = UPLOAD_LIMIT_BYTES
        // 非 PNG / JPEG 且原图超限：第一步是格式提示（带 oversize 标记），不是静默压缩
        assertEquals(ImagePickStep.AskConvert(ImageFormat.WEBP, true), nextAfterPick(ImageFormat.WEBP, limit + 1))
        // 用户选「仍然使用原图」：下一步才问大小 / 压缩
        assertEquals(ImageOriginalStep.AskCompress, nextAfterKeepOriginal(ImageFormat.WEBP, limit + 1))
        assertEquals(ImageOriginalStep.AskCompress, nextAfterKeepOriginal(ImageFormat.HEIC, limit + 1))
        assertEquals(ImageOriginalStep.AskCompress, nextAfterKeepOriginal(ImageFormat.UNKNOWN, limit + 1))
        // 原图未超限：选「仍然使用原图」就直接用，不再打扰
        assertEquals(ImageOriginalStep.AttachAsIs, nextAfterKeepOriginal(ImageFormat.WEBP, limit))
        assertEquals(ImageOriginalStep.AttachAsIs, nextAfterKeepOriginal(ImageFormat.HEIC, 100))
        // 兜底：GIF 即使误入此路径也不转不压，超限仍走原有动图提示
        assertEquals(ImageOriginalStep.AttachAsIs, nextAfterKeepOriginal(ImageFormat.GIF, limit))
        assertEquals(ImageOriginalStep.AskGifOversize, nextAfterKeepOriginal(ImageFormat.GIF, limit + 1))
    }

    @Test
    fun `转PNG后仍超2048KB才继续压缩`() {
        val limit = UPLOAD_LIMIT_BYTES
        assertEquals(limit, 2048 * 1024)
        assertEquals(2_000_000, COMPRESS_TARGET_BYTES)
        assertEquals(ImageConvertedStep.AttachAsIs, nextAfterConvertPng(limit))
        assertEquals(ImageConvertedStep.AskCompress, nextAfterConvertPng(limit + 1))
        // 只用 2048 KB 上限判断；落在压缩目标 2,000,000 与上限之间不打扰
        assertEquals(ImageConvertedStep.AttachAsIs, nextAfterConvertPng(2_050_000))
        assertEquals(ImageConvertedStep.AttachAsIs, nextAfterConvertPng(100))
        // 自定义上限
        assertEquals(ImageConvertedStep.AskCompress, nextAfterConvertPng(51, limit = 50))
    }

    @Test
    fun `压缩结果必须真的达标才算成功`() {
        val jpegBytes = jpegHeader(32)
        val good = ImagePayload(jpegBytes, "upload_1.jpg", "image/jpeg")
        assertTrue(compressionOutcome(good) is CompressionOutcome.Compressed)
        assertEquals(CompressionOutcome.Compressed(good), compressionOutcome(good))
        // null（压不下来 / 解码失败）→ 失败，如实告知
        assertEquals(CompressionOutcome.Failed, compressionOutcome(null))
        // 超过目标（哪怕比 2048 KB 上限小）→ 失败
        assertEquals(
            CompressionOutcome.Failed,
            compressionOutcome(ImagePayload(jpegHeader(33), "upload_1.jpg", "image/jpeg"), targetBytes = 32),
        )
        // 空的 / 不是 JPEG 字节 / 名字与 MIME 没跟着改 → 都不算成功
        assertEquals(
            CompressionOutcome.Failed,
            compressionOutcome(ImagePayload(ByteArray(0), "upload_1.jpg", "image/jpeg")),
        )
        assertEquals(
            CompressionOutcome.Failed,
            compressionOutcome(ImagePayload(pngHeader(), "upload_1.jpg", "image/jpeg")),
        )
        assertEquals(
            CompressionOutcome.Failed,
            compressionOutcome(ImagePayload(jpegBytes, "upload_1.png", "image/jpeg")),
        )
        assertEquals(
            CompressionOutcome.Failed,
            compressionOutcome(ImagePayload(jpegBytes, "upload_1.jpg", "image/png")),
        )
        // 恰好等于目标：达标（≤）
        assertTrue(
            compressionOutcome(
                ImagePayload(jpegHeader(32), "upload_1.jpg", "image/jpeg"),
                targetBytes = 32,
            ) is CompressionOutcome.Compressed,
        )
    }

    @Test
    fun `EXIF八种方向映射到旋转与翻转变换`() {
        // 1 正常；2 水平翻转；3 旋转 180；4 垂直翻转；5 转置；6 旋转 90；7 横置；8 旋转 270
        val normal = exifTransformFor(1)
        assertTrue(normal.isIdentity)
        assertEquals(0, normal.rotationDegrees)
        assertFalse(normal.flipHorizontal)
        assertFalse(normal.flipVertical)
        assertEquals(ExifTransform(rotationDegrees = 90), exifTransformFor(6))
        assertEquals(ExifTransform(rotationDegrees = 180), exifTransformFor(3))
        assertEquals(ExifTransform(rotationDegrees = 270), exifTransformFor(8))
        assertEquals(ExifTransform(flipHorizontal = true), exifTransformFor(2))
        assertEquals(ExifTransform(flipVertical = true), exifTransformFor(4))
        assertEquals(ExifTransform(rotationDegrees = 90, flipHorizontal = true), exifTransformFor(5))
        assertEquals(ExifTransform(rotationDegrees = 270, flipHorizontal = true), exifTransformFor(7))
        // 缺失 / 不认识的 orientation 一律按原样
        for (orientation in listOf(0, 9, 99, -1)) assertTrue(exifTransformFor(orientation).isIdentity)
        // 90 / 270 与两种转置交换宽高
        assertTrue(exifTransformFor(6).swapsDimensions)
        assertTrue(exifTransformFor(8).swapsDimensions)
        assertTrue(exifTransformFor(5).swapsDimensions)
        assertTrue(exifTransformFor(7).swapsDimensions)
        assertFalse(exifTransformFor(1).swapsDimensions)
        assertFalse(exifTransformFor(2).swapsDimensions)
        assertFalse(exifTransformFor(3).swapsDimensions)
        assertFalse(exifTransformFor(4).swapsDimensions)
    }

    @Test
    fun `按EXIF方向转正后的宽高`() {
        assertEquals(400 to 300, exifOrientedSize(400, 300, 1))
        assertEquals(400 to 300, exifOrientedSize(400, 300, 2))
        assertEquals(400 to 300, exifOrientedSize(400, 300, 3))
        assertEquals(400 to 300, exifOrientedSize(400, 300, 4))
        assertEquals(300 to 400, exifOrientedSize(400, 300, 5))
        assertEquals(300 to 400, exifOrientedSize(400, 300, 6))
        assertEquals(300 to 400, exifOrientedSize(400, 300, 7))
        assertEquals(300 to 400, exifOrientedSize(400, 300, 8))
        // 未知方向不动；坏尺寸原样返回
        assertEquals(400 to 300, exifOrientedSize(400, 300, 0))
        assertEquals(0 to 0, exifOrientedSize(0, 0, 6))
    }

    @Test
    fun `存相册与上传共用同一份真实格式识别`() {
        assertEquals("png" to "image/png", sniffFormat(pngHeader()))
        assertEquals("jpg" to "image/jpeg", sniffFormat(jpegHeader()))
        assertEquals("gif" to "image/gif", sniffFormat(gifHeader()))
        assertEquals("webp" to "image/webp", sniffFormat(webpHeader()))
        assertEquals("bmp" to "image/bmp", sniffFormat(bmpHeader()))
        assertEquals("heic" to "image/heic", sniffFormat(isoBmff("heic", "mif1")))
        assertEquals("avif" to "image/avif", sniffFormat(isoBmff("avif", "mif1")))
        assertEquals("tiff" to "image/tiff", sniffFormat(tiffHeader()))
        assertNull(sniffFormat(byteArrayOf(1, 2, 3, 4)))
    }

    @Test
    fun `GIF一律不转换为PNG`() = runBlocking {
        // 走真实转换入口也会被格式守卫拦下，不会解码 / 编码成 PNG
        val gif = ImagePayload(gifHeader(), "upload_1.gif", "image/gif")
        assertNull(convertToPng(gif))
    }

    @Test
    fun `图片处理会话令牌只让最新一轮异步结果落地`() {
        val gate = ImageImportGate()
        val first = gate.begin()
        assertTrue(gate.isCurrent(first))
        // 新一轮开始：上一轮还没回来的读取 / 转换 / 压缩结果一律不再落地
        val second = gate.begin()
        assertFalse(gate.isCurrent(first))
        assertTrue(gate.isCurrent(second))
        // 再开一轮（例如用户换了一张图）：第二轮结果也失效
        val third = gate.begin()
        assertFalse(gate.isCurrent(second))
        assertTrue(gate.isCurrent(third))
        // 未知 / 过期令牌不能冒充当前轮
        assertFalse(gate.isCurrent(0L))
        assertFalse(gate.isCurrent(-1L))
        assertFalse(gate.isCurrent(third + 1))
    }

    // ---------------------------------------------------------------- 五套配色与 Token 表（下一版本 #3）

    /** 用户确认的 Token表-v3：48 个 Material 角色，顺序与 JSON `roles` 一致。 */
    private val approvedRoleTokens = listOf(
        "primary", "onPrimary", "primaryContainer", "onPrimaryContainer",
        "secondary", "onSecondary", "secondaryContainer", "onSecondaryContainer",
        "tertiary", "onTertiary", "tertiaryContainer", "onTertiaryContainer",
        "error", "onError", "errorContainer", "onErrorContainer",
        "background", "onBackground", "surface", "onSurface",
        "surfaceVariant", "onSurfaceVariant",
        "surfaceContainerLowest", "surfaceContainerLow", "surfaceContainer",
        "surfaceContainerHigh", "surfaceContainerHighest",
        "surfaceBright", "surfaceDim", "surfaceTint",
        "outline", "outlineVariant",
        "inverseSurface", "inverseOnSurface", "inversePrimary", "scrim",
        "primaryFixed", "primaryFixedDim", "onPrimaryFixed", "onPrimaryFixedVariant",
        "secondaryFixed", "secondaryFixedDim", "onSecondaryFixed", "onSecondaryFixedVariant",
        "tertiaryFixed", "tertiaryFixedDim", "onTertiaryFixed", "onTertiaryFixedVariant",
    )

    /** M3 1.3.1 的 ColorScheme 没有字段的 12 个 Fixed 扩展角色。 */
    private val fixedRoleTokens = setOf(
        "primaryFixed", "primaryFixedDim", "onPrimaryFixed", "onPrimaryFixedVariant",
        "secondaryFixed", "secondaryFixedDim", "onSecondaryFixed", "onSecondaryFixedVariant",
        "tertiaryFixed", "tertiaryFixedDim", "onTertiaryFixed", "onTertiaryFixedVariant",
    )

    /** WCAG 2.x 相对亮度（sRGB）。 */
    private fun relativeLuminance(color: Color): Double {
        fun channel(c: Float): Double {
            val v = c.toDouble()
            return if (v <= 0.04045) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val a = relativeLuminance(fg)
        val b = relativeLuminance(bg)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    /** 视觉稿的徽标底衬算法：按 sRGB 通道叠加后四舍五入（PO 16% / 订阅 18%）。 */
    private fun blendOver(fg: Color, bg: Color, alpha: Float): Color {
        fun mix(f: Float, b: Float): Float {
            val v = f * alpha + b * (1f - alpha)
            return kotlin.math.round(v * 255f) / 255f
        }
        return Color(mix(fg.red, bg.red), mix(fg.green, bg.green), mix(fg.blue, bg.blue))
    }

    /** 从 M3 1.3.1 的 ColorScheme 里取实际落地的值；Fixed 角色在 1.3.1 没有对应字段。 */
    private fun ColorScheme.colorOf(role: M3Role): Color = when (role) {
        M3Role.Primary -> primary
        M3Role.OnPrimary -> onPrimary
        M3Role.PrimaryContainer -> primaryContainer
        M3Role.OnPrimaryContainer -> onPrimaryContainer
        M3Role.Secondary -> secondary
        M3Role.OnSecondary -> onSecondary
        M3Role.SecondaryContainer -> secondaryContainer
        M3Role.OnSecondaryContainer -> onSecondaryContainer
        M3Role.Tertiary -> tertiary
        M3Role.OnTertiary -> onTertiary
        M3Role.TertiaryContainer -> tertiaryContainer
        M3Role.OnTertiaryContainer -> onTertiaryContainer
        M3Role.Error -> error
        M3Role.OnError -> onError
        M3Role.ErrorContainer -> errorContainer
        M3Role.OnErrorContainer -> onErrorContainer
        M3Role.Background -> background
        M3Role.OnBackground -> onBackground
        M3Role.Surface -> surface
        M3Role.OnSurface -> onSurface
        M3Role.SurfaceVariant -> surfaceVariant
        M3Role.OnSurfaceVariant -> onSurfaceVariant
        M3Role.SurfaceContainerLowest -> surfaceContainerLowest
        M3Role.SurfaceContainerLow -> surfaceContainerLow
        M3Role.SurfaceContainer -> surfaceContainer
        M3Role.SurfaceContainerHigh -> surfaceContainerHigh
        M3Role.SurfaceContainerHighest -> surfaceContainerHighest
        M3Role.SurfaceBright -> surfaceBright
        M3Role.SurfaceDim -> surfaceDim
        M3Role.SurfaceTint -> surfaceTint
        M3Role.Outline -> outline
        M3Role.OutlineVariant -> outlineVariant
        M3Role.InverseSurface -> inverseSurface
        M3Role.InverseOnSurface -> inverseOnSurface
        M3Role.InversePrimary -> inversePrimary
        M3Role.Scrim -> scrim
        else -> error("M3 1.3.1 的 ColorScheme 没有 ${role.token} 字段（Fixed 只是扩展参考）")
    }

    @Test
    fun `五套配色的稳定id与显示名按确认口径映射`() {
        // 显示名固定为 海青（默认）/ 晴沙 / 松烟 / 夜航 / 暮紫；旧美术名不再出现在用户可见文案里。
        val expected = listOf(
            Triple("sea", "海青", "青白底 · 海青主色"),
            Triple("apricot", "晴沙", "米杏底 · 陶土主色"),
            Triple("pine", "松烟", "灰绿底 · 松绿主色"),
            Triple("night", "夜航", "雾蓝底 · 靛蓝主色"),
            Triple("dusk", "暮紫", "藕紫底 · 梅紫主色"),
        )
        assertEquals(5, ThemePalette.entries.size)
        assertEquals(expected.map { it.first }, ThemePalette.entries.map { it.id })
        assertEquals(expected.map { it.second }, ThemePalette.entries.map { it.displayName })
        assertEquals(expected.map { it.third }, ThemePalette.entries.map { it.subtitle })
        assertEquals(ThemePalette.SEA, ThemePalette.DEFAULT)
        assertEquals("海青", ThemePalette.DEFAULT.displayName)

        // 五套副文案同一句式（底色 · 主色），不写色值、不混「现有观感」。
        val subtitleFormat = Regex("^[^#\\s]+底 · [^#\\s]+主色$")
        val oldArtNames = setOf("暖杏", "松烟绿", "夜航蓝", "暖杏 / 陶土", "暮紫 / 藕紫")
        ThemePalette.entries.forEach { palette ->
            assertTrue("id 必须是稳定 ASCII：${palette.id}", palette.id.matches(Regex("^[a-z]+$")))
            assertFalse("旧美术名不应出现在显示名：${palette.displayName}", palette.displayName in oldArtNames)
            assertTrue("副文案格式不统一：${palette.subtitle}", subtitleFormat.matches(palette.subtitle))
        }
    }

    @Test
    fun `配色读取只认稳定id_非法与缺失一律回落海青`() {
        // 缺失 / 空 / 手改坏 / 旧美术名：全部回落默认海青。
        listOf(null, "", "   ", "bogus", "暖杏", "松烟绿", "夜航蓝", "sea-light", "0", "5").forEach { raw ->
            assertEquals(
                "非法值 ${raw ?: "<null>"} 必须回落海青",
                ThemePalette.SEA,
                ThemePalette.fromStored(raw),
            )
        }
        ThemePalette.entries.forEach { palette ->
            assertEquals(palette, ThemePalette.fromStored(palette.id))
            // 大小写与首尾空白不影响稳定 id 的识别
            assertEquals(palette, ThemePalette.fromStored("  ${palette.id.uppercase()}  "))
        }
        assertEquals(5, ThemePalette.entries.map { it.id }.toSet().size)
        // ASCII id 沿用视觉稿旧美术 key：晴沙 = apricot，松烟 = pine，夜航 = night。
        assertEquals("晴沙", ThemePalette.fromStored("apricot").displayName)
        assertEquals("松烟", ThemePalette.fromStored("pine").displayName)
        assertEquals("夜航", ThemePalette.fromStored("night").displayName)
    }

    @Test
    fun `五套浅深都有完整的48个Material角色`() {
        assertEquals(48, approvedRoleTokens.size)
        assertEquals(48, approvedRoleTokens.toSet().size)
        assertEquals("M3Role 必须与 Token表-v3 的 48 个角色逐项对齐", approvedRoleTokens, M3Role.entries.map { it.token })
        // M3 1.3.1 的 ColorScheme 只支持 36 个；12 个 Fixed 只是扩展参考，不能冒充已接入。
        assertEquals(36, M3Role.materialRoles.size)
        assertEquals(fixedRoleTokens, M3Role.entries.filterNot { it.inMaterialColorScheme }.map { it.token }.toSet())
        assertTrue(M3Role.materialRoles.none { it.token in fixedRoleTokens })

        ThemePalette.entries.forEach { palette ->
            val tokens = paletteTokens(palette)
            listOf("light" to tokens.light, "dark" to tokens.dark).forEach { (mode, scheme) ->
                assertEquals("$palette/$mode 角色数", 48, scheme.roles.size)
                assertEquals("$palette/$mode 角色集合", M3Role.entries.toSet(), scheme.roles.keys)
                assertTrue("$palette/$mode 不能有未指定色", scheme.roles.values.none { it == Color.Unspecified })
                assertTrue("$palette/$mode 必须是实色", scheme.roles.values.all { it.alpha == 1f })
            }
            assertNotEquals("${palette.id} 的浅深必须各自成套", tokens.light.roles, tokens.dark.roles)
        }
        // 五套确实不是同一套换名：浅 / 深的主色、底色、主容器色两两不同。
        for (mode in listOf("light", "dark")) {
            fun roleOf(role: M3Role) = ThemePalette.entries.map {
                (if (mode == "light") paletteTokens(it).light else paletteTokens(it).dark)[role]
            }
            assertEquals("$mode 的 primary 必须五套各不相同", 5, roleOf(M3Role.Primary).toSet().size)
            assertEquals("$mode 的 background 必须五套各不相同", 5, roleOf(M3Role.Background).toSet().size)
            assertEquals("$mode 的 primaryContainer 必须五套各不相同", 5, roleOf(M3Role.PrimaryContainer).toSet().size)
        }
    }

    @Test
    fun `海青默认取v3合并值且与旧观感关键锚点一致`() {
        val sea = paletteTokens(ThemePalette.SEA)
        // 浅色：海青 + 合并进 v3 的局部修正（outline / PO 橙 / 引用绿 / 链接蓝）。
        assertEquals(Color(0xFF10656F), sea.light[M3Role.Primary])
        assertEquals(Color(0xFFF5F9FA), sea.light[M3Role.Background])
        assertEquals(Color(0xFF67787A), sea.light[M3Role.Outline])
        assertEquals(Color(0xFF8D4B0F), sea.light.semantic.poAccent)
        assertEquals(Color(0xFF00655B), sea.light.semantic.subscribed)
        assertEquals(Color(0xFF1B6FB5), sea.light.semantic.link)
        assertEquals(Color(0xFF5B7320), sea.light.semantic.quote)
        // 深色：独立取值，不是把浅色原样搬过去。
        assertEquals(Color(0xFF7FD5E1), sea.dark[M3Role.Primary])
        assertEquals(Color(0xFF121A1B), sea.dark[M3Role.Surface])
        assertEquals(Color(0xFFE8A05C), sea.dark.semantic.poAccent)
        assertEquals(Color(0xFF5493C8), sea.dark.semantic.link)
        assertEquals(Color(0xFF7C973D), sea.dark.semantic.quote)
        // SAGE 红底白字 + 独立红字（extra），五套共用同一红但深色红字不同。
        assertEquals(Color(0xFFC62828), sea.light.semantic.sage)
        assertEquals(Color(0xFFC62828), sea.dark.semantic.sage)
        assertEquals(Color(0xFFFFFFFF), sea.light.semantic.onSage)
        assertEquals(Color(0xFFAC2127), sea.light.semantic.sageText)
        assertEquals(Color(0xFFFFABA9), sea.dark.semantic.sageText)
    }

    @Test
    fun `36个可用角色全部装进ColorScheme且浅深各自独立`() {
        ThemePalette.entries.forEach { palette ->
            val tokens = paletteTokens(palette)
            val light = tokens.light.toColorScheme(dark = false)
            val dark = tokens.dark.toColorScheme(dark = true)
            // 逐个角色核对：除了能编译，还必须真的落到 ColorScheme 上。
            M3Role.materialRoles.forEach { role ->
                assertEquals(
                    "${palette.id}/light 的 ${role.token} 没有装进 ColorScheme",
                    tokens.light[role],
                    light.colorOf(role),
                )
                assertEquals(
                    "${palette.id}/dark 的 ${role.token} 没有装进 ColorScheme",
                    tokens.dark[role],
                    dark.colorOf(role),
                )
            }
            // 本次特别补齐的角色：error 系列、onTertiary*、surfaceTint、inversePrimary、最高容器。
            assertEquals(tokens.light[M3Role.OnError], light.onError)
            assertEquals(tokens.light[M3Role.ErrorContainer], light.errorContainer)
            assertEquals(tokens.light[M3Role.OnErrorContainer], light.onErrorContainer)
            assertEquals(tokens.dark[M3Role.OnTertiary], dark.onTertiary)
            assertEquals(tokens.dark[M3Role.OnTertiaryContainer], dark.onTertiaryContainer)
            assertEquals(tokens.dark[M3Role.SurfaceTint], dark.surfaceTint)
            assertEquals(tokens.dark[M3Role.InversePrimary], dark.inversePrimary)
            assertEquals(tokens.dark[M3Role.SurfaceContainerHighest], dark.surfaceContainerHighest)
            assertNotEquals("${palette.id} 的浅深表面不能相同", light.surface, dark.surface)
            assertNotEquals("${palette.id} 的浅深 error 必须各自取值", light.error, dark.error)
        }
    }

    @Test
    fun `语义色与extra完整搬到AppColors`() {
        ThemePalette.entries.forEach { palette ->
            val tokens = paletteTokens(palette)
            listOf("light" to tokens.light, "dark" to tokens.dark).forEach { (mode, scheme) ->
                val s = scheme.semantic
                val app = s.toAppColors()
                assertEquals("${palette.id}/$mode poAccent", s.poAccent, app.poAccent)
                assertEquals("${palette.id}/$mode subscribed", s.subscribed, app.subscribed)
                assertEquals("${palette.id}/$mode sage", s.sage, app.sage)
                assertEquals("${palette.id}/$mode sageText", s.sageText, app.sageText)
                assertEquals("${palette.id}/$mode onSage", s.onSage, app.onSage)
                assertEquals("${palette.id}/$mode link", s.link, app.link)
                assertEquals("${palette.id}/$mode quote", s.quote, app.quote)
                assertEquals("${palette.id}/$mode disabledInk", s.disabledInk, app.disabledInk)
            }
        }
    }

    @Test
    fun `五套浅深的正文与关键语义色对比度达标`() {
        // 普通文字与语义色 ≥ 4.5:1；图标 / 边框 / 禁用图标 ≥ 3:1；徽标底衬按叠加后的实际颜色复算。
        val textPairs = listOf(
            M3Role.OnSurface to M3Role.Surface,
            M3Role.OnSurface to M3Role.Background,
            M3Role.OnSurface to M3Role.SurfaceVariant,
            M3Role.OnSurface to M3Role.SurfaceContainer,
            M3Role.OnSurface to M3Role.SurfaceContainerHighest,
            M3Role.OnSurfaceVariant to M3Role.Surface,
            M3Role.OnSurfaceVariant to M3Role.Background,
            M3Role.OnSurfaceVariant to M3Role.SurfaceVariant,
            M3Role.OnSurfaceVariant to M3Role.SurfaceContainer,
            M3Role.OnBackground to M3Role.Background,
            M3Role.OnPrimary to M3Role.Primary,
            M3Role.OnPrimaryContainer to M3Role.PrimaryContainer,
            M3Role.OnSecondary to M3Role.Secondary,
            M3Role.OnSecondaryContainer to M3Role.SecondaryContainer,
            M3Role.OnTertiary to M3Role.Tertiary,
            M3Role.OnTertiaryContainer to M3Role.TertiaryContainer,
            M3Role.OnError to M3Role.Error,
            M3Role.OnErrorContainer to M3Role.ErrorContainer,
            M3Role.InverseOnSurface to M3Role.InverseSurface,
            M3Role.InversePrimary to M3Role.InverseSurface,
            M3Role.Primary to M3Role.Surface,
            M3Role.Primary to M3Role.Background,
        )
        val failures = ArrayList<String>()
        fun requireAtLeast(what: String, fg: Color, bg: Color, min: Double) {
            val ratio = contrastRatio(fg, bg)
            if (ratio + 1e-9 < min) failures += "$what 对比度 ${"%.2f".format(ratio)} < ${"%.1f".format(min)}"
        }

        ThemePalette.entries.forEach { palette ->
            val tokens = paletteTokens(palette)
            listOf("light" to tokens.light, "dark" to tokens.dark).forEach { (mode, scheme) ->
                val label = "${palette.displayName}/$mode"
                textPairs.forEach { (fgRole, bgRole) ->
                    requireAtLeast("$label ${fgRole.token}/${bgRole.token}", scheme[fgRole], scheme[bgRole], 4.5)
                }
                val s = scheme.semantic
                val surface = scheme[M3Role.Surface]
                val surfaceVariant = scheme[M3Role.SurfaceVariant]
                requireAtLeast("$label poAccent/surface", s.poAccent, surface, 4.5)
                requireAtLeast("$label subscribed/surface", s.subscribed, surface, 4.5)
                requireAtLeast("$label link/surface", s.link, surface, 4.5)
                requireAtLeast("$label quote/surface", s.quote, surface, 4.5)
                // 串首头带与定位高亮用不透明容器色（不再是半透明叠在未知底色上），
                // 正文链接 / 引用在这里也必须达到 4.5:1。
                val opHeader = scheme[M3Role.SurfaceContainer]
                val replyHighlight = scheme[M3Role.SurfaceContainerHigh]
                requireAtLeast("$label link/OP头带", s.link, opHeader, 4.5)
                requireAtLeast("$label quote/OP头带", s.quote, opHeader, 4.5)
                requireAtLeast("$label link/定位高亮", s.link, replyHighlight, 4.5)
                requireAtLeast("$label quote/定位高亮", s.quote, replyHighlight, 4.5)
                requireAtLeast("$label sageText/surface", s.sageText, surface, 4.5)
                requireAtLeast("$label onSage/sage", s.onSage, s.sage, 4.5)
                // PO 徽标 = poAccent 字压在 poAccent 16% 的底衬上；Tips 饼干标 = subscribed 字压在 18% 底衬上。
                requireAtLeast(
                    "$label PO徽标字/16%surface底",
                    s.poAccent,
                    blendOver(s.poAccent, surface, 0.16f),
                    4.5,
                )
                requireAtLeast(
                    "$label PO徽标字/16%surfaceVariant底",
                    s.poAccent,
                    blendOver(s.poAccent, surfaceVariant, 0.16f),
                    4.5,
                )
                requireAtLeast(
                    "$label 订阅标/18%surface底",
                    s.subscribed,
                    blendOver(s.subscribed, surface, 0.18f),
                    4.5,
                )
                requireAtLeast(
                    "$label 订阅标/18%surfaceVariant底",
                    s.subscribed,
                    blendOver(s.subscribed, surfaceVariant, 0.18f),
                    4.5,
                )
                // 边框与禁用图标（disabledInk 只给图标用）。
                requireAtLeast("$label outline/surface", scheme[M3Role.Outline], surface, 3.0)
                requireAtLeast("$label outline/background", scheme[M3Role.Outline], scheme[M3Role.Background], 3.0)
                requireAtLeast("$label disabledInk/surface", s.disabledInk, surface, 3.0)
                requireAtLeast("$label disabledInk/background", s.disabledInk, scheme[M3Role.Background], 3.0)
            }
        }
        assertTrue("存在对比度不达标：\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `正文链接与引用按当前配色着色但作者指定色不动`() {
        val dusk = paletteTokens(ThemePalette.DUSK).dark.semantic
        val sea = paletteTokens(ThemePalette.SEA).light.semantic
        val html = "<a href=\"https://example.com/a\">外链</a> " +
            "<font color=\"#123456\">作者色</font> " +
            "<font color=\"#789922\">&gt;&gt;No.12345678</font>"
        val parsed = parsePostContent(html, linkColor = dusk.link, quoteColor = dusk.quote)
        val colors = parsed.text.spanStyles.map { it.item.color }
        assertNotEquals(sea.link, dusk.link)
        assertNotEquals(sea.quote, dusk.quote)
        assertTrue("链接应使用传入配色的 semantic.link", dusk.link in colors)
        assertTrue("引用应使用传入配色的 semantic.quote", dusk.quote in colors)
        assertFalse("不应继续用海青浅色链接", sea.link in colors)
        assertFalse("不应继续用海青浅色引用", sea.quote in colors)
        // 作者显式写的 #123456 必须原样保留（站点正文作者 HTML 色不改）。
        assertTrue("作者指定色必须保留", Color(0xFF123456) in colors)
        // 不传颜色时（纯文本摘要 / 单测）默认仍是海青浅色。
        val defaultColors = parsePostContent(html).text.spanStyles.map { it.item.color }
        assertTrue(sea.link in defaultColors)
        assertTrue(sea.quote in defaultColors)
        assertTrue(Color(0xFF123456) in defaultColors)
    }

    @Test
    fun `配色设置键归偏好设置且不随分库迁移`() {
        val key = SettingsStore.THEME_PALETTE_KEY
        assertEquals("theme_palette", key)
        // 归偏好设置：随备份导出、按「是否覆盖本机」规则导入；不能被标成永不导出。
        assertTrue(BackupStore.isSettingKey(key))
        assertFalse(BackupStore.isAlwaysSkipped(key))
        // 不属于任何可选导出分组：和主题 / 字号一样，偏好设置不跟着范围勾选被排除。
        assertFalse(key in BackupStore.ExportGroup.values().flatMap { BackupStore.keysOf(it) })
        // 设置留在核心库：不进任何被拆走的键组（否则升级迁移会把配色分错库）。
        listOf(
            StoreFiles.RECORD_KEYS, StoreFiles.POSITION_KEYS, StoreFiles.FEED_KEYS,
            StoreFiles.LIST_KEYS, StoreFiles.BLOCK_KEYS,
        ).forEach { group -> assertFalse("$key 不应进分库组", key in group) }
        // 与深浅模式是两个独立键，不能复用。
        assertNotEquals("theme_mode", key)
    }

    @Test
    fun `配色设置持久化且缺失或非法值读取时回落海青`() = runBlocking {
        val file = File.createTempFile("qhd-theme-palette-", ".preferences_pb")
        file.delete() // DataStore 的 produceFile 要求路径尚不存在
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val store = PreferenceDataStoreFactory.create(
            produceFile = { file },
            scope = scope,
        )
        try {
            val settings = SettingsStore(store)
            // 缺失 → 默认海青（老用户升级后观感不变）。
            assertEquals(ThemePalette.SEA, settings.themePaletteFlow.first())
            // 设置后持久化：直接用同一个库的另一个 SettingsStore 实例读，仍是所选配色。
            settings.setThemePalette(ThemePalette.NIGHT)
            assertEquals(ThemePalette.NIGHT, settings.themePaletteFlow.first())
            assertEquals(ThemePalette.NIGHT, SettingsStore(store).themePaletteFlow.first())
            // 手改坏的 / 未知值：读取回落海青，而不是崩掉或留空。
            val rawKey = stringPreferencesKey(SettingsStore.THEME_PALETTE_KEY)
            store.edit { it[rawKey] = "not-a-palette" }
            assertEquals(ThemePalette.SEA, settings.themePaletteFlow.first())
            // 键被删掉 → 也回落海青。
            store.edit { it.remove(rawKey) }
            assertEquals(ThemePalette.SEA, settings.themePaletteFlow.first())
        } finally {
            scope.cancel()
            runCatching { file.delete() }
        }
    }

    // ---------------------------------------------------------------- 引导与单一使用说明内容表（#10）

    private val threadHintTriggers = listOf(
        GuideHints.TRIGGER_THREAD_GESTURES,
        GuideHints.TRIGGER_THREAD_PAGING_PO,
        GuideHints.TRIGGER_THREAD_QUOTE,
    )
    private val feedHintTriggers = listOf(
        GuideHints.TRIGGER_FEED_RETURN,
        GuideHints.TRIGGER_FEED_CATEGORY_MANAGE,
    )

    @Test
    fun `引导内容表_id唯一且文案非空`() {
        assertTrue("内容表不能为空", GuideHints.topics.size >= 20)
        assertEquals(emptyList<String>(), GuideHints.duplicateIds())
        assertEquals(emptyList<String>(), GuideHints.blankTopicIds())
        assertTrue(
            "id 应使用稳定的 ASCII 小写标识",
            GuideHints.topics.all { it.id.matches(Regex("[a-z0-9_]+")) },
        )
        // 提示卡 / 使用说明 / 欢迎卡逐字共用同一段文案，首尾不能夹空白
        assertTrue(GuideHints.topics.all { it.title == it.title.trim() && it.body == it.body.trim() })
        // 每个分组至少有一个词条（使用说明按任务分组）
        GuideSection.entries.forEach { section ->
            assertTrue("分组 ${section.title} 没有词条", GuideHints.topicsIn(section).isNotEmpty())
        }
    }

    @Test
    fun `引导内容表_被引用的提示与欢迎主题都存在`() {
        assertTrue(GuideHints.triggerTopics.isNotEmpty())
        assertEquals(emptyList<String>(), GuideHints.unknownHintIds())
        assertEquals(emptyList<String>(), GuideHints.missingWelcomeIds())
        assertEquals(
            setOf(
                "thread_gestures",
                "thread_paging_po",
                "thread_reply_quote",
                "feed_return_state",
                "category_manage",
            ),
            GuideHints.hintTopics().map { it.id }.toSet(),
        )
        // 每个提示主题在使用说明里恰好一条（同一张表，不另抄一份）
        GuideHints.hintTopics().forEach { hint ->
            assertEquals(1, GuideHints.topics.count { it.id == hint.id })
            assertEquals(hint, GuideHints.byId(hint.id))
            assertTrue(GuideHints.topicsIn(hint.section).contains(hint))
        }
        // 首次欢迎的三段全部来自内容表
        assertEquals(
            listOf("basics_about", "basics_three_areas", "basics_first_visit"),
            GuideHints.welcomeTopics().map { it.id },
        )
        assertTrue(GuideHints.welcomeTopics().all { it in GuideHints.topics })
    }

    @Test
    fun `引导内容表_旧错误文案已删干净`() {
        val text = GuideHints.allText()
        // 旧串内提示写「双击标题行可回到顶部并刷新」，代码实际只回顶不刷新
        assertFalse(text.contains("回到顶部并刷新"))
        // 旧使用说明写「落在默认分类」，现行实现是「全部」
        assertFalse(text.contains("落在默认分类"))
        // 旧「本版新增」手写版本卡不再有
        assertFalse(text.contains("本版新增"))
        // 双击语义要明确写「不会刷新」，刷新入口写清「更多」菜单
        val gestures = GuideHints.byId("thread_gestures")!!
        assertTrue(gestures.body.contains("不会刷新"))
        assertTrue(gestures.body.contains("更多"))
        // 订阅返回保留写「原分类」、离开订阅页回「全部」
        val back = GuideHints.byId("feed_return_state")!!
        assertTrue(back.body.contains("原分类"))
        assertTrue(back.body.contains("全部"))
        // 版本改动只指更新记录，不在这里维护第二份版本说明
        assertTrue(text.contains("更新记录"))
    }

    @Test
    fun `引导内容表_覆盖本轮真实变更与新名称`() {
        fun textOf(id: String) = GuideHints.byId(id)?.body.orEmpty()
        // 返回保留 (#8) / 返回层级 (#9)
        assertTrue(textOf("feed_return_state").contains("搜索"))
        assertTrue(textOf("navigation_back").contains("返回"))
        // 顶栏 PO 与第二栏 (#1)
        val po = textOf("thread_paging_po")
        assertTrue(po.contains("只看 PO") && po.contains("第二栏") && po.contains("页码"))
        assertTrue("横竖屏顶栏说明应统一", po.contains("横竖屏") && po.contains("同一套顶栏"))
        assertFalse("双栏旧顶栏口径已过期", po.contains("原来的位置"))
        // 引用撤销 (#7)
        val quote = textOf("thread_reply_quote")
        assertTrue(quote.contains("撤销") && quote.contains("已插入引用"))
        // 发送前选饼干 (#2)
        val cookie = textOf("post_cookie_choose")
        assertTrue(cookie.contains("发送前选择饼干") && cookie.contains("用这块发送"))
        assertTrue("关闭询问时应说明内联选择仍在", cookie.contains("关闭时") && cookie.contains("发送框里仍保留"))
        // 新版本检测与公告（1.3.22）
        val update = textOf("data_update")
        assertTrue(
            update.contains("应用内下载") && update.contains("发布串") &&
                update.contains("同一版本只自动提示一次"),
        )
        // 图片转 PNG (#4)
        val img = textOf("post_image_format")
        assertTrue(img.contains("转换为 PNG") && img.contains("GIF"))
        // 分类搜索与拖动 (#5 / #6)
        val cat = textOf("category_manage")
        assertTrue(cat.contains("搜索") && cat.contains("拖动") && cat.contains("箭头"))
        // 五套配色 (#3)：必须用实际显示名
        val palette = textOf("appearance_palettes")
        listOf("海青", "晴沙", "松烟", "夜航", "暮紫").forEach {
            assertTrue("配色说明缺少显示名 $it", palette.contains(it))
        }
        // 草稿语义修正：回应草稿只在本次运行内保留、图片不随草稿保存
        val draft = textOf("post_draft")
        assertTrue(draft.contains("本次运行内保留"))
        assertTrue(draft.contains("图片也不随草稿保存"))
    }

    @Test
    fun `引导内容表_可搜索且按任务分组`() {
        assertEquals(GuideHints.topics, GuideHints.search(""))
        assertEquals(GuideHints.topics, GuideHints.search("   "))
        assertTrue(GuideHints.search("PNG").any { it.id == "post_image_format" })
        assertTrue("搜索应大小写不敏感", GuideHints.search("png").any { it.id == "post_image_format" })
        assertTrue(GuideHints.search("配色").any { it.id == "appearance_palettes" })
        assertTrue(GuideHints.search("引用").any { it.id == "thread_reply_quote" })
        assertEquals(emptyList<GuideTopic>(), GuideHints.search("不存在的关键词zzz"))
        // 分组视图不重不漏：使用说明就是内容表的视图
        val grouped = GuideSection.entries.flatMap { GuideHints.topicsIn(it) }
        assertEquals(GuideHints.topics, grouped)
    }

    @Test
    fun `引导提示_总开关关闭时一律不弹`() {
        assertNull(GuideHints.pickHint(false, emptySet(), threadHintTriggers))
        assertNull(GuideHints.pickHint(false, setOf("feed_return_state"), feedHintTriggers))
        // 总开关默认开
        assertTrue(GuideHintState().enabled)
    }

    @Test
    fun `引导提示_按触发顺序选择且一次只出一条`() {
        val first = GuideHints.pickHint(true, emptySet(), threadHintTriggers)
        assertEquals("thread_gestures", first?.id)
        // 看过第一条后 → 轮到下一条（多页串才有的页码提示）
        val second = GuideHints.pickHint(true, setOf("thread_gestures"), threadHintTriggers)
        assertEquals("thread_paging_po", second?.id)
        val third = GuideHints.pickHint(
            true,
            setOf("thread_gestures", "thread_paging_po"),
            threadHintTriggers,
        )
        assertEquals("thread_reply_quote", third?.id)
        // 单页串只带手势与引用触发点：不会把不适用的页码提示塞进来
        val singlePage = listOf(GuideHints.TRIGGER_THREAD_GESTURES, GuideHints.TRIGGER_THREAD_QUOTE)
        assertEquals(
            "thread_reply_quote",
            GuideHints.pickHint(true, setOf("thread_gestures"), singlePage)?.id,
        )
        // 没有触发点 / 只有未知触发点 → 不弹
        assertNull(GuideHints.pickHint(true, emptySet(), emptyList()))
        assertNull(GuideHints.pickHint(true, emptySet(), listOf("no.such.trigger")))
    }

    @Test
    fun `引导提示_已看状态按id互不串且看过不再弹`() {
        // 看过订阅提示，不妨碍串内提示
        assertEquals("thread_gestures", GuideHints.pickHint(true, setOf("feed_return_state"), threadHintTriggers)?.id)
        // 看过串内手势，不妨碍订阅提示
        assertEquals(
            "feed_return_state",
            GuideHints.pickHint(true, setOf("thread_gestures"), feedHintTriggers)?.id,
        )
        // 看过分类管理，不影响返回保留；两个都看过 → 订阅侧不再弹
        assertEquals(
            "feed_return_state",
            GuideHints.pickHint(true, setOf("category_manage"), feedHintTriggers)?.id,
        )
        assertNull(
            GuideHints.pickHint(
                true,
                setOf("feed_return_state", "category_manage"),
                feedHintTriggers,
            ),
        )
        // 全部看过 → 不再弹
        val allThreadSeen = threadHintTriggers.map { GuideHints.triggerTopics.getValue(it) }.toSet()
        assertNull(GuideHints.pickHint(true, allThreadSeen, threadHintTriggers))
        // 未知的已看 id 不占用任何主题（不会误吞提示）
        assertEquals("thread_gestures", GuideHints.pickHint(true, setOf("some_other_hint"), threadHintTriggers)?.id)
    }

    @Test
    fun `引导提示_已看id编码往返且保留未知id`() {
        assertEquals("", GuideHints.encodeSeen(emptyList()))
        assertEquals("a,b,c", GuideHints.encodeSeen(listOf(" c ", "a", "b", "a", "")))
        assertEquals(setOf("a", "b", "c"), GuideHints.parseSeen(" a, b ,,c "))
        assertEquals(emptySet<String>(), GuideHints.parseSeen(null))
        // 新版本写入的未知 id 原样保留：旧版本导入后再升级不应重复弹
        val raw = "thread_gestures,future_hint"
        assertEquals(setOf("thread_gestures", "future_hint"), GuideHints.parseSeen(raw))
        assertEquals(
            setOf("thread_gestures", "future_hint"),
            GuideHints.seenIds(raw, legacyThreadHintDismissed = false),
        )
        assertEquals("future_hint,thread_gestures", GuideHints.encodeSeen(GuideHints.parseSeen(raw)))
    }

    @Test
    fun `引导提示_旧全局提示键只兼容旧的手势提示`() {
        // 旧键是「串详情顶部提示已关」，只对应旧的手势提示，不吞掉新增主题
        assertEquals(setOf("thread_gestures"), GuideHints.seenIds(null, legacyThreadHintDismissed = true))
        assertEquals(
            setOf("thread_gestures", "feed_return_state"),
            GuideHints.seenIds("feed_return_state", legacyThreadHintDismissed = true),
        )
        assertFalse("feed_return_state" in GuideHints.seenIds(null, legacyThreadHintDismissed = true))
        // 旧用户：旧键为 true 时不再看到手势提示，但新的提示仍可各出现一次（总开关开着的话）
        val fromLegacy = GuideHints.seenIds(null, legacyThreadHintDismissed = true)
        assertEquals("thread_paging_po", GuideHints.pickHint(true, fromLegacy, threadHintTriggers)?.id)
    }

    @Test
    fun `引导提示_备份导入按id并集而不是覆盖`() {
        // 两边各自看过不同提示：并集保留，不是覆盖也不是布尔 or
        assertEquals(
            "feed_return_state,thread_gestures",
            GuideHints.mergeSeenIds("thread_gestures", "feed_return_state"),
        )
        // 本机为空：采用备份里的；备份为空 / 没有新 id：不改本机（返回 null）
        assertEquals("category_manage", GuideHints.mergeSeenIds(null, "category_manage"))
        assertNull(GuideHints.mergeSeenIds("category_manage", ""))
        // incoming 没有带来新 id → 返回 null（调用方不写回，避免无意义重写）
        assertNull(GuideHints.mergeSeenIds("thread_gestures", "thread_gestures"))
        assertNull(GuideHints.mergeSeenIds("thread_gestures", null))
        assertNull(GuideHints.mergeSeenIds("thread_gestures", " , "))
        assertNull(GuideHints.mergeSeenIds(null, null))
        // 未知 id（更新版本写入）也原样保留，再升级回去不会重复弹
        assertEquals(
            "future_hint,thread_gestures",
            GuideHints.mergeSeenIds("thread_gestures", "future_hint"),
        )
    }

    @Test
    fun `引导提示_本地状态默认开启且按id记录与总开关生效`() = runBlocking {
        val file = File.createTempFile("qhd-guide-hints-", ".preferences_pb")
        file.delete() // DataStore 的 produceFile 要求路径尚不存在
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val store = PreferenceDataStoreFactory.create(produceFile = { file }, scope = scope)
        try {
            val settings = SettingsStore(store)
            // 缺失 → 默认开、无已看
            assertEquals(GuideHintState(enabled = true, seen = emptySet()), settings.guideHintStateFlow.first())
            assertTrue(settings.guideHintsEnabledFlow.first())
            // 记一条：只影响这一条
            settings.markGuideHintSeen("feed_return_state")
            assertEquals(setOf("feed_return_state"), settings.guideHintStateFlow.first().seen)
            // 换一个实例读同一库也一样（真的落盘了）
            assertEquals(setOf("feed_return_state"), SettingsStore(store).guideHintStateFlow.first().seen)
            // 再记一条：并集，按 id 分开
            settings.markGuideHintSeen("thread_gestures")
            assertEquals(
                setOf("feed_return_state", "thread_gestures"),
                settings.guideHintStateFlow.first().seen,
            )
            // 关总开关：enabled=false，已看记录不丢；重新打开后仍在
            settings.setGuideHintsEnabled(false)
            assertFalse(settings.guideHintsEnabledFlow.first())
            assertFalse(settings.guideHintStateFlow.first().enabled)
            assertTrue(settings.guideHintStateFlow.first().seen.contains("thread_gestures"))
            settings.setGuideHintsEnabled(true)
            assertTrue(settings.guideHintStateFlow.first().enabled)
            // 旧版 thread_hint_dismissed=true 映射为 thread_gestures 已看（不吞别的）
            store.edit { it[booleanPreferencesKey("thread_hint_dismissed")] = true }
            store.edit { it.remove(stringPreferencesKey(SettingsStore.SEEN_GUIDE_HINTS_KEY)) }
            assertEquals(setOf("thread_gestures"), settings.guideHintStateFlow.first().seen)
            // 旧键生效时再标记一条新提示：旧键映射也一并固化进新键
            settings.markGuideHintSeen("category_manage")
            assertEquals(
                setOf("category_manage", "thread_gestures"),
                settings.guideHintStateFlow.first().seen,
            )
        } finally {
            scope.cancel()
            runCatching { file.delete() }
        }
    }

    @Test
    fun `引导提示_开关归偏好设置且已看id进备份`() {
        val enabledKey = SettingsStore.GUIDE_HINTS_ENABLED_KEY
        assertEquals("guide_hints_enabled", enabledKey)
        // 总开关是偏好设置：随备份导出、导入时只在勾选覆盖本机时覆盖
        assertTrue(BackupStore.isSettingKey(enabledKey))
        assertFalse(BackupStore.isAlwaysSkipped(enabledKey))
        assertFalse(enabledKey in BackupStore.ExportGroup.values().flatMap { BackupStore.keysOf(it) })

        val seenKey = SettingsStore.SEEN_GUIDE_HINTS_KEY
        assertEquals("seen_guide_hints", seenKey)
        // 已看 id 不是布尔开关；导出时始终附带（不受范围勾选影响），导入走按 id 并集
        assertFalse("已看 id 不是偏好设置开关", BackupStore.isSettingKey(seenKey))
        assertFalse("已看状态要随备份附带，不能永远跳过", BackupStore.isAlwaysSkipped(seenKey))
        assertFalse(seenKey in BackupStore.ExportGroup.values().flatMap { BackupStore.keysOf(it) })
        // 两者都留在核心库：不能掉进任何被拆走的高频 / 大体积分组
        listOf(
            StoreFiles.RECORD_KEYS, StoreFiles.POSITION_KEYS, StoreFiles.FEED_KEYS,
            StoreFiles.LIST_KEYS, StoreFiles.BLOCK_KEYS,
        ).forEach { group ->
            assertFalse("$enabledKey 不应进分库组", enabledKey in group)
            assertFalse("$seenKey 不应进分库组", seenKey in group)
        }
        // 不再用旧的全局单个键管理所有提示
        assertNotEquals("thread_hint_dismissed", seenKey)
        assertNotEquals("whats_new_seen", seenKey)
        // 旧「本版新增」的已看版本号仍被跳过（旧备份兼容），但新代码不再读写它
        assertTrue(BackupStore.isAlwaysSkipped("whats_new_seen"))
    }

    // ------------------------------------------------ 新版本检测与公告合并（1.3.22）

    private val testSha = "a".repeat(64)

    private fun updateManifestJson(
        version: String = "1.3.22",
        code: Int = 102,
        sha: String = testSha,
        size: Long = 2_879_886L,
    ): String {
        val apk = "7Isle-$version-release.apk"
        return """{
          "schema":1,
          "versionName":"$version",
          "versionCode":$code,
          "apk":"$apk",
          "apkUrl":"https://github.com/1077DONG/7Isle/releases/download/v$version/$apk",
          "sha256":"$sha",
          "size":$size,
          "tag":"v$version",
          "releaseUrl":"https://github.com/1077DONG/7Isle/releases/tag/v$version",
          "threadTid":69655993
        }""".trimIndent()
    }

    private fun updateApiJson(version: String = "1.3.22"): String {
        val apk = "7Isle-$version-release.apk"
        return """{
          "tag_name":"v$version",
          "html_url":"https://github.com/1077DONG/7Isle/releases/tag/v$version",
          "body":"七号岛 $version 更新\n{version:$version;code:102}",
          "assets":[
            {"name":"$apk","browser_download_url":"https://github.com/1077DONG/7Isle/releases/download/v$version/$apk","size":2879886},
            {"name":"$apk.sha256","browser_download_url":"https://github.com/1077DONG/7Isle/releases/download/v$version/$apk.sha256","size":64}
          ]
        }""".trimIndent()
    }

    private fun updateRelease(
        version: String = "1.3.22",
        code: Int? = 102,
        source: UpdateReleaseSource = UpdateReleaseSource.MANIFEST,
    ): UpdateRelease = UpdateRelease(
        versionName = version,
        versionCode = code,
        apkName = "7Isle-$version-release.apk",
        apkUrl = "https://github.com/1077DONG/7Isle/releases/download/v$version/7Isle-$version-release.apk",
        sha256 = testSha,
        size = 2_879_886L,
        releaseUrl = "https://github.com/1077DONG/7Isle/releases/tag/v$version",
        source = source,
    )

    @Test
    fun `更新公告版本标记_精确支持三位版本与字母后缀`() {
        assertEquals(
            VersionMarker("1.3.22", 102),
            UpdateCenter.parseReleaseMarker("七号岛 1.3.22 更新公告\n正文内容\n{version:1.3.22;code:102}"),
        )
        // 1.4.1、1.3.19k、1.4.1a 都要精确接受
        assertEquals(VersionMarker("1.4.1", 105), UpdateCenter.parseReleaseMarker("{version:1.4.1;code:105}"))
        assertEquals(VersionMarker("1.3.19k", 98), UpdateCenter.parseReleaseMarker("  { version : 1.3.19k ; code : 98 }  "))
        assertEquals(VersionMarker("1.4.1a", 106), UpdateCenter.parseReleaseMarker("{version:1.4.1a;code:106}"))
        // 自然语言里的版本号不算标记；缺 code、两位版本、混在句子里、出现两次都不算
        assertNull(UpdateCenter.parseReleaseMarker("版本：1.3.22"))
        assertNull(UpdateCenter.parseReleaseMarker("{version:1.3.22}"))
        assertNull(UpdateCenter.parseReleaseMarker("{version:1.4;code:105}"))
        assertNull(UpdateCenter.parseReleaseMarker("前缀 {version:1.3.22;code:102}"))
        assertNull(
            UpdateCenter.parseReleaseMarker(
                "{version:1.3.22;code:102}\n{version:1.3.23;code:103}",
            ),
        )
        // 1.3.23 审核 P2-4：必须在全文末尾（后文只能空白），中间夹畸形标记/第二个花括号候选也拒绝
        assertNull(UpdateCenter.parseReleaseMarker("正文\n{version:1.3.22;code:102}\n后记"))
        assertNull(UpdateCenter.parseReleaseMarker("正文\n{version:1.3.22;code:102}\n{version:oops;code:103}"))
        assertNull(UpdateCenter.parseReleaseMarker("正文\n{version:1.3.22;code:102}\n{code:103}"))
        assertNull(UpdateCenter.parseReleaseMarker("正文\n{version:1.3.22;code:102\n后记"))
        assertNull(UpdateCenter.parseReleaseMarker("正文\n{version:oops;code:103\n{version:1.3.22;code:102}"))
        // 大小写畸形标记也算候选并拒绝（1.3.24 审核 P3）
        assertNull(UpdateCenter.parseReleaseMarker("正文\n{VERSION:1.3.22;CODE:102}"))
        assertNull(UpdateCenter.parseReleaseMarker("正文\n{VERSION:oops;CODE:102}\n{version:1.3.22;code:102}"))
        assertEquals(
            VersionMarker("1.3.22", 102),
            UpdateCenter.parseReleaseMarker("正文\n{version:1.3.22;code:102}\n  \n"),
        )
        // 展示时剥掉标记行，正文保留
        assertEquals(
            "七号岛 1.3.22 更新公告\n正文内容",
            UpdateCenter.stripReleaseMarker("七号岛 1.3.22 更新公告\n正文内容\n{version:1.3.22;code:102}"),
        )
    }

    @Test
    fun `更新清单_版本资产地址和校验值必须完全匹配`() {
        val manifest = UpdateCenter.parseManifest(updateManifestJson())
        assertNotNull(manifest)
        assertEquals("1.3.22", manifest!!.versionName)
        assertEquals(102, manifest.versionCode)
        assertEquals("7Isle-1.3.22-release.apk", manifest.apkName)
        assertEquals(testSha, manifest.sha256)
        assertEquals(69655993L, manifest.threadTid)

        // tag / 文件名 / URL / schema / sha / size 任一不对都拒绝，不能凭一半字段下载
        assertNull(UpdateCenter.parseManifest(updateManifestJson(version = "1.3.22").replace("\"tag\":\"v1.3.22\"", "\"tag\":\"v1.3.23\"")))
        assertNull(UpdateCenter.parseManifest(updateManifestJson().replace("7Isle-1.3.22-release.apk", "app-release.apk")))
        assertNull(UpdateCenter.parseManifest(updateManifestJson().replace("\"schema\":1", "\"schema\":2")))
        assertNull(UpdateCenter.parseManifest(updateManifestJson(sha = "not-a-sha")))
        assertNull(UpdateCenter.parseManifest(updateManifestJson(size = 0L)))
        assertNull(UpdateCenter.parseManifest(updateManifestJson(size = 200L * 1024 * 1024 + 1)))
        assertNull(UpdateCenter.parseManifest(updateManifestJson().replace("https://github.com/1077DONG/7Isle/releases/download/", "https://evil.example/")))
        // threadTid 必须固定 69655993：写错、写 null、缺失都拒绝（1.3.23 审核 P2-4）
        assertNull(UpdateCenter.parseManifest(updateManifestJson().replace("\"threadTid\":69655993", "\"threadTid\":1")))
        assertNull(UpdateCenter.parseManifest(updateManifestJson().replace("\"threadTid\":69655993", "\"threadTid\":null")))
        assertNull(UpdateCenter.parseManifest(updateManifestJson().replace(Regex(",\\s*\"threadTid\"\\s*:\\s*69655993"), "")))
        assertNull(UpdateCenter.parseManifest("not json"))
    }

    @Test
    fun `更新清单缺失时_GitHub_API 可兜底版本与资产`() {
        val release = UpdateCenter.parseGithubRelease(updateApiJson())
        assertNotNull(release)
        assertEquals("1.3.22", release!!.versionName)
        assertEquals(102, release.versionCode)
        assertEquals(UpdateReleaseSource.GITHUB_API, release.source)
        assertNull(release.sha256)
        assertTrue(release.shaUrl!!.endsWith("7Isle-1.3.22-release.apk.sha256"))
        assertEquals(testSha, UpdateCenter.parseSha256Asset("$testSha  7Isle-1.3.22-release.apk\n"))
        // 没有 .sha256 附件时仍可提示版本（但不能下载）；这里保留 shaUrl=null
        val noSha = UpdateCenter.parseGithubRelease(
            updateApiJson().replace(Regex(",\\s*\\{\"name\":\"7Isle-1\\.3\\.22-release\\.apk\\.sha256\"[^}]+\\}"), ""),
        )
        assertNotNull(noSha)
        assertNull(noSha!!.shaUrl)
        // API 兜底也套用 200MB 上限
        assertNull(UpdateCenter.parseGithubRelease(updateApiJson().replace("\"size\":2879886", "\"size\":209715201")))
        // API 兜底也必须命中按版本推导的固定 Release / 资产 URL，不能只查前缀白名单（1.3.24 审核 P3）
        assertNull(UpdateCenter.parseGithubRelease(updateApiJson().replace("releases/tag/v1.3.22", "releases/tag/v1.3.21")))
        assertNull(
            UpdateCenter.parseGithubRelease(
                updateApiJson().replace(
                    "https://github.com/1077DONG/7Isle/releases/download/v1.3.22/7Isle-1.3.22-release.apk",
                    "https://github.com/1077DONG/7Isle/releases/download/v1.3.21/7Isle-1.3.22-release.apk",
                ),
            ),
        )
    }

    @Test
    fun `版本号比较_数值与单字母后缀都精确`() {
        assertTrue(UpdateCenter.compareVersionNames("1.3.22", "1.3.21") > 0)
        assertTrue(UpdateCenter.compareVersionNames("1.4.1", "1.3.22") > 0)
        assertTrue(UpdateCenter.compareVersionNames("1.4.1a", "1.4.1") > 0)
        assertTrue(UpdateCenter.compareVersionNames("1.3.19l", "1.3.19k") > 0)
        assertEquals(0, UpdateCenter.compareVersionNames("1.3.21", "1.3.21"))
        assertTrue(UpdateCenter.compareVersionNames("1.3.19k", "1.3.19") > 0)
    }

    @Test
    fun `更新合并_GitHub 与同版本公告只弹一次并合并正文`() {
        val release = updateRelease()
        val announcement = UpdateAnnouncement(
            text = "七号岛 1.3.22 已发布",
            marker = VersionMarker("1.3.22", 102),
        )
        val prompt = UpdateCenter.evaluateUpdate(
            currentVersionCode = 101,
            currentVersionName = "1.3.21",
            release = release,
            announcement = announcement,
            lastNotifiedVersionCode = null,
            lastNotifiedVersionName = null,
            manual = false,
        )
        assertNotNull(prompt)
        assertEquals(UpdatePromptKind.NEW_VERSION, prompt!!.kind)
        assertEquals("1.3.22", prompt.versionName)
        assertEquals(102, prompt.versionCode)
        assertEquals(release, prompt.release)
        assertEquals("七号岛 1.3.22 已发布", prompt.announcementText)
        // 自动检查：同一版本已经弹过（无论 GitHub 还是公告先提示）就不再弹
        assertNull(
            UpdateCenter.evaluateUpdate(
                101, "1.3.21", release, announcement, 102, "1.3.22", manual = false,
            ),
        )
        // 手动检查仍能看到；但不会把同一公告再叠成第二个弹窗
        val manual = UpdateCenter.evaluateUpdate(
            101, "1.3.21", release, announcement, 102, "1.3.22", manual = true,
        )
        assertNotNull(manual)
        assertEquals(UpdatePromptKind.NEW_VERSION, manual!!.kind)
    }

    @Test
    fun `更新合并_公告版本高于清单或 GitHub 不可达时仍给三选项版本弹窗`() {
        // 公告的 code 更高：宁可提示公告的新版本，也不误报 GitHub 上较旧的清单
        val higher = UpdateCenter.evaluateUpdate(
            101,
            "1.3.21",
            updateRelease("1.3.22", 102),
            UpdateAnnouncement("下一版公告", VersionMarker("1.3.23", 103)),
            null,
            null,
            manual = false,
        )
        assertNotNull(higher)
        assertEquals(UpdatePromptKind.NEW_VERSION, higher!!.kind)
        assertEquals("1.3.23", higher.versionName)
        assertEquals(103, higher.versionCode)
        assertNull(higher.release)
        assertEquals("下一版公告", higher.announcementText)

        // GitHub 不可达（release=null）+ 公告有更高版本：仍是三选项的新版本弹窗，release 为空
        val fallback = UpdateCenter.evaluateUpdate(
            101,
            "1.3.21",
            null,
            UpdateAnnouncement("公告正文", VersionMarker("1.3.22", 102)),
            null,
            null,
            manual = false,
        )
        assertEquals(UpdatePromptKind.NEW_VERSION, fallback?.kind)
        assertNull(fallback?.release)
        assertEquals("1.3.22", fallback?.versionName)
        // 同样的公告已经提示过，自动检查不重复
        assertNull(
            UpdateCenter.evaluateUpdate(
                101,
                "1.3.21",
                null,
                UpdateAnnouncement("公告正文", VersionMarker("1.3.22", 102)),
                102,
                "1.3.22",
                manual = false,
            ),
        )
    }

    @Test
    fun `更新合并_公告功能保留且不与已提示版本重复`() {
        // GitHub 不可达 + 普通公告（无版本标记）：还是普通公告弹窗
        val generic = UpdateCenter.evaluateUpdate(
            101,
            "1.3.21",
            null,
            UpdateAnnouncement("论坛维护通知：今晚十点例行维护"),
            null,
            null,
            manual = false,
        )
        assertNotNull(generic)
        assertEquals(UpdatePromptKind.ANNOUNCEMENT, generic!!.kind)
        assertEquals("论坛维护通知：今晚十点例行维护", generic.announcementText)

        // GitHub 新版本已经先弹过；后来才到的同一版本公告不能再弹第二次
        val release = updateRelease()
        assertNull(
            UpdateCenter.evaluateUpdate(
                101,
                "1.3.21",
                release,
                UpdateAnnouncement("七号岛 1.3.22 已发布", VersionMarker("1.3.22", 102)),
                102,
                "1.3.22",
                manual = false,
            ),
        )
        // 但后续若是一条普通公告，公告功能仍要工作
        val laterAnnouncement = UpdateCenter.evaluateUpdate(
            101,
            "1.3.21",
            release,
            UpdateAnnouncement("临时维护公告"),
            102,
            "1.3.22",
            manual = false,
        )
        assertEquals(UpdatePromptKind.ANNOUNCEMENT, laterAnnouncement?.kind)
        assertEquals("临时维护公告", laterAnnouncement?.announcementText)

        // 当前版本的版本公告（尚未提示过）仍可作为普通公告看到一次；已提示过则不重复
        val currentVersionAnnouncement = UpdateAnnouncement("1.3.22 更新说明", VersionMarker("1.3.22", 102))
        assertEquals(
            UpdatePromptKind.ANNOUNCEMENT,
            UpdateCenter.evaluateUpdate(102, "1.3.22", release, currentVersionAnnouncement, null, null, false)?.kind,
        )
        assertNull(
            UpdateCenter.evaluateUpdate(102, "1.3.22", release, currentVersionAnnouncement, 102, "1.3.22", false),
        )
        // code 低于当前版本的版本标记：只当普通公告，不再作为新版本，也不能直接丢掉（1.3.24 审核 P3）
        val oldVersionAnnouncement = UpdateAnnouncement("1.3.21 的说明", VersionMarker("1.3.21", 101))
        val oldGeneric = UpdateCenter.evaluateUpdate(
            102, "1.3.22", null, oldVersionAnnouncement, null, null, manual = false,
        )
        assertEquals(UpdatePromptKind.ANNOUNCEMENT, oldGeneric?.kind)
        assertEquals("1.3.21 的说明", oldGeneric?.announcementText)
    }

    @Test
    fun `更新合并_API 兜底没有 code 时按 versionName 比较与去重`() {
        val apiRelease = updateRelease("1.3.22", null, UpdateReleaseSource.GITHUB_API)
        val prompt = UpdateCenter.evaluateUpdate(
            101, "1.3.21", apiRelease, null, null, null, manual = false,
        )
        assertEquals(UpdatePromptKind.NEW_VERSION, prompt?.kind)
        assertEquals("1.3.22", prompt?.versionName)
        assertNull(prompt?.versionCode)
        assertNull(
            UpdateCenter.evaluateUpdate(
                101, "1.3.21", apiRelease, null, null, "1.3.22", manual = false,
            ),
        )
    }

    @Test
    fun `公告读取_按白名单公告id去重_没有公告不弹空框`() {
        // 首次基线 / 计数未变不抓正文；首次已有回应只做 SEED 记 id，不弹
        assertFalse(UpdateWatch.shouldFetchAnnouncement(null, 0))
        assertTrue(UpdateWatch.shouldFetchAnnouncement(null, 3))
        assertFalse(UpdateWatch.shouldFetchAnnouncement(5L, 5))
        assertTrue(UpdateWatch.shouldFetchAnnouncement(5L, 6))
        assertEquals(
            UpdateWatch.AnnouncementAction.SEED,
            UpdateWatch.announcementAction(lastCount = null, currentCount = 3, lastAnnouncementId = null, latestAnnouncementId = 100L),
        )
        // 非白名单回复只让计数 5→6，最新白名单公告 id 没变：不重复弹旧公告
        assertEquals(
            UpdateWatch.AnnouncementAction.NONE,
            UpdateWatch.announcementAction(5, 6, 100L, 100L),
        )
        // 没有白名单 / 管理员公告：自然没有可弹的东西（P1-1）
        assertEquals(
            UpdateWatch.AnnouncementAction.NONE,
            UpdateWatch.announcementAction(5, 6, 100L, null),
        )
        // 真的有新白名单公告（id 更大）才 PROMPT
        assertEquals(
            UpdateWatch.AnnouncementAction.PROMPT,
            UpdateWatch.announcementAction(5, 6, 100L, 101L),
        )
        assertEquals(
            UpdateWatch.AnnouncementAction.PROMPT,
            UpdateWatch.announcementAction(5, 6, null, 101L),
        )
        // 记过 0 哨兵（已初始化但还没出现过白名单公告）之后，第一条白名单公告必须正常弹
        assertEquals(
            UpdateWatch.AnnouncementAction.PROMPT,
            UpdateWatch.announcementAction(0, 1, 0L, 101L),
        )
        // 计数没增加时，哪怕页面已有更新公告也不在本次弹
        assertEquals(
            UpdateWatch.AnnouncementAction.NONE,
            UpdateWatch.announcementAction(5, 5, 100L, 101L),
        )
        // 1.3.26 审核 P2-1：删楼后计数回涨 / ReplyCount 滞后时，旧计数与当前楼层不可比较；
        // 已有基线但无公告 id 的老用户保守补弹一次，新装/已有 id 才不补弹。
        assertTrue(UpdateWatch.migratedAnnouncementShouldPrompt(lastCount = 100L, lastAnnouncementId = null))
        assertTrue(UpdateWatch.migratedAnnouncementShouldPrompt(lastCount = 100L, lastAnnouncementId = null))
        assertFalse(UpdateWatch.migratedAnnouncementShouldPrompt(lastCount = null, lastAnnouncementId = null))
        assertFalse(UpdateWatch.migratedAnnouncementShouldPrompt(lastCount = 100L, lastAnnouncementId = 50L))
    }

    @Test
    fun `已提示版本_手动检查不得降级且状态只增不减`() {
        val release102 = updateRelease("1.3.22", 102)
        val release103 = updateRelease("1.3.23", 103)
        // 公告先到 103 并已提示；手动检查遇到 GitHub 还停在 102：不得弹 102、更不得回写
        assertNull(
            UpdateCenter.evaluateUpdate(
                101, "1.3.21", release102, null, 103, "1.3.23", manual = true,
            ),
        )
        assertNull(
            UpdateCenter.evaluateUpdate(
                101, "1.3.21", release102, null, 103, "1.3.23", manual = false,
            ),
        )
        // 自动检查：高于已提示最高版本才弹；同一版本不弹；手动可复显等于最高版本的提示
        assertNull(
            UpdateCenter.evaluateUpdate(
                101, "1.3.21", release103, null, 103, "1.3.23", manual = false,
            ),
        )
        assertEquals(
            UpdatePromptKind.NEW_VERSION,
            UpdateCenter.evaluateUpdate(
                101, "1.3.21", release103, null, 103, "1.3.23", manual = true,
            )?.kind,
        )
        assertEquals(
            UpdatePromptKind.NEW_VERSION,
            UpdateCenter.evaluateUpdate(
                101, "1.3.21", release103, null, 102, "1.3.22", manual = false,
            )?.kind,
        )

        val old = UpdateNotifiedVersion(103, "1.3.23")
        // 落盘合并只增不减；同一版本缺 code 时保留旧 code
        assertEquals(old, UpdateCenter.mergeNotifiedUpdate(old, 102, "1.3.22"))
        assertEquals(old, UpdateCenter.mergeNotifiedUpdate(old, 103, "1.3.23"))
        assertEquals(old, UpdateCenter.mergeNotifiedUpdate(old, null, "1.3.23"))
        // 更高版本缺 code：成对替换为新 name、清掉旧 code，不能留下 (102, "1.3.24")
        assertEquals(
            UpdateNotifiedVersion(null, "1.3.24"),
            UpdateCenter.mergeNotifiedUpdate(old, null, "1.3.24"),
        )
        assertEquals(old, UpdateCenter.mergeNotifiedUpdate(old, null, null))
        assertNull(UpdateCenter.mergeNotifiedUpdate(null, null, " "))
    }

    @Test
    fun `API无code_同版本公告补全code且清单补齐后不再重复`() {
        val apiRelease = updateRelease("1.3.23", null, UpdateReleaseSource.GITHUB_API)
        val announcement = UpdateAnnouncement("1.3.23 更新", VersionMarker("1.3.23", 103))
        val prompt = UpdateCenter.evaluateUpdate(
            102, "1.3.22", apiRelease, announcement, null, null, manual = false,
        )
        assertNotNull(prompt)
        assertEquals("1.3.23", prompt!!.versionName)
        assertEquals(103, prompt.versionCode)
        assertEquals(103, prompt.release?.versionCode)

        val recorded = UpdateCenter.mergeNotifiedUpdate(
            UpdateNotifiedVersion(102, "1.3.22"),
            prompt.release?.versionCode ?: prompt.versionCode,
            prompt.release?.versionName ?: prompt.versionName,
        )
        assertEquals(UpdateNotifiedVersion(103, "1.3.23"), recorded)
        assertNull(
            UpdateCenter.evaluateUpdate(
                102, "1.3.22", updateRelease("1.3.23", 103), announcement,
                recorded?.versionCode, recorded?.versionName, manual = false,
            ),
        )

        // 没有公告标记可补 code：按 name 记录并清旧 code；清单后来补齐 103 仍不重复自动弹
        val noMarkerPrompt = UpdateCenter.evaluateUpdate(
            102, "1.3.22", apiRelease, null, null, null, manual = false,
        )
        assertNotNull(noMarkerPrompt)
        assertNull(noMarkerPrompt!!.versionCode)
        val recordedNoCode = UpdateCenter.mergeNotifiedUpdate(
            UpdateNotifiedVersion(102, "1.3.22"), null, noMarkerPrompt.versionName,
        )
        assertEquals(UpdateNotifiedVersion(null, "1.3.23"), recordedNoCode)
        assertNull(
            UpdateCenter.evaluateUpdate(
                102, "1.3.22", updateRelease("1.3.23", 103), null,
                recordedNoCode?.versionCode, recordedNoCode?.versionName, manual = false,
            ),
        )
        // 同版本缺 code 的重复结果不能把已有正确 code 抹掉
        assertEquals(
            UpdateNotifiedVersion(102, "1.3.22"),
            UpdateCenter.mergeNotifiedUpdate(UpdateNotifiedVersion(102, "1.3.22"), null, "1.3.22"),
        )
    }

    @Test
    fun `更新下载主机_只允许 GitHub 与附件重定向域名`() {
        assertTrue(isAllowedUpdateHost("github.com"))
        assertTrue(isAllowedUpdateHost("api.github.com"))
        assertTrue(isAllowedUpdateHost("release-assets.githubusercontent.com"))
        assertTrue(isAllowedUpdateHost("objects.githubusercontent.com"))
        assertFalse(isAllowedUpdateHost("evil.example"))
        assertFalse(isAllowedUpdateHost("github.com.evil.example"))
        assertFalse(isAllowedUpdateHost("evilgithubusercontent.com"))
        assertFalse(isAllowedUpdateHost("api.github.com.evil.example"))
    }

    @Test
    fun `短回应选饼干同步长编辑器_自动默认名不清失败确认`() {
        val a = CookieProfile(id = "c1", name = "A", userHash = "AAA")
        val b = CookieProfile(id = "c2", name = "B", userHash = "BBB")
        val cookies = listOf(a, b)
        // 短回应刚选了 B（lastPost 更新）→ 长编辑器当前选中的 A 要跟着变 B（P2-7）
        assertEquals(
            "c2",
            syncedInlineCookieId(cookies, lastPostCookieId = "c2", confirmedId = null, preserveConfirmed = false, currentSelected = "c1"),
        )
        // 失败待重试且已确认 B：不能被旧的 lastPost=A 覆盖
        assertEquals(
            "c2",
            syncedInlineCookieId(cookies, lastPostCookieId = "c1", confirmedId = "c2", preserveConfirmed = true, currentSelected = "c1"),
        )
        // 没有失败待重试时，另一入口新写的 lastPost 优先于过期 confirmed
        assertEquals(
            "c1",
            syncedInlineCookieId(cookies, lastPostCookieId = "c1", confirmedId = "c2", preserveConfirmed = false, currentSelected = "c1"),
        )
        // lastPost 指向已删除饼干：保留当前有效选择，再回落第一块
        assertEquals(
            "c1",
            syncedInlineCookieId(cookies, lastPostCookieId = "gone", confirmedId = null, preserveConfirmed = false, currentSelected = "c1"),
        )
        assertEquals(
            "c1",
            syncedInlineCookieId(cookies, lastPostCookieId = null, confirmedId = null, preserveConfirmed = false, currentSelected = null),
        )
        // P2-1 反向同步：成功后 confirmed 还留着旧 A，内联/lastPost 已是 B；非失败态不得再用 A。
        assertEquals("c2", effectiveInlineCookieId(failedAttempt = false, confirmedId = "c1", inlineId = "c2"))
        // 失败待重试：仍优先已确认的 A
        assertEquals("c1", effectiveInlineCookieId(failedAttempt = true, confirmedId = "c1", inlineId = "c2"))
        assertEquals("c2", effectiveInlineCookieId(failedAttempt = true, confirmedId = null, inlineId = "c2"))
        assertEquals("c1", effectiveInlineCookieId(failedAttempt = false, confirmedId = "c1", inlineId = null))

        // P2-8：短回应失败快照里的回退名「无名氏」，在自动回填默认名字后对齐；用户自定义名字不动
        val failed = ReplySendPayload(text = "续写", title = "", name = "无名氏", image = null)
        assertEquals("默认名", failed.withAutoFilledName("默认名").name)
        assertEquals("自定义", failed.copy(name = "自定义").withAutoFilledName("默认名").name)
        assertEquals("无名氏", failed.withAutoFilledName("").name)
    }

    @Test
    fun `更新包 SHA256 与大小校验可离线验证`() {
        assertEquals(
            "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            UpdateInstall.sha256Hex("hello".toByteArray()),
        )
        val f = File.createTempFile("qhd-update-test-", ".apk")
        try {
            f.writeBytes("hello".toByteArray())
            assertNull(UpdateInstall.verifyFile(f, UpdateInstall.sha256Hex(f), 5L))
            assertNotNull(UpdateInstall.verifyFile(f, "0".repeat(64), 5L))
            assertNotNull(UpdateInstall.verifyFile(f, UpdateInstall.sha256Hex(f), 6L))
            assertTrue(UpdateInstall.verifyFile(f, null, 5L) != null)
            // 1.3.26 审核 P2-2：读取抛 I/O 异常时，verifyFile 必须返回失败原因而不是抛出崩溃
            val unreadableError = UpdateInstall.verifyFile(f, testSha, 5L) {
                throw java.io.IOException("permission denied")
            }
            assertNotNull(unreadableError)
            assertTrue(unreadableError!!.contains("读取安装包失败"))
        } finally {
            f.delete()
        }
        // 1.3.24 审核 P2-2：从系统安装器返回后的纯决策
        assertEquals(
            UpdateInstall.InstallerReturnOutcome.INSTALLED,
            UpdateInstall.decideInstallerReturn(103L, "1.3.23", 103, "1.3.23", "即使文件已清掉"),
        )
        assertEquals(
            UpdateInstall.InstallerReturnOutcome.INSTALLED,
            UpdateInstall.decideInstallerReturn(104L, "1.3.24", 103, "1.3.23", null),
        )
        assertEquals(
            UpdateInstall.InstallerReturnOutcome.CANCELED_READY,
            UpdateInstall.decideInstallerReturn(102L, "1.3.22", 103, "1.3.23", null),
        )
        assertEquals(
            UpdateInstall.InstallerReturnOutcome.INVALID_PACKAGE,
            UpdateInstall.decideInstallerReturn(102L, "1.3.22", 103, "1.3.23", "SHA-256 校验失败"),
        )
        // 没有 target code（API 兜底无标记）时按 versionName 判断是否已安装
        assertEquals(
            UpdateInstall.InstallerReturnOutcome.INSTALLED,
            UpdateInstall.decideInstallerReturn(102L, "1.3.23", null, "1.3.23", null),
        )
        assertEquals(
            UpdateInstall.InstallerReturnOutcome.CANCELED_READY,
            UpdateInstall.decideInstallerReturn(102L, "1.3.22", null, "1.3.23", null),
        )
    }

    @Test
    fun `发布串最新回复入口_路由带直达末页标记且保留上一串返回`() {
        val nav = AppNavState()
        nav.openThread(1, "上一个串", 4, "f")
        nav.openThread(69655993, "", 0, "", openLatest = true)
        val route = nav.current as Route.Thread
        assertEquals(69655993L, route.tid)
        assertTrue(route.openLatest)
        nav.pop()
        assertEquals(1L, (nav.current as Route.Thread).tid)
    }

    @Test
    fun `待安装更新元数据_可序列化并跨进程恢复`() {
        val release = updateRelease("1.3.25", 105)
        val pending = PendingUpdateInstall(
            filePath = "/cache/updates/7Isle-1.3.25-release.apk",
            versionName = "1.3.25",
            versionCode = 105,
            sha256 = testSha,
            size = release.size,
            release = release,
            announcementText = "1.3.25 更新说明",
            threadTid = 69655993L,
            releaseUrl = release.releaseUrl,
        )
        val raw = Json.encodeToString(pending)
        val back = Json.decodeFromString<PendingUpdateInstall>(raw)
        assertEquals(pending, back)
        assertTrue(back.release!!.downloadable)
        assertEquals(105, back.versionCode)
        assertEquals(69655993L, back.threadTid)
        // 旧数据/损坏 JSON 不能崩溃（调用方 runCatching 兜底）
        assertTrue(runCatching { Json.decodeFromString<PendingUpdateInstall>("not-json") }.isFailure)
    }

    // ---- #4 测试用的最小文件头（只用于格式识别，不是可解码的完整图片）

    private fun pngHeader(size: Int = 16): ByteArray =
        byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + ByteArray(size - 8)

    private fun jpegHeader(size: Int = 16): ByteArray =
        byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()) + ByteArray(size - 4)

    private fun gifHeader(version: String = "GIF89a", size: Int = 16): ByteArray =
        version.toByteArray(Charsets.US_ASCII) + ByteArray(size - 6)

    private fun webpHeader(size: Int = 20): ByteArray =
        "RIFF".toByteArray(Charsets.US_ASCII) + ByteArray(4) +
            "WEBP".toByteArray(Charsets.US_ASCII) + ByteArray(size - 12)

    private fun bmpHeader(): ByteArray {
        val out = ByteArray(32)
        out[0] = 'B'.code.toByte()
        out[1] = 'M'.code.toByte()
        out[2] = 32.toByte() // 文件大小
        out[10] = 26.toByte() // 像素数据偏移
        out[14] = 12.toByte() // BITMAPCOREHEADER
        return out
    }

    private fun tiffHeader(): ByteArray =
        byteArrayOf(0x49, 0x49, 0x2A, 0x00, 0x08, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)

    /** 拼一个 ISO BMFF 的 ftyp 盒：16 字节头（含 major brand）后每 4 字节一个兼容品牌。 */
    private fun isoBmff(major: String, vararg compatible: String): ByteArray {
        val size = 16 + compatible.size * 4
        val out = ByteArray(size)
        out[0] = (size ushr 24 and 0xFF).toByte()
        out[1] = (size ushr 16 and 0xFF).toByte()
        out[2] = (size ushr 8 and 0xFF).toByte()
        out[3] = (size and 0xFF).toByte()
        "ftyp".toByteArray(Charsets.US_ASCII).copyInto(out, 4)
        major.toByteArray(Charsets.US_ASCII).copyInto(out, 8)
        compatible.forEachIndexed { index, brand ->
            brand.toByteArray(Charsets.US_ASCII).copyInto(out, 16 + index * 4)
        }
        return out
    }

}
