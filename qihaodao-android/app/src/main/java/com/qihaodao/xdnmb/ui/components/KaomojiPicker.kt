package com.qihaodao.xdnmb.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qihaodao.xdnmb.XdApp
import com.qihaodao.xdnmb.data.store.KaomojiAdd
import com.qihaodao.xdnmb.data.store.KaomojiStore
import com.qihaodao.xdnmb.ui.content.IslandText
import com.qihaodao.xdnmb.ui.content.KaomojiCatalog
import com.qihaodao.xdnmb.ui.content.KaomojiItem
import kotlinx.coroutines.launch

/**
 * 颜文字选择面板。
 *
 * ## 1.3.0a：从 ModalBottomSheet 换成固定高度的 Dialog
 *
 * 用户反馈「滑动过快会卡死划不动」。三条原因叠在一起：
 *  1. `ModalBottomSheet` 自己是一个可拖拽容器，它的嵌套滚动会把网格 fling 的尾巴
 *     接管成「拖 sheet」，惯性被中断，手感就是卡住；
 *  2. 网格原先用 `fillMaxHeight(0.7f)`——比例是相对父约束算的，而 sheet 在展开动画
 *     期间父约束在变，fling 过程中网格被反复重新测量，高度跳变；
 *  3. `items` 没有 key，滚动中复用的格子整块重建。
 *
 * ## 1.3.4：手机显示改版
 *
 * 原先 `GridCells.Adaptive(132.dp)` 在 360dp 手机上只排 **2 列**，每条又只用
 * `maxLines = 1` 加省略号硬截，长的一条都看不全，「手机显示太烂」就是这么来的。
 *
 * ## 1.3.4b：修三处真问题
 *
 * 1. **长按不出操作条**：原来靠「在 Surface 上挂一个空的 `detectTapGestures` 吞掉点击」
 *    来避免「点面板内部也关闭」。那个空手势会抢先消费按下事件，而它又是格子的**祖先**
 *    节点，格子里的长按于是时灵时不灵。现在遮罩改成与面板**同级的兄弟节点**：点面板永远
 *    打不到遮罩，不需要任何「吞事件」的技巧；格子自己用 `detectTapGestures` 直接收
 *    轻点与长按，并在长按时给一次触感反馈。
 * 2. **平板上一屏挤十列**：`.fillMaxWidth().widthIn(max = 760.dp)` 这个顺序是错的——
 *    `fillMaxWidth` 先把约束钉成父宽，后面 `widthIn` 就再也收不回来。改成
 *    `widthIn(max).fillMaxWidth()` 之后面板最宽 760dp；格子最小宽度按屏幕分级：
 *    竖屏沿用 96dp（观感已获认可），横屏与平板放到 118dp——760dp 面板正好 6 列，
 *    格子高度一并加到 48dp。
 * 3. **没有导入入口**：头部加了「批量导入」，一行一条粘贴进来即可，重复与超长的自动跳过。
 *
 * ## 1.3.4d：长按操作条搬出面板，撤掉批量导入
 *
 * 用户实测「长按菜单跳不出来、导入表单跳不完全看不到按钮」，并判断是**菜单位置**做错了。
 * 判断是对的：操作条与导入表单都排在网格之后、躺在写死高度的面板底部，内容一高就只有
 * 两种结果——网格被压扁，或者它自己被裁掉。三处改动：
 *  1. 长按操作条改成**独立对话框**（[KaomojiActionsDialog]），高度按内容走，
 *     有平台自己的遮罩、返回键、点外部关闭，不再与网格抢地方；
 *  2. 批量导入整条撤掉（用户要求）：备份导入已经能把自建颜文字带回来，这一入口是重复的；
 *  3. 操作条加「修改 / 添加简称」，只对自建条目生效——内置条目与收藏没有存别名的地方。
 *
 * ## 1.3.4e：面板只留标题与网格
 *
 * 1.3.4d 把长按条搬出去了，但**自建表单仍留在面板底部**，同一类裁切在矮屏 + 键盘下照样发生；
 * 而且用户反馈 1.3.4d 的弹层「很丑」——一排小文字按钮确实零碎。这一版收口：
 *  1. 面板内**只剩标题与网格**，没有任何会随内容长高的子节点。自建、改简称、长按操作
 *     各走一个独立弹层（[PickerCard]），键盘与矮屏都不会再把按钮推出屏幕；
 *  2. 里层弹层统一成「居中卡片 + 上下两块不重叠的遮罩 + 右上关闭」，卡片超高了自己滚；
 *  3. 长按操作从「一排小按钮」改成**竖排菜单行**（图标 + 文字，整行可点），
 *     删除用错误色、第二次点才真正执行。
 */
