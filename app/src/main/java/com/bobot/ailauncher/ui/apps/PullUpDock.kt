package com.bobot.ailauncher.ui.apps

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.bobot.ailauncher.ui.theme.AILauncherType
import com.bobot.ailauncher.ui.theme.confirmHaptic
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.bobot.ailauncher.data.AnalysisFailure
import com.bobot.ailauncher.data.AnalysisOutcome
import com.bobot.ailauncher.data.AppCatalog
import com.bobot.ailauncher.data.DockSuggestion
import com.bobot.ailauncher.data.DockSuggestionStore
import com.bobot.ailauncher.data.LlmConfig
import com.bobot.ailauncher.data.SuggestionKind
import com.bobot.ailauncher.data.SuggestionState
import com.bobot.ailauncher.data.analyzeSuggestions
import com.bobot.ailauncher.data.AiMarkSuggestion
import com.bobot.ailauncher.data.AiSuggestIgnoreStore
import com.bobot.ailauncher.data.AiSuggestOutcome
import com.bobot.ailauncher.data.aiLlmCandidates
import com.bobot.ailauncher.data.aiRuleSuggestions
import com.bobot.ailauncher.data.analyzeAiMarkSuggestions
import com.bobot.ailauncher.data.buildSnapshot
import com.bobot.ailauncher.data.commonRuleSuggestions
import com.bobot.ailauncher.data.mergeCommonSuggestions
import com.bobot.ailauncher.data.snapshotFromPayloadJson
import com.bobot.ailauncher.data.visibleAiSuggestions
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.bobot.ailauncher.data.AppInfo
import com.bobot.ailauncher.data.CustomCategories
import com.bobot.ailauncher.data.AiAssistPackages
import com.bobot.ailauncher.data.AI_MAPPING_IN
import com.bobot.ailauncher.data.AI_MAPPING_OUT
import com.bobot.ailauncher.data.aiAppSourceLabel
import com.bobot.ailauncher.data.aiPageVisible
import com.bobot.ailauncher.data.isAiApp
import com.bobot.ailauncher.data.AppUsageTracker
import com.bobot.ailauncher.data.BadgeProbe
import com.bobot.ailauncher.data.BadgeStickyStore
import com.bobot.ailauncher.data.InstalledApps
import com.bobot.ailauncher.data.NotificationRepository
import com.bobot.ailauncher.data.UiPrefs
import com.bobot.ailauncher.ui.components.AppBadge
import com.bobot.ailauncher.ui.components.AppIconImage
import com.bobot.ailauncher.ui.glass.DockLightParams
import com.bobot.ailauncher.ui.glass.glassSurface
import com.bobot.ailauncher.ui.theme.AILauncherColors
import com.bobot.ailauncher.ui.theme.MotionTokens
import com.bobot.ailauncher.ui.theme.PetMotion
import com.bobot.ailauncher.ui.theme.systemGestureBottomPx
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.bobot.ailauncher.ui.island.IslandToasts

/**
 * 上拉 Dock（v0.14：手势签名纠正为「左滑=多，右滑=少」，横线手柄彻底去掉）。
 *
 * 状态机（全部离散档位，弹簧动画切换，不再连续拖动）：
 * - Hidden：什么都不显示
 * - D1：悬浮玻璃卡（iOS dock 式：左右 16dp、底部 16dp，严格居中），4 个常用大图标（56dp，卡内垂直居中）
 * - D2：同一张卡片，10 个小图标（2×5，46dp）；d1↔d2 内容 crossfade + scale
 * - D3：不透明整屏替换（App 底色），顶部常用横滑一行 + 全部应用 A-Z 列表 + 弧形 A-Z 导航
 *
 * 手势签名（全 App 统一，v0.14 纠正）：左滑 = 更多，右滑 = 更少
 * - D1 —面板上滑→ D2（2026-11-01，Bob 定：Dock 面板内部上下滑换档；
 *   横竖屏同语义）；D3 —右滑→ 记住的行数
 * - D2 —面板下滑→ D1（面板内部上下滑换档；横竖屏同语义）
 * - 上滑：隐藏→记住的行数（首页上滑）；D1/D2→D3（直接全屏）
 * - 下滑：D3→D2→D1（逐级收回）；点按卡片外部 → D2 收回 D1
 * - 2026-10-27 手势清理（Bob 12:20 确认）：Dock 面板长按、左右滑逻辑
 *   全部删除——长按面板不再出隐藏确认、D1 右滑不再出隐藏确认、
 *   D2 左滑不再进 D3（D3 只剩上滑进）；隐藏手势入口就此没有，
 *   已隐藏的 Dock 仍可由首页上滑叫回。
 * - 2026-12-16 分页（Bob 拍板）：把手变指示器，程序坞内容分页——
 *   第 1 页智能应用，左滑翻到 AI 应用页（超容量续页，AI 段金色），
 *   右滑回上一页；升档/降档与分页正交，当前页保持；没有 AI 应用
 *   时不分页、把手保持原单条。横竖屏同一套。
 */
enum class DockState { Hidden, D1, D2, D3 }

/**
 * 横屏程序坞右侧竖列几何（Bob 2026-12-13 确认方案）：只动横屏，竖屏原样。
 * D1 88×312dp（56 图标 + 左右各 16 内边距；4×56 + 3×16 间距 + 上下各 20）；
 * D2 136×318dp（2×46 + 12 列距 + 左右各 16；5×46 + 4×12 行距 + 上下各 20）。
 * 左区预留按 D2 算死 176dp（136 面板 + 24 间隙 + 16 end 边距，cutout 另加），
 * D1/D2 切换时左区不跳；hero 内容封顶 600dp（容器 664 = 600 + 左右各 32），
 * 卡片本体封顶 480dp（槽位 528 = 480 + 两侧各 24 SmartCardStackSideMargin；
 * 2026-12-15 Bob 真机判横屏卡太大，选定窄矮卡 480×160，宽在此封顶、
 * 高在 SmartCardLandscapeHeight）。
 */
internal val LandscapeDockD1PanelWidth = 88.dp
internal val LandscapeDockD2PanelWidth = 136.dp
internal const val LandscapeDockD1PanelHeightDp = 312f
internal const val LandscapeDockD2PanelHeightDp = 318f
internal const val LandscapeDockReserveDp = 176f
internal const val LandscapeCoverContentMaxWidthDp = 664f
internal const val LandscapeCardSlotMaxWidthDp = 528f

/** 横屏竖列顶边：与 hero 内容顶对齐（根顶距 max(16, 状态栏) + hero 顶距 12）。 */
internal fun landscapeDockTopDp(statusBarTopDp: Float): Float =
    maxOf(16f, statusBarTopDp) + 12f

/** 横屏竖列面板高：可用高不足时先压图标间距（见 gap 函数），图标不缩；
 *  面板高最低压到图标总高 + 上下内边距 40（间距为 0），再矮只能溢出——
 *  矩阵最紧横屏（高约 360dp）可用高约 316dp，不触这条底线。 */
internal fun landscapeDockPanelHeightDp(state: DockState, availableHeightDp: Float): Float {
    val desired = if (state == DockState.D2) LandscapeDockD2PanelHeightDp
        else LandscapeDockD1PanelHeightDp
    val icons = if (state == DockState.D2) 5 * 46f else 4 * 56f
    val minHeight = icons + 40f
    return minOf(desired, availableHeightDp).coerceAtLeast(minHeight)
}

/** 横屏竖列图标纵向间距：满高 D1 16dp / D2 12dp，高度不足时等比压到 0。 */
internal fun landscapeDockVerticalGapDp(state: DockState, panelHeightDp: Float): Float =
    if (state == DockState.D2) {
        ((panelHeightDp - 40f - 5 * 46f) / 4f).coerceIn(0f, 12f)
    } else {
        ((panelHeightDp - 40f - 4 * 56f) / 3f).coerceIn(0f, 16f)
    }

/** 横屏左区宽（容器已吃 displayCutout 两侧 inset）：扣死预留 176dp，
 *  内容封顶 664dp；与 Dock 档位无关，切换不跳。 */
internal fun landscapeCoverLeftWidthDp(containerWidthDp: Float): Float =
    minOf(containerWidthDp - LandscapeDockReserveDp, LandscapeCoverContentMaxWidthDp)
        .coerceAtLeast(0f)

/** 横屏卡片槽宽：左区内再封顶 528dp，卡片本体 = 528 − 2×24 = 480dp。 */
internal fun landscapeCardSlotWidthDp(containerWidthDp: Float): Float =
    minOf(landscapeCoverLeftWidthDp(containerWidthDp), LandscapeCardSlotMaxWidthDp)

/**
 * Dock 面板轮廓（2026-11-02，无宠物清理）：普通 28dp 圆角矩形。
 * 旧肩线（顶部中央拱、拱函数、弧形高光＋暖白内晕、点按弹性峰值）已随
 * 宠物一并删除，不再为面板顶缘留任何拱形或拱光影。
 */

/**
 * 说明页「建议」文案与行映射（Bob 2026-11-16 拍板 v6 重设计：建议不再
 * 单独成卡，直接嵌进各应用行右侧；灯泡页「常用应用」tab 标题行右建议按钮；
 * 「不想看的」静音行从这页拿掉——只删页面展示，底层静音功能不动）：
 * 纯函数/常量，JVM 单测锁死。仓库没有 Compose UI 测试 harness；
 * 区段排布靠代码结构——建议按钮在标题行、建议动作在各应用行右侧——
 * + 真机验收。类别名只改展示，SuggestionKind 键名、持久化、反馈
 * JSONL 原样不动。待采纳的固定/取消固定建议没有「知道了」按钮
 * （按稿子做）：用户不采纳就留着，下一次分析刷新时替换。
 */

/** 分析按钮文案（纯函数，JVM 单测锁死）：按钮要说出点了能得到什么
 * （哪个值得固定、哪个可以拿下去），不说机制——「分析」是机制，
 * 不是结果。进行中状态不动。 */
fun suggestionAnalyzeButtonText(analyzing: Boolean): String =
    if (analyzing) "正在分析，稍等一下" else "看看固定哪个、拿下哪个"

/**
 * 分析失败文案（大白话，JVM 单测锁死）：每种原因各一句话，用户一看就
 * 知道是哪一步出了问题、该怎么办；不写实现术语、不出现 HTTP 状态码数字。
 */
fun analysisFailureText(failure: AnalysisFailure): String = when (failure) {
    AnalysisFailure.Network -> "没连上，检查一下网络再点一次"
    AnalysisFailure.Unauthorized -> "大模型 Key 不对，去设置里重新填一下"
    AnalysisFailure.InsufficientBalance -> "大模型余额不足，充一点再试"
    AnalysisFailure.RateLimited -> "调用太频繁，稍后再试"
    AnalysisFailure.Generic -> "这次没分析出来，稍后再试"
    AnalysisFailure.ParseFailed -> "模型没回有效结果，稍后再试"
    AnalysisFailure.VerifiedEmpty -> "模型给的建议对不上你的使用记录，稍后再试"
    AnalysisFailure.NoKey -> "去设置里填好大模型 Key 再试"
}

/**
 * 说明行金色入口文案（纯函数，JVM 单测锁死）：两页统一
 * 「智能整理建议 ›」同名同位，入口常在（无 Key 也在，
 * 规则建议照常给）；展开态「收起建议」。点开在说明行
 * 下方页内展开建议区、再点收起，列表下移不跳走。
 */
fun smartSuggestEntryText(expanded: Boolean): String =
    if (expanded) "收起建议" else "智能整理建议 ›"

/** 建议区右上角来源小字（纯函数）：无 Key 只讲本机规则，
 * 有 Key 讲规则 + 大模型，分析中讲正在补充。 */
fun smartSuggestSourceTag(hasLlmKey: Boolean, analyzing: Boolean): String =
    when {
        analyzing -> "大模型正在补充…"
        hasLlmKey -> "规则 + 大模型"
        else -> "本机规则"
    }

/** 建议区空态一句（纯函数）：无建议展开不空白。 */
fun smartSuggestEmptyText(aiTab: Boolean): String =
    if (aiTab) "暂时没发现漏掉的 AI 应用" else "暂时没什么要整理的，排得挺好"

/** 无 Key 时建议区底部一行说明（纯函数）：配大模型更好，
 * 旁边「去设置 ›」入口（调用方渲染）。 */
const val SMART_SUGGEST_NO_KEY_HINT = "配上大模型，建议会更懂你的习惯"

/**
 * 底部 tab 悬浮胶囊几何（Bob 2026-12-17 选 B 只留 tab
 * 浮动）：说明上移到标题下方，底部只剩 tab 胶囊（高
 * 64dp、左右留边、全圆角、轻阴影），去渐变带、去一体
 * 底栏容器——渐变带半盖一行应用太奇怪。列表底部留白按
 * 胶囊高预留，最后一行能完整滚出胶囊上方，行不半盖；
 * 无 AI tab 时底部无胶囊、留白为零。纯函数单测锁死。
 */
const val BULB_TAB_CAPSULE_HEIGHT_DP = 64

fun bulbBottomBarOverlayHeightDp(showTabs: Boolean): Int =
    if (showTabs) BULB_TAB_CAPSULE_HEIGHT_DP else 0

/**
 * tab 胶囊随滚动收起判定（Bob 2026-12-17 换方向：往上滑
 * 列表 tab 胶囊向下收起，往下回滑或滚到顶部滑回）。滚动位移
 * 同向累计，累计超过阈值才切换，避免手指抖动反复收放；
 * 反向滑动先抵消累计。deltaPx>0 为列表内容上移（scroll
 * value 增大）。返回（是否收起，新的累计位移）。纯函数
 * 单测锁死，阈值 48dp（调用方换算 px）。
 */
const val BULB_BOTTOM_BAR_HIDE_THRESHOLD_DP = 48

fun bulbBottomBarHiddenAfterScroll(
    currentHidden: Boolean,
    accumulatedDeltaPx: Float,
    deltaPx: Float,
    scrollValuePx: Int,
    thresholdPx: Float
): Pair<Boolean, Float> {
    if (scrollValuePx <= 0) return false to 0f
    val accumulated = accumulatedDeltaPx + deltaPx
    return when {
        !currentHidden && accumulated > thresholdPx -> true to 0f
        currentHidden && accumulated < -thresholdPx -> false to 0f
        else -> currentHidden to accumulated
    }
}

/** 应用行右侧的建议动作（纯函数）：决定该行右侧放什么。 */
enum class RowSuggestionAction {
    /** 无建议：右侧留空。 */
    NONE,
    /** 待采纳的固定建议：图钉加金色光晕突出，点图钉即固定。 */
    PIN_ADOPT,
    /** 待采纳的取消固定建议：文字动作「取消固定」。 */
    UNPIN_ADOPT,
    /** 待处理的习惯提醒：文字按钮「知道了」。 */
    OBSERVE_ACK,
}

