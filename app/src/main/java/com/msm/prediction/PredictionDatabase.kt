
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

data class CardObservation(
    val id: Long,
    val observationKey: String,
    val rawText: String,
    val ranks: String,
    val percentages: String,
    val capturedAt: Long
)

class PredictionDatabase(context: Context) :
    SQLiteOpenHelper(context, "msm_prediction.db", null, 2) {

    companion object {
        private const val PREDICTION_TABLE = "predictions"
        private const val OBSERVATION_TABLE = "card_observations"
    }

    override fun onCreate(db: SQLiteDatabase) {
        createPredictionTable(db)
        createObservationTable(db)
    }

    private fun createPredictionTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $PREDICTION_TABLE (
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

    private fun createObservationTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $OBSERVATION_TABLE (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                observation_key TEXT NOT NULL UNIQUE,
                raw_text TEXT NOT NULL,
                ranks TEXT NOT NULL,
                percentages TEXT NOT NULL,
                captured_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        if (oldVersion < 2) {
            createObservationTable(db)
        }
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
            writableDatabase.insertOrThrow(
                PREDICTION_TABLE,
                null,
                values
            )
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
                PREDICTION_TABLE,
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
            PREDICTION_TABLE,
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

    fun saveObservation(
        observationKey: String,
        rawText: String,
        ranks: List<String>,
        percentages: List<String>
    ): Long {
        val values = ContentValues().apply {
            put("observation_key", observationKey)
            put("raw_text", rawText)
            put("ranks", ranks.joinToString(","))
            put("percentages", percentages.joinToString(","))
            put("captured_at", System.currentTimeMillis())
        }

        return try {
            writableDatabase.insertOrThrow(
                OBSERVATION_TABLE,
                null,
                values
            )
        } catch (e: android.database.sqlite.SQLiteConstraintException) {
            -2L
        } catch (e: Exception) {
            -1L
        }
    }

    fun getAllObservations(): List<CardObservation> {
        val records = mutableListOf<CardObservation>()

        val cursor = readableDatabase.query(
            OBSERVATION_TABLE,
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
                    CardObservation(
                        id = it.getLong(it.getColumnIndexOrThrow("id")),
                        observationKey = it.getString(it.getColumnIndexOrThrow("observation_key")),
                        rawText = it.getString(it.getColumnIndexOrThrow("raw_text")),
                        ranks = it.getString(it.getColumnIndexOrThrow("ranks")),
                        percentages = it.getString(it.getColumnIndexOrThrow("percentages")),
                        capturedAt = it.getLong(it.getColumnIndexOrThrow("captured_at"))
                    )
                )
            }
        }

        return records
    }
}
