package com.bobot.ailauncher.ui.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 程序坞分页纯逻辑单测（Bob 2026-12-16 拍板：把手变指示器，
 * 左滑翻到 AI 应用页）：页数/容量/AI 续页、空 AI 不分页、
 * 松手落页、边缘阻力、指示器段状态。
 */
class DockPagingTest {

    // ---------- 容量与页数 ----------

    @Test
    fun `capacity - D1 four D2 ten`() {
        assertEquals(4, dockPageCapacity(isD2 = false))
        assertEquals(10, dockPageCapacity(isD2 = true))
    }

    @Test
    fun `pageCount - no AI apps means no paging`() {
        assertEquals(1, dockPageCount(aiCount = 0, capacity = 4))
        assertEquals(1, dockPageCount(aiCount = 0, capacity = 10))
    }

    @Test
    fun `pageCount - AI apps fill and continue pages`() {
        // D1 每页 4：1..4 个一页，5 个续第二页，12 个三页
        assertEquals(2, dockPageCount(aiCount = 1, capacity = 4))
        assertEquals(2, dockPageCount(aiCount = 4, capacity = 4))
        assertEquals(3, dockPageCount(aiCount = 5, capacity = 4))
        assertEquals(4, dockPageCount(aiCount = 12, capacity = 4))
        // D2 每页 10：10 个一页，11 个续页，24 个三页
        assertEquals(2, dockPageCount(aiCount = 10, capacity = 10))
        assertEquals(3, dockPageCount(aiCount = 11, capacity = 10))
        assertEquals(4, dockPageCount(aiCount = 24, capacity = 10))
    }

    @Test
    fun `aiPageRange - slices per page and smart page empty`() {
        assertTrue(dockAiPageRange(page = 0, aiCount = 12, capacity = 4).isEmpty())
        assertEquals(0..3, dockAiPageRange(page = 1, aiCount = 12, capacity = 4))
        assertEquals(4..7, dockAiPageRange(page = 2, aiCount = 12, capacity = 4))
        assertEquals(8..11, dockAiPageRange(page = 3, aiCount = 12, capacity = 4))
        // 末页不满
        assertEquals(8..9, dockAiPageRange(page = 3, aiCount = 10, capacity = 4))
        // 越界页为空
        assertTrue(dockAiPageRange(page = 4, aiCount = 10, capacity = 4).isEmpty())
        assertTrue(dockAiPageRange(page = 1, aiCount = 0, capacity = 4).isEmpty())
    }

    @Test
    fun `pageClamp - tier change or removal falls back to last page`() {
        // D1 在第 3 页（12 个 AI），升 D2 只剩 2 页 → 落回末页
        assertEquals(1, dockPageClamp(page = 3, pageCount = 2))
        assertEquals(0, dockPageClamp(page = 2, pageCount = 1))
        assertEquals(0, dockPageClamp(page = -1, pageCount = 3))
        assertEquals(2, dockPageClamp(page = 2, pageCount = 3))
    }

    // ---------- 松手落页 ----------

    @Test
    fun `pageTarget - slow drag past sixth width turns page`() {
        val w = 400f
        // 左滑过 1/6（约 67）→ 下一页；右滑过 1/6 → 上一页
        assertEquals(1, dockPageTarget(0, dragX = -68f, velocityX = 0f, w, pageCount = 3))
        assertEquals(0, dockPageTarget(1, dragX = 68f, velocityX = 0f, w, pageCount = 3))
        // 不够 1/6 回当前页
        assertEquals(0, dockPageTarget(0, dragX = -60f, velocityX = 0f, w, pageCount = 3))
        assertEquals(1, dockPageTarget(1, dragX = 40f, velocityX = 0f, w, pageCount = 3))
        // 固定上限取小者：页宽大时 48dp 上限先到（此处传 50px）
        assertEquals(
            1,
            dockPageTarget(0, dragX = -51f, velocityX = 0f, 900f, 3, maxDragThresholdPx = 50f)
        )
        assertEquals(
            0,
            dockPageTarget(0, dragX = -49f, velocityX = 0f, 900f, 3, maxDragThresholdPx = 50f)
        )
    }

