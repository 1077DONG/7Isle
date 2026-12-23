package com.qihaodao.xdnmb.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ForumGroup(
    val id: String = "",
    val name: String = "",
    val sort: String? = null,
    val status: String? = null,
    val forums: List<ForumBoard> = emptyList(),
)

@Serializable
data class ForumBoard(
    val id: String = "",
    val name: String = "",
    val msg: String? = null,
    val showName: String? = null,
    @SerialName("fgroup") val groupId: String? = null,
    val sort: String? = null,
    @SerialName("thread_count") val threadCount: String? = null,
    @SerialName("permission_level") val permissionLevel: String? = null,
    val status: String? = null,
) {
    val displayName: String
        get() = (showName?.takeIf { it.isNotBlank() } ?: name).let(::stripHtmlTags)

    /** 时间线的伪版块 id 是 -1 */
    val isTimeline: Boolean get() = id == "-1"
}

@Serializable
data class TimelineDto(
    @Serializable(with = FlexibleLongSerializer::class) val id: Long = 0,
    val name: String = "",
    @SerialName("display_name") val displayName: String? = null,
    val notice: String? = null,
    @Serializable(with = FlexibleNullableIntSerializer::class) @SerialName("max_page") val maxPage: Int? = null,
) {
    val title: String get() = displayName?.takeIf { it.isNotBlank() } ?: name
}

@Serializable
data class ThreadDto(
    @Serializable(with = FlexibleLongSerializer::class) val id: Long = 0,
    @Serializable(with = FlexibleNullableLongSerializer::class) val fid: Long? = null,
    @SerialName("user_hash") val userHash: String? = null,
    val name: String? = null,
    val email: String? = null,
    val title: String? = null,
    val content: String? = null,
    val img: String? = null,
    val ext: String? = null,
    val now: String? = null,
    @Serializable(with = FlexibleNullableBooleanSerializer::class) val sage: Boolean? = null,
    @Serializable(with = FlexibleNullableBooleanSerializer::class) val admin: Boolean? = null,
    @Serializable(with = FlexibleNullableIntSerializer::class) @SerialName("ReplyCount") val replyCount: Int? = null,
    @Serializable(with = FlexibleNullableIntSerializer::class) @SerialName("RemainReplies") val remainReplies: Int? = null,
    @Serializable(with = FlexibleNullableBooleanSerializer::class) @SerialName("Hide") val hide: Boolean? = null,
    @SerialName("Replies") val replies: List<PostDto> = emptyList(),
) {
    val displayTitle: String get() = title?.takeIf { it.isNotBlank() } ?: "无标题"
    val displayName: String get() = name?.takeIf { it.isNotBlank() } ?: "无名氏"
}

@Serializable
data class PostDto(
    @Serializable(with = FlexibleLongSerializer::class) val id: Long = 0,
    @Serializable(with = FlexibleNullableLongSerializer::class) val fid: Long? = null,
    @Serializable(with = FlexibleNullableLongSerializer::class) val resto: Long? = null,
    @SerialName("user_hash") val userHash: String? = null,
    val name: String? = null,
    val email: String? = null,
    val title: String? = null,
    val content: String? = null,
    val img: String? = null,
    val ext: String? = null,
    val now: String? = null,
    @Serializable(with = FlexibleNullableBooleanSerializer::class) val sage: Boolean? = null,
    @Serializable(with = FlexibleNullableBooleanSerializer::class) val admin: Boolean? = null,
    @Serializable(with = FlexibleNullableIntSerializer::class) @SerialName("ReplyCount") val replyCount: Int? = null,
    @Serializable(with = FlexibleNullableBooleanSerializer::class) @SerialName("Hide") val hide: Boolean? = null,
) {
    val displayName: String get() = name?.takeIf { it.isNotBlank() } ?: "无名氏"
    val isPo: Boolean get() = userHash?.equals("Admin", true) == true || admin == true
}

/**
 * 引用小窗要不要标 PO（1.3.4e）。
 *
 * 回应区的 PO 只看 `admin` 标记（服务端的楼主标记）。引用小窗不能只看它：
 * 从 `Api/ref` 取回来的那条经常不带这个字段，于是同一个楼层「回应区有 PO、引用小窗没有」。
 * 所以再按「与串首是不是同一块饼干」比一次，两者任一命中即为楼主。
 *
 * [ownerHash] 取不到（串首尚未载入）时只剩 `admin` 一条依据，不误判为普通楼层。
 */
fun isByThreadOwner(postHash: String?, ownerHash: String?, admin: Boolean?): Boolean {
    if (admin == true) return true
    if (postHash?.equals("Admin", true) == true) return true
    return ownerHash != null && postHash != null && postHash.equals(ownerHash, true)
}

/** CDN 线路表的一项。 */
@Serializable
data class CdnPathDto(
    val url: String? = null,
    val rate: Double? = null,
)

@Serializable
data class ApiErrorDto(
    val success: Boolean? = null,
    val error: String? = null,
)

/** 本地记录的一条发言（浏览历史 / 我的回复共用结构） */
@Serializable
data class LocalPostRecord(
    val id: Long = 0,
    val resto: Long = 0,
    val tid: Long = 0,
    val title: String = "",
    val content: String = "",
    val name: String = "",
    val userHash: String = "",
    val forumId: Long = 0,
    val forumName: String = "",
    val img: String = "",
    val ext: String = "",
    val time: String = "",
    val timestamp: Long = 0,
)

