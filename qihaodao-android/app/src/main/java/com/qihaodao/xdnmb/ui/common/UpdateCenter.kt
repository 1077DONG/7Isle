package com.qihaodao.xdnmb.ui.common

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 更新公告里的机器标记；版本公告正文末尾必须单独一行。 */
data class VersionMarker(
    val versionName: String,
    val versionCode: Int,
)

/** 新版本公告的正文摘要（不含标记），以及正文中解析出的版本标记。 */
data class UpdateAnnouncement(
    val text: String = "",
    val marker: VersionMarker? = null,
)

@Serializable
enum class UpdateReleaseSource { MANIFEST, GITHUB_API }

/**
 * 一次可用的版本信息。
 *
 * 清单是首选（有完整 versionCode、sha256、size）；GitHub API 只作为清单暂时缺失时的兜底，
 * 其 versionCode / sha256 可能为空，不能凭空下载未校验的 APK。
 */
@Serializable
data class UpdateRelease(
    val versionName: String,
    val versionCode: Int?,
    val apkName: String?,
    val apkUrl: String?,
    val sha256: String?,
    val size: Long?,
    val releaseUrl: String,
    val threadTid: Long? = null,
    val source: UpdateReleaseSource = UpdateReleaseSource.MANIFEST,
    val shaUrl: String? = null,
) {
    val downloadable: Boolean
        get() = !apkName.isNullOrBlank() && !apkUrl.isNullOrBlank() &&
            !sha256.isNullOrBlank() && size != null && size > 0
}

/**
 * 已下载并校验完成的待安装更新（1.3.25）。
 *
 * 只持久化恢复「继续安装」所需的信息：缓存文件路径、目标版本/哈希/大小，以及重建新版本弹窗
 * 所需的 release 快照与公告摘要。系统安装器期间进程被回收后，冷启动仍能恢复更新弹窗；
 * 安装成功、文件失效或用户「稍后」时清除。不进备份。
 */
@Serializable
data class PendingUpdateInstall(
    val filePath: String,
    val versionName: String,
    val versionCode: Int? = null,
    val sha256: String? = null,
    val size: Long? = null,
    val release: UpdateRelease? = null,
    val announcementText: String = "",
    val threadTid: Long = UpdateWatch.UPDATE_TID,
    val releaseUrl: String = UpdateCenter.RELEASES_URL,
)

@Serializable
private data class UpdateManifestDto(
    val schema: Int = 0,
    val versionName: String = "",
    val versionCode: Int = 0,
    val apk: String = "",
    val apkUrl: String = "",
    val sha256: String = "",
    val size: Long = 0,
    val tag: String = "",
    val releaseUrl: String = "",
    val threadTid: Long? = null,
)

@Serializable
private data class GithubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val size: Long = 0,
)

@Serializable
private data class GithubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val body: String = "",
    val assets: List<GithubAssetDto> = emptyList(),
)

enum class UpdatePromptKind { NEW_VERSION, ANNOUNCEMENT }

/**
 * 统一弹窗模型：新版本提示和公告提示共用同一个弹窗，只在这里决定展示哪种。
 *
 * [release] 为 null 表示只是公告标记给出了新版本（GitHub 不通或清单尚未发布），
 * 此时仍然提供三个选项，但应用内下载需要重新获取 GitHub 清单。
 */
data class UpdatePrompt(
    val kind: UpdatePromptKind,
    val versionName: String? = null,
    val versionCode: Int? = null,
    val release: UpdateRelease? = null,
    val announcementText: String = "",
    val threadTid: Long = UpdateWatch.UPDATE_TID,
    val releaseUrl: String = UpdateCenter.RELEASES_URL,
)

/** 已提示过的最高版本；成对保存，缺 code 的 API 兜底不会留下旧 code（1.3.23）。 */
data class UpdateNotifiedVersion(
    val versionCode: Int?,
    val versionName: String?,
)

/**
 * 新版本检测与公告合并的纯逻辑（1.3.22）。
 *
 * 两条来源：
 *  - GitHub Release 里的 `latest.json`（首选：准确 versionCode / SHA-256 / 大小）；
 *    清单缺失或不可解析时退到 GitHub API latest，再退到公告标记。
 *  - 标记串 `69661067` 里的白名单回复（公告源，也是 GitHub 不通时的兜底）。
 *
 * 所有“是否重复”的判断必须按版本号（code 优先，缺 code 才比 versionName）做，
 * 不能按时间窗口猜，也不能只看公告回应数。发布约束见 `AGENTS.md` / `PUBLISHING.md`。
 */
