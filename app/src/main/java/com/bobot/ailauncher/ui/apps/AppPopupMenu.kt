@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.bobot.ailauncher.ui.apps

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import com.bobot.ailauncher.data.AI_MAPPING_IN
import com.bobot.ailauncher.data.AI_MAPPING_OUT
import com.bobot.ailauncher.data.AppInfo
import com.bobot.ailauncher.data.AppVerb
import com.bobot.ailauncher.data.VerbCategories
import com.bobot.ailauncher.data.verbForApp
import com.bobot.ailauncher.data.CustomCategories
import com.bobot.ailauncher.data.AiAssistPackages
import com.bobot.ailauncher.data.isAiApp
import com.bobot.ailauncher.ui.components.AppIconImage
import com.bobot.ailauncher.ui.theme.AILauncherColors
import com.bobot.ailauncher.ui.island.IslandToasts
import com.bobot.ailauncher.ui.theme.AILauncherType

/**
 * v0.39.0：Dock 长按 → 真弹窗快捷菜单（Material3 DropdownMenu）。
 * v0.40.0：应用中心长按也改用这一套（替代 bottom sheet），每行自带锚点。
 * 锚定在图标/行所在的 Box 上：DropdownMenu 自动翻转——图标在屏幕下方时
 * 弹到图标上面，图标靠上时弹到图标下方。点外部/返回即关闭。
 *
 * 内容：应用提供的系统快捷方式 + 标题行右侧的应用信息图标。
 */
@Composable
fun AppPopupMenu(
    app: AppInfo,
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shortcuts = remember(app.packageName, expanded) {
        if (expanded) loadAppShortcuts(context, app.packageName) else emptyList()
    }

    val cardWidth = dockLongPressCardWidthDp(
        shortcuts.map { it.shortLabel?.toString().orEmpty() }
    )
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        // Bob 2027-01-01 长按卡 v2：Dock 卡收窄——无快捷 184dp
        // 只露 4 个分类签、第 5 个露半个示意左滑；快捷文字长
        // 时随之撑宽（上限 280）顺势多露分类，其余左滑。
        modifier = modifier.width(cardWidth.dp),
        shape = RoundedCornerShape(20.dp),
        containerColor = AILauncherColors.current.Card,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp
    ) {
        // 头：应用图标 + 名称 + 应用信息图标（v0.39.1：应用信息收到标题行，用图标表示）
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
        ) {
            AppIconImage(
                drawable = app.icon,
                // 体检批D ⑨：装饰（同行已有应用名文字）标装饰语义
                contentDescription = null,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .semantics { invisibleToUser() }
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = app.label.toString(),
                fontSize = AILauncherType.Callout.fontSize,
                fontWeight = FontWeight.SemiBold,
                color = AILauncherColors.current.Title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            // Bob 2027-01-01 选 A：卸载收进头行垃圾桶，删底部
            // 卸载行。防误触：两图标各 40dp 独立触控框（不用
            // IconButton——它默认最小 48dp 触控会与邻居重叠），
            // 中间 8dp 死区不响应；垃圾桶淡色不抢眼，误点还有
            // 系统卸载确认页兜底。
            HeaderIconAction(
                icon = Icons.Outlined.Delete,
                description = "卸载${app.label}",
                onClick = {
                    uninstallApp(context, app)
                    onDismiss()
                }
            )
            Spacer(modifier = Modifier.width(8.dp))
            HeaderIconAction(
                icon = Icons.Outlined.Info,
                description = "应用信息",
                onClick = {
                    openAppDetailsPage(context, app.packageName)
                    onDismiss()
                }
            )
        }
        // 系统快捷方式（有才显示）
        shortcuts.forEach { s ->
            val icon = remember(s.id) { loadShortcutIcon(context, app.packageName, s.id) }
            DropdownMenuItem(
                text = {
                    Text(
                        text = s.shortLabel?.toString().orEmpty().ifBlank { "快捷方式" },
                        fontSize = AILauncherType.Callout.fontSize,
                        color = AILauncherColors.current.Title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = if (icon != null) {
                    {
                        AppIconImage(
                            drawable = icon,
                            // 体检批D ⑨：装饰（菜单项已有文字标签）标装饰语义
                            contentDescription = null,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .semantics { invisibleToUser() }
                        )
                    }
                } else null,
                onClick = {
                    launchAppShortcut(context, app.packageName, s.id)
                    onDismiss()
                },
                colors = MenuDefaults.itemColors(textColor = AILauncherColors.current.Title),
                contentPadding = MenuDefaults.DropdownMenuItemContentPadding
            )
        }
        if (shortcuts.isNotEmpty()) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = AILauncherColors.current.Divider
            )
        }
        // 分类签排收尾（卸载已收进头行垃圾桶，无底部卸载行）。
        // 横向内边距 12：184 卡内露 4 签整＋第 5 签约 8dp。
        VerbAssignRow(app = app, horizontalPaddingDp = 12)
        Spacer(modifier = Modifier.height(6.dp))
    }
}

