// AppCenterContent 拆分段：由 AppCenter.kt 202–2523 行的 AppCenterContent
// 拆出（VerifyError 修复：单 composable 约 2300 行、寄存器 v285，疑似超大方法
// 触发 Compose 编译器 codegen 问题）。只拆方法，不改行为、不改 UI：
// 每段均为原样移动 + 参数化；局部函数与状态语义一字不动。
@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.bobot.ailauncher.ui.apps

import android.content.Context
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.bobot.ailauncher.data.AppCatalog
import com.bobot.ailauncher.data.AppInfo
import com.bobot.ailauncher.data.AppVerb
import com.bobot.ailauncher.data.CalEvent
import com.bobot.ailauncher.data.AppUsageTracker
import com.bobot.ailauncher.data.HiddenApps
import com.bobot.ailauncher.data.SmartCard
import com.bobot.ailauncher.data.SmartCardAction
import com.bobot.ailauncher.data.SmartCardKind
import com.bobot.ailauncher.data.UiPrefs
import com.bobot.ailauncher.ui.components.AppIconImage
import com.bobot.ailauncher.ui.home.IntentCapsuleField
import com.bobot.ailauncher.ui.theme.AILauncherColors
import com.bobot.ailauncher.ui.theme.AILauncherType
import com.bobot.ailauncher.ui.theme.confirmHaptic
import com.bobot.ailauncher.ui.theme.tickHaptic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Stageshow 应用中心优化（Bob 2026-11-21 拍板「就按这个设计做」，设计文档
 * appcenter-stageshow-optimization-design.md §3）——纯函数，供单测锁死：
 * 3.1 一键隐藏按钮：收金（白卡面＋标题色字）＋缩文案；
 * 3.2 组标记说一种语言：幽灵标记透明度统一 0.35；
 * 3.4 折叠组头用刊头体：小字、tracking、Title 深灰；
 * 3.5 计数只在搜索态出现：默认态不显示，搜索态回来。
 * 3.3 rail 字母宋体见 WaveRail.kt（railLetterFontFamily）；行与动效不动。
 */

/** 组标记幽灵透明度（3.2）：收藏 ★／隐藏 👁／锁占位与吸顶悬停同值，一套导航只用一种音量。 */
internal const val AppCenterGhostMarkerAlpha = 0.35f

/**
 * A 杂志排版（Bob 2026-12-23 选 A＋动效＋rail 人体工学）几何口径，
 * 纯常量供单测锁：行高 52（图标 40＋上下 6，审计全修收一档）、图标左轴 52
 * （段 padding start 36＋行内 16）、组标行 32、组标左轴与图标列
 * 左轴同为 52（Bob 2026-12-23 晚：组标字母/图标左边缘与应用
 * 图标对齐，不偏左悬着）、行右缩进 56 避 rail（48 宽＋8 呼吸）。
 */
internal const val AppCenterRowHeightDp = 52
internal const val AppCenterRowIconDp = 40
internal const val AppCenterRowStartDp = 36
internal const val AppCenterRowEndDp = 56
internal const val AppCenterIconAxisDp = AppCenterRowStartDp + 16
internal const val AppCenterGroupHeaderHeightDp = 32
internal const val AppCenterGroupLabelStartDp = AppCenterIconAxisDp
/** 吸顶图标轨（Bob 2026-12-23 B 同材质连片＋字母入轨）：细行高 34
 * 常驻不变，徽章方块与迷你图标同规格 22dp、间距 6，轨容量
 * 9 格连续流，超量从右端丢弃。轨首格左边缘与下方应用行图标列
 * 左轴对齐（同为 52dp，Bob 2026-12-23 晚），元素在 28dp 槽内
 * 居中；槽宽固定不随动画收放（宽度不一致的根源就是旧版槽宽
 * 随进度 0→28 收放，滚动中各元素常处中间宽度）。 */
internal const val AppCenterStickyTrailHeightDp = 34
internal const val AppCenterStickyTrailIconDp = 22
internal const val AppCenterStickyTrailGapDp = 6
internal const val AppCenterStickyTrailSlotDp =
    AppCenterStickyTrailIconDp + AppCenterStickyTrailGapDp
internal const val AppCenterStickyTrailStartDp = AppCenterIconAxisDp

/**
 * 列表顶部呼吸距：轨行与首行之间 8dp（659 定）。
 * 665/666 教训：DstIn alpha 消隐遮罩（Offscreen 图层＋drawWithContent
 * 全高矩形渐变）在 Bob 真机（nubia）上两版都把整列应用擦没，
 * 理论上带下 alpha=1 应原样保留、真机不成立——遮罩机制整体撤除，
 * 列表硬切也比空白强。渐变过渡以后用别的安全办法，不再碰
 * BlendMode 遮罩盖 LazyColumn。
 */
internal const val AppCenterListTopPaddingDp = 8

/** 轨槽位左边缘（相对轨容器）：固定网格，位置只由槽序决定。 */
internal fun stickyTrailSlotXDp(position: Int): Int =
    position * AppCenterStickyTrailSlotDp

/**
 * 置顶轨迹动效重设计（Bob 2027-01-02 拍板设计稿）：离散槽位
 * →滚动连续。入轨由滚动偏移连续驱动（行中心距切断边
 * 56→0dp，图标 40→22dp 逐帧直算，手指停它停、倒滚原路回）；
 * 落槽弹簧 ζ=0.9、k=420 继承滚动速度约 220ms 收尾，邻居
 * 逐格延迟 12ms、振幅 0.85^n 让位成波纹不齐步；出轨右端
 * 缩放 0.88＋淡出 160ms；快滑不切换模式，滞后上限 1 格、
 * 停稳弹簧追平；减动态贴合。与波心跟手指同一种「位置由
 * 输入决定、弹簧只收尾」。
 */
internal const val StickyTrailEntryDistanceDp = 56f
internal const val StickyTrailEntryFromIconDp = 40f
internal const val StickyTrailSpringDamping = 0.9f
internal const val StickyTrailSpringStiffness = 420f
internal const val StickyTrailNeighborDelayMs = 12L
internal const val StickyTrailNeighborDecay = 0.85f
internal const val StickyTrailExitScale = 0.88f
internal const val StickyTrailExitMs = 160

/**
 * 入轨进度（纯函数单测锁）：待收行中心距切断边（列表视口顶）
 * 56dp 时 0、到边 0dp 时 1，线性连续；越过边（已入轨）夹 1，
 * 还远夹 0。倒滚距离变大进度原路减小。
 */
internal fun stickyTrailEntryProgress(centerDistanceDp: Float): Float =
    if (!centerDistanceDp.isFinite()) 0f
    else (1f - centerDistanceDp / StickyTrailEntryDistanceDp)
        .coerceIn(0f, 1f)

/** 入轨图标边长（dp，纯函数）：40→22 随进度线性，落槽即轨规格。 */
internal fun stickyTrailEntryIconDp(progress: Float): Float {
    val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    return StickyTrailEntryFromIconDp +
        (AppCenterStickyTrailIconDp - StickyTrailEntryFromIconDp) * p
}

/** 入轨下移量（dp，纯函数）：进度 0 时在轨行下方 56dp，落槽归零。 */
internal fun stickyTrailEntrySinkDp(progress: Float): Float {
    val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    return StickyTrailEntryDistanceDp * (1f - p)
}

/** 邻居让位延迟（ms，纯函数）：逐格 12ms，首槽不等。 */
internal fun stickyTrailNeighborDelayMs(slotIndex: Int): Long =
    slotIndex.coerceAtLeast(0) * StickyTrailNeighborDelayMs

/** 邻居让位振幅（纯函数）：0.85^n 衰减，越远越柔（弹簧刚度同乘）。 */
internal fun stickyTrailNeighborAmplitude(slotIndex: Int): Float =
    StickyTrailNeighborDecay.pow(slotIndex.coerceAtLeast(0).toFloat())

/**
 * 快滑滞后上限（纯函数）：显示位置与目标差夹在 1 格内，
 * 弹簧再慢也不积压错位；停稳后弹簧把剩下 ≤1 格追平。
 */
internal fun stickyTrailClampLagDp(displayDp: Float, targetDp: Float): Float =
    displayDp.coerceIn(
        targetDp - AppCenterStickyTrailSlotDp,
        targetDp + AppCenterStickyTrailSlotDp,
    )

/** 整页入场位移（A 分区托盘，Bob 2026-12-26）：内容已就位、
 * 整页从下方 40dp 滑入，透明度恒 1——砍逐行级联，进页面
 * 主内容立即可见，不再半秒空白。 */
internal fun appCenterPageEntranceOffsetDp(progress: Float): Float =
    (1f - progress.coerceIn(0f, 1f)) * 40f

/**
 * 组标行：只留字母/图标（Bob 2026-12-23：金线与长白线都删，
 * 多组同屏几条横线太乱；靠留白分段）。未读信封后不标计数。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppCenterGroupHeader(
    label: String? = null,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(AppCenterGroupHeaderHeightDp.dp)
            .then(
                if (onLongClick != null) Modifier.combinedClickable(
                    onClick = {}, onLongClick = onLongClick
                ) else Modifier
            )
            .padding(
                start = AppCenterGroupLabelStartDp.dp,
                end = AppCenterRowEndDp.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AILauncherColors.current.Title.copy(alpha = 0.88f),
                modifier = Modifier.size(16.dp).semantics { invisibleToUser() }
            )
        } else if (label != null) {
            Text(
                text = label,
                fontFamily = FontFamily.Serif,
                fontSize = AILauncherType.Body.fontSize,
                lineHeight = AILauncherType.Body.lineHeight,
                fontWeight = FontWeight.Bold,
                color = AILauncherColors.current.Title.copy(alpha = 0.88f),
                maxLines = 1
            )
        }
    }
}


/**
 * 动词方签（Bob 2026-12-26 C 融合定版，12-27 分类即搜索缩小）：
 * 底部方签排与搜索同排，无「全」签，AI 签固定首位金底，
 * 36dp 方签圆角 11 与应用图标同族，48dp 触控框内左对齐
 * （视觉左缘＝图标左轴），选中墨底；签上不显示未读数
 * （Bob 2026-12-27，未读只在应用行右轴报）。搜索圆 40dp
 * 分主次：方的是分类，圆的是行动。
 * 对齐：首签左缘与应用图标左缘同轴（52dp），签横滑。
 */
internal const val VerbChipSizeDp = 36
internal const val VerbChipTouchDp = 48
internal const val VerbChipGapDp = 6
internal const val VerbChipCornerDp = 11
internal const val SearchButtonVisualDp = 40

/**
 * 签顺序按用户习惯（纯函数）：每词习惯分＝该类应用使用分合计
 * （调用点用 AppUsageTracker.usageScoreForSearch 汇总），未读作
 * 有限加权（每条 +2、封顶 +20）——有新消息的类靠前一点，但
 * 不盖过长期习惯；同分按词表序稳定。调用点入场冻结顺序，
 * 使用中不跳位，下次进入才按新习惯重排。
 */
internal fun verbOrderByHabit(
    present: List<AppVerb>,
    habitScores: Map<AppVerb, Double>,
    unreadCounts: Map<AppVerb, Int>
): List<AppVerb> = present.sortedWith(
    compareByDescending<AppVerb> {
        (habitScores[it] ?: 0.0) + minOf(20, (unreadCounts[it] ?: 0) * 2)
    }.thenBy { it.ordinal }
)

/**
 * 签排可滑感知（纯函数，Bob 2026-12-27 初始态感觉不到签可
 * 左右滑）：签多于容器时，容器宽度收口到「下一签视觉半露」
 * 处——整签之后正好露出半颗签截在边缘，一眼知道还能滑；
 * 全部装得下时用满可用宽，不收口。签触控框 48dp、视觉 36dp
 * 左对齐、间距 6dp，步距 54dp，半露＝下一签起点 +18dp。
 */
internal fun verbChipsPeekWidthDp(availableDp: Int, chipCount: Int): Int {
    if (chipCount <= 0 || availableDp <= 0) return availableDp
    val pitch = VerbChipTouchDp + VerbChipGapDp
    val total = chipCount * pitch - VerbChipGapDp
    if (total <= availableDp) return availableDp
    val fullChips = (availableDp - VerbChipSizeDp / 2) / pitch
    if (fullChips < 1) return availableDp
    return fullChips * pitch + VerbChipSizeDp / 2
}

@Composable
internal fun AppCenterVerbChipsRow(
    presentVerbs: List<AppVerb>,
    selected: AppVerb?,
    onSelect: (AppVerb?) -> Unit,
    // AI 签固定首位（Bob 2026-12-27）：金底同方签设计，长按
    // 「标记为 AI 应用」标记后进 AI 签结果；无 AI 应用不出签。
    aiPresent: Boolean = false,
    aiSelected: Boolean = false,
    onSelectAi: () -> Unit = {},
    reduceMotion: Boolean = false,
    // 点选收起后签不可点（隐形占位不拦触摸），见 bottomChipsCollapse
    enabled: Boolean = true,
    // 左右滑引导用过即停（Bob 2027-01-02）：guideDone 后入场
    // 轻滑永不演；手动横滑或点任意签经 onGuideUsed 写持久标记。
    guideDone: Boolean = false,
    onGuideUsed: () -> Unit = {},
    // 只在进入铺开时演引导；用户先操作选了别的方式即取消
    // 本次演（不写标记，下次进入铺开再演）。
    guideEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    if (presentVerbs.isEmpty() && !aiPresent) return
    val chipCount = presentVerbs.size + if (aiPresent) 1 else 0
    val listState = rememberLazyListState()
    val canScrollForward by remember {
        derivedStateOf { listState.canScrollForward }
    }
    val canScrollBackward by remember {
        derivedStateOf { listState.canScrollBackward }
    }
    // 入场轻滑一次（Bob 2026-12-27 可滑感知）：还有签藏在右边
    // 时，签排自己往左挪一小步再回来，克制不抢焦点。2027-01-02
    // 起用过即停：手动横滑或点过签写持久标记，之后永不演；
    // 只在进入铺开时演，用户先操作即取消。减动态不演且不写
    // 标记。引导自己的程序滚动不算用过（guidePlaying 挡）。
    val density = LocalDensity.current
    var guidePlaying by remember { mutableStateOf(false) }
    val guideUsedNow by rememberUpdatedState(onGuideUsed)
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling && !guidePlaying) guideUsedNow()
        }
    }
    LaunchedEffect(guideEnabled) {
        if (!guideEnabled || guideDone || reduceMotion) {
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(650)
        if (!chipsGuideShouldPlay(
                guideDone, reduceMotion,
                overflow = listState.canScrollForward,
            ) || listState.isScrollInProgress
        ) {
            return@LaunchedEffect
        }
        guidePlaying = true
        val nudgePx = with(density) { 22.dp.toPx() }
        listState.animateScrollBy(nudgePx, tween(360, easing = FastOutSlowInEasing))
        kotlinx.coroutines.delay(160)
        if (!listState.isScrollInProgress) {
            listState.animateScrollBy(-nudgePx, tween(360, easing = FastOutSlowInEasing))
        }
        guidePlaying = false
    }
    BoxWithConstraints(modifier = modifier) {
        val rowWidthDp = verbChipsPeekWidthDp(maxWidth.value.toInt(), chipCount)
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(end = VerbChipGapDp.dp),
            horizontalArrangement = Arrangement.spacedBy(VerbChipGapDp.dp),
            modifier = Modifier
                .width(rowWidthDp.dp)
                // 边缘渐隐：用内容 alpha 蒙版（DstIn）淡掉靠边
                // 的签，不铺色块罩——壁纸什么色都成立（旧渐隐罩
                // 与壁纸对不上成色块，冒烟证伪过）。还能往右滑
                // 时右缘渐隐，滑回来左缘同理；到头即恢复实边。
                .graphicsLayer(alpha = 0.99f)
                .drawWithContent {
                    drawContent()
                    val fadePx = 28.dp.toPx()
                    if (canScrollForward) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Black, Color.Transparent),
                                startX = size.width - fadePx,
                                endX = size.width
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                    if (canScrollBackward) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, Color.Black),
                                startX = 0f,
                                endX = fadePx
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                }
                .testTag("appcenter_verb_chips")
        ) {
        if (aiPresent) {
            item(key = "verb:ai") {
                VerbChip(
                    label = "AI",
                    selected = aiSelected,
                    gold = true,
                    enabled = enabled,
                    onClick = { onGuideUsed(); onSelectAi() }
                )
            }
        }
        items(presentVerbs, key = { "verb:${it.id}" }) { verb ->
            VerbChip(
                label = verb.label,
                selected = selected == verb,
                enabled = enabled,
                onClick = { onGuideUsed(); onSelect(if (selected == verb) null else verb) }
            )
        }
        }
    }
}

