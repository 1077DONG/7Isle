package com.qihaodao.xdnmb.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.data.net.ImagePayload
import com.qihaodao.xdnmb.ui.common.AppCard
import com.qihaodao.xdnmb.ui.common.CompressionOutcome
import com.qihaodao.xdnmb.ui.common.ConvertedPngOutcome
import com.qihaodao.xdnmb.ui.common.ImageConvertedStep
import com.qihaodao.xdnmb.ui.common.ImageFormat
import com.qihaodao.xdnmb.ui.common.ImageImportGate
import com.qihaodao.xdnmb.ui.common.ImageOriginalStep
import com.qihaodao.xdnmb.ui.common.ImagePickStep
import com.qihaodao.xdnmb.ui.common.REPLY_EXIT_COPIED_TOAST
import com.qihaodao.xdnmb.ui.common.ReplyExitAction
import com.qihaodao.xdnmb.ui.common.compressionOutcome
import com.qihaodao.xdnmb.ui.common.compressToLimit
import com.qihaodao.xdnmb.ui.common.convertToPng
import com.qihaodao.xdnmb.ui.common.convertedPngOutcome
import com.qihaodao.xdnmb.ui.common.formatSize
import com.qihaodao.xdnmb.ui.common.imagePayloadForBytes
import com.qihaodao.xdnmb.ui.common.nextAfterConvertPng
import com.qihaodao.xdnmb.ui.common.nextAfterKeepOriginal
import com.qihaodao.xdnmb.ui.common.nextAfterPick
import com.qihaodao.xdnmb.ui.common.sniffImageFormat
import com.qihaodao.xdnmb.ui.common.stillValid
import com.qihaodao.xdnmb.ui.components.ReplyExitDialog
import com.qihaodao.xdnmb.ui.components.RollRangeDialog
import com.qihaodao.xdnmb.ui.components.CookiePickerSheet
import com.qihaodao.xdnmb.ui.components.SendCookieConfirmDialog
import com.qihaodao.xdnmb.ui.vm.EditorViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 发串 / 回复编辑器。
 * 图片走系统相册选择器（不需要存储权限），上传时直接作为 multipart 的 image 字段。
 */
