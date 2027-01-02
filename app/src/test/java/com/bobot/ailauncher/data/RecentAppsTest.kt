package com.bobot.ailauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentAppsTest {

    private val own = "com.bobot.ailauncher"
    private val wechat = "com.tencent.mm"
    private val feishu = "com.ss.android.lark"
    private val douyin = "com.ss.android.ugc.aweme"

    @Test
    fun trackerKeepsMruListWithLeftAndRight() {
        val t = RecentAppsTracker(own)
        assertTrue(t.onForeground(wechat, trackable = true))
        assertEquals(wechat, t.current)
        assertNull(t.previous)
        assertNull(t.third)
        assertTrue(t.onForeground(feishu, trackable = true))
        assertEquals(feishu, t.current)
        assertEquals(wechat, t.previous)
        assertNull(t.third)
        assertTrue(t.onForeground(douyin, trackable = true))
        // 当前抖音，左段飞书（上一个），右段微信（上上个）
        assertEquals(douyin, t.current)
        assertEquals(feishu, t.previous)
        assertEquals(wechat, t.third)
        assertEquals(listOf(douyin, feishu, wechat), t.recentApps)
    }

    @Test
    fun switchingToSideAppKeepsThirdOnOtherSide() {
        val t = RecentAppsTracker(own)
        t.onForeground(wechat, trackable = true)
        t.onForeground(feishu, trackable = true)
        t.onForeground(douyin, trackable = true)
        // 左甩切到左段飞书：刚离开的抖音变左段，微信仍在右段
        assertTrue(t.onForeground(feishu, trackable = true))
        assertEquals(feishu, t.current)
        assertEquals(douyin, t.previous)
        assertEquals(wechat, t.third)
        // 右甩切到右段微信：飞书变左段，抖音仍在右段，三应用一甩互达
        assertTrue(t.onForeground(wechat, trackable = true))
        assertEquals(wechat, t.current)
        assertEquals(feishu, t.previous)
        assertEquals(douyin, t.third)
    }

    @Test
    fun trackerIgnoresOwnAndUntrackableButRemembersForeground() {
        val t = RecentAppsTracker(own)
        t.onForeground(wechat, trackable = true)
        // 回桌面：不进账（上一个不被自己挤掉），lastForeground 只记排位参考
        assertFalse(t.onForeground(own, trackable = false))
        assertEquals(wechat, t.current)
        assertEquals(own, t.lastForeground)
        // 输入法/系统界面同理
        assertFalse(t.onForeground("com.example.ime", trackable = false))
        assertEquals(wechat, t.current)
        // 同一应用重复事件不算变化
        assertFalse(t.onForeground(wechat, trackable = true))
    }

    @Test
    fun trackerCapsRecentList() {
        val t = RecentAppsTracker(own)
        for (i in 1..12) {
            t.onForeground("com.example.app$i", trackable = true)
        }
        assertEquals(RecentAppsTracker.MAX_RECENT, t.recentApps.size)
        assertEquals("com.example.app12", t.current)
    }

    @Test
    fun trackablePackageFilters() {
        val ime = setOf("com.example.ime")
        assertTrue(isTrackablePackage(wechat, own, ime, hasLaunchIntent = true))
        assertFalse(isTrackablePackage(own, own, ime, hasLaunchIntent = true))
        assertFalse(isTrackablePackage("com.android.systemui", own, ime, hasLaunchIntent = true))
        assertFalse(isTrackablePackage("android", own, ime, hasLaunchIntent = true))
        assertFalse(isTrackablePackage("com.example.ime", own, ime, hasLaunchIntent = true))
        assertFalse(isTrackablePackage("com.example.nolaunch", own, ime, hasLaunchIntent = false))
        assertFalse(isTrackablePackage("", own, ime, hasLaunchIntent = true))
    }

    @Test
    fun replayUsageEventsWithWatermarkKeepsOptimisticSwitch() {
        val t = RecentAppsTracker(own)
        // 首次回放：微信→飞书→抖音，当前抖音、左飞书、右微信
        var wm = replayRecentForegroundEvents(
            t,
            listOf(
                RecentForegroundEvent(wechat, 1000),
                RecentForegroundEvent(feishu, 2000),
                RecentForegroundEvent(douyin, 3000),
            ),
            watermarkMillis = 0,
        ) { true }
        assertEquals(3000L, wm)
        assertEquals(douyin, t.current)
        assertEquals(feishu, t.previous)
        assertEquals(wechat, t.third)
        // 手势斜滑左切飞书：乐观记账立刻变当前
        t.onForeground(feishu, trackable = true)
        assertEquals(feishu, t.current)
        // UsageEvents 滞后：旧事件重查一遍，水位挡住不冲排位
        wm = replayRecentForegroundEvents(
            t,
            listOf(
                RecentForegroundEvent(douyin, 3000),
                RecentForegroundEvent(feishu, 3500),
            ),
            watermarkMillis = wm,
        ) { true }
        assertEquals(3500L, wm)
        assertEquals(feishu, t.current)
        assertEquals(douyin, t.previous)
        // 用户手动切回微信：新事件把微信顶到队头
        wm = replayRecentForegroundEvents(
            t, listOf(RecentForegroundEvent(wechat, 4000)), watermarkMillis = wm
        ) { true }
        assertEquals(wechat, t.current)
        assertEquals(feishu, t.previous)
        // 不可记账包（自己/系统界面）不进账，但水位照常推进
        wm = replayRecentForegroundEvents(
            t, listOf(RecentForegroundEvent(own, 5000)), watermarkMillis = wm
        ) { it != own }
        assertEquals(5000L, wm)
        assertEquals(wechat, t.current)
    }

    @Test
    fun gestureBandStaysWhenEnabledAndGranted() {
        // 触发带隐形常驻（v3）：开关开+已授权就在，前台是谁不参与判断
        assertTrue(recentsFloatShouldShow(enabled = true, canDrawOverlays = true))
        // 只有关开关或撤授权才撤掉
        assertFalse(recentsFloatShouldShow(enabled = false, canDrawOverlays = true))
        assertFalse(recentsFloatShouldShow(enabled = true, canDrawOverlays = false))
        assertFalse(recentsFloatShouldShow(enabled = false, canDrawOverlays = false))
    }

    @Test
    fun gestureClassification() {
        // 只认底部上滑触发（Bob 2027-01-02）：上移过阈值且纵向占主导才升起
        assertEquals(RecentsFloatGesture.RISE, classifyRecentsGesture(2f, -90f))
        assertEquals(RecentsFloatGesture.RISE, classifyRecentsGesture(0f, -36f))
        assertEquals(RecentsFloatGesture.RISE, classifyRecentsGesture(-20f, -60f))
        // 横滑入口去掉：纯横滑/横向占主导不触发
        assertEquals(RecentsFloatGesture.NONE, classifyRecentsGesture(-60f, -10f))
        assertEquals(RecentsFloatGesture.NONE, classifyRecentsGesture(60f, 5f))
        assertEquals(RecentsFloatGesture.NONE, classifyRecentsGesture(-60f, -40f))
        // 点按/静止长按/没滑够/下滑：不触发，不抢空格键等底部功能
        assertEquals(RecentsFloatGesture.NONE, classifyRecentsGesture(0f, 0f))
        assertEquals(RecentsFloatGesture.NONE, classifyRecentsGesture(2f, -3f))
        assertEquals(RecentsFloatGesture.NONE, classifyRecentsGesture(0f, -35f))
        assertEquals(RecentsFloatGesture.NONE, classifyRecentsGesture(0f, 60f))
    }

    @Test
    fun bandYieldsToKeyboardAndStaticHoldNeverTriggers() {
        // 键盘升起：触发带整带透传；键盘收起才恢复上滑触发
        assertFalse(recentsBandTouchable(imeVisible = true))
        assertTrue(recentsBandTouchable(imeVisible = false))
        // 静止长按不触发；上滑升起后停住才转点选，且只转一次
        assertFalse(recentsHoldShouldSelect(risen = false, alreadySelect = false))
        assertTrue(recentsHoldShouldSelect(risen = true, alreadySelect = false))
        assertFalse(recentsHoldShouldSelect(risen = true, alreadySelect = true))
        // 触发带极薄贴底边：不压空格键/应用底栏
        assertTrue(RECENTS_BAND_HEIGHT_DP <= 10f)
    }

    @Test
    fun panelOrderIsOneRowCurrentCenteredEarlierOutward() {
        // 一套面板（Bob 2026-12-31 合并 3/6）：横滑和按住点选同一排，
        // 当前居中、上一个紧挨左、上上个紧挨右、更早的继续往外
        val cur = "cur"; val a = "a"; val b = "b"
        val c = "c"; val d = "d"; val e = "e"; val f = "f"
        assertEquals(emptyList<String>(), recentsPanelOrder(emptyList()))
        assertEquals(listOf(cur), recentsPanelOrder(listOf(cur)))
        assertEquals(listOf(a, cur), recentsPanelOrder(listOf(cur, a)))
        assertEquals(listOf(a, cur, b), recentsPanelOrder(listOf(cur, a, b)))
        assertEquals(listOf(c, a, cur, b), recentsPanelOrder(listOf(cur, a, b, c)))
        assertEquals(listOf(c, a, cur, b, d), recentsPanelOrder(listOf(cur, a, b, c, d)))
        assertEquals(
            listOf(e, c, a, cur, b, d),
            recentsPanelOrder(listOf(cur, a, b, c, d, e))
        )
        // 超过上限只露最近 6 个，第 7 个不进面板
        assertEquals(
            listOf(e, c, a, cur, b, d),
            recentsPanelOrder(listOf(cur, a, b, c, d, e, f))
        )
        // 当前始终在正中附近：3 个时正中，6 个时左 3 右 2
        assertEquals(1, recentsPanelOrder(listOf(cur, a, b)).indexOf(cur))
        assertEquals(3, recentsPanelOrder(listOf(cur, a, b, c, d, e)).indexOf(cur))
    }

    @Test
    fun stalePanelForcesCollapse() {
        // 704 bug：触摸流丢失面板没收起，看门狗按打开时长强制收
        assertFalse(recentsPanelStale(0L, 100_000L, 4_000L))
        assertFalse(recentsPanelStale(10_000L, 13_999L, 4_000L))
        assertTrue(recentsPanelStale(10_000L, 14_000L, 4_000L))
        assertTrue(recentsPanelStale(10_000L, 60_000L, 4_000L))
    }
}
