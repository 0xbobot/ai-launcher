package com.bobot.ailauncher.data

import android.app.PendingIntent

/**
 * 首页智能卡片（第一阶段，447/v1.2.0，设计稿 smart-card-design.md §4）：
 * 从零做的独立叠层，与简报并存，不长在简报里；第二阶段成熟后才替换简报。
 *
 * 卡片结构固定：来源标签＋一句话事实（含截止点）＋（可选）一行准备清单＋
 * 一个下一步动作按钮。没有标题党、没有解释行、没有“为什么是这条”的说明。
 *
 * 本文件只放数据模型与纯逻辑（排序/去重/跳过/过期），不碰 Android 框架，
 * JVM 单测锁死（SmartCardLogicTest）。
 */
enum class SmartCardKind {
    /** 账单到期（短信主路径，通知兜底） */
    BILL,
    /** 体检/预约准备（短信主路径，通知兜底） */
    APPOINTMENT,
    /** 日程/会议（本机日历，第十二批）：会议类开始前 30 分钟、
     * 非会议日程开始前 2 小时出现，过了结束时间消失 */
    CALENDAR,
    /** 未接来电回拨（只走通知，不读通话记录） */
    MISSED_CALL,
    /** 快递/外卖/航班等有时效的通知 */
    NOTIFICATION,
    /** 首次加载的引导卡（设计稿 §4.7）：介绍场景、引导接来源，不是一件真事项 */
    GUIDE,
    /** 首次安装设默认桌面（Bob 2026-11-14 07:33 亲令）：一次性提示，
     * 应用推的；只在首次运行且还不是默认桌面时出现，问一次、答完即关。
     * 无截止点（deadlineMs = Long.MAX_VALUE，永不过期）；排序垫底
     * （sortMs = Long.MAX_VALUE，有时效真卡之后、引导卡之前）。 */
    DEFAULT_LAUNCHER,
    /** 节点一「今天 / 明天一览」：起床窗出今天一览、睡前窗（21:30）
     * 出明天一览；三行（天气＋第一场会＋未读），排在有时效真卡之后、
     * 设默认卡之前；点「我知道了」当天不再出（id 按日拼）。 */
    DAY_OVERVIEW,
    /** 应用更新（第四十五批，Bob 2026-11-10 定稿，设计见
     * upgrade-reminder-card-design.md；智能卡片设计稿 §4.9）：
     * 有新版时出一张卡（id＝update|<versionCode>），一张卡走完
     * “有新版本 → 正在下载 → 下载好了 → 安装”全程；无截止点，
     * 只随版本走（装上新版消失，来新版换新卡）。平时排在有时效真卡
     * 之后、引导卡之前；强更（forceUpdate）置顶、不可划走、
     * 不出「我知道了」。 */
    UPDATE
}

/** 卡片的下一步动作：点它就算处理完一张——除了第十九批的有时间段提醒
 * （CALENDAR / APPOINTMENT）：时间段内点动作不摘卡（见
 * SmartCardActions.shouldKeepCardAfterAction），只有「我知道了」或过了
 * 截止点才摘。 */
sealed class SmartCardAction {
    /** 打开短信会话（smsto: 地址） */
    data class SmsThread(val address: String) : SmartCardAction()

    /** 打开拨号器并填好号码（ACTION_DIAL，不直接拨号，不用权限） */
    data class Dial(val number: String) : SmartCardAction()

    /**
     * 打开已装应用（去还款落到用户真正用的那家银行/支付应用，见 SmartCardActions）。
     * [deepLinkUri] 非空时先试深链直达应用内页面（还款页），打不开或
     * 没接住时退回打开应用本体——深链是社区核实的地址（非官方文档、
     * 未在真机上逐条验证），执行层必须带解析校验＋退回兜底，不许只认深链。
     */
    data class LaunchApp(
        val packageName: String,
        val deepLinkUri: String? = null
    ) : SmartCardAction()

    /** 点通知自带的 contentIntent，直达应用内页面（快递取件码/航班值机等） */
    data class OpenNotification(val pendingIntent: PendingIntent?) : SmartCardAction()

