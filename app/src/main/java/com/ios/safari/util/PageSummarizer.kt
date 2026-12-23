package com.ios.safari.util

/**
 * A summary made on the phone: the sentences that use the page's most frequent words,
 * kept in the order they appear. Nothing is sent anywhere.
 */
object PageSummarizer {

    private val stopWords = ("the a an and or but if then of to in on for with at by from as is are was were be been being it its this that " +
        "these those he she they them his her their we you i not no so than too very can will would could should may might has have had " +
        "do does did about into over after before more most other some such only also which who whom what when where how all any each").split(' ').toHashSet()

    private fun words(text: String) = Regex("[\\p{L}\\p{N}]+").findAll(text.lowercase()).map { it.value }
        .filter { it.length > 2 && it !in stopWords }.toList()

    fun summarize(paragraphs: List<String>, count: Int = 5): List<String> {
        val sentences = paragraphs.flatMap { it.split(Regex("(?<=[.!?。])\\s+")) }
            .map { it.trim() }
            .filter { it.length in 40..400 }
            .distinct()
        if (sentences.size <= count) return sentences
        val frequency = sentences.flatMap { words(it) }.groupingBy { it }.eachCount()
        return sentences.withIndex()
            .sortedByDescending { (index, sentence) ->
                val used = words(sentence)
                val score = if (used.isEmpty()) 0.0 else used.sumOf { frequency.getValue(it) } / (used.size + 4.0)
                // Opening sentences usually say what the page is about
                if (index < 3) score * 1.25 else score
            }
            .take(count)
            .sortedBy { it.index }
            .map { it.value }
    }
}
