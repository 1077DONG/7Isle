package com.qihaodao.xdnmb.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ImageNotSupported
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import coil.decode.BitmapFactoryDecoder
import coil.request.ImageRequest
import com.qihaodao.xdnmb.ui.content.LinkAction
import com.qihaodao.xdnmb.ui.content.ParsedContent
import androidx.compose.foundation.text.BasicText

/**
 * 带可点击区的富文本。
 * 引用（>>No.xxxx）和链接需要精确命中，因此自己接管点击事件；
 * [h]…[/h] 区段渲染成小黑条，点一下展开。
 */
@Composable
fun RichText(
    parsed: ParsedContent,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = MaterialTheme.colorScheme.onSurface,
    onAction: (LinkAction) -> Unit = {},
) {
    var layout by remember(parsed) { mutableStateOf<TextLayoutResult?>(null) }
    var revealed by remember(parsed) { mutableStateOf(emptySet<Int>()) }

    val hiddenBg = MaterialTheme.colorScheme.onSurface
    val hiddenFg = MaterialTheme.colorScheme.onSurface

    val display = remember(parsed, revealed, color) {
        buildAnnotatedString {
            append(parsed.text)
            parsed.hiddenRanges.forEachIndexed { i, range ->
                if (i !in revealed) {
                    addStyle(
                        SpanStyle(color = hiddenFg, background = hiddenBg),
                        range.first,
                        (range.last + 1).coerceAtMost(parsed.text.length),
                    )
                }
            }
        }
    }

    val interactive = parsed.clickables.isNotEmpty() || parsed.hiddenRanges.isNotEmpty()

    BasicText(
        text = display,
        style = style.copy(color = color),
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!interactive) Modifier else Modifier.pointerInput(parsed, revealed) {
                    detectTapGestures { position ->
                        val result = layout ?: return@detectTapGestures
                        val offset = result.getOffsetForPosition(position)
                        parsed.clickables
                            .firstOrNull { offset >= it.start && offset < it.end }
                            ?.let { onAction(it.action) }
                            ?: run {
                                val index = parsed.hiddenRanges
                                    .indexOfFirst { offset >= it.first && offset <= it.last }
                                if (index >= 0) {
                                    // 再点一次能盖回黑条，方便重新隐藏
                                    revealed = if (index in revealed) {
                                        revealed - index
                                    } else {
                                        revealed + index
                                    }
                                }
                            }
                    }
                }
            ),
        onTextLayout = { layout = it },
    )
}

/** 图片加载策略，由设置项驱动。 */
enum class ImageLoadMode { NONE, THUMB, FULL }

/** 当前策略。默认缩略图——岛上的原图动辄几 MB，默认拉全图既慢又费流量。 */
val LocalImageLoadMode = androidx.compose.runtime.staticCompositionLocalOf { ImageLoadMode.THUMB }

/**
 * 动图在缩略图尺寸下的「只取首帧」解码器。
 *
 * 背景（2026-10-16 定位）：GIF / WebP 在这里走的是平台的动图解码路径
 * （API 28+ 是 `ImageDecoder` → `AnimatedImageDrawable`），而**平台不给应用任何控制权**——
 * `ImageDecoder.setAllocator` 官方文档写明 "This is ignored for animated drawables"，
 * `filterQuality` 对 `AnimatedImageDrawable` 同样无效（Coil 上游 issue #2939 已确认，
 * 官方修复要到 Android 15 QPR2）。缩略图相对原图动辄上千像素，降采样倍率极大，
 * 于是缩略图上出现大面积噪点。
 *
 * 换成 `BitmapFactoryDecoder` 后，动图只解出**第一帧的静态位图**，
 * 不经过 `AnimatedImageDrawable`，走回正常的缩放采样路径，噪点消失，顺带省电。
 * **只用于缩略图档位**：点开大图与「全图」档位不加这个覆盖，动画照旧。
 */
private val ANIMATED_THUMB_DECODER = BitmapFactoryDecoder.Factory()

/** 是否是动图格式（按地址后缀判断；没有后缀时按静态图处理，行为与改动前一致）。 */
private fun isAnimatedImageUrl(url: String?): Boolean {
    val u = url?.substringBefore('?')?.trim()?.lowercase() ?: return false
    return u.endsWith(".gif") || u.endsWith(".webp")
}

