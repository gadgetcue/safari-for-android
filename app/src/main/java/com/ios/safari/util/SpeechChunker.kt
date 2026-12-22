package com.ios.safari.util

object SpeechChunker {

    /** Splits [text] into pieces of at most [maxChars], ending on a sentence, else a word, where possible. */
    fun split(text: String, maxChars: Int = 600): List<String> {
        val chunks = mutableListOf<String>()
        var rest = text.trim()
        while (rest.length > maxChars) {
            val window = rest.substring(0, maxChars)
            val sentence = window.indexOfLast { it in SENTENCE_ENDS }
            val space = window.lastIndexOf(' ')
            var cut = when {
                sentence > 0 -> sentence + 1
                space > 0 -> space
                else -> maxChars
            }
            if (cut > 1 && rest[cut - 1].isHighSurrogate()) cut--
            chunks += rest.substring(0, cut).trim()
            rest = rest.substring(cut).trim()
        }
        if (rest.isNotEmpty()) chunks += rest
        return chunks.filter { it.isNotEmpty() }
    }

    private const val SENTENCE_ENDS = ".!?\u3002\uFF01\uFF1F\u0964\n"
}
