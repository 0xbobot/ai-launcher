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
    fun gestureClassificationV3() {
        // 没上滑够触发距离（含点按）：取消，什么都不发生
        assertEquals(
            RecentsFloatGesture.NONE,
            classifyRecentsGesture(2f, -3f, velocityYDpPerSec = 0f)
        )
        assertEquals(
            RecentsFloatGesture.NONE,
            classifyRecentsGesture(-60f, -20f, velocityYDpPerSec = -900f)
        )
        // 斜滑直切：上滑偏左/偏右松手切那侧，快慢都切
        assertEquals(
            RecentsFloatGesture.SWITCH_LEFT,
            classifyRecentsGesture(-60f, -70f, velocityYDpPerSec = -900f)
        )
        assertEquals(
            RecentsFloatGesture.SWITCH_RIGHT,
            classifyRecentsGesture(60f, -70f, velocityYDpPerSec = -100f)
        )
        // 正上快甩回桌面
        assertEquals(
            RecentsFloatGesture.GO_HOME,
            classifyRecentsGesture(5f, -90f, velocityYDpPerSec = -1200f)
        )
        // 上滑停住松手（速度慢）：展开点选，不回家
        assertEquals(
            RecentsFloatGesture.EXPAND,
            classifyRecentsGesture(5f, -70f, velocityYDpPerSec = -100f)
        )
        // 上滑偏一点但没到斜滑阈值、停住：展开（高亮选没选由服务层定）
        assertEquals(
            RecentsFloatGesture.EXPAND,
            classifyRecentsGesture(-30f, -70f, velocityYDpPerSec = -100f)
        )
        // 快甩但偏太多：算斜滑选应用，不算回家
        assertEquals(
            RecentsFloatGesture.SWITCH_LEFT,
            classifyRecentsGesture(-80f, -90f, velocityYDpPerSec = -1200f)
        )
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
