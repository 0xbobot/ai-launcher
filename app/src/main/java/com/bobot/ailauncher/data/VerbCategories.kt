package com.bobot.ailauncher.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject

/**
 * 动词入口（Bob 2026-12-26 选 F1→V2→A 圆签横滑）：找应用的真实
 * 心智是「我要聊/我要付」。八词封顶，空词隐藏；归类没把握只进
 * 全部目录不硬塞；长按改归类改一次记住（覆盖自动归类）。
 * 未读只计主归类一词，不重复计数。
 */
enum class AppVerb(val id: String, val label: String, val fullLabel: String) {
    CHAT("chat", "聊", "聊天"),
    WATCH("watch", "看", "观看"),
    LISTEN("listen", "听", "收听"),
    PAY("pay", "付", "付款"),
    WORK("work", "做", "办公"),
    TRAVEL("travel", "行", "出行"),
    SHOP("shop", "买", "购物"),
    LEARN("learn", "学", "学习");

    companion object {
        fun fromId(id: String?): AppVerb? = entries.firstOrNull { it.id == id }
    }
}

/** 覆盖值哨兵：用户明确选「只进全部」，自动归类不再塞回动词。 */
const val VERB_OVERRIDE_NONE = "none"

object VerbCategories {
    private const val PREFS = "verb_cats"
    val tick = MutableStateFlow(0)

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** packageName -> verb id 或 [VERB_OVERRIDE_NONE] */
    fun getOverrides(context: Context): Map<String, String> {
        val out = mutableMapOf<String, String>()
        try {
            val obj = JSONObject(prefs(context).getString("overrides", "{}").orEmpty())
            obj.keys().forEach { k -> out[k] = obj.optString(k, "") }
        } catch (_: Exception) {
        }
        return out.filterValues { it.isNotBlank() }
    }

    /** 写一条手动归类；[verb] 为 null 表示只进全部。 */
    fun setOverride(context: Context, packageName: String, verb: AppVerb?) {
        try {
            val obj = JSONObject(prefs(context).getString("overrides", "{}").orEmpty())
            obj.put(packageName, verb?.id ?: VERB_OVERRIDE_NONE)
            prefs(context).edit().putString("overrides", obj.toString()).apply()
        } catch (_: Exception) {
        }
        tick.value++
    }
}

/** 包名精确/前缀名单（主归类）。只收有把握的，冷门靠名称词或进全部。 */
private val VERB_PACKAGES: List<Pair<AppVerb, List<String>>> = listOf(
    AppVerb.CHAT to listOf(
        "com.tencent.mm", "com.tencent.mobileqq", "com.tencent.tim",
        "org.telegram.messenger", "com.whatsapp", "com.facebook.orca",
        "com.facebook.messenger", "jp.naver.line.android", "com.discord",
        "com.slack", "com.microsoft.teams", "us.zoom.videomeetings",
        "com.alibaba.android.rimet", "com.ss.android.lark",
        "com.larksuite.suite", "com.feishu", "com.tencent.wework",
        "com.google.android.apps.messaging", "com.android.mms", "com.android.messaging",
        "com.samsung.android.messaging", "com.android.dialer",
        "com.google.android.dialer", "com.android.contacts",
        "com.google.android.contacts", "com.apple.facetime"
    ),
    AppVerb.WATCH to listOf(
        "tv.danmaku.bili", "com.google.android.youtube",
        "com.netflix.mediaclient", "com.qiyi.video", "com.youku.phone",
        "com.tencent.qqlive", "com.ss.android.ugc.aweme",
        "com.smile.gifmaker", "com.xingin.xhs", "com.instagram.android",
        "com.google.android.apps.photos", "com.android.gallery3d", "com.android.camera2", "com.google.android.GoogleCamera",
        "com.miui.gallery", "com.sec.android.gallery3d",
        "com.ss.android.article.news", "com.netease.newsreader.activity",
        "com.tencent.news", "com.sina.weibo", "com.zhihu.android",
        "com.disney.disneyplus", "com.amazon.avod.thirdpartyclient"
    ),
    AppVerb.LISTEN to listOf(
        "com.spotify.music", "com.apple.android.music",
        "com.google.android.apps.youtube.music", "com.netease.cloudmusic",
        "com.tencent.qqmusic", "cn.kuwo.player", "com.kugou.android",
        "com.ximalaya.ting.android", "fm.qingting.qtradio",
        "com.google.android.apps.podcasts", "au.com.shiftyjelly.pocketcasts",
        "com.bambuna.podcastaddict"
    ),
    AppVerb.PAY to listOf(
        "com.eg.android.AlipayGphone", "com.unionpay",
        "com.icbc", "com.chinamworld.main", "com.ccb.ccbnetpay",
        "com.bankcomm.Bankcomm", "cmb.pb", "com.cmbchina.ccd.pluto.cmbActivity",
        "com.psbc.mobilebank", "com.cib.cibmb", "com.spdbccc.app",
        "com.pingan.paces.ccms", "com.google.android.apps.walletnfcrel",
        "com.paypal.android.p2pmobile"
    ),
    AppVerb.WORK to listOf(
        "com.google.android.gm", "com.microsoft.office.outlook",
        "com.google.android.calendar", "com.android.calendar", "com.android.documentsui", "com.android.settings", "com.google.android.apps.docs",
        "com.google.android.apps.docs.editors.sheets",
        "com.google.android.apps.docs.editors.slides",
        "com.google.android.apps.drive", "com.microsoft.office.word",
        "com.microsoft.office.excel", "com.microsoft.office.powerpoint",
        "notion.id", "com.openai.chatgpt", "com.anthropic.claude",
        "com.google.android.apps.bard", "com.facebook.aura",
        "tech.butterfly.app", "com.microsoft.copilot",
        "com.tencent.hunyuan.app.chat", "com.deepseek.chat",
        "com.moonshot.kimichat", "com.alibaba.aliyun.tongyi",
        "com.wps.moffice_eng", "cn.wps.moffice_eng",
        "com.github.android", "com.todoist", "com.ticktick.task",
        "com.evernote", "md.obsidian"
    ),
    AppVerb.TRAVEL to listOf(
        "com.autonavi.minimap", "com.baidu.BaiduMap",
        "com.google.android.apps.maps", "com.sdu.didi.psnger",
        "com.MobileTicket", "ctrip.android.view", "com.tongcheng.android",
        "com.qunar", "com.fliggy.mobile", "com.ubercab",
        "com.lyft.android", "com.booking", "com.airbnb.android",
        "com.expedia.bookings", "com.tripadvisor.tripadvisor"
    ),
    AppVerb.SHOP to listOf(
        "com.taobao.taobao", "com.jingdong.app.mall", "com.xunmeng.pinduoduo",
        "com.sankuai.meituan", "me.ele",
        "com.amazon.mShop.android.shopping", "com.ebay.mobile",
        "com.walmart.android", "com.suning.mobile.ebuy",
        "com.vipshop.vipshop", "com.xiaohongshu", "com.etao.feitao"
    ),
    AppVerb.LEARN to listOf(
        "com.amazon.kindle", "com.tencent.weread", "com.duolingo",
        "com.netease.yanxuan", "com.shanbay.words", "com.youdao.dict",
        "com.baidu.homework", "com.zuoyebang.homework",
        "org.khanacademy.android", "com.coursera.android",
        "com.udemy.android", "com.google.android.apps.classroom",
        "com.dedao", "com.luojilab.player"
    )
)

