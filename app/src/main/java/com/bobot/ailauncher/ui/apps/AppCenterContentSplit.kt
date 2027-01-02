@file:OptIn(
    androidx.compose.ui.ExperimentalComposeUiApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package com.bobot.ailauncher.ui.apps

import android.app.Activity
import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyColumn
import com.bobot.ailauncher.data.SmartCardAction
import com.bobot.ailauncher.data.createCalendarReminder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.bobot.ailauncher.ui.theme.AILauncherType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.bobot.ailauncher.data.AppCatalog
import com.bobot.ailauncher.data.AppInfo
import com.bobot.ailauncher.data.AppVerb
import com.bobot.ailauncher.data.VerbCategories
import com.bobot.ailauncher.data.AiAssistPackages
import com.bobot.ailauncher.data.CustomCategories
import com.bobot.ailauncher.data.isAiApp
import com.bobot.ailauncher.data.verbForApp
import com.bobot.ailauncher.data.verbUnreadCounts
import com.bobot.ailauncher.data.AppSearchIndex
import com.bobot.ailauncher.ui.home.clearIntentFocusOnOutsideTap
import com.bobot.ailauncher.data.AppUsageTracker
import com.bobot.ailauncher.data.UiPrefs
import com.bobot.ailauncher.data.LlmRouter
import com.bobot.ailauncher.data.SmartCardActions
import com.bobot.ailauncher.data.SmartCardRepository
import com.bobot.ailauncher.data.UserIntentMapping
import com.bobot.ailauncher.ui.theme.AILauncherColors
import com.bobot.ailauncher.ui.theme.AppCenterBackgroundAlpha
import com.bobot.ailauncher.ui.theme.pageTextureBackground
import com.bobot.ailauncher.ui.theme.pageTextureGradientColors
import com.bobot.ailauncher.ui.theme.rememberReduceMotion
import com.bobot.ailauncher.ui.theme.statusBarsTopPadding
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import android.content.Context
import android.view.View
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineScope

/**
 * 692 VerifyError 修复：AppCenterContent 曾长到 ART 验证器寄存器溢出
 * （686 同病，687 拆启动组后 692 横屏批又涨回去）。状态派生与 UI
 * 整段拆到本文件独立函数，主函数只接线；行为与拆分前逐字一致。
 * 本表是 UI 三段共用的只读快照＋状态句柄（可变状态传 MutableState
 * 本体，段内 by 委托读写，仍是同一份状态）。
 */
internal class AppCenterUiParams(
    val context: Context,
    val density: Density,
    val scope: CoroutineScope,
    val hapticView: View,
    val modifier: Modifier,
    val onOpenSettings: () -> Unit,
    val pageEntranceProgress: Float,
    val intentFocusedState: MutableState<Boolean>,
    val intentBoundsInRootState: MutableState<Rect?>,
    val rootPosInRootState: MutableState<Offset>,
    val morphButtonBoundsInRootState: MutableState<Rect?>,
    val focusManager: FocusManager,
    val keyboardController: SoftwareKeyboardController?,
    val isLandscapeAcState: MutableState<Boolean>,
    val stickyTrail: AppCenterStickyTrailState,
    val searching: Boolean,
    val displayResults: List<AppInfo>?,
    val reduceMotion: Boolean,
    val railFocusItemState: MutableState<RailItem?>,
    val landscapeScrollingState: MutableState<Boolean>,
    val launchApp: (AppInfo) -> Boolean,
    val listState: LazyListState,
    val settingsGearOffsetPx: Int,
    val filterActive: Boolean,
    val azGroups: List<Pair<Char, List<AppInfo>>>,
    val verbApps: List<AppInfo>,
    val aiSelectedState: MutableState<Boolean>,
    val selectedVerbState: MutableState<AppVerb?>,
    val letters: List<Char>,
    val azApps: List<AppInfo>,
    val dockApps: List<AppInfo>,
    val hiddenApps: List<AppInfo>,
    val hiddenUnlocked: Boolean,
    val foldMembers: List<AppInfo>,
    val unreadApps: List<AppInfo>,
    val activeNotifPkgs: Set<String>,
    val foldExpandedStateState: MutableState<Boolean>,
    val inactiveTargets: List<AppInfo>,
    val foldLastDeclinedNState: MutableState<Int>,
    val unlockHiddenApps: () -> Unit,
    val openUnreadApp: (AppInfo) -> Boolean,
    val scheduleUnreadCancelAfterOpen: (AppInfo) -> Unit,
    val popupAppState: MutableState<AppInfo?>,
    val onPullDownState: State<() -> Unit>,
    val onHeaderSwipeRightState: State<() -> Unit>,
    val queryField: TextFieldValue,
    val onQueryFieldChange: (TextFieldValue) -> Unit,
    val catalog: AppCatalog.Snapshot?,
    val query: String,
    val homeTarget: UiPrefs.HomeRailTarget?,
    val homeLetter: Char?,
    val showRetryPrompt: Boolean,
    val retryLoading: Boolean,
    val onRetryClick: () -> Unit,
    val marketGuideTerm: String?,
    val onMarketGuideClick: () -> Unit,
    val intentChip: IntentChip?,
    val intentBarCollapsedEffective: Boolean,
    val composingDim: Boolean,
    val nested: NestedScrollConnection,
    val onVerbChipsScroll: (Float, Boolean) -> Unit,
    val filterQuery: String,
    val rowActions: AppCenterRowActions,
    val unreadPreviews: Map<String, String>,
    val unreadDisplayNames: Map<String, String>,
    val onClearUnreadNotifications: (String) -> Unit,
    val onDisableUnreadNotifications: (String) -> Unit,
    val dockOrder: SnapshotStateList<AppInfo>,
    val draggingDockPkgState: MutableState<String?>,
    val dockDragOffsetYState: MutableState<Float>,
    val dockEditModeState: MutableState<Boolean>,
    val unreadVisible: Boolean,
    val dockSectionSize: Int,
    val unreadExpandedState: MutableState<Boolean>,
    val unreadSectionSize: Int,
    val foldVisible: Boolean,
    val unhideApp: (AppInfo) -> Unit,
    val letterAnchors: Map<Char, Int>,
    val foldHeaderIndex: Int,
    val hiddenHeaderIndex: Int,
    val unreadFirstIndex: Int,
    val searchResults: List<AppInfo>?,
    val flashTick: Int,
    val flashTarget: String,
    val verbChipsVisible: Boolean,
    val presentVerbs: List<AppVerb>,
    val aiApps: List<AppInfo>,
    val intentSearchOpenState: MutableState<Boolean>,
    val chipsMode: ChipsBarMode,
    val chipsGuideDone: Boolean,
    val onChipsGuideUsed: () -> Unit,
    val onChipsSelected: (Boolean) -> Unit,
    val onEntryCollapse: () -> Unit,
    val chipsGuideEnabled: Boolean,
    val imeVisible: Boolean,
    val showChooserState: MutableState<Boolean>,
    val chooserApps: List<AppInfo>,
    val onChooserPick: (AppInfo) -> Unit
)

internal class AppCenterVerbData(
    val selectedVerbState: MutableState<AppVerb?>,
    val aiSelectedState: MutableState<Boolean>,
    val presentVerbs: List<AppVerb>,
    val verbApps: List<AppInfo>,
    val aiApps: List<AppInfo>,
    val filterActive: Boolean
)

/** 动词签/AI 签派生（原 AppCenterContent 内联段，692 拆出）。 */
@Composable
internal fun rememberAppCenterVerbData(
    context: Context,
    azApps: List<AppInfo>,
    badgeCounts: Map<String, Int>
): AppCenterVerbData {
    val selectedVerbState = remember { mutableStateOf<AppVerb?>(null) }
    var selectedVerb by selectedVerbState
    val verbTick by VerbCategories.tick.collectAsState()
    val verbByPackage = remember(azApps, verbTick) {
        val overrides = VerbCategories.getOverrides(context)
        azApps.associate { it.packageName to verbForApp(it.packageName, it.label.toString(), overrides) }
    }
    val presentVerbsRaw = remember(verbByPackage) {
        AppVerb.entries.filter { verb -> verbByPackage.values.any { it == verb } }
    }
    val verbUnread = remember(badgeCounts, verbByPackage) {
        verbUnreadCounts(badgeCounts, verbByPackage)
    }
    // 签顺序按用户习惯（Bob 2026-12-26）：每词习惯分＝该类应用
    // 使用分合计，未读有限加权；入场冻结顺序（catalog 就绪后
    // 定一次），使用中签不跳位，下次进入按新习惯重排。
    var verbOrderFrozen by remember { mutableStateOf<List<AppVerb>?>(null) }
    LaunchedEffect(presentVerbsRaw) {
        if (verbOrderFrozen == null && presentVerbsRaw.isNotEmpty()) {
            val scores = presentVerbsRaw.associateWith { verb ->
                azApps.filter { verbByPackage[it.packageName] == verb }
                    .sumOf { AppUsageTracker.usageScoreForSearch(context, it.packageName) }
            }
            verbOrderFrozen = verbOrderByHabit(presentVerbsRaw, scores, verbUnread)
        }
    }
    val presentVerbs = verbOrderFrozen?.filter { it in presentVerbsRaw }
        ?: presentVerbsRaw
    // AI 签固定首位（Bob 2026-12-27）：判定复用 isAiApp（名单/
    // 助手意图/长按标记同一口径，标记后即进 AI 签结果）。
    val aiSelectedState = remember { mutableStateOf(false) }
    var aiSelected by aiSelectedState
    val aiMappingTick by CustomCategories.mappingTick.collectAsState()
    val aiApps = remember(azApps, aiMappingTick) {
        val mapping = CustomCategories.getMapping(context)
        val assistPackages = AiAssistPackages.get(context)
        azApps.filter { isAiApp(it.packageName, mapping, assistPackages) }
    }
    val filterActive = selectedVerb != null || aiSelected
    val verbApps = remember(azApps, aiApps, verbByPackage, selectedVerb, aiSelected, badgeCounts) {
        val base = when {
            aiSelected -> aiApps
            selectedVerb != null -> azApps.filter { verbByPackage[it.packageName] == selectedVerb }
            else -> return@remember emptyList()
        }
        base.sortedWith(
            compareByDescending<AppInfo> { badgeCounts[it.packageName] ?: 0 }
                .thenBy { it.label.toString() }
        )
    }
    // 选中词因改归类变空时自动回全部，不留空筛选；AI 同理。
    LaunchedEffect(presentVerbs, selectedVerb) {
        if (selectedVerb != null && selectedVerb !in presentVerbs) selectedVerb = null
    }
    LaunchedEffect(aiApps, aiSelected) {
        if (aiSelected && aiApps.isEmpty()) aiSelected = false
    }

    return AppCenterVerbData(
        selectedVerbState, aiSelectedState, presentVerbs, verbApps, aiApps, filterActive
    )
}

internal class AppCenterSearchData(
    val queryFieldState: MutableState<TextFieldValue>,
    val query: String,
    val filterQueryState: MutableState<String>,
    val onQueryFieldChange: (TextFieldValue) -> Unit,
    val searching: Boolean,
    val imeVisible: Boolean,
    val composingDim: Boolean,
    val reduceMotion: Boolean,
    val searchIndex: List<AppSearchIndex.Entry>,
    val retryLoadingState: MutableState<Boolean>,
    val llmRetryResultsState: MutableState<List<AppInfo>?>,
    val showChooserState: MutableState<Boolean>,
    val chooserAppsState: MutableState<List<AppInfo>>,
    val lastLlmCapabilityIdState: MutableState<String?>,
    val marketGuideTermState: MutableState<String?>,
    val searchResults: List<AppInfo>?,
    val displayResults: List<AppInfo>?,
    val showRetryPrompt: Boolean
)

/** 搜索状态与反馈闭环状态（原 AppCenterContent 内联段，692 拆出）。 */
@Composable
internal fun rememberAppCenterSearchData(
    context: Context,
    catalog: AppCatalog.Snapshot?,
    density: Density
): AppCenterSearchData {
    val queryFieldState = remember { mutableStateOf(TextFieldValue("")) }
    var queryField by queryFieldState
    val query = queryField.text
    // 过滤词经约 120ms 防抖落定，组合中（拼音未上屏）暂停更新——网格不逐键重算、
    // 不被拼音半成品串扰动（与首页本地搜索同一机制、同一函数 AppSearchIndex.search，
    // 频次破同分排序也同享）。
    val filterQueryState = remember { mutableStateOf("") }
    var filterQuery by filterQueryState
    LaunchedEffect(queryField) {
        if (queryField.composition != null) return@LaunchedEffect
        delay(120)
        filterQuery = queryField.text
    }
    // 应用中心升级：清除同步清过滤词（跳过 120ms 防抖）——✕ 走 onValueChange
    // 回空时 filterQuery 立即回空，全量列表不慢一拍；不清键盘（保持现状）
    fun onQueryFieldChange(v: TextFieldValue) {
        queryField = v
        if (v.text.isBlank()) filterQuery = ""
    }
    val searching = filterQuery.trim().isNotBlank()
    // 应用中心升级：键盘可见检测（WindowInsets.ime 下缘 > 0）——键盘弹出
    // 专用布局的开关（隐藏 rail / 幽灵字母 / 刊头、行距切紧凑）；adjustResize
    // 下 ime inset 仍正常上报
    // ime 是 WindowInsets.Companion 的扩展属性，须单独导入（同 HomeScreen）
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    // 应用中心升级：composing 期间结果区降透明度至 0.6（Bob 定稿③）——
    // composing 守卫与 120ms 防抖本身不动，只弱化旧结果的视觉权重
    val composingDim = queryField.composition != null
    // 应用中心升级：减动态——悬停弹簧减动态开启时直接贴合（不做弹簧动画）
    val reduceMotion = rememberReduceMotion()
    // v0.25.5：Niagara 式——拖动直接滚完整列表，不做内容过滤，松手零位移
    // v0.68.95（F-04）：索引随仓库快照在 IO 构建（基于同一份可见集），组合期只读。
    val searchIndex = catalog?.index ?: emptyList()
    // 反馈闭环（Bob 2026-11-06：识别不到时，让用户重试/选应用）：
    // 空态“有应用能打开，重试”→点一下大模型再确认一次→仍认不出就选应用。
    // mappingVersion：用户教的映射存一次 +1，挂进搜索 remember 的 key，
    // 存完同一句立即重算（映射提到最前面）。
    val mappingVersion by UserIntentMapping.version.collectAsState()
    val retryLoadingState = remember { mutableStateOf(false) }
    var retryLoading by retryLoadingState
    val llmRetryResultsState = remember { mutableStateOf<List<AppInfo>?>(null) }
    var llmRetryResults by llmRetryResultsState
    val showChooserState = remember { mutableStateOf(false) }
    var showChooser by showChooserState
    val chooserAppsState = remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var chooserApps by chooserAppsState
    val lastLlmCapabilityIdState = remember { mutableStateOf<String?>(null) }
    var lastLlmCapabilityId by lastLlmCapabilityIdState
    // 443（Bob 2026-11-07 下午）：大模型认出意图但本机没装对应应用时，
    // 空态出应用市场指引，搜索词存在这里（null = 不出指引）。
    val marketGuideTermState = remember { mutableStateOf<String?>(null) }
    var marketGuideTerm by marketGuideTermState
    // 换句就清掉重试态（LLM 结果/选择器/加载态/市场指引都只属于上一句）。
    LaunchedEffect(filterQuery) {
        llmRetryResults = null
        showChooser = false
        retryLoading = false
        lastLlmCapabilityId = null
        marketGuideTerm = null
    }
    val searchResults = remember(filterQuery, searchIndex, mappingVersion) {
        if (filterQuery.trim().isBlank()) null
        else AppSearchIndex.search(context, filterQuery, searchIndex)
    }
    // LLM 重试认出意图后，用这份结果盖掉本地搜索结果（用户再点行仍走
    // launchApp，深链照常带；换句即清，见上）。
    val displayResults = llmRetryResults ?: searchResults
    // 反馈闭环·重试提示是否出现（Bob 2026-11-06）：只剩空态本身——
    // 索引已就绪 + 查询非空 + 搜索 0 结果。
    // 442 通用口径（Bob 2026-11-07 中午真机报“玩游戏”0 条却没提示）：
    // 不再用词表预判像不像一句意图——441 的 looksLikeIntent 是 18 个标记
    // 的硬编码词表，“玩”不在表里就漏，词表就是场景清单，补不完。
    // 意图判断交给点按后的大模型（LlmRouter.route）。代价：搜一个不存在
    // 的应用名也会出现提示，点它仍有回收价值（大模型尝试解析，实在不行
    // 选择器里能直接点到应用）。
    val showRetryPrompt = remember(filterQuery, searchResults, catalog) {
        val q = filterQuery.trim()
        catalog != null && q.isNotEmpty() && searchResults?.isEmpty() == true
    }
    return AppCenterSearchData(
        queryFieldState, query, filterQueryState, ::onQueryFieldChange, searching,
        imeVisible, composingDim, reduceMotion, searchIndex, retryLoadingState,
        llmRetryResultsState, showChooserState, chooserAppsState,
        lastLlmCapabilityIdState, marketGuideTermState, searchResults,
        displayResults, showRetryPrompt
    )
}

internal class AppCenterSearchBack(
    val intentSearchOpenState: MutableState<Boolean>,
    val intentBarCollapsedEffective: Boolean,
    val verbChipsVisible: Boolean,
    val onVerbChipsScroll: (Float, Boolean) -> Unit,
    val chipsMode: ChipsBarMode,
    val chipsGuideDone: Boolean,
    val onChipsGuideUsed: () -> Unit,
    val onChipsSelected: (Boolean) -> Unit,
    val onEntryCollapse: () -> Unit,
    val chipsGuideEnabled: Boolean
)

/** 搜索开合、键盘收起、返回分层、签收起（原内联段，692 拆出）。 */
@Composable
internal fun rememberAppCenterSearchBack(
    context: Context,
    density: Density,
    imeVisible: Boolean,
    intentFocusedState: MutableState<Boolean>,
    filterActive: Boolean,
    query: String,
    selectedVerbState: MutableState<AppVerb?>,
    aiSelectedState: MutableState<Boolean>,
    onQueryFieldChange: (TextFieldValue) -> Unit,
    focusManager: FocusManager,
    keyboardController: SoftwareKeyboardController?,
    railPressed: Boolean,
    rowActionActive: Boolean
): AppCenterSearchBack {
    var intentFocused by intentFocusedState
    var selectedVerb by selectedVerbState
    var aiSelected by aiSelectedState
    // C 方签融合（Bob 2026-12-26 定版）：底部方签排与搜索同排，
    // 搜索固定右下；点搜索进 B 键盘顶栏，取消/收键盘回按钮态
    // （此前只是收键盘、顶栏还留着，Bob 指出要回按钮态）。
    val intentSearchOpenState = remember { mutableStateOf(false) }
    var intentSearchOpen by intentSearchOpenState
    // 本次进入查找方式（Bob 2027-01-02 v3）：每次进入铺开，
    // 操作即选定方式、其他方式收起让步，选中的操作面保留；
    // 状态只活在本次组合，离开再进入重新铺开，旋转不重置。
    var entryMethod by remember { mutableStateOf(EntryMethod.Spread) }
    var entryScrollAccumPx by remember { mutableStateOf(0f) }
    fun entryEvent(event: EntryEvent) {
        entryMethod = entryMethodOnEvent(entryMethod, event)
        if (entryMethod == EntryMethod.Spread) entryScrollAccumPx = 0f
    }
    val intentBarCollapsedEffective =
        !intentSearchOpen && !intentFocused && !imeVisible
    // 搜索态取消返回回按钮态（Bob 2026-12-27 双信号）：返回先被
    // 输入法吃掉只收键盘、应用收不到这次返回，680 的 snapshotFlow
    // 读 ime inset 真机仍不稳。改双信号任一命中即关搜索回按钮态：
    // ① imeAnimationTarget 归零（键盘关闭动画一开始就翻，不等
    // inset 落地）；② 键盘见过后 imeVisible 落假。焦点丢失另有
    // onIntentFocusedChange 关搜索，顶栏「取消」字钮兜底不靠返回。
    // 查询保留，按钮变 × 点按清空回初始；展开未弹键盘不误关
    // （只认见过键盘之后）。
    var searchKeyboardSeen by remember { mutableStateOf(false) }
    val imeTargetVisible = WindowInsets.imeAnimationTarget.getBottom(density) > 0
    LaunchedEffect(intentSearchOpen, imeVisible, imeTargetVisible) {
        if (!intentSearchOpen) {
            searchKeyboardSeen = false
            return@LaunchedEffect
        }
        if (imeVisible || imeTargetVisible) searchKeyboardSeen = true
        if (searchKeyboardSeen && !imeTargetVisible) {
            intentSearchOpen = false
            intentFocused = false
            focusManager.clearFocus()
        }
    }
    // 搜索返回一步（Bob 2026-12-27 真机：双信号仍两步——第一次
    // 返回只收键盘、顶栏落到底部，第二次才回按钮）。返回被输入法
    // 吃掉应用收不到，改听键盘收起动画本身：动画一开始下降就同步
    // 关搜索回按钮态，与顶栏「取消」同一动作，不等键盘收完、
    // 无中间态。双信号保留兜底（无动画的输入法走 inset 落假）。
    val cancelSearchNow by rememberUpdatedState {
        if (intentSearchOpen || intentFocused) {
            intentSearchOpen = false
            intentFocused = false
            focusManager.clearFocus()
        }
    }
    val decorView = remember(context) {
        var ctx: android.content.Context? = context
        while (ctx is android.content.ContextWrapper && ctx !is Activity) {
            ctx = ctx.baseContext
        }
        (ctx as? Activity)?.window?.decorView
    }
    DisposableEffect(decorView) {
        val view = decorView
        if (view == null) {
            onDispose { }
        } else {
            var animLowerBound = -1
            var animPrevBottom = -1
            val callback = object : androidx.core.view.WindowInsetsAnimationCompat.Callback(
                DISPATCH_MODE_CONTINUE_ON_SUBTREE
            ) {
                override fun onPrepare(
                    animation: androidx.core.view.WindowInsetsAnimationCompat
                ) {
                    if (animation.typeMask and
                        androidx.core.view.WindowInsetsCompat.Type.ime() != 0
                    ) {
                        animLowerBound = -1
                        animPrevBottom = -1
                    }
                }

                override fun onStart(
                    animation: androidx.core.view.WindowInsetsAnimationCompat,
                    bounds: androidx.core.view.WindowInsetsAnimationCompat.BoundsCompat
                ): androidx.core.view.WindowInsetsAnimationCompat.BoundsCompat {
                    if (animation.typeMask and
                        androidx.core.view.WindowInsetsCompat.Type.ime() != 0
                    ) {
                        animLowerBound = bounds.lowerBound.bottom
                    }
                    return bounds
                }

                override fun onProgress(
                    insets: androidx.core.view.WindowInsetsCompat,
                    runningAnimations: MutableList<androidx.core.view.WindowInsetsAnimationCompat>
                ): androidx.core.view.WindowInsetsCompat {
                    val imeBottom = insets
                        .getInsets(androidx.core.view.WindowInsetsCompat.Type.ime()).bottom
                    // 只认进度帧之间的下降：升起时高度单调上升永不触发；
                    // 拿动画前 inset 当起点会误判（旧键盘高度残留，
                    // 冒烟实证搜索一开就被关）。
                    if (animPrevBottom >= 0 &&
                        imeClosingToZero(animLowerBound, animPrevBottom, imeBottom)
                    ) {
                        cancelSearchNow()
                    }
                    animPrevBottom = imeBottom
                    return insets
                }
            }
            androidx.core.view.ViewCompat.setWindowInsetsAnimationCallback(view, callback)
            onDispose {
                androidx.core.view.ViewCompat.setWindowInsetsAnimationCallback(view, null)
            }
        }
    }
    // 返回分层（Bob 2026-12-27 录屏定版）：键盘/搜索态返回落
    // 结果页（查询保留、底部钮变 ×）；结果页再返回清空回应用
    // 中心初始态；初始态再返回才落 MainScreen 回首页。分类/AI
    // 筛选态返回清空回初始。一层一退，不跳级——此前结果页的
    // 查询没进消费口，第二下返回直接跳主页。
    // 681 返回修复：子级 BackHandler 真机没抢过 MainScreen 的
    // D3 返回（分类态返回直接退首页）。改登记到共享消费口，
    // MainScreen 返回先问这里，都没有才退 D3。
    val backConsume = {
        when (appCenterBackLayer(
            filterActive,
            intentSearchOpen || intentFocused,
            query
        )) {
            AppCenterBackLayer.ClearFilter -> {
                entryEvent(EntryEvent.ClearAll)
                selectedVerb = null
                aiSelected = false
                onQueryFieldChange(TextFieldValue(""))
                intentSearchOpen = false
                intentFocused = false
                focusManager.clearFocus()
                keyboardController?.hide()
                true
            }
            AppCenterBackLayer.CloseSearch -> {
                intentSearchOpen = false
                intentFocused = false
                focusManager.clearFocus()
                keyboardController?.hide()
                true
            }
            AppCenterBackLayer.ClearQuery -> {
                entryEvent(EntryEvent.ClearAll)
                onQueryFieldChange(TextFieldValue(""))
                intentSearchOpen = false
                intentFocused = false
                focusManager.clearFocus()
                keyboardController?.hide()
                true
            }
            AppCenterBackLayer.PassThrough -> false
        }
    }
    androidx.compose.runtime.SideEffect { AppCenterBackState.consume = backConsume }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { AppCenterBackState.consume = null }
    }
    // 列表滑动选了滚动查找（Bob 2027-01-02 v3）：用户滚动
    // 累计约 24dp 即选定，方签随 focus 下沉后锁存收起、停滚
    // 不浮回；分类结果里滑动仍是分类方式签排保留，搜索结果
    // 里滑动仍是搜索方式。程序滚动不走 UserInput 不误触发。
    val entryScrollThresholdPx = with(density) { 24.dp.toPx() }
    val onVerbChipsScroll: (Float, Boolean) -> Unit = { deltaPx, _ ->
        if (entryMethod != EntryMethod.Category &&
            entryMethod != EntryMethod.Search
        ) {
            entryScrollAccumPx += kotlin.math.abs(deltaPx)
            if (entryScrollAccumPx >= entryScrollThresholdPx) {
                entryEvent(EntryEvent.ListScroll)
            }
        }
    }
    val verbChipsVisible = true

    // 字母按下即选了字母查找：方签搜索全收，松手只回搜索
    // 按钮；行左右滑/长按非分类时方签收起让步、分类时保留。
    LaunchedEffect(railPressed) {
        if (railPressed) entryEvent(EntryEvent.LetterPress)
    }
    LaunchedEffect(rowActionActive) {
        if (rowActionActive) entryEvent(EntryEvent.RowAction)
    }
    LaunchedEffect(intentSearchOpen, intentFocused) {
        if (intentSearchOpen || intentFocused) {
            entryEvent(EntryEvent.SearchOpen)
        }
    }
    // 左右滑引导用过写持久标记永不演；只在进入铺开时演，
    // 用户先操作选了别的方式即取消（chipsGuideEnabled 关）。
    var chipsGuideDone by remember {
        mutableStateOf(UiPrefs.hasChipsGuideDone(context))
    }
    val onChipsGuideUsed: () -> Unit = {
        if (!chipsGuideDone) {
            chipsGuideDone = true
            UiPrefs.setChipsGuideDone(context)
        }
    }
    // 点方签选了分类方式：签排保持展开可换签，搜索同排保留；
    // 再点取消回铺开。从搜索展开里点签先收输入键盘，签排落
    // 回底部常驻排，不收进搜索按钮。
    val onChipsSelected: (Boolean) -> Unit = { selected ->
        entryEvent(
            if (selected) EntryEvent.ChipSelect else EntryEvent.ChipCancel
        )
        intentSearchOpen = false
        intentFocused = false
        focusManager.clearFocus()
        keyboardController?.hide()
    }
    // 轨迹跳转/齿轮等非查找操作：非分类时收方签让步。
    val onEntryCollapse: () -> Unit = { entryEvent(EntryEvent.RowAction) }
    val chipsMode = chipsBarMode(
        method = entryMethod,
        searchOpen = intentSearchOpen || intentFocused || imeVisible,
        query = query,
        filterActive = filterActive,
    )

    return AppCenterSearchBack(
        intentSearchOpenState, intentBarCollapsedEffective, verbChipsVisible,
        onVerbChipsScroll, chipsMode, chipsGuideDone, onChipsGuideUsed,
        onChipsSelected, onEntryCollapse,
        chipsGuideEnabled = entryMethod == EntryMethod.Spread
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun AppCenterRootUi(p: AppCenterUiParams) {
    var selectedVerb by p.selectedVerbState
    var aiSelected by p.aiSelectedState
    var intentFocused by p.intentFocusedState
    var intentBoundsInRoot by p.intentBoundsInRootState
    var rootPosInRoot by p.rootPosInRootState
    var morphButtonBoundsInRoot by p.morphButtonBoundsInRootState
    var isLandscapeAc by p.isLandscapeAcState
    var railFocusItem by p.railFocusItemState
    var foldExpandedState by p.foldExpandedStateState
    var foldLastDeclinedN by p.foldLastDeclinedNState
    var popupApp by p.popupAppState
    var draggingDockPkg by p.draggingDockPkgState
    var dockDragOffsetY by p.dockDragOffsetYState
    var dockEditMode by p.dockEditModeState
    var unreadExpanded by p.unreadExpandedState
    var intentSearchOpen by p.intentSearchOpenState
    var showChooser by p.showChooserState
    with(p) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = with(density) {
                    appCenterPageEntranceOffsetDp(pageEntranceProgress).dp.toPx()
                }
            }
            // v0.68.45（走查）：实底纸面——之前透明，主屏大时间透过来盖住列表
            // 430（Bob 2026-11-05 晚亲批纹理方向）：实底纸面换成已批纹理背景
            // （纵向暖灰渐变＋顶部暖光晕＋极淡颗粒，主题感知；竖屏横屏同根 Box，
            // 一处覆盖两面）。
            // 2026-11-29 抽屉半透明（回桌面白闪）：纹理层即唯一遮罩，alpha 0.8，
            // 首页透 20% 出来；0.68.45“仍不透明”的口径就此作废。
            .pageTextureBackground(alpha = AppCenterBackgroundAlpha, bottomLift = true)
            // v0.68.93：点胶囊外释放焦点（观察不消费，列表滚动/点按照旧）
            .onGloballyPositioned { rootPosInRoot = it.positionInRoot() }
            .clearIntentFocusOnOutsideTap(
                focused = { intentFocused },
                targetBoundsInHost = {
                    intentBoundsInRoot?.let { b ->
                        androidx.compose.ui.geometry.Rect(
                            b.left - rootPosInRoot.x,
                            b.top - rootPosInRoot.y,
                            b.right - rootPosInRoot.x,
                            b.bottom - rootPosInRoot.y
                        )
                    }
                },
                focusManager = focusManager,
                keyboardController = keyboardController,
                // 426：按钮位排除——点 morph 按钮不算点外面，否则点 X 时观察者
                // 先清焦点，点击读到已失焦就走设置分支（与按钮抢焦点同为必堵项）。
                extraBoundsInHost = {
                    morphButtonBoundsInRoot?.let { b ->
                        listOf(
                            androidx.compose.ui.geometry.Rect(
                                b.left - rootPosInRoot.x,
                                b.top - rootPosInRoot.y,
                                b.right - rootPosInRoot.x,
                                b.bottom - rootPosInRoot.y
                            )
                        )
                    } ?: emptyList()
                }
            )
    ) {
        AppCenterColumnSection(p)
    // 横屏底部渐隐整幅（含字母区）；竖屏渐隐在列表 Box 内 rail 下。
    if (isLandscapeAc) Box(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .height(IntentBottomFadeHeightDp.dp)
            .background(
                Brush.verticalGradient(
                    colorStops = intentBottomFadeAlphas().mapIndexed { i, a ->
                        (i.toFloat() / (intentBottomFadeAlphas().size - 1)) to
                            pageTextureGradientColors(
                                AILauncherColors.current.isDark, bottomLift = true
                            ).second.copy(alpha = a)
                    }.toTypedArray()
                )
            )
    )
    // F 意图胶囊沉底：底部意图栏浮在列表上，聚焦贴键盘上移
    // （imePadding），横屏居中限宽；小签聚焦隐藏。
    // 必须挂根 Box 做 overlay，不能进 Column：665 曾把 fillMaxSize
    // 的 Box 放进 Column，unweighted 子项先量满全高，weight(1f)
    // 的列表分到 0 高，整列应用不渲染（665-667 真机空白根因）。
        AppCenterBottomBarSection(p)
    } // Box（根）

    // 反馈闭环（Bob 2026-11-06）：大模型仍认不出时，让用户选应用——
    // 标题就是 Bob 给的话“这个场景要用什么应用去响应？”。
    // sheet 挂在 AppCenterContent 层（不挂竖屏/横屏分支），两向共用；
    // 样式跟 idea 说明 sheet（PullUpDock）同一套：Card 底、拖拽柄、横向 20dp。
    if (showChooser) {
        AppCenterChooserSheet(
            chooserApps = chooserApps,
            onChooserPick = onChooserPick,
            onDismiss = { showChooser = false }
        )
    }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun AppCenterColumnSection(p: AppCenterUiParams) {
    var selectedVerb by p.selectedVerbState
    var aiSelected by p.aiSelectedState
    var intentFocused by p.intentFocusedState
    var intentBoundsInRoot by p.intentBoundsInRootState
    var rootPosInRoot by p.rootPosInRootState
    var morphButtonBoundsInRoot by p.morphButtonBoundsInRootState
    var isLandscapeAc by p.isLandscapeAcState
    var railFocusItem by p.railFocusItemState
    var foldExpandedState by p.foldExpandedStateState
    var foldLastDeclinedN by p.foldLastDeclinedNState
    var popupApp by p.popupAppState
    var draggingDockPkg by p.draggingDockPkgState
    var dockDragOffsetY by p.dockDragOffsetYState
    var dockEditMode by p.dockEditModeState
    var unreadExpanded by p.unreadExpandedState
    var intentSearchOpen by p.intentSearchOpenState
    var showChooser by p.showChooserState
    with(p) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size -> isLandscapeAc = size.width > size.height }
            // v0.68.81（Bob）：statusBarsPadding 只在竖屏加——v0.68.75 全去掉后竖屏状态栏错乱
            // v0.68.83（Bob 报）：横屏顶部状态栏与内容重叠——横屏补回顶部 inset（只 Top，
            // 不带侧边，避免 v0.68.75 的"横屏侧边留白"复发）
            // 批B ⑧：竖屏分支改走统一 helper statusBarsTopPadding（与 statusBarsPadding
            // 取值等价）；横屏分支属横屏线领地，原样不动
            .then(
                if (isLandscapeAc) Modifier.windowInsetsPadding(
                    WindowInsets.statusBars.only(WindowInsetsSides.Top)
                ) else Modifier.statusBarsTopPadding()
            )
    ) {
        // 常驻细行（竖屏）：样式固定不闪，只更新徽章与图标轨内容；
        // 横屏不做轨（8 列网格一行滚过 8 个，轨立刻爆满）。
        // v3 一套状态机：列表滑动 focus 0.35（chrome 弱化 20%）、
        // 按住字母 focus 1（chrome 全隐、其他组原位淡出），
        // 点按同形态；位置全不动，只改透明度。
        val effectiveRailFocus = railFocusItem
            ?: railFocusItemFromHome(homeTarget, homeLetter)
        // 修闪＋对齐房子：跨组交叉淡化；选中组组头中心与字母列
        // 房子槽中心同线——锚点滚到视口顶＋列表整体下移定位线，
        // 松手下移与滚动补偿同步收回（见 RailFocus.kt）。
        val railFocus = rememberRailFocusAssembly(
            scrolling = listState.isScrollInProgress,
            effectiveRailFocus = effectiveRailFocus,
            azLetters = azGroups.mapTo(mutableSetOf()) { it.first },
            hiddenUnlocked = hiddenUnlocked,
            reduceMotion = reduceMotion,
        )
        val railFocusState = railFocus.focusState
        val focusSection = railFocus.focusSection
        var listBoxHeightPx by remember { mutableIntStateOf(0) }
        val railSlotCount = remember(
            dockApps, letters, hiddenApps, foldVisible, unreadVisible
        ) {
            buildRailItems(
                dockApps.isNotEmpty(), letters, hiddenApps.isNotEmpty(),
                hasFold = foldVisible, hasUnread = unreadVisible,
            ).size
        }
        val focusLinePx = with(density) {
            railHouseSlotCenterYPx(
                containerHeightPx = (listBoxHeightPx -
                    RAIL_BOTTOM_INSET_DP.dp.toPx()).coerceAtLeast(0f),
                fraction = RAIL_FRACTION_PORTRAIT,
                slotCount = railSlotCount,
                maxRowHeightPx = 32.dp.toPx(),
            ) - (AppCenterGroupHeaderHeightDp / 2).dp.toPx() -
                // 锚点落视口顶时组头还隔着列表顶部内边距，
                // 不减组头中心会低一截（冒烟量像素差 8.6dp 实证）
                AppCenterListTopPaddingDp.dp.toPx()
        }
        val railTranslation = rememberRailFocusTranslation(
            focused = focusSection != null,
            houseLinePx = focusLinePx,
        ) { delta -> listState.scrollBy(delta) }
        // 主屏 picker 落位（原 AppCenter.kt effect 搬入，与下移
        // 状态同段才能夹尾部组）：锚点到视口顶＋下移对齐房子，
        // 与应用中心 rail 同一套；横屏走横屏自己的 effect。
        LaunchedEffect(homeTarget, homeLetter, letterAnchors, isLandscapeAc) {
            if (isLandscapeAc) return@LaunchedEffect
            resolveHomeTargetAnchor(
                homeTarget, homeLetter, letterAnchors,
                fav = 0, hidden = hiddenHeaderIndex,
            )?.let { anchor ->
                listState.scrollToItem(anchor, 0)
                withFrameNanos { }
                railTranslation.onLanded(
                    focusLinePx,
                    listState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == anchor }?.offset ?: 0,
                )
            }
        }
        if (!isLandscapeAc) {
            AppCenterStickyTrailRow(
                trail = stickyTrail,
                searching = searching,
                searchCount = displayResults?.size ?: 0,
                reduceMotion = reduceMotion,
                railFocusItem = railFocusItem,
                focusState = railFocusState,
                onLaunchApp = { launchApp(it) },
                onJumpToSection = { section ->
                    // 轨迹跳转是滚动查找：方签收起让步（分类时保留）
                    onEntryCollapse()
                    scope.launch { listState.animateScrollToItem(section.headerIndex) }
                },
                dimmed = filterActive,
                settingsGearOffsetPx = settingsGearOffsetPx,
                onOpenSettings = onOpenSettings
            )
        }

        // C 方签融合：动词签移到底部与搜索同排（见底部栏），
        // 顶部不再另起整行大圆签。
        // v0.68.62（Bob）：横屏双栏——左索引右网格，竖屏用原单列
        if (isLandscapeAc) {
            AppCenterLandscape(
                azGroups = azGroups,
                // 筛选扁平（Bob 2026-12-29）：过滤后应用少，再按
                // 字母分割一屏只剩一两个；筛选态直接平铺 verbApps
                // （已按未读降序），不分组标、8 列铺满。
                flatApps = if (filterActive) verbApps else null,
                filterActive = filterActive,
                filterTitle = when {
                    displayResults != null ->
                        keywordFilterTitle(filterQuery, displayResults.size)
                    aiSelected -> aiFilterTitle(verbApps.size)
                    selectedVerb != null ->
                        verbFilterTitle(selectedVerb!!, verbApps.size)
                    else -> null
                },
                reduceMotion = reduceMotion,
                onListScrollDelta = { deltaPx, atTop ->
                    onVerbChipsScroll(deltaPx, atTop)
                },
                letters = letters,
                totalCount = displayResults?.size ?: azApps.size,
                favApps = if (!filterActive) dockApps else emptyList(),
                hiddenApps = hiddenApps,
                hiddenUnlocked = hiddenUnlocked,
                // 折叠组（419/421）：状态由调用点传入（横屏不另起一套）；
                // foldMembers 已含压制与 N>0 门，横屏直接用。
                foldApps = if (!filterActive) foldMembers else emptyList(),
                // 未读组：状态由调用点传入（横屏不另起一套）；unreadApps
                // 已按未读数排好序、含 N>0 门，横屏直接用。
                // 横屏图标网格（Bob 2026-11-22 定稿）：预览文案 / 显示名 /
                // 左滑清理 / 右滑关通知在格子里不用，签名已去掉，竖屏仍用
                // 调用点算好的同一份（见竖屏 AppCenterContent 调用点）。
                unreadApps = if (!filterActive) unreadApps else
                    unreadApps.filter { app -> verbApps.any { it.packageName == app.packageName } },
                activeNotifPkgs = activeNotifPkgs,
                foldExpanded = foldExpandedState,
                onToggleFold = {
                    val next = !foldExpandedState
                    foldExpandedState = next
                    UiPrefs.setFoldExpanded(context, next)
                },
                // 折叠组（421 安静版）：组底“取消折叠”——与竖屏同一双写逻辑
                // （压制＋收起，重现时默认仍是收着的）。
                onUnfold = {
                    UiPrefs.setFoldLastDeclinedN(context, inactiveTargets.size)
                    foldLastDeclinedN = inactiveTargets.size
                    foldExpandedState = false
                    UiPrefs.setFoldExpanded(context, false)
                },
                onUnlockHiddenApps = { unlockHiddenApps() },
                onLaunch = launchApp,
                onOpenUnreadApp = openUnreadApp,
                onUnreadRowOpened = scheduleUnreadCancelAfterOpen,
                onLongPress = { popupApp = it },
                onOpenSettings = onOpenSettings,
                // v0.68.82（横屏专项第 1 项）：两套手势对齐竖屏（底部上滑已删）
                onPullDownToD2 = { onPullDownState.value() },
                onHeaderSwipeRight = { onHeaderSwipeRightState.value() },
                // F2 销账（线 C）：横屏搜索契约与竖屏统一——状态层 TextFieldValue
                // 直传（不再手工包 TFV：旧写法 composition 恒为 null，绕过了
                // 状态层的 composing 暂停守卫，拼音未上屏时过滤会乱跳）、
                // 组件/提交/焦点礼仪与竖屏同一套（见 AppCenterLandscape）
                searchFieldValue = queryField,
                onSearchFieldChange = { p.onQueryFieldChange(it) },
                // 反馈闭环（Bob 2026-11-06）：横屏也用 displayResults
                // （LLM 重试结果要进横屏列表），空态重试提示两向共用。
                searchResults = displayResults,
                onSearchSubmit = {
                    // 意图清理（Bob 2026-11-08 23:38）：横屏胶囊提交（键盘 Done）
                    // 只收键盘，不再问大模型。
                    focusManager.clearFocus()
                    keyboardController?.hide()
                },
                // 应用中心升级：横屏空结果文案区分"索引加载中"与"真无匹配"
                indexLoading = catalog == null && query.isNotBlank(),
                // 横屏首页修：把主屏 picker 会话状态透传给横屏 rail 门（同竖屏 AppCenter.kt:1419）
                homeTarget = homeTarget,
                // 2026-12-03（主页触发横屏跟手）：主屏 picker 当前字母与 homeTarget 一起透传，
                // 横屏 homeTarget effect 按它瞬时落位（竖屏 v0.67.13 同款）。
                homeLetter = homeLetter,
                onRailFocusChange = { railFocusItem = it },
                onGridScrollingChange = { p.landscapeScrollingState.value = it },
                // 反馈闭环（Bob 2026-11-06）：横屏空态重试提示——
                // 与竖屏同一状态、同一触发口径、同一行。
                showRetryPrompt = showRetryPrompt,
                retryLoading = retryLoading,
                onRetryClick = onRetryClick,
                // 443：横屏空态市场指引——与竖屏同一状态、同一行。
                marketGuideTerm = marketGuideTerm,
                onMarketGuideClick = onMarketGuideClick,
                onSearchFocusChanged = { intentFocused = it },
                // 425 齿轮 morph：横屏复用竖屏同一 intentFocused（只读传入，不另起状态）
                searchFocused = intentFocused,
                onSearchPositioned = { intentBoundsInRoot = it },
                // 426：横屏 morph 按钮位 bounds 回传（与竖屏同一排除状态，见根 Box 观察者）
                onMorphButtonPositioned = { morphButtonBoundsInRoot = it },
                bottomContentPaddingDp = appCenterBottomBarPaddingDp(if (intentChip != null) 1 else 0, intentBarCollapsedEffective, false),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
            // A 底部留带（Bob 2026-12-28）：签可见时网格视口底部
            // 留出签带高（签行 48＋底距 12，高置信签再加 44），
            // 应用永不被签挡；上滑签照常隐藏，留带动画收回，
            // 网格多露一行、已有行不跳。搜索态输入框在右上，
            // 不留带。
            val landscapeChipsBandDp by animateIntAsState(
                targetValue = if (verbChipsVisible &&
                    chipsBarShowsChips(chipsMode) &&
                    (presentVerbs.isNotEmpty() || aiApps.isNotEmpty())
                ) 60 + if (intentChip != null) 44 else 0 else 0,
                animationSpec = tween(
                    if (reduceMotion) 0 else 240,
                    easing = FastOutSlowInEasing
                ),
                label = "landscapeChipsBand"
            )
            Spacer(modifier = Modifier.height(landscapeChipsBandDp.dp))
        } else {
        // ---- 单列表：分类区在上，A-Z 列表直接在下 ----
        // v0.41.8：clipToBounds——悬停字母被顶走时不画出列表区域，不会跑到搜索栏上面（Bob）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
                // 冒烟锚点：按住 rail 聚焦中（原列表，无覆盖层）
                .then(
                    if (effectiveRailFocus != null)
                        Modifier.testTag("rail_wave_focus") else Modifier
                )
                // 字母导航等高（Bob 2026-10-25 追问）：列表容器实测高写给首页选择器
                // 做等高来源；键盘弹出时刊头标题区隐藏、容器高会变，只在键盘收起时采。
                .onSizeChanged {
                    listBoxHeightPx = it.height
                    if (!imeVisible) UiPrefs.appCenterListHeightPx.value = it.height
                }
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    // 冒烟断言锚点：列表高度必须占屏高大头，防 665 式
                    // weight 分到 0 高整列空白（齿轮在场断言抓不到）。
                    .testTag("appcenter_list")
                    .fillMaxSize()
                    // 应用中心升级：composing 期间结果区降透明度至 0.6（Bob 定稿③）
                    .graphicsLayer {
                        alpha = if (composingDim) 0.6f else 1f
                        // 聚焦下移对齐房子线（绘制期读，不重组）
                        translationY = railTranslation.translationPx
                    }
                    .nestedScroll(nested)
                    .nestedScroll(rememberScrollDeltaConnection(
                        onVerbChipsScroll
                    ) {
                        listState.firstVisibleItemIndex == 0 &&
                            listState.firstVisibleItemScrollOffset == 0
                    }),
                // v0.41.7：列表不再统一 padding（之前字母头用负 offset 伸进左留白，
                // 在某些行渲染异常）；改为每项各自加正向 padding——应用行保持
                // 72dp 左缩进 + 64dp 右缩进（左隐形触发区/右 rail 避让），字母头占满宽
                verticalArrangement = Arrangement.spacedBy(2.dp),
                // v0.40.0：底部留出手势条高度，避免末行被手势条盖住
                contentPadding = PaddingValues(
                    top = AppCenterListTopPaddingDp.dp,
                    bottom = appCenterBottomBarPaddingDp(if (intentChip != null) 1 else 0, intentBarCollapsedEffective, false).dp
                )
            ) {
                val results = displayResults
                // 681 崩溃修复：LazyList interval 在 derivedState 里重算，
                // lambda 捕获的 filterActive 是旧组合值，而 aiSelected/
                // selectedVerb 是状态现读——重复点 AI 取消时旧 true +
                // 新 false/null 拼出 selectedVerb!! NPE。进列表前把
                // 筛选三元组快照成普通值，标题只用快照且不强制解包。
                val filterSnapshot = filterActive
                val aiSnapshot = aiSelected
                val verbSnapshot = selectedVerb
                if (results != null) {
                    AppCenterSearchResultsSection(
                        results = results,
                        filterQuery = filterQuery,
                        catalog = catalog,
                        marketGuideTerm = marketGuideTerm,
                        onMarketGuideClick = onMarketGuideClick,
                        showRetryPrompt = showRetryPrompt,
                        retryLoading = retryLoading,
                        onRetryClick = onRetryClick,
                        actions = rowActions
                    )
                } else if (filterSnapshot && (aiSnapshot || verbSnapshot != null)) {
                AppCenterVerbSection(
                    title = if (aiSnapshot || verbSnapshot == null) aiFilterTitle(verbApps.size)
                        else verbFilterTitle(verbSnapshot, verbApps.size),
                    hint = if (aiSnapshot) "没搜对？长按应用可标记为 AI 应用"
                        else "没搜对？长按应用换个分类",
                    apps = verbApps,
                    unreadPreviews = unreadPreviews,
                    unreadDisplayNames = unreadDisplayNames,
                    activeNotifPkgs = activeNotifPkgs,
                    onClearUnreadNotifications = onClearUnreadNotifications,
                    onDisableAppNotifications = onDisableUnreadNotifications,
                    actions = rowActions
                )
                item { Spacer(modifier = Modifier.height(16.dp)) }
                } else {
                AppCenterDockSection(
                    groupAlpha = railFocus.groupAlpha(RailItem.Star),
                    dockApps = dockApps,
                    dockOrder = dockOrder,
                    draggingDockPkg = draggingDockPkg,
                    onDraggingDockPkgChange = { draggingDockPkg = it },
                    dockDragOffsetY = dockDragOffsetY,
                    onDockDragOffsetYChange = { dockDragOffsetY = it },
                    density = density,
                    actions = rowActions,
                    dockEditMode = dockEditMode,
                    onToggleDockEditMode = {
                        dockEditMode = !dockEditMode
                    }
                )
                // A-Z 列表（v0.41.0 B 方案）
                // v0.41.8：每组 = 应用行 + 组间间距（字母不再独占一行，Bob）。
                // 每组首行左侧留白放幽灵字母（正向 padding，不用负 offset）；
                // 滚上去的应用收进常驻细行的图标轨（见 AppCenterStickyTrailRow）
                // 应用中心升级：catalog 为空时显示加载弱提示（替代空列表）
                if (catalog == null) {
                    item(key = "catalog-loading") {
                        Text(
                            text = "正在帮你找应用…",
                            fontSize = AILauncherType.Callout.fontSize,
                            color = AILauncherColors.current.Hint,
                            modifier = Modifier.padding(
                                top = 32.dp, start = AppCenterIconAxisDp.dp, end = AppCenterRowEndDp.dp
                            )
                        )
                    }
                }
                AppCenterUnreadSection(
                    groupAlpha = railFocus.groupAlpha(RailItem.Unread),
                    unreadApps = unreadApps,
                    unreadPreviews = unreadPreviews,
                    unreadDisplayNames = unreadDisplayNames,
                    activeNotifPkgs = activeNotifPkgs,
                    onClearUnreadNotifications = onClearUnreadNotifications,
                    onDisableAppNotifications = onDisableUnreadNotifications,
                    unreadVisible = unreadVisible,
                    actions = rowActions,
                    entranceBase = dockSectionSize,
                    unreadExpanded = unreadExpanded,
                    onToggleUnreadExpanded = { unreadExpanded = !unreadExpanded }
                )
                AppCenterLetterGroupsSection(
                    groupAlphaFor = { letter -> railFocus.groupAlpha(RailItem.Letter(letter)) },
                    azGroups = azGroups,
                    isLandscapeAc = isLandscapeAc,
                    actions = rowActions,
                    entranceBase = dockSectionSize + unreadSectionSize
                )
                AppCenterFoldSection(
                    groupAlpha = railFocus.groupAlpha(RailItem.Fold),
                    foldMembers = foldMembers,
                    foldVisible = foldVisible,
                    foldExpandedState = foldExpandedState,
                    onFoldExpandedChange = { foldExpandedState = it },
                    onFoldLastDeclinedNChange = { foldLastDeclinedN = it },
                    inactiveTargets = inactiveTargets,
                    actions = rowActions
                )
                AppCenterHiddenSection(
                    groupAlpha = railFocus.groupAlpha(RailItem.Eye),
                    hiddenApps = hiddenApps,
                    hiddenUnlocked = hiddenUnlocked,
                    inactiveTargets = inactiveTargets,
                    azApps = azApps,
                    onUnlockHiddenApps = unlockHiddenApps,
                    onUnhideApp = unhideApp,
                    actions = rowActions
                )
                item { Spacer(modifier = Modifier.height(16.dp)) }
                } // else 非搜索态：分类区 + A-Z 列表
            }
            // 底部渐隐整幅含字母区（Bob 2026-12-24）：画在列表上、
            // rail 下，rail 在上层深色可读可拖；不用 BlendMode。
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(IntentBottomFadeHeightDp.dp)
                    .background(
                        Brush.verticalGradient(
                            colorStops = intentBottomFadeAlphas().mapIndexed { i, a ->
                                (i.toFloat() / (intentBottomFadeAlphas().size - 1)) to
                                    pageTextureGradientColors(
                                        AILauncherColors.current.isDark, bottomLift = true
                                    ).second.copy(alpha = a)
                            }.toTypedArray()
                        )
                    )
            )
            // v3：无覆盖层——聚焦就是原列表滚动＋其他组原位淡出
            AppCenterRailSection(
                listScrolling = listState.isScrollInProgress,
                listState = listState,
                letters = letters,
                letterAnchors = letterAnchors,
                dockApps = dockApps,
                hiddenApps = hiddenApps,
                foldVisible = foldVisible,
                unreadVisible = unreadVisible,
                foldHeaderIndex = foldHeaderIndex,
                hiddenHeaderIndex = hiddenHeaderIndex,
                unreadFirstIndex = unreadFirstIndex,
                homeTarget = homeTarget,
                searchResults = searchResults,
                filterActive = filterActive,
                flashTick = flashTick,
                flashTarget = flashTarget,
                scope = scope,
                hapticView = hapticView,
                hiddenUnlocked = hiddenUnlocked,
                onHeaderSwipeRight = { onHeaderSwipeRightState.value() },
                onUnlockHiddenApps = unlockHiddenApps,
                onRailFocusChange = { railFocusItem = it },
                focusLinePx = focusLinePx,
                onFocusLanded = { anchorOffsetPx ->
                    railTranslation.onLanded(focusLinePx, anchorOffsetPx)
                }
            )
        }
    }



    } // Column
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun androidx.compose.foundation.layout.BoxScope.AppCenterBottomBarSection(
    p: AppCenterUiParams
) {
    var selectedVerb by p.selectedVerbState
    var aiSelected by p.aiSelectedState
    var intentFocused by p.intentFocusedState
    var intentBoundsInRoot by p.intentBoundsInRootState
    var rootPosInRoot by p.rootPosInRootState
    var morphButtonBoundsInRoot by p.morphButtonBoundsInRootState
    var isLandscapeAc by p.isLandscapeAcState
    var railFocusItem by p.railFocusItemState
    var foldExpandedState by p.foldExpandedStateState
    var foldLastDeclinedN by p.foldLastDeclinedNState
    var popupApp by p.popupAppState
    var draggingDockPkg by p.draggingDockPkgState
    var dockDragOffsetY by p.dockDragOffsetYState
    var dockEditMode by p.dockEditModeState
    var unreadExpanded by p.unreadExpandedState
    var intentSearchOpen by p.intentSearchOpenState
    var showChooser by p.showChooserState
    with(p) {
    // 横屏双手分工（Bob 2027-01-02 v3）：整栏整幅挂载，签带
    // 底部左拇指弧、搜索右上常驻，输入框右上键盘停哪都不挡。
    val landscapeSearchTop = isLandscapeAc
    // 展开态进字母 focus 先收键盘与签排（首进展开稿状态表）：
    // 按住字母时底部回搜索态随 focus 下沉，不与键盘同屏。
    LaunchedEffect(railFocusItem) {
        if (railFocusItem != null && intentSearchOpen) {
            intentSearchOpen = false
            intentFocused = false
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }
    // 点选收起底部：分类签/搜索随同一 focus 下沉收起（见
    // bottomChipsCollapse/bottomSearchCollapse），不再整栏只淡。
    val bottomFocusState = rememberRailFocusState(
        scrolling = if (isLandscapeAc) p.landscapeScrollingState.value
            else listState.isScrollInProgress,
        railPressed = railFocusItem != null || homeTarget != null,
        reduceMotion = reduceMotion,
    )
    AppCenterIntentBottomBar(
            chip = intentChip,
            onChipClick = { chip ->
                if (chip is IntentChip.Navigate) {
                    try {
                        context.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse(
                                    "geo:0,0?q=" + android.net.Uri.encode(
                                        chip.location.trim()
                                    )
                                )
                            )
                        )
                    } catch (_: Exception) {
                    }
                } else if (chip is IntentChip.Card) {
                val action = chip.card.action
                if (action is SmartCardAction.CreateReminder) {
                    if (createCalendarReminder(context, action)) {
                        SmartCardRepository.recordMemorySignal(
                            context, chip.card,
                            com.bobot.ailauncher.data.MemorySignal.HANDLED
                        )
                        SmartCardRepository.markReminderCreated(
                            context, chip.card
                        )
                    }
                } else {
                    SmartCardActions.performAction(context, chip.card)
                }
                }
            },
            verbPresent = presentVerbs,
            selectedVerb = selectedVerb,
            onSelectVerb = {
                selectedVerb = it
                if (it != null) aiSelected = false
                // 点方签选了分类方式签排保持展开可换签；再点
                // 取消回铺开。查询一并清，同一入口不叠加。
                onQueryFieldChange(TextFieldValue(""))
                onChipsSelected(it != null)
            },
            aiPresent = aiApps.isNotEmpty(),
            aiSelected = aiSelected,
            onSelectAi = {
                aiSelected = !aiSelected
                if (aiSelected) selectedVerb = null
                onQueryFieldChange(TextFieldValue(""))
                onChipsSelected(aiSelected)
            },
            verbChipsVisible = verbChipsVisible,
            onClearFilterAndQuery = {
                selectedVerb = null
                aiSelected = false
                onQueryFieldChange(TextFieldValue(""))
                // 清空回初始重新铺开
                onChipsSelected(false)
            },
            onCancelSearch = {
                // 「取消」一步回初始（Bob 2026-12-27）：不经结果页，
                // 查询与筛选一并清空，重新铺开。
                selectedVerb = null
                aiSelected = false
                onQueryFieldChange(TextFieldValue(""))
                onChipsSelected(false)
            },
            collapsed = intentBarCollapsedEffective,
            snapCollapse = false,
            reduceMotion = reduceMotion,
            isLandscape = isLandscapeAc,
            onExpandSearch = { intentSearchOpen = true },
            queryField = queryField,
            onQueryFieldChange = { p.onQueryFieldChange(it) },
            onCapsuleSubmit = {
                focusManager.clearFocus()
                keyboardController?.hide()
            },
            intentFocused = intentFocused,
            onIntentFocusedChange = {
                intentFocused = it
                // 取消返回回按钮态（Bob 2026-12-26）：失焦即关搜索
                // 回方签排＋搜索钮，查询保留由 × 清空，不再留顶栏。
                if (!it) intentSearchOpen = false
            },
            onIntentBoundsChange = { intentBoundsInRoot = it },
            onMorphButtonBoundsChange = { morphButtonBoundsInRoot = it },
            focusManager = focusManager,
            onOpenSettings = onOpenSettings,
            railFocusState = bottomFocusState,
            chipsMode = chipsMode,
            chipsGuideDone = chipsGuideDone,
            onChipsGuideUsed = onChipsGuideUsed,
            chipsGuideEnabled = chipsGuideEnabled,
            modifier = Modifier
                .align(
                    if (landscapeSearchTop) Alignment.TopCenter
                    else Alignment.BottomCenter
                )
                .then(
                    if (isLandscapeAc) Modifier.fillMaxSize()
                    else Modifier.fillMaxWidth()
                )
                .then(
                    // 横屏搜索框留状态栏位（Bob 2026-12-29 真机重叠）：
                    // 不能用 statusBarsPadding——根 Box 里先组合的
                    // Column 已用 windowInsetsPadding 消费掉 statusBars
                    // inset，后组合的本栏再读只剩 0，框贴到屏顶压住
                    // 状态栏图标。改直读原始 inset 值加 padding，
                    // 不走消费链。
                    if (landscapeSearchTop) Modifier.padding(
                        top = with(p.density) {
                            WindowInsets.statusBars.getTop(p.density).toDp()
                        }
                    )
                    else Modifier.imePadding()
                )
                // 输入态 B：展开顶栏底边贴 IME 上沿零间隙，不加导航栏
                // 与底距（ime inset 已含导航区）；键盘收起时顶栏（有字
                // 保留）与收起图标都让开手势条，图标另留 12dp 底距。
                .then(
                    if (landscapeSearchTop || imeVisible) Modifier
                    else Modifier.navigationBarsPadding()
                        .padding(
                            bottom = if (intentBarCollapsedEffective) 12.dp
                            else 0.dp
                        )
                )
    )
    }
}
