package com.bobot.ailauncher.data

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 桌面"正在进行时"信息流的一条卡片数据 */
data class SimpleNotification(
    val appName: String,
    val title: String,
    val text: String,
    val time: Long,
    val packageName: String,
    // v0.60.0：通知自带的 contentIntent，点击可直达具体会话窗口
    val contentIntent: android.app.PendingIntent? = null,
    // v0.67.2：通知 key，用于 onNotificationRemoved 精确匹配清除
    val notifKey: String = "",
    // v0.67.4：未接来电号码，用于显示+一键回拨
    val phoneNumber: String = "",
    // 长通知全文（EXTRA_BIG_TEXT 等，Bob 2026-12-23）：text 已是选取后的
    // 正文（pickNotificationBody），bigText 留原始长文备查/后续用
    val bigText: String = ""
)

/** 通知仓库单例：由 LauncherNotificationService 写入，首页读取展示 */
object NotificationRepository {
    private val _notifications = MutableStateFlow<List<SimpleNotification>>(emptyList())
    val notifications: StateFlow<List<SimpleNotification>> = _notifications.asStateFlow()

    /** 每包未读条数（角标用，Bob 2026-11-07 晚）：由 LauncherNotificationService
     *  从完整在用通知列表汇总；空 map = 无角标。展示列表只取最新 20 条，计数不共用它。 */
    private val _badgeCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val badgeCounts: StateFlow<Map<String, Int>> = _badgeCounts.asStateFlow()

    /** 每包最新一条在用通知（未读组预览行 + 左滑启用判定用，Bob 2026-11-08）：
     *  由 LauncherNotificationService 从完整在用列表汇总（不截 20 条），
     *  每包只留时间最晚的一条；空 map = 无在用通知。 */
    private val _latestActiveByPackage =
        MutableStateFlow<Map<String, SimpleNotification>>(emptyMap())
    val latestActiveByPackage: StateFlow<Map<String, SimpleNotification>> =
        _latestActiveByPackage.asStateFlow()

    /** 监听服务是否已连接（授权发生在 App 运行中时，系统可能尚未回调 onListenerConnected） */
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    fun update(list: List<SimpleNotification>) {
        _notifications.value = list
    }

    fun updateBadgeCounts(counts: Map<String, Int>) {
        _badgeCounts.value = counts
    }

    fun updateLatestActiveByPackage(map: Map<String, SimpleNotification>) {
        _latestActiveByPackage.value = map
    }

    /** 本地忽略一条通知（从首页移除；该应用有新通知时仍会重新出现） */
    fun dismiss(n: SimpleNotification) {
        _notifications.value = _notifications.value.filter { it != n }
    }

    fun setConnected(connected: Boolean) {
        _isConnected.value = connected
    }

    /** 通知读取权限是否已开启（数据层口径，供卡片仓库与设置页共用） */
    fun hasAccess(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
}
