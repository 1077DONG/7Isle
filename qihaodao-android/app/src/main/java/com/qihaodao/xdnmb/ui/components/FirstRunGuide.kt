package com.qihaodao.xdnmb.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.ui.common.GuideHints

/**
 * 首次启动的**短欢迎卡**（#10）。
 *
 * 旧版这里是一整页手写的分类说明，太长没人读完，而且和「使用说明」各维护一份、必然走偏。
 * 现在只保留：
 *  - 一段「这是什么」（[GuideHints.TOPIC_ABOUT]）；
 *  - 一段「东西在哪」（[GuideHints.TOPIC_THREE_AREAS]）；
 *  - 一条「第一次来先读什么」（[GuideHints.TOPIC_FIRST_VISIT]）；
 *  - 两个出口：「了解基本操作」打开使用说明，「开始使用」直接关掉。
 *
 * 上面三段全部取自 [GuideHints] 的唯一内容表，与使用说明条目、内容流提示同 id 同文案。
 * 本卡只在 `seen_guide` 为空时出现一次（旧键沿用，已有用户不会再弹），
 * 且始终排在服务条款之后（见 `AppRoot`）；不阻挡：点外面、返回键或「开始使用」都直接关掉，
 * 没有强制步骤。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirstRunGuide(
    onDismiss: () -> Unit,
    onOpenUsage: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val about = GuideHints.byId(GuideHints.TOPIC_ABOUT)
    val areas = GuideHints.byId(GuideHints.TOPIC_THREE_AREAS)
    val firstVisit = GuideHints.byId(GuideHints.TOPIC_FIRST_VISIT)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        // 内容整体可滚动：窄屏 / 大字号下内容高于可用高度时，按钮不会被顶出屏幕。
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Text(
                "欢迎使用七号岛",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            about?.let {
                Spacer(Modifier.height(4.dp))
                Text(
                    it.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            areas?.let { GuideLine(it.title, it.body) }
            firstVisit?.let {
                Spacer(Modifier.height(2.dp))
                FirstRunNotice(it.body)
            }

            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                if (onOpenUsage != null) {
                    TextButton(onClick = {
                        // 先标记已看过并关掉欢迎卡，再打开使用说明；
                        // 看过标记与「开始使用」走同一个 onDismiss，不会再弹第二次。
                        onDismiss()
                        onOpenUsage()
                    }) { Text("了解基本操作") }
                }
                Button(onClick = onDismiss) { Text("开始使用") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** 需要用户特别注意的一条，用醒目底色标出。 */
@Composable
private fun FirstRunNotice(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

@Composable
private fun GuideLine(title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(Modifier.width(104.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}
