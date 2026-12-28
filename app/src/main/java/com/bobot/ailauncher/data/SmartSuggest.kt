package com.bobot.ailauncher.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * 灯泡页「智能整理建议」（Bob 定：先加智能建议，手工添加后面再说；
 * 方案图 ai-page-bulb-smart-suggest-mockup.png 只做建议部分）。
 *
 * 两页说明行右入口统一「智能整理建议 ›」，入口常在（无 Key 也在）；
 * 点开在说明行下方页内展开建议区、再点收起，列表下移不跳走。
 *
 * 常用页：规则建议复用现有本地提名（[nominateCandidates] 的 hints
 * 解析成人话），无 Key 也给；有 Key 点开自动大模型分析补充（复用
 * [analyzeSuggestions] 流程/状态，不再单独「再分析一次」入口）。
 * 规则建议与大模型建议同为 [DockSuggestion]，采纳/忽略沿用
 * [DockSuggestionStore.markApplied] / markDismissed（图钉光晕采纳
 * 语义保留，忽略记 suppression 不再推）。
 *
 * AI 页：规则建议 = 名单/助手声明命中但被手动移出（mapping =
 * [AI_MAPPING_OUT]）的疑似 AI 应用（命中且未移出的本就自动进页，
 * 不用建议）；有 Key 大模型补充判断本机哪些应用是 AI 应用（只喂
 * 应用名 + 包名，不喂使用记录/内容，脱敏口径沿用现有）。采纳 =
 * 标记进列表（[CustomCategories.setMapping] 写 [AI_MAPPING_IN]），
 * 忽略 = 记下不再推（[AiSuggestIgnoreStore] 最小持久化）。
 *
 * 标记留作纠错：长按标记、行内灯泡开关保留，不当主入口文案。
 */

/** 建议来源：本机规则 / 大模型补充。 */
enum class SmartSuggestSource { RULE, LLM }

/** 建议区最多呈现条数（规则 + 大模型合并后；列表仍是主角）。 */
const val SMART_SUGGEST_MAX_ITEMS = 6

/** AI 页大模型一次最多补充条数。 */
const val AI_SUGGEST_MAX_ITEMS = 5

/** AI 页大模型候选应用上限（只喂名 + 包名，控制 payload 体积）。 */
const val AI_SUGGEST_MAX_CANDIDATES = 120

// ---------- 常用页规则建议（纯函数） ----------

/** hw 格子键（"weekday-21"）→ 人话时段（"工作日 21 点"）。 */
internal fun hwCellLabel(cell: String): String {
    val day = cell.substringBefore('-')
    val hour = cell.substringAfter('-', "")
    val dayLabel = when (day) {
        "weekday" -> "工作日"
        "saturday" -> "周六"
        "sunday" -> "周日"
        else -> day
    }
    return if (hour.isBlank()) dayLabel else "$dayLabel $hour 点"
}

private fun hintFields(hint: String): Map<String, String> =
    hint.split(' ').drop(1).mapNotNull { token ->
        val eq = token.indexOf('=')
        if (eq <= 0) null else token.substring(0, eq) to token.substring(eq + 1)
    }.toMap()

/**
 * 常用页规则建议（纯函数）：把 [nominateCandidates] 的提名 hints
 * 解析成可直接呈现/采纳的 [DockSuggestion]。提名规则本身不重写
 * （时段常开未固定、久未用已固定、周末分化、转移主导、枢纽、
 * 前 10 进出），mute / 已忽略（suppression）口径与大模型流程
 * 同源；[ignoredKeys] 再过滤已忽略的观察类（dedupeKey）。
 * 排序：固定、取消固定、观察；上限 [SMART_SUGGEST_MAX_ITEMS]。
 */
