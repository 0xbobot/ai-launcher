package com.bobot.ailauncher.ui.apps

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.bobot.ailauncher.ui.theme.AILauncherType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * rail 段标签字体 token 不变量。
 *
 * 历史：2026-11-22 宋体字母底边被截，行高 18/20sp 常量锁在此文件；
 * 2026-12-05 凝缩索引后段槽高 32dp 起，段落完整装得下；同日 Bob
 * 真机反馈宋体西文字形宽窄不一、不精致，段标签与气泡换无衬线
 * （AILauncherType.RailLabel / RailBubble token），行高常量删除。
 *
 * 本文件锁 token 本身：无衬线、字重做轻（标签 Light、气泡
 * Medium，Bob 2026-12-27 轻一点细一点不抢焦点）、行高够自然行高（无衬线约 1.17em，20sp 行高对 14sp
 * 字有余量；字号 1.3 时段落 26dp 仍小于凝缩槽高下限 32dp）。
 */
class RailLetterLineHeightTest {

    @Test
    fun `rail label token is sans serif light 14sp`() {
        val style = AILauncherType.RailLabel
        assertEquals(FontFamily.SansSerif, style.fontFamily)
        assertEquals(FontWeight.Light, style.fontWeight)
        assertEquals(14.sp, style.fontSize)
        assertEquals(20.sp, style.lineHeight)
    }

    @Test
    fun `rail bubble token matches label family`() {
        val style = AILauncherType.RailBubble
        assertEquals(AILauncherType.RailLabel.fontFamily, style.fontFamily)
        assertEquals(FontWeight.Medium, style.fontWeight)
        assertEquals(28.sp, style.fontSize)
    }

    @Test
    fun `label line height covers natural line height at font scale 1_3`() {
        // 段落高 = 行高 × 字号倍率；凝缩槽高下限 32dp（封顶绑定时），
        // 字号 1.3 时段落 26dp 仍装得下，字形不裁。
        val paragraphDp = AILauncherType.RailLabel.lineHeight.value * 1.3f
        assertTrue(paragraphDp <= 32f)
        // 行高/字号比须够无衬线自然行高（约 1.17em），段落内不裁字。
        assertTrue(
            AILauncherType.RailLabel.lineHeight.value >=
                AILauncherType.RailLabel.fontSize.value * 1.17f
        )
    }
}
