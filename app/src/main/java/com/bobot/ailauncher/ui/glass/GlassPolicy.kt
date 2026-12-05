package com.bobot.ailauncher.ui.glass

/**
 * 玻璃质感试点批（docs/GLASS_DESIGN.md v0.2 §4 分级 / §9 试点范围）的纯逻辑层：
 * 分级判定、参数标定、背景分类、饱和矩阵——全部无 Android 依赖，可单测。
 *
 * 参数口径以设计文档为准：模糊 24–28dp 等效、饱和 130–140%、叠白 12–15%、
 * 亮边以顶部高光为主；气质基线 = 原型 A 的克制「轻霜」：强玻璃只在照片/场景
 * 背景上全开，纯纸面背景自动降轻霜（强度随背景走）。
 */

/** 材质档位：STRONG = AGSL 折射强玻璃；MEDIUM = 真模糊中玻璃；SIMULATED = 现状半透明模拟。 */
enum class GlassTier { STRONG, MEDIUM, SIMULATED }

/** 表面按文档分级申请的档位意图：Dock/气泡申请强玻璃，TODAY 卡申请中玻璃。 */
enum class GlassSurfaceKind { STRONG, MEDIUM }

/** 背景类型：TEXTURED = 照片/场景壁纸；FLAT = 纯纸面（纯色/近纯色）。 */
enum class BackdropKind { TEXTURED, FLAT }

/** 一档材质的完整参数（dp 单位在绘制时按密度换算）。 */
data class GlassParams(
    /** 等效模糊半径（dp），文档标定 24–28。 */
    val blurRadiusDp: Float,
    /** 饱和系数。试点标定 1.35；v0.68.96 按 Bob 真机反馈上调到 1.45（见 paramsFor）。 */
    val saturation: Float,
    /** 叠色不透明度。试点标定 0.12–0.15；v0.68.96 照片档降到 0.07 量级（见 paramsFor）。 */
    val tintAlpha: Float,
    /** 边缘折射位移上限（dp）；中玻璃恒为 0（只模糊不变形）。 */
    val refractionDp: Float,
    /** 镜面高光强度 0..1（方向性，以顶部为主）。 */
    val specularStrength: Float,
    /** 1dp 亮边顶部不透明度（底部渐隐到近 0）。 */
    val edgeTopAlpha: Float,
    /** 折射边缘带深度（dp）。 */
    val bandDp: Float,
    /** 外侧暗描边不透明度（v0.68.96 新增）：亮背景上给玻璃一个可辨的切面轮廓。 */
    val rimAlpha: Float,
)

object GlassPolicy {

    /** RenderEffect 真模糊起点（Android 12）。 */
    const val API_RENDER_EFFECT = 31

    /** RuntimeShader（AGSL）起点（Android 13）。 */
    const val API_RUNTIME_SHADER = 33

    /** 低电量阈值：电量 ≤15% 且未充电时降级（省电原则）。 */
    const val LOW_BATTERY_PERCENT = 15

    /** 设备能力给出的自然档位（未计省电/低电/可见性）。 */
    fun naturalTier(sdkInt: Int, kind: GlassSurfaceKind): GlassTier = when {
        sdkInt < API_RENDER_EFFECT -> GlassTier.SIMULATED
        kind == GlassSurfaceKind.MEDIUM -> GlassTier.MEDIUM
        sdkInt >= API_RUNTIME_SHADER -> GlassTier.STRONG
        else -> GlassTier.MEDIUM // API 31/32：强玻璃面降中玻璃（无 RuntimeShader）
    }

    /** 档位下沉一格（降级链 STRONG → MEDIUM → SIMULATED）。 */
    fun GlassTier.stepDown(): GlassTier = when (this) {
        GlassTier.STRONG -> GlassTier.MEDIUM
        GlassTier.MEDIUM -> GlassTier.SIMULATED
        GlassTier.SIMULATED -> GlassTier.SIMULATED
    }

    /**
     * 最终档位：桌面不可见（active=false）一律回模拟档（只在桌面可见时启用）；
     * 低内存设备先降一格；省电模式或低电量再降一格（文档 §4 降级链）。
     */
    fun resolveTier(
        sdkInt: Int,
        kind: GlassSurfaceKind,
        active: Boolean,
        powerSave: Boolean,
        lowBattery: Boolean,
        lowRam: Boolean,
    ): GlassTier {
        if (!active) return GlassTier.SIMULATED
        var tier = naturalTier(sdkInt, kind)
        if (lowRam) tier = tier.stepDown()
        if (powerSave || lowBattery) tier = tier.stepDown()
        return tier
    }

