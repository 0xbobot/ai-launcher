package com.bobot.ailauncher.ui.apps

/**
 * 横屏搜索输入框的浮动键盘兜底抬升（纯函数，2026-12-28 Bob 真机截图：
 * 693 横屏双手分工，浮动键盘停右下，输入框被键盘挡住只露「取消」，
 * 「没有被推起来」）。
 *
 * 根因：浮动键盘不向系统报告 ime inset（或报 0），底部栏的 imePadding
 * 因此不抬升，输入列留在屏底被浮动键盘盖住。竖屏同理，但浮动键盘
 * 主要横屏出现，本次只修横屏搜索态，不动竖屏口径。
 *
 * 口径：返回的是「在 imePadding＋导航栏 padding 之外还要补的额外
 * bottom padding（dp）」，不是总抬升——总底距 = ime inset 实际值
 * ＋已加的导航栏 padding＋输入框自带底距 10dp＋本函数返回值，
 * 因此不会与 imePadding 叠加双抬：
 * - 非横屏 / 未搜索：0（原口径，imePadding 照旧）。
 * - 停靠键盘（imeAnimationTarget 达到停靠量级）：0，ime inset 已
 *   正确抬升，信系统值，不补也不留空档。动画一开始 target 即为
 *   终值，不会先按兜底跳高再落回。
 * - 浮动键盘（ime/target 为 0 或只有小量 inset）：把输入框底边
 *   抬到距屏底约屏高 74% 处——截图里键盘顶距屏底约 72.5% 屏高
 *   （2048×924，键盘顶约 y=255），74% 让框底完整露在键盘上方
 *   并留数 dp 间隙；右列上方为空区，抬高不挡左 5 列结果。
 *   ime 实际值已超过兜底目标时补 0，总抬升即 ime 本身
 *   （max(ime, 兜底) 的等价写法）。
 *
 * 键盘收起 / 失焦 / 取消后搜索态关闭，本函数回 0，调用方动画
 * 回落原位不悬空。浮动键盘被其自身收起键关掉但焦点仍在时系统
 * 不给任何信号，框保持抬升、取消钮可见，点取消或点框外即回落
 * （真机验收项）。
 */

/** 输入框自带底距（AppCenterSections 横屏搜索态 padding bottom=10dp）。 */
internal const val LandscapeSearchInputBottomGapDp = 10

/**
 * imeAnimationTarget 达到此值视为停靠键盘在报 inset（横屏停靠
 * 键盘高远超此值）；低于此值按浮动键盘处理（不报或只报小量）。
 */
internal const val LandscapeDockedImeTargetMinDp = 120

/** 浮动键盘兜底：输入框底边距屏底的目标比例（见文件头截图量测）。 */
internal const val LandscapeFloatingKeyboardTargetFraction = 0.74f

/** 兜底目标底距的夹取范围：小高屏不顶出屏外，平板不飞太高。 */
internal const val LandscapeFloatingKeyboardTargetMinDp = 160
internal const val LandscapeFloatingKeyboardTargetMaxDp = 340

/**
 * 额外抬升（dp，纯函数）。
 *
 * @param imeBottomDp ime inset 实际值（imePadding 已按此抬升）。
 * @param imeTargetBottomDp imeAnimationTarget 下缘（停靠键盘动画
 *   终值；浮动键盘为 0 或小量）。
 * @param navBottomDp 调用方已加的导航栏 bottom padding（ime 可见
 *   时调用方不加，传 0）。
 * @param screenHeightDp 横屏屏高（短边）。
 */
internal fun landscapeSearchExtraLiftDp(
    isLandscape: Boolean,
    searchActive: Boolean,
    imeBottomDp: Int,
    imeTargetBottomDp: Int,
    navBottomDp: Int,
    screenHeightDp: Int
): Int {
    if (!isLandscape || !searchActive) return 0
    // 停靠键盘：ime inset 已正确抬升，不补（防双抬与空档）。
    if (imeTargetBottomDp >= LandscapeDockedImeTargetMinDp) return 0
    val targetBottomOffsetDp = (screenHeightDp *
        LandscapeFloatingKeyboardTargetFraction).toInt()
        .coerceIn(
            LandscapeFloatingKeyboardTargetMinDp,
            LandscapeFloatingKeyboardTargetMaxDp
        )
    val alreadyLiftedDp = imeBottomDp.coerceAtLeast(0) +
        navBottomDp.coerceAtLeast(0) + LandscapeSearchInputBottomGapDp
    return (targetBottomOffsetDp - alreadyLiftedDp).coerceAtLeast(0)
}
