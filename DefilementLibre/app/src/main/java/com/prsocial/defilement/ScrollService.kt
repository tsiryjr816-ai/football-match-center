package com.prsocial.defilement

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class ScrollService : AccessibilityService() {
    companion object {
        var instance: ScrollService? = null
        private const val DELAY = 4
    }

    private val handler = Handler(Looper.getMainLooper())
    private var panel: LinearLayout? = null
    private lateinit var label: TextView
    private var target = ""
    private var remaining = DELAY
    private var videos = 0
    private var paused = false

    private val tick = object : Runnable {
        override fun run() {
            val inTarget = rootInActiveWindow?.packageName?.toString() == target
            if (!paused && inTarget) {
                remaining--
                if (remaining <= 0) {
                    swipe()
                    remaining = DELAY
                }
            }
            val state = when {
                paused -> "En pause"
                !inTarget -> "En attente"
                else -> "${remaining} s"
            }
            label.text = "$state  |  Vidéos : $videos"
            handler.postDelayed(this, 1000)
        }
    }

    override fun onServiceConnected() { instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() { stop() }
    override fun onDestroy() {
        stop()
        instance = null
        super.onDestroy()
    }

    fun start(packageName: String) {
        stop()
        target = packageName
        remaining = DELAY
        videos = 0
        paused = false
        showPanel()
        handler.postDelayed(tick, 1000)
    }

    private fun stop() {
        handler.removeCallbacks(tick)
        panel?.let { getSystemService(WindowManager::class.java).removeView(it) }
        panel = null
    }

    private fun swipe() {
        val m = resources.displayMetrics
        val path = Path().apply {
            moveTo(m.widthPixels * 0.5f, m.heightPixels * 0.75f)
            lineTo(m.widthPixels * 0.5f, m.heightPixels * 0.25f)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 300))
            .build()
        dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(g: GestureDescription?) { videos++ }
        }, null)
    }

    private fun showPanel() {
        val wm = getSystemService(WindowManager::class.java)
        val view = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 16, 24, 16)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E60A1530"))
                cornerRadius = 32f
            }
        }
        label = TextView(this).apply {
            setTextColor(Color.WHITE)
            text = "$DELAY s"
            setPadding(8, 8, 8, 8)
        }
        val pause = Button(this).apply { text = "PAUSE" }
        pause.setOnClickListener {
            paused = !paused
            remaining = DELAY
            pause.text = if (paused) "PLAY" else "PAUSE"
        }
        val stopButton = Button(this).apply {
            text = "STOP"
            setOnClickListener { stop() }
        }
        view.addView(label)
        view.addView(pause)
        view.addView(stopButton)

        val params = WindowManager.LayoutParams(
            -2, -2,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 200
        }
        var dx = 0f
        var dy = 0f
        label.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_DOWN) {
                dx = e.rawX - params.x
                dy = e.rawY - params.y
            } else if (e.action == MotionEvent.ACTION_MOVE) {
                params.x = (e.rawX - dx).toInt()
                params.y = (e.rawY - dy).toInt()
                wm.updateViewLayout(view, params)
            }
            true
        }
        wm.addView(view, params)
        panel = view
    }
}
