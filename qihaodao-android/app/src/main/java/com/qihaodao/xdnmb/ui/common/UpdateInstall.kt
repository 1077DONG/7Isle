package com.qihaodao.xdnmb.ui.common

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.security.MessageDigest

/**
 * 应用内更新包的校验与系统安装（1.3.22）。
 *
 * 安全底线：只接受 HTTPS GitHub 来源、必须通过清单里的 SHA-256 / 大小校验，
 * 并在调起安装器前确认 APK 签名与当前已安装应用一致。任何一项不符都删除文件、
 * 不进入安装；Android 不允许普通应用静默覆盖安装，最终一定由系统安装器让用户确认。
 */
object UpdateInstall {
    const val UPDATE_DIR = "updates"

    /** 当前已安装应用的版本（用于从系统安装器返回后判断是否已经装上新版）。 */
    data class InstalledAppVersion(val versionCode: Long, val versionName: String?)

    enum class InstallerReturnOutcome { INSTALLED, CANCELED_READY, INVALID_PACKAGE }

    /**
     * 从系统安装器返回后的纯决策（1.3.24）：已安装目标或更高版本 → INSTALLED；
     * 仍是旧版本且安装包复核失败 → INVALID_PACKAGE；仍是旧版本且文件仍有效 → CANCELED_READY。
     */
    fun decideInstallerReturn(
        installedVersionCode: Long?,
        installedVersionName: String?,
        targetVersionCode: Int?,
        targetVersionName: String,
        archiveError: String?,
    ): InstallerReturnOutcome {
        val installedNow = installedVersionCode != null && if (targetVersionCode != null) {
            installedVersionCode >= targetVersionCode.toLong()
        } else {
            installedVersionName == targetVersionName
        }
        return when {
            installedNow -> InstallerReturnOutcome.INSTALLED
            archiveError != null -> InstallerReturnOutcome.INVALID_PACKAGE
            else -> InstallerReturnOutcome.CANCELED_READY
        }
    }

    fun updateDir(context: Context): File = File(context.cacheDir, UPDATE_DIR).apply { mkdirs() }

    @Suppress("DEPRECATION")
    fun installedVersion(context: Context): InstalledAppVersion? {
        val info = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull() ?: return null
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        return InstalledAppVersion(code, info.versionName)
    }

    private fun hex(bytes: ByteArray): String =
        bytes.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

    fun sha256Hex(bytes: ByteArray): String =
        hex(MessageDigest.getInstance("SHA-256").digest(bytes))

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return hex(digest.digest())
    }

    /** 校验大小和 SHA-256；通过返回 null，否则返回给用户看的失败原因。 */
    fun verifyFile(
        file: File,
        expectedSha256: String?,
        expectedSize: Long?,
        digest: (File) -> String = { sha256Hex(it) },
    ): String? = try {
        if (!file.isFile) {
            "下载文件不存在"
        } else if (expectedSize != null && file.length() != expectedSize) {
            "文件大小不符（期望 $expectedSize，实际 ${file.length()}）"
        } else {
            val expected = expectedSha256?.trim()?.lowercase().orEmpty()
            if (expected.length != 64) {
                "更新清单缺少有效的 SHA-256"
            } else if (digest(file) != expected) {
                "SHA-256 校验失败"
            } else {
                null
            }
        }
    } catch (e: Exception) {
        // 缓存被系统清理 / 权限异常 / 文件损坏：转成错误文本，绝不让读取异常逃到主协程
        // 造成冷启动崩溃循环（1.3.26 审核 P2-2）。
        "读取安装包失败：${e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName}"
    }

    /** 不读取外部来源签名作为信任根，只和当前已安装应用的签名做精确比对。 */
    @Suppress("DEPRECATION")
    fun verifySignerMatchesCurrent(context: Context, archive: File): Boolean {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val installed: PackageInfo? = runCatching { pm.getPackageInfo(context.packageName, flags) }.getOrNull()
        val candidate: PackageInfo? = runCatching { pm.getPackageArchiveInfo(archive.absolutePath, flags) }.getOrNull()
        val installedDigests = digestSet(installed)
        val candidateDigests = digestSet(candidate)
        return installedDigests.isNotEmpty() && installedDigests == candidateDigests
    }

    /**
     * 1.3.23：把安装包身份和签名一起绑定到清单/当前应用。
     *
     * 不仅比对签名，还要求包名就是当前应用、versionCode / versionName 与清单（有 code 时）
     * 完全一致，并且目标 versionCode 严格高于已安装版本；防止签名正确但同包名的旧包/异版本包
     * 被误当成更新。通过返回 null，否则返回给用户看的失败原因。
     */
    @Suppress("DEPRECATION")
    fun verifyUpdatePackage(
        context: Context,
        archive: File,
        expectedVersionCode: Int?,
        expectedVersionName: String,
    ): String? {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val installed: PackageInfo = runCatching {
            pm.getPackageInfo(context.packageName, 0)
        }.getOrNull() ?: return "无法读取当前应用版本"
        val candidate: PackageInfo = runCatching {
            pm.getPackageArchiveInfo(archive.absolutePath, flags)
        }.getOrNull() ?: return "无法读取更新安装包信息"
        val installedCode = if (Build.VERSION.SDK_INT >= 28) {
            installed.longVersionCode
        } else {
            installed.versionCode.toLong()
        }
        val candidateCode = if (Build.VERSION.SDK_INT >= 28) {
            candidate.longVersionCode
        } else {
            candidate.versionCode.toLong()
        }
        if (candidate.packageName != context.packageName) {
            return "更新安装包包名与当前应用不一致，已拒绝安装"
        }
        if (candidate.versionName != expectedVersionName) {
            return "更新安装包版本名与清单不一致，已拒绝安装"
        }
        if (expectedVersionCode != null && candidateCode != expectedVersionCode.toLong()) {
            return "更新安装包版本号与清单不一致，已拒绝安装"
        }
        if (candidateCode <= installedCode) {
            return "更新安装包不是比当前更高的版本，已拒绝安装"
        }
        if (!verifySignerMatchesCurrent(context, archive)) {
            return "安装包签名与当前应用不一致，已拒绝安装"
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun digestSet(info: PackageInfo?): Set<String> {
        if (info == null) return emptySet()
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        }
        return signatures?.map { sha256Hex(it.toByteArray()) }?.toSet().orEmpty()
    }

    /** Android 8.0 起安装未知来源应用需要用户按应用授权；7.x 交给系统安装器处理。 */
    fun canRequestInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    /** 调起系统安装器；返回 false 表示没有可处理安装的 Activity。 */
    fun launchInstaller(context: Context, apk: File): Boolean {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    /** 只保留最近一天内的更新缓存，避免下载半成品长期占用空间。 */
    fun cleanOldUpdates(dir: File, keep: File? = null, nowMs: Long = System.currentTimeMillis()) {
        val cutoff = nowMs - 24L * 60 * 60 * 1000
        runCatching {
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f != keep && f.lastModified() < cutoff) f.delete()
            }
        }
    }
}
