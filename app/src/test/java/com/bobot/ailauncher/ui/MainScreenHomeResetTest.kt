package com.bobot.ailauncher.ui

import com.bobot.ailauncher.ui.apps.DockState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Home 意图复位决策（homeResetAction，纯函数）的单测：
 * 路由回 home、D3 回记住档——与 MainScreen 里 LaunchedEffect
 * 执行的动作同一份逻辑。
 */
class MainScreenHomeResetTest {

    @Test
    fun `settings route with D3 pops home and returns to remembered D2`() {
        val action = homeResetAction("settings", DockState.D3, DockState.D2)
        assertEquals(true, action.popToHome)
        assertEquals(DockState.D2, action.dockTarget)
    }

    @Test
    fun `settings route with D1 pops home and leaves dock alone`() {
        val action = homeResetAction("settings", DockState.D1, DockState.D1)
        assertEquals(true, action.popToHome)
        assertNull(action.dockTarget)
    }

    @Test
    fun `home route with D3 keeps route and returns to remembered dock`() {
        val action = homeResetAction("home", DockState.D3, DockState.D1)
        assertEquals(false, action.popToHome)
        assertEquals(DockState.D1, action.dockTarget)
    }

    @Test
    fun `home route with D1 is a no-op`() {
        val action = homeResetAction("home", DockState.D1, DockState.D1)
        assertEquals(false, action.popToHome)
        assertNull(action.dockTarget)
    }

    @Test
    fun `null route pops home`() {
        val action = homeResetAction(null, DockState.D2, DockState.D2)
        assertEquals(true, action.popToHome)
        assertNull(action.dockTarget)
    }
}
