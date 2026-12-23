package com.qihaodao.xdnmb.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.ui.common.GuideHintState
import com.qihaodao.xdnmb.ui.common.GuideHints
import com.qihaodao.xdnmb.ui.common.GuideTopic

/**
 * 内容流里上下文提示的句柄（#10）：当前要展示的主题 + 关闭动作。
 *
 * 提示的「已看」在**出现的那一刻**就落盘（见 [rememberGuideHint]），所以关掉卡片、
 * 离开页面或进程被杀都不会让它再弹第二次；这里的关闭只是让当前这张卡立刻消失。
 */
class GuideHintHandle(
    val topic: GuideTopic?,
    private val onDismiss: () -> Unit,
) {
    fun dismiss() {
        onDismiss()
    }
}

/**
 * 在「真的遇到某个功能」的位置挑一条提示（#10）。
 *
 * 规则：
 * - 总开关关闭 / 状态还没从本地读出来 → 不显示、不标记（避免冷启动先闪一下已看过的提示）；
 * - 一次进入只挑**一条**：按 [triggers] 顺序取第一条还没看过的主题，出现即记已看；
 * - 每个 id 独立记录，已看 A 不影响 B；全部看过或没有可用的触发点 → 不再出现；
 * - [suppressed]（例如键盘弹出、回复面板打开）为 true 时不挑也不显示，已经显示过的直接隐藏；
 *   这一次「遇到」也就此作废，编辑 / 键盘收起后不会补弹或换成另一条（下次进入再说）。
 * - [contextKey] 变化（换到另一个串、重新进入订阅列表）视为新的一次「遇到」。
 *
 * 调用方把 [GuideHintHandle.topic] 渲染成 [GuideHintCard] 即可；当前这张卡保留到
 * 用户点关闭或离开页面。
 */
@Composable
fun rememberGuideHint(
    contextKey: Any?,
    triggers: List<String>,
    state: GuideHintState?,
    suppressed: Boolean = false,
    onSeen: (String) -> Unit,
): GuideHintHandle {
    var shownId by remember(contextKey) { mutableStateOf<String?>(null) }
    var consumed by remember(contextKey) { mutableStateOf(false) }
    val latestOnSeen by rememberUpdatedState(onSeen)

    LaunchedEffect(contextKey, triggers, state?.enabled, suppressed) {
        if (state == null || !state.enabled) return@LaunchedEffect
        if (suppressed) {
            // 编辑 / 键盘弹出时绝不挑新提示；当前这张藏起来，本次遇到不再补弹。
            if (shownId != null) shownId = null
            consumed = true
            return@LaunchedEffect
        }
        if (triggers.isEmpty()) return@LaunchedEffect
        if (consumed) return@LaunchedEffect
        val picked = GuideHints.pickHint(state.enabled, state.seen, triggers) ?: return@LaunchedEffect
        consumed = true
        shownId = picked.id
        latestOnSeen(picked.id)
    }

    val topic = if (state?.enabled == true && !suppressed) {
        shownId?.let { GuideHints.byId(it) }
    } else {
        null
    }
    return GuideHintHandle(topic) { shownId = null }
}

/**
 * 上下文提示卡片：内容流里的 inline 小卡片，无遮罩、不拦截操作、可忽略。
 *
 * 标题与正文直接来自 [GuideHints] 的同一主题（与使用说明、首次欢迎共用同一段文案）。
 */
@Composable
fun GuideHintCard(
    topic: GuideTopic,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(start = 12.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                topic.title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                topic.body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = "不再提示",
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
