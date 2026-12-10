package com.bobot.ailauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** 线①本机记忆纯逻辑单测：时间窗、场景键、信号、降级/保护/抑制/对账。 */
class UserMemoryTest {

    private fun ms(day: Int, hour: Int, min: Int = 0): Long =
        Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, day, hour, min, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private val wakeStart = ms(10, 6, 30)
    private val wakeEnd = ms(10, 8, 30)

    private fun card(
        id: String,
        kind: SmartCardKind = SmartCardKind.NOTIFICATION,
        deadlineMs: Long = ms(10, 23),
        windowStartMs: Long = 0L,
        pinned: Boolean = false
    ) = SmartCard(
        id = id, kind = kind, sourceLabel = "通知", fact = "事实",
        prep = null, actionLabel = "打开看看",
        sortMs = deadlineMs, deadlineMs = deadlineMs,
        action = SmartCardAction.LaunchApp("com.example"),
        sourceKey = id, windowStartMs = windowStartMs, pinned = pinned,
        scenarioKey = "notification:com.example", occurrenceKey = "occ-$id"
    )

    @Test
    fun bucketBoundaries() {
        assertEquals(MemoryBucket.NIGHT, memoryBucket(ms(10, 3), wakeStart, wakeEnd))
        assertEquals(MemoryBucket.WAKE, memoryBucket(ms(10, 7), wakeStart, wakeEnd))
        assertEquals(MemoryBucket.MORNING, memoryBucket(ms(10, 9), wakeStart, wakeEnd))
        assertEquals(MemoryBucket.AFTERNOON, memoryBucket(ms(10, 12), wakeStart, wakeEnd))
        assertEquals(MemoryBucket.EVENING, memoryBucket(ms(10, 18), wakeStart, wakeEnd))
        assertEquals(MemoryBucket.SLEEP, memoryBucket(ms(10, 21, 30), wakeStart, wakeEnd))
    }

    @Test
    fun scenarioKeysAcrossOccurrences() {
        assertEquals(billScenarioKey("中信银行"), billScenarioKey(" 中信银行 "))
        assertEquals(
            calendarScenarioKey("com.ss.android.lark", "工作", null),
            calendarScenarioKey("com.ss.android.lark", "别的", "某地")
        )
        assertTrue(missedCallScenarioKey("13800001111").startsWith("missed_call:"))
        assertTrue(!missedCallScenarioKey("13800001111").contains("13800001111"))
        assertEquals("day_overview:wake", dayOverviewScenarioKey(0))
        assertEquals("day_overview:sleep", dayOverviewScenarioKey(1))
    }

    @Test
    fun placeLabelMasksUnitKeepsVenue() {
        val label = memoryPlaceLabel("深圳市南山区科技园 1 栋 2 单元 301 室")
        assertTrue(label == null || !label.contains("301"))
        assertNull(memoryPlaceLabel("13800001111"))
        assertNull(memoryPlaceLabel(null))
        assertTrue(memoryPlaceLabel("市人民医院体检中心")!!.contains("体检中心"))
    }

    @Test
    fun classifyDismissNeedsBothConditions() {
        val now = ms(10, 10)
        assertEquals(
            MemorySignal.FAST_DISMISS,
            classifyDismiss(now - 3_000, 3_000, now)
        )
        assertEquals(
            MemorySignal.SLOW_DISMISS,
            classifyDismiss(now - 20_000, 20_000, now)
        )
        // 曝光落账丢失（累计少）但首次顶卡已久：不误判快摘。
        assertEquals(
            MemorySignal.SLOW_DISMISS,
            classifyDismiss(now - 60_000, 1_000, now)
        )
        assertEquals(MemorySignal.SLOW_DISMISS, classifyDismiss(0L, 0L, now))
    }

    @Test
    fun threeNegativesDemoteWithinWindowOnly() {
        var pref = CardPreference(SmartCardKind.NOTIFICATION, MemoryBucket.AFTERNOON)
        val now = ms(10, 15)
        val end = memoryBucketEndMs(now, MemoryBucket.AFTERNOON, wakeStart, wakeEnd)
        repeat(2) { pref = updatePreference(pref, MemorySignal.FAST_DISMISS, now, end) }
        assertEquals(0L, pref.demoteUntilMs)
        pref = updatePreference(pref, MemorySignal.IGNORE, now, end)
        assertTrue(pref.demoteUntilMs in (now + 1)..(now + 3_600_000L))
        assertEquals(0, pref.consecutiveNegative)
        // 处理一次立即恢复。
        pref = updatePreference(pref, MemorySignal.HANDLED, now, end)
        assertEquals(0L, pref.demoteUntilMs)
        assertEquals(0, pref.consecutiveNegative)
    }

