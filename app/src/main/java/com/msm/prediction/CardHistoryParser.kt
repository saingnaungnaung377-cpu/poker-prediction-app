package com.msm.prediction

data class CardHistoryResult(
    val ranks: List<String>,
    val percentages: List<String>,
    val cardCount: Int,
    val isBettingOpen: Boolean = true
)

object CardHistoryParser {

    private val rankPattern =
        Regex("(?<![A-Z0-9])(?:10|[AJQK2-9])(?![A-Z0-9])")

    private val percentagePattern =
        Regex("\\d+(?:\\.\\d+)?%")

    private val validRanks = setOf("A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K")

    private val closedKeywords = listOf(
        "NO MORE BETS",
        "BETTING CLOSED",
        "CLOSED",
        "LOCKED",
        "STOP BETTING",
        "လောင်းကြေးပိတ်",
        "ပိတ်ပြီ"
    )

    private val openKeywords = listOf(
        "PLACE YOUR BETS",
        "BETTING OPEN",
        "OPEN",
        "လောင်းကြေးဖွင့်",
        "လောင်းနိုင်ပြီ"
    )

    fun parse(ocrText: String): CardHistoryResult {
        val ranks = mutableListOf<String>()
        val percentages = mutableListOf<String>()
        val upperAll = ocrText.uppercase()

        val isOpen = when {
            openKeywords.any { upperAll.contains(it) } -> true
            closedKeywords.any { upperAll.contains(it) } -> false
            else -> true
        }

        for (line in ocrText.lines()) {
            val cleanLine = line.trim().uppercase()
            if (cleanLine.isEmpty()) continue
            if (cleanLine.contains("ID:")) continue

            percentagePattern.findAll(cleanLine).forEach {
                percentages.add(it.value)
            }

            val rankText = cleanLine
                .replace(percentagePattern, " ")
                .replace(Regex("[^A-Z0-9]"), " ")

            rankPattern.findAll(rankText).forEach {
                val rank = it.value
                if (rank in validRanks) {
                    ranks.add(rank)
                }
            }
        }

        return CardHistoryResult(
            ranks = ranks,
            percentages = percentages,
            cardCount = ranks.size,
            isBettingOpen = isOpen
        )
    }
}
