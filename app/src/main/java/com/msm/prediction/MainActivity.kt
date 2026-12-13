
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

        val roundInput = createInput("Round ID")
        val rankInput = createInput("Predicted Rank")
        val suitInput = createInput("Predicted Suit")

        val saveButton = Button(this).apply {
            text = "SAVE PREDICTION"
            setOnClickListener {
                val round = roundInput.text.toString().trim()
                val rank = rankInput.text.toString().trim()
                val suit = suitInput.text.toString().trim()

                if (round.isEmpty() || rank.isEmpty() || suit.isEmpty()) {
                    status.text = "Please fill in all fields"
                    status.setTextColor(Color.YELLOW)
                } else {
                    val result = database.savePrediction(
                        round, rank, suit
                    )

                    if (result != -1L) {
                        status.text = "Saved successfully!"
                        status.setTextColor(Color.GREEN)
                        roundInput.text.clear()
                        rankInput.text.clear()
                        suitInput.text.clear()
                    } else {
                        status.text = "Save failed!"
                        status.setTextColor(Color.RED)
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
        layout.addView(historyButton)
        layout.addView(status)

        setContentView(layout)
    }

    private fun createInput(hintText: String): EditText {
        return EditText(this).apply {
            hint = hintText
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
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
            val record = TextView(this).apply {
                text = """
                    Round: ${item.roundId}
                    Predicted: ${item.predictedRank} / ${item.predictedSuit}
                    Actual: ${if (item.actualRank.isEmpty()) "Pending" else item.actualRank + " / " + item.actualSuit}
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
                recreate()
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