    /**
     * 档位 × 背景 → 参数。SIMULATED 返回 null（调用方画现状半透明色）。
     * 纸面（FLAT）= 轻霜：折射/高光大幅收敛、饱和近 1、叠白加重保可读性——
     * 纸面上没有可折射的内容，强行全开只会发灰发脏（原型 A 的教训）。
     *
     * v0.68.96 照片档再标定（Bob .94 真机反馈「完全没有玻璃的感觉」）：试点参数
     * 四样里只有模糊在干活——叠白 0.13 把通透感吃掉、饱和 1.35 对雾感远山不够、
     * 折射带 20dp 太窄太弱、亮边在亮背景上立不住。本次：叠白降到 0.07 量级、
     * 饱和升到 1.45、折射位移 12→16dp 且带宽 20→30dp、顶边亮度 0.55→0.75，
     * 并新增外侧暗描边（rimAlpha）在亮背景上衬出切面轮廓。FLAT 轻霜档不动。
     */
    fun paramsFor(tier: GlassTier, backdrop: BackdropKind): GlassParams? = when (tier) {
        GlassTier.SIMULATED -> null
        GlassTier.STRONG -> when (backdrop) {
            BackdropKind.TEXTURED -> GlassParams(
                blurRadiusDp = 26f, saturation = 1.45f, tintAlpha = 0.07f,
                refractionDp = 16f, specularStrength = 0.95f, edgeTopAlpha = 0.75f,
                bandDp = 30f, rimAlpha = 0.14f,
            )
            BackdropKind.FLAT -> GlassParams(
                blurRadiusDp = 18f, saturation = 1.08f, tintAlpha = 0.38f,
                refractionDp = 3f, specularStrength = 0.30f, edgeTopAlpha = 0.40f,
                bandDp = 14f, rimAlpha = 0.06f,
            )
        }
        GlassTier.MEDIUM -> when (backdrop) {
            BackdropKind.TEXTURED -> GlassParams(
                blurRadiusDp = 26f, saturation = 1.45f, tintAlpha = 0.08f,
                refractionDp = 0f, specularStrength = 0f, edgeTopAlpha = 0.65f,
                bandDp = 0f, rimAlpha = 0.10f,
            )
            BackdropKind.FLAT -> GlassParams(
                blurRadiusDp = 16f, saturation = 1.05f, tintAlpha = 0.40f,
                refractionDp = 0f, specularStrength = 0f, edgeTopAlpha = 0.35f,
                bandDp = 0f, rimAlpha = 0.05f,
            )
        }
    }

    /**
     * 强玻璃是否画锐利折射层（AGSL shader + patchSharp）。
     * uniformGlass = true（均匀玻璃）时不画：整面只剩模糊层 + 叠色，
     * 卡内不再有 bandDp 边缘带分界。智能卡片用均匀玻璃（Bob 2026-11-26
     * 定：卡内 30dp 分界线是 bug，表头压在线上）；默认 false，
     * Dock 等其他玻璃面一字不动。
     */
    fun useSharpRefraction(tier: GlassTier, shaderAvailable: Boolean, uniformGlass: Boolean): Boolean =
        tier == GlassTier.STRONG && shaderAvailable && !uniformGlass

    /**
     * Dock 是否走拆链模糊（第六十批）：Dock（dockLight 非空）走拆链——
     * 饱和在 record 期经 saveLayer 落到壁纸上、模糊走单一 renderEffect，
     * 不经过 createChainEffect；卡片（dockLight 为空）保持链式原样。
     * 589 称细带是 AGSL 锐利层画的，但 23:06 图（589 上）证明跳过锐利层
     * 后细带原样还在——锐利层不是来源。真因是壁纸自己的锐边透过玻璃显
     * 出来，而玻璃的模糊在真机上约等于 0（588 实测）；链式效果是唯一
     * 「双效果合一」的构造、单独的 shader 单效果工作正常，拆链是针对
     * 该可疑点的修法。若拆链后模糊仍不落地，下一步查驱动对模糊半径的钳制。
     */
    fun useSeparateBlurSaturation(hasDockLight: Boolean): Boolean = hasDockLight

