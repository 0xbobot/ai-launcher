package com.bobot.ailauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VerbCategoriesTest {
    @Test fun packageListWins() {
        assertEquals(AppVerb.CHAT, verbForApp("com.tencent.mm", "微信"))
        assertEquals(AppVerb.WATCH, verbForApp("com.ss.android.ugc.aweme", "抖音"))
        assertEquals(AppVerb.TRAVEL, verbForApp("com.baidu.BaiduMap", "百度地图"))
        assertEquals(AppVerb.PAY, verbForApp("com.eg.android.AlipayGphone", "支付宝"))
    }
    @Test fun labelKeywordFallback() {
        assertEquals(AppVerb.LISTEN, verbForApp("com.example.x", "某某音乐"))
        assertEquals(AppVerb.LEARN, verbForApp("com.example.y", "微信读书"))
    }
    @Test fun unknownGoesAllOnly() {
        assertNull(verbForApp("com.example.z", "神秘工具"))
    }
    @Test fun overrideWinsAndNoneSticks() {
        assertEquals(AppVerb.WORK, verbForApp("com.tencent.mm", "微信", mapOf("com.tencent.mm" to "work")))
        assertNull(verbForApp("com.tencent.mm", "微信", mapOf("com.tencent.mm" to VERB_OVERRIDE_NONE)))
    }
    @Test fun unreadCountsPrimaryOnly() {
        val counts = verbUnreadCounts(
            mapOf("a" to 5, "b" to 2, "c" to 9),
            mapOf("a" to AppVerb.CHAT, "b" to AppVerb.CHAT, "c" to null)
        )
        assertEquals(mapOf(AppVerb.CHAT to 7), counts)
    }
}
