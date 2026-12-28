@file:OptIn(
    androidx.compose.ui.ExperimentalComposeUiApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package com.bobot.ailauncher.ui.apps

import android.app.Activity
import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import android.os.SystemClock
import android.provider.Telephony
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.bobot.ailauncher.data.BiometricAuth
import com.bobot.ailauncher.data.CalEvent
import com.bobot.ailauncher.data.CalendarRepository
import com.bobot.ailauncher.data.SmartCardAction
import com.bobot.ailauncher.data.createCalendarReminder
import com.bobot.ailauncher.ui.settings.isWriteCalendarGranted
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import com.bobot.ailauncher.ui.theme.AILauncherType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.bobot.ailauncher.data.ActionUsageTracker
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
import com.bobot.ailauncher.data.CapabilityRegistry
import com.bobot.ailauncher.data.IntentRegistry
import com.bobot.ailauncher.ui.home.clearIntentFocusOnOutsideTap
import com.bobot.ailauncher.data.AppUsageTracker
import com.bobot.ailauncher.data.HiddenApps
import com.bobot.ailauncher.data.InstalledApps
import com.bobot.ailauncher.data.UiPrefs
import com.bobot.ailauncher.data.DeepLinkServiceReport
import com.bobot.ailauncher.data.LlmCallResult
import com.bobot.ailauncher.data.LlmConfig
import com.bobot.ailauncher.data.LlmRouter
import com.bobot.ailauncher.data.BadgeProbe
import com.bobot.ailauncher.data.BadgeStickyStore
import com.bobot.ailauncher.data.AppBackgroundLatch
import com.bobot.ailauncher.data.ForegroundConfirm
import com.bobot.ailauncher.data.UnreadJumpLog
import com.bobot.ailauncher.data.hasUsageStatsPermission
import com.bobot.ailauncher.data.MarketGuide
import com.bobot.ailauncher.data.NotificationRepository
import com.bobot.ailauncher.data.SmartCardActions
import com.bobot.ailauncher.data.SmartCardRepository
import com.bobot.ailauncher.data.SmsRepository
import com.bobot.ailauncher.data.UserIntentMapping
import com.bobot.ailauncher.data.deriveUnreadApps
import com.bobot.ailauncher.data.groupAppsByLetter
import com.bobot.ailauncher.data.unreadRowText
import com.bobot.ailauncher.data.withoutPkgs
import com.bobot.ailauncher.service.LauncherNotificationService
import com.bobot.ailauncher.ui.theme.AILauncherColors
import com.bobot.ailauncher.ui.theme.AppCenterBackgroundAlpha
import com.bobot.ailauncher.ui.theme.pageTextureBackground
import com.bobot.ailauncher.ui.theme.pageTextureGradientColors
import com.bobot.ailauncher.ui.theme.rememberReduceMotion
import com.bobot.ailauncher.ui.theme.statusBarsTopPadding
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale
import com.bobot.ailauncher.ui.island.IslandToasts
import com.bobot.ailauncher.util.ensureListenerBound

/**
 * 应用中心（v0.22，PRD 重设计方向）：D3 全屏单列表，只干一件事——最快找到应用。
 * - 顶部：Header（"应用"标题 + 设置齿轮）
 * - 搜索（吸顶）：与首页同一个意图胶囊组件（10-21 新规格合二为一）——打字过滤网格
 *   （拼音/首字母/自然语言/模糊四档匹配，AppSearchIndex），提交/点「问七仔」回首页交协调器
 * - 下面直接连全部应用 A-Z 列表（字母分组头 + 行）
 * - Rail 只做定位：字母跳转对应字母
 * - v0.22：分类区取消（Bob 决定，等需要时再重新设计）；AllAppsScreen 死代码删除
 * - 手势签名：左滑=多 / 右滑=少
 */
// 反馈闭环（Bob 2026-11-06）：选择器用 ModalBottomSheet（实验 API），
// 与 PullUpDock 同款——这里补 ExperimentalMaterial3Api。
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
/** 应用中心返回消费口：MainScreen 返回先问这里（见登记处）。 */
object AppCenterBackState {
    var consume: (() -> Boolean)? = null
}

@Composable
fun AppCenterContent(
    onOpenSettings: () -> Unit,
    onPullDownToD2: () -> Unit,
    onHeaderSwipeRight: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // 通知监听自查重绑（Bob 2026-11-08 20:42：通知栏有新通知，应用中心却没
    // 有未读组、角标也没有——监听断了就一直断着，角标流冻结在空 map）。
    // 首页已有 ON_RESUME 复核，应用中心没有；但应用中心是同 Activity 的
    // 浮层（PullUpDock.FullAppsOverlay），打开它 Activity 不走 ON_RESUME，
    // 所以进组合时立即复核一次，在屏期间 Activity 回到前台时再复核。
    // 只在“已授权限但未连接”时重绑（ensureListenerBound 内含 30 秒节流），
    // 已连接或未授权限时不做任何事。
    // 前台再推一次当前角标流（Bob 2026-11-08 21:54）：监听已连接时
    // ensureListenerBound 什么也不做；但探针里可能躺着自上次推送后记下
    // 的数（广播在服务断开时到达、或 manifest 接收器记下后尚未合入），
    // 进应用中心时推一次，把已记下的探针数合进去。推数是读数重算、
    // 不 toggle 组件，不共用重绑的 30 秒节流；触发点是进组合与回到
    // 前台（用户动作），不是状态循环，不另加节流。未连接时无-op。
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        ensureListenerBound(context)
        LauncherNotificationService.requestBadgeRecompute()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ensureListenerBound(context)
                LauncherNotificationService.requestBadgeRecompute()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // 监听翻 true 补推一次（Bob 2026-11-09 12:20 ①：版本升级后角标要等下一条
    // 通知才更新——进组合时那次同步重算撞上服务还没回来（instance 为 null 时
    // 空操作），重绑是异步 toggle；监听翻成 true 说明重绑落地了，这时再推
    // 一次，把在用通知/短信/探针/粘性数合进角标。只在 false→true 跳变时推
    // 一次（drop(1) 跳过进组合时的初值，已连接时那次同步推已覆盖；推数只改
    // badgeCounts、不改 isConnected，不会自激）。与 DisposableEffect 里的
    // 同步推互补，不共用重绑的 30 秒节流。
    LaunchedEffect(Unit) {
        snapshotFlow { NotificationRepository.isConnected.value }
            .drop(1)
            .filter { it }
            .collect { LauncherNotificationService.requestBadgeRecompute() }
    }
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val hapticView = LocalView.current
    val onPullDownState = rememberUpdatedState(onPullDownToD2)
    val onHeaderSwipeRightState = rememberUpdatedState(onHeaderSwipeRight)
    // v0.68.95（F-04）：装卸失效改走全进程同源机制——自带的 PACKAGE 广播
    // 接收器删除，改由 InstalledApps.epoch（.88）驱动 AppCatalog 在 IO 线程
    // 重建全表与搜索索引，本屏组合期只读快照（见下方各列表的派生口径）。
    val installedEpoch by InstalledApps.epoch.collectAsState()
    val catalog by AppCatalog.snapshot.collectAsState()
    // v0.40.0：长按 → 真弹窗快捷菜单（与 Dock 长按同一套 AppPopupMenu，替代 bottom sheet）
    var popupApp by remember { mutableStateOf<AppInfo?>(null) }
    // v0.40.2：惯用手设置已删除；右侧一条可见 rail + 左侧隐形触发区，左右手都可操作
    // v0.41.9：已隐藏应用版本号：变化时 A-Z 自动重算过滤
    val hiddenVersion = HiddenApps.version.intValue
    LaunchedEffect(installedEpoch, hiddenVersion) { AppCatalog.ensure(context) }
    val hidden = remember(hiddenVersion) { HiddenApps.getHidden(context) }
    // v0.41.18（Bob）：隐藏应用不再用独立页面，放到主列表末尾的"隐藏"分组；
    // 解锁后可像正常应用一样直接打开，不用先恢复。
    // v0.41.17：隐藏区解锁状态——未解锁时分组显示锁定占位，点按才触发面部/指纹
    var hiddenUnlocked by remember { mutableStateOf(false) }
    // v0.68.95（F-04）：从仓库快照的原始枚举派生（纯内存过滤/排序）——此前在
    // 组合期同步 listLaunchableApps 整表查询，装卸一次全表在主线程重跑。
    val hiddenApps = remember(catalog, hidden) {
        if (hidden.isEmpty()) emptyList()
        else {
            val collator = Collator.getInstance(Locale.CHINA)
            (catalog?.apps ?: emptyList())
                .filter { it.packageName in hidden }
                .sortedWith { a, b -> collator.compare(a.label.toString(), b.label.toString()) }
        }
    }
    // v0.41.31（Bob）：Dock 分区——A 之前，像隐藏分区一样；
    // UiPrefs.getDockPinned 转 AppInfo（按置顶顺序，去隐藏、去未读）
    val dockTick by UiPrefs.dockTick.collectAsState()
    // v0.56.2（Bob）：Rail 图标闪烁
    val railFlashState by UiPrefs.railFlash.collectAsState()
    val (flashTick, flashTarget) = railFlashState
    // v0.22：分类区取消（等需要时再重新设计），只保留 A-Z
    // （2026-11-14 长按 bug：本块从 Dock 分区之后移到之前——dockApps 要
    // 滤未读，得先算出 unreadMemberPkgs；派生口径一字不动。）

    // A-Z 数据：全部可启动应用（去自己、去隐藏），中文按拼音首字母排序分组。
    // v0.68.95（F-04）：直接读仓库快照的可见集（IO 构建、口径与原组合期实现
    // 逐字一致：去自己/去隐藏 + Collator(CHINA) 排序）；装卸时快照在后台换代，
    // 结果到了才换表，组合期不再整表同步重建。
    val azApps = catalog?.visibleApps ?: emptyList()
    // 未读组（Bob 2026-11-07 晚）：角标 > 0 的应用排到 A 前面最优先显示。
    // badgeCounts 是角标计数口径（451：三路最大值），本批只读它，不改计数。
    val badgeCounts by NotificationRepository.badgeCounts.collectAsState()
    val unreadApps = remember(azApps, badgeCounts) { deriveUnreadApps(azApps, badgeCounts) }
    val unreadMemberPkgs = remember(unreadApps) { unreadApps.map { it.packageName }.toSet() }
    val unreadVisible = unreadApps.isNotEmpty()
    // 改版未读限三行折叠展开态（锚点占位随之算，见 unreadSectionSize）。
    var unreadExpanded by remember { mutableStateOf(false) }
    val dockApps = remember(catalog, dockTick, hidden, unreadMemberPkgs) {
        val pinned = UiPrefs.getDockPinned(context)
        if (pinned.isEmpty()) emptyList()
        else {
            val all = (catalog?.apps ?: emptyList()).associateBy { it.packageName }
            // 2026-11-14（Bob 长按微信 bug）：未读组里的应用只在未读组出现
            // （453 单一归属口径也覆盖 Dock 分区）——置顶又未读的应用此前同
            // 时进 Dock 分区与未读组，长按时快捷浮层渲染两份、Dock 行的拖拽
            // 手柄冒在未读行旁、首行幽灵 ★ 随展开的面板脱离行。读完角标归零
            // 即回 Dock 分区（dockOrder 经 LaunchedEffect(dockApps) 同步）。
            pinned.mapNotNull { all[it] }
                .filter { it.packageName !in hidden && it.packageName !in unreadMemberPkgs }
        }
    }
    // v0.41.34（Bob）：Dock 分区拖动排序——本地顺序状态，拖动时实时更新，松手保存。
    // VerifyError 修复：此状态须留在 AppCenterContent——LazyListScope 段函数不是
    // @Composable 语境，不能持有 remember/LaunchedEffect，故不在 Dock 段内。
    val dockOrder = remember { mutableStateListOf<AppInfo>().apply { addAll(dockApps) } }
    var draggingDockPkg by remember { mutableStateOf<String?>(null) }
    var dockDragOffsetY by remember { mutableStateOf(0f) }
    LaunchedEffect(dockApps) {
        if (draggingDockPkg == null) {
            dockOrder.clear()
            dockOrder.addAll(dockApps)
        }
    }
    // Dock 分区占位：行(N) + 间距(1)；为空时不显示
    // v0.41.32（Bob）：幽灵 ★ 与第一行同行，不再单独占一行
    val dockSectionSize = if (dockApps.isNotEmpty()) dockApps.size + 1 else 0

    // 动词圆签（Bob 2026-12-26 A）：归类覆盖 tick 驱动重算，
    // 空词隐藏，未读只计主归类；筛选态目录未读在前、其余字母序。
    var selectedVerb by remember { mutableStateOf<AppVerb?>(null) }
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
    var aiSelected by remember { mutableStateOf(false) }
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

    // 未读组打磨（Bob 2026-11-08 08:02 反馈①）：
    // - 每包最新一条在用通知（完整列表，不截 20 条），供预览行 + 左滑启用判定；
    // - 短信包（默认 + 可见）用于识别短信应用（预览取未读短信正文）；
    // - 短信预览正文：IO 线程读最新一条未读短信（只读，不存），短信角标变了就重读。
    val latestActiveByPackage by NotificationRepository.latestActiveByPackage.collectAsState()
    val activeNotifPkgs = remember(latestActiveByPackage) { latestActiveByPackage.keys }
    val smsPackages = remember(context) {
        val def = try { Telephony.Sms.getDefaultSmsPackage(context) } catch (_: Exception) { null }
        listOfNotNull(def, SmsRepository.resolveVisibleSmsPackage(context)).toSet()
    }
    val smsAppInUnread = remember(unreadApps, smsPackages) {
        unreadApps.any { it.packageName in smsPackages }
    }
    val smsBadge = remember(badgeCounts, smsPackages) {
        smsPackages.sumOf { badgeCounts[it] ?: 0 }
    }
    var smsPreviewBody by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(smsAppInUnread, smsBadge) {
        if (!smsAppInUnread) {
            smsPreviewBody = null
            return@LaunchedEffect
        }
        smsPreviewBody = withContext(Dispatchers.IO) {
            SmsRepository.latestUnreadSmsBody(context)
        }
    }
    // 未读组每行文案（Bob 2026-11-08 22:45：行名取最新通知标题、预览只留正文；
    // 竖屏 + 横屏共用同一份）。rowTexts 全覆盖未读组；previews 只含带预览的包，
    // displayNames 全覆盖（无标题时即应用名）。
    val unreadRowTexts = remember(unreadApps, latestActiveByPackage, smsPackages, smsPreviewBody) {
        unreadApps.associate { app ->
            val isSms = app.packageName in smsPackages
            app.packageName to unreadRowText(
                appLabel = app.label.toString(),
                latest = latestActiveByPackage[app.packageName],
                smsBody = if (isSms) smsPreviewBody else null,
                isSmsApp = isSms
            )
        }
    }
    val unreadPreviews = remember(unreadRowTexts) {
        unreadRowTexts.mapNotNull { (pkg, row) -> row.preview?.let { pkg to it } }.toMap()
    }
    val unreadDisplayNames = remember(unreadRowTexts) {
        unreadRowTexts.mapValues { (_, row) -> row.displayName }
    }
    // 未读组左滑清理：取消该包的在用通知（走通知监听服务），角标随之重算。
    val onClearUnreadNotifications: (String) -> Unit = { pkg ->
        LauncherNotificationService.cancelNotificationsForPackage(pkg)
    }
    // 未读组右滑关通知（Bob 2026-11-14 09:55 亲定右滑）：跳到该应用的
    // 应用信息页，由用户拨「允许推送通知」开关（第三方关不掉别的 App
    // 的通知权限）；2026-11-15 改走这页：直接跳通知设置页在 Bob 的中兴
    // 机上对微信白屏闪退，应用信息页能正常打开、开关就直接在那页上。
    // 打不开时 openAppDetailsPage 自己 toast 兜底。行不消失——关掉后
    // 角标重算、行自然离组；角标来自短信库等非通知口径时，关权限后行仍
    // 在（收据写明）。
    val onDisableUnreadNotifications: (String) -> Unit = { pkg ->
        openAppDetailsPage(context, pkg)
    }
    // 折叠组（419）：不活跃集——可见 = azApps（已去隐藏、去自己）；共享规则
    // （AppUsageTracker.inactiveMembers：系统 UsageStats 优先，没授权退回
    // 自己记的＋首次见到宽限；固定位永远不进）。inactiveTick 由 launchApp
    // 在真实启动时 +1，逼出重组（否则回应用中心时 N 不刷新）。
    // 一键隐藏按钮的 N 与折叠组成员同源（同一规则、同一集合）。
    var inactiveTick by remember { mutableIntStateOf(0) }
    val inactiveTargets = remember(azApps, dockTick, inactiveTick, unreadMemberPkgs) {
        // 未读组：有角标的应用不进折叠组——未读消息即不算“不常用”，
        // 只在未读组出现（与进组后从字母组移出同一做法）。
        withoutPkgs(AppUsageTracker.inactiveMembers(context, azApps), unreadMemberPkgs)
    }
    // 折叠组（421 安静版）：本地态与持久化镜像——动作须当场见效（只写 prefs
    // 不触发重组，列表不会立刻变），故两态本地持有、动作时双写。
    // 419 的确认弹窗已删（Bob：太干扰）：组在 N>0 且未被取消压制时自动
    // 出现（默认收着）；用户在组底点“取消折叠”即压制，N 再多 10 个时
    // 安静重现，不弹任何东西。
    var foldExpandedState by remember { mutableStateOf(UiPrefs.getFoldExpanded(context)) }
    var foldLastDeclinedN by remember { mutableStateOf(UiPrefs.getFoldLastDeclinedN(context)) }
    // 压制：点过“取消折叠”且 N 还没比取消时多 10 个
    val foldSuppressed = foldLastDeclinedN >= 0 && inactiveTargets.size < foldLastDeclinedN + 10
    // 未压制时成员即不活跃集（从 A-Z 拿掉，分组时先分出折叠组）；
    // 新变不常用的自动进来（inactiveTargets 重算即进）。
    val foldMembers = if (foldSuppressed) emptyList() else inactiveTargets
    val foldVisible = foldMembers.isNotEmpty()
    val foldMemberPkgs = remember(foldMembers) { foldMembers.map { it.packageName }.toSet() }
    val azGroups: List<Pair<Char, List<AppInfo>>> = remember(azApps, foldMemberPkgs, unreadMemberPkgs) {
        // 进折叠组 / 未读组的应用从字母组移出（只在一处出现）；某字母
        // 的应用全被移走时该字母组变空、rail 字母自动消失（与折叠组一致）。
        val rest = if (foldMemberPkgs.isEmpty() && unreadMemberPkgs.isEmpty()) azApps
            else azApps.filter { it.packageName !in foldMemberPkgs && it.packageName !in unreadMemberPkgs }
        groupAppsByLetter(rest) { app -> groupKey(app.label) { c -> pinyinInitialWithDict(context, c) } }
    }
    // Bob 2026-11-03 回滚：字母导航回 409 加过滤前——letters 只取 azGroups
    // （有应用字母集），不再跟搜索结果走；搜索态 rail 按上一条已隐藏
    val letters = remember(azGroups) { azGroups.map { it.first } }

    // v0.21：应用中心搜索（PRD §三十三）——拼音/首字母/自然语言/模糊
    // 意图改进一批：状态迁到 TextFieldValue（与首页共用同一胶囊组件、同一 composing
    // 语义）；query 是其文本的派生读法，「问七仔」行与提交沿用原始文本即时响应。
    var queryField by remember { mutableStateOf(TextFieldValue("")) }
    val query = queryField.text
    // 过滤词经约 120ms 防抖落定，组合中（拼音未上屏）暂停更新——网格不逐键重算、
    // 不被拼音半成品串扰动（与首页本地搜索同一机制、同一函数 AppSearchIndex.search，
    // 频次破同分排序也同享）。
    var filterQuery by remember { mutableStateOf("") }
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
    var retryLoading by remember { mutableStateOf(false) }
    var llmRetryResults by remember { mutableStateOf<List<AppInfo>?>(null) }
    var showChooser by remember { mutableStateOf(false) }
    var chooserApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var lastLlmCapabilityId by remember { mutableStateOf<String?>(null) }
    // 443（Bob 2026-11-07 下午）：大模型认出意图但本机没装对应应用时，
    // 空态出应用市场指引，搜索词存在这里（null = 不出指引）。
    var marketGuideTerm by remember { mutableStateOf<String?>(null) }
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
    // 字母 → LazyColumn item index（每字母：N 行 + 1 组间呼吸间距）
    // v0.41.8（Bob）：字母不再独占一行（浪费纵向空间），回到每组首行行内幽灵字母；
    // 吸顶仍由悬停 overlay 实现
    // Bob 2026-11-03 回滚：锚点回 409 加过滤前——只按完整列表算
    // （Dock 分区在前、每组＋1 组间呼吸），不再跟搜索结果走
    // 前移到搜索 effect 之前：取消输入态的落点（下）要读它
    // 未读组段占位：N 行＋组间呼吸 1 项（始终展开、无组底行；464 起组头
    // 已删，不再占 1 项）；N==0 时不占位。未读段在 Dock 分区之后、A 组之前，
    // 字母锚点随之后移，折叠/隐藏段锚点亦然。
    // 改版：组头删、限三行——占位＝可见行＋折叠行（>3 时 1）。
    val unreadSectionSize = if (unreadVisible) {
        unreadVisibleCount(unreadApps.size, unreadExpanded) +
            if (unreadFoldText(unreadApps.size, unreadExpanded) != null) 1 else 0
    } else 0
    // 未读首行 index（464 起组头已删：此前是组头 index，值不变，仍是
    // Dock 分区之后第一项，现指向未读第一行；搜索取消/默认进入/rail
    // 信封的落点都是它）。
    val unreadFirstIndex = dockSectionSize
    val letterAnchors = remember(azGroups, dockSectionSize, unreadSectionSize) {
        val m = mutableMapOf<Char, Int>()
        var idx = dockSectionSize + unreadSectionSize // v0.41.31：Dock 分区在前，字母锚点后移；未读段又占一段
        azGroups.forEach { (letter, apps) ->
            m[letter] = idx
            idx += apps.size + 1
        }
        m
    }

    // 开始搜索时滚到顶部；退出搜索时恢复进入前位置
    val listState = rememberLazyListState()
    // 应用中心升级：退出搜索恢复进入前位置（只记首次进入搜索前的位置，
    // 首帧 searching=false 时不滚，避免与默认定位到首字母组打架）
    var savedListPosition by remember { mutableStateOf(0) }
    var hadSearched by remember { mutableStateOf(false) }
    LaunchedEffect(searching) {
        if (searching) {
            savedListPosition = listState.firstVisibleItemIndex
            hadSearched = true
            listState.scrollToItem(0)
        } else if (hadSearched) {
            // 取消输入态后统一落到列表顶（Bob 2026-11-05）：不再恢复进入前
            // 位置。进入前位置常是 0——首帧 catalog 为空时默认定位到 A
            // 的一次滚动被空耗（见下 dockInitialScrollDone），列表停在
            // 收藏区，savedListPosition 记下 0，恢复即落到收藏。
            // 未读组在则落未读组、否则落 A（437 的“落 A”改成“第一组”）。
            // A 组没有时退到首个字母组，再没有才退回进入前位置。
            val firstAnchor = if (unreadVisible) unreadFirstIndex
                else letterAnchors['A']
                    ?: letterAnchors[letters.firstOrNull()]
                    ?: savedListPosition
            listState.scrollToItem(firstAnchor)
        }
    }

    val nested = rememberPullDownConnection(listState, onPullDownState.value)

    // v0.41.31：隐藏分区第一个 item 的绝对 index（供 rail 眼睛按钮跳转）
    // v0.41.32：隐藏头已并入第一行，index 不变
    val azTotalItems = remember(azGroups) { azGroups.sumOf { it.second.size + 1 } }
    // 折叠组（421 安静版）：段占位——组头 1 项＋（展开时 N 行＋组底行 1）＋
    // 组间呼吸 1 项；收起 2 项、展开 3＋N 项；压制或 N==0 时不占位。
    // 隐藏段锚点随之移位。
    // A 杂志排版：折叠段组间 spacer 已删（组标行即分隔），占位少 1
    val foldSectionSize = if (foldVisible) (if (foldExpandedState) 2 + foldMembers.size else 1) else 0
    val foldHeaderIndex = dockSectionSize + unreadSectionSize + azTotalItems
    val hiddenHeaderIndex = foldHeaderIndex + foldSectionSize

    // v0.67.13（Bob）：主屏 picker 连续驱动——手指不松开时持续跟随滚动
    val homeTarget by UiPrefs.homeRailTarget.collectAsState()
    val homeLetter by UiPrefs.homeRailLetter.collectAsState()
    LaunchedEffect(homeTarget, homeLetter, letterAnchors) {
        // 落点解析与横屏共用 resolveHomeTargetAnchor（字母兜底向后
        // 优先、再向前，两端同一规则）：竖屏收藏区在列表顶（fav=0）、
        // 隐藏头下标恒可算（hidden=hiddenHeaderIndex），与原 inline
        // 三分支逐项等价。
        resolveHomeTargetAnchor(
            homeTarget, homeLetter, letterAnchors,
            fav = 0, hidden = hiddenHeaderIndex
        )?.let { anchor -> listState.scrollToItem(anchor) }
    }

    // 吸顶图标轨段表（Bob 2026-12-23 B 同材质连片＋字母入轨）：
    // 段序与列表一致（星标→未读→字母→折叠→隐藏），组标 index 与
    // letterAnchors/foldHeaderIndex/hiddenHeaderIndex 同口径。
    val stickySections = remember(
        dockApps, unreadApps, unreadVisible, azGroups, letterAnchors,
        foldVisible, foldExpandedState, foldMembers, foldHeaderIndex, unreadExpanded,
        hiddenApps, hiddenUnlocked, inactiveTargets, hiddenHeaderIndex,
        dockSectionSize, unreadSectionSize
    ) {
        buildAppCenterStickySections(
            dockApps, unreadApps, unreadVisible, unreadFirstIndex, unreadExpanded,
            azGroups, letterAnchors, foldVisible, foldExpandedState, foldMembers,
            foldHeaderIndex, hiddenApps, hiddenUnlocked, inactiveTargets, hiddenHeaderIndex,
        )
    }
    val stickyTrail = rememberAppCenterStickyTrail(
        listState = listState,
        sections = stickySections,
        density = density
    )
    // rail scrub 聚焦项（聚焦窗）：rail 段上报，轨徽章同步金色强调
    var railFocusItem by remember { mutableStateOf<RailItem?>(null) }
    // 设置齿轮推走位移（Bob 2026-12-26）：基准为入场锚点
    // （未读组/A 组，搜索态列表顶），滚过即推走不吸顶。
    val settingsGearBaseline = if (searching) 0
        else if (unreadVisible) unreadFirstIndex
        else letterAnchors[letters.firstOrNull()] ?: 0
    val settingsGearOffsetPx by remember(settingsGearBaseline) {
        derivedStateOf {
            settingsGearPushOffsetPx(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
                settingsGearBaseline
            )
        }
    }
    // v0.41.31（Bob）：打开应用中心默认从 A（首个字母组）开始，不显示 Dock 分区；
    // 除非用户点 rail ★ 才去看 Dock
    var dockInitialScrollDone by remember { mutableStateOf(false) }
    LaunchedEffect(letterAnchors, unreadVisible) {
        if (!dockInitialScrollDone && (letters.firstOrNull() != null || unreadVisible)) {
            // 只有字母组就绪时才消耗一次定位；首帧 catalog 为空（快照在
            // IO 构建，AppCatalog.snapshot 初值 null）时不消耗，等 catalog
            // 到位、letterAnchors 变化后再定位——否则一次定位被空耗，
            // 列表停在收藏区（item 0），搜索开始时 savedListPosition 记下 0。
            // 打开应用中心默认落在列表顶：未读组在则未读组、否则 A。
            dockInitialScrollDone = true
            val firstAnchor = if (unreadVisible) unreadFirstIndex
                else letterAnchors[letters.firstOrNull()] ?: 0
            if (firstAnchor > 0) listState.scrollToItem(firstAnchor)
        }
    }

    // 意图改进一批：点结果打开应用时先收键盘（清焦点 + 收 IME），与首页点本地
    // 结果同规则；「问七仔」路径不走这里（回首页后由首页规则收），行为不变。
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // v0.68.93（布局与交互 Loop 一批①）：与首页同病同修——胶囊聚焦态与范围
    // 供根 Box 的点外部观察者用（clearIntentFocusOnOutsideTap）。
    var intentFocused by remember { mutableStateOf(false) }
    var intentBoundsInRoot by remember {
        mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
    }
    var rootPosInRoot by remember {
        mutableStateOf(androidx.compose.ui.geometry.Offset.Zero)
    }
    // 426（Bob 2026-11-04 点 X 回设置页）：morph 按钮位 bounds（胶囊框外，
    // 点它不算点外面；见根 Box 观察者的 extraBoundsInHost 排除。横屏经
    // onMorphButtonPositioned 回传同一状态，两面同一时刻只一面在屏上）。
    var morphButtonBoundsInRoot by remember {
        mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
    }

    // 686 崩溃修复：启动/反馈闭环函数组抽到 AppCenterLauncher（见类注释），
    // 这里只接线。lastLaunch 状态仍在此持有，实例每次重组新建防捕获陈旧。
    var lastLaunch by remember { mutableStateOf<Pair<String, Long>?>(null) }
    val launcher = AppCenterLauncher(
        context = context,
        scope = scope,
        focusManager = focusManager,
        keyboardController = keyboardController,
        queryText = { queryField.text },
        filterQuery = { filterQuery },
        searchIndex = { searchIndex },
        latestActiveByPackage = { latestActiveByPackage },
        onClearUnreadNotifications = onClearUnreadNotifications,
        onLaunchRecorded = { inactiveTick++ },
        retryLoading = { retryLoading },
        setRetryLoading = { retryLoading = it },
        setChooserApps = { chooserApps = it },
        setShowChooser = { showChooser = it },
        setLlmRetryResults = { llmRetryResults = it },
        marketGuideTerm = { marketGuideTerm },
        setMarketGuideTerm = { marketGuideTerm = it },
        lastLlmCapabilityId = { lastLlmCapabilityId },
        setLastLlmCapabilityId = { lastLlmCapabilityId = it },
        setHiddenUnlocked = { hiddenUnlocked = it },
        lastLaunch = lastLaunch,
        setLastLaunch = { lastLaunch = it },
    )
    val launchApp: (AppInfo) -> Boolean = launcher::launchApp
    val openUnreadApp: (AppInfo) -> Boolean = launcher::openUnreadApp
    val scheduleUnreadCancelAfterOpen: (AppInfo) -> Unit = launcher::scheduleUnreadCancelAfterOpen
    val onRetryClick: () -> Unit = launcher::onRetryClick
    val onMarketGuideClick: () -> Unit = launcher::onMarketGuideClick
    val onChooserPick: (AppInfo) -> Unit = launcher::onChooserPick
    val hideApp: (AppInfo) -> Unit = launcher::hideApp
    val unhideApp: (AppInfo) -> Unit = launcher::unhideApp
    val unlockHiddenApps: () -> Unit = launcher::unlockHiddenApps

    // v0.16.1：A-Z 行左滑操作同时只展开一个——列表级单态，新展开自动收起上一个
    var expandedActionsPkg by remember { mutableStateOf<String?>(null) }
    // v0.41.23（Bob v4）：右滑眼睛保持状态——与 expandedActionsPkg 互斥，
    // 同一时间只有一个应用生效
    var revealedHidePkg by remember { mutableStateOf<String?>(null) }

    // v0.68.45（Bob）：列表一滚动就收起滑动行——白卡跟着滚看上去像 bug
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            expandedActionsPkg = null
            revealedHidePkg = null
        }
    }

    // 文案审计第 2 批：首进 peek——按展示顺序（程序坞 → 未读 → A-Z）取前 3 行，
    // 行尾常驻 ★／眼睛小图标；滑开浮层或点过一次行动作后撤下
    // （rowActionsUsedTick 驱动重算，见 UiPrefs.setRowActionsUsed）。
    val rowActionsUsedTick by UiPrefs.rowActionsUsedTick.collectAsState()
    val rowActionsUsed = remember(rowActionsUsedTick) { UiPrefs.hasUsedRowActions(context) }
    val peekPkgs = remember(rowActionsUsed, dockApps, unreadApps, azGroups) {
        if (rowActionsUsed) emptySet()
        else firstPeekPkgs(
            dockApps.map { it.packageName },
            unreadApps.map { it.packageName },
            azGroups.flatMap { (_, apps) -> apps.map { it.packageName } }
        )
    }

    // A 分区托盘入场：整页从下方滑入、内容已就位，砍逐行级联；
    // 减动态直接就位。透明度恒 1，主内容立即可见。
    var pageEntered by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { pageEntered = true }
    val pageEntranceProgress by animateFloatAsState(
        targetValue = if (pageEntered) 1f else 0f,
        animationSpec = tween(
            if (reduceMotion) 0 else 240, easing = FastOutSlowInEasing
        ),
        label = "acPageEntrance"
    )
    // 星标编辑态（长按星标组头进/出）：手柄只在编辑态出现。
    var dockEditMode by remember { mutableStateOf(false) }
    // 未读新到高亮：与上一份未读包名集比差集，新进组的行暖金底衰减；
    // 首份（打开时已有未读）不高亮，避免与入场级联打架。
    var seenUnreadPkgs by remember { mutableStateOf<Set<String>?>(null) }
    var unreadHighlightPkgs by remember { mutableStateOf<Set<String>>(emptySet()) }
    val unreadPkgSet = remember(unreadApps) { unreadApps.map { it.packageName }.toSet() }
    LaunchedEffect(unreadPkgSet) {
        val seen = seenUnreadPkgs
        if (seen == null) {
            seenUnreadPkgs = unreadPkgSet
        } else {
            val fresh = unreadPkgSet - seen
            seenUnreadPkgs = unreadPkgSet
            if (fresh.isNotEmpty()) {
                unreadHighlightPkgs = fresh
                delay(1200)
                unreadHighlightPkgs = emptySet()
            }
        }
    }

    // A 分区托盘：未读预览静态完整短句不横滚（横滚左端裁切
    // 像被切断）；短句已由 unreadPreviewShortSentence 截首句，
    // 超长单行省略。手指按下观察随之撤。

    // 行动作公共参数（AppCenterSections.kt）：各列表段共用同一份。
    val rowActions = AppCenterRowActions(
        popupApp = popupApp,
        onPopupAppChange = { popupApp = it },
        expandedActionsPkg = expandedActionsPkg,
        // 文案审计第 2 批：行被滑开浮层即算“滑过一次”，peek 随之撤下。
        onExpandedActionsChange = { if (it != null) UiPrefs.setRowActionsUsed(context); expandedActionsPkg = it },
        revealedHidePkg = revealedHidePkg,
        onRevealedHideChange = { if (it != null) UiPrefs.setRowActionsUsed(context); revealedHidePkg = it },
        hapticView = hapticView,
        context = context,
        onLaunchApp = launchApp,
        onOpenUnreadApp = openUnreadApp,
        onUnreadRowOpened = scheduleUnreadCancelAfterOpen,
        onHideApp = hideApp,
        peekPkgs = peekPkgs,
        unreadHighlightPkgs = unreadHighlightPkgs
    )


    // 高置信意图签（Bob 2026-12-26）：默认只有搜索图标，仅精准
    // 下一步才向左展开；分钟 tick 让过期签及时消失。未读永不出签。
    val smartCards by SmartCardRepository.cards.collectAsState()
    var chipNowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            chipNowMs = System.currentTimeMillis()
            delay(60_000L)
        }
    }
    var chipEvents by remember { mutableStateOf<List<CalEvent>>(emptyList()) }
    LaunchedEffect(chipNowMs) {
        chipEvents = withContext(Dispatchers.IO) {
            if (CalendarRepository.hasCalendarPermission(context)) {
                CalendarRepository.loadTodayEvents(context)
            } else emptyList()
        }
    }
    val intentChip = remember(smartCards, chipNowMs, chipEvents) {
        highConfidenceIntentChip(
            smartCards, chipNowMs,
            reminderReady = isWriteCalendarGranted(context),
            events = chipEvents
        )
    }
    // v0.68.70（Bob）：横屏判断改用量实际尺寸（LocalConfiguration 也不可靠）；
    // 声明提前到底部栏滚动判定之前，赋值仍在 Column onSizeChanged。
    var isLandscapeAc by remember { mutableStateOf(false) }

    // C 方签融合（Bob 2026-12-26 定版）：底部方签排与搜索同排，
    // 搜索固定右下；点搜索进 B 键盘顶栏，取消/收键盘回按钮态
    // （此前只是收键盘、顶栏还留着，Bob 指出要回按钮态）。
    var intentSearchOpen by remember { mutableStateOf(false) }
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
    // 应用上滑签收起（Bob 定版）：上滑累计超 48dp 方签收起只留
    // 搜索钮，下滑超阈值/回顶恢复；筛选态签保持露出（要能换词）。
    var verbChipsCollapsed by remember { mutableStateOf(false) }
    var verbChipsScrollAccum by remember { mutableStateOf(0f) }
    val verbChipsThresholdPx = with(density) { IntentBarCollapseThresholdDp.dp.toPx() }
    fun onVerbChipsScroll(deltaPx: Float, atTop: Boolean) {
        val r = intentBarCollapsedAfterScroll(
            verbChipsCollapsed, verbChipsScrollAccum, deltaPx, atTop,
            verbChipsThresholdPx
        )
        verbChipsCollapsed = r.first
        verbChipsScrollAccum = r.second
    }
    val verbChipsVisible = !verbChipsCollapsed || filterActive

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
        if (!isLandscapeAc) {
            AppCenterStickyTrailRow(
                trail = stickyTrail,
                searching = searching,
                searchCount = displayResults?.size ?: 0,
                reduceMotion = reduceMotion,
                railFocusItem = railFocusItem,
                onLaunchApp = { launchApp(it) },
                onJumpToSection = { section ->
                    scope.launch { listState.animateScrollToItem(section.headerIndex) }
                },
                settingsGearOffsetPx = settingsGearOffsetPx,
                onOpenSettings = onOpenSettings
            )
        }

        // C 方签融合：动词签移到底部与搜索同排（见底部栏），
        // 顶部不再另起整行大圆签。
        // v0.68.62（Bob）：横屏双栏——左索引右网格，竖屏用原单列
        if (isLandscapeAc) {
            AppCenterLandscape(
                azGroups = if (!filterActive) azGroups else
                    groupAppsByLetter(verbApps) { app ->
                        groupKey(app.label) { c -> pinyinInitialWithDict(context, c) }
                    },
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
                onSearchFieldChange = ::onQueryFieldChange,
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
        } else {
        // ---- 单列表：分类区在上，A-Z 列表直接在下 ----
        // v0.41.8：clipToBounds——悬停字母被顶走时不画出列表区域，不会跑到搜索栏上面（Bob）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
                // 字母导航等高（Bob 2026-10-25 追问）：列表容器实测高写给首页选择器
                // 做等高来源；键盘弹出时刊头标题区隐藏、容器高会变，只在键盘收起时采。
                .onSizeChanged { if (!imeVisible) UiPrefs.appCenterListHeightPx.value = it.height }
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    // 冒烟断言锚点：列表高度必须占屏高大头，防 665 式
                    // weight 分到 0 高整列空白（齿轮在场断言抓不到）。
                    .testTag("appcenter_list")
                    .fillMaxSize()
                    // 应用中心升级：composing 期间结果区降透明度至 0.6（Bob 定稿③）
                    .graphicsLayer { alpha = if (composingDim) 0.6f else 1f }
                    .nestedScroll(nested)
                    .nestedScroll(remember {
                        object : NestedScrollConnection {
                            override fun onPreScroll(
                                available: Offset,
                                source: NestedScrollSource
                            ): Offset {
                                if (source == NestedScrollSource.UserInput) {
                                    // available.y<0 内容上移（上滑）
                                    onVerbChipsScroll(
                                        -available.y,
                                        listState.firstVisibleItemIndex == 0 &&
                                            listState.firstVisibleItemScrollOffset == 0
                                    )
                                }
                                return Offset.Zero
                            }
                        }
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
                    azGroups = azGroups,
                    isLandscapeAc = isLandscapeAc,
                    actions = rowActions,
                    entranceBase = dockSectionSize + unreadSectionSize
                )
                AppCenterFoldSection(
                    foldMembers = foldMembers,
                    foldVisible = foldVisible,
                    foldExpandedState = foldExpandedState,
                    onFoldExpandedChange = { foldExpandedState = it },
                    onFoldLastDeclinedNChange = { foldLastDeclinedN = it },
                    inactiveTargets = inactiveTargets,
                    actions = rowActions
                )
                AppCenterHiddenSection(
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
            AppCenterRailSection(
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
                onRailFocusChange = { railFocusItem = it }
            )
        }
    }



    } // Column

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
            verbPresent = if (searching) emptyList() else presentVerbs,
            selectedVerb = selectedVerb,
            onSelectVerb = {
                selectedVerb = it
                if (it != null) aiSelected = false
            },
            aiPresent = !searching && aiApps.isNotEmpty(),
            aiSelected = aiSelected,
            onSelectAi = {
                aiSelected = !aiSelected
                if (aiSelected) selectedVerb = null
            },
            verbChipsVisible = verbChipsVisible,
            onClearFilterAndQuery = {
                selectedVerb = null
                aiSelected = false
                onQueryFieldChange(TextFieldValue(""))
                intentSearchOpen = false
                focusManager.clearFocus()
                keyboardController?.hide()
            },
            onCancelSearch = {
                // 「取消」一步回初始（Bob 2026-12-27）：不经结果页，
                // 查询与筛选一并清空。
                selectedVerb = null
                aiSelected = false
                onQueryFieldChange(TextFieldValue(""))
                intentSearchOpen = false
                intentFocused = false
                focusManager.clearFocus()
                keyboardController?.hide()
            },
            collapsed = intentBarCollapsedEffective,
            snapCollapse = false,
            reduceMotion = reduceMotion,
            isLandscape = isLandscapeAc,
            onExpandSearch = { intentSearchOpen = true },
            queryField = queryField,
            onQueryFieldChange = ::onQueryFieldChange,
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
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .imePadding()
                // 输入态 B：展开顶栏底边贴 IME 上沿零间隙，不加导航栏
                // 与底距（ime inset 已含导航区）；键盘收起时顶栏（有字
                // 保留）与收起图标都让开手势条，图标另留 12dp 底距。
                .then(
                    if (imeVisible) Modifier
                    else Modifier.navigationBarsPadding()
                        .padding(
                            bottom = if (intentBarCollapsedEffective) 12.dp
                            else 0.dp
                        )
                )
    )
    // v0.40.0：长按 bottom sheet 已删除，改用每行自带的真弹窗菜单（AppPopupMenu）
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