    /**
     * 饱和颜色矩阵（4×5 行主序，Compose ColorMatrix 布局）。
     * 亮度权重取 0.213/0.715/0.072（与 Android ColorMatrix.setSaturation 同口径）。
     * s=1 恒等；s=0 全灰；s=1.35 即文档的「增色 135%」。
     */
    fun saturationMatrix(s: Float): FloatArray {
        val inv = 1f - s
        val r = 0.213f * inv
        val g = 0.715f * inv
        val b = 0.072f * inv
        return floatArrayOf(
            r + s, g, b, 0f, 0f,
            r, g + s, b, 0f, 0f,
            r, g, b + s, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    /** 背景像素统计：返回 (亮度标准差 0..255, 平均饱和度 0..1)，输入为 ARGB 像素。 */
    fun backdropStats(pixels: IntArray): Pair<Float, Float> {
        if (pixels.isEmpty()) return 0f to 0f
        var sumY = 0.0
        var sumSqY = 0.0
        var sumSat = 0.0
        for (px in pixels) {
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            val y = 0.213 * r + 0.715 * g + 0.072 * b
            sumY += y
            sumSqY += y * y
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            sumSat += if (max == 0) 0.0 else (max - min).toDouble() / max
        }
        val n = pixels.size.toDouble()
        val mean = sumY / n
        val variance = (sumSqY / n - mean * mean).coerceAtLeast(0.0)
        return kotlin.math.sqrt(variance).toFloat() to (sumSat / n).toFloat()
    }

    /**
     * 背景分类（整图版，保留兼容）：亮度起伏与色彩都极低 → 纯纸面（轻霜）；
     * 否则按照片/场景处理。纯色壁纸的标准差为 0；纸面罩纱渐变（顶 75%→底 45%
     * 的同色渐变）起伏也很小，同样归 FLAT——这正是想要的：渐变纸面不该触发
     * 全开折射。
     *
     * v0.68.96 起实际分类走 [classifyBands]（区域版）：整图统计会被大面积低
     * 纹理区域（如浅蓝天）稀释，误判 FLAT 后叠白 0.38 会吃掉照片的通透感。
     */
    fun classifyBackdrop(luminanceStdDev: Float, saturationMean: Float): BackdropKind =
        if (luminanceStdDev < 8f && saturationMean < 0.06f) BackdropKind.FLAT else BackdropKind.TEXTURED

    /** 局部细节阈值（相邻像素平均亮度差，0..255）：≥ 此值视为有真实位图纹理。 */
    const val DETAIL_TEXTURED_MIN = 1.5f

    /** 背景分类的水平带数（按画面高度均分，表面按自身位置取所在带）。 */
    const val BACKDROP_BANDS = 6

    private fun luminanceOf(px: Int): Double {
        val r = (px shr 16) and 0xFF
        val g = (px shr 8) and 0xFF
        val b = px and 0xFF
        return 0.213 * r + 0.715 * g + 0.072 * b
    }

    /**
     * 局部细节：相邻像素（右/下）亮度差的平均值（0..255）。
     * 平滑渐变（纸面）每步差 <1；照片纹理（山脊/树冠/建筑边缘）在缩略图上
     * 仍有数个量级的步差——这是「有真实位图纹理」的判别信号，不受整图均值稀释。
     * pixels 为 width×height 行主序 ARGB。
     */
    fun localDetail(pixels: IntArray, width: Int, height: Int): Float {
        if (width < 1 || height < 1 || pixels.size < width * height) return 0f
        var sum = 0.0
        var count = 0L
        for (y in 0 until height) {
            val rowOff = y * width
            for (x in 0 until width) {
                val y0 = luminanceOf(pixels[rowOff + x])
                if (x + 1 < width) {
                    sum += kotlin.math.abs(luminanceOf(pixels[rowOff + x + 1]) - y0)
                    count++
                }
                if (y + 1 < height) {
                    sum += kotlin.math.abs(luminanceOf(pixels[rowOff + width + x]) - y0)
                    count++
                }
            }
        }
        return if (count == 0L) 0f else (sum / count).toFloat()
    }

    /** 区域统计：指定行带内的 (亮度标准差， 平均饱和度， 局部细节)。 */
    fun regionStats(
        pixels: IntArray,
        width: Int,
        height: Int,
        rowFrom: Int,
        rowTo: Int,
    ): Triple<Float, Float, Float> {
        val y0 = rowFrom.coerceIn(0, height)
        val y1 = rowTo.coerceIn(y0, height)
        if (width < 1 || y1 <= y0 || pixels.size < width * height) return Triple(0f, 0f, 0f)
        var sumY = 0.0
        var sumSqY = 0.0
        var sumSat = 0.0
        var n = 0.0
        for (y in y0 until y1) {
            val rowOff = y * width
            for (x in 0 until width) {
                val px = pixels[rowOff + x]
                val lum = luminanceOf(px)
                sumY += lum
                sumSqY += lum * lum
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                val max = maxOf(r, g, b)
                val min = minOf(r, g, b)
                sumSat += if (max == 0) 0.0 else (max - min).toDouble() / max
                n += 1.0
            }
        }
        if (n == 0.0) return Triple(0f, 0f, 0f)
        val mean = sumY / n
        val variance = (sumSqY / n - mean * mean).coerceAtLeast(0.0)
        // 局部细节只在带内取样（跨带边界不计）
        var dSum = 0.0
        var dCount = 0L
        for (y in y0 until y1) {
            val rowOff = y * width
            for (x in 0 until width) {
                val lum = luminanceOf(pixels[rowOff + x])
                if (x + 1 < width) {
                    dSum += kotlin.math.abs(luminanceOf(pixels[rowOff + x + 1]) - lum)
                    dCount++
                }
                if (y + 1 < y1) {
                    dSum += kotlin.math.abs(luminanceOf(pixels[rowOff + width + x]) - lum)
                    dCount++
                }
            }
        }
        val detail = if (dCount == 0L) 0f else (dSum / dCount).toFloat()
        return Triple(kotlin.math.sqrt(variance).toFloat(), (sumSat / n).toFloat(), detail)
    }

    /**
     * 带级分类：有真实位图纹理（局部细节达标）→ TEXTURED，照片永不进 FLAT；
     * 无纹理且亮度/色彩都极低 → FLAT（纯色/平滑纸面渐变）；其余按 TEXTURED。
     */
    fun classifyRegion(luminanceStdDev: Float, saturationMean: Float, localDetail: Float): BackdropKind =
        when {
            localDetail >= DETAIL_TEXTURED_MIN -> BackdropKind.TEXTURED
            luminanceStdDev < 8f && saturationMean < 0.06f -> BackdropKind.FLAT
            else -> BackdropKind.TEXTURED
        }

    /**
     * 区域分类：把缩略图按高度均分为 [BACKDROP_BANDS] 个水平带，逐带分类。
     * 玻璃面按自身在画面中的纵向位置取所在带的档位——Dock 带（画面下部）
     * 看的是远山而非整图被蓝天稀释后的均值。
     */
    fun classifyBands(pixels: IntArray, width: Int, height: Int): List<BackdropKind> {
        if (width < 1 || height < 1 || pixels.size < width * height) {
            return List(BACKDROP_BANDS) { BackdropKind.FLAT }
        }
        return (0 until BACKDROP_BANDS).map { band ->
            val rowFrom = band * height / BACKDROP_BANDS
            val rowTo = (band + 1) * height / BACKDROP_BANDS
            val (std, sat, detail) = regionStats(pixels, width, height, rowFrom, rowTo)
            classifyRegion(std, sat, detail)
        }
    }

    /** 整图概览（bands 的汇总）：任一带为照片即整图按照片对待（无位置信息时的兜底）。 */
    fun overallKind(bands: List<BackdropKind>): BackdropKind =
        if (bands.any { it == BackdropKind.TEXTURED }) BackdropKind.TEXTURED else BackdropKind.FLAT

    /** 按纵向比例（0=顶， 1=底）取所在带的分类；比例越界自动钳制。 */
    fun kindAtFraction(bands: List<BackdropKind>, fraction: Float): BackdropKind {
        if (bands.isEmpty()) return BackdropKind.FLAT
        val idx = (fraction.coerceIn(0f, 0.999f) * bands.size).toInt()
        return bands[idx.coerceIn(0, bands.size - 1)]
    }

    /**
     * 单带亮度（线性光 0..1）：均值 + 标准差，供简报自适应字色决策。
     * 注意与 [luminanceOf] 区分：后者是 gamma 编码加权和（玻璃分类用），
     * 线性光才能算 WCAG 对比度——gamma 值会扭曲中段对比，不可混用。
     * 与 [classifyBands] 同批缩略图、同带划分，两份带数据一一对应。
     */
    data class BandLuminance(val mean: Float, val stdDev: Float)

    /**
     * 简报字区横向右界（屏宽比例）：简报文字左对齐，字形只占屏宽左约 40%
     * （2026-10-25 23:14 实拍量测：标题 4 字＋短副行均不过左 40%）。
     * 整幅宽带均值会被字区外的深色块（如右上深红）拉暗而误判暗底，
     * 故简报取样只看该横向范围内的带亮度（见 bandLuminanceRegion）。
     * 极长标题折行超过 40% 的残差由字级阴影兜底，不由取样再扩。
     */
    const val BRIEFING_TEXT_RIGHT_FRAC = 0.4f

    fun bandLuminance(pixels: IntArray, width: Int, height: Int): List<BandLuminance> =
        bandLuminanceRegion(pixels, width, height, 0f, 1f)

    /**
     * 按横向范围算带亮度：与 [bandLuminance] 同批缩略图、同带划分，
     * 只统计 x ∈ [xFromFrac * width, xToFrac * width) 内的像素。
     * 范围越界自动钳制；范围为空时返回零带（调用方按无数据处理）。
     */
    fun bandLuminanceRegion(
        pixels: IntArray,
        width: Int,
        height: Int,
        xFromFrac: Float,
        xToFrac: Float,
    ): List<BandLuminance> {
        if (width < 1 || height < 1 || pixels.size < width * height) {
            return List(BACKDROP_BANDS) { BandLuminance(0f, 0f) }
        }
        val x0 = (xFromFrac.coerceIn(0f, 1f) * width).toInt().coerceIn(0, width)
        val x1 = (xToFrac.coerceIn(0f, 1f) * width).toInt().coerceIn(0, width)
        if (x1 <= x0) return List(BACKDROP_BANDS) { BandLuminance(0f, 0f) }
        return (0 until BACKDROP_BANDS).map { band ->
            val y0 = band * height / BACKDROP_BANDS
            val y1 = (band + 1) * height / BACKDROP_BANDS
            var sum = 0.0
            var sumSq = 0.0
            var n = 0L
            for (y in y0 until y1) {
                val rowOff = y * width
                for (x in x0 until x1) {
                    val lum = relativeLuminance(pixels[rowOff + x])
                    sum += lum
                    sumSq += lum * lum
                    n++
                }
            }
            if (n == 0L) {
                BandLuminance(0f, 0f)
            } else {
                val mean = sum / n
                val variance = (sumSq / n - mean * mean).coerceAtLeast(0.0)
                BandLuminance(mean.toFloat(), kotlin.math.sqrt(variance).toFloat())
            }
        }
    }

    /** sRGB 通道 → 线性光（WCAG 相对亮度定义）。 */
    private fun linearChannel(c: Int): Double {
        val s = c / 255.0
        return if (s <= 0.04045) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
    }

    /** WCAG 相对亮度（线性光 0..1）：0xFF000000 → 0，0xFFFFFFFF → 1。 */
    fun relativeLuminance(px: Int): Double {
        val r = linearChannel((px shr 16) and 0xFF)
        val g = linearChannel((px shr 8) and 0xFF)
        val b = linearChannel(px and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /** WCAG 对比度：(亮方 + 0.05) / (暗方 + 0.05)，黑白 = 21。 */
    fun contrastRatio(lumA: Double, lumB: Double): Double {
        val (hi, lo) = if (lumA >= lumB) lumA to lumB else lumB to lumA
        return (hi + 0.05) / (lo + 0.05)
    }

    // ---------- 智能卡片专属玻璃（第五十七批，Bob 2026-11-30 定） ----------

    /**
     * 智能卡片专属玻璃参数（只给卡片用，Dock／hero／应用中心一字不动）：
     * 参照图（雪地玻璃收纳筐）的质感——很透、模糊柔和、只有一圈很细很软的
     * 亮边。578 的 0.95 衬底是靠不透明压住壁纸明暗来消方框的，玻璃味没了；
     * 这批往回走：模糊做强（26→80dp，把壁纸的大尺度明暗抹开），衬底降
     * 下来（0.95→0.60，见 smartCardTintAlpha），饱和收敛（1.45→1.20，
     * 贴近参照图的自然饱和）；叠色 0.07、描边 0.14、顶部亮边 0.75 不动；
     * 无折射／无镜面／无边缘带（uniformGlass 已跳过 shader，这里再写 0，
     * 口径一致）。
     * 第五十八批（2026-11-30 22:04 实拍）：名义 blur 80dp 在真机渲染里
     * 约等于零（见 CARD_GLASS_MEASURED_EFFECTIVE_BLUR_DP），本批保留 80
     * 不动——改它也是 unverified 猜测；藏教堂改走衬底 0.90。
     */
    fun cardGlassParams(): GlassParams = GlassParams(
        blurRadiusDp = 80f,
        saturation = 1.20f,
        tintAlpha = 0.07f,
        refractionDp = 0f,
        specularStrength = 0f,
        edgeTopAlpha = 0.75f,
        bandDp = 0f,
        rimAlpha = 0.14f,
    )

    /**
     * 587 实测有效模糊（第五十八批，2026-11-30 22:04 Bob 真机截图逐像素验证）：
     * 名义 blur 80dp，卡内塔身（35 图像像素宽、与雪地对比 +110）仍留 +40
     * （衰减仅约 12%，真 80dp 高斯模糊应压到约 8% 即 +9）；树干（10–20px
     * 宽、对比 −65）仍留 −23（衰减约 5%）。两处独立证据反推有效 sigma
     * ≈ 0–5dp，与 0 一致。0 是保守取值：若实际有 5dp，真实残差只会比
     * 按 0 算出的更小。Android 文档确认 RenderEffect 均匀模糊半径无上限，
     * 不是 API 封顶；机制待查（效果被丢弃／档位回退／驱动行为），收据里
     * 如实写两种可能、不硬断言。模糊再大也是 unverified 猜测——本批不猜，
     * 藏教堂改走衬底（见 smartCardTintAlpha 0.90）。
     */
    const val CARD_GLASS_MEASURED_EFFECTIVE_BLUR_DP = 0f

    /**
     * 卡片玻璃下二维独立物体的残差验算（纯函数，第五十八批）：物体是一条
     * 宽 objectWidthDp、与周围背景亮度差 objectContrast（0..255，可正可负，
     * 塔身亮于雪地取正、树干暗于雪地取负）的竖条；高斯模糊（sigma =
     * effectiveBlurDp）把它抹开，峰值残留比例 = 2Φ(w/2σ) − 1（σ=0 时为 1，
     * 即不抹）；再经玻璃自身叠色（glassTintAlpha）与背景衬底（tintAlpha）
     * 两层透光。返回卡面上该物体的亮度残差（与周围卡面的差）。
     *
     * 验算（Bob 22:04 图，雪地壁纸＋教堂，实测基线）：
     * 塔身 w=16dp、对比 +110：衬底 0.60＋有效模糊 0 → +41（实测 +40，
     * 模型与真机吻合）；衬底 0.90＋有效模糊 0 → +10，形状基本看不出来。
     * 树干 w=6dp、对比 −65：衬底 0.60 → −24（实测 −23）；衬底 0.90 → −6。
     * 反事实：若名义模糊 80dp 真落到屏上，塔身在衬底 0.60 下只剩 +3——
     * 587 本该是干净的；实测 +40 证实模糊没起作用，衬底才是工作的杠杆。
     * 无文字带标准差 11.7 → 0.90 档约 2.9（透光比 0.093/0.372 = 0.25）。
     */
    fun cardGlassObjectResidual(
        effectiveBlurDp: Float,
        tintAlpha: Float,
        objectWidthDp: Float,
        objectContrast: Float,
        glassTintAlpha: Float = 0.07f, // cardGlassParams 的叠色
    ): Float {
        val sigma = effectiveBlurDp.toDouble().coerceAtLeast(0.0)
        val halfWidth = objectWidthDp.toDouble() / 2.0
        val blurFactor = gaussianStepFactor(halfWidth, sigma)
        val showThrough = (1.0 - tintAlpha.toDouble()).coerceIn(0.0, 1.0) *
            (1.0 - glassTintAlpha.toDouble()).coerceIn(0.0, 1.0)
        return (objectContrast.toDouble() * blurFactor * showThrough).toFloat()
    }

    // ---- 第六十二批：Dock 底边细带真因（出口光矩形被变换切底）----
    //
    // Bob 2026-12-05 实测推翻此前归因：换任何壁纸细带都在同样位置
    // （Dock 底边上方约 19px、左重右轻），不是壁纸锐边透出来。
    // 真因在 Dock 自己的绘制：左下出口光在
    // scale(stretchX, stretchY, pivot=中心) 变换下 drawRect，
    // 默认只画元素自身矩形，变换后覆盖范围被压缩——stretchY=0.55、
    // 中心在 0.90 高处时矩形底边只到 0.90H+0.10H×0.55=0.955H，
    // 底下 4.5% 高度（H=420px 时 18.9px，与实测 19px 逐像素对上）
    // 没有出口光，渐变在那里被硬切出一条横线；振幅沿 x 的衰减
    // 与出口渐变的水平剖面逐点对上（x100 跌 26、x350 跌 8、
    // x550 以后约 0）。589 锐利层、590 拆链、591 预模糊三轮
    // 都没碰到这条边，所以渲染逐像素不变。
    // 修法：绘制矩形改用元素矩形的逆变换包围盒（本函数），
    // 变换后恰好盖满整个元素；渐变中心/半径不变，旧覆盖区内
    // 像素一字不动，只补上被切掉的底部条带（出口光按设计
    // 本就沿底边走）。

    /** 出口光绘制矩形（变换前坐标，px）。 */
    data class DockExitLightRect(
        val left: Float,
        val top: Float,
        val width: Float,
        val height: Float,
    )

    /**
     * 出口光绘制矩形（纯函数）：返回元素矩形经
     * scale(stretchX, stretchY, pivot=(centerXFraction×W, centerYFraction×H))
     * 逆变换后的包围盒，再外扩 2px 防浮点/抗锯齿缝；该矩形在
     * 变换下绘制时覆盖范围恰好盖满整个元素（四边都不缺）。
     */
    fun dockExitLightDrawRect(
        elemWidth: Float,
        elemHeight: Float,
        centerXFraction: Float,
        centerYFraction: Float,
        stretchX: Float,
        stretchY: Float,
    ): DockExitLightRect {
        val cx = centerXFraction * elemWidth
        val cy = centerYFraction * elemHeight
        val sx = stretchX.coerceAtLeast(0.01f)
        val sy = stretchY.coerceAtLeast(0.01f)
        val margin = 2f
        val left = cx + (0f - cx) / sx - margin
        val right = cx + (elemWidth - cx) / sx + margin
        val top = cy + (0f - cy) / sy - margin
        val bottom = cy + (elemHeight - cy) / sy + margin
        return DockExitLightRect(left, top, right - left, bottom - top)
    }

    // ---- 第六十一批：预模糊壁纸（Dock 专用，不依赖 RenderEffect）----
    //
    // 背景（591）：当时以为 RenderEffect 模糊被驱动／平台层丢弃，
    // 改走 CPU 预模糊。第六十二批查明：细带真因是出口光矩形被
    // 变换切底（见上），与模糊无关；且应用从未读到壁纸像素
    // （Android 14 起 WallpaperManager.drawable 无
    // MANAGE_EXTERNAL_STORAGE 必抛 SecurityException、被静默吞掉），
    // 预模糊位图从未生成、本节代码从未在真机上跑过。保留本节
    // 是为将来拿到壁纸像素（权限或选图）时可直接启用；在此之前
    // 门控恒关、Dock 走原 RenderEffect 路。
    // 修法：模糊改走 CPU——壁纸加载时（已在 IO 线程）在像素上先下采样
    // 再饱和再栈模糊，得到一张预模糊位图；Dock 绘制期直接 drawImage
    // 这张位图（辅以双线性放大），不再经过 RenderEffect。drawImage、
    // 位图加载、CPU 像素运算都是已在真机上证实工作的操作。
    // 只动 Dock（dockLight 非空且预模糊位图就绪才走这条路）；卡片一字不动。

    /** 预模糊下采样倍数：壁纸先缩到 1/8 再模糊。 */
    const val PRE_BLUR_DOWNSCALE: Int = 8

    /** 预模糊栈模糊半径（下采样后像素）：15px ≈ 等效 sigma 约 27dp（见 preBlurEffectiveBlurDp），贴近 Dock 名义 26dp。 */
    const val PRE_BLUR_STACK_RADIUS: Int = 15

    /** 预模糊内建饱和度：Dock 照片档的 1.45（paramsFor STRONG/TEXTURED），在 CPU 步骤里直接乘进像素，绘制期不再走颜色滤镜。 */
    const val PRE_BLUR_SATURATION: Float = 1.45f

    /** 预模糊壁纸一次生成的全部产物：下采样后的像素＋尺寸＋相对原图的缩放。 */
    data class PreBlurredPixels(
        val pixels: IntArray,
        val width: Int,
        val height: Int,
        /** 下采样后宽 / 原图宽（X/Y 同一倍数，整数取整差 <1 下采样像素）。 */
        val scale: Float,
    )

    /**
     * 预模糊是否启用（纯函数）：只给 Dock（dockLight 非空），且预模糊位图
     * 已就绪；卡片（dockLight 为空）永远走原 RenderEffect 路，一字不动。
     */
    fun usePreBlurredWallpaper(hasDockLight: Boolean, blurredAvailable: Boolean): Boolean =
        hasDockLight && blurredAvailable

    /**
     * 预模糊的有效模糊（纯函数）：两遍 box 模糊（横＋竖，各半径 radius，
     * 下采样后像素）的等效高斯 sigma = sqrt(((2r+1)^2−1)/12) 下采样像素，
     * 换算到屏上 dp。下采样本身的约 8px 全分辨率模糊相对 70px 可忽略，
     * 不计入。density 为屏幕密度。
     */
    fun preBlurEffectiveBlurDp(density: Float): Float {
        val r = PRE_BLUR_STACK_RADIUS.toDouble()
        val sigmaDownscaled = kotlin.math.sqrt(((2.0 * r + 1.0) * (2.0 * r + 1.0) - 1.0) / 12.0)
        return (sigmaDownscaled * PRE_BLUR_DOWNSCALE / density.toDouble()).toFloat()
    }

    /**
     * 预模糊全流程（纯函数，无 Android 依赖，可单测）：下采样 → 饱和 →
     * 栈模糊。输入为原图 ARGB 像素（行主序），输出为下采样后的预模糊像素。
     * 不改动入参数组。
     */
    fun preBlurredWallpaper(pixels: IntArray, width: Int, height: Int): PreBlurredPixels {
        val down = downscalePixels(pixels, width, height, PRE_BLUR_DOWNSCALE)
        val saturated = saturatePixels(down.pixels, PRE_BLUR_SATURATION)
        val blurred = stackBlurPixels(saturated, down.width, down.height, PRE_BLUR_STACK_RADIUS)
        return PreBlurredPixels(blurred, down.width, down.height, down.scale)
    }

    /**
     * 盒式下采样（纯函数）：每 factor×factor 块取均值；边缘不足一块的
     * 按实际像素数平均，不丢行。输出宽 = width/factor（向下取整，≥1）。
     */
    fun downscalePixels(pixels: IntArray, width: Int, height: Int, factor: Int): PreBlurredPixels {
        val f = factor.coerceAtLeast(1)
        val outW = (width / f).coerceAtLeast(1)
        val outH = (height / f).coerceAtLeast(1)
        val out = IntArray(outW * outH)
        for (oy in 0 until outH) {
            for (ox in 0 until outW) {
                var sumA = 0
                var sumR = 0
                var sumG = 0
                var sumB = 0
                var count = 0
                for (dy in 0 until f) {
                    val sy = oy * f + dy
                    if (sy >= height) break
                    val rowStart = sy * width
                    for (dx in 0 until f) {
                        val sx = ox * f + dx
                        if (sx >= width) break
                        val px = pixels[rowStart + sx]
                        sumA += (px ushr 24) and 0xFF
                        sumR += (px ushr 16) and 0xFF
                        sumG += (px ushr 8) and 0xFF
                        sumB += px and 0xFF
                        count++
                    }
                }
                val n = count.coerceAtLeast(1)
                out[oy * outW + ox] = ((sumA / n) shl 24) or ((sumR / n) shl 16) or
                    ((sumG / n) shl 8) or (sumB / n)
            }
        }
        return PreBlurredPixels(out, outW, outH, outW.toFloat() / width.toFloat())
    }

    /**
     * 逐像素饱和（纯函数）：按 saturationMatrix(s) 的 4×5 矩阵乘进每个像素，
     * alpha 不变（矩阵第 4 行为 0,0,0,1,0）。返回新数组，不改动入参。
     */
    fun saturatePixels(pixels: IntArray, saturation: Float): IntArray {
        val m = saturationMatrix(saturation)
        val out = IntArray(pixels.size)
        for (i in pixels.indices) {
            val px = pixels[i]
            val a = (px ushr 24) and 0xFF
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val r2 = Math.round(m[0] * r + m[1] * g + m[2] * b + m[3] * a + m[4]).coerceIn(0, 255)
            val g2 = Math.round(m[5] * r + m[6] * g + m[7] * b + m[8] * a + m[9]).coerceIn(0, 255)
            val b2 = Math.round(m[10] * r + m[11] * g + m[12] * b + m[13] * a + m[14]).coerceIn(0, 255)
            val a2 = Math.round(m[15] * r + m[16] * g + m[17] * b + m[18] * a + m[19]).coerceIn(0, 255)
            out[i] = (a2 shl 24) or (r2 shl 16) or (g2 shl 8) or b2
        }
        return out
    }

    /**
     * 栈模糊（纯函数）：横竖各一遍滑动窗口盒式模糊（边缘复制），等效
     * 二维盒式模糊。radius < 1 时原样返回副本。返回新数组，不改动入参。
     */
    fun stackBlurPixels(pixels: IntArray, width: Int, height: Int, radius: Int): IntArray {
        if (radius < 1 || width < 1 || height < 1 || pixels.isEmpty()) return pixels.copyOf()
        val tmp = IntArray(pixels.size)
        boxBlurHorizontal(pixels, tmp, width, height, radius)
        val out = IntArray(pixels.size)
        boxBlurVertical(tmp, out, width, height, radius)
        return out
    }

    /** 一维横向盒式模糊（滑动窗口，边缘复制；窗口恒为 2r+1 项，除数恒为 2r+1）。 */
    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
        val div = radius * 2 + 1
        for (y in 0 until height) {
            val rowStart = y * width
            var sumA = 0
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (i in -radius..radius) {
                val px = src[rowStart + i.coerceIn(0, width - 1)]
                sumA += (px ushr 24) and 0xFF
                sumR += (px ushr 16) and 0xFF
                sumG += (px ushr 8) and 0xFF
                sumB += px and 0xFF
            }
            for (x in 0 until width) {
                dst[rowStart + x] = ((sumA / div) shl 24) or ((sumR / div) shl 16) or
                    ((sumG / div) shl 8) or (sumB / div)
                val outPx = src[rowStart + (x - radius).coerceIn(0, width - 1)]
                val inPx = src[rowStart + (x + radius + 1).coerceIn(0, width - 1)]
                sumA += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
                sumR += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                sumG += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                sumB += (inPx and 0xFF) - (outPx and 0xFF)
            }
        }
    }

    /** 一维纵向盒式模糊（滑动窗口，边缘复制；窗口恒为 2r+1 项，除数恒为 2r+1）。 */
    private fun boxBlurVertical(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
        val div = radius * 2 + 1
        for (x in 0 until width) {
            var sumA = 0
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (i in -radius..radius) {
                val px = src[i.coerceIn(0, height - 1) * width + x]
                sumA += (px ushr 24) and 0xFF
                sumR += (px ushr 16) and 0xFF
                sumG += (px ushr 8) and 0xFF
                sumB += px and 0xFF
            }
            for (y in 0 until height) {
                dst[y * width + x] = ((sumA / div) shl 24) or ((sumR / div) shl 16) or
                    ((sumG / div) shl 8) or (sumB / div)
                val outPx = src[(y - radius).coerceIn(0, height - 1) * width + x]
                val inPx = src[(y + radius + 1).coerceIn(0, height - 1) * width + x]
                sumA += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
                sumR += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                sumG += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                sumB += (inPx and 0xFF) - (outPx and 0xFF)
            }
        }
    }

    /**
     * 高斯台阶残留比例（三处残差模型共用）：宽 2×halfWidth 的亮度台阶经
     * sigma 高斯模糊后峰值还剩的比例 = 2Φ(halfWidth/σ) − 1；σ=0 时
     * 高斯不抹，比例为 1。halfWidth 与 sigma 同单位（dp 或 px 皆可，
     * 只要一致）。结果钳在 0..1（CDF 之差理论上恒在此区间）。
     */
    private fun gaussianStepFactor(halfWidth: Double, sigma: Double): Double =
        if (sigma <= 0.0) 1.0
        else (normalCdf(halfWidth / sigma) - normalCdf(-halfWidth / sigma))
            .coerceIn(0.0, 1.0)

    /**
     * 标准正态 CDF（Abramowitz-Stegun 7.1.26，误差 < 1.5e-7），供
     * gaussianStepFactor 用；无 Android 依赖，可单测。
     */
    fun normalCdf(x: Double): Double {
        if (x == 0.0) return 0.5
        val ax = kotlin.math.abs(x)
        val t = 1.0 / (1.0 + 0.2316419 * ax)
        val poly = t * (0.319381530 + t * (-0.356563782 + t * (1.781477937 + t * (-1.821255978 + t * 1.330274429))))
        val phi = (1.0 / kotlin.math.sqrt(2.0 * Math.PI)) * kotlin.math.exp(-ax * ax / 2.0)
        val cdf = 1.0 - phi * poly
        return if (x > 0) cdf else 1.0 - cdf
    }

    /**
     * 卡片玻璃在高反差壁纸下的残差验算（纯函数）：壁纸是一道高 edgeHeight
     * （亮度 0..255）、表头与正文顶相距 separationDp、边缘居中的亮度台阶；
     * 高斯模糊（sigma = blurRadiusDp，RenderEffect 半径即 sigma）把它抹开，
     * 衬底 tintAlpha 再盖一层。返回（卡面表头-正文顶亮度差，卡面最大局部
     * 斜率／亮度每 dp）。
     *
     * 方框不回来的判据：亮度差 ≤ 12 且斜率 ≤ 0.40/dp。参照图雪地玻璃的
     * 斜率约 0.10/dp；2026-11-26 方框那版（模糊 26＋衬底 0.75）亮度差约
     * 19、斜率约 0.57/dp；578（衬底 0.95）亮度差约 4、斜率约 0.11/dp。
     * 587（模糊 80＋衬底 0.60）：亮度差约 10.5、斜率约 0.30/dp——在判据内，
     * 且透光 40%（578 只有 5%）。
     * 第五十八批注：本函数的 sigma 取名义 blur 值；22:04 实测有效模糊
     * ≈ 0，故 587 的预测值是“模糊如数落到屏上时”的值，不是真机渲染值。
     * 窄物体改走 cardGlassObjectResidual；当前雪地壁纸无 148 亮度的锐利
     * 台阶（大尺度渐变仅约 35 亮度、且平滑），方框不是本批的约束项。
     */
    fun cardGlassEdgeResidual(
        blurRadiusDp: Float,
        tintAlpha: Float,
        edgeHeight: Float = 148f, // Bob 壁纸实测：暗红 82 → 粉红椭圆 230
        separationDp: Float = 36f, // 表头中心到正文顶约 80 图像像素 ≈ 36dp
    ): Pair<Float, Float> {
        val sigma = blurRadiusDp.toDouble().coerceAtLeast(1.0)
        val half = separationDp.toDouble() / 2.0
        // 边缘居中：正文顶在 +half、表头在 -half；模糊后各自的 CDF 值之差
        // 就是抹开后两点间还剩的台阶比例。
        val frac = gaussianStepFactor(half, sigma)
        val blurDiff = edgeHeight.toDouble() * frac
        // 最大局部斜率在边缘中心：高斯 PDF 峰值 × 边高 / sigma。
        val peakPdf = 1.0 / (sigma * kotlin.math.sqrt(2.0 * Math.PI))
        val blurSlope = edgeHeight.toDouble() * peakPdf
        val showThrough = (1.0 - tintAlpha.toDouble()).coerceIn(0.0, 1.0)
        return ((blurDiff * showThrough).toFloat() to (blurSlope * showThrough).toFloat())
    }
}
