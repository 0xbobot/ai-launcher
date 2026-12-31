@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.bobot.ailauncher.ui.settings

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.draw.shadow
import com.bobot.ailauncher.ui.theme.statusBarsTopPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bobot.ailauncher.BuildConfig
import com.bobot.ailauncher.R
import com.bobot.ailauncher.data.NotificationRepository
import com.bobot.ailauncher.data.SmartCardRepository
import com.bobot.ailauncher.data.UserMemoryStore
import com.bobot.ailauncher.data.LlmConfig
import com.bobot.ailauncher.data.LlmKeyStore
import com.bobot.ailauncher.data.LlmConnectionTester
import com.bobot.ailauncher.data.OtaCheckResult
import com.bobot.ailauncher.data.OtaDownloader
import com.bobot.ailauncher.ui.components.downloadStatusText
import com.bobot.ailauncher.data.OtaInfo
import com.bobot.ailauncher.data.OtaUpdater
import com.bobot.ailauncher.data.UPDATE_INSTALL_LABEL
import com.bobot.ailauncher.data.UPDATE_RETRY_LABEL
import com.bobot.ailauncher.data.PrivacyDescriptor
import com.bobot.ailauncher.data.privacyDescriptors
import com.bobot.ailauncher.data.privacySummary
import com.bobot.ailauncher.ui.theme.AILauncherColors
import com.bobot.ailauncher.ui.theme.AILauncherType
import com.bobot.ailauncher.ui.theme.confirmHaptic
import com.bobot.ailauncher.ui.theme.pageTextureBackground
import com.bobot.ailauncher.ui.theme.tickHaptic
import com.bobot.ailauncher.ui.settings.OnGrantedTransition
import com.bobot.ailauncher.ui.settings.isCalendarGranted
import com.bobot.ailauncher.ui.settings.isDefaultLauncher
import com.bobot.ailauncher.ui.settings.isNotificationAccessGranted
import com.bobot.ailauncher.ui.settings.isSmsGranted
import com.bobot.ailauncher.ui.settings.openHomeSettings
import com.bobot.ailauncher.ui.settings.openNotificationSettings
import com.bobot.ailauncher.ui.settings.rememberCalendarPermissionOpener
import com.bobot.ailauncher.ui.settings.rememberPermissionState
import com.bobot.ailauncher.ui.settings.rememberSmsPermissionOpener
import com.bobot.ailauncher.util.rebindListener
import com.bobot.ailauncher.ui.home.clearIntentFocusOnOutsideTap
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import com.bobot.ailauncher.ui.island.IslandToasts

/**
 * 「让助手更聪明」卡收起行文案（纯函数，2026-11-14 Bob 定：与版本区同一口径，
 * 收起只留一行 + chevron）：已填 Key 写「大模型已经配好了」，没填写卡名；
 * 展开态标题恒为卡名。说明文字只在展开态出现，见下面卡片内。
 */
fun llmCardTitle(expanded: Boolean, apiKeyBlank: Boolean): String =
    if (!expanded && !apiKeyBlank) "大模型已经配好了" else "让助手更聪明"

/**
 * 版本卡上行（更新行）主文案（纯函数，2026-11-14 Bob 定：检查更新 +
 * 加入测试计划合成一张卡）：检查中 / 下载中 / 下完 / 失败 / 有新版 /
 * 平时六态，逐字锁死；合并后行内复用。
 */
fun versionUpdateTitle(
    checking: Boolean,
    downloading: Boolean,
    downloadDone: Boolean,
    downloadFailed: Boolean,
    updateVersionName: String?,
): String = when {
    checking -> "正在帮你检查…"
    downloading -> "正在下载 v${updateVersionName ?: ""}"
    downloadDone -> "已经下载好了"
    downloadFailed -> "这次没下载下来"
    updateVersionName != null -> "有新版本 v$updateVersionName，可以更新了"
    else -> "检查更新"
}

/**
 * 版本卡上行副文案（纯函数）：有新版更新说明 / 平时「当前版本 vX」。
 * 下完／失败／下载中返回 null——下完与失败态的动作已由行内按钮
 * （安装／重试）承担，不再用副文教用户点哪里；下载中副文是进度条
 * + downloadStatusText，不走这里。逐字锁死。
 */
fun versionUpdateHint(
    downloading: Boolean,
    downloadDone: Boolean,
    downloadFailed: Boolean,
    updateVersionName: String?,
    changelog: String?,
    currentVersionName: String,
): String? = when {
    downloading -> null
    downloadDone -> null
    downloadFailed -> null
    updateVersionName != null -> changelog
    else -> "当前版本 v$currentVersionName"
}

/**
 * 版本卡上行是否可点（纯函数）：检查中 / 下载中点按无反应，其余各态
 * 都有动作（检查 / 下载 / 安装 / 重试）。
 */
fun isVersionUpdateRowClickable(checking: Boolean, downloading: Boolean): Boolean =
    !checking && !downloading

/**
 * 版本卡下行（加入测试计划）副文案（纯函数，2026-11-14 Bob 定：
 * 不要一句写死——随开关状态变，告诉用户升级会升到什么版本）。
 * 两个轨道的最新版本号来源不同：测试轨道 = 测试通道 update-test.json
 * 的 versionName（复用更新行已有的检查结果，不为副文单独再发请求；
 * 双通道取高者后，检查结果也可能是更新的正式版，文案按 prerelease
 * 标记如实称呼）；正式轨道 = releases/latest.json 的 versionName
 * （设置页打开时读一次存 prefs，见 OtaUpdater.refreshFormalLatest）。
 * 比较用 versionCode，versionName 只做展示；情况逐字锁死（见
 * VersionCardTest）。任一轨道版本号未知 → 兜底通用句。
 */
fun betaPlanHint(
    betaOptIn: Boolean,
    latestTestVersion: OtaInfo?,
    latestFormalVersion: OtaInfo?,
    currentVersionCode: Int,
): String {
    if (betaOptIn) {
        val test = latestTestVersion ?: return "开着收测试版，关掉只收正式版"
        return if (test.versionCode > currentVersionCode) {
            // 双通道取高者：正式版比最新测试版还新时，升的是正式版
            if (test.prerelease) "开着，下次升级会升到测试版 v${test.versionName}"
            else "开着，下次升级会升到正式版 v${test.versionName}"
        } else {
            "开着，已经是最新测试版了"
        }
    }
    val formal = latestFormalVersion ?: return "开着收测试版，关掉只收正式版"
    return if (formal.versionCode > currentVersionCode) {
        "关着，下次升级只会升到正式版 v${formal.versionName}"
    } else {
        "关着，已经是最新正式版了"
    }
}

