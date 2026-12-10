package com.bobot.ailauncher.data

import com.bobot.ailauncher.BuildConfig
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import com.bobot.ailauncher.ui.settings.isDefaultLauncher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 智能卡片仓库（第一阶段，447/v1.2.0，设计稿 §2–§4）：
 * 短信（READ_SMS 主路径）＋通知监听＋日历（第十二批：日历卡，会议仍在
 * 简报里并存——简报按提案等日历卡验过、Bob 点头后再退，本批不动）＋
 * 用量统计（去还款落到用户真正用的银行应用）拼成一摞卡。
 *
 * - 数据只在本地处理，不上云；通知正文解析完不长期存原文（设计稿 §4.5）。
 *   例外（第十二批，Bob 2026-11-09 22:08 批复 A）：准备清单走云端大模型，
 *   只发脱敏后的原文（SmartCardPrep.sanitizeForLlm），只在用户配了 Key
 *   时才调，只有预约卡与日程卡才调，每卡最多一次，失败静默。
 * - 同一信息只在一处呈现：短信预约与日历日程是同一件事时只留短信那张
 *   （共用去重键 appt|…）。
 * - 处理/跳过状态按稳定 id 存 SharedPreferences，带截止点、过期自清。
 *   划走按卡种分（第十四批，Bob 2026-11-10 23:43 定，取代 482「本轮收
 *   起来」）：用户的事项提醒（账单/预约/日历/未接来电/快递航班）划过
 *   沉到摞底、看完其他卡就轮到它，只有点「我知道了」才丢；应用推的
 *   提醒（小贴士、升级卡、引导卡）划过就丢。不再有“新卡到了开新一轮”——
 *   划走的事项卡不用新卡来“放回来”，小贴士、升级卡的到来也不开新一轮。
 * - 卡片跟着权限走（第十三批，Bob 2026-11-10 定：双重关全改掉）：
 *   每个来源的门就是系统权限本身（消息＝READ_SMS、通知＝通知监听、
 *   日历＝READ_CALENDAR；联系人只做未接来电的名字解析、只认 READ_CONTACTS，
 *   不卡卡片；电话拨号器无独立权限、跟通知监听走），不再另设开关。UiPrefs 的 smart_connector_* 启用
 *   标志已删除——删了 API，编译器就能证明没有开关门残留。
 * - 空重建不直接清栈（第二十二批，Bob 2026-11-12 23:18 批）：一轮
 *   重建结果为空、但上一轮非空、且丢的卡无法用「已处理/已过期」解释
 *   时，先保留上一轮、300ms 后重试一次日历查询，重试仍空才真正清空；
 *   每轮 refresh 最多重试一次、不循环、不阻塞主线程。点「我知道了」
 *   摘卡与过期摘卡的语义不动。
 */
object SmartCardRepository {
    private const val TAG = "SmartCardRepository"
    private val _cards = MutableStateFlow<List<SmartCard>>(emptyList())
    val cards: StateFlow<List<SmartCard>> = _cards.asStateFlow()

    private const val PREFS = "smart_cards"
    private const val KEY_DONE_PREFIX = "done_"
    private const val KEY_SKIPPED_PREFIX = "skipped_"
    /** 每天一次整体复盘的水位（第四十四批）：上次复盘跑完的时刻（毫秒）。 */
    private const val KEY_LAST_REVIEW_MS = "daily_review_last_ms"
    /** 划走时刻（第二十九批）：沉底顺序按划走先后排——早划的在前、新划的
     * 沉最后；重划已沉底的卡刷新此时戳，轮转一圈。旧版只有 skipped_=截止
     * 点的键、没有此时戳，缺省为 0（排最前）。过期时与 skipped_ 一并清。 */
    private const val KEY_SKIP_AT_PREFIX = "skipAt_"
    private const val KEY_LAST_USED_PREFIX = "last_used_"
    private const val KEY_LAST_SMS_REFRESH = "last_sms_refresh_ms"
    /** 引导卡片只出现一次（设计稿 §4.7）：看完（滑完全部）或点 × 关掉即记下，不再弹 */
    private const val KEY_GUIDE_SEEN = "guide_seen"
    /** 引导内容已看过的版本号（设计稿 §4.7，456/v1.2.9）：换版后自动重看
     * 一次，每版引导只出现一次，不是终身一次。旧版布尔 guide_seen 只读、
     * 只做迁移（true 视为已看 v2），不再写。 */
    private const val KEY_GUIDE_SEEN_VERSION = "guide_seen_version"
    /** 引导卡片已处理完（第十四批起的口径，设计稿 §4.7 轮换推）：接上某个
     * 来源后“已经连上了”反馈给完、或反馈卡被横滑走，就当即永久记下这张，
     * 不再出现。点「我知道了」/横滑一张引导卡不再走这里——那是轮换推
     * 的“被拒一次”（放队尾，见 rejectGuideCard），不是永久记下。 */
    private const val KEY_GUIDE_DISMISSED = "guide_dismissed"
    /** 引导卡轮换队列（第十四批，设计稿 §4.7 单卡提醒轮换推，Bob
     * 2026-11-10 23:07 定）：按 GUIDE_VERSION 存的有序队列（逗号拼 id）。
     * 该版本第一次读时默认 guideCards() 的顺序（即 SMART_SOURCE_ORDER：
     * 消息、通知、日历、电话拨号器）；被拒一次放队尾、被拒两次移出
     * 队列（本版不再推）。队列空了＝本版引导走完了，宿主随即记
     * guide_seen_version。键带版本号，换版后自动从新队列开始。 */
    private const val KEY_GUIDE_QUEUE_PREFIX = "guide_queue_v"
    /** 某张引导卡本版被拒的次数（键带版本号＋卡 id）：0/1/2，2 即出局。 */
    private const val KEY_GUIDE_REJECT_PREFIX = "guide_reject_v"

    /** 预约卡已建过提醒（第十一批）：按卡片 id 记，带截止点、过期自清。
     * 建完提醒后卡片动作换回看预约（防重复建），卡上显示“已建提醒”。 */
    private const val KEY_REMINDER_CREATED_PREFIX = "reminder_created_"

    /** 设默认桌面卡已问过（Bob 2026-11-14 07:33 亲令）：问一次、答完即关，
     * 不反复追问。点「取消」/点「去设置」（Intent 成功发出）/横滑，任一
     * 响应都记下，永不再出现；Intent 发不出去不记，卡片留着（可重试或
     * 取消）。布尔标记（无截止点——问过就是问过，不像 done_ 那样过期自清）。 */
    private const val KEY_DEFAULT_LAUNCHER_ASKED = "default_launcher_asked"

    /** 设默认桌面卡是否已问过（没记过＝没问过）。 */
    fun isDefaultLauncherAsked(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DEFAULT_LAUNCHER_ASKED, false)

    /** 记下设默认桌面卡已问过（永不再出现）。 */
    fun markDefaultLauncherAsked(context: Context) {
        prefs(context).edit().putBoolean(KEY_DEFAULT_LAUNCHER_ASKED, true).apply()
    }

    /** 准备清单异步结果（第十二批）：按卡片 id 缓存的大模型返回，
     * UI 层订阅后覆盖卡片构建时的 prep（构建时为 null）。失败不写，
     * 卡片只显示事实＋动作。内存缓存，随进程走。 */
    private val _prepById = MutableStateFlow<Map<String, String>>(emptyMap())
    val prepById: StateFlow<Map<String, String>> = _prepById.asStateFlow()
    /** 查证结果缓存（试点 B 路线）：随准备清单一起按卡片 id 记，不重复查。
     * 内存缓存，随进程走；UI 不订阅，只供复核与排障。prepScope 多卡并发写，
     * 用 ConcurrentHashMap。 */
    private val _evidenceById = java.util.concurrent.ConcurrentHashMap<String, List<PrepEvidence>>()
    /** 已向大模型请求过准备清单的卡片 id（每卡最多调一次，失败也算一次，
     * 本轮不重试）。内存记，随进程走。 */
    private val prepRequested = mutableSetOf<String>()
    private val prepScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 空重建保留后重试进行中标志（第二十二批）：每轮 refresh 最多一次
     * 重试，不叠加；重试本身不再保留（allowRetry=false），不循环。 */
    private val retryInFlight = AtomicBoolean(false)

    /** 每天一次整体复盘进行中标志（第四十四批）：同一晚只跑一次，不叠加。 */
    private val reviewInFlight = AtomicBoolean(false)

    /** 顶卡划走动画复位代次（第十二批）：skip() 时加一，UI 层把
     * TopSmartCard 的组合键挂上它——同一张卡以新代次重新呈现时动画
     * 状态（offsetX/alpha）重建，不会再出现“数着卡、看不见卡”。
     * 第十四批：新一轮机制已删，代次只在 skip() 时加（“新一轮清空时
     * 加一”那半句作废）。 */
    private val _skipEpoch = MutableStateFlow(0)
    val skipEpoch: StateFlow<Int> = _skipEpoch.asStateFlow()

    /** 短信重读节流：5 分钟内不重复查短信库（查询本身便宜，但没必要每分钟查） */
    private const val SMS_REFRESH_MIN_INTERVAL_MS = 5L * 60 * 1000
    /** 空重建保留后重试一次的等待（第二十二批）：300ms，走 prepScope
     * 的 IO 调度器 delay，不阻塞主线程。 */
    private const val RETRY_DELAY_MS = 300L
    private const val DAY_MS = 24L * 60 * 60 * 1000
    private const val HOUR_MS = 60L * 60 * 1000

    /** 短信解析出的卡片缓存（15 分钟/回桌面节流重建，分钟 ticker 只重算窗口与顺序） */
    private var smsCards: List<SmartCard> = emptyList()
    private var lastNotifications: List<SimpleNotification> = emptyList()
    private val contactNameCache = mutableMapOf<String, String?>()

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 读一组带截止点的 id（过期自清），返回未过期的 id 集合 */
    private fun liveIds(context: Context, prefix: String, nowMs: Long): Set<String> {
        val p = prefs(context)
        val out = mutableSetOf<String>()
        val editor = p.edit()
        var changed = false
        for ((key, value) in p.all) {
            if (!key.startsWith(prefix) || value !is Long) continue
            if (value > nowMs) {
                out += key.removePrefix(prefix)
            } else {
                editor.remove(key)
                changed = true
            }
        }
        if (changed) editor.apply()
        return out
    }

    /** 沉底顺序（纯函数，第二十九批）：按划走时刻升序——早划的在前、
     * 新划的沉最后；没有划走时刻（旧版键）视为 0、排最前；已过截止点
     * 的先滤掉。entries 元素 = (id, 截止点 deadlineMs, 划走时刻 skipAtMs)。
     * 第二十九批之前这里按截止点排：两张卡都划过后，沉底顺序固定为
     * 截止点早的在前、再划顶卡什么都不变——Bob 2026-11-14 13:07 录屏
     * 里 8 次划卡后 6 次没反应就是这个机制（顶卡已沉底、重划不轮转）。 */
    internal fun orderSkippedIds(
        entries: List<Triple<String, Long, Long>>,
        nowMs: Long
    ): List<String> {
        return entries.filter { it.second > nowMs }
            .sortedBy { it.third }
            .map { it.first }
    }

