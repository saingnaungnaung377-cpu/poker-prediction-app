package com.msm.prediction

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock

class ScreenCaptureService : Service() {

    companion object {
        const val ACTION_START = "START_CAPTURE"
        const val ACTION_STOP = "STOP_CAPTURE"

        const val EXTRA_RESULT_CODE = "resultCode"
        const val EXTRA_RESULT_DATA = "resultData"

        const val CHANNEL_ID = "screen_capture_channel"
        const val NOTIFICATION_ID = 1001

        @Volatile
        var latestBitmap: Bitmap? = null

        private const val FRAME_INTERVAL_MS = 1000L
        private const val RECOGNIZE_TIMEOUT_MS = 4000L
        private const val REQUIRED_STABLE_HITS = 2
    }

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var handlerThread: HandlerThread? = null
    private var captureHandler: Handler? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private var database: PredictionDatabase? = null

    @Volatile
    private var isRecognizing = false
    private var recognizeStartTime = 0L

    private val gameHistoryRanks = mutableListOf<String>()
    private var confirmedHistory: List<String> = emptyList()
    private var candidateHistory: List<String> = emptyList()
    private var candidateHits = 0

    private var lockedRoundPrediction: String? = null
    private var isCurrentOpenCycleLocked = false
    private var lastDisplayedValue: String? = null

    private var activeRoundId: String? = null
    private var roundCounter = 1

    private var stopping = false
    private var lastFrameTime = 0L

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (database == null) {
            database = PredictionDatabase(applicationContext)
        }

