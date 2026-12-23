package com.qihaodao.xdnmb.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ImageNotSupported
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.qihaodao.xdnmb.ui.common.LocalAppDarkTheme
import com.qihaodao.xdnmb.ui.common.applySystemBarIconAppearance
import com.qihaodao.xdnmb.ui.common.findActivity
import com.qihaodao.xdnmb.ui.common.saveImageToGallery
import com.qihaodao.xdnmb.ui.common.shareImage
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 大图里「保存到相册」的进度。
 *
 * 为什么必须画在看图这一层里：看图是盖住整个窗口的黑色覆盖层，应用层的提示
 * （Snackbar / Toast）在它下面，用户只会觉得「点了保存什么也没发生」。
 * 所以进度由调用方持有、由这一层自己渲染。
 */
data class ImageSaveNotice(
    val text: String,
    val failed: Boolean = false,
    val busy: Boolean = false,
)

/**
 * 「点开一张图」的统一入口（1.3.5）。
 *
 * 列表卡片里的缩略图、引用小窗里的配图都只需要「能打开」，
 * 但它们分散在好几层 Composable 里，逐层加参数会把 ThreadCard/FeedRow
 * 的签名越拖越长。用 CompositionLocal 提供一个动作，由 AppRoot 统一实现。
 */
val LocalOpenImage = staticCompositionLocalOf<(String) -> Unit> { {} }

/**
 * 「按一组图打开第几张」（1.3.6c）。
 *
 * 串内看图要能左右翻同一串的图，但看图宿主只应有一份 —— 挂在 AppRoot，
 * 才能保证覆盖层真的盖住状态栏（页面自己所在的 Scaffold 已经让过位了）。
 * 所以串详情页通过这个 CompositionLocal 把「整串图片 + 起始下标」交给最外层。
 */
val LocalOpenImageAt = staticCompositionLocalOf<(List<String>, Int) -> Unit> { { _, _ -> } }

/** 谁被打开了。放在 AppRoot 一层，任何页面都能开。 */
class ImageViewerState {
    var urls by mutableStateOf<List<String>>(emptyList())
        private set
    var startIndex by mutableIntStateOf(0)
        private set

    val visible: Boolean get() = urls.isNotEmpty()

    /** 只打开这一张（列表缩略图、引用小窗）。 */
    fun openOne(url: String) {
        if (url.isBlank()) return
        urls = listOf(url)
        startIndex = 0
    }

    /** 打开一串里的第几张（串内图片连续浏览）。 */
    fun open(urls: List<String>, index: Int) {
        val clean = urls.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        this.urls = clean
        startIndex = index.coerceIn(0, clean.lastIndex)
    }

    fun close() {
        urls = emptyList()
        startIndex = 0
    }
}

/**
 * 看图宿主：状态、保存到相册、复制地址都在这里，
 * 页面只要 `LocalOpenImage.current(url)` 就能看图。
 */
@Composable
fun ImageViewerHost(
    state: ImageViewerState,
    onToast: (String) -> Unit,
) {
    if (!state.visible) return
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var notice by remember { mutableStateOf<ImageSaveNotice?>(null) }
    var pendingUrl by remember { mutableStateOf<String?>(null) }

    // 看图是纯黑底，状态栏图标必须临时转白；关掉后按应用实际主题还原（1.3.6d）。
    // 之前是 Dialog 窗口，图标颜色跟着对话框走；改成覆盖层之后就和主窗口共用状态栏了。
    val appDark = LocalAppDarkTheme.current
    DisposableEffect(Unit) {
        val window = context.findActivity()?.window
        if (window == null) {
            onDispose { }
        } else {
            applySystemBarIconAppearance(window, dark = true)
            onDispose { applySystemBarIconAppearance(window, dark = appDark) }
        }
    }

    fun save(url: String) {
        scope.launch {
            notice = ImageSaveNotice("正在保存图片…", busy = true)
            val error = saveImageToGallery(context, url)
            notice = ImageSaveNotice(
                text = error ?: "已保存到系统相册「图片 › QiHaoDao」",
                failed = error != null,
            )
            onToast(error ?: "已保存到系统相册「图片 › QiHaoDao」")
        }
    }

    // Android 9 及以下写相册要存储权限；10 起走 MediaStore，无需打扰用户
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val url = pendingUrl
        pendingUrl = null
        if (granted && url != null) save(url)
        else if (!granted) {
            // 大图是独立窗口，应用层的 toast 会被它整块盖住，只在屏幕外响一声没人看得见。
            // 与保存失败同一条路：进度条那里显示原因（1.3.5d 修）。
            notice = ImageSaveNotice("未获得存储权限，无法保存到相册", failed = true)
        }
    }

    val saveOrRequest: (String) -> Unit = { url ->
        val need = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) != PackageManager.PERMISSION_GRANTED
        if (need) {
            pendingUrl = url
            permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            save(url)
        }
    }

    FullScreenImageViewer(
        urls = state.urls,
        startIndex = state.startIndex,
        onClose = {
            state.close()
            notice = null
        },
        onCopyLink = {
            clipboard.setText(AnnotatedString(it))
            onToast("已复制图片地址")
        },
        onSave = saveOrRequest,
        onShare = { url ->
            scope.launch {
                notice = ImageSaveNotice("正在准备分享…", busy = true)
                val error = shareImage(context, url)
                notice = if (error == null) null else ImageSaveNotice(error, failed = true)
                if (error != null) onToast(error)
            }
        },
        saveNotice = notice,
    )
}

