
package com.msm.prediction

data class CardHistoryResult(
    val ranks: List<String>,
    val percentages: List<String>,
    val cardCount: Int
)

object CardHistoryParser {

    private val rankPattern = Regex("[KQJ]")
    private val percentagePattern = Regex("\\d+(?:\\.\\d+)?%")

    fun parse(ocrText: String): CardHistoryResult {

        val ranks = mutableListOf<String>()
        val percentages = mutableListOf<String>()

        for (line in ocrText.lines()) {

            val cleanLine = line.trim().uppercase()

            if (cleanLine.isEmpty()) continue

            // Ignore game ID
            if (cleanLine.contains("ID:")) continue

            // Extract percentages separately
            val foundPercentages =
                percentagePattern.findAll(cleanLine)

            for (match in foundPercentages) {
                percentages.add(match.value)
            }

            // Extract card ranks from lines without percentages
            if (!cleanLine.contains("%") &&
                !cleanLine.any { it.isDigit() }
            ) {
                val foundRanks = rankPattern.findAll(cleanLine)

                for (match in foundRanks) {
                    ranks.add(match.value)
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
