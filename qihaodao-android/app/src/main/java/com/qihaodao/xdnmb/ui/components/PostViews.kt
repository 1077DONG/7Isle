package com.qihaodao.xdnmb.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qihaodao.xdnmb.data.model.PostDto
import com.qihaodao.xdnmb.data.model.ThreadDto
import com.qihaodao.xdnmb.data.model.realTitle
import com.qihaodao.xdnmb.data.net.NmbApi
import com.qihaodao.xdnmb.ui.content.LinkAction
import com.qihaodao.xdnmb.ui.content.htmlToPlainText
import com.qihaodao.xdnmb.ui.content.parsePostContent
import com.qihaodao.xdnmb.ui.common.displayTime
import com.qihaodao.xdnmb.ui.common.isLongPressOnNo
import com.qihaodao.xdnmb.ui.common.shareText
import com.qihaodao.xdnmb.ui.common.threadShareText
import com.qihaodao.xdnmb.ui.common.threadShareUrl
import com.qihaodao.xdnmb.ui.theme.LocalAppColors

/**
 * 饼干标识。发言时用的是哪块饼干，在岛上就是身份。
 * 岛上大多数人没有名字（显示为无名氏），所以名字一般不显示，只留这串 7 位编号。
 *
 * 1.3.1d：管理员改用**服务端给的 [isAdmin] 判定**，不再只认 `user_hash == "Admin"`。
 * 站点的红名不是「名字叫 Admin」——除了那个固定账号，其他管理员用的是普通格式的饼干码
 * （例如 `Ovear`），网页端凭 `admin` 字段把它们显示成红名。只认字面值的结果是
 * 置顶串（楼主恰好叫 `Admin`）显示正常，其他管理员串一片灰。
 */
@Composable
fun CookieChip(
    userHash: String?,
    modifier: Modifier = Modifier,
    isAdmin: Boolean = false,
) {
    val value = userHash?.takeIf { it.isNotBlank() } ?: return
    val admin = isAdmin || value.equals("Admin", ignoreCase = true)
    val isTip = !admin && value.equals("Tips", ignoreCase = true)
    val bg = when {
        admin -> MaterialTheme.colorScheme.errorContainer
        isTip -> LocalAppColors.current.subscribed.copy(alpha = 0.18f)
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val fg = when {
        admin -> MaterialTheme.colorScheme.onErrorContainer
        isTip -> LocalAppColors.current.subscribed
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Box(
        modifier
            // 饼干码有两种：7 位的显示名（WWSS6Al）与未登录时那串很长的百分号编码。
            // 后者不封顶会把同一行的版块名与时间挤出屏幕（1.3.0b）。
            .widthIn(max = 132.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 楼主标记。主帖和楼主的回应都会带上。 */
@Composable
fun PoBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(LocalAppColors.current.poAccent.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            "PO",
            style = MaterialTheme.typography.labelSmall,
            color = LocalAppColors.current.poAccent,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** SAGE 是管理员的处置标记（让串沉下去），只读展示，不给用户开关。 */
/**
 * SAGE 印记。
 *
 * SAGE 是**管理员对串的处置标记**（让它沉下去），不是发言者能选的，所以只读展示。
 * 用户反馈「太不明显」——原先是一块灰底灰字，混在元信息里根本认不出来。
 * 它的作用本来就是**警示**，就该跟旁边的普通标签长得不一样，故改成红底白字的印记。
 * 红底与白字走当前配色的 semantic.sage / extra.onSage（五套共用同一红，但不写死）。
 */
@Composable
private fun SageBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .background(LocalAppColors.current.sage)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            "SAGE",
            style = MaterialTheme.typography.labelSmall,
            color = LocalAppColors.current.onSage,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
        )
    }
}

/**
 * 「+N 新回应」。
 *
 * 订阅的意义就是追更，所以这个标记必须一眼看见；但它**不是警示**，
 * 配色刻意与 SAGE 印记的红区分开，用主题的容器色。
 */
/** 列表卡片 meta 行里的一行小字（时间、回应数）。限一行，不许折成竖排。 */
@Composable
private fun MetaText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        maxLines = 1,
        softWrap = false,
    )
}

/**
 * 列表里的作者名（1.3.1b）。
 *
 * 与 [MetaText] 的区别：名字可能很长（有人把一句话当名字写），所以限宽 + 省略号，
 * 颜色也略深一档——它是「谁发的」，与时间、回应数那些元信息不是一回事。
 *
 * 只在**真的写了名字**时显示（1.3.2）：站点对没填名字的发言一律返回「无名氏」，
 * 那条串名跟没有一样，摆在卡片上只会让每一行多三个同义字。
 */
@Composable
private fun PosterName(name: String?) {
    val value = name?.trim()?.takeIf { it.isNotBlank() && it != "无名氏" } ?: return
    Text(
        text = value,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 160.dp),
    )
}