/**
 * 443·应用市场指引行（Bob 2026-11-07 下午：大模型认出意图、但本机没装
 * 对应应用时，指引用户去应用市场自己安装）。
 * 样式跟 FeedbackRetryRow 同一套（Footnote、Title 75%、Medium、金色 16dp
 * 箭头、48dp 最小触控高），竖屏/横屏共用；文案只用用户听得懂的话，
 * 不用“能力/提供方/映射”这类内部词。搜索词过长时一行省略。
 */
@Composable
internal fun MarketGuideRow(
    term: String,
    onClick: () -> Unit
) {
    CenteredActionRow(text = "去应用市场搜「$term」", ellipsis = true, onClick = onClick)
}

/** 三处居中动作行共用版式：Footnote、Title 75%、Medium、金色 16dp 箭头、48dp 最小触控高。 */
@Composable
private fun CenteredActionRow(
    text: String,
    enabled: Boolean = true,
    showArrow: Boolean = true,
    ellipsis: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = text,
            fontSize = AILauncherType.Footnote.fontSize,
            color = AILauncherColors.current.Title.copy(alpha = 0.75f),
            fontWeight = FontWeight.Medium,
            maxLines = if (ellipsis) 1 else Int.MAX_VALUE,
            overflow = if (ellipsis) TextOverflow.Ellipsis else TextOverflow.Clip,
            modifier = if (ellipsis) Modifier.weight(1f, fill = false) else Modifier
        )
        if (showArrow) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = AILauncherColors.current.Accent,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * 反馈闭环·重试提示行（Bob 2026-11-06：空态“有应用能打开，重试”）。
 * 样式（Footnote、Title 75%、Medium、金色 16dp 箭头、48dp 最小触控高），
 * 竖屏/横屏共用。空态文案是居中的，这里也居中（这里是空态动作）。
 * 加载中显示“正在确认…”，不可点。
 */
