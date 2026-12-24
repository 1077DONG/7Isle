package com.qihaodao.xdnmb.ui.common

/**
 * 使用说明 / 首次欢迎 / 内容流提示的**唯一**内容表（下一版本 #10）。
 *
 * 一个功能主题只写一次：上下文提示、使用说明条目、首次欢迎说明共用同一个 id 与同一段文案。
 * 使用说明只是这张表按 [GuideSection] 分组后的视图，不再另抄一份；改界面的同一次改动
 * 负责改这里的对应词条。旧版 FirstRunGuide / UsageScreen 里的长篇手写说明与「本版新增」
 * 卡片已删除——需要交代版本改动时只指更新记录，不再维护第二份版本说明。
 *
 * 本文件是纯 Kotlin（不依赖 Compose / Android），CoreLogicTest 直接测。
 */
enum class GuideSection(val title: String) {
    START("入门与入口"),
    READING("阅读与串内"),
    FEED("订阅与分类"),
    POSTING("发言与编辑"),
    LOOK("外观与图片"),
    DATA("数据与说明"),
}

/** 一条功能主题。id 稳定、全表唯一；title / body 是唯一的对外文案。 */
data class GuideTopic(
    val id: String,
    val section: GuideSection,
    val title: String,
    val body: String,
)

/**
 * 「已看 / 已忽略」提示状态（#10）。
 *
 * - [enabled]：总开关，默认开；关闭后内容流里不再出现任何提示（现有与未来提示都隐藏）。
 * - [seen]：已经出现过的提示 id 集合。每个提示独立一条，不再用一个全局布尔管全部。
 */
data class GuideHintState(
    val enabled: Boolean = true,
    val seen: Set<String> = emptySet(),
)

/**
 * 提示/说明的统一读取与纯决策入口。
 *
 * 触发点（[TRIGGER_*]）由界面在「真的遇到这个功能」时传入：进入串详情且内容已载入、
 * 在订阅列表里看到列表、等等。每个触发点只对应一个主题；一次只挑一条未看过的提示，
 * 按传入顺序取第一条，避免同一屏叠多张卡片。
 */
object GuideHints {

    // ------------------------------------------------------------ 首次欢迎（与使用说明同源）

    const val TOPIC_ABOUT = "basics_about"
    const val TOPIC_THREE_AREAS = "basics_three_areas"
    const val TOPIC_FIRST_VISIT = "basics_first_visit"

    /** 首次欢迎卡展示的主题（顺序即展示顺序）；全部来自下方同一张表。 */
    val welcomeTopicIds: List<String> = listOf(TOPIC_ABOUT, TOPIC_THREE_AREAS, TOPIC_FIRST_VISIT)

    // ------------------------------------------------------------ 上下文提示触发点

    const val TRIGGER_THREAD_GESTURES = "thread.gestures"
    const val TRIGGER_THREAD_PAGING_PO = "thread.paging_po"
    const val TRIGGER_THREAD_QUOTE = "thread.quote"
    const val TRIGGER_FEED_RETURN = "feed.return"
    const val TRIGGER_FEED_CATEGORY_MANAGE = "feed.category_manage"

    /** 触发点 → 主题 id。多个触发点可指向同一主题；引用到的 id 必须存在于 [topics]。 */
    val triggerTopics: Map<String, String> = mapOf(
        TRIGGER_THREAD_GESTURES to "thread_gestures",
        TRIGGER_THREAD_PAGING_PO to "thread_paging_po",
        TRIGGER_THREAD_QUOTE to "thread_reply_quote",
        TRIGGER_FEED_RETURN to "feed_return_state",
        TRIGGER_FEED_CATEGORY_MANAGE to "category_manage",
    )

    // ------------------------------------------------------------ 唯一内容表

