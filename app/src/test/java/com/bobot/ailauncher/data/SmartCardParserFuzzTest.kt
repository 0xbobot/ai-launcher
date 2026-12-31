package com.bobot.ailauncher.data

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import kotlin.random.Random

/**
 * 智能卡片短信解析入口的模糊测试（每日循环 2026-12-31 任务项②）：
 * 短信正文不可信，解析层契约是「坏输入降级为 null，永不抛异常，
 * 解析出的金额/日期/时间有界」。固定种子确定性变异，CI 可复现。
 */
class SmartCardParserFuzzTest {

    // 2026-11-05 15:00，与 SmartCardParserTest 锚点同一时刻
    private val now: Long = Calendar.getInstance().apply {
        set(2026, 10, 5, 15, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val seeds = listOf(
        "中信银行：您尾号 7072 的信用卡本期应还 ¥2,057.47，请于 11 月 7 日前还款",
        "截至11月04日仍需还款2057.47元，最后还款日11月07日",
        "体检预约：11 月 6 日 08:00–09:00，深圳第一健康鼎和分院四楼，订单已支付",
        "挂号成功：明天 09:30，市人民医院门诊三楼",
        "应还 ¥999999999999999999.99，请于 11 月 7 日前还款",
        "预约 13 月 40 日 25:99，中心大厦",
        "验证码 123456，还款 ¥100.00，11 月 7 日",
        "",
    )

    private fun mutations(random: Random): List<String> {
        val out = mutableListOf<String>()
        for (seed in seeds) {
            out += seed
            repeat(40) { out += seed.take(random.nextInt(seed.length + 1)) }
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
                                "0123456789月日:：¥元,.，。-– ".random(random)
                        }
                        else -> chars.add(
                            random.nextInt(chars.size + 1),
                            "0123456789月日¥元 ".random(random),
                        )
                    }
                }
                out += chars.joinToString("")
            }
        }
        repeat(200) {
            val len = random.nextInt(0, 60)
            out += buildString {
                repeat(len) { append("还款应还预约体检0123456789月日:¥元，。 ".random(random)) }
            }
        }
        return out
    }

    @Test
    fun mutatedSms_neverThrowsAndResultsBounded() {
        val inputs = mutations(Random(20261231))
        assertTrue("变异样本太少：${inputs.size}", inputs.size > 1000)
        for (text in inputs) {
            val bill = parseBillSms(text, "中信银行", now)
            if (bill != null) {
                assertTrue("金额为负：$text -> ${bill.amountFen}", bill.amountFen >= 0)
                assertTrue("金额文本异常：${bill.amountText}", bill.amountText.startsWith("¥"))
                assertTrue("到期日已过：$text", bill.dueDayEndMs >= now)
                assertTrue(
                    "到期日太远：$text",
                    bill.dueDayEndMs - now <= 47L * 24 * 60 * 60 * 1000,
                )
            }
            val appt = parseAppointmentSms(text, now)
            if (appt != null) {
                assertTrue("开始分钟越界：${appt.startMin}", appt.startMin in 0..1439)
                assertTrue(
                    "结束分钟越界：${appt.endMin}",
                    appt.endMin == null || appt.endMin in 0..1439,
                )
            }
            if (isVerificationCodeSms(text)) {
                assertNull("验证码短信成了账单卡：$text", bill)
                assertNull("验证码短信成了预约卡：$text", appt)
            }
            // 关键词判定同样不许抛
            isDeliveryOrTravelNotification(text, text)
        }
    }

    @Test
    fun absurdAmount_doesNotOverflowIntoNegative() {
        // 18 位金额乘 100 溢出 Long：修复前 amountFen 为负、金额文本乱码
        assertNull(
            parseBillSms(
                "应还 ¥999999999999999999.99，请于 11 月 7 日前还款",
                "中信银行",
                now,
            ),
        )
    }
}
