package com.bobot.ailauncher.data

import com.bobot.ailauncher.ui.smartcard.SMART_CARD_CAROUSEL_INTERVAL_MS
import com.bobot.ailauncher.ui.smartcard.SMART_CARD_CAROUSEL_MANUAL_PAUSE_MS
import com.bobot.ailauncher.ui.smartcard.SMART_CARD_CROSSFADE_MS
import com.bobot.ailauncher.ui.smartcard.SMART_CARD_CROSSFADE_REDUCED_MS
import com.bobot.ailauncher.ui.smartcard.SMART_CARD_DRAG_RELEASE_FRACTION
import com.bobot.ailauncher.ui.smartcard.SMART_CARD_FLING_VELOCITY_DP_PER_SEC
import com.bobot.ailauncher.ui.smartcard.carouselClampIndex
import com.bobot.ailauncher.ui.smartcard.SMART_CARD_PAGER_GAP_DP
import com.bobot.ailauncher.ui.smartcard.carouselDotTapDir
import com.bobot.ailauncher.ui.smartcard.carouselAxisLock
import com.bobot.ailauncher.ui.smartcard.carouselDotLerp
import com.bobot.ailauncher.ui.smartcard.carouselEnterTranslationPx
import com.bobot.ailauncher.ui.smartcard.carouselNextIndex
import com.bobot.ailauncher.ui.smartcard.carouselReleaseDecision
import com.bobot.ailauncher.ui.smartcard.carouselShouldAutoRotate
import com.bobot.ailauncher.ui.smartcard.carouselPagerTransforms
import com.bobot.ailauncher.ui.smartcard.carouselRubberInverse
import com.bobot.ailauncher.ui.smartcard.carouselRubberOffset
import com.bobot.ailauncher.ui.smartcard.carouselWaitMs
import com.bobot.ailauncher.ui.smartcard.crossfadeDurationMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 单卡槽位自动轮播纯函数单测（第三十二批 Hero 轮播立、第三十三批
 * Bob 2026-11-14 22:44 定单卡槽位自动轮播、无划走重做）。
 *
 * 锁死的是轮播下标／自动轮换／等待时长／切卡滑动时长四组纯函数：
 * - carouselNextIndex：自动轮换下一张，首尾相接循环；
 * - carouselShouldAutoRotate／carouselClampIndex：≥2 张才轮换、摘卡后下标钳制；
 * - carouselWaitMs：正常一档间隔，点圆点后等到恢复时刻；
 * - crossfadeDurationMs：切卡滑动时长选档（正常 300ms、减动效 120ms；
 *   第四十批起 Crossfade 已撤，现为滑动时长，函数名与常量名沿用）。
 * 划走判定（shouldSkipCard／resolveSwipeRelease）、飞出时长
 * （flyOutDurationMs）、拖动揭示（swipeRevealProgress）已随第三十三批
 * 一并删掉（SmartCardSwipeTest 整个文件已删）。
 * 自动轮换计时（LaunchedEffect＋delay）、点圆点跳卡的接线、切卡滑动
 * 本身是 Compose 运行时，JVM 测不到，靠代码走查＋Bob 真机验（自动轮换
 * 5 秒、圆点点按跳卡、「我知道了」摘卡进下一张、1 张不轮、0 张清空、
 * 切卡滑动不闪）。第四十批：Crossfade 已撤——点圆点／自动轮换也不再
 * 直接改下标触发淡入淡出，一律走 startSlideSwitch 一张接一张滑动；
 * 点圆点方向（carouselDotTapDir）是纯函数，单测锁死。
 * 第三十八批：跟手拖动的松手判定（carouselReleaseDecision）与位移夹子
 * （carouselDragOffsetClamp）是纯函数，单测锁死；手势接线
 * （pointerInput＋VelocityTracker→jumpTo）与点按／竖翻
 * 的互不抢占是 Compose 运行时，JVM 测不到，靠代码走查＋Bob 真机验
 * （拖动跟手、松手换卡／回弹、滑完暂停 8 秒、按钮照常可点、长文竖翻照常）。
 * 第三十九批：松手判定距离线由 1/3 放宽到 1/4 卡宽；滑出／滑入位移
 * （carouselSlideOutOffset／carouselSlideInOffset）与滑出透明度
 * （carouselSlideOutAlpha）是纯函数，单测锁死。
 */
class SmartCardCarouselTest {