    val topics: List<GuideTopic> = listOf(
        // ---------------- 入门与入口
        GuideTopic(
            id = TOPIC_ABOUT,
            section = GuideSection.START,
            title = "关于七号岛",
            body = "七号岛是 X 岛揭示板的第三方客户端，只做浏览与发言，不做内容运营，也不代表站点官方。",
        ),
        GuideTopic(
            id = TOPIC_THREE_AREAS,
            section = GuideSection.START,
            title = "三个区域",
            body = "底部「版块」是主界面，点左上角的版块名可切换版块或时间线；" +
                "「订阅」分为订阅、历史、发言三段；「我的」收着饼干、屏蔽、备份与设置。",
        ),
        GuideTopic(
            id = "basics_entry_map",
            section = GuideSection.START,
            title = "入口地图",
            body = "订阅在底部「订阅」；浏览历史与我的发言也在那里（顶部三段），「我的」里也有入口。" +
                "饼干、屏蔽、备份、设置与使用说明都在「我的」。发新串在版块页右下角；" +
                "回应按钮在串内右下角，点开后可切到「带图 / 长文」。",
        ),
        GuideTopic(
            id = TOPIC_FIRST_VISIT,
            section = GuideSection.START,
            title = "第一次来 X 岛",
            body = "建议先读首页置顶的《欢迎来到X岛》一帖，以及全岛总版规与 X 岛使用指南；本页末尾有直达入口。",
        ),
        GuideTopic(
            id = "basics_cookie",
            section = GuideSection.START,
            title = "饼干",
            body = "饼干是站点发放给您的访问标识，并非身份标签；仅浏览时通常无需配置，发布新串与回应则必须先有。" +
                "请在「我的 → 饼干管理」导入，或前往站点用户系统领取，每个账号最多 5 块。",
        ),
        GuideTopic(
            id = "basics_usage",
            section = GuideSection.START,
            title = "使用说明与功能提示",
            body = "本页与首次欢迎、内容流里的提示共用同一份内容表，同一主题只写一次。" +
                "功能提示默认开启，只在第一次遇到时出现一次，可在「设置 → 引导与提示」关闭；" +
                "各版本改动不在此手写，请查看随版本发布的更新记录。",
        ),

        // ---------------- 阅读与串内
        GuideTopic(
            id = "thread_gestures",
            section = GuideSection.READING,
            title = "双击与长按",
            body = "双击顶栏标题行只会回到本串顶部，不会刷新；刷新在「更多」菜单或列表底部。" +
                "长按任意正文可复制内容、串号与链接。",
        ),
        GuideTopic(
            id = "thread_paging_po",
            section = GuideSection.READING,
            title = "只看 PO 与页码",
            body = "横竖屏、单双栏的串内都使用同一套顶栏：「只看 PO」图标切换只看楼主；" +
                "下方第二栏合并显示已载入回应数与页码，多页串点页码可跳页。" +
                "刷新收在「更多」菜单里，下拉刷新与底部刷新仍可用。",
        ),
        GuideTopic(
            id = "thread_reply_quote",
            section = GuideSection.READING,
            title = "引用与撤销",
            body = "点某条回应或串首的楼号 No. 会引用它：>>No.xxxx 插入到正文光标处并打开回复面板；" +
                "点正文里的 >>No.xxxx 则弹出小窗预览。插入后正文上方显示「已插入引用 No.xxxx」与「撤销」，" +
                "点「撤销」可还原插入前的正文与光标；正文一旦改动，撤销即失效。",
        ),
        GuideTopic(
            id = "thread_links",
            section = GuideSection.READING,
            title = "串号与链接",
            body = "正文里可直接点击的串号会先判断是串还是回应：是串就打开，是回应就弹出引用小窗。" +
                "站内链接在应用内打开，站外链接交给系统浏览器。",
        ),
        GuideTopic(
            id = "thread_reading_position",
            section = GuideSection.READING,
            title = "阅读位置",
            body = "退出串再进入，会回到您上次看到的那一楼（连同楼内偏移）；串内的缩略图按原始比例显示，长图不会拉高、横图不会拉宽。",
        ),

        // ---------------- 订阅与分类
        GuideTopic(
            id = "feed_subscribe",
            section = GuideSection.FEED,
            title = "订阅与 +N 新回应",
            body = "在串详情页点右上角的书签即可订阅，再点一次取消。" +
                "订阅列表里的「+N 新回应」表示自您上次进入该串后新增的回应；尚未进入过的串不显示此标记。",
        ),
        GuideTopic(
            id = "feed_return_state",
            section = GuideSection.FEED,
            title = "返回保留分类与位置",
            body = "从某个分类点开串、看完返回，会回到原分类与原滚动位置，搜索、来源筛选与「仅看有更新」也一并保留；" +
                "离开订阅页（切到别的 tab）再回来，才回到「全部」并清空这些筛选。",
        ),
        GuideTopic(
            id = "feed_categories",
            section = GuideSection.FEED,
            title = "分类与筛选",
            body = "订阅段顶部按分类筛选；「全部」在最前，没有归类的串在默认分类里。" +
                "点分类条上的「分类」可打开带搜索的分类索引；长按任意分类名进入管理，末端的「新建」可直接建分类。",
        ),
        GuideTopic(
            id = "category_manage",
            section = GuideSection.FEED,
            title = "管理分类",
            body = "管理面板顶部可搜索分类名；按住左侧把手拖动排序，也可用上下箭头微调，默认分类可排序但不可解散；" +
                "搜索时暂停拖动与箭头，改名与解散仍可用；面板里还能集中恢复静音。",
        ),
        GuideTopic(
            id = "feed_search_multi",
            section = GuideSection.FEED,
            title = "检索、多选与来源筛选",
            body = "订阅段右上角的放大镜可在当前段内检索；对勾图标进入多选，可批量取消订阅或删除记录。" +
                "可按来源版块筛选；检索或筛选进行时不会自动载入下一页。",
        ),
        GuideTopic(
            id = "feed_mute",
            section = GuideSection.FEED,
            title = "静音新回应",
            body = "长按订阅选「不再提示新回应」后，该串不再显示「+N」角标，但仍正常更新回应数；" +
                "分类条出现「静音」分类时可集中恢复，静音名单随备份导出与导入。",
        ),
        GuideTopic(
            id = "feed_id_autoload",
            section = GuideSection.FEED,
            title = "订阅 ID 与全量加载",
            body = "订阅关系保存在服务端的订阅 ID 下，与饼干无关；编号只存本机，换机前请备份。" +
                "换成另一个 ID 后会自动逐页加载全部订阅，可在设置里关闭。",
        ),
        GuideTopic(
            id = "navigation_back",
            section = GuideSection.FEED,
            title = "返回层级",
            body = "返回先逐层退掉二级页面；在订阅页的「发言」「历史」分段，返回先回「订阅」分段；" +
                "再返回回到「版块」，最后交回系统退出。返回版块不会改当前版块或时间线。",
        ),

        // ---------------- 发言与编辑
        GuideTopic(
            id = "post_cookie_choose",
            section = GuideSection.POSTING,
            title = "发送前选择饼干",
            body = "设置 → 发帖默认值里的「发送前选择饼干」默认关闭。开启且保存了多块饼干时，" +
                "发新串、回应与「带图 / 长文」发送前都会先打开确认弹层，预选上次发帖用的饼干（没有则用当前浏览的那块）；" +
                "选中后还要再点「用这块发送」。只有一块时不询问；取消不会发出，也不改草稿。" +
                "关闭时，发送框里仍保留原来的饼干选择入口，选哪块就用哪块并记住。",
        ),
        GuideTopic(
            id = "post_draft",
            section = GuideSection.POSTING,
            title = "草稿与退出",
            body = "回应面板与「带图 / 长文」共用同一份回应草稿：切换入口不丢，但只在本次运行内保留，" +
                "应用被关闭后不再恢复，已选图片也不随草稿保存。发新串另有自己的草稿，离开编辑器时自动留在本机，发出后清空。" +
                "退出时如有未发送内容会先确认：新串可继续写、复制内容或不保存；回应可继续写、复制内容、收起（保留草稿）或不保留。",
        ),
        GuideTopic(
            id = "post_image_format",
            section = GuideSection.POSTING,
            title = "图片格式与压缩",
            body = "带图发送前若选了非 PNG / JPEG 的静态图（如 WebP、BMP、HEIC、AVIF），会先问「转换为 PNG？」：" +
                "可转换为 PNG、仍然使用原图或取消。转换会按拍摄方向转正并保留透明；转出的 PNG 若仍超过大小上限，会继续询问是否压缩。" +
                "GIF 保持原样，不转换、不压缩，超限时只提示换图或直接发送。",
        ),
        GuideTopic(
            id = "post_editor_tools",
            section = GuideSection.POSTING,
            title = "骰子、颜文字与标题",
            body = "骰子由服务端投掷，客户端只写入范围标记，允许负数与 0。" +
                "颜文字清单取自站点的快捷列表，长按可收藏、复制或删除，右上角「＋」可自行添加。" +
                "名字与标题均可留空，需要时再展开。",
        ),

        // ---------------- 外观与图片
        GuideTopic(
            id = "appearance_palettes",
            section = GuideSection.LOOK,
            title = "五套配色与外观",
            body = "设置 → 外观里可选五套配色：海青（默认）、晴沙、松烟、夜航、暮紫；深浅模式与配色分开选择。" +
                "字号、行间距与正文字重也在「外观」里调整。",
        ),
        GuideTopic(
            id = "image_view",
            section = GuideSection.LOOK,
            title = "看图与保存",
            body = "点列表或串内的图片即可放大，支持双指缩放、拖动，双击放大到 2.5 倍、再双击还原；" +
                "串内左右滑动可翻看整串图片。大图界面点保存会把原图存入系统相册，Android 10 及以上无需存储权限。",
        ),
        GuideTopic(
            id = "image_loading",
            section = GuideSection.LOOK,
            title = "图片加载策略",
            body = "设置里可选不加载、仅缩略图或加载全图，并可限定仅 Wi-Fi 下加载。" +
                "列表里的动图只显示首帧并标有 GIF，点开大图仍会动。",
        ),

        // ---------------- 数据与说明
        GuideTopic(
            id = "data_backup",
            section = GuideSection.DATA,
            title = "备份与换机",
            body = "导出前逐项勾选要带走的数据（饼干、我的发言、订阅、历史、屏蔽、阅读位置、颜文字等）；" +
                "偏好设置与功能提示的开关、已看状态会随备份附带。导入时与现有记录融合，动手前自动存一份本机快照。" +
                "勾了饼干的备份等同于账号凭据，请妥善保管。",
        ),
        GuideTopic(
            id = "data_block",
            section = GuideSection.DATA,
            title = "屏蔽",
            body = "屏蔽只在本机生效：屏蔽单串后它不再出现在任何列表；屏蔽某块饼干后，其串与回应都不再显示；" +
                "时间线可按来源版块隐藏，每条时间线各有一份名单，版块页没有这项设置。",
        ),
        GuideTopic(
            id = "data_update",
            section = GuideSection.DATA,
            title = "版本更新与公告",
            body = "应用启动后会自动检查一次 GitHub Releases，也可能读取发布串里的公告；" +
                "在「设置 → 关于」可手动检查更新。发现新版本时可选应用内下载（校验 SHA-256 与签名后交系统安装器确认）、" +
                "前往发布串最新回复，或前往 GitHub Releases；GitHub 暂时连不上时仍保留公告与发布串入口。" +
                "同一版本只自动提示一次，点「稍后」后不会反复打扰。",
        ),
    )