/**
 * 全屏看图：双指缩放 + 拖动，左右滑动可切换同一串里的其它图片。
 *
 * 1.3.0a：原先只接收一张图，看完一张要关掉再点下一张。
 * 现在接收整串的图片列表（串首 + 各条回应，配图与正文内嵌图都算），
 * 左右滑即可连续浏览，顶部显示「3 / 12」。
 *
 * 1.3.5 重写了绘制与手势（用户反馈「双指放大后滑动异常缓慢」「竖屏截图看不到底」
 * 「长截图没法看」）：
 *  - 绘制改成 Canvas 里画（不再用 Modifier.graphicsLayer 撑一张整图大小的图层），
 *    缩放/位移只在**绘制阶段**读状态，触摸时不再触发重组；
 *  - 长图（长边/短边 > [ImageZoomMath.LONG_RATIO]）按「窄边铺满」摆，长边滑动看；
 *  - 位移有边界、有松手惯性，缩放以**两指中点 / 双击点**为准。
 */
@Composable
fun FullScreenImageViewer(
    urls: List<String>,
    startIndex: Int,
    onClose: () -> Unit,
    onCopyLink: (String) -> Unit,
    onSave: ((String) -> Unit)? = null,
    /** 分享这张图（1.3.5b）。为 null 时不显示按钮。 */
    onShare: ((String) -> Unit)? = null,
    /** 保存进度：非 null 时在看图底部展示（[ImageSaveNotice.failed] 决定用警告色）。 */
    saveNotice: ImageSaveNotice? = null,
) {
    // 用户主动看图（1.3.17c）：整个查看器可见期间都放行，不再用 8 秒窗口——
    // 停留久一点再翻页也不会突然被拦。
    androidx.compose.runtime.DisposableEffect(Unit) {
        com.qihaodao.xdnmb.ui.common.ImageNetPolicy.setViewerOpen(true)
        onDispose { com.qihaodao.xdnmb.ui.common.ImageNetPolicy.setViewerOpen(false) }
    }
    if (urls.isEmpty()) return
    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, urls.lastIndex),
        pageCount = { urls.size },
    )
    /**
     * 当前被放大的页。放大后横向拖动应当是平移图片，不能让 pager 翻页，
     * 否则「捏大想看细节」会变成「翻到下一张」。
     */
    var zoomedPage by remember { mutableStateOf<Int?>(null) }
    /** 当前这一页的摆法（决定底部提示语：竖长图上下滑、横长图左右滑）。 */
    var fitPage by remember { mutableStateOf(ImageFit.FIT) }
    /** 当前缩放与这一页的缩放下限：判断「是不是已经缩到全览」（1.3.6）。 */
    var zoomNow by remember { mutableFloatStateOf(1f) }
    var minZoomNow by remember { mutableFloatStateOf(1f) }
    val atMinZoom = minZoomNow < 0.999f && zoomNow <= minZoomNow + 0.005f
    val currentUrl = urls.getOrElse(pagerState.currentPage) { urls.first() }

    LaunchedEffect(pagerState.currentPage) {
        // 换页时提示语跟着换：上一页是长图，不代表这一页也是
        fitPage = ImageFit.FIT
        zoomNow = 1f
        minZoomNow = 1f
        if (zoomedPage != pagerState.currentPage) zoomedPage = null
    }

    /*
     * 1.3.6c：**不再用 Dialog 承载**。
     *
     * 对话框是系统单独给的一个窗口，Android 会把它限制在状态栏与手势条以内；
     * 在窗口内部加 statusBars/navigationBarsPadding 也拿不到真实 inset（读出来是 0），
     * 于是「恰好一屏的图被切掉一条」「底部提示被手势条吃掉」「条款按钮被裁」这三件事
     * 怎么调 padding 都好不了。改成同一棵视图树里的全屏覆盖层之后，
     * 
avigationBarsPadding() 与 statusBarsPadding() 读到的就是真实安全区。
     *
     * 调用方必须把它放在父 Box 的**最后一个**子项（AppRoot 与串详情页都已如此）。
     */
    BackHandler(enabled = true) { onClose() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B0B))
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onClose() })
            },
    ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                ZoomableImage(
                    url = urls[page],
                    onZoomChanged = { value, minZoom ->
                        zoomNow = value
                        minZoomNow = minZoom
                        // 「放大到需要平移」才算占用横向手势；缩到全览时应交还给 pager 翻页
                        if (value > minZoom + 0.005f) {
                            zoomedPage = page
                        } else if (zoomedPage == page) {
                            zoomedPage = null
                        }
                    },
                    onFit = { fit ->
                        if (page == pagerState.currentPage) fitPage = fit
                    },
                    // 图片自己判「单击还是双击」，关窗也由它回调。
                    // 外层那个「点空白关闭」只负责图片之外的黑边（1.3.1f 修）。
                    onSingleTap = onClose,
                )
            }

            // 序号只在多张时显示：一张图写「1 / 1」是噪音
            if (urls.size > 1) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${urls.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(12.dp)
                        .background(Color(0x66000000), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }

            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    // 窗口现在顶到状态栏底下（decorFitsSystemWindows = false），工具条得自己让位
                    .statusBarsPadding()
                    .padding(8.dp)
                    .background(Color(0x66000000), RoundedCornerShape(20.dp))
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { onCopyLink(currentUrl) }) {
                    Icon(Icons.Rounded.ContentCopy, "复制图片地址", tint = Color.White)
                }
                if (onShare != null) {
                    IconButton(
                        onClick = { onShare(currentUrl) },
                        enabled = saveNotice?.busy != true,
                    ) {
                        Icon(Icons.Rounded.Share, "分享图片", tint = Color.White)
                    }
                }
                if (onSave != null) {
                    IconButton(onClick = { onSave(currentUrl) }, enabled = saveNotice?.busy != true) {
                        if (saveNotice?.busy == true) {
                            CircularProgressIndicator(
                                Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                        } else {
                            Icon(Icons.Rounded.Download, "保存", tint = Color.White)
                        }
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, "关闭", tint = Color.White)
                }
            }

            // 保存进度就地显示：大图是独立窗口，应用层提示进不来（见 ImageSaveNotice）
            saveNotice?.let { notice ->
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 62.dp)
                        .background(Color(0x99000000), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (notice.busy) {
                        CircularProgressIndicator(
                            Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        notice.text,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (notice.failed) Color(0xFFFF8A80) else Color(0xFFB9F6CA),
                    )
                }
            }

            // 提示语加一层底衬（1.3.6）：纯白小字压在图上，遇到亮色图就看不见了，
            // 用户反馈「没有任何长图提示」多半是撞上了这种情况。底部再让出导航栏高度。
            Text(
                text = when {
                    atMinZoom -> "全览：双击放大 · 点一下关闭"
                    zoomedPage == pagerState.currentPage -> "已放大：拖动查看 · 双击缩小"
                    fitPage == ImageFit.WIDTH -> "长图：上下滑动 · 双指可缩小到全览 · 点一下关闭"
                    fitPage == ImageFit.HEIGHT -> "长图：左右滑动 · 双指可缩小到全览 · 点一下关闭"
                    urls.size > 1 -> "双击放大 · 左右滑动切换 · 点一下关闭"
                    else -> "双击放大 · 点一下关闭"
                },
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xE6FFFFFF),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp)
                    .background(Color(0x99000000), RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            )
    }
}

