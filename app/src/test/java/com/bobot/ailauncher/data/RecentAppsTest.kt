package com.bobot.ailauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentAppsTest {

    private val own = "com.bobot.ailauncher"

    @Test
    fun trackerKeepsLastTwoForegroundApps() {
        val t = RecentAppsTracker(own)
        assertTrue(t.onForeground("com.tencent.mm", trackable = true))
        assertEquals("com.tencent.mm", t.current)
        assertNull(t.previous)
        assertTrue(t.onForeground("com.ss.android.lark", trackable = true))
        assertEquals("com.ss.android.lark", t.current)
        assertEquals("com.tencent.mm", t.previous)
        // 切回上一个：两者互换，再左滑能切回来（Alt-Tab 式来回）
        assertTrue(t.onForeground("com.tencent.mm", trackable = true))
        assertEquals("com.tencent.mm", t.current)
        assertEquals("com.ss.android.lark", t.previous)
    }

    @Test
    fun trackerIgnoresOwnAndUntrackableButRemembersForeground() {
        val t = RecentAppsTracker(own)
        t.onForeground("com.tencent.mm", trackable = true)
        // 回桌面：不进账（上一个不被自己挤掉），但 lastForeground 更新供浮窗隐藏
        assertFalse(t.onForeground(own, trackable = false))
        assertEquals("com.tencent.mm", t.current)
        assertEquals(own, t.lastForeground)
        // 输入法/系统界面同理
        assertFalse(t.onForeground("com.example.ime", trackable = false))
        assertEquals("com.tencent.mm", t.current)
        // 同一应用重复事件不算变化
        assertFalse(t.onForeground("com.tencent.mm", trackable = true))
    }

    @Test
    fun trackablePackageFilters() {
        val ime = setOf("com.example.ime")
        assertTrue(isTrackablePackage("com.tencent.mm", own, ime, hasLaunchIntent = true))
        assertFalse(isTrackablePackage(own, own, ime, hasLaunchIntent = true))
        assertFalse(isTrackablePackage("com.android.systemui", own, ime, hasLaunchIntent = true))
        assertFalse(isTrackablePackage("android", own, ime, hasLaunchIntent = true))
        assertFalse(isTrackablePackage("com.example.ime", own, ime, hasLaunchIntent = true))
        assertFalse(isTrackablePackage("com.example.nolaunch", own, ime, hasLaunchIntent = false))
        assertFalse(isTrackablePackage("", own, ime, hasLaunchIntent = true))
    }

    @Test
    fun gestureClassification() {
        assertEquals(RecentsFloatGesture.TAP, classifyRecentsFloatGesture(2f, -3f))
        assertEquals(
            RecentsFloatGesture.SWITCH_PREVIOUS,
            classifyRecentsFloatGesture(-60f, 10f)
        )
        // 半截左滑松手取消，不切也不唤起
        assertEquals(RecentsFloatGesture.NONE, classifyRecentsFloatGesture(-30f, 2f))
        // 右滑最小版无动作
        assertEquals(RecentsFloatGesture.NONE, classifyRecentsFloatGesture(60f, 0f))
        assertEquals(
            RecentsFloatGesture.DRAG_VERTICAL,
            classifyRecentsFloatGesture(4f, 80f)
        )
        // 左滑但纵向占优：算拖动不算切
        assertEquals(
            RecentsFloatGesture.DRAG_VERTICAL,
            classifyRecentsFloatGesture(-50f, 90f)
        )
    }
}
