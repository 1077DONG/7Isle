package com.qihaodao.xdnmb.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.data.model.PostDto
import com.qihaodao.xdnmb.data.net.NmbApi
import com.qihaodao.xdnmb.ui.common.displayTime
import com.qihaodao.xdnmb.ui.content.LinkAction
import com.qihaodao.xdnmb.ui.content.htmlToPlainText
import com.qihaodao.xdnmb.ui.content.parsePostContent
import com.qihaodao.xdnmb.ui.theme.LocalAppColors

/**
 * 引用小窗。
 *
 * 岛上网页版与其他客户端的习惯是：点 >>No.xxxx 弹出被引用那条的内容看一眼，
 * 而不是把人从当前阅读位置拽走。所以这里默认只预览，
 * 需要跳过去时再点「定位到本串该楼」。
 *
 * 被引用的那条自己也可能带引用，因此这里**可以一层层点下去**，
 * 由 [backSteps] 提供「返回上一条」。[heightIn] + [verticalScroll] 保证长文不再顶出屏幕。
 */
@Composable
fun QuotePreviewSheet(
    post: PostDto?,
    /**
     * 这一楼要不要标 PO。由调用方判定：本串楼主发的回应才标，
     * 别的串的引用不标（那边的楼主是谁与本串无关）。
     */
    postIsPo: Boolean,
    loading: Boolean,
    error: String?,
    cdnBase: String?,
    canLocate: Boolean,
    /**
     * 「打开原帖 / 打开所在串」的目标与文案。
     * 引用的是串首（resto=0）→「打开原帖」；引用的是**别的串**的回应
     * （resto 不是本串）→「打开所在串」。本串自己的回应为 null
     * （那种情况走「定位到本串该楼」）。
     */
    openThreadTarget: Pair<Long, String>?,
    /** 还能往回退几层（0 = 没有上一层的引用）。 */
    backSteps: Int,
    onLocate: () -> Unit,
    onBack: () -> Unit,
    onCopy: () -> Unit,
    /** 小窗里再点引用：继续往里看。 */
    onRef: (Long) -> Unit,
    onOpenThread: (Long) -> Unit,
    onOpenUrl: (String) -> Unit,
    /**
     * 点开小窗里的配图（1.3.5）。大图是独立窗口，会盖在小窗上面，
     * 所以这里**不关小窗**：看完关掉大图，人还停在同一条引用上。
     */
    onOpenImage: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    // 1.3.8：从「系统底部弹窗」改为「应用内覆盖层」。
    // 它和看图叠加时，系统窗口永远压在覆盖层之上，于是「引用小窗盖住大图」。
    // 改成树内覆盖后，挂在 AppRoot 最外层的看图就能正常盖在它上面。
    BackHandler(enabled = true) { onDismiss() }

    Box(
        Modifier
            .fillMaxSize()
            // 统一使用较轻遮罩（与 Material 底部弹层 / 其它应用内弹层一致）。
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onDismiss() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        // 观感对齐原来的底部弹窗（1.3.8d）：无描边、无高程着色，只有顶部圆角 + 一根拖拽条。
        // 之前用 Surface + tonalElevation 会画出一条比底色更亮的接缝，看着像"难看的上下边框"。
        Surface(
            modifier = Modifier.fillMaxWidth().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                // 吃掉落在面板上的点击，只有点遮罩才关闭（1.3.16）
            ) { },
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
        ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp)) {
            // 顶部拖拽条：底部面板的视觉语言，取代原先窗口自带的把手
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .align(Alignment.CenterHorizontally)
                    .size(width = 32.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
            )
            when {
                loading -> Row(
                    Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("正在取那条回应…", style = MaterialTheme.typography.bodySmall)
                }

                error != null -> Box(Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
                    Text(
                        error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                post != null -> {
                    val appColors = LocalAppColors.current
                    val parsed = remember(post.id, post.content, appColors.link, appColors.quote) {
                        parsePostContent(post.content, linkColor = appColors.link, quoteColor = appColors.quote)
                    }
                    val full = NmbApi.imageUrl(cdnBase, post.img, post.ext, thumb = false)
                    val thumb = NmbApi.imageUrl(cdnBase, post.img, post.ext, thumb = true)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CookieChip(post.userHash, isAdmin = post.admin == true)
                        // 楼主标记：判定交给调用方（串首饼干比对 + admin 标记），
                        // 与回应区同一个结论，两处不会出现「回应里有、引用里没有」。
                        if (postIsPo) {
                            Spacer(Modifier.width(6.dp))
                            PoBadge()
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = post.name?.takeIf { it.isNotBlank() && it != "无名氏" } ?: "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            // 加了 PO 徽章之后这一行更挤了：名字让出余量并省略，
                            // 时间永远贴在右边，不会被长名字挤出屏幕
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            displayTime(post.now),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "No.${post.id}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(10.dp))

                    // 正文 + 配图一起滚：引用一长，原来的版面直接顶到屏幕外就翻不动了
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 400.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        if (parsed.isEmpty && full.isNullOrBlank()) {
                            Text(
                                "这条没有正文",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            RichText(
                                parsed = parsed,
                                onAction = { action ->
                                    when (action) {
                                        is LinkAction.Ref -> onRef(action.postId)
                                        is LinkAction.OpenThread -> onOpenThread(action.tid)
                                        // 小窗里再遇到裸号码：当作引用处理（与改动前一致）。
                                        // 小窗本身就只是「看一条内容」，没有更合适的去处。
                                        is LinkAction.OpenPostNo -> onRef(action.no)
                                        is LinkAction.OpenUrl -> onOpenUrl(action.url)
                                    }
                                },
                            )
                        }

                        if (!full.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            PostImage(
                                url = full,
                                thumbUrl = thumb,
                                onOpen = onOpenImage,
                            )
                        }
                    }

                    // 既不能定位（不在本串已载入范围内）又不是串首：它只能是别的串里
                    // 的一条回应。把这一点说明白，免得用户点了「打开原帖」才发现打不开。
                    if (!canLocate && openThreadTarget == null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "这是某串里的一条回应，不是帖子本身，无法作为帖子打开。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (backSteps > 0) {
                            TextButton(onClick = onBack) { Text("返回上一条") }
                        }
                        if (canLocate) {
                            TextButton(onClick = onLocate) { Text("定位到本串该楼") }
                        }
                        openThreadTarget?.let { (targetTid, label) ->
                            TextButton(onClick = {
                                onDismiss()
                                onOpenThread(targetTid)
                            }) { Text(label, maxLines = 1, softWrap = false) }
                        }
                        TextButton(onClick = onCopy) { Text("复制内容") }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onDismiss) { Text("关闭") }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        }
    }
}
