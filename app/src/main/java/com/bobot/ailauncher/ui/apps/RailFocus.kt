package com.bobot.ailauncher.ui.apps

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.exp

/**
 * 字母导航 v3（Bob 2027-01-01 拍板「峰值并到 64 再开工」）：
 * 点按、字母滑动、应用中心列表滑动共用同一套设计——一个 focus
 * 状态量（0 常态 → 0.35 列表滑动 → 1 按住字母）连续过渡，
 * 点按就是 focus 冲到 1 定格再回落，与滑动逐像素同形态。
 * 708 的聚焦覆盖层（另渲染一份列表）与点按 500ms 特例已删：
 * 聚焦＝原列表滚动到选中组＋其他组原位淡出，松手其他组
 * 原位淡回、列表不跳位。定位线（Bob 2027-01-01 拍板修闪
 * 加对齐房子）：选中组组头中心与字母列房子槽中心同水平线，
 * 由 rail 落位公式实时算，不写死百分比。落位不用负 offset
 * （709 跨组闪根因：等一帧＋负 offset 两帧落位＋组间硬切）：
 * 锚点滚到视口顶（offset 0，一帧量准）＋列表整体下移定位
 * 线距离，松手下移量与滚动补偿同步收回、组头原地不动；
 * 跨组约 80ms 交叉淡化兜底，仍同一 focus 状态机。
 *
 * 波浪力学不降：旧内鼓 24＋整列避让 40 并成峰值 64 的一条
 * 高斯波，整列避让/中心锚定/气泡这些与力学无关的整列位移
 * 不再有。跟手第一：波心严格等于手指 y，逐帧直算（见
 * WaveRail），不走 tween、不量化到字母中心。
 * 不动清单：远处字母/列表其他组/首页 hero·卡片·程序坞位置
 * 尺寸全不动，只许透明度。例外（Bob 2027-01-02 拍板设计稿）：
 * 点选收起底部——分类签/搜索随同一 focus 下沉收起（见
 * [bottomChipsCollapse]）；置顶轨迹随 focus 上移 6dp 弱化、
 * 入轨由滚动偏移连续驱动（见 AppCenterSections 轨段）。
 * 四表面（应用中心竖/横、首页选择器竖/横）共用本文件一份
 * [RailWaveSpec]，调用点只传容器几何；横屏凝缩仅字母密度不同。
 */
internal object RailWaveSpec {
    /** 波浪峰值位移（dp）：旧内鼓 24＋避让 40 并入，不降幅。 */
    const val PEAK_DP = 64f

    /** 波宽 σ（dp，绝对物理宽，四表面同宽）。 */
    const val SIGMA_DP = 51.75f

    /** 纵向散开旧值（dp/槽），按参考槽高换算成物理距离公式。 */
    const val SPREAD_DP_PER_SLOT = 8f
    const val SPREAD_REF_SLOT_DP = 18f
    const val SPREAD_CAP_DP = 16f

    /** 聚焦淡出按物理距离连续：当前 1、远处 0.10。 */
    const val ALPHA_SIGMA_DP = 20f
    const val REST_ALPHA = 0.55f
    const val FAR_ALPHA = 0.10f

    /** 列表滑动时 focus 停在前段，chrome 弱化到 20%。 */
    const val SCROLL_FOCUS = 0.35f
    const val CHROME_SCROLL_ALPHA = 0.2f

    /** 跨组交叉淡化时长（ms）：旧组淡出、新组淡入兜底错帧。 */
    const val CROSSFADE_MS = 80L

    /** 松手下移收回时长（ms）：与 focus 弹簧约 180ms 同步。 */
    const val RELEASE_MS = 180L

    /** focus 临界阻尼弹簧：ζ=1、k=1000，约 180ms 到位无过冲。 */
    const val SPRING_STIFFNESS = 1000f
    const val SPRING_DAMPING_RATIO = 1f

    /**
     * 点按定格：按下即进 focus，松手后等弹簧冲到 1 再回落，
     * 总时长约 210ms（k=1000 临界阻尼到 99% 约 209ms）。
     * 这不是特例时序——与滑动同一条弹簧，只是手指先松了。
     */
    const val TAP_FOCUS_HOLD_MS = 210L

