package com.bobot.ailauncher.ui.apps

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.bobot.ailauncher.data.CardBandPx
import com.bobot.ailauncher.ui.smartcard.SmartCardStackSideMargin
import com.bobot.ailauncher.ui.theme.AILauncherType
import com.bobot.ailauncher.ui.theme.MotionTokens
import com.bobot.ailauncher.ui.theme.PetMotion
import com.bobot.ailauncher.ui.theme.confirmHaptic
import com.bobot.ailauncher.ui.theme.tickHaptic
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bobot.ailauncher.ui.theme.AILauncherColors
import com.bobot.ailauncher.ui.theme.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** v0.40.1：rail 所在的一侧（左右双 rail 常驻，不再需要设置里选惯用手） */
internal enum class RailSide { LEFT, RIGHT }

/**
 * rail 人体工学占比（Bob 2026-12-23「字母导航要按人体工学的位置排放，
 * 不要拉太高了」＋同日晚「竖屏下尽量别收」）：整列底对齐，高度收进
 * 拇指自然弧但竖屏不凝缩——竖屏占比 0.78、底距 56dp，rail 高约
 * 572dp，满配 32 项槽高约 17.9dp 仍 ≥17.4 全字母门槛，顶边约屏高
 * 31% 仍在拇指可达区（0.68 版高约 488dp、29 项即凝缩，已作废）；
 * 字母与系统字号解耦固定绘制（RAIL_LABEL_FONT_SCALE，2026-12-24），
 * 系统字体放大也不凝缩。横屏
 * 0.84 不动。四处同改：应用中心竖屏/横屏、首页选择器竖屏/横屏
 * （+竖屏左侧隐形触发区同值同底距，触摸映射与可见 rail 严格对齐）。
 */
internal const val RAIL_FRACTION_PORTRAIT = 0.78f
internal const val RAIL_FRACTION_LANDSCAPE = 0.84f

/** rail 底距（竖屏）：整列底边距容器底 56dp，避手势条、落拇指区。 */
internal const val RAIL_BOTTOM_INSET_DP = 56

/**
 * rail 纵向落位纯函数（JVM 单测锁）：容器高×占比＝rail 高（可见 rail
 * 另按项目数×32dp 行高封顶，字母少不拉满），底对齐，顶边＝容器高−rail 高。
 * 返回 (topPx, heightPx)。
 */
internal fun railPlacement(
    containerHeightPx: Float,
    fraction: Float,
    itemCount: Int,
    visible: Boolean,
    maxRowHeightPx: Float,
): Pair<Float, Float> {
    if (containerHeightPx <= 0f || itemCount <= 0) return containerHeightPx to 0f
    val raw = containerHeightPx * fraction
    val height = if (visible) minOf(raw, itemCount * maxRowHeightPx) else raw
    return (containerHeightPx - height) to height
}

/**
 * v0.67.13（Bob）：rail 滑动项——房子/收藏/字母/隐藏都在一条导航里滑动到达
 */
internal sealed interface RailItem {
    data object House : RailItem
    data object Star : RailItem
    data class Letter(val char: Char) : RailItem
    data object Eye : RailItem
    // 折叠组（419）：收纳盒专位，点按滚到折叠组头
    data object Fold : RailItem
    // 未读组（Bob 2026-11-07 晚）：信封专位，点按滚到未读组头
    data object Unread : RailItem
    // 分隔线专位已取消（凝缩索引，Bob 2026-12-05）：分隔槽吃整槽高度
    // 且不可触摸，视觉间隔改用槽内留白，见 RailItems.buildRailItems。
}

/**
 * 均匀槽映射纯函数：y 落第几个等高槽。凝缩索引下槽＝显示槽
 * （[RailDisplaySlot]，段槽内再细分精确字母，见 railItemIndexAt）；
 * JVM 单测覆盖（见 RailIndexTest、RailCardBandTest）。
 * [y] 为 rail 容器内纵坐标（px），[railTopPx] 为 rail 顶边，[railHpx] 为 rail 高。
 */
internal fun railIndexAt(y: Float, railTopPx: Float, railHpx: Float, size: Int): Int {
    if (size <= 0 || railHpx <= 0f) return 0
    return (((y - railTopPx) / railHpx) * size).toInt().coerceIn(0, size - 1)
}

/**
 * 分段触摸层 y 换算（2026-12-03，首页 picker 按点与气泡错位修，纯函数，
 * JVM 单测覆盖见 RailCardBandTest）：
 * 卡带分段后各段 pointerInput 报的是段内局部 y（相对该段顶边），而
 * indexAt/handleDragY 要的是 rail 容器内 y；须加上段顶在 rail 容器内
 * 的偏移（上段 0、中段 band.first、下段 band.second）。不加时中/下段
 * 的 y 偏小、railIndexAt 得负数夹到 0（房子），气泡钉在房子上不动
 * （Bob 2026-12-03 录像：手指在 P 区、气泡在房子上）。
 */
internal fun railTouchY(localY: Float, segmentTopPx: Float): Float =
    localY + segmentTopPx

/**
 * 智能卡片叠层带换算（451，纯函数，JVM 单测覆盖见 RailCardBandTest）：
 * 卡片叠层在根坐标里的上下缘 → rail 本地坐标里的带。[cardBandInRoot]
 * 为 (top, bottom) 根坐标 px，[railTopInRoot] 为 rail 顶在根坐标里的 y，
 * [railHeightPx] 为 rail 高。返回 (top, bottom) 本地 px（已夹到
 * [0, railHeightPx]）；无卡、或带与 rail 无交集时返回 null（不断带）。
 */
internal fun cardBandInRail(
    cardBandInRoot: Pair<Float, Float>?,
    railTopInRoot: Float,
    railHeightPx: Float
): Pair<Float, Float>? {
    if (cardBandInRoot == null || railHeightPx <= 0f) return null
    val top = (cardBandInRoot.first - railTopInRoot).coerceIn(0f, railHeightPx)
    val bottom = (cardBandInRoot.second - railTopInRoot).coerceIn(0f, railHeightPx)
    if (bottom <= top) return null
    return top to bottom
}

/**
 * 卡片带在 rail 宽度内的横向重叠（2026-12-01，首页 picker 气泡修，纯函数，
 * JVM 单测覆盖见 RailCardBandTest）：
 * 卡片右缘 [cardRightInRoot] 与 rail 左缘 [railLeftInRoot] 的差，夹到
 * [0, railWidthPx]。返回 rail 左侧应断开触摸的宽度（卡片覆盖的部分）；
 * 剩余右侧仍保留触摸（长按选应用）。
 * 451 只断上下缘、断满 rail 宽——卡片只盖住 rail 左侧一部分，右侧本应
 * 保留长按触发；断满宽导致卡带高度内 rail 长按永远不触发、picker 字母
 * 与气泡出不来（Bob 2026-12-01 录像）。卡片不与 rail 重叠时返回 0
 * （不断带）；卡片盖满 rail 时返回 railWidthPx（整条断开，与 451 同）。
 */
internal fun cardBandOverlapWidthPx(
    cardRightInRoot: Float,
    railLeftInRoot: Float,
    railWidthPx: Float
): Float {
    if (railWidthPx <= 0f) return 0f
    return (cardRightInRoot - railLeftInRoot).coerceIn(0f, railWidthPx)
}

