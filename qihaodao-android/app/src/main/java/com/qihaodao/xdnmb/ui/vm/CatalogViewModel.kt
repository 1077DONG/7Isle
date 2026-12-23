package com.qihaodao.xdnmb.ui.vm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.data.model.ForumGroup
import com.qihaodao.xdnmb.data.model.LocalPostRecord
import com.qihaodao.xdnmb.data.model.PostDto
import com.qihaodao.xdnmb.data.model.ThreadDto
import com.qihaodao.xdnmb.data.model.TimelineDto
import com.qihaodao.xdnmb.data.model.isByThreadOwner
import com.qihaodao.xdnmb.data.model.realTitle
import com.qihaodao.xdnmb.data.net.NmbApi
import com.qihaodao.xdnmb.data.net.NmbException
import com.qihaodao.xdnmb.data.net.PageAction
import com.qihaodao.xdnmb.data.net.PageTracker
import com.qihaodao.xdnmb.data.net.REPLIES_PER_PAGE
import com.qihaodao.xdnmb.data.net.TIPS_POST_ID
import com.qihaodao.xdnmb.data.net.fillKnownReplyCounts
import com.qihaodao.xdnmb.data.net.mergeFeedRefresh
import com.qihaodao.xdnmb.data.net.mergeThreadPage
import com.qihaodao.xdnmb.data.net.pageVerdict
import com.qihaodao.xdnmb.ui.content.htmlToPlainText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlin.math.ceil
import kotlin.math.max


class CatalogViewModel(private val container: AppContainer) : ViewModel() {

    var groups by mutableStateOf<List<ForumGroup>>(emptyList())
        private set
    var timelines by mutableStateOf<List<TimelineDto>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var loaded = false

    fun ensureLoaded() {
        if (loaded || loading) return
        load()
    }

    fun load() {
        if (loading) return
        loading = true
        error = null
        viewModelScope.launch {
            try {
                groups = container.api.getForumList().filter { it.forums.isNotEmpty() }
                timelines = runCatching { container.api.getTimelineList() }.getOrDefault(emptyList())
                loaded = true
            } catch (t: Throwable) {
                // 取消不是失败（1.3.5）：换版块/重进页面时旧请求被取消是常事
                if (!t.isCancellationLike()) error = t.readable()
            } finally {
                loading = false
            }
        }
    }

    fun findBoardName(fid: Long): String? {
        groups.forEach { group ->
            group.forums.firstOrNull { it.id == fid.toString() }?.let { return it.displayName }
        }
        return null
    }
}
