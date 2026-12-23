package com.qihaodao.xdnmb

import com.qihaodao.xdnmb.data.net.CookieProvider
import com.qihaodao.xdnmb.data.net.NmbApi
import com.qihaodao.xdnmb.data.net.REPLIES_PER_PAGE
import com.qihaodao.xdnmb.data.net.TIPS_POST_ID
import com.qihaodao.xdnmb.ui.content.htmlToPlainText
import com.qihaodao.xdnmb.ui.content.parsePostContent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import kotlin.math.ceil

/**
 * 真实接口测试。走的是 App 里同一份 NmbApi 实现，用来验证：
 * 1. 请求不会卡死（曾经因为备用域名探测自锁，导致界面永远「正在载入」）
 * 2. 域名回退、饼干鉴权、分页与过滤规则都符合服务端实际行为
 *
 * 需要联网。带饼干的用例通过环境变量 QHD_TEST_COOKIE 提供凭据，缺失时自动跳过，
 * 避免把个人凭据写进源码。
 */
class LiveApiTest {

    private val api = NmbApi(NoCookie, userAgent = "QiHaoDao-Test/1.0 (JVM)")

    private object NoCookie : CookieProvider {
        override suspend fun readCookieHeader(): String? = null
        override suspend fun postCookieHeader(): String? = null
    }

    private class FixedCookie(private val value: String) : CookieProvider {
        override suspend fun readCookieHeader(): String = value
        override suspend fun postCookieHeader(): String = value
    }

    private fun cookieFromEnv(): String? =
        System.getenv("QHD_TEST_COOKIE")?.trim()?.takeIf { it.isNotEmpty() }

    private fun cookieHeaderFromEnv(): String? {
        val raw = cookieFromEnv() ?: return null
        return if (raw.contains("=")) raw else "userhash=$raw"
    }

    // ------------------------------------------------------------------ 基本连通

    @Test
    fun `能取回版块列表且包含综合版`() = runBlocking {
        val groups = api.getForumList()
        assertTrue("版块列表不应为空", groups.isNotEmpty())
        val names = groups.flatMap { it.forums }.map { it.name }
        assertTrue("应包含综合版1", names.any { it.contains("综合") })
    }

    @Test
    fun `能取回时间线列表`() = runBlocking {
        val timelines = api.getTimelineList()
        assertTrue(timelines.isNotEmpty())
        assertTrue(timelines.all { it.name.isNotBlank() })
    }

    @Test
    fun `版块串列表能正常返回且不会被备用域名探测卡死`() = runBlocking {
        val threads = api.getForumThreads(4L, 1)
        assertTrue("应返回一页串", threads.isNotEmpty())
        assertTrue("单页不应超过 20 条", threads.size <= 20)
        assertTrue(threads.all { it.id > 0 })
    }

    @Test
    fun `串详情能取回且分页规律符合预期`() = runBlocking {
        val threads = api.getForumThreads(4L, 1)
        val tid = threads.first { it.id != TIPS_POST_ID }.id

        val first = api.getThread(tid, 1)
        assertEquals(tid, first.id)
        assertNotNull(first.replyCount)

        val real = first.replies.filterNot { it.id == TIPS_POST_ID }
        assertTrue("第一页应有回应", real.isNotEmpty())

        val expectedPages = ceil((first.replyCount ?: 0) / REPLIES_PER_PAGE.toDouble()).toInt()
        assertTrue("总页数应由 ReplyCount 推算得出", expectedPages >= 1)
    }

    @Test
    fun `图床地址可探测`() = runBlocking {
        val cdn = api.getPreferredCdn()
        assertNotNull("应能探测到图床地址", cdn)
        assertTrue(cdn!!.startsWith("https://"))
    }

    @Test
    fun `真实正文能被正确解析成可读文本`() = runBlocking {
        val threads = api.getForumThreads(4L, 1)
        val withContent = threads.firstOrNull { !it.content.isNullOrBlank() }
        assumeTrue("当前页没有带正文的串", withContent != null)

        val parsed = parsePostContent(withContent!!.content)
        assertTrue("解析结果不应为空", !parsed.isEmpty)
        val plain = htmlToPlainText(withContent.content)
        assertTrue("不应残留 HTML 标签", !plain.contains("<br"))
        assertTrue("不应残留 HTML 实体", !plain.contains("&gt;"))
    }

    // ------------------------------------------------------------------ 串首 / 回应的判定
    //
    // `Api/ref` 与 `Api/thread` 的返回里**都没有 `resto`**（2026-09-28 实测），
    // 所以「这个号码是不是一个串」只能靠「拿它去开串」来判。
    // 这一组用例守住它——曾经因为用 `resto==0` 判断，把每条回应都当成了串首。

    @Test
    fun `串首能被判定为串并带回标题`() = runBlocking {
        val threads = api.getForumThreads(4L, 1)
        val tid = threads.first { it.id != TIPS_POST_ID }.id

        val kind = api.getRefKind(tid)
        assertTrue("串首应判定为 ThreadHead，实际是 $kind", kind is NmbApi.RefKind.ThreadHead)
        val post = (kind as NmbApi.RefKind.ThreadHead).post
        assertEquals(tid, post.id)
        assertNotNull("串首判定必须带回串信息（探针走超大页码）", post.replyCount)
    }

    @Test
    fun `回应号被判定为回应而不是串`() = runBlocking {
        val threads = api.getForumThreads(4L, 1)
        val tid = threads.first { it.id != TIPS_POST_ID }.id
        val first = api.getThread(tid, 1)
        val reply = first.replies.firstOrNull { it.id != TIPS_POST_ID }
        assumeTrue("这一页没有可用的回应号", reply != null)

        val kind = api.getRefKind(reply!!.id)
        assertTrue(
            "回应号必须是 Reply（否则「打开原帖」会指向一个打不开的号码），实际是 $kind",
            kind is NmbApi.RefKind.Reply,
        )
        assertEquals(reply.id, (kind as NmbApi.RefKind.Reply).post.id)
    }

    @Test
    fun `不存在的号码被判定为 NotFound`() = runBlocking {
        assertTrue(api.getRefKind(99999999L) is NmbApi.RefKind.NotFound)
    }

    // ------------------------------------------------------------------ 带饼干

    @Test
    fun `带饼干能取回订阅列表`() = runBlocking {
        val header = cookieHeaderFromEnv()
        assumeTrue("未提供 QHD_TEST_COOKIE，跳过", header != null)

        val authedApi = NmbApi(FixedCookie(header!!), userAgent = "QiHaoDao-Test/1.0 (JVM)")
        val uuid = "qhdtest" + System.currentTimeMillis().toString().takeLast(8)
        val feed = authedApi.getFeed(uuid, 1)
        assertTrue("新订阅 ID 应返回空列表而不是报错", feed.isEmpty())
    }

    @Test
    fun `无饼干发帖会得到明确的提示而不是异常`() = runBlocking {
        val result = runCatching {
            api.postReply(
                threadId = 50000002L,
                name = "无名氏",
                email = "",
                title = "",
                content = "连通性测试，不应真的发出",
                useWatermark = false,
                image = null,
            )
        }
        val error = result.exceptionOrNull()
        assertNotNull("无饼干发帖必须失败", error)
        assertTrue(
            "应提示需要饼干，实际是：${error!!.message}",
            error.message.orEmpty().contains("饼干"),
        )
    }
}
