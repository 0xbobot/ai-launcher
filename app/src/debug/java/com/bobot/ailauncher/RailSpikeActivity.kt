package com.bobot.ailauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bobot.ailauncher.ui.theme.AILauncherType
import java.io.File
import java.util.Locale

/**
 * rail 竖屏全字母 spike（rail-full-spike 分支专用，debug 源集，永不合入 main）。
 *
 * 目的：实测 14sp 无衬线大写字母在 LineHeightStyle.Trim.Both +
 * includeFontPadding=false 下的段落盒高，并把字母放进不同高度的槽里
 * 渲染截图，逐像素看 A/O/Z/Q/J/G 顶底是否被槽边切掉，为全字母门槛
 * 下调提供实测依据（不许只凭公式承诺）。
 *
 * 渲染复刻 WaveRail 全字母槽的约束形态：槽 Box 给精确高度约束、
 * Alignment.Center 居中，Text 不加显式高度覆盖，带 graphicsLayer
 * （与 WaveRail 字母 Text 同款 modifier 链，减去显式 height）。
 * 另附对照行：现行样式（不 trim）+ 显式高度 20dp×字号倍率，
 * 槽高 11.5/13.2/15dp，复刻 566 裁切条件，验证本 harness 能复现裁切。
 */
class RailSpikeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RailSpikeScreen() }
    }
}

private val SPIKE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ#"
private val SPIKE_RENDER_CHARS = listOf("A", "O", "Z", "Q", "J", "G")
private val SPIKE_LANDING_SLOT_DP = listOf(13.2f, 14.0f, 15.0f, 16.0f, 18.7f)
private val SPIKE_CONTROL_SLOT_DP = listOf(11.5f, 13.2f, 15.0f)

private data class CharMeasure(
    val char: String,
    val trimBoxDp: Float,
    val controlBoxDp: Float,
    val trimFirstBaselineDp: Float,
    val trimLineTopDp: Float,
    val trimLineBottomDp: Float,
)

private data class GroupResult(
    val fontScale: Float,
    val density: Float,
    val measures: List<CharMeasure>,
) {
    val trimMaxDp: Float get() = measures.maxOf { it.trimBoxDp }
    val controlMaxDp: Float get() = measures.maxOf { it.controlBoxDp }
    fun of(c: String): CharMeasure = measures.first { it.char == c }
}

private fun fmt(v: Float): String = String.format(Locale.US, "%.2f", v)

@Composable
private fun RailSpikeScreen() {
    val context = LocalContext.current
    val baseDensity = LocalDensity.current.density
    val results = remember { mutableStateMapOf<Float, GroupResult>() }

    LaunchedEffect(results.size) {
        if (results.size == 2) {
            val sb = StringBuilder()
            sb.appendLine("rail-spike measured box heights (dp)")
            for (fs in listOf(1.0f, 1.3f)) {
                val r = results[fs] ?: continue
                sb.appendLine("fontScale=$fs density=${r.density}")
                sb.appendLine("trimMaxDp=${fmt(r.trimMaxDp)} controlMaxDp=${fmt(r.controlMaxDp)}")
                for (c in SPIKE_RENDER_CHARS) {
                    val m = r.of(c)
                    sb.appendLine(
                        "char=$c trimBoxDp=${fmt(m.trimBoxDp)} controlBoxDp=${fmt(m.controlBoxDp)}" +
                            " trimFirstBaselineDp=${fmt(m.trimFirstBaselineDp)}" +
                            " trimLineTopDp=${fmt(m.trimLineTopDp)}" +
                            " trimLineBottomDp=${fmt(m.trimLineBottomDp)}"
                    )
                }
                sb.appendLine(
                    "allTrimBoxDp=" + r.measures.joinToString(",") { "${it.char}:${fmt(it.trimBoxDp)}" }
                )
                sb.appendLine(
                    "allControlBoxDp=" +
                        r.measures.joinToString(",") { "${it.char}:${fmt(it.controlBoxDp)}" }
                )
            }
            val dir = context.getExternalFilesDir(null)
            if (dir != null) {
                File(dir, "rail-spike.txt").writeText(sb.toString())
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF9E9E9E))
            .padding(8.dp)
    ) {
        for (fs in listOf(1.0f, 1.3f)) {
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity, fontScale = fs)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    SpikeGroup(fontScale = fs) { results[fs] = it }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
        }
    }
}