@Composable
fun EditorScreen(
    vm: EditorViewModel,
    mode: EditorMode,
    compact: Boolean,
    onBack: () -> Unit,
    onPosted: (Long?) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(Unit) { vm.initDefaults() }

    // 离开面板即释放本次附件（图片不属于草稿，见 EditorViewModel.clearTransientAttachment）。
    // 放在这里而不是各个返回按钮里：返回按钮、系统返回键、手势返回、
    // 以及以后任何把编辑器移出组合的方式，全都能覆盖到。
    //
    // 1.3.1c：顺手把「发新串」的正文落盘。同样是因为这里覆盖的退出路径最全——
    // 用户按返回、按系统返回、被手势划走、从任务列表切回来再退出，都算离开。
    // 已经发出去的情况不会误写：resetCompletion() 会先把正文同步清空，此处随即空转返回。
    DisposableEffect(Unit) {
        onDispose {
            vm.saveNewThreadDraft()
            vm.clearTransientAttachment()
            // 离开编辑器时收起旧错误框内容；失败待重试仍保留，换入口按发送可继续沿用饼干。
            vm.clearError()
        }
    }

    LaunchedEffect(vm.done) {
        if (vm.done) {
            val postedTid = vm.doneThreadId
            onToast(vm.doneMessage.ifBlank { "发送成功" })
            // 先复位再退出：实例按串号缓存复用，不复位的话下次进来会立刻重演一遍成功
            vm.resetCompletion()
            onPosted(postedTid)
        }
    }

    /**
     * 有内容时退出拦一下。**发新串与回复两个入口都弹**。
     *
     * 1.3.1c 起两个入口的正文都不会丢了（发新串落盘草稿、回复本来就有共享草稿），
     * 但弹窗仍然保留，且照样分写文案：
     * 1. 自动保存是本机行为，换机、清数据、卸载都不带它，所以还是要提醒复制留存；
     * 2. 回复的退出确认（下一版本 #7.3）与短回应面板共用 ReplyExitDialog：
     *    继续写 / 复制内容（留在编辑器）/ 收起（保留草稿）/ 不保留（清空正文与引用撤销后退出）。
     *    发新串仍走自己的文案与「不保存」。
     */
    var showExitDialog by remember { mutableStateOf(false) }
    /** 「发送前选择饼干」关闭时，恢复旧的内联底部选择器。 */
    var showCookiePicker by remember { mutableStateOf(false) }
    LaunchedEffect(vm.chooseCookieBeforeSend) {
        if (vm.chooseCookieBeforeSend) showCookiePicker = false
    }
    /** 已选图片的全屏预览（1.3.1c，需求第 9 条）。 */
    var previewImage by remember { mutableStateOf<ImagePayload?>(null) }
    /**
     * 发送失败的弹窗（1.2.2b）。
     *
     * 原先只在表单下方写一行红字，表单长了、键盘顶起来以后那一行常常在屏幕外，
     * 用户以为按钮没反应又点一次。失败必须打断一次，原因也要能读全。
     * 表单里那行红字**保留**：关掉弹窗后还能回头核对服务端原文。
     */
    var errorDialog by remember { mutableStateOf<String?>(null) }
    // 选图后需要用户回答的问题（超限压缩 1.3.5c；非 PNG/JPEG 转 PNG #4）：任何时刻最多一个。
    var imagePrompt by remember { mutableStateOf<ImagePrompt?>(null) }
    // 正在读取 / 转换 / 压缩：弹窗不可关闭，同时锁住选图、移除、发送，防并发多轮结果把状态弄乱。
    var imageBusy by remember { mutableStateOf<ImageBusy?>(null) }
    // 每轮选图 / 转换 / 压缩一个会话令牌：异步结果回来时已不是同一轮就丢掉，旧回调不能覆盖新选择。
    val importGate = remember { ImageImportGate() }
    val scope = rememberCoroutineScope()

    /** 开新一轮图片处理：清掉上一轮弹窗，并让旧的异步结果失效。 */
    val beginImageSession: () -> Long = {
        imagePrompt = null
        importGate.begin()
    }

    /**
     * 用户选「仍然使用原图」（或转换失败后仍用原图）：格式不再改，超限则继续走现有大小 / 压缩询问。
     * 绝不跳过大小这一步，也绝不静默压缩。
     */
    val keepOriginal: (ImagePayload, String) -> Unit = { image, label ->
        imagePrompt = null
        when (nextAfterKeepOriginal(sniffImageFormat(image.bytes), image.bytes.size)) {
            ImageOriginalStep.AttachAsIs -> vm.setImage(image, label)
            ImageOriginalStep.AskCompress -> imagePrompt = ImagePrompt.Oversize(image, label, converted = false)
            ImageOriginalStep.AskGifOversize -> imagePrompt = ImagePrompt.GifOversize(image, label)
        }
    }

    /** 「转换为 PNG」：IO 线程解码 → EXIF 转正 → 保留透明编码 PNG；回来后校验并按大小继续。 */
    val convertToPngAndContinue: (ImagePrompt.ConvertFormat) -> Unit = { prompt ->
        val session = beginImageSession()
        imageBusy = ImageBusy.Converting
        val original = prompt.image
        val label = prompt.label
        scope.launch {
            val converted = try {
                withContext(Dispatchers.IO) { convertToPng(original) }
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                null
            }
            if (!importGate.isCurrent(session)) return@launch
            imageBusy = null
            when (val outcome = convertedPngOutcome(converted)) {
                is ConvertedPngOutcome.Converted -> {
                    val png = outcome.payload
                    when (nextAfterConvertPng(png.bytes.size)) {
                        ImageConvertedStep.AttachAsIs -> {
                            // 名字 / MIME 已是 .png / image/png，字节是转正后的 PNG
                            vm.setImage(png, png.fileName)
                            onToast("已转换为 PNG")
                        }
                        ImageConvertedStep.AskCompress ->
                            imagePrompt = ImagePrompt.Oversize(png, png.fileName, converted = true)
                    }
                }
                ConvertedPngOutcome.Failed -> {
                    // 解码失败（旧系统 HEIC / AVIF、OOM、坏文件）：明确提示，仍可选原图或取消
                    imagePrompt = ImagePrompt.ConvertFailed(original, label)
                }
            }
        }
    }

    /** 「压缩后使用」：现有逐档缩放 + 质量流程；压不下如实告知，仍可直接发送或取消。 */
    val compressAndContinue: (ImagePrompt.Oversize) -> Unit = { prompt ->
        val session = beginImageSession()
        imageBusy = ImageBusy.Compressing
        val source = prompt.image
        scope.launch {
            val compressed = try {
                withContext(Dispatchers.IO) { compressToLimit(source) }
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                null
            }
            if (!importGate.isCurrent(session)) return@launch
            imageBusy = null
            when (val outcome = compressionOutcome(compressed)) {
                is CompressionOutcome.Compressed -> {
                    val result = outcome.payload
                    // 名字跟着字节走：压缩后是 .jpg，再挂着原来的 .png 只会让人困惑
                    vm.setImage(result, result.fileName)
                    onToast("已压缩到 ${formatSize(result.bytes.size)}")
                }
                CompressionOutcome.Failed -> {
                    // 绝不假装成功：明确告知压不下来，用户仍可直接发送或取消
                    imagePrompt = ImagePrompt.CompressFailed(source, source.fileName)
                }
            }
        }
    }

    LaunchedEffect(vm.error) {
        vm.error?.let { errorDialog = it }
    }
    val isNewThread = mode is EditorMode.NewThread
    val needsExitGuard = (vm.content.text.isNotBlank() || vm.image != null) && !vm.submitting
    /** 图片正在处理或有待用户回答的弹窗：期间锁住选图 / 移除 / 发送。 */
    val imageLocked = imageBusy != null || imagePrompt != null
    /**
     * 退出前的共同动作：先落盘，再决定要不要拦。
     *
     * 落盘放在**弹窗之前**而不是「确认退出」之后：弹窗一出来用户可能直接
     * 划走应用，或者干脆长按电源键关机，此时协程还活着，写得进去；
     * 等到 onBack() 之后写，视图和 ViewModel 作用域可能已经在退场。
     */
    val leaveEditor: () -> Unit = {
        vm.saveNewThreadDraft()
        onBack()
    }
    val requestBack: () -> Unit = {
        // 要拦就先落盘再弹窗；不拦的话 leaveEditor 里已经落过盘，别写两遍
        if (needsExitGuard) {
            vm.saveNewThreadDraft()
            showExitDialog = true
        } else {
            leaveEditor()
        }
    }
    // 系统返回键与顶部返回按钮走同一条路：都要先落盘。
    BackHandler(enabled = needsExitGuard) {
        vm.saveNewThreadDraft()
        showExitDialog = true
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null || imageBusy != null) return@rememberLauncherForActivityResult
        val session = beginImageSession()
        imageBusy = ImageBusy.Reading
        scope.launch {
            val payload = try {
                // 读字节放到 IO 线程；取消（离开编辑器）不是读取失败，原样抛出
                withContext(Dispatchers.IO) { readImagePayload(context, uri) }
            } catch (t: CancellationException) {
                throw t
            } catch (t: Throwable) {
                null
            }
            if (!importGate.isCurrent(session)) return@launch
            imageBusy = null
            if (payload == null) {
                onToast("读取图片失败")
                return@launch
            }
            // 一律按真实字节格式 + 2048 KB 上限分流（不唯 MIME / 扩展名）：
            // PNG / JPEG 走原路；GIF 完全不动；其他静态先问是否转 PNG。
            when (val step = nextAfterPick(sniffImageFormat(payload.bytes), payload.bytes.size)) {
                ImagePickStep.AttachAsIs -> vm.setImage(payload, payload.fileName)
                ImagePickStep.AskCompress ->
                    imagePrompt = ImagePrompt.Oversize(payload, payload.fileName, converted = false)
                ImagePickStep.AskGifOversize ->
                    imagePrompt = ImagePrompt.GifOversize(payload, payload.fileName)
                is ImagePickStep.AskConvert -> imagePrompt = ImagePrompt.ConvertFormat(
                    image = payload,
                    label = payload.fileName,
                    format = step.format,
                    oversize = step.oversize,
                )
            }
        }
    }

