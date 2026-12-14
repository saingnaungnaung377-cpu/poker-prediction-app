package com.msm.prediction

data class CardHistoryResult(
    val ranks: List<String>,
    val percentages: List<String>,
    val cardCount: Int,
    val isBettingOpen: Boolean = true,
    val countdownSeconds: Int? = null
)

object CardHistoryParser {

    private val rankPattern =
        Regex("(?<![A-Z0-9])(?:J|Q|K)(?![A-Z0-9])")

    private val percentagePattern =
        Regex("\\b\\d{1,3}(?:\\.\\d+)?%")

    private val placeBetCountdownPattern =
        Regex("""PLACE\s+BET\s+NOW\s*(\d{1,2})""")

    private val validRanks = setOf("J", "Q", "K")

    private val closedKeywords = listOf(
        "BET LOCKED",
        "LOCKED",
        "NO MORE BETS",
        "BETTING CLOSED",
        "CLOSED"
    )

    fun parse(ocrText: String): CardHistoryResult {
        val ranks = mutableListOf<String>()
        val percentages = mutableListOf<String>()
        val upperAll = ocrText.uppercase()

        val countdownMatch = placeBetCountdownPattern.find(upperAll)
        val countdownSec = countdownMatch?.groupValues?.getOrNull(1)?.toIntOrNull()

        val isOpen = when {
            closedKeywords.any { upperAll.contains(it) } -> false
            countdownSec != null -> countdownSec > 0
            upperAll.contains("PLACE BET NOW") -> true
            else -> true
        }

        for (line in ocrText.lines()) {
            val cleanLine = line.trim().uppercase()
            if (cleanLine.isEmpty()) continue
            if (cleanLine.contains("ID:")) continue
            if (cleanLine.contains("MIN BET") || cleanLine.contains("MAX")) continue

            percentagePattern.findAll(cleanLine).forEach { match ->
                val pctStr = match.value
                val numVal = pctStr.removeSuffix("%").toDoubleOrNull()
                if (numVal != null && numVal in 0.0..100.0) {
                    percentages.add(pctStr)
                }
            }

            // "PLACE BET NOW 15" ထဲက "N" ကို rank အဖြစ် မမှားစေရန် ဖယ်ရှားခြင်း
            val withoutCountdown = cleanLine.replace(placeBetCountdownPattern, " ")
            val rankText = withoutCountdown
                .replace(percentagePattern, " ")
                .replace(Regex("[^A-Z]"), " ")

            rankPattern.findAll(rankText).forEach { match ->
                val rank = match.value
                if (rank in validRanks) {
                    ranks.add(rank)
                }
            }
        }

        return CardHistoryResult(
            ranks = ranks,
            percentages = percentages,
            cardCount = ranks.size,
            isBettingOpen = isOpen,
            countdownSeconds = countdownSec
        )
    }
}
