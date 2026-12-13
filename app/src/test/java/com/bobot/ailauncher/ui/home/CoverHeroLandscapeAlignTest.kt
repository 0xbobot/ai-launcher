package com.bobot.ailauncher.ui.home

import androidx.compose.ui.unit.dp
import com.bobot.ailauncher.ui.apps.landscapeDockTopDp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 横屏 hero 与程序坞竖列顶对齐单测（Bob 2026-12-13 竖列改版）：
 * hero 内容顶 = 根顶距 max(16, 状态栏) + hero 顶距 12；竖列顶距同式
 * （landscapeDockTopDp），两边顶边落同一高度。563 的卡片顶边对齐
 * D2 Dock 顶边机制已作废（Dock 不再底锚定），相关断言随之删除。
 */
class CoverHeroLandscapeAlignTest {

    @Test
    fun `landscape hero top padding is 12dp`() {
        assertEquals(12.dp, CoverHeroLandscapeTopPadding)
    }

    @Test
    fun `dock column top aligns hero content top`() {
        // 状态栏矮于 16dp：根顶距取 16，hero 顶 = 竖列顶 = 28。
        assertEquals(28f, landscapeDockTopDp(0f), 0.001f)
        assertEquals(28f, landscapeDockTopDp(16f), 0.001f)
        // 状态栏更高：根顶距跟状态栏，竖列顶同步下移，仍对齐。
        assertEquals(36f, landscapeDockTopDp(24f), 0.001f)
        assertEquals(
            24f + CoverHeroLandscapeTopPadding.value,
            landscapeDockTopDp(24f),
            0.001f
        )
    }

    @Test
    fun `portrait hero top padding unchanged`() {
        assertEquals(56.dp, CoverHeroGiantTimeTopPadding)
        assertEquals(16.dp, CoverHeroGiantTimeTopPaddingCompact)
    }
}
