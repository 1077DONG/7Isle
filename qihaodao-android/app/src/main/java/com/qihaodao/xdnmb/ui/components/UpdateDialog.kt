package com.qihaodao.xdnmb.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.ui.common.UpdatePrompt
import com.qihaodao.xdnmb.ui.common.UpdatePromptKind
import com.qihaodao.xdnmb.ui.vm.UpdateDownloadState

/**
 * 统一的更新 / 公告弹窗（1.3.22）。
 *
 * 新版本弹窗提供三个选项：应用内下载并安装、前往发布串最新回复、前往 GitHub Releases；
 * 另有「稍后」关闭。公告弹窗保留发布串入口，不冒充新版本。
 * 下载进行中锁定关闭与其余入口，只能「取消下载」；失败时三个选项仍可用。
 */
@Composable
fun UpdateDialog(
    prompt: UpdatePrompt,
    downloadState: UpdateDownloadState,
    onDismiss: () -> Unit,
    onCancelDownload: () -> Unit,
    onDownload: () -> Unit,
    onOpenThread: () -> Unit,
    onOpenGithub: () -> Unit,
) {
    val busy = downloadState is UpdateDownloadState.Downloading ||
        downloadState is UpdateDownloadState.Verifying ||
        downloadState is UpdateDownloadState.ReadyToInstall ||
        downloadState is UpdateDownloadState.InstallerLaunched
    val isNewVersion = prompt.kind == UpdatePromptKind.NEW_VERSION

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Text(
                if (isNewVersion) {
                    "发现新版本 ${prompt.versionName.orEmpty()}"
                } else {
                    "七号岛公告"
                },
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                if (isNewVersion) {
                    val code = prompt.release?.versionCode ?: prompt.versionCode
                    Text(
                        buildString {
                            append("版本 ${prompt.versionName.orEmpty()}")
                            if (code != null) append(" · 版本号 $code")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (prompt.announcementText.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            prompt.announcementText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (prompt.release?.downloadable != true) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "暂时无法取得完整的 GitHub 下载清单；应用内下载会重新尝试，也可先前往发布串获取稳定下载链接。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Text(
                        prompt.announcementText.ifBlank {
                            "七号岛有新公告，详情请前往发布串最新回复查看。"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                when (downloadState) {
                    is UpdateDownloadState.Downloading -> {
                        Spacer(Modifier.height(12.dp))
                        val total = downloadState.total
                        if (total != null && total > 0L) {
                            LinearProgressIndicator(
                                progress = { (downloadState.done.toFloat() / total).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(6.dp))
                            val pct = ((downloadState.done * 100) / total).coerceIn(0, 100)
                            Text(
                                "正在下载… $pct%（${formatBytes(downloadState.done)} / ${formatBytes(total)}）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "正在下载… ${formatBytes(downloadState.done)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    UpdateDownloadState.Verifying -> {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "正在校验安装包…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is UpdateDownloadState.NeedsPermission -> {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (downloadState.file != null) {
                                "下载与校验已完成。请在系统设置中允许「七号岛」安装未知应用，返回后点「继续安装」。"
                            } else {
                                "请在系统设置中允许「七号岛」安装未知应用，返回后再点「应用内下载并安装」。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = onDownload) { Text("打开系统允许设置") }
                    }
                    is UpdateDownloadState.Error -> {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            downloadState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    is UpdateDownloadState.ReadyToInstall -> {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "下载与校验已完成。回到应用后会打开系统安装器，请确认安装。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is UpdateDownloadState.InstallerLaunched -> {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "已打开系统安装器，请确认安装。若取消安装，回到应用后可继续安装或稍后再试。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is UpdateDownloadState.InstallerUnconfirmed -> {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "应用尚未更新。如果已在系统安装器里取消，可点「继续安装」重试；若系统安装器仍在后台，请先返回它完成安装。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    UpdateDownloadState.Idle -> Unit
                }

                Spacer(Modifier.height(12.dp))
                if (isNewVersion) {
                    Button(
                        onClick = onDownload,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            when (downloadState) {
                                is UpdateDownloadState.NeedsPermission -> "继续安装"
                                is UpdateDownloadState.ReadyToInstall -> "继续安装"
                                is UpdateDownloadState.InstallerUnconfirmed -> "继续安装"
                                is UpdateDownloadState.Error -> "应用内下载并安装（重试）"
                                else -> if (prompt.release?.downloadable == true) {
                                    "应用内下载并安装"
                                } else {
                                    "应用内下载（重试 GitHub）"
                                }
                            },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Button(
                    onClick = onOpenThread,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("前往发布串最新回复") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenGithub,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("前往 GitHub Releases") }
            }
        },
        confirmButton = {},
        dismissButton = {
            if (busy) {
                TextButton(onClick = onCancelDownload) { Text("取消下载") }
            } else {
                TextButton(onClick = onDismiss) { Text("稍后") }
            }
        },
    )
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}