    /** 快滑震动节流（ms）。 */
    const val TICK_THROTTLE_MS = 70L

    /** 点选收起底部（Bob 2027-01-02）：下沉封顶 28dp，无缩放无回弹。 */
    const val BOTTOM_COLLAPSE_SINK_DP = 28f

    /** 置顶轨迹 focus 上移（dp）：与底部收起同一 focus 插值。 */
    const val TRAIL_FOCUS_LIFT_DP = 6f
}

/** 底部收起量：下沉位移（dp）＋透明度，由 focus 插值。 */
internal data class BottomCollapse(val sinkDp: Float, val alpha: Float)

/**
 * 方签排收起（纯函数单测锁）：focus 0→0.35 下沉 0→28dp、
 * 透明度 1→0，逐签同量不级联；0.35 后完全沉出。列表滑动
 * focus 停 0.35 即半收起定格（方签已收），与现行上滑收签
 * 同一形态、同一状态，不再另记收起锁。
 */
internal fun bottomChipsCollapse(focus: Float): BottomCollapse {
    val t = (focus.coerceIn(0f, 1f) / RailWaveSpec.SCROLL_FOCUS)
        .coerceIn(0f, 1f)
    return BottomCollapse(
        sinkDp = RailWaveSpec.BOTTOM_COLLAPSE_SINK_DP * t,
        alpha = 1f - t,
    )
}

/**
 * 搜索钮收起（纯函数单测锁）：focus 0→0.35 只淡到 20% 不
 * 位移（列表滑动半收起时搜索弱化保留）；0.35→1 下沉 28dp
 * 淡出，点选定格整行沉出。横屏搜索只淡不沉（位置在右上/
 * 右下行动位，下沉会撞列表/手势区），透明度走 chrome 曲线。
 */
internal fun bottomSearchCollapse(
    focus: Float,
    landscape: Boolean,
): BottomCollapse {
    val f = focus.coerceIn(0f, 1f)
    if (landscape) return BottomCollapse(0f, railChromeAlphaForFocus(f))
    if (f <= RailWaveSpec.SCROLL_FOCUS) {
        return BottomCollapse(
            0f,
            1f - (1f - RailWaveSpec.CHROME_SCROLL_ALPHA) *
                (f / RailWaveSpec.SCROLL_FOCUS),
        )
    }
    val t = (f - RailWaveSpec.SCROLL_FOCUS) /
        (1f - RailWaveSpec.SCROLL_FOCUS)
    return BottomCollapse(
        sinkDp = RailWaveSpec.BOTTOM_COLLAPSE_SINK_DP * t,
        alpha = RailWaveSpec.CHROME_SCROLL_ALPHA * (1f - t),
    )
}

/**
 * 本次进入的查找方式（Bob 2027-01-02 v3，纯函数单测锁）：
 * 每次进应用中心各方式铺开（Spread）；用户一旦操作就选定了
 * 这次的查找方式，选中的方式操作面保留方便继续用，其他方式
 * 收起让步。状态只活在本次进入（组合生命周期），不落盘；
 * 离开再进入重新铺开，旋转不算新进入。分类方式的签排就是
 * 它的操作面，点签后不收、可直接换签；滚动的操作面是列表
 * ＋轨迹，字母是波浪列，搜索是输入框。
 */
internal enum class EntryMethod { Spread, Scroll, Letter, Category, Search }

internal enum class EntryEvent {
    ListScroll, LetterPress, ChipSelect, ChipCancel,
    SearchOpen, RowAction, ClearAll,
}