/** 行右侧动作判定（纯函数）：按建议种类与状态。 */
fun rowSuggestionAction(suggestion: DockSuggestion?): RowSuggestionAction = when {
    suggestion == null -> RowSuggestionAction.NONE
    // 已采纳不再出「✓ 已采纳 + 撤销」（Bob 2026-12-17：多此
    // 一举）：固定状态只靠图钉呈现，点图钉取消即撤销；采纳
    // 记录/反馈逻辑保留在 store，只删 UI 呈现。
    suggestion.state == SuggestionState.APPLIED -> RowSuggestionAction.NONE
    suggestion.kind == SuggestionKind.PIN -> RowSuggestionAction.PIN_ADOPT
    suggestion.kind == SuggestionKind.UNPIN -> RowSuggestionAction.UNPIN_ADOPT
    else -> RowSuggestionAction.OBSERVE_ACK
}

/**
 * 行内动作按钮文案（纯函数）：按钮直接写动作本身，不用笼统的「采纳」
 * （行里没有建议标题可对照，「采纳」不知道采纳什么）。
 */
fun rowAdoptButtonText(kind: SuggestionKind): String = when (kind) {
    // 固定/取消固定不再出文字动作（Bob 2026-12-17：不要用
    // 「固定到程序坞上」这几个字，想要突出就给图钉加光晕）；
    // 这里只剩习惯提醒的文字按钮，固定两档返回空串不呈现。
    SuggestionKind.PIN, SuggestionKind.UNPIN -> ""
    SuggestionKind.OBSERVE -> "知道了"
}

/**
 * 建议文案清洗（纯函数）：理由/标题里「可固定到Dock」
 * 「固定到程序坞上」这类尾巴删掉（Bob 2026-12-17 不要这
 * 几个字，突出靠图钉光晕不靠文字）。按逗号/句号切分句，
 * 含固定指向词的分句整段去掉，其余原样拼回；全删光时
 * 返回空串由调用方兜底。
 */
fun cleanSuggestionText(text: String): String {
    val banned = listOf(
        "固定到", "可固定", "值得固定", "建议固定", "固定下来",
        "固定在程序坞", "固定在Dock", "固定在 dock"
    )
    val kept = text.split('，', ',', '。', '；', ';')
        .map { it.trim() }
        .filter { it.isNotEmpty() && banned.none { b -> b in it } }
    return kept.joinToString("，")
}

/**
 * 行第二行文案（纯函数）：有建议的行写建议的理由（建议为什么提出来），
 * 没建议的行写原来的 dockReason；每行只留一行灰字，不并列两行。
 */
fun rowSecondLine(suggestion: DockSuggestion?, dockReason: String): String =
    suggestion?.body?.let { cleanSuggestionText(it).ifEmpty { dockReason } }
        ?: dockReason

/**
 * 建议分流行（纯函数）：包名对得上的建议落到该应用行；对不上的放末尾
 * 兜底行——空包名（OBSERVE 可能没写包）、行外包名（快照里有但不在
 * top10）、同包第二条建议——保证每条建议都看得见，不静默丢掉。
 */