    @Test
    fun slowDismissDoesNotTriggerDemotion() {
        var pref = CardPreference(SmartCardKind.NOTIFICATION, MemoryBucket.MORNING)
        val now = ms(10, 9)
        val end = memoryBucketEndMs(now, MemoryBucket.MORNING, wakeStart, wakeEnd)
        repeat(5) { pref = updatePreference(pref, MemorySignal.SLOW_DISMISS, now, end) }
        assertEquals(0L, pref.demoteUntilMs)
        assertEquals(0, pref.consecutiveNegative)
        assertEquals(5, pref.slowDismissCount)
    }

    @Test
    fun protectedCardsNeverDemoteOrSuppress() {
        val now = ms(10, 15)
        val demoted = CardPreference(
            SmartCardKind.BILL, MemoryBucket.AFTERNOON,
            demoteUntilMs = now + 3_600_000L, score = -4
        )
        // 账单截止 12 小时内：受保护。
        val bill = card("b", SmartCardKind.BILL, deadlineMs = ms(11, 3))
        assertEquals(
            LearningDecisionKind.NORMAL,
            learningDecision(bill, demoted, now + MEMORY_SUPPRESS_MS, now).kind
        )
        // 会议开始 1 小时内：受保护。
        val meeting = card(
            "m", SmartCardKind.CALENDAR,
            deadlineMs = ms(10, 17), windowStartMs = ms(10, 16)
        )
        assertTrue(isLearningProtected(meeting, now))
        // 置顶与非学习卡种受保护。
        assertTrue(isLearningProtected(card("p", pinned = true), now))
        assertTrue(isLearningProtected(card("g", SmartCardKind.GUIDE), now))
    }

    @Test
    fun demotionAndSuppressionApplyToUnprotected() {
        val now = ms(10, 15)
        val c = card("n", deadlineMs = ms(11, 15))
        val pref = CardPreference(
            SmartCardKind.NOTIFICATION, MemoryBucket.AFTERNOON,
            demoteUntilMs = now + 3_600_000L
        )
        assertEquals(
            LearningDecisionKind.DEMOTED,
            learningDecision(c, pref, 0L, now).kind
        )
        assertEquals(
            LearningDecisionKind.SUPPRESSED,
            learningDecision(c, null, now + MEMORY_SUPPRESS_MS, now).kind
        )
        // 一览卡不抑制、不降级。
        val overview = card("o", SmartCardKind.DAY_OVERVIEW)
        assertEquals(
            LearningDecisionKind.NORMAL,
            learningDecision(overview, pref, now + MEMORY_SUPPRESS_MS, now).kind
        )
    }

    @Test
    fun applyDecisionsOrdersDemotedBeforeSunkAndKeepsSingle() {
        val a = card("a"); val b = card("b"); val c = card("c")
        val decisions = mapOf(
            "a" to LearningDecision(LearningDecisionKind.DEMOTED, -4),
            "b" to LearningDecision(LearningDecisionKind.NORMAL, 0),
            "c" to LearningDecision(LearningDecisionKind.NORMAL, 0)
        )
        assertEquals(
            listOf("b", "a", "c"),
            applyLearningDecisions(listOf(a, b, c), decisions, listOf("c"))
                .map { it.id }
        )
        // 只有降级卡时照常显示。
        assertEquals(
            listOf("a"),
            applyLearningDecisions(listOf(a), decisions).map { it.id }
        )
        // 空决策与现状逐项一致。
        assertEquals(
            listOf("a", "b"),
            applyLearningDecisions(listOf(a, b), emptyMap()).map { it.id }
        )
    }

    @Test
    fun scoreMicroAdjustDoesNotFlipOnDiffOne() {
        val a = card("a"); val b = card("b")
        val decisions = mapOf(
            "a" to LearningDecision(LearningDecisionKind.NORMAL, 0),
            "b" to LearningDecision(LearningDecisionKind.NORMAL, 1)
        )
        assertEquals(
            listOf("a", "b"),
            applyLearningDecisions(listOf(a, b), decisions).map { it.id }
        )
    }

