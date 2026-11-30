package org.codeforgelabs.pdfworkspace.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests validating exponential decay frecency scoring (R24).
 */
class FrecencyCalculatorTest {

    private val calculator = FrecencyCalculator(halfLifeMs = 14L * 24 * 60 * 60 * 1000L) // 14 days

    @Test
    fun testEmptyAccessHistoryScoresZero() {
        assertEquals(0.0, calculator.calculateScore(emptyList(), nowEpochMs = 1000L), 0.0001)
    }

    @Test
    fun testImmediateAccessScoresOne() {
        val now = 10_000_000L
        val score = calculator.calculateScore(listOf(now), nowEpochMs = now)
        assertEquals(1.0, score, 0.0001)
    }

    @Test
    fun testHalfLifeDecay() {
        val now = 20_000_000_000L
        val fourteenDaysAgo = now - FrecencyCalculator.DEFAULT_HALF_LIFE_MS
        val score = calculator.calculateScore(listOf(fourteenDaysAgo), nowEpochMs = now)

        assertEquals("Score after exact half-life must be 0.5", 0.5, score, 0.001)
    }

    @Test
    fun testMultipleAccessAggregation() {
        val now = 20_000_000_000L
        val oneDayAgo = now - (24L * 60 * 60 * 1000L)
        val scoreSingle = calculator.calculateScore(listOf(oneDayAgo), nowEpochMs = now)
        val scoreDouble = calculator.calculateScore(listOf(oneDayAgo, now), nowEpochMs = now)

        assertTrue("Multiple recent accesses must produce higher score than single access", scoreDouble > scoreSingle)
    }
}