/**
 * 「分享给朋友」的分享文本（纯函数，2026-11-18 Bob 定放关于区）：
 * 分享的是下载页地址，不是 APK 直链——对方打开是下载页（有介绍、
 * 自己选版本下），不是直接下一个安装包。文案逐字锁死
 *（见 ShareFriendsTextTest）。
 */
const val SHARE_FRIENDS_DOWNLOAD_PAGE_URL = "https://bobot.is-a.dev/ai-launcher/"

fun shareFriendsText(): String =
    "我在用的 AI 桌面，下载页在这里：$SHARE_FRIENDS_DOWNLOAD_PAGE_URL"

/**
 * 设置页（2026-11-23 Bob 定 v3-B 两大组重组）：
 * - 两组：桌面（版本＋默认桌面）/ 智能（智能＋关于），各一张大卡；
 *   卡内小标签（版本、默认桌面、关于）保留，文案一字不动；
 * - 横屏两张卡并排等高，竖屏同一分组纵向堆叠、单列满宽；
 * - 未读打开记录与崩溃记录已删（Bob：中间产物），入口与查看屏一并删；
 *   关于只剩分享给朋友＋联系我；落款只留 bobot 词标。
 */
@Composable
fun SettingsScreen() {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // v0.68.98（F-08）：焦点礼仪与 .93 首页同一套语义——三个输入框只有 hideOnBlur
    // （失焦才收键盘）而页面没有点外部清焦，点空白处焦点不走、键盘收不掉。
    // 在根容器复用 clearIntentFocusOnOutsideTap 非消费观察者：任一输入框聚焦时，
    // 按下点落在「当前聚焦框」范围外才清焦 + 收键盘（框间互点不误伤，文本不动）。
    // focusedField/fieldBounds 由各输入框的 onFocusChanged/onGloballyPositioned 维护。
    var focusedField by remember { mutableStateOf(-1) }
    var fieldBounds by remember { mutableStateOf(mapOf<Int, Rect>()) }
    var rootPosInRoot by remember { mutableStateOf(Offset.Zero) }
    fun fieldFocusMods(index: Int): Modifier = Modifier
        .onFocusChanged {
            if (it.isFocused) focusedField = index
            else if (focusedField == index) focusedField = -1
        }
        .onGloballyPositioned { fieldBounds = fieldBounds + (index to it.boundsInRoot()) }
    val hideOnBlur = Modifier.onFocusChanged { if (!it.isFocused) keyboardController?.hide() }

    // 设置页底部上滑回主页已删除（Bob 2026-11-03：避免操作干扰，与应用中心同批）
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // 横竖屏同一分组：横屏两卡并排，竖屏纵向堆叠（HomeScreen 同款 maxWidth > maxHeight 判定）
        val isLandscape = maxWidth > maxHeight
        LazyColumn(
            // v0.61.1：和应用中心一样的半透明背景（GlassCardStrong，白 88%）
            // 430（Bob 2026-11-05 晚亲批“设置页面也参考这个”）：半透明底换成已批纹理背景
            // （与应用中心同一套，主题感知）。设置页是 NavHost 独立目的地、首页不在其后，
            // 88% 底透出的只是窗口底色，换不透明纹理不改变任何可见内容，只换背景层。
            // v0.68.45：contentPadding 归零，各 item 自带 padding——刊头和应用中心像素对齐
            modifier = Modifier.fillMaxSize()
                .pageTextureBackground()
                .statusBarsTopPadding()
                // 刘海避让（Bob 2026-10-25 全页检查）：横屏下挖孔移到两侧边，行内容
                // 左右 20dp 顶不到横屏 cutout 侧边 inset；两侧直接吃 displayCutout
                // inset——竖屏侧边 inset 为 0，竖屏布局零变化。
                .windowInsetsPadding(
                    WindowInsets.displayCutout.only(
                        WindowInsetsSides.Start + WindowInsetsSides.End
                    )
                )
                .onGloballyPositioned { rootPosInRoot = it.positionInRoot() }
                .clearIntentFocusOnOutsideTap(
                    focused = { focusedField >= 0 },
                    targetBoundsInHost = {
                        fieldBounds[focusedField]?.let { b ->
                            Rect(
                                b.left - rootPosInRoot.x, b.top - rootPosInRoot.y,
                                b.right - rootPosInRoot.x, b.bottom - rootPosInRoot.y
                            )
                        }
                    },
                    focusManager = focusManager,
                    keyboardController = keyboardController
                ),
            contentPadding = PaddingValues(0.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                // 杂志刊头——与应用中心完全一致（24.dp 左 / 8.dp 顶 / 32.sp 宋体）。
                // 返回箭头已删（Bob 2026-11-07）：系统返回键/手势仍经 NavController
                // 退回（设置页是 NavHost 独立目的地）；键盘由系统返回自行收起，
                // 不再需要离开前手动清焦。
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 16.dp, top = 8.dp)
                ) {
                    Text(
                        text = "设置",
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = AILauncherType.Display.fontSize,
                        letterSpacing = 2.sp,
                        color = AILauncherColors.current.Title
                    )
                }
            }

            // 四张卡：桌面 / 智能 / 隐私与权限 / 关于（2026-12-23 Bob 选
            // 方案 A 分组折叠）。竖屏纵向堆叠；横屏桌面与智能并排、
            // 隐私与关于并排（顶对齐，隐私展开只推自己卡内下方行）。
            item {
                if (isLandscape) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            DesktopGroupCard(modifier = Modifier.weight(1f).fillMaxHeight())
                            SmartGroupCard(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                hideOnBlur = hideOnBlur,
                                fieldFocusMods = { index -> fieldFocusMods(index) }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            PrivacyGroupCard(modifier = Modifier.weight(1f))
                            AboutGroupCard(modifier = Modifier.weight(1f))
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        DesktopGroupCard(modifier = Modifier.fillMaxWidth())
                        SmartGroupCard(
                            modifier = Modifier.fillMaxWidth(),
                            hideOnBlur = hideOnBlur,
                            fieldFocusMods = { index -> fieldFocusMods(index) }
                        )
                        PrivacyGroupCard(modifier = Modifier.fillMaxWidth())
                        AboutGroupCard(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // 落款：只留手写体 bobot 词标（Bob 2026-11-07 发来的图，
            // 同款矢量版 bobot-wordmark.svg 的透明底渲染，1372x632，#a13f04）。
            // 词标是图片资产（res/drawable/bobot_wordmark.png），不是排版文字；
            // 联系邮箱已挪进关于区“联系我”一行，这里不再放邮箱。
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(R.drawable.bobot_wordmark),
                        contentDescription = "bobot",
                        modifier = Modifier.width(140.dp).aspectRatio(1372f / 632f),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}

/**
 * 设置页分组大卡（2026-11-23 v3-B）：组标题（宋体 Bold 20sp）+ 组内内容。
 * 壳与现版卡片同一口径（20dp 圆角、主题 Card 色、8dp 阴影）。
 */
@Composable
private fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    title: String,
    trailing: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AILauncherColors.current.Card),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier.shadow(8.dp, RoundedCornerShape(20.dp), spotColor = AILauncherColors.current.Title.copy(alpha = 0.08f))
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = AILauncherType.Title.fontSize,
                    letterSpacing = 2.sp,
                    color = AILauncherColors.current.Title,
                    modifier = Modifier.weight(1f)
                )
                if (trailing != null) {
                    Text(
                        text = trailing,
                        fontSize = AILauncherType.Footnote.fontSize,
                        color = AILauncherColors.current.Hint
                    )
                }
            }
            content()
        }
    }
}

