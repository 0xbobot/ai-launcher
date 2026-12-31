package com.bobot.ailauncher.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 多任务手势授权引导（Bob 2026-12-30「一个开关要操作两次，不太直观」）：
 * 引导顺序先悬浮窗再使用情况访问、两项全齐才算开关开，纯逻辑锁死；
 * 展开行打勾/去打开、返回自动进下一步靠代码结构 + 真机验收。
 */
class RecentsFloatGuideTest {

    @Test
    fun nextStepOverlayFirst() {
        assertEquals(1, recentsFloatNextStep(overlayGranted = false, usageGranted = false))
        assertEquals(1, recentsFloatNextStep(overlayGranted = false, usageGranted = true))
    }

    @Test
    fun nextStepUsageSecond() {
        assertEquals(2, recentsFloatNextStep(overlayGranted = true, usageGranted = false))
    }

    @Test
    fun nextStepNullWhenBothGranted() {
        assertNull(recentsFloatNextStep(overlayGranted = true, usageGranted = true))
    }

    @Test
    fun switchOnOnlyWhenEnabledAndBothGranted() {
        assertTrue(recentsFloatSwitchOn(enabled = true, overlayGranted = true, usageGranted = true))
        assertFalse(recentsFloatSwitchOn(enabled = true, overlayGranted = false, usageGranted = true))
        assertFalse(recentsFloatSwitchOn(enabled = true, overlayGranted = true, usageGranted = false))
        assertFalse(recentsFloatSwitchOn(enabled = false, overlayGranted = true, usageGranted = true))
    }
}
