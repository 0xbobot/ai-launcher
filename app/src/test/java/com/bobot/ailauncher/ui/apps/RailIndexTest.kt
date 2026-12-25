package com.bobot.ailauncher.ui.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * rail 触控映射：均匀槽映射（railIndexAt）+ 凝缩索引映射
 * （railItemIndexAt：显示槽→段内比例→精确字母）+ 死区滞后。
 *
 * 凝缩索引（Bob 2026-12-05）：静止只画 7 个段锚点，触摸按段内比例
 * 落精确字母——槽顶→段首、槽底→段尾、相邻段衔接无跳变。另锁最紧
 * 配置几何：横屏 rail 约 391dp、满配 12 槽，槽高 ≥32dp，段标签
 * 段落高 20sp（系统字号 1.3 时 26dp）装得下、字形不裁。
 */
class RailIndexTest {

    // ---- 均匀槽映射（凝缩映射的槽级基础，RailCardBandTest 同用） ----

    // rail：顶边 100px、高 1000px、20 槽 → 槽高 50px

    @Test
    fun railIndexAt_uniformMapping() {
        assertEquals(0, railIndexAt(100f, 100f, 1000f, 20))
        assertEquals(0, railIndexAt(149f, 100f, 1000f, 20))
        assertEquals(1, railIndexAt(150f, 100f, 1000f, 20))
        assertEquals(9, railIndexAt(599f, 100f, 1000f, 20))
        assertEquals(10, railIndexAt(600f, 100f, 1000f, 20))
        assertEquals(19, railIndexAt(1099f, 100f, 1000f, 20))
    }

    @Test
    fun railIndexAt_clampsOutOfRange() {
        assertEquals(0, railIndexAt(50f, 100f, 1000f, 20))
        assertEquals(19, railIndexAt(5000f, 100f, 1000f, 20))
    }

    @Test
    fun railIndexAt_emptyOrZeroSize() {
        assertEquals(0, railIndexAt(200f, 100f, 1000f, 0))
        assertEquals(0, railIndexAt(200f, 100f, 0f, 20))
        assertEquals(0, railIndexAt(200f, 100f, -10f, 20))
    }

    // ---- 凝缩映射 ----
    // 项目表：房子0 ★1 A2 B3 … Z27 #28 收纳盒29（改版去眼睛）
    // 显示槽：房子/★/A–D/E–H/I–L/M–P/Q–T/U–X/Y–Z(+#)/收纳盒 = 10 槽
    // rail 顶 0、高 1000 → 槽高 100；A–D 槽 y∈[200,300)，段内每字母 25

    private fun fullItems(): List<RailItem> = buildRailItems(
        hasDock = true,
        letters = ('A'..'Z').toList() + '#',
        hasHidden = true,
        hasFold = true,
    )

    private fun fullSlots(): List<RailDisplaySlot> = railDisplaySlots(fullItems())

    @Test
    fun condensed_iconSlotsMapToIcons() {
        val slots = fullSlots()
        assertEquals(10, slots.size)
        assertEquals(0, railItemIndexAt(0f, 0f, 1000f, slots))     // 房子槽顶
        assertEquals(0, railItemIndexAt(99f, 0f, 1000f, slots))
        assertEquals(1, railItemIndexAt(100f, 0f, 1000f, slots))   // ★
        assertEquals(29, railItemIndexAt(900f, 0f, 1000f, slots))  // 收纳盒
        assertEquals(29, railItemIndexAt(999f, 0f, 1000f, slots))  // 槽底
    }

    @Test
    fun condensed_segmentProportionalLanding() {
        val slots = fullSlots()
        // A–D 槽 [200,300)：上部→A，下部→D，段内均分
        assertEquals(2, railItemIndexAt(200f, 0f, 1000f, slots))  // 槽顶→段首 A
        assertEquals(2, railItemIndexAt(224f, 0f, 1000f, slots))
        assertEquals(3, railItemIndexAt(225f, 0f, 1000f, slots))  // B
        assertEquals(4, railItemIndexAt(250f, 0f, 1000f, slots))  // C
        assertEquals(5, railItemIndexAt(299f, 0f, 1000f, slots))  // 槽底→段尾 D
    }

    @Test
    fun condensed_adjacentSegmentsNoJump() {
        val slots = fullSlots()
        // A–D 槽底 D(5) 紧邻 E–H 槽顶 E(6)，字母序列连续无跳变
        assertEquals(5, railItemIndexAt(299f, 0f, 1000f, slots))
        assertEquals(6, railItemIndexAt(300f, 0f, 1000f, slots))
        // 末段 Y–Z+# 槽 [800,900) 三均分：Y26 Z27 #28
        assertEquals(26, railItemIndexAt(800f, 0f, 1000f, slots))
        assertEquals(27, railItemIndexAt(850f, 0f, 1000f, slots))
        assertEquals(28, railItemIndexAt(899f, 0f, 1000f, slots))
    }