/**
 * v0.68.53（Bob）：内联生长式快捷菜单——无头（不重复图标标题）、无 DropdownMenu，
 * 直接嵌在应用行下方的圆角卡里，像从行里长出来。
 */
@Composable
fun AppShortcutInline(
    app: AppInfo,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shortcuts = remember(app.packageName) {
        loadAppShortcuts(context, app.packageName)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // v0.68.180（Bob 纠正）：387 的单独「应用管理」行已删——不要单独一行；
        // 入口改到应用行本身最右边（见 AppRow showInfoIcon），与 Dock 标题行
        // （图标左、名字中、ⓘ 右）一致，展开时才出现。
        // 金线分隔（与行内容区分，但同一张卡）
        androidx.compose.material3.HorizontalDivider(
            modifier = Modifier.padding(horizontal = 24.dp),
            color = AILauncherColors.current.Divider
        )
        // 系统快捷方式
        shortcuts.forEach { s ->
            val icon = remember(s.id) { loadShortcutIcon(context, app.packageName, s.id) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        launchAppShortcut(context, app.packageName, s.id)
                        onDismiss()
                    }
                    .padding(horizontal = 24.dp, vertical = 10.dp)
            ) {
                if (icon != null) {
                    AppIconImage(
                        drawable = icon,
                        // 体检批D ⑨：装饰（同行已有快捷方式文字）标装饰语义
                        contentDescription = null,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .semantics { invisibleToUser() }
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                }
                Text(
                    text = s.shortLabel?.toString().orEmpty().ifBlank { "快捷方式" },
                    fontSize = AILauncherType.Callout.fontSize,
                    color = AILauncherColors.current.Title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (shortcuts.isNotEmpty()) {
            androidx.compose.material3.HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                color = AILauncherColors.current.Divider
            )
        }
        // 应用中心同宽不收窄，签排一排全露；卸载在行头垃圾桶
        // （AppRow 展开态，与 Dock 头行同形），无底部卸载行。
        VerbAssignRow(app = app, horizontalPaddingDp = 24)
        Spacer(modifier = Modifier.height(6.dp))
    }
}


/**
 * 长按卡分类签排（Bob 2026-12-27 精简）：删「归到哪一类」
 * 标题行，签本身说话；已选标签排最前（AI 与动词可多选并列
 * 其余按词表序横滑。顺序在卡打开时冻结，点签切换不关卡、
 * 签不跳位，选中态原地变色。Bob 2026-12-27：标签太重，
 * 弱化为 30dp 小签、无边框、选中只用浅底，不加「全部」选项
 * （再点已选动词即取消归类）。快捷方式统一竖排在签排上方。
 */
internal sealed interface VerbAssignItem {
    data object Ai : VerbAssignItem
    data class Verb(val verb: AppVerb) : VerbAssignItem
}

/** 已选排前（纯函数）：AI/动词多选并列在前，未选随后；不设「全部」选项。 */
internal fun verbAssignOrder(inAi: Boolean, current: AppVerb?): List<VerbAssignItem> {
    val all = listOf(VerbAssignItem.Ai) +
        AppVerb.entries.map { VerbAssignItem.Verb(it) }
    fun selected(item: VerbAssignItem): Boolean = when (item) {
        VerbAssignItem.Ai -> inAi
        is VerbAssignItem.Verb -> current == item.verb
    }
    return all.filter { selected(it) } + all.filter { !selected(it) }
}

@Composable
internal fun VerbAssignRow(app: AppInfo, horizontalPaddingDp: Int = 16) {
    val context = LocalContext.current
    val tick by VerbCategories.tick.collectAsState()
    val current = remember(app.packageName, tick) {
        verbForApp(app.packageName, app.label.toString(), VerbCategories.getOverrides(context))
    }
    val inAi = rememberIsAiApp(app.packageName)
    // 打开时冻结顺序：点签后已选集合变了也不重排，免签在手指下跳位
    val order = remember(app.packageName) { verbAssignOrder(inAi, current) }
    Row(
        modifier = Modifier
            .padding(start = horizontalPaddingDp.dp, end = horizontalPaddingDp.dp, top = 6.dp, bottom = 2.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        order.forEach { item ->
            when (item) {
                VerbAssignItem.Ai -> AssignChip(
                    label = "AI",
                    selected = inAi,
                    gold = true,
                    description = aiPageToggleDescription(inAi)
                ) { toggleAiApp(context, app, inAi) }
                is VerbAssignItem.Verb -> AssignChip(
                    label = item.verb.label,
                    selected = current == item.verb,
                    description = "归到「${item.verb.label}」"
                ) {
                    val next = if (current == item.verb) null else item.verb
                    VerbCategories.setOverride(context, app.packageName, next)
                    IslandToasts.show(
                        if (next == null) "记住了，「${app.label}」只进全部"
                        else "记住了，「${app.label}」归到「${item.verb.label}」"
                    )
                }
            }
        }
    }
}

@Composable
private fun AssignChip(
    label: String,
    selected: Boolean,
    gold: Boolean = false,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(30.dp)
            .width(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(
                when {
                    selected -> AILauncherColors.current.AccentSoft
                    else -> Color.Transparent
                }
            )
            .semantics { contentDescription = description }
            .clickable(
                interactionSource = remember {
                    androidx.compose.foundation.interaction.MutableInteractionSource()
                },
                indication = null
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = AILauncherType.Footnote.fontSize,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = when {
                selected && gold -> AILauncherColors.current.Accent
                selected -> AILauncherColors.current.Title
                gold -> AILauncherColors.current.Accent
                else -> AILauncherColors.current.Hint
            },
            maxLines = 1
        )
    }
}

/**
 * Dock 长按卡宽（Bob 2027-01-01）：无快捷 184dp 露 4 签＋半签；
 * 有快捷从 200 起、最长快捷文字每多一字撑 14dp，上限 280，
 * 分类顺势多露、其余左滑。
 */
internal fun dockLongPressCardWidthDp(shortcutLabels: List<String>): Int {
    if (shortcutLabels.isEmpty()) return 184
    val longest = shortcutLabels.maxOf { it.length }
    return (200 + maxOf(0, longest - 4) * 14).coerceAtMost(280)
}

/**
 * 头行小图标动作（垃圾桶/信息共用）：40dp 独立触控框、圆形
 * 水波纹只在本框内，不用 IconButton 的默认 48dp 最小触控，
 * 免与相邻图标触控区重叠误触（Bob 2027-01-01 防误触）。
 */
@Composable
internal fun HeaderIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .semantics { contentDescription = description }
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AILauncherColors.current.Hint,
            modifier = Modifier
                .size(20.dp)
                .semantics { invisibleToUser() }
        )
    }
}

