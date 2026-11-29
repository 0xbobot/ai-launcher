package com.bobot.ailauncher.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * HomeRequest（Home 意图复位序号）的单测：request() 每次恰好 +1，
 * MainScreen 靠序号变化执行一次复位。断言用相对增量——单例在
 * 同一 JVM 里被别的测试先调过也不影响。
 */
class HomeRequestTest {

    @Test
    fun `request increments the sequence by exactly one each time`() {
        val before = HomeRequest.requests.value
        HomeRequest.request()
        assertEquals(before + 1, HomeRequest.requests.value)
        HomeRequest.request()
        assertEquals(before + 2, HomeRequest.requests.value)
    }
}
