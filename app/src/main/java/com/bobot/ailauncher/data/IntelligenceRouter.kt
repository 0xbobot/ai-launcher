package com.bobot.ailauncher.data

import android.content.Context

/**
 * 双轨结构（智能增强设计稿 §4）：调用点只问能力位走哪条轨，不直接判 Key。
 * 无大模型轨是默认；有大模型轨本批只认用户自带 Key，统一托管只预留枚举、
 * 不接入口、不出现订阅与付费墙。线①的记忆建议恒走本地，记忆不进模型。
 */
enum class IntelligenceCapability {
    MEMORY_SUGGEST,
    CARD_PREP,
    DAILY_REVIEW,
    OVERVIEW_CONCLUSION,
    NEXT_STEP_PREP
}

enum class IntelligenceTrack {
    LOCAL,
    OWN_KEY,
    /** 未来统一托管订阅预留；本批任何能力都不会返回它。 */
    HOSTED
}

fun intelligenceTrackFor(
    capability: IntelligenceCapability,
    hasOwnKey: Boolean
): IntelligenceTrack = when {
    capability == IntelligenceCapability.MEMORY_SUGGEST ->
        IntelligenceTrack.LOCAL
    hasOwnKey -> IntelligenceTrack.OWN_KEY
    else -> IntelligenceTrack.LOCAL
}

object IntelligenceRouter {
    fun track(
        context: Context,
        capability: IntelligenceCapability
    ): IntelligenceTrack =
        intelligenceTrackFor(capability, LlmConfig.hasKey(context))

    fun shouldUseModel(
        context: Context,
        capability: IntelligenceCapability
    ): Boolean = track(context, capability) == IntelligenceTrack.OWN_KEY

    /** 本地遥测只记计数（能力位/轨道/成败/日期），不记内容。 */
    fun recordOutcome(
        context: Context,
        capability: IntelligenceCapability,
        track: IntelligenceTrack,
        success: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ) {
        UserMemoryStore.recordModelOutcome(
            context, capability.name, track.name, success, nowMs
        )
    }
}
