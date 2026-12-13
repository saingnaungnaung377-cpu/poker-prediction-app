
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

    private const val MINIMUM_HISTORY = 5

    private val VALID_RANKS = setOf("J", "Q", "K")

    fun predictHistory(
        ranks: List<String>
    ): PredictionResult {

        val history = ranks.map {
            it.trim().uppercase()
        }.filter {
            it in VALID_RANKS
        }

        if (history.size < MINIMUM_HISTORY) {
            return PredictionResult(
                false,
                "",
                "",
                0.0,
                0.0,
                history.size,
                "History: ${history.size} / $MINIMUM_HISTORY"
            )
        }

        val lastRank = history.last()

        val transitions = history
            .zipWithNext()
            .filter { it.first == lastRank }
            .map { it.second }
            .filter { it in VALID_RANKS }

        val candidates = if (transitions.size >= 2) {
            transitions
        } else {
            history.dropLast(1)
                .filter { it in VALID_RANKS }
        }

        val counts = candidates.groupingBy {
            it
        }.eachCount()

        val best = counts.maxWithOrNull(
            compareBy<Map.Entry<String, Int>> { it.value }
                .thenBy { it.key }
        ) ?: return PredictionResult(
            false,
            "",
            "",
            0.0,
            0.0,
            history.size,
            "Not enough usable history"
        )

        val percentage =
            best.value.toDouble() / candidates.size * 100.0

        return PredictionResult(
            ready = true,
            predictedRank = best.key,
            predictedSuit = "",
            rankFrequency = percentage,
            suitFrequency = 0.0,
            sampleCount = candidates.size,
            message = if (transitions.size >= 2) {
                "Based on previous transitions"
            } else {
                "Fallback: overall history frequency"
            }
        )
    }

    // Keep compatibility with the existing manual prediction screen.
    fun predict(records: List<Prediction>): PredictionResult {

        val valid = records.filter {
            it.actualRank.trim().uppercase() in VALID_RANKS &&
            it.actualSuit.isNotBlank()
        }

        val total = valid.size

        if (total < 30) {
            return PredictionResult(
                false,
                "",
                "",
                0.0,
                0.0,
                total,
                "Insufficient manual records: $total / 30"
            )
        }

        val rankCounts = valid.groupingBy {
            it.actualRank.trim().uppercase()
        }.eachCount()

        val suitCounts = valid.groupingBy {
            it.actualSuit.trim()
        }.eachCount()

        val bestRank = rankCounts.maxWithOrNull(
            compareBy<Map.Entry<String, Int>> { it.value }
                .thenBy { it.key }
        )

        val bestSuit = suitCounts.maxByOrNull {
            it.value
        }

        if (bestRank == null || bestSuit == null) {
            return PredictionResult(
                false,
                "",
                "",
                0.0,
                0.0,
                total,
                "Insufficient Data"
            )
        }

        return PredictionResult(
            true,
            bestRank.key,
            bestSuit.key,
            bestRank.value.toDouble() / total * 100.0,
            bestSuit.value.toDouble() / total * 100.0,
            total,
            "Historical frequency analysis"
        )
    }
}