fun commonRuleSuggestions(
    snap: UsageSnapshot,
    prevSnap: UsageSnapshot?,
    prevTop10: List<String>?,
    mutedKinds: Set<SuggestionKind>,
    suppressedPinPkgs: Set<String>,
    suppressedUnpinPkgs: Set<String>,
    ignoredKeys: Set<String> = emptySet(),
): List<DockSuggestion> {
    val nomination = nominateCandidates(
        snap = snap,
        prevSnap = prevSnap,
        prevTop10 = prevTop10,
        mutedKinds = mutedKinds,
        suppressedPinPkgs = suppressedPinPkgs,
        suppressedUnpinPkgs = suppressedUnpinPkgs,
    )
    fun label(pkg: String): String = snap.app(pkg)?.label ?: pkg
    val out = mutableListOf<DockSuggestion>()
    for (hint in nomination.hints) {
        val type = hint.substringBefore(' ')
        val f = hintFields(hint)
        val suggestion = when (type) {
            "pin", "pin-new" -> {
                val pkg = f["pkg"] ?: continue
                val hw = f["hw"] ?: continue
                val cell = hw.substringBefore(':')
                val count = hw.substringAfter(':', "0").toIntOrNull() ?: 0
                val total7 = f["total7"]?.toIntOrNull() ?: 0
                val dayType = cell.substringBefore('-')
                val hour = cell.substringAfter('-', "").toIntOrNull()
                DockSuggestion(
                    id = "rule-pin-$pkg",
                    kind = SuggestionKind.PIN,
                    title = "固定${label(pkg)}",
                    body = "${hwCellLabel(cell)}常开（$count 次），" +
                        "近 7 天共 $total7 次，还没固定",
                    evidence = listOf(
                        SuggestionEvidence(
                            metric = "hwDayType", pkg = pkg,
                            dayType = dayType, hour = hour, intValue = count,
                        ),
                        SuggestionEvidence(
                            metric = "total7", pkg = pkg, intValue = total7,
                        ),
                    ),
                    action = SuggestionAction("pin", pkg),
                    dedupeKey = "",
                )
            }
            "unpin" -> {
                val pkg = f["pkg"] ?: continue
                val days = f["lastUsedDays"]?.toIntOrNull() ?: 0
                DockSuggestion(
                    id = "rule-unpin-$pkg",
                    kind = SuggestionKind.UNPIN,
                    title = "取消固定${label(pkg)}",
                    body = "近 $days 天没打开过，位置可以让出来",
                    evidence = listOf(
                        SuggestionEvidence(
                            metric = "lastUsedDays", pkg = pkg, intValue = days,
                        ),
                    ),
                    action = SuggestionAction("unpin", pkg),
                    dedupeKey = "",
                )
            }
            "split" -> {
                val pkg = f["pkg"] ?: continue
                val body = if (f.containsKey("weekdayMax")) {
                    "工作日常开，周末基本不开"
                } else {
                    "周末常开，工作日基本不开"
                }
                DockSuggestion(
                    id = "rule-split-$pkg",
                    kind = SuggestionKind.OBSERVE,
                    title = "${label(pkg)}的习惯很分明",
                    body = body,
                    evidence = listOf(
                        SuggestionEvidence(metric = "total7", pkg = pkg,
                            intValue = snap.app(pkg)?.total7 ?: 0),
                    ),
                    action = SuggestionAction("observe", pkg),
                    dedupeKey = "",
                )
            }
            "transfer-new" -> {
                val from = f["from"] ?: continue
                val to = f["to"] ?: continue
                val count = f["count"]?.toIntOrNull() ?: 0
                DockSuggestion(
                    id = "rule-transfer-$from-$to",
                    kind = SuggestionKind.OBSERVE,
                    title = "常从${label(from)}打开${label(to)}",
                    body = "最近这样打开了 $count 次，成了固定路线",
                    evidence = listOf(
                        SuggestionEvidence(
                            metric = "transfer", pkg = to,
                            fromPkg = from, intValue = count,
                        ),
                    ),
                    action = SuggestionAction("observe", to),
                    dedupeKey = "",
                )
            }
            "hub" -> {
                val from = f["from"] ?: continue
                val targets = f["targets"]?.split(',')?.filter { it.isNotBlank() }
                    ?: emptyList()
                DockSuggestion(
                    id = "rule-hub-$from",
                    kind = SuggestionKind.OBSERVE,
                    title = "${label(from)}是你的中转站",
                    body = "常从它打开 ${targets.size} 个应用",
                    evidence = listOf(
                        SuggestionEvidence(metric = "total", pkg = from,
                            intValue = snap.app(from)?.total ?: 0),
                    ),
                    action = SuggestionAction("observe", from),
                    dedupeKey = "",
                )
            }
            "top10-in" -> {
                val pkg = f["pkg"] ?: continue
                DockSuggestion(
                    id = "rule-top10-in-$pkg",
                    kind = SuggestionKind.OBSERVE,
                    title = "${label(pkg)}最近用得多了",
                    body = "刚进常用前十",
                    evidence = listOf(
                        SuggestionEvidence(metric = "dockRank", pkg = pkg,
                            intValue = snap.app(pkg)?.dockRank),
                    ),
                    action = SuggestionAction("observe", pkg),
                    dedupeKey = "",
                )
            }
            "top10-out" -> {
                val pkg = f["pkg"] ?: continue
                DockSuggestion(
                    id = "rule-top10-out-$pkg",
                    kind = SuggestionKind.OBSERVE,
                    title = "${label(pkg)}最近用得少了",
                    body = "刚掉出常用前十",
                    evidence = listOf(
                        SuggestionEvidence(metric = "total7", pkg = pkg,
                            intValue = snap.app(pkg)?.total7 ?: 0),
                    ),
                    action = SuggestionAction("observe", pkg),
                    dedupeKey = "",
                )
            }
            else -> continue
        }
        val keyed = suggestion.copy(
            dedupeKey = dockSuggestionDedupeKey(
                suggestion.kind, suggestion.action, suggestion.evidence,
            ),
        )
        if (keyed.dedupeKey in ignoredKeys) continue
        if (out.any { it.kind == keyed.kind && it.action.pkg == keyed.action.pkg }) {
            continue
        }
        out += keyed
    }
    val order = mapOf(
        SuggestionKind.PIN to 0,
        SuggestionKind.UNPIN to 1,
        SuggestionKind.OBSERVE to 2,
    )
    return out.sortedBy { order[it.kind] ?: 3 }.take(SMART_SUGGEST_MAX_ITEMS)
}

