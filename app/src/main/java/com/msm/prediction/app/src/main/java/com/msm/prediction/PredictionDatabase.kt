
package com.msm.prediction

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Prediction(
    val id: Long,
    val roundId: String,
    val predictedRank: String,
    val predictedSuit: String,
    val actualRank: String,
    val actualSuit: String,
    val createdAt: Long
)

class PredictionDatabase(context: Context) :
    SQLiteOpenHelper(context, "prediction.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE predictions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                round_id TEXT NOT NULL,
                predicted_rank TEXT,
                predicted_suit TEXT,
                actual_rank TEXT,
                actual_suit TEXT,
                created_at INTEGER NOT NULL
            )
        """)
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        // Keep existing records during upgrades.
    }

    fun savePrediction(
        roundId: String,
        predictedRank: String,
        predictedSuit: String
    ): Long {

        val exists = readableDatabase.rawQuery(
            "SELECT 1 FROM predictions WHERE round_id = ? LIMIT 1",
            arrayOf(roundId)
        ).use {
            it.moveToFirst()
        }

        if (exists) {
            return -2L
        }

        val values = ContentValues().apply {
            put("round_id", roundId)
            put("predicted_rank", predictedRank)
            put("predicted_suit", predictedSuit)
            put("created_at", System.currentTimeMillis())
        }

        return writableDatabase.insert(
            "predictions",
            null,
            values
        )
    }

    fun saveActualResult(
        roundId: String,
        actualRank: String,
        actualSuit: String
    ): Int {

        val values = ContentValues().apply {
            put("actual_rank", actualRank)
            put("actual_suit", actualSuit)
        }

        return writableDatabase.update(
            "predictions",
            values,
            "round_id = ?",
            arrayOf(roundId)
        )
    }

    fun getAllPredictions(): List<Prediction> {

        val results = mutableListOf<Prediction>()

        val cursor = readableDatabase.rawQuery(
            "SELECT * FROM predictions ORDER BY id DESC",
            null
        )

        cursor.use {
            while (it.moveToNext()) {

                results.add(
                    Prediction(
                        id = it.getLong(
                            it.getColumnIndexOrThrow("id")
                        ),
                        roundId = it.getString(
                            it.getColumnIndexOrThrow("round_id")
                        ) ?: "",
                        predictedRank = it.getString(
                            it.getColumnIndexOrThrow("predicted_rank")
                        ) ?: "",
                        predictedSuit = it.getString(
                            it.getColumnIndexOrThrow("predicted_suit")
                        ) ?: "",
                        actualRank = it.getString(
                            it.getColumnIndexOrThrow("actual_rank")
                        ) ?: "",
                        actualSuit = it.getString(
                            it.getColumnIndexOrThrow("actual_suit")
                        ) ?: "",
                        createdAt = it.getLong(
                            it.getColumnIndexOrThrow("created_at")
                        )
                    )
                )
            }
        }

        return results
    }
}