    /** 加入会议 / 看日程（第十二批，日历卡）：有会议链接直开链接，
     * 无链接打开日历应用（再兜底事件详情）。走
     * performAction 执行（CalendarMeeting.openCalendarEvent 同一条链），
     * 成功打开后按第十九批口径：时间段内不算处理完、卡片不摘（见
     * SmartCardActions.shouldKeepCardAfterAction），只有「我知道了」
     * 或过了截止点才摘。 */
    data class CalendarEvent(
        val eventId: Long,
        val meetingUrl: String?
    ) : SmartCardAction()

    /** 引导卡的“连接”：去接上某个来源（UiPrefs 连接器 key）。
     * 不走 performAction——接来源要弹应用内显著披露/系统框，得由宿主
     * 拿 opener 执行；performAction 里遇见它只返回 false（防御分支）。 */
    data class Connect(val connectorKey: String) : SmartCardAction()

    /**
     * 预约卡的“帮我建提醒”（第十一批，设计稿 §3）：在系统日历里建一个
     * 提醒事件（时间地点＋准备清单）。不走 performAction——建提醒要先
     * 拿 WRITE_CALENDAR 授权（说明＋系统框），得由宿主拿 opener 执行；
     * performAction 里遇见它只返回 false（防御分支）。
     * [fallback] 是拒绝授权或建提醒失败时退回的动作（看预约：短信会话
     * 或通知自己的跳转）；建完提醒后仓库也会把卡片动作换成它，避免重复建。
     */
    data class CreateReminder(
        /** 提醒事件开始时间（毫秒） */
        val startMs: Long,
        /** 提醒事件结束时间（毫秒） */
        val endMs: Long,
        /** 事件标题（如“体检预约 08:00–09:00”） */
        val title: String,
        /** 地点（提不到为空，不硬凑） */
        val place: String?,
        /** 备注＝准备清单（体检才有） */
        val description: String?,
        /** 是否体检类（体检的提醒时间按禁食截止点：前一晚 20:00） */
        val isCheckup: Boolean,
        /** 退回动作（看预约） */
        val fallback: SmartCardAction
    ) : SmartCardAction()

    /** 升级卡的动作（第四十五批，Bob 2026-11-10 定稿，设计见
     * upgrade-reminder-card-design.md §4）：去更新／安装／重试是同一
     * 个动作，执行时按当下状态分流（见 SmartCardActions.performUpdateAction）：
     * 已下好同版本包 → 弹系统安装提示；下载中 → 不动（按钮已藏起，
     * 误触也不重下）；其余 → OtaDownloader.start 开始／重试下载。
     * 点动作成功不摘卡（shouldKeepCardAfterAction 对 UPDATE 恒 true）：
     * 一张卡走完“有新版本 → 正在下载 → 下载好了 → 安装”全程，
     * 只有装上新版（versionCode 追上）或点「我知道了」才消失。 */
    data class Update(val info: OtaInfo) : SmartCardAction()

    /** 打开系统默认桌面设置（首次安装设默认卡用，Bob 2026-11-14 07:33
     * 亲令）：与设置页「默认桌面」行同一套动作（openHomeSettings，
     * Settings.ACTION_HOME_SETTINGS），不在这里另发明入口。
     * performAction 里执行：成功发出才 markDone（问过即关，成功与否
     * 都关——退出来没设也关，见 SmartCardRepository）；发不出去
     * （异常）返回 false、不摘卡，卡片留着（可重试或取消）。 */
    object OpenHomeSettings : SmartCardAction()
}

/** 卡片两个响应的按钮文案（设计稿 §4.2；第十二批 Bob 2026-11-09 定）：
 * 左“我知道了”不动；右按钮不再写“下一步”几个字（第十一批通用文案作废），
 * 显示该卡 [SmartCard.actionLabel]——下一步的意图（去还款 / 帮我建提醒 /
 * 看预约 / 回拨 / 打开看看 / 加入会议 / 看日程 / 按来源给动作起名）。
 * 单测逐字锁死（SmartCardButtonCopyTest）。 */
const val SMART_CARD_DISMISS_LABEL = "我知道了"

