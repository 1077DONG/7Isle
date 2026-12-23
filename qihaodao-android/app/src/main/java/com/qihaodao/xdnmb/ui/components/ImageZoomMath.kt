package com.qihaodao.xdnmb.ui.components

import kotlin.math.abs

/**
 * 大图在屏幕上怎么摆（1.3.5）。
 *
 * 为什么需要三种而不是「一律缩到最小」：岛上的图有很大一类是**整页截图**，
 * 竖着有五六千像素。一律缩到最小的话，1 倍下整张图挤在屏幕中间，
 * 字小到看不清；而只看「铺满宽度」又会让 16:9 的照片被上下裁掉。
 */
enum class ImageFit {
    /** 整张放进屏幕：宽高都不超出，四周留黑。普通比例的图走这里。 */
    FIT,

    /** 宽度铺满屏幕，高度超出，可上下滑动。竖长图 / 竖屏截图走这里。 */
    WIDTH,

    /** 高度铺满屏幕，宽度超出，可左右滑动。横长图 / 全景图走这里。 */
    HEIGHT,
}

/**
 * 看图的纯数学：怎么摆、能拖多远、缩放时哪个点不动。
 *
 * 单独抽出来是因为这几条既最容易写错、又最难在真机上一遍遍验：
 * 2400×1080、1920×1080、竖屏截图、全景图……每种都要手试。
 * 写成纯函数后可以直接用数字断言（见 CoreLogicTest 的「看图数学」一组）。
 *
 * 坐标约定：图片左上角为原点，`pan` 是图片左上角在视口里的位置，
 * 屏幕坐标 = pan + zoom × 图片坐标（缩放绕原点，不做中心缩放）。
 */
internal object ImageZoomMath {

    /** 长边 / 短边 超过这个比例，就不再「整张放下」，改为窄边铺满。 */
    const val LONG_RATIO = 1.4f

    /**
     * 「这张图的比例几乎等于屏幕」的容差（1.3.6c）。
     *
     * 手机截图 1080×2376 与屏幕 1080×2400 只差 1%，可一旦按「窄边铺满」摆，
     * 差的这二十几像素正好落在最底下 —— 用户看到的就是「下方不完整」。
     * 比例差落在这个范围内时一律整张放下（四周留一点点黑）：
     * 对「就是一张截图」的图来说，完整比铺满重要。
     */
    const val SAME_ASPECT_TOLERANCE = 0.04f

    const val MIN_ZOOM = 1f
    const val MAX_ZOOM = 6f

    /** 双击放大到多少（相对基准尺寸，不是相对原图）。 */
    const val DOUBLE_TAP_ZOOM = 2.5f

    /** 缩放绝对下限：再小就只剩一条缝，没有意义。 */
    const val MIN_ZOOM_OUT = 0.12f

    /**
     * 正文预览里「按首屏显示 + 长图角标」的阈值（1.3.6b）。
     *
     * 手机截图是 9:16 ≈ 0.56，比 0.6 还窄，所以在 0.6 处划一刀就能盖住绝大多数截图；
     * 3:4 的竖拍照片是 0.75，仍然按普通图片整张缩略，不会被当成截图。
     * 横图对称取 1.75（与预览框的夹取上限一致）。
     */
    const val PREVIEW_TALL_RATIO = 0.6f
    const val PREVIEW_WIDE_RATIO = 1.75f

    /**
     * 正文预览该按哪种方式摆：竖长图 [ImageFit.WIDTH]（按宽度显示首屏）、
     * 横长图 [ImageFit.HEIGHT]、其余 [ImageFit.FIT]（整张缩略）。
     */
    fun previewStrip(ratio: Float): ImageFit = when {
        ratio <= 0f -> ImageFit.FIT
        ratio < PREVIEW_TALL_RATIO -> ImageFit.WIDTH
        ratio > PREVIEW_WIDE_RATIO -> ImageFit.HEIGHT
        else -> ImageFit.FIT
    }

    /**
     * 判定「这张图该怎么摆」。
     *
     * 1.3.6 修了两处**凭比例拍脑袋**的毛病（用户实机反馈）：
     *  - 原来只看图片自身长宽比，于是**竖屏里的宽图**（16:9 照片）也被判成「高度铺满」，
     *    整张拉满全屏还被左右裁掉，观感很差。现在要求**图片的长边方向与屏幕的长边方向一致**
     *    才铺满；方向相反一律整张放下。
     *  - 手机不都是同一个比例，所以除方向外仍按图片自身比例判断「够不够长」。
     *
     * 结果：竖屏只有「高 > 宽且够长」的图铺满宽度；横屏只有「宽 > 高且够宽」的图铺满高度。
     * 反过来的一律 [ImageFit.FIT]（整张可见，四周留黑）。
     */
    fun fitFor(imageW: Float, imageH: Float, viewW: Float, viewH: Float): ImageFit {
        if (imageW <= 0f || imageH <= 0f || viewW <= 0f || viewH <= 0f) return ImageFit.FIT
        val imagePortrait = imageH > imageW
        val viewPortrait = viewH > viewW
        // 方向相反：不铺满。竖屏里的宽图、横屏里的竖长图都属于这一类，铺满只会被裁得难受。
        if (imagePortrait != viewPortrait) return ImageFit.FIT
        val ratio = imageW / imageH
        val viewRatio = viewW / viewH
        // 比例几乎等于屏幕（典型的「本机截图」）：整张放下。
        // 这类图按铺满摆时，差的几十像素正好在底部，用户看到的就是「下方不完整」（1.3.6c）。
        if (abs(ratio / viewRatio - 1f) <= SAME_ASPECT_TOLERANCE) return ImageFit.FIT
        return when {
            ratio <= 1f / LONG_RATIO -> ImageFit.WIDTH
            ratio >= LONG_RATIO -> ImageFit.HEIGHT
            else -> ImageFit.FIT
        }
    }

