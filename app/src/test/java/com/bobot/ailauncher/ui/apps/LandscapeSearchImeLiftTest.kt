package com.bobot.ailauncher.ui.apps

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 横屏浮动键盘兜底抬升（纯函数）：ime=0 用兜底、ime 超兜底用 ime、
 * 停靠键盘不补、非横屏/未搜索为 0。渲染与动画不在 JVM 单测源集，
 * 由分支 CI 编译＋冒烟截图＋真机验收兜底。
 */
class LandscapeSearchImeLiftTest {

    // Bob 真机横屏约 911×411dp，截图键盘顶距屏底约 72.5% 屏高；
    // 目标底距 74%×411=304，扣导航栏约 21＋框自带底距 10，补 273。
    @Test
    fun `floating keyboard ime zero uses fallback lift`() {
        assertEquals(
            273,
            landscapeSearchExtraLiftDp(
                isLandscape = true, searchActive = true,
                imeBottomDp = 0, imeTargetBottomDp = 0,
                navBottomDp = 21, screenHeightDp = 411
            )
        )
    }

    @Test
    fun `floating keyboard without nav inset lifts more`() {
        // 无导航栏 inset 的机型总底距同为 304：补 304-0-10=294。
        assertEquals(
            294,
            landscapeSearchExtraLiftDp(
                isLandscape = true, searchActive = true,
                imeBottomDp = 0, imeTargetBottomDp = 0,
                navBottomDp = 0, screenHeightDp = 411
            )
        )
    }

    @Test
    fun `ime above fallback wins and extra is zero`() {
        // ime 实际值 320 已超兜底目标 304：不补，总抬升即 ime。
        assertEquals(
            0,
            landscapeSearchExtraLiftDp(
                isLandscape = true, searchActive = true,
                imeBottomDp = 320, imeTargetBottomDp = 0,
                navBottomDp = 0, screenHeightDp = 411
            )
        )
    }

    @Test
    fun `docked keyboard reporting inset gets no extra lift`() {
        // 停靠键盘 target=200（动画终值）：imePadding 已抬升，
        // 不双抬、不留空档——动画中途 ime=80 时同样不补。
        assertEquals(
            0,
            landscapeSearchExtraLiftDp(
                isLandscape = true, searchActive = true,
                imeBottomDp = 200, imeTargetBottomDp = 200,
                navBottomDp = 0, screenHeightDp = 411
            )
        )
        assertEquals(
            0,
            landscapeSearchExtraLiftDp(
                isLandscape = true, searchActive = true,
                imeBottomDp = 80, imeTargetBottomDp = 200,
                navBottomDp = 0, screenHeightDp = 411
            )
        )
    }

    @Test
    fun `small reported inset still gets fallback top-up`() {
        // 浮动键盘只报小量 inset（30）：补到兜底目标，不被盖住。
        assertEquals(
            264,
            landscapeSearchExtraLiftDp(
                isLandscape = true, searchActive = true,
                imeBottomDp = 30, imeTargetBottomDp = 30,
                navBottomDp = 0, screenHeightDp = 411
            )
        )
    }

    @Test
    fun `portrait keeps original ime padding behaviour`() {
        assertEquals(
            0,
            landscapeSearchExtraLiftDp(
                isLandscape = false, searchActive = true,
                imeBottomDp = 0, imeTargetBottomDp = 0,
                navBottomDp = 21, screenHeightDp = 411
            )
        )
    }

    @Test
    fun `landscape without search stays at bottom`() {
        // 未搜索/取消/失焦后回 0，回落原位不悬空。
        assertEquals(
            0,
            landscapeSearchExtraLiftDp(
                isLandscape = true, searchActive = false,
                imeBottomDp = 0, imeTargetBottomDp = 0,
                navBottomDp = 21, screenHeightDp = 411
            )
        )
    }

    @Test
    fun `fallback target clamps for tall and short screens`() {
        // 平板横屏高 800：目标封顶 340，补 340-0-10=330，不飞太高。
        assertEquals(
            330,
            landscapeSearchExtraLiftDp(
                isLandscape = true, searchActive = true,
                imeBottomDp = 0, imeTargetBottomDp = 0,
                navBottomDp = 0, screenHeightDp = 800
            )
        )
        // 矮屏高 200：目标保底 160，补 160-0-10=150，不顶出屏外。
        assertEquals(
            150,
            landscapeSearchExtraLiftDp(
                isLandscape = true, searchActive = true,
                imeBottomDp = 0, imeTargetBottomDp = 0,
                navBottomDp = 0, screenHeightDp = 200
            )
        )
    }

    @Test
    fun `negative insets are treated as zero`() {
        assertEquals(
            294,
            landscapeSearchExtraLiftDp(
                isLandscape = true, searchActive = true,
                imeBottomDp = -5, imeTargetBottomDp = 0,
                navBottomDp = -3, screenHeightDp = 411
            )
        )
    }
}