    @Test
    fun `pageTarget - light fling turns page regardless of displacement`() {
        val w = 400f
        // 400px/s 门槛：轻扫即翻，不够门槛回当前页
        assertEquals(1, dockPageTarget(0, dragX = -10f, velocityX = -450f, w, pageCount = 3))
        assertEquals(0, dockPageTarget(1, dragX = 10f, velocityX = 450f, w, pageCount = 3))
        assertEquals(0, dockPageTarget(0, dragX = -10f, velocityX = -350f, w, pageCount = 3))
    }

    @Test
    fun `axisLock - horizontal claims earlier than vertical`() {
        // 横向过 8 且不弱于纵向 → 横向（斜滑不被换档吃掉）
        assertEquals(2, dockAxisLock(absX = 9f, absY = 9f, 8f, 12f))
        assertEquals(2, dockAxisLock(absX = 20f, absY = 15f, 8f, 12f))
        // 纵向须过 12 且占优 → 纵向；纵向占优但未过门槛未定
        assertEquals(1, dockAxisLock(absX = 5f, absY = 13f, 8f, 12f))
        assertEquals(0, dockAxisLock(absX = 5f, absY = 11f, 8f, 12f))
        // 小位移未定（点按/长按不误伤）
        assertEquals(0, dockAxisLock(absX = 7f, absY = 7f, 8f, 12f))
    }

    @Test
    fun `pageTarget - clamps at first and last page`() {
        val w = 400f
        assertEquals(0, dockPageTarget(0, dragX = 300f, velocityX = 2000f, w, pageCount = 3))
        assertEquals(2, dockPageTarget(2, dragX = -300f, velocityX = -2000f, w, pageCount = 3))
        assertEquals(0, dockPageTarget(0, dragX = -300f, velocityX = -2000f, w, pageCount = 1))
    }

    // ---------- 边缘阻力 ----------

    @Test
    fun `resistedOffset - inside range follows finger exactly`() {
        assertEquals(-200f, dockPagerResistedOffset(-200f, 400f, pageCount = 3), 0.001f)
        assertEquals(-800f, dockPagerResistedOffset(-800f, 400f, pageCount = 3), 0.001f)
        assertEquals(0f, dockPagerResistedOffset(0f, 400f, pageCount = 3), 0.001f)
    }

    @Test
    fun `resistedOffset - beyond edges only follows 35 percent`() {
        // 首页右拖 100 → 只走 35
        assertEquals(35f, dockPagerResistedOffset(100f, 400f, pageCount = 3), 0.001f)
        // 末页（-800）再左拖 100 → -835
        assertEquals(-835f, dockPagerResistedOffset(-900f, 400f, pageCount = 3), 0.001f)
        // 单页不分页：任何横拖都只走阻力
        assertEquals(-35f, dockPagerResistedOffset(-100f, 400f, pageCount = 1), 0.001f)
    }

    // ---------- 指示器 ----------

    @Test
    fun `indicatorSegments - smart dark AI gold current long`() {
        val segs = dockIndicatorSegments(pageCount = 3, currentPage = 0)
        assertEquals(3, segs.size)
        assertFalse(segs[0].isAi)
        assertTrue(segs[0].isCurrent)
        assertTrue(segs[1].isAi)
        assertFalse(segs[1].isCurrent)
        assertTrue(segs[2].isAi)

        val onAi = dockIndicatorSegments(pageCount = 3, currentPage = 2)
        assertFalse(onAi[0].isCurrent)
        assertTrue(onAi[2].isAi)
        assertTrue(onAi[2].isCurrent)
    }

    @Test
    fun `indicatorSegments - single page and clamp`() {
        val segs = dockIndicatorSegments(pageCount = 1, currentPage = 0)
        assertEquals(1, segs.size)
        assertFalse(segs[0].isAi)
        assertTrue(segs[0].isCurrent)
        // 当前页越界钳回末段
        assertTrue(dockIndicatorSegments(pageCount = 2, currentPage = 5)[1].isCurrent)
    }