    /**
     * 缩放能缩到多小（1.3.6）。
     *
     * 用户要求「长图也要允许缩小到不铺满」：1080×9000 的长截图铺满宽度后，
     * 想一眼看全只能继续缩。下限取「整张图刚好放进屏幕」的比例
     * `min(viewW/baseW, viewH/baseH)`；普通图本来就整张放下，于是下限正好是 1。
     */
    fun minZoomFor(baseW: Float, baseH: Float, viewW: Float, viewH: Float): Float {
        if (baseW <= 0f || baseH <= 0f || viewW <= 0f || viewH <= 0f) return MIN_ZOOM
        val fitWhole = minOf(viewW / baseW, viewH / baseH)
        return minOf(MIN_ZOOM, fitWhole).coerceAtLeast(MIN_ZOOM_OUT)
    }

    /** 基准缩放：把原图摆进视口后，图片相对原图的比例。 */
    fun baseScale(
        fit: ImageFit,
        imageW: Float,
        imageH: Float,
        viewW: Float,
        viewH: Float,
    ): Float = when (fit) {
        ImageFit.FIT -> minOf(viewW / imageW, viewH / imageH)
        ImageFit.WIDTH -> viewW / imageW
        ImageFit.HEIGHT -> viewH / imageH
    }

    /** 基准尺寸（1 倍、未缩放时占多少屏幕像素）。 */
    fun baseSize(
        fit: ImageFit,
        imageW: Float,
        imageH: Float,
        viewW: Float,
        viewH: Float,
    ): Pair<Float, Float> {
        if (imageW <= 0f || imageH <= 0f || viewW <= 0f || viewH <= 0f) return 0f to 0f
        val s = baseScale(fit, imageW, imageH, viewW, viewH)
        return imageW * s to imageH * s
    }

    /** 某一轴最多能拖多远（内容比视口大出来的部分）。 */
    fun maxPan(baseSize: Float, zoom: Float, viewSize: Float): Float =
        (baseSize * zoom - viewSize).coerceAtLeast(0f)

    /**
     * 提示语该说「往哪个方向滑」：看基准尺寸在**哪一轴**真的超出了视口。
     *
     * 与 [fitFor] 分开的理由见那边的注释：摆放按图片比例，提示按实际溢出。
     * 两边都不溢出时返回 [ImageFit.FIT]，提示语就退回通用那句。
     */
    fun scrollAxisFor(baseW: Float, baseH: Float, viewW: Float, viewH: Float): ImageFit {
        if (baseW <= 0f || baseH <= 0f || viewW <= 0f || viewH <= 0f) return ImageFit.FIT
        val overX = baseW - viewW > 1f
        val overY = baseH - viewH > 1f
        return when {
            overX && !overY -> ImageFit.HEIGHT
            overY && !overX -> ImageFit.WIDTH
            else -> ImageFit.FIT
        }
    }

    /**
     * 把位移夹回合法范围。
     *
     * 内容比视口大：两边都不许露缝（`[-over, 0]`）；
     * 内容比视口小：居中（`(viewSize - content) / 2`）。
     *
     * 老版本没有这一步，于是能把整张图拖出屏幕，再想拖回来时已经不知道图在哪了。
     */
    fun clampPan(pan: Float, baseSize: Float, zoom: Float, viewSize: Float): Float {
        val content = baseSize * zoom
        val over = content - viewSize
        return if (over <= 0.5f) (viewSize - content) / 2f else pan.coerceIn(-over, 0f)
    }

    /**
     * 以屏幕点 `focus` 为不动点把缩放从 [fromZoom] 改到 [toZoom]，返回新的位移。
     *
     * 推导：屏幕坐标 p = pan + zoom × q，要让 q 不变，
     * 即 pan' = p - zoom' × q = p - (p - pan) × zoom'/zoom。
     */
    fun focusPan(pan: Float, focus: Float, fromZoom: Float, toZoom: Float): Float {
        if (fromZoom <= 0f) return pan
        return focus - (focus - pan) * (toZoom / fromZoom)
    }
}
