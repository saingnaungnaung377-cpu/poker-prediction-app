
package com.msm.prediction

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

object FloatingDashboard {

    private var floatingView: View? = null
    private var windowManager: WindowManager? = null
    private var resultText: TextView? = null
    private var statusText: TextView? = null

    fun hasPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT < 23 ||
                Settings.canDrawOverlays(context)
    }

    fun requestPermission(activity: Activity) {
        if (hasPermission(activity)) {
            show(activity)
            return
        }

        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${activity.packageName}")
        )

        activity.startActivity(intent)
    }

    fun show(context: Context) {

        if (!hasPermission(context)) return
        if (floatingView != null) return

        val appContext = context.applicationContext

        windowManager = appContext.getSystemService(
            Context.WINDOW_SERVICE
        ) as WindowManager

        val panel = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 14, 14, 14)
            setBackgroundColor(Color.rgb(25, 35, 55))
        }

        val title = TextView(appContext).apply {
            text = "MSM PREDICTION"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }

        statusText = TextView(appContext).apply {
            text = "Floating Dashboard Ready"
            textSize = 12f
            setTextColor(Color.GREEN)
            setPadding(0, 10, 0, 10)
        }

        resultText = TextView(appContext).apply {
            text = "OCR result will appear here"
            textSize = 13f
            setTextColor(Color.WHITE)
            maxLines = 8
        }

        val readButton = Button(appContext).apply {
            text = "READ SCREEN"

            setOnClickListener {
                readCapturedScreen()
            }
        }

        val closeButton = Button(appContext).apply {
            text = "CLOSE DASHBOARD"

            setOnClickListener {
                hide()
            }
        }

        panel.addView(title)
        panel.addView(statusText)
        panel.addView(readButton)
        panel.addView(resultText)
        panel.addView(closeButton)

        val params = WindowManager.LayoutParams(
            dp(appContext, 280),
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= 26) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(appContext, 12)
            y = dp(appContext, 100)
        }

        panel.setOnTouchListener(object : View.OnTouchListener {

            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f

            override fun onTouch(
                view: View,
                event: MotionEvent
            ): Boolean {

                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        return false
                    }

                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX +
                                (initialTouchX - event.rawX).toInt()

                        params.y = initialY +
                                (event.rawY - initialTouchY).toInt()

                        windowManager?.updateViewLayout(panel, params)
                        return false
                    }
                }

                return false
            }
        })

        try {
            windowManager?.addView(panel, params)
            floatingView = panel
        } catch (e: Exception) {
            floatingView = null
            statusText?.text = "Dashboard display failed"
        }
    }

    private fun readCapturedScreen() {

        val original = ScreenCaptureService.latestBitmap

        if (original == null) {
            statusText?.text = "No captured screen found"
            statusText?.setTextColor(Color.RED)
            return
        }

        val bitmap = original.copy(
            android.graphics.Bitmap.Config.ARGB_8888,
            false
        )

        statusText?.text = "Reading screen..."
        statusText?.setTextColor(Color.YELLOW)

        TextRecognitionHelper.recognizeText(
            bitmap,
            onSuccess = { text ->

                Handler(Looper.getMainLooper()).post {
                    statusText?.text = "OCR completed"
                    statusText?.setTextColor(Color.GREEN)

                    resultText?.text = if (text.isBlank()) {
                        "No text detected"
                    } else {
                        text
                    }
                }

                bitmap.recycle()
            },
            onFailure = { error ->

                Handler(Looper.getMainLooper()).post {
                    statusText?.text =
                        "OCR failed: ${error.message}"
                    statusText?.setTextColor(Color.RED)
                }

                bitmap.recycle()
            }
        )
    }

    fun hide() {
        try {
            floatingView?.let {
                windowManager?.removeView(it)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        floatingView = null
        resultText = null
        statusText = null
        windowManager = null
    }

    private fun dp(context: Context, value: Int): Int {
        return (value * context.resources.displayMetrics.density).toInt()
    }
}
