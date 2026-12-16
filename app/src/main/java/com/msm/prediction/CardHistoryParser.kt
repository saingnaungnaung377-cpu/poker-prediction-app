package com.msm.prediction

data class CardHistoryResult(
    val ranks: List<String>,
    val suits: List<String>,
    val percentages: List<String>,
    val cardCount: Int,
    val isBettingOpen: Boolean = true,
    val countdownSeconds: Int? = null,
    val isPokerRouletteScreen: Boolean = false,
    val roundKey: String = ""
)

object CardHistoryParser {

    private val rankPattern =
        Regex("(?<![A-Z0-9])(?:J|Q|K)(?![A-Z0-9])")

    private val percentagePattern =
        Regex("\\b\\d{1,3}(?:\\.\\d+)?%")

    private val placeBetCountdownPattern =
        Regex("""PLACE\s+BET\s+NOW\s*(\d{1,2})""")

    private val standaloneCountdownPattern =
        Regex("""\b(?:1[0-5]|[1-9])\b""")

    private val idPattern =
        Regex("""ID\s*[:#-]?\s*([A-Z0-9_-]{3,})""")

    private val validRanks = setOf("J", "Q", "K")

    private val closedKeywords = listOf(
        "BET LOCKED",
        "LOCKED",
        "NO MORE BETS",
        "BETTING CLOSED",
        "CLOSED"
    )

    private val nonGameKeywords = listOf(
        "ACCURACY DASHBOARD",
        "PREDICTION HISTORY",
        "START SCREEN CAPTURE",
        "SHOW FLOATING DASHBOARD",
        "ENTER ACTUAL RESULT",
        "EXPORT CSV BACKUP",
        "OPEN OCR TEST"
    )

    fun parse(ocrText: String): CardHistoryResult {
        val ranks = mutableListOf<String>()
        val suits = mutableListOf<String>()
        val percentages = mutableListOf<String>()
        val upperAll = ocrText.uppercase()
            .replace('♥', '❤')
            .replace('♡', '❤')
            .replace('◆', '♦')
            .replace('◇', '♦')
            .replace('♤', '♠')
            .replace('♧', '♣')

        val isOwnAppScreen = nonGameKeywords.any { upperAll.contains(it) }

        val hasPlaceBetNow = upperAll.contains("PLACE BET NOW") || upperAll.contains("PLACE BET")
        val hasBetLocked = closedKeywords.any { upperAll.contains(it) }
        val hasRouletteWords = upperAll.contains("ROULETTE") ||
            upperAll.contains("POKER") ||
            upperAll.contains("MIN BET") ||
            upperAll.contains("MAX")

        val countdownMatch = placeBetCountdownPattern.find(upperAll)
        val countdownSec = countdownMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: if (hasPlaceBetNow) {
                standaloneCountdownPattern.find(upperAll)?.value?.toIntOrNull()
            } else {
                null
            }

        val isOpen = when {
            hasBetLocked -> false
            countdownSec != null -> countdownSec > 0
            hasPlaceBetNow -> true
            else -> true
        }

        var detectedId: String? = null

        for (line in upperAll.lines()) {
            val cleanLine = line.trim()
            if (cleanLine.isEmpty()) continue

            if (detectedId == null) {
                idPattern.find(cleanLine)?.groupValues?.getOrNull(1)?.let {
                    detectedId = it
                }
            }

            if (cleanLine.contains("ID:")) continue
            if (cleanLine.contains("MIN BET") || cleanLine.contains("MAX")) continue

            percentagePattern.findAll(cleanLine).forEach { match ->
                val pctStr = match.value
                val numVal = pctStr.removeSuffix("%").toDoubleOrNull()
                if (numVal != null && numVal in 0.0..100.0) {
                    percentages.add(pctStr)
                }
            }

            for (ch in cleanLine) {
                when (ch) {
                    '❤', '♦', '♠', '♣' -> suits.add(ch.toString())
                }
            }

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

        // မိမိ app screen မဟုတ်ဘဲ game history (K/Q/J) သို့မဟုတ် percentage / betting စာသား ပါနေရင် game screen အဖြစ် သတ်မှတ်မယ်
        val isGameScreen = !isOwnAppScreen && (
            hasPlaceBetNow ||
                hasBetLocked ||
                hasRouletteWords ||
                percentages.isNotEmpty() ||
                ranks.size >= 2
            )

        val roundKey = when {
            !detectedId.isNullOrBlank() -> "ID:$detectedId"
            ranks.isNotEmpty() -> "HIST:${ranks.takeLast(12).joinToString("-")}"
            else -> ""
        }

        return CardHistoryResult(
            ranks = ranks,
            suits = suits,
            percentages = percentages,
            cardCount = ranks.size,
            isBettingOpen = isOpen,
            countdownSeconds = countdownSec,
            isPokerRouletteScreen = isGameScreen,
            roundKey = roundKey
        )
    }
}
