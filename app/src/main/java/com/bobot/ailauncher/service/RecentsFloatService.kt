package com.bobot.ailauncher.service

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.bobot.ailauncher.R
import com.bobot.ailauncher.data.RECENTS_GESTURE_TRIGGER_UP_DP
import com.bobot.ailauncher.data.RecentAppsTracker
import com.bobot.ailauncher.data.RecentForegroundEvent
import com.bobot.ailauncher.data.RecentsFloatGesture
import com.bobot.ailauncher.data.UiPrefs
import com.bobot.ailauncher.data.classifyRecentsGesture
import com.bobot.ailauncher.data.hasUsageStatsPermission
import com.bobot.ailauncher.data.isTrackablePackage
import com.bobot.ailauncher.data.recentsFloatShouldShow
import com.bobot.ailauncher.data.replayRecentForegroundEvents

/**
 * 多任务手势 v3（Bob 2026-12-31）：v2 常驻三段横线影响应用操作，改成
 * 平时什么都没有——只在屏幕最底边中间留一条隐形触发带（正压系统横线
 * 那一小块手势区，应用底栏/输入框都在它上方，零覆盖零抢点按）。
 *
 * - 底部中间上滑：三应用面板跟手指升起（当前居中、左=上一个、右=上上个），
 *   继续左右滑高亮逐格走，松手切高亮那个；滑回底部松手取消
 * - 斜滑直切：上滑偏左/偏右松手直接切那侧，面板只一闪而过
 * - 停住松手：面板停在底部展开最近一排（最多 6 个）点选，
 *   约 3 秒超时或切换完成自动收起，收起后无任何常驻元素
 * - 正上快甩：回桌面（和系统上滑回家同结果）；触发带只占底边中间一段，
 *   左右两侧底边上滑仍是系统回家，不碰
 *
 * 开关在设置「桌面」区（多任务手势），要悬浮窗+使用情况访问两项授权，
 * 设置页展开两项状态并自动依次引导。应用顺序靠使用情况访问的
 * UsageEvents 前台事件回放记账，不再用无障碍（Bob 2026-12-31：
 * 不做全部最近任务，无障碍的两个用途都没了）。前台服务保活
 * （specialUse，与低电量悬浮窗同款）；没授权 startIfEnabled 直接不启动，
 * 看门狗自检触发带被系统摘掉时补回来。
 */
class RecentsFloatService : Service() {