/**
 * 一次「轻点」的上限时长，以及两下之间的最大间隔（1.3.1f）。
 *
 * 320ms 与系统双击超时同量级：太短会让双击变成两次单击，太长会让「点一下关闭」
 * 显得迟钝。单击要等满这个间隔才执行，这是双击与单击共存必须付的代价。
 */
private const val TAP_MAX_DURATION_MS = 280
private const val DOUBLE_TAP_GAP_MS = 320

/** 松手惯性走多远（秒）：只用来给「甩一下」一点余味，不求物理精确。 */
private const val FLING_HORIZON_SECONDS = 0.22f

/**
 * 一张图的缩放与位移状态。
 *
 * 全部字段都是 Compose 状态，但**只在绘制阶段读**（见 [ZoomableImage] 里的 Canvas）：
 * 触摸时只写状态、不碰组合，所以 1.3.5 之前「每个触摸事件都重组、重建 ImageRequest」
 * 导致的卡顿不会再出现。
 */
private class ImageViewState {

    /** 原图尺寸（px）。Coil 给的是原图档位，未经采样。 */
    var imageW by mutableIntStateOf(0)
        private set
    var imageH by mutableIntStateOf(0)
        private set

    /** 基准尺寸（1 倍时占多少屏幕像素）。 */
    var baseW by mutableFloatStateOf(0f)
        private set
    var baseH by mutableFloatStateOf(0f)
        private set

