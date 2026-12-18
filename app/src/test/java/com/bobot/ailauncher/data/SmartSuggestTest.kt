package com.bobot.ailauncher.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 灯泡页「智能整理建议」纯函数单测：常用页规则建议生成/合并、
 * AI 页规则建议/候选/大模型解析复核、采纳忽略 suppression 键。
 * LLM 调用本身 CI 测不了（无 Key），纯逻辑与调用层分开，
 * 调用走分支 CI + Bob 真机验收。
 */
class SmartSuggestTest {

    private fun stats(
        pkg: String,
        label: String = pkg,
        hw: Map<String, Int> = emptyMap(),
        total7: Int = 0,
        total: Int = 0,
        lastUsedDays: Int = -1,
        pinned: Boolean = false,
        dockRank: Int? = null,
    ) = AppStats(pkg, label, hw, total7, total, lastUsedDays, pinned,
        dockRank, emptyList(), 0, 0)

    private fun snap(vararg apps: AppStats, top10: List<String> = emptyList()) =
        UsageSnapshot(apps.toList(), top10, dow = 1, hour = 21, dayType = "weekday")

    private fun rule(
        s: UsageSnapshot,
        muted: Set<SuggestionKind> = emptySet(),
        suppressedPin: Set<String> = emptySet(),
        suppressedUnpin: Set<String> = emptySet(),
        ignoredKeys: Set<String> = emptySet(),
    ) = commonRuleSuggestions(
        s, null, null, muted, suppressedPin, suppressedUnpin, ignoredKeys,
    )

    // ---------- 常用页规则建议 ----------

    @Test
    fun `rule pin suggestion from nomination without key`() {
        val s = snap(
            stats(
                "com.example.douyin", label = "抖音",
                hw = mapOf("weekday-21" to 5), total7 = 30,
            ),
        )
        val out = rule(s)
        // 固定建议排在观察类（周末分化）之前。
        assertEquals(SuggestionKind.PIN, out[0].kind)
        assertEquals("固定抖音", out[0].title)
        assertTrue(out[0].body.contains("工作日 21 点"))
        assertTrue(out[0].body.contains("30"))
        assertEquals("pin", out[0].action.type)
        assertTrue(out[0].dedupeKey.isNotBlank())
    }

    @Test
    fun `rule unpin suggestion for stale pinned app`() {
        val s = snap(
            stats(
                "com.example.feishu", label = "飞书",
                lastUsedDays = 20, pinned = true,
            ),
        )
        val out = rule(s)
        assertEquals(1, out.size)
        assertEquals(SuggestionKind.UNPIN, out[0].kind)
        assertEquals("取消固定飞书", out[0].title)
        assertTrue(out[0].body.contains("20"))
    }

    @Test
    fun `rule suggestions respect muted and suppressed`() {
        val s = snap(
            stats("com.example.a", hw = mapOf("weekday-9" to 4), total7 = 9),
            stats("com.example.b", lastUsedDays = 30, pinned = true),
        )
        // 固定类被 mute、取消固定已被忽略（suppression 按包名）。
        val out = rule(
            s,
            muted = setOf(SuggestionKind.PIN, SuggestionKind.OBSERVE),
            suppressedUnpin = setOf("com.example.b"),
        )
        assertTrue(out.isEmpty())
        // 已忽略的固定按包名不再提名。
        val out2 = rule(
            s,
            muted = setOf(SuggestionKind.OBSERVE),
            suppressedPin = setOf("com.example.a"),
            suppressedUnpin = setOf("com.example.b"),
        )
        assertTrue(out2.isEmpty())
    }

    @Test
    fun `rule observe suggestion filtered by ignored key`() {
        val s = snap(
            stats(
                "com.example.work", label = "工作台",
                hw = mapOf("weekday-9" to 4), total7 = 6, pinned = true,
            ),
        )
        val first = rule(s)
        val observe = first.first { it.kind == SuggestionKind.OBSERVE }
        val second = rule(s, ignoredKeys = setOf(observe.dedupeKey))
        assertTrue(second.none { it.dedupeKey == observe.dedupeKey })
    }