object UpdateCenter {
    const val REPO = "1077DONG/7Isle"
    const val RELEASES_URL = "https://github.com/$REPO/releases"
    const val MANIFEST_URL = "https://github.com/$REPO/releases/latest/download/latest.json"
    const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO/releases/latest"
    const val APK_PREFIX = "7Isle-"
    const val APK_SUFFIX = "-release.apk"
    const val MANIFEST_SCHEMA = 1
    const val MAX_ANNOUNCEMENT_CHARS = 220

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

    private val versionRegex = Regex("""[0-9]+\.[0-9]+\.[0-9]+[a-z]?""")
    private val markerLineRegex = Regex(
        """(?m)^[ \t]*\{[ \t]*version[ \t]*:[ \t]*([0-9]+\.[0-9]+\.[0-9]+[a-z]?)[ \t]*;[ \t]*code[ \t]*:[ \t]*([0-9]+)[ \t]*\}[ \t]*\r?$""",
    )
    // 任何以花括号开头且提到 version/code 的单行都算“标记候选”（即使缺右括号）：
    // 候选超过 1 行或不是精确格式都拒绝，防止“1 个合法 + 1 个畸形”蒙混通过。
    private val markerLikeLineRegex = Regex(
        """(?m)^[ \t]*\{[^\r\n]*(?:version|code)[^\r\n]*\r?$""",
        RegexOption.IGNORE_CASE,
    )
    private val sha256Regex = Regex("""[0-9a-fA-F]{64}""")

    fun isVersionName(value: String): Boolean = versionRegex.matches(value)

    fun expectedTag(versionName: String): String = "v$versionName"

    fun expectedApkName(versionName: String): String = "$APK_PREFIX$versionName$APK_SUFFIX"

    fun expectedApkUrl(versionName: String): String =
        "https://github.com/$REPO/releases/download/${expectedTag(versionName)}/${expectedApkName(versionName)}"

    fun expectedReleaseUrl(versionName: String): String =
        "https://github.com/$REPO/releases/tag/${expectedTag(versionName)}"

    fun isAllowedGithubUrl(url: String): Boolean =
        url.startsWith("https://github.com/$REPO/releases/") ||
            url.startsWith("https://api.github.com/repos/$REPO/releases/")

    /**
     * 解析版本公告末尾的 `{version:1.3.22;code:102}`。
     *
     * 必须独占一行、位于全文最后（之后只能有空白）、且只能出现一次；正文里顺口提到版本号
     * 或夹带畸形标记都不算。解析失败就按普通公告处理。
     */
    fun parseReleaseMarker(text: String): VersionMarker? {
        val candidates = markerLikeLineRegex.findAll(text).toList()
        if (candidates.size != 1) return null
        val candidate = candidates.single()
        // 标记必须是正文最后一行（允许尾部空白 / 换行），不能藏在公告中段。
        if (text.substring(candidate.range.last + 1).isNotBlank()) return null
        val exact = markerLineRegex.matchEntire(candidate.value.trim()) ?: return null
        val versionName = exact.groupValues[1]
        val versionCode = exact.groupValues[2].toIntOrNull() ?: return null
        if (!isVersionName(versionName) || versionCode <= 0) return null
        return VersionMarker(versionName, versionCode)
    }

    /** 展示公告时剥掉机器标记行。 */
    fun stripReleaseMarker(text: String): String = markerLineRegex.replace(text, "").trim()

    fun parseManifest(raw: String): UpdateRelease? {
        val dto = runCatching { json.decodeFromString<UpdateManifestDto>(raw) }.getOrNull() ?: return null
        if (dto.schema != MANIFEST_SCHEMA) return null
        if (!isVersionName(dto.versionName)) return null
        if (dto.versionCode <= 0) return null
        if (dto.tag != expectedTag(dto.versionName)) return null
        if (dto.apk != expectedApkName(dto.versionName)) return null
        if (dto.apkUrl != expectedApkUrl(dto.versionName)) return null
        if (dto.releaseUrl != expectedReleaseUrl(dto.versionName)) return null
        if (!sha256Regex.matches(dto.sha256)) return null
        if (dto.size <= 0L || dto.size > 200L * 1024 * 1024) return null
        if (dto.threadTid != UpdateWatch.UPDATE_TID) return null
        return UpdateRelease(
            versionName = dto.versionName,
            versionCode = dto.versionCode,
            apkName = dto.apk,
            apkUrl = dto.apkUrl,
            sha256 = dto.sha256.lowercase(),
            size = dto.size,
            releaseUrl = dto.releaseUrl,
            threadTid = dto.threadTid,
            source = UpdateReleaseSource.MANIFEST,
        )
    }