    var viewW by mutableFloatStateOf(0f)
        private set
    var viewH by mutableFloatStateOf(0f)
        private set

    var fit by mutableStateOf(ImageFit.FIT)
        private set

    var zoom by mutableFloatStateOf(1f)
        private set
    var panX by mutableFloatStateOf(0f)
        private set
    var panY by mutableFloatStateOf(0f)
        private set

    val ready: Boolean get() = baseW > 0f && baseH > 0f

    /** 能缩到多小：长图可以缩到「整张全览」，普通图就是 1（1.3.6）。 */
    val minZoom: Float
        get() = if (ready) ImageZoomMath.minZoomFor(baseW, baseH, viewW, viewH) else ImageZoomMath.MIN_ZOOM

    /**
     * 底部提示语该说什么：按**这一个轴到底有没有多余内容**决定，而不是按图片比例。
     *
     * 16:9 的照片比例上算「宽图」，但在 2400×1080 的手机上两边都不溢出，
     * 那时提示语必须是通用那句（不然写着「上下滑动看全」却滑不动）。
     */
    val scrollAxis: ImageFit
        get() = if (ready) ImageZoomMath.scrollAxisFor(baseW, baseH, viewW, viewH) else ImageFit.FIT

    fun onViewport(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        val first = viewW <= 0f || viewH <= 0f
        viewW = w
        viewH = h
        if (imageW > 0 && imageH > 0) relayout(resetPan = first)
    }

    fun onImage(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        if (imageW == w && imageH == h && ready) return
        imageW = w
        imageH = h
        relayout(resetPan = true)
    }

    private fun relayout(resetPan: Boolean) {
        if (viewW <= 0f || viewH <= 0f) return
        fit = ImageZoomMath.fitFor(imageW.toFloat(), imageH.toFloat(), viewW, viewH)
        val (bw, bh) = ImageZoomMath.baseSize(
            fit,
            imageW.toFloat(),
            imageH.toFloat(),
            viewW,
            viewH,
        )
        baseW = bw
        baseH = bh
        if (resetPan) {
            zoom = ImageZoomMath.MIN_ZOOM
            // 长图从**顶上**开始看，不从中间开始：截图要读的就是下面那些字
            panX = ImageZoomMath.clampPan(0f, baseW, zoom, viewW)
            panY = ImageZoomMath.clampPan(0f, baseH, zoom, viewH)
        } else {
            // 视口变了（旋转、分屏）下限也跟着变：不夹一下会停在「比允许的最小还小」的比例上，
            // 之后再捏合就得先把它拉回来才动（1.3.6b）
            zoom = zoom.coerceIn(minZoom, ImageZoomMath.MAX_ZOOM)
            panX = ImageZoomMath.clampPan(panX, baseW, zoom, viewW)
            panY = ImageZoomMath.clampPan(panY, baseH, zoom, viewH)
        }
    }