/**
 * 常用页建议合并（纯函数）：大模型建议（NEW 态）优先，同种类 +
 * 同包的规则建议不重复出现（大模型理由更具体）；规则补齐其余。
 * 上限 [SMART_SUGGEST_MAX_ITEMS]。
 */
fun mergeCommonSuggestions(
    llm: List<DockSuggestion>,
    rule: List<DockSuggestion>,
): List<DockSuggestion> {
    val freshLlm = llm.filter { it.state == SuggestionState.NEW }
    val llmKeys = freshLlm.map { it.kind to it.action.pkg }.toSet()
    val rest = rule.filter { (it.kind to it.action.pkg) !in llmKeys }
    return (freshLlm + rest).take(SMART_SUGGEST_MAX_ITEMS)
}

// ---------- AI 页标记建议 ----------

/** AI 页一条标记建议：采纳 = 标记进 AI 列表，忽略 = 不再推。 */
data class AiMarkSuggestion(
    val pkg: String,
    val label: String,
    val reason: String,
    val source: SmartSuggestSource,
)

/**
 * AI 页规则建议（纯函数）：名单/助手声明命中但被手动移出的疑似
 * AI 应用。命中且未移出的本就自动进页（[isAiApp]），不在建议里
 * 重复出现；已忽略（[ignoredPkgs]）不再推。[apps] 为包名 to
 * 应用名（本机可启动应用）。
 */
