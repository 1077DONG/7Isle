package com.qihaodao.xdnmb.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.BuildConfig
import com.qihaodao.xdnmb.ui.LibraryTab
import com.qihaodao.xdnmb.ui.Route
import com.qihaodao.xdnmb.ui.common.AppCard
import com.qihaodao.xdnmb.ui.common.SectionHeader
import kotlinx.coroutines.launch

/**
 * 「我的」。
 *
 * 版块阅读是这个 App 的主线，所以历史、设置这些都收在这里，
 * 但每一项都带一句说明，避免藏起来之后用户找不到。
 */
@Composable
fun ProfileScreen(
    container: AppContainer,
    onNavigate: (Route) -> Unit,
    onOpenLibrary: (LibraryTab) -> Unit,
    /** 直达订阅页并展开分类管理（1.3.8c）。 */
    onOpenGroupManage: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val cookies = container.cookies.cookiesFlow.collectAsStateWithLifecycle(emptyList())
    val activeRead by container.cookies.activeReadFlow.collectAsStateWithLifecycle(null)
    val postingCookie = activeRead

    // 1.3.0a：删掉了「换机与备份」的顶部提示条。
    // 它原本是为了让新用户发现备份，但常驻在首页第一个位置，抢了「我的身份」的注意力。
    // 入口仍然在下面「其他 → 数据备份与迁移」，使用说明里也有一整节。
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {

        // ------------------------------------------------------- 身份
        SectionHeader("我的身份")
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                if (postingCookie == null) {
                    Text(
                        "还没有饼干",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "仅浏览时无需配置。如需发布新串或回应，请先在网页版用户系统中领取饼干并导入。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { onNavigate(Route.Cookies) }) { Text("去添加饼干") }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "用「${postingCookie.name}」发言",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (cookies.value.size > 1) {
                                    "您有 ${cookies.value.size} 块饼干，可在发帖时选择使用哪一块。"
                                } else {
                                    "此即您在岛上的身份凭证，请妥善保管。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(onClick = { onNavigate(Route.Cookies) }) { Text("管理") }
                    }
                }
            }
        }

        // ------------------------------------------------------- 阅读记录
        SectionHeader("阅读记录")
        AppCard(Modifier.fillMaxWidth()) {
            Column {
                EntryRow(
                    icon = Icons.Rounded.History,
                    title = "浏览历史",
                    subtitle = "浏览过的串会记录在此，便于继续阅读",
                    onClick = { onOpenLibrary(LibraryTab.History) },
                )
                EntryRow(
                    icon = Icons.Rounded.Bookmarks,
                    title = "我的发言",
                    subtitle = "自己发布的新串与回应，仅保存在本机",
                    onClick = { onOpenLibrary(LibraryTab.Posts) },
                )
            }
        }

        // ------------------------------------------------------- 阅读
        // 「订阅 ID」那张卡在 1.3.8 删掉了：它和「订阅」页的功能重复，
        // 单独占一张卡反而让这一页显得空。腾出的位置给两个真正常用的入口。
        SectionHeader("订阅与阅读")
        AppCard(Modifier.fillMaxWidth()) {
            Column {
                EntryRow(
                    icon = Icons.Rounded.Tag,
                    title = "订阅分类",
                    subtitle = "整理分类、改名、解散与排序",
                    onClick = { onOpenGroupManage() },
                )
                EntryRow(
                    icon = Icons.Rounded.Settings,
                    title = "阅读设置",
                    subtitle = "字号、行间距、内容宽度与主题",
                    onClick = { onNavigate(Route.Settings) },
                )
            }
        }

        // ------------------------------------------------------- 其他
        SectionHeader("其他")
        AppCard(Modifier.fillMaxWidth()) {
            Column {
                // 1.3.21：设置入口上移到「其他」首位，进入「我的」不用再往下翻过大半屏。
                EntryRow(
                    icon = Icons.Rounded.Settings,
                    title = "设置",
                    subtitle = "外观、字号、图片加载、默认名字",
                    onClick = { onNavigate(Route.Settings) },
                )
                EntryRow(
                    icon = Icons.Rounded.Cookie,
                    title = "饼干管理",
                    subtitle = "添加与切换饼干（每账号上限 5 块）",
                    onClick = { onNavigate(Route.Cookies) },
                )
                EntryRow(
                    icon = Icons.Rounded.Block,
                    title = "屏蔽管理",
                    subtitle = "按时间线屏蔽的来源版块与屏蔽的串",
                    onClick = { onNavigate(Route.Blocked) },
                )
                EntryRow(
                    icon = Icons.Rounded.Tag,
                    title = "按串号打开",
                    subtitle = "已知串号时可直接打开",
                    onClick = { onNavigate(Route.LookupThread) },
                )
                // 换机与备份从独立分节并进「其他」（1.3.0a）：它属于"偶尔用一次"的功能，
                // 单独占一个分节太显眼。
                EntryRow(
                    icon = Icons.Rounded.SaveAlt,
                    title = "数据备份与迁移",
                    subtitle = "把饼干、订阅、历史与屏蔽名单导出一个文件；导入时融合，不覆盖",
                    onClick = { onNavigate(Route.Backup) },
                )
                EntryRow(
                    icon = Icons.Rounded.HelpOutline,
                    title = "使用说明",
                    subtitle = "功能位置与各项操作的说明",
                    onClick = { onNavigate(Route.Usage) },
                )
                EntryRow(
                    icon = Icons.Rounded.Gavel,
                    title = "服务条款与隐私",
                    subtitle = "免责声明、知识产权与隐私政策",
                    onClick = { onNavigate(Route.Agreements) },
                )
                EntryRow(
                    icon = Icons.Rounded.Info,
                    title = "关于七号岛",
                    subtitle = "版本 ${BuildConfig.VERSION_NAME}、致谢与反馈方式",
                    onClick = { onNavigate(Route.Settings) },
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "七号岛是 X 岛揭示板（nmbxd.com）的第三方客户端，与 X 岛官方不存在隶属关系。" +
                "完整声明见「服务条款与隐私」。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun EntryRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    showArrow: Boolean = true,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showArrow) {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.outline,
            )
        }
    }
}