    /** 以屏幕点 [focus] 为中点缩放，返回新 zoom。 */
    fun zoomAround(factor: Float, focusX: Float, focusY: Float): Float {
        if (!ready) return zoom
        val target = (zoom * factor).coerceIn(minZoom, ImageZoomMath.MAX_ZOOM)
        if (target == zoom) return zoom
        panX = ImageZoomMath.clampPan(
            ImageZoomMath.focusPan(panX, focusX, zoom, target),
            baseW,
            target,
            viewW,
        )
        panY = ImageZoomMath.clampPan(
            ImageZoomMath.focusPan(panY, focusY, zoom, target),
            baseH,
            target,
            viewH,
        )
        zoom = target
        return zoom
    }

    /** 拖动。返回是否真的动了（决定要不要消费事件、要不要让 pager 接手）。 */
    fun panBy(dx: Float, dy: Float): Boolean {
        if (!ready) return false
        val nx = ImageZoomMath.clampPan(panX + dx, baseW, zoom, viewW)
        val ny = ImageZoomMath.clampPan(panY + dy, baseH, zoom, viewH)
        val moved = abs(nx - panX) > 0.01f || abs(ny - panY) > 0.01f
        panX = nx
        panY = ny
        return moved
    }

    /**
     * 单指在这个方向上该不该由图片接管（1 倍时）。
     *
     * 只有溢出的一侧才接管：竖长图接管上下、横长图接管左右，
     * 另一个方向仍然交给 pager 翻页 —— 「放大后翻不动页」和
     * 「1.3.0b 之前左右滑不动」是同一类毛病的两面。
     */
    fun owns(dx: Float, dy: Float): Boolean {
        if (!ready) return false
        if (zoom > minZoom + 0.001f) return true
        val overX = ImageZoomMath.maxPan(baseW, zoom, viewW) > 1f
        val overY = ImageZoomMath.maxPan(baseH, zoom, viewH) > 1f
        return when {
            overX && !overY -> abs(dx) >= abs(dy)
            overY && !overX -> abs(dy) >= abs(dx)
            overX && overY -> true
            else -> false
        }
    }

    suspend fun animateZoomTo(target: Float, focus: Offset) {
        if (!ready) return
        val from = zoom
        val fromX = panX
        val fromY = panY
        val to = target.coerceIn(minZoom, ImageZoomMath.MAX_ZOOM)
        if (abs(to - from) < 0.001f) return
        animate(from, to, animationSpec = tween(durationMillis = 220)) { value, _ ->
            zoom = value
            val k = if (from > 0f) value / from else 1f
            panX = ImageZoomMath.clampPan(
                focus.x - (focus.x - fromX) * k,
                baseW,
                value,
                viewW,
            )
            panY = ImageZoomMath.clampPan(
                focus.y - (focus.y - fromY) * k,
                baseH,
                value,
                viewH,
            )
        }
    }

    suspend fun flingBy(vx: Float, vy: Float) {
        if (!ready) return
        // 只放大后才需要惯性；1 倍时本来就整张在屏幕里
        if (zoom <= minZoom + 0.001f) return
        val tx = ImageZoomMath.clampPan(
            panX + vx * FLING_HORIZON_SECONDS,
            baseW,
            zoom,
            viewW,
        )
        val ty = ImageZoomMath.clampPan(
            panY + vy * FLING_HORIZON_SECONDS,
            baseH,
            zoom,
            viewH,
        )
        if (abs(tx - panX) < 1f && abs(ty - panY) < 1f) return
        animate(
            Offset.VectorConverter,
            Offset(panX, panY),
            Offset(tx, ty),
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        ) { value, _ ->
            panX = value.x
            panY = value.y
        }
    }
}

/**
 * 大图里的一张图：双指缩放 + 拖动，加载失败与重试自己管。
 *
 * 每张图各自持有状态（`remember(url)`），翻回上一张时不会带着
 * 上一张的缩放与位移。
 *
 * 绘制用 [Canvas] + `drawImage(dstSize = 基准尺寸)`：
 * 如果像老版本那样把一整张 1080×9000 的图直接铺成一个 Composable，
 * 它会被当成一个两万像素高的图层去申请显存，长截图一开就崩。
 */
