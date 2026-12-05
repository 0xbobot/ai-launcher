package com.bobot.ailauncher.ui.glass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 玻璃试点批纯逻辑单测：分级降级链、文档参数标定、饱和矩阵、背景分类。 */
class GlassPolicyTest {

    private fun tier(
        sdk: Int,
        kind: GlassSurfaceKind = GlassSurfaceKind.STRONG,
        active: Boolean = true,
        powerSave: Boolean = false,
        lowBattery: Boolean = false,
        lowRam: Boolean = false,
    ) = GlassPolicy.resolveTier(sdk, kind, active, powerSave, lowBattery, lowRam)

    @Test
    fun `api below 31 always simulated`() {
        assertEquals(GlassTier.SIMULATED, tier(29))
        assertEquals(GlassTier.SIMULATED, tier(30, GlassSurfaceKind.MEDIUM))
    }

    @Test
    fun `api 31 and 32 strong surfaces fall back to medium`() {
        assertEquals(GlassTier.MEDIUM, tier(31))
        assertEquals(GlassTier.MEDIUM, tier(32))
        assertEquals(GlassTier.MEDIUM, tier(31, GlassSurfaceKind.MEDIUM))
    }

    @Test
    fun `api 33 strong surface gets strong, medium surface stays medium`() {
        assertEquals(GlassTier.STRONG, tier(33))
        assertEquals(GlassTier.STRONG, tier(35))
        assertEquals(GlassTier.MEDIUM, tier(34, GlassSurfaceKind.MEDIUM))
    }

    @Test
    fun `inactive desktop forces simulated (power saving gate)`() {
        assertEquals(GlassTier.SIMULATED, tier(34, active = false))
        assertEquals(GlassTier.SIMULATED, tier(34, GlassSurfaceKind.MEDIUM, active = false))
    }

    @Test
    fun `power save or low battery steps down one tier`() {
        assertEquals(GlassTier.MEDIUM, tier(34, powerSave = true))
        assertEquals(GlassTier.MEDIUM, tier(34, lowBattery = true))
        assertEquals(GlassTier.SIMULATED, tier(34, GlassSurfaceKind.MEDIUM, powerSave = true))
    }

    @Test
    fun `low ram steps down one tier, combined pressures reach simulated`() {
        assertEquals(GlassTier.MEDIUM, tier(34, lowRam = true))
        assertEquals(GlassTier.SIMULATED, tier(34, lowRam = true, powerSave = true))
        // 已是最低档不再下沉
        assertEquals(GlassTier.SIMULATED, GlassPolicy.run { GlassTier.SIMULATED.stepDown() })
    }

    @Test
    fun `strong textured params after v0-68-96 recalibration for real-device feedback`() {
        // Bob .94 真机反馈「完全没有玻璃的感觉」后的再标定：叠白大降、饱和
        // 上调、折射加宽加强、亮边提亮，并新增外侧暗描边。
        val p = GlassPolicy.paramsFor(GlassTier.STRONG, BackdropKind.TEXTURED)!!
        assertTrue("blur 24..28dp", p.blurRadiusDp in 24f..28f)
        assertTrue("saturation raised to ~1.45", p.saturation in 1.40f..1.50f)
        assertTrue("tint lowered to ~0.07", p.tintAlpha in 0.05f..0.10f)
        assertTrue("refraction strengthened", p.refractionDp >= 14f)
        assertTrue("refraction band widened", p.bandDp >= 26f)
        assertTrue("edge highlight raised", p.edgeTopAlpha >= 0.70f)
        assertTrue("outer rim present on textured", p.rimAlpha > 0f)
        val m = GlassPolicy.paramsFor(GlassTier.MEDIUM, BackdropKind.TEXTURED)!!
        assertTrue("medium tint lowered too", m.tintAlpha in 0.05f..0.10f)
        assertTrue("medium saturation matches strong", m.saturation == p.saturation)
    }

    @Test
    fun `flat backdrop is light frost - weaker refraction, heavier tint`() {
        val photo = GlassPolicy.paramsFor(GlassTier.STRONG, BackdropKind.TEXTURED)!!
        val paper = GlassPolicy.paramsFor(GlassTier.STRONG, BackdropKind.FLAT)!!
        assertTrue(paper.refractionDp < photo.refractionDp)
        assertTrue(paper.specularStrength < photo.specularStrength)
        assertTrue(paper.tintAlpha > photo.tintAlpha)
        assertTrue(paper.saturation < photo.saturation)
    }

    @Test
    fun `medium never refracts and simulated has no params`() {
        val m = GlassPolicy.paramsFor(GlassTier.MEDIUM, BackdropKind.TEXTURED)!!
        assertEquals(0f, m.refractionDp)
        assertTrue(m.blurRadiusDp in 24f..28f)
        assertNull(GlassPolicy.paramsFor(GlassTier.SIMULATED, BackdropKind.TEXTURED))
        assertNull(GlassPolicy.paramsFor(GlassTier.SIMULATED, BackdropKind.FLAT))
    }

