package com.qihaodao.xdnmb.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import coil.imageLoader
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qihaodao.xdnmb.AppContainer
import com.qihaodao.xdnmb.BuildConfig
import com.qihaodao.xdnmb.data.net.NmbException
import com.qihaodao.xdnmb.data.store.ContentWidth
import com.qihaodao.xdnmb.data.store.ThemeMode
import com.qihaodao.xdnmb.data.store.ThemePalette
import com.qihaodao.xdnmb.ui.LibraryTab
import com.qihaodao.xdnmb.ui.Route
import com.qihaodao.xdnmb.ui.common.AppCard
import com.qihaodao.xdnmb.ui.common.LocalAppDarkTheme
import com.qihaodao.xdnmb.ui.common.SectionHeader
import com.qihaodao.xdnmb.ui.common.saveTextToDownloads
import com.qihaodao.xdnmb.ui.theme.M3Role
import com.qihaodao.xdnmb.ui.theme.paletteTokens
import kotlinx.coroutines.launch

/**
 * 设置页。
 *
 * [OptIn] 是给「清理图片缓存」用的：Coil 把 `DiskCache.size` 与 `clear()`
 * 标成了实验 API（它们会阻塞调用线程，必须在协程里调）。这里的调用点就在
 * `scope.launch` 里，语义与它的要求一致。
 */
