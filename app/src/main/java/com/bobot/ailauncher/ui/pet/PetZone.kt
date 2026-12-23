package com.bobot.ailauncher.ui.pet
import com.bobot.ailauncher.ui.island.IslandToasts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.bobot.ailauncher.data.CalEvent
import com.bobot.ailauncher.data.CalendarRepository
import com.bobot.ailauncher.data.SmartCardRepository
import com.bobot.ailauncher.ui.glass.GlassPolicy
import com.bobot.ailauncher.ui.glass.LocalGlassBackdrop
import com.bobot.ailauncher.ui.apps.landscapeCardSlotWidthDp
import com.bobot.ailauncher.ui.apps.landscapeCoverLeftWidthDp
import com.bobot.ailauncher.ui.home.CoverHero
import com.bobot.ailauncher.ui.rememberNowMillis
import com.bobot.ailauncher.ui.theme.AILauncherColors
import com.bobot.ailauncher.ui.theme.PetMotion
import com.bobot.ailauncher.ui.theme.coverPaletteFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.bobot.ailauncher.data.WeatherRepository
import com.bobot.ailauncher.data.WeatherState
import java.util.Calendar
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 宠物区（封面模式）：杂志 hero（简报区）+ TODAY 数据管线。
 * 放在首页顶栏下方。
 *
 * 2026-11-11（Bob 亲口）：简报会行（BriefMeetingRow）拿掉——会议只走
 * 日历卡（会前 30 分钟/非会议日程 2 小时出现），不再在简报里提前预览。
 * coverNextEvent / TodaySection 数据管线不动（日历卡还靠它）。
 * v0.68.99（主页重构 R-1）：静态主页只剩简报 + Dock 两层——意图胶囊槽位
 * 撤除（改由 HomeScreen 在输入态下底部浮现），NextUp 紧凑条退役、会行以
 * BriefMeetingRow 形式长进简报。
 *
 * v0.68.96（F-01 退役）：非封面分支（宠物舞台 + 全量 TODAY 列表卡 + 编辑模式）
 * 整段删除——自 v0.68.44 杂志封面改版起唯一调用点写死封面模式，该分支无入口
 * 可达，Bob 2026-10-22 拍板定性退役。连带下线：舞台上的 ding/sort/carry 浮层、
 * 抚摸手势、长按刷新天气、十万火急舞台动效、编辑模式（含其 BackHandler 与
 * 版本更新指引文案）。天气/通知/会议提醒等共享状态与 effect 全部保留，行为不变。
 */
/**
 * 扇形淡化目标透明度（Bob 2026-11-14 10:43，单测锁死）：与 Dock 同口径
 * （MainScreen.kt v0.68.32）：扇形展开时淡出到 0.3，收起后恢复 1。
 * 信号是 blindActive（Selecting || Editing），不是 blindFanState——
 * Dismissing 不计入，Dock 在收起动画开始时即恢复，本处同款。
 */
internal fun fanDimTargetAlpha(blindActive: Boolean): Float =
    if (blindActive) 0.3f else 1f

/**
 * D3 瞬时藏显（2026-11-30，Bob）：应用中心打开时 hero 与智能卡片要藏起来——
 * 半透明抽屉下 hero 大时间与卡片会和应用列表叠在一起、屏幕上方很乱。
 * 583 的 180ms 淡入淡出和抽屉滑动不同步（打开先暗后亮、关上两层重影），
 * 真机报闪；改成瞬时：hide 时立刻 0，关闭时立刻回到扇形淡化值，
 * 只剩抽屉一个滑动，没有重叠。hide 优先于扇形：D3 打开时即使扇形也在
 * 唤起，hero 也必须全藏、不是 0.3。扇形淡化本身仍是 180ms tween，
 * 由 fanDimAlpha 负责，本函数只做瞬时判断、不做动画。
 */