    private fun liveIdList(context: Context, prefix: String, nowMs: Long): List<String> {
        val p = prefs(context)
        val entries = mutableListOf<Triple<String, Long, Long>>()
        val editor = p.edit()
        var changed = false
        for ((key, value) in p.all) {
            if (!key.startsWith(prefix) || value !is Long) continue
            val id = key.removePrefix(prefix)
            if (value > nowMs) {
                // 划走时刻只对 skipped_ 有意义（done_ 不沉底）；缺省 0。
                val skipAt = if (prefix == KEY_SKIPPED_PREFIX) {
                    p.getLong(KEY_SKIP_AT_PREFIX + id, 0L)
                } else {
                    0L
                }
                entries += Triple(id, value, skipAt)
            } else {
                editor.remove(key)
                editor.remove(KEY_SKIP_AT_PREFIX + id)
                changed = true
            }
        }
        if (changed) editor.apply()
        // 跳过顺序按划走先后（skipAt_ 升序），不再按截止点排。
        return orderSkippedIds(entries, nowMs)
    }

    /**
     * 引导卡片已看过的版本号：无记录为 null；旧版布尔 guide_seen == true
     * 视为已看 v2（v3 之前最新版引导），不挡 v3——Bob 设备上 452 时记下
     * 的就是旧版布尔，升到新版后 v3 五张引导卡要再出现一次。
     */
    fun guideSeenVersion(context: Context): Int? {
        val p = prefs(context)
        val stored = if (p.contains(KEY_GUIDE_SEEN_VERSION)) {
            p.getInt(KEY_GUIDE_SEEN_VERSION, 0)
        } else {
            null
        }
        return migrateLegacyGuideSeen(p.getBoolean(KEY_GUIDE_SEEN, false), stored)
    }

    /** 记下当前版本引导卡片已看过（整叠走空或点 × 关掉时记当前版本） */
    fun markGuideSeen(context: Context) {
        prefs(context).edit().putInt(KEY_GUIDE_SEEN_VERSION, GUIDE_VERSION).apply()
    }

    /** 点过“忽略”的引导卡 id（永久不再出现） */
    fun dismissedGuideIds(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_GUIDE_DISMISSED, emptySet())
            ?.toSet() ?: emptySet()

    /** 一张引导卡处理完了（接上后“已经连上了”反馈已给完、或反馈卡被横滑
     * 走）：当即永久记下，不再出现。点「我知道了」/横滑一张引导卡不
     * 走这里——那是轮换推的“被拒一次”（见 rejectGuideCard）。 */
    fun dismissGuideCard(context: Context, card: SmartCard) {
        val next = dismissedGuideIds(context) + card.id
        prefs(context).edit().putStringSet(KEY_GUIDE_DISMISSED, next).apply()
    }

    /**
     * 当前版本的引导轮换队列（有序）：没存过时默认 guideCards() 的顺序
     * （即 SMART_SOURCE_ORDER：消息、通知、日历、电话拨号器）；存过
     * （哪怕已空）就按存的走——空队列是“走完了”，不是“没存过”。
     * 队列里的旧 id（换版后不存在的卡）过滤掉，不挡新版。
     */
    fun guideQueue(context: Context): List<String> {
        val key = KEY_GUIDE_QUEUE_PREFIX + GUIDE_VERSION
        val p = prefs(context)
        if (!p.contains(key)) return guideCards().map { it.id }
        val raw = p.getString(key, "") ?: ""
        if (raw.isBlank()) return emptyList()
        val known = guideCards().map { it.id }.toSet()
        return raw.split(",").filter { it in known }
    }

    private fun saveGuideQueue(context: Context, queue: List<String>) {
        prefs(context).edit()
            .putString(KEY_GUIDE_QUEUE_PREFIX + GUIDE_VERSION, queue.joinToString(","))
            .apply()
    }

    /** 某张引导卡本版已被拒几次（0/1/2；2＝本版不再推，等引导换版）。 */
    fun guideRejectCount(context: Context, id: String): Int =
        prefs(context).getInt(
            KEY_GUIDE_REJECT_PREFIX + GUIDE_VERSION + "_" + id, 0
        )

    /**
     * 被拒一次（点「我知道了」或横滑，设计稿 §4.7 轮换推，Bob 2026-11-10
     * 23:07 定）：第一次放队尾（下次推其他来源的卡，推完再回来一次），
     * 第二次移出队列、本版不再推。键带版本号，换版后计数清零、队列重来。
     */
    fun rejectGuideCard(context: Context, card: SmartCard) {
        val prior = guideRejectCount(context, card.id)
        prefs(context).edit()
            .putInt(
                KEY_GUIDE_REJECT_PREFIX + GUIDE_VERSION + "_" + card.id,
                prior + 1
            ).apply()
        saveGuideQueue(
            context,
            guideQueueAfterReject(guideQueue(context), card.id, prior)
        )
    }

    /**
     * 记下某张预约卡已建过提醒（第十一批）：按卡片 id 记、带截止点；
     * 记完立即重建卡片——动作换回看预约、卡上显示“已建提醒”，
     * 卡片本身不摘（预约还没到，用户还可能要点开看原文）。
     */
    fun markReminderCreated(context: Context, card: SmartCard) {
        prefs(context).edit()
            .putLong(KEY_REMINDER_CREATED_PREFIX + card.id, card.deadlineMs).apply()
        refreshSms(context, force = true)
        refresh(context, lastNotifications, System.currentTimeMillis())
    }

    /** 已建过提醒的预约卡 id（未过期的那部分） */
    private fun reminderCreatedIds(context: Context, nowMs: Long): Set<String> =
        liveIds(context, KEY_REMINDER_CREATED_PREFIX, nowMs)

    /** 点下一步动作算处理完一张（仓库层立即摘掉，UI 侧先播离场动画再调这里）——
     * 除了第十九批的有时间段提醒（日历/预约）：时间段内点动作不摘卡，
     * performAction 内按 kind＋deadlineMs 判、不调这里；只有「我知道了」
     * （宿主 onIgnore 直接调这里）或过了截止点才摘。
     * 设默认卡（Bob 2026-11-14 07:33 亲令）：点「取消」走这里（宿主
     * onIgnore），点「去设置」成功发出后 performAction 也调这里——两种
     * 响应都记已问过，永不再出现；done_ 记 Long.MAX_VALUE（卡本身无
     * 截止点），与已问标记双保险（空重建的“无法解释丢失”判定认 done_）。 */
    fun markDone(context: Context, card: SmartCard) {
        if (card.kind == SmartCardKind.DEFAULT_LAUNCHER) {
            markDefaultLauncherAsked(context)
        }
        prefs(context).edit()
            .putLong(KEY_DONE_PREFIX + card.id, card.deadlineMs).apply()
        refresh(context, lastNotifications, System.currentTimeMillis())
    }

    /** 线①信号入口：先记信号、再走原摘卡/保留逻辑，防对账误记忽略。 */
    fun recordMemorySignal(
        context: Context,
        card: SmartCard,
        signal: MemorySignal,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val wake = WakeWindowStore.wakeWindowFor(context, nowMs)
        UserMemoryStore.recordSignal(
            context, card, signal, nowMs, wake.first, wake.second
        )
    }

    /** 真卡「我知道了」：按顶卡曝光分快/慢摘记信号，再 markDone。 */
    fun dismissCard(context: Context, card: SmartCard) {
        val nowMs = System.currentTimeMillis()
        val signal = UserMemoryStore.dismissSignalFor(context, card, nowMs)
        recordMemorySignal(context, card, signal, nowMs)
        markDone(context, card)
    }

    /** 顶卡曝光落账（宿主在切卡/摘卡/动作前 flush 当前段）。 */
    fun recordTopExposure(
        context: Context,
        card: SmartCard,
        exposureDeltaMs: Long,
        firstTopMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val wake = WakeWindowStore.wakeWindowFor(context, nowMs)
        UserMemoryStore.recordTopExposure(
            context, card, exposureDeltaMs, firstTopMs, nowMs,
            wake.first, wake.second
        )
    }

    /**
     * 横滑跳过（第十四批，Bob 2026-11-10 23:43 定：划走按卡种分）：
     * 用户的事项提醒（账单/预约/日历/未接来电/快递航班）划过沉到摞底——
     * 记进跳过集合，visibleSmartCards 按划走先后排后面，看完其他卡就
     * 轮到它，带截止点、过期自清；应用推的提醒（引导卡，以及还没落地的
     * 小贴士/升级卡）划过就丢——记进处理完集合，不再出现。
     * 只有点第一个按钮「我知道了」才丢用户的事项提醒（那是 markDone）。
     * 第三十四批：524 起卡片上无划走，skip() 自 523 起已无 UI 调用方；
     * 设默认卡不再经这里关闭（只有「取消」/「去设置」走 markDone 记已
     * 问过），DEFAULT_LAUNCHER 分支随横滑口径一并删掉。
     */
    fun skip(context: Context, card: SmartCard) {
        val key = if (isUserMatterCard(card.kind)) {
            KEY_SKIPPED_PREFIX + card.id
        } else {
            KEY_DONE_PREFIX + card.id
        }
        val edit = prefs(context).edit()
            .putLong(key, card.deadlineMs)
        // 第二十九批：记划走时刻（只对沉底的用户事项卡有意义——重划已
        // 沉底的卡刷新此时戳、轮转到摞底；应用推的提醒进 done_、不沉底、
        // 不读此时戳）。
        if (isUserMatterCard(card.kind)) {
            edit.putLong(KEY_SKIP_AT_PREFIX + card.id, System.currentTimeMillis())
        }
        edit.apply()
        _skipEpoch.value += 1
        refresh(context, lastNotifications, System.currentTimeMillis())
    }

    /** 三处大模型调用（准备清单/每日复盘/一览结论）共用：同一份用户配置、
     * temperature 0.2、safety_check 开，只差提示词、正文、maxTokens 与 tag。 */
    private suspend fun postLlm(
        appContext: Context, systemPrompt: String, userContent: String,
        maxTokens: Int, tag: String,
        capability: IntelligenceCapability
    ): LlmRouter.RawChatResult {
        val track = IntelligenceRouter.track(appContext, capability)
        if (track != IntelligenceTrack.OWN_KEY) {
            // 本地轨不发请求：调用方按失败静默回落，行为与没配 Key 一致。
            return LlmRouter.RawChatResult(-1, "", "local-track")
        }
        val result = LlmRouter.postChatCompletions(
            LlmConfig.getBaseUrl(appContext),
            LlmConfig.getApiKey(appContext),
            LlmConfig.getModel(appContext),
            systemPrompt,
            userContent,
            temperature = 0.2,
            maxTokens = maxTokens,
            tag = tag,
            safetyCheck = true
        )
        IntelligenceRouter.recordOutcome(
            appContext, capability, track,
            result.networkError == null && result.httpCode in 200..299
        )
        return result
    }

