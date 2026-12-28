package com.bobot.ailauncher.ui.apps

import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.unit.dp
import com.bobot.ailauncher.data.AppInfo
import com.bobot.ailauncher.data.UiPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 横屏图标网格（Bob 2026-11-22 定稿）：
 * 项表构建（纯函数）与锚点下标的单测。渲染层（LazyVerticalGrid /
 * 格子 / 角标）不在 JVM 单测源集里做（无 Robolectric、无 compose
 * ui-test 依赖、无 app/src/androidTest），由分支 CI 的编译＋设计
 * lint 兜底，真机验收看实拍。
 */
class AppCenterLandscapeGridTest {

    private fun app(pkg: String, label: String) = AppInfo(pkg, label, ColorDrawable())

    @Test
    fun `grid has 8 columns`() {
        assertEquals(8, LandscapeGridColumns)
    }

    @Test
    fun `grid icon is 46dp as approved in the hands draft`() {
        assertEquals(46.dp, LandscapeGridIconSize)
    }

    @Test
    fun `apps per row is eight label takes no column`() {
        assertEquals(8, LandscapeGridAppsPerRow)
        assertEquals(LandscapeGridColumns, LandscapeGridAppsPerRow)
    }

    @Test
    fun `search uses five columns initial and flat filter eight`() {
        assertEquals(8, landscapeGridColumnsFor(false))
        assertEquals(5, landscapeGridColumnsFor(true))
        assertEquals(5, LandscapeSearchGridColumns)
    }

    @Test
    fun `trail capacity widens with row width`() {
        // 竖屏 411dp 原口径 9 格；横屏 911dp 铺满约 28 格封顶。
        assertEquals(9, stickyTrailCapacityForWidthDp(411, 52, 56))
        assertEquals(28, stickyTrailCapacityForWidthDp(911, 24, 8))
        assertEquals(28, stickyTrailCapacityForWidthDp(1400, 24, 8))
        assertEquals(9, stickyTrailCapacityForWidthDp(320, 52, 56))
        // 大容量下窗口/可见口径同走容量参数。
        assertEquals(true, stickyTrailSlotVisible(27, 28))
        assertEquals(false, stickyTrailSlotVisible(28, 28))
        assertEquals(27, stickyTrailRenderSlots(28, null, 28).single { it.first == 0 }.second)
        assertEquals(28, stickyTrailRenderSlots(29, null, 28).single { it.first == 0 }.second)
    }

    @Test
    fun `verb chips fill bottom band to search button`() {
        // A 底部留带：911-24-56-48-8=775，9 个签全露不用滑。
        assertEquals(775, landscapeVerbChipsWidthDp(911))
        assertEquals(1264, landscapeVerbChipsWidthDp(1400))
        assertEquals(264, landscapeVerbChipsWidthDp(400))
    }

    @Test
    fun `search input column caps at 408 right side`() {
        assertEquals(408, landscapeSearchInputWidthDp(911))
        assertEquals(408, landscapeSearchInputWidthDp(1400))
        assertEquals(315, landscapeSearchInputWidthDp(700))
    }

    @Test
    fun `build items order is favorites then unread then letters`() {
        val wechat = app("com.tencent.mm", "微信")
        val chatgpt = app("com.openai.chatgpt", "ChatGPT")
        val douyin = app("com.ss.android.ugc.aweme", "抖音")
        val bobot = app("com.bobot.ailauncher", "bobot")
        val bilibili = app("tv.danmaku.bili", "哔哩哔哩")
        val items = buildLandscapeGridItems(
            favApps = listOf(wechat, chatgpt),
            unreadApps = listOf(douyin),
            azGroups = listOf('A' to listOf(douyin, bobot), 'B' to listOf(bilibili)),
            foldApps = emptyList(),
            foldExpanded = false,
            hiddenApps = emptyList(),
            hiddenUnlocked = false
        )
        // 组标整行、应用随后 8 列自然换行，不垫空占位格。
        assertEquals(
            listOf(
                LandscapeGridItem.GroupLabel("收藏"),
                LandscapeGridItem.App(wechat),
                LandscapeGridItem.App(chatgpt),
                LandscapeGridItem.GroupLabel("未读"),
                LandscapeGridItem.App(douyin, isUnread = true),
                LandscapeGridItem.GroupLabel("A"),
                LandscapeGridItem.App(douyin),
                LandscapeGridItem.App(bobot),
                LandscapeGridItem.GroupLabel("B"),
                LandscapeGridItem.App(bilibili)
            ),
            items
        )
    }