/**
 * 首次安装设默认桌面卡（Bob 2026-11-14 07:33 亲令，07:39 纠正文案方向）：
 * 文案只写一句话、不列好处清单（Bob 07:39：“不要写长、不要把 4 条好处
 * 都列出来。只要一句话、简洁一点，让用户知道设了默认桌面体验会更好
 * 就行，还要有对话的感觉”）。那 4 条核实到的好处（快捷操作更多／按
 * Home 键回到这个桌面／未读消息／智能卡片和 Dock 智能排序）只作内部
 * 依据、不上卡片；应用间跳转确认弹窗未验证，绝不写成好处。
 * 文案三原则逐字锁死（SmartCardDefaultLauncherTest）：讲清楚（设默认
 * 是什么：按 Home 键回到这里）、不造新词（“默认桌面”“Home 键”都是
 * 系统与设置页已有的说法）、有对话感（“吧”“以后”“用起来更顺手”）。
 * 左按钮是「取消」（不是通用的「我知道了」），右按钮是「去设置」。
 */
const val DEFAULT_LAUNCHER_CARD_ID = "default_launcher"
const val DEFAULT_LAUNCHER_SOURCE_LABEL = "AI桌面"
const val DEFAULT_LAUNCHER_CARD_FACT = "把 AI桌面设为默认桌面吧，以后按 Home 键就回到这里，用起来更顺手。"
const val DEFAULT_LAUNCHER_ACTION_LABEL = "去设置"
const val DEFAULT_LAUNCHER_DISMISS_LABEL = "取消"

/**
 * 卡片右下方应用小标的目标应用（第十一批，Bob 定“要小、要优雅”）：
 * 只存包名＋应用名（UI 层按包名取真实图标）；只做展示、不可点。
 * 账单＝还款目标应用；预约＝日历（建提醒的目标；建完提醒后是看预约
 * 的目标应用）；未接来电＝电话；快递/航班＝通知所属应用。
 * 第二十五批：日历卡小标改成事件所在的日历账户名（如“豆包日历”），
 * 不是用来打开的日历应用——账户名没有包名可取图标，packageName
 * 为 null 时 UI 只画文字、不画图标（见 AppSubscript）。
 */
data class TargetApp(
    val packageName: String?,
    /** 应用显示名（PackageManager 读到的真实标签）；日历卡是账户显示名 */
    val label: String
)

