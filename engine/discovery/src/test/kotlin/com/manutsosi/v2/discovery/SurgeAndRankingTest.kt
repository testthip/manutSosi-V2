package com.manutsosi.v2.discovery

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SurgeAndRankingTest {

    private fun series(closes: List<Double>, volumes: List<Double>): List<DiscoveryBar> {
        require(closes.size == volumes.size)
        return closes.indices.map { i ->
            val close = closes[i]
            DiscoveryBar(
                openTimeMs = i * 900_000L,
                high = close * 1.01,
                low = close * 0.99,
                close = close,
                volume = volumes[i]
            )
        }
    }

    @Test
    fun P3D_001_detectsUpSurgeWithVolumeConfirmation() {
        val closes = MutableList(20) { 100.0 } + listOf(100.0, 100.5, 101.0, 101.5, 103.0)
        val volumes = MutableList(20) { 100.0 + (it % 3) * 5.0 } + listOf(100.0, 105.0, 110.0, 115.0, 300.0)
        val bars = series(closes, volumes)

        val s = SurgeDetectorV1.detect("PEPEUSDT", bars, bars.last().openTimeMs)
        assertNotNull(s)
        assertEquals(SurgeDirection.UP, s.direction)
        assertTrue(s.priceChangePct >= 0.015)
        assertTrue(s.volume.confirmed)
        assertTrue((s.volume.rvol ?: 0.0) >= 1.8)
    }

    @Test
    fun P3D_002_rejectsPriceMoveWithoutVolumeConfirmation() {
        val closes = MutableList(20) { 100.0 } + listOf(100.0, 100.5, 101.0, 101.5, 103.0)
        val volumes = MutableList(25) { 100.0 }
        val bars = series(closes, volumes)
        assertNull(SurgeDetectorV1.detect("PEPEUSDT", bars, bars.last().openTimeMs))
    }

    @Test
    fun P3D_003_detectsDownSurge() {
        val closes = MutableList(20) { 100.0 } + listOf(100.0, 99.5, 99.0, 98.5, 96.5)
        val volumes = MutableList(20) { 100.0 + (it % 3) * 5.0 } + listOf(100.0, 105.0, 110.0, 115.0, 310.0)
        val bars = series(closes, volumes)

        val s = SurgeDetectorV1.detect("PEPEUSDT", bars, bars.last().openTimeMs)
        assertNotNull(s)
        assertEquals(SurgeDirection.DOWN, s.direction)
    }

    @Test
    fun P3D_004_priorityRewardsNewConfirmedEvidence() {
        val p = DiscoveryPriorityEngine.evaluate(
            DiscoveryPriorityInput(
                lifecycle = DiscoveryLifecycle.ENTERED,
                patternConfidence = 0.8,
                mtfAlignmentScore = 0.75,
                breakoutConfirmed = true,
                volumeConfirmed = true,
                surgePresent = true
            )
        )
        assertTrue(p.score >= 80)
        assertTrue("NEW_MATCH" in p.reasonCodes)
        assertTrue("BREAKOUT_CONFIRMED" in p.reasonCodes)
    }

    @Test
    fun P3D_005_priorityDoesNotBecomeMarketStatus() {
        val p = DiscoveryPriorityEngine.evaluate(
            DiscoveryPriorityInput(
                lifecycle = DiscoveryLifecycle.LEFT,
                patternConfidence = null,
                mtfAlignmentScore = -1.0,
                breakoutConfirmed = false,
                volumeConfirmed = false,
                surgePresent = false
            )
        )
        assertEquals(0, p.score)
        assertEquals(listOf("LEFT_MATCH", "MTF_CONFLICT_OR_BEARISH"), p.reasonCodes)
    }

    @Test
    fun P3D_006_policiesAreVersioned() {
        assertEquals("P3D_SURGE_V1_HEURISTIC", SurgePolicy().version)
    }
}
