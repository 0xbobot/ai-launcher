package com.bobot.ailauncher.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** 双轨能力位单测：无 Key 全本地；有 Key 已有能力走自带 Key；记忆恒本地。 */
class IntelligenceRouterTest {

    @Test
    fun noKeyAllLocal() {
        for (capability in IntelligenceCapability.values()) {
            assertEquals(
                IntelligenceTrack.LOCAL,
                intelligenceTrackFor(capability, hasOwnKey = false)
            )
        }
    }

    @Test
    fun ownKeyForExistingModelCapabilities() {
        assertEquals(
            IntelligenceTrack.OWN_KEY,
            intelligenceTrackFor(IntelligenceCapability.CARD_PREP, true)
        )
        assertEquals(
            IntelligenceTrack.OWN_KEY,
            intelligenceTrackFor(IntelligenceCapability.DAILY_REVIEW, true)
        )
        assertEquals(
            IntelligenceTrack.OWN_KEY,
            intelligenceTrackFor(IntelligenceCapability.OVERVIEW_CONCLUSION, true)
        )
    }

    @Test
    fun memorySuggestAlwaysLocal() {
        assertEquals(
            IntelligenceTrack.LOCAL,
            intelligenceTrackFor(IntelligenceCapability.MEMORY_SUGGEST, true)
        )
        assertEquals(
            IntelligenceTrack.LOCAL,
            intelligenceTrackFor(IntelligenceCapability.MEMORY_SUGGEST, false)
        )
    }

    @Test
    fun hostedNeverReturnedThisBatch() {
        for (capability in IntelligenceCapability.values()) {
            for (hasKey in listOf(true, false)) {
                assertEquals(
                    true,
                    intelligenceTrackFor(capability, hasKey) !=
                        IntelligenceTrack.HOSTED
                )
            }
        }
    }
}
