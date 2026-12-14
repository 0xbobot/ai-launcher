package com.bobot.ailauncher.data

/**
 * 用户可见的权限与数据来源目录。
 *
 * 这份目录是隐私中心的单一文案来源：每项能力都要说明用途、读取范围和保存位置，
 * 避免设置页、引导卡和实际代码各写一套口径。
 */
data class PrivacyDescriptor(
    val id: String,
    val title: String,
    val purpose: String,
    val dataScope: String,
    val storage: String,
    val optional: Boolean = true,
)

private val PRIVACY_DESCRIPTORS = listOf(
    PrivacyDescriptor(
        id = "default_launcher",
        title = "默认桌面",
        purpose = "让 AI Launcher 接住按 Home 键回桌面的动作",
        dataScope = "不读取个人内容",
        storage = "系统设置管理",
    ),
    PrivacyDescriptor(
        id = "notification",
        title = "通知",
        purpose = "展示正在发生的事和新到的提醒，没接到的电话点一下就能回拨",
        dataScope = "读取其他应用发出的通知标题、正文和来源",
        storage = "默认仅在本机处理；配置大模型后，脱敏上下文可能发往该服务",
    ),
    PrivacyDescriptor(
        id = "calendar",
        title = "日历",
        purpose = "展示今天的日程和即将发生的会议",
        dataScope = "读取日历事件的标题、时间和地点",
        storage = "默认仅在本机读取和展示；模型请求只带最小上下文",
    ),
    PrivacyDescriptor(
        id = "message",
        title = "消息",
        purpose = "识别账单和预约类短信，生成可处理卡片",
        dataScope = "只读取近期短信并提取账单/预约信息",
        storage = "原文不长期保存；卡片状态本机保存，模型请求只带脱敏上下文",
    ),
    PrivacyDescriptor(
        id = "llm",
        title = "大模型请求",
        purpose = "在用户配置模型后帮助理解意图和整理卡片",
        dataScope = "用户输入以及已接入来源所需的最小脱敏上下文",
        storage = "发送到用户配置的服务地址；API Key 优先加密保存",
    ),
)

/** 返回稳定顺序的隐私目录，调用方不能修改内部列表。 */
fun privacyDescriptors(): List<PrivacyDescriptor> = PRIVACY_DESCRIPTORS.toList()

data class PrivacySummary(
    val connected: Int,
    val total: Int,
) {
    val label: String
        get() = "$connected/$total 项已接入"
}
/** 纯逻辑摘要，供设置页和 JVM 测试复用。 */
fun privacySummary(connectedById: Map<String, Boolean>): PrivacySummary {
    val descriptors = privacyDescriptors()
    return PrivacySummary(
        connected = descriptors.count { connectedById[it.id] == true },
        total = descriptors.size,
    )
}
