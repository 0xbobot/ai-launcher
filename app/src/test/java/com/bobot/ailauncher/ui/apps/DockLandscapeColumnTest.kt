package com.bobot.ailauncher.ui.apps

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 横屏程序坞右侧竖列几何单测（Bob 2026-12-13 确认方案）：
 * D1 88×312、D2 136×318、左区预留按 D2 算死 176、卡片本体封顶 480；
 * 小屏横屏先压图标间距、图标不缩。竖屏几何不在本文件（原样不动）。
 */
class DockLandscapeColumnTest {

    @Test
    fun `panel sizes match approved mockup`() {
        assertEquals(88.dp, LandscapeDockD1PanelWidth)
        assertEquals(136.dp, LandscapeDockD2PanelWidth)
        assertEquals(312f, LandscapeDockD1PanelHeightDp, 0.001f)
        assertEquals(318f, LandscapeDockD2PanelHeightDp, 0.001f)
        // 逐项：D1 宽 56+2×16、高 4×56+3×16+2×20；
        // D2 宽 2×46+12+2×16、高 5×46+4×12+2×20。
        assertEquals(88f, 56f + 2 * 16f, 0.001f)
        assertEquals(312f, 4 * 56f + 3 * 16f + 2 * 20f, 0.001f)
        assertEquals(136f, 2 * 46f + 12f + 2 * 16f, 0.001f)
        assertEquals(318f, 5 * 46f + 4 * 12f + 2 * 20f, 0.001f)
    }

    @Test
    fun `reserve is fixed by D2 so left zone does not jump`() {
        // 176 = D2 面板 136 + 间隙 24 + end 边距 16（cutout 另加）。
        assertEquals(176f, LandscapeDockReserveDp, 0.001f)
        assertEquals(
            LandscapeDockReserveDp,
            LandscapeDockD2PanelWidth.value + 24f + 16f,
            0.001f
        )
        // Bob 设备横屏约 911dp：左区封顶 664，卡片槽 528、卡片本体 480
        // （2026-12-15 窄矮卡，Bob 真机判横屏卡太大后选定）。
        assertEquals(664f, landscapeCoverLeftWidthDp(911f), 0.001f)
        assertEquals(528f, landscapeCardSlotWidthDp(911f), 0.001f)
        assertEquals(480f, landscapeCardSlotWidthDp(911f) - 2 * 24f, 0.001f)
        // 窄横屏：左区 = 容器 − 176，不封顶、不为负。
        assertEquals(464f, landscapeCoverLeftWidthDp(640f), 0.001f)
        assertEquals(464f, landscapeCardSlotWidthDp(640f), 0.001f)
        assertEquals(0f, landscapeCoverLeftWidthDp(100f), 0.001f)
    }

    @Test
    fun `left zone never intersects D2 column`() {
        // 容器已吃 cutout 两侧 inset；D2 竖列左缘 = 容器 − 16 − 136。
        for (w in listOf(640f, 800f, 911f, 1280f)) {
            val leftRight = landscapeCoverLeftWidthDp(w)
            val columnLeft = w - 16f - LandscapeDockD2PanelWidth.value
            assertTrue("w=$w leftRight=$leftRight columnLeft=$columnLeft",
                leftRight <= columnLeft)
            // 卡片槽右缘同样不进竖列。
            assertTrue(landscapeCardSlotWidthDp(w) <= columnLeft)
        }
    }

    @Test
    fun `short landscape compresses gaps not icons`() {
        // 满高：间距 D1 16 / D2 12。
        assertEquals(312f, landscapeDockPanelHeightDp(DockState.D1, 400f), 0.001f)
        assertEquals(318f, landscapeDockPanelHeightDp(DockState.D2, 400f), 0.001f)
        assertEquals(16f, landscapeDockVerticalGapDp(DockState.D1, 312f), 0.001f)
        assertEquals(12f, landscapeDockVerticalGapDp(DockState.D2, 318f), 0.001f)
        // 矩阵最紧横屏约高 360dp：顶 28 + 底 16，可用 316。
        // D1 满高装得下；D2 压 2dp，行距 11.5，图标 46 不缩。
        val avail = 360f - landscapeDockTopDp(0f) - 16f
        assertEquals(316f, avail, 0.001f)
        assertEquals(312f, landscapeDockPanelHeightDp(DockState.D1, avail), 0.001f)
        assertEquals(316f, landscapeDockPanelHeightDp(DockState.D2, avail), 0.001f)
        assertEquals(11.5f, landscapeDockVerticalGapDp(DockState.D2, 316f), 0.001f)
        // 更矮：间距压到 0 为止，面板高 = 图标总高 + 上下内边距。
        assertEquals(264f, landscapeDockPanelHeightDp(DockState.D1, 200f), 0.001f)
        assertEquals(270f, landscapeDockPanelHeightDp(DockState.D2, 200f), 0.001f)
        assertEquals(0f, landscapeDockVerticalGapDp(DockState.D1, 264f), 0.001f)
        assertEquals(0f, landscapeDockVerticalGapDp(DockState.D2, 270f), 0.001f)
        // 触控：图标节距（图标 + 间距）满高时 D1 72 / D2 58，均 ≥48。
        assertTrue(56f + 16f >= 48f)
        assertTrue(46f + 12f >= 48f)
    }
}
