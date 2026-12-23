package com.qihaodao.xdnmb.ui.vm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.data.model.CookieProfile
import com.qihaodao.xdnmb.data.net.NmbException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CookieViewModel(private val container: AppContainer) : ViewModel() {

    val cookies = container.cookies.cookiesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<CookieProfile>())

    val activeReadId = container.cookies.activeReadIdFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var message by mutableStateOf<String?>(null)
    var testing by mutableStateOf(false)
        private set
    var testResult by mutableStateOf<String?>(null)

    /** 手动导入的进行状态；`null` 表示空闲。 */
    var importState by mutableStateOf<ImportState?>(null)
        private set

    /** 导入被挡下的原因，供弹窗就地显示——弹窗要留在原地，别让用户重贴一遍。 */
    var importError by mutableStateOf<String?>(null)
        private set

    /**
     * 手动导入一块饼干。
     *
     * **先验后用。** 饼干一旦落库就可能成为「使用中」的那一块，而本机原本一块饼干都没有时，
     * 保存会顺手把它设为使用中。若口令本身是错的（少粘一段、粘了两遍、混进了别的字段），
     * 用户要等到下次发帖失败才会发现问题，而且那时的报错来自服务端，看不出是饼干的问题。
     * 所以在写库之前先让服务端认一次：
     * - 服务端明确不认 → **不落库**，把原因留在弹窗里让用户改；
     * - 网络不通、判断不了 → 仍然落库，但**不设为使用中**，并如实说明尚未验证；
     * - 认了 → 正常落库。
     */
    fun saveManual(raw: String, name: String?, remark: String) {
        if (importState == ImportState.Working) return
        importState = ImportState.Working
        importError = null
        viewModelScope.launch {
            try {
                val payload = container.cookies.parseImportPayload(raw)
                val value = payload.cookie
                // null 表示「判断不了」，与 false「服务端不认」必须分开处理。
                val verdict = try {
                    withCookie(cookieHeader(value)) { api -> api.verifyCookie() }
                } catch (t: Throwable) {
                    null
                }
                if (verdict == false) {
                    importState = null
                    importError = "服务端未识别该口令，未导入。请确认是否复制完整、有无多余字符。"
                    return@launch
                }
                val profile = container.cookies.save(
                    rawValue = value,
                    name = payload.name ?: name,
                    remark = remark,
                    mayActivate = verdict == true,
                )
                importState = ImportState.Done
                message = if (verdict == true) {
                    "已导入并验证饼干「${profile.name}」"
                } else {
                    "已保存饼干「${profile.name}」；当前无法联网验证，暂未设为使用中的饼干"
                }
            } catch (t: Throwable) {
                importState = null
                importError = t.message ?: "导入失败"
            }
        }
    }

    fun clearImportState() {
        importState = null
        importError = null
    }

    fun delete(id: String) {
        viewModelScope.launch { container.cookies.delete(id) }
    }

    /** 调整顺序（1.2.2b）：[up] 为 true 上移，否则下移。 */
    fun move(id: String, up: Boolean) {
        viewModelScope.launch { container.cookies.move(id, up) }
    }

    fun setActiveRead(id: String?) {
        viewModelScope.launch { container.cookies.setActiveRead(id) }
    }

    fun updateRemark(id: String, remark: String) {
        viewModelScope.launch { container.cookies.updateRemark(id, remark) }
    }

    fun updateName(id: String, name: String) {
        viewModelScope.launch { container.cookies.updateName(id, name) }
    }

    /**
     * 验饼干是否真的能用。
     *
     * 必须用需要鉴权的接口（`getLastPost`）。以前这里读的是订阅列表，
     * 而订阅接口不校验饼干，**等于怎么填都返回「可用」**——
     * 无法发现把口令粘错的情况。
     */
    fun testCookie(profile: CookieProfile) {
        if (testing) return
        testing = true
        testResult = null
        viewModelScope.launch {
            try {
                val usable = withCookie(cookieHeader(profile.userHash)) { api -> api.verifyCookie() }
                testResult = if (usable) {
                    "饼干「${profile.name}」可用"
                } else {
                    "饼干「${profile.name}」无效：服务端未识别该口令"
                }
            } catch (t: Throwable) {
                val msg = (t as? NmbException)?.userMessage ?: (t.message ?: "验证失败")
                testResult = "验证失败：$msg"
            } finally {
                testing = false
            }
        }
    }

    private suspend fun <T> withCookie(
        header: String,
        block: suspend (com.qihaodao.xdnmb.data.net.NmbApi) -> T,
    ): T = container.withTemporaryCookie(header, block)

    /** 把存下来的原始值规范成 `userhash=` 开头的 Cookie 头值。 */
    private fun cookieHeader(value: String): String =
        if (value.startsWith("userhash=")) value else "userhash=$value"

    fun clearMessage() {
        message = null
    }

    fun clearTestResult() {
        testResult = null
    }

    fun exportPayload(profile: CookieProfile): String =
        container.cookies.buildExportPayload(profile)
}

/**
 * 手动导入饼干的进行状态。
 *
 * 这里**没有**「失败」这一档：失败时 [CookieViewModel.importState] 回到 `null`，
 * 原因放进 `importError`，由弹窗据「是否有错」决定留在原地还是关闭。
 */
enum class ImportState { Working, Done }