    /**
     * 为一张卡请求大模型准备清单（第十二批，宿主在可见卡片变化时调；
     * 试点 B 路线：Bob 2026-11-15 批 DeepSeek 全家桶 API 先本地搜/抓、
     * 再喂模型）：
     * 本地过滤（只有预约卡/日程卡）＋有脱敏原文＋没请求过＋用户配了 Key，
     * 四条全满足才调；否则直接返回（不调、不报错、不追问配 Key）。
     * 触发门（方案 5.1）：值得查的才联网（预约卡含检查项目词或机构名、
     * 日程卡有公开链接或公开场馆名），其余走老路（只喂脱敏原文）。
     * 每卡最多调一次（prepRequested 记下，失败也算一次）；搜索／抓取
     * 结果随准备清单一起按卡片 id 缓存（_evidenceById），不重复查；
     * 结果写进 prepById，UI 订阅后覆盖卡片的 prep；超时/失败/校验不过
     * 静默丢弃，卡片只显示事实＋动作。模型调用开 safety_check=high
     * （官方文档：服务端审输入输出，同时忽略客户端 temperature）。
     */
    fun requestPrep(context: Context, card: SmartCard) {
        if (!needsLlmPrep(card)) return
        val source = card.prepSource?.takeIf { it.isNotBlank() } ?: return
        if (card.id in prepRequested || _prepById.value.containsKey(card.id)) return
        val appContext = context.applicationContext
        if (!IntelligenceRouter.shouldUseModel(
                appContext, IntelligenceCapability.CARD_PREP
            )
        ) return
        prepRequested += card.id
        prepScope.launch {
            // 先本地搜/抓一次（各 10 秒超时，失败静默、不重试）；再喂模型。
            val meetingUrl = (card.action as? SmartCardAction.CalendarEvent)?.meetingUrl
            val plan = decideEvidencePlan(card.kind, source, meetingUrl)
            val evidence = runCatching { gatherEvidence(appContext, plan) }.getOrNull()
                ?: emptyList()
            if (evidence.isNotEmpty()) {
                _evidenceById[card.id] = evidence
            }
            val userContent = buildString {
                append(source)
                if (evidence.isNotEmpty()) {
                    append("\n查证结果（带出处）：\n")
                    evidence.forEachIndexed { i, e ->
                        append("${i + 1}. 《${e.title}》— ${e.url}：${e.text}\n")
                    }
                }
            }
            val prep = runCatching {
                val r = postLlm(
                    appContext, PREP_SYSTEM_PROMPT, userContent,
                    maxTokens = 200, tag = "SmartCardPrep",
                    capability = IntelligenceCapability.CARD_PREP
                )
                if (r.networkError != null || r.httpCode !in 200..299) null
                else parsePrepResponse(r.rawBody)
                    ?.let { validatePrepWithEvidence(it, source, evidence) }
            }.getOrNull()
            if (prep != null) {
                _prepById.value = _prepById.value + (card.id to prep)
            }
            // 失败静默：不写 prep、不重试（每卡一次）、不向用户报大模型错误。
        }
    }

    // ---------- 每天一次整体复盘（第四十四批，Bob 2026-11-16 定稿） ----------

    /** 复盘水位：上次复盘跑完的时刻（毫秒），存在 "smart_cards" 偏好里。 */
    private fun lastReviewMs(context: Context): Long =
        prefs(context).getLong(KEY_LAST_REVIEW_MS, 0L)

    private fun setLastReviewMs(context: Context, nowMs: Long) {
        prefs(context).edit().putLong(KEY_LAST_REVIEW_MS, nowMs).apply()
    }

    /**
     * 补跑触发：refresh() 每分钟调一次；到期（21:30 已过、上次复盘早于
     * 最近一次触发点）且配了 Key 时，在 prepScope 里跑一次 runDailyReview。
     * 没配 Key 不跑（只显示原来的规则卡片）；在途不重跑。
     * WorkManager 21:30 周期任务是主触发，这处是设备休眠醒来后的兜底。
     */
    fun maybeRunDailyReview(context: Context) {
        val appContext = context.applicationContext
        val nowMs = System.currentTimeMillis()
        if (!shouldRunReview(
                IntelligenceRouter.shouldUseModel(
                    appContext, IntelligenceCapability.DAILY_REVIEW
                ),
                lastReviewMs(appContext), nowMs
            )
        ) return
        if (!reviewInFlight.compareAndSet(false, true)) return
        prepScope.launch {
            try {
                runDailyReview(appContext)
            } finally {
                reviewInFlight.set(false)
            }
        }
    }

    /**
     * 跑一次整体复盘（suspend，在 prepScope 的 IO 调度器上跑）：
     * ①取自上次复盘以来新增的消息（通知收件箱＋短信＋当前在用通知，
     * 去重后按时间升序，最多取最新的 50 条）；②按脱敏后内容哈希过滤
     * 已判过的（判断缓存，推/不推都记）——判断缓存只决定“什么是新增”，
     * 绝不用来砍 session 历史：判过的消息早已在历史里（首判那天送进去的）；
     * ③没新内容 → 只更新水位、不调模型（正常一天就是一次调用，没新消息就是零次）；
     * ④有新内容 → 一次批量调 DeepSeek（postChatCompletions，deepseek-flash、
     * temperature 0.2、safetyCheck=true），同时带上完整的 session 历史
     * （只追加的日志：每天的新消息＋模型每轮的回复原文，见 ReviewHistoryStore；
     * 历史原样放前面、新消息只追加在末尾，前缀字节级一致，DeepSeek 的提示词
     * 缓存才能命中；调用后的命中／未命中 token 数见 LlmRouter 的 DEBUG 日志），
     * 模型回了能解析的回复就把“今天发出去的提示词＋模型回复”追加进历史；
     * ⑤判断结果全写判断缓存；
     * ⑥推的变卡片、存本地（替换上一批），refresh() 重算一次让新卡出现。
     * 失败静默、不重试、不出卡：水位在跑之前已更新（失败也算一次，
     * 沿用 requestPrep「每卡一次」的口径），下次触发点再跑。
     * 返回 true＝跑完了（有或没有新卡），false＝中途失败。
     */
    suspend fun runDailyReview(context: Context): Boolean {
        val appContext = context.applicationContext
        val nowMs = System.currentTimeMillis()
        val sinceMs = maxOf(lastReviewMs(appContext), nowMs - REVIEW_WINDOW_MS)
        // 线①本地维护独立于复盘：没 Key/断网也顺手整理已记录的习惯。
        UserMemoryStore.maintain(appContext, nowMs)
        // 水位先更新：失败也算一次（本轮不重试），下次触发点再跑。
        setLastReviewMs(appContext, nowMs)
        if (!IntelligenceRouter.shouldUseModel(
                appContext, IntelligenceCapability.DAILY_REVIEW
            )
        ) return false
        // 第四十八批：一览结论与复盘消息无关——没新消息的日子也照算（它不依赖
        // 复盘收件箱）；失败静默，不影响复盘。WorkManager 21:30 与
        // maybeRunDailyReview 补跑两路都调 runDailyReview，钩子挂这里两路都覆盖。
        computeAndStoreOverviewConclusion(appContext, nowMs)
        val messages = collectReviewMessages(appContext, sinceMs)
        if (messages.isEmpty()) return true
        val unjudged = messages.filter {
            !ReviewJudgmentStore.contains(appContext, reviewMessageHash(it))
        }
        if (unjudged.isEmpty()) return true
        val batch = unjudged.takeLast(REVIEW_PROMPT_MAX_ITEMS)
        // 完整 session 历史：只追加的日志（每天的新消息＋模型每轮的回复），
        // 原样放在今天的新消息之前发给模型；模型回了能解析的回复，就把
        // “今天发出去的提示词＋模型回复”追加进历史（只追加、不改写、
        // 不摘要、不截断），供明天原样再发——前缀字节级一致，DeepSeek 的
        // 提示词缓存（Context Caching，默认开启）才能命中系统提示词＋历史，
        // 每天只有新消息那段按未命中价算（见 DailyReview.kt 的说明）。
        val history = ReviewHistoryStore.load(appContext)
        val userContent = reviewUserPrompt(batch, nowMs, history = history)
        val result = runCatching {
            val r = postLlm(
                appContext, REVIEW_SYSTEM_PROMPT, userContent,
                maxTokens = 2000, tag = "DailyReview",
                capability = IntelligenceCapability.DAILY_REVIEW
            )
            if (r.networkError != null || r.httpCode !in 200..299) null
            else parseReviewResult(r.rawBody, nowMs)
        }.getOrNull() ?: return false
        val suggestions = result.suggestions
        // 模型给了能解析的回复就追加进历史（空/解析失败则保留旧历史，
        // 那一轮不进历史）；回复原文照存、不再脱敏（模型只见过脱敏输入，
        // 不可能复述出真实敏感信息；sanitizeForLlm 反而会误伤 hash，
        // 见 reviewHistoryAppend）。
        result.replyText?.takeIf { it.isNotBlank() }?.let {
            ReviewHistoryStore.save(appContext, reviewHistoryAppend(userContent, it))
        }
        // 判断落到可执行的动作上（目标以消息来源为准），再全写判断缓存。
        val byHash = batch.associateBy { reviewMessageHash(it) }
        val resolved = suggestions.map { resolveReviewAction(it, byHash[it.hash]) }
        for (s in resolved) {
            ReviewJudgmentStore.save(appContext, s)
        }
        val cards = reviewSuggestionsToCards(resolved, nowMs, nowMs)
        if (cards.isNotEmpty()) {
            ReviewCardStore.save(appContext, cards)
            refresh(appContext, lastNotifications, System.currentTimeMillis())
        }
        return true
    }