    @Test
    fun `merge prefers llm over same rule suggestion`() {
        val llm = DockSuggestion(
            id = "llm-1", kind = SuggestionKind.PIN,
            title = "抖音值得固定", body = "大模型理由",
            evidence = emptyList(),
            action = SuggestionAction("pin", "com.example.douyin"),
            dedupeKey = "llmkey",
        )
        val rulePin = llm.copy(id = "rule-1", title = "固定抖音", dedupeKey = "rulekey")
        val ruleOther = DockSuggestion(
            id = "rule-2", kind = SuggestionKind.UNPIN,
            title = "取消固定飞书", body = "久未用",
            evidence = emptyList(),
            action = SuggestionAction("unpin", "com.example.feishu"),
            dedupeKey = "rulekey2",
        )
        val merged = mergeCommonSuggestions(listOf(llm), listOf(rulePin, ruleOther))
        assertEquals(listOf("llm-1", "rule-2"), merged.map { it.id })
        // 已采纳的大模型建议不进合并（建议区只呈现待处理）。
        val applied = llm.copy(state = SuggestionState.APPLIED)
        assertEquals(
            listOf("rule-1", "rule-2"),
            mergeCommonSuggestions(listOf(applied), listOf(rulePin, ruleOther))
                .map { it.id },
        )
    }

    @Test
    fun `suppression key by kind`() {
        fun sug(kind: SuggestionKind, pkg: String) = DockSuggestion(
            id = "x", kind = kind, title = "t", body = "b",
            evidence = emptyList(),
            action = SuggestionAction(kind.name.lowercase(), pkg),
            dedupeKey = "deadbeef",
        )
        assertEquals(
            "pin:com.example.a",
            dockSuggestionSuppressionKey(sug(SuggestionKind.PIN, "com.example.a")),
        )
        assertEquals(
            "unpin:com.example.a",
            dockSuggestionSuppressionKey(sug(SuggestionKind.UNPIN, "com.example.a")),
        )
        assertEquals(
            "deadbeef",
            dockSuggestionSuppressionKey(sug(SuggestionKind.OBSERVE, "com.example.a")),
        )
    }

    // ---------- AI 页规则建议 ----------

    private val kimi = "com.moonshot.kimichat" // 名单内（AiApps）
    private val grokBot = "com.example.grokbot" // 名单外，靠助手声明

    @Test
    fun `ai rule suggestions only for removed hits`() {
        val apps = listOf(
            kimi to "Kimi",
            grokBot to "Grok Bot",
            "com.example.chat" to "聊天",
            "com.example.notes" to "笔记",
        )
        val mapping = mapOf(
            kimi to AI_MAPPING_OUT,
            grokBot to AI_MAPPING_OUT,
            "com.example.chat" to AI_MAPPING_OUT, // 两路都没命中，不推
            // 笔记无 mapping、未命中，不推；命中未移出的本就进页，不推
        )
        val out = aiRuleSuggestions(
            apps, mapping, assistPackages = setOf(grokBot), ignoredPkgs = emptySet(),
        )
        assertEquals(listOf(kimi, grokBot), out.map { it.pkg })
        assertTrue(out[0].reason.contains("名单里有"))
        assertTrue(out[1].reason.contains("声明自己是助手"))
        assertTrue(out.all { it.source == SmartSuggestSource.RULE })
    }

    @Test
    fun `ai rule suggestions skip ignored and in-page`() {
        val apps = listOf(kimi to "Kimi")
        // 已忽略不再推。
        assertTrue(
            aiRuleSuggestions(
                apps, mapOf(kimi to AI_MAPPING_OUT), emptySet(), setOf(kimi),
            ).isEmpty(),
        )
        // 名单命中未移出：已在 AI 页，不进建议。
        assertTrue(
            aiRuleSuggestions(apps, emptyMap(), emptySet(), emptySet()).isEmpty(),
        )
    }

