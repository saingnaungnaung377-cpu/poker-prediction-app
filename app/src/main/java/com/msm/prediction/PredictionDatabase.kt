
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
    SQLiteOpenHelper(context, "msm_prediction.db", null, 1) {

    companion object {
        private const val TABLE = "predictions"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                round_id TEXT NOT NULL UNIQUE,
                predicted_rank TEXT NOT NULL,
                predicted_suit TEXT NOT NULL,
                actual_rank TEXT NOT NULL DEFAULT '',
                actual_suit TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        // Preserve existing records.
    }

    fun savePrediction(
        roundId: String,
        predictedRank: String,
        predictedSuit: String
    ): Long {
        val values = ContentValues().apply {
            put("round_id", roundId)
            put("predicted_rank", predictedRank)
            put("predicted_suit", predictedSuit)
            put("created_at", System.currentTimeMillis())
        }

        return try {
            writableDatabase.insertOrThrow(TABLE, null, values)
        } catch (e: android.database.sqlite.SQLiteConstraintException) {
            -2L
        } catch (e: Exception) {
            -1L
        }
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

        return try {
            writableDatabase.update(
                TABLE,
                values,
                "round_id = ?",
                arrayOf(roundId)
            )
        } catch (e: Exception) {
            -1
        }
    }

    fun getAllPredictions(): List<Prediction> {
        val records = mutableListOf<Prediction>()

        val cursor = readableDatabase.query(
            TABLE,
            null,
            null,
            null,
            null,
            null,
            "id DESC"
        )

        cursor.use {
            while (it.moveToNext()) {
                records.add(
                    Prediction(
                        id = it.getLong(it.getColumnIndexOrThrow("id")),
                        roundId = it.getString(it.getColumnIndexOrThrow("round_id")),
                        predictedRank = it.getString(it.getColumnIndexOrThrow("predicted_rank")),
                        predictedSuit = it.getString(it.getColumnIndexOrThrow("predicted_suit")),
                        actualRank = it.getString(it.getColumnIndexOrThrow("actual_rank")),
                        actualSuit = it.getString(it.getColumnIndexOrThrow("actual_suit")),
                        createdAt = it.getLong(it.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }

        return records
    }
}
