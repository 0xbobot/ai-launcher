@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.bobot.ailauncher.ui.apps

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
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

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        // 最小宽 216（627 曾抬到 256，Bob 真机嫌太宽不精致）：
        // 底部左项标签恒定「AI 应用」四字，每半内容在字体放大
        // 1.3 时图标 22 + 间距 8 + 文字约 59 + 两侧内边距 16
        // ≈ 105，半宽 108 刚好装下不截断；标题行/快捷方式行
        // 更宽时由它们定宽，底部行不再撑宽菜单。
        modifier = modifier.widthIn(min = 216.dp, max = 300.dp),
        shape = RoundedCornerShape(20.dp),
        containerColor = AILauncherColors.current.Card,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp
    ) {
        // 头：应用图标 + 名称 + 应用信息图标（v0.39.1：应用信息收到标题行，用图标表示）
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
        ) {
            AppIconImage(
                drawable = app.icon,
                // 体检批D ⑨：装饰（同行已有应用名文字）标装饰语义
                contentDescription = null,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .semantics { invisibleToUser() }
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = app.label.toString(),
                fontSize = AILauncherType.Callout.fontSize,
                fontWeight = FontWeight.SemiBold,
                color = AILauncherColors.current.Title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    openAppDetailsPage(context, app.packageName)
                    onDismiss()
                },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = "应用信息",
                    tint = AILauncherColors.current.Hint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        if (shortcuts.isNotEmpty()) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = AILauncherColors.current.Divider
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
        // 底部一行（Bob 2026-12-16 提议）：「AI 应用」标记与
        // 「卸载」并排，左灯泡、右红色卸载，中间细分隔线，
        // 两半等宽可点；与应用中心内联菜单共用同一组件。
        val inAiPage = rememberIsAiApp(app.packageName)
        VerbAssignRow(app = app, onDismiss = onDismiss)
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = AILauncherColors.current.Divider
        )
        AppMenuBottomActions(
            app = app,
            inAiPage = inAiPage,
            onDismiss = onDismiss,
            // DropdownMenu 内容按固有宽测量，给定宽 216 保证两半
            // 等宽各 108，不被 weight 撑到菜单上限 300。
            modifier = Modifier.width(216.dp)
        )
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
                    .padding(horizontal = 24.dp, vertical = 16.dp)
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
        // 底部一行（Bob 2026-12-16 提议）：与程序坞长按菜单共用
        // 同一组件——「AI 应用」标记与「卸载」并排两半等宽。
        val inAiPage = rememberIsAiApp(app.packageName)
        VerbAssignRow(app = app, onDismiss = onDismiss)
        androidx.compose.material3.HorizontalDivider(
            modifier = Modifier.padding(horizontal = 24.dp),
            color = AILauncherColors.current.Divider
        )
        AppMenuBottomActions(
            app = app,
            inAiPage = inAiPage,
            onDismiss = onDismiss
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}


/**
 * 动词归类修正（Bob 2026-12-26 A）：长按菜单原地选词，
 * 当前归类金底，选「只进全部」不再硬塞；改一次记住。
 * 横滑一排小圆签与应用中心圆签同形，左缘与菜单内容 16dp 对齐。
 */
