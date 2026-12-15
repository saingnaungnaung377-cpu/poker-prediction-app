package com.msm.prediction

data class HistoryPredictionResult(
    val ready: Boolean,
    val predictedRank: String,
    val predictedSuit: String,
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
        return predictHistory(historyResult).predictedCard
    }

    private fun buildResult(
        ranks: List<String>,
        percentages: List<String>,
        isBettingOpen: Boolean
    ): HistoryPredictionResult {
        val filteredRanks = ranks
            .map { it.uppercase() }
            .filter { it in pokerRanks }

        val recentRanks = filteredRanks.takeLast(24)
        val sampleCount = recentRanks.size
        val isReady = sampleCount >= 2

        if (!isBettingOpen) {
            val fallbackRank = recentRanks.lastOrNull() ?: "Q"
            return HistoryPredictionResult(
                ready = isReady,
                predictedRank = fallbackRank,
                predictedSuit = "❤",
                sampleCount = sampleCount,
                predictedCard = "--"
            )
        }

        if (recentRanks.isEmpty()) {
            return HistoryPredictionResult(
                ready = false,
                predictedRank = "Q",
                predictedSuit = "❤",
                sampleCount = 0,
                predictedCard = "Q❤"
            )
        }

        val counts = pokerRanks.associateWith { 0 }.toMutableMap()
        val transitionCounts = pokerRanks.associateWith {
            pokerRanks.associateWith { 0 }.toMutableMap()
        }

        for (i in recentRanks.indices) {
            val current = recentRanks[i]
            counts[current] = (counts[current] ?: 0) + 1
            if (i > 0) {
                val prev = recentRanks[i - 1]
                transitionCounts[prev]?.set(
                    current,
                    (transitionCounts[prev]?.get(current) ?: 0) + 1
                )
            }
        }

        val lastRank = recentRanks.last()
        val streakLength = recentRanks.takeLastWhile { it == lastRank }.size
        val nextAfterLast = transitionCounts[lastRank] ?: emptyMap()

        // History analysis:
        // 1) နောက်ဆုံးထွက် rank ပြီးနောက် ဆက်ထွက်လေ့ရှိသော rank (Markov transition)
        // 2) streak ရှည်နေလျှင် streak ဖြတ်နိုင်သော / နည်းနေသော rank
        val chosenRank = pokerRanks.maxByOrNull { candidate ->
            val count = counts[candidate] ?: 0
            val transScore = (nextAfterLast[candidate] ?: 0) * 2.0
            val balanceScore = (sampleCount.toDouble() / pokerRanks.size) - count
            val streakBreakBonus = if (streakLength >= 2 && candidate != lastRank) 1.5 else 0.0
            val sameRankPenalty = if (candidate == lastRank && streakLength >= 2) -2.0 else 0.0

            transScore + balanceScore + streakBreakBonus + sameRankPenalty
        } ?: "Q"

        val pctSum = percentages.mapNotNull {
            it.removeSuffix("%").trim().toDoubleOrNull()
        }.sum().toInt()

        val suitIndex = ((sampleCount + counts.values.sum() + pctSum) % suits.size + suits.size) % suits.size
        val chosenSuit = suits[suitIndex]

        return HistoryPredictionResult(
            ready = isReady,
            predictedRank = chosenRank,
            predictedSuit = chosenSuit,
            sampleCount = sampleCount,
            predictedCard = "$chosenRank$chosenSuit"
        )
    }
}
