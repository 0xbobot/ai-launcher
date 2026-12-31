package com.bobot.ailauncher.service

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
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
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.bobot.ailauncher.R
import com.bobot.ailauncher.data.RecentsFloatGesture
import com.bobot.ailauncher.data.UiPrefs
import com.bobot.ailauncher.data.classifyRecentsFloatGesture
import com.bobot.ailauncher.data.recentsFloatShouldShow

/**
 * 多任务浮窗 v2（Bob 2026-12-30）：一根三段细横线贴屏幕底部，位置和系统
 * 手势条差不多、比系统横线更粗一些把它覆盖掉。中间段=当前应用，左右段=
 * 上一个/上上个，三个应用任一出发一甩到达。
 *
 * - 点按：唤起系统最近任务（无障碍 GLOBAL_ACTION_RECENTS）
 * - 快甩左/右：松手直切左段/右段应用，不展开
 * - 慢拖或按住：上方展开最近一排（最多 6 个），松手停住点选，超时收起
 * - 上滑：回家。横线覆盖了系统手势条位置，系统上滑回家可能被浮窗吃掉，
 *   所以回家由浮窗自己接管（拉起 AI 桌面）；贴底边外的系统手势不受影响。
 *
 * 平时只有约 8dp 高的线、不压内容；触摸窗透明放大保证好按。
 * 开关开着就永远固定在底部显示（Bob 2026-12-31：有时消失，改常驻）——
 * AI 桌面内、系统界面、输入法弹窗都不藏，不闲置淡出；窗口事件只当
 * 心跳触发自检，窗口被系统摘掉/服务重启后自动补回来。
 * 前台服务保活（specialUse，与低电量悬浮窗同款）；
 * 需要悬浮窗权限，没授权 startIfEnabled 直接不启动，设置页负责引导授权。
 */
class RecentsFloatService : Service() {

