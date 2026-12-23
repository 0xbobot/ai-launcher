package com.bobot.ailauncher.ui.apps

import android.content.Context
import com.bobot.ailauncher.data.AppInfo
import com.bobot.ailauncher.data.groupAppsByLetter

/**
 * 三处字母导航（应用中心竖屏、应用中心横屏、首页选择器）共用的项目表构造。
 *
 * 字母导航完全统一（Bob 2026-10-25 追问「为什么不改」）：332 只做到了块高等，
 * 行高＝块高／项目数仍不同——首页此前硬编码 31 项（房子＋分隔＋★＋分隔＋完整
 * A-Z＋分隔＋👁），应用中心则随本机应用变化。此后三处一律走本函数，项目数
 * 随本机应用严格一致，块高等后行距随之严格一致；再漂移只能是调用方传参不一，
 * 构造本身没有第二份实现可供漂移。
 *
 * 构造：房子；有 Dock 应用时★；有未读组时信封；有应用字母；有折叠组时
 * 收纳盒；有隐藏应用时👁。折叠专位在字母与隐藏之间，未读专位在字母之前，
 * 与主列表段顺序一致（未读 → A-Z → 折叠组 → 隐藏区）。
 *
 * 凝缩索引（Bob 2026-12-05 定）：分隔槽取消，视觉间隔改用槽内留白——
 * 分隔线此前占整槽高度（满配 4 槽、约 12%）且不可触摸，是字母槽高被
 * 压到 11dp、字形被裁的帮凶之一；图标与段标签形态本就可分，不再需要
 * 分隔线。静止显示的段锚点由 [railDisplaySlots] 从本表派生，触摸/回调
 * 仍以本表（精确字母）为准，调用方行为不变。
 */
internal fun buildRailItems(
    hasDock: Boolean,
    letters: List<Char>,
    hasHidden: Boolean,
    hasFold: Boolean = false,
    hasUnread: Boolean = false,
): List<RailItem> = buildList {
    add(RailItem.House)
    if (hasDock) add(RailItem.Star)
    if (hasUnread) add(RailItem.Unread)
    letters.forEach { add(RailItem.Letter(it)) }
    if (hasFold) add(RailItem.Fold)
    if (hasHidden) add(RailItem.Eye)
}

/**
 * 凝缩索引段界（Bob 2026-12-05 定）：26 字母并 7 段，静止只画段标签
 * 「A–D」…「Y–Z」，每段一个大槽、标签全尺寸不裁；触摸映射仍按精确
 * 字母（段槽内按比例落点，见 WaveRail 的 railItemIndexAt）。
 */
internal val RAIL_SEGMENT_RANGES: List<CharRange> = listOf(
    'A'..'D', 'E'..'H', 'I'..'L', 'M'..'P', 'Q'..'T', 'U'..'X', 'Y'..'Z',
)

/**
 * rail 静止显示槽：与触摸项目表（[buildRailItems]）解耦——图标槽与
 * 项目一一对应，字母按段凝缩为段槽。槽高均匀（rail 高／槽数），
 * 段槽内再按段内有应用字母数均分触摸区。
 */
internal sealed interface RailDisplaySlot {
    /** 图标槽：[itemIndex] 为项目表下标，[item] 为图标项本身。 */
    data class Icon(val itemIndex: Int, val item: RailItem) : RailDisplaySlot

    /**
     * 段槽：[label] 为段标签（「A–D」形式），[letterIndices] 为段内
     * 有应用字母在项目表中的下标（顺序即字母顺序，触摸按此均分）。
     */
    data class Segment(val label: String, val letterIndices: List<Int>) : RailDisplaySlot
}

/**
 * rail 显示模式（Bob 2026-12-05 定：按尺寸自适应、不按横竖屏）：
 * 全字母槽高装得下字形所需高度就每字母一槽完整显示，装不下切
 * 凝缩段锚点。横竖屏同一条规则，不写 orientation 分支——竖屏
 * 分辨率/显示大小调大、可用高度变小，同样自动切凝缩。
 */
internal enum class RailDisplayMode { FULL, CONDENSED }

