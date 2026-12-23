package com.bobot.ailauncher.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 设置页方案 A 分组折叠单测（2026-12-23 Bob 选定）：四张卡标题与顺序、
 * 隐私行动作表述锁死。仓库没有 Compose UI 测试 harness，行结构
 * （点行展开披露、未接入「去接上」金色主操作）靠代码结构 + 真机验收。
 */
class SettingsFoldTest {

    @Test
    fun groupTitlesInOrder() {
        assertEquals(
            listOf("桌面", "智能", "隐私与权限", "关于"),
            SETTINGS_GROUP_TITLES
        )
    }

    @Test
    fun privacyActionGrantedIsManage() {
        for (id in listOf("default_launcher", "notification", "calendar", "message")) {
            assertEquals("管理", privacyActionText(id, granted = true))
        }
    }

    @Test
    fun privacyActionNotGrantedIsConnect() {
        for (id in listOf("default_launcher", "notification", "calendar", "message")) {
            assertEquals("去接上", privacyActionText(id, granted = false))
        }
    }

    @Test
    fun privacyActionLlmHasNoRowAction() {
        // 大模型请求在智能卡里配，隐私行不给动作
        assertNull(privacyActionText("llm", granted = true))
        assertNull(privacyActionText("llm", granted = false))
    }
}