    @Test
    fun `unread section has its own header before the unread apps`() {
        val douyin = app("com.ss.android.ugc.aweme", "抖音")
        val items = buildLandscapeGridItems(
            favApps = emptyList(),
            unreadApps = listOf(douyin),
            azGroups = emptyList(),
            foldApps = emptyList(),
            foldExpanded = false,
            hiddenApps = emptyList(),
            hiddenUnlocked = false
        )
        assertEquals(LandscapeGridItem.GroupLabel("未读"), items[0])
        assertEquals(
            LandscapeGridItem.App(douyin, isUnread = true),
            items[1]
        )
    }

    @Test
    fun `group with eight apps fills one row of eight`() {
        val apps = (1..8).map { app("com.example.g$it", "G 应用 $it") }
        val items = buildLandscapeGridItems(
            favApps = emptyList(),
            unreadApps = emptyList(),
            azGroups = listOf('G' to apps),
            foldApps = emptyList(),
            foldExpanded = false,
            hiddenApps = emptyList(),
            hiddenUnlocked = false
        )
        // 标签整行＋8 个应用一排满，无空占位格。
        assertEquals(9, items.size)
        assertEquals(LandscapeGridItem.GroupLabel("G"), items[0])
        (1..8).forEach { i -> assertEquals(LandscapeGridItem.App(apps[i - 1]), items[i]) }
    }

    @Test
    fun `unread app appears in both the unread section and its letter group`() {
        val douyin = app("com.ss.android.ugc.aweme", "抖音")
        val items = buildLandscapeGridItems(
            favApps = emptyList(),
            unreadApps = listOf(douyin),
            azGroups = listOf('A' to listOf(douyin)),
            foldApps = emptyList(),
            foldExpanded = false,
            hiddenApps = emptyList(),
            hiddenUnlocked = false
        )
        // 未读组里一个（isUnread），字母组里一个（普通格）。
        assertEquals(2, items.filterIsInstance<LandscapeGridItem.App>().size)
        assertEquals(1, items.filterIsInstance<LandscapeGridItem.App>().count { it.isUnread })
    }

    @Test
    fun `fold collapsed shows only the header row`() {
        val a = app("com.example.a", "A 应用")
        val b = app("com.example.b", "B 应用")
        val items = buildLandscapeGridItems(
            favApps = emptyList(),
            unreadApps = emptyList(),
            azGroups = emptyList(),
            foldApps = listOf(a, b),
            foldExpanded = false,
            hiddenApps = emptyList(),
            hiddenUnlocked = false
        )
        assertEquals(listOf(LandscapeGridItem.FoldHeader(2, false)), items)
    }

    @Test
    fun `fold expanded shows apps and the footer after the header`() {
        val a = app("com.example.a", "A 应用")
        val b = app("com.example.b", "B 应用")
        val items = buildLandscapeGridItems(
            favApps = emptyList(),
            unreadApps = emptyList(),
            azGroups = listOf('A' to listOf(a)),
            foldApps = listOf(a, b),
            foldExpanded = true,
            hiddenApps = emptyList(),
            hiddenUnlocked = false
        )
        assertEquals(
            listOf(
                LandscapeGridItem.GroupLabel("A"),
                LandscapeGridItem.App(a),
                LandscapeGridItem.FoldHeader(2, true),
                LandscapeGridItem.App(a),
                LandscapeGridItem.App(b),
                LandscapeGridItem.FoldFooter
            ),
            items
        )
    }

    @Test
    fun `hidden locked shows label row and unlock cell`() {
        val h = app("com.example.hidden", "隐藏应用")
        val items = buildLandscapeGridItems(
            favApps = emptyList(),
            unreadApps = emptyList(),
            azGroups = emptyList(),
            foldApps = emptyList(),
            foldExpanded = false,
            hiddenApps = listOf(h),
            hiddenUnlocked = false
        )
        assertEquals(
            listOf(
                LandscapeGridItem.GroupLabel("已隐藏"),
                LandscapeGridItem.UnlockHidden
            ),
            items
        )
    }

    @Test
    fun `hidden unlocked shows label row and apps`() {
        val h = app("com.example.hidden", "隐藏应用")
        val items = buildLandscapeGridItems(
            favApps = emptyList(),
            unreadApps = emptyList(),
            azGroups = emptyList(),
            foldApps = emptyList(),
            foldExpanded = false,
            hiddenApps = listOf(h),
            hiddenUnlocked = true
        )
        assertEquals(
            listOf(
                LandscapeGridItem.GroupLabel("已隐藏"),
                LandscapeGridItem.App(h)
            ),
            items
        )
    }

    @Test
    fun `empty sections are omitted`() {
        val items = buildLandscapeGridItems(
            favApps = emptyList(),
            unreadApps = emptyList(),
            azGroups = emptyList(),
            foldApps = emptyList(),
            foldExpanded = false,
            hiddenApps = emptyList(),
            hiddenUnlocked = false
        )
        assertTrue(items.isEmpty())
    }