@Composable
private fun VerbChip(
    label: String,
    selected: Boolean,
    gold: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(VerbChipTouchDp.dp)
            .semantics { contentDescription = "只看「$label」" }
            // 681：外层 48dp 触控框默认涟漪是方形灰框（Bob 真机），
            // 关掉 indication，选中态墨底本身就是反馈。
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled
            ) { onClick() },
        // 审计全修：视觉左缘对齐图标左轴，不在触控框内居中漂移
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(VerbChipSizeDp.dp)
                .clip(RoundedCornerShape(VerbChipCornerDp.dp))
                .background(
                    when {
                        selected -> AILauncherColors.current.Title
                        // AI 签金底白字（Bob 2026-12-27），与方签同尺寸同圆角
                        gold -> AILauncherColors.current.Accent
                        // 签面降白带暖（审计：白得跳），与纸底同色温
                        else -> AILauncherColors.current.AccentSoft
                    }
                )
                .border(
                    1.dp,
                    when {
                        selected -> AILauncherColors.current.Title
                        gold -> AILauncherColors.current.Accent
                        else -> AILauncherColors.current.Divider
                    },
                    RoundedCornerShape(VerbChipCornerDp.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = AILauncherType.Body.fontSize,
                lineHeight = AILauncherType.Body.lineHeight,
                // 字重降一档（Bob 2026-12-27，同字母导航减重）：选中/
                // AI 签 Medium、未选 Light，不抢列表焦点。
                fontWeight = if (selected || gold) FontWeight.Medium else FontWeight.Light,
                color = when {
                    // AI 签选中墨底金字，与未选中金底白字互换分状态
                    selected && gold -> AILauncherColors.current.Accent
                    selected -> AILauncherColors.current.Background
                    gold -> Color.White
                    else -> AILauncherColors.current.Title
                },
                maxLines = 1
            )
        }
    }
}

/**
 * 筛选标题行文案（纯函数，Bob 2026-12-27）：一字签在标题写
 * 完整词「聊天 · 6 个应用」，不刻意加「搜」字，标题不报未读
 * （未读只在应用行右轴）。AI 签与关键字搜索同一套表达。
 */
internal fun verbFilterTitle(verb: AppVerb, appCount: Int): String =
    "${verb.fullLabel} · $appCount 个应用"

internal fun aiFilterTitle(appCount: Int): String =
    "AI 应用 · $appCount 个应用"

internal fun keywordFilterTitle(keyword: String, appCount: Int): String =
    "「${keyword.trim()}」· $appCount 个应用"

/**
 * 键盘是否正在收起到零（纯函数，Bob 2026-12-27 搜索返回一步）：
 * ime 动画下界为 0 且当前高度比上一进度帧明显下降，才算收起；
 * 键盘升起（高度上升）、换输入法/表情面板调高（下界不为 0）
 * 都不算，避免误关搜索。
 */
internal fun imeClosingToZero(lowerBoundBottomPx: Int, prevBottomPx: Int, currentBottomPx: Int): Boolean =
    lowerBoundBottomPx == 0 && prevBottomPx > 0 && currentBottomPx < prevBottomPx - 4

/** 应用中心返回分层（Bob 2026-12-27 录屏：搜微信返回到结果页，
 * 再返回直接跳主页、跳过应用中心初始态，不合理）。一层一退：
 * 分类筛选态清空回初始；键盘/搜索态关搜索落结果页（查询保留）；
 * 结果页（有查询、搜索已关）清空回初始；初始态不接、落主页。 */
internal enum class AppCenterBackLayer {
    ClearFilter, CloseSearch, ClearQuery, PassThrough
}

internal fun appCenterBackLayer(
    filterActive: Boolean,
    searchOpen: Boolean,
    query: String
): AppCenterBackLayer = when {
    // 展开态返回先收回搜索按钮、筛选保留（Bob 2027-01-02
    // 首进展开稿：选签/返回/点空白收回）；收回后再返回才清筛选。
    searchOpen -> AppCenterBackLayer.CloseSearch
    filterActive -> AppCenterBackLayer.ClearFilter
    query.isNotEmpty() -> AppCenterBackLayer.ClearQuery
    else -> AppCenterBackLayer.PassThrough
}

/**
 * 旧逐行入场级联已砍（A 分区托盘）：入场改整页滑入（调用点
 * 根 Box 位移），行本身不再错峰淡入。保留修饰符签名免各段
 * 调用点大改，恒直通。
 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun Modifier.appCenterEntrance(order: Int, enabled: Boolean): Modifier = this

/** 一键隐藏按钮文案（3.1）：「藏起 N 个不常用的应用」——同一个 N 只说一次。 */
internal fun hideInactiveButtonText(inactiveCount: Int): String =
    "藏起 $inactiveCount 个不常用的应用"

/** 一键隐藏按钮底色（3.1）：安静白卡面，不再是金色满填 CTA。 */
internal fun hideInactiveButtonContainerColor(palette: AILauncherColors.Palette): Color =
    palette.Card

/** 计数是否显示（3.5）：打字才显示（过滤后剩几个，是有用的反馈）；默认态不显示。 */
internal fun shouldShowAppCenterCount(query: String): Boolean = query.isNotEmpty()

/** 竖屏刊头计数的文案（3.5，搜索态）。 */
internal fun appCenterCountText(count: Int): String = "共 $count 个"

/** 横屏顶栏计数的文案（3.5，搜索态）。 */
internal fun appCenterCountTextLandscape(count: Int): String = "$count 款"

/** 折叠组头文案（3.4）：竖屏横屏同一纯函数，不再各拼一份。 */
internal fun foldHeaderText(count: Int): String = "不常用 · $count 个"

/** 折叠组头刊头体样式（3.4）：与首页卡片标签同口径——Caption 小字、4.sp 字距、Title 深灰。 */
internal data class FoldHeaderStyle(val fontSize: TextUnit, val letterSpacing: TextUnit)

internal fun foldHeaderStyle(): FoldHeaderStyle =
    FoldHeaderStyle(AILauncherType.Caption.fontSize, 4.sp)

/**
 * 吸顶图标轨（Bob 2026-12-23 定版 B 同材质连片＋字母入轨，追加
 * 硬要求：滚动时置顶栏样式不要变、不要闪，只更新字母和后面的
 * 应用）。细行容器常驻在搜索胶囊与列表之间，高度/背景/位置
 * 全程不变；列表在细行下沿被布局干净切断（同底色幕布，不透字，
 * 不用渐隐）。换组只换字母方块内容与图标轨内容：无整行淡入
 * 淡出、无金线生长、无背景 alpha 变化、无 overlay 顶走。
 * 插入方向按右手拇指弧（Bob 2026-12-23 晚）：字母先上去占
 * 左首位，应用滚上去时插到最左边，字母和先到的应用被逐格推
 * 右。轨是连续流：A、B 切换不清空，新组字母与应用继续从左端
 * 插入，旧的逐格挤右，超出 9 格从右端丢弃（不用 +N）；应用
 * 不多时轨里可同时有 A、B、C 几个字母和它们的应用。往下滚
 * 反向：最左边的元素先掉下来放回列表，其余左移补位。行中心
 * 越过切断边即收进轨。迷你图标可点开应用、徽章可点跳到该组
 * （Bob 2026-12-23 晚）。动画降噪：槽宽固定，只动位移与透明度，
 * 缩放只 0.94→1，单步 360ms 柔和缓动，批量跳过直接贴合，
 * 余光几乎不察觉，让步给垂直滚动、不抢焦。
 */
internal enum class AppCenterStickyBadge { Dock, Unread, Letter, Fold, Hidden }

internal data class AppCenterStickySection(
    val badge: AppCenterStickyBadge,
    val letter: Char? = null,
    val headerIndex: Int,
    val appStartIndex: Int,
    val apps: List<AppInfo>,
) {
    val id: String get() = if (badge == AppCenterStickyBadge.Letter) "letter:$letter" else badge.name
}

/** 轨上一个元素：组徽章或应用，同一条连续流（Bob 2026-12-23
 * 晚：A、B 切换不清空，字母与应用继续从左端插入，旧的被逐格
 * 挤右，超出 9 格从右端丢弃；应用不多时轨里可同时有 A、B、C
 * 几个字母和它们的应用）。 */
internal data class AppCenterStickyTrailEntry(
    val section: AppCenterStickySection,
    val app: AppInfo? = null,
) {
    val id: String get() = if (app == null) "${section.id}:badge"
        else "${section.id}:${app.packageName}"
}

internal data class AppCenterStickyTrailState(
    /** 全部已滚过的流元素（时间序，旧→新）。 */
    val passedEntries: List<AppCenterStickyTrailEntry>,
    /** 下一个待收的元素（入轨连续渲染用），没有时 null。 */
    val nextEntry: AppCenterStickyTrailEntry?,
    /**
     * 待收元素入轨进度 0→1（滚动偏移连续驱动，见
     * [stickyTrailEntryProgress]）：已入轨元素随它逐格让位，
     * 待收图标随它上移缩小落首槽。
     */
    val entryProgress: Float = 0f,
)

/** 轨容量 9 格：可见窗口是最近 9 个，左→右最新→最旧。 */
internal const val AppCenterStickyTrailCapacity = 9

/** 流槽位是否可见：只有窗口内可见；待收候选在 -1、挤出候选
 * 在容量外，都不可见。信封是未读组徽章、流中普通一员
 * （Bob 2026-12-27：不固定首槽，随新元素挤推、挤出丢弃、
 * 回退随流回来），与字母徽章同一口径。 */
internal fun stickyTrailSlotVisible(
    position: Int,
    capacity: Int = AppCenterStickyTrailCapacity,
): Boolean = position in 0 until capacity

/**
 * 轨容量按行宽算（Bob 2026-12-29：横屏顶部滚动区域可以更宽）：
 * 扣首槽左轴、右缘与齿轮位 44dp 后按 28dp 槽宽铺满，竖屏
 * 411dp 算出 9 格与原口径一致；横屏 911dp 约 28 格，轨不再
 * 只占左四分之一。保底原容量 9、封顶 28 防超宽屏无限长。
 */
internal fun stickyTrailCapacityForWidthDp(
    widthDp: Int,
    startDp: Int,
    endDp: Int,
): Int = ((widthDp - startDp - endDp - 44) / AppCenterStickyTrailSlotDp)
    .coerceIn(AppCenterStickyTrailCapacity, 28)

/** 可见窗口在流中的下标（左→右降序）：最近 9 个，超量右端丢弃。 */
internal fun stickyTrailWindowIndices(
    passedCount: Int,
    capacity: Int = AppCenterStickyTrailCapacity,
): List<Int> {
    if (passedCount <= 0 || capacity <= 0) return emptyList()
    val oldest = maxOf(0, passedCount - capacity)
    return (passedCount - 1 downTo oldest).toList()
}

/**
 * 星保留（Bob 2026-12-28）：星标徽章是轨流中一员，上滑时照旧被
 * 新元素逐格挤右、挤出窗口丢弃，不永久固定；但下滑回退到顶
 * （星标组头重新可见、流中尚无已滚过元素）时星不能跟着掉出轨
 * 消失——轨左侧至少保留星这一个图标占首槽，与右侧齿轮对称。
 * 此时星正是待收的下一个元素（nextEntry），把它留在首槽可见
 * 而非候选槽 -1；再上滑它仍在首槽、随后被入轨元素逐格推右，
 * 与回退前 passed=1 时的首槽位置连续，不跳位。无星标组
 * （nextEntry 不是星徽章）不凭空造星，照旧候选槽不可见。
 * 其余元素（信封/字母/应用）口径不变，信封不回退成固定。
 */
internal fun stickyTrailRetainsStarAtTop(
    passedCount: Int,
    nextEntry: AppCenterStickyTrailEntry?,
): Boolean =
    passedCount == 0 && nextEntry?.app == null &&
        nextEntry?.section?.badge == AppCenterStickyBadge.Dock

/**
 * 轨渲染槽表（流下标 to 槽位）：待收候选在 -1（回退到顶保留的
 * 星在首槽 0）、可见窗口最近 9 个、刚挤出的一个在容量外做
 * 退出动画；不可见槽透明不可点（见 stickyTrailSlotVisible）。
 */
internal fun stickyTrailRenderSlots(
    passedCount: Int,
    nextEntry: AppCenterStickyTrailEntry?,
    capacity: Int = AppCenterStickyTrailCapacity,
): List<Pair<Int, Int>> = buildList {
    if (nextEntry != null) {
        add(passedCount to if (stickyTrailRetainsStarAtTop(passedCount, nextEntry)) 0 else -1)
    }
    stickyTrailWindowIndices(passedCount, capacity).forEachIndexed { position, index ->
        add(index to position)
    }
    val overflow = passedCount - capacity - 1
    if (overflow >= 0) add(overflow to capacity)
}

/**
 * 元素是否已收进轨：item 在首个可见项之前全算；正是首个可见项
 * 且已滚过自身一半（行中心越过切断边）也算。
 */
internal fun stickyEntryPassed(
    itemIndex: Int,
    itemHeightPx: Float,
    firstVisibleIndex: Int,
    firstVisibleOffsetPx: Int,
): Boolean =
    itemIndex < firstVisibleIndex ||
        (itemIndex == firstVisibleIndex && firstVisibleOffsetPx > itemHeightPx / 2f)

@Composable
internal fun rememberAppCenterStickyTrail(
    listState: LazyListState,
    sections: List<AppCenterStickySection>,
    density: Density,
): AppCenterStickyTrailState {
    val headerHeightPx = with(density) { AppCenterGroupHeaderHeightDp.dp.toPx() }
    val rowHeightPx = with(density) { AppCenterRowHeightDp.dp.toPx() }
    // 流元素表：每组徽章（组标行）＋其应用（行序），与列表同序。
    val stream = remember(sections) {
        buildList {
            sections.forEach { section ->
                add(section.headerIndex to AppCenterStickyTrailEntry(section))
                section.apps.forEachIndexed { i, app ->
                    add(
                        (section.appStartIndex + i) to
                            AppCenterStickyTrailEntry(section, app)
                    )
                }
            }
        }
    }
    val state by remember(stream, headerHeightPx, rowHeightPx) {
        derivedStateOf {
            val firstIdx = listState.firstVisibleItemIndex
            val offset = listState.firstVisibleItemScrollOffset
            var passedEnd = 0
            for ((itemIndex, entry) in stream) {
                val h = if (entry.app == null) headerHeightPx else rowHeightPx
                if (stickyEntryPassed(itemIndex, h, firstIdx, offset)) passedEnd++
                else break
            }
            // 入轨连续进度：待收行中心距切断边（视口顶＋顶部
            // 内边距）56→0dp 映射 0→1；待收行不在可见区（还
            // 在下方远处）进度 0。读 layoutInfo 逐帧跟随滚动。
            val nextItemIndex = stream.getOrNull(passedEnd)?.first
            val layout = listState.layoutInfo
            val nextVisible = nextItemIndex?.let { idx ->
                layout.visibleItemsInfo.firstOrNull { it.index == idx }
            }
            // 只在滚动中演入轨：静止时待收行停在切断边附近，
            // 入轨图标会与行图标双影悬在轨下；停滚进度归 0，
            // 轨行弹簧收尾（见 AppCenterStickyTrailRow）。
            val entryProgress = if (nextVisible == null ||
                !listState.isScrollInProgress
            ) 0f else {
                val centerDistPx = nextVisible.offset -
                    layout.beforeContentPadding + nextVisible.size / 2f
                stickyTrailEntryProgress(centerDistPx / density.density)
            }
            AppCenterStickyTrailState(
                passedEntries = stream.take(passedEnd).map { it.second },
                nextEntry = stream.getOrNull(passedEnd)?.second,
                entryProgress = entryProgress,
            )
        }
    }
    return state
}

/**
 * 轨内单个槽位（动效重设计 Bob 2027-01-02）：固定 28dp 槽宽、
 * 34dp 高，元素 22dp。落槽走弹簧 ζ=0.9、k=420（邻居刚度乘
 * 0.85^n、逐格延迟 12ms 让位成波纹），重定向保留当前速度
 * （继承滚动速度）；快滑不切换模式，显示滞后夹 1 格内。
 * 入轨元素（entryProgress 非空）从轨行下方 56dp 连续上移、
 * 图标 40→22dp 缩小落首槽，进度由滚动偏移直算；出轨元素
 * 缩放 0.88＋160ms 淡出。减动态贴合。
 */
