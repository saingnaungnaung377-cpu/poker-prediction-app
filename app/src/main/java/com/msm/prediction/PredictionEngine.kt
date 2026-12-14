package com.msm.prediction

object PredictionEngine {

    private val pokerRanks = listOf("K", "Q", "J")
    private val suits = listOf("❤", "♦", "♠", "♣")

    fun predictHistory(
        history: List<String>,
        isBettingOpen: Boolean = true
    ): String {
        if (!isBettingOpen) return "--"

        val parsedRanks = history
            .map { it.trim().uppercase() }
            .flatMap { item ->
                pokerRanks.filter { rank -> item.contains(rank) }
            }

        return predictFromRanksAndPercentages(
            ranks = parsedRanks,
            percentages = emptyList(),
            isBettingOpen = true
        )
    }

    fun predictHistory(
        historyResult: CardHistoryResult
    ): String {
        return predictFromRanksAndPercentages(
            ranks = historyResult.ranks,
            percentages = historyResult.percentages,
            isBettingOpen = historyResult.isBettingOpen
        )
    }

    fun predictNextCard(
        historyResult: CardHistoryResult
    ): String {
        return predictFromRanksAndPercentages(
            ranks = historyResult.ranks,
            percentages = historyResult.percentages,
            isBettingOpen = historyResult.isBettingOpen
        )
    }

    private fun predictFromRanksAndPercentages(
        ranks: List<String>,
        percentages: List<String>,
        isBettingOpen: Boolean
    ): String {
        if (!isBettingOpen) {
            return "--"
        }

        val filteredRanks = ranks
            .map { it.uppercase() }
            .filter { it in pokerRanks }

        if (filteredRanks.isEmpty()) {
            return "Q❤"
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
            (firstPct * 10).toInt() + filteredRanks.size
        } else {
            filteredRanks.size + (counts[chosenRank] ?: 0)
        }

        val safeIndex = ((suitSeed % suits.size) + suits.size) % suits.size
        val chosenSuit = suits[safeIndex]
        return "$chosenRank$chosenSuit"
    }
}