@Composable
private fun SpikeGroup(fontScale: Float, onResult: (GroupResult) -> Unit) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()

    val trimStyle: TextStyle = AILauncherType.RailLabel.copy(
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Proportional,
            trim = LineHeightStyle.Trim.Both,
        ),
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val controlStyle: TextStyle = AILauncherType.RailLabel

    val result = remember(fontScale) {
        val measures = SPIKE_CHARS.map { ch ->
            val s = ch.toString()
            val trim = measurer.measure(text = s, style = trimStyle)
            val control = measurer.measure(text = s, style = controlStyle)
            CharMeasure(
                char = s,
                trimBoxDp = trim.size.height / density.density,
                controlBoxDp = control.size.height / density.density,
                trimFirstBaselineDp = trim.firstBaseline / density.density,
                trimLineTopDp = trim.getLineTop(0) / density.density,
                trimLineBottomDp = trim.getLineBottom(0) / density.density,
            )
        }
        GroupResult(fontScale = fontScale, density = density.density, measures = measures)
    }
    LaunchedEffect(result) { onResult(result) }

    val box = result.trimMaxDp
    // 槽高行：盒高±1/±2 + 落点槽高，按 0.1dp 去重排序；盒高行打 * 标记。
    val slotRows: List<Pair<Float, String>> = run {
        val raw = mutableListOf<Pair<Float, String>>()
        raw += (box - 2f) to "box-2"
        raw += (box - 1f) to "box-1"
        raw += box to "*box"
        raw += (box + 1f) to "box+1"
        raw += (box + 2f) to "box+2"
        SPIKE_LANDING_SLOT_DP.forEach { raw += it to "" }
        val seen = mutableSetOf<Int>()
        raw.sortedBy { it.first }.filter { (h, _) ->
            val key = Math.round(h * 10f)
            if (key in seen) false else { seen += key; true }
        }
    }

    Column {
        Text(
            text = "fontScale=$fontScale trimMax=${fmt(box)}dp " +
                "controlMax=${fmt(result.controlMaxDp)}dp",
            fontSize = 12.sp,
            color = Color.Black,
        )
        Text(
            text = SPIKE_RENDER_CHARS.joinToString("  ") {
                "$it=${fmt(result.of(it).trimBoxDp)}"
            },
            fontSize = 11.sp,
            color = Color.Black,
        )
        Spacer(modifier = Modifier.height(4.dp))
        for ((slotH, tag) in slotRows) {
            SlotRow(
                label = "${fmt(slotH)}dp $tag",
                slotHeightDp = slotH,
                style = trimStyle,
                explicitHeightDp = null,
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
        Text(
            text = "control: no-trim + explicit height ${fmt(20f * fontScale)}dp",
            fontSize = 11.sp,
            color = Color.Black,
        )
        Spacer(modifier = Modifier.height(2.dp))
        for (slotH in SPIKE_CONTROL_SLOT_DP) {
            SlotRow(
                label = "${fmt(slotH)}dp ctl",
                slotHeightDp = slotH,
                style = controlStyle,
                explicitHeightDp = 20f * fontScale,
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SlotRow(
    label: String,
    slotHeightDp: Float,
    style: TextStyle,
    explicitHeightDp: Float?,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = Color.Black,
            modifier = Modifier.width(86.dp),
        )
        for (ch in SPIKE_RENDER_CHARS) {
            Box(
                modifier = Modifier
                    .size(width = 48.dp, height = slotHeightDp.dp)
                    .background(Color.White)
                    .border(width = 1.dp, color = Color.Red),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ch,
                    style = style,
                    color = Color.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .then(
                            if (explicitHeightDp != null) {
                                Modifier.height(explicitHeightDp.dp)
                            } else {
                                Modifier
                            }
                        )
                        .graphicsLayer { },
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
    }
}
