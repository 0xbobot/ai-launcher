package com.bobot.ailauncher.data

/**
 * 意图注册表（Bob 2026-12-27 三期一起做）：一份事实源，四种用法。
 *
 * 此前四套并行：搜索词表（AppSearchIndex.keywordPackages）、能力表
 * （capabilities.json 深链）、动词签分类（VerbCategories）、模型提示词
 * 手写 id——同一句「聊天」点签 6 个、打字 3 个，提示词里 calendar/mail
 * 与能力表已漂移。现在：
 * - 签 = 预置查询（[AppVerb] 意图，归类走 [verbForApp]）；
 * - 打字 = 别名命中同一意图，展开同一组应用（[verbsForQuery] +
 *   [aliasFragments]，与签同标题同排序口径在调用方）；
 * - 深链 = 能力表执行层不变，意图经 [IntentDef.capabilityId] 关联；
 * - 模型 = 只认能力表 id，提示词由 [llmCapabilityList] 从能力表生成，
 *   不再手写；未覆盖才问，答案经选择器回写校准（UserIntentMapping）。
 * 校准统一覆盖层：长按改归类（VerbCategories 覆盖）、AI 标记
 * （CustomCategories mapping）、选择器点名（UserIntentMapping）三处
 * 写入，签/搜索展开/深链点按都读同一组覆盖，不再各读各的。
 *
 * 误展开底线：动词展开只认完整词/别名（查询包含别名且别名 ≥2 字），
 * 单字「聊」只走名称匹配，不吞名字带聊的应用。
 */
data class IntentDef(
    val id: String,
    val fullLabel: String,
    /** 一字签（无签意图为 null） */
    val chipLabel: String?,
    val verb: AppVerb?,
    /** 别名 → 包名片段（搜索关键词层，源自原 keywordPackages） */
    val aliases: Map<String, List<String>>,
    /** 关联的能力表 id（深链执行），无深链为 null，不硬凑 */
    val capabilityId: String? = null
)

object IntentRegistry {

    private fun alias(
        word: String,
        verb: AppVerb?,
        vararg fragments: String
    ): Triple<String, AppVerb?, List<String>> = Triple(word, verb, fragments.toList())

    /** 全部别名条目：词 → 所属动词（可空）→ 包名片段。原搜索词表整表迁入。 */
    private val aliasEntries: List<Triple<String, AppVerb?, List<String>>> = listOf(
        alias("打车", AppVerb.TRAVEL, "didi", "t3go", "caocao", "autonavi", "baidumap"),
        alias("叫车", AppVerb.TRAVEL, "didi", "t3go", "caocao"),
        alias("导航", AppVerb.TRAVEL, "autonavi", "baidumap", "tencent.map", "navi"),
        alias("地图", AppVerb.TRAVEL, "autonavi", "baidumap", "tencent.map"),
        alias("地铁", AppVerb.TRAVEL, "autonavi", "baidumap", "tencent.map", "metro"),
        alias("外卖", AppVerb.SHOP, "meituan", "ele.me", "eleme"),
        alias("点餐", AppVerb.SHOP, "meituan", "ele.me", "eleme"),
        alias("购物", AppVerb.SHOP, "taobao", "jingdong", "pinduoduo", "vipshop", "suning"),
        alias("网购", AppVerb.SHOP, "taobao", "jingdong", "pinduoduo"),
        alias("买东西", AppVerb.SHOP, "taobao", "jingdong", "pinduoduo"),
        alias("支付", AppVerb.PAY, "alipay", "unionpay", "tencent.mm"),
        alias("付款", AppVerb.PAY, "alipay", "unionpay"),
        alias("银行", AppVerb.PAY, "icbc", "ccb.start", "cmbchina", "bank"),
        alias("音乐", AppVerb.LISTEN, "cloudmusic", "qqmusic", "kugou", "kuwo", "music"),
        alias("听歌", AppVerb.LISTEN, "cloudmusic", "qqmusic", "kugou", "kuwo", "music"),
        alias("歌", AppVerb.LISTEN, "cloudmusic", "qqmusic", "kugou", "kuwo", "music"),
        alias("歌曲", AppVerb.LISTEN, "cloudmusic", "qqmusic", "kugou", "kuwo", "music"),
        alias("视频", AppVerb.WATCH, "qiyi.video", "qqlive", "youku", "mgtv.tv", "bili", "youtube"),
        alias("看剧", AppVerb.WATCH, "qiyi.video", "qqlive", "youku", "mgtv.tv"),
        alias("剧", AppVerb.WATCH, "qiyi.video", "qqlive", "youku", "mgtv.tv"),
        alias("电影", AppVerb.WATCH, "qiyi.video", "qqlive", "youku", "mgtv.tv", "bili", "youtube"),
        alias("拍照", AppVerb.WATCH, "mtxx", "lemon", "camera"),
        alias("修图", AppVerb.WATCH, "mtxx", "lemon"),
        alias("浏览器", AppVerb.WORK, "quark", "ucmobile", "chrome", "browser"),
        alias("上网", AppVerb.WORK, "quark", "ucmobile", "chrome", "browser"),
        alias("邮件", AppVerb.WORK, "mobimail", "qqmail", "mail", "email"),
        alias("邮箱", AppVerb.WORK, "mobimail", "qqmail", "mail", "email"),
        alias("日历", AppVerb.WORK, "calendar"),
        alias("日程", AppVerb.WORK, "calendar"),
        alias("备忘", AppVerb.WORK, "note", "notion", "weread"),
        alias("记东西", AppVerb.WORK, "note", "notion", "memo"),
        alias("笔记", AppVerb.WORK, "note", "notion", "youdao"),
        alias("记事", AppVerb.WORK, "note", "memo"),
        alias("办公", AppVerb.WORK, "rimet", "lark", "wps", "dingtalk"),
        alias("开会", AppVerb.WORK, "rimet", "lark", "tencentmeeting", "zoom"),
        alias("聊天", AppVerb.CHAT, "tencent.mm", "mobileqq", "lark"),
        alias("社交", AppVerb.CHAT, "tencent.mm", "xiaohongshu", "weibo", "douyin", "zhihu"),
        alias("刷视频", AppVerb.WATCH, "aweme", "gifmaker", "bili", "youtube"),
        alias("短视频", AppVerb.WATCH, "aweme", "gifmaker"),
        alias("看书", AppVerb.LEARN, "weread", "dragon.read", "qidian", "zhihu"),
        alias("阅读", AppVerb.LEARN, "weread", "dragon.read", "kindle"),
        alias("小说", AppVerb.LEARN, "dragon.read", "qidian"),
        alias("旅游", AppVerb.TRAVEL, "ctrip", "qunar", "taobao.trip"),
        alias("订票", AppVerb.TRAVEL, "ctrip", "mobileticket", "qunar"),
        alias("火车票", AppVerb.TRAVEL, "mobileticket", "ctrip"),
        alias("高铁", AppVerb.TRAVEL, "mobileticket", "ctrip"),
        alias("航班", AppVerb.TRAVEL, "ctrip", "qunar", "taobao.trip", "flight", "umetrip", "variflight"),
        alias("机票", AppVerb.TRAVEL, "ctrip", "qunar", "taobao.trip", "flight", "umetrip", "variflight"),
        alias("酒店", AppVerb.TRAVEL, "ctrip", "qunar", "meituan"),
        alias("运动", null, "keep", "codoon", "gps"),
        alias("健身", null, "keep", "codoon", "gps"),
        alias("跑步", null, "keep", "codoon"),
        alias("输入法", null, "inputmethod", "sogou", "iflytek"),
        alias("天气", null, "weather"),
        alias("新闻", AppVerb.WATCH, "news", "toutiao", "tencent.news"),
        alias("资讯", AppVerb.WATCH, "news", "toutiao"),
        // 动词完整词别名：打字与点签同结果（片段为空，展开靠归类）
        alias("观看", AppVerb.WATCH),
        alias("收听", AppVerb.LISTEN),
        alias("出行", AppVerb.TRAVEL),
        alias("学习", AppVerb.LEARN)
    )