    /**
     * 收集复盘输入：通知收件箱（自 sinceMs 以来）＋短信（过去 24 小时，
     * 已授权才读）＋当前在用通知（lastNotifications，在途未进收件箱的
     * 也能赶上）。三路按包名＋标题＋正文＋时间去重，按时间升序。
     * 通知只收可清除的非进行中通知（收件箱记的时候已滤过；当前在用
     * 通知这里不过滤——refresh() 的规则卡片已按同一批通知出过，
     * 复盘多一条输入不影响去重，见 reviewCards）。
     */
    private fun collectReviewMessages(
        context: Context,
        sinceMs: Long
    ): List<DailyReviewMessage> {
        val all = mutableListOf<DailyReviewMessage>()
        all += ReviewInboxStore.loadSince(context, sinceMs)
        if (SmsRepository.hasSmsPermission(context)) {
            val sms = runCatching {
                SmsRepository.loadRecentSms(context, daysBack = 1, limit = 200)
            }.getOrNull() ?: emptyList()
            for (m in sms) {
                if (m.date < sinceMs) continue
                all += DailyReviewMessage(
                    packageName = m.address,
                    appName = "短信",
                    title = "",
                    text = m.body,
                    timeMs = m.date,
                    source = "sms"
                )
            }
        }
        for (n in lastNotifications) {
            if (n.packageName == context.packageName) continue
            if (n.time < sinceMs) continue
            all += DailyReviewMessage(
                packageName = n.packageName,
                appName = n.appName,
                title = n.title,
                text = n.text,
                timeMs = n.time,
                source = "notification"
            )
        }
        return all
            .distinctBy { "${it.packageName}|${it.title}|${it.text}|${it.timeMs}" }
            .sortedBy { it.timeMs }
    }

    /**
     * 复盘卡片（进 refresh() 的候选）：本地存的上一批复盘卡，
     * 过了截止点的不出；与规则卡同事实的不要（只留规则卡，
     * 见 reviewFactMatchesRuleFact）。用户摘卡（markDone）与
     * 过期摘走 visibleSmartCards 的老路，不在这里重复判。
     */
    private fun reviewCards(
        context: Context,
        nowMs: Long,
        ruleCandidates: List<SmartCard>
    ): List<SmartCard> {
        return ReviewCardStore.load(context)
            .filter { it.deadlineMs > nowMs }
            .filter { review ->
                ruleCandidates.none { rule ->
                    reviewFactMatchesRuleFact(review.fact, rule.fact)
                }
            }
    }

    /**
     * 按联网计划搜/抓一次（试点 B 路线）：先抓公开链接（用户给的直链最相关，
     * 给高分优先入选），再搜场馆／项目；入会链接不进抓取（decideEvidencePlan
     * 已排除；搜索结果里混入的入会链接这里再滤一次）。每卡最多 1 次搜索＋
     * 1 次抓取；任一步失败返回已拿到的部分（或空），不重试。
     */
    private suspend fun gatherEvidence(
        appContext: Context,
        plan: EvidencePlan?
    ): List<PrepEvidence> {
        if (plan == null) return emptyList()
        val baseUrl = LlmConfig.getBaseUrl(appContext)
        val apiKey = LlmConfig.getApiKey(appContext)
        val candidates = mutableListOf<PrepEvidence>()
        plan.fetchUrl?.let { url ->
            LlmRouter.fetch(baseUrl, apiKey, url)?.let { fetched ->
                if (fetched.content.isNotBlank()) {
                    candidates += PrepEvidence(
                        title = fetched.title.ifBlank { url },
                        url = url,
                        text = fetched.content.take(EVIDENCE_TEXT_MAX_CHARS),
                        rankScore = 3.0,
                        authority = 3
                    )
                }
            }
        }
        plan.searchQuery?.let { query ->
            LlmRouter.search(baseUrl, apiKey, query, count = 5)?.let { results ->
                results.filter { !isMeetingLink(it.url) }.forEach { r ->
                    candidates += PrepEvidence(
                        title = r.title,
                        url = r.url,
                        text = r.summary.ifBlank { r.snippet }.take(EVIDENCE_TEXT_MAX_CHARS),
                        rankScore = r.rerankScore,
                        authority = r.authority
                    )
                }
            }
        }
        return pickEvidence(candidates)
    }

    /**
     * 重读短信并重建短信卡片（节流 5 分钟；force 用于授权刚接上时立即生效）。
     * 银行应用解析（PackageManager＋用量统计）只在这里做，不在每分钟刷新里做。
     */
    fun refreshSms(context: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        val last = prefs(context).getLong(KEY_LAST_SMS_REFRESH, 0L)
        if (!force && now - last < SMS_REFRESH_MIN_INTERVAL_MS && smsCards.isNotEmpty()) return
        smsCards = buildSmsCards(context, now)
        prefs(context).edit().putLong(KEY_LAST_SMS_REFRESH, now).apply()
        refresh(context, lastNotifications, now)
    }

    private fun buildSmsCards(context: Context, nowMs: Long): List<SmartCard> {
        // 第十三批：卡片跟着权限走——短信卡只认 READ_SMS，不再查开关
        // （开关当初是第二道关；简报已经在用数据了，它管不住数据用不用）。
        if (!SmsRepository.hasSmsPermission(context)) {
            if (BuildConfig.DEBUG) Log.d(TAG, "buildSmsCards: no READ_SMS permission, 0 cards")
            return emptyList()
        }
        val out = mutableListOf<SmartCard>()
        val smsList = SmsRepository.loadRecentSms(context)
        val created = reminderCreatedIds(context, nowMs)
        var billCount = 0
        var apptCount = 0
        for (sms in smsList) {
            val bill = parseBillSms(sms.body, sms.address, nowMs)
            if (bill != null) {
                out += billCard(bill, sms.address, context)
                billCount++
                continue
            }
            val appt = parseAppointmentSms(sms.body, nowMs)
            if (appt != null) {
                out += appointmentCard(appt, sms.address, sms.body, context, nowMs, created)
                apptCount++
            }
        }
        // 仅调试可见：下次“卡片没出现”先看这行——读到 N 条、解析出 M 张，
        // 不用再靠猜是短信没读到、解析灭了还是显示门拦了（448）。
        if (BuildConfig.DEBUG) Log.d(TAG, "buildSmsCards: read=${smsList.size} sms, bills=$billCount, appts=$apptCount")
        return out
    }

    /** 账单卡去重键：银行＋金额＋到期日（448：尾号可选，真实短信常不写尾号，
     * 故尾号不再进键；短信版与通知版共用同一键，去重后短信版优先）。 */
    private fun billKey(bill: ParsedBill): String {
        val dueStart = startOfDayMs(bill.dueDayEndMs)
        return "bill|${bill.bank}|${bill.amountFen}|$dueStart"
    }

    /** 账单卡文案：有尾号才写尾号，无尾号不硬凑（448）。 */
    private fun billFact(bill: ParsedBill): String =
        if (bill.tail4 != null) "${bill.bank}尾号 ${bill.tail4} 有 ${bill.amountText} 待还，${bill.dueLabel}到期"
        else "${bill.bank}有 ${bill.amountText} 待还，${bill.dueLabel}到期"

    private fun billCard(
        bill: ParsedBill,
        address: String,
        context: Context
    ): SmartCard {
        val dueStart = startOfDayMs(bill.dueDayEndMs)
        val key = billKey(bill)
        // 动作：还款目标应用（银行 → 云闪付/支付宝/微信，带还款页深链）
        // → 短信会话兜底（smsCardAction 内含这条链）。
        val action = SmartCardActions.smsCardAction(context, address, bill.bank)
        return SmartCard(
            id = key,
            kind = SmartCardKind.BILL,
            sourceLabel = "短信",
            fact = billFact(bill),
            prep = null,
            actionLabel = "去还款",
            sortMs = bill.dueDayEndMs,
            deadlineMs = bill.dueDayEndMs,
            action = action,
            sourceKey = key,
            appearFromMs = dueStart - BILL_APPEAR_DAYS_BEFORE * DAY_MS,
            // 小标＝还款目标应用；退回短信会话时是默认短信应用。
            targetApp = repaymentTargetApp(context, action),
            scenarioKey = billScenarioKey(bill.bank),
            occurrenceKey = key
        )
    }

    /**
     * 包名 → TargetApp（label 取不到时 null）：多处「appLabel + TargetApp」
     * 配对共用（账单／预约小标、日历／拨号解析、通知卡小标、一览卡日历小标）。
     * pkg 为 null 时直接 null，不画小标。
     */
    private fun resolveTargetApp(context: Context, pkg: String?): TargetApp? =
        pkg?.let { SmartCardActions.appLabel(context, it)?.let { label -> TargetApp(it, label) } }

    /**
     * 账单卡小标的目标应用（第十一批）：动作是 LaunchApp 时就是那家应用；
     * 动作是短信会话时是默认短信应用（点下一步会打开它）。
     */
    private fun repaymentTargetApp(
        context: Context,
        action: SmartCardAction
    ): TargetApp? {
        val pkg = when (action) {
            is SmartCardAction.LaunchApp -> action.packageName
            else -> SmartCardActions.defaultSmsPackage(context)
        } ?: return null
        return resolveTargetApp(context, pkg)
    }

    /**
     * 预约卡的动作（第十一批）：没建过提醒时是“帮我建提醒”
     * （CreateReminder，点下一步由宿主拿授权后写系统日历）；
     * 已建过提醒时换回看预约（短信会话），防重复建。
     * 小标＝下一步的目标应用：建提醒时是日历，建完后是短信应用。
     * 准备清单（第十二批）：构建时 prep 为 null，写死模板已作废；
     * 脱敏后的原文存在 prepSource 里，大模型回来后经 prepById 填上。
     * CreateReminder 的 description 不再贴准备清单（第十二批）：
     * 标题＋地点已是事件本身的内容，备注留空，不泄露敏感信息。
     */
    private fun appointmentCard(
        appt: ParsedAppointment,
        address: String,
        sourceText: String,
        context: Context,
        nowMs: Long,
        reminderCreated: Set<String>
    ): SmartCard {
        val startMs = appt.dayStartMs + appt.startMin * 60L * 1000
        val endMs = appt.dayStartMs + (appt.endMin ?: (appt.startMin + 60)) * 60L * 1000
        // 体检按禁食截止排：前一天 20:00（开始前 12 小时），比开始时间更早
        val sortMs = if (appt.isCheckup) startMs - 12 * HOUR_MS else startMs
        val kindWord = if (appt.isCheckup) "体检预约" else "预约"
        // 第十九批：开始后、结束前正文前加「进行中 · 」（设计稿 §4.2）；
        // 构建时按当前时间算，分钟 ticker 的 refresh 里还会再算一次
        // （短信卡有 5 分钟节流缓存，开始那一刻靠 refresh 翻过来）。
        val fact = withInProgressPrefix(
            buildString {
                append(relativeDayLabel(appt.dayStartMs, nowMs))
                append(" ")
                append(formatTimeRange(appt.startMin, appt.endMin))
                append("，你有个$kindWord")
                if (appt.place != null) append("，在${appt.place}")
            },
            startMs, endMs, nowMs
        )
        // 第二十五批：去重键加结束分钟（与 calendarCardSourceKey 同格式，
        // 见 appointmentCardSourceKey）；短信没写结束时间时按开始＋60
        // （与截止点口径一致：预约无结束时间时按开始后 1 小时），保证
        // 短信与日历同一场仍能对上。
        val key = appointmentCardSourceKey(
            appt.dayStartMs, appt.startMin, appt.endMin ?: (appt.startMin + 60), appt.place
        )
        val fallback = SmartCardActions.smsCardAction(context, address, null)
        val created = key in reminderCreated
        val action = if (created) {
            fallback
        } else {
            SmartCardAction.CreateReminder(
                startMs = startMs,
                endMs = endMs,
                title = reminderEventTitle(kindWord, appt.startMin, appt.endMin),
                place = appt.place,
                description = null,
                isCheckup = appt.isCheckup,
                fallback = fallback
            )
        }
        return SmartCard(
            id = key,
            kind = SmartCardKind.APPOINTMENT,
            sourceLabel = "短信",
            fact = fact,
            prep = null,
            prepSource = sanitizeForLlm(sourceText),
            actionLabel = if (created) "看预约" else "帮我建提醒",
            sortMs = sortMs,
            deadlineMs = endMs,
            action = action,
            sourceKey = key,
            appearFromMs = startMs - APPOINTMENT_APPEAR_HOURS_BEFORE * HOUR_MS,
            windowStartMs = startMs,
            targetApp = appointmentTargetApp(context, action, fallback),
            reminderCreated = created,
            scenarioKey = appointmentScenarioKey(appt.isCheckup, appt.place),
            occurrenceKey = key,
            memoryPlaceLabel = memoryPlaceLabel(appt.place)
        )
    }

