package com.bobot.ailauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 智能来源单测（第七批，设计稿 §2；第十三批重写：卡片跟着权限走，
 * 开关不再是一道关——接上＝权限给了，等级计数只认权限）。
 * 设置页旧来源卡已收掉（#52，Bob 2026-12-14 定：来源状态与入口只在
 * 隐私中心一处，电话拨号器并进通知行文案），这里只剩顺序、说明与
 * 等级计数（引导卡与智能等级还在用）。
 * 纯函数、JVM 可跑。
 */
class ConnectorSwitchTest {

    private fun state(
        key: String,
        granted: Boolean,
        lastUsedLabel: String = "今天用过"
    ) = ConnectorState(
        key = key, name = key, desc = "", granted = granted,
        lastUsedLabel = lastUsedLabel
    )

    // 开关显示 = 权限给了没给（第十三批：开关不再是一道关）

    @Test
    fun switchShowsGranted() {
        // 开关的显示值就是 state.granted：权限给了开关开，没给开关关；
        // 没有第二个“启用”标志能把它再关掉——双重关已删。
        assertTrue(state(UiPrefs.CONNECTOR_MESSAGE, granted = true).granted)
        assertFalse(state(UiPrefs.CONNECTOR_CALENDAR, granted = false).granted)
    }

    // 智能源顺序：消息 > 通知 > 日历 > 电话拨号器
    // （第十四批：联系人已取消，不在顺序里）

    @Test
    fun sourceOrder_bySmartContribution() {
        assertEquals(
            listOf(
                UiPrefs.CONNECTOR_MESSAGE,
                UiPrefs.CONNECTOR_NOTIFICATION,
                UiPrefs.CONNECTOR_CALENDAR,
                UiPrefs.CONNECTOR_PHONE
            ),
            SMART_SOURCE_ORDER
        )
    }

    // 说明 v1（逐字锁死）

    @Test
    fun descriptions_v1() {
        assertEquals(
            "接上之后，账单快到期、体检预约快到了，我会提前提醒你。",
            connectorDescription(UiPrefs.CONNECTOR_MESSAGE)
        )
        assertEquals(
            "接上之后，有待办、没接到的电话、包裹到了、航班要飞了，我会提醒你。",
            connectorDescription(UiPrefs.CONNECTOR_NOTIFICATION)
        )
        assertEquals(
            "接上之后，你今天的会我都知道了。",
            connectorDescription(UiPrefs.CONNECTOR_CALENDAR)
        )
        assertEquals(
            "接上之后，没接到的电话点一下就能回拨。",
            connectorDescription(UiPrefs.CONNECTOR_PHONE)
        )
        assertEquals("", connectorDescription("unknown"))
        assertEquals("", connectorDescription("contacts"))
    }

    // 智能等级 = 权限已授的源个数；电话拨号器随通知计

    private fun allStates(
        message: Boolean = true,
        notification: Boolean = true,
        calendar: Boolean = true
    ) = listOf(
        state(UiPrefs.CONNECTOR_MESSAGE, message),
        state(UiPrefs.CONNECTOR_NOTIFICATION, notification),
        state(UiPrefs.CONNECTOR_CALENDAR, calendar),
        // 电话拨号器无自己的权限：granted 取通知的授权状态（与
        // buildConnectorStates 一致），计数时另看通知源是否已接上。
        state(UiPrefs.CONNECTOR_PHONE, notification)
    )

    @Test
    fun levelCount_allConnectedIsFour() {
        // 四个源全接上：消息、通知、日历、电话拨号器（随通知计）。
        assertEquals(4, connectedSourceCount(allStates()))
    }

    @Test
    fun levelCount_noneConnectedIsZero() {
        assertEquals(
            0,
            connectedSourceCount(
                allStates(
                    message = false, notification = false,
                    calendar = false
                )
            )
        )
    }

    @Test
    fun levelCount_countsOnlyGranted() {
        // 只认权限：消息给了、日历给了，通知没给（电话随通知不算）→ 2。
        // 旧口径里日历开关关着会再扣一个，那是双重关。
        assertEquals(
            2,
            connectedSourceCount(
                allStates(
                    message = true, notification = false,
                    calendar = true
                )
            )
        )
    }

    @Test
    fun levelCount_phoneNeedsNotificationGranted() {
        // 电话拨号器随通知计：通知给了 → 通知＋电话一次算 2 个；
        // 通知没给 → 电话不算，哪怕输入表里电话的 granted 写的是 true
        // （connectedSourceCount 按通知再校验一次，不多算）。
        assertEquals(
            4,
            connectedSourceCount(
                allStates(
                    message = true, notification = true,
                    calendar = true
                )
            )
        )
        assertEquals(
            2,
            connectedSourceCount(
                allStates(
                    message = true, notification = false,
                    calendar = true
                )
            )
        )
        val inconsistent = listOf(
            state(UiPrefs.CONNECTOR_MESSAGE, true),
            state(UiPrefs.CONNECTOR_NOTIFICATION, false),
            state(UiPrefs.CONNECTOR_CALENDAR, true),
            state(UiPrefs.CONNECTOR_PHONE, true)
        )
        assertEquals(2, connectedSourceCount(inconsistent))
    }

    @Test
    fun levelCount_phoneNotCountedWhenNotificationNotGranted() {
        // 通知权限未授 → 电话拨号器等级里不算它（不能单独开它）。
        val states = allStates(
            message = true, notification = false,
            calendar = true
        )
        assertEquals(2, connectedSourceCount(states))
    }

    @Test
    fun levelCount_phoneCountsWithNotification() {
        // 通知接上 → 电话拨号器跟着算一个（接通知一次涨 2：通知＋电话）；
        // 没有自己的开关能再单独关掉它。
        val states = allStates(
            message = true, notification = true,
            calendar = true
        )
        assertEquals(4, connectedSourceCount(states))
    }
}