data class SmartCard(
    /** 稳定 id：同一件事刷新前后 id 不变（处理/跳过状态靠它持久化） */
    val id: String,
    val kind: SmartCardKind,
    /** 用户看到的来源标签：短信 / 未接来电 / 通知 */
    val sourceLabel: String,
    /** 一句话事实（含截止点），不写成“你的 XX”（身份未确认） */
    val fact: String,
    /** 可选的一行准备清单：由大模型读脱敏原文生成、异步填上
     * （第十二批；构建时为 null——体检写死模板已作废，没回来就是没有，
     * 不贴模板）。异步结果走仓库的 prepById，UI 层按 id 覆盖本字段。 */
    val prep: String?,
    /** 脱敏后的原文（第十二批）：只供大模型生成准备清单用，不展示。
     * 只有预约卡（短信）与日程卡（日历）才带，其余为 null；发之前已在
     * 本地脱敏（SmartCardPrep.sanitizeForLlm），原文不出仓库。 */
    val prepSource: String? = null,
    /**
     * 动作含义（第十二批起也是右按钮的文案来源）：去还款 / 帮我建提醒 /
     * 看预约 / 回拨 / 打开看看 / 加入会议 / 看日程 / 按来源给动作起名。
     * 预约卡没建过提醒时是“帮我建提醒”，建完提醒后变回“看预约”。
     */
    val actionLabel: String,
    /** 左按钮文案（默认「我知道了」；设默认卡是「取消」，见
     * DEFAULT_LAUNCHER_DISMISS_LABEL——UI 层按本字段画左按钮）。 */
    val dismissLabel: String = SMART_CARD_DISMISS_LABEL,
    /** 排序键：最早截止的在最上面（体检按禁食截止 20:00 排，比开始时间更早） */
    val sortMs: Long,
    /** 过了这个点卡片即消失（账单＝到期日 23:59；预约＝结束时间；未接来电＝通知后 24 小时） */
    val deadlineMs: Long,
    val action: SmartCardAction,
    /** 去重键：同一件事在短信和通知里同时出现只留一条（短信那条为准） */
    val sourceKey: String,
    /** 未接来电的联系人姓名（接了联系人才有，没有只显示号码） */
    val contactName: String? = null,
    /** 出现窗口起点：账单＝到期前 2 天，预约＝开始前 24 小时，其他＝来源到达时间 */
    val appearFromMs: Long = 0L,
    /**
     * 时间段起点（毫秒；第十九批，设计稿 §4.2）：CALENDAR＝事件开始时间，
     * APPOINTMENT＝预约开始时间；其余种类没有时间段，填 0。只供「进行中 · 」
     * 前缀的分段判断用，不改去重键、排序、截止点、prepSource。
     */
    val windowStartMs: Long = 0L,
    /** 右下方应用小标的目标应用（第十一批；引导卡与“已经连上了”反馈卡没有） */
    val targetApp: TargetApp? = null,
    /** 预约卡已建过提醒（第十一批）：卡上显示“已建提醒”，动作已换回
     * 看预约（防重复建）。只对 APPOINTMENT 卡有意义。 */
    val reminderCreated: Boolean = false,
    /** 下载进度 0..1（第四十五批，升级卡下载中才有）：UI 在事实下方画
     * 进度条；其余卡为 null，不画。 */
    val progress: Float? = null,
    /** 藏起右按钮（第四十五批）：升级卡下载中右按钮先收起来（下载中
     * 没什么可点的）；其余卡为 false。 */
    val hideActionButton: Boolean = false,
    /** 藏起左按钮「我知道了」（第四十五批）：强更升级卡不出「我知道了」；
     * 其余卡为 false。 */
    val hideDismissButton: Boolean = false,
    /** 置顶（第四十五批）：强更升级卡排在最上面（sortMs＝Long.MIN_VALUE），
     * 自动轮换停住（见 carouselShouldAutoRotate）；其余卡为 false。 */
    val pinned: Boolean = false,
    /** 结论句加粗（第四十八批「今天一览」重设计）：fact 第一行是结论句
     * （lead），UI 把它画成 SemiBold、其余行 Medium；其余卡为 false。 */
    val leadBold: Boolean = false,
    /** 场景键（线①本机记忆）：跨次复用的场景族，只放低敏标识或 hash；
     * 空表示不进学习（引导/设默认/升级卡）。 */
    val scenarioKey: String = "",
    /** 本次事项键（线①）：这一次事项的指纹，落盘时再 hash，不原样存。 */
    val occurrenceKey: String = "",
    /** 已有联系人名（线①记忆提示）：只有构建器已解析出才填，不猜人名。 */
    val memoryContactLabel: String? = null,
    /** 清洗后地点（线①记忆提示）：只有已有地点才填，门牌等已 mask。 */
    val memoryPlaceLabel: String? = null
) {
    /** 未接来电卡片显示的称呼：有人名显示人名，否则显示号码 */
    val displayName: String
        get() = contactName ?: when (action) {
            is SmartCardAction.Dial -> action.number
            else -> ""
        }
}

/** 排序并列时的种类优先级：有明确下一步动作的在前（设计稿 §4.3） */
internal fun kindRank(kind: SmartCardKind): Int = when (kind) {
    SmartCardKind.BILL -> 0
    SmartCardKind.APPOINTMENT -> 1
    SmartCardKind.CALENDAR -> 2
    SmartCardKind.MISSED_CALL -> 3
    SmartCardKind.NOTIFICATION -> 4
    SmartCardKind.DAY_OVERVIEW -> 5
    // 升级卡（第四十五批）：无截止点组，有时效真卡之后、引导卡之前；
    // 与设默认卡同 sortMs（Long.MAX_VALUE）时按本优先级分先后，
    // 升级卡在设默认卡之前。
    SmartCardKind.UPDATE -> 6
    SmartCardKind.DEFAULT_LAUNCHER -> 7
    SmartCardKind.GUIDE -> 8
}

/**
 * 排序（纯函数）：按截止点排，最早截止的在最上面；截止点相同按种类优先级，
 * 再相同按 id（稳定，不抖动）。
 */
fun sortSmartCards(cards: List<SmartCard>): List<SmartCard> =
    cards.sortedWith(
        compareBy<SmartCard> { it.sortMs }
            .thenBy { kindRank(it.kind) }
            .thenBy { it.id }
    )

