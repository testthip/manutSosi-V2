package com.manutsosi.v2.discovery

import com.manutsosi.v2.model.Timeframe
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiscoveryUpgradeTest {

    private val key = DiscoveryMatchKey(
        symbol = "PEPEUSDT",
        signal = DiscoverySignal.SURGE,
        timeframe = Timeframe.M15,
        qualifier = "RVOL"
    )

    @Test
    fun P3B_001_firstActiveObservationEnters() {
        val t = DiscoveryLifecycleEngine.reconcile(key, null, true, 1_000L)!!
        assertEquals(DiscoveryLifecycle.ENTERED, t.lifecycle)
        assertEquals(0L, t.activeAgeMs)
    }

    @Test
    fun P3B_002_activeMatchPreservesAge() {
        val first = DiscoveryLifecycleEngine.reconcile(key, null, true, 1_000L)!!
        val next = DiscoveryLifecycleEngine.reconcile(key, first.state, true, 4_000L)!!
        assertEquals(DiscoveryLifecycle.STILL_ACTIVE, next.lifecycle)
        assertEquals(3_000L, next.activeAgeMs)
    }

    @Test
    fun P3B_003_activeMatchCanLeave() {
        val first = DiscoveryLifecycleEngine.reconcile(key, null, true, 1_000L)!!
        val left = DiscoveryLifecycleEngine.reconcile(key, first.state, false, 2_000L)!!
        assertEquals(DiscoveryLifecycle.LEFT, left.lifecycle)
        assertFalse(left.state.active)
    }

    @Test
    fun P3B_004_inactiveToInactiveProducesNoNoise() {
        assertNull(DiscoveryLifecycleEngine.reconcile(key, null, false, 1_000L))
    }

    @Test
    fun P3B_005_patternCandidateCarriesEvidenceNotMarketState() {
        val p = PatternCandidate(
            symbol = "PEPEUSDT",
            timeframe = Timeframe.M15,
            pattern = PatternType.ASCENDING_TRIANGLE,
            family = PatternFamily.CONTINUATION,
            bias = DiscoveryBias.BULLISH,
            confidence = 0.82,
            patternStartMs = 1_000L,
            patternEndMs = 2_000L,
            resistanceLevel = 1.2,
            supportLevel = 1.0,
            touchesResistance = 3,
            breakoutConfirmed = false,
            volumeConfirmed = true,
            detectedAtMs = 2_000L
        )
        assertEquals(PatternType.ASCENDING_TRIANGLE, p.pattern)
        assertFalse(p.breakoutConfirmed)
    }

    @Test
    fun P3B_006_mtfAlignmentReportsConflict() {
        val r = MtfAlignmentEngine.evaluate(
            listOf(
                TimeframeBias(Timeframe.M15, DiscoveryBias.BULLISH, 1.0),
                TimeframeBias(Timeframe.H1, DiscoveryBias.BEARISH, 2.0)
            )
        )
        assertTrue(r.conflict)
        assertTrue(r.score < 0.0)
        assertEquals(DiscoveryBias.BEARISH, r.dominantBias)
    }

    @Test
    fun P3B_007_mtfAlignmentCanBeFullyBullish() {
        val r = MtfAlignmentEngine.evaluate(
            listOf(
                TimeframeBias(Timeframe.M15, DiscoveryBias.BULLISH),
                TimeframeBias(Timeframe.H1, DiscoveryBias.BULLISH)
            )
        )
        assertEquals(1.0, r.score)
        assertFalse(r.conflict)
        assertEquals(DiscoveryBias.BULLISH, r.dominantBias)
    }

    @Test
    fun P3B_008_whatChangedReturnsOnlyDeltas() {
        val previous = DiscoveryEvidenceSnapshot(
            signals = setOf(DiscoverySignal.MATCH),
            patterns = emptySet(),
            mtfBias = DiscoveryBias.NEUTRAL,
            breakoutConfirmed = false,
            volumeConfirmed = false
        )
        val current = DiscoveryEvidenceSnapshot(
            signals = setOf(DiscoverySignal.MATCH, DiscoverySignal.SURGE),
            patterns = setOf(PatternType.ASCENDING_TRIANGLE),
            mtfBias = DiscoveryBias.BULLISH,
            breakoutConfirmed = true,
            volumeConfirmed = true
        )
        val d = WhatChangedEngine.compare(previous, current)
        assertEquals(setOf(DiscoverySignal.SURGE), d.addedSignals)
        assertEquals(setOf(PatternType.ASCENDING_TRIANGLE), d.addedPatterns)
        assertTrue(d.mtfBiasChanged)
        assertTrue(d.breakoutChanged)
        assertTrue(d.volumeChanged)
        assertTrue(d.hasChanges)
    }
}