/**
 * 全字母每槽所需高度（sp，乘系统字号倍率得 dp 门槛）。
 *
 * 来历（2026-12-05 spike 实测，证据 ~/workspace/ai-launcher/rail-spike/）：
 * 14sp 无衬线大写段落盒高字号 1.0 为 16.38dp、1.3 为 22.10dp
 * （A–Z 与 '#' 全同值，字体 ascent+descent 决定；现行绘制默认
 * 已是 trim 形态，盒高不随 lineHeight 20sp 撑高）。600 按段落
 * 完整高度 20sp 判门槛，比实际盒高保守 3.62dp，竖屏典型项目数
 * 落凝缩，Bob 真机反馈摆得下。17.4 ＝ 实测盒高 16.38 + 约 1dp
 * 安全余量，盖盒高随字号倍率超线性（1.3 时多 0.80dp）、真机
 * 字体度量差异与取整；字号 1.3 门槛 22.62dp 仍高于实测盒
 * 22.10dp。槽高等于盒高时字母完整不切已经渲染逐像素验证。
 */
internal const val RAIL_GLYPH_NEEDED_SP = 17.4f

/**
 * rail 字母绘制字号倍率（Bob 2026-12-24「字幕导航怎么又变回去了」）：
 * 导航字母是定位符号、不是正文，与系统 fontScale 解耦固定 1.0 绘制。
 * 此前字母随系统字号放大，fontScale 1.3 时字形盒 22.10dp、门槛
 * 22.62dp，竖屏 rail 高约 572dp、29 项槽高约 19.7dp 装不下，
 * 判定切凝缩段——Bob 已定竖屏尽量别收。解耦后判定与绘制同口径
 * （门槛恒 17.4dp、盒高恒 16.38dp），竖屏满配 32 项槽高约
 * 17.9dp 仍全字母且不裁字（槽高≥盒高，565/566 教训守住）；
 * 横屏槽高约 10dp 仍凝缩，段标签同固定字号不裁。
 * 四处 rail 共用 WaveRail 绘制，一处解耦四处同效。
 */
internal const val RAIL_LABEL_FONT_SCALE = 1f

/**
 * 模式判断纯函数（JVM 单测覆盖）：[availableHeightDp] 为 rail 实际
 * 可用高度实测（容器高×占比，dp），[itemCount] 为未过滤全量项目数
 * （有应用字母＋非字母图标槽，无分隔槽；搜索过滤不进项目表，
 * 不触发模式切换），[fontScale] 为系统字号倍率，[neededHeightSp]
 * 为每槽所需高度（默认 [RAIL_GLYPH_NEEDED_SP]，字形盒高+余量）。
 * 全字母槽高恰等于所需高度也算装得下（≥ 判全字母）。
 */
internal fun railDisplayMode(
    availableHeightDp: Float,
    itemCount: Int,
    fontScale: Float,
    neededHeightSp: Float = RAIL_GLYPH_NEEDED_SP,
    forceFull: Boolean = false,
): RailDisplayMode {
    // 竖屏强制全字母（Bob 2026-12-24「没有变化还是折叠的」）：660 只把
    // 字号解耦，高度假设仍错——真机显示放大后屏高约 803dp、列表容器
    // 约 692dp、rail 容器约 636dp、rail 高约 496dp，29 项槽高 17.07dp
    // 仍 < 17.4 门槛照样凝缩。竖屏不再按高度判凝缩，字号随槽高适配
    // （railLabelFontSp）保证不裁；横屏 forceFull=false 维持凝缩。
    if (forceFull) return RailDisplayMode.FULL
    if (itemCount <= 0 || availableHeightDp <= 0f) return RailDisplayMode.FULL
    val slotHeightDp = availableHeightDp / itemCount
    val neededDp = neededHeightSp * fontScale
    return if (slotHeightDp >= neededDp) {
        RailDisplayMode.FULL
    } else {
        RailDisplayMode.CONDENSED
    }
}

/**
 * 全字母标签字号随槽高适配（纯函数，JVM 单测锁）：段落盒高约
 * 1.17×字号（14sp→16.38dp 实测），字号取 (槽高−1)/1.17 夹
 * [11, 14]sp——槽高 16.5dp 时 13.2sp、盒高约 15.5dp 装得下不裁；
 * 槽高充足时回 14sp token 值。凝缩段标签槽高大，不走此适配。
 */
internal fun railLabelFontSp(slotHeightDp: Float): Float =
    if (slotHeightDp <= 0f) 14f
    else ((slotHeightDp - 1f) / 1.17f).coerceIn(11f, 14f)

/**
 * scrub 聚焦淡出（Bob 2026-12-24 借鉴参考：聚焦某字母时其他先
 * 隐藏）：距聚焦槽的槽距 → 不透明度倍率。聚焦 1、邻居 ±1 为
 * 0.55、±2 为 0.28、其余 0.10 近乎隐藏但留方位感；松手恢复。
 */