@Composable
private fun StickyTrailSlot(
    slotIndex: Int,
    targetPosition: Float,
    visible: Boolean,
    exiting: Boolean,
    entryProgress: Float?,
    reduceMotion: Boolean,
    clickLabel: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val targetXDp = targetPosition * AppCenterStickyTrailSlotDp
    val animX = remember { Animatable(targetXDp) }
    val targetState = rememberUpdatedState(targetXDp)
    var prevSlot by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(slotIndex, reduceMotion) {
        val slotChanged = prevSlot != null && prevSlot != slotIndex
        prevSlot = slotIndex
        if (reduceMotion) {
            snapshotFlow { targetState.value }.collectLatest { animX.snapTo(it) }
        } else {
            // 邻居让位：换槽时逐格延迟再起弹簧，波纹不齐步；
            // 延迟期间目标继续变（入轨进度），起跑后 snapshotFlow
            // 逐帧重定向、速度继承，快滑滞后由绘制期夹 1 格。
            if (slotChanged) delay(stickyTrailNeighborDelayMs(slotIndex))
            snapshotFlow { targetState.value }.collectLatest { target ->
                animX.animateTo(
                    target,
                    spring(
                        dampingRatio = StickyTrailSpringDamping,
                        stiffness = StickyTrailSpringStiffness *
                            stickyTrailNeighborAmplitude(slotIndex),
                    )
                )
            }
        }
    }
    val exitAlpha by animateFloatAsState(
        targetValue = if (exiting) 0f else 1f,
        animationSpec = tween(
            if (reduceMotion) 0 else StickyTrailExitMs,
            easing = FastOutSlowInEasing
        ),
        label = "stickyTrailExitAlpha"
    )
    Box(
        modifier = Modifier
            .width(AppCenterStickyTrailSlotDp.dp)
            .height(AppCenterStickyTrailHeightDp.dp)
            .graphicsLayer {
                val displayX = stickyTrailClampLagDp(
                    animX.value, targetState.value
                )
                translationX = with(density) { displayX.dp.toPx() }
                val progress = entryProgress
                if (progress != null) {
                    // 入轨：下方 56dp 上移落槽，图标 40→22 缩小；
                    // 进度 0 时透明（不与列表行图标双影）。
                    translationY = with(density) {
                        stickyTrailEntrySinkDp(progress).dp.toPx()
                    }
                    val scale = stickyTrailEntryIconDp(progress) /
                        AppCenterStickyTrailIconDp
                    scaleX = scale
                    scaleY = scale
                    alpha = (progress * 3f).coerceIn(0f, 1f)
                } else if (exiting) {
                    alpha = exitAlpha
                    val scale = StickyTrailExitScale +
                        (1f - StickyTrailExitScale) * exitAlpha
                    scaleX = scale
                    scaleY = scale
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = visible,
                role = Role.Button,
                onClickLabel = clickLabel,
                onClick = onClick
            )
            .semantics { contentDescription = clickLabel },
        // 审计全修：轨图标左缘对齐应用图标左轴（槽内左对齐）
        contentAlignment = Alignment.CenterStart
    ) {
        content()
    }
}

/**
 * 常驻细行：容器样式固定（高度 34、透明底贴页面底色、首格左边缘
 * 与下方应用行图标列左轴 52dp 对齐），滚动全程不重建不闪，只更新
 * 徽章与图标内容。搜索态同高显示「共 N 个」、无轨。迷你图标点按
 * 打开应用，徽章点按跳到该组。
 * 动效重设计（Bob 2027-01-02）：入轨滚动连续、落槽弹簧邻居
 * 让位、出轨缩放淡出；focus 时整轨上移 6dp＋弱化，与底部
 * 收起同一 focus 插值；齿轮同弹簧与左侧星镜像对称。
 */
@Composable
internal fun AppCenterStickyTrailRow(
    trail: AppCenterStickyTrailState,
    searching: Boolean,
    searchCount: Int,
    reduceMotion: Boolean,
    // rail scrub 聚焦项（聚焦窗，Bob 2026-12-24）：轨内对应徽章
    // 同步金色强调，松手 null 恢复；只动徽章配色，不动轨布局。
    railFocusItem: RailItem? = null,
    // focus 状态量：整轨上移 6dp＋chrome 弱化，同一插值。
    focusState: State<Float>? = null,
    // 分类方式时轨迹淡出让步（Bob 2027-01-02 v3）：签排是
    // 操作面保留，轨迹弱化且不响应跳转，齿轮仍可点。
    dimmed: Boolean = false,
    onLaunchApp: (AppInfo) -> Unit,
    onJumpToSection: (AppCenterStickySection) -> Unit,
    // 设置齿轮（Bob 2026-12-26）：放原总览位靠右固定，随列表
    // 滚动被推走不吸顶（位移由调用点按滚动算，见
    // settingsGearPushOffsetPx）；同轨弹簧收尾，轨行裁掉推走部分。
    settingsGearOffsetPx: Int = 0,
    onOpenSettings: () -> Unit = {},
    // 横屏双手分工稿：轨首槽左轴 24dp、齿轮右缘让 rail 后贴内容
    // 右缘；竖屏默认 52/56 不变。
    startDp: Int = AppCenterStickyTrailStartDp,
    endDp: Int = AppCenterRowEndDp,
) {
    // 信封（未读组徽章）是流中普通一员：未读组滚过才入轨，
    // 被新元素逐格挤右、挤出窗口丢弃，回退时随流回来
    // （Bob 2026-12-27：信封固定在那怎么不一起往前推）。
    val passed = trail.passedEntries
    val density = LocalDensity.current
    // 入轨显示进度：滚动中逐帧直跟原始进度（跟手、倒滚跟随）；
    // 停滚原始进度归 0，这里同弹簧（ζ=0.9、k=420）收回，
    // 入轨图标淡出下沉、邻居让位收回，不留双影。减动态贴合。
    val entryDisplay = remember { Animatable(trail.entryProgress) }
    LaunchedEffect(trail.entryProgress, reduceMotion) {
        when {
            reduceMotion || trail.entryProgress > 0f ->
                entryDisplay.snapTo(trail.entryProgress)
            entryDisplay.value > 0f -> entryDisplay.animateTo(
                0f,
                spring(
                    dampingRatio = StickyTrailSpringDamping,
                    stiffness = StickyTrailSpringStiffness,
                )
            )
        }
    }
    val entryProgress = entryDisplay.value
    val dimAlpha by animateFloatAsState(
        targetValue = if (dimmed) 0.2f else 1f,
        animationSpec = tween(if (reduceMotion) 0 else 240),
        label = "trailDim"
    )
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(AppCenterStickyTrailHeightDp.dp)
            .padding(start = startDp.dp, end = endDp.dp)
            // 入轨图标从轨行下方升起，须画在列表之上且不被轨行
            // 裁掉；齿轮推走的裁剪单独包在齿轮盒里。
            .zIndex(1f)
            .graphicsLayer {
                val focus = focusState?.value ?: 0f
                translationY = with(density) {
                    (-RailWaveSpec.TRAIL_FOCUS_LIFT_DP * focus).dp.toPx()
                }
                alpha = railChromeAlphaForFocus(focus) * dimAlpha
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // 容量按实测行宽铺满（横屏更宽，见 stickyTrailCapacityForWidthDp）；
        // maxWidth 已扣 start/end padding，公式里不再重复扣。
        val trailCapacity = stickyTrailCapacityForWidthDp(
            maxWidth.value.toInt() + startDp + endDp, startDp, endDp
        )
        // 设置齿轮靠右固定在原总览位，随滚动上移被裁走；位移
        // 走与轨槽同一弹簧（ζ=0.9、k=420）收尾，与左侧星保留
        // 首槽镜像对称，减动态贴合。
        val gearTargetPx = settingsGearOffsetPx
            .coerceIn(0, with(density) {
                (AppCenterStickyTrailHeightDp * 2).dp.toPx().toInt()
            })
            .toFloat()
        val gearOffsetPx by animateFloatAsState(
            targetValue = gearTargetPx,
            animationSpec = if (reduceMotion) tween(0) else spring(
                dampingRatio = StickyTrailSpringDamping,
                stiffness = StickyTrailSpringStiffness,
            ),
            label = "settingsGearSpring"
        )
        if (gearOffsetPx < AppCenterStickyTrailHeightDp * 4) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(width = 44.dp, height = AppCenterStickyTrailHeightDp.dp)
                    .clipToBounds()
            ) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .offset { IntOffset(0, -gearOffsetPx.roundToInt()) }
                        .size(
                            width = 44.dp,
                            height = AppCenterStickyTrailHeightDp.dp
                        )
                        .testTag("appcenter_settings")
                ) {
                    Icon(
                        Icons.Filled.Settings,
                        contentDescription = "设置",
                        tint = AILauncherColors.current.Hint.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        // 搜索态轨行显示计数（刊头撤除后计数回轨行，保高不跳）。
        if (searching) {
            Text(
                text = appCenterCountText(searchCount),
                fontSize = AILauncherType.Caption.fontSize,
                color = AILauncherColors.current.Hint,
                maxLines = 1
            )
            return@BoxWithConstraints
        }
        // 连续流渲染：可见窗口最近容量个（竖屏 9、横屏按宽铺满，
        // 最新最左），待收元素入轨连续升起落首槽、已入轨随
        // 入轨进度逐格让位，刚挤出的一个在容量外缩放淡出。
        // 信封在流中同样被挤推/丢弃/回退，不占固定槽。唯一例外
        // 是回退到顶的星保留首槽（Bob 2026-12-28，见
        // stickyTrailRetainsStarAtTop）：上滑照旧可被挤出，下滑
        // 回顶不消失，与右侧齿轮对称；保留时星已落槽不演入轨。
        val retainsStar = stickyTrailRetainsStarAtTop(passed.size, trail.nextEntry)
        val render = stickyTrailRenderSlots(passed.size, trail.nextEntry, trailCapacity)
        for ((index, position) in render) {
            val entry = if (index == passed.size) trail.nextEntry!! else passed[index]
            val app = entry.app
            val isNext = index == passed.size
            val entering = isNext && !retainsStar
            val exiting = position >= trailCapacity
            // 已入轨目标槽随入轨进度连续右移让位；待收落首槽；
            // 保留星定首槽；出轨停容量槽淡出。
            val targetPosition = when {
                entering -> 0f
                isNext -> 0f
                exiting -> position.toFloat()
                else -> position + entryProgress
            }
            key(entry.id) {
                StickyTrailSlot(
                    slotIndex = position.coerceAtLeast(0),
                    targetPosition = targetPosition,
                    visible = stickyTrailSlotVisible(position, trailCapacity) ||
                        retainsStar && isNext,
                    exiting = exiting,
                    entryProgress = if (entering) entryProgress else null,
                    reduceMotion = reduceMotion,
                    clickLabel = if (app != null) "打开${app.label}"
                        else "跳到${stickyBadgeLabel(entry.section)}",
                    onClick = {
                        if (!dimmed) {
                            if (app != null) onLaunchApp(app)
                            else onJumpToSection(entry.section)
                        }
                    }
                ) {
                    StickyTrailEntryContent(
                        entry,
                        emphasized = stickyBadgeMatchesRailFocus(entry, railFocusItem),
                        reduceMotion = reduceMotion
                    )
                }
            }
        }
    }
}

/** 轨徽章是否对应 rail scrub 聚焦项（聚焦窗同步强调，纯函数单测锁）。 */
internal fun stickyBadgeMatchesRailFocus(
    entry: AppCenterStickyTrailEntry,
    focus: RailItem?,
): Boolean {
    if (entry.app != null || focus == null) return false
    return when (focus) {
        is RailItem.Letter -> entry.section.badge == AppCenterStickyBadge.Letter &&
            entry.section.letter == focus.char
        RailItem.Star -> entry.section.badge == AppCenterStickyBadge.Dock
        RailItem.Unread -> entry.section.badge == AppCenterStickyBadge.Unread
        RailItem.Fold -> entry.section.badge == AppCenterStickyBadge.Fold
        RailItem.Eye -> entry.section.badge == AppCenterStickyBadge.Hidden
        RailItem.House -> false
    }
}

/** 徽章无障碍名：字母组读字母，其余读组名。 */
internal fun stickyBadgeLabel(section: AppCenterStickySection): String =
    when (section.badge) {
        AppCenterStickyBadge.Letter -> "${section.letter} 组"
        AppCenterStickyBadge.Dock -> "常用应用"
        AppCenterStickyBadge.Unread -> "未读"
        AppCenterStickyBadge.Fold -> "不常用"
        AppCenterStickyBadge.Hidden -> "隐藏应用"
    }

/** 轨元素内容：徽章方块（浅金底深金字/图标）或应用迷你图标，
 * 同规格 22dp 圆角 6；样式固定，换内容不换样式。 */
@Composable
private fun StickyTrailEntryContent(
    entry: AppCenterStickyTrailEntry,
    emphasized: Boolean = false,
    reduceMotion: Boolean = false,
) {
    val app = entry.app
    if (app != null) {
        AppIconImage(
            drawable = app.icon,
            contentDescription = null,
            modifier = Modifier
                .size(AppCenterStickyTrailIconDp.dp)
                .clip(RoundedCornerShape(6.dp))
        )
        return
    }
    val section = entry.section
    // 聚焦强调：实心金底＋白字/图标，与 rail 气泡同步；180ms 渐变，
    // 减动态贴合。非强调沿浅金底深金字原样。
    val badgeBg by androidx.compose.animation.animateColorAsState(
        targetValue = if (emphasized) AILauncherColors.current.Accent
        else AILauncherColors.current.AccentSoft,
        animationSpec = androidx.compose.animation.core.tween(
            if (reduceMotion) 0 else 180
        ),
        label = "stickyBadgeBg"
    )
    val badgeFg by androidx.compose.animation.animateColorAsState(
        targetValue = if (emphasized) androidx.compose.ui.graphics.Color.White
        else AILauncherColors.current.Accent,
        animationSpec = androidx.compose.animation.core.tween(
            if (reduceMotion) 0 else 180
        ),
        label = "stickyBadgeFg"
    )
    Box(
        modifier = Modifier
            .size(AppCenterStickyTrailIconDp.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(badgeBg)
            .border(
                width = 1.dp,
                color = AILauncherColors.current.Accent.copy(
                    alpha = if (emphasized) 1f else 0.35f
                ),
                shape = RoundedCornerShape(6.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        val badgeIcon = when (section.badge) {
            AppCenterStickyBadge.Dock -> Icons.Filled.Star
            AppCenterStickyBadge.Unread -> Icons.Filled.MailOutline
            AppCenterStickyBadge.Fold -> Icons.Filled.Layers
            AppCenterStickyBadge.Hidden -> Icons.Filled.VisibilityOff
            AppCenterStickyBadge.Letter -> null
        }
        if (badgeIcon != null) {
            Icon(
                imageVector = badgeIcon,
                contentDescription = null,
                tint = badgeFg,
                modifier = Modifier.size(14.dp).semantics { invisibleToUser() }
            )
        } else {
            Text(
                text = section.letter?.toString() ?: "",
                fontFamily = FontFamily.Serif,
                fontSize = AILauncherType.Caption.fontSize,
                lineHeight = AILauncherType.Caption.lineHeight,
                fontWeight = FontWeight.SemiBold,
                color = badgeFg,
                maxLines = 1
            )
        }
    }
}

/**
 * 各列表段共用的行动作参数（第 3–8 条列表段共用）。
 * popupApp / expandedActionsPkg / revealedHidePkg 是调用点的可变状态：
 * 值直接读，写走 setter lambda。
 */
data class AppCenterRowActions(
    val popupApp: AppInfo?,
    val onPopupAppChange: (AppInfo?) -> Unit,
    val expandedActionsPkg: String?,
    val onExpandedActionsChange: (String?) -> Unit,
    val revealedHidePkg: String?,
    val onRevealedHideChange: (String?) -> Unit,
    val hapticView: View,
    val context: Context,
    val onLaunchApp: (AppInfo) -> Boolean,
    // 未读行点按的“打开”（Bob 2026-11-08 23:49）：优先发通知自己的
    // contentIntent 直达会话/消息，没有或失败时退回普通打开应用
    // （调用点 AppCenter.kt 的 openUnreadApp）。只未读行用，其余行仍走
    // onLaunchApp。
    val onOpenUnreadApp: (AppInfo) -> Boolean,
    // 未读行点按的“取消”那一半（Bob 2026-11-09 12:20 ②）：先打开、确认应用
    // 真的到了前台再取消（调用点 AppCenter.kt 的 scheduleUnreadCancelAfterOpen）。
    // 只未读行点按用；左滑清理仍走 onClearUnreadNotifications 立即取消。
    val onUnreadRowOpened: (AppInfo) -> Unit,
    val onHideApp: (AppInfo) -> Unit,
    // 文案审计第 2 批：首进 peek 图标的行（按展示顺序前 3 个包名）；用过一次
    // 行动作后调用方传空集，图标撤下。默认空集——不传即无 peek。
    val peekPkgs: Set<String> = emptySet(),
    // A 杂志排版入场级联开关（打开后约 750ms 内真，之后假；减动态恒假）
    val entranceEnabled: Boolean = false,
    // 未读新到高亮包名（调用点算差集，约 1.2s 后清；行内暖金底衰减）
    val unreadHighlightPkgs: Set<String> = emptySet(),
    // 未读预览横向滚动目标包（Bob 2026-12-23 选 B）：调用点按
    // marqueeTargetPkg 选最上面一条溢出的，null 即不滚
    val previewMarqueePkg: String? = null,
    val onPreviewOverflowChange: (String, Boolean) -> Unit = { _, _ -> },
)

/**
 * 文案审计第 2 批：首进 peek 图标的行——按展示顺序（程序坞 → 未读 → A-Z）
 * 取前 3 个包名；用过一次行动作后调用方传空集，图标撤下。
 */
internal fun firstPeekPkgs(
    dockPkgs: List<String>,
    unreadPkgs: List<String>,
    azPkgs: List<String>
): Set<String> = (dockPkgs + unreadPkgs + azPkgs).distinct().take(3).toSet()

/**
 * F 意图胶囊沉底（Bob 2026-12-24 选 F＋深化图定版）：顶部只剩图标轨（刊头时间日期与状态栏重复，Bob 2026-12-24 撤），搜索胶囊沉底变
 * 意图入口；胶囊上方最多三签，复用智能卡流（DayOverview 结论卡
 * 与各卡下一步动作同源，不另造判断），无数据整行不出现、过期即
 * 消失。灯泡归程序坞不搬，齿轮随胶囊沉底 morph 不变。
 */

/**
 * 意图小签选取（纯函数）：智能卡流原序取最多三张可直达的——
 * 未到出现窗/已过截止点的不出（过期消失与卡片同口径）；引导卡
 * （连接要宿主披露）、建提醒（要授权宿主执行）点签直达不了，
 * 不出签免死点；其余走 SmartCardActions.performAction 直达。
 */
/** 意图签模型：只有高置信下一步（Bob 2026-12-26）。 */
internal sealed interface IntentChip {
    val label: String
    data class Card(val card: SmartCard) : IntentChip {
        override val label: String get() = intentChipLabel(card)
    }
    /** 临近出发导航：地点来自日历事件 location，动作 geo 直达地图。 */
    data class Navigate(val location: String) : IntentChip {
        override val label: String
            get() = "导航去" + location.trim().take(12)
    }
}

/**
 * 高置信意图签清单（Bob 2026-12-26 原则：精准建议才向左展开，
 * 宁缺毋滥、不制造智能；未读永不出签）。触发与直达：
 * 1. 会议马上开始且有链接 → 加入会议（日历卡出现窗内）；
 * 2. 日程 60 分钟内开始且有明确地点 → 导航去地点（geo 直达）；
 * 3. 账单到期 → 去还款（账单卡出现窗内）；
 * 4. 预约且已授权可直接建 → 帮我建提醒；
 * 5. 未接来电 2 小时内 → 回拨（号码明确）；
 * 6. 快递已到/待取件、航班值机登机、车票检票通知 → 查看
 *    （通知自带跳转直达，无跳转不出）。
 * 其余（未读、看日程、打开看看、引导、普通通知）一律不出。
 * 优先级按紧迫：加入会议 > 出发导航 > 还款 > 建提醒 > 回拨 > 查看。
 */
internal fun highConfidenceIntentChip(
    cards: List<SmartCard>,
    nowMs: Long,
    reminderReady: Boolean = false,
    events: List<CalEvent> = emptyList(),
): IntentChip? {
    val live = cards.filter {
        it.appearFromMs <= nowMs && nowMs < it.deadlineMs &&
            !it.hideActionButton
    }
    live.firstOrNull {
        it.kind == SmartCardKind.CALENDAR &&
            (it.action as? SmartCardAction.CalendarEvent)
                ?.meetingUrl != null
    }?.let { return IntentChip.Card(it) }
    events.filter {
        !it.allDay && it.location.isNotBlank() &&
            it.end > nowMs && it.begin - nowMs in -30 * 60_000L..60 * 60_000L
    }.minByOrNull { it.begin }?.let {
        return IntentChip.Navigate(it.location)
    }
    live.firstOrNull {
        it.kind == SmartCardKind.BILL && it.actionLabel.contains("还款")
    }?.let { return IntentChip.Card(it) }
    if (reminderReady) live.firstOrNull {
        it.kind == SmartCardKind.APPOINTMENT &&
            it.action is SmartCardAction.CreateReminder
    }?.let { return IntentChip.Card(it) }
    live.firstOrNull {
        it.kind == SmartCardKind.MISSED_CALL &&
            nowMs - it.appearFromMs <= 2 * 60 * 60_000L
    }?.let { return IntentChip.Card(it) }
    live.firstOrNull {
        it.kind == SmartCardKind.NOTIFICATION &&
            (it.action as? SmartCardAction.OpenNotification)
                ?.pendingIntent != null &&
            listOf("取件", "已到达", "待取", "驿站", "值机", "登机", "检票")
                .any { kw -> it.fact.contains(kw) }
    }?.let { return IntentChip.Card(it) }
    return null
}

/** 未读限行（改版）：默认三行，余下折叠一行可展开。 */
internal const val UnreadVisibleRowLimit = 3

internal fun unreadVisibleCount(total: Int, expanded: Boolean): Int =
    if (expanded) total else minOf(total, UnreadVisibleRowLimit)

internal fun unreadFoldText(total: Int, expanded: Boolean): String? = when {
    total <= UnreadVisibleRowLimit -> null
    expanded -> "收起未读 ›"
    else -> "还有 ${total - UnreadVisibleRowLimit} 个应用有未读 ›"
}

/**
 * 未读预览完整短句（改版）：取首句（句号/问号/叹号/换行截断），
 * 不从半句开始露、也不拖长尾；无句读的短预览原样，超长无句读
 * 仍交横向滚动看全。
 */
internal fun unreadPreviewShortSentence(preview: String): String {
    val text = preview.trim().replace(Regex("[ \\t]+"), " ")
    if (text.isEmpty()) return text
    val end = text.indexOfFirst { it in "。！？!?\n" }
    return if (end >= 0) text.substring(0, if (text[end] == '\n') end else end + 1) else text
}

/** 底部渐隐带高（dp，审计全修 176→104）：只在签排上沿一小段消隐，行不被洗成半透明禁用态。 */
internal const val IntentBottomFadeHeightDp = 104

/** 底部渐隐带 alpha 曲线（纯函数）：顶全透→底全实，单调递增。 */
internal fun intentBottomFadeAlphas(): List<Float> = listOf(0f, 0.18f, 0.55f, 1f)

/** 小签视觉高（dp，Bob 2026-12-24 居中版图）：36 高与轨/胶囊协调，触控外扩 48。 */
internal const val IntentChipHeightDp = 36
internal const val IntentChipTouchHeightDp = 48

/** 底部栏收起钮尺寸/右缘 rail 预留（dp）。 */
internal const val IntentBarCollapsedSizeDp = 48
internal const val IntentBarRailReserveDp = 64

/**
 * 底部栏随滚动收起判定（纯函数）：上滑累计超 48dp 收起成齿轮位
 * 搜索钮，下滑累计超 48dp/回顶展开；反向先抵消，停留不弹回。
 * deltaPx>0 为内容上移。复用灯泡页底栏同口径判定。
 */
internal fun intentBarCollapsedAfterScroll(
    currentCollapsed: Boolean,
    accumulatedDeltaPx: Float,
    deltaPx: Float,
    atTop: Boolean,
    thresholdPx: Float
): Pair<Boolean, Float> = bulbBottomBarHiddenAfterScroll(
    currentCollapsed, accumulatedDeltaPx, deltaPx,
    scrollValuePx = if (atTop) 0 else 1, thresholdPx = thresholdPx
)

/**
 * 托盘单向收起锁（Bob 2026-12-26 追加）：上滑累计超阈值即锁
 * 收起（总览同隐、托盘收成齿轮位搜索钮让空间），本次进入内
 * 下滑/回顶都不恢复，下次重新进入才恢复（状态不持久化）。
 * 反向先抵消累计，锁上后恒真。deltaPx>0 为内容上移。
 */
internal fun intentTrayLatchedAfterScroll(
    latched: Boolean,
    accumulatedDeltaPx: Float,
    deltaPx: Float,
    thresholdPx: Float
): Pair<Boolean, Float> {
    if (latched) return true to 0f
    val accum = (accumulatedDeltaPx + deltaPx).coerceAtLeast(0f)
    return if (accum >= thresholdPx) true to 0f else false to accum
}

/**
 * 展开胶囊宽（纯函数）：整体以屏幕中线居中，最大宽扣两侧 rail
 * 预留（右端停在字母列之前不压字母，左缘相应内收视觉仍居中）；
 * 横屏再限 560。窄屏不小于收起钮尺寸。
 */
internal fun intentBarExpandedWidthDp(containerDp: Int, isLandscape: Boolean): Int {
    val byRail = containerDp - IntentBarRailReserveDp * 2
    val capped = if (isLandscape) minOf(560, byRail) else byRail
    return maxOf(IntentBarCollapsedSizeDp, capped)
}

/** 胶囊尾钮动作：收起态展开搜索；展开有字清空；展开无字退出输入。 */
internal enum class AppCenterTailAction { ExpandSearch, ClearQuery, ExitSearch }

/**
 * 尾钮判定（纯函数，横竖屏共用）：设置入口在顶部原总览位
 * （Bob 2026-12-26），尾钮只管搜索——有字 X 清空（留在输入态），
 * 无字 X 退焦收回图标。
 */
internal fun appCenterTailAction(collapsed: Boolean, query: String): AppCenterTailAction =
    when {
        collapsed -> AppCenterTailAction.ExpandSearch
        query.isNotEmpty() -> AppCenterTailAction.ClearQuery
        else -> AppCenterTailAction.ExitSearch
    }

/**
 * 顶部设置齿轮被滚动推走的位移（纯函数，px）：以入场锚点为
 * 基准——锚点之前（上滑到收藏区）齿轮全露，锚点行内随滚动
 * 上移，滚过锚点行即完全推走不吸顶；滚回锚点恢复。
 */
internal fun settingsGearPushOffsetPx(
    firstVisibleIndex: Int,
    firstVisibleOffsetPx: Int,
    baselineIndex: Int,
): Int = when {
    firstVisibleIndex < baselineIndex -> 0
    firstVisibleIndex == baselineIndex -> firstVisibleOffsetPx
    else -> Int.MAX_VALUE / 2
}

/** 小签文案（纯函数）：目标应用名＋下一步动作，同词不重复拼。 */
internal fun intentChipLabel(card: SmartCard): String {
    val target = card.targetApp?.label?.trim().orEmpty()
    val action = card.actionLabel.trim()
    return if (target.isEmpty() || action.contains(target)) action
    else "$target · $action"
}

/** 底部意图栏占高（纯函数）：胶囊约 52＋边距，有签再加签行；列表底部留白据此防末行被盖。 */
internal fun appCenterBottomBarPaddingDp(
    chipCount: Int, chipsVisible: Boolean, collapsed: Boolean = false
): Int = if (!collapsed && chipsVisible && chipCount > 0) 128 else 84

/**
 * 键盘顶栏内框边距（纯函数，dp）：按屏宽比例近似键位内缩——
 * 系统不给应用读键盘键位/颜色，无法与 Q/P 键真同轴，只能按
 * 常见键盘内缩比例（约屏宽 2.5%）近似，夹在 8–24 之间；
 * 横屏屏宽大边距随之放大。顶栏总高约 58（内框 44＋上下各 7）。
 */
internal fun keyboardTopBarInnerMarginDp(containerDp: Int): Int =
    (containerDp * 0.025f).toInt().coerceIn(8, 24)

internal const val KeyboardTopBarHeightDp = 58

/**
 * 横屏签排宽（纯函数，Bob 2026-12-28 选 A 底部留带）：签排用满
 * 到搜索钮——扣左轴 24、右 rail 预留 56、搜索钮 48 与间距 8，
 * 9 个签全露不用滑；列表底部留签带高（见 ColumnSection 的
 * spacer），末行永不被签挡。上滑照常隐藏签排。
 */
internal fun landscapeVerbChipsWidthDp(containerDp: Int): Int =
    (containerDp - 24 - AppCenterRowEndDp - IntentBarCollapsedSizeDp - 8)
        .coerceAtLeast(180)

/**
 * 横屏输入列宽（纯函数，双手分工稿）：搜索钮/输入框/取消/键盘
 * 全在右手一列同轴，框宽封顶 408（稿面值），窄屏按 45% 收，
 * 不占满、不与左结果区相撞。
 */
internal fun landscapeSearchInputWidthDp(containerDp: Int): Int =
    minOf(408, (containerDp * 0.45f).toInt()).coerceAtLeast(260)

/**
 * 底部搜索（Bob 2026-12-26）：永远收成齿轮位搜索图标，无托盘、
 * 无小签、无常驻胶囊；点图标展开为键盘顶栏（输入态 B：整幅
 * 同材质贴 IME 上沿随升降、内框边距近似键位内缩、无字无 X
 * 有字弱化小 X），收键盘/失焦且无字收回图标。横屏同口径。
 */
@Composable
internal fun AppCenterIntentBottomBar(
    chip: IntentChip? = null,
    onChipClick: (IntentChip) -> Unit = {},
    // C 方签融合：动词方签排与搜索同排（签横滑、搜索固定右下）；
    // 筛选/有查询时搜索变 × 清空回初始；上滑签收起只留右钮。
    verbPresent: List<AppVerb> = emptyList(),
    selectedVerb: AppVerb? = null,
    onSelectVerb: (AppVerb?) -> Unit = {},
    aiPresent: Boolean = false,
    aiSelected: Boolean = false,
    onSelectAi: () -> Unit = {},
    verbChipsVisible: Boolean = true,
    onClearFilterAndQuery: () -> Unit = {},
    onCancelSearch: () -> Unit = {},
    collapsed: Boolean,
    snapCollapse: Boolean,
    reduceMotion: Boolean,
    isLandscape: Boolean,
    onExpandSearch: () -> Unit,
    queryField: TextFieldValue,
    onQueryFieldChange: (TextFieldValue) -> Unit,
    onCapsuleSubmit: () -> Unit,
    intentFocused: Boolean,
    onIntentFocusedChange: (Boolean) -> Unit,
    onIntentBoundsChange: (Rect) -> Unit,
    onMorphButtonBoundsChange: (Rect) -> Unit,
    focusManager: FocusManager,
    onOpenSettings: () -> Unit,
    // 点选收起底部（Bob 2027-01-02）：同一 focus 状态量驱动
    // 方签/搜索下沉收起，绘制期读不重组；null 时不收起。
    railFocusState: State<Float>? = null,
    // 本次进入周期形态（Bob 2027-01-02 v3）：Shown 铺开/分类
    // 签排常驻，SearchOnly 只剩搜索按钮，Expanded 方签贴输入，
    // SearchTyping 打字方签沉下。
    chipsMode: ChipsBarMode = ChipsBarMode.Shown,
    chipsGuideDone: Boolean = false,
    onChipsGuideUsed: () -> Unit = {},
    chipsGuideEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val query = queryField.text
    val bottomDensity = LocalDensity.current
    // 收起过半即不可点（隐形占位不拦列表/rail 触摸）；只在
    // 跨阈值时重组，不逐帧。
    val chipsEnabled by remember(railFocusState) {
        derivedStateOf { (railFocusState?.value ?: 0f) < 0.2f }
    }
    val searchEnabled by remember(railFocusState) {
        derivedStateOf { (railFocusState?.value ?: 0f) < 0.6f }
    }
    val progress by animateFloatAsState(
        targetValue = if (collapsed) 1f else 0f,
        animationSpec = tween(
            if (snapCollapse || reduceMotion) 0 else 240,
            easing = FastOutSlowInEasing
        ),
        label = "intentBarCollapse"
    )
    var wantFocus by remember { mutableStateOf(false) }
    LaunchedEffect(wantFocus) {
        if (wantFocus) {
            kotlinx.coroutines.delay(80)
            wantFocus = false
        }
    }
    val expandAndFocus = {
        onExpandSearch()
        wantFocus = true
    }
    // 点搜索方签向左展开 240ms（与搜索栏展开同一时长曲线）
    val chipsExpandProgress by animateFloatAsState(
        targetValue = if (chipsMode == ChipsBarMode.Expanded) 1f else 0f,
        animationSpec = tween(
            if (reduceMotion) 0 else 240,
            easing = FastOutSlowInEasing
        ),
        label = "chipsExpand"
    )
    // 签排锁存收起：选了滚动/字母后签下沉淡出并保持收起，
    // 停滚松手不浮回；动画走完卸载不拦触摸。focus 下沉与
    // 锁存下沉取大者，同一形态不跳。
    val chipsShownProgress by animateFloatAsState(
        targetValue = if (chipsMode == ChipsBarMode.Shown) 1f else 0f,
        animationSpec = tween(
            if (reduceMotion) 0 else 240,
            easing = FastOutSlowInEasing
        ),
        label = "chipsShown"
    )
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val containerWidthDp = maxWidth.value.toInt()
        // 展开态方签排（点搜索展开）：从搜索按钮向左展开，
        // 竖屏贴键盘顶栏上沿、横屏回底部签带，同一排同一引导口径。
        @Composable
        fun ExpandedChipsRow(rowModifier: Modifier) {
            if (verbPresent.isEmpty() && !aiPresent) return
            Box(
                modifier = rowModifier
                    // 打字方签沉下：高度随进度收起只留输入，
                    // 清空高度回来方签再现。
                    .height((VerbChipTouchDp * chipsExpandProgress).dp)
                    .clipToBounds()
                    .graphicsLayer {
                        translationX = (1f - chipsExpandProgress) *
                            48.dp.toPx()
                        translationY = (1f - chipsExpandProgress) *
                            RailWaveSpec.BOTTOM_COLLAPSE_SINK_DP.dp.toPx()
                        alpha = chipsExpandProgress *
                            railChromeAlphaForFocus(
                                railFocusState?.value ?: 0f
                            )
                    }
                    .then(
                        if (chipsMode == ChipsBarMode.Expanded)
                            Modifier.testTag("appcenter_bottom_chips")
                        else Modifier
                    )
            ) {
                AppCenterVerbChipsRow(
                    presentVerbs = verbPresent,
                    selected = selectedVerb,
                    onSelect = onSelectVerb,
                    aiPresent = aiPresent,
                    aiSelected = aiSelected,
                    onSelectAi = onSelectAi,
                    reduceMotion = reduceMotion,
                    enabled = chipsEnabled &&
                        chipsMode == ChipsBarMode.Expanded,
                    guideDone = chipsGuideDone,
                    onGuideUsed = onChipsGuideUsed,
                    guideEnabled = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        // 铺开/分类常驻签排：锁存收起动画中仍挂载下沉，
        // 收完卸载；testTag 只在 Shown 时有，冒烟可区分。
        @Composable
        fun ShownChipsBox(boxModifier: Modifier) {
            if (verbPresent.isEmpty() && !aiPresent) return
            if (chipsMode != ChipsBarMode.Shown &&
                chipsShownProgress <= 0.01f
            ) return
            Box(
                modifier = boxModifier
                    .graphicsLayer {
                        val c = bottomChipsCollapse(
                            railFocusState?.value ?: 0f
                        )
                        val latchSink = (1f - chipsShownProgress) *
                            RailWaveSpec.BOTTOM_COLLAPSE_SINK_DP
                        translationY = with(bottomDensity) {
                            maxOf(c.sinkDp, latchSink).dp.toPx()
                        }
                        alpha = minOf(c.alpha, chipsShownProgress)
                    }
                    .then(
                        if (chipsMode == ChipsBarMode.Shown)
                            Modifier.testTag("appcenter_bottom_chips")
                        else Modifier
                    )
            ) {
                AppCenterVerbChipsRow(
                    presentVerbs = verbPresent,
                    selected = selectedVerb,
                    onSelect = onSelectVerb,
                    aiPresent = aiPresent,
                    aiSelected = aiSelected,
                    onSelectAi = onSelectAi,
                    reduceMotion = reduceMotion,
                    enabled = chipsEnabled &&
                        chipsMode == ChipsBarMode.Shown,
                    guideDone = chipsGuideDone,
                    onGuideUsed = onChipsGuideUsed,
                    guideEnabled = chipsGuideEnabled,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        val expandedWidth = intentBarExpandedWidthDp(
            containerWidthDp, isLandscape
        ).dp
        if (!collapsed) {
            if (isLandscape) {
                // 横屏搜索态（Bob 2026-12-28）：浮动键盘不报 inset，
                // 兜底抬升真机仍被挡——输入框固定右上，键盘停哪
                // 都不挡；取消贴框内右、有字弱 ✕ 与取消并存。
                // 结果在左 5 列不被压。宿主已把整栏挂到顶部。
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = AppCenterRowEndDp.dp, top = 8.dp)
                        .width(landscapeSearchInputWidthDp(containerWidthDp).dp)
                        .graphicsLayer {
                            translationY = -progress * 24.dp.toPx()
                            // 横屏右上搜索只淡不沉（同 focus 弱化）
                            alpha = (1f - progress) *
                                railChromeAlphaForFocus(
                                    railFocusState?.value ?: 0f
                                )
                        }
                ) {
                    IntentCapsuleField(
                        value = queryField,
                        onValueChange = onQueryFieldChange,
                        onSubmit = onCapsuleSubmit,
                        showClearButton = false,
                        showSubmitButton = false,
                        keywordSubmitCallsOnSubmit = false,
                        showKeywords = false,
                        fusedBackground = true,
                        keyboardTopBar = true,
                        requestFocusOnMount = wantFocus,
                        onFocusChanged = { onIntentFocusedChange(it) },
                        modifier = Modifier.fillMaxWidth()
                            .shadow(4.dp, RoundedCornerShape(14.dp))
                            .onGloballyPositioned {
                                onIntentBoundsChange(it.boundsInRoot())
                            },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (query.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            onQueryFieldChange(TextFieldValue(""))
                                        },
                                        modifier = Modifier.size(40.dp)
                                            .focusProperties { canFocus = false }
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "清空",
                                            tint = AILauncherColors.current.Hint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .height(40.dp)
                                        .focusProperties { canFocus = false }
                                        .clickable { onCancelSearch() }
                                        .onGloballyPositioned {
                                            onMorphButtonBoundsChange(it.boundsInRoot())
                                        }
                                        .padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "取消",
                                        fontSize = AILauncherType.Body.fontSize,
                                        lineHeight = AILauncherType.Body.lineHeight,
                                        color = AILauncherColors.current.Hint,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    )
                }
                ExpandedChipsRow(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(
                            start = 24.dp,
                            end = AppCenterRowEndDp.dp,
                            bottom = 12.dp
                        )
                        .width(
                            landscapeVerbChipsWidthDp(containerWidthDp).dp
                        )
                )
                return@BoxWithConstraints
            }
            // 输入态 B 键盘顶栏：整幅同材质、无影，底边贴 IME 上沿
            // 零间隙（宿主 imePadding 且不加底距），随键盘一起升降；
            // 底色取键盘常见浅灰/深灰（读不到当前键盘颜色，深色键盘
            // 时融合感弱一截，对齐口径不变）。字母导航止于顶栏上方。
            val topBarColor = if (AILauncherColors.current.isDark)
                Color(0xFF262626) else Color(0xFFE8E8EB)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
            ) {
            ExpandedChipsRow(
                Modifier
                    .fillMaxWidth()
                    .padding(
                        start = AppCenterIconAxisDp.dp,
                        end = AppCenterRowEndDp.dp,
                        bottom = 4.dp
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        // 展开随 progress 升入：从键盘方向上滑 24dp＋淡入，
                        // 与键盘升起同向，不另闪。
                        translationY = progress * 24.dp.toPx()
                        alpha = (1f - progress) *
                            railChromeAlphaForFocus(
                                railFocusState?.value ?: 0f
                            )
                    }
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(topBarColor)
                    .padding(
                        horizontal = keyboardTopBarInnerMarginDp(
                            containerWidthDp
                        ).dp,
                        vertical = 7.dp
                    )
            ) {
                IntentCapsuleField(
                    value = queryField,
                    onValueChange = onQueryFieldChange,
                    onSubmit = onCapsuleSubmit,
                    showClearButton = false,
                    showSubmitButton = false,
                    keywordSubmitCallsOnSubmit = false,
                    showKeywords = false,
                    fusedBackground = true,
                    keyboardTopBar = true,
                    requestFocusOnMount = wantFocus,
                    onFocusChanged = { onIntentFocusedChange(it) },
                    modifier = Modifier.fillMaxWidth()
                        .onGloballyPositioned {
                            onIntentBoundsChange(it.boundsInRoot())
                        },
                    // 无字出「取消」字钮（Bob 2026-12-27 办法二兜底：
                    // 返回被输入法吃掉时不靠返回，一点回按钮态）；
                    // 有字弱化小 X 清空留在输入态，40dp 触控贴内框右端。
                    trailingContent = {
                        if (query.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .height(40.dp)
                                    .focusProperties { canFocus = false }
                                    .clickable { onCancelSearch() }
                                    .onGloballyPositioned {
                                        onMorphButtonBoundsChange(it.boundsInRoot())
                                    }
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "取消",
                                    fontSize = AILauncherType.Body.fontSize,
                                    lineHeight = AILauncherType.Body.lineHeight,
                                    color = AILauncherColors.current.Hint,
                                    maxLines = 1
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    onQueryFieldChange(TextFieldValue(""))
                                },
                                modifier = Modifier.size(40.dp)
                                    .focusProperties { canFocus = false }
                                    .onGloballyPositioned {
                                        onMorphButtonBoundsChange(it.boundsInRoot())
                                    }
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "清空",
                                    tint = AILauncherColors.current.Hint,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                )
            }
            } // Column（展开方签＋键盘顶栏）
            return@BoxWithConstraints
        }
        // 收起态（Bob 2027-01-02 v3）：铺开/分类方签与搜索
        // 同排常驻（分类选中高亮可换签）；选了滚动/字母方签
        // 锁存收起只剩搜索按钮，点搜索再展开。横屏双手分工：
        // 签带底部左拇指弧、搜索按钮右上常驻，收起签带沉下
        // 搜索不动位。首签左缘对齐图标列左轴，右钮让 rail。
        val showClear = searchButtonShowsClear(query)
        if (isLandscape) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, bottom = 12.dp)
            ) {
                if (chip != null) {
                    AppCenterIntentChipPill(
                        chip = chip,
                        railFocusState = railFocusState,
                        enabled = chipsEnabled,
                        onChipClick = onChipClick,
                    )
                }
                ShownChipsBox(
                    Modifier.width(
                        landscapeVerbChipsWidthDp(containerWidthDp).dp
                    )
                )
            }
            AppCenterSearchButton(
                showClear = showClear,
                enabled = searchEnabled,
                railFocusState = railFocusState,
                isLandscape = true,
                onClick = {
                    if (showClear) onClearFilterAndQuery()
                    else expandAndFocus()
                },
                onPositioned = onMorphButtonBoundsChange,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = AppCenterRowEndDp.dp, top = 8.dp)
            )
            return@BoxWithConstraints
        }
        Column(
            modifier = Modifier.fillMaxWidth()
                .padding(
                    start = AppCenterIconAxisDp.dp,
                    end = AppCenterRowEndDp.dp
                ),
            horizontalAlignment = Alignment.End
        ) {
            // 高置信意图签整排上方右对齐展开（右缘与搜索钮
            // 同轴），不抢签排位置；仅按钮态有高置信下一步时。
            if (chip != null) {
                AppCenterIntentChipPill(
                    chip = chip,
                    railFocusState = railFocusState,
                    enabled = chipsEnabled,
                    onChipClick = onChipClick,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth()
                    .height(IntentBarCollapsedSizeDp.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (verbChipsVisible &&
                    (verbPresent.isNotEmpty() || aiPresent) &&
                    (chipsMode == ChipsBarMode.Shown ||
                        chipsShownProgress > 0.01f)
                ) {
                    ShownChipsBox(Modifier.weight(1f))
                    Spacer(modifier = Modifier.width(8.dp))
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                AppCenterSearchButton(
                    showClear = showClear,
                    enabled = searchEnabled,
                    railFocusState = railFocusState,
                    isLandscape = false,
                    onClick = {
                        if (showClear) onClearFilterAndQuery()
                        else expandAndFocus()
                    },
                    onPositioned = onMorphButtonBoundsChange,
                )
            }
        }
    }
}

/** 高置信意图签（底部栏上方一颗，focus 时同签排下沉）。 */
@Composable
private fun AppCenterIntentChipPill(
    chip: IntentChip,
    railFocusState: State<Float>?,
    enabled: Boolean,
    onChipClick: (IntentChip) -> Unit,
) {
    val density = LocalDensity.current
    Box(
        modifier = Modifier
            .height(IntentChipTouchHeightDp.dp)
            .graphicsLayer {
                val c = bottomChipsCollapse(railFocusState?.value ?: 0f)
                translationY = with(density) { c.sinkDp.dp.toPx() }
                alpha = c.alpha
            }
            .clickable(enabled = enabled) { onChipClick(chip) }
            .padding(bottom = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .height(IntentChipHeightDp.dp)
                .shadow(2.dp, RoundedCornerShape(50))
                .clip(RoundedCornerShape(50))
                .background(AILauncherColors.current.AccentSoft)
                .border(
                    1.dp,
                    AILauncherColors.current.Accent.copy(alpha = 0.35f),
                    RoundedCornerShape(50)
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = chip.label,
                fontSize = 12.5.sp, // lint-ok 设计图 12.5sp 介于 Caption/Footnote 两档之间
                color = AILauncherColors.current.Accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 搜索按钮（竖屏右下/横屏右上同一颗）：有查询词变 × 清空，
 * 否则放大镜点开输入；分类筛选时签排常驻、选中高亮即留痕，
 * 按钮保持放大镜。focus 下沉/弱化走 bottomSearchCollapse。
 */
@Composable
private fun AppCenterSearchButton(
    showClear: Boolean,
    enabled: Boolean,
    railFocusState: State<Float>?,
    isLandscape: Boolean,
    onClick: () -> Unit,
    onPositioned: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    Box(
        modifier = modifier
            .size(IntentBarCollapsedSizeDp.dp)
            .graphicsLayer {
                val c = bottomSearchCollapse(
                    railFocusState?.value ?: 0f, isLandscape
                )
                translationY = with(density) { c.sinkDp.dp.toPx() }
                alpha = c.alpha
            }
            .testTag("appcenter_bottom_search")
            // 触控框先裁圆，按压涟漪贴钮形不再是方框。
            .clip(CircleShape)
            .semantics {
                contentDescription = if (showClear) "清空筛选" else "搜索"
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                enabled = enabled
            ) { onClick() }
            .onGloballyPositioned { onPositioned(it.boundsInRoot()) },
        contentAlignment = Alignment.Center
    ) {
        // 搜索视觉圆 40dp（触控仍 48），只比方签大一档不抢戏
        Box(
            modifier = Modifier
                .size(SearchButtonVisualDp.dp)
                .clip(CircleShape)
                .background(AILauncherColors.current.AccentSoft)
                .border(1.dp, AILauncherColors.current.Divider, CircleShape)
        )
        if (showClear) {
            Icon(
                Icons.Filled.Close,
                contentDescription = null,
                tint = AILauncherColors.current.Title.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
        } else {
            Icon(
                // 细描边放大镜降字重，不用 Filled 粗笔画抢焦点
                Icons.Outlined.Search,
                contentDescription = null,
                tint = AILauncherColors.current.Title.copy(alpha = 0.85f),
                // 放大镜光学居中：圆心偏左上，整图右下移 1.5dp
                modifier = Modifier.size(20.dp).offset(x = 1.5.dp, y = 1.5.dp)
            )
        }
    }
}

/**
 * LazyColumn 搜索结果分支（原 1390–1505 行）：空态 + 结果行 + 尾部间距。
 */
fun LazyListScope.AppCenterSearchResultsSection(
    results: List<AppInfo>,
    filterQuery: String,
    catalog: AppCatalog.Snapshot?,
    marketGuideTerm: String?,
    onMarketGuideClick: () -> Unit,
    showRetryPrompt: Boolean,
    retryLoading: Boolean,
    onRetryClick: () -> Unit,
    actions: AppCenterRowActions,
) {
    // 搜索态：只显示搜索结果（拼音/首字母/自然语言/模糊）
    if (results.isEmpty()) {
        item(key = "search-empty") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    // 应用中心升级：索引缺失与真无匹配区分文案
                    // 搜索同义词批（Bob 2026-11-05）：空态居中、一行——
                    // 去掉跟随应用行的 72/64dp 大缩进，改全宽居中、
                    // maxLines=1+省略号；文案略缩（“相关的”→“相关”）
                // 以求一行放得下。字号不变（Callout）。
                text = if (catalog == null) "应用列表还没加载好，稍后再试试吧"
                    else "没找到「${filterQuery.trim()}」相关的应用",
                fontSize = AILauncherType.Callout.fontSize,
                color = AILauncherColors.current.Hint,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 32.dp, start = 16.dp, end = 16.dp)
            )
                // 反馈闭环（Bob 2026-11-06）：0 结果且意图没被识别时，
                // 在空态文案下给“有应用能打开，重试”——点一下大模型
                // 再确认一次。文案就是 Bob 给的话，不用内部词。
                // 443：大模型已认出意图、但本机没装对应应用时，
                // 重试行不再出现（再点也是同一结论），改出应用市场
                // 指引行——点一下去应用市场搜相关应用、自己安装。
                // 文案审计第 2 批：目录还没加载好时，后半句改成可点的「重试」
                // 按钮——点按重调 AppCatalog.ensure（快照为空时恒重建，
                // 在途构建由 pendingKey 挡下，点按是无害空操作）。
                if (catalog == null) {
                    CatalogRetryRow(onClick = { AppCatalog.ensure(actions.context) })
                }
                val guideTerm = marketGuideTerm
                if (guideTerm != null) {
                    MarketGuideRow(
                        term = guideTerm,
                        onClick = onMarketGuideClick
                    )
                } else if (showRetryPrompt) {
                    FeedbackRetryRow(
                        loading = retryLoading,
                        onClick = onRetryClick
                    )
                }
            }
        }
    } else {
        // 关键字与分类同一套表达（Bob 2026-12-27）：标题行报
        // 「「微」· 2 个应用」，不刻意加「搜」字；底部说明一行。
        item(key = "search:title") {
            Text(
                text = keywordFilterTitle(filterQuery, results.size),
                fontSize = AILauncherType.BodyLarge.fontSize,
                lineHeight = AILauncherType.BodyLarge.lineHeight,
                fontWeight = FontWeight.SemiBold,
                color = AILauncherColors.current.Title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = AppCenterIconAxisDp.dp,
                        end = AppCenterRowEndDp.dp,
                        top = 8.dp, bottom = 8.dp
                    )
            )
        }
        items(results, key = { "s:${it.packageName}" }) { app ->
            // v0.68.53（Bob）：生长式——长按行直接在下方展开快捷卡，
            // 同一张圆角卡（20.dp），不重复图标标题，像从行里长出来
            val isPopupExpanded = actions.popupApp?.packageName == app.packageName
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = AppCenterRowStartDp.dp, end = AppCenterRowEndDp.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isPopupExpanded) AILauncherColors.current.Card
                        else Color.Transparent
                    )
                    // 应用中心升级：行展开去 animateContentSize，
                    // 只留 AnimatedVisibility（避免双动画叠加）
            ) {
                AppRow(
                    app = app,
                    onLaunch = { actions.onLaunchApp(app) },
                    compact = true,
                    onLongClick = {
                        actions.hapticView.confirmHaptic()
                        actions.onPopupAppChange(app)
                    },
                    showInfoIcon = isPopupExpanded,
                    onInfoClick = {
                        openAppDetailsPage(actions.context, app.packageName)
                        actions.onPopupAppChange(null)
                    },
                    onUninstallClick = { actions.onPopupAppChange(null) },
                    onHide = actions.onHideApp,
                    showActionPeek = actions.peekPkgs.contains(app.packageName),
                    actionsVisible = actions.expandedActionsPkg == app.packageName,
                    onActionsVisibleChange = { expanded ->
                        // v0.41.23：与 revealedHidePkg 互斥
                        if (expanded) {
                            actions.onExpandedActionsChange(app.packageName)
                            actions.onRevealedHideChange(null)
                        } else if (actions.expandedActionsPkg == app.packageName) {
                            actions.onExpandedActionsChange(null)
                        }
                    },
                    hideVisible = actions.revealedHidePkg == app.packageName,
                    onHideVisibleChange = { visible ->
                        if (visible) {
                            actions.onRevealedHideChange(app.packageName)
                            actions.onExpandedActionsChange(null)
                        } else if (actions.revealedHidePkg == app.packageName) {
                            actions.onRevealedHideChange(null)
                        }
                    }
                )
                AnimatedVisibility(
                    visible = isPopupExpanded,
                    enter = expandVertically(
                        animationSpec = tween(
                            durationMillis = com.bobot.ailauncher.ui.theme.MotionTokens.Medium,
                            easing = com.bobot.ailauncher.ui.theme.MotionTokens.Easing
                        )
                    ) + fadeIn(),
                    exit = shrinkVertically() +
                        fadeOut()
                ) {
                    AppShortcutInline(
                        app = app,
                        onDismiss = { actions.onPopupAppChange(null) }
                    )
                }
            }
        }
        item(key = "search:hint") {
            Text(
                text = "没找到？换个词试试",
                fontSize = AILauncherType.Footnote.fontSize,
                lineHeight = AILauncherType.Footnote.lineHeight,
                color = AILauncherColors.current.Hint,
                maxLines = 1,
                modifier = Modifier.padding(
                    start = AppCenterIconAxisDp.dp,
                    end = AppCenterRowEndDp.dp,
                    top = 16.dp
                )
            )
        }
    }
    item { Spacer(modifier = Modifier.height(16.dp)) }
}

/**
 * Dock 拖动排序步进（纯函数，单测锁死在 DockDragTest）：
 * 根据累计偏移算目标位；返回 (目标位, 回扣后偏移)，不够一行返回 null。
 * 行高由调用方传（生产是 64dp = 60dp 行 + 4dp 间距，2026-11-03 一屏
 * 8 个后定的数）。
 */
internal fun dockDragStep(
    curIdx: Int,
    offsetY: Float,
    rowH: Float,
    size: Int,
): Pair<Int, Float>? {
    val targetIdx = (curIdx + (offsetY / rowH).toInt()).coerceIn(0, size - 1)
    if (targetIdx == curIdx) return null
    return targetIdx to (offsetY - (targetIdx - curIdx) * rowH)
}

/**
 * Dock 段（原 1507–1664 行）。拖拽本地状态（dockOrder / draggingDockPkg /
 * dockDragOffsetY）及同步用 LaunchedEffect 留在 AppCenterContent（LazyListScope
 * 段函数不是 @Composable 语境，不能持有 remember/LaunchedEffect），这里只接参数。
 */
fun LazyListScope.AppCenterDockSection(
    dockApps: List<AppInfo>,
    dockOrder: SnapshotStateList<AppInfo>,
    draggingDockPkg: String?,
    onDraggingDockPkgChange: (String?) -> Unit,
    dockDragOffsetY: Float,
    onDockDragOffsetYChange: (Float) -> Unit,
    density: Density,
    actions: AppCenterRowActions,
    // A 分区托盘：拖动手柄只在编辑态出现（长按星标组头进/出），
    // 常驻太吵；行长按弹窗不变。
    dockEditMode: Boolean = false,
    onToggleDockEditMode: () -> Unit = {},
    // v3 聚焦：非选中组原位淡出（只改透明度，位置不动）
    groupAlpha: () -> Float = { 1f },
) {
    // v0.25.7：去掉"全部应用"标题（Bob）
    // v0.41.31（Bob）：Dock 分区——A 之前，像隐藏分区一样；
    // 为空时不显示；幽灵 ★ 头（与隐藏头眼图标样式一致）
    if (dockApps.isNotEmpty()) {
        // A 杂志排版：星标组标行（替代原组间 spacer，段占位不变）
        item(key = "gh:dock") {
            AppCenterGroupHeader(
                icon = Icons.Filled.Star,
                modifier = Modifier.appCenterEntrance(0, actions.entranceEnabled)
                    .railGroupAlpha(groupAlpha)
                    .testTag("appcenter_star_header"),
                onLongClick = onToggleDockEditMode
            )
        }
        itemsIndexed(dockOrder, key = { _, app -> "d:${app.packageName}" }) { index, app ->
            // v0.56.1（Bob）：手柄若因重组被重建、正在拖，保存顺序（防手势取消丢保存）
            // 463 拆分回归：onDispose 读的是段参数快照（建 effect 时的旧值，恒为
            // null），保存分支永远走不到；改用 rememberUpdatedState 读最新值。
            val latestDraggingDockPkg by rememberUpdatedState(draggingDockPkg)
            DisposableEffect(app.packageName) {
                onDispose {
                    if (latestDraggingDockPkg == app.packageName) {
                        UiPrefs.setDockPinned(actions.context, dockOrder.map { it.packageName })
                        onDraggingDockPkgChange(null)
                        onDockDragOffsetYChange(0f)
                    }
                }
            }
            // v0.41.34（Bob）：拖动中的行跟随手指，其他行自动让位
            val isDockDragging = draggingDockPkg == app.packageName
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .railGroupAlpha(groupAlpha)
                    .appCenterEntrance(index + 1, actions.entranceEnabled)
                    .zIndex(if (isDockDragging) 1f else 0f)
                    .offset { IntOffset(0, if (isDockDragging) dockDragOffsetY.roundToInt() else 0) }
            ) {
                // v0.68.53（Bob）：生长式
                val isPopupExpandedX = actions.popupApp?.packageName == app.packageName
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = AppCenterRowStartDp.dp, end = AppCenterRowEndDp.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (isPopupExpandedX) AILauncherColors.current.Card
                            else Color.Transparent
                        )
                ) {
                AppRow(
                    app = app,
                    onLaunch = { actions.onLaunchApp(app) },
                    compact = true,
                    onLongClick = {
                        actions.hapticView.confirmHaptic()
                        actions.onPopupAppChange(app)
                    },
                    showInfoIcon = isPopupExpandedX,
                    onInfoClick = {
                        openAppDetailsPage(actions.context, app.packageName)
                        actions.onPopupAppChange(null)
                    },
                    onUninstallClick = { actions.onPopupAppChange(null) },
                    onHide = actions.onHideApp,
                    showActionPeek = actions.peekPkgs.contains(app.packageName),
                    actionsVisible = actions.expandedActionsPkg == app.packageName,
                    onActionsVisibleChange = { expanded ->
                        if (expanded) {
                            actions.onExpandedActionsChange(app.packageName)
                            actions.onRevealedHideChange(null)
                        } else if (actions.expandedActionsPkg == app.packageName) {
                            actions.onExpandedActionsChange(null)
                        }
                    },
                    hideVisible = actions.revealedHidePkg == app.packageName,
                    onHideVisibleChange = { visible ->
                        if (visible) {
                            actions.onRevealedHideChange(app.packageName)
                            actions.onExpandedActionsChange(null)
                        } else if (actions.revealedHidePkg == app.packageName) {
                            actions.onRevealedHideChange(null)
                        }
                    }
                )
                AnimatedVisibility(
                    visible = isPopupExpandedX,
                    enter = expandVertically() +
                        fadeIn(),
                    exit = shrinkVertically() +
                        fadeOut()
                ) {
                    AppShortcutInline(
                        app = app,
                        onDismiss = { actions.onPopupAppChange(null) }
                    )
                }
                }
                // v0.41.34（Bob）：拖动手柄——简洁三横线，Hint 色 18dp，无背景；
                // 按住上下拖动排序，松手保存（不再去设置里调）
                // 2026-11-14（Bob 长按微信 bug）：手柄锚到行上（TopEnd + top
                // 21dp：紧凑行 60dp、手柄 18dp，(60-18)/2=21dp）——与幽灵 ★
                // 同一毛病：此前 CenterEnd 是整项 Box 的垂直中点，行下展开快
                // 捷面板后项变高，手柄就漂到面板旁。
                // 2026-11-15（三合一批）：弹窗展开时手柄藏起来——它和 ⓘ 落在
                // 同一个角上（Bob 10:52 视频 f_033 放大：手柄横线压住了 ⓘ；
                // 字母行没有手柄，只有收藏区撞上）。拖动排序只在收起态有
                // 意义，收起时手柄恢复；ⓘ 的位置不动。
                if (dockEditMode && !isPopupExpandedX) Icon(
                    imageVector = Icons.Filled.DragHandle,
                    contentDescription = "拖动排序",
                    tint = AILauncherColors.current.Hint,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 64.dp, top = 19.dp)
                        .size(18.dp)
                        .pointerInput(app.packageName) {
                            // 463 拆分回归：段函数接的是 dockDragOffsetY 快照
                            // （Float 参数），pointerInput 只在 key 变化时重建，
                            // onDrag 读到的永远是建块时的旧值（0f）——累计偏移
                            // 算不出，targetIdx 恒等于 curIdx，拖动永远换不了位
                            // （行只剩“最新一次位移”的抖动，松手弹回原位）。
                            // 拆分前这里直接读写委托属性（每次读都走 state.value，
                            // 天然最新）。累计偏移改由手势域内局部变量持有、并
                            // 镜像到状态（渲染用），恢复拆分前语义；步进算式抽成
                            // 纯函数 dockDragStep（单测锁死）。
                            var accOffsetY = 0f
                            detectDragGestures(
                                onDragStart = {
                                    accOffsetY = 0f
                                    onDraggingDockPkgChange(app.packageName)
                                    onDockDragOffsetYChange(0f)
                                    actions.hapticView.tickHaptic()
                                },
                                onDragEnd = {
                                    UiPrefs.setDockPinned(
                                        actions.context,
                                        dockOrder.map { it.packageName }
                                    )
                                    onDraggingDockPkgChange(null)
                                    onDockDragOffsetYChange(0f)
                                },
                                onDragCancel = {
                                    // v0.44.3：取消也保存当前顺序，不重置（拖到首位时手势易被取消）
                                    UiPrefs.setDockPinned(
                                        actions.context,
                                        dockOrder.map { it.packageName }
                                    )
                                    onDraggingDockPkgChange(null)
                                    onDockDragOffsetYChange(0f)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    accOffsetY += dragAmount.y
                                    onDockDragOffsetYChange(accOffsetY)
                                    // v0.55.2：步进 = 行 60dp + 4dp 间距 = 64dp
                                    // （Bob 2026-11-03：一屏 8 个；旧 56dp 是 52dp 行时代的数，已作废）
                                    val rowH = with(density) {
                                        (AppCenterRowHeightDp + 4).dp.toPx()
                                    }
                                    val curIdx = dockOrder.indexOfFirst {
                                        it.packageName == app.packageName
                                    }
                                    if (curIdx >= 0) {
                                        dockDragStep(curIdx, accOffsetY, rowH, dockOrder.size)?.let { (targetIdx, rebated) ->
                                            val item = dockOrder.removeAt(curIdx)
                                            dockOrder.add(targetIdx, item)
                                            accOffsetY = rebated
                                            onDockDragOffsetYChange(accOffsetY)
                                        }
                                    }
                                }
                            )
                        }
                )
            }
        }

    }

}

