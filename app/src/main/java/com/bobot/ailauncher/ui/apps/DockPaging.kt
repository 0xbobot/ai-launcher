package com.bobot.ailauncher.ui.apps

/**
 * 程序坞分页纯逻辑（Bob 2026-12-16 拍板：把手变指示器，左滑翻到 AI 应用页）。
 *
 * 分页模型：第 1 页智能应用（现有智能排序原样），其后 AI 应用页；
 * D1 每页 4 个、D2 每页 10 个，AI 应用超过一页容量就续下一页。
 * 左滑 = 下一页（「多」）、右滑 = 上一页，合全局手势签名。
 * 竖屏底部程序坞与横屏右侧竖列同一套（横竖交互一致）。
 * 没有 AI 应用时不分页（只有智能页，把手保持原单条）。
 *
 * 全部纯函数，JVM 单测锁死（DockPagingTest）。
 */

/** 每页容量：D1 一行 4 个，D2 网格 10 个。 */
fun dockPageCapacity(isD2: Boolean): Int = if (isD2) 10 else 4

/** 总页数：智能页 1 + AI 页 ceil(aiCount / capacity)；无 AI 应用只有 1 页。 */
fun dockPageCount(aiCount: Int, capacity: Int): Int {
    if (aiCount <= 0 || capacity <= 0) return 1
    return 1 + (aiCount + capacity - 1) / capacity
}

/** 第 [page] 页（0 = 智能页）装的 AI 应用下标区间 [start, end)；智能页为空区间。 */
fun dockAiPageRange(page: Int, aiCount: Int, capacity: Int): IntRange {
    if (page <= 0 || aiCount <= 0 || capacity <= 0) return IntRange.EMPTY
    val start = (page - 1) * capacity
    if (start >= aiCount) return IntRange.EMPTY
    return start until minOf(start + capacity, aiCount)
}

/** 页下标钳制：档位切换/应用增删后页数变少时落回最后一页。 */
fun dockPageClamp(page: Int, pageCount: Int): Int =
    page.coerceIn(0, (pageCount - 1).coerceAtLeast(0))

/**
 * 松手落页（纯函数，Bob 2026-12-17 真机录屏：左右滑灵敏度不够、
 * 有时候滑不过去）：轻扫按速度方向翻一页（左甩速度为负 → 下一
 * 页），慢拖按位移过门槛翻页——门槛取页宽六分之一与固定
 * [maxDragThresholdPx]（渲染层传 48dp）的小者，其余回当前页；
 * 结果钳在页数内。旧口径速度 800px/s、位移页宽四分之一，
 * D1 四页时多次滑动才翻页/回弹，故双降。
 */
fun dockPageTarget(
    page: Int,
    dragX: Float,
    velocityX: Float,
    pageWidthPx: Float,
    pageCount: Int,
    maxDragThresholdPx: Float = Float.MAX_VALUE,
): Int {
    val dragThreshold = if (pageWidthPx > 0f) {
        minOf(pageWidthPx / 6f, maxDragThresholdPx)
    } else {
        Float.MAX_VALUE
    }
    val target = when {
        velocityX < -DOCK_PAGE_FLING_VELOCITY_PX_S -> page + 1
        velocityX > DOCK_PAGE_FLING_VELOCITY_PX_S -> page - 1
        dragX < -dragThreshold -> page + 1
        dragX > dragThreshold -> page - 1
        else -> page
    }
    return dockPageClamp(target, pageCount)
}

/** 横甩翻页速度门槛（px/s）：超过即按甩的方向翻页，不看位移。 */
const val DOCK_PAGE_FLING_VELOCITY_PX_S = 400f

/**
 * 轴向锁定（纯函数，2026-12-17 灵敏度修正）：横向更早认领——
 * 横向位移过 [horizontalSlopPx]（渲染层 8dp）且不弱于纵向即锁
 * 横向翻页，斜滑不被纵向换档吃掉；纵向仍须过
 * [verticalSlopPx]（12dp）且占优才锁换档，上下滑与图标点按/
 * 长按不误伤。返回 0 未定 / 1 纵向 / 2 横向。
 */
fun dockAxisLock(
    absX: Float,
    absY: Float,
    horizontalSlopPx: Float,
    verticalSlopPx: Float,
): Int = when {
    absX > horizontalSlopPx && absX >= absY -> 2
    absY > verticalSlopPx && absY > absX -> 1
    else -> 0
}

/**
 * 跟手位移的边缘阻力（纯函数）：内容平移 [rawOffsetPx] 超出
 * [-(pageCount-1)*pageWidth, 0] 时，超出部分只跟手 35%，
 * 读作「到头了」而不是硬停。
 */
fun dockPagerResistedOffset(
    rawOffsetPx: Float,
    pageWidthPx: Float,
    pageCount: Int,
): Float {
    if (pageWidthPx <= 0f || pageCount <= 1) return rawOffsetPx * DOCK_PAGE_EDGE_RESISTANCE
    val min = -(pageCount - 1) * pageWidthPx
    return when {
        rawOffsetPx > 0f -> rawOffsetPx * DOCK_PAGE_EDGE_RESISTANCE
        rawOffsetPx < min -> min + (rawOffsetPx - min) * DOCK_PAGE_EDGE_RESISTANCE
        else -> rawOffsetPx
    }
}

