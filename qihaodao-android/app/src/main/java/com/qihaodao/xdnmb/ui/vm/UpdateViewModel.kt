package com.qihaodao.xdnmb.ui.vm

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.BuildConfig
import com.qihaodao.xdnmb.ui.common.UpdateAnnouncement
import com.qihaodao.xdnmb.ui.common.UpdateCenter
import com.qihaodao.xdnmb.ui.common.UpdateInstall
import com.qihaodao.xdnmb.ui.common.PendingUpdateInstall
import com.qihaodao.xdnmb.ui.common.UpdatePrompt
import com.qihaodao.xdnmb.ui.common.UpdatePromptKind
import com.qihaodao.xdnmb.ui.common.UpdateRelease
import com.qihaodao.xdnmb.ui.common.UpdateWatch
import com.qihaodao.xdnmb.ui.content.htmlToPlainText
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** 应用内更新下载状态（1.3.23：增加后台下载完成等待前台的 ReadyToInstall）。 */
sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(val done: Long, val total: Long?) : UpdateDownloadState
    data object Verifying : UpdateDownloadState
    /** 已下载并校验完成，但 Android 8+ 需要用户先允许「安装未知应用」。 */
    data class NeedsPermission(val file: File?) : UpdateDownloadState
    /** 后台下载 / 校验完成：不后台启动安装器，等 Activity 回到前台再拉起系统安装器。 */
    data class ReadyToInstall(val file: File) : UpdateDownloadState
    /** 已调起系统安装器，等待用户确认 / 取消；回前台时按已安装版本与文件状态恢复（1.3.24）。 */
    data class InstallerLaunched(val file: File) : UpdateDownloadState
    /**
     * 回到应用时还没装上新版且文件仍有效：安装器可能真的被取消，也可能只是被 Home 切到后台。
     * 不断言“已取消”，保留弹窗让用户确认；点「继续安装」才会再次调起系统安装器。
     */
    data class InstallerUnconfirmed(val file: File) : UpdateDownloadState
    data class Error(val message: String) : UpdateDownloadState
}

/**
 * 统一更新 / 公告提示（1.3.22；1.3.23 修复审核 P1/P2）。
 *
 * 一个 ViewModel 同时读取两个来源并合并成唯一的 [prompt]：
 *  - GitHub Release 清单（失败时再退 GitHub API，最后才信公告标记）；
 *  - 标记串的白名单公告（GitHub 不通时的兜底，也承担一般公告功能）。
 *
 * 状态约束：冷启动最多一次自动检查，不轮询、不重试；同一版本只自动提示一次；
 * 手动检查在「设置 → 关于」里随时可用，自动检查进行中也能点（排队合并为手动检查）。
 * 真实站点提示与下载边界见 `AGENTS.md` 第 2A 节。
 */
