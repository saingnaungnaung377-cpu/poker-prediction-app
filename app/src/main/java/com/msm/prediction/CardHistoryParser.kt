
package com.msm.prediction

data class CardHistoryResult(
    val ranks: List<String>,
    val percentages: List<String>,
    val cardCount: Int
)

object CardHistoryParser {

    private val rankPattern =
        Regex("(?<![A-Z0-9])(?:10|[2-9]|A|K|Q|J)(?![A-Z0-9])")

    private val percentagePattern =
        Regex("\\d+(?:\\.\\d+)?%")

    private val validRanks = setOf(
        "A", "K", "Q", "J", "10",
        "9", "8", "7", "6", "5",
        "4", "3", "2"
    )

    fun parse(ocrText: String): CardHistoryResult {
        val ranks = mutableListOf<String>()
        val percentages = mutableListOf<String>()

        for (line in ocrText.lines()) {
            val cleanLine = line.trim().uppercase()

            if (cleanLine.isEmpty()) continue
            if (cleanLine.contains("ID:")) continue

            percentagePattern.findAll(cleanLine).forEach {
                percentages.add(it.value)
            }

            if (
                cleanLine.contains("%") ||
                cleanLine.any { it.isDigit() }
            ) {
                continue
            }

            rankPattern.findAll(cleanLine).forEach {
                val rank = it.value
                if (rank in validRanks) {
                    ranks.add(rank)
                }
            }
        }

        return CardHistoryResult(
            ranks = ranks,
            percentages = percentages,
            cardCount = ranks.size
        )
    }
}