    // ---------- 下一张／上一张：首尾相接循环 ----------

    @Test
    fun nextIndex_forward_advances() {
        assertEquals(1, carouselNextIndex(0, 3, +1))
        assertEquals(2, carouselNextIndex(1, 3, +1))
    }

    @Test
    fun nextIndex_forward_wrapsFromLastToFirst() {
        assertEquals(0, carouselNextIndex(2, 3, +1))
    }

    @Test
    fun nextIndex_backward_goesToPrevious() {
        assertEquals(0, carouselNextIndex(1, 3, -1))
        assertEquals(2, carouselNextIndex(0, 3, -1))
    }

    @Test
    fun nextIndex_backward_wrapsFromFirstToLast() {
        assertEquals(2, carouselNextIndex(0, 3, -1))
    }

    @Test
    fun nextIndex_twoCards_toggles() {
        assertEquals(1, carouselNextIndex(0, 2, +1))
        assertEquals(0, carouselNextIndex(1, 2, +1))
        assertEquals(1, carouselNextIndex(0, 2, -1))
        assertEquals(0, carouselNextIndex(1, 2, -1))
    }

    @Test
    fun nextIndex_singleCard_staysAtZero() {
        // 只有 1 张时没有下一张可切，下标恒为 0（不轮换、无圆点）。
        assertEquals(0, carouselNextIndex(0, 1, +1))
        assertEquals(0, carouselNextIndex(0, 1, -1))
    }

    @Test
    fun nextIndex_empty_staysAtZero() {
        assertEquals(0, carouselNextIndex(0, 0, +1))
        assertEquals(0, carouselNextIndex(0, 0, -1))
    }

    // ---------- 第四十批：点圆点跳卡的滑动方向（carouselDotTapDir） ----------

    @Test
    fun dotTapDir_twoCards_alwaysForward() {
        // 2 张时点的那张一定是循环下一张（+1，左滑入）。
        assertEquals(+1, carouselDotTapDir(0, 1, 2))
        assertEquals(+1, carouselDotTapDir(1, 0, 2))
    }

    @Test
    fun dotTapDir_nextCard_forward() {
        // 3 张：点循环下一张就 +1（左滑入）。
        assertEquals(+1, carouselDotTapDir(0, 1, 3))
        assertEquals(+1, carouselDotTapDir(2, 0, 3))
    }

    @Test
    fun dotTapDir_previousCard_backward() {
        // 3 张：点循环上一张就 −1（右滑入）。
        assertEquals(-1, carouselDotTapDir(1, 0, 3))
        assertEquals(-1, carouselDotTapDir(0, 2, 3))
    }

    @Test
    fun dotTapDir_nonAdjacent_takesShortestRingDirection() {
        // 4 张：第 0 张点第 2 张——顺时针两步、逆时针两步一样远，
        // 按规则取 −1（不是循环下一张就 −1）；第 0 张点第 3 张是
        // 循环上一张，−1。
        assertEquals(-1, carouselDotTapDir(0, 2, 4))
        assertEquals(-1, carouselDotTapDir(0, 3, 4))
        assertEquals(+1, carouselDotTapDir(0, 1, 4))
    }

    @Test
    fun dotTapDir_singleCard_returnsZero() {
        // 只有 0／1 张时没有下一张可切，返回 0（调用方不调）。
        assertEquals(0, carouselDotTapDir(0, 0, 1))
        assertEquals(0, carouselDotTapDir(0, 0, 0))
    }

    // ---------- 自动轮换：≥2 张才轮 ----------

    @Test
    fun shouldAutoRotate_twoOrMore_true() {
        assertTrue(carouselShouldAutoRotate(2))
        assertTrue(carouselShouldAutoRotate(3))
        assertTrue(carouselShouldAutoRotate(10))
    }

    @Test
    fun shouldAutoRotate_zeroOrOne_false() {
        assertFalse(carouselShouldAutoRotate(0))
        assertFalse(carouselShouldAutoRotate(1))
    }

    // ---------- 下标钳制：摘卡后列表缩短 ----------

    @Test
    fun clampIndex_inRange_unchanged() {
        assertEquals(0, carouselClampIndex(0, 3))
        assertEquals(2, carouselClampIndex(2, 3))
    }