/**
 * 去重（纯函数）：同一 sourceKey 只留一条，候选顺序即优先级——仓库层保证
 * 短信来源的候选在前，所以先到的就是短信那条（设计稿 §4.3：同一件事只排
 * 一次，以短信那条为准）。
 */
fun dedupeSmartCards(cards: List<SmartCard>): List<SmartCard> {
    val seen = mutableSetOf<String>()
    return cards.filter { seen.add(it.sourceKey) }
}

/** 是否已过截止点（纯函数）：过了即消失，最迟 1 分钟内摘掉（分钟 ticker 驱动） */
fun isCardExpired(card: SmartCard, nowMs: Long): Boolean = nowMs > card.deadlineMs

/** 时间段内正文前缀（第十九批，设计稿 §4.2）：开始后、结束前正文前加
 * 「进行中 · 」，只做展示，不改去重键、排序、截止点、prepSource。 */
const val SMART_CARD_IN_PROGRESS_PREFIX = "进行中 · "

/**
 * 是否处于时间段内（纯函数）：开始 ≤ now < 结束。windowStartMs 为 0
 * 时不是时间段提醒（账单/未接来电/快递航班没有开始时间），永不进行中。
 */
fun isInProgress(windowStartMs: Long, deadlineMs: Long, nowMs: Long): Boolean =
    windowStartMs > 0L && nowMs >= windowStartMs && nowMs < deadlineMs

/**
 * 给正文加/去「进行中 · 」前缀（纯函数，幂等）：先剥掉已有前缀再按
 * 时间段决定加不加——同一条事实在构建时与每分钟 refresh 里都可调，
 * 不会叠两层。开始那一刻由分钟 ticker 的 refresh 翻过来，不另起计时器。
 */
fun withInProgressPrefix(
    fact: String,
    windowStartMs: Long,
    deadlineMs: Long,
    nowMs: Long
): String {
    val base = fact.removePrefix(SMART_CARD_IN_PROGRESS_PREFIX)
    return if (isInProgress(windowStartMs, deadlineMs, nowMs)) {
        SMART_CARD_IN_PROGRESS_PREFIX + base
    } else base
}

/**
 * 用户的事项提醒（设计稿 §4.2，第十四批 Bob 2026-11-10 23:43 定，取代
 * 482「本轮收起来」）：账单 BILL、预约 APPOINTMENT、日历 CALENDAR、
 * 未接来电 MISSED_CALL、快递/航班 NOTIFICATION——划过只排后面（沉到
 * 摞底），不丢。
 * 应用推的提醒（引导卡 GUIDE、设默认卡 DEFAULT_LAUNCHER、升级卡 UPDATE，
 * 以及还没落地的小贴士 TIP）不在这里——划过就丢，不沉底。
 * 新种默认走“应用推的”分支，除非明确列进这里。
 */
fun isUserMatterCard(kind: SmartCardKind): Boolean = when (kind) {
    SmartCardKind.BILL,
    SmartCardKind.APPOINTMENT,
    SmartCardKind.CALENDAR,
    SmartCardKind.MISSED_CALL,
    SmartCardKind.NOTIFICATION -> true
    SmartCardKind.GUIDE,
    SmartCardKind.DEFAULT_LAUNCHER,
    // 总览卡 DAY_OVERVIEW：应用推的——它没有沉底语义，点「我知道了」
    // 是 markDone 按日抑制（id 按日拼），不走 skip 的沉底路径。
    // 升级卡 UPDATE：应用推的——点「我知道了」是 markDone 按版本抑制
    // （id＝update|<versionCode>，本版本不再提醒，新版本是新 id），
    // 不走 skip 的沉底路径。
    SmartCardKind.DAY_OVERVIEW,
    SmartCardKind.UPDATE -> false
}

/**
 * 设默认卡是否该出现（纯函数，Bob 2026-11-14 07:33 亲令）：只在首次
 * 运行（还没问过，[asked] 为假）且当前还不是默认桌面（[isDefault]
 * 为假）时出现；问过一次、或已是默认，就不再出现。仓库层把
 * SharedPreferences 里的已问标记与 isDefaultLauncher 的结果喂进来。
 */
fun shouldShowDefaultLauncherCard(asked: Boolean, isDefault: Boolean): Boolean =
    !asked && !isDefault