        when (intent?.action) {

            ACTION_STOP -> {
                stopCapture()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START -> {
                if (projection != null) {
                    return START_NOT_STICKY
                }

                startForegroundWithMediaProjection()

                val resultCode = intent.getIntExtra(
                    EXTRA_RESULT_CODE,
                    0
                )

                val resultData =
                    if (Build.VERSION.SDK_INT >= 33) {
                        intent.getParcelableExtra(
                            EXTRA_RESULT_DATA,
                            Intent::class.java
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(EXTRA_RESULT_DATA)
                    }

                if (resultData != null) {
                    try {
                        startCapture(resultCode, resultData)
                    } catch (e: Exception) {
                        e.printStackTrace()
                        stopCapture()
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                } else {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }

        return START_NOT_STICKY
    }

    private fun startForegroundWithMediaProjection() {
        val notification = createNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun showDashboardForGame(prediction: String) {
        if (prediction == lastDisplayedValue) return
        lastDisplayedValue = prediction

        mainHandler.post {
            if (!stopping && FloatingDashboard.hasPermission(applicationContext)) {
                FloatingDashboard.show(applicationContext, prediction)
            }
        }
    }

    private fun hideDashboardOutsideGame() {
        lastDisplayedValue = null
        mainHandler.post {
            FloatingDashboard.hide()
        }
    }

    private fun startCapture(
        resultCode: Int,
        resultData: Intent
    ) {
        stopping = false

        val manager = getSystemService(
            Context.MEDIA_PROJECTION_SERVICE
        ) as MediaProjectionManager

        val newProjection = manager.getMediaProjection(
            resultCode,
            resultData
        )

        projection = newProjection

        val metrics = resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi

        handlerThread = HandlerThread("ScreenCaptureThread")
        handlerThread?.start()

        captureHandler = Handler(handlerThread!!.looper)

        imageReader = ImageReader.newInstance(
            width,
            height,
            PixelFormat.RGBA_8888,
            2
        )

        newProjection.registerCallback(
            object : MediaProjection.Callback() {
                override fun onStop() {
                    mainHandler.post {
                        stopCapture()
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }
            },
            captureHandler
        )

        imageReader?.setOnImageAvailableListener(
            { reader ->

                val image = try {
                    reader.acquireLatestImage()
                } catch (e: Exception) {
                    null
                } ?: return@setOnImageAvailableListener

                try {
                    val now = SystemClock.elapsedRealtime()

                    if (now - lastFrameTime < FRAME_INTERVAL_MS) {
                        return@setOnImageAvailableListener
                    }

                    lastFrameTime = now

                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding =
                        rowStride - pixelStride * width

                    val paddedWidth =
                        width + rowPadding / pixelStride

                    val fullBitmap = Bitmap.createBitmap(
                        paddedWidth,
                        height,
                        Bitmap.Config.ARGB_8888
                    )

                    buffer.rewind()
                    fullBitmap.copyPixelsFromBuffer(buffer)

                    val newBitmap =
                        if (paddedWidth == width) {
                            fullBitmap
                        } else {
                            val cropped = Bitmap.createBitmap(
                                fullBitmap,
                                0,
                                0,
                                width,
                                height
                            )
                            fullBitmap.recycle()
                            cropped
                        }

                    val oldBitmap = latestBitmap
                    latestBitmap = newBitmap

                    if (oldBitmap != null &&
                        oldBitmap !== newBitmap &&
                        !oldBitmap.isRecycled
                    ) {
                        oldBitmap.recycle()
                    }

                    runOcrPrediction(newBitmap)

                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    image.close()
                }
            },
            captureHandler
        )

        virtualDisplay = newProjection.createVirtualDisplay(
            "MSM Screen Capture",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface,
            null,
            captureHandler
        )
    }

    private fun runOcrPrediction(bitmap: Bitmap) {
        val now = SystemClock.elapsedRealtime()
        if (isRecognizing && (now - recognizeStartTime) < RECOGNIZE_TIMEOUT_MS) {
            return
        }
        if (stopping || bitmap.isRecycled) return

        isRecognizing = true
        recognizeStartTime = now

        TextRecognitionHelper.recognizeText(
            bitmap = bitmap,
            onSuccess = { text ->
                isRecognizing = false
                if (stopping) return@recognizeText

                val parsed = CardHistoryParser.parse(text)

                if (!parsed.isPokerRouletteScreen) {
                    hideDashboardOutsideGame()
                    return@recognizeText
                }

                if (parsed.ranks.isNotEmpty()) {
                    if (parsed.ranks == candidateHistory) {
                        candidateHits++
                    } else {
                        candidateHistory = parsed.ranks.toList()
                        candidateHits = 1
                    }

                    if (candidateHits >= REQUIRED_STABLE_HITS && parsed.ranks != confirmedHistory) {
                        val previousConfirmed = confirmedHistory
                        val actualNewRank = parsed.ranks.lastOrNull()
                        val actualNewSuit = parsed.suits.lastOrNull() ?: "?"

                        confirmedHistory = parsed.ranks.toList()
                        gameHistoryRanks.clear()
                        gameHistoryRanks.addAll(confirmedHistory)

                        if (previousConfirmed.isNotEmpty() && actualNewRank != null) {
                            settlePreviousRoundActual(
                                actualRank = actualNewRank,
                                actualSuit = actualNewSuit
                            )
                        }

                        isCurrentOpenCycleLocked = false
                        lockedRoundPrediction = null
                    }
                }

                if (!parsed.isBettingOpen) {
                    showDashboardForGame("--")
                    return@recognizeText
                }

                if (!isCurrentOpenCycleLocked) {
                    val effectiveRanks = if (gameHistoryRanks.isNotEmpty()) {
                        gameHistoryRanks.toList()
                    } else {
                        parsed.ranks
                    }

                    val resultForEngine = CardHistoryResult(
                        ranks = effectiveRanks,
                        suits = parsed.suits,
                        percentages = parsed.percentages,
                        cardCount = effectiveRanks.size,
                        isBettingOpen = true,
                        countdownSeconds = parsed.countdownSeconds,
                        isPokerRouletteScreen = true,
                        roundKey = parsed.roundKey
                    )

                    val engineOutput = PredictionEngine.predictHistory(resultForEngine)
                    val singleCard = if (engineOutput.predictedCard == "--") {
                        "${engineOutput.predictedRank}${engineOutput.predictedSuit}"
                    } else {
                        engineOutput.predictedCard
                    }

                    lockedRoundPrediction = singleCard
                    isCurrentOpenCycleLocked = true

                    if (effectiveRanks.isNotEmpty()) {
                        saveNewRoundPrediction(
                            rank = engineOutput.predictedRank,
                            suit = engineOutput.predictedSuit,
                            sampleSize = effectiveRanks.size
                        )
                    }
                }

                showDashboardForGame(lockedRoundPrediction ?: "Q❤")
            },
            onFailure = {
                isRecognizing = false
            }
        )
    }

    private fun saveNewRoundPrediction(rank: String, suit: String, sampleSize: Int) {
        if (sampleSize <= 0) return
        val roundId = "PR-${roundCounter++}-$sampleSize"
        activeRoundId = roundId

        try {
            database?.savePrediction(roundId, rank, suit)
        } catch (_: Exception) {
        }
    }

    private fun settlePreviousRoundActual(actualRank: String, actualSuit: String) {
        val roundId = activeRoundId ?: return

        try {
            database?.saveActualResult(roundId, actualRank, actualSuit)
        } catch (_: Exception) {
        }
    }

    private fun createNotification(): Notification {

        val manager = getSystemService(
            NotificationManager::class.java
        )

        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Screen Capture",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }

        val stopIntent = Intent(
            this,
            ScreenCaptureService::class.java
        ).apply {
            action = ACTION_STOP
        }

        val stopPendingIntent = PendingIntent.getService(
            this,
            2001,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        val builder =
            if (Build.VERSION.SDK_INT >= 26) {
                Notification.Builder(this, CHANNEL_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
            }

        return builder
            .setContentTitle("MSM Prediction")
            .setContentText("Screen capture is running")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_media_pause,
                "STOP",
                stopPendingIntent
            )
            .build()
    }

    private fun stopCapture() {

        if (stopping) return
        stopping = true

        hideDashboardOutsideGame()

        virtualDisplay?.release()
        virtualDisplay = null

        imageReader?.setOnImageAvailableListener(null, null)
        imageReader?.close()
        imageReader = null

        val oldProjection = projection
        projection = null

        try {
            oldProjection?.stop()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        handlerThread?.quitSafely()
        handlerThread = null
        captureHandler = null

        val oldBitmap = latestBitmap
        latestBitmap = null

        if (oldBitmap != null && !oldBitmap.isRecycled) {
            oldBitmap.recycle()
        }

        lastFrameTime = 0L
        isRecognizing = false
        recognizeStartTime = 0L
        lockedRoundPrediction = null
        isCurrentOpenCycleLocked = false
        lastDisplayedValue = null
        candidateHistory = emptyList()
        candidateHits = 0
    }

    override fun onDestroy() {
        stopCapture()
        try {
            database?.close()
        } catch (_: Exception) {
        }
        database = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
