package com.bobot.ailauncher.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * 程序坞建议解析入口的模糊测试（每日循环 2026-12-30 任务项②）：
 * 模型返回与本地缓存都不可信，解析层契约是「坏输入降级为
 * null / 空 / 跳过坏条，永不抛异常」。用固定种子做确定性变异
 * （截断、删改字符、随机串），CI 上可复现，不靠真随机。
 */
class DockSuggestionsFuzzTest {

    private val seeds = listOf(
        """{"suggestions":[{"id":"a","kind":"pin","title":"固定聊天","body":"常用","evidence":[{"metric":"total7","pkg":"com.example.chat","value":5}],"action":{"type":"pin","pkg":"com.example.chat"}}]}""",
        """{"now":{"dow":3,"hour":9,"dayType":"weekday"},"top10":["com.example.chat"],"pinned":[],"apps":[{"pkg":"com.example.chat","label":"聊天","hw":{"weekday-9":5},"total7":5,"total":20,"lastUsedDays":0,"pinned":false,"dockRank":null,"transfersIn":[{"from":"com.example.mail","count":3,"dominant":true}],"transfersOut":{"total":2,"targets":1}}]}""",
        """{"choices":[{"message":{"content":"{\"suggestions\":[]}"}}]}""",
        "```json\n{\"suggestions\":[]}\n```",
        "",
        "null",
        "[]",
        "{}",
    )

    private fun mutations(random: Random): List<String> {
        val out = mutableListOf<String>()
        for (seed in seeds) {
            out += seed
            // 截断到任意位置（含空串与全长）
            repeat(40) {
                out += seed.take(random.nextInt(seed.length + 1))
            }
            // 随机删/改/插字符
            repeat(80) {
                if (seed.isEmpty()) return@repeat
                val chars = seed.toMutableList()
                repeat(random.nextInt(1, 6)) {
                    when (random.nextInt(3)) {
                        0 -> if (chars.isNotEmpty()) {
                            chars.removeAt(random.nextInt(chars.size))
                        }
                        1 -> if (chars.isNotEmpty()) {
                            chars[random.nextInt(chars.size)] =
                                "{}[]\",:0123456789truefalsn ".random(random)
                        }
                        else -> chars.add(
                            random.nextInt(chars.size + 1),
                            "{}[]\",: ".random(random),
                        )
                    }
                }
                out += chars.joinToString("")
            }
        }
        // 纯随机串（JSON 结构字符为主，逼近解析器边界）
        repeat(200) {
            val len = random.nextInt(0, 120)
            out += buildString {
                repeat(len) { append("{}[]\",:0123456789abctruefalsn ".random(random)) }
            }
        }
        return out
    }

    @Test
    fun `解析入口对变异输入永不抛异常`() {
        val random = Random(20261230)
        for (input in mutations(random)) {
            // 任一入口抛异常即测试失败（契约：降级而非崩溃）
            extractModelContent(input)
            stripCodeFence(input)
            parseSuggestionsResponse(input)
            snapshotFromPayloadJson(input)
            // 模型正文再包一层 chat/completions 形状喂一遍
            val wrapped = JSONObject().put(
                "choices",
                JSONArray().put(
                    JSONObject().put("message", JSONObject().put("content", input)),
                ),
            ).toString()
            parseSuggestionsResponse(wrapped)
        }
    }

    @Test
    fun `解析结果不变量_建议条数与字段有界`() {
        val random = Random(20261230)
        for (input in mutations(random)) {
            val parsed = parseSuggestionsResponse(input) ?: continue
            for (p in parsed) {
                // 证据条数来自输入数组本身，不应被解析层放大
                assertTrue(p.evidence.size <= input.length)
            }
            val snap = snapshotFromPayloadJson(input) ?: continue
            assertTrue(snap.apps.size <= input.length)
            assertTrue(snap.top10.size <= input.length)
        }
    }

    @Test
    fun `去重键对证据顺序不敏感且恒定长`() {
        val random = Random(20261230)
        val metrics = listOf("total7", "total", "hwDayType", "transfer", "pinned")
        repeat(200) {
            val evidence = List(random.nextInt(0, 6)) { idx ->
                SuggestionEvidence(
                    metric = metrics.random(random),
                    // pkg 逐条唯一：排序键（metric/pkg/from/dayType/hour）
                    // 无并列时顺序不敏感才成立，并列时 intValue 顺序有别
                    pkg = "com.example.app$idx",
                    fromPkg = if (random.nextBoolean()) "com.example.from" else null,
                    hour = if (random.nextBoolean()) random.nextInt(24) else null,
                    intValue = if (random.nextBoolean()) random.nextInt(100) else null,
                    boolValue = if (random.nextBoolean()) random.nextBoolean() else null,
                )
            }
            val action = SuggestionAction("pin", "com.example.chat")
            val key = dockSuggestionDedupeKey(SuggestionKind.PIN, action, evidence)
            assertEquals(16, key.length)
            assertEquals(
                key,
                dockSuggestionDedupeKey(
                    SuggestionKind.PIN, action, evidence.shuffled(random),
                ),
            )
        }
    }
}