internal fun entryMethodOnEvent(
    current: EntryMethod,
    event: EntryEvent,
): EntryMethod = when (event) {
    // 列表滑动选了滚动查找，方签收进搜索停滚不浮回；但在
    // 分类结果里滑动仍是分类方式，签排保留；搜索结果里
    // 滑动仍是搜索方式。
    EntryEvent.ListScroll -> when (current) {
        EntryMethod.Category, EntryMethod.Search -> current
        else -> EntryMethod.Scroll
    }
    EntryEvent.LetterPress -> EntryMethod.Letter
    EntryEvent.ChipSelect -> EntryMethod.Category
    // 再点选中签取消筛选，回铺开重新选方式。
    EntryEvent.ChipCancel -> EntryMethod.Spread
    EntryEvent.SearchOpen -> EntryMethod.Search
    // 行左右滑/长按/轨迹跳转/齿轮不是查找：非分类时方签收起
    // 让步，分类时签排保留，搜索时输入保留。
    EntryEvent.RowAction -> when (current) {
        EntryMethod.Category, EntryMethod.Search -> current
        else -> EntryMethod.Scroll
    }
    // 清空查询＋筛选/取消搜索回初始，重新铺开。
    EntryEvent.ClearAll -> EntryMethod.Spread
}

/**
 * 底部栏形态（纯函数）：铺开与分类签排展开同排（Shown）；
 * 滚动/字母收起后只剩搜索按钮（SearchOnly），本次进入内不
 * 自动再展开，点搜索是唯一再展开入口；点搜索方签＋输入同
 * 入口（Expanded），一旦打字方签沉下只留输入（SearchTyping），
 * 清空方签回来。搜索关闭后：查询还在只剩 × 按钮，筛选还在
 * 回分类签排，都没有保持收起（不自动铺开）。
 */
internal enum class ChipsBarMode { Shown, SearchOnly, Expanded, SearchTyping }

internal fun chipsBarMode(
    method: EntryMethod,
    searchOpen: Boolean,
    query: String,
    filterActive: Boolean,
): ChipsBarMode = when {
    searchOpen && query.isEmpty() -> ChipsBarMode.Expanded
    searchOpen -> ChipsBarMode.SearchTyping
    query.isNotEmpty() -> ChipsBarMode.SearchOnly
    method == EntryMethod.Spread || method == EntryMethod.Category ||
        filterActive -> ChipsBarMode.Shown
    else -> ChipsBarMode.SearchOnly
}

/** 方签是否在场（铺开/分类常驻排或点搜索展开排）。 */
internal fun chipsBarShowsChips(mode: ChipsBarMode): Boolean =
    mode == ChipsBarMode.Shown || mode == ChipsBarMode.Expanded

/**
 * 搜索按钮形态（纯函数）：有查询词变 × 清空（既有口径）；
 * 分类筛选时签排常驻展开，选中签高亮本身就是留痕，搜索
 * 按钮保持放大镜，不再需要金点。
 */
internal fun searchButtonShowsClear(query: String): Boolean =
    query.isNotEmpty()

/**
 * 签排左右滑引导是否演（纯函数）：用过（手动横滑或点过签）
 * 永不演；减动态不演且不写标记；签排不溢出没得滑不演。
 * 只在进入铺开时演，用户先操作（选了别的方式）即取消。
 */
internal fun chipsGuideShouldPlay(
    guideDone: Boolean,
    reduceMotion: Boolean,
    overflow: Boolean,
): Boolean = !guideDone && !reduceMotion && overflow

/** 高斯波形：dy 为字母中心到波心（手指 y）的物理距离（dp）。 */
internal fun railWaveGaussian(dyDp: Float): Float {
    val s = RailWaveSpec.SIGMA_DP
    return exp(-(dyDp * dyDp) / (2f * s * s))
}

/** 波浪横向位移（dp）：64×focus×高斯，纯位移不放大。纯函数单测锁。 */
internal fun railWaveOffsetDp(dyDp: Float, focus: Float): Float =
    if (!dyDp.isFinite() || kotlin.math.abs(dyDp) > 1000f) 0f
    else RailWaveSpec.PEAK_DP * focus.coerceIn(0f, 1f) * railWaveGaussian(dyDp)

/**
 * 纵向散开（dp）：旧 8dp/槽按参考槽高 18dp 换算成物理距离
 * 公式 8×(dy/18)×高斯，四表面一致；峰值在 dy=σ 处约 14dp，
 * 与旧竖屏全字母峰值一致，封顶 16dp。纯函数单测锁。
 */