/** 桌面卡：检查更新 + 加入测试计划 + 多任务手势开关。默认桌面状态与入口在隐私与权限卡（#52）。 */
@Composable
private fun DesktopGroupCard(modifier: Modifier = Modifier) {
    SettingsGroupCard(modifier = modifier, title = SETTINGS_GROUP_TITLES[0]) {
        VersionSectionBody()
        SettingsDivider()
        RecentsFloatRow()
    }
}

/**
 * 多任务手势授权引导的下一步（纯逻辑，单测锁死）：先悬浮窗、再使用情况访问，
 * 两项齐了返回 null（可以启动）。顺序与开关行下展开的两行一致。
 */
internal fun recentsFloatNextStep(overlayGranted: Boolean, usageGranted: Boolean): Int? =
    when {
        !overlayGranted -> 1
        !usageGranted -> 2
        else -> null
    }

/** 开关算不算开：用户打开过且两项授权全齐才算开，缺一项开关保持关。 */
internal fun recentsFloatSwitchOn(
    enabled: Boolean,
    overlayGranted: Boolean,
    usageGranted: Boolean
): Boolean = enabled && overlayGranted && usageGranted

/**
 * 多任务手势行（Bob 2026-12-31 v3）：开关默认关，要两项授权——
 * 悬浮窗（显示在其他应用上层）+ 使用情况访问（记应用切换顺序）。
 * 平时屏幕上什么都没有，底部中间上滑才拉起三应用面板，不挡应用操作。
 * 打开开关后行下展开两项状态（已打开打勾、没开的点「去打开」），并自动
 * 依次引导：跳第一项系统设置，回来已开就自动跳第二项，两项齐了立刻启动，
 * 全程不用再点第二次。从系统设置回来没开成（返回键退出）就停在展开态，
 * 开关保持关、哪项没开一目了然，点那行或再点开关继续。
 */
@Composable
private fun RecentsFloatRow() {
    val context = LocalContext.current
    val view = LocalView.current
    var enabled by remember {
        mutableStateOf(com.bobot.ailauncher.data.UiPrefs.isRecentsFloatEnabled(context))
    }
    val overlayGranted = rememberPermissionState { isOverlayGranted(context) }
    val usageGranted = rememberPermissionState { isUsageAccessGranted(context) }
    // 正在等哪一步从系统设置回来（1 悬浮窗 / 2 使用情况访问，null 没在引导中）
    var awaitingStep by remember { mutableStateOf<Int?>(null) }

    fun guideTo(step: Int) {
        awaitingStep = step
        if (step == 1) openOverlaySettings(context) else openUsageAccessSettings(context)
    }

    // 从系统设置回来：等的那步开成了就自动进下一步/启动（下面 LaunchedEffect），
    // 没开成就结束这次引导，停在展开态等用户点行继续，不反复自动跳。
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    val awaitingStepState = androidx.compose.runtime.rememberUpdatedState(awaitingStep)
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val step = awaitingStepState.value
                if (step != null) {
                    val granted = if (step == 1) isOverlayGranted(context)
                    else isUsageAccessGranted(context)
                    if (!granted) awaitingStep = null
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(enabled, overlayGranted.value, usageGranted.value, awaitingStep) {
        if (!enabled) return@LaunchedEffect
        when (val next = recentsFloatNextStep(overlayGranted.value, usageGranted.value)) {
            null -> {
                awaitingStep = null
                com.bobot.ailauncher.service.RecentsFloatService.startIfEnabled(context)
            }
            // 等的那步刚开成、还差下一步：自动接着引导，不用用户再点
            else -> if (awaitingStep != null && awaitingStep != next) guideTo(next)
        }
    }

    val switchOn = recentsFloatSwitchOn(enabled, overlayGranted.value, usageGranted.value)
    val hint = when {
        switchOn -> "从屏幕底部中间上滑，左右选应用松手切换；正上快甩回桌面"
        enabled -> "两项都打开后手势才会生效"
        else -> "平时不占地方，底部中间上滑在三个应用间切换"
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "多任务手势",
                    fontSize = AILauncherType.BodyLarge.fontSize,
                    fontWeight = FontWeight.Medium,
                    color = AILauncherColors.current.Title
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = hint,
                    fontSize = AILauncherType.Footnote.fontSize,
                    color = AILauncherColors.current.Hint,
                    lineHeight = 18.sp
                )
            }
            Switch(
                checked = switchOn,
                onCheckedChange = { on ->
                    view.tickHaptic()
                    if (!on && switchOn) {
                        enabled = false
                        awaitingStep = null
                        com.bobot.ailauncher.data.UiPrefs
                            .setRecentsFloatEnabled(context, false)
                        com.bobot.ailauncher.service.RecentsFloatService.stop(context)
                    } else {
                        // 打开（或没开成时再点）：记下意图，自动依次引导缺的授权
                        enabled = true
                        com.bobot.ailauncher.data.UiPrefs
                            .setRecentsFloatEnabled(context, true)
                        val next = recentsFloatNextStep(
                            overlayGranted.value, usageGranted.value
                        )
                        if (next == null) {
                            com.bobot.ailauncher.service.RecentsFloatService
                                .startIfEnabled(context)
                        } else {
                            guideTo(next)
                        }
                    }
                }
            )
        }
        AnimatedVisibility(
            visible = enabled,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                RecentsFloatPermissionRow(
                    step = 1,
                    label = "显示在其他应用上层",
                    granted = overlayGranted.value,
                    onOpen = {
                        view.tickHaptic()
                        guideTo(1)
                    }
                )
                RecentsFloatPermissionRow(
                    step = 2,
                    label = "使用情况访问里打开 AI 桌面",
                    granted = usageGranted.value,
                    onOpen = {
                        view.tickHaptic()
                        guideTo(2)
                    }
                )
                if (!switchOn) {
                    TextButton(
                        onClick = {
                            view.tickHaptic()
                            enabled = false
                            awaitingStep = null
                            com.bobot.ailauncher.data.UiPrefs
                                .setRecentsFloatEnabled(context, false)
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "先不开了",
                            fontSize = AILauncherType.Footnote.fontSize,
                            color = AILauncherColors.current.Hint
                        )
                    }
                }
            }
        }
    }
}