    @Test
    fun `displayPage - switches past half way while dragging`() {
        val w = 400f
        assertEquals(0, dockDisplayPage(offsetPx = 0f, w, pageCount = 3))
        assertEquals(0, dockDisplayPage(offsetPx = -199f, w, pageCount = 3))
        assertEquals(1, dockDisplayPage(offsetPx = -201f, w, pageCount = 3))
        assertEquals(2, dockDisplayPage(offsetPx = -800f, w, pageCount = 3))
        // 边缘阻力位移不越界
        assertEquals(0, dockDisplayPage(offsetPx = 60f, w, pageCount = 3))
        assertEquals(2, dockDisplayPage(offsetPx = -900f, w, pageCount = 3))
    }

    @Test
    fun `aiProgress - zero on smart page full on AI page interpolated`() {
        val w = 400f
        assertEquals(0f, dockAiProgress(offsetPx = 0f, w), 0.001f)
        assertEquals(0.5f, dockAiProgress(offsetPx = -200f, w), 0.001f)
        assertEquals(1f, dockAiProgress(offsetPx = -400f, w), 0.001f)
        assertEquals(1f, dockAiProgress(offsetPx = -800f, w), 0.001f)
        assertEquals(0f, dockAiProgress(offsetPx = 50f, w), 0.001f)
        assertEquals(0f, dockAiProgress(offsetPx = -200f, pageWidthPx = 0f), 0.001f)
    }

    // ---------- 页偏移与内容区定高（619 真机 bug 修复） ----------

    @Test
    fun `pageContentOffset - current page at zero neighbours a page away`() {
        val w = 400f
        // 智能页当前：AI 页在 +页宽（玻璃 clip 外），翻过去后 AI 页归零可见
        assertEquals(0f, dockPageContentOffsetPx(0, currentPage = 0, w, 0f), 0.001f)
        assertEquals(w, dockPageContentOffsetPx(1, currentPage = 0, w, 0f), 0.001f)
        assertEquals(0f, dockPageContentOffsetPx(1, currentPage = 1, w, 0f), 0.001f)
        assertEquals(-w, dockPageContentOffsetPx(0, currentPage = 1, w, 0f), 0.001f)
        // 续页同理：第三页当前时归零
        assertEquals(0f, dockPageContentOffsetPx(2, currentPage = 2, w, 0f), 0.001f)
        // 跟手位移叠加到每一页
        assertEquals(-120f, dockPageContentOffsetPx(0, currentPage = 0, w, -120f), 0.001f)
        assertEquals(280f, dockPageContentOffsetPx(1, currentPage = 0, w, -120f), 0.001f)
    }

    @Test
    fun `pagerContentHeight - full icon rows never squashed`() {
        // D1：56 图标 + 上下内边距 32；D2：46×2 + 行距 8 + 上下内边距 32
        assertEquals(88f, dockPagerContentHeightDp(isD2 = false), 0.001f)
        assertEquals(132f, dockPagerContentHeightDp(isD2 = true), 0.001f)
        // 与档位定高对账：把手块 20 + 内容区 + 内容底内边距 12
        // + 玻璃底边距 16 不超过档位高 136/184（D2 留 4dp 余量）
        assertEquals(136f, 20f + dockPagerContentHeightDp(false) + 12f + 16f, 0.001f)
        assertEquals(180f, 20f + dockPagerContentHeightDp(true) + 12f + 16f, 0.001f)
    }

    // ---------- AI 页均衡分行（只均衡居中、图标不放大） ----------

    @Test
    fun `balancedRows - portrait D2 five cols full table`() {
        // n≤5 单行；6 起两行均分，消灭 5+1 孤悬（Bob 真机截图）
        val expected = mapOf(
            1 to listOf(1),
            2 to listOf(2),
            3 to listOf(3),
            4 to listOf(4),
            5 to listOf(5),
            6 to listOf(3, 3),
            7 to listOf(4, 3),
            8 to listOf(4, 4),
            9 to listOf(5, 4),
            10 to listOf(5, 5),
        )
        expected.forEach { (n, rows) ->
            assertEquals("n=$n", rows, dockBalancedRowSizes(n, maxCols = 5))
        }
    }

