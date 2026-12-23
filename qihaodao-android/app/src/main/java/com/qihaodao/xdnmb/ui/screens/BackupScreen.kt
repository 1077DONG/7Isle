package com.qihaodao.xdnmb.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.data.store.BackupStore
import com.qihaodao.xdnmb.ui.common.AppCard
import com.qihaodao.xdnmb.ui.common.SectionHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 本地使用信息的导入 / 导出（1.2.2a · 批次 10）。
 *
 * 换机与多设备使用时，最要紧的是饼干、订阅与浏览记录；这个页面把「一次导出、一次导入」
 * 这两步集中起来，导入一律**融合**而不是取代。
 *
 * 导出文件里含饼干（等同于账号凭据），所以导出前有二次确认，页面顶部也常驻一条警示。
 */
@Composable
fun BackupScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
    /** 导入成功后通知外壳刷新（订阅列表要按可能变更的订阅 ID 重新拉取）。 */
    onImported: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val backup = container.backup

    var busy by remember { mutableStateOf(false) }
    /** 遮罩上显示当前在做什么（1.2.2b）：大文件读入与合并要几秒，得让用户知道在动 */
    var busyText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmExport by remember { mutableStateOf(false) }

    /** 已读入、待确认的备份文本；不为空就显示预览与确认按钮。 */
    var pendingText by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<BackupStore.Preview?>(null) }
    /** 默认一并导入偏好设置（用户明确要求「设置」也在备份范围内）。 */
    var applySettings by remember { mutableStateOf(true) }
    var result by remember { mutableStateOf<BackupStore.Result?>(null) }
    /**
     * 本次导出要带走哪些内容（1.3.1d）。
     *
     * 默认只勾「饼干 / 我的发言 / 订阅」：换机第一诉求是接着用，这三样丢不得；
     * 其余是本机的阅读痕迹，默认不带出去，文件更小、泄露面也更小。
     */
    var exportGroups by remember {
        mutableStateOf(
            BackupStore.ExportGroup.values().filter { it.defaultChecked }.toSet()
        )
    }

    // ---------------------------------------------------------------- 导出

    /**
     * 体积过大时先问一句（1.3.1f）。
     *
     * 这是「分卷」的轻量替代：日常几百 KB 到一两 MB，一个文件最省事；
     * 但发言与历史都取消上限以后，极端情况（几千条长发言）能到十几 MB，
     * 有些网盘、聊天工具会传不出去。与其切成一堆文件、导入时还要凑齐，
     * 不如在写盘前提醒一次，并给「只带必要项」这条一键精简的路。
     */
    var pendingLarge by remember { mutableStateOf<PendingExport?>(null) }

    /**
     * 已经整理好、只等用户选定保存位置的备份文本。
     *
     * 顺序刻意是「先整理、再选位置」：系统的「新建文件」对话框一旦确认就会**当场建出空文件**，
     * 若把体积询问放在它之后，用户取消时磁盘上会留一个 0 字节的 .json。
     */
    var preparedText by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val text = preparedText
        preparedText = null
        val target = uri
        if (target == null || text == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            busyText = "正在写入文件…"
            val outcome = runCatching { withContext(Dispatchers.IO) { writeText(context, target, text) } }
            busy = false
            outcome.fold(
                onSuccess = { onToast("已导出到所选位置") },
                onFailure = { error = "导出失败：${it.message ?: "无法写入所选位置"}" },
            )
        }
    }

    /**
     * 整理文本 → 量体积 → 直接选位置，或先问一句。
     *
     * [askWhenLarge] 只在「只带必要项」那条路里关掉：精简后仍然超出，再问一次毫无意义。
     */
    fun startExport(groups: Set<BackupStore.ExportGroup>, askWhenLarge: Boolean = true) {
        scope.launch {
            busy = true
            busyText = "正在整理本地记录…"
            val text = withContext(Dispatchers.Default) { backup.export(groups) }
            // 中文一个字三字节，用字符数会低估，所以量真实的字节数
            val bytes = withContext(Dispatchers.Default) { text.toByteArray().size }
            busy = false
            if (askWhenLarge && bytes > LARGE_EXPORT_BYTES) {
                pendingLarge = PendingExport(text, bytes)
            } else {
                preparedText = text
                exportLauncher.launch(BackupStore.suggestFileName())
            }
        }
    }

    // ---------------------------------------------------------------- 导入

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val target = uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            busyText = "正在读取文件…"
            error = null
            result = null
            try {
                val text = withContext(Dispatchers.IO) { readText(context, target) }
                busyText = "正在核对可导入的内容…"
                // 解析 + 逐项比对，同样移出主线程
                preview = withContext(Dispatchers.Default) { backup.preview(text) }
                pendingText = text
            } catch (t: Throwable) {
                error = t.message ?: "读取失败，请确认所选文件是本应用导出的备份"
            } finally {
                busy = false
            }
        }
    }

    Box(modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {

        SectionHeader("数据备份与迁移")
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "把本机的使用记录打成一份文件，便于换机或在多台设备之间同步。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "可选范围：饼干、我的发言、订阅关系与订阅 ID、浏览历史、收藏与屏蔽名单、" +
                        "阅读位置、已读快照、订阅分类，以及自建颜文字与颜文字收藏。" +
                        "默认带走饼干、我的发言与订阅，其余按需勾选。\n" +
                        "颜文字一项自 1.3.4 起提供：更早版本的备份文件里没有这两项，勾选也不会导入。\n" +
                        "不包含：任何服务端内容，以及订阅列表的本地缓存（下次打开订阅页自动重建）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SectionHeader("安全提示")
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "导出的文件包含饼干，等同于账号凭据。",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "任何取得该文件的人都可以以您的身份发言。请仅保存在可信位置，" +
                        "不要通过公开渠道传输；文件用完后建议及时删除。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SectionHeader("导出")
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "勾选要带走的内容，然后导出一个 JSON 文件（文件名会自动带上日期与时间）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))

                BackupStore.ExportGroup.values().forEach { group ->
                    val checked = group in exportGroups
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                exportGroups = if (checked) exportGroups - group else exportGroups + group
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { on ->
                                exportGroups = if (on) exportGroups + group else exportGroups - group
                            },
                        )
                        Column(Modifier.weight(1f).padding(end = 6.dp)) {
                            Text(group.label, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                group.detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        exportGroups = BackupStore.ExportGroup.values().toSet()
                    }) { Text("全选") }
                    TextButton(onClick = { exportGroups = emptySet() }) { Text("全不选") }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "偏好设置始终附带",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }

                Spacer(Modifier.height(10.dp))
                Button(
                    // 一项都不勾就没有导出的意义，直接禁掉，免得得到一个只有设置的怪文件
                    enabled = !busy && exportGroups.isNotEmpty(),
                    onClick = { confirmExport = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("导出到文件…")
                }
            }
        }

        SectionHeader("导入")
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "选择之前导出的文件。导入是融合，不会清空本机现有记录；" +
                        "动手之前会自动把本机现状存一份快照。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    enabled = !busy,
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("选择备份文件…") }
            }
        }

        error?.let {
            Spacer(Modifier.height(12.dp))
            AppCard(Modifier.fillMaxWidth()) {
                Text(
                    it,
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        preview?.let { p ->
            Spacer(Modifier.height(16.dp))
            SectionHeader("导入预览")
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "备份时间：${formatTime(p.exportedAt)}" +
                            if (p.appVersion.isBlank()) "" else "（版本 ${p.appVersion}）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    Spacer(Modifier.height(10.dp))
                    PreviewRow("饼干", p.cookies)
                    if (p.cookiesExisting > 0) {
                        Text(
                            "其中 ${p.cookiesExisting} 块与本机是同一块饼干，不会重复添加。" +
                                "同名说明：判定依据是饼干内容本身，不是本机编号。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    PreviewRow("订阅", p.subscriptions)
                    PreviewRow("浏览历史", p.visited)
                    PreviewRow("我的发言", p.myPosts)
                    PreviewRow("收藏版块", p.favoriteBoards)
                    PreviewRow("屏蔽的串", p.blockedThreads)
                    PreviewRow("屏蔽的版块", p.blockedBoards)
                    PreviewRow("屏蔽的饼干", p.blockedCookies)
                    PreviewRow("阅读位置", p.readPositions)
                    PreviewRow("已读快照", p.feedSeen)
                    PreviewRow("颜文字", p.kaomoji)
                    PreviewRow("颜文字收藏", p.kaomojiFavorites)

                    if (p.feedIdDiffers) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "备份里的订阅 ID 与本机不同，导入时不会替换本机的订阅 ID。" +
                                "若要改用备份里的那一份，请在导入后到「设置」中手动填入。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("一并导入偏好设置", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "主题、字号、图片策略、默认名字与邮箱等；不勾选则保留本机当前设置。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = applySettings, onCheckedChange = { applySettings = it })
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !busy,
                            onClick = {
                                val text = pendingText ?: return@Button
                                scope.launch {
                                    busy = true
                                    busyText = "正在合并记录…"
                                    error = null
                                    val outcome = runCatching {
                                        withContext(Dispatchers.Default) {
                                            backup.merge(text, applySettings)
                                        }
                                    }
                                    busy = false
                                    outcome.fold(
                                        onSuccess = {
                                            result = it
                                            preview = null
                                            pendingText = null
                                            onImported()
                                            onToast("导入完成")
                                        },
                                        onFailure = { error = "导入失败：${it.message ?: "未知原因"}" },
                                    )
                                }
                            },
                        ) {
                            if (busy) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                            }
                            Text("确认导入")
                        }
                        TextButton(onClick = {
                            preview = null
                            pendingText = null
                        }) { Text("取消") }
                    }
                }
            }
        }

        result?.let { r ->
            Spacer(Modifier.height(16.dp))
            SectionHeader("导入结果")
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    PreviewRow("新增饼干", r.cookiesAdded)
                    if (r.cookiesMerged > 0) PreviewRow("已存在、已合并的饼干", r.cookiesMerged)
                    PreviewRow("新增订阅", r.subscriptionsAdded)
                    PreviewRow("新增浏览历史", r.visitedAdded)
                    PreviewRow("新增我的发言", r.myPostsAdded)
                    PreviewRow("新增收藏版块", r.favoriteBoardsAdded)
                    PreviewRow("新增屏蔽的串", r.blockedThreadsAdded)
                    PreviewRow("新增屏蔽的版块", r.blockedBoardsAdded)
                    PreviewRow("新增屏蔽的饼干", r.blockedCookiesAdded)
                    PreviewRow("更新的阅读位置", r.readPositionsUpdated)
                    PreviewRow("更新的已读快照", r.feedSeenUpdated)
                    if (r.settingsApplied) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "偏好设置已按备份写入。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    r.snapshotPath?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "导入前的本机快照已存于应用私有目录，如需回退可联系开发者。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                    r.notices.forEach { notice ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            notice,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { result = null }) { Text("知道了") }
                }
            }
        }

        val currentPreview = preview
        if (currentPreview != null && currentPreview.unknownKeys.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                "备份里有 ${currentPreview.unknownKeys.size} 项本版本不认识的记录，已跳过：" +
                    currentPreview.unknownKeys.joinToString("、"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }

        Spacer(Modifier.height(24.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onBack) { Text("返回设置") }
        Spacer(Modifier.height(24.dp))
    }

        // 遮罩盖住整页并吞掉点击，避免「转圈时又点了一次导入」这种重入。
        if (busy) BusyOverlay(busyText)
    }

    // 体积超过单文件建议值：问一句再写（1.3.1f）
    pendingLarge?.let { pending ->
        val mb = pending.bytes / 1024.0 / 1024.0
        AlertDialog(
            onDismissRequest = { pendingLarge = null },
            title = { Text("这份备份比较大") },
            text = {
                Column {
                    Text(
                        // 固定用 US 区域格式化：某些区域会把小数点写成逗号
                        String.format(
                            Locale.US,
                            "约 %.1f MB。日常备份一般在 1 MB 上下，这么大通常是「我的发言」或浏览历史条数很多。",
                            mb,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "它仍然是一个文件、可以正常导入，只是部分网盘或聊天工具可能传不出去。" +
                            "若只是换机，可以选择「只带必要项」——通常是现在的几十分之一。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingLarge = null
                    preparedText = pending.text
                    exportLauncher.launch(BackupStore.suggestFileName())
                }) { Text("仍然导出") }
            },
            dismissButton = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        pendingLarge = null
                        // 精简后若仍超出也不再多问（askWhenLarge = false）：问一次已经足够
                        startExport(
                            BackupStore.ExportGroup.values()
                                .filter { it.defaultChecked }
                                .toSet(),
                            askWhenLarge = false,
                        )
                    }) { Text("只带必要项") }
                    TextButton(onClick = { pendingLarge = null }) { Text("取消") }
                }
            },
        )
    }

    if (confirmExport) {
        val withCookies = BackupStore.ExportGroup.COOKIES in exportGroups
        AlertDialog(
            onDismissRequest = { confirmExport = false },
            title = { Text("确认导出") },
            text = {
                Column {
                    Text(
                        "将导出 ${exportGroups.size} 项：" +
                            BackupStore.ExportGroup.values()
                                .filter { it in exportGroups }
                                .joinToString("、") { it.label } + "。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (withCookies) {
                            "其中包含饼干，等同于账号凭据。请确认您将把它保存在可信位置，" +
                                "并知晓一旦泄露，他人可以以您的身份发言。"
                        } else {
                            "本次未包含饼干，文件里只有使用记录本身；即便如此，浏览历史与发言记录" +
                                "仍是您的私人内容，请妥善保存。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (withCookies) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmExport = false
                    startExport(exportGroups)
                }) { Text("继续导出") }
            },
            dismissButton = {
                TextButton(onClick = { confirmExport = false }) { Text("取消") }
            },
        )
    }
}