internal fun railWaveSpreadDp(dyDp: Float, focus: Float): Float =
    if (!dyDp.isFinite() || kotlin.math.abs(dyDp) > 1000f) 0f
    else (focus.coerceIn(0f, 1f) * RailWaveSpec.SPREAD_DP_PER_SLOT *
        (dyDp / RailWaveSpec.SPREAD_REF_SLOT_DP) * railWaveGaussian(dyDp))
        .coerceIn(-RailWaveSpec.SPREAD_CAP_DP, RailWaveSpec.SPREAD_CAP_DP)

/**
 * 字母透明度：常态全列 0.55；focus 升起后按物理距离连续
 * 淡出（当前 1、远处 0.10），由 focus 插值。纯函数单测锁。
 */
internal fun railWaveAlpha(dyDp: Float, focus: Float): Float {
    val s = RailWaveSpec.ALPHA_SIGMA_DP
    val focused = RailWaveSpec.FAR_ALPHA +
        (1f - RailWaveSpec.FAR_ALPHA) * exp(-(dyDp * dyDp) / (2f * s * s))
    val f = focus.coerceIn(0f, 1f)
    return RailWaveSpec.REST_ALPHA + (focused - RailWaveSpec.REST_ALPHA) * f
}

/**
 * 列表滑动波心：相邻两组之间按滚动进度连续插值（from→to，
 * progress 0→1），不再组级离散跳。focus 仍停 0.35、波幅不变，
 * 只是波心位置随滚动进度在相邻组字母槽间平滑移动；字母滑动/
 * 点按波心仍严格等于手指 y，不走这里。纯函数单测锁。
 */
internal data class RailScrollWaveCenter(
    val from: RailItem,
    val to: RailItem,
    val progress: Float,
)

/**
 * 滚动位置（组起点同单位：竖屏 item、横屏行）→ 波心插值段。
 * starts 为各组起点（组 rail 项 to 起点位置），不必预排序；
 * 位置在首组前停首组、末组后停末组，段内 progress 线性。
 * 跨组瞬间 progress 归零且 from 换到下一组，波心位置连续无台阶。
 */
internal fun railScrollWaveCenter(
    starts: List<Pair<RailItem, Float>>,
    position: Float,
): RailScrollWaveCenter? {
    if (!position.isFinite()) return null
    val sorted = starts.filter { it.second.isFinite() }.sortedBy { it.second }
    if (sorted.isEmpty()) return null
    val fromIndex = sorted.indexOfLast { it.second <= position }
    if (fromIndex < 0) {
        val first = sorted.first().first
        return RailScrollWaveCenter(first, first, 0f)
    }
    val from = sorted[fromIndex]
    val to = sorted.getOrNull(fromIndex + 1)
        ?: return RailScrollWaveCenter(from.first, from.first, 0f)
    val span = to.second - from.second
    if (span <= 0f) return RailScrollWaveCenter(from.first, from.first, 0f)
    return RailScrollWaveCenter(
        from.first, to.first,
        ((position - from.second) / span).coerceIn(0f, 1f),
    )
}

/** 波心 y 在相邻组槽中心间插值；一端缺槽（不在 rail 上）退另一端。 */
internal fun railWaveCenterYLerp(
    fromY: Float?,
    toY: Float?,
    progress: Float,
): Float? = when {
    fromY == null -> toY
    toY == null -> fromY
    else -> fromY + (toY - fromY) *
        (if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f)
}

/**
 * 滚动位置（item/行单位）：首个可见项下标＋其已滚出比例。
 * 跨项瞬间下标 +1、比例归零，位置连续；比例夹 [0,1] 防负偏移。
 */
internal fun railScrollPosition(
    firstVisibleIndex: Int,
    firstVisibleOffsetPx: Int,
    firstVisibleSizePx: Int,
): Float = firstVisibleIndex + if (firstVisibleSizePx > 0) {
    (firstVisibleOffsetPx.toFloat() / firstVisibleSizePx).coerceIn(0f, 1f)
} else 0f

/** focus 目标：按住字母 1、列表滑动 0.35、常态 0。同一状态机三入口。 */
internal fun railFocusTarget(scrolling: Boolean, railPressed: Boolean): Float =
    when {
        railPressed -> 1f
        scrolling -> RailWaveSpec.SCROLL_FOCUS
        else -> 0f
    }

/**
 * 无关元素（chrome）透明度，由 focus 插值：0→全显，
 * 0.35（列表滑动）→20%，1（按住）→全隐。位置不动，只改透明度。
 */