/**
 * 卡片带中段触摸宽度（2026-12-03，问题 2，纯函数，JVM 单测覆盖见
 * RailCardBandTest）：
 * 卡片带在 rail 宽内的重叠 [bandOverlapPx] 决定断开区（Spacer）宽、
 * 剩余为触摸 Box 宽；但 cardStackBandPx.right 是卡片槽位右缘（满宽）、
 * 不是视觉卡片右缘——视觉卡片两侧各留 SmartCardStackSideMargin
 * （24dp），竖屏时 overlap 会算满整条 rail 宽、触摸 Box 只剩 0dp
 * （Bob 2026-12-03：卡带高度内右侧长按不唤起字母导航；上下段正常，
 * 横屏卡片够不到 rail、不受影响）。视觉卡片右缘 = 槽位右缘 − 该边距，
 * rail 最右侧该宽内无卡片按钮，触摸 Box 至少保留 [minTouchWidthPx]；
 * 返回触摸 Box 应占的宽度（px）。调用方据此封顶 Spacer 宽，触摸层向
 * 卡片侧只扩到不盖住按钮的位置（451 的断开原则不变）。
 */
internal fun cardBandTouchWidthPx(
    bandOverlapPx: Float,
    railWidthPx: Float,
    minTouchWidthPx: Float
): Float {
    if (railWidthPx <= 0f) return 0f
    val floor = minOf(minTouchWidthPx, railWidthPx)
    return (railWidthPx - bandOverlapPx).coerceIn(floor, railWidthPx)
}

/**
 * 凝缩索引触摸映射（Bob 2026-12-05 定，纯函数，JVM 单测覆盖见
 * RailIndexTest）：静止只画段锚点（[RailDisplaySlot]），触摸仍落到
 * 精确字母——y 先落显示槽，段槽内再按段内有应用字母数均分比例落点
 * （点 A–D 槽上部到 A、下部到 D）。各项目触摸区在 rail 高内连续
 * 分区、顺序与项目表一致，相邻段衔接无跳变（A–D 槽底＝段尾字母、
 * 紧邻 E–H 槽顶＝段首字母）。
 * [y] 为 rail 容器内纵坐标（px），[railTopPx] 为 rail 顶边，
 * [railHpx] 为 rail 高，返回项目表下标。
 */
internal fun railItemIndexAt(
    y: Float,
    railTopPx: Float,
    railHpx: Float,
    slots: List<RailDisplaySlot>
): Int {
    if (slots.isEmpty() || railHpx <= 0f) return 0
    val slotIdx = railIndexAt(y, railTopPx, railHpx, slots.size)
    return when (val slot = slots[slotIdx]) {
        is RailDisplaySlot.Icon -> slot.itemIndex
        is RailDisplaySlot.Segment -> {
            val slotHpx = railHpx / slots.size
            val frac = ((y - railTopPx - slotIdx * slotHpx) / slotHpx)
                .coerceIn(0f, 0.999999f)
            slot.letterIndices[(frac * slot.letterIndices.size).toInt()
                .coerceIn(0, slot.letterIndices.size - 1)]
        }
    }
}

/**
 * 项目触摸区（凝缩索引，纯函数）：返回 (顶边 y, 区高 px)，图标槽整槽
 * 一区、段槽按段内字母均分；下标不在槽表内返回 null（调用方兜底）。
 * 顶边与中心两处取位共用这一份槽位遍历，不再各写一遍。
 */
private fun railItemZone(
    index: Int,
    railTopPx: Float,
    railHpx: Float,
    slots: List<RailDisplaySlot>
): Pair<Float, Float>? {
    val slotHpx = railHpx / slots.size
    slots.forEachIndexed { s, slot ->
        when (slot) {
            is RailDisplaySlot.Icon ->
                if (slot.itemIndex == index) {
                    return (railTopPx + s * slotHpx) to slotHpx
                }
            is RailDisplaySlot.Segment -> {
                val pos = slot.letterIndices.indexOf(index)
                if (pos >= 0) {
                    val zoneHpx = slotHpx / slot.letterIndices.size
                    return (railTopPx + s * slotHpx + pos * zoneHpx) to zoneHpx
                }
            }
        }
    }
    return null
}

/**
 * 项目触摸区顶边 y（凝缩索引，纯函数）：死区滞后判边界用。
 * 下标不在槽表内时返回 rail 底边（调用方下标恒有效，此为兜底）。
 */
internal fun railItemTopY(
    index: Int,
    railTopPx: Float,
    railHpx: Float,
    slots: List<RailDisplaySlot>
): Float {
    if (slots.isEmpty() || railHpx <= 0f) return railTopPx
    return railItemZone(index, railTopPx, railHpx, slots)?.first
        ?: (railTopPx + railHpx)
}

/**
 * 项目触摸区中心 y（凝缩索引，纯函数）：气泡定位与波浪中心用——
 * 气泡对准精确字母的触摸区中心，不是段槽中心。
 */
internal fun railItemCenterY(
    index: Int,
    railTopPx: Float,
    railHpx: Float,
    slots: List<RailDisplaySlot>
): Float {
    if (slots.isEmpty() || railHpx <= 0f) return railTopPx
    return railItemZone(index, railTopPx, railHpx, slots)
        ?.let { (top, zoneHpx) -> top + zoneHpx / 2f }
        ?: (railTopPx + railHpx)
}

/**
 * 带死区滞后的凝缩映射（纯函数）：手指在项目触摸区边界 ±[deadPx]
 * 内晃动时保持 [lastIndex] 不切换，须越过边界 [deadPx] 才换项目；
 * [lastIndex] < 0 时无滞后。语义与旧均匀行映射版一致，边界改按
 * 凝缩触摸区顶边算（段内字母区比槽窄，死区仍为绝对 px）。
 */
internal fun railItemIndexAtWithDeadZone(
    y: Float,
    railTopPx: Float,
    railHpx: Float,
    slots: List<RailDisplaySlot>,
    lastIndex: Int,
    deadPx: Float
): Int {
    val raw = railItemIndexAt(y, railTopPx, railHpx, slots)
    if (lastIndex < 0 || raw == lastIndex) return raw
    val boundaryY = railItemTopY(maxOf(raw, lastIndex), railTopPx, railHpx, slots)
    val crossed = if (raw > lastIndex) y > boundaryY + deadPx else y < boundaryY - deadPx
    return if (crossed) raw else lastIndex
}

/**
 * 波浪 sigma（以槽为单位，纯函数）：波形绝对宽度恒定约 51.8dp
 * （旧行距约 11.5dp×sigma 4.5 行），槽高随模式变化时按槽高换算——
 * 凝缩槽约 32dp 时 sigma 约 1.6 槽、全字母槽约 20dp 时约 2.6 槽，
 * 两种模式波形观感一致。夹在 [1.2, 4.5] 防极端槽高下波形失真。
 */
internal fun railWaveSigmaSlots(slotHeightDp: Float): Float =
    if (slotHeightDp <= 0f) 1.6f
    else (51.75f / slotHeightDp).coerceIn(1.2f, 4.5f)

/**
 * 聚焦窗淡出曲线（Bob 2026-12-24 选 A＋气泡居中，结合自有设计不照抄
 * 参考）：scrub 时整列不挪位置，只做对比度减法——聚焦槽全亮，
 * ±1 槽 0.55、±2 槽 0.28、其余 0.10，非聚焦信息退后，清晰来自
 * 「其他退后」；松手（[focusSlot] < 0）全亮恢复。距离以显示槽为
 * 单位，凝缩段同理（聚焦字母所在段距离 0）。纯函数单测锁。
 */
internal fun railFocusAlpha(slotIndex: Int, focusSlot: Int): Float {
    if (focusSlot < 0) return 1f
    return when (kotlin.math.abs(slotIndex - focusSlot)) {
        0 -> 1f
        1 -> 0.55f
        2 -> 0.28f
        else -> 0.10f
    }
}

/**
 * 中心锚定偏移（Bob 2026-12-24「继续做 B」，结合自有设计不照抄
 * 参考）：scrub 时字母列整体垂直偏移向 rail 中心靠拢，聚焦槽
 * 尽量落到中间区域（与居中气泡同高），但偏移封顶 rail 高
 * [RAIL_CENTER_ANCHOR_CAP_FRACTION]（25%）——不完全居中、整列
 * 不大平移，手指与字母的对应关系不断开。聚焦在上半列下移、
 * 下半列上移；松手（[focusSlot] < 0）偏移归零回位。触摸映射
 * 不随偏移走（仍按静止槽位落点）。纯函数单测锁封顶。
 */