/**
 * 未读组段（原 1682–1780 行）。
 */
fun LazyListScope.AppCenterUnreadSection(
    unreadApps: List<AppInfo>,
    unreadPreviews: Map<String, String>,
    unreadDisplayNames: Map<String, String> = emptyMap(),
    activeNotifPkgs: Set<String>,
    onClearUnreadNotifications: (String) -> Unit,
    // 未读组右滑关通知（Bob 2026-11-14 09:55 亲定右滑）：跳应用信息页
    // （2026-11-15：通知设置页在中兴机上对微信白屏闪退，改走这页；开关
    // 就直接在那页上）；默认空操作（调用点传入，与
    // onClearUnreadNotifications 同款）。
    onDisableAppNotifications: (String) -> Unit = {},
    unreadVisible: Boolean,
    actions: AppCenterRowActions,
    entranceBase: Int = 0,
    // 改版限三行折叠：展开态由调用点持有（锚点占位随之算）。
    unreadExpanded: Boolean = false,
    onToggleUnreadExpanded: () -> Unit = {},
    groupAlpha: () -> Float = { 1f },
) {
    // 未读组（Bob 2026-11-07 晚）：A 组之前最优先；始终展开、不折叠；
    // 464 起组头已删（Bob 2026-11-08 18:37：“未读 · N 个”没那么重要，
    // 删除吧）——段内只有 N 行 + 组间呼吸，首行就是组的开头；
    // 行复用 AppRow（角标照常画、长按菜单与生长式展开都在），
    // 组内按未读数从大到小排；
    // N==0 时整组不出现，列表仍从 A 开始。搜索态不走这里（搜索
    // 结果分支在上），取消搜索后落点见 LaunchedEffect(searching)。
    if (unreadVisible) {
        // 改版：信封组头删（进顶部轨首槽），未读限三行、余下折叠。
        val visibleApps = unreadApps.take(
            unreadVisibleCount(unreadApps.size, unreadExpanded)
        )
        itemsIndexed(visibleApps, key = { _, app -> "u:${app.packageName}" }) { index, app ->
            Box(
                modifier = Modifier.fillMaxWidth().clipToBounds()
                    .railGroupAlpha(groupAlpha)
                    .appCenterEntrance(entranceBase + index + 1, actions.entranceEnabled)
            ) {
                // 左滑清理（Bob 2026-11-08）：有在用通知的行可左滑取消通知；
                // 无在用通知的行（短信库口径、飞书无通知）不启用左滑。
                // 行内滑动浮层（★/眼睛）关掉，避免两套横滑抢事件。
                // 466（Bob 2026-11-08 20:02 左滑清理蒙层为啥全宽）：蒙层原先挂在
                // 带 padding 的 Column 外面、没继承 72/64dp 缩进，铺满全宽；
                // 现把 Column 外包、ClearableUnreadRow 只包 AppRow 本身，
                // 蒙层继承缩进、只盖行内容（与 AppRow 蒙层同宽）。
                // padding 的单一来源仍是这里的 Column，蒙层跟着它走。
                val isPopupExpandedX = actions.popupApp?.packageName == app.packageName
                // 未读新到高亮衰减：新包名进组时暖金底 0.55→0 约 900ms，
                // 只动这一行底色；调用点约 1.2s 后清差集，动画随之落定。
                val highlightAlpha by animateFloatAsState(
                    targetValue = if (app.packageName in actions.unreadHighlightPkgs) 0.55f else 0f,
                    animationSpec = tween(900, easing = FastOutSlowInEasing),
                    label = "unreadHighlight"
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = AppCenterRowStartDp.dp, end = AppCenterRowEndDp.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (isPopupExpandedX) AILauncherColors.current.Card
                            else AILauncherColors.current.AccentSoft.copy(alpha = highlightAlpha)
                        )
                ) {
                    ClearableUnreadRow(
                        enabled = app.packageName in activeNotifPkgs,
                        onClear = { onClearUnreadNotifications(app.packageName) },
                        onDisableNotifications = { onDisableAppNotifications(app.packageName) }
                    ) {
                        AppRow(
                            app = app,
                            // 打开 + 清除（Bob 2026-11-08 23:20 澄清：点未读行打开应用
                            // 后消息没被清除——原来行点按只走开应用、不取消通知）：
                            // 像点通知栏通知一样，成功打开且有在用通知时取消通知。
                            // “打开”那一半（Bob 2026-11-08 23:49）：走
                            // onOpenUnreadApp——优先发通知自己的 contentIntent
                            // 直达会话/消息，没有或失败时退回普通打开应用。
                            // “取消”那一半（Bob 2026-11-09 12:20 ②）：不再调起
                            // 返回成功就立即取消——contentIntent.send() /
                            // startActivity 返回成功不等于应用真的到了前台，
                            // 中兴跳转确认框点取消时应用根本没打开、通知却已
                            // 取消。改走 onUnreadRowOpened：先打开、确认应用
                            // 真的到了前台（200ms 一轮、最多 1 秒）再取消；
                            // 1 秒内没见到就不取消，通知留着。
                            // 短信行无在用通知（不在 activeNotifPkgs 里），只打开、
                            // 不调取消，行等短信在应用内读完、库计数降了才离开未读组。
                            // 打开失败（同一应用 500ms 内重复点按、或启动抛异常）
                            // 不取消——用户没读到，通知留着。
                            onLaunch = {
                                val opened = actions.onOpenUnreadApp(app)
                                if (opened && app.packageName in activeNotifPkgs) {
                                    actions.onUnreadRowOpened(app)
                                }
                            },
                            compact = true,
                            displayLabel = unreadDisplayNames[app.packageName],
                            preview = unreadPreviews[app.packageName]
                                ?.let { unreadPreviewShortSentence(it) },
                            badgeAsTextCount = true,
                            previewMarquee = actions.previewMarqueePkg == app.packageName,
                            onPreviewOverflow = { overflowing ->
                                actions.onPreviewOverflowChange(app.packageName, overflowing)
                            },
                            swipeActionsEnabled = false,
                            // 置顶图钉（Bob 2026-12-20）：未读行才画，
                            // 是否置顶由行内 isPinned 判，非置顶不画。
                            showPinnedMark = true,
                            onLongClick = {
                                actions.hapticView.confirmHaptic()
                                actions.onPopupAppChange(app)
                            },
                            showInfoIcon = isPopupExpandedX,
                            onInfoClick = {
                                openAppDetailsPage(actions.context, app.packageName)
                                actions.onPopupAppChange(null)
                            },
                            onUninstallClick = { actions.onPopupAppChange(null) },
                            onHide = actions.onHideApp,
                            showActionPeek = actions.peekPkgs.contains(app.packageName),
                            actionsVisible = actions.expandedActionsPkg == app.packageName,
                            onActionsVisibleChange = { expanded ->
                                actions.onExpandedActionsChange(if (expanded) app.packageName else if (actions.expandedActionsPkg == app.packageName) null else actions.expandedActionsPkg)
                            }
                        )
                    }
                    // 2026-11-15（Bob 报未读长按弹窗头重影）：长按弹窗必须挂在
                    // 卡片 Column 下、不能放进 ClearableUnreadRow 里——后者是
                    // Box，内容会叠在行头上：弹窗首行（飞书的「扫一扫」）盖住
                    // 图标+标题，看着像重影；其余段（字母/搜索/Dock/折叠/
                    // 隐藏）都是 Column 下并排挂法，这里跟它们统一。
                    AnimatedVisibility(
                        visible = isPopupExpandedX,
                        enter = expandVertically() +
                            fadeIn(),
                        exit = shrinkVertically() +
                            fadeOut()
                    ) {
                        AppShortcutInline(
                            app = app,
                            onDismiss = { actions.onPopupAppChange(null) }
                        )
                    }
                }
            }
        }
        unreadFoldText(unreadApps.size, unreadExpanded)?.let { foldText ->
            item(key = "u:fold") {
                Text(
                    text = foldText,
                    fontSize = AILauncherType.Footnote.fontSize,
                    color = AILauncherColors.current.Accent,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .railGroupAlpha(groupAlpha)
                        .height(40.dp)
                        .clickable { onToggleUnreadExpanded() }
                        .padding(
                            start = AppCenterIconAxisDp.dp,
                            end = AppCenterRowEndDp.dp,
                            top = 10.dp
                        )
                )
            }
        }
    }
}

