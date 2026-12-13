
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
import java.security.MessageDigest
import java.util.Locale

object FloatingDashboard {

    private var floatingView: View? = null
    private var windowManager: WindowManager? = null
    private var resultText: TextView? = null
    private var statusText: TextView? = null
    private var contentLayout: LinearLayout? = null
    private var collapseButton: Button? = null

    private val handler = Handler(Looper.getMainLooper())

    private var isReading = false
    private var isCollapsed = false
    private var lastObservationKey = ""

    private const val OCR_INTERVAL = 2500L

    private val autoReadTask = object : Runnable {
        override fun run() {
            val view = floatingView ?: return

            if (ScreenCaptureService.latestBitmap != null) {
                readCardHistory(view.context, true)
            }

            handler.postDelayed(this, OCR_INTERVAL)
        }
    }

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
            setPadding(8, 6, 8, 6)
            setBackgroundColor(Color.rgb(25, 35, 55))
        }

        val header = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(appContext).apply {
            text = "MSM PREDICTION"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(4, 5, 4, 5)
        }

        collapseButton = Button(appContext).apply {
            text = "−"
            textSize = 14f
            setPadding(0, 0, 0, 0)
            minWidth = dp(appContext, 38)

            setOnClickListener {
                toggleCollapsed()
            }
        }

        header.addView(
            title,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        header.addView(collapseButton)

        contentLayout = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
        }

        statusText = TextView(appContext).apply {
            text = "Auto OCR starting..."
            textSize = 10f
            setTextColor(Color.GREEN)
            setPadding(4, 4, 4, 4)
        }

        resultText = TextView(appContext).apply {
            text = "Waiting for card history..."
            textSize = 11f
            setTextColor(Color.WHITE)
            maxLines = 12
            setPadding(4, 4, 4, 4)
        }

        val readButton = Button(appContext).apply {
            text = "READ NOW"
            textSize = 11f

            setOnClickListener {
                readCardHistory(appContext, false)
            }
        }

        val closeButton = Button(appContext).apply {
            text = "CLOSE"
            textSize = 11f

            setOnClickListener {
                hide()
            }
        }

        contentLayout?.addView(statusText)
        contentLayout?.addView(readButton)
        contentLayout?.addView(resultText)
        contentLayout?.addView(closeButton)

        panel.addView(header)
        panel.addView(contentLayout)

        val params = WindowManager.LayoutParams(
            dp(appContext, 220),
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
            x = dp(appContext, 8)
            y = dp(appContext, 100)
        }

        header.setOnTouchListener(object : View.OnTouchListener {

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
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX +
                                (initialTouchX - event.rawX).toInt()

                        params.y = initialY +
                                (event.rawY - initialTouchY).toInt()

                        try {
                            windowManager?.updateViewLayout(panel, params)
                        } catch (_: Exception) {
                        }

                        return true
                    }

                    MotionEvent.ACTION_UP -> return true
                }

                return false
            }
        })

        try {
            windowManager?.addView(panel, params)
            floatingView = panel

            handler.removeCallbacks(autoReadTask)
            handler.postDelayed(autoReadTask, 1000L)

        } catch (e: Exception) {
            floatingView = null
        }
    }

    private fun toggleCollapsed() {
        isCollapsed = !isCollapsed

        contentLayout?.visibility =
            if (isCollapsed) View.GONE else View.VISIBLE

        collapseButton?.text =
            if (isCollapsed) "+" else "−"
    }

    private fun readCardHistory(
        context: Context,
        automatic: Boolean
    ) {
        if (isReading) return

        val original = ScreenCaptureService.latestBitmap

        if (original == null || original.isRecycled) {
            if (!automatic) {
                statusText?.text = "No captured screen found"
                statusText?.setTextColor(Color.RED)
            }
            return
        }

        val screenCopy = try {
            original.copy(Bitmap.Config.ARGB_8888, false)
        } catch (_: Exception) {
            null
        }

        if (screenCopy == null) return

        val left = (screenCopy.width * 0.17f).toInt()
        val top = (screenCopy.height * 0.10f).toInt()
        val cropWidth = (screenCopy.width * 0.66f).toInt()
        val cropHeight = (screenCopy.height * 0.12f).toInt()

        if (left + cropWidth > screenCopy.width ||
            top + cropHeight > screenCopy.height ||
            cropWidth <= 0 ||
            cropHeight <= 0
        ) {
            screenCopy.recycle()
            return
        }

        val enhanced = try {
            val cropped = Bitmap.createBitmap(
                screenCopy,
                left,
                top,
                cropWidth,
                cropHeight
            )

            screenCopy.recycle()

            val scaled = Bitmap.createScaledBitmap(
                cropped,
                cropped.width * 3,
                cropped.height * 3,
                true
            )

            cropped.recycle()
            scaled

        } catch (_: Exception) {
            if (!screenCopy.isRecycled) {
                screenCopy.recycle()
            }
            return
        }

        isReading = true

        if (!automatic) {
            statusText?.text = "Reading history..."
            statusText?.setTextColor(Color.YELLOW)
        }

        TextRecognitionHelper.recognizeText(
            enhanced,

            onSuccess = { text ->

                try {
                    val parsed = CardHistoryParser.parse(text)

                    val normalized = text
                        .trim()
                        .replace(Regex("\\s+"), " ")
                        .uppercase(Locale.ROOT)

                    val key = sha256(normalized)

                    var saved = false
                    var duplicate = false
                    var saveError = false

                    if (normalized.isNotBlank() &&
                        normalized != lastObservationKey
                    ) {
                        try {
                            val database = PredictionDatabase(context)

                            val saveResult = try {
                                database.saveObservation(
                                    observationKey = key,
                                    rawText = text,
                                    ranks = parsed.ranks,
                                    percentages = parsed.percentages
                                )
                            } finally {
                                database.close()
                            }

                            when {
                                saveResult > 0 -> {
                                    saved = true
                                    lastObservationKey = normalized
                                }

                                saveResult == -2L -> {
                                    duplicate = true
                                    lastObservationKey = normalized
                                }

                                else -> {
                                    saveError = true
                                }
                            }

                        } catch (_: Exception) {
                            saveError = true
                        }

                    } else if (normalized.isNotBlank()) {
                        duplicate = true
                    }

                    val prediction = try {
                        val database = PredictionDatabase(context)

                        try {
                            PredictionEngine.predict(
                                database.getAllPredictions()
                            )
                        } finally {
                            database.close()
                        }

                    } catch (_: Exception) {
                        null
                    }

                    Handler(Looper.getMainLooper()).post {

                        statusText?.apply {
                            this.text = when {
                                saveError ->
                                    "OCR OK - Save failed"

                                saved ->
                                    "OCR OK - New history saved"

                                duplicate ->
                                    "OCR OK - No new history"

                                else ->
                                    "OCR completed"
                            }

                            setTextColor(
                                if (saveError) Color.RED else Color.GREEN
                            )
                        }

                        resultText?.text = buildString {

                            append("PREDICTION\n")

                            if (prediction == null) {
                                append("Database analysis failed\n")

                            } else if (!prediction.ready) {
                                append(prediction.message)
                                append("\n")

                            } else {
                                append("Rank: ${prediction.predictedRank}\n")
                                append("Suit: ${prediction.predictedSuit}\n")

                                append(
                                    "Rank frequency: ${
                                        "%.1f".format(
                                            Locale.US,
                                            prediction.rankFrequency
                                        )
                                    }%\n"
                                )

                                append(
                                    "Suit frequency: ${
                                        "%.1f".format(
                                            Locale.US,
                                            prediction.suitFrequency
                                        )
                                    }%\n"
                                )

                                append(
                                    "Verified: ${prediction.sampleCount}\n"
                                )
                            }

                            append("\nOCR RANKS\n")

                            append(
                                parsed.ranks.joinToString(" ")
                                    .ifBlank { "None" }
                            )

                            append("\n\nPERCENTAGES\n")

                            append(
                                parsed.percentages.joinToString(" ")
                                    .ifBlank { "None" }
                            )

                            append("\n\nOBSERVATION\n")

                            append(
                                when {
                                    saveError -> "Could not save"
                                    saved -> "New OCR snapshot saved"
                                    duplicate -> "Same snapshot"
                                    else -> "No readable history"
                                }
                            )

                            append(
                                "\n\nHistorical frequency is not a guarantee."
                            )
                        }
                    }

                } catch (e: Exception) {
                    Handler(Looper.getMainLooper()).post {
                        statusText?.text = "Processing failed"
                        statusText?.setTextColor(Color.RED)
                    }

                } finally {
                    if (!enhanced.isRecycled) {
                        enhanced.recycle()
                    }
                    isReading = false
                }
            },

            onFailure = { error ->

                Handler(Looper.getMainLooper()).post {
                    if (!automatic) {
                        statusText?.text =
                            "OCR failed: ${error.message}"
                        statusText?.setTextColor(Color.RED)
                    }
                }

                if (!enhanced.isRecycled) {
                    enhanced.recycle()
                }

                isReading = false
            }
        )
    }

    private fun sha256(value: String): String {
        val bytes = MessageDigest
            .getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))

        return bytes.joinToString("") {
            "%02x".format(it)
        }
    }

    fun hide() {
        handler.removeCallbacks(autoReadTask)
        isReading = false

        try {
            floatingView?.let {
                windowManager?.removeView(it)
            }
        } catch (_: Exception) {
        }

        floatingView = null
        resultText = null
        statusText = null
        contentLayout = null
        collapseButton = null
        windowManager = null
        isCollapsed = false
        lastObservationKey = ""
    }

    private fun dp(
        context: Context,
        value: Int
    ): Int {
        return (
            value * context.resources.displayMetrics.density
        ).toInt()
    }
}
