package com.bobot.ailauncher.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.bobot.ailauncher.data.RecentAppsTracker
import com.bobot.ailauncher.data.isTrackablePackage

/**
 * 系统面板服务（无障碍）：全局动作 + 前台窗口监听。
 * 需要用户在系统设置 → 无障碍中手动开启。
 *
 * 多任务浮窗（Bob 2026-12-30）接在这里：点按浮窗用
 * [GLOBAL_ACTION_RECENTS] 唤起系统最近任务；左滑切上一个靠
 * [tracker] 记最近两个前台包名（系统没有「切上一个」全局动作）。
 * 只听窗口切换事件、不读窗口内容（canRetrieveWindowContent=false）。
 */
class PanelAccessibilityService : AccessibilityService() {

    private var imePackages: Set<String> = emptySet()

    override fun onServiceConnected() {
        instance = this
        imePackages = loadImePackages()
        // 进程被杀后无障碍重连：浮窗开关还开着就把浮窗服务拉回来
        RecentsFloatService.startIfEnabled(this)
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (imePackages.isEmpty()) imePackages = loadImePackages()
        val trackable = isTrackablePackage(
            pkg = pkg,
            ownPackage = packageName,
            imePackages = imePackages,
            hasLaunchIntent = packageManager.getLaunchIntentForPackage(pkg) != null,
        )
        trackerFor(packageName).onForeground(pkg, trackable)
        // 输入法/系统界面弹窗不改显隐：免得在 AI 桌面里弹键盘时浮窗冒出来
        if (pkg == packageName || trackable) {
            RecentsFloatService.onForegroundChanged(pkg)
        }
    }

    override fun onInterrupt() {}

    private fun loadImePackages(): Set<String> = try {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.enabledInputMethodList.map { it.packageName }.toSet()
    } catch (_: Exception) {
        emptySet()
    }

    companion object {
        @Volatile
        private var instance: PanelAccessibilityService? = null

        @Volatile
        private var tracker: RecentAppsTracker? = null

        /** 最近两个前台应用的账本（进程内单例，浮窗服务读 previous 切应用） */
        fun trackerFor(ownPackage: String): RecentAppsTracker =
            tracker ?: synchronized(this) {
                tracker ?: RecentAppsTracker(ownPackage).also { tracker = it }
            }

        /** 是否已在系统中启用 */
        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED, 0
            ) == 1
            if (!enabled) return false
            val services = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return services.contains(context.packageName)
        }

        /** 打开控制中心（快捷设置面板）；返回是否成功触发 */
        fun openControlCenter(): Boolean {
            return instance?.performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS) == true
        }

        /** 唤起系统最近任务（多任务浮窗点按）；无障碍没开/没连上时返回 false */
        fun openRecents(): Boolean {
            return instance?.performGlobalAction(GLOBAL_ACTION_RECENTS) == true
        }
    }
}