@Composable
internal fun FeedbackRetryRow(
    loading: Boolean,
    onClick: () -> Unit
) {
    CenteredActionRow(
        text = if (loading) "正在确认…" else "再确认一次",
        enabled = !loading,
        showArrow = !loading,
        onClick = onClick
    )
}

/**
 * 文案审计第 2 批：目录加载失败时的重试行——与 FeedbackRetryRow 同款
 * （Footnote、Title 75%、Medium、金色 16dp 箭头、48dp 最小触控高、居中），
 * 只在“应用列表还没加载好”态出现；点按重调 AppCatalog.ensure（快照
 * 为空时 catalogNeedsBuild 恒为真，会重新发起一次构建；在途构建由
 * pendingKey 挡下，点按是无害空操作）。
 */
@Composable
internal fun CatalogRetryRow(
    onClick: () -> Unit
) {
    CenteredActionRow(text = "重试", onClick = onClick)
}

/**
 * 下拉累计（纯函数）：只累计列表吃不下的下滑余量（overscroll），
 * 上滑余量按量抵扣不直接清零（手指抖动不该把已拉的量全抹掉）。
 * 返回累计值 to 是否越过阈值触发。
 */
internal fun pullDownAccumAfterOverscroll(
    accumPx: Float,
    overscrollYPx: Float,
    threshPx: Float,
): Pair<Float, Boolean> {
    val next = (accumPx + overscrollYPx).coerceAtLeast(0f)
    return if (next > threshPx) 0f to true else next to false
}