    private fun active(
        hash: String,
        deadlineMs: Long,
        exposureMs: Long = 6_000,
        firstTopMs: Long = ms(10, 9),
        handled: Boolean = false,
        isReview: Boolean = false,
        kind: SmartCardKind = SmartCardKind.NOTIFICATION
    ) = ActiveMemoryCard(
        occurrenceHash = hash, scenarioHash = "s", kind = kind,
        bucket = MemoryBucket.MORNING, firstVisibleMs = ms(10, 9),
        firstTopMs = firstTopMs, exposureMs = exposureMs,
        deadlineMs = deadlineMs, handled = handled, isReview = isReview
    )

    @Test
    fun reconcileIgnoreOnlyWhenReallySeen() {
        val now = ms(10, 15)
        val seen = active("seen", deadlineMs = ms(10, 14))
        val unseen = active("unseen", deadlineMs = ms(10, 14), exposureMs = 0, firstTopMs = 0)
        val handled = active("handled", deadlineMs = ms(10, 14), handled = true)
        val goneEarly = active("gone", deadlineMs = ms(11, 15))
        val result = reconcileActiveCards(
            listOf(seen, unseen, handled, goneEarly),
            candidateOccurrenceHashes = setOf("seen", "unseen", "handled"),
            nowMs = now,
            morningThresholdMs = wakeStart
        )
        assertEquals(listOf("seen"), result.ignore.map { it.occurrenceHash })
        assertTrue("gone" in result.removeHashes)
        // 重复对账不重复记：ignoreCounted 后不再记。
        val again = reconcileActiveCards(
            listOf(seen.copy(ignoreCounted = true)),
            setOf("seen"), now, wakeStart
        )
        assertTrue(again.ignore.isEmpty())
    }

    @Test
    fun reconcileReviewLeftToMorningCountsOnce() {
        val review = active(
            "r", deadlineMs = ms(12, 21), isReview = true
        ).copy(firstVisibleMs = ms(9, 21, 40))
        val result = reconcileActiveCards(
            listOf(review), setOf("r"), ms(10, 9), wakeStart
        )
        assertEquals(1, result.ignore.size)
        assertEquals(1, result.update.size)
        assertTrue(result.update[0].ignoreCounted)
    }

    @Test
    fun repeatInferenceWeeklyMonthlyUnknown() {
        assertEquals(
            RepeatPeriod.WEEKLY,
            inferRepeatPeriod(
                listOf("20261102", "20261109", "20261116", "20261123")
            ).period
        )
        assertEquals(
            RepeatPeriod.MONTHLY,
            inferRepeatPeriod(
                listOf("20260905", "20261005", "20261105", "20261205")
            ).period
        )
        assertEquals(
            RepeatPeriod.UNKNOWN,
            inferRepeatPeriod(listOf("20261201", "20261203")).period
        )
        // 同一事项多日不重复计数（去重后样本不足）。
        assertEquals(
            RepeatPeriod.UNKNOWN,
            inferRepeatPeriod(listOf("20261201", "20261201", "20261208")).period
        )
    }

    @Test
    fun sleepWindowMinutesFallbackAndMedian() {
        assertEquals(21 * 60 + 30 to 24 * 60, WakeWindowStore.sleepWindowMinutes(emptyList()))
        val samples = listOf(1380, 1390, 1400, 1395, 1385, 1405, 1392)
        val (start, end) = WakeWindowStore.sleepWindowMinutes(samples)
        assertEquals(24 * 60, end)
        assertTrue(start in 1300..1400)
        // 跨午夜样本（0:30 记 1470）中心钳制不跳变。
        val late = listOf(1470, 1460, 1480, 1475, 1465, 1472, 1468)
        assertTrue(WakeWindowStore.sleepWindowMinutes(late).first >= 20 * 60)
    }

    @Test
    fun jsonRoundTripAndCorruptionFallback() {
        val pref = CardPreference(
            SmartCardKind.BILL, MemoryBucket.EVENING,
            handledCount = 2, score = 3, demoteUntilMs = 123L
        )
        assertEquals(pref, preferenceFromJson(preferenceToJson(pref)))
        assertNull(preferenceFromJson("not json"))
        assertNull(preferenceFromJson(null))
        assertNull(activeCardFromJson("{}"))
        val entity = MemoryEntity("某医院", setOf("APPOINTMENT"), listOf("20261210"), 1L, 2L)
        assertEquals(entity, memoryEntityFromJson(memoryEntityToJson(entity)))
    }
}
