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
        // 吸顶图标轨：细行 34 常驻，徽章/图标 22、间距 6、最多 8 图标
        assertEquals(34, AppCenterStickyTrailHeightDp)
        assertEquals(22, AppCenterStickyTrailIconDp)
        assertEquals(6, AppCenterStickyTrailGapDp)
        assertEquals(8, AppCenterStickyTrailMaxIcons)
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
        // 竖屏不凝缩（Bob 2026-12-23 晚）：占比 0.78、底距 56
        assertEquals(0.78f, RAIL_FRACTION_PORTRAIT)
        assertEquals(0.84f, RAIL_FRACTION_LANDSCAPE)
        assertEquals(56, RAIL_BOTTOM_INSET_DP)
    }

    @Test
    fun railPlacement_portrait_bottomAlignedInThumbArc() {
        // Bob 设备推算：竖屏列表容器约 789dp，rail 容器
        // = 列表高 − 底距 56 = 733dp；占比 0.78 → 高约 572dp，
        // 顶边约屏高 31%，仍在拇指可达区。
        val (top, height) = railPlacement(
            containerHeightPx = 733f,
            fraction = RAIL_FRACTION_PORTRAIT,
            itemCount = 29,
            visible = true,
            maxRowHeightPx = 32f,
        )
        assertEquals(571.7f, height, 0.1f)
        assertEquals(161.3f, top, 0.1f)
        // 底对齐：顶 + 高 = 容器高
        assertEquals(733f, top + height, 0.1f)
        // 29 项槽高 ≥17.4 全字母门槛，不凝缩
        assertTrue(height / 29 >= RAIL_GLYPH_NEEDED_SP)
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(height, itemCount = 29, fontScale = 1f)
        )
    }

    @Test
    fun railPlacement_manyItems_stillFullLetters() {
        // 满配 32 项槽高约 17.9dp 仍过门槛，竖屏全字母不凝缩
        val (_, height) = railPlacement(733f, RAIL_FRACTION_PORTRAIT, 32, true, 32f)
        assertTrue(height / 32 >= RAIL_GLYPH_NEEDED_SP)
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(height, itemCount = 32, fontScale = 1f)
        )
        // 字体 1.3 门槛 22.6dp 物理装不下，仍按既有规则凝缩
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(height, itemCount = 32, fontScale = 1.3f)
        )
    }

    @Test
    fun railPlacement_fewItems_rowCapNotStretched() {
        // 字母少时行高封顶 32dp，整列靠下收紧不拉满
        val (top, height) = railPlacement(733f, RAIL_FRACTION_PORTRAIT, 10, true, 32f)
        assertEquals(320f, height, 0.1f)
        assertEquals(413f, top, 0.1f)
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
        val visible = railPlacement(733f, RAIL_FRACTION_PORTRAIT, 29, true, 32f)
        val invisible = railPlacement(733f, RAIL_FRACTION_PORTRAIT, 29, false, 32f)
        assertEquals(visible, invisible)
    }

    @Test
    fun stickyTrail_capacityAndOverflow() {
        // 滚过 ≤8 全摆，超 8 摆最新 7 + 「+N」，字母永不被挤掉
        assertEquals(0, stickyTrailShownCount(0))
        assertEquals(0, stickyTrailOverflowCount(0))
        assertEquals(8, stickyTrailShownCount(8))
        assertEquals(0, stickyTrailOverflowCount(8))
        assertEquals(7, stickyTrailShownCount(9))
        assertEquals(2, stickyTrailOverflowCount(9))
        assertEquals(7, stickyTrailShownCount(20))
        assertEquals(13, stickyTrailOverflowCount(20))
    }

    @Test
    fun stickyTrail_visibleIndices_newestLeftmost() {
        // 左端插入：左→右降序，最新在最左、第一个应用靠字母
        assertEquals(emptyList<Int>(), stickyTrailVisibleIndices(0, 10))
        assertEquals(listOf(0), stickyTrailVisibleIndices(1, 10))
        assertEquals(listOf(2, 1, 0), stickyTrailVisibleIndices(3, 10))
        assertEquals((7 downTo 0).toList(), stickyTrailVisibleIndices(8, 10))
        // 超 8 只摆最新 7 个，更早的进 +N（字母旁）
        assertEquals((8 downTo 2).toList(), stickyTrailVisibleIndices(9, 20))
        assertEquals((19 downTo 13).toList(), stickyTrailVisibleIndices(20, 20))
    }

    @Test
    fun stickyPassedCount_rowCenterCrossing() {
        // 组标 index 10、应用 11..15（5 个），行高 56
        // 还在组标：0；首行滚过一半：1；首行刚开始滚：0
        assertEquals(0, stickyPassedCount(10, 0, 11, 5, 56f))
        assertEquals(0, stickyPassedCount(11, 20, 11, 5, 56f))
        assertEquals(1, stickyPassedCount(11, 29, 11, 5, 56f))
        assertEquals(3, stickyPassedCount(13, 40, 11, 5, 56f))
        // 已到下一组组标：本组全滚过
        assertEquals(5, stickyPassedCount(16, 0, 11, 5, 56f))
        // 反向滑回组标：归零，轨按位置恢复
        assertEquals(0, stickyPassedCount(10, 30, 11, 5, 56f))
        assertEquals(0, stickyPassedCount(12, 0, 11, 0, 56f))
    }

    @Test
    fun stickySectionIndex_lastHeaderPassed() {
        val headers = listOf(0, 5, 12, 20)
        assertEquals(0, stickySectionIndexAt(headers, 0))
        assertEquals(0, stickySectionIndexAt(headers, 4))
        assertEquals(1, stickySectionIndexAt(headers, 5))
        assertEquals(2, stickySectionIndexAt(headers, 19))
        assertEquals(3, stickySectionIndexAt(headers, 99))
        assertEquals(-1, stickySectionIndexAt(emptyList(), 0))
    }
}
