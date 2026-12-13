
package com.msm.prediction

data class CardHistoryResult(
    val ranks: List<String>,
    val percentages: List<String>,
    val cardCount: Int
)

object CardHistoryParser {

    // Match only standalone card ranks, not letters inside words.
    private val rankPattern =
        Regex("(?<![A-Z0-9])(?:10|[2-9]|A|K|Q|J)(?![A-Z0-9])")

    private val percentagePattern =
        Regex("\\d+(?:\\.\\d+)?%")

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

            if (!cleanLine.contains("%") &&
                !cleanLine.any { it.isDigit() }
            ) {
                rankPattern.findAll(cleanLine).forEach {
                    ranks.add(it.value)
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
