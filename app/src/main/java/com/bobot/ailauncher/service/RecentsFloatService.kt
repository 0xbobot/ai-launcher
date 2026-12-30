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
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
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
import com.bobot.ailauncher.data.RECENTS_FLOAT_DRAG_MIN_DP
import com.bobot.ailauncher.data.RECENTS_FLOAT_SWITCH_DP
import com.bobot.ailauncher.data.RecentsFloatGesture
import com.bobot.ailauncher.data.UiPrefs
import com.bobot.ailauncher.data.classifyRecentsFloatGesture

/**
 * 多任务浮窗（Bob 2026-12-30 最小版）：贴右缘一颗小胶囊，常驻其他应用之上。
 * 点按唤起系统最近任务（无障碍 GLOBAL_ACTION_RECENTS），向左滑展开露上一个
 * 应用、滑过阈值松手切过去（再滑切回），上下拖挪位置并记住。
 * 右滑收起、长按菜单先不做。AI 桌面内不显示。
 *
 * 前台服务保活（specialUse，与低电量悬浮窗同款）；需要悬浮窗权限，
 * 没授权 startIfEnabled 直接不启动，设置页负责引导授权。
 */
class RecentsFloatService : Service() {

    companion object {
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

        /** 无障碍窗口监听报前台变化：AI 桌面内隐藏，其他应用上显示。 */
        fun onForegroundChanged(pkg: String) {
            instance?.updateVisibility(pkg)
        }
    }