@Composable
private fun ZoomableImage(
    url: String,
    onZoomChanged: (Float, Float) -> Unit,
    /** 摆法变了就通知外层（底部提示语跟着换：竖长图上下滑、横长图左右滑）。 */
    onFit: (ImageFit) -> Unit,
    /** 单击（且不是双击的第一下）。大图里用来关闭。 */
    onSingleTap: () -> Unit = {},
) {
    val state = remember(url) { ImageViewState() }
    var failed by remember(url) { mutableStateOf(false) }
    /**
     * 0 = 按原图交给 Coil（默认）；
     * 撞到内存不足时降到 1600 长边再试一次（1.3.0a）。
     */
    var downscaleTo by remember(url) { mutableIntStateOf(0) }
    var retryNonce by remember(url) { mutableIntStateOf(0) }

    val scope = rememberCoroutineScope()
    /** 正在跑的缩放/惯性动画：新手势按下就取消，免得和手指抢。 */
    var animation by remember(url) { mutableStateOf<Job?>(null) }
    val context = LocalContext.current

    val request = remember(url, retryNonce, downscaleTo) {
        ImageRequest.Builder(context)
            .data(url)
            .apply {
                if (downscaleTo > 0) size(downscaleTo, downscaleTo)
                // 看大图就该给原图档位：按视口解码再放大会糊，长截图更是读不了字
                else size(coil.size.Size.ORIGINAL)
            }
            .memoryCacheKey("$url#full#$downscaleTo")
            .diskCacheKey("$url#full")
            .crossfade(true)
            .build()
    }
    val painter = rememberAsyncImagePainter(request)
    val painterState = painter.state

    // 拿到原图尺寸后才能算「铺满哪一边」，之前先按视口适配画着
    LaunchedEffect(painterState) {
        if (painterState is AsyncImagePainter.State.Success) {
            val w = painter.intrinsicSize.width.toFloat()
            val h = painter.intrinsicSize.height.toFloat()
            if (w > 0f && h > 0f) {
                state.onImage(w.roundToInt(), h.roundToInt())
                onFit(state.scrollAxis)
            }
        }
    }

    /**
     * 手势（1.3.0b 起手写，1.3.5 改成「按方向让位 + 边界与惯性」）：
     *
     * 老版本用 `Modifier.transformable`，一过触摸阈值就无条件消费所有位移，
     * 于是 pager 收不到横向拖动（「序号 n / N 显示着，但左右滑不动」）。
     * 现在：双指、或已放大、或单指沿**有溢出的那一轴**拖动时才接管并消费；
     * 其余情况一律不消费，交给 pager 翻页。
     *
     * 边界处理还兼了一件事：已经拖到图片边缘、继续往同一方向推时不再消费，
     * 于是这一下会落到 pager 上 —— 横长图在 1 倍下也能翻到下一张。
     */
    val gestureModifier = Modifier.pointerInput(url) {
        var lastTapAt = 0L
        var pendingTap: Job? = null
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            animation?.cancel()
            pendingTap?.cancel()
            pendingTap = null
            val tracker = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
            var moved = false
            var owned = false
            var lastUpTime = down.uptimeMillis
            var tapEndedCleanly = false
            while (true) {
                val event = awaitPointerEvent()
                val pressed = event.changes.count { it.pressed }
                lastUpTime = event.changes.firstOrNull()?.uptimeMillis ?: lastUpTime
                event.changes.firstOrNull()?.let { tracker.addPosition(it.uptimeMillis, it.position) }
                if (pressed == 0) {
                    // 轻点由这张图自己结算（见下面的双击判定），所以抬手要**吃掉**：
                    // 外层的「点空白关闭」是 detectTapGestures，它看到未消费的抬手就会
                    // 关窗 —— 那样第一次轻点就把窗口关掉，双击永远用不出来。
                    tapEndedCleanly =
                        !moved && !owned && lastUpTime - down.uptimeMillis < TAP_MAX_DURATION_MS
                    if (tapEndedCleanly) event.changes.forEach { it.consume() }
                    break
                }
                if (!moved) {
                    val travelled = (event.changes.first().position - down.position).getDistance()
                    if (travelled > viewConfiguration.touchSlop) moved = true
                }
                // 接管判定：双指一律接管；单指看方向与溢出
                if (!owned) {
                    owned = when {
                        pressed >= 2 -> true
                        state.zoom > state.minZoom + 0.001f -> true
                        moved -> {
                            val pan = event.calculatePan()
                            state.owns(pan.x, pan.y)
                        }
                        else -> false
                    }
                }
                if (!owned) continue

                // 双指一旦落下就吃掉事件，免得 pager 以为是翻页
                var consumed = pressed >= 2
                val zoomChange = event.calculateZoom()
                if (zoomChange != 1f && zoomChange.isFinite()) {
                    val centroid = event.calculateCentroid(useCurrent = true)
                    val newZoom = state.zoomAround(zoomChange, centroid.x, centroid.y)
                    onZoomChanged(newZoom, state.minZoom)
                    consumed = true
                }
                val pan = event.calculatePan()
                if (pan != Offset.Zero) {
                    // 拖到边界就没得动了：这时不消费，剩下的位移让 pager 用
                    consumed = state.panBy(pan.x, pan.y) || consumed
                }
                if (consumed) event.changes.forEach { it.consume() }
            }

            if (tapEndedCleanly && lastTapAt != 0L && lastUpTime - lastTapAt < DOUBLE_TAP_GAP_MS) {
                // 第二下：这才是双击。以**落点**为中点，想看的东西往往就在手指底下。
                lastTapAt = 0L
                pendingTap?.cancel()
                pendingTap = null
                val focus = down.position
                // 双击的方向按**当前处在哪个区间**决定（1.3.6b）：
                // 放大中 → 全览；缩到 1 倍以下 → 回到铺满；正好铺满且是长图 → 全览；
                // 普通图（minZoom 就是 1）→ 放大。
                // 之前写成「zoom > minZoom 就回全览」，于是从 0.6 倍双击会**继续缩小**，方向是反的。
                val target = when {
                    state.zoom > 1.005f -> state.minZoom
                    state.zoom < 0.995f -> ImageZoomMath.MIN_ZOOM
                    state.minZoom < 0.999f -> state.minZoom
                    else -> state.zoom * ImageZoomMath.DOUBLE_TAP_ZOOM
                }
                animation = scope.launch {
                    state.animateZoomTo(target, focus)
                    onZoomChanged(state.zoom, state.minZoom)
                }
            } else if (tapEndedCleanly) {
                // 第一下：先记下来，等一个双击间隔。期间没有第二下才算单击。
                lastTapAt = lastUpTime
                val stamp = lastUpTime
                pendingTap = scope.launch {
                    delay(DOUBLE_TAP_GAP_MS.toLong())
                    if (lastTapAt == stamp) {
                        lastTapAt = 0L
                        onSingleTap()
                    }
                }
            } else if (owned) {
                val velocity = tracker.calculateVelocity()
                animation = scope.launch { state.flingBy(velocity.x, velocity.y) }
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { size ->
                state.onViewport(size.width.toFloat(), size.height.toFloat())
                onFit(state.scrollAxis)
            }
            .then(gestureModifier),
    ) {
        // 只在绘制阶段读缩放/位移：触摸不再触发重组（1.3.5 手感的根因就在这里）
        Canvas(Modifier.fillMaxSize()) {
            if (!state.ready) return@Canvas
            withTransform({
                translate(state.panX, state.panY)
                scale(state.zoom, state.zoom, pivot = Offset.Zero)
            }) {
                // Painter.draw(size)：按基准尺寸画，缩放/位移由上面的 transform 负责
                val w = state.baseW
                val h = state.baseH
                if (w > 0f && h > 0f) {
                    with(painter) { draw(Size(w, h)) }
                }
            }
        }

        when {
            failed -> Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Rounded.ImageNotSupported,
                    contentDescription = null,
                    tint = Color(0x99FFFFFF),
                    modifier = Modifier.size(36.dp),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "图片加载失败",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xCCFFFFFF),
                )
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = {
                    failed = false
                    retryNonce++
                }) { Text("重试") }
            }

            painterState is AsyncImagePainter.State.Loading ||
                painterState is AsyncImagePainter.State.Empty -> Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(
                    Modifier.size(28.dp),
                    strokeWidth = 2.dp,
                    color = Color(0xCCFFFFFF),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "正在加载图片…",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0x99FFFFFF),
                )
            }

            painterState is AsyncImagePainter.State.Error -> LaunchedEffect(painterState) {
                // 内存不足时**降一档再试一次**，而不是直接报失败（1.3.0a）。
                // OutOfMemoryError 不是 Exception，Coil 也只是把它塞进 ErrorResult。
                val throwable = (painterState as? AsyncImagePainter.State.Error)?.result?.throwable
                if (throwable is OutOfMemoryError && downscaleTo == 0) {
                    downscaleTo = 1600
                    retryNonce++
                } else {
                    failed = true
                }
            }
        }
    }
}