/** 手势授权展开行：一项一行，开成了打勾，没开的整行可点「去打开」。 */
@Composable
private fun RecentsFloatPermissionRow(
    step: Int,
    label: String,
    granted: Boolean,
    onOpen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = !granted) { onOpen() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(
                    if (granted) AILauncherColors.current.AccentSoft
                    else AILauncherColors.current.Hint.copy(alpha = 0.12f),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (granted) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = AILauncherColors.current.Accent,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    text = step.toString(),
                    fontSize = AILauncherType.Footnote.fontSize,
                    color = AILauncherColors.current.Hint
                )
            }
        }
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = label,
            fontSize = AILauncherType.Body.fontSize,
            color = if (granted) AILauncherColors.current.Title
            else AILauncherColors.current.Hint,
            modifier = Modifier.weight(1f)
        )
        if (granted) {
            Text(
                text = "已打开",
                fontSize = AILauncherType.Footnote.fontSize,
                color = AILauncherColors.current.Hint
            )
        } else {
            Text(
                text = "去打开",
                fontSize = AILauncherType.Footnote.fontSize,
                fontWeight = FontWeight.Medium,
                color = AILauncherColors.current.Accent
            )
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = AILauncherColors.current.Accent,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** 智能卡：习惯开关 + 大模型。来源状态与入口在隐私与权限卡（#52）。 */
@Composable
private fun SmartGroupCard(
    modifier: Modifier = Modifier,
    hideOnBlur: Modifier,
    fieldFocusMods: (Int) -> Modifier
) {
    SettingsGroupCard(modifier = modifier, title = SETTINGS_GROUP_TITLES[1]) {
        SmartSectionBody(hideOnBlur = hideOnBlur, fieldFocusMods = fieldFocusMods)
    }
}

/** 关于卡：分享给朋友 + 联系我（2026-12-23 从智能卡里独立出来）。 */
@Composable
private fun AboutGroupCard(modifier: Modifier = Modifier) {
    SettingsGroupCard(modifier = modifier, title = SETTINGS_GROUP_TITLES[3]) {
        AboutSectionBody()
    }
}

private data class PrivacyRowState(
    val descriptor: PrivacyDescriptor,
    val granted: Boolean,
    val actionText: String? = null,
)

/** #52 第一批：集中展示权限、数据范围和本地习惯清除入口。 */
@Composable
private fun PrivacyGroupCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    val defaultGranted = rememberPermissionState { isDefaultLauncher(context) }
    val notificationGranted = rememberPermissionState { isNotificationAccessGranted(context) }
    val calendarGranted = rememberPermissionState { isCalendarGranted(context) }
    val smsGranted = rememberPermissionState { isSmsGranted(context) }
    val llmConfigured = rememberPermissionState { LlmConfig.hasKey(context) }
    val openCalendar = rememberCalendarPermissionOpener(calendarGranted)
    val openSms = rememberSmsPermissionOpener(smsGranted)
    var showClearDialog by remember { mutableStateOf(false) }
    var showMessageDisclosure by remember { mutableStateOf(false) }

    val byId = mapOf(
        "default_launcher" to defaultGranted.value,
        "notification" to notificationGranted.value,
        "calendar" to calendarGranted.value,
        "message" to smsGranted.value,
        "llm" to llmConfigured.value,
    )
    val summary = privacySummary(byId)
    val rows = privacyDescriptors().map { descriptor ->
        val granted = byId[descriptor.id] == true
        PrivacyRowState(
            descriptor = descriptor,
            granted = granted,
            actionText = privacyActionText(descriptor.id, granted),
        )
    }

    SettingsGroupCard(
        modifier = modifier,
        title = SETTINGS_GROUP_TITLES[2],
        trailing = summary.label
    ) {
        rows.forEachIndexed { index, row ->
            if (index > 0) SettingsDivider()
            PrivacyRow(
                state = row,
                onAction = {
                    view.tickHaptic()
                    when (row.descriptor.id) {
                        "default_launcher" -> openHomeSettings(context)
                        "notification" -> openNotificationSettings(context)
                        "calendar" -> if (calendarGranted.value) {
                            openAppDetailsSettings(context)
                        } else {
                            openCalendar()
                        }
                        "message" -> if (smsGranted.value) {
                            openAppDetailsSettings(context)
                        } else {
                            showMessageDisclosure = true
                        }
                    }
                },
            )
        }
        SettingsDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "本地习惯",
                    fontSize = AILauncherType.Body.fontSize,
                    fontWeight = FontWeight.Medium,
                    color = AILauncherColors.current.Title,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "清除本机记录，不撤销系统权限",
                    fontSize = AILauncherType.Footnote.fontSize,
                    color = AILauncherColors.current.Hint,
                    lineHeight = 18.sp,
                )
            }
            TextButton(onClick = { showClearDialog = true }) {
                Text(
                    text = "清除",
                    fontSize = AILauncherType.Callout.fontSize,
                    color = AILauncherColors.current.Body,
                )
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("清除本地习惯？") },
            text = {
                Text("这只会删除 AI Launcher 在本机保存的习惯和结构化记忆，不会撤销通知、日历或短信权限。")
            },
            confirmButton = {
                TextButton(onClick = {
                    UserMemoryStore.clear(context)
                    showClearDialog = false
                    IslandToasts.show("本地习惯已清除")
                }) { Text("清除") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("取消") }
            },
        )
    }

    if (showMessageDisclosure) {
        AlertDialog(
            onDismissRequest = { showMessageDisclosure = false },
            title = {
                Text(
                    text = "让我读读你的短信",
                    fontSize = AILauncherType.BodyLarge.fontSize,
                    fontWeight = FontWeight.Medium,
                    color = AILauncherColors.current.Title,
                )
            },
            text = {
                Text(
                    text = "我要读短信里的账单和体检预约提醒。只看最近 7 天的短信，只找账单和预约这两类，看完不留原文，也不会发到别处。",
                    fontSize = AILauncherType.Body.fontSize,
                    color = AILauncherColors.current.Body,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showMessageDisclosure = false
                    openSms()
                }) {
                    Text(
                        text = "同意",
                        fontSize = AILauncherType.Callout.fontSize,
                        color = AILauncherColors.current.Accent,
                        fontWeight = FontWeight.Medium,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showMessageDisclosure = false }) {
                    Text(
                        text = "取消",
                        fontSize = AILauncherType.Callout.fontSize,
                        color = AILauncherColors.current.Hint,
                    )
                }
            },
        )
    }
}

