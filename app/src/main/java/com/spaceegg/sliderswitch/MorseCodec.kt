package com.spaceegg.sliderswitch

object MorseCodec {
    private val CODE_MAP = mapOf(
        'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".",
        'F' to "..-.", 'G' to "--.", 'H' to "....", 'I' to "..", 'J' to ".---",
        'K' to "-.-", 'L' to ".-..", 'M' to "--", 'N' to "-.", 'O' to "---",
        'P' to ".--.", 'Q' to "--.-", 'R' to ".-.", 'S' to "...", 'T' to "-",
        'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-", 'Y' to "-.--",
        'Z' to "--..", '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--",
        '4' to "....-", '5' to ".....", '6' to "-....", '7' to "--...", '8' to "---..",
        '9' to "----."
    )

    fun toPreview(text: String): String {
        val clean = text.trim().uppercase().ifEmpty { "SOS" }
        return clean.mapNotNull { ch ->
            when {
                ch == ' ' -> "/"
                CODE_MAP.containsKey(ch) -> CODE_MAP[ch]
                else -> null
            }
        }.joinToString(" ")
    }

    // Returns pairs of (torchOn, durationMs) for a full message cycle
    fun buildTimings(text: String, unitMs: Long = 180L): List<Pair<Boolean, Long>> {
        val clean = text.trim().uppercase().ifEmpty { "SOS" }
        val steps = mutableListOf<Pair<Boolean, Long>>()
        val words = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }

        words.forEachIndexed { wIdx, word ->
            word.forEachIndexed { cIdx, ch ->
                val symbols = CODE_MAP[ch] ?: return@forEachIndexed
                symbols.forEachIndexed { sIdx, sym ->
                    steps.add(true to if (sym == '.') unitMs else unitMs * 3)
                    if (sIdx < symbols.lastIndex) {
                        steps.add(false to unitMs)
                    }
                }
                if (cIdx < word.lastIndex) {
                    steps.add(false to unitMs * 3)
                }
            }
            if (wIdx < words.lastIndex) {
                steps.add(false to unitMs * 7)
            }
        }

        if (steps.isEmpty()) {
            return buildTimings("SOS", unitMs)
        }
        steps.add(false to unitMs * 10) // Pause before repeating
        return steps
    }
}