internal const val RAIL_CENTER_ANCHOR_CAP_FRACTION = 0.25f

internal fun railCenterAnchorOffsetPx(
    focusSlot: Int,
    slotCount: Int,
    railHeightPx: Float,
): Float {
    if (focusSlot < 0 || slotCount <= 0 || railHeightPx <= 0f) return 0f
    val slotHeightPx = railHeightPx / slotCount
    val focusCenterPx = (focusSlot + 0.5f) * slotHeightPx
    val capPx = railHeightPx * RAIL_CENTER_ANCHOR_CAP_FRACTION
    return (railHeightPx / 2f - focusCenterPx).coerceIn(-capPx, capPx)
}

/** 显示槽下标：聚焦项目落在第几个显示槽（凝缩段内字母归其段槽）。 */
internal fun railFocusSlotIndex(itemIndex: Int, slots: List<RailDisplaySlot>): Int {
    if (itemIndex < 0) return -1
    slots.forEachIndexed { s, slot ->
        when (slot) {
            is RailDisplaySlot.Icon -> if (slot.itemIndex == itemIndex) return s
            is RailDisplaySlot.Segment -> if (itemIndex in slot.letterIndices) return s
        }
    }
    return -1
}

/**
 * rail 字母字体（纯函数，供单测）：2026-11-21 曾定宋体，2026-12-05
 * Bob 真机反馈段标签「字体有的宽有的窄、没有精致的感觉」——宋体
 * 西文字形宽窄不一，换无衬线（AILauncherType.RailLabel token，
 * 气泡 RailBubble 同族）。WaveRail 由应用中心竖屏／横屏与首页
 * 选择器共用，一处改、四处同改（字母导航四处同步，Bob 2026-10-25
 * 永久规则）。当前字母气泡里的字母是同一字母，同一字体。
 */
internal fun railLetterFontFamily(): FontFamily =
    AILauncherType.RailLabel.fontFamily ?: FontFamily.SansSerif

/**
 * 波浪字母导航 v2（v0.25）。
 * - v0.40.2：右侧一条可见 rail + 左侧隐形触发区（Bob：左边不摆 rail，摆两个很奇怪；
 *   但左侧滑动同样触发字母切换，触发后右侧 rail 亮起波浪跟随；列表左侧缩进给手指留空间）
 * - 紧凑高度（约 62% 屏高，居中），字母不拉得太开
 * - 拖动时：附近字母按高斯衰减放大并向内鼓起，大气泡在靠应用的一侧跟随手指；
 *   列表进入聚焦模式（只显示当前字母），松手恢复全量
 * - 字母切换时给一记震动（v0.40.2：用 LongPress，TextHandleMove 在部分机型上无感）
 * - v0.41.0（B 方案·呼吸感）：rail 字母更细更淡（10sp/Normal/提示灰），
 *   当前字母气泡从实心金圆改为金环（描边 2dp + 深色字母），更轻
 * - v0.41.1：修点按 bug——点按后不能立刻 onRelease，否则右侧 rail 的
 *   stopGlide 会把刚启动的 animateScrollToItem 掐掉（列表不动、波浪卡住）；
 *   改为等 500ms 滚动落定再收波浪（左侧 rail 的 onRelease 不掐任务，本来就正常）
 * - 只做定位，不承载其他功能
 */