internal fun railChromeAlphaForFocus(focus: Float): Float {
    val f = focus.coerceIn(0f, 1f)
    return if (f <= RailWaveSpec.SCROLL_FOCUS) {
        1f - (1f - RailWaveSpec.CHROME_SCROLL_ALPHA) *
            (f / RailWaveSpec.SCROLL_FOCUS)
    } else {
        RailWaveSpec.CHROME_SCROLL_ALPHA *
            (1f - (f - RailWaveSpec.SCROLL_FOCUS) /
                (1f - RailWaveSpec.SCROLL_FOCUS))
    }
}

/**
 * 列表其他组透明度：选中组恒全显；非选中组只在 focus 越过
 * 列表滑动段（0.35）后原位淡出，focus=1 时全隐。无选中组
 * （常态/列表滑动/房子）全显。位置不动、不重排版。纯函数单测锁。
 */
internal fun railOtherGroupAlpha(
    focus: Float,
    isSelected: Boolean,
    hasSelection: Boolean,
): Float {
    if (!hasSelection || isSelected) return 1f
    val f = focus.coerceIn(0f, 1f)
    if (f <= RailWaveSpec.SCROLL_FOCUS) return 1f
    return 1f - (f - RailWaveSpec.SCROLL_FOCUS) /
        (1f - RailWaveSpec.SCROLL_FOCUS)
}

/** 快滑震动节流：距上次震动不足 70ms 不连震。 */
internal fun railShouldTick(nowMs: Long, lastTickMs: Long): Boolean =
    lastTickMs == 0L || nowMs - lastTickMs >= RailWaveSpec.TICK_THROTTLE_MS

/**
 * 按住项 → 选中组（原列表里淡出其他组的那一组）。空字母落
 * 最近有应用组（resolveLetterAnchor 同口径）；房子无组；
 * 眼睛未解锁无组（下拉解锁手势不进聚焦）。纯函数单测锁。
 */
internal fun railFocusSection(
    item: RailItem?,
    azLetters: Set<Char>,
    hiddenUnlocked: Boolean,
): RailItem? = when (item) {
    null, RailItem.House -> null
    RailItem.Star, RailItem.Unread, RailItem.Fold -> item
    RailItem.Eye -> if (hiddenUnlocked) item else null
    is RailItem.Letter -> {
        val resolved = if (item.char == '#') {
            if ('#' in azLetters) '#' else null
        } else {
            resolveLetterAnchor(item.char, azLetters.associateWith { 0 })
        }
        resolved?.let { RailItem.Letter(it) }
    }
}

/** 首页选择器按住态 → 聚焦项（与应用中心 rail 同一状态机）。 */
internal fun railFocusItemFromHome(
    target: com.bobot.ailauncher.data.UiPrefs.HomeRailTarget?,
    letter: Char?,
): RailItem? = when (target) {
    null -> null
    com.bobot.ailauncher.data.UiPrefs.HomeRailTarget.LETTER ->
        letter?.let { RailItem.Letter(it) }
    com.bobot.ailauncher.data.UiPrefs.HomeRailTarget.DOCK -> RailItem.Star
    com.bobot.ailauncher.data.UiPrefs.HomeRailTarget.HIDDEN -> RailItem.Eye
}

/**
 * 房子槽中心 y（px，相对 rail 容器顶＝列表视口顶）：房子恒为
 * 项目表首项、显示槽首槽（竖屏全字母/横屏凝缩同口径），中心
 * ＝rail 落位顶边＋槽高一半。容器高/占比/槽数全由调用点按
 * 实测几何传入，屏高与项目数变了自动跟，不写死百分比。
 * 纯函数单测锁。
 */
internal fun railHouseSlotCenterYPx(
    containerHeightPx: Float,
    fraction: Float,
    slotCount: Int,
    maxRowHeightPx: Float,
): Float {
    if (containerHeightPx <= 0f || slotCount <= 0) return 0f
    val (topPx, heightPx) = railPlacement(
        containerHeightPx, fraction, slotCount,
        visible = true, maxRowHeightPx = maxRowHeightPx,
    )
    return topPx + heightPx / slotCount / 2f
}

