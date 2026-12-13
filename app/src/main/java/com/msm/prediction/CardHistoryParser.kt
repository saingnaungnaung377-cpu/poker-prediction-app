
package com.msm.prediction

data class CardHistoryResult(
    val ranks: List<String>,
    val percentages: List<String>
)

object CardHistoryParser {

    fun parse(ocrText: String): CardHistoryResult {

        val ranks = mutableListOf<String>()
        val percentages = mutableListOf<String>()

        val lines = ocrText.lines()

        for (line in lines) {

            val cleanLine = line.trim()

            // Skip game ID and unrelated text
            if (cleanLine.contains("ID:", ignoreCase = true)) {
                continue
            }

            // Extract K, Q, J from card history text
            if (!cleanLine.contains("%")) {

                val matches = Regex("[KQJ]")
                    .findAll(cleanLine.uppercase())

                for (match in matches) {
                    ranks.add(match.value)
                }
            }

            // Extract percentages
            val percentageMatches = Regex("\\d+(?:\\.\\d+)?%")
                .findAll(cleanLine)

            for (match in percentageMatches) {
                percentages.add(match.value)
            }
        }

        return CardHistoryResult(
            ranks = ranks,
            percentages = percentages
        )
    }
}
