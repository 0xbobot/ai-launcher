package com.bobot.ailauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.bobot.ailauncher.ui.theme.PetMotion
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.bobot.ailauncher.ui.theme.confirmHaptic
import com.bobot.ailauncher.ui.theme.tickHaptic
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.bobot.ailauncher.ui.island.IslandToastHost
import com.bobot.ailauncher.data.AppCatalog
import com.bobot.ailauncher.data.AppUsageTracker
import com.bobot.ailauncher.data.CalendarRepository
import com.bobot.ailauncher.data.HiddenApps
import com.bobot.ailauncher.data.HomeRequest
import com.bobot.ailauncher.data.InstalledApps
import com.bobot.ailauncher.data.NotificationRepository
import com.bobot.ailauncher.data.OtaUpdater
import com.bobot.ailauncher.data.SmartCardRepository
import com.bobot.ailauncher.data.UiPrefs
import com.bobot.ailauncher.ui.apps.DockState
import com.bobot.ailauncher.ui.apps.AppRail
import com.bobot.ailauncher.ui.apps.buildRailItems
import com.bobot.ailauncher.ui.apps.railLettersFromVisibleApps
import com.bobot.ailauncher.ui.apps.PullUpDock
import com.bobot.ailauncher.ui.apps.RAIL_LETTER_LINE_HEIGHT_14SP
import com.bobot.ailauncher.ui.glass.GlassBackdropState
import com.bobot.ailauncher.ui.glass.LocalGlassBackdrop
import com.bobot.ailauncher.ui.glass.SystemWallpaperLayer
import com.bobot.ailauncher.ui.glass.glassBackdropSource
import com.bobot.ailauncher.ui.glass.refreshGlassSignals
import com.bobot.ailauncher.ui.apps.RailItem
import com.bobot.ailauncher.ui.apps.WaveRail
import com.bobot.ailauncher.ui.home.BlindCaptureController
import com.bobot.ailauncher.ui.home.BlindCaptureFan
import com.bobot.ailauncher.ui.home.BlindUiState
import com.bobot.ailauncher.ui.home.FanSegment
import com.bobot.ailauncher.ui.home.MAX_QUICK_SEGS
import com.bobot.ailauncher.ui.pet.QuickActionAddFlow
import com.bobot.ailauncher.ui.pet.QuickActionsPrefs
import com.bobot.ailauncher.ui.settings.isNotificationAccessGranted
import com.bobot.ailauncher.ui.home.HomeScreen
import com.bobot.ailauncher.ui.settings.SettingsScreen
import com.bobot.ailauncher.ui.theme.AILauncherColors
import com.bobot.ailauncher.ui.island.IslandToasts

/**
 * v0.14 导航：单页桌面（能力页已移除，左滑/右滑只剩卡片手势语义：左=多/右=少）。
 * - 只有首页；上拉 Dock（D1/D2/D3）是找应用的唯一入口
 * - v0.16：首页上滑直达 D3「应用中心」，不再经 D1；隐藏的唯一入口是 D1 右滑+确认框
 * - NavHost 只剩 "home" 和 "settings"（应用中心的齿轮进入）
 */

/**
 * Home 意图复位决策（纯函数，JVM 单测锁死）：给定当前路由与 Dock 档位，
 * 算出复位动作。popToHome 只在当前不在 home 路由时真；dockTarget 只在
 * D3（应用中心）时给记住的档位，其余档位不动。
 */
internal data class HomeResetAction(
    val popToHome: Boolean,
    val dockTarget: DockState?,
)