    @Test
    fun clampIndex_outOfRange_clampsToLast() {
        // 3 张、下标 2 的顶卡被摘掉，列表剩 2 张，下标 2 越界钳回 1（末尾）。
        assertEquals(1, carouselClampIndex(2, 2))
        assertEquals(0, carouselClampIndex(5, 1))
    }

    @Test
    fun clampIndex_empty_isZero() {
        assertEquals(0, carouselClampIndex(0, 0))
        assertEquals(0, carouselClampIndex(3, 0))
    }

    // ---------- 等待时长：正常一档，点圆点后等到恢复时刻 ----------

    @Test
    fun waitMs_noManualPause_isInterval() {
        // 没点过圆点（resumeAt 已过），等一档间隔 5 秒。
        assertEquals(
            SMART_CARD_CAROUSEL_INTERVAL_MS,
            carouselWaitMs(SMART_CARD_CAROUSEL_INTERVAL_MS, 0L, 10_000L)
        )
    }

    @Test
    fun waitMs_manualPausePending_waitsUntilResume() {
        // 点圆点后 2 秒（恢复时刻在 6 秒后），等 6 秒（不是 5 秒一档、也不是满 8 秒）。
        assertEquals(
            6_000L,
            carouselWaitMs(
                SMART_CARD_CAROUSEL_INTERVAL_MS,
                10_000L + SMART_CARD_CAROUSEL_MANUAL_PAUSE_MS,
                10_000L + 2_000L
            )
        )
    }

    @Test
    fun waitMs_manualPauseAlmostOver_isInterval() {
        // 点圆点后 7 秒（恢复时刻在 1 秒后），等一档间隔 5 秒（不等 1 秒连转）。
        assertEquals(
            SMART_CARD_CAROUSEL_INTERVAL_MS,
            carouselWaitMs(
                SMART_CARD_CAROUSEL_INTERVAL_MS,
                10_000L + SMART_CARD_CAROUSEL_MANUAL_PAUSE_MS,
                10_000L + 7_000L
            )
        )
    }

    // ---------- 第三十三批：摘卡后下标——摘掉当前卡进下一张 ----------

    @Test
    fun clampIndex_afterDismissTop_staysOnNextCard() {
        // 3 张、当前下标 1 的卡被「我知道了」摘掉，剩 2 张，下标 1 不动——
        // 顶上自然是下一张（摘卡后自动进到下一张），不是钳回末尾。
        assertEquals(1, carouselClampIndex(1, 2))
        assertEquals(0, carouselClampIndex(0, 2))
    }

    // ---------- 第三十三批：切卡滑动时长选档（crossfadeDurationMs） ----------
    // 单卡槽位切卡只用淡入淡出：正常 300ms 看得见切换、不拖沓；
    // 减动效 120ms 缩短但不硬切。第四十批：Crossfade 已撤，现为一张接一张
    // 的滑动时长；函数名与常量名沿用。

    @Test
    fun crossfadeDuration_normal_is300ms() {
        assertEquals(SMART_CARD_CROSSFADE_MS, crossfadeDurationMs(false))
        assertEquals(300, SMART_CARD_CROSSFADE_MS)
    }

    @Test
    fun crossfadeDuration_reducedMotion_is120ms() {
        assertEquals(SMART_CARD_CROSSFADE_REDUCED_MS, crossfadeDurationMs(true))
        assertEquals(120, SMART_CARD_CROSSFADE_REDUCED_MS)
    }

    @Test
    fun crossfadeDuration_reduced_isShorterButNotZero() {
        // 减动效缩短、但不直接硬切：时长必须大于 0 且小于正常档。
        val reduced = crossfadeDurationMs(true)
        assertTrue(reduced > 0)
        assertTrue(reduced < crossfadeDurationMs(false))
    }

    // ---------- 滑动批：投影判定＋橡皮筋＋角度锁定＋贴身分页变换 ----------
    // Bob 2026-12-10 录屏报滑动太死板＋有概率划不动；609 叠卡揭示
    // 2026-12-12 真机判「切换效果还是很差」（两张半透明卡重叠透字），
    // 改贴身分页：进卡在顶卡旁侧并排、中间 12dp 卡缝、永不重叠
    // （scale 0.96→1、alpha 0.55→1），拖动橡皮筋代替半卡死夹，松手
    // 投影落点判定（可反悔）＋spring 继承速度，仲裁单点角度锁定。
    // 卡宽取 300f（投影线 0.22＝66f、橡皮筋拐点 180f、上限 255f）、
    // 速度线取 350f；贴身分页几何卡宽 300f、卡缝 36f（12dp×3）。