    @Test
    fun `uniform glass skips sharp refraction layer - smart card has no 30dp boundary`() {
        // 根因（Bob 2026-11-26 实拍）：STRONG/TEXTURED 的 bandDp = 30f，
        // shader 只在边缘 30dp 带内画锐利层，中心只露模糊层，分界线压在
        // 表头文字下沿，读成卡内一个更透的方框。均匀玻璃（uniformGlass）
        // 跳过锐利层，整面只剩模糊层 + 叠色，分界线消失。
        val p = GlassPolicy.paramsFor(GlassTier.STRONG, BackdropKind.TEXTURED)!!
        assertEquals(30f, p.bandDp)
        // 默认（Dock 等）：强玻璃 + shader 可用 → 画锐利层，边缘带保留。
        assertTrue(
            GlassPolicy.useSharpRefraction(GlassTier.STRONG, true, false)
        )
        // 均匀玻璃（智能卡片）：同样强玻璃 + shader 可用 → 不画锐利层。
        assertFalse(
            GlassPolicy.useSharpRefraction(GlassTier.STRONG, true, true)
        )
        // 无 shader 可用时本来就不画锐利层（与 uniformGlass 无关）。
        assertFalse(
            GlassPolicy.useSharpRefraction(GlassTier.STRONG, false, false)
        )
        assertFalse(
            GlassPolicy.useSharpRefraction(GlassTier.STRONG, false, true)
        )
    }

    @Test
    fun `dock uses uniform glass - bottom edge has no sharp band`() {
        // 根因（Bob 2026-11-30 22:14 实拍，22:04 明天一览截图）：
        // Dock 左下底部一条约 1mm 横向细带。实测（924×2048 截图）：
        // 带顶 y1986（1px 锐边，亮度 148→122，跌 ~24）、带底即 Dock
        // 底边 y2005，带厚 19px ≈ 9dp；左重右轻（x100–250 跌 ~24–28，
        // x550 以后 ~0）；只在 Dock 内，壁纸同位置平滑无台阶。
        // 锐利层（AGSL shader）是全仓唯一锐内容层：模糊／叠色／
        // dockLight 渐变（对角／高光／出口）全是平滑的，不可能画出
        // 1px 锐边；锐利层在边缘 30dp 带内画锐利壁纸（bandDp=30），
        // 把壁纸的锐边（雪道／阴影界）透出来，落在底边成细带。
        // Dock 传 uniformGlass=true 跳过锐利层，整面只剩模糊层＋
        // 叠色＋dockLight 光影，细带消失；与智能卡片 575 同机制
        // （卡内 30dp 分界线）。Dock 的调用点在 PullUpDock.kt。
        assertFalse(
            GlassPolicy.useSharpRefraction(GlassTier.STRONG, true, true)
        )
        // 对照：Dock 若不传 uniformGlass（默认 false），同样强玻璃＋
        // shader 可用 → 画锐利层，底边细带就回来。
        assertTrue(
            GlassPolicy.useSharpRefraction(GlassTier.STRONG, true, false)
        )
    }

    @Test
    fun `dock keeps strong glass params with uniform glass - only sharp layer is skipped`() {
        // 均匀玻璃只关锐利层一扇门，不降档、不改参数：Dock 仍是
        // STRONG/TEXTURED（模糊 26、叠色 0.07、折射 16、带宽 30），
        // 对角／高光／出口／暖核（dockLight）与模糊层一字不动；
        // 拿掉的只是边缘 30dp 带内的锐利折射＋镜面。若哪天有人把
        // Dock 的 tier 或 params 改了，本测试先拦住。
        val p = GlassPolicy.paramsFor(GlassTier.STRONG, BackdropKind.TEXTURED)!!
        assertEquals(26f, p.blurRadiusDp)
        assertEquals(0.07f, p.tintAlpha)
        assertEquals(16f, p.refractionDp)
        assertEquals(30f, p.bandDp)
    }

    @Test
    fun `non-strong tiers never draw sharp refraction regardless of uniform flag`() {
        // 中玻璃本来就没有锐利层（refractionDp = 0、bandDp = 0），
        // uniformGlass 开关不改变它的行为；模拟档无参数也不画。
        assertFalse(
            GlassPolicy.useSharpRefraction(GlassTier.MEDIUM, true, false)
        )
        assertFalse(
            GlassPolicy.useSharpRefraction(GlassTier.MEDIUM, true, true)
        )
        assertFalse(
            GlassPolicy.useSharpRefraction(GlassTier.SIMULATED, true, false)
        )
        assertFalse(
            GlassPolicy.useSharpRefraction(GlassTier.SIMULATED, true, true)
        )
        assertEquals(0f, GlassPolicy.paramsFor(GlassTier.MEDIUM, BackdropKind.TEXTURED)!!.bandDp)
    }

    @Test
    fun `saturation matrix identity at 1 and gray at 0`() {
        val id = GlassPolicy.saturationMatrix(1f)
        assertEquals(1f, id[0], 1e-6f)
        assertEquals(0f, id[1], 1e-6f)
        assertEquals(1f, id[6], 1e-6f)
        assertEquals(1f, id[12], 1e-6f)
        assertEquals(1f, id[18], 1e-6f)
        val gray = GlassPolicy.saturationMatrix(0f)
        // s=0：三行相同（都取亮度），输出与输入颜色无关只看亮度
        assertEquals(gray[0], gray[5], 1e-6f)
        assertEquals(gray[1], gray[6], 1e-6f)
        assertEquals(gray[2], gray[12], 1e-6f)
        // 1.35 时对角增益 > 1（增色）
        assertTrue(GlassPolicy.saturationMatrix(1.35f)[0] > 1f)
    }