Column(modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = requestBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "返回")
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = when (mode) {
                        is EditorMode.NewThread -> "发新串"
                        is EditorMode.Reply -> "回应 No.${mode.threadId}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = when (mode) {
                        is EditorMode.NewThread -> "版块：${mode.forumName}"
                        is EditorMode.Reply -> mode.threadTitle
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                )
            }
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())

                .padding(horizontal = 14.dp),
        ) {
            // 标题：网页版的回复表单本来就有这一栏，发新串与回复都给（1.2.1b）。
            // 岛上多数回应不写标题，但既然站点支持，就不替用户决定。
            OutlinedTextField(
                value = vm.title,
                onValueChange = { vm.title = it },
                label = { Text("标题（选填）") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = vm.content,
                onValueChange = { vm.content = it },
                label = { Text("内容") },
                placeholder = { Text("支持 >>No.xxxx 引用，贴图会自动上传") },
                modifier = Modifier.fillMaxWidth().height(190.dp),
                textStyle = MaterialTheme.typography.bodyLarge,
                shape = RoundedCornerShape(12.dp),
            )

            // 引用撤销条（下一版本 #7.2）：与短回应面板共用同一份草稿状态与同一行文案。
            // 只有刚插入引用、正文还没被改动时才出现；任何改正文的操作会让它立即隐藏。
            val undo = vm.quoteUndo
            if (!vm.submitting && undo != null && undo.stillValid(vm.content)) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "已插入引用 No.${undo.quotedId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    TextButton(
                        onClick = { vm.undoQuote() },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 8.dp,
                            vertical = 0.dp,
                        ),
                    ) { Text("撤销", style = MaterialTheme.typography.labelMedium) }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    // 正在读取 / 转换 / 压缩或弹窗待回答时，不允许再发起一次选图（防并发多轮结果）
                    enabled = !imageLocked,
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (vm.image == null) "选择图片" else "更换图片")
                }
                vm.image?.let {
                    Spacer(Modifier.width(8.dp))
                    TextButtonInline("移除", enabled = !imageLocked) { vm.setImage(null, null) }
                }
            }

            // 岛上的颜文字与骰子（都取自网页版表单的官方清单）
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = { vm.showKaomoji = true },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp),
                ) { Text("颜文字", style = MaterialTheme.typography.labelMedium) }
                OutlinedButton(
                    onClick = { vm.insertRoll(1, 100) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp),
                ) { Text("骰子", style = MaterialTheme.typography.labelMedium) }
                OutlinedButton(
                    onClick = { vm.showRoll = true },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp),
                ) { Text("骰子（自定范围）", style = MaterialTheme.typography.labelMedium) }
                com.qihaodao.xdnmb.ui.content.IslandText.RICH.forEach { rich ->
                    OutlinedButton(
                        // 把 cursorBack 一起传进去：防剧透插完光标停在 [h] 和 [/h] 中间
                        onClick = { vm.insertRaw(rich.text, rich.cursorBack) },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp),
                    ) { Text(rich.label, style = MaterialTheme.typography.labelMedium) }
                }
            }

            vm.image?.let { payload ->
                Spacer(Modifier.height(10.dp))
                AppCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        val bitmap = remember(payload) {
                            runCatching {
                                android.graphics.BitmapFactory.decodeByteArray(payload.bytes, 0, payload.bytes.size)
                            }.getOrNull()
                        }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "查看大图",
                                contentScale = ContentScale.Crop,
                                // 缩略图只有 74dp，压缩后看不太出细节（水印位置、字是否糊），
                                // 所以点一下给全屏预览（1.3.1c，需求第 9 条）。
                                modifier = Modifier
                                    .size(74.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { previewImage = payload },
                            )
                        } else {
                            Box(
                                Modifier.size(74.dp).clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                vm.imageLabel ?: "已选择图片",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                            )
                            Text(
                                "${payload.bytes.size / 1024} KB · 点图看大图",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("加水印", style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.width(8.dp))
                                Switch(
                                    checked = vm.watermark,
                                    onCheckedChange = { vm.watermark = it },
                                    modifier = Modifier.size(width = 40.dp, height = 24.dp),
                                )
                            }
                        }
                        IconButton(onClick = { vm.setImage(null, null) }, enabled = !imageLocked) {
                            Icon(Icons.Rounded.Close, contentDescription = "移除图片")
                        }
                    }
                }
            }

            // 1.3.21：关闭「发送前选择饼干」时恢复旧的内联选择（发送框里的饼干名 + 更换按钮）；
            // 开启时隐藏，由发送前确认弹层统一选择。未配置饼干的提示始终保留。
            if (!vm.chooseCookieBeforeSend && !vm.noCookie) {
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "用哪块饼干发",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "当前：${vm.selectedCookie?.name?.ifBlank { "未命名饼干" } ?: "尚未选择"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = { showCookiePicker = true },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 12.dp,
                            vertical = 6.dp,
                        ),
                    ) {
                        Text(
                            vm.selectedCookie?.name?.ifBlank { "更换" } ?: "选择",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            if (vm.noCookie) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = com.qihaodao.xdnmb.ui.common.COOKIE_NOT_CONFIGURED_HINT,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = vm.name,
                    onValueChange = { vm.name = it },
                    label = { Text("名字") },
                    placeholder = { Text("无名氏") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = vm.email,
                onValueChange = { vm.email = it },
                label = { Text("邮箱（选填）") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            vm.error?.let {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(20.dp))
        }

        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
        ) {
            Text(
                text = "发帖存在间隔限制；失败时服务端会说明原因",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.weight(1f),
            )
            Button(
                // 有配图时也允许发送（1.3.3c）：正文会被自动补一句「分享图片」。
                // 否则用户把占位删掉之后，按钮变灰却看不出原因，以为图没选上。
                // 发送前确认弹层开着、正在解析或已进入发送时都锁住：防重复打开 / 重复提交（#2）
                enabled = !imageLocked && !vm.sendLocked && !vm.noCookie &&
                    (vm.content.text.isNotBlank() || vm.image != null),
                onClick = {
                    when (mode) {
                        is EditorMode.NewThread -> vm.submitThread(mode.forumId, mode.forumName)
                        is EditorMode.Reply -> vm.submitReply(mode.threadId, mode.forumName)
                    }
                },
            ) {
                if (vm.submitting) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (mode is EditorMode.NewThread) "发串" else "回应")
            }
        }
    }

    if (vm.showKaomoji) {
        com.qihaodao.xdnmb.ui.components.KaomojiPicker(
            onPick = { vm.insertKaomoji(it) },
            onDismiss = { vm.showKaomoji = false },
        )
    }

    if (vm.showRoll) {
        RollRangeDialog(
            onDismiss = { vm.showRoll = false },
            onConfirm = { min, max ->
                vm.insertRoll(min, max)
                vm.showRoll = false
            },
        )
    }

    // 发送前确认用哪块饼干（#2）：发新串、带图 / 长文回应共用同一个独立弹层。
    vm.sendSession.ask?.let { ask ->
        SendCookieConfirmDialog(
            ask = ask,
            busy = vm.sendCookieBusy,
            onSelect = { vm.selectSendCookie(it) },
            onConfirm = { vm.confirmSendCookie() },
            onDismiss = { vm.cancelSendCookie() },
        )
    }

    if (showCookiePicker && !vm.chooseCookieBeforeSend) {
        CookiePickerSheet(
            cookies = vm.availableCookies,
            selectedId = vm.selectedCookieId,
            onSelect = {
                vm.selectCookie(it.id)
                showCookiePicker = false
            },
            onDismiss = { showCookiePicker = false },
        )
    }

    // 选图后的选择弹窗（1.3.5c 超限压缩；#4 非 PNG/JPEG 转 PNG）：任何时刻最多一个。
    imagePrompt?.let { prompt ->
        when (prompt) {
            is ImagePrompt.ConvertFormat -> AlertDialog(
                onDismissRequest = { imagePrompt = null },
                title = { Text("转换为 PNG？") },
                text = {
                    Text(
                        convertPromptMessage(prompt.format, prompt.image.bytes.size, prompt.oversize),
                        style = MaterialTheme.typography.bodyMedium,
                        // 格式 + 大小合并说明可能较长：小屏 / 大字号下可滚动，别把按钮顶出屏幕
                        modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                    )
                },
                confirmButton = {
                    TextButton(onClick = { convertToPngAndContinue(prompt) }) { Text("转换为 PNG") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { keepOriginal(prompt.image, prompt.label) }) {
                            Text("仍然使用原图")
                        }
                        TextButton(onClick = { imagePrompt = null }) { Text("取消") }
                    }
                },
            )
            is ImagePrompt.ConvertFailed -> AlertDialog(
                onDismissRequest = { imagePrompt = null },
                title = { Text("无法转换为 PNG") },
                text = {
                    Text(
                        "这张图片无法转换为 PNG（可能是系统版本不支持该格式、内存不足或文件损坏）。" +
                            "可以仍然使用原图上传，或取消后换一张。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    TextButton(onClick = { keepOriginal(prompt.image, prompt.label) }) {
                        Text("仍然使用原图")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { imagePrompt = null }) { Text("取消") }
                },
            )
            // 图太大：先问，不擅自压（1.3.5c）；转出来的 PNG 仍过大也走这里（#4）
            is ImagePrompt.Oversize -> AlertDialog(
                onDismissRequest = { imagePrompt = null },
                title = { Text("图片过大") },
                text = {
                    Text(
                        oversizeMessage(prompt.image.bytes.size, prompt.converted),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    TextButton(onClick = { compressAndContinue(prompt) }) { Text("压缩后使用") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            imagePrompt = null
                            vm.setImage(prompt.image, prompt.label)
                        }) { Text("仍然直接发送") }
                        TextButton(onClick = { imagePrompt = null }) { Text("取消") }
                    }
                },
            )
            // 压不下来：如实告知（不再只弹一条 toast 把已选图丢掉），仍可直接发送或取消
            is ImagePrompt.CompressFailed -> AlertDialog(
                onDismissRequest = { imagePrompt = null },
                title = { Text("无法压缩这张图片") },
                text = {
                    Text(
                        "这张图片压不下来（可能是格式特殊或尺寸过于极端）。" +
                            "可以仍然直接发送（可能被站点拒绝），或取消后换一张。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        imagePrompt = null
                        vm.setImage(prompt.image, prompt.label)
                    }) { Text("仍然直接发送") }
                },
                dismissButton = {
                    TextButton(onClick = { imagePrompt = null }) { Text("取消") }
                },
            )
            // 动图超限：重新编码会把动画丢掉，所以只提示（1.3.5c；#4 起行为完全不变）
            is ImagePrompt.GifOversize -> AlertDialog(
                onDismissRequest = { imagePrompt = null },
                title = { Text("这张图无法压缩") },
                text = {
                    Text(
                        "它是动态图（${formatSize(prompt.image.bytes.size)}），压缩会丢掉动画。" +
                            "请换一张静态图片，或仍然直接发送（可能被站点拒绝）。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        imagePrompt = null
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    }) { Text("重新选图") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            imagePrompt = null
                            vm.setImage(prompt.image, prompt.label)
                        }) { Text("仍然直接发送") }
                        TextButton(onClick = { imagePrompt = null }) { Text("取消") }
                    }
                },
            )
        }
    }

    // 读取 / 转换 / 压缩中：不可点掉，后台结果回来后才继续（防并发多轮结果把状态弄乱）
    imageBusy?.let { busy ->
        AlertDialog(
            onDismissRequest = { /* 处理中不许点掉 */ },
            title = { Text(busy.title) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(busy.message, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = {}, enabled = false) { Text("请稍候") } },
        )
    }

    errorDialog?.let { message ->
        AlertDialog(
            onDismissRequest = { errorDialog = null; vm.clearError() },
            title = { Text(if (isNewThread) "新串未发出" else "回应未发出") },
            text = {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    // 服务端原文可能较长，给一个可滚动的上限
                    modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    errorDialog = null
                    vm.clearError()
                    // 失败重试沿用已经确认的那块饼干，不再重新询问（#2）
                    vm.retrySend()
                }) { Text("重试") }
            },
            dismissButton = {
                TextButton(onClick = { errorDialog = null; vm.clearError() }) { Text("关闭") }
            },
        )
    }

    // 已发出，但本地「我的发言」没记上（1.3.0a）。措辞与「未发出」严格区分。
    if (vm.recordFailed) {
        AlertDialog(
            onDismissRequest = { vm.dismissRecordWarning() },
            title = { Text(if (isNewThread) "新串已发出" else "回应已发出") },
            text = {
                Text(
                    "但这台设备没能保存「我的发言」记录。可以重试一次，只补记录，不会重复发帖。",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.retryRecord() }) { Text("重试记录") }
            },
            dismissButton = {
                TextButton(onClick = { vm.dismissRecordWarning() }) { Text("关闭") }
            },
        )
    }

    if (showExitDialog) {
        if (isNewThread) {
            AlertDialog(
                onDismissRequest = { showExitDialog = false },
                title = { Text("内容还没发出") },
                text = {
                    Text(
                        "这份内容已自动保存在本机，下次点「发新串」会重新载入。" +
                            "自动保存只在当前这台设备上，卸载或清除数据后不再保留；已选的图片不随草稿保存，" +
                            "建议先复制一份留存。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showExitDialog = false }) { Text("继续写") }
                },
                dismissButton = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString(vm.content.text))
                            showExitDialog = false
                            onToast(REPLY_EXIT_COPIED_TOAST)
                        }) { Text("复制内容") }
                        // 用户明说不要这份内容：草稿与界面上的正文一起清掉。
                        TextButton(onClick = {
                            showExitDialog = false
                            vm.discardNewThreadDraft()
                            onToast("已丢弃这份内容")
                            onBack()
                        }) { Text("不保存") }
                    }
                },
            )
        } else {
            // 带图 / 长文回复：退出确认与短回应面板共用同一个弹窗、同一组文案（#7.3）。
            ReplyExitDialog(
                onDismissRequest = { showExitDialog = false },
                onContinue = { showExitDialog = false },
                onCopy = {
                    // 复制动作也走共享纯模型：只取要复制的文字，草稿与撤销快照都不动，留在编辑器
                    val copied = vm.applyReplyExit(ReplyExitAction.CopyContent)?.copiedText
                        ?: vm.content.text
                    clipboard.setText(AnnotatedString(copied))
                    showExitDialog = false
                    onToast(REPLY_EXIT_COPIED_TOAST)
                },
                onKeepDraft = {
                    showExitDialog = false
                    leaveEditor()
                },
                // 用户明确不要这份草稿（1.3.13）：清空当前正文与引用撤销快照后再退出。
                // 走与短回应相同的纯状态模型，两入口结果一致，之后打开不会复活旧内容。
                onDiscard = {
                    showExitDialog = false
                    vm.applyReplyExit(ReplyExitAction.DiscardDraft)
                    leaveEditor()
                },
            )
        }
    }

    previewImage?.let { payload ->
        LocalImagePreview(
            bytes = payload.bytes,
            label = vm.imageLabel,
            onClose = { previewImage = null },
        )
    }
}