/** 卸载：走系统卸载确认页（原流程不变），打不开给一句人话。 */
internal fun uninstallApp(context: android.content.Context, app: AppInfo) {
    try {
        val intent = Intent(
            Intent.ACTION_DELETE,
            android.net.Uri.parse("package:${app.packageName}")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
    } catch (_: Exception) {
        IslandToasts.show("这个应用卸不掉，稍后再试试吧")
    }
}

/**
 * AI 页归属（Bob 2026-12-16 程序坞分页）：长按菜单「加入 AI 页 /
 * 移出 AI 页」共用判定与切换。例外走 CustomCategories mapping
 * （"ai"/"not-ai"，不加分组定义，能力页零影响，见 AiApps）。
 */
@Composable
private fun rememberIsAiApp(packageName: String): Boolean {
    val context = LocalContext.current
    val mappingTick by CustomCategories.mappingTick.collectAsState()
    return remember(packageName, mappingTick) {
        // 与程序坞 AI 页同一判定（含助手意图自动识别），否则意图命中
        // 的应用菜单会误显「加入 AI 页」、切换方向写反。
        isAiApp(
            packageName,
            CustomCategories.getMapping(context),
            AiAssistPackages.get(context)
        )
    }
}

private fun toggleAiApp(
    context: android.content.Context,
    app: AppInfo,
    currentlyIn: Boolean
) {
    CustomCategories.setMapping(
        context,
        app.packageName,
        if (currentlyIn) AI_MAPPING_OUT else AI_MAPPING_IN
    )
    IslandToasts.show(
        if (currentlyIn) "已取消标记"
        else "已标记为 AI 应用，左滑程序坞就能看到"
    )
}

/** 无障碍描述：说清点按动作与当前状态，同去「AI 页」口径。 */
private fun aiPageToggleDescription(inAiPage: Boolean): String =
    if (inAiPage) "取消 AI 应用标记" else "标记为 AI 应用"
