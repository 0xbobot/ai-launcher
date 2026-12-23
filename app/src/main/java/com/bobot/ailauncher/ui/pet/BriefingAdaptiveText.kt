package com.bobot.ailauncher.ui.pet

import com.bobot.ailauncher.ui.glass.GlassPolicy

/**
 * 简报区自适应字色决策（Bob 2026-10-25 21:17 拍板：自适应字色、去纱）。
 *
 * 原则：简报区不再靠罩纱保可读性，改靠字色自适应（351 起罩纱彻底删除，
 * 含回退路径）。决策是纯函数（无 Android 依赖，可单测）；字色映射在
 * 调用方（PetZone）做，Compose Color 不进本文件。本函数的 FALLBACK_SCRIM
 * 只是“无档严格达标”的决策信号，不直接对应任何纱层——渲染层按带数据
 * 有无把它映射到均值下对比度更高档（带非空）或上次档（无带数据）。
 *
 * 亮度只看简报区那一带：调用方把 PetZone 高度对应的顶部带传进来，不用
 * 整张壁纸平均（整张平均会被画面下部的大面积区域带偏）；且取样只看
 * 字实际所在的左 40% 横向范围（见 GlassPolicy.BRIEFING_TEXT_RIGHT_FRAC），
 * 字区外的深色块不许带偏均值（2026-10-25 23:14 白字案根因）。
 *
 * 迟滞带说明：两个字色档的严格达标区是不连通的——白字要求背景均值亮度
 * ≤ 约 0.157（对比度 4.5），墨字要求 ≥ 约 0.234，中间是天然死区；再加
 * 一级宽松保持阈值（已选档在对比度 3.5 以上就保持），形成施密特触发器：
 * 亮度在阈值附近徘徊时，决策只会在“当前档”和“回退信号”之间稳态切换，
 * 绝不来回翻色。死区内无历史时直接回退信号，不猜字色。
 *
 * 2026-12-22 修订（Bob 拍板方案 A）：上面整套带亮度决策的前提是能读到
 * 壁纸像素，但 Android 14 起读壁纸必抛 SecurityException 被静默吞掉
 * （GlassPolicy 注释自认从未读到像素），带数据恒空、字色恒回退白字，
 * 浅色壁纸上整屏不可读。故无带数据时改走系统 WallpaperColors 判深浅
 * （decideFromWallpaperColors）：hint 优先、主色亮度兜底；有带数据时
 * 仍走带决策（更精确，且 hint 的平局区落在死区内、不推翻对比度保证
 * 的旧结论在带路径下依然成立）。
 */
enum class BriefingTextMode { DARK_TEXT, LIGHT_TEXT, FALLBACK_SCRIM }

object BriefingAdaptiveText {

    /**
     * 深色字档标题（2026-12-23 配色打磨，Bob 真机浅金壁纸反馈）：暖深棕墨，
     * 不用近纯黑 1F1D1A（金色壁纸上过重过硬）。对 Bob 截图时钟区浅金底
     * （亮度约 0.68）对比约 9.2:1、金色带（约 0.58）约 7.9:1，大字清晰
     * 且与奶油卡面/浅暖灰主题同族。
     */
    const val DARK_TITLE_ARGB: Long = 0xFF3A2E20

    /**
     * 深色字档正文（日期/天气）：同族暖灰棕，不用冷灰 5C5852（金底上发灰
     * 不搭）。对 Bob 截图上半部底对比约 5.2:1、金色带约 4.5:1。
     */
    const val DARK_BODY_ARGB: Long = 0xFF655239
    const val DARK_DIVIDER_ARGB: Long = 0xFFE8E2D9

    /**
     * 深金（冒号/金线）：克制的金色，不用橄榄脏色 7A5F0F。对 Bob 截图
     * 上半部底对比约 3.4:1——冒号是巨字点睛、金线是装饰，不承担正文
     * 可读，取干净金感与可辨的平衡。
     */
    const val DARK_ACCENT_ARGB: Long = 0xFF8F6B1E

