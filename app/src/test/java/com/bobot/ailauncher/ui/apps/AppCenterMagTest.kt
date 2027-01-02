package com.bobot.ailauncher.ui.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.bobot.ailauncher.data.AppVerb
import com.bobot.ailauncher.data.SmartCard
import com.bobot.ailauncher.data.SmartCardAction
import com.bobot.ailauncher.data.SmartCardKind
import com.bobot.ailauncher.data.TargetApp

/**
 * A 杂志排版（Bob 2026-12-23 选 A＋动效＋rail 人体工学）几何单测：
 * 行高/图标/左轴/组标口径、入场级联错峰、rail 人体工学落位。
 */
class AppCenterMagTest {

    @Test
    fun rowGeometry_iconAxis52_row56() {
        assertEquals(52, AppCenterRowHeightDp)
        assertEquals(40, AppCenterRowIconDp)
        // 图标左轴 = 段 padding 36 + 行内 16 = 52（旧 88）
        assertEquals(52, AppCenterIconAxisDp)
        assertEquals(32, AppCenterGroupHeaderHeightDp)
        assertEquals(52, AppCenterGroupLabelStartDp)
        assertEquals(AppCenterIconAxisDp, AppCenterGroupLabelStartDp)
        // 吸顶图标轨：细行 34 常驻，徽章/图标 22、间距 6、最多 8 图标
        assertEquals(34, AppCenterStickyTrailHeightDp)
        assertEquals(22, AppCenterStickyTrailIconDp)
        assertEquals(6, AppCenterStickyTrailGapDp)
        assertEquals(9, AppCenterStickyTrailCapacity)
        // 行高 = 图标 40 + 上下各 6（审计全修收一档）；触控 ≥48
        assertEquals(AppCenterRowHeightDp, AppCenterRowIconDp + 12)
        assertTrue(AppCenterRowHeightDp >= 48)
    }

    @Test
    fun tailAction_emptyExits_textClears() {
        // 收起态点图标展开搜索
        assertEquals(
            AppCenterTailAction.ExpandSearch,
            appCenterTailAction(collapsed = true, query = "")
        )
        // 展开无字 X 退焦（设置在顶部齿轮）
        assertEquals(
            AppCenterTailAction.ExitSearch,
            appCenterTailAction(collapsed = false, query = "")
        )
        // 有字 X 清空
        assertEquals(
            AppCenterTailAction.ClearQuery,
            appCenterTailAction(collapsed = false, query = "飞")
        )
        // 顶部齿轮推走：锚点前全露、锚点行内随滚动、滚过推走
        assertEquals(0, settingsGearPushOffsetPx(2, 80, baselineIndex = 5))
        assertEquals(80, settingsGearPushOffsetPx(5, 80, baselineIndex = 5))
        assertTrue(settingsGearPushOffsetPx(6, 0, baselineIndex = 5) > 1000)
    }

    @Test
    fun pageEntrance_wholePageSlideNoCascade() {
        // 整页滑入：起 40dp、终 0，内容全程可见（无逐行级联）
        assertEquals(40f, appCenterPageEntranceOffsetDp(0f))
        assertEquals(20f, appCenterPageEntranceOffsetDp(0.5f))
        assertEquals(0f, appCenterPageEntranceOffsetDp(1f))
        assertEquals(0f, appCenterPageEntranceOffsetDp(2f))
    }

    @Test
    fun intentTrayLatch_oneWayNoRestore() {
        // 上滑累计超阈值锁收起；反向先抵消
        var r = intentTrayLatchedAfterScroll(false, 0f, 30f, 48f)
        assertEquals(false, r.first)
        r = intentTrayLatchedAfterScroll(false, r.second, -20f, 48f)
        assertEquals(false, r.first)
        r = intentTrayLatchedAfterScroll(false, r.second, 40f, 48f)
        assertEquals(true, r.first)
        // 锁上后下滑/回顶都不恢复（本次进入内单向）
        r = intentTrayLatchedAfterScroll(true, 0f, -200f, 48f)
        assertEquals(true, r.first)
        r = intentTrayLatchedAfterScroll(true, 0f, 0f, 48f)
        assertEquals(true, r.first)
    }

    @Test
    fun stickyTrailSlotVisible_envelopeFlowsWithStream() {
        // 信封是流中普通一员（Bob 2026-12-27 不固定首槽）：
        // 待收候选在 -1 不可见，窗口 0..8 可见，挤出 9 不可见；
        // 信封被挤到 8 仍可见、挤到 9 即丢弃，回退随流回来。
        assertEquals(false, stickyTrailSlotVisible(-1))
        assertEquals(true, stickyTrailSlotVisible(0))
        assertEquals(true, stickyTrailSlotVisible(8))
        assertEquals(false, stickyTrailSlotVisible(9))
    }

    @Test
    fun railFractions_ergonomic() {
        // 竖屏不凝缩：占比 0.78、底距 120（审计全修止于签排上方）
        assertEquals(0.78f, RAIL_FRACTION_PORTRAIT)
        assertEquals(0.84f, RAIL_FRACTION_LANDSCAPE)
        assertEquals(120, RAIL_BOTTOM_INSET_DP)
    }

