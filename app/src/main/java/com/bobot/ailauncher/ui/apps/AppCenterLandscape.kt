@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.bobot.ailauncher.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.bobot.ailauncher.data.AppCatalog
import com.bobot.ailauncher.data.AppInfo
import com.bobot.ailauncher.data.UiPrefs
import com.bobot.ailauncher.ui.components.AppBadge
import com.bobot.ailauncher.ui.components.AppIconImage
import com.bobot.ailauncher.ui.home.IntentCapsuleField
import com.bobot.ailauncher.ui.theme.AILauncherColors
import com.bobot.ailauncher.ui.theme.AILauncherType
import com.bobot.ailauncher.ui.theme.confirmHaptic
import com.bobot.ailauncher.ui.theme.tickHaptic
import kotlinx.coroutines.launch

/**
 * v0.68.66（Bob）：横屏应用中心 v4。
 * v0.68.73（Bob）：字母导航移到右侧（同竖屏）+ 显示完整 A-Z；
 *   字母头占一个完整应用行位（68.dp），融入应用流。
 * - 右 A-Z 全高数列：点按 + 按住上下滑动快速定位（drag → 字母 → 横滚）
 * - 应用区：竖排流——字母占首行位，一列排满往右续列（续列无头），不嵌套滚动
 */
@Composable
internal fun AppCenterLandscape(
    azGroups: List<Pair<Char, List<AppInfo>>>,
    // 筛选扁平应用（非 null 即筛选态）：平铺不按字母分割，
    // 8 列铺满；null 为初始分组网格。
    flatApps: List<AppInfo>? = null,
    letters: List<Char>,
    totalCount: Int,
    favApps: List<AppInfo> = emptyList(),
    hiddenApps: List<AppInfo> = emptyList(),
    // 横屏隐藏补齐（Bob 2026-10-24，竖屏同款）：解锁状态与解锁回调由
    // 调用点（AppCenter.kt）传入竖屏已有的状态源，不得另起一套。
    hiddenUnlocked: Boolean = false,
    onUnlockHiddenApps: () -> Unit = {},
    // 折叠组（419/421）：状态由调用点传入（竖屏同款，不得另起一套）；
    // foldApps 已含压制与 N>0 门，横屏直接用。
    foldApps: List<AppInfo> = emptyList(),
    foldExpanded: Boolean = false,
    // 未读组（Bob 2026-11-07 晚）：状态由调用点传入（竖屏同款，不得另起一套）；
    // unreadApps 已按未读数排好序、含 N>0 门，横屏直接用。
    unreadApps: List<AppInfo> = emptyList(),
    // 未读组（横屏图标网格，Bob 2026-11-22 定稿）：网格里没有预览小字，
    // 未读只用图标角标表示——unreadPreviews / unreadDisplayNames 不再
    // 用（竖屏仍用，调用点继续算）；左滑清理在格子里放不下（触发距离
    // 120dp 比格子宽），点按打开＋取消仍走 onOpenUnreadApp /
    // onUnreadRowOpened——onClearNotifications / onDisableAppNotifications
    // 不再用（竖屏仍用，调用点继续算）。四者已从签名去掉。
    activeNotifPkgs: Set<String> = emptySet(),
    onToggleFold: () -> Unit = {},
    // 折叠组（421 安静版）：组底“取消折叠”——调用点传入竖屏同一双写逻辑。
    onUnfold: () -> Unit = {},
    // 打开 + 清除（Bob 2026-11-08 23:20）：未读行点按要像点通知栏通知一样，
    // 成功打开时取消通知——调用点传 ::launchApp（Boolean），未读行处按
    // opened 门控取消；其余行只透传（Boolean→Unit 是 Kotlin 允许的
    // Unit 适配，LandscapeGridAppCell 的 onLaunch 仍是 (AppInfo) -> Unit）。
    onLaunch: (AppInfo) -> Boolean,
    // 未读行点按的“打开”（Bob 2026-11-08 23:49）：优先发通知自己的
    // contentIntent 直达会话/消息，没有或失败时退回普通打开应用
    // （调用点 AppCenter.kt 的 openUnreadApp）。默认 = onLaunch（普通打开），
    // 调用点传入通知感知的版本；只未读行用。
    onOpenUnreadApp: (AppInfo) -> Boolean = onLaunch,
    // 未读格点按的“取消”那一半（Bob 2026-11-09 12:20 ②）：先打开、确认应用
    // 真的到了前台再取消（调用点 AppCenter.kt 的 scheduleUnreadCancelAfterOpen）。
    // 默认空操作（只未读格点按用，调用点传入）；网格里没有左滑清理，
    // 点按打开＋取消是格子里唯一的清理路径。
    onUnreadRowOpened: (AppInfo) -> Unit = {},
    onLongPress: (AppInfo) -> Unit,
    onOpenSettings: () -> Unit,
    // v0.68.82（横屏专项第 1 项）：两套手势对齐竖屏（底部上滑已删）
    onPullDownToD2: () -> Unit,
    onHeaderSwipeRight: () -> Unit,
    // F2 销账（线 C）：搜索契约与竖屏统一——同一 IntentCapsuleField 组件
    // （showClearButton 变体）、同一 TextFieldValue 状态层（composing 守卫 /
    // 120ms 防抖 / AppSearchIndex 过滤语义对横屏同样生效），本文件只保留
    // 横屏布局（网格 + 字母轨），不再自绘搜索框、不再走裸 String 契约
    searchFieldValue: TextFieldValue,
    onSearchFieldChange: (TextFieldValue) -> Unit,
    searchResults: List<AppInfo>?,
    onSearchSubmit: () -> Unit,
    // 应用中心升级：索引加载中标记（空结果文案区分"索引加载中"与"真无匹配"）
    indexLoading: Boolean = false,
    // 反馈闭环（Bob 2026-11-06）：空态重试提示——调用点（AppCenter.kt）
    // 传入竖屏同一状态、同一触发口径、同一行（FeedbackRetryRow），横屏不另算。
    showRetryPrompt: Boolean = false,
    retryLoading: Boolean = false,
    onRetryClick: () -> Unit = {},
    // 443：横屏空态市场指引——调用点（AppCenter.kt）传入竖屏同一状态、
    // 同一行（MarketGuideRow），横屏不另算、不另起状态。
    marketGuideTerm: String? = null,
    onMarketGuideClick: () -> Unit = {},
    // 与竖屏同一套焦点礼仪（v0.68.93）：焦点外报 + 范围捕获，
    // 供 AppCenter 根 Box 的点外部清焦观察者使用
    onSearchFocusChanged: (Boolean) -> Unit = {},
    // 425 齿轮 morph：调用点传入的当前焦点值（与 onSearchFocusChanged 同源，只读不写）
    searchFocused: Boolean = false,
    onSearchPositioned: (Rect) -> Unit = {},
    // 426（Bob 2026-11-04 点 X 回设置页）：morph 按钮位 bounds 回传，调用点
    // 记入同一排除状态（见 AppCenter 根 Box 观察者的 extraBoundsInHost）
    onMorphButtonPositioned: (Rect) -> Unit = {},
    // 横屏首页修（Bob 2026-10-25）：主屏 picker 会话状态（由调用点透传竖屏已有的
    // UiPrefs.homeRailTarget collectAsState 值）；rail 门与竖屏 AppCenter.kt:1419 同款——
    // 进场手势未松手时只显示首页 picker rail，松手后 dismissPicker 置 null，
    // 应用中心自己的 rail 再出现。默认 null 保持旧调用点行为不变。
    homeTarget: UiPrefs.HomeRailTarget? = null,
    // 2026-12-03（主页触发横屏跟手）：主屏 picker 当前字母（由调用点透传竖屏已有的
    // UiPrefs.homeRailLetter collectAsState 值）；与 homeTarget 一起驱动下文的
    // homeTarget effect——手指不松开时字母一变网格就瞬时落位（竖屏 v0.67.13 同款）。
    // 默认 null 保持旧调用点行为不变。
    homeLetter: Char? = null,
    // F 意图胶囊沉底：底部意图栏占高，网格底部留白防末行被盖
    bottomContentPaddingDp: Int = 96,
    // C 方签融合：动词签在底部栏与搜索同排（横屏同口径），
    // 网格滚动上报给调用点做上滑收签。分类/AI 筛选态隐藏
    // 字母导航（与竖屏同口径，Bob 2026-12-27）。
    filterActive: Boolean = false,
    // 横屏双手分工（Bob 2026-12-28 批准设计稿）：筛选/搜索态顶部
    // 标题完整词（同竖屏 verbFilterTitle 口径，调用点算好传入），
    // 与吸顶轨同高互斥，切换不跳高；null 为初始态出轨。
    filterTitle: String? = null,
    reduceMotion: Boolean = false,
    onListScrollDelta: (Float, Boolean) -> Unit = { _, _ -> },
    // 安静版：rail 聚焦/网格滚动上报调用点（底栏弱化与竖屏同口径）
    onRailFocusChange: (RailItem?) -> Unit = {},
    onGridScrollingChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val onPullDownToD2State = rememberUpdatedState(onPullDownToD2)
    val onHeaderSwipeRightState = rememberUpdatedState(onHeaderSwipeRight)
    val gridState = rememberLazyGridState()
    var railFocusItem by remember { mutableStateOf<RailItem?>(null) }
    val effectiveRailFocus = railFocusItem
        ?: railFocusItemFromHome(homeTarget, homeLetter)
    // v3 一套状态机（与竖屏同一份 RailWaveSpec）：网格滑动
    // focus 0.35、按住字母 focus 1，其他组原位淡出无覆盖层。
    val railFocusState = rememberRailFocusState(
        scrolling = gridState.isScrollInProgress,
        railPressed = effectiveRailFocus != null,
        reduceMotion = reduceMotion,
    )
    val focusSection = railFocusSection(
        effectiveRailFocus,
        azGroups.mapTo(mutableSetOf()) { it.first },
        hiddenUnlocked,
    )
    fun groupAlpha(section: RailItem?): () -> Float = {
        railOtherGroupAlpha(
            railFocusState.value,
            isSelected = section != null && focusSection == section,
            hasSelection = focusSection != null,
        )
    }
    LaunchedEffect(gridState.isScrollInProgress) {
        onGridScrollingChange(gridState.isScrollInProgress)
    }
    // 下拉回 D2 与竖屏同口径（overscroll 余量累计，Bob 2026-12-27）：
    // 此前横屏只有已退场的顶栏下滑，网格到顶再拉不动。
    val pullDownConnection = rememberPullDownConnection(gridState) {
        onPullDownToD2State.value()
    }
    // 横屏挖孔留白（Bob 2026-10-24）：横屏下左侧是竖屏状态栏位置
    // （摄像头/刘海），此前内容顶到左边缘、第一列会被挖孔遮挡。
    // 取系统 displayCutout inset，不写死数值；无挖孔的设备/模拟器上
    // inset 为 0，布局与此前逐像素一致（CI 证据因此继续有效）。
    // 列区起始留白 = max(16dp, 挖孔左侧 inset)：16dp 是现有列区水
    // 平留白；容器级统一加（cutoutLeft - 16dp）的正部——header 行与
    // 列区同量右移，相对位置不变，不引入新错位。
    // 注：getLeft/getRight 需显式传 layoutDirection；本文件全部按 LTR
    // 布局（start 即物理左），故传 Ltr，与现有 padding(start=…) 口径一致。
    val cutoutLeft = with(density) { WindowInsets.displayCutout.getLeft(density, LayoutDirection.Ltr).toDp() }
    val cutoutRight = with(density) { WindowInsets.displayCutout.getRight(density, LayoutDirection.Ltr).toDp() }
    val contentStartExtra = (cutoutLeft - 16.dp).coerceAtLeast(0.dp)
    // 横屏 rail 房子上拉（Bob 2026-10-24：与竖屏一致补房子项）：进度由
    // WaveRail 拖动回调驱动，≥1 提交一次回首页；松手后复位（见 onRelease）。
    val onUnlockHiddenAppsState = rememberUpdatedState(onUnlockHiddenApps)
    val hapticView = LocalView.current
    // 初始从 A 开始（Bob 2026-10-24）：首次进入且非搜索态时定位一次。
    var initialScrollDone by remember { mutableStateOf(false) }
    // 悬浮搜索直达输入态（Bob 2026-11-24 早：点搜索要直接进入输入态，
    // 不是显示搜索栏）：悬浮搜索钮点按后滚回顶部，再把本请求位置 true，
    // 搜索框（IntentCapsuleField 的 requestFocusOnMount，见下）随之聚焦、
    // 键盘弹起。一次性的请求位，聚焦确认或顶栏收起后即清掉（见下两处
    // LaunchedEffect），避免下次顶栏重现时误弹键盘。
    var fabFocusRequest by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current
    // 浮层搜索（Bob 2026-11-26 晚：点搜索浮在原地，不滚网格）：
    // 悬浮搜索钮点按后网格一格不动，搜索栏以浮层盖在内容区顶部；
    // 取消时回点按前保存的位置（firstVisibleItemIndex + offset，
    // 瞬时 scrollToItem，不用动画）。顶栏发起的搜索不走浮层，取消
    // 仍按 437 口径（未读首项/首字母组头）——两路在取消落点处用
    // floatingSavedScroll 是否非空区分（见 searchCancelScrollTarget）。
    var floatingSearch by remember { mutableStateOf(false) }
    var floatingSavedScroll by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    // morph X 点按（同竖屏口径）：有字清空、没字退焦；设置入口
    // 在顶部右端齿轮（随滚动推走）。in-flow 顶栏与浮层共用同一回调。
    val onMorphClick: () -> Unit = {
        when (appCenterTailAction(collapsed = false, query = searchFieldValue.text)) {
            AppCenterTailAction.ClearQuery -> onSearchFieldChange(TextFieldValue(""))
            else -> focusManager.clearFocus()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
    ) {

        // 横屏图标网格（Bob 2026-11-22 定稿，设计稿
        // appcenter-landscape-grid-draft）：项表扁平化——分组标签占一格、
        // 与该组第一行应用同行，应用一格一个，纵向滚；列流（LazyRow + FlowItem）已删。
        // 顺序不变：收藏 → 未读（独立分栏，带“未读”标签）→ A–Z → 不常用 → 已隐藏。
        val gridItems = remember(azGroups, flatApps, favApps, hiddenApps, hiddenUnlocked, foldApps, foldExpanded, unreadApps) {
            if (flatApps != null) {
                val unreadPkgs = unreadApps.mapTo(mutableSetOf()) { it.packageName }
                flatApps.map { app ->
                    LandscapeGridItem.App(app, isUnread = app.packageName in unreadPkgs)
                }
            } else buildLandscapeGridItems(
                favApps = favApps,
                unreadApps = unreadApps,
                azGroups = azGroups,
                foldApps = foldApps,
                foldExpanded = foldExpanded,
                hiddenApps = hiddenApps,
                hiddenUnlocked = hiddenUnlocked
            )
        }
        // rail 点按 / 初始定位的锚点下标（组标签与未读首项在项表里的位置）。
        val anchors = remember(gridItems) { landscapeGridAnchors(gridItems) }
        // 搜索滚动收起（Bob 2026-11-23）：网格往下滚出初始落点行后，顶部
        // 搜索栏收起，右上角出现悬浮搜索/齿轮按钮；滚回初始落点行（或之
        // 上）时顶部栏回来。初始落点行＝未读组标签行（有未读时）或首字母
        // 组标签行——首次进入定位到该行，顶部栏不收起，避免一进来就误判
        // 为已滚动。搜索态不收起（搜索栏本身就是输入处）。
        val collapseOffsetPx = with(density) { 8.dp.toPx() }
        val homeRowStart = anchors.unreadHeader
            ?: ('A'..'Z').firstNotNullOfOrNull { anchors.letters[it] }
        val isTopBarCollapsed by remember(homeRowStart, searchResults) {
            derivedStateOf {
                if (searchResults != null) {
                    false
                } else {
                    val home = homeRowStart
                    if (home == null) {
                        gridState.firstVisibleItemIndex > 0 ||
                            gridState.firstVisibleItemScrollOffset > 0
                    } else {
                        gridState.firstVisibleItemIndex > home ||
                            (gridState.firstVisibleItemIndex == home &&
                                gridState.firstVisibleItemScrollOffset > collapseOffsetPx)
                    }
                }
            }
        }
        // 设置齿轮推走位移（Bob 2026-12-26，同竖屏）：基准入场
        // 落点行（搜索态网格顶），滚过即推走不吸顶。
        val settingsGearBaseline = if (searchResults != null) 0 else homeRowStart ?: 0
        val settingsGearOffsetPx by remember(settingsGearBaseline) {
            derivedStateOf {
                settingsGearPushOffsetPx(
                    gridState.firstVisibleItemIndex,
                    gridState.firstVisibleItemScrollOffset,
                    settingsGearBaseline
                )
            }
        }
        // 悬浮搜索请求位收尾（配合上文 fabFocusRequest，一次性）：
        // ① 聚焦确认后清掉——searchFocused 由 AppCenter.kt 的
        // onSearchFocusChanged 回流，变 true 即聚焦已落定，顺手显式弹一
        // 次键盘（聚焦本身一般已自动弹起，show() 是补一道、幂等）；
        // ② 顶栏收起时清掉——聚焦落定前用户又滚走了，请求作废，下次顶栏
        // 重现不再误弹键盘。两处都不用固定延时，时序由状态驱动。
        LaunchedEffect(searchFocused) {
            if (searchFocused) {
                fabFocusRequest = false
                keyboardController?.show()
            } else if (floatingSearch && searchFieldValue.text.isEmpty()) {
                // 浮层发起、没打字就失焦（点外面/点 X/返回）= 取消：
                // 关浮层、回点按前的位置（瞬时，不用动画）。有字失焦不
                // 关（结果还在，顶栏同款口径）。文本与焦点不会在同一事
                // 件里同时变（X 有字只清文本、X 空字只退焦、点外面只退
                // 焦），此处读到的文本是当前值。
                floatingSavedScroll?.let { (index, offset) ->
                    gridState.scrollToItem(index, offset)
                }
                floatingSavedScroll = null
                floatingSearch = false
            }
        }
        LaunchedEffect(isTopBarCollapsed) {
            if (isTopBarCollapsed) fabFocusRequest = false
        }

        // 初始落在网格顶（Bob 2026-10-24 + 字母 B 方案 + 未读组）：
        // 只在首次进入且非搜索态时定位一次——未读组在则未读首项、否则首个
        // 有应用的字母组头（A 有应用时就是 A 组头）；收藏组仍在，点 ★ 回去。
        // 守卫保证不与用户后续滚动打架、不影响搜索态。
        // 465（Bob 2026-11-08 19:27 横屏没从未读开始）：只有数据就绪
        // （有未读项或有字母组头、target 非空）时才消耗一次定位；首帧
        // catalog 为空（AppCatalog.snapshot 初值 null，IO 构建）时
        // target 为 null，不消耗，等 catalog 到位、gridItems 变化后再定位
        // ——否则一次定位被空耗，网格停在收藏组（与竖屏
        // dockInitialScrollDone 同款问题，竖屏已有此守卫、横屏漏了）。
        LaunchedEffect(gridItems, searchResults) {
            if (!initialScrollDone && searchResults == null) {
                val target = anchors.unread
                    ?: ('A'..'Z').firstNotNullOfOrNull { anchors.letters[it] }
                if (target != null) {
                    initialScrollDone = true
                    gridState.scrollToItem(target)
                }
            }
        }

        // 2026-12-03（主页触发横屏跟手，竖屏 v0.67.13 同款）：主屏 picker
        // 会话中，homeLetter 一变就按 homeTarget 瞬时落位——手指不松开时
        // 网格持续跟随；松手后 homeTarget 置 null，effect 不再动作，网格
        // 停在最后的字母上。初始定位不动：它只在首次进入时消耗一次，
        // homeTarget effect 在字母变化时重跑、会盖过初始定位（竖屏同款口径）。
        // anchors 作 key：catalog 迟到时锚点变了再跑一次，不丢首字母落位。
        LaunchedEffect(homeTarget, homeLetter, anchors) {
            resolveHomeTargetAnchor(
                homeTarget, homeLetter, anchors.letters, anchors.fav, anchors.hidden
            )?.let { anchor ->
                gridState.scrollToItem(
                    anchor,
                    railFocusScrollOffsetPx(gridState.layoutInfo.viewportSize.height)
                )
            }
        }

        // 取消搜索后落到网格顶：未读组在则未读首项、否则首个字母组头（同竖屏
        // 437 口径改后；此前横屏取消搜索后停在进入前位置，与竖屏不一致）。
        // 浮层发起的取消例外（Bob 2026-11-26 晚）：回点按前保存的位置，
        // 不走 437——落点由 searchCancelScrollTarget（纯函数，可单测）定。
        var hadSearched by remember { mutableStateOf(false) }
        LaunchedEffect(searchResults) {
            if (searchResults != null) {
                hadSearched = true
            } else if (hadSearched) {
                hadSearched = false
                val homeTarget = anchors.unread
                    ?: ('A'..'Z').firstNotNullOfOrNull { anchors.letters[it] }
                searchCancelScrollTarget(floatingSavedScroll, floatingSearch, homeTarget)?.let { (index, offset) ->
                    gridState.scrollToItem(index, offset)
                }
                if (floatingSearch) {
                    floatingSavedScroll = null
                    floatingSearch = false
                }
            }
        }

        Row(Modifier.fillMaxSize()) {
            // 左：内容区（容器级挖孔偏移：header 行与列区同量右移，
            // 无挖孔时偏移为 0，布局不变）
            Column(modifier = Modifier.weight(1f).fillMaxHeight().padding(start = contentStartExtra)) {
                // 紧凑顶栏（搜索滚动收起：网格往下滚出初始落点行后收起，滚回即回来）
                // v0.68.82（横屏专项第 1 项）：顶栏下滑 → D2（阈值沿用竖屏 80dp）
                val headThreshPx = with(density) { 80.dp.toPx() }
                // 浮层搜索打开时 in-flow 顶栏保持隐藏（与浮层互斥，不能两个搜索栏并存）。
                // F 意图胶囊沉底：搜索沉底，横屏顶栏搜索行退场（刊头在上层）
                if (false) {
                LandscapeSearchRow(
                    searchFieldValue = searchFieldValue,
                    onSearchFieldChange = onSearchFieldChange,
                    onSearchSubmit = onSearchSubmit,
                    onSearchFocusChanged = onSearchFocusChanged,
                    searchFocused = searchFocused,
                    requestFocusOnMount = fabFocusRequest,
                    onSearchPositioned = onSearchPositioned,
                    onMorphButtonPositioned = onMorphButtonPositioned,
                    onMorphClick = onMorphClick,
                    onHeaderSwipeRight = onHeaderSwipeRight,
                    headerGestures = true,
                    totalCount = totalCount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 24.dp)
                        .pointerInput(Unit) {
                            var accumY = 0f
                            var fired = false
                            detectVerticalDragGestures(
                                onDragStart = { accumY = 0f; fired = false },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    if (fired) return@detectVerticalDragGestures
                                    accumY += dragAmount
                                    if (accumY > headThreshPx) {
                                        fired = true
                                        onPullDownToD2State.value()
                                    }
                                }
                            )
                        }
                )
                }
                LandscapeTrailChrome(
                    filterTitle = filterTitle, gridItems = gridItems,
                    gridState = gridState, reduceMotion = reduceMotion,
                    railPressed = effectiveRailFocus != null,
                    onLaunch = onLaunch, scope = scope,
                    settingsGearOffsetPx = settingsGearOffsetPx,
                    onOpenSettings = onOpenSettings,
                )
                // C 方签融合：顶部动词行退场，签在底部与搜索同排。
                // 网格区（浮层搜索的宿主）：结果网格与普通网格同处一个 Box，
                // 浮层搜索栏叠在两者上方（后画＝在上），网格本身不动。
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .nestedScroll(pullDownConnection)
                        .nestedScroll(remember {
                            object : NestedScrollConnection {
                                override fun onPreScroll(
                                    available: Offset,
                                    source: NestedScrollSource
                                ): Offset {
                                    if (source == NestedScrollSource.UserInput) {
                                        onListScrollDelta(
                                            -available.y,
                                            gridState.firstVisibleItemIndex == 0 &&
                                                gridState.firstVisibleItemScrollOffset == 0
                                        )
                                    }
                                    return Offset.Zero
                                }
                            }
                        })
                ) {
                val results = searchResults
                if (results != null) {
                    // 横屏图标网格（Bob 2026-11-22 定稿）：搜索态用同一网格
                    // （只过滤显示的应用），不再是单列结果列表。
                    // 搜索态右手输入、左手浏览（双手分工稿）：结果
                    // 占左+中 5 列，右列让给输入框/键盘，左拇指边
                    // 打字边滚动点开。
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(LandscapeSearchGridColumns),
                        modifier = Modifier
                            // 冒烟断言锚点（同竖屏 appcenter_list）：横屏网格
                            // 高度必须占屏高大头，防 weight 分到 0 高整列空白。
                            .testTag("appcenter_list")
                            .fillMaxHeight()
                            .fillMaxWidth(LandscapeSearchGridWidthFraction)
                            .padding(start = 24.dp, end = 16.dp)
                            // 应用中心升级：composing 期间结果区降透明度至 0.6
                            // （Bob 定稿③；守卫与 120ms 防抖本身不动）
                            .graphicsLayer {
                                alpha = if (searchFieldValue.composition != null) 0.6f else 1f
                            },
                        // 底部留出手势条高度，避免末行被手势条盖住（同竖屏）
                        contentPadding = PaddingValues(top = searchResultsTopPadding(floatingSearch), bottom = bottomContentPaddingDp.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (results.isEmpty()) {
                            item(key = "search-empty", span = { GridItemSpan(maxLineSpan) }) {
                                val context = LocalContext.current
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        // 应用中心升级：索引缺失与真无匹配区分文案
                                        // 搜索同义词批（Bob 2026-11-05）：空态居中、一行——
                                        // 全宽居中、maxLines=1+省略号；文案略缩（同竖屏）。
                                        // 列本身已有 16dp 横向边距，Text 不再另加左右边距。
                                        text = if (indexLoading) "应用列表还没加载好，稍后再试试吧"
                                            else "没找到「${searchFieldValue.text.trim()}」相关的应用",
                                        fontSize = AILauncherType.Callout.fontSize,
                                        color = AILauncherColors.current.Hint,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 32.dp)
                                    )
                                    // 反馈闭环（Bob 2026-11-06）：与竖屏同一行、同一口径。
                                    // 443：大模型已认出意图、但本机没装对应应用时，
                                    // 重试行不再出现，改出应用市场指引行（同竖屏）。
                                    // 文案审计第 2 批：同竖屏——索引加载中时给可点的
                                    // 「重试」按钮，点按重调 AppCatalog.ensure。
                                    if (indexLoading) {
                                        CatalogRetryRow(onClick = { AppCatalog.ensure(context) })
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
                            // 注：不用 items(results, key=)/trailing lambda——本文件上下文里
                            // LazyGridScope.items 重载解析总偏向 count:Int 版，改用 forEach+item 避开
                            results.forEach { app ->
                                item(key = "s:${app.packageName}") {
                                    LandscapeGridAppCell(
                                        app = app,
                                        // Unit 适配：onLaunch 现为 (AppInfo) -> Boolean，
                                        // 函数类型值不能直接当 (AppInfo) -> Unit 传，
                                        // 包一层 lambda 丢掉返回值（lambda 体尾表达式
                                        // 的 Unit 强制转换适用）。
                                        onLaunch = { onLaunch(it) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                // 横屏图标网格（Bob 2026-11-22 定稿）：纵向网格，分组标签
                // 占一格、与该组第一行应用同行，应用一格一个；列流（横滚多列）已删。
                // 悬浮按钮叠在网格右上角（搜索滚动收起后才出现），故网格包进 Box。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                ) {
                LazyVerticalGrid(
                    // 筛选扁平 8 列铺满（无键盘、无字母分割）；
                    // 初始态同为 8 列。
                    columns = GridCells.Fixed(
                        landscapeGridColumnsFor(filterActive && flatApps == null)
                    ),
                    state = gridState,
                    modifier = Modifier
                        // 冒烟断言锚点（同竖屏 appcenter_list）：横屏网格
                        // 高度必须占屏高大头，防 weight 分到 0 高整列空白。
                        .testTag("appcenter_list")
                        .fillMaxHeight()
                        .fillMaxWidth(
                            if (filterActive && flatApps == null)
                                LandscapeSearchGridWidthFraction else 1f
                        )
                        .padding(start = 24.dp, end = 16.dp),
                    contentPadding = PaddingValues(bottom = bottomContentPaddingDp.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    var currentSection: RailItem? = null
                    gridItems.forEachIndexed { index, gridItem ->
                        when (gridItem) {
                            is LandscapeGridItem.GroupLabel ->
                                currentSection = landscapeTitleRailItem(gridItem.title)
                            is LandscapeGridItem.FoldHeader,
                            is LandscapeGridItem.FoldFooter ->
                                currentSection = RailItem.Fold
                            is LandscapeGridItem.UnlockHidden ->
                                currentSection = RailItem.Eye
                            else -> {}
                        }
                        val itemSection =
                            if (gridItem is LandscapeGridItem.App && gridItem.isUnread)
                                RailItem.Unread else currentSection
                        when (gridItem) {
                            is LandscapeGridItem.GroupLabel -> {
                                // 组标回行上方整行小字（双手分工稿）：不再
                                // 占一整列，左轴与轨首槽/签首签同为 24dp，
                                // 应用 8 列铺满右半屏不再空白。
                                item(
                                    key = "label:${gridItem.title}",
                                    span = { GridItemSpan(maxLineSpan) }
                                ) {
                                    Text(
                                        text = gridItem.title,
                                        style = AILauncherType.Title,
                                        color = AILauncherColors.current.Title,
                                        modifier = Modifier
                                            .railGroupAlpha(groupAlpha(itemSection))
                                            .padding(top = 10.dp, bottom = 2.dp)
                                    )
                                }
                            }
                            is LandscapeGridItem.EmptyCell -> {
                                // 空占位格：续行行首与组末垫行，不画内容。
                                item(key = "empty:$index") {
                                    Spacer(modifier = Modifier.fillMaxWidth())
                                }
                            }
                            is LandscapeGridItem.FoldHeader -> {
                                // 横屏图标网格：不常用行占满一行，放在网格最下方
                                // （稿子里的“不常用 · N 个”＋分隔线，字色弱化）。
                                item(key = "fold-header", span = { GridItemSpan(maxLineSpan) }) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth()
                                            .railGroupAlpha(groupAlpha(itemSection))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 8.dp)
                                                .height(1.dp)
                                                .background(AILauncherColors.current.Divider)
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onToggleFold() }
                                                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
                                        ) {
                                            val foldStyle = foldHeaderStyle()
                                            Text(
                                                text = foldHeaderText(gridItem.count),
                                                fontSize = foldStyle.fontSize,
                                                letterSpacing = foldStyle.letterSpacing,
                                                color = AILauncherColors.current.Hint,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = if (gridItem.expanded) Icons.Outlined.KeyboardArrowUp
                                                    else Icons.Outlined.KeyboardArrowDown,
                                                contentDescription = if (gridItem.expanded) "收起不常用" else "展开不常用",
                                                tint = AILauncherColors.current.Hint,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            is LandscapeGridItem.FoldFooter -> {
                                // 折叠组（421 安静版）：组底确认行——不点就是认了，
                                // 点“取消折叠”走调用点 onUnfold（压制＋收起）。
                                item(key = "fold-footer", span = { GridItemSpan(maxLineSpan) }) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .railGroupAlpha(groupAlpha(itemSection))
                                            .padding(start = 16.dp, end = 8.dp)
                                    ) {
                                        TextButton(onClick = { onUnfold() }) {
                                            Text(
                                                text = "都展开",
                                                color = AILauncherColors.current.Body,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                            is LandscapeGridItem.UnlockHidden -> {
                                // 隐藏组锁定态第一格「解锁查看」：按应用格样式（50dp 图标区＋下方名字），
                                // 图标区放指纹图标（竖屏锁定行同款）；点按触发指纹/面部解锁，
                                // 生物识别本身归真机验收。
                                item(key = "hidden-unlock") {
                                    UnlockHiddenCell(
                                        onUnlock = { onUnlockHiddenAppsState.value() },
                                        modifier = Modifier.railGroupAlpha(groupAlpha(itemSection))
                                    )
                                }
                            }
                            is LandscapeGridItem.App -> {
                                // 横屏图标网格：一个应用一格；未读格点按仍走
                                // 打开＋取消（与竖屏同款，见 onOpenUnreadApp /
                                // onUnreadRowOpened），左滑清理在格子里放不下、
                                // 预览小字按稿子去掉，未读只用图标角标表示。
                                val pkg = gridItem.app.packageName
                                item(key = "app:$index:$pkg") {
                                    if (gridItem.isUnread) {
                                        LandscapeGridAppCell(
                                            modifier = Modifier.railGroupAlpha(groupAlpha(itemSection)),
                                            app = gridItem.app,
                                            // 置顶图钉（Bob 2026-12-20）：横屏未读格与
                                            // 竖屏未读行同款，置顶才画（格内判）。
                                            showPinnedMark = true,
                                            onLaunch = { app ->
                                                val opened = onOpenUnreadApp(app)
                                                if (opened && pkg in activeNotifPkgs) {
                                                    onUnreadRowOpened(app)
                                                }
                                            }
                                        )
                                    } else {
                                        LandscapeGridAppCell(
                                            modifier = Modifier.railGroupAlpha(groupAlpha(itemSection)),
                                            app = gridItem.app,
                                            // Unit 适配（同搜索行）：包一层 lambda 丢返回值。
                                            onLaunch = { onLaunch(it) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                // 设置齿轮已入顶部轨右端（双手分工稿），网格内不再叠。
                // 悬浮按钮（搜索滚动收起后）：搜索在左、齿轮在右（贴 rail）。
                // Bob 2026-11-26：与 569 的顺序对调，只换左右，按钮本身不动。
                // 浮层搜索打开时悬浮钮那一行隐藏（浮层里已有齿轮）。
                // 点搜索 → 浮层搜索栏盖在网格上方并直接进入输入态（聚焦＋弹
                // 键盘，不用再点搜索栏），网格一格不动；点齿轮 → 设置；
                // 滚回顶部 → 顶部栏回来、悬浮按钮消失。
                if (false && isTopBarCollapsed && !floatingSearch) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 8.dp, end = 16.dp)
                    ) {
                        for (kind in landscapeFabOrder) {
                            when (kind) {
                                LandscapeFabKind.Search -> LandscapeFabButton(
                                    icon = Icons.Filled.Search,
                                    description = "搜索",
                                    testTag = "appcenter_fab_search",
                                    onClick = {
                                        // 浮层搜索（Bob 2026-11-26 晚）：网格一格不动——
                                        // 只保存当前滚动位置、打开浮层、发聚焦请求；
                                        // 浮层里的搜索框挂载后随请求位聚焦、键盘弹起，
                                        // 不用固定延时。旧的 animateScrollToItem(0)
                                        // 长距离飞滚就是跳的根因，已删掉。
                                        floatingSavedScroll = gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
                                        floatingSearch = true
                                        fabFocusRequest = true
                                    }
                                )
                                LandscapeFabKind.Settings -> LandscapeFabButton(
                                    icon = Icons.Filled.Settings,
                                    description = "设置",
                                    testTag = "appcenter_fab_settings",
                                    onClick = { onOpenSettings() }
                                )
                            }
                        }
                    }
                }
                }
                }  // else 非搜索态结束
                // 浮层搜索栏（Bob 2026-11-26 晚：点搜索浮在原地，不滚网格）：
                // 盖在网格上方、与 in-flow 顶栏同款式（搜索胶囊＋X＋齿轮）；
                // 打开期间网格一格不动，聚焦、键盘滑入是全程唯一的动作。
                // 打字出结果后结果网格换上来，浮层继续当搜索栏（in-flow
                // 顶栏被 floatingSearch 门压住，不会两个搜索栏并存）；
                // 取消后浮层消失、网格回点按前的位置（见取消收尾两处）。
                if (false && floatingSearch) {
                    LandscapeSearchRow(
                        searchFieldValue = searchFieldValue,
                        onSearchFieldChange = onSearchFieldChange,
                        onSearchSubmit = onSearchSubmit,
                        onSearchFocusChanged = onSearchFocusChanged,
                        searchFocused = searchFocused,
                        requestFocusOnMount = fabFocusRequest,
                        onSearchPositioned = onSearchPositioned,
                        onMorphButtonPositioned = onMorphButtonPositioned,
                        onMorphClick = onMorphClick,
                        onHeaderSwipeRight = onHeaderSwipeRight,
                        headerGestures = false,
                        totalCount = totalCount,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 24.dp)
                            // Bob 2026-11-26：浮层不要实底——背后不留白条，
                            // 网格直接露在胶囊与 X 周围；胶囊白底与
                            // X/齿轮圆盘底各是自己的，不动。
                            // 空点消费：浮层带盖在网格上，带上没被胶囊/按钮
                            // 吃掉的点按不能漏到下方格子（会误启动应用）；
                            // 点外面取消由根部观察者管（先于此处判定）。
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) { }
                    )
                }
                // v3：无覆盖层——聚焦就是原网格滚动＋其他组原位淡出
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            // 2026-12-03（Bob 23:40 录像）：松手后 rail 左侧亮出一条竖线分隔、拖动时没有——
            // 这块 1dp Divider 是 v0.68.62 横屏双栏时加的、常驻 rail 门外；删掉，松手后与
            // 拖动时一致，也与竖屏一致（竖屏没有任何 width(1.dp) 竖线）。
            // v0.68.74（Bob）：右：波浪字母导航（复用竖屏 WaveRail，字母为有应用字母集）
            // v0.68.75（Bob）：加回收藏★和隐藏👁，核心功能不能丢
            // Bob 2026-11-03 回滚：字母导航回 409 加过滤前（搜索态 rail 按上一条隐藏）
            // 横屏首页修：主屏 picker 会话中隐藏自己的 rail（同竖屏 homeTarget==null 门，
            // 否则进场手势未松手时首页 picker rail 与本 rail 同时在场）
            // Bob 2026-11-03：搜索后隐藏字母导航（同竖屏门）
            if (homeTarget == null && searchResults == null && !filterActive) {
                LandscapeRailSection(
                    gridState = gridState,
                    gridItems = gridItems,
                    anchors = anchors,
                    favApps = favApps,
                    hiddenApps = hiddenApps,
                    letters = letters,
                    foldApps = foldApps,
                    unreadApps = unreadApps,
                    hiddenUnlocked = hiddenUnlocked,
                    cutoutRight = cutoutRight,
                    onRailFocusChange = { item ->
                        railFocusItem = item
                        onRailFocusChange(item)
                    },
                    onUnlockHiddenApps = { onUnlockHiddenAppsState.value() },
                    onHeaderSwipeRight = { onHeaderSwipeRightState.value() },
                )
            }  // Rail 隐藏门结束（搜索态 / 键盘弹出 / 主屏 picker 会话）
        }
        // 应用中心底部上滑已删除（Bob 2026-11-03：避免操作干扰）。
    }
}


/**
 * 横屏 rail 段（v3 抽出守函数规模棘轮）：glide 落位（选中组
 * 中上 30%）+ AppRail，参数与竖屏同一份 RailWaveSpec。
 */
@Composable
private fun LandscapeRailSection(
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    gridItems: List<LandscapeGridItem>,
    anchors: LandscapeGridAnchors,
    favApps: List<AppInfo>,
    hiddenApps: List<AppInfo>,
    letters: List<Char>,
    foldApps: List<AppInfo>,
    unreadApps: List<AppInfo>,
    hiddenUnlocked: Boolean,
    cutoutRight: androidx.compose.ui.unit.Dp,
    onRailFocusChange: (RailItem?) -> Unit,
    onUnlockHiddenApps: () -> Unit,
    onHeaderSwipeRight: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val hapticView = LocalView.current
    var housePull by remember { mutableStateOf(0f) }
    var housePullCommitted by remember { mutableStateOf(false) }
    var eyePull by remember { mutableStateOf(0f) }
    var eyePullCommitted by remember { mutableStateOf(false) }
    var eyePullArmed by remember { mutableStateOf(true) }
    var lastEyePull by remember { mutableStateOf(0f) }
        // 横屏 glide（2026-12-03，问题 1：竖屏 v0.68.93 同款搬过来）——
        // 旧 scrollToLetter 每换一个字母就新起一个 animateScrollToItem，
        // 拖动中互相取消/重启，网格到不了目标（Bob 2026-12-03 录像：
        // 气泡 F→G→H→N 跟手、网格 6 秒一格没动）。只记最新目标，单个
        // effect 等一帧把同帧多次改向合并成一次瞬时落位，网格位置与
        // 手指字母严格对应；点按字母同走此路（瞬时落位）。
        var glideTarget by remember { mutableStateOf<Char?>(null) }
        var latestGlideLetter by remember { mutableStateOf<Char?>(null) }
        LaunchedEffect(glideTarget) {
            val letter = glideTarget ?: return@LaunchedEffect
            withFrameNanos { }
            val anchor = anchors.letters[letter] ?: return@LaunchedEffect
            val offsetPx = railFocusScrollOffsetPx(
                gridState.layoutInfo.viewportSize.height
            )
            if (gridState.firstVisibleItemIndex != anchor ||
                gridState.firstVisibleItemScrollOffset != offsetPx
            ) {
                gridState.scrollToItem(anchor, offsetPx)
            }
        }
        val glideToLetter: (Char) -> Unit = { letter ->
            latestGlideLetter = letter
            glideTarget = letter
        }
        val stopGlide: () -> Unit = {
            onRailFocusChange(null)
            // 松手收尾——最后一次改向的目标可能还差一帧没落位（effect
            // 等帧期间松手），按最后记录的字母补一次瞬时落位，已在位
            // 则无操作；下面的 pull 复位沿 onRelease 旧口径。
            latestGlideLetter?.let { letter ->
                val anchor = anchors.letters[letter]
                if (anchor != null && gridState.firstVisibleItemIndex != anchor) {
                    scope.launch {
                        gridState.scrollToItem(
                            anchor,
                            railFocusScrollOffsetPx(
                                gridState.layoutInfo.viewportSize.height
                            )
                        )
                    }
                }
            }
            housePull = 0f
            housePullCommitted = false
            eyePull = 0f
            eyePullCommitted = false
            eyePullArmed = true
        }
        // 右侧挖孔：rail 整块左让 cutoutRight（无右侧挖孔时为 0，
        // 布局不变）；不要只修左不修右。
        // 字母导航底端止于搜索钮上方（双手分工稿）：右拇指沿弧
        // scrub 不与右下搜索钮抢位；底部留 72dp（钮 48＋底距）。
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(end = cutoutRight, bottom = 72.dp)
        ) {
        AppRail(
            // 字母导航完全统一（Bob 2026-10-25 追问）：项目表走三处共用的
            // buildRailItems（RailItems.kt），构造与此前逐字一致，仅换调用；
            // letters 即调用点按 azGroups 派生的有应用字母集（与竖屏同源）。
            // Bob 2026-11-03 回滚：👁 门回 409 加过滤前——只看隐藏分区非空
            items = remember(favApps, hiddenApps, letters, foldApps, unreadApps) {
                buildRailItems(favApps.isNotEmpty(), letters, hiddenApps.isNotEmpty(), hasFold = foldApps.isNotEmpty(), hasUnread = unreadApps.isNotEmpty())
            },
            onActiveItem = { item ->
                onRailFocusChange(item)
                // 466（竖屏同款）：非字母项不是 glide——松手时 stopGlide
                // 不许弹回任何字母。latestGlideLetter 只在字母路径
                // （glideToLetter）赋值，滑过字母再到 ★/✉ 时清掉两者，
                // 松手补位便不再触发。
                if (item !is RailItem.Letter) {
                    latestGlideLetter = null
                    glideTarget = null
                }
                when (item) {
                    // 竖屏同口径：点房子本身不跳转，回首页走上拉手势。
                    is RailItem.House -> {}
                    is RailItem.Star -> {
                        scope.launch { gridState.scrollToItem(anchors.fav ?: 0) }
                    }
                    // 横屏隐藏补齐（竖屏同款）：未解锁时点 👁触发生物
                    // 识别解锁；解锁后点 👁滚到隐藏列。
                    is RailItem.Eye -> {
                        if (!hiddenUnlocked) {
                            onUnlockHiddenApps()
                        } else {
                            anchors.hidden?.let { idx ->
                                scope.launch {
                                    gridState.scrollToItem(
                                        idx,
                                        railFocusScrollOffsetPx(
                                            gridState.layoutInfo.viewportSize.height
                                        )
                                    )
                                }
                            }
                        }
                    }
                    is RailItem.Letter -> {
                        // 找该字母或之后最近有应用的字母（过滤后一般直
                        // 中，兜底保留作保险），走 glide（瞬时落位）。
                        resolveLetterAnchor(item.char, anchors.letters)?.let { c ->
                            glideToLetter(c)
                        }
                    }
                    // 折叠组（419）：收纳盒专位 → 折叠区头所在项
                    is RailItem.Fold -> {
                        anchors.fold?.let { idx ->
                            scope.launch {
                                gridState.scrollToItem(
                                    idx,
                                    railFocusScrollOffsetPx(
                                        gridState.layoutInfo.viewportSize.height
                                    )
                                )
                            }
                        }
                    }
                    // 未读组：信封专位 → 未读应用所在项（464 起区头已删）
                    is RailItem.Unread -> {
                        anchors.unread?.let { idx ->
                            scope.launch {
                                gridState.scrollToItem(
                                    idx,
                                    railFocusScrollOffsetPx(
                                        gridState.layoutInfo.viewportSize.height
                                    )
                                )
                            }
                        }
                    }
                    else -> {}
                }
            },
            // 房子上拉回首页：与竖屏 housePull 语义一致（≥1 提交一次）。
            housePull = housePull,
            onHousePull = { p ->
                if (!housePullCommitted && p >= 1f) {
                    housePullCommitted = true
                    hapticView.confirmHaptic()
                    onHeaderSwipeRight()
                }
                housePull = p.coerceIn(0f, 1f)
            },
            // 👁下拉解锁：与竖屏 eyePull 语义一致（≥1 提交一次生物
            // 识别；未解锁时才生效，解锁后下拉不再触发）。
            eyePull = eyePull,
            onEyePull = { p ->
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
            },
            onRelease = stopGlide,
            // Rail 高度跟随容器（Bob 2026-10-24）：不再写死 400dp（横屏
            // 屏高不足时上下裁字母），占比 0.95；段标签走 RailLabel token，
            // 全字母/凝缩按尺寸自适应。对比度拉满——透明度 1.0；触控列宽与竖屏同为 48dp
            // （此前默认 44dp，modifier 上 56dp 被列宽覆盖、属于死码，
            // 随之删除）。
            railHeight = null,
            railFraction = RAIL_FRACTION_LANDSCAPE,
            letterAlpha = 1f,
            railWidth = 48.dp,
            listScrolling = gridState.isScrollInProgress,
            scrollWaveCenter = { landscapeScrollWaveCenter(gridItems, gridState) },
            modifier = Modifier
                .fillMaxHeight()
        )
        }  // Box：右侧挖孔让位结束
}

/** 横屏顶部轨/筛选标题（抽出守函数规模棘轮）：随同一 focus 弱化/隐藏。 */
@Composable
private fun LandscapeTrailChrome(
    filterTitle: String?,
    gridItems: List<LandscapeGridItem>,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    reduceMotion: Boolean,
    railPressed: Boolean,
    onLaunch: (AppInfo) -> Boolean,
    scope: kotlinx.coroutines.CoroutineScope,
    settingsGearOffsetPx: Int,
    onOpenSettings: () -> Unit,
) {
    // 横屏双手分工（Bob 2026-12-28）：顶部轨与竖屏同构——
    // 星首槽、齿轮右端对称只看，滚动后星后随流推送、下滑
    // 回顶星保留首槽（星保留同竖屏纯函数）；筛选/搜索态
    // 轨让位标题完整词，同高互斥不跳。齿轮随滚动推走
    // （位移同竖屏 settingsGearPushOffsetPx）。
    val focusState = rememberRailFocusState(
        scrolling = gridState.isScrollInProgress,
        railPressed = railPressed,
        reduceMotion = reduceMotion,
    )
    Box(modifier = Modifier.graphicsLayer {
        alpha = railChromeAlphaForFocus(focusState.value)
    }) {
    if (filterTitle != null) {
        Box(
            modifier = Modifier.fillMaxWidth()
                .height(AppCenterStickyTrailHeightDp.dp)
                .padding(start = 24.dp, end = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = filterTitle,
                fontSize = AILauncherType.BodyLarge.fontSize,
                lineHeight = AILauncherType.BodyLarge.lineHeight,
                fontWeight = FontWeight.SemiBold,
                color = AILauncherColors.current.Title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        val trailSections = remember(gridItems) {
            landscapeStickySections(gridItems)
        }
        val trail = rememberLandscapeStickyTrail(gridState, trailSections)
        AppCenterStickyTrailRow(
            trail = trail,
            searching = false,
            searchCount = 0,
            reduceMotion = reduceMotion,
            onLaunchApp = { onLaunch(it) },
            onJumpToSection = { section ->
                scope.launch { gridState.scrollToItem(section.headerIndex) }
            },
            settingsGearOffsetPx = settingsGearOffsetPx,
            onOpenSettings = onOpenSettings,
            startDp = 24,
            endDp = 8
        )
    }
    }}

/**
 * 横屏搜索行（Bob 2026-11-26 晚：浮层搜索与顶栏 in-flow 共用同一行）：
 * 款数（仅搜索态）＋ 搜索胶囊 ＋ 间隔 ＋ morph 齿轮/X。
 * 两处同一时刻只一处在屏上（互斥），bounds 回传共用同一状态
 * （AppCenter.kt 注释：两面同一时刻只一面在屏上）。
 * 外层 56dp 行的修饰符由调用点给：in-flow 顶栏带下滑→D2 的拖拽，
 * 浮层带实底色（盖住下方网格）＋空点消费（挡住下方格子）。
 * headerGestures：顶栏左半右滑→D2 的手势只在 in-flow 时开，浮层里
 * 只要款数文本本身（搜一半右滑去 D2 是错的）。
 */
@Composable
private fun LandscapeSearchRow(
    searchFieldValue: TextFieldValue,
    onSearchFieldChange: (TextFieldValue) -> Unit,
    onSearchSubmit: () -> Unit,
    onSearchFocusChanged: (Boolean) -> Unit,
    searchFocused: Boolean,
    requestFocusOnMount: Boolean,
    onSearchPositioned: (Rect) -> Unit,
    onMorphButtonPositioned: (Rect) -> Unit,
    onMorphClick: () -> Unit,
    onHeaderSwipeRight: () -> Unit,
    headerGestures: Boolean,
    totalCount: Int,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val onHeaderSwipeRightState = rememberUpdatedState(onHeaderSwipeRight)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // v0.68.82（横屏专项第 1 项）：顶栏左半右滑 → D2（记住档，阈值沿用竖屏 48dp）
        // 只包款数：避开中间搜索框与右侧齿轮
        // Bob 2026-11-03：编辑态不再隐藏款数（胶囊与齿轮保留）；
        // 款数 Hint 色细体（同竖屏刊头口径）
        Row(
            modifier = if (headerGestures) {
                Modifier.pointerInput(Unit) {
                    var accumX = 0f
                    var fired = false
                    val hPx = with(density) { 48.dp.toPx() }
                    detectHorizontalDragGestures(
                        onDragStart = { accumX = 0f; fired = false },
                        onDragCancel = { fired = true },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            if (fired) return@detectHorizontalDragGestures
                            accumX += dragAmount
                            if (accumX > hPx) {
                                fired = true
                                onHeaderSwipeRightState.value()
                            }
                        }
                    )
                }
            } else Modifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Stageshow 应用中心优化 3.5：计数只在搜索态出现——
            // 默认态顶栏不显示「N 款」，打字后回来（与竖屏同口径）。
            if (shouldShowAppCenterCount(searchFieldValue.text)) {
                Text(
                    text = appCenterCountTextLandscape(totalCount),
                    fontSize = AILauncherType.Caption.fontSize,
                    color = AILauncherColors.current.Hint
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        // F2：与竖屏同一 IntentCapsuleField（占位/✕ 清空/焦点
        // 礼仪全部同组件同口径；胶囊无提交钮，Bob 2026-11-03 与竖屏同批删）
        // 应用中心升级：宽度 440dp 写死 → weight + 上限 440dp——
        // 窄高横屏下不再挤压款数 / 齿轮
        IntentCapsuleField(
            value = searchFieldValue,
            onValueChange = onSearchFieldChange,
            onSubmit = onSearchSubmit,
            showClearButton = false,
            showSubmitButton = false,
            keywordSubmitCallsOnSubmit = false,
            showKeywords = false,
            fusedBackground = true,
            onFocusChanged = onSearchFocusChanged,
            requestFocusOnMount = requestFocusOnMount,
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 440.dp)
                .onGloballyPositioned { onSearchPositioned(it.boundsInRoot()) },
            // A 杂志排版：齿轮 morph 并入胶囊右端（与竖屏同位同触控框）；
            // 胶囊材质（半透暖白＋细描边＋聚焦金边）随 fusedBackground 跟随。
            // 426 不可聚焦＋bounds 排除保留。
            trailingContent = {
                IconButton(
                    onClick = onMorphClick,
                    modifier = Modifier
                        .focusProperties { canFocus = false }
                        .onGloballyPositioned { onMorphButtonPositioned(it.boundsInRoot()) }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription =
                            if (searchFieldValue.text.isNotEmpty()) "清空" else "退出搜索",
                        tint = AILauncherColors.current.Title,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        )
        Spacer(modifier = Modifier.weight(1f))
    }
}

/**
 * 取消搜索的落点（纯函数，可单测）。
 * 浮层发起的取消：回点按前保存的位置（index + offset，瞬时恢复）；
 * 没保存到位置时不滚（网格本来就没动过）。
 * 顶栏发起的取消：437 口径——未读首项/首字母组头（offset 0）；
 * 没目标时不滚。
 */
internal fun searchCancelScrollTarget(
    floatingSavedScroll: Pair<Int, Int>?,
    floatingActive: Boolean,
    homeTarget: Int?
): Pair<Int, Int>? {
    if (floatingActive) return floatingSavedScroll
    return homeTarget?.let { it to 0 }
}


// 横屏图标网格：Bob 2026-12-28 双手分工稿——组标回行上方整行
// 小字不再占一列，应用 8 列铺满可用宽，图标 46dp、名 Caption。
// 搜索/筛选态结果占左+中 5 列，右列让输入（右手输入左手浏览）。
internal val LandscapeGridColumns = 8
internal val LandscapeSearchGridColumns = 5
internal const val LandscapeSearchGridWidthFraction = 0.58f
internal val LandscapeGridIconSize = 46.dp
/** 应用每行格数＝列数（组标整行，不再占列）。 */
internal val LandscapeGridAppsPerRow = LandscapeGridColumns

/** 网格列数（纯函数）：初始/筛选扁平 8 列铺满，搜索结果 5 列左区让键盘。 */
internal fun landscapeGridColumnsFor(filterOrSearch: Boolean): Int =
    if (filterOrSearch) LandscapeSearchGridColumns else LandscapeGridColumns

/**
 * 横屏图标网格的扁平项模型（纯数据，LazyVerticalGrid 直接渲染）。
 * 分组标签（收藏 / 未读 / A–Z / 已隐藏）是内联标签：占一格，与该组第一行应用
 * 同行（标签在左列、应用在右，每行 7 格，换行时应用对齐在应用列下）；
 * 每组末行用空占位格垫满，下一组另起一行。不常用行、组底行
 * 仍占满一行（GridItemSpan(maxLineSpan)）。
 * 未读组有自己的“未读”标签（Bob 2026-11-23，独立分栏）：未读应用
 * 不论是否固定都移出收藏，只在未读组出现（数据单一归属调用点已保证）。
 * 隐藏组也用内联标签（Bob 2026-11-26，和收藏一样）：解锁态应用正常排，
 * 锁定态第一格是「解锁查看」，其余格垫满一行。
 */
internal sealed interface LandscapeGridItem {
    /** 内联分组标签（收藏 / 未读 / A–Z）：占一格，与该组第一行应用同行 */
    data class GroupLabel(val title: String) : LandscapeGridItem
    /** 空占位格：续行行首（应用对齐在应用列下）与组末垫行（下一组另起一行） */
    data object EmptyCell : LandscapeGridItem
    /** 一个应用格子；isUnread=未读组成员（角标＋点按直达＋取消） */
    data class App(
        val app: AppInfo,
        val isUnread: Boolean = false
    ) : LandscapeGridItem
    /** 不常用区头（个数＋收展态），点按收展 */
    data class FoldHeader(val count: Int, val expanded: Boolean) : LandscapeGridItem
    /** 不常用组底确认行（展开态才有），点按走 onUnfold */
    data object FoldFooter : LandscapeGridItem
    /** 隐藏组锁定态第一格「解锁查看」：按应用格样式，点按触发解锁 */
    data object UnlockHidden : LandscapeGridItem
}

/** 组标签标题 → rail 项（v3 组淡出/波峰跟随用，纯函数）。 */
internal fun landscapeTitleRailItem(title: String): RailItem? = when (title) {
    "收藏" -> RailItem.Star
    "未读" -> RailItem.Unread
    "已隐藏" -> RailItem.Eye
    else -> title.singleOrNull()?.takeIf { it in 'A'..'Z' }
        ?.let { RailItem.Letter(it) }
}

/**
 * 网格项 → 所在行（纯函数单测锁）：组标签/折叠头/组底整行
 * span，应用格按列数自然换行。列表滑动波心以行单位计进度，
 * 跨行瞬间行号 +1、行内比例归零，位置连续无台阶。
 */
internal fun landscapeGridItemRows(
    items: List<LandscapeGridItem>,
    columns: Int = LandscapeGridColumns,
): List<Int> {
    val cols = columns.coerceAtLeast(1)
    val rows = ArrayList<Int>(items.size)
    var row = 0
    var col = 0
    for (item in items) {
        val fullRow = item is LandscapeGridItem.GroupLabel ||
            item is LandscapeGridItem.FoldHeader ||
            item is LandscapeGridItem.FoldFooter
        if (fullRow) {
            if (col > 0) { row++; col = 0 }
            rows.add(row)
            row++
        } else {
            if (col >= cols) { row++; col = 0 }
            rows.add(row)
            col++
        }
    }
    return rows
}

/**
 * 横屏网格滑动波心：组起点（行单位）＋当前滚动行位置 →
 * 相邻组槽间连续插值（与竖屏同一 railScrollWaveCenter）。
 * 筛选扁平态无组标签，返回 null（rail 本就隐藏）。
 */
internal fun landscapeScrollWaveCenter(
    items: List<LandscapeGridItem>,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
): RailScrollWaveCenter? {
    if (items.isEmpty()) return null
    val rows = landscapeGridItemRows(items)
    val starts = buildList<Pair<RailItem, Float>> {
        items.forEachIndexed { index, item ->
            val railItem = when (item) {
                is LandscapeGridItem.GroupLabel -> landscapeTitleRailItem(item.title)
                is LandscapeGridItem.FoldHeader -> RailItem.Fold
                is LandscapeGridItem.UnlockHidden -> RailItem.Eye
                else -> null
            }
            // 同组重复起点（已隐藏标签＋解锁格、折叠头＋组底）只留首个
            if (railItem != null && lastOrNull()?.first != railItem) {
                add(railItem to rows[index].toFloat())
            }
        }
    }
    val firstIndex = gridState.firstVisibleItemIndex
        .coerceIn(0, items.lastIndex)
    return railScrollWaveCenter(
        starts,
        railScrollPosition(
            rows[firstIndex],
            gridState.firstVisibleItemScrollOffset,
            gridState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == firstIndex }?.size?.height ?: 0,
        ),
    )
}

/**
 * 横屏图标网格的项表（纯函数，可单测）。顺序不变：收藏 → 未读
 * （独立分栏，带“未读”标签）→ A–Z → 不常用 → 已隐藏。未读应用
 * 只在未读组出现（调用点已保证单一归属：dockApps 与 azGroups 都
 * 排除了未读；这里只渲染传入的列表，不再过滤）。
 * 每组标签与第一行应用同行（标签 1 格＋应用每行 7 格），续行行首
 * 用空占位格、末行垫满，下一组另起一行。
 * 隐藏组同款内联标签（Bob 2026-11-26）：锁定态第一格是「解锁查看」。
 */
internal fun buildLandscapeGridItems(
    favApps: List<AppInfo>,
    unreadApps: List<AppInfo>,
    azGroups: List<Pair<Char, List<AppInfo>>>,
    foldApps: List<AppInfo>,
    foldExpanded: Boolean,
    hiddenApps: List<AppInfo>,
    hiddenUnlocked: Boolean
): List<LandscapeGridItem> {
    val items = mutableListOf<LandscapeGridItem>()
    // 一组（标签＋应用）：标签整行（渲染 span 满行），应用随后
    // 8 列自然换行，不垫空占位格。
    fun emitLabeledGroup(label: String, apps: List<AppInfo>, isUnread: Boolean = false) {
        if (apps.isEmpty()) return
        items.add(LandscapeGridItem.GroupLabel(label))
        apps.forEach { app ->
            items.add(LandscapeGridItem.App(app, isUnread = isUnread))
        }
    }
    emitLabeledGroup("收藏", favApps)
    emitLabeledGroup("未读", unreadApps, isUnread = true)
    azGroups.forEach { (letter, apps) ->
        emitLabeledGroup(letter.toString(), apps)
    }
    if (foldApps.isNotEmpty()) {
        items.add(LandscapeGridItem.FoldHeader(foldApps.size, foldExpanded))
        if (foldExpanded) {
            foldApps.forEach { items.add(LandscapeGridItem.App(it)) }
            items.add(LandscapeGridItem.FoldFooter)
        }
    }
    // 隐藏组：组标整行，未解锁第一格是「解锁查看」。
    if (hiddenApps.isNotEmpty()) {
        if (!hiddenUnlocked) {
            items.add(LandscapeGridItem.GroupLabel("已隐藏"))
            items.add(LandscapeGridItem.UnlockHidden)
        } else {
            emitLabeledGroup("已隐藏", hiddenApps)
        }
    }
    return items.toList()
}

/** rail 点按 / 初始定位的锚点下标（组头与未读首项在项表里的位置）。 */
internal data class LandscapeGridAnchors(
    val fav: Int?,
    val unread: Int?,
    /** 未读组标签下标：顶部栏收起的“家”行锚点（初始落点行）。 */
    val unreadHeader: Int?,
    val letters: Map<Char, Int>,
    val fold: Int?,
    val hidden: Int?
)

/** 从项表算锚点（纯函数，可单测）：字母取组标签首次出现的位置。 */
internal fun landscapeGridAnchors(items: List<LandscapeGridItem>): LandscapeGridAnchors {
    var fav: Int? = null
    var unread: Int? = null
    var unreadHeader: Int? = null
    val letters = mutableMapOf<Char, Int>()
    var fold: Int? = null
    var hidden: Int? = null
    items.forEachIndexed { index, item ->
        when (item) {
            is LandscapeGridItem.GroupLabel -> {
                if (item.title == "收藏" && fav == null) fav = index
                if (item.title == "未读" && unreadHeader == null) unreadHeader = index
                if (item.title == "已隐藏" && hidden == null) hidden = index
                val letter = item.title.singleOrNull()
                if (letter != null && letter in 'A'..'Z' && !letters.containsKey(letter)) {
                    letters[letter] = index
                }
            }
            is LandscapeGridItem.App -> {
                if (item.isUnread && unread == null) unread = index
            }
            is LandscapeGridItem.FoldHeader -> {
                if (fold == null) fold = index
            }
            else -> {}
        }
    }
    return LandscapeGridAnchors(fav, unread, unreadHeader, letters, fold, hidden)
}

/**
 * 字母锚点解析（2026-12-03，横屏 glide，纯函数，可单测）：找该字母或
 * 之后最近有应用的字母；都没有则往前找；再没有返回 null（调用方不跳转）。
 * 与 onActiveItem 里旧的 inline 搜索逐字一致，仅抽成纯函数供 glide 与
 * 单测共用（glide 只记最新目标，effect 按此解析的字母落位）。
 */
internal fun resolveLetterAnchor(letter: Char, letters: Map<Char, Int>): Char? {
    var c = letter
    while (c <= 'Z' && !letters.containsKey(c)) c++
    if (c <= 'Z') return c
    c = letter
    while (c >= 'A' && !letters.containsKey(c)) c--
    if (c >= 'A') return c
    return null
}

/**
 * 主页触发落点解析（2026-12-03，横屏主页触发跟手，纯函数，可单测；
 * 2026-12-07 起竖屏 AppCenter 同用一份，不再 inline 重复）：homeTarget→
 * 锚点下标（瞬时 scrollToItem 用，不用动画）。LETTER：按 homeLetter
 * 找字母锚点（往后优先、再往前兜底，见 resolveLetterAnchor），
 * homeLetter 为 null 或无字母时返回 null（不跳转）；DOCK：收藏组头
 * [fav]，无收藏时 0（竖屏收藏区在列表顶，传 fav=0）；HIDDEN：已隐藏
 * 组头 [hidden]，无隐藏组时 null（不跳转，竖屏传恒可算的隐藏头下标）；
 * null：null。
 */
internal fun resolveHomeTargetAnchor(
    homeTarget: UiPrefs.HomeRailTarget?,
    homeLetter: Char?,
    letters: Map<Char, Int>,
    fav: Int?,
    hidden: Int?
): Int? {
    return when (homeTarget) {
        UiPrefs.HomeRailTarget.LETTER ->
            homeLetter?.let { resolveLetterAnchor(it, letters)?.let { letters[it] } }
        UiPrefs.HomeRailTarget.DOCK -> fav ?: 0
        UiPrefs.HomeRailTarget.HIDDEN -> hidden
        null -> null
    }
}

/**
 * 横屏轨段表（纯函数，双手分工稿）：从网格项表派生与竖屏同构的
 * 轨段——组标为段头、其后连续应用格为段应用（下标即网格项下标，
 * 连续无空占位）；折叠头为 Fold 段。星保留/信封随流/挤出丢弃
 * 全部复用竖屏纯函数，不另起一套。
 */
internal fun landscapeStickySections(
    items: List<LandscapeGridItem>
): List<AppCenterStickySection> {
    val sections = mutableListOf<AppCenterStickySection>()
    var i = 0
    while (i < items.size) {
        when (val item = items[i]) {
            is LandscapeGridItem.GroupLabel -> {
                val apps = mutableListOf<AppInfo>()
                var j = i + 1
                while (j < items.size && items[j] is LandscapeGridItem.App) {
                    apps.add((items[j] as LandscapeGridItem.App).app)
                    j++
                }
                val badge = when {
                    item.title == "收藏" -> AppCenterStickyBadge.Dock
                    item.title == "未读" -> AppCenterStickyBadge.Unread
                    item.title == "已隐藏" -> AppCenterStickyBadge.Hidden
                    else -> AppCenterStickyBadge.Letter
                }
                sections.add(
                    AppCenterStickySection(
                        badge = badge,
                        letter = item.title.singleOrNull()
                            ?.takeIf { badge == AppCenterStickyBadge.Letter },
                        headerIndex = i,
                        appStartIndex = i + 1,
                        apps = apps
                    )
                )
                i = j
            }
            is LandscapeGridItem.FoldHeader -> {
                val apps = mutableListOf<AppInfo>()
                var j = i + 1
                while (j < items.size && items[j] is LandscapeGridItem.App) {
                    apps.add((items[j] as LandscapeGridItem.App).app)
                    j++
                }
                sections.add(
                    AppCenterStickySection(
                        badge = AppCenterStickyBadge.Fold,
                        headerIndex = i,
                        appStartIndex = i + 1,
                        apps = apps
                    )
                )
                i = j
            }
            else -> i++
        }
    }
    return sections
}

/**
 * 横屏轨状态：流元素表与竖屏 rememberAppCenterStickyTrail 同构，
 * 已滚过判定按网格首个可见项（行粒度：一行 8 格整行滚过才入轨，
 * 与竖屏逐行同理只是粒度为行）。回退到顶 passed=0、星为待收
 * 元素，星保留首槽（stickyTrailRetainsStarAtTop）。
 */
@Composable
internal fun rememberLandscapeStickyTrail(
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    sections: List<AppCenterStickySection>
): AppCenterStickyTrailState {
    val stream = remember(sections) {
        buildList {
            sections.forEach { section ->
                add(section.headerIndex to AppCenterStickyTrailEntry(section))
                section.apps.forEachIndexed { idx, app ->
                    add(
                        (section.appStartIndex + idx) to
                            AppCenterStickyTrailEntry(section, app)
                    )
                }
            }
        }
    }
    val density = LocalDensity.current
    val cellHeightPx = with(density) { 76.dp.toPx() }
    val state by remember(stream, cellHeightPx) {
        derivedStateOf {
            val firstIdx = gridState.firstVisibleItemIndex
            val offset = gridState.firstVisibleItemScrollOffset
            var passedEnd = 0
            for ((itemIndex, _) in stream) {
                // 网格行高约 76dp（46 图标＋名＋间距），半行越过即收。
                if (stickyEntryPassed(itemIndex, cellHeightPx, firstIdx, offset)) passedEnd++
                else break
            }
            AppCenterStickyTrailState(
                passedEntries = stream.take(passedEnd).map { it.second },
                nextEntry = stream.getOrNull(passedEnd)?.second
            )
        }
    }
    return state
}

/** 收起态右上角悬浮钮的种类（顺序见 landscapeFabOrder）。 */
internal enum class LandscapeFabKind { Search, Settings }

/**
 * 收起态悬浮钮从左到右的顺序（Bob 2026-11-26：搜索在左、齿轮在右贴 rail，
 * 与 569 的顺序对调；只换左右，按钮本身的图标/文案/testTag/动作不动）。
 */
internal val landscapeFabOrder = listOf(LandscapeFabKind.Search, LandscapeFabKind.Settings)

/**
 * 搜索结果网格的顶部内边距（Bob 2026-11-27：「2 款」计数压在第一个结果
 * 应用上）：浮层搜索打开时结果顶行顶到浮层下方——浮层高 56dp + 8dp
 * 间隙（与行间距一致）；in-flow 顶栏时顶栏已在网格上方、不加。
 */
internal fun searchResultsTopPadding(floatingSearch: Boolean): Dp =
    if (floatingSearch) 64.dp else 0.dp

/**
 * 横屏悬浮圆钮（搜索滚动收起后）：40dp 白色圆盘＋20dp 图标，48dp 触控面
 * （IconButton）；阴影 4dp。搜索在左、齿轮在右（贴 rail）。
 */
@Composable
private fun LandscapeFabButton(
    icon: ImageVector,
    description: String,
    testTag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .shadow(4.dp, CircleShape)
                .background(AILauncherColors.current.Card, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = AILauncherColors.current.Title,
                // 放大镜光学居中（搜索钮）；齿轮同移无感，保持一处口径
                modifier = Modifier.size(20.dp).offset(
                    x = if (description == "搜索") 1.5.dp else 0.dp,
                    y = if (description == "搜索") 1.5.dp else 0.dp
                )
            )
        }
    }
}

/**
 * 横屏图标网格格子：50dp 图标＋下方单行名字（超长省略）。
 * 未读只用图标右上角的角标表示（稿子定稿，预览小字去掉）；
 * 名字一律用应用名（未读通知标题是列表行的口径，格子里不用）。
 * 长按弹窗是竖屏专属（横屏原来就不接 onLongPress，见 AppCenter.kt
 * 传入但从未调用），格子只接点按，不改。
 */
@Composable
private fun LandscapeGridAppCell(
    app: AppInfo,
    onLaunch: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
    // 置顶图钉（Bob 2026-12-20）：只有未读格传 true，置顶才画；
    // 与竖屏未读行共用 PinnedMark（图标右下角，与角标对角）。
    showPinnedMark: Boolean = false
) {
    val badgeCount = rememberBadgeCount(app.packageName)
    val isPinned = rememberIsPinned(app.packageName)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onLaunch(app) }
            .padding(vertical = 4.dp)
    ) {
        // 未读角标：叠在图标右上角、微微压住角；纯视觉覆盖层，不抢格点按。
        Box(modifier = Modifier.size(LandscapeGridIconSize)) {
            AppIconImage(
                drawable = app.icon,
                contentDescription = null,
                modifier = Modifier
                    .size(LandscapeGridIconSize)
                    .clip(RoundedCornerShape(12.dp))
            )
            // 改版横屏同口径：未读格角标改名字旁文字计数、图钉改
            // 名字后小标记，图标不双压；非未读格角标照旧。
            if (!showPinnedMark) AppBadge(
                count = badgeCount,
                height = 18.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = app.label.toString(),
                fontSize = AILauncherType.Caption.fontSize,
                lineHeight = AILauncherType.Caption.lineHeight,
                color = AILauncherColors.current.Title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (showPinnedMark && isPinned) {
                Text(
                    text = " ◆",
                    fontSize = AILauncherType.Caption.fontSize,
                    color = AILauncherColors.current.Accent,
                    maxLines = 1
                )
            }
            if (showPinnedMark && badgeCount > 0) {
                Text(
                    text = " ${if (badgeCount > 99) "99+" else badgeCount}",
                    fontSize = AILauncherType.Caption.fontSize,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    color = AILauncherColors.current.Alert,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * 隐藏组锁定态「解锁查看」格：按应用格样式（50dp 图标区＋下方名字）。
 * 图标区是竖屏锁定行同款的指纹瓦片（Divider 底＋指纹图标；竖屏 40dp
 * 盒配 22dp 指纹，这里 50dp 盒按同比例配 28dp），点按触发指纹/面部解锁。
 */
@Composable
private fun UnlockHiddenCell(
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onUnlock() }
            .testTag("hidden_locked")
            .padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(LandscapeGridIconSize)
                .clip(RoundedCornerShape(12.dp))
                .background(AILauncherColors.current.Divider),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Fingerprint,
                contentDescription = null,
                tint = AILauncherColors.current.Hint,
                modifier = Modifier
                    .size(28.dp)
                    .semantics { invisibleToUser() }
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "解锁查看",
            fontSize = AILauncherType.Caption.fontSize,
            lineHeight = AILauncherType.Caption.lineHeight,
            color = AILauncherColors.current.Title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