    @Test
    fun `balancedRows - landscape D2 two cols full table`() {
        // 行数 ceil(n/2)，整组垂直居中由渲染层保证
        val expected = mapOf(
            1 to listOf(1),
            2 to listOf(2),
            3 to listOf(2, 1),
            4 to listOf(2, 2),
            5 to listOf(2, 2, 1),
            6 to listOf(2, 2, 2),
            7 to listOf(2, 2, 2, 1),
            8 to listOf(2, 2, 2, 2),
            9 to listOf(2, 2, 2, 2, 1),
            10 to listOf(2, 2, 2, 2, 2),
        )
        expected.forEach { (n, rows) ->
            assertEquals("n=$n", rows, dockBalancedRowSizes(n, maxCols = 2))
        }
    }

    @Test
    fun `balancedRows - D1 single row or column and edge cases`() {
        // 竖屏 D1 每页至多 4 单行；横屏 D1 单列
        assertEquals(listOf(3), dockBalancedRowSizes(3, maxCols = 4))
        assertEquals(listOf(4), dockBalancedRowSizes(4, maxCols = 4))
        assertEquals(listOf(1, 1, 1), dockBalancedRowSizes(3, maxCols = 1))
        // 空页/异常列数不崩
        assertEquals(emptyList<Int>(), dockBalancedRowSizes(0, maxCols = 5))
        assertEquals(listOf(6), dockBalancedRowSizes(6, maxCols = 0))
        // 每行个数之和恒等于 n、行间差至多 1
        for (n in 1..10) {
            val rows = dockBalancedRowSizes(n, maxCols = 5)
            assertEquals(n, rows.sum())
            assertTrue(rows.max() - rows.min() <= 1)
        }
    }

    // ---------- 程序坞上下对称（Bob 2026-12-16：上面像加高了，不要加高） ----------

    @Test
    fun `symmetry - portrait icon group margins equal both tiers`() {
        // 图标组距玻璃顶/底同为 32dp，差 ≤1dp；两档同一口径
        val (top, bottom) = dockPortraitIconGroupMarginsDp()
        assertEquals(32f, top, 0.001f)
        assertEquals(32f, bottom, 0.001f)
        assertTrue(kotlin.math.abs(top - bottom) <= 1f)
        // 把手带定高锁死：AI 标识行高不许再撑高布局
        assertEquals(16f, DOCK_HANDLE_BAND_HEIGHT_DP, 0.001f)
        assertEquals(
            DOCK_HANDLE_BAND_HEIGHT_DP, DOCK_CONTENT_BOTTOM_PAD_DP, 0.001f
        )
    }

    @Test
    fun `symmetry - glass height within tier height, no growth`() {
        // 玻璃高 + 玻璃外底边距 16 不超过档位定高（D1 136 / D2 184）
        assertEquals(120f, dockGlassHeightDp(isD2 = false), 0.001f)
        assertEquals(164f, dockGlassHeightDp(isD2 = true), 0.001f)
        assertTrue(dockGlassHeightDp(isD2 = false) + 16f <= 136f)
        assertTrue(dockGlassHeightDp(isD2 = true) + 16f <= 184f)
        // 图标组高 + 上下边距 = 玻璃高（D1 行 56 / D2 网格 100）
        val (top, bottom) = dockPortraitIconGroupMarginsDp()
        assertEquals(dockGlassHeightDp(isD2 = false), top + 56f + bottom, 0.001f)
        assertEquals(dockGlassHeightDp(isD2 = true), top + 100f + bottom, 0.001f)
    }

