package com.bobot.ailauncher.ui.apps

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * AI 页光球背景（Bob 2026-12-16 选定 ②呼吸光球）：程序坞 AI 页
 * 右下沉一团极柔金色径向光晕，长按菜单「AI 应用」标记项按钮
 * 背景做同款光晕——标记动作与目的地页靠同一团光关联，用户不
 * 用学。菜单图标不换（书签金实心=已标记/灰书签加=未标记）。
 *
 * 静态背景，不做呼吸动画（动画原则：只动必须动的东西）。
 * 颜色走主题金 Accent，不新造色值；透明度/半径系数在此收口，
 * 程序坞与菜单共用同一套停靠点，只差锚点与半径系数。
 */

/** 光晕峰值透明度（中心处）：克制不抢图标，叠在 AI 页暖 tint 之上。 */
const val AI_ORB_GLOW_PEAK_ALPHA = 0.38f

/** 程序坞 AI 页光晕半径系数：半径 = 面板内容长边 × 此系数。 */
const val AI_ORB_GLOW_DOCK_RADIUS_FACTOR = 0.62f

/** 菜单标记项光晕半径系数：左半较窄，半径放大到柔光铺满左半。 */
const val AI_ORB_GLOW_MENU_RADIUS_FACTOR = 1.1f

/**
 * 光晕径向停靠点（相对半径的比例 → 峰值透明度占比）：中心最浓、
 * 向外羽化到全透明，无硬边。纯数据，单测锁单调衰减与末端归零。
 */
val AI_ORB_GLOW_STOPS: List<Pair<Float, Float>> = listOf(
    0f to 1f,
    0.4f to 0.45f,
    0.75f to 0.12f,
    1f to 0f,
)

/** 光晕半径（px，纯函数）：长边 × 系数，尺寸为零时不画。 */
fun aiOrbGlowRadiusPx(widthPx: Float, heightPx: Float, factor: Float): Float =
    maxOf(widthPx, heightPx) * factor

/**
 * 同款金色光晕背景：以 [centerFraction]（相对自身宽高的比例坐标，
 * 可略出界）为圆心画径向渐变，画在内容之下。程序坞 AI 页锚
 * 右下角（1,1），随分页内容横移、被玻璃 clip 裁切；菜单标记项
 * 锚左下角（0,1），柔光向右羽化到分隔线前，不侵入「卸载」半。
 */
fun Modifier.aiOrbGlow(
    color: Color,
    centerFraction: Offset,
    radiusFactor: Float,
    peakAlpha: Float = AI_ORB_GLOW_PEAK_ALPHA,
): Modifier = drawBehind {
    val radius = aiOrbGlowRadiusPx(size.width, size.height, radiusFactor)
    if (radius <= 0f || peakAlpha <= 0f) return@drawBehind
    val center = Offset(
        size.width * centerFraction.x,
        size.height * centerFraction.y,
    )
    drawRect(
        brush = Brush.radialGradient(
            colorStops = AI_ORB_GLOW_STOPS
                .map { (stop, share) ->
                    stop to color.copy(alpha = peakAlpha * share)
                }
                .toTypedArray(),
            center = center,
            radius = radius,
        )
    )
}