@Composable
fun KaomojiPicker(
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // 面板是全局唯一的工具，两处调用（发串页、回应面板）都拿同一个容器，
    // 所以这里直接取应用容器，省得为了两个回调把 store 一路传下来。
    val store = remember { XdApp.container().kaomoji }
    val custom by store.customFlow.collectAsStateWithLifecycle(emptyList())
    val favorites by store.favoritesFlow.collectAsStateWithLifecycle(emptySet())
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current

    val mine = remember(custom) { custom.map { store.toItem(it) } }
    // 单字符与装饰件（可拼合）排在最后：它们是「零件」不是成品，不该占前排。
    val symbols = remember { IslandText.SYMBOLS.map { KaomojiItem(it) } }
    val items = remember(mine, favorites, symbols) {
        KaomojiCatalog.ordered(favorites, mine, symbols)
    }

    val config = LocalConfiguration.current
    val landscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    // 「大屏」= 平板，或手机横屏：这两种情况下再按手机的密度排会挤成一团
    val wideScreen = config.screenWidthDp >= 600 || landscape
    val panelMaxWidth = minOf(config.screenWidthDp.dp, 760.dp)
    // 格子最小宽度：竖屏沿用 1.3.4 的 96dp（用户已认可这个观感），大屏放到 118dp。
    // 面板最宽 760dp，118dp 一格正好 6 列——原来面板铺满整屏（1080dp）才会排出十列。
    val cellMinWidth: Dp = if (wideScreen) 118.dp else 96.dp
    val cellHeight: Dp = if (wideScreen) 48.dp else 40.dp

    // 1.3.4e：面板里**只留标题与网格**。自建、改简称、长按操作各走一个独立弹层。
    // 之前几版把它们排在网格之后、仰赖面板的固定高度，结果内容一高就被裁——
    // 用户看到的就是「菜单跳不出来」「表单跳不完全、没有按钮」。现在面板没有任何
    // 会随内容长高的子节点，这一整类问题从结构上消失了。
    var showAdd by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<KaomojiItem?>(null) }
    var actions by remember { mutableStateOf<ActionsState?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = true,
            // 交给 Compose 自己处理系统栏与键盘：默认 true 时窗口由系统裁好，
            // Dialog 内的 `imePadding()` 常取到 0，看起来「加了没用」。
            decorFitsSystemWindows = false,
        ),
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            // 面板高度跟着**可用高度**走，不写死：横屏手机只有 360dp 高，
            // 再算上键盘，固定 620dp 会顶出屏幕。
            val safePanelHeight = minOf(620.dp, maxHeight * 0.92f)
            Column(Modifier.fillMaxSize()) {
                // 遮罩**只占面板上方那一块**，与面板不重叠：点面板内部永远碰不到它。
                Scrim(Modifier.weight(1f), onDismiss)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            // 顺序不能反：宽度的钳制必须在外层，否则会被 fillMaxWidth 钉死成父宽
                            .widthIn(max = panelMaxWidth)
                            .fillMaxWidth()
                            .height(safePanelHeight),
                    ) {
                        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("颜文字", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        // 只写「等操作」：改简称与删除只对自建条目出现，
                                        // 写全会让内置条目看起来少了东西
                                        "点击插入；长按有收藏、复制等操作",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.outline,
                                    )
                                }
                                IconButton(onClick = { showAdd = true }) {
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = "自建颜文字",
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))

                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = cellMinWidth),
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(if (wideScreen) 8.dp else 6.dp),
                            ) {
                                itemsIndexed(
                                    items,
                                    // 归一化后为空的「零件」（全角空格之类）没有身份键，
                                    // 用下标补一个，否则同键会让网格直接崩
                                    key = { index, item -> item.key.ifEmpty { "s$index" } },
                                ) { _, item ->
                                    KaomojiCell(
                                        label = item.display,
                                        favorited = item.key in favorites,
                                        custom = item.isCustom,
                                        height = cellHeight,
                                        wide = wideScreen,
                                        onClick = { onPick(item.text) },
                                        onLongClick = {
                                            actions = ActionsState(item, item.key in favorites)
                                        },
                                        haptic = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        KaomojiAddDialog(onDismiss = { showAdd = false })
    }
    renameTarget?.let { target ->
        KaomojiRenameDialog(item = target, onDismiss = { renameTarget = null })
    }

    // 长按操作：独立窗口，与面板互不挤压
    val current = actions
    if (current != null) {
        KaomojiActionsDialog(
            state = current,
            onToggleFavorite = {
                val key = current.item.key
                val want = !current.favorited
                // 先改界面状态，不等 DataStore 回来，否则手感上是「点了没反应」
                actions = current.copy(favorited = want)
                scope.launch { store.setFavorite(key, want) }
            },
            onCopy = {
                clipboard.setText(AnnotatedString(current.item.text))
                actions = current.copy(copied = true)
            },
            onRename = current.item.customId?.let {
                {
                    actions = null
                    renameTarget = current.item
                }
            },
            onDelete = current.item.customId?.let { id ->
                {
                    if (current.confirmDelete) {
                        scope.launch { store.remove(id) }
                        actions = null
                    } else {
                        // 自建的删了就找不回来（只能重新输入），先问一次
                        actions = current.copy(confirmDelete = true)
                    }
                }
            },
            onClose = { actions = null },
        )
    }
}

/**
 * 一块遮罩。
 *
 * 只当**兄弟节点**用，绝不当父容器：父容器挂空手势会抢走子节点的按下事件
 * （1.3.4 的长按失灵就是这么来的），这里改成上下两块遮罩夹住卡片，两者几何上不重叠，
 * 卡片内部就不需要任何「吞点击」的技巧。
 */
@Composable
private fun Scrim(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            // 与 Material 弹层一致的较轻遮罩：能分清面板内外即可，不要把背景压成一片黑。
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
            .pointerInput(Unit) { detectTapGestures(onTap = { onClick() }) },
    )
}

