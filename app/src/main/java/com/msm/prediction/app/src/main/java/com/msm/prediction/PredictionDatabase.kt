package com.msm.prediction

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.content.ContentValues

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
        // Future database upgrades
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
}

