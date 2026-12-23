package com.qihaodao.xdnmb.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.qihaodao.xdnmb.data.model.CookieProfile
import com.qihaodao.xdnmb.ui.common.AppCard
import com.qihaodao.xdnmb.ui.common.EmptyBox
import com.qihaodao.xdnmb.ui.common.generateQrImageBitmap
import com.qihaodao.xdnmb.ui.common.openInBrowser
import com.qihaodao.xdnmb.ui.vm.CookieViewModel
import com.qihaodao.xdnmb.ui.vm.ImportState

/** 官方用户系统（领取饼干的地方）。需求第 25 条要给一个直达入口。 */
private const val MEMBER_URL = "https://www.nmbxd1.com/Member"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CookiesScreen(
    vm: CookieViewModel,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    // 必须走 collectAsStateWithLifecycle：vm.cookies 是 stateIn(WhileSubscribed)，
    // 没有订阅者时上游 Flow 根本不启动，`.value` 会永远停在初始值（空列表）——
    // 这就是「管理饼干界面一直显示没有饼干」的根因（需求第 24 条）。
    val cookies by vm.cookies.collectAsStateWithLifecycle()
    val activeRead by vm.activeReadId.collectAsStateWithLifecycle()

    var showManual by remember { mutableStateOf(false) }
    var exportTarget by remember { mutableStateOf<CookieProfile?>(null) }
    var editTarget by remember { mutableStateOf<CookieProfile?>(null) }
    var deleteTarget by remember { mutableStateOf<CookieProfile?>(null) }

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            vm.saveManual(contents, null, "扫码导入")
        }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    /**
     * 从相册选二维码。
     *
     * 走系统自带的图片选择器，因此**不需要申请相册读取权限**：
     * 用户挑中哪一张，系统就只把那一张交给应用，其余照片应用看不到。
     * 解码在本机用 ZXing 完成，图片不会被上传到任何地方。
     */
    val pickImage = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) { decodeQrFromImage(context, uri) }
            if (text.isNullOrBlank()) {
                onToast("未能从此图中识别出二维码，请更换一张")
            } else {
                vm.saveManual(text, null, "相册导入")
            }
        }
    }

    LaunchedEffect(vm.message) {
        vm.message?.let {
            onToast(it)
            vm.clearMessage()
        }
    }
    LaunchedEffect(vm.testResult) {
        vm.testResult?.let {
            onToast(it)
            vm.clearTestResult()
        }
    }

    Column(modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp)) {
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            "饼干是什么",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            // 需求第 15 条：饼干不是「身份标签」，它是站点发放的访问标识；
                            // 并且必须说明不携带饼干时部分版块无法浏览。
                            // 原稿曾写「其他用户可据此辨认」，既与上一句「并非身份标签」自相矛盾，
                            // 也把饼干说成了可以用来认人的东西——饼干是您自己保管的口令，
                            // 别人看到的是发言自带的标识，不是饼干本身。2026-09-27 按用户反馈改掉。
                            "饼干是站点发放给您的访问标识，并非身份标签，也不能用于辨认他人。" +
                                "它只决定您发出的内容带有哪一个标识；更换饼干即等同于更换该标识。" +
                                "请将其视同口令妥善保管，不要转交他人。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            // 按口径只提示「部分版块」，不列举具体是哪几个
                            "仅浏览、不发言时通常无需配置，但部分版块要求携带饼干才能浏览。" +
                                "若遇到无法访问的版块，请先领取饼干后再试。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "每个账号最多可领取 5 块饼干，上限由服务端限制。饼干二维码由官方用户系统发放：" +
                                "在那里领取后把二维码保存下来，用下面的「从相册选择」或「扫码」读入即可，" +
                                "也可以直接粘贴饼干串。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        // 需求第 25 条：给一个直达官方用户系统的入口
                        OutlinedButton(
                            onClick = {
                                if (!openInBrowser(context, MEMBER_URL)) {
                                    onToast("没有找到可以打开这个链接的应用")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("前往官方用户系统")
                        }
                    }
                }
            }

            item {
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { pickImage.launch(androidx.activity.result.PickVisualMediaRequest(
                            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                        )) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("从相册选择")
                    }
                    OutlinedButton(
                        onClick = {
                            scanLauncher.launch(
                                ScanOptions()
                                    .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                    .setPrompt("对准饼干二维码")
                                    .setBeepEnabled(false)
                                    .setOrientationLocked(false)
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("扫码")
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { showManual = true },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("手动粘贴饼干")
                }
            }

            if (cookies.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().height(180.dp)) {
                        EmptyBox("还没有添加饼干", "添加后即可发布新串与回应")
                    }
                }
            } else {
                item {
                    Text(
                        "我的饼干（${cookies.size}/5）",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                    )
                }
                itemsIndexed(cookies, key = { _, it -> it.id }) { index, profile ->
                    CookieRow(
                        profile = profile,
                        isRead = activeRead == profile.id,
                        canMoveUp = index > 0,
                        canMoveDown = index < cookies.lastIndex,
                        onMoveUp = { vm.move(profile.id, up = true) },
                        onMoveDown = { vm.move(profile.id, up = false) },
                        onSetRead = { vm.setActiveRead(profile.id) },
                        onTest = { vm.testCookie(profile) },
                        onExport = { exportTarget = profile },
                        onEdit = { editTarget = profile },
                        onDelete = { deleteTarget = profile },
                        onCopy = {
                            clipboard.setText(AnnotatedString(profile.userHash))
                            onToast("已复制饼干内容")
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    if (showManual) {
        ManualCookieDialog(
            busy = vm.importState == ImportState.Working,
            error = vm.importError,
            onDismiss = {
                showManual = false
                vm.clearImportState()
            },
            // 不再「点了保存就关」：要先让服务端认过才算导入成功。
            onConfirm = { raw, name, remark -> vm.saveManual(raw, name, remark) },
        )
    }

    // 导入成功才关弹窗。失败时它留在原地显示原因，用户不必把口令重贴一遍。
    LaunchedEffect(vm.importState) {
        if (vm.importState == ImportState.Done) {
            showManual = false
            vm.clearImportState()
        }
    }

    // 扫码 / 相册导入没有弹窗可以挂错误，只能用提示语把原因说出去。
    LaunchedEffect(vm.importError) {
        if (!showManual) {
            vm.importError?.let {
                onToast(it)
                vm.clearImportState()
            }
        }
    }

    exportTarget?.let { profile ->
        ExportCookieDialog(
            profile = profile,
            onDismiss = { exportTarget = null },
            onCopy = {
                clipboard.setText(AnnotatedString(vm.exportPayload(profile)))
                onToast("已复制饼干二维码内容")
                exportTarget = null
            },
        )
    }

    editTarget?.let { profile ->
        EditCookieDialog(
            profile = profile,
            onDismiss = { editTarget = null },
            onConfirm = { name, remark ->
                vm.updateName(profile.id, name)
                vm.updateRemark(profile.id, remark)
                editTarget = null
            },
        )
    }

    deleteTarget?.let { profile ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除饼干") },
            text = { Text("确定删除「${profile.name}」吗？删除后需要重新导入。") },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(profile.id)
                    deleteTarget = null
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun CookieRow(
    profile: CookieProfile,
    isRead: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onSetRead: () -> Unit,
    onTest: () -> Unit,
    onExport: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    profile.name.ifBlank { "未命名饼干" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
                if (isRead) TagChip("使用中", MaterialTheme.colorScheme.primaryContainer)
                Spacer(Modifier.weight(1f))
                // 排序（1.2.2b）：上移/下移而不是拖拽，窄屏与读屏都能用
                IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "上移",
                        modifier = Modifier.size(18.dp),
                        tint = if (canMoveUp) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "下移",
                        modifier = Modifier.size(18.dp),
                        tint = if (canMoveDown) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                IconButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "复制", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onExport) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = "导出二维码", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "编辑", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "删除",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.outline,
                    )
                }
            }
            if (profile.remark.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    profile.remark,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = maskCookie(profile.userHash),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!isRead) {
                    OutlinedButton(onClick = onSetRead) { Text("使用这块饼干", style = MaterialTheme.typography.labelMedium) }
                }
                TextButton(onClick = onTest) {
                    Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("验证", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun TagChip(text: String, color: androidx.compose.ui.graphics.Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun maskCookie(value: String): String {
    if (value.length <= 18) return value
    return value.take(12) + "…" + value.takeLast(4)
}

/**
 * 粘贴饼干。
 *
 * 这里不只是「填个表单就存」：保存前必须让服务端认一次口令（见
 * `CookieViewModel.saveManual`），所以要有 [busy] 表示正在核对，
 * 以及 [error] 用来就地回落——失败时弹窗不关，用户不用重新粘贴一遍。
 */
@Composable
private fun ManualCookieDialog(
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit,
) {
    var raw by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var remark by remember { mutableStateOf("") }

    AlertDialog(
        // 核对期间不允许点外面关掉，否则结果没处回落。
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("粘贴饼干") },
        text = {
            Column {
                Text(
                    "可以直接粘贴其他客户端导出的整段内容（形如 {\"cookie\":\"...\",\"name\":\"...\"}），也可以只粘 userhash 的值。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    label = { Text("饼干内容") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6,
                    textStyle = MaterialTheme.typography.bodySmall,
                    enabled = !busy,
                    isError = error != null,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("备注名（选填）") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !busy,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = remark,
                    onValueChange = { remark = it },
                    label = { Text("说明（选填）") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !busy,
                )
                if (error != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (busy) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "正在向服务端核对该口令……",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(raw, name, remark) },
                enabled = raw.isNotBlank() && !busy,
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") }
        },
    )
}

@Composable
private fun EditCookieDialog(
    profile: CookieProfile,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf(profile.name) }
    var remark by remember { mutableStateOf(profile.remark) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑饼干") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("饼干名") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = remark,
                    onValueChange = { remark = it },
                    label = { Text("说明") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(name, remark) }) { Text("保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun ExportCookieDialog(
    profile: CookieProfile,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
) {
    val payload = remember(profile.id) {
        """{"cookie":"${profile.userHash}","name":"${profile.name}"}"""
    }
    var qr by remember(profile.id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(profile.id) {
        qr = generateQrImageBitmap(payload)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties()) {
        Column(
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("导出饼干", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "使用其他客户端扫描即可导入此饼干",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            qr?.let {
                Image(
                    bitmap = it,
                    contentDescription = "饼干二维码",
                    modifier = Modifier.size(230.dp).clip(RoundedCornerShape(8.dp)),
                )
            } ?: CircularProgressIndicator(Modifier.size(28.dp))
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "名字：${profile.name}",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = onCopy, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("复制二维码内容")
            }
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    }
}

/**
 * 从相册图片里识别二维码。
 *
 * 全程在本机用 ZXing 解码，图片不会被上传到任何地方。
 * 解不出来返回 null，由调用方给出「请更换一张」的提示。
 */
private fun decodeQrFromImage(context: android.content.Context, uri: android.net.Uri): String? =
    runCatching {
        val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            android.graphics.BitmapFactory.decodeStream(stream)
        } ?: return null
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val source = com.google.zxing.RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
        val binary = com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(source))
        com.google.zxing.MultiFormatReader().decode(binary).text
    }.getOrNull()