    /**
     * 解析 GitHub API `/releases/latest`，仅在清单缺失 / 暂不可解析时兜底。
     * `sha256` 需另行读取 `.sha256` 附件；在没有校验值之前绝不进入下载。
     */
    fun parseGithubRelease(raw: String): UpdateRelease? {
        val dto = runCatching { json.decodeFromString<GithubReleaseDto>(raw) }.getOrNull() ?: return null
        val tag = dto.tagName.trim()
        if (!tag.startsWith("v")) return null
        val versionName = tag.removePrefix("v")
        if (!isVersionName(versionName)) return null
        if (dto.htmlUrl != expectedReleaseUrl(versionName)) return null
        val apkName = expectedApkName(versionName)
        val apkAsset = dto.assets.firstOrNull { it.name == apkName } ?: return null
        if (apkAsset.downloadUrl != expectedApkUrl(versionName)) return null
        if (apkAsset.size <= 0L || apkAsset.size > 200L * 1024 * 1024) return null
        val shaAsset = dto.assets.firstOrNull { it.name == "$apkName.sha256" }
        val marker = parseReleaseMarker(dto.body)
        val code = marker?.takeIf { it.versionName == versionName }?.versionCode
        return UpdateRelease(
            versionName = versionName,
            versionCode = code,
            apkName = apkName,
            apkUrl = apkAsset.downloadUrl,
            sha256 = null,
            size = apkAsset.size,
            releaseUrl = dto.htmlUrl,
            source = UpdateReleaseSource.GITHUB_API,
            shaUrl = shaAsset?.downloadUrl
                ?.takeIf { it == "${expectedApkUrl(versionName)}.sha256" },
        )
    }

    fun parseSha256Asset(raw: String): String? =
        sha256Regex.find(raw)?.value?.lowercase()

    private data class VersionKey(val numbers: List<Int>, val suffix: String)

    private fun parseVersionKey(value: String): VersionKey? {
        val match = Regex("""^([0-9]+)\.([0-9]+)\.([0-9]+)([a-z]?)$""").matchEntire(value) ?: return null
        val numbers = listOf(match.groupValues[1], match.groupValues[2], match.groupValues[3])
            .mapNotNull { it.toIntOrNull() }
        if (numbers.size != 3) return null
        return VersionKey(numbers, match.groupValues[4])
    }

    /** 仅供 GitHub API 兜底（没有 versionCode）时比较；正式清单和公告标记优先比 code。 */
    fun compareVersionNames(a: String, b: String): Int {
        val ka = parseVersionKey(a) ?: return 0
        val kb = parseVersionKey(b) ?: return 0
        for (i in 0..2) {
            if (ka.numbers[i] != kb.numbers[i]) return ka.numbers[i].compareTo(kb.numbers[i])
        }
        return ka.suffix.compareTo(kb.suffix)
    }

    private fun isNewer(
        code: Int?,
        name: String?,
        currentCode: Int,
        currentName: String,
    ): Boolean {
        if (code != null) return code > currentCode
        if (name.isNullOrBlank()) return false
        return compareVersionNames(name, currentName) > 0
    }

    private fun alreadyNotified(
        code: Int?,
        name: String?,
        lastCode: Int?,
        lastName: String?,
    ): Boolean {
        if (code != null && lastCode != null) return lastCode >= code
        if (!name.isNullOrBlank() && !lastName.isNullOrBlank()) {
            return compareVersionNames(lastName, name) >= 0
        }
        return false
    }

    private fun isBelowNotified(
        code: Int?,
        name: String?,
        lastCode: Int?,
        lastName: String?,
    ): Boolean {
        if (code != null && lastCode != null) return code < lastCode
        if (!name.isNullOrBlank() && !lastName.isNullOrBlank()) {
            return compareVersionNames(name, lastName) < 0
        }
        return false
    }

    /**
     * 把本次提示版本写入“已提示最高版本”：
     *  - 只增不减，手动检查不能把 103 回退成 102；
     *  - code 与 name 成对更新；缺 code 且版本更高时清掉旧 code，避免留下 (旧 code, 新 name)；
     *  - 同版本缺 code 时保留旧 code，避免 API 兜底污染已有清单状态。
     */
    fun mergeNotifiedUpdate(
        old: UpdateNotifiedVersion?,
        versionCode: Int?,
        versionName: String?,
    ): UpdateNotifiedVersion? {
        val candidate = UpdateNotifiedVersion(
            versionCode = versionCode?.takeIf { it > 0 },
            versionName = versionName?.takeIf { it.isNotBlank() },
        )
        if (candidate.versionCode == null && candidate.versionName == null) return old
        if (old == null) return candidate
        val cmp = when {
            old.versionCode != null && candidate.versionCode != null ->
                candidate.versionCode.compareTo(old.versionCode)
            else -> compareVersionNames(candidate.versionName.orEmpty(), old.versionName.orEmpty())
        }
        return when {
            cmp > 0 -> candidate
            cmp < 0 -> old
            else -> UpdateNotifiedVersion(
                versionCode = old.versionCode ?: candidate.versionCode,
                versionName = old.versionName?.takeIf { it.isNotBlank() } ?: candidate.versionName,
            )
        }
    }

