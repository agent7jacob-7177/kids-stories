@file:Suppress("MagicNumber")

package com.code7.kidsstories.settings

import kotlin.random.Random

/**
 * Generates random two-digit multiplication questions for the grown-up gate.
 *
 * Each question has two factors: the first is 2–9 (single digit), the second is 10–99 (two digits).
 * The answer is the product. A new question is generated each time [nextQuestion] is called,
 * so a child cannot memorise and repeat an answer.
 *
 * The question text is never read aloud — it is displayed as plain text only.
 */
object GateMath {
    /** A single math question with its answer. */
    data class Question(
        val a: Int,
        val b: Int,
        val answer: Int,
    ) {
        /** Human-readable display, e.g. "7 × 23". */
        val display: String = "$a × $b"
    }

    /**
     * Generate a new random question.
     *
     * Factor A: 2–9 (single digit).
     * Factor B: 10–99 (two digits).
     */
    fun nextQuestion(random: Random = Random): Question {
        val a = random.nextInt(2, 10)
        val b = random.nextInt(10, 100)
        return Question(a, b, a * b)
    }

    /**
     * Check whether the child's answer matches the question.
     * Returns true only for the exact correct answer.
     */
    fun isCorrect(
        question: Question,
        answer: Int,
    ): Boolean = question.answer == answer

    /**
     * Parse a user's text input into an integer.
     * Returns null if the input is not a valid integer.
     */
    fun parseAnswer(input: String): Int? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        return try {
            trimmed.toInt()
        } catch (_: NumberFormatException) {
            null
        }
    }
}
