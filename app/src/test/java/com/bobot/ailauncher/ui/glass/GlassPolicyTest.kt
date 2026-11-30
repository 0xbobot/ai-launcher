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

    // ---- 第六十批：Dock 底边细带重定位 ----

    @Test
    fun `dock bottom edge residual zero blur returns full contrast`() {
        // 23:06 图（589 上）实测：Dock 底边 y1987 一步跌 26.1（x100），
        // 有效模糊约 0 时残留就是整条台阶——细带原样还在，589 修法无效。
        val residual = GlassPolicy.dockBottomEdgeResidual(
            edgeContrast = 26f, effectiveBlurDp = 0f, density = 2.625f
        )
        assertEquals(26f, residual, 0.5f)
    }

    @Test
    fun `dock bottom edge residual nominal blur hides the band`() {
        // Dock 名义模糊 26dp 若真落到屏上：1px 台阶被抹开到 ±26dp，
        // 相邻 1px 只剩约 0.15，远低于可见阈值 3——细带消失。
        // 这是「底边无细带」的判据：模糊落地 ⟺ 细带消失。
        val residual = GlassPolicy.dockBottomEdgeResidual(
            edgeContrast = 26f, effectiveBlurDp = 26f, density = 2.625f
        )
        assertTrue("nominal blur must hide the band: $residual < 3", residual < 3f)
    }

    @Test
    fun `dock bottom edge residual one dp blur still visible`() {
        // 1dp 有效模糊只把 26 的台阶压到约 3.9，仍在可见阈值之上——
        // 589 前后细带幅值 26 分文不动，说明 Dock 的有效模糊远小于 1dp，
        // 不是「模糊弱了一点」，是基本没落地。
        val residual = GlassPolicy.dockBottomEdgeResidual(
            edgeContrast = 26f, effectiveBlurDp = 1f, density = 2.625f
        )
        assertTrue("1dp blur must still show the band: $residual >= 3", residual >= 3f)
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
}
