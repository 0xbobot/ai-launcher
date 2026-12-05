package com.bobot.ailauncher.ui.apps

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * rail 尺寸自适应模式 + 图标几何不变量（Bob 2026-12-05）。
 *
 * 模式按尺寸判、不按横竖屏：全字母槽高 ≥ 段落完整高度
 * （20dp×字号倍率）用全字母，装不下切凝缩段锚点。几何数字取
 * 599 收据实测：竖屏可用高约 449dp、横屏约 391dp。
 */
class RailDisplayModeTest {

    @Test
    fun `slot exactly paragraph height is full`() {
        // 边界：槽高恰等于段落高 → 全字母（≥ 判全）
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(availableHeightDp = 400f, itemCount = 20, fontScale = 1f)
        )
        // 字号 1.3：段落 26dp，520/20 = 26 恰等 → 全字母
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(availableHeightDp = 520f, itemCount = 20, fontScale = 1.3f)
        )
    }

    @Test
    fun `slot slightly below paragraph height is condensed`() {
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(availableHeightDp = 399f, itemCount = 20, fontScale = 1f)
        )
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(availableHeightDp = 519f, itemCount = 20, fontScale = 1.3f)
        )
    }

    @Test
    fun `portrait and landscape measured heights at full and typical counts`() {
        // 竖屏可用约 449dp：34 项槽高 13.2dp、24 项 18.7dp，
        // 字号 1.0（需 20dp）与 1.3（需 26dp）都装不下 → 凝缩
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(449f, itemCount = 34, fontScale = 1f)
        )
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(449f, itemCount = 24, fontScale = 1f)
        )
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(449f, itemCount = 24, fontScale = 1.3f)
        )
        // 竖屏项目少时全字母：22 项槽高 20.4dp ≥ 20 → 全；
        // 字号 1.3 需 26dp，17 项槽高 26.4dp → 全，18 项 24.9dp → 凝缩
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(449f, itemCount = 22, fontScale = 1f)
        )
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(449f, itemCount = 17, fontScale = 1.3f)
        )
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(449f, itemCount = 18, fontScale = 1.3f)
        )
        // 横屏可用约 391dp：34 项 11.5dp、24 项 16.3dp → 凝缩；
        // 19 项 20.6dp 字号 1.0 → 全
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(391f, itemCount = 34, fontScale = 1f)
        )
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(391f, itemCount = 24, fontScale = 1.3f)
        )
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(391f, itemCount = 19, fontScale = 1f)
        )
    }

    @Test
    fun `more items or larger font scale flips full to condensed`() {
        // 同一可用高度：项目变多或字号变大，模式只从全字母切凝缩
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(449f, itemCount = 20, fontScale = 1f)
        )
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(449f, itemCount = 20, fontScale = 1.3f)
        )
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(449f, itemCount = 30, fontScale = 1f)
        )
    }

    @Test
    fun `full mode slots are one per item with single letter labels`() {
        val items = buildRailItems(
            hasDock = true,
            letters = listOf('A', 'B', 'W', '#'),
            hasHidden = true,
            hasUnread = true,
        )
        val slots = railDisplaySlots(items, RailDisplayMode.FULL)
        assertEquals(items.size, slots.size)
        val labels = slots.filterIsInstance<RailDisplaySlot.Segment>()
            .map { it.label }
        assertEquals(listOf("A", "B", "W", "#"), labels)
        // 每槽只含一个项目下标，触摸逐字母直达
        slots.filterIsInstance<RailDisplaySlot.Segment>().forEach {
            assertEquals(1, it.letterIndices.size)
        }
    }

    @Test
    fun `wave sigma keeps absolute width across slot heights`() {
        // 凝缩槽约 32dp → sigma 约 1.6 槽（599 现状）
        assertEquals(1.62f, railWaveSigmaSlots(32f), 0.05f)
        // 全字母槽 20dp → sigma 约 2.6 槽，绝对宽度同为约 51.8dp
        assertEquals(2.59f, railWaveSigmaSlots(20f), 0.05f)
        // 极端槽高夹紧
        assertEquals(4.5f, railWaveSigmaSlots(8f), 0.001f)
        assertEquals(1.2f, railWaveSigmaSlots(80f), 0.001f)
    }
}

/**
 * rail 图标几何不变量（Bob 2026-12-05：未读信封变形太高）。
 * 图标恒定正方形画布、槽内居中，槽高变化不拉伸；信封外框
 * 宽高比回到自然比例约 1.42。
 */
class RailGlyphGeometryTest {

    @Test
    fun `rail icons are fixed square sizes independent of slot height`() {
        assertEquals(14.dp, RAIL_ICON_SIZE)
        assertEquals(32.dp, RAIL_BUBBLE_ICON_SIZE)
    }

    @Test
    fun `envelope aspect ratio is natural envelope proportion`() {
        val aspect = ENVELOPE_WIDTH_FRACTION / ENVELOPE_HEIGHT_FRACTION
        assertTrue("envelope aspect $aspect", aspect in 1.35f..1.5f)
        // 纵向居中：上下留白相等
        val bottom = ENVELOPE_TOP_FRACTION + ENVELOPE_HEIGHT_FRACTION
        assertEquals(ENVELOPE_TOP_FRACTION, 1f - bottom, 0.001f)
        // 封口收口点在外框内
        assertTrue(ENVELOPE_FLAP_APEX_FRACTION in ENVELOPE_TOP_FRACTION..bottom)
    }
}