@OptIn(coil.annotation.ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onNavigate: (Route) -> Unit,
    onOpenLibrary: (LibraryTab) -> Unit,
    onToast: (String) -> Unit,
    checkingUpdate: Boolean = false,
    onCheckUpdate: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val settings = container.settings

    val themeMode by settings.themeModeFlow.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
    // 五套配色（#3）：与深浅模式独立；缺失 / 非法值由设置层回落海青。
    val themePalette by settings.themePaletteFlow.collectAsStateWithLifecycle(ThemePalette.DEFAULT)
    val fontScale by settings.fontScaleFlow.collectAsStateWithLifecycle(1f)
    val lineSpacing by settings.lineSpacingFlow.collectAsStateWithLifecycle(1f)
    val bodyWeight by settings.bodyWeightFlow.collectAsStateWithLifecycle(400)
    val autoFeedAll by settings.autoFeedAllFlow.collectAsStateWithLifecycle(true)
    val contentWidth by settings.contentWidthFlow.collectAsStateWithLifecycle(ContentWidth.STANDARD)
    val imageMode by settings.imageModeFlow.collectAsStateWithLifecycle(1)
    val wifiOnly by settings.imagesWifiOnlyFlow.collectAsStateWithLifecycle(true)
    val defaultName by settings.defaultNameFlow.collectAsStateWithLifecycle("")
    val defaultEmail by settings.defaultEmailFlow.collectAsStateWithLifecycle("")
    val watermark by settings.watermarkFlow.collectAsStateWithLifecycle(false)
    val chooseCookieBeforeSend by settings.chooseCookieBeforeSendFlow.collectAsStateWithLifecycle(false)
    // 功能提示总开关（#10）：默认开启；关掉后内容流里不再出现任何上下文提示。
    val guideHintsEnabled by settings.guideHintsEnabledFlow.collectAsStateWithLifecycle(true)
    val cdn by settings.cdnFlow.collectAsStateWithLifecycle("")

    val cookies = container.cookies.cookiesFlow.collectAsStateWithLifecycle(emptyList())
    val activeCookieId = container.cookies.activeReadIdFlow.collectAsStateWithLifecycle(null)
    val activeCookieName = remember(cookies.value, activeCookieId.value) {
        cookies.value.firstOrNull { it.id == activeCookieId.value }?.name
    }

    var testing by remember { mutableStateOf(false) }
    var nameDraft by remember(defaultName) { mutableStateOf(defaultName) }
    var emailDraft by remember(defaultEmail) { mutableStateOf(defaultEmail) }
    var feedId by remember { mutableStateOf("") }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    LaunchedEffect(Unit) { feedId = container.settings.feedUuid() }

    // 上次运行的异常记录（1.3.0a）。只在本机有记录时出现，不主动提示。
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    var crashText by remember { mutableStateOf<String?>(null) }
    var hasCrash by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        hasCrash = com.qihaodao.xdnmb.data.store.CrashLog.latest(appContext) != null
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {

        // ------------------------------------------------------- 身份
        SectionHeader("当前身份")
        AppCard(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().clickable { onNavigate(Route.Cookies) }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = activeCookieName?.let { "发帖饼干：$it" } ?: "还没有可用的饼干",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                text = if (activeCookieName != null) "管理已保存的饼干（最多 5 块，可区分浏览与发言身份）"
                else "仅浏览时无需配置；发言前须先获取饼干",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
            }
        }

        // ------------------------------------------------------- 外观
        SectionHeader("外观")
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                // 深浅模式与下面的配色是两个独立选项：一个管明暗，一个管色系。
                Text("深浅模式", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = themeMode == mode,
                            onClick = { scope.launch { settings.setThemeMode(mode) } },
                            shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                        ) {
                            Text(
                                when (mode) {
                                    ThemeMode.SYSTEM -> "跟随系统"
                                    ThemeMode.LIGHT -> "浅色"
                                    ThemeMode.DARK -> "深色"
                                },
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                // 配色（#3）：五套显示名固定为 海青（默认）/ 晴沙 / 松烟 / 夜航 / 暮紫。
                // 用竖排单选行而不是五段按钮：窄屏 320dp + 160% 字号时也能完整显示、不挤成竖排字。
                Text("配色", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(3.dp))
                Text(
                    "与上方深浅模式相互独立；默认海青。切换后立即生效。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Column(Modifier.fillMaxWidth().selectableGroup()) {
                    ThemePalette.entries.forEach { palette ->
                        ThemePaletteRow(
                            palette = palette,
                            selected = themePalette == palette,
                            onClick = { scope.launch { settings.setThemePalette(palette) } },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("字号", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "%.0f%%".format(fontScale * 100),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = fontScale,
                    onValueChange = { scope.launch { settings.setFontScale(it) } },
                    valueRange = 0.85f..1.6f,
                    steps = 14,
                )
                Spacer(Modifier.height(16.dp))
                // 行间距（1.3.8）：只作用于正文。大段文字看着花时可以放宽，紧凑阅读时收回。
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("行间距", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "%.0f%%".format(lineSpacing * 100),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = lineSpacing,
                    onValueChange = { scope.launch { settings.setLineSpacing(it) } },
                    valueRange = 0.9f..1.5f,
                    steps = 11,
                )
                Spacer(Modifier.height(16.dp))
                // 正文字重（1.3.11）：只影响正文，标题与标签不变
                Text("正文字重", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(400, 500, 600).forEachIndexed { index, w ->
                        SegmentedButton(
                            selected = bodyWeight == w,
                            onClick = { scope.launch { settings.setBodyWeight(w) } },
                            shape = SegmentedButtonDefaults.itemShape(index, 3),
                        ) {
                            Text(if (w == 400) "常规" else if (w == 500) "中黑" else "偏粗")
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("宽屏内容宽度", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(3.dp))
                Text(
                    "平板横屏时列表与设置页的宽度。「标准」约一行四十余字；「全宽」沿用旧观感。" +
                        "手机竖屏不受此项影响。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ContentWidth.entries.forEachIndexed { index, width ->
                        SegmentedButton(
                            selected = contentWidth == width,
                            onClick = { scope.launch { settings.setContentWidth(width) } },
                            shape = SegmentedButtonDefaults.itemShape(index, ContentWidth.entries.size),
                        ) {
                            Text(
                                when (width) {
                                    ContentWidth.STANDARD -> "标准"
                                    ContentWidth.WIDE -> "宽松"
                                    ContentWidth.FULL -> "全宽"
                                },
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }

        // ------------------------------------------------------- 图片
        SectionHeader("图片")
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text("图片加载", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(3.dp))
                Text(
                    "「不加载」最省流量；「缩略图」为默认，足以看清内容；「全图」将拉取原图，将消耗较多流量。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("不加载" to 0, "缩略图" to 1, "全图" to 2).forEach { (label, value) ->
                        FilterChip(
                            selected = imageMode == value,
                            onClick = { scope.launch { settings.setImageMode(value) } },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                SwitchRow(
                    title = "仅 Wi-Fi 下加载图片",
                    subtitle = "移动网络下不自动加载配图",
                    checked = wifiOnly,
                    onChange = { scope.launch { settings.setImagesWifiOnly(it) } },
                )
                // 换订阅 ID 后的自动全量加载（1.3.9）：只在换 ID 那一次触发，默认开
                SwitchRow(
                    title = "换订阅 ID 后自动加载全部订阅",
                    subtitle = "只触发一次：逐页慢慢拉，随时可停；不提供常驻按钮",
                    checked = autoFeedAll,
                    onChange = { scope.launch { settings.setAutoFeedAll(it) } },
                )
            }
        }

        // ------------------------------------------------------- 发帖默认值
        SectionHeader("发帖默认值")
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text("默认名字") },
                    placeholder = { Text("无名氏") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = emailDraft,
                    onValueChange = { emailDraft = it },
                    label = { Text("默认邮箱（选填）") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = {
                    scope.launch {
                        settings.setDefaultName(nameDraft)
                        settings.setDefaultEmail(emailDraft)
                        onToast("已保存")
                    }
                }) { Text("保存默认值") }
                Spacer(Modifier.height(4.dp))
                SwitchRow(
                    title = "上传图片时添加水印",
                    subtitle = "上传的图片会加上站内标记再发出",
                    checked = watermark,
                    onChange = { scope.launch { settings.setWatermark(it) } },
                )
                SwitchRow(
                    title = "发送前选择饼干",
                    subtitle = "保存了多块饼干时，每次发送前先确认用哪块；只有一块时不询问",
                    checked = chooseCookieBeforeSend,
                    onChange = { scope.launch { settings.setChooseCookieBeforeSend(it) } },
                )
            }
        }

        // ------------------------------------------------------- 网络
        SectionHeader("连接")
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "通常无需调整。若持续无法连接，可点击下方按钮测试并切换线路。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                InfoRow("当前线路", container.api.currentBase)
                Spacer(Modifier.height(6.dp))
                InfoRow("图片服务器", cdn.ifBlank { "默认线路" })
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        enabled = !testing,
                        onClick = {
                            testing = true
                            scope.launch {
                                val result = runCatching { container.api.probe("https://www.nmbxd1.com/") }
                                container.cdnBase = container.api.getPreferredCdn()
                                container.settings.setCdn(container.cdnBase.orEmpty())
                                onToast(
                                    result.fold(
                                        { "连接正常" },
                                        { (it as? NmbException)?.userMessage ?: "连接失败，请稍后重试" },
                                    )
                                )
                                testing = false
                            }
                        },
                    ) { Text(if (testing) "测试中…" else "测试连接") }
                }
            }
        }

        // ------------------------------------------------------- 引导与提示（#10）
        SectionHeader("引导与提示")
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                SwitchRow(
                    title = "显示功能提示",
                    subtitle = "第一次遇到新功能时，在内容流里显示一条简短提示，每条只出现一次；" +
                        "关闭后不再出现，使用说明仍可随时查看",
                    checked = guideHintsEnabled,
                    onChange = { scope.launch { settings.setGuideHintsEnabled(it) } },
                )
            }
        }

        // ------------------------------------------------------- 记录与说明
        SectionHeader("记录与说明")
        AppCard(Modifier.fillMaxWidth()) {
            Column {
                LinkRow("浏览历史") { onOpenLibrary(LibraryTab.History) }
                LinkRow("我的发言") { onOpenLibrary(LibraryTab.Posts) }
                LinkRow("饼干管理") { onNavigate(Route.Cookies) }
                LinkRow("数据备份与迁移") { onNavigate(Route.Backup) }
                // 图片磁盘缓存有 200 MB 上限（1.3.1a），但上限只决定「满了淘汰谁」，
                // 不会自己变小；给一个手动入口，用户想立刻腾空间时不必等它淘汰。
                LinkRow("清理图片缓存") {
                    scope.launch {
                        val loader = appContext.imageLoader
                        val freed = runCatching {
                            val before = loader.diskCache?.size ?: 0L
                            loader.diskCache?.clear()
                            loader.memoryCache?.clear()
                            before
                        }
                        freed.onSuccess { bytes ->
                            onToast(
                                if (bytes <= 0) "图片缓存已是空的"
                                else "已清理，释放约 ${bytes / (1024 * 1024)} MB"
                            )
                        }.onFailure { onToast("清理失败，请稍后再试") }
                    }
                }
                LinkRow("使用说明") { onNavigate(Route.Usage) }
                LinkRow("服务条款与隐私") { onNavigate(Route.Agreements) }
                if (hasCrash) {
                    LinkRow("异常记录") {
                        crashText = com.qihaodao.xdnmb.data.store.CrashLog.latest(appContext)
                    }
                }
            }
        }

        crashText?.let { body ->
            val crashStore = com.qihaodao.xdnmb.data.store.CrashLog
            val crashCount = crashStore.count(appContext)
            AlertDialog(
                onDismissRequest = { crashText = null },
                title = { Text("异常记录") },
                text = {
                    Column {
                        Text(
                            body,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .heightIn(max = 300.dp)
                                .verticalScroll(rememberScrollState()),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "本机共保留 $crashCount 份记录。导出会全部写进一个 txt，" +
                                "可直接发到反馈渠道，不含任何账号信息。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        TextButton(onClick = {
                            crashStore.clear(appContext)
                            hasCrash = false
                            crashText = null
                            onToast("已清除异常记录")
                        }) { Text("清除全部") }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        scope.launch {
                            val text = crashStore.all(appContext)
                            if (text.isNullOrBlank()) {
                                onToast("没有可导出的记录")
                                return@launch
                            }
                            val fileName = "qihaodao-crash-${BuildConfig.VERSION_NAME}.txt"
                            val where = saveTextToDownloads(appContext, fileName, text)
                            onToast(
                                if (where != null) "已导出到「$where」"
                                else "导出失败，请改用复制"
                            )
                        }
                    }) { Text("导出") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(body))
                        onToast("已复制异常记录")
                    }) { Text("复制") }
                },
            )
        }

        Spacer(Modifier.height(14.dp))
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text("关于七号岛", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "X 岛揭示板的第三方浏览客户端：只做浏览与发言，不提供、不托管、不审核任何内容。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                InfoRow("版本", BuildConfig.VERSION_NAME)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onCheckUpdate,
                    enabled = !checkingUpdate,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 12.dp,
                        vertical = 6.dp,
                    ),
                ) {
                    if (checkingUpdate) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        if (checkingUpdate) "正在检查更新…" else "检查更新",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                Spacer(Modifier.height(6.dp))
                InfoRow("开发", "1077DONG")
                Spacer(Modifier.height(6.dp))
                InfoRow("辅助开发", "DeepSeek")
                Spacer(Modifier.height(8.dp))
                // 联系方式放回「关于」（1.3.0f 按用户要求加回）：点按即复制
                Row(
                    Modifier.clickable {
                        clipboard.setText(AnnotatedString("3329614047"))
                        onToast("已复制开发者 QQ 号")
                    },
                ) {
                    Text(
                        "联系开发者",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "QQ：3329614047",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                AboutParagraph(
                    "遇到问题怎么反馈",
                    "先在「记录与说明 → 异常记录」里看一眼：闪退或异常会留下记录，点「导出」会写成一份 txt，" +
                        "连同问题描述发到您获取安装包的那个地方，或直接联系上方的 QQ。\n\n" +
                        "反馈时若能附上这三样，定位会快很多：机型与系统版本（记录里已含）、" +
                        "当时在做什么、以及能否重现。\n\n" +
                        "本应用没有服务器，也不会上报任何数据，所以这些问题只能由您主动提供。",
                )

                AboutParagraph(
                    "与 X 岛的关系",
                    "本应用为 X 岛揭示板（nmbxd.com）的第三方客户端，由个人独立开发，" +
                        "与 X 岛官方不存在任何隶属、合作、赞助或授权关系。\n\n" +
                        "应用内全部内容均来自 X 岛平台，版权归原发布者及平台所有。" +
                        "本应用的名称、图标与界面设计仅代表本应用自身，不代表 X 岛官方立场。",
                )

                AboutParagraph(
                    "隐私说明",
                    "饼干（userhash）仅保存在本机，除 X 岛服务器外不向任何第三方发送，" +
                        "亦不随系统备份同步。\n\n" +
                        "本应用不内置统计、广告或崩溃上报组件；" +
                        "仅申请四项权限：联网、网络状态、相机（扫描饼干二维码）、" +
                        "存储写入（Android 9 及以下保存图片）。",
                )

                AboutParagraph(
                    "致谢",
                    "· X 岛揭示板（nmbxd.com）：本应用的数据来源，接口格式与内容规范均以其为准。\n" +
                        "· 蓝岛（Loyea）：本应用在交互设计与功能取舍上的主要参考对象。\n" +
                        "· Oa5pHuB肥哥对本项目各方面特别是订阅夹部分提出了许多优秀反馈与意见。\n" +
                        "· 开源项目：Jetpack Compose（Google）、OkHttp（Square）、Coil、" +
                        "kotlinx.serialization（JetBrains）、ZXing（ZXing Project）。\n" +
                        "· 辅助开发：DeepSeek（deepseek-flash）；此前的版本整理与走查由 " +
                        "WorkBuddy（DeepSeek-V4.1-Flash）完成。",
                )
            }
        }
        Spacer(Modifier.height(30.dp))
    }
}

