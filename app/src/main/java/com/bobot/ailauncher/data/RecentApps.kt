package com.bobot.ailauncher.data

/**
 * 多任务手势（Bob 2026-12-30 起，v3 2026-12-31）：系统多任务唤不起来，
 * 替代入口。v2 常驻三段横线影响应用操作，v3 平时什么都没有，只在屏幕
 * 最底边中间留一条极薄隐形触发带：从最底边上滑拉起最近应用面板
 * （一套面板，当前居中、最近的左右待命、更早的继续往外排，最多
 * 6 个），升起后横移选格、松手切高亮那个，停住转点选；没有
 * 「先 3 个再展开 6 个」的第二段（Bob 2026-12-31：两个太奇怪，合并）。
 * 顺序靠使用情况访问的 UsageEvents 前台事件回放记账（Bob 2026-12-31：
 * 不做全部最近任务，无障碍随之去掉，只留悬浮窗+使用情况访问两项授权）。
 * 纯逻辑，无 Android 依赖，可单测。
 *
 * 账本记最近一列前台应用（MRU 去重，新到旧）。只记「能切过去的应用」：
 * 自己（AI 桌面）、系统界面、输入法不进账——它们不是用户要切的任务，
 * 进账会把真正的上一个挤掉。
 * [lastForeground] 记最近一次前台包名（含自己），只供排位刷新参考；
 * 触发带显隐不看它。
 */
class RecentAppsTracker(private val ownPackage: String) {

    private val mru = mutableListOf<String>()

    /** 最近应用列（新到旧，[0]=当前）；面板排位读它 */
    val recentApps: List<String> get() = mru.toList()

    /** 当前前台应用（已过滤）；还没记到时为 null */
    val current: String? get() = mru.getOrNull(0)

    /** 上一个应用，面板里紧挨当前左侧；没有时为 null */
    val previous: String? get() = mru.getOrNull(1)

    /** 上上个应用，面板里紧挨当前右侧；没有时为 null */
    val third: String? get() = mru.getOrNull(2)

    /** 最近一次前台包名（含自己、未过滤），只供浮窗显隐判断 */
    var lastForeground: String? = null
        private set

    /**
     * 前台切到 [pkg]。返回账本是否变化。
     * [trackable] 为 false（自己/系统界面/输入法/无启动入口）时只更新
     * [lastForeground]，不进账。已在账里的应用切回来时移到队头，
     * 原当前顺位变成紧挨左侧、第三个仍留紧挨右侧——最近三个一滑互达
     * 靠这个排位，更早的在面板里继续往外排（见 [recentsPanelOrder]）。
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
        /** 账本上限：面板最多露 6 个，多记两个防切走后排位断档 */
        const val MAX_RECENT = 8
    }
}

/** 面板一排最多露几个最近应用（上滑升起和停住点选同一排、同一个数）。 */
const val RECENTS_PANEL_MAX_APPS = 6

/**
 * 面板排位（一套面板，Bob 2026-12-31 合并 3/6）：[recentApps] 是 MRU
 * 新到旧（[0]=当前）。当前居中，最近的左右待命——上一个紧挨左侧、
 * 上上个紧挨右侧——更早的继续往外排（第 4 个在左外侧、第 5 个在
 * 右外侧、第 6 个在最左），最多 [maxApps] 个。升起后横移高亮从
 * 当前出发，朝哪边移选哪边、移得越远选得越早；停住点选同一排，
 * 不再有「手势中 3 个、停住展开 6 个」的第二段。
 * 例：MRU [当前,a,b,c,d,e] → 面板 [e,c,a,当前,b,d]。
 */
fun recentsPanelOrder(
    recentApps: List<String>,
    maxApps: Int = RECENTS_PANEL_MAX_APPS,
): List<String> {
    val apps = recentApps.take(maxApps.coerceAtLeast(0))
    if (apps.isEmpty()) return emptyList()
    val leftNearestFirst = mutableListOf<String>()
    val rightNearestFirst = mutableListOf<String>()
    for (i in 1 until apps.size) {
        if (i % 2 == 1) leftNearestFirst.add(apps[i]) else rightNearestFirst.add(apps[i])
    }
    return leftNearestFirst.reversed() + apps[0] + rightNearestFirst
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
 * 多任务手势判定结果（Bob 2027-01-02 定口径）：只保留底部上滑触发，
 * 屏幕内长按/横滑触发入口去掉——长按空格等底部功能不再误开面板。
 * 704 上滑曾与系统手势冲突+遮罩卡住，705 的独立面板窗/保险收起/
 * CANCEL 自恢复保留，只把触发判定换回上滑。
 */
enum class RecentsFloatGesture {
    RISE, NONE
}

/** 上滑触发面板的最小上移（dp）：滑过它面板升起并震动反馈。 */
const val RECENTS_GESTURE_TRIGGER_DY_DP = 36f

/** 面板升起后手指停住转点选的时长（ms）：静止长按本身永不触发。 */
const val RECENTS_GESTURE_HOLD_MS = 320L

/** 触发带尺寸（dp）：极薄贴最底边，只压系统手势条区，不压空格键/应用底栏。 */
const val RECENTS_BAND_WIDTH_DP = 170f
const val RECENTS_BAND_HEIGHT_DP = 10f

/**
 * 按总位移判触发（只认底部上滑）：
 * 上移过触发距离且纵向占主导 → 升起面板（之后横移选格、松手切）；
 * 横滑、点按、静止长按、下滑 → 一律不触发，不抢底部功能。
 */
fun classifyRecentsGesture(dxDp: Float, dyDp: Float): RecentsFloatGesture {
    val adx = kotlin.math.abs(dxDp)
    return if (dyDp <= -RECENTS_GESTURE_TRIGGER_DY_DP && -dyDp > adx) {
        RecentsFloatGesture.RISE
    } else {
        RecentsFloatGesture.NONE
    }
}

/** 键盘可见时触发带整带触摸透传：空格键等底部功能优先，多任务让开。 */
fun recentsBandTouchable(imeVisible: Boolean): Boolean = !imeVisible

/** 静止长按永不触发；只有上滑已升起面板后停住，才转停住点选。 */
fun recentsHoldShouldSelect(risen: Boolean, alreadySelect: Boolean): Boolean =
    risen && !alreadySelect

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