    private val topicMap: Map<String, GuideTopic> = topics.associateBy { it.id }

    fun byId(id: String): GuideTopic? = topicMap[id]

    fun topicsIn(section: GuideSection): List<GuideTopic> = topics.filter { it.section == section }

    /** 首次欢迎卡用到的全部主题（全部来自同一张表）。 */
    fun welcomeTopics(): List<GuideTopic> = welcomeTopicIds.mapNotNull { topicMap[it] }

    /** 配置为上下文提示的主题（按触发点声明的顺序去重）。 */
    fun hintTopics(): List<GuideTopic> =
        triggerTopics.values.distinct().mapNotNull { topicMap[it] }

    fun isHintId(id: String): Boolean = id in triggerTopics.values

    // ------------------------------------------------------------ 选择 / 去重

    /**
     * 从这一组「真的遇到了」的触发点里挑一条提示。
     *
     * - 总开关关闭 → 一律不出（现有与未来提示都隐藏）；
     * - 按 [triggers] 的顺序取第一条未看过的；已看集合按 id 分开，互不串；
     * - 全看过 / 没有有效触发点 / 触发点指向不存在的主题 → null；
     * - 一次只返回一条，界面不会同时叠多张卡。
     */
    fun pickHint(enabled: Boolean, seen: Set<String>, triggers: List<String>): GuideTopic? {
        if (!enabled) return null
        for (trigger in triggers) {
            val id = triggerTopics[trigger] ?: continue
            if (id in seen) continue
            topicMap[id]?.let { return it }
        }
        return null
    }

