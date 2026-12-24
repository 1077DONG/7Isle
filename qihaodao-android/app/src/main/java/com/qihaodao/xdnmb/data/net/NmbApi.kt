package com.qihaodao.xdnmb.data.net

import android.os.Build
import com.qihaodao.xdnmb.BuildConfig
import com.qihaodao.xdnmb.data.model.ApiErrorDto
import com.qihaodao.xdnmb.data.model.CdnPathDto
import com.qihaodao.xdnmb.data.model.ForumGroup
import com.qihaodao.xdnmb.data.model.PostDto
import com.qihaodao.xdnmb.data.model.ThreadDto
import com.qihaodao.xdnmb.data.model.TimelineDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.TimeUnit

/** 每页回复数固定 19 条（第 1 页为楼主 + 19 条回复）。 */
const val REPLIES_PER_PAGE = 19

/** 全站置顶提示帖的固定 id，每个分页都会出现在首位。 */
const val TIPS_POST_ID = 9999999L

/**
 * 一个远超实际页数的页码，用来「只问元信息、不要回应」。
 *
 * 2026-09-28 实测：超范围页码**不会**被夹回最后一页，服务端照常返回串首的
 * id / fid / title / content / ReplyCount，`Replies` 里只剩全站提示帖
 * （id=9999999，客户端本来就过滤掉）。常见串约 0.5–2 KB，
 * 而 `Api/ref` 一次就有 0.45 KB，因此这是目前最省的「探针」写法。
 */
const val OUT_OF_RANGE_PAGE = 999999

/** 公告源。不在站点 Api 下，是社区维护的独立地址，其他客户端也用它。 */
const val NOTICE_URL = "https://nmb.ovear.info/nmb-notice.json"

/** 公告数据：date 是版本号，变化即代表有新公告。 */
@kotlinx.serialization.Serializable
data class NoticeDto(
    val content: String = "",
    val date: Long = 0L,
    val enable: Boolean = false,
)

/**
 * GitHub 公开文本 / API 的拉取结果（1.3.22）。
 *
 * status 为 0 表示传输层失败（离线、DNS、超时）；非 0 才表示拿到了 HTTP 状态。
 * App 只在 status != 0 且清单不可用时才尝试 API 兜底，避免网络断开时连打两次。
 */
data class PublicTextResponse(
    val status: Int,
    val body: String?,
)

/**
 * 更新相关请求的允许主机（1.3.23）：
 * GitHub 发布页面 / API 及 GitHub 的 Release 附件重定向域名（*.githubusercontent.com）。
 * 不把清单或重定向里的任意主机当成可下载来源。
 */
internal fun isAllowedUpdateHost(host: String): Boolean {
    val h = host.lowercase()
    return h == "github.com" || h == "api.github.com" || h.endsWith(".githubusercontent.com")
}

private const val MAX_UPDATE_REDIRECTS = 5
private val UPDATE_REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

/**
 * 版规抓取结果。
 *
 * [needsCookie] 与「这版就是没写版规」必须分开：前者换一块有权限的饼干还能看，
 * 后者怎么试都没有。以前两种都表现为「取不到」，用户只会以为客户端坏了。
 */
data class ForumRule(
    val html: String? = null,
    val needsCookie: Boolean = false,
)
data class ImagePayload(
    val bytes: ByteArray,
    val fileName: String,
    val mimeType: String,
)

data class PostResult(
    val threadId: Long? = null,
    val postId: Long? = null,
    val message: String = "",
)

/**
 * 备用域名重探的限频闸门（1.3.1g）。
 *
 * 存在的理由只有一条：**失败路径会放大请求**。一次请求在传输层失败（域名解析不了、
 * 连接被拒、读超时）之后，客户端会去问一遍 `backupUrl` 拿最新的镜像表，而问的时候
 * 又是逐个域名一次。冷启动那一轮同时有好几个请求，网络一抖动就是七八个请求同时失败，
 * 于是探测本身变成十几次请求——偏偏这是站点最虚弱的时候。
 *
 * 域名表更新是个「开关」，不是每次失败都需要的实时信息：60 秒内只探一次，
 * 已探到的镜像在下一次请求的首次尝试里就会用上（`candidateBases()` 含全部已知域名）。
 */
internal class BackupProbeGate(private val cooldownMs: Long) {
    private val lastAt = java.util.concurrent.atomic.AtomicLong(0L)

    /** 认领一次探测：距上次超过 [cooldownMs] 才算认领成功。并发调用只有一个能成。 */
    fun claim(now: Long = System.currentTimeMillis()): Boolean {
        val last = lastAt.get()
        if (last != 0L && now - last < cooldownMs) return false
        return lastAt.compareAndSet(last, now)
    }
}

interface CookieProvider {
    /** 用于浏览请求的 Cookie 头，形如 userhash=xxxx */
    suspend fun readCookieHeader(): String?

    /** 用于发帖请求的 Cookie 头 */
    suspend fun postCookieHeader(): String?
}

object NoCookieProvider : CookieProvider {
    override suspend fun readCookieHeader(): String? = null
    override suspend fun postCookieHeader(): String? = null
}

