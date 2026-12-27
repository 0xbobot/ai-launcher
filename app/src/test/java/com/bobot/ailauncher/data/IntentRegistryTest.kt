package com.bobot.ailauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 意图注册表（整合三期）：别名展开、单字守卫、AI 意图、提示词生成。 */
class IntentRegistryTest {

    @Test
    fun `full verb word expands its category`() {
        assertEquals(setOf(AppVerb.CHAT), IntentRegistry.verbsForQuery("聊天"))
        assertEquals(setOf(AppVerb.WATCH), IntentRegistry.verbsForQuery("我想观看"))
        assertTrue(AppVerb.TRAVEL in IntentRegistry.verbsForQuery("出行去机场"))
    }

    @Test
    fun `single char does not expand category`() {
        assertTrue(IntentRegistry.verbsForQuery("聊").isEmpty())
        assertTrue(IntentRegistry.verbsForQuery("歌").isEmpty())
    }

    @Test
    fun `alias fragments keep old keyword table`() {
        assertTrue(IntentRegistry.aliasFragments["聊天"]!!.contains("tencent.mm"))
        assertTrue(IntentRegistry.aliasFragments["打车"]!!.contains("didi"))
        assertTrue(IntentRegistry.aliasFragments["歌"]!!.contains("music"))
    }

    @Test
    fun `ai query only whole word`() {
        assertTrue(IntentRegistry.isAiQuery("ai"))
        assertTrue(IntentRegistry.isAiQuery("人工智能应用"))
        assertFalse(IntentRegistry.isAiQuery("air"))
    }

    @Test
    fun `llm capability list generated from registry`() {
        val caps = listOf(
            Capability("dache", "打车", "", listOf("com.sdu.didi.psnger"), null),
            Capability("rili", "日历", "", listOf("com.android.calendar"), null)
        )
        assertEquals("dache(打车), rili(日历)", IntentRegistry.llmCapabilityList(caps))
    }

    @Test
    fun `nine intents eight verbs plus ai`() {
        assertEquals(9, IntentRegistry.intents.size)
        assertEquals("AI", IntentRegistry.intents.last().chipLabel)
    }
}