fun aiRuleSuggestions(
    apps: List<Pair<String, String>>,
    mapping: Map<String, String>,
    assistPackages: Set<String>,
    ignoredPkgs: Set<String>,
): List<AiMarkSuggestion> =
    apps.mapNotNull { (pkg, label) ->
        if (mapping[pkg] != AI_MAPPING_OUT) return@mapNotNull null
        if (pkg in ignoredPkgs) return@mapNotNull null
        val inList = pkg in AI_APP_PACKAGES
        val declared = pkg in assistPackages
        if (!inList && !declared) return@mapNotNull null
        AiMarkSuggestion(
            pkg = pkg,
            label = label,
            reason = if (inList) {
                "名单里有，你之前移出过"
            } else {
                "它声明自己是助手，你之前移出过"
            },
            source = SmartSuggestSource.RULE,
        )
    }.take(AI_SUGGEST_MAX_ITEMS)

/**
 * AI 页建议可见过滤（纯函数）：去掉已忽略、已在 AI 页的；规则与
 * 大模型同包只留一条（规则在前，理由是本机事实）。
 */
fun visibleAiSuggestions(
    rule: List<AiMarkSuggestion>,
    llm: List<AiMarkSuggestion>,
    ignoredPkgs: Set<String>,
    alreadyAiPkgs: Set<String>,
): List<AiMarkSuggestion> {
    val seen = mutableSetOf<String>()
    return (rule + llm).filter { s ->
        s.pkg !in ignoredPkgs && s.pkg !in alreadyAiPkgs && seen.add(s.pkg)
    }.take(SMART_SUGGEST_MAX_ITEMS)
}

/** AI 页大模型候选（纯函数）：不在 AI 页、未被手动移出、未忽略的应用。 */
fun aiLlmCandidates(
    apps: List<Pair<String, String>>,
    mapping: Map<String, String>,
    assistPackages: Set<String>,
    ignoredPkgs: Set<String>,
): List<Pair<String, String>> =
    apps.filter { (pkg, _) ->
        !isAiApp(pkg, mapping, assistPackages) &&
            mapping[pkg] != AI_MAPPING_OUT &&
            pkg !in ignoredPkgs
    }.take(AI_SUGGEST_MAX_CANDIDATES)

val AI_SUGGEST_SYSTEM_PROMPT = """
你是手机桌面助手的 AI 应用识别助手。你会收到一台手机上应用的名字与包名列表（只有名字和包名，没有任何使用记录和内容）。
任务：挑出其中真正以人工智能对话、生成、搜索或创作为核心功能的应用（聊天助手、AI 搜索、AI 绘画/视频/音乐、AI 写作等）。
只返回 JSON，不要任何其他文字，格式如下：
{"ai":[{"pkg":"<包名>","reason":"一句话理由，不超过 20 字"}]}
规则：
- 只引用输入里出现过的包名，不许编；拿不准的不要选，宁缺毋滥。
- 名字里带 AI 但核心功能不是人工智能的工具不要选。
- 最多 5 条；没有就返回 {"ai":[]}。
""".trimIndent()

/** AI 页大模型 payload（纯函数）：只喂应用名 + 包名。 */
fun buildAiSuggestPayload(candidates: List<Pair<String, String>>): String =
    JSONObject().put(
        "apps",
        JSONArray().apply {
            candidates.forEach { (pkg, label) ->
                put(JSONObject().put("pkg", pkg).put("label", label))
            }
        },
    ).toString()

/**
 * 解析 AI 页大模型返回（纯函数，复核门）：包名必须在候选集里，
 * 已忽略/已在 AI 页的丢弃，同包去重，上限
 * [AI_SUGGEST_MAX_ITEMS]。解析失败返回 null（整轮丢弃）。
 */
