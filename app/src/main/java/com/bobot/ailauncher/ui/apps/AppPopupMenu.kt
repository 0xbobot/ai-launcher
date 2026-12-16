@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.bobot.ailauncher.ui.apps

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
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
        // 「卸载」并排，左书签、右红色卸载，中间细分隔线，
        // 两半等宽可点；与应用中心内联菜单共用同一组件。
        val inAiPage = rememberIsAiApp(app.packageName)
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
 * 菜单底部一行（Bob 2026-12-16 提议）：左「AI 应用」标记、
 * 右「卸载」，中间细分隔线，两半等宽、触控高 52dp。左项
 * 标签恒定不随状态变字，标记状态靠书签图标表达（已标记
 * 金色实心、未标记灰色加号），左半背景同程序坞 AI 页的
 * 金色光球光晕（见 AiOrbGlow）；用户文案不提「AI 页」——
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
    val context = LocalContext.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                // 按钮背景同款光球（Bob 2026-12-16 选定 ②呼吸
                // 光球）：不换书签图标，左半背景做与程序坞 AI 页
                // 同款金色径向光晕。圆心在左半中心、圆形衰减在
                // 左半内可见，向右羽化不侵入「卸载」半（同款感
                // 修正，见 AiOrbGlow）；标记动作与目的地页靠同一
                // 团光关联。共用组件，程序坞/应用中心同口径。
                .aiOrbGlow(
                    color = AILauncherColors.current.Accent,
                    centerFraction = AI_ORB_GLOW_MENU_CENTER_FRACTION,
                    radiusFactor = AI_ORB_GLOW_MENU_RADIUS_FACTOR
                )
                .semantics { contentDescription = aiPageToggleDescription(inAiPage) }
                .clickable {
                    toggleAiApp(context, app, inAiPage)
                    onDismiss()
                }
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AiPageToggleIcon(inAiPage)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = aiPageToggleText(inAiPage),
                fontSize = AILauncherType.Callout.fontSize,
                color = AILauncherColors.current.Title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        VerticalDivider(
            modifier = Modifier.height(24.dp),
            color = AILauncherColors.current.Divider
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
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
                // 体检批D ⑨：装饰（同行文字「卸载」已表达）标装饰语义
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

/**
 * AI 应用标记图标（Bob 2026-12-16 两轮定稿）：弃金色闪光
 * （✨式、去 AI 味口径不用）；标签恒定「AI 应用」，状态靠
 * 图标——已标记金色实心书签，未标记灰色书签加号，点按切换。
 * 尺寸 22dp 与同行卸载图标对齐。Bookmark/BookmarkAdd 在
 * material-icons-extended（BOM 2024.10.01）内，CI 编译核实。
 */
@Composable
private fun AiPageToggleIcon(inAiPage: Boolean) {
    Icon(
        imageVector = if (inAiPage) Icons.Filled.Bookmark
            else Icons.Outlined.BookmarkAdd,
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
 * 概念是标记为 AI 应用，状态靠书签图标表达）。
 */
private fun aiPageToggleText(inAiPage: Boolean): String = "AI 应用"

/** 无障碍描述：说清点按动作与当前状态，同去「AI 页」口径。 */
private fun aiPageToggleDescription(inAiPage: Boolean): String =
    if (inAiPage) "取消 AI 应用标记" else "标记为 AI 应用"