/**
 * 导入 / 导出期间的遮罩（1.2.2b）。
 *
 * 为什么要有它：条数多的时候（历史 999 条、发言不设上限）读文件与合并要好几秒，
 * 原先只有按钮里一个 16dp 的小圈，而且页面上其他按钮仍然可点——用户很容易
 * 以为没反应，再点一次，于是两个导入并在一起跑。
 *
 * 遮罩会吞掉点击；[text] 说明当前阶段，用户知道是在动而不是卡死。
 */
@Composable
private fun BusyOverlay(text: String) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
            ) { /* 故意吞掉点击 */ },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 3.dp)
            Spacer(Modifier.height(10.dp))
            Text(
                text.ifBlank { "正在处理…" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PreviewRow(label: String, count: Int) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.weight(1f))
        Text(
            if (count > 0) "$count 项" else "无",
            style = MaterialTheme.typography.labelSmall,
            color = if (count > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        )
    }
}

private fun formatTime(millis: Long): String =
    if (millis <= 0) "未知" else SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(millis))

/**
 * 单文件备份的建议上限（1.3.1f）。
 *
 * 8 MB 的由来：本例的日常备份（几百条发言 + 全部历史 + 全部阅读位置）约 1–2 MB；
 * 8 MB 相当于几千条长发言，已经超出「一次换机」的实际需要。
 * 超过它不拒绝导出，只是先问一句，并给「只带必要项」的出口。
 */
private const val LARGE_EXPORT_BYTES = 8 * 1024 * 1024

/** 体积超标的待写备份：先把文本留在内存里，等用户决定怎么写。 */
private data class PendingExport(
    val text: String,
    val bytes: Int,
)

private fun readText(context: Context, uri: Uri): String =
    context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        ?: throw IllegalStateException("无法读取所选文件")

private fun writeText(context: Context, uri: Uri, text: String) {
    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        ?: throw IllegalStateException("无法写入所选位置")
}
