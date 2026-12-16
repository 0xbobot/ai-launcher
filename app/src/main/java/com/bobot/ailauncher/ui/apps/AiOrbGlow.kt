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
 * 同款感修正（Bob 2026-12-17 真机反馈「这是同款吗，怎么感觉
 * 不对」）：旧版两处圆心都在容器角外（程序坞右下角外、菜单
 * 左下角外），只看得到角部渐变/横带，看不到「一团光」的圆形
 * 衰减。统一几何语言：两处圆心都在容器内、圆形衰减完整可
 * 见，共用同一套停靠点与峰值口径，只差圆心位置与半径系数。
 *
 * 静态背景，不做呼吸动画（动画原则：只动必须动的东西）。
 * 颜色走主题金 Accent，不新造色值；参数在此收口。
 */

/**
 * 光晕峰值透明度（圆心处）：圆心移入容器后略升让光团可辨，
 * 仍克制不抢图标，叠在 AI 页暖 tint 之上。两处同值。
 */
const val AI_ORB_GLOW_PEAK_ALPHA = 0.45f

/**
 * 程序坞 AI 页光晕圆心（相对内容宽高比例）：在面板内右下区域，
 * 光团主体落在玻璃内、右下图标后有柔光；横屏竖列同比例沉
 * 列底内侧。
 */
val AI_ORB_GLOW_DOCK_CENTER_FRACTION = Offset(0.88f, 0.92f)

/** 程序坞 AI 页光晕半径系数：半径 = 面板内容长边 × 此系数。 */
const val AI_ORB_GLOW_DOCK_RADIUS_FACTOR = 0.45f

/**
 * 菜单标记项光晕圆心：左半中心（书签+文案之后），光团圆形
 * 衰减在左半内可见。
 */
val AI_ORB_GLOW_MENU_CENTER_FRACTION = Offset(0.5f, 0.5f)

/**
 * 菜单标记项光晕半径系数：半径 = 左半长边 × 此系数，向右
 * 羽化到分隔线前，不侵入「卸载」半、不再横带硬切。
 */
const val AI_ORB_GLOW_MENU_RADIUS_FACTOR = 0.82f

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
 * 同款金色光晕背景：以 [centerFraction]（相对自身宽高的比例
 * 坐标，圆心在容器内）为圆心画径向渐变，画在内容之下。
 * 程序坞 AI 页圆心在面板内右下，随分页内容横移、被玻璃 clip
 * 裁切；菜单标记项圆心在左半中心，柔光向右羽化到分隔线前，
 * 不侵入「卸载」半。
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
