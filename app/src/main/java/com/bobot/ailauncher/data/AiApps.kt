package com.bobot.ailauncher.data

/**
 * AI 应用识别（Bob 2026-12-16 拍板：程序坞左滑翻到 AI 应用页，把手变指示器）。
 *
 * 内置包名名单匹配已装应用，装了自动进 AI 页，卸载自动消失，新装自动加入。
 * 只认包名，不做名称关键词匹配（名字带「AI」的工具类应用太多，误报伤信任；
 * 名单没覆盖的靠长按手动加入兜底）。名单随版本增补；包名已于 2026-12-16
 * 按应用商店/Google Play 包名页逐个核实（见 ai-apps-panel-proposal.md §4）。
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
 * 应用是否在 AI 页（纯函数）：手动例外优先于名单——
 * 移出记 [AI_MAPPING_OUT] 名单命中也不进，加入记 [AI_MAPPING_IN]
 * 不在名单也进；其余 mapping 值（能力页分组等）不影响 AI 归属，
 * 按名单判定。
 */
fun isAiApp(packageName: String, mapping: Map<String, String>): Boolean =
    when (mapping[packageName]) {
        AI_MAPPING_OUT -> false
        AI_MAPPING_IN -> true
        else -> packageName in AI_APP_PACKAGES
    }