/** 边缘跟手系数：超出首/末页的位移只走 35%。 */
const val DOCK_PAGE_EDGE_RESISTANCE = 0.35f

/** 指示器一段的状态（纯函数产物，渲染层按此画长短与颜色）。 */
data class DockIndicatorSegment(
    /** 是否 AI 页段（金色）；智能页段深色。 */
    val isAi: Boolean,
    /** 是否当前页段（长段点亮）；其余短段。 */
    val isCurrent: Boolean,
)

/**
 * 指示器段模型：段数 = 页数，第 0 段智能页、其余 AI 页；
 * 当前页段长、其余短（渲染层动画过渡）。
 */
fun dockIndicatorSegments(pageCount: Int, currentPage: Int): List<DockIndicatorSegment> {
    val count = pageCount.coerceAtLeast(1)
    val current = dockPageClamp(currentPage, count)
    return (0 until count).map { i ->
        DockIndicatorSegment(isAi = i > 0, isCurrent = i == current)
    }
}

/**
 * 跟手进度推导的「显示页」：指示器在拖动过半时先切段，
 * 不等松手吸附（与内容位置同源）。
 */
fun dockDisplayPage(offsetPx: Float, pageWidthPx: Float, pageCount: Int): Int {
    if (pageWidthPx <= 0f) return 0
    val raw = -offsetPx / pageWidthPx
    val rounded = kotlin.math.floor(raw + 0.5f).toInt()
    return dockPageClamp(rounded, pageCount)
}

/** AI 页身份进度 0..1：智能页 0、翻到 AI 页起 1，拖动中按位移插值（暖 tint 用）。 */
fun dockAiProgress(offsetPx: Float, pageWidthPx: Float): Float {
    if (pageWidthPx <= 0f) return 0f
    return (-offsetPx / pageWidthPx).coerceIn(0f, 1f)
}

/**
 * 单页内容横移（纯函数）：第 [pageIndex] 页相对面板左缘的偏移——
 * 当前页在 0、下一页在 +页宽、上一页在 −页宽，跟手位移叠加。
 * 渲染层各页绝对偏移叠放（不用 Row 横排）：Row 子项按剩余宽度
 * 测量，第一页占满页宽后其余页宽度被钳到 0，AI 页整页空白
 * （619 真机 bug，Bob 录屏实证）。
 */
fun dockPageContentOffsetPx(
    pageIndex: Int,
    currentPage: Int,
    pageWidthPx: Float,
    dragDeltaPx: Float,
): Float = (pageIndex - currentPage) * pageWidthPx + dragDeltaPx

/**
 * 竖屏分页内容区定高（dp，纯函数）：D1 图标行 56 + 上下内边距 32
 * = 88；D2 网格两行 46×2 + 行距 8 + 上下内边距 32 = 132。
 * 定高而非随内容测量：档位 AnimatedContent 尺寸动画期间内容按
 * 动画高测量，高度预算短一截时图标行按剩余高度逐行钳制——
 * D2 第二行、D1 图标被纵向压扁（619 真机 bug）。定高后每行
 * 拿到完整高度预算，面板形变只裁切不压扁。横屏竖列高度走
 * 面板形变动画，不用此值。
 */
fun dockPagerContentHeightDp(isD2: Boolean): Float = if (isD2) 132f else 88f

/**
 * 竖屏程序坞上下构成（dp，Bob 2026-12-16 真机截图：Dock 内部
 * 上下空间不对称、上面像加高了，要求不要加高）。
 *
 * 改前量测：把手带预算 20（上 8 + 条 4 + 下 8），但有 AI 页时
 * 把手行里还有「✦AI」标识（图标 12 + 文字行高约 15），把手盒
 * 随内容长高到约 31，面板总高被撑过档位定高、图标组被整体
 * 下推——组顶距玻璃顶约 47、组底距玻璃底 28，上面明显加高。
 * 即使按预算 20 算也是组顶 36 / 组底 28，差 8 不对称。
 *
 * 改后：把手带定高 [DOCK_HANDLE_BAND_HEIGHT_DP]（指示器与 AI
 * 标识在带内居中叠放，内容再高也不许撑高布局），内容区底部
 * 内边距配平到 [DOCK_CONTENT_BOTTOM_PAD_DP]。图标组上下边距
 * 同为 32（把手带 16 + 组内上边距 16 / 组内下边距 16 +
 * 底部内边距 16），玻璃总高与改前预算一致（D1 120 / D2 164，
 * 加玻璃外底边距 16 后 136 / 180，不超过档位定高 136 / 184），
 * 程序坞总高不涨。横屏竖列上下内边距本就各
 * [DOCK_LANDSCAPE_VERTICAL_PAD_DP] 对称，指示器叠在上边距里
 * 不占布局高，一字不改数值、只收口到常量锁对账。
 */