/**
 * 聚焦下移量（px）：锚点滚到视口顶后列表整体下移此量，组头
 * 中心（锚点顶＋组头半高）与房子槽中心同线。尾部组滚不到
 * 视口顶时锚点实际偏移为正，下移量相应减小直至 0，组停在
 * 能到的最高处（行为不变）。纯函数单测锁。
 */
internal fun railFocusTranslationPx(
    houseCenterYPx: Float,
    headerHalfHeightPx: Float,
    anchorOffsetPx: Int = 0,
): Float = (houseCenterYPx - headerHalfHeightPx - anchorOffsetPx)
    .coerceAtLeast(0f)

/**
 * 跨组交叉淡化倍率：新选中组 0.25→1、旧组 1→0，约 80ms；
 * 其余组 1（由 focus 其他组淡出管）。纯函数单测锁。
 */
internal fun railCrossfadeAlpha(
    progress: Float,
    isSelected: Boolean,
    isPrevious: Boolean,
): Float {
    val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 1f
    return when {
        isSelected && isPrevious -> 1f
        isSelected -> 0.25f + 0.75f * p
        isPrevious -> 1f - p
        else -> 1f
    }
}

/**
 * focus 状态机：临界阻尼弹簧 ζ=1、k=1000 驱动 0/0.35/1 三档，
 * 按下/滑动/列表滚动/松手全走这一条；减动态贴合。
 * 返回当前 focus 值（读它即订阅，波浪/chrome/其他组共用）。
 */
@Composable
internal fun rememberRailFocusState(
    scrolling: Boolean,
    railPressed: Boolean,
    reduceMotion: Boolean,
): State<Float> {
    val target = railFocusTarget(scrolling, railPressed)
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target, reduceMotion) {
        if (reduceMotion) {
            anim.snapTo(target)
        } else {
            anim.animateTo(
                target,
                spring(
                    dampingRatio = RailWaveSpec.SPRING_DAMPING_RATIO,
                    stiffness = RailWaveSpec.SPRING_STIFFNESS,
                )
            )
        }
    }
    return remember { derivedStateOf { anim.value } }
}

/** focus 当前值版（波浪逐帧算位移用，读值即订阅重组）。 */
@Composable
internal fun rememberRailFocusValue(
    scrolling: Boolean,
    railPressed: Boolean,
    reduceMotion: Boolean,
): Float = rememberRailFocusState(scrolling, railPressed, reduceMotion).value

/**
 * 聚焦下移状态：按住时列表整体下移 [targetPx]（锚点在视口
 * 顶、组头对齐房子线）；松手下移量在约 180ms 内收回，同时
 * 以滚动补偿同量反向滚，组头原地不动、其他组原位淡回，
 * 收完列表停在组头对齐房子线的自然滚动位置。全程无负
 * offset 落位。translationPx 在 graphicsLayer 里读（绘制期），
 * 不触发重组。
 */
internal class RailFocusTranslationState {
    var translationPx by mutableFloatStateOf(0f)
        internal set
    internal var targetPx = 0f
    internal var wasFocused = false
    internal var lastHouseLinePx = 0f
    internal var landed = false

    /** 落位后按锚点实际偏移夹下移量（尾部组停最高处）。 */
    fun onLanded(houseLinePx: Float, anchorOffsetPx: Int) {
        targetPx = railFocusTranslationPx(houseLinePx, 0f, anchorOffsetPx)
        landed = true
        if (wasFocused) translationPx = targetPx
    }
}