    @Test
    fun releaseDecision_slowDragPastProjectionLine_switches() {
        assertEquals(+1, carouselReleaseDecision(-70f, 300f, 0f, 350f))
        assertEquals(-1, carouselReleaseDecision(70f, 300f, 0f, 350f))
        assertEquals(0, carouselReleaseDecision(-60f, 300f, 0f, 350f))
        assertEquals(0, carouselReleaseDecision(0f, 300f, 0f, 350f))
    }

    @Test
    fun releaseDecision_fastFlingShortDistance_switches() {
        // 快甩短距离：投影 -10 + (-600×0.12) = -82，过线切。
        assertEquals(+1, carouselReleaseDecision(-10f, 300f, -600f, 350f))
        assertEquals(-1, carouselReleaseDecision(10f, 300f, 600f, 350f))
    }

    @Test
    fun releaseDecision_velocityFallback_whenProjectionShort() {
        // 投影没过线但速度过兜底线且方向不冲突：切。
        assertEquals(+1, carouselReleaseDecision(0f, 300f, -400f, 350f))
        assertEquals(-1, carouselReleaseDecision(0f, 300f, 400f, 350f))
        assertEquals(0, carouselReleaseDecision(0f, 300f, -300f, 350f))
    }

    @Test
    fun releaseDecision_longDragReverseFling_canRegret() {
        // 长拖后反向甩：投影拉回线内回弹（旧距离优先做不到）。
        assertEquals(0, carouselReleaseDecision(-150f, 300f, 900f, 350f))
        assertEquals(0, carouselReleaseDecision(150f, 300f, -900f, 350f))
        // 反向甩够猛：投影过对侧线，反切。
        assertEquals(-1, carouselReleaseDecision(-150f, 300f, 2000f, 350f))
        assertEquals(+1, carouselReleaseDecision(150f, 300f, -2000f, 350f))
    }

    @Test
    fun releaseDecision_zeroWidth_isSpringBack() {
        assertEquals(0, carouselReleaseDecision(-150f, 0f, 0f, 350f))
    }

    @Test
    fun rubberOffset_withinKnee_isOneToOne() {
        assertEquals(100f, carouselRubberOffset(100f, 300f), 0.001f)
        assertEquals(-180f, carouselRubberOffset(-180f, 300f), 0.001f)
    }

    @Test
    fun rubberOffset_beyondKnee_dampedAndCapped() {
        // 拐点 180 外斜率 0.35：240 → 180+60×0.35＝201；上限 255。
        assertEquals(201f, carouselRubberOffset(240f, 300f), 0.001f)
        assertEquals(-201f, carouselRubberOffset(-240f, 300f), 0.001f)
        assertEquals(255f, carouselRubberOffset(1000f, 300f), 0.001f)
        assertEquals(0f, carouselRubberOffset(100f, 0f), 0.001f)
    }

    @Test
    fun rubberInverse_roundTrips() {
        for (raw in listOf(-300f, -240f, -100f, 0f, 100f, 240f, 300f)) {
            val offset = carouselRubberOffset(raw, 300f)
            assertEquals(raw, carouselRubberInverse(offset, 300f), 0.01f)
        }
        assertEquals(0f, carouselRubberInverse(100f, 0f), 0.001f)
    }

    @Test
    fun axisLock_belowStart_undecided() {
        assertEquals(0, carouselAxisLock(5f, 1f, 10f, 24f))
        assertEquals(0, carouselAxisLock(9f, 9f, 10f, 24f))
    }

    @Test
    fun axisLock_dominantAxis_locks() {
        // 横向主导（斜向起手也锁横向，修划不动）；竖向主导放行竖滚。
        assertEquals(1, carouselAxisLock(-20f, 10f, 10f, 24f))
        assertEquals(1, carouselAxisLock(15f, -12f, 10f, 24f))
        assertEquals(-1, carouselAxisLock(10f, -20f, 10f, 24f))
        assertEquals(-1, carouselAxisLock(-12f, 15f, 10f, 24f))
    }

    @Test
    fun axisLock_diagonal_forcedAtForceDistance() {
        // 45° 未决到强制距离按主导轴锁定；等量取横向。
        assertEquals(0, carouselAxisLock(15f, 15f, 10f, 24f))
        assertEquals(1, carouselAxisLock(24f, 24f, 10f, 24f))
        assertEquals(-1, carouselAxisLock(24f, 25f, 10f, 24f))
    }

