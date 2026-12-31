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
    fun floatAlwaysShowsWhenEnabledAndGranted() {
        // 常驻（Bob 2026-12-31）：开关开+已授权就永远显示，前台是谁不参与判断
        assertTrue(recentsFloatShouldShow(enabled = true, canDrawOverlays = true))
        // 只有关开关或撤授权才消失
        assertFalse(recentsFloatShouldShow(enabled = false, canDrawOverlays = true))
        assertFalse(recentsFloatShouldShow(enabled = true, canDrawOverlays = false))
        assertFalse(recentsFloatShouldShow(enabled = false, canDrawOverlays = false))
    }

    @Test
    fun gestureClassification() {
        // 点按
        assertEquals(
            RecentsFloatGesture.TAP,
            classifyRecentsFloatGesture(2f, -3f, velocityXDpPerSec = 0f, durationMs = 80)
        )
        // 快甩左/右直切
        assertEquals(
            RecentsFloatGesture.SWITCH_LEFT,
            classifyRecentsFloatGesture(-60f, 5f, velocityXDpPerSec = -900f, durationMs = 120)
        )
        assertEquals(
            RecentsFloatGesture.SWITCH_RIGHT,
            classifyRecentsFloatGesture(60f, 5f, velocityXDpPerSec = 900f, durationMs = 120)
        )
        // 同样位移但速度慢、按住够久：慢拖展开点选，不直切
        assertEquals(
            RecentsFloatGesture.EXPAND,
            classifyRecentsFloatGesture(-60f, 5f, velocityXDpPerSec = -100f, durationMs = 600)
        )
        assertEquals(
            RecentsFloatGesture.EXPAND,
            classifyRecentsFloatGesture(30f, 2f, velocityXDpPerSec = 50f, durationMs = 400)
        )
        // 半截快滑位移不够：不切也不展开
        assertEquals(
            RecentsFloatGesture.NONE,
            classifyRecentsFloatGesture(-30f, 2f, velocityXDpPerSec = -900f, durationMs = 60)
        )
        // 上滑回家（横线覆盖系统手势条，回家由浮窗接管）
        assertEquals(
            RecentsFloatGesture.GO_HOME,
            classifyRecentsFloatGesture(5f, -70f, velocityXDpPerSec = 0f, durationMs = 150)
        )
        // 上滑但横向占优且快：算横甩不算回家
        assertEquals(
            RecentsFloatGesture.SWITCH_LEFT,
            classifyRecentsFloatGesture(-80f, -50f, velocityXDpPerSec = -900f, durationMs = 120)
        )
    }
}