    private var windowManager: WindowManager? = null
    private var rootView: FrameLayout? = null
    private var chipView: LinearLayout? = null
    private var chipIcon: ImageView? = null
    private var chipTitle: TextView? = null
    private var chipHint: TextView? = null
    private var params: WindowManager.LayoutParams? = null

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
        return START_STICKY
    }

    override fun onDestroy() {
        removeFloat()
        if (instance === this) instance = null
        super.onDestroy()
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
            .setContentText("点按看最近任务，左滑切上一个")
            .setOngoing(true)
            .build()
        startForeground(0xBE57, notification)
    }

    private fun updateVisibility(foregroundPkg: String) {
        val show = foregroundPkg != packageName
        rootView?.visibility = if (show) View.VISIBLE else View.GONE
        // 藏着时窗口也要不吃触摸，免得在 AI 桌面右缘留一块隐形挡手区
        params?.let { p ->
            p.flags = if (show) {
                p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            } else {
                p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            }
            updateLayout()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloat() {
        if (rootView != null) {
            // 已在显示：按账本里的前台刷新显隐即可
            val fg = PanelAccessibilityService.trackerFor(packageName).lastForeground
            if (fg != null) updateVisibility(fg)
            return
        }
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val root = buildView()
        val screenH = resources.displayMetrics.heightPixels
        val savedY = UiPrefs.getRecentsFloatY(this)
        val p = WindowManager.LayoutParams(
            dp(COLLAPSED_WIDTH_DP),
            dp(HEIGHT_DP),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.TOP
            y = if (savedY >= 0) savedY.coerceIn(0, screenH - dp(HEIGHT_DP))
            else (screenH * 0.58f).toInt()
        }
        params = p
        // 还不知道前台是谁（刚从设置里打开开关时前台是自己）先藏着，
        // 无障碍报下一次窗口切换再决定显隐，免得盖在设置页上。
        val fg = PanelAccessibilityService.trackerFor(packageName).lastForeground
        val showInitially = fg != null && fg != packageName
        root.visibility = if (showInitially) View.VISIBLE else View.GONE
        if (!showInitially) {
            p.flags = p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        try {
            wm.addView(root, p)
            rootView = root
        } catch (_: Exception) {
        }
    }

    private fun buildView(): FrameLayout {
        val root = FrameLayout(this)

        // 左滑展开时露出的上一个应用卡片（图标+名字+提示），平时藏着
        val chip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            background = GradientDrawable().apply {
                cornerRadius = dp(14f).toFloat()
                setColor(0xF2FFFDF8.toInt())
            }
            elevation = dp(6f).toFloat()
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.END or Gravity.CENTER_VERTICAL
            ).apply { rightMargin = dp(COLLAPSED_WIDTH_DP + 6f) }
        }
        val icon = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(28f), dp(28f))
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(8f) }
        }
        val title = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFF1F1D1A.toInt())
            maxLines = 1
            maxWidth = dp(120f)
            ellipsize = TextUtils.TruncateAt.END
        }
        val hint = TextView(this).apply {
            textSize = 11f
            setTextColor(0xFF8A847E.toInt())
            maxLines = 1
        }
        texts.addView(title)
        texts.addView(hint)
        chip.addView(icon)
        chip.addView(texts)
        chipView = chip
        chipIcon = icon
        chipTitle = title
        chipHint = hint
        root.addView(chip)

        // 右缘胶囊把手：半透明墨色，只露把手不挡正文
        val capsule = TextView(this).apply {
            text = "⋮"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(0xD9FFFFFF.toInt())
            background = GradientDrawable().apply {
                cornerRadii = floatArrayOf(
                    dp(13f).toFloat(), dp(13f).toFloat(),
                    0f, 0f, 0f, 0f,
                    dp(13f).toFloat(), dp(13f).toFloat()
                )
                setColor(0xB32B2723.toInt())
            }
            layoutParams = FrameLayout.LayoutParams(
                dp(26f), dp(64f), Gravity.END or Gravity.CENTER_VERTICAL
            )
        }
        root.addView(capsule)

        attachTouch(root)
        return root
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachTouch(root: FrameLayout) {
        var downX = 0f
        var downY = 0f
        var startWindowY = 0
        var draggingVertical = false
        var expanded = false
        var crossedSwitch = false

        root.setOnTouchListener { view, event ->
            val p = params ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startWindowY = p.y
                    draggingVertical = false
                    expanded = false
                    crossedSwitch = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dxDp = pxToDp(event.rawX - downX)
                    val dyDp = pxToDp(event.rawY - downY)
                    if (!draggingVertical && !expanded &&
                        kotlin.math.abs(dyDp) >= RECENTS_FLOAT_DRAG_MIN_DP &&
                        kotlin.math.abs(dyDp) > kotlin.math.abs(dxDp)
                    ) {
                        draggingVertical = true
                    }
                    if (draggingVertical) {
                        val maxY = resources.displayMetrics.heightPixels - dp(HEIGHT_DP)
                        p.y = (startWindowY + (event.rawY - downY).toInt())
                            .coerceIn(0, maxY.coerceAtLeast(0))
                        updateLayout()
                    } else if (dxDp < -RECENTS_FLOAT_DRAG_MIN_DP) {
                        if (!expanded) {
                            expanded = true
                            expandChip()
                        }
                        val crossed = dxDp <= -RECENTS_FLOAT_SWITCH_DP
                        if (crossed && !crossedSwitch) {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                        crossedSwitch = crossed
                        chipHint?.text = when {
                            PanelAccessibilityService.trackerFor(packageName)
                                .previous == null -> "还没有上一个应用"
                            crossed -> "松手切过去"
                            else -> "再滑一点，松手切过去"
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dxDp = pxToDp(event.rawX - downX)
                    val dyDp = pxToDp(event.rawY - downY)
                    collapseChip()
                    if (event.actionMasked == MotionEvent.ACTION_UP) {
                        // 左滑展开后滑回原地松手是取消，不能落成点按唤起
                        val gesture = classifyRecentsFloatGesture(dxDp, dyDp)
                            .let {
                                if (expanded && it == RecentsFloatGesture.TAP) {
                                    RecentsFloatGesture.NONE
                                } else it
                            }
                        when (gesture) {
                            RecentsFloatGesture.TAP -> {
                                view.performHapticFeedback(
                                    HapticFeedbackConstants.CLOCK_TICK
                                )
                                if (!PanelAccessibilityService.openRecents()) {
                                    Toast.makeText(
                                        this, "无障碍还没开，去设置里打开我",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            RecentsFloatGesture.SWITCH_PREVIOUS -> switchToPrevious()
                            RecentsFloatGesture.DRAG_VERTICAL ->
                                UiPrefs.setRecentsFloatY(this, p.y)
                            RecentsFloatGesture.NONE -> Unit
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun expandChip() {
        val prev = PanelAccessibilityService.trackerFor(packageName).previous
        if (prev != null) {
            try {
                val info = packageManager.getApplicationInfo(prev, 0)
                chipTitle?.text = packageManager.getApplicationLabel(info)
                chipIcon?.setImageDrawable(packageManager.getApplicationIcon(info))
                chipIcon?.visibility = View.VISIBLE
            } catch (_: Exception) {
                chipTitle?.text = prev
                chipIcon?.visibility = View.GONE
            }
        } else {
            chipTitle?.text = "上一个应用"
            chipIcon?.visibility = View.GONE
        }
        chipHint?.text = "再滑一点，松手切过去"
        chipView?.visibility = View.VISIBLE
        params?.width = dp(EXPANDED_WIDTH_DP)
        updateLayout()
    }

    private fun collapseChip() {
        chipView?.visibility = View.GONE
        params?.width = dp(COLLAPSED_WIDTH_DP)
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

    private fun switchToPrevious() {
        val prev = PanelAccessibilityService.trackerFor(packageName).previous
        if (prev == null) {
            Toast.makeText(this, "还没有上一个应用", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = packageManager.getLaunchIntentForPackage(prev)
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

    private fun removeFloat() {
        rootView?.let { v ->
            try {
                windowManager?.removeView(v)
            } catch (_: Exception) {
            }
            rootView = null
        }
    }

    private companion object {
        const val COLLAPSED_WIDTH_DP = 36f
        const val EXPANDED_WIDTH_DP = 220f
        const val HEIGHT_DP = 76f
    }
}
