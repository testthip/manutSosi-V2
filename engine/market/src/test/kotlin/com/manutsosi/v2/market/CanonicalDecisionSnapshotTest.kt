package com.manutsosi.v2.market

import com.manutsosi.v2.model.SetupStatus
import com.manutsosi.v2.model.Timeframe
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class CanonicalDecisionSnapshotTest {
    private fun evidence() = EvidenceSummary(
        m15 = TimeframeEvidence(Timeframe.M15, 1_000, "BULL", "UP", null, 1.2, 55.0, "BULL", 1.5, 0.8),
        h1 = TimeframeEvidence(Timeframe.H1, 900, "BULL", "UP", null, 4.1, 53.0, "BULL", 1.2, 0.3),
        liveUnconfirmedPresent = false,
        dataQuality = "VALID"
    )

    private fun snapshot() = CanonicalSnapshotAuthor.author(
        snapshotId = "snap-1",
        symbol = "PEPEUSDT",
        setupStatus = SetupStatus.WATCH,
        direction = MarketDirection.LONG,
        score = 58,
        target3 = TargetAssessment("TP3", 1.03, true, listOf("ROOM_OK")),
        target4 = TargetAssessment("TP4", 1.04, false, listOf("ATR_CAPACITY_INSUFFICIENT")),
        resistance = ResistanceAssessment(ResistanceState.OPEN, null),
        evidence = evidence(),
        reasonCodes = listOf("WATCH_EVIDENCE"),
        evaluatedAtMs = 1_100,
        evidenceThroughMs = 1_000,
        engineVersion = "RC1_FC1_ENGINE",
        policyVersion = "RC1_V0_6_BASELINE",
        registryVersion = "RC1_FC1_HF5_MEME_REGISTRY_2026_08_28",
        calibrationVersion = "FC1_EMPIRICAL_REST90D_ATR3_H16_S16",
        correctionEpoch = 0,
        sourceSequence = 7
    )

    @Test fun projectionCarriesParityFieldsExactly() {
        val p = GoldenParityContract.project(snapshot())
        assertEquals("snap-1", p.snapshotId)
        assertEquals(SetupStatus.WATCH, p.setupStatus)
        assertEquals(58, p.score)
        assertEquals(MarketDirection.LONG, p.direction)
        assertEquals(true, p.target3Feasible)
        assertFalse(p.target4Feasible)
        assertEquals(listOf("WATCH_EVIDENCE"), p.reasonCodes)
    }

    @Test fun unknownResistanceCannotCarryNumericRunway() {
        assertFailsWith<IllegalArgumentException> {
            ResistanceAssessment(ResistanceState.UNKNOWN, 1.25)
        }
    }

    @Test fun knownResistanceRequiresNumericRunway() {
        assertFailsWith<IllegalArgumentException> {
            ResistanceAssessment(ResistanceState.KNOWN, null)
        }
    }

    @Test fun evidenceCannotBeFromTheFuture() {
        assertFailsWith<IllegalArgumentException> {
            CanonicalSnapshotAuthor.author(
                snapshotId = "future",
                symbol = "PEPEUSDT",
                setupStatus = SetupStatus.BLOCKED,
                direction = MarketDirection.NONE,
                score = 0,
                target3 = TargetAssessment("TP3", 1.03, false, listOf("BLOCKED")),
                target4 = TargetAssessment("TP4", 1.04, false, listOf("BLOCKED")),
                resistance = ResistanceAssessment(ResistanceState.UNKNOWN, null),
                evidence = evidence(),
                reasonCodes = listOf("FUTURE_EVIDENCE"),
                evaluatedAtMs = 999,
                evidenceThroughMs = 1_000,
                engineVersion = "RC1_FC1_ENGINE",
                policyVersion = "RC1_V0_6_BASELINE",
                registryVersion = "REGISTRY",
                calibrationVersion = "CAL",
                correctionEpoch = 0,
                sourceSequence = 0
            )
        }
    }
}
