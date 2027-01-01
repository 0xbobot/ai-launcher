package com.bobot.ailauncher.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * 解析入口模糊测试（每日循环 2027-01-01 任务项②）：OTA manifest、
 * 深链模板填充、上报体拼装的输入都不可信（服务器文本 / 模板与参数 /
 * 用户查询串），契约是「坏输入降级，永不抛异常，产物不变量成立」。
 * 固定种子确定性变异，CI 可复现；只断言不变量，不改生产代码。
 */
class ParsingEntryFuzzTest {

    private val alphabet =
        "{}[]\":,0123456789truefalsenull. \n\t\\\"/{}=+%&?#-_abcXYZ中文😀"

    private fun mutate(seed: String, random: Random): String {
        val chars = seed.toMutableList()
        repeat(random.nextInt(1, 6)) {
            when (random.nextInt(3)) {
                0 -> if (chars.isNotEmpty()) chars.removeAt(random.nextInt(chars.size))
                1 -> if (chars.isNotEmpty()) {
                    chars[random.nextInt(chars.size)] = alphabet.random(random)
                }
                else -> chars.add(
                    random.nextInt(chars.size + 1),
                    alphabet.random(random),
                )
            }
        }
        return chars.joinToString("")
    }

    private fun mutations(seeds: List<String>, random: Random): List<String> {
        val out = mutableListOf<String>()
        for (seed in seeds) {
            out += seed
            repeat(30) { out += seed.take(random.nextInt(seed.length + 1)) }
            repeat(70) { out += mutate(seed, random) }
        }
        repeat(200) {
            val len = random.nextInt(0, 80)
            out += buildString { repeat(len) { append(alphabet.random(random)) } }
        }
        return out
    }

    @Test
    fun evaluateManifestNeverThrowsAndKeepsInvariants() {
        val seeds = listOf(
            """{"versionCode":707,"versionName":"1.5.10","apkUrl":"https://example.com/a.apk","changelog":"改了点东西","forceUpdate":false,"prerelease":true,"sha256":"abc"}""",
            """{"versionCode":697,"versionName":"1.5.0","apkUrl":"https://example.com/a.apk","prerelease":false}""",
            """{"versionCode":"999999999999","apkUrl":123,"prerelease":"yes"}""",
            """{"versionCode":707.9,"apkUrl":"  ","changelog":""}""",
            "{}",
            "",
        )
        val random = Random(20270101)
        for (body in mutations(seeds, random)) {
            for (current in listOf(0, 697, 706, Int.MAX_VALUE)) {
                for (beta in listOf(false, true)) {
                    val result = OtaUpdater.evaluateManifest(body, current, beta)
                    if (result is OtaCheckResult.UpdateAvailable) {
                        assertTrue(result.info.versionCode > current)
                        assertTrue(result.info.apkUrl.isNotBlank())
                        assertTrue(result.info.changelog.isNotBlank())
                        assertFalse(result.info.prerelease && !beta)
                    }
                }
            }
        }
    }

    @Test
    fun parseFormalLatestNeverThrowsAndKeepsInvariants() {
        val seeds = listOf(
            """{"versionCode":697,"versionName":"1.5.0","apkUrl":"https://example.com/a.apk","sha256":"abc"}""",
            """{"versionCode":-1,"versionName":""}""",
            """{"versionCode":"697","versionName":1.5}""",
            "{}",
            "",
        )
        val random = Random(20270102)
        for (body in mutations(seeds, random)) {
            val info = OtaUpdater.parseFormalLatest(body)
            if (info != null) {
                assertTrue(info.versionCode > 0)
                assertTrue(info.versionName.isNotBlank())
                assertFalse(info.prerelease)
            }
        }
    }

    @Test
    fun deeplinkFillNeverThrowsAndNeverLeavesPlaceholder() {
        val templates = listOf(
            "https://example.com/nav?dest={dest}&mode={mode}",
            "app://search?q={query}",
            "app://plain/no-params",
            "app://x/{a}/{a}/{b}",
            "app://broken/{unclosed",
            "",
        )
        val values = listOf(
            "", " ", "深圳北站", "a b&c=d", "{dest}", "100%", "a/b?c#d",
            "\"quote\"", "back\\slash", "😀", "\uD800x",
        )
        val random = Random(20270103)
        repeat(600) {
            val template = templates.random(random)
            val names = DeeplinkTemplate.placeholders(template)
            assertEquals(names.distinct(), names)
            val params = mutableMapOf<String, String>()
            for (name in names + listOf("extra", "dest", "query")) {
                if (random.nextBoolean()) params[name] = values.random(random)
            }
            val filled = DeeplinkTemplate.fill(template, params)
            val anyMissing = names.any { params[it]?.trim().isNullOrEmpty() }
            if (anyMissing) {
                assertNull("缺值占位符必须整条作废: $template $params", filled)
            } else {
                assertTrue(filled != null)
                for (name in names) {
                    assertFalse(
                        "产物不许留未填充占位符 {$name}: $filled",
                        filled!!.contains("{$name}"),
                    )
                }
            }
        }
        // 变异模板同样不许抛异常
        for (template in mutations(templates, random)) {
            DeeplinkTemplate.placeholders(template)
            DeeplinkTemplate.fill(template, mapOf("dest" to "x", "query" to "y"))
        }
    }

    @Test
    fun reportBodyAlwaysParsesAndRoundTrips() {
        val pieces = listOf(
            "", "abc", "\"quoted\"", "back\\slash", "line\nbreak", "tab\there",
            "ctrl\u0001\u001f", "中文查询", "😀", "a/b?c=d&e", "{json}", "  ",
        )
        val random = Random(20270104)
        repeat(600) {
            fun pick() = buildString {
                repeat(random.nextInt(0, 4)) { append(pieces.random(random)) }
            }
            val requestId = pick()
            val opened = random.nextBoolean()
            val packageName = pick()
            val capabilityId = if (random.nextBoolean()) pick() else null
            val query = pick()
            val body = DeepLinkServiceReport.buildReportBody(
                requestId, opened, packageName, capabilityId, query,
            )
            val json = JSONObject(body)
            assertEquals(requestId, json.getString("request_id"))
            assertEquals(if (opened) "opened" else "failed", json.getString("outcome"))
            assertEquals(packageName, json.getString("provider"))
            assertEquals(
                capabilityId?.ifBlank { null } ?: "unknown",
                json.getString("intent"),
            )
            assertEquals(query, json.getString("query"))
            assertEquals("user_mapping", json.getString("type"))
        }
    }
}
