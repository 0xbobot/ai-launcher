package com.bobot.ailauncher.ui.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AI 页光球背景纯逻辑单测（Bob 2026-12-16 选定 ②呼吸光球）：
 * 停靠点单调羽化到全透明、峰值克制、半径按长边缩放。
 */
class AiOrbGlowTest {

    @Test
    fun `stops - feather monotonically to transparent`() {
        val stops = AI_ORB_GLOW_STOPS
        assertEquals(0f, stops.first().first, 0f)
        assertEquals(1f, stops.first().second, 0f)
        assertEquals(1f, stops.last().first, 0f)
        assertEquals(0f, stops.last().second, 0f)
        for (i in 1 until stops.size) {
            assertTrue(stops[i].first > stops[i - 1].first)
            assertTrue(stops[i].second < stops[i - 1].second)
        }
    }

    @Test
    fun `peak alpha - restrained over warm tint`() {
        assertTrue(AI_ORB_GLOW_PEAK_ALPHA in 0.2f..0.45f)
    }

    @Test
    fun `radius - scales with long edge`() {
        // 竖屏程序坞内容约 379×132：半径按宽
        assertEquals(
            379f * AI_ORB_GLOW_DOCK_RADIUS_FACTOR,
            aiOrbGlowRadiusPx(379f, 132f, AI_ORB_GLOW_DOCK_RADIUS_FACTOR),
            0.001f
        )
        // 横屏竖列约 136×318：半径按高，光晕沉列底
        assertEquals(
            318f * AI_ORB_GLOW_DOCK_RADIUS_FACTOR,
            aiOrbGlowRadiusPx(136f, 318f, AI_ORB_GLOW_DOCK_RADIUS_FACTOR),
            0.001f
        )
        // 菜单左半约 108×52：半径放大铺满左半
        assertTrue(
            aiOrbGlowRadiusPx(108f, 52f, AI_ORB_GLOW_MENU_RADIUS_FACTOR) > 108f
        )
        assertEquals(0f, aiOrbGlowRadiusPx(0f, 0f, AI_ORB_GLOW_DOCK_RADIUS_FACTOR), 0f)
    }
}