internal fun heroCardsAlpha(hideHeroAndCards: Boolean, fanDimAlpha: Float): Float =
    if (hideHeroAndCards) 0f else fanDimAlpha

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PetZone(
    // 删宠物批起本文件只剩简报/天气/会议容器，不再有宠物身体与宠物说话。
    // 输入态标记：驱动简报紧凑（D-1）与横屏 hero 让位。
    inputActive: Boolean = false,
    // v0.68.99（R-1 修订）：输入态胶囊槽——恢复 .97 的 coverIntentSlot 位置
    // （hero 与会行之间，横屏收进左区）：静态时槽内容零高度、
    // 构图与无槽一致；输入态由 HomeScreen 填充 IntentEntry。早先的底部浮层
    // 方案在横屏会跨进 hero 区（矩阵 landphone 腿实测 overlap），流式槽位靠
    // 布局分区天然不重叠，且与 .97 几何基线同构。
    intentSlot: @Composable () -> Unit = {},
    // 智能卡片（447）：叠层槽位——会行下方、独立一段；无卡时零高度，
    // 构图与无槽一致；输入态与简报一起淡出（卡片是首页内容，不是输入内容）。
    cardStack: @Composable () -> Unit = {},
    // 扇形淡化（Bob 2026-11-14 10:43）：扇形唤起时桌面所有元素淡化，
    // 与 Dock 同信号（blindActive：Selecting || Editing，见 HomeScreen）、
    // 同目标透明度 0.3、同 180ms tween（MainScreen.kt v0.68.32 Dock 口径）。
    // 本区含杂志 hero 与智能卡片叠层，一起淡化；Dock 自有同款实现，不在本处。
    blindActive: Boolean = false,
    // D3 抽屉半透明（2026-11-29，Bob）：应用中心打开时 hero 与智能卡片
    // 藏起来（瞬时 0，不淡），只剩壁纸在半透明抽屉下面；D3 关闭时瞬时
    // 回到扇形淡化值。2026-11-30 改瞬时：583 的 180ms 淡和抽屉滑动
    // 不同步，真机报闪。MainScreen 按 dockState 传
    // （hideHeroAndCards = dockState == D3）。
    hideHeroAndCards: Boolean = false,
    // Stageshow 桌面优化 3.1（Bob 2026-11-21 定）：安静版 hero——叠层
    // 里有一览卡时 hero 不讲简报标题、不讲时段句，卡片当主角；由
    // HomeScreen 按叠层卡片列表算好传进来（isQuietHero）。2026-11-24
    // 轮播跳动根因修：不认轮播瞬时下标（见 CoverHero.kt isQuietHero）。
    quietHero: Boolean = false
) {
    // v0.30.0：天气微动作
    val weatherDesc by com.bobot.ailauncher.data.WeatherState.desc.collectAsState()
    // v0.46.0：天气自动触发——突变才播场景，不打扰
    var morningBriefedDate by remember { mutableStateOf("") }
    // v0.67.6：天气缓存 TTL（省电原则）——60 分钟内不重复发网络请求
    var lastWeatherFetchMs by remember { mutableLongStateOf(0L) }
    var weatherInitDone by remember { mutableStateOf(false) }
    // v0.67.6：onResume 观察器（省电原则：只在用户看到时刷新）
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    fun todayStr(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Calendar.getInstance().time)


    // 天气只更新简报文字状态（WeatherState），不再有突变播报/场景。
    fun onWeatherFetched(info: WeatherRepository.WeatherInfo?) {
        WeatherState.updateFull(info)
    }

    suspend fun fetchWeather() {
        val w = withContext(Dispatchers.IO) { WeatherRepository.fetchSync() }
        if (w != null) onWeatherFetched(w)
    }
    // v0.67.6：天气 onResume + 缓存 TTL（省电原则）
    // 回桌面/亮屏时检查：60 分钟内查过直接用缓存，不发网络请求；
    // 首次只更新状态不播场景，之后有突变才播
    LaunchedEffect(resumeTick) {
        val now = System.currentTimeMillis()
        if (!weatherInitDone || now - lastWeatherFetchMs >= 60 * 60 * 1000L) {
            lastWeatherFetchMs = now
            fetchWeather()
            weatherInitDone = true
        }
    }

    // 早晨简报：6-10 点首次进入播一次今日天气
    // v0.68.101：原挥手场景演示随讲述者七仔退役，只保留天气播报本身
    LaunchedEffect(Unit) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val today = todayStr()
        if (hour in 6..10 && morningBriefedDate != today) {
            morningBriefedDate = today
            val w = withContext(Dispatchers.IO) { WeatherRepository.fetchSync() }
            if (w != null) {
                lastWeatherFetchMs = System.currentTimeMillis() // v0.67.6：计入 TTL，避免重复请求
                weatherInitDone = true
                WeatherState.updateFull(w)
            }
        }
    }
    val context = LocalContext.current
    // 智能卡片（第十三批，Bob 2026-11-10 定：双重关全改掉）：简报会行不再查
    // 日历连接器开关——会行跟着权限走（数据加载在 TodaySection 里只认
    // READ_CALENDAR），与数据加载一致。旧口径（447）在这里留了一道开关门，
    // 导致简报内部本身不一致：计数认权限、会行认开关。
    // v0.67.6：删除 15 分钟日程轮询（省电原则）
    // 改为一次性任务：TodaySection 数据管线的会议提醒调度（开会前 30/15 分钟
    // 各一次）；日历数据变化时重算，边界刷新天然兜底（防任务被杀）
    // v0.68.44：封面模式状态（hero 标题/下个会议）
    var coverSummary by remember { mutableStateOf("难得清闲") }
    var coverNextEvent by remember { mutableStateOf<CalEvent?>(null) }
    // 意图改进一批：下一会议同步到共享 holder——首页意图入口的零打字建议面要读
    // （会议数据原本只活在本 Composable 的状态里，IntentEntry 够不着）；
    // PetZone 离场时清空，避免建议面读到陈旧会议。
    LaunchedEffect(coverNextEvent) {
        TodayEventsHolder.update(coverNextEvent)
        // 会议非空时记日历最后使用时间（设置连接器列表用，沿用旧口径）。
        if (coverNextEvent != null) {
            SmartCardRepository.recordCalendarUsed(context)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            TodayEventsHolder.update(null)
        }
    }
    // 批B ③：coverPaletteFor 是非组合纯函数，深浅由这里从 CompositionLocal 读后传入
    val coverIsDark = AILauncherColors.current.isDark
    // v0.68.95（F-05）：色板改为从分钟 ticker 按小时派生——此前无 key 的
    // remember{} 把首帧的小时与深浅模式冻结，跨时段/切换深色后色板不跟随。
    val coverNowMillis by rememberNowMillis()
    val coverHour = remember(coverNowMillis) {
        java.util.Calendar.getInstance().apply { timeInMillis = coverNowMillis }
            .get(java.util.Calendar.HOUR_OF_DAY)
    }
    val coverPalette = remember(coverHour, coverIsDark) {
        coverPaletteFor(coverHour, coverIsDark)
    }

    // 简报自适应字色（Bob 2026-10-25 21:17 拍板：自适应字色、去纱；
    // 2026-10-25 22:31 再令：罩纱彻底去掉，包括回退路径；
    // 2026-10-25 23:27 定 A＋B＋C：取样修根因＋字阴影兜底＋堵无带数据回退）：
    // 简报区不再靠罩纱保可读性，改靠字色自适应；回退态也不再画纱。
    // A 取样：只看字实际所在的左 40% 横向范围的顶部带（briefingLuminance，
    // 与 PetZone 本身高度对应的带数、连续加权），不用整幅宽带均值——
    // 23:14 白字案就是整幅宽均值被右上深红块拉暗而误判暗底。
    // 与时间段配色（CoverPalette）的关系：本处只覆盖传给 CoverHero 的 palette，
    // 简报区字色以壁纸亮度为准，其他区域的时间段配色不动；intentSlot 与 Dock
    // 不经过本处，一律不动。
    val glassState = LocalGlassBackdrop.current
    var briefingColumnHPx by remember { mutableIntStateOf(0) }
    val briefingBackdropHPx = glassState?.backdropHeightPx ?: 0
    val briefingZoneFraction =
        if (briefingBackdropHPx > 0 && briefingColumnHPx > 0)
            (briefingColumnHPx.toFloat() / briefingBackdropHPx).coerceIn(0f, 1f) else 0f
    val briefingZoneBands = remember(glassState?.briefingLuminance, briefingZoneFraction) {
        BriefingAdaptiveText.zoneBandsForZone(
            glassState?.briefingLuminance ?: emptyList(), briefingZoneFraction
        )
    }
    var briefingPrevDecision by remember { mutableStateOf<BriefingTextMode?>(null) }
    // C 的锚点：上一次已算出的字色档，只由 DARK/LIGHT 写入，回退态不覆盖。
    var briefingLastPalette by remember { mutableStateOf<BriefingTextMode?>(null) }
    val briefingDecision = remember(briefingZoneBands, briefingPrevDecision) {
        BriefingAdaptiveText.decide(briefingZoneBands, briefingPrevDecision)
    }
    LaunchedEffect(briefingDecision) {
        briefingPrevDecision = briefingDecision
        if (briefingDecision == BriefingTextMode.DARK_TEXT ||
            briefingDecision == BriefingTextMode.LIGHT_TEXT
        ) briefingLastPalette = briefingDecision
    }
    // 回退映射（decide() 仍返回 FALLBACK_SCRIM 信号，渲染层在此映射）：
    // - 带非空但无档严格达标（双峰带等）：沿用 351 做法，选加权均值下对比度更高的档；
    // - 无带数据（壁纸读不到／首帧未加载）：C——不再回退时间段调色板，
    //   改沿用上次档；首帧尚无数据、无历史时默认浅色档，理由：①首帧只是闪现，
    //   壁纸一旦读到就立即按实测重算；②字级阴影是深色影，浅色档误判在浅底上
    //   仍有阴影边缘可救，而深色档误判在暗底上无阴影可救，故盲选浅色更安全。
    // 迟滞（briefingPrevDecision）仍按 decide() 原值回写，不受映射影响。
    val briefingRenderMode = when {
        briefingDecision == BriefingTextMode.FALLBACK_SCRIM &&
            briefingZoneBands.isNotEmpty() -> {
            val totalWeight = briefingZoneBands.sumOf { it.weight }
            val zoneMean = if (totalWeight > 0.0) {
                briefingZoneBands.sumOf { it.mean * it.weight } / totalWeight
            } else 0.0
            val darkLum =
                GlassPolicy.relativeLuminance(BriefingAdaptiveText.DECISION_DARK_TITLE_ARGB.toInt())
            val lightLum =
                GlassPolicy.relativeLuminance(BriefingAdaptiveText.LIGHT_TITLE_ARGB.toInt())
            if (GlassPolicy.contrastRatio(darkLum, zoneMean) >=
                GlassPolicy.contrastRatio(lightLum, zoneMean)
            ) BriefingTextMode.DARK_TEXT else BriefingTextMode.LIGHT_TEXT
        }
        briefingDecision == BriefingTextMode.FALLBACK_SCRIM -> {
            // 无带数据（Android 14+ 常态，读壁纸像素必抛异常）：2026-12-22
            // Bob 拍板方案 A——改读系统 WallpaperColors 判深浅（hint 优先、
            // 主色亮度兜底，浅壁纸深墨字、深壁纸白字不变）；colors 也读
            // 不到时沿用上次档，再没有就跟随浅/深主题，不再盲选白字。
            val supportsDark = glassState?.wallpaperSupportsDarkText
            val primaryLum = glassState?.wallpaperPrimaryLuminance
            if (supportsDark != null || primaryLum != null) {
                BriefingAdaptiveText.decideFromWallpaperColors(
                    supportsDark == true, primaryLum
                )
            } else {
                briefingLastPalette
                    ?: if (coverIsDark) BriefingTextMode.LIGHT_TEXT
                    else BriefingTextMode.DARK_TEXT
            }
        }
        else -> briefingDecision
    }
    // FALLBACK_SCRIM 臂为防御性兜底：经上 mapping 后 briefingRenderMode 已无回退态。
    val briefingPalette = when (briefingRenderMode) {
        BriefingTextMode.DARK_TEXT -> coverPalette.copy(
            title = Color(BriefingAdaptiveText.DARK_TITLE_ARGB),
            body = Color(BriefingAdaptiveText.DARK_BODY_ARGB),
            divider = Color(BriefingAdaptiveText.DARK_DIVIDER_ARGB)
        )
        BriefingTextMode.LIGHT_TEXT -> coverPalette.copy(
            title = Color(BriefingAdaptiveText.LIGHT_TITLE_ARGB),
            body = Color(BriefingAdaptiveText.LIGHT_BODY_ARGB),
            divider = Color(BriefingAdaptiveText.LIGHT_DIVIDER_ARGB)
        )
        BriefingTextMode.FALLBACK_SCRIM -> coverPalette
    }
    // 刊头金：亮底上原金色对比不足，切深铜金保品牌感；暗底与无数据回退态沿用现行金。
    val briefingAccent = when (briefingRenderMode) {
        BriefingTextMode.DARK_TEXT -> Color(BriefingAdaptiveText.DARK_ACCENT_ARGB)
        BriefingTextMode.LIGHT_TEXT -> Color(BriefingAdaptiveText.LIGHT_ACCENT_ARGB)
        BriefingTextMode.FALLBACK_SCRIM -> AILauncherColors.current.Accent
    }
    // 状态栏/导航栏图标随判档（2026-12-23 配色打磨，Bob 真机反馈）：
    // 深字档（浅壁纸）用深色图标，白字档保持白色。现有代码无其他
    // WindowInsetsController 设置（themes.xml 只设透明色），不与主题
    // 打架；横竖屏同走本处。应用中心/设置等全屏页有自己的浅色底，
    // 图标色由本处判档决定——深壁纸时进设置页状态栏仍白图标压浅底
    // 是既有行为，本批不扩大范围。
    val briefingDarkText = briefingRenderMode == BriefingTextMode.DARK_TEXT
    val briefingView = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.SideEffect {
        val window = (briefingView.context as? android.app.Activity)?.window
        if (window != null) {
            val controller = androidx.core.view.WindowCompat.getInsetsController(window, briefingView)
            controller.isAppearanceLightStatusBars = briefingDarkText
            controller.isAppearanceLightNavigationBars = briefingDarkText
        }
    }

    // 扇形淡化（Bob 2026-11-14 10:43）：与 Dock 同款 animateFloatAsState，
    // tween(PetMotion.FadeHandoff)（180ms），扇形唤起 0.3、平时 1。
    // D3 瞬时藏显（2026-11-30，Bob）：容器 alpha = heroCardsAlpha(...)，
    // hide 时立刻 0、不经过动画，关闭时立刻回到扇形淡化值——583 的 180ms
    // 淡和抽屉滑动不同步，真机报闪；瞬时只剩抽屉一个滑动，没有重叠。
    // 只做视觉淡化，不拦点按——扇形打开期间手势归盲操层（Selecting）/
    // 扇形自身层（Editing），与 Dock 同口径：alpha 本身不禁触，扇形收起后恢复。
    val fanDimAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = fanDimTargetAlpha(blindActive),
        animationSpec = androidx.compose.animation.core.tween(PetMotion.FadeHandoff),
        label = "fanDimAlpha",
    )

    // v0.68.44（Bob）：封面模式——杂志 hero + 紧凑条；TodaySection 只跑数据不上 UI
    // v0.68.45：恢复快捷面板（Bob：快捷服务别删）；无会议时紧凑条隐藏（Bob：别和 hero 重复）
    // v0.68.47：装备环收进简报槽位（Bob：散落不优雅）
    // v0.68.74（Bob）：横屏时紧凑条收窄放左侧，避免和 Dock 重叠
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = Modifier.fillMaxWidth()
    ) {
        val isLandscapeCover = maxWidth > maxHeight
        // 横屏封面分区（Bob 2026-12-13 程序坞改右侧竖列）：右区恒为竖列区，
        // 预留按 D2 算死 176dp（136 面板 + 24 间隙 + 16 end 边距；本容器已
        // 吃 displayCutout 两侧 inset，cutout 不重复扣），D1/D2 切换左区
        // 宽度不跳，左区内容永不与竖列相交（矩阵横屏腿几何断言常驻回归）。
        // hero/意图槽内容封顶 600dp（容器 664），卡片槽封顶 528dp
        // （卡片本体 480 + 两侧各 24 边距，2026-12-15 窄矮卡）。
        // 竖屏全宽，构图不变。
        val coverLeftWidth = landscapeCoverLeftWidthDp(maxWidth.value).dp
        val cardSlotWidth = landscapeCardSlotWidthDp(maxWidth.value).dp
        // 简报罩纱简史（已退役，勿复活）：101 衬底 → 102 挂 Column
        // background → 343 出界绘制修框线 → 347 渐变重设计 → 350 自适应
        // 字色（平时不画、回退画纱）。2026-10-25 22:31 Bob 真机反馈：
        // 繁忙壁纸下回退纱仍可见，令罩纱彻底去掉（含回退路径）——
        // 本 Column 自此不再画任何衬底，字色可读性只靠自适应档
        // （含回退改选对比度更高档）。布局、字号、间距、手势一字不动。
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = heroCardsAlpha(hideHeroAndCards, fanDimAlpha) }
                .onGloballyPositioned { briefingColumnHPx = it.size.height }
        ) {
        // v0.68.101（D-1）：横屏输入态 hero 整体让位——横屏 IME 抬升后
        // 可用高度只剩约四成，左区只装胶囊堆栈；竖屏走各模板 inputCompact。
        // 输入态专注壳·A：专注态简报淡出——fade-only 150ms，不缩小、
        // 不移位；退场完成后零高度、不留占位。进态路径不许高度动画
        // （310 冻结教训）。卡片槽位不在本处，不受影响。
        // （本改动在 PetZone.kt：简报节点宿主；HomeScreen 侧无此节点可改。）
        if (!(isLandscapeCover && inputActive)) {
            // 竖屏区块切换（2026-10-27）：竖屏进出用 None——英雄区同帧
            // 整体显隐，不与 Dock 区／意图区半透明重叠；横屏沿用 fade。
            androidx.compose.animation.AnimatedVisibility(
                visible = !inputActive,
                enter = if (isLandscapeCover) androidx.compose.animation.fadeIn(
                    animationSpec = androidx.compose.animation.core.tween(
                        com.bobot.ailauncher.ui.theme.MotionTokens.Medium,
                        easing = com.bobot.ailauncher.ui.theme.MotionTokens.Easing
                    )
                ) else androidx.compose.animation.EnterTransition.None,
                exit = if (isLandscapeCover) androidx.compose.animation.fadeOut(
                    animationSpec = androidx.compose.animation.core.tween(
                        com.bobot.ailauncher.ui.theme.MotionTokens.Medium,
                        easing = com.bobot.ailauncher.ui.theme.MotionTokens.Easing
                    )
                ) else androidx.compose.animation.ExitTransition.None
            ) {
                // 横屏 hero 收进左区（竖列占右上，标题不钻到竖列下面）；
                // 竖屏全宽不变。AnimatedVisibility 本身全宽，内容盒限宽左对齐。
                Box(
                    modifier = if (isLandscapeCover) Modifier.width(coverLeftWidth)
                        else Modifier.fillMaxWidth()
                ) {
                    CoverHero(
                        summary = coverSummary,
                        weatherDesc = weatherDesc ?: "",
                        palette = briefingPalette,
                        accent = briefingAccent,
                        inputCompact = inputActive,
                        quiet = quietHero,
                        darkText = briefingRenderMode == BriefingTextMode.DARK_TEXT
                    )
                }
            }
        }
        // v0.68.99（R-1 修订）：输入态胶囊槽（.97 位置：hero 与会行之间；
        // 横屏只占左侧区，右端不滑入面板下——.97 原注）
        if (isLandscapeCover) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.width(coverLeftWidth)
            ) {
                intentSlot()
            }
        } else {
            intentSlot()
        }
        // 2026-11-11（Bob 亲口）：简报里的日历提醒（NextUp 会行）直接拿掉——
        // 会议只在会前 30 分钟（非会议日程 2 小时）以日历卡出现，不再在简报里
        // 提前预览。coverNextEvent / TodaySection 数据管线不动（日历卡还靠它），
        // BriefMeetingRow 已随 v1.4.0 清理删除（零调用者）。
        // 智能卡片（447）：叠层槽位——简报下方、独立一段，与简报一起在输入态
        // 淡出（竖屏区块切换用 None、横屏沿用 fade，与会行同款）；无卡时
        // SmartCardStackHost 零高度、不留占位。
        androidx.compose.animation.AnimatedVisibility(
            visible = !inputActive,
            enter = if (isLandscapeCover) androidx.compose.animation.fadeIn(
                animationSpec = androidx.compose.animation.core.tween(
                    com.bobot.ailauncher.ui.theme.MotionTokens.Medium,
                    easing = com.bobot.ailauncher.ui.theme.MotionTokens.Easing
                )
            ) else androidx.compose.animation.EnterTransition.None,
            exit = if (isLandscapeCover) androidx.compose.animation.fadeOut(
                animationSpec = androidx.compose.animation.core.tween(
                    com.bobot.ailauncher.ui.theme.MotionTokens.Medium,
                    easing = com.bobot.ailauncher.ui.theme.MotionTokens.Easing
                )
            ) else androidx.compose.animation.ExitTransition.None
        ) {
            if (isLandscapeCover) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.width(cardSlotWidth)
                ) {
                    cardStack()
                }
            } else {
                cardStack()
            }
        }
        // 输入态专注·集成：专注态下末尾留白与列尾气泡宿主均不挂载——
        // 留白会顶起卡片、破坏卡片与键盘的 0dp 贴合；气泡改挂意图卡片
        // 覆盖层（卡片宠物上方，见 IntentEntry），单挂载点契约不变。
        // 竖屏区块切换（2026-10-27）：竖屏 mode 回落即整块消失，无
        // 翻转点复现、无交叉淡化；横屏沿用场景换口径。
        if (!inputActive) {
            // 末尾留白 26dp（原罩纱尾巴间距保留，纱已删，布局不动）
            Spacer(modifier = Modifier.height(24.dp))
            // 列尾留白保留、布局不动。
        }
        }  // Column 结束
    }  // v0.68.74：BoxWithConstraints 结束
    // 数据源：只跑 effect、上报，不渲染（TodaySection 数据管线）
    TodaySection(
        onSummaryChange = { coverSummary = it },
        onNextEventChange = { coverNextEvent = it }
    )
}