    @Test
    fun `backdrop stats - solid color has zero variance`() {
        val solid = IntArray(64) { 0xFFF4F2EE.toInt() }
        val (std, sat) = GlassPolicy.backdropStats(solid)
        assertEquals(0f, std, 1e-3f)
        assertTrue(sat < 0.06f)
        assertEquals(BackdropKind.FLAT, GlassPolicy.classifyBackdrop(std, sat))
    }

    @Test
    fun `backdrop stats - two tone pattern is textured`() {
        val checker = IntArray(64) { i -> if (i % 2 == 0) 0xFF203040.toInt() else 0xFFF0D090.toInt() }
        val (std, sat) = GlassPolicy.backdropStats(checker)
        assertTrue(std > 8f)
        assertEquals(BackdropKind.TEXTURED, GlassPolicy.classifyBackdrop(std, sat))
    }

    @Test
    fun `backdrop stats - vivid single color photo-like patch is textured`() {
        // 纯色但高饱和（晚霞色块）：亮度无起伏但色彩强，不该判纸面
        val vivid = IntArray(64) { 0xFFE64A19.toInt() }
        val (std, sat) = GlassPolicy.backdropStats(vivid)
        assertTrue(sat > 0.06f)
        assertEquals(BackdropKind.TEXTURED, GlassPolicy.classifyBackdrop(std, sat))
    }

    @Test
    fun `empty pixels classify as flat`() {
        val (std, sat) = GlassPolicy.backdropStats(IntArray(0))
        assertEquals(BackdropKind.FLAT, GlassPolicy.classifyBackdrop(std, sat))
    }

    // ---------- v0.68.96 区域分类 ----------