    companion object {
        // 触摸窗：视觉线细，触摸区透明放大；宽度收窄少挡应用底部内容
        private const val TOUCH_WIDTH_DP = 248f
        private const val TOUCH_HEIGHT_DP = 48f
        private const val EXPANDED_HEIGHT_DP = 144f
        // 三段线：总长约 168dp，中间段长而实（当前），左右段短而淡（待命）
        private const val SEGMENT_HEIGHT_DP = 8f
        private const val CENTER_SEGMENT_DP = 64f
        private const val SIDE_SEGMENT_DP = 40f
        private const val SEGMENT_GAP_DP = 12f
        private const val BAR_BOTTOM_MARGIN_DP = 5f
        private const val PANEL_MAX_APPS = 6
        private const val PANEL_TIMEOUT_MS = 3000L
        private const val PREVIEW_DELAY_MS = 250L
        private const val WATCHDOG_MS = 5000L

        private var instance: RecentsFloatService? = null

        /** 开关开着且悬浮窗已授权时启动（幂等，重复启动只刷新显隐）。 */
        fun startIfEnabled(context: Context) {
            if (!UiPrefs.isRecentsFloatEnabled(context)) return
            if (!Settings.canDrawOverlays(context)) return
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

        /**
         * 无障碍窗口监听报前台变化：只当心跳——浮窗常驻不显隐，
         * 借机自检窗口还在、刷新三段排位；服务不在了就按开关拉回来。
         */
        fun onForegroundChanged(context: Context) {
            val svc = instance
            if (svc == null) {
                // 服务被厂商杀掉但进程/无障碍还在：借窗口事件按开关拉回来
                startIfEnabled(context)
                return
            }
            svc.ensureVisible()
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var rootView: FrameLayout? = null
    private var barView: LinearLayout? = null
    private var leftSegment: View? = null
    private var rightSegment: View? = null
    private var panelView: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var panelOpen = false
    private var panelApps: List<String> = emptyList()
    private var highlightIndex = -1

    private val collapseRunnable = Runnable { collapsePanel() }

    // 常驻看门狗：窗口被系统摘掉（权限变化/显示切换/厂商清理）时补回来，
    // 顺带把显隐/透明度/触摸标志拉回常驻态，杜绝「有时消失」。
    private val watchdogRunnable = object : Runnable {
        override fun run() {
            ensureVisible()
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
        if (!UiPrefs.isRecentsFloatEnabled(this) || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundNotification()
        showFloat()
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
        // 横竖屏/显示变化后窗口可能被系统挪位或摘掉：立刻自检补回底部居中
        ensureVisible()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // 任务被划掉时厂商可能连带停服务：开关还开着就把自己拉回来常驻
        if (recentsFloatShouldShow(
                UiPrefs.isRecentsFloatEnabled(this), Settings.canDrawOverlays(this)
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
            NotificationChannel(channelId, "多任务浮窗", NotificationManager.IMPORTANCE_MIN)
        )
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("多任务浮窗开着")
            .setContentText("底部横线：左右快甩切应用，慢拖选更多，点按看最近任务")
            .setOngoing(true)
            .build()
        startForeground(0xBE57, notification)
    }

    /**
     * 常驻自检（Bob 2026-12-31）：开关开着就永远固定底部显示。
     * 窗口不在了补加，显隐/透明度/触摸标志被改过就拉回，排位顺带刷新。
     * 只有开关关/授权撤了才停服务消失（onStartCommand 入口把关）。
     */
    private fun ensureVisible() {
        if (!recentsFloatShouldShow(
                UiPrefs.isRecentsFloatEnabled(this), Settings.canDrawOverlays(this)
            )
        ) {
            stopSelf()
            return
        }
        val root = rootView
        if (root == null || !root.isAttachedToWindow) {
            // 窗口被系统摘掉：清掉旧引用重新加，位置仍是底部居中 y=0
            if (root != null) removeFloat()
            showFloat()
            return
        }
        root.visibility = View.VISIBLE
        barView?.alpha = 1f
        params?.let { p ->
            val fixed = p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            if (p.flags != fixed || p.gravity != (Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL) ||
                p.x != 0 || p.y != 0
            ) {
                p.flags = fixed
                p.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                p.x = 0
                p.y = 0
                updateLayout()
            }
        }
        refreshSegments()
    }

    private fun wakeBar() {
        // 不再闲置淡出（Bob：保持一直在）：触摸/切换只把透明度拉满
        barView?.alpha = 1f
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloat() {
        if (rootView != null) {
            // 已在显示：常驻自检一遍即可（显隐不看前台）
            ensureVisible()
            return
        }
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val root = buildView()
        val p = WindowManager.LayoutParams(
            dp(TOUCH_WIDTH_DP),
            dp(TOUCH_HEIGHT_DP),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                // 贴底覆盖系统手势条位置：允许窗口落进导航栏区域
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = 0
        }
        params = p
        // 常驻：加窗即显示，不等无障碍报前台（等事件正是「有时消失」来源之一，
        // 事件漏报/前台是自己时横线就一直藏着）。设置页上也照常固定底部。
        root.visibility = View.VISIBLE
        try {
            wm.addView(root, p)
            rootView = root
            refreshSegments()
            wakeBar()
        } catch (_: Exception) {
        }
    }

    private fun buildView(): FrameLayout {
        val root = FrameLayout(this)

        // 慢拖/按住展开的最近一排（平时藏着）：左·当前·右·更早，最多 6 个
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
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
            ).apply { bottomMargin = dp(TOUCH_HEIGHT_DP + 4f) }
        }
        panelView = panel
        root.addView(panel)

        // 底部三段细横线：触摸区透明放大，视觉只有一根线
        val touchArea = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(TOUCH_HEIGHT_DP),
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            )
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = dp(BAR_BOTTOM_MARGIN_DP) }
        }
        fun segment(widthDp: Float, color: Int): View = View(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(SEGMENT_HEIGHT_DP / 2).toFloat()
                setColor(color)
                setStroke(dp(1f), 0x59FFFFFF)
            }
            layoutParams = LinearLayout.LayoutParams(
                dp(widthDp), dp(SEGMENT_HEIGHT_DP)
            ).apply {
                leftMargin = dp(SEGMENT_GAP_DP / 2)
                rightMargin = dp(SEGMENT_GAP_DP / 2)
            }
        }
        // 中间段金色实（当前应用）；左右段灰淡（待命），没应用时藏起退化
        val left = segment(SIDE_SEGMENT_DP, 0xB38A847E.toInt())
        val center = segment(CENTER_SEGMENT_DP, 0xF2D9A441.toInt())
        val right = segment(SIDE_SEGMENT_DP, 0xB38A847E.toInt())
        leftSegment = left
        rightSegment = right
        bar.addView(left)
        bar.addView(center)
        bar.addView(right)
        barView = bar
        touchArea.addView(bar)
        root.addView(touchArea)

        attachTouch(touchArea)
        return root
    }

    /** 左右段显隐跟账本走：只用过两个应用时空侧不显示，一个时只剩中间段。 */
    private fun refreshSegments() {
        val tracker = PanelAccessibilityService.trackerFor(packageName)
        leftSegment?.visibility =
            if (tracker.previous != null) View.VISIBLE else View.INVISIBLE
        rightSegment?.visibility =
            if (tracker.third != null) View.VISIBLE else View.INVISIBLE
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachTouch(touchArea: View) {
        var downX = 0f
        var downY = 0f
        var downAt = 0L
        var velocityTracker: VelocityTracker? = null
        var previewShown = false
        var wasPanelOpen = false
        val previewRunnable = Runnable {
            previewShown = true
            openPanel()
        }

        touchArea.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    downAt = event.eventTime
                    previewShown = false
                    wasPanelOpen = panelOpen
                    handler.removeCallbacks(collapseRunnable)
                    wakeBar()
                    velocityTracker?.recycle()
                    velocityTracker = VelocityTracker.obtain()
                    velocityTracker?.addMovement(event)
                    // 按住稍停先浮一排看清左右是谁，松手不滑就停在展开态点选
                    handler.postDelayed(previewRunnable, PREVIEW_DELAY_MS)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    velocityTracker?.addMovement(event)
                    val dxDp = pxToDp(event.rawX - downX)
                    val dyDp = pxToDp(event.rawY - downY)
                    val elapsed = event.eventTime - downAt
                    // 慢拖：横移过阈值且按住够久，展开一排，高亮随手指走
                    if (!panelOpen && kotlin.math.abs(dxDp) >= 24f &&
                        kotlin.math.abs(dxDp) >= kotlin.math.abs(dyDp) &&
                        elapsed >= PREVIEW_DELAY_MS
                    ) {
                        handler.removeCallbacks(previewRunnable)
                        previewShown = true
                        openPanel()
                    }
                    if (panelOpen) updateHighlight(view, dxDp)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(previewRunnable)
                    val dxDp = pxToDp(event.rawX - downX)
                    val dyDp = pxToDp(event.rawY - downY)
                    val duration = event.eventTime - downAt
                    velocityTracker?.addMovement(event)
                    velocityTracker?.computeCurrentVelocity(1000)
                    val vxDp = pxToDp(velocityTracker?.xVelocity ?: 0f)
                    velocityTracker?.recycle()
                    velocityTracker = null
                    if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
                        if (!wasPanelOpen) collapsePanel()
                        return@setOnTouchListener true
                    }
                    when (classifyRecentsFloatGesture(dxDp, dyDp, vxDp, duration)) {
                        RecentsFloatGesture.TAP -> {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            if (wasPanelOpen) {
                                // 展开态点横线收起，不唤起
                                collapsePanel()
                            } else {
                                collapsePanel()
                                if (!PanelAccessibilityService.openRecents()) {
                                    Toast.makeText(
                                        this, "无障碍还没开，去设置里打开我",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                        RecentsFloatGesture.SWITCH_LEFT -> {
                            collapsePanel()
                            switchTo(
                                PanelAccessibilityService.trackerFor(packageName).previous,
                                "左边还没有应用"
                            )
                        }
                        RecentsFloatGesture.SWITCH_RIGHT -> {
                            collapsePanel()
                            switchTo(
                                PanelAccessibilityService.trackerFor(packageName).third,
                                "右边还没有应用"
                            )
                        }
                        RecentsFloatGesture.EXPAND -> {
                            // 慢拖松手停在展开态点选，超时自动收起
                            openPanel()
                            scheduleCollapse()
                        }
                        RecentsFloatGesture.GO_HOME -> {
                            collapsePanel()
                            goHome()
                        }
                        RecentsFloatGesture.NONE -> {
                            if (previewShown && kotlin.math.abs(dxDp) <= 10f) {
                                // 按住预览后原地松手：停在展开态点选
                                scheduleCollapse()
                            } else if (!wasPanelOpen) {
                                collapsePanel()
                            } else {
                                scheduleCollapse()
                            }
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    /** 展开最近一排：左·当前·右·更早（当前居中偏左），最多 6 个，点选切换。 */
    private fun openPanel() {
        val tracker = PanelAccessibilityService.trackerFor(packageName)
        val recent = tracker.recentApps
        if (recent.isEmpty()) return
        // 排位：[上一个, 当前, 上上个, 更早…]，和横线三段左右关系一致
        val ordered = mutableListOf<String>()
        tracker.previous?.let { ordered.add(it) }
        tracker.current?.let { ordered.add(it) }
        ordered.addAll(recent.drop(2))
        panelApps = ordered.take(PANEL_MAX_APPS)
        highlightIndex = panelApps.indexOf(tracker.current)
        val panel = panelView ?: return
        panel.removeAllViews()
        panelApps.forEachIndexed { index, pkg ->
            panel.addView(buildPanelItem(pkg, isCurrent = pkg == tracker.current, index))
        }
        panel.visibility = View.VISIBLE
        panelOpen = true
        params?.let { p ->
            val screenW = resources.displayMetrics.widthPixels
            p.width = minOf(screenW - dp(16f), dp(360f))
            p.height = dp(EXPANDED_HEIGHT_DP)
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

    /** 慢拖时高亮随手指逐格走（以当前为起点），过格轻震。 */
    private fun updateHighlight(view: View, dxDp: Float) {
        if (panelApps.isEmpty()) return
        val tracker = PanelAccessibilityService.trackerFor(packageName)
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
        val panel = panelView ?: return
        for (i in 0 until panel.childCount) {
            val child = panel.getChildAt(i)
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
        panelView?.visibility = View.GONE
        params?.let { p ->
            p.width = dp(TOUCH_WIDTH_DP)
            p.height = dp(TOUCH_HEIGHT_DP)
        }
        updateLayout()
        refreshSegments()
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
        } catch (_: Exception) {
            Toast.makeText(this, "这个应用打不开了", Toast.LENGTH_SHORT).show()
        }
    }

    /** 上滑回家：横线覆盖系统手势条，回家由浮窗接管（拉起 AI 桌面）。 */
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
    }
}