/**
 * 配色单选行：整行可点（48dp 触控区由 RadioButton 撑起），名称与统一副文案分两行，
 * 大字号时自然长高，不写死行高。默认的「海青」另带一个小字「默认」，不改变显示名。
 */
@Composable
private fun ThemePaletteRow(
    palette: ThemePalette,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(4.dp))
        PaletteSwatch(palette)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = palette.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                )
                if (palette == ThemePalette.DEFAULT) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "默认",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = palette.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 配色的颜色预览：浅色胶囊用主色容器、左侧大圆点用主色、右侧小圆点用其上的墨色。
 * 与已确认的配色选择器示意一致；展示当前深浅模式下选中该配色会看到的真实主色，
 * 不写死颜色、不替换选择控件。纯装饰，名称由同一行的文字提供。
 */
@Composable
private fun PaletteSwatch(palette: ThemePalette) {
    val scheme = paletteTokens(palette).let {
        if (LocalAppDarkTheme.current) it.dark else it.light
    }
    Box(
        Modifier
            .size(width = 46.dp, height = 28.dp)
            .clip(RoundedCornerShape(50))
            .background(scheme[M3Role.PrimaryContainer]),
    ) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .padding(start = 3.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(scheme[M3Role.Primary]),
        )
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 7.dp)
                .size(10.dp)
                .clip(CircleShape)
                .background(scheme[M3Role.OnPrimaryContainer]),
        )
    }
}

/** 「关于」里的小节，标题用主题色，正文用次要色。 */
@Composable
private fun AboutParagraph(title: String, body: String) {
    Spacer(Modifier.height(16.dp))
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
    Spacer(Modifier.height(6.dp))
    Text(
        body,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
private fun LinkRow(title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.outline,
        )
    }
}
