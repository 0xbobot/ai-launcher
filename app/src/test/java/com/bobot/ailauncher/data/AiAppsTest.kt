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
    fun `package list - no duplicates and mapping values distinct`() {
        assertEquals(AI_APP_PACKAGES.size, AI_APP_PACKAGES.toSet().size)
        assertTrue(AI_APP_PACKAGES.isNotEmpty())
        assertFalse(AI_MAPPING_IN == AI_MAPPING_OUT)
        // mapping 值不能与名单包名混淆，也不能是空串
        assertTrue(AI_MAPPING_IN.isNotBlank())
        assertTrue(AI_MAPPING_OUT.isNotBlank())
    }
}