    @Test
    fun `ai llm candidates exclude ai removed and ignored`() {
        val apps = listOf(
            kimi to "Kimi",
            grokBot to "Grok Bot",
            "com.example.writer" to "写作助手",
            "com.example.notes" to "笔记",
        )
        val candidates = aiLlmCandidates(
            apps = apps,
            mapping = mapOf(grokBot to AI_MAPPING_OUT),
            assistPackages = setOf(grokBot),
            ignoredPkgs = setOf("com.example.notes"),
        )
        // Kimi 名单命中已在页；Grok Bot 被移出走规则不走大模型；
        // 笔记已忽略；只剩写作助手进大模型候选。
        assertEquals(listOf("com.example.writer"), candidates.map { it.first })
    }

    @Test
    fun `visible ai suggestions dedupe and filter`() {
        val ruleSug = AiMarkSuggestion(kimi, "Kimi", "名单里有", SmartSuggestSource.RULE)
        val llmDup = AiMarkSuggestion(kimi, "Kimi", "大模型理由", SmartSuggestSource.LLM)
        val llmNew = AiMarkSuggestion(
            "com.example.writer", "写作助手", "AI 写作", SmartSuggestSource.LLM,
        )
        val out = visibleAiSuggestions(
            rule = listOf(ruleSug),
            llm = listOf(llmDup, llmNew),
            ignoredPkgs = emptySet(),
            alreadyAiPkgs = emptySet(),
        )
        assertEquals(listOf(kimi, "com.example.writer"), out.map { it.pkg })
        assertEquals(SmartSuggestSource.RULE, out[0].source)
        // 已采纳进页 / 已忽略的不再呈现。
        assertTrue(
            visibleAiSuggestions(
                listOf(ruleSug), listOf(llmNew),
                ignoredPkgs = setOf("com.example.writer"),
                alreadyAiPkgs = setOf(kimi),
            ).isEmpty(),
        )
    }

    // ---------- AI 页大模型解析复核 ----------

    private fun rawBody(content: String): String =
        JSONObject().put(
            "choices",
            JSONArray().put(
                JSONObject().put(
                    "message",
                    JSONObject().put("content", content),
                ),
            ),
        ).toString()

    @Test
    fun `ai llm parse verifies candidate pkgs`() {
        val candidates = listOf(
            "com.example.writer" to "写作助手",
            "com.example.notes" to "笔记",
        )
        val body = rawBody(
            """{"ai":[
                {"pkg":"com.example.writer","reason":"AI 写作"},
                {"pkg":"com.example.invented","reason":"编的"},
                {"pkg":"com.example.writer","reason":"重复"},
                {"pkg":"com.example.notes","reason":""}
            ]}""",
        )
        val out = parseAiSuggestResponse(body, candidates, emptySet(), emptySet())
        assertEquals(
            listOf("com.example.writer", "com.example.notes"),
            out!!.map { it.pkg },
        )
        assertEquals("写作助手", out[0].label)
        assertTrue(out[1].reason.isNotBlank())
        assertTrue(out.all { it.source == SmartSuggestSource.LLM })
    }

    @Test
    fun `ai llm parse drops ignored and already ai, bad json null`() {
        val candidates = listOf("com.example.writer" to "写作助手")
        val body = rawBody("""{"ai":[{"pkg":"com.example.writer","reason":"AI 写作"}]}""")
        assertTrue(
            parseAiSuggestResponse(
                body, candidates, setOf("com.example.writer"), emptySet(),
            )!!.isEmpty(),
        )
        assertTrue(
            parseAiSuggestResponse(
                body, candidates, emptySet(), setOf("com.example.writer"),
            )!!.isEmpty(),
        )
        assertNull(parseAiSuggestResponse(rawBody("不是 JSON"), candidates, emptySet(), emptySet()))
        assertEquals(
            emptyList<AiMarkSuggestion>(),
            parseAiSuggestResponse(rawBody("""{"ai":[]}"""), candidates, emptySet(), emptySet()),
        )
    }

    @Test
    fun `ai payload only name and pkg`() {
        val payload = buildAiSuggestPayload(listOf("com.example.writer" to "写作助手"))
        val obj = JSONObject(payload)
        val app = obj.getJSONArray("apps").getJSONObject(0)
        assertEquals("com.example.writer", app.getString("pkg"))
        assertEquals("写作助手", app.getString("label"))
        assertEquals(2, app.length())
    }
}
