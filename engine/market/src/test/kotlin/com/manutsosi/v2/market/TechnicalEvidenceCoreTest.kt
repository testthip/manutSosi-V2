package com.manutsosi.v2.market

import com.manutsosi.v2.market.Rc1TechnicalEvidenceCore.Bar
import com.manutsosi.v2.market.Rc1TechnicalEvidenceCore.Feasibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TechnicalEvidenceCoreTest {
    private fun bar(
        i: Int,
        high: Double,
        low: Double,
        close: Double = (high + low) / 2,
        isClosed: Boolean = true
    ) = Bar(
        openTimeMs = i * 900_000L,
        high = high,
        low = low,
        close = close,
        isClosed = isClosed
    )

    @Test fun earliestEqualPivotWins() {
        val bars = listOf(
            bar(0, 10.0, 7.0), bar(1, 12.0, 8.0), bar(2, 12.005, 8.5),
            bar(3, 11.0, 8.0), bar(4, 10.0, 7.0)
        )
        // 12 and 12.005 are within 0.1%, so the later candidate must not win.
        assertTrue(Rc1TechnicalEvidenceCore.detectSwingHighs(bars).isEmpty())
    }

    @Test fun resistanceUnknownOpenKnownSemantics() {
        val sparse = listOf(
            bar(0,10.0,7.0), bar(1,11.0,8.0), bar(2,14.0,9.0), bar(3,11.0,8.0), bar(4,10.0,7.0)
        )
        assertEquals(ResistanceState.UNKNOWN, Rc1TechnicalEvidenceCore.resistance(sparse, 9.5).state)

        val many = listOf(
            bar(0,10.0,7.0), bar(1,11.0,8.0), bar(2,14.0,9.0), bar(3,11.0,8.0), bar(4,10.0,7.0),
            bar(5,12.0,8.0), bar(6,15.0,9.0), bar(7,12.0,8.0), bar(8,11.0,7.0),
            bar(9,13.0,8.0), bar(10,16.0,9.0), bar(11,13.0,8.0), bar(12,12.0,7.0)
        )
        assertEquals(ResistanceState.OPEN, Rc1TechnicalEvidenceCore.resistance(many, 20.0).state)
        val known = Rc1TechnicalEvidenceCore.resistance(many, 14.5)
        assertEquals(ResistanceState.KNOWN, known.state)
        assertEquals(15.0, known.nearestActiveResistance)
    }

    @Test fun unknownResistanceNeverBecomesClearRunway() {
        val r = ResistanceAssessment(ResistanceState.UNKNOWN, null)
        val f = Rc1TechnicalEvidenceCore.target3(100.0, 2.0, r)
        assertEquals(Feasibility.UNKNOWN, f.feasibility)
        assertEquals(null, f.pathClear)
    }

    @Test fun atrThreeTimesCapacityControlsTarget() {
        val open = ResistanceAssessment(ResistanceState.OPEN, null)
        val enough = Rc1TechnicalEvidenceCore.target3(100.0, 1.0, open)
        assertEquals(Feasibility.YES, enough.feasibility) // 3 * 1% = 3%
        val notEnough = Rc1TechnicalEvidenceCore.target4(100.0, 1.0, open)
        assertEquals(Feasibility.NO, notEnough.feasibility)
        assertFalse(notEnough.movementCapacityEnough!!)
    }

    @Test fun knownResistanceAtOrBelowTargetBlocks() {
        val known = ResistanceAssessment(ResistanceState.KNOWN, 102.0)
        val f = Rc1TechnicalEvidenceCore.target3(100.0, 5.0, known)
        assertEquals(Feasibility.NO, f.feasibility)
        assertFalse(f.pathClear!!)
    }

    @Test fun breakoutUsesFiveBasisPointBufferAndFakeout() {
        val base = listOf(
            bar(0, 9.0, 6.0), bar(1, 10.0, 7.0), bar(2, 12.0, 8.0), bar(3, 10.0, 7.0), bar(4, 9.0, 6.0)
        )
        val bull = base + bar(5, 12.2, 9.0, 12.1)
        assertEquals(Rc1TechnicalEvidenceCore.Breakout.BULL, Rc1TechnicalEvidenceCore.breakout(bull))
        val fake = base + bar(5, 12.2, 9.0, 11.9)
        assertEquals(Rc1TechnicalEvidenceCore.Breakout.FAKE_UP, Rc1TechnicalEvidenceCore.breakout(fake))
    }

    @Test fun constantsStayLockedToReviewedEvidence() {
        assertEquals(2, Rc1TechnicalEvidenceCore.SWING_L)
        assertEquals(2, Rc1TechnicalEvidenceCore.SWING_R)
        assertEquals(0.001, Rc1TechnicalEvidenceCore.EQ_TOL)
        assertEquals(0.0005, Rc1TechnicalEvidenceCore.BOS_BUF)
        assertEquals(320, Rc1TechnicalEvidenceCore.HISTORY_BARS)
        assertEquals(3.0, Rc1TechnicalEvidenceCore.ATR_CAP_MULT)
    }

    @Test
    fun V09_P2D_001_openBarCannotEnterTechnicalEvidenceCore() {
        assertFailsWith<IllegalArgumentException> {
            Rc1TechnicalEvidenceCore.Bar(
                openTimeMs = 0L,
                high = 10.0,
                low = 9.0,
                close = 9.5,
                isClosed = false
            )
        }
    }

    @Test
    fun V09_P2D_002_relativeEqualityUsesExactPointOnePercentBoundary() {
        assertTrue(Rc1TechnicalEvidenceCore.relativeEqual(99.9, 100.0))
        assertFalse(Rc1TechnicalEvidenceCore.relativeEqual(99.899999, 100.0))
    }

    @Test
    fun V09_P2D_003_bosBufferRequiresStrictBreakAboveExactFiveBasisPoints() {
        val base = listOf(
            bar(0, 9.0, 6.0),
            bar(1, 10.0, 7.0),
            bar(2, 12.0, 8.0),
            bar(3, 10.0, 7.0),
            bar(4, 9.0, 6.0)
        )
        val exactThreshold = 12.0 * (1.0 + Rc1TechnicalEvidenceCore.BOS_BUF)
        val atBoundary = base + bar(5, exactThreshold, 9.0, exactThreshold)
        val justAbove = base + bar(5, exactThreshold + 0.0000001, 9.0, exactThreshold + 0.0000001)

        assertEquals(Rc1TechnicalEvidenceCore.Breakout.NONE, Rc1TechnicalEvidenceCore.breakout(atBoundary))
        assertEquals(Rc1TechnicalEvidenceCore.Breakout.BULL, Rc1TechnicalEvidenceCore.breakout(justAbove))
    }

    @Test
    fun V09_P2D_004_threeTimesAtrCapacityUsesExactThreePercentBoundary() {
        val open = ResistanceAssessment(ResistanceState.OPEN, null)
        val atBoundary = Rc1TechnicalEvidenceCore.target3(100.0, 1.0, open)
        val justBelow = Rc1TechnicalEvidenceCore.target3(100.0, 0.999999, open)

        assertEquals(Feasibility.YES, atBoundary.feasibility)
        assertTrue(atBoundary.movementCapacityEnough!!)
        assertEquals(Feasibility.NO, justBelow.feasibility)
        assertFalse(justBelow.movementCapacityEnough!!)
    }

    @Test
    fun V09_P2D_005_resistanceExactlyAtThreeOrFourPercentTargetBlocksPath() {
        val atThree = Rc1TechnicalEvidenceCore.target3(
            100.0,
            5.0,
            ResistanceAssessment(ResistanceState.KNOWN, 103.0)
        )
        val atFour = Rc1TechnicalEvidenceCore.target4(
            100.0,
            5.0,
            ResistanceAssessment(ResistanceState.KNOWN, 104.0)
        )

        assertEquals(Feasibility.NO, atThree.feasibility)
        assertFalse(atThree.pathClear!!)
        assertEquals(Feasibility.NO, atFour.feasibility)
        assertFalse(atFour.pathClear!!)
    }
    @Test
    fun V09_P2D_010_threeTimesAtrCapacityUsesExactFourPercentBoundary() {
        val open = ResistanceAssessment(ResistanceState.OPEN, null)
        val exactAtr = (0.04 * 100.0) / Rc1TechnicalEvidenceCore.ATR_CAP_MULT
        val atBoundary = Rc1TechnicalEvidenceCore.target4(100.0, exactAtr, open)
        val justBelow = Rc1TechnicalEvidenceCore.target4(100.0, exactAtr - 0.000001, open)

        assertEquals(Feasibility.YES, atBoundary.feasibility)
        assertTrue(atBoundary.movementCapacityEnough!!)
        assertEquals(Feasibility.NO, justBelow.feasibility)
        assertFalse(justBelow.movementCapacityEnough!!)
    }

}
