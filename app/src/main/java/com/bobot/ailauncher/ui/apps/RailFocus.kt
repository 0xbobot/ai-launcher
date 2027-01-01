package com.bobot.ailauncher.ui.apps

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bobot.ailauncher.data.AppInfo
import com.bobot.ailauncher.ui.components.AppIconImage
import com.bobot.ailauncher.ui.theme.AILauncherColors
import com.bobot.ailauncher.ui.theme.AILauncherType
import com.bobot.ailauncher.ui.theme.pageTextureBackground
import kotlin.math.abs

/**
 * 字母导航安静版（Bob 2027-01-01 学 Niagara）：反馈只在手指旁。
 * - 删中央气泡、整列避让/中心锚定/非聚焦淡出，只动当前 ±2 共 5 个槽；
 * - 上下滑动列表时无关元素（轨迹/分类签/搜索）弱化到 20%；
 * - 按住点选字母时只显示选中字母应用、落在中上约 30% 处，其他全隐藏；
 * - 松手各元素 180ms 回显，与字母回弹同一条时间线。
 * 四表面（应用中心竖/横、首页选择器竖/横）共用本文件参数与覆盖层。
 */
internal const val RAIL_QUIET_RELEASE_MS = 180
internal const val RAIL_CHROME_SCROLL_ALPHA = 0.2f
internal const val RAIL_FOCUS_TOP_FRACTION = 0.30f

/** 当前槽内移（dp）：当前 10、±1 为 4、±2 为 1，其余静止。纯函数单测锁。 */
internal fun railQuietOffsetDp(slotIndex: Int, focusSlot: Int): Float {
    if (focusSlot < 0) return 0f
    return when (abs(slotIndex - focusSlot)) {
        0 -> 10f
        1 -> 4f
        2 -> 1f
        else -> 0f
    }
}

/** 当前槽原位略放大：当前 1.3、±1 为 1.1，其余 1。纯函数单测锁。 */
internal fun railQuietScale(slotIndex: Int, focusSlot: Int): Float {
    if (focusSlot < 0) return 1f
    return when (abs(slotIndex - focusSlot)) {
        0 -> 1.3f
        1 -> 1.1f
        else -> 1f
    }
}

/** 无关元素透明度：按住 rail 全隐藏，滑动列表弱化 20%，常态全显。 */
internal fun railChromeAlpha(scrolling: Boolean, railPressed: Boolean): Float =
    when {
        railPressed -> 0f
        scrolling -> RAIL_CHROME_SCROLL_ALPHA
        else -> 1f
    }

/** 快滑震动节流：距上次震动不足 70ms 不连震。 */
internal fun railShouldTick(nowMs: Long, lastTickMs: Long): Boolean =
    lastTickMs == 0L || nowMs - lastTickMs >= 70L

/** 聚焦覆盖层内容：标题（字母/组名）＋该组应用。 */
internal data class RailFocusContent(val title: String, val apps: List<AppInfo>)

/**
 * 按住项 → 只显示的那一组。空字母落最近有应用组（与列表落点
 * resolveLetterAnchor 同口径，标题报实际组）；房子无组返回 null
 * （上拉回首页手势不进聚焦层）。纯函数单测锁。
 */
internal fun railFocusContent(
    item: RailItem?,
    azGroups: List<Pair<Char, List<AppInfo>>>,
    dockApps: List<AppInfo>,
    unreadApps: List<AppInfo>,
    foldApps: List<AppInfo>,
    hiddenApps: List<AppInfo>,
    hiddenUnlocked: Boolean,
): RailFocusContent? = when (item) {
    null, RailItem.House -> null
    RailItem.Star -> RailFocusContent("常用应用", dockApps)
    RailItem.Unread -> RailFocusContent("未读", unreadApps)
    RailItem.Fold -> RailFocusContent("不常用", foldApps)
    RailItem.Eye -> if (hiddenUnlocked) RailFocusContent("已隐藏", hiddenApps) else null
    is RailItem.Letter -> {
        val byLetter = azGroups.toMap()
        val resolved = if (item.char == '#') {
            if (byLetter.containsKey('#')) '#' else null
        } else {
            resolveLetterAnchor(item.char, byLetter.keys.associateWith { 0 })
        }
        resolved?.let { RailFocusContent(it.toString(), byLetter[it].orEmpty()) }
    }
}

/** 首页选择器按住态 → 聚焦项（与应用中心 rail 同一聚焦层）。 */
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

/** 无关元素透明度动画：180ms 与字母回弹同步；减动态贴合。 */
@Composable
internal fun rememberRailChromeAlpha(
    scrolling: Boolean,
    railPressed: Boolean,
    reduceMotion: Boolean,
): Float {
    val alpha by animateFloatAsState(
        targetValue = railChromeAlpha(scrolling, railPressed),
        animationSpec = tween(if (reduceMotion) 0 else RAIL_QUIET_RELEASE_MS),
        label = "railChromeAlpha",
    )
    return alpha
}

/**
 * 聚焦覆盖层：按住时盖住列表区（rail 在其上层），只留选中组应用，
 * 组顶落在容器中上约 30% 处对齐视线；松手 180ms 淡出、内容保留到
 * 淡完不闪空。竖屏行式、横屏网格，与各自列表形态一致。
 */
@Composable
internal fun RailFocusOverlay(
    content: RailFocusContent?,
    isLandscape: Boolean,
    reduceMotion: Boolean,
    onLaunch: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    var lastContent by remember { mutableStateOf<RailFocusContent?>(null) }
    if (content != null) lastContent = content
    val shown = content ?: lastContent
    val alpha by animateFloatAsState(
        targetValue = if (content != null) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else RAIL_QUIET_RELEASE_MS),
        label = "railFocusOverlay",
    )
    if (shown == null || alpha <= 0.01f) return
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha }
            .pageTextureBackground(alpha = 1f, bottomLift = true)
            // 实底覆盖层吞点按，不透传到下层列表行（行自身 clickable 优先）
            .clickable(
                indication = null,
                interactionSource = remember {
                    androidx.compose.foundation.interaction.MutableInteractionSource()
                }
            ) {}
            .testTag("rail_focus_overlay")
    ) {
        val topPad = maxHeight * RAIL_FOCUS_TOP_FRACTION
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topPad, start = 24.dp, end = 64.dp)
        ) {
            Text(
                text = shown.title,
                fontSize = AILauncherType.Title.fontSize,
                fontWeight = FontWeight.SemiBold,
                color = AILauncherColors.current.AccentDeep,
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (isLandscape) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    shown.apps.forEach { app ->
                        item(key = app.packageName) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onLaunch(app) }
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                            ) {
                                AppIconImage(
                                    drawable = app.icon,
                                    contentDescription = app.label.toString(),
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = app.label.toString(),
                                    fontSize = AILauncherType.Footnote.fontSize,
                                    color = AILauncherColors.current.Title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    shown.apps.forEach { app ->
                        item(key = app.packageName) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onLaunch(app) }
                                    .padding(vertical = 8.dp, horizontal = 8.dp)
                            ) {
                                AppIconImage(
                                    drawable = app.icon,
                                    contentDescription = app.label.toString(),
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = app.label.toString(),
                                    fontSize = AILauncherType.BodyLarge.fontSize,
                                    color = AILauncherColors.current.Title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
