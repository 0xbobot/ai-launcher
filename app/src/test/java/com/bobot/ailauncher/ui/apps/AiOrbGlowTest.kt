package com.bobot.ailauncher.ui.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AI 页光球背景纯逻辑单测（Bob 2026-12-16 选定 ②呼吸光球；
 * 2026-12-17 同款感修正）：停靠点单调羽化到全透明、峰值克制、
 * 两处圆心都在容器内（圆形衰减完整可见）、半径区间锁定。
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
        assertTrue(AI_ORB_GLOW_PEAK_ALPHA in 0.2f..0.5f)
    }

    @Test
    fun `centers - inside container so round falloff is visible`() {
        // 旧版圆心在角外（1,1)/(0,1）只剩角部渐变/横带；
        // 修正后两处圆心都在容器内
        for (c in listOf(
            AI_ORB_GLOW_DOCK_CENTER_FRACTION,
            AI_ORB_GLOW_MENU_CENTER_FRACTION
        )) {
            assertTrue(c.x in 0f..1f)
            assertTrue(c.y in 0f..1f)
        }
        // 程序坞圆心在面板内右下区域
        assertTrue(AI_ORB_GLOW_DOCK_CENTER_FRACTION.x in 0.8f..0.95f)
        assertTrue(AI_ORB_GLOW_DOCK_CENTER_FRACTION.y in 0.85f..0.97f)
        // 菜单圆心在左半中心
        assertEquals(0.5f, AI_ORB_GLOW_MENU_CENTER_FRACTION.x, 0.001f)
        assertEquals(0.5f, AI_ORB_GLOW_MENU_CENTER_FRACTION.y, 0.001f)
    }

    @Test
    fun `radius factors - locked ranges`() {
        assertTrue(AI_ORB_GLOW_DOCK_RADIUS_FACTOR in 0.42f..0.48f)
        assertTrue(AI_ORB_GLOW_MENU_RADIUS_FACTOR in 0.75f..0.9f)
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
        // 菜单左半约 108×52：半径小于左半宽，光团在左半内
        // 圆形衰减、向右羽化不侵入「卸载」半
        assertTrue(
            aiOrbGlowRadiusPx(108f, 52f, AI_ORB_GLOW_MENU_RADIUS_FACTOR) < 108f
        )
        assertEquals(0f, aiOrbGlowRadiusPx(0f, 0f, AI_ORB_GLOW_DOCK_RADIUS_FACTOR), 0f)
    }
}
