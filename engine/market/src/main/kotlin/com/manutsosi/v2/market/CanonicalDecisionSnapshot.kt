package com.manutsosi.v2.market

import com.manutsosi.v2.model.SetupStatus
import com.manutsosi.v2.model.Timeframe

/**
 * V2 read-only contract for the canonical Market Engine output.
 *
 * Authority rule: only :engine:market may construct this type. Consumers may read it only.
 * This P1 contract intentionally contains no evaluator implementation and makes no parity claim.
 */
class CanonicalDecisionSnapshot internal constructor(
    val snapshotId: String,
    val symbol: String,
    val setupStatus: SetupStatus,
    val direction: MarketDirection,
    val score: Int,
    val target3: TargetAssessment,
    val target4: TargetAssessment,
    val resistance: ResistanceAssessment,
    val evidence: EvidenceSummary,
    val reasonCodes: List<String>,
    val evaluatedAtMs: Long,
    val evidenceThroughMs: Long,
    val engineVersion: String,
    val policyVersion: String,
    val registryVersion: String,
    val calibrationVersion: String,
    val correctionEpoch: Long,
    val sourceSequence: Long
) {
    init {
        require(snapshotId.isNotBlank())
        require(symbol.isNotBlank())
        require(score in 0..100)
        require(evaluatedAtMs >= evidenceThroughMs)
        require(engineVersion.isNotBlank())
        require(policyVersion.isNotBlank())
        require(registryVersion.isNotBlank())
        require(calibrationVersion.isNotBlank())
        require(correctionEpoch >= 0)
        require(sourceSequence >= 0)
        require(reasonCodes.none { it.isBlank() })
    }
}

enum class MarketDirection { LONG, NONE }

enum class ResistanceState { KNOWN, OPEN, UNKNOWN }

data class ResistanceAssessment(
    val state: ResistanceState,
    val nearestActiveResistance: Double?
) {
    init {
        when (state) {
            ResistanceState.KNOWN -> require(nearestActiveResistance != null && nearestActiveResistance > 0.0)
            ResistanceState.OPEN, ResistanceState.UNKNOWN -> require(nearestActiveResistance == null)
        }
    }
}

data class TargetAssessment(
    val targetId: String,
    val price: Double,
    val feasible: Boolean,
    val feasibilityReasonCodes: List<String>
) {
    init {
        require(targetId.isNotBlank())
        require(price > 0.0)
        require(feasibilityReasonCodes.none { it.isBlank() })
    }
}

data class TimeframeEvidence(
    val timeframe: Timeframe,
    val closedThroughMs: Long,
    val structure: String,
    val latestBosDirection: String?,
    val latestChochDirection: String?,
    val atr: Double?,
    val rsi: Double?,
    val macdRelation: String?,
    val rvol: Double?,
    val volumeZScore: Double?
) {
    init { require(closedThroughMs >= 0) }
}

data class EvidenceSummary(
    val m15: TimeframeEvidence,
    val h1: TimeframeEvidence,
    val liveUnconfirmedPresent: Boolean,
    val dataQuality: String
) {
    init {
        require(m15.timeframe == Timeframe.M15)
        require(h1.timeframe == Timeframe.H1)
        require(dataQuality.isNotBlank())
    }
}

/** Internal construction seam. The evaluator port must remain inside :engine:market. */
internal object CanonicalSnapshotAuthor {
    fun author(
        snapshotId: String,
        symbol: String,
        setupStatus: SetupStatus,
        direction: MarketDirection,
        score: Int,
        target3: TargetAssessment,
        target4: TargetAssessment,
        resistance: ResistanceAssessment,
        evidence: EvidenceSummary,
        reasonCodes: List<String>,
        evaluatedAtMs: Long,
        evidenceThroughMs: Long,
        engineVersion: String,
        policyVersion: String,
        registryVersion: String,
        calibrationVersion: String,
        correctionEpoch: Long,
        sourceSequence: Long
    ) = CanonicalDecisionSnapshot(
        snapshotId = snapshotId,
        symbol = symbol,
        setupStatus = setupStatus,
        direction = direction,
        score = score,
        target3 = target3,
        target4 = target4,
        resistance = resistance,
        evidence = evidence,
        reasonCodes = reasonCodes.toList(),
        evaluatedAtMs = evaluatedAtMs,
        evidenceThroughMs = evidenceThroughMs,
        engineVersion = engineVersion,
        policyVersion = policyVersion,
        registryVersion = registryVersion,
        calibrationVersion = calibrationVersion,
        correctionEpoch = correctionEpoch,
        sourceSequence = sourceSequence
    )
}