fun parseAiSuggestResponse(
    rawBody: String,
    candidates: List<Pair<String, String>>,
    ignoredPkgs: Set<String>,
    alreadyAiPkgs: Set<String>,
): List<AiMarkSuggestion>? {
    val content = extractModelContent(rawBody) ?: return null
    val arr = try {
        JSONObject(stripCodeFence(content)).optJSONArray("ai") ?: return emptyList()
    } catch (_: Exception) {
        return null
    }
    val labelOf = candidates.toMap()
    val seen = mutableSetOf<String>()
    val out = mutableListOf<AiMarkSuggestion>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val pkg = o.optString("pkg", "")
        val label = labelOf[pkg] ?: continue
        if (pkg in ignoredPkgs || pkg in alreadyAiPkgs) continue
        if (!seen.add(pkg)) continue
        out += AiMarkSuggestion(
            pkg = pkg,
            label = label,
            reason = o.optString("reason", "").ifBlank { "大模型觉得它像 AI 应用" },
            source = SmartSuggestSource.LLM,
        )
        if (out.size >= AI_SUGGEST_MAX_ITEMS) break
    }
    return out
}

sealed interface AiSuggestOutcome {
    data object NoCandidates : AiSuggestOutcome
    data class Ready(val suggestions: List<AiMarkSuggestion>) : AiSuggestOutcome
    data class Failed(val failure: AnalysisFailure) : AiSuggestOutcome
}

/**
 * AI 页大模型补充判断（IO 线程跑）：无候选不调用；有 Key 才调
 * 一次（复用 [LlmRouter.postChatCompletions] + 用户已配 Key，
 * 脱敏口径沿用现有：只喂应用名 + 包名）。
 */
suspend fun analyzeAiMarkSuggestions(
    context: Context,
    candidates: List<Pair<String, String>>,
    ignoredPkgs: Set<String>,
    alreadyAiPkgs: Set<String>,
): AiSuggestOutcome = withContext(Dispatchers.IO) {
    if (candidates.isEmpty()) return@withContext AiSuggestOutcome.NoCandidates
    if (!LlmConfig.hasKey(context)) {
        return@withContext AiSuggestOutcome.Failed(AnalysisFailure.NoKey)
    }
    val result = try {
        LlmRouter.postChatCompletions(
            baseUrl = LlmConfig.getBaseUrl(context),
            apiKey = LlmConfig.getApiKey(context),
            model = LlmConfig.getModel(context),
            systemPrompt = AI_SUGGEST_SYSTEM_PROMPT,
            userContent = buildAiSuggestPayload(candidates),
            temperature = 0.2,
            maxTokens = 800,
            tag = "SmartSuggest",
        )
    } catch (_: Exception) {
        return@withContext AiSuggestOutcome.Failed(AnalysisFailure.Network)
    }
    if (result.networkError != null || result.httpCode !in 200..299) {
        return@withContext AiSuggestOutcome.Failed(failureFromLlmResult(result))
    }
    val parsed = parseAiSuggestResponse(
        result.rawBody, candidates, ignoredPkgs, alreadyAiPkgs,
    ) ?: return@withContext AiSuggestOutcome.Failed(AnalysisFailure.ParseFailed)
    AiSuggestOutcome.Ready(parsed)
}

/**
 * AI 页建议忽略记录（SharedPreferences "ai_suggest"）：忽略过的
 * 包名不再推（规则与大模型同口径）。采纳不记这里——采纳即标记
 * 进列表，[isAiApp] 自然不再进候选。
 */
object AiSuggestIgnoreStore {
    private const val PREFS = "ai_suggest"
    private const val KEY_IGNORED = "ignored_pkgs"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun ignored(context: Context): Set<String> =
        prefs(context)
            .getStringSet(KEY_IGNORED, emptySet()).orEmpty().toSet()

    fun ignore(context: Context, pkg: String) {
        val prefs = prefs(context)
        val cur = prefs.getStringSet(KEY_IGNORED, emptySet()).orEmpty()
        prefs.edit().putStringSet(KEY_IGNORED, cur + pkg).apply()
    }
}
