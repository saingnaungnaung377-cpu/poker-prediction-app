
package com.msm.prediction

data class PredictionResult(
    val ready: Boolean,
    val predictedRank: String,
    val predictedSuit: String,
    val rankFrequency: Double,
    val suitFrequency: Double,
    val sampleCount: Int,
    val message: String
)

object PredictionEngine {

    private const val MINIMUM_RECORDS = 30

    fun predict(records: List<Prediction>): PredictionResult {

        val validRecords = records.filter {
            it.actualRank.isNotBlank() &&
            it.actualSuit.isNotBlank()
        }

        val total = validRecords.size

        if (total < MINIMUM_RECORDS) {
            return PredictionResult(
                ready = false,
                predictedRank = "",
                predictedSuit = "",
                rankFrequency = 0.0,
                suitFrequency = 0.0,
                sampleCount = total,
                message = "Insufficient Data: $total / $MINIMUM_RECORDS"
            )
        }

        val rankCounts = validRecords
            .groupingBy { it.actualRank.trim().uppercase() }
            .eachCount()

        val suitCounts = validRecords
            .groupingBy { it.actualSuit.trim() }
            .eachCount()

        val bestRank = rankCounts.maxByOrNull { it.value }
        val bestSuit = suitCounts.maxByOrNull { it.value }

        if (bestRank == null || bestSuit == null) {
            return PredictionResult(
                false, "", "", 0.0, 0.0,
                total, "Insufficient Data"
            )
        }

        val rankPercent =
            bestRank.value.toDouble() / total * 100.0

        val suitPercent =
            bestSuit.value.toDouble() / total * 100.0

        return PredictionResult(
            ready = true,
            predictedRank = bestRank.key,
            predictedSuit = bestSuit.key,
            rankFrequency = rankPercent,
            suitFrequency = suitPercent,
            sampleCount = total,
            message = "Historical frequency analysis complete"
        )
    }
}