    @Test
    fun `anchors point at the section headers and the first unread app`() {
        val wechat = app("com.tencent.mm", "微信")
        val douyin = app("com.ss.android.ugc.aweme", "抖音")
        val bobot = app("com.bobot.ailauncher", "bobot")
        val folded = app("com.example.folded", "不常用应用")
        val hidden = app("com.example.hidden", "隐藏应用")
        val items = buildLandscapeGridItems(
            favApps = listOf(wechat),
            unreadApps = listOf(douyin),
            azGroups = listOf('A' to listOf(douyin, bobot)),
            foldApps = listOf(folded),
            foldExpanded = false,
            hiddenApps = listOf(hidden),
            hiddenUnlocked = false
        )
        // 0:收藏标签 1:微信 2:未读标签 3:抖音(未读) 4:A 标签
        // 5:抖音 6:bobot 7:不常用头 8:隐藏标签 9:解锁格
        val anchors = landscapeGridAnchors(items)
        assertEquals(0, anchors.fav)
        assertEquals(3, anchors.unread)
        assertEquals(2, anchors.unreadHeader)
        assertEquals(mapOf('A' to 4), anchors.letters)
        assertEquals(7, anchors.fold)
        assertEquals(8, anchors.hidden)
    }

    @Test
    fun `floating search cancel restores saved scroll position`() {
        // 浮层发起的取消：回点按前保存的位置（index + offset，瞬时恢复）。
        assertEquals(5 to 120, searchCancelScrollTarget(5 to 120, floatingActive = true, homeTarget = 9))
    }

    @Test
    fun `floating search cancel with no saved position scrolls nowhere`() {
        // 没保存到位置时不滚——网格本来就没动过。
        assertNull(searchCancelScrollTarget(null, floatingActive = true, homeTarget = 9))
    }

    @Test
    fun `top bar search cancel lands on home target at offset zero`() {
        // 顶栏发起的取消：437 口径——未读首项/首字母组头（offset 0）。
        assertEquals(9 to 0, searchCancelScrollTarget(null, floatingActive = false, homeTarget = 9))
    }

    @Test
    fun `top bar search cancel with no home target scrolls nowhere`() {
        assertNull(searchCancelScrollTarget(null, floatingActive = false, homeTarget = null))
    }

    @Test
    fun `collapsed fab row order is search then settings`() {
        // Bob 2026-11-26：收起态悬浮钮对调——搜索在左、齿轮在右（贴 rail）。
        assertEquals(
            listOf(LandscapeFabKind.Search, LandscapeFabKind.Settings),
            landscapeFabOrder
        )
    }

    @Test
    fun `search results top padding clears the floating search row`() {
        // Bob 2026-11-27：浮层搜索打开时结果顶行顶到浮层下方（56dp 浮层
        // + 8dp 间隙），「2 款」计数不再压第一个结果应用；in-flow 顶栏
        // 时顶栏已在网格上方、不加。
        assertEquals(64.dp, searchResultsTopPadding(floatingSearch = true))
        assertEquals(0.dp, searchResultsTopPadding(floatingSearch = false))
    }

    @Test
    fun `anchors are null for absent sections`() {
        val a = app("com.example.a", "A 应用")
        val items = buildLandscapeGridItems(
            favApps = emptyList(),
            unreadApps = emptyList(),
            azGroups = listOf('A' to listOf(a)),
            foldApps = emptyList(),
            foldExpanded = false,
            hiddenApps = emptyList(),
            hiddenUnlocked = false
        )
        val anchors = landscapeGridAnchors(items)
        assertNull(anchors.fav)
        assertNull(anchors.unread)
        assertNull(anchors.unreadHeader)
        assertEquals(mapOf('A' to 0), anchors.letters)
        assertNull(anchors.fold)
        assertNull(anchors.hidden)
    }

    @Test
    fun `landscape sticky sections derive from grid items`() {
        val wechat = app("com.tencent.mm", "微信")
        val douyin = app("com.ss.android.ugc.aweme", "抖音")
        val items = buildLandscapeGridItems(
            favApps = listOf(wechat),
            unreadApps = listOf(douyin),
            azGroups = listOf('A' to listOf(douyin)),
            foldApps = emptyList(),
            foldExpanded = false,
            hiddenApps = emptyList(),
            hiddenUnlocked = false
        )
        val sections = landscapeStickySections(items)
        assertEquals(
            listOf(
                AppCenterStickyBadge.Dock,
                AppCenterStickyBadge.Unread,
                AppCenterStickyBadge.Letter
            ),
            sections.map { it.badge }
        )
        assertEquals(listOf(0, 2, 4), sections.map { it.headerIndex })
        assertEquals(listOf(1, 3, 5), sections.map { it.appStartIndex })
        assertEquals('A', sections[2].letter)
        // 回退到顶：星为待收元素，保留首槽（同竖屏纯函数）。
        val starEntry = AppCenterStickyTrailEntry(sections[0])
        assertTrue(stickyTrailRetainsStarAtTop(0, starEntry))
        assertEquals(listOf(0 to 0), stickyTrailRenderSlots(0, starEntry))
    }