internal fun homeResetAction(
    currentRoute: String?,
    dockState: DockState,
    rememberedDock: DockState,
): HomeResetAction = HomeResetAction(
    popToHome = currentRoute != "home",
    dockTarget = if (dockState == DockState.D3) rememberedDock else null,
)

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val navController = rememberNavController()
    var dockVisible by remember { mutableStateOf(UiPrefs.getDockVisible(context)) }
    // v0.15.1：Dock 默认显示记住的行数（默认 D1 一行），不再默认隐藏
    var dockState by remember {
        mutableStateOf(if (UiPrefs.getDockRows(context) == 2) DockState.D2 else DockState.D1)
    }
    // 2026-11-29（580 闪）：Home 意图复位时 D3 瞬时退出，不走下滑＋淡出。
    // 系统手势的窗口动画已经做过一次过渡，应用再补一段退出动画就是重复——
    // 应用中心会在窗口恢复后又多亮一拍，看起来闪。标志与 dockState 在同一
    // 次复位里一起变，D3 AnimatedVisibility 在可见性翻为 false 的那次组合
    // 里读到它，这次退出走瞬时；300ms 后清掉（另见 goDock 进 D3 时清），
    // 返回键／右滑／下滑退出 D3 恢复正常动画。
    var instantD3Exit by remember { mutableStateOf(false) }
    // 400 Dock 不显示修复：状态兜底——Dock 开着（dockVisible=true）
    // 但状态卡在 Hidden 时，正常流程里没有任何入口能把它叫回来
    // （隐藏入口已删，首页上滑叫回只在 dockVisible=false 时触发），
    // 面板会永久不显示。此时直接回记住的档位，不等用户再上滑一次。
    androidx.compose.runtime.LaunchedEffect(dockVisible, dockState) {
        if (dockVisible && dockState == DockState.Hidden) {
            dockState = if (UiPrefs.getDockRows(context) == 2) DockState.D2 else DockState.D1
        }
    }
    // v0.68.50：深色模式随系统主题；批B ③：调色板由 AILauncherTheme 经
    // CompositionLocal 提供，本处原组合期写全局 isDark 已取消

    // v0.26.6：返回键处理——D3（应用中心）返回主页，首页不做事
    // 用 BackHandler 拦截，避免系统默认行为导致页面刷新/重建
    // v0.68.51（Bob）：只在 home 路由启用——设置页用系统默认返回（popBackStack）
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    androidx.activity.compose.BackHandler(enabled = currentRoute == "home") {
        if (dockState == DockState.D3) {
            // 应用中心返回主页
            val target = if (UiPrefs.getDockRows(context) == 2) DockState.D2 else DockState.D1
            dockState = target
        }
        // 首页：不做事（消费掉返回键）
    }
    // Home 意图复位（底部上滑手势 / 点应用图标回桌面）：系统把 Home 意图
    // 发给 singleTask 的 MainActivity，走 onNewIntent → HomeRequest；
    // 这里收到序号变化就复位到首页——路由回 home、D3 回记住档、收键盘。
    // 不加任何手势检测、不碰豁免区（和 AOSP Launcher3 onNewIntent 的
    // closeOpenViews + goToState(NORMAL) 同口径）；已在首页时三个动作
    // 都是空操作。浮层（盲操扇形、「为什么」底 sheet）由 HomeHost /
    // PullUpDock 各自接同一信号关掉。
    val homeRequest by HomeRequest.requests.collectAsState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(homeRequest) {
        if (homeRequest == 0L) return@LaunchedEffect
        val remembered = if (UiPrefs.getDockRows(context) == 2) DockState.D2 else DockState.D1
        val action = homeResetAction(currentRoute, dockState, remembered)
        if (action.popToHome) navController.popBackStack("home", inclusive = false)
        if (action.dockTarget != null) {
            // 当前是 D3：这次退出走瞬时（与 dockState 同一次组合变化）。
            instantD3Exit = true
            dockState = action.dockTarget
        }
        focusManager.clearFocus()
        keyboardController?.hide()
    }
    // 瞬时退出标志只活一拍：300ms 后清掉（MotionTokens.Short=120ms，
    // 退出 spec 在可见性翻转那次组合已读走，清掉不影响已开始的退出）。
    LaunchedEffect(instantD3Exit) {
        if (instantD3Exit) {
            delay(300)
            instantD3Exit = false
        }
    }
    // v0.15.1：Dock 状态机统一出口
    // - 记住行数：D1 提拉→D2 时记 2，D2 提拉→D1 时记 1
    // - 隐藏上滑唤出 / D3 右滑返回 → 直接回到记住的行数（D1/D2）
    // - 2026-10-27 手势清理：隐藏手势入口全部删除（长按面板、D1 右滑）；
    //   D1 下滑/点按外部不再隐藏；恢复走首页上滑叫回
    // （v0.12 的首次 peek 引导已删除：默认显示，不需要了）
    fun goDock(requested: DockState, fromD3SwipeRight: Boolean = false) {
        val cur = dockState
        val remembered =
            if (UiPrefs.getDockRows(context) == 2) DockState.D2 else DockState.D1
        var target = requested
        // 再进 D3 时瞬时退出标志清掉——下次从 D3 正常退出（返回键／右滑）
        // 恢复下滑＋淡出动画，不被上一次 Home 复位带走。
        if (requested == DockState.D3) instantD3Exit = false
        if (fromD3SwipeRight && cur == DockState.D3) target = remembered
        if (cur == DockState.Hidden && target == DockState.D1) target = remembered
        if (cur == DockState.D1 && target == DockState.D2) UiPrefs.setDockRows(context, 2)
        if (cur == DockState.D2 && target == DockState.D1) UiPrefs.setDockRows(context, 1)
        dockState = target
    }

    // v0.16：设置页"显示 Dock"开关 → 恢复到记住的行数
    fun setDockVisibleAndRestore(visible: Boolean) {
        UiPrefs.setDockVisible(context, visible)
        dockVisible = visible
        if (visible) {
            goDock(if (UiPrefs.getDockRows(context) == 2) DockState.D2 else DockState.D1)
        } else {
            dockState = DockState.Hidden
        }
    }

    // v0.16：上滑直达 D3 不受 dockVisible 影响（否则隐藏 Dock 后将无法进入应用中心）；
    // 上滑不改变 Dock 显示/隐藏状态
    val effectiveDockState = if (dockVisible || dockState == DockState.D3) dockState
    else DockState.Hidden

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeHost(
                dockState = effectiveDockState,
                homeResetSignal = homeRequest,
                instantD3Exit = instantD3Exit,
                // v0.57.0：Dock 隐藏时上滑 → 先叫回 Dock；否则上滑开 D3
                onOpenAppDrawer = {
                    if (!dockVisible) setDockVisibleAndRestore(true)
                    else goDock(DockState.D3)
                },
                onStateChange = { goDock(it) },
                onD3SwipeRight = { goDock(DockState.D2, fromD3SwipeRight = true) },
                onOpenSettings = { navController.navigate("settings") },
            )
        }
        composable("settings") {
            // 返回箭头已删（Bob 2026-11-07）：系统返回键/手势由 NavController
            // 自动退回（NavHost 目的地），不再经 onBack 参数。
            // 未读打开记录与崩溃记录已删（Bob 2026-11-23：中间产物），
            // 两个查看屏与路由一并删，设置页不再接这两个入口。
            SettingsScreen()
        }
    }
    // v0.68.51（Bob）：灵动岛 Toast 宿主——移到 NavHost 外，最顶层
    // 之前在 home 路由内，切到设置页时宿主被 dispose，toast 看不到
    IslandToastHost()
    }
}