    /**
     * 预约卡小标的目标应用（第十一批）：下一步是建提醒时是日历；
     * 建完提醒、下一步变回看预约时，是短信会话/通知所属应用。
     */
    private fun appointmentTargetApp(
        context: Context,
        action: SmartCardAction,
        fallback: SmartCardAction
    ): TargetApp? {
        if (action is SmartCardAction.CreateReminder) {
            return resolveCalendarApp(context)
        }
        return when (val target = fallback) {
            is SmartCardAction.LaunchApp ->
                resolveTargetApp(context, target.packageName)
            is SmartCardAction.OpenNotification ->
                target.pendingIntent?.creatorPackage?.let { pkg ->
                    resolveTargetApp(context, pkg)
                }
            else -> SmartCardActions.defaultSmsPackage(context)?.let { pkg ->
                resolveTargetApp(context, pkg)
            }
        }
    }

    /** 通知渠道兜底的账单卡（消息连接器拒绝权限/Play 版时走这条；id 与短信版一致，去重后短信版优先） */
    private fun notificationBillCard(
        bill: ParsedBill,
        n: SimpleNotification,
        context: Context
    ): SmartCard {
        val dueStart = startOfDayMs(bill.dueDayEndMs)
        val key = billKey(bill)
        return SmartCard(
            id = key,
            kind = SmartCardKind.BILL,
            sourceLabel = "短信",
            fact = billFact(bill),
            prep = null,
            actionLabel = "去还款",
            sortMs = bill.dueDayEndMs,
            deadlineMs = bill.dueDayEndMs,
            action = SmartCardActions.notificationAction(n),
            sourceKey = key,
            appearFromMs = dueStart - BILL_APPEAR_DAYS_BEFORE * DAY_MS,
            // 小标＝通知所属应用（点下一步会打开它）。
            targetApp = resolveTargetApp(context, n.packageName),
            scenarioKey = billScenarioKey(bill.bank),
            occurrenceKey = key
        )
    }

    private fun notificationAppointmentCard(
        appt: ParsedAppointment,
        n: SimpleNotification,
        combinedText: String,
        nowMs: Long,
        context: Context,
        reminderCreated: Set<String>
    ): SmartCard {
        val startMs = appt.dayStartMs + appt.startMin * 60L * 1000
        val endMs = appt.dayStartMs + (appt.endMin ?: (appt.startMin + 60)) * 60L * 1000
        val sortMs = if (appt.isCheckup) startMs - 12 * HOUR_MS else startMs
        val kindWord = if (appt.isCheckup) "体检预约" else "预约"
        // 第十九批：开始后、结束前正文前加「进行中 · 」（设计稿 §4.2）；
        // 构建时按当前时间算，分钟 ticker 的 refresh 里还会再算一次
        // （短信卡有 5 分钟节流缓存，开始那一刻靠 refresh 翻过来）。
        val fact = withInProgressPrefix(
            buildString {
                append(relativeDayLabel(appt.dayStartMs, nowMs))
                append(" ")
                append(formatTimeRange(appt.startMin, appt.endMin))
                append("，你有个$kindWord")
                if (appt.place != null) append("，在${appt.place}")
            },
            startMs, endMs, nowMs
        )
        // 第二十五批：去重键加结束分钟（与 calendarCardSourceKey 同格式，
        // 见 appointmentCardSourceKey）；短信没写结束时间时按开始＋60。
        val key = appointmentCardSourceKey(
            appt.dayStartMs, appt.startMin, appt.endMin ?: (appt.startMin + 60), appt.place
        )
        val fallback = SmartCardActions.notificationAction(n)
        val created = key in reminderCreated
        val action = if (created) {
            fallback
        } else {
            SmartCardAction.CreateReminder(
                startMs = startMs,
                endMs = endMs,
                title = reminderEventTitle(kindWord, appt.startMin, appt.endMin),
                place = appt.place,
                description = null,
                isCheckup = appt.isCheckup,
                fallback = fallback
            )
        }
        return SmartCard(
            id = key,
            kind = SmartCardKind.APPOINTMENT,
            sourceLabel = "短信",
            fact = fact,
            prep = null,
            prepSource = sanitizeForLlm(combinedText),
            actionLabel = if (created) "看预约" else "帮我建提醒",
            sortMs = sortMs,
            deadlineMs = endMs,
            action = action,
            sourceKey = key,
            appearFromMs = startMs - APPOINTMENT_APPEAR_HOURS_BEFORE * HOUR_MS,
            windowStartMs = startMs,
            targetApp = appointmentTargetApp(context, action, fallback),
            reminderCreated = created,
            scenarioKey = appointmentScenarioKey(appt.isCheckup, appt.place),
            occurrenceKey = key,
            memoryPlaceLabel = memoryPlaceLabel(appt.place)
        )
    }

    private fun missedCallCard(
        n: SimpleNotification,
        context: Context
    ): SmartCard {
        val number = n.phoneNumber
        // 第十三批：联系人只做名字解析，只认 READ_CONTACTS——有就显示名字，
        // 没有只显示号码，不卡卡片本身（联系人本身不是出卡的来源）。
        val name = if (ContactNames.hasContactsPermission(context)) {
            contactNameCache.getOrPut(number) { ContactNames.lookup(context, number) }
        } else null
        val dayStart = startOfDayMs(n.time)
        val key = "missed|$number|$dayStart"
        return SmartCard(
            id = key,
            kind = SmartCardKind.MISSED_CALL,
            sourceLabel = "未接来电",
            fact = if (name != null) "$name ${maskPhoneNumber(number)}" else maskPhoneNumber(number),
            prep = null,
            actionLabel = "回拨",
            sortMs = n.time,
            deadlineMs = n.time + DAY_MS,
            action = SmartCardAction.Dial(number),
            sourceKey = key,
            contactName = name,
            appearFromMs = n.time,
            // 小标＝电话（默认拨号应用；拿不到时不画）。
            targetApp = resolveDialerApp(context),
            scenarioKey = missedCallScenarioKey(number),
            occurrenceKey = key,
            memoryContactLabel = name
        )
    }

    private fun deliveryCard(n: SimpleNotification, context: Context): SmartCard {
        val key = "notif|${n.notifKey}"
        val fact = n.text.ifBlank { n.title }.trim()
        return SmartCard(
            id = key,
            kind = SmartCardKind.NOTIFICATION,
            sourceLabel = "通知",
            fact = fact,
            prep = null,
            actionLabel = "打开看看",
            sortMs = n.time,
            deadlineMs = n.time + 12 * HOUR_MS,
            action = SmartCardActions.notificationAction(n),
            sourceKey = key,
            appearFromMs = n.time,
            // 小标＝通知所属应用（点下一步会打开它）。
            targetApp = resolveTargetApp(context, n.packageName),
            scenarioKey = notificationScenarioKey(n.packageName),
            occurrenceKey = if (n.notifKey.isNotBlank()) key
                else "notif|${n.packageName}|${n.time}|${memoryHash(fact)}"
        )
    }

