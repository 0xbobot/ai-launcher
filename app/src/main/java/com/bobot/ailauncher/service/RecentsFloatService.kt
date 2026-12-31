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
import com.bobot.ailauncher.data.recentsPanelStale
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
 * 看门狗自检触发带被系统摘掉时补回来。704 修复：面板独立窗口不拦截、
 * 打开即挂保险收起、触发震动+横线反馈，触摸流丢失自动恢复。
 */
class RecentsFloatService : Service() {

    companion object {
        // 隐形触发带：底边中间一小段，落在系统手势区内、应用内容区之外
        private const val BAND_WIDTH_DP = 190f
        private const val BAND_HEIGHT_DP = 18f
        private const val PANEL_MAX_APPS = 6
        private const val PANEL_TIMEOUT_MS = 3000L
        // 手势中面板的保险收起：UP/CANCEL 丢失（系统抢手势）也绝不常驻
        private const val PANEL_GESTURE_TIMEOUT_MS = 4000L
        private const val WATCHDOG_MS = 2000L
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
    private var panelParams: WindowManager.LayoutParams? = null
    private var pillView: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var panelOpen = false
    private var panelOpenedAtMillis = 0L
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
        // 触发反馈小横线：平时全透明，按下浮现、随上滑长大，触发时变金。
        // 只在手指按住期间出现，不常驻、不挡操作（Bob 2026-12-31 要触发反馈）
        val pill = View(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(3f).toFloat()
                setColor(0xFF8A8175.toInt())
            }
            alpha = 0f
            layoutParams = FrameLayout.LayoutParams(dp(56f), dp(5f)).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(6f)
            }
        }
        pillView = pill
        root.addView(pill)
        attachTouch(root)
        return root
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
                    showPill(0f, triggered = false)
                    refreshTracker()
                    // 不摘保险收起：按下后触摸流再丢，面板也要自己收掉
                    if (panelOpen) scheduleCollapse(PANEL_GESTURE_TIMEOUT_MS)
                    velocityTracker?.recycle()
                    velocityTracker = VelocityTracker.obtain()
                    velocityTracker?.addMovement(event)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    velocityTracker?.addMovement(event)
                    val dxDp = pxToDp(event.rawX - downX)
                    val dyDp = pxToDp(event.rawY - downY)
                    showPill(-dyDp / RECENTS_GESTURE_TRIGGER_UP_DP, risen)
                    // 上滑过触发距离：面板跟手指升起（不等松手），左右滑选；
                    // 触发瞬间震一下+横线变金，让用户知道手势被接住了
                    if (!risen && -dyDp >= RECENTS_GESTURE_TRIGGER_UP_DP) {
                        risen = true
                        if (openPanel(select = false)) {
                            buzz(20L)
                            showPill(1f, triggered = true)
                        } else {
                            buzz(40L)
                            Toast.makeText(
                                this@RecentsFloatService,
                                "还没有可切换的应用，先打开几个应用再试",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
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
                    hidePill()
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
                            } else if (openPanel(select = true)) {
                                // 停住松手不选：展开一排停住点选，超时收起
                                buzz(12L)
                            } else {
                                collapsePanel()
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
    private fun openPanel(select: Boolean): Boolean {
        val tracker = trackerFor(packageName)
        val recent = tracker.recentApps
        if (recent.isEmpty()) return false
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

    /** 正上快甩回桌面：和系统上滑回家同结果（拉起 AI 桌面）。 */
    private fun goHome() {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
            ?: Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        )
        try {
            buzz(12L)
            startActivity(intent)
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