/**
 * 字母组段（原 1781–1860 行）。
 * 注：catalog 加载中 item（原 1665–1681 行）在列表顺序上位于未读组之前，
 * 仍留在 AppCenterContent 内原位，未随本段移动（顺序不变）。
 */
fun LazyListScope.AppCenterLetterGroupsSection(
    azGroups: List<Pair<Char, List<AppInfo>>>,
    isLandscapeAc: Boolean,
    actions: AppCenterRowActions,
    entranceBase: Int = 0,
    // v3 聚焦：按字母给组淡出（选中组全显、其他组原位淡出）
    groupAlphaFor: (Char) -> () -> Float = { { 1f } },
) {
    var entranceOrder = entranceBase
    azGroups.forEach { (letter, apps) ->
        val headerOrder = entranceOrder
        entranceOrder += apps.size + 1
        // 字母组标行（只留字母，替代组间 spacer，
        // 段占位与锚点数不变，锚点指向组标行）
        item(key = "gh:$letter") {
            AppCenterGroupHeader(
                label = letter.toString(),
                modifier = Modifier.appCenterEntrance(headerOrder, actions.entranceEnabled)
                    .railGroupAlpha(groupAlphaFor(letter))
            )
        }
        itemsIndexed(apps, key = { _, app -> "a:${app.packageName}" }) { index, app ->
            // v0.41.7：行级 padding（列表不再统一 padding）
            // 应用中心升级：行 Box 加 clipToBounds——字体缩放下幽灵
            // 字母不侵入上下行（字号不动）
            Box(
                modifier = Modifier.fillMaxWidth().clipToBounds()
                    .railGroupAlpha(groupAlphaFor(letter))
                    .appCenterEntrance(headerOrder + index + 1, actions.entranceEnabled)
            ) {
                // v0.68.53（Bob）：生长式
                val isPopupExpandedX = actions.popupApp?.packageName == app.packageName
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = AppCenterRowStartDp.dp, end = AppCenterRowEndDp.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (isPopupExpandedX) AILauncherColors.current.Card
                            else Color.Transparent
                        )
                ) {
                AppRow(
                    app = app,
                    onLaunch = { actions.onLaunchApp(app) },
                    compact = true,
                    onLongClick = {
                        actions.hapticView.confirmHaptic()
                        actions.onPopupAppChange(app)
                    },
                    showInfoIcon = isPopupExpandedX,
                    onInfoClick = {
                        openAppDetailsPage(actions.context, app.packageName)
                        actions.onPopupAppChange(null)
                    },
                    onUninstallClick = { actions.onPopupAppChange(null) },
                    onHide = actions.onHideApp,
                    showActionPeek = actions.peekPkgs.contains(app.packageName),
                    actionsVisible = actions.expandedActionsPkg == app.packageName,
                    onActionsVisibleChange = { expanded ->
                        actions.onExpandedActionsChange(if (expanded) app.packageName else if (actions.expandedActionsPkg == app.packageName) null else actions.expandedActionsPkg)
                    }
                )
                AnimatedVisibility(
                    visible = isPopupExpandedX,
                    enter = expandVertically() +
                        fadeIn(),
                    exit = shrinkVertically() +
                        fadeOut()
                ) {
                    AppShortcutInline(
                        app = app,
                        onDismiss = { actions.onPopupAppChange(null) }
                    )
                }
            }
            }
        }

    }
}