    /**
     * 判档对比度参考色（与渲染色解耦）：判档阈值（严格 4.5/保持 3.5/
     * 两档交叉点约 0.192）是按旧标题色 1F1D1A 定的，2026-12-23 只打磨
     * 渲染配色、不动判档逻辑，故决策函数仍以此色算对比度。
     */
    const val DECISION_DARK_TITLE_ARGB: Long = 0xFF1F1D1A

    /** 浅色字档标题（与现行深色 CoverPalette 标题同值）。 */
    const val LIGHT_TITLE_ARGB: Long = 0xFFF4F2EE

    /** 浅色字档正文／分隔线（与现行深色 CoverPalette 同值）。 */
    const val LIGHT_BODY_ARGB: Long = 0xFFB8B2A8
    const val LIGHT_DIVIDER_ARGB: Long = 0xFF3A362F

    /** 浅色字档刊头金（与现行 Accent 同值，深浅通用）。 */
    const val LIGHT_ACCENT_ARGB: Long = 0xFFC9A227

    /** 主对比度门槛：标题字 vs 简报区背景均值（WCAG 正文级）。 */
    const val CONTRAST_MEAN_MIN = 4.5

    /** 带内底线：标题字 vs 每一带的均值——带内明暗悬殊（如地平线横切简报区）
     * 时均值会撒谎，底线拦住它；过不了底线的档直接出局。 */
    const val CONTRAST_BAND_MIN = 3.0

    /** 已选档的宽松保持门槛（严格 4.5 的下一档）：高于它就不翻色、不回退。 */
    const val CONTRAST_KEEP_MIN = 3.5

    /**
     * 带权重的区带：weight = 该带落入简报区高度范围的比例（0..1]。
     * 连续加权消除取整刀锋：区高占比略过带边界时，权重只增一点点，
     * 区均值连续变化，不再因取带数 1→2 跳变而翻转结论（23:14 案放大器之一）。
     */
    data class ZoneBand(val mean: Double, val stdDev: Double, val weight: Double)

    /**
     * 按简报区高度占比取顶部带（连续加权版，替代取整的旧 bandsForZone）：
     * 占比 0 → 空（= 未测到）；占比覆盖不足一带时首带权重为占比；
     * 超界钳制到全部带（权重全 1）。
     */
    fun zoneBandsForZone(
        bands: List<GlassPolicy.BandLuminance>,
        fraction: Float,
    ): List<ZoneBand> {
        if (bands.isEmpty() || fraction <= 0f) return emptyList()
        val total = (fraction.coerceAtMost(1f) * bands.size).toDouble()
        return bands.mapIndexed { i, b ->
            val w = (minOf(total, (i + 1).toDouble()) - i).coerceIn(0.0, 1.0)
            ZoneBand(b.mean.toDouble(), b.stdDev.toDouble(), w)
        }.filter { it.weight > 0.0 }
    }

    /**
     * 决策（BandLuminance 版，权重全 1）：供旧调用方与单测，内部转加权版。
     * 注意：加权版的 @JvmName 只改 JVM 签名（避两个 List 重载的签名冲突），
     * Kotlin 侧仍按参数类型调 decide()，不可写 decideWeighted()。
     */
    fun decide(
        bands: List<GlassPolicy.BandLuminance>,
        previous: BriefingTextMode?,
    ): BriefingTextMode = decide(
        bands.map { ZoneBand(it.mean.toDouble(), it.stdDev.toDouble(), 1.0) },
        previous,
    )