@Composable
internal fun WaveRail(
    items: List<RailItem>,
    onActiveItem: (RailItem) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier,
    side: RailSide = RailSide.RIGHT,
    // v0.40.2：visible=false 时为左侧隐形触发区——只响应触摸，不绘制字母/气泡；
    // 触摸时通过 forcedActiveIndex 让右侧可见 rail 跟随显示波浪
    visible: Boolean = true,
    forcedActiveIndex: Int? = null,
    railWidth: Dp = 44.dp,
    // v0.67.13：脉冲高亮某一项（收藏/隐藏时的闪烁反馈）
    pulseTick: Int = 0,
    pulseItem: RailItem? = null,
    // v0.68.20（Bob）：手势驱动——房子上拉/眼睛下拉的意向进度 0→1，替代停留时长
    housePull: Float = 0f,
    eyePull: Float = 0f,
    onHousePull: (Float) -> Unit = {},
    onEyePull: (Float) -> Unit = {},
    // v0.68.19（Bob）：柔和消散进度 0→1（阈值触发后的时间驱动）
    explodeProgress: Float = 0f,
    // v0.68.23（Bob）：主屏 picker 长按后拖拽（避免与桌面手势冲突），统一滑动体验
    requireLongPress: Boolean = false,
    onLongPressStart: () -> Unit = {},
    // 451：卡片叠层带（根坐标上下缘 + 右缘 px）——首页传卡片带，触摸层在卡带处
    // 断开，卡片右侧按钮的点按不再被 48dp 隐形触发条偷走；默认 null（应用中心等
    // 不传），触摸层整条不断。
    // 2026-12-01：断带不断满 rail 宽——只断卡片盖住的左侧（见
    // cardBandOverlapWidthPx），右侧留长按触发；否则卡带高度内 rail 长按
    // 永远不触发、picker 字母与气泡出不来（Bob 录像）。
    cardStackBandPx: CardBandPx? = null,
    // 段标签字体走 AILauncherType.RailLabel token（14sp/20sp 无衬线
    // Medium，Bob 2026-12-05），四处同值不再可参；透明度保留可参
    // （可见三处传 1.0，隐形触发区不绘制）。
    railFraction: Float = RAIL_FRACTION_PORTRAIT,
    letterAlpha: Float = 0.6f,
    // 竖屏强制全字母不折叠（Bob 2026-12-24）；横屏 false 维持凝缩
    forceFullLetters: Boolean = false,
    // 改版（2026-12-25）：完整 A-Z 里没应用的字母弱化、当前组字母金色。
    presentLetters: Set<Char> = emptySet(),
    currentLetter: Char? = null
) {
    val density = LocalDensity.current
    val hapticView = LocalView.current
    val scope = rememberCoroutineScope()
    // 应用中心升级（Bob 2026-10-24 定稿）：减动态开启时波浪跟手不做动画、
    // 脉冲不播放（状态切换类动画沿 R3-D 豁免口径不在此列）
    val reduceMotion = rememberReduceMotion()
    // 右侧 rail：波浪/气泡往左（向内）；左侧 rail：往右（向内）
    val dirSign = if (side == RailSide.RIGHT) -1f else 1f
    var activeIndex by remember { mutableIntStateOf(-1) }
    // 451：rail 顶在根坐标里的 y（卡带换算用；onGloballyPositioned 写）。
    var railTopInRoot by remember { mutableStateOf(0f) }
    // 2026-12-01：rail 左缘在根坐标里的 x（卡带横向重叠换算用；同上写）。
    var railLeftInRoot by remember { mutableStateOf(0f) }
    // v0.41.1：点按后的延迟收波浪任务——点按不能立刻 onRelease，
    // 否则右侧 rail 的 stopGlide 会把刚启动的 animateScrollToItem 直接掐掉
    var tapReleaseJob by remember { mutableStateOf<Job?>(null) }
    fun cancelPendingTapRelease() {
        tapReleaseJob?.cancel()
        tapReleaseJob = null
    }
    // 外部驱动优先（左侧隐形区触发时），否则用内部触摸状态
    val displayIndex = forcedActiveIndex ?: activeIndex
    // 显示槽在 BoxWithConstraints 内按实测可用高度判模式后派生
    // （全字母/凝缩自适应，见 railDisplayMode），触摸/回调仍以
    // 项目表精确字母为准。

    // v0.67.13：脉冲高亮（收藏/隐藏时的闪烁+震动反馈）
    val pulseScale = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(pulseTick) {
        if (pulseItem != null && pulseTick > 0) {
            hapticView.tickHaptic()
            if (!reduceMotion) {
                pulseScale.animateTo(1.7f, tween(PetMotion.FadeHandoff))
                pulseScale.animateTo(1f, tween(MotionTokens.Medium))
            }
        }
    }

    // v0.40.2：字母切换给一记结实的震动——TextHandleMove 在部分机型上几乎无感
    fun emitItem(i: Int) {
        if (i == activeIndex) return
        activeIndex = i
        hapticView.tickHaptic()
        onActiveItem(items[i])
    }

    // v0.43.3（Bob）：字母被截断——行高 < 字高，比例提到 0.85
    // （现为参数，见签名；竖屏默认 0.85，横屏 0.95）

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .width(railWidth)
            .onGloballyPositioned { coords ->
                // 451：rail 顶在根坐标里的 y，供卡带换算用。
                // 2026-12-01：同时记左缘 x，供卡带横向重叠换算用。
                val pos = coords.positionInRoot()
                railTopInRoot = pos.y
                railLeftInRoot = pos.x
            }
    ) {
        val hPx = constraints.maxHeight.toFloat()
        if (hPx <= 0f || items.isEmpty()) return@BoxWithConstraints
        // 451：卡片带（rail 本地坐标，null = 不断带）——卡片叠层在根坐标里的
        // 上下缘减 rail 顶，夹到 rail 高度内；无卡或带与 rail 无交集时为 null。
        val band = cardBandInRail(
            cardStackBandPx?.let { it.top to it.bottom },
            railTopInRoot,
            hPx
        )
        // 2026-12-01：卡带在 rail 宽度内的横向重叠（px）——卡片盖住的左侧
        // 宽度；剩余右侧保留触摸（长按选应用）。无带时为 0。
        val railWidthPx = with(density) { railWidth.toPx() }
        val bandOverlapPx = if (band == null || cardStackBandPx == null) 0f
        else cardBandOverlapWidthPx(cardStackBandPx.right, railLeftInRoot, railWidthPx)
        // Bob 2026-11-03：字母少时 rail 不拉满——行高封顶 32dp，整列靠下收紧；
        // 字母多时行高低于封顶，仍按原比例铺满（不变）。仅可见 rail 封顶，
        // 左侧隐形触发区行高仍不封顶，但同套底部对齐（触摸映射对齐）。
        // 凝缩索引后封顶仍按触摸项目数算（不按显示槽数）：段槽因此高于
        // 32dp、段内字母触摸区更宽；项目少时槽高恰为 32dp，段标签
        // 段落（20sp，字号 1.3 时 26dp）仍装得下（单测锁几何，见
        // RailIndexTest）。
        val maxRowHpx = with(density) { 32.dp.toPx() }
        val rawRailHpx = hPx * railFraction
        // 落位走纯函数（人体工学占比＋底对齐＋行高封顶，单测锁几何）
        val (railTopPx0, railHpx) = railPlacement(hPx, railFraction, items.size, visible, maxRowHpx)
        // 尺寸自适应（Bob 2026-12-05）：按 rail 实际可用高度（容器高×
        // 占比实测）与未过滤全量项目数判模式——全字母槽高装得下字形
        // 所需高度就每字母一槽，装不下切凝缩段锚点；横竖屏同一条
        // 规则。字母固定字号绘制（RAIL_LABEL_FONT_SCALE 与系统
        // fontScale 解耦，2026-12-24），判定同口径传固定倍率，
        // 系统字体放大竖屏也不凝缩。项目表不含搜索过滤。
        val displayMode = railDisplayMode(
            availableHeightDp = rawRailHpx / density.density,
            itemCount = items.size,
            fontScale = RAIL_LABEL_FONT_SCALE,
            neededHeightSp = RAIL_GLYPH_NEEDED_SP,
            forceFull = forceFullLetters,
        )
        val slots = remember(items, displayMode) {
            railDisplaySlots(items, displayMode)
        }
        // Bob 2026-11-03：rail 字母底部对齐（单手人工学）——整列底边固定，
        // 往拇指区沉；触摸映射、房子/眼睛拉拽、气泡 Y 全跟 railTopPx 走，
        // 自动对齐；左侧隐形触发区同套底部对齐。
        val railTopPx = railTopPx0
        // 凝缩索引：显示槽等高，槽高＝rail 高／槽数（满配 12 槽，横屏
        // 约 32dp、竖屏约 37dp，段标签全尺寸不裁）。
        val slotHpx = railHpx / slots.size
        // 应用中心升级（Bob 2026-10-24 定稿）：波浪降推挤——内鼓 36→24dp、
        // 避让 56→40dp；气泡内移 128→96dp，少压应用名
        val bulgePx = with(density) { 24.dp.toPx() }
        val shiftPx = with(density) { 40.dp.toPx() }
        // 纯波浪（Bob 2026-10-25 定方向）：只留波浪位移、不再原地放大——
        // 认字母已有侧边金环气泡，原地放大（中心字 2 倍）是重叠根因；
        // 放大去掉了，纵向散开从 4dp 回到 8dp 补波形轮廓（324 前为 7dp），
        // 让波浪看得出；最终效果说了算，放大与否不是教条
        val spreadPx = with(density) { 8.dp.toPx() }
        // 气泡在靠应用的一侧：明显离开波浪区
        val bubbleOutX = with(density) { 96.dp.toPx() }

        // 波浪避让：拖动时整体往拇指反方向偏移
        // v0.40.2：更轻盈——加硬弹簧、减少晃悠，波浪更跟手
        // 字母导航精修（Bob 2026-10-25）：高硬度＋阻尼 0.7 轻欠阻尼——滑动与松手
        // 回位时各一次轻微回弹再稳住，不晃个不停；减动态仍走 tween(0)
        val waveShiftX by animateFloatAsState(
            targetValue = if (displayIndex >= 0) dirSign * shiftPx else 0f,
            animationSpec = if (reduceMotion) tween(0) else PetMotion.RailSnap,
            label = "waveShift"
        )

        fun indexAt(y: Float): Int {
            // 凝缩索引：y→显示槽→段内比例→精确字母下标
            return railItemIndexAt(y, railTopPx, railHpx, slots)
        }

        // v0.68.23：抽取拖拽处理，长按/普通两种模式共用
        fun handleDragY(y: Float) {
            // 行中线 + 4dp 死区滞后——手指在触摸区边界附近晃动时不反复
            // 切字母，须越过边界 4dp 才换（点按路径不走这里，不受影响）；
            // 凝缩索引后边界按精确字母触摸区顶边算（railItemTopY）。
            val deadPx = with(density) { 4.dp.toPx() }
            val target = railItemIndexAtWithDeadZone(
                y, railTopPx, railHpx, slots, activeIndex, deadPx
            )
            emitItem(target)
            // v0.68.20（Bob）：意向拉拽——房子继续上拉/眼睛继续下拉，进度 0→1
            // v0.68.21：眼睛在底部空间有限，阈值缩短到 60dp 不然触发不了
            // v0.68.24（Bob）：房子滑程再缩短，45dp 更跟手
            // v0.68.25（Bob）：放宽检测——从房子中心算起，手指在房子上上移即开始
            // v0.68.26（Bob）：索引太脆弱（房子行仅 11dp，晃一下就变星星清零）——
            // 改按 Y 区域判断，给 22dp（约两行）容差
            val houseThresholdPx = with(density) { 45.dp.toPx() }
            val eyeThresholdPx = with(density) { 45.dp.toPx() }
            val tolerancePx = with(density) { 22.dp.toPx() }
            if (items.isNotEmpty() && items[0] is RailItem.House) {
                val houseCenterY = railTopPx + slotHpx / 2f
                if (y < houseCenterY + tolerancePx) {
                    onHousePull(
                        ((houseCenterY - y) / houseThresholdPx).coerceIn(0f, 1.2f)
                    )
                } else {
                    onHousePull(0f)
                }
            } else {
                onHousePull(0f)
            }
            val lastIdx = items.indices.lastOrNull()
            if (lastIdx != null && items[lastIdx] is RailItem.Eye) {
                val eyeCenterY = railTopPx + railHpx - slotHpx / 2f
                if (y > eyeCenterY - tolerancePx) {
                    onEyePull(
                        ((y - eyeCenterY) / eyeThresholdPx).coerceIn(0f, 1.2f)
                    )
                } else {
                    onEyePull(0f)
                }
            } else {
                onEyePull(0f)
            }
        }

        // 触摸层：点按与纵向拖动
        // v0.68.23（Bob）：主屏 picker 长按后拖拽，统一滑动体验
        // 451：卡带断开——首页 picker 的 48dp 隐形长按触发条全高盖在 HomeScreen
        // 之上，卡片右侧按钮（连接/×）落在条内时点按会被条偷走、到不了卡片
        // （449 实拍：连接点三次、× 点后均无反应，无涟漪、无位移；横滑正常是
        // 因为起笔在卡片中部、条外）。卡带内不挂触摸层（点按落到卡片），带外
        // 仍挂（长按开 picker）；长按后拖过卡带靠手势捕获续流，picker 选字母
        // 不受影响（home 的 picker 只走长按拖拽、不靠点选）。无卡时 band 为
        // null，不断带（现状）。各段共用同一套检测器（railTouch），key 里带
        // band——卡片出现/消失/换高度时触摸层重启；2026-12-03：railTouch
        // 带段顶偏移参数（见下），key 里另带 yOffsetPx。
        // 2026-12-03：railTouch 带段顶偏移——分段后各段 pointerInput 报段内
        // 局部 y，indexAt/handleDragY 要 rail 容器内 y；上段偏移 0、中段
        // band.first、下段 band.second（见 railTouchY）。
        fun railTouch(yOffsetPx: Float): Modifier = Modifier
            .pointerInput(items, hPx, requireLongPress, band, yOffsetPx) {
                if (requireLongPress) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offset ->
                            hapticView.confirmHaptic()
                            onLongPressStart()
                            cancelPendingTapRelease()
                            emitItem(indexAt(railTouchY(offset.y, yOffsetPx)))
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            handleDragY(railTouchY(change.position.y, yOffsetPx))
                        },
                        onDragEnd = {
                            activeIndex = -1
                            onRelease()
                        },
                        onDragCancel = {
                            activeIndex = -1
                            onRelease()
                        }
                    )
                } else {
                    detectTapGestures(onTap = { offset ->
                        // 点按：直接跳转
                        val i = indexAt(railTouchY(offset.y, yOffsetPx))
                        cancelPendingTapRelease()
                        activeIndex = -1 // 允许点按重复触发同一字母
                        emitItem(i)
                        // v0.41.1：等滚动落定再收波浪——立刻 onRelease 的话，
                        // 右侧 rail 的 stopGlide 会把刚启动的 animateScrollToItem
                        // （近距离字母）直接掐掉，导致列表不动、波浪卡住；
                        // 左侧 rail 的 onRelease 只清 mirrorIndex 不掐任务，所以左侧正常
                        tapReleaseJob = scope.launch {
                            delay(500)
                            activeIndex = -1
                            onRelease()
                        }
                    })
                }
            }
            .pointerInput(items, hPx, requireLongPress, band, yOffsetPx) {
                if (!requireLongPress) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            // 点按后立刻转拖动：掐掉点按的延迟收波浪，拖动接管
                            cancelPendingTapRelease()
                            emitItem(indexAt(railTouchY(offset.y, yOffsetPx)))
                        },
                        onDragEnd = {
                            activeIndex = -1
                            onRelease()
                        },
                        onDragCancel = {
                            activeIndex = -1
                            onRelease()
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            handleDragY(railTouchY(change.position.y, yOffsetPx))
                        }
                    )
                }
            }
        if (band == null) {
            Box(modifier = Modifier.fillMaxSize().then(railTouch(0f)))
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(with(density) { band.first.toDp() })
                        .then(railTouch(0f))
                )
                // 2026-12-01：卡带不断满 rail 宽——只断卡片盖住的一侧（左 rail
                // 卡片在右、右 rail 卡片在左），另一侧保留触摸（长按选应用）。
                // 451 的整条 Spacer 会让卡带高度内 rail 长按永远不触发、
                // picker 字母与气泡出不来（Bob 2026-12-01 录像）；卡片按钮
                // 仍不受影响（按钮在卡片盖住的那一侧，触摸层已断开）。
                // overlap 为 0（卡片不盖 rail）时整行保留触摸；overlap 盖满
                // rail 宽时按触摸下限封顶（2026-12-03，见下），不再整行断开。
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(with(density) { (band.second - band.first).toDp() })
                ) {
                    // 2026-12-03（问题 2）：Spacer 宽按触摸下限封顶——
                    // bandOverlapPx 用槽位右缘算、竖屏会满宽（48dp），
                    // 封顶后触摸 Box 至少保留 SmartCardStackSideMargin
                    // （24dp，视觉卡片右缘到槽位右缘的距离、其内无按钮），
                    // 卡带高度内右侧长按恢复触发；卡片按钮仍在断开区内。
                    val minTouchPx = with(density) { SmartCardStackSideMargin.toPx() }
                    val touchWidthPx = cardBandTouchWidthPx(bandOverlapPx, railWidthPx, minTouchPx)
                    val spacerPx = railWidthPx - touchWidthPx
                    val spacerDp = with(density) { spacerPx.toDp() }
                    if (side == RailSide.RIGHT) {
                        if (spacerPx > 0f) {
                            Spacer(modifier = Modifier.width(spacerDp))
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .then(railTouch(band.first))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .then(railTouch(band.first))
                        )
                        if (spacerPx > 0f) {
                            Spacer(modifier = Modifier.width(spacerDp))
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(railTouch(band.second))
                )
            }
        }

        // 聚焦窗（Bob 2026-12-24）：scrub 聚焦槽 + 快速 scrub 贴合判定——
        // 聚焦变化间隔 <180ms 判定快速滑动，淡出直接贴合不逐个演
        // （659 图标轨教训同口径），慢滑 120ms 柔和过渡，减动态贴合。
        val focusSlot = railFocusSlotIndex(displayIndex, slots)
        var prevFocusSlot by remember { mutableIntStateOf(focusSlot) }
        var lastFocusChangeMs by remember {
            androidx.compose.runtime.mutableLongStateOf(0L)
        }
        val focusNowMs = android.os.SystemClock.uptimeMillis()
        val focusFast = focusSlot != prevFocusSlot &&
            lastFocusChangeMs != 0L &&
            focusNowMs - lastFocusChangeMs < 180L
        androidx.compose.runtime.SideEffect {
            if (focusSlot != prevFocusSlot) {
                lastFocusChangeMs = focusNowMs
                prevFocusSlot = focusSlot
            }
        }
        val focusAlphaDurationMs = if (reduceMotion || focusFast) 0 else 120
        // 中心锚定（B）：字母列整体偏移向中心靠拢、封顶 rail 高
        // 25%（railCenterAnchorOffsetPx）；慢滑 240ms 柔和缓动，
        // 快速 scrub 贴合（聚焦字钉在中间不追赶积压，659 教训），
        // 松手回位；减动态不偏移。只动整列 translationY，触摸
        // 映射与淡出曲线不变。
        val columnOffsetY by animateFloatAsState(
            targetValue = if (reduceMotion) 0f else railCenterAnchorOffsetPx(
                focusSlot, slots.size, railHpx
            ),
            animationSpec = tween(if (reduceMotion || focusFast) 0 else 240),
            label = "railCenterAnchor"
        )

        // 锚点列：紧凑靠下，常显（visible=false 的隐形触发区不绘制）。
        // 凝缩索引（Bob 2026-12-05）：静止只画图标槽＋段锚点槽（段标签
        // 「A–D」全尺寸不裁），精确字母靠触摸比例落点＋气泡报字；
        // 波浪中心对准精确字母触摸区中心，锚点按距中心的高斯衰减鼓出，
        // 纯位移不放大（Bob 2026-10-25 定方向不变）。
        if (visible) {
        val activeCenterY = if (displayIndex >= 0) {
            railItemCenterY(displayIndex, railTopPx, railHpx, slots)
        } else {
            -9999f
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(railHpx / hPx),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            slots.forEachIndexed { s, slot ->
                val slotCenterY = railTopPx + (s + 0.5f) * slotHpx
                // 波浪距离以槽为单位，sigma 按槽高换算保持波形绝对
                // 宽度不变（见 railWaveSigmaSlots），全字母/凝缩两模式
                // 观感一致。
                val sigma = railWaveSigmaSlots(slotHpx / density.density)
                val d = if (displayIndex >= 0) {
                    (slotCenterY - activeCenterY) / slotHpx
                } else {
                    999f
                }
                // 字母导航精修（Bob 2026-10-25）：波浪跟手只走 60ms，
                // 减动态开启时 0ms（跟手不做动画）
                val gTarget = if (displayIndex >= 0) {
                    exp(-(d * d) / (2f * sigma * sigma))
                } else {
                    0f
                }
                val g by animateFloatAsState(
                    targetValue = gTarget,
                    animationSpec = tween(if (reduceMotion) 0 else 60),
                    label = "waveG"
                )
                // 聚焦窗淡出：只动 alpha，整列不挪位置（波浪位移既有）
                val focusAlpha by animateFloatAsState(
                    targetValue = railFocusAlpha(s, focusSlot),
                    animationSpec = tween(focusAlphaDurationMs),
                    label = "railFocusAlpha"
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    // 改版：符号区与字母区细线分开（首个字母槽顶边一线，
                    // 不占槽高、触摸映射不变）。
                    if (s > 0 && slot is RailDisplaySlot.Segment &&
                        slots[s - 1] is RailDisplaySlot.Icon
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .width(16.dp)
                                .height(1.dp)
                                .background(
                                    AILauncherColors.current.Divider
                                        .copy(alpha = 0.8f)
                                )
                        )
                    }
                    when (slot) {
                        is RailDisplaySlot.Segment -> {
                            // 显式 trim + 关 fontPadding：spike 实测现行默认
                            // 段落盒已是 trim 后字体度量高（16.38dp@14sp），
                            // 显式写死防 Compose 版本漂移，盒高不变、无视觉
                            // 变化；门槛 RAIL_GLYPH_NEEDED_SP 与此绘制一致。
                            // 凝缩段标签与全字母共用此绘制，两模式同风格。
                            // 全字母字号随槽高适配不裁（railLabelFontSp）；
                            // 凝缩段标签槽高大、保持 14sp
                            val labelFontSp = if (displayMode == RailDisplayMode.FULL) {
                                railLabelFontSp(slotHpx / density.density)
                            } else 14f
                            val labelStyle = AILauncherType.RailLabel.copy(
                                fontSize = labelFontSp.sp,
                                lineHeightStyle = LineHeightStyle(
                                    alignment =
                                        LineHeightStyle.Alignment.Proportional,
                                    trim = LineHeightStyle.Trim.Both,
                                ),
                                platformStyle = PlatformTextStyle(
                                    includeFontPadding = false,
                                ),
                            )
                            // scrub 当前段金色渐入（180ms，只动当前段一处；
                            // 波浪位移既有保留，不放大——Bob 2025-10-25 口径）
                            val segActive = displayIndex >= 0 &&
                                displayIndex in slot.letterIndices
                            // 当前组字母常驻金色（改版）；没应用的字母弱化不缺席。
                            val isCurrent = currentLetter != null &&
                                slot.label == currentLetter.toString()
                            val isEmptyLetter = slot.label.length == 1 &&
                                slot.label[0] in 'A'..'Z' &&
                                presentLetters.isNotEmpty() &&
                                slot.label[0] !in presentLetters
                            val segColor by androidx.compose.animation.animateColorAsState(
                                targetValue = if (segActive || isCurrent)
                                    AILauncherColors.current.Accent
                                else AILauncherColors.current.Title
                                    .copy(
                                        alpha = letterAlpha *
                                            if (isEmptyLetter) 0.32f else 1f
                                    ),
                                animationSpec = tween(if (reduceMotion) 0 else 180),
                                label = "railSegGold"
                            )
                            // 固定字号绘制：LocalDensity fontScale 钉 1.0，
                            // 与模式判定同口径，系统字体放大不撑盒不裁字
                            CompositionLocalProvider(
                                LocalDensity provides androidx.compose.ui.unit.Density(
                                    density.density,
                                    RAIL_LABEL_FONT_SCALE,
                                )
                            ) {
                            Text(
                                text = slot.label,
                                style = labelStyle,
                                color = segColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                // 显式高度沿 566 口径保留不动：凝缩槽 32dp 起、
                                // 全字母槽 ≥ 门槛 17.4dp，固定字号段落盒
                                // 16.38dp 都装得下，
                                // 字形完整不被裁（spike 渲染验证）；改此高度
                                // 会挪动已认可的凝缩段标签纵向位置。
                                modifier = Modifier
                                    .height((labelFontSp * 1.17f).dp)
                                    .graphicsLayer {
                                        alpha = focusAlpha
                                        translationX =
                                            dirSign * bulgePx * g + waveShiftX * g
                                        translationY = d * spreadPx * g + columnOffsetY
                                    }
                            )
                            }
                        }
                        is RailDisplaySlot.Icon -> {
                            val item = slot.item
                            // v0.67.13：脉冲项额外放大（收藏/隐藏闪烁反馈，
                            // 不属波浪放大）
                            val pulse = if (item == pulseItem && pulseTick > 0) {
                                pulseScale.value
                            } else {
                                1f
                            }
                            val waveMod = Modifier
                                .size(RAIL_ICON_SIZE)
                                .graphicsLayer {
                                    alpha = focusAlpha
                                    translationX =
                                        dirSign * bulgePx * g + waveShiftX * g
                                    translationY = d * spreadPx * g + columnOffsetY
                                    scaleX = pulse
                                    scaleY = pulse
                                }
                            val iconActive = displayIndex == slot.itemIndex
                            val iconColor by androidx.compose.animation.animateColorAsState(
                                targetValue = if (iconActive)
                                    AILauncherColors.current.Accent
                                else AILauncherColors.current.Title.copy(alpha = 0.6f),
                                animationSpec = tween(if (reduceMotion) 0 else 180),
                                label = "railIconGold"
                            )
                            when (item) {
                                // v0.68.6：精致版 HouseGlyph（细描边+圆角+门洞）
                                RailItem.House -> HouseGlyph(
                                    color = iconColor,
                                    modifier = waveMod
                                )
                                // v0.68.8：线条风，与房子同款描边
                                RailItem.Star -> StarGlyph(
                                    color = iconColor,
                                    modifier = waveMod
                                )
                                RailItem.Eye -> EyeOffGlyph(
                                    color = iconColor,
                                    modifier = waveMod
                                )
                                // 折叠组（419）：收纳盒，同款细描边
                                RailItem.Fold -> FoldGlyph(
                                    color = iconColor,
                                    modifier = waveMod
                                )
                                // 未读组：信封，同款细描边
                                RailItem.Unread -> UnreadGlyph(
                                    color = iconColor,
                                    modifier = waveMod
                                )
                                // 字母走段槽绘制、不进图标槽，此分支仅为穷尽
                                is RailItem.Letter -> StarGlyph(
                                    color = iconColor,
                                    modifier = waveMod
                                )
                            }
                        }
                    }
                }
            }
        }
        } // if (visible)

        // 当前字母气泡：靠应用的一侧（远离 rail），跟随手指高度（隐形触发区不画）
        // v0.41.0（B 方案）：实心金圆 → 金环（2dp 描边 + 深色字母），更轻
        // 凝缩索引（Bob 2026-12-05）：气泡 48→64dp、字母 20→28sp——
        // 静止只见段锚点，精确字母靠气泡报字，气泡是认字母的主表面。
        if (visible && displayIndex >= 0) {
            val idx = displayIndex.coerceIn(items.indices)
            // v0.68.21（Bob）：拉拽放大时金环就淡出，不然图标比圈大很奇怪
            val bubbleRingAlpha = 1f - housePull * 0.9f
            // v0.68.24（Bob）：房子上拉时气泡跟着手向上跑，一边跑一边变大
            val houseOffPx = with(density) { 45.dp.toPx() }
            val eyeOffPx = with(density) { 60.dp.toPx() }
            val bubblePullOffsetY = when (items.getOrNull(idx)) {
                is RailItem.House -> -housePull * houseOffPx
                is RailItem.Eye -> eyePull * eyeOffPx
                else -> 0f
            }
            // 眼睛下拉时边框加粗，给"即将解锁"的视觉提示
            val bubbleBorderWidth = 2.dp + 2.dp * eyePull
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset {
                        IntOffset(
                            (dirSign * bubbleOutX).roundToInt(),
                            // 气泡固定 rail 垂直中心报聚焦字（Bob 2026-12-24
                            // A＋气泡居中）：scrub 全程位置不动，只换字，
                            // 不跟手指上下跑抢焦；房子/眼睛拉拽偏移保留。
                            (railTopPx + railHpx / 2f -
                                hPx / 2f + bubblePullOffsetY).roundToInt()
                        )
                    }
                    .size(64.dp)
                    // AccentSoft 实心底＋深金字（聚焦窗）：金环透明底
                    // 对比弱，实心软金底守金色克制、不抄参考蓝实心。
                    .background(
                        AILauncherColors.current.AccentSoft
                            .copy(alpha = bubbleRingAlpha),
                        CircleShape
                    )
                    .border(
                        bubbleBorderWidth,
                        AILauncherColors.current.Accent.copy(alpha = bubbleRingAlpha),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                val bubbleItem = items[idx]
                if (bubbleItem is RailItem.Letter) {
                    Text(
                        text = bubbleItem.char.toString(),
                        // 凝缩索引：气泡字母 28sp（RailBubble token），
                        // 与 rail 段标签同一无衬线
                        style = AILauncherType.RailBubble,
                        color = AILauncherColors.current.AccentDeep
                    )
                } else {
                    // v0.68.6：精致版 HouseGlyph（细描边+圆角+门洞）
                    when (bubbleItem) {
                        RailItem.House -> {
                            // v0.68.25（Bob）：上拉 1x→2.5x 跟手；消散段先去掉，到阈值直接回主页
                            val houseScale = 1f + housePull * 1.5f
                            HouseGlyph(
                                color = AILauncherColors.current.AccentDeep,
                                modifier = Modifier
                                    .size(RAIL_BUBBLE_ICON_SIZE)
                                    .graphicsLayer {
                                        scaleX = houseScale
                                        scaleY = houseScale
                                    }
                            )
                        }
                        // v0.68.8：线条风，与房子同款描边
                        RailItem.Star -> StarGlyph(
                            color = AILauncherColors.current.AccentDeep,
                            modifier = Modifier.size(RAIL_BUBBLE_ICON_SIZE)
                        )
                        RailItem.Eye -> {
                            // v0.68.20：下拉 1x→2x，配合震动给解锁反馈
                            val eyeScale = 1f + eyePull * 1f
                            EyeOffGlyph(
                                color = AILauncherColors.current.AccentDeep,
                                modifier = Modifier
                                    .size(RAIL_BUBBLE_ICON_SIZE)
                                    .graphicsLayer {
                                        scaleX = eyeScale
                                        scaleY = eyeScale
                                    }
                            )
                        }
                        is RailItem.Letter -> StarGlyph(
                            color = AILauncherColors.current.AccentDeep,
                            modifier = Modifier.size(RAIL_BUBBLE_ICON_SIZE)
                        )
                        // 折叠组（419）：收纳盒气泡，同款细描边
                        RailItem.Fold -> FoldGlyph(
                            color = AILauncherColors.current.AccentDeep,
                            modifier = Modifier.size(RAIL_BUBBLE_ICON_SIZE)
                        )
                        // 未读组：信封气泡，同款细描边
                        RailItem.Unread -> UnreadGlyph(
                            color = AILauncherColors.current.AccentDeep,
                            modifier = Modifier.size(RAIL_BUBBLE_ICON_SIZE)
                        )
                    }
                }
            }
        }
    }
}