@Composable
private fun NewReplyBadge(count: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            // 必须限一行、不许折行：以前没写这两项，窄屏被挤压时会变成一列竖排的字
            text = "+$count 新回应",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * 来源版块标签。
 *
 * 只在时间线里用：时间线是多个版块的合成流，不标出来就看不出这条串的来源。
 * 版块页本身只有一个版块，标了是废话。
 */
@Composable
private fun BoardTag(name: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .widthIn(max = 96.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 名字只在真的填了的时候才显示，避免满屏「无名氏」。 */
@Composable
private fun OptionalName(name: String?) {
    val value = name?.takeIf { it.isNotBlank() && it != "无名氏" } ?: return
    Text(
        text = value,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

// ---------------------------------------------------------------------------------
// 列表里的串卡片
// ---------------------------------------------------------------------------------

@OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
@Composable
fun ThreadCard(
    thread: ThreadDto,
    cdnBase: String?,
    onClick: () -> Unit,
    /** 统一复制入口（见 [com.qihaodao.xdnmb.ui.common.rememberCopyToClipboard]）。 */
    onCopy: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    /**
     * 来源版块名。只在**时间线**里传——
     * 时间线是多个版块的合成流，不标出来就看不出这条串打哪儿来。
     */
    boardLabel: String? = null,
    /**
     * 订阅追更：自从上次进过这个串之后，新增的回应数。
     * 0 表示不显示（订阅页以外的列表一律传 0）。
     */
    newReplyCount: Int = 0,
    /**
     * 这条串被静音了新回应（1.3.9b）：角标不显示，但要留一个很轻的标记，
     * 否则用户只会觉得"怎么一直没更新"，想不起是自己关的。
     */
    mutedNotice: Boolean = false,
    /**
     * 长按菜单里追加的快捷操作（例如订阅页的「取消订阅」、版块页的「屏蔽此串」）。
     * 列表页各自能提供什么就传什么，提供不了就留空——不为了凑菜单硬造能力。
     */
    extraActions: List<Pair<String, () -> Unit>> = emptyList(),
    /**
     * 是否允许长按弹菜单。订阅页的多选模式下要关掉——那时用户在勾选，
     * 长按突然弹个菜单会打断操作。
     */
    longPressEnabled: Boolean = true,
    /**
     * 接管长按（1.3.1a）。传了这个就不弹默认的复制菜单，改由调用方决定弹什么。
     *
     * 订阅页用它直接开「移动到分类」弹窗：分类是订阅页独有的事，
     * 塞进通用菜单会把每一张卡片的菜单都拉长。
     */
    onLongPress: (() -> Unit)? = null,
) {
    val preview = remember(thread.content) { htmlToPlainText(thread.content) }
    val thumb = NmbApi.imageUrl(cdnBase, thread.img, thread.ext, thumb = true)
    // 点缩略图看大图（1.3.5）：列表里给的是缩略图，这里要的是原图地址
    val fullImage = NmbApi.imageUrl(cdnBase, thread.img, thread.ext, thumb = false)
    val openImage = LocalOpenImage.current
    // 分享（1.3.5b）：走系统面板，见 ui/common/Share.kt
    val context = LocalContext.current
    val title = thread.realTitle
    val hasTitle = title != null
    // 长按列表卡片弹快捷菜单（1.2.2a）。用 combinedClickable 而不是自己接手势：
    // 它是 clickable 的原地升级，单击行为完全不变，不会和列表滚动/条目点击打架。
    var menuOpen by remember { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (longPressEnabled) {
                    onLongPress ?: { menuOpen = true }
                } else {
                    null
                },
            )
            .padding(horizontal = 16.dp, vertical = 15.dp),
    ) {
        // 菜单挂在一个零尺寸 Box 上：DropdownMenu 是弹窗，锚点放在卡片左上角即可
        Box {
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("复制串号") },
                    onClick = { menuOpen = false; onCopy("${thread.id}", "串号") },
                )
                DropdownMenuItem(
                    text = { Text("复制链接") },
                    onClick = {
                        menuOpen = false
                        onCopy("https://www.nmbxd1.com/t/${thread.id}", "本串链接")
                    },
                )
                DropdownMenuItem(
                    text = { Text("分享此串") },
                    onClick = {
                        menuOpen = false
                        // 标题 + 正文开头几句 + 链接（1.3.6：不再把「No.串号」带出去）
                        shareText(
                            context,
                            threadShareText(thread.realTitle, preview, threadShareUrl(thread.id)),
                            "分享此串",
                        )
                    },
                )
                DropdownMenuItem(
                    text = { Text("复制正文") },
                    onClick = { menuOpen = false; onCopy(preview, "正文") },
                )
                extraActions.forEach { (label, action) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = { menuOpen = false; action() },
                    )
                }
            }
        }
        Row {
            Column(Modifier.weight(1f)) {
                if (title != null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (preview.isNotBlank()) Spacer(Modifier.height(4.dp))
                }
                if (preview.isNotBlank()) {
                    Text(
                        // 没有标题时正文就是标题，字号略大一档
                        text = preview,
                        style = if (hasTitle) MaterialTheme.typography.bodyMedium
                        else MaterialTheme.typography.bodyLarge,
                        color = if (hasTitle) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))
                // 这一行改用 FlowRow（1.2.2b）。
                //
                // 原因：竖屏下版块名一长，Row 里所有标签挤在一行，最后一个被压到 0 宽，
                // 而「+N 新回应」的 Text 没有限行，于是被逐字折行 —— 屏幕上就是竖排的
                // 「＋78 新回应」，甚至整块消失。FlowRow 放不下时整体换到第二行，
                // 平板宽度下仍然是一行，不影响双栏显示。
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (!boardLabel.isNullOrBlank()) BoardTag(boardLabel)
                    CookieChip(thread.userHash, isAdmin = thread.admin == true)
                    // 作者名（1.3.1b）：岛上有人的 name 就是当副标题写的，
                    // 列表里看不到它，就得点进去才知道这条串是谁发的。
                    // 只在真写了名字时显示——空名字统一铺「无名氏」会让每一行多三个同义字。
                    // 1.3.2 起「无名氏」本身也不显示了（见 [PosterName]）。
                    PosterName(thread.name)
                    // 回应数未知时干脆不写。订阅接口不返回 ReplyCount，补取完成前若
                    // 显示「回应 0」，会让人误以为这个串没人回过（2026-09-27 真机发现）。
                    thread.replyCount?.let { count ->
                        MetaText("回应 $count")
                    }
                    if (newReplyCount > 0 && !mutedNotice) NewReplyBadge(newReplyCount)
                    if (mutedNotice) MetaText("静音")
                    if (thread.sage == true) SageBadge()
                    MetaText(displayTime(thread.now))
                }
            }
            if (!thumb.isNullOrBlank()) {
                Spacer(Modifier.width(12.dp))
                ThumbImage(
                    url = thumb,
                    onClick = if (!fullImage.isNullOrBlank()) {
                        { openImage(fullImage) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------
// 串详情里的楼主与回应
// ---------------------------------------------------------------------------------

@Composable
fun OpSection(
    post: PostDto,
    cdnBase: String?,
    subscribed: Boolean?,
    onSubscribeToggle: () -> Unit,
    onOpenImage: (String) -> Unit,
    onRef: (Long) -> Unit,
    onOpenThread: (Long) -> Unit,
    onOpenUrl: (String) -> Unit,
    /** 正文里的裸数字。岛上的规矩是「是串就进串、是楼就进楼」，判定由调用方做。 */
    onOpenPostNo: (Long) -> Unit = onRef,
    /** 引用串首。串首也是可以引用的，以前这里没有入口。 */
    onQuote: (PostDto) -> Unit,
    /** 统一复制入口（见 [com.qihaodao.xdnmb.ui.common.rememberCopyToClipboard]）。 */
    onCopy: (String, String) -> Unit,
    onCopyLink: () -> Unit,
    /** 屏蔽这块饼干（1.2.2b）。为 null 时不显示这一项；参数是 userHash 与显示名。 */
    onBlockCookie: ((String, String) -> Unit)? = null,
    /** 举报此串（1.3.2）。为 null 时不显示这一项。 */
    onReport: ((PostDto) -> Unit)? = null,
    /** 分享本串（1.3.5b）。为 null 时不显示这一项。 */
    onShare: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val appColors = LocalAppColors.current
    val parsed = remember(post.content, appColors.link, appColors.quote) {
        parsePostContent(post.content, linkColor = appColors.link, quoteColor = appColors.quote)
    }
    val full = NmbApi.imageUrl(cdnBase, post.img, post.ext, thumb = false)
    val thumb = NmbApi.imageUrl(cdnBase, post.img, post.ext, thumb = true)
    val hasTitle = post.realTitle != null
    // 操作菜单不额外占版面：长按正文其他处唤出（楼号本身的长按只复制串号，见下）
    var menuOpen by remember { mutableStateOf(false) }
    // 长按 No. 的命中判定（下一版本 #7.1）：记录整条发言与楼号各自在根坐标中的范围。
    // 子级楼号的点击会先消费按下事件，父级长按又要用 requireUnconsumed = false 才能收到，
    // 所以不能靠消费与否区分，改为看按下位置是否落在楼号范围内。
    var selfBounds by remember { mutableStateOf<Rect?>(null) }
    var noBounds by remember { mutableStateOf<Rect?>(null) }
    val currentOnCopy by rememberUpdatedState(onCopy)

    // 长按整张正文也弹同一个菜单（1.2.2a）：岛上的正文长短不一，
    // 只靠点「No.xxxx」那个小目标太费劲。子控件（帖号、正文里的串号/链接、图片）
    // 会先拿到事件并消费，所以这个长按不会抢走它们的点击。
    //
    // 串首做成一条满宽的浅色「页头带」（1.3.0b）。
    //
    // 1.3.0a 用的是「内缩 8dp 的圆角卡片 + 底部一条横线」，两处都不对：
    //  - 底色是 surfaceVariant(#F0F4F5) 再乘 0.45 alpha 铺在白底上 ≈ #F8FAFA，等于没铺；
    //  - 内缩 + 圆角让正文与回应的左边线错开 8dp，读起来像浮在页面上的一块卡片；
    //  - 横线单独存在时只是多了一根线，说明不了任何事。
    // 现在：**满宽、无圆角、左右内边距与回应一致（16dp）**，
    // 正文与回应从同一条竖线开始，区别只剩底色 —— 这是最自然的一种分法。
    // 仍刻意**不加左侧色条**：平板双栏时那条竖线会贴着中缝，看起来像分割线本身。
    Column(
        modifier
            .fillMaxWidth()
            // 不透明底色：链接 / 引用等语义色在 10 组配色上都要达到正文 4.5:1。
            // 旧写法把 secondaryContainer 以 55% 叠在未知底色上，海青深浅都无法保证。
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .onGloballyPositioned { selfBounds = it.boundsInRoot() }
            // 长按整条发言弹菜单（1.2.2a）。1.3.6e 修了一个真 bug：
            //
            // 旧写法 `detectTapGestures(onLongPress = …)` 要求「按下事件未被消费」，
            // 而正文里的串号是可点元素，它先把 down 消费掉了 —— 父层永远等不到长按，
            // 于是「正文含串号」的发言长按失灵、纯文本却正常。这里改成不要求未消费。
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val longPress = awaitLongPressOrCancellation(down.id)
                    if (longPress != null) {
                        if (isLongPressOnNo(selfBounds, noBounds, down.position)) {
                            // 长按楼号（下一版本 #7.1）：只复制该串号并给「已复制串号」反馈。
                            // 由父级统一处理，不弹菜单，也不会再触发子级的单击引用。
                            currentOnCopy(post.id.toString(), "串号")
                        } else {
                            menuOpen = true
                        }
                        longPress.consume()
                        // 吃掉后续事件直到抬手（1.3.6f 自查）：正文里的串号是可点元素，
                        // 不消费的话抬手时它会再触发一次「引用」，变成菜单和回复面板同时弹出。
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                        }
                    }
                }
            }
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PoBadge()
            Spacer(Modifier.width(6.dp))
            CookieChip(post.userHash, isAdmin = post.admin == true)
            Spacer(Modifier.width(8.dp))
            // 名字占剩余宽度并自己省略：长昵称不再把 SAGE 徽标顶出屏幕（1.3.6e）
            Box(Modifier.weight(1f)) { OptionalName(post.name) }
            if (post.sage == true) {
                Spacer(Modifier.width(6.dp))
                SageBadge()
            }
        }

        if (hasTitle) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = post.title.orEmpty(),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (!parsed.isEmpty) {
            Spacer(Modifier.height(10.dp))
            RichText(
                parsed = parsed,
                onAction = { action -> handleAction(action, onOpenImage, onRef, onOpenThread, onOpenUrl, onOpenPostNo) },
            )
        }

        if (!full.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            PostImage(url = full, thumbUrl = thumb, onOpen = onOpenImage)
        }

        if (parsed.inlineImages.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            InlineImages(urls = parsed.inlineImages, onOpen = onOpenImage)
        }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // 串首也要能引用、能拿走串号——以前这里只是一行死文字
            Box {
                Text(
                    "No.${post.id}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        // 楼号在根坐标中的实际命中范围，供父级长按判定（#7.1）
                        .onGloballyPositioned { noBounds = it.boundsInRoot() }
                        // 1.3.6e：单击串号 = 引用（与回应同一套规矩）；
                        // 长按楼号 = 复制串号（由父级长按按落点判定），不再弹菜单（#7.1）
                        .clickable { onQuote(post) }
                        .padding(horizontal = 3.dp, vertical = 2.dp),
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("引用串首") },
                        onClick = { menuOpen = false; onQuote(post) },
                    )
                    DropdownMenuItem(
                        text = { Text("复制正文") },
                        onClick = {
                            menuOpen = false
                            onCopy(htmlToPlainText(post.content), "正文")
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("复制串号") },
                        onClick = { menuOpen = false; onCopy("${post.id}", "串号") },
                    )
                    DropdownMenuItem(
                        text = { Text("复制链接") },
                        onClick = { menuOpen = false; onCopyLink() },
                    )
                    if (onShare != null) {
                        DropdownMenuItem(
                            text = { Text("分享此串") },
                            onClick = { menuOpen = false; onShare() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("复制饼干码") },
                        onClick = { menuOpen = false; onCopy(post.userHash.orEmpty(), "饼干码") },
                    )
                    if (!post.now.isNullOrBlank()) {
                        DropdownMenuItem(
                            text = { Text("复制发布时间") },
                            onClick = { menuOpen = false; onCopy(post.now, "发布时间") },
                        )
                    }
                    val cookieHash = post.userHash.orEmpty()
                    if (onBlockCookie != null && cookieHash.isNotBlank()) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("屏蔽饼干") },
                            onClick = {
                                menuOpen = false
                                onBlockCookie(cookieHash, post.name.orEmpty())
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                        )
                    }
                    if (onReport != null) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("举报") },
                            onClick = { menuOpen = false; onReport(post) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                        )
                    }
                }
            }
            if (!post.now.isNullOrBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    displayTime(post.now),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = onSubscribeToggle,
                contentPadding = PaddingValues(horizontal = 8.dp),
                // 已订阅时用配色的 semantic.subscribed 强调；未订阅保持默认主色。
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (subscribed == true) LocalAppColors.current.subscribed
                    else MaterialTheme.colorScheme.primary,
                ),
            ) {
                Icon(
                    imageVector = if (subscribed == true) Icons.Rounded.Bookmark
                    else Icons.Rounded.BookmarkBorder,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                // 1.3.4g：原来写「订阅」，与底栏的「订阅」页、顶栏的书签图标三处同名，
                // 放在回应区底部容易被读成「订阅这条回应」。写明是本串。
                Text(if (subscribed == true) "已订阅" else "订阅本串")
            }
        }
    }
}

