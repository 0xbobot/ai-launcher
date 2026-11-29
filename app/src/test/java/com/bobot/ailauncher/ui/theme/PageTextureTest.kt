package com.bobot.ailauncher.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 抽屉半透明回归锁（2026-11-29）：应用中心抽屉背景必须半透明——首页在系统手势
 * 窗口恢复约 130ms 里要透出来，消掉回桌面白闪；同时不能透到接近全透明（抽屉
 * 打开时像没打开）。只锁取值区间（0, 1），不锁具体数值（0.8 可调）。
 */
class PageTextureTest {

    @Test
    fun appCenterBackgroundIsTranslucent() {
        assertTrue(AppCenterBackgroundAlpha > 0f)
        assertTrue(AppCenterBackgroundAlpha < 1f)
    }
}
