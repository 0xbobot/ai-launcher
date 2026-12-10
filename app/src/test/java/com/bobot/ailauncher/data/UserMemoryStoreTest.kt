package com.bobot.ailauncher.data

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** 线①存储薄壳单测：键组织、去重、开关、维护、nextstep_ 留位不误删。 */
class UserMemoryStoreTest {

    private class FakePrefs : SharedPreferences {
        val map = mutableMapOf<String, Any>()
        override fun getAll(): Map<String, *> = map.toMap()
        override fun getString(key: String, defValue: String?): String? =
            map[key] as? String ?: defValue
        override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? =
            @Suppress("UNCHECKED_CAST") (map[key] as? Set<String>) ?: defValues
        override fun getInt(key: String, defValue: Int): Int =
            map[key] as? Int ?: defValue
        override fun getLong(key: String, defValue: Long): Long =
            map[key] as? Long ?: defValue
        override fun getFloat(key: String, defValue: Float): Float =
            map[key] as? Float ?: defValue
        override fun getBoolean(key: String, defValue: Boolean): Boolean =
            map[key] as? Boolean ?: defValue
        override fun contains(key: String): Boolean = map.containsKey(key)
        override fun edit(): SharedPreferences.Editor = FakeEditor()
        override fun registerOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener
        ) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener
        ) = Unit

        private inner class FakeEditor : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private val removals = mutableSetOf<String>()
            private var clearAll = false
            override fun putString(key: String, value: String?): SharedPreferences.Editor =
                apply { pending[key] = value }
            override fun putStringSet(
                key: String, values: Set<String>?
            ): SharedPreferences.Editor = apply { pending[key] = values }
            override fun putInt(key: String, value: Int): SharedPreferences.Editor =
                apply { pending[key] = value }
            override fun putLong(key: String, value: Long): SharedPreferences.Editor =
                apply { pending[key] = value }
            override fun putFloat(key: String, value: Float): SharedPreferences.Editor =
                apply { pending[key] = value }
            override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor =
                apply { pending[key] = value }
            override fun remove(key: String): SharedPreferences.Editor =
                apply { removals += key }
            override fun clear(): SharedPreferences.Editor = apply { clearAll = true }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clearAll) map.clear()
                removals.forEach { map.remove(it) }
                pending.forEach { (k, v) ->
                    if (v == null) map.remove(k) else map[k] = v
                }
            }
        }
    }

    private fun ms(day: Int, hour: Int): Long =
        Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private val wakeStart = ms(10, 6)
    private val wakeEnd = ms(10, 8)

    private fun card(id: String = "n1") = SmartCard(
        id = id, kind = SmartCardKind.NOTIFICATION, sourceLabel = "通知",
        fact = "包裹到了", prep = null, actionLabel = "打开看看",
        sortMs = ms(11, 15), deadlineMs = ms(11, 15),
        action = SmartCardAction.LaunchApp("com.example"),
        sourceKey = id,
        scenarioKey = "notification:com.example",
        occurrenceKey = "occ-$id",
        memoryPlaceLabel = "小区驿站"
    )

    @Test
    fun observeOnceAndSignalDedupes() {
        val prefs = FakePrefs()
        val now = ms(10, 15)
        UserMemoryStore.observeVisible(prefs, listOf(card()), now, wakeStart, wakeEnd)
        UserMemoryStore.observeVisible(prefs, listOf(card()), now + 60_000, wakeStart, wakeEnd)
        assertEquals(1, prefs.map.keys.count { it.startsWith("active_") })
        assertEquals(1, prefs.map.keys.count { it.startsWith("place_") })
        assertEquals(1, prefs.map.keys.count { it.startsWith("repeat_") })

        assertTrue(
            UserMemoryStore.recordSignal(
                prefs, card(), MemorySignal.HANDLED, now, wakeStart, wakeEnd
            )
        )
        // 同一事项处理只记一次；之后再摘是中性，不记负信号。
        assertFalse(
            UserMemoryStore.recordSignal(
                prefs, card(), MemorySignal.HANDLED, now, wakeStart, wakeEnd
            )
        )
        assertFalse(
            UserMemoryStore.recordSignal(
                prefs, card(), MemorySignal.FAST_DISMISS, now, wakeStart, wakeEnd
            )
        )
        val snapshot = UserMemoryStore.snapshot(prefs, now)
        assertNotNull(snapshot)
        assertEquals(1, snapshot!!.suppressUntilByOccurrenceHash.size)
    }

    @Test
    fun disabledStopsWritingAndSnapshotNull() {
        val prefs = FakePrefs()
        prefs.map["meta_enabled"] = false
        val now = ms(10, 15)
        UserMemoryStore.observeVisible(prefs, listOf(card()), now, wakeStart, wakeEnd)
        assertTrue(prefs.map.keys.none { it.startsWith("active_") })
        assertFalse(
            UserMemoryStore.recordSignal(
                prefs, card(), MemorySignal.HANDLED, now, wakeStart, wakeEnd
            )
        )
        assertNull(UserMemoryStore.snapshot(prefs, now))
        assertFalse(UserMemoryStore.maintain(prefs, now))
    }

    @Test
    fun maintainOncePerDayAndKeepsNextStepReserved() {
        val prefs = FakePrefs()
        prefs.map["nextstep_NOTIFICATION_abc"] = "{\"packageName\":\"com.x\"}"
        prefs.map["suppress_old"] = ms(9, 15)
        prefs.map["stats_20260101"] = "{}"
        val now = ms(10, 15)
        assertTrue(UserMemoryStore.maintain(prefs, now))
        assertFalse(UserMemoryStore.maintain(prefs, now + 60_000))
        assertTrue(prefs.map.containsKey("nextstep_NOTIFICATION_abc"))
        assertFalse(prefs.map.containsKey("suppress_old"))
        assertFalse(prefs.map.containsKey("stats_20260101"))
    }

    @Test
    fun topExposureAccumulatesAndCountsOnce() {
        val prefs = FakePrefs()
        val now = ms(10, 15)
        UserMemoryStore.observeVisible(prefs, listOf(card()), now, wakeStart, wakeEnd)
        UserMemoryStore.recordTopExposure(
            prefs, card(), 4_000, now, now + 4_000, wakeStart, wakeEnd
        )
        UserMemoryStore.recordTopExposure(
            prefs, card(), 3_000, now + 10_000, now + 13_000, wakeStart, wakeEnd
        )
        val active = UserMemoryStore.activeFor(prefs, card())
        assertNotNull(active)
        assertEquals(now, active!!.firstTopMs)
        assertEquals(7_000L, active.exposureMs)
    }

    @Test
    fun reconcileRecordsIgnoreOnce() {
        val prefs = FakePrefs()
        val now = ms(10, 15)
        UserMemoryStore.observeVisible(prefs, listOf(card()), now, wakeStart, wakeEnd)
        UserMemoryStore.recordTopExposure(
            prefs, card(), 6_000, now, now + 6_000, wakeStart, wakeEnd
        )
        val afterDeadline = ms(11, 16)
        UserMemoryStore.reconcile(
            prefs, listOf(card()), afterDeadline, wakeStart, wakeEnd
        )
        UserMemoryStore.reconcile(
            prefs, listOf(card()), afterDeadline + 60_000, wakeStart, wakeEnd
        )
        val pref = UserMemoryStore.snapshot(prefs, afterDeadline)
            ?.preferences?.values?.firstOrNull()
        assertNotNull(pref)
        assertEquals(1, pref!!.ignoreCount)
    }
}