/**
 * 编辑器里已选图片的全屏预览（1.3.1c）。
 *
 * 与看串内图片的 FullScreenImageViewer 不同，这里**没有「复制链接」「保存」**：
 * 这张图是本机刚选进来的文件，还没上传，没有地址可复制，也不该从这儿再存一份。
 * 手势保持一致的直觉——点空白处关闭，双指放大看细节，放大状态下点一下先复位。
 */
@Composable
private fun LocalImagePreview(
    bytes: ByteArray,
    label: String?,
    onClose: () -> Unit,
) {
    val bitmap = remember(bytes) {
        runCatching {
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    // 1.3.8：从系统对话框改为树内覆盖层。
    // 对话框是独立窗口，和看图（应用内覆盖层）叠加时会被压在下面，属于同一类显示层错误。
    BackHandler(enabled = true) { onClose() }
    Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0B))) {
            if (bitmap == null) {
                Text(
                    "这张图片无法显示",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = label ?: "已选图片",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 6f)
                                offset = if (scale <= 1.001f) Offset.Zero else offset + pan
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    if (scale > 1.001f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        onClose()
                                    }
                                },
                            )
                        }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                )
            }

            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .background(Color(0x66000000), RoundedCornerShape(20.dp)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = Color.White)
                }
            }

            Text(
                text = "${label ?: "已选图片"} · ${bytes.size / 1024} KB · 双指放大，点按关闭",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
                    .background(Color(0x66000000), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
}
sealed interface EditorMode {
    data class NewThread(val forumId: Long, val forumName: String) : EditorMode
    data class Reply(val threadId: Long, val threadTitle: String, val forumName: String) : EditorMode
}

/** 选图后需要用户回答的一个问题；取消即回到干净状态（不动已选图片与正文）。 */
private sealed interface ImagePrompt {
    val image: ImagePayload

    /** 配图区显示的名字：始终与这份字节的最终文件名一致。 */
    val label: String

    /** 静态非 PNG / JPEG：先问是否转 PNG；[oversize] 表示原图已超限（提示里合并说明）。 */
    data class ConvertFormat(
        override val image: ImagePayload,
        override val label: String,
        val format: ImageFormat,
        val oversize: Boolean,
    ) : ImagePrompt

    /** 转换失败：明确告知，仍可使用原图或取消。 */
    data class ConvertFailed(
        override val image: ImagePayload,
        override val label: String,
    ) : ImagePrompt

    /** 静态图（原图或转出的 PNG）超过 2048 KB：沿用现有「图片过大」三动作。 */
    data class Oversize(
        override val image: ImagePayload,
        override val label: String,
        val converted: Boolean,
    ) : ImagePrompt

    /** 压缩失败：如实告知，仍可直接发送或取消。 */
    data class CompressFailed(
        override val image: ImagePayload,
        override val label: String,
    ) : ImagePrompt

    /** GIF 超限：原文案与三动作不变（重新选图 / 仍然直接发送 / 取消）。 */
    data class GifOversize(
        override val image: ImagePayload,
        override val label: String,
    ) : ImagePrompt
}

/** 正在进行的图片处理；弹窗不可关闭，期间锁住选图 / 移除 / 发送。 */
private enum class ImageBusy(val title: String, val message: String) {
    Reading("正在读取图片…", "正在读取所选图片，请稍候。"),
    Converting("正在转换为 PNG…", "正在解码、按拍摄方向转正并编码为 PNG，完成后会自动继续。"),
    Compressing("正在压缩图片…", "图片较大，压缩完成后会自动放进配图。"),
}

/**
 * 格式提示的文案（#4）：已知格式说清它实际是什么；原图超限时把「之后还会问大小」
 * 一并说明，让「先格式、再大小」的顺序不显得突兀。
 */
private fun convertPromptMessage(format: ImageFormat, sizeBytes: Int, oversize: Boolean): String {
    val head = if (format == ImageFormat.UNKNOWN) {
        "无法从文件内容识别这张图片的格式（不是常见的 PNG / JPEG / GIF）。" +
            "可以尝试转换为 PNG；若系统无法解码，会明确提示。也可以仍然使用原图。"
    } else {
        "这张图片的实际格式是 ${format.displayName}，不是 PNG 或 JPEG。可以转换为 PNG 再上传：" +
            "会按拍摄方向转正并保留透明区域，文件名与类型也会改为 .png / image/png。也可以仍然使用原图。"
    }
    if (!oversize) return head
    return head +
        "\n\n原图 ${formatSize(sizeBytes)} 已超过上传上限 2048 KB：" +
        "选择「仍然使用原图」后还会问是否压缩；转为 PNG 后如果仍然超限，也会再问是否压缩。"
}

/** 超限提示：转出来的 PNG 仍过大时说清楚是转换后的体积；压缩产物为 JPEG，透明区铺白底。 */
private fun oversizeMessage(sizeBytes: Int, converted: Boolean): String {
    val what = if (converted) "转换后的 PNG 仍有" else "这张图片"
    return "$what ${formatSize(sizeBytes)}，超过上传上限 2048 KB。" +
        "可以压缩到上限以内再上传（分辨率与画质会略有下降；压缩产物为 JPEG，透明区域会铺白底），" +
        "也可以仍然直接发送。"
}

@Composable
private fun TextButtonInline(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    androidx.compose.material3.TextButton(onClick = onClick, enabled = enabled) { Text(text) }
}

/**
 * 读取系统选择器返回的图片字节，生成上传载荷。
 *
 * 文件名扩展名与 MIME 一律以真实字节为准（[imagePayloadForBytes]）：系统报 `image/jpeg`
 * 的 WebP 会被纠正为 `.webp` / `image/webp`，PNG / JPEG 的字节本身一点都不改。
 * 读取失败或空文件返回 null，由调用方只提示「读取图片失败」，不留下半截状态。
 */
private fun readImagePayload(
    context: android.content.Context,
    uri: Uri,
): ImagePayload? = runCatching {
    val resolver = context.contentResolver
    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    if (bytes.isEmpty()) return null
    val systemMime = runCatching { resolver.getType(uri) }.getOrNull()
    imagePayloadForBytes(bytes, systemMime, System.currentTimeMillis())
}.getOrNull()
