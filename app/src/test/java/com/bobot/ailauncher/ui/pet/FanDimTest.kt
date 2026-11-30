package com.bobot.ailauncher.ui.pet

import com.bobot.ailauncher.ui.theme.PetMotion
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 扇形淡化（Bob 2026-11-14 10:43）：扇形唤起时桌面所有元素淡化，智能卡片
 * 与杂志 hero 与 Dock 同口径——同信号 blindActive（Selecting || Editing）、
 * 同目标透明度 0.3、同 180ms tween（MainScreen.kt v0.68.32 Dock 实现）。
 * 锁的是目标值与动画口径，不测 Compose 动画本身。
 *
 * D3 瞬时藏显（2026-11-30，Bob）：应用中心打开时 hero 与智能卡片瞬时全藏
 * （alpha 0，不淡），只剩壁纸在半透明抽屉下面；D3 关闭时瞬时回到扇形
 * 淡化值。583 的 180ms 淡和抽屉滑动不同步，真机报闪；瞬时只剩抽屉
 * 一个滑动，没有重叠。hide 优先——D3 打开时即使扇形也在唤起，hero 也
 * 必须全藏、不是 0.3。
 */
class FanDimTest {

    @Test
    fun `fan open dims to Dock value 0_3`() {
        assertEquals(0.3f, fanDimTargetAlpha(true), 0f)
    }

    @Test
    fun `fan closed restores to 1`() {
        assertEquals(1f, fanDimTargetAlpha(false), 0f)
    }

    @Test
    fun `animation spec is the Dock handoff duration 180ms`() {
        assertEquals(180, PetMotion.FadeHandoff)
    }

    @Test
    fun `d3 open hides hero and cards instantly to 0`() {
        // 瞬时藏显：hide 时立刻 0，不经过动画；blind 真/假都 0，hide 优先。
        assertEquals(0f, heroCardsAlpha(true, 1f), 0f)
        assertEquals(0f, heroCardsAlpha(true, 0.3f), 0f)
    }

    @Test
    fun `d3 closed returns instantly to fan dim value`() {
        // 关闭时立刻回到扇形淡化值（0.3/1）；本函数只做瞬时判断，不做动画，
        // 扇形淡化本身仍是 180ms tween（见 fanDimAlpha）。
        assertEquals(0.3f, heroCardsAlpha(false, 0.3f), 0f)
        assertEquals(1f, heroCardsAlpha(false, 1f), 0f)
    }
}
