package com.msm.prediction

data class HistoryPredictionResult(
    val ready: Boolean,
    val predictedRank: String,
    val sampleCount: Int,
    val predictedCard: String
)

object PredictionEngine {

    private val pokerRanks = listOf("K", "Q", "J")
    private val suits = listOf("❤", "♦", "♠", "♣")

    fun predictHistory(
        history: List<String>,
        isBettingOpen: Boolean = true
    ): HistoryPredictionResult {
        val cleanedRanks = history
            .map { it.trim().uppercase() }
            .flatMap { item ->
                pokerRanks.filter { rank -> item.contains(rank) }
            }

        return buildResult(
            ranks = cleanedRanks,
            percentages = emptyList(),
            isBettingOpen = isBettingOpen
        )
    }

    fun predictHistory(
        historyResult: CardHistoryResult
    ): HistoryPredictionResult {
        return buildResult(
            ranks = historyResult.ranks,
            percentages = historyResult.percentages,
            isBettingOpen = historyResult.isBettingOpen
        )
    }

    fun predictNextCard(
        historyResult: CardHistoryResult
    ): String {
        val result = predictHistory(historyResult)
        return result.predictedCard
    }

    private fun buildResult(
        ranks: List<String>,
        percentages: List<String>,
        isBettingOpen: Boolean
    ): HistoryPredictionResult {
        val filteredRanks = ranks
            .map { it.uppercase() }
            .filter { it in pokerRanks }

        val sampleCount = filteredRanks.size
        val isReady = sampleCount >= 1

        if (!isBettingOpen) {
            return HistoryPredictionResult(
                ready = isReady,
                predictedRank = filteredRanks.lastOrNull() ?: "Q",
                sampleCount = sampleCount,
                predictedCard = "--"
            )
        }

        if (filteredRanks.isEmpty()) {
            return HistoryPredictionResult(
                ready = false,
                predictedRank = "Q",
                sampleCount = 0,
                predictedCard = "Q❤"
            )
        }

        val counts = pokerRanks.associateWith { 0 }.toMutableMap()
        for (r in filteredRanks) {
            counts[r] = (counts[r] ?: 0) + 1
        }

        val lastRank = filteredRanks.lastOrNull()
        val chosenRank = pokerRanks.minByOrNull { rank ->
            val count = counts[rank] ?: 0
            val recencyPenalty = if (rank == lastRank) 1.5 else 0.0
            count + recencyPenalty
        } ?: "Q"

        val firstPct = percentages.firstOrNull()
            ?.removeSuffix("%")
            ?.toDoubleOrNull()

        val suitSeed = if (firstPct != null) {
            (firstPct * 10).toInt() + sampleCount
        } else {
            sampleCount + (counts[chosenRank] ?: 0)
        }

        val safeIndex = ((suitSeed % suits.size) + suits.size) % suits.size
        val chosenSuit = suits[safeIndex]

        return HistoryPredictionResult(
            ready = isReady,
            predictedRank = chosenRank,
            sampleCount = sampleCount,
            predictedCard = "$chosenRank$chosenSuit"
        )
    }
}