    @Test
    fun railPlacement_portrait_bottomAlignedInThumbArc() {
        // Bob 设备推算：竖屏列表容器约 789dp，rail 容器
        // = 列表高 − 底距 56 = 733dp；占比 0.78 → 高约 572dp，
        // 顶边约屏高 31%，仍在拇指可达区。
        val (top, height) = railPlacement(
            containerHeightPx = 733f,
            fraction = RAIL_FRACTION_PORTRAIT,
            itemCount = 29,
            visible = true,
            maxRowHeightPx = 32f,
        )
        assertEquals(571.7f, height, 0.1f)
        assertEquals(161.3f, top, 0.1f)
        // 底对齐：顶 + 高 = 容器高
        assertEquals(733f, top + height, 0.1f)
        // 29 项槽高 ≥17.4 全字母门槛，不凝缩
        assertTrue(height / 29 >= RAIL_GLYPH_NEEDED_SP)
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(height, itemCount = 29, fontScale = 1f)
        )
    }

    @Test
    fun railPlacement_manyItems_stillFullLetters() {
        // 满配 32 项槽高约 17.9dp 仍过门槛，竖屏全字母不凝缩
        val (_, height) = railPlacement(733f, RAIL_FRACTION_PORTRAIT, 32, true, 32f)
        assertTrue(height / 32 >= RAIL_GLYPH_NEEDED_SP)
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(height, itemCount = 32, fontScale = 1f)
        )
        // 字母与系统字号解耦固定绘制（2026-12-24）：系统字体 1.3
        // 时判定仍按固定倍率，竖屏满配全字母不凝缩
        assertEquals(1f, RAIL_LABEL_FONT_SCALE)
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(height, itemCount = 32, fontScale = RAIL_LABEL_FONT_SCALE)
        )
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(height, itemCount = 29, fontScale = RAIL_LABEL_FONT_SCALE)
        )
    }

    @Test
    fun railForceFull_realDeviceHeight_neverCondensed() {
        // Bob 真机实测（2026-12-24）：显示放大屏高约 803dp，rail 高
        // 约 496dp，29 项槽高 17.07dp < 17.4 门槛——660 只解耦字号
        // 仍凝缩。竖屏强制全字母后任何项数都不折叠。
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(496f, itemCount = 29, fontScale = 1f)
        )
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(496f, itemCount = 29, fontScale = 1f, forceFull = true)
        )
        assertEquals(
            RailDisplayMode.FULL,
            railDisplayMode(496f, itemCount = 32, fontScale = 1.3f, forceFull = true)
        )
        // 横屏不强制：矮容器仍凝缩
        assertEquals(
            RailDisplayMode.CONDENSED,
            railDisplayMode(286f, itemCount = 29, fontScale = 1f, forceFull = false)
        )
    }

    @Test
    fun railLabelFontSp_fitsSlotNoClip() {
        // 槽高充足回 14sp；真机槽高 16.5dp 时约 13.2sp，盒高
        // 1.17×字号 < 槽高不裁；极矮槽夹 11sp 下限
        assertEquals(14f, railLabelFontSp(20f), 0.01f)
        assertEquals(13.25f, railLabelFontSp(16.5f), 0.01f)
        assertTrue(railLabelFontSp(16.5f) * 1.17f < 16.5f)
        assertTrue(railLabelFontSp(15.5f) * 1.17f < 15.5f)
        assertEquals(11f, railLabelFontSp(10f), 0.01f)
        assertEquals(14f, railLabelFontSp(0f), 0.01f)
    }

    @Test
    fun railPlacement_fewItems_rowCapNotStretched() {
        // 字母少时行高封顶 32dp，整列靠下收紧不拉满
        val (top, height) = railPlacement(733f, RAIL_FRACTION_PORTRAIT, 10, true, 32f)
        assertEquals(320f, height, 0.1f)
        assertEquals(413f, top, 0.1f)
    }

    @Test
    fun railPlacement_landscape() {
        // 横屏容器约 340dp，占比 0.84 → 高约 286dp，顶边下沉；
        // 凝缩 12 槽槽高约 24dp，段标签装得下
        val (top, height) = railPlacement(
            containerHeightPx = 340f,
            fraction = RAIL_FRACTION_LANDSCAPE,
            itemCount = 28,
            visible = true,
            maxRowHeightPx = 32f,
        )
        assertEquals(285.6f, height, 0.1f)
        assertEquals(54.4f, top, 0.1f)
        assertTrue(height / 12 >= 20f)
    }

    @Test
    fun railPlacement_invisibleTrigger_matchesVisible() {
        // 左侧隐形触发区同占比同容器时落位与可见 rail 一致
        // （项目多到行高封顶不生效时严格相等）
        val visible = railPlacement(733f, RAIL_FRACTION_PORTRAIT, 29, true, 32f)
        val invisible = railPlacement(733f, RAIL_FRACTION_PORTRAIT, 29, false, 32f)
        assertEquals(visible, invisible)
    }

    @Test
    fun stickyTrail_window_continuousStreamDropRight() {
        // 连续流容量 9 格：左→右最新→最旧，超量右端丢弃，不用 +N
        assertEquals(emptyList<Int>(), stickyTrailWindowIndices(0))
        assertEquals(listOf(0), stickyTrailWindowIndices(1))
        assertEquals(listOf(2, 1, 0), stickyTrailWindowIndices(3))
        assertEquals((8 downTo 0).toList(), stickyTrailWindowIndices(9))
        assertEquals((9 downTo 1).toList(), stickyTrailWindowIndices(10))
        assertEquals((19 downTo 11).toList(), stickyTrailWindowIndices(20))
    }

    @Test
    fun stickyTrail_starRetainsAtTop_pushedOutOnScrollUp() {
        // 星保留（Bob 2026-12-28）：星是流中一员，上滑可被逐格
        // 挤右直至挤出；下滑随流回来，回退到顶保留首槽不消失，
        // 与右侧齿轮对称。流下标 0 恒为星徽章（段序星标打头）。
        fun badge(b: AppCenterStickyBadge) = AppCenterStickyTrailEntry(
            AppCenterStickySection(
                badge = b, headerIndex = 0, appStartIndex = 1, apps = emptyList()
            )
        )
        val star = badge(AppCenterStickyBadge.Dock)
        // 回退到顶：passed 空、星是待收元素 → 首槽 0 可见（可点跳星标组）
        assertTrue(stickyTrailRetainsStarAtTop(0, star))
        assertEquals(listOf(0 to 0), stickyTrailRenderSlots(0, star))
        assertTrue(stickyTrailSlotVisible(stickyTrailRenderSlots(0, star).single().second))
        // 刚上滑一格：星已入轨仍在首槽，与保留态同位不跳
        assertEquals(false, stickyTrailRetainsStarAtTop(1, badge(AppCenterStickyBadge.Unread)))
        assertEquals(0, stickyTrailRenderSlots(1, null).single { it.first == 0 }.second)
        // 继续上滑：星被逐格挤右，passed=9 时在末槽 8 仍可见
        assertEquals(8, stickyTrailRenderSlots(9, null).single { it.first == 0 }.second)
        // passed=10：星挤出窗口，只剩容量外退出候选槽 9 不可见
        val pushedOut = stickyTrailRenderSlots(10, null).single { it.first == 0 }
        assertEquals(AppCenterStickyTrailCapacity, pushedOut.second)
        assertEquals(false, stickyTrailSlotVisible(pushedOut.second))
        // 下滑回退：passed 10→9 星随流回来到末槽，再回顶到首槽保留
        assertTrue(stickyTrailWindowIndices(9).contains(0))
        assertEquals(false, stickyTrailWindowIndices(10).contains(0))
        // 无星标组不凭空造星：待收是信封/字母时照旧候选槽 -1 不可见，
        // 信封不因星保留回退成固定首槽
        assertEquals(false, stickyTrailRetainsStarAtTop(0, badge(AppCenterStickyBadge.Unread)))
        assertEquals(
            listOf(0 to -1),
            stickyTrailRenderSlots(0, badge(AppCenterStickyBadge.Unread))
        )
        assertEquals(false, stickyTrailRetainsStarAtTop(0, null))
        assertEquals(emptyList<Pair<Int, Int>>(), stickyTrailRenderSlots(0, null))
    }

    @Test
    fun stickyEntryPassed_centerCrossing() {
        // item 在首个可见项之前：已收；正是首个且滚过一半：收；
        // 刚开始滚：还没；还在下面：没
        assertTrue(stickyEntryPassed(10, 56f, 11, 0))
        assertTrue(stickyEntryPassed(11, 56f, 11, 29))
        assertEquals(false, stickyEntryPassed(11, 56f, 11, 20))
        assertEquals(false, stickyEntryPassed(12, 56f, 11, 50))
        // 组标行高 36 同口径
        assertTrue(stickyEntryPassed(10, 36f, 10, 19))
        assertEquals(false, stickyEntryPassed(10, 36f, 10, 10))
    }

    @Test
    fun stickyTrail_fixedSlotWidth_leftAxisAligned() {
        // 槽宽固定 28（图标 22＋间距 6），位置只由槽序决定，宽度永不收放
        assertEquals(28, AppCenterStickyTrailSlotDp)
        assertEquals(0, stickyTrailSlotXDp(0))
        assertEquals(28, stickyTrailSlotXDp(1))
        assertEquals(224, stickyTrailSlotXDp(8))
        assertEquals(-28, stickyTrailSlotXDp(-1))
        // 首格左边缘与下方应用行图标列左轴重合（52dp）
        assertEquals(AppCenterIconAxisDp, AppCenterStickyTrailStartDp)
        assertEquals(52, AppCenterStickyTrailStartDp)
    }

    @Test
    fun stickyTrail_entryContinuous_neighborWave_exitLag() {
        // 入轨映射：行中心距切断边 56→0dp 进度 0→1 线性连续，
        // 倒滚原路回；图标 40→22、下移 56→0 同步。
        assertEquals(0f, stickyTrailEntryProgress(56f), 0.001f)
        assertEquals(0.5f, stickyTrailEntryProgress(28f), 0.001f)
        assertEquals(1f, stickyTrailEntryProgress(0f), 0.001f)
        assertEquals(1f, stickyTrailEntryProgress(-10f), 0.001f)
        assertEquals(0f, stickyTrailEntryProgress(100f), 0.001f)
        assertEquals(0f, stickyTrailEntryProgress(Float.NaN), 0.001f)
        assertEquals(40f, stickyTrailEntryIconDp(0f), 0.001f)
        assertEquals(31f, stickyTrailEntryIconDp(0.5f), 0.001f)
        assertEquals(22f, stickyTrailEntryIconDp(1f), 0.001f)
        assertEquals(56f, stickyTrailEntrySinkDp(0f), 0.001f)
        assertEquals(0f, stickyTrailEntrySinkDp(1f), 0.001f)
        // 邻居让位：逐格延迟 12ms、振幅 0.85^n 衰减
        assertEquals(0L, stickyTrailNeighborDelayMs(0))
        assertEquals(12L, stickyTrailNeighborDelayMs(1))
        assertEquals(96L, stickyTrailNeighborDelayMs(8))
        assertEquals(1f, stickyTrailNeighborAmplitude(0), 0.001f)
        assertEquals(0.85f, stickyTrailNeighborAmplitude(1), 0.001f)
        assertEquals(0.85f * 0.85f, stickyTrailNeighborAmplitude(2), 0.001f)
        assertTrue(stickyTrailNeighborAmplitude(8) < 0.3f)
        // 落槽弹簧/出轨规格
        assertEquals(0.9f, StickyTrailSpringDamping, 0f)
        assertEquals(420f, StickyTrailSpringStiffness, 0f)
        assertEquals(0.88f, StickyTrailExitScale, 0f)
        assertEquals(160, StickyTrailExitMs)
        // 快滑滞后上限 1 格（28dp），停稳追平不积压
        assertEquals(28f, stickyTrailClampLagDp(0f, 56f), 0.001f)
        assertEquals(84f, stickyTrailClampLagDp(112f, 56f), 0.001f)
        assertEquals(50f, stickyTrailClampLagDp(50f, 56f), 0.001f)
    }

    @Test
    fun bottomCollapse_focusDriven_chipsThenSearch() {
        // 方签：0→0.35 下沉 0→28 淡出，之后完全沉出（半收起定格）
        assertEquals(0f, bottomChipsCollapse(0f).sinkDp, 0.001f)
        assertEquals(1f, bottomChipsCollapse(0f).alpha, 0.001f)
        assertEquals(14f, bottomChipsCollapse(0.175f).sinkDp, 0.001f)
        assertEquals(0.5f, bottomChipsCollapse(0.175f).alpha, 0.001f)
        assertEquals(28f, bottomChipsCollapse(0.35f).sinkDp, 0.001f)
        assertEquals(0f, bottomChipsCollapse(0.35f).alpha, 0.001f)
        assertEquals(28f, bottomChipsCollapse(1f).sinkDp, 0.001f)
        // 搜索竖屏：0.35 前只淡到 0.2 不位移，之后下沉淡出
        assertEquals(0f, bottomSearchCollapse(0.35f, false).sinkDp, 0.001f)
        assertEquals(0.2f, bottomSearchCollapse(0.35f, false).alpha, 0.001f)
        assertEquals(14f, bottomSearchCollapse(0.675f, false).sinkDp, 0.001f)
        assertEquals(0.1f, bottomSearchCollapse(0.675f, false).alpha, 0.001f)
        assertEquals(28f, bottomSearchCollapse(1f, false).sinkDp, 0.001f)
        assertEquals(0f, bottomSearchCollapse(1f, false).alpha, 0.001f)
        // 横屏搜索只淡不沉
        assertEquals(0f, bottomSearchCollapse(1f, true).sinkDp, 0.001f)
        assertEquals(0.2f, bottomSearchCollapse(0.35f, true).alpha, 0.001f)
        assertEquals(0f, bottomSearchCollapse(1f, true).alpha, 0.001f)
        // 轨迹 focus 上移规格
        assertEquals(6f, RailWaveSpec.TRAIL_FOCUS_LIFT_DP, 0f)
    }

    @Test
    fun railWave_peak64_sigma_physicalDistance() {
        // v3（Bob 拍板峰值并到 64）：位移=64×focus×exp(-dy²/2σ²)，
        // σ=51.75dp 绝对宽，dy 手指物理距离；纯位移不放大。
        assertEquals(64f, RailWaveSpec.PEAK_DP, 0f)
        assertEquals(51.75f, RailWaveSpec.SIGMA_DP, 0f)
        assertEquals(64f, railWaveOffsetDp(0f, 1f), 0.001f)
        // dy=σ 时 64×exp(-0.5)≈38.8；dy=2σ 时 64×exp(-2)≈8.7
        assertEquals(38.82f, railWaveOffsetDp(51.75f, 1f), 0.05f)
        assertEquals(38.82f, railWaveOffsetDp(-51.75f, 1f), 0.05f)
        assertEquals(8.66f, railWaveOffsetDp(103.5f, 1f), 0.05f)
        // 列表滑动 focus 0.35：峰值 22.4；常态归零；远处不动
        assertEquals(22.4f, railWaveOffsetDp(0f, 0.35f), 0.001f)
        assertEquals(0f, railWaveOffsetDp(0f, 0f), 0f)
        assertTrue(railWaveOffsetDp(200f, 1f) < 0.1f)
        assertEquals(0f, railWaveOffsetDp(Float.MAX_VALUE, 1f), 0f)
        // 纵向散开旧 8dp/槽物理换算：dy=σ 峰值约 14dp、封顶 16
        assertEquals(0f, railWaveSpreadDp(0f, 1f), 0f)
        assertEquals(13.97f, railWaveSpreadDp(51.75f, 1f), 0.05f)
        assertEquals(-13.97f, railWaveSpreadDp(-51.75f, 1f), 0.05f)
        assertTrue(railWaveSpreadDp(18f, 1f) > 0f)
        assertEquals(0f, railWaveSpreadDp(Float.MAX_VALUE, 1f), 0f)
        // 聚焦淡出按 dy 连续：常态 0.55、波心 1、远处 0.10
        assertEquals(0.55f, railWaveAlpha(0f, 0f), 0.001f)
        assertEquals(1f, railWaveAlpha(0f, 1f), 0.001f)
        assertEquals(0.10f, railWaveAlpha(200f, 1f), 0.01f)
        assertTrue(railWaveAlpha(18f, 1f) > railWaveAlpha(36f, 1f))
    }

    @Test
    fun railFocus_oneStateMachine_threeEntries() {
        // 一套设计：点按/滑动/列表滑动同一 focus（0/0.35/1）
        assertEquals(0f, railFocusTarget(scrolling = false, railPressed = false), 0f)
        assertEquals(0.35f, railFocusTarget(scrolling = true, railPressed = false), 0f)
        assertEquals(1f, railFocusTarget(scrolling = false, railPressed = true), 0f)
        assertEquals(1f, railFocusTarget(scrolling = true, railPressed = true), 0f)
        // chrome 只改透明度：0→全显、0.35→20%、1→全隐，连续插值
        assertEquals(1f, railChromeAlphaForFocus(0f), 0.001f)
        assertEquals(0.2f, railChromeAlphaForFocus(0.35f), 0.001f)
        assertEquals(0f, railChromeAlphaForFocus(1f), 0.001f)
        assertTrue(railChromeAlphaForFocus(0.17f) in 0.2f..1f)
        // 其他组原位淡出：选中恒全显、无选中全显、focus=1 非选中全隐
        assertEquals(1f, railOtherGroupAlpha(1f, isSelected = true, hasSelection = true), 0f)
        assertEquals(1f, railOtherGroupAlpha(1f, isSelected = false, hasSelection = false), 0f)
        assertEquals(1f, railOtherGroupAlpha(0.35f, isSelected = false, hasSelection = true), 0f)
        assertEquals(0f, railOtherGroupAlpha(1f, isSelected = false, hasSelection = true), 0.001f)
        // 对齐房子定位线：房子槽中心由 rail 落位公式实时算。
        // 竖屏容器 680（屏 800−底距 120）、占比 0.78、32 槽：
        // rail 高 530.4、顶边 149.6、槽高 16.575，房子中心
        // ≈157.9（约屏高 20%）；组头半高 16，下移量 ≈141.9。
        val houseCenter = railHouseSlotCenterYPx(
            containerHeightPx = 680f,
            fraction = RAIL_FRACTION_PORTRAIT,
            slotCount = 32,
            maxRowHeightPx = 32f,
        )
        assertEquals(157.9f, houseCenter, 0.1f)
        assertEquals(
            141.9f,
            railFocusTranslationPx(houseCenter, headerHalfHeightPx = 16f),
            0.1f,
        )
        // 尾部组滚不到顶：锚点偏移越大下移越小，夹到 0 停最高处
        assertEquals(
            41.9f,
            railFocusTranslationPx(houseCenter, 16f, anchorOffsetPx = 100),
            0.1f,
        )
        assertEquals(
            0f,
            railFocusTranslationPx(houseCenter, 16f, anchorOffsetPx = 200),
            0f,
        )
        // 横屏凝缩：容器 288（屏高 360−底距 72）、占比 0.84、
        // 11 槽：rail 高 241.9、顶边 46.1、槽高 22，房子中心 ≈57.1
        assertEquals(
            57.1f,
            railHouseSlotCenterYPx(288f, RAIL_FRACTION_LANDSCAPE, 11, 32f),
            0.1f,
        )
        assertEquals(0f, railHouseSlotCenterYPx(0f, 0.78f, 32, 32f), 0f)
        assertEquals(0f, railHouseSlotCenterYPx(680f, 0.78f, 0, 32f), 0f)
        // 跨组交叉淡化约 80ms：新组 0.25→1、旧组 1→0
        assertEquals(80L, RailWaveSpec.CROSSFADE_MS)
        assertEquals(0.25f, railCrossfadeAlpha(0f, true, false), 0f)
        assertEquals(1f, railCrossfadeAlpha(1f, true, false), 0f)
        assertEquals(1f, railCrossfadeAlpha(0f, false, true), 0f)
        assertEquals(0f, railCrossfadeAlpha(1f, false, true), 0f)
        assertEquals(1f, railCrossfadeAlpha(0f, false, false), 0f)
        // 弹簧临界阻尼 k=1000
        assertEquals(1000f, RailWaveSpec.SPRING_STIFFNESS, 0f)
        assertEquals(1f, RailWaveSpec.SPRING_DAMPING_RATIO, 0f)
        // 快滑震动节流 70ms
        assertTrue(railShouldTick(1000L, 0L))
        assertTrue(!railShouldTick(1050L, 1000L))
        assertTrue(railShouldTick(1070L, 1000L))
    }

    @Test
    fun railScrollWaveCenter_continuousInterpolation_noStep() {
        // 列表滑动波心：相邻组槽间按滚动进度连续插值，不组级跳；
        // focus 0.35 波幅不变（22.4 上一测已锁），字母滑动/点按不动。
        val starts = listOf(
            RailItem.Letter('A') to 0f,
            RailItem.Letter('B') to 10f,
            RailItem.Letter('C') to 25f,
        )
        assertEquals(
            RailScrollWaveCenter(RailItem.Letter('A'), RailItem.Letter('B'), 0f),
            railScrollWaveCenter(starts, 0f),
        )
        assertEquals(
            RailScrollWaveCenter(RailItem.Letter('A'), RailItem.Letter('B'), 0.5f),
            railScrollWaveCenter(starts, 5f),
        )
        assertEquals(
            RailScrollWaveCenter(RailItem.Letter('B'), RailItem.Letter('C'), 0f),
            railScrollWaveCenter(starts, 10f),
        )
        // 首组前停首组、末组后停末组；空表/NaN 无波心
        assertEquals(
            RailScrollWaveCenter(RailItem.Letter('A'), RailItem.Letter('A'), 0f),
            railScrollWaveCenter(starts, -3f),
        )
        assertEquals(
            RailScrollWaveCenter(RailItem.Letter('C'), RailItem.Letter('C'), 0f),
            railScrollWaveCenter(starts, 100f),
        )
        assertEquals(null, railScrollWaveCenter(emptyList(), 0f))
        assertEquals(null, railScrollWaveCenter(starts, Float.NaN))
        // 跨组无台阶：槽中心 A=100/B=120/C=140，位置扫过 B 起点
        // 前后波心 y 连续且单调（旧组级跳会在 10 处瞬移 20）
        fun centerY(position: Float): Float {
            val center = railScrollWaveCenter(starts, position)!!
            val slotY = mapOf(
                RailItem.Letter('A') to 100f,
                RailItem.Letter('B') to 120f,
                RailItem.Letter('C') to 140f,
            )
            return railWaveCenterYLerp(
                slotY[center.from], slotY[center.to], center.progress
            )!!
        }
        assertEquals(110f, centerY(5f), 0.001f)
        assertTrue(kotlin.math.abs(centerY(9.99f) - centerY(10f)) < 0.1f)
        assertTrue(kotlin.math.abs(centerY(10f) - centerY(10.01f)) < 0.1f)
        var previous = centerY(0f)
        var position = 0.25f
        while (position <= 25f) {
            val y = centerY(position)
            assertTrue(y >= previous)
            assertTrue(y - previous < 1f)
            previous = y
            position += 0.25f
        }
        // 一端缺槽退另一端；progress 越界夹紧
        assertEquals(120f, railWaveCenterYLerp(null, 120f, 0.5f))
        assertEquals(100f, railWaveCenterYLerp(100f, null, 0.5f))
        assertEquals(null, railWaveCenterYLerp(null, null, 0.5f))
        assertEquals(120f, railWaveCenterYLerp(100f, 120f, 2f))
        // 滚动位置：下标＋已滚出比例，跨项连续
        assertEquals(3.5f, railScrollPosition(3, 26, 52), 0.001f)
        assertEquals(4f, railScrollPosition(3, 52, 52), 0.001f)
        assertEquals(4f, railScrollPosition(4, 0, 52), 0.001f)
        assertEquals(3f, railScrollPosition(3, 26, 0), 0.001f)
        assertEquals(3f, railScrollPosition(3, -10, 52), 0.001f)
    }

    @Test
    fun landscapeGridItemRows_fullRowLabels_wrapApps() {
        // 横屏行模拟：标签整行、应用 8 列换行，波心行进度连续
        val app = LandscapeGridItem.App(
            com.bobot.ailauncher.data.AppInfo(
                "com.example.a", "A",
                android.graphics.drawable.ColorDrawable(),
            )
        )
        val items = buildList {
            add(LandscapeGridItem.GroupLabel("A"))
            repeat(9) { add(app) }
            add(LandscapeGridItem.GroupLabel("B"))
            add(app)
            add(LandscapeGridItem.FoldHeader(count = 2, expanded = false))
        }
        assertEquals(
            listOf(0, 1, 1, 1, 1, 1, 1, 1, 1, 2, 3, 4, 5),
            landscapeGridItemRows(items),
        )
        assertEquals(emptyList<Int>(), landscapeGridItemRows(emptyList()))
    }

    @Test
    fun railFocusSection_emptyLetterNearest_semanticsKept() {
        val letters = setOf('A', 'C', 'P')
        assertEquals(RailItem.Letter('C'), railFocusSection(RailItem.Letter('B'), letters, false))
        assertEquals(RailItem.Letter('P'), railFocusSection(RailItem.Letter('Z'), letters, false))
        assertEquals(RailItem.Star, railFocusSection(RailItem.Star, letters, false))
        assertEquals(RailItem.Unread, railFocusSection(RailItem.Unread, letters, false))
        assertEquals(RailItem.Fold, railFocusSection(RailItem.Fold, letters, false))
        assertEquals(null, railFocusSection(RailItem.Eye, letters, false))
        assertEquals(RailItem.Eye, railFocusSection(RailItem.Eye, letters, true))
        assertEquals(null, railFocusSection(RailItem.House, letters, true))
        assertEquals(null, railFocusSection(null, letters, true))
    }

    @Test
    fun railFocusWindow_slotIndex() {
        // 全字母：每字母一槽；凝缩：段内字母归段槽；无聚焦 -1
        val items = buildRailItems(
            hasDock = true, letters = listOf('A', 'B', 'C', 'F'),
            hasHidden = true, hasFold = false, hasUnread = true
        )
        val full = railDisplaySlots(items, RailDisplayMode.FULL)
        assertEquals(-1, railFocusSlotIndex(-1, full))
        items.forEachIndexed { i, _ ->
            assertEquals(i, railFocusSlotIndex(i, full))
        }
        val condensed = railDisplaySlots(items, RailDisplayMode.CONDENSED)
        val letterB = items.indexOfFirst { it is RailItem.Letter && it.char == 'B' }
        val letterF = items.indexOfFirst { it is RailItem.Letter && it.char == 'F' }
        // A/B/C 同段槽，F 在下一段槽
        assertEquals(
            railFocusSlotIndex(items.indexOfFirst {
                it is RailItem.Letter && it.char == 'A'
            }, condensed),
            railFocusSlotIndex(letterB, condensed)
        )
        assertTrue(railFocusSlotIndex(letterF, condensed) >
            railFocusSlotIndex(letterB, condensed))
    }

    @Test
    fun listTopPadding_breathingOnly_noMaskBand() {
        // 665/666 回归：DstIn 消隐遮罩两版真机都把整列应用擦没，
        // 遮罩机制已整体撤除。列表顶部只留 8dp 呼吸距（659 定），
        // 不再为遮罩带让出 28dp；首行静止完整可见、滚动硬切。
        assertEquals(8, AppCenterListTopPaddingDp)
    }

    private fun chipCard(
        id: String,
        kind: SmartCardKind = SmartCardKind.CALENDAR,
        action: SmartCardAction = SmartCardAction.CalendarEvent(1L, null),
        appearFromMs: Long = 0L,
        deadlineMs: Long = 10_000L,
        actionLabel: String = "加入会议",
        target: TargetApp? = TargetApp("com.example", "飞书")
    ) = SmartCard(
        id = id, kind = kind, sourceLabel = "日历", fact = "会",
        prep = null, actionLabel = actionLabel, sortMs = 0L,
        deadlineMs = deadlineMs, action = action, sourceKey = id,
        appearFromMs = appearFromMs, targetApp = target
    )

    @Test
    fun highConfidenceChip_onlyPreciseNextSteps() {
        val bill = chipCard("bill", kind = SmartCardKind.BILL,
            actionLabel = "去还款")
        val meeting = chipCard("meet",
            action = SmartCardAction.CalendarEvent(7L, "https://meet.example"))
        val noLink = chipCard("nolink",
            action = SmartCardAction.CalendarEvent(7L, null),
            actionLabel = "看日程")
        val reminder = chipCard("rem", kind = SmartCardKind.APPOINTMENT,
            action = SmartCardAction.CreateReminder(
                0L, 1L, "体检", null, null, false,
                SmartCardAction.Dial("10000")),
            actionLabel = "帮我建提醒")
        val notif = chipCard("notif", kind = SmartCardKind.NOTIFICATION,
            actionLabel = "打开看看")
        // 账单还款/会议可加入出签
        assertEquals("bill",
            (highConfidenceIntentChip(listOf(bill), 1_000L) as? IntentChip.Card)?.card?.id)
        assertEquals("meet",
            (highConfidenceIntentChip(listOf(meeting), 1_000L) as? IntentChip.Card)?.card?.id)
        // 无链接看日程、通知空泛、过期/未到窗不出
        assertEquals(null, highConfidenceIntentChip(listOf(noLink), 1_000L))
        assertEquals(null, highConfidenceIntentChip(listOf(notif), 1_000L))
        assertEquals(null, highConfidenceIntentChip(
            listOf(chipCard("x", kind = SmartCardKind.BILL,
                actionLabel = "去还款", deadlineMs = 500L)), 1_000L))
        // 预约建提醒仅已授权可直接建时出
        assertEquals(null,
            highConfidenceIntentChip(listOf(reminder), 1_000L))
        assertEquals("rem", (highConfidenceIntentChip(
            listOf(reminder), 1_000L, reminderReady = true)
            as? IntentChip.Card)?.card?.id)
        // 无卡不出（未读永不补位）
        assertEquals(null, highConfidenceIntentChip(emptyList(), 1_000L))
        // 临近出发有地点出导航签；远/无地点不出
        val ev = com.bobot.ailauncher.data.CalEvent(
            title = "去机场", begin = 1_000L + 30 * 60_000L,
            end = 1_000L + 90 * 60_000L, location = "宝安机场",
            allDay = false, eventId = 9L)
        assertEquals("导航去宝安机场", highConfidenceIntentChip(
            emptyList(), 1_000L, events = listOf(ev))?.label)
        assertEquals(null, highConfidenceIntentChip(
            emptyList(), 1_000L,
            events = listOf(ev.copy(begin = 1_000L + 3 * 3600_000L,
                end = 1_000L + 4 * 3600_000L))))
        assertEquals(null, highConfidenceIntentChip(
            emptyList(), 1_000L,
            events = listOf(ev.copy(location = ""))))
        // 未接来电 2 小时内回拨；快递待取件查看（无跳转不出）
        val missed = chipCard("miss", kind = SmartCardKind.MISSED_CALL,
            action = SmartCardAction.Dial("13800000000"),
            actionLabel = "回拨")
        assertEquals("miss", (highConfidenceIntentChip(
            listOf(missed), 1_000L) as? IntentChip.Card)?.card?.id)
    }

    @Test
    fun intentChipLabel_targetPlusAction_noDuplicate() {
        assertEquals("飞书 · 加入会议", intentChipLabel(chipCard("a")))
        assertEquals("加入会议", intentChipLabel(chipCard("a", target = null)))
        assertEquals(
            "飞书会议",
            intentChipLabel(chipCard("a", actionLabel = "飞书会议"))
        )
    }

    @Test
    fun intentBottomFade_monotonicTopClearBottomSolid() {
        val alphas = intentBottomFadeAlphas()
        assertEquals(0f, alphas.first())
        assertEquals(1f, alphas.last())
        assertTrue(alphas.zipWithNext().all { (a, b) -> b > a })
        assertEquals(104, IntentBottomFadeHeightDp)
    }

    @Test
    fun bottomBarPadding_chipsAddHeight() {
        assertEquals(84, appCenterBottomBarPaddingDp(0, true))
        assertEquals(84, appCenterBottomBarPaddingDp(1, false))
        assertEquals(128, appCenterBottomBarPaddingDp(1, true))
        assertEquals(84, appCenterBottomBarPaddingDp(1, true, collapsed = true))
    }

    @Test
    fun intentBarCollapse_scrollIntentThresholds() {
        // 上滑累计超 48 收起；未超不收；反向先抵消
        var r = intentBarCollapsedAfterScroll(false, 0f, 30f, false, 48f)
        assertEquals(false, r.first)
        r = intentBarCollapsedAfterScroll(false, r.second, 30f, false, 48f)
        assertEquals(true, r.first)
        // 停留不弹回；下滑累计超 48 展开；回顶立即展开
        r = intentBarCollapsedAfterScroll(true, 0f, 0f, false, 48f)
        assertEquals(true, r.first)
        r = intentBarCollapsedAfterScroll(true, 0f, -30f, false, 48f)
        assertEquals(true, r.first)
        r = intentBarCollapsedAfterScroll(true, r.second, -30f, false, 48f)
        assertEquals(false, r.first)
        r = intentBarCollapsedAfterScroll(true, 0f, 10f, true, 48f)
        assertEquals(false, r.first)
    }

    @Test
    fun intentBarWidth_centeredDeductsRail() {
        // 改版收窄：竖屏 411 宽扣两侧 64 预留，右端不压字母、居中
        assertEquals(283, intentBarExpandedWidthDp(411, false))
        // 横屏限 560；窄屏不小于收起钮
        assertEquals(560, intentBarExpandedWidthDp(911, true))
        assertEquals(48, intentBarExpandedWidthDp(100, false))
        assertEquals(36, IntentChipHeightDp)
        assertEquals(48, IntentChipTouchHeightDp)
        assertEquals(48, IntentBarCollapsedSizeDp)
    }

    @Test
    fun verbOrder_habitFirstUnreadCappedBoost() {
        // 习惯分主导：做(100) > 聊(10+未读7*2=24) > 看(0+封顶20)
        val order = verbOrderByHabit(
            listOf(AppVerb.CHAT, AppVerb.WATCH, AppVerb.WORK),
            mapOf(AppVerb.CHAT to 10.0, AppVerb.WORK to 100.0),
            mapOf(AppVerb.CHAT to 7, AppVerb.WATCH to 99)
        )
        assertEquals(listOf(AppVerb.WORK, AppVerb.CHAT, AppVerb.WATCH), order)
        // 无数据按词表序稳定
        assertEquals(
            listOf(AppVerb.CHAT, AppVerb.WATCH),
            verbOrderByHabit(listOf(AppVerb.WATCH, AppVerb.CHAT), emptyMap(), emptyMap())
                .sortedBy { it.ordinal }
        )
        // 分类即搜索缩小：签 36、搜索圆 40，触控仍 48
        assertEquals(36, VerbChipSizeDp)
        assertEquals(11, VerbChipCornerDp)
        assertEquals(40, SearchButtonVisualDp)
        assertEquals(48, VerbChipTouchDp)
    }

    @Test
    fun verbChipsPeek_halfChipExposedWhenOverflow() {
        // 步距 54、视觉 36：容器 247dp 装 9 签，收口到
        // 4 整签 + 下一签半露 18dp = 234dp
        assertEquals(234, verbChipsPeekWidthDp(247, 9))
        // 容器 196dp：3 整签 + 半露 = 180dp
        assertEquals(180, verbChipsPeekWidthDp(196, 9))
        // 全部装得下不收口：4 签总宽 210dp <= 247dp
        assertEquals(247, verbChipsPeekWidthDp(247, 4))
        // 恰好装满不收口
        assertEquals(210, verbChipsPeekWidthDp(210, 4))
        // 无签/异常宽原样返回
        assertEquals(247, verbChipsPeekWidthDp(247, 0))
        assertEquals(0, verbChipsPeekWidthDp(0, 9))
    }

    @Test
    fun filterTitle_fullWordNoSearchPrefix() {
        // 一字签标题写完整词，不刻意加「搜」字；AI/关键字同逻辑
        assertEquals("聊天 · 6 个应用", verbFilterTitle(AppVerb.CHAT, 6))
        assertEquals("办公 · 3 个应用", verbFilterTitle(AppVerb.WORK, 3))
        assertEquals("AI 应用 · 5 个应用", aiFilterTitle(5))
        assertEquals("「微」· 2 个应用", keywordFilterTitle("微", 2))
    }

    @Test
    fun imeClosingToZero_onlyWhenDroppingToZero() {
        // 键盘收起到零：下界 0 且高度明显下降
        assertTrue(imeClosingToZero(0, 800, 700))
        // 键盘升起：高度上升不算
        assertTrue(!imeClosingToZero(0, 0, 300))
        assertTrue(!imeClosingToZero(0, 800, 800))
        // 表情面板调高/换输入法：下界不为 0 不算
        assertTrue(!imeClosingToZero(400, 800, 600))
    }

    @Test
    fun appCenterBackLayer_oneLayerAtATime() {
        // 分类筛选态：清空回初始
        assertEquals(
            AppCenterBackLayer.ClearFilter,
            appCenterBackLayer(filterActive = true, searchOpen = false, query = "")
        )
        // 键盘/搜索态（有查询）：关搜索落结果页，查询保留
        assertEquals(
            AppCenterBackLayer.CloseSearch,
            appCenterBackLayer(filterActive = false, searchOpen = true, query = "微信")
        )
        // 结果页（有查询、搜索已关）：清空回初始，不跳主页
        assertEquals(
            AppCenterBackLayer.ClearQuery,
            appCenterBackLayer(filterActive = false, searchOpen = false, query = "微信")
        )
        // 初始态：不接，落主页
        assertEquals(
            AppCenterBackLayer.PassThrough,
            appCenterBackLayer(filterActive = false, searchOpen = false, query = "")
        )
        // 展开态（筛选生效中点搜索展开）：返回先收搜索、
        // 筛选保留回分类签排，不直接清空
        assertEquals(
            AppCenterBackLayer.CloseSearch,
            appCenterBackLayer(filterActive = true, searchOpen = true, query = "")
        )
    }

    @Test
    fun entryMethod_cycleSpreadSelectYield() {
        // 每次进入铺开；操作选定方式，选中操作面保留其他让步
        assertEquals(
            EntryMethod.Scroll,
            entryMethodOnEvent(EntryMethod.Spread, EntryEvent.ListScroll)
        )
        assertEquals(
            EntryMethod.Letter,
            entryMethodOnEvent(EntryMethod.Spread, EntryEvent.LetterPress)
        )
        assertEquals(
            EntryMethod.Category,
            entryMethodOnEvent(EntryMethod.Spread, EntryEvent.ChipSelect)
        )
        assertEquals(
            EntryMethod.Search,
            entryMethodOnEvent(EntryMethod.Scroll, EntryEvent.SearchOpen)
        )
        // 分类结果里滑动/行动作仍是分类，签排不收
        assertEquals(
            EntryMethod.Category,
            entryMethodOnEvent(EntryMethod.Category, EntryEvent.ListScroll)
        )
        assertEquals(
            EntryMethod.Category,
            entryMethodOnEvent(EntryMethod.Category, EntryEvent.RowAction)
        )
        // 搜索结果里滑动仍是搜索
        assertEquals(
            EntryMethod.Search,
            entryMethodOnEvent(EntryMethod.Search, EntryEvent.ListScroll)
        )
        // 行动作非分类时收起让步；字母后滑动转滚动（签已收）
        assertEquals(
            EntryMethod.Scroll,
            entryMethodOnEvent(EntryMethod.Spread, EntryEvent.RowAction)
        )
        assertEquals(
            EntryMethod.Scroll,
            entryMethodOnEvent(EntryMethod.Letter, EntryEvent.ListScroll)
        )
        // 再点选中签取消、清空回初始：重新铺开
        assertEquals(
            EntryMethod.Spread,
            entryMethodOnEvent(EntryMethod.Category, EntryEvent.ChipCancel)
        )
        assertEquals(
            EntryMethod.Spread,
            entryMethodOnEvent(EntryMethod.Search, EntryEvent.ClearAll)
        )
        // 分类里点搜索打字转搜索方式
        assertEquals(
            EntryMethod.Search,
            entryMethodOnEvent(EntryMethod.Category, EntryEvent.SearchOpen)
        )
    }

    @Test
    fun chipsBarMode_entryCycleShownSearchOnlyExpandedTyping() {
        fun mode(
            m: EntryMethod, open: Boolean = false,
            q: String = "", filter: Boolean = false,
        ) = chipsBarMode(m, open, q, filter)
        // 进入铺开、分类签排常驻
        assertEquals(ChipsBarMode.Shown, mode(EntryMethod.Spread))
        assertEquals(
            ChipsBarMode.Shown,
            mode(EntryMethod.Category, filter = true)
        )
        // 滚动/字母锁存收起只剩搜索
        assertEquals(ChipsBarMode.SearchOnly, mode(EntryMethod.Scroll))
        assertEquals(ChipsBarMode.SearchOnly, mode(EntryMethod.Letter))
        // 点搜索方签＋输入；打字方签沉下；清空回来
        assertEquals(
            ChipsBarMode.Expanded,
            mode(EntryMethod.Search, open = true)
        )
        assertEquals(
            ChipsBarMode.SearchTyping,
            mode(EntryMethod.Search, open = true, q = "微")
        )
        // 搜索关闭查询还在只剩 ×；筛选还在回分类签排；
        // 都没有保持收起不自动铺开
        assertEquals(
            ChipsBarMode.SearchOnly,
            mode(EntryMethod.Search, q = "微")
        )
        assertEquals(
            ChipsBarMode.Shown,
            mode(EntryMethod.Search, filter = true)
        )
        assertEquals(ChipsBarMode.SearchOnly, mode(EntryMethod.Search))
        assertEquals(true, chipsBarShowsChips(ChipsBarMode.Shown))
        assertEquals(true, chipsBarShowsChips(ChipsBarMode.Expanded))
        assertEquals(false, chipsBarShowsChips(ChipsBarMode.SearchOnly))
        assertEquals(false, chipsBarShowsChips(ChipsBarMode.SearchTyping))
        // 搜索按钮：有查询变 ×，分类时保持放大镜
        assertEquals(true, searchButtonShowsClear("微"))
        assertEquals(false, searchButtonShowsClear(""))
        // 左右滑引导：用过永不演、减动态不演、不溢出不演
        assertEquals(true, chipsGuideShouldPlay(false, false, true))
        assertEquals(false, chipsGuideShouldPlay(true, false, true))
        assertEquals(false, chipsGuideShouldPlay(false, true, true))
        assertEquals(false, chipsGuideShouldPlay(false, false, false))
    }

    @Test
    fun verbAssignOrder_selectedFirstMultiSelect() {
        // AI＋动词多选并列排前，其余随后；不设「全部」选项
        val order = verbAssignOrder(inAi = true, current = AppVerb.WORK)
        assertEquals(
            listOf(VerbAssignItem.Ai, VerbAssignItem.Verb(AppVerb.WORK)),
            order.take(2)
        )
        assertEquals(9, order.size)
        val none = verbAssignOrder(inAi = false, current = null)
        assertEquals(VerbAssignItem.Ai, none.first())
    }

    @Test
    fun dockLongPressCardWidth_narrowFourChipsShortcutExpands() {
        // 无快捷窄卡 184 露 4 签＋半签；快捷文字长撑宽、上限 280
        assertEquals(184, dockLongPressCardWidthDp(emptyList()))
        assertEquals(200, dockLongPressCardWidthDp(listOf("扫一扫")))
        assertEquals(228, dockLongPressCardWidthDp(listOf("发起视频会议", "扫一扫")))
        assertEquals(280, dockLongPressCardWidthDp(listOf("这是一个特别特别长的快捷方式名字啊")))
    }

    @Test
    fun keyboardTopBar_marginApproximatesKeyInset() {
        // 输入态 B：内框边距按屏宽比例近似键位内缩，夹 8–24
        assertEquals(10, keyboardTopBarInnerMarginDp(411))
        assertEquals(22, keyboardTopBarInnerMarginDp(911))
        assertEquals(8, keyboardTopBarInnerMarginDp(200))
        assertEquals(24, keyboardTopBarInnerMarginDp(1600))
        assertEquals(58, KeyboardTopBarHeightDp)
    }

    @Test
    fun stickyBadge_matchesRailFocus() {
        fun entry(badge: AppCenterStickyBadge, letter: Char? = null) =
            AppCenterStickyTrailEntry(
                AppCenterStickySection(
                    badge = badge, letter = letter,
                    headerIndex = 0, appStartIndex = 1, apps = emptyList()
                )
            )
        assertTrue(stickyBadgeMatchesRailFocus(
            entry(AppCenterStickyBadge.Letter, 'B'), RailItem.Letter('B')))
        assertFalse(stickyBadgeMatchesRailFocus(
            entry(AppCenterStickyBadge.Letter, 'B'), RailItem.Letter('C')))
        assertTrue(stickyBadgeMatchesRailFocus(
            entry(AppCenterStickyBadge.Unread), RailItem.Unread))
        assertTrue(stickyBadgeMatchesRailFocus(
            entry(AppCenterStickyBadge.Dock), RailItem.Star))
        assertFalse(stickyBadgeMatchesRailFocus(
            entry(AppCenterStickyBadge.Letter, 'B'), null))
        assertFalse(stickyBadgeMatchesRailFocus(
            entry(AppCenterStickyBadge.Letter, 'B'), RailItem.House))
    }

    @Test
    fun unreadRedesign_overviewFoldPreview() {
        assertEquals(3, unreadVisibleCount(5, expanded = false))
        assertEquals(5, unreadVisibleCount(5, expanded = true))
        assertEquals(2, unreadVisibleCount(2, expanded = false))
        assertEquals("还有 2 个应用有未读 ›", unreadFoldText(5, false))
        assertEquals("收起未读 ›", unreadFoldText(5, true))
        assertEquals(null, unreadFoldText(3, false))
        assertEquals("账号与邮箱已更新。", unreadPreviewShortSentence("账号与邮箱已更新。后面还有长尾"))
        assertEquals("OpenAI 的圣诞更新", unreadPreviewShortSentence("OpenAI 的圣诞更新"))
        assertEquals("第一行", unreadPreviewShortSentence("第一行\n第二行"))
    }

    @Test
    fun pullDown_overscrollAccumulatesAndFires() {
        // Bob 2026-12-27：停在星标首行往下最多到那、轨里只剩星。
        // overscroll 余量累计越阈值触发，不认精确到顶。
        var r = pullDownAccumAfterOverscroll(0f, 120f, 270f)
        assertEquals(120f, r.first, 0.01f)
        assertFalse(r.second)
        // 手指抖动上滑余量按量抵扣不清零
        r = pullDownAccumAfterOverscroll(r.first, -20f, 270f)
        assertEquals(100f, r.first, 0.01f)
        assertFalse(r.second)
        r = pullDownAccumAfterOverscroll(r.first, 200f, 270f)
        assertEquals(0f, r.first, 0.01f)
        assertTrue(r.second)
        // 负累计钳零，不欠账
        r = pullDownAccumAfterOverscroll(0f, -50f, 270f)
        assertEquals(0f, r.first, 0.01f)
        assertFalse(r.second)
    }
}
