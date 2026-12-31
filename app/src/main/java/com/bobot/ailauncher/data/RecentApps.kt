package com.bobot.ailauncher.data

/**
 * 多任务手势（Bob 2026-12-30 起，v3 2026-12-31）：系统多任务唤不起来，
 * 替代入口。v2 常驻三段横线影响应用操作，v3 平时什么都没有，只在屏幕
 * 最底边中间留一条隐形触发带：底部上滑拉起三应用面板（当前居中、左右
 * 各一个待命），左右滑选松手切换，斜滑直切，停住松手展开点选，
 * 正上快甩回桌面。顺序靠使用情况访问的 UsageEvents 前台事件回放记账
 * （Bob 2026-12-31：不做全部最近任务，无障碍随之去掉，只留悬浮窗+
 * 使用情况访问两项授权）。纯逻辑，无 Android 依赖，可单测。
 *
 * 账本记最近一列前台应用（MRU 去重，新到旧）。只记「能切过去的应用」：
 * 自己（AI 桌面）、系统界面、输入法不进账——它们不是用户要切的任务，
 * 进账会把真正的上一个挤掉。
 * [lastForeground] 记最近一次前台包名（含自己），只供排位刷新参考；
 * 浮窗显隐不看它——Bob 2026-12-31 要求开关开着就永远固定在底部。
 */
class RecentAppsTracker(private val ownPackage: String) {

    private val mru = mutableListOf<String>()

    /** 最近应用列（新到旧，[0]=当前）；浮窗慢拖展开点选读它 */
    val recentApps: List<String> get() = mru.toList()

    /** 当前前台应用（已过滤）；还没记到时为 null */
    val current: String? get() = mru.getOrNull(0)

    /** 上一个应用，面板左侧、斜滑左切的目标；没有时为 null */
    val previous: String? get() = mru.getOrNull(1)

    /** 上上个应用，面板右侧、斜滑右切的目标；没有时为 null */
    val third: String? get() = mru.getOrNull(2)

    /** 最近一次前台包名（含自己、未过滤），只供浮窗显隐判断 */
    var lastForeground: String? = null
        private set

    /**
     * 前台切到 [pkg]。返回账本是否变化。
     * [trackable] 为 false（自己/系统界面/输入法/无启动入口）时只更新
     * [lastForeground]，不进账。已在账里的应用切回来时移到队头，
     * 原当前顺位变成左段、第三个仍留右段——三应用一甩互达靠这个排位。
     */
    fun onForeground(pkg: String, trackable: Boolean): Boolean {
        lastForeground = pkg
        if (!trackable || pkg == ownPackage || pkg == current) return false
        mru.remove(pkg)
        mru.add(0, pkg)
        while (mru.size > MAX_RECENT) mru.removeAt(mru.lastIndex)
        return true
    }

    companion object {
        /** 账本上限：慢拖展开最多露 6 个，多记两个防切走后排位断档 */
        const val MAX_RECENT = 8
    }
}

/** 包名能不能进账：不是自己、不是系统界面、不是输入法、且有启动入口能切过去。 */
fun isTrackablePackage(
    pkg: String,
    ownPackage: String,
    imePackages: Set<String>,
    hasLaunchIntent: Boolean,
): Boolean =
    pkg.isNotBlank() &&
        pkg != ownPackage &&
        pkg != "android" &&
        pkg != "com.android.systemui" &&
        pkg !in SYSTEM_DIALOG_PACKAGES &&
        pkg !in imePackages &&
        hasLaunchIntent

/** 系统弹窗包（授权框/安装器）：不是用户要切的任务，不进账。 */
private val SYSTEM_DIALOG_PACKAGES = setOf(
    "com.android.permissioncontroller",
    "com.google.android.permissioncontroller",
    "com.android.packageinstaller",
    "com.google.android.packageinstaller",
)

/**
 * 多任务手势判定结果（v3 底部上滑触发）：
 * 正上快甩=回桌面；上滑偏左/偏右=直切左段/右段应用；
 * 上滑停住松手=展开一排点选；没滑够/滑回底部=取消，什么都不发生。
 */
enum class RecentsFloatGesture {
    SWITCH_LEFT, SWITCH_RIGHT, EXPAND, GO_HOME, NONE
}

/** 上滑触发面板的最小纵移（dp）：滑过它面板才算升起。704 真机上滑常被系统手势先抢走，36 太迟，降到 24 抢在系统判定前触发并给反馈。 */
const val RECENTS_GESTURE_TRIGGER_UP_DP = 24f

