package com.example.capture

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.DualScreenApp
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Real draggable overlay floating widget showing live recording status,
 * active microphone detection, one-tap mic mute/unmute toggle with visual
 * green/red indication, recording visibility modes, and live controls.
 */
class FloatingWidgetService : Service() {

    companion object {
        const val ACTION_SHOW = "com.example.dualscreen.WIDGET_SHOW"
        const val ACTION_HIDE = "com.example.dualscreen.WIDGET_HIDE"
        const val EXTRA_AUTO_START_CAPTURE = "extra_auto_start_capture"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var params: WindowManager.LayoutParams
    private var rootContainer: LinearLayout? = null
    private var bubbleView: LinearLayout? = null
    private var isExpanded = false

    // Live view references
    private var statusDot: View? = null
    private var bubbleText: TextView? = null
    private var bubbleMicButton: ImageView? = null
    private var expandedPanel: LinearLayout? = null
    private var headerStatusView: TextView? = null
    private var headerMicView: TextView? = null
    private var recButton: TextView? = null
    private var pauseButton: TextView? = null
    private var micButtonContainer: LinearLayout? = null
    private var micButtonIcon: ImageView? = null
    private var micButtonLabel: TextView? = null
    private var visibilityModeChip: TextView? = null
    private var visibilityHintView: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_HIDE -> {
                removeWidget()
                stopSelf()
            }
            else -> {
                if (!Settings.canDrawOverlays(this)) {
                    CaptureStateHolder.update {
                        it.copy(
                            isFloatingWidgetVisible = false,
                            lastErrorMessage = "Allow 'Display over other apps' to show the floating widget."
                        )
                    }
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (rootContainer == null) {
                    buildAndAttachWidget()
                    observeLiveState()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun pillBg(fillHex: String, strokeHex: String, radiusDp: Int = 18, strokeDp: Int = 1): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(Color.parseColor(fillHex))
            setStroke(dp(strokeDp), Color.parseColor(strokeHex))
        }
    }

    private fun circleBg(colorHex: String, strokeHex: String? = null, strokeDp: Int = 1): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(colorHex))
            if (strokeHex != null) {
                setStroke(dp(strokeDp), Color.parseColor(strokeHex))
            }
        }
    }

    private fun toggleMicMute() {
        val st = CaptureStateHolder.state.value
        if (st.status != CaptureStatus.IDLE) {
            startService(Intent(this, DualScreenCaptureService::class.java).apply {
                action = DualScreenCaptureService.ACTION_TOGGLE_MIC_MUTE
            })
        } else {
            CaptureStateHolder.update { it.copy(isMicMutedQuick = !it.isMicMutedQuick) }
        }
    }

    private fun cycleVisibilityMode() {
        val entries = WidgetRecordingVisibility.entries
        val current = CaptureStateHolder.state.value.widgetVisibilityMode
        val next = entries[(entries.indexOf(current) + 1) % entries.size]
        CaptureStateHolder.update { it.copy(widgetVisibilityMode = next) }
        val prefs = (application as DualScreenApp).container.preferencesRepository
        scope.launch {
            prefs.update { it.copy(widgetVisibilityMode = next.name) }
        }
    }

    private fun buildAndAttachWidget() {
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(180)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
        }

        // 1. Collapsed Floating Pill (Draggable status area + direct one-tap Mic Mute/Unmute button)
        val bubble = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillBg("#E80C0E14", "#22D3EE", radiusDp = 24, strokeDp = 2)
            setPadding(dp(10), dp(6), dp(6), dp(6))
            elevation = dp(8).toFloat()
        }
        bubbleView = bubble

        val handleArea = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(4), dp(8), dp(4))
        }

        val dot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply { rightMargin = dp(7) }
            background = circleBg("#10B981")
        }
        statusDot = dot

        val bText = TextView(this).apply {
            text = "DS"
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
        }
        bubbleText = bText

        handleArea.addView(dot)
        handleArea.addView(bText)

        attachDragAndClick(handleArea) {
            isExpanded = !isExpanded
            expandedPanel?.visibility = if (isExpanded) View.VISIBLE else View.GONE
            runCatching { windowManager.updateViewLayout(root, params) }
        }

        val quickMicBtn = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setPadding(dp(7), dp(7), dp(7), dp(7))
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(R.drawable.ic_widget_mic_on)
            background = circleBg("#10B981", "#6EE7B7", strokeDp = 1)
            contentDescription = "Toggle microphone mute for cutscenes"
            setOnClickListener { toggleMicMute() }
        }
        bubbleMicButton = quickMicBtn

        bubble.addView(handleArea)
        bubble.addView(quickMicBtn)

        // 2. Expanded Live Controllers Panel
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pillBg("#F20C0E14", "#283044", radiusDp = 16, strokeDp = 1)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            visibility = View.GONE
            elevation = dp(10).toFloat()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }

        val headerText = TextView(this).apply {
            text = "DualScreen • Ready"
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTypeface(typeface, Typeface.BOLD)
        }
        headerStatusView = headerText

        val micText = TextView(this).apply {
            text = "Mic: Detecting…"
            setTextColor(Color.parseColor("#22D3EE"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setPadding(0, dp(2), 0, dp(8))
        }
        headerMicView = micText

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val recBtn = makeControlButton("REC", "#FF3B5C", "#FFFFFF") {
            val st = CaptureStateHolder.state.value.status
            if (st == CaptureStatus.IDLE) {
                val launch = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra(EXTRA_AUTO_START_CAPTURE, true)
                }
                startActivity(launch)
            } else {
                startService(Intent(this, DualScreenCaptureService::class.java).apply {
                    action = DualScreenCaptureService.ACTION_STOP
                })
            }
        }
        recButton = recBtn

        val pauseBtn = makeControlButton("PAUSE", "#1D2230", "#F59E0B") {
            val st = CaptureStateHolder.state.value.status
            if (st == CaptureStatus.RECORDING || st == CaptureStatus.PAUSED) {
                startService(Intent(this, DualScreenCaptureService::class.java).apply {
                    action = DualScreenCaptureService.ACTION_PAUSE_RESUME
                })
            }
        }
        pauseButton = pauseBtn

        val micContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillBg("#112923", "#10B981", radiusDp = 8, strokeDp = 1)
            setPadding(dp(8), dp(7), dp(9), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = dp(6) }
            setOnClickListener { toggleMicMute() }
        }
        val mIcon = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { rightMargin = dp(4) }
            setImageResource(R.drawable.ic_widget_mic_on)
            setColorFilter(Color.parseColor("#10B981"))
            contentDescription = "Microphone status"
        }
        val mLabel = TextView(this).apply {
            text = "MIC ON"
            setTextColor(Color.parseColor("#10B981"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTypeface(typeface, Typeface.BOLD)
        }
        micContainer.addView(mIcon)
        micContainer.addView(mLabel)
        micButtonContainer = micContainer
        micButtonIcon = mIcon
        micButtonLabel = mLabel

        val openBtn = makeControlButton("OPEN", "#1D2230", "#22D3EE") {
            val launch = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(launch)
        }

        val closeBtn = makeControlButton("×", "#262C3D", "#FF3B5C") {
            removeWidget()
            stopSelf()
        }

        btnRow.addView(recBtn)
        btnRow.addView(pauseBtn)
        btnRow.addView(micContainer)
        btnRow.addView(openBtn)
        btnRow.addView(closeBtn)

        // Recording visibility mode row (tap to cycle Keep Visible / Auto-Hide / Ghost Mode)
        val modeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        val modeLabel = TextView(this).apply {
            text = "While recording:"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setPadding(0, 0, dp(6), 0)
        }
        val modeChip = TextView(this).apply {
            text = "Keep Visible"
            setTextColor(Color.parseColor("#22D3EE"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setTypeface(typeface, Typeface.BOLD)
            background = pillBg("#151B28", "#22D3EE", radiusDp = 8, strokeDp = 1)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            setOnClickListener { cycleVisibilityMode() }
        }
        visibilityModeChip = modeChip
        modeRow.addView(modeLabel)
        modeRow.addView(modeChip)

        val hintView = TextView(this).apply {
            text = "Android 14+: pick 'A single app' when recording to hide this widget from video."
            setTextColor(Color.parseColor("#64748B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            setPadding(0, dp(5), 0, 0)
            maxWidth = dp(245)
        }
        visibilityHintView = hintView

        panel.addView(headerText)
        panel.addView(micText)
        panel.addView(btnRow)
        panel.addView(modeRow)
        panel.addView(hintView)

        root.addView(bubble)
        root.addView(panel)

        rootContainer = root
        expandedPanel = panel

        runCatching {
            windowManager.addView(root, params)
            CaptureStateHolder.update { it.copy(isFloatingWidgetVisible = true) }
        }.onFailure { err ->
            CaptureStateHolder.update {
                it.copy(
                    isFloatingWidgetVisible = false,
                    lastErrorMessage = "Could not open floating widget: ${err.message}"
                )
            }
            stopSelf()
        }
    }

    private fun makeControlButton(
        label: String,
        bgHex: String,
        textHex: String,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.parseColor(textHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = pillBg(bgHex, "#283044", radiusDp = 8, strokeDp = 1)
            setPadding(dp(10), dp(7), dp(10), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = dp(6) }
            setOnClickListener { onClick() }
        }
    }

    private fun attachDragAndClick(view: View, onClick: () -> Unit) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        moved = true
                    }
                    val dm = resources.displayMetrics
                    params.x = (initialX + dx).coerceIn(0, (dm.widthPixels - dp(80)).coerceAtLeast(0))
                    params.y = (initialY + dy).coerceIn(0, (dm.heightPixels - dp(60)).coerceAtLeast(0))
                    rootContainer?.let { runCatching { windowManager.updateViewLayout(it, params) } }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        onClick()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun observeLiveState() {
        scope.launch {
            CaptureStateHolder.state.collect { st ->
                val isRec = st.status == CaptureStatus.RECORDING
                val isPaused = st.status == CaptureStatus.PAUSED
                val isReplay = st.status == CaptureStatus.REPLAY_BUFFER
                val activeCapture = isRec || isPaused || isReplay || st.isRecordingPreparing

                val isMuted = st.isMicMutedQuick

                // Apply recording visibility mode dynamically
                rootContainer?.let { container ->
                    when {
                        activeCapture && st.widgetVisibilityMode == WidgetRecordingVisibility.AUTO_HIDE -> {
                            container.visibility = View.GONE
                            isExpanded = false
                            expandedPanel?.visibility = View.GONE
                        }
                        activeCapture && st.widgetVisibilityMode == WidgetRecordingVisibility.GHOST -> {
                            container.visibility = View.VISIBLE
                            // Keep muted warning clearer so creator remembers to unmute after cutscene
                            container.alpha = if (isMuted) 0.78f else 0.42f
                            isExpanded = false
                            expandedPanel?.visibility = View.GONE
                        }
                        else -> {
                            container.visibility = View.VISIBLE
                            container.alpha = 1f
                        }
                    }
                }

                val dotHex = when {
                    isRec -> "#FF3B5C"
                    isPaused -> "#F59E0B"
                    isReplay -> "#22D3EE"
                    else -> "#10B981"
                }
                statusDot?.background = circleBg(dotHex)

                bubbleText?.text = when {
                    activeCapture -> DualScreenCaptureService.formatTimecode(st.elapsedMs).removePrefix("00:")
                    else -> "DS"
                }

                // Clear visual indication for Mic Mute / Unmute on BOTH collapsed pill and expanded panel
                val borderStrokeHex = when {
                    isMuted -> "#FF3B5C"
                    isRec -> "#FF3B5C"
                    st.signalStatus == SignalStatus.ACTIVE -> "#10B981"
                    else -> "#22D3EE"
                }
                bubbleView?.background = pillBg("#E80C0E14", borderStrokeHex, radiusDp = 24, strokeDp = 2)

                bubbleMicButton?.apply {
                    if (isMuted) {
                        setImageResource(R.drawable.ic_widget_mic_off)
                        background = circleBg("#FF3B5C", "#FDA4AF", strokeDp = 1)
                        contentDescription = "Microphone muted. Tap to unmute"
                    } else {
                        setImageResource(R.drawable.ic_widget_mic_on)
                        val fillHex = if (st.signalStatus == SignalStatus.CLIPPING) "#F59E0B" else "#10B981"
                        val ringHex = if (st.signalStatus == SignalStatus.ACTIVE) "#6EE7B7" else "#34D399"
                        background = circleBg(fillHex, ringHex, strokeDp = 1)
                        contentDescription = "Microphone active. Tap to mute"
                    }
                }

                val stateLabel = when {
                    isRec -> "REC ${DualScreenCaptureService.formatTimecode(st.elapsedMs)}"
                    isPaused -> "Paused ${DualScreenCaptureService.formatTimecode(st.elapsedMs)}"
                    isReplay -> "Replay ${DualScreenCaptureService.formatTimecode(st.elapsedMs)}"
                    else -> "Ready"
                }
                headerStatusView?.text = "DualScreen • $stateLabel"
                val micPrefix = if (st.activeMicIsExternal) "Ext Mic" else "Mic"
                val micMutedSuffix = if (isMuted) " • MUTED" else " • LIVE"
                headerMicView?.text = "$micPrefix: ${st.activeMicName}$micMutedSuffix"
                headerMicView?.setTextColor(Color.parseColor(if (isMuted) "#FF3B5C" else "#22D3EE"))

                recButton?.text = if (activeCapture) "STOP" else "REC"
                pauseButton?.visibility = if (isRec || isPaused) View.VISIBLE else View.GONE
                pauseButton?.text = if (isPaused) "RESUME" else "PAUSE"

                val accentHex = if (isMuted) "#FF3B5C" else "#10B981"
                val tintBgHex = if (isMuted) "#35141F" else "#112923"
                micButtonContainer?.background = pillBg(tintBgHex, accentHex, radiusDp = 8, strokeDp = 1)
                micButtonIcon?.setImageResource(if (isMuted) R.drawable.ic_widget_mic_off else R.drawable.ic_widget_mic_on)
                micButtonIcon?.setColorFilter(Color.parseColor(accentHex))
                micButtonLabel?.text = if (isMuted) "MUTED" else "MIC ON"
                micButtonLabel?.setTextColor(Color.parseColor(accentHex))

                visibilityModeChip?.text = st.widgetVisibilityMode.label
                val modeColor = when (st.widgetVisibilityMode) {
                    WidgetRecordingVisibility.AUTO_HIDE -> "#10B981"
                    WidgetRecordingVisibility.GHOST -> "#F59E0B"
                    WidgetRecordingVisibility.VISIBLE -> "#22D3EE"
                }
                visibilityModeChip?.setTextColor(Color.parseColor(modeColor))
                visibilityModeChip?.background = pillBg("#151B28", modeColor, radiusDp = 8, strokeDp = 1)

                visibilityHintView?.text = when (st.widgetVisibilityMode) {
                    WidgetRecordingVisibility.AUTO_HIDE ->
                        "Hides from video on REC • controls stay in notification shade."
                    WidgetRecordingVisibility.GHOST ->
                        "Dims to subtle pill while recording • tap stop in notifications."
                    WidgetRecordingVisibility.VISIBLE ->
                        "Android 14+: pick 'A single app' in capture prompt to keep widget out of video."
                }
            }
        }
    }

    private fun removeWidget() {
        rootContainer?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        rootContainer = null
        CaptureStateHolder.update { it.copy(isFloatingWidgetVisible = false) }
    }

    override fun onDestroy() {
        removeWidget()
        scope.cancel()
        super.onDestroy()
    }
}
