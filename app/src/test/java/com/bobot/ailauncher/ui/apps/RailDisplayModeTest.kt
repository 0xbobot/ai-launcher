package com.bobot.ailauncher.ui.apps

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * rail 尺寸自适应模式 + 图标几何不变量（Bob 2026-12-05）。
 *
 * 模式按尺寸判、不按横竖屏：全字母槽高 ≥ 字形所需高度
 * （RAIL_GLYPH_NEEDED_SP 17.4sp×字号倍率，spike 实测段落盒高
 * 16.38dp@14sp + 约 1dp 余量）用全字母，装不下切凝缩段锚点。
 * 可用高度取 Bob 设备代码推算：竖屏约 589dp（577–601 区间中值，
 * 旧 449dp 为 731dp 高代表机数字、已纠正）、横屏约 391dp。
 */
class RailDisplayModeTest {

    @Test
    fun `slot exactly glyph needed height is full`() {
        // 边界：槽高恰等于所需高度 → 全字母（≥ 判全）。
        // itemCount=1 时槽高＝可用高，与函数内 neededDp 同式计算，
        // 浮点恰等，锁死 ≥ 语义。
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(
                availableHeightDp = RAIL_GLYPH_NEEDED_SP * 1f,
                itemCount = 1,
                fontScale = 1f,
            )
        )
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(
                availableHeightDp = RAIL_GLYPH_NEEDED_SP * 1.3f,
                itemCount = 1,
                fontScale = 1.3f,
            )
        )
    }

    @Test
    fun `slot slightly below glyph needed height is condensed`() {
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(
                availableHeightDp = RAIL_GLYPH_NEEDED_SP * 1f - 0.01f,
                itemCount = 1,
                fontScale = 1f,
            )
        )
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(
                availableHeightDp = RAIL_GLYPH_NEEDED_SP * 1.3f - 0.01f,
                itemCount = 1,
                fontScale = 1.3f,
            )
        )
    }

    @Test
    fun `portrait typical counts full landscape condensed`() {
        // 竖屏可用约 589dp、字号 1.0（门槛 17.4dp）：22–32 项槽高
        // 26.8/24.5/22.7/21.0/19.6/18.4dp 全为全字母（项目数上限
        // 32，满配也稳落全字母）；34 项槽高 17.3dp 凝缩（实际到不了）
        for (count in listOf(22, 24, 26, 28, 30, 32)) {
            assertEquals(
                "竖屏 $count 项字号 1.0 应全字母",
                RailDisplayMode.FULL,
                railDisplayMode(589f, itemCount = count, fontScale = 1f)
            )
        }
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(589f, itemCount = 34, fontScale = 1f)
        )
        // 竖屏字号 1.3（门槛 22.62dp）：26 项槽高 22.7dp 全字母，
        // 28/30/32 项凝缩（字号调大自动切凝缩不裁）
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(589f, itemCount = 26, fontScale = 1.3f)
        )
        for (count in listOf(28, 30, 32)) {
            assertEquals(
                "竖屏 $count 项字号 1.3 应凝缩",
                RailDisplayMode.CONDENSED,
                railDisplayMode(589f, itemCount = count, fontScale = 1.3f)
            )
        }
        // 横屏可用约 391dp、字号 1.0：22 项槽高 17.8dp 全字母，
        // 24 项 16.3dp、30 项 13.0dp 凝缩（典型项目数横屏凝缩）
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(391f, itemCount = 22, fontScale = 1f)
        )
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(391f, itemCount = 24, fontScale = 1f)
        )
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(391f, itemCount = 30, fontScale = 1f)
        )
        // 横屏字号 1.3：22 项槽高 17.8dp < 22.62 → 凝缩
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(391f, itemCount = 22, fontScale = 1.3f)
        )
    }

    @Test
    fun `more items or larger font scale flips full to condensed`() {
        // 同一可用高度：项目变多或字号变大，模式只从全字母切凝缩
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(589f, itemCount = 28, fontScale = 1f)
        )
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(589f, itemCount = 28, fontScale = 1.3f)
        )
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(391f, itemCount = 28, fontScale = 1f)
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
        assertEquals(('A'..'Z').map { it.toString() } + "#", labels)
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
