package com.bobot.ailauncher.ui.apps

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 字母导航完全统一（Bob 2026-10-25 追问「为什么不改」）：三处 rail（应用中心
 * 竖屏／横屏、首页选择器）共用 buildRailItems，锁死构造语义——房子；有 Dock
 * 时★；有未读组时信封；有应用字母；有折叠组时收纳盒；有隐藏时👁。调用方
 * 只传参，不再各自拼表，构造本身无第二份实现可供漂移。
 *
 * 凝缩索引（Bob 2026-12-05）：分隔槽取消（视觉间隔改槽内留白）；静止显示
 * 槽由 railDisplaySlots 派生——图标各自成槽，字母并 7 段锚点（段标签
 * 「A–D」…「Y–Z」），空段不占槽，'#' 并入末段。
 */
class RailItemsTest {

    @Test
    fun buildRailItems_full() {
        assertEquals(
            listOf(
                RailItem.House,
                RailItem.Star,
                RailItem.Letter('A'),
                RailItem.Letter('B'),
                RailItem.Eye,
            ),
            buildRailItems(hasDock = true, letters = listOf('A', 'B'), hasHidden = true),
        )
    }

    @Test
    fun buildRailItems_noDockNoHidden() {
        assertEquals(
            listOf(
                RailItem.House,
                RailItem.Letter('A'),
            ),
            buildRailItems(hasDock = false, letters = listOf('A'), hasHidden = false),
        )
    }

    @Test
    fun buildRailItems_emptyLetters() {
        // letters 为空时只剩图标专位（快照未到时的退化态），无分隔槽残留。
        assertEquals(
            listOf(
                RailItem.House,
                RailItem.Star,
                RailItem.Eye,
            ),
            buildRailItems(hasDock = true, letters = emptyList(), hasHidden = true),
        )
    }

    @Test
    fun buildRailItems_letterOrderPreserved() {
        // letters 顺序即调用方 azGroups 顺序（'#' 排最后由 railLetters 保证），
        // 构造不重排。
        assertEquals(
            listOf(
                RailItem.House,
                RailItem.Letter('Z'),
                RailItem.Letter('A'),
                RailItem.Letter('#'),
            ),
            buildRailItems(hasDock = false, letters = listOf('Z', 'A', '#'), hasHidden = false),
        )
    }

    @Test
    fun buildRailItems_unreadBeforeLetters() {
        // 未读组（Bob 2026-11-07 晚）：信封专位在 A 前面、字母之前，
        // 与主列表段顺序一致（未读 → A-Z → 折叠组 → 隐藏区）。
        assertEquals(
            listOf(
                RailItem.House,
                RailItem.Star,
                RailItem.Unread,
                RailItem.Letter('A'),
                RailItem.Letter('B'),
                RailItem.Eye,
            ),
            buildRailItems(hasDock = true, letters = listOf('A', 'B'), hasHidden = true, hasUnread = true),
        )
    }

    @Test
    fun buildRailItems_unreadAndFoldOrder() {
        // 未读在字母前、折叠在字母后，两专位不换位。
        assertEquals(
            listOf(
                RailItem.House,
                RailItem.Unread,
                RailItem.Letter('A'),
                RailItem.Fold,
            ),
            buildRailItems(hasDock = false, letters = listOf('A'), hasHidden = false, hasFold = true, hasUnread = true),
        )
    }

    @Test
    fun buildRailItems_noUnreadByDefault() {
        // 不传 hasUnread 时不出现信封（首页选择器与旧调用点行为不变）。
        assertEquals(
            listOf(
                RailItem.House,
                RailItem.Letter('A'),
            ),
            buildRailItems(hasDock = false, letters = listOf('A'), hasHidden = false),
        )
    }

    // ---- 凝缩索引显示槽派生 ----

    @Test
    fun railDisplaySlots_fullAlphabetSevenSegments() {
        // 满配：5 图标 + A-Z + '#' → 5 图标槽 + 7 段槽 = 12 槽；
        // 段标签固定「A–D」…「Y–Z」，'#' 并入末段（段尾落点）。
        val letters = ('A'..'Z').toList() + '#'
        val items = buildRailItems(
            hasDock = true, letters = letters, hasHidden = true,
            hasFold = true, hasUnread = true,
        )
        val slots = railDisplaySlots(items)
        assertEquals(12, slots.size)
        assertEquals(
            listOf("A–D", "E–H", "I–L", "M–P", "Q–T", "U–X", "Y–Z"),
            slots.filterIsInstance<RailDisplaySlot.Segment>().map { it.label },
        )
        // 末段含 Y、Z、'#' 三个字母下标，顺序即项目表顺序
        val last = slots.filterIsInstance<RailDisplaySlot.Segment>().last()
        assertEquals(
            listOf('Y', 'Z', '#'),
            last.letterIndices.map { (items[it] as RailItem.Letter).char },
        )
        // 图标槽顺序与项目表一致：房子/★/信封在段前，收纳盒/👁在段后
        assertEquals(
            listOf(
                RailItem.House, RailItem.Star, RailItem.Unread,
                RailItem.Fold, RailItem.Eye,
            ),
            slots.filterIsInstance<RailDisplaySlot.Icon>().map { it.item },
        )
    }

    @Test
    fun railDisplaySlots_emptySegmentsHidden() {
        // 只有 A、B 有应用：只出 A–D 一段，其余六段不占槽。
        val items = buildRailItems(
            hasDock = false, letters = listOf('A', 'B'), hasHidden = false,
        )
        val slots = railDisplaySlots(items)
        assertEquals(2, slots.size)
        val seg = slots[1] as RailDisplaySlot.Segment
        assertEquals("A–D", seg.label)
        assertEquals(listOf(1, 2), seg.letterIndices)
    }

    @Test
    fun railDisplaySlots_hashOnlySegment() {
        // 整段只有 '#'：标签为「#」，不冒充 Y–Z。
        val items = buildRailItems(
            hasDock = false, letters = listOf('#'), hasHidden = false,
        )
        val slots = railDisplaySlots(items)
        assertEquals(2, slots.size)
        assertEquals("#", (slots[1] as RailDisplaySlot.Segment).label)
    }

    @Test
    fun railDisplaySlots_partialSegmentKeepsRangeLabel() {
        // 段内只有 B：标签仍「A–D」（段界身份稳定），落点恒为 B。
        val items = buildRailItems(
            hasDock = false, letters = listOf('B'), hasHidden = false,
        )
        val seg = railDisplaySlots(items)[1] as RailDisplaySlot.Segment
        assertEquals("A–D", seg.label)
        assertEquals(listOf(1), seg.letterIndices)
    }

    @Test
    fun railDisplaySlots_noLettersIconsOnly() {
        val items = buildRailItems(
            hasDock = true, letters = emptyList(), hasHidden = true,
        )
        val slots = railDisplaySlots(items)
        assertEquals(3, slots.size)
        assertEquals(
            listOf(RailItem.House, RailItem.Star, RailItem.Eye),
            slots.filterIsInstance<RailDisplaySlot.Icon>().map { it.item },
        )
    }
}
