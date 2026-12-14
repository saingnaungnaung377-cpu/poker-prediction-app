package com.msm.prediction

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView

object FloatingDashboard {

    private var windowManager: WindowManager? = null
    private var predictionView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var currentPrediction: String = "Q❤"

    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }
    }

    fun requestPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun show(context: Context, prediction: String = currentPrediction) {
        currentPrediction = prediction.trim().ifEmpty { "Q❤" }

        if (predictionView != null) {
            updatePrediction(currentPrediction)
            return
        }

        val wm = context.applicationContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 220
        }

        val tv = TextView(context.applicationContext).apply {
            text = currentPrediction
            textSize = 26f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#D9141824"))
            setPadding(40, 20, 40, 20)
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f

        tv.setOnTouchListener { v: View, event: MotionEvent ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - touchX).toInt()
                    params.y = initialY + (event.rawY - touchY).toInt()
                    wm.updateViewLayout(v, params)
                    true
                }
                else -> false
            }
        }

        predictionView = tv
        layoutParams = params
        wm.addView(tv, params)
    }

    fun updatePrediction(singleCardPrediction: String) {
        currentPrediction = singleCardPrediction.trim().ifEmpty { "Q❤" }
        val tv = predictionView ?: return
        tv.text = currentPrediction
        if (currentPrediction.contains("❤") || currentPrediction.contains("♦")) {
            tv.setTextColor(Color.parseColor("#FF5252"))
        } else {
            tv.setTextColor(Color.WHITE)
        }
    }

    fun hide() {
        val wm = windowManager
        val tv = predictionView
        if (wm != null && tv != null) {
            try {
                wm.removeView(tv)
            } catch (_: Exception) {
            }
        }
        predictionView = null
        layoutParams = null
    }
}
