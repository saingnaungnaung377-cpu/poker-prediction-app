
package com.msm.prediction

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class OcrTestActivity : Activity() {

    private lateinit var resultText: TextView
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.rgb(18, 24, 38))
        }

        val title = TextView(this).apply {
            text = "MSM SCREEN OCR TEST"
            textSize = 24f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        statusText = TextView(this).apply {
            text = "Ready to test"
            textSize = 16f
            setTextColor(Color.YELLOW)
            setPadding(0, 20, 0, 20)
        }

        val testButton = Button(this).apply {
            text = "READ CAPTURED SCREEN"

            setOnClickListener {
                val bitmap = ScreenCaptureService.latestBitmap

                if (bitmap == null) {
                    statusText.text =
                        "No screen image found. Start screen capture first."
                    statusText.setTextColor(Color.RED)

                    resultText.text = ""
                } else {
                    statusText.text = "Reading screen..."
                    statusText.setTextColor(Color.YELLOW)

                    TextRecognitionHelper.recognizeText(
                        bitmap,
                        onSuccess = { recognizedText ->
                            runOnUiThread {
                                statusText.text = "OCR completed!"
                                statusText.setTextColor(Color.GREEN)

                                resultText.text =
                                    if (recognizedText.isBlank()) {
                                        "No text detected."
                                    } else {
                                        recognizedText
                                    }
                            }
                        },
                        onFailure = { exception ->
                            runOnUiThread {
                                statusText.text =
                                    "OCR failed: ${exception.message}"
                                statusText.setTextColor(Color.RED)
                            }
                        }
                    )
                }
            }
        }

        resultText = TextView(this).apply {
            text = "OCR result will appear here."
            textSize = 18f
            setTextColor(Color.WHITE)
            setPadding(0, 24, 0, 24)
        }

        layout.addView(title)
        layout.addView(statusText)
        layout.addView(testButton)
        layout.addView(resultText)

        setContentView(ScrollView(this).apply {
            addView(layout)
        })
    }
}
