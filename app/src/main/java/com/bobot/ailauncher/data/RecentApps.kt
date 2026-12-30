package com.bobot.ailauncher.data

/**
 * 多任务浮窗（Bob 2026-12-30：系统多任务唤不起来，浮窗替代入口）：
 * 记最近两个前台应用，左滑切回上一个。纯逻辑，无 Android 依赖，可单测。
 *
 * 只记「能切过去的应用」：自己（AI 桌面）、系统界面、输入法不进账——
 * 它们不是用户要切的任务，进账会把真正的上一个挤掉。
 * [lastForeground] 记最近一次前台包名（含自己），浮窗靠它决定显隐：
 * 在 AI 桌面内不显示（已有程序坞和字母导航）。
 */
class RecentAppsTracker(private val ownPackage: String) {

    /** 当前前台应用（已过滤）；还没记到时为 null */
    var current: String? = null
        private set

    /** 上一个应用，左滑切的目标；没有时为 null */
    var previous: String? = null
        private set

    /** 最近一次前台包名（含自己、未过滤），只供浮窗显隐判断 */
    var lastForeground: String? = null
        private set

    /**
     * 前台切到 [pkg]。返回 current/previous 是否变化。
     * [trackable] 为 false（自己/系统界面/输入法/无启动入口）时只更新
     * [lastForeground]，不进账。
     */
    fun onForeground(pkg: String, trackable: Boolean): Boolean {
        lastForeground = pkg
        if (!trackable || pkg == ownPackage || pkg == current) return false
        previous = current
        current = pkg
        return true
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

/** 浮窗手势判定结果（最小版只有点按与左滑；右滑收起/长按菜单先不做）。 */
enum class RecentsFloatGesture { TAP, SWITCH_PREVIOUS, DRAG_VERTICAL, NONE }

/** 左滑切上一个的位移阈值（dp）：滑过松手才切，滑回松手取消。 */
const val RECENTS_FLOAT_SWITCH_DP = 48f

/** 点按的最大位移（dp）：超过就不算点按，避免滑动误触唤起。 */
const val RECENTS_FLOAT_TAP_MAX_DP = 10f

/** 纵向拖动挪位的最小位移（dp）。 */
const val RECENTS_FLOAT_DRAG_MIN_DP = 14f

/**
 * 按总位移判手势：横向左滑过阈值且横向占优 → 切上一个；
 * 纵向占优过最小位移 → 拖动挪位；位移很小 → 点按；其余（右滑、半截左滑）→ 无动作。
 */
fun classifyRecentsFloatGesture(dxDp: Float, dyDp: Float): RecentsFloatGesture {
    val adx = kotlin.math.abs(dxDp)
    val ady = kotlin.math.abs(dyDp)
    return when {
        dxDp <= -RECENTS_FLOAT_SWITCH_DP && adx >= ady ->
            RecentsFloatGesture.SWITCH_PREVIOUS
        ady >= RECENTS_FLOAT_DRAG_MIN_DP && ady > adx ->
            RecentsFloatGesture.DRAG_VERTICAL
        adx <= RECENTS_FLOAT_TAP_MAX_DP && ady <= RECENTS_FLOAT_TAP_MAX_DP ->
            RecentsFloatGesture.TAP
        else -> RecentsFloatGesture.NONE
    }
}
