package com.qihaodao.xdnmb

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.disk.DiskCache
import com.qihaodao.xdnmb.data.net.CookieProvider
import com.qihaodao.xdnmb.data.net.NmbApi
import com.qihaodao.xdnmb.data.store.BackupStore
import com.qihaodao.xdnmb.data.store.BlockStore
import com.qihaodao.xdnmb.data.store.CookieStore
import com.qihaodao.xdnmb.data.store.CrashLog
import com.qihaodao.xdnmb.data.store.HistoryStore
import com.qihaodao.xdnmb.data.store.KaomojiStore
import com.qihaodao.xdnmb.data.store.NewThreadDraftStore
import com.qihaodao.xdnmb.data.store.ReplyDraftStore
import com.qihaodao.xdnmb.data.store.ReplySendStore
import com.qihaodao.xdnmb.data.store.SettingsStore
import com.qihaodao.xdnmb.data.store.StoreFiles
import com.qihaodao.xdnmb.data.store.StoreSet
import com.qihaodao.xdnmb.data.store.SubGroupStore
import com.qihaodao.xdnmb.data.store.ThreadCacheStore
import com.qihaodao.xdnmb.data.store.blocksStore
import com.qihaodao.xdnmb.data.store.coreStore
import com.qihaodao.xdnmb.data.store.feedStore
import com.qihaodao.xdnmb.data.store.listStore
import com.qihaodao.xdnmb.data.store.positionStore
import com.qihaodao.xdnmb.data.store.recordsStore

/** 全应用共享的依赖容器，够用就好，不引依赖注入框架。 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    /**
     * 本地数据分六个库（1.3.1a）。分库依据是「写入频率 × 单次体积」，
     * 不是「功能模块」，理由见 [StoreFiles] 的类注释。
     */
    private val stores = StoreSet(
        core = appContext.coreStore,
        records = appContext.recordsStore,
        position = appContext.positionStore,
        feed = appContext.feedStore,
        list = appContext.listStore,
        blocks = appContext.blocksStore,
    )

    val cookies = CookieStore(stores.core)

    /** 订阅 ID 跟订阅数据同库，所以多传一个库进去。 */
    val settings = SettingsStore(stores.core, stores.feed)

    val history = HistoryStore(stores.records, stores.position, stores.feed, stores.list)

    /** 「发新串」的落盘草稿（1.3.1b）。回复的草稿仍是内存里的 [replyDrafts]。 */
    val newThreadDraft = NewThreadDraftStore(stores.records)

    val blocks = BlockStore(stores.blocks)

    /**
     * 订阅分类（1.3.1a）。岛上没有这个功能，纯本地；数据跟着订阅库走，
     * 见 [com.qihaodao.xdnmb.data.store.SubGroupStore] 的类注释。
     */
    val subGroups = SubGroupStore(stores.feed)

    /**
     * 自建颜文字与收藏（1.3.4）。放 core 库：体积小、写入只发生在用户
     * 手动添加或收藏时，与「每次滚动都写」的位置库不是一回事。
     */
    val kaomoji = KaomojiStore(stores.core)

    /**
     * 串正文的磁盘缓存（1.3.1e）。放在 `list` 库：与订阅列表缓存同属
     * 「大块、写得少」，而位置库每次滚动停下都要写，不能塞进来。
     */
    val threadCache = ThreadCacheStore(stores.list)

    /**
     * 本地使用信息的导入 / 导出（1.2.2a · 批次 10）。
     * 1.3.1a 分库之后它拿的是整组库：导出时并成一份，导入时按键名路由回去。
     */
    val backup = BackupStore(appContext, stores, BuildConfig.VERSION_NAME)

    /**
     * 回复草稿。普通回应面板与「带图 / 长文」编辑器共用同一份，
     * 解决「在一边打一半、切到另一边就丢」的问题。只活在内存里，不落盘。
     */
    val replyDrafts = ReplyDraftStore()

    /**
     * 短回应与带图 / 长文编辑器的发送尝试（已确认饼干、失败待重试、错误提示）按 tid 共享。
     * 和草稿一起只活在内存里，不落盘。
     */
    val replySend = ReplySendStore()

    val api = NmbApi(cookies)

    /** 图床地址是异步探测出来的，探测到之前先用默认值。 */
    @Volatile
    var cdnBase: String? = null

    /**
     * 用一块「临时饼干」发起请求，不影响当前正在使用的饼干。
     * 用来验证某块饼干是否有效。
     */
    suspend fun <T> withTemporaryCookie(
        header: String,
        block: suspend (NmbApi) -> T,
    ): T {
        val temp = NmbApi(object : CookieProvider {
            override suspend fun readCookieHeader(): String = header
            override suspend fun postCookieHeader(): String = header
        })
        return block(temp)
    }
}