    // ------------------------------------------------------------ 已看 id 的持久化编码

    /**
     * 旧版只有一个全局 `thread_hint_dismissed`。它只对应旧的那条「双击 / 长按」提示，
     * 所以兼容时只把 `thread_gestures` 视为已看，不顺带吞掉新增的主题。
     */
    const val LEGACY_THREAD_HINT_ID = "thread_gestures"

    /** 解析已看 id（逗号分隔）。未知 id 原样保留：旧版本导入新备份后再升级不应重复弹。 */
    fun parseSeen(raw: String?): Set<String> =
        raw.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    /** 已看 id 的稳定编码：去重、去空白、排序、逗号分隔；空集合编码为空串。 */
    fun encodeSeen(ids: Iterable<String>): String =
        ids.asSequence().map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().joinToString(",")

    /** 当前生效的已看集合：新键 + 旧版全局提示的兼容映射。 */
    fun seenIds(raw: String?, legacyThreadHintDismissed: Boolean): Set<String> {
        val out = parseSeen(raw).toMutableSet()
        if (legacyThreadHintDismissed) out += LEGACY_THREAD_HINT_ID
        return out
    }

    /**
     * 备份导入时「已看提示 id」的合并：按 id 并集，保留未知 id（新版本写入的提示）。
     *
     * 返回合并后的编码；incoming 为空或没有带来任何新 id 时返回 null（调用方不写回）。
     * 与布尔类 seen flag 的「或」不同——这里一个字符串里装着多条 id，必须逐条并集。
     */
    fun mergeSeenIds(localRaw: String?, incomingRaw: String?): String? {
        val local = parseSeen(localRaw).toMutableSet()
        val incoming = parseSeen(incomingRaw)
        return if (incoming.isNotEmpty() && local.addAll(incoming)) encodeSeen(local) else null
    }

