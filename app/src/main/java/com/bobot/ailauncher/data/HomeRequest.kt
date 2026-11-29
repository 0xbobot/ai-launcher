package com.bobot.ailauncher.data

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Home 意图复位请求（底部上滑手势 / 点应用图标 → 回桌面首页）。
 * MainActivity.onNewIntent 收到 ACTION_MAIN 时 +1，MainScreen 收集到
 * 序号变化就执行一次复位（路由回 home、D3 回记住档、收键盘、关浮层）。
 * 用 MutableStateFlow 是仓内惯例（OtaUpdater.latestAvailable 同款）；
 * 不走 EventBus/LauncherEvent——那条总线的约定是事件是事实陈述、
 * 决策权在 AiBrain，不允许 UI 直调引擎，纯 UI 导航指令不绕经它。
 */
object HomeRequest {
    /** 单调递增的请求序号；0 为初始值，MainScreen 收到 0 不动作。 */
    val requests = MutableStateFlow(0L)

    fun request() {
        requests.value += 1
    }
}
