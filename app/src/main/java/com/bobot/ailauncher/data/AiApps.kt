package com.bobot.ailauncher.data

import android.content.Context
import android.content.Intent
import android.service.voice.VoiceInteractionService

/**
 * AI 应用识别（Bob 2026-12-16 拍板：程序坞左滑翻到 AI 应用页，把手变指示器）。
 *
 * 两路自动识别，任一命中即进 AI 页：
 * 1. 内置包名名单匹配已装应用，装了自动进、卸载自动消失。
 * 2. 本机助手意图声明（Bob 2026-12-16 追加）：应用向系统声明自己是
 *    助手（ACTION_ASSIST 处理者 / VoiceInteractionService 服务）即自动
 *    识别，名单没覆盖的新 AI 应用不用等发版补名单。误报面：OEM 系统
 *    助手（小爱/小艺等）会命中——它们本身就是 AI 助手，可接受；
 *    个别纯语音入口应用若误入，用户长按移出即可，不设黑名单。
 *
 * 不做名称关键词匹配（名字带「AI」的工具类应用太多，误报伤信任；
 * 两路都没覆盖的靠长按手动加入兜底）。名单随版本增补；包名已于
 * 2026-12-16 按应用商店/Google Play 包名页逐个核实
 * （见 ai-apps-panel-proposal.md §4）。
 *
 * 增删例外走 [CustomCategories] mapping：手动加入记 [AI_MAPPING_IN]、
 * 手动移出记 [AI_MAPPING_OUT]。关键约束：不往 custom groups 里加 "ai"
 * 分组定义——能力页（CapabilityRegistry）对 mapping 里未知 groupId 直接
 * 忽略，但若加了分组定义，它会把这些应用从能力分组抽走另成一组。
 * 只用 mapping 值、不加定义，能力页零影响。
 */
val AI_APP_PACKAGES: Set<String> = setOf(
    "com.openai.chatgpt", // ChatGPT
    "com.anthropic.claude", // Claude
    "com.google.android.apps.bard", // Gemini
    "com.facebook.aura", // Muse
    "tech.butterfly.app", // Manus
    "com.larus.nova", // 豆包
    "com.deepseek.chat", // DeepSeek
    "com.moonshot.kimichat", // Kimi
    "com.aliyun.tongyi", // 通义千问
    "com.tencent.hunyuan.app.chat", // 腾讯元宝
    "com.microsoft.copilot", // Copilot
    "ai.perplexity.app.android", // Perplexity
    "com.quora.poe", // Poe
    "ai.x.grok", // Grok
    "com.baidu.newapp", // 文心（原名文心一言/文小言）
    "com.iflytek.spark", // 讯飞星火
    "com.zhipuai.qingyan", // 智谱清言
    "ai.hailuo.video", // 海螺 AI
    "com.minimax.ai", // MiniMax（与海螺 AI 是两个应用，都进名单）
    "com.metaso", // 秘塔 AI 搜索
    "com.singularity.tiangong", // 天工 AI
    "com.bytedance.dreamina", // 即梦 AI
    "com.kwai.kling", // 可灵 AI
    "com.suno.android", // Suno
    "ai.character.app", // Character.AI
    "com.google.android.apps.labs.language.tailwind", // NotebookLM
)

/** 手动加入 AI 页的 mapping 值（不是分组定义，能力页忽略未知 groupId）。 */
const val AI_MAPPING_IN = "ai"

/** 手动移出 AI 页的 mapping 值（名单命中也不进）。 */
const val AI_MAPPING_OUT = "not-ai"

/**
 * 应用是否在 AI 页（纯函数）：手动例外最高优先——移出记
 * [AI_MAPPING_OUT] 名单/意图命中也不进，加入记 [AI_MAPPING_IN]
 * 两路都没命中也进；其余 mapping 值（能力页分组等）不影响 AI
 * 归属，按名单 OR 助手意图判定。[assistPackages] 是本机助手意图
 * 声明的应用包名集（[AiAssistPackages.get]，已排除本应用）。
 */
fun isAiApp(
    packageName: String,
    mapping: Map<String, String>,
    assistPackages: Set<String> = emptySet()
): Boolean =
    when (mapping[packageName]) {
        AI_MAPPING_OUT -> false
        AI_MAPPING_IN -> true
        else -> packageName in AI_APP_PACKAGES || packageName in assistPackages
    }