    // ------------------------------------------------------------ 使用说明视图

    /** 使用说明搜索：按标题、正文与分组名做大小写不敏感包含匹配；空查询返回全部。 */
    fun search(query: String): List<GuideTopic> {
        val q = query.trim()
        if (q.isEmpty()) return topics
        return topics.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.body.contains(q, ignoreCase = true) ||
                it.section.title.contains(q, ignoreCase = true)
        }
    }

    // ------------------------------------------------------------ 自检（单测守门）

    /** 重复的主题 id（正常应为空）。 */
    fun duplicateIds(): List<String> =
        topics.groupBy { it.id }.filter { it.value.size > 1 }.keys.sorted().toList()

    /** id / 标题 / 正文为空的主题 id（正常应为空）。 */
    fun blankTopicIds(): List<String> =
        topics.filter { it.id.isBlank() || it.title.isBlank() || it.body.isBlank() }.map { it.id }

    /** 被触发点引用、但内容表里不存在的主题 id（正常应为空）。 */
    fun unknownHintIds(): List<String> =
        triggerTopics.values.filter { it !in topicMap }.distinct().sorted()

    /** 被首次欢迎引用、但内容表里不存在的主题 id（正常应为空）。 */
    fun missingWelcomeIds(): List<String> =
        welcomeTopicIds.filter { it !in topicMap }.distinct().sorted()

    /** 内容表里没有被任何触发点或首次欢迎引用的主题 id（仅作盘点，不作失败条件）。 */
    fun unreferencedTopicIds(): List<String> {
        val referenced = triggerTopics.values.toSet() + welcomeTopicIds.toSet()
        return topics.map { it.id }.filter { it !in referenced }
    }

    /** 所有对外文案拼在一起，供「旧错误文案已删」类测试做全文扫描。 */
    fun allText(): String = buildString {
        topics.forEach { append(it.title).append('\n').append(it.body).append('\n') }
    }
}