/**
 * 单张配图：默认按缩略图加载，点击看大图。
 *
 * 尺寸上**刻意收小**（需求第 18 条）。以前是铺满整屏宽、最高 400dp：
 * 站的缩略图分辨率本就不高，被拉大后糊成一片，超长图还会撑成一条。
 * 现在限制在 [maxWidth] × [maxHeight] 的框内，**框的比例跟着图片真实比例走**
 * （比例过于极端时夹在 0.62~1.75 之间），超出部分裁掉——「适配显示，不必显示全部」。
 * 列表卡片上的小图走 [ThumbImage]，尺寸不变。
 */
@Composable
fun PostImage(
    url: String?,
    thumbUrl: String?,
    modifier: Modifier = Modifier,
    maxWidth: Int = 240,
    maxHeight: Int = 240,
    onOpen: (String) -> Unit,
    enabled: Boolean = true,
) {
    // 图片策略由设置项决定。这里直接读容器，省得为一个开关层层传参。
    val imageModeIndex by com.qihaodao.xdnmb.XdApp.container()
        .settings.imageModeFlow.collectAsStateWithLifecycle(1)
    val mode = when (imageModeIndex) {
        0 -> ImageLoadMode.NONE
        2 -> ImageLoadMode.FULL
        else -> ImageLoadMode.THUMB
    }
    // 选择「不加载」时连占位块都不出，正文才干净
    if (mode == ImageLoadMode.NONE) return

    if (url.isNullOrBlank() && thumbUrl.isNullOrBlank()) return

    var failed by remember(url, thumbUrl) { mutableStateOf(false) }
    var loading by remember(url, thumbUrl) { mutableStateOf(true) }
    /** 重试计数：换缓存键强制重新拉取，否则 Coil 会直接还回上次的失败结果 */
    var retryNonce by remember(url, thumbUrl) { mutableIntStateOf(0) }
    var ratio by remember(url, thumbUrl) { mutableFloatStateOf(0f) }

    // 尺寸还没回来时先按 4:3 占位，加载完再收敛到真实比例
    val boxRatio = if (ratio <= 0f) 1.35f else ratio.coerceIn(0.62f, 1.75f)

    /**
     * 超长图与超宽图（1.3.6，用户实机反馈「超长图的预览图是一片糊」）。
     *
     * 原来所有图一律 Crop + 居中：1080×9000 的长截图被裁成中间一条竖缝，
     * 宽度只剩一百多像素，等于什么也看不清。现在：
     *  - **竖长图**：按宽度铺满、从**顶部**开始显示，露出的就是真"第一屏"，可读；
     *  - **横长图**同理，从左边开始；
     *  - 两者都加一个「长图」角标，与 GIF 角标同一套写法，让人知道还有下半截。
     * 判断阈值放宽到 1 : 2.85 与 3.4 : 1，只收拾真正的长截图/全景图，普通照片不动。
     */
    val strip = ImageZoomMath.previewStrip(ratio)
    val tallImage = strip == ImageFit.WIDTH
    val wideImage = strip == ImageFit.HEIGHT

    Box(
        modifier
            .widthIn(max = maxWidth.dp)
            .heightIn(max = maxHeight.dp)
            .aspectRatio(boxRatio)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = enabled) {
                // 失败态点击 = 重试（以前写着「点击重试」实际却打开了大图）
                if (failed) {
                    // 失败态点击（1.3.17c）：既重置缩略图重试，也打开大图——
                    // 移动数据下缩略图被省流拦掉时，用户仍能主动看图。
                    failed = false
                    loading = true
                    retryNonce++
                    (url ?: thumbUrl)?.let(onOpen)
                } else {
                    (url ?: thumbUrl)?.let(onOpen)
                }
            },
    ) {
        if (failed) {
            Column(
                Modifier.fillMaxSize().padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    Icons.Rounded.ImageNotSupported,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "图片加载失败，点按重试",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            // 「全图」才去取原图，其余一律走缩略图
            val target = if (mode == ImageLoadMode.FULL) url ?: thumbUrl else thumbUrl ?: url
            // 缩略图档位遇到动图只取首帧（见 ANIMATED_THUMB_DECODER 的说明）
            val staticOnly = mode != ImageLoadMode.FULL && isAnimatedImageUrl(target)
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(target.orEmpty())
                    // 解码结果不同（静帧 vs 动图），内存缓存键必须分开；
                    // 磁盘里存的是同一份原始字节，所以磁盘键保持不变。
                    .memoryCacheKey("${target.orEmpty()}#$retryNonce${if (staticOnly) "#static" else ""}")
                    .diskCacheKey("${target.orEmpty()}#$retryNonce")
                    .crossfade(true)
                    .apply { if (staticOnly) decoderFactory(ANIMATED_THUMB_DECODER) }
                    .build(),
                contentDescription = "配图",
                // 普通图：框的比例已经跟着图片走，Crop 裁掉的只是极端长/宽多出来的边缘。
                // 竖长图按宽度铺满、顶部对齐（露第一屏）；横长图按高度铺满、左对齐。
                contentScale = when {
                    tallImage -> ContentScale.FillWidth
                    wideImage -> ContentScale.FillHeight
                    else -> ContentScale.Crop
                },
                alignment = when {
                    tallImage -> Alignment.TopCenter
                    wideImage -> Alignment.CenterStart
                    else -> Alignment.Center
                },
                modifier = Modifier.fillMaxSize(),
                onLoading = { loading = true },
                onSuccess = { state ->
                    loading = false
                    // Coil 2.x 的 SuccessResult 只暴露 drawable，固有尺寸从这里取
                    val drawable = state.result.drawable
                    val w = drawable.intrinsicWidth
                    val h = drawable.intrinsicHeight
                    if (w > 0 && h > 0) ratio = w.toFloat() / h
                },
                onError = {
                    loading = false
                    failed = true
                },
            )
            if (loading) {
                CircularProgressIndicator(
                    Modifier.align(Alignment.Center).size(22.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
        // GIF 标识（1.2.2b 加，1.3.0a 补到正文配图上）。
        //
        // 原先只加在 ThumbImage（列表卡片的配图），而用户看到的动图在**正文与回应里**，
        // 走的是这个 PostImage —— 所以角标"不生效"。现在两处共用同一个组件。
        // 原图带 .gif 就标，不依赖缩略图地址是否保留后缀。
        if (isGifUrl(url) || isGifUrl(thumbUrl)) {
            GifBadge(Modifier.align(Alignment.BottomEnd).padding(6.dp))
        }
        // 「长图」角标（1.3.6）：与 GIF 角标分开放，两者可能同时出现
        if (tallImage || wideImage) {
            Text(
                text = "长图",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .background(Color(0x99000000), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

/**
 * 动图标记。
 *
 * 缩略图里的动图是**静止**的，而且这是刻意的（见 [ANIMATED_THUMB_DECODER]：
 * 动图解码走 AnimatedImageDrawable，压噪点只能退到首帧）。既然不能让它动，
 * 就必须标出来，否则用户以为图坏了。点开大图仍然会动。
 *
 * 只标 `.gif`：`.webp` 可能是静态图，标成 GIF 属于说谎。
 */
@Composable
private fun GifBadge(modifier: Modifier = Modifier) {
    Text(
        text = "GIF",
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        modifier = modifier
            .background(Color(0x99000000), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

/** 正文里内嵌的图片，竖排展示。尺寸与配图一致，同样收小（第 18 条）。 */
@Composable
fun InlineImages(
    urls: List<String>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (urls.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        urls.forEach { url ->
            PostImage(
                url = url,
                thumbUrl = url,
                maxWidth = 200,
                maxHeight = 200,
                onOpen = onOpen,
            )
        }
    }
}


/** 列表里的缩略图：按原比例完整显示，不裁切。 */
@Composable
fun ThumbImage(
    url: String?,
    modifier: Modifier = Modifier,
    size: Int = 96,
    /**
     * 点缩略图直接看大图（1.3.5，用户要求「时间线/板块首页直接点图片能看大图」）。
     * 为 null 时不可点，保持老行为。
     */
    onClick: (() -> Unit)? = null,
) {
    if (url.isNullOrBlank()) return
    Box(
        modifier
            .size(size.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            // 点击接在裁切之后：涟漪只会出现在圆角里面，不会溢成一个方块
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(url)
                .crossfade(true)
                // 列表小图一律是缩略图档位：动图只取首帧（见 ANIMATED_THUMB_DECODER）
                .apply { if (isAnimatedImageUrl(url)) decoderFactory(ANIMATED_THUMB_DECODER) }
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(2.dp),
        )
        // GIF 标识（见 GifBadge 的说明）
        if (isGifUrl(url)) {
            GifBadge(Modifier.align(Alignment.BottomEnd).padding(4.dp))
        }
    }
}

/** 地址是不是 .gif（与 [isAnimatedImageUrl] 不同：这里只认确定会动的后缀）。 */
private fun isGifUrl(url: String?): Boolean {
    val u = url?.substringBefore('?')?.trim()?.lowercase() ?: return false
    return u.endsWith(".gif")
}
