package com.bobot.ailauncher.ui.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * 改版（2026-12-25 Bob 批准）：完整 A-Z（没应用弱化不缺席）、
 * 眼睛符号去掉；三处 rail 共用 buildRailItems 一份构造。
 */
class RailItemsTest {

    private val alphabet = ('A'..'Z').map { RailItem.Letter(it) }

    @Test
    fun buildRailItems_fullAlphabetNoEye() {
        assertEquals(
            listOf(RailItem.House, RailItem.Star) + alphabet,
            buildRailItems(hasDock = true, letters = listOf('A', 'B'), hasHidden = true),
        )
    }

    @Test
    fun buildRailItems_noDock() {
        assertEquals(
            listOf(RailItem.House) + alphabet,
            buildRailItems(hasDock = false, letters = listOf('A'), hasHidden = false),
        )
    }

    @Test
    fun buildRailItems_emptyLettersIconsOnly() {
        assertEquals(
            listOf(RailItem.House, RailItem.Star),
            buildRailItems(hasDock = true, letters = emptyList(), hasHidden = true),
        )
    }

    @Test
    fun buildRailItems_hashAfterAlphabet() {
        assertEquals(
            listOf(RailItem.House) + alphabet + RailItem.Letter('#'),
            buildRailItems(hasDock = false, letters = listOf('Z', '#'), hasHidden = false),
        )
    }

    @Test
    fun buildRailItems_unreadBeforeLettersFoldAfter() {
        assertEquals(
            listOf(RailItem.House, RailItem.Star, RailItem.Unread) +
                alphabet + RailItem.Fold,
            buildRailItems(
                hasDock = true, letters = listOf('A'), hasHidden = true,
                hasFold = true, hasUnread = true,
            ),
        )
        assertFalse(
            buildRailItems(true, listOf('A'), true, hasFold = true, hasUnread = true)
                .contains(RailItem.Eye)
        )
    }

    @Test
    fun railDisplaySlots_fullAlphabetSevenSegments() {
        val letters = ('A'..'Z').toList() + '#'
        val items = buildRailItems(
            hasDock = true, letters = letters, hasHidden = true,
            hasFold = true, hasUnread = true,
        )
        val slots = railDisplaySlots(items)
        // 图标 4（房子/★/信封/收纳盒，无眼睛）+ 7 段 = 11
        assertEquals(11, slots.size)
        assertEquals(
            listOf("A–D", "E–H", "I–L", "M–P", "Q–T", "U–X", "Y–Z"),
            slots.filterIsInstance<RailDisplaySlot.Segment>().map { it.label },
        )
        val last = slots.filterIsInstance<RailDisplaySlot.Segment>().last()
        assertEquals(
            listOf('Y', 'Z', '#'),
            last.letterIndices.map { (items[it] as RailItem.Letter).char },
        )
        assertEquals(
            listOf(RailItem.House, RailItem.Star, RailItem.Unread, RailItem.Fold),
            slots.filterIsInstance<RailDisplaySlot.Icon>().map { it.item },
        )
    }

    @Test
    fun railDisplaySlots_sparseLettersStillAllSegments() {
        // 只有 A、B 有应用：项目表仍完整 A-Z，凝缩七段齐全
        // （空字母弱化在绘制层，段不缺席）。
        val items = buildRailItems(
            hasDock = false, letters = listOf('A', 'B'), hasHidden = false,
        )
        val slots = railDisplaySlots(items)
        assertEquals(8, slots.size)
        assertEquals(
            listOf("A–D", "E–H", "I–L", "M–P", "Q–T", "U–X", "Y–Z"),
            slots.filterIsInstance<RailDisplaySlot.Segment>().map { it.label },
        )
    }

    @Test
    fun railDisplaySlots_noLettersIconsOnly() {
        val items = buildRailItems(
            hasDock = true, letters = emptyList(), hasHidden = true,
        )
        val slots = railDisplaySlots(items)
        assertEquals(2, slots.size)
        assertEquals(
            listOf(RailItem.House, RailItem.Star),
            slots.filterIsInstance<RailDisplaySlot.Icon>().map { it.item },
        )
    }
}