    /**
     * 日历应用（第十一批，预约卡小标＝建提醒的目标；第二十四批：改走
     * resolveLaunchableCalendarPackage——只认真正能拉起的日历应用，
     * 中兴上旧的泛解析会落到系统包、画出一个打不开的「Android 系统」小标）。
     * 拿不到就不画小标。
     */
    private fun resolveCalendarApp(context: Context): TargetApp? {
        return try {
            resolveLaunchableCalendarPackage(context)?.let { pkg ->
                resolveTargetApp(context, pkg)
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 默认拨号应用（第十一批，未接来电卡小标＝电话）：
     * 系统默认拨号器；拿不到时退到 ACTION_DIAL 解析；再拿不到不画小标。
     */
    private fun resolveDialerApp(context: Context): TargetApp? {
        return try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE)
                as? android.telecom.TelecomManager
            val pkg = tm?.defaultDialerPackage
                ?: run {
                    val dialIntent = Intent(
                        Intent.ACTION_DIAL,
                        android.net.Uri.parse("tel:10086")
                    )
                    context.packageManager.resolveActivity(
                        dialIntent, PackageManager.MATCH_DEFAULT_ONLY
                    )?.activityInfo?.packageName
                }
            pkg?.let { p ->
                resolveTargetApp(context, p)
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 日历卡小标（纯函数，第二十五批单测锁死，问题 3）：
     * 小标＝事件所在的日历账户名（如“豆包日历”），不是用来打开的日历
     * 应用——小标告诉用户这场日程来自哪个日历，打开目标是另一回事。
     * 账户名取不到时退到解析出的日历应用（只认真正能拉起的日历应用，
     * 见 resolveLaunchableCalendarPackage 的事件详情校验，谷歌 APP
     * 这类非日历应用进不来）；都拿不到就不画小标（不画一个打不开的来源）。
     * 账户名没有包名可取图标，TargetApp.packageName 为 null，UI 只画文字。
     */
    internal fun calendarCardTargetApp(
        event: CalEvent,
        resolvedApp: TargetApp?
    ): TargetApp? {
        val name = event.calendarName.trim()
        if (name.isNotBlank()) return TargetApp(packageName = null, label = name)
        return resolvedApp
    }

    /**
     * 节点一「今天 / 明天一览」（方案 ac-missing-nodes-plan.md 第一批）：
     * 起床窗（学出来的，最近 7 天第一次亮屏中位数 ±60 分钟，冷启动
     * 6:30–8:30）出今天一览；睡前窗（21:30 锚点）出明天一览；窗口外
     * 返回 null。取数：天气读 WeatherState.full 缓存（不新增拉取）、
     * 会议按日偏移查日历（今天复用 refresh 已查的 calEvents）、未读
     * 读 badgeCounts（只用条数＋来源名）；组装与降级在
     * buildDayOverviewCard（纯函数，单测锁）。
     */
    internal fun dayOverviewCard(
        context: Context, nowMs: Long, calEvents: List<CalEvent>, calPerm: Boolean
    ): SmartCard? {
        val wake = WakeWindowStore.wakeWindowFor(context, nowMs)
        val sleep = WakeWindowStore.sleepWindowMs(nowMs)
        val (dayOffset, windowStartMs, windowEndMs) = when {
            nowMs >= wake.first && nowMs < wake.second ->
                Triple(0, wake.first, wake.second)
            nowMs >= sleep.first && nowMs < sleep.second ->
                Triple(1, sleep.first, sleep.second)
            else -> return null
        }
        val events = if (dayOffset == 0) {
            calEvents
        } else if (calPerm) {
            CalendarRepository.loadDayEvents(context, 1)
        } else {
            emptyList()
        }
        val firstEvent = firstRelevantEvent(events, nowMs)
        val unread = NotificationRepository.badgeCounts.value
            .filter { it.value > 0 }
            .entries.sortedByDescending { it.value }
            .map { (pkg, count) ->
                UnreadSource(pkg, SmartCardActions.appLabel(context, pkg) ?: pkg, count)
            }
        val calendarPkg = resolveLaunchableCalendarPackage(context)
        // 第四十八批：读存好的模型结论（dateKey 对上且配了 Key 才用；没配 Key、
        // 没存、过期都传 null，走规则版跨来源结论）。
        val dateKey = dateKeyOf(CalendarRepository.dayWindow(nowMs, dayOffset).first)
        val storedConclusion = if (IntelligenceRouter.shouldUseModel(
                context, IntelligenceCapability.OVERVIEW_CONCLUSION
            )
        ) {
            OverviewConclusionStore.load(context, dateKey)
        } else {
            null
        }
        return buildDayOverviewCard(
            DayOverviewInput(
                dayOffset = dayOffset,
                dateKey = dateKey,
                windowStartMs = windowStartMs,
                windowEndMs = windowEndMs,
                weather = WeatherState.full.value,
                firstEvent = firstEvent,
                meetingUrl = firstEvent?.let { extractMeetingUrl(it) },
                meetingTargetApp = firstEvent?.let {
                    calendarCardTargetApp(it, resolveCalendarApp(context))
                },
                unread = unread,
                calendarAppPackage = calendarPkg,
                calendarAppTargetApp = calendarPkg?.let { pkg ->
                    resolveTargetApp(context, pkg)
                },
                events = events,
                nowMs = nowMs,
                hasCalendarPermission = calPerm,
                modelConclusion = storedConclusion
            )
        )
    }

    /**
     * 为明天算好一览结论、存本地（第四十八批，Bob 2026-11-20 18:07 拍板
     * Key 分流：配了 Key 用 DeepSeek 合成结论，没配 Key 走规则）：
     * 调用时机是 21:30 复盘时（见 runDailyReview 里的钩子）——早上第一眼
     * 要快（读本地立刻出，不等网络＋模型）、要稳（没 Key／离线／失败时
     * 早上照常出规则版）、数据够新（21:30 算明天的日历＋明天天气＋当下
     * 未读，一夜变化小）、成本极低（一天一次约 $0.001–0.002，一次调用
     * 同时服务睡前「明天一览」和次日早上「今天一览」）、和复盘共用一次
     * 触发（不另起触发；复盘没新消息不调模型的日子，一览结论照常算，
     * 它不依赖复盘收件箱）。
     * 任何失败都静默（不存，早上走规则），不影响复盘；日志只记成功与否
     * 与类型，不记结论原文。
     */
    internal suspend fun computeAndStoreOverviewConclusion(context: Context, nowMs: Long) {
        val appContext = context.applicationContext
        try {
            if (!IntelligenceRouter.shouldUseModel(
                    appContext, IntelligenceCapability.OVERVIEW_CONCLUSION
                )
            ) return
            if (!CalendarRepository.hasCalendarPermission(appContext)) return
            val tomorrowKey = dateKeyOf(CalendarRepository.dayWindow(nowMs, 1).first)
            val events = CalendarRepository.loadDayEvents(appContext, 1)
            val weather = WeatherState.full.value
            val unread = NotificationRepository.badgeCounts.value
                .filter { it.value > 0 }
                .entries.sortedByDescending { it.value }
                .map { (pkg, count) ->
                    UnreadSource(pkg, SmartCardActions.appLabel(appContext, pkg) ?: pkg, count)
                }
            val userContent = buildDayOverviewUserPrompt(
                targetDateKey = tomorrowKey,
                nowMs = nowMs,
                weatherDesc = weather?.tomorrowDesc?.ifBlank { null },
                weatherHigh = weather?.tomorrowHigh,
                weatherLow = weather?.tomorrowLow,
                events = events,
                unread = unread
            )
            val r = postLlm(
                appContext, DAY_OVERVIEW_SYSTEM_PROMPT, userContent,
                maxTokens = 300, tag = "DayOverview",
                capability = IntelligenceCapability.OVERVIEW_CONCLUSION
            )
            if (r.networkError != null || r.httpCode !in 200..299) {
                if (BuildConfig.DEBUG) Log.d(TAG, "DayOverview conclusion: model call failed http=${r.httpCode}")
                return
            }
            val conclusion = parseDayOverviewConclusion(r.rawBody)
            if (conclusion == null) {
                if (BuildConfig.DEBUG) Log.d(TAG, "DayOverview conclusion: model reply invalid, rules fallback")
                return
            }
            OverviewConclusionStore.save(appContext, tomorrowKey, conclusion)
            if (BuildConfig.DEBUG) Log.d(TAG, "DayOverview conclusion: stored for $tomorrowKey type=${conclusion.type}")
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.d(TAG, "DayOverview conclusion: failed ${e.message}")
        }
    }

    /**
     * 设默认桌面卡（Bob 2026-11-14 07:33 亲令）：首次安装时问用户要不要
     * 把 AI桌面设为默认桌面。出现条件（shouldShowDefaultLauncherCard）：
     * 还没问过（default_launcher_asked 未记）且当前还不是默认桌面。
     * 已问过、或已是默认，返回 null、不出现。文案一句话（Bob 07:39 纠正：
     * 不列好处清单，4 条核实好处只作内部依据），按钮「取消 / 去设置」。
     * 排序：sortMs/deadlineMs 都是 Long.MAX_VALUE——无截止点，归入无
     * 截止点的应用推卡组（与小贴士/升级卡同组），有时效真卡之后、引导
     * 卡之前；永不过期（只靠问过/已是默认消失）。小标没有（不是打开某
     * 个应用）；正文点按无动作（与账单/未接来电/快递航班同款）。
     * 注意：isDefaultLauncher 是设置页那一行同款判断（PermissionHelpers，
     * ACTION_MAIN＋CATEGORY_HOME 的 MATCH_DEFAULT_ONLY 解析），复用它，
     * 不另写一套。
     */
    private fun defaultLauncherCard(context: Context): SmartCard? {
        if (!shouldShowDefaultLauncherCard(
                isDefaultLauncherAsked(context),
                isDefaultLauncher(context)
            )
        ) return null
        return SmartCard(
            id = DEFAULT_LAUNCHER_CARD_ID,
            kind = SmartCardKind.DEFAULT_LAUNCHER,
            sourceLabel = DEFAULT_LAUNCHER_SOURCE_LABEL,
            fact = DEFAULT_LAUNCHER_CARD_FACT,
            prep = null,
            actionLabel = DEFAULT_LAUNCHER_ACTION_LABEL,
            dismissLabel = DEFAULT_LAUNCHER_DISMISS_LABEL,
            sortMs = Long.MAX_VALUE,
            deadlineMs = Long.MAX_VALUE,
            action = SmartCardAction.OpenHomeSettings,
            sourceKey = DEFAULT_LAUNCHER_CARD_ID
        )
    }

    /**
     * 升级卡（第四十五批，Bob 2026-11-10 定稿，设计见
     * upgrade-reminder-card-design.md §3）：OtaUpdater.latestAvailable
     * 非空（自动检查或手动检查发现了新版）且当前 versionCode 小于它
     * 时出现；一个版本一张卡（id＝update|<versionCode>），不设时间
     * 过期（deadlineMs＝Long.MAX_VALUE，只随版本走）；不认任何来源
     * 权限（它问的是启动器自己的版本，哪个来源都没接上时照样出现）。
     * 下载状态（去更新／下载中／下完／失败）按 OtaDownloader.state
     * 当下快照算一次（见 buildUpdateCard）；下载中进度每 200ms 变，
     * UI 层订阅 OtaDownloader.state 后按同一口径覆盖显示（见
     * overlayUpdateCardDisplay），这里不为进度反复 refresh。
     * 点「我知道了」按卡片 id 记办完（markDone，deadlineMs 是
     * Long.MAX_VALUE、永不过期，本版本不再提醒；新版本是新 id，
     * 照常出卡）。装上新版后 latestAvailable 在 onAppUpgraded 里清掉，
     * 卡片即消失；办完／跳过记录由 MainActivity 调
     * clearUpdateCardRecords 清掉，不留脏数据。
     */
    private fun updateCard(context: Context): SmartCard? {
        val info = OtaUpdater.latestAvailable.value ?: return null
        if (info.versionCode <= BuildConfig.VERSION_CODE) return null
        return buildUpdateCard(
            info = info,
            downloadState = OtaDownloader.state.value,
            downloadTargetVersion = OtaUpdater.downloadTargetVersion(context),
            isDownloaded = OtaUpdater.isDownloadedVersion(context, info.versionCode)
        )
    }

    /**
     * 清掉某版本升级卡的办完／跳过记录（第四十五批，设计 §3）：
     * 装上新版后调（MainActivity.onCreate，onAppUpgraded 之后），
     * 不留脏数据。只删该版本的三个键（done_/skipped_/skipAt_），
     * 其他版本／其他卡的记录不动；三个键都不存在时不写 prefs。
     */
    fun clearUpdateCardRecords(context: Context, versionCode: Int) {
        val id = updateCardId(versionCode)
        val p = prefs(context)
        val editor = p.edit()
        var changed = false
        for (key in listOf(
            KEY_DONE_PREFIX + id,
            KEY_SKIPPED_PREFIX + id,
            KEY_SKIP_AT_PREFIX + id
        )) {
            if (p.contains(key)) {
                editor.remove(key)
                changed = true
            }
        }
        if (changed) editor.apply()
    }

    /**
     * 日历卡（第十二批）：本机日历里的日程/会议。出现窗口：会议类开始前
     * 30 分钟、非会议日程开始前 2 小时（calendarCardWindow）；过了结束
     * 时间消失。全天事件不进卡（没有可排的开始时间）；标题空白、起止
     * 倒挂的也不要。去重键与短信预约卡同格式，同一件事短信在前、日历
     * 在后，去重后短信版优先。准备清单走大模型（prepSource 是脱敏后的
     * 标题＋地点＋描述）。小标＝事件所在的日历账户名（第二十五批，问题 3：
     * 如“豆包日历”；取不到退到解析出的日历应用，再拿不到不画）。
     * 已知局限：loadTodayEvents 只查当日窗口，跨日的日程本批不处理。
     */
    private fun calendarCard(
        event: CalEvent,
        context: Context,
        nowMs: Long
    ): SmartCard? {
        if (event.allDay || event.title.isBlank() || event.end <= event.begin) {
            return null
        }
        val meetingUrl = extractMeetingUrl(event)
        val (appearFromMs, deadlineMs) = calendarCardWindow(event)
        val sourceText = listOf(event.title, event.location, event.description)
            .filter { it.isNotBlank() }
            .joinToString("\n")
        return SmartCard(
            id = "cal|${event.eventId}|${event.begin}",
            kind = SmartCardKind.CALENDAR,
            sourceLabel = "日历",
            fact = calendarCardFact(event, nowMs),
            prep = null,
            prepSource = sanitizeForLlm(sourceText),
            actionLabel = if (meetingUrl != null) "加入会议" else "看日程",
            sortMs = event.begin,
            deadlineMs = deadlineMs,
            action = SmartCardAction.CalendarEvent(event.eventId, meetingUrl),
            sourceKey = calendarCardSourceKey(event),
            appearFromMs = appearFromMs,
            // 第十九批：时间段起点（refresh 里重算「进行中 · 」前缀用，
            // 日历卡事实每分钟本来就重建、这里再算一次结果相同）。
            windowStartMs = event.begin,
            targetApp = calendarCardTargetApp(event, resolveCalendarApp(context)),
            scenarioKey = calendarScenarioKey(
                meetingUrl?.let { meetingAppPackage(it) },
                event.calendarName,
                event.location
            ),
            occurrenceKey = "cal|${event.eventId}|${event.begin}",
            memoryPlaceLabel = memoryPlaceLabel(event.location)
        )
    }

    /**
     * 重算可见卡片（分钟 ticker / 通知变化 / 处理/跳过后调）。
     * 每条通知最多出一张卡：未接来电 → 账单/预约（消息兜底）→ 快递/航班，
     * 按此顺序先中先得；短信候选在前，日历候选次之，去重后短信版优先。
     * 划走的事项卡沉在摞底（跳过集合），看完其他卡就轮到它，不靠新卡
     * “放回来”（第十四批：新一轮机制已删）。
     * 第二十二批：allowRetry=false 时不走保留＋重试（重试本身用）。
     */
    fun refresh(
        context: Context,
        notifications: List<SimpleNotification>,
        nowMs: Long,
        allowRetry: Boolean = true
    ) {
        lastNotifications = notifications
        // 线①每日本地维护补跑（同日只跑一次；关掉学习时整体跳过）。
        UserMemoryStore.maintain(context, nowMs)
        // 第四十四批：每天一次整体复盘的补跑兜底——21:30 设备关机/休眠、
        // 醒来后 WorkManager 还没跑到时，这里到点就跑一次（maybeRunDailyReview
        // 自己判到期与否、在途不重跑；没配 Key 不跑）。
        maybeRunDailyReview(context)
        val prevCards = _cards.value
        // 第十三批：卡片跟着权限走——每个来源的门就是它自己的系统权限，
        // 开关不再进卡片构建路径（UiPrefs 的启用标志已删，编译不过即有残留）。
        // 通知的权限要显式判：监听断开时 onListenerDisconnected 不清
        // 通知列表，缓存的通知可能陈旧，不能只凭“列表非空”当已接上。
        val notifGranted = NotificationRepository.hasAccess(context)
        val candidates = mutableListOf<SmartCard>()
        val created = reminderCreatedIds(context, nowMs)
        // 短信卡：buildSmsCards 只认 READ_SMS，但短信卡片是 5 分钟节流缓存
        // 的——权限刚撤掉、缓存还没重建时，这里再按实时权限校验一次，
        // 撤权限后卡片最迟 1 分钟随分钟 ticker 的 refresh 摘掉，
        // 不等下次重建（通知/日历两条路每分钟都重读实时权限，短信不能例外）。
        // 第二十二批：分来源计数（只记数量，不记内容），空重建时进日志。
        val smsPerm = SmsRepository.hasSmsPermission(context)
        val smsCount = if (smsPerm) smsCards.size else 0
        if (smsPerm) candidates += smsCards
        val calPerm = CalendarRepository.hasCalendarPermission(context)
        val calEvents = if (calPerm) {
            CalendarRepository.loadTodayEvents(context)
        } else emptyList()
        val calCount = calEvents.mapNotNull { calendarCard(it, context, nowMs) }
            .also { candidates += it }.size
        // 节点一：今天/明天一览（窗口内才出现，排在有时效真卡之后）。
        dayOverviewCard(context, nowMs, calEvents, calPerm)?.let { candidates += it }
        var notifCount = 0
        for (n in notifications) {
            if (n.packageName == context.packageName) continue
            // 未接来电：电话拨号器无独立权限，跟着通知监听走（461 的
            // “通知＋电话拨号器两个都开”随开关一起作废）。
            if (notifGranted && n.phoneNumber.isNotBlank()) {
                candidates += missedCallCard(n, context)
                notifCount += 1
                continue
            }
            // 通知兜底的账单/预约：数据来自通知监听，门是通知监听权限，
            // 不是 READ_SMS（旧口径错查了消息开关）。
            if (notifGranted) {
                val combined = "${n.title}\n${n.text}"
                val bill = parseBillSms(combined, n.appName, nowMs)
                if (bill != null) {
                    candidates += notificationBillCard(bill, n, context)
                    notifCount += 1
                    continue
                }
                val appt = parseAppointmentSms(combined, nowMs)
                if (appt != null) {
                    candidates += notificationAppointmentCard(
                        appt, n, combined, nowMs, context, created
                    )
                    notifCount += 1
                    continue
                }
            }
            if (notifGranted && isDeliveryOrTravelNotification(n.title, n.text)) {
                candidates += deliveryCard(n, context)
                notifCount += 1
            }
        }
        // 设默认桌面卡（Bob 2026-11-14 07:33 亲令）：首次运行且还不是默认
        // 桌面时出现，问一次。无截止点（sortMs/deadlineMs 都是 Long.MAX_VALUE，
        // 有时效真卡之后、引导卡之前）；不认任何来源权限（它问的是桌面本身）。
        defaultLauncherCard(context)?.let { candidates += it }
        // 升级卡（第四十五批）：有新版就出现（自动检查或手动检查发现的
        // 都算）；无截止点，排在有时效真卡之后、引导卡之前；强更置顶。
        updateCard(context)?.let { candidates += it }
        // 第四十四批：每天一次整体复盘出的卡（本地存的上一批；过了截止点
        // 的不出，与规则卡同事实的不要、只留规则卡）。有时效真卡按截止点
        // 排，复盘卡的 sortMs 就是 deadlineMs，随大流排。
        candidates += reviewCards(context, nowMs, candidates)
        val doneIds = liveIds(context, KEY_DONE_PREFIX, nowMs)
        // 跳过集合就是沉底顺序（liveIdList 按卡片截止点排，与正常排序
        // 同一方向）：划走的事项卡一直在可见列表里、排后面，不再靠
        // “新卡到了开新一轮”放回来（第十四批：新一轮机制已删，小贴士、
        // 升级卡的到来也不开新一轮）。只有点「我知道了」（markDone）或
        // 过了截止点才丢。
        val skippedIds = liveIdList(context, KEY_SKIPPED_PREFIX, nowMs)
        // 第十九批：日历/预约卡的「进行中 · 」前缀在这里按当前时间重算
        // 一次（withInProgressPrefix 幂等，先剥再加）。日历卡的事实在
        // 上面本来就每分钟重建（calendarCardFact 内已算），这里再算
        // 一次结果相同；短信预约卡的事实存在 5 分钟节流缓存（smsCards）
        // 里，不在这里重算、开始那一刻最多晚 5 分钟才翻——分钟 ticker
        // 就是靠这一处保证开始那一刻翻过来。只改正文展示，不改去重键、
        // 排序、截止点、prepSource。
        val withPrefix = candidates.map { card ->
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
        val baseVisible = visibleSmartCards(withPrefix, doneIds, skippedIds, nowMs)
        // 线①学习应用：对账忽略 → 读快照 → 降级/精确抑制。学习关掉时
        // snapshot 为 null，visible 与现状逐项一致；空重建判断认 baseVisible。
        val wake = WakeWindowStore.wakeWindowFor(context, nowMs)
        UserMemoryStore.reconcile(
            context, withPrefix, nowMs, wake.first, wake.second
        )
        val snapshot = UserMemoryStore.snapshot(context, nowMs)
        val visible = if (snapshot == null) {
            baseVisible
        } else {
            val bucket = memoryBucket(nowMs, wake.first, wake.second)
            val decisions = baseVisible.associate { card ->
                card.id to learningDecision(
                    card,
                    snapshot.preferences[card.kind to bucket],
                    if (card.occurrenceKey.isBlank()) 0L
                    else snapshot.suppressUntilByOccurrenceHash[
                        memoryHash(card.occurrenceKey)
                    ] ?: 0L,
                    nowMs
                )
            }
            applyLearningDecisions(baseVisible, decisions, skippedIds)
        }
        if (baseVisible.isEmpty() && prevCards.isNotEmpty()) {
            // 第二十二批：空重建只记数量与哪一步空，不记内容。
            val unexplained = hasUnexplainedCardLoss(prevCards, doneIds, nowMs)
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "refresh: empty rebuild prev=${prevCards.size} " +
                    "candidates=${candidates.size} sms=$smsCount(smsPerm=$smsPerm) " +
                    "calEvents=${calEvents.size} calCards=$calCount(calPerm=$calPerm) " +
                    "notif=$notifCount(notifGranted=$notifGranted) " +
                    "unexplained=$unexplained allowRetry=$allowRetry")
            }
            if (unexplained && allowRetry) {
                // 丢的卡解释不通（不是已处理、不是已过期）：先保留上一轮、
                // 不清空；300ms 后重试一次日历查询（走 prepScope 的 IO
                // 调度器，不阻塞主线程；只重试一次，不循环）。
                if (retryInFlight.compareAndSet(false, true)) {
                    val appContext = context.applicationContext
                    prepScope.launch {
                        try {
                            delay(RETRY_DELAY_MS)
                            refresh(
                                appContext, lastNotifications,
                                System.currentTimeMillis(), allowRetry = false
                            )
                            if (BuildConfig.DEBUG) {
                                Log.d(TAG, "refresh: retry done, " +
                                    "visible=${_cards.value.size}")
                            }
                        } finally {
                            retryInFlight.set(false)
                        }
                    }
                }
                recordLastUsed(context, prevCards, nowMs)
                return
            }
            // 解释得通的空（都已处理/已过期），或重试本身仍空：真正清空。
            if (BuildConfig.DEBUG) Log.d(TAG, "refresh: clearing stack, prev=${prevCards.size}")
        }
        _cards.value = visible
        UserMemoryStore.observeVisible(
            context, visible, nowMs, wake.first, wake.second
        )
        recordLastUsed(context, baseVisible, nowMs)
    }

    /** 各来源“最后使用时间”（设置连接器列表里显示“今天用过”这类状态） */
    private fun recordLastUsed(context: Context, visible: List<SmartCard>, nowMs: Long) {
        val used = mutableSetOf<String>()
        for (card in visible) {
            when (card.kind) {
                SmartCardKind.BILL, SmartCardKind.APPOINTMENT ->
                    used += UiPrefs.CONNECTOR_MESSAGE
                SmartCardKind.CALENDAR, SmartCardKind.DAY_OVERVIEW ->
                    used += UiPrefs.CONNECTOR_CALENDAR
                SmartCardKind.MISSED_CALL -> {
                    used += UiPrefs.CONNECTOR_PHONE
                    used += UiPrefs.CONNECTOR_NOTIFICATION
                }
                SmartCardKind.NOTIFICATION -> used += UiPrefs.CONNECTOR_NOTIFICATION
                // 引导卡不是一件真事项，不计入任何来源的“最后使用时间”
                // （且引导卡根本不进仓库的候选表，这里只是穷尽分支）。
                // 设默认卡也不是某个来源的事项，同样不计入。
                // 升级卡也不是某个来源的事项（它问的是启动器自己的版本，
                // 不计入「已接 N/4 个源」，设计 §5），同样不计入。
                SmartCardKind.GUIDE,
                SmartCardKind.DEFAULT_LAUNCHER,
                SmartCardKind.UPDATE -> Unit
            }
        }
        if (used.isEmpty()) return
        val editor = prefs(context).edit()
        for (key in used) editor.putLong(KEY_LAST_USED_PREFIX + key, nowMs)
        editor.apply()
    }

    fun lastUsedMs(context: Context, connectorKey: String): Long =
        prefs(context).getLong(KEY_LAST_USED_PREFIX + connectorKey, 0L)

    /**
     * 日历来源的使用记录：简报会行出现即算日历来源用过一次
     * （PetZone 在 coverNextEvent 非空时调）；日历卡本身出现时由
     * recordLastUsed 记（CALENDAR 分支），两条都记同一来源。
     */
    fun recordCalendarUsed(context: Context) {
        prefs(context).edit()
            .putLong(KEY_LAST_USED_PREFIX + UiPrefs.CONNECTOR_CALENDAR,
                System.currentTimeMillis()).apply()
    }
}

/** 号码打码：11 位手机号留前 3 后 4（138****1234），其余留首尾各 2 位 */
internal fun maskPhoneNumber(number: String): String {
    val digits = number.filter { it.isDigit() }
    return when {
        digits.length == 11 -> "${digits.take(3)}****${digits.takeLast(4)}"
        digits.length >= 7 -> "${digits.take(2)}****${digits.takeLast(2)}"
        else -> number
    }
}

/** 设置连接器列表里一行的数据（设计稿 §5.3：名字、状态、它提供什么、断开按钮） */
data class ConnectorState(
    val key: String,
    val name: String,
    val desc: String,
    /** 是否已接上（权限已授——第十三批起开关不再是一道关，
     * 接上＝权限给了；本字段就是设置页开关的显示值） */
    val granted: Boolean,
    /** 最后使用时间文案：今天用过 / 昨天用过 / N 天前用过 / 还没用过 */
    val lastUsedLabel: String
)

/**
 * 提醒来源状态行文案（只做展示、不可点）：还没接上 / 已经接上了·最后使用。
 * 纯函数，单测锁死。第十三批：“已关闭”分支随开关一起删掉——没有开关
 * 可关，只有权限给了没给。
 */
fun connectorStatusText(state: ConnectorState): String = when {
    !state.granted -> "还没接上"
    else -> "已经接上了 · ${state.lastUsedLabel}"
}

/**
 * 智能源顺序（设计稿 §2，2026-11-08 Bob 定：按源对智能的提升比例，
 * 贡献大的在前，已按卡片实际的源依赖核对）：消息 > 通知 > 日历 > 电话拨号器。
 * buildConnectorStates、设置页“智能”区行序与引导卡的顺序都以它为准，
 * 是同一份（第十四批，Bob 2026-11-10 23:45 定统一——引导卡直接按这
 * 份顺序出，不另写一份）。
 * 联系人已取消（同日 Bob 定：不是必须的，不申请 READ_CONTACTS）——
 * 不在顺序里，没有联系人行、没有联系人引导卡。
 */
val SMART_SOURCE_ORDER: List<String> = listOf(
    UiPrefs.CONNECTOR_MESSAGE,
    UiPrefs.CONNECTOR_NOTIFICATION,
    UiPrefs.CONNECTOR_CALENDAR,
    UiPrefs.CONNECTOR_PHONE
)

/**
 * 智能源说明 v1（设计稿 §2，2026-11-08 Bob 定；待 Bob 真机定）：
 * 按“接上后智能会什么”写，不只写提供什么提醒。纯函数，单测逐字锁死。
 */
fun connectorDescription(key: String): String = when (key) {
    UiPrefs.CONNECTOR_MESSAGE -> "接上之后，账单快到期、体检预约快到了，我会提前提醒你。"
    UiPrefs.CONNECTOR_NOTIFICATION -> "接上之后，有待办、没接到的电话、包裹到了、航班要飞了，我会提醒你。"
    UiPrefs.CONNECTOR_CALENDAR -> "接上之后，你今天的会我都知道了。"
    UiPrefs.CONNECTOR_PHONE -> "接上之后，没接到的电话点一下就能回拨。"
    else -> ""
}

/**
 * 智能等级 = 已接上的源个数（第十三批：只认权限给了没给，开关不再计入；
 * 电话拨号器随通知计：通知接上才算，它没有自己的开关）。
 * 默认桌面不是源，不进这个列表、不计入等级。纯函数，单测锁死。
 *
 * 电话拨号器行的开关显示与计数走同一口径（2026-11-08 Bob 定：电话拨号器
 * 开关跟着通知走——第十三批改为跟着通知的权限走）：通知权限未授，电话拨号器
 * 行显示关、行变灰点不动；通知接上时行可点，开关反映通知的状态。
 * 电话拨号器没有自己的启用标志可留（第十三批已删），不写回任何东西。
 */
fun connectedSourceCount(states: List<ConnectorState>): Int {
    val byKey = states.associateBy { it.key }
    // 电话拨号器随通知计：通知已接上才算（它的 granted 本就是从通知推导的，
    // 见 buildConnectorStates——全批唯一推导出来的“权限”；这里再按通知
    // 校验一次，输入表不一致时也不多算）。
    val notificationGranted =
        byKey[UiPrefs.CONNECTOR_NOTIFICATION]?.granted ?: false
    return states.count { state ->
        when (state.key) {
            UiPrefs.CONNECTOR_PHONE -> notificationGranted
            else -> state.granted
        }
    }
}

/**
 * 电话拨号器行能不能点（与等级计数同一条口径）：通知已接上时行可点
 * （这时开关反映通知已接上，点它去通知设置页）；通知权限未授时行变灰、
 * 开关点不动——电话拨号器没有自己的开关，不能单独开。纯函数，单测锁死。
 */
fun isDialerRowEnabled(states: List<ConnectorState>): Boolean {
    val byKey = states.associateBy { it.key }
    return byKey[UiPrefs.CONNECTOR_NOTIFICATION]?.granted ?: false
}

/** 最后使用时间文案（纯函数，单测锁死） */
fun formatLastUsed(lastMs: Long, nowMs: Long): String {
    if (lastMs <= 0L) return "还没用过"
    val days = (startOfDayMs(nowMs) - startOfDayMs(lastMs)) / (24L * 60 * 60 * 1000)
    return when (days) {
        0L -> "今天用过"
        1L -> "昨天用过"
        else -> "$days 天前用过"
    }
}

/** 四个本机连接器的状态（设置 → “智能”区列表用，按 SMART_SOURCE_ORDER 排；
 * 第十三批：只带权限状态，不再带开关——开关不再是一道关。
 * 电话拨号器的 granted 从通知推导（notifGranted），不是直接判的权限：
 * 它没有自己的权限，数据与动作都走通知监听，全批唯一推导出来的“权限”。
 * 联系人已取消（第十四批）：不在这个列表里，不申请 READ_CONTACTS。 */
fun buildConnectorStates(context: Context): List<ConnectorState> {
    val now = System.currentTimeMillis()
    fun lastUsed(key: String) =
        formatLastUsed(SmartCardRepository.lastUsedMs(context, key), now)
    val notifGranted = NotificationRepository.hasAccess(context)
    val byKey = mapOf(
        UiPrefs.CONNECTOR_NOTIFICATION to ConnectorState(
            key = UiPrefs.CONNECTOR_NOTIFICATION,
            name = "通知",
            desc = connectorDescription(UiPrefs.CONNECTOR_NOTIFICATION),
            granted = notifGranted,
            lastUsedLabel = lastUsed(UiPrefs.CONNECTOR_NOTIFICATION)
        ),
        UiPrefs.CONNECTOR_CALENDAR to ConnectorState(
            key = UiPrefs.CONNECTOR_CALENDAR,
            name = "日历",
            desc = connectorDescription(UiPrefs.CONNECTOR_CALENDAR),
            granted = CalendarRepository.hasCalendarPermission(context),
            lastUsedLabel = lastUsed(UiPrefs.CONNECTOR_CALENDAR)
        ),
        UiPrefs.CONNECTOR_MESSAGE to ConnectorState(
            key = UiPrefs.CONNECTOR_MESSAGE,
            name = "消息",
            desc = connectorDescription(UiPrefs.CONNECTOR_MESSAGE),
            granted = SmsRepository.hasSmsPermission(context),
            lastUsedLabel = lastUsed(UiPrefs.CONNECTOR_MESSAGE)
        ),
        UiPrefs.CONNECTOR_PHONE to ConnectorState(
            key = UiPrefs.CONNECTOR_PHONE,
            name = "电话拨号器",
            desc = connectorDescription(UiPrefs.CONNECTOR_PHONE),
            granted = notifGranted,
            lastUsedLabel = lastUsed(UiPrefs.CONNECTOR_PHONE)
        )
    )
    return SMART_SOURCE_ORDER.map { byKey.getValue(it) }
}