internal fun railFocusAlpha(slotDistance: Int): Float = when (kotlin.math.abs(slotDistance)) {
    0 -> 1f
    1 -> 0.55f
    2 -> 0.28f
    else -> 0.10f
}

/**
 * scrub 聚焦居中偏移（纯函数）：整列平移使聚焦槽中心对准 rail
 * 垂直中心，聚焦字始终在中间（Bob 2026-12-24）；松手偏移回 0。
 */
internal fun railFocusOffsetPx(
    activeSlotCenterY: Float,
    railTopPx: Float,
    railHeightPx: Float,
): Float = (railTopPx + railHeightPx / 2f) - activeSlotCenterY

/**
 * 项目表 → 显示槽（纯函数，JVM 单测覆盖见 RailItemsTest）。
 *
 * 规则（Bob 2026-12-05 条款 + 合理选择，收据注明）：
 * - 图标项（房子/★/信封/收纳盒/👁）各自成槽，顺序不变；
 * - [RailDisplayMode.FULL]：每字母一槽，标签为字母本身，触摸逐字母直达；
 * - [RailDisplayMode.CONDENSED]：连续字母块按 [RAIL_SEGMENT_RANGES]
 *   切段，段内无有应用字母时不占槽（与「只显示有应用的字母」同
 *   口径，空段锚点点了也无处落）；'#' 并入末段 Y–Z（段槽底部落点
 *   即 '#'，标签仍「Y–Z」）；整段只有 '#' 时标签为「#」；
 * - 段界外异常字符兜底单列一槽，标签为字符本身，不丢字母。
 */
internal fun railDisplaySlots(
    items: List<RailItem>,
    mode: RailDisplayMode = RailDisplayMode.CONDENSED,
): List<RailDisplaySlot> {
    if (mode == RailDisplayMode.FULL) {
        return items.mapIndexed { i, item ->
            when (item) {
                is RailItem.Letter ->
                    RailDisplaySlot.Segment(item.char.toString(), listOf(i))
                else -> RailDisplaySlot.Icon(i, item)
            }
        }
    }
    val slots = mutableListOf<RailDisplaySlot>()
    var i = 0
    while (i < items.size) {
        val item = items[i]
        if (item !is RailItem.Letter) {
            slots += RailDisplaySlot.Icon(i, item)
            i++
            continue
        }
        // 收集连续字母块（下标 to 字母），整块按段界切分
        val block = mutableListOf<Pair<Int, Char>>()
        while (i < items.size && items[i] is RailItem.Letter) {
            block += i to (items[i] as RailItem.Letter).char
            i++
        }
        val covered = mutableSetOf<Int>()
        for (range in RAIL_SEGMENT_RANGES) {
            val inRange = block.filter { (_, c) -> c in range }
            val hashes = if (range == RAIL_SEGMENT_RANGES.last()) {
                block.filter { (_, c) -> c == '#' }
            } else {
                emptyList()
            }
            val seg = inRange + hashes
            if (seg.isEmpty()) continue
            seg.forEach { covered += it.first }
            val label = if (inRange.isEmpty()) "#" else "${range.first}–${range.last}"
            slots += RailDisplaySlot.Segment(label, seg.map { it.first })
        }
        block.filter { it.first !in covered }.forEach { (idx, c) ->
            slots += RailDisplaySlot.Segment(c.toString(), listOf(idx))
        }
    }
    return slots
}

/**
 * 与应用中心 azGroups 同口径的字母集：AppCatalog.visibleApps（去本应用、去隐藏、
 * Collator(CHINA) 排序）按拼音首字母分组，'#' 排最后。首页选择器 letters 取此，
 * 与应用中心 letters 同源；此前首页硬编码完整 A-Z 时，选一个应用中心没有的
 * 字母会落到应用中心的前后最近字母兜底，统一后该兜底不再被 picker 触发。
 *
 * 直接复用 [groupAppsByLetter]（与 azGroups 同一个分组实现）只取字母——
 * 此前这里另写一份建表＋排序，与 azGroups 逐字重复，改一处漏一处。
 */
internal fun railLettersFromVisibleApps(
    visibleApps: List<AppInfo>,
    context: Context,
): List<Char> =
    groupAppsByLetter(visibleApps) { app -> groupKey(app.label) { c -> pinyinInitialWithDict(context, c) } }
        .map { it.first }
