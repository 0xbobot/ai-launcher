package com.bobot.ailauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AI 应用识别单测（Bob 2026-12-16 程序坞分页）：包名名单匹配 +
 * 手动增删例外优先；无关 mapping 值不影响 AI 归属。
 */
class AiAppsTest {

    @Test
    fun `isAiApp - package list matches without mapping`() {
        assertTrue(isAiApp("com.larus.nova", emptyMap())) // 豆包
        assertTrue(isAiApp("com.deepseek.chat", emptyMap())) // DeepSeek
        assertTrue(isAiApp("com.openai.chatgpt", emptyMap())) // ChatGPT
        assertTrue(isAiApp("com.facebook.aura", emptyMap())) // Muse
        assertTrue(isAiApp("tech.butterfly.app", emptyMap())) // Manus
        assertTrue(isAiApp("com.baidu.newapp", emptyMap())) // 文心
        assertFalse(isAiApp("com.tencent.mm", emptyMap())) // 微信不在名单
        assertFalse(isAiApp("com.example.unknown", emptyMap()))
    }

    @Test
    fun `isAiApp - manual removal wins over list`() {
        val mapping = mapOf("com.larus.nova" to AI_MAPPING_OUT)
        assertFalse(isAiApp("com.larus.nova", mapping))
    }

    @Test
    fun `isAiApp - manual addition wins over absence from list`() {
        val mapping = mapOf("com.example.myai" to AI_MAPPING_IN)
        assertTrue(isAiApp("com.example.myai", mapping))
    }

    @Test
    fun `isAiApp - unrelated mapping values fall back to list`() {
        // 能力页分组等其他 mapping 值不改变 AI 归属
        val mapping = mapOf(
            "com.larus.nova" to "chat",
            "com.tencent.mm" to "chat",
        )
        assertTrue(isAiApp("com.larus.nova", mapping))
        assertFalse(isAiApp("com.tencent.mm", mapping))
    }

    @Test
    fun `isAiApp - assist intent hit joins without list membership`() {
        // 名单外但声明助手意图（如 OEM 系统助手/新 AI 应用）自动进 AI 页
        val assist = setOf("com.example.assistant", "com.oem.voicehelper")
        assertTrue(isAiApp("com.example.assistant", emptyMap(), assist))
        assertTrue(isAiApp("com.oem.voicehelper", emptyMap(), assist))
        assertFalse(isAiApp("com.tencent.mm", emptyMap(), assist))
        // 意图集为空（查询失败回落）时退回纯名单
        assertTrue(isAiApp("com.larus.nova", emptyMap(), emptySet()))
        assertFalse(isAiApp("com.example.assistant", emptyMap(), emptySet()))
    }

    @Test
    fun `isAiApp - manual removal wins over assist intent`() {
        val assist = setOf("com.example.assistant")
        val mapping = mapOf("com.example.assistant" to AI_MAPPING_OUT)
        assertFalse(isAiApp("com.example.assistant", mapping, assist))
    }

    @Test
    fun `isAiApp - manual addition wins without any hit`() {
        val mapping = mapOf("com.example.myai" to AI_MAPPING_IN)
        assertTrue(isAiApp("com.example.myai", mapping, emptySet()))
    }

    @Test
    fun `aiAppSourceLabel - three sources with manual first`() {
        val assist = setOf("com.example.assistant", "com.larus.nova")
        // 名单命中（与意图双命中也归智能识别）
        assertEquals(
            "智能识别",
            aiAppSourceLabel("com.larus.nova", emptyMap(), assist)
        )
        assertEquals(
            "智能识别",
            aiAppSourceLabel("com.deepseek.chat", emptyMap(), assist)
        )
        // 仅助手意图声明命中（名单外）
        assertEquals(
            "声明为助手",
            aiAppSourceLabel("com.example.assistant", emptyMap(), assist)
        )
        // 手动标记最高优先：名单/意图都命中也显示你标记的
        assertEquals(
            "你标记的",
            aiAppSourceLabel(
                "com.larus.nova",
                mapOf("com.larus.nova" to AI_MAPPING_IN),
                assist
            )
        )
        assertEquals(
            "你标记的",
            aiAppSourceLabel(
                "com.example.myai",
                mapOf("com.example.myai" to AI_MAPPING_IN),
                assist
            )
        )
        // 非 AI 应用无来源文案
        assertEquals(null, aiAppSourceLabel("com.tencent.mm", emptyMap(), assist))
        assertEquals(
            null,
            aiAppSourceLabel(
                "com.larus.nova",
                mapOf("com.larus.nova" to AI_MAPPING_OUT),
                assist
            )
        )
    }

    @Test
    fun `mergeAssistPackages - union of both routes, own package excluded`() {
        val merged = mergeAssistPackages(
            activityPackages = listOf("com.example.assistant", "com.bobot.ailauncher", ""),
            servicePackages = listOf("com.oem.voicehelper", "com.example.assistant"),
            ownPackage = "com.bobot.ailauncher"
        )
        assertEquals(setOf("com.example.assistant", "com.oem.voicehelper"), merged)
        // 两路都空（查不到）回落空集
        assertTrue(
            mergeAssistPackages(emptyList(), emptyList(), "com.bobot.ailauncher").isEmpty()
        )
    }

    @Test
    fun `package list - no duplicates and mapping values distinct`() {
        assertEquals(AI_APP_PACKAGES.size, AI_APP_PACKAGES.toSet().size)
        assertTrue(AI_APP_PACKAGES.isNotEmpty())
        assertFalse(AI_MAPPING_IN == AI_MAPPING_OUT)
        // mapping 值不能与名单包名混淆，也不能是空串
        assertTrue(AI_MAPPING_IN.isNotBlank())
        assertTrue(AI_MAPPING_OUT.isNotBlank())
    }

    // ---------- AI 页出现条件（Bob 2026-12-17 定版） ----------

    @Test
    fun `aiPageVisible - no AI apps never shows`() {
        assertFalse(aiPageVisible(aiCount = 0, pinnedAiCount = 0))
        assertFalse(aiPageVisible(emptyList(), listOf("com.tencent.mm")))
    }

    @Test
    fun `aiPageVisible - all AI apps pinned hides the page`() {
        assertFalse(aiPageVisible(aiCount = 3, pinnedAiCount = 3))
        assertFalse(
            aiPageVisible(
                listOf("com.larus.nova", "com.deepseek.chat"),
                listOf("com.larus.nova", "com.deepseek.chat", "com.tencent.mm")
            )
        )
    }

    @Test
    fun `aiPageVisible - more AI apps than pinned shows the page`() {
        // 部分固定：还有没固定在程序坞上的 AI 应用
        assertTrue(aiPageVisible(aiCount = 3, pinnedAiCount = 1))
        // 一个都没固定
        assertTrue(aiPageVisible(aiCount = 1, pinnedAiCount = 0))
        // 固定位里的非 AI 应用不参与比较
        assertTrue(
            aiPageVisible(
                listOf("com.larus.nova"),
                listOf("com.tencent.mm", "com.tencent.mobileqq")
            )
        )
    }

    @Test
    fun `aiPageVisible - unmarking down to pinned count hides again`() {
        // 2 个 AI、1 个已固定：页在；取消标记剩 1 个且已固定：页消失
        assertTrue(aiPageVisible(aiCount = 2, pinnedAiCount = 1))
        assertFalse(aiPageVisible(aiCount = 1, pinnedAiCount = 1))
    }
}