    private fun argb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun `local detail - smooth gradient is near zero, checker is high`() {
        val w = 48
        val h = 48
        // 平滑竖直渐变（纸面）：相邻步差 < 1
        val gradient = IntArray(w * h) { i ->
            val y = i / w
            argb(200 + y / 4, 195 + y / 4, 185 + y / 4)
        }
        assertTrue(GlassPolicy.localDetail(gradient, w, h) < GlassPolicy.DETAIL_TEXTURED_MIN)
        // 棋盘纹理：每步差都大
        val checker = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            if ((x + y) % 2 == 0) argb(128, 128, 128) else argb(96, 96, 96)
        }
        assertTrue(GlassPolicy.localDetail(checker, w, h) >= GlassPolicy.DETAIL_TEXTURED_MIN)
    }

    @Test
    fun `photo with real texture never classifies flat even when global stats are diluted`() {
        // 复现 Bob 壁纸的误判结构：整图大面积平滑低饱和（灰），只有底部一条带
        // 有真实纹理（灰色棋盘：饱和 0、与全局同亮度带）——整图统计 std<8、
        // sat<0.06 会判 FLAT，但底部带必须判 TEXTURED。
        val w = 48
        val h = 48
        val px = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            if (y >= h * 5 / 6) {
                if ((x + y) % 2 == 0) argb(128, 128, 128) else argb(112, 112, 112)
            } else {
                argb(120, 120, 120)
            }
        }
        val (gStd, gSat) = GlassPolicy.backdropStats(px)
        assertEquals(
            "precondition: global rule dilutes to FLAT",
            BackdropKind.FLAT, GlassPolicy.classifyBackdrop(gStd, gSat)
        )
        val bands = GlassPolicy.classifyBands(px, w, h)
        assertEquals(GlassPolicy.BACKDROP_BANDS, bands.size)
        assertEquals("bottom band sees the texture", BackdropKind.TEXTURED, bands.last())
        assertEquals(BackdropKind.TEXTURED, GlassPolicy.overallKind(bands))
        assertEquals(
            BackdropKind.TEXTURED,
            GlassPolicy.kindAtFraction(bands, 0.95f)
        )
    }

    @Test
    fun `paper gradient classifies flat in every band`() {
        val w = 48
        val h = 48
        // 暖纸渐变：上亮下略暗、无纹理、低饱和
        val paper = IntArray(w * h) { i ->
            val y = i / w
            val t = y * 10 / h
            argb(244 - t, 242 - t, 238 - t)
        }
        val bands = GlassPolicy.classifyBands(paper, w, h)
        assertTrue(bands.all { it == BackdropKind.FLAT })
        assertEquals(BackdropKind.FLAT, GlassPolicy.overallKind(bands))
    }

    @Test
    fun `sky over mountains - dock band textured while sky band stays calm`() {
        // Bob 的壁纸结构：上部平滑浅蓝天（低纹理），下部远山（噪点纹理）。
        val w = 48
        val h = 48
        val px = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            if (y < h * 3 / 5) {
                // 浅蓝天：平滑渐变
                argb(168 + y / 6, 198 + y / 6, 228)
            } else {
                // 远山：蓝绿基底 + 确定性噪点（模拟树冠/山脊纹理）
                val noise = ((x * 31 + y * 17) % 23) - 11
                argb(86 + noise, 116 + noise, 84 + noise)
            }
        }
        val bands = GlassPolicy.classifyBands(px, w, h)
        assertEquals("dock band (bottom) is textured", BackdropKind.TEXTURED, bands.last())
        assertEquals(BackdropKind.TEXTURED, GlassPolicy.kindAtFraction(bands, 0.92f))
    }

    @Test
    fun `classify bands guards bad input`() {
        val bands = GlassPolicy.classifyBands(IntArray(0), 0, 0)
        assertEquals(GlassPolicy.BACKDROP_BANDS, bands.size)
        assertTrue(bands.all { it == BackdropKind.FLAT })
        assertEquals(BackdropKind.FLAT, GlassPolicy.kindAtFraction(emptyList(), 0.5f))
    }

    // ---- 简报自适应字色用带亮度（线性光）----

    @Test
    fun `band luminance of solid colors`() {
        val black = GlassPolicy.bandLuminance(IntArray(36) { argb(0, 0, 0) }, 6, 6)
        assertEquals(GlassPolicy.BACKDROP_BANDS, black.size)
        assertTrue(black.all { it.mean == 0f && it.stdDev == 0f })
        val white = GlassPolicy.bandLuminance(IntArray(36) { argb(255, 255, 255) }, 6, 6)
        assertTrue(white.all { it.mean == 1f && it.stdDev == 0f })
    }

    @Test
    fun `band luminance splits top and bottom halves`() {
        // 高 6 行 = 6 带，每带 1 行：上半白、下半黑。
        val px = IntArray(36) { i -> if (i / 6 < 3) argb(255, 255, 255) else argb(0, 0, 0) }
        val bands = GlassPolicy.bandLuminance(px, 6, 6)
        assertTrue(bands.take(3).all { it.mean == 1f })
        assertTrue(bands.drop(3).all { it.mean == 0f })
    }

    @Test
    fun `band luminance guards bad input`() {
        val bands = GlassPolicy.bandLuminance(IntArray(0), 0, 0)
        assertEquals(GlassPolicy.BACKDROP_BANDS, bands.size)
        assertTrue(bands.all { it.mean == 0f })
    }

    @Test
    fun `band luminance region ignores pixels outside the text zone`() {
        // 宽 10：左 4 列黑、右 6 列白——整幅宽均值 0.6，左 40% 区域均值 0。
        val px = IntArray(60) { i -> if (i % 10 < 4) argb(0, 0, 0) else argb(255, 255, 255) }
        val full = GlassPolicy.bandLuminance(px, 10, 6)
        assertTrue(full.all { it.mean == 0.6f })
        val left = GlassPolicy.bandLuminanceRegion(px, 10, 6, 0f, 0.4f)
        assertEquals(GlassPolicy.BACKDROP_BANDS, left.size)
        assertTrue(left.all { it.mean == 0f && it.stdDev == 0f })
        assertTrue(
            GlassPolicy.bandLuminanceRegion(px, 10, 6, 0.4f, 0.4f)
                .all { it.mean == 0f && it.stdDev == 0f }
        )
    }

    @Test
    fun `relative luminance and contrast ratio follow WCAG`() {
        assertEquals(0.0, GlassPolicy.relativeLuminance(argb(0, 0, 0)), 1e-9)
        assertEquals(1.0, GlassPolicy.relativeLuminance(argb(255, 255, 255)), 1e-9)
        assertEquals(
            21.0,
            GlassPolicy.contrastRatio(1.0, 0.0),
            1e-9
        )
        // 深铜金刊头在白底上必须过 4.5（亮底字色档的金色替代）。
        val bronze = GlassPolicy.relativeLuminance(0xFF7A5F0F.toInt())
        assertTrue(
            "bronze on white must pass 4.5, was ${GlassPolicy.contrastRatio(bronze, 1.0)}",
            GlassPolicy.contrastRatio(bronze, 1.0) >= 4.5
        )
    }

    // ---- 智能卡片专属玻璃（第五十七批，Bob 2026-11-30：改成参照图的质感） ----

    @Test
    fun `card glass params match the reference look`() {
        // 参照图（雪地玻璃收纳筐）：很透、模糊柔和、只有顶部一圈细亮边；
        // 筐内饱和与壁纸基本一致（无增色），无折射／无镜面／无边缘带。
        val p = GlassPolicy.cardGlassParams()
        assertEquals(80f, p.blurRadiusDp, 0.001f)
        assertEquals(1.20f, p.saturation, 0.001f)
        assertEquals(0.07f, p.tintAlpha, 0.001f)
        assertEquals(0f, p.refractionDp, 0.001f)
        assertEquals(0f, p.specularStrength, 0.001f)
        assertEquals(0f, p.bandDp, 0.001f)
        assertEquals(0.75f, p.edgeTopAlpha, 0.001f)
        assertEquals(0.14f, p.rimAlpha, 0.001f)
    }

    @Test
    fun `normal cdf matches standard values`() {
        assertEquals(0.5, GlassPolicy.normalCdf(0.0), 1e-6)
        assertEquals(0.8413, GlassPolicy.normalCdf(1.0), 1e-4)
        assertEquals(0.9750, GlassPolicy.normalCdf(1.96), 1e-4)
        assertEquals(0.1587, GlassPolicy.normalCdf(-1.0), 1e-4)
    }

    @Test
    fun `card glass edge residual is within the no-rectangle criterion`() {
        // 方框不回来的判据（GlassPolicy.cardGlassEdgeResidual 的 KDoc）：
        // 高反差壁纸（暗红 82 → 粉红椭圆 230，边高 148）下卡面亮度差 ≤ 12
        // 且最大局部斜率 ≤ 0.40/dp。这是 587 的参数组合（模糊 80dp＋衬底
        // 0.60），作为一维台阶模型的回归参照保留——注意 sigma 取名义值，
        // 22:04 实测有效模糊 ≈ 0，故它不是真机渲染值；窄物体改走
        // cardGlassObjectResidual（见下）。
        val (diff, slope) = GlassPolicy.cardGlassEdgeResidual(
            blurRadiusDp = 80f,
            tintAlpha = 0.60f
        )
        assertTrue("card diff $diff must be <= 12", diff <= 12f)
        assertTrue("card slope $slope must be <= 0.40/dp", slope <= 0.40f)
        assertTrue("card diff $diff must be > 0", diff > 0f)
        assertTrue("card slope $slope must be > 0", slope > 0f)
    }

    @Test
    fun `old glass params fail the no-rectangle criterion`() {
        // 回归对照：2026-11-26 方框那版（模糊 26dp＋衬底 0.75）的高反差
        // 壁纸残差超出判据——只降衬底不加模糊，方框一定回来；本批的
        // 模糊 80dp 是方框不回来的关键，不是衬底一个数。
        val (diff, slope) = GlassPolicy.cardGlassEdgeResidual(
            blurRadiusDp = 26f,
            tintAlpha = 0.75f
        )
        assertTrue("old diff $diff must be > 12", diff > 12f)
        assertTrue("old slope $slope must be > 0.40/dp", slope > 0.40f)
    }

    @Test
    fun `578 opaque tier residual is tiny but opaque`() {
        // 578（衬底 0.95）的残差确实很小（约 4），但透光只有 5%。
        // 第五十八批注：587（衬底 0.60）想靠透光 40% 换玻璃味，结果教堂
        // 藏不住——22:04 实测有效模糊 ≈ 0，衬底才是工作的杠杆；本批衬底
        // 回到 0.90（透光约 10%），不是回到 578 的 0.95：0.90 已够把教堂
        // 残差压到目标内（见 cardGlassObjectResidual 验算），多留 5% 透光。
        val (diff, _) = GlassPolicy.cardGlassEdgeResidual(
            blurRadiusDp = 26f,
            tintAlpha = 0.95f
        )
        assertTrue("578 diff $diff must be <= 12", diff <= 12f)
        // 透光＝1－衬底：578 的 0.95 只透 5%，本批的 0.90 透 10%。
        // Float 减法不精确，用容差比，不用 ==。
        assertEquals(0.05f, 1f - 0.95f, 0.001f)
        assertEquals(0.10f, 1f - 0.90f, 0.001f)
    }

    // ---- 二维独立物体残差（第五十八批，Bob 2026-11-30 22:04 实拍） ----

    @Test
    fun `object residual tower at tint 060 matches the screenshot`() {
        // 22:04 图实测：塔身 35 图像像素宽 ≈ 16dp、与雪地对比 +110；
        // 衬底 0.60＋有效模糊 0（实测）→ 卡面 +41，实测 +40，模型与真机吻合。
        // 这是本批的基线：模糊没起作用，衬底才是工作的杠杆。
        val residual = GlassPolicy.cardGlassObjectResidual(
            effectiveBlurDp = GlassPolicy.CARD_GLASS_MEASURED_EFFECTIVE_BLUR_DP,
            tintAlpha = 0.60f,
            objectWidthDp = 16f,
            objectContrast = 110f
        )
        assertEquals(41f, residual, 2f)
    }

    @Test
    fun `object residual tower at tint 090 is about ten`() {
        // 本批（衬底 0.90＋有效模糊 0）：塔身残差约 +10，形状基本看不出来；
        // 透光 (1-0.90)×(1-0.07) ≈ 0.093。
        val residual = GlassPolicy.cardGlassObjectResidual(
            effectiveBlurDp = GlassPolicy.CARD_GLASS_MEASURED_EFFECTIVE_BLUR_DP,
            tintAlpha = 0.90f,
            objectWidthDp = 16f,
            objectContrast = 110f
        )
        assertEquals(10f, residual, 2f)
        assertTrue("tower residual $residual must be < 12", residual < 12f)
    }

    @Test
    fun `object residual trunk at tint 090 is about minus six`() {
        // 树干 10–20px 宽 ≈ 6dp、对比 −65：衬底 0.60 时残差 −24（实测 −23），
        // 衬底 0.90 时约 −6。
        val at060 = GlassPolicy.cardGlassObjectResidual(
            effectiveBlurDp = GlassPolicy.CARD_GLASS_MEASURED_EFFECTIVE_BLUR_DP,
            tintAlpha = 0.60f,
            objectWidthDp = 6f,
            objectContrast = -65f
        )
        assertEquals(-24f, at060, 2f)
        val at090 = GlassPolicy.cardGlassObjectResidual(
            effectiveBlurDp = GlassPolicy.CARD_GLASS_MEASURED_EFFECTIVE_BLUR_DP,
            tintAlpha = 0.90f,
            objectWidthDp = 6f,
            objectContrast = -65f
        )
        assertEquals(-6f, at090, 2f)
    }

    @Test
    fun `object residual nominal blur 80 would have hidden the tower`() {
        // 反事实：若名义模糊 80dp 真落到屏上，塔身在衬底 0.60 下只剩约 +3，
        // 587 本该是干净的；实测 +40 证实模糊没起作用——缺的是模糊，不是衬底。
        val residual = GlassPolicy.cardGlassObjectResidual(
            effectiveBlurDp = 80f,
            tintAlpha = 0.60f,
            objectWidthDp = 16f,
            objectContrast = 110f
        )
        assertEquals(3f, residual, 1.5f)
    }

    @Test
    fun `object residual zero blur is the conservative case`() {
        // 有效模糊 0 时残留比例为 1（最大）；任何正模糊只会减小残差。
        // 塔身在衬底 0.90 下：模糊 0 → +10，模糊 5dp → 更小。
        val atZero = GlassPolicy.cardGlassObjectResidual(
            effectiveBlurDp = 0f, tintAlpha = 0.90f,
            objectWidthDp = 16f, objectContrast = 110f
        )
        val atFive = GlassPolicy.cardGlassObjectResidual(
            effectiveBlurDp = 5f, tintAlpha = 0.90f,
            objectWidthDp = 16f, objectContrast = 110f
        )
        assertTrue("blur 5 must beat blur 0: $atFive < $atZero", atFive < atZero)
        assertEquals(10f, atZero, 1f)
    }

    @Test
    fun `tint 090 brings card stddev to about three`() {
        // 22:04 图无文字带标准差 11.7（教堂残差）；衬底 0.60→0.90 后
        // 壁纸贡献按透光比缩放：(1-0.90)×(1-0.07) / ((1-0.60)×(1-0.07))
        // = 0.10/0.40 = 0.25，标准差 11.7×0.25 ≈ 2.9，回到参照图 ~3 的水平。
        // （33.4 是整卡含黑字的标准差，文字本就该锐利，不列入此判据。）
        val ratio = (1f - 0.90f) / (1f - 0.60f)
        val predicted = 11.7f * ratio
        assertEquals(2.9f, predicted, 0.5f)
        assertTrue("predicted stddev $predicted must be <= 3.5", predicted <= 3.5f)
    }

    // ---- 第六十二批：Dock 底边细带真因（出口光矩形被变换切底）----
    //
    // Bob 2026-12-05 实测：换任何壁纸细带都在同样位置（Dock 底边
    // 上方约 19px、左重右轻），推翻壁纸锐边归因。真因：左下出口光
    // 在 scale(1.6, 0.55, pivot=(0.13W, 0.90H)) 下 drawRect 默认只画
    // 元素矩形，变换后覆盖底边只到 0.955H，底下条带无出口光、
    // 渐变被硬切。以下锁死新矩形的覆盖几何。

    @Test
    fun `exit light rect covers full element after stretch transform`() {
        // Bob 真机几何：玻璃 840×420px（320×160dp，密度 2.625），
        // 出口中心 (0.13, 0.90)，拉伸 (1.6, 0.55)。新矩形变换后
        // 必须盖满整个元素四边，尤其底边不得再停在 0.955H。
        val w = 840f
        val h = 420f
        val cx = 0.13f * w
        val cy = 0.90f * h
        val rect = GlassPolicy.dockExitLightDrawRect(w, h, 0.13f, 0.90f, 1.6f, 0.55f)
        val coveredLeft = cx + (rect.left - cx) * 1.6f
        val coveredRight = cx + (rect.left + rect.width - cx) * 1.6f
        val coveredTop = cy + (rect.top - cy) * 0.55f
        val coveredBottom = cy + (rect.top + rect.height - cy) * 0.55f
        assertTrue("left $coveredLeft <= 0", coveredLeft <= 0f)
        assertTrue("right $coveredRight >= $w", coveredRight >= w)
        assertTrue("top $coveredTop <= 0", coveredTop <= 0f)
        assertTrue("bottom $coveredBottom >= $h", coveredBottom >= h)
    }

    @Test
    fun `old exit rect bottom stopped at 0955 of height`() {
        // 缺陷几何存档：元素矩形经 scaleY=0.55（pivot 0.90H）后
        // 底边 = 0.90H + 0.10H×0.55 = 0.955H，距底 0.045H；
        // H=420px 时 18.9px，与实测细带距 Dock 底边 19px 一致
        // （玻璃顶 y1587、细带边 y1987.5、底边 y2006.5）。
        val h = 420f
        val oldBottom = 0.90f * h + (h - 0.90f * h) * 0.55f
        assertEquals(0.955f * h, oldBottom, 0.01f)
        assertEquals(18.9f, h - oldBottom, 0.1f)
    }

    @Test
    fun `exit light rect extends below element bottom before transform`() {
        // 修法方向锁死：stretchY<1 时变换前矩形底边必须伸到元素
        // 底边之下（420 + 42/0.55 ≈ 456），变换后才盖得到底边；
        // 旧画法矩形底边恰在 420，变换后只到 401，细带由此来。
        // 水平方向 stretchX>1，变换前矩形反而比元素窄（逆变换
        // 原像），变换后仍盖满全宽——覆盖判据看变换后（上一项），
        // 不看变换前是否包含元素矩形。
        val rect = GlassPolicy.dockExitLightDrawRect(840f, 420f, 0.13f, 0.90f, 1.6f, 0.55f)
        assertTrue("bottom ${rect.top + rect.height} > 420", rect.top + rect.height > 420f)
        assertTrue("top ${rect.top} < 0", rect.top < 0f)
        // 矩形必须包含出口中心，渐变峰值区不被矩形切掉。
        assertTrue(rect.left <= 0.13f * 840f && 0.13f * 840f <= rect.left + rect.width)
        assertTrue(rect.top <= 0.90f * 420f && 0.90f * 420f <= rect.top + rect.height)
    }

    @Test
    fun `exit light rect with unit stretch stays element sized`() {
        // 无拉伸时矩形约等于元素矩形（只多 2px 防缝外扩），
        // 不无谓放大绘制范围。
        val rect = GlassPolicy.dockExitLightDrawRect(840f, 420f, 0.13f, 0.90f, 1f, 1f)
        assertEquals(844f, rect.width, 0.01f)
        assertEquals(424f, rect.height, 0.01f)
    }

    @Test
    fun `separate blur saturation only for dock`() {
        // 拆链路只给 Dock（dockLight 非空）；卡片（dockLight 为空）保持
        // 链式原样，一字不动。
        assertTrue(GlassPolicy.useSeparateBlurSaturation(hasDockLight = true))
        assertFalse(GlassPolicy.useSeparateBlurSaturation(hasDockLight = false))
    }

    @Test
    fun `uniform glass skips sharp refraction`() {
        // uniformGlass=true 时锐利层必须跳过（589 的开关本身没坏——
        // 23:06 图上细带还在，错的是归因不是开关）。
        assertFalse(
            GlassPolicy.useSharpRefraction(
                GlassTier.STRONG, shaderAvailable = true, uniformGlass = true
            )
        )
        assertTrue(
            GlassPolicy.useSharpRefraction(
                GlassTier.STRONG, shaderAvailable = true, uniformGlass = false
            )
        )
    }

    // ---- 第六十一批：预模糊壁纸（Dock 专用，不依赖 RenderEffect）----

    @Test
    fun `pre-blurred wallpaper gate is dock only`() {
        // 只给 Dock（dockLight 非空）且预模糊位图已就绪；卡片（dockLight
        // 为空）永远走原 RenderEffect 路，一字不动；位图未就绪回落原路。
        assertTrue(GlassPolicy.usePreBlurredWallpaper(hasDockLight = true, blurredAvailable = true))
        assertFalse(GlassPolicy.usePreBlurredWallpaper(hasDockLight = true, blurredAvailable = false))
        assertFalse(GlassPolicy.usePreBlurredWallpaper(hasDockLight = false, blurredAvailable = true))
        assertFalse(GlassPolicy.usePreBlurredWallpaper(hasDockLight = false, blurredAvailable = false))
    }

    @Test
    fun `pre-blur effective blur is about 26dp`() {
        // 等效 sigma 约 27dp（贴近 Dock 名义 26dp）。注：细带真因
        // 已查明与模糊无关（第六十二批，出口光矩形切底），本断言
        // 只锁预模糊自身的等效模糊量级，供将来拿到壁纸像素时参考。
        val effective = GlassPolicy.preBlurEffectiveBlurDp(density = 2.625f)
        assertEquals(27.3f, effective, 1.0f)
    }

    @Test
    fun `pre-blurred wallpaper erases a 1px step edge`() {
        // 端到端（纯函数）：320×320 灰图，一条 26 高的 1px 竖直台阶
        // （08:25 图 Dock 底边 y1987 的实测幅值），经下采样＋饱和＋栈模糊，
        // 再双线性放回原尺寸（模拟 drawImage 的缩放绘制）后，相邻 1px
        // 的最大亮度台阶必须 < 3（不可见）。台阶落在下采样块边界上，
        // 是下采样最不利的情况（块内不稀释）。
        val w = 320
        val h = 320
        val pixels = IntArray(w * h) { i ->
            val y = if (i % w < 160) 150 else 124
            (0xFF shl 24) or (y shl 16) or (y shl 8) or y
        }
        val pre = GlassPolicy.preBlurredWallpaper(pixels, w, h)
        val up = bilinearUpscale(pre.pixels, pre.width, pre.height, w, h)
        var maxStep = 0f
        for (y in 0 until h) {
            for (x in 0 until w - 1) {
                val step = kotlin.math.abs(luminance(up[y * w + x]) - luminance(up[y * w + x + 1]))
                if (step > maxStep) maxStep = step
            }
        }
        assertTrue("1px step after pre-blur must be invisible (<3), was $maxStep", maxStep < 3f)
    }

    @Test
    fun `pre-blurred wallpaper preserves large-scale color`() {
        // 大尺度色彩不能被抹平：左半暖、右半冷的两块宽色块，离边界
        // 120px 处的 R−B 色差要保留 85% 以上（玻璃仍透出壁纸的大色块，
        // 只抹掉细带这类 1px 锐边）。
        val w = 320
        val h = 320
        val pixels = IntArray(w * h) { i ->
            val x = i % w
            if (x < 160) (0xFF shl 24) or (200 shl 16) or (120 shl 8) or 60
            else (0xFF shl 24) or (60 shl 16) or (120 shl 8) or 200
        }
        val pre = GlassPolicy.preBlurredWallpaper(pixels, w, h)
        val up = bilinearUpscale(pre.pixels, pre.width, pre.height, w, h)
        var sumRB = 0.0
        var count = 0
        for (y in 0 until h) {
            for (x in 20..60) {
                val px = up[y * w + x]
                sumRB += ((px shr 16) and 0xFF) - (px and 0xFF)
                count++
            }
        }
        val meanRB = sumRB / count
        assertTrue("large-scale color must survive: R-B $meanRB > 119", meanRB > 119.0)
    }

    @Test
    fun `saturation is baked into pixels`() {
        // 饱和矩阵逐像素乘进：R200/G100/B50 经 1.45 增色后约 R237/G92/B20，
        // alpha 不变。这是预模糊路「绘制期不再走颜色滤镜」的前提——
        // 饱和已在 CPU 步骤里落进像素。
        val px = (0xFF shl 24) or (200 shl 16) or (100 shl 8) or 50
        val out = GlassPolicy.saturatePixels(intArrayOf(px), saturation = 1.45f)
        assertEquals(1, out.size)
        val got = out[0]
        assertEquals(255, (got ushr 24) and 0xFF)
        assertEquals(237f, ((got shr 16) and 0xFF).toFloat(), 1f)
        assertEquals(92f, ((got shr 8) and 0xFF).toFloat(), 1f)
        assertEquals(20f, (got and 0xFF).toFloat(), 1f)
    }

    @Test
    fun `pre-blurred wallpaper leaves flat areas unchanged`() {
        // 平坦区不能被模糊带偏：均匀灰图经全流程后每像素仍是原值 ±1
        //（下采样均值、饱和（灰图无色可增）、栈模糊（均匀区）都不该改值）。
        // 这是滑动窗口除数（恒为 2r+1）与边缘复制正确的直接证据。
        val w = 64
        val h = 64
        val pixels = IntArray(w * h) {
            (0xFF shl 24) or (150 shl 16) or (150 shl 8) or 150
        }
        val pre = GlassPolicy.preBlurredWallpaper(pixels, w, h)
        for (px in pre.pixels) {
            assertEquals(150f, ((px shr 16) and 0xFF).toFloat(), 1f)
            assertEquals(150f, ((px shr 8) and 0xFF).toFloat(), 1f)
            assertEquals(150f, (px and 0xFF).toFloat(), 1f)
        }
    }

    @Test
    fun `pre-blurred wallpaper downscale size and scale`() {
        // 下采样尺寸与缩放：320 → 40（1/8），scale = 0.125；非整除
        // 尺寸（322）向下取整 40，不崩。绘制期用此 scale 换算 src 矩形。
        val pre = GlassPolicy.preBlurredWallpaper(IntArray(320 * 320) { 0xFF000000.toInt() }, 320, 320)
        assertEquals(40, pre.width)
        assertEquals(40, pre.height)
        assertEquals(0.125f, pre.scale, 0.001f)
        val odd = GlassPolicy.preBlurredWallpaper(IntArray(322 * 322) { 0xFF000000.toInt() }, 322, 322)
        assertEquals(40, odd.width)
        assertEquals(40, odd.height)
    }

    /** 双线性放大（测试用，模拟 drawImage 的缩放绘制）：把下采样图放回原尺寸。 */
    private fun bilinearUpscale(pixels: IntArray, width: Int, height: Int, outW: Int, outH: Int): IntArray {
        val out = IntArray(outW * outH)
        for (y in 0 until outH) {
            val sy = (y + 0.5f) * height / outH - 0.5f
            val y0 = sy.toInt().coerceIn(0, height - 1)
            val y1 = (y0 + 1).coerceIn(0, height - 1)
            val fy = (sy - y0).coerceIn(0f, 1f)
            for (x in 0 until outW) {
                val sx = (x + 0.5f) * width / outW - 0.5f
                val x0 = sx.toInt().coerceIn(0, width - 1)
                val x1 = (x0 + 1).coerceIn(0, width - 1)
                val fx = (sx - x0).coerceIn(0f, 1f)
                fun chan(shift: Int): Int {
                    val c00 = (pixels[y0 * width + x0] shr shift) and 0xFF
                    val c10 = (pixels[y0 * width + x1] shr shift) and 0xFF
                    val c01 = (pixels[y1 * width + x0] shr shift) and 0xFF
                    val c11 = (pixels[y1 * width + x1] shr shift) and 0xFF
                    val top = c00 + (c10 - c00) * fx
                    val bot = c01 + (c11 - c01) * fx
                    return (top + (bot - top) * fy).toInt()
                }
                out[y * outW + x] = (0xFF shl 24) or (chan(16) shl 16) or (chan(8) shl 8) or chan(0)
            }
        }
        return out
    }

    /** 亮度（与 GlassPolicy.backdropStats 同权重 0.213/0.715/0.072）。 */
    private fun luminance(px: Int): Float {
        val r = (px shr 16) and 0xFF
        val g = (px shr 8) and 0xFF
        val b = px and 0xFF
        return 0.213f * r + 0.715f * g + 0.072f * b
    }
}
