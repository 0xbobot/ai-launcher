package com.bobot.ailauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 隐私中心目录单测（#52 第一批）：目录顺序与五项构成锁死（电话拨号器
 * 并进通知行文案、不单独成行，Bob 2026-12-14 定），汇总计数只认
 * 目录里有的 id。纯函数、JVM 可跑。
 */
class PrivacyCatalogTest {

    @Test
    fun descriptors_stableOrderAndIds() {
        assertEquals(
            listOf("default_launcher", "notification", "calendar", "message", "llm"),
            privacyDescriptors().map { it.id }
        )
    }

    @Test
    fun notificationPurpose_coversMissedCallCallback() {
        // 电话拨号器没有自己的行：未接来电回拨写进通知行用途里。
        val notification = privacyDescriptors().first { it.id == "notification" }
        assertTrue(notification.purpose.contains("没接到的电话"))
        assertTrue(notification.purpose.contains("回拨"))
    }

    @Test
    fun summary_countsOnlyConnectedInCatalog() {
        val summary = privacySummary(
            mapOf(
                "default_launcher" to true,
                "notification" to true,
                "calendar" to false,
                "message" to true,
                // 目录外的 id 不计数，总数也不被它撑大。
                "phone" to true
            )
        )
        assertEquals(3, summary.connected)
        assertEquals(5, summary.total)
        assertEquals("3/5 项已接入", summary.label)
    }

    @Test
    fun summary_noneConnected() {
        val summary = privacySummary(emptyMap())
        assertEquals(0, summary.connected)
        assertEquals(5, summary.total)
        assertEquals("0/5 项已接入", summary.label)
    }

    @Test
    fun summary_allConnected() {
        val summary = privacySummary(
            privacyDescriptors().associate { it.id to true }
        )
        assertEquals(5, summary.connected)
        assertEquals("5/5 项已接入", summary.label)
    }
}