/**
 * 列表到顶继续下滑 → D2 的嵌套滚动连接。
 *
 * Bob 2026-12-27 真机：往下最多只能到星标首行、轨里只剩一个
 * 星图标，再拉不动。旧实现只在 onPreScroll 里认「精确到顶」
 * （index 0 且 offset 0）才累计——列表停在星标组头已滚过、
 * 首行贴顶的状态时，下滑余量没人接，拉多少都不动。
 * 改走 overscroll 余量：列表能吃的先吃（组头照常露出来），
 * 吃不下的余量在 onPostScroll 累计，越 90dp 回 D2；不依赖
 * 精确到顶判定，停在哪一格都能继续拉出去。
 */
@Composable
internal fun rememberPullDownConnection(
    scrollStateKey: Any,
    onPullDown: () -> Unit
): NestedScrollConnection {
    val density = LocalDensity.current
    val onPullDownState = rememberUpdatedState(onPullDown)
    val threshPx = with(density) { 90.dp.toPx() }
    return remember(scrollStateKey) {
        var accum = 0f
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                // available.y>0 是列表到顶后吃不下的下滑余量；
                // <0 是到底后的上滑余量，按量抵扣累计。
                if (available.y == 0f) return Offset.Zero
                val (next, fired) = pullDownAccumAfterOverscroll(
                    accum, available.y, threshPx
                )
                accum = next
                if (fired) onPullDownState.value()
                return Offset(0f, available.y)
            }

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity
            ): Velocity {
                accum = 0f
                return Velocity.Zero
            }
        }
    }
}

