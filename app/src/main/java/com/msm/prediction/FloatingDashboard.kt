
package com.msm.prediction

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
            text = "Prediction Engine Ready"
            textSize = 12f
            setTextColor(Color.GREEN)
            setPadding(0, 10, 0, 10)
        }

        resultText = TextView(appContext).apply {
            text = "Waiting for card history..."
            textSize = 13f
            setTextColor(Color.WHITE)
            maxLines = 24
        }

        val readButton = Button(appContext).apply {
            text = "READ CARD HISTORY + PREDICT"
            setOnClickListener {
                readCardHistory(appContext)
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

    private fun readCardHistory(context: Context) {
        val original = ScreenCaptureService.latestBitmap

        if (original == null || original.isRecycled) {
            statusText?.text = "No captured screen found"
            statusText?.setTextColor(Color.RED)
            return
        }

        val screenCopy = try {
            original.copy(Bitmap.Config.ARGB_8888, false)
        } catch (e: Exception) {
            null
        }

        if (screenCopy == null) {
            statusText?.text = "Screen copy failed"
            statusText?.setTextColor(Color.RED)
            return
        }

        val left = (screenCopy.width * 0.17f).toInt()
        val top = (screenCopy.height * 0.10f).toInt()
        val cropWidth = (screenCopy.width * 0.66f).toInt()
        val cropHeight = (screenCopy.height * 0.12f).toInt()

        if (left + cropWidth > screenCopy.width ||
            top + cropHeight > screenCopy.height ||
            cropWidth <= 0 || cropHeight <= 0
        ) {
            screenCopy.recycle()
            statusText?.text = "Screen crop failed"
            statusText?.setTextColor(Color.RED)
            return
        }

        val cropped = Bitmap.createBitmap(
            screenCopy,
            left,
            top,
            cropWidth,
            cropHeight
        )

        screenCopy.recycle()

        val enhanced = Bitmap.createScaledBitmap(
            cropped,
            cropped.width * 3,
            cropped.height * 3,
            true
        )

        cropped.recycle()

        statusText?.text = "Reading history and analyzing..."
        statusText?.setTextColor(Color.YELLOW)

        TextRecognitionHelper.recognizeText(
            enhanced,
            onSuccess = { text ->

                val parsed = CardHistoryParser.parse(text)

                val prediction = try {
                    val database = PredictionDatabase(context)
                    try {
                        PredictionEngine.predict(
                            database.getAllPredictions()
                        )
                    } finally {
                        database.close()
                    }
                } catch (e: Exception) {
                    null
                }

                Handler(Looper.getMainLooper()).post {

                    statusText?.text = "OCR and Analysis Completed"
                    statusText?.setTextColor(Color.GREEN)

                    resultText?.text = buildString {

                        append("===== PREDICTION =====\n")

                        if (prediction == null) {
                            append("Database analysis failed\n")
                        } else if (!prediction.ready) {
                            append("Insufficient Data\n")
                            append(prediction.message)
                            append("\n")
                            append("Verified results: ")
                            append(prediction.sampleCount)
                            append("\n")
                        } else {
                            append("Predicted Rank: ")
                            append(prediction.predictedRank)
                            append("\n")

                            append("Predicted Suit: ")
                            append(prediction.predictedSuit)
                            append("\n")

                            append("Historical Rank Frequency: ")
                            append(
                                "%.1f%%".format(
                                    prediction.rankFrequency
                                )
                            )
                            append("\n")

                            append("Historical Suit Frequency: ")
                            append(
                                "%.1f%%".format(
                                    prediction.suitFrequency
                                )
                            )
                            append("\n")

                            append("Verified Records: ")
                            append(prediction.sampleCount)
                            append("\n")
                        }

                        append("\n===== OCR HISTORY =====\n")

                        append("Detected Ranks:\n")
                        append(
                            if (parsed.ranks.isEmpty()) {
                                "None"
                            } else {
                                parsed.ranks.joinToString(" ")
                            }
                        )

                        append("\n\nPercentages:\n")
                        append(
                            if (parsed.percentages.isEmpty()) {
                                "None"
                            } else {
                                parsed.percentages.joinToString(" ")
                            }
                        )

                        append("\n\nRaw OCR:\n")
                        append(text)

                        append(
                            "\n\nNote: Historical frequency is not " +
                                    "a guaranteed future result."
                        )
                    }
                }

                enhanced.recycle()
            },
            onFailure = { error ->

                Handler(Looper.getMainLooper()).post {
                    statusText?.text =
                        "OCR failed: ${error.message}"
                    statusText?.setTextColor(Color.RED)
                }

                enhanced.recycle()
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
        return (
            value * context.resources.displayMetrics.density
        ).toInt()
    }
}