/**
 * 隐私一行（2026-12-23 方案 A 分组折叠）：状态勾 + 名字 + 动作 + 展开箭头，
 * 点行展开用途/读取/保存（PrivacyCatalog 原文，一次点按可达，不删披露）。
 * 未接入动作是金色主操作「去接上」，已接入「管理」灰字；展开动画只动
 * 本行下方内容。行高 ≥56dp、动作按钮 ≥48dp 触控。
 */
@Composable
private fun PrivacyRow(state: PrivacyRowState, onAction: () -> Unit) {
    val view = LocalView.current
    var expanded by remember { mutableStateOf(false) }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable {
                    view.tickHaptic()
                    expanded = !expanded
                }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.granted) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(AILauncherColors.current.AccentSoft, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = "已接入",
                        tint = AILauncherColors.current.Accent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .border(1.dp, AILauncherColors.current.Hint, CircleShape)
                        .semantics { invisibleToUser() }
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = state.descriptor.title,
                fontSize = AILauncherType.Body.fontSize,
                fontWeight = FontWeight.Medium,
                color = AILauncherColors.current.Title,
                modifier = Modifier.weight(1f)
            )
            if (state.actionText != null) {
                TextButton(
                    onClick = onAction,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = state.actionText,
                        fontSize = AILauncherType.Callout.fontSize,
                        fontWeight = if (state.granted) FontWeight.Normal else FontWeight.SemiBold,
                        color = if (state.granted) AILauncherColors.current.Body
                            else AILauncherColors.current.Accent,
                    )
                }
            }
            Icon(
                if (expanded) Icons.Filled.KeyboardArrowUp
                else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (expanded) "收起" else "展开",
                tint = AILauncherColors.current.Hint,
                modifier = Modifier.size(24.dp)
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Column(
                modifier = Modifier.padding(start = 48.dp, end = 16.dp, bottom = 16.dp)
            ) {
                Text(
                    text = state.descriptor.purpose,
                    fontSize = AILauncherType.Footnote.fontSize,
                    color = AILauncherColors.current.Body,
                    lineHeight = 18.sp,
                )
                Spacer(modifier = Modifier.height(6.dp))
                listOf(
                    "读取：${state.descriptor.dataScope}",
                    "保存：${state.descriptor.storage}",
                ).forEach { line ->
                    Text(
                        text = line,
                        fontSize = AILauncherType.Caption.fontSize,
                        color = AILauncherColors.current.Hint,
                        lineHeight = 17.sp,
                    )
                }
                if (!state.granted) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "未接入（可选）",
                        fontSize = AILauncherType.Caption.fontSize,
                        color = AILauncherColors.current.Hint,
                    )
                }
            }
        }
    }
}

/**
 * 版本区内容（不含卡片壳）：更新行 + 分隔线 + 测试计划行。
 * 逻辑与文案原样保留（2026-11-23 v3-B：只换壳，行不动）。
 */
