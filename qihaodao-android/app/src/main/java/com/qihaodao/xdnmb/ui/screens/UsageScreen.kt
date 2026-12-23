package com.qihaodao.xdnmb.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.ui.common.AppCard
import com.qihaodao.xdnmb.ui.common.GuideHints
import com.qihaodao.xdnmb.ui.common.GuideSection
import com.qihaodao.xdnmb.ui.common.SectionHeader
import com.qihaodao.xdnmb.ui.common.openInBrowser

/** 官方用户系统的地址：饼干只由这里发放。 */
private const val MEMBER_URL = "https://www.nmbxd1.com/Member"

/** 全岛总版规 / X岛使用指南，都是站点上的固定串。 */
private const val RULE_THREAD = 50000001L
private const val GUILD_THREAD = 50577215L

/**
 * 使用说明（#10）。
 *
 * **本页只是内容表的视图**：所有条目（标题 + 正文）都来自 [GuideHints] 的唯一内容表，
 * 与首次欢迎卡、内容流里的上下文提示同 id 同文案，这里不再另抄一份说明。
 * 支持按关键词搜索、按任务分组（[GuideSection]）；只保留核心概念、常用任务与入口地图，
 * 细节留在操作发生的地方（按钮、空状态、上下文提示）。
 *
 * 旧版的「本版新增」手写版本卡已删除（包括那个没接上的 `onDismissWhatsNew`）：
 * 版本改动只看随版本发布的更新记录，不再在这里维护第二份。
 */
@Composable
fun UsageScreen(
    onOpenThread: (Long, String, Long, String) -> Unit,
    modifier: Modifier = Modifier,
    /** 「数据备份与迁移」入口。为 null 时只在说明里讲，不给跳转。 */
    onOpenBackup: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val keyword = query.trim()
    val matched = remember(keyword) { GuideHints.search(keyword) }
    val sections = remember(matched) {
        GuideSection.entries.mapNotNull { section ->
            val topics = matched.filter { it.section == section }
            if (topics.isEmpty()) null else section to topics
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text("搜索功能或关键词（如 引用、PNG、配色）", style = MaterialTheme.typography.bodySmall)
            },
            leadingIcon = {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(
                        onClick = { query = "" },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Clear,
                            contentDescription = "清除搜索",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                null
            },
        )
        Spacer(Modifier.height(8.dp))

        if (sections.isEmpty()) {
            Text(
                "没有找到匹配的说明。换个关键词试试，例如「引用」「PNG」「配色」。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            TextButton(onClick = { query = "" }) { Text("清空搜索") }
        }

        sections.forEach { (section, topics) ->
            SectionHeader(section.title)
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    topics.forEach { topic ->
                        Item(topic.title, topic.body)
                    }
                }
            }
        }

        // 搜索时收起末尾入口，避免「搜了个无关词却还看到一堆固定链接」。
        if (keyword.isEmpty()) {
            SectionHeader("延伸阅读与入口")
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    ClickableItem(
                        "全岛总版规",
                        "No.$RULE_THREAD",
                        onClick = { onOpenThread(RULE_THREAD, "全岛总版规", 0L, "") },
                    )
                    ClickableItem(
                        "X岛使用指南",
                        "No.$GUILD_THREAD",
                        onClick = { onOpenThread(GUILD_THREAD, "X岛使用指南", 0L, "") },
                    )
                    ClickableItem(
                        "领取饼干（官方用户系统）",
                        "饼干只由站点用户系统发放；点此前往，领取后把二维码内容或口令导入本应用。",
                        onClick = { openInBrowser(context, MEMBER_URL) },
                    )
                    if (onOpenBackup != null) {
                        ClickableItem(
                            "数据备份与迁移",
                            "在「我的 → 其他」里也有入口。",
                            onClick = onOpenBackup,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun Item(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ClickableItem(title: String, body: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(bottom = 12.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