/**
 * v0.67.12（Bob）：共享 rail——单一样式单布局，应用中心和主屏 picker 共用，避免两套错位。
 * v0.67.13：房子/收藏/隐藏直接做进 WaveRail 的滑动项（RailItem），不再用外部 slot。
 */
@Composable
internal fun AppRail(
    items: List<RailItem>,
    onActiveItem: (RailItem) -> Unit,
    onRelease: () -> Unit,
    forcedActiveIndex: Int? = null,
    pulseTick: Int = 0,
    pulseItem: RailItem? = null,
    housePull: Float = 0f,
    eyePull: Float = 0f,
    onHousePull: (Float) -> Unit = {},
    onEyePull: (Float) -> Unit = {},
    explodeProgress: Float = 0f,
    // v0.68.23：主屏 picker 长按后拖拽
    requireLongPress: Boolean = false,
    onLongPressStart: () -> Unit = {},
    visible: Boolean = true,
    // 451：卡片叠层带（根坐标上下缘 + 右缘 px）——首页传卡片带，WaveRail 把触摸层
    // 在卡带处断开；应用中心不传（默认 null，触摸层整条不断）。
    // 2026-12-01：断带不断满 rail 宽（只断卡片盖住的一侧，见 WaveRail）。
    cardStackBandPx: CardBandPx? = null,
    // 横屏应用中心修（Bob 2026-10-24）：rail 高度可参——默认 400dp（竖屏
    // 不动）；传 null 则不写死高度、跟随调用方容器（横屏满高，根因是
    // 400dp 写死在横屏屏高不足时上下裁掉首尾字母）。
    railHeight: Dp? = 400.dp,
    railFraction: Float = RAIL_FRACTION_PORTRAIT,
    letterAlpha: Float = 0.6f,
    forceFullLetters: Boolean = false,
    presentLetters: Set<Char> = emptySet(),
    currentLetter: Char? = null,
    // 字母导航统一样式（Bob 2026-10-25）：触控列宽统一 48dp——
    // 应用中心竖屏/横屏与首页选择器三处同值，不再各走默认
    railWidth: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    WaveRail(
        items = items,
        onActiveItem = onActiveItem,
        onRelease = onRelease,
        forcedActiveIndex = forcedActiveIndex,
        pulseTick = pulseTick,
        pulseItem = pulseItem,
        housePull = housePull,
        eyePull = eyePull,
        onHousePull = onHousePull,
        onEyePull = onEyePull,
        explodeProgress = explodeProgress,
        requireLongPress = requireLongPress,
        onLongPressStart = onLongPressStart,
        visible = visible,
        cardStackBandPx = cardStackBandPx,
        railFraction = railFraction,
        letterAlpha = letterAlpha,
        forceFullLetters = forceFullLetters,
        presentLetters = presentLetters,
        currentLetter = currentLetter,
        railWidth = railWidth,
        // 应用中心升级：rail 根节点挂 testTag，供 layout_check 做几何断言
        // （在屏 + 与胶囊不相交；节点缺失时断言侧 INFO 跳过）
        modifier = (if (railHeight != null) modifier.height(railHeight) else modifier)
            .testTag("appcenter_rail")
    )
}