/** 686 崩溃修复：吸顶轨段表构建抽出 AppCenterContent 降寄存器，口径不变。 */
private fun buildAppCenterStickySections(
    dockApps: List<AppInfo>,
    unreadApps: List<AppInfo>,
    unreadVisible: Boolean,
    unreadFirstIndex: Int,
    unreadExpanded: Boolean,
    azGroups: List<Pair<Char, List<AppInfo>>>,
    letterAnchors: Map<Char, Int>,
    foldVisible: Boolean,
    foldExpandedState: Boolean,
    foldMembers: List<AppInfo>,
    foldHeaderIndex: Int,
    hiddenApps: List<AppInfo>,
    hiddenUnlocked: Boolean,
    inactiveTargets: List<AppInfo>,
    hiddenHeaderIndex: Int,
): List<AppCenterStickySection> {
    return buildList {
        if (dockApps.isNotEmpty()) add(
            AppCenterStickySection(
                badge = AppCenterStickyBadge.Dock,
                headerIndex = 0,
                appStartIndex = 1,
                apps = dockApps,
            )
        )
        if (unreadVisible) add(
            AppCenterStickySection(
                badge = AppCenterStickyBadge.Unread,
                headerIndex = unreadFirstIndex,
                appStartIndex = unreadFirstIndex,
                apps = unreadApps.take(
                    unreadVisibleCount(unreadApps.size, unreadExpanded)
                ),
            )
        )
        azGroups.forEach { (letter, apps) ->
            val anchor = letterAnchors[letter] ?: return@forEach
            add(
                AppCenterStickySection(
                    badge = AppCenterStickyBadge.Letter,
                    letter = letter,
                    headerIndex = anchor,
                    appStartIndex = anchor + 1,
                    apps = apps,
                )
            )
        }
        if (foldVisible) add(
            AppCenterStickySection(
                badge = AppCenterStickyBadge.Fold,
                headerIndex = foldHeaderIndex,
                appStartIndex = foldHeaderIndex + 1,
                apps = if (foldExpandedState) foldMembers else emptyList(),
            )
        )
        if (hiddenApps.isNotEmpty() || inactiveTargets.isNotEmpty()) add(
            AppCenterStickySection(
                badge = AppCenterStickyBadge.Hidden,
                headerIndex = hiddenHeaderIndex,
                appStartIndex = hiddenHeaderIndex + 1,
                apps = if (hiddenUnlocked) hiddenApps else emptyList(),
            )
        )
    }
}