    companion object {
        // 隐形触发带：底边中间一小段，落在系统手势区内、应用内容区之外
        private const val BAND_WIDTH_DP = 190f
        private const val BAND_HEIGHT_DP = 14f
        private const val PANEL_WIDTH_DP = 360f
        private const val PANEL_HEIGHT_DP = 140f
        private const val PANEL_MAX_APPS = 6
        private const val PANEL_TIMEOUT_MS = 3000L
        private const val WATCHDOG_MS = 5000L
        // 面板升起后离底边的距离（跟手指升起时以此为满格）
        private const val PANEL_BOTTOM_MARGIN_DP = 28f

        // 首次记账回看窗：进程重启后靠它把最近顺序补回来
        private const val TRACKER_LOOKBACK_MS = 12 * 60 * 60 * 1000L

        private var instance: RecentsFloatService? = null

        // 最近应用账本（进程内单例，服务重启不丢排位）+ 事件回放水位
        private var tracker: RecentAppsTracker? = null
        private var trackerWatermarkMillis = 0L

        private fun trackerFor(ownPackage: String): RecentAppsTracker =
            tracker ?: RecentAppsTracker(ownPackage).also { tracker = it }

        /** 开关开着且两项授权齐时启动（幂等，重复启动只自检触发带）。 */
        fun startIfEnabled(context: Context) {
            if (!UiPrefs.isRecentsFloatEnabled(context)) return
            if (!Settings.canDrawOverlays(context)) return
            if (!hasUsageStatsPermission(context)) return
            try {
                ContextCompat.startForegroundService(
                    context, Intent(context, RecentsFloatService::class.java)
                )
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, RecentsFloatService::class.java))
            } catch (_: Exception) {
            }
        }

    }

    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var rootView: FrameLayout? = null
    private var panelView: LinearLayout? = null
    private var panelRow: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var panelOpen = false
    private var selectMode = false
    private var panelApps: List<String> = emptyList()
    private var highlightIndex = -1

    private val collapseRunnable = Runnable { collapsePanel() }

    // 看门狗：触发带被系统摘掉（权限变化/显示切换/厂商清理）时补回来，
    // 杜绝手势凭空失效。面板展开时不打扰，只等超时收起。
    private val watchdogRunnable = object : Runnable {
        override fun run() {
            ensureBand()
            handler.postDelayed(this, WATCHDOG_MS)
        }
    }

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density).toInt()
    private fun pxToDp(px: Float): Float = px / resources.displayMetrics.density

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!UiPrefs.isRecentsFloatEnabled(this) || !Settings.canDrawOverlays(this) ||
            !hasUsageStatsPermission(this)
        ) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundNotification()
        showBand()
        handler.removeCallbacks(watchdogRunnable)
        handler.postDelayed(watchdogRunnable, WATCHDOG_MS)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        removeFloat()
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // 横竖屏/显示变化后窗口可能被系统挪位或摘掉：立刻自检补回底边中间
        ensureBand()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // 任务被划掉时厂商可能连带停服务：开关还开着就把自己拉回来
        if (recentsFloatShouldShow(
                UiPrefs.isRecentsFloatEnabled(this),
                Settings.canDrawOverlays(this) && hasUsageStatsPermission(this)
            )
        ) {
            startIfEnabled(this)
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun startForegroundNotification() {
        val channelId = "recents_float"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(channelId, "多任务手势", NotificationManager.IMPORTANCE_MIN)
        )
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("多任务手势开着")
            .setContentText("从屏幕底部中间上滑，左右选应用松手切换")
            .setOngoing(true)
            .build()
        startForeground(0xBE57, notification)
    }

    /**
     * 触发带自检：开关开着就一直在底边中间（隐形，不挡操作）。
     * 窗口不在了补加，位置/触摸标志被改过就拉回；面板展开时只查窗口在不在。
     * 只有开关关/授权撤了才停服务撤掉（onStartCommand 入口把关）。
     */
    private fun ensureBand() {
        if (!recentsFloatShouldShow(
                UiPrefs.isRecentsFloatEnabled(this),
                Settings.canDrawOverlays(this) && hasUsageStatsPermission(this)
            )
        ) {
            stopSelf()
            return
        }
        val root = rootView
        if (root == null || !root.isAttachedToWindow) {
            if (root != null) removeFloat()
            showBand()
            return
        }
        if (panelOpen) return
        root.visibility = View.VISIBLE
        params?.let { p ->
            val fixed = p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            if (p.flags != fixed || p.gravity != (Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL) ||
                p.x != 0 || p.y != 0 || p.width != dp(BAND_WIDTH_DP) ||
                p.height != dp(BAND_HEIGHT_DP)
            ) {
                p.flags = fixed
                p.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                p.x = 0
                p.y = 0
                p.width = dp(BAND_WIDTH_DP)
                p.height = dp(BAND_HEIGHT_DP)
                updateLayout()
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showBand() {
        if (rootView != null) {
            ensureBand()
            return
        }
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val root = buildView()
        val p = WindowManager.LayoutParams(
            dp(BAND_WIDTH_DP),
            dp(BAND_HEIGHT_DP),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                // 落进导航栏区域：触发带正压系统横线那一小块手势区
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = 0
        }
        params = p
        root.visibility = View.VISIBLE
        try {
            wm.addView(root, p)
            rootView = root
        } catch (_: Exception) {
        }
    }

    private fun buildView(): FrameLayout {
        val root = FrameLayout(this)

        // 上滑升起的面板（平时藏着）：一排应用，当前居中、左右待命
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
            background = GradientDrawable().apply {
                cornerRadius = dp(18f).toFloat()
                setColor(0xF2FFFDF8.toInt())
            }
            elevation = dp(6f).toFloat()
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = dp(PANEL_BOTTOM_MARGIN_DP) }
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        panel.addView(row)
        panelView = panel
        panelRow = row
        root.addView(panel)

        attachTouch(root)
        return root
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachTouch(root: View) {
        var downX = 0f
        var downY = 0f
        var velocityTracker: VelocityTracker? = null
        var risen = false

        root.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    risen = false
                    refreshTracker()
                    handler.removeCallbacks(collapseRunnable)
                    velocityTracker?.recycle()
                    velocityTracker = VelocityTracker.obtain()
                    velocityTracker?.addMovement(event)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    velocityTracker?.addMovement(event)
                    val dxDp = pxToDp(event.rawX - downX)
                    val dyDp = pxToDp(event.rawY - downY)
                    // 上滑过触发距离：面板跟手指升起（不等松手），左右滑选
                    if (!risen && -dyDp >= RECENTS_GESTURE_TRIGGER_UP_DP) {
                        risen = true
                        openPanel(select = false)
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    if (risen) {
                        // 面板随手指上下：滑回底部面板沉回去，松手即取消
                        val lift = (-dyDp - RECENTS_GESTURE_TRIGGER_UP_DP)
                            .coerceIn(-PANEL_BOTTOM_MARGIN_DP, 24f)
                        panelView?.translationY = -dp(lift).toFloat()
                        updateHighlight(view, dxDp)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dxDp = pxToDp(event.rawX - downX)
                    val dyDp = pxToDp(event.rawY - downY)
                    velocityTracker?.addMovement(event)
                    velocityTracker?.computeCurrentVelocity(1000)
                    val vyDp = pxToDp(velocityTracker?.yVelocity ?: 0f)
                    velocityTracker?.recycle()
                    velocityTracker = null
                    panelView?.translationY = 0f
                    if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
                        // 系统抢走手势（上滑回家）：面板不升起/收起，直接回家，不误切
                        collapsePanel()
                        return@setOnTouchListener true
                    }
                    when (classifyRecentsGesture(dxDp, dyDp, vyDp)) {
                        RecentsFloatGesture.SWITCH_LEFT -> {
                            collapsePanel()
                            switchTo(
                                trackerFor(packageName).previous,
                                "左边还没有应用"
                            )
                        }
                        RecentsFloatGesture.SWITCH_RIGHT -> {
                            collapsePanel()
                            switchTo(
                                trackerFor(packageName).third,
                                "右边还没有应用"
                            )
                        }
                        RecentsFloatGesture.GO_HOME -> {
                            collapsePanel()
                            goHome()
                        }
                        RecentsFloatGesture.EXPAND -> {
                            val target = panelApps.getOrNull(highlightIndex)
                            val current =
                                trackerFor(packageName).current
                            if (target != null && target != current) {
                                // 左右滑选后松手：切高亮那个
                                collapsePanel()
                                switchTo(target, "这个应用打不开了")
                            } else {
                                // 停住松手不选：展开一排停住点选，超时收起
                                openPanel(select = true)
                                scheduleCollapse()
                            }
                        }
                        RecentsFloatGesture.NONE -> {
                            // 没滑够/滑回底部取消；点选态点触发带收起
                            collapsePanel()
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    /**
     * 展开面板。手势中（select=false）只露三应用：左·当前·右；
     * 停住点选（select=true）展开最近一排最多 6 个。
     * 排位和 v2 三段左右关系一致，切后重排三应用一滑互达。
     */
    private fun openPanel(select: Boolean) {
        val tracker = trackerFor(packageName)
        val recent = tracker.recentApps
        if (recent.isEmpty()) return
        val ordered = mutableListOf<String>()
        tracker.previous?.let { ordered.add(it) }
        tracker.current?.let { ordered.add(it) }
        if (select) {
            ordered.addAll(recent.drop(2))
        } else {
            tracker.third?.let { ordered.add(it) }
        }
        panelApps = ordered.take(if (select) PANEL_MAX_APPS else 3)
        highlightIndex = panelApps.indexOf(tracker.current)
        val panel = panelView ?: return
        val row = panelRow ?: return
        row.removeAllViews()
        panelApps.forEachIndexed { index, pkg ->
            row.addView(buildPanelItem(pkg, isCurrent = pkg == tracker.current, index))
        }
        panel.visibility = View.VISIBLE
        panelOpen = true
        selectMode = select
        params?.let { p ->
            val screenW = resources.displayMetrics.widthPixels
            p.width = minOf(screenW - dp(16f), dp(PANEL_WIDTH_DP))
            p.height = dp(PANEL_HEIGHT_DP)
        }
        updateLayout()
        applyHighlight()
    }

    private fun buildPanelItem(pkg: String, isCurrent: Boolean, index: Int): View {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8f), dp(6f), dp(8f), dp(6f))
            layoutParams = LinearLayout.LayoutParams(
                dp(54f), LinearLayout.LayoutParams.WRAP_CONTENT
            )
            isClickable = true
            setOnClickListener {
                // 点选只在停住展开态生效；手势中手指还没松开，不会走到这里
                if (!selectMode) return@setOnClickListener
                handler.removeCallbacks(collapseRunnable)
                collapsePanel()
                if (!isCurrent) switchTo(pkg, "这个应用打不开了")
            }
        }
        val icon = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34f), dp(34f))
        }
        val label = TextView(this).apply {
            textSize = 11f
            gravity = Gravity.CENTER
            maxLines = 1
            maxWidth = dp(50f)
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(if (isCurrent) 0xFF1F1D1A.toInt() else 0xFF6B655E.toInt())
        }
        try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            icon.setImageDrawable(packageManager.getApplicationIcon(info))
            label.text = packageManager.getApplicationLabel(info)
        } catch (_: Exception) {
            label.text = pkg
        }
        item.addView(icon)
        item.addView(label)
        item.tag = index
        return item
    }

    /** 上滑后左右滑选：高亮随手指逐格走（以当前为起点），过格轻震。 */
    private fun updateHighlight(view: View, dxDp: Float) {
        if (panelApps.isEmpty()) return
        val tracker = trackerFor(packageName)
        val currentIndex = panelApps.indexOf(tracker.current).coerceAtLeast(0)
        val offset = kotlin.math.round(dxDp / 54f).toInt()
        val target = (currentIndex + offset).coerceIn(0, panelApps.lastIndex)
        if (target != highlightIndex) {
            highlightIndex = target
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            applyHighlight()
        }
    }

    private fun applyHighlight() {
        val row = panelRow ?: return
        for (i in 0 until row.childCount) {
            val child = row.getChildAt(i)
            child.background = if (i == highlightIndex) {
                GradientDrawable().apply {
                    cornerRadius = dp(12f).toFloat()
                    setColor(0xFFF3E3BC.toInt())
                }
            } else {
                null
            }
        }
    }

    private fun scheduleCollapse() {
        handler.removeCallbacks(collapseRunnable)
        handler.postDelayed(collapseRunnable, PANEL_TIMEOUT_MS)
    }

    private fun collapsePanel() {
        handler.removeCallbacks(collapseRunnable)
        if (!panelOpen) return
        panelOpen = false
        selectMode = false
        panelView?.visibility = View.GONE
        panelView?.translationY = 0f
        params?.let { p ->
            p.width = dp(BAND_WIDTH_DP)
            p.height = dp(BAND_HEIGHT_DP)
        }
        updateLayout()
    }

    private fun updateLayout() {
        val root = rootView ?: return
        val p = params ?: return
        try {
            windowManager?.updateViewLayout(root, p)
        } catch (_: Exception) {
        }
    }

    private fun switchTo(pkg: String?, emptyHint: String) {
        if (pkg == null) {
            Toast.makeText(this, emptyHint, Toast.LENGTH_SHORT).show()
            return
        }
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent == null) {
            Toast.makeText(this, "这个应用打不开了", Toast.LENGTH_SHORT).show()
            return
        }
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        )
        try {
            startActivity(intent)
            // 乐观记账：目标立刻变当前，UsageEvents 滞后事件靠水位挡住不冲排位
            trackerFor(packageName).onForeground(pkg, trackable = true)
        } catch (_: Exception) {
            Toast.makeText(this, "这个应用打不开了", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * 从使用情况访问回放前台事件刷新账本：只查水位之后的新事件
     * （首次回看 12 小时补排位）。没授权/查不到就保持旧账本。
     */
    private fun refreshTracker() {
        try {
            val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val now = System.currentTimeMillis()
            val start = if (trackerWatermarkMillis == 0L) {
                now - TRACKER_LOOKBACK_MS
            } else {
                trackerWatermarkMillis
            }
            val usageEvents = usm.queryEvents(start, now) ?: return
            val events = mutableListOf<RecentForegroundEvent>()
            val e = UsageEvents.Event()
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(e)
                if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                    events.add(RecentForegroundEvent(e.packageName, e.timeStamp))
                }
            }
            val imePackages = try {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE)
                    as InputMethodManager
                imm.enabledInputMethodList.map { it.packageName }.toSet()
            } catch (_: Exception) {
                emptySet()
            }
            trackerWatermarkMillis = replayRecentForegroundEvents(
                trackerFor(packageName), events, trackerWatermarkMillis
            ) { pkg ->
                isTrackablePackage(
                    pkg = pkg,
                    ownPackage = packageName,
                    imePackages = imePackages,
                    hasLaunchIntent = packageManager.getLaunchIntentForPackage(pkg) != null,
                )
            }
        } catch (_: Exception) {
        }
    }

    /** 正上快甩回桌面：和系统上滑回家同结果（拉起 AI 桌面）。 */
    private fun goHome() {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
            ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        )
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun removeFloat() {
        rootView?.let { v ->
            try {
                windowManager?.removeView(v)
            } catch (_: Exception) {
            }
            rootView = null
        }
        panelOpen = false
        selectMode = false
    }
}