/**
 * 里层弹层的公共外壳：居中卡片 + 上下两块不重叠的遮罩。
 *
 * 卡片高度按可用高度收（八成），内容超出时卡片自己滚动，因此键盘弹出、
 * 横屏矮屏都不会把按钮推出屏幕。
 */
@Composable
private fun PickerCard(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
            val cardMaxHeight = maxHeight * 0.82f
            Column(Modifier.fillMaxSize()) {
                Scrim(Modifier.weight(1f), onDismiss)
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                        modifier = Modifier
                            .widthIn(max = 460.dp)
                            .fillMaxWidth()
                            .heightIn(max = cardMaxHeight),
                    ) {
                        Column(
                            Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 16.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(title, style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.weight(1f))
                                IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "关闭",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            content()
                        }
                    }
                }
                Scrim(Modifier.weight(1f), onDismiss)
            }
        }
    }
}

/**
 * 长按操作层。
 *
 * 从「面板底部的一条横带」改成独立卡片（见 [PickerCard]）：一排小文字按钮在手机上
 * 容易显得零碎，这里改成**竖排菜单行**——一行一项、图标对齐、按下去的命中区域是整行。
 */
@Composable
private fun KaomojiActionsDialog(
    state: ActionsState,
    onToggleFavorite: () -> Unit,
    onCopy: () -> Unit,
    onRename: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onClose: () -> Unit,
) {
    PickerCard(title = "颜文字", onDismiss = onClose) {
        // 预览放在浅底圆角块里，和下面的菜单行区分开
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = state.item.text,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 72.dp)
                    .verticalScroll(rememberScrollState()),
            )
        }
        Spacer(Modifier.height(8.dp))

        // 全角空格这类「零件」没有可用的身份键，收藏了也对不上，干脆不给入口
        if (state.item.key.isNotBlank()) {
            ActionRow(
                icon = if (state.favorited) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                label = if (state.favorited) "取消收藏" else "收藏",
                onClick = onToggleFavorite,
            )
        }
        ActionRow(
            icon = Icons.Rounded.ContentCopy,
            label = if (state.copied) "已复制" else "复制",
            onClick = onCopy,
        )
        if (onRename != null) {
            ActionRow(
                icon = Icons.Rounded.Edit,
                label = if (state.item.label.isNullOrBlank()) "添加简称" else "修改简称",
                onClick = onRename,
            )
        }
        if (onDelete != null) {
            ActionRow(
                icon = Icons.Rounded.Delete,
                label = if (state.confirmDelete) "再点一次确认删除" else "删除",
                danger = true,
                onClick = onDelete,
            )
        }
    }
}

/** 菜单行：整行可点，图标与文字同一基色。 */
@Composable
private fun ActionRow(
    icon: ImageVector,
    label: String,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (danger) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = tint)
    }
}

