
package com.msm.prediction

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var database: PredictionDatabase
    private lateinit var layout: LinearLayout
    private lateinit var status: TextView

    private var waitingForOverlayPermission = false

    companion object {
        private const val CSV_REQUEST_CODE = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        database = PredictionDatabase(this)

        layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.rgb(18, 24, 38))
        }

        val title = TextView(this).apply {
            text = "MSM PREDICTION"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val roundInput = createInput("Prediction Round ID")
        val rankInput = createInput("Predicted Rank")
        val suitInput = createInput("Predicted Suit")

        val saveButton = Button(this).apply {
            text = "SAVE PREDICTION"
            setOnClickListener {
                val round = roundInput.text.toString().trim()
                val rank = rankInput.text.toString().trim()
                val suit = suitInput.text.toString().trim()

                if (round.isEmpty() || rank.isEmpty() || suit.isEmpty()) {
                    showStatus("Please fill in all prediction fields", Color.YELLOW)
                } else {
                    val result = database.savePrediction(round, rank, suit)

                    when {
                        result == -2L ->
                            showStatus("This Round ID already exists!", Color.YELLOW)

                        result != -1L -> {
                            showStatus("Prediction saved!", Color.GREEN)
                            roundInput.text.clear()
                            rankInput.text.clear()
                            suitInput.text.clear()
                        }

                        else -> showStatus("Save failed!", Color.RED)
                    }
                }
            }
        }

        val actualHeading = TextView(this).apply {
            text = "ENTER ACTUAL RESULT"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val actualRoundInput = createInput("Actual Round ID")
        val actualRankInput = createInput("Actual Rank")
        val actualSuitInput = createInput("Actual Suit")

        val actualButton = Button(this).apply {
            text = "SAVE ACTUAL RESULT"
            setOnClickListener {
                val round = actualRoundInput.text.toString().trim()
                val rank = actualRankInput.text.toString().trim()
                val suit = actualSuitInput.text.toString().trim()

                if (round.isEmpty() || rank.isEmpty() || suit.isEmpty()) {
                    showStatus("Please fill in all actual fields", Color.YELLOW)
                } else {
                    val result = database.saveActualResult(round, rank, suit)

                    if (result > 0) {
                        showStatus("Actual result saved!", Color.GREEN)
                        actualRoundInput.text.clear()
                        actualRankInput.text.clear()
                        actualSuitInput.text.clear()
                    } else {
                        showStatus("Round ID not found!", Color.RED)
                    }
                }
            }
        }

        val historyButton = Button(this).apply {
            text = "VIEW HISTORY & ACCURACY"
            setOnClickListener { showHistory() }
        }

        val exportButton = Button(this).apply {
            text = "EXPORT CSV BACKUP"
            setOnClickListener { exportCsv() }
        }

        val captureButton = Button(this).apply {
            text = "START SCREEN CAPTURE"
            setOnClickListener {
                ScreenCapturePermission.request(this@MainActivity)
            }
        }

        val ocrButton = Button(this).apply {
            text = "OPEN OCR TEST"
            setOnClickListener {
                startActivity(
                    Intent(this@MainActivity, OcrTestActivity::class.java)
                )
            }
        }

        val floatingButton = Button(this).apply {
            text = "SHOW FLOATING DASHBOARD"
            setOnClickListener {
                if (FloatingDashboard.hasPermission(this@MainActivity)) {
                    FloatingDashboard.show(this@MainActivity)
                    showStatus("Floating Dashboard opened", Color.GREEN)
                } else {
                    waitingForOverlayPermission = true
                    FloatingDashboard.requestPermission(this@MainActivity)
                }
            }
        }

        status = TextView(this).apply {
            text = "Database: Ready"
            textSize = 16f
            setTextColor(Color.GREEN)
            gravity = Gravity.CENTER
        }

        layout.addView(title)
        layout.addView(roundInput)
        layout.addView(rankInput)
        layout.addView(suitInput)
        layout.addView(saveButton)

        layout.addView(actualHeading)
        layout.addView(actualRoundInput)
        layout.addView(actualRankInput)
        layout.addView(actualSuitInput)
        layout.addView(actualButton)

        layout.addView(historyButton)
        layout.addView(exportButton)
        layout.addView(captureButton)
        layout.addView(ocrButton)
        layout.addView(floatingButton)
        layout.addView(status)

        setContentView(ScrollView(this).apply {
            addView(layout)
        })
    }

    override fun onResume() {
        super.onResume()

        if (waitingForOverlayPermission) {
            waitingForOverlayPermission = false

            if (FloatingDashboard.hasPermission(this)) {
                FloatingDashboard.show(this)
                showStatus("Floating Dashboard opened", Color.GREEN)
            } else {
                showStatus("Overlay permission not granted", Color.YELLOW)
            }
        }
    }

    private fun createInput(hintText: String): EditText {
        return EditText(this).apply {
            hint = hintText
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
    }

    private fun showStatus(message: String, color: Int) {
        status.text = message
        status.setTextColor(color)
    }

    private fun formatAccuracy(correct: Int, total: Int): String {
        if (total == 0) return "0.0%"
        return "${correct * 1000 / total / 10.0}%"
    }

    private fun csvEscape(value: String): String {
        return "\"" + value.replace("\"", "\"\"") + "\""
    }

    private fun exportCsv() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/csv"
            putExtra(Intent.EXTRA_TITLE, "MSM_Prediction_Backup.csv")
        }

        startActivityForResult(intent, CSV_REQUEST_CODE)
    }

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (ScreenCapturePermission.isPermissionResult(requestCode, resultCode)) {
            if (data != null) {
                val serviceIntent = Intent(
                    this,
                    ScreenCaptureService::class.java
                ).apply {
                    action = ScreenCaptureService.ACTION_START
                    putExtra(
                        ScreenCaptureService.EXTRA_RESULT_CODE,
                        resultCode
                    )
                    putExtra(
                        ScreenCaptureService.EXTRA_RESULT_DATA,
                        data
                    )
                }

                try {
                    startForegroundService(serviceIntent)
                    showStatus("Screen capture service started!", Color.GREEN)
                } catch (e: Exception) {
                    showStatus("Capture start failed: ${e.message}", Color.RED)
                }
            } else {
                showStatus("Screen capture permission data missing", Color.RED)
            }
            return
        }

        if (requestCode == ScreenCapturePermission.REQUEST_CODE) {
            showStatus("Screen capture permission denied", Color.YELLOW)
            return
        }

        if (requestCode == CSV_REQUEST_CODE && resultCode == RESULT_OK) {
            val uri = data?.data ?: return

            try {
                val history = database.getAllPredictions()
                val dateFormat = SimpleDateFormat(
                    "yyyy-MM-dd HH:mm:ss",
                    Locale.US
                )

                val output = StringBuilder()
                output.append(
                    "Round ID,Predicted Rank,Predicted Suit," +
                    "Actual Rank,Actual Suit,Created At\n"
                )

                for (item in history) {
                    val row = listOf(
                        item.roundId,
                        item.predictedRank,
                        item.predictedSuit,
                        item.actualRank,
                        item.actualSuit,
                        dateFormat.format(Date(item.createdAt))
                    )

                    output.append(row.joinToString(",") { csvEscape(it) })
                    output.append("\n")
                }

                contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(0xEF)
                    stream.write(0xBB)
                    stream.write(0xBF)
                    stream.write(output.toString().toByteArray(Charsets.UTF_8))
                } ?: throw Exception("Cannot open backup file")

                showStatus(
                    "CSV backup exported: ${history.size} records",
                    Color.GREEN
                )
            } catch (e: Exception) {
                showStatus("Backup failed: ${e.message}", Color.RED)
            }
        }
    }

    private fun showHistory() {
        val history = database.getAllPredictions()

        val completed = history.filter {
            it.actualRank.isNotEmpty() && it.actualSuit.isNotEmpty()
        }

        val rankCorrect = completed.count {
            it.predictedRank.equals(it.actualRank, ignoreCase = true)
        }

        val suitCorrect = completed.count {
            it.predictedSuit.equals(it.actualSuit, ignoreCase = true)
        }

        val exactCorrect = completed.count {
            it.predictedRank.equals(it.actualRank, ignoreCase = true) &&
            it.predictedSuit.equals(it.actualSuit, ignoreCase = true)
        }

        val historyLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 16)
            setBackgroundColor(Color.rgb(18, 24, 38))
        }

        historyLayout.addView(TextView(this).apply {
            text = "ACCURACY DASHBOARD"
            textSize = 24f
            setTextColor(Color.WHITE)
        })

        historyLayout.addView(TextView(this).apply {
            text = """
                Total Rounds: ${history.size}
                Completed Rounds: ${completed.size}
                Pending Rounds: ${history.size - completed.size}

                Rank Accuracy: ${formatAccuracy(rankCorrect, completed.size)}
                Suit Accuracy: ${formatAccuracy(suitCorrect, completed.size)}
                Exact Match: ${formatAccuracy(exactCorrect, completed.size)}
            """.trimIndent()
            textSize = 18f
            setTextColor(Color.GREEN)
            setPadding(0, 20, 0, 24)
        })

        historyLayout.addView(TextView(this).apply {
            text = "PREDICTION HISTORY"
            textSize = 22f
            setTextColor(Color.WHITE)
        })

        if (history.isEmpty()) {
            historyLayout.addView(TextView(this).apply {
                text = "No records found"
                setTextColor(Color.YELLOW)
            })
        }

        for (item in history) {
            val resultText = if (
                item.actualRank.isEmpty() || item.actualSuit.isEmpty()
            ) {
                "Actual: Pending\nStatus: Waiting for result"
            } else {
                val rankMatch = item.predictedRank.equals(
                    item.actualRank, ignoreCase = true
                )
                val suitMatch = item.predictedSuit.equals(
                    item.actualSuit, ignoreCase = true
                )

                """
                Actual: ${item.actualRank} / ${item.actualSuit}
                Rank: ${if (rankMatch) "CORRECT" else "WRONG"}
                Suit: ${if (suitMatch) "CORRECT" else "WRONG"}
                Exact Match: ${if (rankMatch && suitMatch) "CORRECT" else "WRONG"}
                """.trimIndent()
            }

            historyLayout.addView(TextView(this).apply {
                text = """
                    Round: ${item.roundId}
                    Predicted: ${item.predictedRank} / ${item.predictedSuit}
                    $resultText
                    -------------------------
                """.trimIndent()
                textSize = 16f
                setTextColor(Color.WHITE)
                setPadding(0, 12, 0, 12)
            })
        }

        historyLayout.addView(Button(this).apply {
            text = "BACK"
            setOnClickListener { recreate() }
        })

        setContentView(ScrollView(this).apply {
            addView(historyLayout)
        })
    }

    override fun onDestroy() {
        database.close()
        super.onDestroy()
    }
}