    @Test
    fun `symmetry - landscape vertical padding equal top and bottom`() {
        // 横屏竖列上下内边距同为 20dp，指示器叠在上边距里不占高；
        // 满列内容 + 上下边距 = 面板高（D1 312 / D2 318）
        val pad = DOCK_LANDSCAPE_VERTICAL_PAD_DP
        assertEquals(20f, pad, 0.001f)
        assertEquals(312f, pad + (4 * 56f + 3 * 16f) + pad, 0.001f)
        assertEquals(318f, pad + (5 * 46f + 4 * 12f) + pad, 0.001f)
    }

    // ---------- 长按菜单唯一目标（Bob 2026-12-16：双菜单叠出） ----------

    @Test
    fun `popupTarget - only the exact page and tier occurrence expands`() {
        // 豆包同时在智能页（0）与 AI 页（1）：在 AI 页 D2 长按，
        // 只有 AI 页 D2 那个实例展开，智能页同包名实例不展开
        val target = DockPopupTarget("com.larus.nova", pageIndex = 1, isD2 = true)
        assertTrue(dockPopupMatches(target, pageIndex = 1, isD2 = true))
        assertFalse(dockPopupMatches(target, pageIndex = 0, isD2 = true))
        // 续页同理不串
        assertFalse(dockPopupMatches(target, pageIndex = 2, isD2 = true))
        // 档位过渡期旧档内容（D1）同页也不展开
        assertFalse(dockPopupMatches(target, pageIndex = 1, isD2 = false))
        // 无目标（翻页/换档已清）处处不展开
        assertFalse(dockPopupMatches(null, pageIndex = 1, isD2 = true))
        // 智能页 D1 长按：只有智能页 D1 展开
        val smart = DockPopupTarget("com.larus.nova", pageIndex = 0, isD2 = false)
        assertTrue(dockPopupMatches(smart, pageIndex = 0, isD2 = false))
        assertFalse(dockPopupMatches(smart, pageIndex = 1, isD2 = false))
        assertFalse(dockPopupMatches(smart, pageIndex = 0, isD2 = true))
    }

    // ---------- 灯泡页 tab 来源与红点消费（Bob 2026-12-17） ----------

    @Test
    fun `bulbSheet - initial tab follows entry source`() {
        assertEquals(
            BulbSheetTab.COMMON,
            bulbSheetInitialTab(BulbSheetSource.INSIGHT, aiTabVisible = true)
        )
        assertEquals(
            BulbSheetTab.AI,
            bulbSheetInitialTab(BulbSheetSource.AI_PAGE, aiTabVisible = true)
        )
        // AI tab 不存在时一律停常用应用
        assertEquals(
            BulbSheetTab.COMMON,
            bulbSheetInitialTab(BulbSheetSource.AI_PAGE, aiTabVisible = false)
        )
        assertEquals(
            BulbSheetTab.COMMON,
            bulbSheetInitialTab(BulbSheetSource.INSIGHT, aiTabVisible = false)
        )
    }

    @Test
    fun `bulbSheet - insight consumed only when common tab seen`() {
        // 只看 AI 说明不消费
        assertFalse(bulbSheetShouldConsumeInsight(BulbSheetTab.AI, insightUnread = true))
        // 切到常用应用才消费
        assertTrue(bulbSheetShouldConsumeInsight(BulbSheetTab.COMMON, insightUnread = true))
        // 无未读不重复消费
        assertFalse(bulbSheetShouldConsumeInsight(BulbSheetTab.COMMON, insightUnread = false))
        assertFalse(bulbSheetShouldConsumeInsight(BulbSheetTab.AI, insightUnread = false))
    }

    @Test
    fun `bulbSheet - red dot on common segment until consumed`() {
        assertTrue(bulbSheetInsightDotVisible(BulbSheetTab.AI, insightUnread = true))
        assertFalse(bulbSheetInsightDotVisible(BulbSheetTab.COMMON, insightUnread = true))
        assertFalse(bulbSheetInsightDotVisible(BulbSheetTab.AI, insightUnread = false))
    }

    @Test
    fun `menu bulb - lit only when marked`() {
        assertTrue(aiMarkBulbLit(inAiPage = true))
        assertFalse(aiMarkBulbLit(inAiPage = false))
    }
}
