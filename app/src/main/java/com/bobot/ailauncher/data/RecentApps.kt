package com.bobot.ailauncher.data

/**
 * 多任务浮窗（Bob 2026-12-30）：系统多任务唤不起来，浮窗替代入口。
 * v2 三段细横线贴底覆盖系统手势条：中间段=当前应用，左段=上一个，
 * 右段=上上个，三个应用任一出发一甩到达；慢拖展开最近一排点选。
 * 纯逻辑，无 Android 依赖，可单测。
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

    /** 上一个应用，横线左段、左甩切的目标；没有时为 null */
    val previous: String? get() = mru.getOrNull(1)

    /** 上上个应用，横线右段、右甩切的目标；没有时为 null */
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
 * 浮窗手势判定结果（v2 三段横线）：
 * 点按=最近任务；快甩左/右=直切左段/右段应用；慢拖=展开一排点选；
 * 上滑=回家（横线覆盖了系统手势条位置，回家手势由浮窗接管）。
 */
enum class RecentsFloatGesture {
    TAP, SWITCH_LEFT, SWITCH_RIGHT, EXPAND, GO_HOME, NONE
}

/** 快甩直切的最小横移（dp）。 */
const val RECENTS_FLOAT_FLING_MIN_DP = 40f

/** 快甩直切的最小松手速度（dp/s）：快慢分流线，真机手感校。 */
const val RECENTS_FLOAT_FLING_MIN_VELOCITY_DP_S = 600f

/** 慢拖展开的最小横移（dp）与最短按住时长（ms）。 */
const val RECENTS_FLOAT_EXPAND_MIN_DP = 24f
const val RECENTS_FLOAT_EXPAND_MIN_MS = 250L

/** 点按的最大位移（dp）：超过就不算点按，避免滑动误触唤起。 */
const val RECENTS_FLOAT_TAP_MAX_DP = 10f

/** 上滑回家的最小纵移（dp）。 */
const val RECENTS_FLOAT_HOME_MIN_DP = 40f

/**
 * 按总位移+松手速度+时长判手势：
 * 上滑纵向占优过阈值 → 回家；横移过阈值且松手速度快 → 朝哪边甩切哪边；
 * 横移过展开阈值且按住够久（或拖得很远但速度慢）→ 展开点选；
 * 位移很小 → 点按；其余（半截滑动滑回）→ 无动作。
 */
fun classifyRecentsFloatGesture(
    dxDp: Float,
    dyDp: Float,
    velocityXDpPerSec: Float,
    durationMs: Long,
): RecentsFloatGesture {
    val adx = kotlin.math.abs(dxDp)
    val ady = kotlin.math.abs(dyDp)
    val avx = kotlin.math.abs(velocityXDpPerSec)
    return when {
        dyDp <= -RECENTS_FLOAT_HOME_MIN_DP && ady > adx ->
            RecentsFloatGesture.GO_HOME
        adx >= RECENTS_FLOAT_FLING_MIN_DP && adx >= ady &&
            avx >= RECENTS_FLOAT_FLING_MIN_VELOCITY_DP_S ->
            if (dxDp < 0) RecentsFloatGesture.SWITCH_LEFT
            else RecentsFloatGesture.SWITCH_RIGHT
        adx >= RECENTS_FLOAT_EXPAND_MIN_DP && adx >= ady &&
            (durationMs >= RECENTS_FLOAT_EXPAND_MIN_MS || adx >= 72f) ->
            RecentsFloatGesture.EXPAND
        adx <= RECENTS_FLOAT_TAP_MAX_DP && ady <= RECENTS_FLOAT_TAP_MAX_DP ->
            RecentsFloatGesture.TAP
        else -> RecentsFloatGesture.NONE
    }
}

/**
 * 浮窗该不该显示（Bob 2026-12-31）：开关开着且悬浮窗已授权就永远显示，
 * 固定在屏幕底部——AI 桌面内、系统界面、输入法弹窗都不藏。
 * 前台是谁不参与判断，免得窗口事件误报/漏报时横线凭空消失。
 * 只有用户关开关（或撤悬浮窗授权）才消失。
 */
fun recentsFloatShouldShow(enabled: Boolean, canDrawOverlays: Boolean): Boolean =
    enabled && canDrawOverlays
