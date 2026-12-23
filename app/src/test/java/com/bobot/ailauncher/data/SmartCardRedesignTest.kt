package com.bobot.ailauncher.data

import androidx.compose.ui.unit.dp
import com.bobot.ailauncher.ui.glass.BackdropKind
import com.bobot.ailauncher.ui.smartcard.SmartCardActionRowMinHeight
import com.bobot.ailauncher.ui.smartcard.SmartCardContentPadding
import com.bobot.ailauncher.ui.smartcard.SmartCardHeight
import com.bobot.ailauncher.ui.smartcard.SmartCardLandscapeHeight
import com.bobot.ailauncher.ui.smartcard.SmartCardRowGap
import com.bobot.ailauncher.ui.smartcard.SmartCardStackTopGap
import com.bobot.ailauncher.ui.smartcard.SmartCardSubtitleEndInset
import com.bobot.ailauncher.ui.smartcard.SmartCardTitleRowHeight
import com.bobot.ailauncher.ui.smartcard.smartCardFactAreaHeight
import com.bobot.ailauncher.ui.smartcard.smartCardBodySnapHeightPx
import com.bobot.ailauncher.ui.smartcard.smartCardHeight
import com.bobot.ailauncher.ui.smartcard.smartCardTintAlpha
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 智能卡片样式重设计单测（Bob 2026-11-11 批准，设计稿 smart-card-redesign.md；
 * 第十六批跟进：卡高 192dp＋正文区至少 3 行＋小标搬到标题行右上角）。
 *
 * 布局本身 JVM 测不到（Compose 排版），锁死的是数值一级：
 * ①卡高固定 192dp（8dp 网格）；②正文区至少 3 行高（算式 192－28－20－48－16
 * ＝80dp ≥ 72dp 的 3 行下限）；③小标右端内收 16dp（右缘距卡右缘 30dp）；
 * ④呼吸描边已删（2026-11-21，Stageshow 桌面优化 3.2：光晕常量与
 * breathingBorderModifier 整条拿掉，卡片靠玻璃面＋抬起阴影立住；残留引用
 * 即编不过）；⑤暖灰衬底透明度全档 0.90（第五十八批：模糊实测约零、教堂靠
 * 衬底藏，透光约 9%，见 GlassPolicy.cardGlassObjectResidual）；⑥叠层与 hero 的间距 8dp（8dp 网格）。
 * 正文 15sp Medium、去截断、卡内滚动、露边无字、小标换位本身是 Compose
 * 排版／绘制行为，见收据的 diff 复核＋Bob 真机验收。
 */
class SmartCardRedesignTest {

    // ---------- 卡高固定 192dp ----------

    @Test
    fun cardHeight_is192dp() {
        assertEquals(192.dp, SmartCardHeight)
    }

    @Test
    fun cardHeight_isOn8dpGrid() {
        assertEquals(0, SmartCardHeight.value.toInt() % 8)
    }

    // ---------- 正文区至少 3 行高 ----------

    @Test
    fun factArea_isAtLeastThreeLines() {
        // 实卡算式：192（卡高）－28（上下内边距 14×2）－20（标题行）
        // －48（按钮行）－16（行距 8×2）＝80dp；Body 15sp／24sp 行高，
        // 3 行下限 72dp，80dp 是 3.3 行。
        assertEquals(80.dp, smartCardFactAreaHeight())
        assertTrue(smartCardFactAreaHeight() >= 72.dp)
    }

    // ---------- 横屏窄矮卡（2026-12-15 Bob 选定 B 版 480×160） ----------

    @Test
    fun landscapeCardHeight_is160dp() {
        assertEquals(160.dp, SmartCardLandscapeHeight)
        assertEquals(0, SmartCardLandscapeHeight.value.toInt() % 8)
        assertEquals(160.dp, smartCardHeight(isLandscape = true))
        assertEquals(192.dp, smartCardHeight(isLandscape = false))
    }

    @Test
    fun landscapeFactArea_isTwoLines() {
        // 横屏算式：160（卡高）－28（内边距）－20（标题行）－48（按钮行）
        // －16（行距）＝48dp；Body 24sp 行高，正好 2 行下限，超了卡内滚动。
        assertEquals(48.dp, smartCardFactAreaHeight(SmartCardLandscapeHeight))
        assertTrue(smartCardFactAreaHeight(SmartCardLandscapeHeight) >= 48.dp)
    }