    /** 八个动词意图 + AI 意图（AI 不再是特例判定之外的孤例，归类走 isAiApp）。 */
    val intents: List<IntentDef> = AppVerb.entries.map { verb ->
        IntentDef(
            id = verb.id,
            fullLabel = verb.fullLabel,
            chipLabel = verb.label,
            verb = verb,
            aliases = aliasEntries.filter { it.second == verb }
                .associate { it.first to it.third },
            capabilityId = when (verb) {
                AppVerb.CHAT -> "liaotian"
                AppVerb.LISTEN -> "yinyue"
                AppVerb.WATCH -> "shipin"
                AppVerb.TRAVEL -> "daohang"
                AppVerb.SHOP -> "taobao"
                AppVerb.PAY -> "zhifubao"
                AppVerb.WORK -> "feishu"
                AppVerb.LEARN -> null
            }
        )
    } + IntentDef(
        id = "ai",
        fullLabel = "AI 应用",
        chipLabel = "AI",
        verb = null,
        aliases = mapOf("ai" to emptyList(), "人工智能" to emptyList())
    )

    /** 搜索关键词层：别名 → 包名片段（与原 keywordPackages 同内容同口径）。 */
    val aliasFragments: Map<String, List<String>> =
        aliasEntries.associate { it.first to it.third }
            .filterValues { it.isNotEmpty() }

    /**
     * 查询命中的动词意图（纯函数）：查询包含 ≥2 字别名才展开该类；
     * 单字别名（歌/剧）只走片段层不展开整类，避免误吞。
     */
    fun verbsForQuery(q: String): Set<AppVerb> =
        aliasEntries
            .filter { it.second != null && it.first.length >= 2 && q.contains(it.first) }
            .mapNotNull { it.second }
            .toSet()

    /** 查询是否命中 AI 意图（纯函数）：整词 ai / 人工智能。 */
    fun isAiQuery(q: String): Boolean =
        q == "ai" || q.contains("人工智能")

    /**
     * 模型提示词的能力清单由能力表生成（纯函数）：id(标签) 逗号分隔，
     * 与白名单同源，漂移根除。
     */
    fun llmCapabilityList(capabilities: List<Capability>): String =
        capabilities.joinToString(", ") { "${it.id}(${it.label})" }
}
