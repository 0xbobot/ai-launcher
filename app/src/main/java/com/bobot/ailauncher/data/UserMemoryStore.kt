package com.bobot.ailauncher.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/**
 * 本机记忆层存储（智能增强线①）：独立 user_memory 文件，前缀键组织，
 * 沿用现行 SharedPreferences＋org.json 范式。只存结构化事实与计数，
 * 不存原文/号码/金额原样；人名与清洗后地点只在本机，不进日志、不进模型。
 * 下一步校准只预留 nextstep_ 键空间，线①不读、不写、不出 UI。
 */
object UserMemoryStore {
    private const val PREFS = "user_memory"
    private const val KEY_SCHEMA = "meta_schema_version"
    private const val KEY_ENABLED = "meta_enabled"
    private const val KEY_LAST_MAINTENANCE = "meta_last_maintenance_date"
    private const val DAY_MS = 24L * 60 * 60 * 1000

    private val lock = Any()

    data class LearningSnapshot(
        val preferences: Map<Pair<SmartCardKind, MemoryBucket>, CardPreference>,
        val suppressUntilByOccurrenceHash: Map<String, Long>
    )

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = isEnabled(prefs(context))

    internal fun isEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        synchronized(lock) {
            prefs(context).edit()
                .putInt(KEY_SCHEMA, 1)
                .putBoolean(KEY_ENABLED, enabled)
                .apply()
        }
    }

    /**
     * 清除本机习惯和结构化记忆。
     *
     * 这是隐私中心的可逆性边界：只清除 user_memory 中的习惯条目，不触碰系统通知、日历、短信
     * 权限，也不删除用户配置的模型 Key。下次产生新卡片时记忆会重新开始累计。
     */
    fun clear(context: Context) {
        synchronized(lock) {
            val store = prefs(context)
            val enabled = store.getBoolean(KEY_ENABLED, true)
            store.edit()
                .clear()
                .putInt(KEY_SCHEMA, 1)
                .putBoolean(KEY_ENABLED, enabled)
                .apply()
        }
    }

    internal fun snapshot(
        prefs: SharedPreferences,
        nowMs: Long
    ): LearningSnapshot? {
        if (!isEnabled(prefs)) return null
        val preferences = mutableMapOf<Pair<SmartCardKind, MemoryBucket>, CardPreference>()
        val suppress = mutableMapOf<String, Long>()
        for ((key, value) in prefs.all) {
            when {
                key.startsWith("pref_") && value is String ->
                    preferenceFromJson(value)?.let {
                        preferences[it.kind to it.bucket] = it
                    }
                key.startsWith("suppress_") && value is Long && value > nowMs ->
                    suppress[key.removePrefix("suppress_")] = value
            }
        }
        return LearningSnapshot(preferences, suppress)
    }

    fun snapshot(context: Context, nowMs: Long): LearningSnapshot? =
        synchronized(lock) { snapshot(prefs(context), nowMs) }

    private fun prefKey(kind: SmartCardKind, bucket: MemoryBucket): String =
        "pref_${kind.name}_${bucket.name}"

    private fun activeKey(occurrenceHash: String): String = "active_$occurrenceHash"

    private fun loadActive(
        prefs: SharedPreferences,
        occurrenceHash: String
    ): ActiveMemoryCard? =
        activeCardFromJson(prefs.getString(activeKey(occurrenceHash), null))

    private fun allActive(prefs: SharedPreferences): List<ActiveMemoryCard> =
        prefs.all.entries
            .filter { it.key.startsWith("active_") && it.value is String }
            .mapNotNull { activeCardFromJson(it.value as String) }

    private fun bumpStat(
        editor: SharedPreferences.Editor,
        prefs: SharedPreferences,
        nowMs: Long,
        field: String
    ) {
        val key = "stats_" + dateKeyOf(nowMs)
        val obj = try {
            JSONObject(prefs.getString(key, null) ?: "{}")
        } catch (_: Exception) {
            JSONObject()
        }
        obj.put(field, obj.optInt(field) + 1)
        editor.putString(key, obj.toString())
    }

    private fun observeEntity(
        editor: SharedPreferences.Editor,
        prefs: SharedPreferences,
        prefix: String,
        label: String,
        kind: SmartCardKind,
        nowMs: Long
    ) {
        val key = prefix + memoryHash(normalizeMemoryKeyPart(label))
        val old = memoryEntityFromJson(prefs.getString(key, null))
        val today = dateKeyOf(nowMs)
        val days = ((old?.seenDays ?: emptyList()) + today)
            .distinct().takeLast(12)
        val entity = MemoryEntity(
            label = old?.label ?: label,
            kinds = (old?.kinds ?: emptySet()) + kind.name,
            seenDays = days,
            firstSeenMs = old?.firstSeenMs?.takeIf { it > 0L } ?: nowMs,
            lastSeenMs = nowMs
        )
        editor.putString(key, memoryEntityToJson(entity))
    }

    private fun observeRepeat(
        editor: SharedPreferences.Editor,
        prefs: SharedPreferences,
        card: SmartCard,
        nowMs: Long
    ) {
        val key = "repeat_" + memoryHash(card.scenarioKey)
        val old = repeatMemoryFromJson(prefs.getString(key, null))
        val today = dateKeyOf(nowMs)
        val days = ((old?.occurrenceDays ?: emptyList()) + today)
            .distinct().sorted().takeLast(12)
        val inference = inferRepeatPeriod(days)
        val repeat = RepeatMemory(
            scenarioKey = card.scenarioKey,
            kind = card.kind,
            occurrenceDays = days,
            period = inference.period,
            periodConfidence = inference.confidence,
            lastSeenMs = nowMs,
            nextExpectedStartMs = inference.nextExpectedStartMs,
            nextExpectedEndMs = inference.nextExpectedEndMs
        )
        editor.putString(key, repeatMemoryToJson(repeat))
    }

    /**
     * 观察新进可见列表的卡：同一事项只记一次（活跃账本去重），
     * 联系人/地点/重复事项按不同日期累计，不被分钟 refresh 刷假。
     */
    internal fun observeVisible(
        prefs: SharedPreferences,
        cards: List<SmartCard>,
        nowMs: Long,
        wakeStartMs: Long,
        wakeEndMs: Long
    ) {
        if (!isEnabled(prefs)) return
        val editor = prefs.edit()
        editor.putInt(KEY_SCHEMA, 1)
        var changed = false
        for (card in cards) {
            if (!isLearningCardKind(card.kind) || card.scenarioKey.isBlank() ||
                card.occurrenceKey.isBlank()
            ) continue
            val occHash = memoryHash(card.occurrenceKey)
            val existing = loadActive(prefs, occHash)
            if (existing == null) {
                val active = ActiveMemoryCard(
                    occurrenceHash = occHash,
                    scenarioHash = memoryHash(card.scenarioKey),
                    kind = card.kind,
                    bucket = memoryBucket(nowMs, wakeStartMs, wakeEndMs),
                    firstVisibleMs = nowMs,
                    deadlineMs = card.deadlineMs,
                    windowStartMs = card.windowStartMs,
                    lastSeenMs = nowMs,
                    isReview = card.scenarioKey.startsWith("review:")
                )
                editor.putString(activeKey(occHash), activeCardToJson(active))
                card.memoryContactLabel?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    observeEntity(editor, prefs, "contact_", it, card.kind, nowMs)
                }
                memoryPlaceLabel(card.memoryPlaceLabel)?.let {
                    observeEntity(editor, prefs, "place_", it, card.kind, nowMs)
                }
                observeRepeat(editor, prefs, card, nowMs)
                changed = true
            } else if (existing.deadlineMs != card.deadlineMs ||
                existing.windowStartMs != card.windowStartMs
            ) {
                editor.putString(
                    activeKey(occHash),
                    activeCardToJson(
                        existing.copy(
                            deadlineMs = card.deadlineMs,
                            windowStartMs = card.windowStartMs,
                            lastSeenMs = nowMs
                        )
                    )
                )
                changed = true
            }
        }
        if (changed) editor.apply()
    }

    fun observeVisible(
        context: Context,
        cards: List<SmartCard>,
        nowMs: Long,
        wakeStartMs: Long,
        wakeEndMs: Long
    ) {
        synchronized(lock) {
            runCatching {
                observeVisible(prefs(context), cards, nowMs, wakeStartMs, wakeEndMs)
            }
        }
    }

    /** 顶卡曝光落账：只认 settled 顶卡的前台累计，首次顶卡记一次曝光统计。 */
    internal fun recordTopExposure(
        prefs: SharedPreferences,
        card: SmartCard,
        exposureDeltaMs: Long,
        firstTopMs: Long,
        nowMs: Long,
        wakeStartMs: Long,
        wakeEndMs: Long
    ) {
        if (!isEnabled(prefs) || !isLearningCardKind(card.kind) ||
            card.occurrenceKey.isBlank()
        ) return
        val occHash = memoryHash(card.occurrenceKey)
        val existing = loadActive(prefs, occHash) ?: ActiveMemoryCard(
            occurrenceHash = occHash,
            scenarioHash = memoryHash(card.scenarioKey),
            kind = card.kind,
            bucket = memoryBucket(firstTopMs, wakeStartMs, wakeEndMs),
            firstVisibleMs = firstTopMs,
            deadlineMs = card.deadlineMs,
            windowStartMs = card.windowStartMs,
            lastSeenMs = nowMs,
            isReview = card.scenarioKey.startsWith("review:")
        )
        val firstTime = existing.firstTopMs == 0L
        val updated = existing.copy(
            bucket = if (firstTime) {
                memoryBucket(firstTopMs, wakeStartMs, wakeEndMs)
            } else existing.bucket,
            firstTopMs = if (firstTime) firstTopMs else existing.firstTopMs,
            exposureMs = existing.exposureMs + exposureDeltaMs.coerceAtLeast(0L),
            deadlineMs = card.deadlineMs,
            windowStartMs = card.windowStartMs,
            lastSeenMs = nowMs
        )
        val editor = prefs.edit()
            .putString(activeKey(occHash), activeCardToJson(updated))
        if (firstTime) bumpStat(editor, prefs, nowMs, "exposure")
        editor.apply()
    }

    fun recordTopExposure(
        context: Context,
        card: SmartCard,
        exposureDeltaMs: Long,
        firstTopMs: Long,
        nowMs: Long,
        wakeStartMs: Long,
        wakeEndMs: Long
    ) {
        synchronized(lock) {
            runCatching {
                recordTopExposure(
                    prefs(context), card, exposureDeltaMs, firstTopMs,
                    nowMs, wakeStartMs, wakeEndMs
                )
            }
        }
    }

    internal fun activeFor(
        prefs: SharedPreferences,
        card: SmartCard
    ): ActiveMemoryCard? =
        if (card.occurrenceKey.isBlank()) null
        else loadActive(prefs, memoryHash(card.occurrenceKey))

    fun activeFor(context: Context, card: SmartCard): ActiveMemoryCard? =
        synchronized(lock) { runCatching { activeFor(prefs(context), card) }.getOrNull() }

    /** 摘卡快/慢分类：曝光账本缺失时保守按慢摘，不误罚。 */
    fun dismissSignalFor(
        context: Context,
        card: SmartCard,
        nowMs: Long
    ): MemorySignal {
        val active = activeFor(context, card) ?: return MemorySignal.SLOW_DISMISS
        return classifyDismiss(active.firstTopMs, active.exposureMs, nowMs)
    }

    private fun applySignalToPreference(
        editor: SharedPreferences.Editor,
        prefs: SharedPreferences,
        kind: SmartCardKind,
        bucket: MemoryBucket,
        signal: MemorySignal,
        nowMs: Long,
        wakeStartMs: Long,
        wakeEndMs: Long,
        prefCache: MutableMap<String, CardPreference>? = null
    ) {
        val key = prefKey(kind, bucket)
        val old = prefCache?.get(key)
            ?: preferenceFromJson(prefs.getString(key, null))
            ?: CardPreference(kind, bucket)
        val bucketEnd = memoryBucketEndMs(nowMs, bucket, wakeStartMs, wakeEndMs)
        val updated = updatePreference(old, signal, nowMs, bucketEnd)
        prefCache?.put(key, updated)
        editor.putString(key, preferenceToJson(updated))
        bumpStat(
            editor, prefs, nowMs, when (signal) {
                MemorySignal.HANDLED -> "handled"
                MemorySignal.ENGAGED -> "engaged"
                MemorySignal.FAST_DISMISS -> "fastDismiss"
                MemorySignal.SLOW_DISMISS -> "slowDismiss"
                MemorySignal.IGNORE -> "ignore"
            }
        )
    }

    /**
     * 记一个信号（去重在活跃账本）：处理/打开/摘卡同一事项只记一次；
     * 已处理后再摘是中性，不记负信号。返回是否真的记了。
     */
    internal fun recordSignal(
        prefs: SharedPreferences,
        card: SmartCard,
        signal: MemorySignal,
        nowMs: Long,
        wakeStartMs: Long,
        wakeEndMs: Long
    ): Boolean {
        if (!isEnabled(prefs) || !isLearningCardKind(card.kind) ||
            card.scenarioKey.isBlank() || card.occurrenceKey.isBlank()
        ) return false
        val occHash = memoryHash(card.occurrenceKey)
        val existing = loadActive(prefs, occHash) ?: ActiveMemoryCard(
            occurrenceHash = occHash,
            scenarioHash = memoryHash(card.scenarioKey),
            kind = card.kind,
            bucket = memoryBucket(nowMs, wakeStartMs, wakeEndMs),
            firstVisibleMs = nowMs,
            deadlineMs = card.deadlineMs,
            windowStartMs = card.windowStartMs,
            lastSeenMs = nowMs,
            isReview = card.scenarioKey.startsWith("review:")
        )
        val updated = when (signal) {
            MemorySignal.HANDLED -> {
                if (existing.handled) return false
                existing.copy(handled = true, lastSeenMs = nowMs)
            }
            MemorySignal.ENGAGED -> {
                if (existing.handled || existing.engagedCounted) return false
                existing.copy(engagedCounted = true, lastSeenMs = nowMs)
            }
            MemorySignal.FAST_DISMISS, MemorySignal.SLOW_DISMISS -> {
                if (existing.handled || existing.terminalSignal) return false
                existing.copy(terminalSignal = true, lastSeenMs = nowMs)
            }
            MemorySignal.IGNORE -> {
                if (existing.handled || existing.terminalSignal ||
                    existing.ignoreCounted
                ) return false
                existing.copy(ignoreCounted = true, lastSeenMs = nowMs)
            }
        }
        val bucket = if (existing.firstTopMs > 0L) existing.bucket
            else memoryBucket(nowMs, wakeStartMs, wakeEndMs)
        val editor = prefs.edit()
            .putString(activeKey(occHash), activeCardToJson(updated))
        applySignalToPreference(
            editor, prefs, card.kind, bucket, signal, nowMs,
            wakeStartMs, wakeEndMs
        )
        if (signal == MemorySignal.HANDLED &&
            card.kind != SmartCardKind.DAY_OVERVIEW
        ) {
            editor.putLong("suppress_$occHash", nowMs + MEMORY_SUPPRESS_MS)
        }
        editor.apply()
        return true
    }

    fun recordSignal(
        context: Context,
        card: SmartCard,
        signal: MemorySignal,
        nowMs: Long,
        wakeStartMs: Long,
        wakeEndMs: Long
    ): Boolean = synchronized(lock) {
        runCatching {
            recordSignal(prefs(context), card, signal, nowMs, wakeStartMs, wakeEndMs)
        }.getOrDefault(false)
    }

    /**
     * refresh 对账：到期忽略只记一次；来源提前消失中性清理；
     * 复盘/一览留到上午记一次忽略、卡不摘。失败静默，不挡卡片。
     */
    internal fun reconcile(
        prefs: SharedPreferences,
        candidates: List<SmartCard>,
        nowMs: Long,
        wakeStartMs: Long,
        wakeEndMs: Long
    ) {
        if (!isEnabled(prefs)) return
        val candidateHashes = candidates
            .filter { it.occurrenceKey.isNotBlank() }
            .map { memoryHash(it.occurrenceKey) }
            .toSet()
        val result = reconcileActiveCards(
            allActive(prefs), candidateHashes, nowMs, wakeStartMs
        )
        if (result.ignore.isEmpty() && result.removeHashes.isEmpty() &&
            result.update.isEmpty()
        ) return
        val editor = prefs.edit()
        // 同一轮多个忽略按顺序累积（editor 未落盘前 prefs 读不到新值）。
        val prefCache = mutableMapOf<String, CardPreference>()
        for (card in result.ignore) {
            applySignalToPreference(
                editor, prefs, card.kind, card.bucket,
                MemorySignal.IGNORE, nowMs, wakeStartMs, wakeEndMs, prefCache
            )
        }
        for (card in result.update) {
            editor.putString(activeKey(card.occurrenceHash), activeCardToJson(card))
        }
        for (hash in result.removeHashes) {
            editor.remove(activeKey(hash))
        }
        editor.apply()
    }

    fun reconcile(
        context: Context,
        candidates: List<SmartCard>,
        nowMs: Long,
        wakeStartMs: Long,
        wakeEndMs: Long
    ) {
        synchronized(lock) {
            runCatching {
                reconcile(prefs(context), candidates, nowMs, wakeStartMs, wakeEndMs)
            }
        }
    }

    fun recordModelOutcome(
        context: Context,
        capability: String,
        track: String,
        success: Boolean,
        nowMs: Long
    ) {
        synchronized(lock) {
            runCatching {
                val p = prefs(context)
                if (!isEnabled(p)) return@runCatching
                val editor = p.edit()
                val field = "model_${capability}_${track}_" +
                    if (success) "ok" else "fail"
                bumpStat(editor, p, nowMs, field)
                editor.apply()
            }
        }
    }

    /** 每日本地维护：同日只跑一次；只整理已记录事实，不扫原文、不调模型。 */
    internal fun maintain(prefs: SharedPreferences, nowMs: Long): Boolean {
        if (!isEnabled(prefs)) return false
        val today = dateKeyOf(nowMs)
        if (prefs.getString(KEY_LAST_MAINTENANCE, null) == today) return false
        val editor = prefs.edit()
        editor.putInt(KEY_SCHEMA, 1)
        val entityCutoff = nowMs - 180 * DAY_MS
        val statsCutoff = dateKeyOf(nowMs - 30 * DAY_MS)
        val contacts = mutableListOf<Pair<String, MemoryEntity>>()
        val places = mutableListOf<Pair<String, MemoryEntity>>()
        val repeats = mutableListOf<Pair<String, RepeatMemory>>()
        val actives = mutableListOf<Pair<String, ActiveMemoryCard>>()
        for ((key, value) in prefs.all) {
            when {
                key.startsWith("suppress_") && value is Long && value <= nowMs ->
                    editor.remove(key)
                key.startsWith("stats_") &&
                    key.removePrefix("stats_") < statsCutoff ->
                    editor.remove(key)
                key.startsWith("pref_") && value is String ->
                    preferenceFromJson(value)?.let { pref ->
                        val decayed = decayPreference(pref, nowMs)
                        if (decayed != pref) {
                            editor.putString(key, preferenceToJson(decayed))
                        }
                    }
                key.startsWith("contact_") && value is String ->
                    memoryEntityFromJson(value)?.let { contacts += key to it }
                key.startsWith("place_") && value is String ->
                    memoryEntityFromJson(value)?.let { places += key to it }
                key.startsWith("repeat_") && value is String ->
                    repeatMemoryFromJson(value)?.let { repeats += key to it }
                key.startsWith("active_") && value is String ->
                    activeCardFromJson(value)?.let { actives += key to it }
                // nextstep_ 只留位：维护不读、不删。
            }
        }
        fun trimEntities(list: List<Pair<String, MemoryEntity>>) {
            val alive = list.filter { it.second.lastSeenMs >= entityCutoff }
            list.filter { it.second.lastSeenMs < entityCutoff }
                .forEach { editor.remove(it.first) }
            alive.sortedByDescending { it.second.lastSeenMs }
                .drop(100).forEach { editor.remove(it.first) }
        }
        trimEntities(contacts)
        trimEntities(places)
        val aliveRepeats = repeats.filter { it.second.lastSeenMs >= entityCutoff }
        repeats.filter { it.second.lastSeenMs < entityCutoff }
            .forEach { editor.remove(it.first) }
        aliveRepeats.sortedByDescending { it.second.lastSeenMs }
            .drop(200).forEach { editor.remove(it.first) }
        for ((key, repeat) in aliveRepeats) {
            val inference = inferRepeatPeriod(repeat.occurrenceDays)
            if (inference.period != repeat.period ||
                inference.confidence != repeat.periodConfidence
            ) {
                editor.putString(
                    key,
                    repeatMemoryToJson(
                        repeat.copy(
                            period = inference.period,
                            periodConfidence = inference.confidence,
                            nextExpectedStartMs = inference.nextExpectedStartMs,
                            nextExpectedEndMs = inference.nextExpectedEndMs
                        )
                    )
                )
            }
        }
        val aliveActives = actives.filter {
            it.second.deadlineMs <= 0L || it.second.deadlineMs + 7 * DAY_MS > nowMs
        }
        actives.filter {
            it.second.deadlineMs > 0L && it.second.deadlineMs + 7 * DAY_MS <= nowMs
        }.forEach { editor.remove(it.first) }
        aliveActives.sortedByDescending { it.second.lastSeenMs }
            .drop(100).forEach { editor.remove(it.first) }
        editor.putString(KEY_LAST_MAINTENANCE, today)
        editor.apply()
        return true
    }

    fun maintain(context: Context, nowMs: Long) {
        synchronized(lock) {
            runCatching { maintain(prefs(context), nowMs) }
        }
    }
}