/** 自建颜文字。独立弹层，键盘由 [PickerCard] 的 `imePadding()` 让位。 */
@Composable
private fun KaomojiAddDialog(onDismiss: () -> Unit) {
    val store = remember { XdApp.container().kaomoji }
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    PickerCard(title = "自建颜文字", onDismiss = onDismiss) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(KaomojiStore.MAX_TEXT); error = null },
            label = { Text("内容", style = MaterialTheme.typography.labelSmall) },
            textStyle = MaterialTheme.typography.bodyMedium,
            // 多行 ASCII 画要能整幅看见：原为 2~4 行，1.3.4f 放到 6 行，超出由弹层自己滚
            minLines = 2,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "开头的空格与换行会原样保留，多行画可以整段粘贴",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(KaomojiStore.MAX_NAME); error = null },
            label = { Text("简称（可留空）", style = MaterialTheme.typography.labelSmall) },
            textStyle = MaterialTheme.typography.bodyMedium,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val message = error
        if (message != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                message,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("取消") }
            TextButton(
                onClick = {
                    scope.launch {
                        when (store.add(text, name)) {
                            KaomojiAdd.OK -> onDismiss()
                            KaomojiAdd.BLANK -> error = "内容不能为空"
                            KaomojiAdd.DUPLICATE -> error = "已有相同的颜文字"
                            KaomojiAdd.TOO_MANY ->
                                error = "最多 ${KaomojiStore.MAX_CUSTOM} 条，请先删除一些"
                            KaomojiAdd.TOO_LONG ->
                                error = "内容最多 ${KaomojiStore.MAX_TEXT} 个字符"
                        }
                    }
                },
                enabled = text.isNotBlank(),
            ) {
                Text("保存")
            }
        }
    }
}

/** 改自建条目的简称。内容只读——改内容等于换了一条，应当删掉重建。 */
@Composable
private fun KaomojiRenameDialog(item: KaomojiItem, onDismiss: () -> Unit) {
    val id = item.customId ?: return
    val store = remember { XdApp.container().kaomoji }
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(item.label.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    PickerCard(
        title = if (name.isBlank()) "添加简称" else "修改简称",
        onDismiss = onDismiss,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = item.text,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 52.dp)
                    .verticalScroll(rememberScrollState()),
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(KaomojiStore.MAX_NAME); error = null },
            label = { Text("简称（留空则显示原文）", style = MaterialTheme.typography.labelSmall) },
            textStyle = MaterialTheme.typography.bodyMedium,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val message = error
        if (message != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                message,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("取消") }
            TextButton(
                onClick = {
                    scope.launch {
                        if (store.updateName(id, name)) {
                            onDismiss()
                        } else {
                            error = "这一条已经不在了，请重新打开面板"
                        }
                    }
                },
            ) {
                Text("保存")
            }
        }
    }
}

/**
 * 长按某一条之后的即时状态。
 *
 * [favorited] 与 [copied] 都是界面自己的状态：点了马上变，不等 DataStore 回来，
 * 否则手感上是「点了没反应」。[confirmDelete] 让删除点两次——自建的删了就找不回来。
 */
private data class ActionsState(
    val item: KaomojiItem,
    val favorited: Boolean,
    val copied: Boolean = false,
    val confirmDelete: Boolean = false,
)

/**
 * 一个格子。
 *
 * [favorited] 只画一个小星标：收藏的已经在最前面了，不加标记用户分不清
 * 「这条是收藏的」还是「这条恰好排在前面」。
 *
 * 手势在 1.3.4d 改回 `combinedClickable`：1.3.4b 用的 `detectTapGestures` 在用户机器上
 * 始终弹不出操作条（两次都没修对），而 `combinedClickable` 是 Material 组件自己在网格里
 * 用的那条路，长按判定与可访问性都由框架负责，还自带水波反馈。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KaomojiCell(
    label: String,
    favorited: Boolean,
    custom: Boolean,
    height: Dp,
    wide: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    haptic: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (custom) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            )
            .combinedClickable(
                onClick = { onClick() },
                onClickLabel = "插入",
                onLongClickLabel = "更多操作",
                onLongClick = {
                    haptic()
                    onLongClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            // 清单里有全角空格这类看不见的排版件，格子里给它一个可见记号
            text = label.ifBlank { "␣" },
            style = MaterialTheme.typography.bodyMedium,
            // 长条目缩一档字号：颜文字多是半角字符，同样宽度的格子里
            // 12sp 只放得下十来个，10sp 能多放三四个。仍放不下时以省略号收尾，
            // 不用硬裁——硬裁会切在字符中间，看起来像乱码。
            fontSize = when {
                label.length > 12 -> if (wide) 11.sp else 10.sp
                wide -> 13.sp
                else -> 12.sp
            },
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        if (favorited) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(9.dp),
            )
        }
    }
}