class UpdateViewModel(
    private val container: AppContainer,
    private val appContext: Context,
) : ViewModel() {

    var prompt by mutableStateOf<UpdatePrompt?>(null)
        private set

    /** 任意检查（自动或手动）是否正在跑。 */
    var checking by mutableStateOf(false)
        private set

    /** 手动检查是否正在排队/执行：只用于设置页按钮的 spinner，不禁用自动检查期间的点击。 */
    var manualChecking by mutableStateOf(false)
        private set

    var downloadState by mutableStateOf<UpdateDownloadState>(UpdateDownloadState.Idle)
        private set

    /** 一次性提示（例如手动检查没有更高版本），由外壳显示 toast 后清掉。 */
    var message by mutableStateOf<String?>(null)
        private set

    private var downloadJob: Job? = null
    private var pendingManual = false
    private var appForeground = true

    /** 已下载并校验完成的安装包元数据；同时持久化到 SettingsStore，进程被杀后也能恢复。 */
    private var pendingInstall: PendingUpdateInstall? = null

    /** 每次下载 / 取消递增；旧的 IO 进度回调必须用代次过滤，不能覆盖新任务或取消后的状态。 */
    @Volatile
    private var downloadGeneration = 0L

    init {
        viewModelScope.launch {
            restorePendingInstall()
            if (prompt == null) {
                delay(1_500)
                check(manual = false)
            }
        }
    }

    /** MainActivity 的 ON_RESUME / ON_PAUSE 由 AppRoot 转发：后台完成安装必须等回前台。 */
    fun onAppForeground(foreground: Boolean) {
        appForeground = foreground
        if (!foreground) return
        when (val state = downloadState) {
            is UpdateDownloadState.ReadyToInstall -> {
                val info = pendingFor(state.file) ?: pendingFromPrompt(state.file)
                if (info != null) launchReady(state.file, info) else {
                    downloadState = UpdateDownloadState.Error("更新安装包信息已失效，请重新下载")
                }
            }
            // 从系统安装器返回：已装上新版就关闭；还没装且文件有效则保留弹窗让用户确认。
            is UpdateDownloadState.InstallerLaunched -> reconcileInstallerReturn(state.file)
            is UpdateDownloadState.InstallerUnconfirmed -> reconcileInstallerReturn(state.file)
            else -> Unit
        }
    }

    fun consumeMessage() {
        message = null
    }

    /** 手动检查入口：自动检查期间也可以点，等自动检查结束后补跑一次手动检查。 */
    fun checkNow() {
        if (manualChecking) return
        if (downloadJob?.isActive == true || downloadState.isActive()) {
            message = "正在下载更新，请先完成或取消"
            return
        }
        manualChecking = true
        if (checking) {
            pendingManual = true
            return
        }
        check(manual = true)
    }

    private data class GithubRead(
        val release: UpdateRelease?,
        /** 是否成功读到了结构化的版本信息（用于手动检查时区分“没有更新”与“检查失败”）。 */
        val usable: Boolean,
    )

    private fun check(manual: Boolean) {
        if (downloadJob?.isActive == true) {
            if (manual) {
                manualChecking = false
                message = "正在下载更新，请先完成或取消"
            }
            return
        }
        if (checking) {
            if (manual) {
                manualChecking = true
                pendingManual = true
            }
            return
        }
        checking = true
        if (manual) manualChecking = true
        viewModelScope.launch {
            try {
                val markerJob = async { runCatching { readMarkerAnnouncement() }.getOrNull() }
                val githubJob = async { runCatching { readGithubRelease() }.getOrDefault(GithubRead(null, false)) }
                val announcement = markerJob.await()
                val github = githubJob.await()
                val last = runCatching { container.settings.updateNotifiedVersion() }.getOrNull()
                val next = UpdateCenter.evaluateUpdate(
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    currentVersionName = BuildConfig.VERSION_NAME,
                    release = github.release,
                    announcement = announcement,
                    lastNotifiedVersionCode = last?.versionCode,
                    lastNotifiedVersionName = last?.versionName,
                    manual = manual,
                )
                if (next != null) {
                    // 手动检查排队期间用户可能已经从旧弹窗点了下载：不能再用检查结果覆盖正在下载的
                    // prompt / 状态（否则会把下载进度重置为 Idle）。
                    if (downloadJob?.isActive != true && !downloadState.isActive() && pendingInstall == null) {
                        prompt = next
                        downloadState = UpdateDownloadState.Idle
                        if (next.kind == UpdatePromptKind.NEW_VERSION) {
                            // 弹出即视为已提示；SettingsStore 内做 code/name 成对写入与只增不减的单调保护。
                            runCatching {
                                container.settings.setUpdateNotifiedVersion(
                                    next.release?.versionCode ?: next.versionCode,
                                    next.release?.versionName ?: next.versionName,
                                )
                            }
                        }
                    }
                } else if (manual) {
                    message = when {
                        github.release != null -> "当前没有更高的新版本"
                        github.usable -> "当前没有可用的新版本信息"
                        else -> "暂时无法检查更新，请稍后重试"
                    }
                }
            } finally {
                checking = false
                if (manual) manualChecking = false
                if (pendingManual) {
                    pendingManual = false
                    check(manual = true)
                }
            }
        }
    }

    /**
     * 标记串：回应数增加才取最后一页，只认白名单饼干与管理员。
     *
     * 1.3.23 修复：
     *  - 没有白名单公告 / 抓取失败返回 null，不能凭空弹“空公告”；
     *  - 用白名单公告的回复 id 记录已消费位置，非白名单回复只推高计数时不重复弹旧公告；
     *  - 计数基线只在成功取到正文后才推进；抓取失败保留旧计数，下次冷启动还能补取；
     *  - 升级迁移（尚无公告 id 记录）：新装/没有新回复时只记 id 不弹，没有公告记 0 哨兵；
     *    若老用户升级首启时已有新回复，则把最新白名单公告作为本次候选返回（最多补弹一次），
     *    不能用迁移静默吞掉新版本公告（GitHub 不可达时这是唯一提醒通道）。
     */
    private suspend fun readMarkerAnnouncement(): UpdateAnnouncement? {
        val count = runCatching {
            container.api.getThreadReplyCountOrNull(UpdateWatch.MARKER_TID)
        }.getOrNull() ?: return null
        if (count < 0) return null
        val last = runCatching { container.settings.updateMarkerCount() }.getOrNull()
        val seededId = runCatching { container.settings.updateLastAnnouncementId() }.getOrNull()
        // 新装且标记串还没有任何回应：直接写 0 哨兵，不必发请求；第一条白名单公告到来自会 PROMPT。
        if (last == null && count == 0) {
            runCatching { container.settings.setUpdateMarkerCount(0L) }
            if (seededId == null) runCatching { container.settings.setUpdateLastAnnouncementId(0L) }
            return null
        }
        // 升级迁移：旧版本没有公告 id 记录；是否提示取决于首启时是否已有新回复。
        val migrating = seededId == null
        if (!migrating && !UpdateWatch.shouldFetchAnnouncement(last, count)) {
            // 没有新回复 / 计数减少：不需要抓正文，照旧推进计数基线。
            runCatching { container.settings.setUpdateMarkerCount(count.toLong()) }
            return null
        }

        val pageResult = runCatching {
            val thread = container.api.getThread(UpdateWatch.MARKER_TID, UpdateWatch.pageOf(count))
            UpdateWatch.pickAnnouncements(thread.replies, max = 1)
        }
        // 抓取失败：计数基线、公告 id 都不动，下次冷启动重新补取；不能当“已消费”吞掉新公告。
        if (pageResult.isFailure) return null
        val latest = pageResult.getOrNull()?.firstOrNull()
        // 抓取成功后才推进计数基线。
        runCatching { container.settings.setUpdateMarkerCount(count.toLong()) }

        val html = latest?.content
        val plain = html?.takeIf { it.isNotBlank() }?.let(::htmlToPlainText).orEmpty()
        val marker = plain.takeIf { it.isNotBlank() }?.let(UpdateCenter::parseReleaseMarker)
        val text = UpdateCenter.stripReleaseMarker(plain)
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(UpdateCenter.MAX_ANNOUNCEMENT_CHARS)

        if (migrating) {
            // 旧计数会因删楼漂移、ReplyCount 也可能滞后，不能拿当前楼层与旧计数比较；
            // 已有基线且无公告 id 的老用户保守补弹一次最新白名单公告，新装才只 seed（1.3.26）。
            val hasNewReplies = latest != null && UpdateWatch.migratedAnnouncementShouldPrompt(last, seededId)
            runCatching { container.settings.setUpdateLastAnnouncementId(latest?.id ?: 0L) }
            if (!hasNewReplies || latest == null) return null
        } else {
            if (latest == null) return null
            val action = UpdateWatch.announcementAction(last, count, seededId, latest.id)
            if (action == UpdateWatch.AnnouncementAction.NONE) return null
            runCatching { container.settings.setUpdateLastAnnouncementId(latest.id) }
            if (action == UpdateWatch.AnnouncementAction.SEED) return null
        }

        if (html.isNullOrBlank()) return null
        if (marker == null && text.isBlank()) return null
        return UpdateAnnouncement(text = text, marker = marker)
    }

    /**
     * GitHub：先读 `releases/latest/download/latest.json`（无 API 限额）。
     * 只有拿到 HTTP 响应但清单缺失 / 不合法时，才再用 API 兜底；
     * 传输层失败不重试，避免网络不稳时放大请求。
     */
    private suspend fun readGithubRelease(): GithubRead {
        val manifestResp = container.api.fetchPublicText(UpdateCenter.MANIFEST_URL)
        if (manifestResp.status == 0) return GithubRead(null, false)
        val fromManifest = manifestResp.body?.let { UpdateCenter.parseManifest(it) }
        if (fromManifest != null) return GithubRead(fromManifest, true)

        val apiResp = container.api.fetchPublicText(UpdateCenter.LATEST_RELEASE_API, githubApi = true)
        if (apiResp.status != 200) return GithubRead(null, false)
        var release = apiResp.body?.let { UpdateCenter.parseGithubRelease(it) }
            ?: return GithubRead(null, false)
        if (release.sha256 == null && release.shaUrl != null) {
            val shaResp = container.api.fetchPublicText(release.shaUrl)
            if (shaResp.status == 200) {
                release = release.copy(sha256 = shaResp.body?.let { UpdateCenter.parseSha256Asset(it) })
            }
        }
        return GithubRead(release, true)
    }

    fun dismissPrompt() {
        if (downloadJob?.isActive == true || downloadState.isActive()) return
        // 1.3.25：InstallerUnconfirmed 不能断言安装器真的结束（可能只是 Home 后返回），
        // 所以「稍后」只清恢复状态，不删 APK，避免安装器 task 仍在后台读取时把文件删掉。
        when (val state = downloadState) {
            is UpdateDownloadState.InstallerUnconfirmed -> Unit
            is UpdateDownloadState.NeedsPermission -> state.file?.let { runCatching { it.delete() } }
            else -> Unit
        }
        clearPending()
        prompt = null
        downloadState = UpdateDownloadState.Idle
    }

    /**
     * 取消立即让旧任务失效（代次 + Job.cancel 触发 OkHttp call.cancel），并马上回到 Idle；
     * 旧 IO 线程之后送来的进度/错误因代次不同全部丢弃，不会把弹窗重新锁回“下载中”。
     */
    fun cancelDownload() {
        when (val state = downloadState) {
            is UpdateDownloadState.ReadyToInstall -> runCatching { state.file.delete() }
            else -> Unit
        }
        clearPending()
        downloadGeneration += 1L
        downloadJob?.cancel()
        downloadJob = null
        downloadState = UpdateDownloadState.Idle
    }

    fun openInstallPermissionSettings() {
        UpdateInstall.openInstallPermissionSettings(appContext)
    }

    /**
     * 第一个选项：下载 + 校验 + 调起系统安装器。
     * 权限、文件校验、签名 / 包名 / 版本不符等失败都停留在弹窗里，另两个选项仍可使用。
     */
    fun downloadAndInstall() {
        val current = prompt ?: return
        if (current.kind != UpdatePromptKind.NEW_VERSION) return
        // 只防重复下载；自动/手动检查进行中也可以开始（检查结果会因下载活跃而不覆盖弹窗）。
        if (downloadJob?.isActive == true) return

        val state = downloadState
        if (state is UpdateDownloadState.InstallerLaunched) return
        val readyFile: File? = when (state) {
            is UpdateDownloadState.NeedsPermission -> state.file
            is UpdateDownloadState.ReadyToInstall -> state.file
            is UpdateDownloadState.InstallerUnconfirmed -> state.file
            else -> null
        }
        val hasReadyState = state is UpdateDownloadState.NeedsPermission ||
            state is UpdateDownloadState.ReadyToInstall ||
            state is UpdateDownloadState.InstallerUnconfirmed
        if (hasReadyState) {
            val file = readyFile
            if (file != null && file.isFile) {
                val info = pendingFor(file) ?: pendingFromPrompt(file)
                if (!UpdateInstall.canRequestInstall(appContext)) {
                    if (info != null) pendingInstall = info
                    downloadState = UpdateDownloadState.NeedsPermission(file)
                    UpdateInstall.openInstallPermissionSettings(appContext)
                    return
                }
                if (info == null) {
                    downloadState = UpdateDownloadState.Error("更新安装包信息已失效，请重新下载")
                    return
                }
                pendingInstall = info
                launchReady(file, info)
                return
            }
            downloadState = UpdateDownloadState.Idle
            clearPending()
        }

        if (!UpdateInstall.canRequestInstall(appContext)) {
            downloadState = UpdateDownloadState.NeedsPermission(null)
            UpdateInstall.openInstallPermissionSettings(appContext)
            return
        }

        val generation = ++downloadGeneration
        val job = viewModelScope.launch {
            runDownload(current, generation)
        }
        downloadJob = job
    }

    /** 从当前弹窗的清单信息还原已下载安装包的校验元数据；缺 SHA/大小则不完整（重下时会有完整值）。 */
    private fun pendingFor(file: File): PendingUpdateInstall? =
        pendingInstall?.takeIf { it.filePath == file.absolutePath }

    private fun pendingFromPrompt(file: File): PendingUpdateInstall? {
        val p = prompt ?: return null
        val r = p.release
        val name = r?.versionName ?: p.versionName ?: return null
        return PendingUpdateInstall(
            filePath = file.absolutePath,
            versionName = name,
            versionCode = r?.versionCode ?: p.versionCode,
            sha256 = r?.sha256,
            size = r?.size,
            release = r,
            announcementText = p.announcementText,
            threadTid = p.threadTid,
            releaseUrl = p.releaseUrl,
        )
    }

    /** 在调起安装器前 await 写入，保证进程随后被系统回收也能恢复。 */
    private suspend fun savePending(info: PendingUpdateInstall) {
        pendingInstall = info
        try {
            container.settings.setUpdatePendingInstall(info)
        } catch (e: CancellationException) {
            // 取消必须继续向上抛：不能吞掉后还继续去调起系统安装器（1.3.25 复核阻塞项）。
            throw e
        } catch (_: Throwable) {
            // 写盘失败不阻断本次内存内的更新流程。
        }
    }

    private fun clearPending() {
        pendingInstall = null
        viewModelScope.launch { runCatching { container.settings.setUpdatePendingInstall(null) } }
    }

    /** 所有安装器启动都集中在这里：后台不拉起，只在 Activity 前台时调用系统安装器。 */
    private fun launchReady(file: File, info: PendingUpdateInstall) {
        if (!file.isFile) {
            clearPending()
            downloadState = UpdateDownloadState.Error("更新安装包已不存在，请重新下载")
            return
        }
        pendingInstall = info
        if (!UpdateInstall.canRequestInstall(appContext)) {
            downloadState = UpdateDownloadState.NeedsPermission(file)
            return
        }
        if (!appForeground) {
            downloadState = UpdateDownloadState.ReadyToInstall(file)
            return
        }
        if (UpdateInstall.launchInstaller(appContext, file)) {
            // 不立即清 prompt：startActivity 成功不等于安装完成。回前台时核对已安装版本；
            // 用户在系统安装器取消则恢复「继续安装」，不会丢弹窗和已校验文件（1.3.24 审核 P2-2）。
            downloadState = UpdateDownloadState.InstallerLaunched(file)
        } else {
            clearPending()
            downloadState = UpdateDownloadState.Error("无法调起系统安装器")
        }
    }

    /**
     * 从系统安装器回到前台：
     *  - 已安装目标版本（或更高）→ 关闭弹窗、删缓存、提示已安装；
     *  - 仍是旧版本 → 复核文件大小/SHA/包名/版本/签名仍有效后进入 InstallerUnconfirmed，
     *    保留弹窗让用户确认「继续安装」；不复核失败则删文件清 pending 并进入 Error。
     *    不能仅凭一次 ON_RESUME 断言用户已经取消（可能只是 Home 切回，安装器仍在后台）。
     */
    private fun reconcileInstallerReturn(file: File) {
        val info = pendingFor(file) ?: pendingFromPrompt(file)
        if (info == null) {
            clearPending()
            runCatching { file.delete() }
            downloadState = UpdateDownloadState.Error("缺少安装包校验信息，请重新下载")
            return
        }
        val installed = UpdateInstall.installedVersion(appContext)
        try {
        val fileError = UpdateInstall.verifyFile(file, info.sha256, info.size)
        val packageError = if (fileError == null) {
            UpdateInstall.verifyUpdatePackage(
                context = appContext,
                archive = file,
                expectedVersionCode = info.versionCode,
                expectedVersionName = info.versionName,
            )
        } else {
            fileError
        }
        when (UpdateInstall.decideInstallerReturn(
            installedVersionCode = installed?.versionCode,
            installedVersionName = installed?.versionName,
            targetVersionCode = info.versionCode,
            targetVersionName = info.versionName,
            archiveError = packageError,
        )) {
            UpdateInstall.InstallerReturnOutcome.INSTALLED -> {
                prompt = null
                clearPending()
                downloadState = UpdateDownloadState.Idle
                runCatching { file.delete() }
                message = "更新已安装"
            }
            UpdateInstall.InstallerReturnOutcome.CANCELED_READY -> {
                downloadState = UpdateDownloadState.InstallerUnconfirmed(file)
            }
            UpdateInstall.InstallerReturnOutcome.INVALID_PACKAGE -> {
                clearPending()
                runCatching { file.delete() }
                downloadState = UpdateDownloadState.Error(
                    "安装包已失效：${packageError.orEmpty()}。请重新下载或改用发布串 / GitHub 页面",
                )
            }
        }
        } catch (_: Throwable) {
            // 读取/校验异常不得逃到主协程；坏缓存清掉并提示重新下载（1.3.26 审核 P2-2）。
            clearPending()
            runCatching { file.delete() }
            downloadState = UpdateDownloadState.Error("校验安装包失败，请重新下载")
        }
    }

    /**
     * 冷启动恢复（1.3.25 审核 P2-2）：系统安装器期间进程被杀后，从 DataStore 读回待安装元数据。
     *  - 已安装目标或更高版本：清 pending、删残留、不弹窗；
     *  - 仍是旧版本且文件/包名/版本/签名仍有效：恢复更新弹窗 + InstallerUnconfirmed（可继续安装），
     *    权限缺失时恢复 NeedsPermission；不会自动再调起安装器（避免和仍存在的安装器 task 重叠）；
     *  - 文件失效：清 pending、删文件，不弹空壳更新；之后仍可手动检查。
     */
    private suspend fun restorePendingInstall() {
        val saved = runCatching { container.settings.updatePendingInstall() }.getOrNull() ?: return
        try {
        val file = File(saved.filePath)
        val installed = UpdateInstall.installedVersion(appContext)
        val installedNow = installed != null && if (saved.versionCode != null) {
            installed.versionCode >= saved.versionCode.toLong()
        } else {
            installed.versionName == saved.versionName
        }
        if (installedNow) {
            clearPending()
            runCatching { file.delete() }
            return
        }
        val fileError = UpdateInstall.verifyFile(file, saved.sha256, saved.size)
        val packageError = if (fileError == null) {
            UpdateInstall.verifyUpdatePackage(
                context = appContext,
                archive = file,
                expectedVersionCode = saved.versionCode,
                expectedVersionName = saved.versionName,
            )
        } else {
            fileError
        }
        if (packageError != null) {
            clearPending()
            runCatching { file.delete() }
            return
        }
        pendingInstall = saved
        val fallbackRelease = UpdateRelease(
            versionName = saved.versionName,
            versionCode = saved.versionCode,
            apkName = null,
            apkUrl = null,
            sha256 = saved.sha256,
            size = saved.size,
            releaseUrl = saved.releaseUrl,
            threadTid = saved.threadTid,
        )
        val release = saved.release ?: fallbackRelease
        val normalizedRelease = if (release.versionCode == saved.versionCode) {
            release
        } else {
            release.copy(versionCode = saved.versionCode)
        }
        prompt = UpdatePrompt(
            kind = UpdatePromptKind.NEW_VERSION,
            versionName = saved.versionName,
            versionCode = saved.versionCode,
            release = normalizedRelease,
            announcementText = saved.announcementText,
            threadTid = saved.threadTid,
            releaseUrl = saved.releaseUrl,
        )
        downloadState = if (UpdateInstall.canRequestInstall(appContext)) {
            UpdateDownloadState.InstallerUnconfirmed(file)
        } else {
            UpdateDownloadState.NeedsPermission(file)
        }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // 坏缓存/不可读文件不能让恢复流程把冷启动打崩；清记录后让正常启动继续（1.3.26 审核 P2-2）。
            clearPending()
            runCatching { File(saved.filePath).delete() }
            prompt = null
            downloadState = UpdateDownloadState.Idle
        }
    }

    private fun current(generation: Long): Boolean = generation == downloadGeneration

    private fun setState(generation: Long, state: UpdateDownloadState) {
        if (current(generation)) downloadState = state
    }

    private suspend fun runDownload(initialPrompt: UpdatePrompt, generation: Long) {
        var target: File? = null
        var partFile: File? = null
        try {
            setState(generation, UpdateDownloadState.Downloading(0L, null))
            val release = resolveDownloadRelease(initialPrompt)
            if (!current(generation)) return
            if (release == null || !release.downloadable) {
                setState(
                    generation,
                    UpdateDownloadState.Error("暂时无法获取这个版本的 GitHub 下载清单，请改用发布串或 GitHub 页面"),
                )
                return
            }
            val dir = UpdateInstall.updateDir(appContext)
            UpdateInstall.cleanOldUpdates(dir)
            val finalName = UpdateCenter.expectedApkName(release.versionName)
            val file = File(dir, finalName)
            // 下载写唯一 .part，校验通过才改名；取消后的旧任务不会误删新任务的同名文件。
            val part = File(dir, "$finalName.${System.currentTimeMillis()}.part")
            target = part
            partFile = part
            val alreadyValid = file.isFile &&
                UpdateInstall.verifyFile(file, release.sha256, release.size) == null
            if (!alreadyValid) {
                file.delete()
                part.delete()
                val maxBytes = release.size!!
                container.api.downloadPublicUpdate(release.apkUrl!!, part, maxBytes) { done, total ->
                    // 回调来自 IO 线程：切回主线程并做代次过滤；取消/新任务后的旧进度一律丢弃。
                    viewModelScope.launch(Dispatchers.Main.immediate) {
                        // 已经进入校验 / 错误 / 取消后，迟到的进度不能把状态倒回“下载中”。
                        if (current(generation) && downloadState is UpdateDownloadState.Downloading) {
                            downloadState = UpdateDownloadState.Downloading(done, total)
                        }
                    }
                }
                if (!current(generation)) return
                setState(generation, UpdateDownloadState.Verifying)
                currentCoroutineContext().ensureActive()
                val fileError = UpdateInstall.verifyFile(part, release.sha256, release.size)
                if (fileError != null) {
                    part.delete()
                    setState(
                        generation,
                        UpdateDownloadState.Error(
                            "下载文件校验失败：$fileError。已删除，请改用发布串或 GitHub 页面",
                        ),
                    )
                    return
                }
                if (!part.renameTo(file)) {
                    part.delete()
                    target = null
                    setState(generation, UpdateDownloadState.Error("保存更新安装包失败，请稍后重试"))
                    return
                }
                partFile = null
                target = file
            } else {
                target = file
                setState(generation, UpdateDownloadState.Verifying)
            }
            currentCoroutineContext().ensureActive()
            if (!current(generation)) return
            val expectedCode = release.versionCode ?: initialPrompt.versionCode
            val identityError = UpdateInstall.verifyUpdatePackage(
                context = appContext,
                archive = file,
                expectedVersionCode = expectedCode,
                expectedVersionName = release.versionName,
            )
            if (identityError != null) {
                file.delete()
                setState(generation, UpdateDownloadState.Error(identityError))
                return
            }
            if (!current(generation)) return
            val releaseSnapshot = if (expectedCode != null && release.versionCode != expectedCode) {
                release.copy(versionCode = expectedCode)
            } else {
                release
            }
            val info = PendingUpdateInstall(
                filePath = file.absolutePath,
                versionName = release.versionName,
                versionCode = expectedCode,
                sha256 = release.sha256,
                size = release.size,
                release = releaseSnapshot,
                announcementText = initialPrompt.announcementText,
                threadTid = initialPrompt.threadTid,
                releaseUrl = initialPrompt.releaseUrl,
            )
            // 启动安装器 / 离开前先 await 落盘；进程此时被系统回收，冷启动仍可恢复。
            savePending(info)
            // savePending 期间用户可能点了「取消下载」：立即停止，不能再拉起安装器。
            currentCoroutineContext().ensureActive()
            if (!current(generation)) return
            if (!UpdateInstall.canRequestInstall(appContext)) {
                setState(generation, UpdateDownloadState.NeedsPermission(file))
                if (appForeground) UpdateInstall.openInstallPermissionSettings(appContext)
                return
            }
            if (!appForeground) {
                setState(generation, UpdateDownloadState.ReadyToInstall(file))
                return
            }
            // 调起安装器后保留弹窗/待安装状态，回前台再核对是否安装成功或用户取消（1.3.24）。
            launchReady(file, info)
        } catch (e: CancellationException) {
            // 取消后代次已变，仍要删掉自己唯一的 .part 半成品（不影响新任务同名文件）。
            partFile?.delete()
            if (current(generation)) target?.delete()
            throw e
        } catch (t: Throwable) {
            if (current(generation)) {
                target?.delete()
                partFile?.delete()
                setState(
                    generation,
                    UpdateDownloadState.Error(
                        t.message?.takeIf { it.isNotBlank() } ?: "下载失败，请稍后重试",
                    ),
                )
            }
        } finally {
            if (current(generation)) downloadJob = null
        }
    }

    private fun UpdateDownloadState.isActive(): Boolean =
        this is UpdateDownloadState.Downloading ||
            this is UpdateDownloadState.Verifying ||
            this is UpdateDownloadState.ReadyToInstall ||
            this is UpdateDownloadState.InstallerLaunched

    /**
     * 公告标记给出新版本而 GitHub 当时不可达时，点击下载会重新取最新清单；
     * 只有清单版本与弹窗指向的是同一个版本才允许下载，避免把旧提示下载成另一个版本。
     */
    private suspend fun resolveDownloadRelease(prompt: UpdatePrompt): UpdateRelease? {
        val current = prompt.release
        if (current != null && current.downloadable) return current
        val fresh = readGithubRelease().release ?: return null
        if (!fresh.downloadable) return null
        val expectedName = current?.versionName ?: prompt.versionName ?: return null
        val expectedCode = current?.versionCode ?: prompt.versionCode
        if (fresh.versionName != expectedName) return null
        if (expectedCode != null && fresh.versionCode != null && fresh.versionCode != expectedCode) return null
        return fresh
    }
}