/** 斜滑直切的最小横移（dp）：上滑同时横移过它，松手直接切那侧。 */
const val RECENTS_GESTURE_DIAGONAL_MIN_DP = 40f

/** 正上快甩回桌面的最小松手纵向速度（dp/s，负值向上）：快慢分流线，真机校。 */
const val RECENTS_GESTURE_HOME_MIN_VELOCITY_DP_S = 800f

/** 正上快甩允许的最大横移（dp）：偏太多算斜滑选应用，不算回家。 */
const val RECENTS_GESTURE_HOME_MAX_DX_DP = 28f

/**
 * 按总位移+松手速度判手势（dy 负为上滑）：
 * 没上滑够触发距离 → 取消（含点按，触发带平时不响应点按）；
 * 上滑且横移过斜滑阈值、横向分量够 → 朝哪边偏切哪边（快慢都切，
 * 慢滑时高亮已跟手指走，松手切高亮那个）；
 * 正上快甩 → 回桌面（和系统上滑回家同结果，不算抢手势）；
 * 其余上滑停住松手 → 展开点选。
 */
fun classifyRecentsGesture(
    dxDp: Float,
    dyDp: Float,
    velocityYDpPerSec: Float,
): RecentsFloatGesture {
    val adx = kotlin.math.abs(dxDp)
    val upDp = -dyDp
    return when {
        upDp < RECENTS_GESTURE_TRIGGER_UP_DP -> RecentsFloatGesture.NONE
        adx >= RECENTS_GESTURE_DIAGONAL_MIN_DP && adx >= upDp * 0.6f ->
            if (dxDp < 0) RecentsFloatGesture.SWITCH_LEFT
            else RecentsFloatGesture.SWITCH_RIGHT
        velocityYDpPerSec <= -RECENTS_GESTURE_HOME_MIN_VELOCITY_DP_S &&
            adx <= RECENTS_GESTURE_HOME_MAX_DX_DP ->
            RecentsFloatGesture.GO_HOME
        else -> RecentsFloatGesture.EXPAND
    }
}

/**
 * 触发带该不该在（v3）：开关开着且悬浮窗已授权就在——它隐形、不挡操作，
 * 前台是谁不参与判断，免得窗口事件误报/漏报时手势凭空失效。
 * 只有用户关开关（或撤悬浮窗授权）才撤掉。
 */
fun recentsFloatShouldShow(enabled: Boolean, canDrawOverlays: Boolean): Boolean =
    enabled && canDrawOverlays

/** 一条前台事件（使用情况访问 UsageEvents 的 MOVE_TO_FOREGROUND）：包名 + 时间戳。 */
data class RecentForegroundEvent(val packageName: String, val timeMillis: Long)

/**
 * 把 UsageEvents 前台事件按时间顺序回放进账本，只回放水位之后的新事件，
 * 返回新水位。为什么要水位：手势切换时我们先乐观记账（目标立刻变当前），
 * UsageEvents 上报滞后几百毫秒，若每次全量回放旧事件会把乐观排位冲掉；
 * 只回放新事件则滞后事件到达时目标已在队头、无副作用，用户手动切走
 * 的新事件照常把新应用顶到队头。
 * [trackable] 判定包名能不能进账（自己/系统界面/输入法/无启动入口不进）。
 */
fun replayRecentForegroundEvents(
    tracker: RecentAppsTracker,
    events: List<RecentForegroundEvent>,
    watermarkMillis: Long,
    trackable: (String) -> Boolean,
): Long {
    var watermark = watermarkMillis
    for (event in events.sortedBy { it.timeMillis }) {
        if (event.timeMillis <= watermarkMillis) continue
        tracker.onForeground(event.packageName, trackable(event.packageName))
        if (event.timeMillis > watermark) watermark = event.timeMillis
    }
    return watermark
}

/** 面板打开超过时限还没收起 = 触摸流丢失（系统抢手势没发 UP/CANCEL），看门狗强制收起自恢复，杜绝遮罩常驻拦截下方点按（704 真机 bug）。 */
fun recentsPanelStale(openedAtMillis: Long, nowMillis: Long, timeoutMillis: Long): Boolean =
    openedAtMillis > 0L && nowMillis - openedAtMillis >= timeoutMillis

/** 面板打开超过时限还没收起 = 触摸流丢失（系统抢手势没发 UP/CANCEL），看门狗强制收起自恢复，杜绝遮罩常驻拦截下方点按（704 真机 bug）。 */
fun recentsPanelStale(openedAtMillis: Long, nowMillis: Long, timeoutMillis: Long): Boolean =
    openedAtMillis > 0L && nowMillis - openedAtMillis >= timeoutMillis
