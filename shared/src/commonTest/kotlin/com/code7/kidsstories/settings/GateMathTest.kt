package com.code7.kidsstories.settings

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GateMathTest {
    /** A question with a known answer for deterministic tests. */
    private val knownQuestion = GateMath.Question(7, 23, 161)

    /** Verify that a generated question has factors in the correct ranges. */
    @Test
    fun nextQuestionGeneratesValidFactorRanges() {
        val random = Random(42)
        val q = GateMath.nextQuestion(random)
        assertTrue(q.a in 2..9, "Factor A should be 2–9, got ${q.a}")
        assertTrue(q.b in 10..99, "Factor B should be 10–99, got ${q.b}")
        assertEquals(q.a * q.b, q.answer, "Answer should be the product of factors")
    }

    /** Verify the display format. */
    @Test
    fun displayFormatIsCorrect() {
        assertEquals("7 × 23", knownQuestion.display)
    }

    /** Verify correct answer detection. */
    @Test
    fun isCorrectReturnsTrueForCorrectAnswer() {
        assertTrue(GateMath.isCorrect(knownQuestion, 161))
    }

    /** Verify incorrect answer detection. */
    @Test
    fun isCorrectReturnsFalseForWrongAnswer() {
        assertFalse(GateMath.isCorrect(knownQuestion, 160))
        assertFalse(GateMath.isCorrect(knownQuestion, 162))
        assertFalse(GateMath.isCorrect(knownQuestion, 0))
        assertFalse(GateMath.isCorrect(knownQuestion, -1))
    }

    /** Verify that parseAnswer handles valid integers. */
    @Test
    fun parseAnswerHandlesValidIntegers() {
        assertEquals(42, GateMath.parseAnswer("42"))
        assertEquals(0, GateMath.parseAnswer("0"))
        assertEquals(-5, GateMath.parseAnswer("-5"))
    }

    /** Verify that parseAnswer rejects invalid input. */
    @Test
    fun parseAnswerRejectsInvalidInput() {
        assertNull(GateMath.parseAnswer(""))
        assertNull(GateMath.parseAnswer("  "))
        assertNull(GateMath.parseAnswer("abc"))
        assertNull(GateMath.parseAnswer("12.5"))
    }

    /** Verify that multiple questions are different (with enough samples). */
    @Test
    fun multipleQuestionsAreVaried() {
        val random = Random(99)
        val questions = (1..200).map { GateMath.nextQuestion(random) }
        val distinct = questions.toSet()
        assertTrue(distinct.size > 10, "Expected many distinct questions from 200 samples, got ${distinct.size}")
    }

    /** Verify that a child cannot solve the gate: factors are single-digit × two-digit. */
    @Test
    fun gateRequiresTwoDigitMultiplicationKnowledge() {
        val random = Random(0)
        repeat(1000) {
            val q = GateMath.nextQuestion(random)
            assertTrue(q.answer in 20..891, "Answer should be in range 20–891, got ${q.answer}")
        }
    }
}
