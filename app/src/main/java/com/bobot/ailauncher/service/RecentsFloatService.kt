package com.bobot.ailauncher.service

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowInsets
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
import com.bobot.ailauncher.data.RECENTS_BAND_HEIGHT_DP
import com.bobot.ailauncher.data.RECENTS_BAND_WIDTH_DP
import com.bobot.ailauncher.data.RECENTS_GESTURE_HOLD_MS
import com.bobot.ailauncher.data.RECENTS_GESTURE_TRIGGER_DY_DP
import com.bobot.ailauncher.data.RecentAppsTracker
import com.bobot.ailauncher.data.RecentForegroundEvent
import com.bobot.ailauncher.data.RecentsFloatGesture
import com.bobot.ailauncher.data.UiPrefs
import com.bobot.ailauncher.data.classifyRecentsGesture
import com.bobot.ailauncher.data.hasUsageStatsPermission
import com.bobot.ailauncher.data.isTrackablePackage
import com.bobot.ailauncher.data.recentsBandTouchable
import com.bobot.ailauncher.data.recentsFloatShouldShow
import com.bobot.ailauncher.data.recentsHoldShouldSelect
import com.bobot.ailauncher.data.recentsPanelOrder
import com.bobot.ailauncher.data.recentsPanelStale
import com.bobot.ailauncher.data.replayRecentForegroundEvents

/**
 * 多任务手势（Bob 2027-01-02 定口径）：只保留底部上滑触发，屏幕内
 * 长按/横滑触发入口去掉。平时什么都没有——只在屏幕最底边中间留一条
 * 极薄隐形触发带（10dp，只压系统手势条区，不压空格键/应用底栏）。
 *
 * - 从最底边上滑：最近应用面板升起（一套面板最多 6 个，当前居中、
 *   最近的左右待命、更早的往外排），升起后横移选格，松手切高亮那个；
 *   升起后手指停住转停住点选。静止长按/点按/纯横滑一律不触发。
 * - 键盘升起时触发带整带触摸透传（IME insets 感知），空格键优先。
 * - 704 上滑曾与系统手势冲突+遮罩卡住：面板独立窗口只占自身大小、
 *   手势中不拦截触摸、保险收起随开随挂、系统抢手势发 CANCEL 立刻
 *   收起自恢复——705 的防线全保留，只换触发判定。
 *
 * 开关在设置「桌面」区（多任务手势），要悬浮窗+使用情况访问两项授权。
 * 应用顺序靠 UsageEvents 前台事件回放记账，不用无障碍。前台服务保活；
 * 看门狗自检触发带被系统摘掉时补回来。
 */
class RecentsFloatService : Service() {