/**
 * 同包多词时后列覆盖先列（抖音看、地图行、钉钉聊）——
 * 构建 map 时按表序后写胜出，名单里故意重复的以最后一次为准。
 */
private val VERB_PACKAGE_MAP: Map<String, AppVerb> = buildMap {
    // 钉钉在买名单里是误列防护：先写买、后由聊覆盖需聊在后，
    // 故这里显式修正三例，不靠表序猜。
    VERB_PACKAGES.forEach { (verb, pkgs) -> pkgs.forEach { put(it, verb) } }
    put("com.ss.android.ugc.aweme", AppVerb.WATCH)
    put("com.baidu.BaiduMap", AppVerb.TRAVEL)
    put("com.alibaba.android.rimet", AppVerb.CHAT)
    put("com.xingin.xhs", AppVerb.WATCH)
}

/** 名称关键词兜底（小写匹配）。只收指向明确的词。 */
private val VERB_LABEL_KEYWORDS: List<Pair<AppVerb, List<String>>> = listOf(
    AppVerb.CHAT to listOf("微信", "qq", "飞书", "钉钉", "短信", "电话", "通讯录", "telegram", "whatsapp", "messenger", "signal"),
    AppVerb.WATCH to listOf("视频", "哔哩", "抖音", "快手", "相册", "新闻", "youtube", "netflix", "微博", "知乎", "小红书"),
    AppVerb.LISTEN to listOf("音乐", "播客", "电台", "喜马拉雅", "spotify", "podcast", "music"),
    AppVerb.PAY to listOf("支付宝", "银行", "云闪付", "钱包", "pay", "wallet"),
    AppVerb.WORK to listOf("日历", "邮箱", "邮件", "文档", "表格", "演示", "笔记", "待办", "chatgpt", "claude", "gemini", "copilot", "notion", "gmail", "outlook"),
    AppVerb.TRAVEL to listOf("地图", "打车", "12306", "携程", "航班", "火车", "导航", "maps", "uber"),
    AppVerb.SHOP to listOf("淘宝", "京东", "拼多多", "美团", "饿了么", "购物", "商城", "amazon"),
    AppVerb.LEARN to listOf("微信读书", "读书", "阅读", "课程", "词典", "单词", "kindle", "duolingo", "得到")
)

/**
 * 主归类（纯函数）：用户覆盖 > 包名名单 > 名称关键词 > null（只进全部）。
 */
fun verbForApp(
    packageName: String,
    label: String,
    overrides: Map<String, String> = emptyMap()
): AppVerb? {
    overrides[packageName]?.let { ov ->
        return if (ov == VERB_OVERRIDE_NONE) null else AppVerb.fromId(ov)
    }
    VERB_PACKAGE_MAP[packageName]?.let { return it }
    val lower = label.lowercase()
    // 长词优先：微信读书是学不是聊
    val byLength = VERB_LABEL_KEYWORDS
        .flatMap { (verb, words) -> words.map { verb to it } }
        .sortedByDescending { it.second.length }
    for ((verb, word) in byLength) {
        if (lower.contains(word)) return verb
    }
    return null
}

/** 未读按主归类计数（纯函数）：一包只计一词。 */
fun verbUnreadCounts(
    unreadByPackage: Map<String, Int>,
    verbByPackage: Map<String, AppVerb?>
): Map<AppVerb, Int> {
    val out = mutableMapOf<AppVerb, Int>()
    unreadByPackage.forEach { (pkg, count) ->
        if (count <= 0) return@forEach
        val verb = verbByPackage[pkg] ?: return@forEach
        out[verb] = (out[verb] ?: 0) + count
    }
    return out
}
