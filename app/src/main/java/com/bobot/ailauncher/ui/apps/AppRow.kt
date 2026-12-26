@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.bobot.ailauncher.ui.apps

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.bobot.ailauncher.ui.theme.AILauncherType
import com.bobot.ailauncher.ui.theme.PetMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import com.bobot.ailauncher.ui.theme.tickHaptic
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bobot.ailauncher.data.AppInfo
import com.bobot.ailauncher.data.AppSearchIndex
import com.bobot.ailauncher.data.NotificationRepository
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import com.bobot.ailauncher.data.UiPrefs
import com.bobot.ailauncher.ui.components.AppBadge
import com.bobot.ailauncher.ui.components.AppIconImage
import com.bobot.ailauncher.ui.theme.AILauncherColors
import com.bobot.ailauncher.ui.island.IslandToasts

/**
 * 应用行（从已删除的 AllAppsScreen.kt 迁移，v0.22 分类取消后去掉"移到分组"）。
 * 左滑=更多（快捷操作），右滑=更少（隐藏，需确认）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppRow(
    app: AppInfo,
    onLaunch: () -> Unit,
    onLongClick: () -> Unit,
    onHide: (AppInfo) -> Unit,
    actionsVisible: Boolean,
    onActionsVisibleChange: (Boolean) -> Unit,
    // v0.41.20（Bob）：右滑=隐藏或取消隐藏——隐藏分组内的应用传 onUnhide，
    // 普通应用 onUnhide 为 null，右滑=隐藏。
    onUnhide: ((AppInfo) -> Unit)? = null,
    // v0.41.23（Bob v4 统一版）：右滑眼睛的保持状态（与 actionsVisible 互斥，列表级管理）
    hideVisible: Boolean = false,
    onHideVisibleChange: (Boolean) -> Unit = {},
    // 应用中心升级：紧凑行——搜索态 / 键盘弹出时纵向 padding 12→8dp
    // （行高 64→56dp），仅调用方传参，默认行不动
    compact: Boolean = false,
    // v0.68.180（Bob）：长按菜单展开时，行尾出 ⓘ（与 Dock 标题行图标左、
    // 名字中、ⓘ 右一致；不要单独加一行菜单）。点 ⓘ 走 onInfoClick
    // （系统应用信息页），不触发行点按；收起时 ⓘ 消失。
    showInfoIcon: Boolean = false,
    onInfoClick: (() -> Unit)? = null,
    // 未读预览行（Bob 2026-11-08）：应用名下弱化小字单行预览（最新通知正文
    // 或未读短信片段，调用方算好再传）；null 时只留应用名，字母组行不受影响。
    preview: String? = null,
    // 未读行显示名（Bob 2026-11-08 22:45）：未读组里用最新通知标题当行名；
    // 非空才传，未读组外调用方不传（默认应用名）。图标无障碍描述仍用应用名。
    displayLabel: String? = null,
    // 未读组左滑=清理（Bob 2026-11-08）：未读行外层包左滑清理行时
    // 传 false，禁用本行的滑动浮层（★/眼睛），避免两套横滑手势抢事件；
    // 禁用后该行在未读组内暂不能收藏/隐藏（读完回字母组后恢复），见收据。
    // 默认 true，字母组行行为一字不变。
    swipeActionsEnabled: Boolean = true,
    // 文案审计第 2 批：首进 peek——行尾常驻 ★／眼睛小图标（低 alpha、可点按，
    // 与滑动浮层同款图标与动作）；调用方只给展示顺序前 3 行传 true，
    // 用户滑过／点过一次行动作后调用方撤下（peekPkgs 传空集）。
    showActionPeek: Boolean = false,
    // 置顶图钉（Bob 2026-12-20 拍板「加图钉」）：置顶应用有未读时只在
    // 未读区出现、从星标区剔除（单一归属不动），未读行图标右下角加
    // 小图钉表明它也是置顶的。调用方只给未读行传 true，其余行不画；
    // 是否置顶仍读本行已有的 isPinned（dock_pinned 单一来源）。
    showPinnedMark: Boolean = false,
    // 未读预览横向滚动（Bob 2026-12-23 选 B）：调用方只给最上面一条溢出
    // 的预览传 true（列表静止/无手指按下/非减动态时）；溢出与否由本行
    // 量测后经 onPreviewOverflow 回报。滚动只动预览文字，不劫持手势。
    previewMarquee: Boolean = false,
    onPreviewOverflow: ((Boolean) -> Unit)? = null,
    // 改版未读行：红角标改右侧文字计数、图钉缩成名字后小标记，
    // 图标不再被角标+图钉双压。只未读行传 true。
    badgeAsTextCount: Boolean = false,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val hapticView = LocalView.current

    // v0.41.11：openAppDetails/uninstallApp 已移到长按菜单（AppPopupMenu），此处删除

    // v0.35.0：Dock 置顶切换——已置顶则移出，未置顶则追加到末尾（Dock 里按此顺序排最前）
    val isPinned = rememberIsPinned(app.packageName)
    val badgeCount = rememberBadgeCount(app.packageName)

    fun togglePin() {
        // 文案审计第 2 批：★ 被用过一次（滑到底／点浮层图标／点 peek 图标），
        // 首进 peek 随之撤下。
        UiPrefs.setRowActionsUsed(context)
        val cur = UiPrefs.getDockPinned(context).toMutableList()
        if (app.packageName in cur) {
            cur.remove(app.packageName)
            UiPrefs.setDockPinned(context, cur)
            IslandToasts.show("已经帮你从程序坞上移出来了")
        } else {
            if (cur.size >= 10) {
                IslandToasts.show("程序坞满了，最多放 10 个")
                return
            }
            cur.add(app.packageName)
            UiPrefs.setDockPinned(context, cur)
            UiPrefs.flashRail("star")
            IslandToasts.show("已经帮你加到程序坞上了")
        }
    }

    // 文案审计第 2 批：眼睛动作（隐藏／取消隐藏）——与 togglePin 同理，
    // 用过一次即记 peek 已用；三处调用点（右滑到底／浮层图标／peek 图标）共用。
    fun hideOrUnhide() {
        UiPrefs.setRowActionsUsed(context)
        if (onUnhide != null) onUnhide(app) else onHide(app)
    }

    // v0.41.30（Bob 统一双钮版）：左右滑同一效果——内容（图标+标题）弱化到 30%，位置不动；
    // 蒙层中央并排双钮：眼睛（隐藏/取消隐藏）+ ★（收藏/取消收藏），简洁线条图标无底色，居中。
    // 第一段（>56dp 松手）保持蒙层可点；第二段（>120dp）主按钮脉冲，松手直接触发。
    // 左滑到底=★，右滑到底=眼睛。
    val scope = rememberCoroutineScope()
    val dimAnim = remember { Animatable(0f) } // 弱化进度 0→1
    var dragDist by remember { mutableStateOf(0f) } // 左滑为正，右滑为负
    var isDragging by remember { mutableStateOf(false) }
    val revealPx = with(density) { 56.dp.toPx() }
    val fullPx = with(density) { 120.dp.toPx() }
    val maxDragPx = with(density) { 160.dp.toPx() }
    val settleSpring = PetMotion.DragSettle

    // 弱化进度：拖动时跟手，松手后弹簧动画到目标
    val dragDim = (kotlin.math.abs(dragDist) / revealPx).coerceIn(0f, 1f)
    val dimProgress = if (isDragging) dragDim else dimAnim.value
    val contentAlpha = 1f - dimProgress * 0.7f // 最低 30%

    // 第二段武装：左滑到底=★，右滑到底=眼睛；主按钮循环 pulse
    val armedPrimary: String? = when {
        !isDragging -> null
        dragDist > fullPx -> "star"
        dragDist < -fullPx -> "eye"
        else -> null
    }
    // v0.41.31（Bob）：armed pulse——1.0↔1.2 循环，不再是静态 1.3
    val pulseTransition = rememberInfiniteTransition(label = "armedPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val starArmedScale = if (armedPrimary == "star") pulseScale else 1f
    val eyeArmedScale = if (armedPrimary == "eye") pulseScale else 1f

    // v0.41.31（Bob）：双图标 staggered spring 进入——眼睛先（0ms），★ 晚 60ms；
    // scale 0.6→1.0 + alpha 0→1，MediumBouncy
    val eyeEntry = remember { Animatable(0f) }
    val starEntry = remember { Animatable(0f) }
    val entrySpring = PetMotion.PopBounce
    LaunchedEffect(actionsVisible) {
        if (actionsVisible && !isDragging) {
            // 从当前弱化进度开始，避免跳变
            val from = dimProgress
            launch {
                eyeEntry.snapTo(from)
                eyeEntry.animateTo(1f, entrySpring)
            }
            launch {
                delay(60)
                starEntry.snapTo(from)
                starEntry.animateTo(1f, entrySpring)
            }
        } else if (!actionsVisible) {
            eyeEntry.snapTo(0f)
            starEntry.snapTo(0f)
        }
    }
    // 图标显示进度：保持态用 entry 动画，拖动中跟手
    val eyeP = if (actionsVisible && !isDragging) eyeEntry.value else dimProgress
    val starP = if (actionsVisible && !isDragging) starEntry.value else dimProgress

    // v0.41.31（Bob）：点按反馈——scale 1.0→0.75→1.0 快速回弹 + 震动；
    // 图标做完回弹后，蒙层再淡出，内容恢复
    var tappedIcon by remember { mutableStateOf<String?>(null) }
    val tapScale = remember { Animatable(1f) }
    fun hideAll() {
        dragDist = 0f
        onActionsVisibleChange(false)
        onHideVisibleChange(false)
        scope.launch { dimAnim.animateTo(0f, settleSpring) }
    }

    fun onIconTap(which: String, action: () -> Unit) {
        if (tappedIcon != null) return
        tappedIcon = which
        hapticView.tickHaptic()
        scope.launch {
            tapScale.snapTo(1f)
            tapScale.animateTo(0.75f, tween(80))
            tapScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh)
            )
            tappedIcon = null
            action()
            hideAll()
        }
    }


    fun settleDim(from: Float, to: Float) {
        scope.launch {
            dimAnim.snapTo(from)
            dimAnim.animateTo(to, settleSpring)
        }
    }

    // 外部收起（如另一行展开）时直接复原
    LaunchedEffect(actionsVisible, hideVisible) {
        if (!actionsVisible && !hideVisible) {
            dragDist = 0f
            dimAnim.snapTo(0f)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // 未读组左滑=清理时禁用本行滑动（外层左滑清理行接管横滑）；
                // pointerInput 空转时不消费事件，点按/长按照常走，横滑落到外层。
                .pointerInput(app.packageName, swipeActionsEnabled) {
                    if (swipeActionsEnabled) {
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onDragCancel = {
                            isDragging = false
                            val from = dragDim
                            dragDist = 0f
                            settleDim(from, 0f)
                        },
                        onDragEnd = {
                            isDragging = false
                            val from = dragDim
                            when {
                                dragDist > fullPx -> {
                                    // 左滑到底 → ★（收藏/取消收藏）
                                    togglePin()
                                    dragDist = 0f
                                    settleDim(from, 0f)
                                }
                                dragDist < -fullPx -> {
                                    // 右滑到底 → 眼睛（隐藏/取消隐藏）
                                    hideOrUnhide()
                                    dragDist = 0f
                                    settleDim(from, 0f)
                                }
                                dragDist > revealPx || dragDist < -revealPx -> {
                                    // 第一段 → 保持蒙层+双钮（方向无关，保持标记互斥由 AppCenter 保证）
                                    dragDist = 0f
                                    onActionsVisibleChange(true)
                                    settleDim(from, 1f)
                                }
                                else -> {
                                    dragDist = 0f
                                    settleDim(from, 0f)
                                }
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            // 左滑 dragAmount 为负，转成正数距离
                            dragDist = (dragDist - dragAmount)
                                .coerceIn(-maxDragPx, maxDragPx)
                        }
                    )
                    }
                }
        ) {
            // 内容：静态不位移，弱化到 30%
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = {
                            if (actionsVisible || hideVisible) hideAll()
                            else onLaunch()
                        },
                        onLongClick = onLongClick
                    )
                    // v0.41.0（B 方案）：行距拉大——纵向 padding 12dp，图标 40dp，呼吸感
                    // Bob 2026-11-03：一屏 8 个——图标 44dp 不变，紧凑纵向 4→8dp（行高 60dp），行间距 4dp（步进 64dp）
                    .padding(horizontal = 16.dp, vertical = if (compact) 6.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 未读角标：叠在图标右上角、微微压住角；纯视觉覆盖层，不抢行点按；
                // 拖动弱化时跟内容一起淡（与图标同 contentAlpha）。
                Box(modifier = Modifier.size(40.dp)) {
                    AppIconImage(
                        drawable = app.icon,
                        contentDescription = app.label.toString(),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .graphicsLayer { alpha = contentAlpha }
                    )
                    if (!badgeAsTextCount) AppBadge(
                        count = badgeCount,
                        height = 18.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 4.dp, y = (-4).dp)
                            .graphicsLayer { alpha = contentAlpha }
                    )
                    // 置顶图钉：改版未读行移到名字后（见下），其余行
                    // 仍图标右下；拖动弱化同 contentAlpha。
                    if (showPinnedMark && isPinned && !badgeAsTextCount) {
                        PinnedMark(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 4.dp, y = 4.dp)
                                .graphicsLayer { alpha = contentAlpha }
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                // 未读预览行（Bob 2026-11-08）：应用名下弱化小字单行预览，不抢应用名；
                // 无预览时只留应用名。名字列恒占满剩余宽（Bob 2026-11-15 未读行标题重叠：
                // 此前无 ⓘ 时列无 weight、宽随内容定，长按展开出 ⓘ 时列宽突变、
                // 标题重排重截；恒 weight(1f) 后列宽只随 ⓘ 有无变、与有 ⓘ 时同口径），
                // 预览跟名字同宽、单行省略；拖动弱化时跟内容一起淡。
                // 标题行高显式取 BodyLarge 行高（24sp，此前只给字号、行高靠
                // LocalTextStyle 继承——与预览的显式 18sp 行高不对仗，两行叠放无锚点）。
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = displayLabel ?: app.label.toString(),
                        // A 杂志排版：名字 15sp Medium（Body token＋Medium），预览 Caption 12sp 不变
                        fontSize = AILauncherType.Body.fontSize,
                        lineHeight = AILauncherType.Body.lineHeight,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                        color = AILauncherColors.current.Title.copy(alpha = contentAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    // 审计全修：无预览时计数贴名字后，不在右端孤悬、右半不空
                    if (badgeAsTextCount && preview == null && badgeCount > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                            fontSize = AILauncherType.Body.fontSize,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            color = AILauncherColors.current.Alert.copy(alpha = contentAlpha),
                            maxLines = 1
                        )
                    }
                    if (badgeAsTextCount && showPinnedMark && isPinned) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "◆ 已置顶",
                            fontSize = AILauncherType.Caption.fontSize,
                            color = AILauncherColors.current.Accent
                                .copy(alpha = contentAlpha),
                            maxLines = 1
                        )
                    }
                    }
                    if (preview != null) {
                        UnreadPreviewText(
                            preview = preview,
                            // 改版：预览墨色加深，浅壁纸上不再发飘。
                            color = AILauncherColors.current.Title
                                .copy(alpha = 0.62f * contentAlpha),
                            marquee = previewMarquee,
                            onOverflow = onPreviewOverflow
                        )
                    }
                }
                if (badgeAsTextCount && preview != null && badgeCount > 0) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        fontSize = AILauncherType.Body.fontSize,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        color = AILauncherColors.current.Alert
                            .copy(alpha = contentAlpha),
                        maxLines = 1,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
                // 文案审计第 2 批：首进 peek——行尾常驻 ★／眼睛小图标（低 alpha、
                // 可点按，与滑动浮层同款图标与动作）；浮层展开／拖动中不显示；
                // 点按即执行对应动作（★ 固定／移出、眼睛隐藏／取消隐藏），
                // 用过一次后调用方撤下（peekPkgs 传空集）。
                if (showActionPeek && !actionsVisible && !hideVisible && !isDragging) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.graphicsLayer { alpha = 0.5f }
                    ) {
                        // 眼睛：隐藏／取消隐藏（与浮层同款图标、文案与动作）
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() },
                                    onClick = {
                                        hapticView.tickHaptic()
                                        hideOrUnhide()
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (onUnhide != null) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = if (onUnhide != null) "取消隐藏" else "隐藏",
                                tint = Color(0xFF5A6C7D),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        // ★：固定／移出程序坞（与浮层同款图标、文案与动作）
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() },
                                    onClick = {
                                        hapticView.tickHaptic()
                                        togglePin()
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = if (isPinned) "移出程序坞" else "加到程序坞",
                                tint = AILauncherColors.current.Accent.copy(alpha = if (isPinned) 1f else 0.45f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
                // v0.68.180：展开态行尾 ⓘ（Dock 标题行同款位置与图标）。
                // IconButton 自带 48dp 触控框；内层 clickable 消费点按，不触发行点按。
                if (showInfoIcon && onInfoClick != null) {
                    IconButton(
                        onClick = onInfoClick,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            // 体检批D ⑨：装饰（展开态的菜单语境已表达入口）标装饰语义
                            contentDescription = null,
                            tint = AILauncherColors.current.Hint,
                            modifier = Modifier
                                .size(22.dp)
                                .semantics { invisibleToUser() }
                        )
                    }
                }
                // Bob 2026-11-03：行尾轻量箭头已删（无独立点击动作，纯装饰；
                // 删 UI 本身，不只删回调）。展开行只留 ⓘ（413 行为不变）。
            }

            // 蒙层：透明全行覆盖，中央并排双钮；点空白处复原
            if (dimProgress > 0.01f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(AILauncherColors.current.Card.copy(alpha = 0.8f))
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = { hideAll() }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    // v0.41.34（Bob）：蒙版和应用行一样大——整行白 80%，双钮居中
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(40.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 眼睛：隐藏/取消隐藏（简洁线条，无底色；32dp + 图标形投影）
                        // v0.41.31：scale = entry(0.6→1.0) * tap回弹 * armed pulse；alpha 跟 entry
                        val eyeBase = 0.6f + 0.4f * eyeP
                        val eyeTap = if (tappedIcon == "eye") tapScale.value else 1f
                        // v0.44.2（Bob）：方向反了——手指右滑（dragDist<0，手指往右），眼睛往右跟（translationX 为正）
                        val eyeFollowX = if (isDragging && dragDist < 0) -dragDist * 0.5f else 0f
                        val eyeDirAlpha = if (isDragging) { if (dragDist < 0) 1f else 0f } else 1f
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .graphicsLayer {
                                    val s = eyeBase * eyeTap * eyeArmedScale
                                    scaleX = s
                                    scaleY = s
                                    alpha = eyeP * eyeDirAlpha
                                    translationX = eyeFollowX
                                }
                                .clickable(
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() },
                                    onClick = {
                                        onIconTap("eye") { hideOrUnhide() }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            // 图标形投影：深色副本下移 2dp
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (onUnhide != null) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    // 体检批D ⑨：投影副本（正下方同形图标带正式描述）标装饰语义
                                    contentDescription = null,
                                    tint = Color.Black.copy(alpha = 0.16f),
                                    modifier = Modifier
                                        .size(26.dp)
                                        .semantics { invisibleToUser() }
                                )
                                Icon(
                                    imageVector = if (onUnhide != null) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = if (onUnhide != null) "取消隐藏" else "隐藏",
                                    tint = Color(0xFF5A6C7D),
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        // ★：收藏/取消收藏（简洁线条无底色；已在 Dock 用实心金；32dp + 投影）
                        val starBase = 0.6f + 0.4f * starP
                        val starTap = if (tappedIcon == "star") tapScale.value else 1f
                        // v0.44.2（Bob）：手指左滑（dragDist>0，手指往左），★ 往左跟（translationX 为负）
                        val starFollowX = if (isDragging && dragDist > 0) -dragDist * 0.5f else 0f
                        val starDirAlpha = if (isDragging) { if (dragDist > 0) 1f else 0f } else 1f
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .graphicsLayer {
                                    val s = starBase * starTap * starArmedScale
                                    scaleX = s
                                    scaleY = s
                                    alpha = starP * starDirAlpha
                                    translationX = starFollowX
                                }
                                .clickable(
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() },
                                    onClick = { onIconTap("star") { togglePin() } }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    // 体检批D ⑨：投影副本（正下方同形图标带正式描述）标装饰语义
                                    contentDescription = null,
                                    tint = Color.Black.copy(alpha = 0.16f),
                                    modifier = Modifier
                                        .size(26.dp)
                                        .semantics { invisibleToUser() }
                                )
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = if (isPinned) "移出程序坞" else "加到程序坞",
                                    // 未收藏用半透明金（线条感），已收藏用实金
                                    tint = AILauncherColors.current.Accent.copy(alpha = if (isPinned) 1f else 0.45f),
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // v0.41.27：方案 B——内容滑动露出底层按钮；右滑隐藏确认框已删除，点眼睛直接隐藏
}

/** 分组 key：a-z/A-Z→大写；中文→拼音首字母大写（GB2312 区位边界法，无需第三方库）；数字及其他→'#' */
internal fun groupKey(label: CharSequence, pinyinInitialOf: (Char) -> Char): Char {
    val c = label.firstOrNull() ?: return '#'
    if (c in 'a'..'z') return c.uppercaseChar()
    if (c in 'A'..'Z') return c
    if (c in '0'..'9') return '#'
    return pinyinInitialOf(c)
}