/**
 * 动词/AI 筛选段（Bob 2026-12-27 分类即搜索）：标题行只报
 * 完整词与数，不带 ×（清空只认底部 × 与系统返回，同一动作
 * 不放两处）；未读在前带预览与计数、其余按字母序（调用点
 * 排好）；底部说明一行。标题/说明左缘 52dp 与图标左缘同轴。
 */
fun LazyListScope.AppCenterVerbSection(
    title: String,
    hint: String,
    apps: List<AppInfo>,
    unreadPreviews: Map<String, String>,
    unreadDisplayNames: Map<String, String>,
    activeNotifPkgs: Set<String>,
    onClearUnreadNotifications: (String) -> Unit,
    onDisableAppNotifications: (String) -> Unit,
    actions: AppCenterRowActions,
) {
    item(key = "verb:title") {
        Text(
            text = title,
            fontSize = AILauncherType.BodyLarge.fontSize,
            lineHeight = AILauncherType.BodyLarge.lineHeight,
            fontWeight = FontWeight.SemiBold,
            color = AILauncherColors.current.Title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = AppCenterIconAxisDp.dp,
                    end = AppCenterRowEndDp.dp,
                    top = 8.dp, bottom = 8.dp
                )
        )
    }
    itemsIndexed(apps, key = { _, app -> "v:${app.packageName}" }) { _, app ->
        val isUnread = app.packageName in unreadDisplayNames
        Box(modifier = Modifier.fillMaxWidth().clipToBounds()) {
            val isPopupExpandedX = actions.popupApp?.packageName == app.packageName
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = AppCenterRowStartDp.dp, end = AppCenterRowEndDp.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isPopupExpandedX) AILauncherColors.current.Card
                        else Color.Transparent
                    )
            ) {
                AppRow(
                    app = app,
                    onLaunch = {
                        if (isUnread) {
                            val opened = actions.onOpenUnreadApp(app)
                            if (opened && app.packageName in activeNotifPkgs) {
                                actions.onUnreadRowOpened(app)
                            }
                            opened
                        } else actions.onLaunchApp(app)
                    },
                    compact = true,
                    displayLabel = if (isUnread) unreadDisplayNames[app.packageName] else null,
                    preview = if (isUnread) unreadPreviews[app.packageName]
                        ?.let { unreadPreviewShortSentence(it) } else null,
                    badgeAsTextCount = isUnread,
                    showPinnedMark = isUnread,
                    swipeActionsEnabled = !isUnread,
                    onLongClick = {
                        actions.hapticView.confirmHaptic()
                        actions.onPopupAppChange(app)
                    },
                    showInfoIcon = isPopupExpandedX,
                    onInfoClick = {
                        openAppDetailsPage(actions.context, app.packageName)
                        actions.onPopupAppChange(null)
                    },
                    onUninstallClick = { actions.onPopupAppChange(null) },
                    onHide = actions.onHideApp,
                    showActionPeek = actions.peekPkgs.contains(app.packageName),
                    actionsVisible = actions.expandedActionsPkg == app.packageName,
                    onActionsVisibleChange = { expanded ->
                        actions.onExpandedActionsChange(
                            if (expanded) app.packageName
                            else if (actions.expandedActionsPkg == app.packageName) null
                            else actions.expandedActionsPkg
                        )
                    }
                )
                AnimatedVisibility(
                    visible = isPopupExpandedX,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    AppShortcutInline(
                        app = app,
                        onDismiss = { actions.onPopupAppChange(null) }
                    )
                }
            }
        }
    }
    item(key = "verb:hint") {
        // 底部说明一行（Bob 2026-12-27）：删「看全部应用」，
        // 清空只认底部 × 与系统返回。
        Text(
            text = hint,
            fontSize = AILauncherType.Footnote.fontSize,
            lineHeight = AILauncherType.Footnote.lineHeight,
            color = AILauncherColors.current.Hint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                start = AppCenterIconAxisDp.dp,
                end = AppCenterRowEndDp.dp,
                top = 16.dp
            )
        )
    }
}