/**
 * AI 应用来源文案（Bob 2026-12-17 定版三档，纯函数）：手动标记
 * 最高优先「你标记的」；内置名单命中「智能识别」；仅助手意图
 * 声明命中（名单外）「声明为助手」。名单与意图都命中归智能
 * 识别（名单是人工核实过的识别，意图只是应用自声明）。非 AI
 * 应用（手动移出/两路都没命中）返回 null，列表里不该出现。
 * 三档 4/4/5 字，长度接近、精炼清晰。
 */
fun aiAppSourceLabel(
    packageName: String,
    mapping: Map<String, String>,
    assistPackages: Set<String> = emptySet()
): String? =
    when {
        mapping[packageName] == AI_MAPPING_IN -> "你标记的"
        mapping[packageName] == AI_MAPPING_OUT -> null
        packageName in AI_APP_PACKAGES -> "智能识别"
        packageName in assistPackages -> "声明为助手"
        else -> null
    }

/**
 * AI 应用页出现条件（Bob 2026-12-17 定版，纯函数）：AI 应用总数
 * 大于其中已固定在程序坞上的数量才出现 AI 应用页 + 灯泡页
 * 「AI 应用」tab + AI 说明。全部 AI 应用已固定（左滑一页是
 * 重复）、或一个 AI 应用都没有时不出现；自动认出/标记使总数
 * 超过固定数才出现，取消标记/固定变化使条件不再成立时消失。
 * [pinnedAiCount] 只数 AI 应用里已固定的（固定位里的非 AI
 * 应用不参与比较）。
 */
fun aiPageVisible(aiCount: Int, pinnedAiCount: Int): Boolean =
    aiCount > pinnedAiCount

/** 同上，包名集口径：固定数 = AI 应用与固定位交集大小。 */
fun aiPageVisible(aiPackages: Collection<String>, pinnedPackages: Collection<String>): Boolean =
    aiPageVisible(aiPackages.size, aiPackages.count { it in pinnedPackages })

/**
 * 助手意图两路查询结果合并（纯函数，供单测）：ACTION_ASSIST 处理者
 * 与 VoiceInteractionService 服务所属应用取并集，排除本应用自己
 * （桌面若声明助手意图也不能进自己的 AI 页），空包名丢弃。
 */
internal fun mergeAssistPackages(
    activityPackages: Collection<String>,
    servicePackages: Collection<String>,
    ownPackage: String
): Set<String> =
    (activityPackages + servicePackages)
        .filter { it.isNotBlank() && it != ownPackage }
        .toSet()

/**
 * 本机助手意图声明的应用包名集。按 [InstalledApps.epoch] 缓存：
 * 装卸应用代次变化才重查，组合期反复读不重复查 PackageManager。
 * 查询失败/异常静默回落空集（纯名单识别），不崩、不阻塞首页。
 */
object AiAssistPackages {

    @Volatile
    private var cachedEpoch = -1

    @Volatile
    private var cached: Set<String> = emptySet()

    fun get(context: Context): Set<String> {
        InstalledApps.ensureRegistered(context)
        val epoch = InstalledApps.epoch.value
        if (epoch == cachedEpoch) return cached
        val result = runCatching { query(context.applicationContext) }
            .getOrDefault(emptySet())
        cached = result
        cachedEpoch = epoch
        return result
    }

    private fun query(context: Context): Set<String> {
        val pm = context.packageManager
        // 路一：声明处理 ACTION_ASSIST 的应用（助手入口 Activity）。
        val activityPackages = pm
            .queryIntentActivities(Intent(Intent.ACTION_ASSIST), 0)
            .mapNotNull { it.activityInfo?.packageName }
        // 路二：声明 VoiceInteractionService 的服务所属应用
        // （系统级语音助手服务，如 OEM 助手与 Gemini 的语音交互服务）。
        val servicePackages = pm
            .queryIntentServices(Intent(VoiceInteractionService.SERVICE_INTERFACE), 0)
            .mapNotNull { it.serviceInfo?.packageName }
        return mergeAssistPackages(activityPackages, servicePackages, context.packageName)
    }
}