@Composable
internal fun VerbAssignRow(app: AppInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val tick by VerbCategories.tick.collectAsState()
    val current = remember(app.packageName, tick) {
        verbForApp(app.packageName, app.label.toString(), VerbCategories.getOverrides(context))
    }
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)) {
        Text(
            text = "归到哪一类？AI 也在这里标记",
            fontSize = AILauncherType.Footnote.fontSize,
            color = AILauncherColors.current.Hint,
            maxLines = 1
        )
        Row(
            modifier = Modifier
                .padding(top = 8.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // AI 标记并入分类签排（Bob 2026-12-27）：首位金底方签，
            // 与底部 AI 签同设计；点按切换标记，不再底部单独一行。
            val inAi = rememberIsAiApp(app.packageName)
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (inAi) AILauncherColors.current.Title
                        else AILauncherColors.current.Accent
                    )
                    .semantics { contentDescription = aiPageToggleDescription(inAi) }
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) {
                        toggleAiApp(context, app, inAi)
                        onDismiss()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "AI",
                    fontSize = AILauncherType.Callout.fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = if (inAi) AILauncherColors.current.Accent else Color.White,
                    maxLines = 1
                )
            }
            AppVerb.entries.forEach { verb ->
                val selected = current == verb
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (selected) AILauncherColors.current.Title
                            else AILauncherColors.current.Card
                        )
                        .border(
                            1.dp,
                            if (selected) AILauncherColors.current.Title
                            else AILauncherColors.current.Divider,
                            RoundedCornerShape(11.dp)
                        )
                        .semantics { contentDescription = "归到「${verb.label}」" }
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null
                        ) {
                            VerbCategories.setOverride(context, app.packageName, verb)
                            IslandToasts.show("记住了，「${app.label}」归到「${verb.label}」")
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = verb.label,
                        fontSize = AILauncherType.Callout.fontSize,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) Color.White else AILauncherColors.current.Title,
                        maxLines = 1
                    )
                }
            }
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(50))
                    .background(AILauncherColors.current.Card)
                    .border(1.dp, AILauncherColors.current.Divider, RoundedCornerShape(50))
                    .semantics { contentDescription = "只进全部应用" }
                    .clickable {
                        VerbCategories.setOverride(context, app.packageName, null)
                        IslandToasts.show("记住了，「${app.label}」只进全部")
                        onDismiss()
                    }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "只进全部",
                    fontSize = AILauncherType.Callout.fontSize,
                    color = AILauncherColors.current.Title,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * 菜单底部一行（Bob 2026-12-16 提议）：左「AI 应用」标记、
 * 右「卸载」，中间细分隔线，两半等宽、触控高 52dp。左项
 * 标签恒定不随状态变字，标记状态靠灯泡图标表达（已标记
 * 金色点亮、未标记灰色描边，与程序坞 AI 应用页底部点亮的
 * 灯泡同形）；用户文案不提「AI 页」——
 * 用户不需要懂那是什么，标记了左滑程序坞自然能看到。
 * 程序坞长按
 * 菜单与应用中心内联菜单（竖屏/横屏全部入口）共用这一份，
 * 不许一处一行、一处旧两行。行为不变：标记切换走原逻辑+toast，
 * 卸载走系统卸载确认。
 */
@Composable
private fun AppMenuBottomActions(
    app: AppInfo,
    inAiPage: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    // AI 标记已并入上方分类签排首位（Bob 2026-12-27），
    // 底部只剩卸载一行，不再两半。
    val context = LocalContext.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable {
                uninstallApp(context, app)
                onDismiss()
            }
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Delete,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier
                .size(22.dp)
                .semantics { invisibleToUser() }
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "卸载",
            fontSize = AILauncherType.Callout.fontSize,
            color = MaterialTheme.colorScheme.error,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 卸载：走系统卸载确认页（原流程不变），打不开给一句人话。 */
private fun uninstallApp(context: android.content.Context, app: AppInfo) {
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

/** 菜单灯泡是否点亮（纯函数）：已标记点亮、未标记描边。 */
fun aiMarkBulbLit(inAiPage: Boolean): Boolean = inAiPage

/**
 * AI 应用标记图标（Bob 2026-12-17 定版）：与程序坞 AI 应用页
 * 底部点亮的灯泡同形——已标记金色点亮，未标记灰色描边，
 * 点按切换；标签恒定「AI 应用」。尺寸 22dp 与同行卸载图标
 * 对齐。Lightbulb 在 material-icons-extended 内，CI 核实。
 */
@Composable
private fun AiPageToggleIcon(inAiPage: Boolean) {
    Icon(
        imageVector = if (aiMarkBulbLit(inAiPage)) Icons.Filled.Lightbulb
            else Icons.Outlined.Lightbulb,
        contentDescription = null,
        tint = if (inAiPage) AILauncherColors.current.Accent
            else AILauncherColors.current.Hint,
        modifier = Modifier
            .size(22.dp)
            .semantics { invisibleToUser() }
    )
}

/**
 * AI 应用标记行文案：标签恒定名词「AI 应用」，不随状态变字
 * （Bob 2026-12-16：「不要叫 AI 页，用户也不知道是什么」——
 * 概念是标记为 AI 应用，状态靠灯泡图标表达）。
 */
private fun aiPageToggleText(inAiPage: Boolean): String = "AI 应用"

/** 无障碍描述：说清点按动作与当前状态，同去「AI 页」口径。 */
private fun aiPageToggleDescription(inAiPage: Boolean): String =
    if (inAiPage) "取消 AI 应用标记" else "标记为 AI 应用"
