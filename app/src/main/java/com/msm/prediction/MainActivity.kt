
package com.msm.prediction

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var database: PredictionDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        database = PredictionDatabase(this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.rgb(18, 24, 38))
        }

        val title = TextView(this).apply {
            text = "MSM PREDICTION"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val roundInput = EditText(this).apply {
            hint = "Round ID"
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }

        val rankInput = EditText(this).apply {
            hint = "Predicted Rank (A, K, Q...)"
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }

        val suitInput = EditText(this).apply {
            hint = "Predicted Suit (Heart, Spade...)"
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }

        val status = TextView(this).apply {
            text = "Database: Ready"
            textSize = 16f
            setTextColor(Color.GREEN)
            gravity = Gravity.CENTER
        }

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
                        round,
                        rank,
                        suit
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

        layout.addView(title)
        layout.addView(roundInput)
        layout.addView(rankInput)
        layout.addView(suitInput)
        layout.addView(saveButton)
        layout.addView(status)

        setContentView(layout)
    }

    override fun onDestroy() {
        database.close()
        super.onDestroy()
    }
}
