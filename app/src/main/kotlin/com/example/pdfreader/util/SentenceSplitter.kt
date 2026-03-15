package com.example.pdfreader.util

import java.text.BreakIterator
import java.util.Locale

object SentenceSplitter {

    fun split(rawText: String): List<String> {
        val cleaned = rawText
            .replace("\r\n", " ")
            .replace("\n", " ")
            .replace("\\s+".toRegex(), " ")
            .trim()

        val iterator = BreakIterator.getSentenceInstance(Locale.ENGLISH)
        iterator.setText(cleaned)

        val sentences = mutableListOf<String>()
        var start = iterator.first()
        var end = iterator.next()

        while (end != BreakIterator.DONE) {
            val sentence = cleaned.substring(start, end).trim()
            if (sentence.length > 3) {
                sentences.add(sentence)
            }
            start = end
            end = iterator.next()
        }

        return sentences
    }
}