@Composable
private fun HomeHost(
    dockState: DockState,
    onOpenAppDrawer: () -> Unit,
    onStateChange: (DockState) -> Unit,
    onD3SwipeRight: () -> Unit,
    onOpenSettings: () -> Unit,
    // Home 意图复位信号（MainScreen 的 HomeRequest 序号；0 为初始值、不动作）
    homeResetSignal: Long = 0L,
    // Home 意图复位时 D3 瞬时退出（MainScreen 的瞬时标志，只活一拍）
    instantD3Exit: Boolean = false,
) {
    val context = LocalContext.current
    // OTA：每天最多自动检查一次，有新版写进 latestAvailable，升级卡
    // （第四十五批，智能卡片叠层里一张 UPDATE 卡）随即出现——UpdateDialog
    // 与 TODAY「有新版本」行已退役，提醒只在卡片这一处出现（同一信息
    // 只在一处呈现）；检查完立即 refresh 一次，卡片不用等到下次分钟
    // ticker 才出现（设计 §3：最迟 1 分钟内出卡）。
    LaunchedEffect(Unit) {        if (OtaUpdater.shouldAutoCheck(context)) {
            val info = OtaUpdater.checkForUpdate(context)
            OtaUpdater.markChecked(context)
            if (info != null) {
                OtaUpdater.latestAvailable.value = info
                SmartCardRepository.refresh(
                    context,
                    NotificationRepository.notifications.value,
                    System.currentTimeMillis()
                )
            }
        }
    }

    // v0.68.6：盲操激活中（上报自 HomeScreen）——选择中时压住右边缘字母快找区，
    // 避免长按（~400ms）与盲操 dwell（120ms）在重叠区双重触发
    var blindActive by remember { mutableStateOf(false) }
    // v0.68.32：扇形全状态（上报自 HomeScreen）——扇形在最顶层绘制，盖住 Dock
    // v0.68.42：Selecting/Dismissing 共用顶层
    var blindFanState by remember { mutableStateOf<BlindUiState>(BlindUiState.Hidden) }
    // v0.68.64：controller 引用（HomeScreen 上报；退出编辑态时调 exitEditMode 清钉住）
    var blindCtlRef by remember { mutableStateOf<BlindCaptureController?>(null) }
    // Home 意图复位：关掉盲操扇形——经 controller 关（选中态走收起动画，
    // 编辑态清钉住），直接改 blindFanState 会让 HomeScreen 侧的 controller
    // 副本残留、下次左滑无反应。controller 在 HomeScreen 组合期就上报，
    // 扇形能打开时引用一定已就绪。
    LaunchedEffect(homeResetSignal) {
        if (homeResetSignal == 0L) return@LaunchedEffect
        if (blindFanState != BlindUiState.Hidden) {
            blindCtlRef?.dismissForHomeReset()
        }
    }
    // v0.68.165（瘦条批）：Dock 精确 bounds（boundsInRoot）——供 HomeScreen
    // 盲操手势仲裁：Dock 区内起始手势不转发盲操；D3 时置 null（应用中心
    // 全屏自有手势层，HomeScreen 根手势本就接不到事件，null 更稳妥）。
    // v0.68.169（盲操扇形找回）：bounds 来源改单元回调——旧外层 modifier
    // 的 onGloballyPositioned 挂在 fillMaxSize 根上，捕获整屏矩形，致仲裁
    // 全屏排除、扇形失效；单元 Box（面板＋宠物）矩形才是 Dock 区。
    var dockBoundsInRoot by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    // v0.68.35：旧自定义标签已作废——段列表自带于 Selecting.segments
    // v0.68.32：扇形展开时 Dock 淡出到 0.3（视觉让位），收起后恢复
    val dockAlpha by animateFloatAsState(
        targetValue = if (blindActive) 0.3f else 1f,
        animationSpec = tween(PetMotion.FadeHandoff),
        label = "dockAlpha",
    )

    // 玻璃试点批（docs/GLASS_DESIGN.md §9）：背景源 + 玻璃状态宿主。
    // 背景层（内绘系统壁纸 + 罩纱）整体录入图层，供 Dock / TODAY 卡取材；
    // 只在桌面可见（RESUMED 且非 D3 全屏层）时启用真材质，否则各面回半透明模拟（省电原则）；
    // 省电/低电/低内存等降级信号在每次 onResume 时刷新（判定逻辑在 GlassPolicy，可单测）。
    val glassState = remember { GlassBackdropState() }
    glassState.layer = rememberGraphicsLayer()
    val lifecycleOwner = LocalLifecycleOwner.current
    var homeResumed by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    homeResumed = true
                    refreshGlassSignals(context, glassState)
                }
                Lifecycle.Event.ON_PAUSE -> homeResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    glassState.active = homeResumed && dockState != DockState.D3


    CompositionLocalProvider(LocalGlassBackdrop provides glassState) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // 横屏刘海避让（Bob 2026-10-25，与应用中心横屏 rail 同款）：首页 picker rail
        // 在右边缘，横屏下挖孔移到右侧边；横屏改容器跟随高 + 右侧让 cutoutRight +
        // 底距 0dp（与应用中心横屏同锚点：Row fillMaxSize、rail Box fillMaxHeight、
        // 无底距，块高严格相等；326 的 16dp 底距本为防底部手势干扰，但应用中心
        // 横屏 rail 本来就直通屏底边且常驻，选择器只是长按触发、用完即走的瞬时层，
        // 干扰窗口远小于应用中心，该理由不成立。横屏 Dock 居中 344dp 不与右边缘
        // rail 相交）。竖屏：等高机制 + 70dp 底距 + 无 cutout 垫。
        val pickerDensity = LocalDensity.current
        val isLandscapePicker = maxWidth > maxHeight
        val pickerCutoutRight = with(pickerDensity) {
            WindowInsets.displayCutout.getRight(pickerDensity, LayoutDirection.Ltr).toDp()
        }
        // v0.68.50（Bob）全屏罩纱已于 2026-10-25 取消：壁纸太蒙、感觉不精致，
        // 整层去掉（不是改 alpha），壁纸除简报区外原样透出；简报区罩纱
        // 亦于 2026-10-25 22:31 由 Bob 令彻底删除（含回退路径），简报区
        // 字色可读性只靠自适应档。回退：把下面删除的罩纱 Box 原样加回
        // 即可（旧值：Background 暖纸色 verticalGradient，顶部 alpha
        // 0.75、底部 0.45）。
        // 玻璃试点批：内绘系统壁纸层仍录为玻璃背景源；壁纸读不到时内绘层
        // 不画、系统壁纸照常透出。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassBackdropSource(glassState)
        ) {
            SystemWallpaperLayer(glassState)
        }
        // 单页桌面：只有首页；v0.16 首页上滑直达 D3，不再经 D1
        // v0.31.0：首屏只留 Dock（Bob）
        // v0.68.6：cleanHome 传入 HomeScreen——D3 应用中心打开时取消右边缘
        // 系统手势豁免，让系统返回手势正常工作（之前漏传，恒为 true，
        // 豁免在应用中心也生效，吃掉了系统返回）
        HomeScreen(
            onOpenAppDrawer = onOpenAppDrawer,
            cleanHome = dockState != DockState.D3,
            // D3 抽屉半透明（2026-11-29，Bob）：应用中心打开时 hero 与智能卡片
            // 藏起来，只剩壁纸在半透明抽屉下面；D3 关闭时淡回。
            hideHeroAndCards = dockState == DockState.D3,
            onBlindActiveChange = { blindActive = it },
            // v0.68.32：扇形状态上报（顶层绘制）+ Dock 区高度（圆心钳制）
            // v0.68.42：上报全状态（Selecting/Dismissing）
            onBlindSelectingChange = { s ->
                blindFanState = s
            },
            // v0.68.64：拿 controller 引用（退出编辑态时清钉住）
            onBlindController = { blindCtlRef = it },
            dockBoundsInRoot = dockBoundsInRoot,
            blindDockZoneDp = when (dockState) {
                DockState.D1 -> 112f
                DockState.D2 -> 144f
                else -> 0f
            },
            // R2 UI：意图入口无 Key 时的"去设置"
            onOpenSettings = onOpenSettings,
        )
        // 上拉 Dock（常驻）：悬浮卡 D1/D2 + 全屏 D3 应用中心，手势切换
        // v0.68.32：扇形展开时 Dock 淡出到 0.3（视觉让位）
        PullUpDock(
            state = dockState,
            onStateChange = onStateChange,
            onD3SwipeRight = onD3SwipeRight,
            homeResetSignal = homeResetSignal,
            instantD3Exit = instantD3Exit,
            modifier = Modifier.graphicsLayer { alpha = dockAlpha },
            // v0.68.169（盲操扇形找回）：Dock bounds 改由单元回调上报——
            // 旧外层 modifier 的 onGloballyPositioned 挂在 fillMaxSize 根上，
            // 捕获的是整屏矩形，致仲裁全屏排除、扇形失效。D3 显式 null
            // 的旧规则保留（单元卸载时回调本身也会报 null，双保险）。
            onDockUnitBoundsChange = {
                dockBoundsInRoot =
                    if (dockState == DockState.D1 || dockState == DockState.D2) it else null
            },
            onOpenSettings = onOpenSettings,
        )
        // v0.67.13（Bob）：主屏 rail 长按 → 快找；房子/收藏/字母/隐藏一条导航滑动到达。
        // 长按震动后选择器浮现；手指一动就由应用中心接管（D3 淡入）；picker 会话在 D3 打开后
        // 继续存活（手势不断），手指不松开可继续滑动；松手后 picker 撤下，D3 自己的 rail 接管
        val hapticView = LocalView.current
        val scope = rememberCoroutineScope()
        var pickerActive by remember { mutableStateOf(false) }
        var pickerIndex by remember { mutableIntStateOf(-1) }
        // 451：卡片叠层带（根坐标上下缘 px），传给首页 picker 断带用；无卡为 null。
        val cardStackBandPx by UiPrefs.cardStackBandPx.collectAsState()
        var d3Opened by remember { mutableStateOf(false) }
        // v0.68.24（Bob）：picker 房子也支持上拉手势，不中断
        var pickerHousePull by remember { mutableStateOf(0f) }
        var pickerHouseArmed by remember { mutableStateOf(true) }
        var lastPickerHousePull by remember { mutableStateOf(0f) }
        // v0.67.13：房子/收藏/字母/隐藏都在一条导航里（与应用中心 rail 一致）
        // 字母导航完全统一（Bob 2026-10-25 追问「为什么不改」）：首页选择器不再
        // 硬编码 31 项，改用与应用中心同一套项目构造逻辑（RailItems.kt 的
        // buildRailItems＋railLettersFromVisibleApps）：letters 同源
        // AppCatalog.visibleApps 拼音首字母分组，★/👁 与分隔线同条件出现；
        // remember 键随应用集变化，装卸应用后选择器同步变化。★/👁 的动作不
        // 变（★→DOCK 进场、👁→隐藏进场），只是出现条件与应用中心对齐——无
        // Dock 应用时无 ★ 可进、无隐藏应用时无 👁 可进，这本身就是一致。
        // 快照未到时 letters 为空、项目表退化为房子＋分隔，与应用中心同口径
        // （此前旧 31 项静态表作废）；组合期只读快照，同屏 Dock（PullUpDock）
        // 已在组合期 AppCatalog.ensure，此处再 ensure 一次作保险（同代去重）。
        val pickerInstalledEpoch by InstalledApps.epoch.collectAsState()
        val pickerCatalog by AppCatalog.snapshot.collectAsState()
        val pickerHiddenVersion = HiddenApps.version.intValue
        val pickerHidden = remember(pickerHiddenVersion) { HiddenApps.getHidden(context) }
        LaunchedEffect(pickerInstalledEpoch, pickerHiddenVersion) { AppCatalog.ensure(context) }
        val pickerDockTick by UiPrefs.dockTick.collectAsState()
        val pickerHasDock = remember(pickerCatalog, pickerDockTick, pickerHidden) {
            val pinned = UiPrefs.getDockPinned(context)
            if (pinned.isEmpty()) false
            else {
                val all = (pickerCatalog?.apps ?: emptyList()).associateBy { it.packageName }
                pinned.mapNotNull { all[it] }.any { it.packageName !in pickerHidden }
            }
        }
        val pickerHasHidden = remember(pickerCatalog, pickerHidden) {
            if (pickerHidden.isEmpty()) false
            else (pickerCatalog?.apps ?: emptyList()).any { it.packageName in pickerHidden }
        }
        // 折叠组（421 安静版）：首页 rail 字母也要排除折叠组成员（与应用中心
        // 同口径，避免点到无锚点的字母）；门与应用中心一致——压制规则
        // （点过“取消折叠”且 N 还没多 10 个时成员回 A-Z、字母恢复）。
        // foldTick 跟随取消/收展变化重算（两 setter 都 bump foldTick）。
        // 首页 rail 本次不加折叠专位（hasFold 默认 false）——要进折叠组
        // 从应用中心走。
        val pickerFoldTick by UiPrefs.foldTick.collectAsState()
        val pickerFoldPkgs = remember(pickerCatalog, pickerFoldTick) {
            val inactiveSet = AppUsageTracker.inactiveMembers(context, pickerCatalog?.visibleApps ?: emptyList())
            val lastDeclinedN = UiPrefs.getFoldLastDeclinedN(context)
            val suppressed = lastDeclinedN >= 0 && inactiveSet.size < lastDeclinedN + 10
            if (suppressed) emptySet()
            else inactiveSet.map { it.packageName }.toSet()
        }
        val pickerLetters = remember(pickerCatalog, pickerFoldPkgs) {
            val visible = pickerCatalog?.visibleApps ?: emptyList()
            val rest = if (pickerFoldPkgs.isEmpty()) visible
                else visible.filter { it.packageName !in pickerFoldPkgs }
            railLettersFromVisibleApps(rest, context)
        }
        val homeItems = remember(pickerHasDock, pickerLetters, pickerHasHidden) {
            buildRailItems(pickerHasDock, pickerLetters, pickerHasHidden)
        }
        fun dismissPicker() {
            pickerActive = false
            pickerIndex = -1
            d3Opened = false
            pickerHousePull = 0f
            lastPickerHousePull = 0f
            // v0.68.31（Bob）：这里不重 arm——手指可能还没松，
            // 立刻重 arm 会让 onHousePull 反复触发、密集震动；
            // 重 arm 只在 onRelease（松手）和 onLongPressStart（新会话）
            UiPrefs.homeRailTarget.value = null
            UiPrefs.homeRailLetter.value = null
            UiPrefs.d3EnterFromPicker.value = false
        }
        // v0.68.23（Bob）：统一用共享 AppRail，长按后拖拽，与应用中心同一套滑动体验
        // v0.68.6：盲操选择中时隐藏，避免重叠区（右边缘 24dp × 底部 400dp）
        // 字母导航等高（Bob 2026-10-25 追问）：330「跟随容器」不等于同高——
        // 首页 rail 根在整屏容器里（根高＝屏高−70dp），应用中心 rail 根在列表容器里
        // （根高＝列表容器高−70dp，列表容器＝屏高−状态栏−刊头），两者差的正是刊头
        // ＋状态栏。两处共用同一个高度来源：应用中心列表容器实测高（UiPrefs 进程内
        // 状态，应用中心 onSizeChanged 写、键盘弹出时不采）；首页竖屏 railHeight＝
        // 该实测高−70dp，与应用中心竖屏 rail 根高严格相等，rail 块高（占比 0.85×根高）
        // 随之相等。未测过（首次进应用中心前）回退 null＝跟随容器旧行为；横屏亦
        // 等高（见下：横屏底距改 0dp，与应用中心横屏同锚点——Row fillMaxSize、
        // rail Box fillMaxHeight、无底距；右侧 cutoutRight 避让不动）。
        val acListHpx by UiPrefs.appCenterListHeightPx.collectAsState()
        val pickerRailHeight = if (!isLandscapePicker) {
            acListHpx?.let { px ->
                with(pickerDensity) { (px - 70.dp.toPx()).toDp().coerceAtLeast(0.dp) }
            }
        } else null
        if ((dockState != DockState.D3 || pickerActive) && !blindActive) {
            AppRail(
                items = homeItems,
                onActiveItem = { item ->
                    val i = homeItems.indexOf(item)
                    pickerIndex = i
                    when (item) {
                        // v0.68.24：房子由上拉手势驱动，不再一碰就消失
                        is RailItem.House -> {}
                        is RailItem.Star -> {
                            UiPrefs.homeRailTarget.value = UiPrefs.HomeRailTarget.DOCK
                            if (!d3Opened) {
                                d3Opened = true
                                UiPrefs.d3EnterFromPicker.value = true
                                onOpenAppDrawer()
                            }
                        }
                        is RailItem.Eye -> {
                            UiPrefs.homeRailTarget.value = UiPrefs.HomeRailTarget.HIDDEN
                            if (!d3Opened) {
                                d3Opened = true
                                UiPrefs.d3EnterFromPicker.value = true
                                onOpenAppDrawer()
                            }
                        }
                        is RailItem.Letter -> {
                            UiPrefs.homeRailLetter.value = item.char
                            UiPrefs.homeRailTarget.value =
                                UiPrefs.HomeRailTarget.LETTER
                            if (!d3Opened) {
                                d3Opened = true
                                UiPrefs.d3EnterFromPicker.value = true
                                onOpenAppDrawer()
                            }
                        }
                        // 折叠组（419）：首页 rail 不带 Fold 专位（hasFold 默认 false），
                        // 此分支仅为 sealed 穷尽——运行时恒不可达。
                        is RailItem.Fold -> {}
                        // 未读组：首页 rail 不带 Unread 专位（hasUnread 默认 false），
                        // 此分支仅为 sealed 穷尽——运行时恒不可达。
                        is RailItem.Unread -> {}
                        is RailItem.Separator -> {}
                    }
                },
                onRelease = {
                    pickerHousePull = 0f
                    lastPickerHousePull = 0f
                    pickerHouseArmed = true
                    dismissPicker()
                },
                // 项目表现随应用集动态变化：装卸发生在 picker 打开期间时旧下标
                // 可能越界，夹到表内才传（正常流程下标恒有效，此处仅防越界）。
                forcedActiveIndex = pickerIndex.takeIf { it >= 0 && it < homeItems.size },
                requireLongPress = true,
                onLongPressStart = {
                    pickerActive = true
                    pickerIndex = -1
                    d3Opened = false
                    pickerHousePull = 0f
                    pickerHouseArmed = true
                },
                // 451：卡片叠层带（根坐标上下缘 px）——WaveRail 把触摸层在卡带处
                // 断开，卡片右侧按钮的点按不再被 48dp 隐形触发条偷走。
                cardStackBandPx = cardStackBandPx,
                housePull = pickerHousePull,
                onHousePull = { p ->
                    if (pickerHouseArmed) {
                        val cp = p.coerceIn(0f, 1f)
                        pickerHousePull = cp
                        if (cp >= 0.5f && lastPickerHousePull < 0.5f) {
                            hapticView.tickHaptic()
                        }
                        if (cp >= 1f) {
                            pickerHouseArmed = false
                            hapticView.confirmHaptic()
                            // v0.68.30（Bob）：picker 房子上拉——D3 开着时要先关 D3 回主页，
                            // 不能只关 picker（不然还停在 D3 里）
                            if (d3Opened) {
                                onD3SwipeRight()
                            }
                            dismissPicker()
                        }
                        lastPickerHousePull = cp
                    }
                },
                visible = pickerActive,
                // 横屏刘海避让（见 HomeHost 根部注释）：横屏容器跟随高 + 右侧让位 + 底距 0dp（与应用中心横屏同锚点）；竖屏底距 70dp、避让不动。
                // 字母导航精修（Bob 2026-10-25）：与应用中心同一套字——14sp/20sp 行高/1.0/Normal，
                // 不再走 12sp/0.6 旧默认值，三条导航观感统一。
                letterFontSize = 14.sp,
                letterLineHeight = RAIL_LETTER_LINE_HEIGHT_14SP,
                letterAlpha = 1f,
                letterFontWeight = FontWeight.Normal,
                // 字母导航统一样式（Bob 2026-10-25）：触控列宽与应用中心
                // 同为 48dp（此前默认 44dp，modifier 上 56dp 被列宽覆盖、
                // 属于死码，随之删除）；横屏占比跟应用中心横屏同为 0.95，
                // 竖屏 0.85；竖屏高度不再写死 400dp，改等高（见上：railHeight＝
                // 应用中心列表容器实测高−70dp，与应用中心竖屏 rail 根高相等；
                // 底距 70dp 不动）。行距亦严格一致：首页项目表改用与应用中心
                // 同一套构造（见上 homeItems），块高与项目数双相等，行高＝块高
                // ／项目数随之相等；横屏底距 0dp 与应用中心横屏同锚点。
                railHeight = pickerRailHeight,
                railFraction = if (isLandscapePicker) 0.95f else 0.85f,
                railWidth = 48.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        bottom = if (isLandscapePicker) 0.dp else 72.dp,
                        end = if (isLandscapePicker) pickerCutoutRight else 0.dp
                    )
            )
        }
        // v0.26.6：侧边标签栏已删除（Bob：和 Dock/宠物无关的全部清除）
        // OTA 更新对话框已退役（第四十五批）：UpdateDialog 与 updatePrompt
        // 流删除，升级提醒只走智能卡片叠层里的 UPDATE 卡；长按快捷方式
        // 「检查更新」也一样（MainActivity.checkUpdateNow 直接写
        // latestAvailable 并 refresh，不再弹对话框）。
        // 2026-10-27 手势清理：隐藏确认框随隐藏手势入口一并删除
        //（长按面板、D1 右滑两个触发均已删除，弹窗就此无调用方）。
        // v0.68.32：盲操扇形——临时操作层级最高，在 MainScreen 最顶层绘制（盖住 Dock/卡片/弹窗）
        // v0.68.42：Dismissing（收起 120ms 内收+淡出）共用顶层
        // 2026-10-27 fan-quick-services 批：PhotoFlash 应用内快门闪作废（拍照直开系统相机）
        when (val s = blindFanState) {
            is BlindUiState.Selecting -> BlindCaptureFan(
                centerX = s.centerX,
                centerY = s.centerY,
                selectedIndex = s.modeIndex,
                segments = s.segments,
                direction = s.direction,
                modifier = Modifier.zIndex(100f),
            )
            is BlindUiState.Dismissing -> BlindCaptureFan(
                centerX = s.centerX,
                centerY = s.centerY,
                selectedIndex = -1,
                segments = s.segments,
                direction = s.direction,
                dismiss = true,
                modifier = Modifier.zIndex(100f),
            )
            is BlindUiState.Editing -> {
                val ctx = LocalContext.current
                val hapticView = LocalView.current
                var editSegs by remember(s) { mutableStateOf(s.segments) }
                var showAddSheet by remember(s) { mutableStateOf(false) }
                fun refreshEditSegs() {
                    val quicks = try {
                        QuickActionsPrefs.load(ctx).take(MAX_QUICK_SEGS)
                    } catch (_: Exception) { emptyList() }
                    val list = mutableListOf<FanSegment>(FanSegment.Photo)
                    list += quicks.map { FanSegment.Quick(it) }
                    repeat((MAX_QUICK_SEGS - quicks.size).coerceAtLeast(0)) {
                        list += FanSegment.AddSlot
                    }
                    editSegs = list
                }
                // 经＋段点入时自动弹出添加表
                LaunchedEffect(s) { if (s.openAddSheet) showAddSheet = true }
                BlindCaptureFan(
                    centerX = s.centerX,
                    centerY = s.centerY,
                    selectedIndex = -1,
                    segments = editSegs,
                    direction = s.direction,
                    editMode = true,
                    onDeleteQuick = { qi ->
                        // v0.68.64：按位置索引取最新列表（手势快照只定位置，引用不脏）
                        (editSegs.getOrNull(qi + 1) as? FanSegment.Quick)?.item?.let { item ->
                            QuickActionsPrefs.save(
                                ctx,
                                QuickActionsPrefs.load(ctx).filter { it.id != item.id }
                            )
                            refreshEditSegs()
                        }
                    },
                    onAddSlot = { showAddSheet = true },
                    onEditReorder = { from, to ->
                        val full = QuickActionsPrefs.load(ctx).toMutableList()
                        if (from in full.indices && to in full.indices && from != to) {
                            val item = full.removeAt(from)
                            full.add(to, item)
                            QuickActionsPrefs.save(ctx, full)
                            refreshEditSegs()
                            hapticView.tickHaptic()
                        }
                    },
                    onEditTapOutside = {
                        // v0.68.64：经 controller 退出（清 editPinned 并同步双端状态，
                        // 直接 Hidden 会导致 HomeScreen 副本残留、下次左滑无反应）
                        blindCtlRef?.exitEditMode()
                    },
                    modifier = Modifier.zIndex(100f),
                )
                if (showAddSheet) {
                    QuickActionAddFlow(
                        onDismiss = { showAddSheet = false },
                        onSaved = { item ->
                            val full = QuickActionsPrefs.load(ctx).toMutableList()
                            val at = editSegs.count { it is FanSegment.Quick }
                                .coerceIn(0, full.size)
                            full.add(at, item)
                            QuickActionsPrefs.save(ctx, full)
                            refreshEditSegs()
                            showAddSheet = false
                        }
                    )
                }
            }
            BlindUiState.Hidden -> { }
        }
    }
    }
}
