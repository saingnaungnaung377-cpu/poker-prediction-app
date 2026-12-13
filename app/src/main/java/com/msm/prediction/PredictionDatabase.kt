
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

data class HistoryUpdateResult(
    val newCardsAdded: Int,
    val totalCards: Int,
    val predictedRank: String,
    val sampleCount: Int,
    val correctPredictions: Int,
    val evaluatedPredictions: Int,
    val message: String
)

class PredictionDatabase(context: Context) :
    SQLiteOpenHelper(context, "msm_prediction.db", null, 3) {

    companion object {
        private const val PREDICTION_TABLE = "predictions"
        private const val OBSERVATION_TABLE = "card_observations"
        private const val HISTORY_TABLE = "card_history"
        private const val RANK_PREDICTION_TABLE = "rank_predictions"
    }

    override fun onCreate(db: SQLiteDatabase) {
        createPredictionTable(db)
        createObservationTable(db)
        createHistoryTables(db)
    }

    private fun createPredictionTable(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $PREDICTION_TABLE (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                round_id TEXT NOT NULL UNIQUE,
                predicted_rank TEXT NOT NULL,
                predicted_suit TEXT NOT NULL,
                actual_rank TEXT NOT NULL DEFAULT '',
                actual_suit TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )
        """.trimIndent())
    }

    private fun createObservationTable(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $OBSERVATION_TABLE (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                observation_key TEXT NOT NULL UNIQUE,
                raw_text TEXT NOT NULL,
                ranks TEXT NOT NULL,
                percentages TEXT NOT NULL,
                captured_at INTEGER NOT NULL
            )
        """.trimIndent())
    }

    private fun createHistoryTables(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $HISTORY_TABLE (
                position INTEGER PRIMARY KEY,
                rank TEXT NOT NULL,
                captured_at INTEGER NOT NULL
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $RANK_PREDICTION_TABLE (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                based_on_count INTEGER NOT NULL UNIQUE,
                predicted_rank TEXT NOT NULL,
                actual_rank TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )
        """.trimIndent())
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        if (oldVersion < 2) {
            createObservationTable(db)
        }
        if (oldVersion < 3) {
            createHistoryTables(db)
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
                PREDICTION_TABLE, null, values
            )
        } catch (_: android.database.sqlite.SQLiteConstraintException) {
            -2L
        } catch (_: Exception) {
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
        } catch (_: Exception) {
            -1
        }
    }

    fun getAllPredictions(): List<Prediction> {
        val records = mutableListOf<Prediction>()
        val cursor = readableDatabase.query(
            PREDICTION_TABLE, null, null, null,
            null, null, "id DESC"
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
                OBSERVATION_TABLE, null, values
            )
        } catch (_: android.database.sqlite.SQLiteConstraintException) {
            -2L
        } catch (_: Exception) {
            -1L
        }
    }

    fun getAllObservations(): List<CardObservation> {
        val records = mutableListOf<CardObservation>()
        val cursor = readableDatabase.query(
            OBSERVATION_TABLE, null, null, null,
            null, null, "id DESC"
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

    fun getHistoryRanks(): List<String> {
        val ranks = mutableListOf<String>()
        val cursor = readableDatabase.query(
            HISTORY_TABLE,
            arrayOf("rank"),
            null, null, null, null,
            "position ASC"
        )

        cursor.use {
            while (it.moveToNext()) {
                ranks.add(it.getString(0))
            }
        }
        return ranks
    }

    fun processHistorySnapshot(
        incomingRanks: List<String>
    ): HistoryUpdateResult {

        val incoming = incomingRanks.map {
            it.trim().uppercase()
        }.filter {
            it in listOf(
                "A", "K", "Q", "J", "10",
                "9", "8", "7", "6", "5",
                "4", "3", "2"
            )
        }

        val db = writableDatabase
        db.beginTransaction()

        try {
            val existing = getHistoryRanks()
            var appended = emptyList<String>()
            var message = "History unchanged"

            if (incoming.isNotEmpty()) {
                if (existing.isEmpty()) {
                    appended = incoming
                    message = "Initial history imported"

                } else if (
                    incoming.size > existing.size &&
                    incoming.take(existing.size) == existing
                ) {
                    appended = incoming.drop(existing.size)
                    message = "New cards detected"

                } else {
                    val maxOverlap = minOf(
                        existing.size,
                        incoming.size
                    )

                    var overlap = 0

                    for (size in maxOverlap downTo 2) {
                        if (
                            existing.takeLast(size) ==
                            incoming.take(size)
                        ) {
                            overlap = size
                            break
                        }
                    }

                    if (overlap >= 2) {
                        appended = incoming.drop(overlap)
                        message = "History updated"
                    } else if (incoming == existing) {
                        message = "No new cards"
                    } else {
                        message = "History uncertain - not added"
                    }
                }
            }

            val oldCount = existing.size

            if (appended.isNotEmpty()) {
                db.execSQL(
                    """
                    UPDATE $RANK_PREDICTION_TABLE
                    SET actual_rank = ?
                    WHERE based_on_count = ?
                    AND actual_rank = ''
                    """.trimIndent(),
                    arrayOf(appended.first(), oldCount)
                )

                appended.forEachIndexed { index, rank ->
                    val values = ContentValues().apply {
                        put("position", oldCount + index)
                        put("rank", rank)
                        put("captured_at", System.currentTimeMillis())
                    }
                    db.insertOrThrow(HISTORY_TABLE, null, values)
                }
            }

            val history = getHistoryRanks()
            val prediction = PredictionEngine.predictHistory(history)

            if (prediction.ready) {
                val values = ContentValues().apply {
                    put("based_on_count", history.size)
                    put("predicted_rank", prediction.predictedRank)
                    put("created_at", System.currentTimeMillis())
                }

                db.insertWithOnConflict(
                    RANK_PREDICTION_TABLE,
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_IGNORE
                )
            }

            val correct = db.rawQuery(
                """
                SELECT COUNT(*) FROM $RANK_PREDICTION_TABLE
                WHERE actual_rank = predicted_rank
                AND actual_rank != ''
                """.trimIndent(),
                null
            ).use {
                if (it.moveToFirst()) it.getInt(0) else 0
            }

            val evaluated = db.rawQuery(
                """
                SELECT COUNT(*) FROM $RANK_PREDICTION_TABLE
                WHERE actual_rank != ''
                """.trimIndent(),
                null
            ).use {
                if (it.moveToFirst()) it.getInt(0) else 0
            }

            db.setTransactionSuccessful()

            return HistoryUpdateResult(
                newCardsAdded = appended.size,
                totalCards = history.size,
                predictedRank = if (prediction.ready) prediction.predictedRank else "",
                sampleCount = prediction.sampleCount,
                correctPredictions = correct,
                evaluatedPredictions = evaluated,
                message = message
            )

        } finally {
            db.endTransaction()
        }
    }
}