/**
 * rail 图标固定尺寸（正方形画布）：槽高随凝缩索引变高（32dp 起）
 * 也不拉伸图标——图标恒定尺寸、槽内居中，比例只由 glyph 几何决定。
 * 单测锁正方形，防以后有人把图标改成 fillMaxHeight 之类随槽拉伸。
 */
internal val RAIL_ICON_SIZE = 14.dp
internal val RAIL_BUBBLE_ICON_SIZE = 32.dp

/**
 * 信封外框几何（占正方形画布比例）：宽 0.88、高 0.62，宽高比约
 * 1.42——信封的自然比例（Material mail 约 1.43）。2026-11-22 曾
 * 把外框拉高到 0.74h 对齐房子视觉高度，结果近正方形、变形太高
 * （Bob 2026-12-05 真机反馈）；改回自然比例，纵向居中。
 */
internal const val ENVELOPE_WIDTH_FRACTION = 0.88f
internal const val ENVELOPE_HEIGHT_FRACTION = 0.62f
internal const val ENVELOPE_LEFT_FRACTION = (1f - ENVELOPE_WIDTH_FRACTION) / 2f
internal const val ENVELOPE_TOP_FRACTION = (1f - ENVELOPE_HEIGHT_FRACTION) / 2f
/** 封口斜线收口点纵向位置（画布比例）：外框顶下约 55% 框高处。 */
internal const val ENVELOPE_FLAP_APEX_FRACTION =
    ENVELOPE_TOP_FRACTION + ENVELOPE_HEIGHT_FRACTION * 0.55f