/**
 * 「我的发言」里那一栏显示的饼干标识 —— 只接受服务端给的那串 7 位 ID。
 *
 * 站点对外的身份编号形如 `WWSS6Al`；而 **饼干本身**是原始值，形如
 * `%D0%D1%D2…`（长、带百分号编码；此处为虚构示例）。两者绝不能混：1.3.0a 把「发送时选中的饼干」
 * 直接写进了记录，于是列表里出现 `%E1%F2%33…` 这样的长串，
 * 既不是身份编号、也把同一行的时间挤没了（用户 10-20 反馈）。
 *
 * 这里的判定故意宽松一点：只要带百分号编码、或者明显超长，就认为不是身份编号。
 */
fun String?.displayUserHashOrNull(): String? {
    val value = this?.trim().orEmpty()
    if (value.isEmpty()) return null
    if (value.length > 16) return null
    if (value.contains('%')) return null
    return value
}

@Serializable
data class VisitedThread(
    val tid: Long = 0,
    val title: String = "",
    /** 正文摘要。岛上大多没有标题，列表里显示摘要才看得出是哪个串。 */
    val preview: String = "",
    val forumId: Long = 0,
    val forumName: String = "",
    val replyCount: Int = 0,
    val lastPage: Int = 1,
    val visitedAt: Long = 0,
)

/**
 * 订阅分类（1.3.1a）。
 *
 * 岛上没有这个功能，纯本地：一串只归一类（用户拍板「单标签」）。
 * 未归类的串落在「默认分类」——它不是一条真实记录，而是「这条串没有归类」这个状态，
 * 所以不占 id、也不会出现在分类管理里。
 */
@Serializable
data class SubGroup(
    val id: String = "",
    val name: String = "",
    val createdAt: Long = 0,
)

/** 收藏的版块。 */
@Serializable
data class FavoriteBoard(
    val id: Long = 0,
    val name: String = "",
)

/** 一块饼干。cookieValue 原样保存（含百分号编码），发送时直接作为 userhash 的值。 */
/** 被屏蔽的版块。存名字是为了管理页能显示，不必再查接口。 */
@Serializable
data class BlockedBoard(
    val id: Long,
    val name: String = "",
    val blockedAt: Long = 0L,
)

/** 被屏蔽的串。标题和摘要同样只为展示。 */
@Serializable
data class BlockedThread(
    val tid: Long,
    val title: String = "",
    val preview: String = "",
    val blockedAt: Long = 0L,
)

/**
 * 被屏蔽的饼干（1.2.2b）。
 *
 * 存 `userHash` 而不是 [CookieProfile.id]：屏蔽的是「这个人在岛上的标识」，
 * 与本机给这块饼干起的编号无关。换机、重新导入后同一个人仍然是同一个 userHash，
 * 按 id 存会立刻失效。`name` 只用于管理页显示。
 */
@Serializable
data class BlockedCookie(
    val userHash: String,
    val name: String = "",
    val blockedAt: Long = 0L,
)

@Serializable
data class CookieProfile(
    val id: String = "",
    val name: String = "",
    /** 原始饼干值（虚构示例：%D0%D1…）。用于发送 Cookie 与导出，**不要**改成站点身份编号。 */
    val userHash: String = "",
    /**
     * 站点对外的身份编号（如 `WWSS6Al`）。**1.3.18 起界面不再使用**：
     * 「我的发言」直接按记录自带的编号分组，不需要它做映射；留字段只为兼容旧备份。
     * （原说明：站点对外的 7 位身份编号，发帖回查后回填。）
     *
     * 与 [userHash] 是两回事：`userHash` 是原始饼干值，「我的发言」里记的是这个 7 位编号；
     * 两者只有服务端能换算，所以这里单独存一份，发帖回查拿到后回填（1.3.17f）。
     */
    val siteUserHash: String = "",
    val remark: String = "",
    val createdAt: Long = 0,
    /**
     * 列表顺序（1.2.2b）。老数据没有这一项，默认 0 —— **0 视为「未排序」，
     * 排在已排序的条目之后，再按 [createdAt] 排**，这样升级后顺序不会被打乱。
     */
    val order: Int = 0,
)

internal fun stripHtmlTags(raw: String): String =
    raw.replace(Regex("<[^>]*>"), "").trim()

/**
 * 站点在「没有标题」时并不会留空，而是把 title 写成字面量「无标题」。
 * 岛上绝大多数串都是这样，所以显示前必须把它当作没有标题，
 * 否则一屏都是「无标题」。
 */
internal val PLACEHOLDER_TITLES = setOf("无标题", "無標題", "无题", "無題", "null")

fun String?.realTitleOrNull(): String? =
    this?.trim()?.takeIf { it.isNotEmpty() && it !in PLACEHOLDER_TITLES }

/** 串的实际标题，没有则为 null。 */
val ThreadDto.realTitle: String? get() = title.realTitleOrNull()

/** 回应的实际标题，没有则为 null。 */
val PostDto.realTitle: String? get() = title.realTitleOrNull()

/** 列表/标题栏用的一行标题：没有标题时回落到串号。 */
fun ThreadDto.headlineTitle(): String = realTitle ?: "No.$id"