    companion object {
        // 隐形触发带尺寸在 data 层（单测钉住极薄）：170x10dp 贴最底边
        private const val BAND_WIDTH_DP = RECENTS_BAND_WIDTH_DP
        private const val BAND_HEIGHT_DP = RECENTS_BAND_HEIGHT_DP
        private const val PANEL_TIMEOUT_MS = 3000L
        // 手势中面板的保险收起：UP/CANCEL 丢失（系统抢手势）也绝不常驻
        private const val PANEL_GESTURE_TIMEOUT_MS = 4000L
        private const val WATCHDOG_MS = 2000L
        // 面板升起后离底边的距离（跟手指升起时以此为满格）
        private const val PANEL_BOTTOM_MARGIN_DP = 28f
        // 面板每格宽度（高亮逐格步距与它一致）；窄屏 6 格时按屏宽收窄
        private const val PANEL_ITEM_WIDTH_DP = 54f
        private const val PANEL_HORIZONTAL_PADDING_DP = 20f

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
    private var panelParams: WindowManager.LayoutParams? = null
    private var pillView: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var panelOpen = false
    private var panelOpenedAtMillis = 0L
    private var selectMode = false
    private var panelApps: List<String> = emptyList()
    private var highlightIndex = -1
    private var panelItemWidthDp = PANEL_ITEM_WIDTH_DP
    // 键盘是否可见（IME insets）：可见时触发带透传，空格键等底部功能优先
    private var imeVisible = false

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

    // 锁屏立刻收面板：704 时锁屏是唯一恢复手段，收起动作本身不该等它
    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            collapsePanel()
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        try {
            registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
        } catch (_: Exception) {
        }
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
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: Exception) {
        }
        handler.removeCallbacksAndMessages(null)
        removeFloat()
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // 横竖屏/显示变化后窗口可能被系统挪位或摘掉：面板先收，自检补回触发带
        collapsePanel()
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
            .setContentText("从屏幕最底边上滑选应用松手切换，键盘打开时自动让开")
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
        // 704 根因防线：面板打开超时/窗口已摘却没收起（触摸流丢失），
        // 强制收起——绝不让面板窗口常驻拦截屏幕下方点按
        if (panelOpen && (panelView?.isAttachedToWindow != true ||
                recentsPanelStale(
                    panelOpenedAtMillis, SystemClock.elapsedRealtime(),
                    PANEL_GESTURE_TIMEOUT_MS + 1000L
                ))
        ) {
            collapsePanel()
        }
        val root = rootView
        if (root == null || !root.isAttachedToWindow) {
            if (root != null) removeFloat()
            showBand()
            return
        }
        root.visibility = View.VISIBLE
        params?.let { p ->
            // 键盘可见时保持透传，看门狗不许把触摸抢回来压空格键
            val fixed = if (recentsBandTouchable(imeVisible)) {
                p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            } else {
                p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            }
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
                // 落进导航栏区域：触发带正压系统手势条那一小块区域
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                // 重加窗口时若键盘还开着，直接以透传态出生
                (if (recentsBandTouchable(imeVisible)) 0
                else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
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
        // 触发反馈小横线：平时全透明，按下浮现、随上滑长大，触发时变金。
        // 只在手指按住期间出现，不常驻、不挡操作（Bob 2026-12-31 要触发反馈）
        val pill = View(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(3f).toFloat()
                setColor(0xFF8A8175.toInt())
            }
            alpha = 0f
            layoutParams = FrameLayout.LayoutParams(dp(56f), dp(4f)).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(3f)
            }
        }
        pillView = pill
        root.addView(pill)
        attachImeListener(root)
        attachTouch(root)
        return root
    }

    /**
     * 键盘感知：悬浮窗收 IME insets（Android 11+ isVisible(ime)），键盘
     * 升起整带切 FLAG_NOT_TOUCHABLE 透传——空格键长按语音等底部功能
     * 不再被触发带吃掉；键盘收起恢复上滑触发。个别厂商不给悬浮窗派
     * IME insets 时 imeVisible 恒假，靠极薄带+静止长按不触发兜底。
     */
    private fun attachImeListener(root: View) {
        root.setOnApplyWindowInsetsListener { _, insets ->
            val visible = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.isVisible(WindowInsets.Type.ime()) ||
                    insets.getInsets(WindowInsets.Type.ime()).bottom > 0
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetBottom > dp(120f)
            }
            if (visible != imeVisible) {
                imeVisible = visible
                if (visible) collapsePanel()
                params?.let { p ->
                    p.flags = if (recentsBandTouchable(imeVisible)) {
                        p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                    } else {
                        p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    }
                    updateLayout()
                }
            }
            insets
        }
    }

    /**
     * 面板是独立窗口、只占面板自身大小（704 根因：旧版把触发带窗口
     * 中途扩到 360x140dp，透明区域整块拦截下方点按，触摸流一丢就常驻）。
     * 手势中面板 FLAG_NOT_TOUCHABLE 纯展示；停住点选才可点，且只拦面板内。
     */
    private fun buildPanelView(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
            background = GradientDrawable().apply {
                cornerRadius = dp(18f).toFloat()
                setColor(0xF2FFFDF8.toInt())
            }
            elevation = dp(6f).toFloat()
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        panel.addView(row)
        panelRow = row
        return panel
    }

    private fun showPill(progress: Float, triggered: Boolean) {
        pillView?.apply {
            alpha = 0.9f
            scaleX = 0.6f + 0.9f * progress.coerceIn(0f, 1f)
            background = GradientDrawable().apply {
                cornerRadius = dp(3f).toFloat()
                setColor(if (triggered) 0xFFC99A2E.toInt() else 0xFF8A8175.toInt())
            }
        }
    }

    private fun hidePill() {
        pillView?.alpha = 0f
    }

    /** 触发/切换震动反馈：performHapticFeedback 在悬浮窗上不稳，直接走 Vibrator。 */
    private fun buzz(millis: Long) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager)
                    .defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.vibrate(
                VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } catch (_: Exception) {
        }
    }

    /**
     * 只认底部上滑触发（Bob 2027-01-02）：静止长按/点按/纯横滑永不
     * 触发，不抢空格键等底部功能；上滑过阈值面板升起，之后横移选格、
     * 松手切换，升起后停住转停住点选。系统抢手势发 CANCEL 立刻收起
     * 自恢复，面板独立窗不留遮罩（704 防线）。
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun attachTouch(root: View) {
        var downX = 0f
        var downY = 0f
        var risen = false
        var holdExpanded = false
        var fingerDown = false
        var holdAnchorX = 0f
        var holdAnchorY = 0f
        val holdRunnable = Runnable {
            // 只有上滑已升起后停住才转点选；静止长按本身永不触发
            if (!fingerDown || !recentsHoldShouldSelect(risen, holdExpanded)) {
                return@Runnable
            }
            if (openPanel(select = true, preserveHighlight = true)) {
                holdExpanded = true
                buzz(20L)
                showPill(1f, triggered = true)
            }
        }

        root.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    holdAnchorX = event.rawX
                    holdAnchorY = event.rawY
                    risen = false
                    holdExpanded = false
                    fingerDown = true
                    showPill(0f, triggered = false)
                    refreshTracker()
                    // 不摘保险收起：按下后触摸流再丢，面板也要自己收掉
                    if (panelOpen) scheduleCollapse(PANEL_GESTURE_TIMEOUT_MS)
                    handler.removeCallbacks(holdRunnable)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dxDp = pxToDp(event.rawX - downX)
                    val dyDp = pxToDp(event.rawY - downY)
                    showPill(-dyDp / RECENTS_GESTURE_TRIGGER_DY_DP, risen)
                    // 上滑过触发距离且纵向占主导：面板升起，触发瞬间震
                    // 一下+横线变金；横滑/长按/点按不走到这里
                    if (!risen && !holdExpanded &&
                        classifyRecentsGesture(dxDp, dyDp) == RecentsFloatGesture.RISE
                    ) {
                        risen = true
                        holdAnchorX = event.rawX
                        holdAnchorY = event.rawY
                        if (openPanel(select = false)) {
                            buzz(20L)
                            showPill(1f, triggered = true)
                            handler.removeCallbacks(holdRunnable)
                            handler.postDelayed(
                                holdRunnable, RECENTS_GESTURE_HOLD_MS
                            )
                        } else {
                            buzz(40L)
                            Toast.makeText(
                                this@RecentsFloatService,
                                "还没有可切换的应用，先打开几个应用再试",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    if (risen && !holdExpanded) {
                        updateHighlight(view, dxDp)
                        // 还在动就不是停住：移动过锚点重计点选计时
                        val movedDp = kotlin.math.max(
                            kotlin.math.abs(pxToDp(event.rawX - holdAnchorX)),
                            kotlin.math.abs(pxToDp(event.rawY - holdAnchorY))
                        )
                        if (movedDp > 12f) {
                            holdAnchorX = event.rawX
                            holdAnchorY = event.rawY
                            handler.removeCallbacks(holdRunnable)
                            handler.postDelayed(
                                holdRunnable, RECENTS_GESTURE_HOLD_MS
                            )
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    fingerDown = false
                    handler.removeCallbacks(holdRunnable)
                    hidePill()
                    if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
                        // 系统抢走手势：面板立刻收起自恢复，不误切、不留遮罩
                        collapsePanel()
                        return@setOnTouchListener true
                    }
                    when {
                        holdExpanded -> {
                            // 升起后停住的面板停住点选，超时自动收起
                            scheduleCollapse(PANEL_TIMEOUT_MS)
                        }
                        risen -> {
                            val target = panelApps.getOrNull(highlightIndex)
                            val current = trackerFor(packageName).current
                            collapsePanel()
                            if (target != null && target != current) {
                                switchTo(target, "这个应用打不开了")
                            }
                        }
                        else -> {
                            // 点按/长按/横滑/没滑够：什么都不发生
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
     * 打开面板：一套面板、一种排位（[recentsPanelOrder]，当前居中、
     * 最近左右待命、更早往外，最多 6 个）。上滑升起（select=false，
     * 纯展示不拦截触摸）和升起后停住点选（select=true，可点）是
     * 同一排，保险收起时长不同。没有第二段。
     */
    private fun openPanel(select: Boolean, preserveHighlight: Boolean = false): Boolean {
        val tracker = trackerFor(packageName)
        panelApps = recentsPanelOrder(tracker.recentApps)
        if (panelApps.isEmpty()) return false
        // 一排最多 6 个：窄屏时格子收窄，保证整排不超出屏幕两侧被裁
        val screenWidthDp = resources.displayMetrics.widthPixels /
            resources.displayMetrics.density
        panelItemWidthDp = minOf(
            PANEL_ITEM_WIDTH_DP,
            (screenWidthDp - PANEL_HORIZONTAL_PADDING_DP) / panelApps.size
        ).coerceAtLeast(44f)
        if (!preserveHighlight || highlightIndex !in panelApps.indices) {
            highlightIndex = panelApps.indexOf(tracker.current)
        }
        val wm = windowManager
            ?: (getSystemService(Context.WINDOW_SERVICE) as WindowManager)
                .also { windowManager = it }
        val panel = panelView ?: buildPanelView().also { panelView = it }
        val row = panelRow ?: return false
        row.removeAllViews()
        panelApps.forEachIndexed { index, pkg ->
            row.addView(buildPanelItem(pkg, isCurrent = pkg == tracker.current, index))
        }
        // 手势中纯展示不拦截触摸；停住点选才放开，且窗口只有面板大小
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            (if (select) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        try {
            if (panel.isAttachedToWindow) {
                panelParams?.let { pp ->
                    pp.flags = flags
                    wm.updateViewLayout(panel, pp)
                }
            } else {
                val pp = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    else
                        @Suppress("DEPRECATION")
                        WindowManager.LayoutParams.TYPE_PHONE,
                    flags,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    y = dp(PANEL_BOTTOM_MARGIN_DP)
                }
                panelParams = pp
                wm.addView(panel, pp)
            }
        } catch (_: Exception) {
            panelOpen = false
            return false
        }
        panelOpen = true
        selectMode = select
        panelOpenedAtMillis = SystemClock.elapsedRealtime()
        // 保险收起随开随挂：之后任何触摸流丢失都不会常驻拦截
        scheduleCollapse(if (select) PANEL_TIMEOUT_MS else PANEL_GESTURE_TIMEOUT_MS)
        applyHighlight()
        return true
    }

    private fun buildPanelItem(pkg: String, isCurrent: Boolean, index: Int): View {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8f), dp(6f), dp(8f), dp(6f))
            layoutParams = LinearLayout.LayoutParams(
                dp(panelItemWidthDp), LinearLayout.LayoutParams.WRAP_CONTENT
            )
            isClickable = true
            setOnClickListener {
                // 点选只在停住点选态生效；手势中手指还没松开，不会走到这里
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
            maxWidth = dp(panelItemWidthDp - 4f)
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

    /** 升起后横移选格：高亮随手指逐格走（以当前为起点），过格轻震。 */
    private fun updateHighlight(view: View, dxDp: Float) {
        if (panelApps.isEmpty()) return
        val tracker = trackerFor(packageName)
        val currentIndex = panelApps.indexOf(tracker.current).coerceAtLeast(0)
        val offset = kotlin.math.round(dxDp / panelItemWidthDp).toInt()
        val target = (currentIndex + offset).coerceIn(0, panelApps.lastIndex)
        if (target != highlightIndex) {
            highlightIndex = target
            buzz(8L)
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

    private fun scheduleCollapse(delayMs: Long = PANEL_TIMEOUT_MS) {
        handler.removeCallbacks(collapseRunnable)
        handler.postDelayed(collapseRunnable, delayMs)
    }

    /** 收起=把面板窗口整个摘掉，不留透明拦截层；触发带窗口尺寸从不变化。 */
    private fun collapsePanel() {
        handler.removeCallbacks(collapseRunnable)
        panelOpen = false
        selectMode = false
        panelOpenedAtMillis = 0L
        hidePill()
        panelView?.let { panel ->
            panel.translationY = 0f
            if (panel.isAttachedToWindow) {
                try {
                    windowManager?.removeView(panel)
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun updateLayout() {
        val root = rootView ?: return
        val p = params ?: return
        try {
            windowManager?.updateViewLayout(root, p)
        } catch (_: Exception) {
            // 窗口状态已坏：摘掉重加，失败自动恢复而不是留半死窗口
            removeFloat()
            showBand()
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
            buzz(12L)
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
            // 首次回看 12 小时事件成百上千，逐条查启动入口会卡住按下那一帧
            // （上滑没反应的一半原因）：包名判定结果缓存，一包只查一次
            val trackableCache = mutableMapOf<String, Boolean>()
            trackerWatermarkMillis = replayRecentForegroundEvents(
                trackerFor(packageName), events, trackerWatermarkMillis
            ) { pkg ->
                trackableCache.getOrPut(pkg) {
                    isTrackablePackage(
                        pkg = pkg,
                        ownPackage = packageName,
                        imePackages = imePackages,
                        hasLaunchIntent =
                            packageManager.getLaunchIntentForPackage(pkg) != null,
                    )
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun removeFloat() {
        collapsePanel()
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