@Composable
internal fun rememberRailFocusTranslation(
    focused: Boolean,
    houseLinePx: Float,
    scrollBy: suspend (Float) -> Unit,
): RailFocusTranslationState {
    val state = remember { RailFocusTranslationState() }
    // 同帧生效：聚焦当帧下移量就到位，与 alpha 切换、锚点
    // 落位同帧，不等 effect（709 空白帧根因之一）。
    if (focused) {
        if ((!state.wasFocused && !state.landed) ||
            state.lastHouseLinePx != houseLinePx
        ) {
            state.targetPx = houseLinePx
        }
        state.translationPx = state.targetPx
    } else {
        state.landed = false
    }
    state.wasFocused = focused
    state.lastHouseLinePx = houseLinePx
    LaunchedEffect(focused) {
        if (focused) return@LaunchedEffect
        var prev = state.translationPx
        if (prev <= 0f) return@LaunchedEffect
        val startPx = prev
        var startNanos = 0L
        while (prev > 0f) {
            val frame = withFrameNanos { it }
            if (startNanos == 0L) startNanos = frame
            val t = ((frame - startNanos) / 1_000_000f /
                RailWaveSpec.RELEASE_MS).coerceIn(0f, 1f)
            val cur = startPx * (1f - t)
            state.translationPx = cur
            // 滚动补偿：下移收回多少，内容就反向滚多少，净位移 0
            scrollBy(cur - prev)
            prev = cur
        }
        state.translationPx = 0f
    }
    return state
}

/**
 * 跨组交叉淡化状态：选中组一换，progress 当帧归零（组合期
 * 检测，绘制期读），约 80ms 升回 1；首次进聚焦/松手不淡化。
 */
internal class RailGroupCrossfadeState {
    var progress by mutableFloatStateOf(1f)
        internal set
    internal var current: RailItem? = null
    internal var previous: RailItem? = null

    /** 组透明度倍率（绘制期读 progress）。 */
    fun alphaFor(section: RailItem?, base: Float): Float {
        val p = progress
        if (p >= 1f || previous == null) return base
        return when (section) {
            current -> base * railCrossfadeAlpha(p, true, false)
            previous -> maxOf(base, railCrossfadeAlpha(p, false, true))
            else -> base
        }
    }
}

@Composable
internal fun rememberRailGroupCrossfade(
    focusSection: RailItem?,
    reduceMotion: Boolean,
): RailGroupCrossfadeState {
    val state = remember { RailGroupCrossfadeState() }
    if (focusSection != state.current) {
        state.previous = state.current
        state.current = focusSection
        state.progress =
            if (!reduceMotion && focusSection != null &&
                state.previous != null
            ) 0f else 1f
    }
    LaunchedEffect(focusSection) {
        if (state.progress >= 1f) return@LaunchedEffect
        var startNanos = 0L
        while (state.progress < 1f) {
            val frame = withFrameNanos { it }
            if (startNanos == 0L) startNanos = frame
            state.progress = ((frame - startNanos) / 1_000_000f /
                RailWaveSpec.CROSSFADE_MS).coerceIn(0f, 1f)
        }
    }
    return state
}

/**
 * 横竖屏共用的 focus 装配：focus 状态机＋选中组＋跨组交叉
 * 淡化一次装好，组透明度走 [groupAlpha]（绘制期读，位置
 * 不动）。竖屏/横屏此前各抄一份同样的装配，口径只此一处。
 */
internal class RailFocusAssembly internal constructor(
    val focusState: State<Float>,
    val focusSection: RailItem?,
    private val crossfade: RailGroupCrossfadeState,
) {
    fun groupAlpha(section: RailItem?): () -> Float = {
        crossfade.alphaFor(
            section,
            railOtherGroupAlpha(
                focusState.value,
                isSelected = section != null && focusSection == section,
                hasSelection = focusSection != null,
            ),
        )
    }
}

@Composable
internal fun rememberRailFocusAssembly(
    scrolling: Boolean,
    effectiveRailFocus: RailItem?,
    azLetters: Set<Char>,
    hiddenUnlocked: Boolean,
    reduceMotion: Boolean,
): RailFocusAssembly {
    val focusState = rememberRailFocusState(
        scrolling = scrolling,
        railPressed = effectiveRailFocus != null,
        reduceMotion = reduceMotion,
    )
    val focusSection = railFocusSection(
        effectiveRailFocus, azLetters, hiddenUnlocked,
    )
    val crossfade = rememberRailGroupCrossfade(focusSection, reduceMotion)
    return RailFocusAssembly(focusState, focusSection, crossfade)
}

/** 组淡出修饰：只改透明度，位置尺寸不动（不动清单）。 */
internal fun Modifier.railGroupAlpha(alphaProvider: () -> Float): Modifier =
    graphicsLayer { alpha = alphaProvider() }