/**
 * X 岛接口客户端。
 *
 * 域名策略参考其他客户端：主域名失败时自动切到备用域名，
 * 并通过 Api/backupUrl 拉取官方备用域名列表。
 *
 * 饼干的取值必须原样保留百分号编码（形如 `userhash=%D0%D1...`，虚构示例），
 * 服务端自己会做解码，任何本地解码都会导致鉴权失败。
 */
class NmbApi(
    private val cookieProvider: CookieProvider,
    private val userAgent: String = defaultUserAgent(),
) {
    companion object {
        val BOOTSTRAP_BASES = listOf(
            "https://www.nmbxd1.com/",
            "https://api.nmb.best/",
        )

        const val DEFAULT_CDN = "https://image.nmb.best"

        private const val BACKUP_URL_PATH = "backupUrl"

        /**
         * 两次备用域名重探之间的最短间隔（1.3.1g）。
         *
         * 取 60 秒：比一次浏览会话的抖动周期长，又短到「换个网络环境」之后
         * 能及时拿到新镜像表。理由见 [BackupProbeGate]。
         */
        private const val BACKUP_PROBE_COOLDOWN_MS = 60_000L

        /** 单次请求的硬超时。宁可报错，也不能让界面一直转圈。 */
        private const val REQUEST_TIMEOUT_MILLIS = 45_000L

        fun defaultUserAgent(): String {
            val model = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android"
            return "Mozilla/5.0 (Linux; Android ${Build.VERSION.RELEASE}; $model) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36 " +
                "QiHaoDao/${BuildConfig.VERSION_NAME}"
        }

        fun normalizeBase(raw: String): String {
            var v = raw.trim().removeSuffix("/")
            if (v.endsWith("/Api", ignoreCase = true)) v = v.dropLast(4)
            if (v.endsWith("/api")) v = v.dropLast(4)
            return v.removeSuffix("/") + "/"
        }

        fun apiSegment(base: String): String =
            if (base.contains("nmbxd", ignoreCase = true)) "Api" else "api"

        /**
         * 只读接口都在 /Api/（或 /api/）下面，但**发帖接口在站点根路径**下：
         * 正确地址是 https://www.nmbxd1.com/Home/Forum/doPostThread.html。
         * 若误拼成 /Api/Home/... 服务端会回「非法操作:Home」。
         */
        fun buildPostUrl(base: String, path: String): String =
            normalizeBase(base) + path

        fun normalizeCdn(raw: String?): String? {
            val v = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return v.removeSuffix("/")
                .removeSuffix("/thumb")
                .removeSuffix("/image")
                .removeSuffix("/")
                .takeIf { it.isNotEmpty() }
        }

        /** 组装图片地址；img 字段本身可能已经是完整 URL。 */
        fun imageUrl(cdnBase: String?, img: String?, ext: String?, thumb: Boolean): String? {
            val path = img?.takeIf { it.isNotBlank() } ?: return null
            if (path.startsWith("http://") || path.startsWith("https://")) return path
            val base = cdnBase?.takeIf { it.isNotBlank() } ?: DEFAULT_CDN
            val folder = if (thumb) "thumb" else "image"
            return "$base/$folder/$path${ext.orEmpty()}"
        }

        /** 把内容里的相对地址补全成绝对地址。 */
        fun absolutize(url: String?, base: String = "https://www.nmbxd1.com"): String? {
            val v = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return when {
                v.startsWith("//") -> "https:$v"
                v.startsWith("/") -> base + v
                v.startsWith("http") -> v
                else -> base + "/" + v
            }
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(80, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    /**
     * 更新元信息专用客户端（1.3.22）：单次检查最多两次请求，超时短、不重试；
     * 不携带站点饼干，也不参与站点域名 / 镜像探测。
     */
    private val updateMetaClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    /** 应用内更新包下载专用客户端：只连 GitHub，不重试、不带任何凭据。 */
    private val updateDownloadClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(180, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val backupMutex = Mutex()

    /** 失败路径上的重探限频（1.3.1g）：网络抖动时不让每个请求各探一遍镜像表。 */
    private val backupProbeGate = BackupProbeGate(BACKUP_PROBE_COOLDOWN_MS)

    @Volatile
    private var activeBase: String = BOOTSTRAP_BASES.first()

    @Volatile
    private var knownBases: List<String> = BOOTSTRAP_BASES

    @Volatile
    private var backupsLoaded = false

    val currentBase: String get() = activeBase

    // ------------------------------------------------------------------ 基础请求

    private fun buildUrl(base: String, path: String, params: List<Pair<String, String>>): String {
        val sb = StringBuilder(normalizeBase(base))
            .append(apiSegment(base))
            .append('/')
            .append(path)
        val query = params.joinToString("&") { (k, v) -> "$k=${encodeQuery(v)}" }
        if (query.isNotEmpty()) sb.append('?').append(query)
        return sb.toString()
    }

    /** 发帖优先用主站域名，api.* 这类镜像不一定提供发帖入口。 */
    private fun postBase(): String =
        candidateBases().firstOrNull { base ->
            val host = base.substringAfter("://").substringBefore('/')
            !host.startsWith("api.")
        } ?: activeBase

    private fun encodeQuery(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8")

    private fun execute(request: Request): Response =
        try {
            client.newCall(request).execute()
        } catch (io: IOException) {
            throw NmbNetworkException("网络连接失败，请检查网络后重试", io)
        }

    private fun candidateBases(): List<String> {
        val current = activeBase
        return buildList {
            add(current)
            addAll(knownBases.filterNot { it == current })
        }
    }

    /**
     * 取回接口原始文本，内部完成域名回退与错误识别。
     * 服务端明确的业务错误会直接抛出，不触发域名切换。
     */
    private suspend fun fetch(
        path: String,
        params: List<Pair<String, String>> = emptyList(),
        useReadCookie: Boolean = true,
        cookieOverride: String? = null,
    ): String = withContext(Dispatchers.IO) {
        // 兜底超时：任何情况下都不该让界面无限转圈
        withTimeoutOrNull(REQUEST_TIMEOUT_MILLIS) {
            runFetch(path, params, useReadCookie, cookieOverride)
        } ?: throw NmbNetworkException("请求超时，请检查网络后重试")
    }

    private suspend fun runFetch(
        path: String,
        params: List<Pair<String, String>>,
        useReadCookie: Boolean,
        cookieOverride: String?,
    ): String {
        val attempted = LinkedHashSet<String>()
        var lastError: Throwable? = null

        suspend fun tryBases(bases: List<String>): String? {
            for (base in bases) {
                if (!attempted.add(base)) continue
                try {
                    val cookie = cookieOverride ?: if (useReadCookie) {
                        cookieProvider.readCookieHeader()
                    } else {
                        null
                    }
                    val request = Request.Builder()
                        .url(buildUrl(base, path, params))
                        .apply {
                            header("User-Agent", userAgent)
                            header("Accept", "*/*")
                            if (!cookie.isNullOrBlank()) header("Cookie", cookie)
                        }
                        .get()
                        .build()

                    val response = execute(request)
                    val body = response.use { it.body?.string().orEmpty() }
                    throwIfServerError(body, response.code)
                    activeBase = normalizeBase(base)
                    return body
                } catch (business: NmbBusinessException) {
                    throw business
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (other: Throwable) {
                    lastError = other
                }
            }
            return null
        }

        tryBases(candidateBases())?.let { body ->
            // backupUrl 自己就来自这里，绝不能再去触发一次备用域名探测（会自锁）
            if (path != BACKUP_URL_PATH) loadBackupUrlsIfNeeded()
            return body
        }

        // 首次尝试已覆盖全部已知域名。只有「域名表可能过期」这一种情况才需要重探，
        // 而这件事 60 秒做一次就够（见 BackupProbeGate）：并发失败的七八个请求
        // 不该各自再探一遍 —— 那会把一次网络抖动放大成十几次请求。
        if (path != BACKUP_URL_PATH && backupProbeGate.claim()) {
            runCatching { refreshBackupUrls() }
            tryBases(candidateBases())?.let { return it }
        }

        throw when (val e = lastError) {
            is NmbException -> e
            null -> NmbBusinessException("请求失败，请稍后重试")
            else -> NmbNetworkException("请求失败：${e.message ?: "未知错误"}", e)
        }
    }

    /**
     * 首次拉取镜像表。
     *
     * 这里以前有个持续放大：`backupsLoaded` 只有在**探测成功**时才置位，
     * 于是镜像表接口一旦挂了（404、解析失败、临时错误），之后**每一次成功的业务请求**
     * 都会再补一次探测 —— 平时翻一页就是一个请求，那段时间翻一页变成两三个，
     * 而且都在同一把锁里排队。现在同样受 [BackupProbeGate] 约束：失败就等下一分钟。
     */
    private suspend fun loadBackupUrlsIfNeeded() {
        if (backupsLoaded) return
        backupMutex.withLock {
            if (backupsLoaded) return
            if (!backupProbeGate.claim()) return
            val boot = candidateBases()
            for (base in boot) {
                val extras = runCatching { requestBackupUrls(base) }.getOrNull() ?: continue
                knownBases = (BOOTSTRAP_BASES + extras.map(::normalizeBase)).distinct()
                backupsLoaded = true
                return
            }
        }
    }

    private suspend fun refreshBackupUrls() {
        for (base in candidateBases()) {
            val extras = runCatching { requestBackupUrls(base) }.getOrNull() ?: continue
            knownBases = (BOOTSTRAP_BASES + extras.map(::normalizeBase)).distinct()
            activeBase = normalizeBase(base)
            backupsLoaded = true
            return
        }
    }

    /** 直接发一次 backupUrl 请求，不走 fetch，避免与探测互斥锁相互等待。 */
    private suspend fun requestBackupUrls(base: String): List<String> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(buildUrl(base, BACKUP_URL_PATH, emptyList()))
            .header("User-Agent", userAgent)
            .get()
            .build()
        val response = execute(request)
        val body = response.use { it.body?.string().orEmpty() }
        parse<List<String>>(body, BACKUP_URL_PATH)
    }

    private fun throwIfServerError(body: String, code: Int) {
        if (code >= 500) throw NmbBusinessException("服务器错误（$code）")
        if (body.contains("系统发生错误")) {
            val h1 = ERROR_H1.find(body)?.groupValues?.getOrNull(1)?.trim()
            if (!h1.isNullOrEmpty()) throw NmbBusinessException(h1)
        }
        if (body.trim().startsWith("{")) {
            val dto = runCatching { json.decodeFromString<ApiErrorDto>(body) }.getOrNull()
            if (dto?.success == false) {
                throw NmbBusinessException(dto.error?.takeIf { it.isNotBlank() } ?: "接口请求失败")
            }
        }
    }

    private inline fun <reified T> parse(body: String, path: String): T {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) throw NmbBusinessException("服务端返回了空内容")

        if (T::class != String::class) {
            val element = runCatching { json.parseToJsonElement(trimmed) }.getOrNull()
                ?: throw NmbParseException("数据解析失败（$path）")
            if (element is JsonPrimitive && element.isString) {
                val msg = element.contentOrNull?.takeIf { it.isNotBlank() }
                if (msg != null) throw NmbBusinessException(msg)
            }
            if (element is JsonNull) throw NmbBusinessException("服务端返回了空内容")
        }

        return try {
            json.decodeFromString<T>(trimmed)
        } catch (se: SerializationException) {
            throw NmbParseException("数据解析失败（$path）", se)
        }
    }

    // ------------------------------------------------------------------ 只读接口

    suspend fun getForumList(): List<ForumGroup> =
        parse(fetch("getForumList"), "getForumList")

    suspend fun getTimelineList(): List<TimelineDto> =
        parse(fetch("getTimelineList"), "getTimelineList")

    suspend fun getForumThreads(fid: Long, page: Int): List<ThreadDto> =
        parse(
            fetch("showf", listOf("id" to fid.toString(), "page" to page.toString())),
            "showf",
        )

    /**
     * 时间线。
     *
     * 编号必须走**查询参数** `timeline?id=N`：路径段写法 `timeline/N` 会被服务端
     * 直接忽略，无饼干时任何 N 都返回同一份综合线内容（2026-09-27 实测：
     * `timeline/1`、`timeline/7`、`timeline/999` 返回完全相同；带饼干后
     * `?id=1` 与 `?id=7` 内容明显不同，`?id=999` 回落综合线）。
     * 这也是「生活线显示综合线内容」的根因。
     */
    suspend fun getTimelineThreads(timelineId: Long, page: Int): List<ThreadDto> =
        parse(
            fetch("timeline", listOf("id" to timelineId.toString(), "page" to page.toString())),
            "timeline",
        )

    suspend fun getThread(tid: Long, page: Int): ThreadDto =
        parse(
            fetch("thread", listOf("id" to tid.toString(), "page" to page.toString())),
            "thread",
        )

    /**
     * 只取一个串的元信息，用来补齐订阅列表的回应数。
     *
     * 订阅接口 `feed/` **不返回 `ReplyCount`**（2026-09-27 实测：只给 id / fid / now /
     * user_hash / title / content / admin），而订阅页要显示「+N 新回应」就必须知道
     * 每个串当前的回应数，所以只能逐个补一次。
     *
     * 用 [OUT_OF_RANGE_PAGE] 探针而不是第 1 页：订阅页补回应数纯属「问个数」，
     * 第 1 页要带回 19 条回应，探针只回串首信息 + `ReplyCount`，常见串约 0.5–2 KB，
     * 几十上百个订阅逐个补时这点差别就是流量与服务器压力（2026-09-29 改）。
     */
    suspend fun getThreadReplyCount(tid: Long): Int =
        getThread(tid, OUT_OF_RANGE_PAGE).replyCount ?: 0

    /**
     * 同 [getThreadReplyCount]，但**取不到时返回 null**，把「0 条回应」与「没取到」分开。
     *
     * 更新提示要用这个（1.3.2b）：标记串起初就是 0 条回应，若把它和「没取到」混成 0，
     * 基线就永远建不起来，第一次更新必然漏报。
     */
    suspend fun getThreadReplyCountOrNull(tid: Long): Int? =
        getThread(tid, OUT_OF_RANGE_PAGE).replyCount

    suspend fun getFeed(uuid: String, page: Int): List<ThreadDto> =
        parse(
            fetch("feed/", listOf("uuid" to uuid, "page" to page.toString())),
            "feed",
        )

    suspend fun addFeed(uuid: String, tid: Long): String =
        parse(fetch("addFeed", listOf("uuid" to uuid, "tid" to tid.toString())), "addFeed")

    suspend fun delFeed(uuid: String, tid: Long): String =
        parse(fetch("delFeed", listOf("uuid" to uuid, "tid" to tid.toString())), "delFeed")

    /**
     * 校验当前饼干是否真的有效。
     *
     * 只有 `getLastPost` 能验出来：它是需要鉴权的接口，服务端对**无效饼干**返回
     * `null`，对**有效但还没发过言的账号**返回 `[]`。其它只读接口（版块、串、
     * 订阅）都不需要鉴权，拿它们验饼干等于永远通过——2026-09-27 实测确认。
     */
    suspend fun verifyCookie(): Boolean {
        val body = fetch("getLastPost", cookieOverride = cookieProvider.postCookieHeader()).trim()
        return body.isNotEmpty() && body != "null"
    }

    /**
     * 服务端记录的「我的最后一条发言」，用于发帖结果确认与我的回复同步。
     *
     * [cookieHeader] 传这次**实际发帖用的那块饼干**（1.3.0b）。以前不传、只认默认那块，
     * 于是用非默认饼干发出后，回查拿到的是另一块饼干的最后一条，永远对不上。
     */
    suspend fun getLastPost(cookieHeader: String? = null): PostDto? {
        val body = fetch(
            "getLastPost",
            cookieOverride = cookieHeader?.takeIf { it.isNotBlank() } ?: cookieProvider.postCookieHeader(),
        )
        val trimmed = body.trim()
        if (trimmed.isEmpty() || trimmed == "[]" || trimmed == "null") return null
        val element = runCatching { json.parseToJsonElement(trimmed) }.getOrNull() ?: return null
        return when {
            element is JsonNull -> null
            element is JsonArray -> {
                val first = element.firstOrNull()
                if (first == null || first is JsonNull) null
                else json.decodeFromJsonElement<PostDto>(first)
            }
            else -> json.decodeFromString<PostDto>(trimmed)
        }
    }

    /** 查某一条回应（用于 >>No.xxxx 的小窗预览）。帖号不存在时返回 null。 */
    suspend fun getRef(postId: Long): PostDto? = runCatching {
        parse<PostDto>(fetch("ref", listOf("id" to postId.toString())), "ref")
    }.getOrNull()

    /** 一个帖号的性质：它本身是一个串，还是某串里的一条回应。 */
    sealed interface RefKind {
        /** 号码本身就是一个串的串首，[post] 即那条串首的内容。 */
        data class ThreadHead(val post: PostDto) : RefKind

        /** 号码是某串里的一条回应，[post] 即那条回应的内容。 */
        data class Reply(val post: PostDto) : RefKind

        /** 号码不存在（可能已被删除）。 */
        data object NotFound : RefKind
    }

    /**
     * 取一条引用的内容，**同时判定它是不是一个串（串首）**。
     *
     * 为什么不能靠 `resto`：`Api/ref` 与 `Api/thread` 的返回里都没有这个字段
     * （2026-09-28 实测两接口 keys 均为 admin / content / ext / id / img / name /
     * now / sage / status / title / user_hash），所以早期「`resto == 0` 即串首」
     * 的判断恒成立，会把**每一条**引用都当成帖子的串首。
     *
     * 可靠判据：拿这个号码去开串。串首开得出来，回应号会回 `"该串不存在"`
     * （HTTP 200 + 该文案）。探针走 [OUT_OF_RANGE_PAGE]，一次就够：
     *  - 是串首 → 探针本身已带回标题与正文，**只花 1 次请求**；
     *  - 是回应 → 再补一次 `Api/ref` 取正文（2 次请求，约 0.2 KB）。
     *
     * 只有「该串不存在」才当作「不是串首」；其它业务错误（例如需要饼干才能访问的
     * 个人帖）照实抛出，由界面提示用户，不伪装成「这是一条回应」。
     */
    suspend fun getRefKind(postId: Long): RefKind {
        val head = try {
            getThread(postId, OUT_OF_RANGE_PAGE)
        } catch (notAThread: NmbBusinessException) {
            if (!notAThread.userMessage.contains("不存在")) throw notAThread
            null
        }
        if (head != null) return RefKind.ThreadHead(head.asHeadPost())

        return getRef(postId)?.let { RefKind.Reply(it) } ?: RefKind.NotFound
    }

    /** 串首用 `Api/thread` 拿到的是 [ThreadDto]，转成小窗通用的 [PostDto]。 */
    private fun ThreadDto.asHeadPost(): PostDto = PostDto(
        id = id,
        fid = fid,
        resto = null,
        userHash = userHash,
        name = name,
        email = email,
        title = title,
        content = content,
        img = img,
        ext = ext,
        now = now,
        sage = sage,
        admin = admin,
        replyCount = replyCount,
        hide = hide,
    )

    /** 挑选负载最低延迟的图床。失败时返回 null，调用方回退到默认图床。 */
    /**
     * 取版块的版规。
     *
     * 版规不在任何 Api 里——它嵌在版块网页的 `<div class="h-forum-header">` 区块中，
     * 全岛总版规则是一个置顶串（No.50000001）。所以这里单独请求一次网页并抠出那段 HTML，
     * 交给正文解析器处理。取不到就返回 null，界面用总版规串兜底。
     *
     * 1.3.1d 两处修正（需求第 6 条「除综合版一外版规失效」）：
     * 1. **带上饼干**。值班室、版务这类版块对未登录访客直接回
     *    「必须登入领取饼干后才可以访问」，此前一律不带 Cookie，于是全是空；
     * 2. **按 div 层级取整段**。原先用 `(.*?)</div>` 非贪婪匹配，
     *    版规里只要出现一层 `<div>`（换行、引用块很常见）就会在第一个 `</div>` 处截断，
     *    表现为「版规只剩开头一两行」。
     */
    suspend fun getForumRule(forumName: String): ForumRule = withContext(Dispatchers.IO) {
        try {
            val base = normalizeBase(activeBase)
            val url = "$base/f/" + java.net.URLEncoder.encode(forumName, "UTF-8")
            val cookie = runCatching { cookieProvider.readCookieHeader() }.getOrNull()
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept-Language", "zh-CN,zh;q=0.9")
                .apply { if (!cookie.isNullOrBlank()) header("Cookie", cookie) }
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext ForumRule(null)
                val html = resp.body?.string().orEmpty()
                // 站点对「需要身份」的版块是 200 + 一段跳转提示，只能看正文
                val needsCookie = html.contains("必须登入") || html.contains("领取饼干")
                ForumRule(extractForumHeader(html), needsCookie = needsCookie && !html.contains("h-forum-header"))
            }
        } catch (t: Throwable) {
            ForumRule(null)
        }
    }

    /**
     * 从版块页里抠出 `h-forum-header` 那一段（含内部的嵌套标签，不含自身的 div 标签）。
     *
     * 手写配对而不是正则：网页里的版规常含 `<div>`，非贪婪正则必然截断。
     */
    private fun extractForumHeader(html: String): String? {
        val start = html.indexOf("h-forum-header")
        if (start < 0) return null
        val open = html.indexOf('>', start)
        if (open < 0) return null
        val lower = html.lowercase()
        var depth = 1
        var i = open + 1
        while (depth > 0) {
            val nextOpen = lower.indexOf("<div", i)
            val nextClose = lower.indexOf("</div", i)
            if (nextClose < 0) return null
            if (nextOpen in 0 until nextClose) {
                depth++
                i = nextOpen + 4
            } else {
                depth--
                i = nextClose + 5
            }
        }
        val end = i - 5
        return html.substring(open + 1, end).trim().takeIf { it.isNotEmpty() }
    }

    /**
     * 取站点公告。
     *
     * 公告**不在站点 Api 里**——它由社区维护在 nmb.ovear.info 上，
     * 其他客户端也是从这个地址取的。字段含义：content 是公告正文（HTML）、
     * date 是版本号（变了就是有新公告）、enable 是总开关。
     */
    suspend fun getNotice(): NoticeDto? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(NOTICE_URL).build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@withContext null
                json.decodeFromString<NoticeDto>(body)
            }
        } catch (t: Throwable) {
            null
        }
    }

    suspend fun getPreferredCdn(): String? = runCatching {
        val list = parse<List<CdnPathDto>>(fetch("getCdnPath"), "getCdnPath")
        list.sortedByDescending { it.rate ?: 0.0 }.firstNotNullOfOrNull { normalizeCdn(it.url) }
    }.getOrNull()

    // ------------------------------------------------------------------ 发帖

    suspend fun postThread(
        forumId: Long,
        name: String,
        email: String,
        title: String,
        content: String,
        useWatermark: Boolean,
        image: ImagePayload?,
        cookieHeader: String? = null,
    ): PostResult {
        val fields = buildList {
            add("fid" to forumId.toString())
            add("name" to name)
            add("email" to email)
            add("title" to title)
            add("content" to content)
            if (image != null && useWatermark) add("water" to "true")
        }
        return submitPost("Home/Forum/doPostThread.html", fields, image, isNewThread = true, cookieHeader)
    }

    suspend fun postReply(
        threadId: Long,
        name: String,
        email: String,
        title: String,
        content: String,
        useWatermark: Boolean,
        image: ImagePayload?,
        cookieHeader: String? = null,
    ): PostResult {
        val fields = buildList {
            add("resto" to threadId.toString())
            add("name" to name)
            add("email" to email)
            add("title" to title)
            add("content" to content)
            if (image != null && useWatermark) add("water" to "true")
        }
        return submitPost("Home/Forum/doReplyThread.html", fields, image, isNewThread = false, cookieHeader)
    }

    private suspend fun submitPost(
        path: String,
        fields: List<Pair<String, String>>,
        image: ImagePayload?,
        isNewThread: Boolean,
        cookieHeader: String? = null,
    ): PostResult {
        // 允许调用方指定用哪块饼干发（多饼干用户在前台自选）
        val cookie = cookieHeader?.takeIf { it.isNotBlank() }
            ?: cookieProvider.postCookieHeader()
            ?: throw NmbBusinessException("尚未配置饼干，请先在「我的 → 饼干管理」中添加")

        val multipart = MultipartBody.Builder().setType(MultipartBody.FORM).apply {
            fields.forEach { (k, v) -> addFormDataPart(k, v) }
            if (image != null) {
                addFormDataPart(
                    "image",
                    image.fileName,
                    image.bytes.toRequestBody(image.mimeType.toMediaTypeOrNull()),
                )
            }
        }.build()

        val request = Request.Builder()
            .url(buildPostUrl(postBase(), path))
            .header("User-Agent", userAgent)
            // 发帖同样要带：站点前置的 openresty 对缺这个头的请求直接回 503（2026-09-27 实测）
            .header("Accept-Language", "zh-CN,zh;q=0.9")
            .header("Cookie", cookie)
            .header("Referer", postBase())
            .post(multipart)
            .build()

        return withContext(Dispatchers.IO) {
            val response = execute(request)
            response.use { resp ->
                val body = resp.body?.string().orEmpty()
                val finalUrl = resp.request.url.toString()

                extractTaggedMessage(body, "error")?.let { throw NmbBusinessException(it) }

                val success = extractTaggedMessage(body, "success")
                val redirectedTid = THREAD_URL.find(finalUrl)
                    ?.groupValues?.getOrNull(1)?.toLongOrNull()

                if (success == null && redirectedTid == null) {
                    val h1 = ERROR_H1.find(body)?.groupValues?.getOrNull(1)?.trim()
                    throw NmbBusinessException(
                        h1?.takeIf { it.isNotEmpty() } ?: "操作失败，请稍后重试"
                    )
                }

                PostResult(
                    threadId = redirectedTid,
                    postId = null,
                    message = success ?: if (isNewThread) "发串成功" else "回复成功",
                )
            }
        }
    }

    /**
     * 发帖后回查服务端记录，确认真正落库并拿到新帖 id。
     *
     * 重试只在「连上了、但还没查到」时进行（1.3.1g）。
     * 传输层失败（DNS / 连接被拒 / 超时）重试没有意义：请求根本没到服务端，
     * 也就没有「稍后会补上」这回事，再试 3 轮只会把一次发帖放大成四五次请求，
     * 每一次还可能各自去探测备用域名。发出去的帖子本身已经成功了，这里只补记录。
     */
    suspend fun confirmLastPost(expectedThreadId: Long?, cookieHeader: String? = null): PostDto? {
        repeat(4) { index ->
            val outcome = runCatching { getLastPost(cookieHeader) }
            val post = outcome.getOrNull()
            if (post != null) {
                /*
                 * 新串不能拿 `resto == 0` 去认（1.3.0b）。
                 *
                 * 站点对串首的 resto 并不总是 0 —— 实测回的是它自己的串号。
                 * 于是「几乎所有发新串」都被判成对不上，记录永远补不上楼号、
                 * 服务端时间与 7 位身份编号，看起来就是「抓取记录失败」。
                 * 刚发完新串时，服务端记的最后一条发言必然就是它，直接采用。
                 */
                val matches = expectedThreadId == null || post.resto == expectedThreadId
                if (matches) return post
            }
            if (outcome.exceptionOrNull() is NmbNetworkException) return null
            if (index < 3) delay(1200)
        }
        return null
    }

    /** 设置页的「连接测试」。 */
    suspend fun probe(base: String): String {
        val request = Request.Builder()
            .url(buildUrl(base, "getForumList", emptyList()))
            .header("User-Agent", userAgent)
            .get()
            .build()
        return withContext(Dispatchers.IO) {
            val response = execute(request)
            val body = response.use { it.body?.string().orEmpty() }
            throwIfServerError(body, response.code)
            if (body.trim().startsWith("[")) "连接正常" else "返回内容异常"
        }
    }

    // ------------------------------------------------------- 公开更新信息（1.3.22）

    /**
     * 读取 GitHub 的公开文本（Release 清单 / API / `.sha256` 附件）。
     *
     * 只允许 HTTPS；请求不带站点饼干与任何 Token。失败返回 status=0，不抛异常、不重试。
     */
    @OptIn(InternalCoroutinesApi::class)
    suspend fun fetchPublicText(url: String, githubApi: Boolean = false): PublicTextResponse =
        withContext(Dispatchers.IO) {
            val job = currentCoroutineContext()[Job]
            val activeCall = AtomicReference<Call?>(null)
            val cancelHandle = job?.invokeOnCompletion(onCancelling = true) { activeCall.get()?.cancel() }
            try {
                var currentUrl = url
                var hops = 0
                var result = PublicTextResponse(0, null)
                while (true) {
                    val parsed = currentUrl.toHttpUrlOrNull() ?: break
                    if (parsed.scheme != "https" || !isAllowedUpdateHost(parsed.host)) break
                    val builder = Request.Builder()
                        .url(parsed)
                        .header("User-Agent", "7Isle/${BuildConfig.VERSION_NAME} (Android)")
                        .header("Accept", if (githubApi) "application/vnd.github+json" else "*/*")
                    if (githubApi) builder.header("X-GitHub-Api-Version", "2022-11-28")
                    val call = updateMetaClient.newCall(builder.get().build())
                    activeCall.set(call)
                    ensureActive()
                    var nextUrl: String? = null
                    call.execute().use { resp ->
                        if (resp.code in UPDATE_REDIRECT_CODES) {
                            if (hops >= MAX_UPDATE_REDIRECTS) {
                                result = PublicTextResponse(0, null)
                            } else {
                                val location = resp.header("Location")
                                val target = location?.let { resp.request.url.resolve(it) }
                                if (target == null || target.scheme != "https" || !isAllowedUpdateHost(target.host)) {
                                    result = PublicTextResponse(0, null)
                                } else {
                                    nextUrl = target.toString()
                                }
                            }
                        } else if (!resp.isSuccessful) {
                            result = PublicTextResponse(resp.code, null)
                        } else {
                            // 清单/API 很小，只读前 256 KB，免得异常大响应吃内存。
                            result = PublicTextResponse(resp.code, resp.peekBody(256L * 1024).string())
                        }
                    }
                    activeCall.set(null)
                    if (nextUrl != null) {
                        currentUrl = nextUrl!!
                        hops += 1
                        continue
                    }
                    break
                }
                result
            } catch (e: CancellationException) {
                activeCall.get()?.cancel()
                throw e
            } catch (_: Exception) {
                PublicTextResponse(0, null)
            } finally {
                cancelHandle?.dispose()
                activeCall.set(null)
            }
        }

    /**
     * 流式下载更新 APK 到 [dest]。失败或取消时删除半成品；不自动重试。
     * 1.3.23：逐跳校验重定向（只允许 HTTPS GitHub / *.githubusercontent.com），
     * 并强制 [maxBytes] 硬上限（调用方传清单 size，绝不能超过清单大小）。
     * 进度回调在 IO 线程上触发，调用方负责切回主线程更新界面。
     */
    @OptIn(InternalCoroutinesApi::class)
    suspend fun downloadPublicUpdate(
        url: String,
        dest: File,
        maxBytes: Long,
        onProgress: (done: Long, total: Long?) -> Unit,
    ): Long = withContext(Dispatchers.IO) {
        require(maxBytes in 1..(200L * 1024 * 1024)) { "更新包大小上限不合法" }
        val job = currentCoroutineContext()[Job]
        val activeCall = AtomicReference<Call?>(null)
        // 取消时立即 call.cancel()，让阻塞在 input.read 的旧 IO 线程尽快退出（1.3.23）。
        // onCancelling=true 才能在 Job 进入 Cancelling 时马上触发，而不是等它真正完成。
        val cancelHandle = job?.invokeOnCompletion(onCancelling = true) { activeCall.get()?.cancel() }
        try {
            var currentUrl = url
            var hops = 0
            var result = -1L
            while (true) {
                ensureActive()
                val parsed = currentUrl.toHttpUrlOrNull() ?: throw IOException("更新地址无效")
                if (parsed.scheme != "https" || !isAllowedUpdateHost(parsed.host)) {
                    throw IOException("更新地址不在允许的 GitHub 主机")
                }
                val request = Request.Builder()
                    .url(parsed)
                    .header("User-Agent", "7Isle/${BuildConfig.VERSION_NAME} (Android)")
                    .get()
                    .build()
                val call = updateDownloadClient.newCall(request)
                activeCall.set(call)
                ensureActive()
                var nextUrl: String? = null
                var downloaded = -1L
                call.execute().use { resp ->
                    if (resp.code in UPDATE_REDIRECT_CODES) {
                        if (hops >= MAX_UPDATE_REDIRECTS) throw IOException("更新下载重定向次数过多")
                        val location = resp.header("Location") ?: throw IOException("重定向缺少 Location")
                        val target = resp.request.url.resolve(location)
                            ?: throw IOException("重定向地址无效")
                        if (target.scheme != "https" || !isAllowedUpdateHost(target.host)) {
                            throw IOException("更新下载重定向到不允许的地址")
                        }
                        nextUrl = target.toString()
                    } else {
                        if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                        val body = resp.body ?: throw IOException("响应为空")
                        val contentLength = body.contentLength()
                        if (contentLength > maxBytes) throw IOException("更新包超过允许大小")
                        val total = contentLength.takeIf { it > 0L }
                        dest.parentFile?.mkdirs()
                        var done = 0L
                        var lastReport = 0L
                        body.byteStream().use { input ->
                            dest.outputStream().use { output ->
                                val buf = ByteArray(16 * 1024)
                                while (true) {
                                    ensureActive()
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    if (done + n > maxBytes) throw IOException("更新包超过允许大小")
                                    output.write(buf, 0, n)
                                    done += n
                                    if (done - lastReport >= 64L * 1024) {
                                        lastReport = done
                                        onProgress(done, total)
                                    }
                                }
                                output.flush()
                            }
                        }
                        onProgress(done, total)
                        downloaded = done
                    }
                }
                activeCall.set(null)
                if (nextUrl != null) {
                    currentUrl = nextUrl!!
                    hops += 1
                    continue
                }
                result = downloaded
                break
            }
            result
        } catch (e: CancellationException) {
            activeCall.get()?.cancel()
            dest.delete()
            throw e
        } catch (t: Throwable) {
            dest.delete()
            throw t
        } finally {
            cancelHandle?.dispose()
            activeCall.set(null)
        }
    }

    // ------------------------------------------------------------------ 工具

    private fun extractTaggedMessage(html: String, kind: String): String? =
        Regex("""<p class="$kind">\s*([^<]+?)\s*</p>""")
            .find(html)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    private val THREAD_URL = Regex("""/t/(\d+)""")
    private val ERROR_H1 = Regex("""<h1>(.*?)</h1>""", RegexOption.DOT_MATCHES_ALL)
}