/** 汉字拼音首字母：GB2312 编码区位与拼音首字母边界对照（i/u/v 不做声母，23 个字母） */
internal fun pinyinInitial(c: Char): Char {
    return try {
        val bytes = c.toString().toByteArray(charset("GB2312"))
        if (bytes.size < 2) return '#'
        val secPos = (bytes[0].toInt() and 0xFF) * 100 + (bytes[1].toInt() and 0xFF) - 16160
        // 上式 = ((b0-160)*100 + (b1-160))，即区位码
        val bounds = intArrayOf(
            1601, 1637, 1833, 2078, 2274, 2302, 2433, 2594, 2787,
            3106, 3212, 3472, 3635, 3722, 3730, 3858, 4027, 4086,
            4390, 4558, 4684, 4925, 5249, 5590
        )
        val letters = "abcdefghjklmnopqrstwxyz"
        for (i in bounds.indices.reversed()) {
            if (secPos >= bounds[i]) return letters[i].uppercaseChar()
        }
        '#'
    } catch (_: Exception) {
        '#'
    }
}

/**
 * 拼音首字母（字典优先、GB2312 区位码兜底）：AppCenter.kt azGroups 与
 * RailItems.kt railLettersFromVisibleApps 共用——此前两处各写一份
 * lambda，字典升级时改一处漏一处。字典 20924 字，见 AppSearchIndex。
 */