/**
 * 686 崩溃修复：AppCenterContent 单函数过大，ART 校验器寄存器溢出
 * （VerifyError copy-cat1 v257 Undefined，真机打开应用中心即崩）。
 * 启动/未读打开/反馈闭环/隐藏解锁这组本地函数抽成独立类，寄存器
 * 压力移出组合函数；状态仍由 AppCenterContent 持有，经 getter/setter
 * lambda 读写，行为与抽出前逐字一致。每次重组新建实例（lambda 捕获
 * 最新值防陈旧），lastLaunch 去重标记由调用方状态持有传入。
 */
private class AppCenterLauncher(
    private val context: android.content.Context,
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val focusManager: androidx.compose.ui.focus.FocusManager,
    private val keyboardController: androidx.compose.ui.platform.SoftwareKeyboardController?,
    private val queryText: () -> String,
    private val filterQuery: () -> String,
    private val searchIndex: () -> List<AppSearchIndex.Entry>,
    private val latestActiveByPackage: () -> Map<String, com.bobot.ailauncher.data.SimpleNotification>,
    private val onClearUnreadNotifications: (String) -> Unit,
    private val onLaunchRecorded: () -> Unit,
    private val retryLoading: () -> Boolean,
    private val setRetryLoading: (Boolean) -> Unit,
    private val setChooserApps: (List<AppInfo>) -> Unit,
    private val setShowChooser: (Boolean) -> Unit,
    private val setLlmRetryResults: (List<AppInfo>?) -> Unit,
    private val marketGuideTerm: () -> String?,
    private val setMarketGuideTerm: (String?) -> Unit,
    private val lastLlmCapabilityId: () -> String?,
    private val setLastLlmCapabilityId: (String?) -> Unit,
    private val setHiddenUnlocked: (Boolean) -> Unit,
    private var lastLaunch: Pair<String, Long>?,
    private val setLastLaunch: (Pair<String, Long>?) -> Unit,
) {
    // 应用中心升级：启动 in-flight 门——500ms 内重复点同一应用只启动一次
    // （结果行 combinedClickable 本身无防抖，系统层合并不可靠）
    // v0.25.2：松手滚动——等列表恢复全量重组完成后再滚，避免打在旧内容上
    // 反馈闭环：返回是否真的打开了（选择器点选后要凭它决定上报 outcome）。
    // 其余调用点仍当 Unit 用（Kotlin 允许 Boolean 函数赋给 () -> Unit 的
    // 形参，点按行为不变）。
    fun launchApp(app: AppInfo): Boolean {
        val now = System.currentTimeMillis()
        val last = lastLaunch
        if (last != null && last.first == app.packageName && now - last.second < 500L) return false
        lastLaunch = app.packageName to now
        setLastLaunch(lastLaunch)
        focusManager.clearFocus()
        keyboardController?.hide()
        AppUsageTracker.recordLaunch(context, app.packageName)
        onLaunchRecorded()
        // 432（Bob 2026-11-05：点搜索结果要把目的地带进地图）：整句含能力
        // 关键字＋目的地、且被点应用是该能力的提供方时，走该家深链（深链→
        // 定向 geo→打开应用）；建不出（没目的地/没模板/缺参）时返回 false，
        // 退回下面直接打开，绝不打开残缺链接。横屏经 onLaunch 共用同一入口。
        val query = queryText().trim()
        val opened = if (query.isNotEmpty() &&
            CapabilityRegistry.launchTappedApp(context, query, app.packageName)
        ) {
            true
        } else {
            try {
                val intent = context.packageManager
                    .getLaunchIntentForPackage(app.packageName)
                    ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                if (intent != null) {
                    context.startActivity(intent)
                    true
                } else false
            } catch (_: Exception) {
                IslandToasts.show("「${app.label}」现在打不开，稍后再试试吧")
                false
            }
        }
        // 智能滚动关键字：能力动作成功打开应用才记（点按深链/定向 geo/
        // 直接打开任一成功都算；失败、或点的不是该能力提供方时不记）。
        ActionUsageTracker.recordTapAction(context, query, app.packageName, opened)
        // 角标粘性数（Bob 2026-11-08）：在我们桌面里点图标启动应用 = 去读消息了，
        // 成功打开才清掉该包粘性数；打开失败不清（用户没读到）。
        // 探针数同款清掉（Bob 2026-11-09 12:20 ①：启动=去读消息了，广播自报
        // 的未读数已过期；不清的话取消通知后角标四路里探针那路还算着）。
        if (opened) {
            BadgeStickyStore.clearForPackage(context, app.packageName)
            BadgeProbe.clearForPackage(context, app.packageName)
        }
        return opened
    }

    // 未读行点按的“打开”（Bob 2026-11-08 23:49：点未读行只打开应用主界面，
    // 没有精准落到那条通知消息的目标地址）：优先发该应用最新一条在用通知
    // 自己的 contentIntent（通知自带的 PendingIntent，点通知栏通知时系统
    // 就是发它、直接进对应会话/消息——微信进“和和美美”会话、飞书进 Liz Li
    // 那条消息）；没有 contentIntent、或发送失败（通知已被撤、
    // PendingIntent 已取消）时，退回 launchApp 正常打开应用。
    // 核实（见收据）：contentIntent 不用补存——SimpleNotification 早有
    // contentIntent 字段（v0.60.0），监听服务从真实通知里带过来
    // （LauncherNotificationService.kt:360），latestActiveByPackage 里
    // 的就是行名用的同一条最新通知；发送写法照抄智能卡片线已验证的
    // SmartCardActions.performAction（OpenNotification 分支：send() +
    // try/catch 返回 Boolean）。
    // 发送本身不会自动取消通知（系统点通知栏时是系统顺手取消），取消仍由
    // 调用方（未读行点按的另一半）显式走 onClear，与这里无关、不要省。
    // 短信行：短信没有通知跳转目标（不在 latestActiveByPackage 里），
    // contentIntent 为 null，直接走 launchApp 只打开应用。
    fun openUnreadApp(app: AppInfo): Boolean {
        val now = System.currentTimeMillis()
        val last = lastLaunch
        if (last != null && last.first == app.packageName && now - last.second < 500L) return false
        val tapUptimeMillis = SystemClock.uptimeMillis()
        val contentIntent =
            latestActiveByPackage()[app.packageName]?.contentIntent
        var sendError: String? = null
        if (contentIntent != null) {
            val sent = try {
                contentIntent.send()
                true
            } catch (e: Exception) {
                sendError = e.javaClass.simpleName
                false
            }
            if (sent) {
                // 成功打开后的记账与 launchApp 成功分支同款（去重标记、收焦点
                // 藏键盘、记一次启动、粘性数清掉——不清粘性数的话，取消通知后
                // 角标五路里粘性数那路还算着，行离不开未读组）。
                // 智能滚动关键字不记：未读组里 query 为空，本来也记不到动作。
                lastLaunch = app.packageName to now
        setLastLaunch(lastLaunch)
                focusManager.clearFocus()
                keyboardController?.hide()
                AppUsageTracker.recordLaunch(context, app.packageName)
                onLaunchRecorded()
                BadgeStickyStore.clearForPackage(context, app.packageName)
                BadgeProbe.clearForPackage(context, app.packageName)
                // 前台核验回退（Bob 2026-11-11 09:53：Google 健康行点了没
                // 打开——contentIntent.send() 不抛错也可能静默无动作；
                // 2 秒内没见到目标到过前台就回退 launchApp 直接打开。
                // 没权限时无法核验、不排回退；行靠取消那半的 UNKNOWN
                // 不取消留着，用户可从字母组/Dock 打开。双框风险见收据。
                val fallbackPath = if (hasUsageStatsPermission(context)) {
                    ForegroundConfirm.scheduleFallbackIfNotForeground(
                        context.applicationContext,
                        app.packageName,
                        tapWallMillis = now
                    ) {
                        launchApp(app)
                    }
                    "foreground"
                } else {
                    // 门闩回退（Bob 2026-11-11 10:52 同类第二例：微信
                    // 「和和美美」行点了没打开、行也没了；Bob 10:33 定了
                    // 先不申请权限，上面那件回退在他手机上休眠）：没权限
                    // 时不查 UsageStats，改看我们自己有没有切到后台——
                    // 跳成功了我们的 Activity 一定 onPause，静默丢了就
                    // 还停在前台。点按后约 0.8 秒检查一次，窗内一次都没切
                    // 后台就回退 launchApp 直接打开（只打开应用主界面，
                    // 落不到那条通知的目标会话，那是 contentIntent 才有
                    // 的精准落点）。一次点按只走一条回退路：有权限走上面
                    // 那条，没权限走这条，不会双排。
                    // 取消那半不动：回退只管打开，不管取消（没权限时取消
                    // 本来就不执行；回退打开后行还留在未读组，用户可左滑
                    // 清，应用自己撤通知后推数也会把行带走）。
                    AppBackgroundLatch.scheduleFallbackIfNotBackgrounded(
                        app.packageName,
                        tapUptimeMillis,
                        tapWallMillis = now,
                        appContext = context.applicationContext
                    ) {
                        launchApp(app)
                    }
                    "latch"
                }
                UnreadJumpLog.recordTap(
                    context.applicationContext,
                    tapWallMillis = now,
                    pkg = app.packageName,
                    hasContentIntent = true,
                    path = "content_intent",
                    sendResult = "ok",
                    launchOk = null,
                    fallbackPath = fallbackPath,
                )
                return true
            }
        }
        // contentIntent 为空或 send() 抛错：退回 launchApp 直接打开，
        // 把结果也记下来（sendResult = no_intent / error:<异常类名>）。
        val opened = launchApp(app)
        UnreadJumpLog.recordTap(
            context.applicationContext,
            tapWallMillis = now,
            pkg = app.packageName,
            hasContentIntent = contentIntent != null,
            path = "launch_app",
            sendResult = if (contentIntent != null) "error:$sendError" else "no_intent",
            launchOk = opened,
            fallbackPath = "none",
        )
        return opened
    }

    // 未读行点按的“取消”那一半（Bob 2026-11-09 12:20 ②：点未读行有时只清
    // 消息、不打开应用——contentIntent.send() / startActivity 返回成功不等于
    // 应用真的到了前台，中兴跳转确认框里点取消时应用根本没打开、通知却已经
    // 取消了）：先打开、确认应用真的到了前台再取消。ForegroundConfirm 在主
    // 线程 Handler 上轮询（200ms 一次、最多 1 秒），窗内任一时刻见到目标
    // 应用到过前台就取消（打开后 1 秒内又切走也算，打开过就是读到了）；1 秒
    // 内没见到就不取消，通知留着、行留在未读组（用户可左滑清）；没拿到用量
    // 统计权限（UNKNOWN）时也不取消——无法判定就别动通知（2026-11-11 改，
    // Google 健康行点了没打开、消息却消失的教训）。
    // 注意：不能绑组合作用域——用户点行打开应用后应用中心浮层就没了，作用域
    // 取消会把延迟取消一起杀掉；ForegroundConfirm 用 applicationContext +
    // 主线程 Handler，活过应用中心 dispose。
    fun scheduleUnreadCancelAfterOpen(app: AppInfo) {
        // 取消那半也被寄上日志：expectCancel 登记“等取消结果”，返回这次
        // 点按的墙钟，传给调度器做 outcome 的配对键；判定逻辑本身不动。
        val tapWallMillis = UnreadJumpLog.expectCancel(
            context.applicationContext,
            app.packageName,
        )
        ForegroundConfirm.scheduleCancelIfForeground(
            context.applicationContext,
            app.packageName,
            tapWallMillis = tapWallMillis
        ) {
            onClearUnreadNotifications(app.packageName)
        }
    }

    // ---------- 反馈闭环（Bob 2026-11-06） ----------

    // 选应用：先收键盘、清焦点，sheet 才看得全；已装应用按与查询的相关程度排。
    // 注意顺序：openChooser 定义在 onRetryClick 之前——Kotlin 本地函数不提升，
    // onRetryClick 里调 openChooser，定义在后会报 Unresolved reference。
    fun openChooser() {
        val q = filterQuery().trim()
        if (q.isEmpty()) return
        focusManager.clearFocus()
        keyboardController?.hide()
        setChooserApps(AppSearchIndex.rankChooserApps(context, q, searchIndex()) { pkg ->
            AppUsageTracker.usageScoreForSearch(context, pkg)
        })
        setShowChooser(true)
    }

    // “有应用能打开，重试”：点一下，大模型再确认一次。直接调
    // LlmRouter.route，同端点、同 Key、同能力白名单；重试留在应用中心
    // 出结果，不离开应用中心。三支分流（MarketGuide.decideLlmRetry）：
    // 认出意图且有已装提供方→列成结果；认出意图但一个都没装→应用市场
    // 指引（443，不进选择器）；仍认不出（"none"/报错/没配 Key）→进选应用。
    fun onRetryClick() {
        if (retryLoading()) return
        val q = filterQuery().trim()
        if (q.isEmpty()) return
        setRetryLoading(true)
        scope.launch {
            // 没配 Key 时大模型跑不了，直接进选应用（用户仍可手动选）。
            if (!LlmConfig.hasKey(context)) {
                setRetryLoading(false)
                openChooser()
                return@launch
            }
            CapabilityRegistry.load(context)
            val result = LlmRouter.route(
                LlmConfig.getBaseUrl(context),
                LlmConfig.getApiKey(context),
                LlmConfig.getModel(context),
                q,
                CapabilityRegistry.validIds(),
                // 意图整合：提示词能力清单由能力表生成，与白名单同源
                IntentRegistry.llmCapabilityList(
                    CapabilityRegistry.groups().flatMap { it.capabilities }
                )
            )
            when (result) {
                is LlmCallResult.Ok -> {
                    val capId = result.route.capabilityId
                    setLastLlmCapabilityId(capId.takeIf { it != "none" })
                    if (capId == "none") {
                        setRetryLoading(false)
                        openChooser()
                    } else {
                        val cap = CapabilityRegistry.find(capId)
                        val installedPkgs =
                            searchIndex().map { it.app.packageName }.toSet()
                        when (val outcome =
                            MarketGuide.decideLlmRetry(cap, installedPkgs, q)) {
                            is MarketGuide.LlmRetryOutcome.InstalledApps -> {
                                val apps = outcome.packageNames.mapNotNull { pkg ->
                                    searchIndex().firstOrNull { it.app.packageName == pkg }?.app
                                }
                                // 按使用频次排（同搜索排序口径：频次高的在前），
                                // 声明序作稳定底。只列结果、不自动打开——
                                // 用户再点一行，仍走 launchApp（深链照常带）。
                                setLlmRetryResults(apps.sortedByDescending {
                                    AppUsageTracker.usageScoreForSearch(context, it.packageName)
                                })
                                setMarketGuideTerm(null)
                                setRetryLoading(false)
                            }
                            is MarketGuide.LlmRetryOutcome.MarketGuide -> {
                                setLlmRetryResults(null)
                                setMarketGuideTerm(outcome.searchTerm)
                                setRetryLoading(false)
                            }
                            MarketGuide.LlmRetryOutcome.ChooseApp -> {
                                setRetryLoading(false)
                                openChooser()
                            }
                        }
                    }
                }
                is LlmCallResult.Err -> {
                    setRetryLoading(false)
                    openChooser()
                }
            }
        }
    }

    // 443：点应用市场指引行——打开应用市场搜相关应用（先试本机商店的
    // market://，没有再回退 Play 网页）；两条都打不开时 toast 一句。
    fun onMarketGuideClick() {
        val term = marketGuideTerm() ?: return
        if (!MarketGuide.openMarketSearch(context, term)) {
            IslandToasts.show("应用市场打不开了，稍后再试试吧")
        }
    }

    // 用户在选择器里点了一个应用：先存本机映射（以后同句能认出来），
    // 再打开（launchApp 已有的深链/记频次逻辑照常走），最后 best-effort
    // 上报给深链服务——上报在 IO 线程、失败不报错、不影响映射与打开。
    fun onChooserPick(app: AppInfo) {
        val q = filterQuery().trim()
        setShowChooser(false)
        if (q.isEmpty()) return
        val capId = lastLlmCapabilityId()
        UserIntentMapping.save(context, q, app.packageName)
        // 校准统一回写：这句命中动词意图时，点名即归类——签与搜索
        // 展开下次都认（同一覆盖层）。
        IntentRegistry.verbsForQuery(
            q.trim().lowercase().replace(" ", "")
        ).singleOrNull()?.let { verb ->
            VerbCategories.setOverride(context, app.packageName, verb)
        }
        val opened = launchApp(app)
        scope.launch(Dispatchers.IO) {
            DeepLinkServiceReport.reportUserMapping(q, app.packageName, capId, opened)
        }
    }

    // 右滑隐藏（手势签名：右滑=少），HiddenApps.version +1 后列表自动重算
    fun hideApp(app: AppInfo) {
        HiddenApps.hide(context, app.packageName)
        UiPrefs.flashRail("eye")
        IslandToasts.show("「${app.label}」已经藏起来了")
    }
    // v0.41.18：从隐藏分组恢复显示
    fun unhideApp(app: AppInfo) {
        HiddenApps.unhide(context, app.packageName)
        IslandToasts.show("「${app.label}」又能看到了")
    }
    // v0.41.18：解锁隐藏分组——触发面部/指纹，通过后展开
    fun unlockHiddenApps() {
        val activity = context as? FragmentActivity
        if (activity == null) {
            IslandToasts.show("验证打不开，稍后再试试吧")
            return
        }
        if (!BiometricAuth.canAuthenticate(context)) {
            IslandToasts.show("还没录指纹或面容，去系统设置里录一个再来吧")
            return
        }
        BiometricAuth.authenticate(
            activity = activity,
            onSuccess = { setHiddenUnlocked(true) },
            onFail = {
                IslandToasts.show("没验证通过，再试一次吧")
            }
        )
    }
}