    /**
     * 决策（加权版）：previous 为上一次决策（null = 无历史）。
     * - 无带数据 → 回退信号（渲染层映射，见 PetZone；本函数不直接定字色）。
     * - 已选档仍满足宽松保持（加权均值 ≥ 3.5 且各带底线通过）→ 保持，不翻色。
     * - 否则严格决策：加权均值 ≥ 4.5 且各带底线通过的档中取对比度更高者；
     *   无档达标 → 回退信号。
     * 带内底线含双峰 guard：均值对比之外，档还要在该带的逆境极端上过线——
     * 深墨字怕暗底（极端取 mean - stdDev，钳制 ≥0），白字怕亮底（极端取
     * mean + stdDev，钳制 ≤1）。标准差越大，极端离均值越远，底线越严；
     * 均匀带标准差 ≈0，guard 退化为原均值底线。双峰带（米白＋深红）下
     * 均值会撒谎，guard 让两档都出局、宁可回退信号也不猜错档。
     */
    @JvmName("decideWeighted")
    fun decide(
        bands: List<ZoneBand>,
        previous: BriefingTextMode?,
    ): BriefingTextMode {
        if (bands.isEmpty()) return BriefingTextMode.FALLBACK_SCRIM
        val totalWeight = bands.sumOf { it.weight }
        if (totalWeight <= 0.0) return BriefingTextMode.FALLBACK_SCRIM
        val mean = bands.sumOf { it.mean * it.weight } / totalWeight
        val darkLum = GlassPolicy.relativeLuminance(DECISION_DARK_TITLE_ARGB.toInt())
        val lightLum = GlassPolicy.relativeLuminance(LIGHT_TITLE_ARGB.toInt())
        val darkMean = GlassPolicy.contrastRatio(darkLum, mean)
        val lightMean = GlassPolicy.contrastRatio(lightLum, mean)
        fun bandOk(lum: Double, isDark: Boolean) =
            bands.all {
                val extreme = if (isDark) {
                    (it.mean - it.stdDev).coerceAtLeast(0.0)
                } else {
                    (it.mean + it.stdDev).coerceAtMost(1.0)
                }
                GlassPolicy.contrastRatio(lum, it.mean) >= CONTRAST_BAND_MIN &&
                    GlassPolicy.contrastRatio(lum, extreme) >= CONTRAST_BAND_MIN
            }
        val darkOk = darkMean >= CONTRAST_MEAN_MIN && bandOk(darkLum, true)
        val lightOk = lightMean >= CONTRAST_MEAN_MIN && bandOk(lightLum, false)

        // 宽松保持：已选档还没跌破保持线就留住（施密特触发器的回程）。
        if (previous != null && previous != BriefingTextMode.FALLBACK_SCRIM) {
            val prevMean = if (previous == BriefingTextMode.DARK_TEXT) darkMean else lightMean
            val prevLum = if (previous == BriefingTextMode.DARK_TEXT) darkLum else lightLum
            val prevIsDark = previous == BriefingTextMode.DARK_TEXT
            if (prevMean >= CONTRAST_KEEP_MIN && bandOk(prevLum, prevIsDark)) return previous
        }

        if (!darkOk && !lightOk) return BriefingTextMode.FALLBACK_SCRIM
        return if (darkOk && lightOk) {
            if (darkMean >= lightMean) BriefingTextMode.DARK_TEXT else BriefingTextMode.LIGHT_TEXT
        } else if (darkOk) {
            BriefingTextMode.DARK_TEXT
        } else {
            BriefingTextMode.LIGHT_TEXT
        }
    }

    /**
     * 无带数据时的字色决策（2026-12-22 方案 A）：系统 WallpaperColors 的
     * HINT_SUPPORTS_DARK_TEXT 是系统按整图算好的「适合深色字」结论，优先
     * 采信；hint 未置位时用主色相对亮度与两档标题色比对比度，取更高档
     * （主色只是整图代表色、不是字区实测，死区内也必须给一档，不回退
     * 盲选白字）。两者都读不到（colors 为 null）由调用方跟随浅/深主题。
     */
    fun decideFromWallpaperColors(
        supportsDarkText: Boolean,
        primaryLuminance: Double?,
    ): BriefingTextMode {
        if (supportsDarkText) return BriefingTextMode.DARK_TEXT
        if (primaryLuminance == null) return BriefingTextMode.LIGHT_TEXT
        val darkLum = GlassPolicy.relativeLuminance(DECISION_DARK_TITLE_ARGB.toInt())
        val lightLum = GlassPolicy.relativeLuminance(LIGHT_TITLE_ARGB.toInt())
        return if (GlassPolicy.contrastRatio(darkLum, primaryLuminance) >=
            GlassPolicy.contrastRatio(lightLum, primaryLuminance)
        ) BriefingTextMode.DARK_TEXT else BriefingTextMode.LIGHT_TEXT
    }
}
