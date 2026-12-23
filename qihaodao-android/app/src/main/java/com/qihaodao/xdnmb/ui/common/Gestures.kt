package com.qihaodao.xdnmb.ui.common

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput

/**
 * 双击触发 [action]——「长页面双击顶栏回到顶部」用的（1.2.2a）。
 *
 * 为什么不用 `combinedClickable`：这些位置（页面顶部标题行、分段行）里本来就有按钮，
 * `clickable` 会把它们的点击一起吃掉。这里**只关心双击**：
 * `detectTapGestures` 内部用 `awaitFirstDown(requireUnconsumed = true)`，
 * 被子控件消费过的手势根本不会送到这里，所以按钮、开关的点击完全不受影响；
 * 只有落在空白处的双击才会触发。
 *
 * 用 `rememberUpdatedState` 包住 [action]：调用方每次重组都传新 lambda，
 * 若把它当 `pointerInput` 的 key，手势识别会被反复重启，双击永远凑不齐两次。
 */
fun Modifier.onDoubleTap(action: () -> Unit): Modifier = composed {
    val current by rememberUpdatedState(action)
    pointerInput(Unit) {
        detectTapGestures(onDoubleTap = { current() })
    }
}

/**
 * 长按落点是否落在楼号「No.xxxx」上（下一版本 #7.1）。
 *
 * 整条发言上的长按手势同时负责「长按正文其他处弹菜单」与「长按楼号只复制串号」。
 * 子级楼号的点击会先消费按下事件，而父级又必须用 `requireUnconsumed = false` 才能收到
 * 正文里的长按（1.3.6e 修过），所以单靠事件消费分不清这两种长按。
 * 这里用**按下位置**判定：把相对父节点的落点换算到根坐标，再看是否落在楼号的范围内。
 * 落在楼号上时由父级直接复制串号并吞掉后续事件，不弹菜单、也不会补发一次引用点击。
 *
 * [parentBounds] 是整条发言在根坐标系中的范围，[noBounds] 是楼号在根坐标系中的范围，
 * [downPosition] 是相对整条发言的按下位置。任一边界未知时返回 false（沿用弹出菜单的旧行为）。
 */
fun isLongPressOnNo(
    parentBounds: Rect?,
    noBounds: Rect?,
    downPosition: Offset,
): Boolean {
    if (parentBounds == null || noBounds == null) return false
    val x = parentBounds.left + downPosition.x
    val y = parentBounds.top + downPosition.y
    return x >= noBounds.left && x <= noBounds.right && y >= noBounds.top && y <= noBounds.bottom
}