@Composable
private fun VersionSectionBody() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    var checking by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<OtaInfo?>(null) }
    val dlState by OtaDownloader.state.collectAsState()

    // 下行副文的两个版本号来源：测试轨道复用更新行已有的检查结果
    // （手动检查的 updateInfo / 每天自动检查的 latestAvailable，
    // 不为副文单独再发 update.json 请求）；正式轨道读 prefs 里存的
    // 上次读到的 releases/latest.json，设置页打开时刷新一次
    // （LaunchedEffect 一次，刷新本身在 Dispatchers.IO、失败全吞）。
    val latestAvailable by OtaUpdater.latestAvailable.collectAsState()
    var formalLatest by remember { mutableStateOf(OtaUpdater.formalLatest(context)) }
    LaunchedEffect(Unit) {
        OtaUpdater.refreshFormalLatest(context)
        formalLatest = OtaUpdater.formalLatest(context)
    }

    val downloading = dlState is OtaDownloader.State.Downloading
    val dlProgress = (dlState as? OtaDownloader.State.Downloading)?.progress ?: 0f
    val dlDone = dlState is OtaDownloader.State.Success
    val dlFailed = dlState is OtaDownloader.State.Failed

    // 已知的新版本（第四十五批，设计 §9）：手动检查的 updateInfo
    // 优先，每天自动检查的 latestAvailable 兜底——两个来源发现的
    // 新版都一样：行内显示「有新版本 vX.X.X」＋「去更新」按钮，
    // 点它直接启动后台下载（同一个 OtaDownloader.start，与升级卡
    // 里的「去更新」是同一个动作），不弹对话框。
    val availableInfo = updateInfo ?: latestAvailable

    // 上行文案走纯函数（单测锁死，见 VersionCardTest）：主文六态、
    // 副文四态，与原来检查更新卡逐字一致。
    val updateTitle = versionUpdateTitle(
        checking, downloading, dlDone, dlFailed, availableInfo?.versionName
    )
    val updateHint = versionUpdateHint(
        downloading, dlDone, dlFailed,
        availableInfo?.versionName, availableInfo?.changelog,
        BuildConfig.VERSION_NAME
    )

    val onCardClick: (() -> Unit)? = when {
        checking || downloading -> null
        dlDone -> {
            {
                // v0.65.6：安装前复查 APK 可解析——坏包不装，转重新下载
                val apk = OtaUpdater.downloadedApk(context)
                    ?.takeIf { OtaUpdater.isValidApk(context, it) }
                if (apk != null) {
                    if (OtaUpdater.promptInstall(context, apk)) {
                        OtaUpdater.markInstallPrompted(context)
                    }
                } else {
                    IslandToasts.show("安装包不完整，我再重新下载一次")
                    OtaDownloader.resetIfNotDownloading()
                    availableInfo?.let { OtaDownloader.start(context, it) }
                }
            }
        }
        dlFailed -> {
            {
                availableInfo?.let { OtaDownloader.start(context, it) }
                    ?: run {
                        checking = true
                        scope.launch {
                            when (val r = OtaUpdater.checkForUpdateResult(context)) {
                                is OtaCheckResult.UpdateAvailable -> {
                                    updateInfo = r.info
                                    OtaUpdater.latestAvailable.value = r.info
                                    OtaDownloader.start(context, r.info)
                                }
                                else -> IslandToasts.show("这次没检查成，稍后再试试吧")
                            }
                            checking = false
                        }
                    }
            }
        }
        availableInfo != null -> {
            { OtaDownloader.start(context, availableInfo!!) }
        }
        else -> {
            {
                checking = true
                scope.launch {
                    when (val r = OtaUpdater.checkForUpdateResult(context)) {
                        is OtaCheckResult.UpdateAvailable -> {
                            // 手动检查发现新版：除了本地 updateInfo，
                            // 也写进 latestAvailable——升级卡的出现
                            // 条件就是 latestAvailable 非空（设计 §3，
                            // 自动检查或手动检查发现了新版都出卡）。
                            updateInfo = r.info
                            OtaUpdater.latestAvailable.value = r.info
                        }
                        OtaCheckResult.UpToDate ->
                            IslandToasts.show("你用的已经是最新版本了")
                        OtaCheckResult.Failed ->
                            IslandToasts.show("这次没检查成，稍后再试试吧")
                    }
                    checking = false
                }
            }
        }
    }

    // 版本（2026-11-14 Bob 定：检查更新 + 加入测试计划合成一张卡，
    // 两行、中间一条细分隔线；上行更新各态与点按行为原样保留，
    // 下行标题 + 动态副文 + 开关）
    var betaOptIn by remember { mutableStateOf(OtaUpdater.isBetaOptIn(context)) }
    // 下行副文随开关状态变（betaPlanHint 五种情况）：betaOptIn 是
    // 屏幕持有的 state，开关一拨副文立刻跟着变；测试轨道取更新行
    // 已有的检查结果（updateInfo 优先，自动检查的 latestAvailable
    // 兜底），正式轨道取 prefs 里的上次读数。
    val betaHint = betaPlanHint(
        betaOptIn,
        updateInfo ?: latestAvailable,
        formalLatest,
        BuildConfig.VERSION_CODE
    )
    Column {
        // 上行：更新行——点按只走更新（F-10：可点态补 tick；
        // 检查中/下载中不可点，不震，与视觉禁用一致）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = onCardClick != null) {
                    onCardClick?.let { view.tickHaptic(); it() }
                }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = updateTitle,
                    fontSize = AILauncherType.BodyLarge.fontSize,
                    fontWeight = FontWeight.Medium,
                    color = AILauncherColors.current.Title
                )
                Spacer(modifier = Modifier.height(8.dp))
                when {
                    downloading -> {
                        LinearProgressIndicator(
                            progress = { dlProgress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = downloadStatusText(
                                dlState as OtaDownloader.State.Downloading
                            ),
                            fontSize = AILauncherType.Footnote.fontSize,
                            color = AILauncherColors.current.Hint
                        )
                    }
                    // 下完态：副文已删，行内直接给「安装」按钮（与
                    // 「去更新」同款 TextButton）；整行可点＋按钮双通道，
                    // 点按钮与点整行是同一个安装动作（onCardClick）。
                    dlDone -> VersionActionButton(
                        text = UPDATE_INSTALL_LABEL,
                        onClick = { onCardClick?.invoke() }
                    )
                    dlFailed -> {
                        // 失败态：副文已删，行内直接给「重试」按钮（与
                        // 「去更新」同款）；标题「这次没下载下来」留作
                        // 失败原因；「用浏览器自己下载」按钮不动。
                        VersionActionButton(
                            text = UPDATE_RETRY_LABEL,
                            onClick = { onCardClick?.invoke() }
                        )
                        val apkUrl = availableInfo?.apkUrl
                        if (!apkUrl.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            VersionActionButton(
                                text = "用浏览器自己下载",
                                onClick = {
                                    try {
                                        val intent = Intent(
                                            Intent.ACTION_VIEW,
                                            android.net.Uri.parse(apkUrl)
                                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        IslandToasts.show("浏览器打不开，换个方式试试吧")
                                    }
                                }
                            )
                        }
                    }
                    availableInfo != null -> Text(
                        text = updateHint.orEmpty(),
                        fontSize = AILauncherType.Footnote.fontSize,
                        color = AILauncherColors.current.Hint,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    else -> Text(
                        text = updateHint.orEmpty(),
                        fontSize = AILauncherType.Footnote.fontSize,
                        color = AILauncherColors.current.Hint
                    )
                }
                // 「去更新」按钮（第四十五批，设计 §9）：查到新版时
                // 行内直接给一个按钮（不只靠整行点按），点它直接
                // 启动后台下载（同一个 OtaDownloader.start，与
                // 升级卡里的「去更新」是同一个动作），不弹对话框。
                // 只在有新版、且不在检查／下载／下完／失败态时出现。
                if (availableInfo != null && !checking &&
                    !downloading && !dlDone && !dlFailed
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    VersionActionButton(
                        text = "去更新",
                        onClick = { OtaDownloader.start(context, availableInfo) }
                    )
                }
            }
        if (checking || downloading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = AILauncherColors.current.Accent
            )
        } else if (onCardClick != null) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                // 体检批D ⑨：装饰（整卡可点、状态由卡内文字表达）标装饰语义
                contentDescription = null,
                tint = AILauncherColors.current.Hint,
                modifier = Modifier.semantics { invisibleToUser() }
            )
        }
        }
        // 两行之间的细分隔线（与应用弹窗同一口径，见 SettingsDivider）
        SettingsDivider()
        // 下行：测试计划行——标题 + 动态副文 + 开关（2026-11-14 Bob 定：
        // 副文随开关状态变，告诉用户升级会升到什么版本，与上行
        // 「当前版本 vX」同一口径）。点按开关只走测试计划，
        // 不触发上行更新；下载中开关照常用。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "加入测试计划",
                    fontSize = AILauncherType.BodyLarge.fontSize,
                    fontWeight = FontWeight.Medium,
                    color = AILauncherColors.current.Title
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = betaHint,
                    fontSize = AILauncherType.Footnote.fontSize,
                    color = AILauncherColors.current.Hint
                )
            }
            Switch(
                checked = betaOptIn,
                onCheckedChange = {
                    // F-10：开关切换 = confirm 档
                    view.confirmHaptic()
                    betaOptIn = it
                    OtaUpdater.setBetaOptIn(context, it)
                }
            )
        }
    }
}

