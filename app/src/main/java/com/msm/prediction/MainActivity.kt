package com.msm.prediction

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var database: PredictionDatabase
    private lateinit var layout: LinearLayout
    private lateinit var status: TextView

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

                    if (result != -1L) {
                        showStatus("Prediction saved!", Color.GREEN)
                        roundInput.text.clear()
                        rankInput.text.clear()
                        suitInput.text.clear()
                    } else {
                        showStatus("Save failed!", Color.RED)
                    }
                }
            }
        }

        val divider = TextView(this).apply {
            text = "------------------------------"
            textSize = 18f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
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
            text = "VIEW HISTORY"
            setOnClickListener {
                showHistory()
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
        layout.addView(divider)
        layout.addView(actualHeading)
        layout.addView(actualRoundInput)
        layout.addView(actualRankInput)
        layout.addView(actualSuitInput)
        layout.addView(actualButton)
        layout.addView(historyButton)
        layout.addView(status)

        val scrollView = ScrollView(this).apply {
            addView(layout)
        }

        setContentView(scrollView)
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

    private fun showHistory() {
        val history = database.getAllPredictions()

        val historyLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 16)
            setBackgroundColor(Color.rgb(18, 24, 38))
        }

        val heading = TextView(this).apply {
            text = "PREDICTION HISTORY (${history.size})"
            textSize = 22f
            setTextColor(Color.WHITE)
        }

        historyLayout.addView(heading)

        if (history.isEmpty()) {
            val empty = TextView(this).apply {
                text = "No records found"
                setTextColor(Color.YELLOW)
                textSize = 16f
            }
            historyLayout.addView(empty)
        }

        for (item in history) {

            val resultText = if (item.actualRank.isEmpty()) {
                "Actual: Pending\nStatus: Waiting for result"
            } else {
                val rankCorrect =
                    item.predictedRank.equals(item.actualRank, ignoreCase = true)

                val suitCorrect =
                    item.predictedSuit.equals(item.actualSuit, ignoreCase = true)

                val exactCorrect = rankCorrect && suitCorrect

                """
                Actual: ${item.actualRank} / ${item.actualSuit}
                Rank: ${if (rankCorrect) "CORRECT" else "WRONG"}
                Suit: ${if (suitCorrect) "CORRECT" else "WRONG"}
                Exact Match: ${if (exactCorrect) "CORRECT" else "WRONG"}
                """.trimIndent()
            }

            val record = TextView(this).apply {
                text = """
                    Round: ${item.roundId}
                    Predicted: ${item.predictedRank} / ${item.predictedSuit}
                    $resultText
                    -------------------------
                """.trimIndent()

                textSize = 16f
                setTextColor(Color.WHITE)
                setPadding(0, 12, 0, 12)
            }

            historyLayout.addView(record)
        }

        val backButton = Button(this).apply {
            text = "BACK"
            setOnClickListener {
                onCreate(null)
            }
        }

        historyLayout.addView(backButton)

        val scrollView = ScrollView(this).apply {
            addView(historyLayout)
        }

        setContentView(scrollView)
    }

    override fun onDestroy() {
        database.close()
        super.onDestroy()
    }
}

