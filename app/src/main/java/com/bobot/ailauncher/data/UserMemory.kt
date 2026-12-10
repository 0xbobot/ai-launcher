package com.bobot.ailauncher.data

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar

/**
 * 本机记忆层纯逻辑（智能增强线①，设计稿 §1）：信号、时间窗、偏好参数、
 * 降级/抑制/对账与重复周期推断。全部不碰 Context，JVM 单测锁死；
 * 存储薄壳在 UserMemoryStore。学习只调排序：不藏卡、不改文案、不改截止点。
 */
enum class MemoryBucket { WAKE, MORNING, AFTERNOON, EVENING, SLEEP, NIGHT }

enum class MemorySignal { HANDLED, ENGAGED, FAST_DISMISS, SLOW_DISMISS, IGNORE }

enum class RepeatPeriod { UNKNOWN, DAILY, WEEKLY, MONTHLY }

enum class LearningDecisionKind { NORMAL, DEMOTED, SUPPRESSED }

data class CardPreference(
    val kind: SmartCardKind,
    val bucket: MemoryBucket,
    val handledCount: Int = 0,
    val fastDismissCount: Int = 0,
    val slowDismissCount: Int = 0,
    val ignoreCount: Int = 0,
    val consecutiveNegative: Int = 0,
    val score: Int = 0,
    val demoteUntilMs: Long = 0L,
    val lastSignalMs: Long = 0L,
    val lastHandledMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class ActiveMemoryCard(
    val occurrenceHash: String,
    val scenarioHash: String,
    val kind: SmartCardKind,
    val bucket: MemoryBucket,
    val firstVisibleMs: Long,
    val firstTopMs: Long = 0L,
    val exposureMs: Long = 0L,
    val deadlineMs: Long,
    val windowStartMs: Long = 0L,
    val handled: Boolean = false,
    val engagedCounted: Boolean = false,
    val ignoreCounted: Boolean = false,
    val terminalSignal: Boolean = false,
    val lastSeenMs: Long = firstVisibleMs,
    val isReview: Boolean = false
)

data class MemoryEntity(
    val label: String,
    val kinds: Set<String> = emptySet(),
    val seenDays: List<String> = emptyList(),
    val firstSeenMs: Long = 0L,
    val lastSeenMs: Long = 0L
)

data class RepeatMemory(
    val scenarioKey: String,
    val kind: SmartCardKind,
    val occurrenceDays: List<String> = emptyList(),
    val period: RepeatPeriod = RepeatPeriod.UNKNOWN,
    val periodConfidence: Int = 0,
    val lastSeenMs: Long = 0L,
    val nextExpectedStartMs: Long = 0L,
    val nextExpectedEndMs: Long = 0L
)

data class RepeatInference(
    val period: RepeatPeriod,
    val confidence: Int,
    val nextExpectedStartMs: Long = 0L,
    val nextExpectedEndMs: Long = 0L
)

data class LearningDecision(
    val kind: LearningDecisionKind,
    val score: Int = 0
)

data class ReconcileResult(
    val ignore: List<ActiveMemoryCard> = emptyList(),
    val removeHashes: Set<String> = emptySet(),
    val update: List<ActiveMemoryCard> = emptyList()
)

const val MEMORY_FAST_DISMISS_MS = 10_000L
const val MEMORY_IGNORE_MIN_EXPOSURE_MS = 5_000L
const val MEMORY_SUPPRESS_MS = 7L * 24 * 60 * 60 * 1000

fun isLearningCardKind(kind: SmartCardKind): Boolean = when (kind) {
    SmartCardKind.BILL, SmartCardKind.APPOINTMENT, SmartCardKind.CALENDAR,
    SmartCardKind.MISSED_CALL, SmartCardKind.NOTIFICATION,
    SmartCardKind.DAY_OVERVIEW -> true
    SmartCardKind.GUIDE, SmartCardKind.DEFAULT_LAUNCHER,
    SmartCardKind.UPDATE -> false
}

fun memoryHash(raw: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(raw.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }.take(16)
}

fun normalizeMemoryKeyPart(raw: String?): String =
    raw.orEmpty().trim().replace(Regex("\\s+"), " ").lowercase()

fun billScenarioKey(bank: String): String = "bill:${normalizeMemoryKeyPart(bank)}"

fun appointmentScenarioKey(isCheckup: Boolean, place: String?): String {
    val type = if (isCheckup) "checkup" else "general"
    val placePart = memoryPlaceLabel(place)?.let { memoryHash(it) } ?: "unknown"
    return "appointment:$type:$placePart"
}

fun calendarScenarioKey(
    meetingAppPackage: String?,
    calendarName: String?,
    place: String?
): String = when {
    !meetingAppPackage.isNullOrBlank() ->
        "calendar:meeting:${normalizeMemoryKeyPart(meetingAppPackage)}"
    !calendarName.isNullOrBlank() ->
        "calendar:event:${memoryHash(normalizeMemoryKeyPart(calendarName))}"
    memoryPlaceLabel(place) != null ->
        "calendar:event:${memoryHash(memoryPlaceLabel(place)!!)}"
    else -> "calendar:event:general"
}

fun missedCallScenarioKey(number: String): String =
    "missed_call:${memoryHash(number.filter { it.isDigit() })}"

fun notificationScenarioKey(packageName: String): String =
    "notification:${normalizeMemoryKeyPart(packageName)}"

fun dayOverviewScenarioKey(dayOffset: Int): String =
    if (dayOffset == 0) "day_overview:wake" else "day_overview:sleep"

fun reviewScenarioKey(kind: SmartCardKind, sourcePackage: String): String =
    "review:${kind.name.lowercase()}:${normalizeMemoryKeyPart(sourcePackage)}"

/** 地点清洗：脱敏后去掉占位符，只留场馆/路名；清洗完为空就不记。 */
fun memoryPlaceLabel(raw: String?): String? {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return null
    var cleaned = sanitizeForLlm(text)
    cleaned = cleaned.replace(Regex("\\[[^\\]]*]"), " ")
    cleaned = cleaned.replace("××", " ")
    cleaned = cleaned.replace(Regex("[\\s,，、;；:：|/\\\\-]+"), " ").trim()
    if (cleaned.length < 2) return null
    return cleaned.take(40)
}

private fun minuteOfDayMs(ms: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
}

fun memoryBucket(nowMs: Long, wakeStartMs: Long, wakeEndMs: Long): MemoryBucket {
    if (nowMs in wakeStartMs until wakeEndMs) return MemoryBucket.WAKE
    val minute = minuteOfDayMs(nowMs)
    val wakeStartMinute = minuteOfDayMs(wakeStartMs)
    return when {
        minute >= 21 * 60 + 30 -> MemoryBucket.SLEEP
        minute >= 18 * 60 -> MemoryBucket.EVENING
        minute >= 12 * 60 -> MemoryBucket.AFTERNOON
        nowMs >= wakeEndMs -> MemoryBucket.MORNING
        minute < wakeStartMinute -> MemoryBucket.NIGHT
        else -> MemoryBucket.MORNING
    }
}

fun memoryBucketEndMs(
    nowMs: Long,
    bucket: MemoryBucket,
    wakeStartMs: Long,
    wakeEndMs: Long
): Long {
    val dayStart = startOfDayMs(nowMs)
    return when (bucket) {
        MemoryBucket.WAKE -> wakeEndMs
        MemoryBucket.MORNING -> dayStart + 12 * 3_600_000L
        MemoryBucket.AFTERNOON -> dayStart + 18 * 3_600_000L
        MemoryBucket.EVENING -> dayStart + (21 * 60 + 30) * 60_000L
        MemoryBucket.SLEEP -> dayStart + 24 * 3_600_000L
        MemoryBucket.NIGHT -> wakeStartMs
    }
}

fun classifyDismiss(firstTopMs: Long, exposureMs: Long, nowMs: Long): MemorySignal =
    if (exposureMs < MEMORY_FAST_DISMISS_MS &&
        firstTopMs > 0L && nowMs - firstTopMs < MEMORY_FAST_DISMISS_MS
    ) MemorySignal.FAST_DISMISS else MemorySignal.SLOW_DISMISS

fun updatePreference(
    pref: CardPreference,
    signal: MemorySignal,
    nowMs: Long,
    bucketEndMs: Long
): CardPreference {
    var next = pref.copy(
        lastSignalMs = nowMs,
        updatedAtMs = nowMs,
        score = (pref.score + when (signal) {
            MemorySignal.HANDLED -> 2
            MemorySignal.ENGAGED -> 1
            MemorySignal.FAST_DISMISS -> -2
            MemorySignal.SLOW_DISMISS -> -1
            MemorySignal.IGNORE -> -1
        }).coerceIn(-6, 6)
    )
    next = when (signal) {
        MemorySignal.HANDLED -> next.copy(
            handledCount = pref.handledCount + 1,
            consecutiveNegative = 0,
            demoteUntilMs = 0L,
            lastHandledMs = nowMs
        )
        MemorySignal.ENGAGED -> next.copy(
            consecutiveNegative = 0,
            demoteUntilMs = 0L
        )
        MemorySignal.FAST_DISMISS -> next.copy(
            fastDismissCount = pref.fastDismissCount + 1,
            consecutiveNegative = pref.consecutiveNegative + 1
        )
        MemorySignal.SLOW_DISMISS -> next.copy(
            slowDismissCount = pref.slowDismissCount + 1
        )
        MemorySignal.IGNORE -> next.copy(
            ignoreCount = pref.ignoreCount + 1,
            consecutiveNegative = pref.consecutiveNegative + 1
        )
    }
    if ((signal == MemorySignal.FAST_DISMISS || signal == MemorySignal.IGNORE) &&
        next.consecutiveNegative >= 3
    ) {
        val until = minOf(bucketEndMs, nowMs + 3_600_000L)
        next = next.copy(
            consecutiveNegative = 0,
            demoteUntilMs = if (until > nowMs) until else nowMs + 3_600_000L
        )
    }
    return next
}

fun decayPreference(pref: CardPreference, nowMs: Long): CardPreference {
    if (pref.lastSignalMs <= 0L) return pref
    if (nowMs - pref.lastSignalMs < 30L * 24 * 60 * 60 * 1000) return pref
    return pref.copy(
        score = pref.score / 2,
        consecutiveNegative = 0,
        demoteUntilMs = 0L,
        updatedAtMs = nowMs
    )
}

fun isLearningProtected(card: SmartCard, nowMs: Long): Boolean {
    if (card.pinned || !isLearningCardKind(card.kind)) return true
    if (isInProgress(card.windowStartMs, card.deadlineMs, nowMs)) return true
    val hour = 3_600_000L
    return when (card.kind) {
        SmartCardKind.BILL -> card.deadlineMs - nowMs <= 24 * hour
        SmartCardKind.APPOINTMENT, SmartCardKind.CALENDAR -> {
            val start = if (card.windowStartMs > 0L) card.windowStartMs else card.deadlineMs
            start - nowMs <= 2 * hour
        }
        SmartCardKind.MISSED_CALL, SmartCardKind.NOTIFICATION ->
            card.deadlineMs - nowMs <= 2 * hour
        SmartCardKind.DAY_OVERVIEW -> true
        else -> true
    }
}

fun learningDecision(
    card: SmartCard,
    pref: CardPreference?,
    suppressUntilMs: Long,
    nowMs: Long
): LearningDecision {
    if (!isLearningCardKind(card.kind) || card.scenarioKey.isBlank() ||
        card.occurrenceKey.isBlank()
    ) return LearningDecision(LearningDecisionKind.NORMAL)
    val score = pref?.score ?: 0
    val protectedCard = isLearningProtected(card, nowMs)
    if (!protectedCard && card.kind != SmartCardKind.DAY_OVERVIEW &&
        suppressUntilMs > nowMs
    ) return LearningDecision(LearningDecisionKind.SUPPRESSED, score)
    if (!protectedCard && card.kind != SmartCardKind.DAY_OVERVIEW &&
        pref != null && pref.demoteUntilMs > nowMs
    ) return LearningDecision(LearningDecisionKind.DEMOTED, score)
    return LearningDecision(LearningDecisionKind.NORMAL, score)
}

private fun scoreTier(score: Int): Int = when {
    score >= 3 -> 2
    score <= -3 -> -2
    else -> 0
}

/**
 * 应用学习决策：精确抑制只滤同一事项；降级排到正常卡之后、旧沉底组之前；
 * 分数只作粗档微调（差 1 不翻转现行顺序）。空决策时与现状逐项一致。
 */
fun applyLearningDecisions(
    cards: List<SmartCard>,
    decisions: Map<String, LearningDecision>,
    skippedIds: List<String> = emptyList()
): List<SmartCard> {
    if (decisions.isEmpty()) return cards
    val alive = cards.filter {
        decisions[it.id]?.kind != LearningDecisionKind.SUPPRESSED
    }
    val skipped = skippedIds.toSet()
    val (sunk, fresh) = alive.partition { it.id in skipped }
    val (demoted, normal) = fresh.partition {
        decisions[it.id]?.kind == LearningDecisionKind.DEMOTED
    }
    val normalSorted = normal.withIndex()
        .sortedWith(
            compareByDescending<IndexedValue<SmartCard>> {
                scoreTier(decisions[it.value.id]?.score ?: 0)
            }.thenBy { it.index }
        ).map { it.value }
    return normalSorted + demoted + sunk
}

fun reconcileActiveCards(
    active: List<ActiveMemoryCard>,
    candidateOccurrenceHashes: Set<String>,
    nowMs: Long,
    morningThresholdMs: Long
): ReconcileResult {
    val ignore = mutableListOf<ActiveMemoryCard>()
    val remove = mutableSetOf<String>()
    val update = mutableListOf<ActiveMemoryCard>()
    for (card in active) {
        when {
            card.terminalSignal || card.handled -> {
                // 已处理/已摘的账本留到截止点：时间段内保留的卡之后再摘，
                // 不能把已处理学成负信号；来源消失或过期后才清。
                if (card.deadlineMs in 1 until nowMs ||
                    card.occurrenceHash !in candidateOccurrenceHashes
                ) remove += card.occurrenceHash
            }
            card.deadlineMs in 1 until nowMs -> {
                if (!card.ignoreCounted && card.firstTopMs > 0L &&
                    card.exposureMs >= MEMORY_IGNORE_MIN_EXPOSURE_MS
                ) ignore += card
                remove += card.occurrenceHash
            }
            card.occurrenceHash !in candidateOccurrenceHashes -> {
                // 来源提前消失（通知被清/权限被撤/事件被删）：中性清理，不罚。
                remove += card.occurrenceHash
            }
            (card.isReview || card.kind == SmartCardKind.DAY_OVERVIEW) &&
                !card.ignoreCounted && card.firstTopMs > 0L &&
                card.exposureMs >= MEMORY_IGNORE_MIN_EXPOSURE_MS &&
                card.firstVisibleMs < morningThresholdMs &&
                nowMs >= morningThresholdMs -> {
                ignore += card
                update += card.copy(ignoreCounted = true, lastSeenMs = nowMs)
            }
        }
    }
    return ReconcileResult(ignore, remove, update)
}

fun inferRepeatPeriod(occurrenceDays: List<String>): RepeatInference {
    val formatter = DateTimeFormatter.ofPattern("yyyyMMdd")
    val dates = occurrenceDays.mapNotNull {
        runCatching { LocalDate.parse(it, formatter) }.getOrNull()
    }.distinct().sorted()
    if (dates.size < 3) return RepeatInference(RepeatPeriod.UNKNOWN, 0)
    val intervals = dates.zipWithNext { a, b ->
        (b.toEpochDay() - a.toEpochDay()).toInt()
    }
    fun classify(days: Int): RepeatPeriod = when (days) {
        1 -> RepeatPeriod.DAILY
        in 6..8 -> RepeatPeriod.WEEKLY
        in 27..32 -> RepeatPeriod.MONTHLY
        else -> RepeatPeriod.UNKNOWN
    }
    val classes = intervals.map { classify(it) }
    val best = classes.filter { it != RepeatPeriod.UNKNOWN }
        .groupingBy { it }.eachCount().maxByOrNull { it.value }
        ?: return RepeatInference(RepeatPeriod.UNKNOWN, 0)
    if (best.value < 2 || best.value < intervals.size - 1) {
        return RepeatInference(RepeatPeriod.UNKNOWN, 0)
    }
    val stepDays = when (best.key) {
        RepeatPeriod.DAILY -> 1L
        RepeatPeriod.WEEKLY -> 7L
        RepeatPeriod.MONTHLY -> 30L
        RepeatPeriod.UNKNOWN -> 0L
    }
    val zone = ZoneId.systemDefault()
    val next = dates.last().plusDays(stepDays)
    val start = next.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val end = next.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()
    return RepeatInference(best.key, best.value, start, end)
}

// ---------- JSON 编解码（损坏/缺字段/未知枚举回落 null，单条丢弃） ----------

fun preferenceToJson(p: CardPreference): String = JSONObject().apply {
    put("kind", p.kind.name); put("bucket", p.bucket.name)
    put("handled", p.handledCount); put("fast", p.fastDismissCount)
    put("slow", p.slowDismissCount); put("ignore", p.ignoreCount)
    put("consec", p.consecutiveNegative); put("score", p.score)
    put("demoteUntil", p.demoteUntilMs); put("lastSignal", p.lastSignalMs)
    put("lastHandled", p.lastHandledMs); put("updatedAt", p.updatedAtMs)
}.toString()

fun preferenceFromJson(raw: String?): CardPreference? = try {
    val o = JSONObject(raw ?: return null)
    CardPreference(
        kind = SmartCardKind.valueOf(o.getString("kind")),
        bucket = MemoryBucket.valueOf(o.getString("bucket")),
        handledCount = o.optInt("handled"), fastDismissCount = o.optInt("fast"),
        slowDismissCount = o.optInt("slow"), ignoreCount = o.optInt("ignore"),
        consecutiveNegative = o.optInt("consec"), score = o.optInt("score"),
        demoteUntilMs = o.optLong("demoteUntil"),
        lastSignalMs = o.optLong("lastSignal"),
        lastHandledMs = o.optLong("lastHandled"),
        updatedAtMs = o.optLong("updatedAt")
    )
} catch (_: Exception) { null }

fun activeCardToJson(a: ActiveMemoryCard): String = JSONObject().apply {
    put("occ", a.occurrenceHash); put("scenario", a.scenarioHash)
    put("kind", a.kind.name); put("bucket", a.bucket.name)
    put("firstVisible", a.firstVisibleMs); put("firstTop", a.firstTopMs)
    put("exposure", a.exposureMs); put("deadline", a.deadlineMs)
    put("windowStart", a.windowStartMs); put("handled", a.handled)
    put("engaged", a.engagedCounted); put("ignoreCounted", a.ignoreCounted)
    put("terminal", a.terminalSignal); put("lastSeen", a.lastSeenMs)
    put("review", a.isReview)
}.toString()

fun activeCardFromJson(raw: String?): ActiveMemoryCard? = try {
    val o = JSONObject(raw ?: return null)
    val occ = o.optString("occ")
    if (occ.isEmpty()) null else ActiveMemoryCard(
        occurrenceHash = occ,
        scenarioHash = o.optString("scenario"),
        kind = SmartCardKind.valueOf(o.getString("kind")),
        bucket = MemoryBucket.valueOf(o.getString("bucket")),
        firstVisibleMs = o.optLong("firstVisible"),
        firstTopMs = o.optLong("firstTop"),
        exposureMs = o.optLong("exposure"),
        deadlineMs = o.optLong("deadline"),
        windowStartMs = o.optLong("windowStart"),
        handled = o.optBoolean("handled"),
        engagedCounted = o.optBoolean("engaged"),
        ignoreCounted = o.optBoolean("ignoreCounted"),
        terminalSignal = o.optBoolean("terminal"),
        lastSeenMs = o.optLong("lastSeen"),
        isReview = o.optBoolean("review")
    )
} catch (_: Exception) { null }

fun memoryEntityToJson(e: MemoryEntity): String = JSONObject().apply {
    put("label", e.label)
    put("kinds", JSONArray(e.kinds.toList()))
    put("seenDays", JSONArray(e.seenDays))
    put("firstSeen", e.firstSeenMs); put("lastSeen", e.lastSeenMs)
}.toString()

fun memoryEntityFromJson(raw: String?): MemoryEntity? = try {
    val o = JSONObject(raw ?: return null)
    val label = o.optString("label")
    if (label.isEmpty()) null else MemoryEntity(
        label = label,
        kinds = o.optJSONArray("kinds")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).ifEmpty { null } }.toSet()
        } ?: emptySet(),
        seenDays = o.optJSONArray("seenDays")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).ifEmpty { null } }
        } ?: emptyList(),
        firstSeenMs = o.optLong("firstSeen"),
        lastSeenMs = o.optLong("lastSeen")
    )
} catch (_: Exception) { null }

