package com.muzrc.screencopy.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.muzrc.screencopy.R
import com.muzrc.screencopy.data.AppLanguage
import com.muzrc.screencopy.data.AppPreferences
import com.muzrc.screencopy.data.AppStrings
import com.muzrc.screencopy.data.ErrorLogger
import com.muzrc.screencopy.data.RecordingStatus
import com.muzrc.screencopy.data.RecordingUiState
import com.muzrc.screencopy.data.StringsProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingControlService : Service() {

    companion object {
        private const val TAG = "FloatingControlService"
        const val ACTION_SHOW = "com.muzrc.screencopy.action.FLOATING_SHOW"
        const val ACTION_HIDE = "com.muzrc.screencopy.action.FLOATING_HIDE"

        private const val CHANNEL_FLOATING = "screencopy_floating_channel"
        private const val NOTIF_FLOATING_ID = 1003
        private const val DOUBLE_TAP_WINDOW_MS = 420L

        fun startOverlay(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingControlService::class.java).apply {
                action = ACTION_SHOW
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopOverlay(context: Context) {
            val intent = Intent(context, FloatingControlService::class.java).apply {
                action = ACTION_HIDE
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var preferences: AppPreferences
    private lateinit var windowManager: WindowManager
    private lateinit var notificationManager: NotificationManager
    private lateinit var layoutParams: WindowManager.LayoutParams

    private var rootContainer: LinearLayout? = null
    private var primaryDotView: TextView? = null
    private var timerLabelView: TextView? = null
    private var expandedBar: LinearLayout? = null
    private var btnStartOrStop: TextView? = null
    private var btnPauseOrClose: TextView? = null

    private var isExpanded = false
    private var latestState = RecordingUiState()
    private var currentLanguage: AppLanguage = AppLanguage.BM
    private var hideWhileRecording: Boolean = false
    private var invisibleDoubleTapStop: Boolean = true

    private var isInInvisibleZoneMode = false
    private var lastInvisibleTapElapsed = 0L

    private fun strings(): AppStrings = StringsProvider.of(currentLanguage)

    override fun onCreate() {
        super.onCreate()
        ErrorLogger.init(applicationContext)
        preferences = AppPreferences(applicationContext)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(strings())
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_HIDE -> {
                removeOverlayView()
                RecordingStateHolder.setFloatingActive(false)
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }

            else -> {
                if (!Settings.canDrawOverlays(this)) {
                    RecordingStateHolder.setFloatingActive(false)
                    stopSelf()
                    return START_NOT_STICKY
                }
                promoteForeground()
                if (rootContainer == null) {
                    createOverlayView()
                    observeRecordingState()
                    observePreferencesChanges()
                }
                RecordingStateHolder.setFloatingActive(true)
            }
        }
        return START_STICKY
    }

    private fun promoteForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_FLOATING_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_FLOATING_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val s = strings()
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val openPending = if (launchIntent != null) {
            PendingIntent.getActivity(
                this,
                20,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else null

        val hideIntent = Intent(this, FloatingControlService::class.java).apply {
            action = ACTION_HIDE
        }
        val hidePending = PendingIntent.getService(
            this,
            21,
            hideIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_FLOATING)
            .setSmallIcon(R.drawable.ic_notif_record)
            .setContentTitle(s.floatingNotifTitle)
            .setContentText(s.floatingNotifText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .apply { if (openPending != null) setContentIntent(openPending) }
            .addAction(0, s.floatingNotifHideAction, hidePending)
            .build()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createOverlayView() {
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenWidth - dp(72)
            y = (screenHeight * 0.38f).toInt()
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = pillDrawable(Color.parseColor("#D9161D2A"), Color.parseColor("#5594A3B8"))
            elevation = dp(8).toFloat()
        }

        val dot = TextView(this).apply {
            text = "●"
            setTextColor(Color.parseColor("#EF4444"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minWidth = dp(28)
            minHeight = dp(28)
        }

        val timer = TextView(this).apply {
            text = "REC"
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(dp(4), 0, dp(4), 0)
        }

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(6), 0, 0, 0)
        }

        val actionPrimary = TextView(this).apply {
            text = strings().floatingStart
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = pillDrawable(Color.parseColor("#DC2626"), Color.TRANSPARENT)
            setOnClickListener { onPrimaryActionClick() }
        }

        val actionSecondary = TextView(this).apply {
            text = strings().floatingClose
            setTextColor(Color.parseColor("#E2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = pillDrawable(Color.parseColor("#334155"), Color.TRANSPARENT)
            setOnClickListener { onSecondaryActionClick() }
        }

        val secParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            marginStart = dp(6)
        }

        controls.addView(actionPrimary)
        controls.addView(actionSecondary, secParams)

        container.addView(dot)
        container.addView(timer)
        container.addView(controls)

        attachDragAndTapListener(container)

        rootContainer = container
        primaryDotView = dot
        timerLabelView = timer
        expandedBar = controls
        btnStartOrStop = actionPrimary
        btnPauseOrClose = actionSecondary

        windowManager.addView(container, layoutParams)
        renderState(RecordingStateHolder.state.value)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragAndTapListener(view: View) {
        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var moved = false
        val slop = dp(8)

        view.setOnTouchListener { _, event ->
            if (isInInvisibleZoneMode) {
                if (event.action == MotionEvent.ACTION_UP) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastInvisibleTapElapsed <= DOUBLE_TAP_WINDOW_MS) {
                        lastInvisibleTapElapsed = 0L
                        ErrorLogger.logInfo(TAG, "Invisible double-tap detected -> stopping recording.", applicationContext)
                        Toast.makeText(applicationContext, strings().toastDoubleTapStopped, Toast.LENGTH_SHORT).show()
                        ScreenRecordService.sendStop(applicationContext)
                    } else {
                        lastInvisibleTapElapsed = now
                    }
                }
                return@setOnTouchListener true
            }

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = layoutParams.x
                    initialY = layoutParams.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    moved = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).toInt()
                    val dy = (event.rawY - touchStartY).toInt()
                    if (abs(dx) > slop || abs(dy) > slop) {
                        moved = true
                    }
                    if (moved) {
                        layoutParams.x = initialX + dx
                        layoutParams.y = (initialY + dy).coerceIn(
                            dp(24),
                            resources.displayMetrics.heightPixels - dp(80)
                        )
                        runCatching { windowManager.updateViewLayout(view, layoutParams) }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        toggleExpanded()
                    } else {
                        snapToHorizontalEdge(view)
                    }
                    true
                }

                else -> false
            }
        }
    }

    private fun snapToHorizontalEdge(view: View) {
        val screenW = resources.displayMetrics.widthPixels
        val viewW = view.width.coerceAtLeast(dp(64))
        val center = layoutParams.x + (viewW / 2)
        layoutParams.x = if (center < screenW / 2) {
            dp(8)
        } else {
            (screenW - viewW - dp(8)).coerceAtLeast(dp(8))
        }
        runCatching { windowManager.updateViewLayout(view, layoutParams) }
    }

    private fun toggleExpanded() {
        if (latestState.status == RecordingStatus.STOPPING) return
        isExpanded = !isExpanded
        renderState(latestState)
    }

    private fun onPrimaryActionClick() {
        when (latestState.status) {
            RecordingStatus.IDLE -> {
                isExpanded = false
                renderState(latestState)
                ProjectionRequestActivity.launchFromOverlay(applicationContext)
            }

            RecordingStatus.COUNTDOWN,
            RecordingStatus.RECORDING,
            RecordingStatus.PAUSED -> {
                isExpanded = false
                renderState(latestState)
                ScreenRecordService.sendStop(applicationContext)
            }

            RecordingStatus.STOPPING -> Unit
        }
    }

    private fun onSecondaryActionClick() {
        when (latestState.status) {
            RecordingStatus.IDLE -> {
                serviceScope.launch {
                    preferences.setFloatingButtonEnabled(false)
                }
                removeOverlayView()
                RecordingStateHolder.setFloatingActive(false)
                stopForegroundAndSelf()
            }

            RecordingStatus.RECORDING,
            RecordingStatus.PAUSED -> {
                ScreenRecordService.sendPauseResume(applicationContext)
            }

            RecordingStatus.COUNTDOWN -> {
                isExpanded = false
                renderState(latestState)
            }

            RecordingStatus.STOPPING -> Unit
        }
    }

    private fun observeRecordingState() {
        serviceScope.launch {
            RecordingStateHolder.state.collect { state ->
                latestState = state
                if (state.status == RecordingStatus.COUNTDOWN || state.status == RecordingStatus.IDLE) {
                    isExpanded = false
                }
                renderState(state)
            }
        }
    }

    private fun observePreferencesChanges() {
        serviceScope.launch {
            preferences.settingsFlow.collect { settings ->
                val langChanged = currentLanguage != settings.language
                currentLanguage = settings.language
                hideWhileRecording = settings.hideFloatingWhileRecording
                invisibleDoubleTapStop = settings.invisibleDoubleTapStop

                if (langChanged) {
                    ensureChannel(strings())
                    notificationManager.notify(NOTIF_FLOATING_ID, buildNotification())
                }
                renderState(latestState)
            }
        }
    }

    private fun updateWindowTouchable(touchable: Boolean, forceSizePx: Int? = null) {
        val container = rootContainer ?: return
        val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        val desiredFlags = if (touchable) {
            baseFlags
        } else {
            baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        val desiredW = forceSizePx ?: WindowManager.LayoutParams.WRAP_CONTENT
        val desiredH = forceSizePx ?: WindowManager.LayoutParams.WRAP_CONTENT

        if (layoutParams.flags != desiredFlags ||
            layoutParams.width != desiredW ||
            layoutParams.height != desiredH
        ) {
            layoutParams.flags = desiredFlags
            layoutParams.width = desiredW
            layoutParams.height = desiredH
            runCatching { windowManager.updateViewLayout(container, layoutParams) }
        }
    }

    private fun renderState(state: RecordingUiState) {
        val container = rootContainer ?: return
        val dot = primaryDotView ?: return
        val timer = timerLabelView ?: return
        val controls = expandedBar ?: return
        val primary = btnStartOrStop ?: return
        val secondary = btnPauseOrClose ?: return
        val s = strings()

        val isActivelyRecording = state.status == RecordingStatus.RECORDING ||
            state.status == RecordingStatus.PAUSED

        // Mod Auto-Sembunyi semasa rakaman berjalan (video 100% bersih)
        if (isActivelyRecording && hideWhileRecording) {
            isExpanded = false
            controls.visibility = View.GONE
            if (invisibleDoubleTapStop) {
                // Zon Double-Tap Halimunan (0% kelihatan di skrin & video, tetapi terima ketik 2x di tepi)
                isInInvisibleZoneMode = true
                container.visibility = View.VISIBLE
                container.alpha = 1f
                container.background = null
                container.elevation = 0f
                dot.text = ""
                dot.setTextColor(Color.TRANSPARENT)
                timer.text = ""
                timer.setTextColor(Color.TRANSPARENT)
                updateWindowTouchable(touchable = true, forceSizePx = dp(56))
            } else {
                // Hilang sepenuhnya & 100% tembus sentuhan
                isInInvisibleZoneMode = false
                lastInvisibleTapElapsed = 0L
                container.visibility = View.GONE
                updateWindowTouchable(touchable = false)
            }
            return
        }

        // Pulihkan paparan butang biasa
        isInInvisibleZoneMode = false
        lastInvisibleTapElapsed = 0L
        container.visibility = View.VISIBLE
        container.background = pillDrawable(Color.parseColor("#D9161D2A"), Color.parseColor("#5594A3B8"))
        container.elevation = dp(8).toFloat()
        timer.setTextColor(Color.parseColor("#F1F5F9"))
        updateWindowTouchable(touchable = true)

        when (state.status) {
            RecordingStatus.IDLE -> {
                container.alpha = if (isExpanded) 0.98f else 0.80f
                dot.text = "●"
                dot.setTextColor(Color.parseColor("#EF4444"))
                timer.text = "REC"
                primary.text = s.floatingStart
                primary.background = pillDrawable(Color.parseColor("#DC2626"), Color.TRANSPARENT)
                secondary.text = s.floatingClose
                secondary.visibility = View.VISIBLE
                controls.visibility = if (isExpanded) View.VISIBLE else View.GONE
            }

            RecordingStatus.COUNTDOWN -> {
                container.alpha = 0.96f
                dot.text = "⏱"
                dot.setTextColor(Color.parseColor("#F59E0B"))
                timer.text = "${state.countdownRemaining}s"
                controls.visibility = View.GONE
            }

            RecordingStatus.RECORDING -> {
                container.alpha = if (isExpanded) 0.96f else 0.68f
                dot.text = "●"
                dot.setTextColor(Color.parseColor("#EF4444"))
                timer.text = formatShortTime(state.elapsedMs)
                primary.text = s.floatingStop
                primary.background = pillDrawable(Color.parseColor("#DC2626"), Color.TRANSPARENT)
                secondary.text = s.floatingPause
                secondary.visibility = View.VISIBLE
                controls.visibility = if (isExpanded) View.VISIBLE else View.GONE
            }

            RecordingStatus.PAUSED -> {
                container.alpha = if (isExpanded) 0.96f else 0.78f
                dot.text = "❚❚"
                dot.setTextColor(Color.parseColor("#F59E0B"))
                timer.text = formatShortTime(state.elapsedMs)
                primary.text = s.floatingStop
                primary.background = pillDrawable(Color.parseColor("#DC2626"), Color.TRANSPARENT)
                secondary.text = s.floatingResume
                secondary.visibility = View.VISIBLE
                controls.visibility = if (isExpanded) View.VISIBLE else View.GONE
            }

            RecordingStatus.STOPPING -> {
                container.alpha = 0.85f
                dot.text = "…"
                dot.setTextColor(Color.parseColor("#38BDF8"))
                timer.text = s.floatingSaving
                controls.visibility = View.GONE
            }
        }
    }

    private fun removeOverlayView() {
        rootContainer?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        rootContainer = null
        primaryDotView = null
        timerLabelView = null
        expandedBar = null
        btnStartOrStop = null
        btnPauseOrClose = null
    }

    private fun stopForegroundAndSelf() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun ensureChannel(s: AppStrings) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_FLOATING,
                s.floatingChannelName,
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = s.floatingChannelDesc
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun pillDrawable(fillColor: Int, strokeColor: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(24).toFloat()
            setColor(fillColor)
            if (strokeColor != Color.TRANSPARENT) {
                setStroke(dp(1), strokeColor)
            }
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun formatShortTime(ms: Long): String {
        val sec = (ms / 1000L).coerceAtLeast(0L)
        val m = sec / 60L
        val s = sec % 60L
        return String.format("%02d:%02d", m, s)
    }

    override fun onDestroy() {
        removeOverlayView()
        RecordingStateHolder.setFloatingActive(false)
        serviceScope.cancel()
        super.onDestroy()
    }
}