/**
 * 折叠组段（原 1861–1984 行）。421 安静版双写逻辑（本地态 + UiPrefs）原样保留。
 */
fun LazyListScope.AppCenterFoldSection(
    foldMembers: List<AppInfo>,
    foldVisible: Boolean,
    foldExpandedState: Boolean,
    onFoldExpandedChange: (Boolean) -> Unit,
    onFoldLastDeclinedNChange: (Int) -> Unit,
    inactiveTargets: List<AppInfo>,
    actions: AppCenterRowActions,
    groupAlpha: () -> Float = { 1f },
) {
    // 折叠组（421 安静版）：主列表末尾、A-Z 之后、隐藏区之前；平时只占
    // 组头一行（“不常用 · N 个”＋收展 chevron），展开时组内为正常
    // 应用行（复用 AppRow：能打开、长按菜单都在），按 A-Z 行内顺序
    // （拼音排序）排列，行后跟组底确认行；N>0 且未压制时自动出现
    // （默认收着），压制时成员回到 A-Z 里。
    // 组头 chevron 是组自身的收展标示，不是应用行箭头（416 删的是
    // 应用行尾箭头，两者不是同一元素）。
    if (foldVisible) {
        item(key = "fold-header") {
            // 折叠组头并入组标语言（只留标签），
            // 整行 48dp 可点收展，chevron 在分隔线右端。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .railGroupAlpha(groupAlpha)
                    .height(48.dp)
                    .clickable {
                        val next = !foldExpandedState
                        onFoldExpandedChange(next)
                        UiPrefs.setFoldExpanded(actions.context, next)
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                AppCenterGroupHeader(
                    label = foldHeaderText(foldMembers.size),
                    modifier = Modifier.padding(end = 28.dp)
                )
                Icon(
                    imageVector = if (foldExpandedState) Icons.Outlined.KeyboardArrowUp
                        else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = if (foldExpandedState) "收起不常用" else "展开不常用",
                    tint = AILauncherColors.current.Hint,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = AppCenterRowEndDp.dp)
                        .size(20.dp)
                )
            }
        }
        if (foldExpandedState) {
            itemsIndexed(foldMembers, key = { _, app -> "f:${app.packageName}" }) { _, app ->
                Box(modifier = Modifier.fillMaxWidth().clipToBounds().railGroupAlpha(groupAlpha)) {
                    // 折叠组内无幽灵字母（不是字母组）；行结构与 A-Z 行一致
                    val isPopupExpandedX = actions.popupApp?.packageName == app.packageName
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = AppCenterRowStartDp.dp, end = AppCenterRowEndDp.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (isPopupExpandedX) AILauncherColors.current.Card
                                else Color.Transparent
                            )
                    ) {
                        AppRow(
                            app = app,
                            onLaunch = { actions.onLaunchApp(app) },
                            compact = true,
                            onLongClick = {
                                actions.hapticView.confirmHaptic()
                                actions.onPopupAppChange(app)
                            },
                            showInfoIcon = isPopupExpandedX,
                            onInfoClick = {
                                openAppDetailsPage(actions.context, app.packageName)
                                actions.onPopupAppChange(null)
                            },
                            onUninstallClick = { actions.onPopupAppChange(null) },
                            onHide = actions.onHideApp,
                            showActionPeek = actions.peekPkgs.contains(app.packageName),
                            actionsVisible = actions.expandedActionsPkg == app.packageName,
                            onActionsVisibleChange = { expanded ->
                                actions.onExpandedActionsChange(if (expanded) app.packageName else if (actions.expandedActionsPkg == app.packageName) null else actions.expandedActionsPkg)
                            }
                        )
                        AnimatedVisibility(
                            visible = isPopupExpandedX,
                            enter = expandVertically() +
                                fadeIn(),
                            exit = shrinkVertically() +
                                fadeOut()
                        ) {
                            AppShortcutInline(
                                app = app,
                                onDismiss = { actions.onPopupAppChange(null) }
                            )
                        }
                    }
                }
            }
        }
        // 折叠组（421 安静版）：组底确认行——展开态才有；不点就是
        // 认了（组一直留着），点“取消折叠”即压制＋收起，组消失、
        // 成员回 A-Z，N 再多 10 个时安静重现（不弹任何东西）。
        if (foldExpandedState) {
            item(key = "fold-foot") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .railGroupAlpha(groupAlpha)
                        .padding(start = AppCenterRowStartDp.dp, end = AppCenterRowEndDp.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = {
                        UiPrefs.setFoldLastDeclinedN(actions.context, inactiveTargets.size)
                        onFoldLastDeclinedNChange(inactiveTargets.size)
                        onFoldExpandedChange(false)
                        UiPrefs.setFoldExpanded(actions.context, false)
                    }) {
                        Text(
                            text = "都展开",
                            color = AILauncherColors.current.Body,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

    }
}

/**
 * 隐藏组段（原 1985–2174 行）：锁定占位 / 解锁后列表 / 一键隐藏 90 天不活跃。
 */
fun LazyListScope.AppCenterHiddenSection(
    hiddenApps: List<AppInfo>,
    hiddenUnlocked: Boolean,
    inactiveTargets: List<AppInfo>,
    azApps: List<AppInfo>,
    onUnlockHiddenApps: () -> Unit,
    onUnhideApp: (AppInfo) -> Unit,
    actions: AppCenterRowActions,
    groupAlpha: () -> Float = { 1f },
) {
    // v0.41.18（Bob）：隐藏分组——主列表末尾，像 ABCD 分组一样；
    // v0.41.20（Bob）：不显示"已隐藏"标题文字，只留幽灵图标。
    // 未解锁显示锁定占位，解锁后应用可直接打开（不用先恢复）。
    // 智能 v3：一键隐藏按钮与隐藏块并列——隐藏为空但 N>0 时也进门
    // （即首次清理时可见）；锁门仍只看 hiddenApps（见下）。
    if (hiddenApps.isNotEmpty() || inactiveTargets.isNotEmpty()) {
        // 隐藏组标行（只留眼图标）
        item(key = "gh:hidden") {
            AppCenterGroupHeader(icon = Icons.Filled.VisibilityOff, modifier = Modifier.railGroupAlpha(groupAlpha))
        }
        // v0.41.32（Bob）：幽灵眼与第一行同行，不单独占行
        // 智能 v3：隐藏为空时不画锁占位（否则 N>0 且无隐藏时会冒出
        // “解锁查看”）；锁占位只在确实有隐藏应用时出现。
        if (hiddenApps.isNotEmpty() && !hiddenUnlocked) {
            // 锁定占位：点按触发面部/指纹
            // v0.41.21（Bob）：锁定占位按应用行样式——40dp 圆角锁图标 + 15sp 文字，
            // 与上方应用行视觉统一；点按整行触发面部/指纹解锁。
            item(key = "hidden-locked") {
                Box(modifier = Modifier.fillMaxWidth().railGroupAlpha(groupAlpha)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = AppCenterRowStartDp.dp, end = AppCenterRowEndDp.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onUnlockHiddenApps() }
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(AILauncherColors.current.Divider),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            // 体检批D ⑨：装饰图标（同行文字「解锁查看」已表达）标装饰语义
                            contentDescription = null,
                            tint = AILauncherColors.current.Hint,
                            modifier = Modifier
                                .size(22.dp)
                                .semantics { invisibleToUser() }
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "解锁查看",
                        fontSize = AILauncherType.BodyLarge.fontSize,
                        color = AILauncherColors.current.Title
                    )
                    }
                }
            }
        } else {
            // 解锁后：隐藏应用像正常应用一样直接打开
            // v0.41.32：幽灵眼与第一行同行
            itemsIndexed(hiddenApps, key = { _, app -> "h:${app.packageName}" }) { index, app ->
                Box(modifier = Modifier.fillMaxWidth().railGroupAlpha(groupAlpha)) {
                    // v0.68.53（Bob）：生长式
                    val isPopupExpandedX = actions.popupApp?.packageName == app.packageName
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = AppCenterRowStartDp.dp, end = AppCenterRowEndDp.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (isPopupExpandedX) AILauncherColors.current.Card
                                else Color.Transparent
                            )
                    ) {
                    AppRow(
                        app = app,
                        onLaunch = { actions.onLaunchApp(app) },
                        compact = true,
                        onLongClick = {
                            actions.hapticView.confirmHaptic()
                            actions.onPopupAppChange(app)
                        },
                        showInfoIcon = isPopupExpandedX,
                        onInfoClick = {
                            openAppDetailsPage(actions.context, app.packageName)
                            actions.onPopupAppChange(null)
                        },
                        onUninstallClick = { actions.onPopupAppChange(null) },
                        onHide = {}, // 隐藏分组内：右滑=取消隐藏
                        showActionPeek = actions.peekPkgs.contains(app.packageName),
                        onUnhide = onUnhideApp,
                        actionsVisible = actions.expandedActionsPkg == app.packageName,
                        onActionsVisibleChange = { expanded ->
                            // v0.41.23：与 revealedHidePkg 互斥
                            if (expanded) {
                                actions.onExpandedActionsChange(app.packageName)
                                actions.onRevealedHideChange(null)
                            } else if (actions.expandedActionsPkg == app.packageName) {
                                actions.onExpandedActionsChange(null)
                            }
                        },
                        hideVisible = actions.revealedHidePkg == app.packageName,
                        onHideVisibleChange = { visible ->
                            if (visible) {
                                actions.onRevealedHideChange(app.packageName)
                                actions.onExpandedActionsChange(null)
                            } else if (actions.revealedHidePkg == app.packageName) {
                                actions.onRevealedHideChange(null)
                            }
                        }
                    )
                    AnimatedVisibility(
                        visible = isPopupExpandedX,
                        enter = expandVertically() +
                            fadeIn(),
                        exit = shrinkVertically() +
                            fadeOut()
                    ) {
                        AppShortcutInline(
                            app = app,
                            onDismiss = { actions.onPopupAppChange(null) }
                        )
                    }
                    }
                }
            }
        }
        // 智能 v3：一键隐藏 90 天不活跃——隐藏列表之后；仅 N>0 时出现；
        // 点按时实时重算目标（防点按前刚启动过），用现有 HiddenApps.hide
        // 逐个隐藏；隐藏后版本 +1，列表刷新、N 归零，按钮随之消失。
        // 固定位绝不计入（显示与点按两次都按置顶集合排除）。
        if (inactiveTargets.isNotEmpty()) {
            item(key = "hide-inactive") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .railGroupAlpha(groupAlpha)
                        .padding(start = AppCenterRowStartDp.dp, end = AppCenterRowEndDp.dp, top = 8.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = {
                            val pinned = UiPrefs.getDockPinned(actions.context).toSet()
                            val hiddenNow = HiddenApps.getHidden(actions.context)
                            val now = System.currentTimeMillis()
                            val ninetyDaysMs = 90L * 24 * 60 * 60 * 1000
                            azApps.filter { app ->
                                app.packageName !in pinned &&
                                    app.packageName !in hiddenNow &&
                                    AppUsageTracker.lastUsed(actions.context, app.packageName).let { it == 0L || now - it > ninetyDaysMs }
                            }.forEach { HiddenApps.hide(actions.context, it.packageName) }
                        },
                        // Stageshow 应用中心优化 3.1：收金——安静白卡面＋标题色字，
                        // 不再是全宽金色 CTA（金色只留主操作，这按钮是家务活）。
                        colors = ButtonDefaults.buttonColors(
                            containerColor = hideInactiveButtonContainerColor(AILauncherColors.current),
                            contentColor = AILauncherColors.current.Title
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Text(
                            text = hideInactiveButtonText(inactiveTargets.size),
                            fontSize = AILauncherType.BodyLarge.fontSize,
                            color = AILauncherColors.current.Title
                        )
                    }
                }
            }
        }
        item(key = "sp:hidden") { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

/**
 * Rail 段（原 2250–2436 行）：LaunchedEffect(glideTarget) + AppRail + WaveRail。
 * 仅 rail 用的本地状态（mirrorIndex / glideTarget / latestGlideLetter /
 * housePull / eyePull 等）一并移入本函数；门条件原样保留在函数内。
 */
@Composable
internal fun BoxScope.AppCenterRailSection(
    listState: LazyListState,
    letters: List<Char>,
    letterAnchors: Map<Char, Int>,
    dockApps: List<AppInfo>,
    hiddenApps: List<AppInfo>,
    foldVisible: Boolean,
    unreadVisible: Boolean,
    foldHeaderIndex: Int,
    hiddenHeaderIndex: Int,
    unreadFirstIndex: Int,
    homeTarget: UiPrefs.HomeRailTarget?,
    searchResults: List<AppInfo>?,
    // 分类/AI 筛选态隐藏字母导航（Bob 2026-12-27 评估定版：
    // 筛选后个位数应用一屏看完，落点仍是全部目录的，修复不划算）
    filterActive: Boolean = false,
    flashTick: Int,
    flashTarget: String,
    scope: CoroutineScope,
    hapticView: View,
    hiddenUnlocked: Boolean,
    onHeaderSwipeRight: () -> Unit,
    onUnlockHiddenApps: () -> Unit,
    // scrub 聚焦项上报（轨徽章同步强调+focus 状态机），松手 null
    onRailFocusChange: (RailItem?) -> Unit = {},
    // v3 一套状态机：列表滑动 focus 前段、波心随滚动进度插值
    listScrolling: Boolean = false,
    // 对齐房子定位线下移量（px）与落位后夹尾部组回调
    focusLinePx: Float = 0f,
    onFocusLanded: (Int) -> Unit = {},
) {
    // 应用中心底部上滑已删除（Bob 2026-11-03：避免操作干扰）。
    // Rail：波浪字母导航（v0.24，学 Niagara/参考视频）——只做定位
    // v0.15.1：rail 整体再往外侧靠（字母列距屏幕边缘约 10dp）
    // Bob 2026-11-03 回滚：字母导航回 409 加过滤前（字母/锚点只按完整列表；搜索态 rail 按上一条隐藏）
    // v0.24：点按跳字母（居中）；拖动时波浪跟手，列表跟手滚动切换字母
    // v0.40.2：右侧一条可见 rail + 左侧隐形触发区（Bob）——
    // 左边不摆 rail（摆两个很奇怪），但左侧滑动同样触发字母切换，
    // 触发后是右侧 rail 亮起波浪跟随；应用列表左侧缩进给手指留空间。
    // v0.67.11（Bob）：主屏 picker 会话中隐藏自己的 rail，避免与 picker 重叠
    // Bob 2026-11-03：搜索后隐藏字母导航——可见 rail 与左侧隐形触发区
    // 同在此门内，一并隐藏；搜索结束恢复全量字母
    // 折叠组（419）：字母全被折掉时 rail 仍可达折叠专位（否则 Fold
    // 专位在恰恰需要它时不可达）；空目录时 letters 与 fold 皆空，门仍关。
    if ((letters.isNotEmpty() || foldVisible || unreadVisible) && homeTarget == null && searchResults == null && !filterActive) {
        // 左侧隐形区触发时，右侧可见 rail 跟随显示波浪
        var mirrorIndex by remember { mutableStateOf<Int?>(null) }
        // 左侧隐形区手指 y 镜像：右侧波心跟手指不跟字母中心
        var mirrorFingerRelYPx by remember { mutableStateOf<Float?>(null) }
        // Niagara 做法：直接滚完整列表，不做内容过滤；松手时列表本来就在位置上，零位移。
        // 修闪（Bob 2027-01-01 录屏）：旧「记目标＋effect 等一帧＋负 offset」
        // 跨组必然错帧（旧组已隐、新组未到、落位再跳）。改同帧直落：
        // 字母变化当帧锚点滚到视口顶（offset 0 一帧量准），列表下移
        // 对齐房子线由调用段同帧生效，跨组交叉淡化兜底。只认最新
        // 字母、瞬时落位不变（v0.68.93 口径），点按同走此路。
        val landAtAnchor: (Int) -> Unit = { anchor ->
            scope.launch(Dispatchers.Main.immediate) {
                listState.scrollToItem(anchor, 0)
                // 等一帧量测落定再读锚点偏移夹尾部组（scrollToItem
                // 返回时 layoutInfo 可能还是旧位置，冒烟实证尾部组
                // 没夹住）；这一帧交叉淡化兜底。
                withFrameNanos { }
                onFocusLanded(
                    listState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == anchor }?.offset ?: 0
                )
            }
        }
        val glideToLetter: (Char) -> Unit = { letter ->
            resolveLetterAnchor(letter, letterAnchors)
                ?.let { letterAnchors[it] }?.let(landAtAnchor)
        }
        // v0.68.6（Bob）：房子停留确认——滑到房子后停留450ms才回首页，
        // v0.68.20（Bob）：手势驱动——拉拽进度替代停留时长
        var housePull by remember { mutableStateOf(0f) }
        var eyePull by remember { mutableStateOf(0f) }
        var housePullCommitted by remember { mutableStateOf(false) }
        var eyePullCommitted by remember { mutableStateOf(false) }
        // v0.68.21：触发后需松手才重新 armed，防手指不松连触两次
        var housePullArmed by remember { mutableStateOf(true) }
        var eyePullArmed by remember { mutableStateOf(true) }
        var lastHousePull by remember { mutableStateOf(0f) }
        var lastEyePull by remember { mutableStateOf(0f) }
        val stopGlide: () -> Unit = {
            // 同帧直落后松手无待落位目标，下移收回由调用段状态机管
            onRailFocusChange(null)
            if (!housePullCommitted) {
                housePull = 0f
                lastHousePull = 0f
            }
            if (!eyePullCommitted) {
                eyePull = 0f
                lastEyePull = 0f
            }
            housePullArmed = true
            eyePullArmed = true
        }
        // v0.41.31（Bob）：Rail 顶部 ★ → Dock 分区，底部眼 → 隐藏分区
        // v0.67.12（Bob）：改用共享 AppRail，单一样式单布局
        // v0.68.6（Bob）：房子停留确认——滑到房子后停留450ms才回首页，
        // 给操作反应时间，避免滑过时误触太突然；手指移开或松手即取消
        // v0.67.13（Bob）：房子/收藏/隐藏做进 rail 滑动项，一条导航滑到哪去哪
        // 字母导航完全统一（Bob 2026-10-25 追问）：项目表走三处共用的
        // buildRailItems（RailItems.kt），构造与此前逐字一致，仅换调用。
        // Bob 2026-11-03 回滚：👁 门回 409 加过滤前——只看隐藏分区非空
        // （搜索态 rail 按上一条已隐藏，此门不再区分搜索态）
        val railItems = remember(dockApps, letters, hiddenApps, foldVisible, unreadVisible) {
            buildRailItems(dockApps.isNotEmpty(), letters, hiddenApps.isNotEmpty(), hasFold = foldVisible, hasUnread = unreadVisible)
        }
        // 列表滑动波心组起点表（item 单位）：与 rail 项目表同
        // 口径（星/信封/有应用字母/折叠/眼），波心在相邻组槽间
        // 按滚动进度连续插值，不再组级离散跳。
        val scrollWaveStarts = remember(
            dockApps, unreadVisible, unreadFirstIndex, letterAnchors,
            foldVisible, foldHeaderIndex, hiddenApps, hiddenHeaderIndex
        ) {
            buildList<Pair<RailItem, Float>> {
                if (dockApps.isNotEmpty()) add(RailItem.Star to 0f)
                if (unreadVisible) add(RailItem.Unread to unreadFirstIndex.toFloat())
                letterAnchors.entries.sortedBy { it.value }.forEach { (letter, anchor) ->
                    add(RailItem.Letter(letter) to anchor.toFloat())
                }
                if (foldVisible) add(RailItem.Fold to foldHeaderIndex.toFloat())
                if (hiddenApps.isNotEmpty()) add(RailItem.Eye to hiddenHeaderIndex.toFloat())
            }
        }
        // 收藏/隐藏时的脉冲目标
        val pulseItem = when (flashTarget) {
            "star" -> RailItem.Star
            "eye" -> RailItem.Eye
            else -> null
        }
        val onRailItem: (RailItem) -> Unit = { item ->
            onRailFocusChange(item)
            // 同帧直落：专位与字母同一落位（锚点到顶＋下移对齐
            // 房子），后发为准，不再有待落位目标可弹回（466 口径）。
            when (item) {
                // v0.68.20：房子不再用停留触发，改上拉手势（onHousePull）
                is RailItem.House -> {}
                is RailItem.Star -> landAtAnchor(0)
                is RailItem.Eye -> landAtAnchor(hiddenHeaderIndex)
                // 折叠组（419）：收纳盒专位 → 折叠组头锚点
                is RailItem.Fold -> landAtAnchor(foldHeaderIndex)
                // 未读组：信封专位 → 未读首行锚点（464 起组头已删）
                is RailItem.Unread -> landAtAnchor(unreadFirstIndex)
                is RailItem.Letter -> glideToLetter(item.char)
            }
        }
        // v0.68.20（Bob）：房子上拉——手指驱动 0→1，到阈值直接回首页；滑回则反向
        // v0.68.25（Bob）：消散段先去掉，到阈值直接回主页
        val onHousePull: (Float) -> Unit = { p ->
            if (!housePullCommitted && housePullArmed) {
                val cp = p.coerceIn(0f, 1f)
                housePull = cp
                if (cp >= 0.5f && lastHousePull < 0.5f) {
                    hapticView.tickHaptic()
                }
                if (cp >= 1f) {
                    housePullCommitted = true
                    housePullArmed = false
                    hapticView.confirmHaptic()
                    housePull = 0f
                    lastHousePull = 0f
                    housePullCommitted = false
                    onHeaderSwipeRight()
                }
                lastHousePull = cp
            }
        }
        // v0.68.20（Bob）：眼睛下拉——到阈值直接弹生物识别，带动画+震动
        val onEyePull: (Float) -> Unit = { p ->
            if (!eyePullCommitted && eyePullArmed && !hiddenUnlocked) {
                val cp = p.coerceIn(0f, 1f)
                eyePull = cp
                if (cp >= 0.5f && lastEyePull < 0.5f) {
                    hapticView.tickHaptic()
                }
                if (cp >= 1f) {
                    eyePullCommitted = true
                    eyePullArmed = false
                    hapticView.confirmHaptic()
                    onUnlockHiddenApps()
                    eyePull = 0f
                    lastEyePull = 0f
                    eyePullCommitted = false
                }
                lastEyePull = cp
            }
        }
        AppRail(
            items = railItems,
            onActiveItem = onRailItem,
            onRelease = stopGlide,
            forcedActiveIndex = mirrorIndex,
            pulseTick = flashTick,
            pulseItem = pulseItem,
            housePull = housePull,
            eyePull = eyePull,
            onHousePull = onHousePull,
            onEyePull = onEyePull,
            // 应用中心升级（Bob 定稿①）：竖屏与横屏同款——段标签走
            // RailLabel token、透明度 1.0，全字母/凝缩按尺寸自适应
            // （railFraction 0.78 全字母；高度跟随列表容器，bottom 56dp）
            railHeight = null,
            railFraction = RAIL_FRACTION_PORTRAIT,
            forceFullLetters = true,
            letterAlpha = 1f,
            railWidth = 48.dp,
            listScrolling = listScrolling,
            // 逐帧上报滚动位置，WaveRail 内订阅重组；本段不读
            // listState 偏移，滚动不整段重组。
            scrollWaveCenter = {
                railScrollWaveCenter(
                    scrollWaveStarts,
                    railScrollPosition(
                        listState.firstVisibleItemIndex,
                        listState.firstVisibleItemScrollOffset,
                        listState.layoutInfo.visibleItemsInfo
                            .firstOrNull { it.index == listState.firstVisibleItemIndex }
                            ?.size ?: 0,
                    ),
                )
            },
            forcedWaveCenterRelYPx = mirrorFingerRelYPx,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = RAIL_BOTTOM_INSET_DP.dp)
        )
        WaveRail(
            items = railItems,
            side = RailSide.LEFT,
            visible = false,
            railWidth = 56.dp,
            onActiveItem = { item ->
                mirrorIndex = railItems.indexOf(item)
                onRailItem(item)
            },
            onRelease = { mirrorIndex = null; onRailFocusChange(null) },
            onFingerRelY = { mirrorFingerRelYPx = it },
            // 人体工学同步：隐形触发区与可见 rail 同占比同底距，
            // 触摸映射严格对齐（此前整高 0.85、顶边差约 11dp）
            railFraction = RAIL_FRACTION_PORTRAIT,
            forceFullLetters = true,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = RAIL_BOTTOM_INSET_DP.dp)
                .fillMaxHeight()
        )
        // v0.41.20（Bob）：右下角眼睛按钮已删除——隐藏分组在主列表末尾，
        // 直接滚动到底就能看到（未解锁显示锁定占位）。
    }
}

/**
 * 选择器 bottom sheet（原 2460–2514 行）。挂在 AppCenterContent 层，两向共用。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppCenterChooserSheet(
    chooserApps: List<AppInfo>,
    onChooserPick: (AppInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AILauncherColors.current.Card,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "这个场景，你想用哪个应用来做？",
                fontSize = AILauncherType.BodyLarge.fontSize,
                fontWeight = FontWeight.Bold,
                color = AILauncherColors.current.Title,
                modifier = Modifier.padding(vertical = 16.dp)
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
            ) {
                items(chooserApps, key = { it.packageName }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onChooserPick(app) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconImage(
                            drawable = app.icon,
                            contentDescription = app.label.toString(),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = app.label.toString(),
                            fontSize = AILauncherType.BodyLarge.fontSize,
                            color = AILauncherColors.current.Title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