fun splitSuggestionsForRows(
    suggestions: List<DockSuggestion>,
    top10Pkgs: List<String>,
): Pair<Map<String, DockSuggestion>, List<DockSuggestion>> {
    val mapped = mutableMapOf<String, DockSuggestion>()
    val unmapped = mutableListOf<DockSuggestion>()
    for (s in suggestions) {
        val pkg = s.action.pkg
        if (pkg.isNotBlank() && pkg in top10Pkgs && pkg !in mapped) {
            mapped[pkg] = s
        } else {
            unmapped += s
        }
    }
    return mapped to unmapped
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PullUpDock(
    state: DockState,
    onStateChange: (DockState) -> Unit,
    onD3SwipeRight: () -> Unit,
    onOpenSettings: () -> Unit,
    // v0.68.169（盲操扇形找回）：Dock 视觉单元（面板）精确 bounds
    // ——供 MainScreen→HomeScreen 盲操手势仲裁。374 批误用 PullUpDock 外层
    // modifier 的 onGloballyPositioned，其根为 fillMaxSize，捕获的是整屏
    // 矩形，致所有主页手势都被判为 Dock 区内、扇形全屏失效。本回调挂在
    // 单元 Box 自身上报真实单元矩形；内容卸载（D3／意图态）时经
    // DisposableEffect 报 null。
    onDockUnitBoundsChange: (androidx.compose.ui.geometry.Rect?) -> Unit = {},
    // Home 意图复位信号（MainScreen 的 HomeRequest 序号；0 为初始值、不动作）：
    // 收到时关掉「为什么」底 sheet，与 Launcher3 onNewIntent 的
    // closeOpenViews 同口径。
    homeResetSignal: Long = 0L,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val onStateChangeState = rememberUpdatedState(onStateChange)
    val onD3SwipeRightState = rememberUpdatedState(onD3SwipeRight)
    // v0.68.169：单元 bounds 回调最新态（DisposableEffect(Unit) 不重启，
    // 卸载时报 null 须调最新回调，不读首帧闭包）。
    val onDockUnitBoundsChangeLatest by rememberUpdatedState(onDockUnitBoundsChange)

    // v0.68.95（F-03）：清单改挂 AppCatalog 仓库快照——此前无 key 的 remember{}
    // 进程内只算一次，新装应用永不进 Dock、卸载的点开只剩 toast。现与 .88 同源：
    // InstalledApps.epoch 变化即触发后台重建，快照到了自动换表（IO 构建，
    // 组合期只读）。快照未就绪时为空表，构建完成即补上（与意图层懒建同口径）。
    val installedEpoch by InstalledApps.epoch.collectAsState()
    LaunchedEffect(installedEpoch) { AppCatalog.ensure(context) }
    val catalog by AppCatalog.snapshot.collectAsState()
    val allApps = remember(catalog) {
        catalog?.apps?.filter { it.packageName != context.packageName } ?: emptyList()
    }
    var usageTick by remember { mutableIntStateOf(0) }
    // 智能 v3：idea 图标点按先刷新排序（whyTick 进 top10 的 key，点按时
    // Dock 按当前钟点重算一次），再开说明页——说明的原因与显示的顺序同源。
    var whyTick by remember { mutableIntStateOf(0) }
    var showWhySheet by remember { mutableStateOf(false) }
    // 灯泡页进入来源（Bob 2026-12-17）：决定默认停哪个 tab，
    // 每次点灯泡时写入，不记上次切换。
    var bulbSheetSource by remember { mutableStateOf(BulbSheetSource.INSIGHT) }
    // v0.20：智能排序开关（设置页可关）；key 里带上开关值，切换后返回即生效
    val smartSort = UiPrefs.getDockSmartSort(context)
    // v0.35.0：用户置顶——排最前（按用户自定义顺序），后面用智能排序补齐并去重
    val dockTick by UiPrefs.dockTick.collectAsState()
    val pinnedPkgs = remember(dockTick) { UiPrefs.getDockPinned(context) }
    val top10 = remember(allApps, usageTick, smartSort, dockTick, whyTick) {
        val pinned = pinnedPkgs.mapNotNull { pkg -> allApps.find { it.packageName == pkg } }
        val rest = AppUsageTracker.topApps(
            context,
            allApps.filter { it.packageName !in pinnedPkgs },
            10,
            smartSort
        )
        (pinned + rest).take(10)
    }
    val top4 = remember(top10) { top10.take(4) }

    // 程序坞分页（Bob 2026-12-16）：第 1 页智能应用，其后 AI 应用页。
    // AI 应用靠包名名单自动识别（AiApps），长按增删例外走
    // CustomCategories mapping；排序按使用频率复用程序坞衰减分，
    // 常驻智能页的 AI 应用在 AI 页照常出现，不去重。
    val aiMappingTick by CustomCategories.mappingTick.collectAsState()
    val aiApps = remember(allApps, aiMappingTick, usageTick) {
        val mapping = CustomCategories.getMapping(context)
        // 助手意图自动识别（Bob 2026-12-16）：名单外声明助手意图的
        // 应用也进 AI 页；查询按装卸代次缓存，失败回落纯名单。
        val assistPackages = AiAssistPackages.get(context)
        AppUsageTracker.rankByDockScore(
            context,
            allApps.filter { isAiApp(it.packageName, mapping, assistPackages) }
        )
    }
    // 分页状态：当前页 + 跟手位移（相对当前页的横移，吸附后归零）。
    // 用显式 State 对象持有，手势闭包读最新值不吃陈旧快照（463 教训）。
    val dockPageState = remember { mutableIntStateOf(0) }
    // 长按菜单唯一目标（包名+页号+档位，见 DockPopupTarget）：同一
    // 应用在智能页与 AI 页各有一个图标实例，只记应用会两处同时
    // 展开菜单叠出两个（Bob 2026-12-16 真机截图）。
    var popupTarget by remember { mutableStateOf<DockPopupTarget?>(null) }
    // 翻页/换档即关菜单：不残留、不串页（锚点随页移走，留着只会错位）。
    LaunchedEffect(state, dockPageState.intValue) {
        popupTarget = null
    }
    val pagerWidthPxState = remember { mutableFloatStateOf(0f) }
    val pagerDragDelta = remember { Animatable(0f) }
    val pagerScope = rememberCoroutineScope()
    val pagerJobRef = remember { mutableStateOf<Job?>(null) }
    // 分页档位只认 D1/D2：进 D3/隐藏时保持退出前档位算页数，
    // 当前页不因档位外状态被钳掉（升档/降档当前页保持同理）。
    var lastPagingTier by remember { mutableStateOf(DockState.D1) }
    SideEffect {
        if (state == DockState.D1 || state == DockState.D2) lastPagingTier = state
    }
    val pagingTier =
        if (state == DockState.D1 || state == DockState.D2) state else lastPagingTier
    // AI 应用页出现条件（Bob 2026-12-17 定版）：AI 应用总数大于
    // 其中已固定在程序坞上的数量才分页；全部已固定/一个都没有
    // 时不分页、把手单条，灯泡页也不出 AI tab。固定位变化走
    // dockTick、标记变化走 mappingTick，条件实时重算；当前停在
    // AI 页而条件消失时下面 pageCount 钳制安全回智能页。
    val aiPageShown = aiPageVisible(aiApps.map { it.packageName }, pinnedPkgs)
    val pageCount = if (aiPageShown) {
        dockPageCount(aiApps.size, dockPageCapacity(pagingTier == DockState.D2))
    } else 1
    val pageCountState = rememberUpdatedState(pageCount)
    // 页数变少（升档容量变大/AI 应用被移出）时当前页落回最后一页。
    LaunchedEffect(pageCount) {
        if (dockPageState.intValue > pageCount - 1) {
            dockPageState.intValue = (pageCount - 1).coerceAtLeast(0)
        }
    }
    // Home 意图复位：关掉「为什么」底 sheet，程序坞回到智能页。
    LaunchedEffect(homeResetSignal) {
        if (homeResetSignal != 0L) {
            showWhySheet = false
            popupTarget = null
            pagerJobRef.value?.cancel()
            dockPageState.intValue = 0
            pagerDragDelta.snapTo(0f)
        }
    }
    // AI 页首次存在时一次左右探暗示可滑（内容左移约 24dp 露下一页边
    // 再回，只做一次、不写文字提示；用户一拖就取消，标记先落盘防重播）。
    LaunchedEffect(aiPageShown, state, catalog) {
        if (!aiPageShown || catalog == null) return@LaunchedEffect
        if (state != DockState.D1 && state != DockState.D2) return@LaunchedEffect
        if (dockPageState.intValue != 0) return@LaunchedEffect
        if (UiPrefs.hasShownDockAiPeek(context)) return@LaunchedEffect
        UiPrefs.setDockAiPeekShown(context)
        delay(700)
        if (dockPageState.intValue != 0) return@LaunchedEffect
        val peekPx = with(density) { 24.dp.toPx() }
        val job = pagerScope.launch {
            pagerDragDelta.animateTo(
                -peekPx,
                spring(dampingRatio = 1f, stiffness = 300f)
            )
            delay(180)
            pagerDragDelta.animateTo(
                0f,
                spring(dampingRatio = 1f, stiffness = 300f)
            )
        }
        pagerJobRef.value = job
    }

    // 422（Bob 2026-11-04）：idea 灯泡按洞察出现——常规时隐藏，仅当
    // 智能尾巴出现“新面孔＋有数据理由”时才出现。tail 取 Dock 渲染的
    // 同一份 top10 去掉固定位（固定位变动不触发）；D1/D2 共用同一 tail
    // 与 seenTail（不按档位分，避免切档误触发）。
    val insightTail = remember(top10, pinnedPkgs) {
        top10.filter { it.packageName !in pinnedPkgs }.map { it.packageName }
    }
    // 本地态与持久化镜像（只写 prefs 不触发重组，故点按／建基线时双写）。
    var insightSeenTail by remember { mutableStateOf(UiPrefs.getInsightSeenTail(context)) }
    // 首次运行（seenTail 为 null）静默把当前 tail 存下建基线、不显示（不追认）。
    LaunchedEffect(insightTail) {
        if (insightSeenTail == null) {
            UiPrefs.setInsightSeenTail(context, insightTail)
            insightSeenTail = insightTail
        }
    }
    // 可见条件：seenTail 已存在，且 tail 里有 seenTail 没有的包，且该包有
    // 数据理由（复用说明页的理由判定：时段聚合 ≥3，或转移占主导
    // （[transferDominant]：≥5 且占比 ≥0.6，沿用说明页的 prevRecent 门，
    // 避免点开却是 fallback），或近 7 天窗口计数 >0；全是 fallback
    // “暂无你的使用记录”或“最近没怎么开”/“以前常开”的不算洞察）。
    val insightVisible = remember(insightTail, insightSeenTail) {
        val seen = insightSeenTail
        if (seen == null) {
            false
        } else {
            val seenSet = seen.toSet()
            val (dow, hour) = AppUsageTracker.currentDowHour()
            val (prevPkg, prevTime) = AppUsageTracker.prevLaunch(context)
            val prevRecent = prevPkg.isNotEmpty() &&
                System.currentTimeMillis() - prevTime <= 10 * 60 * 1000
            insightTail.any { pkg ->
                pkg !in seenSet && (
                    AppUsageTracker.hwDayTypeCount(context, pkg, dow, hour) >= 3 ||
                    (prevRecent && AppUsageTracker.transferDominant(
                        AppUsageTracker.transferCount(context, prevPkg, pkg),
                        AppUsageTracker.totalCount(context, pkg)
                    )) ||
                    AppUsageTracker.recentCount(context, pkg) > 0
                )
            }
        }
    }

    // 图标点按涟漪用协程域。
    val rippleScope = rememberCoroutineScope()
    // D1/D2 换档（2026-11-01，Bob 定）：Dock 面板内部上下滑直接切换，
    // 档位切换走 AnimatedContent crossfade + scale。
    // 涟漪定位：图标窗口中心（包名 → Offset）与面板窗口原点/宽。
    val dockIconCenters = remember { mutableStateMapOf<String, Offset>() }
    var dockPanelOrigin by remember { mutableStateOf(Offset.Zero) }
    var dockPanelWidthPx by remember { mutableFloatStateOf(0f) }
    var rippleCenter by remember { mutableStateOf<Offset?>(null) }
    val rippleAnim = remember { Animatable(0f) }

    fun launchApp(app: AppInfo) {
        AppUsageTracker.recordLaunch(context, app.packageName)
        usageTick++
        // 图标点按涟漪（fire-and-forget，不阻塞应用启动）。
        val iconCenter = dockIconCenters[app.packageName]
        if (iconCenter != null && dockPanelWidthPx > 0f) {
            rippleCenter = iconCenter - dockPanelOrigin
            rippleScope.launch {
                rippleAnim.snapTo(0f)
                rippleAnim.animateTo(1f, tween(MotionTokens.Medium, easing = FastOutSlowInEasing))
            }
        }
        try {
            val intent = context.packageManager
                .getLaunchIntentForPackage(app.packageName)
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            if (intent != null) {
                context.startActivity(intent)
                // 角标粘性数（Bob 2026-11-08）：在我们桌面里点图标启动应用 = 去读消息了，
                // 成功打开才清掉该包粘性数；打开失败不清。
                // 探针数同款清掉（Bob 2026-11-09 12:20 ①：启动=去读消息了）。
                BadgeStickyStore.clearForPackage(context, app.packageName)
                BadgeProbe.clearForPackage(context, app.packageName)
            } else IslandToasts.show("「${app.label}」现在打不开，稍后再试试吧")
        } catch (_: Exception) {
            IslandToasts.show("「${app.label}」现在打不开，稍后再试试吧")
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // v0.68.73（Bob）：横屏时 Dock 收拢，不横贯全屏
        val isLandscapeDock = maxWidth > maxHeight
        // 横屏 Dock 右锚定（2026-10-27）：右边缘让 cutoutRight（CUTOUT_SPEC
        // 规则 3，读 live inset、不写死数值；无挖孔时为 0，12dp 设计边距
        // 不变；旋转后挖孔换边，inset 跟着换，两向都清）。
        val cutoutRightDp = with(density) {
            WindowInsets.displayCutout.getRight(density, LayoutDirection.Ltr).toDp()
        }
        // 横屏竖列（Bob 2026-12-13）：顶与 hero 内容顶对齐，底至少留 16dp；
        // 可用高不足时面板高先压图标间距（图标不缩）。D1↔D2 只变宽（右缘
        // 钉住向左长）+ 高度微调 312↔318，形变走临界阻尼弹簧，只动面板
        // 与图标，左区预留算死、卡片/hero 不动（动画原则）。
        val containerHeightDp = maxHeight.value
        val landscapeTopDp = landscapeDockTopDp(
            with(density) { WindowInsets.statusBars.getTop(density).toDp().value }
        )
        // 几何档位只认 D1/D2：进 D3/隐藏时保持退出前档位几何，
        // 滑出过程不顺带变宽（只动必须动的东西）。
        var lastLandscapeTier by remember { mutableStateOf(DockState.D1) }
        val landscapeTier =
            if (state == DockState.D1 || state == DockState.D2) state
            else lastLandscapeTier
        SideEffect {
            if (state == DockState.D1 || state == DockState.D2) {
                lastLandscapeTier = state
            }
        }
        val landscapePanelHeightDp = landscapeDockPanelHeightDp(
            landscapeTier,
            containerHeightDp - landscapeTopDp - 16f
        )
        val landscapePanelWidth by animateDpAsState(
            targetValue = if (landscapeTier == DockState.D2) LandscapeDockD2PanelWidth
                else LandscapeDockD1PanelWidth,
            animationSpec = spring(dampingRatio = 1f, stiffness = 1200f),
            label = "landscapeDockWidth"
        )
        val landscapePanelHeight by animateDpAsState(
            targetValue = landscapePanelHeightDp.dp,
            animationSpec = spring(dampingRatio = 1f, stiffness = 1200f),
            label = "landscapeDockHeight"
        )
        val landscapeVerticalGap = landscapeDockVerticalGapDp(
            landscapeTier, landscapePanelHeightDp
        ).dp
        // v0.68.99：输入态已随意图清理（Bob 2026-11-08 23:38）删除——卡片只按
        // Dock 状态显隐，不再为意图胶囊让位。
        val cardVisible = (state == DockState.D1 || state == DockState.D2)
        // 冷启动闪修（Bob 2026-11-14 00:03 实拍）：清单快照未到时 Dock 不画——
        // 首帧空玻璃 + 图标晚到补上就是“闪一下然后撑大”。快照一到才一次画全，
        // 首次出现只淡入（不走滑入，滑入读作又一次弹出）；此后档位切换仍走原滑入＋淡入。
        // 快照只在首建时为 null，重建是换值不断流，故门只挡冷启动首帧，不闪重建。
        var dockEnteredOnce by remember { mutableStateOf(false) }
        LaunchedEffect(catalog) {
            if (catalog != null) dockEnteredOnce = true
        }
        // v0.27.4：删除全屏"点按外部收起"层（Bob：它挡住了主页非 Dock 区上滑，导致 D2→D1）
        // D2→D1 改由面板下滑手势触发
        // 点外关闭层（2026-10-26 入口子项，仅清单打开时存在，与 v0.27.4
        // 删除的常驻层不同）：透明全屏 Box，画在 D1/D2 盒之下、简报之上——

        // ---- D1/D2 悬浮图标（无卡片，v0.27.1 去底） ----
        // 横屏（Bob 2026-12-13）：程序坞改右侧竖列，顶与 hero 对齐、卡片占左；
        // 竖屏仍底部居中，一字不动。
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            AnimatedVisibility(
                visible = cardVisible && catalog != null,
                modifier = Modifier
                    .align(
                        if (isLandscapeDock) Alignment.TopEnd else Alignment.BottomCenter
                    )
                    // 横屏右锚定：end 边距 16dp + live cutoutRight（挖孔在右时
                    // 竖列不顶挖孔区，旋转换边 inset 跟着换，两向都清）；
                    // 顶距与 hero 内容顶对齐（状态栏显式处理，不写死数值）。
                    .let {
                        if (isLandscapeDock) it.padding(
                            top = landscapeTopDp.dp,
                            end = 16.dp + cutoutRightDp
                        ) else it
                    },
                // 意图清理（Bob 2026-11-08 23:38）：聚焦切换的 fade-only 分支
                // 已随意图输入态删除——进出场一律按方向走原滑动＋淡入淡出。
                enter = if (!dockEnteredOnce) {
                    // 冷启动首次出现：只淡入，不滑入。
                    fadeIn(
                        tween(PetMotion.FadeHandoff, easing = MotionTokens.Easing)
                    )
                } else if (isLandscapeDock) {
                    // 横屏竖列从右边缘滑入（只动面板本身）。
                    slideIn(
                        initialOffset = { IntOffset(it.width, 0) },
                        animationSpec = PetMotion.DockEnter
                    ) + fadeIn(
                        tween(PetMotion.FadeHandoff, easing = MotionTokens.Easing)
                    )
                } else {
                    slideInVertically(
                        animationSpec = PetMotion.DockEnter
                    ) { it } + fadeIn(
                        tween(PetMotion.FadeHandoff, easing = MotionTokens.Easing)
                    )
                },
                exit = if (isLandscapeDock) {
                    // 横屏竖列向右边缘滑出。
                    slideOut(
                        targetOffset = { IntOffset(it.width, 0) },
                        animationSpec = PetMotion.DockExit
                    ) + fadeOut(
                        tween(PetMotion.FadeQuick, easing = MotionTokens.Easing)
                    )
                } else {
                    slideOutVertically(
                        animationSpec = PetMotion.DockExit
                    ) { it } + fadeOut(
                        tween(PetMotion.FadeQuick, easing = MotionTokens.Easing)
                    )
                },
                label = "dockCard"
            ) {
                val vThreshPx = with(density) { 72.dp.toPx() }
                // v0.16.1：底部系统手势区高度（导航条/手势区），落在该区域内的拖拽起点不抢——
                // 让系统处理底部左右滑（切最近应用）、底部上滑（回桌面/最近任务）
                val sysGestureBottomPx = systemGestureBottomPx()  // 批B ⑧：收口到 Insets helper（原内联读 WindowInsets.systemGestures）
                // 横屏竖列底边到屏底的实际距离（顶锚定，底距随屏高变）：
                // 系统手势区避让按实际值算，面板没伸进手势区就不拦拖拽。
                val dockBottomPadPx = with(density) {
                    if (isLandscapeDock) {
                        (containerHeightDp - landscapeTopDp - landscapePanelHeightDp)
                            .coerceAtLeast(0f).dp.toPx()
                    } else 16.dp.toPx()
                }
                // v0.27.1：去底（Bob 选一）——图标直接浮在壁纸上，无卡片无阴影
                // v0.68.58（Bob）：Dock 默认无背景——按压时才显示圆角底（触摸反馈）
                val dockPressSource = remember { MutableInteractionSource() }
                val dockPressed by dockPressSource.collectIsPressedAsState()
                val dockBgAlpha by animateFloatAsState(
                    targetValue = if (dockPressed) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = com.bobot.ailauncher.ui.theme.MotionTokens.Fast,
                        easing = com.bobot.ailauncher.ui.theme.MotionTokens.Easing
                    ),
                    label = "dockBg"
                )
                // 400 Dock 不显示修复：面板高度不再由内层实测回写。
                // 399 的外层 Box 高 = 内层 Column 实测高，Column 高又由
                // AnimatedContent 内容决定——首帧目录未到、动效在途或
                // 实测回调丢一帧时，面板高可以被写成一个远小于内容的
                // 值，面板被压扁到看不见，之后也没有回写把它拉回来。
                // 改成档位定高。401 修正 400 的算错：400 只算了行与外层
                // 底边距，漏了 AnimatedContent 内层 Column 的上下内边距
                // 32dp，面板比内容矮 32dp，内容贴底、顶部空一截。
                // 逐项重算：D1 = 内层上下 32 + 行（图标 56 + 上下 32）+
                // 外层底边距 16 = 136dp；D2 = 内层上下 32 + 网格（上下
                // 32 + 两行 92 + 间距 12）+ 外层底边距 16 = 184dp。
                // 面板就是普通 28dp 圆角矩形，高度不再含肩线 rise。
                // 竖屏档位定高不变；横屏竖列高走 landscapePanelHeight（形变动画）。
                val dockPanelHeight = if (state == DockState.D2) 184.dp else 136.dp
                // 普通 28dp 圆角（clip 与玻璃共用同一形状，不再有肩线轮廓）。
                val dockShape = RoundedCornerShape(28.dp)
                // AI 页暖 tint 色（组合期取，draw 阶段只读快照）
                val aiTintColor = AILauncherColors.current.AccentSoft
                Box(
                    modifier = Modifier
                        .let {
                            if (isLandscapeDock) it
                                .width(landscapePanelWidth)
                                .height(landscapePanelHeight)
                            else it.fillMaxWidth().height(dockPanelHeight)
                        }
                        // v0.68.169：单元真实矩形上报仲裁（面板单元，
                        // 非外层 fillMaxSize 根的整屏矩形）。
                        .onGloballyPositioned { onDockUnitBoundsChangeLatest(it.boundsInRoot()) }
                ) {
                // 单元卸载（D3／意图态卡片让位）时报 null，仲裁不再拿
                // stale 矩形拦背景手势。
                DisposableEffect(Unit) {
                    onDispose { onDockUnitBoundsChangeLatest(null) }
                }
                // 424：玻璃盒（原 Column 改为 Box，承接其全部修饰；灯泡移入盒内，见下）
                Box(
                    modifier = Modifier
                        // v0.68.97（布局普查批）：冒烟几何断言锚点（Dock 面板整体）
                        .testTag("dock_panel")
                        .align(
                            if (isLandscapeDock) Alignment.TopEnd
                            else Alignment.BottomCenter
                        )
                        // 横屏竖列：玻璃面即面板本体 88/136dp 宽（形变动画），
                        // 内边距在内容层（左右各 16、上下各 20），本层不加
                        // padding；竖屏 fillMaxWidth + 左右/底 16dp 口径不动。
                        .let {
                            if (isLandscapeDock) it
                                .width(landscapePanelWidth)
                                .height(landscapePanelHeight)
                            else it.fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                        }
                        .onGloballyPositioned { coords ->
                            dockPanelOrigin = coords.positionInWindow()
                            dockPanelWidthPx = coords.size.width.toFloat()
                        }
                        .clip(dockShape)
                        // 玻璃试点批：Dock 强玻璃（AGSL 折射+模糊增色，只换材质不改尺寸/位置）。
                        // 400 Dock 不显示修复：fallback 不再乘 dockBgAlpha。
                        // 旧口径是“默认全透明、按压时才 55%”，玻璃背景源一旦
                        // 不可用（省电/低电/桌面不可见降级），面板就全透明，
                        // 只剩图标——图标再因亮壁纸或目录未到而看不见时，
                        // 整个 Dock 就像不存在。fallback 改为常驻 GlassCard
                        // 55%，按压 boost 仍走 dockBgAlpha，玻璃可用时观感不变。
                        // 玻璃裁剪沿 28dp 圆角轮廓走（shape 参数，共享玻璃参数不动）。
                        .glassSurface(
                            kind = com.bobot.ailauncher.ui.glass.GlassSurfaceKind.STRONG,
                            cornerRadius = 28.dp,
                            tintColor = AILauncherColors.current.Card,
                            fallbackColor = AILauncherColors.current.GlassCard.copy(alpha = 0.55f),
                            tintBoost = dockBgAlpha,
                            shape = dockShape,
                            // 玻璃质感 v2：Dock 专用光影（对角明暗 + 高光面 +
                            // 左下出口 + 沉底暖核 + 方向性亮带）；其他玻璃面
                            // 不传此参数、一字不动。
                            dockLight = DockLightParams(),
                            // 玻璃边框效果不要（Bob 2026-10-25 22:31）：跳过全部
                            // 轮廓描边（暗描边＋方向性亮带＋1dp 顶部亮边），
                            // 仅 Dock 面板；意图卡片等其他玻璃面一字不动。
                            noRim = true,
                            // 均匀玻璃（Bob 2026-11-30：Dock 左下底部约 1mm 细带）：
                            // 跳过 AGSL 锐利层，整面只剩模糊层＋叠色＋dockLight。
                            // 细带归因史（第六十二批查明后订正）：589 称锐利层、
                            // 590 称壁纸锐边、591 称驱动丢模糊，三轮都错——
                            // Bob 2026-12-05 实测换任何壁纸细带都在同样位置；
                            // 真因是左下出口光绘制矩形被 scaleY 变换切底
                            // （底边只到 0.955H），已在 Glass.kt 改用逆变换
                            // 包围盒（GlassPolicy.dockExitLightDrawRect）。
                            // 均匀玻璃保留（锐利层本就不该画）；折射／镜面随
                            // 锐利层一起拿掉，对角／高光／出口／暖核保留。
                            uniformGlass = true
                        )
                        // 图标中心涟漪（内容之上、细白圈、不盖字形）。
                        .drawWithContent {
                            // AI 页身份（2026-12-16 分页）：玻璃极淡暖金
                            // tint，整坞微暖；进度随翻页位移插值，智能页
                            // 为 0。画在玻璃之上、内容之下（draw 阶段读
                            // 位移，不触发重组）。
                            val aiTintProgress = dockAiProgress(
                                dockPagerOffsetPx(
                                    dockPageState.intValue,
                                    pagerWidthPxState.floatValue,
                                    pagerDragDelta.value
                                ),
                                pagerWidthPxState.floatValue
                            )
                            if (aiTintProgress > 0f) {
                                drawRect(
                                    color = aiTintColor
                                        .copy(alpha = 0.5f * aiTintProgress)
                                )
                            }
                            drawContent()
                            val c = rippleCenter
                            val p = rippleAnim.value
                            if (c != null && p > 0f && p < 1f) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.75f * (1f - p)),
                                    radius = 40.dp.toPx() * p,
                                    center = c,
                                    style = Stroke(width = 1.5.dp.toPx())
                                )
                            }
                        }
                        .combinedClickable(
                            interactionSource = dockPressSource,
                            indication = null,  // 用背景显隐做反馈，不要水波纹
                            // 面板空白点按：无动作（图标点按是子节点 clickable，不走这里）。
                            onClick = { }
                        )
                        .pointerInput(state, sysGestureBottomPx, dockBottomPadPx) {
                            var accumX = 0f
                            var accumY = 0f
                            var fired = false
                            var inSysGestureZone = false
                            // 轴向锁定（2026-12-16 分页）：先判方向再认领——
                            // 横向归分页跟手，纵向归升档/降档，斜滑不打架；
                            // 图标点按/长按在位移过 slop 前不被吃掉（拖动
                            // 认领后点击自然取消，与原纵向拖动同口径）。
                            var axis = 0 // 0 未定 / 1 纵向 / 2 横向
                            var startDelta = 0f
                            val axisSlopPx = 12.dp.toPx()
                            val horizontalAxisSlopPx = 8.dp.toPx()
                            val pageDragThresholdPx = 48.dp.toPx()
                            // 横甩速度采样（最近 120ms 的位移/时间）
                            val samples = mutableListOf<Pair<Long, Float>>()
                            fun settlePaging(totalDragX: Float, velocityX: Float) {
                                val width = pagerWidthPxState.floatValue
                                val page = dockPageState.intValue
                                val target = dockPageTarget(
                                    page, totalDragX, velocityX,
                                    width, pageCountState.value,
                                    maxDragThresholdPx = pageDragThresholdPx
                                )
                                pagerJobRef.value?.cancel()
                                pagerJobRef.value = pagerScope.launch {
                                    if (width > 0f) {
                                        pagerDragDelta.animateTo(
                                            -(target - page) * width,
                                            spring(dampingRatio = 1f, stiffness = 650f),
                                            initialVelocity = velocityX
                                        )
                                    }
                                    dockPageState.intValue = target
                                    pagerDragDelta.snapTo(0f)
                                }
                            }
                            // 面板手势（2026-11-01，Bob 定；2026-11-03 删 D3 上滑回桌面）：
                            // Dock 内部上下滑换档——上滑：D1→D2、D2→D3；下滑：D2→D1
                            // （D1 下滑不再隐藏；D3 上滑不再回桌面）。
                            // 2026-12-16 分页：左右滑翻页（左滑下一页/右滑上一页），
                            // 与换档轴向锁定、正交；没有 AI 应用时横滑无动作。
                            detectDragGestures(
                                onDragStart = { start ->
                                    accumX = 0f
                                    accumY = 0f
                                    fired = false
                                    axis = 0
                                    startDelta = pagerDragDelta.value
                                    samples.clear()
                                    pagerJobRef.value?.cancel()
                                    // 起点在底部系统手势区内（卡片底部 dockBottomPadPx 之上、
                                    // 屏幕底部 sysGestureBottomPx 之内）→ 本次不消费、不触发，交还系统
                                    val dangerPx = sysGestureBottomPx - dockBottomPadPx
                                    inSysGestureZone =
                                        dangerPx > 0 && start.y > size.height - dangerPx
                                },
                                onDrag = { change, dragAmount ->
                                    if (inSysGestureZone) return@detectDragGestures
                                    change.consume()
                                    accumX += dragAmount.x
                                    accumY += dragAmount.y
                                    samples.add(change.uptimeMillis to accumX)
                                    while (samples.size > 1 &&
                                        change.uptimeMillis - samples.first().first > 120
                                    ) {
                                        samples.removeAt(0)
                                    }
                                    if (axis == 0) {
                                        axis = dockAxisLock(
                                            abs(accumX), abs(accumY),
                                            horizontalAxisSlopPx, axisSlopPx
                                        )
                                    }
                                    if (axis == 2) {
                                        // 横向分页跟手：内容横移，首/末页外
                                        // 边缘阻力；只动程序坞内容。
                                        val width = pagerWidthPxState.floatValue
                                        val pc = pageCountState.value
                                        val page = dockPageState.intValue
                                        if (width > 0f && pc > 1) {
                                            val raw = -page * width + startDelta + accumX
                                            val resisted =
                                                dockPagerResistedOffset(raw, width, pc)
                                            val delta = resisted + page * width
                                            pagerJobRef.value?.cancel()
                                            pagerJobRef.value = pagerScope.launch {
                                                pagerDragDelta.snapTo(delta)
                                            }
                                        }
                                        return@detectDragGestures
                                    }
                                    if (fired) return@detectDragGestures
                                    val ax = abs(accumX)
                                    val ay = abs(accumY)
                                    val go = onStateChangeState.value
                                    // 上滑 → 升一档：D1→D2、D2→D3（D3 上滑无动作）
                                    if (ay > vThreshPx && accumY < 0) {
                                        fired = true
                                        if (state == DockState.D1) go(DockState.D2)
                                        else if (state == DockState.D2) go(DockState.D3)
                                    } else if (ay > vThreshPx && ay > ax) {
                                        fired = true
                                        // 下滑 → 收一档（D1 下滑不再隐藏）
                                        if (state == DockState.D2) go(DockState.D1)
                                    }
                                },
                                onDragEnd = {
                                    if (axis == 2 && pageCountState.value > 1) {
                                        val velocityX = if (samples.size >= 2) {
                                            val (t0, x0) = samples.first()
                                            val (t1, x1) = samples.last()
                                            if (t1 > t0) (x1 - x0) * 1000f / (t1 - t0)
                                            else 0f
                                        } else 0f
                                        settlePaging(startDelta + accumX, velocityX)
                                    }
                                },
                                onDragCancel = {
                                    if (axis == 2 && pageCountState.value > 1) {
                                        settlePaging(startDelta + accumX, 0f)
                                    }
                                }
                            )
                        },
                ) {
                    // 424：玻璃 Column 改为外层 Box（承接原 Column 全部修饰：
                    // testTag／对齐／宽度／padding／clip／玻璃／手势，数值与
                    // 顺序一字不动，padding 仍在 clip／玻璃之前，玻璃仍盖住
                    // padding 条）；内层 Column 装原全部子项，灯泡移入盒内。
                    // 横屏首页修口径移到内层 Column：D2 网格盒（270dp）比面板
                    // 内容宽（312dp）窄，横屏下在面板内居中；D1 盒 312dp 恰好
                    // 占满内容宽，无视觉变化。竖屏保持默认 Start。
                    Column(
                        modifier = if (isLandscapeDock) Modifier.fillMaxSize()
                            else Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isLandscapeDock) Alignment.CenterHorizontally else Alignment.Start
                    ) {
                        // 拖拽把手（Bob 2026-11-07）：玻璃盒内部顶部一条横线，标示 Dock
                        // 可手按住拖动。标准 bottom-sheet 抓手：32×4dp 全圆角小条，
                        // 水平居中（显式居中，不随本 Column 横屏 Center／竖屏 Start
                        // 的对齐走）；纯视觉指示，不加点击、不加手势——从把手起拖
                        // 仍走玻璃盒的 pointerInput 换档（纯视觉子项不挡触摸）。
                        // 高度预算：把手带定高 DOCK_HANDLE_BAND_HEIGHT_DP
                        // （16dp），指示器在带内居中，内容再高
                        // 也不许撑高布局——改前把手盒随 AI 标识行高长到
                        // 约 31dp，面板上部被加高、图标组下推、上下不对称
                        // （Bob 2026-12-16 真机截图）。配平口径见
                        // DockPaging 的上下构成注释，档位定高 136/184 不变。
                        if (!isLandscapeDock) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(DOCK_HANDLE_BAND_HEIGHT_DP.dp)
                                    .testTag("dock_handle"),
                                contentAlignment = Alignment.Center
                            ) {
                                // 分页指示器（2026-12-16）：有 AI 页时把手
                                // 变两段（多页多段），当前段长、AI 段金色；
                                // 没有 AI 应用保持原单条把手。右上 AI
                                // 标识已拿掉（Bob 2026-12-17），光晕成为
                                // AI 页身份；把手带定高不变、对称不退化。
                                if (pageCount > 1) {
                                    DockPageIndicator(
                                        pageCount = pageCount,
                                        dockPage = dockPageState.intValue,
                                        pagerWidthPx = pagerWidthPxState.floatValue,
                                        dragDelta = pagerDragDelta
                                    )
                                } else {
                                    DockHandleBar()
                                }
                            }
                        }
                        // 面板内容区：crossfade + scale，卡片高度用快弹簧跟随
                        // （2026-11-02：旧 MediumLow 高度弹簧拖尾是上滑卡顿主因之一）。
                        AnimatedContent(
                            targetState = state,
                            transitionSpec = {
                                (fadeIn(tween(PetMotion.FadeQuick)) +
                                    scaleIn(
                                        PetMotion.PadStandard,
                                        initialScale = 0.96f
                                    ))
                                    .togetherWith(fadeOut(tween(MotionTokens.Short)))
                                    .using(
                                        SizeTransform(clip = false) { _, _ ->
                                            PetMotion.DockTierSize
                                        }
                                    )
                            },
                            label = "dockContent"
                        ) { s ->
                            // v0.68.58（Bob）：内容无背景——背景只在按压时显示（外层控制）
                            // 底部内边距 DOCK_CONTENT_BOTTOM_PAD_DP（16dp）
                            // 与把手带定高 16dp 配平：图标组距玻璃顶/底
                            // 同为 32dp 对称，玻璃总高不涨（见 DockPaging）。
                            Column(
                                modifier = Modifier
                                    .let {
                                        if (isLandscapeDock) it.fillMaxSize()
                                        else it.fillMaxWidth()
                                            .padding(
                                                top = 0.dp,
                                                bottom = DOCK_CONTENT_BOTTOM_PAD_DP.dp
                                            )
                                    }
                            ) {
                            // 分页内容（2026-12-16）：各页绝对偏移叠放、
                            // 整页横移跟手，玻璃 clip 裁掉邻页；升档/降档
                            // 仍走外层 AnimatedContent，当前页保持。没有 AI
                            // 应用时只有智能页一页，形态与分页前一致。
                            // 不用 Row 横排各页（619 真机 bug）：Row 子项
                            // 按剩余宽度测量，第一页占满页宽后 AI 页宽度
                            // 被钳到 0，整页空白。竖屏内容区定高
                            // （dockPagerContentHeightDp）：档位尺寸动画
                            // 期间高度预算短一截时图标行逐行钳制压扁，
                            // 定高后形变只裁切不压扁。
                            val capacity = dockPageCapacity(s == DockState.D2)
                            val smartApps = if (s == DockState.D2) top10 else top4
                            val pages = remember(smartApps, aiApps, capacity, aiPageShown) {
                                if (aiPageShown) {
                                    listOf(smartApps) + aiApps.chunked(capacity)
                                } else listOf(smartApps)
                            }
                            val pagerHeightDp =
                                dockPagerContentHeightDp(s == DockState.D2)
                            BoxWithConstraints(
                                modifier = Modifier
                                    .let {
                                        if (isLandscapeDock) it.fillMaxSize()
                                        else it.fillMaxWidth()
                                            .requiredHeight(pagerHeightDp.dp)
                                    }
                                    .onSizeChanged {
                                        pagerWidthPxState.floatValue =
                                            it.width.toFloat()
                                    }
                            ) {
                                pages.forEachIndexed { pageIndex, pageApps ->
                                    Box(
                                        modifier = Modifier
                                            .offset {
                                                IntOffset(
                                                    dockPageContentOffsetPx(
                                                        pageIndex,
                                                        dockPageState.intValue,
                                                        pagerWidthPxState.floatValue,
                                                        pagerDragDelta.value
                                                    ).roundToInt(),
                                                    0
                                                )
                                            }
                                            .let {
                                                if (isLandscapeDock) {
                                                    it.fillMaxSize()
                                                } else it.fillMaxWidth()
                                                    .requiredHeight(pagerHeightDp.dp)
                                            },
                                        // AI 页应用不满一页时竖向居中，
                                        // 不贴顶留空底（智能页满页无影响）
                                        contentAlignment = if (isLandscapeDock) {
                                            Alignment.TopStart
                                        } else Alignment.Center
                                    ) {
                                            // 长按菜单只给目标所在的那一页/那一档：
                                            // 同一应用在智能页与 AI 页各有一个图标
                                            // 实例，菜单状态带页号+档位（见
                                            // DockPopupTarget），其余实例 menuApp
                                            // 为 null，不会叠出第二个菜单。
                                            val pageMenuApp = popupTarget
                                                ?.takeIf {
                                                    dockPopupMatches(
                                                        it, pageIndex,
                                                        s == DockState.D2
                                                    )
                                                }
                                                ?.let { target ->
                                                    pageApps.firstOrNull {
                                                        it.packageName ==
                                                            target.packageName
                                                    }
                                                }
                                            val onPageLongPress: (AppInfo) -> Unit =
                                                { app ->
                                                    // 只认当前页当前档的长按：
                                                    // 邻页/过渡期旧档内容不抢菜单。
                                                    if (s == state &&
                                                        pageIndex ==
                                                        dockPageState.intValue
                                                    ) {
                                                        popupTarget =
                                                            DockPopupTarget(
                                                                app.packageName,
                                                                pageIndex,
                                                                s == DockState.D2
                                                            )
                                                    }
                                                }
                                            // AI 页均衡居中（2026-12-16 Bob 拍板：
                                            // 只均衡居中、图标不放大）；智能页原样
                                            if (s == DockState.D2) {
                                                DockGrid10(
                                                    apps = pageApps,
                                                    balanced = pageIndex > 0,
                                                    onLaunch = ::launchApp,
                                                    menuApp = pageMenuApp,
                                                    onLongPress = onPageLongPress,
                                                    onDismissMenu = {
                                                        popupTarget = null
                                                    },
                                                    isLandscape = isLandscapeDock,
                                                    verticalGap = landscapeVerticalGap,
                                                    onIconPositioned = { pkg, center ->
                                                        dockIconCenters[pkg] = center
                                                    }
                                                )
                                            } else {
                                                DockRow4(
                                                    apps = pageApps,
                                                    balanced = pageIndex > 0,
                                                    onLaunch = ::launchApp,
                                                    menuApp = pageMenuApp,
                                                    onLongPress = onPageLongPress,
                                                    onDismissMenu = {
                                                        popupTarget = null
                                                    },
                                                    isLandscape = isLandscapeDock,
                                                    verticalGap = landscapeVerticalGap,
                                                    onIconPositioned = { pkg, center ->
                                                        dockIconCenters[pkg] = center
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } // 内层 Column（装原玻璃 Column 的全部子项）
                    // 424（Bob 2026-11-04 实拍纠正）：423 的“贴底”贴的是屏
                    // 幕底，不是玻璃底——灯泡盒是玻璃 Column 的兄弟项，其
                    // BottomCenter 锚的是外层布局（底＝屏幕底），而玻璃底比
                    // 屏幕底高导航条一截（实拍 65px），灯泡落在玻璃外面。
                    // 本批把玻璃 Column 改为外层 Box（承接原全部修饰），灯
                    // 泡移入盒内做 BottomCenter，灯泡底＝玻璃底由结构保证，
                    // 不用 offset、不写死 inset 数值。灯泡盒本身除父级外一
                    // 字不动；去字、移到底部、按洞察出现三点沿用 422（见
                    // insightVisible 定义）；D3／意图态仍随面板
                    // AnimatedVisibility 隐藏（不动）。
                    // 横屏竖列把手：叠在顶部 20dp 内边距里（不占布局高，
                    // 图标从 20dp 起排不被压）；纯视觉，拖拽仍走玻璃盒手势。
                    if (isLandscapeDock) {
                        // 横屏指示器同竖屏形态同语义（列顶把手带居中）；
                        // 列宽放不下 AI 字标识，靠金段+暖 tint 认页。
                        if (pageCount > 1) {
                            DockPageIndicator(
                                pageCount = pageCount,
                                dockPage = dockPageState.intValue,
                                pagerWidthPx = pagerWidthPxState.floatValue,
                                dragDelta = pagerDragDelta,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 8.dp)
                                    .testTag("dock_handle")
                            )
                        } else {
                            DockHandleBar(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 8.dp)
                                    .testTag("dock_handle")
                            )
                        }
                    }
                    // A1 灯泡（Bob 2026-12-17 定版）：智能页底部全空
                    // （无洞察时）；翻到 AI 应用页底部灯泡随翻页进度
                    // 渐亮点亮（金色填充 alpha 0.18+金描边+光晕直径
                    // ≤72dp 峰值 alpha 0.22、无射线，18dp），翻回即
                    // 灭；横屏竖列底部中央同口径。洞察时智能页灯泡
                    // 出现（不加红点，太抢戏）。点灯泡按
                    // 所在页定来源开灯泡页；seenTail 不在点按时消费，
                    // 只在洞察内容真正被看到时消费（见灯泡页）。
                    // 热区 72×40dp、视觉不变（灯泡仍贴玻璃底 18dp）；
                    // 与换档/翻页手势仲裁同旧灯泡：点按走 clickable，
                    // 拖动位移过 slop 后父级轴向锁定认领、点击取消。
                    val bulbAiProgress = if (aiPageShown) {
                        dockAiProgress(
                            dockPagerOffsetPx(
                                dockPageState.intValue,
                                pagerWidthPxState.floatValue,
                                pagerDragDelta.value
                            ),
                            pagerWidthPxState.floatValue
                        )
                    } else 0f
                    if (insightVisible || bulbAiProgress > 0f) {
                        val onAiPage = dockPageState.intValue > 0
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .size(width = 72.dp, height = 40.dp)
                                .semantics {
                                    contentDescription = if (onAiPage) {
                                        "AI 应用说明"
                                    } else {
                                        "为什么是这几个应用，有新变化"
                                    }
                                }
                                .clickable {
                                    bulbSheetSource = if (onAiPage) {
                                        BulbSheetSource.AI_PAGE
                                    } else {
                                        BulbSheetSource.INSIGHT
                                    }
                                    whyTick++
                                    showWhySheet = true
                                },
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            DockBulb(
                                aiProgress = bulbAiProgress,
                                modifier = Modifier.padding(bottom = 1.dp)
                            )
                        }
                    }
                } // 玻璃盒（原 Column，承接全部修饰，灯泡在其内）
                } // 单元盒（定高 dockPanelHeight）
            }
        }

        // ---- D3 全屏：不透明整屏替换 ----
        // v0.67.10（Bob）：从主屏 picker 进入时只用淡入（不滑入）——选择器已在 rail 位置，无缝衔接
        val d3FromPicker by UiPrefs.d3EnterFromPicker.collectAsState()
        AnimatedVisibility(
            visible = state == DockState.D3,
            enter = if (d3FromPicker) fadeIn(tween(PetMotion.FadeHandoff))
            else slideInVertically(
                animationSpec = PetMotion.DockTierOffset
            ) { it } + fadeIn(tween(PetMotion.FadeQuick)),
            // 2026-11-29（Bob）：D3 退出一律下滑＋淡出——返回键、右滑、
            // 下滑、系统上滑回首页全都一致。581 的瞬时退出（Home 意图复位
            // 时 ExitTransition.None）已删。
            exit = slideOutVertically(
                animationSpec = PetMotion.DockTierOffset
            ) { it } + fadeOut(tween(MotionTokens.Short)),
            label = "fullOverlay"
        ) {
            FullAppsOverlay(
                onStateChange = onStateChangeState.value,
                onD3SwipeRight = onD3SwipeRightState.value,
                onOpenSettings = onOpenSettings
            )
        }

        // 灯泡页（Bob 2026-12-17 定版）：底部 sheet 两 tab
        // 「常用应用 / AI 应用」，顺序与程序坞一致，按进入来源
        // 定默认 tab、一次只显示一个、用户可切换。AI tab 只在
        // 出现条件成立时存在（aiPageShown，打开时快照——页内
        // 取消标记使条件消失也不当场抽掉 tab，关页后再生效）；
        // 无 AI tab 时只有常用应用内容、无 tab 控件，骨架不变。
        if (showWhySheet) {
            val (sheetDow, sheetHour) = AppUsageTracker.currentDowHour()
            val (sheetPrevPkg, sheetPrevTime) = AppUsageTracker.prevLaunch(context)
            val sheetPrevRecent = sheetPrevPkg.isNotEmpty() &&
                System.currentTimeMillis() - sheetPrevTime <= 10 * 60 * 1000
            // 窗口是否记满：没满时 recent == 0 证明不了“7 天没开”，理由
            // 不许说“最近没怎么开”（见 dockReason；Bob 2026-11-14 设计铁律）。
            val sheetWindowMature = AppUsageTracker.windowMature(context)
            val sheetPrevLabel = if (sheetPrevRecent) {
                allApps.find { it.packageName == sheetPrevPkg }?.label?.toString()
            } else null
            // 打开时快照：AI 列表/来源/tab 存在性/洞察 tail 都按
            // 打开那一刻定，页内取消标记只变灰+撤销、不当场消失。
            val sheetAiApps = remember { aiApps }
            val sheetAiTabVisible = remember { aiPageShown }
            // 来源三档要分名单/助手意图，助手集同样打开时快照。
            val sheetAssistPackages = remember { AiAssistPackages.get(context) }
            val sheetInsightTail = remember { insightTail }
            var selectedTab by remember {
                mutableStateOf(
                    bulbSheetInitialTab(bulbSheetSource, sheetAiTabVisible)
                )
            }
            // seenTail 只在洞察内容真正被看到时消费：停在常用应用
            // 且有未读洞察才写；只看 AI 说明不消费，
            // 切到常用应用那一刻才消费。
            LaunchedEffect(selectedTab, insightVisible) {
                if (bulbSheetShouldConsumeInsight(selectedTab, insightVisible)) {
                    UiPrefs.setInsightSeenTail(context, sheetInsightTail)
                    insightSeenTail = sheetInsightTail
                }
            }
            // 两内容各自滚动位置，切走切回保留。
            val commonScrollState = rememberScrollState()
            val aiScrollState = rememberScrollState()
            // tab 胶囊随滚动收起（Bob 2026-12-17）：往上滑列表
            // 胶囊向下收起让位，往下回滑或滚到顶部滑回；打开/
            // 切页默认展开。位移同向累计超 48dp 才切换。
            var bottomBarHidden by remember { mutableStateOf(false) }
            var bottomBarScrollAccum by remember {
                mutableFloatStateOf(0f)
            }
            val bottomBarHideThresholdPx = with(density) {
                BULB_BOTTOM_BAR_HIDE_THRESHOLD_DP.dp.toPx()
            }
            fun onSheetListScroll(deltaPx: Float, scrollValuePx: Int) {
                val (hidden, accum) = bulbBottomBarHiddenAfterScroll(
                    currentHidden = bottomBarHidden,
                    accumulatedDeltaPx = bottomBarScrollAccum,
                    deltaPx = deltaPx,
                    scrollValuePx = scrollValuePx,
                    thresholdPx = bottomBarHideThresholdPx
                )
                bottomBarHidden = hidden
                bottomBarScrollAccum = accum
            }
            LaunchedEffect(commonScrollState) {
                var prev = commonScrollState.value
                snapshotFlow { commonScrollState.value }.collect { value ->
                    onSheetListScroll((value - prev).toFloat(), value)
                    prev = value
                }
            }
            LaunchedEffect(aiScrollState) {
                var prev = aiScrollState.value
                snapshotFlow { aiScrollState.value }.collect { value ->
                    onSheetListScroll((value - prev).toFloat(), value)
                    prev = value
                }
            }
            // 切页胶囊滑回展开，不带着收起态进另一页。
            LaunchedEffect(selectedTab) {
                bottomBarHidden = false
                bottomBarScrollAccum = 0f
            }
            val bottomBarOffsetDp by animateDpAsState(
                targetValue = if (bottomBarHidden) {
                    (bulbBottomBarOverlayHeightDp(sheetAiTabVisible) + 16).dp
                } else {
                    0.dp
                },
                animationSpec = spring(
                    dampingRatio = 1f,
                    stiffness = 450f
                ),
                label = "bulbBottomBarOffset"
            )
            // 列表底部留白随胶囊收起同步缩掉：展开时最后一行
            // 能滚出胶囊上方，收起时列表占满不留大片空白。
            val listBottomSpacerDp = (
                bulbBottomBarOverlayHeightDp(sheetAiTabVisible) + 8 -
                    bottomBarOffsetDp.value.toInt()
                ).coerceAtLeast(8)
            // 页内取消标记记录：包名 → 取消前的 mapping 值（撤销恢复）。
            val cancelledAi = remember {
                mutableStateMapOf<String, String?>()
            }
            // 智能整理建议态（说明页打开时建一次，关页即丢）：
            // 提到 tab 条件之上，切走切回展开态/分析中/状态行
            // 全保留。入口常在（无 Key 也在）：常用页规则建议
            // 本机即时给，有 Key 点开自动大模型分析补充（复用
            // DockSuggestions 流程/状态，不再单独「再分析
            // 一次」）；AI 页规则建议即时给，有 Key 点开自动
            // 大模型补充判断。两页建议默认收起。
            val top10Pkgs = top10.map { it.packageName }
            val suggestionStore = remember {
                DockSuggestionStore(context.applicationContext)
            }
            val suggestionsUi by suggestionStore.uiState.collectAsState()
            val suggestionScope = rememberCoroutineScope()
            var hasLlmKey by remember { mutableStateOf(false) }
            var analyzing by remember { mutableStateOf(false) }
            var suggestionStatus by remember { mutableStateOf<String?>(null) }
            var commonSuggestExpanded by remember { mutableStateOf(false) }
            var aiSuggestExpanded by remember { mutableStateOf(false) }
            var commonRuleList by remember {
                mutableStateOf<List<DockSuggestion>>(emptyList())
            }
            var commonAnalyzedOnce by remember { mutableStateOf(false) }
            var aiLlmList by remember {
                mutableStateOf<List<AiMarkSuggestion>>(emptyList())
            }
            var aiAnalyzing by remember { mutableStateOf(false) }
            var aiSuggestionStatus by remember { mutableStateOf<String?>(null) }
            var aiAnalyzedOnce by remember { mutableStateOf(false) }
            var aiIgnoredPkgs by remember { mutableStateOf<Set<String>>(emptySet()) }
            // 页内采纳进 AI 列表的应用（打开时快照之外即时补行，
            // 采纳即进列表、不跳走；关页后按 mapping 自然呈现）。
            val adoptedAiPkgs = remember { mutableStateListOf<String>() }
            LaunchedEffect(Unit) {
                suggestionStore.refreshUiState()
                hasLlmKey = withContext(Dispatchers.IO) {
                    LlmConfig.hasKey(context.applicationContext)
                }
                aiIgnoredPkgs = withContext(Dispatchers.IO) {
                    AiSuggestIgnoreStore.ignored(context.applicationContext)
                }
            }
            // 大模型建议无 Key 不呈现（旧结果不冒充现行判断）；
            // 规则建议无 Key 照常给。合并去重见 mergeCommonSuggestions。
            val llmSuggestions =
                if (hasLlmKey) suggestionsUi.suggestions else emptyList()
            val visibleSuggestions = remember(llmSuggestions, commonRuleList) {
                mergeCommonSuggestions(llmSuggestions, commonRuleList)
            }
            // 图钉光晕采纳语义保留：待采纳固定建议映射回应用行。
            val (rowSuggestions, _) = remember(visibleSuggestions, top10Pkgs) {
                splitSuggestionsForRows(visibleSuggestions, top10Pkgs)
            }
            val refreshCommonRules: () -> Unit = {
                suggestionScope.launch {
                    commonRuleList = withContext(Dispatchers.IO) {
                        val snap = buildSnapshot(context, allApps, top10Pkgs)
                        val prevSnap = suggestionStore.lastPayload
                            ?.let { snapshotFromPayloadJson(it) }
                        commonRuleSuggestions(
                            snap = snap,
                            prevSnap = prevSnap,
                            prevTop10 = prevSnap?.top10,
                            mutedKinds = suggestionStore.mutedKinds(),
                            suppressedPinPkgs =
                                suggestionStore.suppressedPinPkgs(),
                            suppressedUnpinPkgs =
                                suggestionStore.suppressedUnpinPkgs(),
                            ignoredKeys = suggestionStore.ignoredKeys(),
                        )
                    }
                }
            }
            val runAnalysis: () -> Unit = {
                suggestionScope.launch {
                    analyzing = true
                    suggestionStatus = null
                    val outcome = analyzeSuggestions(
                        context,
                        allApps,
                        top10Pkgs,
                        suggestionStore
                    )
                    analyzing = false
                    when (outcome) {
                        AnalysisOutcome.NoCandidates ->
                            suggestionStatus = "最近没什么值得说的变化"
                        is AnalysisOutcome.Ready -> {
                            suggestionStatus = null
                            suggestionStore.refreshUiState()
                        }
                        is AnalysisOutcome.Failed ->
                            suggestionStatus = analysisFailureText(outcome.failure)
                    }
                }
            }
            val toggleCommonSuggest: () -> Unit = {
                commonSuggestExpanded = !commonSuggestExpanded
                if (commonSuggestExpanded) {
                    refreshCommonRules()
                    // 有 Key 点开自动大模型补充（本页打开只自动
                    // 一次；候选未变时流程内走缓存不重复调用）。
                    if (hasLlmKey && !commonAnalyzedOnce) {
                        commonAnalyzedOnce = true
                        runAnalysis()
                    }
                }
            }
            // AI 页建议：规则即时算（live mapping，页内取消标记
            // 的行排除在外、不当场反推）；大模型点开自动补一次。
            val liveAiMapping = remember(aiMappingTick) {
                CustomCategories.getMapping(context)
            }
            val aiAppsForSuggest = remember(allApps) {
                allApps.map { it.packageName to it.label.toString() }
            }
            val alreadyAiPkgs = remember(
                liveAiMapping, aiAppsForSuggest, sheetAssistPackages
            ) {
                aiAppsForSuggest.map { it.first }.filter {
                    isAiApp(it, liveAiMapping, sheetAssistPackages)
                }.toSet()
            }
            val aiRuleList = remember(
                aiAppsForSuggest, liveAiMapping, sheetAssistPackages,
                aiIgnoredPkgs, cancelledAi.size
            ) {
                aiRuleSuggestions(
                    apps = aiAppsForSuggest,
                    mapping = liveAiMapping,
                    assistPackages = sheetAssistPackages,
                    ignoredPkgs = aiIgnoredPkgs + cancelledAi.keys,
                )
            }
            val visibleAiList = remember(
                aiRuleList, aiLlmList, aiIgnoredPkgs, alreadyAiPkgs
            ) {
                visibleAiSuggestions(
                    rule = aiRuleList,
                    llm = aiLlmList,
                    ignoredPkgs = aiIgnoredPkgs,
                    alreadyAiPkgs = alreadyAiPkgs,
                )
            }
            val toggleAiSuggest: () -> Unit = {
                aiSuggestExpanded = !aiSuggestExpanded
                if (aiSuggestExpanded && hasLlmKey && !aiAnalyzedOnce) {
                    aiAnalyzedOnce = true
                    aiAnalyzing = true
                    aiSuggestionStatus = null
                    val candidates = aiLlmCandidates(
                        apps = aiAppsForSuggest,
                        mapping = liveAiMapping,
                        assistPackages = sheetAssistPackages,
                        ignoredPkgs = aiIgnoredPkgs,
                    )
                    suggestionScope.launch {
                        val outcome = analyzeAiMarkSuggestions(
                            context = context,
                            candidates = candidates,
                            ignoredPkgs = aiIgnoredPkgs,
                            alreadyAiPkgs = alreadyAiPkgs,
                        )
                        aiAnalyzing = false
                        when (outcome) {
                            AiSuggestOutcome.NoCandidates ->
                                aiSuggestionStatus = null
                            is AiSuggestOutcome.Ready -> {
                                aiLlmList = outcome.suggestions
                                aiSuggestionStatus = null
                            }
                            is AiSuggestOutcome.Failed ->
                                aiSuggestionStatus =
                                    analysisFailureText(outcome.failure)
                        }
                    }
                }
            }
            ModalBottomSheet(
                onDismissRequest = { showWhySheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = AILauncherColors.current.Card,
                dragHandle = { BottomSheetDefaults.DragHandle() }
            ) {
                // sheet 定高约屏高 92%，切换时高度不动、tab 不跳位；
                // 横屏内容限宽约 600dp 居中。
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .fillMaxHeight(0.92f)
                            .padding(horizontal = 24.dp)
                            .padding(bottom = 16.dp)
                    ) {
                        // 简化版（Bob 2026-12-17 选 B 只留 tab 浮动）：
                        // 顶部一行价值标题 + 一行说明小字（入口同行），
                        // 列表是唯一主角；底部只剩 tab 悬浮胶囊
                        // （见 BulbSheetFloatingTab），去渐变带、去
                        // 一体底栏容器，行不被半盖。列表底部留白按
                        // 胶囊高预留，最后一行能滚出胶囊上方。
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                val dir = if (targetState == BulbSheetTab.AI) 1 else -1
                                (fadeIn(tween(200)) + slideInHorizontally(
                                    tween(200)
                                ) { dir * it / 48 }).togetherWith(
                                    fadeOut(tween(200)) + slideOutHorizontally(
                                        tween(200)
                                    ) { -dir * it / 48 }
                                )
                            },
                            label = "bulbSheetTab",
                            modifier = Modifier.fillMaxSize()
                        ) { tab ->
                            if (tab == BulbSheetTab.COMMON) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    BulbSheetOneLineTitle("常用应用在这儿，按习惯排好了")
                                    BulbSheetNoteLine(
                                        note = "固定下来的不会被换掉",
                                        entryText = smartSuggestEntryText(
                                            commonSuggestExpanded
                                        ),
                                        entryEnabled = true,
                                        onEntry = toggleCommonSuggest
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .verticalScroll(commonScrollState)
                                    ) {
                                        // 智能整理建议区：说明行下方
                                        // 页内展开，列表下移不跳走；
                                        // 默认收起，列表仍是主角。
                                        if (commonSuggestExpanded) {
                                            SmartSuggestSection(
                                                hasLlmKey = hasLlmKey,
                                                analyzing = analyzing,
                                                status = suggestionStatus,
                                                emptyText =
                                                    smartSuggestEmptyText(false),
                                                isEmpty =
                                                    visibleSuggestions.isEmpty(),
                                                onOpenSettings = {
                                                    showWhySheet = false
                                                    onOpenSettings()
                                                }
                                            ) {
                                                visibleSuggestions.forEach { s ->
                                                    CommonSuggestRow(
                                                        suggestion = s,
                                                        app = allApps.find {
                                                            it.packageName ==
                                                                s.action.pkg
                                                        },
                                                        onAdopt = {
                                                            suggestionStore
                                                                .markApplied(s)
                                                            commonRuleList =
                                                                commonRuleList
                                                                    .filterNot {
                                                                        it.dedupeKey ==
                                                                            s.dedupeKey
                                                                    }
                                                        },
                                                        onIgnore = {
                                                            suggestionStore
                                                                .markDismissed(s)
                                                            commonRuleList =
                                                                commonRuleList
                                                                    .filterNot {
                                                                        it.dedupeKey ==
                                                                            s.dedupeKey
                                                                    }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        top10.forEach { app ->
                                            val reason = AppUsageTracker.dockReason(
                                                pinned = app.packageName in pinnedPkgs,
                                                hwDayType = AppUsageTracker.hwDayTypeCount(
                                                    context, app.packageName, sheetDow, sheetHour
                                                ),
                                                dow = sheetDow,
                                                hour = sheetHour,
                                                prevLabel = sheetPrevLabel,
                                                prevRecent = sheetPrevRecent,
                                                transfer = AppUsageTracker.transferCount(
                                                    context, sheetPrevPkg, app.packageName
                                                ),
                                                total = AppUsageTracker.totalCount(context, app.packageName),
                                                recent = AppUsageTracker.recentCount(context, app.packageName),
                                                windowMature = sheetWindowMature
                                            )
                                            WhySheetAppRow(
                                                app = app,
                                                pinned = app.packageName in pinnedPkgs,
                                                onTogglePin = {
                                                    val cur = UiPrefs.getDockPinned(context)
                                                    UiPrefs.setDockPinned(
                                                        context,
                                                        if (app.packageName in cur) {
                                                            cur - app.packageName
                                                        } else {
                                                            cur + app.packageName
                                                        }
                                                    )
                                                },
                                                // 建议理由只在建议区呈现
                                                // （同一信息只在一处）；
                                                // 行里留 dockReason，
                                                // 图钉光晕保留采纳语义。
                                                secondLine = reason,
                                                suggestion = rowSuggestions[app.packageName],
                                                store = suggestionStore
                                            )
                                        }
                                        // 胶囊留白：最后一行能完整
                                        // 滚出 tab 胶囊上方。
                                        Spacer(
                                            modifier = Modifier.height(
                                                listBottomSpacerDp.dp
                                            )
                                        )
                                    }
                                }
                            } else {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    BulbSheetOneLineTitle("AI 应用都在这儿，左滑随手打开")
                                    BulbSheetNoteLine(
                                        note = "建议采纳后左滑就能打开",
                                        entryText = smartSuggestEntryText(
                                            aiSuggestExpanded
                                        ),
                                        entryEnabled = true,
                                        onEntry = toggleAiSuggest
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .verticalScroll(aiScrollState)
                                    ) {
                                        // 智能整理建议区（与常用页
                                        // 同构对仗）：页内展开、
                                        // 列表下移，采纳即标记
                                        // 进下方列表，不跳走。
                                        if (aiSuggestExpanded) {
                                            SmartSuggestSection(
                                                hasLlmKey = hasLlmKey,
                                                analyzing = aiAnalyzing,
                                                status = aiSuggestionStatus,
                                                emptyText =
                                                    smartSuggestEmptyText(true),
                                                isEmpty = visibleAiList.isEmpty(),
                                                onOpenSettings = {
                                                    showWhySheet = false
                                                    onOpenSettings()
                                                }
                                            ) {
                                                visibleAiList.forEach { s ->
                                                    AiSuggestRow(
                                                        suggestion = s,
                                                        app = allApps.find {
                                                            it.packageName == s.pkg
                                                        },
                                                        onAdopt = {
                                                            CustomCategories
                                                                .setMapping(
                                                                    context,
                                                                    s.pkg,
                                                                    AI_MAPPING_IN
                                                                )
                                                            if (s.pkg !in
                                                                adoptedAiPkgs
                                                            ) {
                                                                adoptedAiPkgs
                                                                    .add(s.pkg)
                                                            }
                                                            aiLlmList =
                                                                aiLlmList
                                                                    .filterNot {
                                                                        it.pkg ==
                                                                            s.pkg
                                                                    }
                                                        },
                                                        onIgnore = {
                                                            AiSuggestIgnoreStore
                                                                .ignore(
                                                                    context
                                                                        .applicationContext,
                                                                    s.pkg
                                                                )
                                                            aiIgnoredPkgs =
                                                                aiIgnoredPkgs +
                                                                    s.pkg
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        // 打开时快照 + 页内采纳补行
                                        // （采纳即进列表）；来源
                                        // 文案按 live mapping 算，
                                        // 采纳行显示「你标记的」。
                                        val sheetAiRows = sheetAiApps +
                                            adoptedAiPkgs.mapNotNull { pkg ->
                                                allApps.find {
                                                    it.packageName == pkg
                                                }?.takeIf { app ->
                                                    sheetAiApps.none {
                                                        it.packageName ==
                                                            app.packageName
                                                    }
                                                }
                                            }
                                        sheetAiRows.forEach { app ->
                                            AiSheetAppRow(
                                                app = app,
                                                sourceText = aiAppSourceLabel(
                                                    app.packageName,
                                                    liveAiMapping,
                                                    sheetAssistPackages
                                                ).orEmpty(),
                                                cancelled = app.packageName in cancelledAi,
                                                onLaunch = {
                                                    showWhySheet = false
                                                    launchApp(app)
                                                },
                                                onCancelMark = {
                                                    cancelledAi[app.packageName] =
                                                        liveAiMapping[app.packageName]
                                                    CustomCategories.setMapping(
                                                        context,
                                                        app.packageName,
                                                        AI_MAPPING_OUT
                                                    )
                                                },
                                                onUndoCancel = {
                                                    CustomCategories.setMapping(
                                                        context,
                                                        app.packageName,
                                                        cancelledAi.remove(app.packageName)
                                                    )
                                                }
                                            )
                                        }
                                        // 胶囊留白：最后一行能完整
                                        // 滚出 tab 胶囊上方。
                                        Spacer(
                                            modifier = Modifier.height(
                                                listBottomSpacerDp.dp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        if (sheetAiTabVisible) {
                            BulbSheetFloatingTab(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset(y = bottomBarOffsetDp),
                                selectedTab = selectedTab,
                                onSelect = { selectedTab = it }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 点亮灯泡（Bob 2026-12-17 A1 定版）：金色描边 + 金色填充
 * alpha 0.18 + 光晕直径 ≤72dp 峰值 alpha 0.22、无射线；
 * [aiProgress] 0..1 随翻页进度渐亮（0 时只剩洞察白描边）。
 * 程序坞 18dp、灯泡页标题行 40dp 同字形只变尺寸；菜单
 * 22dp 同形（见 AppPopupMenu）。洞察未读不再加红点
 * （Bob 2026-12-17：太抢戏），灯泡出现本身即提示。
 */
@Composable
private fun DockBulb(
    aiProgress: Float,
    modifier: Modifier = Modifier,
    iconSize: Dp = 18.dp
) {
    val accent = AILauncherColors.current.Accent
    val progress = aiProgress.coerceIn(0f, 1f)
    Box(
        modifier = modifier.size(iconSize),
        contentAlignment = Alignment.Center
    ) {
        if (progress > 0f) {
            Box(
                modifier = Modifier
                    .requiredSize(72.dp)
                    .drawBehind {
                        val radius = size.minDimension / 2f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0f to accent.copy(alpha = 0.22f * progress),
                                    0.6f to accent.copy(alpha = 0.08f * progress),
                                    1f to accent.copy(alpha = 0f)
                                ),
                                center = center,
                                radius = radius
                            ),
                            radius = radius,
                            center = center
                        )
                    }
            )
            Icon(
                imageVector = Icons.Filled.Lightbulb,
                contentDescription = null,
                tint = accent.copy(alpha = 0.18f * progress),
                modifier = Modifier.size(iconSize)
            )
        }
        Icon(
            imageVector = Icons.Outlined.Lightbulb,
            contentDescription = null,
            tint = if (progress > 0f) {
                accent.copy(alpha = progress)
            } else Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * 灯泡页一行价值标题（Bob 2026-12-17 简化定版）：顶部只留
 * 一行小字讲这里是什么、对用户有什么用，列表是唯一主角；
 * 原 40dp 图形、两行大标题、右侧两行按钮全删。两页同位
 * 同字号，切换不跳位。
 */
@Composable
private fun BulbSheetOneLineTitle(text: String) {
    Text(
        text = text,
        fontSize = AILauncherType.Callout.fontSize,
        lineHeight = AILauncherType.Callout.lineHeight,
        fontWeight = FontWeight.SemiBold,
        color = AILauncherColors.current.Title,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
    )
}

/** 说明行高：入口点按区至少 48dp（Bob 2026-12-18 真机
 * 入口被遮挡修正），两页同高对仗。 */
const val BULB_NOTE_ROW_HEIGHT_DP = 48

/**
 * 灯泡页说明行（Bob 2026-12-17 选 B 只留 tab 浮动）：
 * 说明从底部上移到标题下方一行小字，左说明、右金色入口；
 * 两页同位同高，标题区两行小字对仗。右入口两页统一
 * 「智能整理建议 ›」常在（无 Key 也在），展开态
 * 「收起建议」。
 *
 * 入口完整露出（Bob 2026-12-18 真机入口被遮挡修正）：
 * 入口是独立点按盒（高 48dp、按内容宽测量不被挤），
 * 右端留 2dp 字形余量防箭头贴边裁切，文字右缘与内容
 * 右缘对齐（与标题左缘同一 24dp 边距体系）；左说明
 * weight 占剩余宽、长了省略，永不挤入口。字体 1.3 时
 * 入口「智能整理建议 ›」约 110dp，内容宽约 363dp
 * 放得下，说明自动省略让位。
 */
@Composable
private fun BulbSheetNoteLine(
    note: String,
    entryText: String?,
    entryEnabled: Boolean,
    onEntry: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BULB_NOTE_ROW_HEIGHT_DP.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = note,
            fontSize = AILauncherType.Caption.fontSize,
            color = AILauncherColors.current.Body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        entryText?.let { entry ->
            Box(
                modifier = Modifier
                    .heightIn(min = BULB_NOTE_ROW_HEIGHT_DP.dp)
                    .alpha(if (entryEnabled) 1f else 0.45f)
                    .clickable(enabled = entryEnabled) { onEntry() }
                    .padding(start = 12.dp, end = 2.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = entry,
                    fontSize = AILauncherType.Caption.fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = AILauncherColors.current.Accent,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible
                )
            }
        }
    }
}

/**
 * 智能整理建议区（两页同构对仗）：说明行下方页内展开的
 * 一张弱卡——标题行（「智能整理建议」+ 来源小字）、建议
 * 行（调用方给）、底部状态/无 Key 说明。默认收起不渲染，
 * 列表仍是唯一主角；无建议展开给一句空态不空白。间距
 * 收进 8dp 网格，色彩只用主题 token（金色只留采纳主操作）。
 */
@Composable
private fun SmartSuggestSection(
    hasLlmKey: Boolean,
    analyzing: Boolean,
    status: String?,
    emptyText: String,
    isEmpty: Boolean,
    onOpenSettings: () -> Unit,
    rows: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(AILauncherColors.current.AccentSoft)
            .border(1.dp, AILauncherColors.current.Divider, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "智能整理建议",
                fontSize = AILauncherType.Callout.fontSize,
                fontWeight = FontWeight.SemiBold,
                color = AILauncherColors.current.Title,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = smartSuggestSourceTag(hasLlmKey, analyzing),
                fontSize = AILauncherType.Caption.fontSize,
                color = AILauncherColors.current.Hint,
                maxLines = 1
            )
        }
        if (isEmpty && !analyzing) {
            Text(
                text = status ?: emptyText,
                fontSize = AILauncherType.Callout.fontSize,
                color = AILauncherColors.current.Body,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            rows()
            status?.let {
                Text(
                    text = it,
                    fontSize = AILauncherType.Caption.fontSize,
                    color = AILauncherColors.current.Body,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }
        if (!hasLlmKey) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = SMART_SUGGEST_NO_KEY_HINT,
                    fontSize = AILauncherType.Caption.fontSize,
                    color = AILauncherColors.current.Body,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clickable { onOpenSettings() }
                        .padding(start = 12.dp, end = 2.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Text(
                        text = "去设置 ›",
                        fontSize = AILauncherType.Caption.fontSize,
                        fontWeight = FontWeight.SemiBold,
                        color = AILauncherColors.current.Accent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** 建议区一行共用布局：图标 + 标题/理由 + 采纳金 pill + 忽略。 */
@Composable
private fun SmartSuggestRowLayout(
    title: String,
    reason: String,
    adoptText: String,
    onAdopt: () -> Unit,
    onIgnore: () -> Unit,
    icon: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = AILauncherType.Callout.fontSize,
                fontWeight = FontWeight.SemiBold,
                color = AILauncherColors.current.Title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = reason,
                fontSize = AILauncherType.Caption.fontSize,
                color = AILauncherColors.current.Hint,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(50))
                .background(AILauncherColors.current.Accent)
                .clickable { onAdopt() }
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = adoptText,
                fontSize = AILauncherType.Callout.fontSize,
                fontWeight = FontWeight.SemiBold,
                // 金底深浅主题同色，字固定深墨保对比（白字约 2.3:1 不可读）。
                color = Color(0xFF1F1D1A), // lint-ok 金底固定墨字
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable { onIgnore() }
                .padding(start = 12.dp, end = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "忽略",
                fontSize = AILauncherType.Callout.fontSize,
                color = AILauncherColors.current.Body,
                maxLines = 1
            )
        }
    }
}

/** 常用页建议行：固定/取消固定一键采纳，观察类「知道了」。 */
@Composable
private fun CommonSuggestRow(
    suggestion: DockSuggestion,
    app: AppInfo?,
    onAdopt: () -> Unit,
    onIgnore: () -> Unit
) {
    SmartSuggestRowLayout(
        title = cleanSuggestionText(suggestion.title)
            .ifEmpty { suggestion.title },
        reason = cleanSuggestionText(suggestion.body),
        adoptText = if (suggestion.kind == SuggestionKind.OBSERVE) {
            "知道了"
        } else {
            "采纳"
        },
        onAdopt = onAdopt,
        onIgnore = onIgnore
    ) {
        if (app != null) {
            AppIconImage(
                drawable = app.icon,
                contentDescription = null,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Lightbulb,
                contentDescription = null,
                tint = AILauncherColors.current.Hint,
                modifier = Modifier.size(40.dp)
            )
        }
    }
}

/** AI 页建议行：采纳 = 标记进列表，忽略 = 记下不再推。 */
@Composable
private fun AiSuggestRow(
    suggestion: AiMarkSuggestion,
    app: AppInfo?,
    onAdopt: () -> Unit,
    onIgnore: () -> Unit
) {
    SmartSuggestRowLayout(
        title = "标记${suggestion.label}",
        reason = suggestion.reason,
        adoptText = "采纳",
        onAdopt = onAdopt,
        onIgnore = onIgnore
    ) {
        if (app != null) {
            AppIconImage(
                drawable = app.icon,
                contentDescription = null,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Lightbulb,
                contentDescription = null,
                tint = AILauncherColors.current.Hint,
                modifier = Modifier.size(40.dp)
            )
        }
    }
}

/**
 * 灯泡页底部 tab 悬浮胶囊（Bob 2026-12-17 选 B）：底部
 * 只剩 tab 一颗胶囊——左右留边、全圆角、轻阴影、近白
 * 暖灰与 sheet 同族靠阴影分层；去渐变带、去一体底栏
 * 容器，行不被半盖。tab 左「常用应用」右「AI 应用」与
 * 程序坞顺序一致，选中段暖灰胶囊+墨色字；不加红点
 * （太抢戏）。上滑列表只收这颗胶囊（判定见
 * bulbBottomBarHiddenAfterScroll），回滑/到顶滑回。
 * 无 AI tab 时调用方不组合本胶囊，底部无物。
 */
@Composable
private fun BulbSheetFloatingTab(
    modifier: Modifier = Modifier,
    selectedTab: BulbSheetTab,
    onSelect: (BulbSheetTab) -> Unit
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp)
            .height(BULB_TAB_CAPSULE_HEIGHT_DP.dp)
            .shadow(12.dp, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(AILauncherColors.current.Card)
            .border(1.dp, AILauncherColors.current.Divider, RoundedCornerShape(50))
            .padding(6.dp)
            .selectableGroup()
    ) {
        val segmentWidth = maxWidth / 2
        val indicatorOffset by animateDpAsState(
            targetValue = if (selectedTab == BulbSheetTab.AI) {
                segmentWidth
            } else {
                0.dp
            },
            animationSpec = tween(200),
            label = "bulbSheetTabIndicator"
        )
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(AILauncherColors.current.AccentSoft)
        )
        Row(modifier = Modifier.fillMaxSize()) {
            listOf(
                BulbSheetTab.COMMON to "常用应用",
                BulbSheetTab.AI to "AI 应用"
            ).forEach { (tab, label) ->
                val selected = tab == selectedTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .selectable(
                            selected = selected,
                            role = Role.Tab
                        ) { onSelect(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = AILauncherType.Callout.fontSize,
                        fontWeight = if (selected) FontWeight.SemiBold
                            else FontWeight.Normal,
                        color = if (selected) {
                            AILauncherColors.current.Title
                        } else {
                            AILauncherColors.current.Body
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * AI 应用列表行（与常用应用行同规格：行高 72dp、图标 44dp、
 * 名+一行小字、分隔线、右侧图标开关）。点行打开应用并关页；
 * 右侧小灯泡开关与菜单标记同形：金点亮=已标记，点按取消
 * 标记、整行变灰、灯泡变灰描边，再点恢复（撤销），关页后
 * 取消的行消失。
 */
@Composable
private fun AiSheetAppRow(
    app: AppInfo,
    sourceText: String,
    cancelled: Boolean,
    onLaunch: () -> Unit,
    onCancelMark: () -> Unit,
    onUndoCancel: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clickable(enabled = !cancelled) { onLaunch() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .alpha(if (cancelled) 0.45f else 1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIconImage(
                    drawable = app.icon,
                    contentDescription = null,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = app.label.toString(),
                        fontSize = AILauncherType.Callout.fontSize,
                        fontWeight = FontWeight.SemiBold,
                        color = AILauncherColors.current.Title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (cancelled) "已取消标记" else sourceText,
                        fontSize = AILauncherType.Caption.fontSize,
                        color = AILauncherColors.current.Hint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable {
                        if (cancelled) onUndoCancel() else onCancelMark()
                    }
                    .semantics {
                        contentDescription = if (cancelled) {
                            "恢复 AI 应用标记"
                        } else {
                            "取消 AI 应用标记"
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (cancelled) {
                    Icon(
                        imageVector = Icons.Outlined.Lightbulb,
                        contentDescription = null,
                        tint = AILauncherColors.current.Hint,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    DockBulb(
                        aiProgress = 1f,
                        iconSize = 24.dp
                    )
                }
            }
        }
        androidx.compose.material3.HorizontalDivider(
            color = AILauncherColors.current.Divider
        )
    }
}

/**
 * 图钉开关图标：金实心=已固定、灰描边=未固定；被建议
 * 固定时加金色光晕（与 AI 页点亮灯泡 DockBulb 同款：
 * 光晕直径 72dp 峰值 alpha 0.22 + 金填充 alpha 0.18 +
 * 金描边），突出但不抢，点按即固定采纳。
 */
@Composable
private fun PinToggleIcon(pinned: Boolean, suggested: Boolean) {
    val accent = AILauncherColors.current.Accent
    Box(
        modifier = Modifier.size(24.dp),
        contentAlignment = Alignment.Center
    ) {
        if (suggested) {
            Box(
                modifier = Modifier
                    .requiredSize(72.dp)
                    .drawBehind {
                        val radius = size.minDimension / 2f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0f to accent.copy(alpha = 0.22f),
                                    0.6f to accent.copy(alpha = 0.08f),
                                    1f to accent.copy(alpha = 0f)
                                ),
                                center = center,
                                radius = radius
                            ),
                            radius = radius,
                            center = center
                        )
                    }
            )
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = null,
                tint = accent.copy(alpha = 0.18f),
                modifier = Modifier.size(24.dp)
            )
        }
        Icon(
            imageVector = if (pinned) {
                Icons.Filled.PushPin
            } else {
                Icons.Outlined.PushPin
            },
            contentDescription = null,
            tint = if (pinned || suggested) {
                accent
            } else {
                AILauncherColors.current.Hint
            },
            modifier = Modifier.size(24.dp)
        )
    }
}

/**
 * 常用应用行：左侧图标 + 应用名 + 一行灰字（有建议的行写建议
 * 理由、没建议的行写 dockReason），右侧图钉开关（与 AI 页小
 * 灯泡对仗：金实心=已固定、灰描边=未固定，点按固定/取消
 * 固定，走 UiPrefs.setDockPinned 原有固定逻辑）。
 * 建议动作映射（不丢功能）：待采纳的固定/取消固定建议不再
 * 出文字动作——建议固定的图钉加金色光晕突出，点图钉完成
 * 对应固定动作即采纳（markApplied，反馈 JSONL 照旧）；
 * 习惯提醒「知道了」保留文字，排在图钉
 * 左侧。已采纳不再出 chip+「撤销」，点图钉取消即撤销。
 */
@Composable
private fun WhySheetAppRow(
    app: AppInfo,
    pinned: Boolean,
    onTogglePin: () -> Unit,
    secondLine: String,
    suggestion: DockSuggestion?,
    store: DockSuggestionStore
) {
    SuggestionRowLayout(
        title = app.label.toString(),
        secondLine = secondLine,
        suggestion = suggestion,
        store = store,
        pinToggle = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable {
                        val action = rowSuggestionAction(suggestion)
                        if (suggestion != null && (
                                (action == RowSuggestionAction.PIN_ADOPT && !pinned) ||
                                    (action == RowSuggestionAction.UNPIN_ADOPT && pinned)
                                )
                        ) {
                            // 点图钉即采纳固定/取消固定建议：
                            // markApplied 内部完成固定动作+记反馈。
                            store.markApplied(suggestion)
                        } else {
                            onTogglePin()
                        }
                    }
                    .semantics {
                        contentDescription = if (pinned) {
                            "取消固定"
                        } else {
                            "固定"
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                PinToggleIcon(
                    pinned = pinned,
                    // 被建议固定的行加金色光晕突出（与 AI 页
                    // 点亮灯泡同款 halo），不靠文字喊。
                    suggested = !pinned &&
                        rowSuggestionAction(suggestion) ==
                        RowSuggestionAction.PIN_ADOPT
                )
            }
        }
    ) {
        AppIconImage(
            drawable = app.icon,
            contentDescription = null,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
        )
    }
}

/** 建议行共用布局（应用行与兜底行）：左侧图标槽 + 标题/第二行 +
 * 右侧建议文字动作（习惯提醒）+ 图钉开关（仅应用行）。 */
@Composable
private fun SuggestionRowLayout(
    title: String,
    secondLine: String,
    suggestion: DockSuggestion?,
    store: DockSuggestionStore,
    pinToggle: (@Composable () -> Unit)? = null,
    icon: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = AILauncherType.Callout.fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = AILauncherColors.current.Title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // 理由可两行不截断（评审定版），行高 72dp 装得下。
                Text(
                    text = secondLine,
                    fontSize = AILauncherType.Caption.fontSize,
                    color = AILauncherColors.current.Hint,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SuggestionRowAction(
                suggestion = suggestion,
                store = store,
                hasPinToggle = pinToggle != null
            )
            pinToggle?.invoke()
        }
        androidx.compose.material3.HorizontalDivider(
            color = AILauncherColors.current.Divider
        )
    }
}

/**
 * 行右侧建议文字动作（应用行与兜底行共用）：只剩习惯提醒
 * 「知道了」；已采纳不再呈现（图钉即状态）；待采纳
 * 的固定/取消固定建议由图钉开关采纳（建议固定带光晕，
 * 兜底行同款图钉）；无建议不渲染。用户不采纳就
 * 留着，下一次分析刷新时替换。
 */
@Composable
private fun SuggestionRowAction(
    suggestion: DockSuggestion?,
    store: DockSuggestionStore,
    hasPinToggle: Boolean = false
) {
    val s = suggestion ?: return
    when (rowSuggestionAction(s)) {
        RowSuggestionAction.NONE -> Unit
        // 应用行有图钉开关时，固定/取消固定建议点图钉即采纳；
        // 兜底行同样只出图钉（建议固定带金色光晕突出），
        // 不再出「固定到程序坞上」文字动作。
        RowSuggestionAction.PIN_ADOPT,
        RowSuggestionAction.UNPIN_ADOPT -> if (!hasPinToggle) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable { store.markApplied(s) }
                    .semantics {
                        contentDescription = if (
                            rowSuggestionAction(s) ==
                            RowSuggestionAction.PIN_ADOPT
                        ) {
                            "固定"
                        } else {
                            "取消固定"
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                PinToggleIcon(
                    pinned = rowSuggestionAction(s) ==
                        RowSuggestionAction.UNPIN_ADOPT,
                    suggested = rowSuggestionAction(s) ==
                        RowSuggestionAction.PIN_ADOPT
                )
            }
        }
        RowSuggestionAction.OBSERVE_ACK -> {
            // 文字动作（评审定版）：待采纳/知道了同规格文字动作。
            Text(
                text = rowAdoptButtonText(s.kind),
                fontSize = AILauncherType.Callout.fontSize,
                color = AILauncherColors.current.Title,
                maxLines = 1,
                modifier = Modifier
                    .clickable { store.markApplied(s) }
                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp)
            )
        }
    }
}


/**
 * D3 全屏：不透明底色整屏替换，内容为「应用中心」（单列表：分类区在上 + A-Z 在下）。
 * 手势签名（全 App 统一，v0.14 纠正：左滑 = 多，右滑 = 少）：
 * - D3 → D2：header 标题区右滑 / 顶部区域下滑 / 列表到顶继续下滑
 *   （右滑检测只放在 header 标题区：A-Z 行与分组组头自有横滑手势，
 *   全屏级检测会双重触发，按"最具体目标优先"收拢到标题区）
 * - 顶部"常用"横滑行是横向滚动区：行内手势由 LazyRow 先消费
 */
@Composable
private fun FullAppsOverlay(
    onStateChange: (DockState) -> Unit,
    onD3SwipeRight: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val onStateChangeState = rememberUpdatedState(onStateChange)
    val onD3SwipeRightState = rememberUpdatedState(onD3SwipeRight)

    Column(
        modifier = Modifier
            .fillMaxSize()
            // 2026-11-29 抽屉半透明（回桌面白闪）：外层不再铺实底——AppCenterContent
            // 的纹理层本身就是唯一遮罩（alpha 0.8），首页透 20% 出来；这里再铺一层
            // 实底会把首页盖住、回到不透明。v0.68.68 的实底是为了盖住半透明玻璃的
            // 边缘色差（深色横屏最左侧蓝条）；现在整屏只有一层均匀半透明纹理，没有
            // 两层接缝，蓝条的成因已不存在。
    ) {
        AppCenterContent(
            onOpenSettings = onOpenSettings,
            onPullDownToD2 = { onStateChangeState.value(DockState.D2) },
            onHeaderSwipeRight = { onD3SwipeRightState.value() },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}

/** 程序坞把手条：竖屏居中块与横屏竖列顶部叠放共用同一根条。 */
@Composable
private fun DockHandleBar(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(width = 32.dp, height = 4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(AILauncherColors.current.Hint.copy(alpha = 0.5f))
    )
}

/**
 * 分页内容当前偏移（px）：当前页基线 + 跟手/吸附位移。
 * 暖 tint、指示器显示页、AI 标识进度三处共用同一偏移，
 * 保证三者与内容位置同源、不各算各的。
 */
private fun dockPagerOffsetPx(dockPage: Int, pagerWidthPx: Float, dragDelta: Float): Float =
    -dockPage * pagerWidthPx + dragDelta

/**
 * 分页指示器（Bob 2026-12-16 拍板）：把手位置换两段（多页多段），
 * 与原把手同位置同量级（高 4dp，当前段 18dp 长、其余 8dp 短）；
 * 智能段深色、AI 段金色，翻到 AI 页金段点亮变长。拖动过半先切段
 * （[dockDisplayPage] 与内容位置同源），段宽/颜色临界阻尼过渡，
 * 只动指示器本身。
 */
@Composable
private fun DockPageIndicator(
    pageCount: Int,
    dockPage: Int,
    pagerWidthPx: Float,
    dragDelta: Animatable<Float, AnimationVector1D>,
    modifier: Modifier = Modifier
) {
    val displayPage = dockDisplayPage(
        dockPagerOffsetPx(dockPage, pagerWidthPx, dragDelta.value),
        pagerWidthPx,
        pageCount
    )
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        dockIndicatorSegments(pageCount, displayPage).forEach { seg ->
            val segWidth by animateDpAsState(
                targetValue = if (seg.isCurrent) 18.dp else 8.dp,
                animationSpec = spring(dampingRatio = 1f, stiffness = 600f),
                label = "dockIndicatorSegWidth"
            )
            val targetColor = when {
                seg.isAi && seg.isCurrent -> AILauncherColors.current.Accent
                seg.isAi -> AILauncherColors.current.Accent.copy(alpha = 0.55f)
                seg.isCurrent -> AILauncherColors.current.Title.copy(alpha = 0.45f)
                else -> AILauncherColors.current.Hint.copy(alpha = 0.35f)
            }
            val segColor by animateColorAsState(
                targetValue = targetColor,
                animationSpec = tween(MotionTokens.Short),
                label = "dockIndicatorSegColor"
            )
            Box(
                modifier = Modifier
                    .width(segWidth)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(segColor)
            )
        }
    }
}

/** 第一档：4 个常用大图标（56dp），只留图标，卡内严格垂直居中。
 *  v0.68.101：R-1 的行内格已移除（删宠物批起面板上方不再有宠物），
 *  本行回到 4 应用位原始分档（56 图标 / 16 间距）。 */
@Composable
private fun DockRow4(
    apps: List<AppInfo>,
    // AI 页均衡居中：横屏单列整组垂直居中（竖屏单行本就居中）
    balanced: Boolean = false,
    onLaunch: (AppInfo) -> Unit,
    menuApp: AppInfo?,
    onLongPress: (AppInfo) -> Unit,
    onDismissMenu: () -> Unit,
    isLandscape: Boolean = false,
    // 横屏竖列图标纵向间距（高度不足时已压缩，满高 16dp）
    verticalGap: Dp = 16.dp,
    // 上报图标窗口中心（供点按涟漪中心计算）
    onIconPositioned: (String, Offset) -> Unit = { _, _ -> }
) {
    // 横屏（Bob 2026-12-13）：4 个常用竖排成列，左右内边距各 16、上下各 20。
    if (isLandscape) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = DOCK_LANDSCAPE_VERTICAL_PAD_DP.dp),
            verticalArrangement = if (balanced) {
                Arrangement.spacedBy(verticalGap, Alignment.CenterVertically)
            } else Arrangement.spacedBy(verticalGap),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            apps.forEach { app ->
                DockIconButton(
                    app = app,
                    iconSize = 56.dp,
                    corner = 12.dp,
                    badgeHeight = 20.dp,
                    menuApp = menuApp,
                    onLaunch = onLaunch,
                    onLongPress = onLongPress,
                    onDismissMenu = onDismissMenu,
                    onIconPositioned = onIconPositioned
                )
            }
        }
        return
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = DOCK_ICON_GROUP_VERTICAL_PAD_DP.dp)
    ) {
        val iconSize = 56.dp
        val gap = 16.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            // v0.27.2：居中（之前 spacedBy 默认左对齐）
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            apps.forEach { app ->
                DockIconButton(
                    app = app,
                    iconSize = iconSize,
                    corner = 12.dp,
                    badgeHeight = 20.dp,
                    menuApp = menuApp,
                    onLaunch = onLaunch,
                    onLongPress = onLongPress,
                    onDismissMenu = onDismissMenu,
                    onIconPositioned = onIconPositioned
                )
            }
        }
    }
}

/** 第二档：同一批常用重排成 10 个小图标（2×5，46dp），只留图标 */
@Composable
private fun DockGrid10(
    apps: List<AppInfo>,
    // AI 页均衡居中（Bob 2026-12-16：只均衡居中、图标不放大）：
    // 均衡分行消灭孤悬末行，整组居中；智能页 false 原样
    balanced: Boolean = false,
    onLaunch: (AppInfo) -> Unit,
    menuApp: AppInfo?,
    onLongPress: (AppInfo) -> Unit,
    onDismissMenu: () -> Unit,
    isLandscape: Boolean = false,
    // 横屏竖列行距（高度不足时已压缩，满高 12dp）
    verticalGap: Dp = 12.dp,
    // 上报图标窗口中心（供点按涟漪中心计算）
    onIconPositioned: (String, Offset) -> Unit = { _, _ -> }
) {
    // 横屏（Bob 2026-12-13）：2 列 × 5 行竖列，列距 12、左右内边距各 16、
    // 上下各 20；竖屏仍 5 列 × 2 行、间距 8，一字不动。
    val cols = if (isLandscape) 2 else 5
    // 均衡分行：行数 ceil(n/cols)、各行均分（6→3+3、7→4+3）；
    // 非均衡（智能页）固定列数顺序切行，一字不动
    val rows = if (balanced) {
        var start = 0
        dockBalancedRowSizes(apps.size, cols).map { size ->
            apps.subList(start, start + size).also { start += size }
        }
    } else apps.chunked(cols)
    Column(
        modifier = Modifier
            .let { if (isLandscape) it.fillMaxSize() else it.fillMaxWidth() }
            .padding(
                horizontal = 16.dp,
                vertical = if (isLandscape) DOCK_LANDSCAPE_VERTICAL_PAD_DP.dp
                    else DOCK_ICON_GROUP_VERTICAL_PAD_DP.dp
            ),
        // 横屏均衡时整组垂直居中；竖屏整组居中由外层定高区
        // contentAlignment=Center 保证（单行不满时同理）
        verticalArrangement = if (isLandscape && balanced) {
            Arrangement.spacedBy(verticalGap, Alignment.CenterVertically)
        } else Arrangement.spacedBy(
            if (isLandscape) verticalGap else 8.dp
        )
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    if (isLandscape) 12.dp else 8.dp,
                    Alignment.CenterHorizontally
                )
            ) {
                // 竖屏均衡行不足满列时两侧补等重占位：单元格宽与
                // 满列行完全一致（列距/图标位置与智能页同 pitch），
                // 整行居中而不是被 weight 拉散
                val missing = if (balanced && !isLandscape) cols - row.size else 0
                if (missing > 0) Spacer(Modifier.weight(missing / 2f))
                row.forEach { app ->
                    // v0.68.77（Bob）：横屏不用 weight，否则被撑开散掉
                    Box(
                        modifier = if (isLandscape) Modifier else Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        DockIconButton(
                            app = app,
                            iconSize = 46.dp,
                            corner = 12.dp,
                            badgeHeight = 18.dp,
                            menuApp = menuApp,
                            onLaunch = onLaunch,
                            onLongPress = onLongPress,
                            onDismissMenu = onDismissMenu,
                            onIconPositioned = onIconPositioned
                        )
                    }
                }
                if (missing > 0) Spacer(Modifier.weight(missing / 2f))
            }
        }
    }
}

/**
 * v0.39.0：Dock 图标按钮——点击启动，长按弹出真弹窗快捷菜单。
 * 菜单锚定在图标所在的 Box 上（图标在屏幕下方时自动弹到图标上面）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockIconButton(
    app: AppInfo,
    iconSize: Dp,
    corner: Dp,
    // 未读角标高度（Bob 2026-11-07 晚）：D1 56dp 图标→20dp，D2 46dp 图标→18dp。
    badgeHeight: Dp = 20.dp,
    menuApp: AppInfo?,
    onLaunch: (AppInfo) -> Unit,
    onLongPress: (AppInfo) -> Unit,
    onDismissMenu: () -> Unit,
    modifier: Modifier = Modifier,
    // 上报图标窗口中心（供点按涟漪中心计算）
    onIconPositioned: (String, Offset) -> Unit = { _, _ -> }
) {
    val hapticView = LocalView.current
    // 未读角标（Bob 2026-11-07 晚）：通知监听汇总的该包条数；>0 才显示。
    val badgeCounts by NotificationRepository.badgeCounts.collectAsState()
    val badgeCount = badgeCounts[app.packageName] ?: 0
    Box(modifier = modifier
        .onGloballyPositioned { coords ->
            onIconPositioned(
                app.packageName,
                coords.positionInWindow() + Offset(
                    coords.size.width / 2f,
                    coords.size.height / 2f
                )
            )
        }
    ) {
        AppIconImage(
            drawable = app.icon,
            contentDescription = app.label.toString(),
            modifier = Modifier
                .size(iconSize)
                .clip(RoundedCornerShape(corner))
                // 体检批D ⑥：冒烟语义定位锚点（Dock 应用项）
                .testTag("dock_item")
                .combinedClickable(
                    onClick = { onLaunch(app) },
                    onLongClick = {
                        hapticView.confirmHaptic()
                        onLongPress(app)
                    }
                )
        )
        // 未读角标：叠在图标右上角、微微压住角；纯视觉覆盖层，不加点击、
        // 不消费触摸（点按仍走图标本身，长按菜单不受影响）。高度按图标尺寸走
        // （D1 56dp 图标→20dp，D2 46dp 图标→18dp，调用方传 badgeHeight）。
        if (badgeCount > 0) {
            AppBadge(
                count = badgeCount,
                height = badgeHeight,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
            )
        }
        AppPopupMenu(
            app = app,
            expanded = menuApp == app,
            onDismiss = onDismissMenu
        )
    }
}