const val DOCK_HANDLE_BAND_HEIGHT_DP = 16f
const val DOCK_CONTENT_BOTTOM_PAD_DP = 16f
const val DOCK_ICON_GROUP_VERTICAL_PAD_DP = 16f
const val DOCK_LANDSCAPE_VERTICAL_PAD_DP = 20f

/** 竖屏图标组距玻璃顶/底的边距（dp）：两档同为 32 / 32 对称。 */
fun dockPortraitIconGroupMarginsDp(): Pair<Float, Float> =
    (DOCK_HANDLE_BAND_HEIGHT_DP + DOCK_ICON_GROUP_VERTICAL_PAD_DP) to
        (DOCK_ICON_GROUP_VERTICAL_PAD_DP + DOCK_CONTENT_BOTTOM_PAD_DP)

/** 竖屏玻璃面板高（dp）：把手带 + 分页内容区定高 + 底部内边距。 */
fun dockGlassHeightDp(isD2: Boolean): Float =
    DOCK_HANDLE_BAND_HEIGHT_DP + dockPagerContentHeightDp(isD2) +
        DOCK_CONTENT_BOTTOM_PAD_DP

/**
 * AI 页均衡分行（纯函数，Bob 2026-12-16 拍板：只均衡居中，
 * 图标不放大）：[count] 个应用按每行至多 [maxCols] 个分行，
 * 行数 = ceil(count / maxCols)，各行个数尽量均分（差至多 1，
 * 多的一行在上），消灭 5+1 式孤悬末行。竖屏 D2 maxCols=5
 * （6→3+3、7→4+3、9→5+4），横屏竖列 D2 maxCols=2
 * （6→2+2+2 三行），D1 竖屏 maxCols=4 单行、横屏 maxCols=1
 * 单列。渲染层整组居中，图标尺寸恒定与智能页一致。
 * 返回每行个数；count≤0 返回空表。
 */
fun dockBalancedRowSizes(count: Int, maxCols: Int): List<Int> {
    if (count <= 0) return emptyList()
    if (maxCols <= 0) return listOf(count)
    val rows = (count + maxCols - 1) / maxCols
    val base = count / rows
    val extra = count % rows
    return List(rows) { i -> if (i < extra) base + 1 else base }
}

/**
 * 程序坞长按菜单的唯一目标（Bob 2026-12-16 真机截图：AI 页长按
 * 豆包同时弹出两个菜单）。
 *
 * 根因：同一应用可同时在智能页与 AI 页（不去重），分页各页绝对
 * 偏移叠放、同时组合；旧状态只记应用，每个图标实例都渲染一份
 * 菜单且都判 expanded，锚点不同便叠出两个。档位 AnimatedContent
 * 过渡期 D1/D2 两份内容同理。
 *
 * 修法：状态带出现位置——包名 + 页号 + 档位，全程序坞只有一个
 * 目标，只有与目标完全一致的那一个图标实例展开菜单；翻页/换档
 * 时渲染层清掉目标，不残留、不串页。
 */
data class DockPopupTarget(
    val packageName: String,
    val pageIndex: Int,
    val isD2: Boolean,
)

/** 某个图标实例是否就是长按菜单目标（页号与档位都对上才展开）。 */
fun dockPopupMatches(target: DockPopupTarget?, pageIndex: Int, isD2: Boolean): Boolean =
    target != null && target.pageIndex == pageIndex && target.isD2 == isD2

/**
 * 灯泡页两个 tab（Bob 2026-12-17 定版）：顺序与程序坞空间顺序
 * 一致——左「常用应用」（智能页）、右「AI 应用」（左滑到达），
 * 段滑动方向与翻页方向一致。
 */
enum class BulbSheetTab { COMMON, AI }

/** 灯泡点击来源：智能页洞察灯泡 / AI 应用页点亮灯泡。 */
enum class BulbSheetSource { INSIGHT, AI_PAGE }

/**
 * 来源默认 tab（纯函数）：洞察灯泡进停左段「常用应用」，AI 页
 * 灯泡进停右段「AI 应用」；每次进入按来源定，不记上次切换。
 * AI tab 不存在时（出现条件不成立）一律停常用应用。
 */
fun bulbSheetInitialTab(source: BulbSheetSource, aiTabVisible: Boolean): BulbSheetTab =
    if (source == BulbSheetSource.AI_PAGE && aiTabVisible) BulbSheetTab.AI
    else BulbSheetTab.COMMON

/**
 * 洞察 seenTail 消费判定（纯函数）：只在洞察内容真正被看到时
 * 消费——当前停在「常用应用」且有未读洞察。只看 AI 说明不
 * 消费，红点留着；切到常用应用那一刻才消费。
 */
fun bulbSheetShouldConsumeInsight(tab: BulbSheetTab, insightUnread: Boolean): Boolean =
    tab == BulbSheetTab.COMMON && insightUnread

/** tab 上洞察红点（纯函数）：有未读洞察且当前不在常用应用。 */
fun bulbSheetInsightDotVisible(tab: BulbSheetTab, insightUnread: Boolean): Boolean =
    tab != BulbSheetTab.COMMON && insightUnread