/**
 * rail 字形共用描边：五处 glyph（房子／星星／眼睛／收纳盒／信封）同款细描边——
 * 宽 = 字宽 8%，圆头圆角；各 glyph 注释里的“同款”此前是各自重复写。
 * EyeOffGlyph 原先只写 cap 不写 join；oval/circle/line 没有接缝，join
 * 不影响外观，统一后视觉不变。
 */
private fun railGlyphStrokeWidth(w: Float): Float = w * 0.08f

private fun railGlyphStroke(w: Float): Stroke =
    Stroke(width = railGlyphStrokeWidth(w), cap = StrokeCap.Round, join = StrokeJoin.Round)

/** 字形内的直线段共用：描边宽与圆头与 railGlyphStroke 同一套。 */
private fun DrawScope.railGlyphLine(color: Color, start: Offset, end: Offset, w: Float) {
    drawLine(
        color = color,
        start = start,
        end = end,
        strokeWidth = railGlyphStrokeWidth(w),
        cap = StrokeCap.Round
    )
}

/**
 * v0.68.8（Bob）：线条风星星——与房子同款细描边+圆角，和字母统一。
 */
@Composable
private fun StarGlyph(
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.52f
        val outerR = w * 0.42f
        val innerR = w * 0.175f
        val path = Path().apply {
            for (i in 0..9) {
                val angleRad = (-90f + i * 36f) * PI / 180.0
                val r = if (i % 2 == 0) outerR else innerR
                val x = cx + (r * cos(angleRad)).toFloat()
                val y = cy + (r * sin(angleRad)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(
            path = path,
            color = color,
            style = railGlyphStroke(w)
        )
    }
}

/**
 * v0.68.8（Bob）：线条风眼睛（隐藏）——椭圆+瞳孔+斜线，与房子同款描边。
 */
@Composable
private fun EyeOffGlyph(
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val style = railGlyphStroke(w)
        // 眼睛轮廓
        drawOval(
            color = color,
            topLeft = Offset(w * 0.08f, h * 0.30f),
            size = Size(w * 0.84f, h * 0.40f),
            style = style
        )
        // 瞳孔
        drawCircle(
            color = color,
            radius = w * 0.085f,
            center = Offset(w * 0.5f, h * 0.5f),
            style = style
        )
        // 斜线（表示隐藏）
        railGlyphLine(color, Offset(w * 0.16f, h * 0.80f), Offset(w * 0.84f, h * 0.20f), w)
    }
}

/**
 * 折叠组（419）：线性收纳盒——与房子/星星/眼睛同款细描边+圆角。
 * 盖（上）+ 盒身（下）+ 中间一道标签槽，14dp 下仍可辨。
 */
@Composable
private fun FoldGlyph(
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val style = railGlyphStroke(w)
        // 盖：略宽于盒身的顶条
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.06f, h * 0.12f),
            size = Size(w * 0.88f, h * 0.18f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = style
        )
        // 盒身
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.14f, h * 0.30f),
            size = Size(w * 0.72f, h * 0.58f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = style
        )
        // 标签槽：盒身中部一道短横
        railGlyphLine(color, Offset(w * 0.35f, h * 0.59f), Offset(w * 0.65f, h * 0.59f), w)
    }
}