/**
 * 一条回应。
 * 刻意不显示「回复」按钮：点左边的帖号弹菜单（引用 / 复制），保持版面干净。
 */
@Composable
fun ReplyItem(
    post: PostDto,
    cdnBase: String?,
    highlight: Boolean,
    isPo: Boolean,
    onOpenImage: (String) -> Unit,
    onRef: (Long) -> Unit,
    onOpenThread: (Long) -> Unit,
    onOpenUrl: (String) -> Unit,
    /** 正文里的裸数字。岛上的规矩是「是串就进串、是楼就进楼」，判定由调用方做。 */
    onOpenPostNo: (Long) -> Unit = onRef,
    onQuote: (PostDto) -> Unit,
    /** 统一复制入口（见 [com.qihaodao.xdnmb.ui.common.rememberCopyToClipboard]）。 */
    onCopy: (String, String) -> Unit,
    onCopyLink: (Long) -> Unit,
    /** 屏蔽这块饼干（1.2.2b）。为 null 时不显示这一项；参数是 userHash 与显示名。 */
    onBlockCookie: ((String, String) -> Unit)? = null,
    /** 举报这条回应（1.3.2）。为 null 时不显示这一项。 */
    onReport: ((PostDto) -> Unit)? = null,
    /** 分享这一楼（1.3.5b）。参数是楼层号，链接里要带 `#r<楼号>`。为 null 时不显示。 */
    onShare: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val appColors = LocalAppColors.current
    val parsed = remember(post.content, appColors.link, appColors.quote) {
        parsePostContent(post.content, linkColor = appColors.link, quoteColor = appColors.quote)
    }
    val full = NmbApi.imageUrl(cdnBase, post.img, post.ext, thumb = false)
    val thumb = NmbApi.imageUrl(cdnBase, post.img, post.ext, thumb = true)
    var menuOpen by remember { mutableStateOf(false) }
    // 长按 No. 的命中判定（下一版本 #7.1）：记录整条回应与楼号各自在根坐标中的范围。
    // 父级长按按落点区分：落在楼号上只复制串号，落在正文其他处才弹菜单。
    var selfBounds by remember { mutableStateOf<Rect?>(null) }
    var noBounds by remember { mutableStateOf<Rect?>(null) }
    val currentOnCopy by rememberUpdatedState(onCopy)

    Column(
        modifier
            .fillMaxWidth()
            .background(
                // 定位高亮同样用不透明容器色，避免 35% 叠底把链接 / 引用压到 4.5 以下。
                if (highlight) MaterialTheme.colorScheme.surfaceContainerHigh
                else Color.Transparent
            )
            .onGloballyPositioned { selfBounds = it.boundsInRoot() }
            // 长按整条回应弹菜单（1.2.2a）。子控件先拿事件并消费，
            // 所以正文里的串号/链接点击、图片点击都不受影响。
            // 长按整条发言弹菜单（1.2.2a）。1.3.6e 修了一个真 bug：
            //
            // 旧写法 `detectTapGestures(onLongPress = …)` 要求「按下事件未被消费」，
            // 而正文里的串号是可点元素，它先把 down 消费掉了 —— 父层永远等不到长按，
            // 于是「正文含串号」的发言长按失灵、纯文本却正常。这里改成不要求未消费。
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val longPress = awaitLongPressOrCancellation(down.id)
                    if (longPress != null) {
                        if (isLongPressOnNo(selfBounds, noBounds, down.position)) {
                            // 长按楼号（下一版本 #7.1）：只复制该串号并给「已复制串号」反馈。
                            // 由父级统一处理，不弹菜单，也不会再触发子级的单击引用。
                            currentOnCopy(post.id.toString(), "串号")
                        } else {
                            menuOpen = true
                        }
                        longPress.consume()
                        // 吃掉后续事件直到抬手（1.3.6f 自查）：正文里的串号是可点元素，
                        // 不消费的话抬手时它会再触发一次「引用」，变成菜单和回复面板同时弹出。
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                        }
                    }
                }
            }
            .padding(horizontal = 16.dp, vertical = 15.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                Text(
                    text = "No.${post.id}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        // 楼号在根坐标中的实际命中范围，供父级长按判定（#7.1）
                        .onGloballyPositioned { noBounds = it.boundsInRoot() }
                        // 1.3.6e：单击串号 = 直接引用（与蓝岛一致）；
                        // 长按楼号 = 复制串号（由父级长按按落点判定）；菜单由长按正文其他处唤出。
                        .clickable { onQuote(post) }
                        .padding(horizontal = 3.dp, vertical = 2.dp),
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("引用") },
                        onClick = { menuOpen = false; onQuote(post) },
                    )
                    DropdownMenuItem(
                        text = { Text("复制正文") },
                        onClick = {
                            menuOpen = false
                            onCopy(htmlToPlainText(post.content), "正文")
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("复制串号") },
                        onClick = { menuOpen = false; onCopy("${post.id}", "串号") },
                    )
                    // 「复制本串链接」已删（1.3.0a）：这是**某一条回应**的菜单，
                    // 给出的却是整串的地址，复制出去对定位这条回应没有帮助。
                    // 需要串链接时走串首菜单或顶栏，那里才是它该在的位置。
                    if (onShare != null) {
                        // 分享这一楼（1.3.5b）：链接带 #r<楼号>，点开就能定位到它
                        DropdownMenuItem(
                            text = { Text("分享此楼") },
                            onClick = { menuOpen = false; onShare(post.id) },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("复制饼干码") },
                        onClick = { menuOpen = false; onCopy(post.userHash.orEmpty(), "饼干码") },
                    )
                    if (!post.now.isNullOrBlank()) {
                        DropdownMenuItem(
                            text = { Text("复制发布时间") },
                            onClick = { menuOpen = false; onCopy(post.now, "发布时间") },
                        )
                    }
                    val cookieHash = post.userHash.orEmpty()
                    if (onBlockCookie != null && cookieHash.isNotBlank()) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("屏蔽饼干") },
                            onClick = {
                                menuOpen = false
                                onBlockCookie(cookieHash, post.name.orEmpty())
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                        )
                    }
                    if (onReport != null) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("举报") },
                            onClick = { menuOpen = false; onReport(post) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            if (isPo) {
                PoBadge()
                Spacer(Modifier.width(6.dp))
            }
            CookieChip(post.userHash, isAdmin = post.admin == true)
            // 时间独占右端：名字再长也只在自己那一行省略，不会把时间挤没（1.3.6e）
            Spacer(Modifier.weight(1f))
            Text(
                displayTime(post.now),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // 发言自带的标题放在作者之前（1.3.6g 用户要求：标题在上、作者在下）。
        // 「无标题」这类占位由 realTitle 过滤掉，不会多出一行空的。
        post.realTitle?.let { title ->
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        // 名字单独一行：太长的昵称只会自己省略，不再和时间抢宽度（1.3.6e）
        if (!post.name.isNullOrBlank() && post.name != "无名氏" || post.sage == true) {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OptionalName(post.name)
                if (post.sage == true) {
                    Spacer(Modifier.width(6.dp))
                    SageBadge()
                }
            }
        }

        if (!parsed.isEmpty) {
            Spacer(Modifier.height(8.dp))
            RichText(
                parsed = parsed,
                style = MaterialTheme.typography.bodyLarge,
                onAction = { action -> handleAction(action, onOpenImage, onRef, onOpenThread, onOpenUrl, onOpenPostNo) },
            )
        }

        if (!full.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            PostImage(url = full, thumbUrl = thumb, onOpen = onOpenImage)
        }

        if (parsed.inlineImages.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            InlineImages(urls = parsed.inlineImages, onOpen = onOpenImage)
        }
    }

    HorizontalDivider(
        Modifier.fillMaxWidth(),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/**
 * 正文里可点内容的统一出口。
 *
 * 四类的去向不同，别混：引用开小窗、串链接在应用内跳转、
 * **裸帖号先判定再决定**（串首→进串，回应→开小窗，不存在→提示）、其他链接交给系统浏览器。
 */
private fun handleAction(
    action: LinkAction,
    onOpenImage: (String) -> Unit,
    onRef: (Long) -> Unit,
    onOpenThread: (Long) -> Unit,
    onOpenUrl: (String) -> Unit,
    /** 不传就退回「当引用处理」，行为与改动前一致。 */
    onOpenPostNo: (Long) -> Unit = onRef,
) {
    when (action) {
        is LinkAction.Ref -> onRef(action.postId)
        is LinkAction.OpenThread -> onOpenThread(action.tid)
        is LinkAction.OpenPostNo -> onOpenPostNo(action.no)
        is LinkAction.OpenUrl -> onOpenUrl(action.url)
    }
}

/** 提示帖（全站 Tips），用一块淡色卡片呈现。 */
@Composable
fun TipsCard(
    post: PostDto,
    onRef: (Long) -> Unit,
    onOpenThread: (Long) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appColors = LocalAppColors.current
    val parsed = remember(post.content, appColors.link, appColors.quote) {
        parsePostContent(post.content, linkColor = appColors.link, quoteColor = appColors.quote)
    }
    // 默认展开：Tips 里多为版面规则，折叠起来容易被漏看。
    var expanded by remember { mutableStateOf(true) }

    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { expanded = !expanded }
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Tips",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.weight(1f))
            Icon(
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "收起" else "展开",
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.outline,
            )
        }
        if (expanded) {
            Spacer(Modifier.height(6.dp))
            RichText(
                parsed = parsed,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                onAction = { action -> handleAction(action, { _ -> }, onRef, onOpenThread, onOpenUrl) },
            )
        }
    }
}
