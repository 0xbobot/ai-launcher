package com.bobot.ailauncher.ui.apps

import android.content.Context
import com.bobot.ailauncher.data.AppInfo
import com.bobot.ailauncher.data.groupAppsByLetter

/**
 * 三处字母导航（应用中心竖屏、应用中心横屏、首页选择器）共用的项目表构造。
 *
 * 字母导航完全统一（Bob 2026-10-25 追问「为什么不改」）：332 只做到了块高等，
 * 行高＝块高／项目数仍不同——首页此前硬编码 31 项（房子＋分隔＋★＋分隔＋完整
 * A-Z＋分隔＋👁），应用中心则随本机应用变化。此后三处一律走本函数，项目数
 * 随本机应用严格一致，块高等后行距随之严格一致；再漂移只能是调用方传参不一，
 * 构造本身没有第二份实现可供漂移。
 *
 * 构造（与此前应用中心竖屏／横屏逐字一致）：
 * 房子；有 Dock 应用时分隔＋★；分隔；有未读组时信封＋分隔；有应用字母；
 * 有折叠组时分隔＋收纳盒；有隐藏应用时分隔＋👁。折叠专位在字母与隐藏之间，
 * 未读专位在字母之前，与主列表段顺序一致（未读 → A-Z → 折叠组 → 隐藏区）。
 */
internal fun buildRailItems(
    hasDock: Boolean,
    letters: List<Char>,
    hasHidden: Boolean,
    hasFold: Boolean = false,
    hasUnread: Boolean = false,
): List<RailItem> = buildList {
    add(RailItem.House)
    if (hasDock) {
        add(RailItem.Separator)
        add(RailItem.Star)
    }
    add(RailItem.Separator)
    if (hasUnread) {
        add(RailItem.Unread)
        add(RailItem.Separator)
    }
    letters.forEach { add(RailItem.Letter(it)) }
    if (hasFold) {
        add(RailItem.Separator)
        add(RailItem.Fold)
    }
    if (hasHidden) {
        add(RailItem.Separator)
        add(RailItem.Eye)
    }
}

/**
 * 与应用中心 azGroups 同口径的字母集：AppCatalog.visibleApps（去本应用、去隐藏、
 * Collator(CHINA) 排序）按拼音首字母分组，'#' 排最后。首页选择器 letters 取此，
 * 与应用中心 letters 同源；此前首页硬编码完整 A-Z 时，选一个应用中心没有的
 * 字母会落到应用中心的前后最近字母兜底，统一后该兜底不再被 picker 触发。
 *
 * 直接复用 [groupAppsByLetter]（与 azGroups 同一个分组实现）只取字母——
 * 此前这里另写一份建表＋排序，与 azGroups 逐字重复，改一处漏一处。
 */
internal fun railLettersFromVisibleApps(
    visibleApps: List<AppInfo>,
    context: Context,
): List<Char> =
    groupAppsByLetter(visibleApps) { app -> groupKey(app.label) { c -> pinyinInitialWithDict(context, c) } }
        .map { it.first }
