package com.qihaodao.xdnmb.ui.common

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * 图片网络策略（1.3.16 修正）。
 *
 * 上一版（1.3.14）狠狠咬了自己一口：`wifiOnly` 默认 true 且**没有任何地方同步开关**，
 * 于是移动数据下所有图片被拦、连关掉开关也恢复不了。这一版按三条原则重写：
 *
 * 1. **没同步过就不拦**（`synced` 闸门）：宁可多走一点流量，也不能在未知状态下禁图；
 * 2. **开关实时同步**（MainActivity 用 LaunchedEffect 跟随设置写入）；
 * 3. **看图期间放行**（`setViewerOpen`）：用户打开大图查看器后，整个可见期间都不拦——
 *    他既然点开了，就是明确想看（1.3.17c 起不再用限时窗口）。
 */
object ImageNetPolicy {

    @Volatile
    private var app: Context? = null

    /** 设置里的「仅 Wi-Fi」；**默认 false**，未同步前一律不拦。 */
    @Volatile
    var wifiOnly: Boolean = false

    /** 是否已经从设置里读到过开关值。 */
    @Volatile
    var synced: Boolean = false

    /** 大图查看器是否打开着（1.3.17c）：打开期间一直放行，避免停留超过窗口后被拦。 */
    @Volatile
    private var viewerOpen: Boolean = false

    fun setViewerOpen(open: Boolean) {
        viewerOpen = open
    }

    fun init(context: Context) {
        app = context.applicationContext
    }

    /** 纯函数版判定（1.3.17）：便于单测，避免再次出现“开关没接上”而无人发现。 */
    fun shouldBlock(wifiOnly: Boolean, synced: Boolean, onWifi: Boolean): Boolean =
        synced && wifiOnly && !onWifi

    /** 此刻是否应当拦下图片请求。 */
    fun blocked(): Boolean {
        if (viewerOpen) return false
        return shouldBlock(wifiOnly, synced, onWifi())
    }

    private fun onWifi(): Boolean {
        val cm = app?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val caps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) } ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            // VPN 下底层可能是 Wi-Fi，按"不拦"处理，避免误判成移动数据
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }
}