class XdApp : Application(), ImageLoaderFactory {

    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        instance = this
        // 偶现闪退留一份本地记录（1.3.0a）。不上报、不联网，只写本机私有目录。
        CrashLog.install(this)
        migrateStorage()
    }

    /**
     * 旧版单文件数据搬到各自的库（1.3.1a）。
     *
     * 必须**在任何界面读数据之前**完成，否则用户会先看到一份空的历史 / 订阅，
     * 数据随后又冒出来。这里用 `runBlocking` 是刻意的：此刻还没有窗口，
     * 阻塞的是冷启动本身而不是某次输入；代价是一次性的（标记写好后每次只读一个小文件）。
     *
     * 失败不阻断启动：异常记进本地记录（「设置 → 异常记录」可导出），下次启动重试。
     * 旧键在搬完并校验成功之前不会被删，所以失败也不会丢数据。
     */
    private fun migrateStorage() {
        runCatching {
            kotlinx.coroutines.runBlocking { StoreFiles.migrateIfNeeded(this@XdApp) }
        }.onFailure {
            CrashLog.note(this, "本地数据分库迁移", it)
        }
    }

    /**
     * 给 Coil 注册 GIF 解码器。
     *
     * Android 9 及以上系统自带动图解码，用不上这一步；主要是照顾 Android 7/8——
     * 不注册的话那些机器上岛里的动图只会显示第一帧。依赖一直是带着的，
     * 只是没接上，等于白带（打包时还会被整个删掉）。
     */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components { add(GifDecoder.Factory()) }
            // 仅 Wi-Fi 加载图片（1.3.14）：拦在发起请求之前，不产生任何流量。
            .okHttpClient {
                okhttp3.OkHttpClient.Builder().addInterceptor { chain ->
                    if (com.qihaodao.xdnmb.ui.common.ImageNetPolicy.blocked()) {
                        throw java.io.IOException("images paused: not on Wi-Fi")
                    }
                    chain.proceed(chain.request())
                }.build()
            }
            // 内存缓存上限收到 15%（Coil 默认 25%）：岛里长图多、动图也走这里，
            // 在低内存机器上很容易撞到系统阈值（1.3.0a 稳定性）。
            .memoryCache {
                coil.memory.MemoryCache.Builder(this).maxSizePercent(0.15).build()
            }
            // 磁盘缓存显式设上限（1.3.1a）：此前没配，用的是 Coil 默认的 2% 磁盘容量。
            // 岛里的图不压缩、长图多，看的串一多就能吃满；设成 200 MB 之后
            // 「越用越大」有了一个确定的封顶，且缓存命中率仍然够用。
            // 手动清理入口在「设置 → 清理图片缓存」。
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(IMAGE_DISK_CACHE_BYTES)
                    .build()
            }
            .build()

    companion object {
        private lateinit var instance: XdApp

        /** 图片磁盘缓存上限：200 MB。 */
        const val IMAGE_DISK_CACHE_BYTES = 200L * 1024 * 1024

        fun container(): AppContainer = instance.container
    }
}