/**
 * 可见卡片（纯函数）：去重 → 掐掉未到出现窗口、已处理与已过期的 →
 * 排序 → 划走的事项卡沉到摞底（第十四批，Bob 2026-11-10 23:43 定，
 * 取代 482「本轮收起来」）。
 *
 * 划走 ≠ 丢：用户的事项提醒划过只排后面——没划走的按截止点排在前面，
 * 划走的按 skippedIds 的顺序（仓库的 liveIdList，第二十九批起按划走
 * 时刻 skipAt_ 排、早划在前新划沉最后，重划刷新时刻轮转；之前按截止
 * 点排，两张都划过后重划顶卡不再轮转）排在后面，看完其他卡就轮到它；只有点第一个按钮
 * 「我知道了」（markDone）才丢掉。划走的卡一直在可见列表里，不再靠“新卡到了开新一轮”放回来——
 * shouldStartNewRound 已随旧口径删除，小贴士、升级卡的到来也不开
 * 新一轮（第十四批同一条决定）。
 */
fun visibleSmartCards(
    cards: List<SmartCard>,
    doneIds: Set<String>,
    skippedIds: List<String>,
    nowMs: Long
): List<SmartCard> {
    val skipped = skippedIds.toSet()
    val alive = dedupeSmartCards(cards)
        .filter {
            it.id !in doneIds &&
                nowMs >= it.appearFromMs && !isCardExpired(it, nowMs)
        }
    val (sunk, fresh) = alive.partition { it.id in skipped }
    val sunkInSkipOrder =
        skippedIds.mapNotNull { id -> sunk.find { it.id == id } }
    return sortSmartCards(fresh) + sunkInSkipOrder
}

/**
 * 渲染时可见卡片（纯函数）：宿主画卡前按当前时间再滤一遍——仓库列表
 * 是上一次 refresh 的结果，回桌面首帧（refresh 的 LaunchedEffect 还没
 * 跑）、分钟 ticker 停摆或空重建保留上一轮时，列表里可能还躺着已过
 * 截止点的卡（Bob 2026-12-23 21:06 实拍：17:00–18:00 的会结束三小时
 * 卡还在、还给「加入会议」）。渲染层认当前时间：过了截止点、还没到
 * 出现窗口的一律不画；日历/预约卡的「进行中 · 」前缀也按当前时间
 * 重算（与仓库 refresh 同一口径，withInProgressPrefix 幂等）。排序、
 * 去重、沉底仍归仓库的 visibleSmartCards，这里只做时间过滤与前缀，
 * 不改顺序。无截止点卡（引导/设默认/升级，deadlineMs=Long.MAX_VALUE）
 * 不受影响。
 */
fun displayableSmartCards(cards: List<SmartCard>, nowMs: Long): List<SmartCard> =
    cards
        .filter { nowMs >= it.appearFromMs && !isCardExpired(it, nowMs) }
        .map { card ->
            if (card.kind == SmartCardKind.CALENDAR ||
                card.kind == SmartCardKind.APPOINTMENT
            ) {
                card.copy(
                    fact = withInProgressPrefix(
                        card.fact, card.windowStartMs, card.deadlineMs, nowMs
                    )
                )
            } else card
        }

/**
 * 空重建是否丢了不该丢的卡（纯函数，第二十二批，卡片瞬间消失修法）：
 * 上一轮有卡、本轮可见 0 张时用——上一轮的卡里只要还有一张既没被用户
 * 处理掉（不在 doneIds 里）、也没过截止点（isCardExpired 为假）、且
 * 出现窗口已到（nowMs >= appearFromMs），它的消失就无法用正常语义
 * （点「我知道了」摘卡、过期摘卡）解释，一定是某个来源这轮没产出
 * （查询异常被吞、权限瞬间失效等），仓库应先保留上一轮、重试一次，
 * 而不是直接清栈。只看 id 与时间，不看内容。
 */
fun hasUnexplainedCardLoss(
    prevCards: List<SmartCard>,
    doneIds: Set<String>,
    nowMs: Long
): Boolean = prevCards.any { prev ->
    prev.id !in doneIds &&
        nowMs >= prev.appearFromMs &&
        !isCardExpired(prev, nowMs)
}
