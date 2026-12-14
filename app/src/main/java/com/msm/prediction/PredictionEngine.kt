package com.msm.prediction

object PredictionEngine {

    private val defaultRanks = listOf("Q", "J", "K", "A", "10", "9", "8", "7", "6", "5", "4", "3", "2")
    private val suits = listOf("❤", "♦", "♠", "♣")

    /**
     * Game history (ranks / percentages) ကို ခွဲခြမ်းစိတ်ဖြာပြီး
     * dashboard မှာ ပြသရမယ့် single prediction (ဥပမာ "Q❤" သို့မဟုတ် "J♦") တစ်ခုတည်းကို ထုတ်ပေးသည်။
     */
    fun predictNextCard(
        historyResult: CardHistoryResult
    ): String {
        if (!historyResult.isBettingOpen) {
            return "--"
        }

        val ranks = historyResult.ranks.map { it.uppercase() }
        if (ranks.isEmpty()) {
            return "Q❤"
        }

        val rankCounts = defaultRanks.associateWith { 0 }.toMutableMap()
        for (r in ranks) {
            if (r in rankCounts) {
                rankCounts[r] = (rankCounts[r] ?: 0) + 1
            }
        }

        // ထွက်နှုန်းနည်းနေသော rank နှင့် နောက်ဆုံးထွက်ထားသော rank မဟုတ်ဘဲ ဦးစားပေးတွက်ချက်ခြင်း
        val chosenRank = defaultRanks.minByOrNull { rank ->
            val count = rankCounts[rank] ?: 0
            val lastPenalty = if (ranks.lastOrNull() == rank) 1.5 else 0.0
            count + lastPenalty
        } ?: "Q"

        // Percentage data ပါလာရင် suit ရွေးချယ်မှုကို ညှိပေးခြင်း
        val firstPercent = historyResult.percentages.firstOrNull()
            ?.removeSuffix("%")
            ?.toDoubleOrNull()

        val suitIndex = if (firstPercent != null) {
            (firstPercent.toInt() + ranks.size) % suits.size
        } else {
            ranks.size % suits.size
        }

        val chosenSuit = suits[suitIndex]
        return "$chosenRank$chosenSuit"
    }
}