// 批B ②：CalEvent 已随日历查询下沉 data 层（com.bobot.ailauncher.data.CalEvent）

/**
 * v0.58.0（需求4）：从日历事件的 location/description/title 提取在线会议链接。
 * 返回 null 表示没有识别到会议链接。
 * 实现在 data 层（CalendarMeeting.extractMeetingUrl，第十二批下沉）：
 * 日历智能卡片与简报会行共用同一条链路与同一份域名白名单。
 */
private fun extractMeetingUrl(event: CalEvent): String? =
    com.bobot.ailauncher.data.extractMeetingUrl(event)

// 入会防多发守卫在 data 层（CalendarMeeting.JoinGuard，第十六批下沉）：
// 会行路径与日历卡「加入会议」动作各用一个实例、同一窗口（2 秒）。
private val joinGuard = com.bobot.ailauncher.data.JoinGuard()

/**
 * 点按入会（封面紧凑条与意图入口建议面的会议行共用同一条路径，2026-10-21 抽出）：
 * 1) 事件里有可解析的在线会议链接 → 直开链接（会议 App/浏览器接管）；
 * 2) 无链接 → 打开日历 App / 事件详情（三级兜底，与非封面 TODAY 会议行同款）；
 * 3) 全失败 → 系统提示兜底，绝不无反应。
 * 打开链路在 data 层（CalendarMeeting.openCalendarEvent，第十二批下沉）：
 * 日历智能卡片的“加入会议/看日程”与这里同一条链。
 */
fun joinCalendarEvent(context: android.content.Context, e: CalEvent) {
    // D-5：窗口内重复触发直接吞掉（见 JoinGuard）
    val joinKey = "${e.eventId}|${extractMeetingUrl(e) ?: ""}"
    if (!joinGuard.shouldFire(joinKey, System.currentTimeMillis())) return
    val opened = com.bobot.ailauncher.data.openCalendarEvent(
        context, e.eventId, extractMeetingUrl(e)
    )
    if (!opened) {
        IslandToasts.show("日历应用找不到了，会议打不开")
    }
}

// 批B ②：hasCalendarPermission / loadTodayEvents 已下沉 data 层 CalendarRepository