internal fun pinyinInitialWithDict(context: Context, c: Char): Char {
    val fromDict = AppSearchIndex.pinyinInitialOf(context, c)
    return if (fromDict != '#') fromDict else pinyinInitial(c)
}

/**
 * 置顶小图钉（Bob 2026-12-20）：未读行/格里表明该应用同时已置顶
 * （固定在程序坞上）——单一归属口径下它从星标区剔除、只在未读区
 * 出现，图钉是它没丢的留痕。样式与灯泡页固定标识同口径：金实心
 * PushPin（PinToggleIcon 的 pinned 态，Accent 金）；这里是状态标记
 * 不是开关，不加光晕、不用描边态。20dp 圆形 Card 底 + Divider 描边
 * 压在图标右下角（与右上角未读角标对角），彩色图标上也读得清；
 * 纯视觉覆盖层不抢点按，TalkBack 读「已置顶」。竖屏未读行与横屏
 * 未读格共用这一个，两处同形同色。
 */
@Composable
internal fun PinnedMark(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(20.dp)
            .background(AILauncherColors.current.Card, CircleShape)
            .border(1.dp, AILauncherColors.current.Divider, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.PushPin,
            contentDescription = "已置顶",
            tint = AILauncherColors.current.Accent,
            modifier = Modifier.size(12.dp)
        )
    }
}

