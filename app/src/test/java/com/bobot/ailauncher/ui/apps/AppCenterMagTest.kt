package com.bobot.ailauncher.ui.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A 杂志排版（Bob 2026-12-23 选 A＋动效＋rail 人体工学）几何单测：
 * 行高/图标/左轴/组标口径、入场级联错峰、rail 人体工学落位。
 */
class AppCenterMagTest {

    @Test
    fun rowGeometry_iconAxis52_row56() {
        assertEquals(56, AppCenterRowHeightDp)
        assertEquals(40, AppCenterRowIconDp)
        // 图标左轴 = 段 padding 36 + 行内 16 = 52（旧 88）
        assertEquals(52, AppCenterIconAxisDp)
        assertEquals(36, AppCenterGroupHeaderHeightDp)
        assertEquals(24, AppCenterGroupLabelStartDp)
        assertEquals(16, AppCenterGoldLineDp)
        // 行高 = 图标 40 + 上下各 8；触控 ≥48
        assertEquals(AppCenterRowHeightDp, AppCenterRowIconDp + 16)
        assertTrue(AppCenterRowHeightDp >= 48)
    }

    @Test
    fun entranceDelay_staggerCapped() {
        assertEquals(0L, appCenterEntranceDelayMs(0))
        assertEquals(28L, appCenterEntranceDelayMs(1))
        assertEquals(280L, appCenterEntranceDelayMs(10))
        // 首屏之后不再错峰（级联只首屏）
        assertEquals(280L, appCenterEntranceDelayMs(30))
        assertEquals(0L, appCenterEntranceDelayMs(-3))
    }

    @Test
    fun railFractions_ergonomic() {
        assertEquals(0.68f, RAIL_FRACTION_PORTRAIT)
        assertEquals(0.84f, RAIL_FRACTION_LANDSCAPE)
        assertEquals(72, RAIL_BOTTOM_INSET_DP)
    }

    @Test
    fun railPlacement_portrait_bottomAlignedInThumbArc() {
        // Bob 设备推算：竖屏列表容器约 827dp（删标题后），rail 容器
        // = 列表高 − 底距 72 = 755dp；占比 0.68 → 高约 513dp，
        // 顶边在容器内约 242dp 处，整列落在容器下 2/3 区。
        val (top, height) = railPlacement(
            containerHeightPx = 755f,
            fraction = RAIL_FRACTION_PORTRAIT,
            itemCount = 28,
            visible = true,
            maxRowHeightPx = 32f,
        )
        assertEquals(513.4f, height, 0.1f)
        assertEquals(241.6f, top, 0.1f)
        // 底对齐：顶 + 高 = 容器高
        assertEquals(755f, top + height, 0.1f)
        // 典型 28 项槽高仍 ≥17.4 全字母门槛
        assertTrue(height / 28 >= RAIL_GLYPH_NEEDED_SP)
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(height, itemCount = 28, fontScale = 1f)
        )
    }

    @Test
    fun railPlacement_manyItems_condensedNotClipped() {
        // 项目满配 32 项时槽高低于门槛 → 按既有规则切凝缩，不裁字
        val (_, height) = railPlacement(755f, RAIL_FRACTION_PORTRAIT, 32, true, 32f)
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(height, itemCount = 32, fontScale = 1f)
        )
    }

    @Test
    fun railPlacement_fewItems_rowCapNotStretched() {
        // 字母少时行高封顶 32dp，整列靠下收紧不拉满
        val (top, height) = railPlacement(755f, RAIL_FRACTION_PORTRAIT, 10, true, 32f)
        assertEquals(320f, height, 0.1f)
        assertEquals(435f, top, 0.1f)
    }

    @Test
    fun railPlacement_landscape() {
        // 横屏容器约 340dp，占比 0.84 → 高约 286dp，顶边下沉；
        // 凝缩 12 槽槽高约 24dp，段标签装得下
        val (top, height) = railPlacement(
            containerHeightPx = 340f,
            fraction = RAIL_FRACTION_LANDSCAPE,
            itemCount = 28,
            visible = true,
            maxRowHeightPx = 32f,
        )
        assertEquals(285.6f, height, 0.1f)
        assertEquals(54.4f, top, 0.1f)
        assertTrue(height / 12 >= 20f)
    }

    @Test
    fun railPlacement_invisibleTrigger_matchesVisible() {
        // 左侧隐形触发区同占比同容器时落位与可见 rail 一致
        // （项目多到行高封顶不生效时严格相等）
        val visible = railPlacement(755f, RAIL_FRACTION_PORTRAIT, 28, true, 32f)
        val invisible = railPlacement(755f, RAIL_FRACTION_PORTRAIT, 28, false, 32f)
        assertEquals(visible, invisible)
    }
}