    @Test
    fun pagerTransforms_endpoints() {
        val start = carouselPagerTransforms(0f)
        assertEquals(1f, start.topScale, 0.001f)
        assertEquals(1f, start.topAlpha, 0.001f)
        assertEquals(0.96f, start.enterScale, 0.001f)
        assertEquals(0.55f, start.enterAlpha, 0.001f)
        val end = carouselPagerTransforms(1f)
        assertEquals(0.98f, end.topScale, 0.001f)
        assertEquals(0.6f, end.topAlpha, 0.001f)
        assertEquals(1f, end.enterScale, 0.001f)
        assertEquals(1f, end.enterAlpha, 0.001f)
    }

    @Test
    fun pagerTransforms_midProgress() {
        val mid = carouselPagerTransforms(0.6f)
        assertEquals(0.8f, mid.topAlpha, 0.001f)
        assertEquals(0.984f, mid.enterScale, 0.001f)
        assertEquals(0.82f, mid.enterAlpha, 0.001f)
        // 进度钳制。
        assertEquals(1f, carouselPagerTransforms(2f).enterAlpha, 0.001f)
        assertEquals(0.55f, carouselPagerTransforms(-1f).enterAlpha, 0.001f)
    }

    @Test
    fun dotLerp_interpolatesWithProgress() {
        assertEquals(1f, carouselDotLerp(0f).first, 0.001f)
        assertEquals(0f, carouselDotLerp(0f).second, 0.001f)
        assertEquals(0.5f, carouselDotLerp(0.5f).first, 0.001f)
        assertEquals(0.5f, carouselDotLerp(0.5f).second, 0.001f)
        assertEquals(0f, carouselDotLerp(1f).first, 0.001f)
        assertEquals(1f, carouselDotLerp(1f).second, 0.001f)
    }

    @Test
    fun enterTranslation_besideTopCard() {
        // 进卡在顶卡旁侧：位移＝顶卡位移 ±（卡宽＋卡缝），落位归零。
        assertEquals(236f, carouselEnterTranslationPx(-100f, 300f, 36f), 0.001f)
        assertEquals(-236f, carouselEnterTranslationPx(100f, 300f, 36f), 0.001f)
        assertEquals(0f, carouselEnterTranslationPx(-336f, 300f, 36f), 0.001f)
        assertEquals(0f, carouselEnterTranslationPx(336f, 300f, 36f), 0.001f)
    }

    @Test
    fun pagerGeometry_neverOverlaps() {
        // 核心验收：任意进度两卡不重叠、视觉边距 ≥ 卡缝（缩放绕中心
        // 收缩只会让边距更大）。609 叠卡透字从几何上不存在。p=0 位移
        // 为零、进卡不画，从 p>0 起算。
        val w = 300f
        val gap = 36f
        val travel = w + gap
        for (i in 1..20) {
            val p = i / 20f
            val t = carouselPagerTransforms(p)
            // 左滑：顶卡右缘 vs 进卡左缘。
            val offsetL = -p * travel
            val topRight = offsetL + w / 2f + t.topScale * w / 2f
            val enterLeft = carouselEnterTranslationPx(offsetL, w, gap) +
                w / 2f - t.enterScale * w / 2f
            assertTrue("p=$p 左滑边距", enterLeft >= topRight + gap - 0.001f)
            // 右滑镜像：进卡右缘 vs 顶卡左缘。
            val offsetR = p * travel
            val topLeft = offsetR + w / 2f - t.topScale * w / 2f
            val enterRight = carouselEnterTranslationPx(offsetR, w, gap) +
                w / 2f + t.enterScale * w / 2f
            assertTrue("p=$p 右滑边距", enterRight <= topLeft - gap + 0.001f)
        }
    }

    @Test
    fun dragConstants_matchDesign() {
        // 投影线 0.22 行程、速度兜底线 350dp/s、贴身分页卡缝 12dp。
        assertEquals(0.22f, SMART_CARD_DRAG_RELEASE_FRACTION, 0.001f)
        assertEquals(350, SMART_CARD_FLING_VELOCITY_DP_PER_SEC)
        assertEquals(12, SMART_CARD_PAGER_GAP_DP)
    }

}
