package com.gamedialer.app.telecom

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telecom.Call
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.gamedialer.app.protection.ScamRiskLevel
import kotlin.math.abs

class FloatingCallBannerManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var rootView: View? = null
    private var expandedCard: LinearLayout? = null
    private var minimizedPill: LinearLayout? = null

    private var callerTitleText: TextView? = null
    private var subStatusText: TextView? = null
    private var badgeText: TextView? = null
    private var statusDot: View? = null
    private var callerPhotoView: ImageView? = null
    private var pillTimerText: TextView? = null

    private var muteButton: ImageButton? = null
    private var speakerButton: ImageButton? = null
    private var answerButton: ImageButton? = null
    private var endButton: ImageButton? = null

    private var layoutParams: WindowManager.LayoutParams? = null
    private var isMinimized = false
    private var lastState: CallUiState? = null

    private val timerRunnable = object : Runnable {
        override fun run() {
            val state = lastState
            if (state != null && rootView != null) {
                updateTimeText(state)
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    fun showOrUpdate(state: CallUiState) {
        mainHandler.post {
            lastState = state
            if (!Settings.canDrawOverlays(context)) {
                return@post
            }
            if (rootView == null) {
                createAndAttachOverlay()
            }
            bindState(state)
            mainHandler.removeCallbacks(timerRunnable)
            mainHandler.post(timerRunnable)
        }
    }

    fun dismiss() {
        mainHandler.post {
            mainHandler.removeCallbacks(timerRunnable)
            lastState = null
            isMinimized = false
            rootView?.let { view ->
                try {
                    windowManager.removeViewImmediate(view)
                } catch (_: Exception) {
                }
            }
            rootView = null
            expandedCard = null
            minimizedPill = null
            callerPhotoView = null
        }
    }

    private fun createAndAttachOverlay() {
        val container = FrameLayout(context)

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = createGlassCardDrawable()
            setPadding(dp(14), dp(10), dp(14), dp(12))
            elevation = dpF(14)
        }

        // Top row: status dot + caller info + minimize button
        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val dot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#34D399"))
            }
        }
        statusDot = dot
        topRow.addView(dot, LinearLayout.LayoutParams(dp(9), dp(9)).apply {
            marginEnd = dp(8)
        })

        val photoIv = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = View.GONE
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#26FFFFFF"))
                setStroke(dp(1), Color.parseColor("#80FFFFFF"))
            }
            setPadding(dp(1), dp(1), dp(1), dp(1))
        }
        callerPhotoView = photoIv
        topRow.addView(photoIv, LinearLayout.LayoutParams(dp(36), dp(36)).apply {
            marginEnd = dp(9)
        })

        val textCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val nameRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val callerTv = TextView(context).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        callerTitleText = callerTv
        nameRow.addView(callerTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val badgeTv = TextView(context).apply {
            text = "GAME MODE"
            setTextColor(Color.parseColor("#7DD3FC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2E38BDF8"))
                cornerRadius = dpF(50)
                setStroke(dp(1), Color.parseColor("#557DD3FC"))
            }
            setPadding(dp(8), dp(2), dp(8), dp(2))
        }
        badgeText = badgeTv
        nameRow.addView(badgeTv, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(8) })

        val subTv = TextView(context).apply {
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        subStatusText = subTv

        textCol.addView(nameRow)
        textCol.addView(subTv)
        topRow.addView(textCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val minimizeTv = TextView(context).apply {
            text = "—"
            setTextColor(Color.parseColor("#E2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            background = createCircleButtonDrawable(Color.parseColor("#26FFFFFF"), Color.parseColor("#44FFFFFF"))
            setOnClickListener {
                setMinimized(true)
            }
        }
        topRow.addView(minimizeTv, LinearLayout.LayoutParams(dp(30), dp(30)).apply {
            marginStart = dp(8)
        })

        card.addView(topRow)

        // Controls row: Mute, Speaker, Answer (when ringing), Decline / End
        val controlsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }

        val muteBtn = createActionButton(
            iconRes = com.gamedialer.app.R.drawable.ic_mic_on,
            bgColor = Color.parseColor("#29FFFFFF"),
            strokeColor = Color.parseColor("#4DFFFFFF"),
            contentDesc = "Mute"
        ) {
            CallStateStore.controller?.toggleMute()
        }
        muteButton = muteBtn

        val speakerBtn = createActionButton(
            iconRes = com.gamedialer.app.R.drawable.ic_speaker,
            bgColor = Color.parseColor("#29FFFFFF"),
            strokeColor = Color.parseColor("#4DFFFFFF"),
            contentDesc = "Loudspeaker"
        ) {
            CallStateStore.controller?.toggleSpeaker()
        }
        speakerButton = speakerBtn

        val answerBtn = createActionButton(
            iconRes = com.gamedialer.app.R.drawable.ic_call_answer,
            bgColor = Color.parseColor("#F000D65B"),
            strokeColor = Color.parseColor("#99A7F3D0"),
            contentDesc = "Answer"
        ) {
            CallStateStore.controller?.answerCall()
        }
        answerButton = answerBtn

        val endBtn = createActionButton(
            iconRes = com.gamedialer.app.R.drawable.ic_call_end,
            bgColor = Color.parseColor("#E6EF4444"),
            strokeColor = Color.parseColor("#99FECACA"),
            contentDesc = "Decline or End Call"
        ) {
            CallStateStore.controller?.rejectOrDisconnect()
        }
        endButton = endBtn

        val btnSize = dp(42)
        controlsRow.addView(muteBtn, LinearLayout.LayoutParams(btnSize, btnSize).apply { marginEnd = dp(10) })
        controlsRow.addView(speakerBtn, LinearLayout.LayoutParams(btnSize, btnSize).apply { marginEnd = dp(10) })

        val spacer = View(context)
        controlsRow.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))

        controlsRow.addView(answerBtn, LinearLayout.LayoutParams(dp(48), btnSize).apply { marginEnd = dp(10) })
        controlsRow.addView(endBtn, LinearLayout.LayoutParams(dp(48), btnSize))

        card.addView(controlsRow)
        expandedCard = card

        // Minimized floating pill (if user taps minimize)
        val pill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = createGlassPillDrawable()
            setPadding(dp(12), dp(7), dp(12), dp(7))
            elevation = dpF(12)
            setOnClickListener { setMinimized(false) }
        }
        val pillDot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#34D399"))
            }
        }
        pill.addView(pillDot, LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(8) })
        val pillText = TextView(context).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            text = "Call Active"
        }
        pillTimerText = pillText
        pill.addView(pillText)
        minimizedPill = pill

        val displayWidth = context.resources.displayMetrics.widthPixels
        val maxBannerWidth = minOf(displayWidth - dp(24), dp(420))

        container.addView(card, FrameLayout.LayoutParams(maxBannerWidth, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        })
        container.addView(pill, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        })

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(28)
        }
        layoutParams = params

        attachDragListener(card, params, container)
        attachDragListener(pill, params, container)

        rootView = container
        try {
            windowManager.addView(container, params)
        } catch (_: Throwable) {
            rootView = null
        }
    }

    private fun attachDragListener(target: View, params: WindowManager.LayoutParams, root: View) {
        var startY = 0
        var touchY = 0f
        var dragging = false
        target.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startY = params.y
                    touchY = event.rawY
                    dragging = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dy) > dp(6)) {
                        dragging = true
                        params.y = (startY + dy).coerceIn(dp(8), dp(240))
                        try {
                            windowManager.updateViewLayout(root, params)
                        } catch (_: Exception) {
                        }
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP -> dragging
                else -> false
            }
        }
    }

    private fun setMinimized(minimized: Boolean) {
        isMinimized = minimized
        expandedCard?.visibility = if (minimized) View.GONE else View.VISIBLE
        minimizedPill?.visibility = if (minimized) View.VISIBLE else View.GONE
    }

    private fun bindState(state: CallUiState) {
        val displayTitle = state.callerName?.takeIf { it.isNotBlank() }
            ?: state.number.ifBlank { "Unknown Caller" }
        callerTitleText?.text = displayTitle

        badgeText?.text = when {
            state.isSimulated -> "PREVIEW"
            state.riskLevel == ScamRiskLevel.HIGH_RISK_SCAM || state.riskLevel == ScamRiskLevel.SCAM_WARNING ->
                "SCAM ${state.spamScore}%"
            state.riskLevel == ScamRiskLevel.SUSPECTED_SPAM ->
                "SPAM ${state.spamScore}%"
            else -> "GAME MODE"
        }
        badgeText?.setTextColor(
            when (state.riskLevel) {
                ScamRiskLevel.HIGH_RISK_SCAM, ScamRiskLevel.SCAM_WARNING -> Color.parseColor("#FCA5A5")
                ScamRiskLevel.SUSPECTED_SPAM -> Color.parseColor("#FDE68A")
                else -> Color.parseColor("#93C5FD")
            }
        )
        updateTimeText(state)

        val dotColor = when {
            state.riskLevel == ScamRiskLevel.HIGH_RISK_SCAM || state.riskLevel == ScamRiskLevel.SCAM_WARNING ->
                Color.parseColor("#EF4444")
            state.riskLevel == ScamRiskLevel.SUSPECTED_SPAM ->
                Color.parseColor("#F59E0B")
            state.state == Call.STATE_RINGING -> Color.parseColor("#FBBF24")
            state.state == Call.STATE_ACTIVE -> Color.parseColor("#34D399")
            else -> Color.parseColor("#38BDF8")
        }
        (statusDot?.background as? GradientDrawable)?.setColor(dotColor)

        val photoBmp = state.callerPhoto
        if (photoBmp != null) {
            callerPhotoView?.setImageBitmap(toCircularBitmap(photoBmp))
            callerPhotoView?.visibility = View.VISIBLE
        } else {
            callerPhotoView?.setImageDrawable(null)
            callerPhotoView?.visibility = View.GONE
        }

        val isRinging = state.state == Call.STATE_RINGING
        answerButton?.visibility = if (isRinging) View.VISIBLE else View.GONE

        // Update Mute button appearance
        muteButton?.apply {
            setImageResource(
                if (state.isMuted) com.gamedialer.app.R.drawable.ic_mic_off
                else com.gamedialer.app.R.drawable.ic_mic_on
            )
            background = createCircleButtonDrawable(
                bgColor = if (state.isMuted) Color.parseColor("#E6F59E0B") else Color.parseColor("#29FFFFFF"),
                strokeColor = if (state.isMuted) Color.parseColor("#B3FDE68A") else Color.parseColor("#4DFFFFFF")
            )
        }

        // Update Speaker button appearance
        speakerButton?.apply {
            background = createCircleButtonDrawable(
                bgColor = if (state.isSpeakerOn) Color.parseColor("#E60EA5E9") else Color.parseColor("#29FFFFFF"),
                strokeColor = if (state.isSpeakerOn) Color.parseColor("#B3BAE6FD") else Color.parseColor("#4DFFFFFF")
            )
        }
    }

    private fun updateTimeText(state: CallUiState) {
        val prefix = CallStateStore.statusText(state.state)
        val timerPart = if (state.state == Call.STATE_ACTIVE && state.connectTimeMillis > 0L) {
            val sec = ((System.currentTimeMillis() - state.connectTimeMillis) / 1000L).coerceAtLeast(0L)
            String.format("%02d:%02d", sec / 60L, sec % 60L)
        } else {
            null
        }
        val subtitle = buildString {
            append(prefix)
            if (timerPart != null) {
                append(" • ")
                append(timerPart)
            } else if (!state.scamWarning.isNullOrBlank()) {
                append(" • ")
                append(state.scamWarning)
            } else if (!state.callerCategory.isNullOrBlank() && state.callerCategory != "Saved Contact") {
                append(" • ")
                append(state.callerCategory)
            } else if (state.callerName != null && state.number.isNotBlank()) {
                append(" • ")
                append(state.number)
            }
        }
        subStatusText?.text = subtitle

        val shortName = state.callerName?.takeIf { it.isNotBlank() } ?: state.number
        pillTimerText?.text = if (timerPart != null) "$shortName • $timerPart" else "$shortName • $prefix"
    }

    private fun createActionButton(
        iconRes: Int,
        bgColor: Int,
        strokeColor: Int,
        contentDesc: String,
        onClick: () -> Unit
    ): ImageButton {
        return ImageButton(context).apply {
            setImageResource(iconRes)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setColorFilter(Color.WHITE)
            contentDescription = contentDesc
            background = createCircleButtonDrawable(bgColor, strokeColor)
            setPadding(dp(9), dp(9), dp(9), dp(9))
            setOnClickListener { onClick() }
        }
    }

    private fun createGlassCardDrawable(): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#F21C1C21"),
                Color.parseColor("#F2101013")
            )
        ).apply {
            cornerRadius = dpF(26)
            setStroke(dp(1), Color.parseColor("#4DFFFFFF"))
        }
    }

    private fun createGlassPillDrawable(): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor("#F216161A"))
            cornerRadius = dpF(50)
            setStroke(dp(1), Color.parseColor("#4DFFFFFF"))
        }
    }

    private fun createCircleButtonDrawable(bgColor: Int, strokeColor: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpF(22)
            setColor(bgColor)
            setStroke(dp(1), strokeColor)
        }
    }

    private fun toCircularBitmap(src: Bitmap): Bitmap {
        val size = minOf(src.width, src.height).coerceAtLeast(1)
        val left = (src.width - size) / 2
        val top = (src.height - size) / 2
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = Rect(left, top, left + size, top + size)
        val dst = RectF(0f, 0f, size.toFloat(), size.toFloat())
        canvas.drawOval(dst, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(src, rect, dst, paint)
        return out
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()

    private fun dpF(value: Int): Float =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        )
}