/**
 * 是否已置顶（固定在程序坞上）：dock_pinned 单一来源，dockTick 变化时
 * 重读。竖屏行与横屏未读格共用，避免两处手写同一订阅+查询。
 */
@Composable
internal fun rememberIsPinned(packageName: String): Boolean {
    val context = LocalContext.current
    val dockTick by UiPrefs.dockTick.collectAsState()
    return remember(dockTick, packageName) {
        UiPrefs.getDockPinned(context).contains(packageName)
    }
}

/**
 * 未读角标数（Bob 2026-11-07 晚）：通知监听汇总的该包条数，>0 才显示
 * （AppBadge 自行对 0 隐藏）。行/横屏格/程序坞图标三处共用同一订阅。
 */
@Composable
internal fun rememberBadgeCount(packageName: String): Int {
    val badgeCounts by NotificationRepository.badgeCounts.collectAsState()
    return badgeCounts[packageName] ?: 0
}

/**
 * 未读预览单行文字（Bob 2026-12-23 选 B 横向滚动）：平时单行省略；
 * 本行被选为滚动目标且文字溢出时，停留约 1.2 秒后以约每秒 2 字慢滚
 * 到尾，停约 2 秒回头循环。目标撤销（列表滚动/手指按下/换目标）立即
 * 回到开头静止。溢出量测用 TextMeasurer 测整行宽与容器宽之差，
 * 经 onOverflow 回报调用方选最上面一条。
 */