    @Test
    fun condensed_clampsOutOfRange() {
        val slots = fullSlots()
        assertEquals(0, railItemIndexAt(-50f, 0f, 1000f, slots))
        assertEquals(29, railItemIndexAt(5000f, 0f, 1000f, slots))
    }

    @Test
    fun condensed_partialSegmentSubdividesPresentLetters() {
        // 改版完整 A-Z：段内四字母均分触摸区，空字母落点由调用方
        // resolveLetterAnchor 落最近有应用组。
        val items = buildRailItems(
            hasDock = false, letters = listOf('A', 'C'), hasHidden = true,
        )
        val slots = railDisplaySlots(items) // 房子 + 七段 = 8 槽
        assertEquals(8, slots.size)
        // rail 高 800、槽高 100，A–D 槽 y∈[100,200)，每字母 25
        assertEquals(1, railItemIndexAt(100f, 0f, 800f, slots)) // A
        assertEquals(1, railItemIndexAt(124f, 0f, 800f, slots))
        assertEquals(3, railItemIndexAt(150f, 0f, 800f, slots)) // C
        assertEquals(4, railItemIndexAt(199f, 0f, 800f, slots)) // D
    }

    @Test
    fun condensed_centerYAlignsWithTouchZone() {
        val slots = fullSlots()
        // 房子槽中心、A 触摸区中心、# 触摸区中心
        assertEquals(50f, railItemCenterY(0, 0f, 1000f, slots), 0.01f)
        assertEquals(212.5f, railItemCenterY(2, 0f, 1000f, slots), 0.01f)
        assertEquals(883.33f, railItemCenterY(28, 0f, 1000f, slots), 0.01f)
        // 中心 y 反查映射必须落回同一项目（气泡/波浪中心与触摸一致）
        for (index in fullItems().indices) {
            val cy = railItemCenterY(index, 0f, 1000f, slots)
            assertEquals(index, railItemIndexAt(cy, 0f, 1000f, slots))
        }
    }

    // ---- 死区滞后（边界按精确字母触摸区顶边） ----

    @Test
    fun deadZone_holdsWithinBoundary() {
        val slots = fullSlots()
        // A|B 边界 y=225：从 A 下滑越界 3px（死区 4px）不切换
        assertEquals(2, railItemIndexAtWithDeadZone(228f, 0f, 1000f, slots, 2, 4f))
        // 从 B 上滑越界 3px 不切换
        assertEquals(3, railItemIndexAtWithDeadZone(222f, 0f, 1000f, slots, 3, 4f))
    }

    @Test
    fun deadZone_switchesBeyondBoundary() {
        val slots = fullSlots()
        assertEquals(3, railItemIndexAtWithDeadZone(230f, 0f, 1000f, slots, 2, 4f))
        assertEquals(2, railItemIndexAtWithDeadZone(220f, 0f, 1000f, slots, 3, 4f))
        // 跨段边界 D|E y=300 同口径
        assertEquals(5, railItemIndexAtWithDeadZone(303f, 0f, 1000f, slots, 5, 4f))
        assertEquals(6, railItemIndexAtWithDeadZone(305f, 0f, 1000f, slots, 5, 4f))
    }

    @Test
    fun deadZone_sameItemAndNoLastIndex() {
        val slots = fullSlots()
        assertEquals(2, railItemIndexAtWithDeadZone(210f, 0f, 1000f, slots, 2, 4f))
        assertEquals(3, railItemIndexAtWithDeadZone(230f, 0f, 1000f, slots, -1, 4f))
    }

    // ---- 最紧配置几何（MINIMAL+1080×1920+字体 1.3 的代码级断言） ----

    @Test
    fun geometry_tightestConfigSegmentLabelFits() {
        // 满配项目：4 图标 + A-Z + '#' → 11 显示槽（改版去眼睛）
        val items = buildRailItems(
            hasDock = true,
            letters = ('A'..'Z').toList() + '#',
            hasHidden = true,
            hasFold = true,
            hasUnread = true,
        )
        val slots = railDisplaySlots(items)
        assertEquals(11, slots.size)
        // 段标签段落高：行高 20sp × 系统字号 1.3 = 26dp
        val paragraphDp = 20f * 1.3f
        // 横屏（瓶颈）：rail 高约 391dp（411dp 屏高 × 0.95）
        val landscapeSlotDp = 391f / slots.size
        assertTrue(
            "横屏槽高 $landscapeSlotDp 应 ≥ 段落高 $paragraphDp",
            landscapeSlotDp >= paragraphDp,
        )
        // 竖屏：可用高约 577–601dp（Bob 设备代码推算，旧 449dp 为
        // 731dp 高代表机数字），取低端 577dp 仍远超段落高
        val portraitSlotDp = 577f / slots.size
        assertTrue(portraitSlotDp >= paragraphDp)
        // 项目少时 32dp 封顶绑定：槽高 = 32×项目数/槽数，项目数≥槽数
        // 恒成立，故槽高下限 32dp，仍 ≥ 段落高 26dp
        assertTrue(32f >= paragraphDp)
        assertTrue(items.size >= slots.size)
    }
}
