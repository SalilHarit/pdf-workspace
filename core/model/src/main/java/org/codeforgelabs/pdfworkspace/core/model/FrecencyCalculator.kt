package org.codeforgelabs.pdfworkspace.core.model

import kotlin.math.exp
import kotlin.math.ln

/**
 * Calculates document frecency score using exponential decay (R24, docs/03-architecture.md).
 * Half-life defaults to 14 days (1,209,600,000 ms).
 * Frecency score: S = sum( exp( -lambda * (now - accessTime) ) )
 */
class FrecencyCalculator(
    private val halfLifeMs: Long = DEFAULT_HALF_LIFE_MS,
) {
    private val lambda = ln(2.0) / halfLifeMs

    /**
     * Calculates the frecency score for a list of access timestamps (epoch ms).
     * [nowEpochMs] is the reference evaluation time.
     */
    fun calculateScore(accessTimestamps: List<Long>, nowEpochMs: Long): Double {
        if (accessTimestamps.isEmpty()) return 0.0
        var total = 0.0
        for (timestamp in accessTimestamps) {
            val delta = (nowEpochMs - timestamp).coerceAtLeast(0)
            total += exp(-lambda * delta)
        }
        return total
    }

    companion object {
        const val DEFAULT_HALF_LIFE_DAYS = 14L
        const val DEFAULT_HALF_LIFE_MS = DEFAULT_HALF_LIFE_DAYS * 24L * 60L * 60L * 1000L
    }
}