fun repeatMemoryToJson(r: RepeatMemory): String = JSONObject().apply {
    put("scenario", r.scenarioKey); put("kind", r.kind.name)
    put("days", JSONArray(r.occurrenceDays))
    put("period", r.period.name); put("confidence", r.periodConfidence)
    put("lastSeen", r.lastSeenMs)
    put("nextStart", r.nextExpectedStartMs); put("nextEnd", r.nextExpectedEndMs)
}.toString()

fun repeatMemoryFromJson(raw: String?): RepeatMemory? = try {
    val o = JSONObject(raw ?: return null)
    RepeatMemory(
        scenarioKey = o.optString("scenario"),
        kind = SmartCardKind.valueOf(o.getString("kind")),
        occurrenceDays = o.optJSONArray("days")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).ifEmpty { null } }
        } ?: emptyList(),
        period = runCatching {
            RepeatPeriod.valueOf(o.optString("period", "UNKNOWN"))
        }.getOrDefault(RepeatPeriod.UNKNOWN),
        periodConfidence = o.optInt("confidence"),
        lastSeenMs = o.optLong("lastSeen"),
        nextExpectedStartMs = o.optLong("nextStart"),
        nextExpectedEndMs = o.optLong("nextEnd")
    )
} catch (_: Exception) { null }