    @Test
    fun factArea_constantsMatchLayout() {
        // 算式与布局同源的常量：内边距 14dp、标题行 20dp、按钮行 48dp、
        // 行距 8dp——布局里用的就是这组值（改一处就要改算式）。
        assertEquals(14.dp, SmartCardContentPadding)
        assertEquals(20.dp, SmartCardTitleRowHeight)
        assertEquals(48.dp, SmartCardActionRowMinHeight)
        assertEquals(8.dp, SmartCardRowGap)
    }

    // ---------- 小标搬到标题行右上角 ----------

    @Test
    fun subtitleEndInset_is16dp() {
        // 小标右端再向内收 16dp（第二十七批：角标已删，内收只作右端留白）。
        assertEquals(16.dp, SmartCardSubtitleEndInset)
    }

    @Test
    fun subtitleRightEdge_is30dpFromCardEdge() {
        // 小标右缘距卡右缘＝14dp 内边距＋16dp 内收＝30dp。
        assertEquals(30.dp, SmartCardContentPadding + SmartCardSubtitleEndInset)
    }

    @Test
    fun subtitleEndInset_isOn8dpGrid() {
        assertEquals(0, SmartCardSubtitleEndInset.value.toInt() % 8)
    }

    // ---------- 呼吸描边已删（2026-11-21，Stageshow 桌面优化 3.2） ----------
    // 光晕常量（SmartCardHaloColor／Stroke／MinAlpha／MaxAlpha／PeriodMs）
    // 与 breathingBorderModifier 整条拿掉；SmartCardHaloTest.kt 整文件已删。
    // 残留引用即编不过（编译锁死），此处不再留断言。

    // ---------- 暖灰衬底透明度 ----------

    @Test
    fun tintAlpha_texturedBackdrop_is090() {
        // 第五十八批（Bob 2026-11-30 22:04 实拍：587 玻璃「效果差得有点远」）：
        // 587 的模糊 80dp 在真机渲染里约等于零（塔身／树干对比几乎未衰减），
        // 衬底才是工作的杠杆；藏教堂只能靠衬底：0.60→0.90（透光约 9%），
        // 无文字带标准差 11.7→约 2.9、塔身 +40→约 +10，验算见
        // GlassPolicy.cardGlassObjectResidual。代价：雪地淡蓝只剩约 9%。
        assertEquals(0.90f, smartCardTintAlpha(BackdropKind.TEXTURED), 0.001f)
    }

    @Test
    fun tintAlpha_flatBackdrop_is090() {
        // 低对比环境同样走 0.90 全档，卡面不因壁纸种类变通透度。
        assertEquals(0.90f, smartCardTintAlpha(BackdropKind.FLAT), 0.001f)
    }

    @Test
    fun tintAlpha_noBackdropState_is090() {
        // 玻璃状态没提供（无模糊可读）同样走 0.90 全档，三档同值。
        assertEquals(0.90f, smartCardTintAlpha(null), 0.001f)
    }

    @Test
    fun tintAlpha_uniformAcrossBackdropKinds() {
        // 方框根因是衬底不够遮壁纸明暗：三档必须同值，卡面通透度
        // 不随壁纸种类漂移，否则换壁纸又框出矩形。
        assertEquals(
            smartCardTintAlpha(BackdropKind.TEXTURED),
            smartCardTintAlpha(BackdropKind.FLAT), 0.001f
        )
        assertEquals(
            smartCardTintAlpha(BackdropKind.TEXTURED),
            smartCardTintAlpha(null), 0.001f
        )
    }

    // ---------- 叠层与 hero 的间距 ----------

    @Test
    fun stackTopGap_is8dp() {
        assertEquals(8.dp, SmartCardStackTopGap)
    }

    @Test
    fun stackTopGap_isOn8dpGrid() {
        assertEquals(0, SmartCardStackTopGap.value.toInt() % 8)
    }

    @Test
    fun bodySnapHeight_wholeLinesOnly() {
        // 竖屏正文区 80dp、行高 24：吸附到 72（正好 3 行），第三行
        // 完整、第四行整行藏起，不露半行（Bob 2026-12-23 实拍）。
        assertEquals(72f, smartCardBodySnapHeightPx(80f, 24f), 0.01f)
        // 横屏 48dp 正好 2 行，不吸附。
        assertEquals(48f, smartCardBodySnapHeightPx(48f, 24f), 0.01f)
        // 字体放大 1.3：行高 31.2，80dp 只装 2 整行。
        assertEquals(62.4f, smartCardBodySnapHeightPx(80f, 31.2f), 0.01f)
        // 装不下一整行时原样返回，不把视口撑出卡片。
        assertEquals(20f, smartCardBodySnapHeightPx(20f, 24f), 0.01f)
        assertEquals(0f, smartCardBodySnapHeightPx(0f, 24f), 0.01f)
    }
}
