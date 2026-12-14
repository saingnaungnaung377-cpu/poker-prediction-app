package com.msm.prediction

object PredictionEngine {

    private val pokerRanks = listOf("K", "Q", "J")
    private val suits = listOf("❤", "♦", "♠", "♣")

    /**
     * Poker Roulette history (K, Q, J) နှင့် percentage များကို ခွဲခြမ်းစိတ်ဖြာပြီး
     * dashboard မှာ ပြသရမယ့် single prediction (ဥပမာ "Q❤" သို့မဟုတ် "J♦") တစ်ခုတည်းကို ထုတ်ပေးသည်။
     */
    fun predictNextCard(
        historyResult: CardHistoryResult
    ): String {
        if (!historyResult.isBettingOpen) {
            return "--"
        }

        val ranks = historyResult.ranks
            .map { it.uppercase() }
            .filter { it in pokerRanks }

        if (ranks.isEmpty()) {
            return "Q❤"
        }

        val counts = pokerRanks.associateWith { 0 }.toMutableMap()
        for (r in ranks) {
            counts[r] = (counts[r] ?: 0) + 1
        }

        // ထွက်နှုန်းနည်းနေသော rank နှင့် နောက်ဆုံးထွက်ထားသော rank မဟုတ်ဘဲ ဦးစားပေးတွက်ချက်ခြင်း
        val lastRank = ranks.lastOrNull()
        val chosenRank = pokerRanks.minByOrNull { rank ->
            val count = counts[rank] ?: 0
            val recencyPenalty = if (rank == lastRank) 1.5 else 0.0
            count + recencyPenalty
        } ?: "Q"

        // Percentage ရှိပါက decimal/integer value ဖြင့် suit ကို ရွေးချယ်ခြင်း
        val firstPct = historyResult.percentages.firstOrNull()
            ?.removeSuffix("%")
            ?.toDoubleOrNull()

        val suitSeed = if (firstPct != null) {
            (firstPct * 10).toInt() + ranks.size
        } else {
            ranks.size + (counts[chosenRank] ?: 0)
        }

        val chosenSuit = suits[Math.floorMod(suitSeed, suits.size)]
        return "$chosenRank$chosenSuit"
    }
}