    // ---- 横屏 glide 字母锚点解析（2026-12-03，问题 1）----
    // glide 只记最新目标，LaunchedEffect 等一帧后按此解析的字母瞬时落位
    // （scrollToItem，不用动画）；★/👁/折叠/未读同走瞬时落位。effect 的
    // 合并行为与竖屏 v0.68.93 同构（Compose 运行时，无 JVM 单测源集），
    // 由分支 CI 编译＋代码核对兜底；此处锁死锚点解析（直中／往后／往前／无）。

    @Test
    fun `resolve letter anchor hits the letter directly`() {
        // 直中：F 有应用 → F。
        assertEquals('F', resolveLetterAnchor('F', mapOf('A' to 0, 'F' to 16, 'N' to 40)))
    }

    @Test
    fun `resolve letter anchor searches forward then backward`() {
        // G 无应用 → 往后最近 H；Z 之后无应用 → 往前最近 N。
        val letters = mapOf('A' to 0, 'F' to 16, 'H' to 24, 'N' to 40)
        assertEquals('H', resolveLetterAnchor('G', letters))
        assertEquals('N', resolveLetterAnchor('Z', letters))
    }

    @Test
    fun `resolve letter anchor returns null when no letters exist`() {
        assertNull(resolveLetterAnchor('M', emptyMap()))
    }

    // ---- 主页触发落点解析（2026-12-03，横屏主页触发跟手）----
    // homeTarget effect 只按此解析的锚点瞬时落位（scrollToItem）；effect
    // 本身是 Compose 运行时、无 JVM 单测源集，由分支 CI 编译＋代码核对
    // 兜底；此处锁死映射（LETTER 直中／往后往前兜底／无字母／字母 null、
    // DOCK 有无收藏、HIDDEN 有无隐藏组、target null）。

    @Test
    fun `resolve home target anchor letter hits directly`() {
        // LETTER 直中：F → 16。
        val letters = mapOf('A' to 0, 'F' to 16, 'N' to 40)
        assertEquals(16, resolveHomeTargetAnchor(UiPrefs.HomeRailTarget.LETTER, 'F', letters, 8, 64))
    }

    @Test
    fun `resolve home target anchor letter searches forward then backward`() {
        // G 无应用 → 往后最近 H（24）；Z 之后无应用 → 往前最近 N（40）。
        val letters = mapOf('A' to 0, 'F' to 16, 'H' to 24, 'N' to 40)
        assertEquals(24, resolveHomeTargetAnchor(UiPrefs.HomeRailTarget.LETTER, 'G', letters, 8, 64))
        assertEquals(40, resolveHomeTargetAnchor(UiPrefs.HomeRailTarget.LETTER, 'Z', letters, 8, 64))
    }

    @Test
    fun `resolve home target anchor letter returns null without letters`() {
        // 无字母表 → null；字母为 null → null（不跳转）。
        val letters = mapOf('A' to 0, 'F' to 16, 'N' to 40)
        assertNull(resolveHomeTargetAnchor(UiPrefs.HomeRailTarget.LETTER, 'M', emptyMap(), 8, 64))
        assertNull(resolveHomeTargetAnchor(UiPrefs.HomeRailTarget.LETTER, null, letters, 8, 64))
    }

    @Test
    fun `resolve home target anchor dock goes to favorites or top`() {
        // DOCK：有收藏 → 收藏组头 8；无收藏 → 0（与竖屏 scrollToItem(0) 同款）。
        val letters = mapOf('A' to 0, 'F' to 16, 'N' to 40)
        assertEquals(8, resolveHomeTargetAnchor(UiPrefs.HomeRailTarget.DOCK, null, letters, 8, 64))
        assertEquals(0, resolveHomeTargetAnchor(UiPrefs.HomeRailTarget.DOCK, null, letters, null, 64))
    }

    @Test
    fun `resolve home target anchor hidden goes to hidden or null`() {
        // HIDDEN：有隐藏组 → 64；无隐藏组 → null（不跳转）。
        val letters = mapOf('A' to 0, 'F' to 16, 'N' to 40)
        assertEquals(64, resolveHomeTargetAnchor(UiPrefs.HomeRailTarget.HIDDEN, null, letters, 8, 64))
        assertNull(resolveHomeTargetAnchor(UiPrefs.HomeRailTarget.HIDDEN, null, letters, 8, null))
    }

    @Test
    fun `resolve home target anchor null target returns null`() {
        // target 为 null → null（不跳转）。
        val letters = mapOf('A' to 0, 'F' to 16, 'N' to 40)
        assertNull(resolveHomeTargetAnchor(null, 'F', letters, 8, 64))
    }
}
