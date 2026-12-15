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
 * 松手落页（纯函数）：快速横甩按速度方向翻一页（左甩速度为负 → 下一页），
 * 慢拖按位移过页宽四分之一翻页，其余回当前页；结果钳在页数内。
 */
fun dockPageTarget(
    page: Int,
    dragX: Float,
    velocityX: Float,
    pageWidthPx: Float,
    pageCount: Int,
): Int {
    val target = when {
        velocityX < -DOCK_PAGE_FLING_VELOCITY_PX_S -> page + 1
        velocityX > DOCK_PAGE_FLING_VELOCITY_PX_S -> page - 1
        pageWidthPx > 0f && dragX < -pageWidthPx * 0.25f -> page + 1
        pageWidthPx > 0f && dragX > pageWidthPx * 0.25f -> page - 1
        else -> page
    }
    return dockPageClamp(target, pageCount)
}

/** 横甩翻页速度门槛（px/s）：超过即按甩的方向翻页，不看位移。 */
const val DOCK_PAGE_FLING_VELOCITY_PX_S = 800f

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