/**
 * 版本区行内小按钮（安装／重试／用浏览器自己下载／去更新四处同款）：
 * 零内边距 TextButton + Footnote Accent 色文字；点按补 tick。
 */
@Composable
private fun VersionActionButton(text: String, onClick: () -> Unit) {
    val view = LocalView.current
    TextButton(
        onClick = { view.tickHaptic(); onClick() },
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(
            text = text,
            fontSize = AILauncherType.Footnote.fontSize,
            color = AILauncherColors.current.Accent
        )
    }
}

/**
 * 智能区内容（不含卡片壳）：习惯开关行 + 分隔线 + 大模型行。
 * 来源状态与接上入口已收进隐私中心（#52，Bob 2026-12-14 定收掉旧来源卡，
 * 同一信息只在一处呈现）；通知/消息授权跃迁副作用留在这里——用户在隐私卡
 * 授权时本页仍在组合，跃迁照样触发。
 */
@Composable
private fun SmartSectionBody(
    hideOnBlur: Modifier,
    fieldFocusMods: (Int) -> Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var apiKey by remember { mutableStateOf(LlmConfig.getApiKey(context)) }
    var baseUrl by remember { mutableStateOf(LlmConfig.getBaseUrl(context)) }
    var model by remember { mutableStateOf(LlmConfig.getModel(context)) }
    // v0.68.100（卫生批）：Key 存放形态（加密 / 明文降级）——保存后刷新，卡内明示
    var keyStatus by remember { mutableStateOf(LlmConfig.keyStorageStatus(context)) }
    var testing by remember { mutableStateOf(false) }
    var llmExpanded by remember { mutableStateOf(false) }
    // 线①学习开关（默认开）：关掉只停用、习惯保留不读，顺序立即回到原来。
    var memoryLearningEnabled by remember {
        mutableStateOf(UserMemoryStore.isEnabled(context))
    }

    fun persist() {
        LlmConfig.save(context, apiKey, baseUrl, model)
        keyStatus = LlmConfig.keyStorageStatus(context)
    }

    // 收起「让助手更聪明」时输入区连同焦点一起卸载：主动清焦 + 收键盘，
    // 不把键盘留在已消失的输入框上（F-08：打开子面板/收起时的焦点处理）
    LaunchedEffect(llmExpanded) {
        if (!llmExpanded) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }
    val notificationGranted = rememberPermissionState { isNotificationAccessGranted(context) }
    val smsGranted = rememberPermissionState { isSmsGranted(context) }
    // 应用运行中去设置里开通知读取权限时系统不回调，在这里重绑监听
    OnGrantedTransition(notificationGranted.value) { rebindListener(context) }
    // 消息刚接上就立即重读短信（不然卡片要等下次回桌面才出现）
    OnGrantedTransition(smsGranted.value) {
        SmartCardRepository.refreshSms(context, force = true)
    }
    Column {
        // 线①：按习惯排卡片（只记本机；关掉按原来的顺序排）。
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "按我的习惯排卡片",
                    fontSize = AILauncherType.BodyLarge.fontSize,
                    fontWeight = FontWeight.Medium,
                    color = AILauncherColors.current.Title
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "只记在这台手机上，关掉按原顺序排",
                    fontSize = AILauncherType.Footnote.fontSize,
                    color = AILauncherColors.current.Hint,
                    lineHeight = 18.sp
                )
            }
            Switch(
                checked = memoryLearningEnabled,
                onCheckedChange = { enabled ->
                    view.tickHaptic()
                    memoryLearningEnabled = enabled
                    UserMemoryStore.setEnabled(context, enabled)
                    SmartCardRepository.refresh(
                        context,
                        NotificationRepository.notifications.value,
                        System.currentTimeMillis()
                    )
                }
            )
        }
        // 两行之间的细分隔线（与版本区同款，见 SettingsDivider）
        SettingsDivider()
        // 大模型行——内容、文案、纯函数、清焦清键盘行为全部原样保留；
        // 点标题行展开/收起只影响本行（2026-11-14 Bob 定，与版本区同款）。
        Column(modifier = Modifier.padding(16.dp)) {
            // F-08：展开/收起只认标题行——此前整卡 clickable，编辑中点到
            // 卡片空白区就把输入区连同焦点一起卸载，打断编辑上下文。
            // F-10：点按补 tick（走 Haptics 两档门面）。
            // 收起行与版本区同一口径：标题行 + chevron
            // （llmCardTitle），完整说明文字只在展开块里。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        view.tickHaptic()
                        llmExpanded = !llmExpanded
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = llmCardTitle(llmExpanded, apiKey.isBlank()),
                        fontSize = AILauncherType.BodyLarge.fontSize,
                        fontWeight = FontWeight.Medium,
                        color = AILauncherColors.current.Title
                    )
                }
                Icon(
                    if (llmExpanded) Icons.Filled.KeyboardArrowUp
                    else Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (llmExpanded) "收起" else "展开",
                    tint = AILauncherColors.current.Hint
                )
            }
            if (llmExpanded) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it; persist() },
                    label = { Text("大模型密钥") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().then(hideOnBlur).then(fieldFocusMods(0))
                )
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        view.tickHaptic()
                        val web = Intent(Intent.ACTION_VIEW).apply {
                            data = android.net.Uri.parse("https://platform.deepseek.com/api_keys")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(web) }
                            .onFailure { IslandToasts.show("没有可用的浏览器") }
                    },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        text = "去 DeepSeek 开放平台注册或查看密钥",
                        fontSize = AILauncherType.Caption.fontSize,
                        color = AILauncherColors.current.Accent
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it; persist() },
                    label = { Text("服务器地址") },
                    placeholder = { Text(LlmConfig.DEFAULT_BASE_URL, color = AILauncherColors.current.Hint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().then(hideOnBlur).then(fieldFocusMods(1))
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it; persist() },
                    label = { Text("用哪个模型") },
                    placeholder = { Text(LlmConfig.DEFAULT_MODEL, color = AILauncherColors.current.Hint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().then(hideOnBlur).then(fieldFocusMods(2))
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (testing) return@Button
                        // F-10：主按钮 = confirm 档
                        view.confirmHaptic()
                        persist()
                        if (apiKey.isBlank()) {
                            IslandToasts.show("先把大模型密钥填上吧")
                            return@Button
                        }
                        testing = true
                        scope.launch {
                            val err = LlmConnectionTester.testConnection(
                                baseUrl.ifBlank { LlmConfig.DEFAULT_BASE_URL },
                                apiKey,
                                model.ifBlank { LlmConfig.DEFAULT_MODEL }
                            )
                            testing = false
                            IslandToasts.show(err ?: "连上了，没问题")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AILauncherColors.current.Accent)
                ) {
                    Text(if (testing) "正在试，稍等一下" else "试试能不能连上")
                }
                // v0.68.100（卫生批）：Key 存放形态明示——加密时低调一行，
                // 明文降级时醒目提示 + 给得出下一步，不再静默回退
                // 加密态不说话（正常态无消息就是好消息）；只在明文降级
                // 时醒目提示 + 给得出下一步（文案审计第 1 批）。
                if (keyStatus.mode == LlmKeyStore.StorageMode.PLAIN_FALLBACK) Column(
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text(
                        text = "出了点问题，你的密钥现在没加上保护就存着了",
                        fontSize = AILauncherType.Footnote.fontSize,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "重启手机后再回到这里，我会再试一次给它加上保护；" +
                            "还不行的话，就删掉重新粘贴保存一次。",
                        fontSize = AILauncherType.Caption.fontSize,
                        color = AILauncherColors.current.Hint,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

        }
    }
}

/** 设置页四张卡的标题与顺序（2026-12-23 Bob 选方案 A 分组折叠）：桌面/智能/隐私与权限/关于，删组内子标签。 */
val SETTINGS_GROUP_TITLES = listOf("桌面", "智能", "隐私与权限", "关于")

/** 隐私行右侧动作（纯函数）：未接入给金色主操作「去接上」，已接入给灰字「管理」；大模型请求无行内动作（在智能卡里配）。 */
fun privacyActionText(id: String, granted: Boolean): String? = when (id) {
    "default_launcher", "notification", "calendar", "message" ->
        if (granted) "管理" else "去接上"
    else -> null
}

/** 联系邮箱（2026-11-23 Bob 定：关于区“联系我”行的收件地址）。 */
const val CONTACT_EMAIL = "0xbobot@gmail.com"

/**
 * 关于区内容（不含卡片壳）：分享给朋友 + 联系我（2026-11-23 Bob 定）。
 * 未读打开记录与崩溃记录已删（Bob：中间产物）。行只有标题＋右箭头。
 */
@Composable
private fun AboutSectionBody() {
    val context = LocalContext.current
    val view = LocalView.current
    AboutRow(
        title = "分享给朋友",
        onClick = {
            view.tickHaptic()
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "AI 桌面")
                putExtra(Intent.EXTRA_TEXT, shareFriendsText())
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startOrToast(
                Intent.createChooser(send, "分享给朋友"),
                "没有能分享的应用，换个方式试试吧"
            )
        }
    )
    SettingsDivider()
    AboutRow(
        title = "联系我",
        onClick = {
            view.tickHaptic()
            val mail = Intent(Intent.ACTION_SENDTO).apply {
                data = android.net.Uri.parse("mailto:$CONTACT_EMAIL")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startOrToast(mail, "没有能发邮件的应用，换个方式试试吧")
        }
    )
}

/** 启动外部应用，失败时给一句提示（关于区两行共用）。 */
private fun Context.startOrToast(intent: Intent, failureText: String) {
    runCatching { startActivity(intent) }
        .onFailure { IslandToasts.show(failureText) }
}

/** 关于区一行：标题＋右箭头（与分享给朋友行同一口径）。 */
@Composable
private fun AboutRow(title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = AILauncherType.BodyLarge.fontSize,
                fontWeight = FontWeight.Medium,
                color = AILauncherColors.current.Title,
                lineHeight = 22.sp
            )
        }
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = AILauncherColors.current.Hint,
            modifier = Modifier.size(24.dp)
        )
    }
}


/** 设置页细分隔线（版本区/智能区/关于区三处同款）：横向 16.dp + 主题 Divider 色。 */
@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = AILauncherColors.current.Divider
    )
}