    /**
     * 合并 GitHub、公告与已提示状态，返回唯一弹窗；返回 null 表示本次不应自动弹窗。
     *
     * 自动检查不会再弹已经提示过的同一版本；手动检查可复显“等于已提示最高版本”的提示，
     * 但不能把更低的 GitHub 候选当成新版本弹窗/回写；同一份公告绝不与版本提示重复弹两次。
     */
    fun evaluateUpdate(
        currentVersionCode: Int,
        currentVersionName: String,
        release: UpdateRelease?,
        announcement: UpdateAnnouncement?,
        lastNotifiedVersionCode: Int?,
        lastNotifiedVersionName: String?,
        manual: Boolean,
    ): UpdatePrompt? {
        val marker = announcement?.marker
        val releaseBelow = release != null && isBelowNotified(
            release.versionCode,
            release.versionName,
            lastNotifiedVersionCode,
            lastNotifiedVersionName,
        )
        val releaseSeen = release != null && alreadyNotified(
            release.versionCode,
            release.versionName,
            lastNotifiedVersionCode,
            lastNotifiedVersionName,
        )
        val releaseCandidate = release != null && !releaseBelow &&
            isNewer(release.versionCode, release.versionName, currentVersionCode, currentVersionName) &&
            (manual || !releaseSeen)
        val markerBelow = marker != null && isBelowNotified(
            marker.versionCode,
            marker.versionName,
            lastNotifiedVersionCode,
            lastNotifiedVersionName,
        )
        val markerSeen = marker != null && alreadyNotified(
            marker.versionCode,
            marker.versionName,
            lastNotifiedVersionCode,
            lastNotifiedVersionName,
        )
        val markerCandidate = marker != null && !markerBelow &&
            isNewer(marker.versionCode, marker.versionName, currentVersionCode, currentVersionName) &&
            (manual || !markerSeen)

        if (releaseCandidate || markerCandidate) {
            val useRelease = when {
                !releaseCandidate || release == null -> false
                !markerCandidate || marker == null -> true
                release.versionCode != null -> release.versionCode >= marker.versionCode
                else -> compareVersionNames(release.versionName, marker.versionName) >= 0
            }
            if (useRelease && release != null) {
                val sameMarker = marker == null ||
                    (marker.versionName == release.versionName &&
                        (release.versionCode == null || marker.versionCode == release.versionCode))
                // API 兜底没有 code、但同版本公告带 code：采用公告 code，不能把 (旧 code, 新 name) 落盘。
                val effectiveCode = release.versionCode ?: marker
                    ?.takeIf { marker.versionName == release.versionName }
                    ?.versionCode
                val mergedRelease = if (effectiveCode != null && effectiveCode != release.versionCode) {
                    release.copy(versionCode = effectiveCode)
                } else {
                    release
                }
                return UpdatePrompt(
                    kind = UpdatePromptKind.NEW_VERSION,
                    versionName = release.versionName,
                    versionCode = effectiveCode,
                    release = mergedRelease,
                    announcementText = if (sameMarker) announcement?.text.orEmpty() else "",
                    threadTid = release.threadTid?.takeIf { it > 0L } ?: UpdateWatch.UPDATE_TID,
                    releaseUrl = release.releaseUrl,
                )
            }
            if (marker != null) {
                val matchingRelease = release?.takeIf { it.versionName == marker.versionName }
                return UpdatePrompt(
                    kind = UpdatePromptKind.NEW_VERSION,
                    versionName = marker.versionName,
                    versionCode = marker.versionCode,
                    release = matchingRelease,
                    announcementText = announcement?.text.orEmpty(),
                    threadTid = matchingRelease?.threadTid?.takeIf { it > 0L } ?: UpdateWatch.UPDATE_TID,
                    releaseUrl = matchingRelease?.releaseUrl ?: RELEASES_URL,
                )
            }
        }

        // 没有新版本可提示：保留原「公告」能力，但已提示过的版本公告不能复活成第二次提示。
        if (announcement != null) {
            if (marker == null) {
                return UpdatePrompt(
                    kind = UpdatePromptKind.ANNOUNCEMENT,
                    announcementText = announcement.text,
                )
            }
            val alreadySeen = alreadyNotified(
                marker.versionCode,
                marker.versionName,
                lastNotifiedVersionCode,
                lastNotifiedVersionName,
            )
            // 硬约束：code 不高于当前版本的公告只当普通公告；只有“比当前更高”的才走新版本分支。
            if (!alreadySeen && marker.versionCode <= currentVersionCode) {
                return UpdatePrompt(
                    kind = UpdatePromptKind.ANNOUNCEMENT,
                    announcementText = announcement.text,
                )
            }
        }
        return null
    }
}
