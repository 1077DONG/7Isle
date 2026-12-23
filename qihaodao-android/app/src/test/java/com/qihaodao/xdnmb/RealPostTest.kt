package com.qihaodao.xdnmb

import com.qihaodao.xdnmb.data.net.CookieProvider
import com.qihaodao.xdnmb.data.net.NmbApi
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * 「真发一条」的端到端测试。
 *
 * 默认不会执行，必须同时满足：
 *   QHD_ALLOW_REAL_POST=1   显式授权发真实内容
 *   QHD_TEST_COOKIE=...     提供饼干
 *
 * 只允许向已获用户明确授权的测试沙盒串「七号岛客户端连通性测试」发**回复**。
 * 绝不新建真实串、也不发往其它串或版块；这是刻意写死的白名单，改代码才能绕开。
 */
class RealPostTest {

    private companion object {
        const val SANDBOX_TID = 69512524L
    }

    private class FixedCookie(private val value: String) : CookieProvider {
        override suspend fun readCookieHeader(): String = value
        override suspend fun postCookieHeader(): String = value
    }

    @Test
    fun `在已授权沙盒串内发一条测试回复并确认真的落库`() {
        val allow = System.getenv("QHD_ALLOW_REAL_POST") == "1"
        assumeTrue("未显式授权（QHD_ALLOW_REAL_POST=1），跳过真实发帖", allow)

        val raw = System.getenv("QHD_TEST_COOKIE")?.trim()?.takeIf { it.isNotEmpty() }
        assumeTrue("未提供饼干，跳过真实发帖", raw != null)

        val cookie = if (raw!!.contains("=")) raw else "userhash=$raw"
        val api = NmbApi(FixedCookie(cookie), userAgent = "QiHaoDao/1.0 (client-smoke-test)")

        runBlocking {
            val stamp = System.currentTimeMillis()
            val content = buildString {
                append("【七号岛客户端连通性测试】\n")
                append("这是一条沙盒串内的开发测试回复，用于验证客户端回复链路。\n")
                append("验证内容：multipart 表单、饼干鉴权、回复结果回查。\n")
                append("（测试标记 qhd-$stamp）")
            }

            val result = api.postReply(
                threadId = SANDBOX_TID,
                name = "无名氏",
                email = "",
                title = "",
                content = content,
                useWatermark = false,
                image = null,
            )

            // 关键：不只看接口返回值，还要回查服务端确认真的写进去了
            val confirmed = api.confirmLastPost(SANDBOX_TID)
            assertNotNull("回复后应能回查到该楼", confirmed)
            assertTrue("回查到的回复必须属于授权沙盒串", confirmed?.resto == SANDBOX_TID)
            assertTrue(
                "回查到的内容应包含测试标记，实际=${confirmed?.content}",
                confirmed?.content?.contains("qhd-") == true,
            )
            println("[REALPOST] 沙盒回复成功 tid=$SANDBOX_TID pid=${confirmed?.id} 接口返回=${result.message}")
        }
    }
}
