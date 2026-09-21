package com.manutsosi.v2.discovery

import com.manutsosi.v2.model.Timeframe
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PatternDetectorV1Test {

    private fun bars(highs: List<Double>, lows: List<Double>, lastClose: Double? = null): List<DiscoveryBar> {
        require(highs.size == lows.size)
        return highs.indices.map { i ->
            val high = highs[i]
            val low = lows[i]
            val close = if (i == highs.lastIndex && lastClose != null) lastClose else (high + low) / 2.0
            DiscoveryBar(
                openTimeMs = i * 900_000L,
                high = high,
                low = low,
                close = close,
                volume = 100.0 + i
            )
        }
    }

    @Test
    fun P3C_001_openBarIsRejected() {
        assertFailsWith<IllegalArgumentException> {
            DiscoveryBar(
                openTimeMs = 0L,
                high = 10.0,
                low = 9.0,
                close = 9.5,
                volume = 1.0,
                isClosed = false
            )
        }
    }

    @Test
    fun P3C_002_detectsDoubleTopCandidate() {
        val input = bars(
            highs = listOf(10.0, 11.0, 12.0, 11.0, 10.5, 11.0, 12.02, 11.0, 10.0, 9.8),
            lows = listOf(8.8, 9.0, 9.5, 9.0, 8.2, 9.0, 9.4, 8.9, 8.5, 8.0),
            lastClose = 8.1
        )
        val found = PatternDetectorV1.detect("PEPEUSDT", Timeframe.M15, input, input.last().openTimeMs)
        val p = found.firstOrNull { it.pattern == PatternType.DOUBLE_TOP }
        assertNotNull(p)
        assertEquals(DiscoveryBias.BEARISH, p.bias)
        assertEquals(2, p.touchesResistance)
        assertTrue(p.breakoutConfirmed)
    }

    @Test
    fun P3C_003_detectsDoubleBottomCandidate() {
        val input = bars(
            highs = listOf(11.0, 10.5, 10.0, 10.8, 11.8, 10.9, 10.1, 10.8, 11.5, 12.0),
            lows = listOf(8.0, 7.0, 6.0, 7.0, 8.0, 7.0, 6.02, 7.0, 8.0, 9.0),
            lastClose = 11.9
        )
        val found = PatternDetectorV1.detect("PEPEUSDT", Timeframe.M15, input, input.last().openTimeMs)
        val p = found.firstOrNull { it.pattern == PatternType.DOUBLE_BOTTOM }
        assertNotNull(p)
        assertEquals(DiscoveryBias.BULLISH, p.bias)
        assertTrue(p.breakoutConfirmed)
    }

    @Test
    fun P3C_004_detectsAscendingTriangleCandidate() {
        val input = bars(
            highs = listOf(
                10.5, 11.0, 12.0, 11.0, 10.8,
                11.2, 12.02, 11.1, 10.9,
                11.3, 12.01, 11.2, 11.0, 12.3
            ),
            lows = listOf(
                9.0, 8.7, 8.5, 8.0, 8.6,
                9.0, 9.1, 8.5, 9.1,
                9.4, 9.5, 9.0, 9.5, 10.0
            ),
            lastClose = 12.2
        )
        val found = PatternDetectorV1.detect("PEPEUSDT", Timeframe.M15, input, input.last().openTimeMs)
        val p = found.firstOrNull { it.pattern == PatternType.ASCENDING_TRIANGLE }
        assertNotNull(p)
        assertEquals(DiscoveryBias.BULLISH, p.bias)
        assertEquals(3, p.touchesResistance)
        assertTrue(p.breakoutConfirmed)
    }

    @Test
    fun P3C_005_detectsDescendingTriangleCandidate() {
        val input = bars(
            highs = listOf(
                13.0, 13.3, 14.0, 13.0, 12.8,
                12.9, 13.5, 12.8, 12.5,
                12.4, 13.0, 12.1, 11.8, 11.6, 11.4, 11.0
            ),
            lows = listOf(
                10.5, 10.2, 10.1, 9.0, 9.8,
                10.0, 10.1, 9.02, 9.8,
                10.0, 10.1, 9.01, 9.7, 9.6, 9.5, 8.7
            ),
            lastClose = 8.8
        )
        val found = PatternDetectorV1.detect("PEPEUSDT", Timeframe.M15, input, input.last().openTimeMs)
        val p = found.firstOrNull { it.pattern == PatternType.DESCENDING_TRIANGLE }
        assertNotNull(p)
        assertEquals(DiscoveryBias.BEARISH, p.bias)
        assertTrue(p.breakoutConfirmed)
        assertTrue(p.patternEndMs < input.last().openTimeMs)
    }

    @Test
    fun P3C_006_detectsRectangleWithoutForcingDirectionBeforeBreakout() {
        val input = bars(
            highs = listOf(
                10.5, 11.0, 12.0, 11.0, 10.6,
                11.0, 12.02, 11.0, 10.6,
                11.0, 12.01, 11.0, 10.7, 11.0
            ),
            lows = listOf(
                9.0, 8.8, 8.5, 8.0, 8.7,
                9.0, 8.6, 8.02, 8.8,
                9.0, 8.7, 8.01, 8.8, 9.0
            )
        )
        val found = PatternDetectorV1.detect("PEPEUSDT", Timeframe.M15, input, input.last().openTimeMs)
        val p = found.firstOrNull { it.pattern == PatternType.RECTANGLE }
        assertNotNull(p)
        assertEquals(DiscoveryBias.NEUTRAL, p.bias)
        assertFalse(p.breakoutConfirmed)
    }

    @Test
    fun P3C_007_policyIsExplicitlyVersionedHeuristic() {
        val p = PatternDetectorPolicy()
        assertEquals("P3C_PATTERN_V1_HEURISTIC", p.version)
        assertTrue(p.levelTolerancePct > 0.0)
        assertTrue(p.pivotRadius >= 1)
    }
}