/**
 * 未读组：线性信封——与房子/星星/眼睛/收纳盒同款细描边+圆角。
 * 外框 + 封口两条斜线（左右上角向中下收），14dp 下仍可辨。
 * 2026-12-05（Bob：图标变形太高）：外框改回信封自然比例
 * 0.88w×0.62h（宽高比约 1.42，见 ENVELOPE_* 常量），纵向居中；
 * 2026-11-22 拉高到 0.74h 对齐房子视觉高度的做法作废——近正方形
 * 的信封看着变形，气泡放大到 32dp 后更明显。描边与透明度不动。
 * internal：未读组幽灵标记（AppCenter 竖屏 + AppCenterLandscape 横屏）与 rail 共用同一符号。
 */
@Composable
internal fun UnreadGlyph(
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val style = railGlyphStroke(w)
        val left = w * ENVELOPE_LEFT_FRACTION
        val right = w * (ENVELOPE_LEFT_FRACTION + ENVELOPE_WIDTH_FRACTION)
        val top = h * ENVELOPE_TOP_FRACTION
        // 信封外框
        drawRoundRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(w * ENVELOPE_WIDTH_FRACTION, h * ENVELOPE_HEIGHT_FRACTION),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = style
        )
        // 封口：左右上角向中下收
        railGlyphLine(color, Offset(left, top), Offset(w * 0.50f, h * ENVELOPE_FLAP_APEX_FRACTION), w)
        railGlyphLine(color, Offset(right, top), Offset(w * 0.50f, h * ENVELOPE_FLAP_APEX_FRACTION), w)
    }
}

/**
 * v0.68.6（Bob）：精致版房子——细描边+圆角+门洞，告别实心丑房子。
 */
@Composable
fun HouseGlyph(
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val roofY = h * 0.44f
        val peakY = h * 0.14f
        val bodyBottom = h * 0.88f
        val path = Path().apply {
            // 屋顶：两条斜线在顶部圆角相接
            moveTo(w * 0.10f, roofY)
            lineTo(w * 0.50f, peakY)
            lineTo(w * 0.90f, roofY)
            // 房体左右竖线
            moveTo(w * 0.26f, roofY)
            lineTo(w * 0.26f, bodyBottom)
            moveTo(w * 0.74f, roofY)
            lineTo(w * 0.74f, bodyBottom)
            // 房体底线
            moveTo(w * 0.26f, bodyBottom)
            lineTo(w * 0.74f, bodyBottom)
            // 门：居中竖线
            moveTo(w * 0.50f, h * 0.64f)
            lineTo(w * 0.50f, bodyBottom)
        }
        drawPath(
            path = path,
            color = color,
            style = railGlyphStroke(w)
        )
    }
}