@Composable
private fun UnreadPreviewText(
    preview: String,
    color: Color,
    marquee: Boolean,
    onOverflow: ((Boolean) -> Unit)?
) {
    val measurer = rememberTextMeasurer()
    val style = TextStyle(
        fontSize = AILauncherType.Caption.fontSize,
        lineHeight = AILauncherType.Caption.lineHeight
    )
    var containerWidthPx by remember { mutableStateOf(0) }
    val textWidthPx = remember(preview, style) {
        measurer.measure(preview, style, softWrap = false, maxLines = 1).size.width
    }
    val overflowPx = (textWidthPx - containerWidthPx).coerceAtLeast(0)
    val overflowing = containerWidthPx > 0 && overflowPx > 0
    LaunchedEffect(overflowing) { onOverflow?.invoke(overflowing) }

    val offsetX = remember { Animatable(0f) }
    val density = LocalDensity.current
    LaunchedEffect(marquee, preview, overflowPx) {
        if (!marquee || overflowPx <= 0) {
            offsetX.snapTo(0f)
            return@LaunchedEffect
        }
        // 约每秒 2 字：Caption 12sp 一字约 12dp，滚速约 24dp/秒
        val speedPxPerSec = with(density) { 24.dp.toPx() }
        while (true) {
            offsetX.snapTo(0f)
            delay(1200)
            offsetX.animateTo(
                targetValue = -overflowPx.toFloat(),
                animationSpec = tween(
                    durationMillis = (overflowPx / speedPxPerSec * 1000).toInt()
                        .coerceAtLeast(1),
                    easing = LinearEasing
                )
            )
            delay(2000)
        }
    }
    if (marquee && overflowing) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .onSizeChanged { containerWidthPx = it.width }
        ) {
            Text(
                text = preview,
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                modifier = Modifier.offset(x = with(density) { offsetX.value.toDp() })
            )
        }
    } else {
        Text(
            text = preview,
            style = style,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { containerWidthPx = it.width }
        )
    }
}
